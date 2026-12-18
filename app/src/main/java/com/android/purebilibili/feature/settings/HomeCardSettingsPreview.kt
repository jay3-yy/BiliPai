package com.android.purebilibili.feature.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.store.HomeDurationStyle
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.isMiuixNonGlassEnabled
import com.android.purebilibili.core.ui.resolveAppContentDialogLayoutPolicy
import com.android.purebilibili.core.ui.resolveVideoCardTitleMaxLines
import com.android.purebilibili.core.ui.resolveVideoCardTitleOverflow
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.appVerticalScroll
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.feature.home.components.cards.HorizontalVideoCardFrame
import kotlin.math.roundToInt

@Composable
internal fun HomeCardSettingsPreview(
    settings: HomeSettings,
    online: Boolean,
    target: PreviewWindow,
    wallpaper: PreviewWallpaper,
    onTargetChange: (PreviewWindow) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val current = LocalWindowSizeClass.current
    val window = remember(target, current) { target.resolve(current) }
    val nativeMiuix = isMiuixNonGlassEnabled()
    val layout = remember(settings, window, nativeMiuix) { resolveHomePreviewLayout(settings, window, nativeMiuix) }
    val visuals = rememberPreviewVisuals(settings, window, wallpaper)
    var heroPage by rememberSaveable { mutableIntStateOf(0) }
    val summary = listOf(
        stringResource(target.label),
        stringResource(R.string.home_settings_grid_columns_count, layout.columns),
        settings.homeFeedCardStyle.label,
    ).joinToString(" · ")
    AppSurface(
        onClick = { expanded = true },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        color = AppSurfaceTokens.cardContainer(),
        shape = AppShapes.container(ContainerLevel.Card),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp, start = 8.dp, end = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PreviewStrip(settings, layout, online, visuals, heroPage)
            AppText(
                stringResource(R.string.home_sample_expand, summary),
                style = MaterialTheme.typography.labelLarge, color = AppContentColors.accent(),
            )
        }
    }
    if (expanded) {
        HomePreviewDialog(
            settings, layout, online, target, visuals, heroPage,
            onNextHero = { heroPage = 1 - heroPage },
            onTargetChange = onTargetChange,
            onDismiss = { expanded = false },
        )
    }
}

