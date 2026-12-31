package com.android.purebilibili.feature.video.haptics

import android.os.VibrationEffect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OfficialVibrationTrackParserTest {

    @Test
    fun parsesAhapTransientAndContinuousEventsSortedByTime() {
        val ahap = """
            {
              "Version": 1,
              "Pattern": [
                {
                  "Event": {
                    "Time": 1.25,
                    "EventType": "HapticContinuous",
                    "EventDuration": 0.4,
                    "EventParameters": [
                      { "ParameterID": "HapticIntensity", "ParameterValue": 0.85 },
                      { "ParameterID": "HapticSharpness", "ParameterValue": 0.3 }
                    ]
                  }
                },
                {
                  "Event": {
                    "Time": 0.5,
                    "EventType": "HapticTransient",
                    "EventParameters": [
                      { "ParameterID": "HapticIntensity", "ParameterValue": 0.6 },
                      { "ParameterID": "HapticSharpness", "ParameterValue": 0.7 }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val events = parseOfficialVibrationTimeline(ahap)
        assertEquals(2, events.size)
        assertEquals(500L, events[0].timeMs)
        assertFalse(events[0].isContinuous)
        assertEquals(0.6f, events[0].intensity, 0.001f)
        assertEquals(0.7f, events[0].sharpness, 0.001f)

        assertEquals(1250L, events[1].timeMs)
        assertTrue(events[1].isContinuous)
        assertEquals(400L, events[1].durationMs)
        assertEquals(0.85f, events[1].intensity, 0.001f)
        assertEquals(0.3f, events[1].sharpness, 0.001f)
    }

    @Test
    fun parsesRichTapV2PatternListWithAbsoluteTimeAndCurvePeak() {
        val richTap = """
            {
              "PatternList": [
                {
                  "AbsoluteTime": 3000,
                  "Pattern": [
                    {
                      "Event": {
                        "Type": "continuous",
                        "RelativeTime": 150,
                        "Duration": 400,
                        "Parameters": {
                          "Curve": [
                            { "Time": 0, "Intensity": 40, "Frequency": 20 },
                            { "Time": 200, "Intensity": 85, "Frequency": 60 }
                          ]
                        }
                      }
                    }
                  ]
                },
                {
                  "AbsoluteTime": 1000,
                  "Pattern": [
                    {
                      "Event": {
                        "Type": "transient",
                        "RelativeTime": 250,
                        "Parameters": {
                          "Intensity": 92,
                          "Frequency": 70
                        }
                      }
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val events = parseOfficialVibrationTimeline(richTap)
        assertEquals(2, events.size)
        assertEquals(1250L, events[0].timeMs)
        assertFalse(events[0].isContinuous)
        assertEquals(0.92f, events[0].intensity, 0.001f)
        assertEquals(0.70f, events[0].sharpness, 0.001f)

        assertEquals(3150L, events[1].timeMs)
        assertTrue(events[1].isContinuous)
        assertEquals(400L, events[1].durationMs)
        assertEquals(0.85f, events[1].intensity, 0.001f)
        assertEquals(0.60f, events[1].sharpness, 0.001f)
        assertEquals(2, events[1].curvePoints.size)
        assertEquals(0L, events[1].curvePoints[0].offsetMs)
        assertEquals(0.40f, events[1].curvePoints[0].intensity, 0.001f)
        assertEquals(200L, events[1].curvePoints[1].offsetMs)
        assertEquals(0.85f, events[1].curvePoints[1].intensity, 0.001f)
    }

    @Test
    fun buildsBasicEnvelopeSpecRespectingHardwareConstraintsAndEndingAtZero() {
        val transient = OfficialVibrationEvent(
            timeMs = 100L,
            durationMs = 0L,
            isContinuous = false,
            intensity = 0.8f,
            sharpness = 0.7f,
        )
        val caps = OfficialVibrationEnvelopeCapabilities(
            maxSize = 4,
            minControlPointDurationMillis = 20L,
            maxControlPointDurationMillis = 150L,
            maxDurationMillis = 400L,
        )
        assertNull(buildOfficialVibrationEnvelopeSpec(transient, caps))
        assertNull(buildOfficialVibrationEnvelopeSpec(transient.copy(isContinuous = true), caps.copy(maxSize = 1)))

        val denseCurve = OfficialVibrationEvent(
            timeMs = 0L,
            durationMs = 500L,
            isContinuous = true,
            intensity = 0.9f,
            sharpness = 0.6f,
            curvePoints = listOf(
                OfficialVibrationCurvePoint(0L, 0.2f, 0.3f),
                OfficialVibrationCurvePoint(100L, 0.5f, 0.4f),
                OfficialVibrationCurvePoint(200L, 0.9f, 0.7f),
                OfficialVibrationCurvePoint(300L, 0.6f, 0.5f),
                OfficialVibrationCurvePoint(400L, 0.4f, 0.4f),
            ),
        )
        val spec = buildOfficialVibrationEnvelopeSpec(denseCurve, caps)
        assertNotNull(spec)
        assertTrue(spec.points.size <= caps.maxSize)
        assertEquals(0f, spec.points.last().intensity, 0.0001f)
        assertTrue(spec.points.all { it.durationMs in caps.minControlPointDurationMillis..caps.maxControlPointDurationMillis })
        assertTrue(spec.points.sumOf { it.durationMs } <= caps.maxDurationMillis)
    }

    @Test
    fun returnsEmptyForInvalidJsonOrZeroIntensity() {
        assertTrue(parseOfficialVibrationTimeline("not json").isEmpty())
        assertTrue(parseOfficialVibrationTimeline("").isEmpty())
        val zeroIntensity = """
            {
              "Pattern": [
                {
                  "Event": {
                    "Time": 1.0,
                    "EventType": "HapticTransient",
                    "EventParameters": [
                      { "ParameterID": "HapticIntensity", "ParameterValue": 0.0 }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
        assertTrue(parseOfficialVibrationTimeline(zeroIntensity).isEmpty())
    }

    @Test
    fun cursorSkipsPassedEventsOnSeekAndPreventsPausedPlaybackTriggers() {
        val timeline = listOf(
            OfficialVibrationEvent(timeMs = 1000L, durationMs = 0L, isContinuous = false, intensity = 0.5f, sharpness = 0.5f),
            OfficialVibrationEvent(timeMs = 1020L, durationMs = 0L, isContinuous = false, intensity = 0.9f, sharpness = 0.6f),
            OfficialVibrationEvent(timeMs = 3000L, durationMs = 200L, isContinuous = true, intensity = 0.7f, sharpness = 0.4f),
        )
        val cursor = OfficialVibrationTimelineCursor(timeline)

        assertNull(cursor.nextEventOrNull(positionMs = 1000L, isPlaying = false))
        assertNull(cursor.nextEventOrNull(positionMs = 500L, isPlaying = true))

        val picked = cursor.nextEventOrNull(positionMs = 1050L, isPlaying = true)
        assertNotNull(picked)
        assertEquals(0.9f, picked.intensity, 0.001f)

        // Forward jump skips without bursting
        assertEquals(OfficialVibrationCursorStep.Seeked, cursor.step(positionMs = 3500L, isPlaying = true))
        // Backward seek repositions without bursting old event
        assertEquals(OfficialVibrationCursorStep.Seeked, cursor.step(positionMs = 2900L, isPlaying = true))
        val afterSeek = assertIs<OfficialVibrationCursorStep.Trigger>(
            cursor.step(positionMs = 3020L, isPlaying = true),
        )
        assertEquals(3000L, afterSeek.event.timeMs)
    }

    @Test
    fun buildsApi26To35WaveformSpecPreservingContourAndCappingSegments() {
        val transient = OfficialVibrationEvent(
            timeMs = 0L,
            durationMs = 0L,
            isContinuous = false,
            intensity = 0.8f,
            sharpness = 0.6f,
        )
        assertNull(buildOfficialVibrationWaveformSpec(transient))

        val flatNoCurve = transient.copy(isContinuous = true, durationMs = 300L)
        assertNull(buildOfficialVibrationWaveformSpec(flatNoCurve))

        val curved = OfficialVibrationEvent(
            timeMs = 0L,
            durationMs = 450L,
            isContinuous = true,
            intensity = 0.9f,
            sharpness = 0.5f,
            curvePoints = listOf(
                OfficialVibrationCurvePoint(0L, 0.2f, 0.3f),
                OfficialVibrationCurvePoint(150L, 0.9f, 0.7f),
                OfficialVibrationCurvePoint(300L, 0.3f, 0.4f),
            ),
        )
        val waveform = buildOfficialVibrationWaveformSpec(curved)
        assertNotNull(waveform)
        assertEquals(waveform.timings.size, waveform.amplitudes.size)
        assertTrue(waveform.timings.size >= 2)
        assertTrue(waveform.timings.sum() <= 450L)
        assertTrue(waveform.amplitudes.all { it in 0..255 })
        assertTrue(waveform.amplitudes.max() > waveform.amplitudes.min())

        // 超密曲线应被安全降采样，不超过 64 段
        val densePoints = List(120) { index ->
            OfficialVibrationCurvePoint(
                offsetMs = index * 20L,
                intensity = if (index % 2 == 0) 0.25f else 0.85f,
                sharpness = 0.5f,
            )
        }
        val denseWaveform = buildOfficialVibrationWaveformSpec(
            curved.copy(durationMs = 2400L, curvePoints = densePoints),
        )
        assertNotNull(denseWaveform)
        assertTrue(denseWaveform.timings.size <= 65)
    }

    @Test
    fun resolvesTransientPrimitivesBySharpnessAndFallsBackCleanly() {
        val allPrimitives = setOf(
            VibrationEffect.Composition.PRIMITIVE_TICK,
            VibrationEffect.Composition.PRIMITIVE_CLICK,
            VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
            VibrationEffect.Composition.PRIMITIVE_THUD,
        )
        val sharpEvent = OfficialVibrationEvent(0L, 0L, isContinuous = false, intensity = 0.75f, sharpness = 0.85f)
        val midEvent = OfficialVibrationEvent(0L, 0L, isContinuous = false, intensity = 0.75f, sharpness = 0.50f)
        val lowEvent = OfficialVibrationEvent(0L, 0L, isContinuous = false, intensity = 0.75f, sharpness = 0.15f)

        val sharpStep = assertNotNull(resolveOfficialVibrationTransientPrimitive(sharpEvent, allPrimitives))
        val midStep = assertNotNull(resolveOfficialVibrationTransientPrimitive(midEvent, allPrimitives))
        val lowStep = assertNotNull(resolveOfficialVibrationTransientPrimitive(lowEvent, allPrimitives))

        assertEquals(VibrationEffect.Composition.PRIMITIVE_TICK, sharpStep.primitiveId)
        assertEquals(VibrationEffect.Composition.PRIMITIVE_CLICK, midStep.primitiveId)
        assertEquals(VibrationEffect.Composition.PRIMITIVE_THUD, lowStep.primitiveId)
        assertEquals(0.75f, sharpStep.scale, 0.001f)

        // 连续事件与空原语集合返回 null
        assertNull(resolveOfficialVibrationTransientPrimitive(sharpEvent.copy(isContinuous = true), allPrimitives))
        assertNull(resolveOfficialVibrationTransientPrimitive(sharpEvent, emptySet()))
    }
}
