package com.android.purebilibili.core.plugin

internal object BuiltinPluginIds {
    const val SPONSOR_BLOCK = "sponsor_block"
    /** 仅保留用于老用户「去广告增强」配置一次性迁移至「内容过滤」。 */
    const val AD_FILTER = "adfilter"
    const val VIDEO_ENHANCEMENT = "anime4k"
    /** 仅保留用于老用户「弹幕增强」配置一次性迁移至「内容过滤」。 */
    const val DANMAKU_ENHANCE = "danmaku_enhance"
    const val EYE_PROTECTION = "eye_protection"
    const val TODAY_WATCH = "today_watch"
    const val PLAYBACK_CDN = "cdn_region"
    const val HOME_FEED_ANONYMIZER = "home_feed_anonymizer"
    const val DLNA_CAST = "dlna_cast"
    const val GOOGLE_CAST = "google_cast"
    const val FEED_FILTER = "bilipai_feed_filter"
    const val SUBSCRIPTION_FEED = "subscription_feed"
    const val SETTINGS_ASSISTANT = "settings_assistant"
    const val GAMEPAD_CONTROL = "gamepad_control"
}
