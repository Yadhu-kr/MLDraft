package com.draftforge.mlcounter.overlay

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.WindowManager
import com.draftforge.mlcounter.data.model.DraftSide
import com.draftforge.mlcounter.data.model.OverlayCalibration
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Single-frame screen capturer wrapping Android's read-only MediaProjection API.
 * Captures downscaled landscape frames, crops the 5 enemy draft slots, and closes Images safely.
 */
class DraftScreenCapturer(
    context: Context,
    private val mediaProjection: MediaProjection,
    private val onProjectionStopped: () -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var imageReader: ImageReader? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var currentWidth: Int = 0
    private var currentHeight: Int = 0
    private var currentDensity: Int = DisplayMetrics.DENSITY_DEFAULT

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            releaseInternal()
            onProjectionStopped()
        }
    }

    init {
        // Required on Android 14/15 BEFORE createVirtualDisplay().
        mediaProjection.registerCallback(projectionCallback, mainHandler)
    }

    private fun ensureVirtualDisplay(): Boolean {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getRealMetrics(metrics)
        val rawW = max(metrics.widthPixels, metrics.heightPixels) // expect landscape draft
        val rawH = minOf(metrics.widthPixels, metrics.heightPixels)
        val scale = (MAX_DIMENSION.toFloat() / max(rawW, 1)).coerceAtMost(1f)
        val targetW = (rawW * scale).roundToInt().coerceAtLeast(320)
        val targetH = (rawH * scale).roundToInt().coerceAtLeast(180)
        val density = metrics.densityDpi.coerceAtLeast(DisplayMetrics.DENSITY_DEFAULT)

        if (virtualDisplay != null && targetW == currentWidth && targetH == currentHeight) {
            return true
        }

        releaseSurfaceOnly()
        currentWidth = targetW
        currentHeight = targetH
        currentDensity = density

        val reader = ImageReader.newInstance(targetW, targetH, PixelFormat.RGBA_8888, 2)
        imageReader = reader
        virtualDisplay = mediaProjection.createVirtualDisplay(
            "DraftForgeCapture",
            targetW,
            targetH,
            currentDensity,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null,
            mainHandler
        )
        return virtualDisplay != null
    }

    /**
     * Captures the latest frame and extracts pixel signatures for the 5 enemy draft slots.
     */
    fun captureEnemySlotSignatures(
        calibration: OverlayCalibration,
        side: DraftSide
    ): List<HeroSignature>? {
        if (!ensureVirtualDisplay()) return null
        val reader = imageReader ?: return null

        val image = reader.acquireLatestImage() ?: return null
        val fullBitmap: Bitmap?
        try {
            val plane = image.planes[0]
            val buffer = plane.buffer
            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride
            val rowPadding = rowStride - pixelStride * image.width
            val bitmapWidth = image.width + (rowPadding / pixelStride)

            val temp = Bitmap.createBitmap(bitmapWidth, image.height, Bitmap.Config.ARGB_8888)
            temp.copyPixelsFromBuffer(buffer)
            fullBitmap = if (bitmapWidth != image.width) {
                Bitmap.createBitmap(temp, 0, 0, image.width, image.height).also { temp.recycle() }
            } else {
                temp
            }
        } finally {
            // Always release Image to prevent ImageReader buffer exhaustion.
            image.close()
        }

        if (fullBitmap == null) return null
        return try {
            val w = fullBitmap.width
            val h = fullBitmap.height
            val fullPixels = IntArray(w * h)
            fullBitmap.getPixels(fullPixels, 0, w, 0, 0, w, h)

            val rects = SlotCoordinateMapper.enemySlotRects(w, h, calibration, side)
            rects.map { rect ->
                val crop = HeroIconMatcher.cropPixels(fullPixels, w, rect)
                HeroIconMatcher.extractSignature(crop, rect.width, rect.height)
            }
        } finally {
            fullBitmap.recycle()
        }
    }

    private fun releaseSurfaceOnly() {
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { imageReader?.close() }
        imageReader = null
    }

    private fun releaseInternal() {
        releaseSurfaceOnly()
    }

    fun release() {
        runCatching { mediaProjection.unregisterCallback(projectionCallback) }
        releaseInternal()
        runCatching { mediaProjection.stop() }
    }

    companion object {
        private const val MAX_DIMENSION = 1280
    }
}
