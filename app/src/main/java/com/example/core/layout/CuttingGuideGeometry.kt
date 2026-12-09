package com.example.core.layout

import com.example.core.model.CuttingGuideMode
import com.example.core.model.CuttingGuideSettings
import com.example.core.model.PrintSheetConfig
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Exact millimeter line segment for cutting guides, shared identically between
 * Live Preview Canvas and PDF / 300 DPI JPG / 300 DPI PNG / Android Printing.
 */
data class CuttingLineSegment(
    val x1Mm: Double,
    val y1Mm: Double,
    val x2Mm: Double,
    val y2Mm: Double
)

data class CuttingGuidePlan(
    val segments: List<CuttingLineSegment>,
    val warnings: List<String> = emptyList(),
    val infoNotes: List<String> = emptyList()
)

object CuttingGuideGeometry {

    private const val EPS = 1e-4

    fun computeForPage(
        page: LayoutPage,
        config: PrintSheetConfig
    ): CuttingGuidePlan {
        val guides = config.cuttingGuides
        if (!guides.enabled || page.slots.isEmpty()) {
            return CuttingGuidePlan(emptyList())
        }
        return when (guides.mode) {
            CuttingGuideMode.ORIGINAL -> computeOriginalCornerMarks(page, guides)
            CuttingGuideMode.CENTER_GAP -> computeCenterGapLines(page, config)
            CuttingGuideMode.EXACT_SIZE -> computeExactSizeTrimMarks(page, config)
        }
    }

    /**
     * MODE 1 — Original Cutting Guides (preserves original corner-style marks around outer slot rects).
     */
    private fun computeOriginalCornerMarks(
        page: LayoutPage,
        guides: CuttingGuideSettings
    ): CuttingGuidePlan {
        val segments = mutableListOf<CuttingLineSegment>()
        val markLen = guides.markLengthMm.coerceIn(0.8, 8.0)
        val offset = 0.35

        for (slot in page.slots) {
            val l = slot.outerXMm
            val t = slot.outerYMm
            val r = slot.outerXMm + slot.outerWidthMm
            val b = slot.outerYMm + slot.outerHeightMm

            // Top-left
            segments.add(CuttingLineSegment(l - offset - markLen, t, l - offset, t))
            segments.add(CuttingLineSegment(l, t - offset - markLen, l, t - offset))
            // Top-right
            segments.add(CuttingLineSegment(r + offset, t, r + offset + markLen, t))
            segments.add(CuttingLineSegment(r, t - offset - markLen, r, t - offset))
            // Bottom-left
            segments.add(CuttingLineSegment(l - offset - markLen, b, l - offset, b))
            segments.add(CuttingLineSegment(l, b + offset, l, b + offset + markLen))
            // Bottom-right
            segments.add(CuttingLineSegment(r + offset, b, r + offset + markLen, b))
            segments.add(CuttingLineSegment(r, b + offset, r, b + offset + markLen))
        }
        return CuttingGuidePlan(segments = segments)
    }

