package org.futo.voiceinput.bubble

import androidx.datastore.preferences.core.preferencesOf
import org.junit.Assert.assertEquals
import org.junit.Test

class BubbleAppearanceTest {
    @Test fun existingInstallKeepsOriginalAppearance() {
        assertEquals(BubbleAppearance(48, 0), BubbleAppearance.from(preferencesOf()))
    }

    @Test fun colorPreferenceRestoresPinkAndDefaultsToBlue() {
        fun read(key: String) = BubbleAppearance.from(preferencesOf(BubbleAppearance.colorSetting.key to key)).color
        assertEquals(BubbleColor.DUSTY_PINK, read("dusty_pink"))
        assertEquals(BubbleColor.BABY_BLUE, read("baby_blue"))
        assertEquals(BubbleColor.BABY_BLUE, read("unknown"))
        assertEquals(BubbleColor.BABY_BLUE, BubbleAppearance.from(preferencesOf()).color)
    }

    @Test fun storedChoicesControlDiameterAndOpacity() {
        val appearance = BubbleAppearance.from(preferencesOf(
            BubbleAppearance.sizeSetting.key to 40,
            BubbleAppearance.transparencySetting.key to 60
        ))
        assertEquals(40, appearance.sizeDp)
        assertEquals(0.4f, BubbleAppearance.opacity(appearance.transparency), 0.001f)
    }

    @Test fun outOfRangePreferencesLeaveAnOperableBubble() {
        val appearance = BubbleAppearance.from(preferencesOf(
            BubbleAppearance.sizeSetting.key to -1,
            BubbleAppearance.transparencySetting.key to 100
        ))
        assertEquals(48, appearance.sizeDp)
        assertEquals(0.3f, BubbleAppearance.opacity(appearance.transparency), 0.001f)
    }
}
