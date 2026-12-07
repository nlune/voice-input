package org.futo.voiceinput.downloader

import android.content.Context
import androidx.annotation.MainThread
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.futo.voiceinput.CrashLoggingApplication
import org.futo.voiceinput.shared.types.ModelDownloadable
import java.io.File
import java.io.IOException

internal sealed interface ModelOperation {
    data object Idle : ModelOperation
    data object Installed : ModelOperation
    data object Removed : ModelOperation
    data class Downloading(val bytes: Long, val total: Long?) : ModelOperation
    data object Cancelling : ModelOperation
    data object Finishing : ModelOperation
    data object Removing : ModelOperation
    data class Failed(val message: String) : ModelOperation
}

// Settings and the dictation prompt share one transfer per model, including across rotation.
internal class ModelInstaller(private val model: ModelDownloadable, private val client: OkHttpClient) {
    companion object {
        private val sharedClient = OkHttpClient()
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private val installers = mutableMapOf<String, ModelInstaller>()

        @MainThread fun forModel(model: ModelDownloadable) =
            installers.getOrPut(model.id) { ModelInstaller(model, sharedClient) }
    }

    private val current = MutableStateFlow<ModelOperation>(ModelOperation.Idle)
    val operation = current.asStateFlow()

    private var activeCall: Call? = null

    @MainThread @Synchronized fun cancel() {
        val call = activeCall ?: return
        if (current.value !is ModelOperation.Downloading) return
        current.value = ModelOperation.Cancelling
        call.cancel()
    }

    @MainThread fun install(context: Context) {
        val app = context.applicationContext
        if (busy() || model.getRequiredDownloadList(app, true).isEmpty()) return
        val name = model.ggmlFile
        val request = Request.Builder().url("https://dl.voiceinput.futo.org/VoiceInput/$name").build()
        val call = client.newCall(request)
        activeCall = call
        run(app, ModelOperation.Downloading(0, null), ModelOperation.Installed) {
            call.execute().use { response ->
                if (response.code != 200) throw IOException("HTTP ${response.code}")
                val body = response.body ?: throw IOException("Empty response")
                val size = body.contentLength().takeIf { it > 0 }
                saveModel(body.byteStream(), File(app.filesDir, name), size, ::publish) { bytes ->
                    synchronized(this) {
                        if (call.isCanceled()) throw IOException("Cancelled")
                        current.value = ModelOperation.Downloading(bytes, size)
                    }
                }
            }
            deleteModelFiles(app.filesDir, model.getCleanupListAfterUpgrade(app))
        }
    }

    // A cancellation accepted before the rename must never publish the temporary file.
    @Synchronized private fun publish(temp: File, destination: File): Boolean {
        if (activeCall?.isCanceled() == true) throw IOException("Cancelled")
        current.value = ModelOperation.Finishing
        return temp.renameTo(destination)
    }

    private fun busy() = activeCall != null || current.value == ModelOperation.Removing

    @MainThread fun remove(context: Context) {
        val app = context.applicationContext
        if (busy()) return
        run(app, ModelOperation.Removing, ModelOperation.Removed) {
            deleteModelFiles(app.filesDir, model.getCleanupListAfterUpgrade(app) + model.ggmlFile)
        }
    }

    private fun run(context: Context, initial: ModelOperation, complete: ModelOperation, action: () -> Unit) {
        current.value = initial
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    action()
                    CrashLoggingApplication.getModelManager(context)?.cleanUp()
                }
                current.value = complete
            } catch (e: IOException) {
                current.value = if (activeCall?.isCanceled() == true) ModelOperation.Idle
                    else ModelOperation.Failed(e.localizedMessage ?: e.javaClass.simpleName)
            } finally {
                activeCall = null
            }
        }
    }
}
