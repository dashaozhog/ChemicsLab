package com.example.chemicslab.presentation.simulation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.chemicslab.domain.simulation.InterceptOutcome
import com.example.chemicslab.domain.simulation.InterceptPoint
import com.example.chemicslab.domain.simulation.LabAction
import com.example.chemicslab.domain.simulation.MissileInterceptAction
import com.example.chemicslab.domain.simulation.MissileInterceptPhysics
import com.example.chemicslab.domain.simulation.MissileInterceptState
import com.example.chemicslab.ui.theme.AppTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
internal fun MissileInterceptContent(
    state: MissileInterceptState,
    onAction: (LabAction) -> Unit,
    onFinishClick: () -> Unit,
) {
    val simProgress = remember { Animatable(0f) }

    LaunchedEffect(state.launchCount) {
        if (state.lastResult != null) {
            simProgress.snapTo(0f)
            simProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1100, easing = LinearEasing),
            )
        } else {
            simProgress.snapTo(0f)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(AppTheme.spacing.m),
        verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.m),
    ) {
        // Safety / Failure Reason Banner
        state.safetyWarning?.let { warning ->
            val outcome = state.lastResult?.outcome
            val isFailure = outcome == InterceptOutcome.TOO_LOW ||
                outcome == InterceptOutcome.LOCK_LOST ||
                outcome == InterceptOutcome.MISSED
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isFailure) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = warning,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isFailure) {
                        MaterialTheme.colorScheme.onError
                    } else {
                        MaterialTheme.colorScheme.onErrorContainer
                    },
                    modifier = Modifier.padding(AppTheme.spacing.s),
                )
            }
        }

        // Objective & Guidance Formula Header
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(AppTheme.spacing.m),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "PN Guidance: a_c = N · V_c · λ̇",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    val badgeText = when (state.lastResult?.outcome) {
                        InterceptOutcome.SUCCESS -> "✓ KINETIC HIT"
                        InterceptOutcome.LOCK_LOST -> "LOCK LOST (±45°)"
                        InterceptOutcome.TOO_LOW -> "FAILED: TOO LOW"
                        InterceptOutcome.MISSED -> "MISSED"
                        null -> "Goal: <2m @ >10km"
                    }
                    val badgeColor = when (state.lastResult?.outcome) {
                        InterceptOutcome.SUCCESS -> Color(0xFF2E7D32)
                        InterceptOutcome.LOCK_LOST, InterceptOutcome.TOO_LOW, InterceptOutcome.MISSED ->
                            MaterialTheme.colorScheme.error
                        null -> MaterialTheme.colorScheme.onSecondaryContainer
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = badgeColor.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                Text(
                    text = state.stepInstruction,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        // Dual-Trajectory Radar Kinematics Canvas
        MissileInterceptCanvas(
            state = state,
            progress = simProgress.value,
            modifier = Modifier
                .fillMaxWidth()
                .height(245.dp),
        )

        // Legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            Text("━━ Incoming Target", style = MaterialTheme.typography.labelSmall, color = Color(0xFFEF5350))
            Text("━━ Interceptor (PN)", style = MaterialTheme.typography.labelSmall, color = Color(0xFF26C6DA))
            Text("┄┄ 10 km Safe Floor", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFFB74D))
        }

        // Live Telemetry Row
        val res = state.lastResult
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            InterceptMetric(
                label = "Miss Dist",
                value = res?.let { "${String.format("%.2f", it.minMissDistanceMeters)} m" } ?: "—",
                valueColor = when {
                    res == null -> MaterialTheme.colorScheme.onSurface
                    res.isKineticHit -> Color(0xFF2E7D32)
                    else -> MaterialTheme.colorScheme.error
                },
            )
            InterceptMetric(
                label = "Intercept Alt",
                value = res?.let { "${String.format("%.1f", it.interceptAltitudeMeters / 1000.0)} km" } ?: "—",
                valueColor = when {
                    res == null -> MaterialTheme.colorScheme.onSurface
                    res.isSafeAltitude -> Color(0xFF2E7D32)
                    else -> MaterialTheme.colorScheme.error
                },
            )
            InterceptMetric(
                label = "Peak Vc",
                value = res?.let { "${it.peakClosingVelocityMps.roundToInt()} m/s" } ?: "—",
            )
            InterceptMetric(
                label = "Time",
                value = res?.let { "${String.format("%.1f", it.interceptTimeSec)} s" } ?: "—",
            )
        }

        // Controls Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            ),
        ) {
            Column(
                modifier = Modifier.padding(AppTheme.spacing.m),
                verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.xs),
            ) {
                Text(
                    text = "Radar Lock-On Launch Delay: ${String.format("%.1f", state.lockOnTimeSec)} s",
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = state.lockOnTimeSec.toFloat(),
                    onValueChange = { onAction(MissileInterceptAction.SetLockOnTime(it.toDouble())) },
                    valueRange = 0f..20f,
                    enabled = !state.isCompleted,
                )

                Text(
                    text = "Interceptor Launch Angle: ${state.launchAngleDeg.toInt()}°",
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = state.launchAngleDeg.toFloat(),
                    onValueChange = { onAction(MissileInterceptAction.SetLaunchAngle(it.toDouble())) },
                    valueRange = 15f..85f,
                    enabled = !state.isCompleted,
                )

                Text(
                    text = "Constant Acceleration Boost: ${state.boostAccelMps2.toInt()} m/s² (${String.format("%.1f", state.boostAccelMps2 / 9.81)} g)",
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = state.boostAccelMps2.toFloat(),
                    onValueChange = { onAction(MissileInterceptAction.SetBoostAccel(it.toDouble())) },
                    valueRange = 40f..160f,
                    enabled = !state.isCompleted,
                )

                Text(
                    text = "Proportional Navigation Gain (N): ${String.format("%.1f", state.pnGainN)}",
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = state.pnGainN.toFloat(),
                    onValueChange = { onAction(MissileInterceptAction.SetPnGain(it.toDouble())) },
                    valueRange = 2f..5f,
                    enabled = !state.isCompleted,
                )
            }
        }

        // Launch / Reset / Finish
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
        ) {
            Button(
                onClick = { onAction(MissileInterceptAction.Launch) },
                enabled = !state.isCompleted,
                modifier = Modifier.weight(1.4f),
            ) {
                Text("Launch (${state.launchCount})")
            }
            OutlinedButton(
                onClick = { onAction(MissileInterceptAction.Reset) },
                modifier = Modifier.weight(1f),
            ) {
                Text("Reset")
            }
            TextButton(
                onClick = onFinishClick,
                enabled = !state.isCompleted,
                modifier = Modifier.weight(1f),
            ) {
                Text("Finish")
            }
        }
    }
}

