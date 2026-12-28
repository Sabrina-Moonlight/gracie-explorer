package com.raival.compose.file.explorer.screen.main.tab.files.task

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/*
 * Removes or renames entries of a zip by copying what stays byte by byte: nothing is
 * decompressed or compressed again, and the work grows evenly with the size of the archive.
 */

private const val END = 0x06054b50
private const val END64 = 0x06064b50
private const val END64_LOCATOR = 0x07064b50
private const val CENTRAL = 0x02014b50
private const val LOCAL = 0x04034b50
/** General purpose flag telling that the name is written in UTF-8 */
private const val UTF8_FLAG = 0x0800
private const val MAX16 = 0xFFFFL
private const val MAX32 = 0xFFFFFFFFL

private class Entry(
    val name: String,
    val record: ByteArray,
    val offset: Long,
    val nameSize: Int,
    /** Where the offset is written inside [record], and whether it takes 8 bytes */
    val offsetAt: Int,
    val wideOffset: Boolean
) {
    var end = 0L
    var newOffset = 0L
    /** The name to write, only when it changes */
    var renamed: ByteArray? = null
}

private fun little(bytes: ByteArray): ByteBuffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
private fun ByteBuffer.u16(at: Int) = getShort(at).toLong() and MAX16
private fun ByteBuffer.u32(at: Int) = getInt(at).toLong() and MAX32

private fun RandomAccessFile.readAt(position: Long, size: Int): ByteArray {
    seek(position)
    return ByteArray(size).also { readFully(it) }
}

/**
 * [targets] are paths without trailing slash, each with whether it is a folder (which takes all
 * its content with it). The original is only replaced once the new zip is complete: if it fails,
 * or [isCancelled] turns true, it stays as it was.
 */
fun removeZipEntries(
    zip: File,
    targets: List<Pair<String, Boolean>>,
    isCancelled: () -> Boolean,
    onProgress: (Float, String) -> Unit
) {
    val paths = targets.map { it.first }.toHashSet()
    val folders = targets.filter { it.second }.map { it.first }.toHashSet()

    replaceZip(zip, isCancelled, onProgress) { name ->
        val path = name.removeSuffix("/")
        val doomed = path in paths ||
                path.indices.any { path[it] == '/' && path.substring(0, it) in folders }
        if (doomed) null else name
    }
}

/**
 * [renames] maps old paths to new ones, without trailing slash. Those also in [folders] take
 * their content along. Same safety as [removeZipEntries].
 */
fun renameZipEntries(
    zip: File,
    renames: Map<String, String>,
    folders: Set<String>,
    isCancelled: () -> Boolean,
    onProgress: (Float, String) -> Unit
) {
    replaceZip(zip, isCancelled, onProgress) { name ->
        val path = name.removeSuffix("/")
        val direct = renames[path]
        if (direct != null) {
            direct + name.substring(path.length)
        } else {
            val cut = path.indices.firstOrNull {
                path[it] == '/' && path.substring(0, it) in folders
            }
            if (cut == null) name else renames.getValue(path.substring(0, cut)) + name.substring(cut)
        }
    }
}

/** [newName] says what each entry is to be called: the same, another one, or null to drop it. */
private fun replaceZip(
    zip: File,
    isCancelled: () -> Boolean,
    onProgress: (Float, String) -> Unit,
    newName: (String) -> String?
) {
    val temp = File.createTempFile("${zip.name}.", ".tmp", zip.absoluteFile.parentFile)
    try {
        RandomAccessFile(zip, "r").use { input ->
            rewrite(input, temp, isCancelled, onProgress, newName)
        }
        Files.move(temp.toPath(), zip.toPath(), StandardCopyOption.REPLACE_EXISTING)
    } finally {
        temp.delete()
    }
}

