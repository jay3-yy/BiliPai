package com.android.purebilibili.core.util

import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

private class TestFormatStrings(
    override val thousandPattern: String,
    override val tenThousandPattern: String,
    override val millionPattern: String,
    override val hundredMillionPattern: String,
    override val billionPattern: String,
    override val progressWatched: String,
    override val progressUnwatched: String,
    override val progressFinished: String,
    override val progressPercentPattern: String,
    override val justNow: String,
    override val minutesAgoPattern: String,
    override val hoursAgoPattern: String,
    override val yesterdayPattern: String,
    override val daysAgoPattern: String,
    override val todayPattern: String,
) : LocalizedFormatStrings

class LocalizedFormatUtilsTest {

    private val zhCnStrings = TestFormatStrings(
        thousandPattern = "%1\$.1f千",
        tenThousandPattern = "%1\$.1f万",
        millionPattern = "%1\$.1f万",
        hundredMillionPattern = "%1\$.1f亿",
        billionPattern = "%1\$.1f亿",
        progressWatched = "已看",
        progressUnwatched = "未观看",
        progressFinished = "已看完",
        progressPercentPattern = "已看%1\$d%%",
        justNow = "刚刚",
        minutesAgoPattern = "%1\$d分钟前",
        hoursAgoPattern = "%1\$d小时前",
        yesterdayPattern = "昨天 %1\$s",
        daysAgoPattern = "%1\$d天前",
        todayPattern = "今天 %1\$s",
    )

    private val zhTwStrings = TestFormatStrings(
        thousandPattern = "%1\$.1f千",
        tenThousandPattern = "%1\$.1f萬",
        millionPattern = "%1\$.1f萬",
        hundredMillionPattern = "%1\$.1f億",
        billionPattern = "%1\$.1f億",
        progressWatched = "已看",
        progressUnwatched = "未觀看",
        progressFinished = "已看完",
        progressPercentPattern = "已看%1\$d%%",
        justNow = "剛剛",
        minutesAgoPattern = "%1\$d分鐘前",
        hoursAgoPattern = "%1\$d小時前",
        yesterdayPattern = "昨天 %1\$s",
        daysAgoPattern = "%1\$d天前",
        todayPattern = "今天 %1\$s",
    )

    private val enStrings = TestFormatStrings(
        thousandPattern = "%1\$.1fK",
        tenThousandPattern = "%1\$.1fK",
        millionPattern = "%1\$.1fM",
        hundredMillionPattern = "%1\$.1fB",
        billionPattern = "%1\$.1fB",
        progressWatched = "Watched",
        progressUnwatched = "Unwatched",
        progressFinished = "Completed",
        progressPercentPattern = "%1\$d%% watched",
        justNow = "Just now",
        minutesAgoPattern = "%1\$dm ago",
        hoursAgoPattern = "%1\$dh ago",
        yesterdayPattern = "Yesterday %1\$s",
        daysAgoPattern = "%1\$dd ago",
        todayPattern = "Today %1\$s",
    )

    @Test
    fun formatStat_usesLocaleAppropriateGroupingAndUnits() {
        assertEquals("999", LocalizedFormatUtils.formatStat(999L, Locale.SIMPLIFIED_CHINESE, zhCnStrings))
        assertEquals("1.5万", LocalizedFormatUtils.formatStat(15_000L, Locale.SIMPLIFIED_CHINESE, zhCnStrings))
        assertEquals("1.2亿", LocalizedFormatUtils.formatStat(120_000_000L, Locale.SIMPLIFIED_CHINESE, zhCnStrings))

        assertEquals("1.5萬", LocalizedFormatUtils.formatStat(15_000L, Locale.TRADITIONAL_CHINESE, zhTwStrings))
        assertEquals("1.2億", LocalizedFormatUtils.formatStat(120_000_000L, Locale.TRADITIONAL_CHINESE, zhTwStrings))

        assertEquals("999", LocalizedFormatUtils.formatStat(999L, Locale.ENGLISH, enStrings))
        assertEquals("1.5K", LocalizedFormatUtils.formatStat(1_500L, Locale.ENGLISH, enStrings))
        assertEquals("1.5M", LocalizedFormatUtils.formatStat(1_500_000L, Locale.ENGLISH, enStrings))
        assertEquals("1.2B", LocalizedFormatUtils.formatStat(1_200_000_000L, Locale.ENGLISH, enStrings))
    }

