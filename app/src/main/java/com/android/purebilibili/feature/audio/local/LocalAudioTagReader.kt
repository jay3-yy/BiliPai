package com.android.purebilibili.feature.audio.local

import android.content.Context
import android.net.Uri
import com.android.purebilibili.feature.audio.lyrics.LyricDocument
import com.android.purebilibili.feature.audio.lyrics.LyricLine
import com.android.purebilibili.feature.audio.lyrics.LyricSource
import com.android.purebilibili.feature.audio.lyrics.parseSplLyrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

private const val MAX_LRC_BYTES = 512 * 1024
private const val MAX_TAG_HEADER_BYTES = 4 * 1024 * 1024
private const val MAX_BASIC_METADATA_HEADER_BYTES = 512 * 1024
private const val MAX_ATOM_SCAN_STEPS = 256

internal data class EmbeddedAudioMetadata(
    val title: String = "",
    val artist: String = "",
    val albumArtist: String = "",
    val album: String = "",
)

/**
 * 本地音频内嵌歌词、基础标签与同名 `.lrc` 文件读取器。
 * 全部采用受限流式读取，不把整首无损音频加载进内存。
 */
internal object LocalAudioTagReader {

    /**
     * 受限读取音频头部基础标签（ID3v2、FLAC Vorbis Comment、WAV RIFF LIST INFO），
     * 仅在系统 MediaStore / MediaMetadataRetriever 缺失标签或出现 Latin-1 乱码时按需调用。
     */
    internal fun readEmbeddedBasicMetadata(
        context: Context,
        audioUri: String,
    ): EmbeddedAudioMetadata? {
        if (audioUri.isBlank()) return null
        return runCatching {
            val uri = Uri.parse(audioUri)
            val stream = if (uri.scheme.equals("file", ignoreCase = true)) {
                uri.path?.let { File(it).takeIf { f -> f.isFile && f.canRead() }?.inputStream() }
            } else {
                context.contentResolver.openInputStream(uri)
            } ?: return null
            stream.use { input ->
                val header = readExactOrLess(input, 12)
                if (header.size < 4) return null
                when {
                    header[0] == 'I'.code.toByte() && header[1] == 'D'.code.toByte() && header[2] == '3'.code.toByte() ->
                        parseId3v2BasicMetadata(header, input)
                    header[0] == 'f'.code.toByte() && header[1] == 'L'.code.toByte() && header[2] == 'a'.code.toByte() && header[3] == 'C'.code.toByte() ->
                        parseFlacBasicMetadata(header, input)
                    header.size >= 12 &&
                        header[0] == 'R'.code.toByte() && header[1] == 'I'.code.toByte() && header[2] == 'F'.code.toByte() && header[3] == 'F'.code.toByte() &&
                        header[8] == 'W'.code.toByte() && header[9] == 'A'.code.toByte() && header[10] == 'V'.code.toByte() && header[11] == 'E'.code.toByte() ->
                        parseWavRiffBasicMetadata(input)
                    else -> null
                }
            }
        }.getOrNull()
    }

