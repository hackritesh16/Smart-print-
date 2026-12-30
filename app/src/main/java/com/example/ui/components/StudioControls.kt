package com.example.ui.components

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.core.imaging.PhotoEditProcessor
import com.example.core.layout.CuttingGuideGeometry
import com.example.core.layout.LayoutPage
import com.example.core.model.BorderMode
import com.example.core.model.CustomerPhotoItem
import com.example.core.model.CuttingLineStyle
import com.example.core.model.PrintSheetConfig
import com.example.core.units.PhysicalUnit
import com.example.core.units.UnitConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun ExpandableSectionCard(
    title: String,
    summary: String,
    icon: ImageVector,
    initiallyExpanded: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
fun DecimalMeasureSlider(
    label: String,
    valueMm: Double,
    unit: PhysicalUnit,
    rangeMm: ClosedFloatingPointRange<Float>,
    onValueMmChange: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    var text by remember(valueMm, unit) {
        mutableStateOf(UnitConverter.formatInputNumber(valueMm, unit))
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(
                value = text,
                onValueChange = { raw ->
                    text = raw
                    raw.toDoubleOrNull()?.let { parsed ->
                        val mm = UnitConverter.toMm(parsed, unit).coerceIn(
                            rangeMm.start.toDouble(),
                            rangeMm.endInclusive.toDouble()
                        )
                        onValueMmChange(mm)
                    }
                },
                singleLine = true,
                suffix = { Text(unit.symbol, style = MaterialTheme.typography.labelSmall) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = MaterialTheme.typography.labelMedium,
                modifier = Modifier.width(106.dp)
            )
        }
        Slider(
            value = valueMm.toFloat().coerceIn(rangeMm.start, rangeMm.endInclusive),
            onValueChange = { onValueMmChange((it * 10f).roundToInt() / 10.0) },
            valueRange = rangeMm
        )
    }
}

@Composable
fun ColorSwatchRow(
    selectedColorArgb: Long,
    onSelectColor: (Long) -> Unit,
    colors: List<Pair<String, Long>> = listOf(
        "Black" to 0xFF111827L,
        "Slate" to 0xFF64748BL,
        "White" to 0xFFFFFFFFL,
        "Navy" to 0xFF0F2A4AL,
        "Cobalt" to 0xFF0061A4L,
        "Crimson" to 0xFFC62828L,
        "Emerald" to 0xFF0A7E5CL
    )
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        colors.forEach { (name, argb) ->
            val selected = selectedColorArgb == argb
            val swatchColor = Color(argb)
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(swatchColor)
                    .border(
                        width = if (selected) 2.5.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
                        shape = CircleShape
                    )
                    .clickable { onSelectColor(argb) },
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "$name selected",
                        tint = if (argb == 0xFFFFFFFFL) Color.Black else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * Exact physical-geometry sheet preview Canvas that mirrors SheetRenderer's PDF/300 DPI geometry.
 */
private val SheetPreviewBitmapCache = LruCache<String, Bitmap>(24)

@Composable
fun RealisticSheetPreviewCanvas(
    page: LayoutPage,
    config: PrintSheetConfig,
    customers: List<CustomerPhotoItem>,
    showRuler: Boolean,
    showMarginGuides: Boolean = true,
    modifier: Modifier = Modifier
) {
    // Fast LruCache-backed preview bitmaps so LazyColumn scroll-back is instant (0ms, zero re-decode!).
    val customersById = remember(customers) { customers.associateBy { it.id } }
    fun cacheKeyFor(slot: com.example.core.layout.PlacedPhotoSlot, customer: CustomerPhotoItem): String {
        val logicalW = if (slot.rotated90) slot.photoHeightMm else slot.photoWidthMm
        val logicalH = if (slot.rotated90) slot.photoWidthMm else slot.photoHeightMm
        return "${customer.id}|${customer.imagePath}|${customer.editParams.hashCode()}|${logicalW.toInt()}x${logicalH.toInt()}|${slot.rotated90}"
    }
    val renderKey = remember(page, customers) {
        page.slots.mapNotNull { slot ->
            val c = customersById[slot.customerId] ?: return@mapNotNull null
            cacheKeyFor(slot, c)
        }.distinct()
    }
    var previewBitmaps by remember(renderKey) {
        val cached = mutableMapOf<String, Bitmap>()
        for (slot in page.slots) {
            val c = customersById[slot.customerId] ?: continue
            val slotKey = "${slot.customerId}_${slot.rotated90}"
            if (cached.containsKey(slotKey)) continue
            val hit = synchronized(SheetPreviewBitmapCache) { SheetPreviewBitmapCache.get(cacheKeyFor(slot, c)) }
            if (hit != null && !hit.isRecycled) {
                cached[slotKey] = hit
            }
        }
        mutableStateOf<Map<String, Bitmap>>(cached)
    }

    LaunchedEffect(renderKey) {
        val missing = page.slots.distinctBy { "${it.customerId}_${it.rotated90}" }.filter { slot ->
            val c = customersById[slot.customerId] ?: return@filter false
            val hit = synchronized(SheetPreviewBitmapCache) { SheetPreviewBitmapCache.get(cacheKeyFor(slot, c)) }
            hit == null || hit.isRecycled
        }
        if (missing.isEmpty()) return@LaunchedEffect

        val built = withContext(Dispatchers.Default) {
            val map = previewBitmaps.toMutableMap()
            for (slot in missing) {
                val key = "${slot.customerId}_${slot.rotated90}"
                val customer = customersById[slot.customerId] ?: continue
                val cKey = cacheKeyFor(slot, customer)
                val logicalW = if (slot.rotated90) slot.photoHeightMm else slot.photoWidthMm
                val logicalH = if (slot.rotated90) slot.photoWidthMm else slot.photoHeightMm
                val aspect = (logicalW / logicalH).coerceIn(0.2, 5.0)
                val targetH = 360
                val targetW = (targetH * aspect).roundToInt().coerceIn(80, 600)
                val src = PhotoEditProcessor.decodeSampledBitmap(customer.imagePath, 900)
                if (src != null) {
                    val edited = PhotoEditProcessor.renderEditedPhoto(src, targetW, targetH, customer.editParams, imagePath = customer.imagePath)
                    src.recycle()
                    val finalBmp = if (slot.rotated90) {
                        val m = android.graphics.Matrix().apply { postRotate(90f) }
                        val rot = Bitmap.createBitmap(edited, 0, 0, edited.width, edited.height, m, true)
                        edited.recycle()
                        rot
                    } else edited
                    synchronized(SheetPreviewBitmapCache) {
                        SheetPreviewBitmapCache.put(cKey, finalBmp)
                    }
                    map[key] = finalBmp
                }
            }
            map
        }
        previewBitmaps = built
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val rulerPx = if (showRuler) 22.dp.toPx() else 0f
        val padPx = 12.dp.toPx()
        val availW = (size.width - rulerPx - padPx * 2f).coerceAtLeast(40f)
        val availH = (size.height - rulerPx - padPx * 2f).coerceAtLeast(40f)

        val scale = min(
            availW / page.pageWidthMm.toFloat(),
            availH / page.pageHeightMm.toFloat()
        )
        val sheetW = page.pageWidthMm.toFloat() * scale
        val sheetH = page.pageHeightMm.toFloat() * scale
        val sheetLeft = rulerPx + padPx + (availW - sheetW) / 2f
        val sheetTop = rulerPx + padPx + (availH - sheetH) / 2f

        // Drop shadow for realistic paper sheet feel
        drawRect(
            color = Color(0x33000000),
            topLeft = Offset(sheetLeft + 4.dp.toPx(), sheetTop + 5.dp.toPx()),
            size = Size(sheetW, sheetH)
        )
        // Glossy white photo paper
        drawRect(
            color = Color.White,
            topLeft = Offset(sheetLeft, sheetTop),
            size = Size(sheetW, sheetH)
        )

        // Subtle margin boundary dashed guide
        if (showMarginGuides) {
            val mLeft = sheetLeft + config.margins.leftMm.toFloat() * scale
            val mTop = sheetTop + config.margins.topMm.toFloat() * scale
            val mW = (page.pageWidthMm - config.margins.leftMm - config.margins.rightMm).toFloat() * scale
            val mH = (page.pageHeightMm - config.margins.topMm - config.margins.bottomMm).toFloat() * scale
            drawRect(
                color = Color(0x440061A4),
                topLeft = Offset(mLeft, mTop),
                size = Size(mW.coerceAtLeast(0f), mH.coerceAtLeast(0f)),
                style = Stroke(width = 1.dp.toPx())
            )
        }

        val border = config.border
        val guides = config.cuttingGuides

        for (slot in page.slots) {
            val outerL = sheetLeft + slot.outerXMm.toFloat() * scale
            val outerT = sheetTop + slot.outerYMm.toFloat() * scale
            val outerW = slot.outerWidthMm.toFloat() * scale
            val outerH = slot.outerHeightMm.toFloat() * scale

            val photoL = sheetLeft + slot.photoXMm.toFloat() * scale
            val photoT = sheetTop + slot.photoYMm.toFloat() * scale
            val photoW = slot.photoWidthMm.toFloat() * scale
            val photoH = slot.photoHeightMm.toFloat() * scale

            val cornerPx = if (border.enabled && border.roundedCorners) {
                (border.cornerRadiusMm.toFloat() * scale)
            } else 0f

            // Outside border fill
            if (border.enabled && border.mode == BorderMode.OUTSIDE && border.thicknessMm > 0.0) {
                if (cornerPx > 0f) {
                    drawRoundRect(
                        color = Color(border.colorArgb),
                        topLeft = Offset(outerL, outerT),
                        size = Size(outerW, outerH),
                        cornerRadius = CornerRadius(cornerPx, cornerPx)
                    )
                } else {
                    drawRect(
                        color = Color(border.colorArgb),
                        topLeft = Offset(outerL, outerT),
                        size = Size(outerW, outerH)
                    )
                }
            }

            // Photo image
            val bmp = previewBitmaps["${slot.customerId}_${slot.rotated90}"]
            if (bmp != null && !bmp.isRecycled) {
                val drawImageBlock = {
                    drawImage(
                        image = bmp.asImageBitmap(),
                        dstOffset = IntOffset(photoL.roundToInt(), photoT.roundToInt()),
                        dstSize = IntSize(photoW.roundToInt().coerceAtLeast(1), photoH.roundToInt().coerceAtLeast(1))
                    )
                }
                if (cornerPx > 0f) {
                    val path = Path().apply {
                        addRoundRect(
                            androidx.compose.ui.geometry.RoundRect(
                                left = photoL,
                                top = photoT,
                                right = photoL + photoW,
                                bottom = photoT + photoH,
                                cornerRadius = CornerRadius(cornerPx, cornerPx)
                            )
                        )
                    }
                    clipPath(path) { drawImageBlock() }
                } else {
                    clipRect(photoL, photoT, photoL + photoW, photoT + photoH) { drawImageBlock() }
                }
            } else {
                drawRect(
                    color = Color(0xFFE2E8F0),
                    topLeft = Offset(photoL, photoT),
                    size = Size(photoW, photoH)
                )
            }

            // Inside border stroke
            if (border.enabled && border.mode == BorderMode.INSIDE && border.thicknessMm > 0.0) {
                val strokePx = (border.thicknessMm.toFloat() * scale).coerceAtLeast(1f)
                val half = strokePx / 2f
                if (cornerPx > 0f) {
                    drawRoundRect(
                        color = Color(border.colorArgb),
                        topLeft = Offset(photoL + half, photoT + half),
                        size = Size((photoW - strokePx).coerceAtLeast(1f), (photoH - strokePx).coerceAtLeast(1f)),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                        style = Stroke(width = strokePx)
                    )
                } else {
                    drawRect(
                        color = Color(border.colorArgb),
                        topLeft = Offset(photoL + half, photoT + half),
                        size = Size((photoW - strokePx).coerceAtLeast(1f), (photoH - strokePx).coerceAtLeast(1f)),
                        style = Stroke(width = strokePx)
                    )
                }
            }
        }

        // Cutting Guides (Original, Center-Gap, or Exact-Size Trim) matching exact export geometry
        if (guides.enabled) {
            val guidePlan = CuttingGuideGeometry.computeForPage(page, config)
            val strokeW = (guides.strokeWidthMm.toFloat() * scale).coerceAtLeast(1f)
            val gColor = Color(guides.colorArgb)
            val effect = when (guides.lineStyle) {
                CuttingLineStyle.SOLID -> null
                CuttingLineStyle.DASHED -> PathEffect.dashPathEffect(
                    floatArrayOf(2.2f * scale, 1.4f * scale),
                    0f
                )
                CuttingLineStyle.DOTTED -> PathEffect.dashPathEffect(
                    floatArrayOf(strokeW.coerceAtLeast(1.5f), 1.2f * scale),
                    0f
                )
            }
            for (seg in guidePlan.segments) {
                drawLine(
                    color = gColor,
                    start = Offset(
                        sheetLeft + seg.x1Mm.toFloat() * scale,
                        sheetTop + seg.y1Mm.toFloat() * scale
                    ),
                    end = Offset(
                        sheetLeft + seg.x2Mm.toFloat() * scale,
                        sheetTop + seg.y2Mm.toFloat() * scale
                    ),
                    strokeWidth = strokeW,
                    pathEffect = effect
                )
            }
        }

        // Physical Measurement Ruler (mm or 0.5-inch ticks along top & left edges)
        if (showRuler) {
            val tickColor = Color(0xFF94A3B8)
            val stepMm = if (config.displayUnit == PhysicalUnit.IN) 12.7 else 10.0
            var xMm = 0.0
            var idx = 0
            while (xMm <= page.pageWidthMm + 0.01) {
                val xPx = sheetLeft + xMm.toFloat() * scale
                val tickH = if (idx % 2 == 0) 11.dp.toPx() else 6.dp.toPx()
                drawLine(
                    color = tickColor,
                    start = Offset(xPx, sheetTop - 4.dp.toPx()),
                    end = Offset(xPx, sheetTop - 4.dp.toPx() - tickH),
                    strokeWidth = 1.dp.toPx()
                )
                xMm += stepMm
                idx++
            }
            var yMm = 0.0
            idx = 0
            while (yMm <= page.pageHeightMm + 0.01) {
                val yPx = sheetTop + yMm.toFloat() * scale
                val tickW = if (idx % 2 == 0) 11.dp.toPx() else 6.dp.toPx()
                drawLine(
                    color = tickColor,
                    start = Offset(sheetLeft - 4.dp.toPx(), yPx),
                    end = Offset(sheetLeft - 4.dp.toPx() - tickW, yPx),
                    strokeWidth = 1.dp.toPx()
                )
                yMm += stepMm
                idx++
            }
        }
    }
}
