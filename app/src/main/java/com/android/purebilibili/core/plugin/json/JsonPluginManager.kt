// 文件路径: core/plugin/json/JsonPluginManager.kt
package com.android.purebilibili.core.plugin.json

import com.android.purebilibili.core.network.buildAppDns
import android.content.Context
import com.android.purebilibili.core.plugin.PluginChange
import com.android.purebilibili.core.plugin.PluginFamily
import com.android.purebilibili.core.plugin.PluginLifecycle
import android.net.Uri
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.plugin.sdk.DanmakuItem
import com.android.purebilibili.plugin.sdk.DanmakuStyle
import com.android.purebilibili.core.plugin.PLUGIN_EFFECT_HINT_DANMAKU_COOLDOWN_MS
import com.android.purebilibili.core.plugin.PLUGIN_EFFECT_HINT_ENABLED_COOLDOWN_MS
import com.android.purebilibili.core.plugin.PLUGIN_EFFECT_HINT_FEED_COOLDOWN_MS
import com.android.purebilibili.core.plugin.PluginEffectHintBus
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.plugin.resolveDanmakuFilterEffectHint
import com.android.purebilibili.core.plugin.resolveFeedFilterEffectHint
import com.android.purebilibili.core.plugin.resolvePluginEnabledEffectHint
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.data.model.response.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

private const val TAG = "JsonPluginManager"
private const val STATS_PREFS = "json_plugin_stats"
private const val ENABLED_PREFS = "json_plugins"
private const val ENABLED_PREFIX = "enabled_"
private val PLUGIN_ID_REGEX = Regex("^[a-zA-Z0-9_.-]{1,64}$")

/**
 *  JSON 规则插件管理器
 *
 * 管理通过 URL 导入的 JSON 规则插件
 */
object JsonPluginManager {

    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient by lazy {
        OkHttpClient.Builder()
            .dns(buildAppDns())
            .addInterceptor(com.android.purebilibili.core.network.GithubMirrorInterceptor())
            .protocols(NetworkModule.resolveSharedNetworkProtocols())
            .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .build()
            .also { NetworkModule.registerIdleConnectionPool(it.connectionPool) }
    }
    private lateinit var appContext: Context

    /** 已加载的插件列表 */
    private val _plugins = MutableStateFlow<List<LoadedJsonPlugin>>(emptyList())
    val plugins: StateFlow<List<LoadedJsonPlugin>> = _plugins.asStateFlow()

    @Volatile
    private var enabledFeedPlugins: List<LoadedJsonPlugin> = emptyList()

    @Volatile
    private var enabledDanmakuPlugins: List<LoadedJsonPlugin> = emptyList()

    private fun setPlugins(next: List<LoadedJsonPlugin>) {
        enabledFeedPlugins = next.filter { it.enabled && it.plugin.type == "feed" }
        enabledDanmakuPlugins = next.filter { it.enabled && it.plugin.type == "danmaku" }
        _plugins.value = next
    }

    private fun updatePlugins(transform: (List<LoadedJsonPlugin>) -> List<LoadedJsonPlugin>) {
        setPlugins(transform(_plugins.value))
    }

    /**  过滤统计 (插件ID -> 过滤数量) */
    private val _filterStats = MutableStateFlow<Map<String, Int>>(emptyMap())
    val filterStats: StateFlow<Map<String, Int>> = _filterStats.asStateFlow()

    private var isInitialized = false
    private val storeMutex = Mutex()

    /** Restoration and edits share one ordered IO boundary; no delayed snapshot can overwrite an edit. */
    private suspend fun <T> withStore(block: () -> T): T = withContext(Dispatchers.IO) {
        storeMutex.withLock { block() }
    }

