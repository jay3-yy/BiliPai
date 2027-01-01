package com.android.purebilibili.feature.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.R
import com.android.purebilibili.core.theme.ThemeSwitchTransitionStyle
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.appSectionLabelTextStyle
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import com.android.purebilibili.core.ui.rememberDecorativeAnimationGate
import com.android.purebilibili.navigation3.predictiveback.BiliPaiPredictiveBackAnimationStyle
import com.android.purebilibili.navigation3.predictiveback.BiliPaiPredictiveBackExitDirection
import com.android.purebilibili.navigation3.predictiveback.resolvePageTransitionPreset
import kotlinx.coroutines.delay
import kotlin.math.hypot

@Immutable
internal data class PageTransitionPreviewTransform(
    val topTranslationXFraction: Float = 0f,
    val topTranslationYFraction: Float = 0f,
    val topScale: Float = 1f,
    val topAlpha: Float = 1f,
    val circularRevealFraction: Float? = null,
    val bottomTranslationXFraction: Float = 0f,
    val bottomScale: Float = 1f,
    val bottomDimAlpha: Float = 0f,
)

/**
 * 将页面返回转场风格与退出进度 [0f..1f] 映射为示意动画变换参数。
 */
internal fun resolvePageTransitionPreviewTransform(
    style: BiliPaiPredictiveBackAnimationStyle,
    exitDirection: BiliPaiPredictiveBackExitDirection,
    progress: Float,
): PageTransitionPreviewTransform {
    val p = progress.coerceIn(0f, 1f)
    val dirSign = when (exitDirection) {
        BiliPaiPredictiveBackExitDirection.ALWAYS_LEFT -> -1f
        BiliPaiPredictiveBackExitDirection.ALWAYS_RIGHT,
        BiliPaiPredictiveBackExitDirection.FOLLOW_GESTURE -> 1f
    }
    return when (style) {
        BiliPaiPredictiveBackAnimationStyle.NO_TRANSITION -> PageTransitionPreviewTransform(
            topAlpha = if (p < 0.5f) 1f else 0f,
        )
        BiliPaiPredictiveBackAnimationStyle.FADE,
        BiliPaiPredictiveBackAnimationStyle.FADE_IN,
        BiliPaiPredictiveBackAnimationStyle.RIGHT_TO_LEFT,
        BiliPaiPredictiveBackAnimationStyle.LEFT_TO_RIGHT,
        BiliPaiPredictiveBackAnimationStyle.UP_TO_DOWN,
        BiliPaiPredictiveBackAnimationStyle.DOWN_TO_UP,
        BiliPaiPredictiveBackAnimationStyle.RIGHT_TO_LEFT_FADE,
        BiliPaiPredictiveBackAnimationStyle.LEFT_TO_RIGHT_FADE,
        BiliPaiPredictiveBackAnimationStyle.ZOOM -> {
            val preset = resolvePageTransitionPreset(style)
            PageTransitionPreviewTransform(
                topTranslationXFraction = preset.originX * p,
                // 将页面的短距离淡出位移按示意卡片高度缩小。
                topTranslationYFraction = (preset.originY + if (preset.offsetDp != 0f) 0.08f else 0f) * p,
                topScale = 1f - (1f - preset.minimumScale) * p,
                topAlpha = if (preset.fades) 1f - p else 1f,
                bottomTranslationXFraction = if (preset.coveredPageMovement) -preset.originX * (1f - p) else 0f,
            )
        }
        BiliPaiPredictiveBackAnimationStyle.SCALE -> PageTransitionPreviewTransform(
            topTranslationXFraction = dirSign * 0.22f * p,
            topScale = 1f - 0.16f * p,
            topAlpha = 1f - 0.85f * p,
            bottomScale = 0.94f + 0.06f * p,
            bottomDimAlpha = 0.18f * (1f - p),
        )
        BiliPaiPredictiveBackAnimationStyle.SIZE -> PageTransitionPreviewTransform()
        BiliPaiPredictiveBackAnimationStyle.CIRCULAR_REVEAL -> PageTransitionPreviewTransform(
            circularRevealFraction = (1f - p).coerceAtLeast(0f),
            bottomDimAlpha = 0.14f * (1f - p),
        )
        BiliPaiPredictiveBackAnimationStyle.SHARED_AXIS -> PageTransitionPreviewTransform(
            topTranslationXFraction = 0.45f * p,
            topAlpha = 1f - p,
            bottomTranslationXFraction = -0.18f * (1f - p),
            bottomDimAlpha = 0.12f * (1f - p),
        )
        BiliPaiPredictiveBackAnimationStyle.IOS -> PageTransitionPreviewTransform(
            topTranslationXFraction = p,
            bottomTranslationXFraction = -0.25f * (1f - p),
            bottomDimAlpha = 0.16f * (1f - p),
        )
        BiliPaiPredictiveBackAnimationStyle.AOSP -> PageTransitionPreviewTransform(
            topTranslationXFraction = 0.35f * p,
            topScale = 1f - 0.10f * p,
            topAlpha = 1f - 0.75f * p,
            bottomScale = 0.96f + 0.04f * p,
            bottomDimAlpha = 0.15f * (1f - p),
        )
        BiliPaiPredictiveBackAnimationStyle.NONE,
        BiliPaiPredictiveBackAnimationStyle.MIUIX,
        BiliPaiPredictiveBackAnimationStyle.CLASSIC -> PageTransitionPreviewTransform(
            topTranslationXFraction = p,
            bottomTranslationXFraction = -0.20f * (1f - p),
            bottomScale = 0.95f + 0.05f * p,
            bottomDimAlpha = 0.22f * (1f - p),
        )
    }
}

