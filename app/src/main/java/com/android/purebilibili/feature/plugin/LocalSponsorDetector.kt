package com.android.purebilibili.feature.plugin

import android.content.Context
import android.os.SystemClock
import com.android.purebilibili.core.subtitle.SubtitleCue
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.danmaku.parser.DanmakuParser
import com.android.purebilibili.data.model.response.AiSummaryData
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.data.model.response.SponsorActionType
import com.android.purebilibili.data.model.response.SponsorCategory
import com.android.purebilibili.data.model.response.SponsorSegment
import com.android.purebilibili.data.model.response.SponsorSegmentSource
import com.android.purebilibili.data.model.response.ViewPoint
import com.android.purebilibili.data.repository.CommentRepository
import com.android.purebilibili.data.repository.DanmakuContentRepository
import com.android.purebilibili.data.repository.SubtitleContentRepository
import com.android.purebilibili.data.repository.VideoRepository
import com.android.purebilibili.data.repository.diagnoseAiSummaryResponse
import com.android.purebilibili.data.repository.AiSummaryFetchStatus
import com.android.purebilibili.feature.video.ui.components.resolveDanmakuTimestampJumpMs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

private const val TAG = "LocalSponsorDetector"

data class LocalDanmakuCue(
    val timeMs: Long,
    val text: String,
)

data class LocalSponsorVideoContext(
    val bvid: String,
    val cid: Long,
    val aid: Long = 0L,
    val title: String = "",
    val upMid: Long = 0L,
    val upName: String = "",
    val durationSeconds: Float = 0f,
    val isFirstPart: Boolean? = null,
    val viewPoints: List<ViewPoint>? = null,
    val aiSummary: AiSummaryData? = null,
)

internal object LocalSponsorVideoContextCache {
    private const val MAX_ENTRIES = 16
    private data class VideoKey(val bvid: String, val cid: Long, val account: AccountSessionIdentity)

    private val cache = object : LinkedHashMap<VideoKey, LocalSponsorVideoContext>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<VideoKey, LocalSponsorVideoContext>?): Boolean {
            return size > MAX_ENTRIES
        }
    }

    fun publish(
        context: LocalSponsorVideoContext,
        account: AccountSessionIdentity = TokenManager.accountIdentity.value,
    ) {
        if (context.bvid.isBlank() || context.cid <= 0L || account != TokenManager.accountIdentity.value) return
        synchronized(cache) {
            val key = VideoKey(context.bvid, context.cid, account)
            val prev = cache[key]
            cache[key] = if (prev == null) {
                context
            } else {
                LocalSponsorVideoContext(
                    bvid = context.bvid,
                    cid = context.cid,
                    aid = if (context.aid > 0L) context.aid else prev.aid,
                    title = context.title.ifBlank { prev.title },
                    upMid = if (context.upMid > 0L) context.upMid else prev.upMid,
                    upName = context.upName.ifBlank { prev.upName },
                    durationSeconds = if (context.durationSeconds > 0f) context.durationSeconds else prev.durationSeconds,
                    isFirstPart = context.isFirstPart ?: prev.isFirstPart,
                    viewPoints = context.viewPoints ?: prev.viewPoints,
                    aiSummary = context.aiSummary ?: prev.aiSummary,
                )
            }
        }
    }

    fun get(
        bvid: String,
        cid: Long,
        account: AccountSessionIdentity = TokenManager.accountIdentity.value,
    ): LocalSponsorVideoContext? = synchronized(cache) {
        cache[VideoKey(bvid, cid, account)]
    }

    fun clear() {
        synchronized(cache) { cache.clear() }
    }
}

// ICU treats [ followed by : as the start of a Unicode property set.
private val TIMESTAMP_TOKEN_REGEX = Regex("(?<![\\d:])(\\d{1,3})[：:](\\d{2})(?:[：:](\\d{2}))?(?![\\d:])")
private val RANGE_SEPARATOR_REGEX = Regex(
    "(?<![\\d:])(\\d{1,3})[：:](\\d{2})(?:[：:](\\d{2}))?\\s*(?:-|~|～|—|–|至|到|->|→)\\s*(\\d{1,3})[：:](\\d{2})(?:[：:](\\d{2}))?(?![\\d:])"
)

private val SPONSOR_LABEL_REGEX = Regex(
    "(?i)(恰饭|硬广|软广|商单|金主|赞助|商业推广|品牌合作|广告时间|推广时间|好物推荐|带货|sponsor|paid\\s*promotion|ad\\s*break)"
)
private val SHORT_SPONSOR_LABEL_REGEX = Regex("(?i)(广告|推广)")
private val INTRO_LABEL_REGEX = Regex("(?i)(片头|片头动画|开场动画|开场白|前情提要|intro|opening|\\bop\\b)")
private val OUTRO_LABEL_REGEX = Regex("(?i)(片尾|片尾动画|结束画面|鸣谢|致谢|尾声|outro|ending|\\bed\\b)")
private val INTERACTION_LABEL_REGEX = Regex("(一键三连|求三连|求关注|求点赞|互动提醒|三连提示)")
private val PREVIEW_LABEL_REGEX = Regex("(下期预告|本集预告|前情回顾|内容回顾|精彩回顾)")

private val PINNED_CAMPAIGN_LINK_REGEX = Regex("""https?://b23\.tv/cm-[A-Za-z0-9_-]+(?=[\s，。]|$)""")
private val CAMPAIGN_PRODUCT_REGEX = Regex("""(?:打开|下载|使用|试试)\s*[「『“]?([\p{L}\p{N}]{2,12})(?=[\s，。！？、,」』”]|$)""")

