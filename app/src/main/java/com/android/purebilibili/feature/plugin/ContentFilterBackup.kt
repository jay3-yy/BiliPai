package com.android.purebilibili.feature.plugin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.store.ContentFilterScope
import com.android.purebilibili.core.store.LiveBlockField
import com.android.purebilibili.core.store.RecommendationBlockField
import com.android.purebilibili.core.store.compileContentTitlePattern
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.data.repository.BlockedUpRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal const val CONTENT_FILTER_BACKUP_SCHEMA = "bilipai.content_filter.backup"
internal const val CONTENT_FILTER_BACKUP_VERSION = 1
private const val CONTENT_FILTER_BACKUP_MAX_BYTES = 1_048_576

enum class ContentFilterImportMode { REPLACE, MERGE }

@Serializable
data class ContentFilterBackupBlockedUser(
    val mid: Long,
    val name: String = "",
)

@Serializable
data class ContentFilterBackupSharedRules(
    val keywords: List<String> = emptyList(),
    val scopes: List<String> = listOf(ContentFilterScope.COMMENT.name),
    val videoTitlePattern: String = "",
    val adVideoKeywords: List<String> = emptyList(),
    val legacyDanmakuKeywords: List<String> = emptyList(),
    val recommendationTitleBlocks: List<String> = emptyList(),
    val recommendationUpNameBlocks: List<String> = emptyList(),
    val liveTitleBlocks: List<String> = emptyList(),
    val liveUpNameBlocks: List<String> = emptyList(),
    val liveAreaBlocks: List<String> = emptyList(),
    val liveAreaBlocksRecommendOnly: Boolean = true,
    val filterRepeatedReplies: Boolean = false,
)

@Serializable
data class ContentFilterBackupPayload(
    val schema: String = CONTENT_FILTER_BACKUP_SCHEMA,
    val version: Int = CONTENT_FILTER_BACKUP_VERSION,
    val exportedAtEpochMs: Long = 0L,
    val feedFilterConfig: BiliPaiFeedFilterConfig = BiliPaiFeedFilterConfig(),
    val sharedRules: ContentFilterBackupSharedRules = ContentFilterBackupSharedRules(),
    val blockedUsers: List<ContentFilterBackupBlockedUser> = emptyList(),
)

data class ContentFilterBackupSummary(
    val sharedKeywordCount: Int,
    val zoneKeywordCount: Int,
    val tagKeywordCount: Int,
    val recommendAndLiveBlockCount: Int,
    val danmakuRuleCount: Int,
    val whitelistCount: Int,
    val blockedUserCount: Int,
    val enabledSwitchCount: Int,
)

private val contentFilterBackupJson = Json {
    prettyPrint = true
    encodeDefaults = true
    ignoreUnknownKeys = true
}

private fun dedupeTerms(values: Collection<String>): List<String> {
    val seen = hashSetOf<String>()
    val result = mutableListOf<String>()
    for (raw in values) {
        val term = raw.trim().replace('\r', ' ').replace('\n', ' ')
        if (term.isNotEmpty() && seen.add(term.lowercase(Locale.ROOT))) {
            result.add(term)
        }
    }
    return result
}

private fun normalizeScopes(rawScopes: Collection<String>, hasKeywords: Boolean): List<String> {
    val valid = rawScopes.mapNotNull { raw ->
        val name = raw.trim().uppercase(Locale.ROOT)
        ContentFilterScope.entries.firstOrNull { it.name == name }
    }.distinct()
    val ordered = ContentFilterScope.entries.filter { it in valid }.map { it.name }
    return if (ordered.isEmpty() && hasKeywords) {
        listOf(ContentFilterScope.COMMENT.name)
    } else {
        ordered
    }
}

private fun countNonBlankLines(raw: String): Int =
    raw.lineSequence().map(String::trim).filter(String::isNotEmpty).distinct().count()

internal fun encodeContentFilterBackup(payload: ContentFilterBackupPayload): String =
    contentFilterBackupJson.encodeToString(ContentFilterBackupPayload.serializer(), payload)

