package com.android.purebilibili.feature.plugin

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.os.SystemClock
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.data.repository.VideoRepository
import com.android.purebilibili.plugin.sdk.PlaybackCdnCandidate
import com.android.purebilibili.plugin.sdk.PlaybackCdnCandidateSource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.util.concurrent.TimeUnit
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

private const val SAMPLE_BVID = "BV1fK4y1t7hj"
private const val SAMPLE_CID = 196018899L
internal const val CDN_SPEED_TEST_SAMPLE_BYTES = 512 * 1024
private const val RESULT_TTL_MS = 30 * 60_000L

internal data class CdnSpeedResult(
    val preference: PlaybackCdnPreference,
    val bytesPerSecond: Long?,
    val responseMs: Long?,
    val host: String? = preference.host,
)

internal data class CdnSpeedApplyComparison(
    val bestPreference: PlaybackCdnPreference,
    val bestBytesPerSecond: Long,
    val bestResponseMs: Long?,
    val currentPreference: PlaybackCdnPreference,
    val currentBytesPerSecond: Long?,
) {
    /** 实测最快节点相对当前所选节点的速率倍率；无法对比或当前已不慢于最快节点时为 null。 */
    val speedupRatio: Double?
        get() {
            val current = currentBytesPerSecond ?: return null
            if (current <= 0L || bestBytesPerSecond <= current) return null
            return bestBytesPerSecond.toDouble() / current.toDouble()
        }
}

internal fun buildCdnSpeedApplyComparison(
    results: List<CdnSpeedResult>,
    currentPreference: PlaybackCdnPreference,
): CdnSpeedApplyComparison? {
    val best = results
        .filter { it.bytesPerSecond != null && it.bytesPerSecond > 0L }
        .maxByOrNull { it.bytesPerSecond ?: 0L }
        ?: return null
    val currentSpeed = results
        .firstOrNull { it.preference == currentPreference }
        ?.bytesPerSecond
        ?.takeIf { it > 0L }
    return CdnSpeedApplyComparison(
        bestPreference = best.preference,
        bestBytesPerSecond = best.bytesPerSecond!!,
        bestResponseMs = best.responseMs,
        currentPreference = currentPreference,
        currentBytesPerSecond = currentSpeed,
    )
}

internal enum class CdnResultSort(private val defaultLabel: String, val labelRes: Int) {
    FASTEST("从快到慢", R.string.w15_cdn_sort_fastest),
    MOST_USED("最常用", R.string.w15_cdn_sort_used);

    val label: String get() = localizedString(labelRes, defaultLabel)
}

internal sealed interface CdnSpeedTestUpdate {
    data object Preparing : CdnSpeedTestUpdate
    data class Testing(
        val preference: PlaybackCdnPreference,
        val tested: List<CdnSpeedResult>,
        val total: Int,
        val host: String,
        val downloaded: Int = 0,
        val bytesPerSecond: Long? = null,
    ) : CdnSpeedTestUpdate {
        val currentResult: CdnSpeedResult
            get() = CdnSpeedResult(preference, bytesPerSecond, responseMs = null, host = host)
    }
    data object Finished : CdnSpeedTestUpdate
    data class Failed(val message: String) : CdnSpeedTestUpdate
}

internal fun rankCdnSpeedResults(
    results: List<CdnSpeedResult>,
    sort: CdnResultSort = CdnResultSort.FASTEST,
    completedByHost: Map<String, Int> = emptyMap(),
): List<CdnSpeedResult> =
    results.sortedWith(
        cdnResultComparator<CdnSpeedResult>(sort, { result ->
            result.host?.let(completedByHost::get) ?: 0
        }, CdnSpeedResult::bytesPerSecond).thenBy { it.responseMs },
    )

internal fun <T> cdnResultComparator(
    sort: CdnResultSort,
    completedRequests: (T) -> Int,
    bytesPerSecond: (T) -> Long?,
): Comparator<T> {
    val bySpeed = compareByDescending(bytesPerSecond)
    return when (sort) {
        CdnResultSort.FASTEST -> bySpeed
        CdnResultSort.MOST_USED -> compareByDescending(completedRequests).then(bySpeed)
    }
}

internal object CdnSpeedTest {
    private data class Report(
        val network: Network,
        val timeMs: Long,
        val results: List<CdnSpeedResult>,
    )

    // The current network and sample speeds are process-local. Signed playback URLs are never retained.
    private val report = MutableStateFlow<Report?>(null)
    private val measurement = Mutex()

    fun currentResults(context: Context): List<CdnSpeedResult>? {
        val cached = report.value ?: return null
        return resultsForNetwork(cached, com.android.purebilibili.core.store.DataSaverState.get(context).currentNetwork)
    }

    fun recommendedPreference(): PlaybackCdnPreference? {
        val context = NetworkModule.appContext ?: return null
        if (report.value != null) {
            currentResults(context)?.firstOrNull()?.takeIf { it.bytesPerSecond != null }?.preference?.let {
                return it
            }
        }
        return CdnHostSpeedMemory.recommendedPreference(context)
    }

