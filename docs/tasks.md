# Neon Parcel Dash - Tasks

## P0 MVP
- [x] Plan-mode docs updated (`docs/spec.md`, `docs/technical-plan.md`, `docs/tasks.md`)
- [x] Replace prior gameplay with one-finger lane-switch courier runner
- [x] Implement pure Kotlin `NeonParcelEngine.kt` with deterministic route generation
- [x] Add shield fairness mechanic (single shield charge per contract)
- [x] Implement risk/reward scoring and contract progression snapshots
- [x] Add `NeonParcelProgressManager.kt` for best score, best stars, streak
- [x] Implement `NeonParcelView.kt` Canvas UI (lanes, rider, parcels, obstacles, HUD, controls)
- [x] Rename package/app to `com.iamconanpeter.neonparceldash` and app label to Neon Parcel Dash
- [x] Replace unit tests for determinism, lane bounds, scoring, shield, fail, progression/reset
- [x] Update README build instructions
- [x] Run `./gradlew test assembleDebug`

## Post-MVP
- [ ] Audio/haptics polish
- [ ] More contract themes and procedural variants
- [ ] Daily contract challenge mode
