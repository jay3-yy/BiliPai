package com.android.purebilibili.core.util

/** 列表图片按受支持 CDN 的压缩质量与视口宽度桶裁剪，保留已有尺寸与查询参数边界。 */
object BiliImageQualityPolicy {
    data class ResolvedImageUrl(
        val url: String,
        val appliedWidthBucket: Int? = null,
    )

    const val HIGH_QUALITY = 100
    const val SLOW_NETWORK_QUALITY = 40
    const val DATA_SAVER_QUALITY = 10
    const val DATA_SAVER_COVER_MAX_WIDTH_PX = 240
    private val cdnWidthBuckets = intArrayOf(240, 320, 480, 672, 960, 1280)
    private val supportedHosts = arrayOf("hdslb.com", "biliimg.com")
    private val qualityParameter = Regex("(?:^|_)\\d+q(?=_|$)")
    private val widthParameter = Regex("(?:^|_)\\d+w(?=_|$)")
    private val rasterExtension = Regex("\\.(jpg|jpeg|png|webp)$", RegexOption.IGNORE_CASE)
    private val originalImageExtension = Regex("\\.(jpg|jpeg|png|webp|gif|bmp|avif|heic|heif)$", RegexOption.IGNORE_CASE)
    private val cdnTransform = Regex("(?:\\d+[a-z]+_)*(?:\\d+[a-z]+|![a-z0-9_-]+)(?:\\.[a-z0-9]+)?", RegexOption.IGNORE_CASE)

    internal fun supportsCdnTransforms(url: String): Boolean {
        if ('?' in url || '#' in url) return false
        val host = runCatching { java.net.URI(url).host }.getOrNull()?.lowercase() ?: return false
        return supportedHosts.any { host == it || host.endsWith(".$it") }
    }

    /** 只移除受支持 CDN 文件名末尾的转换参数，保留签名及普通 URL 中的 @。 */
    fun resolveOriginalUrl(url: String): String =
        if ('@' in url && supportsCdnTransforms(url)) stripCdnTransform(url) else url

    private fun stripCdnTransform(url: String): String {
        val suffixStart = url.lastIndexOf('@')
        if (suffixStart <= url.lastIndexOf('/')) return url
        val original = url.substring(0, suffixStart)
        return if (originalImageExtension.containsMatchIn(original) && cdnTransform.matches(url.substring(suffixStart + 1))) {
            original
        } else {
            url
        }
    }

    /** 将目标像素宽度量化到标准 CDN 边缘缓存桶；超大尺寸返回 null 保留原宽。 */
    fun resolveCdnWidthBucket(targetWidthPx: Int): Int? {
        if (targetWidthPx <= 0) return null
        return cdnWidthBuckets.firstOrNull { it >= targetWidthPx }
    }

    fun supportedCdnWidthBuckets(): List<Int> = cdnWidthBuckets.toList()

    fun resolveUrl(url: String, dataSaver: Boolean): String =
        resolveUrl(url, if (dataSaver) DATA_SAVER_QUALITY else HIGH_QUALITY)

    /** 大图预览的质量独立于列表；用户选择原图时保留源地址。 */
    fun resolvePreviewUrl(url: String, quality: Int, originalQuality: Boolean): String =
        if (originalQuality || quality <= 0) url else resolveUrl(url, quality)

    fun resolveUrl(url: String, quality: Int, targetWidthPx: Int? = null): String =
        resolveUrlWithMetadata(url, quality, targetWidthPx).url

    /**
     * 解析最终图片 URL 并返回本次实际追加到 URL 中的 CDN 宽度桶；
     * 若原 URL 已自带宽度参数（如 `640w`）且未指定 [maxWidthPx]，或 URL 不受支持，则
     * [ResolvedImageUrl.appliedWidthBucket] 为 null，
     * 避免预取与显示路径因附带未生效的宽度桶而产生不同的缓存键。
     */
    fun resolveUrlWithMetadata(
        url: String,
        quality: Int,
        targetWidthPx: Int? = null,
        maxWidthPx: Int? = null,
    ): ResolvedImageUrl {
        // 签名和查询参数地址、动图与装饰素材保持服务端原有语义。
        if (!supportsCdnTransforms(url) || "/bfs/emote/" in url || "/bfs/garb/" in url) {
            return ResolvedImageUrl(url)
        }
        val original = stripCdnTransform(url)
        if (!rasterExtension.containsMatchIn(original)) return ResolvedImageUrl(url)
        if (original.substringAfterLast('/').contains('@')) return ResolvedImageUrl(url)
        val safeQuality = quality.coerceIn(1, 100)
        val suffix = if (original == url) "" else url.substring(original.length + 1)
        // 命名预设由 CDN 定义，不在客户端拼接未知指令。
        if ('!' in suffix) return ResolvedImageUrl(url)
        val transform = suffix.substringBeforeLast('.', suffix)
            .replace(qualityParameter, "").trim('_')
        val capWidthBucket = maxWidthPx?.let(::resolveCdnWidthBucket)
        val cappedTransform = if (capWidthBucket != null && widthParameter.containsMatchIn(transform)) {
            widthParameter.replace(transform) { match ->
                val prefix = if (match.value.startsWith('_')) "_" else ""
                "${prefix}${capWidthBucket}w"
            }.trim('_')
        } else {
            transform
        }
        val widthBucket = capWidthBucket ?: targetWidthPx
            ?.takeUnless { widthParameter.containsMatchIn(cappedTransform) }
            ?.let(::resolveCdnWidthBucket)
        val sizedTransform = when {
            widthBucket == null -> cappedTransform
            widthParameter.containsMatchIn(cappedTransform) -> cappedTransform
            cappedTransform.isEmpty() -> "${widthBucket}w"
            else -> "${cappedTransform}_${widthBucket}w"
        }
        val parameters = if (sizedTransform.isEmpty()) "${safeQuality}q" else "${sizedTransform}_${safeQuality}q"
        return ResolvedImageUrl(
            url = "$original@$parameters.webp",
            appliedWidthBucket = widthBucket,
        )
    }
}
