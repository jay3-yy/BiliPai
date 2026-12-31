package com.android.purebilibili.core.plugin.bpx

import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import java.io.ByteArrayOutputStream
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Base64
import java.util.zip.Inflater

internal const val MAX_BPX_SOURCE_BYTES = 192 * 1024

/**
 * 静态无执行 `.bpx` 清单解析与安全校验：
 * 安装预览阶段绝不执行任何用户脚本代码，通过静态提取 manifest 对象与规则校验完成审计。
 */
object BpxOfflineCodec {
    private val json = Json { ignoreUnknownKeys = true }
    private val allowedSlots = setOf(
        "feed.pipe",
        "detail.companion",
        "player.track",
        "player.control",
        "home.lens",
        "channel.feed",
        "search.source",
        "media.detail",
        "media.resolve",
        "community.craft",
        "comment.composer",
        "theme.skin",
        "action.menu",
    )
    private val localDomains = setOf("local", "lan", "internal", "home.arpa")
    private val idRegex = Regex("^[a-z0-9]+(\\.[a-z0-9_]+){1,4}$")

    fun isOfflinePreviewUri(raw: String): Boolean {
        val normalized = raw.trim().lowercase()
        return normalized.startsWith("bilipai://ext/preview")
    }

    /**
     * 解析用户直接粘贴的扩展内容：
     * - 支持 `bilipai://ext/preview?payload=...` 离线预览链接；
     * - 支持完整 `.bpx.js` / `.bpx.json` 源码（自动剥离 AI 聊天中常见的 Markdown 代码围栏）。
     */
    fun parseBpxPasteInput(rawInput: String): Result<BpxPreviewPackage> {
        val trimmed = stripOptionalCodeFence(rawInput.trim())
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException(localizedString(R.string.w17_bpx_empty_src, "扩展源码为空")))
        }
        return if (isOfflinePreviewUri(trimmed)) {
            decodeOfflinePreviewUri(trimmed)
        } else {
            parseBpxSource(
                rawSource = trimmed,
                sourceOrigin = "clipboard_paste",
                trustStatus = BpxTrustStatus.LOCAL_UNVERIFIED,
            )
        }
    }

    private fun stripOptionalCodeFence(text: String): String {
        if (!text.startsWith("```")) return text
        val firstNewline = text.indexOf('\n')
        if (firstNewline == -1) return text
        val body = text.substring(firstNewline + 1)
        val closingIdx = body.lastIndexOf("```")
        return if (closingIdx >= 0) body.substring(0, closingIdx).trim() else body.trim()
    }

    fun decodeOfflinePreviewUri(rawUri: String): Result<BpxPreviewPackage> = runCatching {
        val uri = URI(rawUri.trim())
        require(uri.scheme.equals("bilipai", ignoreCase = true) && uri.host.equals("ext", ignoreCase = true)) {
            "不是有效的 bilipai://ext/preview 链接"
        }
        val query = uri.rawQuery
            ?.split("&")
            ?.mapNotNull { part ->
                if (part.isBlank()) return@mapNotNull null
                val kv = part.split("=", limit = 2)
                URLDecoder.decode(kv[0], StandardCharsets.UTF_8.name()) to
                    URLDecoder.decode(kv.getOrElse(1) { "" }, StandardCharsets.UTF_8.name())
            }
            ?.toMap()
            .orEmpty()

        val payload = query["payload"]?.trim().orEmpty()
        require(payload.isNotEmpty()) { localizedString(R.string.w17_bpx_qr_no_payload, "离线扩展二维码缺少 payload 数据") }
        val codec = query["c"]?.lowercase() ?: "deflate"
        require(payload.length <= MAX_BPX_SOURCE_BYTES * 2) { "扩展链接过长" }
        val rawBytes = Base64.getUrlDecoder().decode(payload)
        val sourceBytes = when (codec) {
            "deflate" -> inflateRawBounded(rawBytes, MAX_BPX_SOURCE_BYTES)
            "raw" -> {
                require(rawBytes.size <= MAX_BPX_SOURCE_BYTES) { localizedString(R.string.w17_bpx_src_too_large, "扩展源码超过大小限制") }
                rawBytes
            }
            else -> throw IllegalArgumentException(localizedString(R.string.w17_bpx_bad_codec_fmt, "不支持的离线编码方式: $codec", codec))
        }
        parseBpxSource(
            rawSource = sourceBytes.toString(StandardCharsets.UTF_8),
            sourceOrigin = "offline_code",
            trustStatus = BpxTrustStatus.LOCAL_UNVERIFIED,
        ).getOrThrow()
    }

    fun parseBpxSource(
        rawSource: String,
        sourceOrigin: String = "local",
        trustStatus: BpxTrustStatus = BpxTrustStatus.LOCAL_UNVERIFIED,
        changelog: String? = null,
        sourceFileName: String? = null,
    ): Result<BpxPreviewPackage> = runCatching {
        val trimmed = rawSource.trim()
        require(trimmed.isNotEmpty()) { localizedString(R.string.w17_bpx_empty_src, "扩展源码为空") }
        require(trimmed.toByteArray(StandardCharsets.UTF_8).size <= MAX_BPX_SOURCE_BYTES) {
            localizedString(R.string.w17_bpx_128k_limit, "单文件 .bpx 源码超过体积上限")
        }

        val isJson = trimmed.startsWith("{")
        val format = if (isJson) "json" else "js"
        val manifestJson = if (isJson) trimmed else extractManifestJsonFromJs(trimmed)
        val fields = json.parseToJsonElement(manifestJson).jsonObject
        for (key in listOf("bpxVersion", "minAppVersionCode")) {
            fields[key]?.let { value ->
                require(value is JsonPrimitive && !value.isString && value.intOrNull != null) {
                    "$key 必须是整数"
                }
            }
        }
        val manifest = json.decodeFromJsonElement(BpxManifest.serializer(), fields)
        validateManifest(manifest, trimmed, format)
        BpxPreviewPackage(
            manifest = manifest,
            format = format,
            rawSource = trimmed,
            sha256 = sha256Hex(trimmed.toByteArray(StandardCharsets.UTF_8)),
            sourceOrigin = sourceOrigin,
            trustStatus = trustStatus,
            changelog = changelog,
            sourceFileName = sourceFileName,
        )
    }

    private fun validateManifest(manifest: BpxManifest, source: String, format: String) {
        BpxCompatibility.requireSupported(manifest)
        require(BpxCompatibility.validRelease(manifest.version)) { "扩展版本号无效，请使用 1.0.0 等语义化版本" }
        require(manifest.permissions.videoContext.all { it in BpxCompatibility.contextScopes }) {
            "不支持的 videoContext 权限，请检查扩展或更新 BiliPai"
        }
        require(idRegex.matches(manifest.id) && manifest.id.length <= 64) {
            localizedString(R.string.w17_bpx_bad_id_fmt, "扩展 ID 格式无效: ${manifest.id}", manifest.id)
        }
        require(manifest.name.isNotBlank()) { localizedString(R.string.w17_bpx_empty_name, "扩展名称不能为空") }
        require(manifest.author.name.isNotBlank()) { localizedString(R.string.w17_bpx_no_author, "缺少创作者署名 author.name") }
        require(manifest.mounts.isNotEmpty()) { localizedString(R.string.w17_bpx_no_mounts, "扩展未声明任何宿主挂载插槽 (mounts)") }
        require(manifest.mounts.distinctBy { it.slot to it.id }.size == manifest.mounts.size) { "挂载 ID 重复" }
        manifest.mounts.forEach { mount ->
            require(mount.slot != "home.lens" || mount.mode == null || mount.mode == "rerank") { "home.lens 仅支持候选重排" }
            if (mount.slot == "feed.pipe") {
                require(manifest.rules.all { rule ->
                    rule.toCondition() != null && when (rule.action) {
                        "badge" -> !rule.text.isNullOrBlank()
                        "rewriteTitle" -> !rule.pattern.isNullOrBlank()
                        "hide", "fold" -> true
                        else -> false
                    }
                }) { "请检查信息流规则的条件和动作" }
            }
            if (mount.slot == "theme.skin") {
                val skin = requireNotNull(manifest.skin) { "theme.skin 需要声明 skin" }
                require(manifest.licenseNote.orEmpty().trim().length >= 4) { "请补充主题授权说明 licenseNote" }
                skin.tokens.liquidGlass?.tintOpacity?.let { require(it in 0.08f..0.45f) { "透明度需在 0.08..0.45 之间" } }
            }
            if (mount.slot == "action.menu") {
                val target = requireNotNull(BpxActionTarget.resolve(mount.target)) { "未知的快捷动作位置" }
                require(target == BpxActionTarget.DETAIL || manifest.bpxVersion == 2) { "此动作位置需要 BPX v2" }
            }
            if (format == "json") require(
                mount.slot == "feed.pipe" || mount.slot == "theme.skin" || mount.slot == "comment.composer"
            ) {
                "此插槽需要脚本处理函数"
            }
            require(mount.slot in allowedSlots) { localizedString(R.string.w17_bpx_unknown_mount_fmt, "未知挂载插槽: ${mount.slot}", mount.slot) }
        }
        val events = manifest.permissions.events
        if (events.isNotEmpty()) {
            require(format == "js" && manifest.bpxVersion == 2) { "仅 BPX v2 脚本可订阅事件" }
            val supportedEvents = bpxEventNames + bpxPlayerEventNames
            require(events.distinct().size == events.size && events.all { it in supportedEvents }) { "事件名重复或不支持" }
        }
        val v2OnlySlots = setOf("channel.feed", "search.source", "media.detail", "media.resolve", "player.control")
        val externalPlaybackSlots = setOf("media.detail", "media.resolve")
        manifest.mounts.forEach { mount ->
            if (mount.slot in v2OnlySlots) {
                require(format == "js" && manifest.bpxVersion == 2) { "${mount.slot} 仅支持 BPX v2 脚本扩展" }
            }
            if (mount.slot in externalPlaybackSlots) {
                require(manifest.permissions.externalPlayback) {
                    "声明 ${mount.slot} 插槽必须同时启用 permissions.externalPlayback"
                }
            }
        }
        if (manifest.permissions.externalPlayback) {
            require(format == "js" && manifest.bpxVersion == 2) {
                "permissions.externalPlayback 仅支持 BPX v2 脚本扩展"
            }
        }
        if (manifest.permissions.userDomains) {
            require(format == "js" && manifest.bpxVersion == 2) { "permissions.userDomains 仅支持 BPX v2 脚本扩展" }
            require(manifest.settings.any { it.type == "url" }) {
                "声明 permissions.userDomains 时至少需要配置一个 type 为 \"url\" 的设置项"
            }
        }
        val managedAiTasks = manifest.permissions.managedAi
        if (managedAiTasks.isNotEmpty()) {
            require(format == "js" && manifest.bpxVersion == 2) { "permissions.managedAi 仅支持 BPX v2 脚本扩展" }
            val supportedTasks = BpxManagedAiTaskKind.entries.map { it.wireName }.toSet()
            require(managedAiTasks.distinct().size == managedAiTasks.size && managedAiTasks.all { it in supportedTasks }) {
                "permissions.managedAi 包含重复或不支持的托管任务（当前支持: ${supportedTasks.joinToString()}）"
            }
        }
        require(manifest.permissions.networkDomains.size <= 64)
        require(manifest.mounts.all { it.entry.orEmpty().length <= 128 && it.slot.length <= 64 })
        manifest.permissions.networkDomains.forEach { domain ->
            val normalized = domain.lowercase().trim().trimEnd('.')
            val base = normalized.removePrefix("*.")
            require(
                !base.all { it.isDigit() || it == '.' } &&
                    base !in localDomains && !BpxNetworkGuard.isBlockedHostName(base)
            ) {
                "联网白名单禁止声明内网或本地主机: $domain"
            }
            require(BpxNetworkGuard.isValidNetworkDomainPattern(normalized)) {
                localizedString(
                    R.string.w17_bpx_exact_domain_fmt,
                    "联网白名单必须为精确公网域名或受控子域通配（如 *.example.com）: $domain",
                    domain,
                )
            }
        }
        val seenKeys = HashSet<String>()
        manifest.settings.forEach { field ->
            require(field.type != "secret" || field.default == null) { "密钥不能设置默认值" }
            require(field.type != "url" || field.default == null) { "自定义端点（url）不能设置默认值" }
            require(field.type != "url" || manifest.bpxVersion == 2) { "自定义端点设置项（url）需要 BPX v2" }
            require(field.type in BpxSettingsPolicy.supportedFieldTypes) {
                "不支持的设置控件类型: ${field.type}"
            }
            if (BpxSettingsPolicy.isEditableField(field)) {
                require(field.key.isNotBlank()) { "设置项（${field.title.ifBlank { field.type }}）缺少 key" }
                require(seenKeys.add(field.key)) { "存在重复的设置项 key: ${field.key}" }
            }
            if (field.type == "slider") {
                val min = field.min ?: 0.0
                val max = field.max ?: 100.0
                require(max > min) { "滑块设置项 ${field.key} 的 max 必须大于 min" }
            }
            if (field.type == "segment" || field.type == "select") {
                require(field.options.isNotEmpty()) { "选项设置项 ${field.key} 缺少 options" }
            }
        }
        BpxComposerPolicy.validate(manifest, format)
        if (format == "js") {
            val codeWithoutLiterals = stripCommentsAndStrings(source)
            require(!Regex("""\b(eval|XMLHttpRequest|localStorage|WebSocket|BiliPai\.ws)\b|\bfetch\s*\(|\b(window|document)\.""").containsMatchIn(codeWithoutLiterals)) {
                localizedString(R.string.w17_bpx_disallowed_global, "脚本包含沙盒禁用的全局接口")
            }
        }
    }

    private fun inflateRawBounded(compressed: ByteArray, maxBytes: Int): ByteArray {
        val inflater = Inflater(true)
        return try {
            inflater.setInput(compressed)
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            var total = 0
            while (!inflater.finished()) {
                val count = inflater.inflate(buffer)
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                }
                total += count
                if (total > maxBytes) {
                    throw IllegalArgumentException(localizedString(R.string.w17_bpx_size_exceeded, "解压后的扩展内容超过安全体积上限"))
                }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        } finally {
            inflater.end()
        }
    }

    private fun stripCommentsAndStrings(source: String): String {
        val out = StringBuilder(source.length)
        var i = 0
        val n = source.length
        while (i < n) {
            val ch = source[i]
            val next = if (i + 1 < n) source[i + 1] else '\u0000'
            when {
                ch == '/' && next == '/' -> {
                    i += 2
                    while (i < n && source[i] != '\n') i++
                    out.append('\n')
                }
                ch == '/' && next == '*' -> {
                    i += 2
                    while (i + 1 < n && !(source[i] == '*' && source[i + 1] == '/')) {
                        if (source[i] == '\n') out.append('\n')
                        i++
                    }
                    i += 2
                    out.append(' ')
                }
                ch == '"' || ch == '\'' || ch == '`' -> {
                    val quote = ch
                    i++
                    while (i < n) {
                        val c = source[i]
                        if (c == '\\') {
                            i += 2
                            continue
                        }
                        if (c == quote) {
                            i++
                            break
                        }
                        if (c == '\n') out.append('\n')
                        i++
                    }
                    out.append(' ')
                }
                else -> {
                    out.append(ch)
                    i++
                }
            }
        }
        return out.toString()
    }

    private fun extractManifestJsonFromJs(source: String): String {
        val match = Regex("manifest\\s*:\\s*\\{").find(source)
            ?: Regex("export\\s+const\\s+manifest\\s*=\\s*\\{").find(source)
            ?: throw IllegalArgumentException(localizedString(R.string.w17_bpx_no_manifest, "未找到 globalThis.BPX = { manifest: { ... } } 声明"))
        val braceStart = source.indexOf('{', match.range.first)
        val rawObj = extractBalancedBlock(source, braceStart)
            ?: throw IllegalArgumentException(localizedString(R.string.w17_bpx_unclosed_manifest, "manifest 对象花括号未闭合"))
        return jsObjectLiteralToJson(rawObj)
    }

    private fun extractBalancedBlock(source: String, startIdx: Int): String? {
        var depth = 0
        var inStr: Char? = null
        var escaped = false
        for (i in startIdx until source.length) {
            val ch = source[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (ch == '\\') {
                escaped = true
                continue
            }
            if (inStr != null) {
                if (ch == inStr) inStr = null
                continue
            }
            if (ch == '"' || ch == '\'' || ch == '`') {
                inStr = ch
                continue
            }
            if (ch == '{') depth++
            else if (ch == '}') {
                depth--
                if (depth == 0) return source.substring(startIdx, i + 1)
            }
        }
        return null
    }

    private fun jsObjectLiteralToJson(rawObj: String): String {
        val out = StringBuilder(rawObj.length + 32)
        var i = 0
        val n = rawObj.length
        while (i < n) {
            val ch = rawObj[i]
            val next = if (i + 1 < n) rawObj[i + 1] else '\u0000'
            if (ch == '/' && next == '/') {
                while (i < n && rawObj[i] != '\n') i++
                continue
            }
            if (ch == '/' && next == '*') {
                i += 2
                while (i < n && !(rawObj[i] == '*' && i + 1 < n && rawObj[i + 1] == '/')) i++
                i += 2
                continue
            }
            if (ch == '"' || ch == '\'') {
                val quote = ch
                out.append('"')
                i++
                while (i < n && rawObj[i] != quote) {
                    if (rawObj[i] == '\\' && i + 1 < n) {
                        val esc = rawObj[i + 1]
                        if (esc == '\'') out.append('\'') else out.append('\\').append(esc)
                        i += 2
                        continue
                    }
                    if (rawObj[i] == '"') out.append("\\\"") else out.append(rawObj[i])
                    i++
                }
                out.append('"')
                i++
                continue
            }
            if (ch == ',') {
                var j = i + 1
                while (j < n && rawObj[j].isWhitespace()) j++
                if (j < n && (rawObj[j] == '}' || rawObj[j] == ']')) {
                    i++
                    continue
                }
                out.append(',')
                i++
                continue
            }
            if (ch.isLetter() || ch == '_' || ch == '$') {
                var j = i + 1
                while (j < n && (rawObj[j].isLetterOrDigit() || rawObj[j] == '_' || rawObj[j] == '$')) j++
                val ident = rawObj.substring(i, j)
                var k = j
                while (k < n && rawObj[k].isWhitespace()) k++
                if (k < n && rawObj[k] == ':') {
                    out.append('"').append(ident).append("\":")
                    i = k + 1
                    continue
                }
                out.append(ident)
                i = j
                continue
            }
            out.append(ch)
            i++
        }
        return out.toString()
    }

    internal fun sha256Hex(bytes: ByteArray): String {
        return MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }
    }
}