internal fun decodeContentFilterBackup(rawJson: String): Result<ContentFilterBackupPayload> {
    if (rawJson.toByteArray(Charsets.UTF_8).size > CONTENT_FILTER_BACKUP_MAX_BYTES) {
        return Result.failure(IllegalArgumentException("TOO_LARGE"))
    }
    val cleaned = rawJson.removePrefix("\uFEFF").trim()
    if (cleaned.isEmpty()) {
        return Result.failure(IllegalArgumentException("EMPTY"))
    }
    val element = runCatching { contentFilterBackupJson.parseToJsonElement(cleaned) }
        .getOrElse { return Result.failure(IllegalArgumentException("INVALID_JSON", it)) }
    val jsonObj = element as? JsonObject
        ?: return Result.failure(IllegalArgumentException("INVALID_STRUCTURE"))
    val schemaVal = runCatching { jsonObj["schema"]?.jsonPrimitive?.contentOrNull }.getOrNull()
    if (schemaVal != null && schemaVal != CONTENT_FILTER_BACKUP_SCHEMA) {
        return Result.failure(IllegalArgumentException("UNSUPPORTED_SCHEMA:$schemaVal"))
    }
    val hasKnownRootKey = schemaVal == CONTENT_FILTER_BACKUP_SCHEMA ||
        "feedFilterConfig" in jsonObj ||
        "sharedRules" in jsonObj ||
        "blockedUsers" in jsonObj
    if (!hasKnownRootKey) {
        return Result.failure(IllegalArgumentException("INVALID_STRUCTURE"))
    }
    val decoded = runCatching {
        contentFilterBackupJson.decodeFromJsonElement(ContentFilterBackupPayload.serializer(), jsonObj)
    }.getOrElse { return Result.failure(IllegalArgumentException("INVALID_JSON", it)) }
    if (decoded.version !in 1..CONTENT_FILTER_BACKUP_VERSION) {
        return Result.failure(IllegalArgumentException("UNSUPPORTED_VERSION:${decoded.version}"))
    }

    val normalizedConfig = decoded.feedFilterConfig.copy(
        minDurationForRcmd = decoded.feedFilterConfig.minDurationForRcmd.coerceAtLeast(0L),
        minPlayForRcmd = decoded.feedFilterConfig.minPlayForRcmd.coerceAtLeast(0L),
        minLikeRatioForRecommend = decoded.feedFilterConfig.minLikeRatioForRecommend.coerceAtLeast(0),
        banWordForRecommend = "",
        recommendBlockedMids = emptyMap(),
        whitelistMids = decoded.feedFilterConfig.whitelistMids.filterKeys { it > 0L },
    )
    BiliPaiFeedFilterPlugin.parseBanWordToRegex(normalizedConfig.banWordForZone)?.let { zonePattern ->
        try {
            Regex(zonePattern, RegexOption.IGNORE_CASE)
        } catch (error: java.util.regex.PatternSyntaxException) {
            return Result.failure(IllegalArgumentException("INVALID_REGEX", error))
        }
    }

    val cleanedKeywords = dedupeTerms(decoded.sharedRules.keywords)
    val cleanedPattern = decoded.sharedRules.videoTitlePattern
        .lineSequence()
        .map(String::trim)
        .filter(String::isNotEmpty)
        .distinct()
        .joinToString("\n")
    try {
        compileContentTitlePattern(cleanedPattern)
    } catch (error: IllegalArgumentException) {
        return Result.failure(IllegalArgumentException("INVALID_REGEX", error))
    }

    val normalizedShared = decoded.sharedRules.copy(
        keywords = cleanedKeywords,
        scopes = normalizeScopes(decoded.sharedRules.scopes, hasKeywords = cleanedKeywords.isNotEmpty()),
        videoTitlePattern = cleanedPattern,
        adVideoKeywords = dedupeTerms(decoded.sharedRules.adVideoKeywords),
        legacyDanmakuKeywords = dedupeTerms(decoded.sharedRules.legacyDanmakuKeywords),
        recommendationTitleBlocks = dedupeTerms(decoded.sharedRules.recommendationTitleBlocks),
        recommendationUpNameBlocks = dedupeTerms(decoded.sharedRules.recommendationUpNameBlocks),
        liveTitleBlocks = dedupeTerms(decoded.sharedRules.liveTitleBlocks),
        liveUpNameBlocks = dedupeTerms(decoded.sharedRules.liveUpNameBlocks),
        liveAreaBlocks = dedupeTerms(decoded.sharedRules.liveAreaBlocks),
    )

    val blockedByMid = LinkedHashMap<Long, ContentFilterBackupBlockedUser>()
    decoded.blockedUsers.forEach { user ->
        if (user.mid <= 0L) return@forEach
        val name = user.name.trim()
        val existing = blockedByMid[user.mid]
        if (existing == null || (existing.name.isBlank() && name.isNotBlank())) {
            blockedByMid[user.mid] = ContentFilterBackupBlockedUser(mid = user.mid, name = name)
        }
    }

    return Result.success(
        ContentFilterBackupPayload(
            schema = CONTENT_FILTER_BACKUP_SCHEMA,
            version = CONTENT_FILTER_BACKUP_VERSION,
            exportedAtEpochMs = decoded.exportedAtEpochMs,
            feedFilterConfig = normalizedConfig,
            sharedRules = normalizedShared,
            blockedUsers = blockedByMid.values.toList(),
        )
    )
}

