#engine v8
#feature-id PhotometricBatchPreprocessing : Utilities > PhotometricBatchPreprocessing
#feature-icon PhotometricBatchPreprocessing.png
#feature-info PBPP | Experimental photometric preprocessing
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
function main() {
   let abort=console.abortEnabled;
   console.show();
   try {
      console.abortEnabled=true;
      let d=new PBPPDialog;
      if (d.execute()) {
         let result=executePlan(d.groups,d.config,d.errors,d.notify);
         console.writeln(result);
         new MessageBox(result,"PBPP").execute();
      } else console.writeln("PBPP closed. No batch started.");
   } catch (e) {
      console.criticalln(String(e));
      new MessageBox(String(e),"PBPP").execute();
   } finally { console.abortEnabled=abort; }
}
main();
