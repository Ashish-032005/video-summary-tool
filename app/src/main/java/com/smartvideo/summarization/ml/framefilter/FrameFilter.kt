package com.smartvideo.summarization.ml.framefilter

import android.graphics.Bitmap
import android.graphics.Color
import com.smartvideo.summarization.utils.AppConstants
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * Decides whether the current frame is visually different enough from the previous
 * selected frame to be worth processing.
 *
 * Combines two signals:
 *   1. Perceptual hash (downscaled 16x16 average-hash → 256-bit signature).
 *   2. RGB histogram L1 distance.
 *
 * Both are cheap to compute on mobile devices.
 *
 * Call sites should hold an instance per video session to track previous state.
 */
@Singleton
class FrameFilter @Inject constructor() {

    private var lastHash: LongArray? = null
    private var lastHistogram: IntArray? = null
    private var lastAcceptedTime: Long = 0L

    fun reset() {
        lastHash = null
        lastHistogram = null
        lastAcceptedTime = 0L
    }

    /**
     * Returns true if the frame should be kept (i.e. it's visually different enough
     * from the last accepted frame). Updates internal state when a frame is kept.
     */
    fun shouldKeep(bitmap: Bitmap): Boolean {
        val now = System.currentTimeMillis()
        if (now - lastAcceptedTime < AppConstants.MIN_FRAME_INTERVAL_MS && lastHash != null) {
            // Throttle by time — too soon since last accepted frame.
            return false
        }
        val hash = perceptualHash(bitmap)
        val histogram = rgbHistogram(bitmap)
        val prevHash = lastHash
        val prevHist = lastHistogram
        if (prevHash == null || prevHist == null) {
            lastHash = hash
            lastHistogram = histogram
            lastAcceptedTime = now
            return true
        }
        val hamming = hammingDistance(prevHash, hash).toDouble() /
            (AppConstants.FRAME_HASH_SIZE * AppConstants.FRAME_HASH_SIZE)
        val histDiff = histogramL1(prevHist, histogram)
        // Weighted composite — both must agree somewhat.
        val score = 0.6 * hamming + 0.4 * histDiff
        return if (score >= AppConstants.FRAME_DIFF_THRESHOLD) {
            lastHash = hash
            lastHistogram = histogram
            lastAcceptedTime = now
            true
        } else false
    }

    // ─── Perceptual (average) hash ───────────────────────────────────────────

    private fun perceptualHash(bitmap: Bitmap): LongArray {
        val s = AppConstants.FRAME_HASH_SIZE
        val scaled = Bitmap.createScaledBitmap(bitmap, s, s, true)
        val pixels = IntArray(s * s)
        scaled.getPixels(pixels, 0, s, 0, 0, s, s)
        val grayscale = IntArray(s * s)
        var sum = 0L
        for (i in pixels.indices) {
            val p = pixels[i]
            val g = (Color.red(p) * 0.299 + Color.green(p) * 0.587 + Color.blue(p) * 0.114).toInt()
            grayscale[i] = g
            sum += g
        }
        val avg = (sum / pixels.size).toInt()
        // Store as packed longs (64 bits each).
        val nLongs = (pixels.size + 63) / 64
        val out = LongArray(nLongs)
        for (i in grayscale.indices) {
            if (grayscale[i] >= avg) {
                val li = i / 64
                val bi = i % 64
                out[li] = out[li] or (1L shl bi)
            }
        }
        if (scaled != bitmap) scaled.recycle()
        return out
    }

    private fun hammingDistance(a: LongArray, b: LongArray): Int {
        var d = 0
        val n = minOf(a.size, b.size)
        for (i in 0 until n) d += java.lang.Long.bitCount(a[i] xor b[i])
        return d
    }

    // ─── RGB Histogram (8 bins / channel) ────────────────────────────────────

    private fun rgbHistogram(bitmap: Bitmap): IntArray {
        val bins = 8
        val out = IntArray(bins * 3)
        val targetW = 64
        val targetH = 64
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        val pixels = IntArray(targetW * targetH)
        scaled.getPixels(pixels, 0, targetW, 0, 0, targetW, targetH)
        for (p in pixels) {
            val r = (Color.red(p) * bins / 256).coerceIn(0, bins - 1)
            val g = (Color.green(p) * bins / 256).coerceIn(0, bins - 1)
            val b = (Color.blue(p) * bins / 256).coerceIn(0, bins - 1)
            out[r]++
            out[bins + g]++
            out[2 * bins + b]++
        }
        if (scaled != bitmap) scaled.recycle()
        return out
    }

    private fun histogramL1(a: IntArray, b: IntArray): Double {
        var diff = 0L
        var total = 0L
        val n = minOf(a.size, b.size)
        for (i in 0 until n) {
            diff += abs(a[i] - b[i])
            total += a[i] + b[i]
        }
        return if (total <= 0) 0.0 else diff.toDouble() / total
    }
}
