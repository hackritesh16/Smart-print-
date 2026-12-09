package com.example.core.layout

import com.example.core.model.BorderMode
import com.example.core.model.CustomerPhotoItem
import com.example.core.model.PageOrientation
import com.example.core.model.PrintSheetConfig
import kotlin.math.floor
import kotlin.math.max

/**
 * Exact physical placement of one photo slot in millimetres on a page.
 * outerX/Y/W/H represent total occupied slot including OUTSIDE border (if enabled).
 * photoX/Y/W/H represent the exact physical photo dimensions requested by the user.
 */
data class PlacedPhotoSlot(
    val customerId: String,
    val customerLabel: String,
    val imagePath: String,
    val outerXMm: Double,
    val outerYMm: Double,
    val outerWidthMm: Double,
    val outerHeightMm: Double,
    val photoXMm: Double,
    val photoYMm: Double,
    val photoWidthMm: Double,
    val photoHeightMm: Double,
    val rotated90: Boolean
)

data class LayoutPage(
    val pageIndex: Int,
    val pageWidthMm: Double,
    val pageHeightMm: Double,
    val slots: List<PlacedPhotoSlot>
)

data class OrientationRecommendation(
    val recommended: PageOrientation,
    val portraitCapacityPerSheet: Int,
    val landscapeCapacityPerSheet: Int,
    val reason: String
)

data class SheetLayoutResult(
    val isValid: Boolean,
    val errorMessage: String? = null,
    val warnings: List<String> = emptyList(),
    val pageWidthMm: Double = 0.0,
    val pageHeightMm: Double = 0.0,
    val printableWidthMm: Double = 0.0,
    val printableHeightMm: Double = 0.0,
    val pages: List<LayoutPage> = emptyList(),
    val copiesPerSheet: Int = 0,
    val totalCopiesPlaced: Int = 0,
    val totalPages: Int = 0,
    val remainingUnusedSlots: Int = 0,
    val rotatedForEfficiency: Boolean = false,
    val paperUtilizationPercent: Int = 0,
    val orientationRecommendation: OrientationRecommendation? = null
)

object PrintLayoutEngine {

    private const val EPS = 1e-6

    data class OccupiedDimensions(
        val photoW: Double,
        val photoH: Double,
        val outerW: Double,
        val outerH: Double,
        val outsideBorderInset: Double
    )

    fun resolveOccupiedDimensions(
        photoWidthMm: Double,
        photoHeightMm: Double,
        config: PrintSheetConfig
    ): OccupiedDimensions {
        val border = config.border
        val extra = if (border.enabled && border.mode == BorderMode.OUTSIDE) {
            border.thicknessMm
        } else {
            0.0
        }
        return OccupiedDimensions(
            photoW = photoWidthMm,
            photoH = photoHeightMm,
            outerW = photoWidthMm + 2.0 * extra,
            outerH = photoHeightMm + 2.0 * extra,
            outsideBorderInset = extra
        )
    }

