#define SETTINGS_MODULE "PBPP"
#define TITLE "PBPP"
#include <pjsr/astrometry/ImageSolverEngine.js>

function withSkyImage(path,fn) {
   let windows=ImageWindow.open(path,"","top-down non-interactive",true);
   try {
      check(windows.length===1,"Expected a single-image FITS file");
      return fn(windows[0]);
   } finally { for(let w of windows) w.forceClose(); }
}
function seedFor(f,c) {
   let h=f.h;
   let ra=Number(c.ra || h.RA), dec=Number(c.dec || h.DEC);
   let scale=Number(c.scale || 206.264806247*Number(h.XPIXSZ)/Number(h.FOCALLEN));
   return {ra,dec,scale:c.direct && !c.scale?2*scale:scale};
}
function localGaiaReady() {
   try {
      let gaia=new Gaia;
      gaia.command="get-info";gaia.dataRelease=Gaia.DataRelease_BestAvailable;
      return gaia.executeGlobal() && gaia.isValid;
   } catch(e){return false;}
}
function stellarShape(im) {
   let d=new StarDetector;
   d.fitPSF=false;
   let sources=ImageSolver.fittableSources(d.stars(im)).slice(0,200);
   let values=[];
   for(let p of PSF.fitStars(im,sources,PSFunction.Default)) if(p.isValid && p.sx>0 && p.sy>0){
      let ratio=Math.min(p.sx,p.sy)/Math.max(p.sx,p.sy);
      values.push(Math.sqrt(1-ratio*ratio));
   }
   values.sort((a,b)=>a-b);
   return values.length?values[Math.floor(values.length/2)]:undefined;
}
function solveMaster(path,dest,f,c,mask) {
   if(c.exportOnly && c.preserve) {
      let sources=ImageWindow.open(f.path,"","top-down non-interactive",true);
      try {
         let source=sources[f.index];
         if(source && source.hasAstrometricSolution) {
            let metadata=new AstrometricMetadata("PBPP");
            metadata.ExtractMetadata(source);
            if(metadata.ref_I_G && !(metadata.ref_I_G instanceof ReferSpline))
               return solveLinear(path,dest,f,c,mask,source,metadata);
         }
      } finally {for(let w of sources)w.forceClose();}
   }
   return solveLinear(path,dest,f,c,mask);
}
function solveLinear(path,dest,f,c,mask,original,originalMetadata) {
   let seed=seedFor(f,c);
   return withSkyImage(path,w=>{
      let engine=new ImageSolver;
      engine.interactive=false;
      engine.useDefaultSettings=true;
      engine.initialize(w,false);
      let cfg=engine.solverCfg, m=engine.metadata;
      cfg.distortionCorrection=false;
      cfg.catalogMode=c.online?CatalogMode.Automatic:CatalogMode.LocalXPSDServer;
      cfg.catalog="Gaia_XPSD";
      cfg.blindSolver=BlindSolverMode.Automatic;
      cfg.autoMagnitude=true;
      if (seed.ra>=0 && seed.ra<360 && Math.abs(seed.dec)<=90) {
         m.ra=seed.ra; m.dec=seed.dec; engine.userSeed.coordinates=true;
      }
      if (seed.scale>0 && isFinite(seed.scale)) {
         m.resolution=seed.scale/3600;
         m.useFocal=false;
         engine.userSeed.scale=true;
      }
      console.writeln("PBPP ImageSolver "+JSON.stringify(seed));
      if(!original) engine.solveImage(w);
      let solution=original || w, metadata=originalMetadata || engine.metadata;
      check(solution.hasAstrometricSolution,"No astrometric solution");
      let keys=w.keywords.filter(k=>!/^(SIMPLE|EXTEND|NAXIS\d*|BITPIX|BSCALE|BZERO|WCSSTAT|PBPPVER|CHECKSUM|DATASUM)$/.test(k.name));
      metadata.UpdateWCSKeywords(keys,true);
      keys.push(keyword("WCSSTAT","SOLVED"),keyword("PBPPVER",VERSION));
      let im=w.mainView.image, worst=0;
      // FITS pixel coordinates follow the order of the stored rows.
      keys=keys.filter(k=>!/^(CROTA|CDELT)/.test(k.name)).map(k=>{
         if(k.name==="CRPIX2") return keyword(k.name,im.height+1-Number(k.value));
         if(/^CD[12]_2$/.test(k.name)) return keyword(k.name,-Number(k.value));
         return k;
      });
      phase("Write and verify WCS");
      writeFits(dest,im,keys,false,tmp=>withSkyImage(tmp,b=>{
         check(b.hasAstrometricSolution,"Missing WCS after reopening");
         for(let u of [.05,.5,.95]) for(let v of [.05,.5,.95]) {
            let x=u*im.width,y=v*im.height, p=solution.imageToCelestial(x,y);
            let back=b.celestialToImage(p);
            worst=Math.max(worst,Math.hypot(back.x-x,back.y-y));
         }
         check(worst<.01,"WCS round-trip error of "+worst+" px");
      }));
      let center=solution.imageToCelestial(im.width/2,im.height/2);
      let eccentricity,seedStatus="NA";
      if(c.quality)phase("PSF diagnostics");
      if(c.quality) try{eccentricity=stellarShape(im);}catch(e){console.warningln("Eccentricity: "+e);}
      if(isFinite(seed.ra) && isFinite(seed.dec)) try{
         let point=solution.celestialToImage(new Point(seed.ra,seed.dec));
         let x=Math.floor(point.x),y=Math.floor(point.y);
         seedStatus="OUTSIDE";
         if(x>=0 && y>=0 && x<im.width && y<im.height)
            seedStatus=mask?pixels(mask,0,m=>m.sample(x,y)>0?"VALID":"MASKED"):"IN FIELD";
      }catch(e){console.warningln("Initial center: "+e);}
      return {eccentricity,seedStatus,stars:engine.numberOfDetectedStars,ra:center.x,dec:center.y,scale:metadata.resolution*3600,roundtrip:worst,
         fwhm:engine.brightStarsFWHM,catalog:original?"Original WCS":engine.catalogName};
   });
}
