package com.example.chemicslab.domain.simulation

import com.example.chemicslab.domain.model.Measurement
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.roundToInt

enum class Indicator(val label: String) {
    PHENOLPHTHALEIN("Phenolphthalein"),
    METHYL_ORANGE("Methyl orange"),
    UNIVERSAL("Universal indicator"),
}

enum class SolutionColor {
    COLORLESS,
    FAINT_PINK,
    MAGENTA,
    RED,
    ORANGE,
    YELLOW,
    GREEN,
    BLUE,
}

data class TitrationState(
    override val experimentId: Int,
    val acidVolumeMl: Double = 25.0,
    val acidMolarity: Double = 0.10,
    val baseMolarity: Double = 0.10,
    val addedBaseMl: Double = 0.0,
    val dropVolumeMl: Double = 0.5,
    val indicator: Indicator = Indicator.PHENOLPHTHALEIN,
    val currentPh: Double = 1.0,
    val solutionColor: SolutionColor = SolutionColor.COLORLESS,
    val isMixed: Boolean = true,
    val swirlCount: Int = 0,
    val targetPh: Double = 7.0,
    val tolerancePh: Double = 0.2,
    override val stepInstruction: String = "Select an indicator and add NaOH from the burette.",
    override val safetyWarning: String? = "Wear safety goggles and gloves when handling HCl and NaOH.",
    override val isCompleted: Boolean = false,
    override val measurements: List<Measurement> = emptyList(),
) : SimulationState

sealed interface TitrationAction : LabAction {
    data class SetDropVolume(val volumeMl: Double) : TitrationAction
    data class SelectIndicator(val indicator: Indicator) : TitrationAction
    data object AddDrop : TitrationAction
    data object SwirlFlask : TitrationAction
    data object Complete : TitrationAction
    data object Reset : TitrationAction
}

/**
 * Deterministic strong-acid (0.10 M HCl, 25 mL) + strong-base (0.10 M NaOH) titration engine.
 */
class TitrationEngine : ExperimentEngine<TitrationState, TitrationAction> {

    override fun initialState(experimentId: Int): TitrationState {
        val initialPh = calculatePh(acidVolumeMl = 25.0, acidMolarity = 0.10, addedBaseMl = 0.0, baseMolarity = 0.10)
        return TitrationState(
            experimentId = experimentId,
            currentPh = initialPh,
            solutionColor = resolveColor(Indicator.PHENOLPHTHALEIN, initialPh),
            measurements = listOf(Measurement(stepIndex = 0, label = "Initial", xValue = 0.0, yValue = initialPh)),
        )
    }

    override fun reduce(state: TitrationState, action: TitrationAction): TitrationState {
        if (state.isCompleted && action !is TitrationAction.Reset) return state

        return when (action) {
            is TitrationAction.SetDropVolume -> state.copy(
                dropVolumeMl = action.volumeMl.coerceIn(0.1, 2.0),
            )

            is TitrationAction.SelectIndicator -> state.copy(
                indicator = action.indicator,
                solutionColor = resolveColor(action.indicator, state.currentPh),
                stepInstruction = "Indicator set to ${action.indicator.label}. Add NaOH slowly.",
            )

            TitrationAction.AddDrop -> {
                val nextVolume = ((state.addedBaseMl + state.dropVolumeMl) * 100.0).roundToInt() / 100.0
                val clampedVolume = nextVolume.coerceAtMost(50.0)
                val nextPh = calculatePh(state.acidVolumeMl, state.acidMolarity, clampedVolume, state.baseMolarity)
                val instruction = when {
                    clampedVolume >= 50.0 -> "Burette empty (50 mL). Swirl flask and finish."
                    abs(nextPh - state.targetPh) <= state.tolerancePh ->
                        "Near equivalence point! Swirl the flask to verify pH."
                    clampedVolume > 22.0 -> "Approaching equivalence point (25.0 mL). Reduce drop size."
                    else -> "Swirl the flask to mix and record the pH reading."
                }
                state.copy(
                    addedBaseMl = clampedVolume,
                    currentPh = nextPh,
                    solutionColor = resolveColor(state.indicator, nextPh),
                    isMixed = false,
                    stepInstruction = instruction,
                )
            }

            TitrationAction.SwirlFlask -> {
                val nextStep = state.measurements.size
                val updatedMeasurements = if (state.measurements.lastOrNull()?.xValue == state.addedBaseMl) {
                    state.measurements
                } else {
                    state.measurements + Measurement(
                        stepIndex = nextStep,
                        label = "${state.addedBaseMl} mL",
                        xValue = state.addedBaseMl,
                        yValue = state.currentPh,
                    )
                }
                val inRange = abs(state.currentPh - state.targetPh) <= state.tolerancePh
                state.copy(
                    isMixed = true,
                    swirlCount = state.swirlCount + 1,
                    measurements = updatedMeasurements,
                    stepInstruction = if (inRange) {
                        "Target pH (${state.targetPh} ± ${state.tolerancePh}) reached! Tap Finish."
                    } else {
                        "Mixed at ${state.addedBaseMl} mL (pH ${formatPh(state.currentPh)})."
                    },
                )
            }

            TitrationAction.Complete -> state.copy(isCompleted = true)
            TitrationAction.Reset -> initialState(state.experimentId)
        }
    }

