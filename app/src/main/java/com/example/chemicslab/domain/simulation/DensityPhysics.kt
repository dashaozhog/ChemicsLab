package com.example.chemicslab.domain.simulation

import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.exp

// Pure Kotlin: no android.* and no Compose imports.

enum class FluidPreset(
    val label: String,
    val densityGPerCm3: Double,
) {
    WATER("Water", 1.00),
    OIL("Oil", 0.80),
    SALTWATER("Saltwater", 1.20),
    HONEY("Honey", 1.42),
}

enum class BlockMaterial(
    val label: String,
    val densityGPerCm3: Double,
) {
    CORK("Cork", 0.24),
    OAK_WOOD("Oak Wood", 0.70),
    ICE("Ice", 0.92),
    BRICK("Brick", 2.00),
    ALUMINUM("Aluminum", 2.70),
    IRON("Iron", 7.87),
}

enum class BuoyancyState(val label: String) {
    FLOATING("Floating"),
    NEUTRAL("Neutral Buoyancy"),
    SINKING("Sinking"),
}

/**
 * Pure physics helpers for buoyancy, Archimedes displacement, and mass/density calculations.
 */
object DensityPhysics {
    const val NEUTRAL_EPSILON = 0.01

    fun massGrams(densityGPerCm3: Double, volumeCm3: Double): Double =
        densityGPerCm3 * volumeCm3

    fun classifyBuoyancy(blockDensity: Double, fluidDensity: Double): BuoyancyState = when {
        abs(blockDensity - fluidDensity) <= NEUTRAL_EPSILON -> BuoyancyState.NEUTRAL
        blockDensity < fluidDensity -> BuoyancyState.FLOATING
        else -> BuoyancyState.SINKING
    }

    /**
     * Equilibrium submerged volume fraction:
     * - Floating (rho_block < rho_fluid): rho_block / rho_fluid
     * - Neutral or Sinking: 1.0 (fully submerged)
     */
    fun equilibriumSubmergedFraction(blockDensity: Double, fluidDensity: Double): Double {
        if (fluidDensity <= 0.0) return 1.0
        return if (blockDensity < fluidDensity) {
            (blockDensity / fluidDensity).coerceIn(0.0, 1.0)
        } else {
            1.0
        }
    }

    fun displacedVolumeMl(volumeCm3: Double, submergedFraction: Double): Double =
        volumeCm3 * submergedFraction.coerceIn(0.0, 1.0)

    /**
     * Normalized block height in tank coordinates (0 = top of tank, 1 = tank floor).
     */
    fun blockSizeFraction(volumeCm3: Double): Float {
        val sideScale = cbrt(volumeCm3.coerceIn(50.0, 250.0) / 100.0).toFloat()
        return (0.145f * sideScale).coerceIn(0.11f, 0.20f)
    }

    /**
     * Returns submerged fraction [0f..1f] for a block centered at [centerY] with height [height]
     * against a water surface at [waterSurfaceY] (0 = top, 1 = bottom).
     */
    fun submergedFractionAt(centerY: Float, height: Float, waterSurfaceY: Float): Float {
        if (height <= 0f) return 0f
        val bottomY = centerY + height * 0.5f
        return ((bottomY - waterSurfaceY) / height).coerceIn(0f, 1f)
    }

    /**
     * Water surface Y coordinate in normalized tank space (0 = top, 1 = bottom).
     */
    fun waterSurfaceY(
        initialVolumeMl: Double,
        totalDisplacedMl: Double,
        tankCapacityMl: Double,
    ): Float {
        val fillFraction = ((initialVolumeMl + totalDisplacedMl) / tankCapacityMl).coerceIn(0.12, 0.94)
        return (1.0 - fillFraction).toFloat()
    }
}

/**
 * Mutable physics body mutated in place each frame to ensure zero heap allocations at 60fps.
 */
class MutableBlockBody(
    var id: Int = -1,
    var active: Boolean = false,
    var x: Float = 0.5f,
    var y: Float = 0.25f,
    var vy: Float = 0f,
    var sizeFraction: Float = 0.145f,
    var densityGPerCm3: Double = 0.70,
    var volumeCm3: Double = 100.0,
    var isDragging: Boolean = false,
    var submergedFraction: Float = 0f,
)

/**
 * Zero-allocation frame-rate-independent buoyancy & bobbing physics integrator.
 */
class DensityPhysicsStepper(maxBodies: Int = 5) {
    val bodies: Array<MutableBlockBody> = Array(maxBodies) { MutableBlockBody() }
    var waterSurfaceY: Float = 0.5f
        private set
    var totalDisplacedMl: Double = 0.0
        private set

