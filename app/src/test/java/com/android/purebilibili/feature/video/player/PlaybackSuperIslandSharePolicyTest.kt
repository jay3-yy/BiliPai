package com.android.purebilibili.feature.video.player

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaybackSuperIslandSharePolicyTest {

    @Test
    fun deviceDetectionMatchesXiaomiEcosystemCaseInsensitively() {
        assertTrue(isXiaomiHyperIslandDevice(manufacturer = "Xiaomi", brand = "Xiaomi"))
        assertTrue(isXiaomiHyperIslandDevice(manufacturer = "Xiaomi", brand = "Redmi"))
        assertTrue(isXiaomiHyperIslandDevice(manufacturer = "Xiaomi", brand = "POCO"))
        assertFalse(isXiaomiHyperIslandDevice(manufacturer = "OPPO", brand = "OnePlus"))
        assertFalse(isXiaomiHyperIslandDevice(manufacturer = "vivo", brand = "iQOO"))
        assertFalse(isXiaomiHyperIslandDevice(manufacturer = "HONOR", brand = "HONOR"))
        assertFalse(isXiaomiHyperIslandDevice(manufacturer = null, brand = null))
    }

    @Test
    fun videoPlaybackBuildsMiuiFocusMediaJsonWithCanonicalBilibiliUrl() {
        val rawJson = resolvePlaybackSuperIslandMediaParamJson(
            isLiveMode = false,
            bvid = "BV1xx411c7mD",
            roomId = 0L,
            title = "测试视频标题",
            owner = "测试UP主",
            manufacturer = "Xiaomi",
            brand = "Redmi",
        )

        assertNotNull(rawJson)
        val root = Json.parseToJsonElement(rawJson).jsonObject
        val shareData = root["param_v2"]!!
            .jsonObject["param_island"]!!
            .jsonObject["shareData"]!!
            .jsonObject

        assertEquals("测试视频标题", shareData["title"]?.jsonPrimitive?.content)
        assertEquals("UP主：测试UP主", shareData["content"]?.jsonPrimitive?.content)
        assertEquals(
            "https://www.bilibili.com/video/BV1xx411c7mD",
            shareData["shareContent"]?.jsonPrimitive?.content,
        )
    }

    @Test
    fun livePlaybackBuildsLiveRoomShareUrl() {
        val rawJson = resolvePlaybackSuperIslandMediaParamJson(
            isLiveMode = true,
            bvid = null,
            roomId = 21452505L,
            title = "晚间杂谈直播",
            owner = "某主播",
            manufacturer = "Xiaomi",
            brand = "Xiaomi",
        )

        assertNotNull(rawJson)
        val shareData = Json.parseToJsonElement(rawJson)
            .jsonObject["param_v2"]!!
            .jsonObject["param_island"]!!
            .jsonObject["shareData"]!!
            .jsonObject

        assertEquals("晚间杂谈直播", shareData["title"]?.jsonPrimitive?.content)
        assertEquals("某主播", shareData["content"]?.jsonPrimitive?.content)
        assertEquals(
            "https://live.bilibili.com/21452505",
            shareData["shareContent"]?.jsonPrimitive?.content,
        )
    }

    @Test
    fun nonShareablePlaybackOrNonXiaomiDeviceReturnsNull() {
        assertNull(
            resolvePlaybackSuperIslandMediaParamJson(
                isLiveMode = false,
                bvid = "",
                roomId = 0L,
                title = "本地音频",
                owner = "未知",
                manufacturer = "Xiaomi",
                brand = "Xiaomi",
            )
        )
        assertNull(
            resolvePlaybackSuperIslandMediaParamJson(
                isLiveMode = true,
                bvid = null,
                roomId = 0L,
                title = "直播",
                owner = "主播",
                manufacturer = "Xiaomi",
                brand = "Xiaomi",
            )
        )
        assertNull(
            resolvePlaybackSuperIslandMediaParamJson(
                isLiveMode = false,
                bvid = "BV1xx411c7mD",
                roomId = 0L,
                title = "测试视频",
                owner = "UP主",
                manufacturer = "OPPO",
                brand = "OPPO",
            )
        )
    }

    @Test
    fun overlyLongMetadataIsBoundedWithinXiaomiFocusPayloadLimit() {
        val rawJson = resolvePlaybackSuperIslandMediaParamJson(
            isLiveMode = false,
            bvid = "BV1xx411c7mD",
            roomId = 0L,
            title = "超长标题".repeat(100),
            owner = "超长UP主名".repeat(100),
            manufacturer = "Xiaomi",
            brand = "Xiaomi",
        )

        assertNotNull(rawJson)
        assertTrue(rawJson.toByteArray(Charsets.UTF_8).size < 3072)
    }

    @Test
    fun mediaMetadataResolverUsesExtrasOrMediaIdOrFallback() {
        val resolvedFromExtras = resolveMediaMetadataSuperIslandShareData(
            bvidFromExtras = "BV1Q5411W7x1",
            mediaId = "BV1ignored:123",
            metadataTitle = "后台听视频曲目",
            metadataArtist = "音乐UP",
        )
        assertNotNull(resolvedFromExtras)
        assertEquals("后台听视频曲目", resolvedFromExtras.title)
        assertEquals("UP主：音乐UP", resolvedFromExtras.content)
        assertEquals("https://www.bilibili.com/video/BV1Q5411W7x1", resolvedFromExtras.shareContent)

        val resolvedFromMediaId = resolveMediaMetadataSuperIslandShareData(
            bvidFromExtras = null,
            mediaId = "BV1idFallback:456",
            metadataTitle = "从MediaId提取",
            metadataArtist = "某UP",
        )
        assertNotNull(resolvedFromMediaId)
        assertEquals("https://www.bilibili.com/video/BV1idFallback", resolvedFromMediaId.shareContent)

        val resolvedFromFallback = resolveMediaItemSuperIslandShareData(
            mediaItem = null,
            fallbackBvid = "BV1fallback",
            fallbackTitle = "兜底标题",
            fallbackOwner = "兜底UP",
        )
        assertNotNull(resolvedFromFallback)
        assertEquals("https://www.bilibili.com/video/BV1fallback", resolvedFromFallback.shareContent)
    }
}
