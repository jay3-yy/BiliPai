package com.android.purebilibili.core.ui.renderer.material3

import com.android.purebilibili.core.ui.components.ElasticTabIndicatorBounds
import com.android.purebilibili.core.ui.components.tabIndicatorBounds
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import com.android.purebilibili.core.ui.components.appHorizontalScroll as horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.ui.AppInteractionColors
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppExactTouchTargets
import com.android.purebilibili.core.ui.components.resolveElasticTabIndicatorBounds
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.ui.resolveMaterial3SegmentMotionEnabled
import com.android.purebilibili.core.ui.resolveMaterial3SegmentPressScale

/**
 * 原生 MD3 胶囊标签。默认选中态与原生底栏共用主色配对，未选中项使用次要文字色。
 * [indicatorPositionProvider] 优先跟随 Pager，其他入口按选中索引移动指示器。
 */
@Composable
fun <T> AppTonalPillTabRow(
    options: List<AppSegmentOption<T>>,
    selectedValue: T,
    onSelectionChange: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    scrollable: Boolean = false,
    height: Dp = resolveTonalPillTabDefaultHeight(),
    labelFontSize: TextUnit = TextUnit.Unspecified,
    fixedItemWidth: Dp? = null,
    containerHorizontalPadding: Dp = 0.dp,
    scrollState: ScrollState? = null,
    selectedContainerColor: androidx.compose.ui.graphics.Color? = null,
    selectedContentColor: androidx.compose.ui.graphics.Color? = null,
    unselectedContentColor: androidx.compose.ui.graphics.Color? = null,
    indicatorPositionProvider: (() -> Float)? = null,
    centerSelectedTab: Boolean = false,
) {
    if (options.isEmpty()) return
    val selectedIndex = options.indexOfFirst { it.value == selectedValue }.coerceAtLeast(0)
    val scheme = MaterialTheme.colorScheme
    val selection = if (!LocalAppThemeConfig.current.liquidGlassEnabled) {
        AppInteractionColors.rememberMaterialNavigationSelection()
    } else null
    val density = LocalDensity.current
    val resolvedFontSize = if (labelFontSize.isSpecified) {
        labelFontSize
    } else {
        resolveTonalPillTabDefaultLabelFontSize()
    }
    val rowScrollState = scrollState ?: rememberScrollState()
    // Resolve inherited typography before measuring, just as Text does when rendering.
    val textStyle = LocalTextStyle.current.merge(
        TextStyle(
            fontSize = resolvedFontSize,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0f.sp,
        )
    )

    val textMeasurer = rememberTextMeasurer()
    val measuredItemSizes: List<androidx.compose.ui.unit.IntSize> = remember(options, textStyle, density, textMeasurer) {
        options.map { option ->
            val measurementLabel = option.measurementLabel
            val labelForWidth = if (option.fixedMeasurementLabelWidth) {
                measurementLabel ?: option.label
            } else option.label
            val primarySize = textMeasurer.measure(
                labelForWidth, style = textStyle, maxLines = 1, softWrap = false,
            ).size
            val measurementSize = measurementLabel
                ?.takeIf { it != labelForWidth }
                ?.let { candidate ->
                    textMeasurer.measure(
                        candidate, style = textStyle, maxLines = 1, softWrap = false,
                    ).size
                }
            androidx.compose.ui.unit.IntSize(
                width = maxOf(primarySize.width, measurementSize?.width ?: 0),
                height = maxOf(primarySize.height, measurementSize?.height ?: 0),
            )
        }
    }
    val measuredItemWidths: List<Dp> = remember(measuredItemSizes, density) {
        with(density) {
            val paddingPx = resolveTonalPillTabItemHorizontalPadding().roundToPx()
            measuredItemSizes.map { (it.width + paddingPx * 2).toDp() }
        }
    }
    val effectiveHeight = remember(height, measuredItemSizes, density) {
        val textHeightDp = with(density) { (measuredItemSizes.maxOfOrNull { it.height } ?: 0).toDp() }
        maxOf(height, textHeightDp + 12.dp)
    }
    val requiredItemWidth = measuredItemWidths.maxOrNull() ?: 0.dp
    val fixedShellItemWidth = fixedItemWidth?.let { maxOf(it, requiredItemWidth) }

    val animatedPosition = animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = if (!com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current ||
            indicatorPositionProvider != null) snap() else spring(),
        label = "tonalPillTabPosition",
    )

    val pillColor = selectedContainerColor ?: selection?.backgroundColor ?: scheme.secondaryContainer
    val pillShape = RoundedCornerShape(resolveTonalPillTabCornerRadius())
    val motionEnabled = com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current
    AppExactTouchTargets {
        BoxWithConstraints(
            modifier = modifier
                .then(if (fixedShellItemWidth != null) {
                    Modifier.width(fixedShellItemWidth * options.size + containerHorizontalPadding * 2)
                } else if (scrollable) Modifier.widthIn(max = LocalConfigurationMaxWidth()) else Modifier.fillMaxWidth())
                .height(effectiveHeight),
        ) {
            val layout = resolveTonalPillTabLayout(
                optionCount = options.size,
                maxWidth = maxWidth,
                containerHorizontalPadding = containerHorizontalPadding,
                fixedItemWidth = fixedItemWidth,
                measuredItemWidths = measuredItemWidths,
                requestedScrollable = scrollable,
            )
            val effectiveScrollable = layout.scrollable
            val padding = minOf(containerHorizontalPadding, maxWidth / 2)
            val widths = remember(options.size, layout.itemWidth) { List(options.size) { layout.itemWidth } }
            val lefts = remember(widths, padding) {
                var left = padding
                widths.map { width -> left.also { left += width } }
            }
            val indicatorLeftsDp = remember(lefts) { lefts.map { it.value } }
            val indicatorWidthsDp = remember(widths) { widths.map { it.value } }
            val contentWidth = layout.contentWidth
            val viewportWidth = minOf(contentWidth, maxWidth)
            LaunchedEffect(selectedIndex, lefts, widths, viewportWidth, motionEnabled, density, effectiveScrollable, centerSelectedTab) {
                if (effectiveScrollable) {
                    snapshotFlow { rowScrollState.maxValue }
                        .distinctUntilChanged()
                        .collect { maxScroll ->
                            val left = with(density) { lefts[selectedIndex].roundToPx() }
                            val right = left + with(density) { widths[selectedIndex].roundToPx() }
                            val viewport = with(density) { viewportWidth.roundToPx() }
                            val target = when {
                                centerSelectedTab -> left + (right - left) / 2 - viewport / 2
                                left < rowScrollState.value -> left
                                right > rowScrollState.value + viewport -> right - viewport
                                else -> rowScrollState.value
                            }.coerceIn(0, maxScroll)
                            if (motionEnabled) {
                                rowScrollState.animateScrollTo(target)
                            } else rowScrollState.scrollTo(target)
                        }
                }
            }
            Box(
                modifier = Modifier.width(viewportWidth).height(effectiveHeight)
                    .horizontalScroll(rowScrollState, enabled = effectiveScrollable)
                    .selectableGroup()
                    .semantics { collectionInfo = CollectionInfo(rowCount = 1, columnCount = options.size) },
            ) {
                Box(
                    modifier = Modifier.tabIndicatorBounds {
                        resolveElasticTabIndicatorBounds(
                            position = indicatorPositionProvider?.invoke() ?: animatedPosition.value,
                            tabLeftsDp = indicatorLeftsDp,
                            tabWidthsDp = indicatorWidthsDp,
                            contentWidthsDp = indicatorWidthsDp,
                            matchContentSize = false,
                        )
                    }.fillMaxHeight()
                        .clip(pillShape).background(pillColor),
                )
                Row(modifier = Modifier.height(effectiveHeight).padding(horizontal = padding)) {
                    options.forEachIndexed { index, option ->
                        TonalPillTabItem(
                            label = option.label,
                            selected = index == selectedIndex,
                            enabled = enabled,
                            labelColor = if (index == selectedIndex) {
                                selectedContentColor ?: selection?.contentColor ?: scheme.onSecondaryContainer
                            } else unselectedContentColor ?: com.android.purebilibili.core.ui.AppContentColors.secondaryText(),
                            textStyle = textStyle,
                            onClick = { onSelectionChange(option.value) },
                            modifier = Modifier
                                .width(widths[index])
                                .fillMaxHeight()
                                .semantics {
                                    collectionItemInfo = CollectionItemInfo(
                                        rowIndex = 0, rowSpan = 1, columnIndex = index, columnSpan = 1,
                                    )
                                },
                        )
                    }
                }
            }
        }
    }
}

