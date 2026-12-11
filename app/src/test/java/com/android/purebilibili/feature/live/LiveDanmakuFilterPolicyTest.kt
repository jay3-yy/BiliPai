package com.android.purebilibili.feature.live

import com.android.purebilibili.data.repository.LiveShieldInfo
import com.android.purebilibili.data.repository.LiveShieldKeyword
import com.android.purebilibili.data.repository.LiveShieldUser
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LiveDanmakuFilterPolicyTest {
    @Test
    fun `keyword and user rules independently block matching messages`() {
        val filter = LiveDanmakuFilterPolicy(
            LiveShieldInfo(
                keywords = listOf(LiveShieldKeyword(keyword = "广告")),
                users = listOf(LiveShieldUser(uid = 42))
            )
        )
        assertTrue(filter.blocks(LiveDanmakuItem(text = "广告链接", uid = 1)))
        assertTrue(filter.blocks(LiveDanmakuItem(text = "正常内容", uid = 42)))
        assertFalse(filter.blocks(LiveDanmakuItem(text = "正常内容", uid = 43)))
    }

    @Test
    fun `blank keywords and invalid user IDs cannot block every anonymous message`() {
        val filter = LiveDanmakuFilterPolicy(
            LiveShieldInfo(
                keywords = listOf(LiveShieldKeyword(keyword = ""), LiveShieldKeyword(keyword = " ")),
                users = listOf(LiveShieldUser(uid = 0), LiveShieldUser(uid = -1))
            )
        )
        assertFalse(filter.blocks(LiveDanmakuItem(text = "正常内容", uid = 0)))
        assertFalse(filter.blocks(LiveDanmakuItem(text = "正常内容", uid = -1)))
    }

    @Test
    fun `removing rules allows later matching messages without assuming a missing user level`() {
        val old = LiveDanmakuFilterPolicy(LiveShieldInfo(keywords = listOf(LiveShieldKeyword(keyword = "广告"))))
        val item = LiveDanmakuItem(text = "广告", uid = 42)
        assertTrue(old.blocks(item))
        val refreshed = LiveDanmakuFilterPolicy(LiveShieldInfo(level = 99, medal = 99, verify = 1, rank = 1, phone = 1))
        assertFalse(refreshed.blocks(item))
    }

    @Test
    fun `level filter applies a strict threshold and can be disabled`() {
        val filter = LiveDanmakuFilterPolicy(LiveShieldInfo(level = 60))
        val item = LiveDanmakuItem(text = "弹幕", userLevel = 59)
        assertTrue(filter.blocks(item))
        assertTrue(filter.blocks(item.copy(userLevel = 0)))
        assertFalse(filter.blocks(item.copy(userLevel = 60)))
        assertFalse(filter.blocks(item.copy(userLevel = null)))
        assertFalse(LiveDanmakuFilterPolicy().blocks(item.copy(userLevel = 0)))
    }

    @Test
    fun `own danmaku system messages and super chats bypass the filter`() {
        val filter = LiveDanmakuFilterPolicy(LiveShieldInfo(level = 60))
        val item = LiveDanmakuItem(text = "弹幕", userLevel = 0)
        assertFalse(filter.blocks(item.copy(isSelf = true)))
        assertFalse(filter.blocks(item.copy(isSystem = true)))
        assertFalse(filter.blocks(item.copy(isSuperChat = true)))
    }
}
