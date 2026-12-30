package com.android.purebilibili.feature.settings

import android.app.Application
import com.android.purebilibili.core.ai.AiTokenUsage
import com.android.purebilibili.core.ai.containsSensitiveAiSecret
import com.android.purebilibili.core.store.AccountSessionIdentity
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private const val MAX_PERSISTED_SESSIONS = 30
private const val MAX_PERSISTED_TURNS_PER_SESSION = 24
private const val MAX_PERSISTED_ANSWER_CHARS = 12_000
private const val MAX_PERSISTED_REASONING_CHARS = 6_000

@Serializable
internal data class AssistantPersistedVideo(
    val bvid: String,
    val title: String,
    val author: String = "",
    val duration: Int = 0,
    val cover: String = "",
    val cid: Long = 0L,
    val dateLabel: String = "",
)

@Serializable
internal data class AssistantPersistedVideoCard(
    val heading: String,
    val videos: List<AssistantPersistedVideo> = emptyList(),
    val playlist: Boolean = false,
)

@Serializable
internal data class AssistantPersistedTurn(
    val id: Long,
    val question: String,
    val answer: String = "",
    val reasoning: String = "",
    val modelLabel: String = "",
    val statusName: String = AssistantStatus.COMPLETE.name,
    val truncated: Boolean = false,
    val attachedImageCount: Int = 0,
    val attachedPersonalContextLabel: String? = null,
    val loadedSkills: List<String> = emptyList(),
    val toolActivities: List<String> = emptyList(),
    val usedNativeTools: Boolean = false,
    val videoCard: AssistantPersistedVideoCard? = null,
    val hadPersonalVideoCard: Boolean = false,
    val usage: AiTokenUsage? = null,
)

@Serializable
internal data class AssistantSessionRecord(
    val id: String,
    val title: String,
    val updatedAtMs: Long,
    val pinned: Boolean = false,
    val turns: List<AssistantPersistedTurn> = emptyList(),
    val sourceVideoBvid: String? = null,
    val sourceVideoTitle: String? = null,
)

@Serializable
private data class AssistantSessionArchive(
    val version: Int = 1,
    val sessions: List<AssistantSessionRecord> = emptyList(),
)

internal fun deriveAssistantSessionTitle(firstQuestion: String): String {
    val clean = firstQuestion.trim().replace(Regex("\\s+"), " ")
    if (clean.isEmpty()) return "新对话"
    return if (clean.length <= 28) clean else clean.take(28) + "…"
}

internal fun AssistantTurn.toPersistedTurn(): AssistantPersistedTurn {
    val publicCard = videoCard?.takeUnless { it.personal }?.let { card ->
        val safeVideos = card.videos.take(10)
            .filterNot { containsSensitiveAiSecret(it.title, it.author) }
            .map { video ->
                AssistantPersistedVideo(
                    bvid = video.bvid,
                    title = video.title.take(96),
                    author = video.author.take(32),
                    duration = video.duration.coerceAtLeast(0),
                    cover = video.cover.take(256),
                    cid = video.cid,
                    dateLabel = video.dateLabel.take(32),
                )
            }
        AssistantPersistedVideoCard(
            heading = card.heading.take(64),
            videos = safeVideos,
            playlist = card.playlist,
        )
    }
    return AssistantPersistedTurn(
        id = id,
        question = question.take(2_000),
        answer = answer.take(MAX_PERSISTED_ANSWER_CHARS),
        reasoning = reasoning.take(MAX_PERSISTED_REASONING_CHARS),
        modelLabel = modelLabel.take(80),
        statusName = when (status) {
            AssistantStatus.GENERATING -> AssistantStatus.STOPPED.name
            else -> status.name
        },
        truncated = truncated,
        attachedImageCount = attachedImageCount,
        attachedPersonalContextLabel = attachedPersonalContextLabel?.take(80),
        loadedSkills = loadedSkills.take(4),
        toolActivities = toolActivities.take(12),
        usedNativeTools = usedNativeTools,
        videoCard = publicCard,
        hadPersonalVideoCard = videoCard?.personal == true || personalVideoCardOmitted,
        usage = usage,
    )
}

