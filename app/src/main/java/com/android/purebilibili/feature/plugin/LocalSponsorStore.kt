package com.android.purebilibili.feature.plugin

import android.content.Context
import android.util.AtomicFile
import com.android.purebilibili.core.plugin.SponsorSegmentDraft
import com.android.purebilibili.data.model.response.SponsorActionType
import com.android.purebilibili.data.model.response.SponsorCategory
import com.android.purebilibili.data.model.response.SponsorSegment
import com.android.purebilibili.data.model.response.SponsorSegmentSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import kotlin.math.abs
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

private const val LOCAL_SPONSOR_FILE_NAME = "sponsor_block_local_library.json"
private const val LOCAL_SPONSOR_SEGMENT_LIMIT = 2000
private const val LOCAL_SPONSOR_UP_RULE_LIMIT = 500
private const val LOCAL_SPONSOR_WHITELIST_LIMIT = 500
private const val LOCAL_SPONSOR_SUPPRESSED_LIMIT = 1000

@Serializable
data class LocalSponsorSegmentRecord(
    val id: String,
    val bvid: String,
    val cid: Long = 0L,
    val videoTitle: String = "",
    val upMid: Long = 0L,
    val upName: String = "",
    val startMs: Long,
    val endMs: Long,
    val category: String = SponsorCategory.SPONSOR,
    val actionType: String = SponsorActionType.SKIP,
    val source: String = SponsorSegmentSource.LOCAL_MANUAL,
    val note: String = "",
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
) {
    fun toSponsorSegment(videoDurationSeconds: Float = 0f): SponsorSegment = SponsorSegment(
        segment = listOf(startMs / 1000f, endMs / 1000f),
        UUID = id,
        category = category,
        actionType = actionType,
        locked = 1,
        votes = 1,
        videoDuration = videoDurationSeconds,
        source = source,
        confidence = 1.0f,
        note = note.ifBlank { SponsorSegmentSource.displayLabel(source) },
    )
}

@Serializable
data class LocalSponsorUpRule(
    val upMid: Long,
    val upName: String = "",
    val skipIntroSeconds: Float = 0f,
    val skipOutroSeconds: Float = 0f,
    val enabled: Boolean = true,
    val updatedAtMs: Long = 0L,
)

@Serializable
data class LocalSponsorWhitelistedUp(
    val upMid: Long,
    val upName: String = "",
    val createdAtMs: Long = 0L,
)

@Serializable
data class SuppressedSponsorSegment(
    val bvid: String,
    val cid: Long = 0L,
    val segmentId: String = "",
    val fingerprint: String,
    val createdAtMs: Long = 0L,
)

@Serializable
data class LocalSponsorLibrary(
    val version: Int = 1,
    val segments: List<LocalSponsorSegmentRecord> = emptyList(),
    val upRules: List<LocalSponsorUpRule> = emptyList(),
    val whitelistedUps: List<LocalSponsorWhitelistedUp> = emptyList(),
    val suppressed: List<SuppressedSponsorSegment> = emptyList(),
)

internal fun buildLocalSegmentFingerprint(
    category: String,
    startMs: Long,
    endMs: Long,
): String {
    val startBucket = (startMs.coerceAtLeast(0L) / 2_000L) * 2L
    val endBucket = (endMs.coerceAtLeast(0L) / 2_000L) * 2L
    return "$category:$startBucket:$endBucket"
}