/**
 * 页面返回转场实时示意动画卡：循环演示当前详情页 B 退出露出下层列表页 A。
 */
@Composable
internal fun PageTransitionLivePreview(
    style: BiliPaiPredictiveBackAnimationStyle,
    exitDirection: BiliPaiPredictiveBackExitDirection,
    blurEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val gate = rememberDecorativeAnimationGate()
    val progress = remember { Animatable(0.45f) }
    var replayNonce by remember { mutableIntStateOf(0) }
    val isInstant = style == BiliPaiPredictiveBackAnimationStyle.NO_TRANSITION
    val frame = remember(style, exitDirection, progress) {
        derivedStateOf { resolvePageTransitionPreviewTransform(style, exitDirection, progress.value) }
    }

    LaunchedEffect(gate.active, style, exitDirection, replayNonce) {
        if (!gate.active) {
            progress.snapTo(if (isInstant) 0f else 0.45f)
            return@LaunchedEffect
        }
        while (true) {
            progress.snapTo(0f)
            delay(420)
            if (isInstant) {
                progress.snapTo(1f)
            } else {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 820, easing = AppMotionEasing.M1Standard),
                )
            }
            delay(680)
        }
    }

    val accent = AppContentColors.accent()
    val containerColor = AppSurfaceTokens.groupedListContainer()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(gate.modifier)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp)
            .clip(AppShapes.container(ContainerLevel.Field))
            .background(containerColor)
            .clickable(role = Role.Button) { replayNonce += 1 }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 56.dp, height = 78.dp)
                .clip(AppShapes.container(ContainerLevel.Tag))
                .background(Color(0xFF1A1D26))
                .border(
                    width = 0.75.dp,
                    color = Color.White.copy(alpha = 0.14f),
                    shape = AppShapes.container(ContainerLevel.Tag),
                )
                .clipToBounds()
                .clearAndSetSemantics {},
        ) {
            // 下层页面 A
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val t = frame.value
                        translationX = size.width * t.bottomTranslationXFraction
                        scaleX = t.bottomScale
                        scaleY = t.bottomScale
                    }
                    .background(Color(0xFF232836))
                    .padding(6.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.6f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.45f)),
                    )
                    repeat(3) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(14.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.White.copy(alpha = if (blurEnabled) 0.12f else 0.18f)),
                        )
                    }
                }
            }

            // 底层过渡遮罩（开启底层模糊时更柔和）
            Canvas(modifier = Modifier.fillMaxSize()) {
                val t = frame.value
                val alpha = if (blurEnabled) t.bottomDimAlpha * 1.4f else t.bottomDimAlpha
                if (alpha > 0.005f) {
                    drawRect(color = Color.Black.copy(alpha = alpha.coerceIn(0f, 0.45f)))
                }
            }

            // 上层页面 B
            if (style == BiliPaiPredictiveBackAnimationStyle.CIRCULAR_REVEAL) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val t = frame.value
                    val radiusFraction = t.circularRevealFraction ?: 1f
                    if (radiusFraction > 0.01f) {
                        val maxR = hypot(size.width, size.height) * 0.6f
                        val clipCircle = Path().apply {
                            addOval(
                                androidx.compose.ui.geometry.Rect(
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    radius = maxR * radiusFraction,
                                ),
                            )
                        }
                        clipPath(clipCircle) {
                            drawRect(color = accent)
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.85f),
                                topLeft = Offset(7.dp.toPx(), 10.dp.toPx()),
                                size = androidx.compose.ui.geometry.Size(size.width - 14.dp.toPx(), 16.dp.toPx()),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (style == BiliPaiPredictiveBackAnimationStyle.SIZE) {
                                Modifier.drawWithContent {
                                    val inset = size.height * progress.value / 2f
                                    clipRect(top = inset, bottom = size.height - inset) {
                                        this@drawWithContent.drawContent()
                                    }
                                }
                            } else Modifier
                        )
                        .graphicsLayer {
                            val t = frame.value
                            translationX = size.width * t.topTranslationXFraction
                            translationY = size.height * t.topTranslationYFraction
                            scaleX = t.topScale
                            scaleY = t.topScale
                            alpha = t.topAlpha
                        }
                        .clip(AppShapes.container(ContainerLevel.Tag))
                        .background(accent)
                        .padding(6.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(20.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.White.copy(alpha = 0.88f)),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.75f)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.65f)),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.45f)),
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppText(
                    text = stringResource(R.string.animation_page_transition_preview_title),
                    style = appSectionLabelTextStyle(),
                    fontWeight = FontWeight.SemiBold,
                    color = AppContentColors.primaryText(),
                    modifier = Modifier.weight(1f),
                )
                AppIcon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = stringResource(R.string.animation_preview_replay),
                    tint = AppContentColors.secondaryText(),
                    modifier = Modifier.size(16.dp),
                )
            }
            AppText(
                text = stringResource(R.string.animation_page_transition_preview_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
        }
    }
}

