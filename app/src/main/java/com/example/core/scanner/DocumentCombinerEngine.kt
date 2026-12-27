package com.example.core.scanner

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class PlacementCorner(val sx: Double, val sy: Double) {
    TOP_LEFT(-1.0, -1.0),
    TOP_RIGHT(1.0, -1.0),
    BOTTOM_RIGHT(1.0, 1.0),
    BOTTOM_LEFT(-1.0, 1.0);

    val opposite: PlacementCorner
        get() = when (this) {
            TOP_LEFT -> BOTTOM_RIGHT
            TOP_RIGHT -> BOTTOM_LEFT
            BOTTOM_RIGHT -> TOP_LEFT
            BOTTOM_LEFT -> TOP_RIGHT
        }
}

data class DocumentCombineResult(
    val isValid: Boolean,
    val errorMessage: String? = null,
    val pageWidthMm: Double = 210.0,
    val pageHeightMm: Double = 297.0,
    val printableWidthMm: Double = 194.0,
    val printableHeightMm: Double = 281.0,
    val placements: List<DocumentPlacement> = emptyList(),
    val totalPages: Int = 0,
    val chosenArrangementLabel: String = "",
    val scaleReductionNotice: String? = null,
    val warnings: List<String> = emptyList()
)

/**
 * Independent millimeter-based Smart A4 Document Combiner Engine.
 * Strictly separate from the Passport Photo Grid Engine.
 * Never distorts document aspect ratios and prevents overlap in automatic modes.
 */
object DocumentCombinerEngine {

    private const val SNAP_THRESHOLD_MM = 3.0

    fun arrangeDocuments(
        config: DocumentSheetConfig,
        documents: List<ScannedDocumentPage>,
        existingManualPlacements: List<DocumentPlacement> = emptyList()
    ): DocumentCombineResult {
        val pageW = config.effectivePaperWidthMm
        val pageH = config.effectivePaperHeightMm
        val margins = config.margins

        if (pageW <= 20.0 || pageH <= 20.0 || pageW > 2000.0 || pageH > 2000.0) {
            return DocumentCombineResult(false, "Paper dimensions must be between 20 mm and 2000 mm.")
        }
        if (margins.topMm < 0 || margins.bottomMm < 0 || margins.leftMm < 0 || margins.rightMm < 0) {
            return DocumentCombineResult(false, "Page margins cannot be negative.")
        }
        if (config.gapMm < 0) {
            return DocumentCombineResult(false, "Gap between documents cannot be negative.")
        }

        val printableW = pageW - margins.leftMm - margins.rightMm
        val printableH = pageH - margins.topMm - margins.bottomMm
        if (printableW <= 10.0 || printableH <= 10.0) {
            return DocumentCombineResult(false, "Margins exceed the selected paper size.")
        }

        val warnings = mutableListOf<String>()
        if (margins.hasZeroMargin) {
            warnings.add("0 mm margin active: most inkjet/laser printers (including Brother DCP-T730DW on plain A4) require 3–5 mm physical margins.")
        }

        if (documents.isEmpty()) {
            return DocumentCombineResult(
                isValid = true,
                pageWidthMm = pageW,
                pageHeightMm = pageH,
                printableWidthMm = printableW,
                printableHeightMm = printableH,
                placements = emptyList(),
                totalPages = 0,
                warnings = warnings
            )
        }

        // Manual mode preserves existing valid placements & auto-places any newly added documents
        if (config.layoutMode == DocumentCombineLayoutMode.MANUAL && existingManualPlacements.isNotEmpty()) {
            val validIds = documents.map { it.id }.toSet()
            val kept = existingManualPlacements.filter { it.documentId in validIds }.toMutableList()
            val placedIds = kept.map { it.documentId }.toSet()
            val missingDocs = documents.filter { it.id !in placedIds }
            if (missingDocs.isNotEmpty()) {
                val extra = arrangeAuto(config.copy(layoutMode = DocumentCombineLayoutMode.AUTO_FIT), missingDocs, pageW, pageH, printableW, printableH)
                val nextPage = (kept.maxOfOrNull { it.pageIndex } ?: -1) + 1
                kept.addAll(extra.first.map { it.copy(pageIndex = it.pageIndex + nextPage) })
            }
            val totalPages = (kept.maxOfOrNull { it.pageIndex } ?: 0) + 1
            return DocumentCombineResult(
                isValid = true,
                pageWidthMm = pageW,
                pageHeightMm = pageH,
                printableWidthMm = printableW,
                printableHeightMm = printableH,
                placements = kept,
                totalPages = totalPages,
                chosenArrangementLabel = "Manual Arrangement",
                scaleReductionNotice = buildScaleNotice(kept, totalPages, pageW, pageH),
                warnings = warnings
            )
        }

        val (placements, label) = when (config.layoutMode) {
            DocumentCombineLayoutMode.SIDE_BY_SIDE -> {
                packChunksSideBySide(config, documents, printableW, printableH) to "Side by Side"
            }
            DocumentCombineLayoutMode.TOP_BOTTOM -> {
                packChunksTopBottom(config, documents, printableW, printableH) to "Top & Bottom"
            }
            DocumentCombineLayoutMode.AUTO_FIT, DocumentCombineLayoutMode.MANUAL -> {
                arrangeAuto(config, documents, pageW, pageH, printableW, printableH)
            }
        }

        val totalPages = (placements.maxOfOrNull { it.pageIndex } ?: 0) + 1

        return DocumentCombineResult(
            isValid = true,
            pageWidthMm = pageW,
            pageHeightMm = pageH,
            printableWidthMm = printableW,
            printableHeightMm = printableH,
            placements = placements,
            totalPages = totalPages,
            chosenArrangementLabel = label,
            scaleReductionNotice = buildScaleNotice(placements, totalPages, pageW, pageH),
            warnings = warnings
        )
    }

