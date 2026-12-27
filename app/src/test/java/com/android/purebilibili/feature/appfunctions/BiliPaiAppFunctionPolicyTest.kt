package com.android.purebilibili.feature.appfunctions

import com.android.purebilibili.data.model.response.TimelineDay
import com.android.purebilibili.data.model.response.TimelineEpisode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BiliPaiAppFunctionPolicyTest {

    @Test
    fun parsesValidAndInvalidFunctionRequests() {
        val search = parseBiliPaiAppFunctionRequest(APP_FUNCTION_SEARCH_CONTENT, "  鬼畜教程  ")
        assertEquals(AppFunctionParseResult.Valid(BiliPaiAppFunctionAction.SearchContent("鬼畜教程")), search)

        val missingQuery = parseBiliPaiAppFunctionRequest(APP_FUNCTION_SEARCH_CONTENT, "   ")
        assertTrue(missingQuery is AppFunctionParseResult.InvalidArgument)

        val unknown = parseBiliPaiAppFunctionRequest("com.example.other", null)
        assertTrue(unknown is AppFunctionParseResult.UnknownFunction)

        assertEquals(
            AppFunctionParseResult.Valid(BiliPaiAppFunctionAction.OpenWatchLater),
            parseBiliPaiAppFunctionRequest(APP_FUNCTION_OPEN_WATCH_LATER, null),
        )
        assertEquals(
            AppFunctionParseResult.Valid(BiliPaiAppFunctionAction.ResumeBackgroundAudio),
            parseBiliPaiAppFunctionRequest(APP_FUNCTION_RESUME_AUDIO, null),
        )
        assertEquals(
            AppFunctionParseResult.Valid(BiliPaiAppFunctionAction.QueryTodayBangumi),
            parseBiliPaiAppFunctionRequest(APP_FUNCTION_QUERY_TODAY_BANGUMI, null),
        )
    }

    @Test
    fun formatsTodayBangumiSummaryPreferringIsTodayDay() {
        val days = listOf(
            TimelineDay(
                isToday = 0,
                episodes = listOf(TimelineEpisode(title = "昨日番", pubTime = "20:00", pubIndex = "第1话")),
            ),
            TimelineDay(
                isToday = 1,
                episodes = listOf(
                    TimelineEpisode(title = "今日新番A", pubTime = "22:00", pubIndex = "第8话"),
                    TimelineEpisode(title = "今日新番B", pubTime = "", pubIndex = "第3话"),
                ),
            ),
        )
        val items = formatTodayBangumiSummaryItems(days, maxItems = 5)
        assertEquals(listOf("22:00 · 今日新番A · 第8话", "今日新番B · 第3话"), items)
    }

    @Test
    fun separatesCallerCancelFromExecutionTimeoutAndPrivacyDenied() {
        val timeoutException = runBlocking {
            runCatching {
                withTimeout(1L) { kotlinx.coroutines.delay(50L) }
            }.exceptionOrNull()!!
        }
        assertTrue(timeoutException is TimeoutCancellationException)
        assertEquals(
            AppFunctionFailureKind.TIMED_OUT,
            classifyAppFunctionFailure(timeoutException, callerCanceled = false),
        )
        assertEquals(
            AppFunctionFailureKind.CANCELLED_BY_CALLER,
            classifyAppFunctionFailure(CancellationException("canceled"), callerCanceled = true),
        )
        assertEquals(
            AppFunctionFailureKind.PRIVACY_DENIED,
            classifyAppFunctionFailure(SecurityException("locked"), callerCanceled = false),
        )
        assertFalse(validateAppFunctionCallerPackage(""))
        assertTrue(validateAppFunctionCallerPackage("com.google.android.googlequicksearchbox"))
    }

    @Test
    fun midQueryPrivacyLockOrCancellationBlocksResultDelivery() {
        assertEquals(
            AppFunctionDeliveryGate.PRIVACY_DENIED,
            evaluateAppFunctionDeliveryGate(false, true, false, sameAccountSession = false),
        )
        // 稍后再看查询途中隐私锁开启 -> 拒绝回传
        assertEquals(
            AppFunctionDeliveryGate.PRIVACY_DENIED,
            evaluateAppFunctionDeliveryGate(
                callerCanceled = false,
                requiresPrivacyCheck = BiliPaiAppFunctionAction.OpenWatchLater.requiresPrivacyCheck,
                privacyProtectedNow = true,
            ),
        )
        // 公开今日番剧不受隐私锁拦截
        assertEquals(
            AppFunctionDeliveryGate.DELIVER,
            evaluateAppFunctionDeliveryGate(
                callerCanceled = false,
                requiresPrivacyCheck = BiliPaiAppFunctionAction.QueryTodayBangumi.requiresPrivacyCheck,
                privacyProtectedNow = true,
            ),
        )
        // 系统取消后拒绝过期回传
        assertEquals(
            AppFunctionDeliveryGate.CANCELLED,
            evaluateAppFunctionDeliveryGate(
                callerCanceled = true,
                requiresPrivacyCheck = false,
                privacyProtectedNow = false,
            ),
        )
    }

    @Test
    fun singleShotDispatcherCompletesExactlyOnce() {
        var resultCalls = 0
        var errorCalls = 0
        val dispatcher = SingleShotAppFunctionDispatcher<String, String>(
            onResult = { resultCalls += 1 },
            onError = { errorCalls += 1 },
        )
        assertTrue(dispatcher.deliverResult("ok"))
        assertFalse(dispatcher.deliverResult("second"))
        assertFalse(dispatcher.deliverError("late error"))
        assertEquals(1, resultCalls)
        assertEquals(0, errorCalls)
    }

    @Test
    fun watchLaterAndResumeAudioSeparateUiActionFromPreviewAndPlaybackState() {
        val failedPreview = buildWatchLaterFunctionOutcome(
            isLoggedIn = true,
            previewResult = Result.failure(RuntimeException("network")),
        )
        assertTrue(failedPreview.pageOpened)
        assertEquals("failed", failedPreview.previewStatus)

        val emptyPreview = buildWatchLaterFunctionOutcome(
            isLoggedIn = true,
            previewResult = Result.success(emptyList()),
        )
        assertEquals("empty", emptyPreview.previewStatus)

        val dispatched = buildResumeAudioFunctionOutcome(title = "播客单集", isPlayingNow = false)
        assertEquals("play_dispatched", dispatched.playbackState)

        val playing = buildResumeAudioFunctionOutcome(title = "播客单集", isPlayingNow = true)
        assertEquals("playing", playing.playbackState)
    }
}
