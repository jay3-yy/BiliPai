// 文件路径: feature/settings/PluginsScreen.kt
package com.android.purebilibili.feature.settings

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import coil3.compose.AsyncImage
import com.android.purebilibili.R
import com.android.purebilibili.core.plugin.js.BiliPaiJsPluginInstallStore
import com.android.purebilibili.core.plugin.js.BiliPaiJsPluginManifest
import com.android.purebilibili.core.plugin.js.BiliPaiJsRuntime
import com.android.purebilibili.core.plugin.js.BiliPaiJsLayouts
import com.android.purebilibili.feature.plugin.js.BiliPaiJsLayoutPresetStore
import com.android.purebilibili.core.plugin.js.InstalledBiliPaiJsPlugin
import com.android.purebilibili.core.plugin.js.isPlayable
import com.android.purebilibili.core.plugin.js.resolveBiliPaiJsPluginCapabilities
import com.android.purebilibili.core.plugin.kotlinpkg.ExternalKotlinPluginInstallStore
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
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppThemeAdaptiveTabRow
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
    val message = rawMessage?.takeIf { it.isNotBlank() } ?: return "皮肤包导入失败"
    if (message.contains("装扮存档解压后内容超过 33554432 字节")) {
        return "装扮存档资源较大，已放宽导入限制；请重新选择该装扮包导入"
    }
    return message
}

internal fun downloadJsRemotePlugin(url: String): String {
    val request = Request.Builder()
        .url(url)
        .header("User-Agent", "BiliPai")
        .build()
    NetworkModule.okHttpClient.newCall(request).execute().use { response ->
        if (!response.isSuccessful) {
            throw IllegalArgumentException("JS 插件下载失败: HTTP ${response.code}")
        }
        return response.body.string()
    }
}

private data class BiliPaiJsPluginPreview(
    val manifest: BiliPaiJsPluginManifest,
    val script: String,
    val sourceUrl: String?
)

// 扩展工坊仍在开发阶段，暂时隐藏订阅源浏览和管理入口。
private const val SHOW_BPX_WORKSHOP = false

// 常用入口按功能固定排序，不随开关或安装时间变化。
private val pluginCenterCommonOrder = listOf(
    BuiltinPluginIds.SPONSOR_BLOCK,
    BuiltinPluginIds.AD_FILTER,
    BuiltinPluginIds.DANMAKU_ENHANCE,
    BuiltinPluginIds.FEED_FILTER,
    BuiltinPluginIds.TODAY_WATCH,
)