internal fun AssistantPersistedTurn.toLiveTurn(): AssistantTurn {
    val parsedStatus = AssistantStatus.entries.firstOrNull { it.name == statusName }
        ?.takeUnless { it == AssistantStatus.GENERATING }
        ?: AssistantStatus.COMPLETE
    val restoredCard = videoCard?.let { card ->
        AssistantVideoCard(
            heading = card.heading,
            videos = card.videos.map { video ->
                AssistantVideo(
                    bvid = video.bvid,
                    title = video.title,
                    author = video.author,
                    duration = video.duration,
                    cover = video.cover,
                    cid = video.cid,
                    dateLabel = video.dateLabel,
                )
            },
            personal = false,
            playlist = card.playlist,
        )
    }
    return AssistantTurn(
        id = id,
        question = question,
        answer = answer,
        status = parsedStatus,
        truncated = truncated,
        reasoning = reasoning,
        modelLabel = modelLabel,
        attachedImageCount = attachedImageCount,
        attachedPersonalContextLabel = attachedPersonalContextLabel,
        toolActivities = toolActivities,
        loadedSkills = loadedSkills,
        videoCard = restoredCard,
        personalVideoCardOmitted = hadPersonalVideoCard && restoredCard == null,
        usedNativeTools = usedNativeTools,
        usage = usage,
    )
}

internal fun sortAssistantSessions(sessions: List<AssistantSessionRecord>): List<AssistantSessionRecord> =
    sessions.sortedWith(
        compareByDescending<AssistantSessionRecord> { it.pinned }
            .thenByDescending { it.updatedAtMs }
    )

internal fun sanitizeSessionForPersistence(session: AssistantSessionRecord): AssistantSessionRecord? {
    val safeTurns = session.turns
        .filter { turn ->
            turn.question.isNotBlank() &&
                !containsSensitiveAiSecret(turn.question, turn.answer, turn.reasoning)
        }
        .takeLast(MAX_PERSISTED_TURNS_PER_SESSION)
    if (safeTurns.isEmpty()) return null
    val title = session.title.trim().take(48).ifEmpty { deriveAssistantSessionTitle(safeTurns.first().question) }
    return session.copy(title = title, turns = safeTurns)
}

/**
 * 按账号身份严格隔离的 BiliPai AI 本地多会话持久化仓库（IO 线程原子写入，不存密钥与原始图片）。
 */
internal class SettingsAssistantHistoryStore(private val identity: AccountSessionIdentity) {

    companion object {
        private val ioMutex = Mutex()
        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
        private val _archiveRevision = MutableStateFlow(0L)
        val archiveRevision: StateFlow<Long> = _archiveRevision.asStateFlow()
    }

    private fun storageFile(context: Application): File {
        val dir = File(context.filesDir, "ai_history")
        if (!dir.exists()) dir.mkdirs()
        val scope = identity.mid?.toString() ?: "guest"
        val safeScope = scope.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(dir, "sessions_$safeScope.json")
    }

    private fun readArchiveLocked(file: File): List<AssistantSessionRecord> {
        if (!file.isFile) return emptyList()
        val raw = runCatching { file.readText(Charsets.UTF_8) }.getOrNull().orEmpty()
        if (raw.isBlank()) return emptyList()
        val parsed = runCatching { json.decodeFromString<AssistantSessionArchive>(raw) }.getOrNull()
            ?: return emptyList()
        return sortAssistantSessions(parsed.sessions).take(MAX_PERSISTED_SESSIONS)
    }

    private fun writeArchiveLocked(file: File, sessions: List<AssistantSessionRecord>) {
        val sorted = sortAssistantSessions(sessions).take(MAX_PERSISTED_SESSIONS)
        val payload = json.encodeToString(AssistantSessionArchive(version = 1, sessions = sorted))
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(payload, Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(payload, Charsets.UTF_8)
            tmp.delete()
        }
        _archiveRevision.update { it + 1L }
    }

