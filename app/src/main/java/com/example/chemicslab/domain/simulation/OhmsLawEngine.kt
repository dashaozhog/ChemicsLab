package com.example.chemicslab.domain.simulation

import com.example.chemicslab.domain.model.Measurement
import kotlin.math.roundToInt

data class OhmsLawState(
    override val experimentId: Int,
    val voltageV: Double = 3.0,
    val resistanceOhm: Double = 100.0,
    val isSwitchClosed: Boolean = false,
    val currentA: Double = 0.0,
    val powerW: Double = 0.0,
    val isOverheating: Boolean = false,
    val maxSafePowerW: Double = 2.0,
    val targetPoints: Int = 3,
    val linearityR2: Double? = null,
    val isLinearVerified: Boolean = false,
    override val stepInstruction: String = "Set voltage and resistance, then close the switch to measure current.",
    override val safetyWarning: String? = "Check circuit before closing the switch. Keep power ≤ 2.0 W to avoid overheating.",
    override val isCompleted: Boolean = false,
    override val measurements: List<Measurement> = emptyList(),
) : SimulationState

sealed interface OhmsLawAction : LabAction {
    data class SetVoltage(val voltageV: Double) : OhmsLawAction
    data class SetResistance(val resistanceOhm: Double) : OhmsLawAction
    data object ToggleSwitch : OhmsLawAction
    data object RecordMeasurement : OhmsLawAction
    data object Complete : OhmsLawAction
    data object Reset : OhmsLawAction
}

/**
 * Deterministic Ohm's Law circuit simulation engine (I = V / R, P = V * I).
 */
class OhmsLawEngine : ExperimentEngine<OhmsLawState, OhmsLawAction> {

    override fun initialState(experimentId: Int): OhmsLawState = OhmsLawState(experimentId = experimentId)

    override fun reduce(state: OhmsLawState, action: OhmsLawAction): OhmsLawState {
        if (state.isCompleted && action !is OhmsLawAction.Reset) return state

        return when (action) {
            is OhmsLawAction.SetVoltage -> recalculate(
                state.copy(voltageV = ((action.voltageV.coerceIn(0.0, 12.0)) * 10.0).roundToInt() / 10.0)
            )
            is OhmsLawAction.SetResistance -> recalculate(
                state.copy(resistanceOhm = action.resistanceOhm.coerceIn(10.0, 1000.0).roundToInt().toDouble())
            )
            OhmsLawAction.ToggleSwitch -> recalculate(
                state.copy(isSwitchClosed = !state.isSwitchClosed)
            )
            OhmsLawAction.RecordMeasurement -> {
                if (!state.isSwitchClosed || state.currentA <= 0.0 || state.isOverheating) {
                    return state.copy(
                        stepInstruction = if (state.isOverheating) {
                            "Cannot record while overheating! Lower voltage or increase resistance."
                        } else {
                            "Close the switch with non-zero voltage before recording."
                        }
                    )
                }
                val duplicate = state.measurements.any {
                    it.xValue == state.voltageV && it.label.contains("${state.resistanceOhm.toInt()}Ω")
                }
                if (duplicate) {
                    return state.copy(stepInstruction = "Change voltage or resistance to record a new distinct point.")
                }
                val updated = state.measurements + Measurement(
                    stepIndex = state.measurements.size + 1,
                    label = "${state.voltageV}V / ${state.resistanceOhm.toInt()}Ω",
                    xValue = state.voltageV,
                    yValue = state.currentA,
                )
                val r2 = computeLinearityR2(updated)
                val linearVerified = updated.size >= state.targetPoints && (r2 == null || r2 >= 0.98)
                val remaining = (state.targetPoints - updated.size).coerceAtLeast(0)
                state.copy(
                    measurements = updated,
                    linearityR2 = r2,
                    isLinearVerified = linearVerified,
                    stepInstruction = if (remaining == 0) {
                        val r2Text = r2?.let { " (R² = ${String.format("%.3f", it)})" } ?: ""
                        "3 valid data points recorded$r2Text! Tap Finish to verify Ohm's Law."
                    } else {
                        "Recorded point ${updated.size}/${state.targetPoints}. Adjust parameters for $remaining more."
                    },
                )
            }
            OhmsLawAction.Complete -> state.copy(isCompleted = true)
            OhmsLawAction.Reset -> initialState(state.experimentId)
        }
    }

