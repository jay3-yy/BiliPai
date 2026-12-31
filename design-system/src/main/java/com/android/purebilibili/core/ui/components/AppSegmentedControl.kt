package com.android.purebilibili.core.ui.components

import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.LocalImmersiveTopChromeActive
import com.android.purebilibili.core.ui.rememberAppSegmentedControlPolicy
import com.android.purebilibili.core.ui.roundMatchedLiquidIndicatorHeightDp
import com.android.purebilibili.core.ui.renderer.material3.AppMaterial3SegmentedControl
import com.android.purebilibili.core.ui.renderer.material3.AppMaterial3TabRow
import com.android.purebilibili.core.ui.isMiuixNonGlassEnabled
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.renderer.miuix.AppMiuixSegmentedControl
import com.android.purebilibili.core.ui.renderer.miuix.AppMiuixTabRow

data class AppSegmentOption<T>(
    val value: T,
    val label: String,
    /** 下拉 / 弹窗里的补充说明；分段控件忽略该字段。 */
    val description: String? = null,
    /** Optional text used to reserve a slot for asynchronous labels. */
    val measurementLabel: String? = null,
    /** In native content-width tabs, measure this slot from the reservation alone. */
    val fixedMeasurementLabelWidth: Boolean = false,
)

/**
 * MD3 非玻璃 Tab 行的指示器形态:下划线(PiliPlus 首页/视频详情)或
 * tonal 胶囊(PiliPlus 搜索页)。MIUIX 与液态玻璃分支不消费该参数。
 */
enum class AppTabRowIndicatorPresentation {
    UNDERLINE,
    TONAL_PILL,
}

enum class AppSegmentedChrome {
    LIQUID,
    NATIVE,
}

enum class AppSegmentedRenderer {
    MATERIAL3,
    MIUIX,
}

data class AppSegmentedControlColors(
    val outerContainerColor: Color,
    val activeContainerColor: Color,
    val activeContentColor: Color,
    val inactiveContentColor: Color,
)

data class AppMiuixSegmentedColors(
    val backgroundColor: Color,
    val contentColor: Color,
    val selectedBackgroundColor: Color,
    val selectedContentColor: Color,
)

data class AppLiquidSegmentedControlSpec(
    val itemWidthDp: Int,
    val heightDp: Int,
    val indicatorHeightDp: Int,
    val labelFontSizeSp: Int,
    val liquidGlassEffectsEnabled: Boolean,
    val tapPressRefractionEnabled: Boolean,
)

fun resolveAppSegmentedChrome(
    usesMaterialFallback: Boolean,
    nativeLiquidGlassEnabled: Boolean,
): AppSegmentedChrome = if (usesMaterialFallback && !nativeLiquidGlassEnabled) {
    AppSegmentedChrome.NATIVE
} else {
    AppSegmentedChrome.LIQUID
}

fun resolveAppSegmentedRenderer(usesNativeTabRow: Boolean): AppSegmentedRenderer =
    if (usesNativeTabRow) AppSegmentedRenderer.MIUIX else AppSegmentedRenderer.MATERIAL3

fun resolveAppSegmentedLabelFontSizeSp(
    optionCount: Int,
    longestLabelLength: Int,
): Float = when {
    optionCount >= 5 -> 12f
    optionCount >= 4 && longestLabelLength >= 3 -> 12f
    optionCount >= 4 -> 13f
    optionCount >= 3 && longestLabelLength >= 4 -> 13f
    longestLabelLength >= 7 -> 13f
    longestLabelLength >= 5 -> 14f
    else -> 15f
}

/** Preserve compact-label ratios while honoring the active theme and app font scale. */
fun resolveAppSegmentedLabelFontSize(
    themeLabelFontSize: androidx.compose.ui.unit.TextUnit,
    optionCount: Int,
    longestLabelLength: Int,
): androidx.compose.ui.unit.TextUnit =
    themeLabelFontSize * (resolveAppSegmentedLabelFontSizeSp(optionCount, longestLabelLength) / 15f)

