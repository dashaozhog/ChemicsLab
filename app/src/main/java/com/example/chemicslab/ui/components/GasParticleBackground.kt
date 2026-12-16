package com.example.chemicslab.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Mutable gas particle mutated in place every frame to avoid GC allocations in the 60fps loop.
 */
class GasParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val baseRadiusPx: Float,
    val baseAlpha: Float,
    val colorIndex: Int,
    var energyBoost: Float = 0f,
)

/**
 * Self-contained 2D ideal-gas simulation state with zero-allocation per-frame physics updates.
 */
class GasSimulationState(
    val particleCount: Int = 42,
    private val density: Float,
    private val random: Random = Random.Default,
) {
    val particles: Array<GasParticle> = Array(particleCount) {
        val radiusDp = 3f + random.nextFloat() * 5f // 3dp..8dp
        val alpha = 0.20f + random.nextFloat() * 0.40f // 0.2f..0.6f
        val angle = random.nextFloat() * (2f * PI.toFloat())
        val speedPx = (24f + random.nextFloat() * 30f) * density
        GasParticle(
            x = 0f,
            y = 0f,
            vx = cos(angle) * speedPx,
            vy = sin(angle) * speedPx,
            baseRadiusPx = radiusDp * density,
            baseAlpha = alpha,
            colorIndex = it % 3,
        )
    }

    var widthPx: Float = 0f
        private set
    var heightPx: Float = 0f
        private set
    private var initialized: Boolean = false

    // Updated from SensorEventListener; read each frame without allocations.
    @Volatile
    var tiltAccelXPx: Float = 0f

    @Volatile
    var tiltAccelYPx: Float = 0f

    val bondDistancePx: Float = 60f * density
    private val bondDistanceSq: Float = bondDistancePx * bondDistancePx
    private val burstRadiusPx: Float = 150f * density
    private val burstRadiusSq: Float = burstRadiusPx * burstRadiusPx
    private val maxBurstImpulsePx: Float = 420f * density
    private val baselineSpeedPx: Float = 56f * density
    private val maxSpeedPx: Float = 540f * density
    private val tiltSensitivityPx: Float = 28f * density

    fun updateBounds(width: Float, height: Float) {
        if (width <= 0f || height <= 0f) return
        widthPx = width
        heightPx = height
        if (!initialized) {
            for (i in 0 until particleCount) {
                val p = particles[i]
                val r = p.baseRadiusPx
                val usableW = (width - 2f * r).coerceAtLeast(1f)
                val usableH = (height - 2f * r).coerceAtLeast(1f)
                p.x = r + random.nextFloat() * usableW
                p.y = r + random.nextFloat() * usableH
            }
            initialized = true
        } else {
            for (i in 0 until particleCount) {
                val p = particles[i]
                val r = p.baseRadiusPx
                p.x = p.x.coerceIn(r, (width - r).coerceAtLeast(r))
                p.y = p.y.coerceIn(r, (height - r).coerceAtLeast(r))
            }
        }
    }

    /**
     * Maps Android gravity/accelerometer values (m/s^2) to subtle 2D screen acceleration.
     * In portrait orientation, tilting right yields negative sensor X, so X is negated.
     */
    fun updateTilt(sensorX: Float, sensorY: Float) {
        tiltAccelXPx = (-sensorX).coerceIn(-9.81f, 9.81f) * tiltSensitivityPx
        tiltAccelYPx = sensorY.coerceIn(-9.81f, 9.81f) * tiltSensitivityPx
    }

    /**
     * Applies a radial repulsion impulse ("thermal burst") to particles within 150dp of the tap.
     */
    fun applyThermalBurst(tapX: Float, tapY: Float) {
        if (!initialized) return
        for (i in 0 until particleCount) {
            val p = particles[i]
            val dx = p.x - tapX
            val dy = p.y - tapY
            val distSq = dx * dx + dy * dy
            if (distSq < burstRadiusSq) {
                val dist = sqrt(distSq)
                val falloff = 1f - (dist / burstRadiusPx)
                val impulse = maxBurstImpulsePx * (0.25f + 0.75f * falloff)
                if (dist > 0.001f) {
                    p.vx += (dx / dist) * impulse
                    p.vy += (dy / dist) * impulse
                } else {
                    val angle = random.nextFloat() * (2f * PI.toFloat())
                    p.vx += cos(angle) * impulse
                    p.vy += sin(angle) * impulse
                }
                p.energyBoost = 1f
            }
        }
    }

    /**
     * Advances the simulation by [deltaTimeSeconds] in place (zero heap allocations).
     */
    fun step(deltaTimeSeconds: Float) {
        if (!initialized || deltaTimeSeconds <= 0f) return
        val dt = deltaTimeSeconds.coerceAtMost(0.05f)
        val ax = tiltAccelXPx
        val ay = tiltAccelYPx
        val dampingFactor = 0.985f.pow(dt * 60f)
        val energyDecay = dt / 0.30f // 300ms visual kinetic energy highlight
        val w = widthPx
        val h = heightPx

        for (i in 0 until particleCount) {
            val p = particles[i]

            // Apply subtle tilt gravity
            p.vx += ax * dt
            p.vy += ay * dt

            // Clamp speed and damp back toward calm baseline drift
            val speed = hypot(p.vx, p.vy)
            if (speed > maxSpeedPx && speed > 0f) {
                val scale = maxSpeedPx / speed
                p.vx *= scale
                p.vy *= scale
            } else if (speed > baselineSpeedPx) {
                p.vx *= dampingFactor
                p.vy *= dampingFactor
            }

            // Integrate position
            p.x += p.vx * dt
            p.y += p.vy * dt

            // Boundary collisions with strict clamping
            val r = p.baseRadiusPx
            val maxX = (w - r).coerceAtLeast(r)
            val maxY = (h - r).coerceAtLeast(r)

            if (p.x < r) {
                p.x = r
                p.vx = -p.vx
            } else if (p.x > maxX) {
                p.x = maxX
                p.vx = -p.vx
            }

            if (p.y < r) {
                p.y = r
                p.vy = -p.vy
            } else if (p.y > maxY) {
                p.y = maxY
                p.vy = -p.vy
            }

            // Decay tap energy glow
            if (p.energyBoost > 0f) {
                p.energyBoost = (p.energyBoost - energyDecay).coerceAtLeast(0f)
            }
        }
    }

    fun bondDistanceSquared(): Float = bondDistanceSq
}

