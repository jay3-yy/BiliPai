// 文件路径: feature/plugin/DanmakuEnhancePlugin.kt
package com.android.purebilibili.feature.plugin

import com.android.purebilibili.core.plugin.BuiltinPluginIds

import com.android.purebilibili.core.ui.AppContentColors

import android.content.Context
import androidx.compose.foundation.layout.*
//  Material Icons
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextField
import com.android.purebilibili.feature.settings.SettingsIconRole
import com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.plugin.BuiltinPlugin
import com.android.purebilibili.plugin.sdk.DanmakuItem
import com.android.purebilibili.plugin.sdk.DanmakuPluginApi
import com.android.purebilibili.plugin.sdk.DanmakuStyle
import com.android.purebilibili.core.plugin.PLUGIN_EFFECT_HINT_DANMAKU_COOLDOWN_MS
import com.android.purebilibili.plugin.sdk.PluginCapability
import com.android.purebilibili.plugin.sdk.PluginCapabilityManifest
import com.android.purebilibili.core.plugin.PluginEffectHintBus
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.plugin.PluginStore
import com.android.purebilibili.core.plugin.resolveDanmakuFilterEffectHint
import com.android.purebilibili.core.util.Logger
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString

private const val TAG = "DanmakuEnhancePlugin"

/**
 *  弹幕增强插件
 *
 * 提供弹幕过滤和高亮功能：
 * - 关键词屏蔽
 * - 同传弹幕高亮
 */
class DanmakuEnhancePlugin : BuiltinPlugin, DanmakuPluginApi {

    override val id = BuiltinPluginIds.DANMAKU_ENHANCE
    override val name: String get() = localizedString(R.string.w15_dm_plugin_name, "弹幕增强")
    override val description: String get() = localizedString(R.string.w15_dm_plugin_desc, "关键词屏蔽、按用户ID屏蔽、同传弹幕高亮")
    override val version = "1.1.1"
    override val author: String get() = localizedString(R.string.w15_author_bilipai, "BiliPai项目组")
    override val icon: ImageVector = Icons.Outlined.ChatBubble
    override val capabilityManifest: PluginCapabilityManifest = PluginCapabilityManifest(
        pluginId = id,
        displayName = name,
        version = version,
        apiVersion = 1,
        entryClassName = "com.android.purebilibili.feature.plugin.DanmakuEnhancePlugin",
        capabilities = setOf(
            PluginCapability.DANMAKU_STREAM,
            PluginCapability.DANMAKU_MUTATION,
            PluginCapability.PLUGIN_STORAGE
        )
    )

    private var config: DanmakuEnhanceConfig = DanmakuEnhanceConfig()
    private var filteredCount = 0
    private var blockedUsersCache: List<String> = splitKeywords(config.blockedUserIds)
    private var highlightKeywordsCache: List<String> = splitKeywords(config.highlightKeywords)

    private suspend fun loadConfig(context: Context) {
        PluginStore.getConfigJson(context, id)?.let { config = Json.decodeFromString<DanmakuEnhanceConfig>(it) }
        com.android.purebilibili.core.store.ContentFilterRules.migrateDanmakuKeywords(context, splitKeywords(config.blockedKeywords))
        if (config.blockedKeywords.isNotEmpty()) {
            config = config.copy(blockedKeywords = "")
            PluginStore.setConfigJson(context, id, Json.encodeToString(config))
        }
        refreshKeywordCache()
    }

