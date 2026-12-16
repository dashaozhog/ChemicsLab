package com.example.chemicslab.domain.simulation

import com.example.chemicslab.domain.model.Measurement
import kotlin.math.abs
import kotlin.math.roundToInt

// Pure Kotlin: no android.* and no Compose imports.

data class DensityBlock(
    val id: Int,
    val material: BlockMaterial?,
    val densityGPerCm3: Double,
    val volumeCm3: Double = 100.0,
    val initialXFraction: Float = 0.5f,
    val initialYFraction: Float = 0.22f,
) {
    val label: String
        get() = material?.label ?: "Custom"

    val massGrams: Double
        get() = DensityPhysics.massGrams(densityGPerCm3, volumeCm3)

    val isCustomMode: Boolean
        get() = material == null
}

data class DensityState(
    override val experimentId: Int,
    val fluid: FluidPreset = FluidPreset.WATER,
    val initialWaterVolumeMl: Double = 1000.0,
    val tankCapacityMl: Double = 2000.0,
    val blocks: List<DensityBlock> = listOf(
        DensityBlock(
            id = 1,
            material = BlockMaterial.OAK_WOOD,
            densityGPerCm3 = BlockMaterial.OAK_WOOD.densityGPerCm3,
            volumeCm3 = 100.0,
            initialXFraction = 0.35f,
            initialYFraction = 0.25f,
        )
    ),
    val selectedBlockId: Int? = 1,
    val isFreeSandbox: Boolean = false,
    val nextBlockId: Int = 2,
    val maxBlocks: Int = 5,
    override val stepInstruction: String = "Goal: Create a block floating with 50% submerged, and a sinking block displacing ≥ 150 mL.",
    override val safetyWarning: String? = null,
    override val isCompleted: Boolean = false,
    override val measurements: List<Measurement> = emptyList(),
) : SimulationState {
    val selectedBlock: DensityBlock?
        get() = blocks.firstOrNull { it.id == selectedBlockId } ?: blocks.firstOrNull()

    val equilibriumTotalDisplacedMl: Double
        get() = blocks.sumOf { block ->
            val sub = DensityPhysics.equilibriumSubmergedFraction(block.densityGPerCm3, fluid.densityGPerCm3)
            DensityPhysics.displacedVolumeMl(block.volumeCm3, sub)
        }

    val hasFiftyPercentFloater: Boolean
        get() = blocks.any { block ->
            block.densityGPerCm3 < fluid.densityGPerCm3 &&
                abs(DensityPhysics.equilibriumSubmergedFraction(block.densityGPerCm3, fluid.densityGPerCm3) - 0.50) <= 0.05
        }

    val hasHeavySinkerDisplacing150: Boolean
        get() = blocks.any { block ->
            block.densityGPerCm3 > fluid.densityGPerCm3 + DensityPhysics.NEUTRAL_EPSILON &&
                block.volumeCm3 >= 150.0
        }
}

sealed interface DensityAction : LabAction {
    data class SelectFluid(val fluid: FluidPreset) : DensityAction
    data object AddBlock : DensityAction
    data class RemoveBlock(val blockId: Int) : DensityAction
    data class SelectBlock(val blockId: Int) : DensityAction
    data class SetBlockMaterial(val blockId: Int, val material: BlockMaterial) : DensityAction
    data class SetBlockCustomDensity(val blockId: Int, val densityGPerCm3: Double) : DensityAction
    data class SetBlockVolume(val blockId: Int, val volumeCm3: Double) : DensityAction
    data object ToggleSandboxMode : DensityAction
    data object RecordMeasurement : DensityAction
    data object Complete : DensityAction
    data object Reset : DensityAction
}

/**
 * Pure Kotlin Density & Buoyancy simulation engine.
 */
class DensityExperimentEngine : ExperimentEngine<DensityState, DensityAction> {

    private val spawnXPositions = floatArrayOf(0.24f, 0.42f, 0.60f, 0.76f, 0.50f)

