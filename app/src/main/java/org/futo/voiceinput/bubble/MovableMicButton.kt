package org.futo.voiceinput.bubble

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.ImageButton
import androidx.annotation.RequiresApi

/** Delegate taps and long-press timing to Android. Only a held pointer can move the mic. */
@RequiresApi(33)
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
    private var visualScale = 1f
    private var shrinkAnimation: ValueAnimator? = null
    private val shrink = Runnable {
        if (ValueAnimator.areAnimatorsEnabled()) {
            shrinkAnimation = ValueAnimator.ofFloat(1f, 0.78f).apply {
                duration = 180
                addUpdateListener { updateVisualScale(it.animatedValue as Float) }
                start()
            }
        } else updateVisualScale(0.78f)
    }

    // Scale only the drawing. The window, hit box and raw drag coordinates stay fixed.
    override fun draw(canvas: Canvas) {
        val saved = canvas.save()
        canvas.scale(visualScale, visualScale, width / 2f, height / 2f)
        super.draw(canvas)
        canvas.restoreToCount(saved)
    }

    private fun updateVisualScale(scale: Float) {
        visualScale = scale
        invalidate()
    }

    private fun wake() {
        removeCallbacks(shrink)
        shrinkAnimation?.cancel()
        shrinkAnimation = null
        updateVisualScale(1f)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        postDelayed(shrink, 5000)
    }

    override fun onDetachedFromWindow() {
        wake()
        tracking = false
        held = false
        super.onDetachedFromWindow()
    }

    init {
        // The overlay supplies its own configurable drag cue.
        isHapticFeedbackEnabled = false
        isSoundEffectsEnabled = false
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
                wake()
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
                postDelayed(shrink, 5000)
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> {
                cancelTouch(event)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun cancelTouch(event: MotionEvent) {
        removeCallbacks(shrink)
        postDelayed(shrink, 5000)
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
