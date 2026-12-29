package com.android.purebilibili.core.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class AppBulletinControllerTest {
    @Test
    fun showReplacesPreviousActiveBulletinAndIgnoresStaleDismiss() {
        val controller = AppBulletinController()
        var firstDismissed = 0
        var secondDismissed = 0

        val firstId = controller.show(
            message = "已隐藏视频",
            actionLabel = "精细屏蔽",
            onDismiss = { firstDismissed++ },
        )
        val secondId = controller.show(
            message = "已添加到稍后再看",
            actionLabel = "去查看",
            onDismiss = { secondDismissed++ },
        )

        assertEquals(1, firstDismissed)
        assertEquals(0, secondDismissed)
        assertEquals(secondId, controller.current?.id)

        // 旧卡片退出清理时传入的旧 ID 不得误关已被顶替的新胶囊。
        controller.dismiss(id = firstId)
        assertNotNull(controller.current)
        assertEquals(secondId, controller.current?.id)

        controller.dismiss(id = secondId)
        assertNull(controller.current)
        assertEquals(1, secondDismissed)
    }

    @Test
    fun performActionClearsActiveSlotWithoutTriggeringOnDismiss() {
        val controller = AppBulletinController()
        var actionCount = 0
        var dismissCount = 0

        val id = controller.show(
            message = "已过滤视频",
            actionLabel = "精细屏蔽",
            onAction = { actionCount++ },
            onDismiss = { dismissCount++ },
        )

        controller.performAction(id)

        assertNull(controller.current)
        assertEquals(1, actionCount)
        assertEquals(0, dismissCount)
    }

    @Test
    fun compactBulletinKeepsCustomDurationForTapToDismiss() {
        val controller = AppBulletinController()

        val id = controller.show(
            message = "点赞成功",
            durationMs = 1_200L,
            compact = true,
        )

        assertEquals(1_200L, controller.current?.durationMs)
        assertEquals(true, controller.current?.compact)

        controller.dismiss(id)
        assertNull(controller.current)
    }

    @Test
    fun undoCountdownSecondsStepDownCleanlyWithoutFlashingZero() {
        assertEquals(5, resolveAppBulletinCountdownSeconds(durationMs = 5_000L, progressFraction = 1f))
        assertEquals(5, resolveAppBulletinCountdownSeconds(durationMs = 5_000L, progressFraction = 0.81f))
        assertEquals(4, resolveAppBulletinCountdownSeconds(durationMs = 5_000L, progressFraction = 0.80f))
        assertEquals(4, resolveAppBulletinCountdownSeconds(durationMs = 4_000L, progressFraction = 1f))
        assertEquals(3, resolveAppBulletinCountdownSeconds(durationMs = 4_000L, progressFraction = 0.75f))
        assertEquals(2, resolveAppBulletinCountdownSeconds(durationMs = 4_000L, progressFraction = 0.50f))
        assertEquals(1, resolveAppBulletinCountdownSeconds(durationMs = 4_000L, progressFraction = 0.25f))
        assertEquals(1, resolveAppBulletinCountdownSeconds(durationMs = 4_000L, progressFraction = 0.01f))
        assertEquals(0, resolveAppBulletinCountdownSeconds(durationMs = 0L, progressFraction = 1f))
    }
}
