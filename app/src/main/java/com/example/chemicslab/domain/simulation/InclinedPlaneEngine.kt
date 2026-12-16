package com.example.chemicslab.domain.simulation

import com.example.chemicslab.domain.model.Measurement
import kotlin.math.abs
import kotlin.math.roundToInt

// Pure Kotlin: no android.* and no Compose imports.

data class InclinedPlaneState(
    override val experimentId: Int,
    val massKg: Double = 10.0,
    val blockSizeMeters: Double = 1.0,
    val planeAngleDeg: Double = 30.0,
    val planet: PlanetGravity = PlanetGravity.EARTH,
    val muStatic: Double = 0.40,
    val muKinetic: Double = 0.25,
    val appliedForceN: Double = 0.0,
    val appliedAngleDeg: Double = 0.0,
    val showComponentsAndNet: Boolean = false,
    val isPlaying: Boolean = true,
    val resetToken: Int = 0,
    val forces: ForceBreakdown = InclinedPlanePhysics.resolveForces(
        massKg = 10.0,
        planeAngleDeg = 30.0,
        gravityMps2 = PlanetGravity.EARTH.gravityMps2,
        muStatic = 0.40,
        muKinetic = 0.25,
        appliedForceN = 0.0,
        appliedAngleDeg = 0.0,
    ),
    val hasAchievedMarsGoal: Boolean = false,
    override val stepInstruction: String = "Goal: On Mars (3.72 m/s²), set θ = 30°, μs = 0.40, m = 10 kg, and apply force to overcome static friction and accelerate up the ramp.",
    override val safetyWarning: String? = null,
    override val isCompleted: Boolean = false,
    override val measurements: List<Measurement> = emptyList(),
) : SimulationState

sealed interface InclinedPlaneAction : LabAction {
    data class SetMass(val massKg: Double) : InclinedPlaneAction
    data class SetBlockSize(val sizeMeters: Double) : InclinedPlaneAction
    data class SetPlaneAngle(val angleDeg: Double) : InclinedPlaneAction
    data class SelectPlanet(val planet: PlanetGravity) : InclinedPlaneAction
    data class SetMuStatic(val muS: Double) : InclinedPlaneAction
    data class SetMuKinetic(val muK: Double) : InclinedPlaneAction
    data class SetAppliedForce(val forceN: Double) : InclinedPlaneAction
    data class SetAppliedAngle(val angleDeg: Double) : InclinedPlaneAction
    data object ToggleShowComponents : InclinedPlaneAction
    data object TogglePlayPause : InclinedPlaneAction
    data object ResetBlock : InclinedPlaneAction
    data object RecordMeasurement : InclinedPlaneAction
    data object Complete : InclinedPlaneAction
    data object Reset : InclinedPlaneAction
}

/**
 * Pure-Kotlin Inclined Plane & Free-Body Diagram simulation engine.
 */
class InclinedPlaneEngine : ExperimentEngine<InclinedPlaneState, InclinedPlaneAction> {

    override fun initialState(experimentId: Int): InclinedPlaneState =
        recalculate(InclinedPlaneState(experimentId = experimentId))

