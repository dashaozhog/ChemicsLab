package com.example.chemicslab.domain.simulation

import com.example.chemicslab.domain.model.Measurement
import kotlin.math.max
import kotlin.math.roundToInt

// Pure Kotlin: no android.* and no Compose imports.

data class StatesOfMatterState(
    override val experimentId: Int,
    val temperatureC: Double = 25.0,
    val volumeFraction: Double = 1.0,
    val phase: MatterPhase = MatterPhase.LIQUID,
    val pressureAtm: Double = 1.0,
    val isLidBlownOff: Boolean = false,
    val visitedSolid: Boolean = false,
    val visitedLiquid: Boolean = true,
    val visitedGas: Boolean = false,
    val achievedTargetSteamPressure: Boolean = false,
    val peakTemperatureC: Double = 25.0,
    val peakPressureAtm: Double = 1.0,
    val thermalTrend: Int = 0, // -1 cooling, 0 neutral, +1 heating
    override val stepInstruction: String = "Explore Solid, Liquid, and Gas phases of H₂O, then compress steam to 4.0–6.0 atm.",
    override val safetyWarning: String? = "Keep chamber pressure ≤ 10.0 atm to prevent lid blowout.",
    override val isCompleted: Boolean = false,
    override val measurements: List<Measurement> = emptyList(),
) : SimulationState {
    val allPhasesVisited: Boolean
        get() = visitedSolid && visitedLiquid && visitedGas
}

sealed interface StatesOfMatterAction : LabAction {
    data class SetTemperature(val tempC: Double) : StatesOfMatterAction
    data class SetVolumeFraction(val volumeFraction: Double) : StatesOfMatterAction
    data object RecordMeasurement : StatesOfMatterAction
    data object Complete : StatesOfMatterAction
    data object Reset : StatesOfMatterAction
}

/**
 * Pure-Kotlin States of Matter & Pressure Chamber simulation engine for H2O.
 */
class StatesOfMatterEngine : ExperimentEngine<StatesOfMatterState, StatesOfMatterAction> {

    override fun initialState(experimentId: Int): StatesOfMatterState =
        recalculate(
            StatesOfMatterState(experimentId = experimentId),
            thermalTrend = 0,
        )

    override fun reduce(
        state: StatesOfMatterState,
        action: StatesOfMatterAction,
    ): StatesOfMatterState {
        if (state.isCompleted && action !is StatesOfMatterAction.Reset) return state

        return when (action) {
            is StatesOfMatterAction.SetTemperature -> {
                if (state.isLidBlownOff) return state
                val clamped = ((action.tempC.coerceIn(
                    StatesOfMatterPhysics.MIN_TEMP_C,
                    StatesOfMatterPhysics.MAX_TEMP_C,
                )) * 10.0).roundToInt() / 10.0
                val trend = when {
                    clamped > state.temperatureC -> 1
                    clamped < state.temperatureC -> -1
                    else -> state.thermalTrend
                }
                recalculate(state.copy(temperatureC = clamped), thermalTrend = trend)
            }
            is StatesOfMatterAction.SetVolumeFraction -> {
                if (state.isLidBlownOff) return state
                val clamped = ((action.volumeFraction.coerceIn(
                    StatesOfMatterPhysics.MIN_VOLUME_FRACTION,
                    StatesOfMatterPhysics.MAX_VOLUME_FRACTION,
                )) * 100.0).roundToInt() / 100.0
                recalculate(state.copy(volumeFraction = clamped), thermalTrend = 0)
            }
            StatesOfMatterAction.RecordMeasurement -> {
                val m = Measurement(
                    stepIndex = state.measurements.size + 1,
                    label = "${state.phase.badge} (${String.format("%.1f", state.temperatureC)}°C, V=${(state.volumeFraction * 100).roundToInt()}%)",
                    xValue = state.temperatureC,
                    yValue = state.pressureAtm,
                )
                state.copy(
                    measurements = state.measurements + m,
                    stepInstruction = "Recorded ${state.phase.badge}: ${String.format("%.1f", state.temperatureC)} °C, ${String.format("%.2f", state.pressureAtm)} atm.",
                )
            }
            StatesOfMatterAction.Complete -> {
                val finalMeasurements = if (state.measurements.isNotEmpty()) {
                    state.measurements
                } else {
                    listOf(
                        Measurement(
                            stepIndex = 1,
                            label = "Peak T=${String.format("%.1f", state.peakTemperatureC)}°C, Peak P=${String.format("%.2f", state.peakPressureAtm)} atm",
                            xValue = state.peakTemperatureC,
                            yValue = state.peakPressureAtm,
                        )
                    )
                }
                state.copy(
                    isCompleted = true,
                    measurements = finalMeasurements,
                )
            }
            StatesOfMatterAction.Reset -> initialState(state.experimentId)
        }
    }

