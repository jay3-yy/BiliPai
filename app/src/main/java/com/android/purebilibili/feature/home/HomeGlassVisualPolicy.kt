package com.android.purebilibili.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.store.HomeCardInfoGlassMode
import com.android.purebilibili.core.store.HomeWallpaperEffectMode
import com.android.purebilibili.core.store.HomeWallpaperEffectScope
import com.android.purebilibili.core.store.MAX_HOME_WALLPAPER_BLUR_DP
import com.android.purebilibili.core.store.MAX_HOME_WALLPAPER_DIM_PERCENT
import com.android.purebilibili.core.store.UNSET_HOME_WALLPAPER_BLUR_DP
import com.android.purebilibili.core.store.UNSET_HOME_WALLPAPER_DIM_PERCENT
import com.android.purebilibili.core.store.sanitizeHomeWallpaperCustomBlurDp
import com.android.purebilibili.core.store.sanitizeHomeWallpaperDimPercent
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundPhase
import com.android.purebilibili.navigation3.BiliPaiNavKey
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val HOME_WALLPAPER_MAIN_HOST_ROUTE = "main_host"
private const val DYNAMIC_WALLPAPER_LOW_BUDGET_MIN_BLUR_DP = 10f

/** 页面在壁纸体系中的归属域；新增 [BiliPaiNavKey] 时由编译器强制归类。 */
internal enum class WallpaperPageZone {
    /** 首页：壁纸主展示面。 */
    HOME,
    /** 浏览、发现、个人列表与消息流：卡片/列表结构，延续首页壁纸连贯性。 */
    BROWSING,
    /** 正文阅读与条目详情仅在全局档位启用。 */
    DETAIL,
    /** 自带头图/个人装扮壁纸页（我的、UP 主空间）：避免与首页壁纸上下拼接冲突。 */
    OWNED_HEADER,
    /** 设置页、沉浸播放与独立画布始终使用各自的背景。 */
    EXCLUDED,
}

/**
 * 底栏宿主的当前路由是 `main_host`，真正的首页/动态等 tab 在 [mainHostTabRoute]。
 * 推入详情后则直接使用 [currentRoute]。
 */
internal fun resolveGlobalHomeWallpaperRoute(
    currentRoute: String?,
    mainHostTabRoute: String? = null,
): String? {
    val normalized = normalizeHomeWallpaperRoute(currentRoute)
    if (normalized == HOME_WALLPAPER_MAIN_HOST_ROUTE) {
        val tabRoute = normalizeHomeWallpaperRoute(mainHostTabRoute)
        if (!tabRoute.isNullOrBlank()) return tabRoute
    }
    return normalized
}

private val WALLPAPER_BROWSING_ROUTES = setOf(
    "dynamic", "subscriptions",
    "search", "search_trending", "topic",
    "history", "history_search", "personal_recap", "personal_recap_ups",
    "favorite", "favorite_subscribed", "favorite_search",
    "liked_videos", "watch_later", "watch_later_search",
    "following", "fans", "download_list",
    "live_list", "live_search", "live_area", "live_area_detail",
    "live_following", "live_match", "match_info",
    "inbox", "message", "chat",
    "partition", "category",
    "bangumi", "weekly_series", "season_series_detail",
    "space_web_videos", "upower_rank", "member_guard",
    "js_plugin",
)

private val WALLPAPER_DETAIL_ROUTES = setOf(
    "article", "article_collection", "dynamic_detail", "comment_detail",
    "bangumi_review", "bgm_detail", "music",
    "account_ledger", "aicu",
)

private val WALLPAPER_OWNED_HEADER_ROUTES = setOf(
    "profile", "space",
)

internal fun resolveWallpaperPageZone(
    key: BiliPaiNavKey?,
    mainHostTabKey: BiliPaiNavKey? = null,
): WallpaperPageZone {
    val resolvedKey = if (key == BiliPaiNavKey.MainHost) mainHostTabKey else key
    return resolvedKey?.wallpaperZone ?: WallpaperPageZone.EXCLUDED
}

