package com.android.purebilibili.feature.video.companion

import com.android.purebilibili.core.subtitle.SubtitleCue
import com.android.purebilibili.data.model.response.ReplyContent
import com.android.purebilibili.data.model.response.ReplyItem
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

        // 开启视频信息与字幕时，静态视频信息与字幕进入可缓存 system 前缀，动态播放位置与问题留在 user 消息
        val withContext = buildVideoFreeChatMessages(
            question = "刚才讲了什么？",
            history = emptyList(),
            snapshot = snapshot,
            attachVideoInfo = true,
            attachSubtitles = true,
            attachedFrame = null,
            customSystemPrompt = "回答控制在 100 字以内。",
        )
        val systemMsg = withContext.first().content
        assertTrue(systemMsg.contains("回答控制在 100 字以内。"))
        assertTrue(systemMsg.contains("深入理解 Kotlin 协程"))
        assertTrue(systemMsg.contains("[02:00] 取消信号会自动向子协程传播"))
        assertFalse(systemMsg.contains("当前播放位置"))
        val userMsg = withContext.last().content
        assertTrue(userMsg.contains("当前播放位置：02:05"))
        assertTrue(userMsg.contains("用户提问：刚才讲了什么？"))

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
        assertFalse(pureFree.first().content.contains("深入理解 Kotlin 协程"))
        assertFalse(pureFree.first().content.contains("取消信号"))
        assertFalse(pureFree.last().content.contains("深入理解 Kotlin 协程"))
        assertFalse(pureFree.last().content.contains("取消信号"))
    }

    @Test
    fun keepsVideoMetadataAndSubtitlesPrefixByteIdenticalAcrossTurns() {
        val cues = listOf(
            SubtitleCue(startMs = 10_000L, endMs = 15_000L, content = "今天我们聊结构化并发"),
            SubtitleCue(startMs = 120_000L, endMs = 126_000L, content = "取消信号会自动向子协程传播"),
        )
        val snapTurn1 = sampleSnapshot(cues).copy(positionMs = 125_000L)
        val snapTurn2 = sampleSnapshot(cues).copy(positionMs = 240_000L)
        val turn1Messages = buildVideoFreeChatMessages(
            question = "核心主题是什么？",
            history = emptyList(),
            snapshot = snapTurn1,
            attachVideoInfo = true,
            attachSubtitles = true,
        )
        val turn2Messages = buildVideoFreeChatMessages(
            question = "刚才那句再展开讲讲",
            history = listOf(
                VideoFreeChatTurn(
                    id = 1L,
                    question = "核心主题是什么？",
                    answer = "核心是结构化并发和取消传播。",
                    status = VideoFreeChatTurnStatus.COMPLETE,
                ),
            ),
            snapshot = snapTurn2,
            attachVideoInfo = true,
            attachSubtitles = true,
        )
        assertEquals(turn1Messages.first().content, turn2Messages.first().content)
        assertTrue(turn2Messages.last().content.contains("当前播放位置：04:00"))
        assertFalse(turn2Messages.last().content.contains("[02:00] 取消信号会自动向子协程传播"))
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

    @Test
    fun commentSummaryOnlySharesFilteredExcerptsForOneMessage() {
        val snapshot = sampleSnapshot()
        val comment = ReplyItem(
            mid = 99887766L,
            content = ReplyContent(message = "第一段  讲得好 @路人 https://example.org/path"),
        )
        val samples = companionCommentExcerpts(
            listOf(
                comment, comment,
                comment.copy(content = ReplyContent(message = "隐藏信息"), invisible = true),
                comment.copy(content = ReplyContent(message = "折叠内容"), aiBotFolded = true),
                comment.copy(content = ReplyContent(message = "仅楼中楼"), root = 32L),
                comment.copy(content = ReplyContent(message = "Cookie: abc123")),
            )
        )
        assertEquals(listOf("第一段 讲得好 [提及] [链接]"), samples)
        val insight = CompanionInsight(CompanionInsightKind.COMMENTS, snapshot.insightTarget(1), comments = samples)
        val first = buildVideoFreeChatMessages("有哪些观点", emptyList(), snapshot, false, false, insight = insight)
        assertTrue(first.last().content.contains(samples.single()))
        assertFalse(first.last().content.contains("99887766"))
        val next = buildVideoFreeChatMessages("继续", emptyList(), snapshot, false, false)
        assertEquals("继续", next.last().content)
    }

    @Test
    fun movingWindowMergesNearbyBurstsAndRejectsFlatOrSparseData() {
        val peaks = companionDanmakuPeaks(
            mapOf(8L to 3, 10L to 5, 24L to 4, 70L to 9, 80L to 1),
            coveredSeconds = 120,
        )
        assertEquals(listOf(DanmakuPeak(8, 8), DanmakuPeak(70, 9)), peaks)
        assertTrue(companionDanmakuPeaks((0L..99L).associateWith { 1 }, 100).isEmpty())
        assertTrue(companionDanmakuPeaks(mapOf(1L to 2), 600).isEmpty())
        assertEquals(listOf(DanmakuPeak(0, 3)), companionDanmakuPeaks(mapOf(0L to 3), 5))
    }

    @Test
    fun longVideosCoverBothEndsAndRetainFiveStrongestInTimeOrder() {
        val indices = companionSegmentIndices(41)
        assertEquals(12, indices.distinct().size)
        assertEquals(1, indices.first())
        assertEquals(41, indices.last())
        assertEquals(listOf(1, 2), companionSegmentIndices(2))
        val counts = (1..8).associate { it * 40L to (it + 4) }
        assertEquals(listOf(160L, 200L, 240L, 280L, 320L), companionDanmakuPeaks(counts, 360).map { it.startSec })
    }

    @Test
    fun peakAnalysisUsesOnlyNearbySubtitlesWhenEnabledAndDisclosesSampling() {
        val snapshot = sampleSnapshot(
            listOf(SubtitleCue(1_000L, 2_000L, "片头"), SubtitleCue(248_000L, 250_000L, "关键反转")),
        )
        val insight = CompanionInsight(
            CompanionInsightKind.PEAKS, snapshot.insightTarget(1), peaks = listOf(DanmakuPeak(250, 15)),
            loadedSegments = 1, totalSegments = 2,
        )
        fun content(attach: Boolean) = buildVideoFreeChatMessages(
            "分析高能时刻", emptyList(), snapshot, false, attach, insight = insight,
        ).last().content
        assertTrue(content(true).contains("关键反转"))
        assertFalse(content(true).contains("片头"))
        assertTrue(content(false).contains("1/2"))
        assertTrue(content(false).contains("04:10"))
        assertFalse(content(false).contains("关键反转"))
    }

    @Test
    fun targetChangesInvalidateSamplesButChangingPlaybackPositionDoesNot() {
        val snapshot = sampleSnapshot()
        val original = snapshot.insightTarget(7L)
        assertEquals(original, snapshot.copy(positionMs = 400_000L).insightTarget(7L))
        assertFalse(original == snapshot.copy(cid = 101L).insightTarget(7L))
        assertFalse(original == snapshot.copy(dataAccountScope = "another").insightTarget(7L))
        assertFalse(original == snapshot.insightTarget(8L))
        assertEquals(CompanionInsightKind.COMMENTS, requestedCompanionInsight("总结一下评论区的争议"))
        assertEquals(CompanionInsightKind.PEAKS, requestedCompanionInsight("弹幕最多的时刻在哪里"))
        assertEquals(null, requestedCompanionInsight("帮我起草一条评论"))
    }

    @Test
    fun comparisonKeepsSourcesAndDoesNotDoubleCountRepeatedOpinions() {
        val sample = comparisonSample(listOf("赞同", "赞同"), listOf("赞同", "反对"))
        assertEquals(listOf("热评 · 赞同", "最新 · 反对"), sample)
        assertEquals(CompanionInsightKind.COMPARE, requestedCompanionInsight("对照评论区双方观点"))
    }

    @Test
    fun memePreviewUsesTheSelectedThirtySecondsEvenIfPlaybackAdvances() {
        val snapshot = sampleSnapshot(listOf(
            SubtitleCue(20_000, 21_000, "较早内容"),
            SubtitleCue(89_000, 90_000, "相关台词"),
            SubtitleCue(110_000, 111_000, "后面台词"),
        ))
        val meme = CompanionInsight(
            CompanionInsightKind.MEMES, snapshot.insightTarget(1), anchorMs = 100_000L,
            sayings = listOf("5 次 · 前方高能"),
        )
        val message = buildVideoFreeChatMessages("弹幕在刷什么梗", emptyList(), snapshot, false, true, insight = meme).last()
        assertTrue(message.content.contains("前方高能"))
        assertTrue(message.content.contains("相关台词"))
        assertFalse(message.content.contains("较早内容"))
        assertFalse(message.content.contains("后面台词"))
        assertEquals(CompanionInsightKind.MEMES, requestedCompanionInsight("弹幕在刷什么梗"))
    }

    @Test
    fun protectedQuestionExcludesHistoryDescriptionsFutureCuesAndCommunityText() {
        val snapshot = sampleSnapshot(listOf(
            SubtitleCue(20_000, 21_000, "已经看过"),
            SubtitleCue(124_000, 126_000, "尚未播完"),
            SubtitleCue(150_000, 151_000, "未来台词"),
        ))
        val history = listOf(VideoFreeChatTurn(1, "旧问题", "旧答案", status = VideoFreeChatTurnStatus.COMPLETE))
        val raw = CompanionInsight(CompanionInsightKind.COMMENTS, snapshot.insightTarget(1), comments = listOf("结局"))
        val messages = buildVideoFreeChatMessages("讲了什么", history, snapshot, true, true, insight = raw, spoilerSafe = true)
        assertEquals(2, messages.size)
        val text = messages.last().content
        assertTrue("已经看过" in text)
        for (hidden in listOf("尚未播完", "未来台词", "结局", snapshot.videoDescription, snapshot.videoTitle)) {
            assertFalse(hidden in text)
        }
    }

    @Test
    fun rewindingInvalidatesProtectedPeaks() {
        val snapshot = sampleSnapshot()
        val peak = CompanionInsight(
            CompanionInsightKind.PEAKS, snapshot.insightTarget(2), peaks = listOf(DanmakuPeak(100, 23)),
            anchorMs = 120_000L, loadedSegments = 1, totalSegments = 1,
        )
        fun message(position: Long) = buildVideoFreeChatMessages(
            "分析", emptyList(), snapshot.copy(positionMs = position), false, false, insight = peak, spoilerSafe = true,
        ).last().content
        assertTrue("23 条" in message(125_000))
        assertFalse("23 条" in message(90_000))
    }

    @Test
    fun spoilerSafeTimestampExtractionKeepsOnlyWatchedTimestamps() {
        val watchedSec = 120L
        val extracted = extractTimestampSecondsFromText("前面 00:45 和 02:00 提到过，后面 02:03 和 03:30 还有反转。", maxDurationSec = watchedSec)
            .filter { it <= watchedSec }
        assertEquals(listOf(45L, 120L), extracted)
    }
}
