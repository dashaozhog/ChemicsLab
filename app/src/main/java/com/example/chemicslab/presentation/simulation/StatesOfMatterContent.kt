package com.example.chemicslab.presentation.simulation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.chemicslab.domain.simulation.LabAction
import com.example.chemicslab.domain.simulation.MatterPhase
import com.example.chemicslab.domain.simulation.StatesOfMatterAction
import com.example.chemicslab.domain.simulation.StatesOfMatterParticleStepper
import com.example.chemicslab.domain.simulation.StatesOfMatterState
import com.example.chemicslab.ui.theme.AppTheme
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
internal fun StatesOfMatterContent(
    state: StatesOfMatterState,
    onAction: (LabAction) -> Unit,
    onFinishClick: () -> Unit,
) {
    val stepper = remember(state.experimentId) { StatesOfMatterParticleStepper(moleculeCount = 72) }
    var frameTick by remember { mutableLongStateOf(0L) }
    val latestState by rememberUpdatedState(state)

    // Reset particle positions cleanly when user resets after a blowout
    LaunchedEffect(state.isLidBlownOff, state.temperatureC, state.volumeFraction) {
        if (!state.isLidBlownOff && stepper.animatedLidY < -0.05f) {
            stepper.reset()
        }
    }

    // 60fps frame-rate-independent molecular kinematics loop (zero allocations per frame)
    LaunchedEffect(stepper) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = (now - lastNanos) / 1_000_000_000f
                    val cur = latestState
                    stepper.step(
                        deltaTimeSeconds = dt,
                        tempC = cur.temperatureC,
                        volumeFraction = cur.volumeFraction,
                        phase = cur.phase,
                        isLidBlownOff = cur.isLidBlownOff,
                    )
                }
                lastNanos = now
                frameTick = now
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(AppTheme.spacing.m),
        verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.m),
    ) {
        // Safety / Overload Banner
        state.safetyWarning?.let { warning ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (state.isLidBlownOff || state.pressureAtm >= 8.0) {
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
                    color = if (state.isLidBlownOff || state.pressureAtm >= 8.0) {
                        MaterialTheme.colorScheme.onError
                    } else {
                        MaterialTheme.colorScheme.onErrorContainer
                    },
                    modifier = Modifier.padding(AppTheme.spacing.s),
                )
            }
        }

        // Live Telemetry HUD Card (Temperature + Phase Badge + Color-Coded Pressure)
        TelemetryHudCard(state = state)

        // Interactive Molecular Chamber with Draggable Lid
        StatesOfMatterChamberCanvas(
            state = state,
            stepper = stepper,
            frameTick = frameTick,
            onVolumeDrag = { newVol -> onAction(StatesOfMatterAction.SetVolumeFraction(newVol)) },
            modifier = Modifier
                .fillMaxWidth()
                .height(275.dp),
        )

        // Prominent Reset CTA on Lid Blowout
        if (state.isLidBlownOff) {
            Button(
                onClick = { onAction(StatesOfMatterAction.Reset) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Reset Chamber (Lid Blown Off)")
            }
        }

        // Temperature Preset Chips
        Text("Temperature Presets", style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
        ) {
            FilterChip(
                selected = state.temperatureC <= -15.0 && state.temperatureC >= -25.0,
                onClick = { onAction(StatesOfMatterAction.SetTemperature(-20.0)) },
                enabled = !state.isCompleted && !state.isLidBlownOff,
                label = { Text("Ice -20°C") },
            )
            FilterChip(
                selected = state.temperatureC in 20.0..30.0,
                onClick = { onAction(StatesOfMatterAction.SetTemperature(25.0)) },
                enabled = !state.isCompleted && !state.isLidBlownOff,
                label = { Text("Liquid 25°C") },
            )
            FilterChip(
                selected = state.temperatureC in 105.0..115.0,
                onClick = { onAction(StatesOfMatterAction.SetTemperature(110.0)) },
                enabled = !state.isCompleted && !state.isLidBlownOff,
                label = { Text("Boiling 110°C") },
            )
        }

        // Temperature Slider (-50°C to 200°C)
        Column {
            Text(
                text = "Temperature: ${String.format("%.1f", state.temperatureC)} °C",
                style = MaterialTheme.typography.labelLarge,
            )
            Slider(
                value = state.temperatureC.toFloat(),
                onValueChange = { onAction(StatesOfMatterAction.SetTemperature(it.toDouble())) },
                valueRange = -50f..200f,
                enabled = !state.isCompleted && !state.isLidBlownOff,
            )
        }

        // Lid Position / Chamber Volume Slider (25% to 100%)
        Column {
            Text(
                text = "Chamber Volume (Lid): ${(state.volumeFraction * 100.0).roundToInt()}% (drag lid or slide)",
                style = MaterialTheme.typography.labelLarge,
            )
            Slider(
                value = state.volumeFraction.toFloat(),
                onValueChange = { onAction(StatesOfMatterAction.SetVolumeFraction(it.toDouble())) },
                valueRange = 0.25f..1.00f,
                enabled = !state.isCompleted && !state.isLidBlownOff,
            )
        }

        // Action Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
        ) {
            OutlinedButton(
                onClick = { onAction(StatesOfMatterAction.RecordMeasurement) },
                enabled = !state.isCompleted && !state.isLidBlownOff,
                modifier = Modifier.weight(1f),
            ) {
                Text("Record (${state.measurements.size})")
            }
            TextButton(
                onClick = { onAction(StatesOfMatterAction.Reset) },
                modifier = Modifier.weight(1f),
            ) {
                Text("Reset Chamber")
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
private fun TelemetryHudCard(state: StatesOfMatterState) {
    val pressureColor = when {
        state.pressureAtm >= 8.5 || state.isLidBlownOff -> Color(0xFFD32F2F) // Red
        state.pressureAtm >= 6.0 -> Color(0xFFF57C00) // Amber
        else -> Color(0xFF2E7D32) // Green
    }
    val phaseBadgeColor = when (state.phase) {
        MatterPhase.SOLID -> Color(0xFF0288D1)
        MatterPhase.LIQUID -> Color(0xFF00897B)
        MatterPhase.GAS -> Color(0xFFE65100)
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(AppTheme.spacing.m),
            verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Temperature", style = MaterialTheme.typography.labelSmall)
                    Text(
                        text = "${String.format("%.1f", state.temperatureC)} °C",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = phaseBadgeColor.copy(alpha = 0.16f),
                ) {
                    Text(
                        text = state.phase.badge,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = phaseBadgeColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Pressure", style = MaterialTheme.typography.labelSmall)
                    Text(
                        text = "${String.format("%.2f", state.pressureAtm)} atm",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = pressureColor,
                    )
                }
            }

            Text(
                text = state.stepInstruction,
                style = MaterialTheme.typography.bodySmall,
            )

            val sMark = if (state.visitedSolid) "✓" else "○"
            val lMark = if (state.visitedLiquid) "✓" else "○"
            val gMark = if (state.visitedGas) "✓" else "○"
            val pMark = if (state.achievedTargetSteamPressure) "✓" else "○"
            Text(
                text = "$sMark Solid   $lMark Liquid   $gMark Gas   $pMark Steam 4–6 atm",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun StatesOfMatterChamberCanvas(
    state: StatesOfMatterState,
    stepper: StatesOfMatterParticleStepper,
    frameTick: Long,
    onVolumeDrag: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val densityPx = LocalDensity.current.density
    val latestState by rememberUpdatedState(state)

    Canvas(
        modifier = modifier.pointerInput(stepper) {
            detectVerticalDragGestures { change, dragAmount ->
                val cur = latestState
                if (cur.isCompleted || cur.isLidBlownOff) return@detectVerticalDragGestures
                change.consume()
                val chamberHeight = (size.height * 0.78f).coerceAtLeast(1f)
                // Dragging downward reduces chamber volume; dragging upward expands it
                val deltaVol = -dragAmount / chamberHeight
                val nextVol = (cur.volumeFraction + deltaVol).coerceIn(0.25, 1.00)
                onVolumeDrag(nextVol)
            }
        }
    ) {
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick

        val chamberLeft = size.width * 0.12f
        val chamberRight = size.width * 0.88f
        val chamberTop = size.height * 0.12f
        val chamberBottom = size.height * 0.88f
        val chamberWidth = (chamberRight - chamberLeft).coerceAtLeast(1f)
        val chamberHeight = (chamberBottom - chamberTop).coerceAtLeast(1f)

        // Subtle heat / frost thermal plate glow beneath the chamber
        val plateColor = when {
            state.temperatureC < 0.0 || state.thermalTrend < 0 -> Color(0xAA29B6F6) // Frost blue
            state.temperatureC >= 60.0 || state.thermalTrend > 0 -> Color(0xBBFF5722) // Burner orange-red
            else -> Color(0x4478909C)
        }
        drawRoundRect(
            color = plateColor,
            topLeft = Offset(chamberLeft - 6f * densityPx, chamberBottom + 4f * densityPx),
            size = Size(chamberWidth + 12f * densityPx, 12f * densityPx),
            cornerRadius = CornerRadius(6f * densityPx, 6f * densityPx),
        )

        // Chamber interior background
        drawRect(
            color = Color(0x148096A8),
            topLeft = Offset(chamberLeft, chamberTop),
            size = Size(chamberWidth, chamberHeight),
        )

        // Draw 72 stylized H2O molecules (zero allocations)
        val molecules = stepper.molecules
        val count = stepper.moleculeCount
        val oxyRadius = 4.5f * densityPx
        val hydroRadius = 2.6f * densityPx
        val bondOffset = 4.8f * densityPx
        val oxygenColor = when (state.phase) {
            MatterPhase.SOLID -> Color(0xFF4FC3F7)
            MatterPhase.LIQUID -> Color(0xFF1E88E5)
            MatterPhase.GAS -> Color(0xFF90CAF9)
        }
        val hydrogenColor = Color(0xFFE3F2FD)

        for (i in 0 until count) {
            val m = molecules[i]
            val mx = chamberLeft + m.x * chamberWidth
            val my = chamberTop + m.y * chamberHeight

            // Skip molecules that have flown far off-screen during blowout
            if (my < -20f || my > size.height + 20f) continue

            val a1 = m.angleRad
            val a2 = m.angleRad + 1.82f // ~104.5° H-O-H bond angle
            val h1x = mx + cos(a1) * bondOffset
            val h1y = my + sin(a1) * bondOffset
            val h2x = mx + cos(a2) * bondOffset
            val h2y = my + sin(a2) * bondOffset

            drawCircle(color = oxygenColor, radius = oxyRadius, center = Offset(mx, my))
            drawCircle(color = hydrogenColor, radius = hydroRadius, center = Offset(h1x, h1y))
            drawCircle(color = hydrogenColor, radius = hydroRadius, center = Offset(h2x, h2y))
        }

        // Movable weighted piston lid
        val lidY = chamberTop + stepper.animatedLidY * chamberHeight
        val lidThickness = 12f * densityPx
        val lidColor = if (state.isLidBlownOff) Color(0xFFD32F2F) else Color(0xFF455A64)
        val midX = (chamberLeft + chamberRight) * 0.5f

        if (lidY > -30f) {
            // Piston rod
            drawLine(
                color = Color(0xFF607D8B),
                start = Offset(midX, (lidY - 26f * densityPx).coerceAtLeast(0f)),
                end = Offset(midX, lidY),
                strokeWidth = 6f * densityPx,
            )
            // Lid slab
            drawRoundRect(
                color = lidColor,
                topLeft = Offset(chamberLeft + 2f, lidY - lidThickness * 0.5f),
                size = Size(chamberWidth - 4f, lidThickness),
                cornerRadius = CornerRadius(4f * densityPx, 4f * densityPx),
            )
            // Drag handle grip
            drawRoundRect(
                color = Color(0xFFCFD8DC),
                topLeft = Offset(midX - 24f * densityPx, lidY - 2f * densityPx),
                size = Size(48f * densityPx, 4f * densityPx),
                cornerRadius = CornerRadius(2f * densityPx, 2f * densityPx),
            )

            // Downward compression arrows when lid is pushed down
            if (!state.isLidBlownOff && state.volumeFraction < 0.95) {
                val arrowColor = Color(0xCCFF8F00)
                val arrowTop = (lidY - 24f * densityPx).coerceAtLeast(4f)
                val arrowTip = lidY - lidThickness * 0.6f
                for (offsetSign in -1..1 step 2) {
                    val ax = midX + offsetSign * chamberWidth * 0.22f
                    drawLine(arrowColor, Offset(ax, arrowTop), Offset(ax, arrowTip), strokeWidth = 2.5f * densityPx)
                    drawLine(arrowColor, Offset(ax - 5f * densityPx, arrowTip - 6f * densityPx), Offset(ax, arrowTip), strokeWidth = 2.5f * densityPx)
                    drawLine(arrowColor, Offset(ax + 5f * densityPx, arrowTip - 6f * densityPx), Offset(ax, arrowTip), strokeWidth = 2.5f * densityPx)
                }
            }
        }

        // Reinforced chamber glass walls (left, bottom, right)
        drawLine(Color.Gray, Offset(chamberLeft, chamberTop), Offset(chamberLeft, chamberBottom), strokeWidth = 4f * densityPx)
        drawLine(Color.Gray, Offset(chamberLeft, chamberBottom), Offset(chamberRight, chamberBottom), strokeWidth = 4f * densityPx)
        drawLine(Color.Gray, Offset(chamberRight, chamberBottom), Offset(chamberRight, chamberTop), strokeWidth = 4f * densityPx)
        // Subtle outer frame border
        drawRect(
            color = Color(0x3378909C),
            topLeft = Offset(chamberLeft, chamberTop),
            size = Size(chamberWidth, chamberHeight),
            style = Stroke(width = 1f * densityPx),
        )
    }
}
