package com.android.purebilibili.core.plugin.bpx

import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** An unsigned package can identify the same bytes, but cannot authenticate a new release. */
internal fun BpxPreviewPackage.samePublisher(old: InstalledBpxRecord): Boolean =
    manifest.id == old.manifest.id && sourceOrigin == old.sourceOrigin &&
        signerFingerprint == old.signerFingerprint && (sha256 == old.sha256 || signerFingerprint != null)

internal fun BpxPreviewPackage.canInherit(old: InstalledBpxRecord): Boolean =
    samePublisher(old) && old.manifest.permissions == manifest.permissions &&
        old.manifest.mounts.map { it.slot to it.target }.containsAll(manifest.mounts.map { it.slot to it.target })

internal fun BpxPreviewPackage.inheritedSettings(old: InstalledBpxRecord?): Map<String, String> {
    if (old == null || !canInherit(old)) return emptyMap()
    val previousTypes = old.manifest.settings.associate { it.key to it.type }
    val keys = manifest.settings.filter { previousTypes[it.key] == it.type }.map { it.key }.toSet()
    return old.settingValues.filterKeys { it in keys }
}

internal fun BpxPermissions.filterContext(input: JsonObject): JsonObject =
    JsonObject(input.filterKeys { key ->
        when (key) {
            "target", "callback", "keyLabel", "channelId", "page", "pageSize", "cursor", "filter", "query",
            "event", "rate", "isPlaying" -> true
            "detailId", "mediaId", "episodeId", "mediaKind", "isLive", "preferredQuality", "meta", "itemTitle" ->
                externalPlayback
            "draft", "selection" -> draftRead
            "replyTo" -> draftRead || "comments" in videoContext
            "comments", "comment" -> "comments" in videoContext
            "positionMs" -> "playbackPosition" in videoContext
            "subtitles" -> "subtitles" in videoContext
            "candidates" -> "candidates" in videoContext
            "consumedBvids" -> "historySummary" in videoContext
            "bvid", "aid", "cid", "title", "desc", "durationSec", "ownerMid", "ownerName", "url" ->
                "metadata" in videoContext
            else -> false
        }
    })

internal fun BpxPermissions.checkAction(result: BpxActionMenuResult) {
    require(result.copyText.isNullOrBlank() || clipboardWrite) { "扩展未获准写入剪贴板" }
    result.openUri?.takeIf { it.isNotBlank() }?.let { raw ->
        val url = raw.toHttpUrlOrNull()
        require(openExternalLink && url != null && url.isHttps && url.username.isEmpty() &&
            url.password.isEmpty() && !BpxNetworkGuard.isBlockedHostName(url.host)
        ) { "仅允许已授权的外部 HTTPS 链接" }
    }
}

internal fun InstalledBpxRecord.forExport(): InstalledBpxRecord = copy(
    settingValues = BpxSettingsPolicy.stripSensitiveForExport(manifest.settings, settingValues),
    sealedSecrets = null, storageNamespace = "", activationId = "", signerFingerprint = null,
    sourceOrigin = "backup", trustStatus = BpxTrustStatus.LOCAL_UNVERIFIED,
    lastError = null, lastErrorAtMs = null,
)

private val BPX_BVID_REGEX = Regex("^BV[0-9A-Za-z]{10}$")
private val BPX_FORM_FIELD_TYPES = setOf("text", "textarea", "switch", "select")
private val BPX_SHEET_NAV_MODES = setOf("replace", "push", "pop")

private fun validateCallbackPair(action: String?, payload: String?) {
    action?.let { require(it.length <= 64) { "回调动作名称过长" } }
    payload?.let { require(it.toByteArray(Charsets.UTF_8).size <= 4 * 1024) { "回调参数超过 4 KiB 限制" } }
}

private fun validateImageUrl(raw: String, allowedDomains: Set<String>) {
    BpxNetworkGuard.validateUrl(raw, allowedDomains)
}

internal fun resolveEffectiveAllowedDomains(
    manifest: BpxManifest,
    settingValues: Map<String, String>,
): Set<String> {
    val staticDomains = manifest.permissions.networkDomains
        .asSequence()
        .map { it.lowercase().trim().trimEnd('.') }
        .filter { it.isNotEmpty() }
        .toMutableSet()
    if (manifest.permissions.userDomains) {
        staticDomains.addAll(
            BpxSettingsPolicy.extractAuthorizedUserDomains(manifest.settings, settingValues)
        )
    }
    return staticDomains
}