    /**
     * MODE 2 — Center-Gap Cutting.
     * Computes exact midpoints of every horizontal and vertical white gap between adjacent slots
     * using real layout millimeter coordinates. Never overlaps any photo slot.
     */
    private fun computeCenterGapLines(
        page: LayoutPage,
        config: PrintSheetConfig
    ): CuttingGuidePlan {
        val slots = page.slots
        val rawVertical = mutableListOf<CuttingLineSegment>()
        val rawHorizontal = mutableListOf<CuttingLineSegment>()

        var hasAnyGap = false
        val warnings = mutableListOf<String>()
        val infoNotes = mutableListOf(
            "Cutting along gap centers may leave extra white space (half of the gap) around each photo."
        )

        if (slots.size == 1) {
            warnings.add("Center-Gap Cutting requires 2 or more photos on a sheet to form a gap between photos.")
            return CuttingGuidePlan(emptyList(), warnings = warnings, infoNotes = infoNotes)
        }

        // For each slot, find nearest right neighbor (overlapping vertically) & nearest bottom neighbor (overlapping horizontally)
        for (a in slots) {
            val aRight = a.outerXMm + a.outerWidthMm
            val aBottom = a.outerYMm + a.outerHeightMm

            // Nearest right neighbor
            val rightNeighbor = slots
                .filter { b ->
                    b !== a &&
                        b.outerXMm >= aRight - EPS &&
                        min(aBottom, b.outerYMm + b.outerHeightMm) - max(a.outerYMm, b.outerYMm) > 0.5
                }
                .minByOrNull { it.outerXMm - aRight }

            if (rightNeighbor != null) {
                val gapW = rightNeighbor.outerXMm - aRight
                if (gapW > 0.05) {
                    hasAnyGap = true
                    val midX = aRight + gapW / 2.0
                    val yStart = max(config.margins.topMm, min(a.outerYMm, rightNeighbor.outerYMm))
                    val yEnd = min(
                        page.pageHeightMm - config.margins.bottomMm,
                        max(aBottom, rightNeighbor.outerYMm + rightNeighbor.outerHeightMm)
                    )
                    if (yEnd > yStart + 0.1 && !segmentCrossesAnySlotVertical(midX, yStart, yEnd, slots)) {
                        rawVertical.add(CuttingLineSegment(midX, yStart, midX, yEnd))
                    }
                }
            }

            // Nearest bottom neighbor
            val bottomNeighbor = slots
                .filter { b ->
                    b !== a &&
                        b.outerYMm >= aBottom - EPS &&
                        min(aRight, b.outerXMm + b.outerWidthMm) - max(a.outerXMm, b.outerXMm) > 0.5
                }
                .minByOrNull { it.outerYMm - aBottom }

            if (bottomNeighbor != null) {
                val gapH = bottomNeighbor.outerYMm - aBottom
                if (gapH > 0.05) {
                    hasAnyGap = true
                    val midY = aBottom + gapH / 2.0
                    val xStart = max(config.margins.leftMm, min(a.outerXMm, bottomNeighbor.outerXMm))
                    val xEnd = min(
                        page.pageWidthMm - config.margins.rightMm,
                        max(aRight, bottomNeighbor.outerXMm + bottomNeighbor.outerWidthMm)
                    )
                    if (xEnd > xStart + 0.1 && !segmentCrossesAnySlotHorizontal(midY, xStart, xEnd, slots)) {
                        rawHorizontal.add(CuttingLineSegment(xStart, midY, xEnd, midY))
                    }
                }
            }
        }

        if (!hasAnyGap) {
            warnings.add("No white gap available between photos for Center-Gap Cutting. Increase horizontal or vertical spacing above 0 mm.")
            return CuttingGuidePlan(emptyList(), warnings = warnings, infoNotes = infoNotes)
        }

        // Merge collinear adjacent segments along the same X or Y so uniform grids get crisp continuous cut lines
        val mergedVertical = mergeVerticalSegments(rawVertical, slots)
        val mergedHorizontal = mergeHorizontalSegments(rawHorizontal, slots)

        return CuttingGuidePlan(
            segments = mergedVertical + mergedHorizontal,
            warnings = warnings,
            infoNotes = infoNotes
        )
    }

