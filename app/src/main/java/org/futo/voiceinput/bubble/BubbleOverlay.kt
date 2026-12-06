package org.futo.voiceinput.bubble

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageButton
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

internal enum class BubblePhase { IDLE, LISTENING, PROCESSING }

@RequiresApi(33)
internal class BubbleOverlay(
    private val context: Context,
    private val onMic: () -> Unit,
    private val onCopy: () -> Unit,
    private val onLanguage: (Language?) -> Unit
) {
    private val wm = context.getSystemService(WindowManager::class.java)!!
    private val content = ScrollView(context)
    private val buttons = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private var shown = false
    private var lastLayout: WindowManager.LayoutParams? = null
    private data class Controls(
        val phase: BubblePhase, val copy: Boolean, val languages: Set<Language>?,
        val diameterPx: Int, val transparency: Int
    )
    private var controls: Controls? = null
    private fun dp(value: Int) = (value * context.resources.displayMetrics.density).roundToInt()

    init {
        content.addView(buttons)
        content.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }

    private fun button(label: String, action: (() -> Unit)?) {
        buttons.addView(Button(context).apply {
            text = label
            isAllCaps = false
            if (action == null) isEnabled = false else setOnClickListener { action() }
        })
    }

    private fun updateControls(next: Controls) {
        if (next == controls) return
        controls = next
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
                buttons.addView(ImageButton(context).apply {
                    setImageResource(org.futo.voiceinput.shared.R.drawable.mic_2_)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setColorFilter(Color.WHITE)
                    background = InsetDrawable(GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(BubbleAppearance.colorArgb)
                    }, inset)
                    alpha = BubbleAppearance.opacity(next.transparency)
                    setPadding(glyphPadding, glyphPadding, glyphPadding, glyphPadding)
                    contentDescription = context.getString(R.string.bubble_start)
                    tooltipText = contentDescription
                    setOnClickListener { onMic() }
                }, LinearLayout.LayoutParams(touchSize, touchSize).apply { gravity = Gravity.END })
            }
            BubblePhase.LISTENING -> button(context.getString(R.string.bubble_finish), onMic)
            BubblePhase.PROCESSING -> button(context.getString(R.string.bubble_processing), null)
        }
        if (next.copy) button(context.getString(R.string.bubble_copy), onCopy)
    }

    fun show(
        target: KeyboardTarget, phase: BubblePhase, copy: Boolean, languages: Set<Language>?,
        appearance: BubbleAppearance = BubbleAppearance()
    ) {
        val diameter = minOf(dp(appearance.sizeDp), target.availableHeight)
        updateControls(Controls(phase, copy, languages, diameter, appearance.transparency))
        val keyboard = target.bounds
        content.measure(
            View.MeasureSpec.makeMeasureSpec(keyboard.width() - dp(8), View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(target.availableHeight, View.MeasureSpec.AT_MOST)
        )
        val layout = WindowManager.LayoutParams(
            content.measuredWidth, content.measuredHeight,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = if (context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL)
                keyboard.left + dp(4) else keyboard.right - width - dp(4)
            y = keyboard.top - height - dp(4)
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
