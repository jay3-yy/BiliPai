package com.android.purebilibili.feature.video.companion

import com.android.purebilibili.core.subtitle.SubtitleCue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VideoFreeAiChatPolicyTest {

    private fun sampleSnapshot(cues: List<SubtitleCue> = emptyList()) = VideoCompanionPlaybackSnapshot(
        bvid = "BV1test",
        cid = 100L,
        pageIndex = 1,
        cidCount = 1,
        pageTitle = "P1",
        videoTitle = "深入理解 Kotlin 协程",
        videoDescription = "讲解挂起函数与结构化并发",
        positionMs = 125_000L,
        trackKey = "zh",
        trackLabel = "中文",
        cues = cues,
        hasAlternateSubtitleTracks = false,
        hasOfficialSummary = false,
        dataAccountScope = "guest",
        durationMs = 600_000L,
    )

    @Test
    fun extractsValidClickableTimestampsAndFiltersOutOfRangeOrInvalid() {
        val text = "核心结论见 02:05 和 09:58，另外 12:30 超出视频总时长，99:99 无效，重复 02:05 应去重。"
        val extracted = extractTimestampSecondsFromText(text, maxDurationSec = 600L)
        assertEquals(listOf(125L, 598L), extracted)
    }

    @Test
    fun buildsFreeFormMessagesRespectingContextCapsuleTogglesAndCustomPrompt() {
        val cues = listOf(
            SubtitleCue(startMs = 10_000L, endMs = 15_000L, content = "今天我们聊结构化并发"),
            SubtitleCue(startMs = 120_000L, endMs = 126_000L, content = "取消信号会自动向子协程传播"),
        )
        val snapshot = sampleSnapshot(cues)

        // 开启视频信息与字幕时均注入上下文与自定义提示词
        val withContext = buildVideoFreeChatMessages(
            question = "刚才讲了什么？",
            history = emptyList(),
            snapshot = snapshot,
            attachVideoInfo = true,
            attachSubtitles = true,
            attachedFrame = null,
            customSystemPrompt = "回答控制在 100 字以内。",
        )
        assertTrue(withContext.first().content.contains("回答控制在 100 字以内。"))
        val userMsg = withContext.last().content
        assertTrue(userMsg.contains("深入理解 Kotlin 协程"))
        assertTrue(userMsg.contains("[02:00] 取消信号会自动向子协程传播"))

        // 两个胶囊都关闭时，退化为纯自由提问，不附带视频或字幕
        val pureFree = buildVideoFreeChatMessages(
            question = "随便聊个冷知识",
            history = emptyList(),
            snapshot = snapshot,
            attachVideoInfo = false,
            attachSubtitles = false,
            attachedFrame = null,
            customSystemPrompt = "",
        )
        assertEquals("随便聊个冷知识", pureFree.last().content)
        assertFalse(pureFree.last().content.contains("深入理解 Kotlin 协程"))
        assertFalse(pureFree.last().content.contains("取消信号"))
    }

    @Test
    fun centersLongSubtitlesAroundCurrentPlaybackPosition() {
        val longCues = (0 until 200).map { i ->
            SubtitleCue(
                startMs = i * 5_000L,
                endMs = i * 5_000L + 4_000L,
                content = "第 $i 句测试字幕内容，用于验证超长字幕时优先保留当前播放进度附近的上下文。",
            )
        }
        val formatted = formatSubtitlesForFreeChat(longCues, positionMs = 500_000L, maxChars = 600)
        assertTrue(formatted.contains("当前播放位置附近的字幕节选"))
        assertTrue(formatted.contains("第 100 句"))
        assertTrue(formatted.length <= 650)
    }
}
