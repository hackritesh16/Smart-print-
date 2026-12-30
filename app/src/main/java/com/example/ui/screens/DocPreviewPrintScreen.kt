package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.core.export.ExportFormat
import com.example.core.units.UnitConverter
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.example.ui.components.AuroraGlassBackground
import com.example.ui.components.NeonGradientButton
import com.example.core.print.DirectPrintJobSettings
import com.example.ui.components.CompactDirectPrinterBar
import com.example.ui.components.DirectPrintProgressDialog
import com.example.ui.components.PrinterPickerDialog
import com.example.ui.viewmodel.DocumentScannerUiState
import com.example.ui.viewmodel.DocumentScannerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocPreviewPrintScreen(
    uiState: DocumentScannerUiState,
    viewModel: DocumentScannerViewModel,
    onBack: () -> Unit,
    onLaunchShareIntent: (Intent) -> Unit
) {
    val context = LocalContext.current
    val cfg = uiState.config
    val result = uiState.combineResult
    val unit = cfg.displayUnit

    var pageIndex by remember(result.totalPages) { mutableIntStateOf(0) }
    val safePage = pageIndex.coerceIn(0, (result.totalPages - 1).coerceAtLeast(0))
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showSummaryDialog by remember { mutableStateOf(false) }
    var showPrinterPicker by remember { mutableStateOf(false) }
    var printAfterSelecting by remember { mutableStateOf(false) }
    val directState by viewModel.directPrint.uiState.collectAsState()
    var directSettings by remember(
        cfg.paperPresetId,
        cfg.paperWidthMm,
        cfg.paperHeightMm,
        cfg.orientation
    ) {
        mutableStateOf(DirectPrintJobSettings.fromDocumentConfig(cfg))
    }
    var projectName by remember(uiState.currentProjectName) { mutableStateOf(uiState.currentProjectName) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Preview & Print", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "${UnitConverter.formatDimensions(result.pageWidthMm, result.pageHeightMm, unit)} • ${result.totalPages} sheet(s) • ${cfg.exportDpi} DPI",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("doc_preview_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showSummaryDialog = true }) {
                        Icon(Icons.Default.Info, contentDescription = "Print details & tips")
                    }
                    IconButton(onClick = { scale = 1f; offset = Offset.Zero }) {
                        Icon(Icons.Default.CenterFocusStrong, contentDescription = "Reset Zoom")
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 6.dp, shadowElevation = 8.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.lastExportOutcome?.let { outcome ->
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.8f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Saved ${outcome.format.label}: ${outcome.savedLocationDescription}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { onLaunchShareIntent(viewModel.exportAndPrintManager.buildShareIntent(outcome)) },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("Share", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    CompactDirectPrinterBar(
                        directState = directState,
                        settings = directSettings,
                        onSettingsChange = { directSettings = it },
                        onOpenPrinterPicker = {
                            printAfterSelecting = false
                            showPrinterPicker = true
                        }
                    )

                    NeonGradientButton(
                        text = if (directState.selectedPrinter == null) "Select Printer & Print" else "Print Directly",
                        leadingIcon = Icons.Default.Print,
                        trailingIcon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        enabled = result.isValid && !uiState.isBusy && !directState.jobState.isActive && result.totalPages > 0,
                        onClick = {
                            if (!viewModel.printNow(directSettings)) {
                                printAfterSelecting = true
                                showPrinterPicker = true
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("doc_print_now_button"),
                        height = 54.dp
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilledTonalButton(
                                onClick = { viewModel.exportDocuments(ExportFormat.PDF) },
                                enabled = result.isValid && !uiState.isBusy,
                                modifier = Modifier.height(42.dp).testTag("doc_save_pdf_button"),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Save PDF", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        item {
                            FilledTonalButton(
                                onClick = { viewModel.exportDocuments(ExportFormat.PDF) { onLaunchShareIntent(it) } },
                                enabled = result.isValid && !uiState.isBusy,
                                modifier = Modifier.height(42.dp).testTag("doc_share_button"),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Share PDF", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        item {
                            OutlinedButton(
                                onClick = { viewModel.exportDocuments(ExportFormat.JPG) },
                                enabled = result.isValid && !uiState.isBusy,
                                modifier = Modifier.height(42.dp).testTag("doc_save_jpg_button"),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("JPG", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        item {
                            OutlinedButton(
                                onClick = { viewModel.exportDocuments(ExportFormat.PNG) },
                                enabled = result.isValid && !uiState.isBusy,
                                modifier = Modifier.height(42.dp).testTag("doc_save_png_button"),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("PNG", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        item {
                            OutlinedButton(
                                onClick = { showSaveDialog = true },
                                enabled = uiState.documents.isNotEmpty(),
                                modifier = Modifier.height(42.dp).testTag("doc_save_project_button"),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Save", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (result.totalPages > 1) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items((0 until result.totalPages).toList()) { idx ->
                        FilterChip(
                            selected = safePage == idx,
                            onClick = { pageIndex = idx; scale = 1f; offset = Offset.Zero },
                            label = { Text("Sheet ${idx + 1}") }
                        )
                    }
                }
            }

            // Pinned full-height darkroom preview canvas — zero scroll clash with pan/zoom!
            AuroraGlassBackground(
                isDark = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clipToBounds()
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                scale = if (scale > 1.2f) 1f else 2.5f
                                offset = Offset.Zero
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val next = (scale * zoom).coerceIn(1f, 4.5f)
                            scale = next
                            val maxX = (canvasSize.width * (next - 1f)) / 2f
                            val maxY = (canvasSize.height * (next - 1f)) / 2f
                            offset = if (next <= 1.01f) Offset.Zero else Offset(
                                (offset.x + pan.x).coerceIn(-maxX, maxX),
                                (offset.y + pan.y).coerceIn(-maxY, maxY)
                            )
                        }
                    }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                ) {
                    InteractiveDocumentSheetCanvas(
                        pageIndex = safePage,
                        result = result,
                        config = cfg,
                        documents = uiState.documents,
                        selectedPlacementId = null,
                        interactive = false
                    )
                }
                Surface(
                    color = Color(0xCC0F172A),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(10.dp)
                ) {
                    Text(
                        text = "Pinch / double-tap to zoom (${String.format("%.1f", scale)}×) • ${result.chosenArrangementLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFE2E8F0),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }

    if (showSummaryDialog) {
        AlertDialog(
            onDismissRequest = { showSummaryDialog = false },
            title = { Text("Print Summary & Tips") },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        DocSummaryRow(
                            "Paper",
                            "${UnitConverter.formatDimensions(result.pageWidthMm, result.pageHeightMm, unit)} (${cfg.orientation.name.lowercase().replaceFirstChar { it.uppercase() }})"
                        )
                    }
                    item { DocSummaryRow("Layout Mode", result.chosenArrangementLabel) }
                    item { DocSummaryRow("Combined", "${uiState.documents.size} page(s) → ${result.totalPages} sheet(s)") }
                    item { DocSummaryRow("Resolution", "${cfg.exportDpi} DPI") }
                    item { HorizontalDivider() }
                    val docsById = uiState.documents.associateBy { it.id }
                    items(result.placements.size) { idx ->
                        val p = result.placements[idx]
                        val label = docsById[p.documentId]?.label ?: "Doc ${idx + 1}"
                        DocSummaryRow("$label (Sheet ${p.pageIndex + 1})", UnitConverter.formatDimensions(p.widthMm, p.heightMm, unit))
                    }
                    item { HorizontalDivider() }
                    item {
                        Text(
                            text = "• Select A4 paper and Actual Size / 100% scale in your print service. Use 5–8 mm margins on plain A4 paper to avoid hardware edge clipping.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    items(result.warnings) { warn ->
                        Text(text = "• $warn", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSummaryDialog = false }) { Text("Close") }
            }
        )
    }

    if (showPrinterPicker) {
        PrinterPickerDialog(
            controller = viewModel.directPrint,
            directState = directState,
            onDismiss = {
                showPrinterPicker = false
                printAfterSelecting = false
            },
            onPrinterChosen = {
                if (printAfterSelecting) {
                    printAfterSelecting = false
                    viewModel.printNow(directSettings)
                }
            }
        )
    }

    DirectPrintProgressDialog(
        jobState = directState.jobState,
        onCancel = { viewModel.directPrint.cancelActiveJob() },
        onDismiss = { viewModel.directPrint.dismissJobState() },
        onRetry = { viewModel.printNow(directSettings) },
        onChangePrinter = {
            printAfterSelecting = false
            showPrinterPicker = true
        }
    )

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Document Project") },
            text = {
                OutlinedTextField(
                    value = projectName,
                    onValueChange = { projectName = it },
                    label = { Text("Project Name") },
                    placeholder = { Text("e.g., Mother & Child Card A4") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveDocumentProject(projectName, asRecentPrint = false)
                    showSaveDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DocSummaryRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium)
    }
}