    private fun parseId3v2BasicMetadata(header: ByteArray, input: InputStream): EmbeddedAudioMetadata? {
        if (header.size < 10) return null
        val majorVersion = header[3].toInt() and 0xFF
        val flags = header[5].toInt() and 0xFF
        val tagSize = ((header[6].toInt() and 0x7F) shl 21) or
            ((header[7].toInt() and 0x7F) shl 14) or
            ((header[8].toInt() and 0x7F) shl 7) or
            (header[9].toInt() and 0x7F)
        if (tagSize <= 0) return null
        val remaining = (tagSize - (header.size - 10)).coerceAtLeast(0).coerceAtMost(MAX_BASIC_METADATA_HEADER_BYTES)
        val bodyRest = readExactOrLess(input, remaining)
        val body = ByteArray((header.size - 10) + bodyRest.size)
        System.arraycopy(header, 10, body, 0, header.size - 10)
        System.arraycopy(bodyRest, 0, body, header.size - 10, bodyRest.size)
        val data = if ((flags and 0x80) != 0 && majorVersion < 4) removeId3Unsync(body) else body
        var offset = 0
        if ((flags and 0x40) != 0 && data.size >= 4) {
            val extSize = if (majorVersion >= 4) readSynchsafeInt(data, 0) else readBigEndianInt(data, 0)
            offset = (if (majorVersion >= 4) extSize else extSize + 4).coerceAtLeast(0)
        }
        var title = ""
        var artist = ""
        var albumArtist = ""
        var album = ""
        val headerSize = if (majorVersion == 2) 6 else 10
        while (offset + headerSize <= data.size) {
            if (data[offset] == 0.toByte()) break
            val frameId: String
            val frameSize: Int
            if (majorVersion == 2) {
                frameId = String(data, offset, 3, Charsets.ISO_8859_1)
                frameSize = ((data[offset + 3].toInt() and 0xFF) shl 16) or
                    ((data[offset + 4].toInt() and 0xFF) shl 8) or
                    (data[offset + 5].toInt() and 0xFF)
            } else {
                frameId = String(data, offset, 4, Charsets.ISO_8859_1)
                frameSize = if (majorVersion >= 4) readSynchsafeInt(data, offset + 4) else readBigEndianInt(data, offset + 4)
            }
            if (frameSize <= 0 || offset + headerSize + frameSize > data.size) break
            val payloadStart = offset + headerSize
            if (frameSize >= 2) {
                val encoding = data[payloadStart].toInt() and 0xFF
                val text = decodeId3Text(data, payloadStart + 1, frameSize - 1, encoding).orEmpty().trim()
                when (frameId) {
                    "TIT2", "TT2" -> if (title.isBlank()) title = text
                    "TPE1", "TP1" -> if (artist.isBlank()) artist = text
                    "TPE2", "TP2" -> if (albumArtist.isBlank()) albumArtist = text
                    "TALB", "TAL" -> if (album.isBlank()) album = text
                }
            }
            offset += headerSize + frameSize
            if (title.isNotBlank() && artist.isNotBlank() && album.isNotBlank()) break
        }
        if (title.isBlank() && artist.isBlank() && albumArtist.isBlank() && album.isBlank()) return null
        return EmbeddedAudioMetadata(title = title, artist = artist, albumArtist = albumArtist, album = album)
    }

    private fun parseFlacBasicMetadata(header: ByteArray, input: InputStream): EmbeddedAudioMetadata? {
        val buffered = java.io.SequenceInputStream(
            java.io.ByteArrayInputStream(header, 4, (header.size - 4).coerceAtLeast(0)),
            input,
        )
        var steps = 0
        while (steps++ < 32) {
            val blockHeader = readExactOrLess(buffered, 4)
            if (blockHeader.size < 4) break
            val isLast = (blockHeader[0].toInt() and 0x80) != 0
            val blockType = blockHeader[0].toInt() and 0x7F
            val length = ((blockHeader[1].toInt() and 0xFF) shl 16) or
                ((blockHeader[2].toInt() and 0xFF) shl 8) or
                (blockHeader[3].toInt() and 0xFF)
            if (length < 0 || length > MAX_BASIC_METADATA_HEADER_BYTES) break
            if (blockType == 4) {
                val payload = readExactOrLess(buffered, length)
                return parseVorbisBasicMetadata(payload)
            } else {
                skipFully(buffered, length.toLong())
            }
            if (isLast) break
        }
        return null
    }

    private fun parseVorbisBasicMetadata(data: ByteArray): EmbeddedAudioMetadata? {
        if (data.size < 8) return null
        var pos = 0
        val vendorLen = readLittleEndianInt(data, pos)
        pos += 4
        if (vendorLen < 0 || pos + vendorLen + 4 > data.size) return null
        pos += vendorLen
        val count = readLittleEndianInt(data, pos).coerceAtMost(512)
        pos += 4
        var title = ""
        var artist = ""
        var albumArtist = ""
        var album = ""
        repeat(count.coerceAtLeast(0)) {
            if (pos + 4 > data.size) return@repeat
            val len = readLittleEndianInt(data, pos)
            pos += 4
            if (len < 0 || pos + len > data.size) return@repeat
            val entry = String(data, pos, len, Charsets.UTF_8)
            pos += len
            val eq = entry.indexOf('=')
            if (eq > 0) {
                val key = entry.substring(0, eq).trim().uppercase()
                val value = entry.substring(eq + 1).trim()
                when (key) {
                    "TITLE" -> if (title.isBlank()) title = value
                    "ARTIST" -> if (artist.isBlank()) artist = value
                    "ALBUMARTIST", "ALBUM ARTIST" -> if (albumArtist.isBlank()) albumArtist = value
                    "ALBUM" -> if (album.isBlank()) album = value
                }
            }
        }
        if (title.isBlank() && artist.isBlank() && albumArtist.isBlank() && album.isBlank()) return null
        return EmbeddedAudioMetadata(title = title, artist = artist, albumArtist = albumArtist, album = album)
    }