    private fun arrangeAuto(
        config: DocumentSheetConfig,
        documents: List<ScannedDocumentPage>,
        pageW: Double,
        pageH: Double,
        printableW: Double,
        printableH: Double
    ): Pair<List<DocumentPlacement>, String> {
        if (documents.size == 1) {
            val single = fitSingleInBox(
                doc = documents.first(),
                pageIndex = 0,
                boxX = config.margins.leftMm,
                boxY = config.margins.topMm,
                boxW = printableW,
                boxH = printableH,
                zIndex = 0
            )
            return listOf(single) to "Full Page Fit"
        }

        if (documents.size == 2) {
            val sbs = packChunksSideBySide(config, documents, printableW, printableH)
            val tb = packChunksTopBottom(config, documents, printableW, printableH)
            val sbsMinW = sbs.minOf { it.widthMm }
            val tbMinW = tb.minOf { it.widthMm }
            val sbsArea = sbs.sumOf { it.widthMm * it.heightMm }
            val tbArea = tb.sumOf { it.widthMm * it.heightMm }

            // Prefer whichever fits both on 1 page cleanly with largest readable area
            return when {
                sbs.maxOf { it.pageIndex } == 0 && tb.maxOf { it.pageIndex } > 0 -> sbs to "Auto Fit (Side by Side)"
                tb.maxOf { it.pageIndex } == 0 && sbs.maxOf { it.pageIndex } > 0 -> tb to "Auto Fit (Top & Bottom)"
                sbsMinW >= config.minimumReadableWidthMm && sbsArea > tbArea * 1.02 -> sbs to "Auto Fit (Side by Side)"
                tbMinW >= config.minimumReadableWidthMm -> tb to "Auto Fit (Top & Bottom)"
                else -> if (sbsArea >= tbArea) sbs to "Auto Fit (Side by Side)" else tb to "Auto Fit (Top & Bottom)"
            }
        }

        // 3 or more documents: try 2x2 grid per sheet if readable, otherwise 2 per sheet
        val cellW = (printableW - config.gapMm) / 2.0
        val cellH = (printableH - config.gapMm) / 2.0
        val canDo2x2 = cellW >= config.minimumReadableWidthMm && cellH >= config.minimumReadableWidthMm

        if (canDo2x2) {
            val out = mutableListOf<DocumentPlacement>()
            documents.chunked(4).forEachIndexed { pageIdx, group ->
                if (group.size <= 2) {
                    val sub = arrangeAuto(config, group, pageW, pageH, printableW, printableH).first
                    out.addAll(sub.map { it.copy(pageIndex = pageIdx) })
                } else {
                    group.forEachIndexed { i, doc ->
                        val col = i % 2
                        val row = i / 2
                        val bx = config.margins.leftMm + col * (cellW + config.gapMm)
                        val by = config.margins.topMm + row * (cellH + config.gapMm)
                        out.add(fitSingleInBox(doc, pageIdx, bx, by, cellW, cellH, zIndex = i))
                    }
                }
            }
            return out to "Auto Fit (Multi-Page Grid)"
        }

        return packChunksTopBottom(config, documents, printableW, printableH) to "Auto Fit (Multi-Page)"
    }

