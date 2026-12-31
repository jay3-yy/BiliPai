package com.android.purebilibili.navigation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import com.android.purebilibili.feature.privacy.PrivacyNavigationTarget
import com.android.purebilibili.navigation3.BiliPaiNavKey
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

// 定义路由参数结构
object VideoRoute {
    const val base = "video"
    const val route = "$base/{bvid}?cid={cid}&cover={cover}&startAudio={startAudio}&autoPortrait={autoPortrait}&fullscreen={fullscreen}&resumePositionMs={resumePositionMs}&commentRootRpid={commentRootRpid}&commentTargetRpid={commentTargetRpid}&initialVertical={initialVertical}&directPortraitEntry={directPortraitEntry}&title={title}&linkStartPositionMs={linkStartPositionMs}&suppressPortraitAutoEnter={suppressPortraitAutoEnter}&autoPlay={autoPlay}"

    internal fun resolveVideoRoutePath(
        bvid: String,
        cid: Long,
        encodedCover: String,
        startAudio: Boolean,
        autoPortrait: Boolean,
        fullscreen: Boolean = false,
        resumePositionMs: Long = 0L,
        commentRootRpid: Long = 0L,
        commentTargetRpid: Long = 0L,
        initialVertical: Boolean = false,
        directPortraitEntry: Boolean = false,
        title: String = "",
        linkStartPositionMs: Long? = null,
        suppressPortraitAutoEnter: Boolean = false,
        autoPlay: Boolean? = null,
    ): String {
        val initialVerticalQuery = if (initialVertical) "&initialVertical=true" else ""
        val directPortraitQuery = if (directPortraitEntry) "&directPortraitEntry=true" else ""
        val titleQuery = if (title.isNotBlank()) "&title=${Uri.encode(title)}" else ""
        val linkStartQuery = linkStartPositionMs?.let { "&linkStartPositionMs=$it" }.orEmpty()
        val suppressPortraitQuery = if (suppressPortraitAutoEnter) "&suppressPortraitAutoEnter=true" else ""
        val autoPlayQuery = autoPlay?.let { "&autoPlay=$it" }.orEmpty()
        return "$base/$bvid?cid=$cid&cover=$encodedCover&startAudio=$startAudio&autoPortrait=$autoPortrait&fullscreen=$fullscreen&resumePositionMs=${resumePositionMs.coerceAtLeast(0L)}&commentRootRpid=${commentRootRpid.coerceAtLeast(0L)}&commentTargetRpid=${commentTargetRpid.coerceAtLeast(0L)}$initialVerticalQuery$directPortraitQuery$titleQuery$linkStartQuery$suppressPortraitQuery$autoPlayQuery"
    }

    // 构建 helper
    fun createRoute(
        bvid: String,
        cid: Long,
        coverUrl: String,
        startAudio: Boolean = false,
        autoPortrait: Boolean = false,
        fullscreen: Boolean = false,
        resumePositionMs: Long = 0L,
        commentRootRpid: Long = 0L,
        commentTargetRpid: Long = 0L,
        initialVertical: Boolean = false,
        directPortraitEntry: Boolean = false,
        title: String = "",
        linkStartPositionMs: Long? = null,
        suppressPortraitAutoEnter: Boolean = false,
        autoPlay: Boolean? = null,
    ): String {
        val encodedCover = Uri.encode(coverUrl)
        return resolveVideoRoutePath(
            bvid = bvid,
            cid = cid,
            encodedCover = encodedCover,
            startAudio = startAudio,
            autoPortrait = autoPortrait,
            fullscreen = fullscreen,
            resumePositionMs = resumePositionMs,
            commentRootRpid = commentRootRpid,
            commentTargetRpid = commentTargetRpid,
            initialVertical = initialVertical,
            directPortraitEntry = directPortraitEntry,
            title = title,
            linkStartPositionMs = linkStartPositionMs,
            suppressPortraitAutoEnter = suppressPortraitAutoEnter,
            autoPlay = autoPlay,
        )
    }
}

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

internal fun shouldAutoEnterPortraitForStandardVideoNavigation(): Boolean = false

internal const val ESPORTS_MATCH_HOME = "https://www.bilibili.com/h5/match/data/home"

/** 隐藏官方赛事页自带的导航栏；暗色模式同时传递网页主题参数。 */
internal fun buildEsportsMatchHomeUrl(dark: Boolean): String =
    "$ESPORTS_MATCH_HOME?navhide=1&native.theme=${if (dark) 2 else 1}&night=${if (dark) 1 else 0}" +
        if (dark) "&live_night=1" else ""

internal fun resolveStandardVideoRoute(
    bvid: String,
    cid: Long,
    coverUrl: String,
    startAudio: Boolean = false,
    autoPortrait: Boolean = shouldAutoEnterPortraitForStandardVideoNavigation(),
    fullscreen: Boolean = false,
    resumePositionMs: Long = 0L,
    commentRootRpid: Long = 0L,
    commentTargetRpid: Long = 0L,
    initialVertical: Boolean = false,
    directPortraitEntry: Boolean = false,
    title: String = "",
): String {
    val encodedCover = URLEncoder.encode(coverUrl, StandardCharsets.UTF_8.toString())
    return VideoRoute.resolveVideoRoutePath(
        bvid = bvid,
        cid = cid,
        encodedCover = encodedCover,
        startAudio = startAudio,
        autoPortrait = autoPortrait,
        fullscreen = fullscreen,
        resumePositionMs = resumePositionMs,
        commentRootRpid = commentRootRpid,
        commentTargetRpid = commentTargetRpid,
        initialVertical = initialVertical,
        directPortraitEntry = directPortraitEntry,
        title = title,
    )
}

internal fun BiliPaiNavKey.toPrivacyNavigationTarget(): PrivacyNavigationTarget {
    return when (this) {
        is BiliPaiNavKey.SeasonSeriesDetail -> PrivacyNavigationTarget(
            routeBase = routeBase,
            seasonSeriesType = type
        )
        is BiliPaiNavKey.Unknown -> PrivacyNavigationTarget(
            routeBase = route.substringBefore("?")
        )
        else -> PrivacyNavigationTarget(routeBase = routeBase)
    }
}
