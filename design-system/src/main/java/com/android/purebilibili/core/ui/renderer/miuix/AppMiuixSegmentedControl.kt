package com.android.purebilibili.core.ui.renderer.miuix

import com.android.purebilibili.core.ui.components.tabIndicatorBounds
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import com.android.purebilibili.core.ui.components.appHorizontalScroll as horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import com.android.purebilibili.core.ui.components.AppLazyRow as LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.platform.LocalLayoutDirection
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import com.android.purebilibili.core.ui.components.resolveMeasuredTabVisibilityDelta
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.LayoutDirection
import com.android.purebilibili.core.ui.LocalImmersiveTopChromeActive
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.isMiuixNonGlassEnabled
import com.android.purebilibili.core.ui.components.shouldUseOpaqueMiuixTabBackdrop
import top.yukonga.miuix.kmp.squircle.addSquircleRect
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import com.android.purebilibili.core.ui.adaptiveSquircleBackground
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppSegmentedControlColors
import com.android.purebilibili.core.ui.components.resolveAppMiuixSegmentedColors
import com.android.purebilibili.core.ui.components.resolveAppSegmentedSelectionIndex
import com.android.purebilibili.core.ui.resolveRoundedControlVisualGeometry
import com.android.purebilibili.core.ui.resolveMiuixNonGlassControlGeometry
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.MIUIX_NON_GLASS_TAB_ITEM_SPACING_DP
import com.android.purebilibili.core.ui.components.resolveMiuixNonGlassContentTabItemWidths
import com.android.purebilibili.core.ui.components.resolveElasticTabIndicatorBounds


@Composable
internal fun <T> AppMiuixSegmentedControl(
    options: List<AppSegmentOption<T>>,
    selectedValue: T,
    enabled: Boolean,
    colors: AppSegmentedControlColors,
    height: Dp? = null,
    modifier: Modifier,
    indicatorPositionProvider: (() -> Float)? = null,
    itemWidth: Dp? = null,
    labelFontSize: TextUnit = TextUnit.Unspecified,
    containerHorizontalPadding: Dp = 0.dp,
    dragSelectionEnabled: Boolean = false,
    onSelectionChange: (T) -> Unit,
) {
    // Compact choices use the same native geometry and transition as other Miuix tabs.
    AppMiuixNonGlassTabs(
        options = options,
        selectedValue = selectedValue,
        enabled = enabled,
        compact = true,
        scrollable = false,
        minTabWidth = 0.dp,
        colors = colors,
        height = height,
        modifier = if (itemWidth == null) modifier.fillMaxWidth() else modifier,
        fixedItemWidth = itemWidth,
        labelFontSize = labelFontSize,
        containerHorizontalPadding = containerHorizontalPadding,
        indicatorPositionProvider = indicatorPositionProvider,
        dragSelectionEnabled = dragSelectionEnabled,
        onSelectionChange = onSelectionChange,
    )
}