    override fun initialState(experimentId: Int): DensityState =
        updateInstruction(DensityState(experimentId = experimentId))

    override fun reduce(state: DensityState, action: DensityAction): DensityState {
        if (state.isCompleted && action !is DensityAction.Reset) return state

        return when (action) {
            is DensityAction.SelectFluid -> updateInstruction(
                state.copy(fluid = action.fluid)
            )
            DensityAction.AddBlock -> {
                if (state.blocks.size >= state.maxBlocks) return state
                val newId = state.nextBlockId
                val material = BlockMaterial.entries[state.blocks.size % BlockMaterial.entries.size]
                val spawnX = spawnXPositions[(newId - 1) % spawnXPositions.size]
                val newBlock = DensityBlock(
                    id = newId,
                    material = material,
                    densityGPerCm3 = material.densityGPerCm3,
                    volumeCm3 = 100.0,
                    initialXFraction = spawnX,
                    initialYFraction = 0.20f,
                )
                updateInstruction(
                    state.copy(
                        blocks = state.blocks + newBlock,
                        selectedBlockId = newId,
                        nextBlockId = newId + 1,
                    )
                )
            }
            is DensityAction.RemoveBlock -> {
                val remaining = state.blocks.filterNot { it.id == action.blockId }
                val nextSelected = if (state.selectedBlockId == action.blockId) {
                    remaining.lastOrNull()?.id
                } else {
                    state.selectedBlockId
                }
                updateInstruction(
                    state.copy(
                        blocks = remaining,
                        selectedBlockId = nextSelected,
                    )
                )
            }
            is DensityAction.SelectBlock -> state.copy(selectedBlockId = action.blockId)
            is DensityAction.SetBlockMaterial -> updateBlock(state, action.blockId) { block ->
                block.copy(
                    material = action.material,
                    densityGPerCm3 = action.material.densityGPerCm3,
                )
            }
            is DensityAction.SetBlockCustomDensity -> updateBlock(state, action.blockId) { block ->
                val rounded = ((action.densityGPerCm3.coerceIn(0.10, 10.00)) * 100.0).roundToInt() / 100.0
                block.copy(
                    material = null,
                    densityGPerCm3 = rounded,
                )
            }
            is DensityAction.SetBlockVolume -> updateBlock(state, action.blockId) { block ->
                val rounded = ((action.volumeCm3.coerceIn(50.0, 250.0)) / 5.0).roundToInt() * 5.0
                block.copy(volumeCm3 = rounded)
            }
            DensityAction.ToggleSandboxMode -> updateInstruction(
                state.copy(isFreeSandbox = !state.isFreeSandbox)
            )
            DensityAction.RecordMeasurement -> {
                val target = state.selectedBlock ?: return state
                val subFrac = DensityPhysics.equilibriumSubmergedFraction(
                    target.densityGPerCm3,
                    state.fluid.densityGPerCm3,
                )
                val displaced = DensityPhysics.displacedVolumeMl(target.volumeCm3, subFrac)
                val measurement = Measurement(
                    stepIndex = state.measurements.size + 1,
                    label = "${target.label} (${String.format("%.2f", target.densityGPerCm3)} g/cm³, ${target.volumeCm3.toInt()} mL)",
                    xValue = target.densityGPerCm3,
                    yValue = (displaced * 10.0).roundToInt() / 10.0,
                )
                state.copy(
                    measurements = state.measurements + measurement,
                    stepInstruction = "Recorded ${target.label}: displaced ${String.format("%.1f", displaced)} mL (${(subFrac * 100).roundToInt()}% submerged).",
                )
            }
            DensityAction.Complete -> {
                val finalMeasurements = if (state.measurements.isNotEmpty()) {
                    state.measurements
                } else {
                    state.blocks.mapIndexed { idx, block ->
                        val subFrac = DensityPhysics.equilibriumSubmergedFraction(
                            block.densityGPerCm3,
                            state.fluid.densityGPerCm3,
                        )
                        val displaced = DensityPhysics.displacedVolumeMl(block.volumeCm3, subFrac)
                        Measurement(
                            stepIndex = idx + 1,
                            label = "${block.label} (${String.format("%.2f", block.densityGPerCm3)} g/cm³, ${block.volumeCm3.toInt()} mL)",
                            xValue = block.densityGPerCm3,
                            yValue = (displaced * 10.0).roundToInt() / 10.0,
                        )
                    }
                }
                state.copy(
                    isCompleted = true,
                    measurements = finalMeasurements,
                )
            }
            DensityAction.Reset -> initialState(state.experimentId)
        }
    }