internal fun resolveWallpaperPageZone(
    currentRoute: String?,
    mainHostTabRoute: String? = null,
): WallpaperPageZone {
    val route = resolveGlobalHomeWallpaperRoute(
        currentRoute = currentRoute,
        mainHostTabRoute = mainHostTabRoute,
    ) ?: return WallpaperPageZone.EXCLUDED
    if (route == "bangumi/play" || route.startsWith("bangumi/play/")) {
        return WallpaperPageZone.EXCLUDED
    }
    if (route.startsWith("bangumi/")) {
        return WallpaperPageZone.DETAIL
    }
    return when (route.substringBefore('/')) {
        "home" -> WallpaperPageZone.HOME
        in WALLPAPER_BROWSING_ROUTES -> WallpaperPageZone.BROWSING
        in WALLPAPER_DETAIL_ROUTES -> WallpaperPageZone.DETAIL
        in WALLPAPER_OWNED_HEADER_ROUTES -> WallpaperPageZone.OWNED_HEADER
        else -> WallpaperPageZone.EXCLUDED
    }
}

internal fun shouldRenderGlobalHomeWallpaperForZone(
    effectScope: HomeWallpaperEffectScope,
    zone: WallpaperPageZone,
): Boolean {
    return when (effectScope) {
        HomeWallpaperEffectScope.HOME_ONLY -> false
        HomeWallpaperEffectScope.BROWSING -> zone == WallpaperPageZone.HOME ||
            zone == WallpaperPageZone.BROWSING
        HomeWallpaperEffectScope.GLOBAL -> zone == WallpaperPageZone.HOME ||
            zone == WallpaperPageZone.BROWSING ||
            zone == WallpaperPageZone.DETAIL
    }
}

/** Whether a typed destination uses the shared root wallpaper under [effectScope]. */
internal fun shouldRenderGlobalHomeWallpaperBackdrop(
    effectScope: HomeWallpaperEffectScope,
    key: BiliPaiNavKey?,
    mainHostTabKey: BiliPaiNavKey? = null,
): Boolean {
    if (!effectScope.usesRootWallpaper) return false
    return shouldRenderGlobalHomeWallpaperForZone(
        effectScope = effectScope,
        zone = resolveWallpaperPageZone(key = key, mainHostTabKey = mainHostTabKey),
    )
}

/** Whether a destination uses the shared wallpaper rather than its own media background. */
internal fun shouldRenderGlobalHomeWallpaperBackdrop(
    effectScope: HomeWallpaperEffectScope,
    currentRoute: String?,
    mainHostTabRoute: String? = null,
): Boolean {
    if (!effectScope.usesRootWallpaper) return false
    return shouldRenderGlobalHomeWallpaperForZone(
        effectScope = effectScope,
        zone = resolveWallpaperPageZone(
            currentRoute = currentRoute,
            mainHostTabRoute = mainHostTabRoute,
        ),
    )
}

/**
 * 静态壁纸不受低模糊预算剥离（列表滚动不会逐帧重绘静态底图）；
 * 动态壁纸在低预算下折半并保留下限，绝不退化为 0dp 原图。
 */
internal fun resolveEffectiveHomeWallpaperBlurRadiusDp(
    requestedBlurRadiusDp: Float,
    isStaticWallpaper: Boolean,
    lowBlurBudgetForced: Boolean,
): Float {
    if (!requestedBlurRadiusDp.isFinite() || requestedBlurRadiusDp <= 0f) return 0f
    if (isStaticWallpaper || !lowBlurBudgetForced) return requestedBlurRadiusDp
    return (requestedBlurRadiusDp * 0.5f)
        .coerceAtLeast(DYNAMIC_WALLPAPER_LOW_BUDGET_MIN_BLUR_DP)
        .coerceAtMost(requestedBlurRadiusDp)
}

/**
 * 全局壁纸是否跟随卡片景深（缩/糊/压暗）。
 *
 * 始终关闭：壁纸钉在根层不动；景深只作用在来源页内容上。
 * 壁纸跟缩/放大时（尤其全屏壁纸）会出现「猛的一下」的缩放感。
 */
