package com.android.purebilibili.core.ui.renderer.material3

import com.android.purebilibili.core.ui.AppContentColors

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appHorizontalScroll as horizontalScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.Tab
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.components.AppTabRowIndicatorPresentation
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppSegmentedControlColors
import com.android.purebilibili.core.ui.components.AppPrimaryScrollableTabRow
import com.android.purebilibili.core.ui.components.AppPrimaryTabRow
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.ui.resolveAppSegmentedControlSlotLayout
import com.android.purebilibili.core.ui.resolveMaterial3SegmentMotionEnabled
import com.android.purebilibili.core.ui.resolveMaterial3SegmentPressScale
import com.android.purebilibili.core.ui.components.resolveAppSegmentedLabelFontSize
import com.android.purebilibili.core.ui.components.resolveAppSegmentedSelectionIndex
import com.android.purebilibili.core.ui.components.resolveAppTabSlotGeometry
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter

@Composable
internal fun <T> AppMaterial3SegmentedControl(
    options: List<AppSegmentOption<T>>,
    selectedValue: T,
    enabled: Boolean,
    colors: AppSegmentedControlColors,
    modifier: Modifier,
    height: Dp? = null,
    itemWidth: Dp? = null,
    labelFontSize: TextUnit = TextUnit.Unspecified,
    containerHorizontalPadding: Dp = 0.dp,
    onSelectionChange: (T) -> Unit,
) {
    val longestLabelLength = remember(options) {
        options.maxOfOrNull { it.label.length } ?: 0
    }
    val resolvedLabelFontSize = if (labelFontSize.isSpecified) labelFontSize else resolveAppSegmentedLabelFontSize(
        MaterialTheme.typography.labelLarge.fontSize, options.size, longestLabelLength
    )
    val labelStyle = MaterialTheme.typography.labelLarge.copy(
        fontSize = resolvedLabelFontSize,
        fontWeight = FontWeight.SemiBold,
    )
    val segmentedContentPadding = SegmentedButtonDefaults.ContentPadding
    val layoutDirection = LocalLayoutDirection.current
    val horizontalLabelPadding =
        segmentedContentPadding.calculateStartPadding(layoutDirection) +
            segmentedContentPadding.calculateEndPadding(layoutDirection)
    // Material 3 reserves the icon slot even when the optional check icon is omitted.
    val iconSlotWidth = SegmentedButtonDefaults.IconSize + 8.dp
    val showsCheckIcon = itemWidth == null && options.size <= 3
    val iconAllowance = if (showsCheckIcon) iconSlotWidth else iconSlotWidth / 2
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val measuredItemWidths = remember(
        options, labelStyle, textMeasurer, density, horizontalLabelPadding, iconAllowance,
    ) {
        options.map { option ->
            with(density) {
                val labelWidthPx = textMeasurer.measure(
                    text = option.label,
                    style = labelStyle,
                    maxLines = 1,
                    softWrap = false,
                ).size.width
                labelWidthPx.toDp() + horizontalLabelPadding + iconAllowance
            }
        }
    }
    val requiredItemWidth = measuredItemWidths.maxOrNull() ?: 0.dp
    val fixedShellItemWidth = itemWidth?.let { maxOf(it, requiredItemWidth) }
    val scrollState = rememberScrollState()
    val motionEnabled = resolveMaterial3SegmentMotionEnabled(
        componentMotionEnabled = com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current,
        systemReduceMotion = LocalSystemReduceMotion.current,
    )
    val selectedIndex = resolveAppSegmentedSelectionIndex(options, selectedValue)
    BoxWithConstraints(
        modifier = if (itemWidth != null) {
            modifier.width(fixedShellItemWidth!! * options.size + containerHorizontalPadding * 2)
        } else modifier.fillMaxWidth(),
    ) {
        val itemOverlap = if (itemWidth != null) 0.dp else SegmentedButtonDefaults.BorderWidth
        val slotSpacing = -itemOverlap
        val layout = resolveAppSegmentedControlSlotLayout(
            optionCount = options.size,
            maxWidth = maxWidth,
            containerHorizontalPadding = containerHorizontalPadding,
            fixedItemWidth = itemWidth,
            measuredItemWidths = measuredItemWidths,
            itemSpacing = slotSpacing,
        )
        LaunchedEffect(
            selectedIndex, layout.itemWidth, layout.horizontalPadding, layout.scrollable,
            slotSpacing, motionEnabled, density,
        ) {
            if (!layout.scrollable) return@LaunchedEffect
            snapshotFlow { scrollState.maxValue to scrollState.viewportSize }
                .filter { (maxScroll, viewport) -> maxScroll != Int.MAX_VALUE && viewport > 0 }
                .collectLatest { (maxScroll, viewport) ->
                    val left = with(density) {
                        (
                            layout.horizontalPadding +
                                (layout.itemWidth + slotSpacing) * selectedIndex
                            ).roundToPx()
                    }
                    val right = left + with(density) { layout.itemWidth.roundToPx() }
                    val offset = scrollState.value
                    val target = when {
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
        Box(
            modifier = Modifier
                .width(layout.viewportWidth)
                .then(if (height != null) Modifier.height(height) else Modifier)
                .horizontalScroll(scrollState, enabled = layout.scrollable),
        ) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .width(layout.contentWidth)
                    .padding(horizontal = layout.horizontalPadding)
                    .then(if (height != null) Modifier.height(height) else Modifier),
                space = itemOverlap,
            ) {
                val colorSpec = remember(motionEnabled) {
                    if (motionEnabled) {
                        AppMotionTokens.resolveStandardSpec<Color>(AppUiStyle.MATERIAL3)
                    } else {
                        snap()
                    }
                }
                val pressSpec = remember(motionEnabled) {
                    if (motionEnabled) {
                        AppMotionTokens.resolveSpatialStandardSpec<Float>(AppUiStyle.MATERIAL3)
                    } else {
                        snap()
                    }
                }
                options.forEachIndexed { index, option ->
                    val selected = option.value == selectedValue
                    val interactionSource = remember { MutableInteractionSource() }
                    val isPressed by interactionSource.collectIsPressedAsState()
                    val animatedContainerColor by animateColorAsState(
                        targetValue = if (selected) colors.activeContainerColor else Color.Transparent,
                        animationSpec = colorSpec,
                        label = "md3SegmentedContainer",
                    )
                    val animatedContentColor by animateColorAsState(
                        targetValue = if (selected) colors.activeContentColor else colors.inactiveContentColor,
                        animationSpec = colorSpec,
                        label = "md3SegmentedContent",
                    )
                    val pressScaleState = animateFloatAsState(
                        targetValue = resolveMaterial3SegmentPressScale(
                            enabled = enabled,
                            pressed = isPressed,
                            motionEnabled = motionEnabled,
                        ),
                        animationSpec = pressSpec,
                        label = "md3SegmentedPressScale",
                    )
                    SegmentedButton(
                        selected = selected,
                        onClick = { onSelectionChange(option.value) },
                        enabled = enabled,
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = animatedContainerColor,
                            activeContentColor = animatedContentColor,
                            inactiveContainerColor = animatedContainerColor,
                            inactiveContentColor = animatedContentColor,
                            disabledActiveContainerColor = colors.activeContainerColor.copy(alpha = 0.35f),
                            disabledActiveContentColor = colors.activeContentColor.copy(alpha = 0.55f),
                            disabledInactiveContainerColor = Color.Transparent,
                            disabledInactiveContentColor = colors.inactiveContentColor.copy(alpha = 0.45f),
                        ),
                        border = SegmentedButtonDefaults.borderStroke(color = MaterialTheme.colorScheme.outline),
                        interactionSource = interactionSource,
                        modifier = Modifier.weight(1f)
                            .then(if (height != null) Modifier.height(height) else Modifier),
                        contentPadding = segmentedContentPadding,
                        icon = {
                            if (showsCheckIcon) {
                                SegmentedButtonDefaults.Icon(active = selected)
                            }
                        },
                    ) {
                        com.android.purebilibili.core.ui.components.AppBlurredNumericText(
                            text = option.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = labelStyle,
                            modifier = Modifier.graphicsLayer {
                                val scale = pressScaleState.value
                                scaleX = scale
                                scaleY = scale
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun <T> AppMaterial3TabRow(
    options: List<AppSegmentOption<T>>,
    selectedValue: T,
    enabled: Boolean,
    scrollable: Boolean,
    centerContent: Boolean = false,
    minTabWidth: Dp,
    modifier: Modifier,
    allowLabelOverflow: Boolean = false,
    indicatorPresentation: AppTabRowIndicatorPresentation = AppTabRowIndicatorPresentation.UNDERLINE,
    indicatorPositionProvider: (() -> Float)? = null,
    height: Dp? = null,
    fixedItemWidth: Dp? = null,
    labelFontSize: TextUnit = TextUnit.Unspecified,
    containerHorizontalPadding: Dp = 0.dp,
    centerSelectedTab: Boolean = false,
    onSelectionChange: (T) -> Unit,
) {
    val selectedIndex = resolveAppSegmentedSelectionIndex(options, selectedValue)
    // Tabs are navigation labels, so adding categories must not shrink their text.
    // Use the same theme size for the pill, underline, and width measurement paths.
    val labelStyle = if (labelFontSize.isSpecified) {
        MaterialTheme.typography.titleMedium.copy(fontSize = labelFontSize)
    } else MaterialTheme.typography.titleMedium
    if (indicatorPresentation == AppTabRowIndicatorPresentation.TONAL_PILL) {
        AppTonalPillTabRow(
            options = options,
            selectedValue = selectedValue,
            onSelectionChange = onSelectionChange,
            modifier = if (centerContent) modifier.wrapContentWidth(Alignment.CenterHorizontally) else modifier,
            enabled = enabled,
            scrollable = scrollable,
            height = height ?: resolveTonalPillTabDefaultHeight(),
            labelFontSize = labelStyle.fontSize,
            fixedItemWidth = fixedItemWidth,
            containerHorizontalPadding = containerHorizontalPadding,
            indicatorPositionProvider = indicatorPositionProvider,
            centerSelectedTab = centerSelectedTab,
        )
        return
    }
    // Only native MD3 underlines need label geometry. Glass pills and Miuix keep
    // their own sizing; equal-width hit targets and Tab layout stay unchanged.
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelSizes = remember(options, textMeasurer, labelStyle) {
        val medium = labelStyle.copy(fontWeight = FontWeight.Medium)
        val bold = labelStyle.copy(fontWeight = FontWeight.SemiBold)
        fun measure(text: String): IntSize {
            val normal = textMeasurer.measure(text, style = medium, maxLines = 1, softWrap = false).size
            val selected = textMeasurer.measure(text, style = bold, maxLines = 1, softWrap = false).size
            return IntSize(maxOf(normal.width, selected.width), maxOf(normal.height, selected.height))
        }
        options.map { option ->
            val seed = option.measurementLabel ?: option.label
            val reserved = measure(seed)
            if (option.fixedMeasurementLabelWidth || seed == option.label) reserved else {
                val visible = measure(option.label)
                IntSize(maxOf(visible.width, reserved.width), maxOf(visible.height, reserved.height))
            }
        }
    }
    val labelContentWidths = remember(labelSizes, density) {
        with(density) { labelSizes.map { it.width.toDp() } }
    }
    val measuredTabItemWidths = labelContentWidths.map { labelWidth ->
        maxOf(AppChromeSizeTokens.MinimumTouchTarget, labelWidth + 32.dp)
    }
    val labelContentHeight = with(density) { labelSizes.maxOfOrNull { it.height }?.toDp() }
    val effectiveTabHeight = height?.let { requestedHeight ->
        labelContentHeight?.let { maxOf(requestedHeight, it + 16.dp) } ?: requestedHeight
    }
    val effectiveAllowLabelOverflow = allowLabelOverflow && density.fontScale <= 1.15f
    val tabs: @Composable (Dp?) -> Unit = { slotWidth ->
        options.forEachIndexed { index, option ->
            val selected = option.value == selectedValue
            val reservedWidth = slotWidth ?: measuredTabItemWidths[index].takeIf {
                scrollable && option.measurementLabel != null
            }
            // Keep Tab's `text =` slot so TabRow can subtract HorizontalTextPadding
            // when sizing the underline. Overflow the 16.dp padding instead of
            // ellipsizing 直播间 / UP主 / 默认排序 when many tabs share one row.
            // TabRow's default contentColor is primary for every tab; pin the M3
            // standard so only the selected label carries the theme color.
            Tab(
                selected = selected,
                onClick = { onSelectionChange(option.value) },
                enabled = enabled,
                modifier = Modifier
                    .then(if (reservedWidth != null) Modifier.width(reservedWidth).clipToBounds() else Modifier)
                    .then(if (effectiveTabHeight != null) Modifier.height(effectiveTabHeight) else Modifier),
                selectedContentColor = AppContentColors.link(),
                unselectedContentColor = AppContentColors.secondaryText(),
                text = {
                    com.android.purebilibili.core.ui.components.AppBlurredNumericText(
                        text = option.label,
                        modifier = Modifier.then(
                            if (effectiveAllowLabelOverflow) {
                                Modifier.wrapContentWidth(
                                    align = Alignment.CenterHorizontally,
                                    unbounded = true,
                                )
                            } else {
                                Modifier
                            }
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = if (effectiveAllowLabelOverflow) {
                            TextOverflow.Visible
                        } else {
                            TextOverflow.Ellipsis
                        },
                        style = labelStyle,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    )
                },
            )
        }
    }
    if (fixedItemWidth != null) {
        val fixedShellItemWidth = maxOf(
            fixedItemWidth,
            measuredTabItemWidths.maxOrNull() ?: 0.dp,
        )
        BoxWithConstraints(
            modifier = modifier.width(fixedShellItemWidth * options.size + containerHorizontalPadding * 2),
            contentAlignment = if (centerContent) Alignment.Center else Alignment.CenterStart,
        ) {
            val slotLayout = resolveAppSegmentedControlSlotLayout(
                optionCount = options.size,
                maxWidth = maxWidth,
                containerHorizontalPadding = containerHorizontalPadding,
                fixedItemWidth = fixedItemWidth,
                measuredItemWidths = measuredTabItemWidths,
                itemSpacing = 0.dp,
            )
            val effectiveScrollable = scrollable || slotLayout.scrollable
            val geometry = resolveAppTabSlotGeometry(
                options.size, slotLayout.itemWidth, containerHorizontalPadding, maxWidth, effectiveScrollable,
            )
            if (effectiveScrollable) {
                AppPrimaryScrollableTabRow(
                    selectedTabIndex = selectedIndex,
                    modifier = Modifier.width(geometry.containerWidth),
                    containerColor = Color.Transparent,
                    edgePadding = geometry.horizontalPadding,
                    minTabWidth = geometry.itemWidth,
                    indicatorPositionProvider = indicatorPositionProvider,
                    labelContentWidths = labelContentWidths,
                    labelContentHeight = labelContentHeight,
                    tabs = { tabs(geometry.itemWidth) },
                )
            } else {
                AppPrimaryTabRow(
                    selectedTabIndex = selectedIndex,
                    modifier = Modifier.width(geometry.containerWidth).padding(horizontal = geometry.horizontalPadding),
                    containerColor = Color.Transparent,
                    indicatorPositionProvider = indicatorPositionProvider,
                    labelContentWidths = labelContentWidths,
                    labelContentHeight = labelContentHeight,
                    tabs = { tabs(geometry.itemWidth) },
                )
            }
        }
    } else if (scrollable) {
        val contentWidth = labelContentWidths.fold(containerHorizontalPadding * 2) { width, labelWidth ->
            width + maxOf(minTabWidth, labelWidth + 32.dp)
        }
        BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
            AppPrimaryScrollableTabRow(
                selectedTabIndex = selectedIndex,
                modifier = if (centerContent) Modifier.width(minOf(contentWidth, maxWidth)) else Modifier.fillMaxWidth(),
                containerColor = Color.Transparent,
                edgePadding = containerHorizontalPadding,
                minTabWidth = minTabWidth,
                indicatorPositionProvider = indicatorPositionProvider,
                labelContentWidths = labelContentWidths,
                labelContentHeight = labelContentHeight,
                tabs = { tabs(null) },
            )
        }
    } else {
        BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
            val slotLayout = resolveAppSegmentedControlSlotLayout(
                optionCount = options.size,
                maxWidth = maxWidth,
                containerHorizontalPadding = containerHorizontalPadding,
                fixedItemWidth = null,
                measuredItemWidths = measuredTabItemWidths,
                itemSpacing = 0.dp,
            )
            if (slotLayout.scrollable) {
                AppPrimaryScrollableTabRow(
                    selectedTabIndex = selectedIndex,
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = Color.Transparent,
                    edgePadding = slotLayout.horizontalPadding,
                    minTabWidth = slotLayout.itemWidth,
                    indicatorPositionProvider = indicatorPositionProvider,
                    labelContentWidths = labelContentWidths,
                    labelContentHeight = labelContentHeight,
                    tabs = { tabs(slotLayout.itemWidth) },
                )
            } else {
                AppPrimaryTabRow(
                    selectedTabIndex = selectedIndex,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = slotLayout.horizontalPadding),
                    containerColor = Color.Transparent,
                    indicatorPositionProvider = indicatorPositionProvider,
                    labelContentWidths = labelContentWidths,
                    labelContentHeight = labelContentHeight,
                    tabs = { tabs(null) },
                )
            }
        }
    }
}