    suspend fun loadSessions(context: Application): List<AssistantSessionRecord> = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            readArchiveLocked(storageFile(context))
        }
    }

    suspend fun upsertSession(
        context: Application,
        sessionId: String?,
        turns: List<AssistantTurn>,
        nowMs: Long = System.currentTimeMillis(),
    ): Pair<String, List<AssistantSessionRecord>>? {
        val persistedTurns = turns
            .filter { it.status != AssistantStatus.GENERATING }
            .map { it.toPersistedTurn() }
        return upsertPersistedSession(
            context = context,
            sessionId = sessionId,
            title = null,
            turns = persistedTurns,
            nowMs = nowMs,
        )
    }

    suspend fun upsertPersistedSession(
        context: Application,
        sessionId: String?,
        title: String?,
        turns: List<AssistantPersistedTurn>,
        sourceVideoBvid: String? = null,
        sourceVideoTitle: String? = null,
        nowMs: Long = System.currentTimeMillis(),
    ): Pair<String, List<AssistantSessionRecord>>? = withContext(Dispatchers.IO) {
        if (turns.isEmpty()) return@withContext null

        ioMutex.withLock {
            val file = storageFile(context)
            val existing = readArchiveLocked(file).toMutableList()
            val resolvedId = sessionId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
            val prev = existing.firstOrNull { it.id == resolvedId }
            val resolvedTitle = prev?.title?.takeIf { it.isNotBlank() }
                ?: title?.trim()?.takeIf { it.isNotBlank() }
                ?: deriveAssistantSessionTitle(turns.first().question)
            val candidate = AssistantSessionRecord(
                id = resolvedId,
                title = resolvedTitle,
                updatedAtMs = nowMs,
                pinned = prev?.pinned == true,
                turns = turns,
                sourceVideoBvid = sourceVideoBvid?.takeIf { it.isNotBlank() } ?: prev?.sourceVideoBvid,
                sourceVideoTitle = sourceVideoTitle?.take(80)?.takeIf { it.isNotBlank() } ?: prev?.sourceVideoTitle,
            )
            val sanitized = sanitizeSessionForPersistence(candidate) ?: return@withLock null
            existing.removeAll { it.id == resolvedId }
            existing.add(0, sanitized)
            val sorted = sortAssistantSessions(existing).take(MAX_PERSISTED_SESSIONS)
            writeArchiveLocked(file, sorted)
            resolvedId to sorted
        }
    }

    suspend fun renameSession(
        context: Application,
        sessionId: String,
        newTitle: String,
    ): List<AssistantSessionRecord> = withContext(Dispatchers.IO) {
        val trimmed = newTitle.trim().take(48)
        ioMutex.withLock {
            val file = storageFile(context)
            val current = readArchiveLocked(file)
            if (trimmed.isEmpty()) return@withLock current
            val updated = current.map { s -> if (s.id == sessionId) s.copy(title = trimmed) else s }
            writeArchiveLocked(file, updated)
            sortAssistantSessions(updated)
        }
    }

    suspend fun togglePinSession(
        context: Application,
        sessionId: String,
    ): List<AssistantSessionRecord> = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val file = storageFile(context)
            val updated = readArchiveLocked(file).map { s ->
                if (s.id == sessionId) s.copy(pinned = !s.pinned) else s
            }
            val sorted = sortAssistantSessions(updated)
            writeArchiveLocked(file, sorted)
            sorted
        }
    }

    suspend fun deleteSession(
        context: Application,
        sessionId: String,
    ): List<AssistantSessionRecord> = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val file = storageFile(context)
            val updated = readArchiveLocked(file).filterNot { it.id == sessionId }
            writeArchiveLocked(file, updated)
            sortAssistantSessions(updated)
        }
    }
}
