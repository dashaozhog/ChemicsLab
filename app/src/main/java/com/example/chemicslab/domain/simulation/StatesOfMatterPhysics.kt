package com.example.chemicslab.domain.simulation

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

// Pure Kotlin: no android.* and no Compose imports.

enum class MatterPhase(val badge: String) {
    SOLID("SOLID (ICE)"),
    LIQUID("LIQUID (WATER)"),
    GAS("GAS (STEAM)"),
}

/**
 * Pure thermodynamics & phase-transition math for H2O inside a variable-volume chamber.
 */
object StatesOfMatterPhysics {
    const val MIN_TEMP_C = -50.0
    const val MAX_TEMP_C = 200.0
    const val MIN_VOLUME_FRACTION = 0.25
    const val MAX_VOLUME_FRACTION = 1.00
    const val CRITICAL_PRESSURE_ATM = 10.0
    const val TARGET_STEAM_MIN_ATM = 4.0
    const val TARGET_STEAM_MAX_ATM = 6.0

    fun celsiusToKelvin(tempC: Double): Double = tempC + 273.15

    /**
     * Water boiling point shifts gently upward with pressure; at 1.0 atm it is exactly 100.0 °C.
     */
    fun boilingPointCelsius(pressureAtm: Double): Double {
        val safeP = pressureAtm.coerceAtLeast(0.5)
        return (100.0 + 3.0 * ln(safeP)).coerceIn(95.0, 115.0)
    }

    fun classifyPhase(tempC: Double, pressureAtm: Double = 1.0): MatterPhase = when {
        tempC < 0.0 -> MatterPhase.SOLID
        tempC < boilingPointCelsius(pressureAtm) -> MatterPhase.LIQUID
        else -> MatterPhase.GAS
    }

    /**
     * Calibrated chamber pressure in atm:
     * - Liquid water at 25°C, V=1.00 reads ~1.00 atm.
     * - Gas/Steam scales directly with T_K / V_eff (Ideal Gas Law), reaching 4–6 atm on compression
     *   and exceeding 10.0 atm under high temperature + strong compression.
     */
    fun calculatePressureAtm(
        tempC: Double,
        volumeFraction: Double,
        phase: MatterPhase,
    ): Double {
        val tK = celsiusToKelvin(tempC).coerceAtLeast(1.0)
        val v = volumeFraction.coerceIn(MIN_VOLUME_FRACTION, MAX_VOLUME_FRACTION)
        return when (phase) {
            MatterPhase.SOLID -> {
                val base = 0.92 * (tK / 273.15)
                base / (0.45 + 0.55 * v)
            }
            MatterPhase.LIQUID -> {
                val base = 1.00 * (tK / 298.15)
                base / (0.35 + 0.65 * v)
            }
            MatterPhase.GAS -> {
                2.20 * (tK / 373.15) / v
            }
        }
    }

    /**
     * Maxwell-Boltzmann average speed scaling factor proportional to sqrt(T_K).
     */
    fun speedScale(tempC: Double): Float {
        val tK = celsiusToKelvin(tempC).coerceAtLeast(50.0)
        return sqrt(tK / 298.15).toFloat()
    }
}

/**
 * Mutable water molecule mutated in place every frame (zero GC allocations at 60fps).
 */
class WaterMolecule(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val anchorX: Float,
    val anchorY: Float,
    var angleRad: Float,
    val spinSpeed: Float,
)

/**
 * Zero-allocation 60fps molecular kinematics integrator for Solid, Liquid, and Gas H2O.
 */
