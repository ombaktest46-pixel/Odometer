# MOTO ODO 2.0 Feature Notes

## Data safety

- Application ID remains `com.aistudio.motoodo.vxkrmp`.
- Room migrates from version 1 to version 2 with explicit SQL and no destructive fallback.
- Permanent odometer remains in DataStore and is never reduced when trip history, maintenance, or exploration data is reset.
- Exploration data is stored separately from trip history. Deleting trip history does not delete explored routes; a separate confirmed action exists in Settings.
- Backup schema v2 exports trips, exploration points, milestones, maintenance, maintenance history, fuel configurations, odometer, and all relevant visual/GPS/widget/milestone settings. Missing v2 arrays in a v1 backup are treated as empty and defaults are created.

## GPS and milestones

- Existing Fused Location foreground service, persistent notification, partial wake lock, boot/update recovery, watchdog, accuracy filters, calibration, and motion processor are retained.
- Valid moving samples update permanent/trip odometers, active route, minimum/average/maximum speed, and milestones.
- Milestones use cumulative accepted trip distance, not radius from the start. Coordinates and timestamps are interpolated on the crossing segment.
- Active route and milestones are persisted in DataStore for process recreation, then moved into Room when the ride is finalized.

## Maintenance

Each component stores independent yellow/orange/red kilometer thresholds, last-service odometer/date, and optional time interval. The displayed state uses the more urgent result of distance and time. The percentage/progress is an interval reminder only; it is not a physical sensor reading.

## Fuel estimates

Fuel configurations are stored with an effective timestamp. Dashboard and Statistics calculate daily, weekly, and monthly liters/cost per trip using the configuration effective on that trip date. These values represent estimated fuel used, not fuel purchased.

## Map performance

- Raw GPS data is retained.
- Rendering uses cached `remember` geometry and zoom-dependent RDP simplification.
- Separate trip segments remain separate; long time/distance gaps are not connected.
- Tile memory cache, bounded route tile coverage, background tile loading, and request cancellation behavior from the original renderer are retained.
- Widget map rendering uses a bounded bitmap snapshot and never keeps the interactive map engine alive.
