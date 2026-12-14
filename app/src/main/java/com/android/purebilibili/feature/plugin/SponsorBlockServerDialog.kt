package com.android.purebilibili.feature.plugin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppRadioButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppTextField
import com.android.purebilibili.core.ui.components.appActionWithFeedback
import com.android.purebilibili.core.ui.components.appVerticalScroll
import com.android.purebilibili.core.ui.resolveAppContentDialogLayoutPolicy
import com.android.purebilibili.data.repository.SponsorBlockNodeHealthState
import com.android.purebilibili.data.repository.SponsorBlockNodeRouterStatus
import com.android.purebilibili.data.repository.SponsorBlockRepository
import com.android.purebilibili.data.repository.SponsorBlockServerCatalogSnapshot
import com.android.purebilibili.data.repository.SponsorBlockServerNode
import com.android.purebilibili.data.repository.builtinSponsorBlockServerNodes
import com.android.purebilibili.data.repository.pickFastestReachableSponsorServer
import com.android.purebilibili.data.repository.sortSponsorServerNodesByLatency
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class SponsorBlockServerChoice(val labelRes: Int, val url: String?) {
    PRIMARY(R.string.w15_sb_server_primary, SponsorBlockRepository.DEFAULT_BASE_URL),
    BACKUP(R.string.w15_sb_server_backup, SponsorBlockRepository.BACKUP_BASE_URL),
    CUSTOM(R.string.w15_sb_server_custom, null),
}

internal fun sponsorBlockServerChoice(url: String): SponsorBlockServerChoice =
    SponsorBlockServerChoice.entries.firstOrNull { it.url == url } ?: SponsorBlockServerChoice.CUSTOM

internal data class SponsorBlockServerCheck(val url: String, val status: SponsorBlockRepository.ServerStatus)

internal fun mergeSponsorBlockOfficialNodes(
    catalogNodes: List<SponsorBlockServerNode>,
): List<SponsorBlockServerNode> {
    val byUrl = catalogNodes.associateBy { it.baseUrl }
    return builtinSponsorBlockServerNodes().map { builtin ->
        byUrl[builtin.baseUrl] ?: builtin
    }
}

internal fun filterSponsorBlockCommunityMirrors(
    catalogNodes: List<SponsorBlockServerNode>,
): List<SponsorBlockServerNode> {
    val officialUrls = setOf(
        SponsorBlockRepository.DEFAULT_BASE_URL,
        SponsorBlockRepository.BACKUP_BASE_URL,
    )
    return catalogNodes.filter { it.baseUrl !in officialUrls }
}

internal fun formatSponsorBlockServerSubtitle(
    savedServer: String,
    catalog: SponsorBlockServerCatalogSnapshot?,
    primaryLabel: String,
    backupLabel: String,
): String {
    return when (savedServer) {
        SponsorBlockRepository.DEFAULT_BASE_URL -> primaryLabel
        SponsorBlockRepository.BACKUP_BASE_URL -> backupLabel
        else -> {
            val matched = catalog?.nodes?.firstOrNull { it.baseUrl == savedServer }
            val host = matched?.hostLabel ?: savedServer
                .removePrefix("https://")
                .removePrefix("http://")
                .removeSuffix("/api")
            if (matched != null && matched.region.isNotBlank()) "$host · ${matched.region}" else host
        }
    }
}

internal fun selectFastestFallbackSponsorServers(
    primaryUrl: String,
    nodes: List<SponsorBlockServerNode>,
    statuses: Map<String, SponsorBlockRepository.ServerStatus>,
    maxCount: Int = 3,
): List<String> {
    val normalizedPrimary = primaryUrl.trimEnd('/')
    val reachable = nodes.mapNotNull { node ->
        if (node.baseUrl == normalizedPrimary) return@mapNotNull null
        val latency = statuses[node.baseUrl]?.takeIf { it.reachable }?.latencyMs ?: return@mapNotNull null
        node to latency
    }
    if (reachable.isEmpty() || maxCount <= 0) return emptyList()
    val ordered = reachable.sortedWith(
        compareBy<Pair<SponsorBlockServerNode, Long>>(
            { (node, _) -> if (node.isReadOnly) 1 else 0 },
            { (_, latency) -> latency },
        ),
    )
    return ordered.map { it.first.baseUrl }.distinct().take(maxCount)
}

