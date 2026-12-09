package com.android.purebilibili.core.util

import android.app.ApplicationExitInfo
import com.android.purebilibili.core.performance.isAbnormalProcessExitReason
import com.android.purebilibili.core.performance.isAppUpdateProcessReplacement
import com.android.purebilibili.core.performance.ProcessExitCandidate
import com.android.purebilibili.core.performance.selectLatestAbnormalMainProcessExitIndex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CrashSnapshotPolicyTest {
    @Test
    fun `snapshot policy covers process exits unavailable to uncaught handler`() {
        assertTrue(isAbnormalProcessExitReason(ApplicationExitInfo.REASON_CRASH_NATIVE))
        assertTrue(isAbnormalProcessExitReason(ApplicationExitInfo.REASON_ANR))
        assertTrue(isAbnormalProcessExitReason(ApplicationExitInfo.REASON_LOW_MEMORY))
        assertTrue(isAbnormalProcessExitReason(ApplicationExitInfo.REASON_SIGNALED))
        assertFalse(isAbnormalProcessExitReason(ApplicationExitInfo.REASON_USER_REQUESTED))
        assertFalse(isAbnormalProcessExitReason(ApplicationExitInfo.REASON_USER_STOPPED))
    }

    @Test
    fun `latest normal exit does not resurrect an older crash`() {
        assertNull(selectLatestAbnormalMainProcessExitIndex(listOf(
            ProcessExitCandidate("app", 100L, ApplicationExitInfo.REASON_CRASH),
            ProcessExitCandidate("app", 200L, ApplicationExitInfo.REASON_USER_REQUESTED),
        ), "app"))
    }

    @Test
    fun `latest main process exit is selected regardless of ordering or child crashes`() {
        assertEquals(2, selectLatestAbnormalMainProcessExitIndex(listOf(
            ProcessExitCandidate("app", 100L, ApplicationExitInfo.REASON_CRASH),
            ProcessExitCandidate("app:worker", 300L, ApplicationExitInfo.REASON_CRASH_NATIVE),
            ProcessExitCandidate("app", 200L, ApplicationExitInfo.REASON_SIGNALED),
        ), "app"))
        assertNull(selectLatestAbnormalMainProcessExitIndex(listOf(
            ProcessExitCandidate("app:worker", 300L, ApplicationExitInfo.REASON_CRASH_NATIVE),
        ), "app"))
        assertNull(selectLatestAbnormalMainProcessExitIndex(emptyList(), "app"))
    }

    @Test
    fun `version change treats installer sigkill as an update rather than a crash`() {
        assertTrue(isAppUpdateProcessReplacement(
            reason = ApplicationExitInfo.REASON_SIGNALED,
            status = 9,
            exitTimestampMillis = 5_000L,
            currentVersionCode = 120,
            exitedVersionCode = 119,
            updateInstallStartedAtMillis = 0L,
        ))
    }

    @Test
    fun `in-app install window treats same-version sigkill as an update`() {
        assertTrue(isAppUpdateProcessReplacement(
            reason = ApplicationExitInfo.REASON_SIGNALED,
            status = 9,
            exitTimestampMillis = 2_000L,
            currentVersionCode = 120,
            exitedVersionCode = 120,
            updateInstallStartedAtMillis = 1_000L,
        ))
    }

    @Test
    fun `sigkill outside the install window stays reportable`() {
        assertFalse(isAppUpdateProcessReplacement(
            reason = ApplicationExitInfo.REASON_SIGNALED,
            status = 9,
            exitTimestampMillis = 31 * 60_000L,
            currentVersionCode = 120,
            exitedVersionCode = 120,
            updateInstallStartedAtMillis = 1_000L,
        ))
    }

    @Test
    fun `real crashes and non-kill signals stay reportable across an update`() {
        assertFalse(isAppUpdateProcessReplacement(
            reason = ApplicationExitInfo.REASON_CRASH,
            status = 0,
            exitTimestampMillis = 2_000L,
            currentVersionCode = 120,
            exitedVersionCode = 119,
            updateInstallStartedAtMillis = 1_000L,
        ))
        assertFalse(isAppUpdateProcessReplacement(
            reason = ApplicationExitInfo.REASON_CRASH_NATIVE,
            status = 0,
            exitTimestampMillis = 2_000L,
            currentVersionCode = 120,
            exitedVersionCode = 119,
            updateInstallStartedAtMillis = 1_000L,
        ))
        assertFalse(isAppUpdateProcessReplacement(
            reason = ApplicationExitInfo.REASON_ANR,
            status = 0,
            exitTimestampMillis = 2_000L,
            currentVersionCode = 120,
            exitedVersionCode = 119,
            updateInstallStartedAtMillis = 1_000L,
        ))
        assertFalse(isAppUpdateProcessReplacement(
            reason = ApplicationExitInfo.REASON_SIGNALED,
            status = 11,
            exitTimestampMillis = 2_000L,
            currentVersionCode = 120,
            exitedVersionCode = 119,
            updateInstallStartedAtMillis = 1_000L,
        ))
    }

    @Test
    fun `package installer description is an update even without a version delta`() {
        assertTrue(isAppUpdateProcessReplacement(
            reason = ApplicationExitInfo.REASON_SIGNALED,
            status = 9,
            exitTimestampMillis = 2_000L,
            currentVersionCode = 120,
            exitedVersionCode = 120,
            updateInstallStartedAtMillis = 0L,
            description = "installPackageLI",
        ))
        assertTrue(isAppUpdateProcessReplacement(
            reason = ApplicationExitInfo.REASON_PACKAGE_UPDATED,
            status = 0,
            exitTimestampMillis = 2_000L,
            currentVersionCode = 120,
            exitedVersionCode = 120,
            updateInstallStartedAtMillis = 0L,
        ))
    }
}
