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
    val entries: List<BpxBuiltinExtensionEntry> = listOf(
        BpxBuiltinExtensionEntry(
            id = "demo.composer.comment_formatter",
            name = "评论排版与防剧透助手",
            description = "纯本地零联网脚本：时间轴换行排版、加剧透预警、清理多余标点，均需预览确认",
            assetPath = "bpx_builtin/comment-formatter.bpx.js",
            format = "js",
        ),
    )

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