private fun rewrite(
    input: RandomAccessFile,
    temp: File,
    isCancelled: () -> Boolean,
    onProgress: (Float, String) -> Unit,
    newName: (String) -> String?
) {
    // End record: the last thing in the file, followed only by the zip comment
    val length = input.length()
    val tailSize = minOf(length, 22 + MAX16).toInt()
    val tail = little(input.readAt(length - tailSize, tailSize))
    val endInTail = (tailSize - 22 downTo 0).firstOrNull {
        tail.getInt(it) == END && it + 22 + tail.u16(it + 20) == tailSize.toLong()
    } ?: throw IOException("Not a valid zip file")
    val endPosition = length - tailSize + endInTail
    val comment = tail.array().copyOfRange(endInTail + 22, tailSize)

    if (tail.u16(endInTail + 4) != 0L) throw IOException("Split zip files are not supported")

    var directorySize = tail.u32(endInTail + 12)
    var directoryOffset = tail.u32(endInTail + 16)
    var directoryEnd = endPosition

    // Big archives keep the real values in the zip64 end record
    val zip64 = endPosition >= 20 &&
            little(input.readAt(endPosition - 20, 4)).getInt(0) == END64_LOCATOR
    if (zip64) {
        var position = little(input.readAt(endPosition - 20, 20)).getLong(8)
        // The stored position is off when something was put in front of the zip
        if (little(input.readAt(position, 4)).getInt(0) != END64) position = endPosition - 76
        val record = little(input.readAt(position, 56))
        if (record.getInt(0) != END64) throw IOException("Not a valid zip file")
        directorySize = record.getLong(40)
        directoryOffset = record.getLong(48)
        directoryEnd = position
    }

    val directoryStart = directoryEnd - directorySize
    // Bytes in front of the zip itself (self-extracting archives): offsets don't count them
    val prefix = directoryStart - directoryOffset
    if (prefix < 0 || directorySize > Int.MAX_VALUE) throw IOException("Not a valid zip file")

    val directory = input.readAt(directoryStart, directorySize.toInt())
    val view = little(directory)
    val entries = ArrayList<Entry>()
    var at = 0
    while (at + 46 <= directory.size && view.getInt(at) == CENTRAL) {
        val nameSize = view.u16(at + 28).toInt()
        val extraSize = view.u16(at + 30).toInt()
        val size = 46 + nameSize + extraSize + view.u16(at + 32).toInt()

        var offset = view.u32(at + 42)
        var offsetAt = 42
        val wide = offset == MAX32
        if (wide) {
            var extra = at + 46 + nameSize
            val extraEnd = extra + extraSize
            while (extra + 4 <= extraEnd && view.u16(extra) != 1L) extra += 4 + view.u16(extra + 2).toInt()
            if (extra + 4 > extraEnd) throw IOException("Not a valid zip file")
            var field = extra + 4
            if (view.u32(at + 24) == MAX32) field += 8
            if (view.u32(at + 20) == MAX32) field += 8
            offset = view.getLong(field)
            offsetAt = field - at
        }

        entries.add(
            Entry(
                // Same names as java.util.zip, which is what lists the archive
                name = String(directory, at + 46, nameSize, Charsets.UTF_8),
                record = directory.copyOfRange(at, at + size),
                offset = offset + prefix,
                nameSize = nameSize,
                offsetAt = offsetAt,
                wideOffset = wide
            )
        )
        at += size
    }
    if (at != directory.size) throw IOException("Not a valid zip file")

    val byPosition = entries.sortedBy { it.offset }

    // An APK signature block sits before the directory. It stops being valid, so it is dropped
    var dataEnd = directoryStart
    if (directoryStart >= 32 &&
        String(input.readAt(directoryStart - 16, 16), Charsets.US_ASCII) == "APK Sig Block 42"
    ) {
        val blockSize = little(input.readAt(directoryStart - 24, 8)).getLong(0) + 8
        if (blockSize in 32..directoryStart) dataEnd = directoryStart - blockSize
    }
    byPosition.forEachIndexed { index, entry ->
        entry.end = if (index < byPosition.lastIndex) byPosition[index + 1].offset else dataEnd
    }

    val names = byPosition.map { newName(it.name) }
    if (byPosition.indices.all { names[it] == byPosition[it].name }) {
        throw IOException("Nothing to change in the archive")
    }

    // A new name must not land on another entry
    val unchanged = byPosition.indices
        .filter { names[it] == byPosition[it].name }
        .map { byPosition[it].name }
        .toHashSet()
    val given = HashSet<String>()
    byPosition.forEachIndexed { index, entry ->
        val name = names[index] ?: return@forEachIndexed
        if (name == entry.name) return@forEachIndexed
        if (name in unchanged || !given.add(name)) throw IOException("Already exists: $name")
        val bytes = name.toByteArray(Charsets.UTF_8)
        if (bytes.size > MAX16) throw IOException("Name too long")
        entry.renamed = bytes
    }

    val kept = byPosition.filterIndexed { index, _ -> names[index] != null }

    val total = kept.sumOf { it.end - it.offset }.coerceAtLeast(1)
    var copied = 0L
    var reported = 0L
    val buffer = ByteArray(128 * 1024)

    temp.outputStream().buffered(buffer.size).use { output ->
        var written = 0L
        fun write(bytes: ByteArray, size: Int = bytes.size) {
            output.write(bytes, 0, size)
            written += size
        }

        fun copy(from: Long, to: Long, onBytes: (Int) -> Unit) {
            input.seek(from)
            var left = to - from
            while (left > 0) {
                if (isCancelled()) throw IOException("Cancelled")
                val read = input.read(buffer, 0, minOf(left, buffer.size.toLong()).toInt())
                if (read < 0) throw IOException("The zip file ends too soon")
                write(buffer, read)
                left -= read
                onBytes(read)
            }
        }

        copy(0, prefix) {}

        kept.forEach { entry ->
            entry.newOffset = written - prefix
            if (!entry.wideOffset && entry.newOffset >= MAX32) throw IOException("The zip gets too big")

            var from = entry.offset
            entry.renamed?.let { name ->
                // The local header carries the name too, what follows it stays the same
                val header = little(input.readAt(entry.offset, 30))
                if (header.getInt(0) != LOCAL) throw IOException("Not a valid zip file")
                val oldSize = header.u16(26)
                header.putShort(6, (header.getShort(6).toInt() or UTF8_FLAG).toShort())
                header.putShort(26, name.size.toShort())
                write(header.array())
                write(name)
                from += 30 + oldSize
                copied += 30 + oldSize
            }

            copy(from, entry.end) { read ->
                copied += read
                // Not on every entry, there can be many thousands of tiny ones
                if (copied - reported >= total / 200 || copied == total) {
                    reported = copied
                    onProgress(copied.toFloat() / total, entry.name)
                }
            }
        }

        // The directory keeps its order, only the positions change
        val newDirectoryOffset = written - prefix
        val keptSet = kept.toHashSet()
        var count = 0L
        entries.filter { it in keptSet }.forEach { entry ->
            var bytes = entry.record
            var offsetAt = entry.offsetAt
            entry.renamed?.let { name ->
                bytes = bytes.copyOfRange(0, 46) + name +
                        bytes.copyOfRange(46 + entry.nameSize, bytes.size)
                val header = little(bytes)
                header.putShort(8, (header.getShort(8).toInt() or UTF8_FLAG).toShort())
                header.putShort(28, name.size.toShort())
                // The zip64 offset sits after the name, so it moved with it
                if (entry.wideOffset) offsetAt += name.size - entry.nameSize
            }
            val record = little(bytes)
            if (entry.wideOffset) record.putLong(offsetAt, entry.newOffset)
            else record.putInt(offsetAt, entry.newOffset.toInt())
            write(bytes)
            count++
        }
        val newDirectorySize = written - prefix - newDirectoryOffset

        if (zip64 || count >= MAX16 || newDirectoryOffset >= MAX32 || newDirectorySize >= MAX32) {
            val recordOffset = written - prefix
            val end64 = little(ByteArray(76))
            end64.putInt(END64).putLong(44).putShort(45).putShort(45).putInt(0).putInt(0)
                .putLong(count).putLong(count).putLong(newDirectorySize).putLong(newDirectoryOffset)
                .putInt(END64_LOCATOR).putInt(0).putLong(recordOffset).putInt(1)
            write(end64.array())
        }

        val end = little(ByteArray(22))
        end.putInt(END).putShort(0).putShort(0)
            .putShort(minOf(count, MAX16).toInt().toShort())
            .putShort(minOf(count, MAX16).toInt().toShort())
            .putInt(minOf(newDirectorySize, MAX32).toInt())
            .putInt(minOf(newDirectoryOffset, MAX32).toInt())
            .putShort(comment.size.toShort())
        write(end.array())
        write(comment)
    }
}
