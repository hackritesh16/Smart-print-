package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.FaceRetouchingNatural
import androidx.compose.material.icons.filled.FilterCenterFocus
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.imaging.OfflineAiBackgroundRemover
import com.example.core.imaging.PhotoEditProcessor
import com.example.core.imaging.SegmentationMask
import com.example.core.model.PhotoEditParams
import com.example.core.units.UnitConverter
import com.example.ui.components.AuroraGlassBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassIconCircle
import com.example.ui.components.NeonGradientButton
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DarkOnSurface
import com.example.ui.theme.DarkOnSurfaceVariant
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonElectricBlue
import com.example.ui.theme.NeonPurple
import com.example.ui.viewmodel.SmartIdUiState
import com.example.ui.viewmodel.SmartIdViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class EditorTool(
    val label: String,
    val icon: ImageVector,
    val tag: String
) {
    CROP("Crop", Icons.Default.Crop, "editor_tool_crop"),
    POSITION("Position", Icons.Default.OpenWith, "editor_tool_position"),
    ZOOM("Zoom", Icons.Default.ZoomIn, "editor_tool_zoom"),
    ROTATE("Rotate", Icons.AutoMirrored.Filled.RotateRight, "editor_tool_rotate"),
    LIGHT("Light", Icons.Default.LightMode, "editor_tool_light"),
    COLOR("Color", Icons.Default.Palette, "editor_tool_color"),
    CONTRAST("Contrast", Icons.Default.Contrast, "editor_tool_contrast"),
    BACKGROUND("Background", Icons.Default.Wallpaper, "editor_tool_background")
}

private val STUDIO_BG_SWATCHES = listOf(
    "White" to 0xFFFFFFFFL,
    "Blue" to 0xFF2563EBL,
    "Passport" to 0xFFDCEEFBL,
    "Red" to 0xFFDC2626L,
    "Green" to 0xFF16A34AL,
    "Off-White" to 0xFFF4F6F9L,
    "Grey" to 0xFFE2E8F0L
)

private val EditorPanelSurfaceBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xD6101B42),
        Color(0xE80A112F)
    )
)

private val EditorPanelBorderBrush = Brush.linearGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.42f),
        NeonCyan.copy(alpha = 0.28f),
        NeonPurple.copy(alpha = 0.30f),
        Color.White.copy(alpha = 0.20f)
    )
)

