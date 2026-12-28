function check(ok, msg) { if (!ok) throw new Error(msg); }
function utc(s) {
   if (!s) return null;
   let m = /^(\d{4}-\d\d-\d\d)[T ](\d\d:\d\d:\d\d)(\.\d+)?Z?$/.exec(s);
   check(m, "Expected an ISO UTC DATE-OBS value: "+s);
   let stamp = m[1]+"T"+m[2], t = Date.parse(stamp+"Z");
   check(isFinite(t) && new Date(t).toISOString().slice(0,19) === stamp, "Invalid date: "+s);
   return t + Number(m[3] || 0)*1000;
}
function iso(t) { return new Date(Math.round(t)).toISOString().slice(0,-1); }
function natural(a,b) {
   return a.localeCompare(b,"en",{numeric:true,sensitivity:"base"}) || a.localeCompare(b);
}
function frame(path,d,h,cfa) {
   let start = utc(h["DATE-OBS"]), exp = Number(h.EXPTIME || h.EXPOSURE);
   check(isFinite(exp) && exp>0, "Missing or invalid exposure");
   check(!h.TIMESYS || h.TIMESYS==="UTC", "TIMESYS must be UTC");
   check(!h.IMAGETYP || /light|science|object/i.test(h.IMAGETYP),"Not a light frame: "+h.IMAGETYP);
   check([1,3].indexOf(d.numberOfChannels)>=0,"Unsupported channel count");
   let folder = path.slice(0,path.lastIndexOf("/"));
   let group = path.match(/\/(GROUP_\d+)(?=\/)/i);
   let night = start===null ? "?" : iso(start-43200000).slice(0,10);
   let key = [folder,group && group[1],night,d.width,d.height,d.numberOfChannels,cfa,
      ...["OBJECT","FILTER","INSTRUME","TELESCOP","XBINNING","YBINNING","GAIN","OFFSET",
          "XPIXSZ","YPIXSZ","FOCALLEN","READMODE","BUNIT","EQMODE","SESSION","XBAYROFF","YBAYROFF"].map(k=>h[k])];
   let warn = [];
   if (start===null) warn.push("sorted by filename, timing unverified");
   if (!h.OBJECT || !h.FILTER) warn.push("missing target or filter");
   if (start!==null && h.JD && Math.abs((Number(h.JD)-2440587.5)*86400000-start)>1000)
      warn.push("JD differs from the start time");
   return {path,start,exp,h,cfa,w:d.width,height:d.height,n:d.numberOfChannels,
           key:JSON.stringify(key),warn};
}
function timing(a) {
   let total = a.reduce((s,f)=>s+f.exp,0);
   if (a.some(f=>f.start===null)) return {total};
   let start = Math.min(...a.map(f=>f.start)), end = Math.max(...a.map(f=>f.start+1000*f.exp));
   let avg = start+a.reduce((s,f)=>s+(f.start-start)+500*f.exp,0)/a.length;
   return {total,start,end,avg,span:(end-start)/1000,mjd:40587+avg/86400000};
}
function plan(frames,c) {
   let buckets = new Map(), seen = new Set(), groups = [];
   for (let f of frames) {
      let p = f.path.toLowerCase();
      if (seen.has(p)) continue;
      seen.add(p);
      if (!buckets.has(f.key)) buckets.set(f.key,[]);
      buckets.get(f.key).push(f);
   }
   for (let key of Array.from(buckets.keys()).sort(natural)) {
      let a=buckets.get(key), batch=[], total=0;
      a.sort((x,y)=>(x.start-y.start)||natural(x.path,y.path));
      function flush(reason) {
         if (!batch.length) return;
         let full = c.seconds ? total>=c.seconds : batch.length===c.count;
         let ok = batch.length>=c.min && (full || !!c.partial);
         let warnings = Array.from(new Set(batch.reduce((s,f)=>s.concat(f.warn),[])));
         groups.push({id:"G"+String(groups.length+1).padStart(4,"0"),a:batch,t:timing(batch),
            ok,reason:full?"complete":reason,warnings});
         batch=[]; total=0;
      }
      for (let f of a) {
         if (batch.length && f.start!==null) {
            let dt=f.start-batch[batch.length-1].start;
            if (dt===0 || dt>1000*c.gap) flush(dt?"gap":"duplicate timestamp");
            else if (f.start+1000*f.exp-batch[0].start>1000*c.span) flush("span");
         }
         batch.push(f); total+=f.exp;
         if (c.seconds ? total>=c.seconds : batch.length>=c.count) flush("threshold");
      }
      flush("end of series");
   }
   return groups;
}
