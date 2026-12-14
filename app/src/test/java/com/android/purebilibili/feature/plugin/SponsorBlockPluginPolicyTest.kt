package com.android.purebilibili.feature.plugin

import com.android.purebilibili.data.model.response.Page
import com.android.purebilibili.data.model.response.SponsorActionType
import com.android.purebilibili.data.model.response.SponsorBlockMarkerMode
import com.android.purebilibili.data.model.response.SponsorCategory
import com.android.purebilibili.data.model.response.SponsorSegment
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.data.model.response.resolveSponsorBlockMarkerMode
import com.android.purebilibili.data.repository.SponsorBlockOtherPart
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SponsorBlockPluginPolicyTest {

    @Test
    fun cidReplacementOnlyUsesUnambiguousOldPartsAndPrefersTheNewestCandidate() {
        val page = Page(cid = 500L, page = 1, duration = 100L)
        val info = ViewInfo(bvid = "BV1bY4y1v7Mb", cid = page.cid, pages = listOf(page))
        val candidates = findSponsorBlockCidReplacements(
            info, 100_999L, listOf(
                SponsorBlockOtherPart(200L, 99.5f),
                SponsorBlockOtherPart(300L, 100f),
                SponsorBlockOtherPart(300L, 101f),
                SponsorBlockOtherPart(400L, 100f),
                SponsorBlockOtherPart(400L, 100.5f),
                SponsorBlockOtherPart(450L, Float.NaN),
                SponsorBlockOtherPart(page.cid, 100f),
            ),
        )

        assertEquals(listOf("400", "200"), candidates.map { it.oldCid })
        assertEquals(listOf("500", "500"), candidates.map { it.newCid })
    }

    @Test
    fun cidReplacementSkipsMultiPartAndMismatchedOrIncompletePlayback() {
        val page = Page(cid = 500L, page = 1, duration = 100L)
        val info = ViewInfo(bvid = "BV1bY4y1v7Mb", cid = page.cid, pages = listOf(page))
        val old = listOf(SponsorBlockOtherPart(400L, 100f))

        assertTrue(findSponsorBlockCidReplacements(info, 101_000L, old).isEmpty())
        assertTrue(findSponsorBlockCidReplacements(info, 0L, old).isEmpty())
        assertTrue(findSponsorBlockCidReplacements(info.copy(cid = 501L), 100_000L, old).isEmpty())
        assertTrue(findSponsorBlockCidReplacements(info.copy(pages = emptyList()), 100_000L, old).isEmpty())
        val multiPart = info.copy(pages = listOf(page, page.copy(cid = 501L, page = 2)))
        assertTrue(findSponsorBlockCidReplacements(multiPart, 100_000L, old).isEmpty())
    }

    @Test
    fun sponsorBlockConfig_normalizationCreatesValidStableUserId() {
        val config = SponsorBlockConfig().normalized()

        assertNull(validateSponsorBlockUserId(config.userId))
        assertEquals(config.userId, config.normalized().userId)
    }

    @Test
    fun sponsorBlockConfig_normalizationPreservesImportedUserId() {
        val userId = "a".repeat(32)

        assertEquals(userId, SponsorBlockConfig(userId = userId).normalized().userId)
    }

    @Test
    fun normalizeSponsorSegments_discardsInvalidRangesAndSortsByStartTime() {
        val normalized = normalizeSponsorSegments(
            listOf(
                sponsorSegment(uuid = "c", startSeconds = 30f, endSeconds = 45f, category = SponsorCategory.SPONSOR),
                sponsorSegment(uuid = "bad", startSeconds = 18f, endSeconds = 18f, category = SponsorCategory.SPONSOR),
                sponsorSegment(uuid = "a", startSeconds = 5f, endSeconds = 10f, category = SponsorCategory.INTRO),
                sponsorSegment(uuid = "b", startSeconds = 12f, endSeconds = 20f, category = SponsorCategory.SELFPROMO)
            )
        )

        assertEquals(listOf("a", "b", "c"), normalized.map { it.UUID })
    }

    @Test
    fun normalizeSponsorSegments_preservesDisjointSegmentsOfTheSameCategory() {
        val normalized = normalizeSponsorSegments(
            listOf(
                sponsorSegment(
                    uuid = "later_intro",
                    startSeconds = 25f,
                    endSeconds = 32f,
                    category = SponsorCategory.INTRO,
                    votes = -2
                ),
                sponsorSegment(
                    uuid = "good_intro",
                    startSeconds = 6f,
                    endSeconds = 10f,
                    category = SponsorCategory.INTRO,
                    votes = 18
                ),
                sponsorSegment(
                    uuid = "sponsor",
                    startSeconds = 40f,
                    endSeconds = 55f,
                    category = SponsorCategory.SPONSOR,
                    votes = 4
                )
            )
        )

        assertEquals(listOf("good_intro", "later_intro", "sponsor"), normalized.map { it.UUID })
    }

    @Test
    fun normalizeSponsorSegments_prefersLockedSegmentForDuplicateRanges() {
        val normalized = normalizeSponsorSegments(
            listOf(
                sponsorSegment(
                    uuid = "popular_intro",
                    startSeconds = 5f,
                    endSeconds = 12f,
                    category = SponsorCategory.INTRO,
                    votes = 20,
                    locked = 0
                ),
                sponsorSegment(
                    uuid = "locked_intro",
                    startSeconds = 5f,
                    endSeconds = 12f,
                    category = SponsorCategory.INTRO,
                    votes = 5,
                    locked = 1
                )
            )
        )

        assertEquals(listOf("locked_intro"), normalized.map { it.UUID })
    }

    @Test
    fun resolveSponsorProgressMarkers_sponsorOnlyKeepsSponsorCategory() {
        val markers = resolveSponsorProgressMarkers(
            segments = listOf(
                sponsorSegment(uuid = "s", startSeconds = 10f, endSeconds = 20f, category = SponsorCategory.SPONSOR),
                sponsorSegment(uuid = "i", startSeconds = 30f, endSeconds = 40f, category = SponsorCategory.INTRO)
            ),
            markerMode = SponsorBlockMarkerMode.SPONSOR_ONLY
        )

        assertEquals(1, markers.size)
        assertTrue(markers.all { it.category == SponsorCategory.SPONSOR })
    }

    @Test
    fun resolveSponsorProgressMarkers_allSkippableIncludesSponsorAndIntro() {
        val markers = resolveSponsorProgressMarkers(
            segments = listOf(
                sponsorSegment(uuid = "s", startSeconds = 10f, endSeconds = 20f, category = SponsorCategory.SPONSOR),
                sponsorSegment(uuid = "i", startSeconds = 30f, endSeconds = 40f, category = SponsorCategory.INTRO)
            ),
            markerMode = SponsorBlockMarkerMode.ALL_SKIPPABLE
        )

        assertEquals(listOf(SponsorCategory.SPONSOR, SponsorCategory.INTRO), markers.map { it.category })
    }

    @Test
    fun resolveSponsorBlockMarkerMode_fallsBackToSponsorOnlyForUnknownValue() {
        assertEquals(
            SponsorBlockMarkerMode.SPONSOR_ONLY,
            resolveSponsorBlockMarkerMode(rawValue = "mystery")
        )
    }

    @Test
    fun sponsorBlockConfig_migratesLegacyManualModeToPerCategoryManualBehaviors() {
        val config = SponsorBlockConfig(autoSkip = false).normalized()

        assertTrue(config.categoryBehaviorRaw.isNotEmpty())
        assertEquals(
            SponsorBlockSegmentBehavior.MANUAL,
            config.behaviorFor(SponsorCategory.SPONSOR)
        )
    }

    @Test
    fun sponsorBlockConfig_disablesLegacyDisabledCategoriesAndOmitsThemFromRequests() {
        val config = SponsorBlockConfig(skipIntro = false).normalized()

        assertEquals(
            SponsorBlockSegmentBehavior.DISABLED,
            config.behaviorFor(SponsorCategory.INTRO)
        )
        assertTrue(SponsorCategory.INTRO !in config.requestedCategories)
    }

    @Test
    fun sponsorBlockConfig_treatsAigcAsWholeVideoMarkersAndHonorsDisabledSetting() {
        val config = SponsorBlockConfig(
            categoryBehaviorRaw = mapOf(SponsorCategory.AIGC_VOICEOVER to SponsorBlockSegmentBehavior.DISABLED.name),
        ).normalized()

        assertEquals(SponsorBlockSegmentBehavior.MARKER_ONLY, config.behaviorFor(SponsorCategory.AIGC_SCRIPT))
        assertTrue(SponsorCategory.AIGC_SCRIPT in config.requestedCategories)
        assertTrue(SponsorCategory.AIGC_VOICEOVER !in config.requestedCategories)
        assertEquals(listOf("full"), sponsorBlockAllowedActionTypes(SponsorCategory.AIGC_SCRIPT))
    }

    @Test
    fun normalizeSponsorBlockServerUrl_acceptsHttpAndHttpsApiUrlsOnly() {
        assertEquals("https://example.com/api", normalizeSponsorBlockServerUrl("https://example.com/api/"))
        assertEquals("http://localhost:8080/api", normalizeSponsorBlockServerUrl("http://localhost:8080/api"))
        assertNull(normalizeSponsorBlockServerUrl("ftp://example.com/api"))
        assertNull(normalizeSponsorBlockServerUrl("not-a-url"))
    }

    @Test
    fun serverDialogHelpers_mergeOfficialNodesFilterMirrorsAndFormatSubtitles() {
        val catalogNodes = listOf(
            com.android.purebilibili.data.repository.SponsorBlockServerNode(
                baseUrl = com.android.purebilibili.data.repository.SponsorBlockRepository.DEFAULT_BASE_URL,
                role = com.android.purebilibili.data.repository.SponsorBlockServerRole.PRIMARY,
                region = "SG-Updated",
                mode = com.android.purebilibili.data.repository.SponsorBlockServerMode.READ_WRITE,
            ),
            com.android.purebilibili.data.repository.SponsorBlockServerNode(
                baseUrl = "https://bsb.konfan.cn/api",
                role = com.android.purebilibili.data.repository.SponsorBlockServerRole.MIRROR,
                region = "CN",
                mode = com.android.purebilibili.data.repository.SponsorBlockServerMode.READ_ONLY,
                ipStack = "IPv6",
                providerName = "KonFan",
            ),
        )
        val snapshot = com.android.purebilibili.data.repository.SponsorBlockServerCatalogSnapshot(
            nodes = catalogNodes,
            updatedAt = "2026-12-12",
        )

        val official = mergeSponsorBlockOfficialNodes(catalogNodes)
        val mirrors = filterSponsorBlockCommunityMirrors(catalogNodes)

        assertEquals(2, official.size)
        assertEquals("SG-Updated", official.first().region)
        assertEquals(listOf("https://bsb.konfan.cn/api"), mirrors.map { it.baseUrl })
        assertEquals(
            "主服务器（默认）",
            formatSponsorBlockServerSubtitle(
                com.android.purebilibili.data.repository.SponsorBlockRepository.DEFAULT_BASE_URL,
                snapshot,
                "主服务器（默认）",
                "备用服务器",
            ),
        )
        assertEquals(
            "bsb.konfan.cn · CN",
            formatSponsorBlockServerSubtitle(
                "https://bsb.konfan.cn/api",
                snapshot,
                "主服务器（默认）",
                "备用服务器",
            ),
        )
        assertEquals(
            "custom.example",
            formatSponsorBlockServerSubtitle(
                "https://custom.example/api",
                snapshot,
                "主服务器（默认）",
                "备用服务器",
            ),
        )
        assertEquals(
            "CN · 镜像 · 只读 · IPv6 · KonFan",
            formatSponsorBlockServerNodeMeta(mirrors.first(), "镜像", "只读"),
        )
    }

    @Test
    fun fallbackServerSelectionConfigNormalizationAndWrappedFormatting_workAsExpected() {
        val primary = com.android.purebilibili.data.repository.SponsorBlockServerNode(
            baseUrl = "https://fast.example/api",
            role = com.android.purebilibili.data.repository.SponsorBlockServerRole.MIRROR,
            mode = com.android.purebilibili.data.repository.SponsorBlockServerMode.READ_WRITE,
        )
        val rwMirror = com.android.purebilibili.data.repository.SponsorBlockServerNode(
            baseUrl = "https://rw.example/api",
            role = com.android.purebilibili.data.repository.SponsorBlockServerRole.MIRROR,
            mode = com.android.purebilibili.data.repository.SponsorBlockServerMode.READ_WRITE,
        )
        val roMirror = com.android.purebilibili.data.repository.SponsorBlockServerNode(
            baseUrl = "https://ro.example/api",
            role = com.android.purebilibili.data.repository.SponsorBlockServerRole.MIRROR,
            mode = com.android.purebilibili.data.repository.SponsorBlockServerMode.READ_ONLY,
        )
        val statuses = mapOf(
            primary.baseUrl to com.android.purebilibili.data.repository.SponsorBlockRepository.ServerStatus(true, "OK", 20L),
            roMirror.baseUrl to com.android.purebilibili.data.repository.SponsorBlockRepository.ServerStatus(true, "OK", 30L),
            rwMirror.baseUrl to com.android.purebilibili.data.repository.SponsorBlockRepository.ServerStatus(true, "OK", 60L),
        )

        assertEquals(
            listOf(rwMirror.baseUrl, roMirror.baseUrl),
            selectFastestFallbackSponsorServers(primary.baseUrl, listOf(primary, roMirror, rwMirror), statuses, maxCount = 3),
        )

        val normalized = SponsorBlockConfig(
            serverBaseUrl = "https://fast.example",
            fallbackServerBaseUrls = listOf(
                "https://fast.example/api/",
                "https://rw.example",
                "https://rw.example/api",
                "ftp://bad.example",
            ),
        ).normalized(generateUserId = false)
        assertEquals("https://fast.example/api", normalized.serverBaseUrl)
        assertEquals(listOf("https://rw.example/api"), normalized.fallbackServerBaseUrls)

        assertEquals("45s", formatSponsorBlockWrappedDuration(45_000L))
        assertEquals("2m 5s", formatSponsorBlockWrappedDuration(125_000L))
        assertEquals("1h 30m", formatSponsorBlockWrappedDuration(5_400_000L))
        assertEquals("2d 3h", formatSponsorBlockWrappedDuration((2 * 86_400L + 3 * 3_600L) * 1000L))
        assertEquals("https://www.bilibili.com/video/BV1xx411c7mD/", sponsorBlockWrappedVideoUrl("BV1xx411c7mD"))
        assertNull(sponsorBlockWrappedVideoUrl("https://evil.example"))

        assertEquals(0f, computePeriodSkipRatio(0, 10))
        assertEquals(0.08f, computePeriodSkipRatio(1, 100))
        assertEquals(1f, computePeriodSkipRatio(10, 10))
        assertEquals("", formatSponsorBlockMaskedUserId("   "))
        assertEquals("short123", formatSponsorBlockMaskedUserId("short123"))
        assertEquals("de26420d…", formatSponsorBlockMaskedUserId("de26420d1234567890abcdef12345678"))
    }

    @Test
    fun sponsorBlockAboutItem_usesCompactValueAndProjectSubtitle() {
        val model = resolveSponsorBlockAboutItemModel()

        assertEquals("关于空降助手", model.title)
        assertEquals("BiliFlashDrop", model.subtitle)
        assertNull(model.value)
    }

    @Test
    fun sponsorBlockSeekReset_rearmsSegmentWhenUserSeeksInsideItsRange() {
        val segment = sponsorSegment(
            uuid = "segment",
            startSeconds = 10f,
            endSeconds = 20f,
            category = SponsorCategory.SPONSOR
        )

        val reset = resetSkippedSegmentsForSeek(
            segments = listOf(segment),
            skippedIds = setOf(segment.UUID),
            seekPositionMs = 12_000L
        )

        assertTrue(segment.UUID !in reset)
    }

    @Test
    fun buildSponsorBlockSkipRecord_capturesVideoCoverAndUpFace() {
        val segment = sponsorSegment(
            uuid = "segment",
            startSeconds = 65f,
            endSeconds = 95f,
            category = SponsorCategory.SPONSOR
        )

        val record = buildSponsorBlockSkipRecord(
            snapshot = SponsorBlockVideoSnapshot(
                videoTitle = "测试视频",
                bvid = "BV1",
                cid = 123L,
                videoCoverUrl = "https://cover.example/1.jpg",
                upName = "测试UP",
                upFaceUrl = "https://face.example/up.jpg",
                upMid = 456L
            ),
            segment = segment,
            trigger = SponsorBlockSkipTrigger.AUTO,
            timestampMs = 1_700_000_000_000L
        )

        assertEquals("测试视频", record.videoTitle)
        assertEquals("https://cover.example/1.jpg", record.videoCoverUrl)
        assertEquals("测试UP", record.upName)
        assertEquals("https://face.example/up.jpg", record.upFaceUrl)
        assertEquals(30_000L, record.savedMs)
        assertEquals("01:05 -> 01:35", record.progressText)
        assertEquals("自动", record.triggerLabel)
    }

    @Test
    fun resolveSponsorBlockInsightSummary_countsTodaySavedTimeAndUniqueUps() {
        val records = listOf(
            skipRecord(upMid = 1L, upName = "UP甲", savedMs = 20_000L, timestampMs = 10_000L),
            skipRecord(upMid = 1L, upName = "UP甲", savedMs = 15_000L, timestampMs = 12_000L),
            skipRecord(upMid = 2L, upName = "UP乙", savedMs = 40_000L, timestampMs = 2_000L)
        )

        val summary = resolveSponsorBlockInsightSummary(
            records = records,
            dayStartMs = 9_000L,
            recentLimit = 2
        )

        assertEquals(3, summary.totalSkipCount)
        assertEquals(75_000L, summary.totalSavedMs)
        assertEquals(35_000L, summary.todaySavedMs)
        assertEquals(2, summary.uniqueUpCount)
        assertEquals(listOf(12_000L, 10_000L), summary.recentRecords.map { it.timestampMs })
    }

    @Test
    fun buildSponsorBlockDailySummaryNotification_respectsEnabledAndRecords() {
        val disabled = buildSponsorBlockDailySummaryNotification(
            config = SponsorBlockConfig(dailySummaryNotificationEnabled = false),
            records = listOf(skipRecord(savedMs = 20_000L, timestampMs = 10_000L)),
            dayStartMs = 0L
        )
        val empty = buildSponsorBlockDailySummaryNotification(
            config = SponsorBlockConfig(dailySummaryNotificationEnabled = true),
            records = emptyList(),
            dayStartMs = 0L
        )
        val notification = buildSponsorBlockDailySummaryNotification(
            config = SponsorBlockConfig(
                dailySummaryNotificationEnabled = true,
                dailySummaryNotificationPrefix = "今日空降助手已帮你节省"
            ),
            records = listOf(
                skipRecord(savedMs = 20_000L, timestampMs = 10_000L),
                skipRecord(savedMs = 45_000L, timestampMs = 11_000L)
            ),
            dayStartMs = 0L
        )

        assertNull(disabled)
        assertNull(empty)
        assertEquals("空降助手今日汇总", notification?.title)
        assertEquals("今日空降助手已帮你节省 2 次，累计 1 分 05 秒", notification?.body)
    }

    @Test
    fun buildSponsorBlockTestNotification_doesNotRequireRealRecords() {
        val notification = buildSponsorBlockTestNotification(
            config = SponsorBlockConfig(dailySummaryNotificationPrefix = "今日空降助手已帮你节省")
        )

        assertEquals("空降助手测试通知", notification.title)
        assertEquals("今日空降助手已帮你节省 1 次，累计 30 秒", notification.body)
    }

    @Test
    fun sponsorBlockInsightSummary_buildsPeriodStatsAndFavorites() {
        val dayStart = 100_000L
        val oneDay = 24L * 60L * 60L * 1000L
        val records = listOf(
            skipRecord(
                videoTitle = "视频A",
                bvid = "BVA",
                upMid = 100L,
                upName = "阿婆主A",
                savedMs = 20_000L,
                timestampMs = dayStart - 1_000L
            ),
            skipRecord(
                videoTitle = "视频A",
                bvid = "BVA",
                upMid = 100L,
                upName = "阿婆主A",
                savedMs = 30_000L,
                timestampMs = dayStart + 1_000L
            ),
            skipRecord(
                videoTitle = "视频B",
                bvid = "BVB",
                upMid = 100L,
                upName = "阿婆主A",
                savedMs = 40_000L,
                timestampMs = dayStart - 8L * oneDay
            )
        )

        val summary = resolveSponsorBlockInsightSummary(
            records = records,
            dayStartMs = dayStart,
            nowMs = dayStart + oneDay
        )

        assertEquals(1, summary.periodStats.first { it.label == "昨天" }.skipCount)
        assertEquals(2, summary.periodStats.first { it.label == "近一月" }.uniqueVideoCount)
        assertEquals("视频A", summary.topVideo?.title)
        assertEquals(2, summary.topVideo?.skipCount)
        assertEquals("阿婆主A", summary.topUp?.name)
        assertEquals(3, summary.topUp?.skipCount)
        assertTrue(buildSponsorBlockInsightShareText(summary).contains("近一周"))
    }

    private fun sponsorSegment(
        uuid: String,
        startSeconds: Float,
        endSeconds: Float,
        category: String,
        votes: Int = 0,
        locked: Int = 0
    ): SponsorSegment {
        return SponsorSegment(
            segment = listOf(startSeconds, endSeconds),
            UUID = uuid,
            category = category,
            actionType = SponsorActionType.SKIP,
            locked = locked,
            votes = votes
        )
    }

    private fun skipRecord(
        videoTitle: String = "视频",
        bvid: String = "BV1",
        upMid: Long = 1L,
        upName: String = "UP",
        savedMs: Long,
        timestampMs: Long
    ): SponsorBlockSkipRecord {
        return SponsorBlockSkipRecord(
            segmentId = "segment-$timestampMs",
            videoTitle = videoTitle,
            bvid = bvid,
            cid = 1L,
            videoCoverUrl = "cover",
            upName = upName,
            upFaceUrl = "face",
            upMid = upMid,
            segmentCategoryName = "恰饭",
            startMs = 0L,
            endMs = savedMs,
            savedMs = savedMs,
            trigger = SponsorBlockSkipTrigger.AUTO,
            timestampMs = timestampMs
        )
    }
}