private val COMMENT_JUMP_KEYWORD_REGEX = Regex("(空降|指路|正片|跳过|恰饭|广告|商单|片头|片尾|回来)")
private val COMMENT_INTRO_CONTEXT_REGEX = Regex("(?i)(片头|op|开场|前戏|正片|废话|片头曲)")
private val COMMENT_SPONSOR_CONTEXT_REGEX = Regex("(?i)(恰饭|广告|商单|推广|赞助|金主|硬广|软广)")
private val COMMENT_OUTRO_CONTEXT_REGEX = Regex("(?i)(片尾|ed|鸣谢|三连|结尾)")

private val SUBTITLE_SPONSOR_OPENER_REGEX = Regex(
    "(本期视频由|本视频由|感谢.{0,12}(赞助|支持|金主|爸爸)|本[期集].{0,5}(商业合作|品牌合作)|本[期集]的赞助商|本[期集].{0,8}(由|为).{0,12}(赞助|冠名)|插播一条|先给大家安利|先向大家推荐|分享一个好物|来聊聊.{0,8}这款)"
)
private val SUBTITLE_SPONSOR_BODY_REGEX = Regex(
    "(评论区置顶|置顶链接|下方链接|点击链接|小程序|领券|优惠券|专属优惠|优惠码|专属链接|活动链接|折扣|限时|下单|旗舰店|补贴|好物|性价比|官网|京东|淘宝|天猫|拼多多)"
)
private val SUBTITLE_RETURN_REGEX = Regex(
    "(言归正传|回到正题|回归正题|回到(视频|本期|这期)主题|话不多说|下面正式开始|进入正题|继续正片|我们继续|接着说|接着往下)"
)
private val SUBTITLE_INTERACTION_REGEX = Regex(
    "(一键三连|点赞投币收藏|点赞收藏|关注.{0,6}不迷路|记得点个关注|长按点赞)"
)
private val SUBTITLE_OUTRO_REGEX = Regex(
    "(下期再见|我们下期|感谢大家.{0,4}观看|谢谢观看|拜拜|下期见)"
)

private val DANMAKU_AD_START_REGEX = Regex("(恰饭|硬广|软广|商单|金主|广告时间|防不胜防|猝不及防|来了来了|开始恰饭)")
private val DANMAKU_AD_END_REGEX = Regex("(欢迎回来|空降成功|感谢指路|恰完了|正片开始|广告结束)")
private val DANMAKU_JUMP_HINT_REGEX = Regex("(空降|指路|正片|回来|跳过|恰完)")

internal fun parseSponsorTimestampSeconds(
    first: String,
    second: String,
    third: String?,
): Float? {
    val a = first.toIntOrNull() ?: return null
    val b = second.toIntOrNull() ?: return null
    val c = third?.takeIf { it.isNotEmpty() }?.toIntOrNull()
    return if (c == null) {
        if (b in 0..59) (a * 60 + b).toFloat() else null
    } else {
        if (b in 0..59 && c in 0..59) (a * 3600 + b * 60 + c).toFloat() else null
    }
}

internal fun classifyLocalSponsorLabel(
    text: String,
    startSec: Float,
    durationSec: Float,
    strictShortKeywords: Boolean = true,
): String? {
    val normalized = text.trim()
    if (normalized.isBlank()) return null

    if (SPONSOR_LABEL_REGEX.containsMatchIn(normalized)) return SponsorCategory.SPONSOR
    if (!strictShortKeywords && SHORT_SPONSOR_LABEL_REGEX.containsMatchIn(normalized)) {
        return SponsorCategory.SPONSOR
    }
    if (strictShortKeywords && SHORT_SPONSOR_LABEL_REGEX.containsMatchIn(normalized) && normalized.length <= 16) {
        return SponsorCategory.SPONSOR
    }
    if (INTERACTION_LABEL_REGEX.containsMatchIn(normalized)) return SponsorCategory.INTERACTION
    if (PREVIEW_LABEL_REGEX.containsMatchIn(normalized)) return SponsorCategory.PREVIEW

    val nearStart = durationSec <= 0f || startSec <= max(240f, durationSec * 0.35f)
    if (nearStart && INTRO_LABEL_REGEX.containsMatchIn(normalized)) {
        return SponsorCategory.INTRO
    }
    val nearEnd = durationSec <= 0f || startSec >= durationSec * 0.55f
    if (nearEnd && OUTRO_LABEL_REGEX.containsMatchIn(normalized)) {
        return SponsorCategory.OUTRO
    }
    return null
}

internal fun detectSponsorSegmentsFromViewPoints(
    viewPoints: List<ViewPoint>,
    videoDurationSeconds: Float = 0f,
): List<SponsorSegment> {
    if (viewPoints.isEmpty()) return emptyList()
    val effectiveDuration = if (videoDurationSeconds > 0f) {
        videoDurationSeconds
    } else {
        viewPoints.maxOfOrNull { it.to.toFloat() } ?: 0f
    }
    return viewPoints.mapIndexedNotNull { index, vp ->
        val start = vp.from.toFloat().coerceAtLeast(0f)
        val end = vp.to.toFloat()
        if (end <= start + 1f) return@mapIndexedNotNull null
        val category = classifyLocalSponsorLabel(
            text = vp.content,
            startSec = start,
            durationSec = effectiveDuration,
            strictShortKeywords = true,
        ) ?: return@mapIndexedNotNull null
        val ch = vp.content.trim().take(28)
        SponsorSegment(
            segment = listOf(start, end),
            UUID = "local_chapter_${index}_${vp.from}_${vp.to}",
            category = category,
            actionType = SponsorActionType.SKIP,
            locked = 0,
            votes = 1,
            videoDuration = effectiveDuration,
            source = SponsorSegmentSource.LOCAL_CHAPTER,
            // A chapter title alone cannot establish that the whole interval is skippable.
            confidence = 0.72f,
            note = localizedString(R.string.w15_sb_note_chapter_fmt, "章节: $ch", ch),
        )
    }
}