    override fun evaluate(state: StatesOfMatterState): EvaluationResult {
        val phasesCount = listOf(state.visitedSolid, state.visitedLiquid, state.visitedGas).count { it }
        val basePhaseScore = phasesCount * 20 // up to 60
        val steamTargetBonus = if (state.achievedTargetSteamPressure) 40 else 0
        val blowoutPenalty = if (state.isLidBlownOff) 25 else 0
        val score = (basePhaseScore + steamTargetBonus - blowoutPenalty).coerceIn(10, 100)
        val accuracy = ((phasesCount / 3.0) * 60.0 + if (state.achievedTargetSteamPressure && !state.isLidBlownOff) 40.0 else 0.0)
            .coerceIn(0.0, 100.0)

        val summary = when {
            state.isLidBlownOff ->
                "Lid blew off at ${String.format("%.2f", state.peakPressureAtm)} atm! Reset the chamber and keep pressure below 10.0 atm."
            state.allPhasesVisited && state.achievedTargetSteamPressure ->
                "All 3 phases of H₂O observed and steam safely compressed to 4.0–6.0 atm (peak ${String.format("%.2f", state.peakPressureAtm)} atm)."
            state.allPhasesVisited ->
                "All 3 phases visited! Now heat water to steam (≥ 100°C) and compress the lid until pressure reaches 4.0–6.0 atm."
            else ->
                "Observed $phasesCount/3 phases (Peak T=${String.format("%.1f", state.peakTemperatureC)}°C, Peak P=${String.format("%.2f", state.peakPressureAtm)} atm)."
        }

        return EvaluationResult(
            score = score,
            accuracyPercent = (accuracy * 10.0).roundToInt() / 10.0,
            summary = summary,
        )
    }

    private fun recalculate(
        state: StatesOfMatterState,
        thermalTrend: Int,
    ): StatesOfMatterState {
        // Compute phase using previous pressure for subtle pressure-dependent boiling shift
        val phase = StatesOfMatterPhysics.classifyPhase(state.temperatureC, state.pressureAtm)
        val rawPressure = StatesOfMatterPhysics.calculatePressureAtm(
            tempC = state.temperatureC,
            volumeFraction = state.volumeFraction,
            phase = phase,
        )
        val roundedPressure = (rawPressure * 100.0).roundToInt() / 100.0
        val blownOff = state.isLidBlownOff || roundedPressure > StatesOfMatterPhysics.CRITICAL_PRESSURE_ATM

        val visitedSolid = state.visitedSolid || phase == MatterPhase.SOLID
        val visitedLiquid = state.visitedLiquid || phase == MatterPhase.LIQUID
        val visitedGas = state.visitedGas || phase == MatterPhase.GAS
        val inSteamTarget = !blownOff &&
            phase == MatterPhase.GAS &&
            roundedPressure in StatesOfMatterPhysics.TARGET_STEAM_MIN_ATM..StatesOfMatterPhysics.TARGET_STEAM_MAX_ATM
        val achievedTarget = state.achievedTargetSteamPressure || inSteamTarget

        val peakTemp = max(state.peakTemperatureC, state.temperatureC)
        val peakPressure = max(state.peakPressureAtm, roundedPressure)

        val warning = when {
            blownOff -> "LID BLOWN OFF! Pressure reached ${String.format("%.2f", roundedPressure)} atm (> 10.0 atm). Tap Reset Chamber."
            roundedPressure >= 8.0 -> "WARNING: High pressure (${String.format("%.2f", roundedPressure)} atm)! Release lid or cool down."
            else -> "Keep chamber pressure ≤ 10.0 atm to prevent lid blowout."
        }

        val instruction = when {
            blownOff -> "Chamber overpressurized! Steam escaped — tap Reset Chamber to restart safely."
            visitedSolid && visitedLiquid && visitedGas && achievedTarget ->
                "All goals achieved! Tap Finish to save your States of Matter analysis."
            visitedSolid && visitedLiquid && visitedGas ->
                "All 3 phases visited! Heat to steam (≥ 100°C) and push lid down until pressure is 4.0–6.0 atm."
            else ->
                "Visit all 3 phases (Solid < 0°C, Liquid 0–99°C, Gas ≥ 100°C), then compress steam to 4.0–6.0 atm."
        }

        return state.copy(
            phase = phase,
            pressureAtm = roundedPressure,
            isLidBlownOff = blownOff,
            visitedSolid = visitedSolid,
            visitedLiquid = visitedLiquid,
            visitedGas = visitedGas,
            achievedTargetSteamPressure = achievedTarget,
            peakTemperatureC = peakTemp,
            peakPressureAtm = peakPressure,
            thermalTrend = thermalTrend,
            safetyWarning = warning,
            stepInstruction = instruction,
        )
    }
}