internal fun mergeFeedFilterConfigForImport(
    current: BiliPaiFeedFilterConfig,
    imported: BiliPaiFeedFilterConfig,
): BiliPaiFeedFilterConfig {
    val mergedZone = mergeZoneBlockKeywords(
        current.banWordForZone,
        imported.banWordForZone.lineSequence().toList(),
    ).first
    val mergedTag = mergeZoneBlockKeywords(
        current.banWordForTag,
        imported.banWordForTag.lineSequence().toList(),
    ).first
    val mergedWhitelist = LinkedHashMap(current.whitelistMids).apply {
        imported.whitelistMids.forEach { (mid, name) ->
            if (mid > 0L && !containsKey(mid)) {
                put(mid, name)
            }
        }
    }
    val mergedDanmakuUsers = (
        splitDanmakuTokens(current.danmakuBlockedUserIds) +
            splitDanmakuTokens(imported.danmakuBlockedUserIds)
        ).distinct().joinToString(",")
    val mergedDanmakuHighlights = (
        splitDanmakuTokens(current.danmakuHighlightKeywords) +
            splitDanmakuTokens(imported.danmakuHighlightKeywords)
        ).distinct().joinToString(",")
    return current.copy(
        banWordForZone = mergedZone,
        banWordForTag = mergedTag,
        whitelistMids = mergedWhitelist,
        danmakuBlockedUserIds = mergedDanmakuUsers,
        danmakuHighlightKeywords = mergedDanmakuHighlights,
    )
}

internal fun mergeSharedRulesForImport(
    current: ContentFilterBackupSharedRules,
    imported: ContentFilterBackupSharedRules,
): ContentFilterBackupSharedRules {
    val mergedKeywords = dedupeTerms(current.keywords + imported.keywords)
    val mergedPattern = mergeZoneBlockKeywords(
        current.videoTitlePattern,
        imported.videoTitlePattern.lineSequence().toList(),
    ).first
    return current.copy(
        keywords = mergedKeywords,
        scopes = normalizeScopes(current.scopes + imported.scopes, hasKeywords = mergedKeywords.isNotEmpty()),
        videoTitlePattern = mergedPattern,
        adVideoKeywords = dedupeTerms(current.adVideoKeywords + imported.adVideoKeywords),
        legacyDanmakuKeywords = dedupeTerms(current.legacyDanmakuKeywords + imported.legacyDanmakuKeywords),
        recommendationTitleBlocks = dedupeTerms(current.recommendationTitleBlocks + imported.recommendationTitleBlocks),
        recommendationUpNameBlocks = dedupeTerms(current.recommendationUpNameBlocks + imported.recommendationUpNameBlocks),
        liveTitleBlocks = dedupeTerms(current.liveTitleBlocks + imported.liveTitleBlocks),
        liveUpNameBlocks = dedupeTerms(current.liveUpNameBlocks + imported.liveUpNameBlocks),
        liveAreaBlocks = dedupeTerms(current.liveAreaBlocks + imported.liveAreaBlocks),
    )
}

