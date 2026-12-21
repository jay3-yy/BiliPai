package com.android.purebilibili.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.wallpaper.WallpaperMedia
import com.android.purebilibili.core.ui.wallpaper.WallpaperTransform
import com.android.purebilibili.core.ui.wallpaper.rememberIsStaticWallpaper
import com.android.purebilibili.feature.profile.ALPINE_PAGE_WALLPAPER_URI

/**
 * 外观设置页「深色模式壁纸」配置行：未设置时跟随默认壁纸，设置后深色模式自动切换。
 */
@Composable
internal fun HomeDarkWallpaperRow(
    darkUri: String,
    previewTransform: WallpaperTransform,
    onPick: () -> Unit,
    onAdjust: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isStatic = rememberIsStaticWallpaper(darkUri)
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onPick)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(AppShapes.container(ContainerLevel.Field))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                if (darkUri.isNotBlank() && isStatic) {
                    WallpaperMedia(
                        uri = darkUri,
                        playbackEnabled = false,
                        transformProvider = { previewTransform },
                        imageModel = ImageRequest.Builder(context)
                            .data(darkUri)
                            .crossfade(true)
                            .build(),
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIcon(
                            rememberSettingsSemanticIcon(SettingsIconRole.HOME_WALLPAPER),
                            contentDescription = null,
                            tint = AppContentColors.secondaryText(),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = stringResource(R.string.appearance_home_wallpaper_dark_title),
                    style = MaterialTheme.typography.bodyLarge,
                    color = AppContentColors.primaryText(),
                )
                AppText(
                    text = when {
                        darkUri == ALPINE_PAGE_WALLPAPER_URI ->
                            stringResource(R.string.appearance_home_wallpaper_dark_alpine)
                        darkUri.isNotBlank() ->
                            stringResource(R.string.appearance_home_wallpaper_dark_custom)
                        else ->
                            stringResource(R.string.appearance_home_wallpaper_dark_follow_default)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }

            AppIcon(
                rememberSettingsVector(R.drawable.ph_caret_right_24, R.drawable.ms_keyboard_arrow_right_24),
                contentDescription = null,
                tint = AppContentColors.secondaryText().copy(alpha = 0.5f),
                modifier = Modifier.size(16.dp),
            )
        }

        if (darkUri.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppTextButton(onClick = onAdjust) {
                    AppText(stringResource(R.string.appearance_home_wallpaper_transform))
                }
                AppTextButton(onClick = onClear) {
                    AppText(stringResource(R.string.appearance_home_wallpaper_dark_clear))
                }
            }
        }
    }
}
