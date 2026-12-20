package com.android.purebilibili.feature.settings.backup

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesFileSerializer
import com.android.purebilibili.BuildConfig
import com.android.purebilibili.core.plugin.bpx.InstalledBpxRecord
import com.android.purebilibili.core.plugin.bpx.forExport
import com.android.purebilibili.core.plugin.bpx.BpxInstaller
import com.android.purebilibili.core.plugin.bpx.BpxOfflineCodec
import com.android.purebilibili.core.plugin.js.InstalledBiliPaiJsPlugin
import com.android.purebilibili.core.plugin.js.validateBiliPaiJsPluginManifest
import com.android.purebilibili.core.store.settingsDataStore
import com.android.purebilibili.core.store.withoutLegacyAssistantConfig
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal const val APP_BACKUP_SCHEMA_VERSION = 2
internal const val APP_BACKUP_MANIFEST_ENTRY = "manifest.json"

private const val ENTRY_DATASTORE_SETTINGS = "datastore/settings_prefs.preferences_pb"
private const val ENTRY_DATASTORE_PLUGIN = "datastore/plugin_prefs.preferences_pb"
private const val ENTRY_SHARED_PREFS_JSON_PLUGIN = "shared_prefs/json_plugins.xml"
private const val ENTRY_SHARED_PREFS_JS_LAYOUT_PRESETS = "shared_prefs/bilipai_js_layout_presets.xml"
private const val ENTRY_SHARED_PREFS_KEEPSAKES = "shared_prefs/completion_keepsakes.xml"
private const val ENTRY_SHARED_PREFS_TODAY_PROFILE = "shared_prefs/today_watch_profile.xml"
private const val ENTRY_SHARED_PREFS_TODAY_FEEDBACK = "shared_prefs/today_watch_feedback.xml"
private const val ENTRY_SHARED_PREFS_PLAYLIST_STATE = "shared_prefs/playlist_manager_state.xml"

private const val DIR_JSON_PLUGINS = "json_plugins/"
private const val DIR_BPX_EXTENSIONS = "bpx_extensions/"
private const val DIR_JS_PLUGIN_RECORDS = "bilipai_js_plugins/installed/"
private const val DIR_JS_PLUGIN_PACKAGES = "bilipai_js_plugins/packages/"
private const val DIR_SETTINGS_PROFILES = "files/settings-profiles/"
private const val DIR_LIQUID_GLASS_PROFILES = "files/liquid-glass-profiles/"

private const val MAX_RESTORE_ENTRY_BYTES = 16L * 1024L * 1024L
private val jsPluginPackagePath = Regex("[A-Za-z0-9_.-]{1,64}/plugin\\.js")
private val restoreLock = Mutex()

private val BACKUP_TIME_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.getDefault())

private val backupManifestJson = Json {
    prettyPrint = true
    encodeDefaults = true
    ignoreUnknownKeys = true
}

enum class AppBackupScope(
    val id: String,
    private val defaultLabel: String,
    private val defaultDescription: String,
    val labelRes: Int,
    val descriptionRes: Int,
) {
    SETTINGS(
        id = "settings",
        defaultLabel = "应用设置与预设",
        defaultDescription = "外观、播放、手势、弹幕、导航与已保存配置预设",
        labelRes = R.string.w16a_bak_scope_settings,
        descriptionRes = R.string.w16a_bak_scope_settings_desc,
    ),
    PLUGINS(
        id = "plugins",
        defaultLabel = "插件与扩展",
        defaultDescription = "插件开关、JSON、BPX 和原生 JS 插件与布局预设",
        labelRes = R.string.settings_group_plugins_extensions,
        descriptionRes = R.string.w16a_bak_scope_plugins_desc,
    ),
    PERSONAL(
        id = "personal",
        defaultLabel = "纪念与本地偏好",
        defaultDescription = "完结纪念短评、今日推荐偏好与本地播单状态",
        labelRes = R.string.w16a_bak_scope_personal,
        descriptionRes = R.string.w16a_bak_scope_personal_desc,
    );

    val label: String get() = localizedString(labelRes, defaultLabel)
    val description: String get() = localizedString(descriptionRes, defaultDescription)

    companion object {
        fun fromId(id: String): AppBackupScope? = entries.firstOrNull { it.id == id }
    }
}

