package com.android.purebilibili.feature.bangumi

import com.android.purebilibili.data.model.response.EpisodeSkip
import com.android.purebilibili.data.model.response.SkipRange
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal enum class BangumiEpisodeSkipKind(val label: String, val labelRes: Int) {
    OPENING("片头", R.string.w12_pgm_skip_opening),
    ENDING("片尾", R.string.w12_pgm_skip_ending);

    fun localizedLabel(): String = localizedString(labelRes, label)
}

internal data class BangumiEpisodeSkipAction(
    val kind: BangumiEpisodeSkipKind,
    val seekToMs: Long
)

internal fun resolveBangumiEpisodeSkipAction(
    currentPositionMs: Long,
    durationMs: Long,
    skip: EpisodeSkip?,
    openingAlreadySkipped: Boolean,
    endingAlreadySkipped: Boolean
): BangumiEpisodeSkipAction? {
    val safePositionMs = currentPositionMs.coerceAtLeast(0L)
    resolveBangumiSkipRange(skip?.op, durationMs)?.let { range ->
        if (!openingAlreadySkipped && safePositionMs >= range.first && safePositionMs < range.last) {
            return BangumiEpisodeSkipAction(
                kind = BangumiEpisodeSkipKind.OPENING,
                seekToMs = range.endInclusive
            )
        }
    }
    resolveBangumiSkipRange(skip?.ed, durationMs)?.let { range ->
        if (!endingAlreadySkipped && safePositionMs >= range.first && safePositionMs < range.last) {
            return BangumiEpisodeSkipAction(
                kind = BangumiEpisodeSkipKind.ENDING,
                seekToMs = range.endInclusive
            )
        }
    }
    return null
}

private fun resolveBangumiSkipRange(range: SkipRange?, durationMs: Long): LongRange? {
    val startMs = range?.start?.toLong()?.coerceAtLeast(0L) ?: return null
    val rawEndMs = range.end.toLong()
    val endMs = if (durationMs > 0L) rawEndMs.coerceAtMost(durationMs) else rawEndMs
    return if (endMs > startMs) startMs..endMs else null
}
