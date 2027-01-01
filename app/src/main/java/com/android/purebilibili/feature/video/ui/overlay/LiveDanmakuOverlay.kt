package com.android.purebilibili.feature.video.ui.overlay

import androidx.compose.runtime.key
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.unit.IntSize
import com.android.purebilibili.danmaku.engine.DanmakuClickCapture
import com.android.purebilibili.feature.video.danmaku.DanmakuTapAnchor
import com.android.purebilibili.feature.video.danmaku.createClampedDanmakuTapAnchor
import com.android.purebilibili.feature.video.danmaku.configureAsPassiveDanmakuOverlay
import com.android.purebilibili.feature.live.components.LiveDanmakuActionToolbar
import java.util.IdentityHashMap
import android.graphics.Color as AndroidColor
import android.os.SystemClock
import android.view.ViewGroup
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.android.purebilibili.core.store.DanmakuSettings
import com.android.purebilibili.danmaku.engine.DanmakuEngine
import com.android.purebilibili.danmaku.engine.DanmakuItem
import com.android.purebilibili.danmaku.engine.DanmakuRenderConfig
import com.android.purebilibili.danmaku.engine.DanmakuRenderView
import com.android.purebilibili.feature.live.LiveDanmakuItem
import com.android.purebilibili.feature.video.danmaku.CompiledDanmakuBlockRules
import com.android.purebilibili.feature.video.danmaku.DanmakuTypeFilterSettings
import com.android.purebilibili.feature.video.danmaku.createBitmapDanmaku
import com.android.purebilibili.feature.video.danmaku.resolveCompiledDanmakuBlockRules
import com.android.purebilibili.feature.video.danmaku.resolveDanmakuStrokeWidthPx
import com.android.purebilibili.feature.video.danmaku.resolveDanmakuTextSizePx
import com.android.purebilibili.feature.video.danmaku.resolveDanmakuRenderLayerType
import com.android.purebilibili.feature.video.danmaku.resolveDanmakuPinnedDurationMillis
import com.android.purebilibili.feature.video.danmaku.resolveDanmakuScrollDurationMillis
import com.android.purebilibili.feature.video.danmaku.resolveDanmakuTypeface
import com.android.purebilibili.feature.video.danmaku.resolveDanmakuVisibleLineCount
import com.android.purebilibili.feature.video.danmaku.shouldDisplayStandardDanmaku
import java.util.ArrayDeque
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive

private const val LIVE_BATCH_INTERVAL_MS = 100L

/** 弹幕文本中的 [表情名] 标记，键形态与房间表情映射表对齐。 */
private val EMOTE_TAG_PATTERN = Regex("\\[(.*?)\\]")
private const val LIVE_HISTORY_MS = 20_000L
private const val MAX_ACTIVE_LIVE_DANMAKU = 160
private const val MAX_PENDING_LIVE_DANMAKU = 80
private const val MAX_PENDING_ITEMS_BEFORE_START = 48

private class PendingLiveDanmakuItem(
    val item: LiveDanmakuItem,
    val queuedAtTime: Long
)