    private fun parseWavRiffBasicMetadata(input: InputStream): EmbeddedAudioMetadata? {
        var scannedBytes = 0
        var steps = 0
        var title = ""
        var artist = ""
        var album = ""
        while (steps++ < 32 && scannedBytes < MAX_BASIC_METADATA_HEADER_BYTES) {
            val chunkHeader = readExactOrLess(input, 8)
            if (chunkHeader.size < 8) break
            scannedBytes += 8
            val chunkId = String(chunkHeader, 0, 4, Charsets.ISO_8859_1)
            val chunkSize = readLittleEndianInt(chunkHeader, 4).coerceAtLeast(0)
            val paddedSize = chunkSize + (chunkSize and 1)
            if (chunkId == "LIST" && chunkSize in 4..MAX_BASIC_METADATA_HEADER_BYTES) {
                val listBytes = readExactOrLess(input, paddedSize)
                scannedBytes += listBytes.size
                if (listBytes.size >= 4 && String(listBytes, 0, 4, Charsets.ISO_8859_1) == "INFO") {
                    var pos = 4
                    while (pos + 8 <= listBytes.size) {
                        val subId = String(listBytes, pos, 4, Charsets.ISO_8859_1)
                        val subSize = readLittleEndianInt(listBytes, pos + 4).coerceAtLeast(0)
                        pos += 8
                        if (pos + subSize > listBytes.size) break
                        val value = decodeId3Latin1OrGbk(listBytes.copyOfRange(pos, pos + subSize))
                            .trimEnd('\u0000')
                            .trim()
                        when (subId) {
                            "INAM" -> if (title.isBlank()) title = value
                            "IART" -> if (artist.isBlank()) artist = value
                            "IPRD" -> if (album.isBlank()) album = value
                        }
                        pos += subSize + (subSize and 1)
                    }
                    break
                }
            } else if (chunkId == "id3 " && chunkSize in 10..MAX_BASIC_METADATA_HEADER_BYTES) {
                val id3Bytes = readExactOrLess(input, paddedSize)
                if (id3Bytes.size >= 10 &&
                    id3Bytes[0] == 'I'.code.toByte() && id3Bytes[1] == 'D'.code.toByte() && id3Bytes[2] == '3'.code.toByte()
                ) {
                    return parseId3v2BasicMetadata(
                        header = id3Bytes.copyOfRange(0, minOf(12, id3Bytes.size)),
                        input = java.io.ByteArrayInputStream(id3Bytes, minOf(12, id3Bytes.size), (id3Bytes.size - 12).coerceAtLeast(0)),
                    )
                }
                break
            } else {
                // 跳过音频 data 块时避免扫描几十 MB PCM 数据
                if (chunkId == "data") break
                if (paddedSize > MAX_BASIC_METADATA_HEADER_BYTES) break
                skipFully(input, paddedSize.toLong())
                scannedBytes += paddedSize
            }
        }
        if (title.isBlank() && artist.isBlank() && album.isBlank()) return null
        return EmbeddedAudioMetadata(title = title, artist = artist, album = album)
    }

    private fun readExactOrLess(input: InputStream, count: Int): ByteArray {
        if (count <= 0) return ByteArray(0)
        val buf = ByteArray(count)
        val read = readFullyOrEof(input, buf, 0, count)
        return if (read == count) buf else buf.copyOf(read.coerceAtLeast(0))
    }

    private fun readSynchsafeInt(data: ByteArray, offset: Int): Int =
        if (offset + 4 <= data.size) decodeSynchsafeInt(data, offset) else 0

    private fun readBigEndianInt(data: ByteArray, offset: Int): Int =
        if (offset + 4 <= data.size) decodeBigEndianInt(data, offset) else 0

    private fun skipFully(input: InputStream, count: Long) {
        if (count > 0L) skipExactly(input, count)
    }

    private fun readLittleEndianInt(data: ByteArray, offset: Int): Int =
        if (offset + 4 <= data.size) decodeLittleEndianInt(data, offset) else 0

