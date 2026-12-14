package com.android.purebilibili.feature.home.components.cards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.android.purebilibili.core.util.CardPositionManager
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield

/** Transient input state; the clicked navigation source is retained separately by identity. */
internal class VideoCardSourceInteraction {
    private var pressed by mutableStateOf(false)
    var clickPending by mutableStateOf(false)
        private set
    val preparing: Boolean get() = pressed || clickPending

    fun press() { pressed = true }
    fun release() { pressed = false }
    private var pendingClickNs: Long? = null
    fun clickTimeNs(): Long = pendingClickNs ?: System.nanoTime()

    fun requestClick() {
        if (!clickPending) pendingClickNs = System.nanoTime()
        clickPending = true
    }
    fun cancel() {
        pressed = false
        pendingClickNs = null
        clickPending = false
    }
}

/** 快照允许准备时等待录制；滚动或图片加载门控只控制快照，不能丢弃已收到的点击。 */
@Composable
internal fun VideoCardPreparedClickEffect(
    interaction: VideoCardSourceInteraction,
    capture: VideoCardCaptureState?,
    allowed: Boolean,
    onClick: () -> Unit,
) {
    val currentOnClick by rememberUpdatedState(onClick)
    LaunchedEffect(interaction, interaction.clickPending, capture, allowed) {
        if (!interaction.clickPending) {
            if (!allowed) interaction.cancel()
            return@LaunchedEffect
        }
        if (allowed) {
            if (capture == null) return@LaunchedEffect
            if (!capture.sourceRecorded) {
                withTimeoutOrNull(64L) {
                    capture.awaitSourceRecorded()
                }
                // 录制可能在 draw 内唤醒协程，先回到 UI 队列。按下时已录好的图层无需再排队。
                yield()
            }
        }
        // No suspension between this check, freezing the source and starting navigation.
        if (interaction.clickPending) {
            // 网格卡在录制完成后才登记来源，等待期间已登记的新点击优先。
            val latest = CardPositionManager.lastClickedVideoPixelOwner
            if (latest == null || latest.clickNs <= interaction.clickTimeNs()) currentOnClick()
            interaction.cancel()
        }
    }
}