fun shouldFillMaxWidthAppSegmentedControl(
    optionCount: Int,
    longestLabelLength: Int,
): Boolean = optionCount >= 2 || longestLabelLength >= 1

fun shouldUseCompactMiuixTabRow(
    optionCount: Int,
    scrollable: Boolean,
    compactWhenTwoOptions: Boolean,
): Boolean = optionCount == 2 && !scrollable && compactWhenTwoOptions

fun resolveCompactMiuixTabRowWidth(
    viewportWidth: Dp,
    minTabWidth: Dp,
    optionCount: Int,
    scrollable: Boolean,
): Dp = if (optionCount == 2 && !scrollable) minTabWidth * 2 else viewportWidth


internal data class AppTabSlotGeometry(
    val containerWidth: Dp,
    val itemWidth: Dp,
    val horizontalPadding: Dp,
)

/** Fixed slots shrink only when a non-scrollable viewport cannot contain them. */
internal fun resolveAppTabSlotGeometry(
    itemCount: Int,
    fixedItemWidth: Dp,
    containerHorizontalPadding: Dp,
    maxWidth: Dp,
    scrollable: Boolean,
): AppTabSlotGeometry {
    if (itemCount == 0) return AppTabSlotGeometry(0.dp, 0.dp, 0.dp)
    val width = minOf(fixedItemWidth * itemCount + containerHorizontalPadding * 2, maxWidth)
    val padding = minOf(containerHorizontalPadding, width / 2)
    val slot = if (scrollable) fixedItemWidth else {
        minOf(fixedItemWidth, ((width - padding * 2) / itemCount).coerceAtLeast(0.dp))
    }
    return AppTabSlotGeometry(width, slot, padding)
}
/** Glass-only slot breathing room. Native renderers retain their existing 12dp default. */
val LiquidGlassTabSlotHorizontalPadding: Dp = 10.dp

fun resolveLiquidGlassTabSlotHorizontalPadding(itemCount: Int): Dp =
    if (itemCount == 2) 16.dp else LiquidGlassTabSlotHorizontalPadding

internal fun resolveMeasuredTabMinWidth(
    requestedMinWidth: Dp,
    labelWidths: List<Dp>,
    horizontalPadding: Dp = 12.dp,
): Dp = maxOf(requestedMinWidth, (labelWidths.maxOrNull() ?: 0.dp) + horizontalPadding * 2)

/** Keeps the established liquid-glass sizing contract; measured widths are for Miuix non-glass. */
fun resolveLiquidGlassTabMinWidth(
    requestedMinWidth: Dp,
    labels: List<String>,
    allowLabelOverflow: Boolean,
): Dp {
    if (!allowLabelOverflow || labels.isEmpty()) return requestedMinWidth
    val estimatedWidth = labels.maxOfOrNull { label ->
        val textWidth = label.sumOf { char -> if (char.code in 0..127) 8 else 16 }
        textWidth + if (textWidth > 64) 28 else 24
    } ?: 0
    return maxOf(requestedMinWidth, estimatedWidth.coerceAtMost(320).dp)
}

/** Legacy liquid-glass compact sizing retained independently of non-glass measurement. */
private fun resolveLiquidGlassLabelContentMinWidth(labels: List<String>): Dp {
    if (labels.isEmpty()) return 0.dp
    val estimatedWidth = labels.maxOfOrNull { label ->
        val textWidth = label.sumOf { char -> if (char.code in 0..127) 8 else 16 }
        textWidth + if (textWidth > 64) 28 else 24
    } ?: 0
    return estimatedWidth.coerceIn(48, 320).dp
}

