package com.android.purebilibili.core.plugin.bpx

import com.android.purebilibili.BuildConfig

/** Protocol, host build and extension release are independent version axes. */
internal object BpxCompatibility {
    const val CURRENT = 2
    const val REGISTRY = 1
    private const val V2_BUILD = 685
    private const val COMPOSER_BUILD = 686

    val contextScopes = setOf("metadata", "subtitles", "comments", "candidates", "historySummary", "playbackPosition")

    private fun buildError(required: Int, installed: Int): String? = when {
        required < 1 -> "最低应用版本码必须为正整数"
        required > installed -> "请先更新 BiliPai，扩展要求版本码至少为 $required，当前为 $installed"
        else -> null
    }

    fun reason(manifest: BpxManifest, installed: Int = BuildConfig.VERSION_CODE): String? {
        val protocol = manifest.bpxVersion
        if (protocol !in 1..CURRENT) return "不支持 BPX v$protocol，当前支持 v1 至 v$CURRENT，请检查扩展或更新 BiliPai"
        val floor = when {
            manifest.mounts.any { it.slot == "comment.composer" } -> COMPOSER_BUILD
            protocol == 2 -> V2_BUILD
            else -> 1
        }
        val required = manifest.minAppVersionCode
        return buildError(if (required < 1) required else maxOf(floor, required), installed)
    }

    fun requireSupported(manifest: BpxManifest) {
        reason(manifest)?.let { throw IllegalArgumentException(it) }
    }

    fun reason(entry: BpxRegistryExtensionEntry, installed: Int = BuildConfig.VERSION_CODE): String? =
        buildError(entry.minAppVersionCode, installed)
            ?: if ("comment.composer" in entry.slots) buildError(COMPOSER_BUILD, installed) else null

    // Numeric identifiers can exceed Int.MAX_VALUE. Build metadata has no precedence.
    private val versionPattern = Regex(
        """v?(\d+)\.(\d+)\.(\d+)(?:-([0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*))?(?:\+[0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*)?"""
    )

    fun validRelease(version: String): Boolean = !version.startsWith('v') && versionPattern.matches(version)

    private fun compareNumeric(a: String, b: String): Int {
        val left = a.trimStart('0')
        val right = b.trimStart('0')
        return if (left.length == right.length) left.compareTo(right) else left.length.compareTo(right.length)
    }

    fun isNewer(remote: String, installed: String?): Boolean {
        val a = versionPattern.matchEntire(remote.trim())?.groupValues ?: return false
        val b = versionPattern.matchEntire(installed?.trim() ?: return false)?.groupValues ?: return false
        for (index in 1..3) {
            val diff = compareNumeric(a[index], b[index])
            if (diff != 0) return diff > 0
        }
        if (a[4].isEmpty() || b[4].isEmpty()) return a[4].isEmpty() && b[4].isNotEmpty()
        val left = a[4].split('.')
        val right = b[4].split('.')
        for (index in 0 until minOf(left.size, right.size)) {
            val x = left[index]
            val y = right[index]
            val xn = x.all { it in '0'..'9' }
            val yn = y.all { it in '0'..'9' }
            if (xn != yn) return yn
            val diff = if (xn) compareNumeric(x, y) else x.compareTo(y)
            if (diff != 0) return diff > 0
        }
        return left.size > right.size
    }
}