@Composable
internal fun <T> AppMiuixTabRow(
    options: List<AppSegmentOption<T>>,
    selectedValue: T,
    enabled: Boolean,
    scrollable: Boolean,
    minTabWidth: Dp,
    colors: AppSegmentedControlColors,
    preferredCornerRadius: Dp,
    height: Dp? = null,
    modifier: Modifier,
    indicatorPositionProvider: (() -> Float)? = null,
    equalizeScrollableItemWidths: Boolean = false,
    centerContent: Boolean = false,
    contentSizedNonGlassItems: Boolean = false,
    contentSizedNonGlassMaxItemWidth: Dp = 320.dp,
    drawNonGlassTrack: Boolean = false,
    fixedItemWidth: Dp? = null,
    labelFontSize: TextUnit = TextUnit.Unspecified,
    containerHorizontalPadding: Dp = 0.dp,
    stretchToFill: Boolean = false,
    centerSelectedTab: Boolean = false,
    dragSelectionEnabled: Boolean = false,
    onSelectionChange: (T) -> Unit,
) {
    // Native Miuix controls keep measured, padding-aware slots under either material.
    // Actual liquid dock rendering is selected outside this renderer.
    if (LocalAppUiStyle.current == AppUiStyle.MIUIX || fixedItemWidth != null ||
        labelFontSize.isSpecified || containerHorizontalPadding != 0.dp
    ) {
        AppMiuixNonGlassTabs(
            options = options,
            selectedValue = selectedValue,
            enabled = enabled,
            compact = options.size <= 2 && (!scrollable || isMiuixNonGlassEnabled()),
            scrollable = scrollable,
            minTabWidth = minTabWidth,
            colors = colors,
            height = height,
            modifier = modifier,
            fixedItemWidth = fixedItemWidth,
            labelFontSize = labelFontSize,
            containerHorizontalPadding = containerHorizontalPadding,
            indicatorPositionProvider = indicatorPositionProvider,
            centerSelectedTab = centerSelectedTab,
            drawTrack = drawNonGlassTrack,
            centerContent = centerContent,
            equalizeScrollableItemWidths = equalizeScrollableItemWidths,
            contentSizedItems = contentSizedNonGlassItems,
            contentSizedMaxItemWidth = contentSizedNonGlassMaxItemWidth,
            stretchToFill = stretchToFill,
            dragSelectionEnabled = dragSelectionEnabled,
            onSelectionChange = onSelectionChange,
        )
        return
    }
    if (contentSizedNonGlassItems && scrollable) {
        AppMiuixNonGlassTabs(
            options = options,
            selectedValue = selectedValue,
            enabled = enabled,
            compact = false,
            scrollable = true,
            minTabWidth = minTabWidth,
            colors = colors,
            height = height,
            modifier = modifier,
            equalizeScrollableItemWidths = equalizeScrollableItemWidths,
            centerContent = centerContent,
            contentSizedItems = true,
            contentSizedMaxItemWidth = contentSizedNonGlassMaxItemWidth,
            centerSelectedTab = centerSelectedTab,
            drawTrack = drawNonGlassTrack,
            stretchToFill = stretchToFill,
            onSelectionChange = onSelectionChange,
        )
        return
    }
    val selectedIndex = resolveAppSegmentedSelectionIndex(options, selectedValue)
    val scrollState = rememberLazyListState()
    val tabColors = resolveAppMiuixSegmentedColors(colors)
    val geometry = resolveRoundedControlVisualGeometry(
        preferredCornerRadius = preferredCornerRadius,
        nativeMinimumHeight = height ?: AppChromeSizeTokens.MinimumTouchTarget,
    )
    TabRow(
        tabs = options.map { it.label },
        selectedTabIndex = selectedIndex,
        onTabSelected = { index ->
            if (enabled) options.getOrNull(index)?.let { onSelectionChange(it.value) }
        },
        // Respect the caller's measured width so compact two-option controls do not
        // expand to the full parent and consume the adjacent action area.
        // Upstream paints a rectangular track and only rounds the selected item.
        // Clip the stationary viewport as well, including during horizontal scrolling.
        modifier = modifier.squircleClip(geometry.cornerRadius),
        colors = TabRowDefaults.tabRowColors(
            backgroundColor = tabColors.backgroundColor,
            contentColor = tabColors.contentColor,
            selectedBackgroundColor = tabColors.selectedBackgroundColor,
            selectedContentColor = tabColors.selectedContentColor,
        ),
        // 非 scrollable（如频道/状态切换）：交给 Miuix 按容器宽度均分，与 Material TabRow
        // 一致；scrollable（如时间表/分类）：minTabWidth 兜底保证可读。
        minWidth = if (scrollable) minTabWidth else 0.dp,
        maxWidth = Dp.Infinity,
        height = height ?: geometry.height,
        cornerRadius = geometry.cornerRadius,
        itemSpacing = 12.dp,
        listState = if (scrollable) scrollState else null,
    )
}