    /**
     * 初始化
     */
    suspend fun initialize(context: Context): Unit = withStore {
        val targetContext = context.applicationContext
        if (isInitialized && ::appContext.isInitialized && appContext === targetContext) return@withStore
        appContext = targetContext
        // Publish counters before rules: filtering can begin as soon as rules are visible.
        loadFilterStats()
        loadSavedPlugins()
        isInitialized = true
        PluginManager.notifyDanmakuPluginsUpdated()
        Logger.d(TAG, " JsonPluginManager initialized")
    }

    /**
     * 从 URL 导入插件
     */
    suspend fun importFromUrl(url: String): Result<JsonRulePlugin> {
        return withContext(Dispatchers.IO) {
            try {
                val normalizedUrl = url.trim()
                val plugin = fetchPluginFromUrl(normalizedUrl).getOrElse { error ->
                    return@withContext Result.failure(error)
                }

                withStore {
                    check(isInitialized) { localizedString(R.string.w17_json_not_init, "规则管理器尚未初始化") }
                    val existing = _plugins.value.find { it.plugin.id == plugin.id }
                    val enabled = existing?.enabled ?: true

                    // 保存到本地
                    savePlugin(plugin)

                    // 添加到列表
                    val loaded = LoadedJsonPlugin(plugin, enabled = enabled, sourceUrl = normalizedUrl)
                    updatePlugins { current -> current.filter { it.plugin.id != plugin.id } + loaded }
                    persistEnabledState(plugin.id, enabled)
                    PluginLifecycle.journal.publish(PluginFamily.RULE, plugin.id,
                        if (existing == null) PluginChange.INSTALLED else PluginChange.UPDATED)
                    if (plugin.type == "danmaku") {
                        PluginManager.notifyDanmakuPluginsUpdated()
                    }
                }

                Logger.d(TAG, " 插件导入成功: ${plugin.name}")
                Result.success(plugin)
            } catch (e: CancellationException) {
                throw e
            } catch (e: java.net.SocketTimeoutException) {
                Logger.e(TAG, " 连接超时", e)
                Result.failure(Exception(localizedString(R.string.w17_json_conn_timeout, "连接超时，请检查网络或 URL 是否正确")))
            } catch (e: java.net.UnknownHostException) {
                Logger.e(TAG, " 无法解析主机", e)
                Result.failure(Exception(localizedString(R.string.w17_json_host_err, "无法连接服务器，请检查 URL")))
            } catch (e: java.io.IOException) {
                Logger.e(TAG, " 网络错误", e)
                Result.failure(Exception(localizedString(R.string.w17_net_err_msg_fmt, "网络错误: ${e.message}", e.message.orEmpty())))
            } catch (e: Exception) {
                Logger.e(TAG, " 导入失败", e)
                Result.failure(Exception(localizedString(R.string.w17_import_fail_msg_fmt, "导入失败: ${e.message?.take(100)}", e.message?.take(100).orEmpty())))
            }
        }
    }

    /**
     * 从 URL 预览插件（不落盘）
     */
    suspend fun previewFromUrl(url: String): Result<JsonRulePlugin> {
        return withContext(Dispatchers.IO) {
            try {
                val normalizedUrl = url.trim()
                fetchPluginFromUrl(normalizedUrl)
            } catch (e: CancellationException) {
                throw e
            } catch (e: java.net.SocketTimeoutException) {
                Logger.e(TAG, " 连接超时", e)
                Result.failure(Exception(localizedString(R.string.w17_json_conn_timeout, "连接超时，请检查网络或 URL 是否正确")))
            } catch (e: java.net.UnknownHostException) {
                Logger.e(TAG, " 无法解析主机", e)
                Result.failure(Exception(localizedString(R.string.w17_json_host_err, "无法连接服务器，请检查 URL")))
            } catch (e: java.io.IOException) {
                Logger.e(TAG, " 网络错误", e)
                Result.failure(Exception(localizedString(R.string.w17_net_err_msg_fmt, "网络错误: ${e.message}", e.message.orEmpty())))
            } catch (e: Exception) {
                Logger.e(TAG, " 预览失败", e)
                Result.failure(Exception(localizedString(R.string.w17_preview_fail_msg_fmt, "预览失败: ${e.message?.take(100)}", e.message?.take(100).orEmpty())))
            }
        }
    }

