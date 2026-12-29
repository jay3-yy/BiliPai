package com.android.purebilibili.feature.video.companion

import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.store.ContentFilterScope
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.danmaku.parser.DanmakuProto
import com.android.purebilibili.data.repository.CommentReadException
import com.android.purebilibili.data.repository.CommentRepository
import com.android.purebilibili.data.repository.DanmakuContentRepository
import com.android.purebilibili.data.repository.DanmakuRepository
import com.android.purebilibili.data.repository.OnDemandRequestCache
import com.android.purebilibili.data.repository.ReplyContentFilter
import com.android.purebilibili.data.repository.videoMetadataAccountScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

private const val MAX_CONCURRENT_INSIGHT_SEGMENTS = 4

private data class InsightRequest(
    val kind: CompanionInsightKind,
    val target: CompanionInsightTarget,
    val durationMs: Long,
    val upMid: Long,
    val anchorMs: Long?,
)

private val insightRequests = OnDemandRequestCache<InsightRequest, CompanionInsight>(
    maxEntries = 2, maxAgeMs = 0L,
)

private suspend fun CompanionInsightTarget.checkSession() {
    currentCoroutineContext().ensureActive()
    if (generation != TokenManager.accountIdentity.value.generation || accountScope != videoMetadataAccountScope()) {
        throw CancellationException("Companion account changed")
    }
}

internal suspend fun loadCompanionInsight(
    pending: CompanionInsight,
    snapshot: VideoCompanionPlaybackSnapshot,
): CompanionInsight {
    val request = InsightRequest(pending.kind, pending.target, snapshot.durationMs, snapshot.upMid, pending.anchorMs)
    return insightRequests.getOrLoad(request) {
        withContext(Dispatchers.Default) {
            pending.target.checkSession()
            when (pending.kind) {
                CompanionInsightKind.MEMES -> loadMemeSample(pending)
                CompanionInsightKind.COMPARE, CompanionInsightKind.COMMENTS -> loadCommentSample(pending, request.upMid)
                CompanionInsightKind.PEAKS -> loadDanmakuPeaks(
                    pending = pending,
                    videoDurationMs = request.durationMs,
                    analysisDurationMs = pending.anchorMs ?: request.durationMs,
                )
            }
        }
    }
}

private suspend fun loadCommentSample(pending: CompanionInsight, upMid: Long): CompanionInsight = coroutineScope {
    val aid = pending.target.aid
    if (aid <= 0) return@coroutineScope pending.copy(notice = "当前视频没有可用的评论区。")
    val hotDeferred = async { CommentRepository.getComments(aid = aid, page = 1, mode = 3) }
    val latestDeferred = if (pending.kind == CompanionInsightKind.COMPARE) {
        async { CommentRepository.getComments(aid = aid, page = 1, mode = 2) }
    } else {
        null
    }
    val hotResult = hotDeferred.await()
    val data = try {
        hotResult.getOrThrow()
    } catch (error: CommentReadException) {
        latestDeferred?.cancel()
        if (error.commentInputBlocked) return@coroutineScope pending.copy(notice = "评论区已关闭或限制访问。")
        throw error
    } catch (error: Throwable) {
        latestDeferred?.cancel()
        throw error
    }
    pending.target.checkSession()
    val replies = (data.collectTopReplies() + data.hots.orEmpty() + data.replies.orEmpty())
        .filter { !it.invisible && (it.oid == 0L || it.oid == aid) }
        .distinctBy { it.rpid }
    val rules = ContentFilterRules.commentSnapshots.first()
    val filtered = ReplyContentFilter(rules, replies.asSequence(), upMid).filter(replies)
    val excerpts = companionCommentExcerpts(filtered)
    if (latestDeferred != null) {
        val latest = latestDeferred.await()
        latest.exceptionOrNull()?.let {
            if (it is CancellationException) throw it
            if (it is CommentReadException && it.commentInputBlocked) {
                return@coroutineScope pending.copy(notice = "评论区已关闭或限制访问。")
            }
        }
        pending.target.checkSession()
        val recent = latest.getOrNull()?.replies.orEmpty()
            .filter { !it.invisible && (it.oid == 0L || it.oid == aid) }.distinctBy { it.rpid }
        val visible = ReplyContentFilter(rules, recent.asSequence(), upMid).filter(recent)
        val sample = comparisonSample(excerpts, companionCommentExcerpts(visible))
        val scope = when {
            latest.isFailure -> "最新加载失败，仅热评"
            excerpts.isEmpty() -> "仅最新"
            sample.size <= minOf(10, excerpts.size) -> "最新无新增样本，仅热评"
            else -> "热评与最新首页"
        }
        if (sample.isNotEmpty()) return@coroutineScope pending.copy(comments = sample, sampleScope = scope)
        if (latest.isFailure) return@coroutineScope pending.copy(notice = "最新评论读取失败，暂无可用样本。")
    }
    when {
        replies.isEmpty() -> pending.copy(notice = "暂时没有可读取的评论。")
        excerpts.isEmpty() -> pending.copy(notice = "过滤后没有可供总结的文字评论。")
        else -> pending.copy(comments = excerpts)
    }
}

private data class ParsedPeakSegment(
    val disabled: Boolean = false,
    val loaded: Boolean = false,
    val coveredMs: Long = 0L,
    val counts: Map<Long, Int> = emptyMap(),
)

