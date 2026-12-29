package com.example.core.scanner

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import com.example.core.export.ExportFormat
import com.example.core.export.ExportOutcome
import com.example.core.export.PdfDocumentMeta
import com.example.core.imaging.PhotoEditProcessor
import com.example.core.model.PageOrientation
import com.example.core.model.PaperSizePreset
import com.example.core.print.PrintJobProcessor
import com.example.core.print.PrintSettings
import com.example.core.units.UnitConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Shared millimeter-accurate renderer, exporter (PDF / 300 DPI JPG / 300 DPI PNG),
 * and Android PrintManager integration for Combined Document Sheets.
 */
object DocumentSheetRenderer {

    fun computePdfPageSizePt(pageWidthMm: Double, pageHeightMm: Double): Pair<Int, Int> {
        val wPt = UnitConverter.mmToPdfPoints(pageWidthMm).roundToInt().coerceAtLeast(72)
        val hPt = UnitConverter.mmToPdfPoints(pageHeightMm).roundToInt().coerceAtLeast(72)
        return wPt to hPt
    }

    fun renderDocumentSheetBitmap(
        pageIndex: Int,
        result: DocumentCombineResult,
        config: DocumentSheetConfig,
        documentsById: Map<String, ScannedDocumentPage>,
        dpi: Int = config.exportDpi
    ): Bitmap {
        val pxW = UnitConverter.mmToPixelsInt(result.pageWidthMm, dpi.toDouble()).coerceAtLeast(100)
        val pxH = UnitConverter.mmToPixelsInt(result.pageHeightMm, dpi.toDouble()).coerceAtLeast(100)
        val unitsPerMm = dpi.toDouble() / UnitConverter.MM_PER_INCH

        val bitmap = Bitmap.createBitmap(pxW, pxH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val pagePlacements = result.placements
            .filter { it.pageIndex == pageIndex }
            .sortedBy { it.zIndex }

        val cache = mutableMapOf<String, Bitmap>()
        try {
            drawDocumentPlacementsOnCanvas(
                canvas = canvas,
                placements = pagePlacements,
                documentsById = documentsById,
                unitsPerMm = unitsPerMm,
                renderDpi = dpi,
                cache = cache
            )
        } finally {
            cache.values.forEach { if (!it.isRecycled) it.recycle() }
        }
        return bitmap
    }

    fun writeMultiPageDocumentPdf(
        outputFile: File,
        result: DocumentCombineResult,
        config: DocumentSheetConfig,
        documentsById: Map<String, ScannedDocumentPage>
    ): PdfDocumentMeta {
        require(result.isValid && result.totalPages > 0) {
            result.errorMessage ?: "No combined document pages to export."
        }
        val pdf = PdfDocument()
        val cache = mutableMapOf<String, Bitmap>()
        var lastW = 0
        var lastH = 0
        try {
            val unitsPerMm = UnitConverter.PDF_POINTS_PER_MM
            val (wPt, hPt) = computePdfPageSizePt(result.pageWidthMm, result.pageHeightMm)
            lastW = wPt
            lastH = hPt

            for (pageIndex in 0 until result.totalPages) {
                val pageInfo = PdfDocument.PageInfo.Builder(wPt, hPt, pageIndex + 1).create()
                val pdfPage = pdf.startPage(pageInfo)
                val canvas = pdfPage.canvas
                canvas.drawColor(Color.WHITE)

                val pagePlacements = result.placements
                    .filter { it.pageIndex == pageIndex }
                    .sortedBy { it.zIndex }

                drawDocumentPlacementsOnCanvas(
                    canvas = canvas,
                    placements = pagePlacements,
                    documentsById = documentsById,
                    unitsPerMm = unitsPerMm,
                    renderDpi = config.exportDpi,
                    cache = cache
                )
                pdf.finishPage(pdfPage)
            }

            outputFile.parentFile?.mkdirs()
            FileOutputStream(outputFile).use { pdf.writeTo(it) }
        } finally {
            pdf.close()
            cache.values.forEach { if (!it.isRecycled) it.recycle() }
        }
        return PdfDocumentMeta(outputFile, result.totalPages, lastW, lastH)
    }

    private fun drawDocumentPlacementsOnCanvas(
        canvas: Canvas,
        placements: List<DocumentPlacement>,
        documentsById: Map<String, ScannedDocumentPage>,
        unitsPerMm: Double,
        renderDpi: Int,
        cache: MutableMap<String, Bitmap>
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        for (p in placements) {
            val doc = documentsById[p.documentId] ?: continue
            val targetLongMm = max(p.widthMm, p.heightMm)
            val targetLongPx = UnitConverter.mmToPixelsInt(targetLongMm, renderDpi.toDouble())
                .coerceIn(300, 3200)
            val cacheKey = "${doc.id}_$targetLongPx"

            val docBmp = cache.getOrPut(cacheKey) {
                val raw = PhotoEditProcessor.decodeSampledBitmap(
                    doc.sourceImagePath,
                    maxDimensionPx = max(targetLongPx * 2, 2400)
                ) ?: return@getOrPut Bitmap.createBitmap(200, 280, Bitmap.Config.ARGB_8888).apply {
                    eraseColor(Color.LTGRAY)
                }
                try {
                    DocumentImageProcessor.renderScannedDocument(
                        source = raw,
                        page = doc,
                        maxLongEdgePx = targetLongPx
                    )
                } finally {
                    if (!raw.isRecycled) raw.recycle()
                }
            }

            val left = (p.xMm * unitsPerMm).toFloat()
            val top = (p.yMm * unitsPerMm).toFloat()
            val right = ((p.xMm + p.widthMm) * unitsPerMm).toFloat()
            val bottom = ((p.yMm + p.heightMm) * unitsPerMm).toFloat()
            val rect = RectF(left, top, right, bottom)

            canvas.save()
            if (kotlin.math.abs(p.rotationDegrees) > 0.05f) {
                canvas.rotate(p.rotationDegrees, rect.centerX(), rect.centerY())
            }
            canvas.drawBitmap(docBmp, null, rect, paint)
            canvas.restore()
        }
    }
}

class DocumentExportAndPrintManager(private val context: Context) {

