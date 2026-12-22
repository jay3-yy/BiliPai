package com.android.purebilibili.feature.video.haptics

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

const val MAX_OFFICIAL_VIBRATION_TRACK_BYTES: Int = 4 * 1024 * 1024

/** A single point on a continuous vibration curve (offset relative to event start). */
data class OfficialVibrationCurvePoint(
    val offsetMs: Long,
    val intensity: Float,
    val sharpness: Float,
)

/** Hardware constraints mirror for Android 16 (API 36) `VibratorEnvelopeEffectInfo`. */
data class OfficialVibrationEnvelopeCapabilities(
    val maxSize: Int,
    val minControlPointDurationMillis: Long,
    val maxControlPointDurationMillis: Long,
    val maxDurationMillis: Long,
) {
    val isValid: Boolean
        get() = maxSize >= 2 &&
            minControlPointDurationMillis > 0L &&
            maxControlPointDurationMillis >= minControlPointDurationMillis &&
            maxDurationMillis >= minControlPointDurationMillis
}

/** Point-by-point envelope ready to pass to `VibrationEffect.BasicEnvelopeBuilder`. */
data class OfficialVibrationEnvelopeSpec(
    val initialSharpness: Float,
    val points: List<OfficialVibrationEnvelopePoint>,
)

data class OfficialVibrationEnvelopePoint(
    val intensity: Float,
    val sharpness: Float,
    val durationMs: Long,
)

/** Normalized event parsed from an official `.ahap` or RichTap `.he` (v1/v2) timeline. */
data class OfficialVibrationEvent(
    val timeMs: Long,
    val durationMs: Long,
    val isContinuous: Boolean,
    val intensity: Float,
    val sharpness: Float,
    val curvePoints: List<OfficialVibrationCurvePoint> = emptyList(),
)

private data class IndexedVibrationEvent(
    val index: Int,
    val event: OfficialVibrationEvent,
)

/**
 * Parses official Bilibili vibration tracks (`.ahap` and RichTap `.he` v1/v2)
 * into a sorted, immutable timeline. Returns an empty list on malformed input.
 */
fun parseOfficialVibrationTimeline(rawJson: String): List<OfficialVibrationEvent> {
    if (rawJson.isBlank() || rawJson.toByteArray(Charsets.UTF_8).size > MAX_OFFICIAL_VIBRATION_TRACK_BYTES) {
        return emptyList()
    }
    val root = runCatching { Json.parseToJsonElement(rawJson) }.getOrNull() as? JsonObject
        ?: return emptyList()

    val indexed = ArrayList<IndexedVibrationEvent>()
    var nextIndex = 0

    (root["PatternList"] as? JsonArray)?.forEach { item ->
        val entry = item as? JsonObject ?: return@forEach
        val absoluteMs = entry.doubleField("AbsoluteTime")?.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
        val subPattern = entry["Pattern"] as? JsonArray ?: return@forEach
        nextIndex = parsePatternArray(subPattern, absoluteMs, indexed, nextIndex)
    }

    (root["Pattern"] as? JsonArray)?.let { pattern ->
        parsePatternArray(pattern, 0.0, indexed, nextIndex)
    }

    if (indexed.isEmpty()) return emptyList()
    indexed.sortWith(
        compareBy<IndexedVibrationEvent> { it.event.timeMs }
            .thenBy { it.index }
    )
    return indexed.map { it.event }
}

private fun parsePatternArray(
    items: JsonArray,
    baseOffsetMs: Double,
    out: MutableList<IndexedVibrationEvent>,
    startIndex: Int,
): Int {
    var nextIndex = startIndex
    for (item in items) {
        val itemObj = item as? JsonObject ?: continue
        val eventObj = (itemObj["Event"] as? JsonObject) ?: itemObj
        val parsed = parseAhapEvent(eventObj, baseOffsetMs)
            ?: parseRichTapEvent(eventObj, baseOffsetMs)
            ?: continue
        out.add(IndexedVibrationEvent(nextIndex, parsed))
        nextIndex += 1
    }
    return nextIndex
}

