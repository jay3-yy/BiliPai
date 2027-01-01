package com.android.purebilibili.feature.video.danmaku

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DanmakuTypeFilterPolicyTest {

    @Test
    fun scrollDanmaku_hiddenWhenScrollFilterDisabled() {
        val settings = DanmakuTypeFilterSettings(
            allowScroll = false,
            allowTop = true,
            allowBottom = true,
            allowColorful = true,
            allowSpecial = true
        )

        assertFalse(
            shouldDisplayStandardDanmaku(
                danmakuType = 1,
                color = 0xFFFFFF,
                settings = settings
            )
        )
    }

    @Test
    fun topDanmaku_hiddenWhenTopFilterDisabled() {
        val settings = DanmakuTypeFilterSettings(
            allowScroll = true,
            allowTop = false,
            allowBottom = true,
            allowColorful = true,
            allowSpecial = true
        )

        assertFalse(
            shouldDisplayStandardDanmaku(
                danmakuType = 5,
                color = 0xFFFFFF,
                settings = settings
            )
        )
    }

    @Test
    fun bottomDanmaku_hiddenWhenBottomFilterDisabled() {
        val settings = DanmakuTypeFilterSettings(
            allowScroll = true,
            allowTop = true,
            allowBottom = false,
            allowColorful = true,
            allowSpecial = true
        )

        assertFalse(
            shouldDisplayStandardDanmaku(
                danmakuType = 4,
                color = 0xFFFFFF,
                settings = settings
            )
        )
    }

    @Test
    fun whiteDanmaku_visibleWhenColorFilterDisabled() {
        val settings = DanmakuTypeFilterSettings(
            allowScroll = true,
            allowTop = true,
            allowBottom = true,
            allowColorful = false,
            allowSpecial = true
        )

        assertTrue(
            shouldDisplayStandardDanmaku(
                danmakuType = 1,
                color = 0xFFFFFF,
                settings = settings
            )
        )
    }

    @Test
    fun colorfulDanmaku_hiddenWhenColorFilterDisabled() {
        val settings = DanmakuTypeFilterSettings(
            allowScroll = true,
            allowTop = true,
            allowBottom = true,
            allowColorful = false,
            allowSpecial = true
        )

        assertFalse(
            shouldDisplayStandardDanmaku(
                danmakuType = 1,
                color = 0x00FF00,
                settings = settings
            )
        )
    }

    @Test
    fun selfDanmaku_exemptFromColorAndTypeFiltersForLocalPreview() {
        val settings = DanmakuTypeFilterSettings(
            allowScroll = false,
            allowTop = false,
            allowBottom = false,
            allowColorful = false,
            allowSpecial = false
        )

        assertTrue(
            shouldDisplayStandardDanmaku(
                danmakuType = 1,
                color = 0xFE0302,
                settings = settings,
                isSelf = true,
            )
        )
        assertTrue(
            shouldDisplayStandardDanmaku(
                danmakuType = 5,
                color = 0xFFFFFF,
                settings = settings,
                isVipGradualColor = true,
                isSelf = true,
            )
        )
        assertFalse(
            shouldDisplayStandardDanmaku(
                danmakuType = 1,
                color = 0xFFFFFF,
                settings = settings,
                isVipGradualColor = true,
                isSelf = false,
            )
        )
    }

    @Test
    fun advancedDanmaku_hiddenWhenSpecialFilterDisabled() {
        val settings = DanmakuTypeFilterSettings(
            allowScroll = true,
            allowTop = true,
            allowBottom = true,
            allowColorful = true,
            allowSpecial = false
        )

        assertFalse(
            shouldDisplayAdvancedDanmaku(
                color = 0xFFFFFF,
                settings = settings
            )
        )
    }

    @Test
    fun mergeLocalSentDanmakuIntoWindow_preservesLocalSentAcrossRebuildsWithoutDuplication() {
        val serverEarly = com.android.purebilibili.danmaku.engine.DanmakuItem().apply {
            showAtTime = 1_000L
            text = "server-1"
            isSelf = false
        }
        val serverLate = com.android.purebilibili.danmaku.engine.DanmakuItem().apply {
            showAtTime = 3_000L
            text = "server-2"
            isSelf = false
        }
        val localSent = com.android.purebilibili.danmaku.engine.DanmakuItem().apply {
            showAtTime = 2_000L
            text = "『 hello 』"
            textColor = 0xFFFFFFFF.toInt()
            isSelf = true
        }

        val mergedOnce = mergeLocalSentDanmakuIntoWindow(
            baseList = listOf(serverEarly, serverLate),
            localSent = listOf(localSent),
        )
        assertEquals(listOf("server-1", "『 hello 』", "server-2"), mergedOnce.map { it.text })

        val mergedTwice = mergeLocalSentDanmakuIntoWindow(
            baseList = mergedOnce.map { it.copy() },
            localSent = listOf(localSent),
        )
        assertEquals(listOf("server-1", "『 hello 』", "server-2"), mergedTwice.map { it.text })

        val duplicateSameTimestamp = mergeLocalSentDanmakuIntoWindow(
            baseList = mergedOnce,
            localSent = listOf(localSent, localSent.copy()),
        )
        assertEquals(2, duplicateSameTimestamp.count { it.isSelf && it.text == "『 hello 』" })
    }
}
