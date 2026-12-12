@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.bangumi

import android.content.Context
import android.os.Looper
import androidx.media3.exoplayer.ExoPlayer
import com.android.purebilibili.core.player.createAppAudioRenderersFactory
import com.android.purebilibili.core.player.withAppVideoDecoderDiagnostics
import com.android.purebilibili.core.player.withAppVideoDecoderPreference
import com.android.purebilibili.core.player.withDynamicScheduling
import com.android.purebilibili.feature.video.state.applyAppPlaybackDefaults
import com.android.purebilibili.feature.video.state.createVideoLoadControl

/** 播放器构造与页面绑定分离；构造可放到后台，绑定和起播仍在主线程。 */
internal fun buildBangumiPlayer(context: Context): ExoPlayer =
    ExoPlayer.Builder(context)
        .setLooper(Looper.getMainLooper())
        .setLoadControl(createVideoLoadControl(context))
        .setRenderersFactory(
            createAppAudioRenderersFactory(context)
                .setExtensionRendererMode(
                    androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
                )
                .withAppVideoDecoderPreference(context)
        )
        .withDynamicScheduling()
        .applyAppPlaybackDefaults(context)
        .build()

/** 播放器实例创建完成后回到主线程再挂诊断。 */
internal fun ExoPlayer.applyBangumiPlayerDefaults(context: Context): ExoPlayer =
    withAppVideoDecoderDiagnostics(context)