internal fun formatSponsorBlockServerNodeMeta(
    node: SponsorBlockServerNode,
    mirrorLabel: String,
    readOnlyLabel: String,
    fallbackLabel: String? = null,
    routerStatusLabel: String? = null,
): String {
    val parts = mutableListOf<String>()
    if (node.region.isNotBlank()) parts += node.region
    if (!node.isPrimary) parts += mirrorLabel
    if (node.isReadOnly) parts += readOnlyLabel
    if (!fallbackLabel.isNullOrBlank()) parts += fallbackLabel
    if (!routerStatusLabel.isNullOrBlank()) parts += routerStatusLabel
    if (node.ipStack.equals("IPv6", ignoreCase = true)) parts += "IPv6"
    if (!node.isPrimary && node.providerName.isNotBlank()) parts += node.providerName
    return parts.joinToString(" · ")
}

@Composable
internal fun SponsorBlockServerDialog(
    savedServer: String,
    savedFallbackServers: List<String>,
    savedCheck: SponsorBlockServerCheck?,
    checkingServer: String?,
    onDismiss: () -> Unit,
    onSave: (String, List<String>, SponsorBlockServerCheck?) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val initialCatalog = remember { SponsorBlockRepository.cachedCommunityServerCatalog() }
    var catalog by remember { mutableStateOf(initialCatalog) }
    var loadingCatalog by remember { mutableStateOf(initialCatalog == null) }
    var catalogLoadFailed by remember { mutableStateOf(false) }

    val officialNodes = remember(catalog) {
        mergeSponsorBlockOfficialNodes(catalog?.nodes.orEmpty())
    }
    val initialPresetUrl = remember(savedServer, initialCatalog) {
        val knownUrls = buildSet {
            add(SponsorBlockRepository.DEFAULT_BASE_URL)
            add(SponsorBlockRepository.BACKUP_BASE_URL)
            initialCatalog?.nodes?.forEach { add(it.baseUrl) }
        }
        savedServer.takeIf { it in knownUrls }
    }
    var selectedPresetUrl by rememberSaveable(savedServer) { mutableStateOf(initialPresetUrl) }
    var customUrl by rememberSaveable(savedServer) {
        mutableStateOf(savedServer.takeIf { initialPresetUrl == null }.orEmpty())
    }
    var fallbackServers by remember(savedFallbackServers) { mutableStateOf(savedFallbackServers) }
    var userTouchedSelection by remember { mutableStateOf(false) }
    var routerVersion by remember { mutableIntStateOf(0) }

    var probeResults by remember(savedCheck) {
        mutableStateOf(
            if (savedCheck != null) mapOf(savedCheck.url to savedCheck.status) else emptyMap()
        )
    }
    var probingUrls by remember { mutableStateOf<Set<String>>(emptySet()) }
    var benchmarkJob by remember { mutableStateOf<Job?>(null) }
    var benchmarkTotal by remember { mutableIntStateOf(0) }
    var benchmarkDone by remember { mutableIntStateOf(0) }
    var benchmarkCompleted by remember { mutableStateOf(false) }
    var singleCheckJob by remember { mutableStateOf<Job?>(null) }

    val mirrorNodes = remember(catalog, probeResults) {
        sortSponsorServerNodesByLatency(
            nodes = filterSponsorBlockCommunityMirrors(catalog?.nodes.orEmpty()),
            statuses = probeResults,
        )
    }
    val allCatalogNodes = remember(officialNodes, mirrorNodes) { officialNodes + mirrorNodes }

    val selectedUrl = selectedPresetUrl ?: remember(customUrl) {
        normalizeSponsorBlockServerUrl(customUrl)?.let(::resolveSponsorBlockServerUrl)
    }
    val selectedStatus = selectedUrl?.let { url ->
        probeResults[url] ?: savedCheck?.takeIf { it.url == url }?.status
    }
    val checkingSelected = singleCheckJob != null ||
        (selectedUrl != null && (selectedUrl in probingUrls || selectedUrl == checkingServer))
    val benchmarking = benchmarkJob != null
    val fastestNode = remember(allCatalogNodes, probeResults) {
        pickFastestReachableSponsorServer(allCatalogNodes, probeResults)
    }
    val routerStatuses = remember(allCatalogNodes, probeResults, routerVersion, selectedUrl) {
        val urls = buildList {
            allCatalogNodes.forEach { add(it.baseUrl) }
            if (selectedUrl != null) add(selectedUrl)
        }
        SponsorBlockRepository.serverRouterStatus(urls)
    }
    val hasOpenCircuit = remember(routerStatuses) {
        routerStatuses.values.any { it.healthState == SponsorBlockNodeHealthState.OPEN }
    }
    val effectiveFallbacks = remember(fallbackServers, selectedUrl) {
        val primary = selectedUrl?.trimEnd('/')
        fallbackServers.filter { it != primary }
    }

    fun cancelSingleCheck() {
        singleCheckJob?.cancel()
        singleCheckJob = null
    }

    fun cancelBenchmark() {
        benchmarkJob?.cancel()
        benchmarkJob = null
        probingUrls = emptySet()
    }

    fun loadCatalog(forceRefresh: Boolean) {
        scope.launch {
            loadingCatalog = true
            catalogLoadFailed = false
            val result = SponsorBlockRepository.fetchCommunityServerCatalog(forceRefresh = forceRefresh)
            result.onSuccess { snapshot ->
                catalog = snapshot
                catalogLoadFailed = false
                if (!userTouchedSelection && selectedPresetUrl == null &&
                    snapshot.nodes.any { it.baseUrl == savedServer }
                ) {
                    selectedPresetUrl = savedServer
                }
            }.onFailure {
                catalogLoadFailed = true
            }
            loadingCatalog = false
        }
    }

    LaunchedEffect(Unit) {
        if (catalog == null) loadCatalog(forceRefresh = false)
    }

    fun startBenchmarkAll() {
        cancelSingleCheck()
        cancelBenchmark()
        val targets = buildList {
            allCatalogNodes.forEach { add(it.baseUrl) }
            if (selectedPresetUrl == null && selectedUrl != null) add(selectedUrl)
        }.distinct()
        if (targets.isEmpty()) return
        benchmarkTotal = targets.size
        benchmarkDone = 0
        benchmarkCompleted = false
        probingUrls = targets.toSet()
        benchmarkJob = scope.launch {
            try {
                SponsorBlockRepository.benchmarkServers(targets) { url, status ->
                    withContext(Dispatchers.Main.immediate) {
                        probeResults = probeResults + (url to status)
                        probingUrls = probingUrls - url
                        benchmarkDone += 1
                    }
                }
                ensureActive()
                benchmarkCompleted = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                probingUrls = emptySet()
                benchmarkJob = null
            }
        }
    }

    fun checkSingleSelected() {
        val url = selectedUrl ?: return
        cancelSingleCheck()
        probingUrls = probingUrls + url
        singleCheckJob = scope.launch {
            try {
                val status = SponsorBlockRepository.checkServerStatus(url)
                ensureActive()
                probeResults = probeResults + (url to status)
            } finally {
                probingUrls = probingUrls - url
                singleCheckJob = null
            }
        }
    }

    AppAlertDialog(
        onDismissRequest = {
            cancelBenchmark()
            cancelSingleCheck()
            onDismiss()
        },
        contentLayout = resolveAppContentDialogLayoutPolicy(),
        title = { AppText(stringResource(R.string.w15_sb_community_server)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .appVerticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SponsorBlockServerActionRow(
                    benchmarking = benchmarking,
                    loadingCatalog = loadingCatalog,
                    canCheckSelected = selectedUrl != null && !checkingSelected && !benchmarking,
                    fastestNode = fastestNode,
                    hasOpenCircuit = hasOpenCircuit,
                    hasFallbacks = effectiveFallbacks.isNotEmpty(),
                    onBenchmarkToggle = {
                        if (benchmarking) cancelBenchmark() else startBenchmarkAll()
                    },
                    onPickFastest = { fastest ->
                        cancelSingleCheck()
                        userTouchedSelection = true
                        selectedPresetUrl = fastest.baseUrl
                        fallbackServers = selectFastestFallbackSponsorServers(
                            primaryUrl = fastest.baseUrl,
                            nodes = allCatalogNodes,
                            statuses = probeResults,
                        )
                    },
                    onClearFallbacks = { fallbackServers = emptyList() },
                    onResetCircuit = {
                        SponsorBlockRepository.resetServerRouter()
                        routerVersion += 1
                    },
                    onRefreshCatalog = { loadCatalog(forceRefresh = true) },
                    onCheckSelected = ::checkSingleSelected,
                )

                SponsorBlockServerStatusBanner(
                    benchmarking = benchmarking,
                    benchmarkDone = benchmarkDone,
                    benchmarkTotal = benchmarkTotal,
                    benchmarkCompleted = benchmarkCompleted,
                    allNodes = allCatalogNodes,
                    probeResults = probeResults,
                    fastestNode = fastestNode,
                    checkingSelected = checkingSelected,
                    selectedUrl = selectedUrl,
                    selectedStatus = selectedStatus,
                )

                Column(Modifier.fillMaxWidth().selectableGroup()) {
                    SponsorBlockServerSectionLabel(stringResource(R.string.w15_sb_server_sec_official))
                    officialNodes.forEach { node ->
                        val title = when (node.baseUrl) {
                            SponsorBlockRepository.DEFAULT_BASE_URL -> stringResource(R.string.w15_sb_server_primary)
                            SponsorBlockRepository.BACKUP_BASE_URL -> stringResource(R.string.w15_sb_server_backup)
                            else -> node.hostLabel
                        }
                        val meta = formatSponsorBlockServerNodeMeta(
                            node = node,
                            mirrorLabel = stringResource(R.string.w15_sb_server_role_mirror),
                            readOnlyLabel = stringResource(R.string.w15_sb_server_mode_readonly),
                            fallbackLabel = if (node.baseUrl in effectiveFallbacks) {
                                stringResource(R.string.w15_sb_server_as_fallback)
                            } else null,
                            routerStatusLabel = routerStatusLabel(routerStatuses[node.baseUrl]),
                        )
                        val subtitle = if (meta.isNotBlank()) "${node.hostLabel} · $meta" else node.hostLabel
                        SponsorBlockServerNodeOption(
                            title = title,
                            subtitle = subtitle,
                            selected = selectedPresetUrl == node.baseUrl,
                            probing = node.baseUrl in probingUrls || node.baseUrl == checkingServer,
                            status = probeResults[node.baseUrl] ?: savedCheck?.takeIf { it.url == node.baseUrl }?.status,
                            referenceLatencyMs = node.referenceLatencyMs,
                            onSelect = {
                                if (selectedPresetUrl != node.baseUrl) {
                                    cancelSingleCheck()
                                    userTouchedSelection = true
                                    selectedPresetUrl = node.baseUrl
                                }
                            },
                        )
                    }

                    AppHorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    val communityTitle = if (mirrorNodes.isNotEmpty()) {
                        stringResource(R.string.w15_sb_server_sec_community_fmt, mirrorNodes.size)
                    } else {
                        stringResource(R.string.w15_sb_server_sec_community)
                    }
                    SponsorBlockServerSectionLabel(communityTitle)

                    when {
                        loadingCatalog && mirrorNodes.isEmpty() -> {
                            AppText(
                                text = stringResource(R.string.w15_sb_server_loading_list),
                                modifier = Modifier.padding(vertical = 6.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                                textAlign = TextAlign.Start,
                            )
                        }
                        catalogLoadFailed && mirrorNodes.isEmpty() -> {
                            AppText(
                                text = stringResource(R.string.w15_sb_server_list_failed),
                                modifier = Modifier.padding(vertical = 6.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Start,
                            )
                        }
                        else -> {
                            mirrorNodes.forEach { node ->
                                val meta = formatSponsorBlockServerNodeMeta(
                                    node = node,
                                    mirrorLabel = stringResource(R.string.w15_sb_server_role_mirror),
                                    readOnlyLabel = stringResource(R.string.w15_sb_server_mode_readonly),
                                    fallbackLabel = if (node.baseUrl in effectiveFallbacks) {
                                        stringResource(R.string.w15_sb_server_as_fallback)
                                    } else null,
                                    routerStatusLabel = routerStatusLabel(routerStatuses[node.baseUrl]),
                                )
                                SponsorBlockServerNodeOption(
                                    title = node.hostLabel,
                                    subtitle = meta.ifBlank { null },
                                    selected = selectedPresetUrl == node.baseUrl,
                                    probing = node.baseUrl in probingUrls || node.baseUrl == checkingServer,
                                    status = probeResults[node.baseUrl]
                                        ?: savedCheck?.takeIf { it.url == node.baseUrl }?.status,
                                    referenceLatencyMs = node.referenceLatencyMs,
                                    onSelect = {
                                        if (selectedPresetUrl != node.baseUrl) {
                                            cancelSingleCheck()
                                            userTouchedSelection = true
                                            selectedPresetUrl = node.baseUrl
                                        }
                                    },
                                )
                            }
                        }
                    }

                    AppHorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    SponsorBlockCustomServerSection(
                        selected = selectedPresetUrl == null,
                        customUrl = customUrl,
                        selectedUrl = selectedUrl,
                        probing = selectedPresetUrl == null && selectedUrl != null && selectedUrl in probingUrls,
                        status = if (selectedPresetUrl == null) selectedStatus else null,
                        onSelect = {
                            if (selectedPresetUrl != null) {
                                cancelSingleCheck()
                                userTouchedSelection = true
                                selectedPresetUrl = null
                            }
                        },
                        onCustomUrlChange = { next ->
                            cancelSingleCheck()
                            userTouchedSelection = true
                            customUrl = next
                        },
                    )
                }

                AppText(
                    text = if (effectiveFallbacks.isNotEmpty()) {
                        stringResource(R.string.w15_sb_server_fallback_count_fmt, effectiveFallbacks.size)
                    } else {
                        stringResource(R.string.w15_sb_server_fallback_note)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    textAlign = TextAlign.Start,
                )
            }
        },
        dismissButton = {
            AppDialogAction(
                onClick = {
                    cancelBenchmark()
                    cancelSingleCheck()
                    onDismiss()
                },
            ) { AppText(stringResource(R.string.w15_cancel)) }
        },
        confirmButton = {
            AppDialogAction(
                enabled = selectedUrl != null,
                onClick = {
                    cancelBenchmark()
                    cancelSingleCheck()
                    selectedUrl?.let { url ->
                        val check = selectedStatus?.let { SponsorBlockServerCheck(url, it) }
                        val savedFallbacks = fallbackServers.filter { it != url }
                        onSave(url, savedFallbacks, check)
                    }
                },
            ) { AppText(stringResource(R.string.w15_save)) }
        },
    )
}

@Composable
private fun routerStatusLabel(status: SponsorBlockNodeRouterStatus?): String? {
    if (status == null) return null
    return when {
        status.healthState == SponsorBlockNodeHealthState.OPEN -> stringResource(R.string.w15_sb_server_state_open)
        status.healthState == SponsorBlockNodeHealthState.RECOVERING -> stringResource(R.string.w15_sb_server_state_recovering)
        status.active -> stringResource(R.string.w15_sb_server_state_active)
        else -> null
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SponsorBlockServerActionRow(
    benchmarking: Boolean,
    loadingCatalog: Boolean,
    canCheckSelected: Boolean,
    fastestNode: SponsorBlockServerNode?,
    hasOpenCircuit: Boolean,
    hasFallbacks: Boolean,
    onBenchmarkToggle: () -> Unit,
    onPickFastest: (SponsorBlockServerNode) -> Unit,
    onClearFallbacks: () -> Unit,
    onResetCircuit: () -> Unit,
    onRefreshCatalog: () -> Unit,
    onCheckSelected: () -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        AppTextButton(onClick = onBenchmarkToggle) {
            AppText(
                stringResource(
                    if (benchmarking) R.string.w15_sb_server_speedtest_stop
                    else R.string.w15_sb_server_speedtest_all
                )
            )
        }
        if (fastestNode != null) {
            AppTextButton(onClick = { onPickFastest(fastestNode) }) {
                AppText(stringResource(R.string.w15_sb_server_pick_fastest_with_fallbacks))
            }
        }
        if (hasFallbacks && !benchmarking) {
            AppTextButton(onClick = onClearFallbacks) {
                AppText(stringResource(R.string.w15_sb_server_fallback_clear))
            }
        }
        if (hasOpenCircuit && !benchmarking) {
            AppTextButton(onClick = onResetCircuit) {
                AppText(stringResource(R.string.w15_sb_server_reset_circuit))
            }
        }
        AppTextButton(enabled = !loadingCatalog && !benchmarking, onClick = onRefreshCatalog) {
            AppText(stringResource(R.string.w15_sb_server_refresh_list))
        }
        AppTextButton(enabled = canCheckSelected, onClick = onCheckSelected) {
            AppText(stringResource(R.string.w15_sb_server_check))
        }
    }
}

@Composable
private fun SponsorBlockServerStatusBanner(
    benchmarking: Boolean,
    benchmarkDone: Int,
    benchmarkTotal: Int,
    benchmarkCompleted: Boolean,
    allNodes: List<SponsorBlockServerNode>,
    probeResults: Map<String, SponsorBlockRepository.ServerStatus>,
    fastestNode: SponsorBlockServerNode?,
    checkingSelected: Boolean,
    selectedUrl: String?,
    selectedStatus: SponsorBlockRepository.ServerStatus?,
) {
    val statusText: String?
    val isError: Boolean
    val isNeutral: Boolean

    when {
        benchmarking -> {
            statusText = stringResource(R.string.w15_sb_server_speedtest_progress_fmt, benchmarkDone, benchmarkTotal)
            isError = false
            isNeutral = true
        }
        benchmarkCompleted -> {
            val testedCount = allNodes.count { it.baseUrl in probeResults }.coerceAtLeast(benchmarkTotal)
            val reachableCount = allNodes.count { probeResults[it.baseUrl]?.reachable == true }
            val fastestLatency = fastestNode?.let { probeResults[it.baseUrl]?.latencyMs }
            if (fastestNode != null && fastestLatency != null) {
                statusText = stringResource(
                    R.string.w15_sb_server_speedtest_summary_fmt,
                    reachableCount,
                    testedCount,
                    fastestNode.hostLabel,
                    fastestLatency,
                )
                isError = false
                isNeutral = false
            } else {
                statusText = stringResource(R.string.w15_sb_server_speedtest_none)
                isError = true
                isNeutral = false
            }
        }
        checkingSelected -> {
            statusText = stringResource(R.string.w15_sb_checking_conn)
            isError = false
            isNeutral = true
        }
        selectedStatus != null -> {
            statusText = when {
                !selectedStatus.reachable && selectedUrl == SponsorBlockRepository.DEFAULT_BASE_URL ->
                    stringResource(R.string.w15_sb_server_primary_failed, selectedStatus.message)
                selectedStatus.reachable && selectedStatus.latencyMs != null ->
                    "${selectedStatus.message} · ${stringResource(R.string.w15_sb_server_latency_ms_fmt, selectedStatus.latencyMs)}"
                else -> selectedStatus.message
            }
            isError = !selectedStatus.reachable
            isNeutral = false
        }
        else -> {
            statusText = null
            isError = false
            isNeutral = true
        }
    }

    if (statusText != null) {
        AppText(
            text = statusText,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodySmall,
            color = when {
                isNeutral -> AppContentColors.secondaryText()
                isError -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.primary
            },
            textAlign = TextAlign.Start,
        )
    }
}

@Composable
private fun SponsorBlockServerSectionLabel(text: String) {
    AppText(
        text = text,
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
        style = MaterialTheme.typography.labelMedium,
        color = AppContentColors.secondaryText(),
        textAlign = TextAlign.Start,
    )
}

@Composable
private fun SponsorBlockServerNodeOption(
    title: String,
    subtitle: String?,
    selected: Boolean,
    probing: Boolean,
    status: SponsorBlockRepository.ServerStatus?,
    referenceLatencyMs: Int?,
    modifier: Modifier = Modifier,
    onSelect: () -> Unit,
) {
    val select = appActionWithFeedback(AppHapticScene.MENUS, onSelect)
    val badgeText = when {
        probing -> stringResource(R.string.w15_sb_server_testing_short)
        status != null && status.reachable && status.latencyMs != null ->
            stringResource(R.string.w15_sb_server_latency_ms_fmt, status.latencyMs)
        status != null -> status.message
        referenceLatencyMs != null -> stringResource(R.string.w15_sb_server_ref_latency_fmt, referenceLatencyMs)
        else -> null
    }
    val badgeColor = when {
        probing -> AppContentColors.secondaryText()
        status == null -> AppContentColors.secondaryText()
        status.reachable -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.error
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = select)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppRadioButton(selected = selected, onClick = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            AppText(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Start,
            )
            if (!subtitle.isNullOrBlank()) {
                AppText(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Start,
                )
            }
        }
        if (badgeText != null) {
            AppText(
                text = badgeText,
                style = MaterialTheme.typography.labelMedium,
                color = badgeColor,
                textAlign = TextAlign.End,
            )
        }
    }
}

@Composable
private fun SponsorBlockCustomServerSection(
    selected: Boolean,
    customUrl: String,
    selectedUrl: String?,
    probing: Boolean,
    status: SponsorBlockRepository.ServerStatus?,
    onSelect: () -> Unit,
    onCustomUrlChange: (String) -> Unit,
) {
    SponsorBlockServerNodeOption(
        title = stringResource(R.string.w15_sb_server_custom),
        subtitle = null,
        selected = selected,
        probing = probing,
        status = status,
        referenceLatencyMs = null,
        onSelect = onSelect,
    )
    if (selected) {
        val invalid = customUrl.isNotBlank() && selectedUrl == null
        AppTextField(
            value = customUrl,
            onValueChange = onCustomUrlChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            label = stringResource(R.string.w15_sb_api_addr),
            placeholder = "https://example.com/api",
            isError = invalid,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            supportingText = if (invalid) {
                { AppText(stringResource(R.string.w15_sb_enter_http_url)) }
            } else null,
        )
    }
}
