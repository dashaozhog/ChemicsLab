package com.example.chemicslab.domain.simulation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DensityExperimentEngineTest {

    private val engine = DensityExperimentEngine()

    @Test
    fun `mass calculation follows m = rho times V`() {
        assertEquals(70.0, DensityPhysics.massGrams(0.70, 100.0), 0.001)
        assertEquals(1574.0, DensityPhysics.massGrams(7.87, 200.0), 0.001)
    }

    @Test
    fun `floating block equilibrium submerged fraction equals rho_block over rho_fluid`() {
        assertEquals(0.50, DensityPhysics.equilibriumSubmergedFraction(0.50, 1.00), 0.001)
        assertEquals(0.70, DensityPhysics.equilibriumSubmergedFraction(0.70, 1.00), 0.001)
        assertEquals(0.875, DensityPhysics.equilibriumSubmergedFraction(0.70, 0.80), 0.001)
        assertEquals(BuoyancyState.FLOATING, DensityPhysics.classifyBuoyancy(0.50, 1.00))
    }

    @Test
    fun `sinking block is fully submerged and displaces full volume`() {
        val sub = DensityPhysics.equilibriumSubmergedFraction(
            blockDensity = BlockMaterial.IRON.densityGPerCm3,
            fluidDensity = FluidPreset.WATER.densityGPerCm3,
        )
        assertEquals(1.0, sub, 0.0001)
        assertEquals(180.0, DensityPhysics.displacedVolumeMl(180.0, sub), 0.001)
        assertEquals(BuoyancyState.SINKING, DensityPhysics.classifyBuoyancy(7.87, 1.00))
    }

    @Test
    fun `neutral buoyancy is classified when densities match`() {
        assertEquals(BuoyancyState.NEUTRAL, DensityPhysics.classifyBuoyancy(1.00, 1.00))
        assertEquals(1.0, DensityPhysics.equilibriumSubmergedFraction(1.00, 1.00), 0.0001)
    }

    @Test
    fun `physics stepper settles floating block at 50 percent submerged and raises water level`() {
        val stepper = DensityPhysicsStepper(maxBodies = 5)
        val block = DensityBlock(
            id = 1,
            material = null,
            densityGPerCm3 = 0.50,
            volumeCm3 = 200.0,
            initialXFraction = 0.5f,
            initialYFraction = 0.2f,
        )
        stepper.syncFromDomain(listOf(block), initialWaterVolumeMl = 1000.0, tankCapacityMl = 2000.0)

        // Simulate 4 seconds at 60fps
        repeat(240) {
            stepper.step(
                deltaTimeSeconds = 1f / 60f,
                fluidDensity = FluidPreset.WATER.densityGPerCm3,
                initialWaterVolumeMl = 1000.0,
                tankCapacityMl = 2000.0,
            )
        }

        val body = checkNotNull(stepper.findBody(1))
        assertEquals(0.50f, body.submergedFraction, 0.05f)
        assertEquals(100.0, stepper.totalDisplacedMl, 10.0)
    }

    @Test
    fun `guided lab goals yield score 100 when 50 percent floater and 150ml sinker exist`() {
        var state = engine.initialState(experimentId = 9)
        // Adjust block #1 to custom density 0.50 g/cm^3 (50% submerged in water)
        state = engine.reduce(state, DensityAction.SetBlockCustomDensity(blockId = 1, densityGPerCm3 = 0.50))
        assertTrue(state.hasFiftyPercentFloater)
        assertFalse(state.hasHeavySinkerDisplacing150)

        // Spawn block #2, set material Iron (sinks) and volume 180 cm^3 (>= 150 mL)
        state = engine.reduce(state, DensityAction.AddBlock)
        val block2Id = checkNotNull(state.selectedBlockId)
        state = engine.reduce(state, DensityAction.SetBlockMaterial(block2Id, BlockMaterial.IRON))
        state = engine.reduce(state, DensityAction.SetBlockVolume(block2Id, 180.0))

        assertTrue(state.hasHeavySinkerDisplacing150)

        state = engine.reduce(state, DensityAction.Complete)
        val eval = engine.evaluate(state)
        assertEquals(100, eval.score)
        assertEquals(100.0, eval.accuracyPercent, 0.1)
        assertEquals(2, state.measurements.size)
    }
}
