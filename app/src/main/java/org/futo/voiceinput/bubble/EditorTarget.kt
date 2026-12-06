package org.futo.voiceinput.bubble

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.InputMethod
import android.app.KeyguardManager
import android.graphics.Rect
import android.graphics.Region
import android.os.PowerManager
import android.text.InputType
import android.view.Display
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.view.inputmethod.EditorInfo
import androidx.annotation.RequiresApi

internal data class EditorTarget(val generation: Long, val node: AccessibilityNodeInfo)
internal data class KeyboardTarget(val editor: EditorTarget, val bounds: Rect)

private fun isPassword(type: Int): Boolean {
    val variation = type and InputType.TYPE_MASK_VARIATION
    return when (type and InputType.TYPE_MASK_CLASS) {
        InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
        else -> false
    }
}

internal fun allowsDictation(editorType: Int, nodeType: Int, nodePassword: Boolean): Boolean {
    val knownEditor = when (editorType and InputType.TYPE_MASK_CLASS) {
        InputType.TYPE_CLASS_TEXT, InputType.TYPE_CLASS_NUMBER,
        InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_DATETIME -> true
        else -> false
    }
    return knownEditor && !nodePassword && !isPassword(editorType) && !isPassword(nodeType)
}

@RequiresApi(33)
internal fun AccessibilityService.keyboardTarget(
    generation: Long,
    info: EditorInfo?,
    method: InputMethod?
): KeyboardTarget? {
    if (info == null || info.packageName.isNullOrEmpty() || method?.currentInputStarted != true ||
        method.currentInputConnection == null || info !== method.currentInputEditorInfo) return null
    if (getSystemService(KeyguardManager::class.java).isKeyguardLocked ||
        !getSystemService(PowerManager::class.java).isInteractive) return null
    val displays = windowsOnAllDisplays
    // InputMethod does not expose its display ID. A second visible IME makes
    // the association between the editor session and the default display ambiguous.
    for (i in 0 until displays.size()) {
        if (displays.keyAt(i) != Display.DEFAULT_DISPLAY &&
            displays.valueAt(i).any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }) return null
    }
    val windows = displays[Display.DEFAULT_DISPLAY] ?: return null
    val app = windows.singleOrNull { it.isFocused && it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
        ?: return null
    val keyboard = windows.singleOrNull { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
        ?: return null
    if (app.displayId != Display.DEFAULT_DISPLAY || keyboard.displayId != app.displayId) return null
    val root = app.root ?: return null
    val node = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return null
    if (node.windowId != app.id || node.packageName?.toString() != info.packageName ||
        !node.isEnabled || !node.isVisibleToUser || !node.isFocused || !node.isEditable ||
        !allowsDictation(info.inputType, node.inputType, node.isPassword)) return null

    // Avoid offering a second microphone over FUTO's own voice IME.
    val keyboardPackage = keyboard.root?.packageName ?: return null
    if (keyboardPackage.toString() == packageName) return null
    val region = Region().also(keyboard::getRegionInScreen)
    val bounds = region.bounds
    val metrics = getSystemService(WindowManager::class.java).maximumWindowMetrics
    val screen = metrics.bounds
    val nav = metrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars())
    if (bounds.isEmpty || bounds.left > screen.left + nav.left ||
        bounds.right < screen.right - nav.right || bounds.bottom < screen.bottom - nav.bottom ||
        bounds.top <= screen.top) return null
    // A floating keyboard and a separate navigation strip can have a docked-
    // looking bounding box. Verify the touchable region above that strip.
    val row = (32 * resources.displayMetrics.density).toInt()
    val bottomRow = minOf(bounds.bottom, screen.bottom - nav.bottom) - row / 2
    if (bottomRow <= bounds.top + row) return null
    for (quarter in 1..3) {
        val x = bounds.left + quarter * bounds.width() / 4
        if (!region.contains(x, bottomRow) || !region.contains(x, bounds.centerY())) return null
    }
    return KeyboardTarget(EditorTarget(generation, node), bounds)
}
