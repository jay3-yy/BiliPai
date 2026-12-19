package com.android.purebilibili.feature.login

import android.content.Context
import android.util.Base64
import com.android.purebilibili.core.plugin.bpx.BpxInstaller
import com.android.purebilibili.core.plugin.bpx.BpxOfflineCodec
import com.android.purebilibili.core.plugin.bpx.BpxSettingsPolicy
import com.android.purebilibili.core.plugin.bpx.BpxTrustStatus
import com.android.purebilibili.core.plugin.js.BiliPaiJsPluginInstallStore
import com.android.purebilibili.core.plugin.skin.UiSkinInstallStore
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.feature.settings.share.SettingsShareService
import java.io.File
import java.io.StringReader
import java.io.StringWriter
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import com.android.purebilibili.plugin.sdk.PluginCapability
import com.android.purebilibili.core.plugin.json.JsonPluginManager
import com.android.purebilibili.feature.personal.CompletionKeepsakeStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

/** Category-level selection of what a transfer carries besides the login session. */
data class BiliPaiTransferContentSelection(
    val settings: Boolean = false,
    val jsonRules: Boolean = false,
    val keepsakes: Boolean = false,
    val jsPluginIds: Set<String> = emptySet(),
    val bpxExtensionIds: Set<String> = emptySet(),
    val skinIds: Set<String> = emptySet(),
) {
    fun isNothingSelected(): Boolean = !settings && !jsonRules && !keepsakes && jsPluginIds.isEmpty() &&
        bpxExtensionIds.isEmpty() && skinIds.isEmpty()
}

data class BiliPaiTransferContentItem(val id: String, val name: String, val bytes: Long)

data class BiliPaiTransferContentInventory(
    val settingCount: Int,
    val jsPlugins: List<BiliPaiTransferContentItem>,
    val skins: List<BiliPaiTransferContentItem>,
    val hasJsonRules: Boolean,
    val keepsakeCount: Int = 0,
    val bpxExtensions: List<BiliPaiTransferContentItem> = emptyList(),
)

data class BiliPaiTransferImportItemResult(val name: String, val success: Boolean, val message: String? = null)

data class BiliPaiTransferImportReport(
    val items: List<BiliPaiTransferImportItemResult>,
)

data class BiliPaiTransferPluginApproval(
    val key: String,
    val name: String,
    val capabilities: Set<PluginCapability>,
    val error: String? = null,
)

/**
 * Collects transferable settings/plugins on the sender and applies a payload on the receiver.
 * Session credentials are handled by [BiliPaiTransferSession]; this file only moves content.
 */
object BiliPaiTransferContent {

    suspend fun inventory(context: Context): BiliPaiTransferContentInventory {
        val jsStore = BiliPaiJsPluginInstallStore.createDefault(context)
        val skinStore = UiSkinInstallStore.createDefault(context)
        val keepsakeCount = CompletionKeepsakeStore.loadRecords(context).size
        val bpxInstalled = BpxInstaller.listInstalledSync(context)
        return BiliPaiTransferContentInventory(
            settingCount = SettingsManager.getShareableSettingsEntryDefinitions().size,
            jsPlugins = jsStore.listInstalledPlugins().map {
                val bytes = jsStore.readScript(it).getOrNull()?.length?.toLong() ?: 0L
                BiliPaiTransferContentItem(it.manifest.id, it.manifest.title, bytes)
            },
            skins = skinStore.listInstalledPackages().map {
                BiliPaiTransferContentItem(it.skinId, it.displayName, fileBytes(File(it.packagePath)))
            },
            hasJsonRules = jsonRuleFiles(context).isNotEmpty() || jsonRulePrefsXml(context) != null,
            keepsakeCount = keepsakeCount,
            bpxExtensions = bpxInstalled.map { rec ->
                val bytes = BpxInstaller.readScriptSource(context, rec)?.toByteArray(Charsets.UTF_8)?.size?.toLong() ?: 0L
                BiliPaiTransferContentItem(rec.manifest.id, rec.manifest.name, bytes)
            },
        )
    }