internal enum class HeaderCollapsePreviewPhase {
    AT_TOP,
    SCROLLING_DOWN,
    REVERSE_SCROLL_UP,
}

@Immutable
internal data class HeaderCollapsePreviewFrame(
    val searchVisibleFraction: Float,
    val tabsVisibleFraction: Float,
)

/**
 * 推导顶栏折叠实时演示在三个滚动阶段（顶部 / 向下浏览 / 反向上滑）下，
 * 搜索框与分类标签栏的可见比例 [0f..1f]。
 */
internal fun resolveHeaderCollapsePreviewFrame(
    phase: HeaderCollapsePreviewPhase,
    collapseSearch: Boolean,
    collapseTabs: Boolean,
    restoreOnReverseScroll: Boolean,
): HeaderCollapsePreviewFrame = when (phase) {
    HeaderCollapsePreviewPhase.AT_TOP -> HeaderCollapsePreviewFrame(
        searchVisibleFraction = 1f,
        tabsVisibleFraction = 1f,
    )
    HeaderCollapsePreviewPhase.SCROLLING_DOWN -> HeaderCollapsePreviewFrame(
        searchVisibleFraction = if (collapseSearch) 0f else 1f,
        tabsVisibleFraction = if (collapseTabs) 0f else 1f,
    )
    HeaderCollapsePreviewPhase.REVERSE_SCROLL_UP -> HeaderCollapsePreviewFrame(
        searchVisibleFraction = if (!collapseSearch || restoreOnReverseScroll) 1f else 0f,
        tabsVisibleFraction = if (!collapseTabs || restoreOnReverseScroll) 1f else 0f,
    )
}

/**
 * 顶栏随滚动折叠实时示意动画：循环展示「顶部 → 下滑浏览 → 反向上滑 → 回到顶部」。
 */
