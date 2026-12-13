package com.android.purebilibili.core.ui.liquidglass.backdrop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.ui.blur.ChromeBackdropSource
import com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed
import com.android.purebilibili.core.ui.blur.LocalFoldableChromeBackdropPaused
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.core.ui.liquidglass.policy.GlassQualityTier
import com.android.purebilibili.core.ui.liquidglass.policy.LocalGlassQualityTier
import top.yukonga.miuix.kmp.blur.Backdrop

/**
 * 纯状态机：按活跃消费者引用计数、页面曝光、折叠屏瞬态与运行预算共同决定是否录制背景。
 * 消费者计数归零即立刻停录，避免静态页面或遮挡页面浪费离屏 RenderTarget。
 */
@Stable
class BackdropRecordingController(
    private val drawContentToScreen: Boolean = true,
) {
    private val activeTokens = LinkedHashSet<Any>()
    var activeConsumerCount: Int by mutableIntStateOf(0)
        private set
    var recordingAllowed: Boolean by mutableStateOf(true)
        private set
    var foldablePaused: Boolean by mutableStateOf(false)
        private set
    var qualityTier: GlassQualityTier by mutableStateOf(GlassQualityTier.T3_FULL)
        private set

    val shouldRecord: Boolean
        get() = activeConsumerCount > 0 &&
            recordingAllowed &&
            qualityTier.allowsRealtimeBackdrop &&
            (!drawContentToScreen || !foldablePaused)

    fun acquire(token: Any) {
        if (activeTokens.add(token)) {
            activeConsumerCount = activeTokens.size
        }
    }

    fun release(token: Any) {
        if (activeTokens.remove(token)) {
            activeConsumerCount = activeTokens.size
        }
    }

    fun updateEnvironment(
        recordingAllowed: Boolean,
        foldablePaused: Boolean,
        qualityTier: GlassQualityTier,
    ) {
        this.recordingAllowed = recordingAllowed
        this.foldablePaused = foldablePaused
        this.qualityTier = qualityTier
    }
}

/**
 * 基于 `miuix-blur` 封装的统一背景源：
 * - 底层仍复用 `rememberChromeBackdropSource`（单点隔离 `rememberLayerBackdrop`）；
 * - 上层统一提供引用计数按需录制与就绪状态查询；
 * - 后续升级 `miuix-blur` 至 `0.9.5-rc06+` 的 `onDrawUnderlay` 时仅修改适配器单点。
 */
@Stable
class BackdropGraphSource internal constructor(
    val controller: BackdropRecordingController,
    private val chromeSource: ChromeBackdropSource,
) {
    val backdrop: Backdrop get() = chromeSource.backdrop
    val modifier: Modifier get() = chromeSource.modifier
    val isReady: Boolean get() = controller.shouldRecord && chromeSource.isReady
}

@Composable
fun rememberBackdropGraphSource(
    drawContentToScreen: Boolean = true,
    recordingBackground: Color = Color.Unspecified,
    isolateContentDrawing: Boolean = false,
    rasterizeContent: Boolean = false,
    backdropBackground: Color = Color.Unspecified,
    drawScreenContentDirectly: Boolean = false,
    alwaysActive: Boolean = false,
    recordingAllowed: Boolean = LocalChromeBackdropRecordingAllowed.current,
): BackdropGraphSource {
    val controller = remember(drawContentToScreen) {
        BackdropRecordingController(drawContentToScreen = drawContentToScreen)
    }
    val foldablePaused = LocalFoldableChromeBackdropPaused.current
    val qualityTierState = LocalGlassQualityTier.current
    val realtimeAllowed by remember(qualityTierState) {
        androidx.compose.runtime.derivedStateOf { qualityTierState.value.allowsRealtimeBackdrop }
    }
    controller.updateEnvironment(
        recordingAllowed = recordingAllowed,
        foldablePaused = foldablePaused,
        qualityTier = if (realtimeAllowed) GlassQualityTier.T3_FULL else GlassQualityTier.T0_SAFE,
    )
    if (alwaysActive) {
        val permanentToken = remember { Any() }
        DisposableEffect(controller, permanentToken) {
            controller.acquire(permanentToken)
            onDispose { controller.release(permanentToken) }
        }
    }
    val chromeSource = rememberChromeBackdropSource(
        drawContentToScreen = drawContentToScreen,
        recordingBackground = recordingBackground,
        isolateContentDrawing = isolateContentDrawing,
        recordingEnabled = controller.shouldRecord,
        rasterizeContent = rasterizeContent,
        backdropBackground = backdropBackground,
        drawScreenContentDirectly = drawScreenContentDirectly,
    )
    return remember(controller, chromeSource) {
        BackdropGraphSource(controller = controller, chromeSource = chromeSource)
    }
}

/** 玻璃消费者在可见且启用时声明对背景源的占用，隐藏或退出组合时自动释放。 */
@Composable
fun AcquireBackdropConsumer(
    source: BackdropGraphSource?,
    active: Boolean = true,
) {
    val token = remember { Any() }
    DisposableEffect(source, active, token) {
        if (source != null && active) {
            source.controller.acquire(token)
        }
        onDispose {
            source?.controller?.release(token)
        }
    }
}

/**
 * 声明式 Sibling 采样宿主：
 * 结构上强制 [content] 与 [overlay] 为兄弟节点，防止玻璃覆盖层误采样自身。
 */
@Composable
fun BackdropSiblingHost(
    source: BackdropGraphSource,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
    overlay: @Composable BoxScope.(BackdropGraphSource) -> Unit,
) {
    Box(modifier = modifier) {
        Box(modifier = Modifier.matchParentSize().then(source.modifier), content = content)
        overlay(source)
    }
}