internal fun shouldApplyVideoCardDepthToGlobalHomeWallpaper(
    wallpaperVisible: Boolean,
    phase: VideoCardTransitionBackgroundPhase,
): Boolean {
    @Suppress("UNUSED_PARAMETER")
    val ignoredVisible = wallpaperVisible
    @Suppress("UNUSED_PARAMETER")
    val ignoredPhase = phase
    return false
}

/**
 * 全局壁纸 Chrome 透传：与 LocalGlobalWallpaperBackdropVisible 语义对齐。
 */
internal fun shouldExposeGlobalHomeWallpaperChrome(
    effectScope: HomeWallpaperEffectScope,
    hasWallpaperUri: Boolean,
    key: BiliPaiNavKey?,
    mainHostTabKey: BiliPaiNavKey? = null,
): Boolean = shouldRenderGlobalHomeWallpaperBackdrop(
    effectScope = effectScope,
    key = key,
    mainHostTabKey = mainHostTabKey,
) && hasWallpaperUri

internal fun shouldExposeGlobalHomeWallpaperChrome(
    effectScope: HomeWallpaperEffectScope,
    hasWallpaperUri: Boolean,
    currentRoute: String?,
    mainHostTabRoute: String? = null,
): Boolean = shouldRenderGlobalHomeWallpaperBackdrop(
    effectScope = effectScope,
    currentRoute = currentRoute,
    mainHostTabRoute = mainHostTabRoute,
) && hasWallpaperUri

private fun normalizeHomeWallpaperRoute(route: String?): String? {
    return route?.trim()?.takeIf { it.isNotBlank() }?.substringBefore("?")
}

/** 静态底图可继续供退出页回放；动态素材只在使用壁纸的路由之间保留同一实例。 */
internal fun shouldRenderRootHomeWallpaperMedia(
    globalWallpaperEnabled: Boolean,
    isStaticWallpaper: Boolean,
    activeRouteUsesWallpaper: Boolean,
): Boolean = globalWallpaperEnabled && (isStaticWallpaper || activeRouteUsesWallpaper)

data class HomeGlassChromeStyle(
    val containerAlpha: Float,
    val borderAlpha: Float,
    val highlightAlpha: Float,
    val shadowAlpha: Float
)

data class HomeGlassPillStyle(
    val containerAlpha: Float,
    val borderAlpha: Float,
    val highlightAlpha: Float,
    val contentAlpha: Float
)

data class HomeGlassResolvedColors(
    val containerColor: Color,
    val borderColor: Color,
    val highlightColor: Color
)

enum class HomeRefreshTipSurfaceStyle {
    GLASS,
    PLAIN
}

data class HomeRefreshTipAppearance(
    val surfaceStyle: HomeRefreshTipSurfaceStyle,
    val borderWidthDp: Float,
    val tonalElevationDp: Float,
    val shadowElevationDp: Float
)

data class HomeWallpaperBackdropAppearance(
    val visible: Boolean,
    val baseBackgroundAlpha: Float,
    val detailAlpha: Float,
    val scrimAlpha: Float,
    val bottomScrimAlpha: Float,
    val blurRadiusDp: Float
)

data class HomeCardInfoSurfaceAppearance(
    val useTintedSurface: Boolean,
    val containerAlpha: Float,
    val borderAlpha: Float,
    val highlightAlpha: Float,
    /**
     * Sample [LocalWallpaperHazeState] (wallpaper-only source) like the bottom bar.
     * Must never use the main content HazeState — cards live inside that source tree.
     */
    val useRealtimeHaze: Boolean = false,
    /** LayerBackdrop liquid-glass path (refraction), independent of Haze. */
    val useRealtimeLiquidGlass: Boolean = false
)

internal enum class HomeCardWallpaperSurfaceMode {
    STANDARD,
    LIGHTWEIGHT_TINT,
    REALTIME_FROSTED,
}

/**
 * Select the card-info material without reading frame-rate state during composition. The
 * caller supplies source readiness and the current performance budget as stable inputs; scroll
 * position is resolved by the backdrop draw node itself.
 */
