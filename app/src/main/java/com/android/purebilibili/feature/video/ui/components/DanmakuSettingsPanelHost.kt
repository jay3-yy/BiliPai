package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.theme.AppUiStyle
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.android.purebilibili.core.ui.AppDialogWindowExitEffect
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.ModalWindowBackHandler
import com.android.purebilibili.core.ui.ModalWindowBlurBehindEffect
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.Backdrop
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

internal val LocalDanmakuPanelBlurBackdrop = compositionLocalOf<Backdrop?> { null }

@Composable
internal fun DanmakuSettingsPanelHost(
    isFullscreen: Boolean,
    layoutPolicy: DanmakuSettingsPanelLayoutPolicy,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    source: com.android.purebilibili.core.ui.components.AppGlassMenuSource? =
        com.android.purebilibili.core.ui.components.LocalAppGlassMenuSource.current,
    uiStyle: AppUiStyle = AppUiStyle.MATERIAL3,
    allowUserDismiss: () -> Boolean = { true },
    content: @Composable (requestDismiss: () -> Unit) -> Unit,
) {
    val config = LocalAppThemeConfig.current
    val useNativeControls = uiStyle == AppUiStyle.MIUIX
    val blurContainerOnly = isFullscreen && layoutPolicy.anchor == DanmakuSettingsPanelAnchor.End
    val useBlurredNativePanel = blurContainerOnly && config.popupGlassEnabled &&
        android.os.Build.VERSION.SDK_INT >= 33
    if (!blurContainerOnly && com.android.purebilibili.core.ui.components.AppGlassMenu(
            expanded = true,
            onDismissRequest = onDismiss,
            title = stringResource(R.string.w9v_danmaku_settings_title),
            source = source,
            placement = if (source?.isAvailable == true) {
                com.android.purebilibili.core.ui.components.AppGlassMenuPlacement.ANCHOR_END
            } else if (isFullscreen) com.android.purebilibili.core.ui.components.AppGlassMenuPlacement.END
            else com.android.purebilibili.core.ui.components.AppGlassMenuPlacement.CENTER,
            minWidth = layoutPolicy.minWidthDp.dp,
            maxWidth = layoutPolicy.maxWidthDp.dp,
            maxHeight = layoutPolicy.maxHeightDp.dp,
            modifier = modifier,
            interactiveContent = true,
            allowUserDismiss = allowUserDismiss,
        ) {
            CompositionLocalProvider(LocalPlayerGlassSettingsSurface provides true) {
                PlayerNativeMenuTheme(uiStyle, useNativeControls = useNativeControls) { content(onDismiss) }
            }
        }) return
    val offset = remember { androidx.compose.animation.core.Animatable(1f, visibilityThreshold = 0.001f) }
    val reduceMotion = rememberSystemReduceMotion() || !LocalComponentMotionEnabled.current
    val motion = if (reduceMotion) snap<Float>() else AppMotionTokens.resolveInteractivePanelSpring(uiStyle)
    var gestureStart by remember { mutableFloatStateOf(0f) }
    var closing by remember { mutableStateOf(false) }
    var settlement by remember { mutableStateOf<Job?>(null) }
    val gestureProgressChannel = remember {
        kotlinx.coroutines.channels.Channel<Float>(kotlinx.coroutines.channels.Channel.CONFLATED)
    }
    val scope = rememberCoroutineScope()
    val latestDismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(offset) {
        for (targetOffset in gestureProgressChannel) {
            if (!closing) {
                offset.snapTo(targetOffset)
            }
        }
    }
    fun settle(target: Float) {
        gestureProgressChannel.tryReceive()
        settlement?.cancel()
        settlement = scope.launch {
            offset.animateTo(target, animationSpec = motion)
            if (target == 1f) latestDismiss()
        }
    }
    val dismiss: () -> Unit = {
        if (!closing) {
            if (allowUserDismiss()) {
                closing = true
                settle(1f)
            } else {
                settle(0f)
            }
        }
    }
    LaunchedEffect(Unit) { settle(0f) }
    val panel: @Composable (Modifier) -> Unit = { panelModifier ->
        ModalWindowBackHandler(
            enabled = useBlurredNativePanel || !closing,
            predictive = !reduceMotion && !closing,
            onStarted = {
                if (!closing) {
                    settlement?.cancel()
                    gestureStart = offset.value
                }
            },
            onProgress = { progress ->
                if (!closing) {
                    val targetOffset = (gestureStart + (1f - gestureStart) * progress * 0.25f).coerceIn(0f, 1f)
                    gestureProgressChannel.trySend(targetOffset)
                }
            },
            onCancelled = { if (!closing) settle(0f) },
            onCompleted = dismiss,
        )
        Box(
            modifier = panelModifier.fillMaxSize(),
            contentAlignment = when (layoutPolicy.anchor) {
                DanmakuSettingsPanelAnchor.Bottom -> Alignment.BottomCenter
                DanmakuSettingsPanelAnchor.End -> Alignment.CenterEnd
                DanmakuSettingsPanelAnchor.Center -> Alignment.Center
            },
        ) {
            Box(
                Modifier.matchParentSize()
                    .graphicsLayer { alpha = (1f - offset.value).coerceIn(0f, 1f) }
                    .background(Color.Black.copy(alpha = 0.32f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = dismiss,
                    ),
            )
            Box(Modifier.graphicsLayer {
                val fraction = offset.value.coerceIn(0f, 1f)
                if (layoutPolicy.anchor == DanmakuSettingsPanelAnchor.End) {
                    translationX = size.width * fraction
                } else {
                    translationY = size.height * fraction
                }
            }) { content(dismiss) }
        }
    }
    if (useBlurredNativePanel) {
        // 同窗采样播放器背景，面板内容继续使用原生控件和布局。
        val backdrop = com.android.purebilibili.core.ui.components.LocalAppGlassMenuBackdrop.current
        CompositionLocalProvider(
            LocalAppThemeConfig provides config.copy(liquidGlassEnabled = false, popupGlassEnabled = false),
            LocalDanmakuPanelBlurBackdrop provides backdrop,
            LocalPlayerGlassSettingsSurface provides false,
        ) {
            PlayerNativeMenuTheme(uiStyle, useNativeControls = useNativeControls) {
                val danmakuPaneTitle = stringResource(R.string.w9v_danmaku_settings_title)
    panel(modifier.zIndex(1f).semantics { paneTitle = danmakuPaneTitle })
            }
        }
    } else {
        PlayerNativeMenuTheme(uiStyle, useNativeControls = useNativeControls) {
            Dialog(
                onDismissRequest = dismiss,
                properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
            ) {
                AppDialogWindowExitEffect(offset.asState())
                ModalWindowBlurBehindEffect(enabled = false)
                com.android.purebilibili.core.ui.AppPopupWindowHost(enableWindowMaterial = false) {
                    panel(modifier)
                }
            }
        }
    }
}
