package com.example.chemicslab.domain.simulation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TitrationEngineTest {

    private val engine = TitrationEngine()

    @Test
    fun `initial state starts at pH 1_00 with colorless phenolphthalein`() {
        val state = engine.initialState(experimentId = 1)

        assertEquals(1.0, state.currentPh, 0.01)
        assertEquals(SolutionColor.COLORLESS, state.solutionColor)
        assertEquals(1, state.measurements.size)
        assertFalse(state.isCompleted)
    }

    @Test
    fun `adding 25 mL of 0_1M NaOH reaches equivalence point pH 7_0`() {
        var state = engine.initialState(experimentId = 1)
        state = engine.reduce(state, TitrationAction.SetDropVolume(2.0))

        // Add 24.0 mL (12 x 2.0 mL)
        repeat(12) {
            state = engine.reduce(state, TitrationAction.AddDrop)
        }
        assertTrue(state.currentPh < 7.0)

        // Add final 1.0 mL -> 25.0 mL
        state = engine.reduce(state, TitrationAction.SetDropVolume(1.0))
        state = engine.reduce(state, TitrationAction.AddDrop)
        state = engine.reduce(state, TitrationAction.SwirlFlask)

        assertEquals(25.0, state.addedBaseMl, 0.01)
        assertEquals(7.0, state.currentPh, 0.01)

        val evaluation = engine.evaluate(state)
        assertEquals(100, evaluation.score)
        assertEquals(100.0, evaluation.accuracyPercent, 0.1)
    }

    @Test
    fun `adding excess NaOH turns phenolphthalein magenta`() {
        var state = engine.initialState(experimentId = 1)
        state = engine.reduce(state, TitrationAction.SetDropVolume(2.0))
        repeat(15) {
            state = engine.reduce(state, TitrationAction.AddDrop)
        }

        assertTrue(state.currentPh > 10.0)
        assertEquals(SolutionColor.MAGENTA, state.solutionColor)
        assertTrue(engine.evaluate(state).score < 100)
    }

    @Test
    fun `universal indicator turns green at neutral pH`() {
        var state = engine.initialState(experimentId = 1)
        state = engine.reduce(state, TitrationAction.SelectIndicator(Indicator.UNIVERSAL))
        assertEquals(SolutionColor.RED, state.solutionColor)

        state = engine.reduce(state, TitrationAction.SetDropVolume(2.0))
        repeat(12) { state = engine.reduce(state, TitrationAction.AddDrop) }
        state = engine.reduce(state, TitrationAction.SetDropVolume(1.0))
        state = engine.reduce(state, TitrationAction.AddDrop)

        assertEquals(7.0, state.currentPh, 0.01)
        assertEquals(SolutionColor.GREEN, state.solutionColor)
    }
}
