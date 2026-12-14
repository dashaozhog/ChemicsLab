package com.example.chemicslab.domain.simulation

import com.example.chemicslab.domain.model.Measurement
import kotlin.math.pow
import kotlin.math.roundToInt

data class ReactionRateState(
    override val experimentId: Int,
    val temperatureC: Double = 25.0,
    val isTabletDropped: Boolean = false,
    val progress: Double = 0.0,
    val elapsedSeconds: Double = 0.0,
    val dissolutionTimeSeconds: Double = 30.0,
    val isReactionFinished: Boolean = false,
    val targetTrials: Int = 3,
    override val stepInstruction: String = "Set water temperature and drop the effervescent tablet.",
    override val safetyWarning: String? = "Use tongs for hot beakers. Hot water above 60 °C can scald.",
    override val isCompleted: Boolean = false,
    override val measurements: List<Measurement> = emptyList(),
) : SimulationState

sealed interface ReactionRateAction : LabAction {
    data class SetTemperature(val temperatureC: Double) : ReactionRateAction
    data object DropTablet : ReactionRateAction
    data class AdvanceTime(val deltaSeconds: Double) : ReactionRateAction
    data object RecordTrial : ReactionRateAction
    data object NextTrial : ReactionRateAction
    data object Complete : ReactionRateAction
    data object Reset : ReactionRateAction
}

/**
 * Deterministic reaction-rate simulation using the Q10=2 temperature rule:
 * t(T) = 30 * 2^(-(T - 25) / 10).
 */
class ReactionRateEngine : ExperimentEngine<ReactionRateState, ReactionRateAction> {

    override fun initialState(experimentId: Int): ReactionRateState =
        ReactionRateState(
            experimentId = experimentId,
            dissolutionTimeSeconds = calculateDissolutionTime(25.0),
        )

    override fun reduce(state: ReactionRateState, action: ReactionRateAction): ReactionRateState {
        if (state.isCompleted && action !is ReactionRateAction.Reset) return state

        return when (action) {
            is ReactionRateAction.SetTemperature -> {
                if (state.isTabletDropped) return state
                val clamped = action.temperatureC.coerceIn(5.0, 80.0).roundToInt().toDouble()
                val warning = if (clamped >= 60.0) {
                    "CAUTION: Hot water (${clamped.toInt()} °C) can scald! Use tongs."
                } else {
                    "Use tongs for hot beakers. Hot water above 60 °C can scald."
                }
                state.copy(
                    temperatureC = clamped,
                    dissolutionTimeSeconds = calculateDissolutionTime(clamped),
                    safetyWarning = warning,
                )
            }

            ReactionRateAction.DropTablet -> {
                if (state.isTabletDropped) return state
                state.copy(
                    isTabletDropped = true,
                    progress = 0.0,
                    elapsedSeconds = 0.0,
                    isReactionFinished = false,
                    stepInstruction = "Tablet dissolving at ${state.temperatureC.toInt()} °C...",
                )
            }

            is ReactionRateAction.AdvanceTime -> {
                if (!state.isTabletDropped || state.isReactionFinished || action.deltaSeconds <= 0.0) return state
                val nextElapsed = ((state.elapsedSeconds + action.deltaSeconds) * 100.0).roundToInt() / 100.0
                val nextProgress = (nextElapsed / state.dissolutionTimeSeconds).coerceIn(0.0, 1.0)
                val finished = nextProgress >= 1.0
                val clampedElapsed = if (finished) state.dissolutionTimeSeconds else nextElapsed
                state.copy(
                    elapsedSeconds = clampedElapsed,
                    progress = nextProgress,
                    isReactionFinished = finished,
                    stepInstruction = if (finished) {
                        "Dissolved in ${clampedElapsed} s! Tap Record Trial."
                    } else {
                        "Tablet dissolving at ${state.temperatureC.toInt()} °C..."
                    },
                )
            }

            ReactionRateAction.RecordTrial -> {
                if (!state.isReactionFinished) return state
                val duplicate = state.measurements.any { it.xValue == state.temperatureC }
                if (duplicate) {
                    return state.copy(stepInstruction = "Temperature ${state.temperatureC.toInt()} °C already recorded. Try another temperature.")
                }
                val updated = state.measurements + Measurement(
                    stepIndex = state.measurements.size + 1,
                    label = "${state.temperatureC.toInt()}°C",
                    xValue = state.temperatureC,
                    yValue = state.elapsedSeconds,
                )
                val remaining = (state.targetTrials - updated.size).coerceAtLeast(0)
                state.copy(
                    measurements = updated,
                    stepInstruction = if (remaining == 0) {
                        "3 temperature trials recorded! Tap Finish to view results."
                    } else {
                        "Trial ${updated.size}/${state.targetTrials} saved. Tap Next Trial for $remaining more."
                    },
                )
            }

            ReactionRateAction.NextTrial -> state.copy(
                isTabletDropped = false,
                progress = 0.0,
                elapsedSeconds = 0.0,
                isReactionFinished = false,
                stepInstruction = "Choose a new temperature and drop the next tablet.",
            )

            ReactionRateAction.Complete -> state.copy(isCompleted = true)
            ReactionRateAction.Reset -> initialState(state.experimentId)
        }
    }

    override fun evaluate(state: ReactionRateState): EvaluationResult {
        val count = state.measurements.size
        val score = when {
            count >= state.targetTrials -> 100
            count == 2 -> 70
            count == 1 -> 45
            else -> 20
        }
        val accuracy = (count.coerceAtMost(state.targetTrials).toDouble() / state.targetTrials) * 100.0
        val summary = if (count >= state.targetTrials) {
            "Recorded $count temperature trials confirming reaction rate increases with temperature."
        } else {
            "Recorded $count/${state.targetTrials} trials. Test cold, warm, and hot water."
        }
        return EvaluationResult(
            score = score,
            accuracyPercent = (accuracy * 10.0).roundToInt() / 10.0,
            summary = summary,
        )
    }

    companion object {
        fun calculateDissolutionTime(temperatureC: Double): Double {
            val raw = 30.0 * 2.0.pow(-(temperatureC - 25.0) / 10.0)
            return ((raw.coerceIn(1.0, 150.0)) * 10.0).roundToInt() / 10.0
        }
    }
}
