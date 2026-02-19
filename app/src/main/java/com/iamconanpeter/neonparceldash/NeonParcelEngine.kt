package com.iamconanpeter.neonparceldash

import kotlin.math.abs

class NeonParcelEngine(
    private val contracts: List<ContractSpec> = defaultContracts(),
    private val laneCount: Int = DEFAULT_LANE_COUNT,
    private val routeFactory: (ContractSpec, Int) -> List<RouteSegment> = { contract, lanes ->
        generateRoute(contract.segmentCount, lanes, contract.baseSeed)
    }
) {
    enum class Phase {
        RUNNING,
        CONTRACT_COMPLETE,
        FAILED,
        CAMPAIGN_COMPLETE
    }

    enum class StepResult {
        ADVANCED,
        PARCEL_COLLECTED,
        SHIELDED_HIT,
        CONTRACT_COMPLETE,
        FAILED,
        LOCKED,
        CAMPAIGN_COMPLETE
    }

    enum class LaneChangeResult {
        MOVED_LEFT,
        MOVED_RIGHT,
        AT_LEFT_BOUNDARY,
        AT_RIGHT_BOUNDARY,
        LOCKED
    }

    data class ContractSpec(
        val id: String,
        val title: String,
        val baseSeed: Long,
        val segmentCount: Int
    )

    data class RouteSegment(
        val obstacleLane: Int?,
        val parcelLane: Int?
    )

    data class Snapshot(
        val contractIndex: Int,
        val contractTitle: String,
        val phase: Phase,
        val laneCount: Int,
        val runnerLane: Int,
        val segmentIndex: Int,
        val totalSegments: Int,
        val currentSegment: RouteSegment?,
        val nextSegments: List<RouteSegment>,
        val score: Int,
        val distance: Int,
        val parcelsCollected: Int,
        val parcelChain: Int,
        val bestChain: Int,
        val nearMisses: Int,
        val riskBonuses: Int,
        val shieldAvailable: Boolean,
        val shieldConsumed: Boolean,
        val starsEarned: Int,
        val totalStars: Int,
        val contractComplete: Boolean,
        val failed: Boolean,
        val campaignComplete: Boolean
    )

    private var contractIndex = 0
    private var phase = Phase.RUNNING
    private var runnerLane = 0
    private var segmentIndex = 0
    private var route: List<RouteSegment> = emptyList()

    private var score = 0
    private var distance = 0
    private var parcelsCollected = 0
    private var parcelChain = 0
    private var bestChain = 0
    private var nearMisses = 0
    private var riskBonuses = 0

    private var shieldAvailable = true
    private var shieldConsumed = false

    private var starsEarned = 0
    private var totalStars = 0
    private var campaignComplete = false

    init {
        require(contracts.isNotEmpty()) { "At least one contract is required" }
        require(laneCount > 1) { "laneCount must be > 1" }
        loadContract(0)
    }

    fun moveLeft(): LaneChangeResult {
        if (phase != Phase.RUNNING) return LaneChangeResult.LOCKED
        if (runnerLane == 0) return LaneChangeResult.AT_LEFT_BOUNDARY
        runnerLane -= 1
        return LaneChangeResult.MOVED_LEFT
    }

    fun moveRight(): LaneChangeResult {
        if (phase != Phase.RUNNING) return LaneChangeResult.LOCKED
        if (runnerLane == laneCount - 1) return LaneChangeResult.AT_RIGHT_BOUNDARY
        runnerLane += 1
        return LaneChangeResult.MOVED_RIGHT
    }

    fun advanceStep(): StepResult {
        if (campaignComplete) return StepResult.CAMPAIGN_COMPLETE
        if (phase != Phase.RUNNING) return StepResult.LOCKED

        val segment = route[segmentIndex]
        var collisionAbsorbed = false
        var collectedParcel = false

        if (segment.obstacleLane == runnerLane) {
            if (shieldAvailable) {
                shieldAvailable = false
                shieldConsumed = true
                collisionAbsorbed = true
                parcelChain = 0
                score += SHIELD_SAVE_SCORE
            } else {
                phase = Phase.FAILED
                return StepResult.FAILED
            }
        } else {
            distance += 1
            score += DISTANCE_SCORE
            if (segment.obstacleLane != null && abs(segment.obstacleLane - runnerLane) == 1) {
                nearMisses += 1
                score += NEAR_MISS_BONUS
            }

            if (segment.parcelLane == runnerLane) {
                parcelsCollected += 1
                parcelChain += 1
                bestChain = maxOf(bestChain, parcelChain)

                var parcelScore = PARCEL_BASE_SCORE + parcelChain * PARCEL_CHAIN_BONUS
                val nextObstacle = route.getOrNull(segmentIndex + 1)?.obstacleLane
                if (nextObstacle != null && nextObstacle == runnerLane) {
                    riskBonuses += 1
                    parcelScore += RISK_BONUS
                }
                score += parcelScore
                collectedParcel = true
            } else {
                parcelChain = 0
            }
        }

        segmentIndex += 1
        if (segmentIndex >= route.size) {
            phase = Phase.CONTRACT_COMPLETE
            starsEarned = calculateStars()
            totalStars += starsEarned
            return StepResult.CONTRACT_COMPLETE
        }

        if (collisionAbsorbed) return StepResult.SHIELDED_HIT
        if (collectedParcel) return StepResult.PARCEL_COLLECTED
        return StepResult.ADVANCED
    }

    fun retryContract() {
        loadContract(contractIndex)
    }

    fun advanceContract(): Boolean {
        if (campaignComplete || phase != Phase.CONTRACT_COMPLETE) return false
        if (contractIndex == contracts.lastIndex) {
            phase = Phase.CAMPAIGN_COMPLETE
            campaignComplete = true
            return false
        }
        loadContract(contractIndex + 1)
        return true
    }

    fun resetCampaign() {
        totalStars = 0
        loadContract(0)
    }

    fun currentContract(): ContractSpec = contracts[contractIndex]

    fun snapshot(): Snapshot {
        val next = if (segmentIndex >= route.size) {
            emptyList()
        } else {
            route.subList(segmentIndex, minOf(route.size, segmentIndex + VISIBLE_SEGMENTS)).toList()
        }

        return Snapshot(
            contractIndex = contractIndex,
            contractTitle = currentContract().title,
            phase = phase,
            laneCount = laneCount,
            runnerLane = runnerLane,
            segmentIndex = segmentIndex,
            totalSegments = route.size,
            currentSegment = route.getOrNull(segmentIndex),
            nextSegments = next,
            score = score,
            distance = distance,
            parcelsCollected = parcelsCollected,
            parcelChain = parcelChain,
            bestChain = bestChain,
            nearMisses = nearMisses,
            riskBonuses = riskBonuses,
            shieldAvailable = shieldAvailable,
            shieldConsumed = shieldConsumed,
            starsEarned = starsEarned,
            totalStars = totalStars,
            contractComplete = phase == Phase.CONTRACT_COMPLETE,
            failed = phase == Phase.FAILED,
            campaignComplete = campaignComplete
        )
    }

    private fun calculateStars(): Int = when {
        !shieldConsumed && score >= THREE_STAR_SCORE && parcelsCollected >= THREE_STAR_PARCELS -> 3
        score >= TWO_STAR_SCORE && parcelsCollected >= TWO_STAR_PARCELS -> 2
        else -> 1
    }

    private fun loadContract(index: Int) {
        contractIndex = index
        phase = Phase.RUNNING
        runnerLane = laneCount / 2
        segmentIndex = 0

        score = 0
        distance = 0
        parcelsCollected = 0
        parcelChain = 0
        bestChain = 0
        nearMisses = 0
        riskBonuses = 0

        shieldAvailable = true
        shieldConsumed = false
        starsEarned = 0
        campaignComplete = false

        route = validateRoute(routeFactory(currentContract(), laneCount), currentContract().segmentCount)
    }

    private fun validateRoute(rawRoute: List<RouteSegment>, expectedSegments: Int): List<RouteSegment> {
        require(rawRoute.size == expectedSegments) {
            "Route size ${rawRoute.size} does not match expected $expectedSegments"
        }
        rawRoute.forEachIndexed { index, segment ->
            if (segment.obstacleLane != null) {
                require(segment.obstacleLane in 0 until laneCount) {
                    "obstacleLane out of bounds at segment $index"
                }
            }
            if (segment.parcelLane != null) {
                require(segment.parcelLane in 0 until laneCount) {
                    "parcelLane out of bounds at segment $index"
                }
            }
        }
        return rawRoute
    }

    companion object {
        const val DEFAULT_LANE_COUNT = 3
        private const val DISTANCE_SCORE = 8
        private const val PARCEL_BASE_SCORE = 20
        private const val PARCEL_CHAIN_BONUS = 6
        private const val NEAR_MISS_BONUS = 5
        private const val RISK_BONUS = 12
        private const val SHIELD_SAVE_SCORE = 4

        private const val TWO_STAR_SCORE = 160
        private const val THREE_STAR_SCORE = 280
        private const val TWO_STAR_PARCELS = 2
        private const val THREE_STAR_PARCELS = 5
        private const val VISIBLE_SEGMENTS = 8

        fun generateRoute(length: Int, laneCount: Int, seed: Long): List<RouteSegment> {
            require(length > 0) { "length must be > 0" }
            require(laneCount > 1) { "laneCount must be > 1" }

            var state = seed xor -7046029254386353131L

            fun nextInt(bound: Int): Int {
                state = state * 6364136223846793005L + 1442695040888963407L
                val positive = state ushr 1
                return (positive % bound.toLong()).toInt()
            }

            val route = ArrayList<RouteSegment>(length)
            var previousObstacle = -1

            repeat(length) { index ->
                val obstacleChance = when {
                    index == 0 -> 0
                    index < 4 -> 35
                    else -> 52
                }

                var obstacleLane: Int? = if (nextInt(100) < obstacleChance) nextInt(laneCount) else null
                if (obstacleLane != null && obstacleLane == previousObstacle && nextInt(100) < 60) {
                    obstacleLane = (obstacleLane + 1 + nextInt(laneCount - 1)) % laneCount
                }

                var parcelLane: Int? = if (nextInt(100) < 65) nextInt(laneCount) else null
                if (parcelLane != null && obstacleLane != null && parcelLane == obstacleLane) {
                    parcelLane = (parcelLane + 1 + nextInt(laneCount - 1)) % laneCount
                }

                route += RouteSegment(
                    obstacleLane = obstacleLane,
                    parcelLane = parcelLane
                )
                previousObstacle = obstacleLane ?: -1
            }

            if (length > 1 && route.none { it.obstacleLane != null }) {
                val forcedLane = nextInt(laneCount)
                val original = route[1]
                val adjustedParcel = if (original.parcelLane == forcedLane) {
                    (forcedLane + 1) % laneCount
                } else {
                    original.parcelLane
                }
                route[1] = original.copy(obstacleLane = forcedLane, parcelLane = adjustedParcel)
            }

            return route
        }

        fun defaultContracts(): List<ContractSpec> = listOf(
            ContractSpec(
                id = "alley_express",
                title = "Alley Express",
                baseSeed = 4_231L,
                segmentCount = 24
            ),
            ContractSpec(
                id = "skyline_rush",
                title = "Skyline Rush",
                baseSeed = 9_991L,
                segmentCount = 30
            ),
            ContractSpec(
                id = "midnight_terminal",
                title = "Midnight Terminal",
                baseSeed = 15_707L,
                segmentCount = 36
            )
        )
    }
}
