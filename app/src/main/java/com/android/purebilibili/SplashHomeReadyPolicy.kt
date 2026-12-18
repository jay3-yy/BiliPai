package com.android.purebilibili

/**
 * 冷启动开屏等待首页就绪的兜底超时。
 * 首页数据请求失败/网络极慢时不能无限停留在开屏，超时后直接放行，由首页自己的骨架屏/错误页接管。
 */
internal const val SPLASH_HOME_READY_TIMEOUT_MS = 6_000L

internal fun splashHomeReadyTimeoutMs(): Long = SPLASH_HOME_READY_TIMEOUT_MS

/**
 * 本次冷启动是否需要“等首页渲染完成后再退出开屏”。
 * 仅从桌面正常冷启动进入首页时等待；显式导航（深链/搜索/分享/继续播放）与未同意用户协议时
 * 首屏并不是首页内容，不应把开屏留在屏幕上。
 */
internal fun shouldHoldSplashUntilHomeReady(
    coldStart: Boolean,
    agreementAccepted: Boolean,
    explicitNavigationEntry: Boolean,
): Boolean = coldStart && agreementAccepted && !explicitNavigationEntry

/**
 * 无自定义开屏壁纸时：系统开屏（图标 + 背景）保持到首页就绪，再播放飞出/移除动画。
 * 有自定义开屏壁纸时：系统开屏先按原流程退出露出壁纸层，由壁纸层继续等待首页就绪。
 */
internal fun shouldHoldSystemSplashForHome(
    holdUntilHomeReady: Boolean,
    customSplashWallpaperActive: Boolean,
): Boolean = holdUntilHomeReady && !customSplashWallpaperActive

internal fun shouldHoldCustomSplashOverlayForHome(
    holdUntilHomeReady: Boolean,
    customSplashWallpaperActive: Boolean,
): Boolean = holdUntilHomeReady && customSplashWallpaperActive

/**
 * 系统开屏 keepOnScreenCondition：首页内容就绪或兜底放行（超时 / 进入后台）前保持开屏。
 * 注意 keepOnScreenCondition 返回 true 时系统会取消整窗绘制，因此首页就绪必须来自布局/组合信号，
 * 不能依赖首页卡片实际绘制完成。
 */
internal fun shouldKeepSystemSplashOnScreen(
    holdUntilHomeReady: Boolean,
    homeContentReady: Boolean,
    holdReleased: Boolean,
): Boolean = holdUntilHomeReady && !homeContentReady && !holdReleased

/**
 * 自定义开屏壁纸层是否继续保留。
 * 系统开屏退出前壁纸层被系统开屏遮挡，需要等系统开屏开始退出后再按首页就绪状态淡出。
 */
internal fun shouldKeepCustomSplashOverlayVisible(
    splashExitStarted: Boolean,
    holdUntilHomeReady: Boolean,
    homeContentReady: Boolean,
    holdReleased: Boolean,
): Boolean {
    if (!splashExitStarted) return true
    if (!holdUntilHomeReady) return false
    return !homeContentReady && !holdReleased
}