    suspend fun collect(
        context: Context,
        selection: BiliPaiTransferContentSelection,
        session: BiliPaiSessionBundle,
        contentOnly: Boolean = false,
    ): BiliPaiTransferPayload = withContext(Dispatchers.IO) {
        if (selection.isNothingSelected()) {
            require(!contentOnly) { localizedString(R.string.w14_tr_select_one_item, "仅转移备份时请至少勾选一项设置或数据") }
            return@withContext BiliPaiTransferPayload(session = session, contentOnly = false)
        }
        val js = BiliPaiJsPluginInstallStore.createDefault(context)
        val skins = UiSkinInstallStore.createDefault(context)
        // Resolve every selected ID. A disappeared or unreadable item must never become a silent omission.
        val jsById = js.listInstalledPlugins().associateBy { it.manifest.id }
        val bpxById = BpxInstaller.listInstalledSync(context).associateBy { it.manifest.id }
        val skinsById = skins.listInstalledPackages().associateBy { it.skinId }
        BiliPaiTransferPayload(
            session = if (contentOnly) BiliPaiSessionBundle(mid = 0L, sessData = "") else session,
            contentOnly = contentOnly,
            settingsJson = if (selection.settings) transferCatching {
                transferSettingsBridge(context).exportJson()
            }.getOrElse { throw IllegalStateException(localizedString(R.string.w14_tr_settings_export_failed_fmt, "设置导出失败：${it.message}", it.message.orEmpty()), it) } else null,
            jsonRules = if (selection.jsonRules) BiliPaiTransferredJsonRules(
                sharedPrefsXml = jsonRulePrefsXml(context), files = jsonRuleFiles(context),
            ).also { require(it.sharedPrefsXml != null || it.files.isNotEmpty()) { localizedString(R.string.w14_tr_json_missing, "所选 JSON 规则已不存在，请重新选择") } } else null,
            jsPlugins = selection.jsPluginIds.sorted().map { id ->
                val installed = jsById[id] ?: error(localizedString(R.string.w14_tr_js_missing_fmt, "所选 JS 插件已不存在：$id，请重新选择", id))
                val script = js.readScript(installed).getOrElse {
                    throw IllegalStateException(localizedString(R.string.w14_tr_js_read_failed_fmt, "无法读取 JS 插件：${installed.manifest.title}", installed.manifest.title), it)
                }
                BiliPaiTransferredJsPlugin(installed.manifest, script,
                    installed.grantedCapabilities, installed.enabled)
            },
            bpxExtensions = selection.bpxExtensionIds.sorted().map { id ->
                val installed = bpxById[id] ?: error("所选 BPX 扩展已不存在：$id，请重新选择")
                val source = BpxInstaller.readScriptSource(context, installed)
                    ?: throw IllegalStateException("无法读取 BPX 扩展源码：${installed.manifest.name}")
                BiliPaiTransferredBpxExtension(
                    id = installed.manifest.id,
                    name = installed.manifest.name,
                    source = source,
                    settingValues = BpxSettingsPolicy.stripSensitiveForExport(
                        installed.manifest.settings,
                        installed.settingValues,
                    ),
                    enabled = installed.enabled,
                )
            },
            skins = selection.skinIds.sorted().map { id ->
                val installed = skinsById[id] ?: error(localizedString(R.string.w14_tr_skin_missing_fmt, "所选皮肤已不存在：$id，请重新选择", id))
                BiliPaiTransferredPackage(installed.displayName, encode64(readPackage(File(installed.packagePath), installed.displayName)))
            },
            keepsakes = if (selection.keepsakes) {
                CompletionKeepsakeStore.loadRecords(context, accountMid = session.mid.takeIf { it > 0L })
            } else {
                emptyList()
            },
        )
    }

