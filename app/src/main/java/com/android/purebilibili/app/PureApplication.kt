// 文件路径: app/PureApplication.kt
package com.android.purebilibili.app

import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.network.cachecontrol.CacheControlCacheStrategy
import coil3.disk.directory
import coil3.request.addLastModifiedToFileCacheKey
import coil3.request.maxBitmapSize

import coil3.request.crossfade
import coil3.request.allowRgb565

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ComponentCallbacks2
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.StrictMode
import androidx.compose.foundation.ComposeFoundationFlags
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.ComposeUiFlags
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.profileinstaller.ProfileInstaller
import com.android.purebilibili.BuildConfig
import coil3.ImageLoader
import com.android.purebilibili.core.ui.components.biliImagePlaceholders
import coil3.SingletonImageLoader
import coil3.gif.GifDecoder
import coil3.gif.AnimatedImageDecoder
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import com.android.purebilibili.feature.web.WebHostBridgeProvider
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.lifecycle.BackgroundManager
import com.android.purebilibili.core.lifecycle.BACKGROUND_COVER_COLOR_CACHE_MAX_ENTRIES
import com.android.purebilibili.core.lifecycle.DEEP_BACKGROUND_TRIM_DELAY_MS
import com.android.purebilibili.core.ui.components.AppPageImageMemory
import com.android.purebilibili.core.lifecycle.BackgroundImageCacheBudget
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.network.WbiKeyManager
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.store.allManagedAppIconLauncherAliases
import com.android.purebilibili.core.store.DEFAULT_APP_ICON_KEY
import com.android.purebilibili.core.store.AppIconAppearance
import com.android.purebilibili.core.store.normalizeAppIconKey
import com.android.purebilibili.core.store.resolveAppIconLauncherAlias
import com.android.purebilibili.core.store.supportsAppIconAppearance
import com.android.purebilibili.core.util.AnalyticsHelper
import com.android.purebilibili.core.util.CacheUtils
import com.android.purebilibili.core.util.CrashReporter
import com.android.purebilibili.core.util.LogCollector
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.feature.agreement.UserAgreementStore
import com.android.purebilibili.feature.settings.applyAppLanguage
import com.android.purebilibili.feature.settings.AppThemeMode
import com.android.purebilibili.feature.settings.resolveThemeModePreference
import com.android.purebilibili.feature.plugin.Anime4KPlugin
import com.android.purebilibili.feature.plugin.CdnRegionPlugin
import com.android.purebilibili.feature.plugin.EyeProtectionPlugin
import com.android.purebilibili.feature.plugin.HomeFeedAnonymizerPlugin
import com.android.purebilibili.feature.plugin.SponsorBlockPlugin
import com.android.purebilibili.feature.plugin.dlna.DlnaCastPlugin
import com.android.purebilibili.feature.plugin.googlecast.GoogleCastPlugin
import com.android.purebilibili.feature.plugin.TodayWatchPlugin
import com.android.purebilibili.feature.settings.share.SettingsShareService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

internal fun shouldRefreshLauncherIconForNightModeChange(
    previousUiMode: Int,
    currentUiMode: Int
): Boolean {
    val previousNightMode = previousUiMode and Configuration.UI_MODE_NIGHT_MASK
    val currentNightMode = currentUiMode and Configuration.UI_MODE_NIGHT_MASK
    return previousNightMode != currentNightMode
}

