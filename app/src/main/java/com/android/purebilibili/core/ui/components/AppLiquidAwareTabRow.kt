package com.android.purebilibili.core.ui.components

import com.android.purebilibili.core.ui.motion.AppMotionEasing
import com.android.purebilibili.core.util.LocalWindowSizeClass
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.components.AppTabRowIndicatorPresentation
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.feature.home.components.resolveHomeTopDockMinimumSlotWidth
import com.android.purebilibili.feature.home.components.resolveFloatingDockCaptureInsets
import com.android.purebilibili.feature.home.components.FloatingBottomBarGeometryMode
import com.android.purebilibili.feature.home.components.BottomBarLiquidSegmentedControl
import top.yukonga.miuix.kmp.blur.Backdrop


internal fun resolveAppAdaptiveTabMinWidth(requestedMinTabWidth: Dp): Dp =
    if (requestedMinTabWidth.isSpecified) requestedMinTabWidth else AppChromeSizeTokens.CompactTabMinWidth

internal data class LiquidGlassTabRowScrollSpec(
    val needsHorizontalScroll: Boolean,
    val slotWidthDp: Float,
    val slotHorizontalPaddingDp: Float,
)

private const val LIQUID_GLASS_COMPACT_SLOT_HORIZONTAL_PADDING_DP = 6f
private const val LIQUID_GLASS_COMPACT_SCROLL_SNAP_MAX_WIDTH_DP = 280f

/**
 * 液态玻璃可滚动标签栏的槽位与溢出裁决：
 * 1) 默认间距溢出时先在安全最小内边距内紧凑排布，尽量整条放下避免无谓裁剪；
 * 2) 仍需滚动时优先按整数个完整槽位收口视口，避免右侧露半个标签；
 * 3) 原生 MD3 / Miuix 与非玻璃路径保持原有默认几何。
 */