/** 窗口可用宽度上限，避免窄分屏下滚动行超出当前窗口。 */
@Composable
private fun LocalConfigurationMaxWidth(): Dp {
    val windowWidthPx = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width
    val density = LocalDensity.current
    return if (windowWidthPx > 0) {
        with(density) { windowWidthPx.toDp() }
    } else {
        androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp
    }
}

@Composable
private fun TonalPillTabItem(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    labelColor: androidx.compose.ui.graphics.Color,
    textStyle: TextStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val motionEnabled = resolveMaterial3SegmentMotionEnabled(
        componentMotionEnabled = com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current,
        systemReduceMotion = LocalSystemReduceMotion.current,
    )
    val animatedLabelColor by animateColorAsState(
        targetValue = labelColor,
        animationSpec = if (motionEnabled) {
            AppMotionTokens.resolveStandardSpec<Color>(AppUiStyle.MATERIAL3)
        } else {
            snap()
        },
        label = "tonalPillTabLabelColor",
    )
    val pressScaleState = animateFloatAsState(
        targetValue = resolveMaterial3SegmentPressScale(
            enabled = enabled,
            pressed = isPressed,
            motionEnabled = motionEnabled,
        ),
        animationSpec = if (motionEnabled) {
            AppMotionTokens.resolveSpatialStandardSpec(AppUiStyle.MATERIAL3)
        } else {
            snap()
        },
        label = "tonalPillTabPressScale",
    )
    val labelPadding = Modifier.padding(horizontal = resolveTonalPillTabItemHorizontalPadding())
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(resolveTonalPillTabCornerRadius()))
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Tab,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        com.android.purebilibili.core.ui.components.AppBlurredNumericText(
            text = label,
            color = animatedLabelColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            style = textStyle,
            modifier = labelPadding.graphicsLayer {
                val scale = pressScaleState.value
                scaleX = scale
                scaleY = scale
            },
        )
    }
}
