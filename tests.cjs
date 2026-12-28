const fs=require("node:fs"),vm=require("node:vm"),assert=require("node:assert/strict");
const ctx=vm.createContext({});
for(const file of ["Metadata.jsh","Files.jsh","Calibration.jsh","Batch.jsh","FitsExport.jsh","Progress.jsh","Astrometry.jsh","Pipeline.jsh","Help.jsh","Interface.jsh","PhotometricBatchPreprocessing.js","Synthetic.js"]) {
   const raw=fs.readFileSync(__dirname+"/"+file,"utf8");
   assert.ok(!/(^|[^\r])\n/.test(raw),file+" requires CRLF on PixInsight for Windows");
   assert.doesNotMatch(raw,/\.(directory|fileNames?)\b/,file+" uses a deprecated picker property");
   if(file.endsWith(".js")) assert.match(raw,/^#engine v8\r?\n/);
   if(file.startsWith("Photometric")) assert.match(raw,/^#feature-id PhotometricBatchPreprocessing : Utilities > PhotometricBatchPreprocessing\r?$/m);
   for(const [,name] of raw.matchAll(/^#include "([^"]+)"/gm)) assert.ok(fs.existsSync(__dirname+"/"+name));
   const src=raw.replace(/^#.*$/gm,"");
   const script=new vm.Script(src,{filename:file});
   if(file.endsWith(".jsh") && file!=="Help.jsh" && file!=="Interface.jsh") script.runInContext(ctx);
}
const c={count:12,min:8,gap:30,span:180};
const start=Date.UTC(2026,0,1,23,58);
function make(i,extra={}) {
   return ctx.frame("D:/light/f"+i+".fits",{width:512,height:512,numberOfChannels:1},
      {"DATE-OBS":ctx.iso(start+i*10000),EXPTIME:"10",OBJECT:"test",FILTER:"Clear",...extra},"");
}
let a=Array.from({length:24},(_,i)=>make(i));
let groups=ctx.plan(a.slice().reverse().concat(a[3]),c);
assert.equal(groups.length,2);
assert.equal(groups[0].a[0],a[0]);
assert.equal(groups[1].a[0],a[12]);
assert.equal(groups[0].t.avg,start+60000);
assert.equal(groups[0].t.total,120);
assert.equal(groups[1].t.mjd,40587+(start+180000)/86400000);
assert.equal(ctx.plan(a.slice(0,20),c)[1].ok,false);
assert.equal(ctx.plan(a.slice(0,20),{...c,partial:true})[1].ok,true);
assert.equal(ctx.plan(a.slice(0,6).concat(a.slice(10)),c)[0].reason,"gap");
assert.equal(ctx.plan(a,{...c,span:80})[0].a.length,8);
assert.equal(ctx.plan(a,{...c,seconds:80}).length,3);
assert.equal(ctx.plan([make(1),make(2,{FILTER:"V"})],c).length,2);
assert.equal(ctx.plan([make(1),make(2,{OBJECT:"other"})],c).length,2);
const untimed=i=>make(i,{"DATE-OBS":""});
let g=ctx.plan([untimed(10),untimed(2)],c)[0];
assert.ok(g.a[0].path.endsWith("f2.fits"));
assert.equal(g.t.avg,undefined);
assert.equal(ctx.timing([make(0),make(2,{EXPTIME:20})]).avg,start+17500);
assert.throws(()=>make(0,{"DATE-OBS":"2026-02-31T12:00:00"}));
assert.throws(()=>make(0,{EXPTIME:"0"}));
let mask=[1,1,1],sum=[0,0,0];
ctx.accumulate(sum,mask,[0,.25,.5]); ctx.accumulate(sum,mask,[.2,.75,1]);
assert.deepEqual(mask,[0,1,0]);
assert.equal(ctx.verifyMean(sum,[0,.5,0],2,mask),0);
assert.throws(()=>ctx.verifyMean(sum,[0,.6,0],2,mask));
assert.throws(()=>ctx.accumulate(sum,mask,[NaN]));
console.log("OK - syntax, grouping, timing, fallback, mask and mean verification");


const bayer=new Float32Array([1,2,3,4,5,6,7,8]);
assert.deepEqual([...ctx.cfaPlane(bayer,4,2,"GRBG","G1").samples],[1,3]);
assert.deepEqual([...ctx.cfaPlane(bayer,4,2,"GRBG","G2").samples],[6,8]);
assert.deepEqual([...ctx.cfaPlane(bayer,4,2,"GRBG","R").samples],[2,4]);
assert.deepEqual([...ctx.cfaPlane(bayer,4,2,"GRBG","B").samples],[5,7]);
assert.throws(()=>ctx.cfaPlane(bayer,3,2,"GRBG","G1"));
let source={h:{RA:"35.2875",DEC:"48.976667",XPIXSZ:"2.9",FOCALLEN:"250"}};
assert.equal(ctx.seedFor(source,{}).ra,35.2875);
assert.equal(ctx.seedFor(source,{direct:"G1"}).scale,ctx.seedFor(source,{}).scale*2);
assert.equal(ctx.seedFor(source,{scale:"1.3",direct:"G1"}).scale,1.3);
assert.equal(ctx.referenceIndex(groups[0],{reference:1}),6);
console.log("OK - CFA planes, astrometric seeds, scale and middle reference");

// Exercise dialog callbacks without opening OS pickers or modifying settings.
{
   const buttons=[],controls=[];
   class Control {
      constructor(){this.text="";this.currentItem=0;controls.push(this);}
      execute(){this.opened=true;} add(){} addStretch(){} addItem(){} setMinWidth(){} setMinSize(){} adjustToContents(){}
   }
   let accept=true;
   class Picker {
      execute(){return accept;}
      get directoryPath(){return "D:/session";}
      get filePaths(){return ["D:/lights/a.fit","D:/lights/b.fit"];}
      get filePath(){return "D:/masters/bias.xisf";}
   }
   let config;
   Object.assign(ctx,{VERSION:"0.7.1",Dialog:Control,VerticalSizer:Control,HorizontalSizer:Control,
      Label:Control,CheckBox:Control,ComboBox:Control,SpinBox:Control,TextBox:Control,
      Edit:Control,
      PushButton:class extends Control{constructor(){super();buttons.push(this);}},
      GetDirectoryDialog:Picker,OpenFileDialog:Picker,DataType:{String:1},
      Settings:{write(k,t,s){config=JSON.parse(s);}},
      File:{readTextFile(p){assert.equal(p,"D:/session/Reports/manifest.json");return JSON.stringify({version:"0.5.0",config});}}});
   vm.runInContext(fs.readFileSync(__dirname+"/Help.jsh","utf8")+"\n"+fs.readFileSync(__dirname+"/Interface.jsh","utf8")+"\nnew PBPPDialog();",ctx);
   const click=label=>buttons.find(b=>b.text===label).onClick();
   for(const b of buttons)assert.ok(b.toolTip,b.text);
   const before=controls.length;
   click("Help");
   const [guide,layout,top,menu,search,caption,clear,body]=controls.slice(before);
   assert.ok(guide.opened);
   assert.match(body.text,/QUICK START/);
   click("Next");assert.match(body.text,/FILES AND PROCESSING MODES/);
   click("Previous");assert.equal(menu.currentItem,0);
   search.onTextUpdated("PHOTBAND");assert.match(body.text,/TG/);assert.equal(menu.enabled,false);
   click("Clear search");assert.equal(menu.enabled,true);assert.match(body.text,/QUICK START/);
   console.log("OK - help dialog, tooltips, navigation and search");
   const topics=ctx.pbppTopics();
   topics.forEach(([name],i)=>assert.ok(ctx.pbppHelpText(topics,i,"").includes(name.toUpperCase())));
   assert.match(ctx.pbppHelpText(topics,0,"MAX span"),/230 s/);
   assert.match(ctx.pbppHelpText(topics,0,"xyz123"),/No matches/);
   click("Input folder…");click("Output folder…");click("Save");
   assert.equal(config.input,"D:/session");assert.equal(config.output,"D:/session");
   click("Select files…");click("Bias…");click("Save");
   assert.equal(config.files.length,2);assert.equal(config.bias,"D:/masters/bias.xisf");
   accept=false;click("Input folder…");click("Save");assert.equal(config.input,"D:/lights");
   accept=true;click("Resume from…");click("Save");assert.equal(config.resume,"D:/session");
   console.log("OK - folder, file, calibration, cancellation and resume callbacks (mock dialogs)");
}

// Exercise event filtering and failure isolation without loading an external script.
{
   let warnings=0;
   ctx.console={warningln:()=>++warnings};
   ctx.File={exists:()=>true,readTextFile:()=>
      'state.n=(state.n||0)+1; received.push([env.kind,env.event,env.status,state.n,env.name]);'};
   for(let mode=0;mode<=3;++mode) {
      ctx.received=[];
      const emit=ctx.compileNotifier("test.js",mode);
      if(!mode){assert.equal(emit,null);continue;}
      emit("operation","G0001","Image integration","DONE",2145);
      emit("operation","G0001","Plate solving","FAILED",500);
      emit("group","G0001","Plate solve failed","FAILED",2645);
      emit("group","G0002","Solved","DONE",1200);
      emit("batch","","Finished","DONE",3845);
      assert.equal(ctx.received.length,mode===1?2:3);
      assert.equal(ctx.received[0][0],mode===3?"operation":"group");
      assert.equal(ctx.received[0][2],mode===3?2:3);
      assert.equal(ctx.received.at(-1)[3],ctx.received.length);
      assert.equal(ctx.received.at(-1)[0],"batch");
      assert.ok(ctx.received.every(row=>row[1]==="done" && row[4].startsWith("PBPP | ")));
   }
   ctx.File.readTextFile=()=>'throw Error("notification failure")';
   const fail=ctx.compileNotifier("test.js",3);
   for(let i=0;i<2;++i)fail("operation","G0001","Debayer","DONE",10);
   assert.equal(warnings,1);
   assert.equal(ctx.elapsedText(3723456),"01:02:03.4");
   console.log("OK - elapsed time, event selection, state, notification failure isolation");
}

{
   ctx.VERSION="0.7.1";
   const bytes=new Uint8Array(5760);
   const fields={BITPIX:-32,NAXIS:2,NAXIS1:3,NAXIS2:1,OBJECT:"Old",FILTER:"IRCUT",PBPPCHAN:"G",GAIN:80,CRPIX1:2};
   const header="SIMPLE  =                    T".padEnd(80)+Object.entries(fields).map(([k,v])=>ctx.fitsCard(k,v)).join("")+"END";
   bytes.set(Buffer.from(header.padEnd(2880)));
   const view=new DataView(bytes.buffer,2880);
   [0,.5,1].forEach((v,i)=>view.setFloat32(i*4,v));
   const opt={format:"uint16",objectName:"New",aduScale:65535,photBand:"Auto",convertOnly:true};
   const {out,stats}=ctx.encodeFits(bytes,opt);
   const {h,end}=ctx.fitsHeader(out,out.length);
   const data=new DataView(out.buffer,end);
   assert.deepEqual([0,2,4].map(i=>data.getInt16(i)),[-32768,0,32767]);
   assert.equal(stats.worst,.5);
   assert.deepEqual([h.BZERO,h.OBJECT,h.ORIGOBJ,h.FILTER,h.PHOTBAND,h.GAIN,h.EGAIN,h.CRPIX1],["32768","New","Old","IRCUT","TG","80",undefined,"2"]);
   const adu=ctx.encodeFits(bytes,{...opt,format:"adu"}).out;
   assert.equal(new DataView(adu.buffer,ctx.fitsHeader(adu,adu.length).end).getFloat32(4),32767.5);
   assert.deepEqual(Array.from(ctx.encodeFits(adu,{format:"native"}).out.slice(-2880)),Array.from(bytes.slice(-2880)));
   assert.throws(()=>ctx.encodeFits(bytes,{...opt,aduScale:""}),/verified ADU/);
   assert.throws(()=>ctx.encodeFits(bytes,{...opt,idealGain:true,singleGain:1}),/Ideal gain/);
   assert.throws(()=>ctx.encodeFits(bytes,{...opt,photBand:"TR"}),/band/);
   for(const v of [-1,1.1,NaN,Infinity]){
      view.setFloat32(0,v);
      assert.throws(()=>ctx.encodeFits(bytes,opt),/No clipping/);
   }
   console.log("OK - FITS encoding, ADU round trip, provenance, gain and range guards");
}