@Composable
fun rememberMeasuredTabMinWidth(
    requestedMinWidth: Dp,
    labels: List<String>,
    textStyle: androidx.compose.ui.text.TextStyle,
    horizontalPadding: Dp = 12.dp,
): Dp {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    return androidx.compose.runtime.remember(requestedMinWidth, labels, textStyle, horizontalPadding, density, measurer) {
        resolveMeasuredTabMinWidth(
            requestedMinWidth,
            labels.map { label ->
                with(density) {
                    measurer.measure(
                        androidx.compose.ui.text.AnnotatedString(label), textStyle, maxLines = 1,
                    ).size.width.toDp()
                }
            },
            horizontalPadding = horizontalPadding,
        )
    }
}

enum class MiuixNonGlassTabItemWidthMode {
    CONTENT,
    EQUAL_TO_LONGEST_LABEL,
}

internal fun shouldEqualizeMiuixNonGlassTabItems(
    widthMode: MiuixNonGlassTabItemWidthMode,
    isMiuixNonGlass: Boolean,
    optionCount: Int,
): Boolean = widthMode == MiuixNonGlassTabItemWidthMode.EQUAL_TO_LONGEST_LABEL &&
    isMiuixNonGlass &&
    optionCount > 1

/** Upstream Miuix TabRow itemSpacing. */
internal const val MIUIX_NON_GLASS_TAB_ITEM_SPACING_DP = 9

internal fun shouldStretchMiuixNonGlassTabRowToTrack(
    compact: Boolean,
    scrollable: Boolean,
    optionCount: Int,
): Boolean = compact && !scrollable && optionCount in 1..2

internal fun resolveEqualMiuixNonGlassTabItemWidth(
    longestLabelWidth: Dp,
    minTabWidth: Dp,
    horizontalContentPadding: Dp = AppSpacingTokens.Small,
): Dp = maxOf(
    AppChromeSizeTokens.MinimumTouchTarget,
    minTabWidth,
    longestLabelWidth + horizontalContentPadding * 2,
)

internal fun resolveMiuixTabMinWidth(
    requestedMinWidth: Dp,
    sharedMinWidth: Dp,
    contentSizedItems: Boolean,
): Dp = if (contentSizedItems) requestedMinWidth else sharedMinWidth

/**
 * PiliPlus scrollable underlines hug the label. Material's 90dp floor, and the
 * 48–96dp touch floors used by pill tabs, leave a wide gap between short labels.
 */
internal fun resolvePiliPlusScrollableUnderlineMinWidth(): Dp = 0.dp

fun resolveMiuixNonGlassContentTabItemWidths(
    labelWidths: List<Dp>,
    minTabWidth: Dp,
    maxTabWidth: Dp = 320.dp,
    horizontalContentPadding: Dp = 24.dp,
): List<Dp> = labelWidths.map { labelWidth ->
    (labelWidth + horizontalContentPadding).coerceIn(minTabWidth, maxOf(minTabWidth, maxTabWidth))
}

fun resolveAppLiquidSegmentedControlSpec(
    itemCount: Int,
    hasExternalBackdrop: Boolean,
    longestLabelLength: Int = 0,
): AppLiquidSegmentedControlSpec {
    // 液金分段控件为固定视觉形态，不随主题风格变化（历史实现固定使用 iOS 紧凑尺寸 44dp）。
    val liquidControlHeightDp = 44
    return AppLiquidSegmentedControlSpec(
        itemWidthDp = if (itemCount >= 4) 56 else 66,
        heightDp = liquidControlHeightDp,
        indicatorHeightDp = roundMatchedLiquidIndicatorHeightDp(liquidControlHeightDp.toFloat()),
        labelFontSizeSp = resolveAppSegmentedLabelFontSizeSp(
            optionCount = itemCount,
            longestLabelLength = longestLabelLength,
        ).toInt(),
        liquidGlassEffectsEnabled = hasExternalBackdrop,
        tapPressRefractionEnabled = false,
    )
}

fun resolveAppSegmentedLiquidGlassRequest(
    forceLiquidIndicator: Boolean,
    hasExternalBackdrop: Boolean,
): Boolean? = if (forceLiquidIndicator && hasExternalBackdrop) true else null