private fun parseAhapEvent(
    obj: JsonObject,
    baseOffsetMs: Double,
): OfficialVibrationEvent? {
    val rawType = obj.stringField("EventType")?.trim()?.lowercase() ?: return null
    val isContinuous: Boolean
    val durationMs: Long
    when (rawType) {
        "haptictransient" -> {
            isContinuous = false
            durationMs = 0L
        }
        "hapticcontinuous" -> {
            isContinuous = true
            val rawSec = obj.doubleField("EventDuration")?.takeIf { it.isFinite() } ?: 0.08
            durationMs = (rawSec * 1000.0).roundToLong().coerceIn(20L, 5000L)
        }
        else -> return null
    }

    val rawTimeSec = obj.doubleField("Time") ?: 0.0
    if (!rawTimeSec.isFinite() || rawTimeSec < 0.0) return null
    val timeMs = (baseOffsetMs + rawTimeSec * 1000.0).roundToLong().coerceAtLeast(0L)

    var intensity = 0.70f
    var sharpness = 0.50f
    (obj["EventParameters"] as? JsonArray)?.forEach { param ->
        val paramObj = param as? JsonObject ?: return@forEach
        val id = paramObj.stringField("ParameterID")?.lowercase() ?: return@forEach
        val value = paramObj.doubleField("ParameterValue")?.takeIf { it.isFinite() }?.toFloat()
            ?.coerceIn(0f, 1f) ?: return@forEach
        when (id) {
            "hapticintensity" -> intensity = value
            "hapticsharpness" -> sharpness = value
        }
    }
    if (intensity <= 0f) return null

    return OfficialVibrationEvent(
        timeMs = timeMs,
        durationMs = durationMs,
        isContinuous = isContinuous,
        intensity = intensity,
        sharpness = sharpness,
    )
}

private fun parseRichTapEvent(
    obj: JsonObject,
    baseOffsetMs: Double,
): OfficialVibrationEvent? {
    val rawType = obj.stringField("Type")?.trim()?.lowercase() ?: return null
    val isContinuous: Boolean
    val durationMs: Long
    when (rawType) {
        "transient" -> {
            isContinuous = false
            durationMs = 0L
        }
        "continuous" -> {
            isContinuous = true
            val rawMs = obj.doubleField("Duration")?.takeIf { it.isFinite() } ?: 80.0
            durationMs = rawMs.roundToLong().coerceIn(20L, 5000L)
        }
        else -> return null
    }

    val relativeMs = obj.doubleField("RelativeTime") ?: 0.0
    if (!relativeMs.isFinite() || relativeMs < 0.0) return null
    val timeMs = (baseOffsetMs + relativeMs).roundToLong().coerceAtLeast(0L)

    var intensity = 0.70f
    var sharpness = 0.50f
    var curvePoints: List<OfficialVibrationCurvePoint> = emptyList()
    (obj["Parameters"] as? JsonObject)?.let { params ->
        val parsedCurve = parseRichTapCurve(params["Curve"] as? JsonArray)
        curvePoints = parsedCurve

        val rawIntensity = params.doubleField("Intensity")?.takeIf { it.isFinite() }
        if (rawIntensity != null) {
            val normalized = if (rawIntensity > 1.0) rawIntensity / 100.0 else rawIntensity
            intensity = normalized.toFloat().coerceIn(0f, 1f)
        } else {
            val curveMax = parsedCurve.maxOfOrNull { it.intensity }
            if (curveMax != null) {
                intensity = curveMax
            }
        }

        val rawFrequency = params.doubleField("Frequency")?.takeIf { it.isFinite() }
        if (rawFrequency != null) {
            val normalized = if (rawFrequency > 1.0) rawFrequency / 100.0 else rawFrequency
            sharpness = normalized.toFloat().coerceIn(0f, 1f)
        } else {
            val curveFreqMax = parsedCurve.maxOfOrNull { it.sharpness }
            if (curveFreqMax != null) {
                sharpness = curveFreqMax
            }
        }
    }
    if (intensity <= 0f) return null

    return OfficialVibrationEvent(
        timeMs = timeMs,
        durationMs = durationMs,
        isContinuous = isContinuous,
        intensity = intensity,
        sharpness = sharpness,
        curvePoints = curvePoints,
    )
}