    /**
     * 删除插件
     */
    suspend fun removePlugin(pluginId: String, managedByBpx: Boolean = false): Unit = withStore {
        check(isInitialized) { localizedString(R.string.w17_json_not_init, "规则管理器尚未初始化") }
        val removedType = _plugins.value.find { it.plugin.id == pluginId }?.plugin?.type
        val file = File(getPluginDir(), "$pluginId.json")
        if (file.exists()) check(file.delete()) { "无法删除规则文件" }

        updatePlugins { current -> current.filter { it.plugin.id != pluginId } }
        _filterStats.update { it - pluginId }
        clearEnabledState(pluginId)
        saveFilterStats()
        if (!managedByBpx && removedType != null) PluginLifecycle.journal.publish(PluginFamily.RULE, pluginId, PluginChange.REMOVED)
        if (removedType == "danmaku") {
            PluginManager.notifyDanmakuPluginsUpdated()
        }
        Logger.d(TAG, " 删除插件: $pluginId")
    }

    /**
     * 启用/禁用插件
     */
    suspend fun setEnabled(pluginId: String, enabled: Boolean): Unit = withStore {
        check(isInitialized) { localizedString(R.string.w17_json_not_init, "规则管理器尚未初始化") }
        val existing = _plugins.value.find { it.plugin.id == pluginId }
        val targetType = existing?.plugin?.type
        if (targetType == null) {
            Logger.w(TAG, " 插件不存在: $pluginId")
            return@withStore
        }

        val changed = existing.enabled != enabled
        if (changed) {
            updatePlugins { plugins ->
                plugins.map {
                    if (it.plugin.id == pluginId && it.enabled != enabled) {
                        it.copy(enabled = enabled)
                    } else {
                        it
                    }
                }
            }
            persistEnabledState(pluginId, enabled)
            PluginLifecycle.journal.publish(PluginFamily.RULE, pluginId, PluginChange.toggle(enabled))
            if (targetType == "danmaku") {
                PluginManager.notifyDanmakuPluginsUpdated()
            }
            if (enabled) {
                val pluginName = _plugins.value.firstOrNull { it.plugin.id == pluginId }?.plugin?.name
                if (!pluginName.isNullOrBlank()) {
                    PluginEffectHintBus.tryEmit(
                        resolvePluginEnabledEffectHint(pluginId, pluginName),
                        cooldownMs = PLUGIN_EFFECT_HINT_ENABLED_COOLDOWN_MS
                    )
                }
            }
        }
    }

    // ============ 过滤方法 ============

    @androidx.compose.runtime.Immutable
    data class FilterFeedbackEvent(
        val id: Long,
        val count: Int,
    )

    private val filterFeedbackSeq = java.util.concurrent.atomic.AtomicLong(0L)

    /**  最近一次过滤掉的视频数量（用于 UI 提示） */
    private val _lastFilteredCount = MutableStateFlow(0)
    val lastFilteredCount: StateFlow<Int> = _lastFilteredCount.asStateFlow()

    private val _filterFeedbackEvent = MutableStateFlow<FilterFeedbackEvent?>(null)
    val filterFeedbackEvent: StateFlow<FilterFeedbackEvent?> = _filterFeedbackEvent.asStateFlow()

    fun consumeFilterFeedbackEvent(id: Long) {
        _filterFeedbackEvent.update { if (it?.id == id) null else it }
    }