    override fun evaluate(state: OhmsLawState): EvaluationResult {
        val count = state.measurements.size
        val r2 = state.linearityR2 ?: computeLinearityR2(state.measurements)
        val score = when {
            count >= state.targetPoints && !state.isOverheating && (r2 == null || r2 >= 0.98) -> 100
            count >= state.targetPoints && !state.isOverheating -> 90
            count >= state.targetPoints -> 80
            count == 2 -> 70
            count == 1 -> 45
            else -> 20
        }
        val accuracy = when {
            count >= state.targetPoints && r2 != null -> (r2 * 100.0).coerceIn(0.0, 100.0)
            else -> (count.coerceAtMost(state.targetPoints).toDouble() / state.targetPoints) * 100.0
        }
        val summary = if (count >= state.targetPoints) {
            val r2Suffix = r2?.let { " (R² = ${String.format("%.3f", it)})" } ?: ""
            "Recorded $count valid (V, I) points confirming linear Ohm's law I = V/R$r2Suffix."
        } else {
            "Recorded $count/${state.targetPoints} data points. Record at least ${state.targetPoints} valid points."
        }
        return EvaluationResult(
            score = score,
            accuracyPercent = (accuracy * 10.0).roundToInt() / 10.0,
            summary = summary,
        )
    }

    private fun recalculate(state: OhmsLawState): OhmsLawState {
        val current = if (state.isSwitchClosed) {
            ((state.voltageV / state.resistanceOhm) * 10000.0).roundToInt() / 10000.0
        } else {
            0.0
        }
        val power = ((state.voltageV * current) * 1000.0).roundToInt() / 1000.0
        val overheating = power > state.maxSafePowerW
        val warning = if (overheating) {
            "OVERHEATING! Power ${power} W exceeds ${state.maxSafePowerW} W limit."
        } else {
            "Check circuit before closing the switch. Keep power ≤ ${state.maxSafePowerW} W to avoid overheating."
        }
        val instruction = when {
            overheating -> "Reduce voltage or increase resistance immediately!"
            !state.isSwitchClosed -> "Close the switch to measure current."
            else -> "I = ${String.format("%.3f", current)} A, P = ${String.format("%.2f", power)} W. Tap Record Point."
        }
        return state.copy(
            currentA = current,
            powerW = power,
            isOverheating = overheating,
            safetyWarning = warning,
            stepInstruction = instruction,
        )
    }

    /**
     * Computes coefficient of determination (R^2) for recorded (V, I) points.
     * Returns null if fewer than 2 points or zero variance in voltage/current.
     */
    private fun computeLinearityR2(measurements: List<Measurement>): Double? {
        if (measurements.size < 2) return null
        val n = measurements.size.toDouble()
        val meanX = measurements.sumOf { it.xValue } / n
        val meanY = measurements.sumOf { it.yValue } / n
        var ssX = 0.0
        var ssY = 0.0
        var ssXY = 0.0
        for (m in measurements) {
            val dx = m.xValue - meanX
            val dy = m.yValue - meanY
            ssX += dx * dx
            ssY += dy * dy
            ssXY += dx * dy
        }
        if (ssX <= 1e-12 || ssY <= 1e-12) return null
        val r2 = (ssXY * ssXY) / (ssX * ssY)
        return (r2.coerceIn(0.0, 1.0) * 1000.0).roundToInt() / 1000.0
    }
}
