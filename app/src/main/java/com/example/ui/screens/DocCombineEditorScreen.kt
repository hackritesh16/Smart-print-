package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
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
import com.example.core.scanner.DocumentImageProcessor
import com.example.core.scanner.DocumentPlacement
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
import kotlin.math.min
import kotlin.math.roundToInt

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

    val selectedPlacement = uiState.selectedPlacement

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
                                onPinchScale = { id, factor -> viewModel.resizePlacement(id, factor, recordUndo = false) }
                            )

                            Surface(
                                color = Color(0xCC0F172A),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = if (selectedPlacement != null) {
                                        "Selected: ${UnitConverter.formatDimensions(selectedPlacement.widthMm, selectedPlacement.heightMm, unit)} • Drag to move / Pinch to resize"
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
    onPinchScale: (String, Double) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var docBitmaps by remember { mutableStateOf<Map<String, Bitmap>>(emptyMap()) }
    val renderKey = remember(documents) {
        documents.map { "${it.id}_${it.quad.hashCode()}_${it.rotationQuarterTurns}_${it.straightenDegrees}_${it.enhanceParams.hashCode()}" }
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
        val old = docBitmaps
        docBitmaps = rendered
        old.values.forEach { if (!it.isRecycled) it.recycle() }
    }

    val pagePlacements = remember(result, pageIndex) {
        result.placements.filter { it.pageIndex == pageIndex }.sortedBy { it.zIndex }
    }

    var canvasGeometry by remember { mutableStateOf(Triple(0f, 0f, 1f)) } // sheetLeft, sheetTop, pxPerMm

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (interactive) {
                    Modifier
                        .pointerInput(pagePlacements, canvasGeometry) {
                            detectTapGestures { tap ->
                                val (sL, sT, pxPerMm) = canvasGeometry
                                val hit = pagePlacements.asReversed().firstOrNull { p ->
                                    val l = sL + p.xMm.toFloat() * pxPerMm
                                    val t = sT + p.yMm.toFloat() * pxPerMm
                                    val r = l + p.widthMm.toFloat() * pxPerMm
                                    val b = t + p.heightMm.toFloat() * pxPerMm
                                    tap.x in l..r && tap.y in t..b
                                }
                                onSelectPlacement(hit?.placementId)
                            }
                        }
                        .pointerInput(selectedPlacementId, canvasGeometry) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val id = selectedPlacementId ?: return@detectTransformGestures
                                val pxPerMm = canvasGeometry.third.coerceAtLeast(0.1f)
                                if (pan != Offset.Zero) {
                                    onDragDeltaMm(id, (pan.x / pxPerMm).toDouble(), (pan.y / pxPerMm).toDouble())
                                }
                                if (kotlin.math.abs(zoom - 1f) > 0.01f) {
                                    onPinchScale(id, zoom.toDouble())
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

        // Margin guides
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

                // Clear selection border & corner drag handles when selected in Editor
                if (interactive && p.placementId == selectedPlacementId) {
                    drawRect(
                        color = Color(0xFF0061A4),
                        topLeft = Offset(l, t),
                        size = Size(w, h),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    val hr = 5.dp.toPx()
                    listOf(
                        Offset(l, t),
                        Offset(l + w, t),
                        Offset(l + w, t + h),
                        Offset(l, t + h)
                    ).forEach { corner ->
                        drawCircle(Color.White, radius = hr + 1.5.dp.toPx(), center = corner)
                        drawCircle(Color(0xFF0061A4), radius = hr, center = corner)
                    }
                }
            }
        }
    }
}
