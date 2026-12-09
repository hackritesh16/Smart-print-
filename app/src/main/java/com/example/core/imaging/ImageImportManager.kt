package com.example.core.imaging

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.core.model.EffectiveDpiReport
import com.example.core.model.QualityLevel
import com.example.core.units.UnitConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.min
import kotlin.math.roundToInt

data class ImportedImageResult(
    val localFilePath: String,
    val widthPx: Int,
    val heightPx: Int
)

class ImageImportManager(private val context: Context) {

    private val photosDir: File
        get() = File(context.filesDir, "photos").apply { if (!exists()) mkdirs() }

    private val cameraDir: File
        get() = File(context.cacheDir, "camera").apply { if (!exists()) mkdirs() }

    fun createCameraCaptureUri(): Pair<Uri, File> {
        val file = File(cameraDir, "capture_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return uri to file
    }

    /**
     * Imports a photo URI (Gallery, Files, Camera, or WhatsApp Share) into private app storage.
     * Preserves original quality and normalizes EXIF orientation so the photo renders upright.
     */
    suspend fun importFromUri(uri: Uri): Result<ImportedImageResult> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val mime = resolver.getType(uri)?.lowercase() ?: ""
            val ext = when {
                mime.contains("png") -> "png"
                mime.contains("webp") -> "webp"
                else -> "jpg"
            }

            // Copy raw stream first so we can reliably inspect EXIF and decode without re-opening URI
            val tempFile = File(cameraDir, "import_tmp_${UUID.randomUUID()}.$ext")
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            } ?: error("Unable to open selected image.")

            val orientation = try {
                ExifInterface(tempFile.absolutePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } catch (_: Exception) {
                ExifInterface.ORIENTATION_NORMAL
            }

            val destFile = File(photosDir, "id_photo_${UUID.randomUUID()}.$ext")

            // Decode bounds first
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tempFile.absolutePath, bounds)
            require(bounds.outWidth > 0 && bounds.outHeight > 0) {
                "Selected file is not a supported image format (JPEG, PNG, or WebP)."
            }

            if (orientation == ExifInterface.ORIENTATION_NORMAL ||
                orientation == ExifInterface.ORIENTATION_UNDEFINED
            ) {
                // Keep exact original file bytes without re-compression
                tempFile.copyTo(destFile, overwrite = true)
                tempFile.delete()
                ImportedImageResult(
                    localFilePath = destFile.absolutePath,
                    widthPx = bounds.outWidth,
                    heightPx = bounds.outHeight
                )
            } else {
                // Apply EXIF rotation once at max quality and save
                val sampleSize = computeSafeSampleSize(bounds.outWidth, bounds.outHeight, 4096)
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val rawBitmap = BitmapFactory.decodeFile(tempFile.absolutePath, decodeOpts)
                    ?: error("Could not decode image.")
                val rotated = applyExifTransform(rawBitmap, orientation)
                if (rotated !== rawBitmap) rawBitmap.recycle()

                FileOutputStream(destFile).use { out ->
                    val format = if (ext == "png") Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                    rotated.compress(format, 98, out)
                }
                val finalW = rotated.width
                val finalH = rotated.height
                rotated.recycle()
                tempFile.delete()

                ImportedImageResult(
                    localFilePath = destFile.absolutePath,
                    widthPx = finalW,
                    heightPx = finalH
                )
            }
        }
    }

    fun deleteLocalPhoto(path: String) {
        runCatching {
            val file = File(path)
            if (file.exists() && file.absolutePath.startsWith(photosDir.absolutePath)) {
                file.delete()
            }
        }
    }

    fun clearUnusedPhotos(referencedPaths: Set<String>) {
        runCatching {
            photosDir.listFiles()?.forEach { file ->
                if (file.absolutePath !in referencedPaths) {
                    file.delete()
                }
            }
        }
    }

    companion object {
        fun computeSafeSampleSize(width: Int, height: Int, maxDim: Int): Int {
            var sample = 1
            var w = width
            var h = height
            while (w > maxDim || h > maxDim) {
                sample *= 2
                w /= 2
                h /= 2
            }
            return sample
        }

        fun calculateEffectiveDpi(
            sourceWidthPx: Int,
            sourceHeightPx: Int,
            targetWidthMm: Double,
            targetHeightMm: Double,
            zoom: Float = 1.0f
        ): EffectiveDpiReport {
            if (sourceWidthPx <= 0 || sourceHeightPx <= 0 || targetWidthMm <= 0 || targetHeightMm <= 0) {
                return EffectiveDpiReport(
                    effectiveDpi = 0,
                    level = QualityLevel.LOW,
                    warningMessage = "Image resolution unavailable."
                )
            }

            // Compute crop box dimensions inside source image matching target aspect ratio
            val targetAspect = targetWidthMm / targetHeightMm
            val sourceAspect = sourceWidthPx.toDouble() / sourceHeightPx.toDouble()

            val croppedW: Double
            val croppedH: Double
            if (sourceAspect > targetAspect) {
                croppedH = sourceHeightPx.toDouble() / zoom.coerceAtLeast(1f)
                croppedW = croppedH * targetAspect
            } else {
                croppedW = sourceWidthPx.toDouble() / zoom.coerceAtLeast(1f)
                croppedH = croppedW / targetAspect
            }

            val dpiX = croppedW / (targetWidthMm / UnitConverter.MM_PER_INCH)
            val dpiY = croppedH / (targetHeightMm / UnitConverter.MM_PER_INCH)
            val effectiveDpi = min(dpiX, dpiY).roundToInt().coerceAtLeast(1)

            val level = when {
                effectiveDpi >= 300 -> QualityLevel.EXCELLENT
                effectiveDpi >= 200 -> QualityLevel.GOOD
                else -> QualityLevel.LOW
            }

            val warning = when (level) {
                QualityLevel.EXCELLENT -> null
                QualityLevel.GOOD -> "Effective resolution is $effectiveDpi DPI. Acceptable for small ID prints, though 300+ DPI is ideal."
                QualityLevel.LOW -> "Low resolution ($effectiveDpi DPI). Printing at this size or zoom level may appear blurry. Use a higher-resolution original photo."
            }

            return EffectiveDpiReport(
                effectiveDpi = effectiveDpi,
                level = level,
                warningMessage = warning
            )
        }

        private fun applyExifTransform(bitmap: Bitmap, orientation: Int): Bitmap {
            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> {
                    matrix.postRotate(90f)
                    matrix.postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_TRANSVERSE -> {
                    matrix.postRotate(270f)
                    matrix.postScale(-1f, 1f)
                }
                else -> return bitmap
            }
            return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }
    }
}
