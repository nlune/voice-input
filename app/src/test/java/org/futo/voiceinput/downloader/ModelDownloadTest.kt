package org.futo.voiceinput.downloader

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class ModelDownloadTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun savesCompleteModelWhenSizeIsUnknown() {
        val bytes = ByteArray(140000) { it.toByte() }
        val model = File(folder.root, "model.bin")
        var received = 0L
        saveModel(bytes.inputStream(), model, null) { received = it }
        assertEquals(bytes.size.toLong(), received)
        assertArrayEquals(bytes, model.readBytes())
    }

    @Test fun incompleteTransferPreservesInstalledFileAndCanBeRetried() {
        val model = folder.newFile("model.bin")
        model.writeText("old")
        assertThrows(IOException::class.java) {
            saveModel("ne".byteInputStream(), model, 3) {}
        }
        assertEquals("old", model.readText())
        assertEquals(listOf(model), folder.root.listFiles()!!.toList())
        saveModel("new".byteInputStream(), model, 3) {}
        assertEquals("new", model.readText())
    }

    @Test fun cancellingBeforePublishDiscardsTemporaryFileAndKeepsInstalledCopy() {
        val model = folder.newFile("model.bin")
        model.writeText("old")
        assertThrows(IOException::class.java) {
            saveModel("new".byteInputStream(), model, 3, publish = { _, _ -> throw IOException("Cancelled") }) {}
        }
        assertEquals("old", model.readText())
        assertEquals(listOf(model), folder.root.listFiles()!!.toList())
    }

    @Test fun removingModelDeletesCurrentAndLegacyCopiesAndAllowsReinstall() {
        val current = folder.newFile("current.bin")
        val legacy = folder.newFile("legacy.bin")
        val other = folder.newFile("other.bin")
        deleteModelFiles(folder.root, listOf(current.name, legacy.name, "obsolete.bin"))
        assertEquals(listOf(other), folder.root.listFiles()!!.toList())
        saveModel("new".byteInputStream(), current, 3) {}
        assertEquals("new", current.readText())
    }
}