internal fun resolveHomeCardWallpaperSurfaceMode(
    dynamicTintEnabled: Boolean,
    frostedGlassEnabled: Boolean,
    wallpaperVisible: Boolean,
    wallpaperIsStatic: Boolean,
    backdropReady: Boolean,
    blurEnabled: Boolean,
    isDataSaverActive: Boolean,
    lowBlurBudgetForced: Boolean,
    sdkInt: Int,
): HomeCardWallpaperSurfaceMode {
    if (!wallpaperVisible) {
        return HomeCardWallpaperSurfaceMode.STANDARD
    }
    if (
        (frostedGlassEnabled || dynamicTintEnabled) &&
            wallpaperIsStatic &&
            backdropReady &&
            blurEnabled &&
            !isDataSaverActive &&
            !lowBlurBudgetForced &&
            sdkInt >= 31
    ) {
        return HomeCardWallpaperSurfaceMode.REALTIME_FROSTED
    }
    return if (dynamicTintEnabled) {
        HomeCardWallpaperSurfaceMode.LIGHTWEIGHT_TINT
    } else {
        HomeCardWallpaperSurfaceMode.STANDARD
    }
}

internal fun resolveHomeGlassChromeStyle(
    glassEnabled: Boolean,
    blurEnabled: Boolean
): HomeGlassChromeStyle {
    return when {
        !blurEnabled -> HomeGlassChromeStyle(
            containerAlpha = 0.88f,
            borderAlpha = 0.10f,
            highlightAlpha = 0.08f,
            shadowAlpha = 0.08f
        )

        glassEnabled -> HomeGlassChromeStyle(
            containerAlpha = 0.16f,
            borderAlpha = 0.18f,
            highlightAlpha = 0.22f,
            shadowAlpha = 0.14f
        )

        else -> HomeGlassChromeStyle(
            containerAlpha = 0.72f,
            borderAlpha = 0.12f,
            highlightAlpha = 0.10f,
            shadowAlpha = 0.10f
        )
    }
}

internal fun resolveHomeGlassPillStyle(
    glassEnabled: Boolean,
    blurEnabled: Boolean,
    emphasized: Boolean
): HomeGlassPillStyle {
    return when {
        // 液态玻璃开关优先于模糊开关：悬浮胶囊不接真实 backdrop 采样（见
        // HomeOverlayPillButton 的 MIUI 爆栈约束），玻璃开启时无论模糊开关
        // 如何都用玻璃半透明 + 白描边，避免「玻璃开 + 模糊关」时退化成实心。
        glassEnabled -> HomeGlassPillStyle(
            containerAlpha = if (emphasized) 0.28f else 0.24f,
            borderAlpha = 0.16f,
            highlightAlpha = if (emphasized) 0.20f else 0.16f,
            contentAlpha = 1f
        )

        !blurEnabled -> HomeGlassPillStyle(
            containerAlpha = if (emphasized) 0.92f else 0.88f,
            borderAlpha = 0.12f,
            highlightAlpha = if (emphasized) 0.12f else 0.08f,
            contentAlpha = 0.96f
        )

        else -> HomeGlassPillStyle(
            containerAlpha = if (emphasized) 0.64f else 0.58f,
            borderAlpha = 0.14f,
            highlightAlpha = if (emphasized) 0.12f else 0.08f,
            contentAlpha = 0.98f
        )
    }
}

internal fun resolveHomeRefreshTipAppearance(
    liquidGlassEnabled: Boolean,
    blurEnabled: Boolean
): HomeRefreshTipAppearance {
    return if (!(liquidGlassEnabled && blurEnabled)) {
        HomeRefreshTipAppearance(
            surfaceStyle = HomeRefreshTipSurfaceStyle.PLAIN,
            borderWidthDp = 0f,
            tonalElevationDp = 1f,
            shadowElevationDp = 1f
        )
    } else {
        HomeRefreshTipAppearance(
            surfaceStyle = HomeRefreshTipSurfaceStyle.GLASS,
            borderWidthDp = 0.8f,
            tonalElevationDp = 0f,
            shadowElevationDp = 0f
        )
    }
}

