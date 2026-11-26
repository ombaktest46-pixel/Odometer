# Changelog

## MOTO ODO 2.0 - 2026-11-26

### Added

- Dark HD dashboard matching the supplied composition: scenic motorcycle header, permanent odometer left, live Exploration Map right, four maintenance cards, seven-day distance chart, fuel estimate, and rounded four-tab navigation.
- Safe Room schema v2 with permanent exploration points, kilometer milestones, maintenance configuration/history, and effective-dated fuel configuration.
- Multi-threshold maintenance defaults:
  - Oil: 1,000 / 1,500 / 2,000 km.
  - Brake: 3,000 / 4,000 / 5,000 km.
  - Tire: 5,000 / 7,500 / 10,000 km.
  - Service: 2,000 / 3,000 / 4,000 km.
- Green, yellow, orange, and red maintenance states, optional time interval, independent reset, legacy baseline odometer input, history persistence, and threshold notifications.
- Kilometer milestone intervals: off, 500 m, 1 km, 2 km, and 5 km; interpolation follows cumulative valid trip distance.
- Widget 4x2 with cached vector map snapshot, active/historical routes, milestones, odometer, GPS/tracking status, and maintenance indicators.
- Native splash screen using the supplied dark scenic artwork.
- Backup JSON schema v2 while retaining import compatibility with schema v1.
- Full v2 settings backup, visible maintenance history, history date filters, and daily/weekly/monthly effective-dated fuel estimates.

### Changed

- Route storage no longer samples new trips to 350 points; raw accepted GPS points are preserved.
- History overview uses permanent exploration data and does not connect separate trips.
- Map rendering applies zoom-dependent Ramer-Douglas-Peucker simplification without mutating stored GPS data.
- Widget updates are throttled while moving/stopped and forced for important events such as milestones.
- Default visual theme is dark while existing theme selection remains available.

### Fixed

- Removed destructive Room migration fallback.
- Removed legacy simulation cleanup behavior that could reset odometer data on first run.
- Added moving minimum-speed persistence so stopped/invalid samples do not force the value to zero.
