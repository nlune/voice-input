package org.futo.voiceinput.bubble

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import org.futo.voiceinput.settings.SettingsKey

internal data class BubbleAppearance(val sizeDp: Int = 48, val transparency: Int = 0, val vibrateOnHold: Boolean = true) {
    companion object {
        val sizes = listOf(40, 48, 56)
        const val maxTransparency = 70
        const val colorArgb = 0xFFFFD1E2.toInt()
        const val glyphColorArgb = 0xFF492338.toInt()
        val sizeSetting = SettingsKey(intPreferencesKey("bubble_size_dp"), 48)
        val transparencySetting = SettingsKey(intPreferencesKey("bubble_transparency"), 0)

        val vibrateOnHoldSetting = SettingsKey(booleanPreferencesKey("bubble_vibrate_on_hold"), true)

        fun opacity(percent: Int) = 1f - percent.coerceIn(0, maxTransparency) / 100f

        fun from(preferences: Preferences): BubbleAppearance {
            val size = preferences[sizeSetting.key]
            return BubbleAppearance(
                sizeDp = sizes.firstOrNull { it == size } ?: sizeSetting.default,
                transparency = (preferences[transparencySetting.key] ?: transparencySetting.default)
                    .coerceIn(0, maxTransparency),
                vibrateOnHold = preferences[vibrateOnHoldSetting.key] ?: vibrateOnHoldSetting.default
            )
        }
    }
}
