package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.export.ExportFormat
import com.example.core.units.UnitConverter
import com.example.ui.findActivity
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
    var showSaveDialog by remember { mutableStateOf(false) }
    var projectName by remember(uiState.currentProjectName) { mutableStateOf(uiState.currentProjectName) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Preview & Print", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "${UnitConverter.formatDimensions(result.pageWidthMm, result.pageHeightMm, unit)} • ${result.totalPages} sheet(s)",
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
                    IconButton(onClick = { scale = 1f; offset = Offset.Zero }) {
                        Icon(Icons.Default.CenterFocusStrong, contentDescription = "Reset Zoom")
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
                if (result.totalPages > 1) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items((0 until result.totalPages).toList()) { idx ->
                                FilterChip(
                                    selected = safePage == idx,
                                    onClick = { pageIndex = idx; scale = 1f; offset = Offset.Zero },
                                    label = { Text("Sheet ${idx + 1}") }
                                )
                            }
                        }
                    }
                }

                // Full-Page Zoom & Pan Preview
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF101926))
                            .clipToBounds()
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val next = (scale * zoom).coerceIn(1f, 4.5f)
                                    scale = next
                                    offset = if (next <= 1.01f) Offset.Zero else Offset(
                                        (offset.x + pan.x).coerceIn(-500f * next, 500f * next),
                                        (offset.y + pan.y).coerceIn(-500f * next, 500f * next)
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
                                .padding(8.dp)
                        ) {
                            Text(
                                text = "Pinch to zoom (${String.format("%.1f", scale)}×) • 300 DPI Exact Export Geometry",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFE2E8F0),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Paper & Printed Document Dimensions Confirmation Summary
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Paper & Final Printed Dimensions", style = MaterialTheme.typography.titleMedium)
                            DocSummaryRow(
                                "Paper",
                                "${UnitConverter.formatDimensions(result.pageWidthMm, result.pageHeightMm, unit)} (${cfg.orientation.name.lowercase().replaceFirstChar { it.uppercase() }})"
                            )
                            DocSummaryRow("Layout Mode", result.chosenArrangementLabel)
                            DocSummaryRow("Combined Documents", "${uiState.documents.size} page(s) → ${result.totalPages} sheet(s)")
                            DocSummaryRow("Output Resolution", "${cfg.exportDpi} DPI (Lossless Text Preservation)")
                            HorizontalDivider()
                            val docsById = uiState.documents.associateBy { it.id }
                            result.placements.forEachIndexed { idx, p ->
                                val label = docsById[p.documentId]?.label ?: "Doc ${idx + 1}"
                                DocSummaryRow(
                                    "$label (Sheet ${p.pageIndex + 1})",
                                    UnitConverter.formatDimensions(p.widthMm, p.heightMm, unit)
                                )
                            }
                        }
                    }
                }

                // Primary Print Now Button
                item {
                    Button(
                        onClick = { viewModel.printNow(context.findActivity()) },
                        enabled = result.isValid && !uiState.isBusy && result.totalPages > 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("doc_print_now_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Print Now (Android Print Service)", fontWeight = FontWeight.Bold)
                    }
                }

                // Export Actions (PDF, JPG, PNG, Share, Save Project)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            FilledTonalButton(
                                onClick = { viewModel.exportDocuments(ExportFormat.PDF) },
                                enabled = result.isValid && !uiState.isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("doc_save_pdf_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save PDF")
                            }
                            FilledTonalButton(
                                onClick = {
                                    viewModel.exportDocuments(ExportFormat.PDF) { onLaunchShareIntent(it) }
                                },
                                enabled = result.isValid && !uiState.isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("doc_share_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share PDF")
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { viewModel.exportDocuments(ExportFormat.JPG) },
                                enabled = result.isValid && !uiState.isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("doc_save_jpg_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save JPG")
                            }
                            OutlinedButton(
                                onClick = { viewModel.exportDocuments(ExportFormat.PNG) },
                                enabled = result.isValid && !uiState.isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("doc_save_png_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save PNG")
                            }
                        }

                        OutlinedButton(
                            onClick = { showSaveDialog = true },
                            enabled = uiState.documents.isNotEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("doc_save_project_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Document Project Offline")
                        }
                    }
                }

                // Last export confirmation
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
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Saved ${outcome.format.label}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                                    Text(outcome.savedLocationDescription, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                                }
                                TextButton(onClick = { onLaunchShareIntent(viewModel.exportAndPrintManager.buildShareIntent(outcome)) }) {
                                    Text("Share")
                                }
                            }
                        }
                    }
                }

                // Brother DCP-T730DW & Printer Margin Guidance
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                                Text("Printing Tips (Brother DCP-T730DW & A4 Printers)", style = MaterialTheme.typography.titleSmall)
                            }
                            Text(
                                text = "• Select A4 paper and Actual Size / 100% scale in your print service. Use 5–8 mm margins on plain A4 paper to avoid hardware edge clipping.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            result.warnings.forEach { warn ->
                                Text(text = "• $warn", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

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
