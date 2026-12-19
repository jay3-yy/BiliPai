package com.android.purebilibili.core.plugin.bpx

import com.android.purebilibili.core.util.FormatUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 评论输入扩展（`comment.composer`）纯决策与文本模板引擎。
 */
internal data class ResolvedBpxComposerTab(
    val stableKey: String,
    val extensionId: String,
    val extensionName: String,
    val priority: Int,
    val tab: BpxComposerTab,
    val allowedDomains: Set<String>,
)

internal data class BpxComposerTextEdit(
    val text: String,
    val selectionStart: Int,
    val selectionEnd: Int,
)

internal object BpxComposerPolicy {
    val allowedLayouts = setOf("keyboard", "kaomoji", "stickers")
    val allowedActions = setOf("insert", "backspace", "newline", "clear_selection", "undo", "script")
    val allowedStyles = setOf("normal", "accent", "muted")

    private val entryRegex = Regex("^[A-Za-z_$][A-Za-z0-9_$]{0,63}$")
    private const val MAX_TABS = 8
    private const val MAX_KEYS_PER_TAB = 160
    private const val MAX_KEY_LABEL_LENGTH = 48
    private const val MAX_KEY_INSERT_LENGTH = 500
    private const val MAX_VARIANTS_PER_KEY = 12
    private const val MAX_VARIANT_LENGTH = 200
    const val MAX_COMMENT_LENGTH = 1000
    const val MAX_UNDO_STEPS = 16

    fun validate(manifest: BpxManifest, format: String = "json") {
        val usesComposer = manifest.mounts.any { it.slot == "comment.composer" }
        val spec = manifest.composer
        if (!usesComposer && spec == null) return
        requireNotNull(spec) { "comment.composer 扩展必须声明 composer.tabs" }
        require(spec.tabs.isNotEmpty()) { "composer.tabs 不能为空" }
        require(spec.tabs.size <= MAX_TABS) { "composer.tabs 最多支持 $MAX_TABS 个标签页" }

        val allowedDomains = manifest.permissions.networkDomains
            .map { it.lowercase().trim().trimEnd('.') }
            .toSet()
        val settingsByKey = manifest.settings.associateBy { it.key }
        val seenTabIds = HashSet<String>()
        spec.tabs.forEach { tab ->
            require(tab.id.isNotBlank() && tab.id.length <= 64) { "composer tab id 不能为空或超过 64 字符" }
            require(seenTabIds.add(tab.id)) { "composer tab id 重复: ${tab.id}" }
            require(tab.title.isNotBlank() && tab.title.length <= 24) { "composer tab title 不能为空或超过 24 字符" }
            require(tab.layout in allowedLayouts) { "不支持的 composer tab layout: ${tab.layout}" }
            require(tab.columns in 2..8) { "composer tab columns 必须在 2..8 之间: ${tab.id}" }

            val boundSettingsKey = tab.settingsKey?.trim()?.takeIf { it.isNotEmpty() }
            if (boundSettingsKey != null) {
                val setting = settingsByKey[boundSettingsKey]
                require(setting != null && setting.type == "stringList") {
                    "composer tab ${tab.id} 的 settingsKey ($boundSettingsKey) 必须引用 stringList 设置项"
                }
                require(tab.layout != "stickers") {
                    "stickers 面板暂不支持通过 settingsKey 动态展开纯文本项"
                }
            }

            if (boundSettingsKey == null) {
                require(tab.keys.isNotEmpty()) { "composer tab ${tab.id} 的 keys 不能为空" }
            }
            require(tab.keys.size <= MAX_KEYS_PER_TAB) {
                "composer tab ${tab.id} 的 keys 数量不能超过 $MAX_KEYS_PER_TAB"
            }

            tab.keys.forEach { key ->
                require(key.label.isNotBlank() && key.label.length <= MAX_KEY_LABEL_LENGTH) {
                    "按键 label 不能为空或超过 $MAX_KEY_LABEL_LENGTH 字符"
                }
                require(key.action in allowedActions) { "不支持的按键动作: ${key.action}" }
                if (key.action == "script") {
                    require(format == "js" && manifest.bpxVersion == 2) {
                        "script 按键仅支持 BPX v2 脚本扩展 (.bpx.js)"
                    }
                    val handlerName = key.entry?.trim()
                        ?: manifest.mounts.firstOrNull { it.slot == "comment.composer" }?.entry?.trim()
                        .orEmpty()
                    require(entryRegex.matches(handlerName)) {
                        "按键 ${key.label} 的 script 处理函数名无效: $handlerName"
                    }
                }
                require(key.style in allowedStyles) { "不支持的按键样式: ${key.style}" }
                require(key.span in 1..tab.columns) {
                    "按键 ${key.label} 的 span 必须在 1..${tab.columns} 之间"
                }
                require(key.insert.length <= MAX_KEY_INSERT_LENGTH) {
                    "按键 ${key.label} 的 insert 超过 $MAX_KEY_INSERT_LENGTH 字符"
                }
                require(key.variants.size <= MAX_VARIANTS_PER_KEY) {
                    "按键 ${key.label} 的 variants 最多支持 $MAX_VARIANTS_PER_KEY 项"
                }
                key.variants.forEach { variant ->
                    require(variant.isNotEmpty() && variant.length <= MAX_VARIANT_LENGTH) {
                        "按键 ${key.label} 的变体项不能为空或超过 $MAX_VARIANT_LENGTH 字符"
                    }
                }
                if (tab.layout == "stickers") {
                    val img = key.imageUrl?.trim().orEmpty()
                    require(img.isNotEmpty()) { "stickers 面板按键 ${key.label} 必须提供 imageUrl" }
                    if (BpxLocalStickerPackImporter.isLocalStickerUri(img)) {
                        require(BpxLocalStickerPackImporter.validateLocalStickerUri(img)) {
                            "无效的本地表情路径: $img"
                        }
                    } else {
                        BpxNetworkGuard.validateUrl(img, allowedDomains)
                    }
                } else if (!key.imageUrl.isNullOrBlank()) {
                    val img = key.imageUrl.trim()
                    if (BpxLocalStickerPackImporter.isLocalStickerUri(img)) {
                        require(BpxLocalStickerPackImporter.validateLocalStickerUri(img)) {
                            "无效的本地表情路径: $img"
                        }
                    } else {
                        BpxNetworkGuard.validateUrl(img, allowedDomains)
                    }
                }
            }
        }
    }

