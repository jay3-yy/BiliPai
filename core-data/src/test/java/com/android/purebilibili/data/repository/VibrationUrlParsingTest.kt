package com.android.purebilibili.data.repository

import com.android.purebilibili.data.model.response.PlayUrlData
import com.android.purebilibili.data.model.response.PlayerInfoData
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class VibrationUrlParsingTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun playUrlDataDecodesOptionalShakeVibrationFileUrl() {
        val raw = """
            {
              "quality": 80,
              "format": "dash",
              "timelength": 60000,
              "event": {
                "shake": {
                  "file": " https://cdn.example.com/track/demo.he "
                }
              }
            }
        """.trimIndent()
        val parsed = json.decodeFromString<PlayUrlData>(raw)
        assertEquals("https://cdn.example.com/track/demo.he", parsed.vibrationFileUrl)
        assertNull(json.decodeFromString<PlayUrlData>("""{"quality":80}""").vibrationFileUrl)
        assertNull(json.decodeFromString<PlayUrlData>("""{"event":{"shake":{"file":"   "}}}""").vibrationFileUrl)
    }

    @Test
    fun playerInfoDataDecodesOptionalVibrateUrl() {
        val raw = """{"cid":101,"vibrate_url":"https://cdn.example.com/track/v2.ahap"}"""
        val parsed = json.decodeFromString<PlayerInfoData>(raw)
        assertEquals("https://cdn.example.com/track/v2.ahap", parsed.vibrationFileUrl)
        assertNull(json.decodeFromString<PlayerInfoData>("""{"cid":101}""").vibrationFileUrl)
        assertNull(json.decodeFromString<PlayerInfoData>("""{"cid":101,"vibrate_url":""}""").vibrationFileUrl)
    }
}
