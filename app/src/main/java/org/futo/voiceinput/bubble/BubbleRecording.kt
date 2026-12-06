package org.futo.voiceinput.bubble

import android.content.Context
import androidx.lifecycle.LifecycleCoroutineScope
import org.futo.voiceinput.R
import org.futo.voiceinput.shared.AudioRecognizer
import org.futo.voiceinput.shared.ModelDoesNotExistException
import org.futo.voiceinput.shared.RecognizerViewSettings
import org.futo.voiceinput.shared.SoundPlayer
import org.futo.voiceinput.shared.forLanguage
import org.futo.voiceinput.shared.types.AudioRecognizerListener
import org.futo.voiceinput.shared.types.InferenceState
import org.futo.voiceinput.shared.types.Language
import org.futo.voiceinput.shared.types.MagnitudeState
import org.futo.voiceinput.shared.ui.MicrophoneDeviceState
import org.futo.voiceinput.shared.whisper.ModelManager

internal class BubbleRecording(
    val id: Long,
    private val manager: ModelManager,
    private val onProcessing: () -> Unit,
    private val onResult: (String) -> Unit,
    private val onError: (Int) -> Unit
) : AudioRecognizerListener {
    private var recognizer: AudioRecognizer? = null
    private var sounds: SoundPlayer? = null

    fun start(context: Context, scope: LifecycleCoroutineScope, settings: RecognizerViewSettings, language: Language?) {
        if (!manager.tryStartInterruptibleUse(this) { onError(R.string.bubble_busy) }) {
            onError(R.string.bubble_busy)
            return
        }
        try {
            if (settings.shouldPlaySounds) sounds = SoundPlayer(context)
            recognizer = AudioRecognizer(context, scope, manager, this, settings.forLanguage(language))
            recognizer?.start()
        } catch (_: ModelDoesNotExistException) {
            modelLoadingFailed()
        } catch (_: RuntimeException) {
            captureFailed()
        }
    }

    fun finish() { recognizer?.finish() }

    fun close() {
        recognizer?.reset()
        recognizer = null
        sounds?.close()
        sounds = null
        manager.finishUse(this)
    }

    override fun recordingStarted(device: MicrophoneDeviceState) { sounds?.playStartSound() }
    override fun finished(result: String) = onResult(result)
    override fun processing() = onProcessing()
    override fun cancelled() = captureFailed()
    override fun inferenceFailed() = onError(R.string.bubble_inference_error)
    override fun modelLoadingFailed() = onError(R.string.bubble_model_error)
    override fun needPermission(onResult: (Boolean) -> Unit) = onError(R.string.bubble_missing_mic)
    override fun captureFailed() = onError(R.string.bubble_mic_error)
    override fun updateMagnitude(magnitude: Float, state: MagnitudeState) {
        if (state == MagnitudeState.MIC_MAY_BE_BLOCKED) captureFailed()
    }
    override fun loading() {}
    override fun partialResult(result: String) {}
    override fun decodingStatus(status: InferenceState) {}
    override fun languageDetected(language: Language) {}
}
