package com.example.chemicslab.domain.simulation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class BallisticsEngineTest {

    private val engine = BallisticsEngine()

    @Test
    fun `atmospheric drag shortens range vs vacuum and steepens descent angle`() {
        val result = BallisticsPhysics.simulateTrajectory(
            angleDeg = 45.0,
            muzzleVelocityMps = 300.0,
            massKg = 25.0,
            dragCoefficient = 0.35,
            windMps = 0.0,
        )

        assertTrue("Real range should be shorter than vacuum range", result.realRangeMeters < result.vacuumRangeMeters * 0.85)
        assertTrue("Descent angle should be steeper than 45° launch angle", result.impactAngleDeg > 45.0)
        assertTrue(result.vacuumPoints.size >= 2)
        assertTrue(result.realPoints.size >= 2)
    }

    @Test
    fun `headwind shortens range and tailwind extends range`() {
        val headwind = BallisticsPhysics.simulateTrajectory(45.0, 250.0, 25.0, 0.35, windMps = -20.0)
        val calm = BallisticsPhysics.simulateTrajectory(45.0, 250.0, 25.0, 0.35, windMps = 0.0)
        val tailwind = BallisticsPhysics.simulateTrajectory(45.0, 250.0, 25.0, 0.35, windMps = 20.0)

        assertTrue(headwind.realRangeMeters < calm.realRangeMeters)
        assertTrue(calm.realRangeMeters < tailwind.realRangeMeters)
    }

    @Test
    fun `heavier projectile retains more momentum and travels farther under drag`() {
        val light = BallisticsPhysics.simulateTrajectory(45.0, 300.0, massKg = 10.0, dragCoefficient = 0.40, windMps = 0.0)
        val heavy = BallisticsPhysics.simulateTrajectory(45.0, 300.0, massKg = 60.0, dragCoefficient = 0.40, windMps = 0.0)

        assertTrue(heavy.realRangeMeters > light.realRangeMeters)
    }

    @Test
    fun `hitting target bunker within 15m under 20 mps headwind yields score 100`() {
        // Binary search exact velocity for 45°, 25 kg, Cd=0.35, -20 m/s headwind to hit 3200 m
        var lo = 100.0
        var hi = 500.0
        repeat(30) {
            val mid = (lo + hi) * 0.5
            val r = BallisticsPhysics.simulateTrajectory(45.0, mid, 25.0, 0.35, -20.0).realRangeMeters
            if (r < 3200.0) lo = mid else hi = mid
        }
        val winningVelocity = (lo + hi) * 0.5

        var state = engine.initialState(experimentId = 11)
        state = engine.reduce(state, BallisticsAction.SetElevation(45.0))
        state = engine.reduce(state, BallisticsAction.SetMass(25.0))
        state = engine.reduce(state, BallisticsAction.SetDragCoefficient(0.35))
        state = engine.reduce(state, BallisticsAction.SetWind(-20.0))
        state = engine.reduce(state, BallisticsAction.SetMuzzleVelocity(winningVelocity))
        state = engine.reduce(state, BallisticsAction.Fire)

        val err = checkNotNull(state.lastMissErrorMeters)
        assertTrue("Expected hit within ±15m, got $err", abs(err) <= 15.0)
        assertTrue(state.hasHitTargetInWind)

        state = engine.reduce(state, BallisticsAction.Complete)
        val eval = engine.evaluate(state)
        assertEquals(100, eval.score)
        assertEquals(1, state.measurements.size)
    }
}
