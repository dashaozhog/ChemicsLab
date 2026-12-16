package com.example.chemicslab.domain.simulation

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sign
import kotlin.math.sin

// Pure Kotlin: no android.* and no Compose imports.

enum class PlanetGravity(
    val label: String,
    val gravityMps2: Double,
) {
    MOON("Moon (1.62 m/s²)", 1.62),
    MARS("Mars (3.72 m/s²)", 3.72),
    EARTH("Earth (9.81 m/s²)", 9.81),
    JUPITER("Jupiter (24.79 m/s²)", 24.79),
}

enum class MotionRegime(val badge: String) {
    STATIC("STATIC"),
    SLIDING("SLIDING"),
    LIFTED_OFF("LIFTED OFF"),
}

data class ForceBreakdown(
    val gravityN: Double,
    val gravityParallelN: Double, // magnitude down the ramp: m*g*sin(theta)
    val gravityPerpN: Double,     // magnitude into the ramp: m*g*cos(theta)
    val appliedParallelN: Double, // up the ramp (+x): F_app*cos(phi)
    val appliedPerpN: Double,     // outward from ramp (+y): F_app*sin(phi)
    val normalN: Double,          // max(0, m*g*cos(theta) - F_app*sin(phi))
    val isLiftedOff: Boolean,
    val driveParallelN: Double,   // F_app*cos(phi) - m*g*sin(theta)
    val maxStaticFrictionN: Double,
    val frictionSignedN: Double,  // signed along +x (up the ramp = positive, down = negative)
    val netParallelN: Double,
    val accelerationMps2: Double,
    val regime: MotionRegime,
)

/**
 * Pure classical mechanics force resolution on an inclined plane.
 * Coordinate system: +x up the ramp, +y perpendicular outward from ramp.
 */
object InclinedPlanePhysics {
    const val RAMP_LENGTH_METERS = 10.0
    const val STATIC_VEL_EPS = 1e-3

    const val MIN_MASS_KG = 1.0
    const val MAX_MASS_KG = 50.0
    const val MIN_BLOCK_SIZE_M = 0.5
    const val MAX_BLOCK_SIZE_M = 2.0
    const val MIN_ANGLE_DEG = 0.0
    const val MAX_ANGLE_DEG = 60.0
    const val MIN_FORCE_N = 0.0
    const val MAX_FORCE_N = 500.0
    const val MIN_PHI_DEG = -45.0
    const val MAX_PHI_DEG = 60.0

    fun resolveForces(
        massKg: Double,
        planeAngleDeg: Double,
        gravityMps2: Double,
        muStatic: Double,
        muKinetic: Double,
        appliedForceN: Double,
        appliedAngleDeg: Double,
        velocityMps: Double = 0.0,
    ): ForceBreakdown {
        val m = massKg.coerceIn(MIN_MASS_KG, MAX_MASS_KG)
        val theta = planeAngleDeg.coerceIn(MIN_ANGLE_DEG, MAX_ANGLE_DEG) * PI / 180.0
        val phi = appliedAngleDeg.coerceIn(MIN_PHI_DEG, MAX_PHI_DEG) * PI / 180.0
        val fApp = appliedForceN.coerceIn(MIN_FORCE_N, MAX_FORCE_N)
        val effectiveMuS = muStatic.coerceIn(0.0, 1.0)
        val effectiveMuK = muKinetic.coerceIn(0.0, effectiveMuS)

        val fg = m * gravityMps2
        val fgParallel = fg * sin(theta)
        val fgPerp = fg * cos(theta)

        val fAppParallel = fApp * cos(phi)
        val fAppPerp = fApp * sin(phi)

        val rawNormal = fgPerp - fAppPerp
        val isLiftedOff = rawNormal < -1e-6
        val normal = max(0.0, rawNormal)

        val drive = fAppParallel - fgParallel
        val maxStatic = effectiveMuS * normal
        val kineticMag = effectiveMuK * normal

        val isStationary = abs(velocityMps) < STATIC_VEL_EPS
        val frictionSigned: Double
        val netParallel: Double
        val regime: MotionRegime

        if (isLiftedOff) {
            frictionSigned = 0.0
            netParallel = drive
            regime = MotionRegime.LIFTED_OFF
        } else if (isStationary) {
            if (abs(drive) <= maxStatic + 1e-9) {
                frictionSigned = -drive
                netParallel = 0.0
                regime = MotionRegime.STATIC
            } else {
                frictionSigned = -sign(drive) * kineticMag
                netParallel = drive + frictionSigned
                regime = MotionRegime.SLIDING
            }
        } else {
            frictionSigned = -sign(velocityMps) * kineticMag
            netParallel = drive + frictionSigned
            regime = MotionRegime.SLIDING
        }

        val accel = netParallel / m

        return ForceBreakdown(
            gravityN = fg,
            gravityParallelN = fgParallel,
            gravityPerpN = fgPerp,
            appliedParallelN = fAppParallel,
            appliedPerpN = fAppPerp,
            normalN = normal,
            isLiftedOff = isLiftedOff,
            driveParallelN = drive,
            maxStaticFrictionN = maxStatic,
            frictionSignedN = frictionSigned,
            netParallelN = netParallel,
            accelerationMps2 = accel,
            regime = regime,
        )
    }
}