@Serializable
data class AppBackupManifest(
    val schemaVersion: Int = APP_BACKUP_SCHEMA_VERSION,
    val app: String = "BiliPai",
    val appVersion: String = "",
    val createdAtEpochMs: Long = 0L,
    val createdAtIso: String = "",
    val includedScopes: List<String> = emptyList(),
    val entryCount: Int = 0,
    val totalRawBytes: Long = 0L,
    val entries: List<String> = emptyList(),
)

data class AppBackupArchiveInspection(
    val manifest: AppBackupManifest?,
    val restorableEntryCount: Int,
    val detectedScopes: Set<AppBackupScope>,
    val isLegacyV1: Boolean,
)

data class AppBackupRestoreReport(
    val restoredCount: Int,
    val skippedCount: Int,
    val restoredScopes: Set<AppBackupScope>,
    val manifest: AppBackupManifest?,
    val settingsRestored: Boolean = false,
)

internal fun classifyBackupEntryScope(rawEntryName: String): AppBackupScope? {
    val entryName = rawEntryName.trim()
    if (entryName.isEmpty() || entryName.contains("..") || entryName.startsWith("/") || entryName.contains('\\')) {
        return null
    }
    return when {
        entryName == ENTRY_DATASTORE_SETTINGS -> AppBackupScope.SETTINGS
        isSafeSingleJsonFileInDir(entryName, DIR_SETTINGS_PROFILES) -> AppBackupScope.SETTINGS
        isSafeSingleJsonFileInDir(entryName, DIR_LIQUID_GLASS_PROFILES) -> AppBackupScope.SETTINGS

        entryName == ENTRY_DATASTORE_PLUGIN -> AppBackupScope.PLUGINS
        entryName == ENTRY_SHARED_PREFS_JSON_PLUGIN -> AppBackupScope.PLUGINS
        entryName == ENTRY_SHARED_PREFS_JS_LAYOUT_PRESETS -> AppBackupScope.PLUGINS
        isSafeSingleJsonFileInDir(entryName, DIR_JSON_PLUGINS) -> AppBackupScope.PLUGINS
        isSafeSingleFileInDir(entryName, DIR_BPX_EXTENSIONS) &&
            (entryName.endsWith(".meta.json") || entryName.endsWith(".bpx.json") || entryName.endsWith(".bpx.js")) -> AppBackupScope.PLUGINS
        isSafeSingleJsonFileInDir(entryName, DIR_JS_PLUGIN_RECORDS) -> AppBackupScope.PLUGINS
        entryName.startsWith(DIR_JS_PLUGIN_PACKAGES) &&
            jsPluginPackagePath.matches(entryName.removePrefix(DIR_JS_PLUGIN_PACKAGES)) -> AppBackupScope.PLUGINS

        entryName == ENTRY_SHARED_PREFS_KEEPSAKES -> AppBackupScope.PERSONAL
        entryName == ENTRY_SHARED_PREFS_TODAY_PROFILE -> AppBackupScope.PERSONAL
        entryName == ENTRY_SHARED_PREFS_TODAY_FEEDBACK -> AppBackupScope.PERSONAL
        entryName == ENTRY_SHARED_PREFS_PLAYLIST_STATE -> AppBackupScope.PERSONAL

        else -> null
    }
}

internal fun formatBackupSize(sizeBytes: Long): String {
    val safe = sizeBytes.coerceAtLeast(0L)
    return when {
        safe < 1024L -> "$safe B"
        safe < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
        else -> String.format(Locale.US, "%.2f MB", safe / (1024.0 * 1024.0))
    }
}

internal fun formatBackupTimestamp(
    epochMs: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
): String {
    if (epochMs <= 0L) return localizedString(R.string.w16a_unknown_time, "未知时间")
    return BACKUP_TIME_FORMATTER.format(Instant.ofEpochMilli(epochMs).atZone(zoneId))
}

