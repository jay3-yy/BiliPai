package com.android.purebilibili.core.store

import org.junit.Test
import kotlin.test.assertEquals

class MessageBadgeNewMessageTest {
    @Test
    fun confirmedMessageRestoresCleanedBadgeWithoutTotalIncrease() {
        MessageBadgeCleanState.clean(100L)
        assertEquals(0, MessageBadgeCleanState.resolve(100L, 3))
        MessageBadgeCleanState.onNewMessage(100L)
        assertEquals(3, MessageBadgeCleanState.resolve(100L, 3))
    }

    @Test
    fun anotherAccountsMessageCannotRestoreCurrentBadge() {
        MessageBadgeCleanState.clean(200L)
        assertEquals(0, MessageBadgeCleanState.resolve(200L, 3))
        MessageBadgeCleanState.onNewMessage(100L)
        assertEquals(0, MessageBadgeCleanState.resolve(200L, 3))
    }

    @Test
    fun cleanEmitsSignalAndTracksCleanedAccountState() {
        val before = MessageBadgeCleanState.cleanEvents.value
        MessageBadgeCleanState.clean(300L)
        assertEquals(before + 1L, MessageBadgeCleanState.cleanEvents.value)
        kotlin.test.assertTrue(MessageBadgeCleanState.isCleaned(300L))
        kotlin.test.assertFalse(MessageBadgeCleanState.isCleaned(301L))
        MessageBadgeCleanState.onNewMessage(300L)
        kotlin.test.assertFalse(MessageBadgeCleanState.isCleaned(300L))
    }
}
