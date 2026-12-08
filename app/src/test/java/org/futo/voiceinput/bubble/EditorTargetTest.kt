package org.futo.voiceinput.bubble

import android.text.InputType
import org.junit.Assert.*
import org.junit.Test

class EditorTargetTest {
    private val text = InputType.TYPE_CLASS_TEXT
    private val number = InputType.TYPE_CLASS_NUMBER

    @Test fun requiresKnownEditorType() {
        assertFalse(allowsDictation(InputType.TYPE_NULL, text, false))
        assertTrue(allowsDictation(text, InputType.TYPE_NULL, false))
    }

    @Test fun keyboardWithNoRoomAboveItStillHasSpaceForAnOverlay() {
        assertEquals(600, availableBubbleHeight(keyboardTop = 12, topInset = 12, usableHeight = 600, density = 1f))
        assertEquals(48, availableBubbleHeight(keyboardTop = 68, topInset = 12, usableHeight = 600, density = 1f))
    }

    @Test fun excludesEveryPasswordVariationFromEitherSource() {
        for (type in listOf(
            text or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            text or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            text or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            number or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        )) {
            assertFalse(allowsDictation(type, text, false))
            assertFalse(allowsDictation(text, type, false))
        }
        assertFalse(allowsDictation(text, text, true))
    }

    @Test fun acceptsOrdinaryTextAndNumbersWithFlags() {
        assertTrue(allowsDictation(text or InputType.TYPE_TEXT_FLAG_MULTI_LINE, text, false))
        assertTrue(allowsDictation(number or InputType.TYPE_NUMBER_FLAG_DECIMAL, number, false))
    }
}