@Composable
fun PhotoEditorScreen(
    customerId: String,
    uiState: SmartIdUiState,
    viewModel: SmartIdViewModel,
    onBack: () -> Unit
) {
    val customer = uiState.customers.firstOrNull { it.id == customerId } ?: uiState.activeCustomer
    LaunchedEffect(customer == null) {
        if (customer == null) {
            onBack()
        }
    }
    if (customer == null) {
        return
    }

    val targetW = if (customer.useCustomSize) customer.customWidthMm else uiState.config.photoWidthMm
    val targetH = if (customer.useCustomSize) customer.customHeightMm else uiState.config.photoHeightMm
    val aspectRatio = PhotoEditProcessor.computeAspectRatio(targetW, targetH)
    val dimLabel = UnitConverter.formatDimensions(targetW, targetH, uiState.config.displayUnit)

    val context = LocalContext.current
    var feedbackBanner by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        OfflineAiBackgroundRemover.ensureInitialized(context)
    }

    // Local draft state + Undo/Redo history stack (60/120fps, zero global recomposition).
    val initialParams = remember(customer.id) { customer.editParams }
    var draftParams by remember(customer.id) { mutableStateOf(customer.editParams) }
    var undoStack by remember(customer.id) { mutableStateOf<List<PhotoEditParams>>(emptyList()) }
    var redoStack by remember(customer.id) { mutableStateOf<List<PhotoEditParams>>(emptyList()) }
    val pushUndoSnapshot: (PhotoEditParams) -> Unit = { prev ->
        if (undoStack.lastOrNull() != prev) {
            undoStack = (undoStack + prev).takeLast(30)
            redoStack = emptyList()
        }
    }
    val applyDiscreteEdit: (PhotoEditParams) -> Unit = { next ->
        if (next != draftParams) {
            pushUndoSnapshot(draftParams)
            draftParams = next
        }
    }
    val performUndo: () -> Unit = {
        if (undoStack.isNotEmpty()) {
            val prev = undoStack.last()
            undoStack = undoStack.dropLast(1)
            redoStack = (redoStack + draftParams).takeLast(30)
            draftParams = prev
            feedbackBanner = "Undid last edit"
        }
    }
    val performRedo: () -> Unit = {
        if (redoStack.isNotEmpty()) {
            val next = redoStack.last()
            redoStack = redoStack.dropLast(1)
            undoStack = (undoStack + draftParams).takeLast(30)
            draftParams = next
            feedbackBanner = "Redid edit"
        }
    }
    val hasUnsavedChanges = draftParams != initialParams

    var activeTool by remember { mutableStateOf(EditorTool.CROP) }
    var showBeforeOriginal by remember { mutableStateOf(false) }
    var showFaceGuide by remember { mutableStateOf(true) }
    var isInteracting by remember { mutableStateOf(false) }
    var isDetectingFace by remember { mutableStateOf(false) }
    var isProcessingBg by remember { mutableStateOf(false) }
    var isAiRunning by remember { mutableStateOf(false) }
    var aiStatusText by remember(customer.imagePath) { mutableStateOf("AI Offline • Ready") }
    var aiMask by remember(customer.imagePath) { mutableStateOf<SegmentationMask?>(OfflineAiBackgroundRemover.getCachedMask(customer.imagePath)) }
    var showCustomColorDialog by remember { mutableStateOf(false) }
    var isApplyingDone by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    // Two-tier preview bitmaps:
    // 1) sourceBitmap (~960px max) for crisp, low-RAM live GPU preview.
    // 2) bgBaseBitmap (~640px max) lazily scaled only if background replacement is enabled.
    // 3) bgPreviewBitmap updated ONLY when background settings change (cached AI mask means
    //    color & edge adjustments recomposite in ~5-12ms without re-running inference!).
    var sourceBitmap by remember(customer.imagePath) { mutableStateOf<Bitmap?>(null) }
    var bgBaseBitmap by remember(customer.imagePath) { mutableStateOf<Bitmap?>(null) }
    var bgPreviewBitmap by remember(customer.imagePath) { mutableStateOf<Bitmap?>(null) }
    var hadBgEnabled by remember(customer.imagePath) { mutableStateOf(false) }
    var frameSizePx by remember { mutableStateOf(IntSize.Zero) }

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val doubleTapMaxDistPx = with(density) { 48.dp.toPx() }
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapOffset by remember { mutableStateOf(Offset.Zero) }

    // Decode preview source bitmap once per photo path.
    LaunchedEffect(customer.imagePath) {
        val loaded = withContext(Dispatchers.IO) {
            PhotoEditProcessor.decodeSampledBitmap(
                filePath = customer.imagePath,
                maxDimensionPx = PhotoEditProcessor.EDITOR_PREVIEW_SOURCE_MAX_PX
            )
        }
        sourceBitmap = loaded
        bgBaseBitmap = null
        bgPreviewBitmap = null
    }

    // Recompute offline AI background cutout (or classic flood-fill) when background settings change.
    // The MediaPipe segmentation mask is cached per photo so color/edge tweaks are instant!
    LaunchedEffect(
        sourceBitmap,
        draftParams.backgroundEditEnabled,
        draftParams.useAiBackgroundRemoval,
        draftParams.backgroundColorArgb,
        draftParams.aiCutoutSensitivity,
        draftParams.backgroundEdgeFeather,
        draftParams.backgroundTolerance
    ) {
        val src = sourceBitmap ?: return@LaunchedEffect
        if (!draftParams.backgroundEditEnabled) {
            bgPreviewBitmap = null
            isProcessingBg = false
            isAiRunning = false
            hadBgEnabled = false
            return@LaunchedEffect
        }

        val wasAlreadyEnabled = hadBgEnabled
        hadBgEnabled = true
        isProcessingBg = true
        if (wasAlreadyEnabled) {
            delay(50)
        }

        val base = bgBaseBitmap ?: withContext(Dispatchers.Default) {
            PhotoEditProcessor.downscaleForPreview(
                src,
                PhotoEditProcessor.EDITOR_BG_PREVIEW_MAX_PX
            )
        }.also { scaled -> bgBaseBitmap = scaled }

        val replaced = if (draftParams.useAiBackgroundRemoval) {
            var activeMask = aiMask
            if (activeMask == null) {
                isAiRunning = true
                aiStatusText = "AI segmenting offline…"
                val segResult = OfflineAiBackgroundRemover.segmentPhoto(context, customer.imagePath, src)
                isAiRunning = false
                activeMask = segResult.getOrNull()
                if (activeMask != null) {
                    aiMask = activeMask
                    aiStatusText = "AI Cutout • Offline Ready"
                } else {
                    aiStatusText = "Classic fallback active"
                }
            } else {
                aiStatusText = "AI Cutout • Cached"
            }

            withContext(Dispatchers.Default) {
                ensureActive()
                if (activeMask != null) {
                    OfflineAiBackgroundRemover.applyAiBackgroundReplacement(
                        source = base,
                        mask = activeMask,
                        targetColorArgb = draftParams.backgroundColorArgb.toInt(),
                        cutoutThreshold = draftParams.aiCutoutSensitivity,
                        edgeFeather = draftParams.backgroundEdgeFeather
                    )
                } else {
                    PhotoEditProcessor.renderBackgroundReplacedBitmap(
                        source = base,
                        targetColor = draftParams.backgroundColorArgb.toInt(),
                        tolerance = draftParams.backgroundTolerance
                    )
                }
            }
        } else {
            aiStatusText = "Classic Flood-Fill"
            withContext(Dispatchers.Default) {
                ensureActive()
                PhotoEditProcessor.renderBackgroundReplacedBitmap(
                    source = base,
                    targetColor = draftParams.backgroundColorArgb.toInt(),
                    tolerance = draftParams.backgroundTolerance
                )
            }
        }
        bgPreviewBitmap = replaced
        isProcessingBg = false
    }

    // Auto-dismiss transient feedback toast banner.
    LaunchedEffect(feedbackBanner) {
        if (feedbackBanner != null) {
            delay(2600)
            feedbackBanner = null
        }
    }

    val saveAndFinish: () -> Unit = saveBlock@{
        if (isApplyingDone) return@saveBlock
        val finalParams = draftParams
        isApplyingDone = true
        scope.launch {
            viewModel.updateCustomerEditParams(customer.id) { finalParams }
            // Run high-quality render verification off the main thread when Done is tapped.
            val renderOk = withContext(Dispatchers.Default) {
                val (hqW, hqH) = PhotoEditProcessor.computeHighQualityRenderSize(
                    targetWidthMm = targetW,
                    targetHeightMm = targetH,
                    dpi = 300.0,
                    maxDimensionPx = PhotoEditProcessor.EDITOR_HQ_RENDER_MAX_PX
                )
                val decodeCap = (maxOf(hqW, hqH) * 2).coerceIn(1080, 2560)
                val hqSource = PhotoEditProcessor.decodeSampledBitmap(customer.imagePath, decodeCap)
                    ?: return@withContext false
                var hqResult: Bitmap? = null
                try {
                    hqResult = PhotoEditProcessor.renderEditedPhoto(
                        source = hqSource,
                        outputWidthPx = hqW,
                        outputHeightPx = hqH,
                        params = finalParams,
                        imagePath = customer.imagePath,
                        precomputedAiMask = aiMask
                    )
                    true
                } finally {
                    if (hqResult != null && !hqResult.isRecycled) hqResult.recycle()
                    if (!hqSource.isRecycled) hqSource.recycle()
                }
            }
            isApplyingDone = false
            if (!renderOk) {
                feedbackBanner = "Could not verify high-res photo file — edits saved."
            }
            onBack()
        }
    }

    val handleBack: () -> Unit = {
        if (hasUnsavedChanges && !isApplyingDone) {
            showDiscardDialog = true
        } else if (!isApplyingDone) {
            onBack()
        }
    }

    val runAutoFace: () -> Unit = faceBlock@{
        if (isDetectingFace) return@faceBlock
        isDetectingFace = true
        scope.launch {
            val suggestion = PhotoEditProcessor.detectAndSuggestFaceCentering(
                filePath = customer.imagePath,
                targetAspect = aspectRatio
            )
            if (suggestion.detected) {
                applyDiscreteEdit(
                    draftParams.copy(
                        zoom = suggestion.suggestedZoom.coerceIn(PhotoEditProcessor.MIN_ZOOM, PhotoEditProcessor.MAX_ZOOM),
                        panX = suggestion.suggestedPanX.coerceIn(PhotoEditProcessor.MIN_PAN, PhotoEditProcessor.MAX_PAN),
                        panY = suggestion.suggestedPanY.coerceIn(PhotoEditProcessor.MIN_PAN, PhotoEditProcessor.MAX_PAN),
                        autoFaceCenteringEnabled = true,
                        faceDetected = true
                    )
                )
            }
            feedbackBanner = suggestion.message
            isDetectingFace = false
        }
    }

    BackHandler(enabled = hasUnsavedChanges && !isApplyingDone) {
        showDiscardDialog = true
    }

    // Reusable native Paint & Matrix for zero-allocation 60/120fps canvas rendering.
    val drawMatrix = remember { Matrix() }
    val drawPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val activeColorFilter = remember(
        draftParams.brightness,
        draftParams.contrast,
        draftParams.saturation,
        draftParams.warmth
    ) {
        ColorMatrixColorFilter(PhotoEditProcessor.buildColorMatrix(draftParams))
    }
    val currentDraft by rememberUpdatedState(draftParams)
    val currentFrameSize by rememberUpdatedState(frameSizePx)
    val normalizedQuarterTurns = ((draftParams.quarterTurns % 4) + 4) % 4
    val totalAngleDeg = (normalizedQuarterTurns * 90 + draftParams.rotationDegrees.roundToInt()) % 360

    AuroraGlassBackground(isDark = true) {
        CompositionLocalProvider(LocalContentColor provides DarkOnSurface) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 1. TOP BAR — Back, Photo Editor title, Reset
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassIconCircle(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        onClick = handleBack,
                        tint = DarkOnSurface,
                        modifier = Modifier.testTag("editor_back_button")
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Photo Editor",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 18.sp,
                            color = DarkOnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${customer.label} • $dimLabel",
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            color = NeonCyan.copy(alpha = 0.90f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Compact Undo / Redo buttons
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        val canUndo = undoStack.isNotEmpty() && !isApplyingDone
                        val canRedo = redoStack.isNotEmpty() && !isApplyingDone
                        IconButton(
                            onClick = performUndo,
                            enabled = canUndo,
                            modifier = Modifier.size(34.dp).testTag("editor_undo_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Undo",
                                tint = if (canUndo) DarkOnSurface else DarkOnSurface.copy(alpha = 0.30f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(
                            onClick = performRedo,
                            enabled = canRedo,
                            modifier = Modifier.size(34.dp).testTag("editor_redo_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Redo,
                                contentDescription = "Redo",
                                tint = if (canRedo) DarkOnSurface else DarkOnSurface.copy(alpha = 0.30f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    val resetEnabled = draftParams.isModified && !isApplyingDone
                    val resetAlpha by animateFloatAsState(
                        targetValue = if (resetEnabled) 1f else 0.45f,
                        label = "resetAlpha"
                    )
                    Surface(
                        onClick = {
                            if (resetEnabled) {
                                applyDiscreteEdit(
                                    PhotoEditParams(
                                        autoFaceCenteringEnabled = draftParams.autoFaceCenteringEnabled
                                    )
                                )
                                showBeforeOriginal = false
                                feedbackBanner = "Photo edits reset to original."
                            }
                        },
                        enabled = resetEnabled,
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.12f * resetAlpha),
                        border = BorderStroke(
                            1.dp,
                            if (resetEnabled) NeonPurple.copy(alpha = 0.48f) else Color.White.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("editor_reset_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.RestartAlt,
                                contentDescription = "Reset all edits",
                                tint = DarkOnSurface.copy(alpha = resetAlpha),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Reset",
                                fontFamily = BodyFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.5.sp,
                                color = DarkOnSurface.copy(alpha = resetAlpha)
                            )
                        }
                    }
                }

                // 2. FULL-SCREEN PHOTO CANVAS — maximum screen space!
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 820.dp)
                        .clipToBounds()
                        .pointerInput(customer.id) {
                            val touchSlop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val downPos = down.position
                                val downTime = System.currentTimeMillis()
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
                                            isInteracting = true
                                            holdJob.cancel()
                                            if (holdingBefore) {
                                                holdingBefore = false
                                                showBeforeOriginal = false
                                            }
                                        } else if (!moved) {
                                            val dist = hypot(
                                                pressed.first().position.x - downPos.x,
                                                pressed.first().position.y - downPos.y
                                            )
                                            if (dist > touchSlop) {
                                                moved = true
                                                isInteracting = true
                                                holdJob.cancel()
                                                if (holdingBefore) {
                                                    holdingBefore = false
                                                    showBeforeOriginal = false
                                                }
                                            }
                                        }

                                        if (moved || multiTouch) {
                                            event.changes.forEach { it.consume() }
                                            val refW = (currentFrameSize.width.takeIf { it > 0 } ?: size.width) * 0.5f
                                            val refH = (currentFrameSize.height.takeIf { it > 0 } ?: size.height) * 0.5f
                                            val cur = currentDraft
                                            val nextZoom = (cur.zoom * zoomChange).coerceIn(
                                                PhotoEditProcessor.MIN_ZOOM,
                                                PhotoEditProcessor.MAX_ZOOM
                                            )
                                            val nextPanX = (cur.panX + pan.x / refW.coerceAtLeast(1f)).coerceIn(
                                                PhotoEditProcessor.MIN_PAN,
                                                PhotoEditProcessor.MAX_PAN
                                            )
                                            val nextPanY = (cur.panY + pan.y / refH.coerceAtLeast(1f)).coerceIn(
                                                PhotoEditProcessor.MIN_PAN,
                                                PhotoEditProcessor.MAX_PAN
                                            )
                                            draftParams = cur.copy(
                                                zoom = nextZoom,
                                                panX = nextPanX,
                                                panY = nextPanY
                                            )
                                        }
                                    }

                                    // Detect clean double-tap to quickly toggle 1.0x <-> 1.6x zoom.
                                    if (!moved && !multiTouch && !holdingBefore) {
                                        val now = System.currentTimeMillis()
                                        val tapElapsed = now - lastTapTimeMs
                                        val tapDist = hypot(downPos.x - lastTapOffset.x, downPos.y - lastTapOffset.y)
                                        if (downTime - lastTapTimeMs <= 320L && tapElapsed <= 420L && tapDist <= doubleTapMaxDistPx) {
                                            val cur = currentDraft
                                            draftParams = if (cur.zoom > 1.2f) {
                                                cur.copy(zoom = 1.0f, panX = 0f, panY = 0f)
                                            } else {
                                                cur.copy(zoom = 1.6f)
                                            }
                                            lastTapTimeMs = 0L
                                        } else {
                                            lastTapTimeMs = now
                                            lastTapOffset = downPos
                                        }
                                    }
                                } finally {
                                    holdJob.cancel()
                                    isInteracting = false
                                    if (holdingBefore) {
                                        showBeforeOriginal = false
                                    }
                                }
                            }
                        }
                ) {
                    // Exact aspect-ratio photo frame centered with maximum vertical/horizontal room.
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxSize()
                            .padding(top = 42.dp, bottom = 32.dp, start = 14.dp, end = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .aspectRatio(aspectRatio, matchHeightConstraintsFirst = true)
                                .shadow(
                                    elevation = 22.dp,
                                    shape = RoundedCornerShape(10.dp),
                                    ambientColor = Color.Black,
                                    spotColor = NeonElectricBlue.copy(alpha = 0.45f)
                                )
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White)
                                .onSizeChanged { frameSizePx = it }
                        ) {
                            val bmpToDraw = when {
                                showBeforeOriginal -> sourceBitmap
                                draftParams.backgroundEditEnabled && bgPreviewBitmap != null -> bgPreviewBitmap
                                else -> sourceBitmap
                            }

                            if (bmpToDraw != null && !bmpToDraw.isRecycled) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width.roundToInt().coerceAtLeast(1)
                                    val h = size.height.roundToInt().coerceAtLeast(1)
                                    val renderParams = if (showBeforeOriginal) PhotoEditParams() else draftParams

                                    PhotoEditProcessor.buildImageTransformMatrix(
                                        srcWidth = bmpToDraw.width,
                                        srcHeight = bmpToDraw.height,
                                        outputWidth = w,
                                        outputHeight = h,
                                        params = renderParams,
                                        outMatrix = drawMatrix
                                    )
                                    drawPaint.colorFilter = if (showBeforeOriginal) null else activeColorFilter

                                    drawIntoCanvas { canvas ->
                                        canvas.nativeCanvas.drawBitmap(bmpToDraw, drawMatrix, drawPaint)
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color(0xFF0E162E)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = NeonCyan,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }

                            // Contextual precision guides (hidden in Before view).
                            if (!showBeforeOriginal) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width
                                    val h = size.height
                                    val guideAlpha = if (isInteracting) 0.72f else 0.44f

                                    // Rule-of-thirds + corner brackets on Crop tool
                                    if (activeTool == EditorTool.CROP || (isInteracting && activeTool == EditorTool.ZOOM)) {
                                        val thirdLineColor = Color.White.copy(alpha = if (isInteracting) 0.45f else 0.28f)
                                        drawLine(thirdLineColor, Offset(w / 3f, 0f), Offset(w / 3f, h), 1.2f)
                                        drawLine(thirdLineColor, Offset(w * 2f / 3f, 0f), Offset(w * 2f / 3f, h), 1.2f)
                                        drawLine(thirdLineColor, Offset(0f, h / 3f), Offset(w, h / 3f), 1.2f)
                                        drawLine(thirdLineColor, Offset(0f, h * 2f / 3f), Offset(w, h * 2f / 3f), 1.2f)
                                    }

                                    // Leveling grid on Rotate tool
                                    if (activeTool == EditorTool.ROTATE) {
                                        val levelColor = NeonCyan.copy(alpha = if (isInteracting) 0.55f else 0.26f)
                                        val step = 5
                                        for (i in 1 until step) {
                                            val gy = h * i / step
                                            val gx = w * i / step
                                            drawLine(levelColor, Offset(0f, gy), Offset(w, gy), 1f)
                                            drawLine(levelColor, Offset(gx, 0f), Offset(gx, h), 1f)
                                        }
                                    }

                                    // Center snap crosshairs on Position tool or while dragging
                                    if (activeTool == EditorTool.POSITION || isInteracting) {
                                        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                                        val snapColor = if (abs(draftParams.panX) < 0.02f && abs(draftParams.panY) < 0.02f) {
                                            NeonCyan.copy(alpha = 0.85f)
                                        } else {
                                            NeonPurple.copy(alpha = guideAlpha)
                                        }
                                        drawLine(snapColor, Offset(w / 2f, 0f), Offset(w / 2f, h), 1.6f, pathEffect = dash)
                                        drawLine(snapColor, Offset(0f, h / 2f), Offset(w, h / 2f), 1.6f, pathEffect = dash)
                                    }

                                    // Optional ICAO Passport Face Guide overlay
                                    if (showFaceGuide) {
                                        val faceColor = NeonCyan.copy(alpha = if (isInteracting) 0.78f else 0.58f)
                                        val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                                        val eyeY = h * 0.42f
                                        drawLine(faceColor.copy(alpha = 0.55f), Offset(0f, eyeY), Offset(w, eyeY), 1.6f, pathEffect = dash)
                                        drawLine(faceColor.copy(alpha = 0.35f), Offset(w / 2f, 0f), Offset(w / 2f, h), 1.2f)
                                        val ovalW = w * 0.56f
                                        val ovalH = h * 0.58f
                                        drawOval(
                                            color = faceColor,
                                            topLeft = Offset((w - ovalW) / 2f, h * 0.14f),
                                            size = Size(ovalW, ovalH),
                                            style = Stroke(width = 2.0f)
                                        )
                                    }

                                    // Crisp corner crop brackets when Crop tool is selected
                                    if (activeTool == EditorTool.CROP) {
                                        val bLen = (minOf(w, h) * 0.09f).coerceIn(18f, 36f)
                                        val sw = 4.5f
                                        val bc = NeonCyan
                                        // Top-left
                                        drawLine(bc, Offset(sw / 2f, sw / 2f), Offset(bLen, sw / 2f), sw, cap = StrokeCap.Round)
                                        drawLine(bc, Offset(sw / 2f, sw / 2f), Offset(sw / 2f, bLen), sw, cap = StrokeCap.Round)
                                        // Top-right
                                        drawLine(bc, Offset(w - sw / 2f, sw / 2f), Offset(w - bLen, sw / 2f), sw, cap = StrokeCap.Round)
                                        drawLine(bc, Offset(w - sw / 2f, sw / 2f), Offset(w - sw / 2f, bLen), sw, cap = StrokeCap.Round)
                                        // Bottom-left
                                        drawLine(bc, Offset(sw / 2f, h - sw / 2f), Offset(bLen, h - sw / 2f), sw, cap = StrokeCap.Round)
                                        drawLine(bc, Offset(sw / 2f, h - sw / 2f), Offset(sw / 2f, h - bLen), sw, cap = StrokeCap.Round)
                                        // Bottom-right
                                        drawLine(bc, Offset(w - sw / 2f, h - sw / 2f), Offset(w - bLen, h - sw / 2f), sw, cap = StrokeCap.Round)
                                        drawLine(bc, Offset(w - sw / 2f, h - sw / 2f), Offset(w - sw / 2f, h - bLen), sw, cap = StrokeCap.Round)
                                    }
                                }
                            }
                        }
                    }

                    // Floating top overlay row: Status badge (left) + Face Guide & Before/After pills (right)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val badgeColor by animateColorAsState(
                            targetValue = if (showBeforeOriginal) Color(0xFFFBBF24) else NeonCyan,
                            label = "badgeColor"
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xB8080F2A),
                            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.50f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(badgeColor)
                                )
                                Text(
                                    text = if (showBeforeOriginal) "BEFORE" else "AFTER",
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.5.sp,
                                    color = badgeColor
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            EditorOverlayTogglePill(
                                label = "Face Guide",
                                icon = Icons.Default.FaceRetouchingNatural,
                                selected = showFaceGuide,
                                accent = NeonCyan,
                                onClick = { showFaceGuide = !showFaceGuide },
                                testTag = "editor_face_guide_chip"
                            )
                            EditorOverlayTogglePill(
                                label = if (showBeforeOriginal) "After" else "Before / After",
                                icon = Icons.Default.Compare,
                                selected = showBeforeOriginal,
                                accent = if (showBeforeOriginal) Color(0xFFFBBF24) else NeonPurple,
                                onClick = { showBeforeOriginal = !showBeforeOriginal },
                                testTag = "editor_before_after_chip"
                            )
                        }
                    }

                    // Transient feedback toast inside canvas (e.g., face detected / reset confirmation)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = feedbackBanner != null,
                        enter = fadeIn(tween(180)) + slideInVertically { -it / 2 },
                        exit = fadeOut(tween(180)) + slideOutVertically { -it / 2 },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 40.dp, start = 20.dp, end = 20.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xE00C173B),
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = feedbackBanner.orEmpty(),
                                fontFamily = BodyFontFamily,
                                fontSize = 12.sp,
                                color = DarkOnSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Minimal bottom canvas readout pill (live zoom / angle / gesture tip)
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xA6080F2A),
                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.18f)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${String.format(Locale.US, "%.2f", draftParams.zoom)}×",
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                color = if (abs(draftParams.zoom - 1f) > 0.01f) NeonCyan else DarkOnSurfaceVariant
                            )
                            Text("•", fontSize = 10.sp, color = Color.White.copy(alpha = 0.35f))
                            Text(
                                text = "${totalAngleDeg}°",
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                color = if (totalAngleDeg != 0) NeonPurple else DarkOnSurfaceVariant
                            )
                            if (isProcessingBg) {
                                Text("•", fontSize = 10.sp, color = Color.White.copy(alpha = 0.35f))
                                CircularProgressIndicator(
                                    color = NeonCyan,
                                    strokeWidth = 1.6.dp,
                                    modifier = Modifier.size(11.dp)
                                )
                            } else {
                                Text("•", fontSize = 10.sp, color = Color.White.copy(alpha = 0.35f))
                                Text(
                                    text = if (isInteracting) "Release to apply" else "Pinch • Drag • Hold",
                                    fontFamily = BodyFontFamily,
                                    fontSize = 10.5.sp,
                                    color = DarkOnSurfaceVariant.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }

                // 3. BOTTOM CONTEXTUAL PANEL + TOOL TOOLBAR + LARGE DONE BUTTON
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Contextual Adjustment Panel (shows ONLY selected tool!)
                    GlassCard(
                        shape = RoundedCornerShape(22.dp),
                        fillBrushOverride = EditorPanelSurfaceBrush,
                        borderBrush = EditorPanelBorderBrush,
                        borderWidth = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                    ) {
                        AnimatedContent(
                            targetState = activeTool,
                            transitionSpec = {
                                fadeIn(tween(170)) togetherWith fadeOut(tween(120))
                            },
                            label = "editorToolPanel"
                        ) { tool ->
                            when (tool) {
                                EditorTool.CROP -> CropControlPanel(
                                    dimLabel = dimLabel,
                                    params = draftParams,
                                    isDetectingFace = isDetectingFace,
                                    onAutoFace = runAutoFace,
                                    onZoomChange = { z -> draftParams = draftParams.copy(zoom = z) },
                                    onResetCrop = {
                                        draftParams = draftParams.copy(
                                            zoom = 1.0f,
                                            panX = 0f,
                                            panY = 0f,
                                            rotationDegrees = 0f,
                                            quarterTurns = 0
                                        )
                                    }
                                )

                                EditorTool.POSITION -> PositionControlPanel(
                                    params = draftParams,
                                    isDetectingFace = isDetectingFace,
                                    onChange = { draftParams = it },
                                    onAutoFace = runAutoFace
                                )

                                EditorTool.ZOOM -> ZoomControlPanel(
                                    params = draftParams,
                                    onZoomChange = { z -> draftParams = draftParams.copy(zoom = z) },
                                    onResetZoom = { draftParams = draftParams.copy(zoom = 1.0f, panX = 0f, panY = 0f) }
                                )

                                EditorTool.ROTATE -> RotateControlPanel(
                                    params = draftParams,
                                    onChange = { draftParams = it }
                                )

                                EditorTool.LIGHT -> LightControlPanel(
                                    params = draftParams,
                                    onBrightnessChange = { b -> draftParams = draftParams.copy(brightness = b) }
                                )

                                EditorTool.COLOR -> ColorControlPanel(
                                    params = draftParams,
                                    onChange = { draftParams = it }
                                )

                                EditorTool.CONTRAST -> ContrastControlPanel(
                                    params = draftParams,
                                    onContrastChange = { c -> draftParams = draftParams.copy(contrast = c) }
                                )

                                EditorTool.BACKGROUND -> BackgroundControlPanel(
                                    params = draftParams,
                                    isProcessing = isProcessingBg,
                                    isAiRunning = isAiRunning,
                                    aiStatusText = aiStatusText,
                                    onDiscreteChange = applyDiscreteEdit,
                                    onSliderChange = { draftParams = it },
                                    onOpenCustomColor = { showCustomColorDialog = true }
                                )
                            }
                        }
                    }

                    // Professional Icon + Label Bottom Toolbar
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp)
                    ) {
                        items(EditorTool.entries) { tool ->
                            EditorToolButton(
                                tool = tool,
                                selected = activeTool == tool,
                                hasAdjustment = isToolModified(tool, draftParams),
                                onClick = { activeTool = tool }
                            )
                        }
                    }

                    // Bottom-most Large Done Button
                    Box(modifier = Modifier.padding(bottom = 8.dp)) {
                        NeonGradientButton(
                            text = if (isApplyingDone) "Applying High Quality…" else "Done",
                            leadingIcon = if (isApplyingDone) null else Icons.Default.Check,
                            enabled = !isApplyingDone,
                            height = 50.dp,
                            onClick = saveAndFinish,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_done_button")
                        )
                        if (isApplyingDone) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(start = 24.dp)
                                    .size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCustomColorDialog) {
        CustomBackgroundColorDialog(
            initialColorArgb = draftParams.backgroundColorArgb,
            onDismiss = { showCustomColorDialog = false },
            onApply = { chosenArgb ->
                applyDiscreteEdit(
                    draftParams.copy(
                        backgroundEditEnabled = true,
                        backgroundColorArgb = chosenArgb
                    )
                )
                showCustomColorDialog = false
            }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = Color(0xFF0E183B),
            titleContentColor = DarkOnSurface,
            textContentColor = DarkOnSurfaceVariant,
            title = {
                Text(
                    "Unsaved Changes",
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    "You have unapplied adjustments on this photo. Do you want to save them before exiting?",
                    fontFamily = BodyFontFamily
                )
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onBack()
                    }
                ) {
                    Text("Discard", color = Color(0xFFFF8A93))
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { showDiscardDialog = false }) {
                        Text("Keep Editing", color = DarkOnSurfaceVariant)
                    }
                    TextButton(
                        onClick = {
                            showDiscardDialog = false
                            saveAndFinish()
                        }
                    ) {
                        Text("Save", color = NeonCyan, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        )
    }
}

