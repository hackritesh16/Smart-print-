package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AlignHorizontalCenter
import androidx.compose.material.icons.filled.AlignVerticalCenter
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FlipToBack
import androidx.compose.material.icons.filled.FlipToFront
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.core.imaging.PhotoEditProcessor
import com.example.core.model.PageOrientation
import com.example.core.model.PaperSizePreset
import com.example.core.scanner.DocumentCombineLayoutMode
import com.example.core.scanner.DocumentCombineResult
import com.example.core.scanner.DocumentCombinerEngine
import com.example.core.scanner.DocumentImageProcessor
import com.example.core.scanner.DocumentPlacement
import com.example.core.scanner.PlacementCorner
import com.example.core.scanner.DocumentSheetConfig
import com.example.core.scanner.ScannedDocumentPage
import com.example.core.units.PhysicalUnit
import com.example.core.units.UnitConverter
import com.example.ui.components.DecimalMeasureSlider
import com.example.ui.components.ExpandableSectionCard
import com.example.ui.viewmodel.DocumentScannerUiState
import com.example.ui.viewmodel.DocumentScannerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocCombineEditorScreen(
    uiState: DocumentScannerUiState,
    viewModel: DocumentScannerViewModel,
    onBack: () -> Unit,
    onAddMoreDocuments: () -> Unit,
    onEditDocumentScan: (String) -> Unit,
    onProceedToPreviewPrint: () -> Unit
) {
    val cfg = uiState.config
    val result = uiState.combineResult
    val unit = cfg.displayUnit
    var activePageIndex by remember(result.totalPages) { mutableIntStateOf(0) }
    val safePage = activePageIndex.coerceIn(0, (result.totalPages - 1).coerceAtLeast(0))
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("") }
    var isFullScreen by remember { mutableStateOf(false) }

    val selectedPlacement = uiState.selectedPlacement

    BackHandler(enabled = isFullScreen) { isFullScreen = false }

    if (isFullScreen) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF101926))
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            InteractiveDocumentSheetCanvas(
                pageIndex = safePage,
                result = result,
                config = cfg,
                documents = uiState.documents,
                selectedPlacementId = uiState.selectedPlacementId,
                interactive = true,
                onSelectPlacement = { viewModel.selectPlacement(it) },
                onDragStart = { viewModel.recordUndoCheckpoint() },
                onDragDeltaMm = { id, dx, dy -> viewModel.movePlacement(id, dx, dy) },
                onCornerResizeMm = { id, corner, px, py ->
                    viewModel.resizePlacementFromCorner(id, corner, px, py)
                },
                onPinchScale = { id, factor -> viewModel.resizePlacement(id, factor, recordUndo = false) },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 48.dp, bottom = if (selectedPlacement != null) 96.dp else 44.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (result.totalPages > 1) {
                    Surface(
                        color = Color(0xCC0F172A),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            for (pageIdx in 0 until result.totalPages) {
                                val active = safePage == pageIdx
                                Surface(
                                    color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.clickable { activePageIndex = pageIdx }
                                ) {
                                    Text(
                                        text = "S${pageIdx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) MaterialTheme.colorScheme.onPrimary else Color(0xFFE2E8F0),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Surface(
                    color = Color(0xDD0F172A),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, Color(0x33FFFFFF))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = { viewModel.undoLayout() },
                            enabled = uiState.canUndo,
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("doc_combine_fs_undo_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Undo",
                                tint = if (uiState.canUndo) Color.White else Color(0x55FFFFFF),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { viewModel.redoLayout() },
                            enabled = uiState.canRedo,
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("doc_combine_fs_redo_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Redo,
                                contentDescription = "Redo",
                                tint = if (uiState.canRedo) Color.White else Color(0x55FFFFFF),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        FilledTonalButton(
                            onClick = { isFullScreen = false },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("doc_combine_exit_fullscreen_button")
                        ) {
                            Icon(
                                Icons.Default.FullscreenExit,
                                contentDescription = "Exit full screen",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Exit", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = Color(0xCC0F172A),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = if (selectedPlacement != null) {
                            "Selected: ${UnitConverter.formatDimensions(selectedPlacement.widthMm, selectedPlacement.heightMm, unit)} • Drag corners to resize"
                        } else {
                            "Tap any document to edit, resize, or rotate"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFE2E8F0),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
                if (selectedPlacement != null) {
                    Surface(
                        color = Color(0xDD0F172A),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color(0x33FFFFFF)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("doc_combine_fs_toolbar")
                    ) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            item { ToolChipButton(Icons.Default.Remove, "Smaller") { viewModel.resizePlacement(selectedPlacement.placementId, 0.92, recordUndo = true) } }
                            item { ToolChipButton(Icons.Default.Add, "Larger") { viewModel.resizePlacement(selectedPlacement.placementId, 1.08, recordUndo = true) } }
                            item { ToolChipButton(Icons.AutoMirrored.Filled.RotateRight, "Rotate") { viewModel.rotatePlacement(selectedPlacement.placementId, 90f) } }
                            item { ToolChipButton(Icons.Default.Crop, "Crop") { onEditDocumentScan(selectedPlacement.documentId) } }
                            item {
                                ToolChipButton(
                                    if (selectedPlacement.lockAspectRatio) Icons.Default.Lock else Icons.Default.LockOpen,
                                    if (selectedPlacement.lockAspectRatio) "Ratio Lock" else "Free Ratio"
                                ) { viewModel.togglePlacementAspectLock(selectedPlacement.placementId) }
                            }
                            item { ToolChipButton(Icons.Default.AlignHorizontalCenter, "Center H") { viewModel.centerPlacement(selectedPlacement.placementId, horizontal = true, vertical = false) } }
                            item { ToolChipButton(Icons.Default.AlignVerticalCenter, "Center V") { viewModel.centerPlacement(selectedPlacement.placementId, horizontal = false, vertical = true) } }
                            item { ToolChipButton(Icons.Default.FlipToFront, "Forward") { viewModel.changePlacementZOrder(selectedPlacement.placementId, bringForward = true) } }
                            item { ToolChipButton(Icons.Default.FlipToBack, "Backward") { viewModel.changePlacementZOrder(selectedPlacement.placementId, bringForward = false) } }
                            item { ToolChipButton(Icons.Default.ContentCopy, "Duplicate") { viewModel.duplicatePlacement(selectedPlacement.placementId) } }
                            item { ToolChipButton(Icons.Default.DeleteOutline, "Delete") { viewModel.deletePlacement(selectedPlacement.placementId) } }
                            item { ToolChipButton(Icons.Default.RestartAlt, "Reset") { viewModel.resetPositionsToAuto() } }
                        }
                    }
                }
            }
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("A4 Combine Editor", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "${result.chosenArrangementLabel} • ${result.totalPages} sheet(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("doc_combine_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.undoLayout() },
                        enabled = uiState.canUndo,
                        modifier = Modifier.testTag("doc_combine_undo_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                    }
                    IconButton(
                        onClick = { viewModel.redoLayout() },
                        enabled = uiState.canRedo,
                        modifier = Modifier.testTag("doc_combine_redo_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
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
                    OutlinedButton(
                        onClick = onAddMoreDocuments,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("doc_combine_add_more_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Pages")
                    }
                    Button(
                        onClick = onProceedToPreviewPrint,
                        enabled = result.isValid && result.totalPages > 0,
                        modifier = Modifier
                            .weight(1.2f)
                            .height(50.dp)
                            .testTag("doc_combine_preview_print_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Preview & Print")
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
                // Layout Mode Selector (Auto Fit / Side by Side / Top & Bottom / Manual)
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(DocumentCombineLayoutMode.entries) { mode ->
                            FilterChip(
                                selected = cfg.layoutMode == mode,
                                onClick = { viewModel.setLayoutMode(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("doc_layout_mode_${mode.name.lowercase()}")
                            )
                        }
                    }
                }

                // Multi-sheet pager strip if documents span > 1 sheet
                if (result.totalPages > 1) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items((0 until result.totalPages).toList()) { pageIdx ->
                                FilterChip(
                                    selected = safePage == pageIdx,
                                    onClick = { activePageIndex = pageIdx },
                                    label = { Text("Sheet ${pageIdx + 1}") }
                                )
                            }
                        }
                    }
                }

                // Realistic Interactive A4 Sheet Canvas
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF101926)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            InteractiveDocumentSheetCanvas(
                                pageIndex = safePage,
                                result = result,
                                config = cfg,
                                documents = uiState.documents,
                                selectedPlacementId = uiState.selectedPlacementId,
                                interactive = true,
                                onSelectPlacement = { viewModel.selectPlacement(it) },
                                onDragStart = { viewModel.recordUndoCheckpoint() },
                                onDragDeltaMm = { id, dx, dy -> viewModel.movePlacement(id, dx, dy) },
                                onCornerResizeMm = { id, corner, px, py ->
                                    viewModel.resizePlacementFromCorner(id, corner, px, py)
                                },
                                onPinchScale = { id, factor -> viewModel.resizePlacement(id, factor, recordUndo = false) }
                            )

                            Surface(
                                color = Color(0xCC0F172A),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, Color(0x33FFFFFF)),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                            ) {
                                IconButton(
                                    onClick = { isFullScreen = true },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("doc_combine_fullscreen_button")
                                ) {
                                    Icon(
                                        Icons.Default.Fullscreen,
                                        contentDescription = "Expand to full screen",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Surface(
                                color = Color(0xCC0F172A),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = if (selectedPlacement != null) {
                                        "Selected: ${UnitConverter.formatDimensions(selectedPlacement.widthMm, selectedPlacement.heightMm, unit)} • Drag corners to resize"
                                    } else {
                                        "Tap any document to move, resize, rotate, or crop"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFE2E8F0),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Selected Document Independent Object Controls
                if (selectedPlacement != null) {
                    item {
                        SelectedDocumentToolbarCard(
                            placement = selectedPlacement,
                            unit = unit,
                            onShrink = { viewModel.resizePlacement(selectedPlacement.placementId, 0.92, recordUndo = true) },
                            onGrow = { viewModel.resizePlacement(selectedPlacement.placementId, 1.08, recordUndo = true) },
                            onRotate90 = { viewModel.rotatePlacement(selectedPlacement.placementId, 90f) },
                            onCrop = { onEditDocumentScan(selectedPlacement.documentId) },
                            onToggleAspectLock = { viewModel.togglePlacementAspectLock(selectedPlacement.placementId) },
                            onCenterH = { viewModel.centerPlacement(selectedPlacement.placementId, horizontal = true, vertical = false) },
                            onCenterV = { viewModel.centerPlacement(selectedPlacement.placementId, horizontal = false, vertical = true) },
                            onBringForward = { viewModel.changePlacementZOrder(selectedPlacement.placementId, bringForward = true) },
                            onSendBackward = { viewModel.changePlacementZOrder(selectedPlacement.placementId, bringForward = false) },
                            onDuplicate = { viewModel.duplicatePlacement(selectedPlacement.placementId) },
                            onDelete = { viewModel.deletePlacement(selectedPlacement.placementId) },
                            onResetAll = { viewModel.resetPositionsToAuto() }
                        )
                    }
                }

                // Honest Scale-Reduction Confirmation Notice
                result.scaleReductionNotice?.let { notice ->
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = notice,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }

                // Expandable Page Settings (Paper Size, Orientation, Margins, Gaps, Snap)
                item {
                    ExpandableSectionCard(
                        title = "Page Settings & Margins",
                        summary = "${UnitConverter.formatDimensions(cfg.effectivePaperWidthMm, cfg.effectivePaperHeightMm, unit)} • Margin ${UnitConverter.formatValue(cfg.margins.topMm, unit)} • Gap ${UnitConverter.formatValue(cfg.gapMm, unit)}",
                        icon = Icons.Default.Description,
                        modifier = Modifier.testTag("doc_page_settings_section")
                    ) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(PaperSizePreset.entries, key = { it.id }) { paper ->
                                FilterChip(
                                    selected = cfg.paperPresetId == paper.id,
                                    onClick = { viewModel.updatePaperPreset(paper) },
                                    label = { Text(paper.title) }
                                )
                            }
                        }

                        if (cfg.paperPresetId == PaperSizePreset.CUSTOM.id) {
                            var wText by remember(cfg.paperWidthMm, unit) {
                                mutableStateOf(UnitConverter.formatInputNumber(cfg.paperWidthMm, unit))
                            }
                            var hText by remember(cfg.paperHeightMm, unit) {
                                mutableStateOf(UnitConverter.formatInputNumber(cfg.paperHeightMm, unit))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = wText,
                                    onValueChange = { raw ->
                                        wText = raw
                                        raw.toDoubleOrNull()?.let { viewModel.updateCustomPaper(UnitConverter.toMm(it, unit), cfg.paperHeightMm) }
                                    },
                                    label = { Text("Width (${unit.symbol})") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = hText,
                                    onValueChange = { raw ->
                                        hText = raw
                                        raw.toDoubleOrNull()?.let { viewModel.updateCustomPaper(cfg.paperWidthMm, UnitConverter.toMm(it, unit)) }
                                    },
                                    label = { Text("Height (${unit.symbol})") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = cfg.orientation == PageOrientation.PORTRAIT,
                                onClick = { viewModel.updateOrientation(PageOrientation.PORTRAIT) },
                                shape = SegmentedButtonDefaults.itemShape(0, 2)
                            ) { Text("Portrait") }
                            SegmentedButton(
                                selected = cfg.orientation == PageOrientation.LANDSCAPE,
                                onClick = { viewModel.updateOrientation(PageOrientation.LANDSCAPE) },
                                shape = SegmentedButtonDefaults.itemShape(1, 2)
                            ) { Text("Landscape") }
                        }

                        val m = cfg.margins
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(if (m.linked) Icons.Default.Link else Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text("Equal Margins", style = MaterialTheme.typography.bodyMedium)
                            }
                            Switch(
                                checked = m.linked,
                                onCheckedChange = { linked ->
                                    viewModel.updateMargins { cur ->
                                        if (linked) cur.copy(linked = true, bottomMm = cur.topMm, leftMm = cur.topMm, rightMm = cur.topMm)
                                        else cur.copy(linked = false)
                                    }
                                }
                            )
                        }

                        if (m.linked) {
                            DecimalMeasureSlider("Page Margin", m.topMm, unit, 0f..30f, { v ->
                                viewModel.updateMargins { it.copy(topMm = v, bottomMm = v, leftMm = v, rightMm = v) }
                            })
                        } else {
                            DecimalMeasureSlider("Top Margin", m.topMm, unit, 0f..30f, { v -> viewModel.updateMargins { it.copy(topMm = v) } })
                            DecimalMeasureSlider("Bottom Margin", m.bottomMm, unit, 0f..30f, { v -> viewModel.updateMargins { it.copy(bottomMm = v) } })
                            DecimalMeasureSlider("Left Margin", m.leftMm, unit, 0f..30f, { v -> viewModel.updateMargins { it.copy(leftMm = v) } })
                            DecimalMeasureSlider("Right Margin", m.rightMm, unit, 0f..30f, { v -> viewModel.updateMargins { it.copy(rightMm = v) } })
                        }

                        DecimalMeasureSlider("Gap Between Documents", cfg.gapMm, unit, 0f..25f, { viewModel.updateGapMm(it) })

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Snap to Center & Margin Guides", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = cfg.snapToGuides, onCheckedChange = { viewModel.setSnapToGuides(it) })
                        }
                    }
                }

                // Expandable Document Layout Presets
                item {
                    ExpandableSectionCard(
                        title = "Document Layout Presets",
                        summary = "${uiState.presets.size} saved A4 presets",
                        icon = Icons.Default.BookmarkBorder
                    ) {
                        FilledTonalButton(
                            onClick = { showSavePresetDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Current A4 Layout Preset")
                        }
                        uiState.presets.forEach { preset ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.applyDocumentPreset(preset) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(preset.name, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${preset.config.layoutMode.label} • ${UnitConverter.formatDimensions(preset.config.effectivePaperWidthMm, preset.config.effectivePaperHeightMm, unit)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteDocumentPreset(preset.id) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete preset", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSavePresetDialog) {
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            title = { Text("Save Document Layout Preset") },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text("Preset Name") },
                    placeholder = { Text("e.g., A4 Health Card 2-Up") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (presetName.isNotBlank()) {
                        viewModel.saveCurrentDocumentPreset(presetName)
                        presetName = ""
                        showSavePresetDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SelectedDocumentToolbarCard(
    placement: DocumentPlacement,
    unit: PhysicalUnit,
    onShrink: () -> Unit,
    onGrow: () -> Unit,
    onRotate90: () -> Unit,
    onCrop: () -> Unit,
    onToggleAspectLock: () -> Unit,
    onCenterH: () -> Unit,
    onCenterV: () -> Unit,
    onBringForward: () -> Unit,
    onSendBackward: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onResetAll: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Size: ${UnitConverter.formatDimensions(placement.widthMm, placement.heightMm, unit)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                TextButton(onClick = onResetAll, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset Layout")
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    ToolChipButton(Icons.Default.Remove, "Smaller", onShrink)
                }
                item {
                    ToolChipButton(Icons.Default.Add, "Larger", onGrow)
                }
                item {
                    ToolChipButton(Icons.AutoMirrored.Filled.RotateRight, "Rotate", onRotate90)
                }
                item {
                    ToolChipButton(Icons.Default.Crop, "Crop", onCrop)
                }
                item {
                    ToolChipButton(
                        if (placement.lockAspectRatio) Icons.Default.Lock else Icons.Default.LockOpen,
                        if (placement.lockAspectRatio) "Ratio Lock" else "Free Ratio",
                        onToggleAspectLock
                    )
                }
                item {
                    ToolChipButton(Icons.Default.AlignHorizontalCenter, "Center H", onCenterH)
                }
                item {
                    ToolChipButton(Icons.Default.AlignVerticalCenter, "Center V", onCenterV)
                }
                item {
                    ToolChipButton(Icons.Default.FlipToFront, "Forward", onBringForward)
                }
                item {
                    ToolChipButton(Icons.Default.FlipToBack, "Backward", onSendBackward)
                }
                item {
                    ToolChipButton(Icons.Default.ContentCopy, "Duplicate", onDuplicate)
                }
                item {
                    ToolChipButton(Icons.Default.DeleteOutline, "Delete", onDelete)
                }
            }
        }
    }
}

@Composable
private fun ToolChipButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    FilledTonalButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        shape = RoundedCornerShape(10.dp)
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

/**
 * Shared exact-geometry Document Sheet Preview Canvas used by both A4 Combine Editor
 * and Full-Page Preview & Print Screen.
 */
@Composable
fun InteractiveDocumentSheetCanvas(
    pageIndex: Int,
    result: DocumentCombineResult,
    config: DocumentSheetConfig,
    documents: List<ScannedDocumentPage>,
    selectedPlacementId: String?,
    interactive: Boolean,
    onSelectPlacement: (String?) -> Unit = {},
    onDragStart: () -> Unit = {},
    onDragDeltaMm: (String, Double, Double) -> Unit = { _, _, _ -> },
    onCornerResizeMm: (String, PlacementCorner, Double, Double) -> Unit = { _, _, _, _ -> },
    onPinchScale: (String, Double) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var docBitmaps by remember { mutableStateOf<Map<String, Bitmap>>(emptyMap()) }
    val renderKey = remember(documents) {
        documents.map { "${it.id}_${it.sourceImagePath}_${it.quad.hashCode()}_${it.rotationQuarterTurns}_${it.straightenDegrees}_${it.enhanceParams.hashCode()}" }
    }

    LaunchedEffect(renderKey) {
        val rendered = withContext(Dispatchers.Default) {
            val map = mutableMapOf<String, Bitmap>()
            for (doc in documents) {
                val src = PhotoEditProcessor.decodeSampledBitmap(doc.sourceImagePath, 1000)
                if (src != null) {
                    val processed = DocumentImageProcessor.renderScannedDocument(src, doc, maxLongEdgePx = 640)
                    src.recycle()
                    map[doc.id] = processed
                }
            }
            map
        }
        docBitmaps = rendered
    }

    val pagePlacements = remember(result, pageIndex) {
        result.placements.filter { it.pageIndex == pageIndex }.sortedBy { it.zIndex }
    }

    var canvasGeometry by remember { mutableStateOf(Triple(0f, 0f, 1f)) } // sheetLeft, sheetTop, pxPerMm
    var activeResizeCorner by remember { mutableStateOf<PlacementCorner?>(null) }

    val latestPlacements by rememberUpdatedState(pagePlacements)
    val latestSelectedId by rememberUpdatedState(selectedPlacementId)
    val latestGeometry by rememberUpdatedState(canvasGeometry)
    val latestOnSelect by rememberUpdatedState(onSelectPlacement)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragDeltaMm by rememberUpdatedState(onDragDeltaMm)
    val latestOnCornerResizeMm by rememberUpdatedState(onCornerResizeMm)
    val latestOnPinchScale by rememberUpdatedState(onPinchScale)

    fun hitTestPlacement(pos: Offset, sL: Float, sT: Float, pxPerMm: Float): DocumentPlacement? {
        return latestPlacements.asReversed().firstOrNull { p ->
            val cx = sL + (p.xMm + p.widthMm / 2.0).toFloat() * pxPerMm
            val cy = sT + (p.yMm + p.heightMm / 2.0).toFloat() * pxPerMm
            val w = p.widthMm.toFloat() * pxPerMm
            val h = p.heightMm.toFloat() * pxPerMm
            val rad = Math.toRadians(p.rotationDegrees.toDouble())
            val cosT = cos(rad).toFloat()
            val sinT = sin(rad).toFloat()
            val dx = pos.x - cx
            val dy = pos.y - cy
            val lx = dx * cosT + dy * sinT
            val ly = -dx * sinT + dy * cosT
            abs(lx) <= w / 2f && abs(ly) <= h / 2f
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (interactive) {
                    Modifier.pointerInput(Unit) {
                        val handleHitRadiusPx = 22.dp.toPx() // 44dp touch target per corner
                        val touchSlop = viewConfiguration.touchSlop

                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val (sL, sT, rawScale) = latestGeometry
                            val pxPerMm = rawScale.coerceAtLeast(0.1f)
                            val downPos = down.position

                            // 1. Priority hit-test: 4 corner resize handles of selected placement
                            val sel = latestPlacements.firstOrNull { it.placementId == latestSelectedId }
                            if (sel != null) {
                                var hitCorner: PlacementCorner? = null
                                var bestDist = handleHitRadiusPx
                                for (corner in PlacementCorner.entries) {
                                    val (cxMm, cyMm) = DocumentCombinerEngine.cornerPositionMm(sel, corner)
                                    val hx = sL + cxMm.toFloat() * pxPerMm
                                    val hy = sT + cyMm.toFloat() * pxPerMm
                                    val d = hypot(hx - downPos.x, hy - downPos.y)
                                    if (d <= bestDist) {
                                        bestDist = d
                                        hitCorner = corner
                                    }
                                }
                                if (hitCorner != null) {
                                    // Immediately consume down so move gesture & parent scroll never steal handle drag
                                    down.consume()
                                    activeResizeCorner = hitCorner
                                    latestOnDragStart()
                                    try {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val pointer = event.changes.firstOrNull { it.id == down.id }
                                                ?: event.changes.firstOrNull()
                                                ?: break
                                            if (!pointer.pressed) {
                                                pointer.consume()
                                                break
                                            }
                                            val (curSL, curST, curRawScale) = latestGeometry
                                            val curScale = curRawScale.coerceAtLeast(0.1f)
                                            val pxMm = ((pointer.position.x - curSL) / curScale).toDouble()
                                            val pyMm = ((pointer.position.y - curST) / curScale).toDouble()
                                            event.changes.forEach { it.consume() }
                                            latestOnCornerResizeMm(sel.placementId, hitCorner, pxMm, pyMm)
                                        }
                                    } finally {
                                        activeResizeCorner = null
                                    }
                                    return@awaitEachGesture
                                }
                            }

                            // 2. Placement body hit-test: tap to select, drag to move, pinch to resize
                            val hitPlacement = hitTestPlacement(downPos, sL, sT, pxPerMm)
                            if (hitPlacement != null) {
                                down.consume()
                                val targetId = hitPlacement.placementId
                                var dragStarted = false
                                var pinchStarted = false
                                var accumX = 0f
                                var accumY = 0f
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressedChanges = event.changes.filter { it.pressed }
                                    if (pressedChanges.isEmpty()) break

                                    val pan = event.calculatePan()
                                    val zoom = event.calculateZoom()
                                    val curScale = latestGeometry.third.coerceAtLeast(0.1f)

                                    if (pressedChanges.size >= 2) {
                                        if (!pinchStarted && !dragStarted) {
                                            pinchStarted = true
                                            if (latestSelectedId != targetId) latestOnSelect(targetId)
                                            latestOnDragStart()
                                        }
                                        event.changes.forEach { it.consume() }
                                        if (abs(zoom - 1f) > 0.005f) {
                                            latestOnPinchScale(targetId, zoom.toDouble())
                                        }
                                        if (pan != Offset.Zero) {
                                            latestOnDragDeltaMm(targetId, (pan.x / curScale).toDouble(), (pan.y / curScale).toDouble())
                                        }
                                    } else {
                                        accumX += pan.x
                                        accumY += pan.y
                                        if (!dragStarted && !pinchStarted && hypot(accumX, accumY) > touchSlop) {
                                            dragStarted = true
                                            if (latestSelectedId != targetId) latestOnSelect(targetId)
                                            latestOnDragStart()
                                            event.changes.forEach { it.consume() }
                                            latestOnDragDeltaMm(targetId, (accumX / curScale).toDouble(), (accumY / curScale).toDouble())
                                        } else if (dragStarted) {
                                            event.changes.forEach { it.consume() }
                                            if (pan != Offset.Zero) {
                                                latestOnDragDeltaMm(targetId, (pan.x / curScale).toDouble(), (pan.y / curScale).toDouble())
                                            }
                                        }
                                    }
                                }
                                if (!dragStarted && !pinchStarted) {
                                    latestOnSelect(targetId)
                                }
                            } else {
                                // 3. Empty canvas: allow parent scroll, tap to deselect
                                var movedPastSlop = false
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pointer = event.changes.firstOrNull { it.id == down.id }
                                    if (pointer == null || !pointer.pressed) break
                                    if (hypot(pointer.position.x - downPos.x, pointer.position.y - downPos.y) > touchSlop) {
                                        movedPastSlop = true
                                    }
                                }
                                if (!movedPastSlop) {
                                    latestOnSelect(null)
                                }
                            }
                        }
                    }
                } else Modifier
            )
    ) {
        val pad = 16.dp.toPx()
        val availW = (size.width - pad * 2f).coerceAtLeast(40f)
        val availH = (size.height - pad * 2f).coerceAtLeast(40f)
        val scale = min(availW / result.pageWidthMm.toFloat(), availH / result.pageHeightMm.toFloat())
        val sheetW = result.pageWidthMm.toFloat() * scale
        val sheetH = result.pageHeightMm.toFloat() * scale
        val sheetLeft = pad + (availW - sheetW) / 2f
        val sheetTop = pad + (availH - sheetH) / 2f
        canvasGeometry = Triple(sheetLeft, sheetTop, scale)

        // Sheet shadow + white A4 background
        drawRect(
            color = Color(0x44000000),
            topLeft = Offset(sheetLeft + 4.dp.toPx(), sheetTop + 5.dp.toPx()),
            size = Size(sheetW, sheetH)
        )
        drawRect(
            color = Color.White,
            topLeft = Offset(sheetLeft, sheetTop),
            size = Size(sheetW, sheetH)
        )

        // Margin guides + live center snap guide lines
        if (interactive) {
            val mL = sheetLeft + config.margins.leftMm.toFloat() * scale
            val mT = sheetTop + config.margins.topMm.toFloat() * scale
            val mW = result.printableWidthMm.toFloat() * scale
            val mH = result.printableHeightMm.toFloat() * scale
            drawRect(
                color = Color(0x330061A4),
                topLeft = Offset(mL, mT),
                size = Size(mW.coerceAtLeast(0f), mH.coerceAtLeast(0f)),
                style = Stroke(width = 1.dp.toPx())
            )
            val selP = pagePlacements.firstOrNull { it.placementId == selectedPlacementId }
            if (selP != null && config.snapToGuides) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                val guideColor = Color(0xCC38BDF8)
                val tol = 0.8
                val selCenterX = selP.xMm + selP.widthMm / 2.0
                val selCenterY = selP.yMm + selP.heightMm / 2.0
                if (abs(selCenterX - result.pageWidthMm / 2.0) < tol) {
                    val gx = sheetLeft + (result.pageWidthMm / 2.0).toFloat() * scale
                    drawLine(guideColor, Offset(gx, sheetTop), Offset(gx, sheetTop + sheetH), strokeWidth = 1.5.dp.toPx(), pathEffect = dash)
                }
                if (abs(selCenterY - result.pageHeightMm / 2.0) < tol) {
                    val gy = sheetTop + (result.pageHeightMm / 2.0).toFloat() * scale
                    drawLine(guideColor, Offset(sheetLeft, gy), Offset(sheetLeft + sheetW, gy), strokeWidth = 1.5.dp.toPx(), pathEffect = dash)
                }
            }
        }

        // Draw every placed document at exact physical mm coordinates
        for (p in pagePlacements) {
            val l = sheetLeft + p.xMm.toFloat() * scale
            val t = sheetTop + p.yMm.toFloat() * scale
            val w = p.widthMm.toFloat() * scale
            val h = p.heightMm.toFloat() * scale
            val cx = l + w / 2f
            val cy = t + h / 2f
            val bmp = docBitmaps[p.documentId]

            rotate(degrees = p.rotationDegrees, pivot = Offset(cx, cy)) {
                if (bmp != null && !bmp.isRecycled) {
                    drawImage(
                        image = bmp.asImageBitmap(),
                        dstOffset = IntOffset(l.roundToInt(), t.roundToInt()),
                        dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1))
                    )
                } else {
                    drawRect(Color(0xFFE2E8F0), Offset(l, t), Size(w, h))
                }

                // Warn visually if placement is narrower than minimum readable width or overlaps another page
                val isSmall = interactive && p.widthMm < config.minimumReadableWidthMm - 0.5
                val overlapsOther = interactive && pagePlacements.any { other ->
                    other.placementId != p.placementId &&
                        p.xMm < other.xMm + other.widthMm - 0.5 &&
                        p.xMm + p.widthMm > other.xMm + 0.5 &&
                        p.yMm < other.yMm + other.heightMm - 0.5 &&
                        p.yMm + p.heightMm > other.yMm + 0.5
                }
                if (interactive && (isSmall || overlapsOther) && p.placementId != selectedPlacementId) {
                    drawRect(
                        color = Color(0xCCF59E0B),
                        topLeft = Offset(l, t),
                        size = Size(w, h),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }

                // Clear selection border & corner drag handles when selected in Editor
                if (interactive && p.placementId == selectedPlacementId) {
                    drawRect(
                        color = Color(0xFF0061A4),
                        topLeft = Offset(l, t),
                        size = Size(w, h),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    listOf(
                        PlacementCorner.TOP_LEFT to Offset(l, t),
                        PlacementCorner.TOP_RIGHT to Offset(l + w, t),
                        PlacementCorner.BOTTOM_RIGHT to Offset(l + w, t + h),
                        PlacementCorner.BOTTOM_LEFT to Offset(l, t + h)
                    ).forEach { (cornerEnum, cornerPt) ->
                        val isActive = activeResizeCorner == cornerEnum
                        val hr = if (isActive) 8.dp.toPx() else 6.dp.toPx()
                        if (isActive) {
                            drawCircle(Color(0x440061A4), radius = 16.dp.toPx(), center = cornerPt)
                        }
                        drawCircle(Color.White, radius = hr + 2.dp.toPx(), center = cornerPt)
                        drawCircle(Color(0xFF0061A4), radius = hr, center = cornerPt)
                    }
                }
            }
        }
    }
}