    /**
     * MODE 3 — Exact-Size Trim.
     * Places external non-destructive trim marks aligned strictly to each photo's exact physical
     * boundaries (photoX, photoY, photoW, photoH), correctly handling inside and outside borders
     * and rotated photos without ever drawing over photo content.
     */
    private fun computeExactSizeTrimMarks(
        page: LayoutPage,
        config: PrintSheetConfig
    ): CuttingGuidePlan {
        val slots = page.slots
        val guides = config.cuttingGuides
        val desiredLen = guides.markLengthMm.coerceIn(1.0, 6.0)
        val standoff = 0.35
        val segments = mutableListOf<CuttingLineSegment>()
        val warnings = mutableListOf<String>()

        val minMargin = minOf(
            config.margins.topMm,
            config.margins.bottomMm,
            config.margins.leftMm,
            config.margins.rightMm
        )
        val minGap = if (config.spacing.autoSpacing) {
            2.0
        } else {
            min(config.spacing.horizontalGapMm, config.spacing.verticalGapMm)
        }
        if (minMargin < 1.2 || (slots.size > 1 && minGap < 1.0)) {
            warnings.add("Tight margins or photo spacing (< 1 mm) may limit visible external Exact-Size trim marks.")
        }

        for (slot in slots) {
            // Exact physical photo boundaries (inside outside-border if BorderMode.OUTSIDE)
            val pL = slot.photoXMm
            val pT = slot.photoYMm
            val pR = slot.photoXMm + slot.photoWidthMm
            val pB = slot.photoYMm + slot.photoHeightMm

            // Outer occupied boundaries (trim ticks start OUTSIDE outerRect so never drawn on photo/border)
            val oL = slot.outerXMm
            val oT = slot.outerYMm
            val oR = slot.outerXMm + slot.outerWidthMm
            val oB = slot.outerYMm + slot.outerHeightMm

            // Available clearance in each direction before page edge or nearest neighbor slot
            val clearLeft = availableClearanceLeft(slot, slots)
            val clearRight = availableClearanceRight(slot, slots, page.pageWidthMm)
            val clearTop = availableClearanceTop(slot, slots)
            val clearBottom = availableClearanceBottom(slot, slots, page.pageHeightMm)

            fun addHLeft(y: Double) {
                val start = oL - standoff
                val maxLen = max(0.0, clearLeft - standoff)
                val len = min(desiredLen, maxLen)
                if (len >= 0.4) segments.add(CuttingLineSegment(start - len, y, start, y))
            }
            fun addHRight(y: Double) {
                val start = oR + standoff
                val maxLen = max(0.0, clearRight - standoff)
                val len = min(desiredLen, maxLen)
                if (len >= 0.4) segments.add(CuttingLineSegment(start, y, start + len, y))
            }
            fun addVTop(x: Double) {
                val start = oT - standoff
                val maxLen = max(0.0, clearTop - standoff)
                val len = min(desiredLen, maxLen)
                if (len >= 0.4) segments.add(CuttingLineSegment(x, start - len, x, start))
            }
            fun addVBottom(x: Double) {
                val start = oB + standoff
                val maxLen = max(0.0, clearBottom - standoff)
                val len = min(desiredLen, maxLen)
                if (len >= 0.4) segments.add(CuttingLineSegment(x, start, x, start + len))
            }

            // 8 exact-size boundary trim ticks aligned strictly to (pL, pR, pT, pB)
            addHLeft(pT)
            addHLeft(pB)
            addHRight(pT)
            addHRight(pB)
            addVTop(pL)
            addVTop(pR)
            addVBottom(pL)
            addVBottom(pR)
        }

        if (segments.isEmpty()) {
            warnings.add("Not enough margin or spacing clearance to place external Exact-Size trim marks without touching photos.")
        }

        return CuttingGuidePlan(
            segments = segments,
            warnings = warnings,
            infoNotes = listOf("Trim marks align strictly to the exact physical photo edges (never drawn over photo pixels).")
        )
    }

    private fun availableClearanceLeft(slot: PlacedPhotoSlot, all: List<PlacedPhotoSlot>): Double {
        var best = slot.outerXMm
        for (other in all) {
            if (other === slot) continue
            val yOverlap = min(slot.outerYMm + slot.outerHeightMm, other.outerYMm + other.outerHeightMm) -
                max(slot.outerYMm, other.outerYMm)
            if (yOverlap > -1.0) {
                val gap = slot.outerXMm - (other.outerXMm + other.outerWidthMm)
                if (gap >= -EPS) best = min(best, gap / 2.0)
            }
        }
        return best.coerceAtLeast(0.0)
    }

    private fun availableClearanceRight(slot: PlacedPhotoSlot, all: List<PlacedPhotoSlot>, pageW: Double): Double {
        val rightEdge = slot.outerXMm + slot.outerWidthMm
        var best = pageW - rightEdge
        for (other in all) {
            if (other === slot) continue
            val yOverlap = min(slot.outerYMm + slot.outerHeightMm, other.outerYMm + other.outerHeightMm) -
                max(slot.outerYMm, other.outerYMm)
            if (yOverlap > -1.0) {
                val gap = other.outerXMm - rightEdge
                if (gap >= -EPS) best = min(best, gap / 2.0)
            }
        }
        return best.coerceAtLeast(0.0)
    }

