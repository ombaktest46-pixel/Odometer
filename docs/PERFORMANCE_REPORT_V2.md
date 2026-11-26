# Map Performance Report

## Baseline findings

- New trips were permanently reduced to 350 points before storage.
- Route bounds, projections, and paths could be rebuilt from the full route during Compose redraws.
- Widget updates were triggered by every foreground-service notification update.
- Exploration history had no independent indexed store.

## Implemented changes

- Raw accepted points are retained for new trips and copied into indexed `exploration_points` rows.
- RDP simplification is rendering-only and changes tolerance by zoom/preview mode.
- Simplified geometry and projected bounds are memoized by route and zoom inputs.
- Separate sessions remain separate and are never joined by a synthetic line.
- Exploration indices cover trip, timestamp, and coordinate bounds for future spatial queries.
- Widget 4x2 uses a bounded 1000x430 bitmap and simplified geometry; no continuous map engine or per-update tile request.
- Widget refresh is adaptive: approximately 30 seconds while moving, 120 seconds while stopped, plus important state/milestone events.

## Validation status

Kotlin/KSP compilation passed. FPS, 16.7 ms frame target, memory pressure, network request count, and 20k/50k/100k pan/zoom measurements are **not claimed** until an x86_64 emulator or physical device profile is run. The included 100,000-point codec test is prepared for CI execution.

## Remaining optimization opportunities

- Add an R-tree or geohash-backed viewport query if device profiling shows Room loading all exploration points is the next bottleneck.
- Add disk-backed thumbnail/snapshot cache invalidation keyed by route revision.
- Measure tile decode concurrency and add a bounded disk cache only under the selected provider's policy.
