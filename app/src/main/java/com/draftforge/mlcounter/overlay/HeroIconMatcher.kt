package com.draftforge.mlcounter.overlay

import com.draftforge.mlcounter.data.model.DraftSide
import com.draftforge.mlcounter.data.model.OverlayCalibration
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class HeroSignature(
    val gridRgb: FloatArray,
    val colorHist: FloatArray,
    val luminanceVariance: Float
) {
    val isLikelyEmpty: Boolean get() = luminanceVariance < 0.008f

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is HeroSignature) return false
        return gridRgb.contentEquals(other.gridRgb) &&
            colorHist.contentEquals(other.colorHist) &&
            luminanceVariance == other.luminanceVariance
    }

    override fun hashCode(): Int {
        var result = gridRgb.contentHashCode()
        result = 31 * result + colorHist.contentHashCode()
        result = 31 * result + luminanceVariance.hashCode()
        return result
    }
}

data class MatchResult(
    val heroId: Int,
    val confidence: Float
)

data class PixelRect(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int
)

object SlotCoordinateMapper {
    fun enemySlotRects(
        frameWidth: Int,
        frameHeight: Int,
        calibration: OverlayCalibration,
        side: DraftSide
    ): List<PixelRect> {
        val centerX = if (side == DraftSide.BLUE) {
            calibration.blueEnemyColumnX
        } else {
            calibration.redEnemyColumnX
        }
        val boxW = (frameWidth * calibration.slotWidthFrac).toInt().coerceIn(8, frameWidth)
        val boxH = (frameHeight * calibration.slotHeightFrac).toInt().coerceIn(8, frameHeight)

        return (0 until 5).map { idx ->
            val cy = calibration.firstSlotY + idx * calibration.slotSpacingY
            val left = ((centerX * frameWidth) - boxW / 2f).toInt().coerceIn(0, frameWidth - boxW)
            val top = ((cy * frameHeight) - boxH / 2f).toInt().coerceIn(0, frameHeight - boxH)
            PixelRect(left = left, top = top, width = boxW, height = boxH)
        }
    }
}

/**
 * Pure-JVM ARGB portrait signature extractor and cosine/histogram matcher.
 * No Android Bitmap dependency so it runs cleanly in fast JVM unit tests.
 */
object HeroIconMatcher {

    private const val GRID = 8
    private const val HIST_BINS_PER_CHANNEL = 8 // 24-bin RGB histogram