internal fun detectSponsorSegmentsFromAiSummary(
    aiSummary: AiSummaryData?,
    videoDurationSeconds: Float = 0f,
): List<SponsorSegment> {
    val result = aiSummary?.modelResult ?: return emptyList()
    data class TimelinePoint(val sec: Float, val title: String)

    val points = buildList {
        result.outline.forEach { outline ->
            if (outline.partOutline.isNotEmpty()) {
                outline.partOutline.forEach { part ->
                    add(TimelinePoint(part.timestamp.toFloat(), part.content.ifBlank { outline.title }))
                }
            } else {
                add(TimelinePoint(outline.timestamp.toFloat(), outline.title))
            }
        }
    }
        .filter { it.sec >= 0f && it.title.isNotBlank() }
        .sortedBy { it.sec }
        .distinctBy { it.sec.toLong() to it.title }

    if (points.isEmpty()) return emptyList()
    val effectiveDuration = if (videoDurationSeconds > 0f) {
        videoDurationSeconds
    } else {
        (points.last().sec + 20f)
    }

    return points.mapIndexedNotNull { index, point ->
        val nextSec = points.getOrNull(index + 1)?.sec ?: effectiveDuration
        val endSec = min(nextSec, effectiveDuration)
        val length = endSec - point.sec
        if (length < 5f) return@mapIndexedNotNull null

        val category = classifyLocalSponsorLabel(
            text = point.title,
            startSec = point.sec,
            durationSec = effectiveDuration,
            strictShortKeywords = true,
        ) ?: return@mapIndexedNotNull null

        // Avoid skipping excessively long sections from coarse AI summaries unless it's outro.
        if (category != SponsorCategory.OUTRO && length > 210f) return@mapIndexedNotNull null

        val pt = point.title.trim().take(28)
        SponsorSegment(
            segment = listOf(point.sec, endSec),
            UUID = "local_ai_${index}_${point.sec.toLong()}_${endSec.toLong()}",
            category = category,
            actionType = SponsorActionType.SKIP,
            locked = 0,
            votes = 1,
            videoDuration = effectiveDuration,
            source = SponsorSegmentSource.LOCAL_AI_SUMMARY,
            confidence = 0.85f,
            note = localizedString(R.string.w15_sb_note_ai_fmt, "AI总结: $pt", pt),
        )
    }
}

internal data class LocalCommentJumpHint(
    val targetSec: Float,
    val likes: Int,
    val isTop: Boolean,
    val categoryHint: String?,
    val snippet: String,
)

internal data class CommentDetectionOutput(
    val segments: List<SponsorSegment>,
    val jumpHints: List<LocalCommentJumpHint>,
)

