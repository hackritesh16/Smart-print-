package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.model.CustomerPhotoItem
import com.example.core.model.PhotoSizePreset
import com.example.core.units.UnitConverter
import com.example.ui.viewmodel.SmartIdUiState
import com.example.ui.viewmodel.SmartIdViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopModeScreen(
    uiState: SmartIdUiState,
    viewModel: SmartIdViewModel,
    onBack: () -> Unit,
    onAddFromGallery: () -> Unit,
    onAddFromCamera: () -> Unit,
    onAddFromFiles: () -> Unit,
    onEditCustomerPhoto: (String) -> Unit,
    onOpenSheetSettings: () -> Unit,
    onOpenPreview: () -> Unit,
    onOpenExport: () -> Unit
) {
    val layout = uiState.layout
    val unit = uiState.config.displayUnit

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Multi-Photo Shop Mode", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "${uiState.customers.size} customer(s) • ${layout.totalCopiesPlaced} copies • ${layout.totalPages} sheet(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("shop_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSheetSettings) {
                        Icon(Icons.Default.Tune, contentDescription = "Paper & Margin Settings")
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 6.dp, shadowElevation = 8.dp) {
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
                            .testTag("shop_preview_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Preview Sheet")
                    }
                    Button(
                        onClick = onOpenExport,
                        enabled = layout.isValid && uiState.customers.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("shop_print_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Print Batch")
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Batch Efficiency Summary Card
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Batch Sheet Optimization",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = if (layout.isValid) {
                                            "${UnitConverter.formatDimensions(layout.pageWidthMm, layout.pageHeightMm, unit)} • ${layout.totalPages} pg • ${layout.remainingUnusedSlots} free slots"
                                        } else {
                                            layout.errorMessage ?: "Add customers to pack sheets automatically."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (layout.isValid) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "${layout.paperUtilizationPercent}%",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onAddFromGallery,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("shop_add_gallery_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Photos")
                                }
                                FilledTonalButton(
                                    onClick = onAddFromCamera,
                                    modifier = Modifier.testTag("shop_add_camera_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.CameraAlt, contentDescription = "Camera", modifier = Modifier.size(18.dp))
                                }
                                FilledTonalButton(
                                    onClick = onAddFromFiles,
                                    modifier = Modifier.testTag("shop_add_files_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.FolderOpen, contentDescription = "Files", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                if (uiState.customers.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("No customers added yet", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Import 2 or more customer photos to pack different copy counts and sizes onto shared sheets.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(uiState.customers, key = { it.id }) { customer ->
                        ShopCustomerCard(
                            customer = customer,
                            uiState = uiState,
                            onLabelChange = { viewModel.updateCustomerLabel(customer.id, it) },
                            onCopiesChange = { viewModel.updateCustomerCopies(customer.id, it) },
                            onToggleCustomSize = { enabled ->
                                viewModel.updateCustomerCustomSize(customer.id, useCustomSize = enabled)
                            },
                            onSelectPresetSize = { preset ->
                                viewModel.updateCustomerCustomSize(
                                    customerId = customer.id,
                                    useCustomSize = true,
                                    presetId = preset.id,
                                    widthMm = preset.widthMm,
                                    heightMm = preset.heightMm
                                )
                            },
                            onEditPhoto = { onEditCustomerPhoto(customer.id) },
                            onRemove = { viewModel.removeCustomer(customer.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShopCustomerCard(
    customer: CustomerPhotoItem,
    uiState: SmartIdUiState,
    onLabelChange: (String) -> Unit,
    onCopiesChange: (Int) -> Unit,
    onToggleCustomSize: (Boolean) -> Unit,
    onSelectPresetSize: (PhotoSizePreset) -> Unit,
    onEditPhoto: () -> Unit,
    onRemove: () -> Unit
) {
    val dpiReport = uiState.dpiReports[customer.id]
    val effectiveW = if (customer.useCustomSize) customer.customWidthMm else uiState.config.photoWidthMm
    val effectiveH = if (customer.useCustomSize) customer.customHeightMm else uiState.config.photoHeightMm

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("shop_customer_card_${customer.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = File(customer.imagePath),
                    contentDescription = customer.label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 60.dp, height = 75.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(onClick = onEditPhoto)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(
                        value = customer.label,
                        onValueChange = onLabelChange,
                        singleLine = true,
                        label = { Text("Customer Name") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "${UnitConverter.formatDimensions(effectiveW, effectiveH, uiState.config.displayUnit)} • ${dpiReport?.effectiveDpi ?: 0} DPI",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Column {
                    IconButton(onClick = onEditPhoto) {
                        Icon(Icons.Default.Crop, contentDescription = "Edit photo")
                    }
                    IconButton(onClick = onRemove) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Remove customer",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Independent Copy Count Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(2, 4, 6, 8).forEach { count ->
                        FilterChip(
                            selected = customer.copies == count,
                            onClick = { onCopiesChange(count) },
                            label = { Text("$count") }
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = { onCopiesChange((customer.copies - 1).coerceAtLeast(1)) },
                        modifier = Modifier.size(42.dp)
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Minus", modifier = Modifier.size(16.dp))
                    }
                    Text(
                        text = "${customer.copies}",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    FilledTonalIconButton(
                        onClick = { onCopiesChange((customer.copies + 1).coerceAtMost(100)) },
                        modifier = Modifier.size(42.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Plus", modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Optional Per-Customer Size Override
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Use different photo size for this customer", style = MaterialTheme.typography.bodySmall)
                Switch(
                    checked = customer.useCustomSize,
                    onCheckedChange = onToggleCustomSize
                )
            }

            if (customer.useCustomSize) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PhotoSizePreset.entries.filter { it != PhotoSizePreset.CUSTOM }, key = { it.id }) { preset ->
                        FilterChip(
                            selected = customer.customPhotoPresetId == preset.id,
                            onClick = { onSelectPresetSize(preset) },
                            label = { Text(preset.title) }
                        )
                    }
                }
            }
        }
    }
}