    private fun packChunksSideBySide(
        config: DocumentSheetConfig,
        documents: List<ScannedDocumentPage>,
        printableW: Double,
        printableH: Double
    ): List<DocumentPlacement> {
        val gap = config.gapMm
        val halfW = (printableW - gap) / 2.0
        val canPair = halfW >= config.minimumReadableWidthMm
        val out = mutableListOf<DocumentPlacement>()

        if (!canPair) {
            // Auto-create separate sheets so documents remain readable above minimum width
            documents.forEachIndexed { idx, doc ->
                out.add(fitSingleInBox(doc, idx, config.margins.leftMm, config.margins.topMm, printableW, printableH, 0))
            }
            return out
        }

        documents.chunked(2).forEachIndexed { pageIdx, pair ->
            if (pair.size == 1) {
                out.add(fitSingleInBox(pair[0], pageIdx, config.margins.leftMm, config.margins.topMm, printableW, printableH, 0))
            } else {
                out.add(fitSingleInBox(pair[0], pageIdx, config.margins.leftMm, config.margins.topMm, halfW, printableH, 0))
                out.add(fitSingleInBox(pair[1], pageIdx, config.margins.leftMm + halfW + gap, config.margins.topMm, halfW, printableH, 1))
            }
        }
        return out
    }

    private fun packChunksTopBottom(
        config: DocumentSheetConfig,
        documents: List<ScannedDocumentPage>,
        printableW: Double,
        printableH: Double
    ): List<DocumentPlacement> {
        val gap = config.gapMm
        val halfH = (printableH - gap) / 2.0
        val canPair = halfH >= config.minimumReadableWidthMm
        val out = mutableListOf<DocumentPlacement>()

        if (!canPair) {
            documents.forEachIndexed { idx, doc ->
                out.add(fitSingleInBox(doc, idx, config.margins.leftMm, config.margins.topMm, printableW, printableH, 0))
            }
            return out
        }

        documents.chunked(2).forEachIndexed { pageIdx, pair ->
            if (pair.size == 1) {
                out.add(fitSingleInBox(pair[0], pageIdx, config.margins.leftMm, config.margins.topMm, printableW, printableH, 0))
            } else {
                out.add(fitSingleInBox(pair[0], pageIdx, config.margins.leftMm, config.margins.topMm, printableW, halfH, 0))
                out.add(fitSingleInBox(pair[1], pageIdx, config.margins.leftMm, config.margins.topMm + halfH + gap, printableW, halfH, 1))
            }
        }
        return out
    }

    /**
     * Fits a document strictly inside (boxX, boxY, boxW, boxH) while preserving its exact aspect ratio.
     */
    private fun fitSingleInBox(
        doc: ScannedDocumentPage,
        pageIndex: Int,
        boxX: Double,
        boxY: Double,
        boxW: Double,
        boxH: Double,
        zIndex: Int
    ): DocumentPlacement {
        val aspect = doc.rectifiedAspectRatio.coerceIn(0.25, 4.0)
        val fitW: Double
        val fitH: Double
        if (boxW / boxH > aspect) {
            fitH = boxH
            fitW = boxH * aspect
        } else {
            fitW = boxW
            fitH = boxW / aspect
        }
        val x = boxX + (boxW - fitW) / 2.0
        val y = boxY + (boxH - fitH) / 2.0
        return DocumentPlacement(
            documentId = doc.id,
            pageIndex = pageIndex,
            xMm = x,
            yMm = y,
            widthMm = fitW,
            heightMm = fitH,
            rotationDegrees = 0f,
            zIndex = zIndex,
            lockAspectRatio = true
        )
    }

    /**
     * Honest physical-size notice when multiple pages are combined onto a single sheet.
     */
    private fun buildScaleNotice(
        placements: List<DocumentPlacement>,
        totalPages: Int,
        pageW: Double,
        pageH: Double
    ): String? {
        val maxPerPage = placements.groupBy { it.pageIndex }.values.maxOfOrNull { it.size } ?: 0
        if (maxPerPage < 2) return null
        val first = placements.first()
        return "Combining $maxPerPage documents onto one ${pageW.toInt()} × ${pageH.toInt()} mm sheet reduces each document's printed size (e.g., ${first.widthMm.toInt()} × ${first.heightMm.toInt()} mm) so all pages fit clearly without cropping or distortion. Confirm final mm sizes before printing."
    }

