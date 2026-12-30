package com.example.core.export

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import com.example.core.imaging.PhotoEditProcessor
import com.example.core.layout.CuttingGuideGeometry
import com.example.core.layout.LayoutPage
import com.example.core.layout.PlacedPhotoSlot
import com.example.core.layout.SheetLayoutResult
import com.example.core.model.BorderMode
import com.example.core.model.CalibrationProfile
import com.example.core.model.CustomerPhotoItem
import com.example.core.model.CuttingLineStyle
import com.example.core.model.PrintSheetConfig
import com.example.core.units.UnitConverter
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Shared physical-geometry renderer used for 300 DPI JPG/PNG raster sheets,
 * exact-scale multi-page PDFs (72/25.4 pt/mm), Android Printing, and Calibration test sheets.
 */
object SheetRenderer {

    /**
     * Renders a single page as a high-resolution 300 DPI Bitmap (or preview DPI bitmap).
     */
    fun renderPageBitmap(
        page: LayoutPage,
        config: PrintSheetConfig,
        customersById: Map<String, CustomerPhotoItem>,
        dpi: Int = config.exportDpi,
        calibration: CalibrationProfile? = null
    ): Bitmap {
        val pxW = UnitConverter.mmToPixelsInt(page.pageWidthMm, dpi.toDouble()).coerceAtLeast(100)
        val pxH = UnitConverter.mmToPixelsInt(page.pageHeightMm, dpi.toDouble()).coerceAtLeast(100)
        val unitsPerMm = dpi.toDouble() / UnitConverter.MM_PER_INCH

        val bitmap = Bitmap.createBitmap(pxW, pxH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val photoCache = mutableMapOf<String, Bitmap>()
        try {
            drawPageOnCanvas(
                canvas = canvas,
                page = page,
                config = config,
                customersById = customersById,
                unitsPerMm = unitsPerMm,
                photoRenderDpi = dpi,
                calibration = calibration,
                photoCache = photoCache
            )
        } finally {
            photoCache.values.forEach { if (!it.isRecycled) it.recycle() }
        }
        return bitmap
    }

    fun computePdfPageSizePt(pageWidthMm: Double, pageHeightMm: Double): Pair<Int, Int> {
        val pageWidthPt = UnitConverter.mmToPdfPoints(pageWidthMm).roundToInt().coerceAtLeast(72)
        val pageHeightPt = UnitConverter.mmToPdfPoints(pageHeightMm).roundToInt().coerceAtLeast(72)
        return pageWidthPt to pageHeightPt
    }

    /**
     * Generates a multi-page PDF document with exact physical page sizes in PDF points (72/25.4 pt/mm)
     * and embedded 300 DPI cropped customer images.
     */
    fun writeMultiPagePdf(
        outputFile: File,
        layout: SheetLayoutResult,
        config: PrintSheetConfig,
        customersById: Map<String, CustomerPhotoItem>,
        calibration: CalibrationProfile? = null
    ): PdfDocumentMeta {
        require(layout.isValid && layout.pages.isNotEmpty()) {
            layout.errorMessage ?: "No pages available to export."
        }

        val pdf = PdfDocument()
        val photoCache = mutableMapOf<String, Bitmap>()
        var lastPageWidthPt = 0
        var lastPageHeightPt = 0

        try {
            val unitsPerMm = UnitConverter.PDF_POINTS_PER_MM
            for (page in layout.pages) {
                val (pageWidthPt, pageHeightPt) = computePdfPageSizePt(page.pageWidthMm, page.pageHeightMm)
                lastPageWidthPt = pageWidthPt
                lastPageHeightPt = pageHeightPt

                val pageInfo = PdfDocument.PageInfo.Builder(
                    pageWidthPt,
                    pageHeightPt,
                    page.pageIndex + 1
                ).create()

                val pdfPage = pdf.startPage(pageInfo)
                val canvas = pdfPage.canvas
                canvas.drawColor(Color.WHITE)

                drawPageOnCanvas(
                    canvas = canvas,
                    page = page,
                    config = config,
                    customersById = customersById,
                    unitsPerMm = unitsPerMm,
                    photoRenderDpi = config.exportDpi,
                    calibration = calibration,
                    photoCache = photoCache
                )
                pdf.finishPage(pdfPage)
            }

            outputFile.parentFile?.mkdirs()
            FileOutputStream(outputFile).use { out ->
                pdf.writeTo(out)
            }
        } finally {
            pdf.close()
            photoCache.values.forEach { if (!it.isRecycled) it.recycle() }
        }

        return PdfDocumentMeta(
            file = outputFile,
            pageCount = layout.pages.size,
            pageWidthPoints = lastPageWidthPt,
            pageHeightPoints = lastPageHeightPt
        )
    }

    /**
     * Generates a physical calibration test sheet PDF with reference ruler lines and a 35x45 mm verification box.
     */
    fun writeCalibrationTestPdf(
        outputFile: File,
        paperWidthMm: Double,
        paperHeightMm: Double,
        printerName: String,
        referenceLengthMm: Double = 100.0
    ): File {
        val pdf = PdfDocument()
        try {
            val unitsPerMm = UnitConverter.PDF_POINTS_PER_MM
            val pageWidthPt = UnitConverter.mmToPdfPoints(paperWidthMm).roundToInt().coerceAtLeast(144)
            val pageHeightPt = UnitConverter.mmToPdfPoints(paperHeightMm).roundToInt().coerceAtLeast(144)
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidthPt, pageHeightPt, 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            fun mm(v: Double): Float = (v * unitsPerMm).toFloat()

            // Choose reference length that fits cleanly on paper (e.g., 80 mm on 4x6, 100 mm on A4)
            val actualRef = min(referenceLengthMm, min(paperWidthMm, paperHeightMm) - 24.0)
                .coerceAtLeast(50.0)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F2A4A")
                textSize = mm(4.0)
                isFakeBoldText = true
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#334155")
                textSize = mm(2.6)
            }
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F2A4A")
                style = Paint.Style.STROKE
                strokeWidth = mm(0.35)
            }
            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0061A4")
                style = Paint.Style.STROKE
                strokeWidth = mm(0.35)
            }

