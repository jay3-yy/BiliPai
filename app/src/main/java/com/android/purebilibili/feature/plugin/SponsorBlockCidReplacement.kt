package com.android.purebilibili.feature.plugin

import android.content.Context
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.PluginStore
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.data.repository.SponsorBlockCidReplacement
import com.android.purebilibili.data.repository.SponsorBlockCidReplacementResponse
import com.android.purebilibili.data.repository.SponsorBlockOtherPart
import com.android.purebilibili.data.repository.SponsorBlockRepository
import com.android.purebilibili.data.repository.sponsorBlockPublicUserId
import com.android.purebilibili.data.repository.sponsorBlockRetryAfterMillis
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okio.ByteString.Companion.encodeUtf8
import java.io.IOException
import java.time.Instant
import kotlin.math.abs

private val sponsorBvidPattern = Regex("BV1[a-zA-Z0-9]{9}")
private const val MAX_CID = 9_007_199_254_740_991L

internal fun findSponsorBlockCidReplacements(
    info: ViewInfo,
    playerDurationMs: Long,
    otherParts: List<SponsorBlockOtherPart>,
): List<SponsorBlockCidReplacement> {
    val page = info.pages.singleOrNull() ?: return emptyList()
    if (!sponsorBvidPattern.matches(info.bvid) || info.cid !in 1L..MAX_CID || info.isInteractiveVideo ||
        page.page != 1 || page.cid != info.cid || page.duration !in 60L..7200L ||
        playerDurationMs <= 0 || abs(playerDurationMs / 1000.0 - page.duration) >= 1
    ) return emptyList()

    return otherParts.groupBy { it.cid }.entries
        .filter { (cid, segments) ->
            cid != info.cid && cid in 1L..MAX_CID &&
                segments.all { abs(it.videoDuration.toDouble() - page.duration) < 1 }
        }
        .sortedByDescending { it.key }
        .map { SponsorBlockCidReplacement(info.bvid, it.key.toString(), info.cid.toString()) }
}

internal fun SponsorBlockConfig.allowsCidReplacement(): Boolean =
    dataSourceMode != SponsorBlockDataSourceMode.LOCAL_ONLY && communityContributionEnabled &&
        serverBaseUrl.startsWith("https://") && userId.length in 1..256 && userId.all { it in '!'..'~' }

internal object SponsorBlockCidReplacementReporter {
    private const val DATA_KEY = "cid_replacement_cooldown"
    private const val MINUTE_MS = 60_000L
    private const val MINIMUM_REPORT_INTERVAL_MS = 3 * MINUTE_MS
    private const val TEMPORARY_COOLDOWN_MS = 10 * MINUTE_MS
    private const val TERMINAL_COOLDOWN_MS = 24 * 60 * MINUTE_MS
    private const val MAX_SAVED_PAIRS = 200
    private val reportLock = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class Cooldown(
        val nextReportAt: Long = 0L,
        val forbiddenScope: String? = null,
        val pairs: Map<String, Long> = emptyMap(),
    )

    suspend fun report(
        context: Context,
        config: SponsorBlockConfig,
        candidates: List<SponsorBlockCidReplacement>,
        isCurrent: suspend () -> Boolean,
    ): Boolean {
        if (candidates.isEmpty() || !config.allowsCidReplacement() || !reportLock.tryLock()) return false
        try {
            val cooldown = PluginStore.getDataJson(context, BuiltinPluginIds.SPONSOR_BLOCK, DATA_KEY)
                ?.let { json.decodeFromString<Cooldown>(it) } ?: Cooldown()
            val now = System.currentTimeMillis()
            if (cooldown.nextReportAt > now) return false

            val publicId = sponsorBlockPublicUserId(config.userId)
            val server = config.serverBaseUrl
            val scope = (server + "\n" + publicId).encodeUtf8().sha256().hex()
            if (cooldown.forbiddenScope == scope || !isCurrent()) return false
            fun key(candidate: SponsorBlockCidReplacement) =
                listOf(scope, candidate.videoID, candidate.oldCid, candidate.newCid).joinToString(":")

            val candidate = candidates.firstOrNull { (cooldown.pairs[key(it)] ?: 0L) <= now } ?: return false
            val api = SponsorBlockRepository.cidReplacement
            if (!api.supportsReporting(server) || !api.isFormalVip(server, publicId) || !isCurrent()) return false

            val startedAt = System.currentTimeMillis()
            val pairKey = key(candidate)
            val reservation = cooldown.copy(
                nextReportAt = startedAt + MINIMUM_REPORT_INTERVAL_MS,
                forbiddenScope = null,
                pairs = cooldown.pairs.entries.asSequence()
                    .filter { it.value > startedAt }
                    .sortedByDescending { it.value }
                    .take(MAX_SAVED_PAIRS - 1)
                    .associate { it.key to it.value } + (pairKey to (startedAt + TEMPORARY_COOLDOWN_MS)),
            )
            save(context, reservation)
            if (!isCurrent()) return false

            val report = readResponse { api.request(server, config.userId, candidate) }
            val status = if ((report.httpCode == 0 || report.httpCode in setOf(500, 502, 504)) && isCurrent()) {
                readResponse { api.request(server, config.userId, candidate, statusOnly = true) }
            } else report

            val finishedAt = System.currentTimeMillis()
            val result = status.result
            val terminal = result?.status in setOf("migrated", "rejected") ||
                report.httpCode in setOf(400, 404, 405, 409, 422)
            val remoteDeadline = maxOf(
                result?.retryAfter ?: 0L,
                retryAt(report.retryAfterHeader, finishedAt),
                retryAt(status.retryAfterHeader, finishedAt),
            )
            val serverBusy = report.httpCode in setOf(429, 503) || status.httpCode in setOf(429, 503) ||
                result?.status == "inconclusive"
            val pairDelay = if (terminal) TERMINAL_COOLDOWN_MS else TEMPORARY_COOLDOWN_MS
            val updated = reservation.copy(
                nextReportAt = if (serverBusy) {
                    maxOf(reservation.nextReportAt, finishedAt + TEMPORARY_COOLDOWN_MS, remoteDeadline)
                } else reservation.nextReportAt,
                forbiddenScope = scope.takeIf { report.httpCode == 403 || status.httpCode == 403 },
                pairs = reservation.pairs + (pairKey to maxOf(finishedAt + pairDelay, remoteDeadline)),
            )
            withContext(NonCancellable) {
                try {
                    save(context, updated)
                } catch (_: IOException) {
                    Logger.w("SponsorBlock", "CID replacement cooldown update failed")
                }
            }
            return result?.status == "migrated"
        } finally {
            reportLock.unlock()
        }
    }

    private suspend fun readResponse(send: suspend () -> SponsorBlockCidReplacementResponse): SponsorBlockCidReplacementResponse =
        try {
            send()
        } catch (error: SponsorBlockRepository.SponsorBlockRequestException) {
            SponsorBlockCidReplacementResponse(error.statusCode, null, null)
        } catch (_: IOException) {
            SponsorBlockCidReplacementResponse(0, null, null)
        }

    private fun retryAt(header: String?, nowMs: Long): Long {
        val delay = sponsorBlockRetryAfterMillis(header) { Instant.ofEpochMilli(nowMs) } ?: return 0L
        return nowMs + delay.coerceAtMost(Long.MAX_VALUE - nowMs)
    }

    private suspend fun save(context: Context, cooldown: Cooldown) {
        PluginStore.setDataJson(context, BuiltinPluginIds.SPONSOR_BLOCK, DATA_KEY, json.encodeToString(Cooldown.serializer(), cooldown))
    }
}
