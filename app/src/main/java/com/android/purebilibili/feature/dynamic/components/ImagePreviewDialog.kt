// 文件路径: feature/dynamic/components/ImagePreviewDialog.kt
package com.android.purebilibili.feature.dynamic.components

import com.android.purebilibili.core.ui.liquidglass.primitives.withGlassCorners
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import kotlinx.coroutines.ensureActive
import com.android.purebilibili.core.ui.AppContentColors

import coil3.network.NetworkHeaders
import coil3.network.httpHeaders

import coil3.request.crossfade
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppStatusPillHost
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText

import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppChromeSizeTokens

import com.android.purebilibili.core.ui.LocalAppButtonSlotColorCorrectionEnabled
import com.android.purebilibili.core.ui.MediaContrastPalette

import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel

import android.animation.ValueAnimator
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import android.view.Window
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.android.purebilibili.core.ui.components.appActionClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppHorizontalPager as HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
//  Material Icons
import androidx.compose.material3.*
import com.android.purebilibili.core.ui.components.AppFilledIconButton
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppIconButtonDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import coil3.Image
import coil3.imageLoader
import com.android.purebilibili.core.util.originalBiliImage
import coil3.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContextWrapper
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.toArgb
import com.android.purebilibili.core.ui.LocalPredictiveBackGestureEnabled
import com.android.purebilibili.core.ui.rememberAppShareIcon
import com.android.purebilibili.core.ui.setWindowNavigationBarColor
import com.android.purebilibili.core.ui.rememberAppLikeFilledIcon
import com.android.purebilibili.core.ui.rememberAppLikeIcon
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isFinite
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.media3.common.Player
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.rounded.ScreenRotation
import com.android.purebilibili.core.ui.rememberAppRefreshIcon
import com.android.purebilibili.core.ui.rememberAppChevronDownIcon
import com.android.purebilibili.core.ui.rememberAppChevronUpIcon
import com.android.purebilibili.core.ui.rememberAppClearIcon
import com.android.purebilibili.core.ui.rememberAppCollectionIcon
import com.android.purebilibili.core.ui.rememberAppDownloadIcon
import com.android.purebilibili.core.ui.rememberAppLinkIcon
import com.android.purebilibili.core.ui.rememberAppPhotoIcon
import com.android.purebilibili.core.ui.rememberAppPlayIcon
import com.android.purebilibili.core.ui.rememberAppQualityIcon
import com.android.purebilibili.core.ui.rememberAppVisibilityOffIcon
import com.android.purebilibili.core.ui.rememberAppVisibilityOnIcon
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.motion.emphasizedEnterTween
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import com.android.purebilibili.feature.home.components.BottomBarMatchedLiquidDock
import com.android.purebilibili.feature.home.components.LocalLiquidGlassRenderConfig
import top.yukonga.miuix.kmp.blur.Backdrop
import com.android.purebilibili.core.ui.motion.emphasizedExitTween
import com.android.purebilibili.core.ui.motion.interactiveSnapSpring
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.util.FormatUtils
import java.io.File
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppStatusPillBus

/**
 *  图片预览对话框 - 支持左右滑动切换和3D立体动画
 */

internal const val IMAGE_PREVIEW_BACKDROP_TAG = "image_preview_backdrop"
internal const val IMAGE_PREVIEW_PAGE_TAG = "image_preview_page"
internal const val IMAGE_PREVIEW_COMMENT_PANEL_TAG = "image_preview_comment_panel"
internal const val IMAGE_PREVIEW_ORIGINAL_CHIP_TAG = "image_preview_original_chip"
internal const val IMAGE_PREVIEW_PAGE_INDICATOR_TAG = "image_preview_page_indicator"
private const val IMAGE_PREVIEW_SHARE_CACHE_MAX_AGE_MS = 24L * 60L * 60L * 1000L

/**
 * 按轴分别给出水平/垂直圆角的轮廓，抵消 graphicsLayer 非均匀缩放造成的椭圆拉伸。
 * 圆角值逐帧变化，Outline 在 createOutline 内按当帧 px 生成。
 */
private class CounterScaledCornerShape(
    private val horizontalDp: Float,
    private val verticalDp: Float
) : androidx.compose.ui.graphics.Shape {
    override fun createOutline(
        size: androidx.compose.ui.geometry.Size,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        density: androidx.compose.ui.unit.Density
    ): androidx.compose.ui.graphics.Outline {
        val horizontalPx = with(density) { horizontalDp.dp.toPx() }
        val verticalPx = with(density) { verticalDp.dp.toPx() }
        return androidx.compose.ui.graphics.Outline.Rounded(
            androidx.compose.ui.geometry.RoundRect(
                rect = androidx.compose.ui.geometry.Rect(
                    left = 0f,
                    top = 0f,
                    right = size.width,
                    bottom = size.height
                ),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(horizontalPx, verticalPx)
            )
        )
    }
}

/** 导航栏颜色用短动画过渡，替代进出场瞬间的硬切。Android 15+ 强制透明时自动短路。 */
private fun animateWindowNavigationBarColor(window: Window?, targetColor: Int, durationMillis: Long = 180L) {
    if (window == null) return
    val from = window.navigationBarColor
    if (from == targetColor) return
    ValueAnimator.ofArgb(from, targetColor).apply {
        this.duration = durationMillis
        addUpdateListener { setWindowNavigationBarColor(window, it.animatedValue as Int) }
        start()
    }
}

private data class ImagePreviewOverlayRequest(
    val token: Long,
    val hostWindowId: Int,
    val images: List<String>,
    val livePhotoVideos: Map<String, String>,
    val initialIndex: Int,
    val sourceRect: androidx.compose.ui.geometry.Rect?,
    val sourceRects: Map<Int, androidx.compose.ui.geometry.Rect>,
    val activeSourceRect: androidx.compose.ui.geometry.Rect? = sourceRect,
    val sourceKey: String? = null,
    val sourceCornerRadiusDp: Float,
    val textContent: ImagePreviewTextContent?,
    val defaultTextVisible: Boolean,
    val onImageLongPress: ((String) -> Unit)?,
    val publicContent: Boolean = false,
    val sourcePageMotion: ImagePreviewPageMotion?,
    val onPageSelected: ((Int) -> Unit)?,
    val onDismiss: () -> Unit
)

internal fun doesImagePreviewMatchWindow(
    requestHostWindowId: Int?,
    currentHostWindowId: Int,
): Boolean = requestHostWindowId != null && requestHostWindowId == currentHostWindowId

private tailrec fun unwrapImagePreviewActivity(context: Context): Activity? = when (context) {
    is Activity -> context
    is android.content.ContextWrapper -> unwrapImagePreviewActivity(context.baseContext)
    else -> null
}

@Composable
private fun rememberImagePreviewHostWindowId(): Int {
    val context = LocalContext.current
    val view = LocalView.current
    return remember(context, view) {
        System.identityHashCode(unwrapImagePreviewActivity(context) ?: view.rootView)
    }
}

/**
 * 源缩略图在图片预览打开期间应隐藏，否则飞出的图片会与原位卡片重影；
 * overlay request 在回位动画结束后才清空，因此卡片等「飞回落地」才恢复。
 * 匹配规则：捕获的 bounds 中心落在当前页来源矩形外扩 8px 范围内。
 */
@Composable
fun isImagePreviewSourceHidden(
    bounds: androidx.compose.ui.geometry.Rect?,
    sourceKey: String? = null,
): Boolean = isImagePreviewSourceHidden(sourceKey = sourceKey) { bounds }

/**
 * 惰性判定原位缩略图是否应隐藏：
 * - 直接订阅 Compose 快照状态，避免每张缩略图启动 2 个 Lifecycle Flow 收集协程；
 * - 预览未打开或已通过 [sourceKey] 判定时完全不调用 [boundsProvider]，消除滚动组合期无谓的 `boundsInWindow()`。
 */
@Composable
fun isImagePreviewSourceHidden(
    sourceKey: String? = null,
    boundsProvider: () -> androidx.compose.ui.geometry.Rect?,
): Boolean {
    val hostWindowId = rememberImagePreviewHostWindowId()
    val latestBoundsProvider = rememberUpdatedState(boundsProvider)
    val hidden by remember(hostWindowId, sourceKey) {
        derivedStateOf {
            val activeKey = ImagePreviewOverlayController.activeSourceKeysState.value[hostWindowId]
            // 身份匹配优先：九宫格等入口用图片 URL 判定，不受窗口坐标/缩放差异影响。
            if (sourceKey != null && activeKey != null) {
                return@derivedStateOf sourceKey == activeKey
            }
            val sourceRect = ImagePreviewOverlayController.activeSourceRectsState.value[hostWindowId]
                ?: return@derivedStateOf false
            val bounds = latestBoundsProvider.value() ?: return@derivedStateOf false
            sourceRect.inflate(8f).contains(bounds.center)
        }
    }
    return hidden
}

@Composable
internal fun rememberImagePreviewSourceImage(sourceKey: String): Image? {
    val hostWindowId = rememberImagePreviewHostWindowId()
    val sourceImagesByWindow by ImagePreviewOverlayController.sourceImages.collectAsStateWithLifecycle()
    var retainedImage by remember(hostWindowId, sourceKey) { mutableStateOf<Image?>(null) }
    val sourceImage = sourceImagesByWindow[hostWindowId]?.get(sourceKey)
    if (sourceImage != null && retainedImage !== sourceImage) {
        SideEffect { retainedImage = sourceImage }
    }
    return sourceImage ?: retainedImage
}

@Composable
internal fun isImagePreviewOpen(): Boolean {
    val hostWindowId = rememberImagePreviewHostWindowId()
    val requests by ImagePreviewOverlayController.requests.collectAsStateWithLifecycle()
    return requests[hostWindowId] != null
}

internal fun prepareImagePreviewSourceTransition(
    sourceRect: androidx.compose.ui.geometry.Rect?,
    sourceKey: String? = null,
) {
    ImagePreviewOverlayController.prepareSourceTransition(sourceRect, sourceKey)
}

private object ImagePreviewOverlayController {
    private val _requests = MutableStateFlow<Map<Int, ImagePreviewOverlayRequest>>(emptyMap())
    private val _activeSourceRects = mutableStateOf<Map<Int, androidx.compose.ui.geometry.Rect>>(emptyMap())
    private val _preparedSourceRect = MutableStateFlow<androidx.compose.ui.geometry.Rect?>(null)
    private var preparedSourceKey: String? = null
    private val _activeSourceKeys = mutableStateOf<Map<Int, String>>(emptyMap())
    private val _sourceImages = MutableStateFlow<Map<Int, Map<String, Image>>>(emptyMap())
    val requests = _requests.asStateFlow()
    val activeSourceRectsState: State<Map<Int, androidx.compose.ui.geometry.Rect>> = _activeSourceRects
    val activeSourceKeysState: State<Map<Int, String>> = _activeSourceKeys
    val sourceImages = _sourceImages.asStateFlow()

    private fun hostWindowIdForToken(token: Long): Int? =
        _requests.value.values.firstOrNull { it.token == token }?.hostWindowId

    fun recordSourceImage(token: Long, sourceKey: String, image: Image) {
        val windowId = hostWindowIdForToken(token) ?: return
        // Keep only the current pager window; source tiles retain their own image reference.
        _sourceImages.update { currentByWindow ->
            val images = LinkedHashMap(currentByWindow[windowId].orEmpty())
            images.remove(sourceKey)
            images[sourceKey] = image
            if (images.size > 3) images.remove(images.keys.first())
            currentByWindow + (windowId to images)
        }
    }

    fun prepareSourceTransition(
        sourceRect: androidx.compose.ui.geometry.Rect?,
        sourceKey: String? = null,
    ) {
        // Stage the anchor without hiding the source yet. The source stays painted until
        // the preview request is committed, avoiding a blank frame between the click and
        // the first Dialog composition.
        _preparedSourceRect.value = sourceRect
        preparedSourceKey = sourceKey
    }

    fun show(request: ImagePreviewOverlayRequest) {
        val windowId = request.hostWindowId
        _sourceImages.update { it - windowId }
        _activeSourceRects.value = _activeSourceRects.value - windowId
        _activeSourceKeys.value = _activeSourceKeys.value - windowId
        val activeSourceRect = request.activeSourceRect ?: _preparedSourceRect.value
        val resolvedRequest = request.copy(
            activeSourceRect = activeSourceRect,
            sourceKey = request.sourceKey ?: preparedSourceKey,
        )
        _requests.update { it + (windowId to resolvedRequest) }
        // 来源身份和矩形在预览图片绘出后一起激活；窗口首次组合不等于图片已有首帧。
        _preparedSourceRect.value = null
        preparedSourceKey = null
    }

    fun updateActiveSourceRect(
        token: Long,
        sourceRect: androidx.compose.ui.geometry.Rect?,
        sourceKey: String? = null,
    ) {
        val windowId = hostWindowIdForToken(token) ?: return
        // 翻到无身份键的页时清空键，回退到几何判定。
        _activeSourceKeys.value = if (sourceKey == null) {
            _activeSourceKeys.value - windowId
        } else {
            _activeSourceKeys.value + (windowId to sourceKey)
        }
        _requests.update { current ->
            val existing = current[windowId]
            if (existing == null || existing.token != token || existing.activeSourceRect == sourceRect) {
                current
            } else {
                current + (windowId to existing.copy(activeSourceRect = sourceRect))
            }
        }
        _activeSourceRects.value = if (sourceRect == null) {
            _activeSourceRects.value - windowId
        } else {
            _activeSourceRects.value + (windowId to sourceRect)
        }
    }

    fun dismiss(token: Long? = null) {
        if (token == null) {
            _requests.value = emptyMap()
            _activeSourceRects.value = emptyMap()
            _preparedSourceRect.value = null
            preparedSourceKey = null
            _activeSourceKeys.value = emptyMap()
            _sourceImages.value = emptyMap()
            return
        }
        val windowId = hostWindowIdForToken(token) ?: return
        _requests.update { current ->
            if (current[windowId]?.token == token) current - windowId else current
        }
        _activeSourceRects.value = _activeSourceRects.value - windowId
        _activeSourceKeys.value = _activeSourceKeys.value - windowId
        _sourceImages.update { it - windowId }
        _preparedSourceRect.value = null
        preparedSourceKey = null
    }

    /**
     * 回位落位后的交接第一步：在 Dialog 仍显示 Hero 末帧时先恢复源缩略图，
     * 网格在其下方完成一帧重绘后再移除窗口。若把 request 清空与恢复缩略图
     * 合在同一次状态变更，两个窗口的重绘帧不对齐，落点会漏出一帧空档（闪一下）。
     */
    fun revealSourceBeforeRemoval(token: Long) {
        val windowId = hostWindowIdForToken(token) ?: return
        if (_activeSourceRects.value[windowId] != null || _activeSourceKeys.value[windowId] != null) {
            _activeSourceRects.value = _activeSourceRects.value - windowId
            _activeSourceKeys.value = _activeSourceKeys.value - windowId
        }
    }
}