    private fun availableClearanceTop(slot: PlacedPhotoSlot, all: List<PlacedPhotoSlot>): Double {
        var best = slot.outerYMm
        for (other in all) {
            if (other === slot) continue
            val xOverlap = min(slot.outerXMm + slot.outerWidthMm, other.outerXMm + other.outerWidthMm) -
                max(slot.outerXMm, other.outerXMm)
            if (xOverlap > -1.0) {
                val gap = slot.outerYMm - (other.outerYMm + other.outerHeightMm)
                if (gap >= -EPS) best = min(best, gap / 2.0)
            }
        }
        return best.coerceAtLeast(0.0)
    }

    private fun availableClearanceBottom(slot: PlacedPhotoSlot, all: List<PlacedPhotoSlot>, pageH: Double): Double {
        val bottomEdge = slot.outerYMm + slot.outerHeightMm
        var best = pageH - bottomEdge
        for (other in all) {
            if (other === slot) continue
            val xOverlap = min(slot.outerXMm + slot.outerWidthMm, other.outerXMm + other.outerWidthMm) -
                max(slot.outerXMm, other.outerXMm)
            if (xOverlap > -1.0) {
                val gap = other.outerYMm - bottomEdge
                if (gap >= -EPS) best = min(best, gap / 2.0)
            }
        }
        return best.coerceAtLeast(0.0)
    }

    private fun segmentCrossesAnySlotVertical(
        x: Double,
        y1: Double,
        y2: Double,
        slots: List<PlacedPhotoSlot>
    ): Boolean = slots.any { s ->
        x > s.outerXMm + EPS && x < s.outerXMm + s.outerWidthMm - EPS &&
            min(y2, s.outerYMm + s.outerHeightMm) - max(y1, s.outerYMm) > EPS
    }

    private fun segmentCrossesAnySlotHorizontal(
        y: Double,
        x1: Double,
        x2: Double,
        slots: List<PlacedPhotoSlot>
    ): Boolean = slots.any { s ->
        y > s.outerYMm + EPS && y < s.outerYMm + s.outerHeightMm - EPS &&
            min(x2, s.outerXMm + s.outerWidthMm) - max(x1, s.outerXMm) > EPS
    }

    private fun mergeVerticalSegments(
        raw: List<CuttingLineSegment>,
        slots: List<PlacedPhotoSlot>
    ): List<CuttingLineSegment> {
        val grouped = mutableListOf<MutableList<CuttingLineSegment>>()
        for (seg in raw) {
            val bucket = grouped.firstOrNull { abs(it.first().x1Mm - seg.x1Mm) < 0.08 }
            if (bucket != null) bucket.add(seg) else grouped.add(mutableListOf(seg))
        }
        val out = mutableListOf<CuttingLineSegment>()
        for (group in grouped) {
            val x = group.map { it.x1Mm }.average()
            val minY = group.minOf { min(it.y1Mm, it.y2Mm) }
            val maxY = group.maxOf { max(it.y1Mm, it.y2Mm) }
            if (!segmentCrossesAnySlotVertical(x, minY, maxY, slots)) {
                out.add(CuttingLineSegment(x, minY, x, maxY))
            } else {
                out.addAll(group)
            }
        }
        return out
    }

    private fun mergeHorizontalSegments(
        raw: List<CuttingLineSegment>,
        slots: List<PlacedPhotoSlot>
    ): List<CuttingLineSegment> {
        val grouped = mutableListOf<MutableList<CuttingLineSegment>>()
        for (seg in raw) {
            val bucket = grouped.firstOrNull { abs(it.first().y1Mm - seg.y1Mm) < 0.08 }
            if (bucket != null) bucket.add(seg) else grouped.add(mutableListOf(seg))
        }
        val out = mutableListOf<CuttingLineSegment>()
        for (group in grouped) {
            val y = group.map { it.y1Mm }.average()
            val minX = group.minOf { min(it.x1Mm, it.x2Mm) }
            val maxX = group.maxOf { max(it.x1Mm, it.x2Mm) }
            if (!segmentCrossesAnySlotHorizontal(y, minX, maxX, slots)) {
                out.add(CuttingLineSegment(minX, y, maxX, y))
            } else {
                out.addAll(group)
            }
        }
        return out
    }
}
