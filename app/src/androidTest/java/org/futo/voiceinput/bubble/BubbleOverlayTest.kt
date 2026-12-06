package org.futo.voiceinput.bubble

import android.content.ContextWrapper
import android.graphics.Rect
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import org.futo.voiceinput.R
import org.futo.voiceinput.settings.SettingsActivity
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

@SdkSuppress(minSdkVersion = 33)
class BubbleOverlayTest {
    @Test
    fun cancelAndFinishHaveDistinctActionsAndStatuses() {
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                var window: ViewGroup? = null
                val windows = object : WindowManager by activity.windowManager {
                    override fun addView(view: View, params: ViewGroup.LayoutParams) { window = view as ViewGroup }
                    override fun updateViewLayout(view: View, params: ViewGroup.LayoutParams) {}
                }
                val context = object : ContextWrapper(activity) {
                    override fun getSystemService(name: String): Any? =
                        if (name == WINDOW_SERVICE) windows else super.getSystemService(name)
                }
                var finishes = 0
                var cancels = 0
                val overlay = BubbleOverlay(context, { finishes++ }, { cancels++ }, {}, {})
                val target = KeyboardTarget(
                    EditorTarget(1, AccessibilityNodeInfo()), Rect(0, 400, 400, 800), 200, Rect(0, 0, 400, 800)
                )
                overlay.show(target, BubblePhase.STARTING, false, null)
                val controls = checkNotNull(window).getChildAt(0) as ViewGroup
                val pill = controls.getChildAt(0) as RecordingPill
                val cancel = pill.getChildAt(0)
                val meter = pill.getChildAt(1)
                val finish = pill.getChildAt(2)
                assertEquals(context.getString(R.string.bubble_cancel), cancel.contentDescription)
                assertEquals(context.getString(R.string.bubble_starting), meter.contentDescription)
                assertFalse(finish.isEnabled)

                overlay.show(target, BubblePhase.LISTENING, false, null)
                assertSame(pill, controls.getChildAt(0))
                assertEquals(context.getString(R.string.bubble_listening), meter.contentDescription)
                assertEquals(context.getString(R.string.bubble_finish), finish.contentDescription)
                assertTrue(finish.isEnabled)
                cancel.performClick()
                assertEquals(1, cancels)
                assertEquals(0, finishes)
                finish.performClick()
                assertEquals(1, finishes)
            }
        }
    }

    @Test
    fun idleDrawingShrinksButItsOuterEdgeStillStartsDictation() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        lateinit var button: MovableMicButton
        var taps = 0
        fun edgeAlpha(): Int {
            val bitmap = Bitmap.createBitmap(button.width, button.height, Bitmap.Config.ARGB_8888)
            button.draw(Canvas(bitmap))
            return Color.alpha(bitmap.getPixel(button.width / 20, button.height / 2))
        }
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                button = MovableMicButton(activity, {}, { _, _ -> }, {}).apply {
                    setBackgroundColor(Color.BLACK)
                    setOnClickListener { taps++ }
                }
                activity.addContentView(button, ViewGroup.LayoutParams(100, 100))
            }
            instrumentation.waitForIdleSync()
            scenario.onActivity { assertEquals(255, edgeAlpha()) }
            SystemClock.sleep(5400)
            scenario.onActivity {
                assertEquals(0, edgeAlpha())
                val time = SystemClock.uptimeMillis()
                for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                    val event = MotionEvent.obtain(time, time, action, 5f, 50f, 0)
                    try { button.dispatchTouchEvent(event) } finally { event.recycle() }
                }
                assertEquals(255, edgeAlpha())
            }
            instrumentation.waitForIdleSync()
            assertEquals(1, taps)
        }
    }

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
                val overlay = BubbleOverlay(context, {}, {}, {}, {})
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
