package com.iconcraft.studio.apkbuilder

import java.io.File
import java.io.FilterOutputStream
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ApkZipWriter {
    fun write(file: File, entries: Map<String, ByteArray>) {
        file.outputStream().buffered().use { write(it, entries) }
    }

    /** Writes one complete archive and closes the destination. */
    fun write(destination: OutputStream, entries: Map<String, ByteArray>) {
        // Leave room in the classic ZIP central directory for v1 signature files.
        require(entries.size + 3 < 0xffff) { "Too many APK entries" }
        val output = CountingStream(destination)
        ZipOutputStream(output).use { zip ->
            for ((name, bytes) in entries) {
                val entry = ZipEntry(name).apply {
                    method = ZipEntry.STORED
                    time = 946684800000L // Within DOS date range, no extended timestamp.
                    size = bytes.size.toLong()
                    compressedSize = size
                    crc = CRC32().apply { update(bytes) }.value
                }
                val start = output.position + 30 + name.toByteArray().size
                if (start % 4 != 0L) {
                    // Android alignment extra (0xd935), uint16 alignment, then zero padding.
                    val padding = ((4 - (start + 6) % 4) % 4).toInt()
                    entry.extra = byteArrayOf(0x35, 0xd9.toByte(), (2 + padding).toByte(), 0, 4, 0) +
                        ByteArray(padding)
                }
                zip.putNextEntry(entry)
                check(output.position % 4 == 0L) { "Unaligned ZIP entry: $name" }
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        require(output.position < 0xffffffffL) { "APK exceeds classic ZIP size limit" }
    }

    private class CountingStream(stream: OutputStream) : FilterOutputStream(stream) {
        var position = 0L
            private set

        override fun write(b: Int) {
            out.write(b)
            position++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            out.write(b, off, len)
            position += len
        }
    }
}
