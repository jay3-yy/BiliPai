package com.android.purebilibili.core.ui

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateBounds
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LookaheadScope
import com.android.purebilibili.core.ui.components.AppAdaptiveSplitLayout
import com.android.purebilibili.core.ui.foldable.FoldableHingePaneSide
import com.android.purebilibili.core.ui.foldable.foldableHingePaneParallax
import com.android.purebilibili.core.ui.motion.continuityTween
import com.android.purebilibili.core.util.AppFoldPosture
import com.android.purebilibili.core.util.AppHingeOrientation
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.LocalWindowSizeClass

// 分栏区域可能缩至零。测量动画必须在起止边界内插值，避免尺寸越过零。
internal val AppSplitPaneBoundsSpec = continuityTween<Rect>(280)

enum class AppAdaptiveSceneLayout {
    SinglePane,
    OptionalTwoPane,
    TwoPane,
    ThreePane,
    Book,
    Tabletop,
}

/**
 * Logical pane identity used by [AppSplitLayoutState].
 *
 * The identity is deliberately independent from the physical split axis, so a pane keeps the
 * same saved state while a device moves between single-pane, book and tabletop layouts.
 */
enum class AppSplitPane {
    Primary,
    Secondary,
    Tertiary,
}

/**
 * Small list/detail-style navigator for [AppSplitLayout].
 *
 * In a multi-pane layout every available pane is visible. In a single-pane layout
 * [currentPane] selects the visible destination and [navigateBack] returns through the pane
 * history. This mirrors the important ListDetailPaneScaffold behavior without coupling the app
 * shell to Material adaptive navigation: changing window size does not reset pane selection or
 * the saveable state owned by each pane.
 */
@Stable
class AppSplitLayoutState internal constructor(
    initialHistory: List<AppSplitPane>,
) {
    private var history by mutableStateOf(normalizeHistory(initialHistory))

    val currentPane: AppSplitPane
        get() = history.last()

    fun navigateTo(pane: AppSplitPane) {
        if (pane == currentPane) return
        history = history + pane
    }

    fun navigateBack(): Boolean {
        if (history.size <= 1) return false
        history = history.dropLast(1)
        return true
    }

    internal fun ensureAvailable(tertiaryAvailable: Boolean) {
        if (!tertiaryAvailable && AppSplitPane.Tertiary in history) {
            history = normalizeHistory(history.filterNot { it == AppSplitPane.Tertiary })
        }
    }

    internal fun snapshot(): List<String> = history.map(AppSplitPane::name)

    companion object {
        private fun normalizeHistory(history: List<AppSplitPane>): List<AppSplitPane> =
            history.ifEmpty { listOf(AppSplitPane.Primary) }

        val Saver: Saver<AppSplitLayoutState, List<String>> = Saver(
            save = { state -> state.snapshot() },
            restore = { names ->
                AppSplitLayoutState(
                    names.mapNotNull { name ->
                        runCatching { AppSplitPane.valueOf(name) }.getOrNull()
                    },
                )
            },
        )
    }
}

@Composable
fun rememberAppSplitLayoutState(
    initialPane: AppSplitPane = AppSplitPane.Primary,
): AppSplitLayoutState = rememberSaveable(saver = AppSplitLayoutState.Saver) {
    AppSplitLayoutState(listOf(initialPane))
}