internal fun resolveLiquidGlassTabRowScrollSpec(
    liquidGlassEnabled: Boolean,
    contentSizedRail: Boolean,
    forceEqualWidth: Boolean,
    scrollable: Boolean,
    hasBoundedWidth: Boolean,
    maxWidthDp: Float,
    optionCount: Int,
    preferredTabWidthDp: Float,
    requestedMinSlotWidthDp: Float,
    preferredSlotHorizontalPaddingDp: Float,
    chromeHorizontalPaddingDp: Float,
): LiquidGlassTabRowScrollSpec {
    if (optionCount <= 0) {
        return LiquidGlassTabRowScrollSpec(
            needsHorizontalScroll = false,
            slotWidthDp = preferredTabWidthDp,
            slotHorizontalPaddingDp = preferredSlotHorizontalPaddingDp,
        )
    }
    val preferredContentWidth = preferredTabWidthDp * optionCount + chromeHorizontalPaddingDp
    val canScrollRail = !forceEqualWidth &&
        (if (liquidGlassEnabled) contentSizedRail else scrollable) &&
        hasBoundedWidth
    if (!canScrollRail || preferredContentWidth <= maxWidthDp) {
        return LiquidGlassTabRowScrollSpec(
            needsHorizontalScroll = false,
            slotWidthDp = preferredTabWidthDp,
            slotHorizontalPaddingDp = preferredSlotHorizontalPaddingDp,
        )
    }
    if (!liquidGlassEnabled) {
        return LiquidGlassTabRowScrollSpec(
            needsHorizontalScroll = true,
            slotWidthDp = preferredTabWidthDp,
            slotHorizontalPaddingDp = preferredSlotHorizontalPaddingDp,
        )
    }
    val availableTrackDp = (maxWidthDp - chromeHorizontalPaddingDp).coerceAtLeast(0f)
    val compactPaddingDp = minOf(
        preferredSlotHorizontalPaddingDp,
        LIQUID_GLASS_COMPACT_SLOT_HORIZONTAL_PADDING_DP,
    )
    val compactTabWidthDp = maxOf(
        requestedMinSlotWidthDp,
        preferredTabWidthDp - (preferredSlotHorizontalPaddingDp - compactPaddingDp) * 2f,
    )
    if (compactTabWidthDp * optionCount <= availableTrackDp) {
        val fittedSlotWidthDp = (availableTrackDp / optionCount).coerceAtMost(preferredTabWidthDp)
        val fittedPaddingDp = (
            preferredSlotHorizontalPaddingDp - (preferredTabWidthDp - fittedSlotWidthDp) / 2f
            ).coerceIn(compactPaddingDp, preferredSlotHorizontalPaddingDp)
        return LiquidGlassTabRowScrollSpec(
            needsHorizontalScroll = false,
            slotWidthDp = fittedSlotWidthDp,
            slotHorizontalPaddingDp = fittedPaddingDp,
        )
    }
    val preferredVisibleSlots = kotlin.math.floor(
        (availableTrackDp / preferredTabWidthDp.coerceAtLeast(1f)).toDouble(),
    ).toInt()
    val compactVisibleSlots = kotlin.math.floor(
        (availableTrackDp / compactTabWidthDp.coerceAtLeast(1f)).toDouble(),
    ).toInt()
    val maxSnappedSlots = (optionCount - 1).coerceAtLeast(1)
    return when {
        preferredVisibleSlots >= 2 &&
            (maxWidthDp >= LIQUID_GLASS_COMPACT_SCROLL_SNAP_MAX_WIDTH_DP ||
                compactVisibleSlots <= preferredVisibleSlots) -> {
            val snappedSlots = preferredVisibleSlots.coerceAtMost(maxSnappedSlots)
            LiquidGlassTabRowScrollSpec(
                needsHorizontalScroll = true,
                slotWidthDp = (availableTrackDp / snappedSlots).coerceAtLeast(preferredTabWidthDp),
                slotHorizontalPaddingDp = preferredSlotHorizontalPaddingDp,
            )
        }
        compactVisibleSlots >= 2 -> {
            val snappedSlots = compactVisibleSlots.coerceAtMost(maxSnappedSlots)
            LiquidGlassTabRowScrollSpec(
                needsHorizontalScroll = true,
                slotWidthDp = (availableTrackDp / snappedSlots).coerceAtLeast(compactTabWidthDp),
                slotHorizontalPaddingDp = compactPaddingDp,
            )
        }
        else -> LiquidGlassTabRowScrollSpec(
            needsHorizontalScroll = true,
            slotWidthDp = compactTabWidthDp,
            slotHorizontalPaddingDp = compactPaddingDp,
        )
    }
}

/** Required intent for MD3 tabs when glass is disabled; never inferred from row order. */
enum class AppTabRowRole {
    PRIMARY,
    SECONDARY,
    FILTER,
}

/**
 * App-wide tabs: primary navigation and filters use tonal pills, secondary
 * categories use underlines. Glass and Miuix retain their own renderers.
 */