/** Opaque controls measure labels before applying the caller's size preferences. */
@Composable
private fun <T> AppMiuixNonGlassTabs(
    options: List<AppSegmentOption<T>>,
    selectedValue: T,
    enabled: Boolean,
    compact: Boolean,
    scrollable: Boolean = false,
    minTabWidth: Dp,
    colors: AppSegmentedControlColors,
    height: Dp? = null,
    modifier: Modifier,
    equalizeScrollableItemWidths: Boolean = false,
    centerContent: Boolean = isMiuixNonGlassEnabled(),
    contentSizedItems: Boolean = false,
    contentSizedMaxItemWidth: Dp = 320.dp,
    drawTrack: Boolean = true,
    fixedItemWidth: Dp? = null,
    labelFontSize: TextUnit = TextUnit.Unspecified,
    containerHorizontalPadding: Dp = 0.dp,
    indicatorPositionProvider: (() -> Float)? = null,
    stretchToFill: Boolean = false,
    centerSelectedTab: Boolean = false,
    dragSelectionEnabled: Boolean = false,
    onSelectionChange: (T) -> Unit,
) {
    val labels = options.map { it.label }
    val nativeNavigation = com.android.purebilibili.core.ui.AppInteractionColors.nativeNavigation()
    val nativeStyle = isMiuixNonGlassEnabled()
    val measurementLabels = options.map { it.measurementLabel ?: it.label }
    val selectedIndex = resolveAppSegmentedSelectionIndex(options, selectedValue)
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val tabColors = resolveAppMiuixSegmentedColors(colors)
    val style = MiuixTheme.textStyles.main.copy(
        fontSize = if (labelFontSize.isSpecified) labelFontSize else MiuixTheme.textStyles.body1.fontSize,
        fontWeight = FontWeight.Bold,
    )
    val labelSizes = remember(options, style, measurer, density) {
        val normalStyle = style.copy(fontWeight = FontWeight.Normal)
        fun measureLabel(text: String): IntSize {
            val label = AnnotatedString(text)
            val normal = measurer.measure(label, normalStyle, maxLines = 1, softWrap = false).size
            val bold = measurer.measure(label, style, maxLines = 1, softWrap = false).size
            return IntSize(maxOf(normal.width, bold.width), maxOf(normal.height, bold.height))
        }
        labels.mapIndexed { index, label ->
            val measurementLabel = measurementLabels[index]
            val seed = measureLabel(measurementLabel)
            if (options[index].fixedMeasurementLabelWidth || measurementLabel == label) {
                return@mapIndexed seed
            }
            // 当前文字和不同的测量种子都按两种字重预留空间。
            val current = measureLabel(label)
            IntSize(maxOf(current.width, seed.width), maxOf(current.height, seed.height))
        }
    }
    // Match the two independently rounded 12dp edges in the native item layout.
    // This belongs to Miuix's native tabs; the liquid renderer keeps its geometry.
    val horizontalContentPadding = with(density) { (12.dp.roundToPx() * 2).toDp() }
    val textHeight = with(density) { (labelSizes.maxOfOrNull { it.height } ?: 0).toDp() }
    val geometry = resolveMiuixNonGlassControlGeometry(compact, textHeight)
    // Native Miuix controls keep measured, padding-aware slots under either material.
    // Actual liquid dock rendering is selected outside this renderer.
    if (LocalAppUiStyle.current == AppUiStyle.MIUIX || fixedItemWidth != null ||
        labelFontSize.isSpecified || containerHorizontalPadding != 0.dp
    ) {
        AppMiuixSizedTabs(
            options = options,
            selectedIndex = selectedIndex,
            centerSelectedTab = centerSelectedTab,
            enabled = enabled,
            scrollable = scrollable,
            fixedItemWidth = fixedItemWidth,
            measuredItemWidths = resolveMiuixNonGlassContentTabItemWidths(
                labelSizes.map { with(density) { it.width.toDp() } },
                maxOf(minTabWidth, AppChromeSizeTokens.MinimumTouchTarget),
                if (nativeStyle && !contentSizedItems) Dp.Infinity else contentSizedMaxItemWidth,
                horizontalContentPadding = horizontalContentPadding,
            ),
            equalizeItemWidths = equalizeScrollableItemWidths,
            colors = nativeNavigation?.let { palette -> AppSegmentedControlColors(
                outerContainerColor = MiuixTheme.colorScheme.surface,
                activeContainerColor = palette.selectedContainer,
                activeContentColor = palette.selectedContent,
                inactiveContentColor = palette.unselectedContent,
            ) } ?: if (nativeStyle) AppSegmentedControlColors(
                outerContainerColor = MiuixTheme.colorScheme.surface,
                activeContainerColor = MiuixTheme.colorScheme.primaryContainer,
                activeContentColor = MiuixTheme.colorScheme.onPrimaryContainer,
                inactiveContentColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            ) else colors,
            height = maxOf(height ?: geometry.height, geometry.height),
            cornerRadius = geometry.cornerRadius,
            labelStyle = style,
            containerHorizontalPadding = containerHorizontalPadding,
            indicatorPositionProvider = indicatorPositionProvider,
            modifier = modifier,
            drawTrack = drawTrack,
            centerContent = centerContent,
            stretchToFill = stretchToFill,
            dragSelectionEnabled = dragSelectionEnabled,
            onSelectionChange = onSelectionChange,
        )
        return
    }
    if (contentSizedItems && scrollable) {
        AppMiuixContentSizedNonGlassTabs(
            options = options,
            selectedValue = selectedValue,
            selectedIndex = selectedIndex,
            enabled = enabled,
            itemWidths = resolveMiuixNonGlassContentTabItemWidths(
                labelWidths = labelSizes.map { with(density) { it.width.toDp() } },
                minTabWidth = minTabWidth,
                maxTabWidth = contentSizedMaxItemWidth,
                horizontalContentPadding = horizontalContentPadding,
            ),
            colors = colors,
            height = height ?: geometry.height,
            modifier = modifier,
            centerContent = centerContent,
            drawTrack = drawTrack,
            onSelectionChange = onSelectionChange,
        )
        return
    }
    // Share upstream's item geometry with the drawing layer; read offsets only during draw.
    val listState = rememberLazyListState()
    val opaqueItems = shouldUseOpaqueMiuixTabBackdrop(true, LocalImmersiveTopChromeActive.current)
    val itemBackground = AppSurfaceTokens.groupedListContainer()
    // Keep the upstream TabRow defaults for a scrollable rail. The app-level 48dp
    // accessibility minimum is too narrow once upstream's 12dp item padding is
    // applied, which turns otherwise readable Chinese labels into ellipses.
    val tabRowMinWidth = if (scrollable) {
        maxOf(minTabWidth, TabRowDefaults.TabRowMinWidth)
    } else {
        0.dp
    }
    val tabRowMaxWidth = if (scrollable) {
        maxOf(TabRowDefaults.TabRowMaxWidth, tabRowMinWidth)
    } else {
        Dp.Infinity
    }
    val itemSquirclePath = remember { Path() }
    TabRow(
        tabs = labels,
        selectedTabIndex = selectedIndex,
        onTabSelected = { index ->
            if (enabled) options.getOrNull(index)?.let { onSelectionChange(it.value) }
        },
        modifier = modifier
            .squircleClip(geometry.cornerRadius)
            .drawBehind {
                if (opaqueItems) clipRect {
                    val cornerPx = geometry.cornerRadius.toPx()
                    listState.layoutInfo.visibleItemsInfo.forEach { item ->
                        val left = if (layoutDirection == LayoutDirection.Rtl) {
                            size.width - item.offset - item.size
                        } else item.offset.toFloat()
                        itemSquirclePath.rewind()
                        itemSquirclePath.addSquircleRect(item.size.toFloat(), size.height, cornerPx)
                        translate(left = left) { drawPath(itemSquirclePath, itemBackground) }
                    }
                }
            }
            .then(if (!enabled) Modifier.semantics { disabled() } else Modifier),
        colors = TabRowDefaults.tabRowColors(
            backgroundColor = if (drawTrack) tabColors.backgroundColor else Color.Transparent,
            contentColor = tabColors.contentColor,
            selectedBackgroundColor = tabColors.selectedBackgroundColor,
            selectedContentColor = tabColors.selectedContentColor,
        ),
        minWidth = tabRowMinWidth,
        maxWidth = tabRowMaxWidth,
        height = height ?: geometry.height,
        cornerRadius = geometry.cornerRadius,
        itemSpacing = 12.dp,
        listState = listState,
    )
}

