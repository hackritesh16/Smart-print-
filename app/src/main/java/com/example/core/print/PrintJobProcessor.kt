package com.example.core.print

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.example.core.units.UnitConverter
import java.io.File
import java.io.FileOutputStream
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

/** Normalized rectangle inside an output page (values in PDF points). */
data class SheetCell(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

/** Represents a single printable cell placed on an output sheet. */
data class ImposedSlot(
    /** 0-based index into the source PDF, or null for a blank padded slot. */
    val sourcePageIndex: Int?,
    val cell: SheetCell,
    val rotate180: Boolean = false
)

/** A fully described output sheet produced by [PrintJobProcessor]. */
data class ImposedSheet(
    val outputPageIndex: Int,
    val pageWidthPt: Float,
    val pageHeightPt: Float,
    val slots: List<ImposedSlot>
)

/**
 * Handles app-level print transformations that Android print services do not enforce consistently:
 * - Collation ordering (1,1,1 / 2,2,2 vs 1,2,3 / 1,2,3)
 * - Pages per Sheet (N-up: 1, 2, 4, 9, 16)
 * - Binding gutter margins (Left, Right, Top, Bottom with duplex alternation)
 * - Booklet & Booklet Reverse Flip saddle-stitch imposition
 * - Grayscale / Monochrome & Ink Save Mode color adjustments
 */
object PrintJobProcessor {

    /**
     * Returns true when app-level PDF rewriting is needed beyond Android's native PrintAttributes.
     */
    fun needsAppLevelProcessing(
        settings: PrintSettings,
        sourcePageWidthPt: Int? = null,
        sourcePageHeightPt: Int? = null
    ): Boolean {
        if (settings.pagesPerSheet != PagesPerSheet.ONE) return true
        if (settings.bindingOption != BindingOption.NONE) return true
        if (settings.outputQuality == OutputQuality.INK_SAVE) return true
        if (settings.colorMode == PrintColorMode.GRAYSCALE) return true
        if (settings.copies > 1) return true
        if (sourcePageWidthPt != null && sourcePageHeightPt != null) {
            val (targetW, targetH) = settings.targetPageSizePt()
            if (kotlin.math.abs(sourcePageWidthPt - targetW) > 3 ||
                kotlin.math.abs(sourcePageHeightPt - targetH) > 3
            ) {
                return true
            }
        }
        return false
    }

    /**
     * Expands source page indices [0 until pageCount] according to [copies] and [collation].
     */
    fun buildCollatedPageOrder(
        pageCount: Int,
        copies: Int,
        collation: CollationMode
    ): List<Int> {
        if (pageCount <= 0) return emptyList()
        val safeCopies = copies.coerceIn(1, 99)
        return when (collation) {
            CollationMode.ON -> buildList(pageCount * safeCopies) {
                repeat(safeCopies) {
                    for (p in 0 until pageCount) add(p)
                }
            }
            CollationMode.OFF -> buildList(pageCount * safeCopies) {
                for (p in 0 until pageCount) {
                    repeat(safeCopies) { add(p) }
                }
            }
        }
    }

    /**
     * Returns (columns, rows) grid for N-up printing based on target orientation.
     */
    fun gridFor(pagesPerSheet: PagesPerSheet, orientation: PrintOrientation): Pair<Int, Int> =
        when (pagesPerSheet) {
            PagesPerSheet.ONE -> 1 to 1
            PagesPerSheet.TWO -> if (orientation == PrintOrientation.LANDSCAPE) 2 to 1 else 1 to 2
            PagesPerSheet.FOUR -> 2 to 2
            PagesPerSheet.NINE -> 3 to 3
            PagesPerSheet.SIXTEEN -> 4 to 4
        }

    /**
     * Computes binding gutter insets (left, top, right, bottom) in points for the given 0-based
     * output sheet index, alternating edges on back faces for duplex printing.
     */
    fun computeBindingInsetsPt(
        outputSheetIndex: Int,
        bindingOption: BindingOption,
        duplexMode: DuplexMode,
        gutterMm: Double
    ): FloatArray {
        val g = UnitConverter.mmToPdfPoints(gutterMm.coerceAtLeast(0.0)).toFloat()
        if (g <= 0f) return floatArrayOf(0f, 0f, 0f, 0f)
        val isBackSide = duplexMode != DuplexMode.ONE_SIDED && (outputSheetIndex % 2 == 1)

        return when (bindingOption) {
            BindingOption.LEFT_BINDING ->
                if (isBackSide && duplexMode == DuplexMode.TWO_SIDED_LONG_EDGE) floatArrayOf(0f, 0f, g, 0f)
                else floatArrayOf(g, 0f, 0f, 0f)
            BindingOption.RIGHT_BINDING ->
                if (isBackSide && duplexMode == DuplexMode.TWO_SIDED_LONG_EDGE) floatArrayOf(g, 0f, 0f, 0f)
                else floatArrayOf(0f, 0f, g, 0f)
            BindingOption.TOP_BINDING ->
                if (isBackSide && duplexMode == DuplexMode.TWO_SIDED_SHORT_EDGE) floatArrayOf(0f, 0f, 0f, g)
                else floatArrayOf(0f, g, 0f, 0f)
            BindingOption.BOTTOM_BINDING ->
                if (isBackSide && duplexMode == DuplexMode.TWO_SIDED_SHORT_EDGE) floatArrayOf(0f, g, 0f, 0f)
                else floatArrayOf(0f, 0f, 0f, g)
            else -> floatArrayOf(0f, 0f, 0f, 0f)
        }
    }

    /**
     * Builds saddle-stitch booklet spreads (left/right pairs of 0-based page indices, null = blank).
     * For 4 pages: Front = (3, 0), Back = (1, 2).
     * For 8 pages: S1 Front = (7, 0), S1 Back = (1, 6), S2 Front = (5, 2), S2 Back = (3, 4).
     */
    fun buildBookletSpreads(pageOrder: List<Int>): List<Pair<Int?, Int?>> {
        if (pageOrder.isEmpty()) return emptyList()
        val paddedCount = (ceil(pageOrder.size / 4.0).toInt().coerceAtLeast(1)) * 4
        val padded = List<Int?>(paddedCount) { idx -> pageOrder.getOrNull(idx) }
        val sheetCount = paddedCount / 4
        return buildList(sheetCount * 2) {
            for (s in 0 until sheetCount) {
                val frontLeft = padded[paddedCount - 1 - 2 * s]
                val frontRight = padded[2 * s]
                add(frontLeft to frontRight)

                val backLeft = padded[2 * s + 1]
                val backRight = padded[paddedCount - 2 - 2 * s]
                add(backLeft to backRight)
            }
        }
    }

    /**
     * Computes exact output cell rectangles for a sheet of size [pageWidthPt] × [pageHeightPt].
     */
    fun computeNUpCells(
        pageWidthPt: Float,
        pageHeightPt: Float,
        cols: Int,
        rows: Int,
        insets: FloatArray = floatArrayOf(0f, 0f, 0f, 0f),
        cellPaddingPt: Float = 0f
    ): List<SheetCell> {
        val leftBase = insets[0]
        val topBase = insets[1]
        val contentW = (pageWidthPt - insets[0] - insets[2]).coerceAtLeast(1f)
        val contentH = (pageHeightPt - insets[1] - insets[3]).coerceAtLeast(1f)
        val cellW = contentW / cols.coerceAtLeast(1)
        val cellH = contentH / rows.coerceAtLeast(1)
        val pad = cellPaddingPt.coerceAtMost(min(cellW, cellH) * 0.2f)

        return buildList(cols * rows) {
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val x0 = leftBase + c * cellW + pad
                    val y0 = topBase + r * cellH + pad
                    val x1 = leftBase + (c + 1) * cellW - pad
                    val y1 = topBase + (r + 1) * cellH - pad
                    add(SheetCell(x0, y0, x1, y1))
                }
            }
        }
    }

    /**
     * Produces the full imposition plan for all output sheets from [sourcePageCount] and [settings].
     */
    fun buildImpositionPlan(sourcePageCount: Int, settings: PrintSettings): List<ImposedSheet> {
        if (sourcePageCount <= 0) return emptyList()
        val pageOrder = buildCollatedPageOrder(sourcePageCount, settings.copies, settings.collation)
        val isBooklet = settings.bindingOption == BindingOption.BOOKLET ||
            settings.bindingOption == BindingOption.BOOKLET_REVERSE_FLIP

        if (isBooklet) {
            // Saddle-stitch booklet always lays out two pages side by side on a landscape spread
            val shortPt = UnitConverter.mmToPdfPoints(minOf(settings.paperSize.widthMm, settings.paperSize.heightMm)).toFloat()
            val longPt = UnitConverter.mmToPdfPoints(maxOf(settings.paperSize.widthMm, settings.paperSize.heightMm)).toFloat()
            val spreads = buildBookletSpreads(pageOrder)
            val reverseFlip = settings.bindingOption == BindingOption.BOOKLET_REVERSE_FLIP

            return spreads.mapIndexed { idx, (leftPage, rightPage) ->
                val isBackSpread = idx % 2 == 1
                val cells = computeNUpCells(
                    pageWidthPt = longPt,
                    pageHeightPt = shortPt,
                    cols = 2,
                    rows = 1,
                    cellPaddingPt = 8f
                )
                val rotate = reverseFlip && isBackSpread
                val slots = if (rotate) {
                    listOf(
                        ImposedSlot(sourcePageIndex = rightPage, cell = cells[0], rotate180 = true),
                        ImposedSlot(sourcePageIndex = leftPage, cell = cells[1], rotate180 = true)
                    )
                } else {
                    listOf(
                        ImposedSlot(sourcePageIndex = leftPage, cell = cells[0], rotate180 = false),
                        ImposedSlot(sourcePageIndex = rightPage, cell = cells[1], rotate180 = false)
                    )
                }
                ImposedSheet(
                    outputPageIndex = idx,
                    pageWidthPt = longPt,
                    pageHeightPt = shortPt,
                    slots = slots
                )
            }
        }

        val (targetWInt, targetHInt) = settings.targetPageSizePt()
        val pageW = targetWInt.toFloat()
        val pageH = targetHInt.toFloat()
        val (cols, rows) = gridFor(settings.pagesPerSheet, settings.orientation)
        val perSheet = cols * rows
        val chunks = pageOrder.chunked(perSheet)
        val cellPad = if (perSheet > 1) 8f else 0f

        return chunks.mapIndexed { sheetIdx, chunk ->
            val insets = computeBindingInsetsPt(
                outputSheetIndex = sheetIdx,
                bindingOption = settings.bindingOption,
                duplexMode = settings.duplexMode,
                gutterMm = settings.bindingGutterMm
            )
            val cells = computeNUpCells(pageW, pageH, cols, rows, insets, cellPad)
            val slots = chunk.mapIndexed { slotIdx, sourceIdx ->
                ImposedSlot(
                    sourcePageIndex = sourceIdx,
                    cell = cells[slotIdx],
                    rotate180 = false
                )
            }
            ImposedSheet(
                outputPageIndex = sheetIdx,
                pageWidthPt = pageW,
                pageHeightPt = pageH,
                slots = slots
            )
        }
    }

    /**
     * Pure 4×5 Android ColorMatrix coefficients for [colorMode] + [outputQuality].
     * Kept as a plain FloatArray so it can be unit tested without Android stubs and shared with Compose previews.
     */
    fun buildColorMatrixValues(
        colorMode: PrintColorMode,
        outputQuality: OutputQuality
    ): FloatArray {
        val m = identityMatrix()
        if (colorMode == PrintColorMode.GRAYSCALE) {
            multiplyMatricesInPlace(m, grayscaleMatrix())
        }
        if (outputQuality == OutputQuality.INK_SAVE) {
            multiplyMatricesInPlace(m, inkSaveMatrix())
        }
        return m
    }

    fun isIdentityColorMatrix(values: FloatArray): Boolean {
        val id = identityMatrix()
        return values.indices.all { kotlin.math.abs(values[it] - id[it]) < 1e-4f }
    }

    fun computeOutputPageCount(sourcePageCount: Int, settings: PrintSettings): Int =
        buildImpositionPlan(sourcePageCount, settings).size

    /**
     * Transforms [sourcePdf] into [outputPdf] applying collation, N-up, binding/booklet layout,
     * grayscale conversion, and Ink Save Mode contrast/brightness reduction.
     * Returns the number of output pages written.
     */
    fun processPdf(
        sourcePdf: File,
        outputPdf: File,
        settings: PrintSettings
    ): Int {
        val pfd = ParcelFileDescriptor.open(sourcePdf, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(pfd)
        val bitmapCache = mutableMapOf<Int, Bitmap>()
        val outputDoc = PdfDocument()

        try {
            val sourceCount = renderer.pageCount
            if (sourceCount <= 0) return 0

            val firstPage = renderer.openPage(0)
            val firstSize = try {
                firstPage.width to firstPage.height
            } finally {
                firstPage.close()
            }
            if (!needsAppLevelProcessing(settings, firstSize.first, firstSize.second)) {
                sourcePdf.copyTo(outputPdf, overwrite = true)
                return sourceCount
            }

            val plan = buildImpositionPlan(sourceCount, settings)
            val matrixValues = buildColorMatrixValues(settings.colorMode, settings.outputQuality)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                if (!isIdentityColorMatrix(matrixValues)) {
                    colorFilter = ColorMatrixColorFilter(ColorMatrix(matrixValues))
                }
            }
            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                style = Paint.Style.STROKE
                strokeWidth = 0.6f
            }

            val renderScale = (settings.outputQuality.renderDpiCap / 72.0).coerceIn(1.5, 4.16)
            val maxBitmapPx = when (settings.pagesPerSheet) {
                PagesPerSheet.ONE -> 2480
                PagesPerSheet.TWO -> 1754
                PagesPerSheet.FOUR -> 1240
                PagesPerSheet.NINE -> 880
                PagesPerSheet.SIXTEEN -> 640
            }

            for (sheet in plan) {
                val wPt = sheet.pageWidthPt.roundToInt().coerceAtLeast(72)
                val hPt = sheet.pageHeightPt.roundToInt().coerceAtLeast(72)
                val pageInfo = PdfDocument.PageInfo.Builder(wPt, hPt, sheet.outputPageIndex + 1).create()
                val outPage = outputDoc.startPage(pageInfo)
                val canvas = outPage.canvas
                canvas.drawColor(Color.WHITE)

                val isBooklet = settings.bindingOption == BindingOption.BOOKLET ||
                    settings.bindingOption == BindingOption.BOOKLET_REVERSE_FLIP

                if (isBooklet) {
                    val midX = wPt / 2f
                    canvas.drawLine(midX, 0f, midX, hPt.toFloat(), dividerPaint)
                }

                for (slot in sheet.slots) {
                    val srcIdx = slot.sourcePageIndex ?: continue
                    val bmp = bitmapCache.getOrPut(srcIdx) {
                        val srcPage = renderer.openPage(srcIdx)
                        try {
                            val rawW = (srcPage.width * renderScale).roundToInt().coerceAtLeast(1)
                            val rawH = (srcPage.height * renderScale).roundToInt().coerceAtLeast(1)
                            val downscale = min(1.0, maxBitmapPx.toDouble() / maxOf(rawW, rawH))
                            val bw = (rawW * downscale).roundToInt().coerceAtLeast(1)
                            val bh = (rawH * downscale).roundToInt().coerceAtLeast(1)
                            Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888).also { target ->
                                Canvas(target).drawColor(Color.WHITE)
                                srcPage.render(target, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                            }
                        } finally {
                            srcPage.close()
                        }
                    }

                    val destRect = fitInsideRect(bmp.width.toFloat(), bmp.height.toFloat(), slot.cell)
                    canvas.save()
                    if (slot.rotate180) {
                        canvas.rotate(180f, destRect.centerX(), destRect.centerY())
                    }
                    canvas.drawBitmap(bmp, null, destRect, paint)
                    canvas.restore()

                    if (settings.pagesPerSheet != PagesPerSheet.ONE && !isBooklet) {
                        canvas.drawRect(
                            slot.cell.left,
                            slot.cell.top,
                            slot.cell.right,
                            slot.cell.bottom,
                            dividerPaint
                        )
                    }
                }

                outputDoc.finishPage(outPage)
            }

            outputPdf.parentFile?.mkdirs()
            FileOutputStream(outputPdf).use { outputDoc.writeTo(it) }
            return plan.size
        } finally {
            bitmapCache.values.forEach { if (!it.isRecycled) it.recycle() }
            outputDoc.close()
            renderer.close()
            pfd.close()
        }
    }

    private fun fitInsideRect(srcW: Float, srcH: Float, cell: SheetCell): RectF {
        if (srcW <= 0f || srcH <= 0f) return RectF(cell.left, cell.top, cell.right, cell.bottom)
        val scale = min(cell.width / srcW, cell.height / srcH)
        val drawW = srcW * scale
        val drawH = srcH * scale
        val left = cell.left + (cell.width - drawW) / 2f
        val top = cell.top + (cell.height - drawH) / 2f
        return RectF(left, top, left + drawW, top + drawH)
    }

    private fun identityMatrix(): FloatArray = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )

    private fun grayscaleMatrix(): FloatArray = floatArrayOf(
        0.299f, 0.587f, 0.114f, 0f, 0f,
        0.299f, 0.587f, 0.114f, 0f, 0f,
        0.299f, 0.587f, 0.114f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )

    /**
     * Reduces contrast and lifts brightness to cut down ink coverage visibly while keeping text legible.
     */
    private fun inkSaveMatrix(): FloatArray {
        val contrast = 0.78f
        val translate = 48f
        return floatArrayOf(
            contrast, 0f, 0f, 0f, translate,
            0f, contrast, 0f, 0f, translate,
            0f, 0f, contrast, 0f, translate,
            0f, 0f, 0f, 1f, 0f
        )
    }

    private fun multiplyMatricesInPlace(base: FloatArray, next: FloatArray) {
        val result = FloatArray(20)
        for (row in 0 until 4) {
            for (col in 0 until 5) {
                var sum = 0f
                for (k in 0 until 4) {
                    sum += next[row * 5 + k] * base[k * 5 + col]
                }
                if (col == 4) {
                    sum += next[row * 5 + 4]
                }
                result[row * 5 + col] = sum
            }
        }
        result.copyInto(base)
    }
}
