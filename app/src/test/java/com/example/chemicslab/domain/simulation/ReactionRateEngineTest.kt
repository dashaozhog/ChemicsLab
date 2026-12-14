package com.example.chemicslab.domain.simulation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReactionRateEngineTest {

    private val engine = ReactionRateEngine()

    @Test
    fun `higher temperature decreases dissolution time`() {
        val cold = engine.reduce(engine.initialState(3), ReactionRateAction.SetTemperature(15.0))
        val warm = engine.reduce(engine.initialState(3), ReactionRateAction.SetTemperature(35.0))

        assertTrue(warm.dissolutionTimeSeconds < cold.dissolutionTimeSeconds)
        assertEquals(60.0, cold.dissolutionTimeSeconds, 0.1)
        assertEquals(15.0, warm.dissolutionTimeSeconds, 0.1)
    }

    @Test
    fun `dropping tablet and advancing time completes reaction`() {
        var state = engine.initialState(3)
        state = engine.reduce(state, ReactionRateAction.SetTemperature(35.0))
        state = engine.reduce(state, ReactionRateAction.DropTablet)
        state = engine.reduce(state, ReactionRateAction.AdvanceTime(15.0))

        assertTrue(state.isReactionFinished)
        assertEquals(1.0, state.progress, 0.001)
    }

    @Test
    fun `recording 3 distinct temperatures yields score 100`() {
        var state = engine.initialState(3)
        listOf(15.0, 25.0, 45.0).forEach { temp ->
            state = engine.reduce(state, ReactionRateAction.SetTemperature(temp))
            state = engine.reduce(state, ReactionRateAction.DropTablet)
            state = engine.reduce(state, ReactionRateAction.AdvanceTime(200.0))
            state = engine.reduce(state, ReactionRateAction.RecordTrial)
            state = engine.reduce(state, ReactionRateAction.NextTrial)
        }

        assertEquals(3, state.measurements.size)
        val eval = engine.evaluate(state)
        assertEquals(100, eval.score)
        assertEquals(100.0, eval.accuracyPercent, 0.1)
    }
}
