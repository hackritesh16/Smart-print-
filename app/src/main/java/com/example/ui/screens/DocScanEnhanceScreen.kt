package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.core.imaging.PhotoEditProcessor
import com.example.core.scanner.DocCornerPoint
import com.example.core.scanner.DocQuad
import com.example.core.scanner.DocumentFilterMode
import com.example.core.scanner.DocumentImageProcessor
import com.example.ui.viewmodel.DocumentScannerUiState
import com.example.ui.viewmodel.DocumentScannerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocScanEnhanceScreen(
    uiState: DocumentScannerUiState,
    viewModel: DocumentScannerViewModel,
    onBack: () -> Unit,
    onProceedToCombine: () -> Unit
) {
    val activeDoc = uiState.activeDocument
    if (activeDoc == null) {
        onBack()
        return
    }

    var editTab by remember { mutableIntStateOf(0) } // 0 = Corners & Rotate, 1 = Filters & Enhance
    var showBeforeOriginal by remember { mutableStateOf(false) }

    // Load original source bitmap once per selected page
    var sourceBmp by remember(activeDoc.sourceImagePath) { mutableStateOf<Bitmap?>(null) }
    var enhancedBmp by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(activeDoc.sourceImagePath) {
        val loaded = withContext(Dispatchers.IO) {
            PhotoEditProcessor.decodeSampledBitmap(activeDoc.sourceImagePath, 1080)
        }
        val old = sourceBmp
        sourceBmp = loaded
        if (old != null && !old.isRecycled) old.recycle()
    }

    LaunchedEffect(
        sourceBmp,
        activeDoc.quad,
        activeDoc.rotationQuarterTurns,
        activeDoc.straightenDegrees,
        activeDoc.enhanceParams,
        showBeforeOriginal,
        editTab
    ) {
        val src = sourceBmp ?: return@LaunchedEffect
        if (editTab == 0) return@LaunchedEffect // Tab 0 shows raw image + draggable 4 corners
        val rendered = withContext(Dispatchers.Default) {
            DocumentImageProcessor.renderScannedDocument(
                source = src,
                page = activeDoc,
                maxLongEdgePx = 760,
                ignoreEnhancementForBeforeView = showBeforeOriginal
            )
        }
        val old = enhancedBmp
        enhancedBmp = rendered
        if (old != null && !old.isRecycled) old.recycle()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Scan & Enhance", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "${activeDoc.label} • ${activeDoc.enhanceParams.filterMode.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("doc_scan_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = { viewModel.resetDocumentEdits(activeDoc.id) },
                        modifier = Modifier.testTag("doc_scan_reset_button")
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (editTab == 0) {
                        OutlinedButton(
                            onClick = { editTab = 1 },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("doc_scan_preview_enhance_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Enhance")
                        }
                    } else {
                        OutlinedButton(
                            onClick = { editTab = 0 },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Edit Corners")
                        }
                    }
                    Button(
                        onClick = onProceedToCombine,
                        modifier = Modifier
                            .weight(1.2f)
                            .height(50.dp)
                            .testTag("doc_scan_apply_combine_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Combine on A4")
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Page Switcher Strip
                if (uiState.documents.size > 1) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(uiState.documents, key = { it.id }) { page ->
                                FilterChip(
                                    selected = page.id == activeDoc.id,
                                    onClick = { viewModel.selectDocument(page.id) },
                                    label = { Text(page.label) }
                                )
                            }
                        }
                    }
                }

                // Uncertain Orientation Confirmation Banner (always user-overridable!)
                val sug = activeDoc.orientationSuggestion
                if (sug != null && !sug.dismissed) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("doc_orientation_suggestion_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = sug.reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { viewModel.dismissOrientationSuggestion(activeDoc.id) }) {
                                    Text("Keep")
                                }
                                Button(
                                    onClick = { viewModel.applyOrientationSuggestion(activeDoc.id) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("Apply ${sug.suggestedDegrees}°")
                                }
                            }
                        }
                    }
                }

                // Mode Tabs: 4-Corner Crop vs Rectified Filter Preview
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = editTab == 0,
                            onClick = { editTab = 0 },
                            label = { Text("1. Corners & Orientation") },
                            leadingIcon = { Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("doc_tab_corners")
                        )
                        FilterChip(
                            selected = editTab == 1,
                            onClick = { editTab = 1 },
                            label = { Text("2. Filter & Clarity") },
                            leadingIcon = { Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("doc_tab_filters")
                        )
                    }
                }

                // Interactive Preview Card
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1621)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (editTab == 0) {
                                val src = sourceBmp
                                if (src != null && !src.isRecycled) {
                                    val turns = ((activeDoc.rotationQuarterTurns % 4) + 4) % 4
                                    val displayW = if (turns % 2 != 0) src.height.toFloat() else src.width.toFloat()
                                    val displayH = if (turns % 2 != 0) src.width.toFloat() else src.height.toFloat()
                                    val aspect = (displayW / displayH.coerceAtLeast(1f)).coerceIn(0.45f, 2.2f)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(310.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        FourCornerQuadEditor(
                                            bitmap = src,
                                            quad = activeDoc.quad,
                                            rotationQuarterTurns = turns,
                                            onQuadChange = { viewModel.updateDocumentQuad(activeDoc.id, it) },
                                            modifier = Modifier.aspectRatio(aspect, matchHeightConstraintsFirst = true)
                                        )
                                    }
                                }
                                Text(
                                    text = activeDoc.detectionMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCBD5E1)
                                )
                            } else {
                                val preview = enhancedBmp
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(310.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (preview != null && !preview.isRecycled) {
                                        Image(
                                            bitmap = preview.asImageBitmap(),
                                            contentDescription = "Rectified and enhanced document preview",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(6.dp))
                                        )
                                    }
                                    Surface(
                                        color = Color(0xCC0F172A),
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(4.dp)
                                    ) {
                                        Text(
                                            text = if (showBeforeOriginal) "BEFORE (UNENHANCED)" else "AFTER (${activeDoc.enhanceParams.filterMode.label.uppercase()})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                FilterChip(
                                    selected = showBeforeOriginal,
                                    onClick = { showBeforeOriginal = !showBeforeOriginal },
                                    label = { Text(if (showBeforeOriginal) "Showing Original" else "Before / After Comparison") },
                                    leadingIcon = { Icon(Icons.Default.Compare, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    modifier = Modifier.testTag("doc_before_after_chip")
                                )
                            }
                        }
                    }
                }

                // Controls Panel for Active Tab
                if (editTab == 0) {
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
                                Text("Orientation & Straighten", style = MaterialTheme.typography.titleSmall)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = { viewModel.rotateDocument(activeDoc.id, -1) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("doc_rotate_left_button"),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.RotateLeft, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("90° L")
                                    }
                                    FilledTonalButton(
                                        onClick = { viewModel.rotateDocument(activeDoc.id, 1) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("doc_rotate_right_button"),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("90° R")
                                    }
                                    FilledTonalButton(
                                        onClick = { viewModel.rotateDocument(activeDoc.id, 2) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("doc_rotate_180_button"),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                                    ) {
                                        Icon(Icons.Default.FlipCameraAndroid, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("180°")
                                    }
                                }

                                DocSliderRow(
                                    label = "Straighten Tilt",
                                    valueText = "${String.format("%.1f", activeDoc.straightenDegrees)}°",
                                    value = activeDoc.straightenDegrees,
                                    range = -15f..15f,
                                    onChange = { viewModel.updateStraighten(activeDoc.id, it) }
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { viewModel.redetectDocumentEdges(activeDoc.id) },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Auto Detect Edges") }
                                    OutlinedButton(
                                        onClick = { viewModel.updateDocumentQuad(activeDoc.id, DocQuad.FULL_FRAME) },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Full Frame") }
                                }
                            }
                        }
                    }
                } else {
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
                                Text("Scan Enhancement Mode", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Preserves every original handwritten stroke, seal, and printed character.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(DocumentFilterMode.entries) { mode ->
                                        FilterChip(
                                            selected = activeDoc.enhanceParams.filterMode == mode,
                                            onClick = { viewModel.updateFilterMode(activeDoc.id, mode) },
                                            label = { Text(mode.label) },
                                            modifier = Modifier.testTag("doc_filter_${mode.name.lowercase()}")
                                        )
                                    }
                                }

                                val p = activeDoc.enhanceParams
                                DocSliderRow("Brightness", "${(p.brightness * 100).roundToInt()}%", p.brightness, -0.35f..0.35f) { v ->
                                    viewModel.updateEnhanceParams(activeDoc.id) { it.copy(brightness = v) }
                                }
                                DocSliderRow("Contrast", "${(p.contrast * 100).roundToInt()}%", p.contrast, 0.6f..1.8f) { v ->
                                    viewModel.updateEnhanceParams(activeDoc.id) { it.copy(contrast = v) }
                                }
                                DocSliderRow("Shadow Correction", "${(p.shadowCorrection * 100).roundToInt()}%", p.shadowCorrection, 0f..1f) { v ->
                                    viewModel.updateEnhanceParams(activeDoc.id) { it.copy(shadowCorrection = v) }
                                }
                                DocSliderRow("Sharpness", "${(p.sharpness * 100).roundToInt()}%", p.sharpness, 0f..1f) { v ->
                                    viewModel.updateEnhanceParams(activeDoc.id) { it.copy(sharpness = v) }
                                }
                                DocSliderRow("White Balance", "${(p.whiteBalance * 100).roundToInt()}", p.whiteBalance, -0.3f..0.3f) { v ->
                                    viewModel.updateEnhanceParams(activeDoc.id) { it.copy(whiteBalance = v) }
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
private fun FourCornerQuadEditor(
    bitmap: Bitmap,
    quad: DocQuad,
    rotationQuarterTurns: Int,
    onQuadChange: (DocQuad) -> Unit,
    modifier: Modifier = Modifier
) {
    val turns = ((rotationQuarterTurns % 4) + 4) % 4
    val latestTurns by rememberUpdatedState(turns)
    val latestOnQuadChange by rememberUpdatedState(onQuadChange)
    var activeCorner by remember(turns) { mutableIntStateOf(-1) } // 0=TL,1=TR,2=BR,3=BL
    var currentDisplayQuad by remember(quad, turns) { mutableStateOf(quad.rotatedClockwise(turns)) }

    Box(modifier = modifier) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Document edge editor",
            contentScale = ContentScale.FillBounds,
            modifier = Modifier
                .fillMaxSize()
                .layout { measurable, constraints ->
                    val w = constraints.maxWidth
                    val h = constraints.maxHeight
                    val swap = turns % 2 != 0
                    val childW = (if (swap) h else w).coerceAtLeast(0)
                    val childH = (if (swap) w else h).coerceAtLeast(0)
                    val placeable = measurable.measure(Constraints.fixed(childW, childH))
                    layout(w, h) {
                        placeable.place((w - childW) / 2, (h - childH) / 2)
                    }
                }
                .graphicsLayer {
                    rotationZ = turns * 90f
                }
        )
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(turns) {
                    detectDragGestures(
                        onDragStart = { start ->
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val corners = listOf(
                                Offset(currentDisplayQuad.topLeft.x * w, currentDisplayQuad.topLeft.y * h),
                                Offset(currentDisplayQuad.topRight.x * w, currentDisplayQuad.topRight.y * h),
                                Offset(currentDisplayQuad.bottomRight.x * w, currentDisplayQuad.bottomRight.y * h),
                                Offset(currentDisplayQuad.bottomLeft.x * w, currentDisplayQuad.bottomLeft.y * h)
                            )
                            var bestIdx = -1
                            var bestDist = 72.dp.toPx()
                            corners.forEachIndexed { idx, pt ->
                                val d = hypot(pt.x - start.x, pt.y - start.y)
                                if (d < bestDist) {
                                    bestDist = d
                                    bestIdx = idx
                                }
                            }
                            activeCorner = bestIdx
                        },
                        onDragEnd = { activeCorner = -1 },
                        onDragCancel = { activeCorner = -1 },
                        onDrag = { change, dragAmount ->
                            if (activeCorner < 0) return@detectDragGestures
                            change.consume()
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val dx = dragAmount.x / w
                            val dy = dragAmount.y / h
                            fun clampPt(pt: DocCornerPoint) = DocCornerPoint(
                                (pt.x + dx).coerceIn(0.01f, 0.99f),
                                (pt.y + dy).coerceIn(0.01f, 0.99f)
                            )
                            val nextDisplay = when (activeCorner) {
                                0 -> currentDisplayQuad.copy(topLeft = clampPt(currentDisplayQuad.topLeft))
                                1 -> currentDisplayQuad.copy(topRight = clampPt(currentDisplayQuad.topRight))
                                2 -> currentDisplayQuad.copy(bottomRight = clampPt(currentDisplayQuad.bottomRight))
                                3 -> currentDisplayQuad.copy(bottomLeft = clampPt(currentDisplayQuad.bottomLeft))
                                else -> currentDisplayQuad
                            }
                            currentDisplayQuad = nextDisplay
                            latestOnQuadChange(nextDisplay.unrotatedClockwise(latestTurns))
                        }
                    )
                }
        ) {
            val tl = Offset(currentDisplayQuad.topLeft.x * size.width, currentDisplayQuad.topLeft.y * size.height)
            val tr = Offset(currentDisplayQuad.topRight.x * size.width, currentDisplayQuad.topRight.y * size.height)
            val br = Offset(currentDisplayQuad.bottomRight.x * size.width, currentDisplayQuad.bottomRight.y * size.height)
            val bl = Offset(currentDisplayQuad.bottomLeft.x * size.width, currentDisplayQuad.bottomLeft.y * size.height)

            val path = Path().apply {
                moveTo(tl.x, tl.y)
                lineTo(tr.x, tr.y)
                lineTo(br.x, br.y)
                lineTo(bl.x, bl.y)
                close()
            }
            drawPath(path, color = Color(0x2238BDF8))
            drawPath(path, color = Color(0xFF38BDF8), style = Stroke(width = 2.5.dp.toPx()))

            listOf(tl, tr, br, bl).forEachIndexed { idx, pt ->
                val radius = if (idx == activeCorner) 13.dp.toPx() else 10.dp.toPx()
                drawCircle(color = Color.White, radius = radius, center = pt)
                drawCircle(color = Color(0xFF0061A4), radius = radius - 2.5.dp.toPx(), center = pt)
            }
        }
    }
}

@Composable
private fun DocSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range
        )
    }
}
