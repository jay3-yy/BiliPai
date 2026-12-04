package com.android.purebilibili.feature.bangumi.ui.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.components.AppVerticalDivider
import com.android.purebilibili.core.ui.components.LocalContentImageDarkTheme
import com.android.purebilibili.core.ui.foldable.FoldableHingePaneSide
import com.android.purebilibili.core.ui.foldable.foldableHingePaneParallax
import com.android.purebilibili.core.ui.foldable.foldablePaneFallbackFrostedEffect
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.android.purebilibili.feature.video.screen.LargeScreenVideoLayoutMode
import com.android.purebilibili.feature.video.screen.rememberTabletCommentPanelWidthPreset
import com.android.purebilibili.feature.video.screen.resolveLargeScreenVideoMetrics
import com.android.purebilibili.feature.video.screen.videoDetailTransitionChrome

/** 复用视频详情的播放器比例与侧栏宽度，选集保留在番剧简介中。 */
@Composable
internal fun BangumiLargeScreenLayout(
    windowWidthDp: Float,
    windowHeightDp: Float,
    modifier: Modifier = Modifier,
    playerSlotModifier: Modifier = Modifier,
    transitionChromeAlphaProvider: () -> Float = { 1f },
    playerContent: @Composable () -> Unit,
    supportingContent: @Composable (BangumiPlayerContentMode) -> Unit,
) {
    Box(modifier = modifier) {
        val commentWidthPreset by rememberTabletCommentPanelWidthPreset(LocalContext.current)
        val metrics = remember(windowWidthDp, windowHeightDp, commentWidthPreset) {
            resolveLargeScreenVideoMetrics(
                windowWidthDp = windowWidthDp,
                windowHeightDp = windowHeightDp,
                isVerticalVideo = false,
                commentWidthPreset = commentWidthPreset,
            )
        }
        val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        val foldableAdaptiveInfo = LocalAppWindowAdaptiveInfo.current
        val foldableHingeOrientation = foldableAdaptiveInfo.foldingFeature.hingeOrientation
        val foldableDarkTheme = LocalContentImageDarkTheme.current
        val foldableLiquidGlass = LocalAppThemeConfig.current.liquidGlassEnabled
        when (metrics.mode) {
            LargeScreenVideoLayoutMode.Landscape, LargeScreenVideoLayoutMode.Split -> {
                Row(Modifier.fillMaxSize()) {
                    Column(Modifier.width(metrics.playerWidthDp.dp).fillMaxHeight().zIndex(1f)) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(metrics.playerHeightDp.dp)
                                .zIndex(1f)
                                .then(playerSlotModifier),
                        ) {
                            playerContent()
                        }
                        if (metrics.introBelowPlayer) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .videoDetailTransitionChrome(transitionChromeAlphaProvider),
                            ) {
                                supportingContent(BangumiPlayerContentMode.Introduction)
                            }
                        }
                    }
                    AppVerticalDivider(
                        modifier = Modifier.videoDetailTransitionChrome(transitionChromeAlphaProvider),
                        color = dividerColor,
                    )
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .foldableHingePaneParallax(
                                side = FoldableHingePaneSide.End,
                                hingeOrientation = foldableHingeOrientation,
                            )
                            .foldablePaneFallbackFrostedEffect(
                                adaptiveInfo = foldableAdaptiveInfo,
                                isDarkTheme = foldableDarkTheme,
                                liquidGlassEnabled = foldableLiquidGlass,
                            )
                            .videoDetailTransitionChrome(transitionChromeAlphaProvider),
                    ) {
                        supportingContent(
                            if (metrics.introBelowPlayer) BangumiPlayerContentMode.Comments
                            else BangumiPlayerContentMode.Tabs,
                        )
                    }
                }
            }
            LargeScreenVideoLayoutMode.AlmostSquare -> {
                Column(Modifier.fillMaxSize()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(metrics.playerHeightDp.dp)
                            .zIndex(1f)
                            .then(playerSlotModifier),
                    ) {
                        playerContent()
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .videoDetailTransitionChrome(transitionChromeAlphaProvider),
                    ) {
                        Box(
                            Modifier
                                .weight(windowWidthDp - metrics.sidePaneWidthDp)
                                .fillMaxHeight()
                                .foldableHingePaneParallax(
                                    side = FoldableHingePaneSide.Start,
                                    hingeOrientation = foldableHingeOrientation,
                                )
                                .foldablePaneFallbackFrostedEffect(
                                    adaptiveInfo = foldableAdaptiveInfo,
                                    isDarkTheme = foldableDarkTheme,
                                    liquidGlassEnabled = foldableLiquidGlass,
                                ),
                        ) {
                            supportingContent(BangumiPlayerContentMode.Introduction)
                        }
                        AppVerticalDivider(color = dividerColor)
                        Box(
                            Modifier
                                .weight(metrics.sidePaneWidthDp)
                                .fillMaxHeight()
                                .foldableHingePaneParallax(
                                    side = FoldableHingePaneSide.End,
                                    hingeOrientation = foldableHingeOrientation,
                                )
                                .foldablePaneFallbackFrostedEffect(
                                    adaptiveInfo = foldableAdaptiveInfo,
                                    isDarkTheme = foldableDarkTheme,
                                    liquidGlassEnabled = foldableLiquidGlass,
                                ),
                        ) {
                            supportingContent(BangumiPlayerContentMode.Comments)
                        }
                    }
                }
            }
            LargeScreenVideoLayoutMode.Phone, LargeScreenVideoLayoutMode.VerticalThreePane -> {
                Column(Modifier.fillMaxSize()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(metrics.playerHeightDp.dp)
                            .zIndex(1f)
                            .then(playerSlotModifier),
                    ) {
                        playerContent()
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .videoDetailTransitionChrome(transitionChromeAlphaProvider),
                    ) {
                        supportingContent(BangumiPlayerContentMode.Tabs)
                    }
                }
            }
        }
    }
}
