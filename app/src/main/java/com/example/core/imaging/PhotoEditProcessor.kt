package com.example.core.imaging

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import android.media.FaceDetector
import com.example.core.model.PhotoEditParams
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class FaceCenteringSuggestion(
    val detected: Boolean,
    val suggestedZoom: Float,
    val suggestedPanX: Float,
    val suggestedPanY: Float,
    val message: String
)

object PhotoEditProcessor {

    const val MIN_ZOOM = 0.8f
    const val MAX_ZOOM = 3.5f
    const val EXPORT_MAX_ZOOM = 4.0f
    const val MIN_PAN = -1.0f
    const val MAX_PAN = 1.0f
    const val MIN_STRAIGHTEN_DEG = -45f
    const val MAX_STRAIGHTEN_DEG = 45f
    const val MIN_BRIGHTNESS = -0.40f
    const val MAX_BRIGHTNESS = 0.40f
    const val MIN_CONTRAST = 0.60f
    const val MAX_CONTRAST = 1.50f
    const val MIN_SATURATION = 0.50f
    const val MAX_SATURATION = 1.40f
    const val MIN_WARMTH = -0.30f
    const val MAX_WARMTH = 0.30f
    const val MIN_BG_TOLERANCE = 0.06f
    const val MAX_BG_TOLERANCE = 0.40f
    const val DEFAULT_BG_TOLERANCE = 0.18f
    const val MIN_AI_THRESHOLD = 0.20f
    const val MAX_AI_THRESHOLD = 0.80f
    const val DEFAULT_AI_THRESHOLD = 0.50f
    const val DEFAULT_EDGE_FEATHER = 0.45f

    const val EDITOR_PREVIEW_SOURCE_MAX_PX = 960
    const val EDITOR_BG_PREVIEW_MAX_PX = 640
    const val EDITOR_HQ_RENDER_MAX_PX = 2048

    /**
     * Clamps physical print dimensions into a safe editor aspect ratio.
     */
    fun computeAspectRatio(widthMm: Double, heightMm: Double): Float {
        return (widthMm / heightMm.coerceAtLeast(1.0)).toFloat().coerceIn(0.4f, 2.5f)
    }

    /**
     * Computes balanced preview pixel dimensions preserving exact aspect ratio.
     */
    fun computePreviewOutputSize(maxSidePx: Int, aspectRatio: Float): Pair<Int, Int> {
        val safeMax = maxSidePx.coerceAtLeast(64)
        val safeAspect = aspectRatio.coerceIn(0.4f, 2.5f)
        return if (safeAspect >= 1f) {
            safeMax to (safeMax / safeAspect).roundToInt().coerceAtLeast(16)
        } else {
            (safeMax * safeAspect).roundToInt().coerceAtLeast(16) to safeMax
        }
    }

    /**
     * Computes high-quality output pixel dimensions at target DPI, capped safely for mobile RAM.
     */
    fun computeHighQualityRenderSize(
        targetWidthMm: Double,
        targetHeightMm: Double,
        dpi: Double = 300.0,
        maxDimensionPx: Int = EDITOR_HQ_RENDER_MAX_PX
    ): Pair<Int, Int> {
        val safeDpi = dpi.coerceAtLeast(72.0)
        val rawW = (targetWidthMm.coerceAtLeast(1.0) / 25.4 * safeDpi).roundToInt().coerceAtLeast(64)
        val rawH = (targetHeightMm.coerceAtLeast(1.0) / 25.4 * safeDpi).roundToInt().coerceAtLeast(64)
        val largest = max(rawW, rawH)
        val safeCap = maxDimensionPx.coerceAtLeast(128)
        return if (largest <= safeCap) {
            rawW to rawH
        } else {
            val scale = safeCap.toDouble() / largest.toDouble()
            (rawW * scale).roundToInt().coerceAtLeast(64) to
                (rawH * scale).roundToInt().coerceAtLeast(64)
        }
    }

    /**
     * Aspect-fill cover scale accounting for 90°/270° quarter-turn orientation swaps.
     */
    fun computeCoverScale(
        srcWidth: Float,
        srcHeight: Float,
        outputWidth: Float,
        outputHeight: Float,
        quarterTurns: Int
    ): Float {
        val sw = srcWidth.coerceAtLeast(1f)
        val sh = srcHeight.coerceAtLeast(1f)
        val ow = outputWidth.coerceAtLeast(1f)
        val oh = outputHeight.coerceAtLeast(1f)
        val swapped = (abs(quarterTurns) % 2 != 0)
        val effSrcW = if (swapped) sh else sw
        val effSrcH = if (swapped) sw else sh
        return max(ow / effSrcW, oh / effSrcH)
    }

