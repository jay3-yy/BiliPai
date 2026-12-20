package com.android.purebilibili.data.repository.dualengine

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipCentralDirectoryTest {
    @Test
    fun parsesEocdAndCentralDirectoryThenInflatesRangePayload() {
        val root = kotlin.io.path.createTempDirectory(prefix = "zip-range").toFile()
        try {
            val zip = File(root, "runtime.aar")
            val ort = ByteArray(4096) { index -> (index * 31).toByte() }
            val jni = ByteArray(2048) { index -> (index * 17).toByte() }
            ZipOutputStream(zip.outputStream()).use { out ->
                out.putNextEntry(ZipEntry("jni/armeabi-v7a/libonnxruntime.so").apply { method = ZipEntry.DEFLATED })
                out.write(ByteArray(512) { 9 })
                out.closeEntry()
                out.putNextEntry(ZipEntry("jni/arm64-v8a/libonnxruntime.so").apply { method = ZipEntry.DEFLATED })
                out.write(ort)
                out.closeEntry()
                out.putNextEntry(ZipEntry("jni/arm64-v8a/libonnxruntime4j_jni.so").apply { method = ZipEntry.DEFLATED })
                out.write(jni)
                out.closeEntry()
            }

            val bytes = zip.readBytes()
            val fileSize = bytes.size.toLong()
            val tailSize = minOf(bytes.size, ZipCentralDirectory.EOCD_TAIL_BYTES)
            val tailOffset = bytes.size - tailSize
            val tail = bytes.copyOfRange(tailOffset, bytes.size)
            val eocd = ZipCentralDirectory.findEocd(tail, tailOffset.toLong(), fileSize)
            assertEquals(3, eocd.totalEntries)
            assertTrue(eocd.centralDirectorySize > 0L)

            val cdStart = eocd.centralDirectoryOffset.toInt()
            val cdEnd = cdStart + eocd.centralDirectorySize.toInt()
            val entries = ZipCentralDirectory.parseCentralDirectory(bytes.copyOfRange(cdStart, cdEnd))
            val ortEntry = ZipCentralDirectory.findEntry(entries, "jni/arm64-v8a/libonnxruntime.so")
            val jniEntry = ZipCentralDirectory.findEntry(entries, "jni/arm64-v8a/libonnxruntime4j_jni.so")

            val extractedOrt = inflateFromArchive(bytes, ortEntry)
            val extractedJni = inflateFromArchive(bytes, jniEntry)
            assertArrayEquals(ort, extractedOrt)
            assertArrayEquals(jni, extractedJni)
            assertEquals(CRC32().apply { update(ort) }.value, ortEntry.crc32)
            assertEquals(ort.size.toLong(), ortEntry.uncompressedSize)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun storedEntriesRoundTripWithoutInflate() {
        val root = kotlin.io.path.createTempDirectory(prefix = "zip-store").toFile()
        try {
            val zip = File(root, "stored.zip")
            val payload = "plain-bytes".toByteArray()
            ZipOutputStream(zip.outputStream()).use { out ->
                val entry = ZipEntry("jni/arm64-v8a/libonnxruntime.so")
                entry.method = ZipEntry.STORED
                entry.size = payload.size.toLong()
                entry.compressedSize = payload.size.toLong()
                entry.crc = CRC32().apply { update(payload) }.value
                out.putNextEntry(entry)
                out.write(payload)
                out.closeEntry()
            }
            val bytes = zip.readBytes()
            val eocd = ZipCentralDirectory.findEocd(bytes, 0L, bytes.size.toLong())
            val cd = bytes.copyOfRange(
                eocd.centralDirectoryOffset.toInt(),
                (eocd.centralDirectoryOffset + eocd.centralDirectorySize).toInt(),
            )
            val entry = ZipCentralDirectory.findEntry(
                ZipCentralDirectory.parseCentralDirectory(cd),
                "jni/arm64-v8a/libonnxruntime.so",
            )
            assertEquals(0, entry.method)
            assertArrayEquals(payload, inflateFromArchive(bytes, entry))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun oversizedUncompressedEntryIsRejectedBeforeAllocation() {
        val entry = ZipCentralEntry(
            name = "jni/arm64-v8a/libonnxruntime.so",
            method = 8,
            crc32 = 0L,
            compressedSize = 4L,
            uncompressedSize = ZipCentralDirectory.MAX_ENTRY_BYTES + 1L,
            localHeaderOffset = 0L,
            flags = 0,
        )
        val rejected = runCatching {
            ZipCentralDirectory.inflateEntry(entry, ByteArray(4))
        }.isFailure
        assertTrue(rejected)
    }

    private fun inflateFromArchive(archive: ByteArray, entry: ZipCentralEntry): ByteArray {
        val localOffset = entry.localHeaderOffset.toInt()
        val local = ZipCentralDirectory.parseLocalHeader(archive.copyOfRange(localOffset, localOffset + 30))
        val dataStart = localOffset + local.headerSize
        val compressed = archive.copyOfRange(dataStart, dataStart + entry.compressedSize.toInt())
        return ZipCentralDirectory.inflateEntry(entry, compressed)
    }
}
