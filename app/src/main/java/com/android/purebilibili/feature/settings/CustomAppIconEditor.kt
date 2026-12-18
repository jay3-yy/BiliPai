package com.android.purebilibili.feature.settings

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddToHomeScreen
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.store.clearCustomAppIcon
import com.android.purebilibili.core.store.getCustomAppIconUpdatedAt
import com.android.purebilibili.core.store.hasCustomAppIcon
import com.android.purebilibili.core.store.loadCustomAppIconLayer
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppPrimaryButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.rememberAppPhotoIcon
import com.android.purebilibili.core.util.PickGalleryVisualMedia
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun CustomAppIconShortcutOutcome.messageResId(): Int = when (this) {
    CustomAppIconShortcutOutcome.PIN_REQUESTED -> R.string.custom_icon_pin_requested
    CustomAppIconShortcutOutcome.UPDATED -> R.string.custom_icon_updated
    CustomAppIconShortcutOutcome.UNSUPPORTED -> R.string.custom_icon_pin_unsupported
    CustomAppIconShortcutOutcome.FAILED -> R.string.custom_icon_pin_failed
}

/**
 * 应用图标设置页里的“自定义图片图标”卡片。
 * 选择图片 -> 居中裁切生成自适应图标图层并保存 -> 自动添加/更新桌面上的自定义图标快捷方式。
 */
@Composable
@Suppress("DEPRECATION") // 项目内置图标子集未包含 AutoMirrored 版 AddToHomeScreen
internal fun CustomAppIconEditor(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val photoIcon = rememberAppPhotoIcon()
    val pinSupported = remember(context) { isCustomAppIconShortcutSupported(context) }

    var version by remember { mutableLongStateOf(getCustomAppIconUpdatedAt(context)) }
    var hasIcon by remember { mutableStateOf(hasCustomAppIcon(context)) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(version) {
        val loaded = withContext(Dispatchers.IO) { loadCustomAppIconPreview(context) }
        preview = loaded
        if (version > 0L) {
            hasIcon = loaded != null
        }
    }

    val picker = rememberLauncherForActivityResult(PickGalleryVisualMedia()) { uri ->
        if (uri == null || busy) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            try {
                val layer = withContext(Dispatchers.IO) { saveCustomAppIconFromUri(context, uri) }
                if (layer == null) {
                    AppStatusPillBus.showOrToast(context, context.getString(R.string.custom_icon_pick_failed))
                    return@launch
                }
                val outcome = applyCustomAppIconShortcut(context, layer)
                version = getCustomAppIconUpdatedAt(context)
                hasIcon = true
                AppStatusPillBus.showOrToast(context, context.getString(outcome.messageResId()))
            } finally {
                busy = false
            }
        }
    }

    fun pickImage() {
        if (busy) return
        picker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    fun pinToHome() {
        if (busy || !hasIcon) return
        busy = true
        scope.launch {
            try {
                val layer = withContext(Dispatchers.IO) { loadCustomAppIconLayer(context) }
                val outcome = if (layer == null) {
                    CustomAppIconShortcutOutcome.FAILED
                } else {
                    requestPinCustomAppIconShortcut(context, layer)
                }
                AppStatusPillBus.showOrToast(context, context.getString(outcome.messageResId()))
            } finally {
                busy = false
            }
        }
    }

    fun removeCustomIcon() {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val removed = withContext(Dispatchers.IO) {
                    val shortcutsRemoved = removeCustomAppIconShortcuts(context)
                    val fileCleared = clearCustomAppIcon(context)
                    shortcutsRemoved && fileCleared
                }
                if (removed) {
                    version = 0L
                    hasIcon = false
                    preview = null
                    AppStatusPillBus.showOrToast(context, context.getString(R.string.custom_icon_removed))
                } else {
                    AppStatusPillBus.showOrToast(context, context.getString(R.string.custom_icon_remove_failed))
                }
            } finally {
                busy = false
            }
        }
    }

    Column(
        modifier = modifier
            .clip(AppShapes.container(ContainerLevel.Card))
            .background(AppSurfaceTokens.cardContainer())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val iconShape = AppShapes.container(ContainerLevel.Dialog)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(iconShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                val bitmap = preview
                if (bitmap != null && hasIcon) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.custom_icon_title),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    AppIcon(
                        imageVector = photoIcon,
                        contentDescription = null,
                        tint = AppContentColors.secondaryText(),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AppText(
                    text = stringResource(R.string.custom_icon_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                AppText(
                    text = stringResource(
                        if (hasIcon) R.string.custom_icon_status_active else R.string.custom_icon_summary
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = AppContentColors.secondaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AppPrimaryButton(
                text = stringResource(
                    if (hasIcon) R.string.custom_icon_change else R.string.custom_icon_pick
                ),
                onClick = { pickImage() },
                enabled = !busy,
                isLoading = busy,
            )
        }

        if (hasIcon) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (pinSupported) {
                    AppTextButton(
                        onClick = { pinToHome() },
                        enabled = !busy,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.AddToHomeScreen,
                            contentDescription = null,
                            tint = AppContentColors.accent(),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        AppText(
                            text = stringResource(R.string.custom_icon_pin_to_home),
                            style = MaterialTheme.typography.labelMedium,
                            color = AppContentColors.accent(),
                        )
                    }
                }
                AppTextButton(
                    onClick = { removeCustomIcon() },
                    enabled = !busy,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    AppText(
                        text = stringResource(R.string.custom_icon_remove),
                        style = MaterialTheme.typography.labelMedium,
                        color = AppContentColors.secondaryText(),
                    )
                }
            }
        }

        AppText(
            text = stringResource(R.string.custom_icon_hint),
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText(),
        )
    }
}
