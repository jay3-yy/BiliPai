package com.android.purebilibili.feature.plugin

import com.android.purebilibili.core.plugin.BuiltinPluginIds

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppHorizontalDivider

import android.content.Context
import android.net.Network
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import com.android.purebilibili.core.ui.components.AppButton
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppSwitch
import com.android.purebilibili.core.ui.components.AppText
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.plugin.BuiltinPlugin
import com.android.purebilibili.plugin.sdk.PlaybackCdnPlugin
import com.android.purebilibili.plugin.sdk.PlaybackCdnRewriteResult
import com.android.purebilibili.plugin.sdk.PlaybackCdnCandidate
import com.android.purebilibili.plugin.sdk.PlaybackCdnCandidateSource
import com.android.purebilibili.plugin.sdk.CdnHealthEvent
import com.android.purebilibili.plugin.sdk.CdnLineDiagnostic
import com.android.purebilibili.plugin.sdk.PluginCapability
import com.android.purebilibili.plugin.sdk.PluginCapabilityManifest
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.plugin.PluginStore
import com.android.purebilibili.core.store.DataSaverState
import com.android.purebilibili.core.util.Logger
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dns
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Request
import java.net.InetSocketAddress
import java.net.Socket
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString

private const val TAG = "CdnRegionPlugin"
private const val CDN_PROBE_SAMPLE_BYTES = 32 * 1024
private const val MAX_SIGNED_CDN_HEALTH_HOSTS = 64
private const val CDN_ACTIVE_PLAYBACK_SESSION_TTL_MS = 10 * 60_000L


private data class CdnProbeMeasure(
    val success: Boolean,
    val latencyMs: Long?,
    val speedKbps: Long?
)

private data class CdnSettingsProbeTarget(
    val region: String,
    val hosts: List<String>
)

/**
 * Kept in memory only. Signed playurl addresses must never be written to plugin storage because
 * they expire and would otherwise look like a reusable CDN rule on the next playback session.
 */
private data class CdnActivePlaybackSession(
    val candidates: List<PlaybackCdnCandidate>,
    val updatedAtMs: Long
)


private data class SignedCdnHealth(
    val network: Network?,
    val byHost: Map<String, CdnCandidateHealth> = emptyMap(),
)

class CdnRegionPlugin : BuiltinPlugin, PlaybackCdnPlugin, CdnTransferControls {
    override val id: String = BuiltinPluginIds.PLAYBACK_CDN
    override val name: String get() = localizedString(R.string.w15_cdn_plugin_name, "CDN 智能选线")
    override val description: String get() = localizedString(R.string.w15_cdn_plugin_desc, "在 B 站当前授权的签名 CDN 候选中选线，支持多节点并发分块加速与可选分片预缓存")
    override val version: String = "1.5.0"
    override val author: String get() = localizedString(R.string.w15_author_bilipai, "BiliPai项目组")
    override val icon: ImageVector = Icons.Outlined.Dns
    override val capabilityManifest: PluginCapabilityManifest = PluginCapabilityManifest(
        pluginId = id,
        displayName = name,
        version = version,
        apiVersion = 1,
        entryClassName = "com.android.purebilibili.feature.plugin.CdnRegionPlugin",
        capabilities = setOf(
            PluginCapability.PLAYBACK_CDN,
            PluginCapability.NETWORK,
            PluginCapability.PLUGIN_STORAGE
        )
    )

    @Volatile
    private var running = false

    @Volatile
    private var cache: CdnRegionPluginCache = CdnRegionPluginCache()

    @Volatile
    private var catalog: Map<String, List<String>> = emptyMap()

    @Volatile
    private var compiledCustomRules: List<Pair<CdnCustomRule, Regex>> = emptyList()

    @Volatile
    private var activePlaybackSession: CdnActivePlaybackSession? = null

    private val signedHealth = MutableStateFlow(SignedCdnHealth(null))
    private val currentNetwork: Network?
        get() = DataSaverState.get(PluginManager.getContext()).currentNetwork

    override suspend fun onEnable() {
        val context = PluginManager.getContext()
        cache = withContext(Dispatchers.IO) {
            CdnHostSpeedMemory.preloadSync(context)
            CdnRegionPluginStore.read(context)
        }
        running = true
        CdnTransferRuntime.configure(buildParallelConfig(running, cache))
        compiledCustomRules = compileCdnCustomRules(cache.customRules)
        if (cache.experimentalRewriteEnabled) {
            AppScope.ioScope.launch {
                delay(1_500L)
                refreshIpLocationIfNeeded()
            }
        }
    }

    override suspend fun onDisable() {
        running = false
        CdnTransferRuntime.configure(false, false)
        activePlaybackSession = null
        signedHealth.update { SignedCdnHealth(null) }
        Logger.d(TAG, "CDN 属地优选已禁用")
    }

