package com.android.purebilibili.feature.video.state

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import com.android.purebilibili.BuildConfig
import com.android.purebilibili.core.network.PlaybackTransportFailure
import com.android.purebilibili.core.network.PlaybackTransportInfo
import com.android.purebilibili.core.network.PlaybackTransportRecoveryFailure
import com.android.purebilibili.core.util.loadErrorCategory
import com.android.purebilibili.data.model.VideoLoadError
import com.android.purebilibili.feature.plugin.BoundedCdnRangeFailure

internal data class PlaybackHttpLoadFailure(
    val status: Int?,
    val host: String?,
    val trackType: Int,
    val fileName: String?,
    val range: String,
    val boundedRetryFailed: Boolean,
    val boundedStatus: Int?,
    val transport: PlaybackTransportInfo?,
    val networkFailure: String?,
    val transportRecoveryCause: String?,
) {
    fun describe(videoUrl: String = "", audioUrl: String? = null): String {
        val track = when {
            trackType == C.TRACK_TYPE_VIDEO -> "video"
            trackType == C.TRACK_TYPE_AUDIO -> "audio"
            fileName != null && audioUrl != null && fileName == Uri.parse(audioUrl).lastPathSegment -> "audio"
            fileName != null && fileName == Uri.parse(videoUrl).lastPathSegment -> "video"
            else -> "unknown"
        }
        return buildString {
            status?.let { append("http=$it ") }
            append("track=$track range=$range")
            host?.let { append(" host=$it") }
            if (boundedRetryFailed) {
                append(" boundedRetry=failed")
                boundedStatus?.let { append(" boundedHttp=$it") }
            }
            transport?.let { append(" ${it.describe()}") }
            networkFailure?.let { append(" failure=$it") }
            transportRecoveryCause?.let { append(" fallback=Cronet→OkHttp cause=$it result=failed") }
        }
    }
}

private val mediaCdnDomain = Regex("[a-zA-Z0-9.-]+[.](?:bilivideo[.](?:com|cn)|akamaized[.]net)", RegexOption.IGNORE_CASE)
private val videoIdPattern = Regex("BV[0-9A-Za-z]+")
private val openEndedRange = Regex("bytes=[0-9]+-", RegexOption.IGNORE_CASE)
private val boundedRange = Regex("bytes=[0-9]+-[0-9]+", RegexOption.IGNORE_CASE)

internal data class PlaybackDiagnosticEvent(val elapsedMs: Long, val message: String)

internal fun mergePlaybackRecoveryTimeline(
    recoverySteps: List<PlaybackDiagnosticEvent>,
    httpEvents: List<PlaybackDiagnosticEvent>,
): List<PlaybackDiagnosticEvent> {
    val start = recoverySteps.firstOrNull()?.elapsedMs ?: return httpEvents.sortedBy { it.elapsedMs }
    val previousHttpFailure = httpEvents.asSequence().filter { it.elapsedMs < start }.maxByOrNull { it.elapsedMs }
    return (listOfNotNull(previousHttpFailure) + httpEvents.filter { it.elapsedMs >= start } + recoverySteps)
        .sortedBy { it.elapsedMs }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun Throwable.playbackHttpLoadFailure(
    trackType: Int = C.TRACK_TYPE_UNKNOWN,
    responseUri: Uri? = null,
): PlaybackHttpLoadFailure? {
    val causes = generateSequence(this) { it.cause }.toList()
    val transport = causes.asSequence().flatMap { it.suppressed.asSequence() }
        .filterIsInstance<PlaybackTransportFailure>().firstOrNull()?.transport
    val error = causes.filterIsInstance<HttpDataSource.HttpDataSourceException>()
        .firstOrNull() ?: return null
    val status = (error as? HttpDataSource.InvalidResponseCodeException)?.responseCode
    if (status == null && transport == null) return null
    val boundedFailure = error.suppressed.filterIsInstance<BoundedCdnRangeFailure>().lastOrNull()
    val spec = error.dataSpec
    return PlaybackHttpLoadFailure(
        status = status,
        host = (responseUri ?: spec.uri).host?.takeIf(mediaCdnDomain::matches),
        trackType = trackType,
        fileName = spec.uri.lastPathSegment,
        range = playbackRequestRange(spec),
        boundedRetryFailed = boundedFailure != null,
        boundedStatus = boundedFailure?.status,
        transport = transport,
        networkFailure = when {
            causes.any { it is java.net.UnknownHostException } -> "DNS"
            causes.any { it is javax.net.ssl.SSLException } -> "TLS"
            causes.any { it is java.net.SocketTimeoutException } -> "timeout"
            causes.any { it is java.net.ConnectException } -> "connect"
            else -> null
        },
        transportRecoveryCause = causes.asSequence().flatMap { it.suppressed.asSequence() }
            .filterIsInstance<PlaybackTransportRecoveryFailure>().firstOrNull()?.recovery?.cause,
    )
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private fun playbackRequestRange(spec: DataSpec): String {
    val header = spec.httpRequestHeaders.entries.firstOrNull { (name, _) ->
        name.equals("Range", ignoreCase = true)
    }?.value
    return when {
        header != null && openEndedRange.matches(header) -> "open"
        header != null && boundedRange.matches(header) -> "bounded"
        header != null -> "other"
        spec.length != C.LENGTH_UNSET.toLong() -> "bounded"
        spec.position > 0 -> "open"
        else -> "none"
    }
}

internal fun buildPlaybackNetworkReport(
    bvid: String,
    cid: Long,
    quality: Int?,
    networkType: String,
    playerErrorCode: String?,
    refreshError: VideoLoadError?,
    requests: List<String>,
    timeline: List<PlaybackDiagnosticEvent> = emptyList(),
    apiTransport: PlaybackTransportInfo? = null,
    transportRecoveries: List<String> = emptyList(),
): String = buildString {
    appendLine("BiliPai Playback Network Diagnostics")
    appendLine("App: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
    if (videoIdPattern.matches(bvid)) appendLine("BVID: $bvid")
    if (cid > 0) appendLine("CID: $cid")
    quality?.let { appendLine("Quality: $it") }
    appendLine("Network: $networkType")
    if (refreshError == null) {
        appendLine("Play URL: issued")
    } else {
        appendLine("Play URL refresh: ${loadErrorCategory(refreshError)}")
        if (refreshError is VideoLoadError.ApiError) appendLine("API code: ${refreshError.code}")
    }
    playerErrorCode?.let { appendLine("Player error: $it") }
    apiTransport?.let { appendLine("最近一次网页取流 (WBI): ${it.describe()}") }
    transportRecoveries.forEach { appendLine("最近一次媒体传输回退: $it") }
    requests.forEach { appendLine(it) }
    if (timeline.isNotEmpty()) {
        appendLine()
        appendLine("播放恢复时间线")
        val start = timeline.first().elapsedMs
        timeline.forEach { event ->
            appendLine("+${event.elapsedMs - start} ms | ${event.message}")
        }
    }
}.trimEnd()
