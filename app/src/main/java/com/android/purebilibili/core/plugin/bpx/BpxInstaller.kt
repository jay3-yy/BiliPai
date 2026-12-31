package com.android.purebilibili.core.plugin.bpx

import android.content.Context
import com.android.purebilibili.core.plugin.PluginChange
import com.android.purebilibili.core.plugin.PluginLifecycle
import com.android.purebilibili.core.plugin.json.JsonPluginManager
import com.android.purebilibili.core.plugin.json.JsonRulePlugin
import com.android.purebilibili.core.plugin.skin.UiSkinColorTokens
import com.android.purebilibili.core.plugin.skin.UiSkinInstallStore
import com.android.purebilibili.core.plugin.skin.UiSkinManifest
import com.android.purebilibili.core.plugin.skin.UiSkinSelection
import com.android.purebilibili.core.plugin.skin.UiSkinSettingsStore
import com.android.purebilibili.core.plugin.skin.UiSkinSurface
import com.android.purebilibili.core.plugin.web.PluginSafety
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object BpxInstaller {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private val _extensionsFlow = MutableStateFlow<List<InstalledBpxRecord>>(emptyList())
    val extensionsFlow: StateFlow<List<InstalledBpxRecord>> = _extensionsFlow.asStateFlow()

    @Volatile
    private var loadedOnce = false

    internal val mutations = Mutex()
    private fun root(context: Context) = File(context.applicationContext.filesDir, "bpx_extensions")

    suspend fun ensureLoaded(context: Context) {
        if (loadedOnce) return
        withContext(Dispatchers.IO) {
            mutations.withLock {
                if (!loadedOnce) {
                    val app = context.applicationContext
                    PluginSafety.isPaused(app)
                    recover(app)
                    migrateSecrets(app)
                    refreshState(app)
                    if (extensionsFlow.value.isNotEmpty()) {
                        PluginLifecycle.hostChanged(PluginChange.RESTORED)
                    }
                }
            }
        }
    }

    private suspend fun recover(app: Context) {
        val root = root(app)
        for (file in root.listFiles().orEmpty()) {
            if (file.isDirectory && file.name.startsWith(".pending-")) {
                try {
                    BpxTransaction(root, file.name.removePrefix(".pending-")).recover { from, to ->
                        reconcile(app, from, to)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    PluginSafety.setPaused(app, true)
                    com.android.purebilibili.core.util.Logger.w("BPX", "扩展恢复未完成，保留恢复记录")
                }
            } else if (file.isDirectory && (file.name.startsWith(".prepare-") || file.name.startsWith(".done-"))) {
                file.deleteRecursively()
            }
        }
    }

    private fun migrateSecrets(app: Context) {
        root(app).listFiles { file -> file.name.endsWith(".meta.json") }.orEmpty().forEach { file ->
            try {
                val stored = json.decodeFromString(InstalledBpxRecord.serializer(), file.readText())
                if (stored.sealedSecrets == null && stored.manifest.settings.any {
                        it.type == "secret" && !stored.settingValues[it.key].isNullOrEmpty()
                    }) {
                    file.replaceAtomically(json.encodeToString(BpxSecrets.seal(stored)))
                }
            } catch (failure: Exception) {
                com.android.purebilibili.core.util.Logger.w("BPX", "无法迁移密钥，已保留原文件")
            }
        }
    }

    internal suspend fun previousVersion(context: Context, record: InstalledBpxRecord): BpxPreviewPackage? =
        withContext(Dispatchers.IO) {
            mutations.withLock {
                val id = record.manifest.id
                if (!isCurrent(record)) return@withLock null
                val previous = File(root(context), "$id.previous")
                if (!previous.isFile) return@withLock null
                BpxOfflineCodec.parseBpxSource(previous.readText(), sourceOrigin = "rollback")
                    .getOrNull()?.takeIf { it.manifest.id == id && it.sha256 != record.sha256 }
            }
        }

    internal fun invalidateAfterRestore() {
        BpxLifecycle.cancelPending()
        loadedOnce = false
        _extensionsFlow.value = emptyList()
        BpxSandboxRuntime.clearAllCaches()
        BpxRuntimeLogStore.clearAll()
    }

    private fun refreshState(app: Context) {
        _extensionsFlow.value = listInstalledSync(app)
        loadedOnce = true
    }

    fun readScriptSource(context: Context, record: InstalledBpxRecord): String? {
        val file = File(root(context), record.sourceFileName)
        if (!file.isFile) return null
        return runCatching {
            val bytes = file.readBytes()
            check(BpxOfflineCodec.sha256Hex(bytes) == record.sha256)
            bytes.decodeToString()
        }.getOrNull()
    }

    internal suspend fun installToDirectory(
        root: File,
        preview: BpxPreviewPackage,
        settingValues: Map<String, String> = emptyMap(),
        enableAfterInstall: Boolean = true,
        protect: (InstalledBpxRecord) -> InstalledBpxRecord = BpxSecrets::seal,
        existing: InstalledBpxRecord? = null,
        afterWriteHook: suspend (InstalledBpxRecord?, InstalledBpxRecord?) -> Unit = { _, _ -> },
    ): Result<InstalledBpxRecord> = runCatching {
        BpxCompatibility.requireSupported(preview.manifest)
        root.mkdirs()
        val id = preview.manifest.id
        val settings = BpxSettingsPolicy.resolveEffectiveValues(
            preview.manifest.settings, preview.inheritedSettings(existing) + settingValues,
        )
        val namespace = if (existing != null && preview.canInherit(existing)) existing.storageNamespace
            else java.util.UUID.randomUUID().toString()
        val record = InstalledBpxRecord(
            manifest = preview.manifest,
            format = preview.format,
            sha256 = preview.sha256,
            sourceFileName = "$id.bpx.${preview.format}",
            installedAtMs = System.currentTimeMillis(),
            enabled = enableAfterInstall,
            settingValues = settings,
            sourceOrigin = preview.sourceOrigin,
            trustStatus = preview.trustStatus,
            signerFingerprint = preview.signerFingerprint,
            storageNamespace = namespace,
            activationId = java.util.UUID.randomUUID().toString(),
        )
        BpxTransaction(root, id).commit(preview.rawSource, protect(record), afterWriteHook)
        record
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun installAndActivate(
        context: Context,
        preview: BpxPreviewPackage,
        settingValues: Map<String, String> = emptyMap(),
        enableAfterInstall: Boolean = true,
        approvedPrevious: InstalledBpxRecord? = null,
    ): Result<InstalledBpxRecord> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        runCatching {
            ensureLoaded(app)
            BpxCompatibility.requireSupported(preview.manifest)
            if (preview.format == "js") BpxSandboxRuntime.verifySyntax(app, preview.rawSource)
            mutations.withLock {
                val id = preview.manifest.id
                val existing = current(app, id)
                check(existing == approvedPrevious) { "已有同名扩展或配置已变化，请在插件中心重新确认更新" }
                if (preview.manifest.mounts.any { it.slot == "feed.pipe" } &&
                    existing?.manifest?.mounts?.none { it.slot == "feed.pipe" } != false
                ) {
                    JsonPluginManager.initialize(app)
                    check(JsonPluginManager.plugins.value.none { it.plugin.id == id }) { "已有同 ID 的独立规则，无法覆盖" }
                }
                if (preview.manifest.mounts.any { it.slot == "theme.skin" } &&
                    existing?.manifest?.mounts?.none { it.slot == "theme.skin" } != false
                ) {
                    check(UiSkinInstallStore.createDefault(app).listInstalledPackages().none { it.skinId == id }) {
                        "已有同 ID 的独立装扮，无法覆盖"
                    }
                }
                val effective = BpxSettingsPolicy.resolveEffectiveValues(
                    preview.manifest.settings, preview.inheritedSettings(existing) + settingValues,
                )
                val errors = BpxSettingsPolicy.validate(preview.manifest.settings, effective)
                val enabled = enableAfterInstall && errors.isEmpty()
                if (enableAfterInstall && errors.isNotEmpty() && preview.sourceOrigin != "device_transfer") {
                    error(errors.values.first())
                }
                currentCoroutineContext().ensureActive()
                val result = installToDirectory(
                    root = root(app), preview = preview, settingValues = effective,
                    enableAfterInstall = enabled, protect = BpxSecrets::seal, existing = existing,
                    afterWriteHook = { old, new -> reconcile(app, old, new) },
                )
                if (result.isFailure && File(root(app), ".pending-$id").exists()) {
                    PluginSafety.setPaused(app, true)
                    loadedOnce = false
                }
                val record = result.getOrThrow()
                BpxSandboxRuntime.invalidateCache(id)
                BpxRuntimeLogStore.clear(id)
                refreshState(app)
                BpxLifecycle.committed(existing, record, installed = true)
                record
            }
        }.onFailure { if (it is CancellationException) throw it }
    }

    private suspend fun reconcile(app: Context, old: InstalledBpxRecord?, next: InstalledBpxRecord?) {
        val id = next?.manifest?.id ?: old?.manifest?.id ?: return
        fun InstalledBpxRecord?.uses(slot: String) = this?.manifest?.mounts?.any { it.slot == slot } == true
        if (old.uses("feed.pipe") || next.uses("feed.pipe")) {
            JsonPluginManager.initialize(app)
            if (next != null && next.uses("feed.pipe") && next.manifest.rules.isNotEmpty()) {
                val manifest = next.manifest
                JsonPluginManager.installOrReplacePlugin(JsonRulePlugin(
                    id = id, name = manifest.name, description = manifest.description,
                    version = manifest.version, author = manifest.author.name, type = "feed", rules = manifest.rules,
                ), enabledOverride = next.enabled).getOrThrow()
            } else if (old.uses("feed.pipe")) JsonPluginManager.removePlugin(id, managedByBpx = true)
        }
        if (next != null && next.uses("theme.skin") && next.manifest.skin != null) {
            if (next.enabled) installSkinFromBpx(app, next.manifest) else deactivateSkinForBpx(app, id)
        } else if (old.uses("theme.skin")) uninstallSkinForBpx(app, id)
    }

    suspend fun setEnabled(context: Context, extensionId: String, enabled: Boolean) =
        change(context, extensionId) { record ->
            if (enabled) {
                BpxCompatibility.requireSupported(record.manifest)
                val errors = BpxSettingsPolicy.validate(record.manifest.settings, record.settingValues)
                check(errors.isEmpty()) { errors.values.first() }
            }
            record.copy(enabled = enabled, trippedCount = if (enabled) 0 else record.trippedCount,
                lastError = if (enabled) null else record.lastError,
                lastErrorAtMs = if (enabled) null else record.lastErrorAtMs)
        }

    suspend fun updateSettings(context: Context, expected: InstalledBpxRecord, newSettings: Map<String, String>) =
        change(context, expected.manifest.id) { record ->
            check(record == expected) { "扩展已变化，请重新打开设置" }
            val settings = BpxSettingsPolicy.resolveEffectiveValues(record.manifest.settings, newSettings)
            val errors = BpxSettingsPolicy.validate(record.manifest.settings, settings)
            check(errors.isEmpty()) { errors.values.first() }
            record.copy(settingValues = settings)
        }

    suspend fun recordExecutionSuccess(context: Context, expected: InstalledBpxRecord) =
        change(context, expected.manifest.id, expected) { record ->
            if (record.trippedCount == 0 && record.lastError == null) record
            else record.copy(trippedCount = 0, lastError = null, lastErrorAtMs = null)
        }

    suspend fun recordCircuitBreakerFailure(
        context: Context,
        expected: InstalledBpxRecord,
        errorMessage: String?,
        countTowardTrip: Boolean = true,
    ) =
        change(context, expected.manifest.id, expected) { record ->
            val count = if (countTowardTrip) record.trippedCount + 1 else record.trippedCount
            record.copy(
                trippedCount = count,
                enabled = count < 3 && record.enabled,
                lastError = errorMessage?.take(400),
                lastErrorAtMs = System.currentTimeMillis(),
            )
        }

    internal suspend fun disableForRevocation(
        context: Context,
        expected: InstalledBpxRecord,
        reason: String,
    ) =
        change(context, expected.manifest.id, expected) { record ->
            record.copy(
                enabled = false,
                lastError = reason.take(400),
                lastErrorAtMs = System.currentTimeMillis(),
            )
        }

    private suspend fun change(
        context: Context, id: String, expected: InstalledBpxRecord? = null,
        transform: (InstalledBpxRecord) -> InstalledBpxRecord,
    ) = withContext(Dispatchers.IO) {
        ensureLoaded(context)
        mutations.withLock {
            val record = current(context, id) ?: run {
                if (expected != null) return@withLock
                error("扩展已被移除，请刷新列表")
            }
            if (expected != null && !isCurrent(expected, record)) return@withLock
            val changed = transform(record)
            if (changed == record) return@withLock
            val activationChanged = record.enabled != changed.enabled || record.settingValues != changed.settingValues
            val updated = if (activationChanged) changed.copy(activationId = java.util.UUID.randomUUID().toString()) else changed
            val file = File(root(context), "$id.meta.json")
            val protectedRecord = BpxSecrets.seal(updated)
            if (record.enabled != updated.enabled && record.manifest.mounts.any { it.slot in setOf("feed.pipe", "theme.skin") }) {
                val source = checkNotNull(readScriptSource(context, record))
                BpxTransaction(root(context), id).commit(source, protectedRecord) { from, to -> reconcile(context, from, to) }
            } else file.replaceAtomically(json.encodeToString(protectedRecord))
            if (activationChanged) {
                BpxSandboxRuntime.invalidateCache(id)
            }
            refreshState(context)
            BpxLifecycle.committed(record, updated)
        }
    }

    internal fun isCurrent(expected: InstalledBpxRecord, current: InstalledBpxRecord? =
        extensionsFlow.value.firstOrNull { it.manifest.id == expected.manifest.id }): Boolean =
        current != null && expected.manifest.id == current.manifest.id && expected.activationId == current.activationId &&
            expected.installedAtMs == current.installedAtMs && expected.sha256 == current.sha256 &&
            expected.enabled == current.enabled && expected.settingValues == current.settingValues &&
            expected.storageNamespace == current.storageNamespace

    suspend fun uninstall(context: Context, extensionId: String) = withContext(Dispatchers.IO) {
        ensureLoaded(context)
        mutations.withLock {
            val old = current(context, extensionId) ?: error("扩展已被移除，请刷新列表")
            BpxTransaction(root(context), extensionId).commit(null, null) { from, to -> reconcile(context, from, to) }
            File(File(context.applicationContext.filesDir, "bpx_storage"), old.manifest.id).deleteRecursively()
            BpxLocalStickerPackImporter.deletePackFilesForExtension(context, old.manifest.id)
            BpxExternalMediaStore.clearExtension(context, old.manifest.id)
            BpxSandboxRuntime.invalidateCache(extensionId)
            BpxRuntimeLogStore.clear(extensionId)
            refreshState(context)
            BpxLifecycle.committed(old, null)
        }
    }

    private fun current(context: Context, id: String): InstalledBpxRecord? {
        require(id.matches(Regex("[a-z0-9]+(\\.[a-z0-9_]+){1,4}")))
        check(!File(root(context), ".pending-$id").exists()) { "扩展正在恢复" }
        val file = File(root(context), "$id.meta.json")
        return if (file.exists()) read(file) else null
    }

    private fun read(file: File): InstalledBpxRecord {
        val record = json.decodeFromString(InstalledBpxRecord.serializer(), file.readText())
        val id = record.manifest.id
        require(id.matches(Regex("[a-z0-9]+(\\.[a-z0-9_]+){1,4}")) && file.name == "$id.meta.json" && record.format in setOf("json", "js") &&
            record.sourceFileName == "$id.bpx.${record.format}" && record.storageNamespace.matches(Regex("[a-zA-Z0-9-]*")))
        val opened = BpxSecrets.open(record)
        val reason = BpxCompatibility.reason(record.manifest) ?: return opened
        // Keep the saved choice and settings intact across a temporary host downgrade.
        return opened.copy(enabled = false, lastError = reason)
    }

    fun listInstalledSync(context: Context): List<InstalledBpxRecord> = listInstalledFromDirectory(root(context))

    internal fun listInstalledFromDirectory(root: File): List<InstalledBpxRecord> =
        root.listFiles { file -> file.name.endsWith(".meta.json") }.orEmpty()
            .mapNotNull { file ->
                runCatching { read(file) }.getOrNull()?.takeUnless {
                    File(root, ".pending-${it.manifest.id}").exists()
                }
            }.sortedByDescending { it.installedAtMs }

    private fun installSkinFromBpx(context: Context, bpx: BpxManifest) {
        val spec = bpx.skin ?: return
        val surfaces = spec.surfaces.mapNotNullTo(linkedSetOf()) { name ->
            if (name == "PLAYER_CHROME") UiSkinSurface.PLAYER_PROGRESS else UiSkinSurface.entries.find { it.name == name }
        }.ifEmpty { setOf(UiSkinSurface.HOME_TOP_CHROME, UiSkinSurface.HOME_BOTTOM_BAR) }

        val light = spec.tokens.light
        val dark = spec.tokens.dark
        val glass = spec.tokens.liquidGlass
        val uiManifest = UiSkinManifest(
            formatVersion = 1,
            skinId = bpx.id,
            displayName = bpx.name,
            version = bpx.version,
            apiVersion = 1,
            author = bpx.author.name,
            surfaces = surfaces,
            colors = UiSkinColorTokens(
                topAtmosphereTint = light?.topAtmosphereTint ?: dark?.topAtmosphereTint,
                topForegroundTint = light?.topForegroundTint,
                topForegroundDarkTint = dark?.topForegroundTint,
                bottomBarTrimTint = light?.bottomBarTrimTint ?: dark?.bottomBarTrimTint,
                bottomBarIconTint = light?.bottomBarIconTint,
                bottomBarIconDarkTint = dark?.bottomBarIconTint,
                bottomBarSelectedTint = light?.bottomBarSelectedTint,
                bottomBarSelectedDarkTint = dark?.bottomBarSelectedTint,
                playerProgressActiveTint = light?.seekbarAccent ?: dark?.seekbarAccent,
                liquidGlassSurfaceTint = glass?.surfaceTint,
                liquidGlassTintOpacity = glass?.tintOpacity?.coerceIn(0.08f, 0.45f),
            ),
            licenseNote = bpx.licenseNote ?: bpx.license ?: "BPX Theme Skin",
            communityShareable = !bpx.licenseNote.isNullOrBlank(),
            containsOfficialAssets = false,
        )
        val pkgBytes = ByteArrayOutputStream().use { out ->
            ZipOutputStream(out).use { zip ->
                zip.putNextEntry(ZipEntry("skin-manifest.json").apply { time = 0L })
                zip.write(json.encodeToString(UiSkinManifest.serializer(), uiManifest).toByteArray())
                zip.closeEntry()
            }
            out.toByteArray()
        }
        val store = UiSkinInstallStore.createDefault(context)
        val preview = store.previewPackage(pkgBytes).getOrThrow()
        val installed = store.installPreview(preview, pkgBytes).getOrThrow()
        UiSkinSettingsStore.setSelection(
            context = context,
            selection = UiSkinSelection(
                enabled = true,
                selectedSkinId = installed.skinId,
                selectedInstallId = installed.installId,
            )
        )
    }

    private fun deactivateSkinForBpx(context: Context, skinId: String) {
        val currentSelection = UiSkinSettingsStore.readSelection(context)
        if (currentSelection.selectedSkinId == skinId && currentSelection.enabled) {
            UiSkinSettingsStore.setSelection(
                context = context,
                selection = currentSelection.copy(enabled = false),
            )
        }
    }

    private fun uninstallSkinForBpx(context: Context, skinId: String) {
        val currentSelection = UiSkinSettingsStore.readSelection(context)
        if (currentSelection.selectedSkinId == skinId) {
            UiSkinSettingsStore.setSelection(
                context = context,
                selection = currentSelection.copy(
                    enabled = false,
                    selectedSkinId = null,
                    selectedInstallId = null,
                ),
            )
        }
        val store = UiSkinInstallStore.createDefault(context)
        store.listInstalledPackages()
            .filter { it.skinId == skinId }
            .forEach { pkg -> store.deleteInstalledPackage(pkg.installId).getOrThrow() }
    }
}
