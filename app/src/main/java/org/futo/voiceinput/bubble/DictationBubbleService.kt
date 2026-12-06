package org.futo.voiceinput.bubble

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.InputMethod
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.PersistableBundle
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.futo.voiceinput.CrashLoggingApplication
import org.futo.voiceinput.R
import org.futo.voiceinput.loadRecognizerSettings
import org.futo.voiceinput.settings.dataStore
import org.futo.voiceinput.settings.DataStoreHelper
import org.futo.voiceinput.shared.RecognizerViewSettings
import org.futo.voiceinput.shared.types.Language

@RequiresApi(33)
class DictationBubbleService : AccessibilityService(), LifecycleOwner {
    private val positionX = floatPreferencesKey("bubble_position_x")
    private val positionY = floatPreferencesKey("bubble_position_y")
    override val lifecycle = LifecycleRegistry(this)
    private val session = DictationSession<EditorTarget>()
    private var generation = 0L
    private var method: InputMethod? = null
    private var info: EditorInfo? = null
    private var fieldResourceName: String? = null
    private var target: KeyboardTarget? = null
    private var recording: BubbleRecording? = null
    private var phase = BubblePhase.IDLE
    private var choosingLanguage: RecognizerViewSettings? = null
    private var overlay: BubbleOverlay? = null
    private var appearance = BubbleAppearance()
    private var connected = false

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) observe(null) else refresh()
        }
    }

    override fun onCreate() {
        super.onCreate()
        lifecycle.currentState = Lifecycle.State.STARTED
        lifecycleScope.launch {
            dataStore.data.map { BubbleAppearance.from(it) }.distinctUntilChanged().collect {
                appearance = it
                render()
            }
        }
        registerReceiver(screen, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }, Context.RECEIVER_NOT_EXPORTED)
    }

    override fun onServiceConnected() {
        connected = true
        val x = DataStoreHelper.getSettingOrNull(positionX)
        val y = DataStoreHelper.getSettingOrNull(positionY)
        val position = if (x != null && x in 0f..1f && y != null && y in 0f..1f) BubblePosition(x, y) else null
        overlay = BubbleOverlay(this, ::tapMic, ::copyTranscript, ::chooseLanguage, position) { dropped ->
            lifecycleScope.launch {
                dataStore.edit {
                    it[positionX] = dropped.x
                    it[positionY] = dropped.y
                }
            }
        }
        refresh()
    }

    override fun onCreateInputMethod(): InputMethod =
        object : InputMethod(this) {
            override fun onStartInput(attribute: EditorInfo, restarting: Boolean) {
                generation++
                info = attribute
                fieldResourceName = editorResourceName(attribute)
                refresh()
            }
            override fun onFinishInput() {
                info = null
                observe(null)
            }
        }.also { method = it }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (!connected) return
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_FOCUSED && recording != null) {
            // The focused node may have changed back by the time we query the window.
            val original = target?.editor?.node
            if (original != null && event.windowId == original.windowId && event.source != original) {
                observe(null)
            }
        }
        refresh()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        observe(null)
        refresh()
    }

    private fun refresh() {
        if (connected) observe(keyboardTarget(generation, info, fieldResourceName, method))
    }

    private fun observe(next: KeyboardTarget?) {
        if (target?.editor != next?.editor) choosingLanguage = null
        target = next
        val lost = session.observe(next?.editor)
        if (lost) recording?.finish()
        render()
    }

    private fun render() {
        val current = target
        if (current == null || !connected) {
            overlay?.hide()
        } else {
            try {
                overlay?.show(current, phase, session.canCopy, choosingLanguage?.decodingConfiguration?.languages, appearance)
            } catch (_: WindowManager.BadTokenException) {
                // A window token can disappear during a display transition. Drop
                // this target; the next window/input event can attach the overlay.
                observe(null)
            }
        }
    }

    private fun tapMic() {
        val previous = target?.editor
        refresh()
        if (previous == null || previous != target?.editor) return
        when (phase) {
            BubblePhase.PROCESSING -> return
            BubblePhase.LISTENING -> recording?.finish()
            BubblePhase.IDLE -> {
                if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    notifyUser(R.string.bubble_missing_mic)
                    return
                }
                val settings = try {
                    loadRecognizerSettings()
                } catch (_: RuntimeException) {
                    notifyUser(R.string.bubble_model_error)
                    return
                }
                if (settings.shouldShowLanguageSelector && settings.decodingConfiguration.languages.isNotEmpty()) {
                    choosingLanguage = settings
                    render()
                } else {
                    startRecording(settings, null)
                }
            }
        }
    }

    private fun chooseLanguage(language: Language?) {
        refresh()
        val settings = choosingLanguage ?: return
        choosingLanguage = null
        if (language != null) startRecording(settings, language) else render()
    }

    private fun startRecording(settings: RecognizerViewSettings, language: Language?) {
        val previous = target?.editor
        refresh()
        if (previous == null || previous != target?.editor) return
        val original = method?.currentInputConnection ?: return
        val manager = CrashLoggingApplication.getModelManager(this) ?: return
        val id = session.start { original.commitText(it, 1, null) } ?: return
        phase = BubblePhase.LISTENING
        val next = BubbleRecording(id, manager,
            onProcessing = {
                if (recording?.id == id) {
                    phase = BubblePhase.PROCESSING
                    render()
                }
            },
            onResult = { text -> finishRecording(id, text, null) },
            onError = { message -> finishRecording(id, "", message) }
        )
        recording = next
        next.start(this, lifecycleScope, settings, language)
        render()
    }

    private fun finishRecording(id: Long, text: String, error: Int?) {
        val current = recording ?: return
        if (current.id != id) return
        recording = null
        current.close()
        phase = BubblePhase.IDLE
        // Refresh immediately before delivery. Only the captured connection can
        // receive a commit, and Android does not acknowledge the edit.
        refresh()
        session.complete(id, text)
        if (error != null) notifyUser(error)
        else if (text.isBlank()) notifyUser(R.string.bubble_empty)
        render()
    }

    private fun copyTranscript() {
        refresh()
        val clipboard = getSystemService(ClipboardManager::class.java) ?: return
        if (!session.canCopy) return
        val copied = session.copyTo { text ->
            val clip = ClipData.newPlainText(getString(R.string.bubble_copy), text)
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
            clipboard.setPrimaryClip(clip)
        }
        if (!copied) notifyUser(R.string.bubble_copy_error)
        render()
    }

    private fun notifyUser(resource: Int) {
        if (target != null) Toast.makeText(this, resource, Toast.LENGTH_LONG).show()
    }

    private fun clearRecording() {
        session.clear()
        recording?.close()
        recording = null
        phase = BubblePhase.IDLE
        choosingLanguage = null
        target = null
        overlay?.hide()
    }

    override fun onInterrupt() {
        clearRecording()
    }

    private fun shutdown() {
        connected = false
        info = null
        clearRecording()
        overlay = null
    }

    override fun onUnbind(intent: Intent?): Boolean {
        shutdown()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        shutdown()
        unregisterReceiver(screen)
        lifecycle.currentState = Lifecycle.State.DESTROYED
        super.onDestroy()
    }
}
