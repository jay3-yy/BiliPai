package com.android.purebilibili.core.push.official

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.android.purebilibili.EXTRA_PENDING_NAVIGATION_ROUTE
import com.android.purebilibili.MainActivity
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.navigation.ScreenRoutes
import com.xiaomi.mipush.sdk.MiPushMessage

/** 通知点击：把推送 extra 里的 scheme 交给 MainActivity 深链处理；私信链接直接给 Chat 路由。 */
internal object OfficialPushClickRouter {
    private const val TAG = "OfficialPushClick"
    private val LINK_KEYS = listOf("scheme", "url", "deeplink")

    fun open(context: Context, message: MiPushMessage?) {
        open(context, message?.extra.orEmpty())
    }

    fun open(context: Context, extra: Map<String, String?>) {
        Logger.i(TAG, "notification click extra=$extra")
        val link = LINK_KEYS.firstNotNullOfOrNull { key ->
            extra[key]?.trim()?.takeIf { it.isNotEmpty() }
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val chatTarget = link?.let(::resolveChatTarget)
            when {
                chatTarget != null -> putExtra(EXTRA_PENDING_NAVIGATION_ROUTE, chatTarget.route)
                link != null -> {
                    action = Intent.ACTION_VIEW
                    data = Uri.parse(link)
                }
            }
        }
        Logger.i(TAG, "open link=$link")
        runCatching { context.startActivity(intent) }
            .onFailure { Logger.w(TAG, "open notification target failed: link=$link", it) }
    }

    private data class ChatTarget(val route: String)

    /** bilibili://im/conversation?reciveid=…&conversation_type=1、bilibili://im/chat/personal/{mid} -> Chat 页；其它 im 链接 -> 收件箱。 */
    private fun resolveChatTarget(link: String): ChatTarget? {
        val uri = runCatching { Uri.parse(link) }.getOrNull() ?: return null
        if (uri.scheme?.lowercase() !in setOf("bilibili", "bili") || uri.host != "im") return null
        val segments = uri.pathSegments
        val talkerId = when {
            segments.firstOrNull() == "conversation" -> uri.getQueryParameter("reciveid")?.toLongOrNull()
            segments.size >= 3 && segments[0] == "chat" && segments[1] == "personal" -> segments[2].toLongOrNull()
            else -> null
        }?.takeIf { it > 0L } ?: return ChatTarget(ScreenRoutes.Inbox.route)
        val sessionType = uri.getQueryParameter("conversation_type")?.toIntOrNull()?.takeIf { it > 0 } ?: 1
        val name = uri.getQueryParameter("name").orEmpty()
        return ChatTarget(ScreenRoutes.Chat.createRoute(talkerId = talkerId, sessionType = sessionType, userName = name))
    }
}
