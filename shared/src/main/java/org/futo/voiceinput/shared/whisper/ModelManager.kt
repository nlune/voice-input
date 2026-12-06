package org.futo.voiceinput.shared.whisper

import android.content.Context
import org.futo.voiceinput.shared.ggml.WhisperGGML
import org.futo.voiceinput.shared.types.ModelLoader
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

class ModelManager(val context: Context) {
    private val loadedModels = ConcurrentHashMap<Any, WhisperGGML>()
    private val modelLoads = ReentrantReadWriteLock()
    private val users = mutableSetOf<Any>()
    private var interruptibleOwner: Any? = null
    private var onInterrupt: (() -> Unit)? = null

    fun obtainModel(model: ModelLoader): WhisperGGML = modelLoads.read {
        loadedModels.computeIfAbsent(model.key(context)) { model.loadGGML(context) }
    }

    fun cancelAll() {
        loadedModels.values.forEach { it.cancel() }
    }

    suspend fun cleanUp() {
        // Native model loading may finish after cancellation. Drain those loads
        // before removing cached handles, without blocking main-thread ownership.
        val unused = modelLoads.write {
            synchronized(this) {
                if (users.isNotEmpty()) return
                loadedModels.values.toList().also { loadedModels.clear() }
            }
        }
        unused.forEach {
            it.cancel()
            it.close()
        }
    }

    // Recording entry points acquire and release on the main thread. A foreground
    // recognizer can preempt the bubble synchronously before starting its own work.
    @Synchronized fun tryStartInterruptibleUse(sentinel: Any, interrupted: () -> Unit): Boolean {
        if (users.isNotEmpty()) return false
        users.add(sentinel)
        interruptibleOwner = sentinel
        onInterrupt = interrupted
        return true
    }

    @Synchronized fun startUse(sentinel: Any): Boolean {
        onInterrupt?.invoke()
        return users.add(sentinel)
    }

    @Synchronized fun finishUse(sentinel: Any): Boolean {
        if (interruptibleOwner === sentinel) {
            interruptibleOwner = null
            onInterrupt = null
        }
        return users.remove(sentinel)
    }
}
