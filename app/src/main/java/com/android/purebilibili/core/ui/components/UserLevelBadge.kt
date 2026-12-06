package com.android.purebilibili.core.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.util.localizedString

internal enum class UserLevelBadgeAsset {
    LEVEL_0,
    LEVEL_1,
    LEVEL_2,
    LEVEL_3,
    LEVEL_4,
    LEVEL_5,
    LEVEL_6,
    LEVEL_6_SENIOR
}

internal fun resolveUserLevelBadgeAsset(
    level: Int,
    isSeniorMember: Boolean
): UserLevelBadgeAsset? {
    return when {
        isSeniorMember && level == 6 -> UserLevelBadgeAsset.LEVEL_6_SENIOR
        level == 0 -> UserLevelBadgeAsset.LEVEL_0
        level == 1 -> UserLevelBadgeAsset.LEVEL_1
        level == 2 -> UserLevelBadgeAsset.LEVEL_2
        level == 3 -> UserLevelBadgeAsset.LEVEL_3
        level == 4 -> UserLevelBadgeAsset.LEVEL_4
        level == 5 -> UserLevelBadgeAsset.LEVEL_5
        level == 6 -> UserLevelBadgeAsset.LEVEL_6
        else -> null
    }
}

private fun resolveUserLevelBadgeResId(asset: UserLevelBadgeAsset): Int {
    return when (asset) {
        UserLevelBadgeAsset.LEVEL_0 -> R.drawable.lv0
        UserLevelBadgeAsset.LEVEL_1 -> R.drawable.lv1
        UserLevelBadgeAsset.LEVEL_2 -> R.drawable.lv2
        UserLevelBadgeAsset.LEVEL_3 -> R.drawable.lv3
        UserLevelBadgeAsset.LEVEL_4 -> R.drawable.lv4
        UserLevelBadgeAsset.LEVEL_5 -> R.drawable.lv5
        UserLevelBadgeAsset.LEVEL_6 -> R.drawable.lv6
        UserLevelBadgeAsset.LEVEL_6_SENIOR -> R.drawable.lv6_s
    }
}

@Composable
fun UserLevelBadge(
    level: Int,
    isSeniorMember: Boolean = false,
    modifier: Modifier = Modifier,
    height: Dp = 11.dp
) {
    val badgeAsset = resolveUserLevelBadgeAsset(
        level = level,
        isSeniorMember = isSeniorMember
    )
    if (badgeAsset != null) {
        Image(
            bitmap = ImageBitmap.imageResource(id = resolveUserLevelBadgeResId(badgeAsset)),
            contentDescription = localizedString(R.string.w17_level_badge_fmt, "等级$level", level),
            modifier = modifier.height(height),
            filterQuality = FilterQuality.None
        )
        return
    }

    LegacyUserLevelBadge(
        level = level,
        modifier = modifier
    )
}

@Composable
private fun LegacyUserLevelBadge(
    level: Int,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .clip(AppShapes.container(ContainerLevel.Tag))
            .background(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        colorScheme.secondaryContainer,
                        colorScheme.secondaryContainer
                    )
                )
            )
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = "LV$level",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = colorScheme.onSecondaryContainer
        )
    }
}
