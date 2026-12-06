package org.futo.voiceinput.bubble

import android.content.ContextWrapper
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.filters.SdkSuppress
import org.futo.voiceinput.settings.SettingsActivity
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

@SdkSuppress(minSdkVersion = 33)
class BubbleOverlayTest {
    @Test
    fun hidesAndShowsAgainBeforeFirstTraversal() {
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val activityWindows = activity.windowManager
                var window: View? = null
                val windows = object : WindowManager by activityWindows {
                    override fun addView(view: View, params: ViewGroup.LayoutParams) {
                        // Use the activity's token while exercising the real window manager.
                        (params as WindowManager.LayoutParams).type =
                            WindowManager.LayoutParams.TYPE_APPLICATION
                        activityWindows.addView(view, params)
                        window = view
                    }
                }
                val context = object : ContextWrapper(activity) {
                    override fun getSystemService(name: String): Any? =
                        if (name == WINDOW_SERVICE) windows else super.getSystemService(name)
                }
                val overlay = BubbleOverlay(context, {}, {}, {})
                val target = KeyboardTarget(
                    EditorTarget(1, AccessibilityNodeInfo()), Rect(0, 400, 400, 800), 200, Rect(0, 0, 400, 800)
                )
                try {
                    overlay.show(target, BubblePhase.IDLE, false, null)
                    val content = checkNotNull(window)
                    overlay.hide()
                    assertNull(content.parent)
                    overlay.show(target, BubblePhase.IDLE, false, null)
                    assertNotNull(content.parent)
                    overlay.hide()
                    assertNull(content.parent)
                } finally {
                    window?.takeIf { it.parent != null }?.let(activityWindows::removeViewImmediate)
                }
            }
        }
    }
}