    /** 按换行拆分用户自定义常用语（保留中文逗号等标点），去空与去重。 */
    internal fun parsePhraseLines(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()
    }

    fun resolveEnabledTabs(extensions: List<InstalledBpxRecord>): List<ResolvedBpxComposerTab> {
        return extensions
            .filter { it.enabled && it.manifest.composer != null }
            .flatMap { record ->
                val composer = record.manifest.composer ?: return@flatMap emptyList()
                val mountPriority = record.manifest.mounts
                    .filter { it.slot == "comment.composer" }
                    .maxOfOrNull { it.priority }
                    ?: return@flatMap emptyList()
                val allowedDomains = record.manifest.permissions.networkDomains
                    .map { it.lowercase().trim().trimEnd('.') }
                    .toSet()
                val effectiveSettings = BpxSettingsPolicy.resolveEffectiveValues(
                    record.manifest.settings,
                    record.settingValues,
                )
                composer.tabs.map { tab ->
                    val boundKey = tab.settingsKey?.trim()?.takeIf { it.isNotEmpty() }
                    val resolvedTab = if (boundKey != null && tab.layout != "stickers") {
                        val dynamicKeys = parsePhraseLines(effectiveSettings[boundKey]).map { phrase ->
                            BpxComposerKey(
                                label = phrase.take(MAX_KEY_LABEL_LENGTH),
                                insert = phrase.take(MAX_KEY_INSERT_LENGTH),
                                hint = phrase.takeIf { it.length > MAX_KEY_LABEL_LENGTH },
                            )
                        }
                        tab.copy(keys = (dynamicKeys + tab.keys).take(MAX_KEYS_PER_TAB))
                    } else {
                        tab
                    }
                    ResolvedBpxComposerTab(
                        stableKey = "bpx:${record.manifest.id}:${tab.id}",
                        extensionId = record.manifest.id,
                        extensionName = record.manifest.name,
                        priority = mountPriority,
                        tab = resolvedTab,
                        allowedDomains = allowedDomains,
                    )
                }
            }
            .sortedWith(
                compareByDescending<ResolvedBpxComposerTab> { it.priority }
                    .thenBy { it.extensionId }
                    .thenBy { it.tab.id },
            )
    }

