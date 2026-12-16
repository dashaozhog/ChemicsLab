package com.example.chemicslab.domain.simulation

import com.example.chemicslab.domain.model.Measurement
import kotlin.math.min
import kotlin.math.roundToInt

// Pure Kotlin: no android.* and no Compose imports.

data class MissileInterceptState(
    override val experimentId: Int,
    val lockOnTimeSec: Double = 6.0,
    val launchAngleDeg: Double = 45.0,
    val boostAccelMps2: Double = 110.0,
    val pnGainN: Double = 3.5,
    val lastResult: InterceptResult? = null,
    val launchCount: Int = 0,
    val hasSuccessfulIntercept: Boolean = false,
    val bestMissMeters: Double? = null,
    override val stepInstruction: String = "Goal: Achieve a direct kinetic hit (< 2 m miss) above 10 km safe altitude using Proportional Navigation.",
    override val safetyWarning: String? = "Minimum safe intercept altitude is 10.0 km. Late radar lock-on risks low-altitude impact.",
    override val isCompleted: Boolean = false,
    override val measurements: List<Measurement> = emptyList(),
) : SimulationState

sealed interface MissileInterceptAction : LabAction {
    data class SetLockOnTime(val seconds: Double) : MissileInterceptAction
    data class SetLaunchAngle(val angleDeg: Double) : MissileInterceptAction
    data class SetBoostAccel(val accelMps2: Double) : MissileInterceptAction
    data class SetPnGain(val gainN: Double) : MissileInterceptAction
    data object Launch : MissileInterceptAction
    data object Complete : MissileInterceptAction
    data object Reset : MissileInterceptAction
}

/**
 * Pure-Kotlin Ballistic Missile Interception (Kinetic Hit-to-Kill) simulation engine.
 */
class MissileInterceptEngine : ExperimentEngine<MissileInterceptState, MissileInterceptAction> {

    override fun initialState(experimentId: Int): MissileInterceptState =
        MissileInterceptState(experimentId = experimentId)

