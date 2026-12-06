package org.futo.voiceinput.bubble

import android.content.Context
import android.graphics.Color
import android.graphics.Point
import android.graphics.Rect
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.annotation.RequiresApi
import org.futo.voiceinput.R
import org.futo.voiceinput.shared.types.Language
import org.futo.voiceinput.shared.types.toWhisperString
import java.util.Locale
import kotlin.math.roundToInt

internal enum class BubblePhase { IDLE, STARTING, LISTENING, PROCESSING }

@RequiresApi(33)
internal class BubbleOverlay(
    private val context: Context,
    private val onMic: () -> Unit,
    private val onCancel: () -> Unit,
    private val onCopy: () -> Unit,
    private val onLanguage: (Language?) -> Unit,
    initialPosition: BubblePosition? = null,
    private val savePosition: (BubblePosition) -> Unit = {}
) {
    private val wm = context.getSystemService(WindowManager::class.java)!!
    private val content = ScrollView(context)
    private val buttons = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private var shown = false
    private var lastLayout: WindowManager.LayoutParams? = null
    private var position = initialPosition
    private var dragOrigin: Point? = null
    private var pendingPosition: BubblePosition? = null
    private var vibrateOnHold = true
    private val limits = Rect()
    private val defaultLocation = Point()
    private data class Controls(
        val phase: BubblePhase, val copy: Boolean, val languages: Set<Language>?,
        val diameterPx: Int, val transparency: Int, val color: BubbleColor
    )
    private var controls: Controls? = null
    private var recordingPill: RecordingPill? = null
    fun updateMagnitude(magnitude: Float) {
        recordingPill?.updateMagnitude(magnitude)
    }

    private fun dp(value: Int) = (value * context.resources.displayMetrics.density).roundToInt()

    init {
        content.addView(buttons)
        content.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }

    private fun button(label: String, action: (() -> Unit)?) {
        buttons.addView(Button(context).apply {
            isSoundEffectsEnabled = false
            text = label
            isAllCaps = false
            if (action == null) isEnabled = false else setOnClickListener { action() }
        })
    }

    private fun updateControls(next: Controls) {
        if (next == controls) return
        if (recordingPill != null && controls?.copy(phase = next.phase) == next &&
            (next.phase == BubblePhase.STARTING || next.phase == BubblePhase.LISTENING)) {
            controls = next
            recordingPill?.setListening(next.phase == BubblePhase.LISTENING)
            return
        }
        dragOrigin = null
        pendingPosition = null
        controls = next
        recordingPill = null
        buttons.removeAllViews()
        if (next.languages != null) {
            buttons.addView(TextView(context).apply {
                setText(R.string.bubble_language)
                setBackgroundColor(Color.DKGRAY)
                setTextColor(Color.WHITE)
                setPadding(dp(8), dp(6), dp(8), dp(6))
            })
            next.languages.sortedBy { it.name }.forEach { language ->
                val locale = Locale.forLanguageTag(language.toWhisperString())
                button(locale.getDisplayLanguage(locale)) { onLanguage(language) }
            }
            button(context.getString(R.string.cancel)) { onLanguage(null) }
            return
        }
        when (next.phase) {
            BubblePhase.IDLE -> {
                val touchSize = maxOf(dp(48), next.diameterPx)
                val inset = (touchSize - next.diameterPx) / 2
                val glyphPadding = inset + next.diameterPx / 4
                buttons.addView(MovableMicButton(context, ::beginMove, ::moveBy, ::finishMove).apply {
                    setImageResource(org.futo.voiceinput.shared.R.drawable.mic_2_)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setColorFilter(next.color.ink)
                    background = InsetDrawable(GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(next.color.background)
                    }, inset)
                    alpha = BubbleAppearance.opacity(next.transparency)
                    setPadding(glyphPadding, glyphPadding, glyphPadding, glyphPadding)
                    contentDescription = context.getString(R.string.bubble_start)
                    setOnClickListener { onMic() }
                }, LinearLayout.LayoutParams(touchSize, touchSize).apply { gravity = Gravity.END })
            }
            BubblePhase.STARTING, BubblePhase.LISTENING -> {
                val anchor = position?.x ?: if (context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL) 0f else 1f
                val pill = RecordingPill(context, onCancel, onMic, anchor, next.color)
                recordingPill = pill
                pill.setListening(next.phase == BubblePhase.LISTENING)
                buttons.addView(pill, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { gravity = Gravity.END })
            }
            BubblePhase.PROCESSING -> button(context.getString(R.string.bubble_processing), null)
        }
        if (next.copy) button(context.getString(R.string.bubble_copy), onCopy)
    }

    private fun beginMove() {
        val layout = lastLayout ?: return
        dragOrigin = Point(layout.x, layout.y)
        if (vibrateOnHold) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator?.vibrate(
                VibrationEffect.createOneShot(45L, 80),
                VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ACCESSIBILITY)
            )
        }
    }

    private fun moveBy(dx: Float, dy: Float) {
        val origin = dragOrigin ?: return
        if (dx == 0f && dy == 0f && pendingPosition == null) return
        pendingPosition = BubblePosition(
            BubblePosition.fraction(origin.x + dx.roundToInt(), limits.left, limits.right),
            BubblePosition.fraction(origin.y + dy.roundToInt(), limits.top, limits.bottom)
        )
        reposition()
    }

    private fun finishMove(dropped: Boolean) {
        if (dragOrigin == null) return
        if (dropped) pendingPosition?.let {
            position = it
            savePosition(it)
        }
        dragOrigin = null
        pendingPosition = null
        reposition()
    }

    private fun place(layout: WindowManager.LayoutParams) {
        val chosen = pendingPosition ?: position
        layout.x = chosen?.let { BubblePosition.pixel(it.x, limits.left, limits.right) }
            ?: defaultLocation.x.coerceIn(limits.left, limits.right)
        layout.y = chosen?.let { BubblePosition.pixel(it.y, limits.top, limits.bottom) }
            ?: defaultLocation.y.coerceIn(limits.top, limits.bottom)
    }

    private fun reposition() {
        val layout = lastLayout ?: return
        val x = layout.x
        val y = layout.y
        place(layout)
        if (shown && (x != layout.x || y != layout.y)) wm.updateViewLayout(content, layout)
    }

    fun show(
        target: KeyboardTarget, phase: BubblePhase, copy: Boolean, languages: Set<Language>?,
        appearance: BubbleAppearance = BubbleAppearance()
    ) {
        val diameter = minOf(dp(appearance.sizeDp), target.availableHeight)
        vibrateOnHold = appearance.vibrateOnHold
        updateControls(Controls(phase, copy, languages, diameter, appearance.transparency, appearance.color))
        val keyboard = target.bounds
        content.measure(
            View.MeasureSpec.makeMeasureSpec((target.usableScreen.width() - dp(8)).coerceAtLeast(1), View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(target.availableHeight, View.MeasureSpec.AT_MOST)
        )
        val layout = WindowManager.LayoutParams(
            content.measuredWidth, content.measuredHeight,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            val margin = dp(4)
            val safe = target.usableScreen
            limits.left = safe.left + margin
            limits.top = safe.top + margin
            limits.right = maxOf(limits.left, safe.right - width - margin)
            limits.bottom = maxOf(limits.top, safe.bottom - height - margin)
            defaultLocation.x = if (context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL)
                keyboard.left + margin else keyboard.right - width - margin
            defaultLocation.y = keyboard.top - height - margin
            place(this)
            fitInsetsTypes = 0
            title = context.getString(R.string.bubble_service_name)
        }
        val last = lastLayout
        if (!shown) {
            wm.addView(content, layout)
            shown = true
        } else if (last == null || last.x != layout.x || last.y != layout.y ||
            last.width != layout.width || last.height != layout.height) {
            wm.updateViewLayout(content, layout)
        }
        lastLayout = layout
    }

    fun hide() {
        dragOrigin = null
        pendingPosition = null
        if (shown) {
            // addView registers the window before the first traversal attaches the view.
            try {
                wm.removeViewImmediate(content)
            } catch (e: IllegalArgumentException) {
                // WindowManager may have already removed the view during a transition.
                if (content.parent != null) throw e
            }
        }
        shown = false
        lastLayout = null
    }
}
