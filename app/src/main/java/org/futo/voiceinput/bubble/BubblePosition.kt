package org.futo.voiceinput.bubble

import kotlin.math.roundToInt

/** Coordinates within the space left after subtracting the overlay and system insets. */
internal data class BubblePosition(val x: Float, val y: Float) {
    companion object {
        fun fraction(pixel: Int, start: Int, end: Int): Float =
            if (end <= start) 0f else ((pixel - start).toFloat() / (end - start)).coerceIn(0f, 1f)

        fun pixel(fraction: Float, start: Int, end: Int): Int =
            start + ((end - start).coerceAtLeast(0) * fraction.coerceIn(0f, 1f)).roundToInt()
    }
}