    fun calculateLayout(
        config: PrintSheetConfig,
        customers: List<CustomerPhotoItem>
    ): SheetLayoutResult {
        // 1. Basic config validation
        if (config.paperWidthMm <= 10.0 || config.paperHeightMm <= 10.0 ||
            config.paperWidthMm > 2000.0 || config.paperHeightMm > 2000.0
        ) {
            return SheetLayoutResult(
                isValid = false,
                errorMessage = "Paper size must be between 10 mm and 2000 mm."
            )
        }
        if (config.photoWidthMm <= 5.0 || config.photoHeightMm <= 5.0 ||
            config.photoWidthMm > 500.0 || config.photoHeightMm > 500.0
        ) {
            return SheetLayoutResult(
                isValid = false,
                errorMessage = "Photo dimensions must be between 5 mm and 500 mm."
            )
        }
        val margins = config.margins
        if (margins.topMm < 0.0 || margins.bottomMm < 0.0 ||
            margins.leftMm < 0.0 || margins.rightMm < 0.0
        ) {
            return SheetLayoutResult(
                isValid = false,
                errorMessage = "Page margins cannot be negative."
            )
        }
        val spacing = config.spacing
        if (spacing.horizontalGapMm < 0.0 || spacing.verticalGapMm < 0.0) {
            return SheetLayoutResult(
                isValid = false,
                errorMessage = "Photo spacing gaps cannot be negative."
            )
        }
        if (config.border.enabled && config.border.thicknessMm < 0.0) {
            return SheetLayoutResult(
                isValid = false,
                errorMessage = "Border thickness cannot be negative."
            )
        }

        val pageW = config.effectivePaperWidthMm
        val pageH = config.effectivePaperHeightMm
        val printableW = pageW - margins.leftMm - margins.rightMm
        val printableH = pageH - margins.topMm - margins.bottomMm

        if (printableW <= 1.0 || printableH <= 1.0) {
            return SheetLayoutResult(
                isValid = false,
                errorMessage = "Margins exceed the selected paper dimensions. Reduce margins or choose a larger paper size."
            )
        }

        val warnings = mutableListOf<String>()
        if (margins.hasZeroMargin) {
            warnings.add("0 mm margin active: most desktop inkjet printers (including Brother DCP-T730DW on non-borderless paper) require 3–5 mm physical margins or may crop edges in borderless mode.")
        }

        // Validate every customer item's dimensions
        val activeCustomers = customers.filter { it.copies > 0 }
        val effectiveItems = if (activeCustomers.isEmpty()) {
            // Calculate theoretical capacity for preview/setup even before photo import
            emptyList()
        } else {
            activeCustomers
        }

        // Check global photo size validity
        val globalOccupied = resolveOccupiedDimensions(config.photoWidthMm, config.photoHeightMm, config)
        if (config.border.enabled && config.border.mode == BorderMode.INSIDE) {
            val maxInside = minOf(config.photoWidthMm, config.photoHeightMm) / 2.5
            if (config.border.thicknessMm > maxInside) {
                return SheetLayoutResult(
                    isValid = false,
                    errorMessage = "Inside border thickness (${config.border.thicknessMm} mm) is too large for the selected photo size."
                )
            }
        }

        // Validate all custom customer sizes
        for (c in effectiveItems) {
            val cw = if (c.useCustomSize) c.customWidthMm else config.photoWidthMm
            val ch = if (c.useCustomSize) c.customHeightMm else config.photoHeightMm
            if (cw <= 5.0 || ch <= 5.0 || cw > 500.0 || ch > 500.0) {
                return SheetLayoutResult(
                    isValid = false,
                    errorMessage = "${c.label} has invalid photo dimensions (${cw} × ${ch} mm)."
                )
            }
            if (config.border.enabled && config.border.mode == BorderMode.INSIDE) {
                if (config.border.thicknessMm > minOf(cw, ch) / 2.5) {
                    return SheetLayoutResult(
                        isValid = false,
                        errorMessage = "Inside border is too thick for ${c.label}'s photo size."
                    )
                }
            }
            val occ = resolveOccupiedDimensions(cw, ch, config)
            val fitsNormal = occ.outerW <= printableW + EPS && occ.outerH <= printableH + EPS
            val fitsRotated = config.allowSpaceSavingRotation &&
                occ.outerH <= printableW + EPS && occ.outerW <= printableH + EPS
            if (!fitsNormal && !fitsRotated) {
                return SheetLayoutResult(
                    isValid = false,
                    errorMessage = "${c.label} photo (${String.format("%.1f", occ.outerW)} × ${String.format("%.1f", occ.outerH)} mm with border) exceeds the printable area (${String.format("%.1f", printableW)} × ${String.format("%.1f", printableH)} mm). Reduce margins/border or select a larger paper size."
                )
            }
        }

        // Compute orientation recommendation based on primary photo dimensions
        val primaryW = effectiveItems.firstOrNull()?.let {
            if (it.useCustomSize) it.customWidthMm else config.photoWidthMm
        } ?: config.photoWidthMm
        val primaryH = effectiveItems.firstOrNull()?.let {
            if (it.useCustomSize) it.customHeightMm else config.photoHeightMm
        } ?: config.photoHeightMm

        val recommendation = computeOrientationRecommendation(
            config = config,
            photoW = primaryW,
            photoH = primaryH
        )

        // Check if all customers use uniform size
        val uniformSize = effectiveItems.isEmpty() || effectiveItems.all { item ->
            val w = if (item.useCustomSize) item.customWidthMm else config.photoWidthMm
            val h = if (item.useCustomSize) item.customHeightMm else config.photoHeightMm
            kotlin.math.abs(w - primaryW) < 0.01 && kotlin.math.abs(h - primaryH) < 0.01
        }

        if (effectiveItems.isEmpty()) {
            // Compute theoretical grid capacity for global photo size
            val grid = bestGridForPrintableArea(
                printableW = printableW,
                printableH = printableH,
                occupied = globalOccupied,
                hGapMm = if (spacing.autoSpacing) 0.0 else spacing.horizontalGapMm,
                vGapMm = if (spacing.autoSpacing) 0.0 else spacing.verticalGapMm,
                allowRotation = config.allowSpaceSavingRotation
            )
            if (grid.capacity == 0) {
                return SheetLayoutResult(
                    isValid = false,
                    errorMessage = "Photo size (${String.format("%.1f", globalOccupied.outerW)} × ${String.format("%.1f", globalOccupied.outerH)} mm) does not fit inside printable area (${String.format("%.1f", printableW)} × ${String.format("%.1f", printableH)} mm).",
                    pageWidthMm = pageW,
                    pageHeightMm = pageH,
                    printableWidthMm = printableW,
                    printableHeightMm = printableH,
                    orientationRecommendation = recommendation
                )
            }
            return SheetLayoutResult(
                isValid = true,
                warnings = warnings,
                pageWidthMm = pageW,
                pageHeightMm = pageH,
                printableWidthMm = printableW,
                printableHeightMm = printableH,
                pages = emptyList(),
                copiesPerSheet = grid.capacity,
                totalCopiesPlaced = 0,
                totalPages = 0,
                remainingUnusedSlots = grid.capacity,
                rotatedForEfficiency = grid.rotated,
                paperUtilizationPercent = 0,
                orientationRecommendation = recommendation
            )
        }

        return if (uniformSize) {
            packUniformGrid(
                config = config,
                customers = effectiveItems,
                photoW = primaryW,
                photoH = primaryH,
                pageW = pageW,
                pageH = pageH,
                printableW = printableW,
                printableH = printableH,
                warnings = warnings,
                recommendation = recommendation
            )
        } else {
            packMixedCustomersShelf(
                config = config,
                customers = effectiveItems,
                pageW = pageW,
                pageH = pageH,
                printableW = printableW,
                printableH = printableH,
                warnings = warnings,
                recommendation = recommendation
            )
        }
    }