// 先按整窗宽度排列推荐内容，缩放后只绘制一个壁纸背景。
@Composable
private fun PreviewStrip(
    settings: HomeSettings,
    layout: HomePreviewLayout,
    online: Boolean,
    visuals: PreviewVisuals,
    heroPage: Int,
    enlarged: Boolean = false,
) {
    var failed by remember(visuals.wallpaper.uri, visuals.loadAllowed) { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().clip(AppShapes.container(ContainerLevel.Field))) {
        SampleWallpaper(visuals, enlarged) { failed = it }
        ScaledPreviewFeed(settings, layout, online, visuals, heroPage, enlarged)
    }
    if (failed && enlarged) {
        AppText(stringResource(R.string.home_sample_unreadable), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ScaledPreviewFeed(
    settings: HomeSettings,
    layout: HomePreviewLayout,
    online: Boolean,
    visuals: PreviewVisuals,
    heroPage: Int,
    enlarged: Boolean,
) {
    Layout(
        modifier = Modifier.fillMaxWidth().heightIn(max = if (enlarged) 360.dp else 136.dp).clearAndSetSemantics { },
        content = {
            Column(
                Modifier.padding(layout.card.outerPaddingDp.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(layout.card.verticalItemSpacingDp.dp),
            ) {
                layout.hero?.let { PreviewHero(it, heroPage) }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(layout.card.itemSpacingDp.dp),
                ) {
                    repeat(layout.columns) { index ->
                        Box(Modifier.weight(1f)) {
                            SampleCard(settings, layout, online, index, visuals)
                        }
                    }
                }
            }
        },
    ) { children, constraints ->
        val width = layout.widthDp.dp.roundToPx().coerceAtLeast(1)
        val row = children.single().measure(Constraints.fixedWidth(width))
        val scale = minOf(
            constraints.maxWidth.toFloat() / width,
            constraints.maxHeight.toFloat() / row.height.coerceAtLeast(1),
            1f,
        )
        layout(constraints.maxWidth, (row.height * scale).roundToInt()) {
            row.placeWithLayer(((constraints.maxWidth - width * scale) / 2).roundToInt(), 0) {
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = scale
                scaleY = scale
            }
        }
    }
}

@Composable
private fun HomePreviewDialog(
    settings: HomeSettings,
    layout: HomePreviewLayout,
    online: Boolean,
    target: PreviewWindow,
    visuals: PreviewVisuals,
    heroPage: Int,
    onNextHero: () -> Unit,
    onTargetChange: (PreviewWindow) -> Unit,
    onDismiss: () -> Unit,
) {
    val current = LocalWindowSizeClass.current
    AppAlertDialog(
        onDismissRequest = onDismiss,
        contentLayout = resolveAppContentDialogLayoutPolicy(maxWidthDp = 720, minWidthDp = 0, horizontalPaddingDp = 16),
        title = { AppText(stringResource(R.string.home_sample_title)) },
        text = {
            Column(
                Modifier.heightIn(max = (LocalConfiguration.current.screenHeightDp.dp * 0.65f).coerceAtLeast(80.dp))
                    .appVerticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SettingsSingleChoicePreference(
                    title = stringResource(R.string.home_sample_window),
                    options = PreviewWindow.entries.map {
                        val size = it.resolve(current)
                        AppSegmentOption(it, stringResource(it.label), "${size.widthDp.value.toInt()} × ${size.heightDp.value.toInt()} dp")
                    },
                    selectedValue = target,
                    onSelectionChange = onTargetChange,
                )
                val columns = stringResource(R.string.home_settings_grid_columns_count, layout.columns)
                val mode = when {
                    layout.story -> R.string.home_settings_display_mode_single
                    layout.horizontal -> R.string.home_settings_single_column_style_horizontal
                    layout.columns == 1 -> R.string.home_settings_single_column_style_large_cover
                    else -> R.string.home_settings_display_mode_grid
                }
                AppText("${stringResource(mode)} · $columns · ${settings.homeFeedCardStyle.label}")
                if (layout.story) AppText(stringResource(R.string.home_sample_story_hint))
                if (layout.fixedColumns > 0 && layout.fixedColumns != layout.columns) {
                    AppText(stringResource(R.string.home_sample_limited, layout.fixedColumns, layout.columns))
                }
                if (layout.card.compactStatsOnCover && !settings.compactVideoStatsOnCover) {
                    AppText(stringResource(R.string.home_sample_dense))
                }
                AppText(stringResource(R.string.home_sample_hint), style = MaterialTheme.typography.bodySmall)
                if (visuals.appearance.visible && !visuals.wallpaper.static) {
                    AppText(stringResource(R.string.home_sample_moving), style = MaterialTheme.typography.bodySmall)
                } else if (visuals.appearance.visible && visuals.appearance.blurRadiusDp > 0f && android.os.Build.VERSION.SDK_INT < 31) {
                    AppText(stringResource(R.string.home_sample_blur_unavailable), style = MaterialTheme.typography.bodySmall)
                }
                PreviewStrip(settings, layout, online, visuals, heroPage, enlarged = true)
                if (layout.hero != null) {
                    val playback = if (settings.homeHeroCarouselAutoplayEnabled) {
                        R.string.home_sample_hero_auto
                    } else R.string.home_sample_hero_manual
                    AppText(stringResource(playback), style = MaterialTheme.typography.bodySmall)
                    AppTextButton(onClick = onNextHero, modifier = Modifier.fillMaxWidth()) {
                        AppText(stringResource(R.string.home_sample_next, heroPage + 1))
                    }
                }
                AppPreferenceDivider(startIndent = 0.dp)
                AppText(stringResource(R.string.home_sample_detail), style = MaterialTheme.typography.titleSmall)
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(Modifier.widthIn(max = if (layout.horizontal) 480.dp else 320.dp)) {
                        SampleCard(settings, layout, online, 0, visuals)
                    }
                }
            }
        },
        confirmButton = {
            AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.common_close)) }
        },
    )
}

