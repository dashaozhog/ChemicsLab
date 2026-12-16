package com.example.chemicslab.domain.simulation

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

// Pure Kotlin: no android.* and no Compose imports.

data class InterceptPoint(
    val xMeters: Double,
    val yMeters: Double,
    val timeSec: Double,
)

enum class InterceptOutcome {
    SUCCESS,
    LOCK_LOST,
    TOO_LOW,
    MISSED,
}

data class InterceptResult(
    val targetPoints: List<InterceptPoint>,
    val interceptorPoints: List<InterceptPoint>,
    val minMissDistanceMeters: Double,
    val interceptAltitudeMeters: Double,
    val interceptXMeters: Double,
    val interceptTimeSec: Double,
    val peakClosingVelocityMps: Double,
    val peakLosRateDegPerSec: Double,
    val isLockLost: Boolean,
    val isKineticHit: Boolean,
    val isSafeAltitude: Boolean,
    val isMissionSuccess: Boolean,
    val outcome: InterceptOutcome,
)

/**
 * Pure-Kotlin 2D kinetic hit-to-kill interception physics using Proportional Navigation (PN):
 *   a_c = N * V_c * lambda_dot
 * where V_c is closing velocity and lambda_dot is Line-of-Sight (LOS) angular rate.
 */
object MissileInterceptPhysics {
    const val GRAVITY_MPS2 = 9.81
    const val MAX_MISS_METERS = 2.0
    const val MIN_SAFE_ALTITUDE_METERS = 10_000.0

    const val MIN_LOCK_TIME_SEC = 0.0
    const val MAX_LOCK_TIME_SEC = 20.0
    const val MIN_LAUNCH_ANGLE_DEG = 15.0
    const val MAX_LAUNCH_ANGLE_DEG = 85.0
    const val MIN_BOOST_ACCEL_MPS2 = 40.0
    const val MAX_BOOST_ACCEL_MPS2 = 160.0
    const val MIN_PN_GAIN = 2.0
    const val MAX_PN_GAIN = 5.0

    // Incoming ballistic target initial state (descending toward defended base at (0, 0))
    const val TARGET_START_X_M = 42_000.0
    const val TARGET_START_Y_M = 24_000.0
    private const val TARGET_INIT_VX_MPS = -1_180.0
    private const val TARGET_INIT_VY_MPS = -420.0
    private const val TARGET_DRAG_COEFF = 1.6e-6 // subtle atmospheric drag deceleration

    private const val INTERCEPTOR_INIT_SPEED_MPS = 260.0
    private const val INTERCEPTOR_BURN_TIME_SEC = 6.0 // 6.0 s finite rocket motor burn
    private const val INTERCEPTOR_GUIDANCE_DELAY_SEC = 1.2 // unguided rail launch phase
    private const val INTERCEPTOR_MAX_SPEED_MPS = 2_200.0
    private const val INTERCEPTOR_DRAG_COEFF = 4.5e-7 // stratospheric aerodynamic drag
    private const val MAX_LATERAL_ACCEL_MPS2 = 245.0 // 25 G lateral acceleration cap
    private const val SEEKER_MAX_OFF_BORESIGHT_COS = 0.70710678 // cos(45°) seeker FOV cone