internal fun resolveHomeWallpaperBackdropAppearance(
    hasWallpaper: Boolean,
    effectMode: HomeWallpaperEffectMode = HomeWallpaperEffectMode.SOFT_BLUR,
    isDarkTheme: Boolean,
    isDataSaverActive: Boolean,
    globalWallpaper: Boolean = false,
    customBlurRadiusDp: Float = UNSET_HOME_WALLPAPER_BLUR_DP,
    customDimPercent: Int = UNSET_HOME_WALLPAPER_DIM_PERCENT,
): HomeWallpaperBackdropAppearance {
    if (!hasWallpaper || effectMode == HomeWallpaperEffectMode.OFF) {
        return HomeWallpaperBackdropAppearance(
            visible = false,
            baseBackgroundAlpha = 1f,
            detailAlpha = 0f,
            scrimAlpha = 0f,
            bottomScrimAlpha = 0f,
            blurRadiusDp = 0f
        )
    }

    val sanitizedBlur = sanitizeHomeWallpaperCustomBlurDp(customBlurRadiusDp)
    val sanitizedDim = sanitizeHomeWallpaperDimPercent(customDimPercent)
    val preset = resolvePresetHomeWallpaperBackdropAppearance(
        effectMode = effectMode,
        isDarkTheme = isDarkTheme,
        isDataSaverActive = isDataSaverActive,
        globalWallpaper = globalWallpaper,
    )
    val withBlur = if (sanitizedBlur >= 0f) {
        val original = resolvePresetHomeWallpaperBackdropAppearance(
            effectMode = HomeWallpaperEffectMode.ORIGINAL,
            isDarkTheme = isDarkTheme,
            isDataSaverActive = isDataSaverActive,
            globalWallpaper = globalWallpaper,
        )
        val soft = resolvePresetHomeWallpaperBackdropAppearance(
            effectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = isDarkTheme,
            isDataSaverActive = isDataSaverActive,
            globalWallpaper = globalWallpaper,
        )
        val strong = resolvePresetHomeWallpaperBackdropAppearance(
            effectMode = HomeWallpaperEffectMode.STRONG_BLUR,
            isDarkTheme = isDarkTheme,
            isDataSaverActive = isDataSaverActive,
            globalWallpaper = globalWallpaper,
        )
        val maxAllowedBlur = when {
            isDataSaverActive && globalWallpaper -> 8f
            isDataSaverActive -> 18f
            else -> MAX_HOME_WALLPAPER_BLUR_DP
        }
        val effectiveBlur = sanitizedBlur.coerceIn(0f, maxAllowedBlur)
        val softAnchor = soft.blurRadiusDp.coerceAtLeast(1f)
        val strongAnchor = strong.blurRadiusDp.coerceAtLeast(softAnchor + 1f)
        val interpolated = when {
            effectiveBlur <= softAnchor -> lerpBackdropAppearance(original, soft, effectiveBlur / softAnchor)
            else -> lerpBackdropAppearance(
                soft,
                strong,
                ((effectiveBlur - softAnchor) / (strongAnchor - softAnchor)).coerceIn(0f, 1f),
            )
        }
        interpolated.copy(blurRadiusDp = effectiveBlur)
    } else {
        preset
    }

    return if (sanitizedDim >= 0) {
        val dim = sanitizedDim.coerceIn(0, MAX_HOME_WALLPAPER_DIM_PERCENT) / 100f
        withBlur.copy(
            baseBackgroundAlpha = (dim * 0.85f).coerceIn(0f, 0.85f),
            scrimAlpha = (dim * if (isDarkTheme) 0.65f else 0.35f).coerceIn(0f, 0.65f),
            bottomScrimAlpha = (dim * if (isDarkTheme) 0.80f else 0.50f).coerceIn(0f, 0.80f),
        )
    } else {
        withBlur
    }
}

internal fun estimateHomeWallpaperDimPercent(appearance: HomeWallpaperBackdropAppearance): Int =
    ((appearance.baseBackgroundAlpha / 0.85f) * 100f)
        .roundToInt()
        .coerceIn(0, MAX_HOME_WALLPAPER_DIM_PERCENT)

