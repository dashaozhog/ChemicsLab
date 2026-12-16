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
import com.example.chemicslab.domain.simulation.BallisticsAction
import com.example.chemicslab.domain.simulation.BallisticsState
import com.example.chemicslab.domain.simulation.LabAction
import com.example.chemicslab.ui.theme.AppTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
internal fun BallisticsContent(
    state: BallisticsState,
    onAction: (LabAction) -> Unit,
    onFinishClick: () -> Unit,
) {
    val shotProgress = remember { Animatable(0f) }

    LaunchedEffect(state.shotCount) {
        if (state.lastShot != null) {
            shotProgress.snapTo(0f)
            shotProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 900, easing = LinearEasing),
            )
        } else {
            shotProgress.snapTo(0f)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(AppTheme.spacing.m),
        verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.m),
    ) {
        // Objective & Wind Status Card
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
                        text = "Target Bunker: ${state.targetDistanceMeters.toInt()} m (±${state.targetToleranceMeters.toInt()} m)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    val windLabel = when {
                        state.windMps < 0 -> "← ${abs(state.windMps).toInt()} m/s Headwind"
                        state.windMps > 0 -> "→ ${state.windMps.toInt()} m/s Tailwind"
                        else -> "Calm (0 m/s)"
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = windLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                Text(
                    text = state.stepInstruction,
                    style = MaterialTheme.typography.bodySmall,
                )
                if (state.hasHitTargetInWind) {
                    Text(
                        text = "✓ Bunker hit within ±15 m under ≥ 20 m/s wind!",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Exterior Ballistics Trajectory Canvas (Vacuum Ghost vs. Real Atmospheric Drag)
        BallisticsTrajectoryCanvas(
            state = state,
            progress = shotProgress.value,
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp),
        )

        // Legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            Text(
                text = "┄┄ Vacuum (no drag)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "━━ Atmospheric (drag)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "■ Bunker (${state.targetDistanceMeters.toInt()} m)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        // Live Telemetry
        val shot = state.lastShot
        val err = state.lastMissErrorMeters
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            BallisticsMetric(
                label = "Real Range",
                value = shot?.let { "${it.realRangeMeters.roundToInt()} m" } ?: "—",
            )
            BallisticsMetric(
                label = "Vacuum Range",
                value = shot?.let { "${it.vacuumRangeMeters.roundToInt()} m" } ?: "—",
            )
            BallisticsMetric(
                label = "Error (Δx)",
                value = err?.let { "${String.format("%+.1f", it)} m" } ?: "—",
                valueColor = when {
                    err == null -> MaterialTheme.colorScheme.onSurface
                    abs(err) <= state.targetToleranceMeters -> Color(0xFF2E7D32)
                    else -> MaterialTheme.colorScheme.error
                },
            )
            BallisticsMetric(
                label = "Impact ∠",
                value = shot?.let { "${it.impactAngleDeg.roundToInt()}°" } ?: "—",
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
                    text = "Elevation Angle: ${String.format("%.1f", state.elevationDeg)}°",
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = state.elevationDeg.toFloat(),
                    onValueChange = { onAction(BallisticsAction.SetElevation(it.toDouble())) },
                    valueRange = 10f..85f,
                    enabled = !state.isCompleted,
                )

                Text(
                    text = "Muzzle / Burnout Velocity: ${state.muzzleVelocityMps.toInt()} m/s",
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = state.muzzleVelocityMps.toFloat(),
                    onValueChange = { onAction(BallisticsAction.SetMuzzleVelocity(it.toDouble())) },
                    valueRange = 100f..800f,
                    enabled = !state.isCompleted,
                )

                Text(
                    text = "Projectile Mass: ${state.massKg.toInt()} kg",
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = state.massKg.toFloat(),
                    onValueChange = { onAction(BallisticsAction.SetMass(it.toDouble())) },
                    valueRange = 5f..100f,
                    enabled = !state.isCompleted,
                )

                Text(
                    text = "Drag Coefficient (Cd): ${String.format("%.2f", state.dragCoefficient)}",
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = state.dragCoefficient.toFloat(),
                    onValueChange = { onAction(BallisticsAction.SetDragCoefficient(it.toDouble())) },
                    valueRange = 0.10f..1.00f,
                    enabled = !state.isCompleted,
                )

                Text(
                    text = "Wind Speed: ${String.format("%+.0f", state.windMps)} m/s (${if (state.windMps < 0) "Headwind" else if (state.windMps > 0) "Tailwind" else "Calm"})",
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = state.windMps.toFloat(),
                    onValueChange = { onAction(BallisticsAction.SetWind(it.toDouble())) },
                    valueRange = -30f..30f,
                    enabled = !state.isCompleted,
                )
            }
        }

        // Fire / Reset / Finish
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
        ) {
            Button(
                onClick = { onAction(BallisticsAction.Fire) },
                enabled = !state.isCompleted,
                modifier = Modifier.weight(1.4f),
            ) {
                Text("Fire (${state.shotCount})")
            }
            OutlinedButton(
                onClick = { onAction(BallisticsAction.Reset) },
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
private fun BallisticsTrajectoryCanvas(
    state: BallisticsState,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val realColor = MaterialTheme.colorScheme.primary
    val vacuumColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    val bunkerColor = MaterialTheme.colorScheme.error
    val densityPx = LocalDensity.current.density

    val dashEffect = remember {
        PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
    }

    Canvas(modifier = modifier) {
        val padLeft = 24f * densityPx
        val padRight = 18f * densityPx
        val padTop = 18f * densityPx
        val groundY = size.height - 26f * densityPx
        val plotW = (size.width - padLeft - padRight).coerceAtLeast(1f)
        val plotH = (groundY - padTop).coerceAtLeast(1f)

        val shot = state.lastShot
        val maxX = max(
            state.targetDistanceMeters * 1.25,
            max(shot?.vacuumRangeMeters ?: 0.0, shot?.realRangeMeters ?: 0.0) * 1.08,
        ).coerceAtLeast(1000.0)

        val maxY = max(
            maxX * 0.35,
            (shot?.vacuumPoints?.maxOfOrNull { it.yMeters } ?: 0.0) * 1.15,
        ).coerceAtLeast(400.0)

        fun toScreen(xm: Double, ym: Double): Offset = Offset(
            x = padLeft + ((xm / maxX).toFloat() * plotW),
            y = groundY - ((ym / maxY).toFloat() * plotH),
        )

        // Sky backdrop
        drawRoundRect(
            color = Color(0x12607D8B),
            topLeft = Offset(0f, 0f),
            size = Size(size.width, groundY),
            cornerRadius = CornerRadius(10f * densityPx, 10f * densityPx),
        )

        // Ground strip
        drawRect(
            color = Color(0x334E6E58),
            topLeft = Offset(0f, groundY),
            size = Size(size.width, size.height - groundY),
        )
        drawLine(
            color = Color(0xFF5D6D63),
            start = Offset(0f, groundY),
            end = Offset(size.width, groundY),
            strokeWidth = 2.5f * densityPx,
        )

        // Target Bunker at targetDistanceMeters
        val bunkerPos = toScreen(state.targetDistanceMeters, 0.0)
        val bunkerW = 20f * densityPx
        val bunkerH = 12f * densityPx
        drawRoundRect(
            color = bunkerColor,
            topLeft = Offset(bunkerPos.x - bunkerW * 0.5f, groundY - bunkerH),
            size = Size(bunkerW, bunkerH),
            cornerRadius = CornerRadius(4f * densityPx, 4f * densityPx),
        )
        // Subtle ±15m target zone indicator
        drawLine(
            color = Color(0xAA2E7D32),
            start = Offset(bunkerPos.x - bunkerW * 0.7f, groundY),
            end = Offset(bunkerPos.x + bunkerW * 0.7f, groundY),
            strokeWidth = 4f * densityPx,
        )

        // Launcher rail angled at elevationDeg
        val rad = (state.elevationDeg * PI / 180.0).toFloat()
        val barrelLen = 24f * densityPx
        val origin = toScreen(0.0, 0.0)
        val muzzleTip = Offset(
            x = origin.x + cos(rad) * barrelLen,
            y = origin.y - sin(rad) * barrelLen,
        )
        drawCircle(color = Color(0xFF455A64), radius = 6f * densityPx, center = origin)
        drawLine(
            color = Color(0xFF37474F),
            start = origin,
            end = muzzleTip,
            strokeWidth = 4.5f * densityPx,
        )

        if (shot != null && shot.vacuumPoints.size >= 2 && shot.realPoints.size >= 2) {
            // 1. Vacuum ghost parabola (dotted line)
            val vacPath = Path()
            val vacFirst = toScreen(shot.vacuumPoints[0].xMeters, shot.vacuumPoints[0].yMeters)
            vacPath.moveTo(vacFirst.x, vacFirst.y)
            for (i in 1 until shot.vacuumPoints.size) {
                val pt = toScreen(shot.vacuumPoints[i].xMeters, shot.vacuumPoints[i].yMeters)
                vacPath.lineTo(pt.x, pt.y)
            }
            drawPath(
                path = vacPath,
                color = vacuumColor,
                style = Stroke(width = 2.2f * densityPx, pathEffect = dashEffect),
            )

            // 2. Real atmospheric trajectory (animated solid line)
            val realPts = shot.realPoints
            val visibleLastIdx = ((realPts.lastIndex) * progress).roundToInt().coerceIn(0, realPts.lastIndex)
            val realPath = Path()
            val realFirst = toScreen(realPts[0].xMeters, realPts[0].yMeters)
            realPath.moveTo(realFirst.x, realFirst.y)
            for (i in 1..visibleLastIdx) {
                val pt = toScreen(realPts[i].xMeters, realPts[i].yMeters)
                realPath.lineTo(pt.x, pt.y)
            }
            drawPath(
                path = realPath,
                color = realColor,
                style = Stroke(width = 3.2f * densityPx),
            )

            // Active projectile head / impact burst
            val headPt = toScreen(realPts[visibleLastIdx].xMeters, realPts[visibleLastIdx].yMeters)
            val isHit = state.lastMissErrorMeters?.let { abs(it) <= state.targetToleranceMeters } == true
            if (progress >= 0.99f) {
                drawCircle(
                    color = if (isHit) Color(0x664CAF50) else Color(0x66FF7043),
                    radius = 12f * densityPx,
                    center = headPt,
                )
            }
            drawCircle(
                color = if (isHit && progress >= 0.99f) Color(0xFF2E7D32) else realColor,
                radius = 4.5f * densityPx,
                center = headPt,
            )
        }
    }
}

@Composable
private fun BallisticsMetric(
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