    override fun reduce(
        state: InclinedPlaneState,
        action: InclinedPlaneAction,
    ): InclinedPlaneState {
        if (state.isCompleted && action !is InclinedPlaneAction.Reset) return state

        return when (action) {
            is InclinedPlaneAction.SetMass -> {
                val m = ((action.massKg.coerceIn(1.0, 50.0)) * 2.0).roundToInt() / 2.0
                recalculate(state.copy(massKg = m))
            }
            is InclinedPlaneAction.SetBlockSize -> {
                val s = ((action.sizeMeters.coerceIn(0.5, 2.0)) * 20.0).roundToInt() / 20.0
                recalculate(state.copy(blockSizeMeters = s))
            }
            is InclinedPlaneAction.SetPlaneAngle -> {
                val a = action.angleDeg.coerceIn(0.0, 60.0).roundToInt().toDouble()
                recalculate(state.copy(planeAngleDeg = a))
            }
            is InclinedPlaneAction.SelectPlanet -> recalculate(state.copy(planet = action.planet))
            is InclinedPlaneAction.SetMuStatic -> {
                val muS = ((action.muS.coerceIn(0.0, 1.0)) * 100.0).roundToInt() / 100.0
                // Enforce mu_s >= mu_k
                val muK = state.muKinetic.coerceAtMost(muS)
                recalculate(state.copy(muStatic = muS, muKinetic = muK))
            }
            is InclinedPlaneAction.SetMuKinetic -> {
                val muK = ((action.muK.coerceIn(0.0, 1.0)) * 100.0).roundToInt() / 100.0
                // Enforce mu_s >= mu_k
                val muS = state.muStatic.coerceAtLeast(muK)
                recalculate(state.copy(muStatic = muS, muKinetic = muK))
            }
            is InclinedPlaneAction.SetAppliedForce -> {
                val f = action.forceN.coerceIn(0.0, 500.0).roundToInt().toDouble()
                recalculate(state.copy(appliedForceN = f))
            }
            is InclinedPlaneAction.SetAppliedAngle -> {
                val phi = action.angleDeg.coerceIn(-45.0, 60.0).roundToInt().toDouble()
                recalculate(state.copy(appliedAngleDeg = phi))
            }
            InclinedPlaneAction.ToggleShowComponents ->
                state.copy(showComponentsAndNet = !state.showComponentsAndNet)
            InclinedPlaneAction.TogglePlayPause ->
                state.copy(isPlaying = !state.isPlaying)
            InclinedPlaneAction.ResetBlock ->
                state.copy(resetToken = state.resetToken + 1)
            InclinedPlaneAction.RecordMeasurement -> {
                val f = state.forces
                val m = Measurement(
                    stepIndex = state.measurements.size + 1,
                    label = "${state.planet.name} • θ=${state.planeAngleDeg.toInt()}° • Fapp=${state.appliedForceN.toInt()}N (${f.regime.badge})",
                    xValue = state.appliedForceN,
                    yValue = (f.accelerationMps2 * 100.0).roundToInt() / 100.0,
                )
                state.copy(
                    measurements = state.measurements + m,
                    stepInstruction = "Recorded Fapp=${state.appliedForceN.toInt()} N → a=${String.format("%.2f", f.accelerationMps2)} m/s² (${f.regime.badge}).",
                )
            }
            InclinedPlaneAction.Complete -> {
                val finalMeasurements = if (state.measurements.isNotEmpty()) {
                    state.measurements
                } else {
                    val f = state.forces
                    listOf(
                        Measurement(
                            stepIndex = 1,
                            label = "${state.planet.name} • θ=${state.planeAngleDeg.toInt()}° • Fapp=${state.appliedForceN.toInt()}N",
                            xValue = state.appliedForceN,
                            yValue = (f.accelerationMps2 * 100.0).roundToInt() / 100.0,
                        )
                    )
                }
                state.copy(isCompleted = true, measurements = finalMeasurements)
            }
            InclinedPlaneAction.Reset -> initialState(state.experimentId).copy(resetToken = state.resetToken + 1)
        }
    }

    override fun evaluate(state: InclinedPlaneState): EvaluationResult {
        val score = when {
            state.hasAchievedMarsGoal -> 100
            state.planet == PlanetGravity.MARS && state.measurements.isNotEmpty() -> 70
            state.measurements.isNotEmpty() -> 55
            else -> 30
        }
        val accuracy = if (state.hasAchievedMarsGoal) 100.0 else score.toDouble()
        val summary = if (state.hasAchievedMarsGoal) {
            "Mars inclined-plane goal achieved! Overcame static friction (μs = 0.40, θ = 30°, m = 10 kg) and accelerated the block up the ramp."
        } else {
            "Switch gravity to Mars (3.72 m/s²), set θ = 30°, μs = 0.40, m = 10 kg, and increase Applied Force above ~31.5 N to break static friction upward."
        }
        return EvaluationResult(score = score, accuracyPercent = accuracy, summary = summary)
    }

    private fun recalculate(state: InclinedPlaneState): InclinedPlaneState {
        val forces = InclinedPlanePhysics.resolveForces(
            massKg = state.massKg,
            planeAngleDeg = state.planeAngleDeg,
            gravityMps2 = state.planet.gravityMps2,
            muStatic = state.muStatic,
            muKinetic = state.muKinetic,
            appliedForceN = state.appliedForceN,
            appliedAngleDeg = state.appliedAngleDeg,
        )

        val marsGoalNow = state.planet == PlanetGravity.MARS &&
            abs(state.planeAngleDeg - 30.0) <= 1.0 &&
            abs(state.muStatic - 0.40) <= 0.02 &&
            abs(state.massKg - 10.0) <= 0.5 &&
            !forces.isLiftedOff &&
            forces.accelerationMps2 > 0.05

        val achieved = state.hasAchievedMarsGoal || marsGoalNow
        val warning = if (forces.isLiftedOff) {
            "LIFT-OFF: Upward force component (${String.format("%.1f", forces.appliedPerpN)} N) exceeds mg·cosθ (${String.format("%.1f", forces.gravityPerpN)} N) → Normal Force N = 0!"
        } else {
            null
        }
        val instruction = when {
            achieved -> "✓ Mars static-friction breakaway achieved! Tap Finish to save your Free-Body Diagram analysis."
            forces.isLiftedOff -> "Block lifted off the ramp (N = 0). Lower Applied Angle φ or Applied Force."
            else -> "Goal: On Mars (3.72 m/s²), set θ = 30°, μs = 0.40, m = 10 kg, and apply force to accelerate up the ramp."
        }

        return state.copy(
            forces = forces,
            hasAchievedMarsGoal = achieved,
            safetyWarning = warning,
            stepInstruction = instruction,
        )
    }
}