    override fun rewritePlaybackCandidates(
        videoUrls: List<String>,
        audioUrls: List<String>
    ): PlaybackCdnRewriteResult {
        val snapshot = cache
        CdnTransferRuntime.configure(buildParallelConfig(running, snapshot))
        CdnTransferRuntime.register(videoUrls, audioUrls)
        val originalCandidates = buildPlaybackCdnCandidates(videoUrls, audioUrls)
        publishActivePlaybackCandidates(originalCandidates)
        if (!snapshot.experimentalRewriteEnabled) {
            val network = currentNetwork
            CdnTransferRuntime.networkChanged(network?.toString().orEmpty())
            val initialCandidates = sortSafeSignedPlaybackCandidates(
                candidates = originalCandidates,
                healthByHost = currentSignedHealth(network),
                measuredHost = CdnSpeedTest.recommendedPreference()?.host,
            )
            val rankedUrls = CdnTransferRuntime.rank(initialCandidates.map { it.videoUrl })
            val safeCandidates = rankedUrls.mapNotNull { url -> initialCandidates.firstOrNull { it.videoUrl == url } }
            return PlaybackCdnRewriteResult(
                candidates = safeCandidates,
                regionLabel = null,
                cacheKeysByUrl = buildPlaybackCdnCacheKeys(safeCandidates)
            )
        }
        val customCandidates = rewritePlaybackCdnCandidatesForCompiledCustomRules(
            candidates = originalCandidates,
            compiledRules = compiledCustomRules
        )
        val hosts = if (snapshot.fallbackUsed) emptyList() else resolveCdnRegionHosts(
            region = snapshot.selectedRegion,
            cachedHosts = snapshot.selectedHosts,
            catalog = catalog,
            isp = snapshot.location.isp
        )
        val regionCandidates = rewritePlaybackCdnCandidatesForRegion(originalCandidates, hosts)
        val candidates = selectPlaybackCdnCandidatesForMode(
                customCandidates = customCandidates,
                regionCandidates = regionCandidates,
                originalCandidates = originalCandidates,
                strictCustomCdn = snapshot.strictCustomCdn,
                healthByHost = snapshot.healthByHost
            )
        return PlaybackCdnRewriteResult(
            candidates = candidates,
            regionLabel = snapshot.selectedRegion.takeIf { hosts.isNotEmpty() },
            cacheKeysByUrl = buildPlaybackCdnCacheKeys(candidates)
        )
    }

    override fun buildPlaybackCdnDiagnostics(
        videoUrls: List<String>,
        sources: List<PlaybackCdnCandidateSource>
    ): List<CdnLineDiagnostic> {
        val health = if (cache.experimentalRewriteEnabled) cache.healthByHost else currentSignedHealth(currentNetwork)
        return buildCdnLineDiagnostics(videoUrls, health, sources)
    }

    private fun currentSignedHealth(network: Network?): Map<String, CdnCandidateHealth> {
        val state = signedHealth.value
        if (network == null || state.network != network) return emptyMap()
        val now = System.currentTimeMillis()
        return state.byHost.mapValues { decayCdnHealth(it.value, now) }
    }

    private fun updateSignedHealth(
        network: Network?,
        host: String,
        transform: (CdnCandidateHealth) -> CdnCandidateHealth,
    ) {
        if (network == null) return
        val now = System.currentTimeMillis()
        signedHealth.update { state ->
            val byHost = if (state.network == network) state.byHost else emptyMap()
            val previous = decayCdnHealth(byHost[host] ?: CdnCandidateHealth(host = host), now)
            val updated = byHost + (host to transform(previous))
            val bounded = if (updated.size > MAX_SIGNED_CDN_HEALTH_HOSTS) {
                updated - updated.minBy { it.value.lastUpdatedAtMs }.key
            } else {
                updated
            }
            SignedCdnHealth(network, bounded)
        }
    }

    override suspend fun probePlaybackCdnCandidates(
        videoUrls: List<String>,
        sources: List<PlaybackCdnCandidateSource>
    ): List<CdnLineDiagnostic> {
        return probePlaybackCdnCandidatesInternal(
            videoUrls = videoUrls,
            sources = sources,
            ignoreCooldown = false
        )
    }

    private suspend fun probePlaybackCdnCandidatesInternal(
        videoUrls: List<String>,
        sources: List<PlaybackCdnCandidateSource>,
        ignoreCooldown: Boolean
    ): List<CdnLineDiagnostic> {
        val context = PluginManager.getContext()
        val now = System.currentTimeMillis()
        val experimental = cache.experimentalRewriteEnabled
        val network = currentNetwork
        val current = cache
        val health = if (experimental) current.healthByHost else currentSignedHealth(network)
        val candidates = resolveCdnProbeCandidates(
            urls = videoUrls,
            healthByHost = health,
            nowMs = now,
            limit = CdnProbeLimit(
                maxCandidates = 3,
                cooldownMs = if (ignoreCooldown) 0L else CDN_MANUAL_PROBE_COOLDOWN_MS
            )
        )
        var nextHealth = current.healthByHost
        candidates.filter { it.allowed }.forEach { candidate ->
            val result = probePlaybackUrl(candidate.url)
            val resultAt = System.currentTimeMillis()
            val recordResult: (CdnCandidateHealth) -> CdnCandidateHealth = { previous ->
                recordCdnProbeResult(previous, result.latencyMs, result.speedKbps, result.success, resultAt)
            }
            if (experimental) {
                val previous = nextHealth[candidate.host] ?: CdnCandidateHealth(host = candidate.host)
                nextHealth = nextHealth + (candidate.host to recordResult(previous))
            } else if (running && currentNetwork == network && !cache.experimentalRewriteEnabled) {
                updateSignedHealth(network, candidate.host, recordResult)
            }
        }
        if (experimental) {
            val next = cache.copy(healthByHost = nextHealth)
            cache = next
            CdnRegionPluginStore.write(context, next)
        }
        return buildPlaybackCdnDiagnostics(videoUrls, sources)
    }

