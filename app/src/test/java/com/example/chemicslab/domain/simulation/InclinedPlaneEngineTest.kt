package com.example.chemicslab.domain.simulation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InclinedPlaneEngineTest {

    private val engine = InclinedPlaneEngine()

    @Test
    fun `static equilibrium holds below breakaway threshold and slides above it`() {
        // Mars: m=10kg, g=3.72, theta=30°, muS=0.40, muK=0.25, phi=0°
        // mg sin30 = 18.60 N, N = 32.216 N, fs_max = 12.886 N -> breakaway = 31.486 N
        val below = InclinedPlanePhysics.resolveForces(
            massKg = 10.0,
            planeAngleDeg = 30.0,
            gravityMps2 = PlanetGravity.MARS.gravityMps2,
            muStatic = 0.40,
            muKinetic = 0.25,
            appliedForceN = 30.0,
            appliedAngleDeg = 0.0,
        )
        assertEquals(MotionRegime.STATIC, below.regime)
        assertEquals(0.0, below.accelerationMps2, 0.0001)
        assertEquals(0.0, below.netParallelN, 0.0001)

        val above = InclinedPlanePhysics.resolveForces(
            massKg = 10.0,
            planeAngleDeg = 30.0,
            gravityMps2 = PlanetGravity.MARS.gravityMps2,
            muStatic = 0.40,
            muKinetic = 0.25,
            appliedForceN = 35.0,
            appliedAngleDeg = 0.0,
        )
        assertEquals(MotionRegime.SLIDING, above.regime)
        assertTrue("Expected upward acceleration > 0", above.accelerationMps2 > 0.0)
    }

    @Test
    fun `lift-off occurs when upward applied component exceeds mg cos theta`() {
        // Moon: m=10kg, g=1.62, theta=30° -> mg cos30 = 14.03 N
        // Fapp=100 N at phi=60° -> Fapp sin60 = 86.6 N > 14.03 N -> N = 0 (lift-off)
        val lifted = InclinedPlanePhysics.resolveForces(
            massKg = 10.0,
            planeAngleDeg = 30.0,
            gravityMps2 = PlanetGravity.MOON.gravityMps2,
            muStatic = 0.40,
            muKinetic = 0.20,
            appliedForceN = 100.0,
            appliedAngleDeg = 60.0,
        )
        assertTrue(lifted.isLiftedOff)
        assertEquals(0.0, lifted.normalN, 0.0001)
        assertEquals(MotionRegime.LIFTED_OFF, lifted.regime)
    }

    @Test
    fun `engine enforces mu_s greater than or equal to mu_k`() {
        var state = engine.initialState(experimentId = 13)
        state = engine.reduce(state, InclinedPlaneAction.SetMuStatic(0.30))
        state = engine.reduce(state, InclinedPlaneAction.SetMuKinetic(0.60))
        assertTrue(state.muStatic >= state.muKinetic)
        assertEquals(0.60, state.muStatic, 0.001)

        state = engine.reduce(state, InclinedPlaneAction.SetMuStatic(0.20))
        assertEquals(0.20, state.muKinetic, 0.001)
    }

    @Test
    fun `gravity presets scale forces and Mars lab goal yields score 100`() {
        var state = engine.initialState(experimentId = 13)
        val earthFg = state.forces.gravityN

        state = engine.reduce(state, InclinedPlaneAction.SelectPlanet(PlanetGravity.JUPITER))
        assertTrue(state.forces.gravityN > earthFg * 2.0)

        state = engine.reduce(state, InclinedPlaneAction.SelectPlanet(PlanetGravity.MARS))
        state = engine.reduce(state, InclinedPlaneAction.SetMass(10.0))
        state = engine.reduce(state, InclinedPlaneAction.SetPlaneAngle(30.0))
        state = engine.reduce(state, InclinedPlaneAction.SetMuStatic(0.40))
        state = engine.reduce(state, InclinedPlaneAction.SetAppliedForce(30.0))
        assertFalse(state.hasAchievedMarsGoal)

        // Break static friction (~31.5 N) upward
        state = engine.reduce(state, InclinedPlaneAction.SetAppliedForce(35.0))
        assertTrue(state.hasAchievedMarsGoal)

        state = engine.reduce(state, InclinedPlaneAction.Complete)
        val eval = engine.evaluate(state)
        assertEquals(100, eval.score)
        assertEquals(100.0, eval.accuracyPercent, 0.1)
    }
}
