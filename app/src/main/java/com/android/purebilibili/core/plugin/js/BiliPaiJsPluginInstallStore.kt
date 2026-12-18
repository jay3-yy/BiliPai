package com.android.purebilibili.core.plugin.js

import android.content.Context
import com.android.purebilibili.core.plugin.PluginChange
import com.android.purebilibili.core.plugin.PluginFamily
import com.android.purebilibili.core.plugin.PluginLifecycle
import com.android.purebilibili.core.plugin.bpx.BpxOfflineCodec
import com.android.purebilibili.core.plugin.bpx.replaceAtomically
import com.android.purebilibili.plugin.sdk.PluginCapability
import java.io.File
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class InstalledBiliPaiJsPlugin(
    val manifest: BiliPaiJsPluginManifest,
    val sourceUrl: String? = null,
    val scriptPath: String,
    val installedAtMillis: Long,
    val enabled: Boolean = false,
    val grantedCapabilities: Set<PluginCapability> = emptySet(),
    val sourceSha256: String = "",
    val activationId: String = "",
)

class BiliPaiJsPluginInstallStore(
    private val rootDir: File,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private var notifyRuntime: (() -> Unit)? = null
    private val metadataDir = File(rootDir, "installed")
    private val packageDir = File(rootDir, "packages")
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    fun installPlugin(
        manifest: BiliPaiJsPluginManifest,
        script: String,
        sourceUrl: String?,
        grantedCapabilities: Set<PluginCapability>
    ): Result<InstalledBiliPaiJsPlugin> = runCatching {
        validateBiliPaiJsPluginManifest(manifest)?.let { error ->
            throw IllegalArgumentException(error)
        }
        val pluginDir = File(packageDir, manifest.id)
        pluginDir.mkdirs()
        metadataDir.mkdirs()
        val scriptFile = File(pluginDir, "plugin.js")
        val previous = scriptFile.takeIf { it.isFile }?.readText()
        val wasEnabled = readInstalled(manifest.id)?.enabled == true
        val installed = InstalledBiliPaiJsPlugin(
            manifest = manifest,
            sourceUrl = sourceUrl,
            scriptPath = scriptFile.absolutePath,
            installedAtMillis = clock(),
            enabled = false,
            sourceSha256 = BpxOfflineCodec.sha256Hex(script.toByteArray()),
            activationId = java.util.UUID.randomUUID().toString(),
            grantedCapabilities = grantedCapabilities intersect manifest.permissions
        )
        scriptFile.replaceAtomically(script)
        try {
            writeInstalled(installed)
        } catch (failure: Exception) {
            if (previous != null) scriptFile.replaceAtomically(previous) else scriptFile.delete()
            throw failure
        }
        notifyRuntime?.invoke()
        PluginLifecycle.journal.publish(PluginFamily.JS, manifest.id,
            if (previous == null) PluginChange.INSTALLED else PluginChange.UPDATED)
        if (wasEnabled) PluginLifecycle.journal.publish(PluginFamily.JS, manifest.id, PluginChange.DISABLED)
        installed
    }

    fun listInstalledPlugins(): List<InstalledBiliPaiJsPlugin> {
        return metadataDir
            .takeIf { it.exists() }
            ?.listFiles { file -> file.isFile && file.extension == "json" }
            .orEmpty()
            .mapNotNull { file -> readInstalled(file.nameWithoutExtension) }
            .sortedBy { it.manifest.title }
    }

    fun readScript(installed: InstalledBiliPaiJsPlugin): Result<String> = runCatching {
        val bytes = File(installed.scriptPath).readBytes()
        require(installed.sourceSha256.isEmpty() || BpxOfflineCodec.sha256Hex(bytes) == installed.sourceSha256) {
            "插件已被替换或源码校验失败，请重新打开"
        }
        bytes.decodeToString()
    }

    fun setEnabled(pluginId: String, enabled: Boolean): InstalledBiliPaiJsPlugin? {
        val installed = readInstalled(pluginId) ?: return null
        if (installed.enabled == enabled) return installed
        val updated = installed.copy(enabled = enabled, activationId = java.util.UUID.randomUUID().toString())
        writeInstalled(updated)
        notifyRuntime?.invoke()
        PluginLifecycle.journal.publish(PluginFamily.JS, pluginId, PluginChange.toggle(enabled))
        return updated
    }

    fun removePlugin(pluginId: String): Boolean {
        val installed = readInstalled(pluginId) ?: return false
        if (!metadataFile(pluginId).delete()) return false
        File(packageDir, installed.manifest.id).deleteRecursively()
        notifyRuntime?.invoke()
        PluginLifecycle.journal.publish(PluginFamily.JS, pluginId, PluginChange.REMOVED)
        return true
    }

    fun readInstalled(pluginId: String): InstalledBiliPaiJsPlugin? {
        val file = metadataFile(pluginId)
        if (!file.exists()) return null
        return runCatching {
            val installed = json.decodeFromString(InstalledBiliPaiJsPlugin.serializer(), file.readText(Charsets.UTF_8))
            require(installed.manifest.id == pluginId && validateBiliPaiJsPluginManifest(installed.manifest) == null)
            // 安装记录可能来自另一台设备，脚本始终从当前应用的安装目录读取。
            installed.copy(scriptPath = File(File(packageDir, pluginId), "plugin.js").absolutePath)
        }.getOrNull()
    }

    private fun writeInstalled(installed: InstalledBiliPaiJsPlugin) {
        metadataDir.mkdirs()
        metadataFile(installed.manifest.id)
            .replaceAtomically(json.encodeToString(InstalledBiliPaiJsPlugin.serializer(), installed))
    }

    private fun metadataFile(pluginId: String): File {
        return File(metadataDir, "$pluginId.json")
    }

    companion object {
        fun createDefault(context: Context): BiliPaiJsPluginInstallStore {
            return BiliPaiJsPluginInstallStore(File(context.filesDir, "bilipai_js_plugins")).apply {
                notifyRuntime = {
                    com.android.purebilibili.core.coroutines.AppScope.ioScope.launch {
                        com.android.purebilibili.core.plugin.web.WebSandboxClient.cancelExpired()
                    }
                }
            }
        }
    }
}