private fun isToolModified(tool: EditorTool, params: PhotoEditParams): Boolean {
    return when (tool) {
        EditorTool.CROP -> abs(params.zoom - 1f) > 0.01f ||
            abs(params.panX) > 0.005f ||
            abs(params.panY) > 0.005f ||
            abs(params.rotationDegrees) > 0.2f ||
            params.quarterTurns % 4 != 0
        EditorTool.POSITION -> abs(params.panX) > 0.005f || abs(params.panY) > 0.005f
        EditorTool.ZOOM -> abs(params.zoom - 1f) > 0.01f
        EditorTool.ROTATE -> abs(params.rotationDegrees) > 0.2f || params.quarterTurns % 4 != 0
        EditorTool.LIGHT -> abs(params.brightness) > 0.005f
        EditorTool.COLOR -> abs(params.saturation - 1f) > 0.01f || abs(params.warmth) > 0.005f
        EditorTool.CONTRAST -> abs(params.contrast - 1f) > 0.01f
        EditorTool.BACKGROUND -> params.backgroundEditEnabled
    }
}

@Composable
private fun EditorOverlayTogglePill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val bg by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.22f) else Color(0xA6080F2A),
        label = "pillBg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.20f),
        label = "pillBorder"
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = Modifier
            .height(32.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accent else DarkOnSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                fontFamily = BodyFontFamily,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 11.5.sp,
                color = if (selected) DarkOnSurface else DarkOnSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun EditorToolButton(
    tool: EditorTool,
    selected: Boolean,
    hasAdjustment: Boolean,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.04f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "toolScale"
    )
    val iconTint by animateColorAsState(
        targetValue = if (selected) NeonCyan else DarkOnSurfaceVariant.copy(alpha = 0.85f),
        label = "toolIconTint"
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) DarkOnSurface else DarkOnSurfaceVariant.copy(alpha = 0.82f),
        label = "toolLabelColor"
    )

    Column(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .width(68.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) {
                    Brush.linearGradient(
                        listOf(
                            NeonCyan.copy(alpha = 0.24f),
                            NeonPurple.copy(alpha = 0.22f)
                        )
                    )
                } else {
                    Brush.linearGradient(listOf(Color.White.copy(alpha = 0.05f), Color.White.copy(alpha = 0.03f)))
                }
            )
            .border(
                width = if (selected) 1.15.dp else 0.7.dp,
                brush = if (selected) {
                    Brush.linearGradient(listOf(NeonCyan.copy(alpha = 0.82f), NeonPurple.copy(alpha = 0.75f)))
                } else {
                    Brush.linearGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.08f)))
                },
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag(tool.tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Icon(
                imageVector = tool.icon,
                contentDescription = tool.label,
                tint = iconTint,
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .size(20.dp)
            )
            if (hasAdjustment) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (selected) NeonCyan else NeonPurple)
                )
            }
        }
        Text(
            text = tool.label,
            fontFamily = BodyFontFamily,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            fontSize = 10.5.sp,
            color = labelColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun CropControlPanel(
    dimLabel: String,
    params: PhotoEditParams,
    isDetectingFace: Boolean,
    onAutoFace: () -> Unit,
    onZoomChange: (Float) -> Unit,
    onResetCrop: () -> Unit
) {
    Column(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Crop & Frame",
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    color = DarkOnSurface
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = NeonCyan.copy(alpha = 0.14f),
                    border = BorderStroke(0.8.dp, NeonCyan.copy(alpha = 0.42f))
                ) {
                    Text(
                        text = dimLabel,
                        fontFamily = MonoFontFamily,
                        fontSize = 10.5.sp,
                        color = NeonCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            if (isToolModified(EditorTool.CROP, params)) {
                Text(
                    text = "Reset Crop",
                    fontFamily = BodyFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.5.sp,
                    color = NeonPurple,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onResetCrop)
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }

        StudioSlider(
            label = "Crop Scale",
            valueLabel = "${String.format(Locale.US, "%.2f", params.zoom)}×",
            value = params.zoom,
            range = PhotoEditProcessor.MIN_ZOOM..PhotoEditProcessor.MAX_ZOOM,
            neutralValue = 1.0f,
            showReset = abs(params.zoom - 1.0f) > 0.01f,
            onReset = { onZoomChange(1.0f) },
            onChange = onZoomChange
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PanelActionPill(
                label = if (isDetectingFace) "Detecting…" else "Auto Face Center",
                icon = Icons.Default.FaceRetouchingNatural,
                accent = NeonCyan,
                isLoading = isDetectingFace,
                onClick = onAutoFace,
                modifier = Modifier
                    .weight(1f)
                    .testTag("editor_auto_face_button")
            )
            PanelActionPill(
                label = "Fill 1.0×",
                icon = Icons.Default.FilterCenterFocus,
                accent = NeonPurple,
                onClick = onResetCrop,
                modifier = Modifier.weight(0.62f)
            )
        }
    }
}

@Composable
private fun PositionControlPanel(
    params: PhotoEditParams,
    isDetectingFace: Boolean,
    onChange: (PhotoEditParams) -> Unit,
    onAutoFace: () -> Unit
) {
    Column(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StudioSlider(
            label = "Horizontal (X)",
            valueLabel = "${(params.panX * 100).roundToInt()}%",
            value = params.panX,
            range = PhotoEditProcessor.MIN_PAN..PhotoEditProcessor.MAX_PAN,
            neutralValue = 0f,
            showReset = abs(params.panX) > 0.005f,
            onReset = { onChange(params.copy(panX = 0f)) },
            onChange = { x -> onChange(params.copy(panX = x)) }
        )
        StudioSlider(
            label = "Vertical (Y)",
            valueLabel = "${(params.panY * 100).roundToInt()}%",
            value = params.panY,
            range = PhotoEditProcessor.MIN_PAN..PhotoEditProcessor.MAX_PAN,
            neutralValue = 0f,
            showReset = abs(params.panY) > 0.005f,
            onReset = { onChange(params.copy(panY = 0f)) },
            onChange = { y -> onChange(params.copy(panY = y)) }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                NudgeIconButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Move left") {
                    onChange(params.copy(panX = (params.panX - 0.04f).coerceIn(PhotoEditProcessor.MIN_PAN, PhotoEditProcessor.MAX_PAN)))
                }
                NudgeIconButton(Icons.Default.KeyboardArrowUp, "Move up") {
                    onChange(params.copy(panY = (params.panY - 0.04f).coerceIn(PhotoEditProcessor.MIN_PAN, PhotoEditProcessor.MAX_PAN)))
                }
                NudgeIconButton(Icons.Default.KeyboardArrowDown, "Move down") {
                    onChange(params.copy(panY = (params.panY + 0.04f).coerceIn(PhotoEditProcessor.MIN_PAN, PhotoEditProcessor.MAX_PAN)))
                }
                NudgeIconButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Move right") {
                    onChange(params.copy(panX = (params.panX + 0.04f).coerceIn(PhotoEditProcessor.MIN_PAN, PhotoEditProcessor.MAX_PAN)))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PresetMiniChip(
                    label = "Center",
                    selected = abs(params.panX) < 0.01f && abs(params.panY) < 0.01f,
                    onClick = { onChange(params.copy(panX = 0f, panY = 0f)) }
                )
                PresetMiniChip(
                    label = if (isDetectingFace) "…" else "Auto Face",
                    selected = false,
                    onClick = onAutoFace
                )
            }
        }
    }
}