    suspend fun readLyricsForLocalTrack(
        context: Context,
        audioUri: String,
        lyricsUri: String?,
        filePath: String?,
    ): LyricDocument? = withContext(Dispatchers.IO) {
        // 1. 优先读取已记录的同名 .lrc URI
        lyricsUri?.takeIf { it.isNotBlank() }?.let { uriStr ->
            readLrcFromUri(context, uriStr)?.let { return@withContext it }
        }
        // 2. 若有可读文件路径，尝试读取同目录同名 .lrc 文件
        filePath?.takeIf { it.isNotBlank() }?.let { path ->
            findSiblingLrcFile(path)?.let { lrcFile ->
                runCatching { lrcFile.readBytes().takeIf { it.size <= MAX_LRC_BYTES } }
                    .getOrNull()
                    ?.let(::decodeLrcBytes)
                    ?.let(::parseLocalLyricsText)
                    ?.let { return@withContext it }
            }
        }
        // 3. 读取音频文件内嵌歌词（ID3v2 USLT/SYLT、FLAC/OGG/OPUS Vorbis Comment、MP4/M4A ©lyr）
        if (audioUri.isNotBlank()) {
            readEmbeddedLyrics(context, audioUri)?.let { raw ->
                parseLocalLyricsText(raw)?.let { return@withContext it }
            }
        }
        null
    }

    private fun findSiblingLrcFile(audioFilePath: String): File? {
        val audioFile = File(audioFilePath)
        val parent = audioFile.parentFile ?: return null
        if (!parent.isDirectory || !parent.canRead()) return null
        val baseName = extractBaseFileName(audioFile.name)
        if (baseName.isBlank()) return null
        val direct = File(parent, "$baseName.lrc")
        if (direct.isFile && direct.canRead()) return direct
        return parent.listFiles()?.firstOrNull { candidate ->
            candidate.isFile &&
                candidate.canRead() &&
                candidate.name.equals("$baseName.lrc", ignoreCase = true)
        }
    }

    private fun readLrcFromUri(context: Context, uriStr: String): LyricDocument? {
        val bytes = runCatching {
            val uri = Uri.parse(uriStr)
            if (uri.scheme.equals("file", ignoreCase = true)) {
                val file = uri.path?.let(::File) ?: return null
                if (!file.isFile || !file.canRead() || file.length() > MAX_LRC_BYTES) return null
                file.readBytes()
            } else {
                context.contentResolver.openInputStream(uri)?.use { readBoundedBytes(it, MAX_LRC_BYTES) }
            }
        }.getOrNull() ?: return null
        val text = decodeLrcBytes(bytes)
        return parseLocalLyricsText(text)
    }

    private fun readEmbeddedLyrics(context: Context, audioUri: String): String? {
        return runCatching {
            val uri = Uri.parse(audioUri)
            val stream = if (uri.scheme.equals("file", ignoreCase = true)) {
                uri.path?.let(::File)?.takeIf { it.isFile && it.canRead() }?.inputStream()
            } else {
                context.contentResolver.openInputStream(uri)
            } ?: return null
            stream.use { extractEmbeddedLyricsFromStream(it) }
        }.getOrNull()
    }

    internal fun decodeLrcBytes(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        // BOM 探测
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        // 严格 UTF-8 解码，失败时回退 GB18030（常见中文 .lrc 编码）
        val strictUtf8 = runCatching {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        }.getOrNull()
        if (strictUtf8 != null) return strictUtf8
        return runCatching {
            String(bytes, Charset.forName("GB18030"))
        }.getOrElse {
            String(bytes, Charsets.UTF_8)
        }
    }

    internal fun parseLocalLyricsText(raw: String): LyricDocument? {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return null
        val parsed = parseSplLyrics(cleaned, source = LyricSource.LOCAL)
        if (parsed.lines.isNotEmpty()) return parsed
        // 纯文本无时间戳内嵌歌词：保留逐行展示，不阻断播放页歌词浏览
        val plainLines = cleaned.lineSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .toList()
        if (plainLines.isEmpty()) return null
        return LyricDocument(
            metadata = mapOf("unsynced" to "true"),
            lines = plainLines.mapIndexed { index, text ->
                LyricLine(
                    startTimeMs = index.toLong(),
                    endTimeMs = index.toLong() + 1L,
                    text = text,
                )
            },
            source = LyricSource.LOCAL,
        )
    }

