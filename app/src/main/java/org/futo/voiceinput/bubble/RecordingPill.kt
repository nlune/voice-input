package org.futo.voiceinput.bubble

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import androidx.annotation.RequiresApi
import androidx.core.view.doOnLayout
import org.futo.voiceinput.R
import kotlin.math.roundToInt

@RequiresApi(33)
internal class RecordingPill(
    context: Context,
    onCancel: () -> Unit,
    onFinish: () -> Unit,
    private val anchor: Float,
    private val palette: BubbleColor
) : LinearLayout(context) {
    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()

    private val meter = LevelMeter(context, palette.ink)
    private val finish = action(R.drawable.bubble_check, R.string.bubble_finish, onFinish)
    private val revealClip = Path()
    private var expansion = 1f
    private var reveal: ValueAnimator? = null

    init {
        orientation = HORIZONTAL
        layoutDirection = View.LAYOUT_DIRECTION_LTR
        gravity = Gravity.CENTER
        background = GradientDrawable().apply {
            cornerRadius = dp(28).toFloat()
            setColor(palette.background)
        }
        clipToOutline = true
        addView(action(R.drawable.bubble_cross, R.string.bubble_cancel, onCancel), LayoutParams(dp(48), dp(48)))
        addView(meter, LayoutParams(dp(26), dp(48)))
        addView(finish, LayoutParams(dp(48), dp(48)))
        doOnLayout {
            if (isAttachedToWindow && ValueAnimator.areAnimatorsEnabled()) {
                reveal = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 180
                    addUpdateListener {
                        expansion = it.animatedValue as Float
                        invalidate()
                    }
                    start()
                }
            }
        }
    }

    override fun draw(canvas: Canvas) {
        if (expansion >= 1f) {
            super.draw(canvas)
            return
        }
        val hidden = (width - height).coerceAtLeast(0) * (1f - expansion)
        val radius = height / 2f
        revealClip.rewind()
        revealClip.addRoundRect(hidden * anchor, 0f, width - hidden * (1f - anchor),
            height.toFloat(), radius, radius, Path.Direction.CW)
        val saved = canvas.save()
        canvas.clipPath(revealClip)
        super.draw(canvas)
        canvas.restoreToCount(saved)
    }

    private fun action(icon: Int, label: Int, callback: () -> Unit) = ImageButton(context).apply {
        isSoundEffectsEnabled = false
        background = RippleDrawable(ColorStateList.valueOf(androidx.core.graphics.ColorUtils.setAlphaComponent(palette.ink, 36)), null, null)
        setImageResource(icon)
        setColorFilter(palette.ink)
        contentDescription = context.getString(label)
        setOnClickListener { callback() }
    }

    fun setListening(listening: Boolean) {
        finish.isEnabled = listening
        finish.alpha = if (listening) 1f else 0.35f
        meter.listening = listening
        meter.contentDescription = context.getString(if (listening) R.string.bubble_listening else R.string.bubble_starting)
        meter.invalidate()
    }

    fun updateMagnitude(magnitude: Float) = meter.updateMagnitude(magnitude)

    override fun onDetachedFromWindow() {
        reveal?.cancel()
        reveal = null
        expansion = 1f
        super.onDetachedFromWindow()
    }

    private class LevelMeter(context: Context, inkColor: Int) : View(context) {
        var listening = false
        private val levels = FloatArray(3)
        private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = inkColor }

        fun updateMagnitude(magnitude: Float) {
            if (!listening) return
            levels[0] = levels[1]
            levels[1] = levels[2]
            levels[2] = magnitude.coerceIn(0f, 1f)
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val unit = minOf(width / 26f, height / 48f)
            for (i in levels.indices) {
                val x = width / 2f + (i - 1) * 7 * unit
                val extent = if (listening) (if (i == 1) 5f else 3f) + 8f * levels[i] else 2f
                canvas.drawRoundRect(
                    x - 2 * unit, height / 2f - extent * unit,
                    x + 2 * unit, height / 2f + extent * unit,
                    2 * unit, 2 * unit, ink
                )
            }
        }
    }
}
