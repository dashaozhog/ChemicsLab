package com.example.chemicslab.presentation.simulation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.chemicslab.domain.simulation.BlockMaterial
import com.example.chemicslab.domain.simulation.BuoyancyState
import com.example.chemicslab.domain.simulation.DensityAction
import com.example.chemicslab.domain.simulation.DensityBlock
import com.example.chemicslab.domain.simulation.DensityPhysics
import com.example.chemicslab.domain.simulation.DensityPhysicsStepper
import com.example.chemicslab.domain.simulation.DensityState
import com.example.chemicslab.domain.simulation.FluidPreset
import com.example.chemicslab.domain.simulation.LabAction
import com.example.chemicslab.ui.theme.AppTheme
import kotlin.math.roundToInt

@Composable
internal fun DensityContent(
    state: DensityState,
    onAction: (LabAction) -> Unit,
    onFinishClick: () -> Unit,
) {
    val stepper = remember(state.experimentId) { DensityPhysicsStepper(maxBodies = state.maxBlocks) }
    var frameTick by remember { mutableLongStateOf(0L) }
    var liveDisplacedMl by remember { mutableFloatStateOf(0f) }
    var liveWaterSurfaceY by remember { mutableFloatStateOf(0.5f) }

    val latestState by rememberUpdatedState(state)

    // Sync domain blocks into pre-allocated physics slots whenever blocks or fluid change
    LaunchedEffect(state.blocks, state.fluid, state.initialWaterVolumeMl) {
        stepper.syncFromDomain(
            blocks = state.blocks,
            initialWaterVolumeMl = state.initialWaterVolumeMl,
            tankCapacityMl = state.tankCapacityMl,
        )
        liveDisplacedMl = stepper.totalDisplacedMl.toFloat()
        liveWaterSurfaceY = stepper.waterSurfaceY
        frameTick++
    }

    // 60fps frame-rate-independent buoyancy & bobbing loop (zero heap allocations per frame)
    LaunchedEffect(stepper) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = (now - lastNanos) / 1_000_000_000f
                    val current = latestState
                    stepper.step(
                        deltaTimeSeconds = dt,
                        fluidDensity = current.fluid.densityGPerCm3,
                        initialWaterVolumeMl = current.initialWaterVolumeMl,
                        tankCapacityMl = current.tankCapacityMl,
                    )
                    liveDisplacedMl = stepper.totalDisplacedMl.toFloat()
                    liveWaterSurfaceY = stepper.waterSurfaceY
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
        // Guided Lab Objective / Free Sandbox Header
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(AppTheme.spacing.m),
                verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.xs),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (state.isFreeSandbox) "Free Sandbox Mode" else "Guided Lab Objective",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Sandbox", style = MaterialTheme.typography.labelMedium)
                        Switch(
                            checked = state.isFreeSandbox,
                            onCheckedChange = { onAction(DensityAction.ToggleSandboxMode) },
                            enabled = !state.isCompleted,
                        )
                    }
                }
                Text(
                    text = state.stepInstruction,
                    style = MaterialTheme.typography.bodySmall,
                )
                if (!state.isFreeSandbox) {
                    val g1 = if (state.hasFiftyPercentFloater) "✓" else "○"
                    val g2 = if (state.hasHeavySinkerDisplacing150) "✓" else "○"
                    Text(
                        text = "$g1 Float at 50% submerged   $g2 Sink displacing ≥ 150 mL",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Interactive Graduated Water Tank
        DensityTankCanvas(
            state = state,
            stepper = stepper,
            frameTick = frameTick,
            waterSurfaceY = liveWaterSurfaceY,
            displacedMl = liveDisplacedMl,
            onSelectBlock = { blockId -> onAction(DensityAction.SelectBlock(blockId)) },
            modifier = Modifier
                .fillMaxWidth()
                .height(270.dp),
        )

        // Live Fluid & Displacement Telemetry
        val totalVolumeMl = state.initialWaterVolumeMl + liveDisplacedMl
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            DensityTelemetry("Initial", "${state.initialWaterVolumeMl.toInt()} mL")
            DensityTelemetry("Displaced ΔV", "+${liveDisplacedMl.roundToInt()} mL")
            DensityTelemetry("Total Level", "${totalVolumeMl.roundToInt()} mL")
        }

        // Fluid Preset Selector
        Text("Liquid Environment", style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
        ) {
            FluidPreset.entries.forEach { preset ->
                FilterChip(
                    selected = state.fluid == preset,
                    onClick = { onAction(DensityAction.SelectFluid(preset)) },
                    enabled = !state.isCompleted,
                    label = { Text("${preset.label} (${String.format("%.2f", preset.densityGPerCm3)})") },
                )
            }
        }

        // Block Management Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
        ) {
            Button(
                onClick = { onAction(DensityAction.AddBlock) },
                enabled = !state.isCompleted && state.blocks.size < state.maxBlocks,
                modifier = Modifier.weight(1f),
            ) {
                Text("Add Block (${state.blocks.size}/${state.maxBlocks})")
            }
            OutlinedButton(
                onClick = {
                    state.selectedBlock?.let { onAction(DensityAction.RemoveBlock(it.id)) }
                },
                enabled = !state.isCompleted && state.selectedBlock != null && state.blocks.size > 1,
                modifier = Modifier.weight(1f),
            ) {
                Text("Remove Block")
            }
        }

        // Block Selection Chips
        if (state.blocks.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
            ) {
                state.blocks.forEach { block ->
                    FilterChip(
                        selected = block.id == state.selectedBlock?.id,
                        onClick = { onAction(DensityAction.SelectBlock(block.id)) },
                        label = { Text("#${block.id} ${block.label}") },
                    )
                }
            }
        }

        // Active Block Inspector
        state.selectedBlock?.let { block ->
            ActiveBlockInspector(
                block = block,
                fluid = state.fluid,
                enabled = !state.isCompleted,
                onSelectMaterial = { mat -> onAction(DensityAction.SetBlockMaterial(block.id, mat)) },
                onCustomDensityChange = { rho -> onAction(DensityAction.SetBlockCustomDensity(block.id, rho)) },
                onVolumeChange = { vol -> onAction(DensityAction.SetBlockVolume(block.id, vol)) },
            )
        }

        // Bottom Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
        ) {
            OutlinedButton(
                onClick = { onAction(DensityAction.RecordMeasurement) },
                enabled = !state.isCompleted && state.selectedBlock != null,
                modifier = Modifier.weight(1f),
            ) {
                Text("Record (${state.measurements.size})")
            }
            TextButton(
                onClick = { onAction(DensityAction.Reset) },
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
private fun DensityTankCanvas(
    state: DensityState,
    stepper: DensityPhysicsStepper,
    frameTick: Long,
    waterSurfaceY: Float,
    displacedMl: Float,
    onSelectBlock: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fluidColor = when (state.fluid) {
        FluidPreset.WATER -> Color(0x8829B6F6)
        FluidPreset.OIL -> Color(0x99FFB74D)
        FluidPreset.SALTWATER -> Color(0x8826A69A)
        FluidPreset.HONEY -> Color(0xAAFF9800)
    }
    val fluidSurfaceColor = when (state.fluid) {
        FluidPreset.WATER -> Color(0xFF0288D1)
        FluidPreset.OIL -> Color(0xFFEF6C00)
        FluidPreset.SALTWATER -> Color(0xFF00796B)
        FluidPreset.HONEY -> Color(0xFFE65100)
    }
    val customBlockColor = MaterialTheme.colorScheme.primary
    val selectionRingColor = MaterialTheme.colorScheme.onSurface
    val densityPx = LocalDensity.current.density

    var draggedBlockId by remember { mutableIntStateOf(-1) }
    val latestBlocks by rememberUpdatedState(state.blocks)

    BoxWithConstraints(modifier = modifier) {
        val boxWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
        val boxHeightPx = with(LocalDensity.current) { maxHeight.toPx() }
        val tankLeft = boxWidthPx * 0.08f
        val tankRight = boxWidthPx * 0.92f
        val tankTop = boxHeightPx * 0.06f
        val tankBottom = boxHeightPx * 0.94f
        val tankWidth = (tankRight - tankLeft).coerceAtLeast(1f)
        val tankHeight = (tankBottom - tankTop).coerceAtLeast(1f)
        val aspectRatio = tankWidth / tankHeight

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(stepper, tankWidth, tankHeight) {
                    detectTapGestures { offset ->
                        val normX = ((offset.x - tankLeft) / tankWidth).coerceIn(0f, 1f)
                        val normY = ((offset.y - tankTop) / tankHeight).coerceIn(0f, 1f)
                        stepper.hitTest(normX, normY, aspectRatio)?.let(onSelectBlock)
                    }
                }
                .pointerInput(stepper, tankWidth, tankHeight) {
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            val normX = ((startOffset.x - tankLeft) / tankWidth).coerceIn(0f, 1f)
                            val normY = ((startOffset.y - tankTop) / tankHeight).coerceIn(0f, 1f)
                            val hit = stepper.hitTest(normX, normY, aspectRatio)
                            if (hit != null) {
                                draggedBlockId = hit
                                stepper.findBody(hit)?.isDragging = true
                                onSelectBlock(hit)
                            }
                        },
                        onDrag = { change, dragAmount ->
                            if (draggedBlockId != -1) {
                                change.consume()
                                val body = stepper.findBody(draggedBlockId)
                                if (body != null) {
                                    val halfH = body.sizeFraction * 0.5f
                                    val halfW = (halfH / aspectRatio).coerceAtMost(0.25f)
                                    body.x = (body.x + dragAmount.x / tankWidth).coerceIn(halfW, 1f - halfW)
                                    body.y = (body.y + dragAmount.y / tankHeight).coerceIn(halfH, 1f - halfH)
                                    body.vy = 0f
                                }
                            }
                        },
                        onDragEnd = {
                            if (draggedBlockId != -1) {
                                stepper.findBody(draggedBlockId)?.isDragging = false
                                draggedBlockId = -1
                            }
                        },
                        onDragCancel = {
                            if (draggedBlockId != -1) {
                                stepper.findBody(draggedBlockId)?.isDragging = false
                                draggedBlockId = -1
                            }
                        },
                    )
                }
        ) {
            @Suppress("UNUSED_VARIABLE")
            val tick = frameTick

            val surfacePx = tankTop + stepper.waterSurfaceY * tankHeight

            // Tank background interior
            drawRoundRect(
                color = Color(0x148096A8),
                topLeft = Offset(tankLeft, tankTop),
                size = Size(tankWidth, tankHeight),
                cornerRadius = CornerRadius(10f, 10f),
            )

            // Draw blocks (behind front water sheen so submerged part looks underwater)
            val bodies = stepper.bodies
            val blocks = latestBlocks
            val selectedId = state.selectedBlock?.id
            for (i in bodies.indices) {
                val body = bodies[i]
                if (!body.active) continue
                val domainBlock = blocks.firstOrNull { it.id == body.id } ?: continue

                val blockH = body.sizeFraction * tankHeight
                val blockW = blockH // square cross-section cube
                val cx = tankLeft + body.x * tankWidth
                val cy = tankTop + body.y * tankHeight
                val left = cx - blockW * 0.5f
                val top = cy - blockH * 0.5f

                val blockColor = materialColor(domainBlock.material, customBlockColor)
                drawRoundRect(
                    color = blockColor,
                    topLeft = Offset(left, top),
                    size = Size(blockW, blockH),
                    cornerRadius = CornerRadius(6f * densityPx, 6f * densityPx),
                )

                // Subtle wood/brick/ice texture accents (zero allocations)
                when (domainBlock.material) {
                    BlockMaterial.OAK_WOOD -> {
                        drawLine(
                            color = Color(0x443E2723),
                            start = Offset(left + 6f, top + blockH * 0.35f),
                            end = Offset(left + blockW - 6f, top + blockH * 0.35f),
                            strokeWidth = 2f,
                        )
                        drawLine(
                            color = Color(0x443E2723),
                            start = Offset(left + 6f, top + blockH * 0.68f),
                            end = Offset(left + blockW - 6f, top + blockH * 0.68f),
                            strokeWidth = 2f,
                        )
                    }
                    BlockMaterial.BRICK -> {
                        drawLine(
                            color = Color(0x55FFFFFF),
                            start = Offset(left + 4f, cy),
                            end = Offset(left + blockW - 4f, cy),
                            strokeWidth = 2f,
                        )
                    }
                    BlockMaterial.ICE -> {
                        drawLine(
                            color = Color(0x99FFFFFF),
                            start = Offset(left + blockW * 0.2f, top + blockH * 0.25f),
                            end = Offset(left + blockW * 0.55f, top + blockH * 0.25f),
                            strokeWidth = 3f,
                        )
                    }
                    else -> Unit
                }

                // Border & selection highlight
                val isSelected = domainBlock.id == selectedId
                drawRoundRect(
                    color = if (isSelected) selectionRingColor else Color(0x66000000),
                    topLeft = Offset(left, top),
                    size = Size(blockW, blockH),
                    cornerRadius = CornerRadius(6f * densityPx, 6f * densityPx),
                    style = Stroke(width = if (isSelected) 3f * densityPx else 1.5f * densityPx),
                )
            }

            // Translucent fluid overlay (so submerged parts appear tinted underwater)
            drawRect(
                color = fluidColor,
                topLeft = Offset(tankLeft, surfacePx),
                size = Size(tankWidth, (tankBottom - surfacePx).coerceAtLeast(0f)),
            )

            // Crisp waterline highlight
            drawLine(
                color = fluidSurfaceColor,
                start = Offset(tankLeft, surfacePx),
                end = Offset(tankRight, surfacePx),
                strokeWidth = 3f * densityPx,
            )

            // Graduated volume ticks on left glass wall (500, 1000, 1500, 2000 mL)
            for (step in 1..4) {
                val frac = step / 4f
                val tickY = tankBottom - frac * tankHeight
                drawLine(
                    color = Color.Gray,
                    start = Offset(tankLeft, tickY),
                    end = Offset(tankLeft + 14f * densityPx, tickY),
                    strokeWidth = 2f * densityPx,
                )
            }

            // Glass beaker walls (open top)
            drawLine(Color.Gray, Offset(tankLeft, tankTop), Offset(tankLeft, tankBottom), strokeWidth = 4f * densityPx)
            drawLine(Color.Gray, Offset(tankLeft, tankBottom), Offset(tankRight, tankBottom), strokeWidth = 4f * densityPx)
            drawLine(Color.Gray, Offset(tankRight, tankBottom), Offset(tankRight, tankTop), strokeWidth = 4f * densityPx)
        }

        // Floating density & volume badge positioned right on top of the waterline
        val surfacePx = tankTop + waterSurfaceY * tankHeight
        val badgeOffsetY = (surfacePx - 28f * densityPx).coerceIn(4f, boxHeightPx - 36f * densityPx).roundToInt()
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
            tonalElevation = 2.dp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset { IntOffset(0, badgeOffsetY) },
        ) {
            Text(
                text = "${state.fluid.label}: ${String.format("%.2f", state.fluid.densityGPerCm3)} g/cm³ • ${(state.initialWaterVolumeMl + displacedMl).roundToInt()} mL",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun ActiveBlockInspector(
    block: DensityBlock,
    fluid: FluidPreset,
    enabled: Boolean,
    onSelectMaterial: (BlockMaterial) -> Unit,
    onCustomDensityChange: (Double) -> Unit,
    onVolumeChange: (Double) -> Unit,
) {
    var showCustomMode by remember(block.id) { mutableStateOf(block.isCustomMode) }
    val buoyancy = DensityPhysics.classifyBuoyancy(block.densityGPerCm3, fluid.densityGPerCm3)
    val subPercent = (DensityPhysics.equilibriumSubmergedFraction(block.densityGPerCm3, fluid.densityGPerCm3) * 100.0).roundToInt()

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(AppTheme.spacing.m),
            verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Block #${block.id}: ${block.label}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${buoyancy.label} ($subPercent% sub.)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = when (buoyancy) {
                        BuoyancyState.FLOATING -> MaterialTheme.colorScheme.primary
                        BuoyancyState.NEUTRAL -> MaterialTheme.colorScheme.tertiary
                        BuoyancyState.SINKING -> MaterialTheme.colorScheme.error
                    },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                DensityTelemetry("Mass", "${String.format("%.1f", block.massGrams)} g")
                DensityTelemetry("Volume", "${block.volumeCm3.toInt()} cm³")
                DensityTelemetry("Density", "${String.format("%.2f", block.densityGPerCm3)} g/cm³")
            }

            // Mode switcher: Material Preset vs Custom Density Slider
            Row(horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s)) {
                FilterChip(
                    selected = !showCustomMode,
                    onClick = { showCustomMode = false },
                    enabled = enabled,
                    label = { Text("Material Preset") },
                )
                FilterChip(
                    selected = showCustomMode,
                    onClick = { showCustomMode = true },
                    enabled = enabled,
                    label = { Text("Custom Density") },
                )
            }

            if (!showCustomMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
                ) {
                    BlockMaterial.entries.forEach { mat ->
                        FilterChip(
                            selected = block.material == mat,
                            onClick = { onSelectMaterial(mat) },
                            enabled = enabled,
                            label = { Text("${mat.label} (${String.format("%.2f", mat.densityGPerCm3)})") },
                        )
                    }
                }
            } else {
                Column {
                    Text(
                        text = "Custom Density: ${String.format("%.2f", block.densityGPerCm3)} g/cm³",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Slider(
                        value = block.densityGPerCm3.toFloat(),
                        onValueChange = { onCustomDensityChange(it.toDouble()) },
                        valueRange = 0.10f..10.00f,
                        enabled = enabled,
                    )
                }
            }

            Column {
                Text(
                    text = "Block Volume: ${block.volumeCm3.toInt()} cm³ (Mass = ${String.format("%.1f", block.massGrams)} g)",
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = block.volumeCm3.toFloat(),
                    onValueChange = { onVolumeChange(it.toDouble()) },
                    valueRange = 50f..250f,
                    enabled = enabled,
                )
            }
        }
    }
}

@Composable
private fun DensityTelemetry(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}

private fun materialColor(material: BlockMaterial?, fallback: Color): Color = when (material) {
    BlockMaterial.CORK -> Color(0xFFD7A86E)
    BlockMaterial.OAK_WOOD -> Color(0xFF8D5B3E)
    BlockMaterial.ICE -> Color(0xFFB3E5FC)
    BlockMaterial.BRICK -> Color(0xFFC65D47)
    BlockMaterial.ALUMINUM -> Color(0xFFB0BEC5)
    BlockMaterial.IRON -> Color(0xFF455A64)
    null -> fallback
}