/**
 * Interactive 2D ideal-gas particle background reacting to taps and device tilt.
 * Place behind foreground UI inside a Box so buttons/cards retain normal touch handling.
 */
@Composable
fun GasParticleBackground(
    modifier: Modifier = Modifier,
    particleCount: Int = 42,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.secondary,
    tertiaryColor: Color = MaterialTheme.colorScheme.tertiary,
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val lifecycleOwner = LocalLifecycleOwner.current

    val animationScale = remember(context) { readAnimatorDurationScale(context) }
    val simulation = remember(particleCount, density) {
        GasSimulationState(particleCount = particleCount, density = density)
    }

    var frameTick by remember { mutableLongStateOf(0L) }

    // Lifecycle-aware tilt sensor (Gravity with Accelerometer fallback; safe if missing)
    DisposableEffect(lifecycleOwner, simulation, animationScale) {
        if (animationScale <= 0f) {
            return@DisposableEffect onDispose { }
        }
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val tiltSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (sensorManager == null || tiltSensor == null) {
            return@DisposableEffect onDispose { }
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.values.size >= 2) {
                    simulation.updateTilt(event.values[0], event.values[1])
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    sensorManager.registerListener(listener, tiltSensor, SensorManager.SENSOR_DELAY_GAME)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    sensorManager.unregisterListener(listener)
                    simulation.updateTilt(0f, 0f)
                }
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            sensorManager.registerListener(listener, tiltSensor, SensorManager.SENSOR_DELAY_GAME)
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sensorManager.unregisterListener(listener)
        }
    }

    // 60fps frame-rate-independent simulation loop
    LaunchedEffect(simulation, animationScale) {
        if (animationScale <= 0f) return@LaunchedEffect
        var lastFrameNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos != 0L) {
                    val rawDt = (frameNanos - lastFrameNanos) / 1_000_000_000f
                    simulation.step(rawDt * animationScale.coerceAtMost(1f))
                }
                lastFrameNanos = frameNanos
                frameTick = frameNanos
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                simulation.updateBounds(size.width.toFloat(), size.height.toFloat())
                frameTick++
            }
            .pointerInput(simulation, animationScale) {
                if (animationScale > 0f) {
                    detectTapGestures { offset ->
                        simulation.applyThermalBurst(offset.x, offset.y)
                    }
                }
            }
    ) {
        // Read tick to trigger redraw on each animation frame
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick

        val particles = simulation.particles
        val count = simulation.particleCount
        val bondDistPx = simulation.bondDistancePx
        val bondDistSq = simulation.bondDistanceSquared()
        val bondStrokeWidth = 1f * density

        // Faint molecular proximity bonds (< 60dp)
        for (i in 0 until count) {
            val a = particles[i]
            for (j in i + 1 until count) {
                val b = particles[j]
                val dx = a.x - b.x
                val dy = a.y - b.y
                val distSq = dx * dx + dy * dy
                if (distSq < bondDistSq) {
                    val dist = sqrt(distSq)
                    val proximity = 1f - (dist / bondDistPx)
                    val lineAlpha = proximity * 0.18f
                    drawLine(
                        color = primaryColor.copy(alpha = lineAlpha),
                        start = Offset(a.x, a.y),
                        end = Offset(b.x, b.y),
                        strokeWidth = bondStrokeWidth,
                    )
                }
            }
        }

        // Particles with soft glowing halo + core
        for (i in 0 until count) {
            val p = particles[i]
            val baseColor = when (p.colorIndex) {
                0 -> primaryColor
                1 -> secondaryColor
                else -> tertiaryColor
            }
            val boost = p.energyBoost
            val radius = p.baseRadiusPx * (1f + 0.45f * boost)
            val coreAlpha = (p.baseAlpha + 0.35f * boost).coerceAtMost(0.95f)
            val haloAlpha = (coreAlpha * 0.30f).coerceAtMost(0.45f)
            val center = Offset(p.x, p.y)

            drawCircle(
                color = baseColor.copy(alpha = haloAlpha),
                radius = radius * 1.9f,
                center = center,
            )
            drawCircle(
                color = baseColor.copy(alpha = coreAlpha),
                radius = radius,
                center = center,
            )
        }
    }
}

private fun readAnimatorDurationScale(context: Context): Float = try {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    )
} catch (_: Throwable) {
    1f
}