fun resolveAppSegmentedControlColors(
    usesMaterialColorTokens: Boolean,
    materialPrimaryContainer: Color,
    materialOnPrimaryContainer: Color,
    materialSurfaceContainerHigh: Color,
    materialOnSurfaceVariant: Color,
    miuixSecondaryContainer: Color,
    miuixOnSecondaryContainer: Color,
    miuixSurfaceContainerHigh: Color,
    miuixOnSurfaceVariantSummary: Color,
): AppSegmentedControlColors = if (usesMaterialColorTokens) {
    AppSegmentedControlColors(
        outerContainerColor = materialSurfaceContainerHigh,
        activeContainerColor = materialPrimaryContainer,
        activeContentColor = materialOnPrimaryContainer,
        inactiveContentColor = materialOnSurfaceVariant,
    )
} else {
    AppSegmentedControlColors(
        outerContainerColor = miuixSurfaceContainerHigh,
        activeContainerColor = miuixSecondaryContainer,
        activeContentColor = miuixOnSecondaryContainer,
        inactiveContentColor = miuixOnSurfaceVariantSummary,
    )
}

fun resolveAppMiuixSegmentedColors(
    colors: AppSegmentedControlColors,
): AppMiuixSegmentedColors = AppMiuixSegmentedColors(
    backgroundColor = colors.outerContainerColor,
    contentColor = colors.inactiveContentColor,
    selectedBackgroundColor = colors.activeContainerColor,
    selectedContentColor = colors.activeContentColor,
)

/** Only individual outlined items need opaque fills over scrolling chrome; the track stays clear. */
fun shouldUseOpaqueMiuixTabBackdrop(nonGlassMiuix: Boolean, immersiveTopChrome: Boolean): Boolean =
    nonGlassMiuix && immersiveTopChrome

fun resolveAppMiuixTabTrackColor(
    nonGlassMiuix: Boolean,
    trackColor: Color,
): Color = if (nonGlassMiuix) Color.Transparent else trackColor

fun resolveAppMiuixTabContentColor(
    nonGlassMiuix: Boolean,
    inactiveContentColor: Color,
    readableContentColor: Color,
): Color = if (nonGlassMiuix) readableContentColor else inactiveContentColor

fun <T> resolveAppSegmentedSelectionIndex(
    options: List<AppSegmentOption<T>>,
    selectedValue: T,
): Int {
    if (options.isEmpty()) return 0
    return options.indexOfFirst { it.value == selectedValue }.coerceAtLeast(0)
}