private suspend fun loadDanmakuPeaks(
    pending: CompanionInsight,
    videoDurationMs: Long,
    analysisDurationMs: Long,
): CompanionInsight {
    if (videoDurationMs <= 0L) return pending.copy(notice = "尚未获取当前分 P 时长，请在播放就绪后重试。")
    if (pending.anchorMs != null && pending.anchorMs <= 0L) {
        return pending.copy(notice = "请先播放一段，再分析已看部分的弹幕。")
    }
    val durationMs = minOf(videoDurationMs, analysisDurationMs)
    if (durationMs <= 0L) return pending.copy(notice = "尚未获取当前分 P 时长，请在播放就绪后重试。")
    val cid = pending.target.cid
    val disabled = "该视频已关闭弹幕。"
    if (DanmakuRepository.isDanmakuServerDisabled(cid)) return pending.copy(notice = disabled)
    val total = DanmakuContentRepository.resolveSegmentCount(durationMs, null)
    val segmentMs = DanmakuContentRepository.DANMAKU_SEGMENT_DURATION_MS
    val semaphore = Semaphore(MAX_CONCURRENT_INSIGHT_SEGMENTS)
    val segmentResults = coroutineScope {
        companionSegmentIndices(total).map { index ->
            async {
                semaphore.withPermit {
                    pending.target.checkSession()
                    val bytes = DanmakuRepository.getDanmakuSegment(cid, index) ?: return@withPermit ParsedPeakSegment()
                    pending.target.checkSession()
                    val reply = DanmakuProto.parseReply(bytes)
                    if (reply.state == 1) {
                        DanmakuRepository.markDanmakuServerDisabled(cid)
                        return@withPermit ParsedPeakSegment(disabled = true)
                    }
                    if (reply.parseFailed) return@withPermit ParsedPeakSegment()
                    val start = (index - 1) * segmentMs
                    val end = minOf(start + segmentMs, durationMs)
                    val localCounts = mutableMapOf<Long, Int>()
                    for (item in reply.elems) {
                        val ms = item.progress.toLong()
                        if (ms !in start until end || item.mode !in 1..6 || item.content.isBlank()) continue
                        val second = ms / 1000L
                        localCounts[second] = (localCounts[second] ?: 0) + 1
                    }
                    ParsedPeakSegment(loaded = true, coveredMs = end - start, counts = localCounts)
                }
            }
        }.awaitAll()
    }
    pending.target.checkSession()
    if (segmentResults.any { it.disabled }) return pending.copy(notice = disabled)
    val counts = mutableMapOf<Long, Int>()
    var loaded = 0
    var coveredMs = 0L
    for (segment in segmentResults) {
        if (!segment.loaded) continue
        loaded++
        coveredMs += segment.coveredMs
        for ((second, count) in segment.counts) {
            counts[second] = (counts[second] ?: 0) + count
        }
    }
    val peaks = companionDanmakuPeaks(counts, (coveredMs + 999) / 1000)
    val notice = when {
        loaded == 0 -> "弹幕分段读取失败，请稍后重试。"
        counts.isEmpty() -> "已读取 $loaded/$total 段，未发现普通弹幕。"
        peaks.isEmpty() -> "已读取 $loaded/$total 段，未发现明显的弹幕高峰。"
        else -> null
    }
    return pending.copy(peaks = peaks, loadedSegments = loaded, totalSegments = total, notice = notice)
}

private suspend fun loadMemeSample(pending: CompanionInsight): CompanionInsight {
    val cid = pending.target.cid
    val end = requireNotNull(pending.anchorMs)
    if (end <= 0L) return pending.copy(notice = "请先播放一段，再解读当前片段的弹幕梗。")
    val disabled = "该视频已关闭弹幕。"
    if (DanmakuRepository.isDanmakuServerDisabled(cid)) return pending.copy(notice = disabled)
    val segment = DanmakuContentRepository.DANMAKU_SEGMENT_DURATION_MS
    val indices = ((pending.memeStartMs / segment + 1).toInt()..(end / segment + 1).toInt()).toList()
    val rules = ContentFilterRules.current.filterNotNull().first()
    val rawSegments = coroutineScope {
        indices.map { index ->
            async {
                pending.target.checkSession()
                index to DanmakuRepository.getDanmakuSegment(cid, index)
            }
        }.awaitAll()
    }
    val counts = linkedMapOf<String, Int>()
    var loaded = 0
    for ((index, bytes) in rawSegments) {
        if (bytes == null) continue
        pending.target.checkSession()
        val reply = DanmakuProto.parseReply(bytes)
        if (reply.state == 1) {
            DanmakuRepository.markDanmakuServerDisabled(cid)
            return pending.copy(notice = disabled)
        }
        if (reply.parseFailed) continue
        loaded++
        for (item in reply.elems) {
            val ms = item.progress.toLong()
            if (item.mode !in 1..6 || ms !in pending.memeStartMs..end || ms / segment + 1 != index.toLong()) continue
            if (rules.blocksText(item.content, ContentFilterScope.DANMAKU)) continue
            val text = cleanCommunityText(item.content)?.take(64) ?: continue
            counts[text] = (counts[text] ?: 0) + 1
        }
    }
    pending.target.checkSession()
    if (loaded == 0) return pending.copy(notice = "未能读取当前片段的弹幕，请重试。")
    if (counts.isEmpty()) return pending.copy(notice = "这段时间没有可用弹幕。可播放到出现弹幕的位置再试。")
    val lines = counts.entries.sortedByDescending { it.value }.take(12).map { "${it.value} 次 · ${it.key}" }
    return pending.copy(sayings = lines, sampleScope = "读取 $loaded/${indices.size} 段")
}