internal fun detectSponsorSegmentsFromCommentsDetailed(
    replies: List<ReplyItem>,
    topReplies: List<ReplyItem> = emptyList(),
    videoDurationSeconds: Float = 0f,
): CommentDetectionOutput {
    val allReplies = (topReplies + replies).distinctBy { it.rpid.takeIf { id -> id != 0L } ?: it.hashCode().toLong() }
    if (allReplies.isEmpty()) return CommentDetectionOutput(emptyList(), emptyList())

    val topIds = topReplies.map { it.rpid }.toSet()
    val segments = mutableListOf<SponsorSegment>()
    val singleHints = mutableListOf<LocalCommentJumpHint>()

    for (reply in allReplies) {
        val message = reply.content.message.trim()
        if (message.isBlank()) continue
        val isTop = reply.rpid in topIds || reply.upAction?.like == true
        val lines = message.lines().map { it.trim() }.filter { it.isNotBlank() }

        for (line in lines) {
            if (!COMMENT_JUMP_KEYWORD_REGEX.containsMatchIn(line) && !RANGE_SEPARATOR_REGEX.containsMatchIn(line)) {
                continue
            }
            val rangeMatches = RANGE_SEPARATOR_REGEX.findAll(line).toList()
            if (rangeMatches.isNotEmpty()) {
                for (match in rangeMatches) {
                    val startSec = parseSponsorTimestampSeconds(
                        match.groupValues[1],
                        match.groupValues[2],
                        match.groupValues[3],
                    ) ?: continue
                    val endSec = parseSponsorTimestampSeconds(
                        match.groupValues[4],
                        match.groupValues[5],
                        match.groupValues[6],
                    ) ?: continue
                    if (endSec <= startSec + 3f) continue
                    if (videoDurationSeconds > 0f && endSec > videoDurationSeconds + 2f) continue

                    val category = classifyLocalSponsorLabel(
                        text = line,
                        startSec = startSec,
                        durationSec = videoDurationSeconds,
                        strictShortKeywords = false,
                    ) ?: if (COMMENT_INTRO_CONTEXT_REGEX.containsMatchIn(line) && startSec <= 30f) {
                        SponsorCategory.INTRO
                    } else if (COMMENT_SPONSOR_CONTEXT_REGEX.containsMatchIn(line) || line.contains("跳过")) {
                        SponsorCategory.SPONSOR
                    } else {
                        continue
                    }

                    val clampedEnd = if (videoDurationSeconds > 0f) min(endSec, videoDurationSeconds) else endSec
                    val confidence = (0.84f + if (isTop) 0.08f else if (reply.like >= 50) 0.05f else 0f)
                        .coerceAtMost(0.95f)
                    val cmt = line.take(28)
                    segments += SponsorSegment(
                        segment = listOf(startSec, clampedEnd),
                        UUID = "local_comment_range_${reply.rpid}_${startSec.toLong()}_${clampedEnd.toLong()}",
                        category = category,
                        actionType = SponsorActionType.SKIP,
                        locked = 0,
                        votes = reply.like.coerceAtLeast(1),
                        videoDuration = videoDurationSeconds,
                        source = SponsorSegmentSource.LOCAL_COMMENT,
                        confidence = confidence,
                        note = localizedString(R.string.w15_sb_note_comment_fmt, "评论指路: $cmt", cmt),
                    )
                }
                continue
            }

            if (!COMMENT_JUMP_KEYWORD_REGEX.containsMatchIn(line)) continue
            val tokenMatches = TIMESTAMP_TOKEN_REGEX.findAll(line).toList()
            if (tokenMatches.size == 1) {
                val m = tokenMatches.first()
                val targetSec = parseSponsorTimestampSeconds(
                    m.groupValues[1],
                    m.groupValues[2],
                    m.groupValues[3],
                ) ?: continue
                if (targetSec < 5f) continue
                if (videoDurationSeconds > 0f && targetSec >= videoDurationSeconds - 2f) continue

                val categoryHint = when {
                    COMMENT_SPONSOR_CONTEXT_REGEX.containsMatchIn(line) -> SponsorCategory.SPONSOR
                    COMMENT_INTRO_CONTEXT_REGEX.containsMatchIn(line) -> SponsorCategory.INTRO
                    COMMENT_OUTRO_CONTEXT_REGEX.containsMatchIn(line) -> SponsorCategory.OUTRO
                    else -> null
                }
                singleHints += LocalCommentJumpHint(
                    targetSec = targetSec,
                    likes = reply.like,
                    isTop = isTop,
                    categoryHint = categoryHint,
                    snippet = line.take(28),
                )
            }
        }
    }

    // Group single-timestamp hints within ±4s buckets to detect consensus.
    val hintClusters = mutableListOf<MutableList<LocalCommentJumpHint>>()
    for (hint in singleHints.sortedBy { it.targetSec }) {
        val cluster = hintClusters.firstOrNull { abs(it.first().targetSec - hint.targetSec) <= 4f }
        if (cluster != null) cluster += hint else hintClusters += mutableListOf(hint)
    }

    for (cluster in hintClusters) {
        val best = cluster.maxBy { (if (it.isTop) 10_000 else 0) + it.likes }
        val targetSec = cluster.map { it.targetSec }.average().toFloat()
        val hasConsensus = cluster.size >= 2 || best.isTop || best.likes >= 50
        val earlyIntroWindow = targetSec <= 150f && (videoDurationSeconds <= 0f || targetSec <= videoDurationSeconds * 0.35f)

        if (earlyIntroWindow && (best.categoryHint == SponsorCategory.INTRO || best.snippet.contains("正片") || best.snippet.contains("空降"))) {
            val confidence = if (hasConsensus) 0.85f else 0.72f
            segments += SponsorSegment(
                segment = listOf(0f, targetSec),
                UUID = "local_comment_intro_${targetSec.toLong()}",
                category = best.categoryHint ?: SponsorCategory.INTRO,
                actionType = SponsorActionType.SKIP,
                locked = 0,
                votes = max(1, cluster.sumOf { max(1, it.likes) }),
                videoDuration = videoDurationSeconds,
                source = SponsorSegmentSource.LOCAL_COMMENT,
                confidence = confidence,
                note = localizedString(R.string.w15_sb_note_comment_cluster_fmt, "评论空降(${cluster.size}条): ${best.snippet}", cluster.size, best.snippet),
            )
        } else {
            // Without an explicit start timestamp in mid-video, expose a non-destructive POI marker.
            segments += SponsorSegment(
                segment = listOf(targetSec, targetSec + 1f),
                UUID = "local_comment_poi_${targetSec.toLong()}",
                category = SponsorCategory.POI_HIGHLIGHT,
                actionType = SponsorActionType.POI,
                locked = 0,
                votes = max(1, cluster.sumOf { max(1, it.likes) }),
                videoDuration = videoDurationSeconds,
                source = SponsorSegmentSource.LOCAL_COMMENT,
                confidence = if (hasConsensus) 0.85f else 0.70f,
                note = localizedString(R.string.w15_sb_note_comment_coord_fmt, "评论空降坐标: ${best.snippet}", best.snippet),
            )
        }
    }

    return CommentDetectionOutput(segments = segments, jumpHints = singleHints)
}

internal fun detectSponsorSegmentsFromComments(
    replies: List<ReplyItem>,
    topReplies: List<ReplyItem> = emptyList(),
    videoDurationSeconds: Float = 0f,
): List<SponsorSegment> = detectSponsorSegmentsFromCommentsDetailed(
    replies = replies,
    topReplies = topReplies,
    videoDurationSeconds = videoDurationSeconds,
).segments