    private fun currentDateString(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())

    fun applyKeyAction(
        currentText: String,
        selectionStart: Int,
        selectionEnd: Int,
        key: BpxComposerKey,
        positionMs: Long,
        replyToName: String? = null,
        dateString: String? = null,
        videoContext: BpxComposerVideoContext? = null,
        maxLength: Int = MAX_COMMENT_LENGTH,
    ): BpxComposerTextEdit? {
        val safeLen = currentText.length
        val start = selectionStart.coerceIn(0, safeLen)
        val end = selectionEnd.coerceIn(0, safeLen)
        val selStart = minOf(start, end)
        val selEnd = maxOf(start, end)
        val selected = currentText.substring(selStart, selEnd)

        return when (key.action) {
            "backspace" -> {
                if (selStart != selEnd) {
                    BpxComposerTextEdit(currentText.removeRange(selStart, selEnd), selStart, selStart)
                } else if (selStart == 0) {
                    null
                } else {
                    val prevIdx = Character.offsetByCodePoints(currentText, selStart, -1)
                    BpxComposerTextEdit(currentText.removeRange(prevIdx, selStart), prevIdx, prevIdx)
                }
            }
            "clear_selection" -> {
                if (selStart == selEnd) null
                else BpxComposerTextEdit(currentText.removeRange(selStart, selEnd), selStart, selStart)
            }
            "newline" -> {
                val nextText = currentText.replaceRange(selStart, selEnd, "\n")
                if (nextText.length > maxLength) null
                else BpxComposerTextEdit(nextText, selStart + 1, selStart + 1)
            }
            "insert" -> {
                val formattedTime = FormatUtils.formatDuration(positionMs.coerceAtLeast(0L))
                val resolvedReply = replyToName?.trim().orEmpty()
                val resolvedDate = dateString ?: currentDateString()
                val expanded = key.insert
                    .replace("{{time}}", formattedTime)
                    .replace("{{selection}}", selected)
                    .replace("{{replyTo}}", resolvedReply)
                    .replace("{{date}}", resolvedDate)
                    .replace("{{bvid}}", videoContext?.bvid.orEmpty())
                    .replace("{{title}}", videoContext?.title.orEmpty())
                    .replace("{{owner}}", videoContext?.ownerName.orEmpty())
                val cursorMarkerIdx = expanded.indexOf("{{cursor}}")
                val insertion = if (cursorMarkerIdx >= 0) expanded.replace("{{cursor}}", "") else expanded
                val nextText = currentText.replaceRange(selStart, selEnd, insertion)
                if (nextText.length > maxLength) return null
                val nextCursor = if (cursorMarkerIdx >= 0) {
                    (selStart + cursorMarkerIdx).coerceIn(0, nextText.length)
                } else {
                    (selStart + insertion.length).coerceIn(0, nextText.length)
                }
                BpxComposerTextEdit(nextText, nextCursor, nextCursor)
            }
            else -> null
        }
    }

    /** 将带 `span` 的按键列表贪心折行为多行，供 LazyColumn 渲染自定义键盘。 */
    fun packKeyboardRows(keys: List<BpxComposerKey>, columns: Int): List<List<IndexedValue<BpxComposerKey>>> {
        val safeCols = columns.coerceIn(2, 8)
        val rows = mutableListOf<List<IndexedValue<BpxComposerKey>>>()
        var currentRow = mutableListOf<IndexedValue<BpxComposerKey>>()
        var used = 0
        keys.forEachIndexed { idx, key ->
            val span = key.span.coerceIn(1, safeCols)
            if (currentRow.isNotEmpty() && used + span > safeCols) {
                rows += currentRow
                currentRow = mutableListOf()
                used = 0
            }
            currentRow += IndexedValue(idx, key)
            used += span
            if (used >= safeCols) {
                rows += currentRow
                currentRow = mutableListOf()
                used = 0
            }
        }
        if (currentRow.isNotEmpty()) rows += currentRow
        return rows
    }
}
