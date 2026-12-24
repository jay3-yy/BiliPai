package com.android.purebilibili.core.util

import java.io.EOFException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlin.test.Test
import kotlin.test.assertEquals

class ResultExtensionsUserFriendlyMessageTest {

    @Test
    fun `maps null or technical english exception messages to fallback without leaking null`() {
        assertEquals(
            "请稍后重试",
            RuntimeException().toUserFriendlyMessage("请稍后重试")
        )
        assertEquals(
            "请稍后重试",
            IllegalStateException("Unexpected end of stream").toUserFriendlyMessage("请稍后重试")
        )
    }

    @Test
    fun `maps common network and rate limit errors to user friendly chinese copy`() {
        assertEquals(
            "网络未连接，请检查网络设置",
            UnknownHostException("Unable to resolve host api.bilibili.com").toUserFriendlyMessage("fallback")
        )
        assertEquals(
            "网络请求超时，请稍后重试",
            SocketTimeoutException().toUserFriendlyMessage("fallback")
        )
        assertEquals(
            "网络连接已中断，请重试",
            EOFException().toUserFriendlyMessage("fallback")
        )
        assertEquals(
            "请求过于频繁，请稍后重试",
            RuntimeException("HTTP 412 Precondition Failed").toUserFriendlyMessage("fallback")
        )
    }

    @Test
    fun `preserves chinese business message and unwraps wrapped cause`() {
        assertEquals(
            "收藏夹名称已存在",
            IllegalStateException("收藏夹名称已存在").toUserFriendlyMessage("fallback")
        )
        assertEquals(
            "网络请求超时，请稍后重试",
            RuntimeException("wrapper", SocketTimeoutException()).toUserFriendlyMessage("fallback")
        )
    }
}
