package com.android.purebilibili.feature.live.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppModalPresentation
import com.android.purebilibili.core.ui.AppSheetBackdropPolicy
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.common.CompactIconButtonSlot
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.rememberAppBackIcon

/** 直播间设置与信息面板在横屏或宽屏走右侧栏，竖屏窄屏走底部弹层。 */
internal fun resolveLiveRoomSheetPresentation(
    isLandscape: Boolean,
    screenWidthDp: Int,
): AppModalPresentation? = if (isLandscape || screenWidthDp >= 600) {
    AppModalPresentation.SideSheet
} else {
    null
}

/**
 * 直播间无整屏背景模糊的通用弹层宿主。
 * 保持背后直播画面清晰可见，避免设置与工具弹窗打断观看。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LiveRoomSharpSheet(
    isLandscape: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    dismissOnBackPress: Boolean = true,
    sheetGesturesEnabled: Boolean = true,
    content: @Composable ColumnScope.(isSideSheet: Boolean) -> Unit,
) {
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val presentationOverride = resolveLiveRoomSheetPresentation(
        isLandscape = isLandscape,
        screenWidthDp = screenWidthDp,
    )
    val isSideSheet = presentationOverride == AppModalPresentation.SideSheet
    // 关闭底层景深位移，避免打开直播设置时把整个播放页与顶部栏向下推。
    val themeConfig = LocalAppThemeConfig.current
    CompositionLocalProvider(
        LocalAppThemeConfig provides themeConfig.copy(modalSheetDepthEnabled = false),
    ) {
        AppModalBottomSheet(
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            dismissOnBackPress = dismissOnBackPress,
            dragHandle = if (isSideSheet) null else ({ BottomSheetDefaults.DragHandle() }),
            presentationOverride = presentationOverride,
            backdropPolicy = AppSheetBackdropPolicy.FORCE_SHARP,
            useWindowPredictiveBack = true,
            sheetGesturesEnabled = sheetGesturesEnabled,
        ) {
            content(isSideSheet)
        }
    }
}

@Composable
internal fun LiveRoomSheetHeader(
    title: String,
    isSideSheet: Boolean,
    onBack: (() -> Unit)? = null,
    backEnabled: Boolean = true,
    onClose: (() -> Unit)? = null,
    closeEnabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val backIcon = rememberAppBackIcon()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(
                start = if (onBack != null) 4.dp else 20.dp,
                end = if (onClose != null) 4.dp else 20.dp,
                top = if (isSideSheet) AppSpacingTokens.Small else 0.dp,
                bottom = AppSpacingTokens.ExtraSmall,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            AppIconButton(
                onClick = onBack,
                enabled = backEnabled,
                modifier = CompactIconButtonSlot,
            ) {
                AppIcon(
                    imageVector = backIcon,
                    contentDescription = stringResource(R.string.w12_back),
                    tint = AppContentColors.primaryText(),
                )
            }
            Spacer(Modifier.width(2.dp))
        }
        AppText(
            text = title,
            color = AppContentColors.primaryText(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onClose != null) {
            AppIconButton(
                onClick = onClose,
                enabled = closeEnabled,
                modifier = CompactIconButtonSlot,
            ) {
                AppIcon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.common_close),
                    tint = AppContentColors.secondaryText(),
                )
            }
        }
    }
}
