package com.android.purebilibili.feature.home.subscription

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppScaffold
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.LocalBottomBarContentPadding
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

@Composable
fun SubscriptionBottomTabScreen(
    pageActive: Boolean,
    isBottomPagerHosted: Boolean,
    scrollToTopChannel: Channel<Unit>? = null,
    onBack: () -> Unit,
    onOpenPluginSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var scrollToTopRequestId by remember { mutableIntStateOf(0) }
    var isArticleOpen by remember { mutableStateOf(false) }

    LaunchedEffect(scrollToTopChannel) {
        val channel = scrollToTopChannel ?: return@LaunchedEffect
        channel.receiveAsFlow().collect {
            scrollToTopRequestId += 1
        }
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomBarPadding = LocalBottomBarContentPadding.current

    AppScaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            if (!isArticleOpen) {
                AppTopBar(
                    title = stringResource(R.string.bottom_nav_subscriptions),
                    navigationIcon = {
                        if (!isBottomPagerHosted) {
                            AppIconButton(onClick = onBack) {
                                AppIcon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                            }
                        }
                    },
                    actions = {
                        AppIconButton(onClick = onOpenPluginSettings) {
                            AppIcon(Icons.Outlined.Extension, contentDescription = "管理订阅源")
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        val bottomPadding = maxOf(innerPadding.calculateBottomPadding(), bottomBarPadding)
        SubscriptionFeedPage(
            pageActive = pageActive,
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + AppSpacingTokens.Small,
                bottom = bottomPadding + AppSpacingTokens.Large,
                start = AppSpacingTokens.Large,
                end = AppSpacingTokens.Large,
            ),
            articleContentPadding = PaddingValues(
                top = statusBarTop + AppSpacingTokens.Small,
                bottom = bottomPadding + AppSpacingTokens.Large,
                start = AppSpacingTokens.Large,
                end = AppSpacingTokens.Large,
            ),
            scrollToTopRequestId = scrollToTopRequestId,
            onArticleOpenChanged = { isArticleOpen = it },
            onOpenPluginSettings = onOpenPluginSettings,
        )
    }
}