    override fun recordPlaybackCdnEvent(url: String, event: CdnHealthEvent) {
        val host = hostFromCdnUrl(url)
        if (host.isBlank()) return
        val now = System.currentTimeMillis()
        if (event == CdnHealthEvent.BUFFERING || event == CdnHealthEvent.FIRST_FRAME_TIMEOUT) {
            CdnTransferRuntime.recordPlaybackStall()
        }
        val current = cache
        if (!current.experimentalRewriteEnabled) {
            updateSignedHealth(currentNetwork, host) { recordCdnHealthEvent(it, event, now) }
            return
        }
        val previous = decayCdnHealth(current.healthByHost[host] ?: CdnCandidateHealth(host = host), now)
        val next = current.copy(
            healthByHost = current.healthByHost + (host to recordCdnHealthEvent(previous, event, now))
        )
        cache = next
        AppScope.ioScope.launch {
            CdnRegionPluginStore.write(PluginManager.getContext(), next)
        }
    }

    override fun canUseParallelDownload(): Boolean = running && !cache.experimentalRewriteEnabled

    override suspend fun setParallelDownloadEnabled(enabled: Boolean) {
        setAccelerationMode(if (enabled) CdnAccelerationMode.ALWAYS else CdnAccelerationMode.OFF)
    }

    override suspend fun setAccelerationMode(mode: CdnAccelerationMode) {
        updateParallelCache {
            it.copy(
                parallelDownloadEnabled = mode != CdnAccelerationMode.OFF,
                accelerationMode = mode.storageValue,
            )
        }
    }

    override fun currentParallelConfig(): CdnParallelConfig = buildParallelConfig(running, cache)

    override suspend fun setParallelMirrorMode(mode: CdnParallelMirrorMode) {
        updateParallelCache { it.copy(parallelMirrorMode = mode.storageValue) }
    }

    override suspend fun setParallelConcurrencyPreset(preset: CdnConcurrencyPreset) {
        updateParallelCache { it.copy(parallelConcurrency = preset.storageValue) }
    }

    override suspend fun setParallelAllowCellular(allow: Boolean) {
        updateParallelCache { it.copy(parallelAllowCellular = allow) }
    }

    private suspend fun updateParallelCache(transform: (CdnRegionPluginCache) -> CdnRegionPluginCache) {
        val next = transform(cache)
        CdnRegionPluginStore.write(PluginManager.getContext(), next)
        cache = next
        CdnTransferRuntime.configure(buildParallelConfig(running, next))
    }

    private fun buildParallelConfig(active: Boolean, snapshot: CdnRegionPluginCache): CdnParallelConfig {
        val rawMode = CdnAccelerationMode.fromStorageValue(
            value = snapshot.accelerationMode.takeIf { it.isNotBlank() },
            legacyParallelEnabled = snapshot.parallelDownloadEnabled,
        )
        val effectiveMode = if (snapshot.experimentalRewriteEnabled) CdnAccelerationMode.OFF else rawMode
        val effectiveMirror = if (
            snapshot.accelerationMode.isBlank() &&
            !snapshot.parallelDownloadEnabled &&
            snapshot.parallelMirrorMode == CdnParallelMirrorMode.SAFE_SIGNED.storageValue
        ) {
            CdnParallelMirrorMode.AUTO_ADAPTIVE
        } else {
            CdnParallelMirrorMode.fromStorageValue(snapshot.parallelMirrorMode)
        }
        return CdnParallelConfig(
            active = active,
            parallel = effectiveMode != CdnAccelerationMode.OFF,
            accelerationMode = effectiveMode,
            mirrorMode = effectiveMirror,
            concurrencyPreset = CdnConcurrencyPreset.fromStorageValue(snapshot.parallelConcurrency),
            allowCellular = snapshot.parallelAllowCellular,
            customHosts = snapshot.parallelCustomHosts,
        )
    }

    override fun isAdaptivePrefetchEnabled(): Boolean {
        return cache.prefetchEnabled && !cache.experimentalRewriteEnabled
    }

