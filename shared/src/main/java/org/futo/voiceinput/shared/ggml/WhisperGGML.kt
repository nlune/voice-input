package org.futo.voiceinput.shared.ggml


import androidx.annotation.Keep
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.newSingleThreadContext
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(DelicateCoroutinesApi::class)
val inferenceContext = newSingleThreadContext("whisper-ggml-inference")

enum class DecodingMode(val value: Int) {
    Greedy(0),
    BeamSearch5(5)
}

class BailLanguageException(val language: String, val samples: FloatArray): Exception()
class InferenceCancelledException : Exception()
class InferenceFailedException : Exception("Speech inference failed")

internal fun requireInferenceResult(result: String?): String = result ?: throw InferenceFailedException()

class InvalidModelException(val fileError: Boolean) : Exception("The Whisper model could not be loaded from the given buffer")

@Keep
class WhisperGGML(
    file: File
) {
    private var handle: Long = 0L
    init {
        handle = openNative(file.absolutePath)

        if(handle == 0L || handle == 1L) {
            throw InvalidModelException(handle == 1L)
        }
    }

    private var partialResultCallback: (String) -> Unit = { }

    @Keep
    private fun invokePartialResult(text: String) {
        partialResultCallback(text.trim())
    }

    // empty languages = autodetect any language
    // 1 language = will force that language
    // 2 or more languages = autodetect between those languages
    @Throws(BailLanguageException::class, InferenceCancelledException::class)
    suspend fun infer(
        sampleFlow: Flow<FloatArray>,
        prompt: String,
        languages: Array<String>,
        bailLanguages: Array<String>,
        partialResultCallback: (String) -> Unit,
        tier: Int,
    ): String = withContext(inferenceContext) {
        if(handle == 0L) {
            throw IllegalStateException("WhisperGGML has already been closed, cannot infer")
        }
        // Clear cancellation exactly once per inference. Checking the job after
        // clearing closes the race with a reset issued just before JNI entry.
        setCancellationNative(handle, false)
        currentCoroutineContext().ensureActive()
        this@WhisperGGML.partialResultCallback = partialResultCallback

        if(tier >= 3) return@withContext offlineInfer(sampleFlow, prompt, languages, bailLanguages)

        val streamStatus = startStreamNative(handle, prompt, languages, bailLanguages, tier)
        if(!streamStatus) return@withContext offlineInfer(sampleFlow, prompt, languages, bailLanguages)

        try {
            val frames = mutableListOf<FloatArray>()
            var awaitingOfflineFallback = false
            sampleFlow.collect {
                frames.add(it)
                if(awaitingOfflineFallback) return@collect
                if(!feedStreamNative(handle, it)) {
                    stopStreamNative(handle, false)
                    awaitingOfflineFallback = true
                }
            }

            if(awaitingOfflineFallback) return@withContext offlineInfer(frames, prompt, languages, bailLanguages)

            return@withContext requireInferenceResult(stopStreamNative(handle, true))
        } catch(e: Throwable) {
            stopStreamNative(handle, false)
            throw e
        }
    }

    @Throws(BailLanguageException::class, InferenceCancelledException::class)
    private suspend fun offlineInfer(
        sampleFlow: Flow<FloatArray>,
        prompt: String,
        languages: Array<String>,
        bailLanguages: Array<String>
    ) = offlineInfer(sampleFlow.toList(), prompt, languages, bailLanguages)

    @Throws(BailLanguageException::class, InferenceCancelledException::class)
    private suspend fun offlineInfer(
        sampleList: List<FloatArray>,
        prompt: String,
        languages: Array<String>,
        bailLanguages: Array<String>
    ): String = withContext(inferenceContext) {
        val samples = FloatArray(sampleList.sumOf { it.size })
        var i = 0
        for(sample in sampleList) {
            sample.copyInto(samples, i)
            i += sample.size
        }

        if(samples.isEmpty()) return@withContext ""

        val result = requireInferenceResult(offlineInferNative(handle, samples, prompt, languages, bailLanguages)).trim()

        if(result.startsWith("<>CANCELLED<>")) {
            if(result.contains("flag")) {
                throw InferenceCancelledException()
            } else if(result.contains("lang=")) {
                val language = result.split("lang=")[1]
                throw BailLanguageException(language, samples)
            } else {
                throw IllegalStateException("Cancelled for unknown reason")
            }

        } else {
            return@withContext result
        }
    }

    @Synchronized fun cancel() {
        if(handle == 0L) return
        setCancellationNative(handle, true)
    }

    suspend fun close() = withContext(inferenceContext) {
        synchronized(this@WhisperGGML) {
            if (handle != 0L) closeNative(handle)
            handle = 0L
        }
    }

    private external fun openNative(path: String): Long
    private external fun offlineInferNative(handle: Long, samples: FloatArray, prompt: String, languages: Array<String>, bailLanguages: Array<String>): String?
    private external fun startStreamNative(handle: Long, prompt: String, languages: Array<String>, bailLanguages: Array<String>, tier: Int): Boolean
    private external fun feedStreamNative(handle: Long, samples: FloatArray): Boolean
    private external fun stopStreamNative(handle: Long, finalize: Boolean): String?
    private external fun setCancellationNative(handle: Long, cancelled: Boolean)
    private external fun closeNative(handle: Long)
}