    /**
     * Moves a placement by (dxMm, dyMm) with optional snap-to-guides (page center, margins, sibling edges).
     */
    fun moveWithSnap(
        target: DocumentPlacement,
        dxMm: Double,
        dyMm: Double,
        config: DocumentSheetConfig,
        siblingsOnSamePage: List<DocumentPlacement>,
        clampToPrintable: Boolean = true
    ): DocumentPlacement {
        val pageW = config.effectivePaperWidthMm
        val pageH = config.effectivePaperHeightMm
        val minX = if (clampToPrintable) config.margins.leftMm else 0.0
        val minY = if (clampToPrintable) config.margins.topMm else 0.0
        val maxX = max(minX, (if (clampToPrintable) pageW - config.margins.rightMm else pageW) - target.widthMm)
        val maxY = max(minY, (if (clampToPrintable) pageH - config.margins.bottomMm else pageH) - target.heightMm)

        var nx = (target.xMm + dxMm).coerceIn(minX, maxX)
        var ny = (target.yMm + dyMm).coerceIn(minY, maxY)

        if (config.snapToGuides) {
            val centerX = (pageW - target.widthMm) / 2.0
            val centerY = (pageH - target.heightMm) / 2.0
            if (abs(nx - centerX) < SNAP_THRESHOLD_MM) nx = centerX
            if (abs(ny - centerY) < SNAP_THRESHOLD_MM) ny = centerY
            if (abs(nx - minX) < SNAP_THRESHOLD_MM) nx = minX
            if (abs(ny - minY) < SNAP_THRESHOLD_MM) ny = minY
            if (abs(nx - maxX) < SNAP_THRESHOLD_MM) nx = maxX
            if (abs(ny - maxY) < SNAP_THRESHOLD_MM) ny = maxY

            for (s in siblingsOnSamePage) {
                if (s.placementId == target.placementId) continue
                if (abs(nx - s.xMm) < SNAP_THRESHOLD_MM) nx = s.xMm
                if (abs(ny - s.yMm) < SNAP_THRESHOLD_MM) ny = s.yMm
            }
        }
        return target.copy(xMm = nx, yMm = ny)
    }

    /**
     * Resizes a placement cleanly around its center while honoring aspect ratio lock and printable bounds.
     */
    fun resizePlacement(
        target: DocumentPlacement,
        scaleFactor: Double,
        config: DocumentSheetConfig,
        aspectRatio: Double
    ): DocumentPlacement {
        val pageW = config.effectivePaperWidthMm
        val pageH = config.effectivePaperHeightMm
        val printableW = max(20.0, pageW - config.margins.leftMm - config.margins.rightMm)
        val printableH = max(20.0, pageH - config.margins.topMm - config.margins.bottomMm)

        val minSize = 25.0
        var newW = (target.widthMm * scaleFactor).coerceIn(minSize, printableW)
        var newH = if (target.lockAspectRatio) {
            newW / aspectRatio.coerceIn(0.25, 4.0)
        } else {
            (target.heightMm * scaleFactor).coerceIn(minSize, printableH)
        }

        if (newH > printableH) {
            newH = printableH
            if (target.lockAspectRatio) newW = newH * aspectRatio.coerceIn(0.25, 4.0)
        }
        if (newW > printableW) {
            newW = printableW
            if (target.lockAspectRatio) newH = newW / aspectRatio.coerceIn(0.25, 4.0)
        }

        val cx = target.xMm + target.widthMm / 2.0
        val cy = target.yMm + target.heightMm / 2.0
        val newX = (cx - newW / 2.0).coerceIn(config.margins.leftMm, max(config.margins.leftMm, pageW - config.margins.rightMm - newW))
        val newY = (cy - newH / 2.0).coerceIn(config.margins.topMm, max(config.margins.topMm, pageH - config.margins.bottomMm - newH))

        return target.copy(xMm = newX, yMm = newY, widthMm = newW, heightMm = newH)
    }

