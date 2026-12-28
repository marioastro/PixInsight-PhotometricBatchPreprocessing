// Each entry doubles as the tooltip for its named control.
function pbppTopics() {
   return [
   ["Quick start",[
      ["1. Choose a workflow","Start with a small sample. Use Stack light frames for exposures, Existing masters to solve a finished image, or FITS Export / Conversion to change file format without processing."],
      ["2. Check the inputs","Select files and an output folder. For raw data verify the sensor pattern and calibration history. Use linear images. A display-only screen stretch is fine. A permanent stretch changes the measured signal."],
      ["3. Review the plan","Click Preview and look for OK groups. Check times, filter, target, exclusions and available disk space. Confirm only what you have verified. Click Run. Changing settings requires another Preview."],
      ["4. Inspect the result","Open PBPP_Output in the output folder. Choose the latest UTC run. In Reports/results.csv check status and WCS separately. A solved image still needs photometric quality checks."],
      ["Help","Choose a topic or type a word such as gap, WCS or gain. Clear the search to browse topics. Closing Help keeps your settings and preview."]
   ]],
   ["Files and processing modes",[
      ["Input folder…","Choose a directory of FIT, FITS, FTS or XISF images. This clears a previous file selection. Conversion accepts FITS only."],
      ["Output folder…","Select an existing folder for PBPP_Output. Use a separate location outside the input tree to avoid scanning older results. Originals stay in place."],
      ["Select files…","Choose individual images. This list takes priority over the folder path, even if you type another path."],
      ["Use folder","Clear the explicit file list and scan the input folder on the next Preview."],
      ["Include subfolders","Also scan nested directories. Keep unrelated sessions and previous output folders separate."],
      ["Keep temporary files","Retain intermediate processing files for diagnosis. Allow extra disk space."],
      ["Stack light frames","Group exposures, optionally calibrate and extract channels, register each group, average and optionally solve."],
      ["Existing masters","Use for finished images, including an earlier Unsolved folder. Skip grouping, calibration and debayering. Select All channels for mono. Use conversion mode for Float32 ADU."],
      ["FITS Export / Conversion","Change sample format or headers while preserving geometry. No stacking, channel extraction or new solving. Use single-image mono or RGB FITS masters without extensions. Missing WCS stays missing."]
   ]],
   ["Grouping and exclusions",[
      ["Frames","Target exposures per group when Duration is zero. A group of 12 exposures of 10 s gives 120 s total exposure. Gaps increase elapsed time."],
      ["Minimum","Hard lower limit on frame count even for duration-based or partial groups. A group of seven fails a minimum of eight."],
      ["Duration (s, 0 = frame count)","A positive value replaces Frames. Add whole exposures until their total reaches or exceeds this many seconds. Waiting time does not count."],
      ["Max gap (s)","Largest allowed difference between consecutive exposure START times. For 10 s exposures with 5 s readout, allow at least 15 s plus expected jitter."],
      ["Max span (s)","Maximum elapsed time from the first start to the last end, including gaps. Twelve 10 s exposures starting 20 s apart need 230 s. A limit of 180 s splits the group."],
      ["Include partial groups","Allow shorter groups at a gap, span limit or end of series if Minimum is met. With Frames 12 and Minimum 8, a group of nine needs this option. Check the effect on cadence and noise."],
      ["EXCLUDED","Read the reason beside the count. Duplicate start times, gaps and span limits split groups. Different folders or incompatible metadata can also split a series. Check timestamps before relaxing limits."]
   ]],
   ["Sensor, channels and alignment",[
      ["Mono / debayered RGB","Use for monochrome or already reconstructed color images. For raw mosaics choose VNG GRBG, RGGB, BGGR or GBRG to match the first two rows as read by PixInsight."],
      ["All channels","Keep mono or full RGB. R, G or B selects one color after reconstruction. Separate R, G, B processes three passes. Check the resulting disk estimate."],
      ["CFA R, CFA G1, CFA G2, CFA B","Direct extraction uses the selected Bayer pattern but skips VNG. G1 and G2 follow scan order. Width and height halve. Check the new pixel scale."],
      ["Bicubic B-Spline","Interpolation for registration. Auto lets the alignment process choose. Interpolation can change stellar profiles and correlate noise."],
      ["First frame","Registration reference within each group. Middle frame can reduce drift relative to the ends. High contrast (test) can favor artifacts. Inspect failed groups before retrying."],
      ["Sigma clip (test)","Experimental 3-sigma rejection requires at least eight exposures. Leave off for a simple unweighted mean. Compare stellar fluxes before adopting rejection."],
      ["PSF","Request stellar profile diagnostics including estimated eccentricity where enough stars are available. Inspect elongated or blended stars independently."]
   ]],
   ["Plate solving and WCS",[
      ["Plate solve each FITS","Map pixels to sky coordinates for each output. Check SOLVED in results.csv. With solving disabled, ordinary exports go to Unsolved. Conversion checks existing geometry separately."],
      ["Local Gaia","Use installed Gaia catalog data. Blind solving also needs a suitable local index. Automatic (online allowed) permits online catalog searches using field coordinates."],
      ["RA °","Approximate field center in decimal degrees, from 0 to less than 360. Multiply hours by 15. For example, 02h 20m is 35 degrees. Enter RA and Dec together or leave both blank for automatic estimates."],
      ["Dec °","Signed declination of the field center in decimal degrees, from -90 to +90. For example, +48 degrees 30 minutes is 48.5."],
      ["Scale ″/px","Positive image scale in arcseconds per pixel. Leave blank for automatic estimation. Check binning and direct CFA extraction if the scale is wrong."],
      ["Keep existing linear WCS","When solving is enabled, try reusing a linear solution if geometry is unchanged. Uncheck to force a new fit. Conversion always preserves the original geometry."],
      ["Retry a failed solve","Select Existing masters and the Unsolved folder. Check pointing, scale and catalog availability. Enable solving, preview and run. Inspect star quality if only some groups fail."]
   ]],
   ["Calibration and confirmation",[
      ["Bias…","Select a matching master bias if needed. Avoid repeating a correction already applied to the lights."],
      ["Dark…","Use a matching master dark with the same exposure and compatible gain and temperature. Dark optimization is off. When supplying a separate bias use a dark that still contains bias."],
      ["Flat…","Choose a calibrated master flat matching the optical train, filter, geometry and sensor pattern. Calibration runs before CFA processing in stacking mode."],
      ["Clear","Remove all three calibration selections. This leaves the master files on disk."],
      ["I confirm linear data","Check only after verifying linearity, calibration history and CFA orientation where applicable. For lights, DATE-OBS must represent the UTC exposure start. The checkbox records your confirmation. It does not calibrate images or fix times."],
      ["I verified the input scale","In conversion mode verify numeric units and metadata first. Check that the selected scale is correct and that you want to preserve geometry without a new solve."]
   ]],
   ["Profiles, presets and resume",[
      ["Resume from…","Choose the earlier timestamped run containing Reports/manifest.json. Keep old images and inputs in place. Preview again. Matching successes may be reused. Failed groups and unsuccessful requested solves are retried."],
      ["New run","Disconnect the previous run. Other settings stay in place. No files are deleted."],
      ["Save","Store one processing profile in PixInsight settings, replacing the previous one. The event script is excluded."],
      ["Load","Restore the saved profile. Check input files, output path, confirmation and notification choices before running."],
      ["Seestar S50","Switch to stacking with 12 frames, minimum 8, gap 120 s, span 450 s, complete groups, VNG GRBG green, first reference and Local Gaia. Clears calibration, manual sky hints and resume. Verify Bayer orientation and export settings."],
      ["Phoranso","Apply after choosing the mode. Sets UInt16, 65535 ADU per unit, TG and V, clears filter override and gain fields. In stacking it also sets green GRBG and 12/8/120/450 grouping. Solving is enabled except in conversion. Check the object override and scale."],
      ["Reset export","Restore native Float32 and clear scale, overrides, bands and gain fields. Grouping and sensor choices are unchanged."]
   ]],
   ["FITS format and metadata",[
      ["Float32 native","Normalized floating-point output in the range 0 to 1. UInt16 unsigned stores integer ADU from 0 to 65535, rounded to the nearest count. Float32 ADU (test) preserves fractional counts. Some readers rescale it on opening."],
      ["ADU per unit","Verified number of digital counts represented by 1.0 in normalized data. A scale of 65535 maps 0.5 to 32768 in UInt16. Verify against original samples. Do not use the frame maximum or multiply by frame count."],
      ["Object override","Replace OBJECT for all selected outputs after verifying target identity. Leave blank to keep it. A name change does not change pointing. Conversion keeps a previous nonempty name in ORIGOBJ."],
      ["FILTER override","Physical optical filter such as IRCUT. Leave blank to preserve it. ORIGFILT records the original nonempty filter on conversion."],
      ["PHOTBAND","Instrumental measurement band. Auto uses the recorded PBPPCHAN when recognized. Green maps to TG, red to TR and blue to TB. Use a single matching channel."],
      ["REFBAND","Catalog comparison band, for example V. Green referenced to V remains untransformed TG. Verify report labels."],
      ["Phoranso example","Select FITS Export / Conversion, choose solved green FITS and a separate output folder. Apply Phoranso, verify scale, leave FILTER blank, check the target and preview. Import SOLVED files from Converted. Check the measurement time against MJD-AVG + 2400000.5."]
   ]],
   ["Gain and timing",[
      ["Single e−/ADU","Measured single-frame electron gain per ADU. Stored as PBPPEGS. A camera GAIN setting may be a control value. Leave blank if unknown."],
      ["Effective e−/ADU","Measured effective gain of the exported image. Used for EGAIN on ADU output. Leave blank if unknown. A scale change can archive the old EGAIN in ORIGEGAI."],
      ["Confirmed independent mean (N × single)","Conversion only. Requires a known NCOMBINE and an independent equal-weight mean. Avoid this estimate after calibration, interpolation, CFA processing, clipping or other sources of correlated noise."],
      ["Exposure and midpoint","EXPTIME and TOTALEXP sum exposure durations. TELAPSE includes gaps. DATE-AVG represents the mean exposure midpoint. For irregular spacing, start plus half the summed exposure can give the wrong time."],
      ["Time warnings","Check time_check in results.csv when available. Verify DATE-OBS, DATE-END, DATE-AVG and MJD-AVG before measuring. A file without reliable time metadata cannot establish a reliable light-curve epoch."]
   ]],
   ["Notifications and progress",[
      ["Off","No notifications. Summary + errors reports failures, unsuccessful solves and the batch summary. Each group reports completed groups and the summary. Each operation reports individual steps and the summary."],
      ["Event script…","Choose a trusted, configured local JavaScript handler for this session. It runs with PixInsight privileges and may use the network. Keep credentials private. Delivery can slow processing. A thrown error disables further notifications."],
      ["Progress","The monitor shows the current operation, group counts, elapsed time and estimated remaining time. Estimates rely on completed groups. Native processing can briefly delay updates."],
      ["Stop after this group","Finish the current group and retain its checkpoint. Closing the monitor requests the same stop. Use the PixInsight console for an immediate abort request."],
      ["Resume safely","Use Resume from… with the timestamped folder. REUSED results may point to earlier files. Keep those folders until you have checked all outputs."]
   ]],
   ["Preview, Run and results",[
      ["Preview","Read headers, plan groups and estimate storage. OK means eligible. Check EXCLUDED reasons and warnings. At least one group must be ready. Refresh after changing settings."],
      ["Run","Start the reviewed plan after confirmation. If blocked, check the preview summary, selection, scale, catalog and confirmation. A successful export alone does not establish a valid solution."],
      ["Cancel","Close setup without starting processing. During a run use Stop after this group."],
      ["PBPP_Output","Look inside the selected output folder and open the UTC timestamp for your run. Stacks contains solved masters. Unsolved contains failed or skipped solves. Converted contains format conversions. Ignore .partial.fits files."],
      ["Reports","results.csv lists status, WCS and output paths. ACCEPTED means an image was produced. SOLVED confirms a WCS check. Inspect aperture and sky coverage with the validity masks. timings.csv lists durations in milliseconds. manifest.json supports resume."],
      ["Temp","Intermediate or incomplete products can remain here. Use the paths in results.csv for the final images."]
   ]]
   ];
}

