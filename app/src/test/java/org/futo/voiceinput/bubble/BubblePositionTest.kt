package org.futo.voiceinput.bubble

import org.junit.Assert.assertEquals
import org.junit.Test

class BubblePositionTest {
    @Test fun dropKeepsItsRelativeLocationAcrossScreenSizes() {
        val x = BubblePosition.fraction(pixel = 130, start = 10, end = 490)
        assertEquals(130, BubblePosition.pixel(x, 10, 490))
        assertEquals(260, BubblePosition.pixel(x, 20, 980))
    }

    @Test fun draggingPastEitherEdgeStopsAtTheEdge() {
        assertEquals(0f, BubblePosition.fraction(-100, 8, 280), 0f)
        assertEquals(1f, BubblePosition.fraction(900, 8, 280), 0f)
    }

    @Test fun anOverlayThatFillsTheAvailableSpaceStaysAtTheStart() {
        assertEquals(0f, BubblePosition.fraction(250, 12, 12), 0f)
        assertEquals(12, BubblePosition.pixel(0.75f, 12, 12))
    }
}