    /**
     * 过滤视频列表（带统计和计数）
     * @return 过滤后的视频列表
     */
    fun filterVideos(videos: List<VideoItem>): List<VideoItem> {
        val feedPlugins = enabledFeedPlugins
        if (feedPlugins.isEmpty()) {
            _lastFilteredCount.value = 0
            return videos
        }

        var filteredCount = 0
        val statsDelta = mutableMapOf<String, Int>()
        val result = ArrayList<VideoItem>(videos.size)

        videos.forEach { video ->
            var hiddenBy: LoadedJsonPlugin? = null
            for (loaded in feedPlugins) {
                if (!RuleEngine.shouldShowVideo(video, loaded.plugin.rules)) {
                    hiddenBy = loaded
                    break
                }
            }

            if (hiddenBy == null) {
                var transformed = video
                for (loaded in feedPlugins) {
                    transformed = RuleEngine.transformVideo(transformed, loaded.plugin.rules)
                }
                result.add(transformed)
            } else {
                filteredCount++
                val hiddenPlugin = hiddenBy.plugin
                val pluginId = hiddenPlugin.id
                statsDelta[pluginId] = statsDelta.getOrDefault(pluginId, 0) + 1
                Logger.d(TAG) { "🚫 过滤视频: ${video.title.take(20)}... (插件: ${hiddenPlugin.name})" }
            }
        }

        if (statsDelta.isNotEmpty()) {
            _filterStats.update { current ->
                current.toMutableMap().apply {
                    statsDelta.forEach { (pluginId, delta) ->
                        this[pluginId] = getOrDefault(pluginId, 0) + delta
                    }
                }
            }
            saveFilterStats()
        }

        //  更新最近过滤数量
        _lastFilteredCount.value = filteredCount
        if (filteredCount > 0) {
            _filterFeedbackEvent.value = FilterFeedbackEvent(
                id = filterFeedbackSeq.incrementAndGet(),
                count = filteredCount,
            )
            Logger.d(TAG, " 本次过滤了 $filteredCount 个视频")
            val names = statsDelta.keys.mapNotNull { pluginId ->
                feedPlugins.firstOrNull { it.plugin.id == pluginId }?.plugin?.name
            }
            PluginEffectHintBus.tryEmit(
                resolveFeedFilterEffectHint(filteredCount, names),
                cooldownMs = PLUGIN_EFFECT_HINT_FEED_COOLDOWN_MS
            )
        }

        return result
    }

    /**
     *  更新插件规则
     */
    suspend fun updatePlugin(plugin: JsonRulePlugin): Unit = withStore {
        check(isInitialized) { localizedString(R.string.w17_json_not_init, "规则管理器尚未初始化") }
        validatePlugin(plugin)?.let { error ->
            Logger.w(TAG, " 更新插件失败: $error")
            return@withStore
        }
        // 保存到本地
        savePlugin(plugin)

        // 更新列表（保留 enabled 状态）
        updatePlugins { plugins ->
            plugins.map { loaded ->
                if (loaded.plugin.id == plugin.id) {
                    loaded.copy(plugin = plugin)
                } else loaded
            }
        }

        // 重置该插件的统计
        _filterStats.update { it - plugin.id }
        saveFilterStats()
        if (plugin.type == "danmaku") {
            PluginManager.notifyDanmakuPluginsUpdated()
        }

        PluginLifecycle.journal.publish(PluginFamily.RULE, plugin.id, PluginChange.UPDATED)
        Logger.d(TAG, " 插件已更新: ${plugin.name}")
    }

    suspend fun installOrReplacePlugin(
        plugin: JsonRulePlugin,
        enabledOverride: Boolean? = null,
    ): Result<JsonRulePlugin> = runCatching {
        withStore {
            check(isInitialized) { localizedString(R.string.w17_json_not_init, "规则管理器尚未初始化") }
            validatePlugin(plugin)?.let { throw it }
            val existing = _plugins.value.find { it.plugin.id == plugin.id }
            val enabled = enabledOverride ?: existing?.enabled ?: true
            savePlugin(plugin)
            updatePlugins { current ->
                current.filter { it.plugin.id != plugin.id } +
                    LoadedJsonPlugin(plugin, enabled, sourceUrl = null)
            }
            persistEnabledState(plugin.id, enabled)
            if (plugin.type == "danmaku") {
                PluginManager.notifyDanmakuPluginsUpdated()
            }
            plugin
        }
    }

