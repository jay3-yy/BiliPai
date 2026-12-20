package com.android.purebilibili.data.repository.dualengine

import com.android.purebilibili.data.model.response.ReplyItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.LinkedHashMap
import java.util.concurrent.ConcurrentHashMap

fun interface DualEngineAiScorer {
    fun scoreBatch(texts: List<String>): FloatArray?
}

data class DualEngineGrayComment(
    val rpid: Long,
    val fingerprint: String,
    val meta: CommentMeta,
    val evaluation: DualEngineEvaluation,
)

/**
 * Process-wide cache of local-model probabilities. UI projection reads this cache and never
 * waits on ONNX; repository loading may score a batch on a background dispatcher.
 */
object DualEngineAiStore {
    internal const val MAX_CACHE_ENTRIES = 2048
    private const val MAX_PENDING_ENTRIES = 512

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutex = Mutex()
    private val cacheLock = Any()
    private val probabilities = object : LinkedHashMap<String, Float>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Float>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }
    private val pending = ConcurrentHashMap<String, DualEngineGrayComment>()
    private val mutableRevision = MutableStateFlow(0)
    val revision = mutableRevision.asStateFlow()

    @Volatile
    var scorer: DualEngineAiScorer? = null

    @Volatile
    var readyChecker: () -> Boolean = { scorer != null }

    @Volatile
    var activeConfig: DualEngineFilterConfig = DualEngineFilterConfig()

    fun isReady(): Boolean = readyChecker() && scorer != null

    fun fingerprint(reply: ReplyItem): String =
        "${reply.rpid}|${reply.dualEngineAuthorMid()}|${reply.member.uname}|${reply.content.message}|${reply.like}|${reply.member.levelInfo.currentLevel}"

    fun cachedProbability(fingerprint: String): Float? = synchronized(cacheLock) {
        probabilities[fingerprint]
    }

    fun cachedBlocked(fingerprint: String, threshold: Float = activeConfig.normalized().aiThreshold): Boolean? {
        val probability = cachedProbability(fingerprint) ?: return null
        return probability >= DualEngineFilterConfig.clampAiThreshold(threshold)
    }

    internal fun cacheSizeForTest(): Int = synchronized(cacheLock) { probabilities.size }

    fun clear() {
        synchronized(cacheLock) { probabilities.clear() }
        pending.clear()
        bump()
    }

    fun enqueue(comments: List<DualEngineGrayComment>, config: DualEngineFilterConfig = activeConfig) {
        if (comments.isEmpty() || !isReady()) return
        activeConfig = config.normalized()
        var added = false
        for (comment in comments) {
            if (pending.size >= MAX_PENDING_ENTRIES) break
            if (cachedProbability(comment.fingerprint) != null) continue
            if (pending.putIfAbsent(comment.fingerprint, comment) == null) added = true
        }
        if (added) scope.launch { drainPending() }
    }

    fun evaluateBlocking(comments: List<DualEngineGrayComment>, config: DualEngineFilterConfig = activeConfig) {
        if (comments.isEmpty() || !isReady()) return
        activeConfig = config.normalized()
        scoreAndStore(comments, activeConfig)
    }

    private suspend fun drainPending() {
        mutex.withLock {
            val batch = pending.values.toList()
            pending.clear()
            if (batch.isNotEmpty()) scoreAndStore(batch, activeConfig)
        }
    }

    private fun scoreAndStore(comments: List<DualEngineGrayComment>, config: DualEngineFilterConfig) {
        val active = scorer ?: return
        val inputs = comments.map { CommentFilterEngine.formatAiInput(it.meta) }
        val probs = runCatching { active.scoreBatch(inputs) }.getOrNull() ?: return
        if (probs.size != comments.size) return
        var changed = false
        synchronized(cacheLock) {
            comments.forEachIndexed { index, comment ->
                val decided = CommentFilterEngine.applyAiProbability(
                    comment.evaluation,
                    comment.meta,
                    probs[index],
                    config,
                )
                val fused = decided.aiProbability ?: probs[index]
                val previous = probabilities.put(comment.fingerprint, fused)
                if (previous != fused) changed = true
            }
        }
        if (changed) bump()
    }

    private fun bump() {
        mutableRevision.update { it + 1 }
    }
}
