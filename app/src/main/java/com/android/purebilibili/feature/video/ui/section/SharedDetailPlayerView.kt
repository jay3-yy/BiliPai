@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.video.ui.section

import android.view.LayoutInflater
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import com.android.purebilibili.R
import com.android.purebilibili.feature.video.ui.components.cancelPlayerViewViewportRefresh

/**
 * 内联详情页与竖屏全屏 Pager 之间通过 movableContentOf 原地迁移的单一 PlayerView 槽位。
 * 同一帧内从一个宿主移到另一个宿主时只触发 onReset + update，不销毁重建 Surface/Texture，
 * 避免进出竖屏全屏时断开 ExoPlayer 输出造成的闪黑与闪封面。
 */
@Stable
internal class SharedDetailPlayerViewParams(
    val useTextureSurface: Boolean,
    val surfaceRebuildKey: Any? = null,
    val modifier: Modifier = Modifier,
    val onFactoryCreated: (PlayerView) -> Unit = {},
    val onUpdate: (PlayerView) -> Unit,
    val onReset: (PlayerView) -> Unit = {},
    val onRelease: (PlayerView) -> Unit = {},
)

internal typealias SharedDetailPlayerViewSlot = @Composable (SharedDetailPlayerViewParams) -> Unit

internal val LocalSharedDetailPlayerView =
    staticCompositionLocalOf<SharedDetailPlayerViewSlot?> { null }

/**
 * 复用已有 PlayerView 跨宿主迁移时，如果该视图仍绑定着同一播放器且媒体身份一致，
 * 说明输出面上已有连续帧（含暂停态静态帧），新宿主可直接沿用而无需重新盖封面或强制重绑。
 */
internal fun shouldReuseExistingPortraitSurfaceFrame(
    viewPlayer: Player?,
    targetPlayer: Player,
    matchesCurrentMedia: Boolean,
): Boolean = viewPlayer === targetPlayer && matchesCurrentMedia

@Composable
internal fun rememberSharedDetailPlayerView(): SharedDetailPlayerViewSlot {
    return remember {
        movableContentOf<SharedDetailPlayerViewParams> { params ->
            key(params.useTextureSurface, params.surfaceRebuildKey) {
                AndroidView(
                    factory = { ctx ->
                        val layoutRes = if (params.useTextureSurface) {
                            R.layout.view_detail_player_texture
                        } else {
                            R.layout.view_detail_player_surface
                        }
                        (LayoutInflater.from(ctx).inflate(layoutRes, null, false) as PlayerView).apply {
                            setEnableComposeSurfaceSyncWorkaround(true)
                            useController = false
                            setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                            setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                            params.onFactoryCreated(this)
                        }
                    },
                    update = { view ->
                        params.onUpdate(view)
                    },
                    onReset = { view ->
                        cancelPlayerViewViewportRefresh(view)
                        params.onReset(view)
                    },
                    onRelease = { view ->
                        cancelPlayerViewViewportRefresh(view)
                        params.onRelease(view)
                        view.player = null
                    },
                    modifier = params.modifier,
                )
            }
        }
    }
}
