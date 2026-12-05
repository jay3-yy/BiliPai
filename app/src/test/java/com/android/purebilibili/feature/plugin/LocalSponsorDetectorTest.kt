package com.android.purebilibili.feature.plugin

import com.android.purebilibili.core.subtitle.SubtitleCue
import com.android.purebilibili.data.model.response.AiModelResult
import com.android.purebilibili.data.model.response.AiOutline
import com.android.purebilibili.data.model.response.AiSummaryData
import com.android.purebilibili.data.model.response.ReplyContent
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.data.model.response.SponsorActionType
import com.android.purebilibili.data.model.response.SponsorCategory
import com.android.purebilibili.data.model.response.SponsorSegment
import com.android.purebilibili.data.model.response.SponsorSegmentSource
import com.android.purebilibili.data.model.response.ViewPoint
import com.android.purebilibili.data.repository.SponsorBlockRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LocalSponsorDetectorTest {

    @Test
    fun detectFromViewPoints_classifiesSponsorIntroOutroAndIgnoresNormalChapters() {
        val segments = detectSponsorSegmentsFromViewPoints(
            viewPoints = listOf(
                ViewPoint(content = "开场动画", from = 0, to = 35),
                ViewPoint(content = "硬件拆解评测", from = 35, to = 180),
                ViewPoint(content = "本期恰饭时间", from = 180, to = 240),
                ViewPoint(content = "片尾鸣谢", from = 560, to = 600),
            ),
            videoDurationSeconds = 600f,
        )

        assertEquals(
            listOf(SponsorCategory.INTRO, SponsorCategory.SPONSOR, SponsorCategory.OUTRO),
            segments.map { it.category },
        )
        assertEquals(listOf(0f to 35f, 180f to 240f, 560f to 600f), segments.map { it.startTime to it.endTime })
        assertTrue(segments.all { it.source == SponsorSegmentSource.LOCAL_CHAPTER })
    }

    @Test
    fun detectFromAiSummary_extractsOutlineIntervals() {
        val summary = AiSummaryData(
            code = 0,
            modelResult = AiModelResult(
                resultType = 2,
                outline = listOf(
                    AiOutline(title = "开箱与外观", timestamp = 0L),
                    AiOutline(title = "感谢金主赞助介绍", timestamp = 120L),
                    AiOutline(title = "性能实测", timestamp = 175L),
                ),
            ),
        )

        val segments = detectSponsorSegmentsFromAiSummary(summary, videoDurationSeconds = 360f)

        assertEquals(1, segments.size)
        assertEquals(SponsorCategory.SPONSOR, segments.first().category)
        assertEquals(120f, segments.first().startTime)
        assertEquals(175f, segments.first().endTime)
    }

    @Test
    fun detectFromComments_parsesExplicitRangeAndKeepsMidVideoSingleTimestampAsPoi() {
        val rangeReply = ReplyItem(
            rpid = 101L,
            like = 120,
            content = ReplyContent(message = "02:10-03:05 恰饭广告，可跳过"),
        )
        val midJumpReply = ReplyItem(
            rpid = 102L,
            like = 80,
            content = ReplyContent(message = "空降 06:40"),
        )
        val introJumpReply = ReplyItem(
            rpid = 103L,
            like = 60,
            content = ReplyContent(message = "正片开始 00:48"),
        )

        val segments = detectSponsorSegmentsFromComments(
            replies = listOf(rangeReply, midJumpReply, introJumpReply),
            videoDurationSeconds = 600f,
        )

        val intro = segments.first { it.category == SponsorCategory.INTRO }
        assertEquals(0f, intro.startTime)
        assertEquals(48f, intro.endTime)

        val sponsor = segments.first { it.category == SponsorCategory.SPONSOR }
        assertEquals(130f, sponsor.startTime)
        assertEquals(185f, sponsor.endTime)

        // Mid-video single timestamp without start must never fabricate a [0, 400] skip.
        val poi = segments.first { it.startTimeMs == 400_000L }
        assertEquals(SponsorActionType.POI, poi.actionType)
        assertEquals(SponsorCategory.POI_HIGHLIGHT, poi.category)
    }

    @Test
    fun detectFromSubtitles_clustersSponsorOpenerUntilReturnToTopic() {
        val cues = listOf(
            SubtitleCue(startMs = 10_000L, endMs = 14_000L, content = "今天我们来看这个算法原理"),
            SubtitleCue(startMs = 60_000L, endMs = 65_000L, content = "本期视频由某品牌赞助播出"),
            SubtitleCue(startMs = 66_000L, endMs = 72_000L, content = "评论区置顶链接点击即可领券下单"),
            SubtitleCue(startMs = 95_000L, endMs = 98_000L, content = "好了言归正传我们继续分析"),
        )

        val segments = detectSponsorSegmentsFromSubtitles(cues, videoDurationSeconds = 300f)

        assertEquals(1, segments.size)
        assertEquals(SponsorCategory.SPONSOR, segments.first().category)
        assertEquals(60f, segments.first().startTime)
        assertEquals(95f, segments.first().endTime)
    }

    @Test
    fun shortSubtitleAdNeedsAPromotionCueAndAReturnToTheTopic() {
        val opening = SubtitleCue(startMs = 60_000L, endMs = 62_000L, content = "先说一下本期的品牌合作")
        val promotion = SubtitleCue(startMs = 62_100L, endMs = 64_000L, content = "优惠码在简介里")
        val returnToTopic = SubtitleCue(startMs = 65_000L, endMs = 67_000L, content = "现在回到本期主题")

        val ad = detectSponsorSegmentsFromSubtitles(
            listOf(opening, promotion, returnToTopic), videoDurationSeconds = 300f,
        ).single()
        assertEquals(SponsorCategory.SPONSOR, ad.category)
        assertEquals(60_000L, ad.startTimeMs)
        assertEquals(65_000L, ad.endTimeMs)
        assertTrue(detectSponsorSegmentsFromSubtitles(listOf(opening, returnToTopic), 300f).isEmpty())
        assertTrue(detectSponsorSegmentsFromSubtitles(listOf(opening, promotion), 300f).isEmpty())
    }

    @Test
    fun danmakuScanCoversTheMiddleWithinItsRequestBudget() {
        assertEquals(listOf(1), resolveLocalSponsorDanmakuIndices(0f))
        assertEquals((1..6).toList(), resolveLocalSponsorDanmakuIndices(2_160f))
        assertEquals(listOf(1, 2, 4, 7, 9, 12), resolveLocalSponsorDanmakuIndices(4_320f))
    }

    @Test
    fun pinnedCampaignAndNearbyProductMentionsCreateALocationWithoutSkipping() {
        val pinned = ReplyItem(
            rpid = 24L,
            content = ReplyContent(message = "https://b23.tv/cm-example 打开夸克 问问比赛数据"),
        )
        val danmakus = listOf(
            LocalDanmakuCue(timeMs = 85_000L, text = "夸克怎么用"),
            LocalDanmakuCue(timeMs = 216_828L, text = "有夸克植入"),
            LocalDanmakuCue(timeMs = 233_930L, text = "又看到夸克了"),
        )

        val detected = detectAllLocalInferredSegments(danmakus = danmakus, pinnedReply = pinned)
        val marker = detected.single()
        assertEquals(216_828L, marker.startTimeMs)
        assertEquals(SponsorActionType.POI, marker.actionType)
        assertEquals(SponsorCategory.SPONSOR, marker.category)
        assertTrue(detectAllLocalInferredSegments(danmakus = danmakus).isEmpty())
        assertTrue(detectAllLocalInferredSegments(danmakus = danmakus.dropLast(1), pinnedReply = pinned).isEmpty())
    }

    @Test
    fun detectFromDanmaku_crossValidatesAndBoostsConfidenceWithCommentHint() {
        val danmakus = listOf(
            LocalDanmakuCue(timeMs = 120_000L, text = "猝不及防开始恰饭"),
            LocalDanmakuCue(timeMs = 125_000L, text = "空降 02:45"),
            LocalDanmakuCue(timeMs = 128_000L, text = "指路 02:46"),
        )
        val subtitleCues = listOf(
            SubtitleCue(startMs = 119_000L, endMs = 124_000L, content = "本期视频由XX品牌赞助"),
            SubtitleCue(startMs = 125_000L, endMs = 132_000L, content = "评论区置顶链接享专属优惠"),
            SubtitleCue(startMs = 165_000L, endMs = 168_000L, content = "回到正题"),
        )

        val candidates = detectAllLocalInferredSegments(
            subtitleCues = subtitleCues,
            danmakus = danmakus,
            videoDurationSeconds = 400f,
        )
        val merged = resolvePlaybackSponsorSegments(emptyList(), candidates, SponsorBlockConfig())

        assertEquals(1, merged.size)
        assertEquals(SponsorCategory.SPONSOR, merged.first().category)
        assertTrue(merged.first().confidence >= 0.85f)
        assertTrue(merged.first().note.contains("印证"))
    }

    @Test
    fun resolvePlaybackSponsorSegments_preservesDistinctNonOverlappingLocalSegments() {
        val firstAd = SponsorSegment(
            segment = listOf(60f, 90f),
            UUID = "local_1",
            category = SponsorCategory.SPONSOR,
            source = SponsorSegmentSource.LOCAL_MANUAL,
        )
        val secondAd = SponsorSegment(
            segment = listOf(240f, 280f),
            UUID = "local_2",
            category = SponsorCategory.SPONSOR,
            source = SponsorSegmentSource.LOCAL_COMMENT,
        )

        val merged = resolvePlaybackSponsorSegments(
            remoteSegments = emptyList(),
            localSegments = listOf(firstAd, secondAd),
            config = SponsorBlockConfig(),
        )

        assertEquals(listOf("local_1", "local_2"), merged.map { it.UUID })
    }

    @Test
    fun chaptersAreScopedToTheirPartAndCanBeCleared() {
        val partOne = LocalSponsorVideoContext(
            bvid = "BV_chapter_parts",
            cid = 11L,
            viewPoints = listOf(ViewPoint(content = "恰饭环节", from = 0, to = 60)),
        )
        val partTwo = LocalSponsorVideoContext(bvid = partOne.bvid, cid = 22L)
        LocalSponsorVideoContextCache.publish(partOne)
        LocalSponsorVideoContextCache.publish(partTwo)
        assertEquals(partOne.viewPoints, LocalSponsorVideoContextCache.get(partOne.bvid, partOne.cid)?.viewPoints)
        assertNull(LocalSponsorVideoContextCache.get(partTwo.bvid, partTwo.cid)?.viewPoints)

        LocalSponsorVideoContextCache.publish(partOne.copy(viewPoints = emptyList()))
        LocalSponsorVideoContextCache.publish(partOne.copy(viewPoints = null))
        assertEquals(emptyList<ViewPoint>(), LocalSponsorVideoContextCache.get(partOne.bvid, partOne.cid)?.viewPoints)
    }

    @Test
    fun anIneligibleHigherPrioritySegmentCannotHideAnEligibleOverlap() {
        val sponsor = SponsorSegment(
            segment = listOf(5f, 25f),
            UUID = "sponsor",
            category = SponsorCategory.SPONSOR,
            source = SponsorSegmentSource.LOCAL_CHAPTER,
        )
        val disabledIntro = sponsor.copy(
            category = SponsorCategory.INTRO,
            source = SponsorSegmentSource.LOCAL_UP_RULE,
            UUID = "intro",
        )
        val shortManual = sponsor.copy(
            segment = listOf(10f, 15f),
            source = SponsorSegmentSource.LOCAL_MANUAL,
            UUID = "short",
        )

        val merged = resolvePlaybackSponsorSegments(
            remoteSegments = emptyList(),
            localSegments = listOf(disabledIntro, shortManual, sponsor),
            config = SponsorBlockConfig(skipIntro = false, minimumSegmentDurationSeconds = 8f).normalized(),
        )

        assertEquals(listOf(sponsor), merged)
    }

    @Test
    fun upRulesAndLibraryMerge_respectDurationAndDeduplicate() {
        val rule = LocalSponsorUpRule(upMid = 42L, upName = "测试UP", skipIntroSeconds = 15f, skipOutroSeconds = 20f)
        val segments = resolveUpRuleSegments(rule, bvid = "BV1xx", cid = 1L, videoDurationSeconds = 180f)
        assertEquals(2, segments.size)
        assertEquals(0f to 15f, segments[0].startTime to segments[0].endTime)
        assertEquals(160f to 180f, segments[1].startTime to segments[1].endTime)

        val existing = LocalSponsorLibrary(
            segments = listOf(
                LocalSponsorSegmentRecord(
                    id = "s1",
                    bvid = "BV1",
                    cid = 10L,
                    startMs = 10_000L,
                    endMs = 20_000L,
                    category = SponsorCategory.SPONSOR,
                )
            ),
        )
        val imported = LocalSponsorLibrary(
            segments = listOf(
                LocalSponsorSegmentRecord(
                    id = "s1_dup",
                    bvid = "BV1",
                    cid = 10L,
                    startMs = 10_200L,
                    endMs = 20_100L,
                    category = SponsorCategory.SPONSOR,
                ),
                LocalSponsorSegmentRecord(
                    id = "s2",
                    bvid = "BV2",
                    cid = 20L,
                    startMs = 30_000L,
                    endMs = 45_000L,
                    category = SponsorCategory.INTRO,
                ),
            ),
            upRules = listOf(rule),
        )

        val (merged, addedCount) = mergeImportedLocalSponsorLibrary(existing, imported)
        assertEquals(2, addedCount)
        assertEquals(2, merged.segments.size)
        assertEquals(1, merged.upRules.size)
    }

    @Test
    fun configNormalization_defaultsToRemoteOnlyAndMigratesTheOldDefaultServer() {
        val defaultConfig = SponsorBlockConfig().normalized()
        assertEquals(SponsorBlockDataSourceMode.REMOTE_ONLY, defaultConfig.dataSourceMode)
        assertEquals(SponsorBlockRepository.DEFAULT_BASE_URL, defaultConfig.serverBaseUrl)

        val customServerConfig = SponsorBlockConfig(
            serverBaseUrl = "https://custom.example/api",
        ).normalized()
        assertEquals(SponsorBlockDataSourceMode.REMOTE_ONLY, customServerConfig.dataSourceMode)
        assertEquals("https://custom.example/api", customServerConfig.serverBaseUrl)

        val explicitlyLocalConfig = SponsorBlockConfig(
            serverBaseUrl = "https://bsbsb.top/api/",
            dataSourceModeRaw = SponsorBlockDataSourceMode.LOCAL_ONLY.name,
        ).normalized()
        assertEquals(SponsorBlockDataSourceMode.LOCAL_ONLY, explicitlyLocalConfig.dataSourceMode)
        assertEquals(SponsorBlockRepository.DEFAULT_BASE_URL, explicitlyLocalConfig.serverBaseUrl)
    }
}
