package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.BorderOuter
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Margin
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SpaceBar
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.layout.CuttingGuideGeometry
import com.example.core.model.BorderMode
import com.example.core.model.CuttingGuideMode
import com.example.core.model.CuttingLineStyle
import com.example.core.model.PageOrientation
import com.example.core.model.PaperSizePreset
import com.example.core.model.PhotoSizePreset
import com.example.core.model.QualityLevel
import com.example.core.units.PhysicalUnit
import com.example.core.units.UnitConverter
import com.example.ui.components.ColorSwatchRow
import com.example.ui.components.DecimalMeasureSlider
import com.example.ui.components.ExpandableSectionCard
import com.example.ui.viewmodel.SmartIdUiState
import com.example.ui.viewmodel.SmartIdViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SetupScreen(
    uiState: SmartIdUiState,
    viewModel: SmartIdViewModel,
    onBack: () -> Unit,
    onAddPhoto: () -> Unit,
    onReplacePhoto: () -> Unit,
    onOpenEditor: (String) -> Unit,
    onOpenShopMode: () -> Unit,
    onOpenPreview: () -> Unit,
    onOpenExport: () -> Unit
) {
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var presetNameInput by remember { mutableStateOf("") }

    val config = uiState.config
    val layout = uiState.layout
    val activeCustomer = uiState.activeCustomer
    val unit = config.displayUnit

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Photo & Sheet Setup", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = if (layout.isValid) {
                                "${layout.copiesPerSheet}/sheet • ${layout.totalPages} page(s) • ${layout.remainingUnusedSlots} open slots"
                            } else {
                                "Check layout settings"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (layout.isValid) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("setup_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenShopMode,
                        modifier = Modifier.testTag("setup_shop_mode_button")
                    ) {
                        Icon(Icons.Default.Groups, contentDescription = "Multi-Photo Shop Mode")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenPreview,
                        enabled = layout.isValid && uiState.customers.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("setup_preview_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Live Preview")
                    }
                    Button(
                        onClick = onOpenExport,
                        enabled = layout.isValid && uiState.customers.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("setup_print_export_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Print / Export")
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Validation Error Banner
                if (!layout.isValid && layout.errorMessage != null) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("layout_error_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    Icons.Default.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = layout.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }

                // Selected Photo Card & Quick Edit / Replace / Add
                item {
                    SelectedPhotoCard(
                        uiState = uiState,
                        onAddPhoto = onAddPhoto,
                        onReplacePhoto = onReplacePhoto,
                        onRemoveActive = { activeCustomer?.let { viewModel.removeCustomer(it.id) } },
                        onSelectCustomer = { viewModel.selectCustomer(it) },
                        onEditPhoto = { activeCustomer?.let { onOpenEditor(it.id) } }
                    )
                }

                // Copy Count Selector ("How many copies do you need?")
                if (activeCustomer != null) {
                    item {
                        CopySelectionCard(
                            customerLabel = if (uiState.customers.size > 1) activeCustomer.label else null,
                            copies = activeCustomer.copies,
                            copiesPerSheet = layout.copiesPerSheet,
                            totalPages = layout.totalPages,
                            onCopiesChange = { viewModel.updateActiveCopies(it) }
                        )
                    }
                }

                // Passport Photo Size Settings
                item {
                    PhotoSizeSectionCard(
                        uiState = uiState,
                        viewModel = viewModel
                    )
                }

                // Paper Size & Orientation
                item {
                    PaperSizeSectionCard(
                        uiState = uiState,
                        viewModel = viewModel
                    )
                }

                // Advanced Expandable: Margins
                item {
                    val m = config.margins
                    ExpandableSectionCard(
                        title = "Page Margins",
                        summary = if (m.linked) {
                            "All: ${UnitConverter.formatValue(m.topMm, unit)}"
                        } else {
                            "T:${UnitConverter.formatInputNumber(m.topMm, unit)} B:${UnitConverter.formatInputNumber(m.bottomMm, unit)} L:${UnitConverter.formatInputNumber(m.leftMm, unit)} R:${UnitConverter.formatInputNumber(m.rightMm, unit)} ${unit.symbol}"
                        },
                        icon = Icons.Default.Margin,
                        modifier = Modifier.testTag("section_margins")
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
                                Icon(
                                    if (m.linked) Icons.Default.Link else Icons.Default.LinkOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("Link all margins", style = MaterialTheme.typography.bodyMedium)
                                Switch(
                                    checked = m.linked,
                                    onCheckedChange = { linked ->
                                        viewModel.updateMargins { cur ->
                                            if (linked) cur.copy(
                                                linked = true,
                                                bottomMm = cur.topMm,
                                                leftMm = cur.topMm,
                                                rightMm = cur.topMm
                                            ) else cur.copy(linked = false)
                                        }
                                    }
                                )
                            }
                            TextButton(onClick = { viewModel.resetMargins() }) {
                                Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reset 5 mm")
                            }
                        }

                        if (m.linked) {
                            DecimalMeasureSlider(
                                label = "All Page Margins",
                                valueMm = m.topMm,
                                unit = unit,
                                rangeMm = 0f..30f,
                                onValueMmChange = { v ->
                                    viewModel.updateMargins {
                                        it.copy(topMm = v, bottomMm = v, leftMm = v, rightMm = v)
                                    }
                                }
                            )
                        } else {
                            DecimalMeasureSlider("Top Margin", m.topMm, unit, 0f..30f, { v ->
                                viewModel.updateMargins { it.copy(topMm = v) }
                            })
                            DecimalMeasureSlider("Bottom Margin", m.bottomMm, unit, 0f..30f, { v ->
                                viewModel.updateMargins { it.copy(bottomMm = v) }
                            })
                            DecimalMeasureSlider("Left Margin", m.leftMm, unit, 0f..30f, { v ->
                                viewModel.updateMargins { it.copy(leftMm = v) }
                            })
                            DecimalMeasureSlider("Right Margin", m.rightMm, unit, 0f..30f, { v ->
                                viewModel.updateMargins { it.copy(rightMm = v) }
                            })
                        }

                        if (m.hasZeroMargin) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "0 mm margin warning: Non-borderless printers clip 3–5 mm edges, and borderless printing may expand/trim outer photos slightly.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }

                // Advanced Expandable: Spacing / Gaps
                item {
                    val s = config.spacing
                    ExpandableSectionCard(
                        title = "Photo Spacing / Gaps",
                        summary = if (s.autoSpacing) {
                            "Auto Even Spacing"
                        } else {
                            "H: ${UnitConverter.formatValue(s.horizontalGapMm, unit)} • V: ${UnitConverter.formatValue(s.verticalGapMm, unit)}"
                        },
                        icon = Icons.Default.SpaceBar,
                        modifier = Modifier.testTag("section_spacing")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto Spacing", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Evenly distribute leftover space across sheet",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = s.autoSpacing,
                                onCheckedChange = { auto -> viewModel.updateSpacing { it.copy(autoSpacing = auto) } }
                            )
                        }

                        if (!s.autoSpacing) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    if (s.linked) Icons.Default.Link else Icons.Default.LinkOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("Link horizontal & vertical gaps", style = MaterialTheme.typography.bodyMedium)
                                Spacer(modifier = Modifier.weight(1f))
                                Switch(
                                    checked = s.linked,
                                    onCheckedChange = { linked ->
                                        viewModel.updateSpacing { cur ->
                                            if (linked) cur.copy(linked = true, verticalGapMm = cur.horizontalGapMm)
                                            else cur.copy(linked = false)
                                        }
                                    }
                                )
                            }

                            if (s.linked) {
                                DecimalMeasureSlider(
                                    label = "Gap Between Photos",
                                    valueMm = s.horizontalGapMm,
                                    unit = unit,
                                    rangeMm = 0f..20f,
                                    onValueMmChange = { v ->
                                        viewModel.updateSpacing { it.copy(horizontalGapMm = v, verticalGapMm = v) }
                                    }
                                )
                            } else {
                                DecimalMeasureSlider("Horizontal Gap", s.horizontalGapMm, unit, 0f..20f, { v ->
                                    viewModel.updateSpacing { it.copy(horizontalGapMm = v) }
                                })
                                DecimalMeasureSlider("Vertical Gap", s.verticalGapMm, unit, 0f..20f, { v ->
                                    viewModel.updateSpacing { it.copy(verticalGapMm = v) }
                                })
                            }
                        }
                    }
                }

                // Advanced Expandable: Custom Photo Borders
                item {
                    val b = config.border
                    ExpandableSectionCard(
                        title = "Photo Borders",
                        summary = if (!b.enabled) "OFF" else "${if (b.mode == BorderMode.INSIDE) "Inside" else "Outside"} • ${String.format("%.1f", b.thicknessMm)} mm • ${if (b.roundedCorners) "Rounded" else "Square"}",
                        icon = Icons.Default.BorderOuter,
                        modifier = Modifier.testTag("section_borders")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Enable Photo Border", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = b.enabled,
                                onCheckedChange = { on -> viewModel.updateBorder { it.copy(enabled = on) } }
                            )
                        }

                        if (b.enabled) {
                            Text("Border Placement Mode", style = MaterialTheme.typography.labelLarge)
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                SegmentedButton(
                                    selected = b.mode == BorderMode.INSIDE,
                                    onClick = { viewModel.updateBorder { it.copy(mode = BorderMode.INSIDE) } },
                                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                                ) { Text("Inside Border") }
                                SegmentedButton(
                                    selected = b.mode == BorderMode.OUTSIDE,
                                    onClick = { viewModel.updateBorder { it.copy(mode = BorderMode.OUTSIDE) } },
                                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                                ) { Text("Outside Border") }
                            }
                            Text(
                                text = if (b.mode == BorderMode.INSIDE) {
                                    "Inside Border stays strictly within ${UnitConverter.formatDimensions(config.photoWidthMm, config.photoHeightMm, unit)}."
                                } else {
                                    "Outside Border adds ${String.format("%.1f", b.thicknessMm * 2)} mm to each slot and is included in layout math so photos never overlap."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            DecimalMeasureSlider(
                                label = "Border Thickness",
                                valueMm = b.thicknessMm,
                                unit = PhysicalUnit.MM,
                                rangeMm = 0.2f..5f,
                                onValueMmChange = { v -> viewModel.updateBorder { it.copy(thicknessMm = v) } }
                            )

                            Text("Border Color", style = MaterialTheme.typography.labelLarge)
                            ColorSwatchRow(
                                selectedColorArgb = b.colorArgb,
                                onSelectColor = { c -> viewModel.updateBorder { it.copy(colorArgb = c) } }
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Rounded Corners", style = MaterialTheme.typography.bodyMedium)
                                Switch(
                                    checked = b.roundedCorners,
                                    onCheckedChange = { r -> viewModel.updateBorder { it.copy(roundedCorners = r) } }
                                )
                            }
                            if (b.roundedCorners) {
                                DecimalMeasureSlider(
                                    label = "Corner Radius",
                                    valueMm = b.cornerRadiusMm,
                                    unit = PhysicalUnit.MM,
                                    rangeMm = 0.5f..6f,
                                    onValueMmChange = { v -> viewModel.updateBorder { it.copy(cornerRadiusMm = v) } }
                                )
                            }
                        }
                    }
                }

                // Advanced Expandable: Cutting Guides (3 Modes: Original / Center-Gap / Exact-Size)
                item {
                    val g = config.cuttingGuides
                    val activePage = layout.pages.firstOrNull()
                    val guidePlan = remember(activePage, config) {
                        activePage?.let { CuttingGuideGeometry.computeForPage(it, config) }
                    }
                    ExpandableSectionCard(
                        title = "Cutting Guides",
                        summary = if (g.enabled) {
                            "${g.mode.label} • ${g.lineStyle.label} • ${String.format("%.2f", g.strokeWidthMm)} mm"
                        } else {
                            "OFF"
                        },
                        icon = Icons.Default.ContentCut,
                        modifier = Modifier.testTag("section_cutting_guides")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Enable Cutting Guides", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Guides never alter photo size, spacing, or sheet capacity",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = g.enabled,
                                onCheckedChange = { on -> viewModel.updateCuttingGuides { it.copy(enabled = on) } },
                                modifier = Modifier.testTag("cutting_guides_toggle")
                            )
                        }

                        if (g.enabled) {
                            Text("Cutting Mode", style = MaterialTheme.typography.labelLarge)
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                CuttingGuideMode.entries.forEachIndexed { index, mode ->
                                    SegmentedButton(
                                        selected = g.mode == mode,
                                        onClick = { viewModel.updateCuttingGuides { it.copy(mode = mode) } },
                                        shape = SegmentedButtonDefaults.itemShape(index, CuttingGuideMode.entries.size),
                                        modifier = Modifier.testTag("cutting_mode_${mode.name.lowercase()}")
                                    ) {
                                        Text(mode.label, maxLines = 1)
                                    }
                                }
                            }
                            Text(
                                text = g.mode.shortDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            // Mode-specific warnings (e.g., 0 mm gap in Center-Gap or tight margins in Exact-Size)
                            guidePlan?.warnings?.forEach { warning ->
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            Icons.Default.WarningAmber,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = warning,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }

                            guidePlan?.infoNotes?.forEach { note ->
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            Text("Line Style", style = MaterialTheme.typography.labelLarge)
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                CuttingLineStyle.entries.forEachIndexed { index, style ->
                                    SegmentedButton(
                                        selected = g.lineStyle == style,
                                        onClick = { viewModel.updateCuttingGuides { it.copy(lineStyle = style) } },
                                        shape = SegmentedButtonDefaults.itemShape(index, CuttingLineStyle.entries.size),
                                        modifier = Modifier.testTag("cutting_style_${style.name.lowercase()}")
                                    ) {
                                        Text(style.label)
                                    }
                                }
                            }

                            DecimalMeasureSlider(
                                label = "Line Thickness",
                                valueMm = g.strokeWidthMm,
                                unit = PhysicalUnit.MM,
                                rangeMm = 0.1f..1.5f,
                                onValueMmChange = { v ->
                                    viewModel.updateCuttingGuides { it.copy(strokeWidthMm = v.coerceIn(0.1, 1.5)) }
                                }
                            )

                            Text("Line Color (Black / Gray / Red / Custom)", style = MaterialTheme.typography.labelLarge)
                            ColorSwatchRow(
                                selectedColorArgb = g.colorArgb,
                                onSelectColor = { c -> viewModel.updateCuttingGuides { it.copy(colorArgb = c) } },
                                colors = listOf(
                                    "Black" to 0xFF111827L,
                                    "Gray" to 0xFF64748BL,
                                    "Red" to 0xFFC62828L,
                                    "Blue" to 0xFF0061A4L,
                                    "Emerald" to 0xFF0A7E5CL,
                                    "Amber" to 0xFFB45309L
                                )
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = { viewModel.resetCuttingGuides() },
                                    modifier = Modifier.testTag("cutting_guides_reset_button")
                                ) {
                                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Reset to Default")
                                }
                            }
                        }
                    }
                }

                // Advanced Expandable: Saved Presets
                item {
                    ExpandableSectionCard(
                        title = "Saved Presets",
                        summary = "${uiState.presets.size} saved configurations",
                        icon = Icons.Default.BookmarkBorder,
                        modifier = Modifier.testTag("section_presets")
                    ) {
                        FilledTonalButton(
                            onClick = { showSavePresetDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("save_preset_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Current Settings as Preset")
                        }
                        uiState.presets.forEach { preset ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.applyPreset(preset) }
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
                                            "${UnitConverter.formatDimensions(preset.config.photoWidthMm, preset.config.photoHeightMm, preset.config.displayUnit)} on ${UnitConverter.formatDimensions(preset.config.effectivePaperWidthMm, preset.config.effectivePaperHeightMm, preset.config.displayUnit)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deletePreset(preset.id) }) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Delete preset",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    if (showSavePresetDialog) {
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            title = { Text("Save Named Preset") },
            text = {
                OutlinedTextField(
                    value = presetNameInput,
                    onValueChange = { presetNameInput = it },
                    label = { Text("Preset Name") },
                    placeholder = { Text("e.g., Brother 4x6 — 35x45mm") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (presetNameInput.isNotBlank()) {
                            viewModel.saveCurrentAsPreset(presetNameInput)
                            presetNameInput = ""
                            showSavePresetDialog = false
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SelectedPhotoCard(
    uiState: SmartIdUiState,
    onAddPhoto: () -> Unit,
    onReplacePhoto: () -> Unit,
    onRemoveActive: () -> Unit,
    onSelectCustomer: (String) -> Unit,
    onEditPhoto: () -> Unit
) {
    val active = uiState.activeCustomer
    val dpiReport = active?.let { uiState.dpiReports[it.id] }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (active == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("No photo selected yet", style = MaterialTheme.typography.titleMedium)
                    Button(onClick = onAddPhoto) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import Photo")
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = File(active.imagePath),
                        contentDescription = active.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 72.dp, height = 90.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(onClick = onEditPhoto)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (uiState.customers.size > 1) active.label else "Selected Portrait",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${active.originalWidthPx} × ${active.originalHeightPx} px",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (dpiReport != null) {
                            val badgeColor = when (dpiReport.level) {
                                QualityLevel.EXCELLENT -> MaterialTheme.colorScheme.tertiaryContainer
                                QualityLevel.GOOD -> MaterialTheme.colorScheme.secondaryContainer
                                QualityLevel.LOW -> MaterialTheme.colorScheme.errorContainer
                            }
                            val badgeText = when (dpiReport.level) {
                                QualityLevel.EXCELLENT -> MaterialTheme.colorScheme.onTertiaryContainer
                                QualityLevel.GOOD -> MaterialTheme.colorScheme.onSecondaryContainer
                                QualityLevel.LOW -> MaterialTheme.colorScheme.onErrorContainer
                            }
                            Surface(color = badgeColor, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = "${dpiReport.effectiveDpi} DPI • ${dpiReport.level.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeText,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                // Multi-customer switcher strip if multiple photos loaded
                if (uiState.customers.size > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(uiState.customers, key = { it.id }) { item ->
                            FilterChip(
                                selected = item.id == active.id,
                                onClick = { onSelectCustomer(item.id) },
                                label = { Text("${item.label} (${item.copies}×)") }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onEditPhoto,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("setup_edit_photo_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Crop & Edit")
                    }
                    OutlinedButton(
                        onClick = onReplacePhoto,
                        modifier = Modifier.testTag("setup_replace_photo_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Replace")
                    }
                    OutlinedButton(
                        onClick = onAddPhoto,
                        modifier = Modifier.testTag("setup_add_more_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add more photo", modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onRemoveActive) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Remove photo",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CopySelectionCard(
    customerLabel: String?,
    copies: Int,
    copiesPerSheet: Int,
    totalPages: Int,
    onCopiesChange: (Int) -> Unit
) {
    val quickOptions = listOf(2, 4, 6, 8, 12, 16)
    var customInput by remember(copies) { mutableStateOf(copies.toString()) }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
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
                Column {
                    Text(
                        text = if (customerLabel != null) "Copies for $customerLabel" else "How many copies do you need?",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Max $copiesPerSheet per sheet • $totalPages page(s) total",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickOptions.forEach { count ->
                    FilterChip(
                        selected = copies == count,
                        onClick = { onCopiesChange(count) },
                        label = { Text("$count") },
                        modifier = Modifier.testTag("copies_chip_$count")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalIconButton(
                    onClick = { onCopiesChange((copies - 1).coerceAtLeast(1)) },
                    modifier = Modifier.testTag("copies_minus_button")
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Decrease copies")
                }
                OutlinedTextField(
                    value = customInput,
                    onValueChange = { raw ->
                        customInput = raw.filter { it.isDigit() }.take(3)
                        customInput.toIntOrNull()?.let { parsed ->
                            if (parsed in 1..100) onCopiesChange(parsed)
                        }
                    },
                    label = { Text("Copies (1–100)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("copies_input")
                )
                FilledTonalIconButton(
                    onClick = { onCopiesChange((copies + 1).coerceAtMost(100)) },
                    modifier = Modifier.testTag("copies_plus_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Increase copies")
                }
            }
        }
    }
}

@Composable
private fun PhotoSizeSectionCard(
    uiState: SmartIdUiState,
    viewModel: SmartIdViewModel
) {
    val cfg = uiState.config
    val unit = cfg.displayUnit
    var widthText by remember(cfg.photoWidthMm, unit) {
        mutableStateOf(UnitConverter.formatInputNumber(cfg.photoWidthMm, unit))
    }
    var heightText by remember(cfg.photoHeightMm, unit) {
        mutableStateOf(UnitConverter.formatInputNumber(cfg.photoHeightMm, unit))
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.GridView, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Column {
                        Text("Passport Photo Size", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Exact Output: ${UnitConverter.formatDimensions(cfg.photoWidthMm, cfg.photoHeightMm, unit)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                // Unit switcher mm / cm / in
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    PhysicalUnit.entries.forEach { u ->
                        FilterChip(
                            selected = unit == u,
                            onClick = { viewModel.updateDisplayUnit(u) },
                            label = { Text(u.symbol, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PhotoSizePreset.entries, key = { it.id }) { preset ->
                    val selected = cfg.photoPresetId == preset.id
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .clickable { viewModel.updatePhotoPreset(preset) }
                            .testTag("photo_preset_${preset.id}")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                text = preset.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = preset.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Custom decimal W x H fields (always accessible when Custom or fine-tuning)
            if (cfg.photoPresetId == PhotoSizePreset.CUSTOM.id) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = widthText,
                        onValueChange = { raw ->
                            widthText = raw
                            raw.toDoubleOrNull()?.let { parsed ->
                                val wMm = UnitConverter.toMm(parsed, unit)
                                viewModel.updateCustomPhotoDimensions(wMm, cfg.photoHeightMm)
                            }
                        },
                        label = { Text("Width (${unit.symbol})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_photo_width_input")
                    )
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { raw ->
                            heightText = raw
                            raw.toDoubleOrNull()?.let { parsed ->
                                val hMm = UnitConverter.toMm(parsed, unit)
                                viewModel.updateCustomPhotoDimensions(cfg.photoWidthMm, hMm)
                            }
                        },
                        label = { Text("Height (${unit.symbol})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_photo_height_input")
                    )
                }
            }
        }
    }
}

@Composable
private fun PaperSizeSectionCard(
    uiState: SmartIdUiState,
    viewModel: SmartIdViewModel
) {
    val cfg = uiState.config
    val unit = cfg.displayUnit
    val rec = uiState.layout.orientationRecommendation
    var paperWText by remember(cfg.paperWidthMm, unit) {
        mutableStateOf(UnitConverter.formatInputNumber(cfg.paperWidthMm, unit))
    }
    var paperHText by remember(cfg.paperHeightMm, unit) {
        mutableStateOf(UnitConverter.formatInputNumber(cfg.paperHeightMm, unit))
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Column {
                    Text("Paper Size & Orientation", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${UnitConverter.formatDimensions(cfg.effectivePaperWidthMm, cfg.effectivePaperHeightMm, unit)} (${cfg.orientation.name.lowercase().replaceFirstChar { it.uppercase() }})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PaperSizePreset.entries, key = { it.id }) { paper ->
                    val selected = cfg.paperPresetId == paper.id
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .clickable { viewModel.updatePaperPreset(paper) }
                            .testTag("paper_preset_${paper.id}")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(paper.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                paper.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (cfg.paperPresetId == PaperSizePreset.CUSTOM.id) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = paperWText,
                        onValueChange = { raw ->
                            paperWText = raw
                            raw.toDoubleOrNull()?.let { parsed ->
                                viewModel.updateCustomPaperDimensions(UnitConverter.toMm(parsed, unit), cfg.paperHeightMm)
                            }
                        },
                        label = { Text("Paper Width (${unit.symbol})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = paperHText,
                        onValueChange = { raw ->
                            paperHText = raw
                            raw.toDoubleOrNull()?.let { parsed ->
                                viewModel.updateCustomPaperDimensions(cfg.paperWidthMm, UnitConverter.toMm(parsed, unit))
                            }
                        },
                        label = { Text("Paper Height (${unit.symbol})") },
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

            if (rec != null && rec.recommended != cfg.orientation) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.applyRecommendedOrientation() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "${rec.reason}. Tap to switch.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Space-Saving 90° Rotation", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Rotate photos 90° on sheet when it fits more copies at exact physical size",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = cfg.allowSpaceSavingRotation,
                    onCheckedChange = { viewModel.setAllowSpaceSavingRotation(it) }
                )
            }
        }
    }
}
