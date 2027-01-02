package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.model.SavedPresetData
import com.example.core.model.SavedProjectData
import com.example.core.scanner.DocumentProjectData
import com.example.core.units.UnitConverter
import com.example.ui.components.AuroraGlassBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassIconCircle
import com.example.ui.components.GlassStatusPill
import com.example.ui.components.GlassTokens
import com.example.ui.components.NeonGradientIconBadge
import com.example.ui.components.NeonSmartPrintWordmark
import com.example.ui.components.adaptiveGlassAccent
import com.example.ui.components.isDarkGlassScheme
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonElectricBlue
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonViolet
import com.example.ui.viewmodel.SmartIdUiState
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    uiState: SmartIdUiState,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onSelectPhoto: () -> Unit,
    onLaunchCamera: () -> Unit,
    onImportFiles: () -> Unit,
    onOpenShopMode: () -> Unit,
    onOpenDocScanner: () -> Unit,
    onOpenCalibration: () -> Unit,
    onOpenPrintSettings: () -> Unit = {},
    onContinueActiveSheet: () -> Unit,
    onApplyPreset: (SavedPresetData) -> Unit,
    onOpenProject: (SavedProjectData) -> Unit,
    onDuplicateProject: (SavedProjectData) -> Unit,
    onDeleteProject: (SavedProjectData) -> Unit,
    onClearRecentHistory: () -> Unit,
    docProjects: List<DocumentProjectData> = emptyList(),
    onOpenDocProject: (DocumentProjectData) -> Unit = {},
    onRenameDocProject: (Long, String) -> Unit = { _, _ -> },
    onDuplicateDocProject: (DocumentProjectData) -> Unit = {},
    onDeleteDocProject: (DocumentProjectData) -> Unit = {}
) {
    var renamingDocProject by remember { mutableStateOf<DocumentProjectData?>(null) }
    var renameDocText by remember { mutableStateOf("") }
    var deletingProject by remember { mutableStateOf<SavedProjectData?>(null) }
    var deletingDocProject by remember { mutableStateOf<DocumentProjectData?>(null) }
    val accentColor = adaptiveGlassAccent()
    val hasActiveSession = uiState.customers.isNotEmpty()

    AuroraGlassBackground(isDark = isDarkTheme) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 114.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Liquid Glass Brand Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .shadow(10.dp, RoundedCornerShape(14.dp), ambientColor = NeonCyan, spotColor = NeonViolet)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(GlassTokens.neonCtaBrush)
                                    .border(1.dp, Color.White.copy(alpha = 0.40f), RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Print,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(25.dp)
                                )
                            }
                            Column {
                                NeonSmartPrintWordmark()
                                Text(
                                    text = "Print Smart. Work Smart.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassIconCircle(
                                icon = Icons.Default.Tune,
                                contentDescription = "Print Settings",
                                onClick = onOpenPrintSettings,
                                tint = accentColor,
                                modifier = Modifier.testTag("home_print_settings_button")
                            )
                            GlassIconCircle(
                                icon = Icons.Default.Straighten,
                                contentDescription = "Print Calibration",
                                onClick = onOpenCalibration,
                                tint = accentColor,
                                modifier = Modifier.testTag("home_calibration_button")
                            )
                            GlassIconCircle(
                                icon = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "Toggle theme",
                                onClick = onToggleTheme,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("home_theme_toggle")
                            )
                        }
                    }
                }

                // 2. Hero Welcome Line
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Smart Print Studio",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "300 DPI • Millimetre-accurate • 100% offline",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 3. 2×2 Liquid Glass Neon Bento Grid (matching reference!)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            NeonGlassTile(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_select_photo_button"),
                                icon = Icons.Default.PhotoLibrary,
                                title = "Photo Print",
                                subtitle = "Passport sheets",
                                startColor = NeonCyan,
                                endColor = NeonElectricBlue,
                                borderBrush = GlassTokens.cyanBorder,
                                onClick = onSelectPhoto
                            )
                            NeonGlassTile(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_doc_scanner_card"),
                                icon = Icons.Default.DocumentScanner,
                                title = "Scan Docs",
                                subtitle = "A4 merge & crop",
                                startColor = NeonElectricBlue,
                                endColor = NeonCyan,
                                borderBrush = GlassTokens.cyanVioletBorder,
                                onClick = onOpenDocScanner
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            NeonGlassTile(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_shop_mode_card"),
                                icon = Icons.Default.Groups,
                                title = "Shop Mode",
                                subtitle = "Batch customers",
                                startColor = NeonPurple,
                                endColor = NeonViolet,
                                borderBrush = GlassTokens.violetBorder,
                                onClick = onOpenShopMode
                            )
                            NeonGlassTile(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_camera_card"),
                                icon = Icons.Default.CameraAlt,
                                title = "Camera",
                                subtitle = "Capture portrait",
                                startColor = NeonCyan,
                                endColor = NeonPurple,
                                borderBrush = GlassTokens.cyanBorder,
                                onClick = onLaunchCamera
                            )
                        }
                    }
                }

                // 4. Connected / Active Session Glass Banner (matching reference HP card!)
                item {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (hasActiveSession) Modifier.testTag("home_continue_sheet_button")
                                else Modifier.testTag("home_files_card")
                            ),
                        shape = RoundedCornerShape(20.dp),
                        borderBrush = GlassTokens.cyanVioletBorder,
                        borderWidth = 1.4.dp,
                        onClick = if (hasActiveSession) onContinueActiveSheet else onImportFiles
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            NeonGradientIconBadge(
                                icon = if (hasActiveSession) Icons.Default.Print else Icons.Default.FolderOpen,
                                startColor = if (hasActiveSession) NeonEmerald else NeonCyan,
                                endColor = NeonElectricBlue,
                                size = 50.dp,
                                iconSize = 24.dp
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                GlassStatusPill(
                                    text = if (hasActiveSession) "Active Sheet • Ready" else "Offline Engine • Ready",
                                    dotColor = NeonEmerald
                                )
                                Text(
                                    text = if (hasActiveSession) {
                                        "${uiState.layout.totalCopiesPlaced} copies across ${uiState.layout.totalPages} page(s)"
                                    } else {
                                        "Import JPG, PNG, WebP files"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.12f),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = adaptiveGlassAccent(),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Quick Files chip when active session occupies the banner above
                if (hasActiveSession) {
                    item {
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_files_card"),
                            shape = RoundedCornerShape(16.dp),
                            borderBrush = GlassTokens.subtleGlassBorder,
                            onClick = onImportFiles
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Default.FolderOpen,
                                    contentDescription = null,
                                    tint = adaptiveGlassAccent(),
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    "Import Files (JPG, PNG, WebP)",
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // 5. Studio Presets Strip
                if (uiState.presets.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionHeaderRow(icon = Icons.Default.Tune, title = "Studio Presets")
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(uiState.presets, key = { it.id }) { preset ->
                                    GlassCard(
                                        modifier = Modifier
                                            .width(228.dp)
                                            .testTag("preset_card_${preset.id}"),
                                        shape = RoundedCornerShape(16.dp),
                                        borderBrush = GlassTokens.subtleGlassBorder,
                                        onClick = { onApplyPreset(preset) }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = preset.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = UnitConverter.formatDimensions(preset.config.photoWidthMm, preset.config.photoHeightMm, preset.config.displayUnit),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = adaptiveGlassAccent()
                                            )
                                            Text(
                                                text = "Paper ${UnitConverter.formatDimensions(preset.config.effectivePaperWidthMm, preset.config.effectivePaperHeightMm, preset.config.displayUnit)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 6. Saved Projects Section
                item {
                    SectionHeaderRow(
                        icon = Icons.Default.FolderOpen,
                        title = "Saved Projects (${uiState.savedProjectsList.size})"
                    )
                }
                if (uiState.savedProjectsList.isEmpty()) {
                    item {
                        EmptyGlassPlaceholder("Saved studio layouts appear here for one-tap reopening.")
                    }
                } else {
                    items(uiState.savedProjectsList, key = { "proj_${it.id}" }) { project ->
                        ProjectRowCard(
                            project = project,
                            onOpen = { onOpenProject(project) },
                            onDuplicate = { onDuplicateProject(project) },
                            onDelete = { deletingProject = project }
                        )
                    }
                }

                // 7. Document Combine Projects
                if (docProjects.isNotEmpty()) {
                    item {
                        SectionHeaderRow(
                            icon = Icons.Default.DocumentScanner,
                            title = "Document Projects (${docProjects.size})"
                        )
                    }
                    items(docProjects, key = { "docproj_${it.id}" }) { docProject ->
                        DocumentProjectRowCard(
                            project = docProject,
                            onOpen = { onOpenDocProject(docProject) },
                            onRename = {
                                renamingDocProject = docProject
                                renameDocText = docProject.name
                            },
                            onDuplicate = { onDuplicateDocProject(docProject) },
                            onDelete = { deletingDocProject = docProject }
                        )
                    }
                }

                // 8. Recent Prints Section
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionHeaderRow(
                            icon = Icons.Default.History,
                            title = "Recent Prints (${uiState.recentPrintsList.size})"
                        )
                        if (uiState.recentPrintsList.isNotEmpty()) {
                            TextButton(
                                onClick = onClearRecentHistory,
                                modifier = Modifier.testTag("clear_history_button")
                            ) {
                                Text("Clear", color = adaptiveGlassAccent())
                            }
                        }
                    }
                }
                if (uiState.recentPrintsList.isEmpty()) {
                    item {
                        EmptyGlassPlaceholder("Printed and exported sheets appear here automatically.")
                    }
                } else {
                    items(uiState.recentPrintsList, key = { "recent_${it.id}" }) { project ->
                        ProjectRowCard(
                            project = project,
                            onOpen = { onOpenProject(project) },
                            onDuplicate = { onDuplicateProject(project) },
                            onDelete = { deletingProject = project }
                        )
                    }
                }

                // 9. Discreet Offline Footer
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            tint = NeonEmerald,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "100% offline • Customer photos never leave this device",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Subtle bottom scrim so scrolled list text doesn't bleed under the floating dock
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(98.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                MaterialTheme.colorScheme.background.copy(alpha = 0.88f),
                                MaterialTheme.colorScheme.background
                            )
                        )
                    )
            )

            // Floating Liquid Glass Bottom Navigation Dock (matching reference!)
            FloatingGlassBottomDock(
                isDark = isDarkTheme,
                onHome = {},
                onScan = onOpenDocScanner,
                onQuickAction = onSelectPhoto,
                onShop = onOpenShopMode,
                onCalibrate = onOpenCalibration,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .widthIn(max = 520.dp)
            )
        }
    }

    val targetRename = renamingDocProject
    if (targetRename != null) {
        AlertDialog(
            onDismissRequest = { renamingDocProject = null },
            title = { Text("Rename Document Project") },
            text = {
                OutlinedTextField(
                    value = renameDocText,
                    onValueChange = { renameDocText = it },
                    label = { Text("Project Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameDocProject(targetRename.id, renameDocText)
                        renamingDocProject = null
                    },
                    enabled = renameDocText.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingDocProject = null }) { Text("Cancel") }
            }
        )
    }

    val confirmProject = deletingProject
    if (confirmProject != null) {
        AlertDialog(
            onDismissRequest = { deletingProject = null },
            title = { Text(if (confirmProject.isRecentPrint) "Remove Recent Print?" else "Delete Saved Project?") },
            text = { Text("Remove \"${confirmProject.name}\" from your device? This action cannot be undone.") },
            confirmButton = {
                Button(onClick = {
                    onDeleteProject(confirmProject)
                    deletingProject = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletingProject = null }) { Text("Cancel") }
            }
        )
    }

    val confirmDocProject = deletingDocProject
    if (confirmDocProject != null) {
        AlertDialog(
            onDismissRequest = { deletingDocProject = null },
            title = { Text("Delete Document Project?") },
            text = { Text("Remove \"${confirmDocProject.name}\" from your device? This action cannot be undone.") },
            confirmButton = {
                Button(onClick = {
                    onDeleteDocProject(confirmDocProject)
                    deletingDocProject = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletingDocProject = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun NeonGlassTile(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    title: String,
    subtitle: String,
    startColor: Color,
    endColor: Color,
    borderBrush: Brush,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = modifier.heightIn(min = 128.dp),
        shape = RoundedCornerShape(26.dp),
        borderBrush = borderBrush,
        borderWidth = 1.25.dp,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NeonGradientIconBadge(
                icon = icon,
                startColor = startColor,
                endColor = endColor,
                size = 44.dp,
                iconSize = 22.dp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val darkTile = isDarkGlassScheme()
                val tileAccent = adaptiveGlassAccent()
                Surface(
                    shape = CircleShape,
                    color = if (darkTile) Color.White.copy(alpha = 0.12f) else tileAccent.copy(alpha = 0.12f),
                    border = BorderStroke(
                        0.8.dp,
                        if (darkTile) Color.White.copy(alpha = 0.22f) else tileAccent.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = if (darkTile) Color.White else tileAccent,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingGlassBottomDock(
    isDark: Boolean,
    onHome: () -> Unit,
    onScan: () -> Unit,
    onQuickAction: () -> Unit,
    onShop: () -> Unit,
    onCalibrate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dockFill = if (isDark) {
        Brush.linearGradient(listOf(Color(0xCC162454), Color(0xBD0B1333)))
    } else {
        Brush.verticalGradient(listOf(Color(0xF2FFFFFF), Color(0xF5EEF4FF)))
    }
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(999.dp),
        borderBrush = GlassTokens.cyanVioletBorder,
        borderWidth = 1.2.dp,
        fillBrushOverride = dockFill
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            DockItem(Icons.Default.Home, "Home", active = true, onClick = onHome)
            DockItem(Icons.Default.DocumentScanner, "Scan", active = false, onClick = onScan)
            // Center glowing neon orb action button
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .shadow(14.dp, CircleShape, ambientColor = NeonCyan, spotColor = NeonViolet)
                    .clip(CircleShape)
                    .background(GlassTokens.neonCtaBrush)
                    .border(1.5.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                    .clickable(onClick = onQuickAction),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Bolt,
                    contentDescription = "Quick Select Photo",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            DockItem(Icons.Default.Groups, "Shop", active = false, onClick = onShop)
            DockItem(Icons.Default.Straighten, "Scale", active = false, onClick = onCalibrate)
        }
    }
}

@Composable
private fun DockItem(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val tint = if (active) adaptiveGlassAccent() else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(21.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
    }
}

@Composable
private fun SectionHeaderRow(
    icon: ImageVector,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(17.dp),
            tint = adaptiveGlassAccent()
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun EmptyGlassPlaceholder(message: String) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        borderBrush = GlassTokens.subtleGlassBorder
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        )
    }
}

@Composable
private fun ProjectRowCard(
    project: SavedProjectData,
    onOpen: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val thumbPath = project.customers.firstOrNull()?.imagePath
    val dateStr = SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(project.updatedAt))

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("project_card_${project.id}"),
        shape = RoundedCornerShape(18.dp),
        borderBrush = GlassTokens.subtleGlassBorder,
        onClick = onOpen
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(NeonElectricBlue.copy(0.35f), NeonViolet.copy(0.35f)))),
                contentAlignment = Alignment.Center
            ) {
                if (thumbPath != null && File(thumbPath).exists()) {
                    AsyncImage(
                        model = File(thumbPath),
                        contentDescription = project.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text("IMG", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = project.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${project.totalCopies} copies • ${project.totalPages} pg • ${
                        UnitConverter.formatDimensions(
                            project.config.photoWidthMm,
                            project.config.photoHeightMm,
                            project.config.displayUnit
                        )
                    }",
                    style = MaterialTheme.typography.labelSmall,
                    color = adaptiveGlassAccent()
                )
                Text(
                    text = dateStr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = onDuplicate, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate project", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = "Delete project",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun DocumentProjectRowCard(
    project: DocumentProjectData,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val thumbPath = project.documents.firstOrNull()?.sourceImagePath
    val dateStr = SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(project.updatedAt))

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("doc_project_card_${project.id}"),
        shape = RoundedCornerShape(18.dp),
        borderBrush = GlassTokens.subtleGlassBorder,
        onClick = onOpen
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFFEF4444).copy(0.45f), NeonPurple.copy(0.40f)))),
                contentAlignment = Alignment.Center
            ) {
                if (thumbPath != null && File(thumbPath).exists()) {
                    AsyncImage(
                        model = File(thumbPath),
                        contentDescription = project.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text("A4", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = project.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${project.documents.size} doc(s) • ${project.totalPages} sheet(s) • ${project.config.layoutMode.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = adaptiveGlassAccent()
                )
                Text(
                    text = dateStr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = onRename, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Edit, contentDescription = "Rename document project", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDuplicate, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate document project", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = "Delete document project",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