function pbppTips() {
   let map=new Map;
   for(let topic of pbppTopics())for(let item of topic[1])map.set(item[0],item[1]);
   return map;
}
function pbppHelpText(pages,index,query) {
   let words=query.trim().toLowerCase().split(/\s+/),lines=[];
   pages.forEach(([title,items],i)=>{
      if(!query.trim() && i!==index)return;
      let hits=items.filter(([key,body])=>words.every(w=>(title+" "+key+" "+body).toLowerCase().includes(w)));
      if(!hits.length)return;
      lines.push(title.toUpperCase(),"");
      for(let [key,body] of hits){
         lines.push(key);
         let line="";
         for(let word of body.split(" ")){
            if(line.length+word.length>73){lines.push(line);line="";}
            line+=(line?" ":"")+word;
         }
         lines.push(line,"");
      }
   });
   return lines.join("\n") || "No matches. Try a shorter word, or clear the search to browse topics.";
}
class PBPPHelpDialog extends Dialog {
   constructor(start) {
      super();
      this.windowTitle="PBPP "+VERSION+"   |   User guide";
      let pages=pbppTopics(),layout=new VerticalSizer;
      this.sizer=layout;layout.margin=12;layout.spacing=8;
      let top=new HorizontalSizer;top.spacing=6;layout.add(top);
      let topics=new ComboBox(this),search=new Edit(this),caption=new Label(this);
      caption.text="Search all topics";
      pages.forEach(([name],i)=>topics.addItem((i+1)+"  "+name));
      topics.currentItem=start||0;
      top.add(topics);top.add(caption);top.add(search,100);
      let clear=new PushButton(this);clear.text="Clear search";top.add(clear);
      let body=new TextBox(this);body.readOnly=true;body.setMinSize(650,360);layout.add(body,100);
      let bottom=new HorizontalSizer;bottom.spacing=6;layout.add(bottom);
      let back=new PushButton(this),next=new PushButton(this),status=new Label(this),close=new PushButton(this);
      back.text="Previous";next.text="Next";close.text="Close";
      bottom.add(back);bottom.add(next);bottom.add(status);bottom.addStretch();bottom.add(close);
      function show(i,q){
         let filtering=!!q.trim();
         topics.enabled=!filtering;
         back.enabled=!filtering && i>0;next.enabled=!filtering && i+1<pages.length;
         status.text=filtering?"Search results":("Topic "+(i+1)+" of "+pages.length);
         body.text=pbppHelpText(pages,i,q);
      }
      function go(i){topics.currentItem=i;show(i,"");}
      topics.onItemSelected=i=>show(i,"");
      search.onTextUpdated=q=>show(topics.currentItem,q);
      clear.onClick=()=>{search.text="";show(topics.currentItem,"");};
      back.onClick=()=>go(topics.currentItem-1);next.onClick=()=>go(topics.currentItem+1);
      close.onClick=()=>this.ok();
      show(topics.currentItem,"");this.adjustToContents();
   }
}