@Composable
private fun <T> AppMiuixContentSizedNonGlassTabs(
    options: List<AppSegmentOption<T>>,
    selectedValue: T,
    selectedIndex: Int,
    enabled: Boolean,
    itemWidths: List<Dp>,
    colors: AppSegmentedControlColors,
    height: Dp,
    modifier: Modifier,
    centerContent: Boolean,
    drawTrack: Boolean,
    onSelectionChange: (T) -> Unit,
) {
    val tabColors = resolveAppMiuixSegmentedColors(colors)
    val inactiveItemBackground = if (shouldUseOpaqueMiuixTabBackdrop(true, LocalImmersiveTopChromeActive.current)) {
        AppSurfaceTokens.groupedListContainer()
    } else Color.Transparent
    val listState = rememberLazyListState()
    val initialSelectionPositioned = remember(listState) { object { var value = false } }
    val motionEnabled = com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current
    val density = LocalDensity.current
    LaunchedEffect(selectedIndex, itemWidths, motionEnabled, density) {
        // Observe resize/measurement, not scroll offsets, so manual scrolling stays free.
        snapshotFlow { listState.layoutInfo.viewportSize.width to listState.layoutInfo.totalItemsCount }
            .filter { (width, count) -> width > 0 && count > 0 }
            .collectLatest {
                val animateSelection = motionEnabled && initialSelectionPositioned.value
                val target = selectedIndex.coerceIn(0, options.lastIndex)
                val info = listState.layoutInfo
                val viewportWidth = info.viewportEndOffset - info.viewportStartOffset
                val itemWidthPx = with(density) {
                    itemWidths.getOrElse(target) { 48.dp }.roundToPx()
                }
                // Center the selected category so adjacent categories retain usable
                // hit targets even when the selected button was already fully visible.
                // LazyRow clamps the movement at either end of the rail.
                val leadingSpace = ((viewportWidth - itemWidthPx) / 2).coerceAtLeast(0)
                val item = info.visibleItemsInfo.firstOrNull { it.index == target }
                if (item == null) {
                    if (animateSelection) {
                        listState.animateScrollToItem(target, scrollOffset = -leadingSpace)
                    } else {
                        listState.scrollToItem(target, scrollOffset = -leadingSpace)
                    }
                } else {
                    val delta = if (item.size <= viewportWidth) {
                        (item.offset - info.viewportStartOffset - leadingSpace).toFloat()
                    } else {
                        resolveMeasuredTabVisibilityDelta(
                            item.offset, item.offset + item.size,
                            info.viewportStartOffset, info.viewportEndOffset,
                        ).toFloat()
                    }
                    if (delta != 0f) {
                        if (animateSelection) listState.animateScrollBy(delta) else listState.scrollBy(delta)
                    }
                }
                initialSelectionPositioned.value = true
            }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .squircleClip(8.dp)
            .background(if (drawTrack) tabColors.backgroundColor else Color.Transparent)
            .then(if (!enabled) Modifier.semantics { disabled() } else Modifier),
    ) {
        LazyRow(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { collectionInfo = CollectionInfo(rowCount = 1, columnCount = options.size) },
            horizontalArrangement = Arrangement.spacedBy(
                12.dp,
                if (centerContent) Alignment.CenterHorizontally else Alignment.Start,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            itemsIndexed(options) { index, option ->
                val selected = option.value == selectedValue
                Box(
                    modifier = Modifier
                        .width(itemWidths.getOrElse(index) { 48.dp })
                        .height(height)
                        .adaptiveSquircleBackground(
                            color = if (selected) tabColors.selectedBackgroundColor else inactiveItemBackground,
                            cornerRadius = 8.dp,
                        )
                        .selectable(
                            selected = selected,
                            enabled = enabled,
                            role = Role.Tab,
                            onClick = { onSelectionChange(option.value) },
                        )
                        .semantics {
                            collectionItemInfo = CollectionItemInfo(
                                rowIndex = 0, rowSpan = 1, columnIndex = index, columnSpan = 1,
                            )
                        }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    com.android.purebilibili.core.ui.components.AppBlurredNumericText(
                        text = option.label,
                        modifier = Modifier.wrapContentWidth(unbounded = true),
                        color = if (selected) {
                            tabColors.selectedContentColor
                        } else {
                            tabColors.contentColor
                        },
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        fontSize = MiuixTheme.textStyles.body1.fontSize,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Visible,
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> AppMiuixSizedTabs(
    options: List<AppSegmentOption<T>>,
    selectedIndex: Int,
    enabled: Boolean,
    scrollable: Boolean,
    fixedItemWidth: Dp?,
    measuredItemWidths: List<Dp>,
    equalizeItemWidths: Boolean,
    colors: AppSegmentedControlColors,
    height: Dp,
    cornerRadius: Dp,
    labelStyle: androidx.compose.ui.text.TextStyle,
    containerHorizontalPadding: Dp,
    indicatorPositionProvider: (() -> Float)?,
    modifier: Modifier,
    drawTrack: Boolean,
    centerContent: Boolean,
    stretchToFill: Boolean = false,
    centerSelectedTab: Boolean = false,
    dragSelectionEnabled: Boolean = false,
    onSelectionChange: (T) -> Unit,
) {
    val tabColors = resolveAppMiuixSegmentedColors(colors)
    val nativeStyle = isMiuixNonGlassEnabled()
    val scheme = MiuixTheme.colorScheme
    val itemClip = Modifier.squircleClip(cornerRadius)
    val itemBorder = Modifier.squircleBorder(width = 1.dp, color = scheme.outline, cornerRadius = cornerRadius)
    // Only native Miuix tabs with continuous pager motion follow the indicator's color progress.
    val pagerPositionProvider = if (nativeStyle) indicatorPositionProvider else null
    val density = LocalDensity.current
    val scrollState = rememberScrollState()
    val motionEnabled = com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current
    // 非玻璃 Miuix 的离散选择直接切换背景；连续位置仍由页面 Pager 提供。
    // 玻璃内的原生控件保留原有弹簧与按压反馈。
    val animatedPosition = if (nativeStyle) null else animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = if (!motionEnabled || indicatorPositionProvider != null) snap() else spring(),
        label = "miuixTabPosition",
    )
    val indication = if (nativeStyle) null else androidx.compose.foundation.LocalIndication.current
    val inactiveBackground = if (nativeStyle) scheme.surface else if (shouldUseOpaqueMiuixTabBackdrop(true, LocalImmersiveTopChromeActive.current)) {
        AppSurfaceTokens.groupedListContainer()
    } else Color.Transparent
    BoxWithConstraints(
        modifier = modifier
            .then(if (fixedItemWidth != null) {
                Modifier.width(fixedItemWidth * options.size + containerHorizontalPadding * 2)
            } else Modifier.fillMaxWidth())
            .height(height),
        contentAlignment = if (centerContent) Alignment.Center else Alignment.CenterStart,
    ) {
        val padding = minOf(containerHorizontalPadding, maxWidth / 2)
        val gap = when {
            fixedItemWidth != null -> 0.dp
            nativeStyle -> MIUIX_NON_GLASS_TAB_ITEM_SPACING_DP.dp
            else -> AppSpacingTokens.Small
        }
        val readableWidths = measuredItemWidths.map { maxOf(it, fixedItemWidth ?: 0.dp) }
        val preferredWidths = if (equalizeItemWidths) {
            List(options.size) { readableWidths.maxOrNull() ?: 48.dp }
        } else readableWidths
        val availableWidth = (maxWidth - padding * 2 - gap * (options.size - 1)).coerceAtLeast(0.dp)
        val equalSlotWidth = availableWidth / options.size
        // A constrained detail toolbar can be narrower than two readable labels.
        // Keep the labels intact and scroll instead of silently ellipsizing them.
        val needsScroll = scrollable || preferredWidths.any { it > equalSlotWidth }
        // 默认逐项定宽；仅调用方显式要求等分时才铺满容器，不让短标签被最长标签撑大。
        val widths = if ((nativeStyle && !stretchToFill) || needsScroll) preferredWidths else List(options.size) { equalSlotWidth }
        val lefts = remember(widths, padding, gap) {
            var left = padding
            widths.map { width -> left.also { left += width + gap } }
        }
        val contentWidth = widths.fold(padding * 2 + gap * (options.size - 1)) { total, width -> total + width }
        val viewportWidth = minOf(contentWidth, maxWidth)
        // 仅在内容实际超出视口时启用 horizontalScroll；若未溢出（scrollState.maxValue == 0）
        // 仍挂接 horizontalScroll，横滑会被当作边界未消费位移通过 NestedScroll 冒泡，
        // 误触发视频详情页的自由跟手返回（缩放闪屏）。
        val canScrollHorizontally = shouldEnableMiuixNonGlassTabHorizontalScroll(
            needsScroll = needsScroll,
            contentWidthDp = contentWidth.value,
            maxWidthDp = maxWidth.value,
        )
        if (canScrollHorizontally) {
            LaunchedEffect(scrollState, selectedIndex, widths, lefts, motionEnabled, density, centerSelectedTab) {
                val left = with(density) { lefts[selectedIndex].roundToPx() }
                val right = left + with(density) { widths[selectedIndex].roundToPx() }
                // 横向布局写入滚动范围和视口。只在定位协程订阅，测量不会让标签重新组合。
                snapshotFlow { scrollState.maxValue to scrollState.viewportSize }
                    .filter { (maxScroll, viewport) -> maxScroll != Int.MAX_VALUE && viewport > 0 }
                    .collectLatest { (maxScroll, viewport) ->
                        val offset = scrollState.value
                        val target = when {
                            centerSelectedTab -> left + (right - left) / 2 - viewport / 2
                            right - left >= viewport -> left
                            left < offset -> left
                            right > offset + viewport -> right - viewport
                            else -> offset
                        }.coerceIn(0, maxScroll)
                        if (target != offset) {
                            if (motionEnabled) scrollState.animateScrollTo(target) else scrollState.scrollTo(target)
                        }
                    }
            }
        }
        val indicatorLefts = remember(lefts) { lefts.map { it.value } }
        val indicatorWidths = remember(widths) { widths.map { it.value } }
        val layoutDirection = LocalLayoutDirection.current
        val latestOptions by rememberUpdatedState(options)
        val latestSelectedIndex by rememberUpdatedState(selectedIndex)
        val latestOnSelectionChange by rememberUpdatedState(onSelectionChange)
        val tabLeftsPx = remember(lefts, density) { with(density) { lefts.map { it.toPx() } } }
        val tabWidthsPx = remember(widths, density) { with(density) { widths.map { it.toPx() } } }
        val dragSelectModifier = if (dragSelectionEnabled && nativeStyle && enabled && !canScrollHorizontally && options.size > 1) {
            Modifier.pointerInput(tabLeftsPx, tabWidthsPx, layoutDirection) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val slop = viewConfiguration.touchSlop
                    var totalDx = 0f
                    var totalDy = 0f
                    var dragging = false
                    var lastDispatchedIndex = latestSelectedIndex
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (dragging) change.consume()
                            break
                        }
                        val delta = change.positionChangeIgnoreConsumed()
                        if (!dragging) {
                            totalDx += delta.x
                            totalDy += delta.y
                            val absX = abs(totalDx)
                            val absY = abs(totalDy)
                            if (absY > slop && absY >= absX) {
                                // 纵向及斜向滑动让出给外层列表/下拉手势。
                                break
                            }
                            if (shouldEngageMiuixNonGlassTabDrag(totalDx, totalDy, slop)) {
                                dragging = true
                            }
                        }
                        if (dragging) {
                            change.consume()
                            val localX = if (layoutDirection == LayoutDirection.Rtl) {
                                size.width - change.position.x
                            } else {
                                change.position.x
                            }
                            val targetIndex = resolveMiuixNonGlassDraggedTabIndex(
                                pointerX = localX,
                                tabLeftsPx = tabLeftsPx,
                                tabWidthsPx = tabWidthsPx,
                            )
                            if (targetIndex in latestOptions.indices && targetIndex != lastDispatchedIndex) {
                                lastDispatchedIndex = targetIndex
                                latestOnSelectionChange(latestOptions[targetIndex].value)
                            }
                        }
                    }
                }
            }
        } else Modifier
        Box(
            modifier = Modifier
                // 放得下时整组居中；溢出时视口靠起始边，保留逐项宽度与横向滚动。
                .align(if (centerContent && contentWidth <= maxWidth) Alignment.Center else Alignment.CenterStart)
                .width(viewportWidth)
                .height(height)
                // 独立标签只裁剪各自轮廓；滚动视口保留矩形边界，避免边缘标签被二次切圆。
                // 连续分段轨道与玻璃内的原生控件保留原有容器轮廓。
                .then(if (nativeStyle && !drawTrack) Modifier else itemClip)
                .background(if (drawTrack) tabColors.backgroundColor else Color.Transparent)
                .then(if (canScrollHorizontally) Modifier.horizontalScroll(scrollState, enabled = true) else Modifier)
                .then(dragSelectModifier)
                .selectableGroup()
                .semantics { collectionInfo = CollectionInfo(1, options.size) },
        ) {
            Row(
                modifier = Modifier.height(height).padding(horizontal = padding),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                widths.forEach { width ->
                    Box(
                        Modifier
                            .width(width)
                            .height(height)
                            .adaptiveSquircleBackground(inactiveBackground, cornerRadius),
                    )
                }
            }
            Box(
                Modifier
                    .tabIndicatorBounds {
                        resolveElasticTabIndicatorBounds(
                            position = indicatorPositionProvider?.invoke()
                                ?: animatedPosition?.value
                                ?: selectedIndex.toFloat(),
                            tabLeftsDp = indicatorLefts,
                            tabWidthsDp = indicatorWidths,
                            contentWidthsDp = indicatorWidths,
                            matchContentSize = false,
                        )
                    }
                    .height(height)
                    .adaptiveSquircleBackground(tabColors.selectedBackgroundColor, cornerRadius),
            )
            Row(
                modifier = Modifier.height(height).padding(horizontal = padding),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                options.forEachIndexed { index, option ->
                    val selected = index == selectedIndex
                    val selectionProgress = pagerPositionProvider?.let { position ->
                        { (1f - abs(position() - index)).coerceIn(0f, 1f) }
                    }
                    Box(
                        modifier = Modifier
                            .width(widths[index])
                            .height(height)
                            .then(if (nativeStyle) Modifier else itemClip)
                            .then(if (nativeStyle && selectionProgress == null && !selected) itemBorder else Modifier)
                            .selectable(
                                selected = selected,
                                enabled = enabled,
                                role = Role.Tab,
                                interactionSource = null,
                                indication = indication,
                                onClick = { onSelectionChange(option.value) },
                            )
                            .semantics { collectionItemInfo = CollectionItemInfo(0, 1, index, 1) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selectionProgress != null) {
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .graphicsLayer { alpha = 1f - selectionProgress() }
                                    .then(itemBorder),
                            )
                        }
                        com.android.purebilibili.core.ui.components.AppBlurredNumericText(
                            text = option.label,
                            modifier = Modifier.padding(horizontal = 12.dp),
                            colorProducer = ColorProducer {
                                if (selectionProgress != null) {
                                    lerp(
                                        tabColors.contentColor,
                                        tabColors.selectedContentColor,
                                        selectionProgress(),
                                    )
                                } else if (selected) tabColors.selectedContentColor else tabColors.contentColor
                            },
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            style = labelStyle,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

internal fun shouldEnableMiuixNonGlassTabHorizontalScroll(
    needsScroll: Boolean,
    contentWidthDp: Float,
    maxWidthDp: Float,
): Boolean = needsScroll && contentWidthDp > maxWidthDp + 0.5f

internal fun shouldEngageMiuixNonGlassTabDrag(
    totalDx: Float,
    totalDy: Float,
    touchSlop: Float,
): Boolean {
    val slop = touchSlop.coerceAtLeast(0f)
    val absX = abs(totalDx)
    val absY = abs(totalDy)
    return absX > slop && absX > absY * 1.5f
}

internal fun resolveMiuixNonGlassDraggedTabIndex(
    pointerX: Float,
    tabLeftsPx: List<Float>,
    tabWidthsPx: List<Float>,
): Int {
    if (tabLeftsPx.isEmpty() || tabWidthsPx.size != tabLeftsPx.size) return 0
    if (pointerX <= tabLeftsPx.first()) return 0
    val lastIdx = tabLeftsPx.lastIndex
    if (pointerX >= tabLeftsPx[lastIdx] + tabWidthsPx[lastIdx]) return lastIdx
    var closestIndex = 0
    var closestDistance = Float.MAX_VALUE
    for (i in tabLeftsPx.indices) {
        val left = tabLeftsPx[i]
        val right = left + tabWidthsPx[i]
        if (pointerX in left..right) return i
        val center = left + tabWidthsPx[i] * 0.5f
        val distance = abs(pointerX - center)
        if (distance < closestDistance) {
            closestDistance = distance
            closestIndex = i
        }
    }
    return closestIndex
}
