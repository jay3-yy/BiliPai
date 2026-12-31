package com.android.purebilibili.feature.settings.screen

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.app.rememberStatusBarLazyListState
import com.android.purebilibili.core.plugin.skin.InstalledUiSkinPackage
import com.android.purebilibili.core.plugin.skin.SUPPORTED_UI_SKIN_SURFACES
import com.android.purebilibili.core.plugin.skin.UiSkinImportMode
import com.android.purebilibili.core.plugin.skin.UiSkinImportPackageResolver
import com.android.purebilibili.core.plugin.skin.UiSkinInstallStore
import com.android.purebilibili.core.plugin.skin.UiSkinPackagePreview
import com.android.purebilibili.core.plugin.skin.UiSkinSelection
import com.android.purebilibili.core.plugin.skin.UiSkinSettingRestrictions
import com.android.purebilibili.core.plugin.skin.UiSkinSettingsStore
import com.android.purebilibili.core.plugin.skin.UiSkinState
import com.android.purebilibili.core.plugin.skin.UiSkinSurface
import com.android.purebilibili.core.plugin.skin.UiSkinTonePolicy
import com.android.purebilibili.core.plugin.skin.isSupportedSurface
import com.android.purebilibili.core.plugin.skin.rememberUiSkinState
import com.android.purebilibili.core.plugin.skin.resolveUiSkinSettingRestrictions
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.appSectionLabelTextStyle
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppPreferenceGroup
import com.android.purebilibili.core.ui.components.AppPreferenceSectionTitle
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppSwitch
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.isAppInDarkTheme
import com.android.purebilibili.feature.settings.SettingsFunctionIcon
import com.android.purebilibili.feature.settings.SettingsIconRole
import com.android.purebilibili.feature.settings.SettingsNavigationContainerOrigin
import com.android.purebilibili.feature.settings.SettingsPageScrollHost
import com.android.purebilibili.feature.settings.UiSkinCompositionPreview
import com.android.purebilibili.feature.settings.UiSkinCompositionPreviewData
import com.android.purebilibili.feature.settings.displayLabel
import com.android.purebilibili.feature.settings.downloadUiSkinRemotePackage
import com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon
import com.android.purebilibili.feature.settings.rememberSettingsVector
import com.android.purebilibili.feature.settings.resolveUiSkinImportErrorMessage
import com.android.purebilibili.feature.settings.ui.LocalSettingsTopContentPadding
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import com.android.purebilibili.navigation3.BiliPaiNavKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ThemeSkinScreen(
    onBack: () -> Unit,
    onOpenSkinCatalog: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uiSkinStore = remember(context) { UiSkinInstallStore.createDefault(context) }
    val uiSkinState by rememberUiSkinState(context)
    val restrictions = remember(uiSkinState) { resolveUiSkinSettingRestrictions(uiSkinState) }
    var installedSkins by remember(context) { mutableStateOf(uiSkinStore.listInstalledPackages()) }
    var importPreview by remember { mutableStateOf<UiSkinPackagePreview?>(null) }
    var importPackageBytes by remember { mutableStateOf<ByteArray?>(null) }
    var importPreviewAssets by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var importMode by remember { mutableStateOf(UiSkinImportMode.FULL_SKIN) }
    var importError by remember { mutableStateOf<String?>(null) }
    var isImporting by remember { mutableStateOf(false) }
    var managingSkin by remember { mutableStateOf<InstalledUiSkinPackage?>(null) }
    var pendingDeleteSkin by remember { mutableStateOf<InstalledUiSkinPackage?>(null) }

    fun clearImportDraft() {
        importPreview = null
        importPackageBytes = null
        importPreviewAssets = emptyMap()
        importMode = UiSkinImportMode.FULL_SKIN
    }

    fun prepareResolvedPackage(packageBytes: ByteArray) {
        scope.launch {
            isImporting = true
            importError = null
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val preview = uiSkinStore.previewPackage(packageBytes).getOrThrow()
                    val previewAssets = uiSkinStore.extractPreviewAssetFiles(preview, packageBytes).getOrThrow()
                    Triple(packageBytes, preview, previewAssets)
                }
            }
            isImporting = false
            result.onSuccess { (bytes, preview, assets) ->
                importPackageBytes = bytes
                importPreview = preview
                importPreviewAssets = assets
                importMode = UiSkinImportMode.FULL_SKIN
            }.onFailure { error ->
                importError = resolveUiSkinImportErrorMessage(error.message, context)
            }
        }
    }

    fun importFromUri(uri: Uri) {
        scope.launch {
            isImporting = true
            importError = null
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalArgumentException("无法读取所选皮肤文件")
                    val resolved = UiSkinImportPackageResolver.resolve(
                        inputBytes = rawBytes,
                        remotePackageFetcher = ::downloadUiSkinRemotePackage,
                    ).getOrThrow()
                    val preview = uiSkinStore.previewPackage(resolved.packageBytes).getOrThrow()
                    val previewAssets = uiSkinStore.extractPreviewAssetFiles(preview, resolved.packageBytes).getOrThrow()
                    Triple(resolved.packageBytes, preview, previewAssets)
                }
            }
            isImporting = false
            result.onSuccess { (bytes, preview, assets) ->
                importPackageBytes = bytes
                importPreview = preview
                importPreviewAssets = assets
                importMode = UiSkinImportMode.FULL_SKIN
            }.onFailure { error ->
                importError = resolveUiSkinImportErrorMessage(error.message, context)
            }
        }
    }

    val pendingExternalUri by com.android.purebilibili.core.plugin.skin.UiSkinImportInbox.pendingImportUri
        .collectAsStateWithLifecycle()
    LaunchedEffect(pendingExternalUri) {
        val uri = pendingExternalUri ?: return@LaunchedEffect
        com.android.purebilibili.core.plugin.skin.UiSkinImportInbox.consume(uri)
        importFromUri(uri)
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri != null) importFromUri(uri)
    }

    fun syncAccountVipSkin() {
        scope.launch {
            isImporting = true
            importError = null
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val resolved = com.android.purebilibili.core.plugin.skin.BilibiliAccountSkinSync
                        .fetchEquippedAccountSkin(remotePackageFetcher = ::downloadUiSkinRemotePackage)
                        .getOrThrow()
                    val preview = uiSkinStore.previewPackage(resolved.packageBytes).getOrThrow()
                    val previewAssets = uiSkinStore.extractPreviewAssetFiles(preview, resolved.packageBytes).getOrThrow()
                    Triple(resolved.packageBytes, preview, previewAssets)
                }
            }
            isImporting = false
            result.onSuccess { (bytes, preview, assets) ->
                importPackageBytes = bytes
                importPreview = preview
                importPreviewAssets = assets
                importMode = UiSkinImportMode.FULL_SKIN
            }.onFailure { error ->
                importError = resolveUiSkinImportErrorMessage(error.message, context)
            }
        }
    }

    fun importFromClipboard() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clipText = clipboard?.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(context)
            ?.toString()
            .orEmpty()
        if (clipText.isBlank()) {
            importError = "剪贴板为空，请先复制皮肤 JSON 内容"
            return
        }
        scope.launch {
            isImporting = true
            importError = null
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val resolved = UiSkinImportPackageResolver.resolveFromJsonText(
                        rawJsonText = clipText,
                        remotePackageFetcher = ::downloadUiSkinRemotePackage,
                    ).getOrThrow()
                    val preview = uiSkinStore.previewPackage(resolved.packageBytes).getOrThrow()
                    val previewAssets = uiSkinStore.extractPreviewAssetFiles(preview, resolved.packageBytes).getOrThrow()
                    Triple(resolved.packageBytes, preview, previewAssets)
                }
            }
            isImporting = false
            result.onSuccess { (bytes, preview, assets) ->
                importPackageBytes = bytes
                importPreview = preview
                importPreviewAssets = assets
                importMode = UiSkinImportMode.FULL_SKIN
            }.onFailure { error ->
                importError = resolveUiSkinImportErrorMessage(error.message, context)
            }
        }
    }

    val listState = rememberStatusBarLazyListState()
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    SettingsPageScaffold(
        title = "主题皮肤",
        onBack = onBack,
        backContentDescription = stringResource(R.string.common_back),
        bottomContentPadding = navBottomPadding,
        scrollHost = SettingsPageScrollHost.External,
    ) {
        val topPadding = LocalSettingsTopContentPadding.current
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = topPadding + 8.dp,
                bottom = navBottomPadding + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "active-status") {
                ActiveSkinStatusCard(
                    uiSkinState = uiSkinState,
                    restrictions = restrictions,
                    onResetToDefault = {
                        UiSkinSettingsStore.setSelection(
                            context = context,
                            selection = UiSkinSelection(enabled = false),
                        )
                        AppStatusPillBus.showOrToast(context, "已恢复默认外观")
                    },
                )
            }

            item(key = "acquire-section-title") {
                AppPreferenceSectionTitle("获取与导入")
            }
            item(key = "acquire-actions") {
                AppPreferenceGroup(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SettingsNavigationContainerOrigin(
                        target = BiliPaiNavKey.PluginSkinCatalog,
                        onClick = onOpenSkinCatalog,
                        last = false,
                    ) { contentModifier, open ->
                        AppPreference(
                            icon = rememberSettingsVector(R.drawable.ph_cloud_24, R.drawable.ms_cloud_fill_24),
                            title = "在线皮肤库",
                            subtitle = "浏览社区整理皮肤，预览后一键下载并启用",
                            onClick = open,
                            contentModifier = contentModifier,
                        )
                    }
                    AppPreferenceDivider()
                    val isAccountLoggedIn = com.android.purebilibili.core.plugin.skin.BilibiliAccountSkinSync.isAccountLoggedIn()
                    val isAccountVip = com.android.purebilibili.core.plugin.skin.BilibiliAccountSkinSync.isAccountVip()
                    AppPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.THEME_COLOR_PICKER),
                        title = "同步 B 站账号 / 大会员皮肤",
                        subtitle = when {
                            isImporting -> "正在同步账号已装备装扮…"
                            !isAccountLoggedIn -> "登录后可同步当前账号已装备的大会员或官方装扮"
                            isAccountVip -> "已识别大会员账号，一键拉取当前装备的专属装扮"
                            else -> "拉取当前 B 站账号已装备的主题装扮到本地使用"
                        },
                        onClick = if (isImporting) null else (::syncAccountVipSkin),
                    )
                    AppPreferenceDivider()
                    AppPreference(
                        icon = rememberSettingsVector(R.drawable.ph_paint_brush_24, R.drawable.ms_brush_fill_24),
                        title = "导入本地皮肤包",
                        subtitle = if (isImporting) "正在解析皮肤资源…" else "支持 .bpskin、装扮 ZIP 压缩包与 JSON 文件",
                        onClick = if (isImporting) null else ({ filePicker.launch("*/*") }),
                    )
                    AppPreferenceDivider()
                    AppPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.APPEARANCE),
                        title = "从剪贴板导入 JSON",
                        subtitle = "复制主题 JSON 全文后点此导入",
                        onClick = if (isImporting) null else (::importFromClipboard),
                    )
                }
            }

            if (importError != null) {
                item(key = "import-error") {
                    AppText(
                        text = importError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.error(),
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                }
            }

            item(key = "installed-section-title") {
                AppPreferenceSectionTitle("已安装皮肤")
            }
            if (installedSkins.isEmpty()) {
                item(key = "installed-empty") {
                    AppSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(AppShapes.container(ContainerLevel.Card)),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            AppText(
                                text = "还没有已安装的皮肤",
                                style = MaterialTheme.typography.titleSmall,
                                color = AppContentColors.primaryText(),
                            )
                            AppText(
                                text = "可以从上方在线皮肤库下载，或导入本地皮肤包与剪贴板 JSON。",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                    }
                }
            } else {
                item(key = "installed-list") {
                    AppSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(AppShapes.container(ContainerLevel.Card)),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                    ) {
                        Column {
                            installedSkins.forEachIndexed { index, skin ->
                                val isActive = uiSkinState.enabled &&
                                    uiSkinState.activeSkin?.installId == skin.installId
                                InstalledThemeSkinRow(
                                    skin = skin,
                                    isActive = isActive,
                                    onToggle = { enabled ->
                                        UiSkinSettingsStore.setSelection(
                                            context = context,
                                            selection = UiSkinSelection(
                                                enabled = enabled,
                                                selectedSkinId = if (enabled) skin.skinId else null,
                                                selectedInstallId = if (enabled) skin.installId else null,
                                            ),
                                        )
                                        if (enabled && UiSkinSurface.PROFILE in skin.manifest.surfaces) {
                                            scope.launch { SettingsManager.setProfileBgUseSkin(context, true) }
                                        }
                                    },
                                    onManage = { managingSkin = skin },
                                    onDelete = { pendingDeleteSkin = skin },
                                )
                                if (index < installedSkins.lastIndex) {
                                    AppPreferenceDivider()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    importPreview?.let { preview ->
        ThemeSkinImportPreviewDialog(
            preview = preview,
            previewAssetFiles = importPreviewAssets,
            importMode = importMode,
            onImportModeChange = { importMode = it },
            onDismiss = { if (!isImporting) clearImportDraft() },
            onConfirm = {
                val bytes = importPackageBytes ?: return@ThemeSkinImportPreviewDialog
                val result = runCatching {
                    val packageToInstall = when (importMode) {
                        UiSkinImportMode.FULL_SKIN -> bytes
                        UiSkinImportMode.PERSONAL_BACKGROUND_ONLY ->
                            UiSkinImportPackageResolver.restrictToPersonalBackground(bytes).getOrThrow()
                    }
                    val verifiedPreview = uiSkinStore.previewPackage(packageToInstall).getOrThrow()
                    uiSkinStore.installPreview(verifiedPreview, packageToInstall).getOrThrow()
                }
                result.onSuccess { installed ->
                    installedSkins = uiSkinStore.listInstalledPackages()
                    UiSkinSettingsStore.setSelection(
                        context = context,
                        selection = UiSkinSelection(
                            enabled = true,
                            selectedSkinId = installed.skinId,
                            selectedInstallId = installed.installId,
                        ),
                    )
                    if (UiSkinSurface.PROFILE in installed.manifest.surfaces) {
                        scope.launch { SettingsManager.setProfileBgUseSkin(context, true) }
                    }
                    clearImportDraft()
                    AppStatusPillBus.showOrToast(context, "皮肤已保存并启用")
                }.onFailure { error ->
                    importError = resolveUiSkinImportErrorMessage(error.message, context)
                    clearImportDraft()
                }
            },
        )
    }

    managingSkin?.let { installed ->
        val isActive = uiSkinState.enabled && uiSkinState.activeSkin?.installId == installed.installId
        ThemeSkinManageDialog(
            installed = installed,
            isActive = isActive,
            uiSkinState = uiSkinState,
            onTonePolicyChange = { UiSkinSettingsStore.setTonePolicy(context, it) },
            onSurfaceToggle = { surface, enabled ->
                UiSkinSettingsStore.setSurfaceEnabled(context, surface, enabled)
                if (!enabled && surface == UiSkinSurface.PROFILE) {
                    scope.launch { SettingsManager.setProfileBgUseSkin(context, false) }
                }
            },
            onToggleActive = { enable ->
                UiSkinSettingsStore.setSelection(
                    context = context,
                    selection = UiSkinSelection(
                        enabled = enable,
                        selectedSkinId = if (enable) installed.skinId else null,
                        selectedInstallId = if (enable) installed.installId else null,
                    ),
                )
                if (enable && UiSkinSurface.PROFILE in installed.manifest.surfaces) {
                    scope.launch { SettingsManager.setProfileBgUseSkin(context, true) }
                }
            },
            onDismiss = { managingSkin = null },
        )
    }

    pendingDeleteSkin?.let { target ->
        AppAlertDialog(
            onDismissRequest = { pendingDeleteSkin = null },
            title = { AppText("删除皮肤") },
            text = { AppText("确认删除「${target.displayName}」？若该皮肤正在使用，删除后将自动恢复默认外观。") },
            confirmButton = {
                AppDialogAction(
                    tone = com.android.purebilibili.core.ui.AppDialogActionTone.DESTRUCTIVE,
                    onClick = {
                        val wasActive = uiSkinState.enabled && uiSkinState.activeSkin?.installId == target.installId
                        uiSkinStore.deleteInstalledPackage(target.installId)
                        if (wasActive) {
                            UiSkinSettingsStore.setSelection(context, UiSkinSelection(enabled = false))
                        }
                        installedSkins = uiSkinStore.listInstalledPackages()
                        pendingDeleteSkin = null
                        AppStatusPillBus.showOrToast(context, "已删除皮肤")
                    },
                ) {
                    AppText("删除")
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { pendingDeleteSkin = null }) {
                    AppText(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveSkinStatusCard(
    uiSkinState: UiSkinState,
    restrictions: UiSkinSettingRestrictions,
    onResetToDefault: () -> Unit,
) {
    val activeSkin = uiSkinState.activeSkin?.takeIf { uiSkinState.enabled }
    AppSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(AppShapes.container(ContainerLevel.Card)),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = activeSkin?.displayName ?: "当前使用默认外观",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AppContentColors.primaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    AppText(
                        text = if (activeSkin != null) {
                            val count = activeSkin.manifest.surfaces.count { it.isSupportedSurface() }
                            "已启用 · 适配 $count 个界面区域"
                        } else {
                            "仅适配首页顶栏、手机贴底底栏、个人页头图、加载与点赞动效及播放器进度条"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                if (activeSkin != null) {
                    AppTextButton(onClick = onResetToDefault) {
                        AppText("恢复默认")
                    }
                }
            }
            if (activeSkin != null && restrictions.hasAnyRestriction) {
                val restrictionSummary = buildList {
                    if (restrictions.restrictAccentColor) add("全局强调色")
                    if (restrictions.restrictBottomBarFloating) add("贴底底栏")
                    if (restrictions.restrictBottomBarGlassAndBlur) add("底栏玻璃与模糊")
                    if (restrictions.restrictTopBarGlassAndBlur) add("顶栏玻璃与模糊")
                }.joinToString("、")
                AppText(
                    text = "外观限制：当前已临时接管 $restrictionSummary，停用皮肤后自动恢复你的原设置。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (activeSkin != null) {
                val activeSurfaces = activeSkin.manifest.surfaces.filter { it.isSupportedSurface() }
                if (activeSurfaces.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        activeSurfaces.forEach { surface ->
                            AppSurface(
                                shape = AppShapes.container(ContainerLevel.Chip),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                AppText(
                                    text = surface.displayLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InstalledThemeSkinRow(
    skin: InstalledUiSkinPackage,
    isActive: Boolean,
    onToggle: (Boolean) -> Unit,
    onManage: () -> Unit,
    onDelete: () -> Unit,
) {
    val supportedCount = remember(skin) {
        skin.manifest.surfaces.count { it.isSupportedSurface() }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = skin.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = AppContentColors.primaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                AppText(
                    text = "v${skin.manifest.version} · 支持 $supportedCount 个适配区域",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }
            AppSwitch(
                checked = isActive,
                onCheckedChange = onToggle,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppTextButton(onClick = onManage) {
                AppText(if (isActive) "预览与调整" else "预览")
            }
            AppTextButton(onClick = onDelete) {
                AppText("删除", color = AppContentColors.error())
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemeSkinImportPreviewDialog(
    preview: UiSkinPackagePreview,
    previewAssetFiles: Map<String, String>,
    importMode: UiSkinImportMode,
    onImportModeChange: (UiSkinImportMode) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val supportedSurfaces = remember(preview) {
        preview.manifest.surfaces.filter { it.isSupportedSurface() }
    }
    val hasProfileBg = remember(preview) {
        val a = preview.manifest.assets
        a.homeProfileBackground != null ||
            a.homeProfileSquaredBackground != null ||
            a.homeProfileVideoBackground != null ||
            a.spaceBackgrounds.isNotEmpty()
    }
    val maxHeight = LocalConfiguration.current.screenHeightDp.dp * 0.58f
    AppAlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            SettingsFunctionIcon(
                rememberSettingsVector(R.drawable.ph_paint_brush_24, R.drawable.ms_brush_fill_24),
                title = "导入皮肤预览",
            )
        },
        title = { AppText(preview.manifest.displayName) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                UiSkinCompositionPreview(
                    data = UiSkinCompositionPreviewData(
                        displayName = preview.manifest.displayName,
                        manifest = preview.manifest,
                        assetFiles = previewAssetFiles,
                        darkMode = isAppInDarkTheme(),
                    ),
                )
                if (supportedSurfaces.isNotEmpty()) {
                    AppText(
                        text = "可生效区域",
                        style = appSectionLabelTextStyle(),
                        color = AppContentColors.primaryText(),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        supportedSurfaces.forEach { surface ->
                            AppSurface(
                                shape = AppShapes.container(ContainerLevel.Chip),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                AppText(
                                    text = surface.displayLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
                if (hasProfileBg) {
                    AppText(
                        text = "导入方式",
                        style = appSectionLabelTextStyle(),
                        color = AppContentColors.primaryText(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppTextButton(onClick = { onImportModeChange(UiSkinImportMode.FULL_SKIN) }) {
                            AppText(if (importMode == UiSkinImportMode.FULL_SKIN) "✓ 完整皮肤" else "完整皮肤")
                        }
                        AppTextButton(onClick = { onImportModeChange(UiSkinImportMode.PERSONAL_BACKGROUND_ONLY) }) {
                            AppText(if (importMode == UiSkinImportMode.PERSONAL_BACKGROUND_ONLY) "✓ 仅个人背景" else "仅个人背景")
                        }
                    }
                }
                if (
                    UiSkinSurface.HOME_BOTTOM_BAR in supportedSurfaces ||
                    UiSkinSurface.HOME_TOP_CHROME in supportedSurfaces
                ) {
                    AppText(
                        text = "启用后将临时接管冲突的悬浮底栏、顶底栏模糊与液态玻璃效果，停用皮肤后自动恢复原设置。",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
            }
        },
        confirmButton = {
            AppDialogAction(onClick = onConfirm) {
                AppText(stringResource(R.string.plug_save_and_enable))
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(R.string.common_cancel))
            }
        },
    )
}

@Composable
private fun ThemeSkinManageDialog(
    installed: InstalledUiSkinPackage,
    isActive: Boolean,
    uiSkinState: UiSkinState,
    onTonePolicyChange: (UiSkinTonePolicy) -> Unit,
    onSurfaceToggle: (UiSkinSurface, Boolean) -> Unit,
    onToggleActive: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val sizeBytes = remember(installed.packagePath) {
        runCatching { java.io.File(installed.packagePath).length() }.getOrDefault(0L)
    }
    val sizeLabel = remember(sizeBytes, installed.assetFiles) {
        when {
            installed.assetFiles.isEmpty() -> "纯配色"
            sizeBytes >= 1024 * 1024 -> String.format("%.1f MB", sizeBytes / (1024f * 1024f))
            sizeBytes > 0 -> "${(sizeBytes / 1024).coerceAtLeast(1)} KB"
            else -> "本地包"
        }
    }
    com.android.purebilibili.feature.settings.SkinDetailPreviewOverlay(
        meta = com.android.purebilibili.feature.settings.SkinDetailPreviewMeta(
            title = installed.displayName,
            author = installed.manifest.author?.takeIf { it.isNotBlank() } ?: "本地皮肤",
            version = "v${installed.manifest.version}",
            sizeLabel = sizeLabel,
            modeLabel = when (installed.manifest.colors.colorMode?.lowercase()) {
                "dark" -> "深色系"
                "light" -> "浅色系"
                else -> "日夜适配"
            },
            description = installed.manifest.licenseNote,
        ),
        previewData = UiSkinCompositionPreviewData(
            displayName = installed.displayName,
            manifest = installed.manifest,
            assetFiles = installed.assetFiles,
            darkMode = isAppInDarkTheme(),
        ),
        actionLabel = if (isActive) "停用皮肤" else "启用皮肤",
        isActive = isActive,
        onActionClick = {
            onToggleActive(!isActive)
            onDismiss()
        },
        onDismiss = onDismiss,
        activeTonePolicy = if (isActive) uiSkinState.tonePolicy else null,
        onTonePolicyChange = if (isActive) onTonePolicyChange else null,
        disabledSurfaces = uiSkinState.disabledSurfaces,
        onSurfaceToggle = if (isActive) onSurfaceToggle else null,
    )
}