    private data class GridCandidate(
        val cols: Int,
        val rows: Int,
        val rotated: Boolean,
        val slotOuterW: Double,
        val slotOuterH: Double,
        val slotPhotoW: Double,
        val slotPhotoH: Double,
        val borderInset: Double
    ) {
        val capacity: Int get() = cols * rows
    }

    private fun bestGridForPrintableArea(
        printableW: Double,
        printableH: Double,
        occupied: OccupiedDimensions,
        hGapMm: Double,
        vGapMm: Double,
        allowRotation: Boolean
    ): GridCandidate {
        val normalCols = fitCount(printableW, occupied.outerW, hGapMm)
        val normalRows = fitCount(printableH, occupied.outerH, vGapMm)
        val normal = GridCandidate(
            cols = normalCols,
            rows = normalRows,
            rotated = false,
            slotOuterW = occupied.outerW,
            slotOuterH = occupied.outerH,
            slotPhotoW = occupied.photoW,
            slotPhotoH = occupied.photoH,
            borderInset = occupied.outsideBorderInset
        )

        if (!allowRotation || kotlin.math.abs(occupied.outerW - occupied.outerH) < 0.01) {
            return normal
        }

        val rotCols = fitCount(printableW, occupied.outerH, hGapMm)
        val rotRows = fitCount(printableH, occupied.outerW, vGapMm)
        val rotated = GridCandidate(
            cols = rotCols,
            rows = rotRows,
            rotated = true,
            slotOuterW = occupied.outerH,
            slotOuterH = occupied.outerW,
            slotPhotoW = occupied.photoH,
            slotPhotoH = occupied.photoW,
            borderInset = occupied.outsideBorderInset
        )

        return if (rotated.capacity > normal.capacity) rotated else normal
    }

    private fun fitCount(availableMm: Double, itemMm: Double, gapMm: Double): Int {
        if (itemMm <= 0.0 || availableMm + EPS < itemMm) return 0
        return floor((availableMm + gapMm + EPS) / (itemMm + gapMm)).toInt().coerceAtLeast(0)
    }

