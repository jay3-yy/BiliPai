// 文件路径: feature/settings/PluginsScreen.kt
package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.app.StatusBarScrollableContent

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.R
import com.android.purebilibili.core.plugin.bpx.BpxDevServer
import com.android.purebilibili.core.plugin.web.PluginSafety
import com.android.purebilibili.BuildConfig
import kotlinx.coroutines.sync.withLock
import com.android.purebilibili.core.plugin.bpx.BpxInstaller
import com.android.purebilibili.core.plugin.bpx.BpxOfflineCodec
import com.android.purebilibili.core.plugin.bpx.BpxRegistryManager
import com.android.purebilibili.core.plugin.bpx.BpxRuntimeLogStore
import com.android.purebilibili.core.plugin.bpx.BpxTrustStatus
import com.android.purebilibili.core.plugin.js.BiliPaiJsPluginInstallStore
import com.android.purebilibili.core.plugin.js.BiliPaiJsPluginManifest
import com.android.purebilibili.feature.plugin.bpx.BpxDiagnosticsSheet
import com.android.purebilibili.feature.plugin.bpx.BpxInstallAuditSheet
import com.android.purebilibili.feature.plugin.bpx.BpxInstalledExtensionsCard
import com.android.purebilibili.feature.plugin.bpx.BpxPasteImportDialog
import com.android.purebilibili.feature.plugin.bpx.BpxRegistryCatalogSection
import com.android.purebilibili.feature.plugin.bpx.BpxSafeModeBanner
import com.android.purebilibili.feature.plugin.bpx.BpxSettingsModalSheet
import com.android.purebilibili.feature.plugin.bpx.BpxSourceAuditSheet
import com.android.purebilibili.core.plugin.js.BiliPaiJsRuntime
import com.android.purebilibili.core.plugin.js.BiliPaiJsLayouts
import com.android.purebilibili.feature.plugin.js.BiliPaiJsLayoutPresetStore
import com.android.purebilibili.core.plugin.js.InstalledBiliPaiJsPlugin
import com.android.purebilibili.core.plugin.js.isPlayable
import com.android.purebilibili.core.plugin.js.resolveBiliPaiJsPluginCapabilities
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.plugin.skin.UiSkinImportPackageResolver
import com.android.purebilibili.core.plugin.skin.UiSkinImportMode
import com.android.purebilibili.core.plugin.skin.InstalledUiSkinPackage
import com.android.purebilibili.core.plugin.skin.UiSkinInstallStore
import com.android.purebilibili.core.plugin.skin.UiSkinPackagePreview
import com.android.purebilibili.core.plugin.skin.UiSkinSelection
import com.android.purebilibili.core.plugin.skin.UiSkinSettingsStore
import com.android.purebilibili.core.plugin.skin.rememberUiSkinState
import com.android.purebilibili.core.plugin.PluginInfo
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.plugin.PluginStore
import com.android.purebilibili.core.plugin.json.JsonPluginStatsNotificationConfig
import com.android.purebilibili.core.plugin.json.persistJsonPluginStatsNotificationConfig
import com.android.purebilibili.core.plugin.json.postJsonPluginStatsTestNotification
import com.android.purebilibili.core.plugin.json.readJsonPluginStatsNotificationConfig
import com.android.purebilibili.core.plugin.json.scheduleJsonPluginStatsSummary
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.theme.iOSPink  // 插件图标色
import com.android.purebilibili.core.theme.resolveAccessibleContainerColors
import com.android.purebilibili.feature.plugin.BiliPaiFeedFilterPlugin
import com.android.purebilibili.feature.settings.SettingsNavigationContainerOrigin
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.feature.settings.screen.SkinCatalogScreen
import com.android.purebilibili.feature.settings.ui.SettingsBottomBarScrollEffect
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import com.android.purebilibili.feature.settings.ui.settingsScrollContentPadding
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.LocalBottomBarContentPadding
import com.android.purebilibili.core.ui.adaptiveSquircleBackground
import com.android.purebilibili.core.ui.components.AppAdaptiveSwitch
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.components.AppHorizontalPager
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppThemeAdaptiveTabRow
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.navigation.animatePagerSelection
import com.android.purebilibili.navigation.isTabSelectionInProgress
import com.android.purebilibili.navigation.tabIndicatorPosition
import com.android.purebilibili.navigation.tabSelectedPage
import androidx.compose.foundation.pager.rememberPagerState
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppPreferenceGroup
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppTextField
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.resolveAppEntryIconColor
import com.android.purebilibili.core.ui.components.rememberAdaptivePreferenceIconContentColor
import com.android.purebilibili.core.ui.components.rememberAdaptivePreferenceIconContainerColor
import com.android.purebilibili.core.ui.components.rememberAdaptiveSemanticIconTint
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.rememberNotificationPermissionState
import com.android.purebilibili.core.plugin.resolvePluginListActivityLabel
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.plugin.sdk.EyeProtectionPluginApi
import com.android.purebilibili.feature.settings.buildUiSkinImagePreviewItems
import com.android.purebilibili.feature.settings.buildUiSkinPackagePreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import okhttp3.Request
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppDialogActionTone

internal fun downloadUiSkinRemotePackage(url: String): ByteArray {
    val request = Request.Builder()
        .url(url)
        .header("User-Agent", "BiliPai")
        .build()
    NetworkModule.okHttpClient.newCall(request).execute().use { response ->
        if (!response.isSuccessful) {
            throw IllegalArgumentException("皮肤资源下载失败: HTTP ${response.code}")
        }
        return response.body.bytes()
    }
}

internal fun resolveUiSkinImportErrorMessage(rawMessage: String?): String {
    val message = rawMessage?.takeIf { it.isNotBlank() } ?: return localizedString(R.string.plug_skin_import_failed, "皮肤包导入失败")
    if (message.contains("装扮存档解压后内容超过 33554432 字节")) {
        return localizedString(R.string.plug_skin_archive_limit_relaxed, "装扮存档资源较大，已放宽导入限制；请重新选择该装扮包导入")
    }
    return message
}

internal fun resolveUiSkinImportErrorMessage(
    rawMessage: String?,
    context: android.content.Context,
): String {
    val message = rawMessage?.takeIf { it.isNotBlank() }
        ?: return context.getString(R.string.plug_skin_import_failed)
    if (message.contains("装扮存档解压后内容超过 33554432 字节")) {
        return context.getString(R.string.plug_skin_archive_limit_relaxed)
    }
    if (message.startsWith("皮肤资源下载失败: HTTP ")) {
        val code = message.substringAfter("HTTP ").trim().toIntOrNull()
        if (code != null) {
            return context.getString(R.string.plug_skin_download_failed_http, code)
        }
    }
    return message
}

internal fun downloadJsRemotePlugin(url: String, context: android.content.Context? = null): String {
    val request = Request.Builder()
        .url(url)
        .header("User-Agent", "BiliPai")
        .build()
    return BpxRegistryManager.downloadSource(request) { code ->
        context?.getString(R.string.plug_js_download_failed_http, code) ?: "JS plugin download failed: HTTP $code"
    }
}

private fun java.io.InputStream.readPluginSource(limit: Int): String {
    val bytes = java.io.ByteArrayOutputStream()
    val chunk = ByteArray(8192)
    while (true) {
        val read = read(chunk)
        if (read < 0) return bytes.toString("UTF-8")
        require(bytes.size() + read <= limit) { "插件文件超过 ${limit / 1024} KiB" }
        bytes.write(chunk, 0, read)
    }
}

private data class BiliPaiJsPluginPreview(
    val manifest: BiliPaiJsPluginManifest,
    val script: String,
    val sourceUrl: String?
)

// BPX v2 QuickJS 扩展工坊：启用多源仓库浏览、源码审计与原生设置中心。
private const val SHOW_BPX_WORKSHOP = true

// 常用入口按功能固定排序，不随开关或安装时间变化。
private val pluginCenterCommonOrder = listOf(
    BuiltinPluginIds.SPONSOR_BLOCK,
    BuiltinPluginIds.AD_FILTER,
    BuiltinPluginIds.DANMAKU_ENHANCE,
    BuiltinPluginIds.FEED_FILTER,
    BuiltinPluginIds.TODAY_WATCH,
)