    override fun evaluate(state: TitrationState): EvaluationResult {
        val error = abs(state.currentPh - state.targetPh)
        val accuracy = max(0.0, 100.0 - (error / 7.0) * 100.0)
        val score = when {
            error <= state.tolerancePh -> 100
            error <= 0.5 -> 85
            error <= 1.5 -> 65
            else -> max(20, (accuracy * 0.6).roundToInt())
        }
        val summary = if (error <= state.tolerancePh) {
            "Equivalence point reached accurately at ${state.addedBaseMl} mL NaOH (pH ${formatPh(state.currentPh)})."
        } else {
            "Final pH ${formatPh(state.currentPh)} differs from target ${state.targetPh} by ${formatPh(error)}."
        }
        return EvaluationResult(
            score = score,
            accuracyPercent = (accuracy * 10.0).roundToInt() / 10.0,
            summary = summary,
        )
    }

    companion object {
        fun calculatePh(
            acidVolumeMl: Double,
            acidMolarity: Double,
            addedBaseMl: Double,
            baseMolarity: Double,
        ): Double {
            val vaL = acidVolumeMl / 1000.0
            val vbL = addedBaseMl / 1000.0
            val totalL = vaL + vbL
            val molesAcid = acidMolarity * vaL
            val molesBase = baseMolarity * vbL
            val diff = molesAcid - molesBase

            val ph = when {
                abs(diff) < 1e-7 -> 7.0
                diff > 0 -> -log10(diff / totalL)
                else -> 14.0 + log10((-diff) / totalL)
            }
            return ((ph.coerceIn(0.0, 14.0)) * 100.0).roundToInt() / 100.0
        }

        fun resolveColor(indicator: Indicator, ph: Double): SolutionColor = when (indicator) {
            Indicator.PHENOLPHTHALEIN -> when {
                ph < 8.2 -> SolutionColor.COLORLESS
                ph < 9.5 -> SolutionColor.FAINT_PINK
                else -> SolutionColor.MAGENTA
            }
            Indicator.METHYL_ORANGE -> when {
                ph < 3.1 -> SolutionColor.RED
                ph < 4.4 -> SolutionColor.ORANGE
                else -> SolutionColor.YELLOW
            }
            Indicator.UNIVERSAL -> when {
                ph < 3.5 -> SolutionColor.RED
                ph < 6.0 -> SolutionColor.ORANGE
                ph < 6.7 -> SolutionColor.YELLOW
                ph <= 7.3 -> SolutionColor.GREEN
                else -> SolutionColor.BLUE
            }
        }

        private fun formatPh(value: Double): String =
            ((value * 100.0).roundToInt() / 100.0).toString()
    }
}
