package com.android.purebilibili.core.store

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLauncherIconDeferredSyncPolicyTest {

    @Test
    fun resolveLauncherIconSyncAction_defersWhileInForeground() {
        assertEquals(
            LauncherIconSyncAction.DEFER_TO_BACKGROUND,
            resolveLauncherIconSyncAction(
                aliasChangeNeeded = true,
                applyImmediately = false,
                isInBackground = false,
                hasActiveBackgroundWork = false,
            ),
        )
    }

    @Test
    fun resolveLauncherIconSyncAction_appliesInBackgroundWhenIdle() {
        assertEquals(
            LauncherIconSyncAction.APPLY_NOW,
            resolveLauncherIconSyncAction(
                aliasChangeNeeded = true,
                applyImmediately = false,
                isInBackground = true,
                hasActiveBackgroundWork = false,
            ),
        )
    }

    @Test
    fun resolveLauncherIconSyncAction_defersInBackgroundWhenPlaybackOrDownloadActive() {
        assertEquals(
            LauncherIconSyncAction.DEFER_TO_BACKGROUND,
            resolveLauncherIconSyncAction(
                aliasChangeNeeded = true,
                applyImmediately = false,
                isInBackground = true,
                hasActiveBackgroundWork = true,
            ),
        )
    }

    @Test
    fun resolveLauncherIconSyncAction_appliesImmediatelyWhenForcedAndNoOpsWhenUnchanged() {
        assertEquals(
            LauncherIconSyncAction.APPLY_NOW,
            resolveLauncherIconSyncAction(
                aliasChangeNeeded = true,
                applyImmediately = true,
                isInBackground = false,
                hasActiveBackgroundWork = true,
            ),
        )
        assertEquals(
            LauncherIconSyncAction.NO_OP,
            resolveLauncherIconSyncAction(
                aliasChangeNeeded = false,
                applyImmediately = true,
                isInBackground = true,
                hasActiveBackgroundWork = false,
            ),
        )
    }

    @Test
    fun shouldFlushPendingLauncherIconSync_requiresPendingFlagAndIdleBackground() {
        assertFalse(
            shouldFlushPendingLauncherIconSync(
                hasPendingAliasSync = false,
                hasPendingNightModeRefresh = false,
                isInBackground = true,
                hasActiveBackgroundWork = false,
            ),
        )
        assertFalse(
            shouldFlushPendingLauncherIconSync(
                hasPendingAliasSync = true,
                hasPendingNightModeRefresh = false,
                isInBackground = false,
                hasActiveBackgroundWork = false,
            ),
        )
        assertFalse(
            shouldFlushPendingLauncherIconSync(
                hasPendingAliasSync = true,
                hasPendingNightModeRefresh = false,
                isInBackground = true,
                hasActiveBackgroundWork = true,
            ),
        )
        assertTrue(
            shouldFlushPendingLauncherIconSync(
                hasPendingAliasSync = true,
                hasPendingNightModeRefresh = false,
                isInBackground = true,
                hasActiveBackgroundWork = false,
            ),
        )
        assertTrue(
            shouldFlushPendingLauncherIconSync(
                hasPendingAliasSync = false,
                hasPendingNightModeRefresh = true,
                isInBackground = true,
                hasActiveBackgroundWork = false,
            ),
        )
    }

    @Test
    fun shouldTreatDisabledAliasAsReinstall_ignoresDisabledTargetWhenSyncIsPending() {
        assertFalse(
            shouldTreatDisabledAliasAsReinstall(
                currentIconKey = "icon_headphone",
                isTargetAliasDisabled = true,
                hasPendingSync = true,
            ),
        )
        assertTrue(
            shouldTreatDisabledAliasAsReinstall(
                currentIconKey = "icon_headphone",
                isTargetAliasDisabled = true,
                hasPendingSync = false,
            ),
        )
        assertFalse(
            shouldTreatDisabledAliasAsReinstall(
                currentIconKey = DEFAULT_APP_ICON_KEY,
                isTargetAliasDisabled = true,
                hasPendingSync = false,
            ),
        )
        assertFalse(
            shouldTreatDisabledAliasAsReinstall(
                currentIconKey = BILIPAI_THEME_ICON_KEY,
                isTargetAliasDisabled = true,
                hasPendingSync = false,
            ),
        )
    }
}
