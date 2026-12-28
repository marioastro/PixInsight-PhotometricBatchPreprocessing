# Changelog

## 0.7.1 Alpha · 2026-12-28

- Added searchable offline Help with eleven topics, mode-specific opening pages and tooltips.
- Kept 0.7.0 run manifests compatible. Processing algorithms are unchanged.

## 0.7.0 Alpha · 2026-12-17

- Added standalone FITS conversion, UInt16 and experimental Float32 ADU export, with byte readback and WCS checks.
- Added the Phoranso preset, target and filter overrides, instrumental bands and explicit gain settings.
- Added scale, sample statistics, rounding and timing diagnostics to results.csv.

## 0.6.0 Alpha · 2026-12-17

- Added a live operation monitor with timing history, estimated time remaining and a stop-after-group control.
- Added Reports/timings.csv and optional text event scripts with three levels of detail. Notification settings apply only to the current run.
- Kept 0.5.x processing checkpoints compatible.

## 0.5.1 Alpha · 2026-12-17

- Switched folder and file pickers to directoryPath, filePath and filePaths in the main dialog and synthetic test.
- Translated the interface, diagnostics, reports, tests and user documentation to English. New runs write results.csv with English column names and status values.
- Kept 0.5.0 checkpoints compatible. Closing the dialog without starting a batch now prints a console message.

## 0.5.0 Alpha · 2026-12-17

- Added Gaia plate solving and a nine-point WCS round-trip check. Added existing-master processing, linear WCS transfer and seed recovery from older manifests.
- Added optional calibration, temporary XISF conversion, direct CFA extraction, separate RGB outputs, reference selection, experimental sigma clipping and PSF metrics.
- Added the S50 preset, profile storage, resume, disk estimates, channel-specific masks and preview diagnostics.

## 0.1.1 Alpha · 2026-12-16

Fixed the Windows empty-script issue with CRLF line endings. Updated the V8 engine directive, feature ID and dialog constructor.

## 0.1.0 Alpha · 2026-12-16

Initial modular PJSR implementation with group preview, local registration, integration, FITS output, timing, masks and reports.

## 0.0.1 · 2026-12-16

Initial specifications.
