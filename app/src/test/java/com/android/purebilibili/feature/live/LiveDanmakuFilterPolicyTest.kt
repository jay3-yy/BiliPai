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
    fun `resolved room emote resources do not make ordinary or mixed text image only`() {
        val hot = com.android.purebilibili.data.model.response.LiveMessageEmote("https://example.com/hot.png")
        val filter = LiveDanmakuFilterPolicy(blockImageOnlyDanmaku = true)

        // 房间表情解析后，普通文字没有资源，不应被表情屏蔽误杀。
        assertFalse(filter.blocks(item(text = "普通文字", inlineEmotes = emptyMap())))

        // 混合内容解析出资源后仍保留真实文字，不能按纯表情处理。
        assertFalse(filter.blocks(item(text = "热[热]", inlineEmotes = mapOf("[热]" to hot))))

        // 房间全局表情解析后的纯表情应被正确屏蔽。
        assertTrue(filter.blocks(item(text = "[热]", inlineEmotes = mapOf("[热]" to hot))))
    }

    @Test
    fun `resolver output feeding the filter keeps fullscreen ordinary danmaku visible`() {
        // 对应 emitLiveChatItem 的顺序：先 resolve，再 blocks。全屏与聊天共用同一条 resolved 流。
        val packages = listOf(
            com.android.purebilibili.data.repository.LiveEmoticonPackage(
                id = 1,
                name = "test",
                items = listOf(
                    com.android.purebilibili.data.repository.LiveEmoticonItem(
                        emoji = "[热]",
                        url = "https://example.com/hot.png",
                        dmType = 0,
                        width = 128,
                        height = 128,
                    )
                )
            )
        )
        val resolver = LiveMessageEmoteResolver(packages)
        val filter = LiveDanmakuFilterPolicy(blockImageOnlyDanmaku = true)

        val ordinary = resolver.resolve(item(text = "普通弹幕"))
        assertFalse(filter.blocks(ordinary))

        val imageOnly = resolver.resolve(item(text = "[热]"))
        assertTrue(filter.blocks(imageOnly))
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
