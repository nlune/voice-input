package org.futo.voiceinput.bubble

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import org.futo.voiceinput.settings.SettingsKey

internal enum class BubbleColor(val key: String, val background: Int, val ink: Int) {
    BABY_BLUE("baby_blue", 0xFFC9DBE7.toInt(), 0xFF293C49.toInt()),
    DUSTY_PINK("dusty_pink", 0xFFE2CFD6.toInt(), 0xFF45373E.toInt());

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: BABY_BLUE
    }
}

internal data class BubbleAppearance(
    val sizeDp: Int = 48,
    val transparency: Int = 0,
    val vibrateOnHold: Boolean = true,
    val color: BubbleColor = BubbleColor.BABY_BLUE
) {
    companion object {
        val sizes = listOf(40, 48, 56)
        const val maxTransparency = 70
        val colorSetting = SettingsKey(stringPreferencesKey("bubble_color"), BubbleColor.BABY_BLUE.key)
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
                vibrateOnHold = preferences[vibrateOnHoldSetting.key] ?: vibrateOnHoldSetting.default,
                color = BubbleColor.fromKey(preferences[colorSetting.key])
            )
        }
    }
}