private val pluginCenterStarterRecommendedIds = listOf(
    BuiltinPluginIds.SPONSOR_BLOCK,
    BuiltinPluginIds.AD_FILTER,
    BuiltinPluginIds.DANMAKU_ENHANCE,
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
    }
    val installedBpxExtensions by com.android.purebilibili.core.plugin.bpx.BpxInstaller.extensionsFlow
        .collectAsStateWithLifecycle()
    var loadedBpxRegistries by remember {
        mutableStateOf<List<com.android.purebilibili.core.plugin.bpx.LoadedBpxRegistry>>(emptyList())
    }
    var isLoadingBpxRegistries by remember { mutableStateOf(false) }
    var downloadingRegistryExtensionId by remember { mutableStateOf<String?>(null) }
    var showBpxRegistrySourceDialog by remember { mutableStateOf(false) }
    var customRegistryUrlInput by remember { mutableStateOf("") }
    var customRegistryError by remember { mutableStateOf<String?>(null) }
    var bpxSettingsTarget by remember {
        mutableStateOf<com.android.purebilibili.core.plugin.bpx.InstalledBpxRecord?>(null)
    }
    val effectMatchHintsEnabledFlow = remember(context) {
        PluginStore.effectMatchHintsEnabledFlow(context)
    }
    val effectMatchHintsEnabled by effectMatchHintsEnabledFlow
        .collectAsStateWithLifecycle(initialValue = false)
    val listState = rememberLazyListState()
    SettingsBottomBarScrollEffect(listState)
    val contentBottomPadding = LocalBottomBarContentPadding.current + 16.dp

    // Statistics
    val totalPlugins = plugins.size + jsonPlugins.size
    val enabledPlugins = plugins.count { it.enabled } + jsonPlugins.count { it.enabled }

    // Local UI states
    var jsonStatsNotificationEnabled by remember(context) {
        mutableStateOf(readJsonPluginStatsNotificationConfig(context).enabled)
    }
    fun showToast(message: String) {
        android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
    }
    fun sendJsonStatsTestNotification() {
        val posted = postJsonPluginStatsTestNotification(context)
        showToast(if (posted) "测试通知已发送" else "系统通知未开启")
    }
    val notificationPermission = rememberNotificationPermissionState { granted ->
        if (granted) {
            sendJsonStatsTestNotification()
        } else {
            showToast("通知权限未开启")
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
    var initialImportConsumed by remember(initialImportUrl) { mutableStateOf(false) }
    val kotlinPluginStore = remember(context) {
        ExternalKotlinPluginInstallStore.createDefault(context)
    }
    val jsPluginStore = remember(context) {
        BiliPaiJsPluginInstallStore.createDefault(context)
    }
    val jsRuntime = remember(context) {
        BiliPaiJsRuntime(context)
    }
    val kotlinPluginEntryState = remember { resolveExternalKotlinPluginEntryUiState() }
    var installedKotlinPackages by remember {
        mutableStateOf(kotlinPluginStore.listInstalledPackages())
    }
    var installedJsPlugins by remember {
        mutableStateOf(jsPluginStore.listInstalledPlugins())
    }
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
                        ?: throw IllegalArgumentException("无法读取皮肤包")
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
                uiSkinImportError = resolveUiSkinImportErrorMessage(error.message)
            }
        }
    }

    //  测试对话框状态
    var testingPluginId by remember { mutableStateOf<String?>(null) }
    var testResult by remember { mutableStateOf<Triple<Int, Int, List<com.android.purebilibili.data.model.response.VideoItem>>?>(null) }
    var testingSampleVideos by remember { mutableStateOf<List<com.android.purebilibili.data.model.response.VideoItem>>(emptyList()) }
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
                        stream.readBytes().decodeToString()
                    } ?: throw IllegalArgumentException("无法读取 JS 插件")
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
                jsImportError = error.message ?: "JS 插件预览失败"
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
                    } ?: throw IllegalArgumentException("无法读取 .bplayout 文件")
                    val preset = BiliPaiJsLayoutPresetStore.parsePreset(text)
                        .getOrElse { throw IllegalArgumentException("布局解析失败：${it.message}") }
                    val targetPlugin = jsPluginStore.listInstalledPlugins()
                        .firstOrNull { it.manifest.id == preset.pluginId }
                        ?: throw IllegalArgumentException(
                            "缺少插件：${preset.pluginId}。请先安装对应的 .bilipai.js，再导入此布局。"
                        )
                    val targetModule = targetPlugin.manifest.modules.firstOrNull {
                        (it.id.ifBlank { it.functionName }) == preset.moduleId
                    } ?: throw IllegalArgumentException(
                        "插件 ${targetPlugin.manifest.title} 中没有模块 ${preset.moduleId}，布局可能来自旧版本。"
                    )
                    BiliPaiJsLayoutPresetStore.savePreset(context = context, preset = preset)
                    "已应用布局「${preset.name.ifBlank { targetModule.title }}」：打开「${targetPlugin.manifest.title}」即可看到。"
                }.getOrElse { error -> "导入失败：${error.message ?: "未知错误"}" }
            }
            layoutImportMessage = message
        }
    }

    fun validateImportUrlOrError(raw: String): String? {
        val normalized = raw.trim()
        if (normalized.isBlank()) return "请输入链接地址"
        val uri = Uri.parse(normalized)
        val scheme = uri.scheme?.lowercase()
        if (scheme !in listOf("http", "https") || uri.host.isNullOrBlank()) {
            return "请输入有效的 http/https 地址"
        }
        return null
    }

    fun requestPreview(rawUrl: String) {
        val normalizedUrl = rawUrl.trim()
        if (com.android.purebilibili.core.plugin.bpx.BpxOfflineCodec.isOfflinePreviewUri(normalizedUrl)) {
            com.android.purebilibili.core.plugin.bpx.BpxOfflineCodec
                .decodeOfflinePreviewUri(normalizedUrl)
                .onSuccess { decoded ->
                    bpxPreview = decoded
                    showImportDialog = false
                    importError = null
                }
                .onFailure { error ->
                    importError = error.message ?: "离线二维码扩展解析失败"
                    showImportDialog = true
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
                    runCatching { downloadJsRemotePlugin(normalizedUrl) }
                        .fold(
                            onSuccess = { text -> com.android.purebilibili.core.plugin.bpx.BpxOfflineCodec.parseBpxSource(text) },
                            onFailure = { err -> Result.failure(err) }
                        )
                }
                isPreviewLoading = false
                bpxResult.onSuccess { parsed ->
                    bpxPreview = parsed
                    showImportDialog = false
                }.onFailure { err ->
                    importError = err.message ?: ".bpx 扩展预览失败"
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
                importError = result.exceptionOrNull()?.message ?: "预览失败"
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
                runCatching { downloadJsRemotePlugin(normalizedUrl) }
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
                jsImportError = error.message ?: "JS 插件预览失败"
                showJsImportDialog = true
            }
        }
    }

    LaunchedEffect(initialImportUrl) {
        if (!initialImportConsumed && !initialImportUrl.isNullOrBlank()) {
            initialImportConsumed = true
            importUrl = initialImportUrl.trim()
            requestPreview(importUrl)
        }
    }

    fun androidx.compose.foundation.lazy.LazyListScope.builtInSection(title: String, entries: List<PluginInfo>) {
        if (entries.isNotEmpty()) {
            item(key = title) { PluginCenterSectionTitle(title) }
            item(key = "$title-list") {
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
                                    flatGroup = true,
                                    onClick = { onOpenBuiltInPlugin(pluginId) },
                                ) { contentModifier, open ->
                                    PluginItem(
                                        pluginInfo = pluginInfo,
                                        iconTint = rememberPluginEntryIconTint(plugins.indexOf(pluginInfo)),
                                        onToggle = { enabled -> scope.launch { PluginManager.setEnabled(pluginId, enabled) } },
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
        }
    }

    val missingRecommendedPlugins = remember(plugins) {
        plugins.filter { it.plugin.id in pluginCenterStarterRecommendedIds && !it.enabled }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = settingsScrollContentPadding(
            extraTop = 0.dp,
            extraBottom = contentBottomPadding,
        )
    ) {
            item(key = "plugin-beta-banner") {
                AppSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                        .clip(AppShapes.container(ContainerLevel.Card)),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AppIcon(
                            imageVector = rememberSettingsVector(
                                R.drawable.ph_sparkle_24,
                                R.drawable.ms_auto_awesome_24
                            ),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(20.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AppText(
                                    text = "插件与扩展系统处于 Beta 测试阶段",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AppContentColors.primaryText(),
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                AppSurface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                ) {
                                    AppText(
                                        text = "BETA",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            AppText(
                                text = "当前 .bpx 扩展、装扮部件与第三方沙盒接口仍在持续演进。所有外部扩展均运行于无登录凭证的隔离沙盒，连续超时或异常达 3 次将自动熔断停用。",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                    }
                }
            }

            if (missingRecommendedPlugins.isNotEmpty()) {
                item(key = "starter-recommended-bundle") {
                    AppSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                            .clip(AppShapes.container(ContainerLevel.Card)),
                        color = com.android.purebilibili.core.ui.AppSurfaceTokens.cardContainer(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AppText(
                                text = "新手推荐组合",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = AppContentColors.primaryText(),
                            )
                            AppText(
                                text = "一键开启空降助手、广告净化与弹幕增强，自动跳过片头恰饭片段并优化观感；随时可在下方单独开关。",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                            )
                            com.android.purebilibili.core.ui.components.AppButton(
                                onClick = {
                                    scope.launch {
                                        missingRecommendedPlugins.forEach { info ->
                                            PluginManager.setEnabled(info.plugin.id, true)
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                AppText("一键开启推荐插件（${missingRecommendedPlugins.size} 项）")
                            }
                        }
                    }
                }
            }

            builtInSection("常用插件", commonPlugins)

            if (SHOW_BPX_WORKSHOP) {
                item(key = "bpx-workshop-heading") { PluginCenterSectionTitle("扩展工坊 (.bpx Beta)") }
                item(key = "bpx-workshop-actions") {
                    AppPreferenceGroup(modifier = Modifier.padding(horizontal = 16.dp)) {
                        AppPreference(
                            icon = rememberSettingsVector(R.drawable.ph_compass_24, R.drawable.ms_dashboard_24),
                            title = if (isLoadingBpxRegistries) "正在同步订阅源目录…" else "浏览扩展订阅源工坊",
                            subtitle = if (loadedBpxRegistries.isEmpty()) {
                                "拉取官方食谱与已订阅 registry.json，支持一键安装与版本更新检测"
                            } else {
                                val totalExt = loadedBpxRegistries.sumOf { it.manifest?.extensions?.size ?: 0 }
                                "已加载 ${loadedBpxRegistries.size} 个订阅源 · 共 $totalExt 款扩展（点击刷新）"
                            },
                            onClick = if (isLoadingBpxRegistries) null else ({
                                isLoadingBpxRegistries = true
                                scope.launch {
                                    loadedBpxRegistries = com.android.purebilibili.core.plugin.bpx.BpxRegistryManager
                                        .fetchAllSubscribedRegistries(context)
                                    isLoadingBpxRegistries = false
                                }
                            }),
                        )
                        AppPreferenceDivider()
                        AppPreference(
                            icon = rememberSettingsVector(R.drawable.ph_link_24, R.drawable.ms_link_24),
                            title = "管理自定义扩展源",
                            subtitle = "已订阅 ${com.android.purebilibili.core.plugin.bpx.BpxRegistryManager.getSubscribedUrls(context).size} 个自定义扩展源",
                            onClick = {
                                customRegistryError = null
                                showBpxRegistrySourceDialog = true
                            },
                        )
                    }
                }
            }

            if (installedBpxExtensions.isNotEmpty()) {
                item(key = "bpx-installed-list") {
                    AppSurface(
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .clip(AppShapes.container(ContainerLevel.Card)),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                    ) {
                        Column {
                            installedBpxExtensions.forEachIndexed { index, record ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            AppText(
                                                text = record.manifest.name,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium,
                                                color = AppContentColors.primaryText(),
                                            )
                                            AppText(
                                                text = "v${record.manifest.version}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AppContentColors.secondaryText(),
                                            )
                                            if (record.trippedCount >= 3) {
                                                AppSurface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = MaterialTheme.colorScheme.errorContainer,
                                                ) {
                                                    AppText(
                                                        text = "已熔断",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                                    )
                                                }
                                            }
                                        }
                                        AppText(
                                            text = "${record.manifest.author.name} · ${record.manifest.mounts.joinToString { it.slot }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AppContentColors.secondaryText(),
                                        )
                                    }
                                    if (record.manifest.settings.isNotEmpty()) {
                                        AppTextButton(onClick = { bpxSettingsTarget = record }) {
                                            AppText("配置")
                                        }
                                    }
                                    AppTextButton(
                                        onClick = {
                                            scope.launch {
                                                com.android.purebilibili.core.plugin.bpx.BpxInstaller
                                                    .uninstall(context, record.manifest.id)
                                                showToast("已卸载《${record.manifest.name}》")
                                            }
                                        }
                                    ) {
                                        AppText("卸载", color = AppContentColors.error())
                                    }
                                    AppAdaptiveSwitch(
                                        checked = record.enabled,
                                        onCheckedChange = { checked ->
                                            scope.launch {
                                                com.android.purebilibili.core.plugin.bpx.BpxInstaller
                                                    .setEnabled(context, record.manifest.id, checked)
                                            }
                                        },
                                    )
                                }
                                if (index < installedBpxExtensions.lastIndex) {
                                    AppPreferenceDivider()
                                }
                            }
                        }
                    }
                }
            }

            if (loadedBpxRegistries.isNotEmpty()) {
                item(key = "bpx-registry-catalog") {
                    val installedById = remember(installedBpxExtensions) {
                        installedBpxExtensions.associateBy { it.manifest.id }
                    }
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        loadedBpxRegistries.forEach { loaded ->
                            AppSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(AppShapes.container(ContainerLevel.Card)),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                            ) {
                                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                                    AppText(
                                        text = loaded.manifest?.name ?: loaded.sourceUrl,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = AppContentColors.primaryText(),
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                    )
                                    if (loaded.error != null) {
                                        AppText(
                                            text = "源读取失败：${loaded.error}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AppContentColors.error(),
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                        )
                                    } else {
                                        val entries = loaded.manifest?.extensions.orEmpty()
                                        entries.forEachIndexed { idx, entry ->
                                            val installed = installedById[entry.id]
                                            val hasUpdate = com.android.purebilibili.core.plugin.bpx.BpxRegistryManager
                                                .hasNewerVersion(entry.version, installed?.manifest?.version)
                                            val isFetchingThis = downloadingRegistryExtensionId == entry.id
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        AppText(
                                                            text = entry.name,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.Medium,
                                                            color = AppContentColors.primaryText(),
                                                        )
                                                        if (hasUpdate && installed != null) {
                                                            AppSurface(
                                                                shape = RoundedCornerShape(999.dp),
                                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                            ) {
                                                                AppText(
                                                                    text = "可更新 v${installed.manifest.version} → v${entry.version}",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                                                )
                                                            }
                                                        } else {
                                                            AppText(
                                                                text = "v${entry.version}",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = AppContentColors.secondaryText(),
                                                            )
                                                        }
                                                    }
                                                    if (entry.description.isNotBlank()) {
                                                        AppText(
                                                            text = entry.description,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = AppContentColors.secondaryText(),
                                                        )
                                                    }
                                                    AppText(
                                                        text = entry.slots.joinToString(" · "),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                    )
                                                }
                                                AppTextButton(
                                                    enabled = !isFetchingThis,
                                                    onClick = {
                                                        downloadingRegistryExtensionId = entry.id
                                                        scope.launch {
                                                            val res = com.android.purebilibili.core.plugin.bpx.BpxRegistryManager
                                                                .downloadExtensionPreview(entry)
                                                            downloadingRegistryExtensionId = null
                                                            res.onSuccess { preview ->
                                                                bpxPreview = preview
                                                            }.onFailure { err ->
                                                                showToast(err.message ?: "扩展下载校验失败")
                                                            }
                                                        }
                                                    },
                                                ) {
                                                    AppText(
                                                        when {
                                                            isFetchingThis -> "读取中…"
                                                            hasUpdate -> "更新"
                                                            installed != null -> "重装"
                                                            else -> "安装"
                                                        }
                                                    )
                                                }
                                            }
                                            if (idx < entries.lastIndex) {
                                                AppPreferenceDivider()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "rules-heading") { PluginCenterSectionTitle("自定义规则") }
            item(key = "rule-actions") {
                AppPreferenceGroup(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SettingsNavigationContainerOrigin(
                        target = BiliPaiNavKey.JsonPluginEditor(),
                        onClick = onCreateJsonPlugin,
                        last = false,
                    ) { contentModifier, open ->
                        AppPreference(
                            icon = rememberSettingsVector(R.drawable.ph_note_pencil_24, R.drawable.ms_edit_note_24),
                            title = "编写 JSON 规则",
                            subtitle = "粘贴或编写规则，实时测试过滤结果",
                            onClick = open,
                            contentModifier = contentModifier,
                        )
                    }
                    AppPreferenceDivider()
                    AppPreference(
                        icon = rememberSettingsVector(R.drawable.ph_cloud_arrow_down_24, R.drawable.ms_cloud_download_24),
                        title = "通过链接安装规则",
                        subtitle = "预览 JSON 规则后安装",
                        onClick = { showImportDialog = true },
                    )
                }
            }
            //  已安装的 JSON 插件列表
            if (jsonPlugins.isNotEmpty()) {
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
                            jsonPlugins.forEachIndexed { index, loadedPlugin ->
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
                                            android.widget.Toast.makeText(
                                                context,
                                                "统计已重置",
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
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
                                                    android.widget.Toast.makeText(
                                                        context,
                                                        "获取测试数据失败",
                                                        android.widget.Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            } catch (e: Exception) {
                                                android.widget.Toast.makeText(
                                                    context,
                                                    "测试失败: ${e.message}",
                                                    android.widget.Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    }
                                )
                                if (index < jsonPlugins.lastIndex) {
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

            builtInSection("更多内置插件", otherPlugins)

            item(key = "extensions-heading") { PluginCenterSectionTitle("扩展插件") }
            item(key = "media-import") {
                AppPreferenceGroup(modifier = Modifier.padding(horizontal = 16.dp)) {
                    AppPreference(
                        icon = rememberSettingsVector(R.drawable.ph_terminal_window_24, R.drawable.ms_terminal_24),
                        title = "JS 媒体插件",
                        subtitle = if (isJsPreviewLoading) "正在预览插件…" else "安装媒体来源，打开已安装插件浏览内容",
                        showChevron = false,
                    )
                    FlowRow(
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppTextButton(onClick = { showJsImportDialog = true }, enabled = !isJsPreviewLoading) { AppText("链接安装") }
                        AppTextButton(onClick = { jsPluginPicker.launch("*/*") }, enabled = !isJsPreviewLoading) { AppText("本地文件") }
                        AppTextButton(onClick = { bplayoutPicker.launch("*/*") }) { AppText("导入布局") }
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
                                        jsPluginStore.setEnabled(installed.manifest.id, enabled)
                                        installedJsPlugins = jsPluginStore.listInstalledPlugins()
                                    },
                                    onOpen = { onOpenJsPlugin(installed.manifest.id) },
                                    onTest = { jsTestTarget = installed },
                                    onDelete = {
                                        jsPluginStore.removePlugin(installed.manifest.id)
                                        jsRuntime.clearPluginCache(installed.manifest.id)
                                        installedJsPlugins = jsPluginStore.listInstalledPlugins()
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

            item(key = "kotlin-import") {
                Spacer(Modifier.height(12.dp))
                AppPreferenceGroup(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .alpha(0.55f),
                ) {
                    AppPreference(
                        icon = rememberSettingsVector(R.drawable.ph_file_arrow_up_24, R.drawable.ms_upload_file_fill_24),
                        title = kotlinPluginEntryState.title,
                        subtitle = kotlinPluginEntryState.subtitle,
                        iconTint = AppContentColors.secondaryText().copy(alpha = 0.6f),
                        textColor = AppContentColors.secondaryText(),
                        subtitleColor = AppContentColors.secondaryText().copy(alpha = 0.85f),
                        showChevron = false,
                        onClick = null,
                        trailingContent = { LockedFeatureBadge(kotlinPluginEntryState.badgeText) },
                    )
                }
            }

            if (installedKotlinPackages.isNotEmpty()) {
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
                            buildInstalledExternalPluginUiModels(installedKotlinPackages)
                                .forEachIndexed { index, installed ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            AppText(
                                                text = installed.title,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = AppContentColors.primaryText()
                                            )
                                            AppText(
                                                text = "${installed.subtitle} · ${installed.stateText}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = AppContentColors.secondaryText()
                                            )
                                            AppText(
                                                text = installed.packageHashText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = AppContentColors.secondaryText()
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        AppTextButton(
                                            onClick = {
                                                kotlinPluginStore.removeInstalledPackage(installed.pluginId)
                                                kotlinPluginStore.revokeAuthorization(
                                                    installed.pluginId,
                                                    installed.packageSha256,
                                                )
                                                installedKotlinPackages = kotlinPluginStore.listInstalledPackages()
                                            }
                                        ) {
                                            AppText("移除")
                                        }
                                    }
                                    if (index < installedKotlinPackages.lastIndex) {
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

            item(key = "skins-heading") { PluginCenterSectionTitle("界面装扮") }
            item(key = "skin-actions") {
                AppPreferenceGroup(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SettingsNavigationContainerOrigin(
                        target = BiliPaiNavKey.PluginSkinCatalog,
                        onClick = onOpenSkinCatalog,
                        last = false,
                    ) { contentModifier, open ->
                        AppPreference(
                            icon = rememberSettingsVector(R.drawable.ph_cloud_24, R.drawable.ms_cloud_fill_24),
                            title = "在线装扮",
                            subtitle = "浏览装扮，预览后安装",
                            onClick = open,
                            contentModifier = contentModifier,
                        )
                    }
                    AppPreferenceDivider()
                    AppPreference(
                        icon = rememberSettingsVector(R.drawable.ph_paint_brush_24, R.drawable.ms_brush_fill_24),
                        title = "导入装扮包",
                        subtitle = if (isUiSkinPackageLoading) "正在读取装扮及所需资源…" else "支持 .bpskin、主题 ZIP 和装扮 JSON",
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

            item(key = "notifications-heading") { PluginCenterSectionTitle("通知与提示") }
            item {
                AppSurface(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .clip(AppShapes.container(ContainerLevel.Card)),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                scope.launch {
                                    PluginStore.setEffectMatchHintsEnabled(
                                        context,
                                        !effectMatchHintsEnabled
                                    )
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            AppText(
                                text = "显示插件生效提示",
                                style = MaterialTheme.typography.bodyLarge,
                                color = AppContentColors.primaryText()
                            )
                            AppText(
                                text = "去广告、内容过滤或弹幕增强命中时显示提示",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText()
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        AppAdaptiveSwitch(
                            checked = effectMatchHintsEnabled,
                            onCheckedChange = { enabled ->
                                scope.launch {
                                    PluginStore.setEffectMatchHintsEnabled(context, enabled)
                                }
                            }
                        )
                    }
                }
            }

            if (jsonPlugins.isNotEmpty()) {
                item {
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
            item { Spacer(modifier = Modifier.height(32.dp)) }
        }

    layoutImportMessage?.let { message ->
        AppAlertDialog(
            onDismissRequest = { layoutImportMessage = null },
            title = { AppText("布局导入结果") },
            text = { AppText(message) },
            confirmButton = {
                AppTextButton(onClick = { layoutImportMessage = null }) {
                    AppText("好")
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
            icon = { SettingsFunctionIcon(rememberSettingsVector(R.drawable.ph_terminal_window_24, R.drawable.ms_terminal_24), title = "导入 JS 媒体插件") },
            title = { AppText("导入 JS 媒体插件") },
            text = {
                Column {
                    AppText(
                        text = "输入 JS 插件链接。安装前只展示插件信息、模块和权限，确认后默认保持禁用。",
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
                        label = "JS 插件链接",
                        placeholder = "例如：https://example.com/plugin.js",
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
                            AppText("正在预览…")
                        }
                    }
                }
            },
            confirmButton = {
                AppTextButton(
                    onClick = { requestJsPreview(jsImportUrl) },
                    enabled = !isJsPreviewLoading
                ) {
                    AppText("预览")
                }
            },
            dismissButton = {
                AppTextButton(
                    onClick = {
                        showJsImportDialog = false
                        jsImportUrl = ""
                        jsImportError = null
                    },
                    enabled = !isJsPreviewLoading
                ) {
                    AppText("取消")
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
            icon = { SettingsFunctionIcon(rememberSettingsVector(R.drawable.ph_shield_24, R.drawable.ms_shield_fill_24), title = "JS 插件预览") },
            title = { AppText("JS 插件预览") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppText(
                        text = preview.manifest.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = AppContentColors.primaryText()
                    )
                    AppText(
                        text = "${preview.manifest.id} · v${preview.manifest.version} · ${preview.manifest.author.ifBlank { "未知作者" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText()
                    )
                    AppText(
                        text = preview.manifest.description.ifBlank { "无描述" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppContentColors.secondaryText()
                    )
                    AppText(
                        text = "模块：${preview.manifest.modules.joinToString("、") { it.title }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText()
                    )
                    AppText(
                        text = "来源：${preview.sourceUrl ?: "本地文件"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText()
                    )
                    PluginCapabilityDetailSection(
                        capabilities = resolveBiliPaiJsPluginCapabilities(preview.manifest)
                    )
                    AppText(
                        text = "外部 JS 由用户信任源提供；不会暴露登录 Cookie、Token、本地文件路径或 Android 对象。",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.error()
                    )
                    if (isJsInstalling) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppCircularProgressIndicator(modifier = Modifier.size(18.dp))
                            AppText("正在安装…", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                AppTextButton(
                    enabled = !isJsInstalling,
                    onClick = {
                        isJsInstalling = true
                        val result = jsPluginStore.installPlugin(
                            manifest = preview.manifest,
                            script = preview.script,
                            sourceUrl = preview.sourceUrl,
                            grantedCapabilities = preview.manifest.permissions
                        )
                        isJsInstalling = false
                        result.onSuccess {
                            installedJsPlugins = jsPluginStore.listInstalledPlugins()
                            jsPreview = null
                            jsImportUrl = ""
                            jsImportError = null
                            android.widget.Toast.makeText(
                                context,
                                "JS 插件已安装，默认未启用",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }.onFailure { error ->
                            jsImportError = error.message ?: "JS 插件安装失败"
                        }
                    }
                ) {
                    AppText("确认安装")
                }
            },
            dismissButton = {
                AppTextButton(
                    enabled = !isJsInstalling,
                    onClick = { jsPreview = null }
                ) {
                    AppText("取消")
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
            icon = { SettingsFunctionIcon(rememberSettingsVector(R.drawable.ph_cloud_arrow_down_24, R.drawable.ms_cloud_download_24), title = "导入外部插件") },
            title = { AppText("导入外部插件") },
            text = {
                Column {
                    AppText(
                        text = "粘贴规则插件的 http 或 https 链接",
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
                        label = "插件链接",
                        placeholder = "例如：https://example.com/plugin.json",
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
                            AppText("正在安装…")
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
                            AppText("正在加载插件信息…")
                        }
                    }
                }
            },
            confirmButton = {
                AppTextButton(
                    onClick = {
                        requestPreview(importUrl)
                    },
                    enabled = !isImporting && !isPreviewLoading
                ) {
                    AppText("预览")
                }
            },
            dismissButton = {
                AppTextButton(
                    onClick = {
                        showImportDialog = false
                        importUrl = ""
                        importError = null
                    },
                    enabled = !isImporting && !isPreviewLoading
                ) {
                    AppText("取消")
                }
            }
        )
    }

    if (isPreviewLoading && !showImportDialog) {
        AppAlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            title = { AppText("加载中") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppCircularProgressIndicator(modifier = Modifier.size(20.dp))
                    AppText("正在加载插件信息…")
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
                        AsyncImage(
                            model = plugin.iconUrl,
                            contentDescription = null,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(AppShapes.container(ContainerLevel.Chip))
                        )
                    } else {
                        SettingsFunctionIcon(
                            rememberSettingsVector(R.drawable.ph_puzzle_piece_24, R.drawable.ms_extension_24),
                            title = "确认安装插件",
                        )
                    }
                },
                title = { AppText("确认安装插件") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppText(
                            text = plugin.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = AppContentColors.primaryText()
                        )
                        AppText(
                            text = plugin.description.ifEmpty { "无描述" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppContentColors.secondaryText()
                        )
                        AppText(
                            text = "作者：${plugin.author}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText()
                        )
                        AppText(
                            text = "版本：${plugin.version} · 类型：${plugin.type} · 规则数：${plugin.rules.size}",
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
                                    text = "正在安装…",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    AppTextButton(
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
                                    android.widget.Toast.makeText(
                                        context,
                                        "插件 \"${result.getOrNull()?.name}\" 安装成功！",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    importError = result.exceptionOrNull()?.message ?: "安装失败"
                                    showImportDialog = true
                                }
                            }
                        }
                    ) {
                        AppText("确认安装")
                    }
                },
                dismissButton = {
                    AppTextButton(
                        enabled = !isImporting,
                        onClick = { showPreviewDialog = false }
                    ) {
                        AppText("取消")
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
            icon = { SettingsFunctionIcon(rememberSettingsVector(R.drawable.ph_paint_brush_24, R.drawable.ms_brush_fill_24), title = "装扮包预览") },
            title = { AppText("装扮包预览") },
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
                        AppText("导入方式", style = com.android.purebilibili.core.ui.appSectionLabelTextStyle())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppTextButton(onClick = { uiSkinImportMode = UiSkinImportMode.FULL_SKIN }) {
                                AppText(if (uiSkinImportMode == UiSkinImportMode.FULL_SKIN) "✓ 完整皮肤" else "完整皮肤")
                            }
                            AppTextButton(onClick = {
                                uiSkinImportMode = UiSkinImportMode.PERSONAL_BACKGROUND_ONLY
                            }) {
                                AppText(
                                    if (uiSkinImportMode == UiSkinImportMode.PERSONAL_BACKGROUND_ONLY) {
                                        "✓ 仅个人背景"
                                    } else {
                                        "仅个人背景"
                                    }
                                )
                            }
                        }
                    }
                    UiSkinImagePreviewGrid(items = imagePreviewItems)
                    AppText(
                        text = "皮肤只包含图片和配色，不执行代码。完整插画皮肤使用通栏底栏；其他皮肤沿用当前底栏样式。",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText()
                    )
                }
            },
            confirmButton = {
                AppTextButton(
                    onClick = {
                        val bytes = uiSkinPackageBytes ?: return@AppTextButton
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
                            android.widget.Toast.makeText(
                                context,
                                "皮肤包已保存并启用",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }.onFailure { error ->
                            uiSkinImportError = error.message ?: "皮肤包导入失败"
                            uiSkinPreview = null
                            uiSkinPackageBytes = null
                            uiSkinPreviewAssetFiles = emptyMap()
                        }
                    }
                ) {
                    AppText("保存并启用")
                }
            },
            dismissButton = {
                AppTextButton(
                    onClick = {
                        uiSkinPreview = null
                        uiSkinPackageBytes = null
                        uiSkinPreviewAssetFiles = emptyMap()
                    }
                ) {
                    AppText("取消")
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
            icon = { SettingsFunctionIcon(rememberSettingsVector(R.drawable.ph_eye_24, R.drawable.ms_visibility_24), title = "装扮与部件管理") },
            title = { AppText("装扮预览与部件管理") },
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
                            text = "顶栏与状态栏明暗策略",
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
                                        text = policy.label,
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
                            text = "生效部件分项开关（与官方装扮部件自由混搭对齐）",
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
                            text = "评论区装扮粉丝编号（本人评论显示 CO.${uiSkinState.customFanNumber}）",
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
                                placeholder = "例如 000088",
                                modifier = Modifier.weight(1f)
                            )
                            AppTextButton(
                                onClick = {
                                    UiSkinSettingsStore.setCustomFanNumber(context, fanNumberDraft)
                                    showToast("已更新粉丝编号铭牌")
                                }
                            ) {
                                AppText("保存编号")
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
                AppTextButton(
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
                        android.widget.Toast.makeText(
                            context,
                            "已启用皮肤",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    },
                    enabled = !isActive
                ) {
                    AppText(if (isActive) "当前生效中" else "启用皮肤")
                }
            },
            dismissButton = {
                AppTextButton(onClick = { uiSkinInstalledPreview = null }) {
                    AppText("关闭")
                }
            }
        )
    }

    uiSkinPendingDelete?.let { skin ->
        AppAlertDialog(
            onDismissRequest = { uiSkinPendingDelete = null },
            icon = { SettingsFunctionIcon(rememberSettingsVector(R.drawable.ph_trash_24, R.drawable.ms_delete_24), title = "删除装扮") },
            title = { AppText("删除装扮") },
            text = { AppText("确定要删除装扮 \"${skin.displayName}\" 吗？删除后会清理本地包和已解压资源。") },
            confirmButton = {
                AppTextButton(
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
                                android.widget.Toast.makeText(
                                    context,
                                    "皮肤已删除",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                            uiSkinPendingDelete = null
                        }.onFailure { error ->
                            uiSkinPendingDelete = null
                            uiSkinImportError = error.message ?: "皮肤删除失败"
                        }
                    }
                ) {
                    AppText("删除", color = AppContentColors.error())
                }
            },
            dismissButton = {
                AppTextButton(onClick = { uiSkinPendingDelete = null }) {
                    AppText("取消")
                }
            }
        )
    }

    bpxPreview?.let { preview ->
        val manifest = preview.manifest
        val requiredSettings = remember(manifest.id, manifest.version) {
            manifest.settings.filter { it.required || it.type == "secret" }
        }
        val settingDrafts = remember(manifest.id, manifest.version) {
            mutableStateMapOf<String, String>()
        }
        val maxDialogHeight = LocalConfiguration.current.screenHeightDp.dp * 0.64f
        AppAlertDialog(
            onDismissRequest = { if (!bpxInstalling) bpxPreview = null },
            icon = {
                SettingsFunctionIcon(
                    rememberSettingsVector(R.drawable.ph_puzzle_piece_24, R.drawable.ms_extension_24),
                    title = "扩展安装核验单"
                )
            },
            title = { AppText("扩展安装核验单 (.bpx)") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxDialogHeight)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AppText(
                        text = manifest.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AppContentColors.primaryText()
                    )
                    AppText(
                        text = "${manifest.id} · v${manifest.version} · SHA-256 ${preview.sha256.take(12)}…",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText()
                    )
                    if (manifest.description.isNotBlank()) {
                        AppText(
                            text = manifest.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppContentColors.primaryText()
                        )
                    }

                    // 创作者名片（Creator Card）：支持一键直达创作者 B 站个人空间
                    AppSurface(
                        shape = AppShapes.container(ContainerLevel.Card),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                AppText(
                                    text = manifest.author.name.take(1),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                AppText(
                                    text = manifest.author.name,
                                    style = com.android.purebilibili.core.ui.appCompactChipBaseTextStyle(),
                                    fontWeight = FontWeight.SemiBold,
                                    color = AppContentColors.primaryText()
                                )
                                AppText(
                                    text = manifest.author.bio?.takeIf { it.isNotBlank() }
                                        ?: "感谢社区创作者贡献",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = AppContentColors.secondaryText()
                                )
                            }
                            val creatorMid = manifest.author.biliMid ?: 0L
                            if (creatorMid > 0L) {
                                AppTextButton(onClick = { onOpenCreatorSpace(creatorMid) }) {
                                    AppText("访问 B 站空间")
                                }
                            }
                        }
                    }

                    // 挂载插槽可视化预览
                    AppText(
                        text = "安装后将原位出现在：",
                        style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                        color = AppContentColors.primaryText()
                    )
                    preview.slotDisplayLabels().forEach { slotText ->
                        AppText(
                            text = "• $slotText",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText()
                        )
                    }

                    // 最小权限与凭证隔离承诺
                    AppText(
                        text = "沙盒最小权限核验：",
                        style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                        color = AppContentColors.primaryText()
                    )
                    val domains = manifest.permissions.networkDomains
                    AppText(
                        text = if (domains.isEmpty()) {
                            "🔒 纯本地运行（0 外部联网请求）· 绝不接触 B 站账号登录凭证"
                        } else {
                            "🌐 仅允许访问域名：${domains.joinToString(", ")}\n🔒 独立无 Cookie 沙盒，无法读取您的 B 站登录凭证"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText()
                    )

                    if (requiredSettings.isNotEmpty()) {
                        AppText(
                            text = "初始配置（保存在本机隔离存储）：",
                            style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                            color = AppContentColors.primaryText()
                        )
                        requiredSettings.forEach { field ->
                            AppTextField(
                                value = settingDrafts[field.key].orEmpty(),
                                onValueChange = { settingDrafts[field.key] = it },
                                singleLine = true,
                                placeholder = field.placeholder ?: field.title,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            },
            confirmButton = {
                AppTextButton(
                    enabled = !bpxInstalling,
                    onClick = {
                        bpxInstalling = true
                        scope.launch {
                            val installResult = withContext(Dispatchers.IO) {
                                com.android.purebilibili.core.plugin.bpx.BpxInstaller.installAndActivate(
                                    context = context,
                                    preview = preview,
                                    settingValues = settingDrafts.toMap(),
                                )
                            }
                            bpxInstalling = false
                            installResult.onSuccess {
                                installedUiSkins = uiSkinStore.listInstalledPackages()
                                bpxPreview = null
                                showToast("扩展《${manifest.name}》已安装并启用")
                            }.onFailure { err ->
                                showToast(err.message ?: "扩展安装失败")
                            }
                        }
                    }
                ) {
                    AppText(if (bpxInstalling) "启用中…" else "确认授权并启用")
                }
            },
            dismissButton = {
                AppTextButton(
                    enabled = !bpxInstalling,
                    onClick = { bpxPreview = null }
                ) {
                    AppText("取消")
                }
            }
        )
    }

    if (showBpxRegistrySourceDialog) {
        val currentUrls = remember(showBpxRegistrySourceDialog, customRegistryUrlInput) {
            com.android.purebilibili.core.plugin.bpx.BpxRegistryManager.getSubscribedUrls(context)
        }
        AppAlertDialog(
            onDismissRequest = { showBpxRegistrySourceDialog = false },
            icon = {
                SettingsFunctionIcon(
                    rememberSettingsVector(R.drawable.ph_link_24, R.drawable.ms_link_24),
                    title = "管理自定义订阅源"
                )
            },
            title = { AppText("扩展订阅源 (registry.json)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppText(
                        text = "添加任意遵循 .bpx v1 规范的静态 registry.json 地址（如 GitHub Raw 或个人静态站），无需搭服务器即可分发更新。",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                    currentUrls.forEach { url ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AppText(
                                text = url,
                                style = MaterialTheme.typography.labelSmall,
                                color = AppContentColors.primaryText(),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (url != com.android.purebilibili.core.plugin.bpx.OFFICIAL_STARTER_REGISTRY_URL) {
                                AppTextButton(
                                    onClick = {
                                        com.android.purebilibili.core.plugin.bpx.BpxRegistryManager
                                            .removeSubscribedUrl(context, url)
                                        customRegistryUrlInput = customRegistryUrlInput.trim()
                                    }
                                ) {
                                    AppText("移除", color = AppContentColors.error())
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
                AppTextButton(
                    onClick = {
                        if (customRegistryUrlInput.isBlank()) {
                            showBpxRegistrySourceDialog = false
                            return@AppTextButton
                        }
                        com.android.purebilibili.core.plugin.bpx.BpxRegistryManager
                            .addSubscribedUrl(context, customRegistryUrlInput)
                            .onSuccess {
                                customRegistryUrlInput = ""
                                showBpxRegistrySourceDialog = false
                                isLoadingBpxRegistries = true
                                scope.launch {
                                    loadedBpxRegistries = com.android.purebilibili.core.plugin.bpx.BpxRegistryManager
                                        .fetchAllSubscribedRegistries(context)
                                    isLoadingBpxRegistries = false
                                }
                            }
                            .onFailure { err ->
                                customRegistryError = err.message ?: "无效的订阅源地址"
                            }
                    }
                ) {
                    AppText(if (customRegistryUrlInput.isBlank()) "完成" else "添加并同步")
                }
            },
            dismissButton = {
                AppTextButton(onClick = { showBpxRegistrySourceDialog = false }) {
                    AppText("关闭")
                }
            },
        )
    }

    bpxSettingsTarget?.let { target ->
        val drafts = remember(target.manifest.id, target.settingValues) {
            mutableStateMapOf<String, String>().apply {
                putAll(target.settingValues)
            }
        }
        AppAlertDialog(
            onDismissRequest = { bpxSettingsTarget = null },
            icon = {
                SettingsFunctionIcon(
                    rememberSettingsVector(R.drawable.ph_sliders_24, R.drawable.ms_tune_24),
                    title = "扩展参数设置"
                )
            },
            title = { AppText("配置《${target.manifest.name}》") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    target.manifest.settings.forEach { field ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            AppText(
                                text = field.title,
                                style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                                color = AppContentColors.primaryText(),
                            )
                            field.description?.takeIf { it.isNotBlank() }?.let { desc ->
                                AppText(
                                    text = desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppContentColors.secondaryText(),
                                )
                            }
                            AppTextField(
                                value = drafts[field.key].orEmpty(),
                                onValueChange = { drafts[field.key] = it },
                                singleLine = true,
                                placeholder = field.placeholder ?: field.title,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                AppTextButton(
                    onClick = {
                        val targetId = target.manifest.id
                        val nextValues = drafts.toMap()
                        scope.launch {
                            com.android.purebilibili.core.plugin.bpx.BpxInstaller
                                .updateSettings(context, targetId, nextValues)
                            bpxSettingsTarget = null
                            showToast("配置已保存")
                        }
                    }
                ) {
                    AppText("保存")
                }
            },
            dismissButton = {
                AppTextButton(onClick = { bpxSettingsTarget = null }) {
                    AppText("取消")
                }
            },
        )
    }

    //  测试结果对话框
    testingPluginId?.let { pluginId ->
        testResult?.let { (original, filtered, blockedVideos) ->
            val pluginName = jsonPlugins.find { it.plugin.id == pluginId }?.plugin?.name ?: "未知插件"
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
            text = "图片预览：未找到可展示资源",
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
                    AsyncImage(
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
                AppText(if (isActive) "预览与部件设置" else "预览与启用")
            }
            AppTextButton(onClick = onDelete, enabled = previewModel.canDelete) {
                AppIcon(rememberSettingsVector(R.drawable.ph_trash_24, R.drawable.ms_delete_24), null,
                    tint = if (previewModel.canDelete) AppContentColors.error() else AppContentColors.secondaryText(),
                    modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                AppText("删除")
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
                    if (plugin.unavailable) AppText("暂不可用", style = MaterialTheme.typography.labelSmall, color = AppContentColors.secondaryText())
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
                contentDescription = "打开插件详情",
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
                MissingPluginCenterItem("插件详情", "插件已不可用", onBack)
            }
        }
        is BiliPaiNavKey.JsonPluginEditor -> {
            val plugins by com.android.purebilibili.core.plugin.json.JsonPluginManager.plugins.collectAsStateWithLifecycle()
            val plugin = plugins.firstOrNull { it.plugin.id == key.pluginId }?.plugin
            if (key.pluginId == null || plugin != null) {
                JsonRuleSourceEditorScreen(plugin = plugin, onBack = onBack)
            } else {
                MissingPluginCenterItem("编辑 JSON 规则", "找不到该规则", onBack)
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
        backContentDescription = "返回插件中心",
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
                    text = "${installed.manifest.id} · v${installed.manifest.version} · ${if (installed.enabled) "已启用" else "未启用"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText()
                )
                AppText(
                    text = installed.manifest.description.ifBlank { installed.sourceUrl ?: "本地 JS 插件" },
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
                flatGroup = true,
            ) { contentModifier, open ->
                AppTextButton(onClick = open, enabled = installed.enabled, modifier = contentModifier) {
                    AppText("打开内容")
                }
            }
            AppTextButton(
                onClick = onTest,
                enabled = installed.enabled
            ) {
                AppText("测试")
            }
            AppTextButton(
                onClick = onDelete,
                colors = ButtonDefaults.textButtonColors(contentColor = AppContentColors.error())
            ) {
                AppText("删除")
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

    fun runTest() {
        val module = selectedModule ?: return
        isRunning = true
        resultText = null
        scope.launch {
            val startedAt = System.currentTimeMillis()
            val result = runtime.loadModuleItems(
                installed = installed,
                module = module,
                paramsJson = buildJsTestParamsJson(module)
            )
            val elapsedMillis = System.currentTimeMillis() - startedAt
            isRunning = false
            result.fold(
                onSuccess = { items ->
                    resultText = buildString {
                        appendLine("成功：${items.size} 条，耗时 ${elapsedMillis} ms")
                        items.take(5).forEachIndexed { index, item ->
                            appendLine("${index + 1}. ${item.title}${if (item.isPlayable) " [可播]" else ""}")
                        }
                        if (items.size > 5) appendLine("… 共 ${items.size} 条")
                    }
                },
                onFailure = { error ->
                    resultText = "失败（${elapsedMillis} ms）：${error.message ?: "未知错误"}"
                }
            )
        }
    }

    AppAlertDialog(
        onDismissRequest = { if (!isRunning) onDismiss() },
        icon = { SettingsFunctionIcon(rememberSettingsVector(R.drawable.ph_terminal_window_24, R.drawable.ms_terminal_24), title = "测试：${installed.manifest.title}") },
        title = { AppText("测试：${installed.manifest.title}") },
        text = {
            Column {
                AppText(
                    text = "检查插件能否正常加载内容及所需时间。浏览内容请选“打开内容”。",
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
                        AppText("正在运行…")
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
            AppTextButton(
                onClick = { runTest() },
                enabled = !isRunning && selectedModule != null
            ) {
                AppText("运行")
            }
        },
        dismissButton = {
            AppTextButton(onClick = onDismiss, enabled = !isRunning) {
                AppText("关闭")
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
                        "${model.label} · 需授权"
                    } else {
                        model.label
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
            text = if (showAuthorizationLabels) "权限与用途" else "功能",
            style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
            color = AppContentColors.accent()
        )
        models.forEach { model ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                AppText(
                    text = if (showAuthorizationLabels && model.requiresExplicitApproval) {
                        "${model.label} · 安装前确认"
                    } else {
                        model.label
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = AppContentColors.primaryText()
                )
                AppText(
                    text = model.description,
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
                        title = "插件统计通知",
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
                        text = "插件统计通知",
                        style = MaterialTheme.typography.bodyLarge,
                        color = AppContentColors.primaryText()
                    )
                    AppText(
                        text = "每天汇总 JSON 规则插件过滤数量",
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
                AppText("发送测试通知", style = MaterialTheme.typography.labelMedium)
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
                        AsyncImage(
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
                AppText(if (plugin.type == "feed") "视频过滤" else "弹幕规则", style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText())
                AppText("${plugin.rules.size} 条规则", style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText())
                if (plugin.author.isNotBlank() && plugin.author != "Unknown") {
                    AppText("作者：${plugin.author}", style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppText(
                    "已过滤 $filterCount 项",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (filterCount > 0) AppContentColors.success() else AppContentColors.secondaryText(),
                )
                AppText(if (isExpanded) "收起" else "管理规则", style = MaterialTheme.typography.labelMedium,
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
                        AppText("测试规则", style = MaterialTheme.typography.labelMedium)
                    }

                    // 重置统计按钮
                    AppTextButton(
                        onClick = onResetStats,
                    ) {
                        AppIcon(rememberSettingsVector(R.drawable.ph_arrows_clockwise_24, R.drawable.ms_refresh_24), null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        AppText("重置统计", style = MaterialTheme.typography.labelMedium)
                    }

                    SettingsNavigationContainerOrigin(
                        target = BiliPaiNavKey.JsonPluginEditor(plugin.id),
                        onClick = onEdit,
                        flatGroup = true,
                    ) { contentModifier, open ->
                        AppTextButton(
                            onClick = open,
                            modifier = contentModifier,
                        ) {
                            AppIcon(rememberSettingsVector(R.drawable.ph_note_pencil_24, R.drawable.ms_edit_note_24), null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            AppText("编辑", style = MaterialTheme.typography.labelMedium)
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
                        AppText("删除", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }

    // 删除确认对话框
    if (showDeleteDialog) {
        AppAlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { AppText("删除插件") },
            text = { AppText("确定要删除插件 \"${plugin.name}\" 吗？") },
            confirmButton = {
                AppTextButton(onClick = {
                    onDelete()
                    showDeleteDialog = false
                }) {
                    AppText("删除", color = AppContentColors.error())
                }
            },
            dismissButton = {
                AppTextButton(onClick = { showDeleteDialog = false }) {
                    AppText("取消")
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
                title = "规则测试结果",
                contentDescription = null,
                tint = dialogIconTint
            )
        },
        title = { AppText("规则测试结果") },
        text = {
            Column {
                AppText(
                    text = "插件：$pluginName",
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
                                text = "测试视频",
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
                                text = "被过滤",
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
                                text = "保留",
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
                        text = "被过滤的视频示例：",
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
                                        text = "时长：${formatDuration(video.duration)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppContentColors.secondaryText()
                                    )
                                }
                            }
                        }
                        if (filteredVideos.size > 3) {
                            AppText(
                                text = "……还有 ${filteredVideos.size - 3} 个视频",
                                style = MaterialTheme.typography.labelSmall,
                                color = AppContentColors.secondaryText(),
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                } else if (blockedCount == 0) {
                    Spacer(modifier = Modifier.height(12.dp))
                    AppText(
                        text = " 当前测试样本中没有符合过滤条件的视频",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.success()
                    )
                }
            }
        },
        confirmButton = {
            AppTextButton(onClick = onDismiss) {
                AppText("确定")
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
private fun LockedFeatureBadge(text: String) {
    AppSurface(
        shape = AppShapes.container(ContainerLevel.Tag),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AppIcon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = AppContentColors.secondaryText(),
                modifier = Modifier.size(12.dp),
            )
            AppText(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.secondaryText(),
            )
        }
    }
}
