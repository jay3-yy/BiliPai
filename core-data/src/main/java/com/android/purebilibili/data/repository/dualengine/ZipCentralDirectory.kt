package com.android.purebilibili.data.repository.dualengine

import java.io.ByteArrayInputStream
import java.util.zip.CRC32
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream

data class ZipEocd(
    val diskEntries: Int,
    val totalEntries: Int,
    val centralDirectorySize: Long,
    val centralDirectoryOffset: Long,
    val commentLength: Int,
    val eocdOffset: Long,
)

data class ZipCentralEntry(
    val name: String,
    val method: Int,
    val crc32: Long,
    val compressedSize: Long,
    val uncompressedSize: Long,
    val localHeaderOffset: Long,
    val flags: Int,
)

data class ZipLocalHeader(
    val method: Int,
    val flags: Int,
    val nameLength: Int,
    val extraLength: Int,
) {
    val headerSize: Int get() = 30 + nameLength + extraLength
}

/** Minimal ZIP End-of-Central-Directory and Central Directory parser for HTTP Range extraction. */
object ZipCentralDirectory {
    const val EOCD_TAIL_BYTES = 16 * 1024
    const val MAX_EOCD_SCAN_BYTES = 22 + 65_535
    const val MAX_ENTRY_BYTES = 64L * 1024L * 1024L
    private const val EOCD_SIG = 0x06054b50
    private const val ZIP64_EOCD_SIG = 0x06064b50
    private const val ZIP64_LOCATOR_SIG = 0x07064b50
    private const val CD_SIG = 0x02014b50
    private const val LOCAL_SIG = 0x04034b50
    private const val ZIP64_EXTRA_ID = 0x0001

    fun findEocd(tail: ByteArray, tailOffsetInFile: Long, fileSize: Long): ZipEocd {
        var index = tail.size - 22
        while (index >= 0) {
            if (u32(tail, index) == EOCD_SIG.toLong()) {
                val commentLength = u16(tail, index + 20)
                if (index + 22 + commentLength == tail.size) {
                    val eocdOffset = tailOffsetInFile + index
                    var totalEntries = u16(tail, index + 10)
                    var cdSize = u32(tail, index + 12)
                    var cdOffset = u32(tail, index + 16)
                    if (totalEntries == 0xFFFF || cdSize == 0xFFFFFFFFL || cdOffset == 0xFFFFFFFFL) {
                        val zip64 = readZip64Eocd(tail, index, tailOffsetInFile)
                        totalEntries = zip64.totalEntries
                        cdSize = zip64.centralDirectorySize
                        cdOffset = zip64.centralDirectoryOffset
                    }
                    if (cdOffset < 0L || cdSize < 0L || cdOffset + cdSize > fileSize) {
                        error("ZIP 中央目录超出文件范围")
                    }
                    return ZipEocd(
                        diskEntries = u16(tail, index + 8),
                        totalEntries = totalEntries,
                        centralDirectorySize = cdSize,
                        centralDirectoryOffset = cdOffset,
                        commentLength = commentLength,
                        eocdOffset = eocdOffset,
                    )
                }
            }
            index--
        }
        error("未找到 ZIP End-of-Central-Directory")
    }

    fun parseCentralDirectory(bytes: ByteArray): List<ZipCentralEntry> {
        val entries = ArrayList<ZipCentralEntry>()
        var offset = 0
        while (offset + 46 <= bytes.size) {
            if (u32(bytes, offset) != CD_SIG.toLong()) break
            val flags = u16(bytes, offset + 8)
            val method = u16(bytes, offset + 10)
            val crc = u32(bytes, offset + 16)
            var compressed = u32(bytes, offset + 20)
            var uncompressed = u32(bytes, offset + 24)
            val nameLen = u16(bytes, offset + 28)
            val extraLen = u16(bytes, offset + 30)
            val commentLen = u16(bytes, offset + 32)
            var localOffset = u32(bytes, offset + 42)
            val nameStart = offset + 46
            val extraStart = nameStart + nameLen
            val next = extraStart + extraLen + commentLen
            if (next > bytes.size) error("ZIP 中央目录条目不完整")
            val name = bytes.decodeToString(nameStart, nameStart + nameLen)
            if (compressed == 0xFFFFFFFFL || uncompressed == 0xFFFFFFFFL || localOffset == 0xFFFFFFFFL) {
                val zip64 = readZip64Extra(
                    extra = bytes.copyOfRange(extraStart, extraStart + extraLen),
                    uncompressed = uncompressed == 0xFFFFFFFFL,
                    compressed = compressed == 0xFFFFFFFFL,
                    localOffset = localOffset == 0xFFFFFFFFL,
                )
                if (uncompressed == 0xFFFFFFFFL) uncompressed = zip64.uncompressed
                if (compressed == 0xFFFFFFFFL) compressed = zip64.compressed
                if (localOffset == 0xFFFFFFFFL) localOffset = zip64.localOffset
            }
            entries += ZipCentralEntry(
                name = name.replace('\\', '/'),
                method = method,
                crc32 = crc,
                compressedSize = compressed,
                uncompressedSize = uncompressed,
                localHeaderOffset = localOffset,
                flags = flags,
            )
            offset = next
        }
        return entries
    }

