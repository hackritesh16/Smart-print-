package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.unit.dp
import com.example.core.imaging.PhotoEditProcessor
import com.example.core.units.UnitConverter
import com.example.ui.components.ColorSwatchRow
import com.example.ui.viewmodel.SmartIdUiState
import com.example.ui.viewmodel.SmartIdViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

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
    val aspectRatio = (targetW / targetH).toFloat().coerceIn(0.35f, 2.5f)
    val params = customer.editParams

    var showBeforeOriginal by remember { mutableStateOf(false) }
    var showIcaoGuide by remember { mutableStateOf(true) }
    var activeTab by remember { mutableStateOf(0) } // 0 = Crop & Face, 1 = Light & Color, 2 = Background
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // Load source bitmap once for fast live preview rendering
    var sourceBitmap by remember(customer.imagePath) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(customer.imagePath) {
        val loaded = withContext(Dispatchers.IO) {
            PhotoEditProcessor.decodeSampledBitmap(customer.imagePath, 1080)
        }
        val old = sourceBitmap
        sourceBitmap = loaded
        if (old != null && !old.isRecycled) old.recycle()
    }

    LaunchedEffect(sourceBitmap, params, aspectRatio, showBeforeOriginal) {
        val src = sourceBitmap ?: return@LaunchedEffect
        val rendered = withContext(Dispatchers.Default) {
            val outH = 540
            val outW = (outH * aspectRatio).roundToInt().coerceIn(180, 900)
            PhotoEditProcessor.renderEditedPhoto(
                source = src,
                outputWidthPx = outW,
                outputHeightPx = outH,
                params = params,
                ignoreEditsForBeforeView = showBeforeOriginal
            )
        }
        val old = previewBitmap
        previewBitmap = rendered
        if (old != null && !old.isRecycled) old.recycle()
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
            Surface(tonalElevation = 4.dp) {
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
                    Text("Apply Non-Destructive Edits")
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Interactive Crop Frame Canvas
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1621)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .height(270.dp)
                                    .aspectRatio(aspectRatio)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White)
                                    .pointerInput(customer.id) {
                                        detectTransformGestures { _, pan, zoomChange, _ ->
                                            viewModel.updateCustomerEditParams(customer.id) { cur ->
                                                val nextZoom = (cur.zoom * zoomChange).coerceIn(0.8f, 3.5f)
                                                val nextPanX = (cur.panX + pan.x / (size.width * 0.5f)).coerceIn(-1f, 1f)
                                                val nextPanY = (cur.panY + pan.y / (size.height * 0.5f)).coerceIn(-1f, 1f)
                                                cur.copy(zoom = nextZoom, panX = nextPanX, panY = nextPanY)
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

                                // Optional ICAO head/eye alignment guide
                                if (showIcaoGuide && !showBeforeOriginal) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val guideColor = Color(0x8838BDF8)
                                        // Eye line (~42% from top)
                                        val eyeY = size.height * 0.42f
                                        drawLine(guideColor, Offset(0f, eyeY), Offset(size.width, eyeY), 1.5f)
                                        // Center vertical axis
                                        drawLine(guideColor, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), 1.5f)
                                        // Head oval reference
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

                                // Before/After Pill Tag
                                Surface(
                                    color = Color(0xBB0F172A),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(6.dp)
                                ) {
                                    Text(
                                        text = if (showBeforeOriginal) "BEFORE (ORIGINAL)" else "AFTER (EDITED)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                            ) {
                                FilterChip(
                                    selected = showBeforeOriginal,
                                    onClick = { showBeforeOriginal = !showBeforeOriginal },
                                    label = { Text(if (showBeforeOriginal) "Showing Before" else "Before / After") },
                                    leadingIcon = {
                                        Icon(Icons.Default.Compare, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    modifier = Modifier.testTag("editor_before_after_chip")
                                )
                                FilterChip(
                                    selected = showIcaoGuide,
                                    onClick = { showIcaoGuide = !showIcaoGuide },
                                    label = { Text("Face Guide") }
                                )
                            }
                        }
                    }
                }

                // Category Selector Tabs
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Crop & Face", "Light & Color", "Background").forEachIndexed { idx, label ->
                            FilterChip(
                                selected = activeTab == idx,
                                onClick = { activeTab = idx },
                                label = { Text(label) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                when (activeTab) {
                    0 -> {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Auto Face-Centering", style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "Offline framing suggestion only — never alters facial features",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = params.autoFaceCenteringEnabled,
                                            onCheckedChange = { enabled ->
                                                viewModel.updateCustomerEditParams(customer.id) {
                                                    it.copy(autoFaceCenteringEnabled = enabled)
                                                }
                                            }
                                        )
                                    }

                                    if (params.autoFaceCenteringEnabled) {
                                        FilledTonalButton(
                                            onClick = { viewModel.runAutoFaceCentering(customer.id) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("editor_auto_face_button")
                                        ) {
                                            Icon(Icons.Default.FaceRetouchingNatural, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Suggest Auto Face Centering")
                                        }
                                    }

                                    EditorSliderRow(
                                        label = "Zoom",
                                        valueLabel = "${String.format("%.2f", params.zoom)}×",
                                        value = params.zoom,
                                        range = 0.8f..3.2f,
                                        onChange = { z -> viewModel.updateCustomerEditParams(customer.id) { it.copy(zoom = z) } }
                                    )

                                    // Manual Nudge Controls (Up/Down/Left/Right)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Move Position", style = MaterialTheme.typography.bodyMedium)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            FilledTonalIconButton(onClick = {
                                                viewModel.updateCustomerEditParams(customer.id) {
                                                    it.copy(panX = (it.panX - 0.04f).coerceIn(-1f, 1f))
                                                }
                                            }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Move left") }
                                            FilledTonalIconButton(onClick = {
                                                viewModel.updateCustomerEditParams(customer.id) {
                                                    it.copy(panY = (it.panY - 0.04f).coerceIn(-1f, 1f))
                                                }
                                            }) { Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move up") }
                                            FilledTonalIconButton(onClick = {
                                                viewModel.updateCustomerEditParams(customer.id) {
                                                    it.copy(panY = (it.panY + 0.04f).coerceIn(-1f, 1f))
                                                }
                                            }) { Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move down") }
                                            FilledTonalIconButton(onClick = {
                                                viewModel.updateCustomerEditParams(customer.id) {
                                                    it.copy(panX = (it.panX + 0.04f).coerceIn(-1f, 1f))
                                                }
                                            }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Move right") }
                                        }
                                    }

                                    EditorSliderRow(
                                        label = "Straighten",
                                        valueLabel = "${params.rotationDegrees.roundToInt()}°",
                                        value = params.rotationDegrees,
                                        range = -45f..45f,
                                        onChange = { deg ->
                                            viewModel.updateCustomerEditParams(customer.id) { it.copy(rotationDegrees = deg) }
                                        }
                                    )

                                    FilledTonalButton(
                                        onClick = {
                                            viewModel.updateCustomerEditParams(customer.id) {
                                                it.copy(quarterTurns = (it.quarterTurns + 1) % 4)
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Rotate 90° Clockwise (${params.quarterTurns * 90}°)")
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        "Natural Tone & Color Correction",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    EditorSliderRow(
                                        label = "Brightness",
                                        valueLabel = "${(params.brightness * 100).roundToInt()}%",
                                        value = params.brightness,
                                        range = -0.35f..0.35f,
                                        onChange = { v -> viewModel.updateCustomerEditParams(customer.id) { it.copy(brightness = v) } }
                                    )
                                    EditorSliderRow(
                                        label = "Contrast",
                                        valueLabel = "${(params.contrast * 100).roundToInt()}%",
                                        value = params.contrast,
                                        range = 0.65f..1.45f,
                                        onChange = { v -> viewModel.updateCustomerEditParams(customer.id) { it.copy(contrast = v) } }
                                    )
                                    EditorSliderRow(
                                        label = "Saturation",
                                        valueLabel = "${(params.saturation * 100).roundToInt()}%",
                                        value = params.saturation,
                                        range = 0.5f..1.4f,
                                        onChange = { v -> viewModel.updateCustomerEditParams(customer.id) { it.copy(saturation = v) } }
                                    )
                                    EditorSliderRow(
                                        label = "Color Balance (Cool ↔ Warm)",
                                        valueLabel = "${(params.warmth * 100).roundToInt()}",
                                        value = params.warmth,
                                        range = -0.25f..0.25f,
                                        onChange = { v -> viewModel.updateCustomerEditParams(customer.id) { it.copy(warmth = v) } }
                                    )
                                }
                            }
                        }
                    }

                    2 -> {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Studio Background Color", style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "Optional offline perimeter backdrop tint for plain studio walls",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = params.backgroundEditEnabled,
                                            onCheckedChange = { on ->
                                                viewModel.updateCustomerEditParams(customer.id) {
                                                    it.copy(backgroundEditEnabled = on)
                                                }
                                            }
                                        )
                                    }

                                    if (params.backgroundEditEnabled) {
                                        ColorSwatchRow(
                                            selectedColorArgb = params.backgroundColorArgb,
                                            onSelectColor = { c ->
                                                viewModel.updateCustomerEditParams(customer.id) {
                                                    it.copy(backgroundColorArgb = c)
                                                }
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
                                                viewModel.updateCustomerEditParams(customer.id) {
                                                    it.copy(backgroundTolerance = tol)
                                                }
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
}

@Composable
private fun EditorSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(valueLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range
        )
    }
}
