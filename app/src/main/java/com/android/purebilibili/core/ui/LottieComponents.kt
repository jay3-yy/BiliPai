// 文件路径: core/ui/LottieComponents.kt
package com.android.purebilibili.core.ui

import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppButton

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.compose.*
import com.android.purebilibili.core.plugin.skin.LocalUiSkinState
import com.android.purebilibili.core.plugin.skin.UiSkinAnimatedAsset
import com.android.purebilibili.core.plugin.skin.UiSkinSurface
import com.android.purebilibili.core.plugin.skin.assetPath

/**
 *  Lottie 动画加载器
 * 使用在线 Lottie 动画 URL
 */
object LottieUrls {
    //  通用状态动画
    const val SUCCESS = "https://assets4.lottiefiles.com/packages/lf20_jbrw3hcz.json"
    const val ERROR = "https://assets1.lottiefiles.com/packages/lf20_cr9slsdh.json"

    //  新手引导页面动画
    const val THEME_COLORS = "https://assets5.lottiefiles.com/packages/lf20_jtbfg2nb.json"  // 彩虹渐变
    const val VIDEO_PLAY = "https://assets8.lottiefiles.com/packages/lf20_khzniaya.json"  // 播放按钮
}

/**
 *  通用 Lottie 动画组件
 */
@Composable
fun LottieAnimation(
    url: String,
    modifier: Modifier = Modifier,
    size: Dp = 100.dp,
    iterations: Int = LottieConstants.IterateForever,
    autoPlay: Boolean = true
) {
    val animationGate = rememberDecorativeAnimationGate()
    val composition by rememberLottieComposition(
        spec = LottieCompositionSpec.Url(url)
    )
    val progressState = animateLottieCompositionAsState(
        composition = composition,
        iterations = iterations,
        isPlaying = autoPlay && animationGate.active,
        restartOnPlay = false,
    )
    
    com.airbnb.lottie.compose.LottieAnimation(
        composition = composition,
        progress = { progressState.value },
        modifier = modifier.size(size).then(animationGate.modifier)
    )
}
/**
 *  加载动画组件（按 UI 预设分发：iOS 吉祥物 / MD3 LoadingIndicator / Miuix 进度环）
 */
@Composable
fun LoadingAnimation(
    modifier: Modifier = Modifier,
    size: Dp = 80.dp,
    text: String? = null
) {
    val uiSkinState = LocalUiSkinState.current
    val skinLoadingPath = uiSkinState.assetPath(UiSkinSurface.LOADING_INDICATOR) {
        it.loadingAnimation ?: it.loadingFrame
    }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (skinLoadingPath != null) {
            UiSkinAnimatedAsset(
                path = skinLoadingPath,
                size = size,
                contentDescription = stringResource(R.string.w8s_loading),
            )
        } else {
            AdaptiveLoadingIndicator(
                size = size,
                strokeWidth = 2.4.dp,
            )
        }
        if (text != null) {
            Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
            AppText(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
        }
    }
}

/**
 * Theme-aware loading indicator entry used across feature screens.
 *
 * Historically iOS-only cute person; now routes through [AdaptiveLoadingIndicator]
 * so MD3 uses the official morphing [androidx.compose.material3.LoadingIndicator]
 * (dynamic primary) and Miuix uses native progress chrome. iOS keeps the mascot.
 *
 * @param size optional visual size. Prefer this over [Modifier.size] so compact
 *   slots (≤ 32.dp) can select the compact circular recipe on MD3/Miuix.
 */
@Composable
fun CutePersonLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    strokeWidth: Dp = 2.dp,
    size: Dp? = null,
) {
    val uiSkinState = LocalUiSkinState.current
    val skinLoadingPath = uiSkinState.assetPath(UiSkinSurface.LOADING_INDICATOR) {
        it.loadingAnimation ?: it.loadingFrame
    }
    if (skinLoadingPath != null && (size == null || size >= 28.dp)) {
        UiSkinAnimatedAsset(
            path = skinLoadingPath,
            size = size ?: 36.dp,
            contentDescription = stringResource(R.string.w8s_loading),
            modifier = modifier,
        )
        return
    }
    AdaptiveLoadingIndicator(
        modifier = modifier,
        size = size,
        color = color,
        strokeWidth = strokeWidth,
    )
}

@Composable
fun EmptyState(
    message: String = stringResource(R.string.w8s_empty_content),
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    subtitle: String? = null,
) {
    ContentStateViewport(
        modifier = modifier.fillMaxWidth().padding(AppSpacingTokens.DoubleExtraLarge)
    ) {
        AppText(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
            AppText(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (actionText != null && onAction != null) {
            Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
            com.android.purebilibili.core.ui.components.AppTextButton(onClick = onAction) {
                AppText(text = actionText)
            }
        }
    }
}

@Composable
fun ErrorState(
    message: String = stringResource(R.string.w8s_load_failed),
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    ContentStateViewport(
        modifier = modifier.fillMaxWidth().padding(AppSpacingTokens.DoubleExtraLarge)
    ) {
        AppText(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (onRetry != null) {
            Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
            AppButton(onClick = onRetry) {
                AppText(stringResource(R.string.w8s_action_retry))
            }
        }
    }
}

/**
 *  成功动画
 */
@Composable
fun SuccessAnimation(
    modifier: Modifier = Modifier,
    size: Dp = 80.dp,
    onFinished: () -> Unit = {}
) {
    val animationGate = rememberDecorativeAnimationGate()
    var finished by remember { mutableStateOf(false) }
    val latestOnFinished by androidx.compose.runtime.rememberUpdatedState(onFinished)
    
    val composition by rememberLottieComposition(
        spec = LottieCompositionSpec.Url(LottieUrls.SUCCESS)
    )
    val progressState = animateLottieCompositionAsState(
        composition = composition,
        iterations = 1,
        isPlaying = animationGate.active,
        restartOnPlay = false,
    )
    
    LaunchedEffect(progressState, animationGate.active) {
        if (!animationGate.active) return@LaunchedEffect
        androidx.compose.runtime.snapshotFlow { progressState.value }.collect { value ->
            if (value == 1f && !finished) {
                finished = true
                latestOnFinished()
            }
        }
    }
    
    com.airbnb.lottie.compose.LottieAnimation(
        composition = composition,
        progress = { progressState.value },
        modifier = modifier.size(size).then(animationGate.modifier)
    )
}
