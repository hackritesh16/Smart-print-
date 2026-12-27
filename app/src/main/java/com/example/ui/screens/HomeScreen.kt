package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.model.SavedPresetData
import com.example.core.model.SavedProjectData
import com.example.core.scanner.DocumentProjectData
import com.example.core.units.UnitConverter
import com.example.ui.viewmodel.SmartIdUiState
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Print,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Smart Print",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer
                                ) {
                                    Text(
                                        text = "OFFLINE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Passport Photo & A4 Studio",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenCalibration,
                        modifier = Modifier.testTag("home_calibration_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Straighten,
                            contentDescription = "Print Calibration"
                        )
                    }
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("home_theme_toggle")
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Toggle theme"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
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
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Primary Hero Card — Passport Photo Studio
                item {
                    StudioHeroCard(
                        hasActiveSession = uiState.customers.isNotEmpty(),
                        activeCopies = uiState.layout.totalCopiesPlaced,
                        activePages = uiState.layout.totalPages,
                        onSelectPhoto = onSelectPhoto,
                        onContinueActiveSheet = onContinueActiveSheet
                    )
                }

                // 2. Core Workflows Bento Grid (Scan & Combine + Shop Mode side-by-side)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StudioBentoCard(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_doc_scanner_card"),
                            icon = Icons.Default.DocumentScanner,
                            badgeBg = MaterialTheme.colorScheme.secondary,
                            badgeFg = MaterialTheme.colorScheme.onSecondary,
                            title = "Scan & Combine",
                            subtitle = "A4 multi-page docs with edge crop & filters",
                            onClick = onOpenDocScanner
                        )
                        StudioBentoCard(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_shop_mode_card"),
                            icon = Icons.Default.Groups,
                            badgeBg = MaterialTheme.colorScheme.primary,
                            badgeFg = MaterialTheme.colorScheme.onPrimary,
                            title = "Shop Mode",
                            subtitle = "Batch multiple customers on one sheet",
                            onClick = onOpenShopMode
                        )
                    }
                }

                // 3. Quick Import Actions (Camera & Files)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StudioActionTile(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_camera_card"),
                            icon = Icons.Default.CameraAlt,
                            title = "Camera",
                            subtitle = "Capture portrait",
                            onClick = onLaunchCamera
                        )
                        StudioActionTile(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_files_card"),
                            icon = Icons.Default.FolderOpen,
                            title = "Files",
                            subtitle = "JPG, PNG, WebP",
                            onClick = onImportFiles
                        )
                    }
                }

                // 4. Studio Presets Strip
                if (uiState.presets.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SectionHeaderRow(
                                    icon = Icons.Default.Tune,
                                    title = "Studio Presets"
                                )
                                Text(
                                    text = "Tap to load",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(uiState.presets, key = { it.id }) { preset ->
                                    PresetQuickCard(
                                        preset = preset,
                                        onClick = { onApplyPreset(preset) }
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Saved Projects Section
                item {
                    SectionHeaderRow(
                        icon = Icons.Default.FolderOpen,
                        title = "Saved Projects (${uiState.savedProjectsList.size})"
                    )
                }

                if (uiState.savedProjectsList.isEmpty()) {
                    item {
                        EmptySectionPlaceholder(
                            message = "Saved studio layouts appear here for one-tap reopening."
                        )
                    }
                } else {
                    items(uiState.savedProjectsList, key = { "proj_${it.id}" }) { project ->
                        ProjectRowCard(
                            project = project,
                            onOpen = { onOpenProject(project) },
                            onDuplicate = { onDuplicateProject(project) },
                            onDelete = { onDeleteProject(project) }
                        )
                    }
                }

                // 6. Saved Document Combine Projects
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
                            onDelete = { onDeleteDocProject(docProject) }
                        )
                    }
                }

                // 7. Recent Prints Section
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
                                Text("Clear")
                            }
                        }
                    }
                }

                if (uiState.recentPrintsList.isEmpty()) {
                    item {
                        EmptySectionPlaceholder(
                            message = "Printed and exported sheets appear here automatically."
                        )
                    }
                } else {
                    items(uiState.recentPrintsList, key = { "recent_${it.id}" }) { project ->
                        ProjectRowCard(
                            project = project,
                            onOpen = { onOpenProject(project) },
                            onDuplicate = { onDuplicateProject(project) },
                            onDelete = { onDeleteProject(project) }
                        )
                    }
                }

                // 8. Discreet Offline Privacy Footer
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "100% offline • Customer photos stay privately on device",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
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
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingDocProject = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun StudioHeroCard(
    hasActiveSession: Boolean,
    activeCopies: Int,
    activePages: Int,
    onSelectPhoto: () -> Unit,
    onContinueActiveSheet: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, Color(0x33FFFFFF)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 208.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_studio_hero_1796789268084),
                contentDescription = "Passport photo sheet precision studio preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xE60B172A),
                                Color(0xCC1E3A5F)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = Color(0x2E60A5FA),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, Color(0x4493C5FD))
                    ) {
                        Text(
                            text = "300 DPI • MM-ACCURATE",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFDBEAFE),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = "Print-Ready Passport Sheets",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Exact dimensions, smart cutting guides & direct Android print.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onSelectPhoto,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("home_select_photo_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF0F172A)
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddPhotoAlternate,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Select Photo",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (hasActiveSession) {
                        FilledTonalButton(
                            onClick = onContinueActiveSheet,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("home_continue_sheet_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color(0xFF2563EB),
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Print,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("${activeCopies}× (${activePages}p)")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioBentoCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    badgeBg: Color,
    badgeFg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .heightIn(min = 132.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = badgeBg,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun StudioActionTile(
    modifier: Modifier,
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                modifier = Modifier.size(36.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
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
        }
    }
}

@Composable
private fun PresetQuickCard(
    preset: SavedPresetData,
    onClick: () -> Unit
) {
    OutlinedCard(
        modifier = Modifier
            .width(196.dp)
            .clickable(onClick = onClick)
            .testTag("preset_card_${preset.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = preset.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = UnitConverter.formatDimensions(preset.config.photoWidthMm, preset.config.photoHeightMm, preset.config.displayUnit),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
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
            tint = MaterialTheme.colorScheme.secondary
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium
        )
    }
}

@Composable
private fun EmptySectionPlaceholder(message: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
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

    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("project_card_${project.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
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
                    Icon(
                        imageVector = Icons.Default.Print,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = dateStr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = onDuplicate, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Duplicate project",
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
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

    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("doc_project_card_${project.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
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
                    Icon(
                        imageVector = Icons.Default.DocumentScanner,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = dateStr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = onRename, modifier = Modifier.size(42.dp)) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Rename document project",
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onDuplicate, modifier = Modifier.size(42.dp)) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Duplicate document project",
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(42.dp)) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete document project",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