    private fun computeOrientationRecommendation(
        config: PrintSheetConfig,
        photoW: Double,
        photoH: Double
    ): OrientationRecommendation {
        val shortSide = minOf(config.paperWidthMm, config.paperHeightMm)
        val longSide = maxOf(config.paperWidthMm, config.paperHeightMm)
        val occ = resolveOccupiedDimensions(photoW, photoH, config)
        val hGap = if (config.spacing.autoSpacing) 0.0 else config.spacing.horizontalGapMm
        val vGap = if (config.spacing.autoSpacing) 0.0 else config.spacing.verticalGapMm

        val portraitPrintW = shortSide - config.margins.leftMm - config.margins.rightMm
        val portraitPrintH = longSide - config.margins.topMm - config.margins.bottomMm
        val portraitCap = if (portraitPrintW > 0 && portraitPrintH > 0) {
            bestGridForPrintableArea(
                portraitPrintW, portraitPrintH, occ, hGap, vGap, config.allowSpaceSavingRotation
            ).capacity
        } else 0

        val landscapePrintW = longSide - config.margins.leftMm - config.margins.rightMm
        val landscapePrintH = shortSide - config.margins.topMm - config.margins.bottomMm
        val landscapeCap = if (landscapePrintW > 0 && landscapePrintH > 0) {
            bestGridForPrintableArea(
                landscapePrintW, landscapePrintH, occ, hGap, vGap, config.allowSpaceSavingRotation
            ).capacity
        } else 0

        val recommended = when {
            landscapeCap > portraitCap -> PageOrientation.LANDSCAPE
            portraitCap > landscapeCap -> PageOrientation.PORTRAIT
            else -> config.orientation
        }

        val reason = when {
            landscapeCap > portraitCap ->
                "Landscape fits $landscapeCap photos/sheet vs $portraitCap in Portrait"
            portraitCap > landscapeCap ->
                "Portrait fits $portraitCap photos/sheet vs $landscapeCap in Landscape"
            else ->
                "Both orientations fit $portraitCap photos/sheet"
        }

        return OrientationRecommendation(
            recommended = recommended,
            portraitCapacityPerSheet = portraitCap,
            landscapeCapacityPerSheet = landscapeCap,
            reason = reason
        )
    }