    /**
     * Returns the world (sheet mm) position of a placement's corner accounting for rotation.
     */
    fun cornerPositionMm(placement: DocumentPlacement, corner: PlacementCorner): Pair<Double, Double> {
        val cx = placement.xMm + placement.widthMm / 2.0
        val cy = placement.yMm + placement.heightMm / 2.0
        val rad = Math.toRadians(placement.rotationDegrees.toDouble())
        val cosT = cos(rad)
        val sinT = sin(rad)
        val lx = corner.sx * placement.widthMm / 2.0
        val ly = corner.sy * placement.heightMm / 2.0
        return (cx + lx * cosT - ly * sinT) to (cy + lx * sinT + ly * cosT)
    }

    /**
     * Resizes a placement by dragging a corner handle while anchoring the opposite corner,
     * preserving aspect ratio (when locked), enforcing minimum/maximum size bounds,
     * and keeping all corners within the printable sheet boundaries (even when rotated).
     */
    fun resizePlacementFromCorner(
        target: DocumentPlacement,
        corner: PlacementCorner,
        pointerXMm: Double,
        pointerYMm: Double,
        config: DocumentSheetConfig,
        aspectRatio: Double
    ): DocumentPlacement {
        val pageW = config.effectivePaperWidthMm
        val pageH = config.effectivePaperHeightMm
        val boundMinX = config.margins.leftMm
        val boundMinY = config.margins.topMm
        val boundMaxX = max(boundMinX + 20.0, pageW - config.margins.rightMm)
        val boundMaxY = max(boundMinY + 20.0, pageH - config.margins.bottomMm)
        val printableW = boundMaxX - boundMinX
        val printableH = boundMaxY - boundMinY

        val (anchorX, anchorY) = cornerPositionMm(target, corner.opposite)
        val rad = Math.toRadians(target.rotationDegrees.toDouble())
        val cosT = cos(rad)
        val sinT = sin(rad)

        // Vector from anchored opposite corner to pointer, rotated into placement's local frame
        val vx = pointerXMm - anchorX
        val vy = pointerYMm - anchorY
        val localDx = vx * cosT + vy * sinT
        val localDy = -vx * sinT + vy * cosT

        val rawW = corner.sx * localDx
        val rawH = corner.sy * localDy

        val fallbackRatio = (target.widthMm / max(1.0, target.heightMm)).coerceIn(0.25, 4.0)
        val ratio = (if (aspectRatio > 0.0) aspectRatio else fallbackRatio).coerceIn(0.25, 4.0)
        val minSide = min(25.0, min(printableW, printableH))

        var newW: Double
        var newH: Double
        if (target.lockAspectRatio) {
            // Project (rawW, rawH) onto aspect diagonal (ratio, 1) for smooth diagonal dragging
            val projH = (rawW * ratio + rawH) / (ratio * ratio + 1.0)
            val minH = if (ratio >= 1.0) minSide else minSide / ratio
            val clampedH = max(minH, projH)
            newW = clampedH * ratio
            newH = clampedH
        } else {
            newW = rawW.coerceIn(minSide, printableW)
            newH = rawH.coerceIn(minSide, printableH)
        }

        // Ray-clip all 4 rotated corners from anchor so the placement stays inside printable bounds
        var tMax = 1.0
        for (c in PlacementCorner.entries) {
            val lx = (c.sx + corner.sx) * (newW / 2.0)
            val ly = (c.sy + corner.sy) * (newH / 2.0)
            val wx = lx * cosT - ly * sinT
            val wy = lx * sinT + ly * cosT
            if (wx > 1e-6) tMax = min(tMax, (boundMaxX - anchorX) / wx)
            if (wx < -1e-6) tMax = min(tMax, (boundMinX - anchorX) / wx)
            if (wy > 1e-6) tMax = min(tMax, (boundMaxY - anchorY) / wy)
            if (wy < -1e-6) tMax = min(tMax, (boundMinY - anchorY) / wy)
        }
        val safeScale = if (tMax > 0.0) tMax else 1.0
        if (safeScale < 1.0) {
            newW *= safeScale
            newH *= safeScale
        }

        val centerOffsetLocalX = corner.sx * newW / 2.0
        val centerOffsetLocalY = corner.sy * newH / 2.0
        val newCx = anchorX + centerOffsetLocalX * cosT - centerOffsetLocalY * sinT
        val newCy = anchorY + centerOffsetLocalX * sinT + centerOffsetLocalY * cosT
        val newX = newCx - newW / 2.0
        val newY = newCy - newH / 2.0

        return target.copy(xMm = newX, yMm = newY, widthMm = newW, heightMm = newH)
    }
}
