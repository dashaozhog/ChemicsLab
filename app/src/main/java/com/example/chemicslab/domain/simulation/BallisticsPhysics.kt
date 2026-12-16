package com.example.chemicslab.domain.simulation

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

// Pure Kotlin: no android.* and no Compose imports.

data class TrajectoryPoint(
    val xMeters: Double,
    val yMeters: Double,
    val timeSec: Double,
)

data class TrajectoryResult(
    val vacuumPoints: List<TrajectoryPoint>,
    val realPoints: List<TrajectoryPoint>,
    val vacuumRangeMeters: Double,
    val realRangeMeters: Double,
    val maxAltitudeMeters: Double,
    val flightTimeSec: Double,
    val impactAngleDeg: Double,
)

/**
 * Pure-Kotlin exterior ballistics integrator with quadratic atmospheric drag:
 * F_d = 0.5 * rho * |v_rel|^2 * C_d * A (opposing relative air velocity v_rel = v - v_wind).
 */
object BallisticsPhysics {
    const val AIR_DENSITY_KG_M3 = 1.225
    const val GRAVITY_MPS2 = 9.81
    const val REFERENCE_AREA_M2 = 0.012 // ~124 mm artillery / rocket cross-section

    const val MIN_ANGLE_DEG = 10.0
    const val MAX_ANGLE_DEG = 85.0
    const val MIN_VELOCITY_MPS = 100.0
    const val MAX_VELOCITY_MPS = 800.0
    const val MIN_MASS_KG = 5.0
    const val MAX_MASS_KG = 100.0
    const val MIN_CD = 0.10
    const val MAX_CD = 1.00
    const val MIN_WIND_MPS = -30.0
    const val MAX_WIND_MPS = 30.0

    fun simulateTrajectory(
        angleDeg: Double,
        muzzleVelocityMps: Double,
        massKg: Double,
        dragCoefficient: Double,
        windMps: Double,
        timeStepSec: Double = 0.04,
    ): TrajectoryResult {
        val rad = angleDeg.coerceIn(MIN_ANGLE_DEG, MAX_ANGLE_DEG) * PI / 180.0
        val v0 = muzzleVelocityMps.coerceIn(MIN_VELOCITY_MPS, MAX_VELOCITY_MPS)
        val m = massKg.coerceIn(MIN_MASS_KG, MAX_MASS_KG)
        val cd = dragCoefficient.coerceIn(MIN_CD, MAX_CD)
        val wind = windMps.coerceIn(MIN_WIND_MPS, MAX_WIND_MPS)

        val v0x = v0 * cos(rad)
        val v0y = v0 * sin(rad)

        // 1. Ideal vacuum parabola
        val vacFlightTime = (2.0 * v0y) / GRAVITY_MPS2
        val vacRange = v0x * vacFlightTime
        val vacSamples = 64
        val vacuumPoints = List(vacSamples + 1) { idx ->
            val t = (idx.toDouble() / vacSamples) * vacFlightTime
            val x = v0x * t
            val y = (v0y * t - 0.5 * GRAVITY_MPS2 * t * t).coerceAtLeast(0.0)
            TrajectoryPoint(xMeters = x, yMeters = y, timeSec = t)
        }

        // 2. Real atmospheric trajectory with quadratic drag (midpoint / RK2 step-by-step)
        val dragFactor = 0.5 * AIR_DENSITY_KG_M3 * cd * REFERENCE_AREA_M2 / m
        val rawReal = ArrayList<TrajectoryPoint>(256)
        var x = 0.0
        var y = 0.0
        var vx = v0x
        var vy = v0y
        var t = 0.0
        var maxAlt = 0.0
        rawReal.add(TrajectoryPoint(0.0, 0.0, 0.0))

        val maxSteps = 8000
        for (step in 0 until maxSteps) {
            val prevX = x
            val prevY = y
            val prevT = t

            // Evaluate acceleration at start of step
            val relVx1 = vx - wind
            val relVy1 = vy
            val relSpeed1 = hypot(relVx1, relVy1)
            val ax1 = -dragFactor * relSpeed1 * relVx1
            val ay1 = -GRAVITY_MPS2 - dragFactor * relSpeed1 * relVy1

            // Midpoint velocity
            val midVx = vx + ax1 * (timeStepSec * 0.5)
            val midVy = vy + ay1 * (timeStepSec * 0.5)
            val relVx2 = midVx - wind
            val relVy2 = midVy
            val relSpeed2 = hypot(relVx2, relVy2)
            val ax2 = -dragFactor * relSpeed2 * relVx2
            val ay2 = -GRAVITY_MPS2 - dragFactor * relSpeed2 * relVy2

            x += midVx * timeStepSec
            y += midVy * timeStepSec
            vx += ax2 * timeStepSec
            vy += ay2 * timeStepSec
            t += timeStepSec

            if (y > maxAlt) maxAlt = y

            if (y <= 0.0 && step > 0) {
                val frac = (prevY / (prevY - y)).coerceIn(0.0, 1.0)
                val impactX = prevX + (x - prevX) * frac
                val impactT = prevT + timeStepSec * frac
                rawReal.add(TrajectoryPoint(impactX, 0.0, impactT))
                x = impactX
                t = impactT
                break
            } else {
                rawReal.add(TrajectoryPoint(x, y, t))
            }
        }

        val impactAngleDeg = (atan2(-vy, vx.coerceAtLeast(1e-6)) * 180.0 / PI).coerceIn(0.0, 90.0)
        val downsampledReal = downsample(rawReal, targetCount = 96)

        return TrajectoryResult(
            vacuumPoints = vacuumPoints,
            realPoints = downsampledReal,
            vacuumRangeMeters = vacRange,
            realRangeMeters = x,
            maxAltitudeMeters = maxAlt,
            flightTimeSec = t,
            impactAngleDeg = impactAngleDeg,
        )
    }

    private fun downsample(points: List<TrajectoryPoint>, targetCount: Int): List<TrajectoryPoint> {
        if (points.size <= targetCount) return points
        val out = ArrayList<TrajectoryPoint>(targetCount)
        val lastIdx = points.lastIndex
        for (i in 0 until targetCount - 1) {
            val idx = ((i.toDouble() / (targetCount - 1)) * lastIdx).toInt()
            out.add(points[idx])
        }
        out.add(points[lastIdx])
        return out
    }
}
