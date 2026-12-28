class PBPPDialog extends Dialog {
   constructor() {
   super();
   let tips=pbppTips();
   let d=this, selected=[], signature="";
   d.windowTitle="PBPP "+VERSION+"   |   PhotometricBatchPreprocessing";
   d.sizer=new VerticalSizer;
   d.sizer.margin=12; d.sizer.spacing=7;
   function row() {
      let r=new HorizontalSizer;
      r.spacing=6; d.sizer.add(r); return r;
   }
   function label(r,s) { let l=new Label(d); l.text=s; r.add(l); }
   function button(r,s,fn) {
      let b=new PushButton(d); b.text=s; b.toolTip=tips.get(s)||""; b.onClick=fn; r.add(b); return b;
   }
   function box(r,s) { let b=new CheckBox(d); b.text=s; b.toolTip=tips.get(s)||""; r.add(b); return b; }
   function choose(r,items) {
      let b=new ComboBox(d); items.forEach(s=>b.addItem(s)); b.toolTip=tips.get(items[0])||""; r.add(b); return b;
   }
   function spin(r,s,value,min,max) {
      label(r,s); let b=new SpinBox(d); b.toolTip=tips.get(s); b.minValue=min; b.maxValue=max; b.value=value; r.add(b); return b;
   }
   function folder(title) {
      let r=row(), edit=new Edit(d);
      edit.toolTip=tips.get(title);r.add(edit,100);
      button(r,title,()=>{
         let picker=new GetDirectoryDialog;
         if (picker.execute()) {
            edit.text=picker.directoryPath;
            if (edit===src) {selected=[];fileLabel.text=""; if (!dest.text) dest.text=edit.text;}
         }
      });
      return edit;
   }
   label(row(),"PBPP   •   Linear photometry   |   FITS export   |   Independent plate solving");
   let src=folder("Input folder…"), dest=folder("Output folder…");
   let r=row();
   button(r,"Select files…",()=>{
      let p=new OpenFileDialog;
      p.multipleSelections=true;
      p.filters=[["Light","*.fit","*.fits","*.fts","*.xisf"]];
      if (p.execute()) {
         selected=p.filePaths;
         src.text=selected[0].slice(0,selected[0].lastIndexOf("/"));
         if (!dest.text) dest.text=src.text;
         fileLabel.text=selected.length+" selected";
      }
   });
   let fileLabel=new Label(d); r.add(fileLabel);
   button(r,"Use folder",()=>{selected=[];fileLabel.text="";});
   let recurse=box(r,"Include subfolders"), keep=box(r,"Keep temporary files");
   r.addStretch();
   let mode=choose(r,["Stack light frames","Existing masters","FITS Export / Conversion"]);
   r=row();
   let count=spin(r,"Frames",12,3,999), min=spin(r,"Minimum",8,3,999),
       seconds=spin(r,"Duration (s, 0 = frame count)",0,0,86400), gap=spin(r,"Max gap (s)",30,1,86400),
       span=spin(r,"Max span (s)",180,1,86400);
   r=row();
   let partial=box(r,"Include partial groups");
   let patterns=["","GRBG","RGGB","BGGR","GBRG"];
   let color=choose(r,["Mono / debayered RGB"].concat(patterns.slice(1).map(x=>"VNG "+x)));
   let ch=choose(r,["All channels","R","G","B","CFA R","CFA G1","CFA G2","CFA B","Separate R, G, B"]), interp=choose(r,["Bicubic B-Spline","Auto"]);
   r=row();
   let solve=box(r,"Plate solve each FITS"); solve.checked=true;
   let catalog=choose(r,["Local Gaia","Automatic (online allowed)"]);
   let ref=choose(r,["First frame","Middle frame","High contrast (test)"]);
   let reject=box(r,"Sigma clip (test)");
   let quality=box(r,"PSF");
   function field(r,title,n) {
      label(r,title); let e=new Edit(d); e.toolTip=tips.get(title);e.setMinWidth(n); r.add(e,10);return e;
   }
   r=row();
   let ra=field(r,"RA °",65),dec=field(r,"Dec °",65),scale=field(r,"Scale ″/px",60);
   let preserve=box(r,"Keep existing linear WCS");preserve.checked=true;
   let cal={};
   function master(kind,title) {
      let e=new Edit(d); e.readOnly=true;
      e.toolTip=tips.get(title);
      button(r,title,()=>{
         let picker=new OpenFileDialog;
         if(picker.execute()) e.text=picker.filePath;
      });
      r.add(e,10); cal[kind]=e;
   }
   r=row();label(r,"Optional calibration");
   master("bias","Bias…");master("dark","Dark…");master("flat","Flat…");
   button(r,"Clear",()=>{for(let k in cal) cal[k].text="";});
   r=row();
   let resume=new Edit(d); resume.readOnly=true;
   button(r,"Resume from…",()=>{
      let p=new GetDirectoryDialog;
      if(p.execute()) {
         try {
            let folder=p.directoryPath.replace(/\\/g,"/");
            let old=JSON.parse(File.readTextFile(folder+"/Reports/manifest.json"));
            check([VERSION,"0.7.0","0.6.0","0.5.1",PROCESSING_VERSION].includes(old.version),"Resume requires the same processing version. For 0.1.1, select Existing masters and open the Unsolved folder.");
            apply(old.config); resume.text=folder;
         }catch(e){new MessageBox(String(e),"PBPP").execute();}
      }
   });
   r.add(resume,30); button(r,"New run",()=>resume.text="");
   button(r,"Seestar S50",()=>{
      mode.currentItem=0;updateMode(0);count.value=12;min.value=8;seconds.value=0;gap.value=120;span.value=450;
      color.currentItem=1;ch.currentItem=2;interp.currentItem=0;partial.checked=false;
      ref.currentItem=0;reject.checked=false;solve.checked=true;catalog.currentItem=0;
      ra.text=dec.text=scale.text=resume.text="";for(let k in cal)cal[k].text="";
      consent.checked=false;
   });
   button(r,"Save",()=>Settings.write("PBPP/config",DataType.String,JSON.stringify(options())));
   button(r,"Load",()=>{
      try {let raw=Settings.read("PBPP/config",DataType.String);check(raw,"No saved profile");apply(JSON.parse(raw));}
      catch(e){new MessageBox(String(e),"PBPP").execute();}
   });
   r=row();label(r,"FITS sample format");
   let sample=choose(r,["Float32 native","UInt16 unsigned","Float32 ADU (test)"]);
   let aduScale=field(r,"ADU per unit",65);
   button(r,"Phoranso",()=>{
      sample.currentItem=1;aduScale.text="65535";
      phot.text="TG";referenceBand.text="V";filterName.text="";
      single.text=effective.text="";ideal.checked=false;
      if(mode.currentItem===0){
         count.value=12;min.value=8;seconds.value=0;gap.value=120;span.value=450;
         color.currentItem=1;ch.currentItem=2;ref.currentItem=0;
         reject.checked=false;partial.checked=false;
      }else ch.currentItem=0;
      solve.checked=mode.currentItem!==2;preserve.checked=true;
      signature="";consent.checked=false;
   });
   button(r,"Reset export",()=>{
      sample.currentItem=0;aduScale.text=objectName.text=filterName.text=phot.text=referenceBand.text=single.text=effective.text="";
      ideal.checked=false;signature="";
   });
   r=row();
   let objectName=field(r,"Object override",110),filterName=field(r,"FILTER override",55);
   let phot=field(r,"PHOTBAND",45),referenceBand=field(r,"REFBAND",40);
   r=row();
   let single=field(r,"Single e−/ADU",55),effective=field(r,"Effective e−/ADU",55);
   let ideal=box(r,"Confirmed independent mean (N × single)");
   r=row();label(r,"Notifications");
   let notices=choose(r,["Off","Summary + errors","Each group","Each operation"]);
   let scriptPath=new Edit(d);scriptPath.readOnly=true;r.add(scriptPath,100);
   button(r,"Event script…",()=>{
      let p=new OpenFileDialog;
      p.filters=[["Trusted JavaScript","*.js"]];
      if(p.execute()) scriptPath.text=p.filePath;
   });
   let consent=box(row(),"I confirm linear data, calibration status, CFA orientation and, for lights, DATE-OBS as the UTC start time.");
   resume.toolTip=tips.get("Resume from…");scriptPath.toolTip=tips.get("Event script…");
   ch.toolTip+=" "+tips.get("CFA R, CFA G1, CFA G2, CFA B");
   mode.toolTip+=" "+tips.get("Existing masters")+" "+tips.get("FITS Export / Conversion");
   let summary=new Label(d);summary.text="Select input and output folders, then click Preview.";d.sizer.add(summary);
   let preview=new TextBox(d);
   preview.readOnly=true;preview.setMinSize(800,145);d.sizer.add(preview,100);
   function options(){
      let clean=s=>s.trim().replace(/\\/g,"/").replace(/\/+$/,"");
      let exp=mode.currentItem!==0, convert=mode.currentItem===2;
      return {input:clean(src.text),output:clean(dest.text),files:selected,recursive:recurse.checked,
         keep:keep.checked,exportOnly:exp,convertOnly:convert,format:["native","uint16","adu"][sample.currentItem],
         aduScale:aduScale.text.trim().replace(",","."),objectName:objectName.text.trim(),filterName:filterName.text.trim(),
         photBand:phot.text.trim(),refBand:referenceBand.text.trim(),singleGain:single.text.trim().replace(",","."),
         effectiveGain:effective.text.trim().replace(",","."),idealGain:convert && ideal.checked,count:count.value,min:min.value,
         seconds:seconds.value,gap:gap.value,span:span.value,partial:partial.checked,
         pattern:exp?"":patterns[color.currentItem],channel:convert?"":["","R","G","B"][ch.currentItem] || "",direct:convert?"":["","","","","R","G1","G2","B",""][ch.currentItem],preserve:preserve.checked,split:!convert && ch.currentItem===8,quality:quality.checked,auto:interp.currentItem===1,
         reference:ref.currentItem,rejection:!exp && reject.checked,solve:!convert && solve.checked,online:catalog.currentItem===1,
         ra:ra.text.trim().replace(",","."),dec:dec.text.trim().replace(",","."),scale:scale.text.trim().replace(",","."),
         bias:exp?"":cal.bias.text,dark:exp?"":cal.dark.text,flat:exp?"":cal.flat.text,resume:resume.text};
   }
   function apply(c){
      selected=c.files || [];fileLabel.text=selected.length?selected.length+" selected":"";
      src.text=c.input;dest.text=c.output;keep.checked=c.keep;recurse.checked=c.recursive;
      count.value=c.count;min.value=c.min;seconds.value=c.seconds;gap.value=c.gap;span.value=c.span;
      mode.currentItem=c.convertOnly?2:c.exportOnly?1:0;color.enabled=reject.enabled=!c.exportOnly;partial.checked=c.partial;color.currentItem=patterns.indexOf(c.pattern);
      preserve.checked=c.preserve!==false;quality.checked=!!c.quality; ch.currentItem=c.split?8:c.direct?4+["R","G1","G2","B"].indexOf(c.direct):["","R","G","B"].indexOf(c.channel);interp.currentItem=c.auto?1:0;
      ref.currentItem=c.reference;reject.checked=c.rejection;solve.checked=c.solve;catalog.currentItem=c.online?1:0;
      ra.text=c.ra;dec.text=c.dec;scale.text=c.scale;resume.text="";
      sample.currentItem=["native","uint16","adu"].indexOf(c.format || "native");
      aduScale.text=String(c.aduScale||"");objectName.text=c.objectName||"";filterName.text=c.filterName||"";
      phot.text=c.photBand||"";referenceBand.text=c.refBand||"";single.text=String(c.singleGain||"");
      effective.text=String(c.effectiveGain||"");ideal.checked=!!c.idealGain;
      updateMode(mode.currentItem);
      for(let k in cal)cal[k].text=c[k]||"";consent.checked=false;signature="";
   }
   function updateMode(i){
      for(let x of [count,min,seconds,gap,span,partial,color,ref,reject,interp])x.enabled=i===0;
      for(let x of [solve,ch,catalog,ra,dec,scale,preserve,quality])x.enabled=i!==2;
      ideal.enabled=i===2;
      consent.toolTip=tips.get(i===2?"I verified the input scale":"I confirm linear data");
      consent.text=i===2?"I verified the input scale and metadata. Preserve geometry and skip processing and plate solving.":"I confirm linear data, calibration status, CFA orientation and, for lights, DATE-OBS as the UTC start time.";
      signature="";
   }
   updateMode(0);
   mode.onItemSelected=function(i){
      if(i>0){color.currentItem=0;ch.currentItem=0;reject.checked=false;}
      if(i===2){solve.checked=false;sample.currentItem=1;}
      else solve.checked=true;
      updateMode(i);consent.checked=false;
      signature="";
   };
   function prepare(){
      signature="";preview.text="";summary.text="Reading headers…";
      let c=options();
      check(c.files.length || (c.input && File.directoryExists(c.input+"/")),"Select an input folder or files");
      check(c.output && File.directoryExists(c.output+"/"),"Select an output folder");
      check(c.exportOnly || c.seconds || c.min<=c.count,"Minimum exceeds the group size");
      for(let value of [c.aduScale,c.singleGain,c.effectiveGain])check(!value || (Number(value)>0 && isFinite(Number(value))),"Scale and gain must be positive numbers");
      for(let value of [c.objectName,c.filterName,c.photBand,c.refBand])if(value)fitsCard("TEST",value);
      check(c.format!=="native" || !c.effectiveGain,"EGAIN requires ADU output");
      check(c.convertOnly || c.format==="native" || c.aduScale,"Set the verified ADU per unit scale");
      check(c.convertOnly || (!c.ra && !c.dec) || (c.ra && c.dec && Number(c.ra)>=0 && Number(c.ra)<360 && Math.abs(Number(c.dec))<=90),"Enter RA and Dec in decimal degrees");
      check(c.convertOnly || !c.scale || (Number(c.scale)>0 && isFinite(Number(c.scale))),"Invalid image scale");
      check(!c.direct || c.pattern,"Select a pattern in the VNG menu. Direct CFA extraction skips debayering.");
      let {groups,errors}=prepareGroups(c,c.files.length?c.files:scan(c.input,c.recursive));
      let lines=groups.map(g=>[g.id,g.ok?"OK":"EXCLUDED",g.a.length,g.reason,(g.a[0].h.OBJECT || "?")+(c.objectName?" → "+c.objectName:""),(g.a[0].h.FILTER || "?")+(c.filterName?" → "+c.filterName:""),
         g.t && g.t.avg!==undefined?iso(g.t.start)+" → "+iso(g.t.end):"",g.t?g.t.total+" s":"",g.warnings.join(", "),g.a[0].path].join("   "));
      let gaiaOK=!c.solve || c.online || localGaiaReady();
      let ready=groups.filter(g=>g.ok), total=0,peak=0;
      for(let g of ready){
         let f=g.a[0],bytes=4*f.w*f.height,n=c.pattern?3:f.n;
         if(c.convertOnly) total+=bytes*n*(c.format==="uint16"?0.5:1);
         else total+=bytes*((c.channel || c.split?1:n)*(c.solve?2:1)+(c.exportOnly?0:1));
         let temp=c.exportOnly?0:bytes*g.a.length*(n*(c.pattern?2:1)+(c.bias||c.dark||c.flat?f.n:0));
         if(c.keep) total+=temp;else peak=Math.max(peak,temp);
      }
      summary.text=ready.length+" ready / "+groups.length+"   •   "+errors.length+" excluded files   •   about "+((total+peak)/1e9).toFixed(2)+" GB   •   "+(c.convertOnly?"Converted · WCS unchanged":c.solve?"WCS → Stacks":"No WCS → Unsolved");
      preview.text=errors.map(e=>e.path+" "+e.error).concat(lines).join("\n");
      d.config=c;d.groups=groups;d.errors=errors;
      if(!gaiaOK && !(c.exportOnly && c.preserve)) {
         summary.text="Set up Gaia in PixInsight or choose Automatic (online allowed).";
         return;
      }
      if(!gaiaOK) summary.text+="   •   Gaia unavailable. Existing WCS required";
      if(ready.length) signature=JSON.stringify(c);
   }
   r=row();
   button(r,"Help",()=>new PBPPHelpDialog(mode.currentItem===2?7:mode.currentItem===1?4:0).execute());
   button(r,"Preview",()=>{try{prepare();}catch(e){summary.text="Preview failed";preview.text=String(e);}});
   r.addStretch();
   button(r,"Run",()=>{
      let issue=!signature?"Check the preview and settings. "+summary.text:
         JSON.stringify(options())!==signature?"Settings changed. Refresh the preview.":
         !consent.checked?"Review your data and select the confirmation checkbox before running.":"";
      if(issue){new MessageBox(issue,"PBPP").execute();return;}
      try {
         d.notify=compileNotifier(scriptPath.text,notices.currentItem);
         d.ok();
      } catch(e){new MessageBox(String(e),"PBPP").execute();}
   });
   button(r,"Cancel",()=>d.cancel());
   r=row();
   label(r,"Developed by Mario Sandri - Visit:");
   const site="www.astronomiavallidelnoce.it";
   let link=new Label(d);
   link.useRichText=true;
   link.text='<font color="#0088dd"><u>'+site+'</u></font>';
   link.toolTip="https://"+site;
   link.onMousePress=function(x,y,mouseButton){
      if(mouseButton===(typeof MouseButton_Left==="number"?MouseButton_Left:1))
         ExternalProcess.execute("explorer.exe",["https://"+site+"/"]);
   };
   r.add(link);
   r.addStretch();
   d.adjustToContents();
   }
}
