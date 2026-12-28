function calibrationInput(path,dir,id,owned) {
   if(/\.xisf$/i.test(path))return path;
   let dest=dir+"/"+id+".xisf";
   check(!File.exists(dest),"Conversion already exists "+dest);
   inputFile(path,(file,ds)=>{
      check(ds.length===1,"Expected one image");
      let im=new Image, out=new FileFormatInstance(new FileFormat(".xisf",false,true));
      try {
         let keys=file.keywords;
         check(file.readImage(im),"Failed to read calibration frame "+path);
         check(out.create(dest,"non-interactive"),"Failed to create XISF");
         let opt=new ImageDescription;
         opt.bitsPerSample=32;opt.ieeefpSampleFormat=true;
         check(out.setOptions(opt),"Could not set XISF float32 format");
         out.setImageId(id);
         out.keywords=keys.filter(k=>!/^(SIMPLE|EXTEND|NAXIS\d*|BITPIX|BSCALE|BZERO|CHECKSUM|DATASUM)$/.test(k.name));
         check(out.writeImage(im),"Failed to write XISF");
      } finally {if(out.isOpen)out.close();im.free();}
   });
   owned.push(dest);
   return dest;
}
function calibrate(g,c,dir,owned) {
   let paths=g.a.map(f=>f.path);
   if (!c.bias && !c.dark && !c.flat) return paths;
   let ic=new ImageCalibration;
   configure(ic,{outputDirectory:dir,outputExtension:".xisf",outputPostfix:"_c",
      inputHints:"top-down",outputSampleFormat:ImageCalibration.f32,
      optimizeDarks:false,calibrateBias:false,calibrateDark:!!c.bias,calibrateFlat:false,
      outputPedestalMode:ImageCalibration.OutputPedestal_Literal,outputPedestal:0,
      evaluateNoise:false,evaluateSignal:false,overwriteExistingFiles:false,
      onError:ImageCalibration.Continue,enableCFA:!!c.pattern,separateCFAFlatScalingFactors:!!c.pattern});
   if(c.pattern) ic.cfaPattern=Debayer[c.pattern];
   for(let kind of ["Bias","Dark","Flat"]) {
      let path=c[kind.toLowerCase()];
      ic["master"+kind+"Enabled"]=!!path;
      if(!path) continue;
      check(!paths.some(p=>p.toLowerCase()===path.toLowerCase()),"Calibration master is also listed as a light");
      inputFile(path,(file,ds)=>{
         let h={};
         for(let k of file.keywords) h[k.name]=String(k.strippedValue).trim();
         check(ds.length===1 && ds[0].width===g.a[0].w && ds[0].height===g.a[0].height &&
            ds[0].numberOfChannels===g.a[0].n,"Incompatible master geometry for "+kind);
         for(let key of ["XBINNING","YBINNING","INSTRUME","GAIN","OFFSET","BAYERPAT"].concat(kind==="Flat"?["FILTER"]:[]))
            check(!h[key] || !g.a[0].h[key] || h[key]===g.a[0].h[key],kind+" mismatch for "+key);
         if(kind==="Dark") check(g.a.every(f=>f.exp===Number(h.EXPTIME || h.EXPOSURE)),"Dark exposure does not match the lights");
         if(h.IMAGETYP) check(h.IMAGETYP.toLowerCase().includes(kind.toLowerCase()),"Incorrect master type for "+kind);
      });
      ic["master"+kind+"Path"]=calibrationInput(path,dir,"Master"+kind,owned);
   }
   paths=paths.map((p,i)=>calibrationInput(p,dir,"Light_"+i,owned));
   ic.targetFrames=paths.map(p=>[true,p]);
   check(ic.executeGlobal(),"ImageCalibration failed");
   return products(ic.outputData,paths.length,dir,owned,paths);
}
function referenceIndex(g,c) {
   if(c.reference===1) return Math.floor(g.a.length/2);
   if(c.reference===2) {
      let best=-1,index=0;
      g.a.forEach((f,i)=>{
         let contrast=pixels(f.path,0,im=>{
            let a=plane(im,im.numberOfChannels===3?1:0), sum=0,n=0;
            for(let j=2*im.width;j<a.length;j+=97) if(a[j]>0 && a[j]<1) {
               sum+=Math.abs(a[j]-a[j-2*im.width]); ++n;
            }
            return n?sum/n:0;
         });
         if(contrast>best){best=contrast;index=i;}
      });
      return index;
   }
   return 0;
}

// Separate photosites, never add or interpolate the two green grids.
function cfaPlane(a,width,height,pattern,channel) {
   check(width%2===0 && height%2===0,"Direct CFA extraction requires even dimensions");
   let index=channel==="G2"?pattern.lastIndexOf("G"):pattern.indexOf(channel[0]);
   check(index>=0,"CFA plane unavailable");
   let dx=index%2,dy=index>>1,b=new Float32Array(width*height/4),k=0;
   for(let y=dy;y<height;y+=2) for(let x=dx;x<width;x+=2) b[k++]=a[y*width+x];
   return {samples:b,dx,dy};
}
function extractCFA(paths,g,c,dir,owned) {
   return paths.map((path,i)=>{
      tick();
      return pixels(path,0,im=>{
         check(im.numberOfChannels===1,"Expected a raw CFA mosaic");
         let p=cfaPlane(plane(im,0),im.width,im.height,c.pattern,c.direct);
         let mono=new Image(im.width/2,im.height/2),dest=dir+"/plane_"+i+".fits";
         g.offset=[p.dx,p.dy];
         try {
            mono.setSamples(p.samples);
            writeFits(dest,mono,[keyword("EXPTIME",g.a[i].exp),keyword("PBPPCHAN",c.direct)]);
            owned.push(dest);
            return dest;
         }finally{mono.free();}
      });
   });
}
