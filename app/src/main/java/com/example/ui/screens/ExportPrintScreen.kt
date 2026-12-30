package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.export.ExportFormat
import com.example.core.model.QualityLevel
import com.example.core.units.UnitConverter
import com.example.core.layout.LayoutPage
import com.example.core.model.CustomerPhotoItem
import com.example.core.model.PageOrientation
import com.example.core.model.PrintSheetConfig
import com.example.core.print.DirectImagePosition
import com.example.core.print.DirectImageScaling
import com.example.core.print.DirectPrintColorMode
import com.example.core.print.DirectPrintDocumentBuilder
import com.example.core.print.DirectPrintJobSettings
import com.example.ui.components.RealisticSheetPreviewCanvas
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.components.DirectPrintProgressDialog
import com.example.ui.components.DirectPrinterCard
import com.example.ui.components.PrinterPickerDialog
import com.example.ui.viewmodel.SmartIdUiState
import com.example.ui.viewmodel.SmartIdViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportPrintScreen(
    uiState: SmartIdUiState,
    viewModel: SmartIdViewModel,
    onBack: () -> Unit,
    onLaunchShareIntent: (Intent) -> Unit,
    onOpenCalibration: () -> Unit
) {
    var showSaveProjectDialog by remember { mutableStateOf(false) }
    var showPrinterPicker by remember { mutableStateOf(false) }
    var showFullPreviewDialog by remember { mutableStateOf(false) }
    var previewPageIndex by remember(uiState.layout.pages.size) { mutableIntStateOf(0) }
    var showPreviewRuler by remember { mutableStateOf(false) }
    var printAfterSelecting by remember { mutableStateOf(false) }
    var projectNameInput by remember(uiState.currentProjectName) { mutableStateOf(uiState.currentProjectName) }
    val directState by viewModel.directPrint.uiState.collectAsState()
    var directSettings by remember(
        uiState.config.paperPresetId,
        uiState.config.paperWidthMm,
        uiState.config.paperHeightMm,
        uiState.config.orientation
    ) {
        mutableStateOf(DirectPrintJobSettings.fromSheetConfig(uiState.config))
    }

    val cfg = uiState.config
    val layout = uiState.layout
    val unit = cfg.displayUnit
    val lowestDpi = uiState.dpiReports.values.minByOrNull { it.effectiveDpi }
    val activeCalib = uiState.activeCalibration

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Print & Export", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("export_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onOpenCalibration, modifier = Modifier.testTag("export_calibration_button")) {
                        Icon(Icons.Default.Straighten, contentDescription = "Printer Calibration")
                    }
                }
            )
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
                // Live Visual Sheet Preview (reflects AI BG removal, Paper, Orientation, Color/B&W, Margins, Scaling, Position!)
                if (layout.isValid && layout.pages.isNotEmpty()) {
                    item {
                        val safePageIdx = previewPageIndex.coerceIn(0, layout.pages.lastIndex)
                        LiveExportPreviewCard(
                            pages = layout.pages,
                            selectedPageIndex = safePageIdx,
                            onSelectPage = { previewPageIndex = it },
                            config = cfg,
                            customers = uiState.customers,
                            directSettings = directSettings,
                            showRuler = showPreviewRuler,
                            onToggleRuler = { showPreviewRuler = !showPreviewRuler },
                            onExpand = { showFullPreviewDialog = true }
                        )
                    }
                }

                // Final Job Summary Card
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Print Sheet Summary", style = MaterialTheme.typography.titleMedium)
                            SummaryRow(
                                "Paper Dimensions",
                                "${UnitConverter.formatDimensions(layout.pageWidthMm, layout.pageHeightMm, unit)} (${cfg.orientation.name.lowercase().replaceFirstChar { it.uppercase() }})"
                            )
                            SummaryRow(
                                "Photo Dimensions",
                                if (uiState.customers.any { it.useCustomSize }) "Mixed Customer Sizes" else UnitConverter.formatDimensions(cfg.photoWidthMm, cfg.photoHeightMm, unit)
                            )
                            SummaryRow("Total Copies", "${layout.totalCopiesPlaced} (${layout.copiesPerSheet}/sheet)")
                            SummaryRow("Total Pages", "${layout.totalPages} page(s)")
                            SummaryRow(
                                "Margins (T/B/L/R)",
                                "${UnitConverter.formatInputNumber(cfg.margins.topMm, unit)} / ${UnitConverter.formatInputNumber(cfg.margins.bottomMm, unit)} / ${UnitConverter.formatInputNumber(cfg.margins.leftMm, unit)} / ${UnitConverter.formatInputNumber(cfg.margins.rightMm, unit)} ${unit.symbol}"
                            )
                            SummaryRow(
                                "Spacing (H × V)",
                                if (cfg.spacing.autoSpacing) "Auto Even Spacing" else "${UnitConverter.formatValue(cfg.spacing.horizontalGapMm, unit)} × ${UnitConverter.formatValue(cfg.spacing.verticalGapMm, unit)}"
                            )
                            HorizontalDivider()
                            SummaryRow(
                                "Estimated Quality",
                                lowestDpi?.let { "${it.effectiveDpi} DPI — ${it.level.label}" } ?: "300 DPI Output"
                            )
                            SummaryRow(
                                "Calibration Profile",
                                activeCalib?.let {
                                    if (it.isCalibrated) "${it.printerName} (X:${String.format("%.3f", it.scaleX)}× Y:${String.format("%.3f", it.scaleY)}×)"
                                    else "${it.printerName} (1:1 Default)"
                                } ?: "1:1 Default"
                            )
                        }
                    }
                }

                // Low DPI Warning if applicable
                if (lowestDpi != null && lowestDpi.level == QualityLevel.LOW && lowestDpi.warningMessage != null) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(Icons.Default.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                                Text(
                                    text = lowestDpi.warningMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }

                // In-App Direct Printer Selector & Print Settings (Paper, Orientation, Color/B&W, Copies, Quality, Margins, Scaling, Position)
                item {
                    DirectPrinterCard(
                        directState = directState,
                        settings = directSettings,
                        onSettingsChange = { directSettings = it },
                        onOpenPrinterPicker = {
                            printAfterSelecting = false
                            showPrinterPicker = true
                        },
                        onRefreshStatus = { viewModel.directPrint.refreshSelectedPrinterStatus() }
                    )
                }

                // Primary Action: DIRECT IN-APP PRINT (Zero System Print Session)
                item {
                    Button(
                        onClick = {
                            if (!viewModel.printNow(directSettings)) {
                                printAfterSelecting = true
                                showPrinterPicker = true
                            }
                        },
                        enabled = layout.isValid && !uiState.isBusy && !directState.jobState.isActive && uiState.customers.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("export_print_now_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (directState.selectedPrinter == null) "Select Printer & Print" else "Print Directly",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Export Buttons Grid (PDF, 300 DPI JPG, 300 DPI PNG, Share Sheet)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { viewModel.exportSheet(ExportFormat.PDF) },
                                enabled = layout.isValid && !uiState.isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("export_save_pdf_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save PDF")
                            }
                            FilledTonalButton(
                                onClick = {
                                    viewModel.exportSheet(ExportFormat.PDF) { intent ->
                                        onLaunchShareIntent(intent)
                                    }
                                },
                                enabled = layout.isValid && !uiState.isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("export_share_sheet_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share Sheet")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.exportSheet(ExportFormat.JPG) },
                                enabled = layout.isValid && !uiState.isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("export_save_jpg_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save JPG (300 DPI)")
                            }
                            OutlinedButton(
                                onClick = { viewModel.exportSheet(ExportFormat.PNG) },
                                enabled = layout.isValid && !uiState.isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("export_save_png_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save PNG (300 DPI)")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showSaveProjectDialog = true },
                                enabled = uiState.customers.isNotEmpty(),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_save_project_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save Project")
                            }
                            OutlinedButton(
                                onClick = onOpenCalibration,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_open_calibration_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.Straighten, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Calibrate")
                            }
                        }
                    }
                }

                // Last Export Outcome Card
                uiState.lastExportOutcome?.let { outcome ->
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Last Export: ${outcome.format.label}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Text(
                                        text = outcome.savedLocationDescription,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                                TextButton(onClick = { onLaunchShareIntent(viewModel.exportManager.buildShareIntent(outcome)) }) {
                                    Text("Share")
                                }
                            }
                        }
                    }
                }

                // Brother DCP-T730DW & Exact Print Scale Guidance
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "100% Scale & Brother DCP-T730DW Print Tips",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Text(
                                text = "• Smart Print prints directly over Wi-Fi IPP (port 631 /ipp/print), RAW TCP (9100), or USB OTG — keeping your exact paper size, orientation, color/B&W, copies, quality, margins, and 100% Actual Size scale inside the app.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "• Borderless printing expands the image slightly on most inkjet drivers, which can enlarge photos by 1–3%. Use standard 5 mm margins or run Print Calibration to verify physical millimetres with a ruler.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (cfg.margins.hasZeroMargin) {
                                Text(
                                    text = "• Notice: 0 mm margins are currently active. If your printer is not in borderless mode, outer edges may be clipped.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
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

    if (showFullPreviewDialog && layout.pages.isNotEmpty()) {
        val safePageIdx = previewPageIndex.coerceIn(0, layout.pages.lastIndex)
        FullScreenExportPreviewDialog(
            pages = layout.pages,
            selectedPageIndex = safePageIdx,
            onSelectPage = { previewPageIndex = it },
            config = cfg,
            customers = uiState.customers,
            directSettings = directSettings,
            showRuler = showPreviewRuler,
            onToggleRuler = { showPreviewRuler = !showPreviewRuler },
            onDismiss = { showFullPreviewDialog = false }
        )
    }

    if (showSaveProjectDialog) {
        AlertDialog(
            onDismissRequest = { showSaveProjectDialog = false },
            title = { Text("Save Project Offline") },
            text = {
                OutlinedTextField(
                    value = projectNameInput,
                    onValueChange = { projectNameInput = it },
                    label = { Text("Project Name") },
                    placeholder = { Text("e.g., Sharma Passport Batch") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveCurrentProject(projectNameInput, asRecentPrint = false)
                        showSaveProjectDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveProjectDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun LiveExportPreviewCard(
    pages: List<LayoutPage>,
    selectedPageIndex: Int,
    onSelectPage: (Int) -> Unit,
    config: PrintSheetConfig,
    customers: List<CustomerPhotoItem>,
    directSettings: DirectPrintJobSettings,
    showRuler: Boolean,
    onToggleRuler: () -> Unit,
    onExpand: () -> Unit
) {
    val activePage = pages.getOrNull(selectedPageIndex) ?: return
    val orientLabel = if (directSettings.orientation == PageOrientation.PORTRAIT) "Portrait" else "Landscape"

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF0C142B),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("export_preview_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top bar inside preview card
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(NeonCyan)
                    )
                    Text(
                        text = "LIVE PREVIEW",
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = NeonCyan
                    )
                    Text(
                        text = "• ${directSettings.paperLabel()} $orientLabel",
                        fontFamily = MonoFontFamily,
                        fontSize = 10.5.sp,
                        color = Color(0xFFD1DDF5)
                    )
                    if (directSettings.copies > 1) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = NeonPurple.copy(alpha = 0.24f),
                            border = BorderStroke(0.8.dp, NeonPurple.copy(alpha = 0.65f))
                        ) {
                            Text(
                                text = "×${directSettings.copies}",
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onToggleRuler,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Straighten,
                            contentDescription = "Toggle ruler",
                            tint = if (showRuler) NeonCyan else Color(0xFF94A3B8),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(
                        onClick = onExpand,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("export_preview_expand_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fullscreen,
                            contentDescription = "Expand preview",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Interactive Sheet Surface matching target paper, margins, scaling, position & Color/B&W
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF070C1E))
                    .clickable(onClick = onExpand),
                contentAlignment = Alignment.Center
            ) {
                ExportStyledSheetPreview(
                    page = activePage,
                    config = config,
                    customers = customers,
                    directSettings = directSettings,
                    showRuler = showRuler,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                )

                // Color / B&W live indicator chip
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xC8070C1E),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.22f)),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "${directSettings.colorMode.label} • ${directSettings.scaling.label}",
                        fontFamily = MonoFontFamily,
                        fontSize = 10.sp,
                        color = Color(0xFFE2E8F0),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            // Multi-page switcher
            if (pages.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pages.forEachIndexed { idx, p ->
                        FilterChip(
                            selected = idx == selectedPageIndex,
                            onClick = { onSelectPage(idx) },
                            label = {
                                Text(
                                    text = "Page ${idx + 1} (${p.slots.size})",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 11.sp
                                )
                            }
                        )
                    }
                }
            }

            Text(
                text = "Tap preview to zoom • Updates live with Paper, Orientation, Color/B&W, Margins & Scaling",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF94A3B8)
            )
        }
    }
}

@Composable
private fun ExportStyledSheetPreview(
    page: LayoutPage,
    config: PrintSheetConfig,
    customers: List<CustomerPhotoItem>,
    directSettings: DirectPrintJobSettings,
    showRuler: Boolean,
    modifier: Modifier = Modifier
) {
    val targetW = directSettings.effectiveWidthMm.toFloat().coerceAtLeast(10f)
    val targetH = directSettings.effectiveHeightMm.toFloat().coerceAtLeast(10f)
    val paperAspect = (targetW / targetH).coerceIn(0.35f, 2.8f)

    // Live GPU Color/B&W and Draft ink-save preview filter (zero bitmap re-render!)
    val previewColorFilter = remember(directSettings.colorMode, directSettings.quality) {
        if (directSettings.colorMode == DirectPrintColorMode.COLOR && !directSettings.quality.isInkSave) {
            null
        } else {
            val cm = ColorMatrix()
            if (directSettings.colorMode == DirectPrintColorMode.MONOCHROME) {
                cm.setToSaturation(0f)
            }
            if (directSettings.quality.isInkSave) {
                val c = 0.88f
                val lift = 22f
                cm.timesAssign(
                    ColorMatrix(
                        floatArrayOf(
                            c, 0f, 0f, 0f, lift,
                            0f, c, 0f, 0f, lift,
                            0f, 0f, c, 0f, lift,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            ColorFilter.colorMatrix(cm)
        }
    }

    val filterPaint = remember(previewColorFilter) {
        previewColorFilter?.let { cf -> Paint().apply { colorFilter = cf } }
    }

    // Visual inset reflecting DirectPrint extra margins + scaling + position proportionally on the target paper!
    val fracL = (directSettings.marginLeftMm / targetW).toFloat().coerceIn(0f, 0.35f)
    val fracR = (directSettings.marginRightMm / targetW).toFloat().coerceIn(0f, 0.35f)
    val fracT = (directSettings.marginTopMm / targetH).toFloat().coerceIn(0f, 0.35f)
    val fracB = (directSettings.marginBottomMm / targetH).toFloat().coerceIn(0f, 0.35f)

    val alignment = when (directSettings.position) {
        DirectImagePosition.CENTER -> Alignment.Center
        DirectImagePosition.TOP_LEFT -> Alignment.TopStart
        DirectImagePosition.TOP_CENTER -> Alignment.TopCenter
        DirectImagePosition.BOTTOM_CENTER -> Alignment.BottomCenter
    }

    val scaleFactor = when (directSettings.scaling) {
        DirectImageScaling.ACTUAL_SIZE -> 1.0f
        DirectImageScaling.FIT_TO_PAGE -> 0.96f
        DirectImageScaling.FILL_PAGE -> 1.06f
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .aspectRatio(paperAspect, matchHeightConstraintsFirst = true)
                .shadow(12.dp, RoundedCornerShape(4.dp))
                .clip(RoundedCornerShape(4.dp))
                .background(Color.White)
                .then(
                    if (filterPaint != null) {
                        Modifier.drawWithContent {
                            drawIntoCanvas { canvas ->
                                canvas.saveLayer(Rect(0f, 0f, size.width, size.height), filterPaint)
                                drawContent()
                                canvas.restore()
                            }
                        }
                    } else Modifier
                )
        ) {
            var sheetSize by remember { mutableStateOf(IntSize.Zero) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { sheetSize = it }
            ) {
                val placement = if (sheetSize.width > 0 && sheetSize.height > 0) {
                    DirectPrintDocumentBuilder.computePlacementRect(
                        sourceWidthPt = page.pageWidthMm.toFloat(),
                        sourceHeightPt = page.pageHeightMm.toFloat(),
                        pageWidthPt = targetW,
                        pageHeightPt = targetH,
                        marginLeftPt = directSettings.marginLeftMm.toFloat(),
                        marginTopPt = directSettings.marginTopMm.toFloat(),
                        marginRightPt = directSettings.marginRightMm.toFloat(),
                        marginBottomPt = directSettings.marginBottomMm.toFloat(),
                        scaling = directSettings.scaling,
                        position = directSettings.position
                    )
                } else null

                val density = androidx.compose.ui.platform.LocalDensity.current.density
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = if (sheetSize.width > 0) (sheetSize.width * fracL / density).dp else 0.dp,
                            end = if (sheetSize.width > 0) (sheetSize.width * fracR / density).dp else 0.dp,
                            top = if (sheetSize.height > 0) (sheetSize.height * fracT / density).dp else 0.dp,
                            bottom = if (sheetSize.height > 0) (sheetSize.height * fracB / density).dp else 0.dp
                        ),
                    contentAlignment = alignment
                ) {
                    val tx = if (placement != null && sheetSize.width > 0) {
                        ((placement.left + placement.width / 2f) - targetW / 2f) / targetW * sheetSize.width
                    } else 0f
                    val ty = if (placement != null && sheetSize.height > 0) {
                        ((placement.top + placement.height / 2f) - targetH / 2f) / targetH * sheetSize.height
                    } else 0f
                    RealisticSheetPreviewCanvas(
                        page = page,
                        config = config,
                        customers = customers,
                        showRuler = showRuler,
                        showMarginGuides = true,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scaleFactor
                                scaleY = scaleFactor
                                if (directSettings.scaling == DirectImageScaling.ACTUAL_SIZE && directSettings.hasMargins) {
                                    translationX = tx * 0.2f
                                    translationY = ty * 0.2f
                                }
                            }
                    )
                }

                // Subtle extra-margin border hint when extra print margins > 0 mm
                if (directSettings.hasMargins && sheetSize.width > 0 && sheetSize.height > 0) {
                    val density = androidx.compose.ui.platform.LocalDensity.current.density
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                start = (sheetSize.width * fracL / density).dp,
                                end = (sheetSize.width * fracR / density).dp,
                                top = (sheetSize.height * fracT / density).dp,
                                bottom = (sheetSize.height * fracB / density).dp
                            )
                            .border(1.dp, Color(0x882563EB))
                    )
                }
            }
        }
    }
}

