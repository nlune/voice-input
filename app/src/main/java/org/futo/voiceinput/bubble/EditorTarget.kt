package org.futo.voiceinput.bubble

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.InputMethod
import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Resources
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
import kotlin.math.roundToInt

internal data class EditorTarget(val generation: Long, val node: AccessibilityNodeInfo)
internal data class KeyboardTarget(
    val editor: EditorTarget, val bounds: Rect, val availableHeight: Int, val usableScreen: Rect
)

internal fun availableBubbleHeight(keyboardTop: Int, topInset: Int, density: Float): Int? {
    val height = keyboardTop - topInset - (8 * density).roundToInt()
    return height.takeIf { it >= (48 * density).roundToInt() }
}

internal fun Context.editorResourceName(info: EditorInfo): String? {
    if (info.fieldId <= 0 || info.packageName.isNullOrEmpty()) return null
    return try {
        packageManager.getResourcesForApplication(info.packageName).getResourceName(info.fieldId)
    } catch (_: PackageManager.NameNotFoundException) {
        null
    } catch (_: Resources.NotFoundException) {
        null
    }
}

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

private fun focusedEditor(focus: AccessibilityNodeInfo): AccessibilityNodeInfo? {
    if (focus.isFocused && focus.isEditable) return focus
    if (focus.className != "android.webkit.WebView") return null

    // Chromium can return its host while the actual input focus is on a
    // virtual descendant. Require one explicitly focused editor in that host.
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(focus)
    var examined = 0
    var editor: AccessibilityNodeInfo? = null
    while (queue.isNotEmpty()) {
        val node = queue.removeFirst()
        if (++examined + queue.size + node.childCount > 128) return null
        if (node.isFocused && node.isEditable) {
            if (editor != null) return null
            editor = node
        }
        for (index in 0 until node.childCount) {
            node.getChild(index)?.let(queue::addLast)
        }
    }
    return editor
}

@RequiresApi(33)
internal fun AccessibilityService.keyboardTarget(
    generation: Long,
    info: EditorInfo?,
    editorResourceName: String?,
    method: InputMethod?
): KeyboardTarget? {
    if (info == null || info.packageName.isNullOrEmpty() || method?.currentInputStarted != true ||
        method.currentInputConnection == null || info !== method.currentInputEditorInfo) return null
    if (getSystemService(KeyguardManager::class.java).isKeyguardLocked ||
        !getSystemService(PowerManager::class.java).isInteractive) return null
    val displays = windowsOnAllDisplays
    // Android can route a secondary display's editor to the default display's
    // keyboard. InputMethod exposes no display ID to disambiguate that session.
    for (i in 0 until displays.size()) {
        if (displays.keyAt(i) != Display.DEFAULT_DISPLAY &&
            displays.valueAt(i).any {
                it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD ||
                    (it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.isFocused)
            }) return null
    }
    val windows = displays[Display.DEFAULT_DISPLAY] ?: return null
    val app = windows.singleOrNull { it.isFocused && it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
        ?: return null
    val keyboard = windows.singleOrNull { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
        ?: return null
    if (app.displayId != Display.DEFAULT_DISPLAY || keyboard.displayId != app.displayId) return null
    // Ask for input focus directly. Fetching the app root first also requests
    // unrelated descendants while the app is laying out its keyboard.
    val focus = findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.takeIf { it.windowId == app.id }
        ?: app.getRoot(0)?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return null
    val node = focusedEditor(focus) ?: return null
    if (node.windowId != app.id || node.packageName?.toString() != info.packageName ||
        !node.isEnabled || !node.isVisibleToUser || !node.isFocused || !node.isEditable ||
        !allowsDictation(info.inputType, node.inputType, node.isPassword)) return null

    val viewId = node.viewIdResourceName
    // A virtual WebView/Compose node can publish an HTML ID or test tag. Only
    // Android resource names can be compared to EditorInfo's integer field ID.
    if (editorResourceName != null && viewId?.contains(":id/") == true && editorResourceName != viewId) return null

    // Avoid offering a second microphone over FUTO's own voice IME.
    val keyboardPackage = keyboard.getRoot(0)?.packageName ?: return null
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
    val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
        WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
    )
    val usableScreen = Rect(screen).apply { inset(insets) }
    val height = availableBubbleHeight(bounds.top, usableScreen.top, resources.displayMetrics.density) ?: return null
    return KeyboardTarget(EditorTarget(generation, node), bounds, height, usableScreen)
}
