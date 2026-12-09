package com.example.core.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.core.layout.SheetLayoutResult
import com.example.core.model.CalibrationProfile
import com.example.core.model.CustomerPhotoItem
import com.example.core.model.PrintSheetConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ExportFormat(val extension: String, val mimeType: String, val label: String) {
    PDF("pdf", "application/pdf", "Multi-Page PDF"),
    JPG("jpg", "image/jpeg", "300 DPI JPG"),
    PNG("png", "image/png", "300 DPI PNG")
}

data class ExportOutcome(
    val format: ExportFormat,
    val localFiles: List<File>,
    val shareUris: List<Uri>,
    val savedLocationDescription: String,
    val pageCount: Int
)

class SheetExportManager(private val context: Context) {

    private val exportsDir: File
        get() = File(context.filesDir, "exports").apply { if (!exists()) mkdirs() }

    private fun timestamp(): String =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

    suspend fun exportPdf(
        layout: SheetLayoutResult,
        config: PrintSheetConfig,
        customersById: Map<String, CustomerPhotoItem>,
        calibration: CalibrationProfile?,
        saveToPublicDownloads: Boolean = true
    ): Result<ExportOutcome> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "SmartIDPrint_${timestamp()}.pdf"
            val localFile = File(exportsDir, fileName)
            val meta = SheetRenderer.writeMultiPagePdf(
                outputFile = localFile,
                layout = layout,
                config = config,
                customersById = customersById,
                calibration = calibration
            )

            var locationDesc = "App Exports/${localFile.name}"
            if (saveToPublicDownloads) {
                val savedUri = saveFileToDownloads(localFile, fileName, ExportFormat.PDF.mimeType)
                if (savedUri != null) {
                    locationDesc = "Downloads/SmartIDPrint/$fileName"
                }
            }

            val shareUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                localFile
            )

            ExportOutcome(
                format = ExportFormat.PDF,
                localFiles = listOf(localFile),
                shareUris = listOf(shareUri),
                savedLocationDescription = locationDesc,
                pageCount = meta.pageCount
            )
        }
    }

    suspend fun exportRasterImages(
        format: ExportFormat,
        layout: SheetLayoutResult,
        config: PrintSheetConfig,
        customersById: Map<String, CustomerPhotoItem>,
        calibration: CalibrationProfile?,
        saveToGallery: Boolean = true
    ): Result<ExportOutcome> = withContext(Dispatchers.IO) {
        runCatching {
            require(format == ExportFormat.JPG || format == ExportFormat.PNG)
            require(layout.isValid && layout.pages.isNotEmpty()) {
                layout.errorMessage ?: "No sheet pages to export."
            }

            val stamp = timestamp()
            val files = mutableListOf<File>()
            val uris = mutableListOf<Uri>()
            var savedToPicturesCount = 0

            for (page in layout.pages) {
                val bitmap = SheetRenderer.renderPageBitmap(
                    page = page,
                    config = config,
                    customersById = customersById,
                    dpi = config.exportDpi,
                    calibration = calibration
                )
                val suffix = if (layout.pages.size > 1) "_P${page.pageIndex + 1}" else ""
                val fileName = "SmartIDPrint_${stamp}${suffix}.${format.extension}"
                val localFile = File(exportsDir, fileName)

                try {
                    FileOutputStream(localFile).use { out ->
                        val compressFormat = if (format == ExportFormat.PNG) {
                            Bitmap.CompressFormat.PNG
                        } else {
                            Bitmap.CompressFormat.JPEG
                        }
                        val quality = if (format == ExportFormat.PNG) 100 else 96
                        bitmap.compress(compressFormat, quality, out)
                    }
                } finally {
                    bitmap.recycle()
                }

                if (saveToGallery) {
                    if (saveImageToPictures(localFile, fileName, format.mimeType) != null) {
                        savedToPicturesCount++
                    }
                }

                files.add(localFile)
                uris.add(
                    FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        localFile
                    )
                )
            }

            val desc = if (savedToPicturesCount > 0) {
                "Pictures/SmartIDPrint (${files.size} ${if (files.size == 1) "sheet" else "sheets"} @ ${config.exportDpi} DPI)"
            } else {
                "Saved ${files.size} ${format.label} file(s) ready to share"
            }

            ExportOutcome(
                format = format,
                localFiles = files,
                shareUris = uris,
                savedLocationDescription = desc,
                pageCount = layout.pages.size
            )
        }
    }

    fun buildShareIntent(outcome: ExportOutcome): Intent {
        val intent = if (outcome.shareUris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = outcome.format.mimeType
                putExtra(Intent.EXTRA_STREAM, outcome.shareUris.first())
                putExtra(Intent.EXTRA_SUBJECT, "Smart ID Print — Passport Photo Sheet")
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = outcome.format.mimeType
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(outcome.shareUris))
                putExtra(Intent.EXTRA_SUBJECT, "Smart ID Print — ${outcome.pageCount} Photo Sheets")
            }
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return Intent.createChooser(intent, "Share Passport Photo Sheet")
    }

    private fun saveFileToDownloads(source: File, fileName: String, mimeType: String): Uri? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/SmartIDPrint")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(source).use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } else {
                null
            }
        }.getOrNull()
    }

    private fun saveImageToPictures(source: File, fileName: String, mimeType: String): Uri? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/SmartIDPrint")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(source).use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } else {
                null
            }
        }.getOrNull()
    }
}