    fun parseLocalHeader(header: ByteArray): ZipLocalHeader {
        if (header.size < 30) error("ZIP 本地文件头过短")
        if (u32(header, 0) != LOCAL_SIG.toLong()) error("ZIP 本地文件头签名无效")
        return ZipLocalHeader(
            method = u16(header, 8),
            flags = u16(header, 6),
            nameLength = u16(header, 26),
            extraLength = u16(header, 28),
        )
    }

    fun inflateEntry(entry: ZipCentralEntry, compressed: ByteArray): ByteArray {
        if (compressed.size.toLong() != entry.compressedSize) error("压缩数据长度不匹配: ${entry.name}")
        if (entry.uncompressedSize < 0L || entry.uncompressedSize > MAX_ENTRY_BYTES) {
            error("解压目标大小超出允许上限: ${entry.name}")
        }
        val raw = when (entry.method) {
            0 -> compressed
            8 -> inflateRaw(compressed, entry.uncompressedSize.toInt())
            else -> error("不支持的 ZIP 压缩方法 ${entry.method}: ${entry.name}")
        }
        if (raw.size.toLong() != entry.uncompressedSize) error("解压长度不匹配: ${entry.name}")
        val crc = CRC32().apply { update(raw) }.value
        if (crc != entry.crc32) error("CRC-32 校验失败: ${entry.name}")
        return raw
    }

    fun findEntry(entries: List<ZipCentralEntry>, name: String): ZipCentralEntry =
        entries.firstOrNull { it.name == name } ?: error("压缩包缺少 $name")

    private fun inflateRaw(compressed: ByteArray, expectedSize: Int): ByteArray {
        val inflater = Inflater(true)
        return try {
            InflaterInputStream(ByteArrayInputStream(compressed), inflater).use { input ->
                val out = ByteArray(expectedSize.coerceAtLeast(0))
                var offset = 0
                while (offset < out.size) {
                    val read = input.read(out, offset, out.size - offset)
                    if (read <= 0) break
                    offset += read
                }
                if (offset != out.size) error("DEFLATE 解压长度不足")
                out
            }
        } finally {
            inflater.end()
        }
    }

    private data class Zip64Values(
        val totalEntries: Int,
        val centralDirectorySize: Long,
        val centralDirectoryOffset: Long,
        val uncompressed: Long = 0L,
        val compressed: Long = 0L,
        val localOffset: Long = 0L,
    )

    private fun readZip64Eocd(tail: ByteArray, eocdIndex: Int, tailOffsetInFile: Long): Zip64Values {
        val locatorIndex = eocdIndex - 20
        if (locatorIndex < 0 || u32(tail, locatorIndex) != ZIP64_LOCATOR_SIG.toLong()) {
            error("缺少 ZIP64 EOCD locator")
        }
        val zip64Offset = u64(tail, locatorIndex + 8)
        val zip64Index = (zip64Offset - tailOffsetInFile).toInt()
        if (zip64Index < 0 || zip64Index + 56 > tail.size || u32(tail, zip64Index) != ZIP64_EOCD_SIG.toLong()) {
            error("ZIP64 EOCD 不在已读取的尾部范围内")
        }
        return Zip64Values(
            totalEntries = u64(tail, zip64Index + 32).toInt(),
            centralDirectorySize = u64(tail, zip64Index + 40),
            centralDirectoryOffset = u64(tail, zip64Index + 48),
        )
    }

    private fun readZip64Extra(
        extra: ByteArray,
        uncompressed: Boolean,
        compressed: Boolean,
        localOffset: Boolean,
    ): Zip64Values {
        var offset = 0
        while (offset + 4 <= extra.size) {
            val id = u16(extra, offset)
            val size = u16(extra, offset + 2)
            val start = offset + 4
            val end = start + size
            if (end > extra.size) break
            if (id == ZIP64_EXTRA_ID) {
                var cursor = start
                fun next(): Long {
                    val value = u64(extra, cursor)
                    cursor += 8
                    return value
                }
                return Zip64Values(
                    totalEntries = 0,
                    centralDirectorySize = 0L,
                    centralDirectoryOffset = 0L,
                    uncompressed = if (uncompressed) next() else 0L,
                    compressed = if (compressed) next() else 0L,
                    localOffset = if (localOffset) next() else 0L,
                )
            }
            offset = end
        }
        error("缺少 ZIP64 extra 字段")
    }

    private fun u16(bytes: ByteArray, offset: Int): Int {
        if (offset + 2 > bytes.size) error("ZIP 字段越界")
        return (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
    }

    private fun u32(bytes: ByteArray, offset: Int): Long {
        if (offset + 4 > bytes.size) error("ZIP 字段越界")
        return (bytes[offset].toLong() and 0xFF) or
            ((bytes[offset + 1].toLong() and 0xFF) shl 8) or
            ((bytes[offset + 2].toLong() and 0xFF) shl 16) or
            ((bytes[offset + 3].toLong() and 0xFF) shl 24)
    }

    private fun u64(bytes: ByteArray, offset: Int): Long {
        val low = u32(bytes, offset)
        val high = u32(bytes, offset + 4)
        return low or (high shl 32)
    }
}