@Composable
fun <T> AppNativeSegmentedControl(
    options: List<AppSegmentOption<T>>,
    selectedValue: T,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    indicatorPositionProvider: (() -> Float)? = null,
    height: Dp? = null,
    itemWidth: Dp? = null,
    labelFontSize: TextUnit = TextUnit.Unspecified,
    containerHorizontalPadding: Dp = 0.dp,
    dragSelectionEnabled: Boolean = false,
    onSelectionChange: (T) -> Unit,
) {
    if (options.isEmpty()) return
    val policy = rememberAppSegmentedControlPolicy()
    val materialColors = MaterialTheme.colorScheme
    val isImmersiveTopChrome = LocalImmersiveTopChromeActive.current
    val isMiuixNonGlass = isMiuixNonGlassEnabled()
    val trackColor = if (isImmersiveTopChrome || isMiuixNonGlass) {
        Color.Transparent
    } else {
        AppSurfaceTokens.surfaceContainerHigh()
    }
    val activeCardColor = if (isMiuixNonGlass) AppSurfaceTokens.selectionContainer()
        else AppSurfaceTokens.primaryContainer()
    val activeTextColor = if (isMiuixNonGlass) com.android.purebilibili.core.ui.AppContentColors.accent()
        else AppSurfaceTokens.onPrimaryContainer()
    val inactiveTextColor = com.android.purebilibili.core.ui.AppContentColors.secondaryText()
    val colors = resolveAppSegmentedControlColors(
        usesMaterialColorTokens = policy.usesMaterialColorTokens,
        materialPrimaryContainer = materialColors.primaryContainer,
        materialOnPrimaryContainer = materialColors.onPrimaryContainer,
        materialSurfaceContainerHigh = materialColors.surfaceContainerHigh,
        materialOnSurfaceVariant = materialColors.onSurfaceVariant,
        miuixSecondaryContainer = activeCardColor,
        miuixOnSecondaryContainer = activeTextColor,
        miuixSurfaceContainerHigh = trackColor,
        miuixOnSurfaceVariantSummary = inactiveTextColor,
    )
    AppExactTouchTargets {
    when (resolveAppSegmentedRenderer(policy.usesNativeTabRow)) {
        AppSegmentedRenderer.MATERIAL3 -> AppMaterial3SegmentedControl(
            options = options,
            selectedValue = selectedValue,
            enabled = enabled,
            colors = colors,
            modifier = modifier,
            height = height,
            itemWidth = itemWidth,
            labelFontSize = labelFontSize,
            containerHorizontalPadding = containerHorizontalPadding,
            onSelectionChange = onSelectionChange,
        )
        AppSegmentedRenderer.MIUIX -> AppMiuixSegmentedControl(
            options = options,
            selectedValue = selectedValue,
            enabled = enabled,
            colors = colors,
            modifier = modifier,
            indicatorPositionProvider = indicatorPositionProvider,
            height = height,
            itemWidth = itemWidth,
            labelFontSize = labelFontSize,
            containerHorizontalPadding = containerHorizontalPadding,
            dragSelectionEnabled = dragSelectionEnabled,
            onSelectionChange = onSelectionChange,
        )
    }
    }
}

/**
 * Theme-adaptive page tabs. Material 3 renders a primary tab row; MIUIX renders
 * its native TabRow. Use this for sibling pages, and segmented buttons for
 * compact option selection inside a page.
 */
