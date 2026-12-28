# FITS export and Phoranso

## Convert a session

1. Select **FITS Export / Conversion**, then a folder of linear masters or individual files. Keep output outside the input tree. Enable subfolders only for folders containing masters. This path skips calibration, debayering, alignment, integration and solving.
2. Select **Phoranso** for green masters on a verified 65535 ADU per unit scale. This sets UInt16, TG and V and clears gain and filter overrides. Applying this preset in light stacking also selects GRBG VNG green, groups of 12, minimum 8, 120 s gap, 450 s span, first reference, complete groups, no clipping and plate solving. Check the sensor pattern and calibration separately.
3. Enter **Object override** only for a verified identification. Leave **FILTER override** blank to preserve the physical filter. ORIGOBJ and ORIGFILT retain original nonempty values when changed. A name change leaves pointing and WCS intact. Check target coordinates independently.
4. Check the linear-data confirmation, click **Preview**, review exclusions, then **Run**. Use PBPP_Output/<run>/Converted and Reports/results.csv. Import SOLVED products into Phoranso with solving skipped. A missing WCS stays missing. Incomplete or unverifiable solutions fail the check. Ignore partial files.
5. For fresh stacks, choose the export format before starting. Keep native masters for repeat testing.

## Representation and limits

Standalone conversion supports one uncompressed primary mono or three-plane FITS image. Inputs are Float32 with BSCALE 1 and BZERO 0 or unsigned 16-bit with BSCALE 1 and BZERO 32768. Preview reads up to 64 header blocks. Select integrated images only. No extensions, compressed data, BLANK pixels or raw mosaics. Memory use includes input, output, readback and WCS windows.

Native normalized Float32 uses [0,1]. Untagged floats are assumed normalized. Verify the input and supply an independently measured positive ADU per unit scale. UInt16 and Float32 tagged BUNIT ADU or PBPPFMT ADU32 are already in ADU. Use conversion mode for these files. PixInsight may rescale float ADU in memory when opening a window. Only geometry is checked through that reader.

For normalized x and scale S, Float32 ADU stores float32(x × S). UInt16 stores round(x × S) − 32768 as signed big-endian samples with BITPIX 16, BSCALE 1 and BZERO 32768. This introduces at most 0.5 ADU quantization per pixel. No image-dependent stretch, clipping or multiplication by frame count. Invalid ranges fail. PBPPSCL records S when available. Export replaces structural and selected metadata, removes stale checksums and extrema, and appends HISTORY. The writer compares every byte on readback. WCS verification compares nine positions within 0.01 px. Absolute astrometric accuracy requires independent star checks.

Check minimum, maximum, mean, sampled median and MAD, zero and 65535 counts, maximum rounding error and time_check. These counts cannot establish sensor linearity or exclude saturation in individual exposures. Masks remain separate. Use original masks to verify apertures and sky annuli.

## Photometry

FILTER describes optics. PBPPCHAN identifies the extracted plane. PHOTBAND Auto maps G/G1/G2 to TG, R to TR and B to TB. REFBAND specifies the comparison catalog band. Green referenced to V remains untransformed TG. Verify report labels before submission.

GAIN may be a camera setting. PBPPEGS records a supplied single-frame gain. Use Effective e−/ADU only for a measured output gain. A scale change archives an existing EGAIN in ORIGEGAI when no replacement is supplied. The ideal N × single model requires an explicitly confirmed independent equal mean with known NCOMBINE. Avoid it for interpolation, calibration, resampling, rejection and correlated noise. Leave gain fields empty when unknown.

Phoranso 1.1.3.9 replication settings for the green IRCUT trial

- Map V to V and IRCUT. Use FWHM factor 1.5, gap 4 px, annulus 8 px, mean ensemble and median sky. Exclude stars in the annulus and allow very faint targets.
- Skip solving for verified WCS. Disable perfectly aligned images, science calibration, extinction and transformation.
- Report thresholds were minimum SNR 5, maximum 40000 ADU and maximum eccentricity 0.7. Recheck these against the camera. The trial field measured about 2.38 arcsec/px and 76 arcmin height. Defaults of 1.4 arcsec/px, 35 arcmin and 0.6 e−/ADU are unverified.

## Timing

Preserve DATE-OBS (UTC start), DATE-END, DATE-AVG, MJD-AVG, EXPTIME, TOTALEXP, TELAPSE and NCOMBINE. Check the actual measurement JD against MJD-AVG + 2400000.5. Gaps make start plus half the summed exposure unreliable. The first trial had JD 2461378.2383712 near the start, about 98.38 s before the weighted midpoint. Start plus 60 s would still be about 38.38 s early. PBPP checks internal consistency and leaves the timestamps intact. [Historical Phoranso release notes](https://www.cbabelgium.com/Phoranso/) do not establish which timestamp version 1.1.3.9 uses for the final measurement. Verify exported measurements before scientific use.

## Validation scope

PixInsight 1.9.6 converted 89 main and four review masters with preserved WCS and consistent time metadata. Independent byte decoding matched the expected rounding for all 93. Three masters matched all three encodings. A raw camera image reproduced original ADU within 0.00186 ADU after scaling normalized samples by 65535. This validates that scale for the tested data only. The previous user trial succeeded on three UInt16 images. Import, SNR, timing and photometric accuracy of this release still require testing in Phoranso. Float ADU interoperability is experimental.