/**
 * Zero-allocation 60fps kinematics stepper mutated in place inside withFrameNanos.
 */
class InclinedPlaneStepper {
    var positionMeters: Float = 3.0f
    var velocityMps: Float = 0.0f
    var accelerationMps2: Float = 0.0f
    var normalForceN: Float = 0.0f
    var frictionSignedN: Float = 0.0f
    var netForceN: Float = 0.0f
    var regimeCode: Int = 0 // 0 = STATIC, 1 = SLIDING, 2 = LIFTED_OFF
    var isDragging: Boolean = false

    fun reset(posMeters: Float = 3.0f) {
        positionMeters = posMeters.coerceIn(0f, InclinedPlanePhysics.RAMP_LENGTH_METERS.toFloat())
        velocityMps = 0f
        accelerationMps2 = 0f
        isDragging = false
    }

    fun step(
        dtSeconds: Float,
        massKg: Double,
        planeAngleDeg: Double,
        gravityMps2: Double,
        muStatic: Double,
        muKinetic: Double,
        appliedForceN: Double,
        appliedAngleDeg: Double,
        blockSizeMeters: Double,
        isPlaying: Boolean,
    ) {
        val m = massKg.coerceIn(InclinedPlanePhysics.MIN_MASS_KG, InclinedPlanePhysics.MAX_MASS_KG)
        val theta = planeAngleDeg * PI / 180.0
        val phi = appliedAngleDeg * PI / 180.0
        val effMuS = muStatic.coerceIn(0.0, 1.0)
        val effMuK = muKinetic.coerceIn(0.0, effMuS)

        val fg = m * gravityMps2
        val fgParallel = fg * sin(theta)
        val fgPerp = fg * cos(theta)
        val fAppParallel = appliedForceN * cos(phi)
        val fAppPerp = appliedForceN * sin(phi)

        val rawNormal = fgPerp - fAppPerp
        val lifted = rawNormal < -1e-6
        val normal = if (rawNormal > 0.0) rawNormal else 0.0
        val drive = fAppParallel - fgParallel
        val maxStatic = effMuS * normal
        val kineticMag = effMuK * normal

        val v = velocityMps.toDouble()
        val friction: Double
        val net: Double
        if (lifted) {
            friction = 0.0
            net = drive
            regimeCode = 2
        } else if (abs(v) < InclinedPlanePhysics.STATIC_VEL_EPS) {
            if (abs(drive) <= maxStatic + 1e-9) {
                friction = -drive
                net = 0.0
                regimeCode = 0
            } else {
                friction = -sign(drive) * kineticMag
                net = drive + friction
                regimeCode = 1
            }
        } else {
            friction = -sign(v) * kineticMag
            net = drive + friction
            regimeCode = 1
        }

        val accel = net / m
        normalForceN = normal.toFloat()
        frictionSignedN = friction.toFloat()
        netForceN = net.toFloat()
        accelerationMps2 = accel.toFloat()

        if (!isPlaying || isDragging || dtSeconds <= 0f) return

        val dt = dtSeconds.coerceAtMost(0.04f)
        val prevV = velocityMps
        var nextV = prevV + accelerationMps2 * dt

        // Stop cleanly at v = 0 if kinetic friction reverses velocity and static friction holds
        if (prevV != 0f && (prevV * nextV < 0f) && !lifted && abs(drive) <= maxStatic) {
            nextV = 0f
            accelerationMps2 = 0f
            regimeCode = 0
        }

        val halfSize = (blockSizeMeters * 0.5).toFloat()
        val minPos = halfSize
        val maxPos = (InclinedPlanePhysics.RAMP_LENGTH_METERS.toFloat() - halfSize).coerceAtLeast(minPos)
        var nextPos = positionMeters + nextV * dt

        if (nextPos <= minPos) {
            nextPos = minPos
            if (nextV < 0f) nextV = 0f
        } else if (nextPos >= maxPos) {
            nextPos = maxPos
            if (nextV > 0f) nextV = 0f
        }

        positionMeters = nextPos
        velocityMps = nextV
    }
}
