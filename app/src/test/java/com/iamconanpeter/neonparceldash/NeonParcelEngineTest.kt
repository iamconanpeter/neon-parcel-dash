package com.iamconanpeter.neonparceldash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NeonParcelEngineTest {

    @Test
    fun `route generation is deterministic and lane bounded`() {
        val first = NeonParcelEngine.generateRoute(length = 20, laneCount = 3, seed = 42L)
        val second = NeonParcelEngine.generateRoute(length = 20, laneCount = 3, seed = 42L)
        val different = NeonParcelEngine.generateRoute(length = 20, laneCount = 3, seed = 99L)

        assertEquals(first, second)
        assertNotEquals(first, different)
        assertTrue(first.all { segment ->
            (segment.obstacleLane == null || segment.obstacleLane in 0..2) &&
                (segment.parcelLane == null || segment.parcelLane in 0..2)
        })
    }

    @Test
    fun `lane switches honor boundaries`() {
        val engine = singleRouteEngine(
            listOf(
                NeonParcelEngine.RouteSegment(obstacleLane = null, parcelLane = null),
                NeonParcelEngine.RouteSegment(obstacleLane = null, parcelLane = null)
            )
        )

        assertEquals(1, engine.snapshot().runnerLane)

        assertEquals(NeonParcelEngine.LaneChangeResult.MOVED_LEFT, engine.moveLeft())
        assertEquals(0, engine.snapshot().runnerLane)
        assertEquals(NeonParcelEngine.LaneChangeResult.AT_LEFT_BOUNDARY, engine.moveLeft())
        assertEquals(0, engine.snapshot().runnerLane)

        assertEquals(NeonParcelEngine.LaneChangeResult.MOVED_RIGHT, engine.moveRight())
        assertEquals(1, engine.snapshot().runnerLane)
        assertEquals(NeonParcelEngine.LaneChangeResult.MOVED_RIGHT, engine.moveRight())
        assertEquals(2, engine.snapshot().runnerLane)
        assertEquals(NeonParcelEngine.LaneChangeResult.AT_RIGHT_BOUNDARY, engine.moveRight())
        assertEquals(2, engine.snapshot().runnerLane)
    }

    @Test
    fun `risk route scores higher than safe route`() {
        val safeEngine = singleRouteEngine(
            listOf(
                NeonParcelEngine.RouteSegment(obstacleLane = null, parcelLane = null),
                NeonParcelEngine.RouteSegment(obstacleLane = null, parcelLane = null)
            )
        )

        val riskEngine = singleRouteEngine(
            listOf(
                NeonParcelEngine.RouteSegment(obstacleLane = 2, parcelLane = 1),
                NeonParcelEngine.RouteSegment(obstacleLane = 1, parcelLane = null)
            )
        )

        safeEngine.advanceStep()
        val safeScore = safeEngine.snapshot().score

        val result = riskEngine.advanceStep()
        val riskSnapshot = riskEngine.snapshot()

        assertEquals(NeonParcelEngine.StepResult.PARCEL_COLLECTED, result)
        assertTrue(riskSnapshot.parcelsCollected >= 1)
        assertTrue(riskSnapshot.nearMisses >= 1)
        assertTrue(riskSnapshot.score > safeScore)
    }

    @Test
    fun `shield absorbs one collision then fails on next`() {
        val engine = singleRouteEngine(
            listOf(
                NeonParcelEngine.RouteSegment(obstacleLane = 1, parcelLane = null),
                NeonParcelEngine.RouteSegment(obstacleLane = 1, parcelLane = null),
                NeonParcelEngine.RouteSegment(obstacleLane = null, parcelLane = null)
            )
        )

        assertEquals(NeonParcelEngine.StepResult.SHIELDED_HIT, engine.advanceStep())
        assertFalse(engine.snapshot().shieldAvailable)

        assertEquals(NeonParcelEngine.StepResult.FAILED, engine.advanceStep())
        assertTrue(engine.snapshot().failed)
    }

    @Test
    fun `contract progression and campaign reset work`() {
        val contracts = listOf(
            NeonParcelEngine.ContractSpec(
                id = "c1",
                title = "Contract 1",
                baseSeed = 1L,
                segmentCount = 1
            ),
            NeonParcelEngine.ContractSpec(
                id = "c2",
                title = "Contract 2",
                baseSeed = 2L,
                segmentCount = 1
            )
        )

        val routeMap = mapOf(
            "c1" to listOf(NeonParcelEngine.RouteSegment(obstacleLane = null, parcelLane = 1)),
            "c2" to listOf(NeonParcelEngine.RouteSegment(obstacleLane = null, parcelLane = 1))
        )

        val engine = NeonParcelEngine(
            contracts = contracts,
            laneCount = 3,
            routeFactory = { contract, _ -> routeMap.getValue(contract.id) }
        )

        assertEquals(NeonParcelEngine.StepResult.CONTRACT_COMPLETE, engine.advanceStep())
        assertTrue(engine.snapshot().contractComplete)
        assertTrue(engine.advanceContract())
        assertEquals(1, engine.snapshot().contractIndex)

        assertEquals(NeonParcelEngine.StepResult.CONTRACT_COMPLETE, engine.advanceStep())
        assertFalse(engine.advanceContract())
        assertTrue(engine.snapshot().campaignComplete)

        engine.resetCampaign()
        val reset = engine.snapshot()
        assertEquals(0, reset.contractIndex)
        assertEquals(0, reset.segmentIndex)
        assertEquals(0, reset.totalStars)
        assertEquals(NeonParcelEngine.Phase.RUNNING, reset.phase)
    }

    @Test
    fun `retry resets run state for current contract`() {
        val engine = singleRouteEngine(
            listOf(
                NeonParcelEngine.RouteSegment(obstacleLane = 2, parcelLane = 1),
                NeonParcelEngine.RouteSegment(obstacleLane = null, parcelLane = null)
            )
        )

        engine.advanceStep()
        assertTrue(engine.snapshot().score > 0)
        engine.retryContract()

        val snapshot = engine.snapshot()
        assertEquals(0, snapshot.segmentIndex)
        assertEquals(0, snapshot.score)
        assertTrue(snapshot.shieldAvailable)
        assertEquals(NeonParcelEngine.Phase.RUNNING, snapshot.phase)
    }

    private fun singleRouteEngine(route: List<NeonParcelEngine.RouteSegment>): NeonParcelEngine {
        val contract = NeonParcelEngine.ContractSpec(
            id = "test_contract",
            title = "Test Contract",
            baseSeed = 0L,
            segmentCount = route.size
        )
        return NeonParcelEngine(
            contracts = listOf(contract),
            laneCount = 3,
            routeFactory = { _, _ -> route }
        )
    }
}
