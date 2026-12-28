# PBPP validation

## Automated checks

Run `node tests.cjs` in the PBPP directory. Node.js is only needed for development. The checks cover JavaScript syntax, CRLF line endings, picker properties, grouping, gaps, midnight, duplicates, missing and malformed dates, mixed exposures, masks, mean verification, CFA planes, scale and reference selection.

## Progress and event checks

The 0.6.0 native smoke test completed two synthetic groups and wrote 18 operation records, two group totals and one batch total. A local console-only handler received simulated success, failure and summary events. No Telegram requests were made. Node tests cover event filtering, persistent state, timing format and a handler that throws.

For a manual check, run two small groups and watch the elapsed time and operation table. Request **Stop after this group** during group one. Verify only the first checkpoint exists and resume to process group two. Test real messaging only with a trusted, configured script and a recipient who expects the messages.

## Native smoke test

Open Synthetic.js in the PixInsight JavaScript editor and press F9. Choose an empty output folder. Inspect the console and native-*.txt. The test creates a unique folder with 24 synthetic 512×512 images, deterministic noise, 180 stars, rotations and shifts. It also constructs the PBPP dialog. The artificial star field has no sky counterpart and the test leaves solving disabled.

1. Expect two masters with 12 accepted inputs each. Check Reports/results.csv for frame0 and frame12 as the respective local references.
2. Check BITPIX = −32, NCOMBINE = 12 and EXPTIME = TOTALEXP = 120. Expected DATE-AVG values are 2026-01-01T23:59:00.000 and 2026-01-02T00:01:00.000 UTC.
3. Compare centroids with each reference. The two masters should retain approximately 0.35 radians of relative rotation. Measure isolated stellar fluxes with identical apertures and local sky estimates. Inspect masks and delta_max.
4. In the main dialog, test Input folder, Output folder, Select files, all three calibration pickers and Resume from. Cancel each picker once. Verify the console does not report deprecated properties. Canceling the main dialog should print a message without starting a batch.
5. On copies, introduce a damaged file, a time gap and a short series. Check the preview and manifest. Abort and resume a run. Confirm previous products are preserved. Change a processing parameter and verify incompatible products are recomputed.

## Reference runs on PixInsight 1.9.6 for Windows

Alpha 0.5.0 passed the native two-group smoke test and processed 12 synthetic frames with FITS calibration masters converted to XISF and sigma clipping enabled. A resume test reused an earlier solution. A linear FITS WCS transfer passed the reopening check.

One real 12-frame GRBG group solved with both VNG green and direct G1 extraction at approximately 2.376 and 4.753 arcseconds per pixel. All 89 existing masters in a test session solved against local Gaia DR4. Pixel bytes and timestamps were unchanged. Four of eleven failed groups produced solutions with a middle reference. Two of those four had less than 4% common coverage. These results do not establish photometric accuracy.

## Further checks

Test multi-image XISF files with reordered rejection maps, a unique MasterLight ID and ambiguous IDs. Check separate RGB output, blind and online solving, manual cancellation, and downstream time handling in Phoranso and SIPS. Assess aperture coverage, control-star scatter, SNR, FWHM, eccentricity, execution time and disk usage. Set scientific tolerances for the intended observing program before publishing measurements.

## FITS conversion regression

Run node tests.cjs for synthetic big-endian endpoints, midpoint rounding, ADU round trip, scale, provenance, band, gain and invalid sample tests. In PixInsight run Synthetic.js, then select three solved green normalized masters in conversion mode. Run three separate exports with the same verified scale and different sample formats. Follow PHORANSO.md. Compare raw arrays with the formulas there and verify original files remain unchanged. Test a missing WCS, malformed header, mask and mixed folder. Review exclusions, error rows and partial files.

In Phoranso use separate sessions per format and identical stars and settings. Compare sky, flux, SNR, peak, instrumental and differential magnitude, uncertainty, report band and measurement JD. Compare the RMS of check minus reference around its mean on identical accepted epochs across the session. Record rejected epochs and reasons. Repeat with independent software before claiming interoperability.

## Offline help

Open Help from all three processing modes. Check the starting topic, search for Max span, clear the search and navigate with Previous and Next. Close the guide after Preview and verify the selection and plan remain unchanged. Hover over the confirmation box in stacking and conversion modes.
