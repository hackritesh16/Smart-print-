package com.example.core.imaging

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import android.util.LruCache
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.ByteBufferExtractor
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.imagesegmenter.ImageSegmenter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteOrder

/**
 * 100% offline on-device AI portrait segmentation powered by Google MediaPipe Tasks Vision
 * and the bundled `selfie_segmenter.tflite` model (no internet required).
 *
 * Features:
 * - Lazy Application-scoped singleton (zero Activity leaks).
 * - LRU mask cache keyed by filePath + lastModified + fileSize (color & edge adjustments
 *   never re-run AI inference!).
 * - High-quality bilinear upsampling + smoothstep feathering + halo decontamination via
 *   [AiBackgroundRefiner].
 */
object OfflineAiBackgroundRemover {

    private const val TAG = "OfflineAiBgRemover"
    private const val MODEL_ASSET_PATH = "selfie_segmenter.tflite"
    private const val MODEL_INPUT_MAX_SIDE = 512

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var segmenter: ImageSegmenter? = null

    private val initLock = Any()
    private val inferenceLock = Any()

    // Caches up to 10 segmentation masks (~256KB each float array = ~2.5MB total RAM).
    private val maskCache = LruCache<String, SegmentationMask>(10)

    fun ensureInitialized(context: Context) {
        if (appContext == null) {
            synchronized(initLock) {
                if (appContext == null) {
                    appContext = context.applicationContext
                }
            }
        }
    }

    private fun getOrCreateSegmenter(): ImageSegmenter? {
        segmenter?.let { return it }
        val ctx = appContext ?: return null
        return synchronized(initLock) {
            segmenter?.let { return@synchronized it }
            runCatching {
                val baseOptions = BaseOptions.builder()
                    .setModelAssetPath(MODEL_ASSET_PATH)
                    .setDelegate(Delegate.CPU)
                    .build()
                val options = ImageSegmenter.ImageSegmenterOptions.builder()
                    .setBaseOptions(baseOptions)
                    .setRunningMode(RunningMode.IMAGE)
                    .setOutputCategoryMask(false)
                    .setOutputConfidenceMasks(true)
                    .build()
                ImageSegmenter.createFromOptions(ctx, options).also {
                    segmenter = it
                }
            }.onFailure { err ->
                Log.e(TAG, "Failed to initialize MediaPipe offline segmenter", err)
            }.getOrNull()
        }
    }

    private fun cacheKey(filePath: String): String {
        val file = File(filePath)
        val stamp = if (file.exists()) "${file.lastModified()}_${file.length()}" else "mem"
        return "$filePath|$stamp"
    }

    fun getCachedMask(filePath: String): SegmentationMask? {
        return synchronized(maskCache) { maskCache.get(cacheKey(filePath)) }
    }

    /**
     * Runs offline AI segmentation asynchronously (or returns cached mask instantly).
     */
    suspend fun segmentPhoto(
        context: Context,
        filePath: String,
        source: Bitmap
    ): Result<SegmentationMask> = withContext(Dispatchers.Default) {
        ensureInitialized(context)
        runCatching {
            getOrComputeMaskBlocking(filePath, source)
                ?: error("Offline AI segmentation model unavailable on this device.")
        }
    }

    /**
     * Blocking cache-aware helper used by both PhotoEditor and 300 DPI SheetRenderer export.
     * Returns null safely in JVM unit tests or if MediaPipe native libs fail to initialize.
     */
    fun getOrComputeMaskBlocking(filePath: String, source: Bitmap): SegmentationMask? {
        if (source.isRecycled || source.width < 16 || source.height < 16) return null
        val key = cacheKey(filePath)
        synchronized(maskCache) {
            maskCache.get(key)?.let { return it }
        }

        val engine = getOrCreateSegmenter() ?: return null
        val computed = synchronized(inferenceLock) {
            // Double-check cache after acquiring lock
            synchronized(maskCache) {
                maskCache.get(key)?.let { return it }
            }
            runInferenceLocked(engine, source)
        } ?: return null

        synchronized(maskCache) {
            maskCache.put(key, computed)
        }
        return computed
    }

    private fun runInferenceLocked(engine: ImageSegmenter, source: Bitmap): SegmentationMask? {
        var prepared: Bitmap? = null
        var ownsPrepared = false
        var mpImage: com.google.mediapipe.framework.image.MPImage? = null
        return try {
            val scaled = PhotoEditProcessor.downscaleForPreview(source, MODEL_INPUT_MAX_SIDE)
            if (scaled !== source) ownsPrepared = true
            prepared = if (scaled.config == Bitmap.Config.ARGB_8888 && !scaled.isMutable) {
                scaled
            } else {
                val copy = scaled.copy(Bitmap.Config.ARGB_8888, false)
                if (ownsPrepared && !scaled.isRecycled) scaled.recycle()
                ownsPrepared = true
                copy
            }

            mpImage = BitmapImageBuilder(prepared).build()
            val result = engine.segment(mpImage)
            val masksOpt = result.confidenceMasks()
            if (!masksOpt.isPresent) return null
            val masks = masksOpt.get()
            if (masks.isEmpty()) return null

            val maskImage = masks[0]
            val mw = maskImage.width
            val mh = maskImage.height
            val total = mw * mh
            if (mw <= 0 || mh <= 0 || total <= 0) return null

            val buffer = ByteBufferExtractor.extract(maskImage)
            buffer.order(ByteOrder.nativeOrder())
            buffer.rewind()
            val floatBuf = buffer.asFloatBuffer()
            val data = FloatArray(total)
            val readable = minOf(total, floatBuf.remaining())
            floatBuf.get(data, 0, readable)

            // For single-channel selfie_segmenter.tflite, masks[0] is person foreground (1f = person).
            // For multi-channel/multiclass models, masks[0] is background, so invert (1f - bg).
            if (masks.size > 1) {
                for (i in 0 until readable) {
                    data[i] = (1f - data[i]).coerceIn(0f, 1f)
                }
            } else {
                for (i in 0 until readable) {
                    data[i] = data[i].coerceIn(0f, 1f)
                }
            }

            SegmentationMask(width = mw, height = mh, foregroundConfidence = data)
        } catch (t: Throwable) {
            Log.e(TAG, "AI segmentation inference failed", t)
            null
        } finally {
            try {
                mpImage?.close()
            } catch (_: Throwable) {
            }
            if (ownsPrepared && prepared != null && !prepared.isRecycled) {
                prepared.recycle()
            }
        }
    }

    /**
     * Composites [source] with a new studio background color using the cached AI [mask]
     * and smooth edge refinement + anti-halo color decontamination.
     */
    fun applyAiBackgroundReplacement(
        source: Bitmap,
        mask: SegmentationMask,
        targetColorArgb: Int,
        cutoutThreshold: Float,
        edgeFeather: Float
    ): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val outPixels = AiBackgroundRefiner.compositeWithRefinedMask(
            pixels = pixels,
            width = w,
            height = h,
            rawMask = mask,
            targetColorArgb = targetColorArgb,
            cutoutThreshold = cutoutThreshold,
            edgeFeather = edgeFeather
        )
        return Bitmap.createBitmap(outPixels, w, h, Bitmap.Config.ARGB_8888)
    }

    fun clearCache() {
        synchronized(maskCache) {
            maskCache.evictAll()
        }
    }
}