@Composable
private fun MissileInterceptCanvas(
    state: MissileInterceptState,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val densityPx = LocalDensity.current.density
    val safeDash = remember { PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f) }
    val losDash = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f) }

    Canvas(modifier = modifier) {
        val padLeft = 20f * densityPx
        val padRight = 18f * densityPx
        val padTop = 16f * densityPx
        val groundY = size.height - 20f * densityPx
        val plotW = (size.width - padLeft - padRight).coerceAtLeast(1f)
        val plotH = (groundY - padTop).coerceAtLeast(1f)

        val maxX = MissileInterceptPhysics.TARGET_START_X_M * 1.06
        val maxY = MissileInterceptPhysics.TARGET_START_Y_M * 1.15

        fun toScreen(xm: Double, ym: Double): Offset = Offset(
            x = padLeft + ((xm / maxX).toFloat() * plotW),
            y = groundY - ((ym / maxY).toFloat() * plotH),
        )

        // Radar scope dark backdrop
        drawRoundRect(
            color = Color(0xFF0D1B24),
            topLeft = Offset.Zero,
            size = Size(size.width, size.height),
            cornerRadius = CornerRadius(12f * densityPx, 12f * densityPx),
        )

        // Subtle radar grid lines
        for (i in 1..3) {
            val gy = groundY - (i / 4f) * plotH
            drawLine(Color(0x224FC3F7), Offset(padLeft, gy), Offset(size.width - padRight, gy), strokeWidth = 1f)
        }

        // Ground line
        drawLine(Color(0xFF455A64), Offset(0f, groundY), Offset(size.width, groundY), strokeWidth = 2f * densityPx)

        // 10 km Minimum Safe Altitude dashed line
        val safeAltY = toScreen(0.0, MissileInterceptPhysics.MIN_SAFE_ALTITUDE_METERS).y
        drawLine(
            color = Color(0xBBFFB74D),
            start = Offset(padLeft, safeAltY),
            end = Offset(size.width - padRight, safeAltY),
            strokeWidth = 1.8f * densityPx,
            pathEffect = safeDash,
        )

        // Defended Base & Launcher Rail at (0, 0)
        val origin = toScreen(0.0, 0.0)
        val rad = (state.launchAngleDeg * PI / 180.0).toFloat()
        val railLen = 20f * densityPx
        drawCircle(color = Color(0xFF26C6DA), radius = 5.5f * densityPx, center = origin)
        drawLine(
            color = Color(0xFF80DEEA),
            start = origin,
            end = Offset(origin.x + cos(rad) * railLen, origin.y - sin(rad) * railLen),
            strokeWidth = 3f * densityPx,
        )

        val res = state.lastResult
        if (res != null && res.targetPoints.size >= 2) {
            val maxT = res.targetPoints.last().timeSec.coerceAtLeast(0.1)
            val currentT = maxT * progress

            // 1. Incoming ballistic target trail (red)
            val tPts = res.targetPoints
            val tPath = Path()
            val t0 = toScreen(tPts[0].xMeters, tPts[0].yMeters)
            tPath.moveTo(t0.x, t0.y)
            var tHead: InterceptPoint = tPts[0]
            for (i in 1 until tPts.size) {
                val p = tPts[i]
                if (p.timeSec > currentT && i > 1) break
                val pos = toScreen(p.xMeters, p.yMeters)
                tPath.lineTo(pos.x, pos.y)
                tHead = p
            }
            drawPath(tPath, color = Color(0xFFEF5350), style = Stroke(width = 2.6f * densityPx))
            val tHeadScreen = toScreen(tHead.xMeters, tHead.yMeters)
            drawCircle(Color(0xFFFF5252), radius = 4f * densityPx, center = tHeadScreen)

            // 2. Defending interceptor trail (cyan)
            val iPts = res.interceptorPoints
            if (iPts.size >= 2 && currentT >= iPts.first().timeSec) {
                val iPath = Path()
                val i0 = toScreen(iPts[0].xMeters, iPts[0].yMeters)
                iPath.moveTo(i0.x, i0.y)
                var iHead: InterceptPoint = iPts[0]
                for (i in 1 until iPts.size) {
                    val p = iPts[i]
                    if (p.timeSec > currentT && i > 1) break
                    val pos = toScreen(p.xMeters, p.yMeters)
                    iPath.lineTo(pos.x, pos.y)
                    iHead = p
                }
                drawPath(iPath, color = Color(0xFF26C6DA), style = Stroke(width = 2.8f * densityPx))
                val iHeadScreen = toScreen(iHead.xMeters, iHead.yMeters)
                drawCircle(Color(0xFF80DEEA), radius = 4f * densityPx, center = iHeadScreen)

                // Live Line-of-Sight (LOS) radar lock line during flight
                if (progress < 0.99f) {
                    drawLine(
                        color = Color(0x88FFCA28),
                        start = iHeadScreen,
                        end = tHeadScreen,
                        strokeWidth = 1.4f * densityPx,
                        pathEffect = losDash,
                    )
                }
            }

            // 3. Intercept kinetic burst at completion
            if (progress >= 0.99f) {
                val hitCenter = toScreen(res.interceptXMeters, res.interceptAltitudeMeters)
                val burstColor = when {
                    res.isMissionSuccess -> Color(0xFF66BB6A)
                    res.isKineticHit -> Color(0xFFFFA726)
                    else -> Color(0xFFEF5350)
                }
                drawCircle(burstColor.copy(alpha = 0.35f), radius = 15f * densityPx, center = hitCenter)
                drawCircle(burstColor, radius = 6f * densityPx, center = hitCenter)
            }
        }
    }
}

@Composable
private fun InterceptMetric(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall)
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = valueColor,
        )
    }
}