    @Composable
    override fun SettingsContent() {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        var snapshot by remember { mutableStateOf(cache) }
        var catalogSnapshot by remember { mutableStateOf(catalog) }
        var probing by remember { mutableStateOf(false) }
        var customRules by remember(snapshot.customRules) { mutableStateOf(snapshot.customRules) }
        var strictCustomCdn by remember(snapshot.strictCustomCdn) { mutableStateOf(snapshot.strictCustomCdn) }
        val transfers by CdnTransferRuntime.state.collectAsStateWithLifecycle()
        var checkingPlayback by remember { mutableStateOf(false) }
        var prefetchEnabled by remember(snapshot.prefetchEnabled) { mutableStateOf(snapshot.prefetchEnabled) }
        var experimentalRewriteEnabled by remember(snapshot.experimentalRewriteEnabled) {
            mutableStateOf(snapshot.experimentalRewriteEnabled)
        }
        var customRuleError by remember { mutableStateOf<String?>(null) }
        var customParallelHostsInput by remember(snapshot.parallelCustomHosts) {
            mutableStateOf(snapshot.parallelCustomHosts.joinToString("\n"))
        }
        var customParallelHostsError by remember { mutableStateOf<String?>(null) }
        var activeCandidates by remember { mutableStateOf<List<PlaybackCdnCandidate>>(emptyList()) }
        var liveDiagnostics by remember { mutableStateOf<List<CdnLineDiagnostic>>(emptyList()) }

        LaunchedEffect(Unit) {
            catalogSnapshot = catalog.ifEmpty {
                loadCdnRegionCatalog(context).also { catalog = it }
            }
            snapshot = CdnRegionPluginStore.read(context).also { cache = it }
        }
        LaunchedEffect(Unit) {
            while (currentCoroutineContext().isActive) {
                val mediaUrl = com.android.purebilibili.feature.video.player.MiniPlayerManager
                    .getInstanceOrNull()?.player?.currentMediaItem?.localConfiguration?.uri?.toString()
                mediaUrl?.let(CdnTransferRuntime::observeMediaUrl)
                val session = activePlaybackSessionOrNull()
                val observed = CdnTransferRuntime.recentMediaUrls().map { url ->
                    PlaybackCdnCandidate(url, null, PlaybackCdnCandidateSource.ORIGINAL)
                }
                activeCandidates = observed.takeIf { it.isNotEmpty() } ?: session?.candidates.orEmpty()
                liveDiagnostics = buildPlaybackCdnDiagnostics(
                    activeCandidates.map { it.videoUrl }, activeCandidates.map { it.source }
                )
                delay(1_000L)
            }
        }
        val probeTarget = resolveSettingsProbeTarget(snapshot, catalogSnapshot)
        val regionText = snapshot.selectedRegion.ifBlank {
            probeTarget.region.ifBlank { stringResource(R.string.w15_cdn_miss) }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            AppText(
                text = stringResource(R.string.w15_cdn_safe_signed),
                style = MaterialTheme.typography.titleSmall,
                color = AppContentColors.primaryText()
            )
            AppText(
                text = stringResource(R.string.w15_cdn_safe_signed_desc),
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.secondaryText()
            )
            Spacer(modifier = Modifier.height(10.dp))
            val accelerationMode = CdnAccelerationMode.fromStorageValue(
                value = snapshot.accelerationMode.takeIf { it.isNotBlank() },
                legacyParallelEnabled = snapshot.parallelDownloadEnabled,
            )
            val mirrorMode = CdnParallelMirrorMode.fromStorageValue(snapshot.parallelMirrorMode)
            val concurrencyPreset = CdnConcurrencyPreset.fromStorageValue(snapshot.parallelConcurrency)
            CdnTransferPanel(
                state = transfers,
                diagnostics = liveDiagnostics,
                checking = checkingPlayback,
                canCheck = activeCandidates.isNotEmpty(),
                parallelEnabled = accelerationMode != CdnAccelerationMode.OFF,
                accelerationMode = accelerationMode,
                onAccelerationModeChange = { mode ->
                    val next = snapshot.copy(
                        parallelDownloadEnabled = mode != CdnAccelerationMode.OFF,
                        accelerationMode = mode.storageValue,
                    )
                    snapshot = next
                    cache = next
                    CdnTransferRuntime.configure(buildParallelConfig(running, next))
                    scope.launch { CdnRegionPluginStore.write(context, next) }
                },
                experimentalRewriteEnabled = snapshot.experimentalRewriteEnabled,
                onParallelChange = { enabled ->
                    val mode = if (enabled) CdnAccelerationMode.ALWAYS else CdnAccelerationMode.OFF
                    val next = snapshot.copy(
                        parallelDownloadEnabled = enabled,
                        accelerationMode = mode.storageValue,
                    )
                    snapshot = next
                    cache = next
                    CdnTransferRuntime.configure(buildParallelConfig(running, next))
                    scope.launch { CdnRegionPluginStore.write(context, next) }
                },
                mirrorMode = mirrorMode,
                concurrencyPreset = concurrencyPreset,
                allowCellular = snapshot.parallelAllowCellular,
                onMirrorModeChange = { nextMode ->
                    val next = snapshot.copy(parallelMirrorMode = nextMode.storageValue)
                    snapshot = next
                    cache = next
                    CdnTransferRuntime.configure(buildParallelConfig(running, next))
                    scope.launch { CdnRegionPluginStore.write(context, next) }
                },
                onConcurrencyPresetChange = { nextPreset ->
                    val next = snapshot.copy(parallelConcurrency = nextPreset.storageValue)
                    snapshot = next
                    cache = next
                    CdnTransferRuntime.configure(buildParallelConfig(running, next))
                    scope.launch { CdnRegionPluginStore.write(context, next) }
                },
                onAllowCellularChange = { allow ->
                    val next = snapshot.copy(parallelAllowCellular = allow)
                    snapshot = next
                    cache = next
                    CdnTransferRuntime.configure(buildParallelConfig(running, next))
                    scope.launch { CdnRegionPluginStore.write(context, next) }
                },
                onCheck = {
                    checkingPlayback = true
                    scope.launch {
                        try {
                            liveDiagnostics = probePlaybackCdnCandidatesInternal(
                                activeCandidates.map { it.videoUrl }, activeCandidates.map { it.source }, true
                            )
                            snapshot = cache
                        } finally {
                            checkingPlayback = false
                        }
                    }
                },
                onAvoid = CdnTransferRuntime::avoid,
                onRestore = CdnTransferRuntime::restoreRoutes,
                modifier = Modifier.fillMaxWidth()
            )
            if (accelerationMode != CdnAccelerationMode.OFF &&
                !snapshot.experimentalRewriteEnabled &&
                mirrorMode == CdnParallelMirrorMode.CUSTOM_HOSTS
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                AppOutlinedTextField(
                    value = customParallelHostsInput,
                    onValueChange = {
                        customParallelHostsInput = it
                        customParallelHostsError = null
                    },
                    label = { AppText(stringResource(R.string.w15_cdn_custom_hosts_label)) },
                    modifier = Modifier.fillMaxWidth()
                )
                customParallelHostsError?.let { error ->
                    AppText(
                        text = error,
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.error()
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                AppButton(
                    onClick = {
                        val (validHosts, invalidEntries) = parseCustomCdnHosts(customParallelHostsInput)
                        if (invalidEntries.isNotEmpty()) {
                            customParallelHostsError = context.getString(R.string.w15_cdn_invalid_host_err_fmt, invalidEntries.first())
                        } else {
                            val next = snapshot.copy(parallelCustomHosts = validHosts)
                            snapshot = next
                            cache = next
                            customParallelHostsInput = validHosts.joinToString("\n")
                            CdnTransferRuntime.configure(buildParallelConfig(running, next))
                            scope.launch { CdnRegionPluginStore.write(context, next) }
                        }
                    }
                ) {
                    AppText(stringResource(R.string.w15_cdn_save_hosts))
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                AppText(
                    text = stringResource(R.string.w15_cdn_adaptive_prefetch),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium
                )
                AppSwitch(
                    checked = prefetchEnabled,
                    onCheckedChange = { enabled ->
                        prefetchEnabled = enabled
                        val next = snapshot.copy(prefetchEnabled = enabled)
                        snapshot = next
                        cache = next
                        scope.launch { CdnRegionPluginStore.write(context, next) }
                    }
                )
            }
            AppText(
                text = stringResource(R.string.w15_cdn_adaptive_prefetch_desc),
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.secondaryText()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                AppText(
                    text = stringResource(R.string.w15_cdn_exp_rewrite),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium
                )
                AppSwitch(
                    checked = experimentalRewriteEnabled,
                    onCheckedChange = { enabled ->
                        experimentalRewriteEnabled = enabled
                        val next = snapshot.copy(experimentalRewriteEnabled = enabled)
                        CdnTransferRuntime.configure(buildParallelConfig(running, next))
                        snapshot = next
                        cache = next
                        scope.launch {
                            CdnRegionPluginStore.write(context, next)
                            if (enabled) withContext(Dispatchers.IO) { refreshIpLocationIfNeeded() }
                        }
                    }
                )
            }
            AppText(
                text = stringResource(R.string.w15_cdn_exp_rewrite_desc),
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.secondaryText()
            )
            if (experimentalRewriteEnabled) {
                val hostDiagnostics = buildCdnHostDiagnostics(
                    hosts = probeTarget.hosts.take(5),
                    healthByHost = snapshot.healthByHost
                )
                AppHorizontalDivider(modifier = Modifier.padding(top = 10.dp))
                Spacer(modifier = Modifier.height(12.dp))
                AppText(
                    text = stringResource(R.string.w15_cdn_exp_region_probe),
                    style = MaterialTheme.typography.titleSmall,
                    color = AppContentColors.primaryText()
                )
                AppText(
                    text = stringResource(R.string.w15_cdn_region_summary_fmt, snapshot.location.province.ifBlank { stringResource(R.string.w15_unknown) }, snapshot.location.city.ifBlank { stringResource(R.string.w15_unknown) }, snapshot.location.isp.ifBlank { stringResource(R.string.w15_unknown) }, regionText),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText()
                )
                Spacer(modifier = Modifier.height(8.dp))
                hostDiagnostics.forEachIndexed { index, diagnostic ->
                    AppText(
                        text = "${index + 1}. ${diagnostic.host} · ${formatCdnHostDiagnostic(diagnostic)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.primaryText()
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                AppButton(
                    enabled = !probing && probeTarget.hosts.isNotEmpty(),
                    onClick = {
                        probing = true
                        scope.launch {
                            snapshot = probeSelectedHosts(context, snapshot, probeTarget)
                            probing = false
                        }
                    }
                ) {
                    AppText(stringResource(if (probing) R.string.w15_cdn_probing else R.string.w15_cdn_probe_exp))
                }
                AppHorizontalDivider(modifier = Modifier.padding(top = 10.dp))
                Spacer(modifier = Modifier.height(12.dp))
                AppText(
                    text = stringResource(R.string.w15_cdn_adv_url_replace),
                    style = MaterialTheme.typography.titleSmall,
                    color = AppContentColors.primaryText()
                )
                AppText(
                    text = stringResource(R.string.w15_cdn_adv_url_replace_desc),
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText()
                )
                Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                AppText(
                    text = stringResource(R.string.w15_cdn_strict_custom),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium
                )
                AppSwitch(
                    checked = strictCustomCdn,
                    onCheckedChange = { strictCustomCdn = it }
                )
            }
            AppText(
                text = stringResource(R.string.w15_cdn_strict_custom_desc),
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.secondaryText()
            )
            customRules.forEachIndexed { index, rule ->
                Spacer(modifier = Modifier.height(8.dp))
                CdnCustomRuleEditor(
                    index = index,
                    rule = rule,
                    canMoveUp = index > 0,
                    canMoveDown = index < customRules.lastIndex,
                    onChange = { updated ->
                        customRules = customRules.toMutableList().also { it[index] = updated }
                        customRuleError = null
                    },
                    onMoveUp = {
                        customRules = customRules.toMutableList().also { rules ->
                            rules[index] = rules[index - 1].also { rules[index - 1] = rules[index] }
                        }
                    },
                    onMoveDown = {
                        customRules = customRules.toMutableList().also { rules ->
                            rules[index] = rules[index + 1].also { rules[index + 1] = rules[index] }
                        }
                    },
                    onRemove = {
                        customRules = customRules.filterIndexed { itemIndex, _ -> itemIndex != index }
                        customRuleError = null
                    }
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row {
                AppButton(onClick = {
                    customRules = customRules + CdnCustomRule(enabled = false)
                    customRuleError = null
                }) {
                    AppText(stringResource(R.string.w15_cdn_add_rule))
                }
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                AppButton(onClick = {
                    val error = validateCdnCustomRules(customRules)
                        .firstOrNull { it.error != null }
                        ?.error
                    if (error != null) {
                        customRuleError = error
                    } else {
                        val next = snapshot.copy(
                            customRules = customRules,
                            strictCustomCdn = strictCustomCdn
                        )
                        snapshot = next
                        cache = next
                        compiledCustomRules = compileCdnCustomRules(next.customRules)
                        scope.launch { CdnRegionPluginStore.write(context, next) }
                    }
                }) {
                    AppText(stringResource(R.string.w15_cdn_save_rules))
                }
            }
            customRuleError?.let { error ->
                AppText(
                    text = error,
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.error()
                )
            }
            AppHorizontalDivider(modifier = Modifier.padding(top = 10.dp))
            }
        }
    }

    private fun publishActivePlaybackCandidates(candidates: List<PlaybackCdnCandidate>) {
        activePlaybackSession = CdnActivePlaybackSession(
            candidates = candidates.distinctBy { it.videoUrl }.take(3),
            updatedAtMs = System.currentTimeMillis()
        )
    }

    private fun activePlaybackSessionOrNull(): CdnActivePlaybackSession? {
        val session = activePlaybackSession ?: return null
        return session.takeIf {
            System.currentTimeMillis() - it.updatedAtMs <= CDN_ACTIVE_PLAYBACK_SESSION_TTL_MS
        }
    }

    private fun formatCdnLineDiagnostic(diagnostic: CdnLineDiagnostic): String {
        return buildList {
            diagnostic.latencyMs?.let { add("${it}ms") }
            diagnostic.speedKbps?.let { add("${it}Kbps") }
            add(diagnostic.statusLabel)
            if (diagnostic.errorCount > 0) add(localizedString(R.string.w15_cdn_diag_err_fmt, "失败 ${diagnostic.errorCount}", diagnostic.errorCount))
            if (diagnostic.bufferingCount > 0) add(localizedString(R.string.w15_cdn_diag_buf_fmt, "缓冲 ${diagnostic.bufferingCount}", diagnostic.bufferingCount))
        }.distinct().joinToString(" · ")
    }

    @Composable
    private fun CdnCustomRuleEditor(
        index: Int,
        rule: CdnCustomRule,
        canMoveUp: Boolean,
        canMoveDown: Boolean,
        onChange: (CdnCustomRule) -> Unit,
        onMoveUp: () -> Unit,
        onMoveDown: () -> Unit,
        onRemove: () -> Unit
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row {
                AppText(
                    text = stringResource(R.string.w15_cdn_rule_n_fmt, index + 1),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium
                )
                AppText(stringResource(R.string.w15_enable), style = MaterialTheme.typography.bodySmall)
                AppSwitch(checked = rule.enabled, onCheckedChange = { onChange(rule.copy(enabled = it)) })
            }
            AppOutlinedTextField(
                value = rule.pattern,
                onValueChange = { onChange(rule.copy(pattern = it)) },
                label = { AppText(stringResource(R.string.w15_cdn_regex_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(4.dp))
            AppOutlinedTextField(
                value = rule.replacement,
                onValueChange = { onChange(rule.copy(replacement = it)) },
                label = { AppText(stringResource(R.string.w15_cdn_replace_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row {
                AppButton(enabled = canMoveUp, onClick = onMoveUp) { AppText(stringResource(R.string.w15_move_up)) }
                Spacer(modifier = Modifier.padding(horizontal = 2.dp))
                AppButton(enabled = canMoveDown, onClick = onMoveDown) { AppText(stringResource(R.string.w15_move_down)) }
                Spacer(modifier = Modifier.padding(horizontal = 2.dp))
                AppButton(onClick = onRemove) { AppText(stringResource(R.string.w15_delete)) }
            }
        }
    }

    private suspend fun probeSelectedHosts(
        context: Context,
        current: CdnRegionPluginCache,
        target: CdnSettingsProbeTarget
    ): CdnRegionPluginCache {
        var nextHealth = current.healthByHost
        val now = System.currentTimeMillis()
        target.hosts.take(5).forEach { host ->
            val previous = nextHealth[host] ?: CdnCandidateHealth(host = host)
            val elapsed = now - previous.lastProbeAtMs
            if (previous.lastProbeAtMs > 0L && elapsed < CDN_MANUAL_PROBE_COOLDOWN_MS) {
                return@forEach
            }
            val result = probeHostTlsPort(host)
            nextHealth = nextHealth + (
                host to recordCdnProbeResult(
                    current = previous,
                    latencyMs = result.latencyMs,
                    speedKbps = null,
                    success = result.success,
                    nowMs = System.currentTimeMillis()
                )
            )
        }
        val nextRegion = current.selectedRegion.ifBlank { target.region }
        val nextHosts = current.selectedHosts.ifEmpty { target.hosts }
        return current.copy(
            selectedRegion = nextRegion,
            selectedHosts = nextHosts,
            fallbackUsed = current.fallbackUsed && nextRegion.isBlank(),
            healthByHost = nextHealth
        ).also {
            cache = it
            CdnRegionPluginStore.write(context, it)
        }
    }

    private fun resolveSettingsProbeTarget(
        snapshot: CdnRegionPluginCache,
        catalogSnapshot: Map<String, List<String>>
    ): CdnSettingsProbeTarget {
        val selectedHosts = resolveCdnRegionHosts(
            region = snapshot.selectedRegion,
            cachedHosts = snapshot.selectedHosts,
            catalog = catalogSnapshot,
            isp = snapshot.location.isp
        )
        if (selectedHosts.isNotEmpty()) {
            return CdnSettingsProbeTarget(
                region = snapshot.selectedRegion,
                hosts = selectedHosts
            )
        }

        val selection = selectCdnRegionForLocation(
            location = snapshot.location,
            catalog = catalogSnapshot
        )
        return CdnSettingsProbeTarget(
            region = selection.region,
            hosts = selection.hosts
        )
    }

    private fun formatCdnHostDiagnostic(diagnostic: CdnHostDiagnostic): String {
        val parts = buildList {
            if (diagnostic.latencyMs != null) {
                add(localizedString(R.string.w15_cdn_latency_fmt, "延迟 ${diagnostic.latencyMs}ms", diagnostic.latencyMs))
            }
            if (diagnostic.speedKbps != null) {
                add(localizedString(R.string.w15_cdn_speed_fmt, "速度 ${diagnostic.speedKbps}Kbps", diagnostic.speedKbps))
            }
            when {
                diagnostic.lastProbeAtMs > 0L && diagnostic.latencyMs == null -> add(localizedString(R.string.w15_cdn_probe_failed, "检测失败"))
                diagnostic.lastProbeAtMs <= 0L -> add(localizedString(R.string.w15_cdn_unprobed, "未检测"))
            }
            add(diagnostic.statusLabel)
            if (diagnostic.errorCount > 0) {
                add(localizedString(R.string.w15_cdn_err_times_fmt, "失败 ${diagnostic.errorCount} 次", diagnostic.errorCount))
            }
        }
        return parts.distinct().joinToString(" · ")
    }

    private suspend fun probePlaybackUrl(url: String): CdnProbeMeasure {
        return try {
            val sample = readExactCdnRange(
                CdnPlaybackDataSource.rangeClient, url, CdnByteRange(0, CDN_PROBE_SAMPLE_BYTES - 1L)
            )
            CdnProbeMeasure(
                success = true,
                latencyMs = sample.firstByteMs,
                speedKbps = (sample.bytes.size * 8L / sample.elapsedMs).coerceAtLeast(1)
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: java.io.IOException) {
            Logger.w(TAG, "CDN 播放候选检测失败: ${hostFromCdnUrl(url)} ${error.javaClass.simpleName}")
            CdnProbeMeasure(false, null, null)
        }
    }

    private suspend fun probeHostTlsPort(host: String): CdnProbeMeasure {
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val startedAt = System.nanoTime()
            runCatching {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(host, 443), 3_000)
                }
                val elapsedMs = ((System.nanoTime() - startedAt) / 1_000_000L).coerceAtLeast(1L)
                CdnProbeMeasure(success = true, latencyMs = elapsedMs, speedKbps = null)
            }.getOrElse { error ->
                if (error is CancellationException) throw error
                Logger.w(TAG, "CDN host 检测失败: $host ${error.message}")
                CdnProbeMeasure(success = false, latencyMs = null, speedKbps = null)
            }
        }
    }

    private suspend fun refreshIpLocationIfNeeded() {
        val context = PluginManager.getContext()
        if (!running || !cache.experimentalRewriteEnabled) return
        val loadedCatalog = catalog.ifEmpty {
            loadCdnRegionCatalog(context).also { catalog = it }
        }
        if (loadedCatalog.isEmpty()) return
        val current = cache
        val hasSelection = hasUsableCdnRegionSelection(
            region = current.selectedRegion,
            cachedHosts = current.selectedHosts,
            catalog = loadedCatalog
        )

        if (!shouldRefreshCdnIpLocation(
                enabled = true,
                nowMs = System.currentTimeMillis(),
                lastRefreshMs = current.refreshedAtMs,
                hasSelection = hasSelection && !current.fallbackUsed
            )
        ) {
            val resolvedHosts = resolveCdnRegionHosts(
                region = current.selectedRegion,
                cachedHosts = current.selectedHosts,
                catalog = loadedCatalog,
                isp = current.location.isp
            )
            if (current.selectedHosts != resolvedHosts) {
                val corrected = current.copy(
                    selectedHosts = resolvedHosts
                )
                cache = corrected
                CdnRegionPluginStore.write(context, corrected)
            }
            return
        }

        try {
            val response = NetworkModule.api.getIpZone()
            val data = response.data
            if (response.code != 0 || data == null) {
                error(response.message.ifBlank { localizedString(R.string.w15_cdn_ip_api_err_fmt, "IP 属地接口返回 code=${response.code}", response.code) })
            }

            val location = IpLocationSnapshot(
                addr = data.addr,
                country = data.country,
                province = data.province,
                city = data.city,
                isp = data.isp
            )
            val selection = selectCdnRegionForLocation(
                location = location,
                catalog = loadedCatalog
            )
            if (!running || !cache.experimentalRewriteEnabled) return
            val next = cache.copy(
                location = location,
                selectedRegion = selection.region,
                selectedHosts = selection.hosts,
                fallbackRegion = "",
                fallbackUsed = selection.fallbackUsed,
                refreshedAtMs = System.currentTimeMillis(),
                lastError = null
            )
            cache = next
            CdnRegionPluginStore.write(context, next)
            Logger.d(
                TAG,
                "CDN 属地刷新成功: ip=${maskIpAddressForLog(location.addr)}, " +
                    "${location.country}/${location.province}/${location.city}, isp=${location.isp.ifBlank { "未知" }} -> " +
                    (selection.region.ifBlank { "未命中" })
            )
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (!running || !cache.experimentalRewriteEnabled) return
            val preserved = cache.copy(lastError = e.message ?: e.javaClass.simpleName)
            cache = preserved
            CdnRegionPluginStore.write(context, preserved)
            Logger.w(TAG, "CDN 属地刷新失败，保留旧缓存: ${e.message}")
        }
    }
}

@Serializable
internal data class CdnRegionPluginCache(
    val location: IpLocationSnapshot = IpLocationSnapshot(),
    val selectedRegion: String = "",
    val selectedHosts: List<String> = emptyList(),
    val fallbackRegion: String = "",
    val fallbackUsed: Boolean = false,
    val refreshedAtMs: Long = 0L,
    val lastError: String? = null,
    val healthByHost: Map<String, CdnCandidateHealth> = emptyMap(),
    val customRules: List<CdnCustomRule> = emptyList(),
    val strictCustomCdn: Boolean = false,
    val prefetchEnabled: Boolean = false,
    val parallelDownloadEnabled: Boolean = false,
    val accelerationMode: String = "",
    val experimentalRewriteEnabled: Boolean = false,
    val parallelMirrorMode: String = CdnParallelMirrorMode.AUTO_ADAPTIVE.storageValue,
    val parallelConcurrency: Int = CdnConcurrencyPreset.CONSERVATIVE.storageValue,
    val parallelAllowCellular: Boolean = false,
    val parallelCustomHosts: List<String> = emptyList()
)

internal object CdnRegionPluginStore {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun read(context: Context): CdnRegionPluginCache {
        val raw = PluginStore.getConfigJson(context, BuiltinPluginIds.PLAYBACK_CDN) ?: return CdnRegionPluginCache()
        val stored = runCatching { json.decodeFromString<CdnRegionPluginCache>(raw) }
            .getOrDefault(CdnRegionPluginCache())
        val now = System.currentTimeMillis()
        return stored.copy(healthByHost = stored.healthByHost.mapValues { decayCdnHealth(it.value, now) })
    }

    suspend fun write(context: Context, cache: CdnRegionPluginCache) {
        PluginStore.setConfigJson(
            context = context,
            pluginId = BuiltinPluginIds.PLAYBACK_CDN,
            configJson = json.encodeToString(cache)
        )
    }
}

internal fun loadCdnRegionCatalog(context: Context): Map<String, List<String>> {
    return runCatching {
        context.resources.openRawResource(R.raw.cdn_region_catalog).bufferedReader().use { reader ->
            Json.decodeFromString<Map<String, List<String>>>(reader.readText())
        }.filterValues { hosts -> hosts.any { it.isNotBlank() } }
            .mapValues { (_, hosts) -> hosts.filter { it.isNotBlank() }.distinct() }
    }.getOrElse { error ->
        Logger.w(TAG, "读取 CDN catalog 失败: ${error.message}")
        emptyMap()
    }
}
