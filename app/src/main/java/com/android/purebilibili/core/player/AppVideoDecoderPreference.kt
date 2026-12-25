@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.core.player

import android.content.Context
import androidx.media3.exoplayer.DefaultRenderersFactory
import com.android.purebilibili.core.store.PlayerSettingsCache

/** 每次选择解码器时读取当前偏好，设置变更后下次初始化解码器即生效。 */
internal fun DefaultRenderersFactory.withAppVideoDecoderPreference(context: Context): DefaultRenderersFactory {
    val appContext = context.applicationContext
    return withVideoDecoderPreference { PlayerSettingsCache.isHwDecodeEnabled(appContext) }
}

/** 诊断在解码器初始化时读取当前偏好，与实际选择保持一致。 */
internal fun androidx.media3.exoplayer.ExoPlayer.withAppVideoDecoderDiagnostics(context: Context): androidx.media3.exoplayer.ExoPlayer {
    val appContext = context.applicationContext
    return VideoDecoderDiagnostics.attach(this, { PlayerSettingsCache.isHwDecodeEnabled(appContext) }, appContext)
}