    override fun reduce(
        state: MissileInterceptState,
        action: MissileInterceptAction,
    ): MissileInterceptState {
        if (state.isCompleted && action !is MissileInterceptAction.Reset) return state

        return when (action) {
            is MissileInterceptAction.SetLockOnTime -> {
                val v = ((action.seconds.coerceIn(
                    MissileInterceptPhysics.MIN_LOCK_TIME_SEC,
                    MissileInterceptPhysics.MAX_LOCK_TIME_SEC,
                )) * 2.0).roundToInt() / 2.0
                state.copy(lockOnTimeSec = v)
            }
            is MissileInterceptAction.SetLaunchAngle -> {
                val v = action.angleDeg.coerceIn(
                    MissileInterceptPhysics.MIN_LAUNCH_ANGLE_DEG,
                    MissileInterceptPhysics.MAX_LAUNCH_ANGLE_DEG,
                ).roundToInt().toDouble()
                state.copy(launchAngleDeg = v)
            }
            is MissileInterceptAction.SetBoostAccel -> {
                val v = ((action.accelMps2.coerceIn(
                    MissileInterceptPhysics.MIN_BOOST_ACCEL_MPS2,
                    MissileInterceptPhysics.MAX_BOOST_ACCEL_MPS2,
                )) / 5.0).roundToInt() * 5.0
                state.copy(boostAccelMps2 = v)
            }
            is MissileInterceptAction.SetPnGain -> {
                val v = ((action.gainN.coerceIn(
                    MissileInterceptPhysics.MIN_PN_GAIN,
                    MissileInterceptPhysics.MAX_PN_GAIN,
                )) * 10.0).roundToInt() / 10.0
                state.copy(pnGainN = v)
            }
            MissileInterceptAction.Launch -> {
                val result = MissileInterceptPhysics.simulateIntercept(
                    lockOnTimeSec = state.lockOnTimeSec,
                    launchAngleDeg = state.launchAngleDeg,
                    boostAccelMps2 = state.boostAccelMps2,
                    pnGainN = state.pnGainN,
                )
                val count = state.launchCount + 1
                val altKm = result.interceptAltitudeMeters / 1000.0
                val newBestMiss = state.bestMissMeters?.let { min(it, result.minMissDistanceMeters) }
                    ?: result.minMissDistanceMeters

                val measurement = Measurement(
                    stepIndex = count,
                    label = "t_lock=${state.lockOnTimeSec}s • N=${state.pnGainN} • a=${state.boostAccelMps2.toInt()} m/s²",
                    xValue = (altKm * 100.0).roundToInt() / 100.0,
                    yValue = (result.minMissDistanceMeters * 100.0).roundToInt() / 100.0,
                )

                val instruction = when (result.outcome) {
                    InterceptOutcome.SUCCESS ->
                        "KINETIC KILL! Direct intercept (${String.format("%.2f", result.minMissDistanceMeters)} m miss) at ${String.format("%.1f", altKm)} km altitude! Tap Finish."
                    InterceptOutcome.TOO_LOW ->
                        "FAILED: Intercept altitude too low (${String.format("%.1f", altKm)} km < 10.0 km). Launch earlier or increase boost."
                    InterceptOutcome.LOCK_LOST ->
                        "LOCK LOST: Target outside ±45° seeker cone (closest approach ${result.minMissDistanceMeters.roundToInt()} m). Aim closer to the incoming arc."
                    InterceptOutcome.MISSED ->
                        "MISSED: Closest approach ${result.minMissDistanceMeters.roundToInt()} m (Increase N, boost, or launch earlier)."
                }

                val warning = when (result.outcome) {
                    InterceptOutcome.TOO_LOW ->
                        "FAILED: Intercept altitude too low (${String.format("%.1f", altKm)} km < 10.0 km safe floor)!"
                    InterceptOutcome.LOCK_LOST ->
                        "LOCK LOST: Target exited ±45° seeker field of view — interceptor flew unguided!"
                    InterceptOutcome.MISSED ->
                        "MISSED: Closest approach ${result.minMissDistanceMeters.roundToInt()} m — tune PN gain N, boost, or launch timing."
                    InterceptOutcome.SUCCESS ->
                        "Minimum safe intercept altitude is 10.0 km. Valid kinetic hit-to-kill confirmed!"
                }

                state.copy(
                    lastResult = result,
                    launchCount = count,
                    hasSuccessfulIntercept = state.hasSuccessfulIntercept || result.isMissionSuccess,
                    bestMissMeters = newBestMiss,
                    measurements = state.measurements + measurement,
                    stepInstruction = instruction,
                    safetyWarning = warning,
                )
            }
            MissileInterceptAction.Complete -> state.copy(isCompleted = true)
            MissileInterceptAction.Reset -> initialState(state.experimentId)
        }
    }

    override fun evaluate(state: MissileInterceptState): EvaluationResult {
        val last = state.lastResult
        val bestMiss = state.bestMissMeters
        val score = when {
            state.hasSuccessfulIntercept -> 100
            last != null && last.isKineticHit -> 75
            bestMiss != null && bestMiss < 25.0 -> 65
            bestMiss != null && bestMiss < 200.0 -> 45
            state.launchCount > 0 -> 30
            else -> 15
        }
        val accuracy = when {
            state.hasSuccessfulIntercept -> 100.0
            bestMiss == null -> 0.0
            else -> (100.0 * (1.0 / (1.0 + bestMiss / 50.0))).let { (it * 10.0).roundToInt() / 10.0 }
        }
        val summary = when {
            state.hasSuccessfulIntercept && last != null ->
                "Kinetic hit-to-kill achieved (${String.format("%.2f", last.minMissDistanceMeters)} m miss at ${String.format("%.1f", last.interceptAltitudeMeters / 1000.0)} km) using PN guidance (N=${state.pnGainN})."
            last != null ->
                "Closest approach: ${String.format("%.1f", bestMiss ?: last.minMissDistanceMeters)} m across ${state.launchCount} launch(es)."
            else ->
                "No interceptor launched yet. Configure radar lock-on, launch angle, boost, and PN gain N, then tap Launch."
        }
        return EvaluationResult(
            score = score,
            accuracyPercent = accuracy,
            summary = summary,
        )
    }
}
