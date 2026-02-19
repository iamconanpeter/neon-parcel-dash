# Neon Parcel Dash - Technical Plan

## Architecture
- `MainActivity`: hosts `NeonParcelView`.
- `NeonParcelView`: custom Canvas renderer + touch controls + fixed tick loop.
- `NeonParcelEngine`: pure Kotlin deterministic state machine for route generation, lane switching, scoring, fairness, and progression.
- `NeonParcelProgressManager`: SharedPreferences persistence for best score, best stars, and streak.

## Engine model
- `Phase`: `RUNNING`, `CONTRACT_COMPLETE`, `FAILED`, `CAMPAIGN_COMPLETE`
- `StepResult`: tick outcomes (`ADVANCED`, `PARCEL_COLLECTED`, `SHIELDED_HIT`, `CONTRACT_COMPLETE`, `FAILED`, `LOCKED`)
- `LaneChangeResult`: lane movement outcomes with explicit boundary feedback
- `ContractSpec`: `id`, `title`, `baseSeed`, `segmentCount`
- `RouteSegment`: obstacle lane + parcel lane (deterministic)
- Snapshot fields:
  - Contract/run indices and phase
  - Runner lane and segment progression
  - Score, parcels, chains, near misses, risk bonuses
  - Shield availability/consumption
  - Stars for contract and campaign total
  - Current + upcoming route slices for Canvas rendering

## Deterministic route generation
- Engine uses a deterministic LCG seeded by contract seed.
- Generator outputs bounded lane indices (`0..laneCount-1`) for obstacle/parcel placement.
- Same inputs always produce same route; route is validated for segment length and lane bounds.

## Runtime flow
1. Contract loads with generated route and runner centered.
2. User taps road left/right half to change lane.
3. View tick calls `advanceStep()` at fixed interval.
4. Engine resolves obstacle/parcels, scoring, shield usage, and fail/clear state.
5. On clear, UI records persistence snapshot and allows next contract.
6. On fail, retry restarts current contract deterministically.

## Fairness mechanic
- One shield charge per contract attempt.
- Collision while shield is available consumes charge and run continues.
- Next collision fails contract immediately.

## Scoring and stars
- Distance survival points per safe segment.
- Parcel collection score with chain scaling.
- Near-miss bonus for adjacent obstacle survival.
- Additional risk bonus when parcel pickup forces immediate future lane change.
- Stars are computed from risk/performance and shield usage.

## Persistence
- `recordContractClear(contractId, score, stars, epochDay)` updates:
  - Global best score
  - Best stars for the contract
  - Daily streak and last clear day
- Read methods:
  - `bestScore()`
  - `bestStars(contractId)`
  - `streakDays()`

## Validation
- Unit tests verify deterministic generation, lane boundaries, scoring, shield fairness, fail behavior, progression, retry/reset.
- Build verification:
  - `./gradlew test assembleDebug`
