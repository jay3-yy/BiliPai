package com.android.purebilibili.feature.settings

import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.store.HomeDurationStyle
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.util.WindowSizeClass
import com.android.purebilibili.core.util.resolveWindowHeightSizeClass
import com.android.purebilibili.core.util.resolveWindowWidthSizeClass
import com.android.purebilibili.feature.home.*

internal enum class PreviewWindow(val label: Int, val width: Int, val height: Int) {
    Current(R.string.home_sample_current, 0, 0),
    Compact(R.string.home_sample_compact, 390, 844),
    Portrait(R.string.home_sample_portrait, 900, 1200),
    Landscape(R.string.home_sample_landscape, 1280, 800),
    ;

    fun forEditing(current: WindowSizeClass): PreviewWindow {
        val scope = resolveFeedGridColumnScope(current.widthSizeClass, current.widthDp > current.heightDp)
        val active = when (scope) {
            FeedGridColumnScope.COMPACT -> Compact
            FeedGridColumnScope.WIDE_PORTRAIT -> Portrait
            FeedGridColumnScope.WIDE_LANDSCAPE -> Landscape
        }
        return if (active == this) Current else this
    }

    fun resolve(current: WindowSizeClass): WindowSizeClass {
        if (this == Current) return current
        return WindowSizeClass(
            resolveWindowWidthSizeClass(width.dp), resolveWindowHeightSizeClass(height.dp), width.dp, height.dp,
        )
    }
}

internal data class HomePreviewLayout(
    val columns: Int,
    val widthDp: Int,
    val card: HomeFeedCardLayout,
    val horizontal: Boolean,
    val story: Boolean,
    val statsOnCover: Boolean,
    val duration: HomeDurationStyle,
    val fixedColumns: Int,
    val hero: HomeHeroCarouselLayout?,
)

// 模拟整窗默认布局。临时分栏、铰链避让和当前列表尚未共享的捏合列数不写入预览。
internal fun resolveHomePreviewLayout(
    settings: HomeSettings,
    window: WindowSizeClass,
    nativeMiuix: Boolean,
): HomePreviewLayout {
    val width = minOf(window.widthDp, resolveHomeFeedMaxContentWidth()).value.toInt().coerceAtLeast(1)
    val story = settings.displayMode == 1
    val fixed = if (story) 0 else settings.effectiveGridColumnCountForWindow(window)
    val defaults = resolveHomeFeedGridColumns(
        contentWidthDp = width,
        displayMode = settings.displayMode,
        fixedColumnCount = fixed,
        cardWidthPreset = settings.homeFeedCardWidthPreset,
        widthSizeClass = window.widthSizeClass,
    )
    val columns = resolveFeedGridColumnPreference(
        customizationEnabled = settings.gridColumnCustomizationEnabled && !story,
        defaultColumns = defaults,
        pageColumns = null,
        bounds = if (story) 1..2 else resolveHomeFeedPinchColumnBounds(window.widthSizeClass, width),
    )
    val card = resolveHomeFeedCardLayout(settings.homeFeedCardStyle, columns, window.widthSizeClass, nativeMiuix)
    val horizontal = !story && useHorizontalSingleColumnCard(columns, settings.singleColumnCardStyle)
    return HomePreviewLayout(
        columns, width, card, horizontal, story,
        statsOnCover = !story && !horizontal && (settings.compactVideoStatsOnCover || card.compactStatsOnCover),
        duration = if (horizontal && settings.homeDurationStyle != HomeDurationStyle.HIDDEN) {
            HomeDurationStyle.OVERLAY_TEXT_ONLY
        } else settings.homeDurationStyle,
        fixedColumns = fixed,
        hero = if (settings.homeHeroCarouselEnabled) resolveHomeHeroCarouselLayout(
            containerWidthDp = (width - 2 * card.outerPaddingDp).coerceAtLeast(1).toFloat(),
            windowWidthDp = window.widthDp.value,
            windowHeightDp = window.heightDp.value,
        ) else null,
    )
}
