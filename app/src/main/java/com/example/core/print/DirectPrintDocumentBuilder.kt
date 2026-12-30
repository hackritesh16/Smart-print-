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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class PlacementBox(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float
) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height
}

/**
 * Applies all Smart Print direct-print settings to a source PDF before transmitting to a printer:
 * - Paper Size
 * - Orientation
 * - Color / Black & White (Monochrome)
 * - Copies (when baked into document)
 * - Print Quality (render DPI + Ink Save tone curve for Draft)
 * - Margins (Top/Bottom/Left/Right mm)
 * - Image Scaling (Actual 100%, Fit to Page, Fill Page) and Position
 */
object DirectPrintDocumentBuilder {

    private const val MAX_RENDER_SIDE_PX = 3508 // A4 @ 300 DPI ceiling to stay memory-safe

    /**
     * Pure Kotlin placement math shared by PDF generation and unit tests.
     */
    fun computePlacementRect(
        sourceWidthPt: Float,
        sourceHeightPt: Float,
        pageWidthPt: Float,
        pageHeightPt: Float,
        marginLeftPt: Float,
        marginTopPt: Float,
        marginRightPt: Float,
        marginBottomPt: Float,
        scaling: DirectImageScaling,
        position: DirectImagePosition
    ): PlacementBox {
        val sw = sourceWidthPt.coerceAtLeast(1f)
        val sh = sourceHeightPt.coerceAtLeast(1f)
        val safeML = marginLeftPt.coerceIn(0f, pageWidthPt * 0.4f)
        val safeMR = marginRightPt.coerceIn(0f, pageWidthPt * 0.4f)
        val safeMT = marginTopPt.coerceIn(0f, pageHeightPt * 0.4f)
        val safeMB = marginBottomPt.coerceIn(0f, pageHeightPt * 0.4f)

        val contentW = (pageWidthPt - safeML - safeMR).coerceAtLeast(10f)
        val contentH = (pageHeightPt - safeMT - safeMB).coerceAtLeast(10f)

        val scale = when (scaling) {
            DirectImageScaling.ACTUAL_SIZE -> 1.0f
            DirectImageScaling.FIT_TO_PAGE -> min(contentW / sw, contentH / sh)
            DirectImageScaling.FILL_PAGE -> max(contentW / sw, contentH / sh)
        }

        val drawW = sw * scale
        val drawH = sh * scale

        val (left, top) = when (position) {
            DirectImagePosition.CENTER -> Pair(
                safeML + (contentW - drawW) / 2f,
                safeMT + (contentH - drawH) / 2f
            )
            DirectImagePosition.TOP_LEFT -> Pair(safeML, safeMT)
            DirectImagePosition.TOP_CENTER -> Pair(
                safeML + (contentW - drawW) / 2f,
                safeMT
            )
            DirectImagePosition.BOTTOM_CENTER -> Pair(
                safeML + (contentW - drawW) / 2f,
                safeMT + (contentH - drawH)
            )
        }

        return PlacementBox(left = left, top = top, width = drawW, height = drawH)
    }

