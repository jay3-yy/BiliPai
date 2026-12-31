package com.android.purebilibili.feature.settings.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import com.android.purebilibili.core.util.AppFoldPosture
import com.android.purebilibili.core.util.AppHingeOrientation
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.LocalWindowSizeClass
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.android.purebilibili.feature.settings.SettingsRootCategory
import com.android.purebilibili.feature.settings.isSettingsSearchNavKey
import com.android.purebilibili.feature.settings.isSettingsSubtreeNavKey
import com.android.purebilibili.feature.settings.resolveSettingsCategoryNavKey
import com.android.purebilibili.feature.settings.resolveSettingsTabletShellCategory
import com.android.purebilibili.feature.settings.shouldUseSettingsSplitLayout
import com.android.purebilibili.feature.settings.ui.SettingsOpaqueSurfaceHost
import com.android.purebilibili.navigation3.BiliPaiNavKey

/** 平板/双栏侧栏切换一级分类的同层替换回调，由设置导航分发层统一提供。 */
internal val LocalSettingsRootCategorySelect =
    staticCompositionLocalOf<((SettingsRootCategory) -> Unit)?> { null }

internal val DEFAULT_TABLET_SETTINGS_ROOT_CATEGORY = SettingsRootCategory.APPEARANCE_THEME

@Composable
internal fun rememberSettingsHasVerticalSeparatingHinge(): Boolean {
    val adaptiveInfo = LocalAppWindowAdaptiveInfo.current
    return adaptiveInfo.posture == AppFoldPosture.Book ||
        (adaptiveInfo.shouldAvoidHinge &&
            adaptiveInfo.foldingFeature.hingeOrientation == AppHingeOrientation.Vertical)
}

/** 与设置脚手架使用相同的窗口和铰链条件，避免单栏退化时误禁用页面导航。 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
internal fun settingsHasPersistentPanes(): Boolean {
    val directive = calculatePaneScaffoldDirective(currentWindowAdaptiveInfoV2())
    val windowWidthDp = LocalWindowSizeClass.current.widthDp.value.toInt()
    val hasVerticalHinge = rememberSettingsHasVerticalSeparatingHinge()
    return shouldUseSettingsSplitLayout(windowWidthDp, hasVerticalHinge) &&
        directive.maxHorizontalPartitions > 1 &&
        LocalAppWindowAdaptiveInfo.current.posture != AppFoldPosture.Tabletop
}

@Composable
internal fun SettingsTabletNavEntryShell(
    key: BiliPaiNavKey,
    onSystemBack: () -> Unit,
    onPushKey: (BiliPaiNavKey) -> Unit,
    defaultTabletDetailContent: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val rootCategorySelect = LocalSettingsRootCategorySelect.current
    androidx.compose.runtime.CompositionLocalProvider(
        com.android.purebilibili.feature.settings.LocalSettingsSectionPush provides onPushKey,
    ) {
        SettingsOpaqueSurfaceHost {
            SettingsTabletRouteShell(
                key = key,
                onBack = onSystemBack,
                onCategoryClick = { category ->
                    if (rootCategorySelect != null) {
                        rootCategorySelect(category)
                    } else {
                        onPushKey(resolveSettingsCategoryNavKey(category))
                    }
                },
                onSearchOpen = { onPushKey(BiliPaiNavKey.SettingsSearch) },
                defaultTabletDetailContent = defaultTabletDetailContent,
                phoneContent = content,
            )
        }
    }
}

@Composable
internal fun SettingsTabletRouteShell(
    key: BiliPaiNavKey,
    onBack: () -> Unit,
    onCategoryClick: (SettingsRootCategory) -> Unit,
    onSearchOpen: () -> Unit,
    defaultTabletDetailContent: (@Composable () -> Unit)? = null,
    phoneContent: @Composable () -> Unit,
) {
    val windowWidthDp = LocalWindowSizeClass.current.widthDp.value.toInt()
    val hasVerticalHinge = rememberSettingsHasVerticalSeparatingHinge()
    if (shouldUseSettingsSplitLayout(widthDp = windowWidthDp, hasVerticalSeparatingHinge = hasVerticalHinge) &&
        isSettingsSubtreeNavKey(key)
    ) {
        val showDefaultDetail = key == BiliPaiNavKey.Settings &&
            defaultTabletDetailContent != null &&
            settingsHasPersistentPanes()
        val selectedCategory = if (showDefaultDetail) {
            DEFAULT_TABLET_SETTINGS_ROOT_CATEGORY
        } else {
            resolveSettingsTabletShellCategory(key)
        }
        val isNestedInCategory = !showDefaultDetail &&
            selectedCategory != null &&
            key != resolveSettingsCategoryNavKey(selectedCategory)
        SettingsTabletShell(
            selectedCategory = selectedCategory,
            onCategoryClick = onCategoryClick,
            onBack = onBack,
            onSearchOpen = onSearchOpen,
            isSearchActive = isSettingsSearchNavKey(key) || key == BiliPaiNavKey.SettingsAssistant,
            isNestedInCategory = isNestedInCategory,
            rightPane = {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (showDefaultDetail) {
                        defaultTabletDetailContent.invoke()
                    } else {
                        phoneContent()
                    }
                }
            },
        )
    } else {
        phoneContent()
    }
}
