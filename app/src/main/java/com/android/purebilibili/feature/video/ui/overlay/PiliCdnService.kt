package com.android.purebilibili.feature.video.ui.overlay

import com.android.purebilibili.feature.plugin.PlaybackCdnPreference
import com.android.purebilibili.feature.plugin.selectPlaybackCdnUrl

/**
 * 统一委托给 [PlaybackCdnPreference] 与 [selectPlaybackCdnUrl]，不再维护第二套独立枚举与重写逻辑。
 */
internal fun selectPiliCdnUrl(urls: List<String>, preference: PlaybackCdnPreference): String =
    selectPlaybackCdnUrl(urls = urls, preference = preference)
