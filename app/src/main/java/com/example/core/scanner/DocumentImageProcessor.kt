package com.example.core.scanner

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import com.example.core.imaging.PhotoEditProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.ArrayDeque
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class DocumentDetectionResult(
    val quad: DocQuad,
    val succeeded: Boolean,
    val rectifiedAspectRatio: Double,
    val orientationSuggestion: OrientationSuggestion?,
    val message: String
)

/**
 * Offline Document Edge Detection, Projective Perspective Correction, Orientation Suggestion,
 * and Nondestructive Pixel-Preserving Document Enhancement Engine.
 * Never fabricates, rewrites, or erases handwritten/printed characters.
 */
object DocumentImageProcessor {

    /**
     * Automatically detects the 4 corners of a photographed document page against its background.
     * Falls back honestly to an editable inset quad when clear boundaries cannot be detected.
     */
    suspend fun detectDocument(
        filePath: String,
        sourceWidthPx: Int,
        sourceHeightPx: Int
    ): DocumentDetectionResult = withContext(Dispatchers.Default) {
        val sample = PhotoEditProcessor.decodeSampledBitmap(filePath, 360)
            ?: return@withContext DocumentDetectionResult(
                quad = DocQuad.DEFAULT_INSET,
                succeeded = false,
                rectifiedAspectRatio = safeAspect(sourceWidthPx, sourceHeightPx),
                orientationSuggestion = null,
                message = "Could not inspect image — adjust the 4 corners manually."
            )

        try {
            val detected = detectQuadFromBitmap(sample)
            val aspect = computeRectifiedAspectRatio(
                quad = detected.quad,
                sourceWidthPx = if (sourceWidthPx > 0) sourceWidthPx else sample.width,
                sourceHeightPx = if (sourceHeightPx > 0) sourceHeightPx else sample.height,
                rotationQuarterTurns = 0
            )

            // Inspect rectified low-res bitmap for orientation cues (sideways or upside-down suggestion)
            val suggestion = analyzeOrientationSuggestion(sample, detected.quad)

            DocumentDetectionResult(
                quad = detected.quad,
                succeeded = detected.succeeded,
                rectifiedAspectRatio = aspect,
                orientationSuggestion = suggestion,
                message = detected.message
            )
        } finally {
            if (!sample.isRecycled) sample.recycle()
        }
    }

    data class QuadScanOutcome(
        val quad: DocQuad,
        val succeeded: Boolean,
        val message: String
    )

    /**
     * Pure bitmap quad detector (also directly testable in JVM / Robolectric tests!).
     * Uses outer-perimeter background color estimation + largest connected bright/paper component
     * + extreme-diagonal quadrilateral corner extraction.
     */
    fun detectQuadFromBitmap(bitmap: Bitmap): QuadScanOutcome {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 24 || h < 24) {
            return QuadScanOutcome(
                DocQuad.DEFAULT_INSET,
                false,
                "Image too small for automatic edge detection — drag corners manually."
            )
        }

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        // 1. Estimate desk/background RGB & luminance from the outer 3-pixel perimeter ring
        var bgR = 0L
        var bgG = 0L
        var bgB = 0L
        var bgCount = 0
        for (x in 0 until w step 2) {
            for (y in listOf(0, 1, h - 2, h - 1)) {
                val c = pixels[y * w + x]
                bgR += Color.red(c); bgG += Color.green(c); bgB += Color.blue(c); bgCount++
            }
        }
        for (y in 2 until h - 2 step 2) {
            for (x in listOf(0, 1, w - 2, w - 1)) {
                val c = pixels[y * w + x]
                bgR += Color.red(c); bgG += Color.green(c); bgB += Color.blue(c); bgCount++
            }
        }
        val mR = (bgR / max(1, bgCount)).toInt()
        val mG = (bgG / max(1, bgCount)).toInt()
        val mB = (bgB / max(1, bgCount)).toInt()
        val bgLuma = (0.299 * mR + 0.587 * mG + 0.114 * mB)