private fun parseRichTapCurve(curveArray: JsonArray?): List<OfficialVibrationCurvePoint> {
    if (curveArray == null || curveArray.isEmpty()) return emptyList()
    val parsed = ArrayList<OfficialVibrationCurvePoint>(curveArray.size)
    for (entry in curveArray) {
        val pointObj = entry as? JsonObject ?: continue
        val rawTimeMs = pointObj.doubleField("Time")?.takeIf { it.isFinite() && it >= 0.0 } ?: continue
        val rawIntensity = pointObj.doubleField("Intensity")?.takeIf { it.isFinite() } ?: continue
        val rawFrequency = pointObj.doubleField("Frequency")?.takeIf { it.isFinite() }
        val normalizedIntensity = (if (rawIntensity > 1.0) rawIntensity / 100.0 else rawIntensity)
            .toFloat().coerceIn(0f, 1f)
        val normalizedSharpness = rawFrequency
            ?.let { if (it > 1.0) it / 100.0 else it }
            ?.toFloat()?.coerceIn(0f, 1f)
            ?: 0.50f
        parsed.add(
            OfficialVibrationCurvePoint(
                offsetMs = rawTimeMs.roundToLong().coerceAtLeast(0L),
                intensity = normalizedIntensity,
                sharpness = normalizedSharpness,
            )
        )
    }
    parsed.sortBy { it.offsetMs }
    return parsed
}

/**
 * Converts a continuous [OfficialVibrationEvent] into a hardware-constrained
 * `BasicEnvelopeBuilder` specification ending at `0f` intensity.
 * Returns `null` for transient events or unsupported capabilities.
 */
fun buildOfficialVibrationEnvelopeSpec(
    event: OfficialVibrationEvent,
    capabilities: OfficialVibrationEnvelopeCapabilities,
): OfficialVibrationEnvelopeSpec? {
    if (!event.isContinuous || !capabilities.isValid) return null
    val minSegMs = capabilities.minControlPointDurationMillis
    val maxSegMs = capabilities.maxControlPointDurationMillis
    val maxTotalMs = capabilities.maxDurationMillis
    val maxPoints = capabilities.maxSize

    val rawPoints: List<OfficialVibrationCurvePoint> = if (event.curvePoints.size >= 2) {
        event.curvePoints
    } else {
        val total = event.durationMs.coerceIn(minSegMs * 2L, maxTotalMs)
        val hold = (total - minSegMs).coerceAtLeast(minSegMs)
        listOf(
            OfficialVibrationCurvePoint(offsetMs = 0L, intensity = event.intensity, sharpness = event.sharpness),
            OfficialVibrationCurvePoint(offsetMs = hold, intensity = event.intensity, sharpness = event.sharpness),
        )
    }

    val sampled = if (rawPoints.size <= maxPoints - 1) {
        rawPoints
    } else {
        // Reserve 1 slot for the mandatory trailing 0f release point.
        val targetCount = (maxPoints - 1).coerceAtLeast(1)
        if (targetCount == 1) {
            listOf(rawPoints.last())
        } else {
            val step = (rawPoints.size - 1).toDouble() / (targetCount - 1).toDouble()
            List(targetCount) { idx -> rawPoints[(idx * step).roundToLong().toInt().coerceIn(0, rawPoints.lastIndex)] }
        }
    }

    val points = ArrayList<OfficialVibrationEnvelopePoint>(sampled.size + 1)
    var remainingMs = maxTotalMs
    var prevOffsetMs = sampled.first().offsetMs
    val initialSharpness = sampled.first().sharpness.coerceIn(0f, 1f)

    for (index in sampled.indices) {
        if (remainingMs < minSegMs) break
        val current = sampled[index]
        val rawDuration = if (index == 0) {
            (current.offsetMs).takeIf { it > 0L } ?: minSegMs
        } else {
            (current.offsetMs - prevOffsetMs).coerceAtLeast(minSegMs)
        }
        val durationMs = rawDuration.coerceIn(minSegMs, min(maxSegMs, remainingMs))
        points.add(
            OfficialVibrationEnvelopePoint(
                intensity = current.intensity.coerceIn(0f, 1f),
                sharpness = current.sharpness.coerceIn(0f, 1f),
                durationMs = durationMs,
            )
        )
        remainingMs -= durationMs
        prevOffsetMs = current.offsetMs
    }

    if (points.isEmpty()) return null
    val tailDurationMs = minSegMs.coerceAtMost(maxSegMs)
    if (points.last().intensity > 0f) {
        if (points.size >= maxPoints || remainingMs < tailDurationMs) {
            val replaced = points.removeAt(points.lastIndex)
            points.add(replaced.copy(intensity = 0f))
        } else {
            points.add(
                OfficialVibrationEnvelopePoint(
                    intensity = 0f,
                    sharpness = points.last().sharpness,
                    durationMs = tailDurationMs,
                )
            )
        }
    }
    return OfficialVibrationEnvelopeSpec(
        initialSharpness = initialSharpness,
        points = points,
    )
}