    private fun packUniformGrid(
        config: PrintSheetConfig,
        customers: List<CustomerPhotoItem>,
        photoW: Double,
        photoH: Double,
        pageW: Double,
        pageH: Double,
        printableW: Double,
        printableH: Double,
        warnings: List<String>,
        recommendation: OrientationRecommendation
    ): SheetLayoutResult {
        val occ = resolveOccupiedDimensions(photoW, photoH, config)
        val minGapH = if (config.spacing.autoSpacing) 0.0 else config.spacing.horizontalGapMm
        val minGapV = if (config.spacing.autoSpacing) 0.0 else config.spacing.verticalGapMm

        val grid = bestGridForPrintableArea(
            printableW = printableW,
            printableH = printableH,
            occupied = occ,
            hGapMm = minGapH,
            vGapMm = minGapV,
            allowRotation = config.allowSpaceSavingRotation
        )

        if (grid.capacity <= 0) {
            return SheetLayoutResult(
                isValid = false,
                errorMessage = "Photo does not fit inside printable paper area.",
                pageWidthMm = pageW,
                pageHeightMm = pageH,
                printableWidthMm = printableW,
                printableHeightMm = printableH,
                orientationRecommendation = recommendation
            )
        }

        // Exact gaps & centered grid origin inside printable area (avoids cumulative rounding errors)
        val effectiveGapH = if (config.spacing.autoSpacing) {
            if (grid.cols > 1) {
                val extraW = max(0.0, printableW - grid.cols * grid.slotOuterW)
                extraW / (grid.cols + 1)
            } else 0.0
        } else {
            config.spacing.horizontalGapMm
        }

        val effectiveGapV = if (config.spacing.autoSpacing) {
            if (grid.rows > 1) {
                val extraH = max(0.0, printableH - grid.rows * grid.slotOuterH)
                extraH / (grid.rows + 1)
            } else 0.0
        } else {
            config.spacing.verticalGapMm
        }

        val totalGridW = grid.cols * grid.slotOuterW + max(0, grid.cols - 1) * effectiveGapH
        val totalGridH = grid.rows * grid.slotOuterH + max(0, grid.rows - 1) * effectiveGapV

        val originX = config.margins.leftMm + max(0.0, (printableW - totalGridW) / 2.0)
        val originY = config.margins.topMm + max(0.0, (printableH - totalGridH) / 2.0)

        // Expand customer copy queue
        val queue = ArrayList<CustomerPhotoItem>()
        for (c in customers) {
            repeat(c.copies.coerceIn(0, 100)) { queue.add(c) }
        }

        val pages = mutableListOf<LayoutPage>()
        var idx = 0
        var pageIndex = 0

        while (idx < queue.size) {
            val slots = mutableListOf<PlacedPhotoSlot>()
            for (r in 0 until grid.rows) {
                for (c in 0 until grid.cols) {
                    if (idx >= queue.size) break
                    val item = queue[idx++]
                    // Compute coordinates directly from grid indices (no cumulative addition drift!)
                    val outerX = originX + c * (grid.slotOuterW + effectiveGapH)
                    val outerY = originY + r * (grid.slotOuterH + effectiveGapV)

                    slots.add(
                        PlacedPhotoSlot(
                            customerId = item.id,
                            customerLabel = item.label,
                            imagePath = item.imagePath,
                            outerXMm = outerX,
                            outerYMm = outerY,
                            outerWidthMm = grid.slotOuterW,
                            outerHeightMm = grid.slotOuterH,
                            photoXMm = outerX + grid.borderInset,
                            photoYMm = outerY + grid.borderInset,
                            photoWidthMm = grid.slotPhotoW,
                            photoHeightMm = grid.slotPhotoH,
                            rotated90 = grid.rotated
                        )
                    )
                }
            }
            pages.add(
                LayoutPage(
                    pageIndex = pageIndex++,
                    pageWidthMm = pageW,
                    pageHeightMm = pageH,
                    slots = slots
                )
            )
        }

        val lastPageUsed = pages.lastOrNull()?.slots?.size ?: 0
        val remainingUnused = if (pages.isEmpty()) grid.capacity else (grid.capacity - lastPageUsed)
        val totalUsedArea = pages.sumOf { p -> p.slots.sumOf { it.outerWidthMm * it.outerHeightMm } }
        val totalPaperArea = pages.size * pageW * pageH
        val utilization = if (totalPaperArea > 0.0) {
            ((totalUsedArea / totalPaperArea) * 100.0).toInt().coerceIn(0, 100)
        } else 0

        return SheetLayoutResult(
            isValid = true,
            warnings = warnings,
            pageWidthMm = pageW,
            pageHeightMm = pageH,
            printableWidthMm = printableW,
            printableHeightMm = printableH,
            pages = pages,
            copiesPerSheet = grid.capacity,
            totalCopiesPlaced = queue.size,
            totalPages = pages.size,
            remainingUnusedSlots = remainingUnused,
            rotatedForEfficiency = grid.rotated,
            paperUtilizationPercent = utilization,
            orientationRecommendation = recommendation
        )
    }