@Composable
private fun ZoomControlPanel(
    params: PhotoEditParams,
    onZoomChange: (Float) -> Unit,
    onResetZoom: () -> Unit
) {
    val presets = listOf(0.8f, 1.0f, 1.25f, 1.5f, 2.0f, 2.5f)
    Column(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StudioSlider(
            label = "Zoom Level",
            valueLabel = "${String.format(Locale.US, "%.2f", params.zoom)}×",
            value = params.zoom,
            range = PhotoEditProcessor.MIN_ZOOM..PhotoEditProcessor.MAX_ZOOM,
            neutralValue = 1.0f,
            showReset = abs(params.zoom - 1.0f) > 0.01f,
            onReset = onResetZoom,
            onChange = onZoomChange
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { preset ->
                val isSelected = abs(params.zoom - preset) < 0.03f
                PresetMiniChip(
                    label = if (preset == 1.25f) "1.25×" else "${String.format(Locale.US, "%.1f", preset)}×",
                    selected = isSelected,
                    onClick = { onZoomChange(preset) }
                )
            }
        }
    }
}

@Composable
private fun RotateControlPanel(
    params: PhotoEditParams,
    onChange: (PhotoEditParams) -> Unit
) {
    val normTurns = ((params.quarterTurns % 4) + 4) % 4
    Column(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StudioSlider(
            label = "Straighten Tilt",
            valueLabel = "${String.format(Locale.US, "%.1f", params.rotationDegrees)}°",
            value = params.rotationDegrees,
            range = PhotoEditProcessor.MIN_STRAIGHTEN_DEG..PhotoEditProcessor.MAX_STRAIGHTEN_DEG,
            neutralValue = 0f,
            showReset = abs(params.rotationDegrees) > 0.2f,
            onReset = { onChange(params.copy(rotationDegrees = 0f)) },
            onChange = { deg -> onChange(params.copy(rotationDegrees = deg)) }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PanelActionPill(
                label = "90° L",
                icon = Icons.AutoMirrored.Filled.RotateLeft,
                accent = NeonCyan,
                onClick = { onChange(params.copy(quarterTurns = (normTurns + 3) % 4)) },
                modifier = Modifier.weight(1f)
            )
            PanelActionPill(
                label = "90° R",
                icon = Icons.AutoMirrored.Filled.RotateRight,
                accent = NeonCyan,
                onClick = { onChange(params.copy(quarterTurns = (normTurns + 1) % 4)) },
                modifier = Modifier.weight(1f)
            )
            PanelActionPill(
                label = "180°",
                icon = Icons.Default.Sync,
                accent = NeonPurple,
                onClick = { onChange(params.copy(quarterTurns = (normTurns + 2) % 4)) },
                modifier = Modifier.weight(1f)
            )
            PanelActionPill(
                label = "0°",
                icon = Icons.Default.RestartAlt,
                accent = DarkOnSurfaceVariant,
                onClick = { onChange(params.copy(quarterTurns = 0, rotationDegrees = 0f)) },
                modifier = Modifier.weight(0.75f)
            )
        }
    }
}

