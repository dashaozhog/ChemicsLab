package com.example.chemicslab.domain.simulation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MissileInterceptEngineTest {

    private val engine = MissileInterceptEngine()

    @Test
    fun `early radar lock-on with PN guidance achieves kinetic hit above 10 km`() {
        var state = engine.initialState(experimentId = 12)
        state = engine.reduce(state, MissileInterceptAction.SetLockOnTime(5.0))
        state = engine.reduce(state, MissileInterceptAction.SetLaunchAngle(45.0))
        state = engine.reduce(state, MissileInterceptAction.SetBoostAccel(115.0))
        state = engine.reduce(state, MissileInterceptAction.SetPnGain(3.5))
        state = engine.reduce(state, MissileInterceptAction.Launch)

        val result = checkNotNull(state.lastResult)
        assertTrue("Expected miss < 2m, got ${result.minMissDistanceMeters}", result.isKineticHit)
        assertTrue("Expected altitude > 10km, got ${result.interceptAltitudeMeters}", result.isSafeAltitude)
        assertTrue(result.isMissionSuccess)
        assertTrue(state.hasSuccessfulIntercept)

        state = engine.reduce(state, MissileInterceptAction.Complete)
        val eval = engine.evaluate(state)
        assertEquals(100, eval.score)
        assertEquals(1, state.measurements.size)
    }

    @Test
    fun `late radar lock-on intercepts significantly lower than early lock-on`() {
        val early = MissileInterceptPhysics.simulateIntercept(
            lockOnTimeSec = 3.0,
            launchAngleDeg = 45.0,
            boostAccelMps2 = 110.0,
            pnGainN = 3.5,
        )
        val late = MissileInterceptPhysics.simulateIntercept(
            lockOnTimeSec = 20.0,
            launchAngleDeg = 45.0,
            boostAccelMps2 = 110.0,
            pnGainN = 3.5,
        )

        assertTrue(early.isMissionSuccess)
        assertTrue(
            "Late launch (${late.interceptAltitudeMeters} m) should be lower than early (${early.interceptAltitudeMeters} m)",
            late.interceptAltitudeMeters < early.interceptAltitudeMeters,
        )
        assertFalse("Very late lock-on should fail safe altitude or miss", late.isMissionSuccess)
    }

    @Test
    fun `higher boost acceleration intercepts earlier and higher than low boost`() {
        val lowBoost = MissileInterceptPhysics.simulateIntercept(6.0, 45.0, boostAccelMps2 = 55.0, pnGainN = 3.5)
        val highBoost = MissileInterceptPhysics.simulateIntercept(6.0, 45.0, boostAccelMps2 = 140.0, pnGainN = 3.5)

        assertTrue(highBoost.isMissionSuccess)
        assertTrue(highBoost.interceptAltitudeMeters > lowBoost.interceptAltitudeMeters)
        assertTrue(highBoost.interceptTimeSec < lowBoost.interceptTimeSec)
    }

    @Test
    fun `extreme launch angle triggers LOCK_LOST outside 45 degree seeker cone`() {
        val tooSteep = MissileInterceptPhysics.simulateIntercept(
            lockOnTimeSec = 6.0,
            launchAngleDeg = 85.0,
            boostAccelMps2 = 110.0,
            pnGainN = 3.5,
        )
        assertTrue("Expected seeker lock loss at 85° launch angle", tooSteep.isLockLost)
        assertEquals(InterceptOutcome.LOCK_LOST, tooSteep.outcome)
        assertFalse(tooSteep.isMissionSuccess)
    }
}