    internal fun extractEmbeddedLyricsFromStream(stream: InputStream): String? {
        val header = ByteArray(12)
        val headLen = readFullyOrEof(stream, header, 0, header.size)
        if (headLen < 4) return null

        return when {
            // ID3v2 ("ID3")
            header[0] == 'I'.code.toByte() && header[1] == 'D'.code.toByte() && header[2] == '3'.code.toByte() && headLen >= 10 ->
                extractId3v2Lyrics(header, headLen, stream)

            // FLAC ("fLaC")
            header[0] == 'f'.code.toByte() && header[1] == 'L'.code.toByte() &&
                header[2] == 'a'.code.toByte() && header[3] == 'C'.code.toByte() ->
                extractFlacLyrics(header, headLen, stream)

            // MP4 / M4A ("....ftyp")
            headLen >= 8 && header[4] == 'f'.code.toByte() && header[5] == 't'.code.toByte() &&
                header[6] == 'y'.code.toByte() && header[7] == 'p'.code.toByte() ->
                extractMp4Lyrics(header, headLen, stream)

            // OGG / OPUS ("OggS")
            header[0] == 'O'.code.toByte() && header[1] == 'g'.code.toByte() &&
                header[2] == 'g'.code.toByte() && header[3] == 'S'.code.toByte() ->
                extractOggVorbisCommentLyrics(header, headLen, stream)

            else -> null
        }
    }

    // ---- ID3v2 (MP3 / FLAC with ID3 wrapper) ----
    private fun extractId3v2Lyrics(header: ByteArray, headLen: Int, stream: InputStream): String? {
        val majorVersion = header[3].toInt() and 0xFF
        if (majorVersion !in 3..4) return null
        val flags = header[5].toInt() and 0xFF
        val tagSize = decodeSynchsafeInt(header, 6)
        if (tagSize <= 0 || tagSize > MAX_TAG_HEADER_BYTES) return null

        val extraRead = (headLen - 10).coerceAtLeast(0)
        val payload = ByteArray(tagSize)
        if (extraRead > 0) {
            System.arraycopy(header, 10, payload, 0, minOf(extraRead, tagSize))
        }
        val remaining = tagSize - extraRead
        if (remaining > 0) {
            val got = readFullyOrEof(stream, payload, extraRead, remaining)
            if (got <= 0) return null
        }

        val unsync = (flags and 0x80) != 0
        var offset = 0
        // Extended header
        if ((flags and 0x40) != 0 && payload.size >= 4) {
            val extSize = if (majorVersion == 4) decodeSynchsafeInt(payload, 0) else decodeBigEndianInt(payload, 0)
            offset += if (majorVersion == 4) extSize.coerceAtLeast(0) else (extSize + 4).coerceAtLeast(0)
        }

        var fallbackUnsynced: String? = null
        while (offset + 10 <= payload.size) {
            if (payload[offset] == 0.toByte()) break
            val frameId = String(payload, offset, 4, Charsets.ISO_8859_1)
            val rawFrameSize = if (majorVersion == 4) {
                decodeSynchsafeInt(payload, offset + 4)
            } else {
                decodeBigEndianInt(payload, offset + 4)
            }
            val frameFlags = ((payload[offset + 8].toInt() and 0xFF) shl 8) or (payload[offset + 9].toInt() and 0xFF)
            offset += 10
            if (rawFrameSize <= 0 || offset + rawFrameSize > payload.size) break
            val frameData = payload.copyOfRange(offset, offset + rawFrameSize)
            offset += rawFrameSize

            val frameUnsync = unsync || (majorVersion == 4 && (frameFlags and 0x0002) != 0)
            val normalized = if (frameUnsync) removeId3Unsync(frameData) else frameData

            when (frameId) {
                "SYLT" -> parseId3SyltFrame(normalized)?.takeIf { it.isNotBlank() }?.let { return it }
                "USLT" -> {
                    val text = parseId3UsltFrame(normalized)?.takeIf { it.isNotBlank() }
                    if (text != null) {
                        if (text.contains('[')) return text
                        if (fallbackUnsynced == null) fallbackUnsynced = text
                    }
                }
            }
        }
        return fallbackUnsynced
    }

    private fun parseId3UsltFrame(data: ByteArray): String? {
        if (data.size < 5) return null
        val encoding = data[0].toInt() and 0xFF
        // Bytes 1..3 are ISO-639-2 language code
        val bodyStart = findId3TextTerminatorEnd(data, 4, encoding) ?: return null
        if (bodyStart >= data.size) return null
        return decodeId3Text(data, bodyStart, data.size - bodyStart, encoding)?.trim()
    }

