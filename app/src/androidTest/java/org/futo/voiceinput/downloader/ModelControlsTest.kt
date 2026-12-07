package org.futo.voiceinput.downloader

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.futo.voiceinput.R
import org.futo.voiceinput.shared.ALL_MODELS
import org.futo.voiceinput.shared.types.ModelDownloadable
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class ModelControlsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun installCancelRetryRemoveAndReinstall() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val id = UUID.randomUUID().toString()
        val model = ALL_MODELS.filterIsInstance<ModelDownloadable>().first().copy(
            id = id, ggmlFile = "$id.test", backwardsCompatFiles = emptyList(), otherCleanupFiles = emptyList()
        )
        val destination = File(context.filesDir, model.ggmlFile)
        val bytes = "test model".toByteArray()
        val release = CountDownLatch(1)
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            check(release.await(15, TimeUnit.SECONDS))
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(200).message("OK").body(bytes.toResponseBody()).build()
        }.build()
        val installer = ModelInstaller(model, client)
        fun text(id: Int) = context.getString(id)
        fun waitFor(id: Int) = compose.waitUntil(10000) {
            compose.onAllNodesWithText(text(id)).fetchSemanticsNodes().isNotEmpty()
        }
        try {
            compose.setContent { DownloadableModelControls(model, installer) }
            compose.onNodeWithText(text(R.string.model_not_installed)).assertIsDisplayed()
            compose.onNodeWithText(text(R.string.model_install)).performClick()
            compose.onNodeWithText(text(R.string.download_in_progress)).assertIsDisplayed()
            compose.onNodeWithText(text(R.string.cancel)).performClick()
            release.countDown()
            waitFor(R.string.model_install)
            assertFalse(destination.exists())
            compose.onNodeWithText(text(R.string.model_install)).performClick()
            waitFor(R.string.model_remove)
            assertArrayEquals(bytes, destination.readBytes())
            compose.onNodeWithText(text(R.string.model_remove)).performClick()
            waitFor(R.string.model_install)
            assertFalse(destination.exists())
            compose.onNodeWithText(text(R.string.model_install)).performClick()
            waitFor(R.string.model_remove)
            assertArrayEquals(bytes, destination.readBytes())
        } finally {
            release.countDown()
            destination.delete()
        }
    }
}
