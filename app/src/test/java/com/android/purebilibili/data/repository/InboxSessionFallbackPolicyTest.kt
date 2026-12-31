package com.android.purebilibili.data.repository

import com.android.purebilibili.core.network.grpc.BiliGrpcException
import com.android.purebilibili.data.model.response.SessionAccountInfo
import com.android.purebilibili.data.model.response.SessionItem
import com.android.purebilibili.data.model.response.SessionListData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InboxSessionFallbackPolicyTest {

    @Test
    fun primaryInboxGrpcMinus101_fallsBackToWebSessions() {
        val authError = BiliGrpcException(httpCode = 200, grpcStatus = "2", grpcMessage = "-101")

        assertTrue(MessageImRepository.shouldFallbackInboxSessionsToWeb(authError, pageType = 1))
        assertFalse(MessageImRepository.shouldFallbackInboxSessionsToWeb(authError, pageType = 2))
        assertFalse(MessageImRepository.shouldFallbackInboxSessionsToWeb(IllegalStateException("other"), pageType = 1))
    }

    @Test
    fun formatInboxSessionError_mapsGrpcMinus101ToLoginPrompt() {
        val authError = BiliGrpcException(httpCode = 200, grpcStatus = "2", grpcMessage = "-101")

        assertEquals("请先登录", MessageImRepository.formatInboxSessionError(authError))
    }

    @Test
    fun mapWebSessionsToImPage_preservesIdentityUnreadAndPagination() {
        val data = SessionListData(
            has_more = 1,
            session_list = listOf(
                SessionItem(
                    talker_id = 12345L,
                    session_type = 1,
                    unread_count = 120,
                    account_info = SessionAccountInfo(name = "测试UP"),
                ),
            ),
        )

        val page = MessageImRepository.mapWebSessionsToImPage(data)

        assertTrue(page.hasMore)
        assertEquals(1, page.sessions.size)
        val entry = page.sessions.first()
        assertEquals("web_1_12345", entry.key)
        assertEquals("99+", entry.unreadLabel)
        assertTrue(entry.isPrivate)
        assertEquals(12345L, entry.profileMid)
    }
}