private fun lerpBackdropAppearance(
    start: HomeWallpaperBackdropAppearance,
    end: HomeWallpaperBackdropAppearance,
    fraction: Float,
): HomeWallpaperBackdropAppearance {
    val t = fraction.coerceIn(0f, 1f)
    fun lerp(a: Float, b: Float): Float = a + (b - a) * t
    return HomeWallpaperBackdropAppearance(
        visible = true,
        baseBackgroundAlpha = lerp(start.baseBackgroundAlpha, end.baseBackgroundAlpha),
        detailAlpha = lerp(start.detailAlpha, end.detailAlpha),
        scrimAlpha = lerp(start.scrimAlpha, end.scrimAlpha),
        bottomScrimAlpha = lerp(start.bottomScrimAlpha, end.bottomScrimAlpha),
        blurRadiusDp = lerp(start.blurRadiusDp, end.blurRadiusDp),
    )
}

private fun resolvePresetHomeWallpaperBackdropAppearance(
    effectMode: HomeWallpaperEffectMode,
    isDarkTheme: Boolean,
    isDataSaverActive: Boolean,
    globalWallpaper: Boolean,
): HomeWallpaperBackdropAppearance {
    if (globalWallpaper) {
        if (isDataSaverActive) {
            return HomeWallpaperBackdropAppearance(
                visible = true,
                baseBackgroundAlpha = if (isDarkTheme) 0.70f else 0.58f,
                detailAlpha = 0.08f,
                scrimAlpha = if (isDarkTheme) 0.28f else 0.14f,
                bottomScrimAlpha = if (isDarkTheme) 0.38f else 0.26f,
                blurRadiusDp = 8f
            )
        }

        return when (effectMode) {
            HomeWallpaperEffectMode.ORIGINAL -> HomeWallpaperBackdropAppearance(
                visible = true,
                baseBackgroundAlpha = if (isDarkTheme) 0.58f else 0.46f,
                detailAlpha = 0f,
                scrimAlpha = if (isDarkTheme) 0.22f else 0.10f,
                bottomScrimAlpha = if (isDarkTheme) 0.30f else 0.22f,
                blurRadiusDp = 0f
            )
            HomeWallpaperEffectMode.STRONG_BLUR -> HomeWallpaperBackdropAppearance(
                visible = true,
                baseBackgroundAlpha = if (isDarkTheme) 0.66f else 0.52f,
                detailAlpha = 0.04f,
                scrimAlpha = if (isDarkTheme) 0.30f else 0.14f,
                bottomScrimAlpha = if (isDarkTheme) 0.40f else 0.28f,
                blurRadiusDp = 32f
            )
            HomeWallpaperEffectMode.SOFT_BLUR,
            HomeWallpaperEffectMode.OFF -> HomeWallpaperBackdropAppearance(
                visible = true,
                baseBackgroundAlpha = if (isDarkTheme) 0.56f else 0.44f,
                detailAlpha = 0.12f,
                scrimAlpha = if (isDarkTheme) 0.26f else 0.12f,
                bottomScrimAlpha = if (isDarkTheme) 0.34f else 0.24f,
                blurRadiusDp = 14f
            )
        }
    }

    return when {
        effectMode == HomeWallpaperEffectMode.ORIGINAL -> HomeWallpaperBackdropAppearance(
            visible = true,
            baseBackgroundAlpha = if (isDarkTheme) 0.24f else 0.14f,
            detailAlpha = 0f,
            scrimAlpha = if (isDarkTheme) 0.16f else 0.04f,
            bottomScrimAlpha = if (isDarkTheme) 0.22f else 0.12f,
            blurRadiusDp = 0f
        )

        effectMode == HomeWallpaperEffectMode.STRONG_BLUR -> HomeWallpaperBackdropAppearance(
            visible = true,
            baseBackgroundAlpha = if (isDarkTheme) 0.50f else 0.34f,
            detailAlpha = 0.05f,
            scrimAlpha = if (isDarkTheme) 0.28f else 0.12f,
            bottomScrimAlpha = if (isDarkTheme) 0.40f else 0.26f,
            blurRadiusDp = 60f
        )

        isDataSaverActive -> HomeWallpaperBackdropAppearance(
            visible = true,
            baseBackgroundAlpha = if (isDarkTheme) 0.48f else 0.34f,
            detailAlpha = 0.16f,
            scrimAlpha = if (isDarkTheme) 0.20f else 0.08f,
            bottomScrimAlpha = if (isDarkTheme) 0.28f else 0.18f,
            blurRadiusDp = 18f
        )

        isDarkTheme -> HomeWallpaperBackdropAppearance(
            visible = true,
            baseBackgroundAlpha = 0.34f,
            detailAlpha = 0.24f,
            scrimAlpha = 0.24f,
            bottomScrimAlpha = 0.34f,
            blurRadiusDp = 24f
        )

        else -> HomeWallpaperBackdropAppearance(
            visible = true,
            baseBackgroundAlpha = 0.22f,
            detailAlpha = 0.32f,
            scrimAlpha = 0.06f,
            bottomScrimAlpha = 0.18f,
            blurRadiusDp = 22f
        )
    }
}

