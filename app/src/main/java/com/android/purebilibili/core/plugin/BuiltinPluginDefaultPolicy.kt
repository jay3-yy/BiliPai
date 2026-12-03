package com.android.purebilibili.core.plugin

/**
 * 内置插件首次安装时的默认启用策略。
 *
 * 投屏与签名 CDN 智能选线默认可用，已保存的启用状态优先。
 */
internal fun resolvePluginDefaultEnabled(pluginId: String): Boolean {
    return pluginId in BUILTIN_DEFAULT_ENABLED_PLUGIN_IDS
}

private val BUILTIN_DEFAULT_ENABLED_PLUGIN_IDS = setOf(
    BuiltinPluginIds.DLNA_CAST,
    BuiltinPluginIds.GOOGLE_CAST,
    BuiltinPluginIds.PLAYBACK_CDN,
)