    /** Only the receiver's explicit choices authorize plugin installation and capabilities. */
    suspend fun pluginApprovals(context: Context, payload: BiliPaiTransferPayload): List<BiliPaiTransferPluginApproval> =
        withContext(Dispatchers.IO) {
            payload.jsPlugins.mapIndexed { index, plugin ->
                BiliPaiTransferPluginApproval("js:$index", plugin.manifest.title,
                    plugin.grantedCapabilities.intersect(plugin.manifest.permissions))
            } + payload.bpxExtensions.mapIndexed { index, ext ->
                val parsed = transferCatching { BpxOfflineCodec.parseBpxSource(ext.source).getOrThrow() }
                val caps = buildSet {
                    parsed.getOrNull()?.manifest?.permissions?.let { perms ->
                        if (perms.networkDomains.isNotEmpty()) add(PluginCapability.NETWORK)
                        if (perms.storage) add(PluginCapability.PLUGIN_STORAGE)
                        if (perms.externalPlayback) add(PluginCapability.EXTERNAL_MEDIA_PLAYBACK)
                    }
                }
                BiliPaiTransferPluginApproval(
                    key = "bpx:$index",
                    name = parsed.getOrNull()?.manifest?.let { manifest ->
                        buildString {
                            append(manifest.name)
                            append(" · ").append(manifest.id)
                            val permissions = manifest.permissions
                            if (permissions.events.isNotEmpty()) append(" · 事件 ").append(permissions.events.joinToString())
                            if (permissions.clipboardWrite) append(" · 写入剪贴板")
                            if (permissions.openExternalLink) append(" · 外部链接")
                            if (permissions.networkDomains.isNotEmpty()) append(" · ").append(permissions.networkDomains.joinToString())
                            if (permissions.videoContext.isNotEmpty()) append(" · ").append(permissions.videoContext.joinToString())
                        }
                    } ?: ext.name,
                    capabilities = caps,
                    error = parsed.exceptionOrNull()?.message,
                )
            }
        }

