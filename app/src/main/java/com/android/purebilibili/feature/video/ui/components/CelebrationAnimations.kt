package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.rememberAppLikeFilledIcon
import com.android.purebilibili.core.ui.rememberDecorativeAnimationGate

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.android.purebilibili.core.ui.components.AppIcon
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import com.android.purebilibili.core.plugin.skin.LocalUiSkinState
import com.android.purebilibili.core.plugin.skin.UiSkinAnimatedAsset
import com.android.purebilibili.core.plugin.skin.UiSkinSurface
import com.android.purebilibili.core.plugin.skin.assetPath
import kotlinx.coroutines.delay
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

@Composable
fun LikeBurstAnimation(
    visible: Boolean,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
    onAnimationEnd: () -> Unit = {}
) {
    if (!visible) return

    val skinLikeEffectPath = LocalUiSkinState.current.assetPath(UiSkinSurface.LIKE_EFFECT) {
        it.likeEffectAnimation ?: it.likeEffectPreview
    }
    val finish by rememberUpdatedState(onAnimationEnd)
    val displayDurationMs = if (reducedMotion) 300L else 800L
    LaunchedEffect(skinLikeEffectPath, displayDurationMs) {
        delay(displayDurationMs)
        finish()
    }
    if (skinLikeEffectPath != null) {
        UiSkinAnimatedAsset(
            path = skinLikeEffectPath,
            modifier = modifier,
            size = size,
            iterations = 1,
            contentDescription = null,
        )
    } else {
        Box(modifier.size(size), contentAlignment = Alignment.Center) {
            AppIcon(
                imageVector = rememberAppLikeFilledIcon(),
                contentDescription = null,
                tint = AppContentColors.accent(),
                modifier = Modifier.size(32.dp),
            )
        }
    }
}

@Composable
fun TripleSuccessAnimation(
    visible: Boolean,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier,
    onAnimationEnd: () -> Unit = {},
) {
    if (!visible) return

    val finish by rememberUpdatedState(onAnimationEnd)
    val visibility = rememberDecorativeAnimationGate(
        respectComponentMotion = false,
        respectSystemReduceMotion = false,
    )
    LaunchedEffect(visibility.active, reducedMotion) {
        if (!visibility.active) return@LaunchedEffect
        delay(if (reducedMotion) 400L else 650L)
        finish()
    }
    AppSurface(
        modifier = modifier.then(visibility.modifier),
        shape = AppShapes.container(ContainerLevel.Card),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        AppText(
            text = stringResource(R.string.w10v_triple_complete_excl),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
        )
    }
}
