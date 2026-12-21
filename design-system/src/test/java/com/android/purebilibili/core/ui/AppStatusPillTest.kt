package com.android.purebilibili.core.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppStatusPillTest {

    @Test
    fun defaultDuration_staysOpenForLoadingAndExtendsWhenActionPresent() {
        assertEquals(0L, resolveDefaultStatusPillDurationMs(AppStatusPillKind.LOADING, hasAction = false))
        assertEquals(0L, resolveDefaultStatusPillDurationMs(AppStatusPillKind.LOADING, hasAction = true))
        val infoDuration = resolveDefaultStatusPillDurationMs(AppStatusPillKind.INFO, hasAction = false)
        val errorDuration = resolveDefaultStatusPillDurationMs(AppStatusPillKind.ERROR, hasAction = false)
        val actionDuration = resolveDefaultStatusPillDurationMs(AppStatusPillKind.SUCCESS, hasAction = true)

        assertTrue(errorDuration > infoDuration)
        assertTrue(actionDuration > errorDuration)
    }

    @Test
    fun swipeUpDismiss_triggersOnThresholdDistanceOrFastUpwardFlickOnly() {
        assertTrue(shouldDismissStatusPillOnSwipeUp(dragOffsetYPx = -32f, velocityYPxPerSec = 0f, dismissThresholdPx = 28f))
        assertTrue(shouldDismissStatusPillOnSwipeUp(dragOffsetYPx = -10f, velocityYPxPerSec = -800f, dismissThresholdPx = 28f))
        assertFalse(shouldDismissStatusPillOnSwipeUp(dragOffsetYPx = -10f, velocityYPxPerSec = -200f, dismissThresholdPx = 28f))
        assertFalse(shouldDismissStatusPillOnSwipeUp(dragOffsetYPx = 12f, velocityYPxPerSec = -900f, dismissThresholdPx = 28f))
        assertFalse(shouldDismissStatusPillOnSwipeUp(dragOffsetYPx = Float.NaN, velocityYPxPerSec = -900f, dismissThresholdPx = 28f))
    }

    @Test
    fun eventDefaultDuration_reflectsActionPresence() {
        val plain = AppStatusPillEvent(id = 1L, message = "已复制", kind = AppStatusPillKind.SUCCESS)
        val withAction = AppStatusPillEvent(
            id = 2L,
            message = "已标记不感兴趣",
            kind = AppStatusPillKind.INFO,
            action = AppStatusPillAction(label = "撤销", onClick = {}),
        )
        assertEquals(resolveDefaultStatusPillDurationMs(AppStatusPillKind.SUCCESS, hasAction = false), plain.durationMs)
        assertEquals(resolveDefaultStatusPillDurationMs(AppStatusPillKind.INFO, hasAction = true), withAction.durationMs)
        assertTrue(withAction.durationMs > plain.durationMs)
    }

    @Test
    fun inferKindFromMessage_mapsErrorWarningSuccessAndInfo() {
        assertEquals(AppStatusPillKind.ERROR, resolveStatusPillKindFromMessage("导出失败，请稍后重试"))
        assertEquals(AppStatusPillKind.ERROR, resolveStatusPillKindFromMessage("匯出失敗，請稍後重試"))
        assertEquals(AppStatusPillKind.ERROR, resolveStatusPillKindFromMessage("Network error"))
        assertEquals(AppStatusPillKind.WARNING, resolveStatusPillKindFromMessage("请先登录账号"))
        assertEquals(AppStatusPillKind.WARNING, resolveStatusPillKindFromMessage("請先登入帳號"))
        assertEquals(AppStatusPillKind.WARNING, resolveStatusPillKindFromMessage("内容不能为空"))
        assertEquals(AppStatusPillKind.SUCCESS, resolveStatusPillKindFromMessage("已复制到剪贴板"))
        assertEquals(AppStatusPillKind.SUCCESS, resolveStatusPillKindFromMessage("已複製到剪貼簿"))
        assertEquals(AppStatusPillKind.SUCCESS, resolveStatusPillKindFromMessage("已加入稍后再看"))
        assertEquals(AppStatusPillKind.INFO, resolveStatusPillKindFromMessage("正在连接投屏设备"))
    }

    @Test
    fun dismissCheck_guardsAgainstClosingNewerEvent() {
        assertFalse(shouldDismissActiveStatusPill(activeEventId = null, expectedEventId = null))
        assertTrue(shouldDismissActiveStatusPill(activeEventId = 5L, expectedEventId = null))
        assertTrue(shouldDismissActiveStatusPill(activeEventId = 5L, expectedEventId = 5L))
        assertFalse(shouldDismissActiveStatusPill(activeEventId = 6L, expectedEventId = 5L))
    }

    @Test
    fun hostRegistration_routesEventsToTopmostHostInLifoOrder() {
        val initial = AppStatusPillBus.hasActiveHost
        val rootHost = AppStatusPillBus.registerHost()
        assertTrue(AppStatusPillBus.hasActiveHost)
        assertTrue(AppStatusPillBus.isTopHost(rootHost))

        val modalHost = AppStatusPillBus.registerHost()
        assertFalse(AppStatusPillBus.isTopHost(rootHost))
        assertTrue(AppStatusPillBus.isTopHost(modalHost))

        // 分屏下切回左侧主窗焦点时，应把左侧宿主提升为当前路由目标，避免胶囊弹到右侧窗口。
        AppStatusPillBus.promoteHost(rootHost)
        assertTrue(AppStatusPillBus.isTopHost(rootHost))
        assertFalse(AppStatusPillBus.isTopHost(modalHost))

        AppStatusPillBus.unregisterHost(modalHost)
        assertTrue(AppStatusPillBus.isTopHost(rootHost))

        AppStatusPillBus.unregisterHost(rootHost)
        assertEquals(initial, AppStatusPillBus.hasActiveHost)
        AppStatusPillBus.unregisterHost(-999L)
        assertEquals(initial, AppStatusPillBus.hasActiveHost)
    }

    @Test
    fun handoffEvent_preservesRemainingDurationAndDropsNearlyFinishedPill() {
        val action = AppStatusPillAction(label = "撤销", onClick = {})
        val event = AppStatusPillEvent(
            id = 42L,
            message = "已添加直播屏蔽规则",
            kind = AppStatusPillKind.SUCCESS,
            action = action,
            durationMs = 3_600L,
        )

        val handoff = resolveStatusPillHandoffEvent(
            activeEvent = event,
            shownAtElapsedMs = 10_000L,
            nowElapsedMs = 10_120L,
        )
        assertEquals(event.copy(durationMs = 3_480L), handoff)

        val nearlyDone = resolveStatusPillHandoffEvent(
            activeEvent = event,
            shownAtElapsedMs = 10_000L,
            nowElapsedMs = 13_450L,
        )
        assertEquals(null, nearlyDone)

        val loading = AppStatusPillEvent(id = 43L, message = "保存中", kind = AppStatusPillKind.LOADING, durationMs = 0L)
        assertEquals(
            loading,
            resolveStatusPillHandoffEvent(activeEvent = loading, shownAtElapsedMs = 10_000L, nowElapsedMs = 20_000L),
        )
        assertEquals(
            null,
            resolveStatusPillHandoffEvent(activeEvent = null, shownAtElapsedMs = 10_000L, nowElapsedMs = 10_050L),
        )
    }
}
