package org.futo.voiceinput.shared.whisper

import android.content.Context
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.futo.voiceinput.shared.ggml.WhisperGGML
import org.futo.voiceinput.shared.types.ModelLoader
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

internal class InferenceGate(private val interrupt: () -> Unit) {
    private val inferenceMutex = Mutex()
    private var inferenceOwner: Any? = null

    // A cancelled coroutine may still be unwinding a blocking JNI call. Keep
    // ownership through that return, including suspensions in streaming input.
    suspend fun <T> run(owner: Any, run: suspend () -> T): T = inferenceMutex.withLock {
        synchronized(this) { inferenceOwner = owner }
        try {
            run()
        } finally {
            synchronized(this) { inferenceOwner = null }
        }
    }

    @Synchronized fun cancel(owner: Any) {
        if (inferenceOwner === owner) interrupt()
    }
}

class ModelManager(val context: Context) {
    private val loadedModels = ConcurrentHashMap<Any, WhisperGGML>()
    private val modelLoads = ReentrantReadWriteLock()
    internal val inference = InferenceGate { loadedModels.values.forEach { it.cancel() } }
    private val users = mutableSetOf<Any>()
    private var interruptibleOwner: Any? = null
    private var onInterrupt: (() -> Unit)? = null

    fun obtainModel(model: ModelLoader): WhisperGGML = modelLoads.read {
        loadedModels.computeIfAbsent(model.key(context)) { model.loadGGML(context) }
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