internal fun summarizeContentFilterBackup(payload: ContentFilterBackupPayload): ContentFilterBackupSummary {
    val cfg = payload.feedFilterConfig
    val shared = payload.sharedRules
    val switches = listOf(
        cfg.enableZoneFilter,
        cfg.exemptFilterForFollowed,
        cfg.filterSponsored,
        cfg.filterClickbait,
        cfg.blockCourseVideos,
        cfg.blockChargingVideos,
        cfg.enableDanmakuFilter,
        cfg.enableDanmakuHighlight,
        cfg.applyToHotVideos,
        cfg.applyToRankVideos,
        cfg.applyToSearch,
        shared.liveAreaBlocksRecommendOnly,
        shared.filterRepeatedReplies,
    )
    return ContentFilterBackupSummary(
        sharedKeywordCount = shared.keywords.size,
        zoneKeywordCount = countNonBlankLines(cfg.banWordForZone),
        tagKeywordCount = countNonBlankLines(cfg.banWordForTag),
        recommendAndLiveBlockCount = shared.recommendationTitleBlocks.size +
            shared.recommendationUpNameBlocks.size +
            shared.liveTitleBlocks.size +
            shared.liveUpNameBlocks.size +
            shared.liveAreaBlocks.size,
        danmakuRuleCount = splitDanmakuTokens(cfg.danmakuBlockedUserIds).size +
            splitDanmakuTokens(cfg.danmakuHighlightKeywords).size +
            shared.legacyDanmakuKeywords.size,
        whitelistCount = cfg.whitelistMids.size,
        blockedUserCount = payload.blockedUsers.size,
        enabledSwitchCount = switches.count { it },
    )
}

internal fun buildContentFilterBackupFileName(epochMs: Long): String {
    val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date(epochMs))
    return "bilipai-content-filter-$stamp.json"
}

internal suspend fun collectContentFilterBackupPayload(
    context: Context,
    currentConfig: BiliPaiFeedFilterConfig,
): ContentFilterBackupPayload {
    val snapshot = ContentFilterRules.observeSettings(context).first()
    val blockedUsers = BlockedUpRepository.getInstance(context)
        .getAllBlockedUps()
        .first()
        .filter { it.mid > 0L }
        .map { ContentFilterBackupBlockedUser(mid = it.mid, name = it.name) }
    return ContentFilterBackupPayload(
        schema = CONTENT_FILTER_BACKUP_SCHEMA,
        version = CONTENT_FILTER_BACKUP_VERSION,
        exportedAtEpochMs = System.currentTimeMillis(),
        feedFilterConfig = currentConfig.copy(
            banWordForRecommend = "",
            recommendBlockedMids = emptyMap(),
        ),
        sharedRules = ContentFilterBackupSharedRules(
            keywords = snapshot.keywords,
            scopes = ContentFilterScope.entries.filter { it in snapshot.scopes }.map { it.name },
            videoTitlePattern = snapshot.videoTitlePattern,
            adVideoKeywords = snapshot.adVideoKeywords,
            legacyDanmakuKeywords = snapshot.legacyDanmakuKeywords,
            recommendationTitleBlocks = snapshot.recommendationBlocks.titles.toList().sorted(),
            recommendationUpNameBlocks = snapshot.recommendationBlocks.upNames.toList().sorted(),
            liveTitleBlocks = snapshot.liveBlocks.titles.toList().sorted(),
            liveUpNameBlocks = snapshot.liveBlocks.upNames.toList().sorted(),
            liveAreaBlocks = snapshot.liveBlocks.areas.toList().sorted(),
            liveAreaBlocksRecommendOnly = snapshot.liveAreaBlocksRecommendOnly,
            filterRepeatedReplies = snapshot.filterRepeatedReplies,
        ),
        blockedUsers = blockedUsers,
    )
}

