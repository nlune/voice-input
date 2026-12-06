package org.futo.voiceinput.bubble

import android.content.Context
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.ImageButton

/** Delegate taps and long-press timing to Android. Only a held pointer can move the mic. */
internal class MovableMicButton(
    context: Context,
    onHold: () -> Unit,
    private val move: (Float, Float) -> Unit,
    private val finishMove: (Boolean) -> Unit
) : ImageButton(context) {
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var tracking = false
    private var held = false

    init {
        setOnLongClickListener {
            if (tracking) {
                held = true
                onHold()
            }
            tracking
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val dx = event.rawX - downX
        val dy = event.rawY - downY
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                tracking = true
                held = false
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                if (!tracking) return true
                if (held) {
                    move(dx, dy)
                    return true
                }
                if (dx * dx + dy * dy > slop * slop) {
                    cancelTouch(event)
                    return true
                }
            }
            MotionEvent.ACTION_UP -> {
                if (!tracking) return true
                tracking = false
                if (held) {
                    move(dx, dy)
                    finishMove(true)
                    held = false
                    cancelTouch(event)
                    return true
                }
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> {
                cancelTouch(event)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun cancelTouch(event: MotionEvent) {
        tracking = false
        if (held) finishMove(false)
        held = false
        val cancel = MotionEvent.obtain(event)
        try {
            cancel.action = MotionEvent.ACTION_CANCEL
            super.onTouchEvent(cancel)
        } finally {
            cancel.recycle()
        }
    }
}
