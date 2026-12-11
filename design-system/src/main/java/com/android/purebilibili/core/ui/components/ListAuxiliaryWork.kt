package com.android.purebilibili.core.ui.components

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf

private val AlwaysAllowedListAuxiliaryWorkState: State<Boolean> = mutableStateOf(true)

/**
 * Only optional row requests consume this permission; covers and gestures stay immediate.
 * Provided as a stable State holder so scroll start/stop does not recompose list wrappers or items.
 */
val LocalListAuxiliaryWorkAllowed: ProvidableCompositionLocal<State<Boolean>> =
    staticCompositionLocalOf { AlwaysAllowedListAuxiliaryWorkState }

/** 横向 Pager 滑动、底栏切页过渡或非当前页时置为 false，防止 Miuix VerticalScrollBar 随页面横穿屏幕。 */
val LocalScrollBarAllowed = compositionLocalOf { true }