internal suspend fun applyContentFilterBackupPayload(
    context: Context,
    currentConfig: BiliPaiFeedFilterConfig,
    payload: ContentFilterBackupPayload,
    mode: ContentFilterImportMode,
): BiliPaiFeedFilterConfig {
    val currentSnapshot = ContentFilterRules.observeSettings(context).first()
    val currentShared = ContentFilterBackupSharedRules(
        keywords = currentSnapshot.keywords,
        scopes = ContentFilterScope.entries.filter { it in currentSnapshot.scopes }.map { it.name },
        videoTitlePattern = currentSnapshot.videoTitlePattern,
        adVideoKeywords = currentSnapshot.adVideoKeywords,
        legacyDanmakuKeywords = currentSnapshot.legacyDanmakuKeywords,
        recommendationTitleBlocks = currentSnapshot.recommendationBlocks.titles.toList(),
        recommendationUpNameBlocks = currentSnapshot.recommendationBlocks.upNames.toList(),
        liveTitleBlocks = currentSnapshot.liveBlocks.titles.toList(),
        liveUpNameBlocks = currentSnapshot.liveBlocks.upNames.toList(),
        liveAreaBlocks = currentSnapshot.liveBlocks.areas.toList(),
        liveAreaBlocksRecommendOnly = currentSnapshot.liveAreaBlocksRecommendOnly,
        filterRepeatedReplies = currentSnapshot.filterRepeatedReplies,
    )
    val nextConfig = if (mode == ContentFilterImportMode.REPLACE) {
        payload.feedFilterConfig
    } else {
        mergeFeedFilterConfigForImport(currentConfig, payload.feedFilterConfig)
    }
    val nextShared = if (mode == ContentFilterImportMode.REPLACE) {
        payload.sharedRules
    } else {
        mergeSharedRulesForImport(currentShared, payload.sharedRules)
    }
    compileContentTitlePattern(nextShared.videoTitlePattern)

    val nextScopes = nextShared.scopes.mapNotNull { name ->
        ContentFilterScope.entries.firstOrNull { it.name == name }
    }.toSet()
    ContentFilterRules.save(context, nextShared.keywords.joinToString("\n"), nextScopes)
    ContentFilterRules.saveVideoPattern(context, nextShared.videoTitlePattern)
    ContentFilterRules.saveAdKeywords(context, nextShared.adVideoKeywords.joinToString("\n"))
    ContentFilterRules.saveDanmakuKeywords(context, nextShared.legacyDanmakuKeywords.joinToString("\n"))
    ContentFilterRules.updateRecommendationBlocks(
        context = context,
        field = RecommendationBlockField.TITLE,
        added = nextShared.recommendationTitleBlocks.toSet(),
        removed = if (mode == ContentFilterImportMode.REPLACE) currentSnapshot.recommendationBlocks.titles else emptySet(),
    )
    ContentFilterRules.updateRecommendationBlocks(
        context = context,
        field = RecommendationBlockField.UP_NAME,
        added = nextShared.recommendationUpNameBlocks.toSet(),
        removed = if (mode == ContentFilterImportMode.REPLACE) currentSnapshot.recommendationBlocks.upNames else emptySet(),
    )
    ContentFilterRules.updateLiveBlocks(
        context = context,
        field = LiveBlockField.TITLE,
        added = nextShared.liveTitleBlocks.toSet(),
        removed = if (mode == ContentFilterImportMode.REPLACE) currentSnapshot.liveBlocks.titles else emptySet(),
    )
    ContentFilterRules.updateLiveBlocks(
        context = context,
        field = LiveBlockField.UP_NAME,
        added = nextShared.liveUpNameBlocks.toSet(),
        removed = if (mode == ContentFilterImportMode.REPLACE) currentSnapshot.liveBlocks.upNames else emptySet(),
    )
    ContentFilterRules.updateLiveBlocks(
        context = context,
        field = LiveBlockField.AREA,
        added = nextShared.liveAreaBlocks.toSet(),
        removed = if (mode == ContentFilterImportMode.REPLACE) currentSnapshot.liveBlocks.areas else emptySet(),
    )
    if (mode == ContentFilterImportMode.REPLACE) {
        ContentFilterRules.saveLiveAreaBlocksRecommendOnly(context, nextShared.liveAreaBlocksRecommendOnly)
        ContentFilterRules.saveRepeatedReplyFilter(context, nextShared.filterRepeatedReplies)
    }

    val repo = BlockedUpRepository.getInstance(context)
    val existingByMid = repo.getAllBlockedUps().first().associateBy { it.mid }
    val importedMap = payload.blockedUsers
        .filter { it.mid > 0L }
        .associate { it.mid to it.name.trim() }
    if (mode == ContentFilterImportMode.REPLACE) {
        repo.replaceLocalBlockedUserIds(importedMap.keys)
        importedMap.forEach { (mid, name) ->
            if (mid !in existingByMid && name.isNotBlank() && name != "UID:$mid") {
                repo.blockUp(mid, name, "")
            }
        }
    } else {
        importedMap.forEach { (mid, name) ->
            if (mid !in existingByMid) {
                repo.blockUp(mid, name.ifBlank { "UID:$mid" }, "")
            }
        }
    }
    BiliPaiFeedFilterPlugin.saveAndSyncConfig(context, nextConfig)
    return nextConfig
}