class StatesOfMatterParticleStepper(
    val moleculeCount: Int = 72,
    random: Random = Random(42),
) {
    val molecules: Array<WaterMolecule>

    // Animated lid position (0f = top of chamber, 0.75f = compressed to 25% volume; < 0f when blown off)
    var animatedLidY: Float = 0f
        private set

    init {
        val cols = 12
        val rows = (moleculeCount + cols - 1) / cols
        val leftMargin = 0.12f
        val rightMargin = 0.88f
        val bottomY = 0.95f
        val rowSpacing = 0.048f
        val colSpacing = (rightMargin - leftMargin) / (cols - 1).coerceAtLeast(1)

        molecules = Array(moleculeCount) { idx ->
            val row = idx / cols
            val col = idx % cols
            val hexOffset = if (row % 2 == 1) colSpacing * 0.45f else 0f
            val ax = (leftMargin + col * colSpacing + hexOffset).coerceIn(0.08f, 0.92f)
            val ay = (bottomY - row * rowSpacing).coerceIn(0.62f, 0.96f)
            val angle = random.nextFloat() * (2f * PI.toFloat())
            val speed = 0.15f + random.nextFloat() * 0.25f
            WaterMolecule(
                x = ax,
                y = ay,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed,
                anchorX = ax,
                anchorY = ay,
                angleRad = random.nextFloat() * (2f * PI.toFloat()),
                spinSpeed = (random.nextFloat() - 0.5f) * 3.5f,
            )
        }
    }

    fun reset() {
        animatedLidY = 0f
        for (i in 0 until moleculeCount) {
            val m = molecules[i]
            m.x = m.anchorX
            m.y = m.anchorY
            m.vx = 0f
            m.vy = 0f
        }
    }

    fun step(
        deltaTimeSeconds: Float,
        tempC: Double,
        volumeFraction: Double,
        phase: MatterPhase,
        isLidBlownOff: Boolean,
    ) {
        if (deltaTimeSeconds <= 0f) return
        val dt = deltaTimeSeconds.coerceAtMost(0.04f)
        val speedScale = StatesOfMatterPhysics.speedScale(tempC)
        val targetLidY = if (isLidBlownOff) {
            -0.35f
        } else {
            (1.0 - volumeFraction.coerceIn(0.25, 1.0)).toFloat()
        }

        // Smooth lid follow or explosive upward shoot when blown off
        animatedLidY = if (isLidBlownOff) {
            (animatedLidY - 2.2f * dt).coerceAtLeast(-0.35f)
        } else {
            animatedLidY + (targetLidY - animatedLidY) * (12f * dt).coerceAtMost(1f)
        }

        val minX = 0.04f
        val maxX = 0.96f
        val maxY = 0.97f
        val minY = if (isLidBlownOff) -0.45f else (animatedLidY + 0.035f).coerceAtMost(maxY - 0.05f)

        when (phase) {
            MatterPhase.SOLID -> stepSolid(dt, speedScale, minX, maxX, minY, maxY)
            MatterPhase.LIQUID -> stepLiquid(dt, speedScale, minX, maxX, minY, maxY)
            MatterPhase.GAS -> stepGas(dt, speedScale, minX, maxX, minY, maxY, isLidBlownOff)
        }
    }

    private fun stepSolid(
        dt: Float,
        speedScale: Float,
        minX: Float,
        maxX: Float,
        minY: Float,
        maxY: Float,
    ) {
        val springK = 36f
        val vibAmp = 0.014f * speedScale
        val damping = exp(-7.5f * dt)

        for (i in 0 until moleculeCount) {
            val m = molecules[i]
            val targetY = m.anchorY.coerceAtLeast(minY)
            val dx = m.anchorX - m.x
            val dy = targetY - m.y
            val jitterX = cos(m.angleRad * 3.1f + i) * vibAmp * 18f
            val jitterY = sin(m.angleRad * 2.7f + i) * vibAmp * 18f

            m.vx = (m.vx + (dx * springK + jitterX) * dt) * damping
            m.vy = (m.vy + (dy * springK + jitterY) * dt) * damping

            m.x = (m.x + m.vx * dt).coerceIn(minX, maxX)
            m.y = (m.y + m.vy * dt).coerceIn(minY, maxY)
            m.angleRad += m.spinSpeed * 0.2f * dt
        }
    }

    private fun stepLiquid(
        dt: Float,
        speedScale: Float,
        minX: Float,
        maxX: Float,
        minY: Float,
        maxY: Float,
    ) {
        val gravity = 1.6f
        val targetFlowSpeed = 0.24f * speedScale
        val repulseDist = 0.055f
        val repulseDistSq = repulseDist * repulseDist
        val damping = exp(-2.4f * dt)

        // Pairwise short-range intermolecular repulsion (zero allocations)
        for (i in 0 until moleculeCount) {
            val a = molecules[i]
            for (j in i + 1 until moleculeCount) {
                val b = molecules[j]
                val dx = a.x - b.x
                val dy = a.y - b.y
                val distSq = dx * dx + dy * dy
                if (distSq in 0.00001f..repulseDistSq) {
                    val dist = sqrt(distSq)
                    val push = ((repulseDist - dist) / repulseDist) * 1.9f * dt
                    val nx = dx / dist
                    val ny = dy / dist
                    a.vx += nx * push
                    a.vy += ny * push
                    b.vx -= nx * push
                    b.vy -= ny * push
                }
            }
        }

        for (i in 0 until moleculeCount) {
            val m = molecules[i]
            m.vy += gravity * dt
            m.vx += cos(m.angleRad + i) * 0.25f * speedScale * dt
            m.vx *= damping
            m.vy *= damping

            val speed = hypot(m.vx, m.vy)
            if (speed > targetFlowSpeed * 2.2f && speed > 0f) {
                val scale = (targetFlowSpeed * 2.2f) / speed
                m.vx *= scale
                m.vy *= scale
            }

            m.x += m.vx * dt
            m.y += m.vy * dt

            if (m.x < minX) {
                m.x = minX
                m.vx = -m.vx * 0.7f
            } else if (m.x > maxX) {
                m.x = maxX
                m.vx = -m.vx * 0.7f
            }

            if (m.y < minY) {
                m.y = minY
                m.vy = -m.vy * 0.5f
            } else if (m.y > maxY) {
                m.y = maxY
                m.vy = -m.vy * 0.45f
            }
            m.angleRad += m.spinSpeed * speedScale * dt
        }
    }

    private fun stepGas(
        dt: Float,
        speedScale: Float,
        minX: Float,
        maxX: Float,
        minY: Float,
        maxY: Float,
        isLidBlownOff: Boolean,
    ) {
        val targetSpeed = 0.72f * speedScale

        for (i in 0 until moleculeCount) {
            val m = molecules[i]
            if (isLidBlownOff) {
                // Steam rushes upward out of the blown chamber
                m.vy -= 1.8f * dt
            } else {
                val speed = hypot(m.vx, m.vy)
                if (speed < 0.08f) {
                    val ang = m.angleRad + i * 0.7f
                    m.vx = cos(ang) * targetSpeed
                    m.vy = sin(ang) * targetSpeed
                } else {
                    val adjust = 1f + ((targetSpeed - speed) / speed) * (2.5f * dt).coerceAtMost(1f)
                    m.vx *= adjust
                    m.vy *= adjust
                }
            }

            m.x += m.vx * dt
            m.y += m.vy * dt

            if (m.x < minX) {
                m.x = minX
                m.vx = -m.vx
            } else if (m.x > maxX) {
                m.x = maxX
                m.vx = -m.vx
            }

            if (m.y < minY) {
                if (isLidBlownOff) {
                    // Wrap escaped steam softly from bottom to keep dramatic plume alive
                    m.y = maxY - 0.05f
                } else {
                    m.y = minY
                    m.vy = -m.vy
                }
            } else if (m.y > maxY) {
                m.y = maxY
                m.vy = -m.vy
            }

            m.angleRad += m.spinSpeed * 1.6f * speedScale * dt
        }
    }
}
