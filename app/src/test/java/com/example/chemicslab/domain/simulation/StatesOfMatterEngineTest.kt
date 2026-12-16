package com.example.chemicslab.domain.simulation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatesOfMatterEngineTest {

    private val engine = StatesOfMatterEngine()

    @Test
    fun `phase transitions follow Solid to Liquid to Gas thresholds`() {
        assertEquals(MatterPhase.SOLID, StatesOfMatterPhysics.classifyPhase(-20.0, 1.0))
        assertEquals(MatterPhase.LIQUID, StatesOfMatterPhysics.classifyPhase(25.0, 1.0))
        assertEquals(MatterPhase.GAS, StatesOfMatterPhysics.classifyPhase(110.0, 1.0))
    }

    @Test
    fun `pressure is calibrated near 1 atm at room temp and scales inversely with volume in gas`() {
        val roomP = StatesOfMatterPhysics.calculatePressureAtm(25.0, 1.0, MatterPhase.LIQUID)
        assertEquals(1.00, roomP, 0.02)

        val steamOpenP = StatesOfMatterPhysics.calculatePressureAtm(110.0, 1.0, MatterPhase.GAS)
        val steamHalfVolP = StatesOfMatterPhysics.calculatePressureAtm(110.0, 0.5, MatterPhase.GAS)
        assertEquals(steamOpenP * 2.0, steamHalfVolP, 0.05)

        val hotterSteamP = StatesOfMatterPhysics.calculatePressureAtm(180.0, 0.5, MatterPhase.GAS)
        assertTrue("Higher temperature should increase pressure", hotterSteamP > steamHalfVolP)
    }

    @Test
    fun `exceeding 10 atm triggers lid blowout overload until reset`() {
        var state = engine.initialState(experimentId = 10)
        state = engine.reduce(state, StatesOfMatterAction.SetTemperature(180.0))
        state = engine.reduce(state, StatesOfMatterAction.SetVolumeFraction(0.25))

        assertTrue("Pressure should exceed 10 atm", state.pressureAtm > StatesOfMatterPhysics.CRITICAL_PRESSURE_ATM)
        assertTrue("Lid should blow off", state.isLidBlownOff)

        // Reset restores safe chamber
        state = engine.reduce(state, StatesOfMatterAction.Reset)
        assertFalse(state.isLidBlownOff)
        assertEquals(MatterPhase.LIQUID, state.phase)
    }

    @Test
    fun `visiting all three phases and compressing steam to 4-6 atm yields score 100`() {
        var state = engine.initialState(experimentId = 10)
        // Starts in Liquid (25°C)
        assertTrue(state.visitedLiquid)

        // Cool to Solid (-20°C)
        state = engine.reduce(state, StatesOfMatterAction.SetTemperature(-20.0))
        assertEquals(MatterPhase.SOLID, state.phase)
        assertTrue(state.visitedSolid)

        // Heat to Gas (110°C) and compress lid to 45% volume (~5.0 atm)
        state = engine.reduce(state, StatesOfMatterAction.SetTemperature(110.0))
        assertEquals(MatterPhase.GAS, state.phase)
        state = engine.reduce(state, StatesOfMatterAction.SetVolumeFraction(0.45))

        assertFalse(state.isLidBlownOff)
        assertTrue(state.pressureAtm in 4.0..6.0)
        assertTrue(state.achievedTargetSteamPressure)

        state = engine.reduce(state, StatesOfMatterAction.Complete)
        val eval = engine.evaluate(state)
        assertEquals(100, eval.score)
        assertEquals(100.0, eval.accuracyPercent, 0.1)
        assertTrue(state.measurements.isNotEmpty())
    }

    @Test
    fun `particle stepper keeps gas molecules below lid and shoots lid up on blowout`() {
        val stepper = StatesOfMatterParticleStepper(moleculeCount = 72)
        repeat(60) {
            stepper.step(
                deltaTimeSeconds = 1f / 60f,
                tempC = 110.0,
                volumeFraction = 0.5,
                phase = MatterPhase.GAS,
                isLidBlownOff = false,
            )
        }
        assertTrue("Lid should move down near 0.5", stepper.animatedLidY > 0.45f)

        repeat(30) {
            stepper.step(
                deltaTimeSeconds = 1f / 60f,
                tempC = 190.0,
                volumeFraction = 0.25,
                phase = MatterPhase.GAS,
                isLidBlownOff = true,
            )
        }
        assertTrue("Blown lid should shoot upward above chamber top", stepper.animatedLidY < 0f)
    }
}
