package com.android.purebilibili.feature.plugin

import com.android.purebilibili.core.store.ContentFilterScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ContentFilterBackupTest {

    @Test
    fun `encode and decode round-trip preserves switches thresholds rules and users`() {
        val original = ContentFilterBackupPayload(
            exportedAtEpochMs = 1_767_168_000_000L,
            feedFilterConfig = BiliPaiFeedFilterConfig(
                minDurationForRcmd = 90L,
                minPlayForRcmd = 500L,
                minLikeRatioForRecommend = 3,
                enableZoneFilter = false,
                banWordForZone = "舞蹈\n鬼畜",
                banWordForTag = "推广\n开箱",
                whitelistMids = mapOf(1001L to "白名单UP (1001)"),
                exemptFilterForFollowed = false,
                filterSponsored = true,
                filterClickbait = true,
                blockCourseVideos = true,
                blockChargingVideos = true,
                applyToHotVideos = true,
                applyToRankVideos = false,
                applyToSearch = true,
                enableDanmakuFilter = false,
                danmakuBlockedUserIds = "hash1,hash2",
                enableDanmakuHighlight = true,
                danmakuHighlightKeywords = "【,】,同传",
            ),
            sharedRules = ContentFilterBackupSharedRules(
                keywords = listOf("广告词", "=水军"),
                scopes = listOf(ContentFilterScope.VIDEO.name, ContentFilterScope.COMMENT.name),
                videoTitlePattern = "标题党|震惊",
                adVideoKeywords = listOf("恰饭"),
                legacyDanmakuKeywords = listOf("剧透"),
                recommendationTitleBlocks = listOf("rec-title"),
                recommendationUpNameBlocks = listOf("rec-up"),
                liveTitleBlocks = listOf("live-title"),
                liveUpNameBlocks = listOf("live-up"),
                liveAreaBlocks = listOf("颜值"),
                liveAreaBlocksRecommendOnly = false,
                filterRepeatedReplies = true,
            ),
            blockedUsers = listOf(
                ContentFilterBackupBlockedUser(mid = 2002L, name = "黑名单UP"),
                ContentFilterBackupBlockedUser(mid = 3003L, name = "UID:3003"),
            ),
        )

        val encoded = encodeContentFilterBackup(original)
        val decoded = decodeContentFilterBackup(encoded).getOrThrow()

        assertEquals(CONTENT_FILTER_BACKUP_SCHEMA, decoded.schema)
        assertEquals(CONTENT_FILTER_BACKUP_VERSION, decoded.version)
        assertFalse(decoded.feedFilterConfig.enableZoneFilter)
        assertEquals("舞蹈\n鬼畜", decoded.feedFilterConfig.banWordForZone)
        assertEquals(90L, decoded.feedFilterConfig.minDurationForRcmd)
        assertEquals(500L, decoded.feedFilterConfig.minPlayForRcmd)
        assertEquals(3, decoded.feedFilterConfig.minLikeRatioForRecommend)
        assertTrue(decoded.feedFilterConfig.filterSponsored)
        assertTrue(decoded.feedFilterConfig.blockCourseVideos)
        assertTrue(decoded.feedFilterConfig.blockChargingVideos)
        assertFalse(decoded.feedFilterConfig.enableDanmakuFilter)
        assertEquals("hash1,hash2", decoded.feedFilterConfig.danmakuBlockedUserIds)
        assertEquals(listOf("广告词", "=水军"), decoded.sharedRules.keywords)
        assertEquals(listOf("VIDEO", "COMMENT"), decoded.sharedRules.scopes)
        assertEquals("标题党|震惊", decoded.sharedRules.videoTitlePattern)
        assertFalse(decoded.sharedRules.liveAreaBlocksRecommendOnly)
        assertTrue(decoded.sharedRules.filterRepeatedReplies)
        assertEquals(2, decoded.blockedUsers.size)
    }

    @Test
    fun `decode strips UTF-8 BOM prefix`() {
        val raw = "\uFEFF" + encodeContentFilterBackup(
            ContentFilterBackupPayload(
                sharedRules = ContentFilterBackupSharedRules(keywords = listOf("测试词")),
            ),
        )
        val decoded = decodeContentFilterBackup(raw).getOrThrow()
        assertEquals(listOf("测试词"), decoded.sharedRules.keywords)
    }

    @Test
    fun `decode rejects unrelated json wrong schema malformed json and invalid regex`() {
        assertTrue(decodeContentFilterBackup("""{"foo":"bar"}""").isFailure)
        assertTrue(
            decodeContentFilterBackup("""{"schema":"other.plugin","feedFilterConfig":{}}""").isFailure,
        )
        assertTrue(decodeContentFilterBackup("{not-json").isFailure)

        val badRegex = encodeContentFilterBackup(
            ContentFilterBackupPayload(
                sharedRules = ContentFilterBackupSharedRules(videoTitlePattern = "[unclosed"),
            ),
        )
        val regexResult = decodeContentFilterBackup(badRegex)
        assertTrue(regexResult.isFailure)
        assertEquals("INVALID_REGEX", regexResult.exceptionOrNull()?.message)
    }

    @Test
    fun `mergeFeedFilterConfigForImport keeps switches and thresholds while merging lists`() {
        val current = BiliPaiFeedFilterConfig(
            minDurationForRcmd = 60L,
            enableZoneFilter = false,
            banWordForZone = "舞蹈",
            banWordForTag = "推广",
            whitelistMids = mapOf(1001L to "现有UP"),
            filterSponsored = false,
            danmakuBlockedUserIds = "u1",
            danmakuHighlightKeywords = "【",
        )
        val imported = BiliPaiFeedFilterConfig(
            minDurationForRcmd = 999L,
            enableZoneFilter = true,
            banWordForZone = "舞蹈\n鬼畜",
            banWordForTag = "推广\n开箱",
            whitelistMids = mapOf(1001L to "覆盖尝试", 1002L to "新UP"),
            filterSponsored = true,
            danmakuBlockedUserIds = "u1,u2",
            danmakuHighlightKeywords = "【,同传",
        )

        val merged = mergeFeedFilterConfigForImport(current, imported)

        assertEquals(60L, merged.minDurationForRcmd)
        assertFalse(merged.enableZoneFilter)
        assertFalse(merged.filterSponsored)
        assertEquals("舞蹈\n鬼畜", merged.banWordForZone)
        assertEquals("推广\n开箱", merged.banWordForTag)
        assertEquals("现有UP", merged.whitelistMids[1001L])
        assertEquals("新UP", merged.whitelistMids[1002L])
        assertEquals("u1,u2", merged.danmakuBlockedUserIds)
        assertEquals("【,同传", merged.danmakuHighlightKeywords)
    }

    @Test
    fun `mergeSharedRulesForImport keeps booleans unions scopes and deduplicates case-insensitively`() {
        val current = ContentFilterBackupSharedRules(
            keywords = listOf("Spam", "广告"),
            scopes = listOf(ContentFilterScope.COMMENT.name),
            videoTitlePattern = "旧词",
            liveAreaBlocks = listOf("Chat"),
            liveAreaBlocksRecommendOnly = true,
            filterRepeatedReplies = false,
        )
        val imported = ContentFilterBackupSharedRules(
            keywords = listOf("spam", "水军"),
            scopes = listOf(ContentFilterScope.VIDEO.name),
            videoTitlePattern = "旧词\n新词",
            liveAreaBlocks = listOf("chat", "颜值"),
            liveAreaBlocksRecommendOnly = false,
            filterRepeatedReplies = true,
        )

        val merged = mergeSharedRulesForImport(current, imported)

        assertTrue(merged.liveAreaBlocksRecommendOnly)
        assertFalse(merged.filterRepeatedReplies)
        assertEquals(listOf("Spam", "广告", "水军"), merged.keywords)
        assertEquals(listOf("VIDEO", "COMMENT"), merged.scopes)
        assertEquals("旧词\n新词", merged.videoTitlePattern)
        assertEquals(listOf("Chat", "颜值"), merged.liveAreaBlocks)
    }

    @Test
    fun `summarizeContentFilterBackup counts every bucket accurately`() {
        val payload = ContentFilterBackupPayload(
            feedFilterConfig = BiliPaiFeedFilterConfig(
                enableZoneFilter = true,
                banWordForZone = "舞蹈\n音乐",
                banWordForTag = "开箱",
                whitelistMids = mapOf(1L to "A", 2L to "B"),
                exemptFilterForFollowed = true,
                filterSponsored = true,
                enableDanmakuFilter = true,
                danmakuBlockedUserIds = "d1,d2",
                danmakuHighlightKeywords = "【,】",
            ),
            sharedRules = ContentFilterBackupSharedRules(
                keywords = listOf("k1", "k2", "k3"),
                legacyDanmakuKeywords = listOf("剧透"),
                recommendationTitleBlocks = listOf("rt1"),
                recommendationUpNameBlocks = listOf("ru1"),
                liveTitleBlocks = listOf("lt1"),
                liveUpNameBlocks = listOf("lu1"),
                liveAreaBlocks = listOf("la1"),
                liveAreaBlocksRecommendOnly = true,
                filterRepeatedReplies = true,
            ),
            blockedUsers = listOf(
                ContentFilterBackupBlockedUser(mid = 10L, name = "X"),
                ContentFilterBackupBlockedUser(mid = 11L, name = "Y"),
                ContentFilterBackupBlockedUser(mid = 12L, name = "Z"),
            ),
        )

        val summary = summarizeContentFilterBackup(payload)
        assertEquals(3, summary.sharedKeywordCount)
        assertEquals(2, summary.zoneKeywordCount)
        assertEquals(1, summary.tagKeywordCount)
        assertEquals(5, summary.recommendAndLiveBlockCount)
        assertEquals(5, summary.danmakuRuleCount)
        assertEquals(2, summary.whitelistCount)
        assertEquals(3, summary.blockedUserCount)
        assertEquals(6, summary.enabledSwitchCount)
    }

    @Test
    fun `decode rejects invalid zone regex and unsupported future version`() {
        val invalidZone = """
            {"schema":"bilipai.content_filter_backup","version":1,"feedFilterConfig":{"banWordForZone":"[unclosed"}}
        """.trimIndent()
        val zoneResult = decodeContentFilterBackup(invalidZone)
        assertTrue(zoneResult.isFailure)
        assertEquals("INVALID_REGEX", zoneResult.exceptionOrNull()?.message)

        val futureVersion = """
            {"schema":"bilipai.content_filter_backup","version":99,"feedFilterConfig":{}}
        """.trimIndent()
        val versionResult = decodeContentFilterBackup(futureVersion)
        assertTrue(versionResult.isFailure)
        assertTrue(versionResult.exceptionOrNull()?.message?.startsWith("UNSUPPORTED_VERSION:") == true)
    }
}
