package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.FaceRetouchingNatural
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.imaging.PhotoEditProcessor
import com.example.core.units.UnitConverter
import com.example.ui.components.ColorSwatchRow
import com.example.ui.viewmodel.SmartIdUiState
import com.example.ui.viewmodel.SmartIdViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class PhotoLightTool(val label: String) {
    BRIGHTNESS("Bright"),
    CONTRAST("Contrast"),
    SATURATION("Saturate"),
    WARMTH("Warmth")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoEditorScreen(
    customerId: String,
    uiState: SmartIdUiState,
    viewModel: SmartIdViewModel,
    onBack: () -> Unit
) {
    val customer = uiState.customers.firstOrNull { it.id == customerId } ?: uiState.activeCustomer
    if (customer == null) {
        onBack()
        return
    }

    val targetW = if (customer.useCustomSize) customer.customWidthMm else uiState.config.photoWidthMm
    val targetH = if (customer.useCustomSize) customer.customHeightMm else uiState.config.photoHeightMm
    val aspectRatio = (targetW / targetH.coerceAtLeast(1.0)).toFloat().coerceIn(0.4f, 2.5f)
    val params = customer.editParams

    var showBeforeOriginal by remember { mutableStateOf(false) }
    var showIcaoGuide by remember { mutableStateOf(true) }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Crop & Face, 1 = Light & Color, 2 = Background
    var activeLightTool by remember { mutableStateOf(PhotoLightTool.BRIGHTNESS) }
    var cropSubMode by remember { mutableIntStateOf(0) } // 0 = Zoom/Pan, 1 = Tilt/Rotate
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var sourceBitmap by remember(customer.imagePath) { mutableStateOf<Bitmap?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(customer.imagePath) {
        val loaded = withContext(Dispatchers.IO) {
            PhotoEditProcessor.decodeSampledBitmap(customer.imagePath, 1080)
        }
        sourceBitmap = loaded
    }

    LaunchedEffect(sourceBitmap, params, aspectRatio, showBeforeOriginal) {
        val src = sourceBitmap ?: return@LaunchedEffect
        delay(35)
        val rendered = withContext(Dispatchers.Default) {
            val outH = 560
            val outW = (outH * aspectRatio).roundToInt().coerceIn(180, 960)
            PhotoEditProcessor.renderEditedPhoto(
                source = src,
                outputWidthPx = outW,
                outputHeightPx = outH,
                params = params,
                ignoreEditsForBeforeView = showBeforeOriginal
            )
        }
        previewBitmap = rendered
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Crop & Edit Photo", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "${customer.label} • Exact ${UnitConverter.formatDimensions(targetW, targetH, uiState.config.displayUnit)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = { viewModel.resetCustomerEdits(customer.id) },
                        modifier = Modifier.testTag("editor_reset_button")
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset")
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 6.dp, shadowElevation = 8.dp) {
                Button(
                    onClick = onBack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .height(48.dp)
                        .testTag("editor_done_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Done")
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // PINNED PREVIEW CARD — Face stays visible while editing ALL controls!
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1621)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(top = 34.dp, bottom = 46.dp, start = 16.dp, end = 16.dp)
                                .aspectRatio(aspectRatio, matchHeightConstraintsFirst = true)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White)
                                .pointerInput(customer.id) {
                                    val touchSlop = viewConfiguration.touchSlop
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        down.consume()
                                        val downPos = down.position
                                        var moved = false
                                        var multiTouch = false
                                        var holdingBefore = false
                                        val holdJob: Job = scope.launch {
                                            delay(200)
                                            holdingBefore = true
                                            showBeforeOriginal = true
                                        }
                                        try {
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val pressed = event.changes.filter { it.pressed }
                                                if (pressed.isEmpty()) break
                                                val pan = event.calculatePan()
                                                val zoomChange = event.calculateZoom()
                                                if (pressed.size >= 2) {
                                                    multiTouch = true
                                                    holdJob.cancel()
                                                    if (holdingBefore) {
                                                        holdingBefore = false
                                                        showBeforeOriginal = false
                                                    }
                                                } else if (!moved && hypot(pressed.first().position.x - downPos.x, pressed.first().position.y - downPos.y) > touchSlop) {
                                                    moved = true
                                                    holdJob.cancel()
                                                    if (holdingBefore) {
                                                        holdingBefore = false
                                                        showBeforeOriginal = false
                                                    }
                                                }
                                                if (moved || multiTouch) {
                                                    event.changes.forEach { it.consume() }
                                                    viewModel.updateCustomerEditParams(customer.id) { cur ->
                                                        val nextZoom = (cur.zoom * zoomChange).coerceIn(0.8f, 3.5f)
                                                        val nextPanX = (cur.panX + pan.x / (size.width * 0.5f).coerceAtLeast(1f)).coerceIn(-1f, 1f)
                                                        val nextPanY = (cur.panY + pan.y / (size.height * 0.5f).coerceAtLeast(1f)).coerceIn(-1f, 1f)
                                                        cur.copy(zoom = nextZoom, panX = nextPanX, panY = nextPanY)
                                                    }
                                                }
                                            }
                                        } finally {
                                            holdJob.cancel()
                                            if (holdingBefore) showBeforeOriginal = false
                                        }
                                    }
                                }
                        ) {
                            previewBitmap?.let { bmp ->
                                if (!bmp.isRecycled) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Edited photo preview",
                                        contentScale = ContentScale.FillBounds,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }

                            if (showIcaoGuide && !showBeforeOriginal) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val guideColor = Color(0x8838BDF8)
                                    val eyeY = size.height * 0.42f
                                    drawLine(guideColor, Offset(0f, eyeY), Offset(size.width, eyeY), 1.5f)
                                    drawLine(guideColor, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), 1.5f)
                                    val ovalW = size.width * 0.56f
                                    val ovalH = size.height * 0.58f
                                    drawOval(
                                        color = guideColor,
                                        topLeft = Offset((size.width - ovalW) / 2f, size.height * 0.14f),
                                        size = Size(ovalW, ovalH),
                                        style = Stroke(width = 1.5f)
                                    )
                                }
                            }
                        }

                        // Clean non-overlapping top overlay row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = Color(0xCC0F172A),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, Color(0x33FFFFFF))
                            ) {
                                Text(
                                    text = if (showBeforeOriginal) "BEFORE" else "AFTER",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (showBeforeOriginal) Color(0xFFFBBF24) else Color.White,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                            Surface(
                                color = Color(0xB30F172A),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = "Hold photo for Before • Pinch zoom",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFCBD5E1),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }

                        // Compact bottom toggle chips
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = showBeforeOriginal,
                                onClick = { showBeforeOriginal = !showBeforeOriginal },
                                label = { Text(if (showBeforeOriginal) "Showing Before" else "Before / After", style = MaterialTheme.typography.labelSmall) },
                                leadingIcon = { Icon(Icons.Default.Compare, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                modifier = Modifier.testTag("editor_before_after_chip")
                            )
                            FilterChip(
                                selected = showIcaoGuide,
                                onClick = { showIcaoGuide = !showIcaoGuide },
                                label = { Text("Face Guide", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                // Single-line Category Selector Tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Crop & Face", "Light & Color", "Background").forEachIndexed { idx, label ->
                        FilterChip(
                            selected = activeTab == idx,
                            onClick = { activeTab = idx },
                            label = { Text(label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Compact Fixed Bottom Controls Dock
                Card(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    when (activeTab) {
                        0 -> {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilterChip(
                                        selected = cropSubMode == 0,
                                        onClick = { cropSubMode = 0 },
                                        label = { Text("Zoom & Move", maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                                    )
                                    FilterChip(
                                        selected = cropSubMode == 1,
                                        onClick = { cropSubMode = 1 },
                                        label = { Text("Tilt & Rotate", maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                                    )
                                    Spacer(modifier = Modifier.weight(1f))
                                    FilledTonalIconButton(
                                        onClick = { viewModel.runAutoFaceCentering(customer.id) },
                                        modifier = Modifier
                                            .size(34.dp)
                                            .testTag("editor_auto_face_button")
                                    ) {
                                        Icon(Icons.Default.FaceRetouchingNatural, contentDescription = "Auto face center", modifier = Modifier.size(18.dp))
                                    }
                                }

                                if (cropSubMode == 0) {
                                    EditorSliderRow(
                                        label = "Zoom",
                                        valueLabel = "${String.format("%.2f", params.zoom)}×",
                                        value = params.zoom,
                                        range = 0.8f..3.2f,
                                        showReset = abs(params.zoom - 1f) > 0.02f,
                                        onReset = { viewModel.updateCustomerEditParams(customer.id) { it.copy(zoom = 1f, panX = 0f, panY = 0f) } },
                                        onChange = { z -> viewModel.updateCustomerEditParams(customer.id) { it.copy(zoom = z) } }
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Nudge", style = MaterialTheme.typography.bodySmall)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            FilledTonalIconButton(onClick = {
                                                viewModel.updateCustomerEditParams(customer.id) { it.copy(panX = (it.panX - 0.04f).coerceIn(-1f, 1f)) }
                                            }, modifier = Modifier.size(34.dp)) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Move left", modifier = Modifier.size(18.dp)) }
                                            FilledTonalIconButton(onClick = {
                                                viewModel.updateCustomerEditParams(customer.id) { it.copy(panY = (it.panY - 0.04f).coerceIn(-1f, 1f)) }
                                            }, modifier = Modifier.size(34.dp)) { Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move up", modifier = Modifier.size(18.dp)) }
                                            FilledTonalIconButton(onClick = {
                                                viewModel.updateCustomerEditParams(customer.id) { it.copy(panY = (it.panY + 0.04f).coerceIn(-1f, 1f)) }
                                            }, modifier = Modifier.size(34.dp)) { Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move down", modifier = Modifier.size(18.dp)) }
                                            FilledTonalIconButton(onClick = {
                                                viewModel.updateCustomerEditParams(customer.id) { it.copy(panX = (it.panX + 0.04f).coerceIn(-1f, 1f)) }
                                            }, modifier = Modifier.size(34.dp)) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Move right", modifier = Modifier.size(18.dp)) }
                                        }
                                    }
                                } else {
                                    EditorSliderRow(
                                        label = "Straighten",
                                        valueLabel = "${params.rotationDegrees.roundToInt()}°",
                                        value = params.rotationDegrees,
                                        range = -45f..45f,
                                        showReset = abs(params.rotationDegrees) > 0.5f,
                                        onReset = { viewModel.updateCustomerEditParams(customer.id) { it.copy(rotationDegrees = 0f) } },
                                        onChange = { deg -> viewModel.updateCustomerEditParams(customer.id) { it.copy(rotationDegrees = deg) } }
                                    )
                                    FilledTonalButton(
                                        onClick = {
                                            viewModel.updateCustomerEditParams(customer.id) { it.copy(quarterTurns = (it.quarterTurns + 1) % 4) }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(36.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Rotate 90° (${params.quarterTurns * 90}°)", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }

                        1 -> {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(PhotoLightTool.entries) { tool ->
                                        FilterChip(
                                            selected = activeLightTool == tool,
                                            onClick = { activeLightTool = tool },
                                            label = { Text(tool.label, maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                                when (activeLightTool) {
                                    PhotoLightTool.BRIGHTNESS -> EditorSliderRow(
                                        label = "Brightness",
                                        valueLabel = "${(params.brightness * 100).roundToInt()}%",
                                        value = params.brightness,
                                        range = -0.35f..0.35f,
                                        showReset = abs(params.brightness) > 0.005f,
                                        onReset = { viewModel.updateCustomerEditParams(customer.id) { it.copy(brightness = 0f) } },
                                        onChange = { v -> viewModel.updateCustomerEditParams(customer.id) { it.copy(brightness = v) } }
                                    )
                                    PhotoLightTool.CONTRAST -> EditorSliderRow(
                                        label = "Contrast",
                                        valueLabel = "${(params.contrast * 100).roundToInt()}%",
                                        value = params.contrast,
                                        range = 0.65f..1.45f,
                                        showReset = abs(params.contrast - 1f) > 0.01f,
                                        onReset = { viewModel.updateCustomerEditParams(customer.id) { it.copy(contrast = 1f) } },
                                        onChange = { v -> viewModel.updateCustomerEditParams(customer.id) { it.copy(contrast = v) } }
                                    )
                                    PhotoLightTool.SATURATION -> EditorSliderRow(
                                        label = "Saturation",
                                        valueLabel = "${(params.saturation * 100).roundToInt()}%",
                                        value = params.saturation,
                                        range = 0.5f..1.4f,
                                        showReset = abs(params.saturation - 1f) > 0.01f,
                                        onReset = { viewModel.updateCustomerEditParams(customer.id) { it.copy(saturation = 1f) } },
                                        onChange = { v -> viewModel.updateCustomerEditParams(customer.id) { it.copy(saturation = v) } }
                                    )
                                    PhotoLightTool.WARMTH -> EditorSliderRow(
                                        label = "Color Balance (Cool ↔ Warm)",
                                        valueLabel = "${(params.warmth * 100).roundToInt()}%",
                                        value = params.warmth,
                                        range = -0.25f..0.25f,
                                        showReset = abs(params.warmth) > 0.005f,
                                        onReset = { viewModel.updateCustomerEditParams(customer.id) { it.copy(warmth = 0f) } },
                                        onChange = { v -> viewModel.updateCustomerEditParams(customer.id) { it.copy(warmth = v) } }
                                    )
                                }
                            }
                        }

                        2 -> {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Studio Background Color", style = MaterialTheme.typography.titleSmall)
                                    Switch(
                                        checked = params.backgroundEditEnabled,
                                        onCheckedChange = { on ->
                                            viewModel.updateCustomerEditParams(customer.id) { it.copy(backgroundEditEnabled = on) }
                                        }
                                    )
                                }
                                if (params.backgroundEditEnabled) {
                                    ColorSwatchRow(
                                        selectedColorArgb = params.backgroundColorArgb,
                                        onSelectColor = { c ->
                                            viewModel.updateCustomerEditParams(customer.id) { it.copy(backgroundColorArgb = c) }
                                        },
                                        colors = listOf(
                                            "Pure White" to 0xFFFFFFFFL,
                                            "Off-White" to 0xFFF4F6F9L,
                                            "Passport Blue" to 0xFFDCEEFBL,
                                            "Sky Blue" to 0xFF60A5FAL,
                                            "Studio Grey" to 0xFFE2E8F0L,
                                            "Visa Red" to 0xFFDC2626L
                                        )
                                    )
                                    EditorSliderRow(
                                        label = "Edge Tolerance",
                                        valueLabel = "${(params.backgroundTolerance * 100).roundToInt()}%",
                                        value = params.backgroundTolerance,
                                        range = 0.06f..0.40f,
                                        onChange = { tol ->
                                            viewModel.updateCustomerEditParams(customer.id) { it.copy(backgroundTolerance = tol) }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    showReset: Boolean = false,
    onReset: () -> Unit = {},
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(valueLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                if (showReset) {
                    IconButton(onClick = onReset, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Default.RestartAlt,
                            contentDescription = "Reset $label",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.height(34.dp)
        )
    }
}