private fun readUtf8TextBounded(context: Context, uri: Uri, maxBytes: Int): Result<String> = runCatching {
    val stream = context.contentResolver.openInputStream(uri)
        ?: throw IllegalStateException("OPEN_FAILED")
    stream.use { input ->
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("TOO_LARGE")
            }
            out.write(buffer, 0, read)
        }
        out.toByteArray().toString(Charsets.UTF_8)
    }
}

private fun copyContentFilterBackupText(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("bilipai_content_filter", text))
    AppStatusPillBus.showOrToast(context, context.getString(R.string.w15_ff_backup_copied))
}

@Composable
internal fun ContentFilterBackupPreferences(
    currentConfig: BiliPaiFeedFilterConfig,
    onConfigApplied: (BiliPaiFeedFilterConfig) -> Unit,
) {
    var showExport by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }

    AppPreference(
        icon = Icons.Outlined.IosShare,
        title = stringResource(R.string.w15_ff_backup_export_title),
        subtitle = stringResource(R.string.w15_ff_backup_export_sub),
        onClick = { showExport = true },
    )
    AppPreference(
        icon = Icons.Outlined.FileOpen,
        title = stringResource(R.string.w15_ff_backup_import_title),
        subtitle = stringResource(R.string.w15_ff_backup_import_sub),
        onClick = { showImport = true },
    )

    if (showExport) {
        ContentFilterExportDialog(
            currentConfig = currentConfig,
            onDismiss = { showExport = false },
        )
    }
    if (showImport) {
        ContentFilterImportDialog(
            currentConfig = currentConfig,
            onConfigApplied = onConfigApplied,
            onDismiss = { showImport = false },
        )
    }
}