@Composable
private fun SampleCard(
    settings: HomeSettings,
    layout: HomePreviewLayout,
    online: Boolean,
    index: Int,
    visuals: PreviewVisuals,
) {
    val title = stringResource(if (index % 2 == 0) R.string.settings_card_example else R.string.w16b_prev_video_2)
    val coverText = listOfNotNull(
        "12:34".takeIf { layout.duration == HomeDurationStyle.OVERLAY_TEXT_ONLY },
        stringResource(R.string.settings_card_views).takeIf { layout.statsOnCover },
    ).joinToString("  ")
    if (layout.horizontal) {
        HorizontalVideoCardFrame(
            plainHorizontal = true,
            modifier = Modifier.background(AppSurfaceTokens.cardContainer(), AppShapes.container(ContainerLevel.Field)),
            coverAspectRatio = layout.card.coverAspectRatio,
            coverContent = { SampleCover(index, coverText) },
            infoContent = { SampleTitle(title, settings.showFullVideoCardContent) },
            supportingContent = { SampleMetadata(settings, layout, online) },
        )
    } else {
        val corner = layout.card.cardCornerOverrideDp?.let { RoundedCornerShape(it.dp) }
            ?: AppShapes.container(ContainerLevel.Field)
        Column(
            Modifier.fillMaxWidth().padding(horizontal = if (layout.story) layout.card.storyCardHorizontalPaddingDp.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(layout.card.coverAspectRatio).clip(corner)) {
                SampleCover(index, coverText)
            }
            SampleInfoPlate(settings, visuals, index) {
                SampleTitle(title, settings.showFullVideoCardContent)
                SampleMetadata(settings, layout, online)
            }
        }
    }
}

@Composable
private fun SampleTitle(title: String, full: Boolean) {
    AppText(
        text = title, style = MaterialTheme.typography.titleSmall,
        maxLines = resolveVideoCardTitleMaxLines(full), overflow = resolveVideoCardTitleOverflow(full),
    )
}

@Composable
private fun BoxScope.SampleCover(index: Int, text: String) {
    val highlight = AppSurfaceTokens.primary()
    val ridge = MaterialTheme.colorScheme.tertiary
    val background = AppSurfaceTokens.primaryContainer()
    Canvas(Modifier.matchParentSize().background(background)) {
        drawThemePreviewCoverArt(Rect(Offset.Zero, size), index % 2, highlight, ridge)
    }
    if (text.isNotEmpty()) {
        AppText(
            text = text, style = MaterialTheme.typography.labelSmall, maxLines = 1,
            color = AppSurfaceTokens.onPrimaryContainer(), overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                .background(background.copy(alpha = 0.9f), CircleShape).padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun SampleMetadata(settings: HomeSettings, layout: HomePreviewLayout, online: Boolean) {
    val secondary = AppContentColors.secondaryText()
    val metadata = listOfNotNull(
        stringResource(R.string.settings_card_views).takeUnless { layout.statsOnCover },
        "12:34".takeIf { layout.duration == HomeDurationStyle.OUTSIDE_COVER },
        stringResource(R.string.home_sample_online).takeIf { online && !layout.story && !layout.horizontal },
    ).joinToString(" · ")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (settings.showHomeUpAvatars && !layout.horizontal) {
            AppIcon(
                imageVector = rememberSettingsVector(R.drawable.ms_person_24),
                contentDescription = null, tint = AppSurfaceTokens.onPrimaryContainer(),
                modifier = Modifier.size(20.dp).background(AppSurfaceTokens.primaryContainer(), CircleShape).padding(3.dp),
            )
        }
        if (settings.showHomeUpBadges) AppText("UP", color = AppContentColors.accent(), style = MaterialTheme.typography.labelSmall)
        val time = if (settings.showHomePublishTime) " · " + stringResource(R.string.settings_card_time) else ""
        AppText("BiliPai$time", style = MaterialTheme.typography.bodySmall, color = secondary)
    }
    if (metadata.isNotEmpty()) AppText(metadata, style = MaterialTheme.typography.bodySmall, color = secondary)
}
