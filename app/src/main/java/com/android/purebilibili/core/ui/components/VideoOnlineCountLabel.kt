package com.android.purebilibili.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R

private val VideoOnlineCountIconSize = 12.dp
private val VideoOnlineCountIconSpacing = 3.dp
internal val VideoOnlineCountLeadingWidth = VideoOnlineCountIconSize + VideoOnlineCountIconSpacing

@Composable
internal fun videoOnlineCountIcon(): ImageVector = ImageVector.vectorResource(R.drawable.ph_users_24)

@Composable
internal fun VideoOnlineCountLabel(
    color: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(VideoOnlineCountIconSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(
            imageVector = videoOnlineCountIcon(),
            contentDescription = null,
            modifier = Modifier.size(VideoOnlineCountIconSize),
            tint = color,
        )
        content()
    }
}
