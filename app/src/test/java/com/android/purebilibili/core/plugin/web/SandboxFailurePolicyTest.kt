package com.android.purebilibili.core.plugin.web

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SandboxFailurePolicyTest {

    @Test
    fun singleTimeoutDoesNotPauseAllAndHealthyResponseResetsStreak() {
        val policy = SandboxFailurePolicy(maxConsecutiveDisconnects = 2, maxConsecutiveTimeoutsPerOwner = 2)

        assertFalse(policy.recordTimeout(generation = 1L, ownerId = "ext.slow"))
        assertFalse(policy.recordTimeout(generation = 1L, ownerId = "ext.other"))

        policy.recordHealthyResponse(generation = 1L, ownerId = "ext.slow")
        assertFalse(policy.recordTimeout(generation = 1L, ownerId = "ext.slow"))
        assertTrue(policy.recordTimeout(generation = 1L, ownerId = "ext.slow"))
    }

    @Test
    fun repeatedDisconnectsTriggerGlobalPauseUntilGenerationChanges() {
        val policy = SandboxFailurePolicy(maxConsecutiveDisconnects = 2, maxConsecutiveTimeoutsPerOwner = 2)

        assertFalse(policy.recordDisconnect(generation = 1L, soleOwnerId = "ext.crash"))
        assertTrue(policy.recordDisconnect(generation = 1L, soleOwnerId = null))

        // After user resumes (new safety generation), state starts clean.
        assertFalse(policy.recordDisconnect(generation = 2L, soleOwnerId = "ext.crash"))
    }
}