    override fun evaluate(state: DensityState): EvaluationResult {
        if (state.isFreeSandbox) {
            val count = state.measurements.size.coerceAtLeast(state.blocks.size)
            val score = if (count >= 2) 100 else 80
            return EvaluationResult(
                score = score,
                accuracyPercent = 100.0,
                summary = "Sandbox session completed in ${state.fluid.label} (${String.format("%.2f", state.fluid.densityGPerCm3)} g/cm³) with $count recorded block(s).",
            )
        }

        val goal1 = state.hasFiftyPercentFloater
        val goal2 = state.hasHeavySinkerDisplacing150
        val score = when {
            goal1 && goal2 -> 100
            goal1 || goal2 -> 60
            else -> 25
        }
        val accuracy = when {
            goal1 && goal2 -> 100.0
            goal1 || goal2 -> 50.0
            else -> 0.0
        }
        val summary = when {
            goal1 && goal2 ->
                "Both goals achieved in ${state.fluid.label}! Verified 50% floating equilibrium and ≥ 150 mL sinking displacement."
            goal1 ->
                "50% floating block verified. Add or adjust a sinking block (ρ > ${String.format("%.2f", state.fluid.densityGPerCm3)} g/cm³) with volume ≥ 150 mL."
            goal2 ->
                "≥ 150 mL sinking displacement verified. Add a custom block with ρ ≈ ${String.format("%.2f", state.fluid.densityGPerCm3 * 0.5)} g/cm³ to float at 50% submerged."
            else ->
                "Use Custom Density (ρ ≈ ${String.format("%.2f", state.fluid.densityGPerCm3 * 0.5)} g/cm³) for 50% submersion and a dense block (V ≥ 150 mL) to sink."
        }
        return EvaluationResult(
            score = score,
            accuracyPercent = accuracy,
            summary = summary,
        )
    }

    private fun updateBlock(
        state: DensityState,
        blockId: Int,
        transform: (DensityBlock) -> DensityBlock,
    ): DensityState {
        val updated = state.blocks.map { if (it.id == blockId) transform(it) else it }
        return updateInstruction(state.copy(blocks = updated))
    }

    private fun updateInstruction(state: DensityState): DensityState {
        val instruction = when {
            state.isFreeSandbox ->
                "Free Sandbox: Drag blocks in/out of ${state.fluid.label} (${String.format("%.2f", state.fluid.densityGPerCm3)} g/cm³) or customize density & volume."
            state.hasFiftyPercentFloater && state.hasHeavySinkerDisplacing150 ->
                "Both lab goals met! Tap Finish to save your buoyancy analysis."
            state.hasFiftyPercentFloater ->
                "50% floater ready! Now add a sinking block (ρ > ${String.format("%.2f", state.fluid.densityGPerCm3)} g/cm³) with volume ≥ 150 mL."
            state.hasHeavySinkerDisplacing150 ->
                "150 mL sinker ready! Now create a block with ρ ≈ ${String.format("%.2f", state.fluid.densityGPerCm3 * 0.5)} g/cm³ to float 50% submerged."
            else ->
                "Goal: 1) Float a block 50% submerged (ρ ≈ ${String.format("%.2f", state.fluid.densityGPerCm3 * 0.5)} g/cm³). 2) Sink a block displacing ≥ 150 mL."
        }
        return state.copy(stepInstruction = instruction)
    }
}