    fun observeResults(context: Context) = callbackFlow<Network?> {
        val manager = requireNotNull(context.getSystemService(ConnectivityManager::class.java))
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { trySend(network) }
            override fun onLost(network: Network) { trySend(manager.activeNetwork) }
        }
        manager.registerDefaultNetworkCallback(callback)
        trySend(manager.activeNetwork)
        awaitClose { manager.unregisterNetworkCallback(callback) }
    }.combine(report) { network, cached -> resultsForNetwork(cached, network).orEmpty() }

    private fun resultsForNetwork(cached: Report?, network: Network?): List<CdnSpeedResult>? =
        cached?.results?.takeIf {
            network == cached.network && SystemClock.elapsedRealtime() - cached.timeMs < RESULT_TTL_MS
        }

    fun measure(context: Context) = channelFlow<CdnSpeedTestUpdate> {
        measurement.withLock { measureCurrentNetwork(context) }
    }

    private suspend fun ProducerScope<CdnSpeedTestUpdate>.measureCurrentNetwork(context: Context) {
        send(CdnSpeedTestUpdate.Preparing)
        val connectivity = requireNotNull(context.getSystemService(ConnectivityManager::class.java))
        val network = connectivity.activeNetwork
        if (network == null) {
            send(CdnSpeedTestUpdate.Failed(localizedString(R.string.w15_cdn_net_disconnected, "未连接网络")))
            return
        }
        val data = try {
            VideoRepository.getInitialPlayUrlData(SAMPLE_BVID, SAMPLE_CID, targetQuality = 32)
        } catch (_: IOException) {
            null
        }
        val sample = data?.dash?.video?.firstOrNull { track ->
            (listOf(track.baseUrl) + track.backupUrl.orEmpty()).any {
                isHostPortableCdnUrl(it) || isAkamaiCdnUrl(it)
            }
        }
        if (sample == null) {
            send(CdnSpeedTestUpdate.Failed(localizedString(R.string.w15_cdn_no_test_stream, "无法获取测速视频流")))
            return
        }
        val urls = (listOf(sample.baseUrl) + sample.backupUrl.orEmpty())
            .filter { it.startsWith("https://") }
        val candidates = urls.map { PlaybackCdnCandidate(it, null, PlaybackCdnCandidateSource.ORIGINAL) }
        val targets = PlaybackCdnPreference.entries
            .filter { it != PlaybackCdnPreference.AUTO }
            // Prefer a named line when it and the sample's base URL use the same server.
            .sortedByDescending { it.host != null }
            .mapNotNull { preference ->
                val url = applyPlaybackCdnPreference(candidates, preference).firstOrNull()?.videoUrl
                    ?.takeUnless(::isRiskyCdnUrl)
                    ?.takeIf {
                        when (preference) {
                            PlaybackCdnPreference.AKAMAI -> isAkamaiCdnUrl(it)
                            else -> preference.host == null || preference.host == hostFromCdnUrl(it)
                        }
                    }
                    ?: return@mapNotNull null
                preference to url
            }
            .distinctBy { (_, url) -> hostFromCdnUrl(url) }
        if (targets.isEmpty()) {
            send(CdnSpeedTestUpdate.Failed(localizedString(R.string.w15_cdn_no_test_routes, "测速视频没有可用线路")))
            return
        }
        val client = CdnPlaybackDataSource.rangeClient.newBuilder()
            .retryOnConnectionFailure(false)
            .callTimeout(4, TimeUnit.SECONDS)
            .build()
        val range = CdnByteRange(0L, CDN_SPEED_TEST_SAMPLE_BYTES - 1L)
        var results = emptyList<CdnSpeedResult>()
        for ((preference, url) in targets) {
            if (connectivity.activeNetwork != network) {
                send(CdnSpeedTestUpdate.Failed(localizedString(R.string.w15_cdn_net_switched, "网络已切换，请重新测速")))
                return
            }
            val host = hostFromCdnUrl(url)
            val current = CdnSpeedTestUpdate.Testing(preference, results, targets.size, host)
            send(current)
            val result = try {
                val measured = readExactCdnRange(client, url, range) { bytes, elapsedMs ->
                    trySend(current.copy(downloaded = bytes, bytesPerSecond = bytes * 1_000L / elapsedMs))
                }
                val speedBps = measured.bytes.size * 1_000L / measured.elapsedMs
                CdnHostSpeedMemory.recordSample(
                    context = context,
                    host = host,
                    speedBps = speedBps,
                    transferredBytes = measured.bytes.size.toLong(),
                    firstByteMs = measured.firstByteMs,
                )
                CdnSpeedResult(preference, speedBps, measured.firstByteMs, host)
            } catch (_: IOException) {
                CdnSpeedResult(preference, null, null, host)
            }
            results = results + result
        }
        if (connectivity.activeNetwork != network) {
            send(CdnSpeedTestUpdate.Failed(localizedString(R.string.w15_cdn_net_switched, "网络已切换，请重新测速")))
            return
        }
        val ranked = rankCdnSpeedResults(results)
        report.value = Report(network, SystemClock.elapsedRealtime(), ranked)
        send(CdnSpeedTestUpdate.Finished)
    }
}