@Composable
private fun ContentFilterExportDialog(
    currentConfig: BiliPaiFeedFilterConfig,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var exportedJson by remember { mutableStateOf("") }
    var summary by remember { mutableStateOf<ContentFilterBackupSummary?>(null) }

    LaunchedEffect(currentConfig) {
        val payload = withContext(Dispatchers.IO) {
            collectContentFilterBackupPayload(context, currentConfig)
        }
        summary = summarizeContentFilterBackup(payload)
        exportedJson = withContext(Dispatchers.Default) {
            encodeContentFilterBackup(payload)
        }
    }

    val saveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri == null || exportedJson.isBlank()) return@rememberLauncherForActivityResult
        val appContext = context.applicationContext
        val contentToWrite = exportedJson
        com.android.purebilibili.core.coroutines.AppScope.ioScope.launch {
            val saved = try {
                val stream = appContext.contentResolver.openOutputStream(uri, "wt")
                    ?: error("openOutputStream returned null")
                stream.use { output ->
                    output.write(contentToWrite.toByteArray(Charsets.UTF_8))
                    output.flush()
                }
                true
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                false
            }
            withContext(Dispatchers.Main.immediate) {
                if (saved) {
                    AppStatusPillBus.showOrToast(appContext, appContext.getString(R.string.w15_ff_backup_saved))
                } else {
                    AppStatusPillBus.showOrToast(appContext, appContext.getString(R.string.w15_ff_backup_save_err))
                }
            }
        }
    }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.w15_ff_backup_export_dialog_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                summary?.let { s ->
                    AppText(
                        text = stringResource(
                            R.string.w15_ff_backup_summary_fmt,
                            s.enabledSwitchCount,
                            s.sharedKeywordCount,
                            s.zoneKeywordCount + s.tagKeywordCount,
                            s.recommendAndLiveBlockCount,
                            s.danmakuRuleCount,
                            s.whitelistCount,
                            s.blockedUserCount,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                AppOutlinedTextField(
                    value = exportedJson,
                    onValueChange = {},
                    readOnly = true,
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppTextButton(
                        enabled = exportedJson.isNotBlank(),
                        onClick = {
                            saveFileLauncher.launch(buildContentFilterBackupFileName(System.currentTimeMillis()))
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        AppText(stringResource(R.string.w15_ff_backup_save_file))
                    }
                    AppTextButton(
                        enabled = exportedJson.isNotBlank(),
                        onClick = { copyContentFilterBackupText(context, exportedJson) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        AppText(stringResource(R.string.w15_ff_backup_copy))
                    }
                }
            }
        },
        confirmButton = {
            AppDialogAction(
                enabled = exportedJson.isNotBlank(),
                onClick = {
                    copyContentFilterBackupText(context, exportedJson)
                    onDismiss()
                },
            ) {
                AppText(stringResource(R.string.w15_ff_backup_copy))
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(R.string.w15_ff_backup_close))
            }
        },
    )
}

