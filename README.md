# PhotometricBatchPreprocessing (PBPP)

PBPP is an experimental PixInsight script for preparing linear images for differential photometry. It registers each group against a reference from that group, integrates the frames and writes single-image FITS files in native Float32, unsigned UInt16 or experimental Float32 ADU. It can also plate solve existing masters without repeating registration or integration.

**Alpha 0.7.1** targets PixInsight 1.9.6 on Windows with PJSR V8 and ImageSolver 6.7.0. Validate timestamps, stellar fluxes and aperture coverage on your own data before using the results for scientific measurements.

**Developed by [Mario Sandri](https://www.astronomiavallidelnoce.it)** · [Report an issue](https://github.com/marioastro/PixInsight-PhotometricBatchPreprocessing/issues)

## Install through PixInsight

1. In **Resources → Updates → Manage Repositories**, click **Add** and paste the URL below, including the final slash.
2. Run **Resources → Updates → Check for Updates**. Select PhotometricBatchPreprocessing and restart PixInsight when prompted.
3. Launch **Script → Utilities → PhotometricBatchPreprocessing**. Register only one copy if you previously installed the script manually.

```text
https://raw.githubusercontent.com/marioastro/PixInsight-PhotometricBatchPreprocessing/main/
```

The update package targets PixInsight 1.9.6 on Windows. For manual installation, [download the runtime ZIP](PhotometricBatchPreprocessing-v0.7.1.zip). Keep the PBPP directory together. For feedback, include the PixInsight and PBPP versions and a minimal example. Remove personal paths, notification credentials and private data first.

## Convert solved masters

Choose **FITS Export / Conversion**, select the masters and a separate output folder, then apply **Phoranso** for compatible green masters. Check the scale, bands and overrides before Preview. See [FITS export and Phoranso](PHORANSO.md) for the full procedure and scientific limitations.

## Manual installation

1. Extract the package. Keep all ten `.jsh` files next to `PhotometricBatchPreprocessing.js`. Preserve CRLF line endings on Windows.
2. In PixInsight, choose **Script → Feature Scripts → Add** and select the PBPP folder. Launch **Utilities → PhotometricBatchPreprocessing**. Alternatively, open the main script in the JavaScript editor and press F9.
3. For offline solving, configure the Gaia process with a compatible set of XPSD files. Blind solving also requires an astrometric index. The **Automatic (online allowed)** option permits online catalog searches using field coordinates.

## Built-in help

Click **Help** beside **Preview**. The guide opens at Quick start, Plate solving or FITS format depending on the selected mode. Use the topic list or Previous and Next. Search across all topics with words such as **gap**, **gain** or **WCS**. **Clear search** restores navigation. Hover over controls for tips. No internet connection is required.

## First run

1. Select **Stack light frames**, then **Input folder** or **Select files**. Choose an **Output folder**. Start with a small set of linear light frames. **Use folder** clears the explicit file selection.
2. Select **Mono / debayered RGB** for monochrome data or previously debayered RGB. For raw color data, choose the correct mosaic pattern. Confirm the orientation of the first row as read by PixInsight.
3. Set **Frames**, **Minimum**, **Max gap** and **Max span**. A positive duration overrides frame count and ends each group once the cumulative exposure reaches the requested duration. Gap is measured between exposure starts. Span runs from the first start to the last end.
4. Leave **Plate solve each FITS** enabled for independent solutions. Leave the seed fields empty to use header data or blind solving. If necessary, enter RA and Dec in decimal degrees and the scale in arcseconds per output pixel. The pointing estimate may differ from the target position.
5. Click **Preview**. Review the groups, exclusions, timing and disk estimate. Confirm the input conditions, then click **Run**. Use **Abort** in the PixInsight console to interrupt processing. A native process may need to finish first.

The **Seestar S50** preset selects 12 frames, a minimum of 8, a 120-second maximum gap and a 450-second maximum span. It selects GRBG, VNG and the green channel, clears calibration masters and excludes partial groups. These are starting values for one acquisition pattern. Check the mosaic, observing cadence and temporal smearing before use.

## Batch progress and notifications

Click **Run** to open the progress window. It shows the current group, operation, elapsed time, estimated time remaining, output counts, and per-operation times for the current group and batch. Only eligible groups count toward completion. The estimate uses completed groups and can vary as processing costs change. Native processes may temporarily delay screen updates.

**Stop after this group** finishes the current group and preserves its checkpoint. Closing the monitor requests the same stop. Use the PixInsight console for an immediate abort request. Reports/timings.csv records operation, group and batch durations in milliseconds and UTC completion timestamps. Group and batch times include overhead such as synchronous notification delivery. Do not sum operation, group and batch rows together.

Notifications default to **Off**. Select **Event script…** and choose a trusted local JavaScript file for this run. The file executes with PixInsight privileges and can access files and the network. The script path and contents are excluded from saved profiles and run manifests. Keep scripts containing credentials outside the repository.

| Notifications | Events |
| --- | --- |
| Summary + errors | Failed groups, unsuccessful plate solves and the final batch summary |
| Each group | One completion message per eligible group and the batch summary |
| Each operation | One message per completed or failed processing step and the batch summary |

For a long session, try **Summary + errors** first. Detailed mode can generate hundreds of messages. Delivery is synchronous and may slow the batch. A thrown exception disables notifications for the remainder of the run. A provider can fail silently.

PBPP adapts text completion events for The Space Koala Telegram Event Script v1.0.0 by Luca Bartek and Roberto Sartori. Select your own configured copy. PBPP supplies env.event = "done", env.name, env.status, env.statusMessage, env.kind, env.groupId, env.durationMs, a persistent state object and OperationBlockStatus. Names include the PBPP prefix and elapsed time. The adapter does not supply images, paths, WBPP group objects or WBPP start/end events. It does not implement the complete WBPP API. No third-party notification script or credentials are bundled.

## Output

Each run creates a UTC-stamped folder under `PBPP_Output`.

| Folder | Contents |
| --- | --- |
| Converted | Converted masters. Check WCS status before import |
| Stacks | FITS masters with verified WCS |
| Unsolved | Masters for which solving failed or was disabled |
| Reports | Input manifest, results.csv, group checkpoints and validity masks |
| Temp | Pre-WCS copies and retained or incomplete intermediate products |

Ignore files ending in `.partial.fits`. In **results.csv**, check both **status** and **WCS**. ACCEPTED means processing produced a master. SOLVED means the WCS passed the reopening check. REUSED rows point to products in an earlier run. Previous reports are left unchanged.

### Existing masters and interrupted runs

- Choose **Existing masters** and select the earlier **Unsolved** folder directly. Leave **All channels** selected for a monochrome master. PBPP can recover pointing estimates from a matching sibling `Reports/manifest.json`. Calibration and debayering are skipped. A multi-image XISF must contain exactly one identifiable MasterLight image. Verify single-image inputs yourself.
- With solving enabled, **Keep existing linear WCS** attempts to transfer an existing linear solution when geometry is unchanged. Disable it to force a new solution. Spline solutions require a new fit. Disabling solving exports an unsolved FITS file.
- **Resume from** opens the earlier run folder containing Reports. Versions 0.5.0, 0.5.1 and 0.6.0 share a processing signature. Preview again before running. PBPP compares paths, file sizes, modification times, processing parameters and output records. This check does not hash pixel data. Keep previous files in place. Failed groups and requested but unsuccessful solutions are retried.
- **New run** clears the resume link. **Save** and **Load** store one profile in PixInsight settings. To change the reference for only one failed group, select its inputs from the previous report.

## Processing and interpretation

- PBPP separates folders, including GROUP_* folders, and incompatible acquisition configurations. Nights change at 12:00 UTC. Put separate sessions in separate folders when metadata is incomplete. Frames without DATE-OBS form a separate series in natural filename order, without verifiable timing or gap checks.
- Optional bias, dark and flat masters are applied before CFA processing. FITS calibration inputs are converted to temporary XISF files. Use matching dark durations, a dark containing bias when supplying a separate bias, and a calibrated flat. Dark optimization is off and the output pedestal is zero. Inspect backgrounds and clipping. The script cannot determine the full calibration history from headers.
- VNG green is an instrumental channel. Do not label it Johnson V without validation. Direct CFA modes use the selected pattern and bypass VNG. G1 and G2 are separate photosites in top-down scan order within each 2×2 block. Image dimensions are halved and sample pitch doubles. CFAOFFX and CFAOFFY record zero-based offsets. **Separate R, G, B** runs three independent processing passes.
- StarAlignment uses rigid transformations. The default reference is the first frame. The middle frame and an experimental contrast-based choice are available. Contrast can favor noise or artifacts. The reference enters the integration once. Registration failures stop the group.
- The default integration is an unweighted average without normalization or rejection. PBPP checks valid pixels against the arithmetic mean within 10⁻⁶ on the [0,1] scale. Experimental 3-sigma clipping requires at least eight frames. With clipping, delta_max reports the difference from the unclipped mean and timestamps still refer to the full group.
- The mask excludes locations where any registered sample reaches zero or one in the selected channel, or any channel for RGB. Check the full aperture and sky annulus, including any comparison stars. Inspect saturation in the original frames. The mask is an approximation of coverage.
- DATE-OBS is assumed to be the UTC start on confirmation. EXPTIME and TOTALEXP record the exposure sum, while pixels are averaged. DATE-AVG is the mean of exposure midpoints. TELAPSE includes gaps. Avoid applying a second midpoint correction. Verify downstream time handling.
- ImageSolver fits a linear solution without distortion correction. PBPP adjusts the CD matrix for top-down FITS rows, reopens the file and checks nine positions within 0.01 pixel. This measures serialization fidelity. Assess sky accuracy separately using stellar residuals. The solver may update center coordinates and focal length. Float32 samples are checked after reopening.
- **PSF** enables median eccentricity estimation from up to 200 sources. FWHM describes bright stars when available. The seed_position field checks the initial pointing only.

## Development

See [TEST.md](TEST.md) for validation steps and limitations, and [CHANGELOG.md](CHANGELOG.md) for changes. Development references include the installed PJSR object documentation, Gaia documentation, ImageSolverEngine.js 6.7.0, AstrometricMetadata.js, AstronomicalCatalogs.js, BatchFormatConversion and WBPP 3.3.1 process parameters. PBPP uses the installed PixInsight libraries. No PixInsight source files are bundled. A PBPP distribution license has yet to be selected.