    /**
     * Multi-customer mixed-size shelf packing engine.
     * Places items of varying dimensions strictly inside printable bounds without distortion or overlap.
     */
    private fun packMixedCustomersShelf(
        config: PrintSheetConfig,
        customers: List<CustomerPhotoItem>,
        pageW: Double,
        pageH: Double,
        printableW: Double,
        printableH: Double,
        warnings: List<String>,
        recommendation: OrientationRecommendation
    ): SheetLayoutResult {
        val hGap = if (config.spacing.autoSpacing) 2.0 else config.spacing.horizontalGapMm
        val vGap = if (config.spacing.autoSpacing) 2.0 else config.spacing.verticalGapMm

        data class PackingItem(
            val customer: CustomerPhotoItem,
            val outerW: Double,
            val outerH: Double,
            val photoW: Double,
            val photoH: Double,
            val borderInset: Double,
            val rotated: Boolean
        )

        val items = mutableListOf<PackingItem>()
        for (c in customers) {
            val pw = if (c.useCustomSize) c.customWidthMm else config.photoWidthMm
            val ph = if (c.useCustomSize) c.customHeightMm else config.photoHeightMm
            val occ = resolveOccupiedDimensions(pw, ph, config)
            val fitsNormal = occ.outerW <= printableW + EPS && occ.outerH <= printableH + EPS
            val useRot = !fitsNormal && config.allowSpaceSavingRotation &&
                occ.outerH <= printableW + EPS && occ.outerW <= printableH + EPS

            val item = PackingItem(
                customer = c,
                outerW = if (useRot) occ.outerH else occ.outerW,
                outerH = if (useRot) occ.outerW else occ.outerH,
                photoW = if (useRot) occ.photoH else occ.photoW,
                photoH = if (useRot) occ.photoW else occ.photoH,
                borderInset = occ.outsideBorderInset,
                rotated = useRot
            )
            repeat(c.copies.coerceIn(0, 100)) { items.add(item) }
        }

        // Sort tallest shelf height first to minimize paper waste across mixed sizes
        items.sortWith(compareByDescending<PackingItem> { it.outerH }.thenByDescending { it.outerW })

        val pages = mutableListOf<LayoutPage>()
        var currentSlots = mutableListOf<PlacedPhotoSlot>()
        var cursorX = config.margins.leftMm
        var cursorY = config.margins.topMm
        var shelfHeight = 0.0
        val maxX = config.margins.leftMm + printableW + EPS
        val maxY = config.margins.topMm + printableH + EPS

        for (item in items) {
            // Need new shelf on current page?
            if (cursorX + item.outerW > maxX && currentSlots.isNotEmpty() && cursorX > config.margins.leftMm + EPS) {
                cursorX = config.margins.leftMm
                cursorY += shelfHeight + vGap
                shelfHeight = 0.0
            }

            // Need new page?
            if (cursorY + item.outerH > maxY && currentSlots.isNotEmpty()) {
                pages.add(
                    LayoutPage(
                        pageIndex = pages.size,
                        pageWidthMm = pageW,
                        pageHeightMm = pageH,
                        slots = currentSlots
                    )
                )
                currentSlots = mutableListOf()
                cursorX = config.margins.leftMm
                cursorY = config.margins.topMm
                shelfHeight = 0.0
            }

            currentSlots.add(
                PlacedPhotoSlot(
                    customerId = item.customer.id,
                    customerLabel = item.customer.label,
                    imagePath = item.customer.imagePath,
                    outerXMm = cursorX,
                    outerYMm = cursorY,
                    outerWidthMm = item.outerW,
                    outerHeightMm = item.outerH,
                    photoXMm = cursorX + item.borderInset,
                    photoYMm = cursorY + item.borderInset,
                    photoWidthMm = item.photoW,
                    photoHeightMm = item.photoH,
                    rotated90 = item.rotated
                )
            )
            cursorX += item.outerW + hGap
            shelfHeight = max(shelfHeight, item.outerH)
        }

        if (currentSlots.isNotEmpty()) {
            pages.add(
                LayoutPage(
                    pageIndex = pages.size,
                    pageWidthMm = pageW,
                    pageHeightMm = pageH,
                    slots = currentSlots
                )
            )
        }

        val avgPerPage = if (pages.isNotEmpty()) pages.first().slots.size else 0
        val totalUsedArea = pages.sumOf { p -> p.slots.sumOf { it.outerWidthMm * it.outerHeightMm } }
        val totalPaperArea = pages.size * pageW * pageH
        val utilization = if (totalPaperArea > 0.0) {
            ((totalUsedArea / totalPaperArea) * 100.0).toInt().coerceIn(0, 100)
        } else 0

        // Estimate remaining slots on last page using smallest photo size
        val minW = items.minOfOrNull { it.outerW } ?: config.photoWidthMm
        val minH = items.minOfOrNull { it.outerH } ?: config.photoHeightMm
        val remainingRowSlots = if (cursorX + minW <= maxX) {
            fitCount(maxX - cursorX, minW, hGap)
        } else 0
        val remainingHeight = max(0.0, maxY - (cursorY + shelfHeight + vGap))
        val remainingBelowSlots = fitCount(printableW, minW, hGap) * fitCount(remainingHeight, minH, vGap)

        return SheetLayoutResult(
            isValid = true,
            warnings = warnings,
            pageWidthMm = pageW,
            pageHeightMm = pageH,
            printableWidthMm = printableW,
            printableHeightMm = printableH,
            pages = pages,
            copiesPerSheet = avgPerPage,
            totalCopiesPlaced = items.size,
            totalPages = pages.size,
            remainingUnusedSlots = remainingRowSlots + remainingBelowSlots,
            rotatedForEfficiency = items.any { it.rotated },
            paperUtilizationPercent = utilization,
            orientationRecommendation = recommendation
        )
    }
}
