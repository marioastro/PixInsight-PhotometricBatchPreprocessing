function configure(p,settings) {
   for (let k of Object.keys(settings)) {
      check(p[k]!==undefined && settings[k]!==undefined,"Parameter unavailable: "+k);
      p[k]=settings[k];
      check(p[k]===settings[k] || Math.abs(p[k]-settings[k])<1e-6,"Parameter not applied: "+k);
   }
}
function products(rows,n,dir,owned,inputs) {
   check(rows && rows.length===n,"Unexpected intermediate file count");
   let paths=rows.map(row=>row[0]);
   for (let i=0;i<paths.length;++i) {
      let p=paths[i];
      check(p,"Missing intermediate file for "+inputs[i]);
      check(p && p.replace(/\\/g,"/").toLowerCase().startsWith(dir.toLowerCase()+"/") &&
         !p.includes("..") && File.exists(p) && !owned.includes(p),"Missing or ambiguous intermediate file: "+p);
      owned.push(p);
   }
   return paths;
}
function align(g,c,dir,owned) {
   if(c.bias||c.dark||c.flat)phase("Calibration");
   let paths=calibrate(g,c,dir,owned);
   if(c.direct) {phase("CFA extraction");paths=extractCFA(paths,g,c,dir,owned);}
   else if (c.pattern) {
      phase("Debayer");
      let db=new Debayer;
      configure(db,{cfaPattern:Debayer[c.pattern],debayerMethod:Debayer.VNG,
         outputDirectory:dir,outputExtension:".xisf",outputPostfix:"_d",
         outputRGBImages:true,outputSeparateChannels:false,overwriteExistingFiles:false,
         evaluateNoise:false,evaluateSignal:false,onError:Debayer.OnError_Continue,inputHints:"top-down"});
      db.targetItems=paths.map(p=>[true,p]);
      check(db.executeGlobal(),"Debayer failed");
      paths=products(db.outputFileData,paths.length,dir,owned,paths);
   }
   tick();
   phase("Select reference");
   let j=referenceIndex(g,c);
   g.ref=g.a[j].path;
   paths.unshift(paths.splice(j,1)[0]);
   phase("Star alignment");
   let sa=new StarAlignment;
   configure(sa,{referenceIsFile:true,referenceImage:paths[0],rigidTransformations:true,
      distortionCorrection:false,generateDrizzleData:false,inheritAstrometricSolution:false,
      pixelInterpolation:c.auto?10:3,clampingThreshold:0.30,structureLayers:5,
      hotPixelFilterRadius:1,noiseReductionFilterRadius:0,sensitivity:0.5,peakResponse:0.5,
      brightThreshold:3,maxStarDistortion:0.6,allowClusteredSources:false,useTriangles:false,
      outputDirectory:dir,outputExtension:".xisf",outputPostfix:"_r",outputSampleFormat:StarAlignment.f32,
      overwriteExistingFiles:false,onError:StarAlignment.Continue,inputHints:"top-down"});
   sa.targets=paths.slice(1).map(p=>[true,true,p]);
   console.writeln(g.id+" local reference "+paths[0]);
   check(sa.executeGlobal(),"StarAlignment failed with "+g.ref);
   return [paths[0]].concat(products(sa.outputData,paths.length-1,dir,owned,paths.slice(1)));
}
function accumulate(sum,mask,a) {
   for (let i=0;i<a.length;++i) {
      let x=a[i];
      if (!isFinite(x) || x<0 || x>1) throw Error("Nonfinite pixel or value outside [0,1]");
      if (x===0 || x===1) mask[i]=0;
      sum[i]+=x;
   }
}
function verifyMean(sum,a,n,mask) {
   let worst=0;
   for (let i=0;i<a.length;++i) if (mask[i]) {
      let delta=Math.abs(sum[i]/n-a[i]);
      if (!(delta<=1e-6)) throw Error("Mean mismatch at pixel "+i+" (delta "+delta+")");
      worst=Math.max(worst,delta);
   }
   return worst;
}
function saveScience(im,g,c,path) {
   let ch=c.channel;
   let keys=headers(g,ch || (im.numberOfChannels===1?(g.a[0].h.PBPPCHAN || "MONO"):"RGB"));
   if(c.rejection) {
      keys=keys.filter(k=>k.name!=="HISTORY");
      keys.push(keyword("PBPPREJ","SIGMA3"),new FITSKeyword("HISTORY","","Sigma 3 clip. Times refer to all frames, not per-pixel counts."));
   }
   if(c.bias || c.dark || c.flat) keys.push(keyword("PBPPCAL",[c.bias?"Bias":"",c.dark?"Dark":"",c.flat?"Flat":""].filter(Boolean).join("+")));
   if(c.direct) {
      keys=keys.filter(k=>!["PBPPCHAN","XPIXSZ","YPIXSZ"].includes(k.name));
      keys.push(keyword("PBPPCHAN",c.direct),keyword("PBPPDB","CFA "+c.pattern),keyword("CFAOFFX",g.offset[0]),keyword("CFAOFFY",g.offset[1]));
      for(let k of ["XPIXSZ","YPIXSZ"]) if(Number(g.a[0].h[k])>0)keys.push(keyword(k,2*Number(g.a[0].h[k])));
   } else if (c.pattern) keys.push(keyword("PBPPDB","VNG "+c.pattern));
   if (!ch) return writeFits(path,im,keys);
   check(im.numberOfChannels===3,"RGB required");
   let mono=new Image(im.width,im.height);
   try {
      mono.setSamples(plane(im,"RGB".indexOf(ch)));
      writeFits(path,mono,keys);
   } finally { mono.free(); }
}
function integrate(paths,g,c,base,name) {
   phase("Coverage and input checks");
   let f=Object.assign({},g.a[0]);
   if(c.direct){f.w/=2;f.height/=2;}
   let channels=c.direct?1:c.pattern?3:f.n, size=f.w*f.height;
   let mask=new Float32Array(size).fill(1), sums=[];
   for (let j=0;j<channels;++j) sums.push(new Float64Array(size));
   for (let p of paths) {
      tick();
      pixels(p,0,(im,d,n)=>{
         check(n===1 && im.width===f.w && im.height===f.height && im.numberOfChannels===channels,"Image geometry mismatch");
         for (let j=0;j<channels;++j) {
            let selected=!c.channel || "RGB".indexOf(c.channel)===j;
            accumulate(sums[j],selected?mask:new Float32Array(size),plane(im,j));
         }
         check(mask.some(x=>x>0),"No common coverage after "+p);
      });
   }
   let valid=0;
   for (let x of mask) valid+=x;
   check(valid>0,"No valid pixels");
   g.coverage=valid/size;
   phase("Image integration");
   let ii=new ImageIntegration;
   configure(ii,{combination:ImageIntegration.Average,normalization:ImageIntegration.NoNormalization,
      weightMode:ImageIntegration.DontCare,rejection:ImageIntegration.NoRejection,
      rejectionNormalization:ImageIntegration.NoRejectionNormalization,
      clipLow:false,clipHigh:false,rangeClipLow:false,rangeClipHigh:false,
      largeScaleClipLow:false,largeScaleClipHigh:false,generateRejectionMaps:false,
      generateDrizzleData:false,generate64BitResult:false,generateIntegratedImage:true,
      closePreviousImages:false,subtractPedestals:false,evaluateSNR:false,useCache:false,inputHints:"top-down"});
   if(c.rejection) {
      check(paths.length>=8,"Sigma clipping requires at least 8 frames");
      configure(ii,{rejection:ImageIntegration.SigmaClip,clipLow:true,clipHigh:true,sigmaLow:3,sigmaHigh:3});
   }
   ii.images=paths.map(p=>[true,p,"",""]);
   console.writeln("Average / NoNormalization / DontCare / "+(c.rejection?"Sigma 3":"NoRejection")+", N="+paths.length);
   let old=ImageWindow.windows.map(w=>w.mainView.id);
   check(ii.executeGlobal(),"ImageIntegration failed");
   check(ii.integrationImageId && !old.includes(ii.integrationImageId),"Invalid integration image ID");
   let w=ImageWindow.windowById(ii.integrationImageId);
   check(!w.isNull,"Missing master");
   let maskImage=new Image(f.w,f.height);
   try {
      phase("Verify integrated pixels");
      let im=w.mainView.image;
      check(im.width===f.w && im.height===f.height && im.numberOfChannels===channels,"Incorrect master dimensions");
      g.delta=0;
      for (let j=0;j<channels;++j) if(!c.channel || "RGB".indexOf(c.channel)===j)
         if(!c.rejection) g.delta=Math.max(g.delta,verifyMean(sums[j],plane(im,j),paths.length,mask));
         else {
            let a=plane(im,j);
            for(let i=0;i<size;++i) if(mask[i]) g.delta=Math.max(g.delta,Math.abs(sums[j][i]/paths.length-a[i]));
         }
      phase("Write mask and master");
      maskImage.setSamples(mask);
      writeFits(base+"/Reports/"+name+"_mask.fits",maskImage,[keyword("MASKTYPE","VALID")]);
      saveScience(im,g,c,base+"/Unsolved/"+name+".fits");
   } finally { maskImage.free(); w.forceClose(); }
}