    private fun parseId3SyltFrame(data: ByteArray): String? {
        if (data.size < 7) return null
        val encoding = data[0].toInt() and 0xFF
        val timestampFormat = data[4].toInt() and 0xFF
        if (timestampFormat != 2) return null // 2 = milliseconds
        var cursor = findId3TextTerminatorEnd(data, 6, encoding) ?: return null
        val sb = StringBuilder()
        val isWide = encoding == 1 || encoding == 2
        while (cursor < data.size) {
            val endOfText = findId3TextTerminatorEnd(data, cursor, encoding) ?: break
            val textByteLen = (endOfText - cursor) - if (isWide) 2 else 1
            if (endOfText + 4 > data.size) break
            val lineText = decodeId3Text(data, cursor, textByteLen.coerceAtLeast(0), encoding).orEmpty().trim()
            val timeMs = decodeBigEndianInt(data, endOfText).toLong() and 0xFFFFFFFFL
            cursor = endOfText + 4
            if (lineText.isNotEmpty()) {
                val mins = timeMs / 60_000L
                val secs = (timeMs % 60_000L) / 1_000L
                val millis = timeMs % 1_000L
                sb.append("[%02d:%02d.%03d]%s\n".format(java.util.Locale.ROOT, mins, secs, millis, lineText))
            }
        }
        return sb.toString().takeIf { it.isNotBlank() }
    }

    private fun findId3TextTerminatorEnd(data: ByteArray, start: Int, encoding: Int): Int? {
        if (start >= data.size) return null
        val isWide = encoding == 1 || encoding == 2
        if (isWide) {
            var i = start
            while (i + 1 < data.size) {
                if (data[i] == 0.toByte() && data[i + 1] == 0.toByte()) return i + 2
                i += 2
            }
        } else {
            for (i in start until data.size) {
                if (data[i] == 0.toByte()) return i + 1
            }
        }
        return null
    }

    private fun decodeId3Text(data: ByteArray, offset: Int, length: Int, encoding: Int): String? {
        if (length <= 0 || offset < 0 || offset + length > data.size) return null
        val slice = data.copyOfRange(offset, offset + length)
        return when (encoding) {
            0 -> decodeId3Latin1OrGbk(slice)
            1 -> decodeUtf16WithBom(slice)
            2 -> String(slice, Charsets.UTF_16BE)
            3 -> String(slice, Charsets.UTF_8)
            else -> String(slice, Charsets.UTF_8)
        }.trimEnd('\u0000')
    }

    private fun decodeId3Latin1OrGbk(bytes: ByteArray): String {
        val hasHighByte = bytes.any { (it.toInt() and 0x80) != 0 }
        if (!hasHighByte) return String(bytes, Charsets.ISO_8859_1)
        val strictUtf8 = runCatching {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        }.getOrNull()
        if (!strictUtf8.isNullOrBlank() && '\uFFFD' !in strictUtf8) {
            return strictUtf8
        }
        val gb18030 = runCatching {
            Charset.forName("GB18030").newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        }.getOrNull()
        if (!gb18030.isNullOrBlank() && '\uFFFD' !in gb18030 && containsCjkOrKanaOrHangul(gb18030)) {
            return gb18030
        }
        return String(bytes, Charsets.ISO_8859_1)
    }

    private fun decodeUtf16WithBom(bytes: ByteArray): String {
        if (bytes.size >= 2) {
            if (bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
                return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            }
            if (bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
                return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            }
        }
        return String(bytes, Charsets.UTF_16)
    }

    private fun removeId3Unsync(data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(data.size)
        var i = 0
        while (i < data.size) {
            val b = data[i]
            out.write(b.toInt())
            if (b == 0xFF.toByte() && i + 1 < data.size && data[i + 1] == 0.toByte()) {
                i += 2
            } else {
                i += 1
            }
        }
        return out.toByteArray()
    }

    // ---- FLAC (Vorbis Comment block type 4) ----
    private fun extractFlacLyrics(header: ByteArray, headLen: Int, stream: InputStream): String? {
        val combined = PrefixInputStream(header, 4, (headLen - 4).coerceAtLeast(0), stream)
        var bytesScanned = 0
        val blockHeader = ByteArray(4)
        while (bytesScanned < MAX_TAG_HEADER_BYTES) {
            if (readFullyOrEof(combined, blockHeader, 0, 4) < 4) return null
            bytesScanned += 4
            val isLast = (blockHeader[0].toInt() and 0x80) != 0
            val blockType = blockHeader[0].toInt() and 0x7F
            val length = ((blockHeader[1].toInt() and 0xFF) shl 16) or
                ((blockHeader[2].toInt() and 0xFF) shl 8) or
                (blockHeader[3].toInt() and 0xFF)
            if (length < 0 || bytesScanned + length > MAX_TAG_HEADER_BYTES) return null
            if (blockType == 4) {
                val commentBytes = ByteArray(length)
                if (readFullyOrEof(combined, commentBytes, 0, length) == length) {
                    parseVorbisCommentsForLyrics(commentBytes)?.let { return it }
                }
                return null
            } else {
                skipExactly(combined, length.toLong())
                bytesScanned += length
            }
            if (isLast) break
        }
        return null
    }