    /**
     * Single source of truth transform matrix used by both GPU live preview and 300 DPI export.
     * Accepts an optional caller-owned [outMatrix] to avoid per-frame allocations during gestures.
     */
    fun buildImageTransformMatrix(
        srcWidth: Int,
        srcHeight: Int,
        outputWidth: Int,
        outputHeight: Int,
        params: PhotoEditParams,
        outMatrix: Matrix = Matrix()
    ): Matrix {
        val sw = srcWidth.coerceAtLeast(1).toFloat()
        val sh = srcHeight.coerceAtLeast(1).toFloat()
        val ow = outputWidth.coerceAtLeast(1).toFloat()
        val oh = outputHeight.coerceAtLeast(1).toFloat()
        val normalizedTurns = ((params.quarterTurns % 4) + 4) % 4
        val totalRotation = (normalizedTurns * 90f) + params.rotationDegrees
        val baseScale = computeCoverScale(sw, sh, ow, oh, normalizedTurns)
        val finalScale = baseScale * params.zoom.coerceIn(MIN_ZOOM, EXPORT_MAX_ZOOM)

        outMatrix.reset()
        outMatrix.postTranslate(-sw / 2f, -sh / 2f)
        outMatrix.postRotate(totalRotation)
        outMatrix.postScale(finalScale, finalScale)
        outMatrix.postTranslate(
            ow / 2f + params.panX.coerceIn(MIN_PAN, MAX_PAN) * ow * 0.5f,
            oh / 2f + params.panY.coerceIn(MIN_PAN, MAX_PAN) * oh * 0.5f
        )
        return outMatrix
    }

