package com.android.purebilibili.feature.video.screen

import androidx.compose.runtime.compositionLocalOf

/** 外层已提供列表/详情分栏时，详情内部使用纵向简介与相关推荐。 */
internal val LocalVideoCompanionPane = compositionLocalOf { false }

/** 仅在来源页与视频可分栏时提供外层实际采用的占屏模式。手动单栏无需等待展开。 */
internal val LocalCompanionVideoFillsWindow = compositionLocalOf<Boolean?> { null }