    // ---- OGG / OPUS (Vorbis Comment in initial pages) ----
    private fun extractOggVorbisCommentLyrics(header: ByteArray, headLen: Int, stream: InputStream): String? {
        val chunk = ByteArray(128 * 1024)
        System.arraycopy(header, 0, chunk, 0, headLen)
        val extra = readFullyOrEof(stream, chunk, headLen, chunk.size - headLen)
        val total = headLen + extra.coerceAtLeast(0)
        // Find "OpusTags" or "\u0003vorbis"
        val opusMagic = "OpusTags".toByteArray(Charsets.ISO_8859_1)
        val vorbisMagic = byteArrayOf(0x03, 'v'.code.toByte(), 'o'.code.toByte(), 'r'.code.toByte(), 'b'.code.toByte(), 'i'.code.toByte(), 's'.code.toByte())
        val startOffset = findSubarray(chunk, total, opusMagic)?.let { it + opusMagic.size }
            ?: findSubarray(chunk, total, vorbisMagic)?.let { it + vorbisMagic.size }
            ?: return null
        if (startOffset >= total) return null
        return parseVorbisCommentsForLyrics(chunk.copyOfRange(startOffset, total))
    }

    internal fun parseVorbisCommentsForLyrics(bytes: ByteArray): String? {
        if (bytes.size < 8) return null
        var offset = 0
        val vendorLen = decodeLittleEndianInt(bytes, offset)
        offset += 4
        if (vendorLen < 0 || offset + vendorLen + 4 > bytes.size) return null
        offset += vendorLen
        val count = decodeLittleEndianInt(bytes, offset)
        offset += 4
        if (count <= 0 || count > 4096) return null
        var unsynced: String? = null
        for (i in 0 until count) {
            if (offset + 4 > bytes.size) break
            val len = decodeLittleEndianInt(bytes, offset)
            offset += 4
            if (len < 0 || offset + len > bytes.size) break
            val entry = String(bytes, offset, len, Charsets.UTF_8)
            offset += len
            val eq = entry.indexOf('=')
            if (eq <= 0) continue
            val key = entry.substring(0, eq).trim().uppercase(java.util.Locale.ROOT)
            val value = entry.substring(eq + 1).trim()
            if (value.isEmpty()) continue
            when (key) {
                "LYRICS", "SYNCEDLYRICS" -> if (value.contains('[')) return value else if (unsynced == null) unsynced = value
                "UNSYNCEDLYRICS", "UNSYNCED LYRICS" -> if (unsynced == null) unsynced = value
            }
        }
        return unsynced
    }

    // ---- MP4 / M4A (moov -> udta -> meta -> ilst -> ©lyr) ----
    private fun extractMp4Lyrics(header: ByteArray, headLen: Int, stream: InputStream): String? {
        val combined = PrefixInputStream(header, 0, headLen, stream)
        var steps = 0
        while (steps++ < MAX_ATOM_SCAN_STEPS) {
            val atomHeader = ByteArray(8)
            if (readFullyOrEof(combined, atomHeader, 0, 8) < 8) return null
            var size = decodeBigEndianInt(atomHeader, 0).toLong() and 0xFFFFFFFFL
            val type = String(atomHeader, 4, 4, Charsets.ISO_8859_1)
            var headerBytes = 8L
            if (size == 1L) {
                val ext = ByteArray(8)
                if (readFullyOrEof(combined, ext, 0, 8) < 8) return null
                size = decodeBigEndianLong(ext, 0)
                headerBytes = 16L
            } else if (size == 0L) {
                return null
            }
            val bodySize = size - headerBytes
            if (bodySize < 0) return null
            if (type == "moov") {
                if (bodySize > MAX_TAG_HEADER_BYTES) return null
                val moovBytes = ByteArray(bodySize.toInt())
                if (readFullyOrEof(combined, moovBytes, 0, moovBytes.size) < moovBytes.size) return null
                return findMp4LyricsInContainer(moovBytes, 0, moovBytes.size)
            } else {
                if (!skipExactly(combined, bodySize)) return null
            }
        }
        return null
    }

