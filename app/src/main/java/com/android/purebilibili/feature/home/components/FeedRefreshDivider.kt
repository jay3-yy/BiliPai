package com.android.purebilibili.feature.home.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.feature.home.resolveOldContentDividerContainerColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun FeedRefreshDivider(
    title: String,
    summary: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val uiStyle = LocalAppUiStyle.current
    val isMiuix = uiStyle == AppUiStyle.MIUIX
    val shape = if (isMiuix) {
        AppShapes.resolveContainerShape(ContainerLevel.Card, uiStyle, liquidGlassEnabled = false)
    } else {
        RoundedCornerShape(10.dp)
    }
    val colors = MaterialTheme.colorScheme
    val containerColor = if (isMiuix) AppSurfaceTokens.surfaceContainerHigh() else {
        resolveOldContentDividerContainerColor(colors)
    }
    val titleColor = if (isMiuix) AppContentColors.primaryText() else colors.onPrimaryContainer
    val summaryColor = if (isMiuix) AppContentColors.secondaryText() else titleColor.copy(alpha = 0.8f)
    val content: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacingTokens.Medium, vertical = AppSpacingTokens.Small),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppText(
                text = title,
                style = if (isMiuix) MiuixTheme.textStyles.body2 else MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            AppText(
                text = summary,
                color = summaryColor,
                style = if (isMiuix) MiuixTheme.textStyles.footnote2 else MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
            )
        }
    }
    if (onClick != null) {
        AppSurface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = containerColor,
            contentColor = titleColor,
            content = content,
        )
    } else {
        AppSurface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            contentColor = titleColor,
            content = content,
        )
    }
}