    private val exportsDir: File
        get() = File(context.filesDir, "exports").apply { if (!exists()) mkdirs() }

    private fun stamp(): String = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

    suspend fun exportPdf(
        result: DocumentCombineResult,
        config: DocumentSheetConfig,
        documentsById: Map<String, ScannedDocumentPage>,
        saveToPublicDownloads: Boolean = true
    ): Result<ExportOutcome> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "SmartPrint_Doc_${stamp()}.pdf"
            val localFile = File(exportsDir, fileName)
            val meta = DocumentSheetRenderer.writeMultiPageDocumentPdf(
                outputFile = localFile,
                result = result,
                config = config,
                documentsById = documentsById
            )

            var desc = "App Exports/${localFile.name}"
            if (saveToPublicDownloads && saveToDownloads(localFile, fileName, ExportFormat.PDF.mimeType) != null) {
                desc = "Downloads/SmartPrint/$fileName"
            }

            val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", localFile)
            ExportOutcome(ExportFormat.PDF, listOf(localFile), listOf(shareUri), desc, meta.pageCount)
        }
    }

    suspend fun exportRaster(
        format: ExportFormat,
        result: DocumentCombineResult,
        config: DocumentSheetConfig,
        documentsById: Map<String, ScannedDocumentPage>,
        saveToGallery: Boolean = true
    ): Result<ExportOutcome> = withContext(Dispatchers.IO) {
        runCatching {
            require(format == ExportFormat.JPG || format == ExportFormat.PNG)
            require(result.isValid && result.totalPages > 0)

            val ts = stamp()
            val files = mutableListOf<File>()
            val uris = mutableListOf<Uri>()
            var savedCount = 0

            for (pageIndex in 0 until result.totalPages) {
                val bmp = DocumentSheetRenderer.renderDocumentSheetBitmap(
                    pageIndex = pageIndex,
                    result = result,
                    config = config,
                    documentsById = documentsById,
                    dpi = config.exportDpi
                )
                val suffix = if (result.totalPages > 1) "_P${pageIndex + 1}" else ""
                val fileName = "SmartPrint_Doc_${ts}${suffix}.${format.extension}"
                val localFile = File(exportsDir, fileName)
                try {
                    FileOutputStream(localFile).use { out ->
                        val cf = if (format == ExportFormat.PNG) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                        bmp.compress(cf, if (format == ExportFormat.PNG) 100 else 96, out)
                    }
                } finally {
                    bmp.recycle()
                }
                if (saveToGallery && saveToPictures(localFile, fileName, format.mimeType) != null) {
                    savedCount++
                }
                files.add(localFile)
                uris.add(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", localFile))
            }

            val desc = if (savedCount > 0) {
                "Pictures/SmartPrint (${files.size} sheet(s) @ ${config.exportDpi} DPI)"
            } else {
                "Saved ${files.size} ${format.label} sheet(s)"
            }
            ExportOutcome(format, files, uris, desc, result.totalPages)
        }
    }

    /** [activity] must be the foreground Activity: PrintManager.print() rejects any other context. */
    fun printCombinedDocuments(
        activity: Activity,
        jobName: String,
        result: DocumentCombineResult,
        config: DocumentSheetConfig,
        documentsById: Map<String, ScannedDocumentPage>,
        printSettings: PrintSettings? = null
    ): Result<Unit> = runCatching {
        require(result.isValid && result.totalPages > 0) { result.errorMessage ?: "No document pages to print." }
        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: error("Android Print Service is unavailable.")

        val attrs = if (printSettings != null) {
            printSettings.toPrintAttributes("doc")
        } else {
            val mediaSize = resolveMediaSize(config)
            PrintAttributes.Builder()
                .setMediaSize(mediaSize)
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                .setResolution(PrintAttributes.Resolution("doc_300", "300 DPI Document", 300, 300))
                .build()
        }

        val adapter = CombinedDocPrintAdapter(
            cacheDir = context.cacheDir,
            jobName = jobName,
            result = result,
            config = config,
            documentsById = documentsById,
            printSettings = printSettings
        )
        checkNotNull(printManager.print(jobName, adapter, attrs)) { "Android did not create a print job." }
        Unit
    }.onFailure { Log.e("DocumentPrintManager", "Could not start print job \"$jobName\"", it) }

    fun buildShareIntent(outcome: ExportOutcome): Intent {
        val intent = if (outcome.shareUris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = outcome.format.mimeType
                putExtra(Intent.EXTRA_STREAM, outcome.shareUris.first())
                putExtra(Intent.EXTRA_SUBJECT, "Smart Print — Combined Document Sheet")
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = outcome.format.mimeType
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(outcome.shareUris))
                putExtra(Intent.EXTRA_SUBJECT, "Smart Print — ${outcome.pageCount} Document Sheets")
            }
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return Intent.createChooser(intent, "Share Combined Document Sheet")
    }

    companion object {
        fun resolveMediaSize(config: DocumentSheetConfig): PrintAttributes.MediaSize {
            val base = when (config.paperPresetId) {
                PaperSizePreset.A4.id -> PrintAttributes.MediaSize.ISO_A4
                PaperSizePreset.US_LETTER.id -> PrintAttributes.MediaSize.NA_LETTER
                PaperSizePreset.PHOTO_4X6.id -> PrintAttributes.MediaSize.NA_INDEX_4X6
                PaperSizePreset.PHOTO_5X7.id -> PrintAttributes.MediaSize("SMART_PRINT_5X7", "5 × 7 in", 5000, 7000)
                else -> PrintAttributes.MediaSize(
                    "SMART_PRINT_DOC_CUSTOM",
                    "Custom Document Sheet",
                    UnitConverter.mmToMils(minOf(config.paperWidthMm, config.paperHeightMm)).coerceAtLeast(1000),
                    UnitConverter.mmToMils(maxOf(config.paperWidthMm, config.paperHeightMm)).coerceAtLeast(1000)
                )
            }
            return if (config.orientation == PageOrientation.LANDSCAPE) base.asLandscape() else base.asPortrait()
        }
    }

    private fun saveToDownloads(source: File, fileName: String, mimeType: String): Uri? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/SmartPrint")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out -> FileInputStream(source).use { it.copyTo(out) } }
            values.clear(); values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } else null
    }.getOrNull()

    private fun saveToPictures(source: File, fileName: String, mimeType: String): Uri? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/SmartPrint")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out -> FileInputStream(source).use { it.copyTo(out) } }
            values.clear(); values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } else null
    }.getOrNull()
}

