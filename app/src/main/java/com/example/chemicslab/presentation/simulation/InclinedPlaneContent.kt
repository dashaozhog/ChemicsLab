package com.example.chemicslab.presentation.simulation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.chemicslab.domain.simulation.InclinedPlaneAction
import com.example.chemicslab.domain.simulation.InclinedPlanePhysics
import com.example.chemicslab.domain.simulation.InclinedPlaneState
import com.example.chemicslab.domain.simulation.InclinedPlaneStepper
import com.example.chemicslab.domain.simulation.LabAction
import com.example.chemicslab.domain.simulation.MotionRegime
import com.example.chemicslab.domain.simulation.PlanetGravity
import com.example.chemicslab.ui.theme.AppTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private val ColorGravity = Color(0xFFE53935)
private val ColorNormal = Color(0xFF1E88E5)
private val ColorFriction = Color(0xFFFB8C00)
private val ColorApplied = Color(0xFF43A047)
private val ColorNet = Color(0xFF8E24AA)

@Composable
internal fun InclinedPlaneContent(
    state: InclinedPlaneState,
    onAction: (LabAction) -> Unit,
    onFinishClick: () -> Unit,
) {
    val stepper = remember(state.experimentId) { InclinedPlaneStepper() }
    var frameTick by remember { mutableLongStateOf(0L) }
    var liveVelocity by remember { mutableFloatStateOf(0f) }
    var liveAccel by remember { mutableFloatStateOf(0f) }
    var liveNormal by remember { mutableFloatStateOf(0f) }
    var liveFriction by remember { mutableFloatStateOf(0f) }
    var liveNet by remember { mutableFloatStateOf(0f) }
    var liveRegimeCode by remember { mutableIntStateOf(0) }

    val latestState by rememberUpdatedState(state)

    LaunchedEffect(state.resetToken) {
        stepper.reset(posMeters = 3.0f)
        liveVelocity = 0f
        frameTick++
    }

    // 60fps zero-allocation kinematics loop
    LaunchedEffect(stepper) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = (now - lastNanos) / 1_000_000_000f
                    val cur = latestState
                    stepper.step(
                        dtSeconds = dt,
                        massKg = cur.massKg,
                        planeAngleDeg = cur.planeAngleDeg,
                        gravityMps2 = cur.planet.gravityMps2,
                        muStatic = cur.muStatic,
                        muKinetic = cur.muKinetic,
                        appliedForceN = cur.appliedForceN,
                        appliedAngleDeg = cur.appliedAngleDeg,
                        blockSizeMeters = cur.blockSizeMeters,
                        isPlaying = cur.isPlaying && !cur.isCompleted,
                    )
                    liveVelocity = stepper.velocityMps
                    liveAccel = stepper.accelerationMps2
                    liveNormal = stepper.normalForceN
                    liveFriction = stepper.frictionSignedN
                    liveNet = stepper.netForceN
                    liveRegimeCode = stepper.regimeCode
                }
                lastNanos = now
                frameTick = now
            }
        }
    }

    val liveRegime = when (liveRegimeCode) {
        2 -> MotionRegime.LIFTED_OFF
        1 -> MotionRegime.SLIDING
        else -> MotionRegime.STATIC
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(AppTheme.spacing.m),
        verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.m),
    ) {
        // Lift-off / Safety Banner
        state.safetyWarning?.let { warning ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = warning,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onError,
                    modifier = Modifier.padding(AppTheme.spacing.s),
                )
            }
        }

        // Live Telemetry HUD Card
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(AppTheme.spacing.m),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Free-Body Telemetry (${state.planet.name})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    val badgeColor = when (liveRegime) {
                        MotionRegime.STATIC -> Color(0xFF00897B)
                        MotionRegime.SLIDING -> Color(0xFFEF6C00)
                        MotionRegime.LIFTED_OFF -> MaterialTheme.colorScheme.error
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = badgeColor.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = liveRegime.badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    PlaneMetric("Accel (a)", "${String.format("%+.2f", liveAccel)} m/s²")
                    PlaneMetric("Velocity (v)", "${String.format("%+.2f", liveVelocity)} m/s")
                    PlaneMetric("Normal (N)", "${String.format("%.1f", liveNormal)} N", ColorNormal)
                    PlaneMetric("Friction (f)", "${String.format("%.1f", abs(liveFriction))} N", ColorFriction)
                }

                Text(
                    text = state.stepInstruction,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        // Visual Inclined Plane + Live Free-Body Diagram Canvas
        InclinedPlaneCanvas(
            state = state,
            stepper = stepper,
            frameTick = frameTick,
            modifier = Modifier
                .fillMaxWidth()
                .height(265.dp),
        )

        // Color-Coded Live Force Vector Value Badges
        val fg = state.massKg * state.planet.gravityMps2
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.xs),
        ) {
            ForceBadge("Fg = ${String.format("%.1f", fg)} N", ColorGravity)
            ForceBadge("N = ${String.format("%.1f", liveNormal)} N", ColorNormal)
            if (abs(liveFriction) > 0.05f) {
                val fLabel = if (liveRegime == MotionRegime.STATIC) "fs" else "fk"
                ForceBadge("$fLabel = ${String.format("%.1f", abs(liveFriction))} N", ColorFriction)
            }
            if (state.appliedForceN > 0.0) {
                ForceBadge("Fapp = ${state.appliedForceN.toInt()} N", ColorApplied)
            }
            if (state.showComponentsAndNet) {
                ForceBadge("Fnet = ${String.format("%+.1f", liveNet)} N", ColorNet)
            }
        }

        // Playback & FBD Overlay Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = { onAction(InclinedPlaneAction.TogglePlayPause) },
                enabled = !state.isCompleted,
                modifier = Modifier.weight(1f),
            ) {
                Text(if (state.isPlaying) "Pause" else "Play")
            }
            OutlinedButton(
                onClick = { onAction(InclinedPlaneAction.ResetBlock) },
                enabled = !state.isCompleted,
                modifier = Modifier.weight(1f),
            ) {
                Text("Reset Block")
            }
            FilterChip(
                selected = state.showComponentsAndNet,
                onClick = { onAction(InclinedPlaneAction.ToggleShowComponents) },
                label = { Text("mg sin/cos + Fnet") },
            )
        }

        // Planet Gravity Dropdown Selector
        var planetMenuExpanded by remember { mutableStateOf(false) }
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !state.isCompleted) { planetMenuExpanded = true },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppTheme.spacing.m, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Gravity (Planet Preset)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = state.planet.label,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Select planet gravity",
                    )
                }
            }
            DropdownMenu(
                expanded = planetMenuExpanded,
                onDismissRequest = { planetMenuExpanded = false },
            ) {
                PlanetGravity.entries.forEach { preset ->
                    DropdownMenuItem(
                        text = { Text(preset.label) },
                        onClick = {
                            onAction(InclinedPlaneAction.SelectPlanet(preset))
                            planetMenuExpanded = false
                        },
                    )
                }
            }
        }

        // All 7 Physics Sliders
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
                Text("Mass: ${String.format("%.1f", state.massKg)} kg", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = state.massKg.toFloat(),
                    onValueChange = { onAction(InclinedPlaneAction.SetMass(it.toDouble())) },
                    valueRange = 1f..50f,
                    enabled = !state.isCompleted,
                )

                Text("Block Size: ${String.format("%.2f", state.blockSizeMeters)} m", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = state.blockSizeMeters.toFloat(),
                    onValueChange = { onAction(InclinedPlaneAction.SetBlockSize(it.toDouble())) },
                    valueRange = 0.5f..2.0f,
                    enabled = !state.isCompleted,
                )

                Text("Plane Angle (θ): ${state.planeAngleDeg.toInt()}°", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = state.planeAngleDeg.toFloat(),
                    onValueChange = { onAction(InclinedPlaneAction.SetPlaneAngle(it.toDouble())) },
                    valueRange = 0f..60f,
                    enabled = !state.isCompleted,
                )

                Text("Static Friction (μs): ${String.format("%.2f", state.muStatic)}", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = state.muStatic.toFloat(),
                    onValueChange = { onAction(InclinedPlaneAction.SetMuStatic(it.toDouble())) },
                    valueRange = 0f..1f,
                    enabled = !state.isCompleted,
                )

                Text("Kinetic Friction (μk): ${String.format("%.2f", state.muKinetic)}", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = state.muKinetic.toFloat(),
                    onValueChange = { onAction(InclinedPlaneAction.SetMuKinetic(it.toDouble())) },
                    valueRange = 0f..1f,
                    enabled = !state.isCompleted,
                )

                Text("Applied Force (Fapp): ${state.appliedForceN.toInt()} N", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = state.appliedForceN.toFloat(),
                    onValueChange = { onAction(InclinedPlaneAction.SetAppliedForce(it.toDouble())) },
                    valueRange = 0f..500f,
                    enabled = !state.isCompleted,
                )

                Text("Applied Angle (φ): ${String.format("%+.0f", state.appliedAngleDeg)}° relative to ramp", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = state.appliedAngleDeg.toFloat(),
                    onValueChange = { onAction(InclinedPlaneAction.SetAppliedAngle(it.toDouble())) },
                    valueRange = -45f..60f,
                    enabled = !state.isCompleted,
                )
            }
        }

        // Record / Reset / Finish
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
        ) {
            OutlinedButton(
                onClick = { onAction(InclinedPlaneAction.RecordMeasurement) },
                enabled = !state.isCompleted,
                modifier = Modifier.weight(1f),
            ) {
                Text("Record (${state.measurements.size})")
            }
            TextButton(
                onClick = { onAction(InclinedPlaneAction.Reset) },
                modifier = Modifier.weight(1f),
            ) {
                Text("Reset")
            }
            Button(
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
private fun InclinedPlaneCanvas(
    state: InclinedPlaneState,
    stepper: InclinedPlaneStepper,
    frameTick: Long,
    modifier: Modifier = Modifier,
) {
    val densityPx = LocalDensity.current.density
    val latestState by rememberUpdatedState(state)
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }

    Canvas(
        modifier = modifier.pointerInput(stepper) {
            detectDragGestures(
                onDragStart = { stepper.isDragging = true },
                onDrag = { change, dragAmount ->
                    change.consume()
                    val cur = latestState
                    val thetaRad = (cur.planeAngleDeg * PI / 180.0).toFloat()
                    // Ramp unit vector pointing UP the ramp in screen coordinates (+x right, -y up)
                    val ux = cos(thetaRad)
                    val uy = -sin(thetaRad)
                    val rampLenPx = (size.width * 0.72f).coerceAtLeast(1f)
                    val projectedPx = dragAmount.x * ux + dragAmount.y * uy
                    val deltaMeters = (projectedPx / rampLenPx) * InclinedPlanePhysics.RAMP_LENGTH_METERS.toFloat()
                    val half = (cur.blockSizeMeters * 0.5).toFloat()
                    stepper.positionMeters = (stepper.positionMeters + deltaMeters)
                        .coerceIn(half, InclinedPlanePhysics.RAMP_LENGTH_METERS.toFloat() - half)
                    stepper.velocityMps = (deltaMeters * 15f).coerceIn(-8f, 8f)
                },
                onDragEnd = { stepper.isDragging = false },
                onDragCancel = { stepper.isDragging = false },
            )
        }
    ) {
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick

        val thetaRad = (state.planeAngleDeg * PI / 180.0).toFloat()
        val phiRad = (state.appliedAngleDeg * PI / 180.0).toFloat()

        val baseLeftX = size.width * 0.12f
        val baseY = size.height * 0.86f
        val rampLenPx = minOf(size.width * 0.74f, size.height * 0.82f)
        val pxPerMeter = rampLenPx / InclinedPlanePhysics.RAMP_LENGTH_METERS.toFloat()

        // Ramp unit vectors in screen space:
        // t = up the ramp (+x_ramp), n = perpendicular outward (+y_ramp)
        val tx = cos(thetaRad)
        val ty = -sin(thetaRad)
        val nx = -sin(thetaRad)
        val ny = -cos(thetaRad)

        val topX = baseLeftX + tx * rampLenPx
        val topY = baseY + ty * rampLenPx

        // Right-triangle ramp body
        val rampPath = Path().apply {
            moveTo(baseLeftX, baseY)
            lineTo(topX, topY)
            lineTo(topX, baseY)
            close()
        }
        drawPath(rampPath, color = Color(0x28607D8B))
        drawLine(Color(0xFF455A64), Offset(baseLeftX, baseY), Offset(topX, baseY), strokeWidth = 2.5f * densityPx)
        drawLine(Color(0xFF455A64), Offset(topX, topY), Offset(topX, baseY), strokeWidth = 2f * densityPx)
        drawLine(Color(0xFF37474F), Offset(baseLeftX, baseY), Offset(topX, topY), strokeWidth = 4f * densityPx)

        // Angle arc indicator (theta) at bottom-left corner
        if (state.planeAngleDeg > 1.0) {
            val arcRadius = 30f * densityPx
            drawArc(
                color = Color(0xFF1565C0),
                startAngle = -state.planeAngleDeg.toFloat(),
                sweepAngle = state.planeAngleDeg.toFloat(),
                useCenter = false,
                topLeft = Offset(baseLeftX - arcRadius, baseY - arcRadius),
                size = Size(arcRadius * 2f, arcRadius * 2f),
                style = Stroke(width = 2f * densityPx),
            )
        }

        // Distance tick marks (0m..10m) along slope
        for (m in 0..10) {
            val distPx = m * pxPerMeter
            val sx = baseLeftX + tx * distPx
            val sy = baseY + ty * distPx
            val tickLen = if (m % 5 == 0) 9f * densityPx else 5f * densityPx
            drawLine(
                color = Color(0xFF607D8B),
                start = Offset(sx, sy),
                end = Offset(sx - nx * tickLen, sy - ny * tickLen),
                strokeWidth = 1.5f * densityPx,
            )
        }

        // Block position & visual size scaled by blockSizeMeters
        val blockPx = (state.blockSizeMeters.toFloat() * pxPerMeter * 1.15f).coerceIn(22f * densityPx, 64f * densityPx)
        val distAlongPx = stepper.positionMeters * pxPerMeter
        val liftOffsetPx = if (stepper.regimeCode == 2) 10f * densityPx else 0f
        val cx = baseLeftX + tx * distAlongPx + nx * (blockPx * 0.5f + liftOffsetPx)
        val cy = baseY + ty * distAlongPx + ny * (blockPx * 0.5f + liftOffsetPx)
        val center = Offset(cx, cy)

        // Draw block flush on the inclined plane
        rotate(degrees = -state.planeAngleDeg.toFloat(), pivot = center) {
            drawRect(
                color = Color(0xFF5C6BC0),
                topLeft = Offset(cx - blockPx * 0.5f, cy - blockPx * 0.5f),
                size = Size(blockPx, blockPx),
            )
            drawRect(
                color = Color(0xFF283593),
                topLeft = Offset(cx - blockPx * 0.5f, cy - blockPx * 0.5f),
                size = Size(blockPx, blockPx),
                style = Stroke(width = 2f * densityPx),
            )
        }

        // ---- Live Free-Body Diagram Vectors from Block Center of Mass ----
        val fg = (state.massKg * state.planet.gravityMps2).toFloat()
        val maxRefForce = maxOf(fg, state.appliedForceN.toFloat(), 60f)
        val maxArrowLen = 78f * densityPx
        fun forceLen(newtons: Float): Float =
            ((abs(newtons) / maxRefForce) * maxArrowLen).coerceIn(14f * densityPx, maxArrowLen)

        // 1. Gravity (Fg) — straight down in world space
        drawForceVector(
            start = center,
            dx = 0f,
            dy = forceLen(fg),
            color = ColorGravity,
            strokePx = 3f * densityPx,
        )

        // Optional dashed Gravity Components (mg sinθ down ramp, mg cosθ into ramp) + Net Force
        if (state.showComponentsAndNet) {
            val fgPar = fg * sin(thetaRad)
            val fgPerp = fg * cos(thetaRad)
            if (fgPar > 0.5f) {
                val len = forceLen(fgPar)
                drawForceVector(center, -tx * len, -ty * len, ColorGravity.copy(alpha = 0.65f), 2f * densityPx, dashEffect)
            }
            if (fgPerp > 0.5f) {
                val len = forceLen(fgPerp)
                drawForceVector(center, -nx * len, -ny * len, ColorGravity.copy(alpha = 0.65f), 2f * densityPx, dashEffect)
            }
            if (abs(stepper.netForceN) > 0.5f) {
                val dir = if (stepper.netForceN > 0f) 1f else -1f
                val len = forceLen(stepper.netForceN)
                drawForceVector(center, tx * dir * len, ty * dir * len, ColorNet, 3.4f * densityPx)
            }
        }

        // 2. Normal Force (N) — perpendicular outward from ramp
        if (stepper.normalForceN > 0.5f) {
            val len = forceLen(stepper.normalForceN)
            drawForceVector(center, nx * len, ny * len, ColorNormal, 3f * densityPx)
        }

        // 3. Friction (fs / fk) — parallel to ramp (hidden when 0)
        if (abs(stepper.frictionSignedN) > 0.5f) {
            val dir = if (stepper.frictionSignedN > 0f) 1f else -1f
            val len = forceLen(stepper.frictionSignedN)
            drawForceVector(center, tx * dir * len, ty * dir * len, ColorFriction, 3f * densityPx)
        }

        // 4. Applied Force (Fapp) — at angle phi relative to ramp surface (hidden when 0)
        if (state.appliedForceN > 0.5) {
            val totalAngle = thetaRad + phiRad
            val len = forceLen(state.appliedForceN.toFloat())
            drawForceVector(center, cos(totalAngle) * len, -sin(totalAngle) * len, ColorApplied, 3f * densityPx)
        }

        // Center of mass dot
        drawCircle(color = Color.White, radius = 3.5f * densityPx, center = center)
    }
}

private fun DrawScope.drawForceVector(
    start: Offset,
    dx: Float,
    dy: Float,
    color: Color,
    strokePx: Float,
    pathEffect: PathEffect? = null,
) {
    val end = Offset(start.x + dx, start.y + dy)
    drawLine(color = color, start = start, end = end, strokeWidth = strokePx, pathEffect = pathEffect)
    val angle = atan2(dy, dx)
    val headLen = strokePx * 3.4f
    val spread = 0.48f
    val left = Offset(end.x - headLen * cos(angle - spread), end.y - headLen * sin(angle - spread))
    val right = Offset(end.x - headLen * cos(angle + spread), end.y - headLen * sin(angle + spread))
    drawLine(color = color, start = end, end = left, strokeWidth = strokePx)
    drawLine(color = color, start = end, end = right, strokeWidth = strokePx)
}

@Composable
private fun ForceBadge(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.14f),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun PlaneMetric(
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
