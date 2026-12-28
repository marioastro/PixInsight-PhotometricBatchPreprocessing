// Bump when processing changes invalidate earlier results.
const PROCESSING_VERSION="0.5.0";
function stamp(path) {
   let f=new FileInfo(path);
   check(File.exists(path),"Missing file "+path);
   return [path,f.size,f.lastModified.getTime()];
}
function fingerprint(g,c) {
   let settings=Object.assign({},c);
   for(let k of ["resume","output","files","keep","recursive","input"]) delete settings[k];
   for(let k of ["convertOnly","objectName","filterName","photBand","refBand","aduScale","singleGain","effectiveGain","idealGain"])if(!settings[k])delete settings[k];
   if(settings.format==="native")delete settings.format;
   return JSON.stringify([PROCESSING_VERSION,settings,seedFor(g.a[0],c),g.a.map(f=>stamp(f.path)),[c.bias,c.dark,c.flat].filter(Boolean).map(stamp)]);
}
function reuse(g,c,key) {
   if(!c.resume) return null;
   let p=c.resume+"/Reports/"+g.id+".json";
   if(!File.exists(p)) return null;
   let old=JSON.parse(File.readTextFile(p));
   if(old.key!==key || !File.exists(old.output) || JSON.stringify(stamp(old.output))!==JSON.stringify(old.file)) return null;
   if(c.solve && !old.sky) return null;
   if(old.mask && !File.exists(old.mask)) return null;
   return old;
}
function prepareGroups(c,paths) {
   let frames=[],errors=[],seen=new Set(),previous={};
   if(c.exportOnly && c.solve && !c.convertOnly) {
      let folders=new Set(paths.map(p=>p.slice(0,p.lastIndexOf("/"))));
      for(let dir of folders) if(/\/Unsolved$/i.test(dir)){
         let m=dir.replace(/\/Unsolved$/i,"/Reports/manifest.json");
         if(File.exists(m)) try {
            for(let g of JSON.parse(File.readTextFile(m)).groups) previous[dir+"/"+g.id]=g;
         } catch(e) {console.warningln(String(e));}
      }
   }
   for(let path of paths){
      tick();
      if(seen.has(path.toLowerCase())) continue;
      seen.add(path.toLowerCase());
      try {
         check(c.exportOnly || !/[/\\]PBPP_Output[/\\]/i.test(path),"Excluded PBPP output");
         check(!/(_mask|\.partial)\.fits$/i.test(path),"Mask or incomplete file");
         let f=c.convertOnly?inspectFits(path):inspect(path,c.exportOnly);
         if(c.convertOnly){
            let x={h:f.h,n:f.n,bits:Number(f.h.BITPIX),cards:[]};
            adjustedCards(x,exportPlan(x,c),c);
         } else if(c.exportOnly && Number(f.h.BITPIX)===-32) {
            check(f.h.PBPPFMT!=="ADU32" && !/^ADU$/i.test(f.h.BUNIT||""),"Use FITS Export / Conversion for float ADU masters to avoid reader rescaling");
         }
         if(c.pattern) {
            check(f.n===1 && (!f.cfa || f.cfa===c.pattern),"Incompatible CFA");
            check(!(Number(f.h.XBAYROFF)||Number(f.h.YBAYROFF)),"Check the CFA offset");
         } else check(f.n===3 || !f.cfa,"Select a VNG pattern for raw CFA data");
         check(!(c.channel || c.split) || c.pattern || f.n===3,"Channel selection requires RGB or CFA data");
         check(c.exportOnly || f.exp<=c.span,"Exposure exceeds the time span");
         if(c.exportOnly) {
            let match=path.match(/^(.*)\/[^/]*_(G\d+)_\w+\.fits$/i);
            let old=match && previous[match[1]+"/"+match[2]];
            if(old && old.a[0].h.OBJECT===f.h.OBJECT && (old.a[0].h["DATE-OBS"] || "").slice(0,19)===(f.h["DATE-OBS"]||"").slice(0,19)) {
               for(let k of ["RA","DEC","XPIXSZ","FOCALLEN"]) if(!f.h[k]) f.h[k]=old.a[0].h[k];
            }
         }
         frames.push(f);
      } catch(e){errors.push({path,error:String(e)});}
   }
   let groups=c.exportOnly ? frames.map((f,i)=>({id:"E"+String(i+1).padStart(4,"0"),a:[f],ok:true,reason:"master",warnings:[]})) : plan(frames,c);
   if(c.split) {
      let planes=[];
      for(let g of groups) for(let channel of ["R","G","B"]) planes.push(Object.assign({},g,{channel,id:g.id+"_"+channel}));
      groups=planes;
   }
   return {groups,errors};
}
function runBatch(groups,config,errors) {
   let base=config.output+"/PBPP_Output/"+new Date().toISOString().replace(/\D/g,"");
   check(!File.directoryExists(base),"Output folder already exists");
   for(let dir of ["Reports","Temp","Unsolved","Stacks","Converted"]) File.createDirectory(base+"/"+dir);
   let report=base+"/Reports/", file=new File;
   File.writeTextFile(report+"manifest.json",JSON.stringify({version:VERSION,config,errors,groups},null,2));
   batchMonitor.open(report+"timings.csv");
   file.createForWriting(report+"results.csv");
   let count=0, failed=0, solved=0, reused=0;
   try {
      file.outTextLn(csv(["group","input","status","start_UTC","seconds","reference","coverage","delta_max","WCS","output","group_ms","notes","ra_deg","dec_deg","arcsec_px","roundtrip_error_px","FWHM_px","catalog","mask","stars","eccentricity","seed_position","format","multiplier","minimum","maximum","mean","median_sample","MAD_sample","zero_count","upper_count","max_rounding_error","OBJECT","FILTER","PHOTBAND","REFBAND","EGAIN","NCOMBINE","TOTALEXP","TELAPSE","DATE-AVG","MJD-AVG","time_check"]));
      for(let e of errors) file.outTextLn(csv(["",e.path,"SKIPPED","","","","","","","","",e.error]));
      for(let g of groups){
         if(batchMonitor.stop)break;
         let c=g.channel?Object.assign({},config,{channel:g.channel}):config;
         tick();
         let before=Date.now(), f=g.a[0], owned=[], status="EXCLUDED", note=g.reason, output="",sky=null,mask="";
         let name=c.exportOnly ? g.id+"_"+f.path.split("/").pop().replace(/\.[^.]+$/,"").replace(/[^\w.-]/g,"_") :
            ("PBPP_"+(f.h.OBJECT || "target")).replace(/[^\w-]/g,"_").slice(0,40)+"_"+
            (f.h["DATE-OBS"] || "NA").slice(0,10).replace(/\D/g,"")+"_"+g.id+"_"+(c.direct || c.channel || (c.pattern || f.n===3?"RGB":"MONO"));
         let label=c.objectName || f.h.OBJECT || "target";
         if(c.convertOnly || c.objectName) {
            let tag=label.replace(/[^a-zA-Z0-9_-]/g,"_").slice(0,40);
            let time=(f.h["DATE-OBS"]||"").replace(/[^0-9]/g,"").slice(0,17);
            let planeName=c.direct || c.channel || f.h.PBPPCHAN || (c.pattern||f.n===3?"RGB":"MONO");
            let originalGroup=c.convertOnly && /_(G[0-9]+)_/i.exec(f.path.split("/").pop());
            name="PBPP_"+tag+"_"+time+"_"+(originalGroup?originalGroup[1]+"_":"")+g.id+"_"+planeName.replace(/[^a-zA-Z0-9_-]/g,"_");
         }
         let dir=base+"/Temp/"+g.id, numeric=null;
         let custom=!!(c.convertOnly || (c.format && c.format!=="native") || c.objectName || c.filterName ||
            c.photBand || c.refBand || c.singleGain || c.effectiveGain || c.idealGain);
         console.writeln(g.id+" / "+groups.length+" "+name);
         if(g.ok) try {
            batchMonitor.group(g);
            phase("Check inputs");
            let key=fingerprint(g,c), old=reuse(g,c,key);
            if(old){
               output=old.output;sky=old.sky;numeric=old.numeric;mask=old.mask;g.ref=old.ref;g.coverage=old.coverage;g.delta=old.delta;
               status="REUSED"; ++reused;
            }else{
               let path=base+"/Unsolved/"+name+".fits";
               if(c.convertOnly){
                  phase("Convert FITS and verify WCS");
                  let dest=base+"/Converted/"+name+".fits";
                  numeric=convertFits(f.path,dest,c);
                  output=dest;sky=numeric.sky;status="ACCEPTED";
               }else{
                  if(c.exportOnly) {phase("Export FITS");pixels(f.path,f.index,im=>saveScience(im,g,c,path));}
                  else {
                     File.createDirectory(dir);
                     integrate(align(g,c,dir,owned),g,c,base,name);
                     mask=report+name+"_mask.fits";
                  }
                  output=path; status="ACCEPTED";
                  if(c.solve) {
                     tick();
                     let dest=base+(custom?"/Temp/":"/Stacks/")+name+".fits";
                     try {
                        phase("Plate solving");
                        sky=solveMaster(path,dest,f,c,mask);
                        output=dest;
                     }catch(e){batchMonitor.end(true);note+=" | Solver: "+e; console.warningln(note);}
                  }
                  if(custom) {
                     phase("Convert FITS and verify WCS");
                     let dest=base+(sky?"/Stacks/":"/Unsolved/")+name+".fits";
                     if(!sky){
                        let staged=base+"/Temp/"+name+"_native.fits";
                        File.move(path,staged);output=staged;
                     }
                     numeric=convertFits(output,dest,Object.assign({},c,{fromPipeline:true}));
                     output=dest;
                  }
                  phase("Finalize output");
                  if(sky) try { File.move(path,base+"/Temp/"+name+"_preWCS.fits"); }catch(e){note+=" pre-WCS copy left in Unsolved: "+e;}
                  if(!c.keep && (!c.solve || sky)) try {
                     for(let p of owned) File.remove(p);
                     if(!c.exportOnly) File.removeDirectory(dir);
                  }catch(e){note+=" temporary files remaining: "+e;}
               }
            }
            phase("Save checkpoint");
            File.writeTextFile(report+g.id+".json",JSON.stringify({key,output,numeric,file:stamp(output),sky,mask,ref:g.ref,coverage:g.coverage,delta:g.delta}));
            ++count; if(sky) ++solved;
         }catch(e){
            status="ERROR"; output="";sky=null;note=String(e); ++failed;console.criticalln(g.id+" "+note);
         }
         if(g.ok)batchMonitor.complete(status,sky,c.solve);
         let q=sky || {},z=numeric||{},s=z.stats||{},h=z.h||{};
         for(let item of g.a) file.outTextLn(csv([g.id,item.path,status,item.h["DATE-OBS"],item.exp || item.h.EXPTIME,
            c.exportOnly?"":g.ref || f.path,g.coverage,g.delta,output?(sky?"SOLVED":"UNSOLVED"):"",output,Date.now()-before,note+" "+g.warnings.join(" "),
            q.ra,q.dec,q.scale,q.roundtrip,q.fwhm,q.catalog,mask,q.stars,q.eccentricity,q.seedStatus,z.format,z.multiplier,s.min,s.max,s.mean,s.background,s.mad,s.zeros,s.full,s.worst,h.OBJECT,h.FILTER,h.PHOTBAND,h.REFBAND,h.EGAIN,h.NCOMBINE,h.TOTALEXP,h.TELAPSE,h["DATE-AVG"],h["MJD-AVG"],numeric?timeCheck(h):""]));
      }
   } finally { file.close(); }
   return count+" masters, "+solved+" solved, "+(count-solved)+" without WCS, "+failed+" errors, "+reused+" reused.\n"+base;
}