    @Test
    fun formatProgress_formatsEachStateAcrossLocales() {
        assertEquals("未观看", LocalizedFormatUtils.formatProgress(0, 120, Locale.SIMPLIFIED_CHINESE, zhCnStrings))
        assertEquals("已看50%", LocalizedFormatUtils.formatProgress(60, 120, Locale.SIMPLIFIED_CHINESE, zhCnStrings))
        assertEquals("已看完", LocalizedFormatUtils.formatProgress(119, 120, Locale.SIMPLIFIED_CHINESE, zhCnStrings))

        assertEquals("Unwatched", LocalizedFormatUtils.formatProgress(0, 120, Locale.ENGLISH, enStrings))
        assertEquals("50% watched", LocalizedFormatUtils.formatProgress(60, 120, Locale.ENGLISH, enStrings))
        assertEquals("Completed", LocalizedFormatUtils.formatProgress(119, 120, Locale.ENGLISH, enStrings))
        assertEquals("Watched", LocalizedFormatUtils.formatProgress(-1, 120, Locale.ENGLISH, enStrings))
    }

    @Test
    fun formatPublishAndHistoryTime_followRelativeAndCalendarRules() {
        val nowMs = Instant.parse("2026-04-10T20:00:00Z").toEpochMilli()
        val zone = ZoneOffset.UTC

        assertEquals(
            "Just now",
            LocalizedFormatUtils.formatPublishTime(nowMs / 1000L - 20L, nowMs, zone, Locale.ENGLISH, enStrings),
        )
        assertEquals(
            "5m ago",
            LocalizedFormatUtils.formatPublishTime(nowMs / 1000L - 300L, nowMs, zone, Locale.ENGLISH, enStrings),
        )
        assertEquals(
            "3h ago",
            LocalizedFormatUtils.formatPublishTime(nowMs / 1000L - 3 * 3600L, nowMs, zone, Locale.ENGLISH, enStrings),
        )
        val yesterdaySec = Instant.parse("2026-04-09T18:30:00Z").epochSecond
        assertEquals(
            "Yesterday 18:30",
            LocalizedFormatUtils.formatPublishTime(yesterdaySec, nowMs, zone, Locale.ENGLISH, enStrings),
        )
        assertEquals(
            "Today 09:15",
            LocalizedFormatUtils.formatHistoryViewTime(
                Instant.parse("2026-04-10T09:15:00Z").epochSecond,
                nowMs,
                zone,
                Locale.ENGLISH,
                enStrings,
            ),
        )
        assertEquals(
            "剛剛",
            LocalizedFormatUtils.formatPublishTime(nowMs / 1000L, nowMs, zone, Locale.TRADITIONAL_CHINESE, zhTwStrings),
        )
    }

    @Test
    fun historyDateFollowsLocalYearAndDayAcrossLocaleChanges() {
        val now = Instant.parse("2026-01-01T01:00:00Z").toEpochMilli()
        val viewed = Instant.parse("2025-12-31T23:30:00Z").epochSecond
        val older = Instant.parse("2025-12-20T08:00:00Z").epochSecond
        assertEquals(
            "2025-12-20 08:00",
            LocalizedFormatUtils.formatHistoryViewTime(older, now, ZoneOffset.UTC, Locale.ENGLISH, enStrings),
        )
        assertEquals(
            "今天 07:30",
            LocalizedFormatUtils.formatHistoryViewTime(
                viewed, now, ZoneOffset.ofHours(8), Locale.SIMPLIFIED_CHINESE, zhCnStrings,
            ),
        )
        assertEquals(
            "Yesterday 23:30",
            LocalizedFormatUtils.formatHistoryViewTime(viewed, now, ZoneOffset.UTC, Locale.ENGLISH, enStrings),
        )
    }
}