@Composable
fun <T> AppThemeAdaptiveTabRow(
    options: List<AppSegmentOption<T>>,
    selectedValue: T,
    onSelectionChange: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    scrollable: Boolean = false,
    minTabWidth: Dp = Dp.Unspecified,
    liquidGlassLabelHorizontalPadding: Dp? = null,
    // 玻璃文字指示器长度由全局开关统一决定；此参数仅保留调用接口。
    liquidGlassAdaptIndicatorToLabel: Boolean = true,
    liquidGlassAlignShellStart: Boolean = false,
    compactMiuixWhenTwoOptions: Boolean = true,
    height: Dp = AppChromeSizeTokens.BottomBarMatchedSegmentedControlHeightDp.dp,
    indicatorHeight: Dp = AppChromeSizeTokens.BottomBarMatchedSegmentedIndicatorHeightDp.dp,
    labelFontSize: TextUnit = TextUnit.Unspecified,
    dragSelectionEnabled: Boolean? = null,
    tapPressRefractionEnabled: Boolean = true,
    miuixBackdrop: Backdrop? = null,
    preferInlineContentStyle: Boolean = false,
    centerContent: Boolean = true,
    role: AppTabRowRole,
    indicatorPositionProvider: (() -> Float)? = null,
    isScrollInProgressProvider: () -> Boolean = { false },
    isPagerDraggingProvider: (() -> Boolean)? = null,
    pagerTargetPositionProvider: (() -> Float)? = null,
    liquidGlassAnimateLabelWidthChanges: Boolean = false,
    // Explicit fixed slots; callers can disable rail scrolling without losing indicator gestures.
    forceEqualWidth: Boolean = false,
    liquidGlassAllowHorizontalOverflow: Boolean = true,
    liquidGlassIndicatorMeasurementLabels: List<String>? = null,
) {
    AppLiquidAwareTabRow(
        options = options,
        selectedValue = selectedValue,
        onSelectionChange = onSelectionChange,
        modifier = modifier,
        enabled = enabled,
        scrollable = scrollable,
        minTabWidth = minTabWidth,
        liquidGlassLabelHorizontalPadding = liquidGlassLabelHorizontalPadding,
        liquidGlassAdaptIndicatorToLabel = liquidGlassAdaptIndicatorToLabel,
        liquidGlassAlignShellStart = liquidGlassAlignShellStart,
        liquidGlassAllowHorizontalOverflow = liquidGlassAllowHorizontalOverflow,
        compactMiuixWhenTwoOptions = compactMiuixWhenTwoOptions,
        height = height,
        indicatorHeight = indicatorHeight,
        labelFontSize = labelFontSize,
        dragSelectionEnabled = dragSelectionEnabled,
        tapPressRefractionEnabled = tapPressRefractionEnabled,
        miuixBackdrop = miuixBackdrop,
        preferInlineContentStyle = preferInlineContentStyle,
        centerContent = centerContent,
        role = role,
        indicatorPositionProvider = indicatorPositionProvider,
        isScrollInProgressProvider = isScrollInProgressProvider,
        isPagerDraggingProvider = isPagerDraggingProvider,
        pagerTargetPositionProvider = pagerTargetPositionProvider,
        liquidGlassAnimateLabelWidthChanges = liquidGlassAnimateLabelWidthChanges,
        liquidGlassIndicatorMeasurementLabels = liquidGlassIndicatorMeasurementLabels,
        forceEqualWidth = forceEqualWidth,
    )
}

/**
 * App-level tab row that reuses the same liquid indicator and interaction contract as the
 * floating home dock. Scrollable rows keep horizontal scrolling and expose long-press drag
 * selection so drag-to-scroll and drag-to-select do not compete for the same gesture.
 */
