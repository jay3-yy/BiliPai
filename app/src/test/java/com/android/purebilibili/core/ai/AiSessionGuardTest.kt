package com.android.purebilibili.core.ai

import com.android.purebilibili.core.store.AccountSessionIdentity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class AiSessionGuardTest {

    private fun baseSnapshot(
        sessionRestored: Boolean = true,
        mid: Long? = 1001L,
        generation: Long = 1L,
        dataAccountScope: String = "scope-a",
        configRevision: Long = 3L,
        endpoint: String = AiModelProvider.DEEPSEEK.endpoint,
        pluginEnabled: Boolean = true,
        pluginEnableGeneration: Long = 2L,
        consentGranted: Boolean = true,
        consentVersion: Long = 1L,
        keyClearEpoch: Long = 0L,
    ) = AiTaskSessionSnapshot(
        sessionRestored = sessionRestored,
        accountIdentity = AccountSessionIdentity(mid = mid, generation = generation),
        dataAccountScope = dataAccountScope,
        configRevision = configRevision,
        endpoint = endpoint,
        pluginEnabled = pluginEnabled,
        pluginEnableGeneration = pluginEnableGeneration,
        consentGranted = consentGranted,
        consentVersion = consentVersion,
        keyClearEpoch = keyClearEpoch,
    )

    @Test
    fun validMatchingSnapshotPassesValidation() {
        val snap = baseSnapshot()
        val lease = AiTaskLease(taskId = 1L, scene = AiSceneId.VIDEO_COMPANION, snapshot = snap)
        assertNull(validateAiTaskLease(lease, snap))
    }

    @Test
    fun unRestoredSessionIsRejectedEvenForGuest() {
        val snap = baseSnapshot(sessionRestored = false, mid = null, generation = 0L)
        val lease = AiTaskLease(taskId = 1L, scene = AiSceneId.VIDEO_COMPANION, snapshot = snap)
        assertEquals(
            AiSessionInvalidationReason.SESSION_NOT_RESTORED,
            validateAiTaskLease(lease, snap),
        )
    }

    @Test
    fun accountSwitchABATriggersInvalidationViaGeneration() {
        val before = baseSnapshot(mid = 1001L, generation = 1L)
        val afterABA = baseSnapshot(mid = 1001L, generation = 3L)
        val lease = AiTaskLease(taskId = 2L, scene = AiSceneId.VIDEO_COMPANION, snapshot = before)
        assertEquals(
            AiSessionInvalidationReason.ACCOUNT_CHANGED,
            validateAiTaskLease(lease, afterABA),
        )
    }

    @Test
    fun credentialChangeSameAccountInvalidatesViaDataScope() {
        val before = baseSnapshot(dataAccountScope = "scope-v1")
        val after = baseSnapshot(dataAccountScope = "scope-v2")
        val lease = AiTaskLease(taskId = 3L, scene = AiSceneId.VIDEO_COMPANION, snapshot = before)
        assertEquals(
            AiSessionInvalidationReason.DATA_SCOPE_CHANGED,
            validateAiTaskLease(lease, after),
        )
    }

    @Test
    fun disableAndReenablePluginInvalidatesOldConfirmation() {
        val before = baseSnapshot(pluginEnabled = true, pluginEnableGeneration = 4L)
        val reenabled = baseSnapshot(pluginEnabled = true, pluginEnableGeneration = 6L)
        val lease = AiTaskLease(taskId = 4L, scene = AiSceneId.VIDEO_COMPANION, snapshot = before)
        assertEquals(
            AiSessionInvalidationReason.PLUGIN_DISABLED_OR_TOGGLED,
            validateAiTaskLease(lease, reenabled),
        )
    }

    @Test
    fun endpointChangeAndKeyClearInvalidateLease() {
        val before = baseSnapshot(endpoint = AiModelProvider.DEEPSEEK.endpoint, keyClearEpoch = 0L)
        val lease = AiTaskLease(taskId = 5L, scene = AiSceneId.VIDEO_COMPANION, snapshot = before)

        assertEquals(
            AiSessionInvalidationReason.ENDPOINT_CHANGED,
            validateAiTaskLease(lease, before.copy(endpoint = AiModelProvider.OPEN_AI.endpoint)),
        )
        assertEquals(
            AiSessionInvalidationReason.KEY_CLEARED,
            validateAiTaskLease(lease, before.copy(keyClearEpoch = 1L)),
        )
    }

    @Test
    fun riskControl412AndMinus352AreSeparatedFromRateLimit429() {
        assertEquals(AiRequestErrorKind.RISK_CONTROL, classifyAiRequestError(AiHttpError(412)))
        assertEquals(AiRequestErrorKind.RISK_CONTROL, classifyAiRequestError(AiHttpError(200, businessCode = -352)))
        assertEquals(AiRequestErrorKind.RATE_LIMIT, classifyAiRequestError(AiHttpError(429)))
    }

    @Test
    fun inputBudgetRejectsOversizedPromptBeforeSending() {
        val oversized = listOf(AiChatMessage("user", "a".repeat(200)))
        assertFailsWith<AiBudgetExceededException> {
            validateAiInputBudget(oversized, AiTextBudget(maxInputChars = 100))
        }
    }
}
