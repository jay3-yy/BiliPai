package com.android.purebilibili.feature.audio.local

import com.android.purebilibili.feature.audio.lyrics.LyricSource
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LocalAudioTagReaderTest {

    @Test
    fun `decodeLrcBytes supports UTF-8 BOM and GB18030 Chinese lrc files`() {
        val sample = "[00:12.50]故事的小黄花\n[00:16.00]从出生那年就飘着"
        val utf8Bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + sample.toByteArray(Charsets.UTF_8)
        assertEquals(sample, LocalAudioTagReader.decodeLrcBytes(utf8Bom))

        val gbBytes = sample.toByteArray(Charset.forName("GB18030"))
        assertEquals(sample, LocalAudioTagReader.decodeLrcBytes(gbBytes))

        val doc = LocalAudioTagReader.parseLocalLyricsText(LocalAudioTagReader.decodeLrcBytes(gbBytes))
        assertNotNull(doc)
        assertEquals(LyricSource.LOCAL, doc.source)
        assertEquals(2, doc.lines.size)
        assertEquals(12_500L, doc.lines[0].startTimeMs)
        assertEquals("故事的小黄花", doc.lines[0].text)
    }

    @Test
    fun `extractEmbeddedLyricsFromStream reads ID3v2_4 UTF-8 USLT frame`() {
        val lyricText = "[00:05.00]First line\n[00:10.00]Second line"
        val frameBody = ByteArrayOutputStream().apply {
            write(3) // UTF-8 encoding
            write("eng".toByteArray(Charsets.ISO_8859_1))
            write(0) // empty description terminator
            write(lyricText.toByteArray(Charsets.UTF_8))
        }.toByteArray()

        val tagPayload = ByteArrayOutputStream().apply {
            write("USLT".toByteArray(Charsets.ISO_8859_1))
            write(encodeSynchsafeInt(frameBody.size))
            write(byteArrayOf(0, 0)) // flags
            write(frameBody)
        }.toByteArray()

        val mp3Bytes = ByteArrayOutputStream().apply {
            write("ID3".toByteArray(Charsets.ISO_8859_1))
            write(4) // v2.4
            write(0)
            write(0) // flags
            write(encodeSynchsafeInt(tagPayload.size))
            write(tagPayload)
        }.toByteArray()

        val extracted = LocalAudioTagReader.extractEmbeddedLyricsFromStream(ByteArrayInputStream(mp3Bytes))
        assertEquals(lyricText, extracted)
    }

    @Test
    fun `extractEmbeddedLyricsFromStream reads FLAC Vorbis Comment LYRICS block`() {
        val lyricText = "[00:01.00]FLAC lossless lyric"
        val entry = "LYRICS=$lyricText".toByteArray(Charsets.UTF_8)
        val vendor = "BiliPaiTest".toByteArray(Charsets.UTF_8)
        val commentPayload = ByteArrayOutputStream().apply {
            write(encodeLittleEndianInt(vendor.size))
            write(vendor)
            write(encodeLittleEndianInt(1)) // 1 comment
            write(encodeLittleEndianInt(entry.size))
            write(entry)
        }.toByteArray()

        val flacBytes = ByteArrayOutputStream().apply {
            write("fLaC".toByteArray(Charsets.ISO_8859_1))
            // Last metadata block (0x80) | VORBIS_COMMENT (4)
            write(0x84)
            write((commentPayload.size ushr 16) and 0xFF)
            write((commentPayload.size ushr 8) and 0xFF)
            write(commentPayload.size and 0xFF)
            write(commentPayload)
        }.toByteArray()

        val extracted = LocalAudioTagReader.extractEmbeddedLyricsFromStream(ByteArrayInputStream(flacBytes))
        assertEquals(lyricText, extracted)
    }

    @Test
    fun `extractEmbeddedLyricsFromStream reads MP4 M4A copyright-lyr atom`() {
        val lyricText = "[00:03.20]M4A embedded lyric"
        val textBytes = lyricText.toByteArray(Charsets.UTF_8)
        val dataAtom = wrapMp4Atom("data", ByteArray(8) + textBytes)
        val lyrAtom = wrapMp4AtomRaw(byteArrayOf(0xA9.toByte(), 'l'.code.toByte(), 'y'.code.toByte(), 'r'.code.toByte()), dataAtom)
        val ilstAtom = wrapMp4Atom("ilst", lyrAtom)
        val metaAtom = wrapMp4Atom("meta", ByteArray(4) + ilstAtom) // FullBox 4-byte header
        val udtaAtom = wrapMp4Atom("udta", metaAtom)
        val moovAtom = wrapMp4Atom("moov", udtaAtom)
        val ftypAtom = wrapMp4Atom("ftyp", "M4A ".toByteArray(Charsets.ISO_8859_1) + ByteArray(4))

        val m4aBytes = ftypAtom + moovAtom
        val extracted = LocalAudioTagReader.extractEmbeddedLyricsFromStream(ByteArrayInputStream(m4aBytes))
        assertEquals(lyricText, extracted)
    }

    @Test
    fun `extractEmbeddedLyricsFromStream returns null safely on truncated or unknown input`() {
        assertNull(LocalAudioTagReader.extractEmbeddedLyricsFromStream(ByteArrayInputStream(byteArrayOf())))
        assertNull(LocalAudioTagReader.extractEmbeddedLyricsFromStream(ByteArrayInputStream("NOTAUDIO12345".toByteArray())))
        assertNull(LocalAudioTagReader.extractEmbeddedLyricsFromStream(ByteArrayInputStream("ID3\u0004\u0000\u0000\u0000\u0000\u0000\u007F".toByteArray())))
        val unsyncedDoc = LocalAudioTagReader.parseLocalLyricsText("Plain line one\nPlain line two")
        assertNotNull(unsyncedDoc)
        assertTrue(unsyncedDoc.lines.size == 2)
    }

    private fun encodeSynchsafeInt(value: Int): ByteArray = byteArrayOf(
        ((value ushr 21) and 0x7F).toByte(),
        ((value ushr 14) and 0x7F).toByte(),
        ((value ushr 7) and 0x7F).toByte(),
        (value and 0x7F).toByte(),
    )

    private fun encodeLittleEndianInt(value: Int): ByteArray = byteArrayOf(
        (value and 0xFF).toByte(),
        ((value ushr 8) and 0xFF).toByte(),
        ((value ushr 16) and 0xFF).toByte(),
        ((value ushr 24) and 0xFF).toByte(),
    )

    private fun encodeBigEndianInt(value: Int): ByteArray = byteArrayOf(
        ((value ushr 24) and 0xFF).toByte(),
        ((value ushr 16) and 0xFF).toByte(),
        ((value ushr 8) and 0xFF).toByte(),
        (value and 0xFF).toByte(),
    )

    private fun wrapMp4Atom(type: String, body: ByteArray): ByteArray =
        wrapMp4AtomRaw(type.toByteArray(Charsets.ISO_8859_1), body)

    private fun wrapMp4AtomRaw(typeBytes: ByteArray, body: ByteArray): ByteArray =
        encodeBigEndianInt(8 + body.size) + typeBytes + body
}