    /** Applies everything except the login session; each item fails independently. */
    suspend fun apply(
        context: Context,
        payload: BiliPaiTransferPayload,
        approvedPluginKeys: Set<String> = emptySet(),
        keepsakeAccountMidOverride: Long? = null,
    ): BiliPaiTransferImportReport = withContext(Dispatchers.IO) {
        val results = mutableListOf<BiliPaiTransferImportItemResult>()
        payload.settingsJson?.let { json ->
            results += transferCatching {
                transferSettingsBridge(context).applyJson(json)
            }.fold(
                onSuccess = { BiliPaiTransferImportItemResult(localizedString(R.string.w14_tr_item_settings, "设置"), true) },
                onFailure = { BiliPaiTransferImportItemResult(localizedString(R.string.w14_tr_item_settings, "设置"), false, it.message) },
            )
        }
        payload.jsonRules?.let { rules ->
            results += applyJsonRules(context, rules)
        }
        payload.jsPlugins.forEachIndexed { index, plugin ->
            if ("js:$index" !in approvedPluginKeys) {
                results += BiliPaiTransferImportItemResult(localizedString(R.string.w14_tr_item_js_fmt, "JS 插件：${plugin.manifest.title}", plugin.manifest.title), false, localizedString(R.string.w14_tr_unauthorized_skipped, "未授权，已跳过"))
                return@forEachIndexed
            }
            results += transferCatching {
                val store = BiliPaiJsPluginInstallStore.createDefault(context)
                val installed = store.installPlugin(
                    plugin.manifest, plugin.script, sourceUrl = null,
                    grantedCapabilities = plugin.grantedCapabilities,
                ).getOrThrow()
                if (plugin.enabled) store.setEnabled(installed.manifest.id, true)
            }.fold(
                onSuccess = { BiliPaiTransferImportItemResult(localizedString(R.string.w14_tr_item_js_fmt, "JS 插件：${plugin.manifest.title}", plugin.manifest.title), true) },
                onFailure = { BiliPaiTransferImportItemResult(localizedString(R.string.w14_tr_item_js_fmt, "JS 插件：${plugin.manifest.title}", plugin.manifest.title), false, it.message) },
            )
        }
        payload.bpxExtensions.forEachIndexed { index, ext ->
            val label = "BPX 扩展：${ext.name}"
            if ("bpx:$index" !in approvedPluginKeys) {
                results += BiliPaiTransferImportItemResult(label, false, localizedString(R.string.w14_tr_unauthorized_skipped, "未授权，已跳过"))
                return@forEachIndexed
            }
            results += transferCatching {
                val preview = BpxOfflineCodec.parseBpxSource(
                    rawSource = ext.source,
                    sourceOrigin = "device_transfer",
                    trustStatus = BpxTrustStatus.LOCAL_UNVERIFIED,
                ).getOrThrow()
                require(ext.id == preview.manifest.id) { "迁移扩展身份不一致" }
                BpxInstaller.installAndActivate(
                    context = context,
                    preview = preview,
                    settingValues = BpxSettingsPolicy.stripSensitiveForExport(preview.manifest.settings, ext.settingValues),
                    enableAfterInstall = ext.enabled,
                ).getOrThrow()
            }.fold(
                onSuccess = { BiliPaiTransferImportItemResult(label, true) },
                onFailure = { BiliPaiTransferImportItemResult(label, false, it.message) },
            )
        }
        payload.skins.forEach { skin ->
            results += transferCatching {
                val store = UiSkinInstallStore.createDefault(context)
                val bytes = decode64(skin.bytesBase64)
                val preview = store.previewPackage(bytes).getOrThrow()
                store.installPreview(preview, bytes).getOrThrow()
            }.fold(
                onSuccess = { BiliPaiTransferImportItemResult(localizedString(R.string.w14_tr_item_skin_fmt, "皮肤：${skin.name}", skin.name), true) },
                onFailure = { BiliPaiTransferImportItemResult(localizedString(R.string.w14_tr_item_skin_fmt, "皮肤：${skin.name}", skin.name), false, it.message) },
            )
        }
        payload.kotlinPlugins.forEach { plugin ->
            results += BiliPaiTransferImportItemResult(
                localizedString(R.string.w14_tr_item_pkg_fmt, "插件包：${plugin.name}", plugin.name),
                false,
                "旧版 .bpplugin 格式已移除，已跳过",
            )
        }
        if (payload.keepsakes.isNotEmpty()) {
            results += transferCatching {
                val targetMid = keepsakeAccountMidOverride ?: payload.session.mid.takeIf { it > 0L }
                payload.keepsakes.asReversed().forEach { record ->
                    CompletionKeepsakeStore.saveRecord(context, record, accountMid = targetMid)
                }
            }.fold(
                onSuccess = { BiliPaiTransferImportItemResult(localizedString(R.string.w14_tr_item_keepsakes_fmt, "完结纪念（${payload.keepsakes.size} 条）", payload.keepsakes.size), true) },
                onFailure = { BiliPaiTransferImportItemResult(localizedString(R.string.w14_tr_item_keepsakes, "完结纪念"), false, it.message) },
            )
        }
        BiliPaiTransferImportReport(items = results)
    }

    private suspend fun applyJsonRules(
        context: Context,
        rules: BiliPaiTransferredJsonRules,
    ): BiliPaiTransferImportItemResult = transferCatching {
        require(rules.files.map { it.name }.distinct().size == rules.files.size) { localizedString(R.string.w14_tr_dup_rule_files, "规则文件重复") }
        JsonPluginManager.initialize(context)
        JsonPluginManager.importTransferredRules(
            rules.files.associate { it.name to it.content },
            readJsonRuleEnabledStates(rules.sharedPrefsXml),
        )
    }.fold(
        onSuccess = { BiliPaiTransferImportItemResult(localizedString(R.string.w14_tr_item_json_rules, "JSON 规则插件"), true) },
        onFailure = { BiliPaiTransferImportItemResult(localizedString(R.string.w14_tr_item_json_rules, "JSON 规则插件"), false, it.message) },
    )

