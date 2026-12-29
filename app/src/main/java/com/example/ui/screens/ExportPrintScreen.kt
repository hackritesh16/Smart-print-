package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.export.ExportFormat
import com.example.core.model.QualityLevel
import com.example.core.print.PrintSettings
import com.example.core.units.UnitConverter
import com.example.ui.findActivity
import com.example.ui.viewmodel.SmartIdUiState
import com.example.ui.viewmodel.SmartIdViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportPrintScreen(
    uiState: SmartIdUiState,
    viewModel: SmartIdViewModel,
    onBack: () -> Unit,
    onLaunchShareIntent: (Intent) -> Unit,
    onOpenCalibration: () -> Unit,
    printSettings: PrintSettings = PrintSettings.DEFAULT,
    onOpenPrintSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    var showSaveProjectDialog by remember { mutableStateOf(false) }
    var projectNameInput by remember(uiState.currentProjectName) { mutableStateOf(uiState.currentProjectName) }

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
                    IconButton(onClick = onOpenPrintSettings, modifier = Modifier.testTag("export_print_settings_button")) {
                        Icon(Icons.Default.Tune, contentDescription = "Print Settings")
                    }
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

                // Print Settings Summary Card
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenPrintSettings)
                            .testTag("export_print_settings_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                Icons.Default.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Print Settings",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = printSettings.shortSummary(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = onOpenPrintSettings) {
                                Text("Customize")
                            }
                        }
                    }
                }

                // Primary Action: PRINT NOW (Android Print Service / Brother DCP-T730DW)
                item {
                    Button(
                        onClick = { viewModel.printNow(context.findActivity(), printSettings) },
                        enabled = layout.isValid && !uiState.isBusy && uiState.customers.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("export_print_now_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Print Now (Android Print Service)",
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
                                text = "• In the system print dialog, select the exact matching paper size (e.g., 4×6 in Photo Glossy or A4) and set scaling to 100% / Actual Size — avoid Fit-to-Page.",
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
