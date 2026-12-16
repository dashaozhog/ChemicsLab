package com.example.chemicslab.domain.simulation

import com.example.chemicslab.domain.model.Measurement
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

// Pure Kotlin: no android.* and no Compose imports.

data class BallisticsState(
    override val experimentId: Int,
    val elevationDeg: Double = 45.0,
    val muzzleVelocityMps: Double = 240.0,
    val massKg: Double = 25.0,
    val dragCoefficient: Double = 0.35,
    val windMps: Double = -20.0, // -20 m/s headwind by default
    val targetDistanceMeters: Double = 3200.0,
    val targetToleranceMeters: Double = 15.0,
    val lastShot: TrajectoryResult? = null,
    val lastMissErrorMeters: Double? = null,
    val shotCount: Int = 0,
    val hasHitTargetInWind: Boolean = false,
    val bestErrorMeters: Double? = null,
    override val stepInstruction: String = "Goal: Hit the target bunker at 3200 m (±15 m) while compensating for a ≥ 20 m/s headwind/crosswind.",
    override val safetyWarning: String? = "Verify elevation and windage before firing. Air drag dramatically shortens range vs. vacuum.",
    override val isCompleted: Boolean = false,
    override val measurements: List<Measurement> = emptyList(),
) : SimulationState

sealed interface BallisticsAction : LabAction {
    data class SetElevation(val angleDeg: Double) : BallisticsAction
    data class SetMuzzleVelocity(val velocityMps: Double) : BallisticsAction
    data class SetMass(val massKg: Double) : BallisticsAction
    data class SetDragCoefficient(val cd: Double) : BallisticsAction
    data class SetWind(val windMps: Double) : BallisticsAction
    data object Fire : BallisticsAction
    data object Complete : BallisticsAction
    data object Reset : BallisticsAction
}

/**
 * Pure-Kotlin Exterior Ballistics (Artillery & Unguided Rocket) simulation engine.
 */
class BallisticsEngine : ExperimentEngine<BallisticsState, BallisticsAction> {

    override fun initialState(experimentId: Int): BallisticsState =
        BallisticsState(experimentId = experimentId)

    override fun reduce(state: BallisticsState, action: BallisticsAction): BallisticsState {
        if (state.isCompleted && action !is BallisticsAction.Reset) return state

        return when (action) {
            is BallisticsAction.SetElevation -> {
                val v = ((action.angleDeg.coerceIn(BallisticsPhysics.MIN_ANGLE_DEG, BallisticsPhysics.MAX_ANGLE_DEG)) * 2.0).roundToInt() / 2.0
                state.copy(elevationDeg = v)
            }
            is BallisticsAction.SetMuzzleVelocity -> {
                val v = action.velocityMps.coerceIn(BallisticsPhysics.MIN_VELOCITY_MPS, BallisticsPhysics.MAX_VELOCITY_MPS).roundToInt().toDouble()
                state.copy(muzzleVelocityMps = v)
            }
            is BallisticsAction.SetMass -> {
                val v = action.massKg.coerceIn(BallisticsPhysics.MIN_MASS_KG, BallisticsPhysics.MAX_MASS_KG).roundToInt().toDouble()
                state.copy(massKg = v)
            }
            is BallisticsAction.SetDragCoefficient -> {
                val v = ((action.cd.coerceIn(BallisticsPhysics.MIN_CD, BallisticsPhysics.MAX_CD)) * 100.0).roundToInt() / 100.0
                state.copy(dragCoefficient = v)
            }
            is BallisticsAction.SetWind -> {
                val v = action.windMps.coerceIn(BallisticsPhysics.MIN_WIND_MPS, BallisticsPhysics.MAX_WIND_MPS).roundToInt().toDouble()
                state.copy(windMps = v)
            }
            BallisticsAction.Fire -> {
                val result = BallisticsPhysics.simulateTrajectory(
                    angleDeg = state.elevationDeg,
                    muzzleVelocityMps = state.muzzleVelocityMps,
                    massKg = state.massKg,
                    dragCoefficient = state.dragCoefficient,
                    windMps = state.windMps,
                )
                val signedError = result.realRangeMeters - state.targetDistanceMeters
                val absError = abs(signedError)
                val isHit = absError <= state.targetToleranceMeters
                val meetsWindCondition = abs(state.windMps) >= 20.0
                val hitWithWind = state.hasHitTargetInWind || (isHit && meetsWindCondition)
                val newBest = state.bestErrorMeters?.let { min(it, absError) } ?: absError
                val shotNum = state.shotCount + 1

                val measurement = Measurement(
                    stepIndex = shotNum,
                    label = "${state.elevationDeg}° • ${state.muzzleVelocityMps.toInt()} m/s • Wind ${state.windMps.toInt()} m/s",
                    xValue = (result.realRangeMeters * 10.0).roundToInt() / 10.0,
                    yValue = (signedError * 10.0).roundToInt() / 10.0,
                )

                val instruction = when {
                    isHit && meetsWindCondition ->
                        "DIRECT HIT! Impact at ${result.realRangeMeters.roundToInt()} m (error ${String.format("%+.1f", signedError)} m) under ${state.windMps.toInt()} m/s wind. Tap Finish!"
                    isHit ->
                        "Hit target (${result.realRangeMeters.roundToInt()} m), but set wind to at least ±20 m/s to complete the wind-compensation objective."
                    signedError > 0 ->
                        "Overshot by +${absError.roundToInt()} m (landed at ${result.realRangeMeters.roundToInt()} m vs ${state.targetDistanceMeters.toInt()} m). Reduce velocity or adjust angle."
                    else ->
                        "Undershot by -${absError.roundToInt()} m (landed at ${result.realRangeMeters.roundToInt()} m vs ${state.targetDistanceMeters.toInt()} m). Increase velocity or adjust angle."
                }

                state.copy(
                    lastShot = result,
                    lastMissErrorMeters = signedError,
                    shotCount = shotNum,
                    hasHitTargetInWind = hitWithWind,
                    bestErrorMeters = newBest,
                    measurements = state.measurements + measurement,
                    stepInstruction = instruction,
                )
            }
            BallisticsAction.Complete -> state.copy(isCompleted = true)
            BallisticsAction.Reset -> initialState(state.experimentId)
        }
    }

    override fun evaluate(state: BallisticsState): EvaluationResult {
        val best = state.bestErrorMeters
        val score = when {
            state.hasHitTargetInWind -> 100
            best != null && best <= state.targetToleranceMeters -> 85
            best != null && best <= 60.0 -> 75
            best != null && best <= 200.0 -> 60
            state.shotCount > 0 -> 40
            else -> 15
        }
        val accuracy = when {
            best == null -> 0.0
            else -> (100.0 * (1.0 - (best / state.targetDistanceMeters).coerceIn(0.0, 1.0)))
                .let { (it * 10.0).roundToInt() / 10.0 }
        }
        val summary = when {
            state.hasHitTargetInWind ->
                "Target bunker neutralized within ±${state.targetToleranceMeters.toInt()} m (best error ${String.format("%.1f", best ?: 0.0)} m) in ${state.shotCount} shot(s) with ≥ 20 m/s wind compensation."
            best != null ->
                "Closest impact was ${String.format("%.1f", best)} m from the ${state.targetDistanceMeters.toInt()} m bunker across ${state.shotCount} shot(s)."
            else ->
                "No shots fired. Adjust elevation, velocity, mass, Cd, and wind, then tap Fire."
        }
        return EvaluationResult(
            score = score,
            accuracyPercent = accuracy,
            summary = summary,
        )
    }
}