@Composable
private fun PluginCenterSectionTitle(title: String, modifier: Modifier = Modifier) {
    AppText(
        text = title,
        modifier = modifier.padding(start = 32.dp, end = 32.dp, top = 24.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleSmall,
        color = AppContentColors.secondaryText(),
    )
}

@Composable
private fun BuiltinPluginsPage(
    listState: androidx.compose.foundation.lazy.LazyListState,
    allPlugins: List<PluginInfo>,
    commonPlugins: List<PluginInfo>,
    otherPlugins: List<PluginInfo>,
    effectMatchHintsEnabled: Boolean,
    bottomContentPadding: androidx.compose.ui.unit.Dp,
    onTogglePlugin: (String, Boolean) -> Unit,
    onOpenBuiltInPlugin: (String) -> Unit,
    onToggleEffectMatchHints: (Boolean) -> Unit,
) {
    val commonTitle = stringResource(R.string.plug_section_common)
    val moreTitle = stringResource(R.string.plug_section_more_builtin)
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = settingsScrollContentPadding(
            extraTop = 0.dp,
            extraBottom = bottomContentPadding,
        ),
    ) {
        if (commonPlugins.isNotEmpty()) {
            item(key = "builtin-common-heading") { PluginCenterSectionTitle(commonTitle) }
            item(key = "builtin-common-list") {
                BuiltinPluginSectionCard(
                    allPlugins = allPlugins,
                    entries = commonPlugins,
                    onTogglePlugin = onTogglePlugin,
                    onOpenBuiltInPlugin = onOpenBuiltInPlugin,
                )
            }
        }
        if (otherPlugins.isNotEmpty()) {
            item(key = "builtin-more-heading") { PluginCenterSectionTitle(moreTitle) }
            item(key = "builtin-more-list") {
                BuiltinPluginSectionCard(
                    allPlugins = allPlugins,
                    entries = otherPlugins,
                    onTogglePlugin = onTogglePlugin,
                    onOpenBuiltInPlugin = onOpenBuiltInPlugin,
                )
            }
        }
        item(key = "notifications-heading") { PluginCenterSectionTitle(stringResource(R.string.plug_section_notifications)) }
        item(key = "effect-match-hints") {
            AppSurface(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .clip(AppShapes.container(ContainerLevel.Card)),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleEffectMatchHints(!effectMatchHintsEnabled) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        AppText(
                            text = stringResource(R.string.plug_show_effect_toast),
                            style = MaterialTheme.typography.bodyLarge,
                            color = AppContentColors.primaryText(),
                        )
                        AppText(
                            text = stringResource(R.string.plug_show_effect_toast_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    AppAdaptiveSwitch(
                        checked = effectMatchHintsEnabled,
                        onCheckedChange = onToggleEffectMatchHints,
                    )
                }
            }
        }
        item(key = "builtin-bottom-spacer") { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun BuiltinPluginSectionCard(
    allPlugins: List<PluginInfo>,
    entries: List<PluginInfo>,
    onTogglePlugin: (String, Boolean) -> Unit,
    onOpenBuiltInPlugin: (String) -> Unit,
) {
    AppSurface(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .clip(AppShapes.container(ContainerLevel.Card)),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Column {
            entries.forEachIndexed { index, pluginInfo ->
                key(pluginInfo.plugin.id) {
                    val pluginId = pluginInfo.plugin.id
                    SettingsNavigationContainerOrigin(
                        target = BiliPaiNavKey.BuiltinPluginSettings(pluginId),
                        first = index == 0,
                        last = index == entries.lastIndex,
                        containerColor = MaterialTheme.colorScheme.surface,
                        onClick = { onOpenBuiltInPlugin(pluginId) },
                    ) { contentModifier, open ->
                        PluginItem(
                            pluginInfo = pluginInfo,
                            iconTint = rememberPluginEntryIconTint(allPlugins.indexOf(pluginInfo)),
                            onToggle = { enabled -> onTogglePlugin(pluginId, enabled) },
                            onOpen = open,
                            contentModifier = contentModifier,
                        )
                    }
                }
                if (index < entries.lastIndex) AppPreferenceDivider()
            }
        }
    }
}

/**
 *  插件中心页面
 *
 * 显示所有可用插件，支持启用/禁用和配置。
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun PluginsScreen(
    onBack: () -> Unit,
    onNavigate: (BiliPaiNavKey) -> Unit,
    initialImportUrl: String? = null,
) {
    val plugins by PluginManager.pluginsFlow.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        com.android.purebilibili.core.util.AnalyticsHelper.logScreenView("PluginsScreen")
    }
    val jsonPlugins by com.android.purebilibili.core.plugin.json.JsonPluginManager.plugins.collectAsStateWithLifecycle()
    val screenTitle = stringResource(R.string.plugins_center_title)
    val backLabel = stringResource(R.string.common_back)

    val bottomContentPadding = LocalBottomBarContentPadding.current

    SettingsPageScaffold(
        title = screenTitle,
        onBack = onBack,
        backContentDescription = backLabel,
        bottomContentPadding = bottomContentPadding,
        scrollHost = SettingsPageScrollHost.External,
    ) {
        PluginsContent(
            plugins = plugins,
            jsonPlugins = jsonPlugins,
            onOpenBuiltInPlugin = { onNavigate(BiliPaiNavKey.BuiltinPluginSettings(it)) },
            onEditJsonPlugin = { onNavigate(BiliPaiNavKey.JsonPluginEditor(it.id)) },
            onCreateJsonPlugin = { onNavigate(BiliPaiNavKey.JsonPluginEditor()) },
            initialImportUrl = initialImportUrl,
            onOpenJsPlugin = { onNavigate(BiliPaiNavKey.JsPluginContent(it)) },
            onOpenSkinCatalog = { onNavigate(BiliPaiNavKey.PluginSkinCatalog) },
            onOpenCreatorSpace = { mid -> onNavigate(BiliPaiNavKey.Space(mid)) },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PluginsContent(
    modifier: Modifier = Modifier,
    plugins: List<com.android.purebilibili.core.plugin.PluginInfo>,
    jsonPlugins: List<com.android.purebilibili.core.plugin.json.LoadedJsonPlugin>,
    onOpenBuiltInPlugin: (String) -> Unit,
    onEditJsonPlugin: (com.android.purebilibili.core.plugin.json.JsonRulePlugin) -> Unit,
    initialImportUrl: String? = null,
    onOpenJsPlugin: (String) -> Unit = {},
    onOpenSkinCatalog: () -> Unit = {},
    onCreateJsonPlugin: () -> Unit = {},
    onOpenCreatorSpace: (Long) -> Unit = {},
) {
    val commonPlugins = remember(plugins) {
        plugins.filter { it.plugin.id in pluginCenterCommonOrder }
            .sortedBy { pluginCenterCommonOrder.indexOf(it.plugin.id) }
    }
    val otherPlugins = remember(plugins) { plugins.filter { it.plugin.id !in pluginCenterCommonOrder } }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(context) {
        com.android.purebilibili.core.plugin.json.JsonPluginManager.initialize(context)
        com.android.purebilibili.core.plugin.bpx.BpxInstaller.ensureLoaded(context)
        com.android.purebilibili.core.plugin.bpx.BpxRegistryManager.ensureLoaded(context)
    }
    val installedBpxExtensions by com.android.purebilibili.core.plugin.bpx.BpxInstaller.extensionsFlow
        .collectAsStateWithLifecycle()
    val loadedBpxRegistries by com.android.purebilibili.core.plugin.bpx.BpxRegistryManager.loadedRegistriesFlow
        .collectAsStateWithLifecycle()
    val subscribedRegistryUrls by com.android.purebilibili.core.plugin.bpx.BpxRegistryManager.subscribedUrlsFlow
        .collectAsStateWithLifecycle()
    val isLoadingBpxRegistries by com.android.purebilibili.core.plugin.bpx.BpxRegistryManager.isSyncingFlow
        .collectAsStateWithLifecycle()
    var downloadingRegistryExtensionId by remember { mutableStateOf<String?>(null) }
    var showBpxRegistrySourceDialog by remember { mutableStateOf(false) }
    var showBpxPasteImportDialog by remember { mutableStateOf(false) }
    var customRegistryUrlInput by remember { mutableStateOf("") }
    var customRegistryError by remember { mutableStateOf<String?>(null) }
    var bpxSettingsTarget by remember {
        mutableStateOf<com.android.purebilibili.core.plugin.bpx.InstalledBpxRecord?>(null)
    }
    var bpxDiagnosticsTarget by remember {
        mutableStateOf<com.android.purebilibili.core.plugin.bpx.InstalledBpxRecord?>(null)
    }
    var bpxSourceAuditTarget by remember {
        mutableStateOf<Triple<String, String, String>?>(null)
    }
    var bpxChannelFeedTarget by remember {
        mutableStateOf<com.android.purebilibili.core.plugin.bpx.InstalledBpxRecord?>(null)
    }
    var bpxSearchSourceTarget by remember {
        mutableStateOf<com.android.purebilibili.core.plugin.bpx.InstalledBpxRecord?>(null)
    }
    val trippedBpxExtensions = remember(installedBpxExtensions) {
        installedBpxExtensions.filter { it.isTripped }
    }
    var showPluginActivity by remember { mutableStateOf(false) }
    val separateRules = remember(jsonPlugins, installedBpxExtensions) {
        val managedIds = installedBpxExtensions.filter { extension ->
            extension.manifest.mounts.any { it.slot == "feed.pipe" }
        }.mapTo(hashSetOf()) { it.manifest.id }
        jsonPlugins.filterNot { it.plugin.id in managedIds }
    }
    val scriptsPaused by PluginSafety.paused.collectAsStateWithLifecycle()
    val devToken by BpxDevServer.token.collectAsStateWithLifecycle()
    val stagedPreview by BpxDevServer.preview.collectAsStateWithLifecycle()
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { BpxDevServer.stop() }
    }
    val effectMatchHintsEnabledFlow = remember(context) {
        PluginStore.effectMatchHintsEnabledFlow(context)
    }
    val effectMatchHintsEnabled by effectMatchHintsEnabledFlow
        .collectAsStateWithLifecycle(initialValue = false)
    val initialTab = remember(initialImportUrl) { resolveInitialPluginCenterTab(initialImportUrl) }
    val pagerState = rememberPagerState(
        initialPage = initialTab.ordinal,
        pageCount = { PluginCenterTab.entries.size },
    )
    val builtinListState = rememberLazyListState()
    val externalListState = rememberLazyListState()
    val selectedTab = PluginCenterTab.entries.getOrElse(pagerState.tabSelectedPage) { PluginCenterTab.BUILTIN }
    val activeListState = if (selectedTab == PluginCenterTab.BUILTIN) builtinListState else externalListState
    StatusBarScrollableContent(activeListState)
    SettingsBottomBarScrollEffect(activeListState)
    val dockBackdropSource = rememberPluginCenterDockBackdropSource()
    val dockHeight = rememberPluginCenterDockHeight()
    val navBarsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val hostBottomInset = maxOf(navBarsBottom, LocalBottomBarContentPadding.current)
    val contentBottomPadding = resolvePluginCenterBottomContentPaddingDp(
        hostBottomInsetDp = hostBottomInset.value,
        dockHeightDp = dockHeight.value,
    ).dp
    val reduceMotion = LocalSystemReduceMotion.current || !LocalComponentMotionEnabled.current

    fun switchTab(targetTab: PluginCenterTab) {
        scope.launch {
            if (reduceMotion) {
                pagerState.scrollToPage(targetTab.ordinal)
            } else {
                animatePagerSelection(pagerState, targetTab.ordinal)
            }
        }
    }

    // Statistics
    val totalPlugins = plugins.size + separateRules.size + installedBpxExtensions.size
    val enabledPlugins = plugins.count { it.enabled } + separateRules.count { it.enabled } + installedBpxExtensions.count { it.enabled }

    // Local UI states
    var jsonStatsNotificationEnabled by remember(context) {
        mutableStateOf(readJsonPluginStatsNotificationConfig(context).enabled)
    }
    fun showToast(message: String) {
        AppStatusPillBus.showOrToast(context, message)
    }
    fun changeExtension(block: suspend () -> Unit) {
        scope.launch {
            try {
                block()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                showToast(failure.message ?: "扩展操作失败，原设置已保留")
            }
        }
    }
    fun sendJsonStatsTestNotification() {
        val posted = postJsonPluginStatsTestNotification(context)
        showToast(context.getString(if (posted) R.string.plug_test_notify_sent else R.string.plug_sys_notify_disabled))
    }
    val notificationPermission = rememberNotificationPermissionState { granted ->
        if (granted) {
            sendJsonStatsTestNotification()
        } else {
            showToast(context.getString(R.string.plug_notify_perm_disabled))
        }
    }

    //  导入插件对话框状态
    var showImportDialog by remember { mutableStateOf(false) }
    var importUrl by remember { mutableStateOf("") }
    var isImporting by remember { mutableStateOf(false) }
    var importError by remember { mutableStateOf<String?>(null) }
    var isPreviewLoading by remember { mutableStateOf(false) }
    var showPreviewDialog by remember { mutableStateOf(false) }
    var previewPlugin by remember { mutableStateOf<com.android.purebilibili.core.plugin.json.JsonRulePlugin?>(null) }
    var previewSourceUrl by remember { mutableStateOf<String?>(null) }
    var bpxPreview by remember { mutableStateOf<com.android.purebilibili.core.plugin.bpx.BpxPreviewPackage?>(null) }
    var bpxInstalling by remember { mutableStateOf(false) }
    LaunchedEffect(stagedPreview, bpxPreview, bpxInstalling) {
        val next = stagedPreview ?: return@LaunchedEffect
        if (pagerState.tabSelectedPage != PluginCenterTab.EXTERNAL.ordinal) {
            if (reduceMotion) {
                pagerState.scrollToPage(PluginCenterTab.EXTERNAL.ordinal)
            } else {
                animatePagerSelection(pagerState, PluginCenterTab.EXTERNAL.ordinal)
            }
        }
        if (bpxPreview == null && !bpxInstalling && BpxDevServer.consume(next)) bpxPreview = next
    }
    var initialImportConsumed by remember(initialImportUrl) { mutableStateOf(false) }
    val jsPluginStore = remember(context) {
        BiliPaiJsPluginInstallStore.createDefault(context)
    }
    val jsRuntime = remember(context) {
        BiliPaiJsRuntime(context)
    }
    var installedJsPlugins by remember { mutableStateOf<List<InstalledBiliPaiJsPlugin>>(emptyList()) }
    val jsWrites = remember { kotlinx.coroutines.sync.Mutex() }
    fun updateJsPlugins(operation: () -> Unit) {
        changeExtension {
            jsWrites.withLock {
                installedJsPlugins = withContext(Dispatchers.IO) {
                    operation()
                    jsPluginStore.listInstalledPlugins()
                }
            }
        }
    }
    LaunchedEffect(jsPluginStore) { updateJsPlugins {} }
    var showJsImportDialog by remember { mutableStateOf(false) }
    var jsImportUrl by remember { mutableStateOf("") }
    var jsImportError by remember { mutableStateOf<String?>(null) }
    var jsPreview by remember { mutableStateOf<BiliPaiJsPluginPreview?>(null) }
    var isJsPreviewLoading by remember { mutableStateOf(false) }
    var isJsInstalling by remember { mutableStateOf(false) }
    var jsTestTarget by remember { mutableStateOf<InstalledBiliPaiJsPlugin?>(null) }
    var layoutImportMessage by remember { mutableStateOf<String?>(null) }
    val uiSkinStore = remember(context) {
        UiSkinInstallStore.createDefault(context)
    }
    val uiSkinState by rememberUiSkinState(context)
    var installedUiSkins by remember {
        mutableStateOf(uiSkinStore.listInstalledPackages())
    }
    var uiSkinPreview by remember { mutableStateOf<UiSkinPackagePreview?>(null) }
    var uiSkinPackageBytes by remember { mutableStateOf<ByteArray?>(null) }
    var uiSkinPreviewAssetFiles by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var uiSkinImportMode by remember { mutableStateOf(UiSkinImportMode.FULL_SKIN) }
    var uiSkinInstalledPreview by remember { mutableStateOf<InstalledUiSkinPackage?>(null) }
    var uiSkinPendingDelete by remember { mutableStateOf<InstalledUiSkinPackage?>(null) }
    var uiSkinImportError by remember { mutableStateOf<String?>(null) }
    var isUiSkinPackageLoading by remember { mutableStateOf(false) }
    val uiSkinPackagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isUiSkinPackageLoading = true
        uiSkinImportError = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalArgumentException(context.getString(R.string.plug_err_read_skin_pkg))
                    val importPackage = UiSkinImportPackageResolver.resolve(
                        inputBytes = bytes,
                        remotePackageFetcher = ::downloadUiSkinRemotePackage
                    ).getOrThrow()
                    val preview = uiSkinStore.previewPackage(importPackage.packageBytes).getOrThrow()
                    val previewAssetFiles = uiSkinStore.extractPreviewAssetFiles(
                        preview = preview,
                        packageBytes = importPackage.packageBytes
                    ).getOrThrow()
                    Triple(preview, importPackage.packageBytes, previewAssetFiles)
                }
            }
            isUiSkinPackageLoading = false
            result.onSuccess { (preview, bytes, previewAssetFiles) ->
                uiSkinPreview = preview
                uiSkinPackageBytes = bytes
                uiSkinPreviewAssetFiles = previewAssetFiles
                uiSkinImportMode = UiSkinImportMode.FULL_SKIN
            }.onFailure { error ->
                uiSkinImportError = resolveUiSkinImportErrorMessage(error.message, context)
            }
        }
    }

    //  测试对话框状态
    var testingPluginId by remember { mutableStateOf<String?>(null) }
    var testResult by remember { mutableStateOf<Triple<Int, Int, List<com.android.purebilibili.data.model.response.VideoItem>>?>(null) }
    var testingSampleVideos by remember { mutableStateOf<List<com.android.purebilibili.data.model.response.VideoItem>>(emptyList()) }
    val bpxFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    val text = context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.readPluginSource(192 * 1024)
                    } ?: throw IllegalArgumentException("无法读取所选扩展文件")
                    BpxOfflineCodec.parseBpxSource(
                        rawSource = text,
                        sourceOrigin = "local_file",
                        trustStatus = BpxTrustStatus.LOCAL_UNVERIFIED,
                        sourceFileName = uri.lastPathSegment?.substringAfterLast('/'),
                    ).getOrThrow()
                }
            }
            parsed.onSuccess { preview ->
                bpxPreview = preview
            }.onFailure { err ->
                showToast(err.message ?: "扩展文件静态校验失败")
            }
        }
    }

    val localStickerZipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            com.android.purebilibili.core.plugin.bpx.BpxLocalStickerPackImporter
                .importZipAsPreview(context, uri)
                .onSuccess { preview -> bpxPreview = preview }
                .onFailure { err -> showToast(err.message ?: "表情包压缩包导入失败") }
        }
    }

    val jsPluginPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isJsPreviewLoading = true
        jsImportError = null
        scope.launch {
            val scriptResult = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.readPluginSource(2 * 1024 * 1024)
                    } ?: throw IllegalArgumentException(context.getString(R.string.plug_err_read_js))
                }
            }
            val result = scriptResult.fold(
                onSuccess = { script ->
                    jsRuntime.previewManifest(script).map { manifest ->
                        BiliPaiJsPluginPreview(
                            manifest = manifest,
                            script = script,
                            sourceUrl = uri.toString()
                        )
                    }
                },
                onFailure = { error -> Result.failure<BiliPaiJsPluginPreview>(error) }
            )
            isJsPreviewLoading = false
            result.onSuccess { preview ->
                jsPreview = preview
            }.onFailure { error ->
                jsImportError = error.message ?: context.getString(R.string.plug_err_js_preview)
            }
        }
    }

    val bplayoutPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val message = withContext(Dispatchers.IO) {
                runCatching {
                    val text = context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.readBytes().decodeToString()
                    } ?: throw IllegalArgumentException(context.getString(R.string.plug_err_read_bplayout))
                    val preset = BiliPaiJsLayoutPresetStore.parsePreset(text)
                        .getOrElse { throw IllegalArgumentException(context.getString(R.string.plug_err_layout_parse, it.message.orEmpty())) }
                    val targetPlugin = jsPluginStore.listInstalledPlugins()
                        .firstOrNull { it.manifest.id == preset.pluginId }
                        ?: throw IllegalArgumentException(
                            context.getString(R.string.plug_err_layout_missing_plugin, preset.pluginId)
                        )
                    val targetModule = targetPlugin.manifest.modules.firstOrNull {
                        (it.id.ifBlank { it.functionName }) == preset.moduleId
                    } ?: throw IllegalArgumentException(
                        context.getString(R.string.plug_err_layout_missing_module, targetPlugin.manifest.title, preset.moduleId)
                    )
                    BiliPaiJsLayoutPresetStore.savePreset(context = context, preset = preset)
                    context.getString(R.string.plug_layout_applied, preset.name.ifBlank { targetModule.title }, targetPlugin.manifest.title)
                }.getOrElse { error -> context.getString(R.string.plug_err_import_failed, error.message ?: context.getString(R.string.plug_unknown_error)) }
            }
            layoutImportMessage = message
        }
    }

    fun validateImportUrlOrError(raw: String): String? {
        val normalized = raw.trim()
        if (normalized.isBlank()) return context.getString(R.string.plug_err_empty_url)
        val uri = Uri.parse(normalized)
        val scheme = uri.scheme?.lowercase()
        if (scheme !in listOf("http", "https") || uri.host.isNullOrBlank()) {
            return context.getString(R.string.plug_err_invalid_http_url)
        }
        return null
    }

    fun requestPreview(rawUrl: String) {
        val normalizedUrl = rawUrl.trim()
        if (com.android.purebilibili.core.plugin.bpx.BpxOfflineCodec.isOfflinePreviewUri(normalizedUrl)) {
            scope.launch {
                withContext(Dispatchers.IO) { BpxOfflineCodec.decodeOfflinePreviewUri(normalizedUrl) }
                .onSuccess { decoded ->
                    bpxPreview = decoded
                    showImportDialog = false
                    importError = null
                }
                .onFailure { error ->
                    importError = error.message ?: context.getString(R.string.plug_err_offline_qr)
                    showImportDialog = true
                }
            }
            return
        }
        val validationError = validateImportUrlOrError(normalizedUrl)
        if (validationError != null) {
            importError = validationError
            return
        }

        importError = null
        isPreviewLoading = true
        scope.launch {
            val cleanPath = normalizedUrl.substringBefore('?').lowercase()
            if (cleanPath.endsWith(".bpx.json") || cleanPath.endsWith(".bpx.js")) {
                val bpxResult = withContext(Dispatchers.IO) {
                    runCatching { downloadJsRemotePlugin(normalizedUrl, context) }
                        .fold(
                            onSuccess = { text -> BpxOfflineCodec.parseBpxSource(text, sourceOrigin = "url:${Uri.parse(normalizedUrl).host}") },
                            onFailure = { err -> Result.failure(err) }
                        )
                }
                isPreviewLoading = false
                bpxResult.onSuccess { parsed ->
                    bpxPreview = parsed
                    showImportDialog = false
                }.onFailure { err ->
                    importError = err.message ?: context.getString(R.string.plug_err_bpx_preview)
                    showImportDialog = true
                }
                return@launch
            }
            val result = com.android.purebilibili.core.plugin.json.JsonPluginManager.previewFromUrl(normalizedUrl)
            isPreviewLoading = false
            if (result.isSuccess) {
                previewPlugin = result.getOrNull()
                previewSourceUrl = normalizedUrl
                showPreviewDialog = true
                showImportDialog = false
            } else {
                importError = result.exceptionOrNull()?.message ?: context.getString(R.string.plug_err_preview_failed)
                showImportDialog = true
            }
        }
    }

    fun requestJsPreview(rawUrl: String) {
        val normalizedUrl = rawUrl.trim()
        val validationError = validateImportUrlOrError(normalizedUrl)
        if (validationError != null) {
            jsImportError = validationError
            return
        }

        jsImportError = null
        isJsPreviewLoading = true
        scope.launch {
            val scriptResult = withContext(Dispatchers.IO) {
                runCatching { downloadJsRemotePlugin(normalizedUrl, context) }
            }
            val result = scriptResult.fold(
                onSuccess = { script ->
                    jsRuntime.previewManifest(script).map { manifest ->
                        BiliPaiJsPluginPreview(
                            manifest = manifest,
                            script = script,
                            sourceUrl = normalizedUrl
                        )
                    }
                },
                onFailure = { error -> Result.failure<BiliPaiJsPluginPreview>(error) }
            )
            isJsPreviewLoading = false
            result.onSuccess { preview ->
                jsPreview = preview
                showJsImportDialog = false
            }.onFailure { error ->
                jsImportError = error.message ?: context.getString(R.string.plug_err_js_preview)
                showJsImportDialog = true
            }
        }
    }

    LaunchedEffect(initialImportUrl) {
        if (!initialImportConsumed && !initialImportUrl.isNullOrBlank()) {
            initialImportConsumed = true
            if (pagerState.currentPage != PluginCenterTab.EXTERNAL.ordinal) {
                pagerState.scrollToPage(PluginCenterTab.EXTERNAL.ordinal)
            }
            importUrl = initialImportUrl.trim()
            requestPreview(importUrl)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(dockBackdropSource?.modifier ?: Modifier),
        ) {
            AppHorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
                key = { PluginCenterTab.entries[it].name },
            ) { pageIndex ->
                when (PluginCenterTab.entries.getOrElse(pageIndex) { PluginCenterTab.BUILTIN }) {
                    PluginCenterTab.BUILTIN -> {
                        BuiltinPluginsPage(
                            listState = builtinListState,
                            allPlugins = plugins,
                            commonPlugins = commonPlugins,
                            otherPlugins = otherPlugins,
                            effectMatchHintsEnabled = effectMatchHintsEnabled,
                            bottomContentPadding = contentBottomPadding,
                            onTogglePlugin = { pluginId, enabled ->
                                scope.launch { PluginManager.setEnabled(pluginId, enabled) }
                            },
                            onOpenBuiltInPlugin = onOpenBuiltInPlugin,
                            onToggleEffectMatchHints = { enabled ->
                                scope.launch {
                                    PluginStore.setEffectMatchHintsEnabled(context, enabled)
                                }
                            },
                        )
                    }

                    PluginCenterTab.EXTERNAL -> {
                        LazyColumn(
                            state = externalListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = settingsScrollContentPadding(
                                extraTop = 0.dp,
                                extraBottom = contentBottomPadding,
                            ),
                        ) {
                            if (trippedBpxExtensions.isNotEmpty()) {
                                item(key = "bpx-safe-mode-banner") {
                                    BpxSafeModeBanner(
                                        trippedExtensions = trippedBpxExtensions,
                                        onInspectExtension = { target ->
                                            bpxDiagnosticsTarget = target
                                        },
                                    )
                                }
                            }
                            if (SHOW_BPX_WORKSHOP) {
                item(key = "bpx-workshop-heading") { PluginCenterSectionTitle(stringResource(R.string.plug_section_bpx_workshop)) }
                item(key = "bpx-workshop-actions") {
                    AppPreferenceGroup(modifier = Modifier.padding(horizontal = 16.dp)) {
                        AppPreference(
                            icon = rememberSettingsVector(R.drawable.ph_compass_24, R.drawable.ms_dashboard_24),
                            title = stringResource(if (isLoadingBpxRegistries) R.string.plug_bpx_syncing else R.string.plug_bpx_browse),
                            subtitle = if (loadedBpxRegistries.isEmpty()) {
                                stringResource(R.string.plug_bpx_browse_sub)
                            } else {
                                val totalExt = loadedBpxRegistries.sumOf { it.manifest?.extensions?.size ?: 0 }
                                stringResource(R.string.plug_bpx_loaded_count, loadedBpxRegistries.size, totalExt)
                            },
                            onClick = if (isLoadingBpxRegistries) null else ({
                                scope.launch {
                                    val fetched = BpxRegistryManager.fetchAllSubscribedRegistries(context)
                                    val revokedIds = fetched.flatMap { it.revokedInstalledIds }.distinct()
                                    if (revokedIds.isNotEmpty()) {
                                        showToast("已自动停用被订阅源吊销的扩展：${revokedIds.joinToString("、")}")
                                    }
                                }
                            }),
                        )
                        AppPreferenceDivider()
                        AppPreference(
                            icon = rememberSettingsVector(R.drawable.ph_file_arrow_up_24, R.drawable.ms_upload_file_fill_24),
                            title = "从本地导入扩展 (.bpx.js / .bpx.json)",
                            subtitle = "仅做静态检查与源码查看，确认前不运行脚本（QuickJS 沙盒）",
                            onClick = { bpxFilePicker.launch("*/*") },
                        )
                        AppPreferenceDivider()
                        AppPreference(
                            icon = rememberSettingsVector(R.drawable.ph_file_arrow_up_24, R.drawable.ms_upload_file_fill_24),
                            title = "导入本地表情包 (.zip)",
                            subtitle = "解压 PNG / JPEG / GIF / WebP 到私有目录，评论时可直接作为图片发送",
                            onClick = { localStickerZipPicker.launch("application/zip") },
                        )
                        com.android.purebilibili.core.plugin.bpx.BpxBuiltinCatalog.entries.forEach { builtin ->
                            val alreadyInstalled = installedBpxExtensions.any { it.manifest.id == builtin.id }
                            AppPreferenceDivider()
                            AppPreference(
                                icon = rememberSettingsVector(R.drawable.ph_compass_24, R.drawable.ms_dashboard_24),
                                title = "内置示例 · ${builtin.name}",
                                subtitle = if (alreadyInstalled) "已安装 · 点击可查看或重新装入" else builtin.description,
                                onClick = {
                                    scope.launch {
                                        com.android.purebilibili.core.plugin.bpx.BpxBuiltinCatalog
                                            .loadPreview(context, builtin)
                                            .onSuccess { preview -> bpxPreview = preview }
                                            .onFailure { err -> showToast(err.message ?: "加载内置示例失败") }
                                    }
                                },
                            )
                        }
                        AppPreferenceDivider()
                        AppPreference(
                            icon = rememberSettingsVector(R.drawable.ph_file_text_24, R.drawable.ms_text_snippet_24),
                            title = "粘贴源码或预览链接导入",
                            subtitle = "支持 .bpx 源码、AI 生成代码块或 bilipai://ext/preview 链接",
                            onClick = { showBpxPasteImportDialog = true },
                        )
                        AppPreferenceDivider()
                        AppPreference(
                            icon = rememberSettingsVector(R.drawable.ph_link_24, R.drawable.ms_link_24),
                            title = stringResource(R.string.plug_bpx_manage_sources),
                            subtitle = stringResource(R.string.plug_bpx_subscribed_count, subscribedRegistryUrls.size),
                            onClick = {
                                customRegistryError = null
                                showBpxRegistrySourceDialog = true
                            },
                        )
                        AppPreferenceDivider()
                        AppPreference(
                            title = if (scriptsPaused) "恢复外部脚本" else "暂停全部外部脚本",
                            subtitle = if (scriptsPaused) "已暂停所有脚本；可先停用异常扩展，再恢复运行" else "立即停止运行 BPX 和 JS 脚本，保留已安装内容与设置",
                            onClick = {
                                changeExtension {
                                    if (!PluginSafety.setPaused(context, !scriptsPaused)) showToast("无法保存安全模式设置")
                                }
                            },
                        )
                        AppPreferenceDivider()
                        AppPreference(
                            title = stringResource(R.string.bpx_history),
                            subtitle = stringResource(R.string.bpx_history_desc),
                            onClick = { showPluginActivity = true },
                        )
                        if (BuildConfig.DEBUG) {
                            AppPreferenceDivider()
                            AppPreference(
                                title = if (devToken == null) "开启本地开发推送" else "停止本地开发推送",
                                subtitle = "仅在插件中心前台可用，10 分钟后失效。每次安装需要确认。",
                                onClick = {
                                    changeExtension {
                                        withContext(Dispatchers.IO) {
                                            if (devToken != null) BpxDevServer.stop() else BpxDevServer.start(context).getOrThrow()
                                        }
                                    }
                                },
                            )
                            devToken?.let { token ->
                                AppSurface(
                                    shape = AppShapes.container(ContainerLevel.Field),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 14.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            AppText(
                                                text = "本地配对凭证 · 127.0.0.1:${BpxDevServer.DEFAULT_PORT}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AppContentColors.secondaryText(),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            AppSurface(
                                                onClick = {
                                                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                                                        as android.content.ClipboardManager
                                                    clipboard.setPrimaryClip(
                                                        android.content.ClipData.newPlainText(
                                                            "BPX_DEV_TOKEN",
                                                            "BPX_DEV_TOKEN=$token",
                                                        )
                                                    )
                                                    showToast("已复制配对凭证")
                                                },
                                                shape = RoundedCornerShape(999.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                            ) {
                                                AppText(
                                                    text = "复制",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                )
                                            }
                                        }
                                        androidx.compose.foundation.text.selection.SelectionContainer {
                                            AppText(
                                                text = "BPX_DEV_TOKEN=$token",
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                                ),
                                                color = AppContentColors.primaryText(),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (installedBpxExtensions.isNotEmpty()) {
                item(key = "bpx-installed-list") {
                    BpxInstalledExtensionsCard(
                        extensions = installedBpxExtensions,
                        onToggleEnabled = { record, checked ->
                            changeExtension {
                                BpxInstaller.setEnabled(context, record.manifest.id, checked)
                            }
                        },
                        onOpenSettings = { record -> bpxSettingsTarget = record },
                        onInspectSource = { record ->
                            scope.launch {
                                val code = withContext(Dispatchers.IO) {
                                    BpxInstaller.readScriptSource(context, record)
                                }
                                if (code != null) {
                                    bpxSourceAuditTarget = Triple(
                                        record.manifest.name,
                                        "${record.sourceFileName} · v${record.manifest.version}",
                                        code,
                                    )
                                } else {
                                    showToast("未找到该扩展的源码文件")
                                }
                            }
                        },
                        onOpenDiagnostics = { record -> bpxDiagnosticsTarget = record },
                        onOpenChannel = { record -> bpxChannelFeedTarget = record },
                        onOpenSearch = { record -> bpxSearchSourceTarget = record },
                        onUninstall = { record ->
                            changeExtension {
                                BpxInstaller.uninstall(context, record.manifest.id)
                                showToast(context.getString(R.string.plug_bpx_uninstalled_toast, record.manifest.name))
                            }
                        },
                    )
                }
            }

            if (loadedBpxRegistries.isNotEmpty()) {
                item(key = "bpx-registry-catalog") {
                    val installedById = remember(installedBpxExtensions) {
                        installedBpxExtensions.associateBy { it.manifest.id }
                    }
                    BpxRegistryCatalogSection(
                        registries = loadedBpxRegistries,
                        installedById = installedById,
                        downloadingExtensionId = downloadingRegistryExtensionId,
                        onDownloadEntry = { loaded, entry ->
                            downloadingRegistryExtensionId = entry.id
                            scope.launch {
                                val res = BpxRegistryManager.downloadExtensionPreview(
                                    entry = entry,
                                    registrySourceUrl = loaded.sourceUrl,
                                    registryPublicKeyPem = loaded.manifest?.publicKeyPem,
                                    revokedIds = loaded.manifest?.revokedIds.orEmpty().toSet(),
                                )
                                downloadingRegistryExtensionId = null
                                res.onSuccess { preview ->
                                    bpxPreview = preview
                                }.onFailure { err ->
                                    showToast(err.message ?: context.getString(R.string.plug_bpx_verify_failed))
                                }
                            }
                        },
                    )
                }
            }

            item(key = "rules-heading") { PluginCenterSectionTitle(stringResource(R.string.plug_section_custom_rules)) }
            item(key = "rule-actions") {
                AppPreferenceGroup(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SettingsNavigationContainerOrigin(
                        target = BiliPaiNavKey.JsonPluginEditor(),
                        onClick = onCreateJsonPlugin,
                        last = false,
                    ) { contentModifier, open ->
                        AppPreference(
                            icon = rememberSettingsVector(R.drawable.ph_note_pencil_24, R.drawable.ms_edit_note_24),
                            title = stringResource(R.string.plug_write_json_rule),
                            subtitle = stringResource(R.string.plug_write_json_rule_sub),
                            onClick = open,
                            contentModifier = contentModifier,
                        )
                    }
                    AppPreferenceDivider()
                    AppPreference(
                        icon = rememberSettingsVector(R.drawable.ph_cloud_arrow_down_24, R.drawable.ms_cloud_download_24),
                        title = stringResource(R.string.plug_install_rule_url),
                        subtitle = stringResource(R.string.plug_install_rule_url_sub),
                        onClick = { showImportDialog = true },
                    )
                }
            }
            //  已安装的 JSON 插件列表
            if (separateRules.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(12.dp))
                    val filterStats by com.android.purebilibili.core.plugin.json.JsonPluginManager.filterStats.collectAsStateWithLifecycle()

                    AppSurface(
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .clip(AppShapes.container(ContainerLevel.Card)),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp
                    ) {
                        Column {
                            separateRules.forEachIndexed { index, loadedPlugin ->
                                JsonPluginItem(
                                    loaded = loadedPlugin,
                                    filterCount = filterStats[loadedPlugin.plugin.id] ?: 0,
                                    index = index,
                                    onToggle = { enabled ->
                                        scope.launch {
                                            com.android.purebilibili.core.plugin.json.JsonPluginManager.setEnabled(
                                                loadedPlugin.plugin.id, enabled
                                            )
                                        }
                                    },
                                    onEdit = {
                                        //  Callback to editing
                                        onEditJsonPlugin(loadedPlugin.plugin)
                                    },
                                    onDelete = {
                                        scope.launch {
                                            com.android.purebilibili.core.plugin.json.JsonPluginManager.removePlugin(loadedPlugin.plugin.id)
                                        }
                                    },
                                    onResetStats = {
                                        scope.launch {
                                            com.android.purebilibili.core.plugin.json.JsonPluginManager.resetStats(loadedPlugin.plugin.id)
                                            AppStatusPillBus.showOrToast(
                                                context,
                                                context.getString(R.string.plug_stats_reset_toast))
                                        }
                                    },
                                    onTest = {
                                        //  获取首页样本视频进行测试
                                        scope.launch {
                                            try {
                                                // 从 API 获取样本视频
                                                val result = com.android.purebilibili.data.repository.VideoRepository.getHomeVideos(0)
                                                result.onSuccess { videos ->
                                                    val sampleVideos = videos.take(20)
                                                    testingSampleVideos = sampleVideos
                                                    val (original, filtered) = com.android.purebilibili.core.plugin.json.JsonPluginManager.testPluginRules(
                                                        loadedPlugin.plugin.id, sampleVideos
                                                    )
                                                    val blockedVideos = com.android.purebilibili.core.plugin.json.JsonPluginManager.getFilteredVideosByPlugin(
                                                        loadedPlugin.plugin.id, sampleVideos
                                                    )
                                                    testResult = Triple(original, filtered, blockedVideos)
                                                    testingPluginId = loadedPlugin.plugin.id
                                                }.onFailure {
                                                    AppStatusPillBus.showOrToast(
                                                        context,
                                                        context.getString(R.string.plug_test_fetch_failed))
                                                }
                                            } catch (e: Exception) {
                                                AppStatusPillBus.showOrToast(
                                                    context,
                                                    context.getString(R.string.plug_test_failed_msg, e.message.orEmpty()))
                                            }
                                        }
                                    }
                                )
                                if (index < separateRules.lastIndex) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 52.dp)
                                            .height(0.5.dp)
                                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "extensions-heading") { PluginCenterSectionTitle(stringResource(R.string.plug_section_extensions)) }
            item(key = "media-import") {
                AppPreferenceGroup(modifier = Modifier.padding(horizontal = 16.dp)) {
                    AppPreference(
                        icon = rememberSettingsVector(R.drawable.ph_terminal_window_24, R.drawable.ms_terminal_24),
                        title = stringResource(R.string.plug_js_title),
                        subtitle = stringResource(if (isJsPreviewLoading) R.string.plug_js_loading_sub else R.string.plug_js_idle_sub),
                        showChevron = false,
                    )
                    FlowRow(
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppTextButton(onClick = { showJsImportDialog = true }, enabled = !isJsPreviewLoading) { AppText(stringResource(R.string.plug_btn_import_url)) }
                        AppTextButton(onClick = { jsPluginPicker.launch("*/*") }, enabled = !isJsPreviewLoading) { AppText(stringResource(R.string.plug_btn_local_file)) }
                        AppTextButton(onClick = { bplayoutPicker.launch("*/*") }) { AppText(stringResource(R.string.plug_btn_import_layout)) }
                    }
                }
            }
            if (jsImportError != null) {
                item {
                    AppText(
                        text = jsImportError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.error(),
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp)
                    )
                }
            }

            if (installedJsPlugins.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(12.dp))
                    AppSurface(
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .clip(AppShapes.container(ContainerLevel.Card)),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp
                    ) {
                        Column {
                            installedJsPlugins.forEachIndexed { index, installed ->
                                InstalledJsPluginItem(
                                    installed = installed,
                                    index = index,
                                    onToggle = { enabled ->
                                        updateJsPlugins { jsPluginStore.setEnabled(installed.manifest.id, enabled) }
                                    },
                                    onOpen = { onOpenJsPlugin(installed.manifest.id) },
                                    onTest = { jsTestTarget = installed },
                                    onDelete = {
                                        updateJsPlugins {
                                            check(jsPluginStore.removePlugin(installed.manifest.id)) { "无法卸载插件" }
                                            jsRuntime.clearRemovedPlugin(installed.manifest.id)
                                        }
                                    }
                                )
                                if (index < installedJsPlugins.lastIndex) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(0.5.dp)
                                            .padding(start = 16.dp)
                                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "skins-heading") { PluginCenterSectionTitle(stringResource(R.string.plug_section_skins)) }
            item(key = "skin-actions") {
                AppPreferenceGroup(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SettingsNavigationContainerOrigin(
                        target = BiliPaiNavKey.PluginSkinCatalog,
                        onClick = onOpenSkinCatalog,
                        last = false,
                    ) { contentModifier, open ->
                        AppPreference(
                            icon = rememberSettingsVector(R.drawable.ph_cloud_24, R.drawable.ms_cloud_fill_24),
                            title = stringResource(R.string.plug_skin_online),
                            subtitle = stringResource(R.string.plug_skin_online_sub),
                            onClick = open,
                            contentModifier = contentModifier,
                        )
                    }
                    AppPreferenceDivider()
                    AppPreference(
                        icon = rememberSettingsVector(R.drawable.ph_paint_brush_24, R.drawable.ms_brush_fill_24),
                        title = stringResource(R.string.plug_skin_import),
                        subtitle = stringResource(if (isUiSkinPackageLoading) R.string.plug_skin_loading_sub else R.string.plug_skin_import_sub),
                        onClick = if (isUiSkinPackageLoading) null else ({ uiSkinPackagePicker.launch("*/*") }),
                    )
                }
            }
            if (uiSkinImportError != null) {
                item {
                    AppText(
                        text = uiSkinImportError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.error(),
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp)
                    )
                }
            }

            if (installedUiSkins.isNotEmpty()) {
                item {
                    AppSurface(
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .clip(AppShapes.container(ContainerLevel.Card)),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp
                    ) {
                        Column {
                            installedUiSkins.forEachIndexed { index, skin ->
                                val isActive = uiSkinState.enabled &&
                                    uiSkinState.activeSkin?.installId == skin.installId
                                InstalledUiSkinItem(
                                    skin = skin,
                                    isActive = isActive,
                                    onToggle = { enabled ->
                                        UiSkinSettingsStore.setSelection(
                                            context = context,
                                            selection = UiSkinSelection(
                                                enabled = enabled,
                                                selectedSkinId = if (enabled) skin.skinId else null,
                                                selectedInstallId = if (enabled) skin.installId else null
                                            )
                                        )
                                    },
                                    onPreview = { uiSkinInstalledPreview = skin },
                                    onDelete = { uiSkinPendingDelete = skin }
                                )
                                if (index < installedUiSkins.lastIndex) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(0.5.dp)
                                            .padding(start = 16.dp)
                                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    )
                                }
                            }
                        }
                    }
                }
            }

                            if (separateRules.isNotEmpty()) {
                                item(key = "json-stats-notification") {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    JsonPluginStatsNotificationSection(
                                        enabled = jsonStatsNotificationEnabled,
                                        onEnabledChange = { enabled ->
                                            jsonStatsNotificationEnabled = enabled
                                            persistJsonPluginStatsNotificationConfig(
                                                context,
                                                JsonPluginStatsNotificationConfig(enabled = enabled)
                                            )
                                            scheduleJsonPluginStatsSummary(context, enabled)
                                        },
                                        onSendTest = {
                                            notificationPermission.launchWithPermission {
                                                sendJsonStatsTestNotification()
                                            }
                                        }
                                    )
                                }
                            }
                            item(key = "external-bottom-spacer") { Spacer(modifier = Modifier.height(16.dp)) }
                        }
                    }
                }
            }
        }

        PluginCenterBottomDock(
            selectedTab = selectedTab,
            onSelectTab = ::switchTab,
            onReselectTab = { tab ->
                val targetList = if (tab == PluginCenterTab.BUILTIN) builtinListState else externalListState
                scope.launch {
                    if (reduceMotion) {
                        targetList.scrollToItem(0)
                    } else {
                        targetList.animateScrollToItem(0)
                    }
                }
            },
            backdropSource = dockBackdropSource,
            indicatorPositionProvider = { pagerState.tabIndicatorPosition },
            isScrollInProgressProvider = { pagerState.isScrollInProgress },
            isPagerDraggingProvider = { pagerState.isScrollInProgress && !pagerState.isTabSelectionInProgress },
            pagerTargetPositionProvider = { pagerState.targetPage.toFloat() },
            isPagerNavigatingProvider = { pagerState.isTabSelectionInProgress },
            externalAlertCount = trippedBpxExtensions.size,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = hostBottomInset + PLUGIN_CENTER_DOCK_BOTTOM_MARGIN_DP.dp),
        )
    }

    layoutImportMessage?.let { message ->
        AppAlertDialog(
            onDismissRequest = { layoutImportMessage = null },
            title = { AppText(stringResource(R.string.plug_layout_result_title)) },
            text = { AppText(message) },
            confirmButton = {
                AppDialogAction(onClick = { layoutImportMessage = null }) {
                    AppText(stringResource(R.string.plug_btn_ok))
                }
            }
        )
    }

    jsTestTarget?.let { testTarget ->
        JsPluginTestDialog(
            installed = testTarget,
            runtime = jsRuntime,
            onDismiss = { jsTestTarget = null }
        )
    }

    if (showJsImportDialog) {
        AppAlertDialog(
            onDismissRequest = {
                if (!isJsPreviewLoading) {
                    showJsImportDialog = false
                    jsImportUrl = ""
                    jsImportError = null
                }
            },
            icon = { SettingsFunctionIcon(rememberSettingsVector(R.drawable.ph_terminal_window_24, R.drawable.ms_terminal_24), title = stringResource(R.string.plug_js_import_dialog_title)) },
            title = { AppText(stringResource(R.string.plug_js_import_dialog_title)) },
            text = {
                Column {
                    AppText(
                        text = stringResource(R.string.plug_js_import_dialog_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppContentColors.secondaryText()
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    AppTextField(
                        value = jsImportUrl,
                        onValueChange = {
                            jsImportUrl = it
                            jsImportError = null
                        },
                        label = stringResource(R.string.plug_js_url_label),
                        placeholder = stringResource(R.string.plug_js_url_placeholder),
                        singleLine = true,
                        isError = jsImportError != null,
                        supportingText = jsImportError?.let { { AppText(it, color = AppContentColors.error()) } }
                    )
                    if (isJsPreviewLoading) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AppCircularProgressIndicator(modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            AppText(stringResource(R.string.plug_previewing))
                        }
                    }
                }
            },
            confirmButton = {
                AppDialogAction(
                    onClick = { requestJsPreview(jsImportUrl) },
                    enabled = !isJsPreviewLoading
                ) {
                    AppText(stringResource(R.string.plug_preview_btn))
                }
            },
            dismissButton = {
                AppDialogAction(
                    onClick = {
                        showJsImportDialog = false
                        jsImportUrl = ""
                        jsImportError = null
                    },
                    enabled = !isJsPreviewLoading
                ) {
                    AppText(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    jsPreview?.let { preview ->
        AppAlertDialog(
            onDismissRequest = {
                if (!isJsInstalling) {
                    jsPreview = null
                }
            },
            icon = { SettingsFunctionIcon(rememberSettingsVector(R.drawable.ph_shield_24, R.drawable.ms_shield_fill_24), title = stringResource(R.string.plug_js_preview_title)) },
            title = { AppText(stringResource(R.string.plug_js_preview_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppText(
                        text = preview.manifest.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = AppContentColors.primaryText()
                    )
                    AppText(
                        text = "${preview.manifest.id} · v${preview.manifest.version} · ${preview.manifest.author.ifBlank { stringResource(R.string.plug_unknown_author) }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText()
                    )
                    AppText(
                        text = preview.manifest.description.ifBlank { stringResource(R.string.plug_no_description) },
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppContentColors.secondaryText()
                    )
                    AppText(
                        text = stringResource(R.string.plug_js_modules_line, preview.manifest.modules.joinToString(", ") { it.title }),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText()
                    )
                    AppText(
                        text = stringResource(R.string.plug_js_source_line, preview.sourceUrl ?: stringResource(R.string.plug_local_file_label)),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText()
                    )
                    PluginCapabilityDetailSection(
                        capabilities = resolveBiliPaiJsPluginCapabilities(preview.manifest)
                    )
                    AppText(
                        text = stringResource(R.string.plug_js_sandbox_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.error()
                    )
                    if (isJsInstalling) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppCircularProgressIndicator(modifier = Modifier.size(18.dp))
                            AppText(stringResource(R.string.plug_installing), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                AppDialogAction(
                    enabled = !isJsInstalling,
                    onClick = {
                        isJsInstalling = true
                        changeExtension {
                            try {
                                jsWrites.withLock {
                                    installedJsPlugins = withContext(Dispatchers.IO) {
                                        jsPluginStore.installPlugin(
                                            manifest = preview.manifest, script = preview.script,
                                            sourceUrl = preview.sourceUrl, grantedCapabilities = preview.manifest.permissions,
                                        ).getOrThrow()
                                        jsPluginStore.listInstalledPlugins()
                                    }
                                }
                                jsPreview = null
                                jsImportUrl = ""
                                jsImportError = null
                                showToast(context.getString(R.string.plug_js_installed_toast))
                            } finally {
                                isJsInstalling = false
                            }
                        }
                    }
                ) {
                    AppText(stringResource(R.string.plug_confirm_install))
                }
            },
            dismissButton = {
                AppDialogAction(
                    enabled = !isJsInstalling,
                    onClick = { jsPreview = null }
                ) {
                    AppText(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    //  导入插件对话框
    if (showImportDialog) {
        AppAlertDialog(
            onDismissRequest = {
                showImportDialog = false
                importUrl = ""
                importError = null
            },
            icon = { SettingsFunctionIcon(rememberSettingsVector(R.drawable.ph_cloud_arrow_down_24, R.drawable.ms_cloud_download_24), title = stringResource(R.string.plug_ext_import_title)) },
            title = { AppText(stringResource(R.string.plug_ext_import_title)) },
            text = {
                Column {
                    AppText(
                        text = stringResource(R.string.plug_ext_import_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppContentColors.secondaryText()
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    AppTextField(
                        value = importUrl,
                        onValueChange = {
                            importUrl = it
                            importError = null
                        },
                        label = stringResource(R.string.plug_ext_url_label),
                        placeholder = stringResource(R.string.plug_ext_url_placeholder),
                        singleLine = true,
                        isError = importError != null,
                        supportingText = importError?.let { { AppText(it, color = AppContentColors.error()) } }
                    )

                    if (isImporting) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AppCircularProgressIndicator(modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            AppText(stringResource(R.string.plug_installing))
                        }
                    }
                    if (isPreviewLoading) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AppCircularProgressIndicator(modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            AppText(stringResource(R.string.plug_loading_plugin_info))
                        }
                    }
                }
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        requestPreview(importUrl)
                    },
                    enabled = !isImporting && !isPreviewLoading
                ) {
                    AppText(stringResource(R.string.plug_preview_btn))
                }
            },
            dismissButton = {
                AppDialogAction(
                    onClick = {
                        showImportDialog = false
                        importUrl = ""
                        importError = null
                    },
                    enabled = !isImporting && !isPreviewLoading
                ) {
                    AppText(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    if (isPreviewLoading && !showImportDialog) {
        AppAlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            title = { AppText(stringResource(R.string.plug_loading_title)) },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppCircularProgressIndicator(modifier = Modifier.size(20.dp))
                    AppText(stringResource(R.string.plug_loading_plugin_info))
                }
            }
        )
    }

    if (showPreviewDialog) {
        val plugin = previewPlugin
        val sourceUrl = previewSourceUrl
        if (plugin != null && sourceUrl != null) {
            AppAlertDialog(
                onDismissRequest = {
                    if (!isImporting) {
                        showPreviewDialog = false
                    }
                },
                icon = {
                    if (!plugin.iconUrl.isNullOrBlank()) {
                        PageAwareAsyncImage(
                            model = plugin.iconUrl,
                            contentDescription = null,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(AppShapes.container(ContainerLevel.Chip))
                        )
                    } else {
                        SettingsFunctionIcon(
                            rememberSettingsVector(R.drawable.ph_puzzle_piece_24, R.drawable.ms_extension_24),
                            title = stringResource(R.string.plug_confirm_install_title),
                        )
                    }
                },
                title = { AppText(stringResource(R.string.plug_confirm_install_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppText(
                            text = plugin.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = AppContentColors.primaryText()
                        )
                        AppText(
                            text = plugin.description.ifEmpty { stringResource(R.string.plug_no_description) },
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppContentColors.secondaryText()
                        )
                        AppText(
                            text = stringResource(R.string.plug_author_line, plugin.author),
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText()
                        )
                        AppText(
                            text = stringResource(R.string.plug_meta_version_type_rules, plugin.version, plugin.type, plugin.rules.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText()
                        )
                        PluginCapabilityDetailSection(
                            capabilities = resolveJsonRulePluginCapabilities(plugin.type)
                        )
                        if (isImporting) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AppCircularProgressIndicator(modifier = Modifier.size(18.dp))
                                AppText(
                                    text = stringResource(R.string.plug_installing),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    AppDialogAction(
                        enabled = !isImporting,
                        onClick = {
                            isImporting = true
                            scope.launch {
                                val result = com.android.purebilibili.core.plugin.json.JsonPluginManager
                                    .importFromUrl(sourceUrl)
                                isImporting = false
                                if (result.isSuccess) {
                                    showPreviewDialog = false
                                    importUrl = ""
                                    importError = null
                                    previewPlugin = null
                                    previewSourceUrl = null
                                    AppStatusPillBus.showOrToast(
                                        context,
                                        context.getString(R.string.plug_installed_success_toast, result.getOrNull()?.name.orEmpty()))
                                } else {
                                    importError = result.exceptionOrNull()?.message ?: context.getString(R.string.plug_install_failed)
                                    showImportDialog = true
                                }
                            }
                        }
                    ) {
                        AppText(stringResource(R.string.plug_confirm_install))
                    }
                },
                dismissButton = {
                    AppDialogAction(
                        enabled = !isImporting,
                        onClick = { showPreviewDialog = false }
                    ) {
                        AppText(stringResource(R.string.common_cancel))
                    }
                }
            )
        }
    }

    uiSkinPreview?.let { preview ->
        val previewModel = buildUiSkinPackagePreview(preview)
        val imagePreviewItems = buildUiSkinImagePreviewItems(uiSkinPreviewAssetFiles)
        val previewContentMaxHeight = LocalConfiguration.current.screenHeightDp.dp * 0.56f
        AppAlertDialog(
            onDismissRequest = {
                if (!isImporting) {
                    uiSkinPreview = null
                    uiSkinPackageBytes = null
                    uiSkinPreviewAssetFiles = emptyMap()
                }
            },
            icon = { SettingsFunctionIcon(rememberSettingsVector(R.drawable.ph_paint_brush_24, R.drawable.ms_brush_fill_24), title = stringResource(R.string.plug_skin_preview_title)) },
            title = { AppText(stringResource(R.string.plug_skin_preview_title)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = previewContentMaxHeight)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppText(
                        text = previewModel.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = AppContentColors.primaryText()
                    )
                    AppText(
                        text = previewModel.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText()
                    )
                    AppText(
                        text = previewModel.packageHashText,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText()
                    )
                    AppText(
                        text = previewModel.assetSummaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText()
                    )
                    AppText(
                        text = previewModel.sourceText,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText()
                    )
                    AppText(
                        text = previewModel.licenseText,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText()
                    )
                    AppText(
                        text = "${previewModel.shareText} · ${previewModel.officialAssetText}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (preview.manifest.containsOfficialAssets) {
                            AppContentColors.error()
                        } else {
                            AppContentColors.secondaryText()
                        }
                    )
                    if (preview.manifest.assets.homeProfileBackground != null ||
                        preview.manifest.assets.homeProfileSquaredBackground != null ||
                        preview.manifest.assets.homeProfileVideoBackground != null ||
                        preview.manifest.assets.spaceBackgrounds.isNotEmpty()
                    ) {
                        AppText(stringResource(R.string.plug_skin_import_mode), style = com.android.purebilibili.core.ui.appSectionLabelTextStyle())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppTextButton(onClick = { uiSkinImportMode = UiSkinImportMode.FULL_SKIN }) {
                                AppText(stringResource(if (uiSkinImportMode == UiSkinImportMode.FULL_SKIN) R.string.plug_skin_full_checked else R.string.plug_skin_full))
                            }
                            AppTextButton(onClick = {
                                uiSkinImportMode = UiSkinImportMode.PERSONAL_BACKGROUND_ONLY
                            }) {
                                AppText(
                                    if (uiSkinImportMode == UiSkinImportMode.PERSONAL_BACKGROUND_ONLY) {
                                        stringResource(R.string.plug_skin_bg_checked)
                                    } else {
                                        stringResource(R.string.plug_skin_bg)
                                    }
                                )
                            }
                        }
                    }
                    UiSkinImagePreviewGrid(items = imagePreviewItems)
                    AppText(
                        text = stringResource(R.string.plug_skin_safety_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText()
                    )
                }
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        val bytes = uiSkinPackageBytes ?: return@AppDialogAction
                        val result = runCatching {
                            val packageToInstall = when (uiSkinImportMode) {
                                UiSkinImportMode.FULL_SKIN -> bytes
                                UiSkinImportMode.PERSONAL_BACKGROUND_ONLY ->
                                    UiSkinImportPackageResolver.restrictToPersonalBackground(bytes).getOrThrow()
                            }
                            val installPreview = uiSkinStore.previewPackage(packageToInstall).getOrThrow()
                            uiSkinStore.installPreview(installPreview, packageToInstall).getOrThrow()
                        }
                        result.onSuccess { installed ->
                            installedUiSkins = uiSkinStore.listInstalledPackages()
                            UiSkinSettingsStore.setSelection(
                                context = context,
                                selection = UiSkinSelection(
                                    enabled = true,
                                    selectedSkinId = installed.skinId,
                                    selectedInstallId = installed.installId
                                )
                            )
                            if (com.android.purebilibili.core.plugin.skin.UiSkinSurface.PROFILE in installed.manifest.surfaces) {
                                scope.launch { SettingsManager.setProfileBgUseSkin(context, true) }
                            }
                            uiSkinPreview = null
                            uiSkinPackageBytes = null
                            uiSkinPreviewAssetFiles = emptyMap()
                            AppStatusPillBus.showOrToast(
                                context,
                                context.getString(R.string.plug_skin_saved_enabled_toast))
                        }.onFailure { error ->
                            uiSkinImportError = error.message ?: context.getString(R.string.plug_skin_import_failed)
                            uiSkinPreview = null
                            uiSkinPackageBytes = null
                            uiSkinPreviewAssetFiles = emptyMap()
                        }
                    }
                ) {
                    AppText(stringResource(R.string.plug_save_and_enable))
                }
            },
            dismissButton = {
                AppDialogAction(
                    onClick = {
                        uiSkinPreview = null
                        uiSkinPackageBytes = null
                        uiSkinPreviewAssetFiles = emptyMap()
                    }
                ) {
                    AppText(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    uiSkinInstalledPreview?.let { installed ->
        val isActive = uiSkinState.enabled && uiSkinState.activeSkin?.installId == installed.installId
        val previewModel = buildInstalledUiSkinPreview(
            installed = installed,
            isActive = isActive
        )
        val imagePreviewItems = buildUiSkinImagePreviewItems(installed.assetFiles)
        var fanNumberDraft by remember(installed.installId, uiSkinState.customFanNumber) {
            mutableStateOf(uiSkinState.customFanNumber)
        }
        val previewMaxHeight = LocalConfiguration.current.screenHeightDp.dp * 0.62f
        AppAlertDialog(
            onDismissRequest = { uiSkinInstalledPreview = null },
            icon = { SettingsFunctionIcon(rememberSettingsVector(R.drawable.ph_eye_24, R.drawable.ms_visibility_24), title = stringResource(R.string.plug_skin_manage_title)) },
            title = { AppText(stringResource(R.string.plug_skin_manage_heading)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = previewMaxHeight)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppText(
                        text = previewModel.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = AppContentColors.primaryText()
                    )
                    AppText(
                        text = previewModel.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText()
                    )
                    UiSkinCompositionPreview(
                        data = UiSkinCompositionPreviewData(
                            displayName = installed.displayName,
                            manifest = installed.manifest,
                            assetFiles = installed.assetFiles,
                            darkMode = com.android.purebilibili.core.ui.isAppInDarkTheme(),
                        )
                    )
                    if (isActive) {
                        AppText(
                            text = stringResource(R.string.plug_skin_top_bar_policy),
                            style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                            color = AppContentColors.primaryText()
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            com.android.purebilibili.core.plugin.skin.UiSkinTonePolicy.entries.forEach { policy ->
                                val selected = uiSkinState.tonePolicy == policy
                                AppSurface(
                                    onClick = { UiSkinSettingsStore.setTonePolicy(context, policy) },
                                    shape = AppShapes.container(ContainerLevel.Chip),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    },
                                ) {
                                    AppText(
                                        text = localizedTonePolicyLabel(policy),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            AppContentColors.secondaryText()
                                        },
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (isActive && installed.manifest.surfaces.size > 1) {
                        AppText(
                            text = stringResource(R.string.plug_skin_components_toggle),
                            style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                            color = AppContentColors.primaryText()
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            installed.manifest.surfaces.forEach { surface ->
                                val surfaceOn = surface !in uiSkinState.disabledSurfaces
                                AppSurface(
                                    onClick = {
                                        UiSkinSettingsStore.setSurfaceEnabled(context, surface, !surfaceOn)
                                        if (!surfaceOn && surface == com.android.purebilibili.core.plugin.skin.UiSkinSurface.PROFILE) {
                                            scope.launch { SettingsManager.setProfileBgUseSkin(context, true) }
                                        }
                                    },
                                    shape = AppShapes.container(ContainerLevel.Chip),
                                    color = if (surfaceOn) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    },
                                ) {
                                    AppText(
                                        text = "${if (surfaceOn) "✓ " else ""}${surface.displayLabel}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (surfaceOn) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            AppContentColors.secondaryText()
                                        },
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (isActive && com.android.purebilibili.core.plugin.skin.UiSkinSurface.COMMENT_CARD in installed.manifest.surfaces) {
                        AppText(
                            text = stringResource(R.string.plug_skin_fan_number_label, uiSkinState.customFanNumber),
                            style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                            color = AppContentColors.primaryText()
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppTextField(
                                value = fanNumberDraft,
                                onValueChange = { raw ->
                                    fanNumberDraft = raw.filter(Char::isDigit).take(8)
                                },
                                singleLine = true,
                                placeholder = stringResource(R.string.plug_skin_fan_number_placeholder),
                                modifier = Modifier.weight(1f)
                            )
                            AppTextButton(
                                onClick = {
                                    UiSkinSettingsStore.setCustomFanNumber(context, fanNumberDraft)
                                    showToast(context.getString(R.string.plug_skin_fan_number_updated))
                                }
                            ) {
                                AppText(stringResource(R.string.plug_skin_save_number))
                            }
                        }
                    }
                    AppText(
                        text = previewModel.assetSummaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText()
                    )
                    AppText(
                        text = previewModel.licenseText,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText()
                    )
                    UiSkinImagePreviewGrid(items = imagePreviewItems)
                }
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        UiSkinSettingsStore.setSelection(
                            context = context,
                            selection = UiSkinSelection(
                                enabled = true,
                                selectedSkinId = installed.skinId,
                                selectedInstallId = installed.installId
                            )
                        )
                        if (com.android.purebilibili.core.plugin.skin.UiSkinSurface.PROFILE in installed.manifest.surfaces) {
                            scope.launch { SettingsManager.setProfileBgUseSkin(context, true) }
                        }
                        uiSkinInstalledPreview = null
                        AppStatusPillBus.showOrToast(
                            context,
                            context.getString(R.string.plug_skin_enabled_toast))
                    },
                    enabled = !isActive
                ) {
                    AppText(stringResource(if (isActive) R.string.plug_skin_active else R.string.plug_skin_enable))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { uiSkinInstalledPreview = null }) {
                    AppText(stringResource(R.string.common_close))
                }
            }
        )
    }

    uiSkinPendingDelete?.let { skin ->
        AppAlertDialog(
            onDismissRequest = { uiSkinPendingDelete = null },
            icon = { SettingsFunctionIcon(rememberSettingsVector(R.drawable.ph_trash_24, R.drawable.ms_delete_24), title = stringResource(R.string.plug_skin_delete_title)) },
            title = { AppText(stringResource(R.string.plug_skin_delete_title)) },
            text = { AppText(stringResource(R.string.plug_skin_delete_confirm, skin.displayName)) },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        val wasActive = uiSkinState.enabled &&
                            uiSkinState.activeSkin?.installId == skin.installId
                        val result = uiSkinStore.deleteInstalledPackage(skin.installId)
                        result.onSuccess { deleted ->
                            if (deleted) {
                                installedUiSkins = uiSkinStore.listInstalledPackages()
                                if (wasActive) {
                                    UiSkinSettingsStore.setSelection(
                                        context = context,
                                        selection = UiSkinSelection()
                                    )
                                }
                                AppStatusPillBus.showOrToast(
                                    context,
                                    context.getString(R.string.plug_skin_deleted_toast))
                            }
                            uiSkinPendingDelete = null
                        }.onFailure { error ->
                            uiSkinPendingDelete = null
                            uiSkinImportError = error.message ?: context.getString(R.string.plug_skin_delete_failed)
                        }
                    }
                , tone = AppDialogActionTone.DESTRUCTIVE) {
                    AppText(stringResource(R.string.common_delete))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { uiSkinPendingDelete = null }) {
                    AppText(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    if (showPluginActivity) {
        com.android.purebilibili.feature.plugin.bpx.PluginActivitySheet { showPluginActivity = false }
    }
    bpxPreview?.let { preview ->
        val existingRecord = remember(installedBpxExtensions, preview.manifest.id) {
            installedBpxExtensions.firstOrNull { it.manifest.id == preview.manifest.id }
        }
        BpxInstallAuditSheet(
            preview = preview,
            existingRecord = existingRecord,
            installing = bpxInstalling,
            onDismiss = { bpxPreview = null },
            onInspectSource = {
                bpxSourceAuditTarget = Triple(
                    preview.manifest.name,
                    "${preview.sourceFileName ?: preview.manifest.id} · v${preview.manifest.version}",
                    preview.rawSource,
                )
            },
            onOpenCreatorSpace = onOpenCreatorSpace,
            onConfirmInstall = { settings, enableAfterInstall ->
                bpxInstalling = true
                scope.launch {
                    val installResult = BpxInstaller.installAndActivate(
                        context = context,
                        preview = preview,
                        approvedPrevious = existingRecord,
                        settingValues = settings,
                        enableAfterInstall = enableAfterInstall,
                    )
                    bpxInstalling = false
                    installResult.onSuccess {
                        installedUiSkins = withContext(Dispatchers.IO) { uiSkinStore.listInstalledPackages() }
                        bpxPreview = null
                        showToast(context.getString(R.string.plug_bpx_installed_toast, preview.manifest.name))
                    }.onFailure { err ->
                        showToast(err.message ?: context.getString(R.string.plug_bpx_install_failed))
                    }
                }
            },
        )
    }

    if (showBpxPasteImportDialog) {
        BpxPasteImportDialog(
            onDismiss = { showBpxPasteImportDialog = false },
            onPreviewParsed = { preview -> bpxPreview = preview },
        )
    }

    if (showBpxRegistrySourceDialog) {
        val currentUrls = subscribedRegistryUrls
        AppAlertDialog(
            onDismissRequest = { showBpxRegistrySourceDialog = false },
            icon = {
                SettingsFunctionIcon(
                    rememberSettingsVector(R.drawable.ph_link_24, R.drawable.ms_link_24),
                    title = stringResource(R.string.plug_bpx_custom_registries_title)
                )
            },
            title = { AppText(stringResource(R.string.plug_bpx_custom_registries_heading)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppText(
                        text = stringResource(R.string.plug_bpx_custom_registries_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                    currentUrls.forEach { url ->
                        val hasPin = com.android.purebilibili.core.plugin.bpx.BpxRegistryManager.hasPinnedKey(context, url)
                        val canRemove = url != com.android.purebilibili.core.plugin.bpx.OFFICIAL_STARTER_REGISTRY_URL
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            AppText(
                                text = url,
                                style = MaterialTheme.typography.labelSmall,
                                color = AppContentColors.primaryText(),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (hasPin || canRemove) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (hasPin) {
                                        AppTextButton(
                                            onClick = {
                                                com.android.purebilibili.core.plugin.bpx.BpxRegistryManager
                                                    .clearPinnedKey(context, url)
                                                scope.launch {
                                                    val fetched = com.android.purebilibili.core.plugin.bpx.BpxRegistryManager
                                                        .fetchAllSubscribedRegistries(context, forceNew = true)
                                                    val revokedIds = fetched.flatMap { it.revokedInstalledIds }.distinct()
                                                    if (revokedIds.isNotEmpty()) {
                                                        showToast("已自动停用被订阅源吊销的扩展：${revokedIds.joinToString("、")}")
                                                    }
                                                }
                                            }
                                        ) {
                                            AppText(
                                                text = stringResource(R.string.plug_bpx_reset_key),
                                                color = AppContentColors.secondaryText(),
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                    if (canRemove) {
                                        AppTextButton(
                                            onClick = {
                                                com.android.purebilibili.core.plugin.bpx.BpxRegistryManager
                                                    .removeSubscribedUrl(context, url)
                                            }
                                        ) {
                                            AppText(
                                                text = stringResource(R.string.plug_btn_remove),
                                                color = AppContentColors.error(),
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    AppTextField(
                        value = customRegistryUrlInput,
                        onValueChange = {
                            customRegistryUrlInput = it
                            customRegistryError = null
                        },
                        singleLine = true,
                        placeholder = "https://.../registry.json",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    customRegistryError?.let { err ->
                        AppText(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.error(),
                        )
                    }
                }
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        if (customRegistryUrlInput.isBlank()) {
                            showBpxRegistrySourceDialog = false
                            return@AppDialogAction
                        }
                        com.android.purebilibili.core.plugin.bpx.BpxRegistryManager
                            .addSubscribedUrl(context, customRegistryUrlInput)
                            .onSuccess {
                                customRegistryUrlInput = ""
                                showBpxRegistrySourceDialog = false
                                scope.launch {
                                    val fetched = com.android.purebilibili.core.plugin.bpx.BpxRegistryManager
                                        .fetchAllSubscribedRegistries(context, forceNew = true)
                                    val revokedIds = fetched.flatMap { it.revokedInstalledIds }.distinct()
                                    if (revokedIds.isNotEmpty()) {
                                        showToast("已自动停用被订阅源吊销的扩展：${revokedIds.joinToString("、")}")
                                    }
                                }
                            }
                            .onFailure { err ->
                                customRegistryError = err.message ?: context.getString(R.string.plug_bpx_invalid_registry)
                            }
                    }
                ) {
                    AppText(stringResource(if (customRegistryUrlInput.isBlank()) R.string.common_done else R.string.plug_bpx_add_and_sync))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { showBpxRegistrySourceDialog = false }) {
                    AppText(stringResource(R.string.common_close))
                }
            },
        )
    }

    bpxSettingsTarget?.let { target ->
        BpxSettingsModalSheet(
            record = target,
            onDismiss = { bpxSettingsTarget = null },
            onSave = { nextValues ->
                changeExtension {
                    BpxInstaller.updateSettings(context, target, nextValues)
                    bpxSettingsTarget = null
                    showToast(context.getString(R.string.plug_bpx_config_saved))
                }
            },
        )
    }

    bpxChannelFeedTarget?.let { target ->
        val mount = target.manifest.mounts.firstOrNull { it.slot == "channel.feed" }
        if (mount != null) {
            com.android.purebilibili.feature.plugin.bpx.BpxChannelFeedSheet(
                record = target,
                mount = mount,
                onDismiss = { bpxChannelFeedTarget = null },
                onOpenVideo = { bvid ->
                    bpxChannelFeedTarget = null
                    runCatching {
                        context.startActivity(
                            android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse("https://www.bilibili.com/video/$bvid"),
                            ).setPackage(context.packageName)
                        )
                    }.onFailure {
                        showToast(context.getString(R.string.bpx_link_failed))
                    }
                },
            )
        }
    }

    bpxSearchSourceTarget?.let { target ->
        val mount = target.manifest.mounts.firstOrNull { it.slot == "search.source" }
        if (mount != null) {
            com.android.purebilibili.feature.plugin.bpx.BpxSearchSourceSheet(
                record = target,
                mount = mount,
                onDismiss = { bpxSearchSourceTarget = null },
                onOpenVideo = { bvid ->
                    bpxSearchSourceTarget = null
                    runCatching {
                        context.startActivity(
                            android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse("https://www.bilibili.com/video/$bvid"),
                            ).setPackage(context.packageName)
                        )
                    }.onFailure {
                        showToast(context.getString(R.string.bpx_link_failed))
                    }
                },
            )
        }
    }

    bpxDiagnosticsTarget?.let { target ->
        val latest = installedBpxExtensions.firstOrNull { it.manifest.id == target.manifest.id } ?: target
        BpxDiagnosticsSheet(
            record = latest,
            onDismiss = { bpxDiagnosticsTarget = null },
            onInspectSource = {
                scope.launch {
                    val code = withContext(Dispatchers.IO) {
                        BpxInstaller.readScriptSource(context, latest)
                    }
                    if (code != null) {
                        bpxSourceAuditTarget = Triple(
                            latest.manifest.name,
                            "${latest.sourceFileName} · v${latest.manifest.version}",
                            code,
                        )
                    } else {
                        showToast("未找到该扩展的源码文件")
                    }
                }
            },
            onPreviewPrevious = { previous ->
                bpxDiagnosticsTarget = null
                bpxPreview = previous
            },
            onResetAndEnable = {
                changeExtension {
                    BpxInstaller.setEnabled(context, latest.manifest.id, true)
                    showToast("已清除熔断并重新启用 ${latest.manifest.name}")
                }
            },
            onClearLogs = {
                BpxRuntimeLogStore.clear(latest.manifest.id)
                showToast("已清空运行日志")
            },
        )
    }

    bpxSourceAuditTarget?.let { (title, subtitle, code) ->
        BpxSourceAuditSheet(
            title = title,
            subtitle = subtitle,
            sourceCode = code,
            onDismiss = { bpxSourceAuditTarget = null },
        )
    }

    //  测试结果对话框
    testingPluginId?.let { pluginId ->
        testResult?.let { (original, filtered, blockedVideos) ->
            val pluginName = jsonPlugins.find { it.plugin.id == pluginId }?.plugin?.name ?: stringResource(R.string.plug_unknown_plugin)
            TestResultDialog(
                pluginName = pluginName,
                originalCount = original,
                filteredCount = filtered,
                filteredVideos = blockedVideos,
                onDismiss = {
                    testingPluginId = null
                    testResult = null
                }
            )
        }
    }
}

@Composable
private fun UiSkinImagePreviewGrid(
    items: List<com.android.purebilibili.feature.settings.UiSkinImagePreviewItem>
) {
    if (items.isEmpty()) {
        AppText(
            text = stringResource(R.string.plug_skin_no_preview_assets),
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText()
        )
        return
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.take(6).forEach { item ->
            Column(
                modifier = Modifier.width(88.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (item.isVideo) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .clip(AppShapes.container(ContainerLevel.Chip))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIcon(
                            imageVector = rememberSettingsVector(R.drawable.ph_play_circle_24, R.drawable.ms_play_circle_24),
                            contentDescription = item.label,
                            tint = AppContentColors.accent(),
                        )
                    }
                } else {
                    PageAwareAsyncImage(
                        model = item.localPath,
                        contentDescription = item.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .clip(AppShapes.container(ContainerLevel.Chip))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    )
                }
                AppText(
                    text = item.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InstalledUiSkinItem(
    skin: InstalledUiSkinPackage,
    isActive: Boolean,
    onToggle: (Boolean) -> Unit,
    onPreview: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewModel = remember(skin, isActive) {
        buildInstalledUiSkinPreview(
            installed = skin,
            isActive = isActive
        )
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppText(
                text = skin.displayName,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
                color = AppContentColors.primaryText(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(12.dp))
            AppAdaptiveSwitch(checked = isActive, onCheckedChange = onToggle)
        }
        AppText(
            text = buildInstalledUiSkinSubtitle(skin.manifest),
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText(),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTextButton(onClick = onPreview) {
                AppIcon(rememberSettingsVector(R.drawable.ph_eye_24, R.drawable.ms_visibility_24), null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                AppText(stringResource(if (isActive) R.string.plug_skin_preview_config else R.string.plug_skin_preview_enable))
            }
            AppTextButton(onClick = onDelete, enabled = previewModel.canDelete) {
                AppIcon(rememberSettingsVector(R.drawable.ph_trash_24, R.drawable.ms_delete_24), null,
                    tint = if (previewModel.canDelete) AppContentColors.error() else AppContentColors.secondaryText(),
                    modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                AppText(stringResource(R.string.common_delete))
            }
        }
    }
}

/** 插件列表入口色：Miuix 下按列表顺序取入口彩色，其余主题保持中性内容色。 */
@Composable
private fun rememberPluginEntryIconTint(index: Int): Color {
    if (LocalAppUiStyle.current != AppUiStyle.MIUIX) return AppContentColors.secondaryText()
    return remember(index) { resolveAppEntryIconColor(index) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PluginItem(
    pluginInfo: PluginInfo,
    iconTint: Color,
    onToggle: (Boolean) -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
) {
    val plugin = pluginInfo.plugin
    val effectiveIconTint = rememberAdaptivePreferenceIconContainerColor(iconTint)
    val iconContentColor = rememberAdaptivePreferenceIconContentColor(effectiveIconTint)
    val eyeActivityFlow = remember(plugin.id) {
        PluginManager.getPlugin(EyeProtectionPluginApi::class)?.isNightModeActive
            ?: kotlinx.coroutines.flow.MutableStateFlow(false)
    }
    val eyeActive by eyeActivityFlow.collectAsStateWithLifecycle()
    val gamepadConnectedFlow = remember(plugin.id) {
        if (plugin.id == BuiltinPluginIds.GAMEPAD_CONTROL) {
            com.android.purebilibili.core.input.gamepad.GamepadControlEngine.connectedFlow
        } else {
            kotlinx.coroutines.flow.MutableStateFlow(false)
        }
    }
    val gamepadConnected by gamepadConnectedFlow.collectAsStateWithLifecycle()
    val activityLabel = resolvePluginListActivityLabel(
        enabled = pluginInfo.enabled,
        unavailable = plugin.unavailable,
        effectActive = (plugin.id == BuiltinPluginIds.EYE_PROTECTION && eyeActive) ||
            (plugin.id == BuiltinPluginIds.GAMEPAD_CONTROL && gamepadConnected)
    )

    Column(modifier = modifier) {
        // 主行
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpen() }
                .then(contentModifier)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 图标
            if (LocalAppUiStyle.current == AppUiStyle.MIUIX || com.android.purebilibili.core.ui.components.useColorfulPreferenceIcons()) {
                SettingsFunctionIcon(
                    title = plugin.name,
                    imageVector = when (plugin.id) {
                        BuiltinPluginIds.SETTINGS_ASSISTANT -> settingsAssistantIcon()
                        BuiltinPluginIds.SUBSCRIPTION_FEED ->
                            rememberSettingsVector(
                                settingsIconResource(R.drawable.ph_rss_24, R.drawable.ms_rss_feed_24),
                            )
                        else -> plugin.icon ?: rememberSettingsVector(
                            settingsIconResource(R.drawable.ph_puzzle_piece_24, R.drawable.ms_extension_24),
                        )
                    },
                )
            } else Box(
                modifier = Modifier
                    .size(36.dp)
                    .adaptiveSquircleBackground(effectiveIconTint, 10.dp),
                contentAlignment = Alignment.Center
            ) {
                AppIcon(
                    imageVector = when (plugin.id) {
                        BuiltinPluginIds.SETTINGS_ASSISTANT -> settingsAssistantIcon()
                        BuiltinPluginIds.SUBSCRIPTION_FEED ->
                            rememberSettingsVector(
                                settingsIconResource(R.drawable.ph_rss_24, R.drawable.ms_rss_feed_24),
                            )
                        else -> plugin.icon ?: rememberSettingsVector(
                            settingsIconResource(R.drawable.ph_puzzle_piece_24, R.drawable.ms_extension_24),
                        )
                    },
                    contentDescription = null,
                    tint = iconContentColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AppText(
                    text = plugin.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = AppContentColors.primaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                AppText(
                    text = plugin.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AppText("v${plugin.version}", style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (activityLabel != null) AppText(activityLabel, style = MaterialTheme.typography.labelSmall, color = AppContentColors.accent())
                    if (plugin.unavailable) AppText(stringResource(R.string.plug_unavailable), style = MaterialTheme.typography.labelSmall, color = AppContentColors.secondaryText())
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // 开关
            AppAdaptiveSwitch(
                checked = pluginInfo.enabled,
                onCheckedChange = { enabled ->
                    if (!plugin.unavailable) onToggle(enabled)
                },
                enabled = !plugin.unavailable
            )

            // 进入详情
            AppIcon(
                imageVector = rememberSettingsVector(R.drawable.ph_caret_right_24, R.drawable.ms_keyboard_arrow_right_24),
                contentDescription = stringResource(R.string.plug_open_plugin_detail_desc),
                tint = AppContentColors.secondaryText().copy(alpha = 0.5f),
                modifier = Modifier
                    .padding(start = 4.dp)
                    .size(20.dp)
            )
        }

    }
}

@Composable
internal fun PluginCenterDetailScreen(
    key: BiliPaiNavKey,
    onBack: () -> Unit,
    onOpenFilterHistory: () -> Unit,
) {
    when (key) {
        is BiliPaiNavKey.BuiltinPluginSettings -> {
            val plugins by PluginManager.pluginsFlow.collectAsStateWithLifecycle()
            val pluginInfo = plugins.firstOrNull { it.plugin.id == key.pluginId }
            if (pluginInfo != null) {
                PluginDetailScreen(pluginInfo, onBack, onOpenFilterHistory)
            } else {
                MissingPluginCenterItem(stringResource(R.string.plug_detail_title), stringResource(R.string.plug_detail_unavailable), onBack)
            }
        }
        is BiliPaiNavKey.JsonPluginEditor -> {
            val plugins by com.android.purebilibili.core.plugin.json.JsonPluginManager.plugins.collectAsStateWithLifecycle()
            val plugin = plugins.firstOrNull { it.plugin.id == key.pluginId }?.plugin
            if (key.pluginId == null || plugin != null) {
                JsonRuleSourceEditorScreen(plugin = plugin, onBack = onBack)
            } else {
                MissingPluginCenterItem(stringResource(R.string.plug_edit_rule_title), stringResource(R.string.plug_edit_rule_missing), onBack)
            }
        }
        BiliPaiNavKey.PluginSkinCatalog -> SkinCatalogScreen(onBack = onBack, onInstalled = onBack)
        else -> error("Unsupported plugin center destination: ${key.routeBase}")
    }
}

@Composable
private fun MissingPluginCenterItem(title: String, message: String, onBack: () -> Unit) {
    SettingsPageScaffold(
        title = title,
        onBack = onBack,
        backContentDescription = stringResource(R.string.common_back),
        bottomContentPadding = LocalBottomBarContentPadding.current,
        scrollHost = SettingsPageScrollHost.External,
    ) {
        AppText(message, modifier = Modifier.padding(16.dp), color = AppContentColors.secondaryText())
    }
}

@Composable
private fun PluginDetailScreen(
    pluginInfo: PluginInfo,
    onBack: () -> Unit,
    onOpenFilterHistory: () -> Unit,
) {
    val plugin = pluginInfo.plugin
    val bottomContentPadding = LocalBottomBarContentPadding.current
    SettingsPageScaffold(
        title = plugin.name,
        onBack = onBack,
        backContentDescription = stringResource(R.string.plug_back_to_plugins),
        bottomContentPadding = bottomContentPadding + 16.dp,
        scrollHost = SettingsPageScrollHost.LazyColumn,
        lazyListContent = {
            if (plugin.id != BuiltinPluginIds.SUBSCRIPTION_FEED) {
                item {
                    AppSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                        shape = AppShapes.container(ContainerLevel.Card),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            AppText(
                                text = plugin.description,
                                style = MaterialTheme.typography.bodyLarge,
                                color = AppContentColors.primaryText(),
                            )
                            if (plugin.author != "Unknown") {
                                AppText(
                                    text = "${plugin.author} · v${plugin.version}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppContentColors.secondaryText(),
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                            PluginCapabilityDetailSection(
                                capabilities = plugin.capabilityManifest.capabilities,
                                showAuthorizationLabels = false,
                                modifier = Modifier.padding(top = 12.dp),
                            )
                        }
                    }
                }
            }
            item {
                if (plugin.unavailable) {
                    AppText(
                        text = plugin.unavailableReason,
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppContentColors.secondaryText(),
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp),
                    )
                } else if (plugin is BiliPaiFeedFilterPlugin) {
                    plugin.FeedFilterSettingsContent(
                        onOpenHistory = onOpenFilterHistory,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    )
                } else {
                    plugin.SettingsContent(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    )
                }
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InstalledJsPluginItem(
    installed: InstalledBiliPaiJsPlugin,
    index: Int,
    onToggle: (Boolean) -> Unit,
    onOpen: () -> Unit,
    onTest: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val iconTint = rememberPluginEntryIconTint(index)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (LocalAppUiStyle.current == AppUiStyle.MIUIX || com.android.purebilibili.core.ui.components.useColorfulPreferenceIcons()) {
                SettingsFunctionIcon(
                    title = installed.manifest.title,
                    imageVector = rememberSettingsVector(R.drawable.ph_brackets_curly_24, R.drawable.ms_data_object_fill_24),
                )
            } else Box(
                modifier = Modifier
                    .size(36.dp)
                    .adaptiveSquircleBackground(iconTint, 10.dp),
                contentAlignment = Alignment.Center
            ) {
                AppIcon(
                    imageVector = rememberSettingsVector(R.drawable.ph_brackets_curly_24, R.drawable.ms_data_object_fill_24),
                    contentDescription = null,
                    tint = rememberAdaptivePreferenceIconContentColor(iconTint),
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = installed.manifest.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = AppContentColors.primaryText()
                )
                AppText(
                    text = "${installed.manifest.id} · v${installed.manifest.version} · ${stringResource(if (installed.enabled) R.string.plug_enabled else R.string.plug_disabled)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText()
                )
                AppText(
                    text = installed.manifest.description.ifBlank { installed.sourceUrl ?: stringResource(R.string.plug_local_js_plugin) },
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1
                )
            }
            AppAdaptiveSwitch(
                checked = installed.enabled,
                onCheckedChange = onToggle
            )
        }
        PluginCapabilityChips(capabilities = installed.grantedCapabilities)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsNavigationContainerOrigin(
                target = BiliPaiNavKey.JsPluginContent(installed.manifest.id),
                onClick = onOpen,
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.surface,
            ) { contentModifier, open ->
                AppTextButton(onClick = open, enabled = installed.enabled, modifier = contentModifier) {
                    AppText(stringResource(R.string.plug_open_content))
                }
            }
            AppTextButton(
                onClick = onTest,
                enabled = installed.enabled
            ) {
                AppText(stringResource(R.string.plug_test))
            }
            AppTextButton(
                onClick = onDelete,
                colors = ButtonDefaults.textButtonColors(contentColor = AppContentColors.error())
            ) {
                AppText(stringResource(R.string.common_delete))
            }
        }
    }
}

@Composable
private fun JsPluginTestDialog(
    installed: InstalledBiliPaiJsPlugin,
    runtime: BiliPaiJsRuntime,
    onDismiss: () -> Unit
) {
    val modules = installed.manifest.modules
    var selectedModule by remember(installed) { mutableStateOf(modules.firstOrNull()) }
    var isRunning by remember { mutableStateOf(false) }
    var resultText by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    fun runTest() {
        val module = selectedModule ?: return
        isRunning = true
        resultText = null
        scope.launch {
            val startedAt = System.currentTimeMillis()
            val result = runtime.loadModuleItems(
                installed = installed,
                module = module,
                dryRun = true,
                paramsJson = buildJsTestParamsJson(module)
            )
            val elapsedMillis = System.currentTimeMillis() - startedAt
            isRunning = false
            result.fold(
                onSuccess = { items ->
                    resultText = buildString {
                        appendLine(context.getString(R.string.plug_js_test_success, items.size, elapsedMillis))
                        items.take(5).forEachIndexed { index, item ->
                            appendLine("${index + 1}. ${item.title}${if (item.isPlayable) context.getString(R.string.plug_js_test_playable_tag) else ""}")
                        }
                        if (items.size > 5) appendLine(context.getString(R.string.plug_js_test_more, items.size))
                    }
                },
                onFailure = { error ->
                    resultText = context.getString(R.string.plug_js_test_failed, elapsedMillis, error.message ?: context.getString(R.string.plug_unknown_error))
                }
            )
        }
    }

    AppAlertDialog(
        onDismissRequest = { if (!isRunning) onDismiss() },
        icon = { SettingsFunctionIcon(rememberSettingsVector(R.drawable.ph_terminal_window_24, R.drawable.ms_terminal_24), title = stringResource(R.string.plug_js_test_dialog_title, installed.manifest.title)) },
        title = { AppText(stringResource(R.string.plug_js_test_dialog_title, installed.manifest.title)) },
        text = {
            Column {
                AppText(
                    text = stringResource(R.string.plug_js_test_dialog_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppContentColors.secondaryText()
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (modules.size > 1 && selectedModule != null) {
                    AppThemeAdaptiveTabRow(
                        // Glass indicator fills the measured slot; native geometry keeps its defaults.
                        liquidGlassAdaptIndicatorToLabel = !com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
                        role = com.android.purebilibili.core.ui.components.AppTabRowRole.SECONDARY,
                        options = modules.map { module -> AppSegmentOption(module, module.title) },
                        selectedValue = selectedModule,
                        onSelectionChange = { selectedModule = it },
                        scrollable = modules.size > 4,
                        dragSelectionEnabled = true,
                        tapPressRefractionEnabled = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    val currentModule = selectedModule
                    if (currentModule != null) {
                        AppText(
                            text = currentModule.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = AppContentColors.primaryText()
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (isRunning) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AppCircularProgressIndicator(modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        AppText(stringResource(R.string.plug_running))
                    }
                }
                resultText?.let { text ->
                    Spacer(modifier = Modifier.height(8.dp))
                    AppText(
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.primaryText()
                    )
                }
            }
        },
        confirmButton = {
            AppDialogAction(
                onClick = { runTest() },
                enabled = !isRunning && selectedModule != null
            ) {
                AppText(stringResource(R.string.plug_run))
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss, enabled = !isRunning) {
                AppText(stringResource(R.string.common_close))
            }
        }
    )
}

private fun buildJsTestParamsJson(module: com.android.purebilibili.core.plugin.js.BiliPaiJsModule): String {
    return buildJsonObject {
        module.params.forEach { param ->
            when (param.type) {
                com.android.purebilibili.core.plugin.js.BiliPaiJsParamTypes.PAGE ->
                    put(param.name, JsonPrimitive(1))
                com.android.purebilibili.core.plugin.js.BiliPaiJsParamTypes.OFFSET ->
                    put(param.name, JsonPrimitive(0))
                else -> put(param.name, JsonPrimitive(param.defaultValue))
            }
        }
    }.toString()
}

@Composable
private fun PluginCapabilityChips(
    capabilities: Set<com.android.purebilibili.plugin.sdk.PluginCapability>,
    showAuthorizationLabels: Boolean = true,
    modifier: Modifier = Modifier
) {
    val models = remember(capabilities) { resolvePluginCapabilityUiModels(capabilities) }
    if (models.isEmpty()) return
    val colorScheme = MaterialTheme.colorScheme
    val approvalColors = resolveAccessibleContainerColors(
        containerColor = colorScheme.tertiaryContainer.copy(alpha = 0.62f),
        contentColor = colorScheme.onTertiaryContainer,
        backgroundColor = colorScheme.surface,
        fallbackContentColors = listOf(colorScheme.onSurface, colorScheme.onBackground),
    )
    val standardColors = resolveAccessibleContainerColors(
        containerColor = colorScheme.surfaceVariant.copy(alpha = 0.62f),
        contentColor = colorScheme.onSurfaceVariant,
        backgroundColor = colorScheme.surface,
        fallbackContentColors = listOf(colorScheme.onSurface, colorScheme.onBackground),
    )
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        models.forEach { model ->
            AppSurface(
                shape = AppShapes.container(ContainerLevel.Chip),
                color = if (showAuthorizationLabels && model.requiresExplicitApproval) {
                    approvalColors.containerColor
                } else {
                    standardColors.containerColor
                }
            ) {
                AppText(
                    text = if (showAuthorizationLabels && model.requiresExplicitApproval) {
                        stringResource(R.string.plug_perm_needs_auth, localizedCapabilityLabel(model.capability))
                    } else {
                        localizedCapabilityLabel(model.capability)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (showAuthorizationLabels && model.requiresExplicitApproval) {
                        approvalColors.contentColor
                    } else {
                        standardColors.contentColor
                    },
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun PluginCapabilityDetailSection(
    capabilities: Set<com.android.purebilibili.plugin.sdk.PluginCapability>,
    showAuthorizationLabels: Boolean = true,
    modifier: Modifier = Modifier
) {
    val models = remember(capabilities) { resolvePluginCapabilityUiModels(capabilities) }
    if (models.isEmpty()) return
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppText(
            text = stringResource(if (showAuthorizationLabels) R.string.plug_perm_title_auth else R.string.plug_perm_title_features),
            style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
            color = AppContentColors.accent()
        )
        models.forEach { model ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                AppText(
                    text = if (showAuthorizationLabels && model.requiresExplicitApproval) {
                        stringResource(R.string.plug_perm_needs_confirm, localizedCapabilityLabel(model.capability))
                    } else {
                        localizedCapabilityLabel(model.capability)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = AppContentColors.primaryText()
                )
                AppText(
                    text = localizedCapabilityDescription(model.capability),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText()
                )
            }
        }
    }
}

@Composable
private fun JsonPluginStatsNotificationSection(
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onSendTest: () -> Unit
) {
    val notificationIconTint = rememberAdaptivePreferenceIconContainerColor(AppContentColors.accent())
    val notificationIconContentColor = rememberAdaptivePreferenceIconContentColor(notificationIconTint)
    AppSurface(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .clip(AppShapes.container(ContainerLevel.Card)),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (LocalAppUiStyle.current == AppUiStyle.MIUIX || com.android.purebilibili.core.ui.components.useColorfulPreferenceIcons()) {
                    SettingsFunctionIcon(
                        title = stringResource(R.string.plug_stats_notify_title),
                        imageVector = rememberSettingsVector(R.drawable.ph_bell_24, R.drawable.ms_notifications_24),
                    )
                } else Box(
                    modifier = Modifier
                        .size(36.dp)
                        .adaptiveSquircleBackground(notificationIconTint, 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AppIcon(
                        imageVector = rememberSettingsVector(R.drawable.ph_bell_24, R.drawable.ms_notifications_24),
                        contentDescription = null,
                        tint = notificationIconContentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = stringResource(R.string.plug_stats_notify_title),
                        style = MaterialTheme.typography.bodyLarge,
                        color = AppContentColors.primaryText()
                    )
                    AppText(
                        text = stringResource(R.string.plug_stats_notify_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText()
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                AppAdaptiveSwitch(
                    checked = enabled,
                    onCheckedChange = onEnabledChange
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 66.dp)
                    .height(0.5.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            )
            AppTextButton(
                onClick = onSendTest,
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                AppIcon(rememberSettingsVector(R.drawable.ph_bell_ringing_24, R.drawable.ms_notifications_24), null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                AppText(stringResource(R.string.plug_send_test_notify), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/**
 * JSON 规则插件列表项
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun JsonPluginItem(
    loaded: com.android.purebilibili.core.plugin.json.LoadedJsonPlugin,
    filterCount: Int,
    index: Int,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onResetStats: () -> Unit = {},
    onTest: () -> Unit = {}
) {
    val plugin = loaded.plugin
    var showDeleteDialog by remember(plugin.id) { mutableStateOf(false) }
    var isExpanded by remember(plugin.id) { mutableStateOf(false) }
    val jsonPluginTint = rememberPluginEntryIconTint(index)
    val jsonPluginIconContentColor = rememberAdaptivePreferenceIconContentColor(jsonPluginTint)

    Column(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { isExpanded = !isExpanded }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // 图标
                Box(
                    modifier = Modifier
                        .size(if ((LocalAppUiStyle.current == AppUiStyle.MIUIX || com.android.purebilibili.core.ui.components.useColorfulPreferenceIcons()) && plugin.iconUrl.isNullOrBlank()) 32.dp else 36.dp)
                        .adaptiveSquircleBackground(
                            if ((LocalAppUiStyle.current == AppUiStyle.MIUIX || com.android.purebilibili.core.ui.components.useColorfulPreferenceIcons()) && plugin.iconUrl.isNullOrBlank()) Color.Transparent else jsonPluginTint,
                            10.dp,
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (!plugin.iconUrl.isNullOrBlank()) {
                        PageAwareAsyncImage(
                            model = plugin.iconUrl,
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(AppShapes.container(ContainerLevel.Field))
                        )
                    } else {
                        SettingsFunctionIcon(
                            title = plugin.name,
                            imageVector = rememberSettingsVector(R.drawable.ph_terminal_window_24, R.drawable.ms_terminal_24),
                            contentDescription = null,
                            tint = jsonPluginIconContentColor,
                            nativeSize = 20.dp
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                AppText(
                    text = plugin.name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                    color = AppContentColors.primaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(8.dp))
                AppAdaptiveSwitch(checked = loaded.enabled, onCheckedChange = onToggle)
            }
            if (plugin.description.isNotBlank()) {
                AppText(plugin.description, style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AppText("v${plugin.version}", style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                AppText(stringResource(if (plugin.type == "feed") R.string.plug_rule_type_feed else R.string.plug_rule_type_danmaku), style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText())
                AppText(stringResource(R.string.plug_rule_count, plugin.rules.size), style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText())
                if (plugin.author.isNotBlank() && plugin.author != "Unknown") {
                    AppText(stringResource(R.string.plug_author_line, plugin.author), style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppText(
                    stringResource(R.string.plug_filtered_count, filterCount),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (filterCount > 0) AppContentColors.success() else AppContentColors.secondaryText(),
                )
                AppText(stringResource(if (isExpanded) R.string.plug_collapse else R.string.plug_manage_rules), style = MaterialTheme.typography.labelMedium,
                    color = AppContentColors.secondaryText())
                AppIcon(
                    imageVector = rememberSettingsVector(if (isExpanded) settingsIconResource(R.drawable.ph_caret_up_24, R.drawable.ms_keyboard_arrow_up_24) else settingsIconResource(R.drawable.ph_caret_down_24, R.drawable.ms_keyboard_arrow_down_24)),
                    contentDescription = null,
                    tint = AppContentColors.secondaryText(),
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        //  展开的操作区域
        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            AppSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                shape = AppShapes.container(ContainerLevel.Chip)
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    // 测试规则按钮
                    AppTextButton(
                        onClick = onTest,
                    ) {
                        AppIcon(rememberSettingsVector(R.drawable.ph_lightbulb_24, R.drawable.ms_lightbulb_24), null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        AppText(stringResource(R.string.plug_test_rules), style = MaterialTheme.typography.labelMedium)
                    }

                    // 重置统计按钮
                    AppTextButton(
                        onClick = onResetStats,
                    ) {
                        AppIcon(rememberSettingsVector(R.drawable.ph_arrows_clockwise_24, R.drawable.ms_refresh_24), null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        AppText(stringResource(R.string.plug_reset_stats), style = MaterialTheme.typography.labelMedium)
                    }

                    SettingsNavigationContainerOrigin(
                        target = BiliPaiNavKey.JsonPluginEditor(plugin.id),
                        onClick = onEdit,
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) { contentModifier, open ->
                        AppTextButton(
                            onClick = open,
                            modifier = contentModifier,
                        ) {
                            AppIcon(rememberSettingsVector(R.drawable.ph_note_pencil_24, R.drawable.ms_edit_note_24), null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            AppText(stringResource(R.string.plug_edit), style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    // 删除按钮
                    AppTextButton(
                        onClick = { showDeleteDialog = true },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = AppContentColors.error()
                        )
                    ) {
                        AppIcon(rememberSettingsVector(R.drawable.ph_trash_24, R.drawable.ms_delete_24), null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        AppText(stringResource(R.string.common_delete), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }

    // 删除确认对话框
    if (showDeleteDialog) {
        AppAlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { AppText(stringResource(R.string.plug_delete_plugin_title)) },
            text = { AppText(stringResource(R.string.plug_delete_plugin_confirm, plugin.name)) },
            confirmButton = {
                AppDialogAction(onClick = {
                    onDelete()
                    showDeleteDialog = false
                }, tone = AppDialogActionTone.DESTRUCTIVE) {
                    AppText(stringResource(R.string.common_delete))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { showDeleteDialog = false }) {
                    AppText(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

/**
 *  测试结果对话框
 */
@Composable
private fun TestResultDialog(
    pluginName: String,
    originalCount: Int,
    filteredCount: Int,
    filteredVideos: List<com.android.purebilibili.data.model.response.VideoItem>,
    onDismiss: () -> Unit
) {
    val blockedCount = originalCount - filteredCount
    val dialogIconTint = rememberAdaptiveSemanticIconTint(AppContentColors.accent())
    val resultContainerColor = com.android.purebilibili.core.theme.opaqueCompositeOver(
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
        MaterialTheme.colorScheme.surface,
    )

    AppAlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            SettingsFunctionIcon(
                rememberSettingsVector(R.drawable.ph_lightbulb_24, R.drawable.ms_lightbulb_24),
                title = stringResource(R.string.plug_rule_test_title),
                contentDescription = null,
                tint = dialogIconTint
            )
        },
        title = { AppText(stringResource(R.string.plug_rule_test_title)) },
        text = {
            Column {
                AppText(
                    text = stringResource(R.string.plug_plugin_line, pluginName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppContentColors.secondaryText()
                )
                Spacer(modifier = Modifier.height(12.dp))

                // 统计卡片
                AppSurface(
                    shape = AppShapes.container(ContainerLevel.Chip),
                    color = resultContainerColor,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AppText(
                                text = "$originalCount",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = AppContentColors.primaryText()
                            )
                            AppText(
                                text = stringResource(R.string.plug_test_samples),
                                style = MaterialTheme.typography.labelSmall,
                                color = AppContentColors.secondaryText()
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AppText(
                                text = "$blockedCount",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (blockedCount > 0) AppContentColors.success() else AppContentColors.primaryText()
                            )
                            AppText(
                                text = stringResource(R.string.plug_test_filtered),
                                style = MaterialTheme.typography.labelSmall,
                                color = AppContentColors.secondaryText()
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AppText(
                                text = "$filteredCount",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = AppContentColors.primaryText()
                            )
                            AppText(
                                text = stringResource(R.string.plug_test_kept),
                                style = MaterialTheme.typography.labelSmall,
                                color = AppContentColors.secondaryText()
                            )
                        }
                    }
                }

                // 被过滤的视频列表
                if (filteredVideos.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    AppText(
                        text = stringResource(R.string.plug_test_filtered_examples),
                        style = MaterialTheme.typography.labelMedium,
                        color = AppContentColors.secondaryText()
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Column {
                        filteredVideos.take(3).forEach { video ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppIcon(
                                    rememberSettingsVector(R.drawable.ph_trash_24, R.drawable.ms_delete_24),
                                    contentDescription = null,
                                    tint = AppContentColors.error().copy(alpha = 0.7f),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    AppText(
                                        text = video.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        color = AppContentColors.primaryText()
                                    )
                                    AppText(
                                        text = stringResource(R.string.plug_duration_line, formatDuration(video.duration)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppContentColors.secondaryText()
                                    )
                                }
                            }
                        }
                        if (filteredVideos.size > 3) {
                            AppText(
                                text = stringResource(R.string.plug_more_videos, filteredVideos.size - 3),
                                style = MaterialTheme.typography.labelSmall,
                                color = AppContentColors.secondaryText(),
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                } else if (blockedCount == 0) {
                    Spacer(modifier = Modifier.height(12.dp))
                    AppText(
                        text = stringResource(R.string.plug_test_no_match),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.success()
                    )
                }
            }
        },
        confirmButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(R.string.common_confirm))
            }
        }
    )
}

/**
 * 格式化时长（秒 -> 分:秒）
 */
private fun formatDuration(seconds: Int): String {
    return FormatUtils.formatDuration(seconds)
}

@Composable
private fun localizedTonePolicyLabel(
    policy: com.android.purebilibili.core.plugin.skin.UiSkinTonePolicy,
): String = when (policy) {
    com.android.purebilibili.core.plugin.skin.UiSkinTonePolicy.AUTO -> stringResource(R.string.plug_tone_auto)
    com.android.purebilibili.core.plugin.skin.UiSkinTonePolicy.FORCE_LIGHT_BG -> stringResource(R.string.plug_tone_light)
    com.android.purebilibili.core.plugin.skin.UiSkinTonePolicy.FORCE_DARK_BG -> stringResource(R.string.plug_tone_dark)
}

@Composable
private fun localizedCapabilityLabel(
    capability: com.android.purebilibili.plugin.sdk.PluginCapability,
): String = when (capability) {
    com.android.purebilibili.plugin.sdk.PluginCapability.PLAYER_STATE -> stringResource(R.string.plug_cap_player_state_label)
    com.android.purebilibili.plugin.sdk.PluginCapability.PLAYER_CONTROL -> stringResource(R.string.plug_cap_player_control_label)
    com.android.purebilibili.plugin.sdk.PluginCapability.PLAYBACK_CDN -> stringResource(R.string.plug_cap_playback_cdn_label)
    com.android.purebilibili.plugin.sdk.PluginCapability.DANMAKU_STREAM -> stringResource(R.string.plug_cap_danmaku_stream_label)
    com.android.purebilibili.plugin.sdk.PluginCapability.DANMAKU_MUTATION -> stringResource(R.string.plug_cap_danmaku_mutation_label)
    com.android.purebilibili.plugin.sdk.PluginCapability.RECOMMENDATION_CANDIDATES -> stringResource(R.string.plug_cap_recommendation_label)
    com.android.purebilibili.plugin.sdk.PluginCapability.LOCAL_HISTORY_READ -> stringResource(R.string.plug_cap_history_label)
    com.android.purebilibili.plugin.sdk.PluginCapability.LOCAL_FEEDBACK_READ -> stringResource(R.string.plug_cap_feedback_label)
    com.android.purebilibili.plugin.sdk.PluginCapability.NETWORK -> stringResource(R.string.plug_cap_network_label)
    com.android.purebilibili.plugin.sdk.PluginCapability.PLUGIN_STORAGE -> stringResource(R.string.plug_cap_storage_label)
    com.android.purebilibili.plugin.sdk.PluginCapability.EXTERNAL_MEDIA_PLAYBACK -> stringResource(R.string.plug_cap_ext_media_label)
    com.android.purebilibili.plugin.sdk.PluginCapability.FEED_SOURCE -> stringResource(R.string.plug_cap_feed_source_label)
}

@Composable
private fun localizedCapabilityDescription(
    capability: com.android.purebilibili.plugin.sdk.PluginCapability,
): String = when (capability) {
    com.android.purebilibili.plugin.sdk.PluginCapability.PLAYER_STATE -> stringResource(R.string.plug_cap_player_state_desc)
    com.android.purebilibili.plugin.sdk.PluginCapability.PLAYER_CONTROL -> stringResource(R.string.plug_cap_player_control_desc)
    com.android.purebilibili.plugin.sdk.PluginCapability.PLAYBACK_CDN -> stringResource(R.string.plug_cap_playback_cdn_desc)
    com.android.purebilibili.plugin.sdk.PluginCapability.DANMAKU_STREAM -> stringResource(R.string.plug_cap_danmaku_stream_desc)
    com.android.purebilibili.plugin.sdk.PluginCapability.DANMAKU_MUTATION -> stringResource(R.string.plug_cap_danmaku_mutation_desc)
    com.android.purebilibili.plugin.sdk.PluginCapability.RECOMMENDATION_CANDIDATES -> stringResource(R.string.plug_cap_recommendation_desc)
    com.android.purebilibili.plugin.sdk.PluginCapability.LOCAL_HISTORY_READ -> stringResource(R.string.plug_cap_history_desc)
    com.android.purebilibili.plugin.sdk.PluginCapability.LOCAL_FEEDBACK_READ -> stringResource(R.string.plug_cap_feedback_desc)
    com.android.purebilibili.plugin.sdk.PluginCapability.NETWORK -> stringResource(R.string.plug_cap_network_desc)
    com.android.purebilibili.plugin.sdk.PluginCapability.PLUGIN_STORAGE -> stringResource(R.string.plug_cap_storage_desc)
    com.android.purebilibili.plugin.sdk.PluginCapability.EXTERNAL_MEDIA_PLAYBACK -> stringResource(R.string.plug_cap_ext_media_desc)
    com.android.purebilibili.plugin.sdk.PluginCapability.FEED_SOURCE -> stringResource(R.string.plug_cap_feed_source_desc)
}
