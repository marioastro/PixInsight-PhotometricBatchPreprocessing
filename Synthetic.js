#engine v8
#include "Metadata.jsh"
#include "Files.jsh"
#include "Astrometry.jsh"
#include "Calibration.jsh"
#include "Pipeline.jsh"
#include "Progress.jsh"
#include "FitsExport.jsh"
#include "Batch.jsh"
#include "Help.jsh"
#include "Interface.jsh"
const VERSION="0.7.1";
function testRun(root) {
   let dir=root+"/synthetic-"+Date.now();
   File.createDirectory(dir);
   let seed=42;
   function random() { seed=seed*16807%2147483647; return seed/2147483647; }
   let stars=[];
   for (let i=0;i<180;i++) stars.push([random()*440-220,random()*440-220,0.07+random()*0.5]);
   for (let j=0;j<24;j++) {
      let im=new Image(512,512), a=new Float32Array(512*512);
      for (let i=0;i<a.length;i++) a[i]=0.04+random()*0.001+j*0.0001;
      let theta=(j>=12?0.35:0)+(j%12)*0.0008;
      for (let [u,v,b] of stars) {
         let x=256+u*Math.cos(theta)-v*Math.sin(theta)+j%12*0.4;
         let y=256+u*Math.sin(theta)+v*Math.cos(theta);
         for(let r=Math.floor(y)-6;r<=y+6;r++) for(let col=Math.floor(x)-6;col<=x+6;col++)
            if(r>=0 && col>=0 && r<512 && col<512) a[r*512+col]+=b*Math.exp(-((r-y)**2+(col-x)**2)/4);
      }
      im.setSamples(a);
      writeFits(dir+"/frame"+j+".fits",im,[keyword("DATE-OBS",iso(Date.UTC(2026,0,1,23,58,j*10))),
         keyword("EXPTIME",10),keyword("OBJECT","Synthetic"),keyword("FILTER","Clear")]);
      im.free();
   }
   let c={count:12,min:8,gap:30,span:180,output:dir,keep:true};
   let groups=plan(scan(dir,false).map(p=>inspect(p,false)),c);
   check(groups.length===2 && groups[1].a[0].path.endsWith("frame12.fits"),"Unexpected reference frame");
   return executePlan(groups,c,[]);
}
function runSynthetic() {
   let root=Runtime.jsArguments[0];
   if (!root) {
      let picker=new GetDirectoryDialog;
      picker.caption="PBPP synthetic test output folder";
      if (!picker.execute()) return;
      root=picker.directoryPath;
   }
   let log=root+"/native-"+Date.now()+".txt";
   console.show();
   try {
      let dialog=new PBPPDialog; let result=testRun(root);
      console.writeln(result);
      File.writeTextFile(log,result);
   } catch (e) {
      console.criticalln(String(e));
      File.writeTextFile(log,String(e)+"\n"+e.stack);
      throw e;
   }
}
runSynthetic();
