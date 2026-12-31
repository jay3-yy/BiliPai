package com.android.purebilibili.core.plugin.bpx

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 随安装包内置的 BPX 官方示例扩展清单：
 * 无需联网或等待远程订阅源重签发版，用户在插件中心即可一键预览并安装。
 */
data class BpxBuiltinExtensionEntry(
    val id: String,
    val name: String,
    val description: String,
    val assetPath: String,
    val format: String,
)

object BpxBuiltinCatalog {
    val entries: List<BpxBuiltinExtensionEntry> = emptyList()

    suspend fun loadPreview(
        context: Context,
        entry: BpxBuiltinExtensionEntry,
    ): Result<BpxPreviewPackage> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.applicationContext.assets.open(entry.assetPath)
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
            BpxOfflineCodec.parseBpxSource(
                rawSource = raw,
                sourceOrigin = "builtin:${entry.id}",
                trustStatus = BpxTrustStatus.OFFICIAL_REGISTRY,
                sourceFileName = entry.assetPath.substringAfterLast('/'),
            ).getOrThrow()
        }.onFailure { if (it is CancellationException) throw it }
    }
}
