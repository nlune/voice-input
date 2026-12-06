package org.futo.voiceinput.bubble

import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.test.core.app.ActivityScenario
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import org.futo.voiceinput.settings.SettingsActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@SdkSuppress(minSdkVersion = 33)
class MovableMicButtonTest {
    @Test fun tapClicksButHeldDragMovesAndCancellationNeverClicks() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        var taps = 0
        var holds = 0
        var deltaX = 0f
        var deltaY = 0f
        val releases = mutableListOf<Boolean>()
        lateinit var button: MovableMicButton

        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                button = MovableMicButton(activity, { holds++ }, { x, y ->
                    deltaX = x
                    deltaY = y
                }, releases::add)
                button.setOnClickListener { taps++ }
                val root = activity.findViewById<ViewGroup>(android.R.id.content)
                root.addView(button, FrameLayout.LayoutParams(200, 200))
            }
            instrumentation.waitForIdleSync()
            var downTime = 0L
            fun send(action: Int, x: Float = 40f, y: Float = 40f) {
                instrumentation.runOnMainSync {
                    val now = SystemClock.uptimeMillis()
                    if (action == MotionEvent.ACTION_DOWN) downTime = now
                    val event = MotionEvent.obtain(downTime, now, action, x, y, 0)
                    try { button.dispatchTouchEvent(event) } finally { event.recycle() }
                }
            }
            fun hold() {
                send(MotionEvent.ACTION_DOWN)
                SystemClock.sleep((ViewConfiguration.getLongPressTimeout() + ViewConfiguration.getTapTimeout() + 150).toLong())
                instrumentation.waitForIdleSync()
            }

            send(MotionEvent.ACTION_DOWN)
            send(MotionEvent.ACTION_UP)
            instrumentation.waitForIdleSync()
            assertEquals(1, taps)

            hold()
            assertEquals(1, holds)
            send(MotionEvent.ACTION_MOVE, 160f, 110f)
            assertEquals(120f, deltaX, 0f)
            assertEquals(70f, deltaY, 0f)
            send(MotionEvent.ACTION_UP, 160f, 110f)
            assertEquals(listOf(true), releases)

            hold()
            send(MotionEvent.ACTION_CANCEL)
            assertEquals(listOf(true, false), releases)

            send(MotionEvent.ACTION_DOWN)
            send(MotionEvent.ACTION_MOVE, 180f, 180f)
            send(MotionEvent.ACTION_UP, 180f, 180f)
            instrumentation.waitForIdleSync()
            assertTrue(taps == 1 && holds == 2)
        }
    }
}
