package com.android.purebilibili.data.repository

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.roundToLong

internal data class SponsorBlockWrappedCategory(
    val category: String,
    val segments: Long,
)

internal data class SponsorBlockWrappedBusiestDay(
    val date: String,
    val submissions: Long,
)

internal data class SponsorBlockWrappedVideo(
    val videoId: String,
    val title: String?,
    val skips: Long,
)

internal data class SponsorBlockWrappedFastest(
    val videoId: String,
    val title: String?,
    val afterPublishMs: Long,
)

internal data class SponsorBlockWrapped(
    val year: Int,
    val userName: String?,
    val submissions: Long,
    val videos: Long,
    val skips: Long,
    val savedMs: Long,
    val categories: List<SponsorBlockWrappedCategory>,
    val months: List<Long>,
    val busiestDay: SponsorBlockWrappedBusiestDay?,
    val firstSubmission: String?,
    val topVideos: List<SponsorBlockWrappedVideo>,
    val fastest: SponsorBlockWrappedFastest?,
)

internal const val SPONSOR_BLOCK_WRAPPED_FIRST_YEAR = 2020
private val TAIPEI_OFFSET: ZoneOffset = ZoneOffset.ofHours(8)
private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

private val LUNAR_NEW_YEAR_DATES: Map<Int, String> = mapOf(
    2026 to "2026-02-17",
    2027 to "2027-02-06",
    2028 to "2028-01-26",
    2029 to "2029-02-13",
    2030 to "2030-02-03",
    2031 to "2031-01-23",
    2032 to "2032-02-11",
    2033 to "2033-01-31",
    2034 to "2034-02-19",
    2035 to "2035-02-08",
    2036 to "2036-01-28",
    2037 to "2037-02-15",
    2038 to "2038-02-04",
    2039 to "2039-01-24",
    2040 to "2040-02-12",
)

private fun taipeiLocalDate(nowMs: Long): LocalDate =
    Instant.ofEpochMilli(nowMs).atOffset(TAIPEI_OFFSET).toLocalDate()

internal fun sponsorBlockWrappedWindowYear(nowMs: Long = System.currentTimeMillis()): Int? {
    val today = taipeiLocalDate(nowMs)
    if (today.monthValue == 12 && today.dayOfMonth == 31) return today.year
    val lunarNewYear = LUNAR_NEW_YEAR_DATES[today.year]?.let(LocalDate::parse)
    val windowEnd = lunarNewYear?.plusDays(7) ?: LocalDate.of(today.year, 2, 21)
    return if (today.isBefore(windowEnd)) today.year - 1 else null
}

internal fun defaultSponsorBlockWrappedYear(nowMs: Long = System.currentTimeMillis()): Int {
    val today = taipeiLocalDate(nowMs)
    val candidate = sponsorBlockWrappedWindowYear(nowMs) ?: (today.year - 1)
    return candidate.coerceIn(SPONSOR_BLOCK_WRAPPED_FIRST_YEAR, today.year)
}

internal fun availableSponsorBlockWrappedYears(nowMs: Long = System.currentTimeMillis()): List<Int> {
    val currentYear = taipeiLocalDate(nowMs).year.coerceAtLeast(SPONSOR_BLOCK_WRAPPED_FIRST_YEAR)
    return (currentYear downTo SPONSOR_BLOCK_WRAPPED_FIRST_YEAR).toList()
}

internal fun parseSponsorBlockWrapped(rawJson: String, json: Json): SponsorBlockWrapped? {
    if (rawJson.isBlank()) return null
    val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() as? JsonObject ?: return null
    if (root["apiVersion"]?.jsonPrimitive?.intOrNull != 1) return null
    val year = root["year"]?.jsonPrimitive?.intOrNull ?: return null
    val userName = root.optionalNullableString("userName") ?: return null
    val submissions = root.nonNegativeLong("submissions") ?: return null
    val videos = root.nonNegativeLong("videos") ?: return null
    val skips = root.nonNegativeLong("skips") ?: return null
    val savedMs = root.nonNegativeLong("savedMs") ?: return null

    val monthsArray = root["months"] as? JsonArray ?: return null
    if (monthsArray.size != 12) return null
    val months = monthsArray.map { element ->
        element.jsonPrimitive.doubleOrNull?.takeIf { it.isFinite() && it >= 0.0 }?.roundToLong()
            ?: return null
    }

    val categoriesArray = root["categories"] as? JsonArray ?: return null
    val categories = categoriesArray.map { element ->
        val obj = element as? JsonObject ?: return null
        val category = obj["category"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        val segments = obj.nonNegativeLong("segments") ?: return null
        SponsorBlockWrappedCategory(category = category, segments = segments)
    }

    val busiestElement = root["busiestDay"]
    val busiestDay = when (busiestElement) {
        null, JsonNull -> null
        is JsonObject -> {
            val date = busiestElement["date"]?.jsonPrimitive?.contentOrNull
                ?.takeIf { ISO_DATE_REGEX.matches(it) } ?: return null
            val daySubmissions = busiestElement.nonNegativeLong("submissions") ?: return null
            SponsorBlockWrappedBusiestDay(date = date, submissions = daySubmissions)
        }
        else -> return null
    }

    val firstSubmissionElement = root["firstSubmission"]
    val firstSubmission = when (firstSubmissionElement) {
        null, JsonNull -> null
        else -> firstSubmissionElement.jsonPrimitive.contentOrNull
            ?.takeIf { ISO_DATE_REGEX.matches(it) } ?: return null
    }

    val topVideosArray = root["topVideos"] as? JsonArray ?: return null
    val topVideos = topVideosArray.map { element ->
        val obj = element as? JsonObject ?: return null
        val videoId = obj["videoID"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        val title = obj.optionalNullableString("title") ?: return null
        val videoSkips = obj.nonNegativeLong("skips") ?: return null
        SponsorBlockWrappedVideo(videoId = videoId, title = title.value, skips = videoSkips)
    }

    val fastestElement = root["fastest"]
    val fastest = when (fastestElement) {
        null, JsonNull -> null
        is JsonObject -> {
            val videoId = fastestElement["videoID"]?.jsonPrimitive?.contentOrNull
                ?.takeIf { it.isNotBlank() } ?: return null
            val title = fastestElement.optionalNullableString("title") ?: return null
            val afterPublishMs = fastestElement.nonNegativeLong("afterPublishMs") ?: return null
            SponsorBlockWrappedFastest(
                videoId = videoId,
                title = title.value,
                afterPublishMs = afterPublishMs,
            )
        }
        else -> return null
    }

    return SponsorBlockWrapped(
        year = year,
        userName = userName.value,
        submissions = submissions,
        videos = videos,
        skips = skips,
        savedMs = savedMs,
        categories = categories,
        months = months,
        busiestDay = busiestDay,
        firstSubmission = firstSubmission,
        topVideos = topVideos,
        fastest = fastest,
    )
}

private data class NullableTextField(val value: String?)

private fun JsonObject.optionalNullableString(key: String): NullableTextField? {
    val element = this[key] ?: return NullableTextField(null)
    if (element is JsonNull) return NullableTextField(null)
    val primitive = runCatching { element.jsonPrimitive }.getOrNull() ?: return null
    if (!primitive.isString) return null
    return NullableTextField(primitive.contentOrNull?.takeIf { it.isNotBlank() })
}

private fun JsonObject.nonNegativeLong(key: String): Long? {
    val value = this[key]?.jsonPrimitive?.doubleOrNull ?: return null
    if (!value.isFinite() || value < 0.0) return null
    return value.roundToLong()
}