    /**
     *  重置统计（同时清除持久化数据）
     */
    suspend fun resetStats(pluginId: String? = null): Unit = withStore {
        check(isInitialized) { localizedString(R.string.w17_json_not_init, "规则管理器尚未初始化") }
        if (pluginId != null) {
            _filterStats.update { it - pluginId }
        } else {
            _filterStats.value = emptyMap()
        }
        //  同步持久化
        saveFilterStats()
        Logger.d(TAG, " 统计已重置: ${pluginId ?: "全部"}")
    }

    /**
     *  测试插件规则（用于验证插件是否生效）
     *
     * @param pluginId 要测试的插件 ID
     * @param sampleVideos 测试用的视频列表（来自首页）
     * @return Pair(原始数量, 过滤后数量)
     */
    fun testPluginRules(pluginId: String, sampleVideos: List<VideoItem>): Pair<Int, Int> {
        val loaded = _plugins.value.find { it.plugin.id == pluginId }
            ?: return Pair(sampleVideos.size, sampleVideos.size)

        val filtered = sampleVideos.filter { video ->
            RuleEngine.shouldShowVideo(video, loaded.plugin.rules)
        }

        return Pair(sampleVideos.size, filtered.size)
    }

    /**
     *  获取被测试过滤的视频列表（用于展示哪些视频会被过滤）
     */
    fun getFilteredVideosByPlugin(pluginId: String, sampleVideos: List<VideoItem>): List<VideoItem> {
        val loaded = _plugins.value.find { it.plugin.id == pluginId }
            ?: return emptyList()

        return sampleVideos.filter { video ->
            !RuleEngine.shouldShowVideo(video, loaded.plugin.rules)
        }
    }

    /**
     * 过滤单个弹幕
     */
    fun shouldShowDanmaku(danmaku: DanmakuItem): Boolean {
        val danmakuPlugins = enabledDanmakuPlugins
        if (danmakuPlugins.isEmpty()) return true
        for (loaded in danmakuPlugins) {
            if (!RuleEngine.shouldShowDanmaku(danmaku, loaded.plugin.rules)) {
                PluginEffectHintBus.tryEmit(
                    resolveDanmakuFilterEffectHint(loaded.plugin.id, loaded.plugin.name),
                    cooldownMs = PLUGIN_EFFECT_HINT_DANMAKU_COOLDOWN_MS
                )
                return false
            }
        }
        return true
    }

    /**
     * 获取弹幕高亮样式
     */
    fun getDanmakuStyle(danmaku: DanmakuItem): DanmakuStyle? {
        val danmakuPlugins = enabledDanmakuPlugins
        if (danmakuPlugins.isEmpty()) return null
        for (loaded in danmakuPlugins) {
            val style = RuleEngine.getDanmakuHighlightStyle(danmaku, loaded.plugin.rules)
            if (style != null) return style
        }
        return null
    }

    // ============ 私有方法 ============

