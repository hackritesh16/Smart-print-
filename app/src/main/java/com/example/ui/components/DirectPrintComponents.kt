package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.PageOrientation
import com.example.core.print.DirectImagePosition
import com.example.core.print.DirectImageScaling
import com.example.core.print.DirectPaperOption
import com.example.core.print.DirectPrintColorMode
import com.example.core.print.DirectPrintController
import com.example.core.print.DirectPrintJobSettings
import com.example.core.print.DirectPrintJobState
import com.example.core.print.DirectPrintQuality
import com.example.core.print.DirectPrintUiState
import com.example.core.print.PrintJobPhase
import com.example.core.print.PrinterDevice
import com.example.core.print.PrinterProtocol
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple

/**
 * Full in-app Printer Selector + Direct Print Settings card for ExportPrintScreen.
 * Keeps printing entirely inside Smart Print without invoking Android System Print Framework.
 */
@Composable
fun DirectPrinterCard(
    directState: DirectPrintUiState,
    settings: DirectPrintJobSettings,
    onSettingsChange: (DirectPrintJobSettings) -> Unit,
    onOpenPrinterPicker: () -> Unit,
    onRefreshStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    var optionsExpanded by remember { mutableStateOf(true) }
    val selected = directState.selectedPrinter
    val status = directState.selectedPrinterStatus
    val statusDotColor = when {
        directState.isCheckingStatus -> NeonCyan
        selected == null -> Color(0xFFFBBF24)
        directState.statusCheckError != null -> MaterialTheme.colorScheme.error
        status?.isOnline == true -> NeonEmerald
        else -> Color(0xFFFBBF24)
    }
    val statusText = when {
        selected == null -> "No printer selected — tap Select to discover Wi-Fi or USB printers"
        directState.isCheckingStatus -> "Checking printer status…"
        directState.statusCheckError != null -> directState.statusCheckError
        status != null -> status.stateLabel + (status.compatibilityNote?.let { " • $it" } ?: "")
        else -> selected.subtitle()
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("direct_printer_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Selected Printer Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when (selected?.protocol) {
                            PrinterProtocol.USB_OTG -> Icons.Default.Usb
                            PrinterProtocol.RAW_9100 -> Icons.Default.Router
                            else -> Icons.Default.Wifi
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(statusDotColor)
                        )
                        Text(
                            text = selected?.name ?: "Select Direct Printer",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (directState.statusCheckError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (selected != null) {
                    IconButton(
                        onClick = onRefreshStatus,
                        enabled = !directState.isCheckingStatus,
                        modifier = Modifier.size(36.dp)
                    ) {
                        if (directState.isCheckingStatus) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh printer status", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                OutlinedButton(
                    onClick = onOpenPrinterPicker,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(36.dp).testTag("direct_select_printer_button")
                ) {
                    Text(if (selected == null) "Select" else "Change", fontSize = 12.sp)
                }
            }

            HorizontalDivider()

            // Expandable Direct Print Options Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { optionsExpanded = !optionsExpanded }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                    Column {
                        Text("Direct Print Settings", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = settings.compactSummary(),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = MonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (optionsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (optionsExpanded) "Collapse options" else "Expand options"
                )
            }

            androidx.compose.animation.AnimatedVisibility(visible = optionsExpanded) {
                DirectPrintSettingsBody(settings = settings, onSettingsChange = onSettingsChange)
            }
        }
    }
}

/**
 * Compact printer bar for DocPreviewPrintScreen bottom dock.
 */
@Composable
fun CompactDirectPrinterBar(
    directState: DirectPrintUiState,
    settings: DirectPrintJobSettings,
    onSettingsChange: (DirectPrintJobSettings) -> Unit,
    onOpenPrinterPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showQuickOptions by remember { mutableStateOf(false) }
    val selected = directState.selectedPrinter
    val dotColor = when {
        directState.isCheckingStatus -> NeonCyan
        selected == null -> Color(0xFFFBBF24)
        directState.statusCheckError != null -> MaterialTheme.colorScheme.error
        directState.selectedPrinterStatus?.isOnline == true -> NeonEmerald
        else -> Color(0xFFFBBF24)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenPrinterPicker() }
                ) {
                    Text(
                        text = selected?.name ?: "Tap to select Wi-Fi / USB printer",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = settings.compactSummary(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { showQuickOptions = !showQuickOptions },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Toggle print options",
                        modifier = Modifier.size(18.dp)
                    )
                }
                TextButton(
                    onClick = onOpenPrinterPicker,
                    modifier = Modifier.height(34.dp)
                ) {
                    Text(if (selected == null) "Select" else "Change", fontSize = 12.sp)
                }
            }

            androidx.compose.animation.AnimatedVisibility(visible = showQuickOptions) {
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    DirectPrintSettingsBody(settings = settings, onSettingsChange = onSettingsChange)
                }
            }
        }
    }
}

