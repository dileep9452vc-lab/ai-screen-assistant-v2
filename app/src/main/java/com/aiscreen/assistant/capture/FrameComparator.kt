package com.aiscreen.assistant.capture

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs

class FrameComparator(
    private val sampleWidth: Int = 64,
    private val sampleHeight: Int = 64,
    private val pixelTolerance: Int = 18
) {
    private var previousLuma: IntArray? = null

    fun computeDiffPercent(bitmap: Bitmap): Float {
        val scaled = Bitmap.createScaledBitmap(bitmap, sampleWidth, sampleHeight, false)
        val total = sampleWidth * sampleHeight
        val currentLuma = IntArray(total)
        val pixels = IntArray(total)
        scaled.getPixels(pixels, 0, sampleWidth, 0, 0, sampleWidth, sampleHeight)
        if (scaled !== bitmap) scaled.recycle()

        for (i in 0 until total) {
            val c = pixels[i]
            currentLuma[i] = (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000
        }

        val prev = previousLuma
        previousLuma = currentLuma
        if (prev == null) return 100f

        var changed = 0
        for (i in 0 until total) {
            if (abs(currentLuma[i] - prev[i]) > pixelTolerance) changed++
        }
        return (changed * 100f) / total
    }

    fun reset() {
        previousLuma = null
    }
}