@Composable
private fun FullScreenExportPreviewDialog(
    pages: List<LayoutPage>,
    selectedPageIndex: Int,
    onSelectPage: (Int) -> Unit,
    config: PrintSheetConfig,
    customers: List<CustomerPhotoItem>,
    directSettings: DirectPrintJobSettings,
    showRuler: Boolean,
    onToggleRuler: () -> Unit,
    onDismiss: () -> Unit
) {
    val activePage = pages.getOrNull(selectedPageIndex) ?: return
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color(0xFF070C1E),
            modifier = Modifier.fillMaxSize()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close preview", tint = Color.White)
                        }
                        Column {
                            Text(
                                text = "Sheet Print Preview",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Text(
                                text = directSettings.compactSummary(),
                                fontFamily = MonoFontFamily,
                                fontSize = 10.5.sp,
                                color = NeonCyan
                            )
                        }
                    }
                    Row {
                        IconButton(onClick = onToggleRuler) {
                            Icon(
                                Icons.Default.Straighten,
                                contentDescription = "Toggle ruler",
                                tint = if (showRuler) NeonCyan else Color(0xFF94A3B8)
                            )
                        }
                        IconButton(onClick = { scale = 1f; offset = Offset.Zero }) {
                            Icon(
                                Icons.Default.CenterFocusStrong,
                                contentDescription = "Reset zoom",
                                tint = Color.White
                            )
                        }
                    }
                }

                // Multi-page strip
                if (pages.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pages.forEachIndexed { idx, p ->
                            FilterChip(
                                selected = idx == selectedPageIndex,
                                onClick = {
                                    onSelectPage(idx)
                                    scale = 1f
                                    offset = Offset.Zero
                                },
                                label = { Text("Page ${idx + 1} (${p.slots.size})") }
                            )
                        }
                    }
                }

                // Pinch-Zoomable Full Canvas
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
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
                                val nextScale = (scale * zoom).coerceIn(1f, 4.5f)
                                scale = nextScale
                                val maxX = (canvasSize.width * (nextScale - 1f)) / 2f
                                val maxY = (canvasSize.height * (nextScale - 1f)) / 2f
                                offset = if (nextScale <= 1.01f) {
                                    Offset.Zero
                                } else {
                                    Offset(
                                        x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                        y = (offset.y + pan.y).coerceIn(-maxY, maxY)
                                    )
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    ExportStyledSheetPreview(
                        page = activePage,
                        config = config,
                        customers = customers,
                        directSettings = directSettings,
                        showRuler = showRuler,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            }
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${String.format("%.1f", scale)}× • Pinch or double-tap to zoom",
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp,
                        color = Color(0xFF94A3B8)
                    )
                }
            }
        }
    }
}
