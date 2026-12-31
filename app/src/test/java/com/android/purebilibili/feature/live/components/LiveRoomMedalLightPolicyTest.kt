package com.android.purebilibili.feature.live.components

import com.android.purebilibili.data.model.response.LiveMessageMedal
import com.android.purebilibili.data.repository.LiveRoomMedalStatus
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LiveRoomMedalLightPolicyTest {

    private fun medalStatus(
        backgroundColor: Int = 0xFF7B8089.toInt(),
        rawEntries: Map<String, Int> = emptyMap(),
    ): LiveRoomMedalStatus {
        val raw = buildJsonObject {
            rawEntries.forEach { (key, value) -> put(key, JsonPrimitive(value)) }
        }
        return LiveRoomMedalStatus(
            hasRoomMedal = true,
            displayed = LiveMessageMedal(
                name = "果咩人",
                level = 2,
                backgroundColor = backgroundColor,
                textColor = 0xFFFFFFFF.toInt(),
                rawInfo = raw,
            ),
            roomMedalId = 100L,
            wearingMedalId = 100L,
        )
    }

    @Test
    fun `isLiveRoomMedalLit recognizes is_light and is_lighted flags`() {
        assertFalse(isLiveRoomMedalLit(null))
        assertFalse(isLiveRoomMedalLit(medalStatus(rawEntries = emptyMap())))
        assertFalse(isLiveRoomMedalLit(medalStatus(rawEntries = mapOf("is_light" to 0))))
        assertTrue(isLiveRoomMedalLit(medalStatus(rawEntries = mapOf("is_light" to 1))))
        assertTrue(isLiveRoomMedalLit(medalStatus(rawEntries = mapOf("is_lighted" to 1))))
    }

    @Test
    fun `shouldStopLiveMedalLightPolling stops when lit or badge color changes`() {
        val initialGray = medalStatus(
            backgroundColor = 0xFF7B8089.toInt(),
            rawEntries = mapOf("is_light" to 0),
        )
        val stillGray = medalStatus(
            backgroundColor = 0xFF7B8089.toInt(),
            rawEntries = mapOf("is_light" to 0),
        )
        val nowLitFlag = medalStatus(
            backgroundColor = 0xFF7B8089.toInt(),
            rawEntries = mapOf("is_light" to 1),
        )
        val nowColored = medalStatus(
            backgroundColor = 0xFF28B463.toInt(),
            rawEntries = emptyMap(),
        )

        assertFalse(shouldStopLiveMedalLightPolling(initialGray, stillGray))
        assertTrue(shouldStopLiveMedalLightPolling(initialGray, nowLitFlag))
        assertTrue(shouldStopLiveMedalLightPolling(initialGray, nowColored))
        assertEquals(listOf(1500L, 2500L), LIVE_MEDAL_LIGHT_REFRESH_DELAYS_MS.toList())
    }
}