internal fun BpxPermissions.checkSheet(
    sheet: BpxSheetDocument,
    allowedDomainsOverride: Set<String>? = null,
) {
    sheet.navigation?.takeIf { it.isNotBlank() }?.let { nav ->
        require(nav in BPX_SHEET_NAV_MODES) { "不支持的页面导航模式: $nav" }
    }
    val allowedDomains = allowedDomainsOverride
        ?: networkDomains.map { it.lowercase().trim().trimEnd('.') }.toSet()
    for (block in sheet.blocks) {
        for (button in block.buttons) {
            checkAction(BpxActionMenuResult(copyText = button.copyText, openUri = button.openUri))
            validateCallbackPair(button.callbackAction, button.callbackPayload)
            button.navigate?.takeIf { it.isNotBlank() }?.let { require(it in BPX_SHEET_NAV_MODES) { "不支持的按钮导航模式: $it" } }
        }
        if (block.type == "form") {
            require(block.formFields.size in 1..16) { "表单字段数量需在 1..16 之间" }
            val keys = HashSet<String>()
            for (field in block.formFields) {
                require(field.key.isNotBlank() && keys.add(field.key)) { "表单字段 key 不能为空且不能重复" }
                require(field.type in BPX_FORM_FIELD_TYPES) { "不支持的表单字段类型: ${field.type}" }
                if (field.type == "select") require(field.options.isNotEmpty()) { "下拉表单字段 ${field.key} 缺少 options" }
            }
            validateCallbackPair(block.callbackAction, null)
        }
        for (item in block.listItems) {
            checkAction(BpxActionMenuResult(copyText = item.copyText, openUri = item.openUri))
            validateCallbackPair(item.callbackAction, item.callbackPayload)
            item.navigate?.takeIf { it.isNotBlank() }?.let { require(it in BPX_SHEET_NAV_MODES) { "不支持的列表导航模式: $it" } }
        }
        for (card in block.cards) {
            card.imageUrl?.takeIf { it.isNotBlank() }?.let { validateImageUrl(it, allowedDomains) }
            checkAction(BpxActionMenuResult(copyText = card.copyText, openUri = card.openUri))
            validateCallbackPair(card.callbackAction, card.callbackPayload)
            card.navigate?.takeIf { it.isNotBlank() }?.let { require(it in BPX_SHEET_NAV_MODES) { "不支持的卡片导航模式: $it" } }
        }
        if (block.type == "managedAi") {
            val task = block.managedAiTask?.trim().orEmpty()
            val supported = BpxManagedAiTaskKind.entries.any { it.wireName == task }
            require(supported) { "不支持的托管 AI 任务: $task" }
            require(task in managedAi) { "扩展未声明 permissions.managedAi 权限: $task" }
            val start = block.windowStartSec ?: throw IllegalArgumentException("托管 AI 摘要缺少 windowStartSec")
            val end = block.windowEndSec ?: throw IllegalArgumentException("托管 AI 摘要缺少 windowEndSec")
            require(start.isFinite() && end.isFinite() && start >= 0.0 && end > start && (end - start) <= 3600.0) {
                "托管 AI 摘要时间窗口无效（需满足 0 ≤ start < end 且跨度 ≤ 3600 秒）"
            }
        }
    }
}

private fun validateExternalMediaCover(raw: String, externalPlayback: Boolean, allowedDomains: Set<String>) {
    if (externalPlayback) {
        BpxNetworkGuard.validateMediaUrl(raw)
    } else {
        validateImageUrl(raw, allowedDomains)
    }
}

internal fun BpxPermissions.checkMediaStreams(streams: List<BpxMediaStream>) {
    if (streams.isEmpty()) return
    require(externalPlayback) { "扩展未声明 permissions.externalPlayback，禁止返回外部播放流" }
    require(streams.size <= 32) { "单次返回播放线路不能超过 32 条" }
    for (stream in streams) {
        require(stream.url.isNotBlank()) { "播放流缺少 url" }
        BpxNetworkGuard.validateMediaUrl(stream.url)
        stream.audioUrl?.takeIf { it.isNotBlank() }?.let { BpxNetworkGuard.validateMediaUrl(it) }
        require(stream.headers.size <= 24) { "单条播放流自定义请求头过多" }
    }
}

internal fun BpxPermissions.checkFeedItems(
    items: List<BpxFeedItem>,
    allowedDomainsOverride: Set<String>? = null,
) {
    require(items.size <= 200) { "单次返回条目不能超过 200 条" }
    val allowedDomains = allowedDomainsOverride
        ?: networkDomains.map { it.lowercase().trim().trimEnd('.') }.toSet()
    for (item in items) {
        require(item.title.isNotBlank()) { "条目缺少 title" }
        item.coverUrl?.takeIf { it.isNotBlank() }?.let {
            validateExternalMediaCover(it, externalPlayback, allowedDomains)
        }
        item.openUri?.takeIf { it.isNotBlank() }?.let { checkAction(BpxActionMenuResult(openUri = it)) }
        item.bvid?.takeIf { it.isNotBlank() }?.let { require(BPX_BVID_REGEX.matches(it.trim())) { "无效的视频 BV 号: $it" } }
        if (item.playable || item.hasDirectStreams || !item.mediaId.isNullOrBlank() || !item.detailId.isNullOrBlank()) {
            require(externalPlayback) { "扩展未声明 permissions.externalPlayback，禁止声明外部媒体条目" }
        }
        if (item.streams.isNotEmpty()) {
            checkMediaStreams(item.streams)
        }
        require(item.meta.size <= 24) { "条目 meta 字段数量超过上限（24）" }
    }
}

