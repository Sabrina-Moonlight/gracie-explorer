package com.raival.compose.file.explorer.screen.main.tab.files.task

import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.progress.ProgressMonitor
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** Helpers that let file operations report how far they are while they work, not only when done. */

private const val COPY_BUFFER = 128 * 1024

/**
 * Runs one zip4j [action] in its own thread and reports its progress (0 to 1) and the file it is on
 * until it ends. Throws what the action failed with.
 */
fun ZipFile.trackProgress(onProgress: (Float, String?) -> Unit, action: ZipFile.() -> Unit) {
    isRunInThread = true
    try {
        try {
            action()
        } catch (e: Exception) {
            // It never got to its thread: free the monitor, or the next operation finds it busy
            progressMonitor.endProgressMonitor()
            throw e
        }
        while (progressMonitor.state == ProgressMonitor.State.BUSY) {
            val total = progressMonitor.totalWork
            if (total > 0) {
                val fraction = (progressMonitor.workCompleted.toFloat() / total).coerceIn(0f, 1f)
                onProgress(fraction, progressMonitor.fileName)
            }
            Thread.sleep(100)
        }
        if (progressMonitor.result == ProgressMonitor.Result.ERROR) {
            throw progressMonitor.exception ?: IOException("Zip operation failed")
        }
    } finally {
        isRunInThread = false
    }
}

fun InputStream.copyCounting(output: OutputStream, onBytes: (Long) -> Unit) {
    val buffer = ByteArray(COPY_BUFFER)
    while (true) {
        val read = read(buffer)
        if (read < 0) break
        output.write(buffer, 0, read)
        onBytes(read.toLong())
    }
}

/** Counts what is read from a stream somebody else consumes. */
class CountingInputStream(input: InputStream, private val onBytes: (Long) -> Unit) :
    FilterInputStream(input) {
    override fun read(): Int = super.read().also { if (it >= 0) onBytes(1) }

    override fun read(b: ByteArray, off: Int, len: Int): Int =
        super.read(b, off, len).also { if (it > 0) onBytes(it.toLong()) }
}

/** Like [File.copyTo] for a single file, telling how many bytes go by. Keeps the modification date. */
fun File.copyWithProgress(target: File, overwrite: Boolean, onBytes: (Long) -> Unit) {
    if (!exists()) throw NoSuchFileException(this, reason = "The source file doesn't exist.")
    if (target.exists() && !overwrite) {
        throw FileAlreadyExistsException(this, target, "The destination file already exists.")
    }
    inputStream().use { input -> target.writeSafely { input.copyCounting(it, onBytes) } }
    target.setLastModified(lastModified())
}

/**
 * Writes this file through a temporary one next to it: whatever was here stays untouched until
 * the new content is complete. If [write] throws, nothing changes and no half file is left.
 */
fun File.writeSafely(write: (OutputStream) -> Unit) {
    val folder = absoluteFile.parentFile ?: throw IOException("No folder for $path")
    folder.mkdirs()
    val temp = File.createTempFile(".copy-", ".tmp", folder)
    try {
        temp.outputStream().use(write)
        if (!temp.renameTo(this)) throw IOException("Could not replace $path")
    } finally {
        temp.delete() // Already gone when the rename worked
    }
}

/** Bytes held by a file, or by everything inside a folder. */
fun File.totalBytes(): Long = walkTopDown().filter { it.isFile }.sumOf { it.length() }

/**
 * Same result as [File.deleteRecursively], calling [onDeleted] after each file or folder.
 */
fun File.deleteWithProgress(onDeleted: (File) -> Unit): Boolean =
    walkBottomUp().fold(true) { ok, file ->
        val gone = file.delete() || !file.exists()
        onDeleted(file)
        gone && ok
    }