    fun extractSignature(pixels: IntArray, width: Int, height: Int): HeroSignature {
        require(width > 0 && height > 0) { "Invalid dimensions: ${width}x${height}" }
        require(pixels.size >= width * height) { "Pixel buffer too small" }

        val gridRgb = FloatArray(GRID * GRID * 3)
        val hist = FloatArray(HIST_BINS_PER_CHANNEL * 3)

        val half = GRID / 2f
        val maxDistSq = half * half
        var lumSum = 0f
        var lumSqSum = 0f
        var counted = 0

        for (gy in 0 until GRID) {
            for (gx in 0 until GRID) {
                val dx = (gx + 0.5f) - half
                val dy = (gy + 0.5f) - half
                // Circular mask ignores rounded/diamond MLBB draft slot corners.
                val mask = if (dx * dx + dy * dy <= maxDistSq * 1.08f) 1f else 0.15f

                val x0 = (gx * width) / GRID
                val x1 = max(x0 + 1, ((gx + 1) * width) / GRID)
                val y0 = (gy * height) / GRID
                val y1 = max(y0 + 1, ((gy + 1) * height) / GRID)

                var rAcc = 0f
                var gAcc = 0f
                var bAcc = 0f
                var n = 0

                for (y in y0 until min(y1, height)) {
                    val rowOff = y * width
                    for (x in x0 until min(x1, width)) {
                        val argb = pixels[rowOff + x]
                        val r = ((argb ushr 16) and 0xFF) / 255f
                        val g = ((argb ushr 8) and 0xFF) / 255f
                        val b = (argb and 0xFF) / 255f
                        rAcc += r
                        gAcc += g
                        bAcc += b
                        n++

                        if (mask >= 1f) {
                            hist[(r * (HIST_BINS_PER_CHANNEL - 1)).toInt()] += 1f
                            hist[HIST_BINS_PER_CHANNEL + (g * (HIST_BINS_PER_CHANNEL - 1)).toInt()] += 1f
                            hist[HIST_BINS_PER_CHANNEL * 2 + (b * (HIST_BINS_PER_CHANNEL - 1)).toInt()] += 1f
                            val lum = 0.299f * r + 0.587f * g + 0.114f * b
                            lumSum += lum
                            lumSqSum += lum * lum
                            counted++
                        }
                    }
                }

                val inv = if (n > 0) 1f / n else 0f
                val base = (gy * GRID + gx) * 3
                gridRgb[base] = rAcc * inv * mask
                gridRgb[base + 1] = gAcc * inv * mask
                gridRgb[base + 2] = bAcc * inv * mask
            }
        }

        val histNorm = hist.sum().takeIf { it > 0f } ?: 1f
        for (i in hist.indices) hist[i] /= histNorm

        val variance = if (counted > 0) {
            val mean = lumSum / counted
            (lumSqSum / counted - mean * mean).coerceAtLeast(0f)
        } else 0f

        return HeroSignature(
            gridRgb = zeroMeanNormalize(gridRgb),
            colorHist = hist,
            luminanceVariance = variance
        )
    }

    fun match(
        query: HeroSignature,
        candidates: Map<Int, HeroSignature>,
        minConfidence: Float = 0.72f
    ): MatchResult? {
        if (query.isLikelyEmpty || candidates.isEmpty()) return null

        var bestId = -1
        var bestScore = -1f

        for ((heroId, cand) in candidates) {
            val gridSim = cosineSimilarity(query.gridRgb, cand.gridRgb).coerceIn(0f, 1f)
            val histSim = histogramIntersection(query.colorHist, cand.colorHist)
            val score = 0.70f * gridSim + 0.30f * histSim
            if (score > bestScore) {
                bestScore = score
                bestId = heroId
            }
        }

        return if (bestId != -1 && bestScore >= minConfidence) {
            MatchResult(heroId = bestId, confidence = bestScore)
        } else {
            null
        }
    }

    private fun zeroMeanNormalize(v: FloatArray): FloatArray {
        val mean = v.sum() / v.size
        val out = FloatArray(v.size)
        var normSq = 0f
        for (i in v.indices) {
            val d = v[i] - mean
            out[i] = d
            normSq += d * d
        }
        val norm = sqrt(normSq)
        if (norm > 1e-6f) {
            for (i in out.indices) out[i] /= norm
        }
        return out
    }

    private fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        var dot = 0f
        for (i in a.indices) dot += a[i] * b[i]
        return dot
    }

    private fun histogramIntersection(a: FloatArray, b: FloatArray): Float {
        var sum = 0f
        for (i in a.indices) sum += min(a[i], b[i])
        // Each channel sums to 1/3, total intersection is in [0, 1].
        return sum.coerceIn(0f, 1f)
    }

    fun cropPixels(
        fullPixels: IntArray,
        frameWidth: Int,
        rect: PixelRect
    ): IntArray {
        val out = IntArray(rect.width * rect.height)
        for (y in 0 until rect.height) {
            val srcPos = (rect.top + y) * frameWidth + rect.left
            val dstPos = y * rect.width
            System.arraycopy(fullPixels, srcPos, out, dstPos, rect.width)
        }
        return out
    }

    @Suppress("unused")
    fun brightnessDiff(a: FloatArray, b: FloatArray): Float {
        var diff = 0f
        for (i in a.indices) diff += abs(a[i] - b[i])
        return diff / a.size
    }
}