@Composable
private fun LightControlPanel(
    params: PhotoEditParams,
    onBrightnessChange: (Float) -> Unit
) {
    val presets = listOf(
        "Dim" to -0.10f,
        "Normal" to 0.0f,
        "Studio" to 0.10f,
        "Bright" to 0.20f
    )
    Column(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StudioSlider(
            label = "Brightness",
            valueLabel = formatSignedPercent(params.brightness),
            value = params.brightness,
            range = PhotoEditProcessor.MIN_BRIGHTNESS..PhotoEditProcessor.MAX_BRIGHTNESS,
            neutralValue = 0f,
            showReset = abs(params.brightness) > 0.005f,
            onReset = { onBrightnessChange(0f) },
            onChange = onBrightnessChange
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { (label, value) ->
                PresetMiniChip(
                    label = label,
                    selected = abs(params.brightness - value) < 0.015f,
                    onClick = { onBrightnessChange(value) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ColorControlPanel(
    params: PhotoEditParams,
    onChange: (PhotoEditParams) -> Unit
) {
    Column(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StudioSlider(
            label = "Saturation",
            valueLabel = "${(params.saturation * 100).roundToInt()}%",
            value = params.saturation,
            range = PhotoEditProcessor.MIN_SATURATION..PhotoEditProcessor.MAX_SATURATION,
            neutralValue = 1.0f,
            showReset = abs(params.saturation - 1.0f) > 0.01f,
            onReset = { onChange(params.copy(saturation = 1.0f)) },
            onChange = { s -> onChange(params.copy(saturation = s)) }
        )
        StudioSlider(
            label = "Warmth (Cool ↔ Warm)",
            valueLabel = formatSignedPercent(params.warmth),
            value = params.warmth,
            range = PhotoEditProcessor.MIN_WARMTH..PhotoEditProcessor.MAX_WARMTH,
            neutralValue = 0f,
            showReset = abs(params.warmth) > 0.005f,
            onReset = { onChange(params.copy(warmth = 0f)) },
            onChange = { w -> onChange(params.copy(warmth = w)) }
        )
    }
}

@Composable
private fun ContrastControlPanel(
    params: PhotoEditParams,
    onContrastChange: (Float) -> Unit
) {
    val presets = listOf(
        "Soft" to 0.85f,
        "Normal" to 1.0f,
        "Crisp" to 1.15f,
        "Bold" to 1.30f
    )
    Column(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StudioSlider(
            label = "Contrast",
            valueLabel = "${(params.contrast * 100).roundToInt()}%",
            value = params.contrast,
            range = PhotoEditProcessor.MIN_CONTRAST..PhotoEditProcessor.MAX_CONTRAST,
            neutralValue = 1.0f,
            showReset = abs(params.contrast - 1.0f) > 0.01f,
            onReset = { onContrastChange(1.0f) },
            onChange = onContrastChange
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { (label, value) ->
                PresetMiniChip(
                    label = label,
                    selected = abs(params.contrast - value) < 0.02f,
                    onClick = { onContrastChange(value) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BackgroundControlPanel(
    params: PhotoEditParams,
    isProcessing: Boolean,
    isAiRunning: Boolean,
    aiStatusText: String,
    onDiscreteChange: (PhotoEditParams) -> Unit,
    onSliderChange: (PhotoEditParams) -> Unit,
    onOpenCustomColor: () -> Unit
) {
    val isCustomColorSelected = STUDIO_BG_SWATCHES.none { it.second == params.backgroundColorArgb }

    Column(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier.size(16.dp)
                )
                Column {
                    Text(
                        text = "AI Background Removal",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp,
                        color = DarkOnSurface
                    )
                    Text(
                        text = if (params.backgroundEditEnabled) aiStatusText else "100% Offline • MediaPipe AI",
                        fontFamily = MonoFontFamily,
                        fontSize = 9.5.sp,
                        color = if (isAiRunning) NeonCyan else DarkOnSurfaceVariant.copy(alpha = 0.78f)
                    )
                }
                if (isProcessing || isAiRunning) {
                    CircularProgressIndicator(
                        color = NeonCyan,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Switch(
                checked = params.backgroundEditEnabled,
                onCheckedChange = { enabled ->
                    onDiscreteChange(params.copy(backgroundEditEnabled = enabled))
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = NeonElectricBlue,
                    uncheckedThumbColor = DarkOnSurfaceVariant,
                    uncheckedTrackColor = Color.White.copy(alpha = 0.14f),
                    uncheckedBorderColor = Color.White.copy(alpha = 0.28f)
                ),
                modifier = Modifier.testTag("editor_ai_bg_switch")
            )
        }

        AnimatedVisibility(visible = params.backgroundEditEnabled) {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                // Mode Toggle: AI Cutout (Offline) vs Classic Flood-Fill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PresetMiniChip(
                        label = "AI Cutout (Offline)",
                        selected = params.useAiBackgroundRemoval,
                        onClick = { onDiscreteChange(params.copy(useAiBackgroundRemoval = true)) },
                        modifier = Modifier.weight(1f)
                    )
                    PresetMiniChip(
                        label = "Classic Flood-Fill",
                        selected = !params.useAiBackgroundRemoval,
                        onClick = { onDiscreteChange(params.copy(useAiBackgroundRemoval = false)) },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Studio Color Swatches: White, Blue, Passport, Red, Green, Off-White, Grey + Custom
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    STUDIO_BG_SWATCHES.forEach { (name, argb) ->
                        val selected = params.backgroundColorArgb == argb
                        val isLightSwatch = argb == 0xFFFFFFFFL || argb == 0xFFF4F6F9L || argb == 0xFFDCEEFBL || argb == 0xFFE2E8F0L
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.clickable {
                                onDiscreteChange(params.copy(backgroundColorArgb = argb))
                            }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) NeonCyan else Color.White.copy(alpha = 0.40f),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "$name selected",
                                        tint = if (isLightSwatch) Color(0xFF0F172A) else Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = name,
                                fontFamily = BodyFontFamily,
                                fontSize = 9.5.sp,
                                color = if (selected) NeonCyan else DarkOnSurfaceVariant.copy(alpha = 0.8f),
                                maxLines = 1
                            )
                        }
                    }

                    // Custom Color Picker Swatch
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .clickable(onClick = onOpenCustomColor)
                            .testTag("editor_bg_custom_color_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isCustomColorSelected) {
                                        Brush.linearGradient(
                                            listOf(Color(params.backgroundColorArgb), Color(params.backgroundColorArgb))
                                        )
                                    } else {
                                        Brush.sweepGradient(
                                            listOf(
                                                Color(0xFFEF4444),
                                                Color(0xFFF59E0B),
                                                Color(0xFF10B981),
                                                Color(0xFF38BDF8),
                                                Color(0xFF8B5CF6),
                                                Color(0xFFEF4444)
                                            )
                                        )
                                    }
                                )
                                .border(
                                    width = if (isCustomColorSelected) 2.5.dp else 1.dp,
                                    color = if (isCustomColorSelected) NeonCyan else Color.White.copy(alpha = 0.55f),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Colorize,
                                contentDescription = "Custom background color",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = "Custom",
                            fontFamily = BodyFontFamily,
                            fontSize = 9.5.sp,
                            color = if (isCustomColorSelected) NeonCyan else DarkOnSurfaceVariant.copy(alpha = 0.85f),
                            maxLines = 1
                        )
                    }
                }

                if (params.useAiBackgroundRemoval) {
                    StudioSlider(
                        label = "Edge Smooth",
                        valueLabel = "${(params.backgroundEdgeFeather * 100).roundToInt()}%",
                        value = params.backgroundEdgeFeather,
                        range = 0f..1f,
                        neutralValue = PhotoEditProcessor.DEFAULT_EDGE_FEATHER,
                        showReset = abs(params.backgroundEdgeFeather - PhotoEditProcessor.DEFAULT_EDGE_FEATHER) > 0.02f,
                        onReset = { onDiscreteChange(params.copy(backgroundEdgeFeather = PhotoEditProcessor.DEFAULT_EDGE_FEATHER)) },
                        onChange = { f -> onSliderChange(params.copy(backgroundEdgeFeather = f)) }
                    )
                    StudioSlider(
                        label = "Cutout Edge",
                        valueLabel = "${(params.aiCutoutSensitivity * 100).roundToInt()}%",
                        value = params.aiCutoutSensitivity,
                        range = PhotoEditProcessor.MIN_AI_THRESHOLD..PhotoEditProcessor.MAX_AI_THRESHOLD,
                        neutralValue = PhotoEditProcessor.DEFAULT_AI_THRESHOLD,
                        showReset = abs(params.aiCutoutSensitivity - PhotoEditProcessor.DEFAULT_AI_THRESHOLD) > 0.02f,
                        onReset = { onDiscreteChange(params.copy(aiCutoutSensitivity = PhotoEditProcessor.DEFAULT_AI_THRESHOLD)) },
                        onChange = { t -> onSliderChange(params.copy(aiCutoutSensitivity = t)) }
                    )
                } else {
                    StudioSlider(
                        label = "Edge Tolerance",
                        valueLabel = "${(params.backgroundTolerance * 100).roundToInt()}%",
                        value = params.backgroundTolerance,
                        range = PhotoEditProcessor.MIN_BG_TOLERANCE..PhotoEditProcessor.MAX_BG_TOLERANCE,
                        neutralValue = PhotoEditProcessor.DEFAULT_BG_TOLERANCE,
                        showReset = abs(params.backgroundTolerance - PhotoEditProcessor.DEFAULT_BG_TOLERANCE) > 0.01f,
                        onReset = { onDiscreteChange(params.copy(backgroundTolerance = PhotoEditProcessor.DEFAULT_BG_TOLERANCE)) },
                        onChange = { tol -> onSliderChange(params.copy(backgroundTolerance = tol)) }
                    )
                }
            }
        }

        if (!params.backgroundEditEnabled) {
            Text(
                text = "Remove backgrounds offline with AI while preserving face, hair, and clothes. Replace with White, Blue, Red, Green, or any Custom color.",
                fontFamily = BodyFontFamily,
                fontSize = 11.5.sp,
                color = DarkOnSurfaceVariant.copy(alpha = 0.82f)
            )
        }
    }
}

@Composable
private fun CustomBackgroundColorDialog(
    initialColorArgb: Long,
    onDismiss: () -> Unit,
    onApply: (Long) -> Unit
) {
    val initColorInt = initialColorArgb.toInt()
    val initHsv = remember(initialColorArgb) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initColorInt, it) }
    }
    var hue by remember { mutableStateOf(initHsv[0]) }
    var sat by remember { mutableStateOf(initHsv[1]) }
    var bri by remember { mutableStateOf(initHsv[2]) }
    val currentColorInt = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, bri))
    val currentHex = String.format(Locale.US, "#%06X", 0xFFFFFF and currentColorInt)
    var hexInput by remember(currentHex) { mutableStateOf(currentHex) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E183B),
        titleContentColor = DarkOnSurface,
        textContentColor = DarkOnSurfaceVariant,
        title = {
            Text(
                text = "Custom Background Color",
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(currentColorInt))
                            .border(1.5.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    )
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { text ->
                            hexInput = text.take(7)
                            val clean = text.trim()
                            if (clean.matches(Regex("^#[0-9A-Fa-f]{6}$"))) {
                                val parsed = android.graphics.Color.parseColor(clean)
                                val hsv = FloatArray(3)
                                android.graphics.Color.colorToHSV(parsed, hsv)
                                hue = hsv[0]; sat = hsv[1]; bri = hsv[2]
                            }
                        },
                        label = { Text("Hex Color") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = DarkOnSurface,
                            unfocusedTextColor = DarkOnSurface,
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                StudioSlider(
                    label = "Hue",
                    valueLabel = "${hue.roundToInt()}°",
                    value = hue,
                    range = 0f..360f,
                    onChange = { hue = it }
                )
                StudioSlider(
                    label = "Saturation",
                    valueLabel = "${(sat * 100).roundToInt()}%",
                    value = sat,
                    range = 0f..1f,
                    onChange = { sat = it }
                )
                StudioSlider(
                    label = "Brightness",
                    valueLabel = "${(bri * 100).roundToInt()}%",
                    value = bri,
                    range = 0f..1f,
                    onChange = { bri = it }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = DarkOnSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(currentColorInt.toLong() and 0xFFFFFFFFL) }) {
                Text("Apply", color = NeonCyan, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun StudioSlider(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    neutralValue: Float? = null,
    showReset: Boolean = false,
    onReset: () -> Unit = {},
    onChange: (Float) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val coerced = value.coerceIn(range.start, range.endInclusive)
    val span = (range.endInclusive - range.start).coerceAtLeast(0.0001f)
    val currentFraction = ((coerced - range.start) / span).coerceIn(0f, 1f)
    val neutralFraction = neutralValue?.let { ((it - range.start) / span).coerceIn(0f, 1f) }
    var lastCrossedNeutral by remember(label) { mutableStateOf(neutralValue != null && abs(coerced - neutralValue) < span * 0.015f) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontFamily = BodyFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                color = DarkOnSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = valueLabel,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = if (showReset) NeonCyan else DarkOnSurface
                )
                Box(
                    modifier = Modifier.size(26.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (showReset) {
                        IconButton(
                            onClick = onReset,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.RestartAlt,
                                contentDescription = "Reset $label",
                                tint = NeonPurple,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .height(14.dp)
            ) {
                val trackH = 4.dp.toPx()
                val cy = size.height / 2f
                val topY = cy - trackH / 2f
                val corner = CornerRadius(trackH / 2f, trackH / 2f)

                // Base inactive glass track
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.16f),
                    topLeft = Offset(0f, topY),
                    size = Size(size.width, trackH),
                    cornerRadius = corner
                )

                // Active gradient segment (originates from neutral point for bipolar sliders)
                val startFrac = neutralFraction ?: 0f
                val segStart = minOf(startFrac, currentFraction) * size.width
                val segEnd = maxOf(startFrac, currentFraction) * size.width
                if (segEnd - segStart > 1f) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(listOf(NeonCyan, NeonPurple)),
                        topLeft = Offset(segStart, topY),
                        size = Size(segEnd - segStart, trackH),
                        cornerRadius = corner
                    )
                }

                // Subtle neutral tick mark
                if (neutralFraction != null && neutralFraction in 0.02f..0.98f) {
                    val nx = neutralFraction * size.width
                    drawLine(
                        color = Color.White.copy(alpha = 0.65f),
                        start = Offset(nx, cy - 5.dp.toPx()),
                        end = Offset(nx, cy + 5.dp.toPx()),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            Slider(
                value = coerced,
                onValueChange = { next ->
                    if (neutralValue != null) {
                        val atNeutral = abs(next - neutralValue) < span * 0.015f
                        if (atNeutral && !lastCrossedNeutral) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        lastCrossedNeutral = atNeutral
                    }
                    onChange(next)
                },
                valueRange = range,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.Transparent,
                    inactiveTrackColor = Color.Transparent,
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
            )
        }
    }
}

@Composable
private fun PanelActionPill(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false
) {
    Surface(
        onClick = onClick,
        enabled = !isLoading,
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(0.9.dp, accent.copy(alpha = 0.42f)),
        modifier = modifier.height(38.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = accent,
                    strokeWidth = 1.8.dp,
                    modifier = Modifier.size(14.dp)
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                fontFamily = BodyFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.5.sp,
                color = DarkOnSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PresetMiniChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) NeonCyan.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
        border = BorderStroke(
            width = if (selected) 1.dp else 0.7.dp,
            color = if (selected) NeonCyan.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.18f)
        ),
        modifier = modifier.height(34.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontFamily = MonoFontFamily,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 11.sp,
                color = if (selected) DarkOnSurface else DarkOnSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun NudgeIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = Color.White.copy(alpha = 0.10f),
        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.22f)),
        modifier = Modifier.size(36.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = DarkOnSurface,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun formatSignedPercent(value: Float): String {
    val pct = (value * 100).roundToInt()
    return if (pct > 0) "+$pct%" else "$pct%"
}
