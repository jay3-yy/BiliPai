package com.android.purebilibili.feature.video.companion

import androidx.annotation.MainThread
import androidx.media3.ui.PlayerView
import java.lang.ref.WeakReference

/**
 * 仅在主线程维护当前活跃详情页 PlayerView 的弱引用，供 AI 视频伴读在用户主动勾选
 * 「附带当前画面」时按需截取单帧，不持有强引用、不产生泄漏、不持续订阅画面。
 */
internal object ActiveDetailPlayerViewRegistry {
    private var activeRef: WeakReference<PlayerView>? = null

    @MainThread
    fun bind(view: PlayerView?) {
        activeRef = view?.let { WeakReference(it) }
    }

    @MainThread
    fun unbind(view: PlayerView?) {
        if (view == null || activeRef?.get() === view) {
            activeRef = null
        }
    }

    @MainThread
    fun current(): PlayerView? = activeRef?.get()
}