internal fun resolveHomeWallpaperUri(
    homeWallpaperUri: String?,
    splashWallpaperUri: String?
): String {
    val dedicatedHomeUri = homeWallpaperUri?.trim().orEmpty()
    if (dedicatedHomeUri.isNotEmpty()) return dedicatedHomeUri
    return splashWallpaperUri?.trim().orEmpty()
}

internal fun resolveHomeWallpaperDecodeSizePx(
    screenWidthDp: Int,
    screenHeightDp: Int,
    density: Float,
    isDataSaverActive: Boolean,
    blurRadiusDp: Float = 0f,
): Pair<Int, Int> {
    val safeDensity = density.takeIf { it.isFinite() && it > 0f } ?: 1f
    val widthPx = (screenWidthDp.coerceAtLeast(320) * safeDensity).toInt().coerceAtLeast(720)
    val heightPx = (screenHeightDp.coerceAtLeast(568) * safeDensity).toInt().coerceAtLeast(1280)
    val shortSide = min(widthPx, heightPx)
    val longSide = max(widthPx, heightPx)
    val maxShortSide = when {
        isDataSaverActive -> 720
        blurRadiusDp >= 24f -> 540
        blurRadiusDp >= 12f -> 720
        else -> 1080
    }
    val maxLongSide = when {
        isDataSaverActive -> 1280
        blurRadiusDp >= 24f -> 960
        blurRadiusDp >= 12f -> 1280
        else -> 1920
    }
    return min(shortSide, maxShortSide) to min(longSide, maxLongSide)
}

/**
 * Realtime Haze on the info strip — wallpaper-only source required to avoid prepareTree SO.
 */
internal fun shouldUseRealtimeHomeCardInfoBlur(
    infoGlassMode: HomeCardInfoGlassMode,
    hasWallpaperHazeState: Boolean,
    blurEnabled: Boolean,
    isDataSaverActive: Boolean
): Boolean {
    if (!infoGlassMode.usesRealtimeBlur) return false
    if (!hasWallpaperHazeState || !blurEnabled || isDataSaverActive) return false
    return true
}

/**
 * Realtime liquid glass on the info strip — needs LayerBackdrop + blur pipeline allowed.
 */
internal fun shouldUseRealtimeHomeCardInfoLiquidGlass(
    infoGlassMode: HomeCardInfoGlassMode,
    hasLayerBackdrop: Boolean,
    blurEnabled: Boolean,
    isDataSaverActive: Boolean
): Boolean {
    if (!infoGlassMode.usesRealtimeLiquidGlass) return false
    if (!hasLayerBackdrop || !blurEnabled || isDataSaverActive) return false
    return true
}

