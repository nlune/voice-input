package org.futo.voiceinput.bubble

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import org.futo.voiceinput.settings.SettingsKey

internal data class BubbleAppearance(val sizeDp: Int = 48, val transparency: Int = 0) {
    companion object {
        val sizes = listOf(40, 48, 56)
        const val maxTransparency = 70
        const val colorArgb = 0xFF363C4A.toInt()
        val sizeSetting = SettingsKey(intPreferencesKey("bubble_size_dp"), 48)
        val transparencySetting = SettingsKey(intPreferencesKey("bubble_transparency"), 0)

        fun opacity(percent: Int) = 1f - percent.coerceIn(0, maxTransparency) / 100f

        fun from(preferences: Preferences): BubbleAppearance {
            val size = preferences[sizeSetting.key]
            return BubbleAppearance(
                sizeDp = sizes.firstOrNull { it == size } ?: sizeSetting.default,
                transparency = (preferences[transparencySetting.key] ?: transparencySetting.default)
                    .coerceIn(0, maxTransparency)
            )
        }
    }
}