    private fun splitKeywords(value: String): List<String> {
        return value.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    private fun refreshKeywordCache() {
        blockedUsersCache = splitKeywords(config.blockedUserIds)
        highlightKeywordsCache = splitKeywords(config.highlightKeywords)
    }

    private fun emitFilterHint() {
        PluginEffectHintBus.tryEmit(
            resolveDanmakuFilterEffectHint(id, name),
            cooldownMs = PLUGIN_EFFECT_HINT_DANMAKU_COOLDOWN_MS
        )
    }

    private suspend fun persistConfig(context: Context, newConfig: DanmakuEnhanceConfig) {
        config = newConfig
        refreshKeywordCache()
        PluginStore.setConfigJson(context, id, Json.encodeToString(config))
        com.android.purebilibili.core.store.ContentFilterRules.setDanmakuFilteringEnabled(
            PluginManager.isEnabled(id) && config.enableFilter
        )
        PluginManager.notifyDanmakuPluginsUpdated()
    }

    private fun isUserBlocked(userId: String): Boolean {
        if (userId.isBlank() || blockedUsersCache.isEmpty()) return false
        val normalized = userId.trim().lowercase()
        return blockedUsersCache.any { blocked ->
            val target = blocked.trim().lowercase()
            target.isNotBlank() && (
                normalized == target ||
                    normalized.startsWith(target) ||
                    normalized.contains(target)
                )
        }
    }

    override suspend fun onEnable() {
        filteredCount = 0
        loadConfig(PluginManager.getContext())
        com.android.purebilibili.core.store.ContentFilterRules.setDanmakuFilteringEnabled(config.enableFilter)
        Logger.d(TAG, " 弹幕增强已启用")
    }

    override suspend fun onDisable() {
        com.android.purebilibili.core.store.ContentFilterRules.setDanmakuFilteringEnabled(false)
        Logger.d(TAG, "🔴 弹幕增强已禁用，本次过滤了 $filteredCount 条弹幕")
        filteredCount = 0
    }

    override fun filterDanmaku(danmaku: DanmakuItem): DanmakuItem? {
        if (!config.enableFilter) return danmaku

        if (isUserBlocked(danmaku.userId)) {
            filteredCount++
            emitFilterHint()
            return null
        }

        return danmaku
    }

    override fun styleDanmaku(danmaku: DanmakuItem): DanmakuStyle? {
        if (!config.enableHighlight) return null

        if (highlightKeywordsCache.any { danmaku.content.contains(it, ignoreCase = true) }) {
            return DanmakuStyle(
                textColor = 0xFFFFD700.toInt(),
                backgroundColor = 0x80000000.toInt(),
                bold = true,
                scale = 1.05f
            )
        }

        return null
    }

    @Composable
    override fun SettingsContent() {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        var enableFilter by remember { mutableStateOf(config.enableFilter) }
        var enableHighlight by remember { mutableStateOf(config.enableHighlight) }
        var blockedUserIds by remember { mutableStateOf(config.blockedUserIds) }
        var highlightKeywords by remember { mutableStateOf(config.highlightKeywords) }
        var blockedUserIdsDraft by rememberSaveable { mutableStateOf<String?>(null) }
        var highlightKeywordsDraft by rememberSaveable { mutableStateOf<String?>(null) }

        // 加载配置
        LaunchedEffect(Unit) {
            loadConfig(context)
            enableFilter = config.enableFilter
            enableHighlight = config.enableHighlight
            blockedUserIds = config.blockedUserIds
            highlightKeywords = config.highlightKeywords
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 启用屏蔽
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.COMMENT_BLOCKED_KEYWORDS),
                title = stringResource(R.string.w15_dm_enable_kw_block),
                checked = enableFilter,
                onCheckedChange = { newValue ->
                    enableFilter = newValue
                    scope.launch {
                        persistConfig(context, config.copy(enableFilter = newValue))
                    }
                },
            )

            // 屏蔽关键词输入
            if (enableFilter) {
                SharedContentFilterPreferences()
                Spacer(modifier = Modifier.height(8.dp))

                AppPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.BLOCKED_LIST),
                    title = stringResource(R.string.w15_dm_block_uids_label),
                    subtitle = stringResource(R.string.w15_dm_block_uids_hint),
                    value = blockedUserIds.split(',').map(String::trim).filter(String::isNotEmpty).distinct().size
                        .let { stringResource(R.string.w15_ad_count_items_fmt, it) },
                    onClick = { blockedUserIdsDraft = blockedUserIds },
                )
                blockedUserIdsDraft?.let { draft ->
                    AppAlertDialog(
                        onDismissRequest = { blockedUserIdsDraft = null },
                        title = { AppText(stringResource(R.string.w15_dm_block_uids_label)) },
                        text = {
                            AppTextField(
                                value = draft,
                                onValueChange = { blockedUserIdsDraft = it },
                                label = stringResource(R.string.w15_dm_block_uids_label),
                                singleLine = false,
                                minLines = 3,
                                maxLines = 8,
                            )
                        },
                        confirmButton = {
                            AppDialogAction(onClick = {
                                val next = blockedUserIdsDraft.orEmpty()
                                blockedUserIdsDraft = null
                                blockedUserIds = next
                                scope.launch { persistConfig(context, config.copy(blockedUserIds = next)) }
                            }) { AppText(stringResource(R.string.w15_save)) }
                        },
                        dismissButton = {
                            AppDialogAction(onClick = { blockedUserIdsDraft = null }) { AppText(stringResource(R.string.w15_cancel)) }
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 启用高亮
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.DYNAMIC_PREVIEW_TEXT),
                title = stringResource(R.string.w15_dm_enable_translator_hl),
                subtitle = stringResource(R.string.w15_dm_enable_translator_hl_sub),
                checked = enableHighlight,
                onCheckedChange = { newValue ->
                    enableHighlight = newValue
                    scope.launch {
                        persistConfig(context, config.copy(enableHighlight = newValue))
                    }
                },
            )

            // 高亮关键词输入
            if (enableHighlight) {
                AppPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.BUILD_SOURCE),
                    title = stringResource(R.string.w15_dm_hl_kw_label),
                    subtitle = stringResource(R.string.w15_dm_hl_kw_hint),
                    value = highlightKeywords.split(',').map(String::trim).filter(String::isNotEmpty).distinct().size
                        .let { stringResource(R.string.w15_ad_count_items_fmt, it) },
                    onClick = { highlightKeywordsDraft = highlightKeywords },
                )
                highlightKeywordsDraft?.let { draft ->
                    AppAlertDialog(
                        onDismissRequest = { highlightKeywordsDraft = null },
                        title = { AppText(stringResource(R.string.w15_dm_hl_kw_label)) },
                        text = {
                            AppTextField(
                                value = draft,
                                onValueChange = { highlightKeywordsDraft = it },
                                label = stringResource(R.string.w15_dm_hl_kw_label),
                                singleLine = false,
                                minLines = 3,
                                maxLines = 8,
                            )
                        },
                        confirmButton = {
                            AppDialogAction(onClick = {
                                val next = highlightKeywordsDraft.orEmpty()
                                highlightKeywordsDraft = null
                                highlightKeywords = next
                                scope.launch { persistConfig(context, config.copy(highlightKeywords = next)) }
                            }) { AppText(stringResource(R.string.w15_save)) }
                        },
                        dismissButton = {
                            AppDialogAction(onClick = { highlightKeywordsDraft = null }) { AppText(stringResource(R.string.w15_cancel)) }
                        },
                    )
                }
            }
        }
    }
}

/**
 * 弹幕增强配置
 */
@Serializable
data class DanmakuEnhanceConfig(
    val enableFilter: Boolean = true,
    val enableHighlight: Boolean = true,
    val blockedKeywords: String = "剧透,前方高能",
    val blockedUserIds: String = "",
    val highlightKeywords: String = "【,】,同传,翻译"
)
