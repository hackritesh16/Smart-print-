package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.material.icons.filled.DoneAll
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.core.imaging.PhotoEditProcessor
import com.example.core.scanner.DocCornerPoint
import com.example.core.scanner.DocQuad
import com.example.core.scanner.DocumentFilterMode
import com.example.core.scanner.DocumentImageProcessor
import com.example.ui.viewmodel.DocumentScannerUiState
import com.example.ui.viewmodel.DocumentScannerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class DocEnhanceTool(val label: String) {
    BRIGHTNESS("Bright"),
    CONTRAST("Contrast"),
    SHADOW("Shadow"),
    SHARPNESS("Sharp"),
    WHITE_BALANCE("WB")
}

private fun DocumentFilterMode.shortLabel(): String = when (this) {
    DocumentFilterMode.ORIGINAL -> "Original"
    DocumentFilterMode.COLOR_ENHANCED -> "Color"
    DocumentFilterMode.GRAYSCALE -> "Grayscale"
    DocumentFilterMode.BLACK_WHITE -> "B&W"
}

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

    var editTab by remember { mutableIntStateOf(0) } // 0 = Crop & Rotate, 1 = Enhance
    var activeTool by remember { mutableStateOf(DocEnhanceTool.BRIGHTNESS) }
    var showBeforeOriginal by remember { mutableStateOf(false) }
    var isAdjustingTilt by remember { mutableStateOf(false) }
    var previewScale by remember(activeDoc.id, editTab) { mutableFloatStateOf(1f) }
    var previewOffset by remember(activeDoc.id, editTab) { mutableStateOf(Offset.Zero) }
    var previewViewport by remember { mutableStateOf(IntSize.Zero) }
    val scope = rememberCoroutineScope()

    // Load source bitmap once per selected page; let GC reclaim old bitmaps to avoid recycled-canvas crashes
    var sourceBmp by remember(activeDoc.sourceImagePath) { mutableStateOf<Bitmap?>(null) }
    var enhancedBmp by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(activeDoc.sourceImagePath) {
        val loaded = withContext(Dispatchers.IO) {
            PhotoEditProcessor.decodeSampledBitmap(activeDoc.sourceImagePath, 1080)
        }
        sourceBmp = loaded
    }

    // Debounced rendering for Tab 1 (Enhance) and live Straighten Tilt preview on Tab 0
    LaunchedEffect(
        sourceBmp,
        activeDoc.quad,
        activeDoc.rotationQuarterTurns,
        activeDoc.straightenDegrees,
        activeDoc.enhanceParams,
        showBeforeOriginal,
        editTab,
        isAdjustingTilt
    ) {
        val src = sourceBmp ?: return@LaunchedEffect
        val needsRenderedPreview = (editTab == 1) || isAdjustingTilt
        if (!needsRenderedPreview) return@LaunchedEffect
        delay(40)
        val rendered = withContext(Dispatchers.Default) {
            DocumentImageProcessor.renderScannedDocument(
                source = src,
                page = activeDoc,
                maxLongEdgePx = if (isAdjustingTilt) 640 else 820,
                ignoreEnhancementForBeforeView = showBeforeOriginal || isAdjustingTilt
            )
        }
        enhancedBmp = rendered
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
                        onClick = {
                            previewScale = 1f
                            previewOffset = Offset.Zero
                            viewModel.resetDocumentEdits(activeDoc.id)
                        },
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
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (editTab == 0) {
                        OutlinedButton(
                            onClick = { editTab = 1 },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("doc_scan_preview_enhance_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Enhance", maxLines = 1)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { editTab = 0 },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Edit Corners", maxLines = 1)
                        }
                    }
                    Button(
                        onClick = onProceedToCombine,
                        modifier = Modifier
                            .weight(1.2f)
                            .height(48.dp)
                            .testTag("doc_scan_apply_combine_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Combine on A4", maxLines = 1)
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Compact Page Switcher Strip
                if (uiState.documents.size > 1) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(uiState.documents, key = { it.id }) { page ->
                            FilterChip(
                                selected = page.id == activeDoc.id,
                                onClick = { viewModel.selectDocument(page.id) },
                                label = { Text(page.label, maxLines = 1) }
                            )
                        }
                    }
                }

                // Compact Orientation Suggestion Banner (user-overridable)
                val sug = activeDoc.orientationSuggestion
                if (sug != null && !sug.dismissed) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("doc_orientation_suggestion_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Looks rotated? Rotate manually or apply ${sug.suggestedDegrees}°.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            TextButton(
                                onClick = { viewModel.dismissOrientationSuggestion(activeDoc.id) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("Keep", style = MaterialTheme.typography.labelSmall)
                            }
                            Button(
                                onClick = { viewModel.applyOrientationSuggestion(activeDoc.id) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text("Apply ${sug.suggestedDegrees}°", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // Single-line Mode Tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = editTab == 0,
                        onClick = { editTab = 0 },
                        label = {
                            Text("Crop & Rotate", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        },
                        leadingIcon = { Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("doc_tab_corners")
                    )
                    FilterChip(
                        selected = editTab == 1,
                        onClick = { editTab = 1 },
                        label = {
                            Text("Enhance", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        },
                        leadingIcon = { Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("doc_tab_filters")
                    )
                }

                // PINNED PREVIEW CANVAS — ALWAYS visible while adjusting sliders/controls!
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1621)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    if (editTab == 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val preview = enhancedBmp
                            if (isAdjustingTilt && preview != null && !preview.isRecycled) {
                                Image(
                                    bitmap = preview.asImageBitmap(),
                                    contentDescription = "Live tilt straighten preview",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(6.dp))
                                )
                                Surface(
                                    color = Color(0xCC0F172A),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(4.dp)
                                ) {
                                    Text(
                                        text = "TILT ${String.format("%.1f", activeDoc.straightenDegrees)}°",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            } else {
                                val src = sourceBmp
                                if (src != null && !src.isRecycled) {
                                    val turns = ((activeDoc.rotationQuarterTurns % 4) + 4) % 4
                                    val displayW = if (turns % 2 != 0) src.height.toFloat() else src.width.toFloat()
                                    val displayH = if (turns % 2 != 0) src.width.toFloat() else src.height.toFloat()
                                    val aspect = (displayW / displayH.coerceAtLeast(1f)).coerceIn(0.45f, 2.2f)
                                    FourCornerQuadEditor(
                                        bitmap = src,
                                        quad = activeDoc.quad,
                                        rotationQuarterTurns = turns,
                                        onQuadChange = { viewModel.updateDocumentQuad(activeDoc.id, it) },
                                        modifier = Modifier.aspectRatio(aspect, matchHeightConstraintsFirst = true)
                                    )
                                }
                            }
                        }
                    } else {
                        // Tab 1: Snapseed-style hold-for-before + pinch-to-zoom + double-tap zoom
                        val latestScale by rememberUpdatedState(previewScale)
                        val latestOffset by rememberUpdatedState(previewOffset)
                        val latestViewport by rememberUpdatedState(previewViewport)

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clipToBounds()
                                .onSizeChanged { previewViewport = it }
                                .pointerInput(activeDoc.id) {
                                    val touchSlop = viewConfiguration.touchSlop
                                    var lastTapUpTime = 0L
                                    var lastTapPos = Offset.Zero

                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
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

                                                if (pressed.size >= 2) {
                                                    if (!multiTouch) {
                                                        multiTouch = true
                                                        holdJob.cancel()
                                                        if (holdingBefore) {
                                                            holdingBefore = false
                                                            showBeforeOriginal = false
                                                        }
                                                    }
                                                    val zoom = event.calculateZoom()
                                                    val pan = event.calculatePan()
                                                    event.changes.forEach { it.consume() }
                                                    val nextScale = (latestScale * zoom).coerceIn(1f, 4f)
                                                    val maxX = (latestViewport.width * (nextScale - 1f)) / 2f
                                                    val maxY = (latestViewport.height * (nextScale - 1f)) / 2f
                                                    previewScale = nextScale
                                                    previewOffset = if (nextScale <= 1.02f) {
                                                        Offset.Zero
                                                    } else {
                                                        Offset(
                                                            (latestOffset.x + pan.x).coerceIn(-maxX, maxX),
                                                            (latestOffset.y + pan.y).coerceIn(-maxY, maxY)
                                                        )
                                                    }
                                                } else {
                                                    val p = pressed.first()
                                                    val dist = hypot(p.position.x - downPos.x, p.position.y - downPos.y)
                                                    if (dist > touchSlop) {
                                                        moved = true
                                                        holdJob.cancel()
                                                        if (holdingBefore) {
                                                            holdingBefore = false
                                                            showBeforeOriginal = false
                                                        }
                                                    }
                                                    if (moved && latestScale > 1.02f) {
                                                        val pan = event.calculatePan()
                                                        event.changes.forEach { it.consume() }
                                                        val maxX = (latestViewport.width * (latestScale - 1f)) / 2f
                                                        val maxY = (latestViewport.height * (latestScale - 1f)) / 2f
                                                        previewOffset = Offset(
                                                            (latestOffset.x + pan.x).coerceIn(-maxX, maxX),
                                                            (latestOffset.y + pan.y).coerceIn(-maxY, maxY)
                                                        )
                                                    }
                                                }
                                            }
                                            // Double-tap toggles 1x <-> 2.2x zoom
                                            if (!moved && !multiTouch && !holdingBefore) {
                                                val now = System.currentTimeMillis()
                                                if (now - lastTapUpTime < 300 && hypot(downPos.x - lastTapPos.x, downPos.y - lastTapPos.y) < 72f) {
                                                    previewScale = if (latestScale > 1.2f) 1f else 2.2f
                                                    previewOffset = Offset.Zero
                                                    lastTapUpTime = 0L
                                                } else {
                                                    lastTapUpTime = now
                                                    lastTapPos = downPos
                                                }
                                            }
                                        } finally {
                                            holdJob.cancel()
                                            if (holdingBefore) {
                                                showBeforeOriginal = false
                                            }
                                        }
                                    }
                                }
                        ) {
                            val preview = enhancedBmp
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = 34.dp, bottom = 46.dp, start = 12.dp, end = 12.dp)
                                    .graphicsLayer(
                                        scaleX = previewScale,
                                        scaleY = previewScale,
                                        translationX = previewOffset.x,
                                        translationY = previewOffset.y
                                    ),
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
                            }

                            // Clean non-overlapping top status overlay
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.TopCenter)
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = if (showBeforeOriginal) Color(0xDD1E293B) else Color(0xCC0F172A),
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, Color(0x33FFFFFF))
                                ) {
                                    Text(
                                        text = if (showBeforeOriginal) "BEFORE" else activeDoc.enhanceParams.filterMode.shortLabel().uppercase(),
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
                                        text = if (previewScale > 1.05f) "${String.format("%.1f", previewScale)}× • Double-tap reset" else "Hold image for Before",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFCBD5E1),
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            // Bottom Before/After quick toggle chip
                            FilterChip(
                                selected = showBeforeOriginal,
                                onClick = { showBeforeOriginal = !showBeforeOriginal },
                                label = {
                                    Text(
                                        if (showBeforeOriginal) "Showing Before" else "Before / After",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                leadingIcon = { Icon(Icons.Default.Compare, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 6.dp)
                                    .testTag("doc_before_after_chip")
                            )
                        }
                    }
                }

                // COMPACT PINNED CONTROLS DOCK (Image stays visible above!)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    if (editTab == 0) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = { viewModel.rotateDocument(activeDoc.id, -1) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .testTag("doc_rotate_left_button"),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.RotateLeft, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("90° L", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                }
                                FilledTonalButton(
                                    onClick = { viewModel.rotateDocument(activeDoc.id, 1) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .testTag("doc_rotate_right_button"),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("90° R", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                }
                                FilledTonalButton(
                                    onClick = { viewModel.rotateDocument(activeDoc.id, 2) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .testTag("doc_rotate_180_button"),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.FlipCameraAndroid, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("180°", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                }
                            }

                            DocSliderRow(
                                label = "Straighten Tilt",
                                valueText = "${String.format("%.1f", activeDoc.straightenDegrees)}°",
                                value = activeDoc.straightenDegrees,
                                range = -15f..15f,
                                showReset = abs(activeDoc.straightenDegrees) > 0.05f,
                                onReset = { viewModel.updateStraighten(activeDoc.id, 0f) },
                                onChange = {
                                    isAdjustingTilt = true
                                    viewModel.updateStraighten(activeDoc.id, it)
                                },
                                onChangeFinished = { isAdjustingTilt = false }
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { viewModel.redetectDocumentEdges(activeDoc.id) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) { Text("Auto Detect", style = MaterialTheme.typography.labelMedium, maxLines = 1) }
                                OutlinedButton(
                                    onClick = { viewModel.updateDocumentQuad(activeDoc.id, DocQuad.FULL_FRAME) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) { Text("Full Frame", style = MaterialTheme.typography.labelMedium, maxLines = 1) }
                            }
                        }
                    } else {
                        val p = activeDoc.enhanceParams
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Compact filter mode row + Apply to All
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LazyRow(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    items(DocumentFilterMode.entries) { mode ->
                                        FilterChip(
                                            selected = p.filterMode == mode,
                                            onClick = { viewModel.updateFilterMode(activeDoc.id, mode) },
                                            label = { Text(mode.shortLabel(), maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                                            modifier = Modifier.testTag("doc_filter_${mode.name.lowercase()}")
                                        )
                                    }
                                }
                                if (uiState.documents.size > 1) {
                                    FilledTonalButton(
                                        onClick = { viewModel.applyFilterToAllDocuments(p.filterMode) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.height(32.dp)
                                    ) {
                                        Icon(Icons.Default.DoneAll, contentDescription = "Apply filter to all pages", modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("All", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                    }
                                }
                            }

                            // Snapseed-style single-active-tool strip
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(DocEnhanceTool.entries) { tool ->
                                    FilterChip(
                                        selected = activeTool == tool,
                                        onClick = { activeTool = tool },
                                        label = { Text(tool.label, maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }

                            // Active tool slider only — keeps image preview HUGE!
                            when (activeTool) {
                                DocEnhanceTool.BRIGHTNESS -> DocSliderRow(
                                    label = "Brightness",
                                    valueText = "${(p.brightness * 100).roundToInt()}%",
                                    value = p.brightness,
                                    range = -0.35f..0.35f,
                                    showReset = abs(p.brightness) > 0.005f,
                                    onReset = { viewModel.updateEnhanceParams(activeDoc.id) { it.copy(brightness = 0f) } },
                                    onChange = { v -> viewModel.updateEnhanceParams(activeDoc.id) { it.copy(brightness = v) } }
                                )
                                DocEnhanceTool.CONTRAST -> DocSliderRow(
                                    label = "Contrast",
                                    valueText = "${(p.contrast * 100).roundToInt()}%",
                                    value = p.contrast,
                                    range = 0.6f..1.8f,
                                    showReset = abs(p.contrast - 1.08f) > 0.01f,
                                    onReset = { viewModel.updateEnhanceParams(activeDoc.id) { it.copy(contrast = 1.08f) } },
                                    onChange = { v -> viewModel.updateEnhanceParams(activeDoc.id) { it.copy(contrast = v) } }
                                )
                                DocEnhanceTool.SHADOW -> DocSliderRow(
                                    label = "Shadow Correction",
                                    valueText = "${(p.shadowCorrection * 100).roundToInt()}%",
                                    value = p.shadowCorrection,
                                    range = 0f..1f,
                                    showReset = abs(p.shadowCorrection - 0.25f) > 0.01f,
                                    onReset = { viewModel.updateEnhanceParams(activeDoc.id) { it.copy(shadowCorrection = 0.25f) } },
                                    onChange = { v -> viewModel.updateEnhanceParams(activeDoc.id) { it.copy(shadowCorrection = v) } }
                                )
                                DocEnhanceTool.SHARPNESS -> DocSliderRow(
                                    label = "Sharpness",
                                    valueText = "${(p.sharpness * 100).roundToInt()}%",
                                    value = p.sharpness,
                                    range = 0f..1f,
                                    showReset = abs(p.sharpness - 0.25f) > 0.01f,
                                    onReset = { viewModel.updateEnhanceParams(activeDoc.id) { it.copy(sharpness = 0.25f) } },
                                    onChange = { v -> viewModel.updateEnhanceParams(activeDoc.id) { it.copy(sharpness = v) } }
                                )
                                DocEnhanceTool.WHITE_BALANCE -> DocSliderRow(
                                    label = "White Balance",
                                    valueText = "${(p.whiteBalance * 100).roundToInt()}%",
                                    value = p.whiteBalance,
                                    range = -0.3f..0.3f,
                                    showReset = abs(p.whiteBalance) > 0.005f,
                                    onReset = { viewModel.updateEnhanceParams(activeDoc.id) { it.copy(whiteBalance = 0f) } },
                                    onChange = { v -> viewModel.updateEnhanceParams(activeDoc.id) { it.copy(whiteBalance = v) } }
                                )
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
    showReset: Boolean = false,
    onReset: () -> Unit = {},
    onChange: (Float) -> Unit,
    onChangeFinished: (() -> Unit)? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(valueText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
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
            onValueChangeFinished = onChangeFinished,
            valueRange = range,
            modifier = Modifier.height(34.dp)
        )
    }
}