    private fun fetchPluginFromUrl(normalizedUrl: String): Result<JsonRulePlugin> {
        validateImportUrl(normalizedUrl).onFailure { return Result.failure(it) }
        Logger.d(TAG, " 下载插件: $normalizedUrl")

        val request = Request.Builder()
            .url(normalizedUrl)
            .build()

        val content = httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                return Result.failure(
                    Exception(localizedString(R.string.w17_dl_http_msg_fmt, "下载失败: HTTP ${response.code} ${response.message}", response.code, response.message))
                )
            }
            response.body.string()
        }

        Logger.d(TAG, "📄 下载内容长度: ${content.length}")

        val plugin = try {
            json.decodeFromString<JsonRulePlugin>(content)
        } catch (e: Exception) {
            Logger.e(TAG, " JSON 解析失败", e)
            return Result.failure(
                Exception(localizedString(R.string.w17_json_parse_err_fmt, "JSON 解析失败: ${e.message?.take(100)}", e.message?.take(100).orEmpty()))
            )
        }

        validatePlugin(plugin)?.let { error ->
            return Result.failure(error)
        }

        return Result.success(plugin)
    }

    /** 本地编写沿用导入校验，不发起网络请求。 */
    fun parsePluginSource(source: String): JsonRulePlugin {
        // 流式对象解码可能接受属性间缺逗号；先检查完整 JSON 结构，再保留类型解码的原文位置。
        json.parseToJsonElement(source)
        val plugin = json.decodeFromString<JsonRulePlugin>(source)
        validatePlugin(plugin)?.let { throw it }
        validateEditableJsonRules(plugin)
        return plugin
    }

    suspend fun installFromSource(source: String, editingId: String? = null): JsonRulePlugin {
        val plugin = withContext(Dispatchers.Default) { parsePluginSource(source) }
        return withStore {
            check(isInitialized) { localizedString(R.string.w17_json_not_init, "规则管理器尚未初始化") }
            require(editingId == null || editingId == plugin.id) { localizedString(R.string.w17_json_no_edit_id, "编辑已有插件时不能修改 ID") }
            val existing = _plugins.value.find { it.plugin.id == plugin.id }
            require(editingId != null || existing == null) { localizedString(R.string.w17_json_dup_id, "该 ID 已存在，请从已安装列表编辑，或修改 ID") }
            check(editingId == null || existing != null) { localizedString(R.string.w17_json_removed, "插件已被移除，请返回后重新创建") }
            savePlugin(plugin)
            val enabled = existing?.enabled ?: true
            updatePlugins { current ->
                current.filter { it.plugin.id != plugin.id } +
                    LoadedJsonPlugin(plugin, enabled, sourceUrl = null)
            }
            persistEnabledState(plugin.id, enabled)
            PluginLifecycle.journal.publish(PluginFamily.RULE, plugin.id,
                if (existing == null) PluginChange.INSTALLED else PluginChange.UPDATED)
            _filterStats.update { it - plugin.id }
            saveFilterStats()
            if (plugin.type == "danmaku" || existing?.plugin?.type == "danmaku") {
                PluginManager.notifyDanmakuPluginsUpdated()
            }
            plugin
        }
    }

    private fun validateImportUrl(url: String): Result<Unit> {
        if (url.isBlank()) return Result.failure(Exception(localizedString(R.string.w17_json_enter_url, "请输入插件链接")))
        val uri = Uri.parse(url)
        val scheme = uri.scheme?.lowercase()
        if (scheme !in listOf("http", "https")) {
            return Result.failure(Exception(localizedString(R.string.w17_http_https_only, "仅支持 http/https 链接")))
        }
        if (uri.host.isNullOrBlank()) {
            return Result.failure(Exception(localizedString(R.string.w17_bad_url_fmt, "链接格式不正确")))
        }
        return Result.success(Unit)
    }

    private fun validatePlugin(plugin: JsonRulePlugin): JsonRuleSourceException? {
        if (plugin.id.isBlank()) return JsonRuleSourceException(localizedString(R.string.w17_json_empty_id, "插件 ID 不能为空"), "$.id")
        if (!PLUGIN_ID_REGEX.matches(plugin.id)) {
            return JsonRuleSourceException(localizedString(R.string.w17_json_bad_id, "插件 ID 格式无效，仅支持字母数字/._-"), "$.id")
        }
        if (plugin.name.isBlank()) return JsonRuleSourceException(localizedString(R.string.w17_json_empty_name, "插件名称不能为空"), "$.name")
        if (plugin.type !in setOf("feed", "danmaku")) {
            return JsonRuleSourceException(localizedString(R.string.w17_json_bad_type_fmt, "不支持的插件类型: ${plugin.type}", plugin.type), "$.type")
        }
        if (plugin.rules.isEmpty()) return JsonRuleSourceException(localizedString(R.string.w17_json_empty_rules, "规则不能为空"), "$.rules")
        if (plugin.rules.size > RuleRegexBudget.MAX_RULES_PER_PLUGIN) {
            return JsonRuleSourceException("规则数量超过上限（最多 ${RuleRegexBudget.MAX_RULES_PER_PLUGIN} 条）", "$.rules")
        }
        val invalidRule = plugin.rules.indexOfFirst { it.toCondition() == null }
        if (invalidRule >= 0) {
            return JsonRuleSourceException(localizedString(R.string.w17_json_invalid_rules, "存在无效规则（缺少 condition 或 field/op/value）"), "$.rules[$invalidRule]")
        }
        validateConditionBudgets(plugin.rules)?.let { return it }
        RuleEngine.prepare(plugin.rules)
        return null
    }

    private fun validateConditionBudgets(rules: List<Rule>): JsonRuleSourceException? {
        fun check(condition: Condition, path: String, depth: Int): JsonRuleSourceException? {
            if (depth > RuleRegexBudget.MAX_CONDITION_DEPTH) {
                return JsonRuleSourceException("条件嵌套层级超过上限（最多 ${RuleRegexBudget.MAX_CONDITION_DEPTH} 层）", path)
            }
            return when (condition) {
                is Condition.Simple -> {
                    if (condition.op == RuleOperator.REGEX) {
                        val pattern = (condition.value as? kotlinx.serialization.json.JsonPrimitive)?.content
                        if (pattern != null && pattern.length > RuleRegexBudget.MAX_PATTERN_LENGTH) {
                            return JsonRuleSourceException("正则表达式长度超过上限（最多 ${RuleRegexBudget.MAX_PATTERN_LENGTH} 字符）", "$path.value")
                        }
                    }
                    null
                }
                is Condition.And -> condition.conditions.mapIndexedNotNull { idx, child ->
                    check(child, "$path.and[$idx]", depth + 1)
                }.firstOrNull()
                is Condition.Or -> condition.conditions.mapIndexedNotNull { idx, child ->
                    check(child, "$path.or[$idx]", depth + 1)
                }.firstOrNull()
            }
        }
        rules.forEachIndexed { index, rule ->
            val path = "$.rules[$index]"
            val pattern = rule.pattern
            if (pattern != null && pattern.length > RuleRegexBudget.MAX_PATTERN_LENGTH) {
                return JsonRuleSourceException("rewriteTitle 正则长度超过上限（最多 ${RuleRegexBudget.MAX_PATTERN_LENGTH} 字符）", "$path.pattern")
            }
            val condition = rule.toCondition() ?: return@forEachIndexed
            check(condition, if (rule.condition != null) "$path.condition" else path, 0)?.let { return it }
        }
        return null
    }

    private fun persistEnabledState(pluginId: String, enabled: Boolean) {
        val prefs = appContext.getSharedPreferences(ENABLED_PREFS, Context.MODE_PRIVATE)
        prefs.edit().putBoolean("$ENABLED_PREFIX$pluginId", enabled).apply()
    }

    private fun clearEnabledState(pluginId: String) {
        val prefs = appContext.getSharedPreferences(ENABLED_PREFS, Context.MODE_PRIVATE)
        prefs.edit().remove("$ENABLED_PREFIX$pluginId").apply()
    }

    private fun getPluginDir(): File {
        val dir = File(appContext.filesDir, "json_plugins")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun savePlugin(plugin: JsonRulePlugin) {
        val file = File(getPluginDir(), "${plugin.id}.json")
        file.writeText(json.encodeToString(JsonRulePlugin.serializer(), plugin))
    }

    /** Import through the live store so preference caches and rule consumers update together. */
    internal suspend fun importTransferredRules(files: Map<String, String>, enabledStates: Map<String, Boolean>): Unit = withStore {
        check(isInitialized) { localizedString(R.string.w17_json_not_init, "规则管理器尚未初始化") }
        val imported = files.map { (name, content) ->
            val plugin = json.decodeFromString<JsonRulePlugin>(content)
            validatePlugin(plugin)?.let { throw it }
            require(name == "${plugin.id}.json" && !plugin.id.contains("..")) { localizedString(R.string.w17_json_bad_filename_fmt, "规则文件名无效：$name", name) }
            plugin
        }
        require(imported.map { it.id }.distinct().size == imported.size) { localizedString(R.string.w17_json_dup_rule_id, "规则 ID 重复") }
        val previousIds = _plugins.value.mapTo(hashSetOf()) { it.plugin.id }
        imported.forEach { savePlugin(it) }
        val editor = appContext.getSharedPreferences(ENABLED_PREFS, Context.MODE_PRIVATE).edit()
        imported.forEach { editor.putBoolean("$ENABLED_PREFIX${it.id}", enabledStates[it.id] ?: true) }
        check(editor.commit()) { localizedString(R.string.w17_json_save_state_fail, "规则启用状态保存失败") }
        loadSavedPlugins()
        for (plugin in imported) {
            PluginLifecycle.journal.publish(PluginFamily.RULE, plugin.id,
                if (plugin.id in previousIds) PluginChange.UPDATED else PluginChange.INSTALLED)
        }
        PluginManager.notifyDanmakuPluginsUpdated()
    }

    private fun loadSavedPlugins() {
        val dir = getPluginDir()
        if (!dir.exists()) return

        val prefs = appContext.getSharedPreferences(ENABLED_PREFS, Context.MODE_PRIVATE)

        val loaded = dir.listFiles()
            ?.sortedBy { it.name }
            ?.mapNotNull { file ->
            try {
                if (file.extension != "json") return@mapNotNull null
                val plugin = json.decodeFromString<JsonRulePlugin>(file.readText())
                validatePlugin(plugin)?.let {
                    Logger.w(TAG, " 插件文件无效，已忽略: ${file.name} ($it)")
                    return@mapNotNull null
                }
                val enabled = prefs.getBoolean("$ENABLED_PREFIX${plugin.id}", true)
                LoadedJsonPlugin(plugin, enabled, sourceUrl = null)
            } catch (e: Exception) {
                Logger.w(TAG, " 加载插件失败: ${file.name}")
                null
            }
        } ?: emptyList()

        setPlugins(loaded)
        Logger.d(TAG, " 加载了 ${loaded.size} 个 JSON 插件")
    }

    /**
     *  加载持久化过滤统计
     */
    private fun loadFilterStats() {
        val prefs = appContext.getSharedPreferences(STATS_PREFS, Context.MODE_PRIVATE)
        val statsMap = mutableMapOf<String, Int>()

        prefs.all.forEach { (key, value) ->
            if (value is Int) {
                statsMap[key] = value
            }
        }

        _filterStats.value = statsMap
        Logger.d(TAG, " 加载了 ${statsMap.size} 个插件的过滤统计")
    }

    /**
     *  保存过滤统计到持久化存储
     */
    private fun saveFilterStats() {
        val prefs = appContext.getSharedPreferences(STATS_PREFS, Context.MODE_PRIVATE)
        val editor = prefs.edit()

        // 清空旧数据
        editor.clear()

        // 写入新数据
        _filterStats.value.forEach { (pluginId, count) ->
            editor.putInt(pluginId, count)
        }

        editor.apply()
    }
}

/**
 * 已加载的 JSON 插件
 */
data class LoadedJsonPlugin(
    val plugin: JsonRulePlugin,
    val enabled: Boolean,
    val sourceUrl: String?
)