internal fun resolveUpRuleSegments(
    upRule: LocalSponsorUpRule,
    bvid: String,
    cid: Long,
    videoDurationSeconds: Float,
): List<SponsorSegment> {
    if (!upRule.enabled || videoDurationSeconds <= 0f) return emptyList()
    val intro = upRule.skipIntroSeconds.coerceAtLeast(0f)
    val outro = upRule.skipOutroSeconds.coerceAtLeast(0f)
    if (intro == 0f && outro == 0f) return emptyList()
    if (videoDurationSeconds <= intro + outro + 5f) return emptyList()

    val upLabel = upRule.upName.ifBlank { "UP ${upRule.upMid}" }
    return buildList {
        if (intro >= 1f) {
            add(
                SponsorSegment(
                    segment = listOf(0f, intro),
                    UUID = "local_up_intro_${upRule.upMid}_${bvid}_$cid",
                    category = SponsorCategory.INTRO,
                    actionType = SponsorActionType.SKIP,
                    locked = 1,
                    votes = 1,
                    videoDuration = videoDurationSeconds,
                    source = SponsorSegmentSource.LOCAL_UP_RULE,
                    confidence = 0.95f,
                    note = localizedString(R.string.w15_sb_up_intro_fmt, "$upLabel 固定片头 (${intro.toInt()}s)", upLabel, intro.toInt()),
                )
            )
        }
        if (outro >= 1f) {
            val start = (videoDurationSeconds - outro).coerceAtLeast(intro + 1f)
            if (videoDurationSeconds - start >= 1f) {
                add(
                    SponsorSegment(
                        segment = listOf(start, videoDurationSeconds),
                        UUID = "local_up_outro_${upRule.upMid}_${bvid}_$cid",
                        category = SponsorCategory.OUTRO,
                        actionType = SponsorActionType.SKIP,
                        locked = 1,
                        votes = 1,
                        videoDuration = videoDurationSeconds,
                        source = SponsorSegmentSource.LOCAL_UP_RULE,
                        confidence = 0.95f,
                        note = localizedString(R.string.w15_sb_up_outro_fmt, "$upLabel 固定片尾 (${outro.toInt()}s)", upLabel, outro.toInt()),
                    )
                )
            }
        }
    }
}

internal fun isSponsorSegmentSuppressed(
    suppressed: List<SuppressedSponsorSegment>,
    bvid: String,
    cid: Long,
    segment: SponsorSegment,
): Boolean {
    if (suppressed.isEmpty()) return false
    val fingerprint = buildLocalSegmentFingerprint(segment.category, segment.startTimeMs, segment.endTimeMs)
    return suppressed.any { item ->
        item.bvid == bvid &&
            (item.cid == 0L || cid == 0L || item.cid == cid) &&
            (item.segmentId == segment.UUID || item.fingerprint == fingerprint)
    }
}

internal fun mergeImportedLocalSponsorLibrary(
    existing: LocalSponsorLibrary,
    imported: LocalSponsorLibrary,
): Pair<LocalSponsorLibrary, Int> {
    var addedCount = 0
    val mergedSegments = existing.segments.toMutableList()
    for (candidate in imported.segments) {
        if (candidate.bvid.isBlank()) continue
        val wholeVideo = candidate.actionType == SponsorActionType.FULL &&
            candidate.startMs == 0L && candidate.endMs == 0L
        if (!wholeVideo && (candidate.startMs < 0L || candidate.endMs <= candidate.startMs)) continue
        if (candidate.category !in SponsorCategory.ALL_CATEGORIES) continue

        val duplicate = mergedSegments.any { cur ->
            cur.id == candidate.id || (
                cur.bvid == candidate.bvid &&
                    cur.cid == candidate.cid &&
                    cur.category == candidate.category &&
                    cur.actionType == candidate.actionType &&
                    abs(cur.startMs - candidate.startMs) <= 1_000L &&
                    abs(cur.endMs - candidate.endMs) <= 1_000L
                )
        }
        if (!duplicate) {
            mergedSegments.add(0, candidate.copy(id = candidate.id.ifBlank { UUID.randomUUID().toString() }))
            addedCount += 1
        }
    }

    val mergedUpRules = existing.upRules.associateBy { it.upMid }.toMutableMap()
    for (rule in imported.upRules) {
        if (rule.upMid <= 0L) continue
        val current = mergedUpRules[rule.upMid]
        if (current == null || rule.updatedAtMs > current.updatedAtMs) {
            if (current == null) addedCount += 1
            mergedUpRules[rule.upMid] = rule
        }
    }

    val mergedWhitelist = existing.whitelistedUps.associateBy { it.upMid }.toMutableMap()
    for (entry in imported.whitelistedUps) {
        if (entry.upMid <= 0L) continue
        val current = mergedWhitelist[entry.upMid]
        if (current == null) {
            addedCount += 1
            mergedWhitelist[entry.upMid] = entry
        } else if (entry.createdAtMs > current.createdAtMs || (current.upName.isBlank() && entry.upName.isNotBlank())) {
            mergedWhitelist[entry.upMid] = entry.copy(upName = entry.upName.ifBlank { current.upName })
        }
    }

    val existingSuppressed = existing.suppressed.mapTo(mutableSetOf()) { Triple(it.bvid, it.cid, it.fingerprint) }
    val mergedSuppressed = (existing.suppressed + imported.suppressed)
        .sortedByDescending { it.createdAtMs }
        .distinctBy { Triple(it.bvid, it.cid, it.fingerprint) }
        .take(LOCAL_SPONSOR_SUPPRESSED_LIMIT)
    addedCount += mergedSuppressed.count { Triple(it.bvid, it.cid, it.fingerprint) !in existingSuppressed }

    return LocalSponsorLibrary(
        version = 1,
        segments = mergedSegments
            .sortedByDescending { it.updatedAtMs.coerceAtLeast(it.createdAtMs) }
            .take(LOCAL_SPONSOR_SEGMENT_LIMIT),
        upRules = mergedUpRules.values
            .sortedByDescending { it.updatedAtMs }
            .take(LOCAL_SPONSOR_UP_RULE_LIMIT),
        whitelistedUps = mergedWhitelist.values
            .sortedByDescending { it.createdAtMs }
            .take(LOCAL_SPONSOR_WHITELIST_LIMIT),
        suppressed = mergedSuppressed,
    ) to addedCount
}