private fun JsonObject.stringField(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull

private fun JsonObject.doubleField(key: String): Double? {
    val element: JsonElement = this[key] ?: return null
    val primitive = element as? JsonPrimitive ?: return null
    return primitive.doubleOrNull ?: primitive.contentOrNull?.toDoubleOrNull()
}

/**
 * Tracks playback position over a sorted list of [OfficialVibrationEvent]s.
 * Skips passed events after seeks so seeking never triggers a burst of stale vibrations.
 */
class OfficialVibrationTimelineCursor(
    private val events: List<OfficialVibrationEvent>,
    private val initialToleranceMs: Long = 120L,
    private val seekBackThresholdMs: Long = 120L,
    private val maxForwardStepMs: Long = 750L,
) {
    private var nextIndex: Int = 0
    private var lastPositionMs: Long? = null

    fun reset() {
        nextIndex = 0
        lastPositionMs = null
    }

    fun nextEventOrNull(positionMs: Long, isPlaying: Boolean): OfficialVibrationEvent? {
        if (!isPlaying || events.isEmpty() || positionMs < 0L) {
            return null
        }

        val previous = lastPositionMs
        lastPositionMs = positionMs

        if (previous == null) {
            val windowStart = max(0L, positionMs - initialToleranceMs)
            nextIndex = firstIndexAtOrAfter(windowStart)
            return consumeDueEvents(positionMs)
        }

        if (positionMs < previous - seekBackThresholdMs || positionMs > previous + maxForwardStepMs) {
            nextIndex = firstIndexAtOrAfter(positionMs)
            return null
        }

        return consumeDueEvents(positionMs)
    }

    private fun consumeDueEvents(positionMs: Long): OfficialVibrationEvent? {
        var best: OfficialVibrationEvent? = null
        while (nextIndex < events.size && events[nextIndex].timeMs <= positionMs) {
            val candidate = events[nextIndex]
            nextIndex += 1
            if (best == null || candidate.intensity >= best.intensity) {
                best = candidate
            }
        }
        return best
    }

    private fun firstIndexAtOrAfter(targetMs: Long): Int {
        var low = 0
        var high = events.size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (events[mid].timeMs < targetMs) {
                low = mid + 1
            } else {
                high = mid
            }
        }
        return min(low, events.size)
    }
}