@Composable
fun <T> AppNativeTabRow(
    options: List<AppSegmentOption<T>>,
    selectedValue: T,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    centerContent: Boolean = com.android.purebilibili.core.ui.isMiuixNonGlassEnabled(),
    scrollable: Boolean = false,
    forceEqualWidth: Boolean = false,
    minTabWidth: Dp = 72.dp,
    compactMiuixWhenTwoOptions: Boolean = true,
    height: Dp? = null,
    fixedItemWidth: Dp? = null,
    labelFontSize: TextUnit = TextUnit.Unspecified,
    containerHorizontalPadding: Dp = 0.dp,
    allowLabelOverflow: Boolean = false,
    forceMaterial3: Boolean = false,
    indicatorPresentation: AppTabRowIndicatorPresentation = AppTabRowIndicatorPresentation.UNDERLINE,
    indicatorPositionProvider: (() -> Float)? = null,
    miuixNonGlassItemWidthMode: MiuixNonGlassTabItemWidthMode =
        MiuixNonGlassTabItemWidthMode.CONTENT,
    contentSizedMiuixNonGlassMaxItemWidth: Dp = 320.dp,
    // Miuix non-glass tabs keep their individual item surfaces, without adding
    // an extra full-width dock behind the items. Callers that intentionally own
    // a track (for example a liquid-glass rail) can still opt in explicitly.
    drawMiuixNonGlassTrack: Boolean = false,
    centerSelectedTab: Boolean = false,
    dragSelectionEnabled: Boolean = false,
    onSelectionChange: (T) -> Unit,
) {
    if (options.isEmpty()) return
    // This entry renders native controls even when the page also uses glass docks.
    // Label measurement and native slot spacing follow the renderer, not the glass switch.
    val nativeMiuix = !forceMaterial3 && LocalAppUiStyle.current == AppUiStyle.MIUIX
    val labels = androidx.compose.runtime.remember(options) { options.map { it.label } }
    val measurementLabels = androidx.compose.runtime.remember(options) {
        options.map { it.measurementLabel ?: it.label }
    }
    // 确定会滚动的内容宽度标签由原生渲染器逐项测量，无需先计算统一宽度。
    val useKnownScrollableMiuixContentWidths = nativeMiuix && !forceEqualWidth &&
        miuixNonGlassItemWidthMode == MiuixNonGlassTabItemWidthMode.CONTENT &&
        (scrollable || (fixedItemWidth == null && options.size > 3))
    val labelContentMinWidth = if (fixedItemWidth != null) {
        fixedItemWidth
    } else if (nativeMiuix && !useKnownScrollableMiuixContentWidths) {
        val defaultLabelStyle = top.yukonga.miuix.kmp.theme.MiuixTheme.textStyles.main.copy(
            fontSize = top.yukonga.miuix.kmp.theme.MiuixTheme.textStyles.body1.fontSize,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        )
        val labelStyle = if (labelFontSize.isSpecified) defaultLabelStyle.copy(fontSize = labelFontSize) else defaultLabelStyle
        rememberMeasuredTabMinWidth(
            requestedMinWidth = AppChromeSizeTokens.MinimumTouchTarget,
            labels = measurementLabels,
            textStyle = labelStyle,
        )
    } else AppChromeSizeTokens.MinimumTouchTarget
    val resolvedLabelContentMinWidth = fixedItemWidth ?: if (nativeMiuix) {
        labelContentMinWidth
    } else {
        resolveLiquidGlassLabelContentMinWidth(measurementLabels)
    }
    val readableMinTabWidth = fixedItemWidth ?: if (nativeMiuix) {
        maxOf(minTabWidth, labelContentMinWidth)
    } else {
        resolveLiquidGlassTabMinWidth(minTabWidth, measurementLabels, allowLabelOverflow)
    }
    val compactItemWidth = maxOf(minTabWidth, readableMinTabWidth, resolvedLabelContentMinWidth)
    val equalizeMiuixNonGlassItems = shouldEqualizeMiuixNonGlassTabItems(
        widthMode = miuixNonGlassItemWidthMode,
        isMiuixNonGlass = nativeMiuix,
        optionCount = options.size,
    )
    val effectiveScrollable = if (fixedItemWidth != null) scrollable && !forceEqualWidth else {
        !forceEqualWidth &&
            (equalizeMiuixNonGlassItems || scrollable || options.size > 3 ||
                (readableMinTabWidth > minTabWidth && options.size > 2))
    }
    // Ordinary Miuix rails own each item's surface and hit target. Upstream TabRow
    // uses one moving background with cached equal-width geometry instead.
    val useContentSizedMiuixItems = nativeMiuix &&
        miuixNonGlassItemWidthMode == MiuixNonGlassTabItemWidthMode.CONTENT &&
        effectiveScrollable
    val policy = rememberAppSegmentedControlPolicy()
    val materialColors = MaterialTheme.colorScheme
    val isImmersiveTopChrome = LocalImmersiveTopChromeActive.current
    val isMiuixNonGlass = isMiuixNonGlassEnabled()
    val trackColor = if (isImmersiveTopChrome || isMiuixNonGlass) {
        Color.Transparent
    } else {
        AppSurfaceTokens.surfaceContainerHigh()
    }
    val activeCardColor = if (isMiuixNonGlass) AppSurfaceTokens.selectionContainer()
        else AppSurfaceTokens.primaryContainer()
    val activeTextColor = if (isMiuixNonGlass) com.android.purebilibili.core.ui.AppContentColors.accent()
        else AppSurfaceTokens.onPrimaryContainer()
    val inactiveTextColor = com.android.purebilibili.core.ui.AppContentColors.secondaryText()
    val colors = resolveAppSegmentedControlColors(
        usesMaterialColorTokens = policy.usesMaterialColorTokens,
        materialPrimaryContainer = materialColors.primaryContainer,
        materialOnPrimaryContainer = materialColors.onPrimaryContainer,
        materialSurfaceContainerHigh = materialColors.surfaceContainerHigh,
        materialOnSurfaceVariant = materialColors.onSurfaceVariant,
        miuixSecondaryContainer = activeCardColor,
        miuixOnSecondaryContainer = activeTextColor,
        miuixSurfaceContainerHigh = trackColor,
        miuixOnSurfaceVariantSummary = inactiveTextColor,
    )
    val targetTabWidth = if (effectiveScrollable && !useContentSizedMiuixItems) {
        readableMinTabWidth
    } else {
        compactItemWidth
    }
    AppExactTouchTargets {
    when (if (forceMaterial3) AppSegmentedRenderer.MATERIAL3 else resolveAppSegmentedRenderer(policy.usesNativeTabRow)) {
        AppSegmentedRenderer.MATERIAL3 -> AppMaterial3TabRow(
            options = options,
            selectedValue = selectedValue,
            enabled = enabled,
            scrollable = effectiveScrollable,
            centerContent = centerContent,
            // MD3 underlines follow PiliPlus: each tab is as wide as its label.
            // Miuix keeps the touch/content floor above.
            minTabWidth = resolvePiliPlusScrollableUnderlineMinWidth(),
            allowLabelOverflow = allowLabelOverflow,
            indicatorPresentation = indicatorPresentation,
            indicatorPositionProvider = indicatorPositionProvider,
            height = height,
            fixedItemWidth = fixedItemWidth,
            labelFontSize = labelFontSize,
            containerHorizontalPadding = containerHorizontalPadding,
            modifier = modifier,
            centerSelectedTab = centerSelectedTab,
            onSelectionChange = onSelectionChange,
        )
        AppSegmentedRenderer.MIUIX -> AppMiuixTabRow(
            options = options,
            selectedValue = selectedValue,
            enabled = enabled,
            scrollable = effectiveScrollable,
            // Content-sized tabs measure each label independently. A shared longest-label
            // minimum would enlarge every short tab when a long collection title appears.
            minTabWidth = resolveMiuixTabMinWidth(
                requestedMinWidth = minTabWidth,
                sharedMinWidth = targetTabWidth,
                contentSizedItems = useContentSizedMiuixItems,
            ),
            colors = colors,
            preferredCornerRadius = policy.preferredCornerRadius,
            height = height,
            fixedItemWidth = fixedItemWidth,
            labelFontSize = labelFontSize,
            containerHorizontalPadding = containerHorizontalPadding,
            modifier = if (fixedItemWidth == null && shouldUseCompactMiuixTabRow(options.size, effectiveScrollable, compactMiuixWhenTwoOptions)) {
                // 与实际渲染的间距一致，避免两个标签刚好放得下时误进入滚动布局。
                val itemSpacing = if (isMiuixNonGlass) MIUIX_NON_GLASS_TAB_ITEM_SPACING_DP.dp
                    else if (nativeMiuix) AppSpacingTokens.Small else 0.dp
                modifier.width(
                    compactItemWidth * options.size + containerHorizontalPadding * 2 +
                        itemSpacing * (options.size - 1),
                )
            } else {
                modifier
            },
            indicatorPositionProvider = indicatorPositionProvider,
            equalizeScrollableItemWidths = equalizeMiuixNonGlassItems,
            centerContent = centerContent,
            contentSizedNonGlassItems = useContentSizedMiuixItems,
            contentSizedNonGlassMaxItemWidth = contentSizedMiuixNonGlassMaxItemWidth,
            drawNonGlassTrack = drawMiuixNonGlassTrack,
            stretchToFill = forceEqualWidth,
            centerSelectedTab = centerSelectedTab,
            dragSelectionEnabled = dragSelectionEnabled,
            onSelectionChange = onSelectionChange,
        )
    }
    }
}
