package com.android.purebilibili.feature.privacy
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

data class PrivacyNavigationTarget(
    val routeBase: String,
    val seasonSeriesType: String? = null
)

enum class PrivacyAuthenticationReason(
    private val titleRes: Int,
    private val defaultTitle: String,
    private val subtitleRes: Int,
    private val defaultSubtitle: String,
) {
    OPEN_PRIVACY_CONTENT(
        titleRes = R.string.w15_priv_title,
        defaultTitle = "解锁隐私内容",
        subtitleRes = R.string.w15_priv_sub,
        defaultSubtitle = "使用指纹、人脸或锁屏密码继续",
    ),
    CHANGE_PRIVACY_LOCK(
        titleRes = R.string.privacy_lock_change_title,
        defaultTitle = "更改隐私验证设置",
        subtitleRes = R.string.w15_priv_sub,
        defaultSubtitle = "使用指纹、人脸或锁屏密码继续",
    );

    val title: String get() = localizedString(titleRes, defaultTitle)
    val subtitle: String get() = localizedString(subtitleRes, defaultSubtitle)
}

data class PrivacyAuthenticationRequest(
    val reason: PrivacyAuthenticationReason
)

sealed interface PrivacyAuthenticationResult {
    data object Success : PrivacyAuthenticationResult
    data class Failure(val message: String) : PrivacyAuthenticationResult
}

internal fun shouldRequirePrivacyAuthentication(
    privacyAuthenticationEnabled: Boolean,
    privacySessionUnlocked: Boolean,
    target: PrivacyNavigationTarget
): Boolean {
    return privacyAuthenticationEnabled &&
        !privacySessionUnlocked &&
        isPrivacyProtectedNavigationTarget(target)
}

internal fun isPrivacyProtectedNavigationTarget(target: PrivacyNavigationTarget): Boolean {
    return when (target.routeBase) {
        "search",
        "search_trending",
        "history",
        "favorite",
        "watch_later",
        "download_list",
        "offline_video",
        "inbox",
        "message/reply_me",
        "message/at_me",
        "message/like_me",
        "message/system_notice",
        "chat" -> true
        "season_series_detail" -> target.seasonSeriesType == "favorite" ||
            target.seasonSeriesType == "favorite_season"
        else -> false
    }
}
