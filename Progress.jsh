// Optional, explicitly selected event scripts run with the user's PJSR privileges.
function compileNotifier(path,mode) {
   if(!mode) return null;
   check(path && File.exists(path),"Select a trusted event script or turn notifications off.");
   let send;
   try {
      send=new Function("env","state","OperationBlockStatus",File.readTextFile(path));
   } catch(e) { throw Error("Cannot compile the selected event script. Check its syntax."); }
   let state={}, codes=Object.freeze({READY:0,RUNNING:1,DONE:2,FAILED:3,CANCELED:4});
   return function(kind,id,label,status,ms) {
      if(!send || (kind==="operation" && mode!==3) ||
         (kind==="group" && (mode===3 || (mode===1 && status==="DONE")))) return;
      let name=["PBPP",id,label,elapsedText(ms)].filter(Boolean).join(" | ");
      try {
         send({event:"done",name,kind,groupId:id,durationMs:ms,status:codes[status],
               statusMessage:status==="DONE"?"":"Check the PBPP report.",test:false},state,codes);
      } catch(e) {
         send=null;
         console.warningln("PBPP disabled the event script after an exception. Processing will continue.");
      }
   };
}
function elapsedText(ms) {
   let t=Math.floor(Math.max(0,ms)/100);
   let two=n=>String(n).padStart(2,"0");
   return two(Math.floor(t/36000))+":"+two(Math.floor(t/600)%60)+":"+two(Math.floor(t/10)%60)+"."+t%10;
}
let batchMonitor=null;
function phase(name) {
   if(batchMonitor) batchMonitor.begin(name);
}
class BatchMonitor {
   constructor(groups,notify,visible) {
      this.notify=notify;
      this.total=groups.filter(g=>g.ok).length;
      this.done=this.failed=this.solved=this.unsolved=this.reused=0;
      this.rows=new Map;
      this.started=Date.now();
      this.id="";
      this.file=new File;
      if(visible) this.build();
   }
   build() {
      let d=this.window=new Dialog;
      d.windowTitle="PBPP "+VERSION+"   |   Batch progress";
      d.sizer=new VerticalSizer; d.sizer.margin=14; d.sizer.spacing=9;
      let line=()=>{let x=new Label(d);d.sizer.add(x);return x;};
      this.title=line(); this.clock=line(); this.counts=line();
      let table=this.table=new TreeBox(d);
      table.numberOfColumns=4;table.headerVisible=true;table.rootDecoration=false;
      table.alternateRowColor=true;
      ["Operation","Status","This group","Batch total"].forEach((s,i)=>{
         table.setHeaderText(i,s);table.setColumnWidth(i,[245,120,125,125][i]);
      });
      table.setMinSize(650,270);d.sizer.add(table,100);
      this.last=line();this.last.text="Preparing batch…";
      let stop=new PushButton(d);stop.text="Stop after this group";
      stop.onClick=()=>{this.stop=true;stop.enabled=false;stop.text="Stopping after the current group…";};
      d.onClose=()=>{if(this.closing)return true;stop.onClick();return false;};
      d.sizer.add(stop);
      this.timer=new Timer(0.25,true);
      this.timer.onTimeout=()=>this.refresh();
      this.refresh();d.adjustToContents();d.show();this.timer.start();
   }
   refresh() {
      if(!this.window)return;
      let now=Date.now(),elapsed=now-this.started;
      let position=Math.min(this.total,this.done+(this.id?1:0));
      this.title.text="Group "+position+" of "+this.total+"    "+this.id+"    |    "+
         (this.active || "Preparing")+"    |    "+Math.floor(100*this.done/Math.max(1,this.total))+"% complete";
      this.clock.text="Elapsed  "+elapsedText(elapsed)+"     Group  "+elapsedText(this.id?now-this.groupStart:0)+
         "     Remaining (est.)  "+(this.done?elapsedText(this.lastEnd/this.done*this.total-elapsed):"—");
      this.counts.text="Completed "+this.done+"     Solved "+this.solved+"     No WCS "+this.unsolved+
         "     Errors "+this.failed+"     Reused "+this.reused;
      if(this.active) this.draw(this.active,"Running",now-this.since);
   }
   draw(name,status,ms) {
      if(!this.table)return;
      let row=this.rows.get(name),node=row.node;
      node.setText(0,name);node.setText(1,status);
      node.setText(2,status==="—"?"—":elapsedText(ms));
      node.setText(3,elapsedText(row.total+(status==="Running"?ms:0)));
      node.setTextColor(1,status==="Failed"?0xffff5353:status==="Running"?0xff389bf5:status==="Done"?0xff2aab74:0xff999999);
   }
   open(path) {
      this.file.createForWriting(path);
      this.opened=true;
      this.file.outTextLn(csv(["group","operation","status","duration_ms","end_utc"]));
   }
   group(g) {
      this.id=g.id;this.groupStart=Date.now();
      for(let name of this.rows.keys())this.draw(name,"—",0);
   }
   begin(name) {
      this.end(false);
      if(!this.rows.has(name))this.rows.set(name,{total:0,node:this.table?new TreeBoxNode(this.table):null});
      this.active=name;this.since=Date.now();
      this.refresh();
      CoreApplication.processEvents();
   }
   record(kind,label,status,ms) {
      this.file.outTextLn(csv([this.id,label,status,ms,new Date().toISOString()]));
      if(this.notify)this.notify(kind,this.id,label,status,ms);
   }
   end(failed) {
      let name=this.active;
      if(!name)return;
      this.active="";
      let ms=Date.now()-this.since;
      this.rows.get(name).total+=ms;
      this.draw(name,failed?"Failed":"Done",ms);
      this.record("operation",name,failed?"FAILED":"DONE",ms);
   }
   complete(status,sky,solve) {
      let error=status==="ERROR",miss=!error && solve && !sky;
      this.end(error);
      ++this.done;
      if(error)++this.failed;else if(sky)++this.solved;else ++this.unsolved;
      if(status==="REUSED")++this.reused;
      this.lastEnd=Date.now()-this.started;
      let label=status==="REUSED"?"Reused":error?"Processing error":sky?"Solved":miss?"Plate solve failed":"Exported";
      let ms=Date.now()-this.groupStart;
      if(this.last)this.last.text="Last group   "+this.id+"    |    "+label+"    |    "+elapsedText(ms);
      this.record("group",label,error||miss?"FAILED":"DONE",ms);
      this.id="";this.refresh();CoreApplication.processEvents();
   }
   close(interrupted) {
      try {
         if(this.opened){
            this.end(true);
            this.id="";
            let label=(interrupted||this.stop?"Stopped":"Finished")+" "+this.done+"/"+this.total+
               " groups, "+this.solved+" solved, "+this.unsolved+" without WCS, "+this.failed+" errors";
            this.record("batch",label,interrupted?"FAILED":"DONE",Date.now()-this.started);
         }
      } finally {
         this.closing=true;
         if(this.timer)this.timer.stop();
         if(this.window)this.window.hide();
         if(this.opened)this.file.close();
      }
   }
}
function executePlan(groups,config,errors,notify,visible=true) {
   let interrupted=true;
   batchMonitor=new BatchMonitor(groups,notify,visible);
   try {
      let result=runBatch(groups,config,errors);
      interrupted=false;
      return (batchMonitor.stop?"Stopped after the current group.\n":"")+result+
         "\nElapsed: "+elapsedText(Date.now()-batchMonitor.started);
   } finally {
      let m=batchMonitor;batchMonitor=null;m.close(interrupted);
   }
}
