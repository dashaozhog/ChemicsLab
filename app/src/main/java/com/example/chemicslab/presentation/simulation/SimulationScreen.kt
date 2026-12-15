package com.example.chemicslab.presentation.simulation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.chemicslab.domain.simulation.BallisticsAction
import com.example.chemicslab.domain.simulation.BallisticsState
import com.example.chemicslab.domain.simulation.DensityAction
import com.example.chemicslab.domain.simulation.DensityState
import com.example.chemicslab.domain.simulation.EvaluationResult
import com.example.chemicslab.domain.simulation.InclinedPlaneAction
import com.example.chemicslab.domain.simulation.InclinedPlaneState
import com.example.chemicslab.domain.simulation.Indicator
import com.example.chemicslab.domain.simulation.LabAction
import com.example.chemicslab.domain.simulation.MissileInterceptAction
import com.example.chemicslab.domain.simulation.MissileInterceptState
import com.example.chemicslab.domain.simulation.OhmsLawAction
import com.example.chemicslab.domain.simulation.OhmsLawState
import com.example.chemicslab.domain.simulation.ReactionRateAction
import com.example.chemicslab.domain.simulation.ReactionRateState
import com.example.chemicslab.domain.simulation.SolutionColor
import com.example.chemicslab.domain.simulation.StatesOfMatterAction
import com.example.chemicslab.domain.simulation.StatesOfMatterState
import com.example.chemicslab.domain.simulation.TitrationAction
import com.example.chemicslab.domain.simulation.TitrationState
import androidx.compose.material3.Switch
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import com.example.chemicslab.ui.components.EmptyState
import com.example.chemicslab.ui.components.LoadingState
import com.example.chemicslab.ui.theme.AppTheme
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimulationScreen(
    state: SimulationUiState,
    onAction: (LabAction) -> Unit,
    onFinishClick: () -> Unit,
    onNavigateToAttempt: (Int) -> Unit,
    onBack: () -> Unit,
) {
    val title = (state as? SimulationUiState.Ready)?.experiment?.title ?: "Simulation"
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (state) {
                SimulationUiState.Loading -> LoadingState()
                SimulationUiState.NotFound -> EmptyState(
                    message = "Experiment not found",
                    actionText = "Back",
                    onAction = onBack,
                )
                is SimulationUiState.Ready -> {
                    when (val sim = state.simulation) {
                        is TitrationState -> TitrationContent(
                            state = sim,
                            onAction = onAction,
                            onFinishClick = onFinishClick,
                        )
                        is OhmsLawState -> OhmsLawContent(
                            state = sim,
                            onAction = onAction,
                            onFinishClick = onFinishClick,
                        )
                        is ReactionRateState -> ReactionRateContent(
                            state = sim,
                            onAction = onAction,
                            onFinishClick = onFinishClick,
                        )
                        is DensityState -> DensityContent(
                            state = sim,
                            onAction = onAction,
                            onFinishClick = onFinishClick,
                        )
                        is StatesOfMatterState -> StatesOfMatterContent(
                            state = sim,
                            onAction = onAction,
                            onFinishClick = onFinishClick,
                        )
                        is BallisticsState -> BallisticsContent(
                            state = sim,
                            onAction = onAction,
                            onFinishClick = onFinishClick,
                        )
                        is MissileInterceptState -> MissileInterceptContent(
                            state = sim,
                            onAction = onAction,
                            onFinishClick = onFinishClick,
                        )
                        is InclinedPlaneState -> InclinedPlaneContent(
                            state = sim,
                            onAction = onAction,
                            onFinishClick = onFinishClick,
                        )
                    }
                    state.evaluation?.let { eval ->
                        val resetAction: LabAction = when (state.simulation) {
                            is TitrationState -> TitrationAction.Reset
                            is OhmsLawState -> OhmsLawAction.Reset
                            is ReactionRateState -> ReactionRateAction.Reset
                            is DensityState -> DensityAction.Reset
                            is StatesOfMatterState -> StatesOfMatterAction.Reset
                            is BallisticsState -> BallisticsAction.Reset
                            is MissileInterceptState -> MissileInterceptAction.Reset
                            is InclinedPlaneState -> InclinedPlaneAction.Reset
                        }
                        val dialogTitle = when (state.simulation) {
                            is TitrationState -> "Titration Completed"
                            is OhmsLawState -> "Ohm's Law Completed"
                            is ReactionRateState -> "Reaction Rate Completed"
                            is DensityState -> "Density & Buoyancy Completed"
                            is StatesOfMatterState -> "States of Matter Completed"
                            is BallisticsState -> "Exterior Ballistics Completed"
                            is MissileInterceptState -> "Missile Intercept Completed"
                            is InclinedPlaneState -> "Inclined Plane Completed"
                        }
                        CompletionSummaryDialog(
                            title = dialogTitle,
                            evaluation = eval,
                            savedAttemptId = state.savedAttemptId,
                            onViewAnalysis = onNavigateToAttempt,
                            onRetry = { onAction(resetAction) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TitrationContent(
    state: TitrationState,
    onAction: (LabAction) -> Unit,
    onFinishClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(AppTheme.spacing.m),
        verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.m),
    ) {
        // Safety warning
        state.safetyWarning?.let { warning ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Safety: $warning",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(AppTheme.spacing.s),
                )
            }
        }

        // Step-by-step instruction
        Card(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = state.stepInstruction,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(AppTheme.spacing.m),
            )
        }

        // Interactive Titration Apparatus Canvas
        TitrationCanvas(
            addedBaseMl = state.addedBaseMl,
            solutionColor = state.solutionColor,
            swirlCount = state.swirlCount,
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
        )

        // Live Telemetry
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            TelemetryBadge("pH", String.format("%.2f", state.currentPh))
            TelemetryBadge("NaOH", "${state.addedBaseMl} mL")
            TelemetryBadge("Target pH", "${state.targetPh} ± ${state.tolerancePh}")
        }

        // Indicator selector
        Text("Indicator", style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
        ) {
            Indicator.entries.forEach { indicator ->
                FilterChip(
                    selected = state.indicator == indicator,
                    onClick = { onAction(TitrationAction.SelectIndicator(indicator)) },
                    label = { Text(indicator.label) },
                )
            }
        }

        // Drop volume slider
        Column {
            val rounded = ((state.dropVolumeMl * 10.0).roundToInt() / 10.0)
            Text("Drop volume: $rounded mL", style = MaterialTheme.typography.labelLarge)
            Slider(
                value = state.dropVolumeMl.toFloat(),
                onValueChange = { onAction(TitrationAction.SetDropVolume(it.toDouble())) },
                valueRange = 0.1f..2.0f,
            )
        }

        // Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
        ) {
            Button(
                onClick = { onAction(TitrationAction.AddDrop) },
                enabled = !state.isCompleted && state.addedBaseMl < 50.0,
                modifier = Modifier.weight(1f),
            ) {
                Text("Add Drop")
            }
            OutlinedButton(
                onClick = { onAction(TitrationAction.SwirlFlask) },
                enabled = !state.isCompleted,
                modifier = Modifier.weight(1f),
            ) {
                Text("Swirl Flask")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
        ) {
            TextButton(
                onClick = { onAction(TitrationAction.Reset) },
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
private fun TitrationCanvas(
    addedBaseMl: Double,
    solutionColor: SolutionColor,
    swirlCount: Int,
    modifier: Modifier = Modifier,
) {
    val targetColor = when (solutionColor) {
        SolutionColor.COLORLESS -> Color(0x66B3E5FC)
        SolutionColor.FAINT_PINK -> Color(0x99F8BBD0)
        SolutionColor.MAGENTA -> Color(0xCCEC407A)
        SolutionColor.RED -> Color(0xCCEF5350)
        SolutionColor.ORANGE -> Color(0xCCFFA726)
        SolutionColor.YELLOW -> Color(0xCCFFEE58)
        SolutionColor.GREEN -> Color(0xCC66BB6A)
        SolutionColor.BLUE -> Color(0xCC42A5F5)
    }
    val animatedColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 350),
        label = "flaskColor",
    )
    val tiltAngle by animateFloatAsState(
        targetValue = if (swirlCount % 2 == 1) 5f else -5f,
        animationSpec = tween(durationMillis = 250),
        label = "swirlTilt",
    )

    Canvas(modifier = modifier) {
        val cx = size.width / 2f

        // Burette tube
        val buretteW = 24f
        val buretteTop = 12f
        val buretteH = size.height * 0.42f
        val remainingFraction = (1.0 - (addedBaseMl / 50.0)).coerceIn(0.0, 1.0).toFloat()
        val liquidH = buretteH * remainingFraction

        drawRoundRect(
            color = Color(0x4481D4FA),
            topLeft = Offset(cx - buretteW / 2f, buretteTop + (buretteH - liquidH)),
            size = Size(buretteW, liquidH),
            cornerRadius = CornerRadius(4f, 4f),
        )
        drawRoundRect(
            color = Color.Gray,
            topLeft = Offset(cx - buretteW / 2f, buretteTop),
            size = Size(buretteW, buretteH),
            cornerRadius = CornerRadius(4f, 4f),
            style = Stroke(width = 3f),
        )

        // Burette tip
        drawLine(
            color = Color.Gray,
            start = Offset(cx, buretteTop + buretteH),
            end = Offset(cx, buretteTop + buretteH + 18f),
            strokeWidth = 4f,
        )

        // Erlenmeyer flask
        val flaskCenter = Offset(cx, size.height * 0.78f)
        rotate(degrees = if (swirlCount == 0) 0f else tiltAngle, pivot = flaskCenter) {
            val neckTop = size.height * 0.54f
            val baseY = size.height * 0.94f
            val neckHalf = 18f
            val baseHalf = 74f

            val flaskPath = Path().apply {
                moveTo(cx - neckHalf, neckTop)
                lineTo(cx - neckHalf, neckTop + 24f)
                lineTo(cx - baseHalf, baseY)
                lineTo(cx + baseHalf, baseY)
                lineTo(cx + neckHalf, neckTop + 24f)
                lineTo(cx + neckHalf, neckTop)
            }

            val fillTop = baseY - (baseY - (neckTop + 32f)) * (0.45f + (addedBaseMl / 50.0).toFloat() * 0.35f)
            val fillRatio = (fillTop - (neckTop + 24f)) / (baseY - (neckTop + 24f))
            val fillHalf = neckHalf + (baseHalf - neckHalf) * fillRatio

            val liquidPath = Path().apply {
                moveTo(cx - fillHalf, fillTop)
                lineTo(cx - baseHalf, baseY)
                lineTo(cx + baseHalf, baseY)
                lineTo(cx + fillHalf, fillTop)
                close()
            }
            drawPath(path = liquidPath, color = animatedColor)
            drawPath(path = flaskPath, color = Color.Gray, style = Stroke(width = 4f))
        }
    }
}

@Composable
private fun OhmsLawContent(
    state: OhmsLawState,
    onAction: (LabAction) -> Unit,
    onFinishClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(AppTheme.spacing.m),
        verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.m),
    ) {
        state.safetyWarning?.let { warning ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (state.isOverheating) {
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
                    color = if (state.isOverheating) {
                        MaterialTheme.colorScheme.onError
                    } else {
                        MaterialTheme.colorScheme.onErrorContainer
                    },
                    modifier = Modifier.padding(AppTheme.spacing.s),
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = state.stepInstruction,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(AppTheme.spacing.m),
            )
        }

        OhmsLawCircuitCanvas(
            isSwitchClosed = state.isSwitchClosed,
            currentA = state.currentA,
            isOverheating = state.isOverheating,
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            TelemetryBadge("Current (I)", String.format("%.3f A", state.currentA))
            TelemetryBadge("Power (P)", String.format("%.2f W", state.powerW))
            TelemetryBadge("Points", "${state.measurements.size}/${state.targetPoints}")
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (state.isSwitchClosed) "Switch: CLOSED" else "Switch: OPEN",
                style = MaterialTheme.typography.titleSmall,
            )
            Switch(
                checked = state.isSwitchClosed,
                onCheckedChange = { onAction(OhmsLawAction.ToggleSwitch) },
                enabled = !state.isCompleted,
            )
        }

        Column {
            Text("Voltage: ${state.voltageV} V", style = MaterialTheme.typography.labelLarge)
            Slider(
                value = state.voltageV.toFloat(),
                onValueChange = { onAction(OhmsLawAction.SetVoltage(it.toDouble())) },
                valueRange = 0f..12f,
            )
        }

        Column {
            Text("Resistance: ${state.resistanceOhm.toInt()} Ω", style = MaterialTheme.typography.labelLarge)
            Slider(
                value = state.resistanceOhm.toFloat(),
                onValueChange = { onAction(OhmsLawAction.SetResistance(it.toDouble())) },
                valueRange = 10f..1000f,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
        ) {
            Button(
                onClick = { onAction(OhmsLawAction.RecordMeasurement) },
                enabled = !state.isCompleted && state.isSwitchClosed && !state.isOverheating,
                modifier = Modifier.weight(1f),
            ) {
                Text("Record Point")
            }
            OutlinedButton(
                onClick = { onAction(OhmsLawAction.Reset) },
                modifier = Modifier.weight(1f),
            ) {
                Text("Reset")
            }
        }

        if (state.measurements.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(AppTheme.spacing.m),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Recorded Data Points (${state.measurements.size}/${state.targetPoints})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    state.measurements.forEach { m ->
                        Text(
                            text = "#${m.stepIndex}: ${m.label} → I = ${String.format("%.4f A", m.yValue)}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    state.linearityR2?.let { r2 ->
                        Text(
                            text = if (state.isLinearVerified) {
                                "Linear relationship verified (R² = ${String.format("%.3f", r2)})"
                            } else {
                                "Linearity fit: R² = ${String.format("%.3f", r2)}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        Button(
            onClick = onFinishClick,
            enabled = !state.isCompleted,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Finish")
        }
    }
}

@Composable
private fun OhmsLawCircuitCanvas(
    isSwitchClosed: Boolean,
    currentA: Double,
    isOverheating: Boolean,
    modifier: Modifier = Modifier,
) {
    val wireColor by animateColorAsState(
        targetValue = when {
            isOverheating -> Color(0xFFE53935)
            isSwitchClosed && currentA > 0 -> Color(0xFF43A047)
            else -> Color.Gray
        },
        animationSpec = tween(300),
        label = "wireColor",
    )
    val resistorColor by animateColorAsState(
        targetValue = if (isOverheating) Color(0xFFD32F2F) else Color(0xFF8D6E63),
        animationSpec = tween(300),
        label = "resistorColor",
    )

    Canvas(modifier = modifier) {
        val left = size.width * 0.15f
        val right = size.width * 0.85f
        val top = size.height * 0.22f
        val bottom = size.height * 0.78f
        val midX = size.width / 2f

        // Left, right, bottom wires
        drawLine(wireColor, Offset(left, top), Offset(left, bottom), strokeWidth = 6f)
        drawLine(wireColor, Offset(right, top), Offset(right, bottom), strokeWidth = 6f)
        drawLine(wireColor, Offset(left, bottom), Offset(midX - 50f, bottom), strokeWidth = 6f)
        drawLine(wireColor, Offset(midX + 50f, bottom), Offset(right, bottom), strokeWidth = 6f)

        // Resistor block at bottom center
        drawRoundRect(
            color = resistorColor,
            topLeft = Offset(midX - 50f, bottom - 18f),
            size = Size(100f, 36f),
            cornerRadius = CornerRadius(8f, 8f),
        )

        // Top wire + switch
        drawLine(wireColor, Offset(left, top), Offset(midX - 30f, top), strokeWidth = 6f)
        drawLine(wireColor, Offset(midX + 30f, top), Offset(right, top), strokeWidth = 6f)
        val switchEndY = if (isSwitchClosed) top else top - 28f
        drawLine(Color.DarkGray, Offset(midX - 30f, top), Offset(midX + 30f, switchEndY), strokeWidth = 6f)

        // Battery symbol on left wire
        val midY = (top + bottom) / 2f
        drawCircle(
            color = Color(0xFF1E88E5),
            radius = 22f,
            center = Offset(left, midY),
        )
    }
}

@Composable
private fun ReactionRateContent(
    state: ReactionRateState,
    onAction: (LabAction) -> Unit,
    onFinishClick: () -> Unit,
) {
    LaunchedEffect(state.isTabletDropped, state.isReactionFinished, state.isCompleted) {
        while (state.isTabletDropped && !state.isReactionFinished && !state.isCompleted) {
            delay(150L)
            onAction(ReactionRateAction.AdvanceTime(0.3))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(AppTheme.spacing.m),
        verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.m),
    ) {
        state.safetyWarning?.let { warning ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = warning,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(AppTheme.spacing.s),
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = state.stepInstruction,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(AppTheme.spacing.m),
            )
        }

        ReactionBeakerCanvas(
            temperatureC = state.temperatureC,
            isTabletDropped = state.isTabletDropped,
            progress = state.progress,
            elapsedSeconds = state.elapsedSeconds,
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            TelemetryBadge("Temp", "${state.temperatureC.toInt()} °C")
            TelemetryBadge("Time", "${state.elapsedSeconds} s")
            TelemetryBadge("Trials", "${state.measurements.size}/${state.targetTrials}")
        }

        Column {
            Text("Water Temperature: ${state.temperatureC.toInt()} °C", style = MaterialTheme.typography.labelLarge)
            Slider(
                value = state.temperatureC.toFloat(),
                onValueChange = { onAction(ReactionRateAction.SetTemperature(it.toDouble())) },
                valueRange = 5f..80f,
                enabled = !state.isTabletDropped && !state.isCompleted,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
        ) {
            Button(
                onClick = { onAction(ReactionRateAction.DropTablet) },
                enabled = !state.isTabletDropped && !state.isCompleted,
                modifier = Modifier.weight(1f),
            ) {
                Text("Drop Tablet")
            }
            OutlinedButton(
                onClick = {
                    if (state.isReactionFinished) {
                        onAction(ReactionRateAction.RecordTrial)
                    }
                },
                enabled = state.isReactionFinished && !state.isCompleted,
                modifier = Modifier.weight(1f),
            ) {
                Text("Record Trial")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
        ) {
            OutlinedButton(
                onClick = { onAction(ReactionRateAction.NextTrial) },
                enabled = state.isReactionFinished && !state.isCompleted,
                modifier = Modifier.weight(1f),
            ) {
                Text("Next Temp")
            }
            TextButton(
                onClick = { onAction(ReactionRateAction.Reset) },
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
private fun ReactionBeakerCanvas(
    temperatureC: Double,
    isTabletDropped: Boolean,
    progress: Double,
    elapsedSeconds: Double,
    modifier: Modifier = Modifier,
) {
    val waterColor by animateColorAsState(
        targetValue = when {
            temperatureC >= 55.0 -> Color(0x88FF7043)
            temperatureC >= 30.0 -> Color(0x77FFCA28)
            else -> Color(0x774FC3F7)
        },
        animationSpec = tween(350),
        label = "waterTempColor",
    )

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val left = cx - 72f
        val right = cx + 72f
        val top = size.height * 0.15f
        val bottom = size.height * 0.90f
        val waterTop = size.height * 0.35f

        // Water
        drawRect(
            color = waterColor,
            topLeft = Offset(left, waterTop),
            size = Size(right - left, bottom - waterTop),
        )

        // Dissolving tablet & bubbles
        if (isTabletDropped && progress < 1.0) {
            val radius = (18f * (1.0 - progress)).coerceAtLeast(3.0).toFloat()
            drawCircle(
                color = Color.White,
                radius = radius,
                center = Offset(cx, bottom - radius - 6f),
            )
            // Rising CO2 bubbles
            val phase = ((elapsedSeconds * 4.0) % 1.0).toFloat()
            for (i in 0..4) {
                val bx = cx - 28f + i * 14f
                val by = bottom - 20f - ((phase + i * 0.2f) % 1f) * (bottom - waterTop - 20f)
                drawCircle(
                    color = Color.White.copy(alpha = 0.75f),
                    radius = 4f,
                    center = Offset(bx, by),
                )
            }
        }

        // Beaker outline
        drawLine(Color.Gray, Offset(left, top), Offset(left, bottom), strokeWidth = 5f)
        drawLine(Color.Gray, Offset(left, bottom), Offset(right, bottom), strokeWidth = 5f)
        drawLine(Color.Gray, Offset(right, bottom), Offset(right, top), strokeWidth = 5f)
    }
}

@Composable
private fun TelemetryBadge(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun CompletionSummaryDialog(
    title: String,
    evaluation: EvaluationResult,
    savedAttemptId: Int?,
    onViewAnalysis: (Int) -> Unit,
    onRetry: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s)) {
                Text("Score: ${evaluation.score}/100", fontWeight = FontWeight.Bold)
                Text("Accuracy: ${evaluation.accuracyPercent}%")
                Spacer(Modifier.height(4.dp))
                Text(evaluation.summary)
            }
        },
        confirmButton = {
            Button(
                onClick = { savedAttemptId?.let(onViewAnalysis) },
                enabled = savedAttemptId != null,
            ) {
                Text("View Analysis")
            }
        },
        dismissButton = {
            TextButton(onClick = onRetry) {
                Text("Repeat")
            }
        },
    )
}