@Composable
internal fun HeaderCollapseLivePreview(
    collapseSearch: Boolean,
    collapseTabs: Boolean,
    restoreOnReverseScroll: Boolean,
    showTabsRow: Boolean,
    searchFirst: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val gate = rememberDecorativeAnimationGate()
    val hasCollapse = collapseSearch || (showTabsRow && collapseTabs)
    var phase by remember { mutableStateOf(HeaderCollapsePreviewPhase.SCROLLING_DOWN) }
    val searchVis = remember { Animatable(1f) }
    val tabsVis = remember { Animatable(1f) }
    val listOffset = remember { Animatable(0f) }

    LaunchedEffect(gate.active, collapseSearch, collapseTabs, restoreOnReverseScroll, showTabsRow) {
        if (!gate.active || !hasCollapse) {
            phase = HeaderCollapsePreviewPhase.SCROLLING_DOWN
            val staticFrame = resolveHeaderCollapsePreviewFrame(
                phase = HeaderCollapsePreviewPhase.SCROLLING_DOWN,
                collapseSearch = collapseSearch,
                collapseTabs = showTabsRow && collapseTabs,
                restoreOnReverseScroll = restoreOnReverseScroll,
            )
            searchVis.snapTo(staticFrame.searchVisibleFraction)
            tabsVis.snapTo(staticFrame.tabsVisibleFraction)
            listOffset.snapTo(if (hasCollapse) 0.55f else 0f)
            return@LaunchedEffect
        }
        val spec = tween<Float>(durationMillis = 560, easing = AppMotionEasing.M1Standard)
        while (true) {
            // 1. 位于顶部
            phase = HeaderCollapsePreviewPhase.AT_TOP
            searchVis.animateTo(1f, spec)
            tabsVis.animateTo(1f, spec)
            listOffset.animateTo(0f, spec)
            delay(550)

            // 2. 向下浏览列表
            phase = HeaderCollapsePreviewPhase.SCROLLING_DOWN
            val downFrame = resolveHeaderCollapsePreviewFrame(
                phase = HeaderCollapsePreviewPhase.SCROLLING_DOWN,
                collapseSearch = collapseSearch,
                collapseTabs = showTabsRow && collapseTabs,
                restoreOnReverseScroll = restoreOnReverseScroll,
            )
            listOffset.animateTo(1f, spec)
            searchVis.animateTo(downFrame.searchVisibleFraction, spec)
            tabsVis.animateTo(downFrame.tabsVisibleFraction, spec)
            delay(750)

            // 3. 反向上滑一点
            phase = HeaderCollapsePreviewPhase.REVERSE_SCROLL_UP
            val upFrame = resolveHeaderCollapsePreviewFrame(
                phase = HeaderCollapsePreviewPhase.REVERSE_SCROLL_UP,
                collapseSearch = collapseSearch,
                collapseTabs = showTabsRow && collapseTabs,
                restoreOnReverseScroll = restoreOnReverseScroll,
            )
            listOffset.animateTo(0.55f, spec)
            searchVis.animateTo(upFrame.searchVisibleFraction, spec)
            tabsVis.animateTo(upFrame.tabsVisibleFraction, spec)
            delay(850)
        }
    }

    val accent = AppContentColors.accent()
    val containerColor = AppSurfaceTokens.groupedListContainer()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(gate.modifier)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp)
            .clip(AppShapes.container(ContainerLevel.Field))
            .background(containerColor)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 56.dp, height = 78.dp)
                .clip(AppShapes.container(ContainerLevel.Tag))
                .background(Color(0xFF1A1D26))
                .border(
                    width = 0.75.dp,
                    color = Color.White.copy(alpha = 0.14f),
                    shape = AppShapes.container(ContainerLevel.Tag),
                )
                .clipToBounds()
                .clearAndSetSemantics {},
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val pad = 5.dp.toPx()
                val usableW = size.width - pad * 2f
                val searchH = 9.dp.toPx() * searchVis.value
                val tabsH = if (showTabsRow) 7.dp.toPx() * tabsVis.value else 0f
                val gap = 3.dp.toPx()
                var headerBottom = pad

                fun drawSearchBar(y: Float, h: Float) {
                    if (h <= 0.5f) return
                    drawRoundRect(
                        color = accent.copy(alpha = 0.9f),
                        topLeft = Offset(pad, y),
                        size = androidx.compose.ui.geometry.Size(usableW, h),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2f),
                    )
                }

                fun drawTabsBar(y: Float, h: Float) {
                    if (h <= 0.5f) return
                    val tabW = (usableW - gap * 2f) / 3f
                    for (i in 0 until 3) {
                        drawRoundRect(
                            color = if (i == 0) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.35f),
                            topLeft = Offset(pad + i * (tabW + gap), y),
                            size = androidx.compose.ui.geometry.Size(tabW, h),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
                        )
                    }
                }

                if (searchFirst) {
                    drawSearchBar(headerBottom, searchH)
                    if (searchH > 0.5f) headerBottom += searchH + gap
                    drawTabsBar(headerBottom, tabsH)
                    if (tabsH > 0.5f) headerBottom += tabsH + gap
                } else {
                    drawTabsBar(headerBottom, tabsH)
                    if (tabsH > 0.5f) headerBottom += tabsH + gap
                    drawSearchBar(headerBottom, searchH)
                    if (searchH > 0.5f) headerBottom += searchH + gap
                }

                // 模拟下方列表项随滚动位移动
                val cardH = 14.dp.toPx()
                val scrollShift = listOffset.value * 12.dp.toPx()
                for (i in 0 until 4) {
                    val cardY = headerBottom + i * (cardH + gap) - scrollShift
                    if (cardY + cardH > headerBottom && cardY < size.height) {
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.16f),
                            topLeft = Offset(pad, cardY.coerceAtLeast(headerBottom)),
                            size = androidx.compose.ui.geometry.Size(
                                usableW,
                                (cardY + cardH - cardY.coerceAtLeast(headerBottom)).coerceAtLeast(0f),
                            ),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppText(
                    text = stringResource(R.string.settings_header_collapse_preview_title),
                    style = appSectionLabelTextStyle(),
                    fontWeight = FontWeight.SemiBold,
                    color = AppContentColors.primaryText(),
                )
                if (hasCollapse) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(accent.copy(alpha = 0.14f))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    ) {
                        AppText(
                            text = when (phase) {
                                HeaderCollapsePreviewPhase.AT_TOP -> stringResource(R.string.settings_header_collapse_phase_top)
                                HeaderCollapsePreviewPhase.SCROLLING_DOWN -> stringResource(R.string.settings_header_collapse_phase_down)
                                HeaderCollapsePreviewPhase.REVERSE_SCROLL_UP -> stringResource(R.string.settings_header_collapse_phase_up)
                            },
                            fontSize = 10.sp,
                            color = accent,
                            fontWeight = FontWeight.Medium,
                            tapToCopyEnabled = false,
                        )
                    }
                }
            }
            AppText(
                text = when {
                    !hasCollapse -> stringResource(R.string.settings_header_collapse_preview_always)
                    restoreOnReverseScroll -> stringResource(R.string.settings_header_collapse_preview_reverse)
                    else -> stringResource(R.string.settings_header_collapse_preview_top_only)
                },
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
        }
    }
}