    fun syncFromDomain(
        blocks: List<DensityBlock>,
        initialWaterVolumeMl: Double,
        tankCapacityMl: Double,
    ) {
        // Deactivate slots whose block was removed
        for (i in bodies.indices) {
            val slot = bodies[i]
            if (slot.active && blocks.none { it.id == slot.id }) {
                slot.active = false
                slot.id = -1
                slot.isDragging = false
            }
        }

        // Update existing or allocate into a free slot
        for (block in blocks) {
            var slot = bodies.firstOrNull { it.active && it.id == block.id }
            if (slot == null) {
                slot = bodies.firstOrNull { !it.active } ?: continue
                slot.id = block.id
                slot.active = true
                slot.x = block.initialXFraction
                slot.y = block.initialYFraction
                slot.vy = 0f
                slot.isDragging = false
            }
            slot.densityGPerCm3 = block.densityGPerCm3
            slot.volumeCm3 = block.volumeCm3
            slot.sizeFraction = DensityPhysics.blockSizeFraction(block.volumeCm3)
        }

        recomputeWaterLevel(initialWaterVolumeMl, tankCapacityMl)
    }

    fun step(
        deltaTimeSeconds: Float,
        fluidDensity: Double,
        initialWaterVolumeMl: Double,
        tankCapacityMl: Double,
    ) {
        if (deltaTimeSeconds <= 0f) return
        val dt = deltaTimeSeconds.coerceAtMost(0.04f)
        val gravity = 2.4f // tank heights / s^2

        recomputeWaterLevel(initialWaterVolumeMl, tankCapacityMl)

        for (i in bodies.indices) {
            val b = bodies[i]
            if (!b.active) continue

            val halfH = b.sizeFraction * 0.5f
            val sub = DensityPhysics.submergedFractionAt(b.y, b.sizeFraction, waterSurfaceY)
            b.submergedFraction = sub

            if (b.isDragging) {
                b.vy = 0f
                continue
            }

            val rhoBlock = b.densityGPerCm3.coerceAtLeast(0.05)
            val isNeutral = abs(rhoBlock - fluidDensity) <= DensityPhysics.NEUTRAL_EPSILON

            val netAccel = if (isNeutral && sub >= 0.99f) {
                0f
            } else {
                // Archimedes net acceleration: a = g * (1 - (rho_fluid / rho_block) * f_sub)
                val buoyantRatio = (fluidDensity / rhoBlock).toFloat() * sub
                gravity * (1f - buoyantRatio)
            }

            b.vy += netAccel * dt

            // Hydrodynamic drag (stronger in fluid so floating blocks bob smoothly and settle)
            val dragCoeff = 0.6f + 4.2f * sub
            b.vy *= exp(-dragCoeff * dt)

            b.y += b.vy * dt

            // Tank top and floor boundaries
            val minY = halfH
            val maxY = 1f - halfH
            if (b.y < minY) {
                b.y = minY
                if (b.vy < 0f) b.vy = -b.vy * 0.25f
            } else if (b.y > maxY) {
                b.y = maxY
                if (b.vy > 0f) b.vy = -b.vy * 0.15f
            }
        }

        recomputeWaterLevel(initialWaterVolumeMl, tankCapacityMl)
    }

    fun findBody(blockId: Int): MutableBlockBody? =
        bodies.firstOrNull { it.active && it.id == blockId }

    fun hitTest(normX: Float, normY: Float, aspectRatio: Float): Int? {
        for (i in bodies.indices.reversed()) {
            val b = bodies[i]
            if (!b.active) continue
            val halfH = b.sizeFraction * 0.5f
            val halfW = (halfH / aspectRatio.coerceAtLeast(0.4f)) * 1.15f
            if (normX in (b.x - halfW)..(b.x + halfW) && normY in (b.y - halfH)..(b.y + halfH)) {
                return b.id
            }
        }
        return null
    }

    private fun recomputeWaterLevel(initialWaterVolumeMl: Double, tankCapacityMl: Double) {
        var displaced = 0.0
        for (i in bodies.indices) {
            val b = bodies[i]
            if (!b.active) continue
            val sub = DensityPhysics.submergedFractionAt(b.y, b.sizeFraction, waterSurfaceY)
            b.submergedFraction = sub
            displaced += b.volumeCm3 * sub
        }
        totalDisplacedMl = displaced
        waterSurfaceY = DensityPhysics.waterSurfaceY(
            initialVolumeMl = initialWaterVolumeMl,
            totalDisplacedMl = displaced,
            tankCapacityMl = tankCapacityMl,
        )
    }
}