    /**
     * Loads a memory-safe bitmap bounded by maxDimensionPx.
     */
    fun decodeSampledBitmap(filePath: String, maxDimensionPx: Int): Bitmap? {
        if (maxDimensionPx <= 0) return null
        val file = File(filePath)
        if (!file.exists()) return null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(filePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val opts = BitmapFactory.Options().apply {
            inSampleSize = ImageImportManager.computeSafeSampleSize(
                bounds.outWidth,
                bounds.outHeight,
                maxDimensionPx
            )
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(filePath, opts)
    }

    /**
     * Returns a downscaled copy bounded by [maxSidePx] for fast background-replacement previews.
     * Returns [source] directly if already within bounds.
     */
    fun downscaleForPreview(source: Bitmap, maxSidePx: Int): Bitmap {
        val safeMax = maxSidePx.coerceAtLeast(64)
        val largest = max(source.width, source.height)
        if (largest <= safeMax) return source
        val scale = safeMax.toFloat() / largest.toFloat()
        val targetW = (source.width * scale).roundToInt().coerceAtLeast(16)
        val targetH = (source.height * scale).roundToInt().coerceAtLeast(16)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    /**
     * Offline Android FaceDetector auto face-centering suggestion.
     * Computes non-destructive zoom/pan so the face sits centered with passport eye-line clearance.
     * Never alters facial features.
     */
    suspend fun detectAndSuggestFaceCentering(
        filePath: String,
        targetAspect: Float
    ): FaceCenteringSuggestion = withContext(Dispatchers.Default) {
        val raw = decodeSampledBitmap(filePath, 640)
            ?: return@withContext FaceCenteringSuggestion(
                detected = false,
                suggestedZoom = 1f,
                suggestedPanX = 0f,
                suggestedPanY = 0f,
                message = "Unable to inspect photo for face centering."
            )

        try {
            // Android FaceDetector requires RGB_565 and an even width
            val evenWidth = if (raw.width % 2 == 0) raw.width else raw.width - 1
            val evenHeight = raw.height
            if (evenWidth < 32 || evenHeight < 32) {
                return@withContext FaceCenteringSuggestion(
                    detected = false,
                    suggestedZoom = 1f,
                    suggestedPanX = 0f,
                    suggestedPanY = 0f,
                    message = "Image too small for auto face detection."
                )
            }

            val rgb565 = Bitmap.createBitmap(evenWidth, evenHeight, Bitmap.Config.RGB_565)
            val canvas = Canvas(rgb565)
            canvas.drawBitmap(raw, 0f, 0f, null)

            val faces = arrayOfNulls<FaceDetector.Face>(2)
            val detector = FaceDetector(evenWidth, evenHeight, faces.size)
            val count = detector.findFaces(rgb565, faces)
            rgb565.recycle()

            if (count <= 0) {
                return@withContext FaceCenteringSuggestion(
                    detected = false,
                    suggestedZoom = 1f,
                    suggestedPanX = 0f,
                    suggestedPanY = 0f,
                    message = "No frontal face detected automatically — adjust crop manually."
                )
            }

            // Pick the highest-confidence face
            val bestFace = faces.filterNotNull().maxByOrNull { it.confidence() }
                ?: return@withContext FaceCenteringSuggestion(
                    detected = false,
                    suggestedZoom = 1f,
                    suggestedPanX = 0f,
                    suggestedPanY = 0f,
                    message = "Adjust face position manually."
                )

            val mid = PointF()
            bestFace.getMidPoint(mid)
            val eyeDist = bestFace.eyesDistance()

            // Passport guideline: eye distance is roughly 24–28% of photo width
            val sourceAspect = evenWidth.toFloat() / evenHeight.toFloat()
            val baseCropW = if (sourceAspect > targetAspect) {
                evenHeight * targetAspect
            } else {
                evenWidth.toFloat()
            }
            val desiredEyeDistRatio = 0.27f
            val idealZoom = if (eyeDist > 8f) {
                ((baseCropW * desiredEyeDistRatio) / eyeDist).coerceIn(1.0f, 2.2f)
            } else {
                1.1f
            }

            // Normalized face position relative to image center
            val normMidX = (mid.x / evenWidth) - 0.5f
            // Eyes should sit slightly above vertical center (~42% from top => -0.08 offset)
            val normMidY = (mid.y / evenHeight) - 0.42f

            val suggestedPanX = (-normMidX * 1.8f).coerceIn(-0.6f, 0.6f)
            val suggestedPanY = (-normMidY * 1.8f).coerceIn(-0.6f, 0.6f)

            FaceCenteringSuggestion(
                detected = true,
                suggestedZoom = (idealZoom * 20f).roundToInt() / 20f,
                suggestedPanX = suggestedPanX,
                suggestedPanY = suggestedPanY,
                message = "Face centered for passport framing."
            )
        } finally {
            raw.recycle()
        }
    }

    /**
     * Exposes edge-safe background replacement so the editor can cache a preview bitmap
     * and avoid re-running flood-fill during zoom/pan/rotate/color adjustments.
     */
    fun renderBackgroundReplacedBitmap(
        source: Bitmap,
        targetColor: Int,
        tolerance: Float
    ): Bitmap {
        return applyEdgeSafeBackgroundReplacement(
            source = source,
            targetColor = targetColor,
            tolerance = tolerance
        )
    }

    /**
     * Renders an exact aspect-ratio cropped & color-corrected bitmap at the requested pixel output size.
     * Never stretches or distorts the face.
     */
    fun renderEditedPhoto(
        source: Bitmap,
        outputWidthPx: Int,
        outputHeightPx: Int,
        params: PhotoEditParams,
        ignoreEditsForBeforeView: Boolean = false,
        imagePath: String? = null,
        precomputedAiMask: SegmentationMask? = null
    ): Bitmap {
        val outW = outputWidthPx.coerceAtLeast(16)
        val outH = outputHeightPx.coerceAtLeast(16)

        val workingSource = if (!ignoreEditsForBeforeView && params.backgroundEditEnabled) {
            val aiMask = if (params.useAiBackgroundRemoval) {
                precomputedAiMask ?: imagePath?.let { OfflineAiBackgroundRemover.getOrComputeMaskBlocking(it, source) }
            } else null
            if (aiMask != null) {
                OfflineAiBackgroundRemover.applyAiBackgroundReplacement(
                    source = source,
                    mask = aiMask,
                    targetColorArgb = params.backgroundColorArgb.toInt(),
                    cutoutThreshold = params.aiCutoutSensitivity,
                    edgeFeather = params.backgroundEdgeFeather
                )
            } else {
                applyEdgeSafeBackgroundReplacement(
                    source = source,
                    targetColor = params.backgroundColorArgb.toInt(),
                    tolerance = params.backgroundTolerance
                )
            }
        } else {
            source
        }

        val result = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawColor(Color.WHITE)

        val activeParams = if (ignoreEditsForBeforeView) PhotoEditParams() else params
        val matrix = buildImageTransformMatrix(
            srcWidth = workingSource.width,
            srcHeight = workingSource.height,
            outputWidth = outW,
            outputHeight = outH,
            params = activeParams
        )

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            if (!ignoreEditsForBeforeView) {
                colorFilter = ColorMatrixColorFilter(buildColorMatrix(activeParams))
            }
        }

        canvas.drawBitmap(workingSource, matrix, paint)

        if (workingSource !== source) {
            workingSource.recycle()
        }

        return result
    }

    /**
     * Builds the exact color adjustment matrix shared by GPU preview and final 300 DPI export.
     */
    fun buildColorMatrix(params: PhotoEditParams): ColorMatrix {
        val cm = ColorMatrix()

        // 1. Saturation
        if (abs(params.saturation - 1.0f) > 0.005f) {
            val sat = ColorMatrix()
            sat.setSaturation(params.saturation.coerceIn(0.4f, 1.5f))
            cm.postConcat(sat)
        }

        // 2. Contrast + Brightness + Warmth
        val c = params.contrast.coerceIn(0.5f, 1.6f)
        val translate = (-0.5f * c + 0.5f) * 255f + (params.brightness.coerceIn(-0.45f, 0.45f) * 255f)
        val warmR = 1f + params.warmth.coerceIn(-0.3f, 0.3f) * 0.25f
        val warmB = 1f - params.warmth.coerceIn(-0.3f, 0.3f) * 0.25f

        val tone = ColorMatrix(
            floatArrayOf(
                c * warmR, 0f, 0f, 0f, translate,
                0f, c, 0f, 0f, translate,
                0f, 0f, c * warmB, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        cm.postConcat(tone)
        return cm
    }

    /**
     * Gentle edge-seeded studio background replacement using zero-boxing primitive BFS queue
     * and in-place pixel updates to minimize memory allocations during slider adjustments.
     */
    private fun applyEdgeSafeBackgroundReplacement(
        source: Bitmap,
        targetColor: Int,
        tolerance: Float
    ): Bitmap {
        val w = source.width
        val h = source.height
        val totalPixels = w * h
        val pixels = IntArray(totalPixels)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        // Sample average backdrop color from top corners & top edge
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var sampleCount = 0
        val edgeStep = max(1, w / 24)
        for (x in 0 until w step edgeStep) {
            val c = pixels[x]
            rSum += Color.red(c)
            gSum += Color.green(c)
            bSum += Color.blue(c)
            sampleCount++
        }
        val bgR = (rSum / max(1, sampleCount)).toInt()
        val bgG = (gSum / max(1, sampleCount)).toInt()
        val bgB = (bSum / max(1, sampleCount)).toInt()

        val maxDist = (tolerance.coerceIn(0.05f, 0.45f) * 442f) // Max Euclidean RGB distance ~441.6
        val softBand = maxDist * 0.35f

        val visited = BooleanArray(totalPixels)
        val queue = IntArray(totalPixels)
        var head = 0
        var tail = 0

        // Seed from top row and upper 65% of left/right edges (avoiding shoulders/bottom)
        for (x in 0 until w) {
            queue[tail++] = x
            visited[x] = true
        }
        val sideLimit = (h * 0.65f).toInt().coerceIn(1, h)
        for (y in 1 until sideLimit) {
            val leftIdx = y * w
            val rightIdx = y * w + (w - 1)
            if (!visited[leftIdx]) {
                visited[leftIdx] = true
                queue[tail++] = leftIdx
            }
            if (!visited[rightIdx]) {
                visited[rightIdx] = true
                queue[tail++] = rightIdx
            }
        }

        val targetR = Color.red(targetColor)
        val targetG = Color.green(targetColor)
        val targetB = Color.blue(targetColor)

        while (head < tail) {
            val idx = queue[head++]
            val c = pixels[idx]
            val pr = Color.red(c)
            val pg = Color.green(c)
            val pb = Color.blue(c)
            val dr = pr - bgR
            val dg = pg - bgG
            val db = pb - bgB
            val dist = sqrt((dr * dr + dg * dg + db * db).toFloat())

            if (dist <= maxDist) {
                val blend = if (dist <= maxDist - softBand) {
                    1.0f
                } else {
                    ((maxDist - dist) / max(1f, softBand)).coerceIn(0f, 1f)
                }

                val nr = (pr * (1f - blend) + targetR * blend).roundToInt().coerceIn(0, 255)
                val ng = (pg * (1f - blend) + targetG * blend).roundToInt().coerceIn(0, 255)
                val nb = (pb * (1f - blend) + targetB * blend).roundToInt().coerceIn(0, 255)
                // Safe in-place update: every popped pixel is read once before overwrite;
                // neighbors are only enqueued when unvisited.
                pixels[idx] = Color.argb(255, nr, ng, nb)

                val x = idx % w
                val y = idx / w

                if (x > 0) {
                    val n = idx - 1
                    if (!visited[n]) { visited[n] = true; queue[tail++] = n }
                }
                if (x + 1 < w) {
                    val n = idx + 1
                    if (!visited[n]) { visited[n] = true; queue[tail++] = n }
                }
                if (y > 0) {
                    val n = idx - w
                    if (!visited[n]) { visited[n] = true; queue[tail++] = n }
                }
                if (y + 1 < h) {
                    val n = idx + w
                    if (!visited[n]) { visited[n] = true; queue[tail++] = n }
                }
            }
        }

        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }
}