    /**
     * Rebuilds [sourcePdf] into [outputPdf] with all [settings] baked cleanly into page geometry & pixels.
     */
    fun buildPrintReadyPdf(
        sourcePdf: File,
        outputPdf: File,
        settings: DirectPrintJobSettings,
        bakeCopiesIntoDocument: Boolean
    ): Int {
        val pfd = ParcelFileDescriptor.open(sourcePdf, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(pfd)
        val outDoc = PdfDocument()

        val pageWidthPt = UnitConverter.mmToPdfPoints(settings.effectiveWidthMm).roundToInt().coerceAtLeast(72)
        val pageHeightPt = UnitConverter.mmToPdfPoints(settings.effectiveHeightMm).roundToInt().coerceAtLeast(72)
        val mlPt = UnitConverter.mmToPdfPoints(settings.marginLeftMm).toFloat()
        val mtPt = UnitConverter.mmToPdfPoints(settings.marginTopMm).toFloat()
        val mrPt = UnitConverter.mmToPdfPoints(settings.marginRightMm).toFloat()
        val mbPt = UnitConverter.mmToPdfPoints(settings.marginBottomMm).toFloat()

        val copyCount = if (bakeCopiesIntoDocument) settings.copies.coerceIn(1, 99) else 1
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            val cm = buildPrintColorMatrix(settings.colorMode, settings.quality)
            if (cm != null) {
                colorFilter = ColorMatrixColorFilter(cm)
            }
        }

        var outPageIndex = 0
        try {
            val sourceCount = renderer.pageCount
            for (copy in 0 until copyCount) {
                for (i in 0 until sourceCount) {
                    val srcPage = renderer.openPage(i)
                    var bitmap: Bitmap? = null
                    try {
                        val srcW = srcPage.width.toFloat().coerceAtLeast(1f)
                        val srcH = srcPage.height.toFloat().coerceAtLeast(1f)
                        val dpiScale = settings.quality.renderDpi / 72.0f
                        var bmpW = (srcW * dpiScale).roundToInt().coerceAtLeast(64)
                        var bmpH = (srcH * dpiScale).roundToInt().coerceAtLeast(64)
                        val maxSide = max(bmpW, bmpH)
                        if (maxSide > MAX_RENDER_SIDE_PX) {
                            val clamp = MAX_RENDER_SIDE_PX.toFloat() / maxSide.toFloat()
                            bmpW = (bmpW * clamp).roundToInt().coerceAtLeast(64)
                            bmpH = (bmpH * clamp).roundToInt().coerceAtLeast(64)
                        }

                        bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                        val bmpCanvas = Canvas(bitmap)
                        bmpCanvas.drawColor(Color.WHITE)
                        srcPage.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                        val placement = computePlacementRect(
                            sourceWidthPt = srcW,
                            sourceHeightPt = srcH,
                            pageWidthPt = pageWidthPt.toFloat(),
                            pageHeightPt = pageHeightPt.toFloat(),
                            marginLeftPt = mlPt,
                            marginTopPt = mtPt,
                            marginRightPt = mrPt,
                            marginBottomPt = mbPt,
                            scaling = settings.scaling,
                            position = settings.position
                        )

                        val pageInfo = PdfDocument.PageInfo.Builder(pageWidthPt, pageHeightPt, ++outPageIndex).create()
                        val outPage = outDoc.startPage(pageInfo)
                        val canvas = outPage.canvas
                        canvas.drawColor(Color.WHITE)
                        canvas.save()
                        canvas.clipRect(
                            mlPt.coerceAtLeast(0f),
                            mtPt.coerceAtLeast(0f),
                            (pageWidthPt - mrPt).coerceAtLeast(mlPt + 1f),
                            (pageHeightPt - mbPt).coerceAtLeast(mtPt + 1f)
                        )
                        val destRect = RectF(placement.left, placement.top, placement.right, placement.bottom)
                        canvas.drawBitmap(bitmap, null, destRect, paint)
                        canvas.restore()
                        outDoc.finishPage(outPage)
                    } finally {
                        if (bitmap != null && !bitmap.isRecycled) bitmap.recycle()
                        srcPage.close()
                    }
                }
            }

            FileOutputStream(outputPdf).use { out ->
                outDoc.writeTo(out)
            }
            return outPageIndex
        } finally {
            outDoc.close()
            renderer.close()
            pfd.close()
        }
    }

    /**
     * Renders every page of a print-ready PDF into high-DPI RGB JPEG files for IPP printers
     * that advertise `image/jpeg` without `application/pdf`.
     */
    fun renderPdfToJpegPages(
        pdfFile: File,
        outputDir: File,
        settings: DirectPrintJobSettings
    ): List<File> {
        val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(pfd)
        val files = mutableListOf<File>()
        val jpegQuality = when (settings.quality) {
            DirectPrintQuality.DRAFT -> 80
            DirectPrintQuality.NORMAL -> 88
            DirectPrintQuality.HIGH -> 94
            DirectPrintQuality.BEST -> 98
        }
        try {
            val dpiScale = settings.quality.renderDpi / 72.0f
            for (i in 0 until renderer.pageCount) {
                val page = renderer.openPage(i)
                var bitmap: Bitmap? = null
                try {
                    var w = (page.width * dpiScale).roundToInt().coerceAtLeast(64)
                    var h = (page.height * dpiScale).roundToInt().coerceAtLeast(64)
                    val maxSide = max(w, h)
                    if (maxSide > MAX_RENDER_SIDE_PX) {
                        val clamp = MAX_RENDER_SIDE_PX.toFloat() / maxSide.toFloat()
                        w = (w * clamp).roundToInt().coerceAtLeast(64)
                        h = (h * clamp).roundToInt().coerceAtLeast(64)
                    }
                    bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bitmap)
                    canvas.drawColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                    val outFile = File(outputDir, "ipp_page_${System.currentTimeMillis()}_${i + 1}.jpg")
                    FileOutputStream(outFile).use { fos ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, fos)
                    }
                    files.add(outFile)
                } finally {
                    if (bitmap != null && !bitmap.isRecycled) bitmap.recycle()
                    page.close()
                }
            }
            return files
        } finally {
            renderer.close()
            pfd.close()
        }
    }

    private fun buildPrintColorMatrix(
        colorMode: DirectPrintColorMode,
        quality: DirectPrintQuality
    ): ColorMatrix? {
        if (colorMode == DirectPrintColorMode.COLOR && !quality.isInkSave) return null
        val cm = ColorMatrix()
        if (colorMode == DirectPrintColorMode.MONOCHROME) {
            val gray = ColorMatrix()
            gray.setSaturation(0f)
            cm.postConcat(gray)
        }
        if (quality.isInkSave) {
            // Subtle lighter contrast to reduce ink consumption on Draft mode.
            val c = 0.88f
            val lift = 22f
            val inkSave = ColorMatrix(
                floatArrayOf(
                    c, 0f, 0f, 0f, lift,
                    0f, c, 0f, 0f, lift,
                    0f, 0f, c, 0f, lift,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            cm.postConcat(inkSave)
        }
        return cm
    }
}
