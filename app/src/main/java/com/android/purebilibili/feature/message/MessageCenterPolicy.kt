package com.android.purebilibili.feature.message

import com.android.purebilibili.data.model.response.MessageFeedUnreadData
import com.android.purebilibili.data.model.response.MessageUnreadData
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

data class MessageCenterTopItem(
    val title: String,
    val unreadCount: Int,
    val destination: MessageCenterDestination
)

data class MessageSessionCategoryItem(
    val category: MessageSessionCategory,
    val unreadCount: Int
)

enum class MessageCenterDestination {
    ReplyMe,
    AtMe,
    LikeMe,
    SystemNotice
}

enum class MessageSessionCategory(
    private val defaultTitle: String,
    val titleRes: Int,
    val apiSessionType: Int
) {
    All("全部", R.string.w14_all, 4),
    Follow("关注", R.string.w14_msg_tab_follow, 9),
    Unfollow("未关注", R.string.w14_msg_tab_unfollow, 2),
    Stranger("陌生人", R.string.w14_msg_tab_stranger, 8),
    Group("粉丝团", R.string.w14_msg_tab_group, 3),
    Dustbin("拦截", R.string.w14_msg_tab_dustbin, 5),
    System("系统", R.string.w14_msg_tab_system, 7);

    val title: String
        get() = localizedString(titleRes, defaultTitle)
}

fun totalPrivateUnreadCount(unreadData: MessageUnreadData?): Int {
    if (unreadData == null) return 0
    return unreadData.follow_unread +
        unreadData.unfollow_unread +
        unreadData.dustbin_unread +
        unreadData.custom_unread
}

fun totalMessageUnreadCount(
    unreadData: MessageUnreadData?,
    feedUnread: MessageFeedUnreadData?
): Int {
    val feedUnreadCount = if (feedUnread == null) {
        0
    } else {
        feedUnread.reply + feedUnread.at + feedUnread.like + feedUnread.sysMsg
    }
    return totalPrivateUnreadCount(unreadData) + feedUnreadCount
}

fun buildMessageCenterTopItems(feedUnread: MessageFeedUnreadData?): List<MessageCenterTopItem> {
    return listOf(
        MessageCenterTopItem(
            title = localizedString(R.string.w14_msg_reply_me, "回复我的"),
            unreadCount = feedUnread?.reply ?: 0,
            destination = MessageCenterDestination.ReplyMe
        ),
        MessageCenterTopItem(
            title = localizedString(R.string.w14_msg_at_me, "@我"),
            unreadCount = feedUnread?.at ?: 0,
            destination = MessageCenterDestination.AtMe
        ),
        MessageCenterTopItem(
            title = localizedString(R.string.w14_msg_like_me, "收到的赞"),
            unreadCount = feedUnread?.like ?: 0,
            destination = MessageCenterDestination.LikeMe
        ),
        MessageCenterTopItem(
            title = localizedString(R.string.w14_msg_sys_notice, "系统通知"),
            unreadCount = feedUnread?.sysMsg ?: 0,
            destination = MessageCenterDestination.SystemNotice
        )
    )
}

fun buildMessageSessionCategoryItems(unreadData: MessageUnreadData?): List<MessageSessionCategoryItem> {
    return MessageSessionCategory.values().map { category ->
        MessageSessionCategoryItem(
            category = category,
            unreadCount = unreadCountForCategory(category, unreadData)
        )
    }
}

fun unreadCountForCategory(
    category: MessageSessionCategory,
    unreadData: MessageUnreadData?
): Int {
    if (unreadData == null) return 0
    return when (category) {
        MessageSessionCategory.All -> totalPrivateUnreadCount(unreadData)
        MessageSessionCategory.Follow -> unreadData.follow_unread
        MessageSessionCategory.Unfollow,
        MessageSessionCategory.Stranger -> unreadData.unfollow_unread
        MessageSessionCategory.Group -> 0
        MessageSessionCategory.Dustbin -> unreadData.dustbin_unread
        MessageSessionCategory.System -> unreadData.custom_unread
    }
}
