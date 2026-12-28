function tick() {
   CoreApplication.processEvents();
   check(!console.abortRequested,"Canceled");
}
function scan(root,recursive) {
   let paths=[], seen=new Set();
   function walk(dir) {
      tick();
      let key=dir.toLowerCase();
      if (seen.has(key)) return;
      seen.add(key);
      let ff=new FileFind;
      if (ff.begin(dir+"/*")) {
         do {
            let name=ff.name, path=dir+"/"+name;
            if (/^(\.|\.\.|PBPP_Output|Temp)$/i.test(name) || ff.isSymbolicLink || ff.isReparsePoint) continue;
            if (ff.isDirectory) { if (recursive) walk(path); }
            else if (/\.(fit|fits|fts|xisf)$/i.test(name)) paths.push(path);
         } while (ff.next());
         ff.end();
      }
   }
   walk(root);
   return paths.sort(natural);
}
function inputFile(path,fn,bottom) {
   let fmt=new FileFormat(/\.xisf$/i.test(path)?".xisf":".fits",true,false);
   let file=new FileFormatInstance(fmt);
   try {
      let ds=file.open(path,(bottom?"bottom-up":"top-down")+" non-interactive");
      check(ds && ds.length,"Unable to read "+path);
      return fn(file,ds,fmt);
   } finally { if (file.isOpen) file.close(); }
}
function inspect(path,exportOnly) {
   return inputFile(path,(file,ds,fmt)=>{
      let index=0;
      if (ds.length>1) {
         let found=[];
         ds.forEach((d,i)=>{if (/^MasterLight(?:_|$)/i.test(d.id) && !/reject|map|weight/i.test(d.id)) found.push(i);});
         check(exportOnly && found.length===1,"Use Existing masters with exactly one MasterLight ID");
         index=found[0]; file.selectedImageIndex=index;
      }
      let h={};
      for (let k of file.keywords) h[k.name.toUpperCase()]=String(k.strippedValue).trim();
      let pattern=fmt.canStoreColorFilterArrays ? (file.colorFilterArray || [])[0] : "";
      let cfa=String(h.BAYERPAT || h.CFAPAT || pattern || "").toUpperCase();
      check(!pattern || pattern===cfa,"Conflicting CFA patterns");
      if (exportOnly) {
         check(!/reject|weightmap/i.test(ds[index].id || ""),"Map excluded");
         check(ds[index].numberOfChannels===3 || !cfa,"Cannot export a raw CFA mosaic");
         return {path,index,h,n:ds[index].numberOfChannels,w:ds[index].width,height:ds[index].height,warn:[]};
      }
      return frame(path,ds[0],h,cfa);
   });
}
function pixels(path,index,fn,bottom) {
   return inputFile(path,(file,ds)=>{
      file.selectedImageIndex=index;
      let im=new Image;
      try {
         check(file.readImage(im),"Failed to read pixels: "+path);
         return fn(im,ds[index],ds.length);
      } finally { im.free(); }
   },bottom);
}
function plane(im,c) { return im.toFloat32Array(0,0,im.width,im.height,c); }
function writeFits(path,im,keywords,bottom,verify) {
   let tmp=path.replace(/\.fits$/,".partial.fits");
   check(!File.exists(path) && !File.exists(tmp),"File already exists");
   let out=new FileFormatInstance(new FileFormat(".fits",false,true));
   try {
      check(out.create(tmp,(bottom?"bottom-up":"top-down")+" non-interactive"),"Failed to create FITS file");
      let opt=new ImageDescription;
      opt.bitsPerSample=32; opt.ieeefpSampleFormat=true;
      check(out.setOptions(opt),"Float32 format unavailable");
      out.keywords=keywords;
      check(out.writeImage(im) && !out.wasLossyWrite,"FITS write failed or used lossy compression");
   } finally { if (out.isOpen) out.close(); }
   pixels(tmp,0,(back,d,count)=>{
      check(count===1 && d.bitsPerSample===32 && d.ieeefpSampleFormat &&
         d.width===im.width && d.height===im.height && d.numberOfChannels===im.numberOfChannels,
         "FITS validation failed after reopening");
      for (let c=0;c<im.numberOfChannels;++c) {
         let a=plane(im,c), b=plane(back,c);
         for (let i=0;i<a.length;++i)
            check(isFinite(a[i]) && a[i]===b[i],"Changed or nonfinite FITS pixel");
      }
   },bottom);
   if(verify) verify(tmp);
   File.move(tmp,path);
}
function keyword(key,v,comment) {
   return new FITSKeyword(key,typeof v==="string" ? "'"+v.replace(/'/g,"''")+"'" : String(v),comment || "");
}
function headers(g,channel) {
   let h=g.a[0].h, t=g.t, keys=[];
   let copy=["OBJECT","FILTER","INSTRUME","TELESCOP","OBSERVER","SITELAT","SITELONG","SITEELEV",
      "RA","DEC","XBINNING","YBINNING","XPIXSZ","YPIXSZ","FOCALLEN","BUNIT","GAIN","OFFSET","EQMODE"];
   if (!t) copy=copy.concat(["DATE-OBS","DATE-AVG","DATE-END","MJD-AVG","EXPTIME","TOTALEXP","NCOMBINE","TIMESYS","TELAPSE","PBPPDB","PBPPCAL","PBPPREJ"]);
   for (let k of copy) if (h[k]!==undefined)
      keys.push(keyword(k,/^(OBJECT|FILTER|INSTRUME|TELESCOP|OBSERVER|BUNIT)$/.test(k) || !isFinite(Number(h[k])) ? h[k] : Number(h[k])));
   keys.push(keyword("PBPPVER",VERSION),keyword("WCSSTAT","UNSOLVED"),keyword("PBPPCHAN",channel));
   if (t) {
      keys.push(keyword("NCOMBINE",g.a.length),keyword("TOTALEXP",t.total),keyword("EXPTIME",t.total,"Total seconds, pixel values averaged"));
      if (t.start!==undefined) keys.push(keyword("TIMESYS","UTC"),keyword("DATE-OBS",iso(t.start)),
         keyword("DATE-END",iso(t.end)),keyword("DATE-AVG",iso(t.avg)),keyword("MJD-AVG",t.mjd),keyword("TELAPSE",t.span));
   }
   keys.push(new FITSKeyword("HISTORY","",t?"PBPP uniform mean, no normalization or rejection. See mask.":"PBPP export. Original timing unverified."));
   return keys;
}
function csv(values) {
   return values.map(v=>'"'+String(v===undefined?"":v).replace(/"/g,'""')+'"').join(",");
}
