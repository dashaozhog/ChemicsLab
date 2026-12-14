package com.example.chemicslab.domain.simulation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OhmsLawEngineTest {

    private val engine = OhmsLawEngine()

    @Test
    fun `open switch has zero current and power`() {
        val state = engine.initialState(experimentId = 7)

        assertFalse(state.isSwitchClosed)
        assertEquals(0.0, state.currentA, 0.0001)
        assertEquals(0.0, state.powerW, 0.0001)
    }

    @Test
    fun `closed switch calculates I = V over R and P = V times I`() {
        var state = engine.initialState(experimentId = 7)
        state = engine.reduce(state, OhmsLawAction.SetVoltage(6.0))
        state = engine.reduce(state, OhmsLawAction.SetResistance(100.0))
        state = engine.reduce(state, OhmsLawAction.ToggleSwitch)

        assertTrue(state.isSwitchClosed)
        assertEquals(0.06, state.currentA, 0.0001)
        assertEquals(0.36, state.powerW, 0.001)
        assertFalse(state.isOverheating)
    }

    @Test
    fun `high power triggers overheating warning`() {
        var state = engine.initialState(experimentId = 7)
        state = engine.reduce(state, OhmsLawAction.SetVoltage(12.0))
        state = engine.reduce(state, OhmsLawAction.SetResistance(10.0))
        state = engine.reduce(state, OhmsLawAction.ToggleSwitch)

        assertTrue(state.isOverheating)
        assertTrue(state.powerW > state.maxSafePowerW)
    }

    @Test
    fun `recording 3 valid points yields score 100`() {
        var state = engine.initialState(experimentId = 7)
        state = engine.reduce(state, OhmsLawAction.ToggleSwitch)

        listOf(3.0, 6.0, 9.0).forEach { v ->
            state = engine.reduce(state, OhmsLawAction.SetVoltage(v))
            state = engine.reduce(state, OhmsLawAction.RecordMeasurement)
        }

        assertEquals(3, state.measurements.size)
        assertTrue(state.isLinearVerified)
        assertEquals(1.0, state.linearityR2 ?: 0.0, 0.001)
        val eval = engine.evaluate(state)
        assertEquals(100, eval.score)
        assertEquals(100.0, eval.accuracyPercent, 0.1)
    }
}