internal fun detectSponsorSegmentsFromSubtitles(
    cues: List<SubtitleCue>,
    videoDurationSeconds: Float = 0f,
): List<SponsorSegment> {
    if (cues.isEmpty()) return emptyList()
    val sorted = cues.sortedBy { it.startMs }
    val effectiveDuration = if (videoDurationSeconds > 0f) {
        videoDurationSeconds
    } else {
        (sorted.last().endMs / 1000f)
    }

    val results = mutableListOf<SponsorSegment>()
    var i = 0
    while (i < sorted.size) {
        val cue = sorted[i]
        val hasOpener = SUBTITLE_SPONSOR_OPENER_REGEX.containsMatchIn(cue.content)
        val hasBody = SUBTITLE_SPONSOR_BODY_REGEX.containsMatchIn(cue.content)
        if (!hasOpener && !hasBody) {
            i++
            continue
        }

        val startSec = cue.startMs / 1000f
        var endSec = cue.endMs / 1000f
        var lastPromoSec = endSec
        var promoCount = 1
        var explicitOpener = hasOpener
        var returnedToTopic = false
        var hasPromotionalFollowup = false
        var nonPromoStreak = 0
        var j = i + 1

        while (j < sorted.size) {
            val next = sorted[j]
            val nextStartSec = next.startMs / 1000f
            val nextEndSec = next.endMs / 1000f
            if (nextStartSec - startSec > 165f) break

            if (SUBTITLE_RETURN_REGEX.containsMatchIn(next.content)) {
                endSec = nextStartSec
                returnedToTopic = true
                break
            }
            val nextOpener = SUBTITLE_SPONSOR_OPENER_REGEX.containsMatchIn(next.content)
            val nextBody = SUBTITLE_SPONSOR_BODY_REGEX.containsMatchIn(next.content)
            if (nextOpener || nextBody) {
                if (nextOpener) explicitOpener = true
                if (nextBody) hasPromotionalFollowup = true
                promoCount++
                nonPromoStreak = 0
                lastPromoSec = nextEndSec
                endSec = nextEndSec
            } else {
                nonPromoStreak++
                if (nextStartSec - lastPromoSec >= 12f || nonPromoStreak >= 4) {
                    endSec = lastPromoSec
                    break
                }
            }
            j++
        }

        val duration = endSec - startSec
        val minimumDuration = if (hasOpener && hasPromotionalFollowup && returnedToTopic) 4f else 8f
        if (duration in minimumDuration..165f && (explicitOpener || promoCount >= 2)) {
            val sc = cue.content.trim().take(24)
            results += SponsorSegment(
                segment = listOf(startSec, endSec),
                UUID = "local_subtitle_sponsor_${startSec.toLong()}_${endSec.toLong()}",
                category = SponsorCategory.SPONSOR,
                actionType = SponsorActionType.SKIP,
                locked = 0,
                votes = promoCount,
                videoDuration = effectiveDuration,
                source = SponsorSegmentSource.LOCAL_SUBTITLE,
                confidence = if (explicitOpener && promoCount >= 2) 0.78f else 0.65f,
                note = localizedString(R.string.w15_sb_note_sub_fmt, "字幕识别: $sc", sc),
            )
            i = j
            continue
        }
        i++
    }

    // Trailing interaction / outro cues in the last 25% of the video.
    if (effectiveDuration > 30f) {
        val tailThresholdMs = (effectiveDuration * 0.75f * 1000f).toLong()
        val tailCues = sorted.filter { it.startMs >= tailThresholdMs }
        val interactionStart = tailCues.firstOrNull { SUBTITLE_INTERACTION_REGEX.containsMatchIn(it.content) }
        val outroStart = tailCues.firstOrNull { SUBTITLE_OUTRO_REGEX.containsMatchIn(it.content) }
        val tailAnchor = interactionStart ?: outroStart
        if (tailAnchor != null) {
            val startSec = tailAnchor.startMs / 1000f
            val endSec = effectiveDuration
            if (endSec - startSec in 4f..60f) {
                val category = if (interactionStart != null && outroStart == null) {
                    SponsorCategory.INTERACTION
                } else {
                    SponsorCategory.OUTRO
                }
                val st = tailAnchor.content.trim().take(24)
                results += SponsorSegment(
                    segment = listOf(startSec, endSec),
                    UUID = "local_subtitle_tail_${startSec.toLong()}",
                    category = category,
                    actionType = SponsorActionType.SKIP,
                    locked = 0,
                    votes = 1,
                    videoDuration = effectiveDuration,
                    source = SponsorSegmentSource.LOCAL_SUBTITLE,
                    confidence = 0.68f,
                    note = localizedString(R.string.w15_sb_note_sub_tail_fmt, "字幕结尾识别: $st", st),
                )
            }
        }
    }

    return results
}