@Composable
private fun DirectPrintSettingsBody(
    settings: DirectPrintJobSettings,
    onSettingsChange: (DirectPrintJobSettings) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // 1. Paper Size
        SettingGroupLabel("Paper Size")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DirectPaperOption.ALL.forEach { option ->
                FilterChip(
                    selected = settings.paperPresetId == option.presetId,
                    onClick = {
                        onSettingsChange(
                            settings.copy(
                                paperPresetId = option.presetId,
                                paperWidthMm = option.widthMm,
                                paperHeightMm = option.heightMm
                            )
                        )
                    },
                    label = { Text(option.label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        // 2. Orientation + Color Mode + Copies
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SettingGroupLabel("Orientation")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    PageOrientation.entries.forEach { orient ->
                        FilterChip(
                            selected = settings.orientation == orient,
                            onClick = { onSettingsChange(settings.copy(orientation = orient)) },
                            label = {
                                Text(
                                    if (orient == PageOrientation.PORTRAIT) "Port" else "Land",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SettingGroupLabel("Color")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    DirectPrintColorMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.colorMode == mode,
                            onClick = { onSettingsChange(settings.copy(colorMode = mode)) },
                            label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }

        // 3. Copies + Quality
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingGroupLabel("Copies")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = {
                        if (settings.copies > 1) onSettingsChange(settings.copy(copies = settings.copies - 1))
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Remove, contentDescription = "Decrease copies", modifier = Modifier.size(16.dp))
                    }
                }
                Text(
                    text = "${settings.copies}",
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = MonoFontFamily
                )
                Surface(
                    onClick = {
                        if (settings.copies < 99) onSettingsChange(settings.copy(copies = settings.copies + 1))
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Add, contentDescription = "Increase copies", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // 4. Quality
        SettingGroupLabel("Print Quality")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DirectPrintQuality.entries.forEach { quality ->
                FilterChip(
                    selected = settings.quality == quality,
                    onClick = { onSettingsChange(settings.copy(quality = quality)) },
                    label = { Text(quality.label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 5. Margins
        SettingGroupLabel("Extra Margins")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(0.0, 3.0, 5.0, 10.0).forEach { mm ->
                val selected = kotlin.math.abs(settings.marginLeftMm - mm) < 0.2 &&
                    kotlin.math.abs(settings.marginTopMm - mm) < 0.2
                FilterChip(
                    selected = selected,
                    onClick = {
                        onSettingsChange(
                            settings.copy(
                                marginTopMm = mm,
                                marginBottomMm = mm,
                                marginLeftMm = mm,
                                marginRightMm = mm
                            )
                        )
                    },
                    label = {
                        Text(if (mm == 0.0) "0 mm" else "${mm.toInt()} mm", style = MaterialTheme.typography.labelSmall)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 6. Scaling & Position
        SettingGroupLabel("Image Scaling")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DirectImageScaling.entries.forEach { scaling ->
                FilterChip(
                    selected = settings.scaling == scaling,
                    onClick = { onSettingsChange(settings.copy(scaling = scaling)) },
                    label = { Text(scaling.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        SettingGroupLabel("Position")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DirectImagePosition.entries.forEach { pos ->
                val shortLabel = when (pos) {
                    DirectImagePosition.CENTER -> "Center"
                    DirectImagePosition.TOP_LEFT -> "Top-L"
                    DirectImagePosition.TOP_CENTER -> "Top-C"
                    DirectImagePosition.BOTTOM_CENTER -> "Bottom"
                }
                FilterChip(
                    selected = settings.position == pos,
                    onClick = { onSettingsChange(settings.copy(position = pos)) },
                    label = { Text(shortLabel, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SettingGroupLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold
    )
}

/**
 * In-app Printer Discovery & Connection Modal (Wi-Fi IPP/IPPS, RAW 9100, USB OTG + Manual IP entry).
 */
@Composable
fun PrinterPickerDialog(
    controller: DirectPrintController,
    directState: DirectPrintUiState,
    onDismiss: () -> Unit,
    onPrinterChosen: (() -> Unit)? = null
) {
    var showManualForm by remember { mutableStateOf(false) }
    var manualName by remember { mutableStateOf("") }
    var manualHost by remember { mutableStateOf("") }
    var manualPort by remember { mutableStateOf("631") }
    var manualPath by remember { mutableStateOf("/ipp/print") }
    var manualProtocol by remember { mutableStateOf(PrinterProtocol.IPP) }
    var manualError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        controller.startDiscovery()
        onDispose { controller.stopDiscovery() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Print, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Select Printer", style = MaterialTheme.typography.titleLarge)
                }
                IconButton(
                    onClick = {
                        controller.stopDiscovery()
                        controller.refreshUsbPrinters()
                        controller.startDiscovery()
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Rescan printers")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Live Scanning Indicator
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (directState.isScanning) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                        Text(
                            "Scanning Wi-Fi (IPP/9100) & USB OTG printers…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            "Wi-Fi & USB printer discovery ready.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Saved Printers
                if (directState.savedPrinters.isNotEmpty()) {
                    SettingGroupLabel("Saved Printers")
                    directState.savedPrinters.forEach { printer ->
                        PrinterRowItem(
                            printer = printer,
                            isSelected = directState.selectedPrinter?.id == printer.id,
                            needsUsbPermission = printer.protocol == PrinterProtocol.USB_OTG &&
                                !controller.hasUsbPermission(printer),
                            onGrantUsb = { controller.requestUsbPermission(printer) },
                            onDelete = { controller.removeSavedPrinter(printer.id) },
                            onClick = {
                                controller.selectPrinter(printer)
                                onPrinterChosen?.invoke()
                                onDismiss()
                            }
                        )
                    }
                }

                // Discovered Printers
                val discoveredNew = directState.discoveredPrinters.filter { disc ->
                    directState.savedPrinters.none { it.id == disc.id }
                }
                SettingGroupLabel("Nearby Printers (${discoveredNew.size})")
                if (discoveredNew.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No nearby printers discovered yet. Ensure your phone and printer (e.g. Brother DCP-T730DW) share the same Wi-Fi or Wi-Fi Direct network, or add the printer IP manually below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else {
                    discoveredNew.forEach { printer ->
                        val needsPerm = printer.protocol == PrinterProtocol.USB_OTG &&
                            !controller.hasUsbPermission(printer)
                        PrinterRowItem(
                            printer = printer,
                            isSelected = false,
                            needsUsbPermission = needsPerm,
                            onGrantUsb = { controller.requestUsbPermission(printer) },
                            onDelete = null,
                            onClick = {
                                if (needsPerm) {
                                    controller.requestUsbPermission(printer)
                                } else {
                                    controller.selectPrinter(printer)
                                    onPrinterChosen?.invoke()
                                    onDismiss()
                                }
                            }
                        )
                    }
                }

                HorizontalDivider()

                // Manual Printer Setup
                OutlinedButton(
                    onClick = { showManualForm = !showManualForm },
                    modifier = Modifier.fillMaxWidth().testTag("manual_printer_toggle")
                ) {
                    Icon(if (showManualForm) Icons.Default.ExpandLess else Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (showManualForm) "Hide Manual IP Setup" else "Add Printer by IP Address")
                }

                androidx.compose.animation.AnimatedVisibility(visible = showManualForm) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(PrinterProtocol.IPP, PrinterProtocol.IPPS, PrinterProtocol.RAW_9100).forEach { proto ->
                                FilterChip(
                                    selected = manualProtocol == proto,
                                    onClick = {
                                        manualProtocol = proto
                                        manualPort = proto.defaultPort.toString()
                                        manualPath = proto.defaultPath
                                    },
                                    label = { Text(proto.shortLabel, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = manualName,
                            onValueChange = { manualName = it },
                            label = { Text("Printer Name (optional)") },
                            placeholder = { Text("e.g., Brother DCP-T730DW") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = manualHost,
                            onValueChange = { manualHost = it; manualError = null },
                            label = { Text("IP Address / Hostname") },
                            placeholder = { Text("e.g., 192.168.1.50") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            modifier = Modifier.fillMaxWidth().testTag("manual_printer_host_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = manualPort,
                                onValueChange = { manualPort = it.filter(Char::isDigit) },
                                label = { Text("Port") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(0.4f)
                            )
                            if (manualProtocol != PrinterProtocol.RAW_9100) {
                                OutlinedTextField(
                                    value = manualPath,
                                    onValueChange = { manualPath = it },
                                    label = { Text("Path") },
                                    placeholder = { Text("/ipp/print") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.6f)
                                )
                            }
                        }
                        manualError?.let { err ->
                            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        Button(
                            onClick = {
                                val res = controller.addManualPrinter(
                                    name = manualName,
                                    protocol = manualProtocol,
                                    host = manualHost,
                                    port = manualPort.toIntOrNull() ?: manualProtocol.defaultPort,
                                    resourcePath = manualPath
                                )
                                if (res.isSuccess) {
                                    onPrinterChosen?.invoke()
                                    onDismiss()
                                } else {
                                    manualError = res.exceptionOrNull()?.message
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("manual_printer_save_button")
                        ) {
                            Text("Connect & Save Printer")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun PrinterRowItem(
    printer: PrinterDevice,
    isSelected: Boolean,
    needsUsbPermission: Boolean,
    onGrantUsb: () -> Unit,
    onDelete: (() -> Unit)?,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = when (printer.protocol) {
                    PrinterProtocol.USB_OTG -> Icons.Default.Usb
                    PrinterProtocol.RAW_9100 -> Icons.Default.Router
                    else -> Icons.Default.Wifi
                },
                contentDescription = null,
                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = printer.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = printer.subtitle(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (needsUsbPermission) {
                TextButton(onClick = onGrantUsb, modifier = Modifier.height(30.dp)) {
                    Text("Allow USB", fontSize = 11.sp)
                }
            } else if (isSelected) {
                Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = NeonEmerald, modifier = Modifier.size(18.dp))
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Remove printer", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

/**
 * In-app Print Job Progress, Completion & Error Modal — zero Android Print Dialog interruption.
 */
@Composable
fun DirectPrintProgressDialog(
    jobState: DirectPrintJobState,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    onRetry: (() -> Unit)? = null,
    onChangePrinter: (() -> Unit)? = null
) {
    if (!jobState.isVisible) return

    AlertDialog(
        onDismissRequest = { if (!jobState.isActive) onDismiss() },
        icon = {
            when (jobState.phase) {
                PrintJobPhase.COMPLETED -> Icon(Icons.Default.CheckCircle, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(32.dp))
                PrintJobPhase.FAILED, PrintJobPhase.CANCELLED -> Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(32.dp))
                else -> Icon(Icons.Default.Print, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
            }
        },
        title = {
            Text(
                text = when (jobState.phase) {
                    PrintJobPhase.COMPLETED -> "Print Job Sent"
                    PrintJobPhase.FAILED -> "Printing Failed"
                    PrintJobPhase.CANCELLED -> "Print Cancelled"
                    else -> "Printing Directly…"
                },
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (jobState.printerName.isNotBlank()) {
                    Text(
                        text = "Printer: ${jobState.printerName}",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                if (jobState.isActive) {
                    LinearProgressIndicator(
                        progress = { jobState.progress.coerceIn(0.05f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text(
                    text = jobState.statusMessage,
                    style = MaterialTheme.typography.bodyMedium
                )
                jobState.errorDetails?.let { detail ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                if (jobState.ippJobId != null) {
                    Text(
                        text = "Job #${jobState.ippJobId} • ${jobState.ippJobState ?: "Active"}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            if (jobState.isActive) {
                TextButton(onClick = onCancel) { Text("Cancel Job") }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (jobState.phase == PrintJobPhase.FAILED && onRetry != null) {
                        Button(onClick = onRetry) { Text("Retry") }
                    }
                    TextButton(onClick = onDismiss) { Text("Done") }
                }
            }
        },
        dismissButton = {
            if (!jobState.isActive && jobState.phase == PrintJobPhase.FAILED && onChangePrinter != null) {
                TextButton(onClick = {
                    onDismiss()
                    onChangePrinter()
                }) {
                    Text("Change Printer")
                }
            }
        }
    )
}