internal fun BpxPermissions.checkMediaDetail(
    detail: BpxMediaDetailResult,
    allowedDomainsOverride: Set<String>? = null,
) {
    require(externalPlayback) { "扩展未声明 permissions.externalPlayback" }
    require(detail.title.isNotBlank()) { "媒体详情缺少 title" }
    val allowedDomains = allowedDomainsOverride
        ?: networkDomains.map { it.lowercase().trim().trimEnd('.') }.toSet()
    detail.coverUrl?.takeIf { it.isNotBlank() }?.let { validateExternalMediaCover(it, true, allowedDomains) }
    detail.backdropUrl?.takeIf { it.isNotBlank() }?.let { validateExternalMediaCover(it, true, allowedDomains) }
    detail.openUri?.takeIf { it.isNotBlank() }?.let { checkAction(BpxActionMenuResult(openUri = it)) }
    require(detail.groups.size <= 32) { "分季/分组数量不能超过 32" }
    for (group in detail.groups) {
        require(group.episodes.size <= 500) { "单个分组选集数不能超过 500" }
        for (ep in group.episodes) {
            require(ep.title.isNotBlank()) { "选集条目缺少 title" }
            ep.coverUrl?.takeIf { it.isNotBlank() }?.let { validateExternalMediaCover(it, true, allowedDomains) }
            if (ep.streams.isNotEmpty()) checkMediaStreams(ep.streams)
            require(ep.meta.size <= 24) { "选集 meta 字段数量超过上限（24）" }
        }
    }
    if (detail.related.isNotEmpty()) {
        checkFeedItems(detail.related, allowedDomains)
    }
}

internal fun BpxPermissions.checkMediaResolve(
    resolved: BpxMediaResolveResult,
    allowedDomainsOverride: Set<String>? = null,
) {
    require(externalPlayback) { "扩展未声明 permissions.externalPlayback" }
    require(resolved.streams.isNotEmpty()) { "未解析到可播放流（streams 不能为空）" }
    val allowedDomains = allowedDomainsOverride
        ?: networkDomains.map { it.lowercase().trim().trimEnd('.') }.toSet()
    resolved.coverUrl?.takeIf { it.isNotBlank() }?.let { validateExternalMediaCover(it, true, allowedDomains) }
    checkMediaStreams(resolved.streams)
    require(resolved.subtitles.size <= 32) { "外挂字幕轨数量不能超过 32" }
    for (track in resolved.subtitles) {
        require(track.label.isNotBlank()) { "字幕轨缺少 label" }
        track.url?.takeIf { it.isNotBlank() }?.let { BpxNetworkGuard.validateMediaUrl(it) }
    }
}

internal object BpxPlayerControlPolicy {
    const val MIN_RATE = 0.25f
    const val MAX_RATE = 3.0f
    const val MIN_ACTION_COOLDOWN_MS = 1_500L
    const val SEEK_DEDUPE_WINDOW_MS = 3_000L
    const val POSITION_EVENT_INTERVAL_MS = 5_000L
    val allowedActions = setOf("none", "seek", "setRate", "pause", "toast")

    fun sanitizeAndValidate(
        permissions: BpxPermissions,
        raw: BpxPlayerControlResult,
        durationSec: Long,
    ): BpxPlayerControlResult {
        val action = raw.action.trim().ifEmpty { "none" }
        require(action in allowedActions) { "不支持的播放器控制动作: $action" }
        if (action == "seek" || action == "setRate" || action == "pause") {
            require(permissions.playerControl) { "扩展未获准执行受控播放器操作（permissions.playerControl）" }
        }
        return when (action) {
            "seek" -> {
                val target = raw.seekSec ?: throw IllegalArgumentException("seek 动作缺少 seekSec")
                require(target.isFinite() && target >= 0.0) { "无效的跳转时间 seekSec" }
                val clamped = if (durationSec > 0L) target.coerceAtMost(durationSec.toDouble()) else target
                raw.copy(action = action, seekSec = clamped)
            }
            "setRate" -> {
                val rate = raw.playbackRate ?: throw IllegalArgumentException("setRate 动作缺少 playbackRate")
                require(rate.isFinite()) { "无效的倍速 playbackRate" }
                raw.copy(action = action, playbackRate = rate.coerceIn(MIN_RATE, MAX_RATE))
            }
            "toast" -> {
                require(!raw.toast.isNullOrBlank()) { "toast 动作缺少提示文案" }
                raw.copy(action = action, toast = raw.toast.take(120))
            }
            else -> raw.copy(action = action)
        }
    }

    fun shouldAllowAction(
        lastActionAtMs: Long,
        nowMs: Long,
        lastSeekSec: Double?,
        lastSeekAtMs: Long,
        result: BpxPlayerControlResult,
    ): Boolean {
        if (result.action == "none" || result.action == "toast") return true
        if (lastActionAtMs > 0L && nowMs - lastActionAtMs < MIN_ACTION_COOLDOWN_MS) return false
        if (result.action == "seek" && lastSeekSec != null && result.seekSec != null &&
            nowMs - lastSeekAtMs < SEEK_DEDUPE_WINDOW_MS &&
            kotlin.math.abs(result.seekSec - lastSeekSec) < 2.0
        ) {
            return false
        }
        return true
    }
}