internal fun detectSponsorSegmentsFromDanmaku(
    danmakus: List<LocalDanmakuCue>,
    videoDurationSeconds: Float = 0f,
    commentJumpHints: List<LocalCommentJumpHint> = emptyList(),
): List<SponsorSegment> {
    if (danmakus.isEmpty()) return emptyList()
    val sorted = danmakus.filter { it.text.isNotBlank() }.sortedBy { it.timeMs }
    val results = mutableListOf<SponsorSegment>()

    data class JumpCue(val postSec: Float, val targetSec: Float, val text: String)

    val jumpCues = sorted.mapNotNull { cue ->
        if (!DANMAKU_JUMP_HINT_REGEX.containsMatchIn(cue.text)) return@mapNotNull null
        val targetMs = resolveDanmakuTimestampJumpMs(cue.text) ?: return@mapNotNull null
        val postSec = cue.timeMs / 1000f
        val targetSec = targetMs / 1000f
        if (targetSec <= postSec + 5f || targetSec - postSec > 180f) return@mapNotNull null
        if (videoDurationSeconds > 0f && targetSec > videoDurationSeconds + 1f) return@mapNotNull null
        JumpCue(postSec, targetSec, cue.text.trim())
    }

    // Group jump danmaku targeting the same destination timestamp (±4s).
    val targetClusters = mutableListOf<MutableList<JumpCue>>()
    for (jc in jumpCues.sortedBy { it.targetSec }) {
        val cluster = targetClusters.firstOrNull { abs(it.first().targetSec - jc.targetSec) <= 4f }
        if (cluster != null) cluster += jc else targetClusters += mutableListOf(jc)
    }

    val adStartTimes = sorted
        .filter { DANMAKU_AD_START_REGEX.containsMatchIn(it.text) }
        .map { it.timeMs / 1000f }
    val adEndTimes = sorted
        .filter { DANMAKU_AD_END_REGEX.containsMatchIn(it.text) }
        .map { it.timeMs / 1000f }

    for (cluster in targetClusters) {
        val targetSec = cluster.map { it.targetSec }.average().toFloat()
        val earliestPost = cluster.minOf { it.postSec }
        val matchedAdStart = adStartTimes.firstOrNull { it in (targetSec - 165f)..(earliestPost + 4f) }
        val startSec = min(earliestPost, matchedAdStart ?: earliestPost)
        val hasSupport = cluster.size >= 2 || matchedAdStart != null
        if (!hasSupport || targetSec - startSec < 6f) continue

        val isIntro = startSec <= 8f && targetSec <= 150f &&
            cluster.any { it.text.contains("片头") || it.text.contains("OP", ignoreCase = true) }
        val confidence = when {
            cluster.size >= 3 -> 0.88f
            cluster.size >= 2 && matchedAdStart != null -> 0.86f
            else -> 0.76f
        }
        val dc = cluster.first().text.take(24)
        results += SponsorSegment(
            segment = listOf(startSec, targetSec),
            UUID = "local_danmaku_jump_${startSec.toLong()}_${targetSec.toLong()}",
            category = if (isIntro) SponsorCategory.INTRO else SponsorCategory.SPONSOR,
            actionType = SponsorActionType.SKIP,
            locked = 0,
            votes = cluster.size,
            videoDuration = videoDurationSeconds,
            source = SponsorSegmentSource.LOCAL_DANMAKU,
            confidence = confidence,
            note = localizedString(R.string.w15_sb_note_dm_cluster_fmt, "弹幕空降(${cluster.size}条): $dc", cluster.size, dc),
        )
    }

    // Pair ad-start danmaku clusters with "欢迎回来/空降成功" danmaku or comment jump hints.
    val startClusters = mutableListOf<MutableList<Float>>()
    for (t in adStartTimes) {
        val cluster = startClusters.firstOrNull { abs(it.first() - t) <= 10f }
        if (cluster != null) cluster += t else startClusters += mutableListOf(t)
    }
    for (sc in startClusters) {
        if (sc.size < 2) continue
        val startSec = sc.first()
        val endFromDanmaku = adEndTimes.firstOrNull { it in (startSec + 8f)..(startSec + 160f) }
        val endFromComment = commentJumpHints
            .firstOrNull { it.targetSec in (startSec + 8f)..(startSec + 160f) }
            ?.targetSec
        val endSec = endFromDanmaku ?: endFromComment ?: continue
        if (results.any { abs(it.startTime - startSec) <= 6f && abs(it.endTime - endSec) <= 6f }) {
            continue
        }
        val crossValidated = endFromComment != null
        results += SponsorSegment(
            segment = listOf(startSec, endSec),
            UUID = "local_danmaku_cluster_${startSec.toLong()}_${endSec.toLong()}",
            category = SponsorCategory.SPONSOR,
            actionType = SponsorActionType.SKIP,
            locked = 0,
            votes = sc.size,
            videoDuration = videoDurationSeconds,
            source = SponsorSegmentSource.LOCAL_DANMAKU,
            confidence = if (crossValidated) 0.86f else 0.74f,
            note = if (crossValidated) localizedString(R.string.w15_sb_note_dm_cross, "弹幕恰饭簇 + 评论指路") else localizedString(R.string.w15_sb_note_dm_only, "弹幕恰饭/欢迎回来簇"),
        )
    }

    return results
}

private fun detectPinnedCampaignMarker(
    pinnedReply: ReplyItem?,
    danmakus: List<LocalDanmakuCue>,
): SponsorSegment? {
    val reply = pinnedReply ?: return null
    val message = reply.content.message
    if (!PINNED_CAMPAIGN_LINK_REGEX.containsMatchIn(message)) return null
    val product = CAMPAIGN_PRODUCT_REGEX.find(message)?.groupValues?.get(1) ?: return null
    val mentions = danmakus.filter { it.text.contains(product, ignoreCase = true) }.sortedBy { it.timeMs }
    val firstMention = mentions.zipWithNext().firstOrNull { (first, next) ->
        next.timeMs - first.timeMs in 1_000L..20_000L &&
            !first.text.filterNot(Char::isWhitespace).equals(next.text.filterNot(Char::isWhitespace), ignoreCase = true)
    }?.first ?: return null
    val startSec = firstMention.timeMs / 1000f
    return SponsorSegment(
        segment = listOf(startSec, startSec + 1f),
        UUID = "local_campaign_${reply.rpid}_${firstMention.timeMs / 1_000L}",
        category = SponsorCategory.SPONSOR,
        actionType = SponsorActionType.POI,
        votes = 2,
        source = SponsorSegmentSource.LOCAL_DANMAKU,
        confidence = 0.78f,
        note = localizedString(R.string.w15_sb_note_promo_fmt, "推广提示：$product（置顶评论与弹幕，结束时间未知）", product),
    )
}

