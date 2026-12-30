package com.example.core.imaging

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Per-pixel person foreground confidence mask (values in 0f..1f).
 * 1f = confident person (face, hair, clothes), 0f = confident background.
 */
data class SegmentationMask(
    val width: Int,
    val height: Int,
    val foregroundConfidence: FloatArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SegmentationMask) return false
        return width == other.width && height == other.height &&
            foregroundConfidence.contentEquals(other.foregroundConfidence)
    }

    override fun hashCode(): Int {
        var result = width
        result = 31 * result + height
        result = 31 * result + foregroundConfidence.contentHashCode()
        return result
    }
}

/**
 * Pure Kotlin edge-refinement and compositing engine for offline AI portrait segmentation.
 * Preserves interior face, hair, clothing, and identity pixels bit-for-bit untouched while
 * smoothing boundary alpha transitions and suppressing old-background color halos.
 */
object AiBackgroundRefiner {

    /**
     * Smoothstep transition around [threshold] ± [softBand] for natural, anti-aliased hair edges.
     */
    fun refineConfidence(raw: Float, threshold: Float, softBand: Float): Float {
        val c = raw.coerceIn(0f, 1f)
        val band = softBand.coerceAtLeast(0.01f)
        val low = (threshold - band).coerceIn(0f, 1f)
        val high = (threshold + band).coerceIn(0f, 1f)
        if (high <= low + 0.0001f) {
            return if (c >= threshold) 1f else 0f
        }
        if (c <= low) return 0f
        if (c >= high) return 1f
        val t = ((c - low) / (high - low)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /**
     * Bilinear upsampling from model mask resolution (e.g. 256×256) to any output resolution.
     */
    fun sampleMaskBilinear(mask: SegmentationMask, normX: Float, normY: Float): Float {
        val mw = mask.width
        val mh = mask.height
        if (mw <= 0 || mh <= 0) return 1f
        val gx = (normX.coerceIn(0f, 1f) * (mw - 1))
        val gy = (normY.coerceIn(0f, 1f) * (mh - 1))
        val x0 = gx.toInt().coerceIn(0, mw - 1)
        val y0 = gy.toInt().coerceIn(0, mh - 1)
        val x1 = min(x0 + 1, mw - 1)
        val y1 = min(y0 + 1, mh - 1)
        val fx = gx - x0
        val fy = gy - y0

        val data = mask.foregroundConfidence
        val v00 = data[y0 * mw + x0]
        val v10 = data[y0 * mw + x1]
        val v01 = data[y1 * mw + x0]
        val v11 = data[y1 * mw + x1]

        val top = v00 + (v10 - v00) * fx
        val bot = v01 + (v11 - v01) * fx
        return (top + (bot - top) * fy).coerceIn(0f, 1f)
    }

    /**
     * Two-pass separable box blur approximating a Gaussian feather filter on the mask.
     */
    fun smoothMaskSeparable(mask: SegmentationMask, radius: Int): SegmentationMask {
        val r = radius.coerceIn(0, 6)
        if (r == 0 || mask.width < 3 || mask.height < 3) return mask
        val w = mask.width
        val h = mask.height
        val temp = FloatArray(w * h)
        val out = mask.foregroundConfidence.copyOf()

        repeat(2) {
            // Horizontal pass
            for (y in 0 until h) {
                val rowOff = y * w
                for (x in 0 until w) {
                    val xStart = max(0, x - r)
                    val xEnd = min(w - 1, x + r)
                    var sum = 0f
                    var count = 0
                    for (ix in xStart..xEnd) {
                        sum += out[rowOff + ix]
                        count++
                    }
                    temp[rowOff + x] = sum / count
                }
            }
            // Vertical pass
            for (x in 0 until w) {
                for (y in 0 until h) {
                    val yStart = max(0, y - r)
                    val yEnd = min(h - 1, y + r)
                    var sum = 0f
                    var count = 0
                    for (iy in yStart..yEnd) {
                        sum += temp[iy * w + x]
                        count++
                    }
                    out[y * w + x] = (sum / count).coerceIn(0f, 1f)
                }
            }
        }
        return SegmentationMask(w, h, out)
    }

    /**
     * Estimates average original background RGB color strictly from confident background pixels
     * near image edges so semi-transparent boundary hair pixels can be de-haloed gently.
     */
    fun estimateBorderBackgroundRgb(
        pixels: IntArray,
        width: Int,
        height: Int,
        mask: SegmentationMask
    ): Triple<Float, Float, Float> {
        var rSum = 0.0
        var gSum = 0.0
        var bSum = 0.0
        var count = 0
        val step = max(1, min(width, height) / 36)

        for (y in 0 until height step step) {
            val normY = if (height > 1) y.toFloat() / (height - 1) else 0f
            for (x in 0 until width step step) {
                val isBorder = x < width / 5 || x >= width * 4 / 5 || y < height / 4
                if (!isBorder) continue
                val normX = if (width > 1) x.toFloat() / (width - 1) else 0f
                val conf = sampleMaskBilinear(mask, normX, normY)
                if (conf < 0.15f) {
                    val c = pixels[y * width + x]
                    rSum += (c shr 16) and 0xFF
                    gSum += (c shr 8) and 0xFF
                    bSum += c and 0xFF
                    count++
                }
            }
        }

        if (count == 0) return Triple(240f, 240f, 240f)
        return Triple(
            (rSum / count).toFloat(),
            (gSum / count).toFloat(),
            (bSum / count).toFloat()
        )
    }

    /**
     * Gently removes old-background color spill from semi-transparent edge pixels without altering
     * opaque interior person features (face, eyes, skin, clothes).
     */
    fun decontaminateBoundaryChannel(
        pixelChannel: Int,
        bgChannel: Float,
        alpha: Float,
        strength: Float = 0.45f
    ): Float {
        if (alpha <= 0.08f || alpha >= 0.90f) return pixelChannel.toFloat()
        val denom = alpha.coerceAtLeast(0.35f)
        val unmixed = ((pixelChannel - (1f - alpha) * bgChannel) / denom).coerceIn(0f, 255f)
        val edgeWeight = (1f - abs(alpha - 0.5f) * 2f).coerceIn(0f, 1f) * strength.coerceIn(0f, 0.8f)
        return pixelChannel + (unmixed - pixelChannel) * edgeWeight
    }

    /**
     * Full pure-Kotlin compositing pass producing replaced ARGB pixel array.
     * Copies confident foreground pixels (>= 0.999f) bit-for-bit untouched.
     */
    fun compositeWithRefinedMask(
        pixels: IntArray,
        width: Int,
        height: Int,
        rawMask: SegmentationMask,
        targetColorArgb: Int,
        cutoutThreshold: Float,
        edgeFeather: Float
    ): IntArray {
        val feather = edgeFeather.coerceIn(0f, 1f)
        val threshold = cutoutThreshold.coerceIn(0.20f, 0.80f)
        val blurRadius = (feather * 3.0f).roundToInt().coerceIn(0, 3)
        val smoothed = if (blurRadius > 0) smoothMaskSeparable(rawMask, blurRadius) else rawMask
        val softBand = 0.04f + feather * 0.18f

        val (bgR, bgG, bgB) = estimateBorderBackgroundRgb(pixels, width, height, smoothed)
        val targetR = (targetColorArgb shr 16) and 0xFF
        val targetG = (targetColorArgb shr 8) and 0xFF
        val targetB = targetColorArgb and 0xFF
        val solidTarget = (0xFF shl 24) or (targetR shl 16) or (targetG shl 8) or targetB

        val out = IntArray(pixels.size)
        val denomW = (width - 1).coerceAtLeast(1).toFloat()
        val denomH = (height - 1).coerceAtLeast(1).toFloat()
        val decontamStrength = 0.25f + feather * 0.30f

        for (y in 0 until height) {
            val normY = y / denomH
            val rowOff = y * width
            for (x in 0 until width) {
                val idx = rowOff + x
                val normX = x / denomW
                val conf = sampleMaskBilinear(smoothed, normX, normY)
                val alpha = refineConfidence(conf, threshold, softBand)

                when {
                    alpha >= 0.999f -> {
                        // Preserve exact original person pixel untouched (face, hair, clothes, identity).
                        out[idx] = pixels[idx]
                    }
                    alpha <= 0.001f -> {
                        out[idx] = solidTarget
                    }
                    else -> {
                        val c = pixels[idx]
                        val origR = (c shr 16) and 0xFF
                        val origG = (c shr 8) and 0xFF
                        val origB = c and 0xFF

                        val fgR = decontaminateBoundaryChannel(origR, bgR, alpha, decontamStrength)
                        val fgG = decontaminateBoundaryChannel(origG, bgG, alpha, decontamStrength)
                        val fgB = decontaminateBoundaryChannel(origB, bgB, alpha, decontamStrength)

                        val nr = (fgR * alpha + targetR * (1f - alpha)).roundToInt().coerceIn(0, 255)
                        val ng = (fgG * alpha + targetG * (1f - alpha)).roundToInt().coerceIn(0, 255)
                        val nb = (fgB * alpha + targetB * (1f - alpha)).roundToInt().coerceIn(0, 255)
                        out[idx] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
                    }
                }
            }
        }
        return out
    }
}