/**
 * 主题切换转场（径向揭示 / 柔和淡入 / 立即切换）实时示意动画卡。
 */
@Composable
internal fun ThemeSwitchTransitionLivePreview(
    style: ThemeSwitchTransitionStyle,
    modifier: Modifier = Modifier,
) {
    val gate = rememberDecorativeAnimationGate()
    val progress = remember { Animatable(0.55f) }
    var targetDark by remember { mutableStateOf(true) }
    var replayNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(gate.active, style, replayNonce) {
        if (!gate.active) {
            targetDark = true
            progress.snapTo(if (style == ThemeSwitchTransitionStyle.NONE) 1f else 0.55f)
            return@LaunchedEffect
        }
        while (true) {
            progress.snapTo(0f)
            delay(520)
            if (style == ThemeSwitchTransitionStyle.NONE) {
                progress.snapTo(1f)
            } else {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 720, easing = AppMotionEasing.M1Standard),
                )
            }
            delay(760)
            targetDark = !targetDark
        }
    }

    val accent = AppContentColors.accent()
    val containerColor = AppSurfaceTokens.groupedListContainer()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(gate.modifier)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp)
            .clip(AppShapes.container(ContainerLevel.Field))
            .background(containerColor)
            .clickable(role = Role.Button) { replayNonce += 1 }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 78.dp, height = 50.dp)
                .clip(AppShapes.container(ContainerLevel.Tag))
                .border(
                    width = 0.75.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = AppShapes.container(ContainerLevel.Tag),
                )
                .clipToBounds()
                .clearAndSetSemantics {},
        ) {
            val fromBg = if (targetDark) Color(0xFFF3F5FA) else Color(0xFF171A22)
            val fromCard = if (targetDark) Color(0xFFDDE3F0) else Color(0xFF282D3B)
            val toBg = if (targetDark) Color(0xFF171A22) else Color(0xFFF3F5FA)
            val toCard = if (targetDark) Color(0xFF282D3B) else Color(0xFFDDE3F0)

            Canvas(modifier = Modifier.fillMaxSize()) {
                fun drawThemeMiniLayout(bg: Color, card: Color, alpha: Float) {
                    drawRect(color = bg.copy(alpha = alpha))
                    val pad = 6.dp.toPx()
                    drawRoundRect(
                        color = accent.copy(alpha = 0.85f * alpha),
                        topLeft = Offset(pad, pad),
                        size = androidx.compose.ui.geometry.Size(size.width * 0.45f, 6.dp.toPx()),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
                    )
                    drawRoundRect(
                        color = card.copy(alpha = alpha),
                        topLeft = Offset(pad, pad + 10.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(size.width - pad * 2f, 12.dp.toPx()),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),
                    )
                    drawRoundRect(
                        color = card.copy(alpha = 0.75f * alpha),
                        topLeft = Offset(pad, pad + 26.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(size.width * 0.72f, 9.dp.toPx()),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
                    )
                }

                drawThemeMiniLayout(fromBg, fromCard, 1f)
                val p = progress.value.coerceIn(0f, 1f)
                when (style) {
                    ThemeSwitchTransitionStyle.RADIAL_REVEAL -> {
                        val origin = Offset(size.width - 10.dp.toPx(), 10.dp.toPx())
                        val maxR = hypot(size.width, size.height)
                        val r = maxR * p
                        if (r > 0.5f) {
                            val revealPath = Path().apply {
                                addOval(
                                    androidx.compose.ui.geometry.Rect(
                                        center = origin,
                                        radius = r,
                                    ),
                                )
                            }
                            clipPath(revealPath) {
                                drawThemeMiniLayout(toBg, toCard, 1f)
                            }
                        }
                        drawCircle(
                            color = accent.copy(alpha = (1f - p) * 0.8f),
                            radius = 3.dp.toPx(),
                            center = origin,
                        )
                    }
                    ThemeSwitchTransitionStyle.CROSSFADE -> {
                        if (p > 0.005f) {
                            drawThemeMiniLayout(toBg, toCard, p)
                        }
                    }
                    ThemeSwitchTransitionStyle.NONE -> {
                        if (p >= 0.5f) {
                            drawThemeMiniLayout(toBg, toCard, 1f)
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    imageVector = if (targetDark) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(9.dp),
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            AppText(
                text = stringResource(R.string.appearance_theme_transition_preview_title),
                style = appSectionLabelTextStyle(),
                fontWeight = FontWeight.SemiBold,
                color = AppContentColors.primaryText(),
            )
            AppText(
                text = when (style) {
                    ThemeSwitchTransitionStyle.RADIAL_REVEAL -> stringResource(R.string.appearance_theme_transition_preview_radial)
                    ThemeSwitchTransitionStyle.CROSSFADE -> stringResource(R.string.appearance_theme_transition_preview_fade)
                    ThemeSwitchTransitionStyle.NONE -> stringResource(R.string.appearance_theme_transition_preview_none)
                },
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
        }
    }
}
