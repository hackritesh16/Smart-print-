package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.ui.viewmodel.SmartIdUiState
import com.example.ui.viewmodel.SmartIdViewModel
import java.io.File

private enum class SetupTab(val label: String, val icon: ImageVector) {
    PHOTO("Photo", Icons.Default.GridView),
    PAPER("Paper", Icons.Default.Description),
    LAYOUT("Layout", Icons.Default.Margin),
    STYLE("Style", Icons.Default.ContentCut)
}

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
    var activeTab by remember { mutableStateOf(SetupTab.PHOTO) }
    var showPresetsDialog by remember { mutableStateOf(false) }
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
                        val statsText = if (layout.isValid) {
                            "${layout.copiesPerSheet}/sheet • ${layout.totalPages} pg • ${layout.remainingUnusedSlots} open"
                        } else {
                            "Check layout settings"
                        }
                        AnimatedContent(
                            targetState = statsText,
                            transitionSpec = {
                                (fadeIn(tween(180)) + slideInHorizontally { it / 6 }) togetherWith
                                    (fadeOut(tween(120)) + slideOutHorizontally { -it / 6 })
                            },
                            label = "setup_stats_anim"
                        ) { text ->
                            Text(
                                text = text,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (layout.isValid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                maxLines = 1
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("setup_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showPresetsDialog = true },
                        modifier = Modifier.testTag("section_presets")
                    ) {
                        Icon(Icons.Default.BookmarkBorder, contentDescription = "Saved Presets")
                    }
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
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenPreview,
                        enabled = layout.isValid && uiState.customers.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("setup_preview_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Live Preview", maxLines = 1)
                    }
                    Button(
                        onClick = onOpenExport,
                        enabled = layout.isValid && uiState.customers.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("setup_print_export_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Print / Export", maxLines = 1)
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
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Animated Validation Error Banner
                AnimatedVisibility(
                    visible = !layout.isValid && layout.errorMessage != null,
                    enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                    exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("layout_error_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = layout.errorMessage ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                // Compact Pinned Photo Header Strip (always visible without scrolling!)
                SelectedPhotoStrip(
                    uiState = uiState,
                    onAddPhoto = onAddPhoto,
                    onReplacePhoto = onReplacePhoto,
                    onRemoveActive = { activeCustomer?.let { viewModel.removeCustomer(it.id) } },
                    onSelectCustomer = { viewModel.selectCustomer(it) },
                    onEditPhoto = { activeCustomer?.let { onOpenEditor(it.id) } }
                )

                // Animated 4-Category Tab Pill Bar — eliminates endless vertical scrolling!
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SetupTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            val bgColor by animateColorAsState(
                                targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0f),
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                label = "tab_bg"
                            )
                            val fgColor by animateColorAsState(
                                targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                label = "tab_fg"
                            )
                            val scale by animateFloatAsState(
                                targetValue = if (selected) 1.0f else 0.96f,
                                animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
                                label = "tab_scale"
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = bgColor,
                                modifier = Modifier
                                    .weight(1f)
                                    .graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                    }
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { activeTab = tab }
                                    .testTag("setup_tab_${tab.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(tab.icon, contentDescription = null, tint = fgColor, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = fgColor,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Directional Sliding AnimatedContent — each tab fits cleanly on ONE screen!
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    AnimatedContent(
                        targetState = activeTab,
                        transitionSpec = {
                            val forward = targetState.ordinal >= initialState.ordinal
                            val enterOffset = { fullWidth: Int -> if (forward) fullWidth / 4 else -fullWidth / 4 }
                            val exitOffset = { fullWidth: Int -> if (forward) -fullWidth / 5 else fullWidth / 5 }
                            (slideInHorizontally(
                                animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
                                initialOffsetX = enterOffset
                            ) + fadeIn(tween(200))) togetherWith (slideOutHorizontally(
                                animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
                                targetOffsetX = exitOffset
                            ) + fadeOut(tween(150)))
                        },
                        label = "setup_tab_content"
                    ) { tab ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            when (tab) {
                                SetupTab.PHOTO -> {
                                    if (activeCustomer != null) {
                                        CopySelectionCard(
                                            customerLabel = if (uiState.customers.size > 1) activeCustomer.label else null,
                                            copies = activeCustomer.copies,
                                            copiesPerSheet = layout.copiesPerSheet,
                                            totalPages = layout.totalPages,
                                            onCopiesChange = { viewModel.updateActiveCopies(it) }
                                        )
                                    }
                                    PhotoSizeSectionCard(uiState = uiState, viewModel = viewModel)
                                }

                                SetupTab.PAPER -> {
                                    PaperSizeSectionCard(uiState = uiState, viewModel = viewModel)
                                    QuickPresetsStripCard(
                                        uiState = uiState,
                                        onApplyPreset = { viewModel.applyPreset(it) },
                                        onOpenAll = { showPresetsDialog = true },
                                        onSaveNew = { showSavePresetDialog = true }
                                    )
                                }

                                SetupTab.LAYOUT -> {
                                    MarginsSectionCard(uiState = uiState, viewModel = viewModel)
                                    SpacingSectionCard(uiState = uiState, viewModel = viewModel)
                                }

                                SetupTab.STYLE -> {
                                    BordersSectionCard(uiState = uiState, viewModel = viewModel)
                                    CuttingGuidesSectionCard(uiState = uiState, viewModel = viewModel)
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }
            }
        }
    }

    // Saved Presets Modal Dialog (replaces scrolling through an extra card)
    if (showPresetsDialog) {
        AlertDialog(
            onDismissRequest = { showPresetsDialog = false },
            title = { Text("Saved Presets (${uiState.presets.size})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton(
                        onClick = {
                            showPresetsDialog = false
                            showSavePresetDialog = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_preset_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Current Settings")
                    }
                    if (uiState.presets.isEmpty()) {
                        Text(
                            "No presets saved yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 280.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(uiState.presets, key = { it.id }) { preset ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.applyPreset(preset)
                                            showPresetsDialog = false
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(preset.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${UnitConverter.formatDimensions(preset.config.photoWidthMm, preset.config.photoHeightMm, preset.config.displayUnit)} on ${UnitConverter.formatDimensions(preset.config.effectivePaperWidthMm, preset.config.effectivePaperHeightMm, preset.config.displayUnit)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { viewModel.deletePreset(preset.id) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete preset", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPresetsDialog = false }) { Text("Close") }
            }
        )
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
private fun SelectedPhotoStrip(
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
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (active == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("No photo selected yet", style = MaterialTheme.typography.titleSmall)
                    Button(onClick = onAddPhoto, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import")
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = File(active.imagePath),
                        contentDescription = active.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 44.dp, height = 54.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(onClick = onEditPhoto)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (uiState.customers.size > 1) active.label else "Selected Portrait",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                            Surface(color = badgeColor, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "${dpiReport.effectiveDpi} DPI • ${dpiReport.level.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeText,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onEditPhoto,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("setup_edit_photo_button")
                    ) {
                        Icon(Icons.Default.Crop, contentDescription = "Crop & Edit", modifier = Modifier.size(19.dp))
                    }
                    IconButton(
                        onClick = onReplacePhoto,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("setup_replace_photo_button")
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = "Replace", modifier = Modifier.size(19.dp))
                    }
                    IconButton(
                        onClick = onAddPhoto,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("setup_add_more_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add more photo", modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = onRemoveActive, modifier = Modifier.size(38.dp)) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Remove photo",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                if (uiState.customers.size > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(uiState.customers, key = { it.id }) { item ->
                            FilterChip(
                                selected = item.id == active.id,
                                onClick = { onSelectCustomer(item.id) },
                                label = { Text("${item.label} (${item.copies}×)", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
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
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (customerLabel != null) "Copies • $customerLabel" else "Copies Needed",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "$copiesPerSheet/sheet • ${totalPages}p",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                quickOptions.forEach { count ->
                    val isSelected = copies == count
                    val chipScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.06f else 1f,
                        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
                        label = "copy_chip_scale"
                    )
                    FilterChip(
                        selected = isSelected,
                        onClick = { onCopiesChange(count) },
                        label = { Text("$count") },
                        modifier = Modifier
                            .graphicsLayer {
                                scaleX = chipScale
                                scaleY = chipScale
                            }
                            .testTag("copies_chip_$count")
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
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Passport Photo Size", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = UnitConverter.formatDimensions(cfg.photoWidthMm, cfg.photoHeightMm, unit),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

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
                    val bg by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "photo_preset_bg"
                    )
                    val borderCol by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "photo_preset_border"
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = bg,
                        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderCol),
                        modifier = Modifier
                            .clickable { viewModel.updatePhotoPreset(preset) }
                            .testTag("photo_preset_${preset.id}")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                            Text(preset.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(preset.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = cfg.photoPresetId == PhotoSizePreset.CUSTOM.id,
                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = widthText,
                        onValueChange = { raw ->
                            widthText = raw
                            raw.toDoubleOrNull()?.let { parsed ->
                                viewModel.updateCustomPhotoDimensions(UnitConverter.toMm(parsed, unit), cfg.photoHeightMm)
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
                                viewModel.updateCustomPhotoDimensions(cfg.photoWidthMm, UnitConverter.toMm(parsed, unit))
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
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text("Paper Size & Orientation", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${UnitConverter.formatDimensions(cfg.effectivePaperWidthMm, cfg.effectivePaperHeightMm, unit)} (${cfg.orientation.name.lowercase().replaceFirstChar { it.uppercase() }})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PaperSizePreset.entries, key = { it.id }) { paper ->
                    val selected = cfg.paperPresetId == paper.id
                    val bg by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "paper_bg"
                    )
                    val borderCol by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "paper_border"
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = bg,
                        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderCol),
                        modifier = Modifier
                            .clickable { viewModel.updatePaperPreset(paper) }
                            .testTag("paper_preset_${paper.id}")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                            Text(paper.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(paper.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = cfg.paperPresetId == PaperSizePreset.CUSTOM.id,
                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
            ) {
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
                        label = { Text("Width (${unit.symbol})") },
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

            AnimatedVisibility(
                visible = rec != null && rec.recommended != cfg.orientation,
                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.applyRecommendedOrientation() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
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
                            text = "${rec?.reason ?: ""}. Tap to switch.",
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
                        "Rotate photos 90° when more copies fit",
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

@Composable
private fun QuickPresetsStripCard(
    uiState: SmartIdUiState,
    onApplyPreset: (com.example.core.model.SavedPresetData) -> Unit,
    onOpenAll: () -> Unit,
    onSaveNew: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Saved Presets (${uiState.presets.size})", style = MaterialTheme.typography.titleMedium)
                Row {
                    TextButton(onClick = onSaveNew, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Save")
                    }
                    if (uiState.presets.isNotEmpty()) {
                        TextButton(onClick = onOpenAll, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                            Text("Manage")
                        }
                    }
                }
            }
            if (uiState.presets.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(uiState.presets, key = { it.id }) { preset ->
                        FilterChip(
                            selected = false,
                            onClick = { onApplyPreset(preset) },
                            label = { Text(preset.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MarginsSectionCard(
    uiState: SmartIdUiState,
    viewModel: SmartIdViewModel
) {
    val m = uiState.config.margins
    val unit = uiState.config.displayUnit

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
            .testTag("section_margins")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Margin, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Page Margins", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (m.linked) "All: ${UnitConverter.formatValue(m.topMm, unit)}"
                            else "T:${UnitConverter.formatInputNumber(m.topMm, unit)} B:${UnitConverter.formatInputNumber(m.bottomMm, unit)} L:${UnitConverter.formatInputNumber(m.leftMm, unit)} R:${UnitConverter.formatInputNumber(m.rightMm, unit)} ${unit.symbol}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                TextButton(onClick = { viewModel.resetMargins() }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("5 mm")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(if (m.linked) Icons.Default.Link else Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Link all margins", style = MaterialTheme.typography.bodyMedium)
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

            AnimatedContent(
                targetState = m.linked,
                transitionSpec = {
                    (expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn()) togetherWith
                        (shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut())
                },
                label = "margins_mode_anim"
            ) { linked ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (linked) {
                        DecimalMeasureSlider("All Page Margins", m.topMm, unit, 0f..30f, { v ->
                            viewModel.updateMargins { it.copy(topMm = v, bottomMm = v, leftMm = v, rightMm = v) }
                        })
                    } else {
                        DecimalMeasureSlider("Top Margin", m.topMm, unit, 0f..30f, { v -> viewModel.updateMargins { it.copy(topMm = v) } })
                        DecimalMeasureSlider("Bottom Margin", m.bottomMm, unit, 0f..30f, { v -> viewModel.updateMargins { it.copy(bottomMm = v) } })
                        DecimalMeasureSlider("Left Margin", m.leftMm, unit, 0f..30f, { v -> viewModel.updateMargins { it.copy(leftMm = v) } })
                        DecimalMeasureSlider("Right Margin", m.rightMm, unit, 0f..30f, { v -> viewModel.updateMargins { it.copy(rightMm = v) } })
                    }
                }
            }

            AnimatedVisibility(
                visible = m.hasZeroMargin,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "0 mm margin warning: Non-borderless printers clip 3–5 mm edges.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SpacingSectionCard(
    uiState: SmartIdUiState,
    viewModel: SmartIdViewModel
) {
    val s = uiState.config.spacing
    val unit = uiState.config.displayUnit

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
            .testTag("section_spacing")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.SpaceBar, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Photo Spacing / Gaps", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (s.autoSpacing) "Auto Even Spacing"
                            else "H: ${UnitConverter.formatValue(s.horizontalGapMm, unit)} • V: ${UnitConverter.formatValue(s.verticalGapMm, unit)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Switch(
                    checked = s.autoSpacing,
                    onCheckedChange = { auto -> viewModel.updateSpacing { it.copy(autoSpacing = auto) } }
                )
            }

            AnimatedVisibility(
                visible = !s.autoSpacing,
                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(if (s.linked) Icons.Default.Link else Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Link horizontal & vertical gaps", style = MaterialTheme.typography.bodyMedium)
                        }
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
                        DecimalMeasureSlider("Gap Between Photos", s.horizontalGapMm, unit, 0f..20f, { v ->
                            viewModel.updateSpacing { it.copy(horizontalGapMm = v, verticalGapMm = v) }
                        })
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
    }
}

@Composable
private fun BordersSectionCard(
    uiState: SmartIdUiState,
    viewModel: SmartIdViewModel
) {
    val cfg = uiState.config
    val b = cfg.border
    val unit = cfg.displayUnit

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
            .testTag("section_borders")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.BorderOuter, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Photo Borders", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (!b.enabled) "OFF"
                            else "${if (b.mode == BorderMode.INSIDE) "Inside" else "Outside"} • ${String.format("%.1f", b.thicknessMm)} mm",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Switch(
                    checked = b.enabled,
                    onCheckedChange = { on -> viewModel.updateBorder { it.copy(enabled = on) } }
                )
            }

            AnimatedVisibility(
                visible = b.enabled,
                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = b.mode == BorderMode.INSIDE,
                            onClick = { viewModel.updateBorder { it.copy(mode = BorderMode.INSIDE) } },
                            shape = SegmentedButtonDefaults.itemShape(0, 2)
                        ) { Text("Inside") }
                        SegmentedButton(
                            selected = b.mode == BorderMode.OUTSIDE,
                            onClick = { viewModel.updateBorder { it.copy(mode = BorderMode.OUTSIDE) } },
                            shape = SegmentedButtonDefaults.itemShape(1, 2)
                        ) { Text("Outside") }
                    }
                    Text(
                        text = if (b.mode == BorderMode.INSIDE) {
                            "Stays strictly within ${UnitConverter.formatDimensions(cfg.photoWidthMm, cfg.photoHeightMm, unit)}."
                        } else {
                            "Adds ${String.format("%.1f", b.thicknessMm * 2)} mm to each slot without overlap."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    DecimalMeasureSlider("Thickness", b.thicknessMm, PhysicalUnit.MM, 0.2f..5f, { v ->
                        viewModel.updateBorder { it.copy(thicknessMm = v) }
                    })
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
                    AnimatedVisibility(visible = b.roundedCorners) {
                        DecimalMeasureSlider("Corner Radius", b.cornerRadiusMm, PhysicalUnit.MM, 0.5f..6f, { v ->
                            viewModel.updateBorder { it.copy(cornerRadiusMm = v) }
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun CuttingGuidesSectionCard(
    uiState: SmartIdUiState,
    viewModel: SmartIdViewModel
) {
    val config = uiState.config
    val g = config.cuttingGuides
    val activePage = uiState.layout.pages.firstOrNull()
    val guidePlan = remember(activePage, config) {
        activePage?.let { CuttingGuideGeometry.computeForPage(it, config) }
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
            .testTag("section_cutting_guides")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.ContentCut, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Cutting Guides", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (g.enabled) "${g.mode.label} • ${g.lineStyle.label} • ${String.format("%.2f", g.strokeWidthMm)} mm" else "OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Switch(
                    checked = g.enabled,
                    onCheckedChange = { on -> viewModel.updateCuttingGuides { it.copy(enabled = on) } },
                    modifier = Modifier.testTag("cutting_guides_toggle")
                )
            }

            AnimatedVisibility(
                visible = g.enabled,
                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        CuttingGuideMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = g.mode == mode,
                                onClick = { viewModel.updateCuttingGuides { it.copy(mode = mode) } },
                                shape = SegmentedButtonDefaults.itemShape(index, CuttingGuideMode.entries.size),
                                modifier = Modifier.testTag("cutting_mode_${mode.name.lowercase()}")
                            ) {
                                Text(mode.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    Text(g.mode.shortDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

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
                                Icon(Icons.Default.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(16.dp))
                                Text(warning, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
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

                    DecimalMeasureSlider("Line Thickness", g.strokeWidthMm, PhysicalUnit.MM, 0.1f..1.5f, { v ->
                        viewModel.updateCuttingGuides { it.copy(strokeWidthMm = v.coerceIn(0.1, 1.5)) }
                    })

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

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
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
    }
}