            val margin = 10.0
            canvas.drawText("SMART ID PRINT — CALIBRATION TEST SHEET", mm(margin), mm(margin + 4.0), titlePaint)
            canvas.drawText(
                "Printer: $printerName  |  Print at 100% / Actual Size (Disable Fit-to-Page)",
                mm(margin),
                mm(margin + 8.5),
                bodyPaint
            )

            // Draw reference X/Y square
            val boxLeft = (paperWidthMm - actualRef) / 2.0
            val boxTop = margin + 14.0
            val rect = RectF(mm(boxLeft), mm(boxTop), mm(boxLeft + actualRef), mm(boxTop + actualRef))
            canvas.drawRect(rect, linePaint)

            // Tick marks every 10 mm along top and left edges
            var tick = 0.0
            while (tick <= actualRef + 0.01) {
                val tickLen = if (tick.roundToInt() % 50 == 0) 3.5 else 2.0
                canvas.drawLine(mm(boxLeft + tick), mm(boxTop), mm(boxLeft + tick), mm(boxTop + tickLen), linePaint)
                canvas.drawLine(mm(boxLeft), mm(boxTop + tick), mm(boxLeft + tickLen), mm(boxTop + tick), linePaint)
                tick += 10.0
            }

            // Center crosshair and dimension labels
            canvas.drawText(
                "Measure Horizontal (X): Expected ${actualRef.roundToInt()} mm",
                mm(boxLeft + 5.0),
                mm(boxTop + 10.0),
                bodyPaint
            )
            canvas.drawText(
                "Measure Vertical (Y): Expected ${actualRef.roundToInt()} mm",
                mm(boxLeft + 5.0),
                mm(boxTop + 15.0),
                bodyPaint
            )

            // Draw a 35 x 45 mm passport reference box inside
            val idLeft = boxLeft + (actualRef - 35.0) / 2.0
            val idTop = boxTop + (actualRef - 45.0) / 2.0 + 4.0
            if (idTop + 45.0 <= boxTop + actualRef - 2.0) {
                canvas.drawRect(
                    RectF(mm(idLeft), mm(idTop), mm(idLeft + 35.0), mm(idTop + 45.0)),
                    accentPaint
                )
                canvas.drawText(
                    "35 × 45 mm Check",
                    mm(idLeft + 3.0),
                    mm(idTop + 23.0),
                    bodyPaint
                )
            }