        // 2. Build foreground document mask: pixels clearly distinct from desk background OR brighter paper
        val dists = FloatArray(w * h)
        var maxDist = 0f
        for (i in pixels.indices) {
            val c = pixels[i]
            val dr = Color.red(c) - mR
            val dg = Color.green(c) - mG
            val db = Color.blue(c) - mB
            val d = sqrt((dr * dr + dg * dg + db * db).toFloat())
            dists[i] = d
            if (d > maxDist) maxDist = d
        }

        // If the entire image is nearly uniform color (no clear paper boundary), report honest failure
        if (maxDist < 38f) {
            return QuadScanOutcome(
                DocQuad.DEFAULT_INSET,
                false,
                "Document edges did not stand out clearly — adjust the 4 corners manually."
            )
        }

        val threshold = max(28f, maxDist * 0.32f)
        val fg = BooleanArray(w * h)
        for (i in pixels.indices) {
            val c = pixels[i]
            val luma = 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)
            fg[i] = dists[i] >= threshold || (bgLuma < 140.0 && luma > bgLuma + 42.0)
        }

        // 3. Find largest 4-connected foreground region (ignoring tiny noise)
        val visited = BooleanArray(w * h)
        val queue = ArrayDeque<Int>(w * 4)
        var bestComponent = IntArray(0)
        val totalPixels = w * h

        for (y in 2 until h - 2) {
            for (x in 2 until w - 2) {
                val startIdx = y * w + x
                if (!fg[startIdx] || visited[startIdx]) continue

                val members = ArrayList<Int>(512)
                visited[startIdx] = true
                queue.add(startIdx)

                while (queue.isNotEmpty()) {
                    val idx = queue.removeFirst()
                    members.add(idx)
                    val cx = idx % w
                    val cy = idx / w
                    if (cx > 0 && fg[idx - 1] && !visited[idx - 1]) {
                        visited[idx - 1] = true; queue.add(idx - 1)
                    }
                    if (cx + 1 < w && fg[idx + 1] && !visited[idx + 1]) {
                        visited[idx + 1] = true; queue.add(idx + 1)
                    }
                    if (cy > 0 && fg[idx - w] && !visited[idx - w]) {
                        visited[idx - w] = true; queue.add(idx - w)
                    }
                    if (cy + 1 < h && fg[idx + w] && !visited[idx + w]) {
                        visited[idx + w] = true; queue.add(idx + w)
                    }
                }

                if (members.size > bestComponent.size) {
                    bestComponent = members.toIntArray()
                }
            }
        }

        val areaFraction = bestComponent.size.toFloat() / totalPixels.toFloat()
        if (areaFraction < 0.12f || areaFraction > 0.96f) {
            return QuadScanOutcome(
                DocQuad.DEFAULT_INSET,
                false,
                "Could not isolate document border automatically — drag corners to crop manually."
            )
        }

        // 4. Extract 4 extreme quadrilateral corners via diagonal projections:
        //    TL = min(x + y), TR = max(x - y), BR = max(x + y), BL = min(x - y)
        var tlX = w; var tlY = h; var minSum = Int.MAX_VALUE
        var brX = 0; var brY = 0; var maxSum = Int.MIN_VALUE
        var trX = 0; var trY = h; var maxDiff = Int.MIN_VALUE
        var blX = w; var blY = 0; var minDiff = Int.MAX_VALUE

        for (idx in bestComponent) {
            val x = idx % w
            val y = idx / w
            val sum = x + y
            val diff = x - y
            if (sum < minSum) { minSum = sum; tlX = x; tlY = y }
            if (sum > maxSum) { maxSum = sum; brX = x; brY = y }
            if (diff > maxDiff) { maxDiff = diff; trX = x; trY = y }
            if (diff < minDiff) { minDiff = diff; blX = x; blY = y }
        }

        val quad = DocQuad(
            topLeft = DocCornerPoint(tlX.toFloat() / w, tlY.toFloat() / h),
            topRight = DocCornerPoint(trX.toFloat() / w, trY.toFloat() / h),
            bottomRight = DocCornerPoint(brX.toFloat() / w, brY.toFloat() / h),
            bottomLeft = DocCornerPoint(blX.toFloat() / w, blY.toFloat() / h)
        )

        if (!isValidConvexQuad(quad)) {
            return QuadScanOutcome(
                DocQuad.DEFAULT_INSET,
                false,
                "Detected shape was irregular — please refine the 4 corners manually."
            )
        }

        return QuadScanOutcome(
            quad = quad,
            succeeded = true,
            message = "Document boundaries detected automatically. Drag corners to fine-tune."
        )
    }

    /**
     * Computes exact rectified physical aspect ratio (width / height) from 4-corner quad lengths.
     */
    fun computeRectifiedAspectRatio(
        quad: DocQuad,
        sourceWidthPx: Int,
        sourceHeightPx: Int,
        rotationQuarterTurns: Int
    ): Double {
        val w = sourceWidthPx.coerceAtLeast(1).toDouble()
        val h = sourceHeightPx.coerceAtLeast(1).toDouble()

        val topEdge = hypot((quad.topRight.x - quad.topLeft.x) * w, (quad.topRight.y - quad.topLeft.y) * h)
        val bottomEdge = hypot((quad.bottomRight.x - quad.bottomLeft.x) * w, (quad.bottomRight.y - quad.bottomLeft.y) * h)
        val leftEdge = hypot((quad.bottomLeft.x - quad.topLeft.x) * w, (quad.bottomLeft.y - quad.topLeft.y) * h)
        val rightEdge = hypot((quad.bottomRight.x - quad.topRight.x) * w, (quad.bottomRight.y - quad.topRight.y) * h)

        val avgW = max(1.0, (topEdge + bottomEdge) / 2.0)
        val avgH = max(1.0, (leftEdge + rightEdge) / 2.0)
        val baseAspect = (avgW / avgH).coerceIn(0.25, 4.0)

        return if (rotationQuarterTurns % 2 != 0) 1.0 / baseAspect else baseAspect
    }

    /**
     * Offline heuristic orientation suggestion:
     * Inspects top-third vs bottom-third dark ink & header structure after warping.
     * Always marked as a suggestion that the operator can confirm or ignore.
     */
    fun analyzeOrientationSuggestion(source: Bitmap, quad: DocQuad): OrientationSuggestion? {
        val warped = warpPerspective(source, quad, targetWidthPx = 220, targetHeightPx = 300)
        try {
            val w = warped.width
            val h = warped.height
            val pixels = IntArray(w * h)
            warped.getPixels(pixels, 0, w, 0, 0, w, h)

            // Compare horizontal text-line gradient variance vs vertical gradient variance
            val rowInk = DoubleArray(h)
            val colInk = DoubleArray(w)
            var topThirdInk = 0.0
            var bottomThirdInk = 0.0

            for (y in 10 until h - 10) {
                for (x in 10 until w - 10) {
                    val c = pixels[y * w + x]
                    val luma = 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)
                    val darkness = max(0.0, 210.0 - luma) / 210.0
                    if (darkness > 0.18) {
                        rowInk[y] += darkness
                        colInk[x] += darkness
                        if (y < h / 3) topThirdInk += darkness
                        if (y > (2 * h) / 3) bottomThirdInk += darkness
                    }
                }
            }

            // Detect strongly bottom-weighted header/title block (typical of upside-down scanned cards/forms)
            val totalTB = topThirdInk + bottomThirdInk
            if (totalTB > 80.0 && bottomThirdInk > topThirdInk * 1.55) {
                val ratio = (bottomThirdInk / max(1.0, topThirdInk)).toFloat()
                val conf = ((ratio - 1.4f) / 1.5f).coerceIn(0.45f, 0.88f)
                return OrientationSuggestion(
                    suggestedQuarterTurns = 2,
                    confidence = conf,
                    reason = "Page appears upside down (180°). Tap Apply to rotate upright."
                )
            }
            return null
        } finally {
            if (!warped.isRecycled) warped.recycle()
        }
    }

    /**
     * Exact projective perspective warp from arbitrary 4 corners to a flat rectangular bitmap.
     */
    fun warpPerspective(
        source: Bitmap,
        quad: DocQuad,
        targetWidthPx: Int,
        targetHeightPx: Int
    ): Bitmap {
        val outW = targetWidthPx.coerceAtLeast(32)
        val outH = targetHeightPx.coerceAtLeast(32)
        val srcW = source.width.toFloat()
        val srcH = source.height.toFloat()

        val srcPts = floatArrayOf(
            quad.topLeft.x * srcW, quad.topLeft.y * srcH,
            quad.topRight.x * srcW, quad.topRight.y * srcH,
            quad.bottomRight.x * srcW, quad.bottomRight.y * srcH,
            quad.bottomLeft.x * srcW, quad.bottomLeft.y * srcH
        )
        val dstPts = floatArrayOf(
            0f, 0f,
            outW.toFloat(), 0f,
            outW.toFloat(), outH.toFloat(),
            0f, outH.toFloat()
        )

        val matrix = Matrix()
        matrix.setPolyToPoly(srcPts, 0, dstPts, 0, 4)

        val output = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, matrix, paint)
        return output
    }

    /**
     * Full nondestructive pipeline: Perspective Warp -> Rotate / Straighten -> Document Filter Enhancement.
     */
    fun renderScannedDocument(
        source: Bitmap,
        page: ScannedDocumentPage,
        maxLongEdgePx: Int,
        ignoreEnhancementForBeforeView: Boolean = false
    ): Bitmap {
        val baseAspect = computeRectifiedAspectRatio(
            quad = page.quad,
            sourceWidthPx = source.width,
            sourceHeightPx = source.height,
            rotationQuarterTurns = 0
        )
        val warpW: Int
        val warpH: Int
        if (baseAspect >= 1.0) {
            warpW = maxLongEdgePx.coerceIn(64, 3600)
            warpH = (warpW / baseAspect).roundToInt().coerceIn(64, 3600)
        } else {
            warpH = maxLongEdgePx.coerceIn(64, 3600)
            warpW = (warpH * baseAspect).roundToInt().coerceIn(64, 3600)
        }

        // 1. Perspective correction
        val warped = warpPerspective(source, page.quad, warpW, warpH)

        // 2. Apply quarter-turn rotation + fine straighten
        val rotated = applyRotationAndStraighten(
            bitmap = warped,
            quarterTurns = page.rotationQuarterTurns,
            straightenDegrees = page.straightenDegrees
        )
        if (rotated !== warped) warped.recycle()

        if (ignoreEnhancementForBeforeView || page.enhanceParams.filterMode == DocumentFilterMode.ORIGINAL) {
            // Even in Original mode, apply user brightness/contrast if explicitly adjusted (unless before-view)
            return if (!ignoreEnhancementForBeforeView &&
                (abs(page.enhanceParams.brightness) > 0.01f || abs(page.enhanceParams.contrast - 1f) > 0.01f)
            ) {
                val toned = applyDocumentEnhancement(rotated, page.enhanceParams)
                if (toned !== rotated) rotated.recycle()
                toned
            } else {
                rotated
            }
        }

        val enhanced = applyDocumentEnhancement(rotated, page.enhanceParams)
        if (enhanced !== rotated) rotated.recycle()
        return enhanced
    }

    private fun applyRotationAndStraighten(
        bitmap: Bitmap,
        quarterTurns: Int,
        straightenDegrees: Float
    ): Bitmap {
        val turns = ((quarterTurns % 4) + 4) % 4
        if (turns == 0 && abs(straightenDegrees) < 0.05f) return bitmap

        val baseRotated = if (turns != 0) {
            val m = Matrix().apply { postRotate(turns * 90f) }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
        } else {
            bitmap
        }

        if (abs(straightenDegrees) < 0.05f) return baseRotated

        // Straighten inside canvas with subtle zoom-to-cover so no black triangles appear
        val out = Bitmap.createBitmap(baseRotated.width, baseRotated.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        val rad = Math.toRadians(abs(straightenDegrees.toDouble()))
        val coverScale = (kotlin.math.cos(rad) + kotlin.math.sin(rad)).toFloat().coerceAtMost(1.35f)
        val m = Matrix().apply {
            postTranslate(-baseRotated.width / 2f, -baseRotated.height / 2f)
            postRotate(straightenDegrees)
            postScale(coverScale, coverScale)
            postTranslate(baseRotated.width / 2f, baseRotated.height / 2f)
        }
        canvas.drawBitmap(baseRotated, m, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        if (baseRotated !== bitmap) baseRotated.recycle()
        return out
    }

    /**
     * Applies nondestructive document enhancement preserving every character, signature, and seal.
     */
    fun applyDocumentEnhancement(
        source: Bitmap,
        params: DocumentEnhanceParams
    ): Bitmap {
        val w = source.width
        val h = source.height

        // Step A: Gentle shadow illumination flattening when shadowCorrection > 0
        val shadowLifted = if (params.shadowCorrection > 0.02f &&
            params.filterMode != DocumentFilterMode.ORIGINAL
        ) {
            applyGentleShadowCorrection(source, params.shadowCorrection)
        } else {
            source.copy(Bitmap.Config.ARGB_8888, true)
        }

        // Step B: ColorMatrix for filter mode, white balance, brightness, and contrast
        val toned = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(toned)
        val cm = ColorMatrix()

        when (params.filterMode) {
            DocumentFilterMode.ORIGINAL -> {
                // Keep natural colors
            }
            DocumentFilterMode.COLOR_ENHANCED -> {
                val sat = ColorMatrix().apply { setSaturation(1.12f) }
                cm.postConcat(sat)
            }
            DocumentFilterMode.GRAYSCALE, DocumentFilterMode.BLACK_WHITE -> {
                val gray = ColorMatrix().apply { setSaturation(0f) }
                cm.postConcat(gray)
            }
        }

        val modeContrastBoost = when (params.filterMode) {
            DocumentFilterMode.ORIGINAL -> 1.0f
            DocumentFilterMode.COLOR_ENHANCED -> 1.15f
            DocumentFilterMode.GRAYSCALE -> 1.22f
            DocumentFilterMode.BLACK_WHITE -> 1.65f
        }
        val modeBrightnessBoost = when (params.filterMode) {
            DocumentFilterMode.ORIGINAL -> 0.0f
            DocumentFilterMode.COLOR_ENHANCED -> 0.04f
            DocumentFilterMode.GRAYSCALE -> 0.05f
            DocumentFilterMode.BLACK_WHITE -> 0.10f
        }

        val c = (params.contrast * modeContrastBoost).coerceIn(0.5f, 2.4f)
        val b = (params.brightness + modeBrightnessBoost).coerceIn(-0.45f, 0.45f)
        val translate = (-0.5f * c + 0.5f) * 255f + (b * 255f)
        val wbR = 1f + params.whiteBalance.coerceIn(-0.3f, 0.3f) * 0.22f
        val wbB = 1f - params.whiteBalance.coerceIn(-0.3f, 0.3f) * 0.22f

        cm.postConcat(
            ColorMatrix(
                floatArrayOf(
                    c * wbR, 0f, 0f, 0f, translate,
                    0f, c, 0f, 0f, translate,
                    0f, 0f, c * wbB, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(shadowLifted, 0f, 0f, paint)
        shadowLifted.recycle()

        // Step C: Gentle Black & White adaptive paper-whitening (keeps soft mid-gray pencil/ink legible!)
        if (params.filterMode == DocumentFilterMode.BLACK_WHITE) {
            applySoftPaperWhitening(toned)
        }

        // Step D: Unsharp-mask sharpness (keeps text edges crisp without ringing)
        if (params.sharpness > 0.05f && params.filterMode != DocumentFilterMode.ORIGINAL) {
            val sharpened = applyGentleSharpen(toned, params.sharpness)
            toned.recycle()
            return sharpened
        }

        return toned
    }

    /**
     * Estimates smooth paper illumination via a heavily downsampled background pass
     * and normalizes shadow gradients gently so faded writing & seals stay intact.
     */
    private fun applyGentleShadowCorrection(source: Bitmap, strength: Float): Bitmap {
        val w = source.width
        val h = source.height
        val tinyW = max(12, w / 28)
        val tinyH = max(12, h / 28)
        val bgSmall = Bitmap.createScaledBitmap(source, tinyW, tinyH, true)
        val bgFull = Bitmap.createScaledBitmap(bgSmall, w, h, true)
        bgSmall.recycle()

        val srcPx = IntArray(w * h)
        val bgPx = IntArray(w * h)
        source.getPixels(srcPx, 0, w, 0, 0, w, h)
        bgFull.getPixels(bgPx, 0, w, 0, 0, w, h)
        bgFull.recycle()

        val blend = strength.coerceIn(0f, 0.85f) * 0.72f
        val outPx = IntArray(w * h)

        for (i in srcPx.indices) {
            val sc = srcPx[i]
            val bc = bgPx[i]
            val sr = Color.red(sc)
            val sg = Color.green(sc)
            val sb = Color.blue(sc)

            // Normalize channel gently against local paper brightness (min 80 prevents amplifying dark areas too aggressively)
            val br = max(85, Color.red(bc))
            val bg = max(85, Color.green(bc))
            val bb = max(85, Color.blue(bc))

            val nr = min(255, (sr * 245) / br)
            val ng = min(255, (sg * 245) / bg)
            val nb = min(255, (sb * 245) / bb)

            val fr = (sr * (1f - blend) + nr * blend).roundToInt().coerceIn(0, 255)
            val fg = (sg * (1f - blend) + ng * blend).roundToInt().coerceIn(0, 255)
            val fb = (sb * (1f - blend) + nb * blend).roundToInt().coerceIn(0, 255)
            outPx[i] = Color.argb(255, fr, fg, fb)
        }

        return Bitmap.createBitmap(outPx, w, h, Bitmap.Config.ARGB_8888)
    }

    /**
     * Softly pushes near-white paper pixels (>195) to crisp white while preserving darker ink/handwriting tones.
     */
    private fun applySoftPaperWhitening(bitmap: Bitmap) {
        val w = bitmap.width
        val h = bitmap.height
        val px = IntArray(w * h)
        bitmap.getPixels(px, 0, w, 0, 0, w, h)
        for (i in px.indices) {
            val v = Color.red(px[i]) // Already grayscale
            val mapped = when {
                v >= 205 -> 255
                v <= 55 -> (v * 0.75f).roundToInt()
                else -> (((v - 55) / 150f) * 214f + 41f).roundToInt().coerceIn(0, 255)
            }
            px[i] = Color.argb(255, mapped, mapped, mapped)
        }
        bitmap.setPixels(px, 0, w, 0, 0, w, h)
    }

    private fun applyGentleSharpen(source: Bitmap, amount: Float): Bitmap {
        val w = source.width
        val h = source.height
        val src = IntArray(w * h)
        source.getPixels(src, 0, w, 0, 0, w, h)
        val out = src.copyOf()
        val k = amount.coerceIn(0f, 1f) * 0.55f

        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val idx = row + x
                val c = src[idx]
                val up = src[idx - w]
                val dn = src[idx + w]
                val lt = src[idx - 1]
                val rt = src[idx + 1]

                val avgR = (Color.red(up) + Color.red(dn) + Color.red(lt) + Color.red(rt)) / 4
                val avgG = (Color.green(up) + Color.green(dn) + Color.green(lt) + Color.green(rt)) / 4
                val avgB = (Color.blue(up) + Color.blue(dn) + Color.blue(lt) + Color.blue(rt)) / 4

                val nr = (Color.red(c) + k * (Color.red(c) - avgR)).roundToInt().coerceIn(0, 255)
                val ng = (Color.green(c) + k * (Color.green(c) - avgG)).roundToInt().coerceIn(0, 255)
                val nb = (Color.blue(c) + k * (Color.blue(c) - avgB)).roundToInt().coerceIn(0, 255)
                out[idx] = Color.argb(255, nr, ng, nb)
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun isValidConvexQuad(q: DocQuad): Boolean {
        val pts = listOf(q.topLeft, q.topRight, q.bottomRight, q.bottomLeft)
        var sign = 0
        for (i in 0 until 4) {
            val a = pts[i]
            val b = pts[(i + 1) % 4]
            val c = pts[(i + 2) % 4]
            val cross = (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x)
            if (abs(cross) < 1e-4f) return false
            val curSign = if (cross > 0f) 1 else -1
            if (sign == 0) sign = curSign else if (sign != curSign) return false
        }
        return true
    }

    private fun safeAspect(w: Int, h: Int): Double =
        if (w > 0 && h > 0) (w.toDouble() / h.toDouble()).coerceIn(0.25, 4.0) else 0.707
}