fun resolveAppAdaptiveSceneLayout(
    adaptiveInfo: com.android.purebilibili.core.util.AppWindowAdaptiveInfo,
    allowCompactHeightTwoPane: Boolean = false,
): AppAdaptiveSceneLayout {
    if (!allowCompactHeightTwoPane &&
        adaptiveInfo.windowSizeClass.heightSizeClass ==
        com.android.purebilibili.core.util.WindowHeightSizeClass.Compact
    ) {
        return AppAdaptiveSceneLayout.SinglePane
    }
    return when (adaptiveInfo.posture) {
        AppFoldPosture.Book -> AppAdaptiveSceneLayout.Book
        AppFoldPosture.Tabletop -> AppAdaptiveSceneLayout.Tabletop
        AppFoldPosture.None,
        AppFoldPosture.Flat -> when (adaptiveInfo.windowSizeClass.widthSizeClass) {
            com.android.purebilibili.core.util.WindowWidthSizeClass.Compact ->
                AppAdaptiveSceneLayout.SinglePane
            com.android.purebilibili.core.util.WindowWidthSizeClass.Medium ->
                AppAdaptiveSceneLayout.OptionalTwoPane
            com.android.purebilibili.core.util.WindowWidthSizeClass.Expanded,
            com.android.purebilibili.core.util.WindowWidthSizeClass.Large ->
                AppAdaptiveSceneLayout.TwoPane
            com.android.purebilibili.core.util.WindowWidthSizeClass.ExtraLarge ->
                AppAdaptiveSceneLayout.ThreePane
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AppSplitLayout(
    primaryContent: @Composable () -> Unit,
    secondaryContent: @Composable () -> Unit,
    tertiaryContent: (@Composable () -> Unit)? = null,
    primaryRatio: Float = 0.65f,
    secondaryPaneVisible: Boolean = true,
    allowCompactHeightTwoPane: Boolean = false,
    state: AppSplitLayoutState = rememberAppSplitLayoutState(),
    modifier: Modifier = Modifier,
) {
    val windowSizeClass = LocalWindowSizeClass.current
    val adaptiveInfo = LocalAppWindowAdaptiveInfo.current
    val hingeAlignable = adaptiveInfo.shouldAvoidHinge
    val hingeOrientation = adaptiveInfo.foldingFeature.hingeOrientation
    val sceneLayout = resolveAppAdaptiveSceneLayout(
        adaptiveInfo = adaptiveInfo,
        allowCompactHeightTwoPane = allowCompactHeightTwoPane,
    )
    val useSplitLayout = windowSizeClass.shouldUseSplitLayout ||
        (allowCompactHeightTwoPane && windowSizeClass.isTablet)
    val hasTertiaryContent = tertiaryContent != null
    val isThreePaneLayout = !hingeAlignable &&
        secondaryPaneVisible &&
        hasTertiaryContent &&
        useSplitLayout &&
        sceneLayout == AppAdaptiveSceneLayout.ThreePane
    val isTwoPaneLayout = secondaryPaneVisible && (
        hingeAlignable ||
            (useSplitLayout && sceneLayout != AppAdaptiveSceneLayout.SinglePane && !isThreePaneLayout)
        )
    val animatePaneBounds = !LocalSystemReduceMotion.current &&
        LocalAppThemeConfig.current.uiEntranceAnimationEnabled
    val isHorizontalHinge = hingeOrientation == AppHingeOrientation.Horizontal
    val allowPaneParallax = !LocalSystemReduceMotion.current &&
        (!isHorizontalHinge || hingeAlignable)
    val primaryParallaxSide = if (isHorizontalHinge) FoldableHingePaneSide.Top else FoldableHingePaneSide.Start
    val trailingParallaxSide = if (isHorizontalHinge) FoldableHingePaneSide.Bottom else FoldableHingePaneSide.End
    LaunchedEffect(state, tertiaryContent != null) {
        state.ensureAvailable(tertiaryAvailable = tertiaryContent != null)
    }
    val paneStateHolder = rememberSaveableStateHolder()
    val latestPrimaryContent by rememberUpdatedState(primaryContent)
    val latestSecondaryContent by rememberUpdatedState(secondaryContent)
    val latestTertiaryContent by rememberUpdatedState(tertiaryContent)
    val latestAnimatePaneBounds by rememberUpdatedState(animatePaneBounds)
    val latestAllowPaneParallax by rememberUpdatedState(allowPaneParallax)
    val latestHingeOrientation by rememberUpdatedState(hingeOrientation)
    val latestPrimarySide by rememberUpdatedState(primaryParallaxSide)
    val latestTrailingSide by rememberUpdatedState(trailingParallaxSide)
    val latestPrimaryParallaxActive by rememberUpdatedState(isTwoPaneLayout || isThreePaneLayout)
    val latestSecondaryParallaxActive by rememberUpdatedState(isTwoPaneLayout)
    val latestTertiaryParallaxActive by rememberUpdatedState(isThreePaneLayout)

    LookaheadScope {
        val movablePrimaryPane = remember(paneStateHolder, this) {
            movableContentOf {
                val boundsModifier = if (latestAnimatePaneBounds) {
                    Modifier.animateBounds(
                        lookaheadScope = this@LookaheadScope,
                        boundsTransform = { _, _ -> AppSplitPaneBoundsSpec },
                    )
                } else {
                    Modifier
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(boundsModifier)
                        .foldableHingePaneParallax(
                            side = latestPrimarySide,
                            enabled = latestAllowPaneParallax,
                            isDualPane = latestPrimaryParallaxActive,
                            hingeOrientation = latestHingeOrientation,
                        )
                ) {
                    paneStateHolder.SaveableStateProvider(AppSplitPane.Primary.name) {
                        latestPrimaryContent()
                    }
                }
            }
        }
        val movableSecondaryPane = remember(paneStateHolder, this) {
            movableContentOf {
                val boundsModifier = if (latestAnimatePaneBounds) {
                    Modifier.animateBounds(
                        lookaheadScope = this@LookaheadScope,
                        boundsTransform = { _, _ -> AppSplitPaneBoundsSpec },
                    )
                } else {
                    Modifier
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(boundsModifier)
                        .foldableHingePaneParallax(
                            side = latestTrailingSide,
                            enabled = latestAllowPaneParallax,
                            isDualPane = latestSecondaryParallaxActive,
                            hingeOrientation = latestHingeOrientation,
                        )
                ) {
                    paneStateHolder.SaveableStateProvider(AppSplitPane.Secondary.name) {
                        latestSecondaryContent()
                    }
                }
            }
        }
        val movableTertiaryPane = remember(paneStateHolder, this) {
            movableContentOf {
                val boundsModifier = if (latestAnimatePaneBounds) {
                    Modifier.animateBounds(
                        lookaheadScope = this@LookaheadScope,
                        boundsTransform = { _, _ -> AppSplitPaneBoundsSpec },
                    )
                } else {
                    Modifier
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(boundsModifier)
                        .foldableHingePaneParallax(
                            side = latestTrailingSide,
                            enabled = latestAllowPaneParallax,
                            isDualPane = latestTertiaryParallaxActive,
                            hingeOrientation = latestHingeOrientation,
                        )
                ) {
                    paneStateHolder.SaveableStateProvider(AppSplitPane.Tertiary.name) {
                        latestTertiaryContent?.invoke()
                    }
                }
            }
        }
        val savedTertiaryContent: (@Composable () -> Unit)? = if (hasTertiaryContent) {
            { movableTertiaryPane() }
        } else {
            null
        }
        if (hingeAlignable) {
            com.android.purebilibili.core.ui.adaptive.AppHingePaneLayout(
                primaryContent = movablePrimaryPane,
                secondaryContent = if (secondaryPaneVisible) movableSecondaryPane else null,
                tertiaryContent = if (secondaryPaneVisible) savedTertiaryContent else null,
                modifier = modifier.fillMaxSize(),
                applyPaneParallax = false,
            )
            return@LookaheadScope
        }
        if (!secondaryPaneVisible) {
            Box(modifier = modifier.fillMaxSize()) {
                movablePrimaryPane()
            }
            return@LookaheadScope
        }
        if (!useSplitLayout || sceneLayout == AppAdaptiveSceneLayout.SinglePane) {
            Box(modifier = modifier.fillMaxSize()) {
                when (state.currentPane) {
                    AppSplitPane.Primary -> movablePrimaryPane()
                    AppSplitPane.Secondary -> movableSecondaryPane()
                    AppSplitPane.Tertiary -> savedTertiaryContent?.invoke() ?: movableSecondaryPane()
                }
            }
            return@LookaheadScope
        }
        if (
            savedTertiaryContent != null &&
            sceneLayout == AppAdaptiveSceneLayout.ThreePane
        ) {
            AppAdaptiveSplitLayout(
                useSplitLayout = true,
                primaryContent = movablePrimaryPane,
                secondaryContent = {
                    AppAdaptiveSplitLayout(
                        useSplitLayout = true,
                        primaryContent = movableSecondaryPane,
                        secondaryContent = savedTertiaryContent,
                        primaryRatio = 0.5f,
                        modifier = Modifier,
                    )
                },
                primaryRatio = primaryRatio.coerceAtMost(0.4f),
                modifier = modifier,
            )
            return@LookaheadScope
        }
        AppAdaptiveSplitLayout(
            useSplitLayout = true,
            primaryContent = movablePrimaryPane,
            secondaryContent = movableSecondaryPane,
            primaryRatio = primaryRatio,
            modifier = modifier,
        )
    }
}