@Composable
fun <T> AppLiquidAwareTabRow(
    options: List<AppSegmentOption<T>>,
    selectedValue: T,
    onSelectionChange: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    scrollable: Boolean = false,
    minTabWidth: Dp = Dp.Unspecified,
    liquidGlassLabelHorizontalPadding: Dp? = null,
    // 玻璃文字指示器长度由全局开关统一决定；此参数仅保留调用接口。
    liquidGlassAdaptIndicatorToLabel: Boolean = true,
    liquidGlassAlignShellStart: Boolean = false,
    compactMiuixWhenTwoOptions: Boolean = true,
    height: Dp = AppChromeSizeTokens.BottomBarMatchedSegmentedControlHeightDp.dp,
    indicatorHeight: Dp = AppChromeSizeTokens.BottomBarMatchedSegmentedIndicatorHeightDp.dp,
    labelFontSize: TextUnit = TextUnit.Unspecified,
    dragSelectionEnabled: Boolean? = null,
    tapPressRefractionEnabled: Boolean = true,
    miuixBackdrop: Backdrop? = null,
    preferInlineContentStyle: Boolean = false,
    centerContent: Boolean = true,
    role: AppTabRowRole,
    indicatorPositionProvider: (() -> Float)? = null,
    isScrollInProgressProvider: () -> Boolean = { false },
    isPagerDraggingProvider: (() -> Boolean)? = null,
    pagerTargetPositionProvider: (() -> Float)? = null,
    liquidGlassAnimateLabelWidthChanges: Boolean = false,
    // Fixed slots apply to all renderers only when explicitly requested by a page.
    forceEqualWidth: Boolean = false,
    // Applies only to the glass shell, independently of the native tab container.
    glassContainerColor: Color? = null,
    liquidGlassAllowHorizontalOverflow: Boolean = true,
    liquidGlassIndicatorMeasurementLabels: List<String>? = null,
) {
    if (options.isEmpty()) return
    // Material boundary: glass-only spacing, wrapping and typography must never change
    // the disabled MD3/Miuix paths. Keep their original defaults when adding glass tuning.
    val liquidGlassEnabled = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
    val resolvedLabelFontSize = when (role) {
        AppTabRowRole.PRIMARY, AppTabRowRole.SECONDARY ->
            com.android.purebilibili.core.ui.appPrimaryTabLabelFontSize(labelFontSize)
        AppTabRowRole.FILTER ->
            com.android.purebilibili.core.ui.appTabLabelFontSize(labelFontSize)
    }
    // Opaque Miuix rails own their measurement and scrolling; glass capture
    // margins must not consume the space reserved for neighbouring actions.
    if (com.android.purebilibili.core.ui.isMiuixNonGlassEnabled()) {
        AppNativeTabRow(
            options = options,
            selectedValue = selectedValue,
            onSelectionChange = onSelectionChange,
            modifier = modifier,
            enabled = enabled,
            scrollable = scrollable,
            forceEqualWidth = forceEqualWidth,
            centerContent = centerContent,
            minTabWidth = resolveAppAdaptiveTabMinWidth(minTabWidth),
            compactMiuixWhenTwoOptions = compactMiuixWhenTwoOptions,
            labelFontSize = resolvedLabelFontSize,
            indicatorPositionProvider = indicatorPositionProvider,
        )
        return
    }
    // MD3 可滚动胶囊按每项文字独立测量，避免最长分类撑宽所有短标签。
    // 仅修正原生内容宽度策略；玻璃槽位、Miuix 以及显式等宽导航保留原有几何。
    if (
        !liquidGlassEnabled &&
        com.android.purebilibili.core.theme.LocalAppUiStyle.current == com.android.purebilibili.core.theme.AppUiStyle.MATERIAL3 &&
        scrollable && !forceEqualWidth && role != AppTabRowRole.SECONDARY
    ) {
        AppNativeTabRow(
            options = options,
            selectedValue = selectedValue,
            onSelectionChange = onSelectionChange,
            modifier = modifier,
            enabled = enabled,
            centerContent = centerContent,
            scrollable = true,
            minTabWidth = resolveAppAdaptiveTabMinWidth(minTabWidth),
            height = height,
            labelFontSize = resolvedLabelFontSize,
            forceMaterial3 = true,
            indicatorPresentation = AppTabRowIndicatorPresentation.TONAL_PILL,
            indicatorPositionProvider = indicatorPositionProvider,
        )
        return
    }
    val labels = remember(options) { options.map { it.label } }
    val measurementLabels = remember(options) { options.map { it.measurementLabel ?: it.label } }
    val resolvedMinTabWidth = resolveAppAdaptiveTabMinWidth(minTabWidth)
    val requestedMinSlotWidth = resolveHomeTopDockMinimumSlotWidth(
        shellHeight = height,
        contentMinWidth = resolvedMinTabWidth,
        liquidGlassEnabled = liquidGlassEnabled && com.android.purebilibili.core.ui.animation.LocalLiquidIndicatorDynamicLengthEnabled.current,
    )
    val preferredSlotHorizontalPadding = if (liquidGlassEnabled) {
        liquidGlassLabelHorizontalPadding ?: resolveLiquidGlassTabSlotHorizontalPadding(options.size)
    } else 12.dp
    // Measure once before choosing the material. Glass and native renderers own
    // the same slots, including font scaling and long labels.
    val measuredTabWidth = rememberMeasuredTabMinWidth(
        // 动态胶囊的槽位也须预留最小宽高比，避免短标签被槽宽上限压回圆形。
        requestedMinWidth = requestedMinSlotWidth,
        labels = measurementLabels,
        textStyle = MaterialTheme.typography.labelLarge.copy(
            fontSize = resolvedLabelFontSize,
            fontWeight = FontWeight.SemiBold,
        ),
        horizontalPadding = preferredSlotHorizontalPadding,
    )
    val selectedIndex = options.indexOfFirst { it.value == selectedValue }.coerceAtLeast(0)
    val resolvedDragSelectionEnabled = dragSelectionEnabled ?: (enabled && options.size > 1)
    // Data-driven width changes are opt-in and glass-only. Native MD3/Miuix keep
    // their measured slots and defaults, even when a caller enables this hint.
    // A reservation is a geometry contract: metadata updates must not start width animations.
    val animateLabelWidths = liquidGlassEnabled && liquidGlassAnimateLabelWidthChanges &&
        options.none { it.measurementLabel != null } &&
        com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current &&
        !com.android.purebilibili.core.ui.LocalSystemReduceMotion.current
    val readableTabWidth = if (animateLabelWidths) {
        animateDpAsState(
            targetValue = measuredTabWidth,
            animationSpec = tween(180, easing = AppMotionEasing.M1Standard),
            label = "glassAsyncAdaptiveTabWidth",
        ).value
    } else measuredTabWidth
    val nativePresentation = when (role) {
        AppTabRowRole.PRIMARY, AppTabRowRole.FILTER -> AppTabRowIndicatorPresentation.TONAL_PILL
        AppTabRowRole.SECONDARY -> AppTabRowIndicatorPresentation.UNDERLINE
    }
    val isCompact = (compactMiuixWhenTwoOptions && options.size <= 2) ||
        (minTabWidth.isSpecified && !scrollable)
    // Secondary categories and filters wrap their labels; primary navigation may fill its track.
    val contentSizedRail = !forceEqualWidth && (isCompact || scrollable ||
        (liquidGlassEnabled && role != AppTabRowRole.PRIMARY))
    BoxWithConstraints(modifier = modifier, contentAlignment = if (centerContent) Alignment.Center else Alignment.CenterStart) {
        val scrollSpec = resolveLiquidGlassTabRowScrollSpec(
            liquidGlassEnabled = liquidGlassEnabled,
            contentSizedRail = contentSizedRail,
            forceEqualWidth = forceEqualWidth,
            scrollable = scrollable,
            hasBoundedWidth = constraints.hasBoundedWidth,
            maxWidthDp = maxWidth.value,
            optionCount = options.size,
            preferredTabWidthDp = readableTabWidth.value,
            requestedMinSlotWidthDp = requestedMinSlotWidth.value,
            preferredSlotHorizontalPaddingDp = preferredSlotHorizontalPadding.value,
            chromeHorizontalPaddingDp = (AppSpacingTokens.ExtraSmall * 2).value,
        )
        val resolvedTabWidth = scrollSpec.slotWidthDp.dp
        val resolvedGlassLabelHorizontalPadding = if (liquidGlassEnabled) {
            scrollSpec.slotHorizontalPaddingDp.dp
        } else {
            liquidGlassLabelHorizontalPadding
        }
        // A wide label is not itself overflow. Fitting rails must stay outside
        // the rounded scroll viewport so a pressed glass lens can bloom freely.
        val needsHorizontalScroll = scrollSpec.needsHorizontalScroll
        if (needsHorizontalScroll) {
            val indicatorCaptureInsets = resolveFloatingDockCaptureInsets(
                shellHeightDp = height.value,
                requestedIndicatorHeightDp = indicatorHeight.value,
                indicatorWidthDp = resolvedTabWidth.value,
                geometryMode = FloatingBottomBarGeometryMode.Segmented,
            )
            val indicatorOverflow = indicatorCaptureInsets.verticalDp.dp
            val scrollState = rememberScrollState()
            val density = LocalDensity.current
            BoxWithConstraints(
                modifier = Modifier.liquidDockScrollViewport(
                    scrollState = scrollState,
                    verticalOverflow = indicatorOverflow,
                    horizontalBloomOverflow = if (liquidGlassAllowHorizontalOverflow) {
                        indicatorCaptureInsets.horizontalDp.dp
                    } else 0.dp,
                ),
                contentAlignment = Alignment.CenterStart,
            ) {
                val viewportWidthPx = with(density) { maxWidth.toPx() }
                val itemWidthPx = with(density) { resolvedTabWidth.toPx() }
                val dragFollowEdgePaddingPx = with(density) { AppSpacingTokens.Medium.toPx() }
                val pagerPositionProvider = indicatorPositionProvider
                val pagerMotionActiveProvider = isScrollInProgressProvider
                // 拖动指示器时，边缘跟随必须让位给 dock 自己的贴边滚动循环：
                // 两个所有者的边缘宽度不同，且跟随只滚轨道不补偿拖拽位置，
                // 叠加会让指示器脱手、松手定位到错误分 Tab（无 Pager 的可滚动栏最明显）。
                var railIndicatorDragging by remember { mutableStateOf(false) }
                KeepScrollableTabSelectionVisible(
                    scrollState = scrollState,
                    selectedIndex = selectedIndex,
                    itemWidthPx = itemWidthPx,
                    contentPaddingPx = with(density) { AppSpacingTokens.ExtraSmall.toPx() },
                    focusPosition = {
                        pagerPositionProvider?.invoke() ?: selectedIndex.toFloat()
                    },
                    continuousFollow = {
                        pagerPositionProvider != null && pagerMotionActiveProvider()
                    },
                )
                BottomBarLiquidSegmentedControl(
                    items = labels,
                    liquidGlassMeasurementLabels = measurementLabels,
                    liquidGlassIndicatorMeasurementLabels = liquidGlassIndicatorMeasurementLabels,
                    liquidGlassAnimateLabelWidthChanges = animateLabelWidths,
                    liquidGlassLabelHorizontalPadding = resolvedGlassLabelHorizontalPadding,
                    liquidGlassAdaptIndicatorToLabel = liquidGlassAdaptIndicatorToLabel,
                    liquidGlassAlignShellStart = liquidGlassAlignShellStart,
                    liquidGlassAllowHorizontalOverflow = liquidGlassAllowHorizontalOverflow,
                    selectedIndex = selectedIndex,
                    onSelected = { index ->
                        options.getOrNull(index)?.let { onSelectionChange(it.value) }
                    },
                    modifier = Modifier,
                    scrollState = scrollState,
                    enabled = enabled,
                    itemWidth = resolvedTabWidth,
                    height = height,
                    indicatorHeight = indicatorHeight,
                    labelFontSize = resolvedLabelFontSize,
                    allowNativeLabelOverflow = true,
                    liquidGlassEffectsEnabled = true,
                    dragSelectionEnabled = resolvedDragSelectionEnabled,
                    tapPressRefractionEnabled = tapPressRefractionEnabled,
                    onIndicatorDragStateChanged = { railIndicatorDragging = it },
                    miuixBackdrop = miuixBackdrop,
                    containerColorOverride = glassContainerColor,
                    preferInlineContentStyle = preferInlineContentStyle,
                    compactMiuixWhenTwoOptions = compactMiuixWhenTwoOptions,
                    nativeIndicatorPresentation = nativePresentation,
                    indicatorPositionProvider = indicatorPositionProvider,
                    onIndicatorPositionChanged = { position ->
                        // During pager motion the shared scroll helper lock-steps the rail
                        // with the continuous indicator position. Keep edge-follow for idle
                        // indicator nudges so two scroll owners never compete.
                        if (!scrollState.isScrollInProgress &&
                            !railIndicatorDragging &&
                            (pagerPositionProvider == null || !pagerMotionActiveProvider())
                        ) {
                            scrollState.dispatchRawDelta(
                                resolveScrollableTabIndicatorFollowDeltaPx(
                                    indicatorPosition = position,
                                    itemWidthPx = itemWidthPx,
                                    viewportWidthPx = viewportWidthPx,
                                    currentScrollPx = scrollState.value.toFloat(),
                                    contentPaddingPx = with(density) {
                                        AppSpacingTokens.ExtraSmall.toPx()
                                    },
                                    edgePaddingPx = dragFollowEdgePaddingPx,
                                )
                            )
                        }
                    },
                    isScrollInProgressProvider = isScrollInProgressProvider,
                    isPagerDraggingProvider = isPagerDraggingProvider,
                    pagerTargetPositionProvider = pagerTargetPositionProvider,
                    externalPagerMotionEffectsEnabled = indicatorPositionProvider != null,
                )
            }
        } else {
            val rowModifier = if (contentSizedRail) {
                // A scrollable rail keeps its leading edge even when its contents fit.
                // Centering it in a weighted slot shifts detail tabs away from the page edge.
                // Standalone rails center; callers with adjacent actions retain the start anchor.
                Modifier
                    .align(if (isCompact || centerContent) Alignment.Center else Alignment.CenterStart)
                    .wrapContentWidth(Alignment.CenterHorizontally)
            } else {
                Modifier
            }
            // A short scrollable rail still owns fixed glass slots, even when it
            // fits without scrolling. Do not redistribute them across the viewport.
            // 玻璃等宽槽位按实测最宽标签定宽，不再把整条胶囊拉满视口，
            // 避免少选项时长胶囊内出现大片空隙；原生 MD3/Miuix 保持填满默认。
            val rowItemWidth = when {
                contentSizedRail -> resolvedTabWidth
                forceEqualWidth && liquidGlassEnabled -> resolvedTabWidth
                else -> null
            }
            BottomBarLiquidSegmentedControl(
                items = labels,
                liquidGlassMeasurementLabels = measurementLabels,
                liquidGlassIndicatorMeasurementLabels = liquidGlassIndicatorMeasurementLabels,
                liquidGlassAnimateLabelWidthChanges = animateLabelWidths,
                liquidGlassLabelHorizontalPadding = resolvedGlassLabelHorizontalPadding,
                liquidGlassAdaptIndicatorToLabel = liquidGlassAdaptIndicatorToLabel,
                liquidGlassAlignShellStart = liquidGlassAlignShellStart,
                liquidGlassAllowHorizontalOverflow = liquidGlassAllowHorizontalOverflow,
                selectedIndex = selectedIndex,
                onSelected = { index ->
                    options.getOrNull(index)?.let { onSelectionChange(it.value) }
                },
                modifier = rowModifier,
                // Full-width primary shells also contain a compact glass child. Honor the caller's
                // centering intent only in wide windows, with separate native and glass opt-ins.
                centerGlassContent = centerContent &&
                    LocalWindowSizeClass.current.let { it.isTabletDevice && it.isTablet },
                centerNativeContent = centerContent &&
                    LocalWindowSizeClass.current.let { it.isTabletDevice && it.isTablet },
                enabled = enabled,
                itemWidth = rowItemWidth,
                forceEqualWidth = forceEqualWidth,
                height = height,
                indicatorHeight = indicatorHeight,
                labelFontSize = resolvedLabelFontSize,
                allowNativeLabelOverflow = true,
                liquidGlassEffectsEnabled = true,
                dragSelectionEnabled = resolvedDragSelectionEnabled,
                tapPressRefractionEnabled = tapPressRefractionEnabled,
                miuixBackdrop = miuixBackdrop,
                containerColorOverride = glassContainerColor,
                preferInlineContentStyle = preferInlineContentStyle,
                compactMiuixWhenTwoOptions = compactMiuixWhenTwoOptions,
                nativeIndicatorPresentation = nativePresentation,
                indicatorPositionProvider = indicatorPositionProvider,
                isScrollInProgressProvider = isScrollInProgressProvider,
                isPagerDraggingProvider = isPagerDraggingProvider,
                pagerTargetPositionProvider = pagerTargetPositionProvider,
                externalPagerMotionEffectsEnabled = indicatorPositionProvider != null,
            )
        }
    }
}
