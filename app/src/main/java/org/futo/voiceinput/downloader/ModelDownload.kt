package org.futo.voiceinput.downloader

import java.io.File
import java.io.IOException
import java.io.InputStream

internal fun saveModel(
    input: InputStream,
    destination: File,
    expectedSize: Long?,
    publish: (File, File) -> Boolean = File::renameTo,
    progress: (Long) -> Unit,
) {
    val temp = File.createTempFile(destination.name, ".download", destination.parentFile)
    try {
        var downloaded = 0L
        temp.outputStream().use { output ->
            val buffer = ByteArray(128 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                output.write(buffer, 0, count)
                downloaded += count
                progress(downloaded)
            }
        }
        if (downloaded == 0L || (expectedSize != null && downloaded != expectedSize)) {
            throw IOException("Incomplete download")
        }
        if (!publish(temp, destination)) throw IOException("Could not save ${destination.name}")
    } finally {
        temp.delete()
    }
}

internal fun deleteModelFiles(directory: File, names: List<String>) {
    for (name in names) {
        val file = File(directory, name)
        if (file.exists() && !file.delete()) throw IOException("Could not remove $name")
    }
}