@Composable
private fun ContentFilterImportDialog(
    currentConfig: BiliPaiFeedFilterConfig,
    onConfigApplied: (BiliPaiFeedFilterConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rawText by remember { mutableStateOf("") }
    var fileReadError by remember { mutableStateOf<String?>(null) }
    var importMode by remember { mutableStateOf(ContentFilterImportMode.REPLACE) }
    var importing by remember { mutableStateOf(false) }

    val parseResult by androidx.compose.runtime.produceState<Result<ContentFilterBackupPayload>?>(
        initialValue = null,
        key1 = rawText,
    ) {
        value = if (rawText.isBlank()) {
            null
        } else {
            withContext(Dispatchers.Default) {
                decodeContentFilterBackup(rawText)
            }
        }
    }
    val parsedPayload = parseResult?.getOrNull()
    val parsedSummary = remember(parsedPayload) {
        parsedPayload?.let(::summarizeContentFilterBackup)
    }

    val openFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                readUtf8TextBounded(context, uri, CONTENT_FILTER_BACKUP_MAX_BYTES)
            }
            result.onSuccess { content ->
                rawText = content
                fileReadError = null
            }.onFailure { error ->
                fileReadError = if (error.message == "TOO_LARGE") {
                    context.getString(R.string.w15_ff_backup_file_too_large)
                } else {
                    context.getString(R.string.w15_ff_backup_read_err)
                }
            }
        }
    }

    val parseErrorText = when {
        fileReadError != null -> fileReadError
        parseResult?.isFailure == true -> {
            val msg = parseResult?.exceptionOrNull()?.message.orEmpty()
            when (msg) {
                "INVALID_REGEX" -> stringResource(R.string.w15_ff_backup_regex_err)
                "TOO_LARGE" -> stringResource(R.string.w15_ff_backup_file_too_large)
                else -> stringResource(R.string.w15_ff_backup_parse_err)
            }
        }
        else -> null
    }

    AppAlertDialog(
        onDismissRequest = { if (!importing) onDismiss() },
        title = { AppText(stringResource(R.string.w15_ff_backup_import_dialog_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppOutlinedTextField(
                    value = rawText,
                    onValueChange = {
                        rawText = it
                        fileReadError = null
                    },
                    placeholderText = stringResource(R.string.w15_ff_backup_paste_hint),
                    minLines = 4,
                    maxLines = 7,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppTextButton(
                        enabled = !importing,
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clip = clipboard?.primaryClip
                                ?.takeIf { it.itemCount > 0 }
                                ?.getItemAt(0)
                                ?.coerceToText(context)
                                ?.toString()
                                .orEmpty()
                            if (clip.isNotBlank()) {
                                if (clip.toByteArray(Charsets.UTF_8).size > CONTENT_FILTER_BACKUP_MAX_BYTES) {
                                    fileReadError = context.getString(R.string.w15_ff_backup_file_too_large)
                                } else {
                                    rawText = clip
                                    fileReadError = null
                                }
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        AppText(stringResource(R.string.w15_ff_backup_paste))
                    }
                    AppTextButton(
                        enabled = !importing,
                        onClick = {
                            openFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        AppText(stringResource(R.string.w15_ff_backup_pick_file))
                    }
                }
                if (parsedSummary != null) {
                    AppText(
                        text = stringResource(
                            R.string.w15_ff_backup_summary_fmt,
                            parsedSummary.enabledSwitchCount,
                            parsedSummary.sharedKeywordCount,
                            parsedSummary.zoneKeywordCount + parsedSummary.tagKeywordCount,
                            parsedSummary.recommendAndLiveBlockCount,
                            parsedSummary.danmakuRuleCount,
                            parsedSummary.whitelistCount,
                            parsedSummary.blockedUserCount,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.primaryText(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppFilterChip(
                            selected = importMode == ContentFilterImportMode.REPLACE,
                            onClick = { importMode = ContentFilterImportMode.REPLACE },
                            label = { AppText(stringResource(R.string.w15_ff_backup_mode_replace), maxLines = 1) },
                        )
                        AppFilterChip(
                            selected = importMode == ContentFilterImportMode.MERGE,
                            onClick = { importMode = ContentFilterImportMode.MERGE },
                            label = { AppText(stringResource(R.string.w15_ff_backup_mode_merge), maxLines = 1) },
                        )
                    }
                    AppText(
                        text = stringResource(
                            if (importMode == ContentFilterImportMode.REPLACE) {
                                R.string.w15_ff_backup_mode_replace_desc
                            } else {
                                R.string.w15_ff_backup_mode_merge_desc
                            }
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                if (!parseErrorText.isNullOrBlank()) {
                    AppText(
                        text = parseErrorText,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.error(),
                    )
                }
            }
        },
        confirmButton = {
            AppDialogAction(
                enabled = parsedPayload != null && !importing,
                onClick = {
                    val target = parsedPayload ?: return@AppDialogAction
                    importing = true
                    scope.launch {
                        try {
                            val nextConfig = withContext(Dispatchers.IO) {
                                applyContentFilterBackupPayload(context, currentConfig, target, importMode)
                            }
                            onConfigApplied(nextConfig)
                            AppStatusPillBus.showOrToast(
                                context,
                                context.getString(
                                    if (importMode == ContentFilterImportMode.REPLACE) {
                                        R.string.w15_ff_backup_imported_replace
                                    } else {
                                        R.string.w15_ff_backup_imported_merge
                                    }
                                ),
                            )
                            onDismiss()
                        } catch (cancel: CancellationException) {
                            throw cancel
                        } catch (_: Exception) {
                            AppStatusPillBus.showOrToast(
                                context,
                                context.getString(R.string.w15_ff_backup_import_err),
                            )
                        } finally {
                            importing = false
                        }
                    }
                },
            ) {
                AppText(stringResource(R.string.w15_ff_backup_import_confirm))
            }
        },
        dismissButton = {
            AppDialogAction(enabled = !importing, onClick = onDismiss) {
                AppText(stringResource(R.string.w15_cancel))
            }
        },
    )
}