internal fun resolveHomeCardInfoSurfaceAppearance(
    wallpaperTintEnabled: Boolean,
    wallpaperEffectMode: HomeWallpaperEffectMode = HomeWallpaperEffectMode.SOFT_BLUR,
    isDarkTheme: Boolean,
    isDataSaverActive: Boolean,
    infoGlassMode: HomeCardInfoGlassMode = HomeCardInfoGlassMode.OFF,
    hasWallpaperHazeState: Boolean = false,
    hasLayerBackdrop: Boolean = false,
    blurEnabled: Boolean = true
): HomeCardInfoSurfaceAppearance {
    val useRealtimeHaze = shouldUseRealtimeHomeCardInfoBlur(
        infoGlassMode = infoGlassMode,
        hasWallpaperHazeState = hasWallpaperHazeState,
        blurEnabled = blurEnabled,
        isDataSaverActive = isDataSaverActive
    )
    val useRealtimeLiquidGlass = shouldUseRealtimeHomeCardInfoLiquidGlass(
        infoGlassMode = infoGlassMode,
        hasLayerBackdrop = hasLayerBackdrop,
        blurEnabled = blurEnabled,
        isDataSaverActive = isDataSaverActive
    )
    val glassActive = useRealtimeHaze || useRealtimeLiquidGlass

    // Wallpaper tint alone (no glass mode): keep previous translucent fill without Haze.
    if (!glassActive && (!wallpaperTintEnabled || wallpaperEffectMode == HomeWallpaperEffectMode.OFF)) {
        return HomeCardInfoSurfaceAppearance(
            useTintedSurface = false,
            containerAlpha = 1f,
            borderAlpha = 0f,
            highlightAlpha = 0f,
            useRealtimeHaze = false,
            useRealtimeLiquidGlass = false
        )
    }

    if (!glassActive) {
        val baseContainerAlpha = when {
            wallpaperEffectMode == HomeWallpaperEffectMode.ORIGINAL && isDarkTheme -> 0.26f
            wallpaperEffectMode == HomeWallpaperEffectMode.ORIGINAL -> 0.12f
            wallpaperEffectMode == HomeWallpaperEffectMode.STRONG_BLUR && isDarkTheme -> 0.50f
            wallpaperEffectMode == HomeWallpaperEffectMode.STRONG_BLUR -> 0.32f
            isDataSaverActive -> if (isDarkTheme) 0.56f else 0.36f
            isDarkTheme -> 0.36f
            else -> 0.16f
        }
        return HomeCardInfoSurfaceAppearance(
            useTintedSurface = true,
            containerAlpha = baseContainerAlpha,
            borderAlpha = when {
                wallpaperEffectMode == HomeWallpaperEffectMode.ORIGINAL && isDarkTheme -> 0.18f
                wallpaperEffectMode == HomeWallpaperEffectMode.ORIGINAL -> 0.22f
                isDarkTheme -> 0.12f
                else -> 0.14f
            },
            highlightAlpha = if (isDarkTheme) 0.04f else 0.06f,
            useRealtimeHaze = false,
            useRealtimeLiquidGlass = false
        )
    }

    // Glass modes: keep fill very light so frosted/refracted wallpaper stays readable.
    return HomeCardInfoSurfaceAppearance(
        useTintedSurface = true,
        containerAlpha = when {
            useRealtimeHaze && useRealtimeLiquidGlass -> if (isDarkTheme) 0.10f else 0.06f
            useRealtimeLiquidGlass -> if (isDarkTheme) 0.12f else 0.08f
            else -> if (isDarkTheme) 0.14f else 0.08f
        },
        borderAlpha = if (isDarkTheme) 0.20f else 0.22f,
        highlightAlpha = if (isDarkTheme) 0.08f else 0.12f,
        useRealtimeHaze = useRealtimeHaze,
        useRealtimeLiquidGlass = useRealtimeLiquidGlass
    )
}

internal fun resolveHomeGlassCoverPillBaseColor(): Color {
    // Cover badges sit directly on top of unpredictable thumbnails, so keep the
    // glass tint dark to preserve white text contrast in history/favorites/etc.
    return Color.Black
}

@Composable
internal fun rememberHomeGlassChromeColors(
    glassEnabled: Boolean,
    blurEnabled: Boolean,
    baseColor: Color = AppSurfaceTokens.cardContainer()
): HomeGlassResolvedColors {
    val style = remember(glassEnabled, blurEnabled) {
        resolveHomeGlassChromeStyle(
            glassEnabled = glassEnabled,
            blurEnabled = blurEnabled
        )
    }
    return remember(style, baseColor) {
        HomeGlassResolvedColors(
            containerColor = baseColor.copy(alpha = style.containerAlpha),
            borderColor = Color.White.copy(alpha = style.borderAlpha),
            highlightColor = Color.White.copy(alpha = style.highlightAlpha)
        )
    }
}
