// Read FITS storage directly. Never ask an image reader to stretch floating-point ADU.
function fitsBlock(n){return Math.ceil(n/2880)*2880;}
function cardKey(s){return s.slice(0,8).trim();}
function fitsCard(k,v) {
   let val=typeof v==="string"?"'"+v.replace(/'/g,"''").padEnd(8)+"'":String(v).padStart(20);
   check(k.length<=8 && val.length<=70 && /^[ -~]+$/.test(val),"Invalid FITS value for "+k);
   return (k.padEnd(8)+"= "+val).padEnd(80);
}
function fitsHeader(bytes,length) {
   let h=Object.create(null),cards=[],end=0;
   for(let pos=0;pos+80<=bytes.length;pos+=80) {
      let s=String.fromCharCode(...bytes.subarray(pos,pos+80)), k=cardKey(s);
      if(k==="END"){end=fitsBlock(pos+80);break;}
      cards.push(s);
      if(s[8]!=="=" || !k)continue;
      let raw=s.slice(10).trim(),q=/^'((?:[^']|'')*)'/.exec(raw);
      h[k]=q?q[1].replace(/''/g,"'").trim():raw.split("/")[0].trim();
   }
   check(end && cardKey(cards[0])==="SIMPLE" && h.SIMPLE==="T","Invalid primary FITS header");
   let w=Number(h.NAXIS1),height=Number(h.NAXIS2),n=Number(h.NAXIS)===2?1:Number(h.NAXIS3);
   let bits=Number(h.BITPIX),size=w*height*n;
   check([2,3].includes(Number(h.NAXIS)) && [1,3].includes(n) && w>0 && height>0 && Number.isSafeInteger(size),"Expected mono or RGB FITS");
   check((bits===16 || bits===-32) && h.BLANK===undefined && !h.ZIMAGE && h.GROUPS!=="T","Unsupported FITS representation");
   check(end+fitsBlock(size*Math.abs(bits)/8)===length,"Expected one complete FITS image without extensions");
   let scale=Number(h.BSCALE||1),zero=Number(h.BZERO||0);
   check(scale===1 && zero===(bits===16?32768:0),"Unsupported BSCALE or BZERO");
   return {h,cards,w,height,n,bits,size,end};
}
function inspectFits(path) {
   check(/\.(fit|fits|fts)$/i.test(path),"Conversion requires FITS input");
   let file=new File;
   file.openForReading(path);
   try {
      let x=fitsHeader(file.read(DataType.ByteArray,Math.min(file.size,2880*64)).toUint8Array(),file.size);
      check(!x.h.MASKTYPE && (!x.h.BAYERPAT || x.n===3),"Select integrated masters, not masks or raw CFA");
      return {path,h:x.h,w:x.w,height:x.height,n:x.n,warn:[]};
   } finally {file.close();}
}
function exportPlan(x,c) {
   let h=x.h,format=c.format||"native";
   check(["native","uint16","adu"].includes(format),"Unknown FITS format");
   let adu=!c.fromPipeline && (x.bits===16 || h.PBPPFMT==="ADU32" || /^ADU$/i.test(h.BUNIT||""));
   let factor=Number(c.aduScale || h.PBPPSCL || (x.bits===16?65535:0));
   let need=adu!==(format!=="native");
   if(need)check(factor>0 && isFinite(factor),"Enter a verified ADU scale before converting between normalized samples and ADU");
   if(h.PBPPSCL && c.aduScale)check(Number(h.PBPPSCL)===factor,"ADU scale conflicts with the file");
   if(!adu && !c.fromPipeline && format!=="native")check(!h.BUNIT || /^(normalized|relative|1)$/i.test(h.BUNIT),"Unknown source BUNIT");
   return {format,adu,factor,mult:need?(adu?1/factor:factor):1,bits:format==="uint16"?16:-32};
}
function adjustedCards(x,p,c) {
   let h=x.h,changes=new Map,remove=new Set(["CHECKSUM","DATASUM","DATAMIN","DATAMAX"]);
   let put=(k,v)=>changes.set(k,fitsCard(k,v));
   function override(k,old,v) {
      if(v && v!==h[k]){
         if(h[k] && !h[old])put(old,h[k]);
         put(k,v);
      }
   }
   put("BITPIX",p.bits);put("BSCALE",1);put("BZERO",p.bits===16?32768:0);
   put("PBPPVER",VERSION);put("PBPPFMT",p.format==="native"?"NATIVE":p.format==="adu"?"ADU32":"UINT16");
   if(p.factor)put("PBPPSCL",p.factor);
   if(h.BUNIT && !h.ORIGUNIT && (p.format!=="native" || p.adu))put("ORIGUNIT",h.BUNIT);
   if(p.format!=="native")put("BUNIT","ADU");
   else if(p.adu)remove.add("BUNIT");
   override("OBJECT","ORIGOBJ",c.objectName);
   override("FILTER","ORIGFILT",c.filterName);
   if(/^T[GRB]$/.test(c.photBand) && (x.n===3 || h.PBPPCHAN==="RGB"))throw Error("Select a single plane for instrumental bands");
   let band=c.photBand==="Auto"?({G:"TG",G1:"TG",G2:"TG",B:"TB",R:"TR"})[h.PBPPCHAN]:c.photBand;
   if(band) {
      let expected={G:"TG",G1:"TG",G2:"TG",B:"TB",R:"TR"}[h.PBPPCHAN];
      check(!expected || band===expected,"Instrumental band does not match PBPPCHAN");
      put("PHOTBAND",band);
   }
   if(c.refBand)put("REFBAND",c.refBand);
   let single=Number(c.singleGain),effective=Number(c.effectiveGain);
   if(c.singleGain){check(single>0 && isFinite(single),"Invalid single gain");put("PBPPEGS",single);}
   if(c.idealGain) {
      check(single>0 && !c.effectiveGain && Number.isInteger(+h.NCOMBINE) && +h.NCOMBINE>0 &&
         !h.PBPPDB && !h.PBPPREJ && !h.PBPPCAL && !h.PBPPCHAN && c.convertOnly,
         "Ideal gain requires a confirmed independent mean without resampling, CFA, clipping or calibration");
      effective=single*Number(h.NCOMBINE);
   }
   if(c.effectiveGain || c.idealGain) {
      check(effective>0 && isFinite(effective) && p.format!=="native","Effective gain requires ADU output and a positive value");
      if(h.EGAIN && !h.ORIGEGAI)put("ORIGEGAI",h.EGAIN);
      put("EGAIN",effective);put("PBPPGM",c.idealGain?"IDEAL":"MANUAL");
   }else if(h.EGAIN && p.mult!==1){
      if(!h.ORIGEGAI)put("ORIGEGAI",h.EGAIN);
      remove.add("EGAIN");remove.add("PBPPGM");
   }
   let cards=[];
   for(let s of x.cards) {
      let k=cardKey(s);
      if(remove.has(k))continue;
      if(changes.has(k)){
         check(!s.match(/&'\s*$/),"Cannot replace a continued FITS value");
         cards.push(changes.get(k));changes.delete(k);
      }else cards.push(s);
   }
   cards.push(...changes.values(),("HISTORY PBPP "+VERSION+" export "+p.format+" x"+p.mult).padEnd(80),"END".padEnd(80));
   let header=cards.join("");
   return header.padEnd(fitsBlock(header.length));
}
function encodeFits(bytes,c) {
   let x=fitsHeader(bytes,bytes.length),p=exportPlan(x,c),header=adjustedCards(x,p,c);
   let out=new Uint8Array(header.length+fitsBlock(x.size*Math.abs(p.bits)/8));
   for(let i=0;i<header.length;++i)out[i]=header.charCodeAt(i);
   let src=new DataView(bytes.buffer,bytes.byteOffset+x.end),dst=new DataView(out.buffer,header.length);
   let min=Infinity,max=-Infinity,worst=0,sum=0,zeros=0,full=0,sample=[];
   let stride=Math.max(1,Math.floor(x.size/32768));
   for(let i=0;i<x.size;++i) {
      let v=x.bits===16?src.getInt16(2*i,false)+32768:src.getFloat32(4*i,false);
      let value=v*p.mult;
      if(!isFinite(value) || (!p.adu && (v<0 || v>1)) || (p.format==="native" && (value<0 || value>1)) ||
         (p.bits===16 && (value<0 || value>65535))) throw Error("Out of range at sample "+i+". No clipping applied.");
      let y=p.bits===16?Math.round(value):Math.fround(value);
      if(!isFinite(y))throw Error("Float overflow");
      if(p.bits===16)dst.setInt16(i*2,y-32768,false);else dst.setFloat32(i*4,y,false);
      worst=Math.max(worst,Math.abs(y-value));
      min=Math.min(min,y);max=Math.max(max,y);sum+=y;
      if(y===0)++zeros;
      if(y===(p.format==="native"?1:65535))++full;
      if(i%stride===0)sample.push(y);
   }
   function median(a){a.sort((a,b)=>a-b);return a[Math.floor(a.length/2)];}
   let background=median(sample),mad=median(sample.map(v=>Math.abs(v-background)));
   return {out,x,p,stats:{min,max,mean:sum/x.size,background,mad,zeros,full,worst}};
}

function checkExportWCS(src,dest,x) {
   let h=x.h;
   if(!h.CTYPE1 && !h.CTYPE2 && !h.CRVAL1 && !h.CRPIX1 && h.WCSSTAT!=="SOLVED")return null;
   check(h.CTYPE1 && h.CTYPE2 && ["CRVAL1","CRVAL2","CRPIX1","CRPIX2"].every(k=>Number.isFinite(Number(h[k]))),"Incomplete celestial WCS");
   return withSkyImage(src,a=>withSkyImage(dest,b=>{
      check(a.hasAstrometricSolution && b.hasAstrometricSolution,"Cannot validate FITS WCS");
      let worst=0;
      for(let u of [.05,.5,.95])for(let v of [.05,.5,.95]){
         let i=x.w*u,j=x.height*v,p=a.imageToCelestial(i,j),q=b.celestialToImage(p);
         worst=Math.max(worst,Math.hypot(q.x-i,q.y-j));
      }
      check(worst<.01,"WCS changed during conversion");
      let center=b.imageToCelestial(x.w/2,x.height/2);
      return {ra:center.x,dec:center.y,roundtrip:worst,catalog:"Preserved WCS"};
   }));
}
function convertFits(src,dest,c) {
   let tmp=dest.replace(/\.fits$/i,".partial.fits");
   check(tmp!==dest && !File.exists(dest) && !File.exists(tmp),"Destination exists");
   let {out,x,p,stats}=encodeFits(File.readFile(src).toUint8Array(),c);
   File.writeFile(tmp,out);
   let bytes=File.readFile(tmp).toUint8Array();
   check(bytes.length===out.length,"Truncated output");
   for(let i=0;i<bytes.length;++i)if(bytes[i]!==out[i])throw Error("FITS readback mismatch");
   let y=fitsHeader(bytes,bytes.length);
   check(y.bits===p.bits && y.size===x.size,"FITS format mismatch");
   let sky=checkExportWCS(src,tmp,x);
   File.move(tmp,dest);
   return {sky,stats,h:y.h,format:p.format,multiplier:p.mult};
}

function timeCheck(h){
   let problems=[];
   try {
      let a=utc(h["DATE-OBS"]),b=utc(h["DATE-END"]),m=utc(h["DATE-AVG"]);
      if([a,b,m].includes(null))problems.push("Missing UTC dates");
      else {
         if(!(a<=m && m<=b))problems.push("Date order");
         if(!(Math.abs((b-a)/1000-Number(h.TELAPSE))<.002))problems.push("TELAPSE");
         if(!(Math.abs((m/86400000+40587-Number(h["MJD-AVG"]))*86400)<.002))problems.push("MJD-AVG");
         if(h["JD-AVG"] && !(Math.abs((m/86400000+2440587.5-Number(h["JD-AVG"]))*86400)<.002))problems.push("JD-AVG");
      }
      if(h.TIMESYS!=="UTC")problems.push("TIMESYS");
      if(!(Number(h.EXPTIME)>0 && Number(h.EXPTIME)===Number(h.TOTALEXP)))problems.push("Exposure");
      if(!(Number.isInteger(Number(h.NCOMBINE)) && Number(h.NCOMBINE)>0))problems.push("NCOMBINE");
   } catch(e){problems.push("Invalid dates");}
   return problems.join(" / ") || "OK";
}