@Composable
internal fun ImagePreviewDialog(
    images: List<String>,
    initialIndex: Int,
    livePhotoVideos: Map<String, String> = emptyMap(),
    sourceRect: androidx.compose.ui.geometry.Rect? = null,
    sourceRects: Map<Int, androidx.compose.ui.geometry.Rect> = emptyMap(),
    sourceKey: String? = null,
    sourceCornerRadiusDp: Float = resolveDrawGridCornerRadiusDp().toFloat(),
    textContent: ImagePreviewTextContent? = null,
    defaultTextVisible: Boolean = true,
    onImageLongPress: ((String) -> Unit)? = null,
    publicContent: Boolean = false,
    sourcePageMotion: ImagePreviewPageMotion? = null,
    onPageSelected: ((Int) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val hostWindowId = rememberImagePreviewHostWindowId()
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val latestOnPageSelected by rememberUpdatedState(onPageSelected)
    val requestToken = remember(hostWindowId, images, initialIndex, sourceRect, sourceRects, sourceKey, sourceCornerRadiusDp, livePhotoVideos, publicContent, sourcePageMotion) { System.nanoTime() }

    DisposableEffect(requestToken) {
        ImagePreviewOverlayController.show(
            ImagePreviewOverlayRequest(
                token = requestToken,
                hostWindowId = hostWindowId,
                images = images,
                publicContent = publicContent,
                sourcePageMotion = sourcePageMotion,
                livePhotoVideos = livePhotoVideos,
                initialIndex = initialIndex,
                sourceRect = sourceRect,
                sourceRects = sourceRects,
                sourceKey = sourceKey,
                sourceCornerRadiusDp = sourceCornerRadiusDp,
                textContent = textContent,
                defaultTextVisible = defaultTextVisible,
                onImageLongPress = onImageLongPress,
                onPageSelected = if (onPageSelected != null) {
                    { index -> latestOnPageSelected?.invoke(index) }
                } else null,
                onDismiss = { latestOnDismiss() }
            )
        )
        onDispose {
            ImagePreviewOverlayController.dismiss(requestToken)
        }
    }
}

@Composable
fun ImagePreviewOverlayHost(
    modifier: Modifier = Modifier
) {
    ImagePreviewOverlayHost(modifier, pageMotion = null)
}

@Composable
internal fun ImagePreviewOverlayHost(
    modifier: Modifier,
    pageMotion: ImagePreviewPageMotion?
) {
    val hostWindowId = rememberImagePreviewHostWindowId()
    val requests by ImagePreviewOverlayController.requests.collectAsStateWithLifecycle()
    val activeRequest = requests[hostWindowId]?.takeIf {
        doesImagePreviewMatchWindow(it.hostWindowId, hostWindowId)
    }
    activeRequest?.let { request ->
        key(request.token) {
            var dismissRequestCount by remember(request.token) { mutableIntStateOf(0) }
            Dialog(
                onDismissRequest = {
                    dismissRequestCount++
                },
                properties = DialogProperties(
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = false
                )
            ) {
                val dialogView = LocalView.current
                SideEffect {
                    // The image itself already performs the return morph. The platform Dialog
                    // window animation would scale it a second time when the window is removed.
                    ((dialogView.parent as? DialogWindowProvider) ?: (dialogView as? DialogWindowProvider))
                        ?.window?.let { window ->
                            window.setWindowAnimations(0)
                            // 平台 Dialog 默认 FLAG_DIM_BEHIND 会在窗口挂上时把整个屏幕压暗、
                            // 关闭时瞬间变亮；画廊自带进度 scrim，这层额外 dim 表现为点击
                            // 放大/返回时的变暗闪烁，必须清掉。
                            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                            window.setDimAmount(0f)
                        }
                }
                Box(Modifier.fillMaxSize()) {
                    ImagePreviewOverlayContent(
                        images = request.images,
                        publicContent = request.publicContent,
                        livePhotoVideos = request.livePhotoVideos,
                        initialIndex = request.initialIndex,
                        sourceRect = request.sourceRect,
                        sourceRects = request.sourceRects,
                        sourceKey = request.sourceKey,
                        requestToken = request.token,
                        sourceCornerRadiusDp = request.sourceCornerRadiusDp,
                        textContent = request.textContent,
                        defaultTextVisible = request.defaultTextVisible,
                        onImageLongPress = request.onImageLongPress,
                        pageMotion = request.sourcePageMotion ?: pageMotion,
                        dismissRequestCount = dismissRequestCount,
                        onPageSelected = request.onPageSelected,
                        onDismiss = {
                            ImagePreviewOverlayController.dismiss(request.token)
                            request.onDismiss()
                        },
                        modifier = modifier
                            .fillMaxSize()
                            .zIndex(100f)
                    )
                    AppStatusPillHost()
                }
            }
        }
    }
}

@Composable
private fun ImagePreviewOverlayContent(
    images: List<String>,
    initialIndex: Int,
    livePhotoVideos: Map<String, String> = emptyMap(),
    sourceRect: androidx.compose.ui.geometry.Rect? = null,
    sourceRects: Map<Int, androidx.compose.ui.geometry.Rect> = emptyMap(),
    sourceKey: String? = null,
    requestToken: Long,
    sourceCornerRadiusDp: Float = resolveDrawGridCornerRadiusDp().toFloat(),
    textContent: ImagePreviewTextContent? = null,
    defaultTextVisible: Boolean = true,
    onImageLongPress: ((String) -> Unit)? = null,
    publicContent: Boolean = false,
    pageMotion: ImagePreviewPageMotion?,
    dismissRequestCount: Int = 0,
    onPageSelected: ((Int) -> Unit)?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptic = com.android.purebilibili.core.util.rememberVisibleHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.RESULTS)
    var isSaving by remember { mutableStateOf(false) }
    var isSharing by remember { mutableStateOf(false) }
    var showOrdinaryImageActions by remember { mutableStateOf(false) }

    //  获取 Activity 和 Window 用于沉浸式控制
    val activity = remember {
        var ctx = context
        while (ctx is ContextWrapper) {
            if (ctx is Activity) return@remember ctx
            ctx = ctx.baseContext
        }
        null
    }
    val window = remember { activity?.window }
    val insetsController = remember {
        window?.let { WindowCompat.getInsetsController(it, it.decorView) }
    }

    //  保存原始导航栏颜色
    val originalNavBarColor = remember { window?.navigationBarColor ?: android.graphics.Color.BLACK }
    //  [修复] 同步保存原始导航栏图标明暗，退出时一并还原
    val originalNavBarsLight = remember { insetsController?.isAppearanceLightNavigationBars }

    //  进入时动画过渡到沉浸式导航栏（透明黑色），退出时动画恢复，避免颜色瞬间跳变
    DisposableEffect(Unit) {
        animateWindowNavigationBarColor(window, Color.Transparent.toArgb())
        insetsController?.isAppearanceLightNavigationBars = false

        onDispose {
            animateWindowNavigationBarColor(window, originalNavBarColor)
            originalNavBarsLight?.let { light ->
                insetsController?.isAppearanceLightNavigationBars = light
            }
        }
    }

    //  动画状态控制
    // 0f = 关闭/初始状态 (at sourceRect), 1f = 打开状态 (Fullscreen)
    val animateTrigger = remember { androidx.compose.animation.core.Animatable(0f) }
    val backEventState = rememberNavigationEventState(NavigationEventInfo.None)
    val reducePreviewMotion = com.android.purebilibili.core.ui.LocalSystemReduceMotion.current ||
        !com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current
    val predictiveBackGestureEnabled = LocalPredictiveBackGestureEnabled.current
    val backProgress = if (predictiveBackGestureEnabled) {
        (backEventState.transitionState as? NavigationEventTransitionState.InProgress)
            ?.latestEvent
            ?.progress
            ?: 0f
    } else {
        0f
    }
    var isDismissing by remember { mutableStateOf(false) }
    var dismissBackdropStartAlpha by remember { mutableFloatStateOf(1f) }
    // Viewport-local image geometry. Window coordinates here would include the Hero transform
    // and get applied a second time by the pager's counter-scale/translation during back scrub.
    var currentImageDisplayRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var dismissImageDisplayRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    // 关闭起飞时冻结源缩略图 rect: dismiss 窗口内不再跟读 currentSourceRect,
    // 防止动画中途目标改道(切页/新页无 rect 时 flight 中断退化成淡出)。
    var dismissSourceRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var dismissStartProgress by remember { mutableFloatStateOf(1f) }
    var dismissStartCornerRadiusDp by remember { mutableFloatStateOf(0f) }
    var dismissFallbackScale by remember { mutableFloatStateOf(1f) }
    var dismissOffsetXPx by remember { mutableFloatStateOf(0f) }
    var dismissOffsetYPx by remember { mutableFloatStateOf(0f) }
    var dismissStartImageScale by remember { mutableFloatStateOf(1f) }
    var dismissTargetImageScale by remember { mutableFloatStateOf(1f) }
    var dismissImageContentRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var isPreparingDismiss by remember { mutableStateOf(false) }
    var activeZoomScale by remember { mutableFloatStateOf(1f) }
    // 放大态退出: 先把 ZoomableImage 子层缩放回弹到 fit,再开始飞回。
    var zoomResetTrigger by remember { mutableIntStateOf(0) }
    val pageRotationSteps = remember(requestToken) { mutableStateMapOf<Int, Int>() }
    val previewRotateButtonVisible by remember(context) {
        com.android.purebilibili.core.store.ContentDisplayPreferences.previewRotateButtonVisible(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    var isVerticalDismissDragging by remember { mutableStateOf(false) }

    // 竖滑跟手用状态值，避免每帧 launch snapTo 竞态导致滑不动。
    var verticalDismissOffsetYPx by remember { mutableFloatStateOf(0f) }
    // 竖滑退出时手指横向漂移的实时位移：图片跟随手指移动到屏幕各处
    var verticalDismissOffsetXPx by remember { mutableFloatStateOf(0f) }
    val verticalDismissSnapAnim = remember { androidx.compose.animation.core.Animatable(0f) }
    val verticalDismissSnapAnimX = remember { androidx.compose.animation.core.Animatable(0f) }

    fun handleImageSaveResult(success: Boolean, successMessage: String = context.getString(R.string.w11_image_saved)) {
        haptic(resolveImagePreviewSaveFeedback(success))
        AppStatusPillBus.showOrToast(
            context,
            if (success) successMessage else context.getString(R.string.w11_save_failed_retry))
    }

    fun handleImageShareResult(success: Boolean) {
        haptic(resolveImagePreviewSaveFeedback(success))
        if (!success) {
            AppStatusPillBus.showOrToast(context, context.getString(R.string.w11_share_failed_retry))
        }
    }

    //  GIF 图片加载器
    val gifImageLoader = if (publicContent) com.android.purebilibili.core.plugin.feed.PublicContentImageLoader.get(context) else context.imageLoader

    val contentImageSettings = com.android.purebilibili.core.ui.components.LocalContentImageSettings.current
    val sourceDataSaver by remember(context) { com.android.purebilibili.core.store.DataSaverState.get(context).active }
    val initialPlaceholder = remember(images, initialIndex, sourceKey, sourceRect, gifImageLoader, sourceDataSaver, contentImageSettings.listQuality) {
        resolveImagePreviewPlaceholder(
            context, gifImageLoader, sourceKey ?: images.getOrNull(initialIndex).orEmpty(),
            sourceDataSaver, contentImageSettings.listQuality,
            sourceWidthPx = sourceRect?.width?.toInt()?.takeIf { it > 0 },
        )
    }
    var openingHasDrawable by remember { mutableStateOf(initialPlaceholder.image != null) }
    var openingStarted by remember { mutableStateOf(false) }
    val drawnPages = remember { kotlinx.coroutines.channels.Channel<Any>(kotlinx.coroutines.channels.Channel.CONFLATED) }
    val reportedDrawnPage = remember { arrayOfNulls<Any>(1) }
    DisposableEffect(drawnPages) {
        onDispose { drawnPages.close() }
    }

    //  使用 HorizontalPager 实现滑动切换
    val pagerState = rememberPagerState(
        initialPage = initialIndex,
        pageCount = { images.size }
    )
    val hdrPages = remember(requestToken) { mutableStateMapOf<Int, Boolean>() }
    var ultraHdrBoostEnabled by remember(requestToken) { mutableStateOf(true) }
    val previewHostView = LocalView.current
    val currentPageHasHdr = hdrPages[pagerState.currentPage] == true
    val targetDialogColorMode = resolveUltraHdrWindowColorMode(
        hasGainmap = currentPageHasHdr,
        boostEnabled = ultraHdrBoostEnabled,
        isDismissing = isDismissing,
    )
    LaunchedEffect(previewHostView, targetDialogColorMode) {
        val dialogWindow = ((previewHostView.parent as? DialogWindowProvider)
            ?: (previewHostView as? DialogWindowProvider))?.window
        if (dialogWindow != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            dialogWindow.colorMode = targetDialogColorMode
        }
    }
    DisposableEffect(previewHostView) {
        onDispose {
            val dialogWindow = ((previewHostView.parent as? DialogWindowProvider)
                ?: (previewHostView as? DialogWindowProvider))?.window
            if (dialogWindow != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                dialogWindow.colorMode = android.content.pm.ActivityInfo.COLOR_MODE_DEFAULT
            }
        }
    }

    if (onPageSelected != null) {
        LaunchedEffect(pagerState.settledPage) { onPageSelected(pagerState.settledPage) }
    }

    var previewLoadFailed by remember(pagerState.currentPage) { mutableStateOf(false) }

    fun sourceRectForPage(page: Int): androidx.compose.ui.geometry.Rect? =
        sourceRect.takeIf { page == initialIndex } ?: sourceRects[page]

    val pageDrawIdentity = remember(pagerState.currentPage) { Any() }
    LaunchedEffect(pageDrawIdentity, requestToken) {
        val page = pagerState.currentPage
        while (drawnPages.receive() !== pageDrawIdentity) { /* 只接受当前页本次展示的绘制。 */ }
        // draw 后再跨一个帧边界，让来源图先留在原窗口承接预览首帧。
        withFrameNanos { }
        if (!isDismissing) ImagePreviewOverlayController.updateActiveSourceRect(
            token = requestToken,
            sourceRect = sourceRectForPage(page),
            sourceKey = sourceKey?.takeIf { page == initialIndex },
        )
    }

    // 图片身份变化后不沿用上一组图片的原图模式。
    var originalQualityPages by remember(images) { mutableStateOf(setOf<Int>()) }
    var chromeOverlayVisible by remember(requestToken) { mutableStateOf(true) }
    val chromeOverlayAlpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (chromeOverlayVisible) 1f else 0f,
        animationSpec = if (reducePreviewMotion) {
            androidx.compose.animation.core.snap()
        } else {
            androidx.compose.animation.core.tween(durationMillis = 180)
        },
        label = "imagePreviewChromeOverlayAlpha",
    )

    LaunchedEffect(pagerState.currentPage) {
        activeZoomScale = 1f
        if (!isDismissing) {
            isVerticalDismissDragging = false
            verticalDismissOffsetYPx = 0f
            verticalDismissOffsetXPx = 0f
            verticalDismissSnapAnim.snapTo(0f)
            verticalDismissSnapAnimX.snapTo(0f)
            currentImageDisplayRect = null
        }
    }

    val currentLiveVideoUrl = remember(pagerState.currentPage, livePhotoVideos, images) {
        val raw = images.getOrNull(pagerState.currentPage).orEmpty()
        resolveLivePhotoVideoUrl(raw, pagerState.currentPage, livePhotoVideos)
    }

    var pendingSaveAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val storagePermission = com.android.purebilibili.core.util.rememberStoragePermissionState { granted ->
        if (granted) {
            val action = pendingSaveAction
            pendingSaveAction = null
            action?.invoke()
        }
    }

    fun requestSaveCurrentImage(imageUrl: String) {
        if (imageUrl.isEmpty() || isSaving) return
        if (onImageLongPress != null) {
            onImageLongPress(imageUrl)
            return
        }
        if (storagePermission.isGranted) {
            isSaving = true
            scope.launch {
                val success = saveImageToGallery(context, imageUrl, publicContent = publicContent)
                isSaving = false
                withContext(Dispatchers.Main.immediate) {
                    handleImageSaveResult(success)
                }
            }
        } else {
            pendingSaveAction = { requestSaveCurrentImage(imageUrl) }
            storagePermission.request()
        }
    }

    fun requestSaveMotionPhoto(imageUrl: String, videoUrl: String) {
        if (imageUrl.isEmpty() || videoUrl.isEmpty() || isSaving) return
        if (storagePermission.isGranted) {
            isSaving = true
            scope.launch {
                val success = saveMotionPhotoToGallery(context, imageUrl, videoUrl)
                isSaving = false
                withContext(Dispatchers.Main.immediate) {
                    handleImageSaveResult(success, successMessage = context.getString(R.string.w11_motion_photo_saved))
                }
            }
        } else {
            pendingSaveAction = { requestSaveMotionPhoto(imageUrl, videoUrl) }
            storagePermission.request()
        }
    }

    fun requestSaveLivePhotoVideo(videoUrl: String) {
        if (videoUrl.isEmpty() || isSaving) return
        if (storagePermission.isGranted) {
            isSaving = true
            scope.launch {
                val success = saveLivePhotoVideoToGallery(context, videoUrl)
                isSaving = false
                withContext(Dispatchers.Main.immediate) {
                    handleImageSaveResult(success, successMessage = context.getString(R.string.w11_live_video_saved))
                }
            }
        } else {
            pendingSaveAction = { requestSaveLivePhotoVideo(videoUrl) }
            storagePermission.request()
        }
    }

    fun requestSaveAllImages() {
        if (images.isEmpty() || isSaving) return
        val urls = images.map(::normalizeImageUrl).filter(String::isNotEmpty)
        if (storagePermission.isGranted) {
            isSaving = true
            scope.launch {
                val success = urls.map { saveImageToGallery(context, it, publicContent = publicContent) }.all { it }
                isSaving = false
                withContext(Dispatchers.Main.immediate) { handleImageSaveResult(success) }
            }
        } else {
            pendingSaveAction = { requestSaveAllImages() }
            storagePermission.request()
        }
    }

    fun requestShareCurrentImage(imageUrl: String) {
        if (imageUrl.isEmpty() || isSharing) return
        isSharing = true
        scope.launch {
            try {
                val success = shareImageFromPreview(context, imageUrl, publicContent = publicContent)
                handleImageShareResult(success)
            } finally {
                isSharing = false
            }
        }
    }

    // 当前页的图片 URL
    val currentImageUrl = remember(pagerState.currentPage, images) {
        normalizeImageUrl(images.getOrNull(pagerState.currentPage) ?: "")
    }

    var previewOriginOnScreen by remember { mutableStateOf(Offset.Zero) }
    val currentPage = pagerState.currentPage
    var isLivePhotoPlaying by remember(currentPage) { mutableStateOf(true) }
    var isLivePhotoEnabled by remember(currentPage) { mutableStateOf(true) }
    var isLivePhotoMuted by remember(currentPage) { mutableStateOf(false) }
    var showLivePhotoMenu by remember(currentPage) { mutableStateOf(false) }
    var livePhotoPlayer by remember { mutableStateOf<Player?>(null) }
    var livePhotoMenuAnchorOffset by remember { mutableStateOf(IntOffset.Zero) }
    val actionSheetBackdropSource = rememberChromeBackdropSource(
        recordingEnabled = showLivePhotoMenu &&
            LocalAppThemeConfig.current.liquidGlassEnabled &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            LocalChromeBackdropRecordingAllowed.current,
    )
    // 图片查看器固定绘制在深色媒体背景上，按钮前景已按 MediaContrastPalette 显式配色，
    // 禁用按浅色 colorScheme.surface 合成的槽位纠色，防止浅色模式下白色图标被改黑而消失。
    CompositionLocalProvider(LocalAppButtonSlotColorCorrectionEnabled provides false) {
    Box(modifier = modifier.fillMaxSize()) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .then(actionSheetBackdropSource.modifier)
            .onGloballyPositioned { coordinates ->
                val originOnScreen = coordinates.localToScreen(Offset.Zero)
                if (originOnScreen.isFinite) previewOriginOnScreen = originOnScreen
            }
    ) {
            val layoutDirection = LocalLayoutDirection.current
            val shareIcon = rememberAppShareIcon()
            val likeIcon = rememberAppLikeIcon()
            val likeFilledIcon = rememberAppLikeFilledIcon()
            val commentContext = textContent?.commentContext
            // 普通图片与评论图片共用同一套画廊控件。
            val useCommentPreviewChrome = false
            val longPressSaveEnabled by SettingsManager.getImagePreviewLongPressSaveEnabled(context)
                .collectAsStateWithLifecycle(initialValue = true)
            val gallery3dPageEnabled by SettingsManager.getImagePreview3dPageEnabled(context)
                .collectAsStateWithLifecycle(initialValue = false)
            var imagePreviewTextVisible by remember(textContent, defaultTextVisible) {
                mutableStateOf(
                    resolveImagePreviewInitialTextVisibility(
                        hasText = textContent != null,
                        defaultVisible = defaultTextVisible,
                    )
                )
            }

            val constraints = this
            val fullWidth = constraints.maxWidth
            val fullHeight = constraints.maxHeight
            val fullWidthPx = with(density) { fullWidth.toPx() }
            val fullHeightPx = with(density) { fullHeight.toPx() }

            // 手势 scrub 期间画面由 backProgress 驱动；transitionState 离开 InProgress 的
            // 瞬间 backProgress 归零而 animateTrigger 仍为 1f，若直接回落会让画面先跳回
            // 全屏再重新飞出（双重回弹）。记住最后一帧 scrub 值，在此过渡窗口内保持。
            var lastScrubRawProgress by remember { mutableFloatStateOf(1f) }
            var backRecovering by remember { mutableStateOf(false) }
            // 恢复动画的所有权纪元:被新 scrub/dismiss 接管后,旧协程 finally 里的
            // 状态复位全部作废,防止晚到的写覆盖当前手势进度。
            var backRecoverEpoch by remember { mutableIntStateOf(0) }
            SideEffect {
                if (backProgress > 0f) {
                    lastScrubRawProgress = 1f - backProgress
                }
            }

            // Read frame-rate state inside the graphics/draw modifier blocks below. This keeps
            // the pager and its image subtree out of composition on every animation frame.
            fun currentTransitionProgress(): Float = when {
                isDismissing || backRecovering -> animateTrigger.value
                backProgress > 0f -> 1f - backProgress
                lastScrubRawProgress < 1f -> lastScrubRawProgress
                else -> animateTrigger.value
            }

            fun dismissRemainingProgress(): Float =
                (animateTrigger.value / dismissStartProgress.coerceAtLeast(0.001f)).coerceIn(0f, 1f)

            fun currentPageScale(): Float {
                if (pageMotion == null || reducePreviewMotion) return 1f
                val dragY = if (isDismissing) dismissOffsetYPx else verticalDismissOffsetYPx
                val progress = if (isDismissing) {
                    dismissStartProgress * dismissRemainingProgress()
                } else {
                    currentTransitionProgress()
                }
                return resolveImagePreviewPageScale(progress, dragY, fullHeightPx)
            }

            if (pageMotion != null) {
                val latestPageScale by rememberUpdatedState<() -> Float>({ currentPageScale() })
                DisposableEffect(pageMotion) {
                    pageMotion.readScale = { latestPageScale() }
                    onDispose { pageMotion.readScale = null }
                }
            }

            fun mapSourceRect(
                source: androidx.compose.ui.geometry.Rect,
                pageScale: Float = currentPageScale(),
            ): androidx.compose.ui.geometry.Rect =
                pageMotion?.mapSourceRect(source, pageScale, previewOriginOnScreen) ?: source

            val currentSourceRect = sourceRectForPage(pagerState.currentPage)
            val shouldUseRectAnim = currentSourceRect != null && !pagerState.isScrollInProgress
            val previewSurfaceRect = remember(constraints.maxWidth, constraints.maxHeight) {
                androidx.compose.ui.geometry.Rect(
                    left = 0f,
                    top = 0f,
                    right = with(density) { constraints.maxWidth.toPx() },
                    bottom = with(density) { constraints.maxHeight.toPx() }
                )
            }

            val openingSeedRect = initialPlaceholder.image?.let { image ->
                resolveZoomableImageLocalDisplayRect(
                    androidx.compose.ui.unit.IntSize(image.width, image.height),
                    androidx.compose.ui.unit.IntSize(fullWidthPx.toInt(), fullHeightPx.toInt()),
                    1f, 0f, 0f,
                )
            }?.takeIf { pagerState.currentPage == initialIndex }

            fun currentFlightRect(progress: Float): androidx.compose.ui.geometry.Rect? {
                if (!shouldUseRectAnim && !isDismissing) return null
                // dismiss 起飞时已冻结源 rect,动画中途不再跟读(防切页改道)。
                val source = (if (isDismissing) dismissSourceRect else currentSourceRect)
                    ?: return null
                val mappedSource = mapSourceRect(source)
                return if (isDismissing) {
                    val start = dismissImageDisplayRect ?: previewSurfaceRect
                    val normalizedProgress = (progress / dismissStartProgress.coerceAtLeast(0.001f))
                        .coerceIn(0f, 1f)
                    resolveImagePreviewDismissRectFrame(
                        transitionProgress = normalizedProgress,
                        sourceRect = mappedSource,
                        displayedImageRect = start
                    )?.rect
                } else {
                    resolveImagePreviewOpenRect(
                        transitionProgress = progress,
                        sourceRect = mappedSource,
                        previewSurfaceRect = previewSurfaceRect
                    )
                }
            }

            // 展开只等待像素/尺寸就绪，不等待受起始裁剪约束的 draw 回调。
            // 会话内只启动一次，来源隐藏、加载状态和重组不能取消正在运行的展开。
            val latestReducePreviewMotion by rememberUpdatedState(reducePreviewMotion)
            LaunchedEffect(requestToken) {
                snapshotFlow { openingHasDrawable || previewLoadFailed }.first { it }
                if (isDismissing) return@LaunchedEffect
                openingStarted = true
                animateTrigger.animateTo(
                    targetValue = 1f,
                    animationSpec = if (latestReducePreviewMotion) androidx.compose.animation.core.tween(0)
                        else imagePreviewOpenTween()
                )
            }
            LaunchedEffect(reducePreviewMotion, openingStarted) {
                if (reducePreviewMotion && openingStarted && !isDismissing) animateTrigger.snapTo(1f)
            }

            fun beginDismiss(
                startRect: androidx.compose.ui.geometry.Rect? = null,
                backdropStartAlpha: Float? = null,
                initialVelocityY: Float = 0f,
                initialVelocityX: Float = 0f,
            ) {
                if (isDismissing) return
                val startProgress = currentTransitionProgress().coerceIn(0f, 1f)
                val dragFrame = resolveImagePreviewVerticalDragFrame(verticalDismissOffsetYPx, fullHeightPx)
                dismissStartProgress = startProgress
                val flightRect = currentFlightRect(startProgress)
                dismissImageDisplayRect = startRect ?: resolveImagePreviewDraggedDisplayRect(
                    displayedImageRect = flightRect ?: previewSurfaceRect,
                    translationYPx = verticalDismissOffsetYPx,
                    translationXPx = verticalDismissOffsetXPx,
                    scale = dragFrame.scale,
                )
                // A partially scrolled pager has no single thumbnail to return to.
                dismissSourceRect = currentSourceRect.takeIf { shouldUseRectAnim }
                val displayed = currentImageDisplayRect?.takeIf { it.width > 0f && it.height > 0f }
                val fillScale = if (currentSourceRect != null && displayed != null) {
                    maxOf(currentSourceRect.width / displayed.width, currentSourceRect.height / displayed.height)
                } else {
                    maxOf(
                        (flightRect ?: previewSurfaceRect).width / fullWidthPx,
                        (flightRect ?: previewSurfaceRect).height / fullHeightPx,
                    )
                }
                dismissTargetImageScale = fillScale
                val startFillScale = fillScale * currentPageScale()
                dismissStartImageScale =
                    (startFillScale + (1f - startFillScale) * startProgress) * dragFrame.scale
                dismissImageContentRect = currentImageDisplayRect
                dismissStartCornerRadiusDp = resolveImagePreviewPresentedCornerRadiusDp(
                    visualProgress = startProgress,
                    verticalDragProgress = dragFrame.progress,
                    hasSourceRect = shouldUseRectAnim,
                    sourceCornerRadiusDp = sourceCornerRadiusDp * currentPageScale(),
                )
                dismissFallbackScale = resolveImagePreviewTransitionFrame(
                    rawProgress = startProgress,
                    hasSourceRect = false,
                    sourceCornerRadiusDp = sourceCornerRadiusDp,
                ).fallbackScale * dragFrame.scale
                dismissOffsetXPx = verticalDismissOffsetXPx
                dismissOffsetYPx = verticalDismissOffsetYPx
                dismissBackdropStartAlpha = if (backdropStartAlpha != null) {
                    backdropStartAlpha.coerceIn(0f, 1f)
                } else {
                    startProgress * dragFrame.backdropAlphaMultiplier
                }
                isVerticalDismissDragging = false
                backRecoverEpoch += 1
                backRecovering = false
                isDismissing = true
                scope.launch {
                    verticalDismissOffsetYPx = 0f
                    verticalDismissOffsetXPx = 0f
                    verticalDismissSnapAnim.snapTo(0f)
                    verticalDismissSnapAnimX.snapTo(0f)
                    val dismissMotion = imagePreviewDismissMotion()
                    // Convert 2D pixel velocity to progress velocity along the frozen return path.
                    animateTrigger.animateTo(
                        targetValue = dismissMotion.settleTarget,
                        animationSpec = imagePreviewCloseSpring(),
                        initialVelocity = resolveImagePreviewDismissProgressVelocity(
                            velocityY = initialVelocityY,
                            velocityX = initialVelocityX,
                            startRect = dismissImageDisplayRect,
                            targetRect = dismissSourceRect?.let { mapSourceRect(it, pageScale = 1f) },
                            containerHeightPx = fullHeightPx,
                            startProgress = startProgress,
                        ),
                    )
                    // Keep the final Hero frame in the Dialog for one display frame so
                    // the source list can become visible before this window is removed.
                    withFrameNanos { }
                    // 交接两步走：先恢复源缩略图（Hero 末帧仍覆盖落点），让网格先重绘，
                    // 再移除 Dialog 窗口，消除落位处两窗口重绘错帧的闪烁。
                    ImagePreviewOverlayController.revealSourceBeforeRemoval(requestToken)
                    withFrameNanos { }
                    onDismiss()
                }
            }

            val latestBeginDismiss by rememberUpdatedState<(androidx.compose.ui.geometry.Rect?, Float?, Float, Float) -> Unit>(
                { rect, alpha, velocityY, velocityX -> beginDismiss(rect, alpha, velocityY, velocityX) }
            )
            com.android.purebilibili.core.ui.HighPriorityMotionScope(
                active = isVerticalDismissDragging || isDismissing,
            )
            fun triggerDismiss(
                startRect: androidx.compose.ui.geometry.Rect? = null,
                backdropStartAlpha: Float? = null,
                initialVelocityY: Float = 0f,
                initialVelocityX: Float = 0f,
            ) {
                if (isDismissing || isPreparingDismiss) return
                if (activeZoomScale <= 1.01f) {
                    beginDismiss(startRect, backdropStartAlpha, initialVelocityY, initialVelocityX)
                    return
                }
                // Only one reset can own this phase; repeated back/taps cannot restart it.
                isPreparingDismiss = true
                zoomResetTrigger += 1
                scope.launch {
                    try {
                        val resetCompleted = withTimeoutOrNull(450L) {
                            snapshotFlow { activeZoomScale }.first { it <= 1.01f }
                        }
                        if (resetCompleted != null) latestBeginDismiss(null, backdropStartAlpha, 0f, 0f)
                    } finally {
                        isPreparingDismiss = false
                    }
                }
            }
            val latestTriggerDismiss by rememberUpdatedState<() -> Unit>({ triggerDismiss() })

            LaunchedEffect(dismissRequestCount) {
                if (dismissRequestCount > 0) {
                    if (showOrdinaryImageActions) {
                        showOrdinaryImageActions = false
                    } else if (showLivePhotoMenu) {
                        showLivePhotoMenu = false
                    } else {
                        triggerDismiss()
                    }
                }
            }

            NavigationBackHandler(
                state = backEventState,
                isBackEnabled = !isDismissing && !isPreparingDismiss && !showOrdinaryImageActions && !showLivePhotoMenu,
                onBackCancelled = {
                    if (!isDismissing) {
                        scope.launch {
                            if (isDismissing) return@launch
                            backRecoverEpoch += 1
                            val epoch = backRecoverEpoch
                            backRecovering = true
                            try {
                                val dismissMotion = imagePreviewDismissMotion()
                                animateTrigger.snapTo(lastScrubRawProgress)
                                animateTrigger.animateTo(
                                    targetValue = 1f,
                                    animationSpec = emphasizedEnterTween(
                                        durationMillis = dismissMotion.cancelRecoverDurationMillis
                                    ),
                                )
                            } finally {
                                // animateTo 被新的 dismiss / scrub 动画取消时(CancellationException)
                                // 也必须复位,否则 currentTransitionProgress 的读口残留
                                // backRecovering=true,后续 scrub 进度错乱、画面跳变。
                                // 纪元不匹配说明已被接管,状态由接管方负责。
                                if (backRecoverEpoch == epoch) {
                                    backRecovering = false
                                    lastScrubRawProgress = animateTrigger.value.coerceIn(0f, 1f)
                                }
                            }
                        }
                    }
                },
                onBackCompleted = {
                    scope.launch {
                        if (isDismissing) return@launch
                        backRecovering = false
                        animateTrigger.snapTo(lastScrubRawProgress)
                        triggerDismiss()
                    }
                },
            )

            // 新一轮预测返回 scrub 开始时立即交还进度读口:
            // 恢复动画若还在跑,backProgress 分支必须优先,否则恢复动画与手势双驱动跳变。
            // 纪元 +1 使被接管协程的 finally 复位全部作废。
            LaunchedEffect(backProgress) {
                if (backProgress > 0f && backRecovering) {
                    backRecoverEpoch += 1
                    backRecovering = false
                }
            }

            // 1. 背景层 (淡入淡出)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(IMAGE_PREVIEW_BACKDROP_TAG)
                    .drawBehind {
                        val progress = currentTransitionProgress().coerceIn(0f, 1f)
                        val dragFrame = resolveImagePreviewVerticalDragFrame(
                            dragOffsetYPx = verticalDismissOffsetYPx,
                            containerHeightPx = fullHeightPx
                        )
                        val alpha = if (isDismissing) {
                            resolveImagePreviewDismissBackdropAlpha(
                                visualProgress = dismissRemainingProgress(),
                                startAlpha = dismissBackdropStartAlpha
                            )
                        } else {
                            progress * dragFrame.backdropAlphaMultiplier
                        }
                        drawRect(MediaContrastPalette.Scrim.copy(alpha = alpha))
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { latestTriggerDismiss() }
                        )
                    }
            )

            val awaitingInitialPreviewImage =
                !openingStarted &&
                !openingHasDrawable &&
                initialPlaceholder.image == null &&
                currentImageDisplayRect == null &&
                !previewLoadFailed
            var showColdLoadingPrompt by remember(requestToken) { mutableStateOf(false) }
            LaunchedEffect(requestToken, awaitingInitialPreviewImage) {
                if (!awaitingInitialPreviewImage) {
                    showColdLoadingPrompt = false
                } else {
                    kotlinx.coroutines.delay(220)
                    showColdLoadingPrompt = true
                }
            }

            if (showColdLoadingPrompt && awaitingInitialPreviewImage) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    com.android.purebilibili.core.ui.components.AppText(
                        stringResource(R.string.w11_image_loading_dots),
                        color = MediaContrastPalette.Foreground,
                    )
                }
            } else if (previewLoadFailed) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    com.android.purebilibili.core.ui.components.AppText(
                        stringResource(R.string.w11_image_load_failed_tap_close),
                        color = MediaContrastPalette.Foreground,
                    )
                }
            }

            // 2. 内容层 (缩放位移)
            // Keep the page measured at viewport size. The outer layer animates the clipping
            // rect, while the pager layer counters non-uniform rect scaling so image pixels
            // retain their aspect ratio throughout the Hero flight.
            val contentModifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val progress = currentTransitionProgress().coerceIn(0f, 1f)
                    val flightRect = currentFlightRect(progress)
                    alpha = if (!openingStarted && openingSeedRect == null && currentImageDisplayRect == null) {
                        // 冷加载先建立真实 Fit 几何，再允许图片绘出；避免尺寸未知的第一帧用错缩放。
                        0f
                    } else resolveImagePreviewDismissContentAlpha(
                        hasRectFlight = flightRect != null,
                        isDismissing = isDismissing,
                        visualProgress = if (isDismissing) dismissRemainingProgress() else progress
                    )
                    val dragFrame = resolveImagePreviewVerticalDragFrame(
                        dragOffsetYPx = verticalDismissOffsetYPx,
                        containerHeightPx = fullHeightPx
                    )
                    val presentedCornerRadius = if (isDismissing) resolveImagePreviewDismissCornerRadiusDp(
                        remainingProgress = dismissRemainingProgress(),
                        startCornerRadiusDp = dismissStartCornerRadiusDp,
                        targetCornerRadiusDp = if (dismissSourceRect != null) {
                            sourceCornerRadiusDp * currentPageScale()
                        } else 0f,
                    ) else resolveImagePreviewPresentedCornerRadiusDp(
                        visualProgress = progress,
                        verticalDragProgress = if (isDismissing) 0f else dragFrame.progress,
                        hasSourceRect = shouldUseRectAnim,
                        sourceCornerRadiusDp = sourceCornerRadiusDp * currentPageScale()
                    )
                    if (flightRect != null) {
                        val baseScaleX = (flightRect.width / size.width).coerceAtLeast(0.01f)
                        val baseScaleY = (flightRect.height / size.height).coerceAtLeast(0.01f)
                        val dragScale = if (isDismissing) 1f else dragFrame.scale
                        scaleX = baseScaleX * dragScale
                        scaleY = baseScaleY * dragScale
                        // 竖滑拖拽期间双轴跟手（X/Y），dismiss 动画接管后由 flightRect 驱动
                        translationX = (flightRect.left + flightRect.right - size.width) / 2f +
                            if (isDismissing) 0f else verticalDismissOffsetXPx
                        translationY = (flightRect.top + flightRect.bottom - size.height) / 2f +
                            if (isDismissing) 0f else verticalDismissOffsetYPx
                        val cornerRadii = resolveImagePreviewCounterScaledCornerRadii(
                            cornerRadiusDp = presentedCornerRadius,
                            scaleX = baseScaleX * dragScale,
                            scaleY = baseScaleY * dragScale
                        )
                        shape = CounterScaledCornerShape(cornerRadii.horizontalDp, cornerRadii.verticalDp)
                        clip = true
                        transformOrigin = TransformOrigin.Center
                    } else {
                        val fallbackScale = if (isDismissing) {
                            dismissFallbackScale * (0.96f + 0.04f * dismissRemainingProgress())
                        } else resolveImagePreviewTransitionFrame(
                            rawProgress = progress,
                            hasSourceRect = false,
                            sourceCornerRadiusDp = sourceCornerRadiusDp
                        ).fallbackScale * dragFrame.scale
                        scaleX = fallbackScale
                        scaleY = fallbackScale
                        translationX = if (isDismissing) dismissOffsetXPx else verticalDismissOffsetXPx
                        translationY = if (isDismissing) dismissOffsetYPx else verticalDismissOffsetYPx
                        shape = RoundedCornerShape(presentedCornerRadius.dp)
                        clip = true
                        transformOrigin = TransformOrigin.Center
                    }
                }

            Box(
                 modifier = contentModifier
            ) {
                //  使用 HorizontalPager 实现滑动切换 + 3D立体动画
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val flightRect = currentFlightRect(currentTransitionProgress())
                            if (flightRect != null) {
                                val baseScaleX = (flightRect.width / size.width).coerceAtLeast(0.01f)
                                val baseScaleY = (flightRect.height / size.height).coerceAtLeast(0.01f)
                                val pageScale = currentPageScale()
                                val imageScale = if (isDismissing) {
                                    val targetScale = dismissTargetImageScale * pageScale
                                    targetScale + (dismissStartImageScale - targetScale) * dismissRemainingProgress()
                                } else {
                                    val sourceFillScale = currentSourceRect
                                        ?.let { source ->
                                            (currentImageDisplayRect ?: openingSeedRect)
                                                ?.takeIf { it.width > 0f && it.height > 0f }
                                                ?.let { displayed ->
                                                    maxOf(
                                                        source.width / displayed.width,
                                                        source.height / displayed.height
                                                    ) * pageScale
                                                }
                                        }
                                        ?: maxOf(baseScaleX, baseScaleY)
                                    sourceFillScale + (1f - sourceFillScale) * currentTransitionProgress().coerceIn(0f, 1f)
                                }
                                scaleX = imageScale / baseScaleX
                                scaleY = imageScale / baseScaleY
                                val imageRect = if (isDismissing) {
                                    dismissImageContentRect
                                } else {
                                    currentImageDisplayRect ?: openingSeedRect
                                }
                                if (imageRect != null) {
                                    val remainingFlight = 1f - currentTransitionProgress().coerceIn(0f, 1f)
                                    val viewportCenterX = (previewSurfaceRect.left + previewSurfaceRect.right) / 2f
                                    val viewportCenterY = (previewSurfaceRect.top + previewSurfaceRect.bottom) / 2f
                                    translationX = -scaleX * (imageRect.center.x - viewportCenterX) * remainingFlight
                                    translationY = -scaleY * (imageRect.center.y - viewportCenterY) * remainingFlight
                                } else {
                                    translationX = 0f
                                    translationY = 0f
                                }
                                transformOrigin = TransformOrigin.Center
                            } else {
                                scaleX = 1f
                                scaleY = 1f
                                translationX = 0f
                                translationY = 0f
                            }
                        },
                    beyondViewportPageCount = 1,  // 预加载相邻页面
                    // The image recognizer consumes vertical moves. Do not restart Pager's
                    // scrollable node when a drag starts; its hit path must survive until release.
                    userScrollEnabled = !isDismissing && !isPreparingDismiss &&
                        activeZoomScale <= 1.01f,
                    key = { images.getOrElse(it) { "" } }
                ) { page ->
                    // 所有图片默认平面横滑，可由同一个设置启用轻量 3D。
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag(IMAGE_PREVIEW_PAGE_TAG)
                            .graphicsLayer {
                                // 页面偏移（0 = 居中，-1 = 左边，1 = 右边）在这里读取而不是
                                // 组合期。currentPageOffsetFraction 横滑时每帧都变，
                                // 在组合期读取等于把每一帧都升级成一次重组；
                                // 放进 graphicsLayer lambda 后只触发重绘，不触发重组。
                                val pageOffset =
                                    (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                                // 3D 强度随进度平滑进入，替代 >0.92 硬阈值开关的尾段跳变。
                                val gallery3dBlend = if (gallery3dPageEnabled) {
                                    resolveImagePreviewGallery3DBlend(currentTransitionProgress())
                                } else {
                                    0f
                                }
                                if (gallery3dBlend > 0f) {
                                    val transform = resolveImagePreviewGalleryPageTransform(
                                        pageOffsetFraction = pageOffset,
                                        containerWidthPx = fullWidthPx
                                    )
                                    rotationY = transform.rotationY * gallery3dBlend
                                    translationX = transform.translationXPx * gallery3dBlend
                                    cameraDistance = 16f * density.density
                                    transformOrigin = TransformOrigin(
                                        pivotFractionX = transform.pivotFractionX,
                                        pivotFractionY = 0.5f
                                    )
                                    scaleX = 1f + (transform.scale - 1f) * gallery3dBlend
                                    scaleY = 1f + (transform.scale - 1f) * gallery3dBlend
                                    alpha = 1f + (transform.alpha - 1f) * gallery3dBlend
                                } else {
                                    rotationY = 0f
                                    translationX = 0f
                                    scaleX = 1f
                                    scaleY = 1f
                                    alpha = 1f
                                    transformOrigin = TransformOrigin.Center
                                }
                            }
                            .pointerInput(images.size, useCommentPreviewChrome) {
                                // 阻止点击穿透到关闭手势；多图时点按切换底部缩略图与顶栏显隐。
                                detectTapGestures {
                                    if (showOrdinaryImageActions || showLivePhotoMenu) return@detectTapGestures
                                    if (images.size > 1) {
                                        chromeOverlayVisible = !chromeOverlayVisible
                                    } else if (!useCommentPreviewChrome) {
                                        latestTriggerDismiss()
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        val imageUrl = remember(images.getOrNull(page)) {
                            normalizeImageUrl(images.getOrNull(page) ?: "")
                        }
                        // 缩略图与预览图的 URL 不同（预览剥离 @尺寸后缀），内存缓存键对不上，
                        // 原图下载前内容层只剩黑底。把网格已加载的缩略图 URL 设为
                        // placeholderMemoryCacheKey，morph 期间立即垫图，杜绝「先黑后图」。
                        val sourcePlaceholder = if (page == initialIndex) initialPlaceholder else
                            remember(images.getOrNull(page), sourceRects[page], gifImageLoader, sourceDataSaver, contentImageSettings.listQuality) {
                                resolveImagePreviewPlaceholder(
                                    context, gifImageLoader, images.getOrNull(page).orEmpty(),
                                    sourceDataSaver, contentImageSettings.listQuality,
                                    sourceWidthPx = sourceRects[page]?.width?.toInt()?.takeIf { it > 0 },
                                )
                            }
                        val placeholderCacheKey = sourcePlaceholder.cacheKey
                        val decodeSize = remember(page, imageUrl, page in originalQualityPages) {
                            resolveImageDecodeSize(
                                if (page in originalQualityPages) {
                                    ImageDecodeTarget.ORIGINAL_QUALITY
                                } else {
                                    ImageDecodeTarget.FULLSCREEN_PREVIEW
                                }
                            )
                        }
                        val previewQuality = com.android.purebilibili.core.ui.components.LocalContentImageSettings.current.previewQuality
                        val showOriginal = page in originalQualityPages
                        val displayedImageUrl = remember(imageUrl, previewQuality, showOriginal) {
                            com.android.purebilibili.core.util.BiliImageQualityPolicy.resolvePreviewUrl(imageUrl, previewQuality, showOriginal)
                        }
                        val previewRequest = remember(context, displayedImageUrl, decodeSize, placeholderCacheKey, requestToken, publicContent) {
                            ImageRequest.Builder(context)
                                .data(displayedImageUrl)
                                .originalBiliImage()
                                .diskCacheKey(displayedImageUrl)
                                // 预览必须采样解码，避免超大原图超过 Canvas 单位图绘制上限。
                                .size(decodeSize.widthPx, decodeSize.heightPx)
                                .placeholderMemoryCacheKey(placeholderCacheKey)
                                // B 站图片需要固定 Referer；公开内容（RSS 正文）改由匿名图片链路按图片站点补 Referer。
                                .apply {
                                    if (!publicContent) {
                                        httpHeaders(NetworkHeaders.Builder().set("Referer", "https://www.bilibili.com/").build())
                                    }
                                }
                                // 进出场由画廊自身的 morph 控制，图片请求不能随退出状态重建。
                                .crossfade(false)
                                .listener(
                                    onSuccess = { _, result ->
                                        val loadedBitmap = (result.image as? coil3.BitmapImage)?.bitmap
                                        hdrPages[page] = bitmapHasUltraHdrGainmap(loadedBitmap)
                                        if (placeholderCacheKey != null) {
                                            ImagePreviewOverlayController.recordSourceImage(
                                                requestToken,
                                                placeholderCacheKey.key,
                                                result.image,
                                            )
                                        }
                                    }
                                )
                                .build()
                        }

                        val rawRotationSteps = pageRotationSteps[page] ?: 0
                        val targetRotationDegrees = if (isDismissing || isPreparingDismiss) {
                            ((rawRotationSteps + 2) / 4) * 360f
                        } else {
                            rawRotationSteps * 90f
                        }
                        ZoomableImage(
                            model = previewRequest,
                            initialImage = sourcePlaceholder.image,
                            onImageDrawn = {
                                if (!isDismissing && page == pagerState.currentPage &&
                                    (currentImageDisplayRect != null || sourcePlaceholder.image != null) &&
                                    reportedDrawnPage[0] !== pageDrawIdentity
                                ) {
                                    reportedDrawnPage[0] = pageDrawIdentity
                                    drawnPages.trySend(pageDrawIdentity)
                                }
                            },
                            onImageError = {
                                if (page == pagerState.currentPage && sourcePlaceholder.image == null) previewLoadFailed = true
                            },
                            originalImageUrl = imageUrl,
                            originalQuality = page in originalQualityPages,
                            publicContent = publicContent,
                            contentDescription = null,
                            imageLoader = gifImageLoader,  //  使用 GIF 加载器
                            modifier = Modifier.fillMaxSize(),
                            resetZoomTrigger = if (page == pagerState.currentPage) zoomResetTrigger else 0,
                            rotationDegrees = targetRotationDegrees,
                            gesturesEnabled = !isDismissing && !isPreparingDismiss && !showOrdinaryImageActions && !showLivePhotoMenu,
                            displayRectTrackingEnabled = page == pagerState.currentPage && !isDismissing,
                            hasPreviousPage = page > 0,
                            hasNextPage = page < images.lastIndex,
                            onEdgePageTurn = { direction ->
                                if (page == pagerState.currentPage && !isDismissing && !isPreparingDismiss) {
                                    val targetPage = (page + direction).coerceIn(0, images.lastIndex)
                                    if (targetPage != page) {
                                        activeZoomScale = 1f
                                        scope.launch { pagerState.animateScrollToPage(targetPage) }
                                    }
                                }
                            },
                            onZoomChange = {
                                if (page == pagerState.currentPage) activeZoomScale = it
                            },
                            onDisplayRectChange = { rect ->
                                if (!isDismissing && page == pagerState.currentPage) {
                                    currentImageDisplayRect = rect
                                    if (rect != null) {
                                        openingHasDrawable = true
                                        previewLoadFailed = false
                                    }
                                }
                            },
                            onVerticalDismissDragStart = {
                                if (page == pagerState.currentPage && !isDismissing) {
                                    isVerticalDismissDragging = true
                                    scope.launch {
                                        verticalDismissSnapAnim.stop()
                                        verticalDismissSnapAnimX.stop()
                                    }
                                }
                            },
                            onVerticalDismissDrag = { dragDelta ->
                                if (page == pagerState.currentPage && !isDismissing && isVerticalDismissDragging) {
                                    verticalDismissOffsetYPx += dragDelta.y
                                    verticalDismissOffsetXPx += dragDelta.x
                                }
                            },
                            onVerticalDismissDragEnd2D = { releaseVelocity ->
                                if (page == pagerState.currentPage && !isDismissing && isVerticalDismissDragging) {
                                    isVerticalDismissDragging = false
                                    val releaseVelocityX = releaseVelocity.x
                                    val releaseVelocityY = releaseVelocity.y
                                    val dragFrame = resolveImagePreviewVerticalDragFrame(
                                        dragOffsetYPx = verticalDismissOffsetYPx,
                                        containerHeightPx = fullHeightPx
                                    )
                                    val draggedRect = resolveImagePreviewDraggedDisplayRect(
                                        displayedImageRect = currentFlightRect(
                                            currentTransitionProgress()
                                        ) ?: previewSurfaceRect,
                                        translationYPx = verticalDismissOffsetYPx,
                                        translationXPx = verticalDismissOffsetXPx,
                                        scale = dragFrame.scale
                                    )
                                    when (
                                        resolveImagePreviewVerticalDismissDecision(
                                            dragOffsetYPx = verticalDismissOffsetYPx,
                                            containerHeightPx = fullHeightPx,
                                            velocityYPxPerSec = releaseVelocityY,
                                        )
                                    ) {
                                        ImagePreviewVerticalDismissDecision.DISMISS -> triggerDismiss(
                                            startRect = draggedRect,
                                            backdropStartAlpha = dragFrame.backdropAlphaMultiplier,
                                            initialVelocityY = releaseVelocityY,
                                            initialVelocityX = releaseVelocityX,
                                        )
                                        ImagePreviewVerticalDismissDecision.SNAP_BACK -> {
                                            scope.launch {
                                                launch {
                                                    verticalDismissSnapAnim.snapTo(verticalDismissOffsetYPx)
                                                    verticalDismissSnapAnim.animateTo(
                                                        targetValue = 0f,
                                                        animationSpec = interactiveSnapSpring(),
                                                        initialVelocity = clampImagePreviewDismissVelocity(releaseVelocityY),
                                                    ) {
                                                        verticalDismissOffsetYPx = value
                                                    }
                                                }
                                                launch {
                                                    verticalDismissSnapAnimX.snapTo(verticalDismissOffsetXPx)
                                                    verticalDismissSnapAnimX.animateTo(
                                                        targetValue = 0f,
                                                        animationSpec = interactiveSnapSpring(),
                                                        initialVelocity = clampImagePreviewDismissVelocity(releaseVelocityX),
                                                    ) {
                                                        verticalDismissOffsetXPx = value
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            onExtremeAspectRatioDetected = {
                                // 长条图自动启用原图区域解码，放大和滚动时按视口补充高清内容。
                                originalQualityPages = originalQualityPages + page
                            },
                            onVerticalDismissDragCancel = {
                                if (page == pagerState.currentPage && !isDismissing) {
                                    isVerticalDismissDragging = false
                                    scope.launch {
                                        launch {
                                            verticalDismissSnapAnim.snapTo(verticalDismissOffsetYPx)
                                            verticalDismissSnapAnim.animateTo(
                                                targetValue = 0f,
                                                animationSpec = interactiveSnapSpring()
                                            ) {
                                                verticalDismissOffsetYPx = value
                                            }
                                        }
                                        launch {
                                            verticalDismissSnapAnimX.snapTo(verticalDismissOffsetXPx)
                                            verticalDismissSnapAnimX.animateTo(
                                                targetValue = 0f,
                                                animationSpec = interactiveSnapSpring()
                                            ) {
                                                verticalDismissOffsetXPx = value
                                            }
                                        }
                                    }
                                }
                            },
                            onLongPress = {
                                if (
                                    page == pagerState.currentPage &&
                                    shouldHandleImagePreviewLongPressSave(
                                        longPressSaveEnabled = longPressSaveEnabled,
                                        imageUrl = imageUrl,
                                        isSaving = isSaving
                                    )
                                ) {
                                    haptic(resolveImagePreviewLongPressSaveStartFeedback())
                                    if (onImageLongPress != null) {
                                        onImageLongPress(imageUrl)
                                    } else {
                                        showOrdinaryImageActions = true
                                    }
                                }
                            },
                            onClick = {
                                if (images.size > 1) {
                                    chromeOverlayVisible = !chromeOverlayVisible
                                } else if (!useCommentPreviewChrome) {
                                    // 单图点击关闭预览
                                    triggerDismiss()
                                }
                            }
                        )
                        val currentRawUrl = images.getOrNull(page).orEmpty()
                        val liveVideoUrl = resolveLivePhotoVideoUrl(
                            rawUrl = currentRawUrl,
                            pageIndex = page,
                            livePhotoVideos = livePhotoVideos
                        )
                        // 实况照片按进度平滑淡入；0.7 前不合成，避免飞行早期白白挂播放器。
                        // 门限用 derivedStateOf 供组合期判断，alpha 在 graphicsLayer 内逐帧读取，不触发重组。
                        val livePhotoProgressReady by remember {
                            derivedStateOf {
                                val progress = if (backProgress > 0f) 1f - backProgress else animateTrigger.value
                                progress >= 0.7f
                            }
                        }
                        if (
                            !liveVideoUrl.isNullOrBlank() &&
                            isLivePhotoEnabled &&
                            page == pagerState.currentPage &&
                            !isDismissing &&
                            livePhotoProgressReady && activeZoomScale <= 1.05f
                        ) {
                            LivePhotoPlayback(
                                videoUrl = liveVideoUrl,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        alpha = resolveImagePreviewLivePhotoAlpha(
                                            if (backProgress > 0f) 1f - backProgress else currentTransitionProgress()
                                        )
                                    },
                                isPlaying = isLivePhotoPlaying,
                                isMuted = isLivePhotoMuted,
                                playerRef = { livePhotoPlayer = it },
                                onClick = {
                                    if (showLivePhotoMenu) {
                                        showLivePhotoMenu = false
                                    } else if (images.size > 1) {
                                        chromeOverlayVisible = !chromeOverlayVisible
                                    } else if (!useCommentPreviewChrome) {
                                        triggerDismiss()
                                    }
                                },
                                onLongPress = {
                                    if (
                                        page == pagerState.currentPage &&
                                        shouldHandleImagePreviewLongPressSave(
                                            longPressSaveEnabled = longPressSaveEnabled,
                                            imageUrl = imageUrl,
                                            isSaving = isSaving
                                        )
                                    ) {
                                        haptic(resolveImagePreviewLongPressSaveStartFeedback())
                                        if (onImageLongPress != null) {
                                            onImageLongPress(imageUrl)
                                        } else {
                                            showOrdinaryImageActions = true
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // 3. UI 覆盖层 - 退出时先于图片清掉 chrome，只剩干净一镜 morph；多图点按可平滑隐藏。
            if (chromeOverlayAlpha > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = resolveImagePreviewChromeAlpha(
                            visualProgress = currentTransitionProgress(),
                            isDismissing = isDismissing
                        ) * chromeOverlayAlpha
                    }
            ) {
                val safeDrawingPadding = WindowInsets.safeDrawing.asPaddingValues()
                val overlayPadding = resolveImagePreviewOverlayPadding(
                    safeInsetStart = safeDrawingPadding.calculateStartPadding(layoutDirection),
                    safeInsetTop = safeDrawingPadding.calculateTopPadding(),
                    safeInsetEnd = safeDrawingPadding.calculateEndPadding(layoutDirection),
                    safeInsetBottom = safeDrawingPadding.calculateBottomPadding()
                )
                if (currentPageHasHdr && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(
                                start = overlayPadding.start + AppSpacingTokens.Medium,
                                top = overlayPadding.top + AppSpacingTokens.Medium,
                            )
                            .clip(CircleShape)
                            .background(
                                if (ultraHdrBoostEnabled) {
                                    MediaContrastPalette.Scrim.copy(alpha = 0.72f)
                                } else {
                                    MediaContrastPalette.Scrim.copy(alpha = 0.42f)
                                }
                            )
                            .appActionClickable {
                                ultraHdrBoostEnabled = !ultraHdrBoostEnabled
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        AppText(
                            text = if (ultraHdrBoostEnabled) "Ultra HDR" else stringResource(R.string.w11_hdr_off),
                            color = MediaContrastPalette.Foreground.copy(
                                alpha = if (ultraHdrBoostEnabled) 0.96f else 0.7f
                            ),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                val resolvedText = resolveImagePreviewText(
                    textContent = textContent,
                    currentPage = pagerState.currentPage,
                    totalPages = images.size
                )
                val textPlacement = textContent?.placement ?: ImagePreviewTextPlacement.OVERLAY_BOTTOM
                val shouldShowResolvedText = shouldShowImagePreviewText(
                    hasText = resolvedText != null,
                    textVisible = imagePreviewTextVisible
                ) && useCommentPreviewChrome

                if (!useCommentPreviewChrome &&
                    resolvedText != null &&
                    shouldShowResolvedText &&
                    textPlacement == ImagePreviewTextPlacement.OVERLAY_BOTTOM
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(
                                start = overlayPadding.start + AppSpacingTokens.Small,
                                end = overlayPadding.end + AppSpacingTokens.Small,
                                bottom = overlayPadding.bottom + AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.Large + AppSpacingTokens.Micro
                            )
                            .graphicsLayer {
                                // transform 在这里就地求值：它只依赖 currentPageOffsetFraction，
                                // 而那个值横滑时每帧都变，放在组合期会拖着整段文字浮层一起重组。
                                val textTransform = resolveImagePreviewTextTransform(
                                    pageOffsetFraction = pagerState.currentPageOffsetFraction
                                )
                                alpha = textTransform.alpha
                                rotationX = textTransform.rotationX
                                translationY = textTransform.translateYDp.dp.toPx()
                                cameraDistance = 10f * this.density
                                transformOrigin = TransformOrigin(0.5f, 1f)
                            }
                            .clickable {
                                imagePreviewTextVisible =
                                    resolveImagePreviewTextVisibilityAfterToggle(imagePreviewTextVisible)
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .widthIn(max = AppSpacingTokens.TripleExtraLarge * 11 + AppSpacingTokens.DoubleExtraLarge)
                                .clip(AppShapes.container(ContainerLevel.Sheet))
                                .background(
                                    androidx.compose.ui.graphics.Brush.verticalGradient(
                                        colors = listOf(
                                            MediaContrastPalette.Scrim.copy(alpha = 0.72f),
                                            MediaContrastPalette.Scrim.copy(alpha = 0.56f)
                                        )
                                    )
                                )
                                .padding(horizontal = AppSpacingTokens.Large, vertical = AppSpacingTokens.Medium + AppSpacingTokens.Micro / 2)
                        ) {
                            AnimatedContent(
                                targetState = pagerState.currentPage,
                                transitionSpec = {
                                    if (reducePreviewMotion) {
                                        (EnterTransition.None togetherWith ExitTransition.None).using(null)
                                    } else {
                                        (fadeIn(animationSpec = emphasizedEnterTween(250)) + slideInVertically(
                                            animationSpec = emphasizedEnterTween(250)
                                        ) { it / 3 }) togetherWith
                                            (fadeOut(animationSpec = emphasizedExitTween(180)) + slideOutVertically(
                                                animationSpec = emphasizedExitTween(180)
                                            ) { -it / 4 })
                                    }
                                },
                                label = "imagePreviewTextSwitch"
                            ) { page ->
                                val currentText = resolveImagePreviewText(
                                    textContent = textContent,
                                    currentPage = page,
                                    totalPages = images.size
                                ) ?: resolvedText
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall + AppSpacingTokens.Micro)
                                ) {
                                    if (currentText.headline.isNotBlank() || currentText.pageIndicator.isNotBlank()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small + AppSpacingTokens.Micro),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (currentText.headline.isNotBlank()) {
                                                AppText(
                                                    text = currentText.headline,
                                                    color = MediaContrastPalette.Foreground.copy(alpha = 0.9f),
                                                    fontSize = MaterialTheme.typography.labelMedium.fontSize,
                                                    maxLines = 1,
                                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                            }
                                            if (currentText.pageIndicator.isNotBlank()) {
                                                AppText(
                                                    text = currentText.pageIndicator,
                                                    color = MediaContrastPalette.Foreground.copy(alpha = 0.64f),
                                                    fontSize = MaterialTheme.typography.labelSmall.fontSize
                                                )
                                            }
                                        }
                                    }
                                    if (currentText.body.isNotBlank()) {
                                        AppText(
                                            text = currentText.body,
                                            color = MediaContrastPalette.Foreground.copy(alpha = 0.94f),
                                            fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                                            lineHeight = MaterialTheme.typography.bodyLarge.lineHeight,
                                            maxLines = 4,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 普通画廊底部：多图提供缩略图拖拽条（拖拽时上方浮现页码气泡，结束后底栏页码自动淡出），单图保留 1/1。
                if (!useCommentPreviewChrome) {
                    var thumbnailScrubbing by remember(requestToken) { mutableStateOf(false) }
                    var pageTextVisible by remember(requestToken) { mutableStateOf(true) }
                    LaunchedEffect(pagerState.currentPage, thumbnailScrubbing, images.size) {
                        if (images.size <= 1) {
                            pageTextVisible = true
                        } else if (thumbnailScrubbing) {
                            pageTextVisible = false
                        } else {
                            pageTextVisible = true
                            kotlinx.coroutines.delay(1_400L)
                            pageTextVisible = false
                        }
                    }
                    val pageTextAlpha by androidx.compose.animation.core.animateFloatAsState(
                        targetValue = if (pageTextVisible) 1f else 0f,
                        animationSpec = if (reducePreviewMotion) {
                            androidx.compose.animation.core.snap()
                        } else {
                            androidx.compose.animation.core.tween(durationMillis = 220)
                        },
                        label = "imagePreviewPageTextAlpha",
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .testTag(IMAGE_PREVIEW_PAGE_INDICATOR_TAG)
                            .background(
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        MediaContrastPalette.Scrim.copy(alpha = 0.42f)
                                    )
                                )
                            )
                            .padding(
                                start = overlayPadding.start + AppSpacingTokens.Small,
                                top = AppSpacingTokens.Small,
                                end = overlayPadding.end + AppSpacingTokens.Small,
                                bottom = overlayPadding.bottom + AppSpacingTokens.Small
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall),
                    ) {
                        if (images.size > 1) {
                            ImagePreviewThumbnailScrubber(
                                images = images,
                                currentIndex = pagerState.currentPage,
                                imageLoader = gifImageLoader,
                                onSelectIndex = { targetIndex ->
                                    if (targetIndex != pagerState.currentPage) {
                                        scope.launch { pagerState.scrollToPage(targetIndex) }
                                    }
                                },
                                onScrubbingChange = { thumbnailScrubbing = it },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        AppText(
                            text = "${pagerState.currentPage + 1}/${images.size}",
                            color = Color.White,
                            fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                            modifier = Modifier.graphicsLayer { alpha = pageTextAlpha },
                        )
                    }
                }

                val chromeModifier = Modifier.graphicsLayer {
                    // 同上：横滑期间 currentPageOffsetFraction 每帧变化，
                    // 原先在组合期读取会让整个 chrome（顶栏 + 底栏 + 页码）每帧重组。
                    // graphicsLayer 的 lambda 本身就是 Density，不需要外部的 with(density)。
                    val chromeOffset = pagerState.currentPageOffsetFraction.coerceIn(-1f, 1f)
                    rotationZ = -chromeOffset * 2.8f
                    translationX = (-chromeOffset * 10f).dp.toPx()
                    transformOrigin = TransformOrigin.Center
                }

                val rotateCurrentPage: () -> Unit = {
                    val currentPage = pagerState.currentPage
                    pageRotationSteps[currentPage] = (pageRotationSteps[currentPage] ?: 0) + 1
                    if (activeZoomScale > 1.01f) {
                        zoomResetTrigger += 1
                    }
                }

                // 顶部按钮栏（关闭 + 页码 + 旋转 + 下载）
                if (useCommentPreviewChrome && commentContext != null) {
                    val currentPage = pagerState.currentPage
                    val isOriginalQuality = currentPage in originalQualityPages
                    ImagePreviewCommentTopBar(
                        label = if (isOriginalQuality) {
                            stringResource(R.string.w11_original_image_mode)
                        } else {
                            commentContext.originalSizeLabels.getOrNull(currentPage)
                                ?: resolveCommentImageOriginalSizeLabel(null)
                        },
                        shareIcon = shareIcon,
                        isSharing = isSharing,
                        enabled = !isSharing && !isSaving,
                        onDismiss = { triggerDismiss() },
                        onShare = { requestShareCurrentImage(currentImageUrl) },
                        onRotate = if (previewRotateButtonVisible) rotateCurrentPage else null,
                        onViewOriginal = {
                            // 原图保留安全的整图底图，高清细节由可见区域解码提供。
                            originalQualityPages = originalQualityPages + currentPage
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(
                                start = overlayPadding.start,
                                top = overlayPadding.top,
                                end = overlayPadding.end
                            )
                            .then(chromeModifier)
                    )
                } else if (useCommentPreviewChrome && textContent != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(
                            start = overlayPadding.start,
                            top = overlayPadding.top,
                            end = overlayPadding.end
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 关闭按钮
                    AppFilledIconButton(
                        onClick = { triggerDismiss() },
                        colors = AppIconButtonDefaults.colors(
                            containerColor = MediaContrastPalette.Scrim.copy(0.5f),
                            contentColor = MediaContrastPalette.Foreground,
                        )
                    ) {
                        AppIcon(
                            imageVector = rememberAppClearIcon(),
                            contentDescription = stringResource(R.string.w11_close),
                            tint = MediaContrastPalette.Foreground
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = AppSpacingTokens.Medium),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            resolvedText != null && shouldShowResolvedText && textPlacement == ImagePreviewTextPlacement.TOP_BAR -> {
                                Box(
                                    modifier = Modifier.graphicsLayer {
                                        val textTransform = resolveImagePreviewTextTransform(
                                            pageOffsetFraction = pagerState.currentPageOffsetFraction
                                        )
                                        alpha = textTransform.alpha
                                        translationY = (textTransform.translateYDp * 0.45f).dp.toPx()
                                    }
                                ) {
                                    AnimatedContent(
                                        targetState = pagerState.currentPage,
                                        transitionSpec = {
                                            if (reducePreviewMotion) {
                                                (EnterTransition.None togetherWith ExitTransition.None).using(null)
                                            } else {
                                                val isForward = targetState > initialState
                                                (fadeIn(animationSpec = emphasizedEnterTween(220)) +
                                                    slideInHorizontally { fullWidth ->
                                                        if (isForward) fullWidth / 3 else -fullWidth / 3
                                                    }) togetherWith
                                                    (fadeOut(animationSpec = emphasizedExitTween(160)) +
                                                        slideOutHorizontally { fullWidth ->
                                                            if (isForward) -fullWidth / 4 else fullWidth / 4
                                                        })
                                            }
                                        },
                                        label = "imagePreviewTopBarTextSwitch"
                                    ) { page ->
                                        val pageText = resolveImagePreviewText(
                                            textContent = textContent,
                                            currentPage = page,
                                            totalPages = images.size
                                        ) ?: resolvedText
                                        val primaryText = pageText.body.ifBlank { pageText.headline }
                                        val secondaryText = if (
                                            pageText.body.isNotBlank() &&
                                            pageText.headline.isNotBlank()
                                        ) {
                                            pageText.headline
                                        } else {
                                            ""
                                        }
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Micro)
                                        ) {
                                            if (secondaryText.isNotBlank()) {
                                                AppText(
                                                    text = secondaryText,
                                                    color = MediaContrastPalette.Foreground.copy(alpha = 0.82f),
                                                    fontSize = MaterialTheme.typography.labelSmall.fontSize,
                                                    maxLines = 1,
                                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                                )
                                            }
                                            if (primaryText.isNotBlank()) {
                                                AppText(
                                                    text = primaryText,
                                                    color = MediaContrastPalette.Foreground,
                                                    fontSize = MaterialTheme.typography.labelMedium.fontSize,
                                                    maxLines = 2,
                                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                                    modifier = Modifier
                                                        .background(MediaContrastPalette.Scrim.copy(0.5f), AppShapes.container(ContainerLevel.Card))
                                                        .padding(horizontal = AppSpacingTokens.Medium, vertical = AppSpacingTokens.ExtraSmall + AppSpacingTokens.Micro)
                                                )
                                            }
                                            if (images.size > 1) {
                                                AppText(
                                                    text = "${page + 1} / ${images.size}",
                                                    color = MediaContrastPalette.Foreground.copy(alpha = 0.8f),
                                                    fontSize = MaterialTheme.typography.labelSmall.fontSize
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            images.size > 1 -> {
                                AppText(
                                    "${pagerState.currentPage + 1} / ${images.size}",
                                    color = MediaContrastPalette.Foreground,
                                    fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                                    modifier = Modifier
                                        .background(MediaContrastPalette.Scrim.copy(0.5f), AppShapes.container(ContainerLevel.Card))
                                        .padding(horizontal = AppSpacingTokens.Medium, vertical = AppSpacingTokens.ExtraSmall + AppSpacingTokens.Micro)
                                )
                            }
                        }
                    }

                    if (resolvedText != null) {
                        AppFilledIconButton(
                            onClick = {
                                imagePreviewTextVisible =
                                    resolveImagePreviewTextVisibilityAfterToggle(imagePreviewTextVisible)
                            },
                            colors = AppIconButtonDefaults.colors(
                                containerColor = MediaContrastPalette.Scrim.copy(0.5f),
                                contentColor = MediaContrastPalette.Foreground,
                            )
                        ) {
                            AppIcon(
                                imageVector = if (imagePreviewTextVisible) {
                                    rememberAppVisibilityOffIcon()
                                } else {
                                    rememberAppVisibilityOnIcon()
                                },
                                contentDescription = stringResource(if (imagePreviewTextVisible) R.string.w11_hide_image_text else R.string.w11_show_image_text),
                                tint = MediaContrastPalette.Foreground
                            )
                        }
                        Spacer(modifier = Modifier.width(AppSpacingTokens.Small))
                    }

                    if (previewRotateButtonVisible) {
                        ImagePreviewRotateButton(
                            onClick = rotateCurrentPage,
                            enabled = !isDismissing && !isPreparingDismiss,
                        )
                        Spacer(modifier = Modifier.width(AppSpacingTokens.Small))
                    }

                    // 分享按钮
                    AppFilledIconButton(
                        onClick = {
                            requestShareCurrentImage(currentImageUrl)
                        },
                        enabled = !isSharing && !isSaving,
                        colors = AppIconButtonDefaults.colors(
                            containerColor = MediaContrastPalette.Scrim.copy(0.5f),
                            contentColor = MediaContrastPalette.Foreground,
                        )
                    ) {
                        if (isSharing) {
                            AdaptiveLoadingIndicator(
                                size = AppSpacingTokens.ExtraLarge,
                                color = MediaContrastPalette.Foreground,
                                strokeWidth = AppSpacingTokens.Micro
                            )
                        } else {
                            AppIcon(
                                imageVector = shareIcon,
                                contentDescription = stringResource(R.string.w11_share_image),
                                tint = MediaContrastPalette.Foreground
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(AppSpacingTokens.Small))

                    //  下载按钮
                    AppFilledIconButton(
                        onClick = {
                            requestSaveCurrentImage(currentImageUrl)
                        },
                        enabled = !isSaving && !isSharing,
                        colors = AppIconButtonDefaults.colors(
                            containerColor = MediaContrastPalette.Scrim.copy(0.5f),
                            contentColor = MediaContrastPalette.Foreground,
                        )
                    ) {
                        if (isSaving) {
                            AdaptiveLoadingIndicator(
                                size = AppSpacingTokens.ExtraLarge,
                                color = MediaContrastPalette.Foreground,
                                strokeWidth = AppSpacingTokens.Micro
                            )
                        } else {
                            AppIcon(
                                imageVector = rememberAppDownloadIcon(),
                                contentDescription = stringResource(R.string.w11_save_image),
                                tint = MediaContrastPalette.Foreground
                            )
                        }
                    }
                }
                } else if (previewRotateButtonVisible) {
                    ImagePreviewRotateButton(
                        onClick = rotateCurrentPage,
                        enabled = !isDismissing && !isPreparingDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(
                                top = overlayPadding.top,
                                end = overlayPadding.end,
                            )
                            .then(chromeModifier),
                    )
                }

                if (useCommentPreviewChrome && commentContext != null) {
                    var commentThumbnailScrubbing by remember(requestToken) { mutableStateOf(false) }
                    var commentPageTextVisible by remember(requestToken) { mutableStateOf(true) }
                    LaunchedEffect(pagerState.currentPage, commentThumbnailScrubbing, images.size) {
                        if (images.size <= 1) {
                            commentPageTextVisible = false
                        } else if (commentThumbnailScrubbing) {
                            commentPageTextVisible = false
                        } else {
                            commentPageTextVisible = true
                            kotlinx.coroutines.delay(1_400L)
                            commentPageTextVisible = false
                        }
                    }
                    val commentPageTextAlpha by androidx.compose.animation.core.animateFloatAsState(
                        targetValue = if (commentPageTextVisible) 1f else 0f,
                        animationSpec = if (reducePreviewMotion) {
                            androidx.compose.animation.core.snap()
                        } else {
                            androidx.compose.animation.core.tween(durationMillis = 220)
                        },
                        label = "commentPreviewPageTextAlpha",
                    )
                    val commentPanelAlpha by androidx.compose.animation.core.animateFloatAsState(
                        targetValue = if (commentThumbnailScrubbing) 0.45f else 1f,
                        animationSpec = if (reducePreviewMotion) {
                            androidx.compose.animation.core.snap()
                        } else {
                            androidx.compose.animation.core.tween(durationMillis = 160)
                        },
                        label = "commentPreviewPanelScrubAlpha",
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(
                                start = overlayPadding.start,
                                end = overlayPadding.end,
                                bottom = overlayPadding.bottom + AppSpacingTokens.Medium
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall),
                    ) {
                        if (images.size > 1) {
                            ImagePreviewThumbnailScrubber(
                                images = images,
                                currentIndex = pagerState.currentPage,
                                imageLoader = gifImageLoader,
                                onSelectIndex = { targetIndex ->
                                    if (targetIndex != pagerState.currentPage) {
                                        scope.launch { pagerState.scrollToPage(targetIndex) }
                                    }
                                },
                                onScrubbingChange = { commentThumbnailScrubbing = it },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            AppText(
                                text = "${pagerState.currentPage + 1}/${images.size}",
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = MaterialTheme.typography.labelMedium.fontSize,
                                modifier = Modifier.graphicsLayer { alpha = commentPageTextAlpha },
                            )
                        }
                        ImagePreviewCommentPanel(
                            context = commentContext,
                            likeIcon = likeIcon,
                            likeFilledIcon = likeFilledIcon,
                            shareIcon = shareIcon,
                            isSharing = isSharing,
                            enabled = !isSharing && !isSaving,
                            onShare = { requestShareCurrentImage(currentImageUrl) },
                            onReply = {
                                commentContext.onReplyClick?.invoke()
                                triggerDismiss()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer { alpha = commentPanelAlpha }
                                .then(chromeModifier)
                        )
                    }
                }

                // 左上角实况照片控制胶囊（菜单在同窗外层渲染以复用 Backdrop 实时模糊）
                if (!currentLiveVideoUrl.isNullOrBlank() && !useCommentPreviewChrome) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(
                                start = maxOf(12.dp, safeDrawingPadding.calculateStartPadding(layoutDirection) + 4.dp),
                                top = overlayPadding.top
                            )
                            .onGloballyPositioned { coordinates ->
                                val pos = coordinates.positionInRoot()
                                livePhotoMenuAnchorOffset = IntOffset(
                                    x = pos.x.roundToInt(),
                                    y = (pos.y + coordinates.size.height).roundToInt(),
                                )
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(MediaContrastPalette.Scrim.copy(alpha = 0.65f))
                                .appActionClickable { showLivePhotoMenu = !showLivePhotoMenu }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LivePhotoIcon(
                                enabled = isLivePhotoEnabled,
                                tint = Color.White.copy(alpha = if (isLivePhotoEnabled) 1f else 0.8f),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            AppText(
                                text = stringResource(if (isLivePhotoEnabled) R.string.w11_live_photo else R.string.w11_live_photo_off),
                                color = Color.White,
                                fontSize = MaterialTheme.typography.labelMedium.fontSize,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            AppIcon(
                                imageVector = if (showLivePhotoMenu) rememberAppChevronUpIcon() else rememberAppChevronDownIcon(),
                                contentDescription = stringResource(R.string.w11_live_photo_menu),
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // 声音开关和实况菜单共用顶部安全区。
                if (!currentLiveVideoUrl.isNullOrBlank() && isLivePhotoEnabled) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(
                                end = maxOf(12.dp, safeDrawingPadding.calculateEndPadding(layoutDirection) + 4.dp),
                                top = overlayPadding.top,
                            )
                            .clip(CircleShape)
                            .background(MediaContrastPalette.Scrim.copy(alpha = 0.65f))
                            .appActionClickable { isLivePhotoMuted = !isLivePhotoMuted }
                            .padding(8.dp)
                    ) {
                        AppIcon(
                            imageVector = if (isLivePhotoMuted) {
                                Icons.AutoMirrored.Filled.VolumeOff
                            } else {
                                Icons.AutoMirrored.Filled.VolumeUp
                            },
                            contentDescription = stringResource(if (isLivePhotoMuted) R.string.w11_unmute else R.string.w11_mute),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            }
    }
    ImagePreviewLivePhotoMenuOverlay(
        visible = showLivePhotoMenu && !currentLiveVideoUrl.isNullOrBlank(),
        backdrop = actionSheetBackdropSource.backdrop,
        anchorOffset = livePhotoMenuAnchorOffset,
        isLivePhotoEnabled = isLivePhotoEnabled,
        onDismiss = { showLivePhotoMenu = false },
        onToggleLivePhoto = {
            isLivePhotoEnabled = !isLivePhotoEnabled
            if (isLivePhotoEnabled) {
                isLivePhotoPlaying = true
            }
            showLivePhotoMenu = false
        },
        onReplay = {
            isLivePhotoEnabled = true
            isLivePhotoPlaying = true
            livePhotoPlayer?.seekTo(0)
            livePhotoPlayer?.play()
            showLivePhotoMenu = false
        },
    )
    ImagePreviewActionBottomSheet(
        visible = showOrdinaryImageActions,
        hasLivePhoto = !currentLiveVideoUrl.isNullOrBlank(),
        hasMultipleImages = images.size > 1,
        onDismiss = { showOrdinaryImageActions = false },
        onViewOriginal = {
            showOrdinaryImageActions = false
            originalQualityPages = originalQualityPages + pagerState.currentPage
        },
        onShare = {
            showOrdinaryImageActions = false
            requestShareCurrentImage(currentImageUrl)
        },
        onCopyLink = {
            showOrdinaryImageActions = false
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard?.setPrimaryClip(
                ClipData.newPlainText(context.getString(R.string.w11_image_link), currentImageUrl)
            )
        },
        onSaveImage = {
            showOrdinaryImageActions = false
            requestSaveCurrentImage(currentImageUrl)
        },
        onSaveMotionPhoto = {
            showOrdinaryImageActions = false
            currentLiveVideoUrl?.let { requestSaveMotionPhoto(currentImageUrl, it) }
        },
        onSaveLiveVideo = {
            showOrdinaryImageActions = false
            currentLiveVideoUrl?.let { requestSaveLivePhotoVideo(it) }
        },
        onSaveAllImages = {
            showOrdinaryImageActions = false
            requestSaveAllImages()
        },
    )
    }
    }
}

private data class ImagePreviewSheetActionItem(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

@Composable
private fun ImagePreviewLivePhotoMenuOverlay(
    visible: Boolean,
    backdrop: Backdrop?,
    anchorOffset: IntOffset,
    isLivePhotoEnabled: Boolean,
    onDismiss: () -> Unit,
    onToggleLivePhoto: () -> Unit,
    onReplay: () -> Unit,
) {
    val reduceMotion = rememberSystemReduceMotion()
    val glassEnabled = LocalAppThemeConfig.current.liquidGlassEnabled &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val blurAllowed = glassEnabled &&
        backdrop != null &&
        !reduceMotion &&
        !isLowBlurBudgetForced()
    val menuShape = RoundedCornerShape(16.dp).withGlassCorners(glassEnabled)
    val refreshIcon = rememberAppRefreshIcon()

    Box(modifier = Modifier.fillMaxSize().zIndex(115f)) {
        if (visible) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    )
            )
        }
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.offset {
                IntOffset(
                    x = anchorOffset.x,
                    y = anchorOffset.y + 6.dp.roundToPx(),
                )
            },
            enter = if (reduceMotion) {
                EnterTransition.None
            } else {
                fadeIn(tween(150)) + slideInVertically(emphasizedEnterTween(180)) { -it / 4 }
            },
            exit = if (reduceMotion) {
                ExitTransition.None
            } else {
                fadeOut(tween(120)) + slideOutVertically(tween(130)) { -it / 4 }
            },
        ) {
            val menuContent: @Composable () -> Unit = {
                Column(
                    modifier = Modifier
                        .width(IntrinsicSize.Max)
                        .padding(vertical = 4.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .appActionClickable(onClick = onToggleLivePhoto)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LivePhotoIcon(enabled = !isLivePhotoEnabled)
                        Spacer(modifier = Modifier.width(10.dp))
                        AppText(
                            text = stringResource(
                                if (isLivePhotoEnabled) R.string.w11_turn_off_live_photo
                                else R.string.w11_turn_on_live_photo
                            ),
                            color = Color.White.copy(alpha = 0.96f),
                            fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .height(0.5.dp)
                            .background(Color.White.copy(alpha = 0.12f))
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .appActionClickable(onClick = onReplay)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(
                            imageVector = refreshIcon,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        AppText(
                            text = stringResource(R.string.w11_replay),
                            color = Color.White.copy(alpha = 0.96f),
                            fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                        )
                    }
                }
            }

            if (blurAllowed) {
                val tuning = LocalLiquidGlassRenderConfig.current.tuning
                BottomBarMatchedLiquidDock(
                    backdrop = backdrop,
                    containerColor = Color(0xFF1A1C20).copy(alpha = 0.56f),
                    shape = menuShape,
                    blurEnabled = true,
                    glassEnabled = true,
                    drawShellLens = true,
                    shellLensIntensity = 0.62f,
                    blurRadius = 20.dp,
                    liquidGlassTuning = tuning,
                    modifier = Modifier.border(0.75.dp, Color.White.copy(alpha = 0.18f), menuShape),
                ) {
                    menuContent()
                }
            } else if (glassEnabled) {
                Box(
                    modifier = Modifier
                        .clip(menuShape)
                        .background(Color(0xFF1A1C20).copy(alpha = 0.88f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.16f), menuShape),
                ) {
                    menuContent()
                }
            } else {
                AppSurface(
                    modifier = Modifier.border(0.6.dp, Color.White.copy(alpha = 0.08f), menuShape),
                    shape = menuShape,
                    color = Color(0xFF1C1E22),
                    contentColor = Color.White,
                    tonalElevation = 6.dp,
                ) {
                    menuContent()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImagePreviewActionBottomSheet(
    visible: Boolean,
    hasLivePhoto: Boolean,
    hasMultipleImages: Boolean,
    onDismiss: () -> Unit,
    onViewOriginal: () -> Unit,
    onShare: () -> Unit,
    onCopyLink: () -> Unit,
    onSaveImage: () -> Unit,
    onSaveMotionPhoto: () -> Unit,
    onSaveLiveVideo: () -> Unit,
    onSaveAllImages: () -> Unit,
) {
    val qualityIcon = rememberAppQualityIcon()
    val shareIcon = rememberAppShareIcon()
    val linkIcon = rememberAppLinkIcon()
    val downloadIcon = rememberAppDownloadIcon()
    val photoIcon = rememberAppPhotoIcon()
    val playIcon = rememberAppPlayIcon()
    val collectionIcon = rememberAppCollectionIcon()

    val items = buildList {
        add(ImagePreviewSheetActionItem(stringResource(R.string.w11_view_original), qualityIcon, onViewOriginal))
        add(ImagePreviewSheetActionItem(stringResource(R.string.w11_share), shareIcon, onShare))
        add(ImagePreviewSheetActionItem(stringResource(R.string.w11_copy_link), linkIcon, onCopyLink))
        add(ImagePreviewSheetActionItem(stringResource(R.string.w11_save_image), downloadIcon, onSaveImage))
        if (hasLivePhoto) {
            add(ImagePreviewSheetActionItem(stringResource(R.string.w11_save_motion_photo), photoIcon, onSaveMotionPhoto))
            add(ImagePreviewSheetActionItem(stringResource(R.string.w11_save_live_video_mp4), playIcon, onSaveLiveVideo))
        }
        if (hasMultipleImages) {
            add(ImagePreviewSheetActionItem(stringResource(R.string.w11_save_all_images), collectionIcon, onSaveAllImages))
        }
    }

    AppModalBottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = AppSpacingTokens.Small),
        ) {
            items.forEach { item ->
                ImagePreviewActionSheetRow(
                    label = item.label,
                    icon = item.icon,
                    onClick = item.onClick,
                )
            }
        }
    }
}

@Composable
private fun ImagePreviewActionSheetRow(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = AppChromeSizeTokens.MinimumTouchTarget)
            .appActionClickable(onClick = onClick)
            .padding(horizontal = AppSpacingTokens.Large, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(
            imageVector = icon,
            contentDescription = null,
            tint = AppContentColors.primaryText().copy(alpha = 0.86f),
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        AppText(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = AppContentColors.primaryText(),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ImagePreviewCommentTopBar(
    label: String,
    shareIcon: ImageVector,
    isSharing: Boolean,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onRotate: (() -> Unit)? = null,
    onViewOriginal: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIconButton(
            onClick = onDismiss
        ) {
            AppIcon(
                imageVector = rememberAppClearIcon(),
                contentDescription = stringResource(R.string.w11_close),
                tint = MediaContrastPalette.Foreground,
                modifier = Modifier.size(AppSpacingTokens.ExtraLarge)
            )
        }
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center
        ) {
            AppText(
                text = label,
                color = MediaContrastPalette.Foreground.copy(alpha = if (onViewOriginal != null) 0.9f else 0.38f),
                fontSize = MaterialTheme.typography.labelMedium.fontSize,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier
                    .testTag(IMAGE_PREVIEW_ORIGINAL_CHIP_TAG)
                    .clip(AppShapes.container(ContainerLevel.Floating))
                    .background(MediaContrastPalette.Foreground.copy(alpha = 0.16f))
                    .then(
                        if (onViewOriginal != null) {
                            Modifier.appActionClickable(
                                enabled = enabled,
                                onClick = onViewOriginal
                            )
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = AppSpacingTokens.Large + AppSpacingTokens.Micro, vertical = AppSpacingTokens.Small - AppSpacingTokens.Micro / 2)
            )
        }
        if (onRotate != null) {
            AppIconButton(
                onClick = onRotate,
                enabled = enabled,
            ) {
                AppIcon(
                    imageVector = Icons.Rounded.ScreenRotation,
                    contentDescription = "旋转 90°",
                    tint = MediaContrastPalette.Foreground,
                    modifier = Modifier.size(AppSpacingTokens.ExtraLarge - AppSpacingTokens.Micro / 2),
                )
            }
        }
        AppIconButton(
            onClick = onShare,
            enabled = enabled
        ) {
            if (isSharing) {
                AdaptiveLoadingIndicator(
                    size = AppSpacingTokens.ExtraLarge - AppSpacingTokens.Micro,
                    color = MediaContrastPalette.Foreground,
                    strokeWidth = AppSpacingTokens.Micro
                )
            } else {
                AppIcon(
                    imageVector = shareIcon,
                    contentDescription = stringResource(R.string.w11_share_image),
                    tint = MediaContrastPalette.Foreground,
                    modifier = Modifier.size(AppSpacingTokens.ExtraLarge - AppSpacingTokens.Micro / 2)
                )
            }
        }
    }
}

@Composable
private fun ImagePreviewRotateButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    AppFilledIconButton(
        onClick = onClick,
        enabled = enabled,
        colors = AppIconButtonDefaults.colors(
            containerColor = MediaContrastPalette.Scrim.copy(0.5f),
            contentColor = MediaContrastPalette.Foreground,
            disabledContainerColor = MediaContrastPalette.Scrim.copy(0.32f),
            disabledContentColor = MediaContrastPalette.Foreground.copy(alpha = 0.5f),
        ),
        modifier = modifier,
    ) {
        AppIcon(
            imageVector = Icons.Rounded.ScreenRotation,
            contentDescription = "旋转 90°",
            tint = MediaContrastPalette.Foreground,
        )
    }
}

@Composable
private fun ImagePreviewCommentPanel(
    context: ImagePreviewCommentContext,
    likeIcon: ImageVector,
    likeFilledIcon: ImageVector,
    shareIcon: ImageVector,
    isSharing: Boolean,
    enabled: Boolean,
    onShare: () -> Unit,
    onReply: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    var localLiked by remember(context.replyId, context.liked) { mutableStateOf(context.liked) }
    var localLikeCount by remember(context.replyId, context.likeCount) { mutableIntStateOf(context.likeCount) }
    val displayLikeCount = remember(localLikeCount) {
        com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, localLikeCount.coerceAtLeast(0).toLong())
    }

    Column(
        modifier = modifier.testTag(IMAGE_PREVIEW_COMMENT_PANEL_TAG),
        verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small + AppSpacingTokens.Micro)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PageAwareAsyncImage(
                model = context.avatarUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(AppSpacingTokens.DoubleExtraLarge + AppSpacingTokens.ExtraSmall + AppSpacingTokens.Micro)
                    .clip(CircleShape)
                    .background(MediaContrastPalette.Foreground.copy(alpha = 0.16f))
            )
            Spacer(modifier = Modifier.width(AppSpacingTokens.Small + AppSpacingTokens.Micro))
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = context.authorName,
                    color = MediaContrastPalette.Foreground,
                    fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                if (context.timeText.isNotBlank()) {
                    AppText(
                        text = context.timeText,
                        color = MediaContrastPalette.Foreground.copy(alpha = 0.58f),
                        fontSize = MaterialTheme.typography.labelSmall.fontSize,
                        maxLines = 1
                    )
                }
            }
        }

        if (context.body.isNotBlank()) {
            AppText(
                text = context.body,
                color = MediaContrastPalette.Foreground.copy(alpha = 0.94f),
                fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                lineHeight = MaterialTheme.typography.bodyLarge.lineHeight,
                maxLines = 3,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(AppSpacingTokens.DoubleExtraLarge + AppSpacingTokens.ExtraSmall + AppSpacingTokens.Micro)
                    .clip(AppShapes.container(ContainerLevel.Floating))
                    .background(MediaContrastPalette.Foreground.copy(alpha = 0.12f))
                    .appActionClickable(enabled = context.onReplyClick != null, onClick = onReply)
                    .padding(horizontal = AppSpacingTokens.Medium + AppSpacingTokens.Micro),
                contentAlignment = Alignment.CenterStart
            ) {
                AppText(
                    text = stringResource(R.string.w11_reply_author_fmt, context.authorName),
                    color = MediaContrastPalette.Foreground.copy(alpha = 0.56f),
                    fontSize = MaterialTheme.typography.labelMedium.fontSize,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(AppSpacingTokens.Large))
            ImagePreviewCommentActionButton(
                icon = if (localLiked) likeFilledIcon else likeIcon,
                label = displayLikeCount,
                selected = localLiked,
                enabled = context.onLikeClick != null,
                onClick = {
                    context.onLikeClick?.invoke()
                    if (!localLiked) {
                        localLiked = true
                        localLikeCount += 1
                    } else {
                        localLiked = false
                        localLikeCount = (localLikeCount - 1).coerceAtLeast(0)
                    }
                }
            )
            Spacer(modifier = Modifier.width(AppSpacingTokens.Medium + AppSpacingTokens.Micro))
            ImagePreviewCommentActionButton(
                icon = shareIcon,
                label = stringResource(R.string.w11_forward),
                selected = false,
                enabled = enabled,
                onClick = onShare,
                busy = isSharing
            )
        }
    }
}

@Composable
private fun ImagePreviewCommentActionButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    busy: Boolean = false
) {
    Column(
        modifier = Modifier
            .size(width = AppSpacingTokens.TripleExtraLarge - AppSpacingTokens.Micro, height = AppSpacingTokens.TripleExtraLarge)
            .appActionClickable(enabled = enabled && !busy, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (busy) {
            AdaptiveLoadingIndicator(
                size = AppSpacingTokens.ExtraLarge - AppSpacingTokens.Micro,
                color = MediaContrastPalette.Foreground,
                strokeWidth = AppSpacingTokens.Micro
            )
        } else {
            AppIcon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) AppContentColors.accent() else MediaContrastPalette.Foreground,
                modifier = Modifier.size(AppSpacingTokens.ExtraLarge)
            )
        }
        AppText(
            text = label,
            color = MediaContrastPalette.Foreground.copy(alpha = if (enabled) 0.88f else 0.38f),
            fontSize = MaterialTheme.typography.labelSmall.fontSize,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
    }
}

/**
 *  规范化图片 URL
 * 1. 修复协议头（http -> https, // -> https://）
 * 2. 移除分辨率限制参数（@...）以获取原图
 */
internal fun normalizeImageUrl(rawSrc: String): String {
    val trimmed = rawSrc.trim()
    if (trimmed.startsWith("file://") || trimmed.startsWith("content://")) return trimmed
    val result = when {
        trimmed.startsWith("https://") -> trimmed
        trimmed.startsWith("http://") -> trimmed.replace("http://", "https://")
        trimmed.startsWith("//") -> "https:$trimmed"
        trimmed.isNotEmpty() -> "https://$trimmed"
        else -> ""
    }

    return com.android.purebilibili.core.util.BiliImageQualityPolicy.resolveOriginalUrl(result)
}

/** Stable cache identity shared by a source thumbnail and its preview placeholder. */
internal fun resolveImagePreviewPlaceholderCacheKey(rawSrc: String): String? {
    val trimmed = rawSrc.trim()
    if (trimmed.startsWith("file://") || trimmed.startsWith("content://")) return trimmed
    val normalized = when {
        trimmed.startsWith("https://") -> trimmed
        trimmed.startsWith("http://") -> trimmed.replace("http://", "https://")
        trimmed.startsWith("//") -> "https:$trimmed"
        trimmed.isNotEmpty() -> "https://$trimmed"
        else -> ""
    }
    return normalized.takeIf { it.isNotEmpty() }
}

internal fun resolveImageShareMimeType(imageUrl: String): String {
    val normalizedUrl = normalizeImageUrl(imageUrl).substringBefore('?').substringBefore('#').lowercase()
    return when {
        normalizedUrl.endsWith(".gif") -> "image/gif"
        normalizedUrl.endsWith(".webp") -> "image/webp"
        normalizedUrl.endsWith(".png") -> "image/png"
        else -> "image/jpeg"
    }
}


/**
 *  分享图片 - 下载原始图片到应用缓存，再通过 FileProvider 交给系统分享面板
 */
suspend fun shareImageFromPreview(context: Context, imageUrl: String, publicContent: Boolean = false): Boolean {
    val normalizedUrl = normalizeImageUrl(imageUrl)
    if (normalizedUrl.isEmpty()) return false
    val prepared = try {
        createImagePreviewShareFile(context, normalizedUrl, publicContent)
    } catch (error: kotlinx.coroutines.CancellationException) {
        throw error
    } catch (error: Exception) {
        Log.e("ImagePreview", "Error preparing original image share", error)
        null
    } ?: return false
    val (sharedFile, mimeType) = prepared

    return withContext(Dispatchers.Main.immediate) {
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                sharedFile
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newUri(context.contentResolver, "BiliPai image", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val shareImgTitle = context.getString(R.string.w11_share_image)
            val chooser = Intent.createChooser(sendIntent, shareImgTitle).apply {
                putExtra(Intent.EXTRA_TITLE, shareImgTitle)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            Log.e("ImagePreview", "Error sharing image", e)
            false
        }
    }
}

/** 分享文件与保存原图共用原始字节来源，MIME 和后缀依据文件内容识别。 */
private suspend fun createImagePreviewShareFile(
    context: Context,
    imageUrl: String,
    publicContent: Boolean,
): Pair<File, String> = withOriginalImageFile(context, imageUrl, publicContent) { original ->
    val mimeType = originalImageMimeType(original)
    val cacheDir = File(context.cacheDir, "shared_images").apply { mkdirs() }
    cleanupImagePreviewShareCache(cacheDir)
    val outputFile = File.createTempFile("BiliPai_", ".${originalImageExtension(mimeType)}", cacheDir)
    try {
        original.inputStream().use { source ->
            outputFile.outputStream().use { target -> source.copyTo(target, 64 * 1024) }
        }
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        outputFile to mimeType
    } catch (error: Throwable) {
        outputFile.delete()
        throw error
    }
}

private fun cleanupImagePreviewShareCache(cacheDir: File) {
    val expireBefore = System.currentTimeMillis() - IMAGE_PREVIEW_SHARE_CACHE_MAX_AGE_MS
    cacheDir.listFiles()?.forEach { file ->
        if (file.lastModified() < expireBefore) {
            file.delete()
        }
    }
}

/** 保存原始图片文件，保留长图分辨率、动图帧和编码格式。 */
suspend fun saveImageToGallery(context: android.content.Context, imageUrl: String, publicContent: Boolean = false): Boolean {
    return try {
        withOriginalImageFile(context, imageUrl, publicContent) { file ->
            val mimeType = originalImageMimeType(file)
            val extension = originalImageExtension(mimeType)
            val fileName = "BiliPai_${System.currentTimeMillis()}.$extension"
            if (file.inputStream().use { input ->
                    saveStreamToCustomImageSaveDirectory(context, input, fileName, mimeType)
                }) return@withOriginalImageFile true

            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, resolveDefaultImageMediaStoreRelativePath())
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withOriginalImageFile false
            var saved = false
            try {
                val output = resolver.openOutputStream(uri) ?: return@withOriginalImageFile false
                output.use { sink -> file.inputStream().use { it.copyTo(sink, 64 * 1024) } }
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    check(resolver.update(uri, values, null, null) > 0)
                }
                saved = true
                true
            } finally {
                if (!saved) resolver.delete(uri, null, null)
            }
        }
    } catch (error: kotlinx.coroutines.CancellationException) {
        throw error
    } catch (error: Exception) {
        Log.e("ImagePreview", "Error saving original image", error)
        false
    }
}

/**
 * 健壮解析当前页对应的实况视频 URL（对齐 PiliPlus 数据结构，兼容 http/https/相对路径及 scheme 差异）
 */
internal fun resolveLivePhotoVideoUrl(
    rawUrl: String,
    pageIndex: Int,
    livePhotoVideos: Map<String, String>
): String? {
    if (livePhotoVideos.isEmpty()) return null
    if (rawUrl.isNotBlank()) {
        // 1. 直接命中
        livePhotoVideos[rawUrl]?.let { return it }
        // 2. 归一化图片 URL 命中
        val normalized = normalizeImageUrl(rawUrl)
        livePhotoVideos[normalized]?.let { return it }
        // 3. 归一化实况视频 URL 命中
        normalizeLivePhotoVideoUrl(rawUrl)?.let { livePhotoVideos[it] }?.let { return it }
        // 4. 去除协议头匹配路径（兼容 http:// 与 https:// 混用场景）
        val stripped = rawUrl.removePrefix("https:").removePrefix("http:").substringBefore("@").substringBefore("?")
        for ((key, value) in livePhotoVideos) {
            val keyStripped = key.removePrefix("https:").removePrefix("http:").substringBefore("@").substringBefore("?")
            if (keyStripped.isNotEmpty() && (keyStripped == stripped || stripped.endsWith(keyStripped) || keyStripped.endsWith(stripped))) {
                return value
            }
        }
    }
    return null
}

private const val BROWSER_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

/**
 * 合成并保存符合 Google / Android 相册规范的 Motion Photo（实况动态照片 JPEG）
 * 包含 XMP 目录元数据与末尾追加的 MP4 视频流，在小米/华为/OPPO/vivo/三星/Google相册中均可直接作为实况照片互动（长按播放、可随时暂停打断）。
 */
suspend fun saveMotionPhotoToGallery(
    context: android.content.Context,
    imageUrl: String,
    videoUrl: String
): Boolean {
    return withContext(Dispatchers.IO) {
        try {
            // 1. 下载实况视频 MP4 数据——直接落盘临时文件，避免把上百 MB 视频整体读进 Java 堆
            val videoConn = java.net.URL(videoUrl).openConnection() as java.net.HttpURLConnection
            videoConn.setRequestProperty("Referer", "https://www.bilibili.com/")
            videoConn.setRequestProperty("User-Agent", BROWSER_USER_AGENT)
            videoConn.connect()
            if (videoConn.responseCode !in 200..299) {
                Log.e("ImagePreview", "Failed to download live video: ${videoConn.responseCode}")
                return@withContext false
            }
            val tempVideoFile = File.createTempFile("motion_photo_video_", ".mp4", context.cacheDir)
            var videoSize = 0L
            try {
                videoConn.inputStream.use { input ->
                    tempVideoFile.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
                }
                videoSize = tempVideoFile.length()
                if (videoSize <= 0L) {
                    tempVideoFile.delete()
                    Log.e("ImagePreview", "Live video download produced an empty file")
                    return@withContext false
                }
            } catch (e: Exception) {
                tempVideoFile.delete()
                throw e
            } finally {
                videoConn.disconnect()
            }

            // 2. 下载并转码静态图片为标准 JPEG
            val imageConn = java.net.URL(normalizeImageUrl(imageUrl)).openConnection() as java.net.HttpURLConnection
            imageConn.setRequestProperty("Referer", "https://www.bilibili.com/")
            imageConn.setRequestProperty("User-Agent", BROWSER_USER_AGENT)
            imageConn.connect()
            if (imageConn.responseCode !in 200..299) {
                imageConn.disconnect()
                tempVideoFile.delete()
                Log.e("ImagePreview", "Failed to download image: ${imageConn.responseCode}")
                return@withContext false
            }
            val bitmap = imageConn.inputStream.use { android.graphics.BitmapFactory.decodeStream(it) }
            imageConn.disconnect()
            if (bitmap == null) {
                tempVideoFile.delete()
                return@withContext false
            }

            val rawJpegStream = java.io.ByteArrayOutputStream()
            bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, rawJpegStream)
            val rawJpegBytes = rawJpegStream.toByteArray()

            // 3. 通过 tempFile 和 ExifInterface 注入标准 EXIF APP1（确保系统相册优先识别为标准相机实况照片）
            var jpegWithExif = rawJpegBytes
            try {
                val tempFile = File.createTempFile("motion_photo_temp_", ".jpg", context.cacheDir)
                try {
                    tempFile.outputStream().use { it.write(rawJpegBytes) }
                    val exif = android.media.ExifInterface(tempFile.absolutePath)
                    exif.setAttribute(android.media.ExifInterface.TAG_MAKE, Build.MANUFACTURER)
                    exif.setAttribute(android.media.ExifInterface.TAG_MODEL, Build.MODEL)
                    val now = java.text.SimpleDateFormat("yyyy:MM:dd HH:mm:ss", java.util.Locale.US).format(java.util.Date())
                    exif.setAttribute(android.media.ExifInterface.TAG_DATETIME, now)
                    exif.setAttribute(android.media.ExifInterface.TAG_DATETIME_ORIGINAL, now)
                    exif.saveAttributes()
                    jpegWithExif = tempFile.readBytes()
                } finally {
                    tempFile.delete()
                }
            } catch (e: Exception) {
                Log.w("ImagePreview", "Failed to write EXIF attributes, fallback to raw JPEG", e)
            }

            // 4. 构建 Google / Android 官方 Motion Photo 1.0 标准 XMP 元数据（兼容 MicroVideo、小米 MiCamera 与新版 Container 规范）
            // videoSize 已在下载落盘时确定（XMP 的 MicroVideoOffset / Container Length 用）
            val xmpString = """
<x:xmpmeta xmlns:x="adobe:ns:meta/" x:xmptk="Adobe XMP Core 5.1.0-jc003">
  <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
    <rdf:Description rdf:about=""
        xmlns:Camera="http://ns.google.com/photos/1.0/camera/"
        xmlns:GCamera="http://ns.google.com/photos/1.0/camera/"
        xmlns:MiCamera="http://ns.xiaomi.com/photos/1.0/camera/"
        xmlns:Container="http://ns.google.com/photos/1.0/container/"
        xmlns:Item="http://ns.google.com/photos/1.0/container/item/"
        Camera:MotionPhoto="1"
        Camera:MotionPhotoVersion="1"
        Camera:MotionPhotoPresentationTimestampUs="0"
        GCamera:MotionPhoto="1"
        GCamera:MotionPhotoVersion="1"
        GCamera:MotionPhotoPresentationTimestampUs="0"
        GCamera:MicroVideo="1"
        GCamera:MicroVideoVersion="1"
        GCamera:MicroVideoOffset="$videoSize"
        GCamera:MicroVideoPresentationTimestampUs="0"
        MiCamera:MotionPhoto="1"
        MiCamera:MotionPhotoVersion="1"
        MiCamera:MotionPhotoPresentationTimestampUs="0">
      <Camera:MotionPhoto>1</Camera:MotionPhoto>
      <Camera:MotionPhotoVersion>1</Camera:MotionPhotoVersion>
      <Camera:MotionPhotoPresentationTimestampUs>0</Camera:MotionPhotoPresentationTimestampUs>
      <GCamera:MotionPhoto>1</GCamera:MotionPhoto>
      <GCamera:MotionPhotoVersion>1</GCamera:MotionPhotoVersion>
      <GCamera:MotionPhotoPresentationTimestampUs>0</GCamera:MotionPhotoPresentationTimestampUs>
      <GCamera:MicroVideo>1</GCamera:MicroVideo>
      <GCamera:MicroVideoVersion>1</GCamera:MicroVideoVersion>
      <GCamera:MicroVideoOffset>$videoSize</GCamera:MicroVideoOffset>
      <GCamera:MicroVideoPresentationTimestampUs>0</GCamera:MicroVideoPresentationTimestampUs>
      <MiCamera:MotionPhoto>1</MiCamera:MotionPhoto>
      <MiCamera:MotionPhotoVersion>1</MiCamera:MotionPhotoVersion>
      <MiCamera:MotionPhotoPresentationTimestampUs>0</MiCamera:MotionPhotoPresentationTimestampUs>
      <Container:Directory>
        <rdf:Seq>
          <rdf:li rdf:parseType="Resource">
            <Container:Item
                Item:Mime="image/jpeg"
                Item:Semantic="Primary"
                Item:Length="0"
                Item:Padding="0"/>
          </rdf:li>
          <rdf:li rdf:parseType="Resource">
            <Container:Item
                Item:Mime="video/mp4"
                Item:Semantic="MotionPhoto"
                Item:Length="$videoSize"
                Item:Padding="0"/>
          </rdf:li>
        </rdf:Seq>
      </Container:Directory>
    </rdf:Description>
  </rdf:RDF>
</x:xmpmeta>
""".trimIndent()

            // 5. 打包 JPEG APP1 XMP 数据段
            val xmpNamespace = "http://ns.adobe.com/xap/1.0/\u0000".toByteArray(Charsets.UTF_8)
            val xmpPayload = xmpString.toByteArray(Charsets.UTF_8)
            val app1PayloadLen = xmpNamespace.size + xmpPayload.size
            val app1Len = app1PayloadLen + 2
            val app1Segment = java.io.ByteArrayOutputStream().apply {
                write(0xFF)
                write(0xE1)
                write((app1Len shr 8) and 0xFF)
                write(app1Len and 0xFF)
                write(xmpNamespace)
                write(xmpPayload)
            }.toByteArray()

            // 6. 确定 XMP 插入位置：紧跟在 EXIF APP1 之后，确保 EXIF 永远位于第一个 APP1
            var insertPos = 2
            var offset = 2
            while (offset + 4 < jpegWithExif.size) {
                if ((jpegWithExif[offset].toInt() and 0xFF) != 0xFF) break
                val marker = jpegWithExif[offset + 1].toInt() and 0xFF
                if (marker == 0xDA || marker == 0xD9) break // SOS or EOI
                val segLen = ((jpegWithExif[offset + 2].toInt() and 0xFF) shl 8) or (jpegWithExif[offset + 3].toInt() and 0xFF)
                if (marker == 0xE1 && offset + 8 <= jpegWithExif.size) {
                    val isExif = jpegWithExif[offset + 4] == 'E'.code.toByte() &&
                                 jpegWithExif[offset + 5] == 'x'.code.toByte() &&
                                 jpegWithExif[offset + 6] == 'i'.code.toByte() &&
                                 jpegWithExif[offset + 7] == 'f'.code.toByte()
                    if (isExif) {
                        insertPos = offset + 2 + segLen
                        break
                    }
                }
                offset += 2 + segLen
            }

            // 7. 组装 Motion Photo：JPEG头部 + APP1 XMP + JPEG剩余数据与EOI；
            //    MP4 视频数据不再进堆，写输出时从临时文件流式追加。
            val jpegSegmentBytes = java.io.ByteArrayOutputStream(jpegWithExif.size + app1Segment.size).apply {
                write(jpegWithExif, 0, insertPos)
                write(app1Segment)
                write(jpegWithExif, insertPos, jpegWithExif.size - insertPos)
            }.toByteArray()

            // 8. 保存到相册
            val fileName = "BiliPai_Live_${System.currentTimeMillis()}.jpg"

            // 8.1 优先检查是否配置了自定义 SAF 保存目录（JPEG 段 + 视频流顺序拼接，不进堆）
            val motionPhotoCombinedStream = java.io.SequenceInputStream(
                java.util.Collections.enumeration(
                    listOf(
                        jpegSegmentBytes.inputStream(),
                        tempVideoFile.inputStream()
                    )
                )
            )
            val savedToCustomDirectory = motionPhotoCombinedStream.use { input ->
                saveStreamToCustomImageSaveDirectory(context, input, fileName, "image/jpeg")
            }
            if (savedToCustomDirectory) {
                tempVideoFile.delete()
                Log.d("ImagePreview", "Motion photo saved to custom directory: $fileName")
                return@withContext true
            }

            // 8.2 插入 MediaStore（针对小米 MIUI/HyperOS 及各厂商系统相册优化）
            // 注意：绝不能在 ContentValues 中放入 "is_motion_photo"，因为该列在系统 MediaProvider 中为只读索引列，
            // 传入会导致小米/MIUI等设备直接抛出 IllegalArgumentException: Invalid column 导致保存失败！
            // 此外，小米设备禁止第三方应用向 "DCIM/Camera" 写入文件（报错权限拒绝），需优先使用 "DCIM/BiliPai" 或 "Pictures/BiliPai"。
            var insertedUri: Uri? = null
            var savedRelativePath: String? = null

            val targetPaths = listOf(
                "DCIM/BiliPai",
                resolveDefaultImageMediaStoreRelativePath(),
                "DCIM",
                "Pictures"
            )

            for (relPath in targetPaths) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, relPath)
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
                try {
                    val uri = context.contentResolver.insert(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        values
                    )
                    if (uri != null) {
                        insertedUri = uri
                        savedRelativePath = relPath
                        break
                    }
                } catch (e: Exception) {
                    Log.w("ImagePreview", "Failed to insert MediaStore into $relPath: ${e.message}")
                }
            }

            // 如果指定相对路径均失败，尝试不指定 RELATIVE_PATH
            if (insertedUri == null) {
                val fallbackValues = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
                insertedUri = try {
                    context.contentResolver.insert(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        fallbackValues
                    )
                } catch (e: Exception) {
                    Log.e("ImagePreview", "Fallback insert MediaStore failed", e)
                    null
                }
            }

            val uri = insertedUri ?: run {
                tempVideoFile.delete()
                return@withContext false
            }

            val writeSuccess = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                    outputStream.write(jpegSegmentBytes)
                    tempVideoFile.inputStream().use { videoInput ->
                        videoInput.copyTo(outputStream, 64 * 1024)
                    }
                    outputStream.flush()
                }
                true
            }.getOrDefault(false)

            if (!writeSuccess) {
                tempVideoFile.delete()
                try { context.contentResolver.delete(uri, null, null) } catch (_: Exception) {}
                return@withContext false
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val finishValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                try {
                    context.contentResolver.update(uri, finishValues, null, null)
                } catch (e: Exception) {
                    Log.w("ImagePreview", "Failed to clear IS_PENDING", e)
                }
            }

            // 9. 通知系统 MediaScanner 立即建立实况照片索引并触发实况解析
            try {
                val projection = arrayOf(MediaStore.Images.Media.DATA)
                var filePath = context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(MediaStore.Images.Media.DATA)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
                if (filePath.isNullOrBlank() && savedRelativePath != null) {
                    val root = android.os.Environment.getExternalStorageDirectory()
                    filePath = File(root, "$savedRelativePath/$fileName").absolutePath
                }
                if (!filePath.isNullOrBlank()) {
                    android.media.MediaScannerConnection.scanFile(
                        context,
                        arrayOf(filePath),
                        arrayOf("image/jpeg")
                    ) { path, scannedUri ->
                        Log.d("ImagePreview", "MediaScanner indexed: $path -> $scannedUri")
                    }
                }
            } catch (e: Exception) {
                Log.w("ImagePreview", "MediaScanner scanFile failed", e)
            }

            tempVideoFile.delete()
            Log.d("ImagePreview", "Motion photo saved successfully: $fileName, size: ${jpegSegmentBytes.size + videoSize}")
            true
        } catch (e: Exception) {
            Log.e("ImagePreview", "Error saving motion photo", e)
            false
        }
    }
}

/**
 * 保存实况视频文件到本地相册（对齐 PiliPlus downloadLivePhoto）
 */
suspend fun saveLivePhotoVideoToGallery(context: android.content.Context, videoUrl: String): Boolean {
    return withContext(Dispatchers.IO) {
        try {
            val url = java.net.URL(videoUrl)
            val connection = url.openConnection() as java.net.HttpURLConnection
            connection.setRequestProperty("Referer", "https://www.bilibili.com/")
            connection.setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
            )
            connection.connect()

            if (connection.responseCode !in 200..299) {
                Log.e("ImagePreview", "Failed to download live video: ${connection.responseCode}")
                return@withContext false
            }

            val fileName = "BiliPai_Live_${System.currentTimeMillis()}.mp4"
            val mimeType = "video/mp4"

            val contentValues = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/BiliPai")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }

            val uri = context.contentResolver.insert(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                contentValues
            ) ?: run {
                connection.inputStream.close()
                connection.disconnect()
                return@withContext false
            }

            // 视频直接从下载流写入 MediaStore，避免把整段 MP4 读进 Java 堆。
            connection.inputStream.use { input ->
                context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                    input.copyTo(outputStream, 64 * 1024)
                }
            }
            connection.disconnect()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.Video.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, contentValues, null, null)
            }

            Log.d("ImagePreview", "Live photo video saved successfully: $fileName")
            true
        } catch (e: Exception) {
            Log.e("ImagePreview", "Error saving live photo video", e)
            false
        }
    }
}

@Composable
internal fun LivePhotoIcon(
    enabled: Boolean,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
) {
    androidx.compose.foundation.Canvas(modifier = modifier.size(16.dp)) {
        val unit = size.minDimension / 16f
        val ringStroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.1f * unit)
        drawCircle(
            color = tint,
            radius = 4.8f * unit,
            style = ringStroke,
        )
        drawCircle(
            color = tint,
            radius = 2.15f * unit,
            style = ringStroke,
        )

        val dotCount = 16
        val dotOrbit = 7f * unit
        repeat(dotCount) { index ->
            val angle = index * (2 * PI / dotCount)
            drawCircle(
                color = tint,
                radius = 0.55f * unit,
                center = center + Offset(cos(angle).toFloat() * dotOrbit, sin(angle).toFloat() * dotOrbit),
            )
        }

        if (!enabled) {
            val slashOffset = Offset(5.6f * unit, -5.6f * unit)
            drawLine(
                color = tint,
                start = center - slashOffset,
                end = center + slashOffset,
                strokeWidth = 1.25f * unit,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
            )
        }
    }
}