/** Live danmaku renderer backed by an append-only, bounded session timeline. */
@Composable
fun LiveDanmakuOverlay(
    danmakuFlow: SharedFlow<LiveDanmakuItem>,
    sessionKey: String,
    active: Boolean,
    interactionEnabled: Boolean,
    onCaptureReady: (((Offset) -> DanmakuClickCapture?)?) -> Unit,
    onUserClick: (Long) -> Unit,
    onReport: (LiveDanmakuItem) -> Unit,
    isFullscreen: Boolean,
    displayArea: Float = 1f,
    danmakuSettings: DanmakuSettings = DanmakuSettings(),
    useIndependentSurface: Boolean = false,
    surfaceVisible: Boolean = true,
    brightnessFactor: Float = 1f,
    videoSurfaceView: android.view.View? = null,
    targetFrameRate: @Composable (DanmakuRenderView?) -> Float = { 0f },
    modifier: Modifier = Modifier
) = key(sessionKey, useIndependentSurface) {
    val context = LocalContext.current
    val density = context.resources.displayMetrics.density
    val safeDisplayArea = resolveSafeLiveDanmakuDisplayArea(displayArea)
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    val latestDanmakuSettings by rememberUpdatedState(danmakuSettings)
    val latestIsFullscreen by rememberUpdatedState(isFullscreen)
    val latestCaptureReady by rememberUpdatedState(onCaptureReady)
    val latestUserClick by rememberUpdatedState(onUserClick)
    val latestReport by rememberUpdatedState(onReport)
    var inViewport by remember { mutableStateOf(false) }
    val renderingActive = active && inViewport
    val adaptiveLightBackground = com.android.purebilibili.feature.video.danmaku.rememberDanmakuAdaptiveLightBackground(
        enabled = renderingActive &&
            com.android.purebilibili.feature.video.danmaku.isDanmakuAutoContrastColor(danmakuSettings.textColor),
        videoSurfaceView = videoSurfaceView,
        displayAreaRatio = safeDisplayArea,
    )
    val latestAdaptiveLightBackground by rememberUpdatedState(adaptiveLightBackground)
    val effectiveInteractionEnabled = interactionEnabled && danmakuSettings.tapInteractionEnabled
    val latestRenderingActive by rememberUpdatedState(renderingActive)
    val sources = remember { IdentityHashMap<DanmakuItem, LiveDanmakuItem>() }
    var selection by remember { mutableStateOf<LiveOverlaySelection?>(null) }
    var renderView by remember { mutableStateOf<DanmakuRenderView?>(null) }
    val targetFrameRateHz = targetFrameRate(renderView)
    var engine by remember { mutableStateOf<DanmakuEngine?>(null) }
    var startTime by remember { mutableLongStateOf(0L) }
    var isStarted by remember { mutableStateOf(false) }
    val activeItems = remember { ArrayDeque<DanmakuItem>() }
    // 排队消息在入队时绑定时间，画面文字样式由渲染器统一配置。
    val pendingItems = remember { ArrayDeque<PendingLiveDanmakuItem>() }
    val pendingItemsBeforeStart = remember { ArrayDeque<LiveDanmakuItem>() }
    val pendingBitmapReplacements = remember { IdentityHashMap<DanmakuItem, DanmakuItem>() }
    val duplicateMerger = remember { LiveDanmakuDuplicateMerger() }
    val inFlightImageDisposables = remember { ArrayDeque<coil3.request.Disposable>() }
    val bitmapStyleGenerationRef = remember { intArrayOf(0) }
    var lastAppliedConfigKey by remember { mutableStateOf<LiveDanmakuConfigKey?>(null) }

    val lastTargetFrameRateRef = remember { floatArrayOf(0f) }
    val lastBrightnessRef = remember { floatArrayOf(Float.NaN) }
    val denseFrameRateThrottledRef = remember { booleanArrayOf(false) }
    val latestTargetFrameRateHz by rememberUpdatedState(targetFrameRateHz)

    fun countRecentActiveDanmaku(currentTimeMs: Long): Int {
        if (!isStarted || activeItems.isEmpty()) return 0
        var count = 0
        for (item in activeItems) {
            if (isWithinLiveDenseDanmakuWindow(item.showAtTime, currentTimeMs)) {
                count++
            }
        }
        return count
    }

    fun applyEffectiveTargetFrameRate(
        targetEngine: DanmakuEngine,
        currentTimeMs: Long = if (isStarted) SystemClock.elapsedRealtime() - startTime else 0L,
    ) {
        val (effectiveHz, nextThrottled) = resolveLiveEmbeddedDanmakuTargetFrameRateHz(
            baseTargetFrameRateHz = latestTargetFrameRateHz,
            useIndependentSurface = useIndependentSurface,
            isFullscreen = latestIsFullscreen,
            activeDanmakuCount = countRecentActiveDanmaku(currentTimeMs),
            currentlyThrottled = denseFrameRateThrottledRef[0],
        )
        denseFrameRateThrottledRef[0] = nextThrottled
        if (lastTargetFrameRateRef[0] != effectiveHz) {
            targetEngine.setTargetFrameRateHz(effectiveHz)
            lastTargetFrameRateRef[0] = effectiveHz
        }
    }

    fun cancelInFlightImageRequests() {
        while (inFlightImageDisposables.isNotEmpty()) {
            inFlightImageDisposables.removeFirst().dispose()
        }
    }

    fun trackImageDisposable(disposable: coil3.request.Disposable) {
        while (inFlightImageDisposables.peekFirst()?.isDisposed == true) {
            inFlightImageDisposables.removeFirst()
        }
        while (inFlightImageDisposables.size >= MAX_ACTIVE_LIVE_DANMAKU * 2) {
            inFlightImageDisposables.removeFirst().dispose()
        }
        if (!disposable.isDisposed) {
            inFlightImageDisposables.addLast(disposable)
        }
    }

    fun applyAsyncEmoteBitmapUpdate(
        targetEngine: DanmakuEngine,
        targetItem: DanmakuItem,
        updatedBitmap: android.graphics.Bitmap,
        expectedStyleGeneration: Int,
    ) {
        if (engine !== targetEngine ||
            bitmapStyleGenerationRef[0] != expectedStyleGeneration ||
            !sources.containsKey(targetItem)
        ) {
            return
        }
        val replacement = DanmakuItem().apply {
            bitmap = updatedBitmap
            bitmapWidth = targetItem.bitmapWidth
            bitmapHeight = targetItem.bitmapHeight
        }
        // 按 100ms 批次合并回填，避免高密表情弹幕逐条触发全量 remeasureData + typesetting。
        pendingBitmapReplacements[targetItem] = replacement
    }

    AndroidView(
        factory = { viewContext ->
            DanmakuRenderView(
                context = viewContext,
                usesIndependentSurface = useIndependentSurface,
            ).apply {
                configureAsPassiveDanmakuOverlay()
                setBackgroundColor(AndroidColor.TRANSPARENT)
                setSurfaceOverlayVisible(surfaceVisible)
                this.engine.setTargetFrameRateHz(targetFrameRateHz)
                lastTargetFrameRateRef[0] = targetFrameRateHz
                this.engine.setBrightnessFactor(brightnessFactor)
                lastBrightnessRef[0] = brightnessFactor
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                renderView = this
                engine = this.engine
                startTime = SystemClock.elapsedRealtime()
                isStarted = true
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { viewportSize = it }
            .onGloballyPositioned { coordinates ->
                val bounds = coordinates.boundsInWindow()
                inViewport = coordinates.isAttached && bounds.width > 0f && bounds.height > 0f &&
                    bounds.overlaps(coordinates.findRootCoordinates().boundsInWindow())
            },
        update = { view ->
            view.setSurfaceOverlayVisible(surfaceVisible)
            applyEffectiveTargetFrameRate(view.engine)
            if (lastBrightnessRef[0] != brightnessFactor) {
                view.engine.setBrightnessFactor(brightnessFactor)
                lastBrightnessRef[0] = brightnessFactor
            }
            val viewportWidthPx = viewportSize.width.takeIf { it > 0 } ?: view.width
            val viewportHeightPx = viewportSize.height.takeIf { it > 0 } ?: view.height
            val configKey = LiveDanmakuConfigKey(
                opacity = danmakuSettings.opacity,
                fontScale = danmakuSettings.fontScale,
                fontWeight = danmakuSettings.fontWeight,
                strokeWidth = danmakuSettings.strokeWidth,
                scrollDurationSeconds = danmakuSettings.scrollDurationSeconds,
                speed = danmakuSettings.speed,
                scrollFixedVelocity = danmakuSettings.scrollFixedVelocity,
                lineHeight = danmakuSettings.lineHeight,
                massiveMode = danmakuSettings.massiveMode,
                staticDurationSeconds = danmakuSettings.staticDurationSeconds,
                textColor = danmakuSettings.textColor,
                adaptiveLightBackground = adaptiveLightBackground,
                safeDisplayArea = safeDisplayArea,
                isFullscreen = isFullscreen,
                density = density,
                viewportWidthPx = viewportWidthPx,
                viewportHeightPx = viewportHeightPx,
            )
            if (lastAppliedConfigKey != configKey) {
                lastAppliedConfigKey = configKey
                view.engine.updateConfig(
                    resolveLiveDanmakuRenderConfig(
                        danmakuSettings = danmakuSettings,
                        displayArea = safeDisplayArea,
                        isFullscreen = isFullscreen,
                        density = density,
                        viewportWidthPx = viewportWidthPx,
                        viewportHeightPx = viewportHeightPx,
                        adaptiveLightBackground = adaptiveLightBackground,
                    )
                )
            }
        }
    )

    fun dismissSelection() {
        engine?.clearClickSelection()
        selection = null
    }

    LaunchedEffect(engine, renderingActive) {
        if (renderingActive) engine?.start(SystemClock.elapsedRealtime() - startTime)
        else {
            engine?.stop()
            cancelInFlightImageRequests()
            pendingItems.clear()
            pendingItemsBeforeStart.clear()
            pendingBitmapReplacements.clear()
            duplicateMerger.clear()
            denseFrameRateThrottledRef[0] = false
            sources.clear()
            activeItems.clear()
        }
    }

    LaunchedEffect(danmakuSettings.mergeDuplicates) {
        if (!danmakuSettings.mergeDuplicates) {
            duplicateMerger.clear()
        }
    }

    DisposableEffect(engine, renderView, renderingActive, effectiveInteractionEnabled, isFullscreen, safeDisplayArea) {
        val currentEngine = engine
        val view = renderView
        dismissSelection()
        if (renderingActive && effectiveInteractionEnabled && currentEngine != null && view != null) {
            currentEngine.setOnItemClickListener { rendered, rect, point ->
                val source = sources[rendered]
                if (source == null || source.isSystem) {
                    dismissSelection()
                } else {
                    val location = IntArray(2)
                    view.getLocationInWindow(location)
                    selection = LiveOverlaySelection(
                        rendered,
                        source,
                        createClampedDanmakuTapAnchor(
                            itemLeftLocal = rect.left,
                            itemTopLocal = rect.top,
                            itemRightLocal = rect.right,
                            itemBottomLocal = rect.bottom,
                            tapXLocal = point.x,
                            viewportOriginX = location[0].toFloat(),
                            viewportOriginY = location[1].toFloat(),
                            viewportWidth = view.width.toFloat(),
                            viewportHeight = view.height.toFloat(),
                        ),
                    )
                }
            }
            latestCaptureReady { windowPoint ->
                val location = IntArray(2)
                view.getLocationInWindow(location)
                val x = windowPoint.x - location[0]
                val y = windowPoint.y - location[1]
                selection = null
                if (x >= 0f && y >= 0f && x < view.width && y < view.height) currentEngine.captureClick(x, y)
                else { currentEngine.clearClickSelection(); null }
            }
        } else {
            latestCaptureReady(null)
        }
        onDispose {
            currentEngine?.setOnItemClickListener(null)
            currentEngine?.clearClickSelection()
            latestCaptureReady(null)
            selection = null
        }
    }

    selection?.takeIf { renderingActive && effectiveInteractionEnabled }?.let { selected ->
        LiveDanmakuActionToolbar(
            item = selected.source,
            anchor = selected.anchor,
            onDismiss = { dismissSelection() },
            onUserClick = { dismissSelection(); latestUserClick(selected.source.uid) },
            onReport = { dismissSelection(); latestReport(selected.source) },
        )
    }

    LaunchedEffect(engine, isStarted, renderingActive) {
        if (!renderingActive) return@LaunchedEffect
        while (isActive) {
            val currentEngine = engine
            if (currentEngine != null && isStarted) {
                val currentTime = SystemClock.elapsedRealtime() - startTime
                val settings = latestDanmakuSettings

                while (pendingItemsBeforeStart.isNotEmpty()) {
                    pendingItems.addLast(
                        PendingLiveDanmakuItem(
                            item = pendingItemsBeforeStart.removeFirst(),
                            queuedAtTime = currentTime
                        )
                    )
                }

                if (pendingItems.isNotEmpty()) {
                    // 排队及引擎提交留在主线程；表情测量与基础光栅化在后台串行完成。
                    val drainedBatch = ArrayList<PendingLiveDanmakuItem>(pendingItems.size)
                    while (pendingItems.isNotEmpty()) drainedBatch.add(pendingItems.removeFirst())
                    val pendingBatch = if (settings.mergeDuplicates) {
                        val mergedItems = duplicateMerger.mergeBatch(
                            items = drainedBatch.map { it.item },
                            nowMs = currentTime,
                            enabled = true,
                            windowMs = settings.duplicateMergeWindowMs.toLong(),
                        )
                        mergedItems.map { PendingLiveDanmakuItem(item = it, queuedAtTime = currentTime) }
                    } else {
                        drainedBatch
                    }
                    if (pendingBatch.isNotEmpty()) {
                        val currentTextSize = resolveDanmakuTextSizePx(
                            density = density,
                            fontScale = settings.fontScale,
                            isFullscreen = latestIsFullscreen,
                        )
                        val currentTypeface = resolveDanmakuTypeface(settings.fontWeight)
                        val currentStrokeWidth = resolveDanmakuStrokeWidthPx(density, settings.strokeWidth)
                        val currentTextColorOverride = com.android.purebilibili.feature.video.danmaku
                            .resolveDanmakuTextPalette(settings.textColor, latestAdaptiveLightBackground)
                            .textColorOverride
                        val imageRequests = mutableListOf<() -> coil3.request.Disposable>()
                        val styleGeneration = bitmapStyleGenerationRef[0]
                        val batch = withContext(Dispatchers.Default) {
                            pendingBatch.map { pending ->
                                createLiveDanmakuItem(
                                    item = pending.item,
                                    currentTime = pending.queuedAtTime,
                                    staticDanmakuToScroll = settings.staticDanmakuToScroll,
                                    textSizePx = currentTextSize,
                                    typeface = currentTypeface,
                                    strokeWidthPx = currentStrokeWidth,
                                    textColorOverride = currentTextColorOverride,
                                    onBitmapUpdated = { renderedItem, updatedBitmap ->
                                        applyAsyncEmoteBitmapUpdate(
                                            targetEngine = currentEngine,
                                            targetItem = renderedItem,
                                            updatedBitmap = updatedBitmap,
                                            expectedStyleGeneration = styleGeneration,
                                        )
                                    },
                                    context = context,
                                    deferredImageRequests = imageRequests,
                                )
                            }
                        }
                        if (!latestRenderingActive || engine !== currentEngine) return@LaunchedEffect
                        // 排队时间较久的消息以当前时间入场，避免使用已过期的时间戳。
                        val readyTime = SystemClock.elapsedRealtime() - startTime + 50L
                        batch.forEachIndexed { index, it ->
                            sources[it] = pendingBatch[index].item
                            it.showAtTime = maxOf(it.showAtTime, readyTime)
                            activeItems.addLast(it)
                        }
                        appendLiveDanmakuBatch(batch, currentEngine::append)
                        // 图片回调在基础位图入队引擎后再启动，命中内存缓存时也能直接走 updateBitmapItems。
                        imageRequests.forEach { request -> trackImageDisposable(request()) }
                    }
                }

                if (pendingBitmapReplacements.isNotEmpty()) {
                    val flushMap = IdentityHashMap<DanmakuItem, DanmakuItem>(pendingBitmapReplacements.size)
                    pendingBitmapReplacements.forEach { (item, replacement) ->
                        if (sources.containsKey(item)) {
                            flushMap[item] = replacement
                        }
                    }
                    pendingBitmapReplacements.clear()
                    if (flushMap.isNotEmpty()) {
                        currentEngine.updateBitmapItems(flushMap)
                    }
                }

                var trimBefore = currentTime - LIVE_HISTORY_MS
                while (activeItems.isNotEmpty() &&
                    (activeItems.first.showAtTime < trimBefore || activeItems.size > MAX_ACTIVE_LIVE_DANMAKU)
                ) {
                    val removed = activeItems.removeFirst()
                    sources.remove(removed)
                    pendingBitmapReplacements.remove(removed)
                    if (selection?.rendered === removed) dismissSelection()
                    trimBefore = maxOf(trimBefore, removed.showAtTime + 1L)
                }
                // 同批消息可能共享时间戳，引擎按时间整批清理，来源表也必须同步移除。
                while (activeItems.isNotEmpty() && activeItems.first.showAtTime < trimBefore) {
                    val removed = activeItems.removeFirst()
                    sources.remove(removed)
                    pendingBitmapReplacements.remove(removed)
                    if (selection?.rendered === removed) dismissSelection()
                }
                currentEngine.trimBefore(trimBefore)
                applyEffectiveTargetFrameRate(currentEngine, currentTime)
            }
            delay(LIVE_BATCH_INTERVAL_MS)
        }
    }

    LaunchedEffect(
        engine,
        isStarted,
        danmakuSettings.fontScale,
        danmakuSettings.fontWeight,
        danmakuSettings.strokeWidth,
        danmakuSettings.textColor,
        adaptiveLightBackground,
        isFullscreen,
    ) {
        val currentEngine = engine ?: return@LaunchedEffect
        if (!isStarted) return@LaunchedEffect
        val targets = activeItems.mapNotNull { active ->
            if (active.bitmap == null) return@mapNotNull null
            val source = sources[active] ?: return@mapNotNull null
            active to source
        }
        if (targets.isEmpty()) return@LaunchedEffect
        val textSizePx = resolveDanmakuTextSizePx(density, danmakuSettings.fontScale, isFullscreen)
        val typeface = resolveDanmakuTypeface(danmakuSettings.fontWeight)
        val strokeWidthPx = resolveDanmakuStrokeWidthPx(density, danmakuSettings.strokeWidth)
        val textColorOverride = com.android.purebilibili.feature.video.danmaku
            .resolveDanmakuTextPalette(danmakuSettings.textColor, adaptiveLightBackground)
            .textColorOverride
        val staticToScroll = danmakuSettings.staticDanmakuToScroll
        val imageRequests = mutableListOf<() -> coil3.request.Disposable>()
        val styleGeneration = ++bitmapStyleGenerationRef[0]
        cancelInFlightImageRequests()
        pendingBitmapReplacements.clear()
        val replacements = withContext(Dispatchers.Default) {
            val map = IdentityHashMap<DanmakuItem, DanmakuItem>(targets.size)
            targets.forEach { (oldItem, sourceItem) ->
                val rebuilt = createLiveDanmakuItem(
                    item = sourceItem,
                    currentTime = oldItem.showAtTime - 50L,
                    staticDanmakuToScroll = staticToScroll,
                    textSizePx = textSizePx,
                    typeface = typeface,
                    strokeWidthPx = strokeWidthPx,
                    textColorOverride = textColorOverride,
                    onBitmapUpdated = { _, updatedBitmap ->
                        applyAsyncEmoteBitmapUpdate(
                            targetEngine = currentEngine,
                            targetItem = oldItem,
                            updatedBitmap = updatedBitmap,
                            expectedStyleGeneration = styleGeneration,
                        )
                    },
                    context = context,
                    deferredImageRequests = imageRequests,
                )
                if (rebuilt.bitmap != null) {
                    map[oldItem] = rebuilt
                }
            }
            map
        }
        if (engine !== currentEngine || replacements.isEmpty()) return@LaunchedEffect
        currentEngine.updateBitmapItems(replacements)
        imageRequests.forEach { request -> trackImageDisposable(request()) }
    }

    var compiledBlockRules by remember { mutableStateOf(CompiledDanmakuBlockRules.EMPTY) }
    LaunchedEffect(danmakuSettings.blockRules) {
        val rules = danmakuSettings.blockRules
        compiledBlockRules = if (rules.isEmpty()) {
            CompiledDanmakuBlockRules.EMPTY
        } else {
            withContext(Dispatchers.Default) {
                resolveCompiledDanmakuBlockRules(rules)
            }
        }
    }
    val filterSnapshotRef = remember { AtomicReference(LiveDanmakuFilterSnapshot()) }
    SideEffect {
        filterSnapshotRef.set(
            LiveDanmakuFilterSnapshot(
                renderingActive = renderingActive,
                typeFilter = DanmakuTypeFilterSettings(
                    allowScroll = danmakuSettings.allowScroll,
                    allowTop = danmakuSettings.allowTop,
                    allowBottom = danmakuSettings.allowBottom,
                    allowColorful = danmakuSettings.allowColorful,
                    allowSpecial = danmakuSettings.allowSpecial,
                ),
                blockRules = compiledBlockRules,
            )
        )
    }

    LaunchedEffect(danmakuFlow) {
        danmakuFlow
            .filter { item -> shouldAcceptLiveOverlayDanmaku(item, filterSnapshotRef.get()) }
            .flowOn(Dispatchers.Default)
            .collect { item ->
                if (!latestRenderingActive) return@collect
                val currentEngine = engine
                if (!isStarted || currentEngine == null || startTime == 0L) {
                    if (pendingItemsBeforeStart.size >= MAX_PENDING_ITEMS_BEFORE_START) {
                        pendingItemsBeforeStart.removeFirst()
                    }
                    pendingItemsBeforeStart.addLast(item)
                    return@collect
                }

                val currentTime = SystemClock.elapsedRealtime() - startTime
                if (pendingItems.size >= MAX_PENDING_LIVE_DANMAKU) {
                    pendingItems.removeFirst()
                }
                pendingItems.addLast(PendingLiveDanmakuItem(item, currentTime))
            }
    }

    DisposableEffect(Unit) {
        onDispose {
            cancelInFlightImageRequests()
            engine?.setTargetFrameRateHz(0f)
            engine?.close()
            renderView?.releaseRenderer()
            // 队列中的表情位图由弹幕引擎的渲染数据持有，这里只清理引用不主动回收。
            sources.clear()
            activeItems.clear()
            pendingItems.clear()
            pendingItemsBeforeStart.clear()
            pendingBitmapReplacements.clear()
            duplicateMerger.clear()
            denseFrameRateThrottledRef[0] = false
            isStarted = false
            engine = null
            renderView = null
        }
    }
}

private data class LiveDanmakuConfigKey(
    val opacity: Float,
    val fontScale: Float,
    val fontWeight: Int,
    val strokeWidth: Float,
    val scrollDurationSeconds: Float,
    val speed: Float,
    val scrollFixedVelocity: Boolean,
    val lineHeight: Float,
    val massiveMode: Boolean,
    val staticDurationSeconds: Float,
    val textColor: Int,
    val adaptiveLightBackground: Boolean,
    val safeDisplayArea: Float,
    val isFullscreen: Boolean,
    val density: Float,
    val viewportWidthPx: Int,
    val viewportHeightPx: Int,
)

private data class LiveOverlaySelection(
    val rendered: DanmakuItem,
    val source: LiveDanmakuItem,
    val anchor: DanmakuTapAnchor,
)

internal data class LiveDanmakuFilterSnapshot(
    val renderingActive: Boolean = false,
    val typeFilter: DanmakuTypeFilterSettings = DanmakuTypeFilterSettings(),
    val blockRules: CompiledDanmakuBlockRules = CompiledDanmakuBlockRules.EMPTY,
)

internal fun shouldAcceptLiveOverlayDanmaku(
    item: LiveDanmakuItem,
    snapshot: LiveDanmakuFilterSnapshot,
): Boolean {
    if (!snapshot.renderingActive) return false
    if (item.isSuperChat && !snapshot.typeFilter.allowSpecial) {
        return false
    }
    if (!item.isSuperChat && !shouldDisplayStandardDanmaku(item.mode, item.color, snapshot.typeFilter)) {
        return false
    }
    val userHash = item.uid.takeIf { it > 0L }?.toString().orEmpty()
    if (snapshot.blockRules.matches(item.text, userHash)) {
        return false
    }
    return true
}

private fun createLiveDanmakuItem(
    item: LiveDanmakuItem,
    currentTime: Long,
    staticDanmakuToScroll: Boolean,
    textSizePx: Float,
    typeface: android.graphics.Typeface,
    strokeWidthPx: Float,
    textColorOverride: Int,
    onBitmapUpdated: (DanmakuItem, android.graphics.Bitmap) -> Unit,
    context: android.content.Context,
    deferredImageRequests: MutableList<() -> coil3.request.Disposable>,
): DanmakuItem {
    val layerType = resolveDanmakuRenderLayerType(item.mode, staticDanmakuToScroll)
    val baseTextColor = if (item.color == 0) AndroidColor.WHITE else (0xFF000000 or item.color.toLong()).toInt()
    val textColor = if (textColorOverride != 0) textColorOverride else baseTextColor
    val showAtTime = currentTime + 50L

    // 专属表情弹幕与内嵌表情在画面上光栅化为图文位图；纯文字消息仍走文本渲染，
    // 不发起图片加载。消息级 emots 优先于房间表情全局表。
    val directEmoteUrl = item.emoticon?.url ?: item.emoticonUrl
    val extraEmotes = buildMap {
        item.inlineEmotes.forEach { (key, emote) ->
            if (emote.url.isNotBlank()) put(key, emote.url)
        }
        if (directEmoteUrl != null && directEmoteUrl.isNotBlank()) {
            put(item.text, directEmoteUrl)
        }
    }
    // 房间表情包表情（如"[等着]"）通常不带消息级 emots，只存在于全局映射表；
    // 文本含中括号标记且任一标记能命中映射表时同样走位图路径。
    val hasMappedRoomEmote = extraEmotes.isEmpty() && item.text.contains('[') && run {
        val emoteMap = com.android.purebilibili.feature.live.components.DanmakuEmoticonMapper.emoticonMap.value
        emoteMap.isNotEmpty() && EMOTE_TAG_PATTERN.findAll(item.text).any { match ->
            val key = match.groupValues[1]
            emoteMap.containsKey(key) || emoteMap.containsKey("[$key]")
        }
    }
    if (extraEmotes.isNotEmpty() || hasMappedRoomEmote) {
        val bitmapItem = createBitmapDanmaku(
            context = context,
            text = item.text,
            textColor = textColor,
            textSize = textSizePx,
            layerType = layerType,
            showAtTime = showAtTime,
            enableEmoticon = true,
            typeface = typeface,
            strokeWidth = strokeWidthPx,
            extraEmotes = extraEmotes,
            emoteAspectRatios = buildMap {
                item.inlineEmotes.forEach { (key, emote) ->
                    put(key, emote.width.toFloat() / emote.height.coerceAtLeast(1))
                }
                item.emoticon?.let { emote ->
                    put(item.text, emote.width.toFloat() / emote.height.coerceAtLeast(1))
                }
            },
            onBitmapUpdated = onBitmapUpdated,
            deferredImageRequests = deferredImageRequests,
        )
        bitmapItem.isSelf = item.isSelf
        return bitmapItem
    }

    return DanmakuItem().apply {
        text = item.text
        this.textColor = textColor
        this.layerType = layerType
        this.showAtTime = showAtTime
        isSelf = item.isSelf
    }
}
