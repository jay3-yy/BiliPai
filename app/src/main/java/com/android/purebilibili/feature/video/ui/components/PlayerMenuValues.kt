package com.android.purebilibili.feature.video.ui.components

import android.content.Context
import com.android.purebilibili.R

internal data class PlayerMenuAction(
    val title: String,
    val run: () -> Unit,
    val currentValue: String? = null,
)

internal fun Boolean.playerMenuToggleValue(context: Context? = null): String =
    if (this) (context?.getString(R.string.w9v_enabled_on) ?: "开启")
    else (context?.getString(R.string.w9v_disabled_off) ?: "关闭")

internal fun formatPlayerMenuTimerValue(minutes: Int?, context: Context? = null): String =
    minutes?.let { context?.getString(R.string.w9v_minutes_fmt, it) ?: "$it 分钟" }
        ?: (context?.getString(R.string.w9v_none_not_set) ?: "未设置")
