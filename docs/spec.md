# Neon Parcel Dash - Product Spec (Plan Mode)

## Product framing
- Genre: One-finger lane-switch courier runner
- Platform: Android phones, portrait, minSdk 24
- Core loop: Switch lanes to deliver parcels, dodge traffic drones, and chain risky pickups for higher scores

## Structured discovery Q&A
1. Question: What is the immediate 10-second hook?
Answer: "I can tap once to switch lanes and survive the next hazard while grabbing neon parcels."
2. Question: What player skill is tested?
Answer: Fast lane commitment, route reading, and timing under rising pressure.
3. Question: What is target session length?
Answer: 45-120 seconds per contract attempt.
4. Question: What creates replay value?
Answer: Deterministic routes allow mastery runs, better stars, and streak continuation.
5. Question: How is frustration reduced?
Answer: One shield charge absorbs exactly one collision each contract.
6. Question: How does risk/reward work?
Answer: Parcel chains and near-miss bonuses reward aggressive routing, but failed switches still end runs.
7. Question: What is technically safest for MVP?
Answer: Pure Kotlin deterministic engine + Canvas view + SharedPreferences persistence.
8. Question: What is intentionally out of scope?
Answer: Audio pipeline, cosmetics shop, online leaderboards, and cloud sync.

## Explicit assumptions
- Three lanes are enough for meaningful tactical switching on phone screens.
- Players accept deterministic seeded routes if runs are short and progression is clear.
- One shield charge is enough fairness for MVP without removing tension.
- Local persistence (best score, stars, streak) is sufficient for first release.
- Canvas UI is acceptable for MVP speed and low dependency risk.

## USP
Neon Parcel Dash is a deterministic courier runner where one-finger lane switching, route memorization, and a single shield create high-tension mastery loops in under two minutes.

## Differentiators (3)
1. Deterministic obstacle and parcel routes for reproducible balancing and repeatable skill runs.
2. Transparent one-charge shield fairness mechanic that saves one mistake but preserves stakes.
3. Risk-first scoring model combining parcel chains and near-miss bonuses.

## Retention hooks (3)
1. Persistent best score chase.
2. Best stars per contract with mastery improvement feedback.
3. Daily clear streak to encourage short repeat sessions.

## Quality bars (3)
1. Readability: lane state, shield status, and progress are always visible.
2. Control response: lane switch taps must feel immediate and bounded.
3. Fairness: shield usage, fail states, and stars are deterministic and predictable.

## MVP scope
- Included:
  - 3 contract tiers with deterministic generated routes
  - One-finger lane switching (tap left/right road side)
  - Risk/reward scoring (distance + parcels + near miss + risk bonus)
  - One shield charge per contract attempt
  - Retry and next-contract flow
  - Persistent best score, best stars, and streak
  - Custom Canvas HUD + lane rendering
- Excluded:
  - Audio/haptics polish pass
  - Cosmetics/themes
  - Multiplayer/leaderboards/cloud save
  - Monetization systems

## Test strategy
- Unit tests cover:
  - Route generation determinism and lane bounds
  - Lane switch boundaries
  - Scoring behavior for safe progress and parcel collection
  - Shield fairness (single-use absorption)
  - Fail conditions after shield consumption
  - Contract progression, campaign completion, retry/reset
- Verification command:
  - `./gradlew test assembleDebug`