    // Serialize live preferences, including edits not yet flushed to the XML file.
    private fun jsonRulePrefsXml(context: Context): String? {
        val entries = context.getSharedPreferences("json_plugins", Context.MODE_PRIVATE).all
            .filter { it.key.startsWith("enabled_") && it.value is Boolean }
        if (entries.isEmpty()) return null
        val output = StringWriter()
        Xml.newSerializer().apply {
            setOutput(output)
            startDocument("UTF-8", true)
            startTag(null, "map")
            entries.toSortedMap().forEach { (key, value) ->
                startTag(null, "boolean")
                attribute(null, "name", key)
                attribute(null, "value", value.toString())
                endTag(null, "boolean")
            }
            endTag(null, "map")
            endDocument()
        }
        return output.toString()
    }

    private fun readJsonRuleEnabledStates(xml: String?): Map<String, Boolean> {
        if (xml == null) return emptyMap()
        val parser = Xml.newPullParser().apply { setInput(StringReader(xml)) }
        val states = mutableMapOf<String, Boolean>()
        var event = parser.eventType
        var hasRoot = false
        while (event != XmlPullParser.END_DOCUMENT) {
            require(event != XmlPullParser.DOCDECL && event != XmlPullParser.ENTITY_REF) { localizedString(R.string.w14_tr_unsupported_xml, "规则配置包含不支持的 XML") }
            if (event == XmlPullParser.START_TAG) {
                when {
                    parser.depth == 1 && parser.name == "map" -> hasRoot = true
                    parser.depth == 2 && parser.name == "boolean" -> {
                        val key = parser.getAttributeValue(null, "name").orEmpty()
                        val value = parser.getAttributeValue(null, "value")
                        require(key.startsWith("enabled_") && value in setOf("true", "false")) { localizedString(R.string.w14_tr_invalid_rule_toggle, "规则启用配置无效") }
                        states[key.removePrefix("enabled_")] = value == "true"
                    }
                    else -> error(localizedString(R.string.w14_tr_invalid_rule_format, "规则配置格式无效"))
                }
            }
            event = parser.nextToken()
        }
        require(hasRoot) { localizedString(R.string.w14_tr_missing_map, "规则配置缺少 map") }
        return states
    }

    private fun jsonRuleFiles(context: Context): List<BiliPaiTransferredFile> {
        val directory = File(context.filesDir, "json_plugins")
        if (!directory.exists()) return emptyList()
        require(directory.isDirectory) { localizedString(R.string.w14_tr_json_dir_unavail, "JSON 规则目录不可用") }
        val files = directory.listFiles { file -> file.isFile && file.extension == "json" }
            ?: error(localizedString(R.string.w14_tr_json_dir_read_err, "无法读取 JSON 规则目录，请重试"))
        return files.sortedBy { it.name }.map { BiliPaiTransferredFile(it.name, it.readText(Charsets.UTF_8)) }
    }

    private fun transferSettingsBridge(context: Context) = BiliPaiTransferSettingsBridge(context)

    private fun fileBytes(file: File): Long = file.takeIf { it.isFile }?.length() ?: 0L

    private fun readPackage(file: File, name: String): ByteArray {
        require(file.isFile) { localizedString(R.string.w14_tr_item_unreadable_fmt, "无法读取所选内容：$name，请重新选择", name) }
        require(file.length() <= 79_000) { localizedString(R.string.w14_tr_item_too_large_fmt, "$name 过大，请取消勾选后重试", name) }
        return file.readBytes()
    }

    private fun encode64(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.NO_WRAP or Base64.URL_SAFE)

    private fun decode64(value: String): ByteArray =
        Base64.decode(value, Base64.NO_WRAP or Base64.URL_SAFE)
}

/**
 * Thin adapter over [SettingsShareService] so transfer stays in-memory: export/import
 * work on raw JSON strings without going through share Uris.
 */
internal class BiliPaiTransferSettingsBridge(private val context: Context) {
    private val service = SettingsShareService(context)

    suspend fun exportJson(): String =
        service.createExportArtifact(profileName = localizedString(R.string.w14_tr_device_transfer, "设备传输"), includeDeviceDebug = false).json

    suspend fun applyJson(rawJson: String) {
        val session = service.buildTransferImportSession(rawJson).getOrThrow()
        service.applyImport(session).getOrThrow()
    }
}
