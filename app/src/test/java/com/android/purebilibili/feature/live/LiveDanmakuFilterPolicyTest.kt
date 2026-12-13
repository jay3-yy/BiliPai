package com.android.purebilibili.feature.live

import com.android.purebilibili.data.repository.LiveShieldInfo
import com.android.purebilibili.data.repository.LiveShieldKeyword
import com.android.purebilibili.data.repository.LiveShieldUser
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LiveDanmakuFilterPolicyTest {
    private fun item(
        uid: Long = 1L,
        text: String = "正常内容",
        userLevel: Int = 0,
        userLevelKnown: Boolean = false,
        userRank: Int = 0,
        userRankKnown: Boolean = false,
        inlineEmotes: Map<String, com.android.purebilibili.data.model.response.LiveMessageEmote> = emptyMap(),
        emoticon: com.android.purebilibili.data.model.response.LiveMessageEmote? = null,
    ) = LiveDanmakuItem(
        text = text,
        uid = uid,
        inlineEmotes = inlineEmotes,
        emoticon = emoticon,
        userLevel = userLevel,
        userLevelKnown = userLevelKnown,
        userRank = userRank,
        userRankKnown = userRankKnown,
    )

    @Test
    fun `image only danmaku blocks only when the switch is enabled`() {
        val item = item(text = "[热]", inlineEmotes = mapOf(
            "[热]" to com.android.purebilibili.data.model.response.LiveMessageEmote("https://example.com/hot.png")
        ))
        val disabled = LiveDanmakuFilterPolicy()
        assertFalse(disabled.blocks(item))

        val enabled = LiveDanmakuFilterPolicy(blockImageOnlyDanmaku = true)
        assertTrue(enabled.blocks(item.copy(text = "[热][热]")))
        assertTrue(enabled.blocks(item.copy(text = " [热] ")))
        assertFalse(enabled.blocks(item.copy(text = "看一下[热]")))
        assertFalse(enabled.blocks(item.copy(text = "赛事", inlineEmotes = emptyMap())))
        assertTrue(enabled.blocks(item.copy(text = "", emoticon = com.android.purebilibili.data.model.response.LiveMessageEmote("https://example.com/e.png"))))
    }

    @Test
    fun `mixed text and emoticons remain visible but unknown square tokens do not block`() {
        val resources = mapOf(
            "[热]" to com.android.purebilibili.data.model.response.LiveMessageEmote("https://example.com/hot.png")
        )
        val filter = LiveDanmakuFilterPolicy(blockImageOnlyDanmaku = true)
        assertFalse(filter.blocks(item(text = "热[热]", inlineEmotes = resources)))
        assertFalse(filter.blocks(item(text = "[未知]", inlineEmotes = resources)))
    }

    @Test
    fun `keyword and user rules independently block matching messages`() {
        val filter = LiveDanmakuFilterPolicy(
            LiveShieldInfo(
                keywords = listOf(LiveShieldKeyword(keyword = "广告")),
                users = listOf(LiveShieldUser(uid = 42))
            )
        )
        assertTrue(filter.blocks(item(text = "广告链接")))
        assertTrue(filter.blocks(item(uid = 42)))
        assertFalse(filter.blocks(item(uid = 43)))
    }

    @Test
    fun `blank keywords and invalid user IDs cannot block every anonymous message`() {
        val filter = LiveDanmakuFilterPolicy(
            LiveShieldInfo(
                keywords = listOf(LiveShieldKeyword(keyword = ""), LiveShieldKeyword(keyword = " ")),
                users = listOf(LiveShieldUser(uid = 0), LiveShieldUser(uid = -1))
            )
        )
        assertFalse(filter.blocks(item(uid = 0)))
        assertFalse(filter.blocks(item(uid = -1)))
    }

    @Test
    fun `level and rank rules only apply to known user metadata`() {
        val filter = LiveDanmakuFilterPolicy(LiveShieldInfo(level = 20, rank = 1))
        assertTrue(filter.blocks(item(userLevel = 10, userLevelKnown = true)))
        assertTrue(filter.blocks(item(userLevel = 0, userLevelKnown = true)))
        assertFalse(filter.blocks(item(userLevel = 20, userLevelKnown = true)))
        assertFalse(filter.blocks(item(userLevel = 30, userLevelKnown = true)))
        assertFalse(filter.blocks(item(userLevel = 0, userLevelKnown = false)))
        assertTrue(filter.blocks(item(userRank = 0, userRankKnown = true)))
        assertTrue(filter.blocks(item(userRank = 5_000, userRankKnown = true)))
        assertFalse(filter.blocks(item(userRank = 10_000, userRankKnown = true)))
    }

    @Test
    fun `self and system messages bypass level rules`() {
        val filter = LiveDanmakuFilterPolicy(LiveShieldInfo(level = 20, rank = 1))
        assertFalse(filter.blocks(item(userLevel = 1, userLevelKnown = true).copy(isSelf = true)))
        assertFalse(filter.blocks(item(userLevel = 1, userLevelKnown = true).copy(isSystem = true)))
        assertFalse(filter.blocks(item(userLevel = 1, userLevelKnown = true).copy(isSuperChat = true)))
        assertFalse(filter.blocks(item(userLevel = 1, userLevelKnown = true).copy(isAdmin = true)))
        assertFalse(filter.blocks(item(userLevel = 1, userLevelKnown = true).copy(guardLevel = 3)))
    }

    @Test
    fun `removing rules allows later matching messages`() {
        val old = LiveDanmakuFilterPolicy(LiveShieldInfo(keywords = listOf(LiveShieldKeyword(keyword = "广告"))))
        assertTrue(old.blocks(item(uid = 42, text = "广告")))
        val refreshed = LiveDanmakuFilterPolicy(LiveShieldInfo(level = 99, medal = 99, verify = 1, rank = 1, phone = 1))
        assertFalse(refreshed.blocks(item(uid = 42, text = "广告")))
    }
}