//  实现 SingletonImageLoader.Factory 以提供自定义 Coil 配置
//  实现 ComponentCallbacks2 响应系统内存警告
class PureApplication :
    Application(),
    SingletonImageLoader.Factory,
    ComponentCallbacks2,
    androidx.work.Configuration.Provider {

    override val workManagerConfiguration: androidx.work.Configuration
        get() = androidx.work.Configuration.Builder().build()
    
    companion object {
        lateinit var instance: PureApplication
            private set

        private val STARTUP_PREWARM_PREFS_NAMES = arrayOf(
            "diagnostic_logging",
            "user_agreement",
            "player_settings_cache",
            "app_prefs",
            "theme_cache",
        )
    }

    //  保存 ImageLoader 引用以便在 onTrimMemory 中使用
    private var _imageLoader: ImageLoader? = null
    private var imageMemoryBudget: BackgroundImageCacheBudget? = null
    private var deepBackgroundTrimJob: kotlinx.coroutines.Job? = null
    private var fairMemoryTrimReceiver: android.content.BroadcastReceiver? = null
    private var launcherIconUiModeSnapshot: Int? = null
    private val telemetryInitialized = AtomicBoolean(false)

    private val backgroundImageTrimListener = object : BackgroundManager.BackgroundStateListener {
        override fun onEnterBackground() {
            com.android.purebilibili.core.plugin.bpx.BpxDevServer.stop()
            if (!WebHostBridgeProvider.hasVisibleWebWindow) trimAfterAppBackgrounded()
        }

        override fun onEnterForeground() {
            webWindowBackgroundJob?.cancel()
            deepBackgroundTrimJob?.cancel()
            deepBackgroundTrimJob = null
            imageMemoryBudget?.foreground()
            com.android.purebilibili.core.plugin.feed.PublicContentImageLoader.foreground()
            AppPageImageMemory.resume()
        }
    }

    private var webWindowBackgroundJob: kotlinx.coroutines.Job? = null

    private fun trimAfterAppBackgrounded() {
        if (StartupRecovery.isRecoveryMode) return
        releaseTransitionVisualCaches()
        releaseBackgroundPageImages()
        releaseRebuildableMemoryCaches()
        scheduleDeepBackgroundMemoryTrim()
        schedulePendingLauncherIconFlush()
    }

    internal fun onBackgroundPipEnded() {
        // 小窗可能跨过原深度回收时点。退出后复核网页和窗口状态，前台恢复仍会取消任务。
        if (StartupRecovery.isRecoveryMode || !releaseBackgroundPageImages()) return
        scheduleDeepBackgroundMemoryTrim()
    }

    internal fun onWebHostVisibilityChanged(visible: Boolean) {
        webWindowBackgroundJob?.cancel()
        if (visible) {
            deepBackgroundTrimJob?.cancel()
        } else if (BackgroundManager.isInBackground) {
            webWindowBackgroundJob = AppScope.mainScope.launch {
                // Give the returning main window time to reach STARTED.
                delay(700)
                if (BackgroundManager.isInBackground && !WebHostBridgeProvider.hasVisibleWebWindow) {
                    com.android.purebilibili.feature.video.player.MiniPlayerManager.getInstanceOrNull()
                        ?.onEnterBackground()
                    trimAfterAppBackgrounded()
                }
            }
        }
    }

    /** 必须在主线程调用，以遵守播放器实例状态仅主线程读写的边界。 */
    private fun hasActiveBackgroundWorkForLauncherIcon(): Boolean {
        val miniPlayer = com.android.purebilibili.feature.video.player.MiniPlayerManager.getInstanceOrNull()
        if (miniPlayer?.shouldKeepPlaybackForPipTransition() == true) return true
        if (miniPlayer?.let { it.isActive && it.player?.isPlaying == true } == true) return true
        return com.android.purebilibili.feature.download.DownloadManager.tasks.value.values.any { it.isDownloading }
    }

    private fun schedulePendingLauncherIconFlush() {
        if (!com.android.purebilibili.core.store.hasPendingLauncherIconSync(this)) return
        if (hasActiveBackgroundWorkForLauncherIcon()) return
        AppScope.ioScope.launch {
            com.android.purebilibili.core.store.flushPendingAppLauncherIconSync(
                context = this@PureApplication,
                isInBackgroundProvider = { BackgroundManager.isInBackground },
                hasActiveBackgroundWorkProvider = {
                    kotlinx.coroutines.withContext(Dispatchers.Main.immediate) {
                        hasActiveBackgroundWorkForLauncherIcon()
                    }
                },
            )
        }
    }

    private fun scheduleDeepBackgroundMemoryTrim() {
        deepBackgroundTrimJob?.cancel()
        // 在 Android Cached Apps Freezer 冻结窗口（典型 5~10s）前清空图片强缓存、已解析弹幕、
        // 闲置播放器缓冲与空闲连接，避免进程带着未释放的后台预算被冻结后被 LMKD 优先回收。
        deepBackgroundTrimJob = AppScope.ioScope.launch {
            delay(DEEP_BACKGROUND_TRIM_DELAY_MS)
            val shouldEvictIdleConnections = kotlinx.coroutines.withContext(Dispatchers.Main.immediate) {
                if (!canReleaseBackgroundVisuals()) return@withContext null
                val miniPlayer = com.android.purebilibili.feature.video.player.MiniPlayerManager.getInstanceOrNull()
                releaseTransitionVisualCaches()
                releaseBackgroundPageImages()
                com.android.purebilibili.core.util.CardPositionManager.clear()
                com.android.purebilibili.feature.video.screen.releaseBackgroundReturnCards()
                _imageLoader?.memoryCache?.clear()
                com.android.purebilibili.core.plugin.feed.PublicContentImageLoader.clearMemoryCache()
                com.android.purebilibili.feature.video.danmaku.DanmakuSessionFactory.trimCachesForBackground(
                    releaseParsedData = true,
                )
                com.android.purebilibili.feature.home.HomeUpAvatarCacheStore.trimMemoryForBackground()
                releaseRebuildableMemoryCaches()
                miniPlayer?.onMemoryPressureTrim(
                    level = ComponentCallbacks2.TRIM_MEMORY_BACKGROUND,
                    requestIdlePlaybackRelease = true,
                )
                miniPlayer?.needsPlaybackConnections() != true
            }
            if (shouldEvictIdleConnections == null) return@launch
            com.android.purebilibili.feature.comment.dualengine.DualEngineLocalOnnx.release()
            com.android.purebilibili.feature.cast.LocalProxyServer.stopIfIdle()
            if (shouldEvictIdleConnections) {
                NetworkModule.evictIdleConnections()
                if (com.android.purebilibili.core.store.hasPendingLauncherIconSync(this@PureApplication)) {
                    com.android.purebilibili.core.store.flushPendingAppLauncherIconSync(
                        context = this@PureApplication,
                        isInBackgroundProvider = { BackgroundManager.isInBackground },
                        hasActiveBackgroundWorkProvider = {
                            kotlinx.coroutines.withContext(Dispatchers.Main.immediate) {
                                hasActiveBackgroundWorkForLauncherIcon()
                            }
                        },
                    )
                }
            }
        }
    }

    private fun releaseTransitionVisualCaches() {
        com.android.purebilibili.core.ui.transition.VideoCardTransitionSnapshotRegistry.releaseAll()
        com.android.purebilibili.core.ui.transition.NavigationBlurBlendRegistry.releaseAll()
        com.android.purebilibili.feature.settings.SettingsSharedContainerSnapshotRegistry.releaseAll()
        com.android.purebilibili.core.util.CardPositionManager.clearNativeVideoCardLayers()
    }

    private fun releasePageImageReferences() {
        if (!AppPageImageMemory.released) AppPageImageMemory.release()
    }

    private fun canReleaseBackgroundVisuals(): Boolean =
        BackgroundManager.isInBackground && !WebHostBridgeProvider.hasVisibleWebWindow &&
            com.android.purebilibili.feature.video.player.MiniPlayerManager.getInstanceOrNull()
                ?.shouldKeepPlaybackForPipTransition() != true

    private fun releaseBackgroundPageImages(): Boolean {
        if (!canReleaseBackgroundVisuals()) return false
        releasePageImageReferences()
        com.android.purebilibili.core.ui.blur.ChromeBackdropRegistry.releaseAll()
        imageMemoryBudget?.background()
        com.android.purebilibili.core.plugin.feed.PublicContentImageLoader.background()
        return true
    }

    private val telemetryListener by lazy {
        PureApplicationRuntimeConfig.createTelemetryBackgroundStateListener()
    }

    private val startupOrchestrator by lazy { AppStartupOrchestrator() }
    
    //  Coil 图片加载器 - 优化内存和磁盘缓存
    override fun newImageLoader(context: android.content.Context): ImageLoader {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        val memoryCacheBytes = PureApplicationRuntimeConfig.resolveImageMemoryCacheMaxBytes(
            memoryClassMb = activityManager.memoryClass,
            isLowRamDevice = activityManager.isLowRamDevice
        )
        val diskCacheBytes = 100L * 1024 * 1024
        // 图片使用独立连接池与调度预算、禁用 OkHttp 重复磁盘缓存，避免挤占业务 API 长连接和 32MB HTTP 缓存。
        val imageCallFactory = NetworkModule.imageOkHttpClient
        return ImageLoader.Builder(this)
            .biliImagePlaceholders(context)
            .components {
                add(com.android.purebilibili.feature.audio.local.LocalAudioCoverFetcher.Factory(applicationContext))
                add(com.android.purebilibili.core.util.BiliImageQualityInterceptor())
                // 共享网络客户端及 DNS 策略，保留 HTTP 缓存头语义。
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = { imageCallFactory },
                        cacheStrategy = { CacheControlCacheStrategy() },
                    )
                )
                if (Build.VERSION.SDK_INT >= 28) {
                    add(AnimatedImageDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            //  内存缓存预算（移动/平板主仓）
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizeBytes(memoryCacheBytes)
                    .build()
            }
            //  磁盘缓存预算（移动/平板主仓）
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(diskCacheBytes)
                    .build()
            }
            // 常规显示位图默认收敛在 2560px 以内，避免单张无界原图撑爆堆内存；大图预览通过 originalBiliImage() 显式放宽到 4608px。
            .addLastModifiedToFileCacheKey(true)
            .maxBitmapSize(coil3.size.Size(2560, 2560))
            //  优先使用缓存
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            // 保留完整颜色精度；内存由按显示尺寸采样和缓存预算控制。
            // 全局默认关闭 Coil 淡入，避免非首页滚动列表产生双 Painter 合成与减动效冲突；
            // 需要淡入的场景由各自组件按需控制。
            .allowRgb565(false)
            .crossfade(false)
            .build()
            .also {
                _imageLoader = it
                imageMemoryBudget = it.memoryCache?.let(::BackgroundImageCacheBudget)
                if (BackgroundManager.isInBackground &&
                    com.android.purebilibili.feature.video.player.MiniPlayerManager.getInstanceOrNull()
                        ?.shouldKeepPlaybackForPipTransition() != true
                ) {
                    imageMemoryBudget?.background()
                }
            }
    }
    
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            when {
                com.android.purebilibili.feature.message.notification.isPublicWebProcess(this) -> {
                    // 匿名外链进程使用完全独立的数据目录，与 B 站登录态 :web 进程物理隔离。
                    android.webkit.WebView.setDataDirectorySuffix("web_public")
                }
                !com.android.purebilibili.feature.message.notification.isWebProcess(this) -> {
                    android.webkit.WebView.disableWebView()
                }
            }
        }
    }

    @OptIn(
        ExperimentalComposeUiApi::class,
        ExperimentalFoundationApi::class,
        dev.chrisbanes.haze.ExperimentalHazeApi::class,
    )
    override fun onCreate() {
        instance = this
        // 让 core-data 等下层模块的日志也进同一份日志文件（它们不能反向依赖 Logger）。
        com.android.purebilibili.core.util.CoreLogger.sink = { tag, message ->
            com.android.purebilibili.core.util.Logger.d(tag, message)
        }
        if (com.android.purebilibili.feature.message.notification.isLightweightServiceProcess(this)) {
            super.onCreate()
            com.android.purebilibili.feature.message.notification.initializeMessageNotificationProcess(this)
            return
        }

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: android.app.Activity) {
                com.android.purebilibili.core.util.MediaUtils.updateActiveDisplayHdrTypes(activity)
            }
            override fun onActivityCreated(activity: android.app.Activity, savedInstanceState: android.os.Bundle?) = Unit
            override fun onActivityStarted(activity: android.app.Activity) = Unit
            override fun onActivityPaused(activity: android.app.Activity) = Unit
            override fun onActivityStopped(activity: android.app.Activity) = Unit
            override fun onActivitySaveInstanceState(activity: android.app.Activity, outState: android.os.Bundle) = Unit
            override fun onActivityDestroyed(activity: android.app.Activity) = Unit
        })

        AppScope.ioScope.launch { NetworkModule.prewarmNetworkSettings(this@PureApplication) }
        // 尽早在 IO 线程触发冷启及高频首帧必读 SP 文件的异步加载，让后续主线程读取命中内存缓存。
        AppScope.ioScope.launch {
            SettingsManager.prewarmSyncCachePrefs(this@PureApplication)
            com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore
                .startDanmakuSettingsCache(this@PureApplication)
            for (prefsName in STARTUP_PREWARM_PREFS_NAMES) {
                getSharedPreferences(prefsName, Context.MODE_PRIVATE)
            }
            com.android.purebilibili.core.network.WbiKeyManager.prewarmStorage(this@PureApplication)
        }

        ComposeUiFlags.isMediaQueryIntegrationEnabled = true

        // 在效果节点挂载前开放官方窗口背景渲染；只有显式选择窗口背景的
        // 同窗口入口参与，指定源采样和 Miuix 渐进模糊继续使用各自路径。
        dev.chrisbanes.haze.HazeFeatureFlags.isPlatformBackdropEnabled = true

        // Compose 1.13's staggered-grid cache-window prefetch can assign an invalid lane
        // after rapid scroll-to-top and subsequent scrolling. Keep the established prefetcher
        // until the upstream cache-window path is safe for this feed.
        ComposeFoundationFlags.isUsingCacheWindowInStaggeredGrids = false

        // The matching release stack trace resolves to LazyGridKt.keepAroundItems (line 507)
        // calling LazyGridSpanLayoutProvider.getLineConfiguration with an invalid cache line.
        // Regular grids need their own fallback: the staggered-grid flag above does not apply.
        // Retain normal line prefetching while bypassing the default cache-window keepAround path.
        ComposeFoundationFlags.isPreferDefaultCacheWindowOverPrefetchStrategyLazyGrid = false

        // Install the local crash path before theme, StrictMode, or any other startup work. This
        // ensures even an early initialization exception has a private snapshot for feedback.
        LogCollector.init(this)
        com.android.purebilibili.core.performance.ProcessExitContextRecorder.initialize(this)
        CrashReporter.installGlobalExceptionHandler()
        // 冷启动期间先关闭收集，等 DataStore 读取已恢复的隐私设置再按需初始化 Firebase。
        CrashReporter.prepare(this, false)
        AnalyticsHelper.prepare(this, false)
        StartupRecovery.beginLaunch(this)
        if (StartupRecovery.isRecoveryMode) {
            super.onCreate()
            return
        }
        Logger.init(this)
        com.android.purebilibili.core.store.ContentFilterRules.prepareProcessCollector()
        AppScope.ioScope.launch {
            com.android.purebilibili.core.store.ContentFilterRules.collectLocalCommentRules(this@PureApplication)
        }
        AppScope.ioScope.launch {
            com.android.purebilibili.core.ui.observeSystemTouchFeedback(this@PureApplication)
        }
        AppScope.ioScope.launch {
            com.android.purebilibili.core.plugin.PluginManager.awaitPluginReady(
                com.android.purebilibili.core.plugin.BuiltinPluginIds.FEED_FILTER,
                awaitContentRules = false,
            )
            com.android.purebilibili.core.store.ContentFilterRules.collect(
                this@PureApplication,
                com.android.purebilibili.data.repository.BlockedUpRepository.getInstance(this@PureApplication)
                    .getAllBlockedUps().map { users -> users.map { it.mid }.toSet() },
            )
        }
        val commentChecks = com.android.purebilibili.core.coroutines.AccountScopedRequests(AppScope.mainScope)
        commentChecks.observe {}
        com.android.purebilibili.data.repository.CommentRepository.onCommentPosted =
            { reply, oid, type, root, parent, message, account ->
                AppScope.mainScope.launch {
                    if (!commentChecks.isCurrent(account)) return@launch
                    commentChecks.awaitCurrentIdentity()
                    if (!commentChecks.isCurrent(account)) return@launch
                    commentChecks.launch {
                        com.android.purebilibili.feature.comment.visibility.checkPostedComment(
                            this@PureApplication, account, reply, oid, type, root, parent, message,
                        )
                    }
                }
            }
        // 系统退出 Trace 的读取与脱敏可能很慢，不能阻塞 Application.onCreate。
        AppScope.ioScope.launch {
            com.android.purebilibili.core.performance.Android17Diagnostics
                .persistLatestAbnormalExitSnapshot(this@PureApplication)
        }

        // StrictMode 必须装在任何业务代码之前，否则紧接着的 applyThemePreference()
        // 里那次同步偏好读取就漏检了——而那恰恰是最该被看见的一处。
        installStrictModeForDebugBuilds()

        //  [关键] 必须在 super.onCreate() 之前设置！
        // 这样系统在初始化时就能读取到正确的夜间模式配置
        // 新用户内置默认值不再阻塞主线程:profile 不含 theme_mode/语言键,
        // applyThemePreference 不依赖它;应用动作移入 initializeNormalRuntime 的
        // 后台协程,并与首页视觉默认值迁移串行,保证内置 profile 先落地。
        applyThemePreference()
        
        super.onCreate()
        // 避免冷启动在主线程同步执行 ConnectivityManager Binder IPC 与 data_saver SP 加载。
        com.android.purebilibili.core.store.DataSaverState.get(this)
        initializeNormalRuntime()
    }

    /** Called only by the private recovery Activity after an explicit user retry. */
    internal fun retryStartupFromRecovery() {
        if (!StartupRecovery.isRecoveryMode) return
        StartupRecovery.prepareRetry(this)
        Logger.init(this)
        installStrictModeForDebugBuilds()
        applyThemePreference()
        initializeNormalRuntime()
    }

    private fun initializeNormalRuntime() {
        com.android.purebilibili.core.store.VideoDetailSettingsCache.get(this)
        fairMemoryTrimReceiver?.let { unregisterReceiver(it) }
        fairMemoryTrimReceiver = com.android.purebilibili.core.lifecycle.registerFairMemoryReceiver(
            context = this,
            scope = AppScope.ioScope,
            trim = {
                kotlinx.coroutines.withContext(Dispatchers.Main.immediate) {
                    releaseTransitionVisualCaches()
                    releaseBackgroundPageImages()
                    _imageLoader?.memoryCache?.clear()
                    com.android.purebilibili.core.plugin.feed.PublicContentImageLoader.clearMemoryCache()
                    if (canReleaseBackgroundVisuals()) {
                        com.android.purebilibili.feature.video.screen.releaseBackgroundReturnCards()
                        com.android.purebilibili.feature.video.danmaku.DanmakuSessionFactory.trimCachesForBackground(
                            releaseParsedData = true,
                        )
                    }
                }
                com.android.purebilibili.feature.home.HomeUpAvatarCacheStore.trimMemoryForBackground()
                releaseRebuildableMemoryCaches()
                com.android.purebilibili.feature.comment.dualengine.DualEngineLocalOnnx.release()
                com.android.purebilibili.feature.cast.LocalProxyServer.stopIfIdle()
                // 预警只清可重建缓存，不重置播放器、音频会话、画中画或活跃网络连接。
            },
            checkpoint = {
                val (navigation, playback, accountMid) = kotlinx.coroutines.withContext(Dispatchers.Main.immediate) {
                    val playback = com.android.purebilibili.feature.video.player.MiniPlayerManager.getInstanceOrNull()
                        ?.captureForMemoryTermination()
                    val episodeId = com.android.purebilibili.feature.video.player.PlaylistManager.getCurrentItem()
                        ?.takeIf { it.bvid == playback?.bvid && it.cid == playback?.cid }?.epId
                    Triple(
                        com.android.purebilibili.core.lifecycle.FairMemoryNavigationRegistry.capture()?.let {
                            com.android.purebilibili.core.lifecycle.withFairMemoryPlaybackPosition(it, playback, episodeId)
                        },
                        playback,
                        TokenManager.midCache ?: 0L,
                    )
                }
                com.android.purebilibili.feature.video.player.PlaylistManager.checkpointForMemoryTermination()
                if (playback != null) {
                    com.android.purebilibili.core.store.AudioPlaybackProgressStore.save(this, playback)
                }
                com.android.purebilibili.core.lifecycle.FairMemoryRecoveryStore.save(
                    this, navigation, accountMid, NetworkModule.playbackAccount()?.mid ?: accountMid,
                )
            },
        )
        AppScope.ioScope.launch {
            com.android.purebilibili.feature.audio.player.SystemMediaPreferences.observe(this@PureApplication)
        }
        launcherIconUiModeSnapshot = resources.configuration.uiMode
        AppScope.ioScope.launch {
            CacheUtils.clearCacheAutomaticallyIfDue(this@PureApplication)
        }
        AppScope.ioScope.launch {
            com.android.purebilibili.core.store.GithubMirrorStore.save(
                this@PureApplication,
                SettingsManager.getAppUpdateMirrorPreference(this@PureApplication).first(),
            )
        }

        // 启动即确保首页视觉默认值生效：底栏悬浮 + 液态玻璃 + 顶部模糊
        // 冷启动路径不阻塞主线程，迁移改为后台执行。
        // 首次运行的内置默认 profile 在同一协程内先于该迁移应用（串行），
        // 保证最终生效的是内置 profile 的取值,与旧的同步路径语义一致。
        AppScope.ioScope.launch {
            SettingsShareService(this@PureApplication)
                .applyBundledDefaultIfNeeded()
            SettingsManager.ensureHomeVisualDefaults(this@PureApplication)
        }
        startupOrchestrator.runImmediate(::runStartupTask)
        startupOrchestrator.scheduleDeferred(::runStartupTask)
    }

    /**
     * debug 包启用 StrictMode，用于在开发期暴露主线程磁盘 I/O 与网络违规。
     *
     * 使用 [StrictMode.ThreadPolicy.Builder.penaltyLog] 而非 `penaltyDeath()`：
     * 主线程路径上仍存在部分同步偏好与直接 `SharedPreferences` 读取，待彻底迁移完成后再考虑升级为严格门禁。
     * 只在 debug 生效：release/smooth 包不受任何影响。
     */
    private fun installStrictModeForDebugBuilds() {
        if (!BuildConfig.DEBUG) return

        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy.Builder()
                .detectDiskReads()
                .detectDiskWrites()
                .detectNetwork()
                .penaltyLog()
                .build()
        )
        StrictMode.setVmPolicy(
            StrictMode.VmPolicy.Builder()
                .detectLeakedClosableObjects()
                .detectLeakedSqlLiteObjects()
                .penaltyLog()
                .build()
        )
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        val previousUiMode = launcherIconUiModeSnapshot
        super.onConfigurationChanged(newConfig)
        if (com.android.purebilibili.feature.message.notification.isLightweightServiceProcess(this)) return
        if (StartupRecovery.isRecoveryMode) return
        launcherIconUiModeSnapshot = newConfig.uiMode
        if (
            previousUiMode != null &&
            shouldRefreshLauncherIconForNightModeChange(previousUiMode, newConfig.uiMode)
        ) {
            refreshActiveLauncherAliasForNightMode()
        }
    }

    private fun runStartupTask(task: AppStartupTask) {
        Logger.recordStartupStage(task.id)
        when (task.id) {
            "plugin_manager_context_init" -> PluginManager.initialize(this)
            "network_module_init" -> {
                com.android.purebilibili.feature.comment.dualengine.DualEngineRuntime.install(this)
                NetworkModule.init(
                    this,
                    com.android.purebilibili.core.network.CoreNetworkConfig(
                        debug = BuildConfig.DEBUG,
                        allowHardcodedDnsFallback = BuildConfig.ALLOW_HARDCODED_DNS_FALLBACK,
                        log = { level, tag, message, error ->
                            when (level) {
                                "D" -> com.android.purebilibili.core.util.Logger.d(tag, message)
                                "W" -> com.android.purebilibili.core.util.Logger.w(tag, message, error)
                                "E" -> com.android.purebilibili.core.util.Logger.e(tag, message, error)
                            }
                        },
                        reportApiError = { endpoint, code, message ->
                            com.android.purebilibili.core.util.CrashReporter.reportApiError(
                                endpoint = endpoint, httpCode = code, errorMessage = message,
                            )
                        },
                        isPrivacyModeEnabled = SettingsManager::isPrivacyModeEnabledSync,
                    ),
                )
            }
            "token_manager_init" -> TokenManager.init(this)
            "wbi_key_restore" -> WbiKeyManager.restoreFromStorage(this)
            "video_repository_init" -> com.android.purebilibili.data.repository.VideoRepository.init(this)
            "background_manager_init" -> {
                BackgroundManager.init(this)
                BackgroundManager.addListener(backgroundImageTrimListener)
            }
            "player_settings_cache_init" -> com.android.purebilibili.core.store.PlayerSettingsCache.init(this)
            "notification_channel_init" -> createNotificationChannel()
            "message_notification_sync" -> AppScope.ioScope.launch {
                try {
                    com.android.purebilibili.feature.message.notification.MessageNotificationSync.sync(this@PureApplication)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.e("MessageNotification", "Unable to restore notification scheduling", e)
                }
            }
            "playlist_restore" -> initPlaylistRestoreNow()
            "telemetry_init" -> initTelemetryNow()
            "plugin_init" -> initPluginStackNow()
            "dex2oat_profile_install" -> requestDex2OatProfileInstallNow()
        }
    }

    private fun initPlaylistRestoreNow() {
        AppScope.ioScope.launch {
            com.android.purebilibili.feature.video.player.PlaylistManager.init(this@PureApplication)
            kotlinx.coroutines.withContext(Dispatchers.Main.immediate) {
                com.android.purebilibili.feature.video.player.MiniPlayerManager.getInstance(this@PureApplication)
                    .recoverRemoteAudioIfPresent()
            }
        }
    }

    private fun initTelemetryNow() {
        if (!UserAgreementStore.isAccepted(this)) return
        if (!telemetryInitialized.compareAndSet(false, true)) return
        AppScope.mainScope.launch {
            val preferences = try {
                SettingsManager.readTelemetryPreferences(this@PureApplication)
            } catch (error: java.io.IOException) {
                Logger.e("PureApplication", "Unable to read telemetry preferences", error)
                return@launch
            }
            if (preferences.crashTrackingEnabled || preferences.analyticsEnabled) {
                kotlinx.coroutines.withContext(Dispatchers.IO) {
                    com.android.purebilibili.core.util.FirebaseRuntime.ensureInitialized(this@PureApplication)
                }
            }
            initCrashlytics(preferences)
            com.android.purebilibili.core.performance.Android17Diagnostics.initialize(
                this@PureApplication,
                preferences.crashTrackingEnabled,
            )
            initAnalytics(preferences)
            attachTelemetryListener()
        }
    }

    fun onUserAgreementAccepted(
        crashTrackingEnabled: Boolean,
        analyticsEnabled: Boolean,
    ) {
        initTelemetryNow()
        CrashReporter.setEnabled(crashTrackingEnabled)
        com.android.purebilibili.core.performance.Android17Diagnostics.updateEnabled(
            this,
            crashTrackingEnabled,
        )
        AnalyticsHelper.setEnabled(analyticsEnabled)
    }

    private fun initPluginStackNow() {
        PluginManager.register(SponsorBlockPlugin())
        PluginManager.register(Anime4KPlugin())
        PluginManager.register(EyeProtectionPlugin())
        PluginManager.register(TodayWatchPlugin())
        PluginManager.register(CdnRegionPlugin())
        PluginManager.register(HomeFeedAnonymizerPlugin())
        PluginManager.register(DlnaCastPlugin())
        PluginManager.register(GoogleCastPlugin())
        com.android.purebilibili.core.notification.liveupdate.LiveUpdatePreferences.startSync(this@PureApplication)
        com.android.purebilibili.core.notification.liveupdate.CastLiveUpdateCoordinator.start(this@PureApplication)
        //  [BiliPai 移植] 推荐流过滤(默认关闭, 可在插件中心启用)
        PluginManager.register(com.android.purebilibili.feature.plugin.BiliPaiFeedFilterPlugin())
        PluginManager.register(com.android.purebilibili.feature.plugin.SubscriptionFeedPlugin())
        com.android.purebilibili.core.input.gamepad.GamepadControlEngine.initialize(this)
        PluginManager.register(com.android.purebilibili.feature.plugin.GamepadControlPlugin())
        PluginManager.register(com.android.purebilibili.feature.settings.SettingsAssistantPlugin)
        Logger.d(PureApplicationRuntimeConfig.TAG, "Plugin system initialized")

        AppScope.ioScope.launch {
            com.android.purebilibili.core.plugin.bpx.BpxInstaller.ensureLoaded(this@PureApplication)
            com.android.purebilibili.core.plugin.json.JsonPluginManager.initialize(this@PureApplication)
            Logger.d(PureApplicationRuntimeConfig.TAG, " JSON plugin system initialized")
        }

        AppScope.ioScope.launch {
            com.android.purebilibili.feature.download.DownloadManager.init(this@PureApplication)
            com.android.purebilibili.feature.download.DownloadManager.observeDownloadPath(this@PureApplication)
        }

        AppScope.ioScope.launch {
            com.android.purebilibili.core.store.ListenVideoBlacklistStore.ensureLoaded(this@PureApplication)
        }

        AppScope.ioScope.launch {
            SettingsManager.forceDanmakuDefaults(this@PureApplication)
        }

        syncAppIconState()
    }

    private fun requestDex2OatProfileInstallNow() {
        AppScope.ioScope.launch {
            val previousPriority = android.os.Process.getThreadPriority(android.os.Process.myTid())
            try {
                // 更新后首启解压转码大体积 Baseline Profile 时降低线程优先级，避免与 UI/RenderThread/JIT 抢核。
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
                runCatching {
                    ProfileInstaller.writeProfile(this@PureApplication)
                }.onSuccess {
                    Logger.d(PureApplicationRuntimeConfig.TAG, "📦 Requested ART profile installation for dex2oat")
                }.onFailure { throwable ->
                    Logger.w(PureApplicationRuntimeConfig.TAG, "⚠️ ART profile installation request failed", throwable)
                }
            } finally {
                android.os.Process.setThreadPriority(previousPriority)
            }
        }
    }

    private fun attachTelemetryListener() {
        // 监听全局前后台状态，增强会话与崩溃上下文
        BackgroundManager.addListener(telemetryListener)
        if (!BackgroundManager.isInBackground) {
            AnalyticsHelper.onAppForeground()
            CrashReporter.setAppForegroundState(true)
        }
    }
    
    //  初始化 Firebase Crashlytics
    private fun initCrashlytics(preferences: SettingsManager.TelemetryPreferences) {
        try {
            val enabled = preferences.crashTrackingEnabled
            
            CrashReporter.setEnabled(enabled)
            CrashReporter.init(this)
            CrashReporter.installGlobalExceptionHandler()
            
            if (enabled) {
                CrashReporter.syncUserContext(
                    mid = TokenManager.midCache,
                    isVip = TokenManager.isVipCache,
                    privacyModeEnabled = preferences.privacyModeEnabled,
                )
            }
            
            Logger.d(PureApplicationRuntimeConfig.TAG, " Firebase Crashlytics initialized (enabled=$enabled)")
        } catch (e: Exception) {
            android.util.Log.e(PureApplicationRuntimeConfig.TAG, "Failed to init Crashlytics", e)
        }
    }
    
    // � 初始化 Firebase Analytics
    private fun initAnalytics(preferences: SettingsManager.TelemetryPreferences) {
        try {
            val enabled = preferences.analyticsEnabled
            
            //  根据用户设置启用/禁用 Analytics
            AnalyticsHelper.init(this, enabled)
            
            if (enabled) {
                AnalyticsHelper.syncUserContext(
                    mid = TokenManager.midCache,
                    isVip = TokenManager.isVipCache,
                    privacyModeEnabled = preferences.privacyModeEnabled,
                )
                // 记录应用打开事件
                AnalyticsHelper.logAppOpen()
                AnalyticsHelper.logDailyActive(source = "app_start")
            }
            
            Logger.d(PureApplicationRuntimeConfig.TAG, " Firebase Analytics initialized (enabled=$enabled)")
        } catch (e: Exception) {
            android.util.Log.e(PureApplicationRuntimeConfig.TAG, "Failed to init Analytics", e)
        }
    }
    
    // [后台内存优化] 响应系统内存警告
    //
    // 关键取舍：UI_HIDDEN 只代表「用户切到桌面/多任务」，不是内存吃紧。此处不再清理任何缓存
    // ——后台预算收敛由 backgroundImageTrimListener 统一负责。否则用户切回前台时，封面要重新
    // 磁盘解码、代表色要重新聚类、请求要重新握手，正好和底栏切页动画抢主线程。
    private fun trimLightweightServiceProcessMemory(level: Int) {
        if (level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            _imageLoader?.memoryCache?.clear()
            LogCollector.trimForBackground(keepEntries = 50)
            return
        }
        val plan = PureApplicationRuntimeConfig.resolveBackgroundMemoryTrimPlan(level)
        if (!plan.releaseDerivedCaches && !plan.releaseIdleNetworkConnections && !plan.clearImageMemoryCache) return
        if (plan.clearImageMemoryCache) {
            _imageLoader?.memoryCache?.clear()
        }
        if (plan.releaseDerivedCaches) {
            com.android.purebilibili.data.repository.SharedContentRepository.clearDetailCache()
            LogCollector.trimForBackground(keepEntries = 50)
        }
        if (plan.releaseIdleNetworkConnections) {
            AppScope.ioScope.launch {
                NetworkModule.evictIdleConnections()
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (com.android.purebilibili.feature.message.notification.isLightweightServiceProcess(this)) {
            trimLightweightServiceProcessMemory(level)
            return
        }
        if (StartupRecovery.isRecoveryMode) return
        // Android 14 起，前后台生命周期仍会主动回收，系统回调可补充清理。
        val plan = PureApplicationRuntimeConfig.resolveBackgroundMemoryTrimPlan(level)
        if (level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
            plan.clearImageMemoryCache ||
            plan.releaseDerivedCaches
        ) {
            releaseTransitionVisualCaches()
        }
        if (plan.clearImageMemoryCache) {
            releaseBackgroundPageImages()
            if (canReleaseBackgroundVisuals()) {
                com.android.purebilibili.feature.video.screen.releaseBackgroundReturnCards()
            }
        }
        if (plan.imageCacheTrimLevel != null) {
            _imageLoader?.memoryCache?.apply {
                if (plan.clearImageMemoryCache) clear() else trimToSize(size / 2)
            }
            com.android.purebilibili.core.plugin.feed.PublicContentImageLoader.trimMemory(
                clear = plan.clearImageMemoryCache,
            )
            if (plan.clearImageMemoryCache) {
                Logger.d(PureApplicationRuntimeConfig.TAG, "🚨 trim(level=$level), released image memory cache")
            } else {
                Logger.d(PureApplicationRuntimeConfig.TAG, " Low memory trim(level=$level), trimmed image memory cache")
            }
        }
        if (plan.notifyPlayerHeavyOptimization) {
            com.android.purebilibili.feature.video.player.MiniPlayerManager
                .getInstanceOrNull()
                ?.onMemoryPressureTrim(
                    level = level,
                    requestIdlePlaybackRelease = plan.requestIdlePlaybackRelease
                )
        }

        // 联动清理全局静态与单例缓存，降低后台 PSS。仅在系统真的判定本进程已进入后台候选区
        // （BACKGROUND / MODERATE / COMPLETE）或前台临界（RUNNING_CRITICAL）时执行。
        // 壁纸调色板与封面代表色表体积可忽略，重建代价却是「解码 + Palette 聚类」，故不清理。
        if (plan.releaseDerivedCaches) {
            if (canReleaseBackgroundVisuals()) {
                com.android.purebilibili.feature.video.danmaku.DanmakuSessionFactory.trimCachesForBackground(
                    releaseParsedData = plan.clearImageMemoryCache,
                )
            }
            if (plan.clearImageMemoryCache) {
                com.android.purebilibili.feature.home.HomeUpAvatarCacheStore.trimMemoryForBackground()
            }
            releaseRebuildableMemoryCaches()
            AppScope.ioScope.launch {
                com.android.purebilibili.feature.comment.dualengine.DualEngineLocalOnnx.release()
                com.android.purebilibili.feature.cast.LocalProxyServer.stopIfIdle()
            }
        }

        // 释放 OkHttp 空闲连接与 socket 缓冲；没有活跃的后台音频播放时才做。
        // 在主线程读取播放器播放态，Socket 关闭与连接池清理派发到 IO 线程执行。
        if (plan.releaseIdleNetworkConnections) {
            val miniPlayer = com.android.purebilibili.feature.video.player.MiniPlayerManager.getInstanceOrNull()
            if (miniPlayer?.needsPlaybackConnections() != true) {
                AppScope.ioScope.launch {
                    NetworkModule.evictIdleConnections()
                }
            }
        }
    }
    
    @Suppress("RestrictedApi")
    private fun releaseRebuildableMemoryCaches() {
        com.android.purebilibili.data.repository.DanmakuContentRepository.clearCache()
        // 颜色表容量已从 128 扩到 512（见 VideoCardCoverColorStore.MAX_CACHE_SIZE），此处的
        // trimToSize(64) 语义随之从"砍到 128 的一半"变成"砍到 512 的 1/8"：
        // 同样的调用在没有改一行回收代码的情况下变得更激进、更安全。
        // 注意 LruCache.trimToSize 只即时淘汰到 64 条，容量上限仍然是 512，之后随使用自然回涨。
        // 这是刻意的预期行为：回前台时缓存能重新长回来，命中率不会被后台一次清理永久拖低；
        // 不要为了"清干净"把它改成 clear()/evictAll()，那会让每张封面都重走解码 + Palette 聚类。
        com.android.purebilibili.feature.home.components.cards.VideoCardCoverColorStore
            .trimToSize(BACKGROUND_COVER_COLOR_CACHE_MAX_ENTRIES)
        com.android.purebilibili.core.cache.PlayUrlCache.clear()
        com.android.purebilibili.data.repository.VideoRepository.clearVideoDetailCaches()
        com.android.purebilibili.data.repository.VideoRepository.clearSubtitleCueCache()
        com.android.purebilibili.data.repository.VideoCatalogRepository.clearRelatedVideosCache()
        com.android.purebilibili.data.repository.VideoCatalogRepository.clearCreatorCardStatsCache()
        com.android.purebilibili.feature.message.MessageUserInfoLoader.clear()
        com.android.purebilibili.feature.video.danmaku.clearDanmakuBlockRuleMatcherCache()
        com.android.purebilibili.feature.video.viewmodel.sharedVideoCommentCache.clear()
        com.android.purebilibili.feature.video.ui.components.clearReplyPreviewCache()
        com.android.purebilibili.feature.video.ui.components.clearReplyVideoTitleCache()
        com.android.purebilibili.feature.dynamic.components.DynamicEmoteCatalog.clear()
        com.android.purebilibili.data.repository.DynamicRepository.clearDetailSeeds()
        com.android.purebilibili.data.repository.SponsorBlockRepository.clearCache()
        com.android.purebilibili.feature.plugin.LocalSponsorDetector.clearCache()
        com.android.purebilibili.feature.home.components.cards.trimVideoCardOnlineCountStoreForBackground()
        com.android.purebilibili.feature.audio.screen.trimMusicArtworkPaletteCacheForBackground()
        com.android.purebilibili.core.plugin.js.ExternalMediaLaunchStore.trimToSize(4)
        com.airbnb.lottie.model.LottieCompositionCache.getInstance().clear()
        com.android.purebilibili.core.plugin.bpx.BpxSandboxRuntime.clearAllCaches()
        com.android.purebilibili.core.plugin.web.WebSandboxClient.release()
        LogCollector.trimForBackground()
    }

    override fun onLowMemory() {
        super.onLowMemory()
        if (com.android.purebilibili.feature.message.notification.isLightweightServiceProcess(this)) {
            trimLightweightServiceProcessMemory(ComponentCallbacks2.TRIM_MEMORY_COMPLETE)
            return
        }
        if (StartupRecovery.isRecoveryMode) return
        val plan = PureApplicationRuntimeConfig.resolveBackgroundMemoryTrimPlan(
            ComponentCallbacks2.TRIM_MEMORY_COMPLETE
        )
        releaseTransitionVisualCaches()
        releaseBackgroundPageImages()
        if (canReleaseBackgroundVisuals()) {
            com.android.purebilibili.feature.video.screen.releaseBackgroundReturnCards()
        }
        _imageLoader?.memoryCache?.clear()
        com.android.purebilibili.core.plugin.feed.PublicContentImageLoader.clearMemoryCache()
        if (canReleaseBackgroundVisuals()) {
            com.android.purebilibili.feature.video.danmaku.DanmakuSessionFactory.trimCachesForBackground(
                releaseParsedData = true,
            )
        }
        com.android.purebilibili.feature.home.HomeUpAvatarCacheStore.trimMemoryForBackground()
        releaseRebuildableMemoryCaches()
        AppScope.ioScope.launch {
            com.android.purebilibili.feature.comment.dualengine.DualEngineLocalOnnx.release()
            com.android.purebilibili.feature.cast.LocalProxyServer.stopIfIdle()
        }
        if (plan.notifyPlayerHeavyOptimization) {
            com.android.purebilibili.feature.video.player.MiniPlayerManager
                .getInstanceOrNull()
                ?.onMemoryPressureTrim(
                    level = ComponentCallbacks2.TRIM_MEMORY_COMPLETE,
                    requestIdlePlaybackRelease = plan.requestIdlePlaybackRelease
                )
        }
        val miniPlayer = com.android.purebilibili.feature.video.player.MiniPlayerManager.getInstanceOrNull()
        if (miniPlayer?.needsPlaybackConnections() != true) {
            AppScope.ioScope.launch {
                NetworkModule.evictIdleConnections()
            }
        }
        Logger.d(PureApplicationRuntimeConfig.TAG, "🚨 onLowMemory, cleared all caches")
    }

    private fun createNotificationChannel() {
        // 仅在 Android 8.0 (API 26) 及以上需要通知渠道
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            resolveAppNotificationChannels().forEach { spec ->
                val channel = NotificationChannel(spec.id, spec.name, spec.importance).apply {
                    description = spec.description
                    setShowBadge(spec.showBadge)
                    if (spec.silent) {
                        setSound(null, null)
                    }
                }
                notificationManager.createNotificationChannel(channel)
            }
        }
    }
    
    /**
     *  应用主题偏好 - 在 Splash Screen 显示前调用
     * 
     * 这解决了：用户在应用内强制深色模式，但系统是浅色时，启动屏仍然是白色的问题。
     * 通过 AppCompatDelegate.setDefaultNightMode() 强制系统使用正确的深色/浅色模式。
     */
    private fun applyThemePreference() {
        // 同步读取保存的主题设置（必须同步，因为 Splash Screen 马上就会显示）
        val prefs = getSharedPreferences("theme_cache", Context.MODE_PRIVATE)
        val themeModeValue = prefs.getInt("theme_mode", 0)  // 0 = FOLLOW_SYSTEM
        val appLanguage = SettingsManager.getAppLanguageSync(this)
        val themeMode = resolveThemeModePreference(themeModeValue)
        
        val schedule = SettingsManager.getCachedDarkThemeSchedule(this)
        val localTime = java.util.Calendar.getInstance()
        val minuteOfDay = localTime.get(java.util.Calendar.HOUR_OF_DAY) * 60 + localTime.get(java.util.Calendar.MINUTE)
        val nightMode = if (schedule.enabled) {
            if (com.android.purebilibili.feature.settings.isScheduledDarkTheme(schedule, minuteOfDay)) {
                androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
            } else androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
        } else when (themeMode) {
            AppThemeMode.FOLLOW_SYSTEM -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            AppThemeMode.LIGHT -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
            AppThemeMode.DARK -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
        }
        
        applyAppLanguage(appLanguage)
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(nightMode)
        Logger.d(
            PureApplicationRuntimeConfig.TAG,
            " Applied launch preferences: themeMode=$themeModeValue -> resolvedMode=$themeMode, nightMode=$nightMode, appLanguage=${appLanguage.name}"
        )
    }
    
    /**
     *  同步应用图标状态
     * 
     * 在 Application.onCreate 时调用，确保启动器图标与用户偏好一致。
     * 
     * 修复：重装后检测 icon 偏好与 Manifest 默认状态冲突，自动重置为默认图标。
     */
    private fun syncAppIconState() {
        // [Optim] Use IO dispatcher to prevent ANR during startup (PackageManager is heavy)
        AppScope.ioScope.launch {
            try {
                val pm = packageManager
                val packageName = this@PureApplication.packageName
                // 读取用户保存的图标偏好
                val lightIcon = normalizeAppIconKey(
                    SettingsManager.getAppIcon(this@PureApplication).first()
                )
                val darkOverrideEnabled = SettingsManager.getAppIconDarkOverrideEnabled(this@PureApplication).first()
                val darkIcon = normalizeAppIconKey(
                    SettingsManager.getAppIconDark(this@PureApplication).first()
                )
                val currentIcon = com.android.purebilibili.core.store.resolveEffectiveAppIconKey(
                    lightIconKey = lightIcon,
                    darkIconOverrideEnabled = darkOverrideEnabled,
                    darkIconKey = darkIcon,
                    isNightMode = SettingsManager.isSystemNightMode(this@PureApplication),
                )
                val appearance = SettingsManager.getAppIconAppearance(this@PureApplication).first()
                val splashIconVisible = SettingsManager.isSplashIconAnimationEnabledSync(this@PureApplication)
                val iconCachePrefs = this@PureApplication
                    .getSharedPreferences("app_icon_cache", Context.MODE_PRIVATE)
                val cachedIcon = iconCachePrefs.getString("current_icon", null)
                val cachedDarkOverride = iconCachePrefs.getBoolean("dark_icon_override_enabled", false)
                val cachedDarkIcon = iconCachePrefs.getString("dark_icon", null)
                val cachedAppearance = iconCachePrefs.getInt("appearance", Int.MIN_VALUE)
                if (
                    cachedIcon != lightIcon ||
                    cachedDarkOverride != darkOverrideEnabled ||
                    cachedDarkIcon != darkIcon ||
                    cachedAppearance != appearance.storedValue
                ) {
                    val cacheSynced = iconCachePrefs.edit()
                        .putString("current_icon", lightIcon)
                        .putBoolean("dark_icon_override_enabled", darkOverrideEnabled)
                        .putString("dark_icon", darkIcon)
                        .putInt("appearance", appearance.storedValue)
                        .commit()
                    Logger.d(PureApplicationRuntimeConfig.TAG, " Synced app icon cache from DataStore: $currentIcon (success=$cacheSynced)")
                }

                val targetAlias = resolveAppIconLauncherAlias(
                    packageName = packageName,
                    rawKey = currentIcon,
                    splashIconVisible = splashIconVisible,
                    appearance = appearance,
                    themeIconIndex = com.android.purebilibili.core.store.getBiliPaiThemeIconIndexSync(this@PureApplication),
                )

                val targetAliasComponent = android.content.ComponentName(packageName, targetAlias)
                val targetState = pm.getComponentEnabledSetting(targetAliasComponent)
                val hasPendingSync = com.android.purebilibili.core.store.hasPendingLauncherIconSync(this@PureApplication)

                // 主题色切换或前台延迟待提交的新图标会指向原先禁用的入口，不能将其作为重装依据。
                // 其他固定图标沿用既有重装恢复规则。
                if (com.android.purebilibili.core.store.shouldTreatDisabledAliasAsReinstall(
                        currentIconKey = currentIcon,
                        isTargetAliasDisabled = targetState == android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        hasPendingSync = hasPendingSync,
                    )
                ) {
                    Logger.d(PureApplicationRuntimeConfig.TAG, " Detected reinstall: target icon '$currentIcon' is disabled, resetting to '$DEFAULT_APP_ICON_KEY'")

                    SettingsManager.setAppIcon(this@PureApplication, DEFAULT_APP_ICON_KEY)
                    SettingsManager.setAppIconDark(this@PureApplication, DEFAULT_APP_ICON_KEY)

                    com.android.purebilibili.core.store.syncAppLauncherIcon(
                        this@PureApplication,
                        applyImmediately = true,
                    )
                    iconCachePrefs.edit().putString("last_synced_alias", null).apply()
                    Logger.d(PureApplicationRuntimeConfig.TAG, " Reset to default icon: $DEFAULT_APP_ICON_KEY")
                    return@launch
                }

                val lastSyncedAlias = iconCachePrefs.getString("last_synced_alias", null)
                val targetAlreadyActive = targetState == android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                    (currentIcon == DEFAULT_APP_ICON_KEY && splashIconVisible &&
                        appearance == AppIconAppearance.FOLLOW_SYSTEM &&
                        targetState == android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
                @Suppress("DEPRECATION")
                val activeLaunchers = pm.queryIntentActivities(
                    android.content.Intent(android.content.Intent.ACTION_MAIN)
                        .addCategory(android.content.Intent.CATEGORY_LAUNCHER)
                        .setPackage(packageName),
                    0,
                )
                val hasSingleTargetLauncher = activeLaunchers.size == 1 &&
                    activeLaunchers[0].activityInfo?.name == targetAlias
                if (targetAlreadyActive && lastSyncedAlias == targetAlias && hasSingleTargetLauncher && !hasPendingSync) {
                    return@launch
                }

                val hasActiveBackgroundWork = kotlinx.coroutines.withContext(Dispatchers.Main.immediate) {
                    hasActiveBackgroundWorkForLauncherIcon()
                }
                // 若当前没有任何可用桌面入口（例如上次切换中途进程被杀），启动时必须立即恢复，不可继续延迟到后台。
                com.android.purebilibili.core.store.syncAppLauncherIcon(
                    this@PureApplication,
                    applyImmediately = activeLaunchers.isEmpty(),
                    isInBackground = BackgroundManager.isInBackground,
                    hasActiveBackgroundWork = hasActiveBackgroundWork,
                )

                Logger.d(PureApplicationRuntimeConfig.TAG, " Synced app icon state: $currentIcon")
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                android.util.Log.e(PureApplicationRuntimeConfig.TAG, "Failed to sync app icon state", e)
            }
        }
    }

    private fun refreshActiveLauncherAliasForNightMode() {
        val inBackground = BackgroundManager.isInBackground
        val hasActiveBackgroundWork = if (inBackground) hasActiveBackgroundWorkForLauncherIcon() else false
        AppScope.ioScope.launch {
            com.android.purebilibili.core.store.requestNightModeLauncherIconRefresh(
                context = this@PureApplication,
                isInBackground = inBackground,
                hasActiveBackgroundWork = hasActiveBackgroundWork,
            )
        }
    }
}
