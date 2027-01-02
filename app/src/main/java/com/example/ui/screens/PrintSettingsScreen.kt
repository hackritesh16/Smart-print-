package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.CropPortrait
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import com.example.ui.components.AuroraGlassBackground
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.isDarkGlassScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.print.BindingOption
import com.example.core.print.CollationMode
import com.example.core.print.DuplexMode
import com.example.core.print.OutputQuality
import com.example.core.print.PagesPerSheet
import com.example.core.print.PaperType
import com.example.core.print.PrintColorMode
import com.example.core.print.PrintJobProcessor
import com.example.core.print.PrintOrientation
import com.example.core.print.PrintPaperSize
import com.example.core.print.PrintSettings
import com.example.ui.viewmodel.PrintSettingsViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PrintSettingsScreen(
    settings: PrintSettings,
    viewModel: PrintSettingsViewModel,
    onBack: () -> Unit
) {
    val isPhotoPresetActive = settings.isPhotoPaperQuickPresetActive
    val isDirectionalBinding = settings.bindingOption in listOf(
        BindingOption.LEFT_BINDING,
        BindingOption.RIGHT_BINDING,
        BindingOption.TOP_BINDING,
        BindingOption.BOTTOM_BINDING
    )

    val isDark = isDarkGlassScheme()
    AuroraGlassBackground(isDark = isDark) {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = {
                    Column {
                        Text("Print Settings", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Saved automatically for next print",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("print_settings_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = { viewModel.resetToDefaults() },
                        modifier = Modifier.testTag("print_settings_reset_button")
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = if (isDark) Color(0xCC0B1333) else Color(0xEBFFFFFF),
                border = BorderStroke(0.8.dp, if (isDark) Color.White.copy(alpha = 0.16f) else Color(0xFFD2DFF5)),
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = settings.shortSummary(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    NeonGradientButton(
                        text = "Apply Settings",
                        leadingIcon = Icons.Default.Check,
                        onClick = onBack,
                        height = 52.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("print_settings_done_button")
                    )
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
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Quick Preset Toggle Card
                item {
                    PhotoPaperQuickPresetCard(
                        isActive = isPhotoPresetActive,
                        onToggle = { viewModel.togglePhotoPaperQuickPreset(it) }
                    )
                }

                // Live Sheet Preview Card
                item {
                    PrintPreviewSummaryCard(settings = settings)
                }

                // 1. Orientation
                item {
                    SettingSectionCard(
                        icon = Icons.Default.ScreenRotation,
                        title = "Orientation"
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PrintOrientation.entries.forEach { option ->
                                SegmentedOptionPill(
                                    label = option.label,
                                    selected = settings.orientation == option,
                                    onClick = { viewModel.setOrientation(option) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("orientation_${option.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                // 2. Duplex Printing
                item {
                    SettingSectionCard(
                        icon = Icons.Default.Flip,
                        title = "Duplex Printing"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            DuplexMode.entries.forEach { mode ->
                                SelectableRowItem(
                                    title = mode.label,
                                    subtitle = null,
                                    selected = settings.duplexMode == mode,
                                    onClick = { viewModel.setDuplexMode(mode) },
                                    modifier = Modifier.testTag("duplex_${mode.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                // 3. Copies & Collation
                item {
                    SettingSectionCard(
                        icon = Icons.Default.FilterNone,
                        title = "Copies & Collation"
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Copies", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    "Number of complete sets to print",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = settings.copies > 1) {
                                            viewModel.setCopies(settings.copies - 1)
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Remove, contentDescription = "Decrease copies", modifier = Modifier.size(18.dp))
                                    }
                                }
                                Text(
                                    text = "${settings.copies}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.testTag("print_settings_copies_value")
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = settings.copies < 99) {
                                            viewModel.setCopies(settings.copies + 1)
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Add, contentDescription = "Increase copies", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CollationMode.entries.forEach { mode ->
                                SelectableChipCard(
                                    title = "Collate ${mode.label}",
                                    subtitle = mode.example,
                                    selected = settings.collation == mode,
                                    onClick = { viewModel.setCollation(mode) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("collation_${mode.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                // 4. Pages per Sheet
                item {
                    SettingSectionCard(
                        icon = Icons.Default.GridView,
                        title = "Pages per Sheet"
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PagesPerSheet.entries.forEach { nup ->
                                SegmentedOptionPill(
                                    label = nup.label,
                                    selected = settings.pagesPerSheet == nup,
                                    onClick = { viewModel.setPagesPerSheet(nup) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("pages_per_sheet_${nup.count}")
                                )
                            }
                        }
                        if (settings.bindingOption == BindingOption.BOOKLET ||
                            settings.bindingOption == BindingOption.BOOKLET_REVERSE_FLIP
                        ) {
                            Text(
                                text = "Booklet mode overrides this with a 2-up saddle-stitch spread.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                // 5. Paper Size
                item {
                    SettingSectionCard(
                        icon = Icons.Default.CropPortrait,
                        title = "Paper Size"
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PrintPaperSize.entries.forEach { size ->
                                CompactFilterPill(
                                    label = size.label,
                                    selected = settings.paperSize == size,
                                    onClick = { viewModel.setPaperSize(size) },
                                    modifier = Modifier.testTag("paper_size_${size.name.lowercase()}")
                                )
                            }
                        }
                        Text(
                            text = "Selected: ${settings.paperSize.label} — ${settings.paperSize.dimensionsLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 6. Paper Type
                item {
                    SettingSectionCard(
                        icon = Icons.Default.Description,
                        title = "Paper Type"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PaperType.entries.forEach { type ->
                                SelectableRowItem(
                                    title = type.label,
                                    subtitle = type.subtitle,
                                    selected = settings.paperType == type,
                                    onClick = { viewModel.setPaperType(type) },
                                    modifier = Modifier.testTag("paper_type_${type.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                // 7. Output Quality
                item {
                    SettingSectionCard(
                        icon = Icons.Default.HighQuality,
                        title = "Output Quality"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutputQuality.entries.forEach { quality ->
                                SelectableRowItem(
                                    title = quality.label,
                                    subtitle = quality.description,
                                    selected = settings.outputQuality == quality,
                                    onClick = { viewModel.setOutputQuality(quality) },
                                    modifier = Modifier.testTag("quality_${quality.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                // 8. Color Mode
                item {
                    SettingSectionCard(
                        icon = Icons.Default.ColorLens,
                        title = "Color Mode"
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PrintColorMode.entries.forEach { mode ->
                                SegmentedOptionPill(
                                    label = mode.label,
                                    selected = settings.colorMode == mode,
                                    onClick = { viewModel.setColorMode(mode) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("color_mode_${mode.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                // 9. Binding / Booklet Options
                item {
                    SettingSectionCard(
                        icon = Icons.Default.Book,
                        title = "Binding / Booklet Options"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            BindingOption.entries.forEach { option ->
                                SelectableRowItem(
                                    title = option.label,
                                    subtitle = option.subtitle,
                                    selected = settings.bindingOption == option,
                                    onClick = { viewModel.setBindingOption(option) },
                                    modifier = Modifier.testTag("binding_${option.name.lowercase()}")
                                )
                            }
                        }

                        if (isDirectionalBinding) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "Binding Gutter Margin",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        "${settings.bindingGutterMm.roundToInt()} mm",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Slider(
                                    value = settings.bindingGutterMm.toFloat(),
                                    onValueChange = { viewModel.setBindingGutterMm(it.roundToInt().toDouble()) },
                                    valueRange = 4f..25f
                                )
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }
    }
}

@Composable
private fun PhotoPaperQuickPresetCard(
    isActive: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val container = if (isActive) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderColor = if (isActive) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!isActive) }
            .testTag("photo_paper_quick_preset_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Photo Paper Quick Preset",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "A4 • Other Photo Paper (Glossy) • Best • Color • One-sided",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = isActive,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag("photo_paper_quick_preset_switch")
            )
        }
    }
}

@Composable
private fun PrintPreviewSummaryCard(settings: PrintSettings) {
    val isBooklet = settings.bindingOption == BindingOption.BOOKLET ||
        settings.bindingOption == BindingOption.BOOKLET_REVERSE_FLIP
    val isGray = settings.colorMode == PrintColorMode.GRAYSCALE
    val isInkSave = settings.outputQuality == OutputQuality.INK_SAVE
    val effectiveAspect = if (isBooklet) {
        (maxOf(settings.paperSize.widthMm, settings.paperSize.heightMm) /
            minOf(settings.paperSize.widthMm, settings.paperSize.heightMm)).toFloat()
    } else {
        (settings.effectiveWidthMm / settings.effectiveHeightMm).toFloat()
    }
    val (cols, rows) = if (isBooklet) {
        2 to 1
    } else {
        PrintJobProcessor.gridFor(settings.pagesPerSheet, settings.orientation)
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 96.dp, height = 96.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize(if (effectiveAspect > 1f) 1f else 0.92f)
                        .aspectRatio(effectiveAspect.coerceIn(0.6f, 1.6f))
                ) {
                    // White paper sheet
                    drawRoundRect(
                        color = Color.White,
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    drawRoundRect(
                        color = Color(0xFF94A3B8),
                        cornerRadius = CornerRadius(4f, 4f),
                        style = Stroke(width = 1.5f)
                    )

                    val gutterPx = when (settings.bindingOption) {
                        BindingOption.LEFT_BINDING,
                        BindingOption.RIGHT_BINDING -> size.width * 0.14f
                        BindingOption.TOP_BINDING,
                        BindingOption.BOTTOM_BINDING -> size.height * 0.14f
                        else -> 0f
                    }
                    val leftPad = if (settings.bindingOption == BindingOption.LEFT_BINDING) gutterPx else 0f
                    val rightPad = if (settings.bindingOption == BindingOption.RIGHT_BINDING) gutterPx else 0f
                    val topPad = if (settings.bindingOption == BindingOption.TOP_BINDING) gutterPx else 0f
                    val bottomPad = if (settings.bindingOption == BindingOption.BOTTOM_BINDING) gutterPx else 0f

                    // Binding gutter highlight
                    if (gutterPx > 0f) {
                        val stripColor = Color(0xFFF59E0B).copy(alpha = 0.35f)
                        when (settings.bindingOption) {
                            BindingOption.LEFT_BINDING -> drawRect(stripColor, Offset.Zero, Size(gutterPx, size.height))
                            BindingOption.RIGHT_BINDING -> drawRect(stripColor, Offset(size.width - gutterPx, 0f), Size(gutterPx, size.height))
                            BindingOption.TOP_BINDING -> drawRect(stripColor, Offset.Zero, Size(size.width, gutterPx))
                            BindingOption.BOTTOM_BINDING -> drawRect(stripColor, Offset(0f, size.height - gutterPx), Size(size.width, gutterPx))
                            else -> Unit
                        }
                    }

                    val contentW = (size.width - leftPad - rightPad).coerceAtLeast(4f)
                    val contentH = (size.height - topPad - bottomPad).coerceAtLeast(4f)
                    val cellW = contentW / cols
                    val cellH = contentH / rows
                    val pad = if (cols * rows > 1) 2.5f else 5f

                    val alpha = if (isInkSave) 0.45f else 0.9f
                    val headerTint = if (isGray) Color(0xFF475569).copy(alpha = alpha) else Color(0xFF2563EB).copy(alpha = alpha)
                    val lineTint = if (isGray) Color(0xFF94A3B8).copy(alpha = alpha) else Color(0xFF64748B).copy(alpha = alpha * 0.7f)

                    for (r in 0 until rows) {
                        for (c in 0 until cols) {
                            val x = leftPad + c * cellW + pad
                            val y = topPad + r * cellH + pad
                            val w = (cellW - pad * 2f).coerceAtLeast(2f)
                            val h = (cellH - pad * 2f).coerceAtLeast(2f)

                            if (cols * rows > 1) {
                                drawRect(
                                    color = Color(0xFFCBD5E1),
                                    topLeft = Offset(x, y),
                                    size = Size(w, h),
                                    style = Stroke(width = 0.8f)
                                )
                            }
                            drawRect(
                                color = headerTint,
                                topLeft = Offset(x + w * 0.14f, y + h * 0.16f),
                                size = Size(w * 0.72f, (h * 0.18f).coerceAtLeast(1.5f))
                            )
                            drawLine(
                                color = lineTint,
                                start = Offset(x + w * 0.14f, y + h * 0.50f),
                                end = Offset(x + w * 0.84f, y + h * 0.50f),
                                strokeWidth = (h * 0.08f).coerceIn(1f, 3f)
                            )
                            drawLine(
                                color = lineTint,
                                start = Offset(x + w * 0.14f, y + h * 0.70f),
                                end = Offset(x + w * 0.65f, y + h * 0.70f),
                                strokeWidth = (h * 0.08f).coerceIn(1f, 3f)
                            )
                        }
                    }

                    // Booklet center fold indicator
                    if (isBooklet) {
                        drawLine(
                            color = Color(0xFF6366F1),
                            start = Offset(size.width / 2f, 0f),
                            end = Offset(size.width / 2f, size.height),
                            strokeWidth = 1.6f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 3f))
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Live Output Preview",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = "${settings.paperSize.label} • ${if (isBooklet) "Landscape Spread" else settings.orientation.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = buildString {
                        append(if (isGray) "Grayscale" else "Full Color")
                        append(" • ")
                        append(settings.outputQuality.label)
                        if (isInkSave) append(" (lighter ink)")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (settings.bindingOption != BindingOption.NONE) {
                    Text(
                        text = settings.bindingOption.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSectionCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            content()
        }
    }
}

@Composable
private fun SegmentedOptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val border = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.2.dp, border),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val border = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    val fg = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (selected) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp), tint = fg)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = fg
            )
        }
    }
}

@Composable
private fun SelectableChipCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    val border = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.1.dp, border),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SelectableRowItem(
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    }
    val border = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.1.dp, border),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