private class CombinedDocPrintAdapter(
    private val cacheDir: File,
    private val jobName: String,
    private val result: DocumentCombineResult,
    private val config: DocumentSheetConfig,
    private val documentsById: Map<String, ScannedDocumentPage>,
    private val printSettings: PrintSettings?
) : PrintDocumentAdapter() {

    private var tempFile: File? = null
    private var processedFile: File? = null

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onLayoutCancelled(); return
        }
        val pageCount = if (printSettings != null) {
            PrintJobProcessor.computeOutputPageCount(result.totalPages, printSettings)
        } else {
            result.totalPages
        }
        val info = PrintDocumentInfo.Builder("$jobName.pdf")
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(pageCount.coerceAtLeast(1))
            .build()
        callback.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pages: Array<out PageRange>,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onWriteCancelled(); return
        }
        try {
            val file = File(cacheDir, "doc_print_${System.currentTimeMillis()}.pdf")
            DocumentSheetRenderer.writeMultiPageDocumentPdf(file, result, config, documentsById)
            tempFile = file

            val finalFile = if (printSettings != null) {
                val outPdf = File(cacheDir, "doc_print_processed_${System.currentTimeMillis()}.pdf")
                PrintJobProcessor.processPdf(file, outPdf, printSettings)
                processedFile = outPdf
                outPdf
            } else {
                file
            }

            FileInputStream(finalFile).use { input ->
                FileOutputStream(destination.fileDescriptor).use { output -> input.copyTo(output) }
            }
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: Exception) {
            Log.e("DocumentPrintManager", "Failed to render combined document", e)
            callback.onWriteFailed(e.message ?: "Failed to prepare combined document for printing.")
        }
    }

    override fun onFinish() {
        tempFile?.delete()
        tempFile = null
        processedFile?.delete()
        processedFile = null
    }
}
