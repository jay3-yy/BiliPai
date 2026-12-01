package com.android.purebilibili.feature.home.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import com.android.purebilibili.feature.audio.screen.resolveAudioNowPlayingPresenceAnimationSpec
import com.android.purebilibili.feature.audio.screen.resolveAudioNowPlayingPresenceEnterSpringSpec
import kotlinx.coroutines.flow.collect

typealias LinkedDockNowPlayingSlot = @Composable (
    modifier: Modifier,
    dockMergeProgress: () -> Float,
    iconOnlyProgress: () -> Float,
    onCompactClick: (() -> Unit)?,
    layoutStable: Boolean,
    interactive: Boolean,
) -> Unit

internal suspend fun collectLinkedDockScroll(
    offset: FloatState,
    scrolling: State<Boolean>,
    enabled: () -> Boolean,
    onScroll: (offsetPx: Float, deltaPx: Float, accumulatedPx: Float) -> Boolean,
) {
    var previous = offset.floatValue
    var accumulated = 0f
    snapshotFlow { offset.floatValue to scrolling.value }.collect { (position, active) ->
        val delta = position - previous
        previous = position
        if (!active || !enabled()) {
            accumulated = 0f
        } else {
            accumulated = accumulateDockScroll(accumulated, delta)
            if (onScroll(position, delta, accumulated)) accumulated = 0f
        }
    }
}

internal data class LinkedDockPlaybackPresence(
    val progress: Animatable<Float, AnimationVector1D>,
    val entering: State<Boolean>,
    val retainingSlot: Boolean,
    val content: LinkedDockNowPlayingSlot?,
)

@Composable
internal fun rememberLinkedDockPlaybackPresence(
    content: LinkedDockNowPlayingSlot?,
    animatePresence: Boolean,
    reduceMotion: Boolean,
): LinkedDockPlaybackPresence {
    val hasAudio = content != null
    val presence = remember { Animatable(if (hasAudio) 1f else 0f) }
    val entering = remember { mutableStateOf(false) }
    var retainSlot by remember { mutableStateOf(hasAudio) }
    var retainedContent by remember { mutableStateOf(content) }
    LaunchedEffect(hasAudio, animatePresence, reduceMotion) {
        val target = if (hasAudio) 1f else 0f
        if (!animatePresence || presence.value == target) {
            entering.value = false
            presence.snapTo(target)
            retainSlot = hasAudio
        } else if (hasAudio) {
            retainSlot = true
            if (reduceMotion) {
                entering.value = false
                presence.snapTo(1f)
            } else {
                entering.value = true
                presence.animateTo(1f, resolveAudioNowPlayingPresenceEnterSpringSpec())
                entering.value = false
            }
        } else {
            entering.value = false
            presence.animateTo(
                targetValue = 0f,
                animationSpec = resolveAudioNowPlayingPresenceAnimationSpec(active = false, reduceMotion = reduceMotion),
            )
            retainSlot = false
        }
    }
    SideEffect {
        if (content != null || !retainSlot) retainedContent = content
    }
    return LinkedDockPlaybackPresence(
        progress = presence,
        entering = entering,
        retainingSlot = retainSlot,
        content = content ?: retainedContent.takeIf { retainSlot },
    )
}