            pdf.finishPage(page)
            outputFile.parentFile?.mkdirs()
            FileOutputStream(outputFile).use { out -> pdf.writeTo(out) }
        } finally {
            pdf.close()
        }
        return outputFile
    }

    private fun drawPageOnCanvas(
        canvas: Canvas,
        page: LayoutPage,
        config: PrintSheetConfig,
        customersById: Map<String, CustomerPhotoItem>,
        unitsPerMm: Double,
        photoRenderDpi: Int,
        calibration: CalibrationProfile?,
        photoCache: MutableMap<String, Bitmap>
    ) {
        canvas.save()

        // Apply printer calibration without altering logical user dimensions
        if (calibration != null && calibration.isActive && calibration.isCalibrated) {
            val centerX = (page.pageWidthMm * unitsPerMm / 2.0).toFloat()
            val centerY = (page.pageHeightMm * unitsPerMm / 2.0).toFloat()
            canvas.translate(
                (calibration.offsetXMm * unitsPerMm).toFloat(),
                (calibration.offsetYMm * unitsPerMm).toFloat()
            )
            canvas.scale(
                calibration.scaleX.toFloat(),
                calibration.scaleY.toFloat(),
                centerX,
                centerY
            )
        }

        val border = config.border
        val guides = config.cuttingGuides

        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = border.colorArgb.toInt()
            style = Paint.Style.STROKE
            strokeWidth = (border.thicknessMm * unitsPerMm).toFloat()
        }
        val outsideBorderFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = border.colorArgb.toInt()
            style = Paint.Style.FILL
        }
        val guideStrokePx = (guides.strokeWidthMm * unitsPerMm).toFloat().coerceAtLeast(0.5f)
        val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = guides.colorArgb.toInt()
            style = Paint.Style.STROKE
            strokeWidth = guideStrokePx
            pathEffect = when (guides.lineStyle) {
                CuttingLineStyle.SOLID -> null
                CuttingLineStyle.DASHED -> DashPathEffect(
                    floatArrayOf((2.2 * unitsPerMm).toFloat(), (1.4 * unitsPerMm).toFloat()),
                    0f
                )
                CuttingLineStyle.DOTTED -> DashPathEffect(
                    floatArrayOf(guideStrokePx.coerceAtLeast(1f), (1.2 * unitsPerMm).toFloat()),
                    0f
                )
            }
        }

        for (slot in page.slots) {
            val customer = customersById[slot.customerId] ?: continue

            val outerRect = RectF(
                (slot.outerXMm * unitsPerMm).toFloat(),
                (slot.outerYMm * unitsPerMm).toFloat(),
                ((slot.outerXMm + slot.outerWidthMm) * unitsPerMm).toFloat(),
                ((slot.outerYMm + slot.outerHeightMm) * unitsPerMm).toFloat()
            )
            val photoRect = RectF(
                (slot.photoXMm * unitsPerMm).toFloat(),
                (slot.photoYMm * unitsPerMm).toFloat(),
                ((slot.photoXMm + slot.photoWidthMm) * unitsPerMm).toFloat(),
                ((slot.photoYMm + slot.photoHeightMm) * unitsPerMm).toFloat()
            )
            val cornerRadius = if (border.enabled && border.roundedCorners) {
                (border.cornerRadiusMm * unitsPerMm).toFloat()
            } else {
                0f
            }

            // 1. Outside border background frame (adds extra occupied dimensions)
            if (border.enabled && border.mode == BorderMode.OUTSIDE && border.thicknessMm > 0.0) {
                if (cornerRadius > 0f) {
                    canvas.drawRoundRect(outerRect, cornerRadius, cornerRadius, outsideBorderFillPaint)
                } else {
                    canvas.drawRect(outerRect, outsideBorderFillPaint)
                }
            }

            // 2. Render cropped & color-corrected customer photo at exact target DPI
            val logicalW = if (slot.rotated90) slot.photoHeightMm else slot.photoWidthMm
            val logicalH = if (slot.rotated90) slot.photoWidthMm else slot.photoHeightMm
            val cacheKey = "${customer.id}_${logicalW}_${logicalH}_${slot.rotated90}_$photoRenderDpi"
            val slotBitmap = photoCache.getOrPut(cacheKey) {
                buildSlotBitmap(
                    customer = customer,
                    logicalPhotoWidthMm = logicalW,
                    logicalPhotoHeightMm = logicalH,
                    rotated90 = slot.rotated90,
                    dpi = photoRenderDpi
                )
            }

            canvas.save()
            if (cornerRadius > 0f) {
                val clipPath = Path().apply {
                    addRoundRect(photoRect, cornerRadius, cornerRadius, Path.Direction.CW)
                }
                canvas.clipPath(clipPath)
            } else {
                canvas.clipRect(photoRect)
            }
            canvas.drawBitmap(slotBitmap, null, photoRect, bitmapPaint)
            canvas.restore()

            // 3. Inside border stroke (stays strictly within exact photo dimensions)
            if (border.enabled && border.mode == BorderMode.INSIDE && border.thicknessMm > 0.0) {
                val halfStroke = borderPaint.strokeWidth / 2f
                val strokeRect = RectF(
                    photoRect.left + halfStroke,
                    photoRect.top + halfStroke,
                    photoRect.right - halfStroke,
                    photoRect.bottom - halfStroke
                )
                if (cornerRadius > 0f) {
                    canvas.drawRoundRect(strokeRect, cornerRadius, cornerRadius, borderPaint)
                } else {
                    canvas.drawRect(strokeRect, borderPaint)
                }
            }
        }

        // 4. Cutting guides (Original, Center-Gap, or Exact-Size Trim) via unified millimeter geometry
        if (guides.enabled) {
            val guidePlan = CuttingGuideGeometry.computeForPage(page, config)
            for (seg in guidePlan.segments) {
                canvas.drawLine(
                    (seg.x1Mm * unitsPerMm).toFloat(),
                    (seg.y1Mm * unitsPerMm).toFloat(),
                    (seg.x2Mm * unitsPerMm).toFloat(),
                    (seg.y2Mm * unitsPerMm).toFloat(),
                    guidePaint
                )
            }
        }

        canvas.restore()
    }

    private fun buildSlotBitmap(
        customer: CustomerPhotoItem,
        logicalPhotoWidthMm: Double,
        logicalPhotoHeightMm: Double,
        rotated90: Boolean,
        dpi: Int
    ): Bitmap {
        val targetW = UnitConverter.mmToPixelsInt(logicalPhotoWidthMm, dpi.toDouble()).coerceIn(64, 3000)
        val targetH = UnitConverter.mmToPixelsInt(logicalPhotoHeightMm, dpi.toDouble()).coerceIn(64, 3000)

        val source = PhotoEditProcessor.decodeSampledBitmap(
            filePath = customer.imagePath,
            maxDimensionPx = maxOf(targetW, targetH) * 2
        ) ?: return Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.LTGRAY)
        }

        val cropped = try {
            PhotoEditProcessor.renderEditedPhoto(
                source = source,
                outputWidthPx = targetW,
                outputHeightPx = targetH,
                params = customer.editParams,
                imagePath = customer.imagePath
            )
        } finally {
            if (!source.isRecycled) source.recycle()
        }

        if (!rotated90) return cropped

        val matrix = Matrix().apply { postRotate(90f) }
        val rotated = Bitmap.createBitmap(cropped, 0, 0, cropped.width, cropped.height, matrix, true)
        cropped.recycle()
        return rotated
    }

    private fun drawCornerCuttingGuides(
        canvas: Canvas,
        rect: RectF,
        markLen: Float,
        offset: Float,
        paint: Paint
    ) {
        // Top-left
        canvas.drawLine(rect.left - offset - markLen, rect.top, rect.left - offset, rect.top, paint)
        canvas.drawLine(rect.left, rect.top - offset - markLen, rect.left, rect.top - offset, paint)
        // Top-right
        canvas.drawLine(rect.right + offset, rect.top, rect.right + offset + markLen, rect.top, paint)
        canvas.drawLine(rect.right, rect.top - offset - markLen, rect.right, rect.top - offset, paint)
        // Bottom-left
        canvas.drawLine(rect.left - offset - markLen, rect.bottom, rect.left - offset, rect.bottom, paint)
        canvas.drawLine(rect.left, rect.bottom + offset, rect.left, rect.bottom + offset + markLen, paint)
        // Bottom-right
        canvas.drawLine(rect.right + offset, rect.bottom, rect.right + offset + markLen, rect.bottom, paint)
        canvas.drawLine(rect.right, rect.bottom + offset, rect.right, rect.bottom + offset + markLen, paint)
    }
}

data class PdfDocumentMeta(
    val file: File,
    val pageCount: Int,
    val pageWidthPoints: Int,
    val pageHeightPoints: Int
)