/**
 * 本地空降助手数据仓库：存储用户手标片段、确认片段、UP 固定片头/片尾规则、
 * 误报屏蔽记录，并提供 JSON 导出与导入能力。
 */
object LocalSponsorStore {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }
    private val mutex = Mutex()

    @Volatile
    private var cachedLibrary: LocalSponsorLibrary? = null

    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    internal fun notifyLibraryChanged() {
        _revision.update { it + 1 }
    }

    suspend fun getLibrary(context: Context): LocalSponsorLibrary = mutex.withLock {
        withContext(Dispatchers.IO) { readUnlocked(context) }
    }

    suspend fun queryLocalSegments(
        context: Context,
        bvid: String,
        cid: Long,
        upMid: Long = 0L,
        videoDurationSeconds: Float = 0f,
        includeUnscopedBackup: Boolean = false,
        includeCommunityBackup: Boolean = true,
    ): List<SponsorSegment> {
        if (bvid.isBlank()) return emptyList()
        val library = getLibrary(context)
        val saved = library.segments
            .asSequence()
            .filter { record ->
                record.bvid == bvid && (record.cid == 0L || cid == 0L || record.cid == cid)
            }
            .map { it.toSponsorSegment(videoDurationSeconds) }
            .toList()

        val upSegments = if (upMid > 0L) {
            library.upRules.firstOrNull { it.upMid == upMid }
                ?.let { rule -> resolveUpRuleSegments(rule, bvid, cid, videoDurationSeconds) }
                .orEmpty()
        } else {
            emptyList()
        }

        val fromBackup = if (includeCommunityBackup) {
            LocalSponsorCommunityBackup.query(context, bvid, cid, includeUnscopedBackup)
        } else emptyList()
        return (saved + upSegments + fromBackup).filterNot { segment ->
            isSponsorSegmentSuppressed(library.suppressed, bvid, cid, segment)
        }
    }

    suspend fun filterSuppressed(
        context: Context,
        bvid: String,
        cid: Long,
        segments: List<SponsorSegment>,
    ): List<SponsorSegment> {
        if (bvid.isBlank() || segments.isEmpty()) return segments
        val suppressed = getLibrary(context).suppressed
        if (suppressed.isEmpty()) return segments
        return segments.filterNot { isSponsorSegmentSuppressed(suppressed, bvid, cid, it) }
    }

    suspend fun hasLocalSponsorBadge(context: Context, bvid: String): Boolean {
        if (bvid.isBlank()) return false
        val library = cachedLibrary ?: getLibrary(context)
        return library.segments.any { record ->
            record.bvid == bvid && record.category == SponsorCategory.SPONSOR &&
                !isSponsorSegmentSuppressed(library.suppressed, bvid, record.cid, record.toSponsorSegment())
        } || LocalSponsorCommunityBackup.hasSponsorBadge(context, bvid, library.suppressed)
    }

    suspend fun saveManualSegment(
        context: Context,
        bvid: String,
        cid: Long,
        videoTitle: String = "",
        upMid: Long = 0L,
        upName: String = "",
        startMs: Long,
        endMs: Long,
        category: String,
        actionType: String = SponsorActionType.SKIP,
        source: String = SponsorSegmentSource.LOCAL_MANUAL,
        note: String = "",
    ): LocalSponsorSegmentRecord = saveManualSegments(
        context, bvid, cid, videoTitle, upMid, upName,
        listOf(SponsorSegmentDraft(startMs, endMs, category, actionType)), source, note,
    ).single()

    internal suspend fun saveManualSegments(
        context: Context,
        bvid: String,
        cid: Long,
        videoTitle: String,
        upMid: Long,
        upName: String,
        drafts: List<SponsorSegmentDraft>,
        source: String = SponsorSegmentSource.LOCAL_MANUAL,
        note: String = "",
    ): List<LocalSponsorSegmentRecord> = mutex.withLock {
        withContext(Dispatchers.IO) {
            val current = readUnlocked(context)
            val now = System.currentTimeMillis()
            val records = drafts.distinct().map { draft ->
                val existing = current.segments.firstOrNull { record ->
                    record.bvid == bvid &&
                        (record.cid == cid || (source == SponsorSegmentSource.LOCAL_CONFIRMED && record.cid == 0L)) &&
                        record.category == draft.category && record.actionType == draft.actionType &&
                        abs(record.startMs - draft.startMs) <= 1L && abs(record.endMs - draft.endMs) <= 1L &&
                        (source == SponsorSegmentSource.LOCAL_CONFIRMED || record.source == source) &&
                        !isSponsorSegmentSuppressed(current.suppressed, bvid, cid, record.toSponsorSegment())
                }
                existing ?: LocalSponsorSegmentRecord(
                    id = "local_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                    bvid = bvid,
                    cid = cid,
                    videoTitle = videoTitle,
                    upMid = upMid,
                    upName = upName,
                    startMs = draft.startMs.coerceAtLeast(0L),
                    endMs = draft.endMs.coerceAtLeast(0L),
                    category = draft.category,
                    actionType = draft.actionType,
                    source = source,
                    note = note.ifBlank { SponsorSegmentSource.displayLabel(source) },
                    createdAtMs = now,
                    updatedAtMs = now,
                )
            }
            val restoredFingerprints = records.mapTo(mutableSetOf()) { record ->
                buildLocalSegmentFingerprint(record.category, record.startMs, record.endMs)
            }
            val next = current.copy(
                segments = (records + current.segments).distinctBy { it.id }.take(LOCAL_SPONSOR_SEGMENT_LIMIT),
                suppressed = current.suppressed.filterNot {
                    it.bvid == bvid && (it.cid == 0L || cid == 0L || it.cid == cid) &&
                        it.fingerprint in restoredFingerprints
                },
            )
            if (next != current) writeUnlocked(context, next)
            records
        }
    }

    suspend fun confirmSegment(
        context: Context,
        bvid: String,
        cid: Long,
        videoTitle: String = "",
        upMid: Long = 0L,
        upName: String = "",
        segment: SponsorSegment,
    ): LocalSponsorSegmentRecord {
        return saveManualSegment(
            context = context,
            bvid = bvid,
            cid = cid,
            videoTitle = videoTitle,
            upMid = upMid,
            upName = upName,
            startMs = segment.startTimeMs,
            endMs = segment.endTimeMs,
            category = segment.category,
            actionType = segment.actionType,
            source = SponsorSegmentSource.LOCAL_CONFIRMED,
            note = segment.note.ifBlank { localizedString(R.string.w15_sb_user_confirmed, "用户确认有效") },
        )
    }

    suspend fun suppressOrDeleteSegment(
        context: Context,
        bvid: String,
        cid: Long,
        segment: SponsorSegment,
    ) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val current = readUnlocked(context)
            val remainingSegments = current.segments.filterNot { it.id == segment.UUID }
            writeUnlocked(
                context,
                current.copy(
                    segments = remainingSegments,
                    suppressed = current.suppressed.withSuppressedSegment(bvid, cid, segment),
                )
            )
        }
    }

    suspend fun deleteSegmentById(context: Context, segmentId: String) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val current = readUnlocked(context)
            val next = current.copy(segments = current.segments.filterNot { it.id == segmentId })
            writeUnlocked(context, next)
        }
    }

    suspend fun updateLocalSegmentCategory(
        context: Context,
        bvid: String,
        cid: Long,
        segment: SponsorSegment,
        category: String,
    ) = mutex.withLock {
        withContext(Dispatchers.IO) {
            require(category in SponsorCategory.ALL_CATEGORIES &&
                segment.actionType in sponsorBlockAllowedActionTypes(category)
            ) { localizedString(R.string.w15_sb_cat_no_action, localizedString(R.string.w15_sb_cat_no_action, "该类别不支持原片段动作")) }
            if (category == segment.category) return@withContext

            val current = readUnlocked(context)
            val savedSegment = current.segments.firstOrNull { it.id == segment.UUID }
            val now = System.currentTimeMillis()
            if (savedSegment != null) {
                val updated = current.segments.map { record ->
                    if (record.id == savedSegment.id) record.copy(category = category, updatedAtMs = now)
                    else record
                }
                writeUnlocked(context, current.copy(segments = updated))
                return@withContext
            }

            check(!isSponsorSegmentSuppressed(current.suppressed, bvid, cid, segment)) { localizedString(R.string.w15_sb_local_changed, localizedString(R.string.w15_sb_local_changed, "本地片段已发生变化")) }
            val video = LocalSponsorVideoContextCache.get(bvid, cid)
            val corrected = LocalSponsorSegmentRecord(
                id = "local_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                bvid = bvid,
                cid = cid,
                videoTitle = video?.title.orEmpty(),
                upMid = video?.upMid ?: 0L,
                upName = video?.upName.orEmpty(),
                startMs = segment.startTimeMs,
                endMs = segment.endTimeMs,
                category = category,
                actionType = segment.actionType,
                note = segment.note,
                createdAtMs = now,
                updatedAtMs = now,
            )
            writeUnlocked(
                context,
                current.copy(
                    segments = (listOf(corrected) + current.segments).take(LOCAL_SPONSOR_SEGMENT_LIMIT),
                    suppressed = current.suppressed.withSuppressedSegment(bvid, cid, segment),
                ),
            )
        }
    }

    private fun List<SuppressedSponsorSegment>.withSuppressedSegment(
        bvid: String,
        cid: Long,
        segment: SponsorSegment,
    ): List<SuppressedSponsorSegment> {
        val entry = SuppressedSponsorSegment(
            bvid = bvid,
            cid = cid,
            segmentId = segment.UUID,
            fingerprint = buildLocalSegmentFingerprint(segment.category, segment.startTimeMs, segment.endTimeMs),
            createdAtMs = System.currentTimeMillis(),
        )
        return (listOf(entry) + this)
            .distinctBy { Triple(it.bvid, it.cid, it.fingerprint) }
            .take(LOCAL_SPONSOR_SUPPRESSED_LIMIT)
    }

    suspend fun upsertUpRule(
        context: Context,
        upMid: Long,
        upName: String,
        skipIntroSeconds: Float,
        skipOutroSeconds: Float,
        enabled: Boolean = true,
    ) = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (upMid <= 0L) return@withContext
            val rule = LocalSponsorUpRule(
                upMid = upMid,
                upName = upName,
                skipIntroSeconds = skipIntroSeconds.coerceIn(0f, 300f),
                skipOutroSeconds = skipOutroSeconds.coerceIn(0f, 300f),
                enabled = enabled,
                updatedAtMs = System.currentTimeMillis(),
            )
            val current = readUnlocked(context)
            val others = current.upRules.filterNot { it.upMid == upMid }
            val nextRules = if (rule.skipIntroSeconds <= 0f && rule.skipOutroSeconds <= 0f) {
                others
            } else {
                (listOf(rule) + others).take(LOCAL_SPONSOR_UP_RULE_LIMIT)
            }
            writeUnlocked(context, current.copy(upRules = nextRules))
        }
    }

    suspend fun deleteUpRule(context: Context, upMid: Long) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val current = readUnlocked(context)
            writeUnlocked(context, current.copy(upRules = current.upRules.filterNot { it.upMid == upMid }))
        }
    }

    suspend fun isUpWhitelisted(context: Context, upMid: Long): Boolean {
        if (upMid <= 0L) return false
        val library = cachedLibrary ?: getLibrary(context)
        return library.whitelistedUps.any { it.upMid == upMid }
    }

    suspend fun setUpWhitelisted(
        context: Context,
        upMid: Long,
        upName: String = "",
        whitelisted: Boolean,
    ): Boolean = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (upMid <= 0L) return@withContext false
            val current = readUnlocked(context)
            val others = current.whitelistedUps.filterNot { it.upMid == upMid }
            val next = if (whitelisted) {
                val entry = LocalSponsorWhitelistedUp(
                    upMid = upMid,
                    upName = upName.trim(),
                    createdAtMs = System.currentTimeMillis(),
                )
                current.copy(whitelistedUps = (listOf(entry) + others).take(LOCAL_SPONSOR_WHITELIST_LIMIT))
            } else {
                current.copy(whitelistedUps = others)
            }
            if (next != current) writeUnlocked(context, next)
            whitelisted
        }
    }

    suspend fun toggleUpWhitelist(
        context: Context,
        upMid: Long,
        upName: String = "",
    ): Boolean = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (upMid <= 0L) return@withContext false
            val current = readUnlocked(context)
            val exists = current.whitelistedUps.any { it.upMid == upMid }
            val others = current.whitelistedUps.filterNot { it.upMid == upMid }
            val nextWhitelisted = !exists
            val next = if (nextWhitelisted) {
                val entry = LocalSponsorWhitelistedUp(
                    upMid = upMid,
                    upName = upName.trim(),
                    createdAtMs = System.currentTimeMillis(),
                )
                current.copy(whitelistedUps = (listOf(entry) + others).take(LOCAL_SPONSOR_WHITELIST_LIMIT))
            } else {
                current.copy(whitelistedUps = others)
            }
            writeUnlocked(context, next)
            nextWhitelisted
        }
    }

    suspend fun exportJson(context: Context): String = mutex.withLock {
        withContext(Dispatchers.IO) {
            json.encodeToString(LocalSponsorLibrary.serializer(), readUnlocked(context))
        }
    }

    suspend fun importJson(context: Context, rawJson: String): Result<Int> = mutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                val imported = json.decodeFromString(LocalSponsorLibrary.serializer(), rawJson)
                val current = readUnlocked(context)
                val (merged, addedCount) = mergeImportedLocalSponsorLibrary(current, imported)
                writeUnlocked(context, merged)
                Result.success(addedCount)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Result.failure(error)
            }
        }
    }

    suspend fun clearAll(context: Context) = mutex.withLock {
        withContext(Dispatchers.IO) {
            writeUnlocked(context, LocalSponsorLibrary())
        }
    }

    private fun readUnlocked(context: Context): LocalSponsorLibrary {
        cachedLibrary?.let { return it }
        val file = File(context.filesDir, LOCAL_SPONSOR_FILE_NAME)
        if (!file.exists()) {
            return LocalSponsorLibrary().also { cachedLibrary = it }
        }
        val parsed = runCatching {
            val bytes = AtomicFile(file).readFully()
            json.decodeFromString(LocalSponsorLibrary.serializer(), bytes.decodeToString())
        }.getOrElse { LocalSponsorLibrary() }
        cachedLibrary = parsed
        return parsed
    }

    private fun writeUnlocked(context: Context, library: LocalSponsorLibrary) {
        val file = File(context.filesDir, LOCAL_SPONSOR_FILE_NAME)
        val atomicFile = AtomicFile(file)
        val stream = atomicFile.startWrite()
        try {
            stream.write(json.encodeToString(LocalSponsorLibrary.serializer(), library).encodeToByteArray())
            atomicFile.finishWrite(stream)
            cachedLibrary = library
            notifyLibraryChanged()
        } catch (error: Throwable) {
            atomicFile.failWrite(stream)
            throw error
        }
    }
}