internal fun detectAllLocalInferredSegments(
    viewPoints: List<ViewPoint> = emptyList(),
    aiSummary: AiSummaryData? = null,
    replies: List<ReplyItem> = emptyList(),
    topReplies: List<ReplyItem> = emptyList(),
    subtitleCues: List<SubtitleCue> = emptyList(),
    danmakus: List<LocalDanmakuCue> = emptyList(),
    videoDurationSeconds: Float = 0f,
    enableChapters: Boolean = true,
    enableAiSummary: Boolean = true,
    enableComments: Boolean = true,
    enableSubtitles: Boolean = true,
    enableDanmaku: Boolean = true,
    pinnedReply: ReplyItem? = null,
): List<SponsorSegment> {
    val chapterSegments = if (enableChapters) {
        detectSponsorSegmentsFromViewPoints(viewPoints, videoDurationSeconds)
    } else emptyList()

    val aiSegments = if (enableAiSummary) {
        detectSponsorSegmentsFromAiSummary(aiSummary, videoDurationSeconds)
    } else emptyList()

    val commentOutput = if (enableComments) {
        detectSponsorSegmentsFromCommentsDetailed(replies, topReplies, videoDurationSeconds)
    } else CommentDetectionOutput(emptyList(), emptyList())

    val subtitleSegments = if (enableSubtitles) {
        detectSponsorSegmentsFromSubtitles(subtitleCues, videoDurationSeconds)
    } else emptyList()

    val danmakuSegments = if (enableDanmaku) {
        detectSponsorSegmentsFromDanmaku(danmakus, videoDurationSeconds, commentOutput.jumpHints)
    } else emptyList()

    val intervals = chapterSegments + aiSegments + commentOutput.segments + subtitleSegments + danmakuSegments
    val campaignMarker = if (enableComments && enableDanmaku) {
        detectPinnedCampaignMarker(pinnedReply, danmakus)?.takeUnless { marker ->
            intervals.any { segment ->
                segment.category == SponsorCategory.SPONSOR && segment.isSkipType &&
                    marker.startTimeMs in segment.startTimeMs..segment.endTimeMs
            }
        }
    } else null
    val all = intervals + listOfNotNull(campaignMarker)
    if (all.isEmpty()) return emptyList()

    // Boost confidence when multiple independent sources agree on an overlapping skip interval.
    val boosted = all.map { segment ->
        if (segment.actionType == SponsorActionType.POI) return@map segment
        val corroboratingSources = all.asSequence()
            .filter { other ->
                other.source != segment.source &&
                    other.actionType == segment.actionType &&
                    other.category == segment.category &&
                    min(other.endTimeMs, segment.endTimeMs) - max(other.startTimeMs, segment.startTimeMs) >= 5_000L
            }
            .map { it.sourceDisplayLabel }
            .distinct()
            .toList()
        if (corroboratingSources.isEmpty()) {
            segment
        } else {
            val srcs = corroboratingSources.joinToString("+")
            segment.copy(
                confidence = (segment.confidence + 0.12f).coerceAtMost(0.95f),
                note = localizedString(R.string.w15_sb_note_corroborated_fmt, "${segment.note} · ${srcs}印证", segment.note, srcs),
            )
        }
    }

    return boosted
}

private const val LOCAL_DANMAKU_SCAN_LIMIT = 6
private const val LOCAL_DANMAKU_REQUEST_BATCH_SIZE = 3

internal fun resolveLocalSponsorDanmakuIndices(durationSeconds: Float): List<Int> {
    if (durationSeconds <= 0f) return listOf(1)
    val segmentCount = DanmakuContentRepository.resolveSegmentCount(
        durationMs = (durationSeconds * 1000.0).toLong(),
        metadataSegmentCount = null,
    )
    if (segmentCount <= LOCAL_DANMAKU_SCAN_LIMIT) return (1..segmentCount).toList()

    // Keep both opening segments and the last segment. Spread the remaining requests through the middle.
    return listOf(1) + (0 until LOCAL_DANMAKU_SCAN_LIMIT - 1).map { sample ->
        2 + sample * (segmentCount - 2) / (LOCAL_DANMAKU_SCAN_LIMIT - 2)
    }
}

/**
 * 本地空降助手识别协调器：复用 BiliPai 已有的视频详情、章节、AI 总结、评论、字幕与弹幕缓存，
 * 在不依赖第三方空降助手服务器的情况下本地推断可跳过片段，并附带短暂内存缓存。
 */
object LocalSponsorDetector {
    private const val CACHE_LIMIT = 24
    private const val CACHE_TTL_MS = 5 * 60 * 1000L

    private data class CacheKey(
        val bvid: String,
        val cid: Long,
        val storeRevision: Int,
        val account: AccountSessionIdentity,
        val sources: List<Boolean>,
        val videoContext: LocalSponsorVideoContext?,
    )
    private data class CacheEntry(val segments: List<SponsorSegment>, val expiresAtMs: Long)

    private val cache = LinkedHashMap<CacheKey, CacheEntry>(16, 0.75f, true)

    fun clearCache() {
        synchronized(cache) { cache.clear() }
        LocalSponsorVideoContextCache.clear()
    }