    internal fun findMp4LyricsInContainer(buf: ByteArray, start: Int, end: Int): String? {
        var offset = start
        while (offset + 8 <= end) {
            val size = decodeBigEndianInt(buf, offset).toLong() and 0xFFFFFFFFL
            if (size < 8L || offset + size > end) break
            val typeBytes = buf.copyOfRange(offset + 4, offset + 8)
            val bodyStart = offset + 8
            val bodyEnd = (offset + size).toInt()
            when {
                // ©lyr = 0xA9, 'l', 'y', 'r'
                typeBytes[0] == 0xA9.toByte() && typeBytes[1] == 'l'.code.toByte() &&
                    typeBytes[2] == 'y'.code.toByte() && typeBytes[3] == 'r'.code.toByte() -> {
                    extractMp4DataAtomText(buf, bodyStart, bodyEnd)?.let { return it }
                }
                String(typeBytes, Charsets.ISO_8859_1) in setOf("udta", "ilst") -> {
                    findMp4LyricsInContainer(buf, bodyStart, bodyEnd)?.let { return it }
                }
                String(typeBytes, Charsets.ISO_8859_1) == "meta" -> {
                    // meta is a FullBox (4 bytes version+flags) before children
                    val metaChildrenStart = (bodyStart + 4).coerceAtMost(bodyEnd)
                    findMp4LyricsInContainer(buf, metaChildrenStart, bodyEnd)?.let { return it }
                }
            }
            offset = bodyEnd
        }
        return null
    }

    private fun extractMp4DataAtomText(buf: ByteArray, start: Int, end: Int): String? {
        var offset = start
        while (offset + 16 <= end) {
            val size = decodeBigEndianInt(buf, offset).toLong() and 0xFFFFFFFFL
            if (size < 16L || offset + size > end) break
            val type = String(buf, offset + 4, 4, Charsets.ISO_8859_1)
            if (type == "data") {
                val textStart = offset + 16
                val textLen = (offset + size).toInt() - textStart
                if (textLen > 0) {
                    return String(buf, textStart, textLen, Charsets.UTF_8).trim()
                }
            }
            offset += size.toInt()
        }
        return null
    }

    private fun readBoundedBytes(stream: InputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val read = stream.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    private fun readFullyOrEof(stream: InputStream, target: ByteArray, offset: Int, length: Int): Int {
        var total = 0
        while (total < length) {
            val read = stream.read(target, offset + total, length - total)
            if (read <= 0) break
            total += read
        }
        return total
    }

    private fun skipExactly(stream: InputStream, count: Long): Boolean {
        var remaining = count
        val discard = ByteArray(8192)
        while (remaining > 0) {
            val skipped = stream.skip(remaining)
            if (skipped > 0) {
                remaining -= skipped
            } else {
                val read = stream.read(discard, 0, minOf(discard.size.toLong(), remaining).toInt())
                if (read <= 0) return false
                remaining -= read
            }
        }
        return true
    }

    private fun findSubarray(haystack: ByteArray, haystackLen: Int, needle: ByteArray): Int? {
        if (needle.isEmpty() || needle.size > haystackLen) return null
        outer@ for (i in 0..(haystackLen - needle.size)) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return null
    }

    private fun decodeSynchsafeInt(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0x7F) shl 21) or
            ((b[off + 1].toInt() and 0x7F) shl 14) or
            ((b[off + 2].toInt() and 0x7F) shl 7) or
            (b[off + 3].toInt() and 0x7F)

    private fun decodeBigEndianInt(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 24) or
            ((b[off + 1].toInt() and 0xFF) shl 16) or
            ((b[off + 2].toInt() and 0xFF) shl 8) or
            (b[off + 3].toInt() and 0xFF)

    private fun decodeBigEndianLong(b: ByteArray, off: Int): Long =
        ((decodeBigEndianInt(b, off).toLong() and 0xFFFFFFFFL) shl 32) or
            (decodeBigEndianInt(b, off + 4).toLong() and 0xFFFFFFFFL)

    private fun decodeLittleEndianInt(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or
            ((b[off + 3].toInt() and 0xFF) shl 24)

    private class PrefixInputStream(
        private val prefix: ByteArray,
        private var prefixPos: Int,
        prefixLen: Int,
        private val delegate: InputStream,
    ) : InputStream() {
        private val prefixEnd = (prefixPos + prefixLen).coerceAtMost(prefix.size)

        override fun read(): Int {
            if (prefixPos < prefixEnd) return prefix[prefixPos++].toInt() and 0xFF
            return delegate.read()
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (prefixPos < prefixEnd) {
                val available = prefixEnd - prefixPos
                val toCopy = minOf(available, len)
                System.arraycopy(prefix, prefixPos, b, off, toCopy)
                prefixPos += toCopy
                return toCopy
            }
            return delegate.read(b, off, len)
        }
    }
}