private fun isSafeSingleFileInDir(entryName: String, dirPrefix: String): Boolean {
    if (!entryName.startsWith(dirPrefix)) return false
    val fileName = entryName.removePrefix(dirPrefix)
    if (fileName.isBlank() || fileName.contains('/') || fileName.contains('\\')) return false
    return true
}

private fun isSafeSingleJsonFileInDir(entryName: String, dirPrefix: String): Boolean =
    isSafeSingleFileInDir(entryName, dirPrefix) && entryName.endsWith(".json", ignoreCase = true)

/**
 * 统一应用备份归档引擎：
 * - 按作用域（设置/插件/纪念与本地偏好）打包与选择性恢复，显式排除登录凭据与 WebDAV 密码。
 * - 兼容旧版 v1 备份包（仅含 settings/plugin DataStore 与 json_plugins）。
 * - 恢复写入采用临时文件原子替换与规范路径边界校验，避免中途中断破坏本地持久化文件。
 */
internal class AppBackupArchiveEngine(
    private val filesDir: File,
    private val sharedPrefsDir: File,
    private val appVersion: String,
    private val restoreSettings: (suspend (Preferences) -> Unit)? = null,
) {
    constructor(context: Context) : this(
        filesDir = context.filesDir,
        sharedPrefsDir = File(context.applicationInfo.dataDir, "shared_prefs"),
        appVersion = BuildConfig.VERSION_NAME,
        restoreSettings = { preferences -> context.settingsDataStore.updateData { preferences } },
    )

    suspend fun createArchive(
        scopes: Set<AppBackupScope> = AppBackupScope.entries.toSet(),
        nowEpochMs: Long = System.currentTimeMillis(),
    ): ByteArray = BpxInstaller.mutations.withLock { createArchiveLocked(scopes, nowEpochMs) }

    private suspend fun portablePreferences(file: File): ByteArray {
        val prefs = file.inputStream().use { PreferencesFileSerializer.readFrom(it) }.withoutLegacyAssistantConfig()
        val output = ByteArrayOutputStream()
        PreferencesFileSerializer.writeTo(prefs, output)
        return output.toByteArray()
    }

    private suspend fun createArchiveLocked(scopes: Set<AppBackupScope>, nowEpochMs: Long): ByteArray {
        val activeScopes = scopes.ifEmpty { AppBackupScope.entries.toSet() }
        val sources = collectSourceEntries(activeScopes)
        val portableSettings = sources.firstOrNull { it.first == ENTRY_DATASTORE_SETTINGS }
            ?.second?.let { portablePreferences(it) }
        val totalRawBytes = sources.sumOf { (name, file) ->
            if (name == ENTRY_DATASTORE_SETTINGS && portableSettings != null) portableSettings.size.toLong()
            else file.length()
        }
        val manifest = AppBackupManifest(
            schemaVersion = APP_BACKUP_SCHEMA_VERSION,
            appVersion = appVersion,
            createdAtEpochMs = nowEpochMs,
            createdAtIso = Instant.ofEpochMilli(nowEpochMs).toString(),
            includedScopes = activeScopes.map { it.id }.sorted(),
            entryCount = sources.size,
            totalRawBytes = totalRawBytes,
            entries = sources.map { it.first },
        )

        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry(APP_BACKUP_MANIFEST_ENTRY))
            zip.write(backupManifestJson.encodeToString(AppBackupManifest.serializer(), manifest).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            for ((entryName, file) in sources) {
                if (!file.exists() || !file.isFile) continue
                zip.putNextEntry(ZipEntry(entryName))
                if (entryName == ENTRY_DATASTORE_SETTINGS) {
                    zip.write(checkNotNull(portableSettings))
                } else if (entryName.startsWith(DIR_BPX_EXTENSIONS) && entryName.endsWith(".meta.json")) {
                    val record = backupManifestJson.decodeFromString(InstalledBpxRecord.serializer(), file.readText())
                    zip.write(backupManifestJson.encodeToString(InstalledBpxRecord.serializer(), record.forExport()).toByteArray())
                } else file.inputStream().use { input -> input.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return output.toByteArray()
    }

    fun inspectArchive(zipBytes: ByteArray): AppBackupArchiveInspection {
        var manifest: AppBackupManifest? = null
        val detectedScopes = linkedSetOf<AppBackupScope>()
        var restorableEntries = 0

        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val name = entry.name.trim()
                    if (name == APP_BACKUP_MANIFEST_ENTRY) {
                        val raw = readBoundedBytes(zip).toString(Charsets.UTF_8)
                        manifest = runCatching {
                            backupManifestJson.decodeFromString(AppBackupManifest.serializer(), raw)
                        }.getOrNull()
                    } else {
                        val scope = classifyBackupEntryScope(name)
                        if (scope != null) {
                            detectedScopes += scope
                            restorableEntries++
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val isLegacyV1 = manifest == null || (manifest?.schemaVersion ?: 1) < APP_BACKUP_SCHEMA_VERSION
        return AppBackupArchiveInspection(
            manifest = manifest,
            restorableEntryCount = restorableEntries,
            detectedScopes = detectedScopes,
            isLegacyV1 = isLegacyV1,
        )
    }

    suspend fun restoreArchive(
        zipBytes: ByteArray,
        allowedScopes: Set<AppBackupScope> = AppBackupScope.entries.toSet(),
    ): AppBackupRestoreReport = restoreLock.withLock {
        BpxInstaller.mutations.withLock { restoreLocked(zipBytes, allowedScopes) }
    }

    private suspend fun restoreLocked(zipBytes: ByteArray, allowedScopes: Set<AppBackupScope>): AppBackupRestoreReport {
        val activeScopes = allowedScopes.ifEmpty { AppBackupScope.entries.toSet() }
        var manifest: AppBackupManifest? = null
        var skippedCount = 0
        val restoredScopes = linkedSetOf<AppBackupScope>()
        val staged = linkedMapOf<String, StagedRestoreFile>()
        val requiredPluginFiles = mutableSetOf<String>()
        val replaced = mutableListOf<StagedRestoreFile>()
        filesDir.mkdirs()
        val stagingDir = Files.createTempDirectory(filesDir.toPath(), "backup-restore-").toFile()
        var rollbackFailed = false
        try {
            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val name = entry.name.trim()
                        if (name == APP_BACKUP_MANIFEST_ENTRY) {
                            val raw = readBoundedBytes(zip).toString(Charsets.UTF_8)
                            manifest = runCatching {
                                backupManifestJson.decodeFromString(AppBackupManifest.serializer(), raw)
                            }.getOrNull()
                        } else {
                            val scope = classifyBackupEntryScope(name)
                            val target = if (scope != null && scope in activeScopes) resolveTargetFile(name) else null
                            if (scope != null && target != null) {
                                check(name !in staged) { localizedString(R.string.w16a_bak_dup_file_fmt, "备份中存在重复文件：$name", name) }
                                val bytes = readBoundedBytes(zip)
                                requiredPluginFile(name, bytes)?.let(requiredPluginFiles::add)
                                val pending = File(stagingDir, "${staged.size}.new")
                                pending.outputStream().use { out ->
                                    out.write(bytes)
                                    out.fd.sync()
                                }
                                staged[name] = StagedRestoreFile(target, pending, File(stagingDir, "${staged.size}.previous"))
                                restoredScopes += scope
                            } else {
                                skippedCount++
                            }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
            val expectedEntries = manifest?.entries.orEmpty().filter {
                classifyBackupEntryScope(it)?.let(activeScopes::contains) == true
            }
            check(staged.keys.containsAll(expectedEntries)) { localizedString(R.string.w16a_bak_missing_manifest, "备份缺少清单中选定的文件") }
            check(staged.keys.containsAll(requiredPluginFiles)) { localizedString(R.string.w16a_bak_missing_plg_file, "备份中的插件缺少安装文件") }
            sanitizeBpxRestore(staged)
            staged[ENTRY_DATASTORE_SETTINGS]?.pending?.let { file ->
                file.writeBytes(portablePreferences(file))
            }
            val settingsFile = if (restoreSettings != null) staged[ENTRY_DATASTORE_SETTINGS] else null
            val settings = settingsFile?.pending?.inputStream()?.use { PreferencesFileSerializer.readFrom(it) }
            // 整包校验完以后再保存旧文件并提交，以便任一替换失败时回滚。
            val directFiles = staged.values.filterNot { it === settingsFile }
            directFiles.forEach { file ->
                if (file.target.exists()) file.target.copyTo(file.previous)
            }
            withContext(NonCancellable) {
                directFiles.forEach { file ->
                    Files.createDirectories(checkNotNull(file.target.parentFile).toPath())
                    replaceRestoreFile(file.pending, file.target)
                    replaced += file
                }
                if (settings != null) checkNotNull(restoreSettings).invoke(settings)
            }
        } catch (error: Exception) {
            replaced.asReversed().forEach { file ->
                try {
                    if (file.previous.exists()) replaceRestoreFile(file.previous, file.target)
                    else Files.deleteIfExists(file.target.toPath())
                } catch (rollbackError: Exception) {
                    rollbackFailed = true
                    error.addSuppressed(rollbackError)
                }
            }
            throw error
        } finally {
            if (!rollbackFailed) stagingDir.deleteRecursively()
        }

        if (staged.keys.any { it.startsWith(DIR_BPX_EXTENSIONS) }) BpxInstaller.invalidateAfterRestore()
        return AppBackupRestoreReport(
            restoredCount = staged.size,
            skippedCount = skippedCount,
            restoredScopes = restoredScopes,
            manifest = manifest,
            settingsRestored = ENTRY_DATASTORE_SETTINGS in staged,
        )
    }

    private data class StagedRestoreFile(val target: File, val pending: File, val previous: File)

    private fun sanitizeBpxRestore(staged: Map<String, StagedRestoreFile>) {
        for ((name, entry) in staged) {
            if (!name.startsWith(DIR_BPX_EXTENSIONS) || !name.endsWith(".meta.json")) continue
            val record = backupManifestJson.decodeFromString(InstalledBpxRecord.serializer(), entry.pending.readText())
            val source = staged.getValue(DIR_BPX_EXTENSIONS + record.sourceFileName).pending
            val parsed = BpxOfflineCodec.parseBpxSource(source.readText()).getOrThrow()
            require(parsed.sha256 == record.sha256 && parsed.manifest.id == record.manifest.id &&
                parsed.format == record.format) { "备份扩展的源码与清单不一致" }
            val existing = if (entry.target.isFile) {
                backupManifestJson.decodeFromString(InstalledBpxRecord.serializer(), entry.target.readText())
            } else null
            require(existing == null || existing.sha256 == parsed.sha256) {
                "已安装的 ${record.manifest.id} 与备份版本不同，请先在插件中心确认替换"
            }
            val clean = record.copy(manifest = parsed.manifest).forExport()
            val restored = clean.copy(
                enabled = existing?.enabled ?: false,
                storageNamespace = existing?.storageNamespace ?: java.util.UUID.randomUUID().toString(),
                activationId = java.util.UUID.randomUUID().toString(),
                sealedSecrets = existing?.sealedSecrets,
                sourceOrigin = existing?.sourceOrigin ?: clean.sourceOrigin,
                signerFingerprint = existing?.signerFingerprint,
                trustStatus = existing?.trustStatus ?: clean.trustStatus,
            )
            source.writeText(parsed.rawSource)
            entry.pending.writeText(backupManifestJson.encodeToString(InstalledBpxRecord.serializer(), restored))
        }
        staged.keys.filter { it.startsWith(DIR_BPX_EXTENSIONS) && !it.endsWith(".meta.json") }.forEach { name ->
            val meta = staged[name.substringBeforeLast(".bpx.") + ".meta.json"]
            require(meta != null && backupManifestJson.decodeFromString(
                InstalledBpxRecord.serializer(), meta.pending.readText()
            ).sourceFileName == name.removePrefix(DIR_BPX_EXTENSIONS)) { "备份扩展缺少匹配的清单" }
        }
    }

    private fun requiredPluginFile(name: String, bytes: ByteArray): String? = when {
        name.startsWith(DIR_BPX_EXTENSIONS) && name.endsWith(".meta.json") -> {
            val record = backupManifestJson.decodeFromString(InstalledBpxRecord.serializer(), bytes.toString(Charsets.UTF_8))
            val id = name.removePrefix(DIR_BPX_EXTENSIONS).removeSuffix(".meta.json")
            check(record.manifest.id.replace(Regex("[^A-Za-z0-9_.-]"), "_") == id &&
                record.format in setOf("json", "js") && record.sourceFileName == "$id.bpx.${record.format}"
            ) { localizedString(R.string.w16a_bak_invalid_bpx_fmt, "BPX 插件安装记录无效：$id", id) }
            DIR_BPX_EXTENSIONS + record.sourceFileName
        }
        name.startsWith(DIR_JS_PLUGIN_RECORDS) -> {
            val record = backupManifestJson.decodeFromString(InstalledBiliPaiJsPlugin.serializer(), bytes.toString(Charsets.UTF_8))
            val id = name.removePrefix(DIR_JS_PLUGIN_RECORDS).substringBeforeLast('.')
            check(record.manifest.id == id && validateBiliPaiJsPluginManifest(record.manifest) == null) {
                localizedString(R.string.w16a_bak_invalid_js_fmt, "JS 插件安装记录无效：$id", id)
            }
            "$DIR_JS_PLUGIN_PACKAGES$id/plugin.js"
        }
        else -> null
    }

    private fun collectSourceEntries(scopes: Set<AppBackupScope>): List<Pair<String, File>> {
        val result = mutableListOf<Pair<String, File>>()

        fun addIfPresent(entryName: String, file: File) {
            if (file.exists() && file.isFile) {
                result += entryName to file
            }
        }

        fun addJsonDirectory(entryPrefix: String, dir: File) {
            if (!dir.exists() || !dir.isDirectory) return
            dir.listFiles()
                ?.filter { it.isFile && it.extension.equals("json", ignoreCase = true) }
                ?.sortedBy { it.name }
                ?.forEach { file ->
                    result += "$entryPrefix${file.name}" to file
                }
        }

        if (AppBackupScope.SETTINGS in scopes) {
            addIfPresent(ENTRY_DATASTORE_SETTINGS, File(filesDir, "datastore/settings_prefs.preferences_pb"))
            addJsonDirectory(DIR_SETTINGS_PROFILES, File(filesDir, "settings-profiles"))
            addJsonDirectory(DIR_LIQUID_GLASS_PROFILES, File(filesDir, "liquid-glass-profiles"))
        }

        if (AppBackupScope.PLUGINS in scopes) {
            addIfPresent(ENTRY_DATASTORE_PLUGIN, File(filesDir, "datastore/plugin_prefs.preferences_pb"))
            addIfPresent(ENTRY_SHARED_PREFS_JSON_PLUGIN, File(sharedPrefsDir, "json_plugins.xml"))
            addIfPresent(ENTRY_SHARED_PREFS_JS_LAYOUT_PRESETS, File(sharedPrefsDir, "bilipai_js_layout_presets.xml"))
            addJsonDirectory(DIR_JSON_PLUGINS, File(filesDir, "json_plugins"))
            File(filesDir, DIR_BPX_EXTENSIONS).listFiles().orEmpty()
                .filter { classifyBackupEntryScope(DIR_BPX_EXTENSIONS + it.name) == AppBackupScope.PLUGINS }
                .sortedBy { it.name }
                .forEach { addIfPresent(DIR_BPX_EXTENSIONS + it.name, it) }
            addJsonDirectory(DIR_JS_PLUGIN_RECORDS, File(filesDir, DIR_JS_PLUGIN_RECORDS))
            File(filesDir, DIR_JS_PLUGIN_PACKAGES).listFiles().orEmpty().sortedBy { it.name }.forEach { dir ->
                val entryName = "$DIR_JS_PLUGIN_PACKAGES${dir.name}/plugin.js"
                if (classifyBackupEntryScope(entryName) == AppBackupScope.PLUGINS) {
                    addIfPresent(entryName, File(dir, "plugin.js"))
                }
            }
        }

        if (AppBackupScope.PERSONAL in scopes) {
            addIfPresent(ENTRY_SHARED_PREFS_KEEPSAKES, File(sharedPrefsDir, "completion_keepsakes.xml"))
            addIfPresent(ENTRY_SHARED_PREFS_TODAY_PROFILE, File(sharedPrefsDir, "today_watch_profile.xml"))
            addIfPresent(ENTRY_SHARED_PREFS_TODAY_FEEDBACK, File(sharedPrefsDir, "today_watch_feedback.xml"))
            addIfPresent(ENTRY_SHARED_PREFS_PLAYLIST_STATE, File(sharedPrefsDir, "playlist_manager_state.xml"))
        }

        return result
    }

    private fun resolveTargetFile(entryName: String): File? {
        val (baseDir, candidate) = when {
            entryName == ENTRY_DATASTORE_SETTINGS -> filesDir to File(filesDir, "datastore/settings_prefs.preferences_pb")
            entryName == ENTRY_DATASTORE_PLUGIN -> filesDir to File(filesDir, "datastore/plugin_prefs.preferences_pb")
            entryName == ENTRY_SHARED_PREFS_JSON_PLUGIN -> sharedPrefsDir to File(sharedPrefsDir, "json_plugins.xml")
            entryName == ENTRY_SHARED_PREFS_JS_LAYOUT_PRESETS -> sharedPrefsDir to File(sharedPrefsDir, "bilipai_js_layout_presets.xml")
            entryName == ENTRY_SHARED_PREFS_KEEPSAKES -> sharedPrefsDir to File(sharedPrefsDir, "completion_keepsakes.xml")
            entryName == ENTRY_SHARED_PREFS_TODAY_PROFILE -> sharedPrefsDir to File(sharedPrefsDir, "today_watch_profile.xml")
            entryName == ENTRY_SHARED_PREFS_TODAY_FEEDBACK -> sharedPrefsDir to File(sharedPrefsDir, "today_watch_feedback.xml")
            entryName == ENTRY_SHARED_PREFS_PLAYLIST_STATE -> sharedPrefsDir to File(sharedPrefsDir, "playlist_manager_state.xml")
            entryName.startsWith(DIR_JSON_PLUGINS) -> {
                val fileName = entryName.removePrefix(DIR_JSON_PLUGINS)
                filesDir to File(filesDir, "json_plugins/$fileName")
            }
            entryName.startsWith(DIR_BPX_EXTENSIONS) || entryName.startsWith(DIR_JS_PLUGIN_RECORDS) ||
                entryName.startsWith(DIR_JS_PLUGIN_PACKAGES) -> filesDir to File(filesDir, entryName)
            entryName.startsWith(DIR_SETTINGS_PROFILES) -> {
                val fileName = entryName.removePrefix(DIR_SETTINGS_PROFILES)
                filesDir to File(filesDir, "settings-profiles/$fileName")
            }
            entryName.startsWith(DIR_LIQUID_GLASS_PROFILES) -> {
                val fileName = entryName.removePrefix(DIR_LIQUID_GLASS_PROFILES)
                filesDir to File(filesDir, "liquid-glass-profiles/$fileName")
            }
            else -> return null
        }

        val canonicalBase = baseDir.canonicalFile
        val canonicalCandidate = candidate.canonicalFile
        val basePath = canonicalBase.path.let { if (it.endsWith(File.separator)) it else it + File.separator }
        if (!canonicalCandidate.path.startsWith(basePath)) return null
        return candidate
    }

    private fun readBoundedBytes(input: ZipInputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > MAX_RESTORE_ENTRY_BYTES) {
                throw IllegalStateException(localizedString(R.string.w16a_bak_file_too_large, "备份内单文件体积超出安全限制"))
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun replaceRestoreFile(source: File, target: File) {
        Files.move(source.toPath(), target.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
    }
}
