package com.android.purebilibili.feature.settings.screen

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.feature.settings.SettingsNavDestination
import com.android.purebilibili.feature.settings.SettingsRootCategory
import com.android.purebilibili.feature.settings.SettingsScreen
import com.android.purebilibili.feature.settings.SettingsViewModel

@Composable
fun SettingsCategoryScreen(
    category: SettingsRootCategory,
    viewModel: SettingsViewModel = viewModel(),
    onBack: () -> Unit,
    onSettingsHome: () -> Unit = onBack,
    onOpenSourceLicensesClick: () -> Unit,
    onAppearanceClick: () -> Unit = {},
    onHomeClick: () -> Unit = {},
    onPlaybackClick: () -> Unit = {},
    onPermissionClick: () -> Unit = {},
    onSpacePrivacyClick: () -> Unit = {},
    onLoginActivityClick: () -> Unit = {},
    onMessageNotificationClick: () -> Unit = {},
    onPluginsClick: () -> Unit = {},
    onSettingsShareClick: () -> Unit = {},
    onWebDavBackupClick: () -> Unit = {},
    onNavigateToBottomBarSettings: () -> Unit = {},
    onTipsClick: () -> Unit = {},
    onKeyboardShortcutsClick: () -> Unit = {},
    onBlockedListClick: () -> Unit = {},
    onCommentFraudHistoryClick: () -> Unit = {},
    onProcessMemoryClick: () -> Unit = {},
    onPerformanceHistoryClick: () -> Unit = {},
    onReplayOnboardingClick: () -> Unit = {},
    onCategoryClick: (SettingsRootCategory) -> Unit = {},
    onSearchOpen: () -> Unit = {},
    forceSinglePaneContent: Boolean = false,
) {
    SettingsScreen(
        viewModel = viewModel,
        onBack = onBack,
        onSettingsHome = onSettingsHome,
        onOpenSourceLicensesClick = onOpenSourceLicensesClick,
        onAppearanceClick = onAppearanceClick,
        onHomeClick = onHomeClick,
        onPlaybackClick = onPlaybackClick,
        onPermissionClick = onPermissionClick,
        onSpacePrivacyClick = onSpacePrivacyClick,
        onLoginActivityClick = onLoginActivityClick,
        onMessageNotificationClick = onMessageNotificationClick,
        onPluginsClick = onPluginsClick,
        onSettingsShareClick = onSettingsShareClick,
        onWebDavBackupClick = onWebDavBackupClick,
        onNavigateToBottomBarSettings = onNavigateToBottomBarSettings,
        onTipsClick = onTipsClick,
        onKeyboardShortcutsClick = onKeyboardShortcutsClick,
        onBlockedListClick = onBlockedListClick,
        onCommentFraudHistoryClick = onCommentFraudHistoryClick,
        onProcessMemoryClick = onProcessMemoryClick,
        onPerformanceHistoryClick = onPerformanceHistoryClick,
        onReplayOnboardingClick = onReplayOnboardingClick,
        onCategoryClick = onCategoryClick,
        onSearchOpen = onSearchOpen,
        destination = SettingsNavDestination.Category(category),
        forceSinglePaneContent = forceSinglePaneContent,
    )
}