    fun simulateIntercept(
        lockOnTimeSec: Double,
        launchAngleDeg: Double,
        boostAccelMps2: Double,
        pnGainN: Double,
        dt: Double = 0.01,
    ): InterceptResult {
        val lockTime = lockOnTimeSec.coerceIn(MIN_LOCK_TIME_SEC, MAX_LOCK_TIME_SEC)
        val angleRad = launchAngleDeg.coerceIn(MIN_LAUNCH_ANGLE_DEG, MAX_LAUNCH_ANGLE_DEG) * PI / 180.0
        val boost = boostAccelMps2.coerceIn(MIN_BOOST_ACCEL_MPS2, MAX_BOOST_ACCEL_MPS2)
        val gainN = pnGainN.coerceIn(MIN_PN_GAIN, MAX_PN_GAIN)

        var tx = TARGET_START_X_M
        var ty = TARGET_START_Y_M
        var tvx = TARGET_INIT_VX_MPS
        var tvy = TARGET_INIT_VY_MPS

        var launched = false
        var ix = 0.0
        var iy = 0.0
        var ivx = 0.0
        var ivy = 0.0

        val rawTarget = ArrayList<InterceptPoint>(512)
        val rawInterceptor = ArrayList<InterceptPoint>(512)
        rawTarget.add(InterceptPoint(tx, ty, 0.0))

        var minMiss = Double.POSITIVE_INFINITY
        var bestAlt = 0.0
        var bestX = 0.0
        var bestTime = 0.0
        var peakVc = 0.0
        var peakLosRateDeg = 0.0

        var t = 0.0
        val maxTime = 48.0
        var passedClosest = false
        var lockLost = false
        var stepCounter = 0

        while (t < maxTime) {
            stepCounter++
            val prevTx = tx
            val prevTy = ty
            val prevIx = ix
            val prevIy = iy

            // Launch interceptor at radar lock-on timestamp
            if (!launched && t >= lockTime) {
                launched = true
                ix = 0.0
                iy = 0.0
                ivx = INTERCEPTOR_INIT_SPEED_MPS * cos(angleRad)
                ivy = INTERCEPTOR_INIT_SPEED_MPS * sin(angleRad)
                rawInterceptor.add(InterceptPoint(ix, iy, t))
            }

            // Adaptive terminal sub-stepping for sub-meter CPA accuracy at high closing speeds
            val currentRange = if (launched) hypot(tx - ix, ty - iy) else Double.POSITIVE_INFINITY
            val stepDt = when {
                currentRange < 500.0 -> 0.0005
                currentRange < 3_000.0 -> 0.002
                else -> dt
            }

            // 1. Target ballistic + atmospheric drag update
            val tSpeed = hypot(tvx, tvy)
            val tax = -TARGET_DRAG_COEFF * tSpeed * tvx
            val tay = -GRAVITY_MPS2 - TARGET_DRAG_COEFF * tSpeed * tvy
            tvx += tax * stepDt
            tvy += tay * stepDt
            tx += tvx * stepDt
            ty += tvy * stepDt

            // 2. Interceptor True Proportional Navigation (PN) guidance update
            if (launched) {
                val rx = tx - ix
                val ry = ty - iy
                val rangeSq = rx * rx + ry * ry
                val range = hypot(rx, ry).coerceAtLeast(1e-6)

                val vrx = tvx - ivx
                val vry = tvy - ivy

                // Closing velocity V_c = -(r . v_rel) / |r|
                val vc = -(rx * vrx + ry * vry) / range
                if (vc > peakVc) peakVc = vc

                // Exact LOS angular rate lambda_dot = (rx * vry - ry * vrx) / R^2
                val losRateRad = (rx * vry - ry * vrx) / rangeSq.coerceAtLeast(1e-6)
                val losRateDeg = kotlin.math.abs(losRateRad * 180.0 / PI)
                if (losRateDeg > peakLosRateDeg) peakLosRateDeg = losRateDeg

                val iSpeed = hypot(ivx, ivy).coerceAtLeast(1e-3)
                val ux = ivx / iSpeed
                val uy = ivy / iSpeed
                // Pure PN normal perpendicular to interceptor velocity (aerodynamic lift cannot add free thrust)
                val nx = -uy
                val ny = ux

                val flightSinceLaunch = t - lockTime
                val cosOffBoresight = (ux * rx + uy * ry) / range
                if (flightSinceLaunch >= INTERCEPTOR_GUIDANCE_DELAY_SEC && cosOffBoresight < SEEKER_MAX_OFF_BORESIGHT_COS) {
                    lockLost = true
                }
                val guidanceActive = flightSinceLaunch >= INTERCEPTOR_GUIDANCE_DELAY_SEC && !lockLost && vc > 0.0

                // Pure PN lateral acceleration a_c = N * V_c * lambda_dot capped at 25 G (245 m/s^2)
                val ac = if (guidanceActive) {
                    (gainN * vc * losRateRad)
                        .coerceIn(-MAX_LATERAL_ACCEL_MPS2, MAX_LATERAL_ACCEL_MPS2)
                } else {
                    0.0
                }

                val burnActive = flightSinceLaunch <= INTERCEPTOR_BURN_TIME_SEC && iSpeed < INTERCEPTOR_MAX_SPEED_MPS
                val axialBoost = if (burnActive) boost else 0.0
                val inducedTurnDrag = 0.002 * ac * ac
                val dragDecel = INTERCEPTOR_DRAG_COEFF * iSpeed * iSpeed + inducedTurnDrag

                // Realistic forces: finite 6s axial boost - drag - induced turn drag + 25G-capped PN lift + gravity
                val iax = ux * (axialBoost - dragDecel) + nx * ac
                val iay = uy * (axialBoost - dragDecel) + ny * ac - GRAVITY_MPS2

                ivx += iax * stepDt
                ivy += iay * stepDt
                ix += ivx * stepDt
                iy += ivy * stepDt

                // Exact continuous closest point of approach (CPA) within this segment
                val dRelX = (tx - ix) - (prevTx - prevIx)
                val dRelY = (ty - iy) - (prevTy - prevIy)
                val segLenSq = dRelX * dRelX + dRelY * dRelY
                val prevRelX = prevTx - prevIx
                val prevRelY = prevTy - prevIy
                val frac = if (segLenSq > 1e-12) {
                    (-(prevRelX * dRelX + prevRelY * dRelY) / segLenSq).coerceIn(0.0, 1.0)
                } else {
                    1.0
                }
                val cpaRelX = prevRelX + dRelX * frac
                val cpaRelY = prevRelY + dRelY * frac
                val cpaDist = hypot(cpaRelX, cpaRelY)

                if (cpaDist < minMiss) {
                    minMiss = cpaDist
                    bestX = prevIx + (ix - prevIx) * frac
                    bestAlt = (prevIy + (iy - prevIy) * frac).coerceAtLeast(0.0)
                    bestTime = t + stepDt * frac
                } else if (minMiss < 250.0 && cpaDist > minMiss + 150.0) {
                    passedClosest = true
                }

                if (stepCounter % 6 == 0 || minMiss < MAX_MISS_METERS || passedClosest) {
                    rawInterceptor.add(InterceptPoint(ix, iy.coerceAtLeast(0.0), t + stepDt))
                }
            }

            t += stepDt

            if (stepCounter % 6 == 0 || ty <= 0.0 || minMiss < MAX_MISS_METERS || passedClosest) {
                rawTarget.add(InterceptPoint(tx, ty.coerceAtLeast(0.0), t))
            }

            if (minMiss < MAX_MISS_METERS || passedClosest || ty <= 0.0 || tx < -2_000.0) {
                break
            }
        }

        val resolvedMiss = if (minMiss.isFinite()) minMiss else hypot(tx, ty)
        val isHit = resolvedMiss < MAX_MISS_METERS
        val isSafe = bestAlt > MIN_SAFE_ALTITUDE_METERS
        val outcome = when {
            isHit && isSafe -> InterceptOutcome.SUCCESS
            isHit && !isSafe -> InterceptOutcome.TOO_LOW
            lockLost -> InterceptOutcome.LOCK_LOST
            else -> InterceptOutcome.MISSED
        }

        return InterceptResult(
            targetPoints = downsample(rawTarget, 90),
            interceptorPoints = downsample(rawInterceptor, 90),
            minMissDistanceMeters = resolvedMiss,
            interceptAltitudeMeters = bestAlt,
            interceptXMeters = bestX,
            interceptTimeSec = bestTime,
            peakClosingVelocityMps = peakVc,
            peakLosRateDegPerSec = peakLosRateDeg,
            isLockLost = lockLost,
            isKineticHit = isHit,
            isSafeAltitude = isSafe,
            isMissionSuccess = outcome == InterceptOutcome.SUCCESS,
            outcome = outcome,
        )
    }

    private fun downsample(points: List<InterceptPoint>, targetCount: Int): List<InterceptPoint> {
        if (points.size <= targetCount) return points
        val out = ArrayList<InterceptPoint>(targetCount)
        val lastIdx = points.lastIndex
        for (i in 0 until targetCount - 1) {
            val idx = ((i.toDouble() / (targetCount - 1)) * lastIdx).toInt()
            out.add(points[idx])
        }
        out.add(points[lastIdx])
        return out
    }
}