    suspend fun resolveLocalSegments(
        context: Context,
        bvid: String,
        cid: Long,
        config: SponsorBlockConfig,
    ): List<SponsorSegment> = withContext(Dispatchers.IO) {
        if (bvid.isBlank()) return@withContext emptyList()
        val account = TokenManager.accountIdentity.value
        val videoContext = LocalSponsorVideoContextCache.get(bvid, cid, account)
        val storeRevision = LocalSponsorStore.revision.value
        val sources = listOf(
            config.localAutoDetectEnabled,
            config.localDetectChaptersEnabled,
            config.localDetectAiSummaryEnabled,
            config.localDetectCommentsEnabled,
            config.localDetectSubtitlesEnabled,
            config.localDetectDanmakuEnabled,
        )
        val key = CacheKey(bvid, cid, storeRevision, account, sources, videoContext)
        val nowMs = SystemClock.elapsedRealtime()
        synchronized(cache) {
            cache[key]?.takeIf { it.expiresAtMs > nowMs }?.let { return@withContext it.segments }
        }

        val playerInfo = if (cid > 0L && config.localAutoDetectEnabled &&
            (config.localDetectChaptersEnabled || config.localDetectSubtitlesEnabled)
        ) {
            SubtitleContentRepository.playerInfo(bvid, cid).getOrNull()
        } else null

        val aid = videoContext?.aid?.takeIf { it > 0L } ?: playerInfo?.aid ?: 0L
        val upMid = videoContext?.upMid ?: 0L
        val durationSeconds = videoContext?.durationSeconds ?: 0f

        val storedSegments = LocalSponsorStore.queryLocalSegments(
            context = context,
            bvid = bvid,
            cid = cid,
            upMid = upMid,
            videoDurationSeconds = durationSeconds,
            includeUnscopedBackup = videoContext?.isFirstPart == true,
        )

        if (!config.localAutoDetectEnabled) {
            return@withContext storedSegments
        }

        val viewPoints = videoContext?.viewPoints ?: playerInfo?.viewPoints.orEmpty()

        val detected = coroutineScope {
            val subtitleDeferred = async {
                if (!config.localDetectSubtitlesEnabled || cid <= 0L) return@async emptyList()
                val tracks = playerInfo?.subtitle?.subtitles.orEmpty()
                val preferred = tracks.firstOrNull { it.lan.startsWith("zh") && it.subtitleUrl.isNotBlank() }
                    ?: tracks.firstOrNull { it.subtitleUrl.isNotBlank() }
                    ?: return@async emptyList()
                SubtitleContentRepository.cues(
                    subtitleUrl = preferred.subtitleUrl,
                    bvid = bvid,
                    cid = cid,
                    subtitleId = preferred.id,
                    subtitleIdStr = preferred.idStr,
                    subtitleLan = preferred.lan,
                ).getOrDefault(emptyList())
            }

            val commentsDeferred = async {
                if (!config.localDetectCommentsEnabled || aid <= 0L) return@async null
                CommentRepository.getComments(aid = aid, page = 1, ps = 20, mode = 3).getOrNull()
            }

            val danmakuDeferred = async {
                if (!config.localDetectDanmakuEnabled || cid <= 0L) return@async emptyList()
                val rawSegments = resolveLocalSponsorDanmakuIndices(durationSeconds)
                    .chunked(LOCAL_DANMAKU_REQUEST_BATCH_SIZE)
                    .flatMap { batch ->
                        batch.map { index ->
                            async { DanmakuContentRepository.getDanmakuSegment(cid, index) }
                        }.mapNotNull { it.await() }
                    }
                if (rawSegments.isEmpty()) return@async emptyList()
                DanmakuParser.parseProtobuf(rawSegments).standardList.mapNotNull { item ->
                    val text = item.text ?: return@mapNotNull null
                    LocalDanmakuCue(timeMs = item.showAtTime, text = text)
                }
            }

            val aiSummaryDeferred = async {
                videoContext?.aiSummary?.let { return@async it }
                if (!config.localDetectAiSummaryEnabled || aid <= 0L || upMid <= 0L) return@async null
                if (TokenManager.sessDataCache.isNullOrEmpty()) return@async null
                val response = VideoRepository.getAiSummary(bvid, cid, upMid).getOrNull() ?: return@async null
                if (diagnoseAiSummaryResponse(response).status == AiSummaryFetchStatus.AVAILABLE) {
                    response.data
                } else null
            }

            val replyData = commentsDeferred.await()
            val topReplies = buildList {
                replyData?.top?.upper?.let(::add)
                replyData?.upper?.top?.let(::add)
                replyData?.topReplies?.let(::addAll)
            }
            val normalReplies = buildList {
                replyData?.hots?.let(::addAll)
                replyData?.replies?.let(::addAll)
            }

            detectAllLocalInferredSegments(
                viewPoints = viewPoints,
                aiSummary = aiSummaryDeferred.await(),
                replies = normalReplies,
                topReplies = topReplies,
                subtitleCues = subtitleDeferred.await(),
                danmakus = danmakuDeferred.await(),
                videoDurationSeconds = durationSeconds,
                enableChapters = config.localDetectChaptersEnabled,
                enableAiSummary = config.localDetectAiSummaryEnabled,
                enableComments = config.localDetectCommentsEnabled,
                enableSubtitles = config.localDetectSubtitlesEnabled,
                enableDanmaku = config.localDetectDanmakuEnabled,
                pinnedReply = replyData?.top?.upper ?: replyData?.upper?.top,
            )
        }

        val filteredDetected = LocalSponsorStore.filterSuppressed(context, bvid, cid, detected)
        if (account != TokenManager.accountIdentity.value) return@withContext storedSegments
        val candidates = storedSegments + filteredDetected
        Logger.d(
            TAG,
            "Local segments for $bvid/$cid: stored=${storedSegments.size}, inferred=${filteredDetected.size}"
        )

        synchronized(cache) {
            cache[key] = CacheEntry(candidates, SystemClock.elapsedRealtime() + CACHE_TTL_MS)
            while (cache.size > CACHE_LIMIT) {
                cache.remove(cache.keys.first())
            }
        }
        candidates
    }
}
