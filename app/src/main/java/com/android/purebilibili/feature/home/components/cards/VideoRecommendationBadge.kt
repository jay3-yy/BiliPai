package com.android.purebilibili.feature.home.components.cards

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.feedContentTypography

/** 浅底色圆角内联状态标签：统一「xx点赞 / 推荐理由」与「已关注」的视觉形态。 */
@Composable
internal fun VideoInlineAccentBadge(
    text: String,
    modifier: Modifier = Modifier,
    maxWidth: Dp = Dp.Unspecified,
    textStyle: TextStyle = feedContentTypography().coverBadge,
) {
    if (text.isBlank()) return
    val widthModifier = if (maxWidth != Dp.Unspecified) Modifier.widthIn(max = maxWidth) else Modifier
    AppText(
        text = text,
        modifier = modifier
            .then(widthModifier)
            .background(AppContentColors.accent().copy(alpha = 0.12f), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
        style = textStyle,
        fontWeight = FontWeight.SemiBold,
        color = AppContentColors.accent(),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        tapToCopyEnabled = false,
    )
}

/** Server recommendation copy is independent of the optional UP identity badge. */
@Composable
internal fun VideoRecommendationBadge(
    text: String,
    modifier: Modifier = Modifier,
    maxWidth: Dp = 84.dp,
    textStyle: TextStyle = feedContentTypography().coverBadge,
) {
    VideoInlineAccentBadge(
        text = text,
        modifier = modifier,
        maxWidth = maxWidth,
        textStyle = textStyle,
    )
}

@Composable
internal fun VideoFollowedBadge(
    text: String = stringResource(R.string.w8h_followed),
    modifier: Modifier = Modifier,
    textStyle: TextStyle = feedContentTypography().coverBadge,
    useGlassPill: Boolean = false,
    glassContainerColor: Color = Color.Transparent,
    glassBorderColor: Color = Color.Transparent,
) {
    if (useGlassPill) {
        AppSurface(
            modifier = modifier.wrapContentSize(),
            shape = AppShapes.container(ContainerLevel.Pill),
            color = glassContainerColor,
            border = BorderStroke(AppSpacingTokens.Micro * 0.4f, glassBorderColor),
        ) {
            AppText(
                text = text,
                style = textStyle,
                fontWeight = FontWeight.SemiBold,
                color = AppContentColors.accent(),
                maxLines = 1,
                softWrap = false,
                tapToCopyEnabled = false,
                modifier = Modifier.padding(
                    horizontal = AppSpacingTokens.ExtraSmall + AppSpacingTokens.Micro,
                    vertical = AppSpacingTokens.Micro,
                ),
            )
        }
    } else {
        VideoInlineAccentBadge(
            text = text,
            modifier = modifier,
            textStyle = textStyle,
        )
    }
}

/** 作者行前导内联标签组：统一推荐理由与已关注间距、字阶及窄卡截断预算。 */
@Composable
internal fun VideoOwnerInlineBadges(
    recommendationReason: String,
    followed: Boolean,
    modifier: Modifier = Modifier,
    followedText: String = stringResource(R.string.w8h_followed),
    textStyle: TextStyle = feedContentTypography().coverBadge,
    compactCardWidth: Boolean = false,
    useGlassFollowedPill: Boolean = false,
    glassContainerColor: Color = Color.Transparent,
    glassBorderColor: Color = Color.Transparent,
) {
    val hasReason = recommendationReason.isNotBlank()
    if (!hasReason && !followed) return
    val reasonMaxWidth = when {
        compactCardWidth && followed -> 68.dp
        compactCardWidth -> 84.dp
        else -> 100.dp
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hasReason) {
            VideoRecommendationBadge(
                text = recommendationReason,
                maxWidth = reasonMaxWidth,
                textStyle = textStyle,
            )
        }
        if (followed) {
            VideoFollowedBadge(
                text = followedText,
                textStyle = textStyle,
                useGlassPill = useGlassFollowedPill,
                glassContainerColor = glassContainerColor,
                glassBorderColor = glassBorderColor,
            )
        }
    }
}
