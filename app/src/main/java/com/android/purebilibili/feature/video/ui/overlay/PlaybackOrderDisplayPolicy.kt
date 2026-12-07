package com.android.purebilibili.feature.video.ui.overlay

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.store.PlaybackCompletionBehavior

@StringRes
private fun PlaybackCompletionBehavior.localizedLabelRes(): Int = when (this) {
    PlaybackCompletionBehavior.STOP_AFTER_CURRENT -> R.string.pb_comp_stop
    PlaybackCompletionBehavior.PLAY_IN_ORDER -> R.string.pb_comp_order
    PlaybackCompletionBehavior.REPEAT_ONE -> R.string.pb_comp_repeat_one
    PlaybackCompletionBehavior.LOOP_PLAYLIST -> R.string.pb_comp_loop_list
    PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC -> R.string.pb_comp_auto
}

internal fun resolvePlaybackOrderDisplayLabel(
    behavior: PlaybackCompletionBehavior,
    compact: Boolean,
    context: Context? = null,
): String {
    if (!compact) return context?.getString(behavior.localizedLabelRes()) ?: behavior.label
    return when (behavior) {
        PlaybackCompletionBehavior.STOP_AFTER_CURRENT -> context?.getString(R.string.w9v_order_compact_pause) ?: "暂停"
        PlaybackCompletionBehavior.PLAY_IN_ORDER -> context?.getString(R.string.w9v_order_compact_order) ?: "顺播"
        PlaybackCompletionBehavior.REPEAT_ONE -> context?.getString(R.string.w9v_order_compact_repeat_one) ?: "单循"
        PlaybackCompletionBehavior.LOOP_PLAYLIST -> context?.getString(R.string.w9v_order_compact_loop_list) ?: "列循"
        PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC -> context?.getString(R.string.w9v_order_compact_continue) ?: "连播"
    }
}

@Composable
internal fun localizedPlaybackOrderDisplayLabel(
    behavior: PlaybackCompletionBehavior,
    compact: Boolean,
): String {
    if (!compact) return stringResource(behavior.localizedLabelRes())
    return stringResource(
        when (behavior) {
            PlaybackCompletionBehavior.STOP_AFTER_CURRENT -> R.string.w9v_order_compact_pause
            PlaybackCompletionBehavior.PLAY_IN_ORDER -> R.string.w9v_order_compact_order
            PlaybackCompletionBehavior.REPEAT_ONE -> R.string.w9v_order_compact_repeat_one
            PlaybackCompletionBehavior.LOOP_PLAYLIST -> R.string.w9v_order_compact_loop_list
            PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC -> R.string.w9v_order_compact_continue
        }
    )
}
