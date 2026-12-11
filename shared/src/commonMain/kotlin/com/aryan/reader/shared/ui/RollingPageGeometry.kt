package com.aryan.reader.shared.ui

import kotlin.math.exp
import kotlin.math.sqrt

/** Coordinates are measured from the bound edge. The renderer mirrors them for RTL. */
internal class RollingPageGeometry(
    private val width: Float,
    height: Float,
    progress: Float,
    touchY: Float?
) {
    val edge = width * (1f - progress)
    val pivotY = height * 0.5f + ((touchY ?: height * 0.5f).coerceIn(0f, height) - height * 0.5f) * 0.08f

    // The crest migrates across the printed sheet while the whole page slides.
    // Its outer shoulder spreads as more of the sheet lifts away from the book.
    private val crest = 0.24f + 0.42f * progress
    private val lift = 0.26f * sqrt(progress) * (1f - exp(-progress / 0.018f))
    private val outerShoulder = 0.20f + 0.30f * progress
    private val bindingCompression = 0.075f * (1f - exp(-progress / 0.12f))
    private val freeEdgeLift = heightScale(1f) - 1f

    fun sourceX(fraction: Float): Float = width * fraction

    fun projectedX(fraction: Float): Float {
        val remaining = 1f - fraction
        val squared = remaining * remaining
        val fourth = squared * squared
        val perspective = (fraction - 0.5f) * (heightScale(fraction) - 1f)
        return edge + width * (-remaining + bindingCompression * fourth * fourth +
            perspective - 0.5f * fraction * freeEdgeLift)
    }

    fun heightScale(fraction: Float): Float {
        val shoulder = if (fraction < crest) 0.17f else outerShoulder
        val distance = (fraction - crest) / shoulder
        return 1f + lift * exp(-0.5f * distance * distance)
    }
}
