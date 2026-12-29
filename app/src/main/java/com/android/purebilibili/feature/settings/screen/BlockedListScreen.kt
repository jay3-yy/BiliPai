package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.app.rememberStatusBarLazyListState

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.animation.jiggleOnDissolve
import com.android.purebilibili.core.ui.components.AppText

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.data.repository.BilibiliBlockedListSyncRepository
import com.android.purebilibili.data.repository.BlockedUpRepository
import com.android.purebilibili.data.repository.buildBlockedUpShareText
import com.android.purebilibili.data.repository.parseBlockedUpShareText
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import com.android.purebilibili.feature.settings.ui.settingsScrollContentPadding
import com.android.purebilibili.feature.message.BilibiliBlacklistContent
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppTextField
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppPreferenceSectionTitle
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppTabRowRole
import com.android.purebilibili.core.ui.components.AppThemeAdaptiveTabRow
import com.android.purebilibili.core.ui.components.UserLevelBadge
import com.android.purebilibili.core.util.ShareUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.AppDialogAction

private val blockedListPersistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

private enum class BlockedListTab { LOCAL, BILIBILI }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlockedListScreen(
    onBack: () -> Unit,
    onOpenProfile: (Long) -> Unit,
) {
    val context = LocalContext.current
    val repository = remember { BlockedUpRepository(context) }
    val fileService = remember { BlockedListFileService(context.applicationContext) }
    val syncRepository = remember { BilibiliBlockedListSyncRepository(repository) }
    val blockedUps by repository.getAllBlockedUps().collectAsStateWithLifecycle(initialValue = emptyList())
    val latestBlockedUps by rememberUpdatedState(blockedUps)
    val scope = rememberCoroutineScope()
    var selectedTab by rememberSaveable { mutableStateOf(BlockedListTab.LOCAL) }
    val tabState = rememberSaveableStateHolder()
    var importingBilibiliBlacklist by remember { mutableStateOf(false) }
    var refreshingProfiles by remember { mutableStateOf(false) }
    var blockedListMessage by remember { mutableStateOf<String?>(null) }
    // 本地条目的解除屏蔽动画随标签切换保留。
    var dissolvingBlockedMids by remember { mutableStateOf(setOf<Long>()) }
    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                blockedListMessage = context.getString(R.string.w8s_bl_exporting)
                blockedListMessage = fileService.exportJsonToUri(uri, latestBlockedUps).fold(
                    onSuccess = { context.getString(R.string.w8s_bl_exported_count, latestBlockedUps.size) },
                    onFailure = { it.message ?: context.getString(R.string.w8s_bl_export_failed) }
                )
            }
        }
    }
    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                blockedListMessage = context.getString(R.string.w8s_bl_importing)
                val text = fileService.readImportText(uri).getOrElse {
                    blockedListMessage = it.message ?: context.getString(R.string.w8s_bl_read_failed)
                    return@launch
                }
                val items = parseBlockedUpShareText(text)
                blockedListMessage = repository.importBlockedUps(items).message
            }
        }
    }

    val screenTitle = stringResource(R.string.w8s_bl_title)
    val backLabel = stringResource(R.string.w8s_action_back)
    val bottomContentPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    SettingsPageScaffold(
        title = screenTitle,
        onBack = onBack,
        backContentDescription = backLabel,
        bottomContentPadding = bottomContentPadding,
        scrollHost = SettingsPageScrollHost.External,
        header = {
            AppThemeAdaptiveTabRow(
                role = AppTabRowRole.SECONDARY,
                options = listOf(
                    AppSegmentOption(BlockedListTab.LOCAL, stringResource(R.string.release648_blacklist_local)),
                    AppSegmentOption(BlockedListTab.BILIBILI, stringResource(R.string.release648_blacklist_online)),
                ),
                selectedValue = selectedTab,
                onSelectionChange = { selectedTab = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
        },
    ) {
        tabState.SaveableStateProvider(selectedTab.name) {
            if (selectedTab == BlockedListTab.BILIBILI) {
                BilibiliBlacklistContent(
                    onOpenProfile = onOpenProfile,
                    contentPadding = settingsScrollContentPadding(extraBottom = bottomContentPadding),
                )
            } else {
                BlockedListContent(
                    blockedUps = blockedUps,
                    importingBilibiliBlacklist = importingBilibiliBlacklist,
                    refreshingProfiles = refreshingProfiles,
                    blockedListMessage = blockedListMessage,
                    onImportBilibiliBlacklist = {
                        if (!importingBilibiliBlacklist) {
                            scope.launch {
                                importingBilibiliBlacklist = true
                                blockedListMessage = context.getString(R.string.w8s_bl_syncing_msg)
                                val result = syncRepository.importFromBilibili()
                                blockedListMessage = result.fold(
                                    onSuccess = { it.message },
                                    onFailure = { it.message ?: context.getString(R.string.w8s_bl_sync_failed) }
                                )
                                importingBilibiliBlacklist = false
                            }
                        }
                    },
                    onRefreshProfiles = {
                        if (!refreshingProfiles) {
                            scope.launch {
                                refreshingProfiles = true
                                blockedListMessage = context.getString(R.string.w8s_bl_refreshing_profiles)
                                blockedListMessage = repository.refreshBlockedUpProfiles().message
                                refreshingProfiles = false
                            }
                        }
                    },
                    onShareBlockedList = {
                        ShareUtils.shareText(
                            context = context,
                            subject = context.getString(R.string.w8s_bl_share_subject),
                            text = buildBlockedUpShareText(blockedUps),
                            chooserTitle = context.getString(R.string.w8s_bl_share_chooser)
                        )
                    },
                    onExportBlockedListJson = {
                        exportJsonLauncher.launch(buildBlockedListJsonFileName())
                    },
                    onImportBlockedListJsonRequest = {
                        importJsonLauncher.launch(arrayOf("application/json", "text/plain", "text/*", "application/octet-stream"))
                    },
                    onImportBlockedList = { text ->
                        scope.launch {
                            val items = parseBlockedUpShareText(text)
                            blockedListMessage = repository.importBlockedUps(items).message
                        }
                    },
                    dissolvingBlockedMids = dissolvingBlockedMids,
                    onDissolveEnd = { mid ->
                        dissolvingBlockedMids = dissolvingBlockedMids - mid
                    },
                    onUnblock = { mid ->
                        dissolvingBlockedMids = dissolvingBlockedMids + mid
                    },
                    onUnblockConfirmed = { mid ->
                        val unblockedText = context.getString(R.string.release648_blacklist_local_unblocked)
                        // 已确认的解除屏蔽不随页面退出取消，避免动画期间返回导致操作丢失。
                        blockedListPersistenceScope.launch {
                            repository.unblockUp(mid)
                            withContext(Dispatchers.Main.immediate) {
                                blockedListMessage = unblockedText
                            }
                        }
                    },
                    bottomContentPadding = bottomContentPadding,
                )
            }
        }
    }
}

@Composable
fun BlockedListContent(
    blockedUps: List<com.android.purebilibili.core.database.entity.BlockedUp>,
    importingBilibiliBlacklist: Boolean = false,
    refreshingProfiles: Boolean = false,
    blockedListMessage: String? = null,
    onImportBilibiliBlacklist: (() -> Unit)? = null,
    onRefreshProfiles: (() -> Unit)? = null,
    onShareBlockedList: (() -> Unit)? = null,
    onExportBlockedListJson: (() -> Unit)? = null,
    onImportBlockedListJsonRequest: (() -> Unit)? = null,
    onImportBlockedList: ((String) -> Unit)? = null,
    onUnblock: (Long) -> Unit,
    onUnblockConfirmed: (Long) -> Unit = {},
    dissolvingBlockedMids: Set<Long> = emptySet(),
    onDissolveEnd: (Long) -> Unit = {},
    bottomContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    if (showImportDialog && onImportBlockedList != null) {
        AppAlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { AppText(stringResource(R.string.w8s_bl_import_dialog_title)) },
            text = {
                AppTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    label = stringResource(R.string.w8s_bl_import_hint),
                    singleLine = false,
                    minLines = 5
                )
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        onImportBlockedList(importText)
                        showImportDialog = false
                        importText = ""
                    },
                    enabled = importText.isNotBlank()
                ) {
                    AppText(stringResource(R.string.w8s_bl_import_btn))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { showImportDialog = false }) {
                    AppText(stringResource(R.string.w8s_action_cancel))
                }
            }
        )
    }

    if (blockedUps.isEmpty()) {
        Column(
            modifier = modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            AppText(
                text = stringResource(R.string.w8s_bl_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = AppContentColors.secondaryText()
            )
            if (onImportBilibiliBlacklist != null) {
                Spacer(modifier = Modifier.height(16.dp))
                BlockedListActions(
                    importing = importingBilibiliBlacklist,
                    refreshingProfiles = refreshingProfiles,
                    message = blockedListMessage,
                    onImportFromBilibili = onImportBilibiliBlacklist,
                    onRefreshProfiles = onRefreshProfiles,
                    onShareBlockedList = onShareBlockedList,
                    onExportBlockedListJson = onExportBlockedListJson,
                    onImportBlockedListJsonRequest = onImportBlockedListJsonRequest,
                    onImportBlockedListRequest = if (onImportBlockedList != null) {
                        { showImportDialog = true }
                    } else {
                        null
                    },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    } else {
        LazyColumn(
            state = rememberStatusBarLazyListState(),
            modifier = modifier.fillMaxSize(),
            contentPadding = settingsScrollContentPadding(
                extraHorizontal = 16.dp,
                extraVertical = 16.dp,
                extraBottom = bottomContentPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                if (onImportBilibiliBlacklist != null) {
                    BlockedListActions(
                        importing = importingBilibiliBlacklist,
                        refreshingProfiles = refreshingProfiles,
                        message = blockedListMessage,
                        onImportFromBilibili = onImportBilibiliBlacklist,
                        onRefreshProfiles = onRefreshProfiles,
                        onShareBlockedList = onShareBlockedList,
                        onExportBlockedListJson = onExportBlockedListJson,
                        onImportBlockedListJsonRequest = onImportBlockedListJsonRequest,
                        onImportBlockedListRequest = if (onImportBlockedList != null) {
                            { showImportDialog = true }
                        } else {
                            null
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                AppPreferenceSectionTitle(stringResource(R.string.w8s_bl_section_title))
                Spacer(modifier = Modifier.height(8.dp))
            }

            items(blockedUps, key = { it.mid }, contentType = { "blocked_creator" }) { up ->
                val isDissolving = up.mid in dissolvingBlockedMids
                com.android.purebilibili.core.ui.animation.MaybeDissolvableVideoCard(
                    isDissolving = isDissolving,
                    onDissolveComplete = {
                        onDissolveEnd(up.mid)
                        onUnblockConfirmed(up.mid)
                    },
                    cardId = "blocked_${up.mid}",
                    preset = com.android.purebilibili.core.ui.animation.DissolveAnimationPreset.TELEGRAM_FAST,
                    modifier = Modifier.jiggleOnDissolve(
                        cardId = "blocked_${up.mid}",
                        isCurrentCardDissolving = isDissolving,
                    ),
                ) {
                    BlockedUpItem(
                        mid = up.mid,
                        name = up.name,
                        face = up.face,
                        level = up.level,
                        sign = up.sign,
                        vipLabel = up.vipLabel,
                        officialTitle = up.officialTitle,
                        follower = up.follower,
                        archiveCount = up.archiveCount,
                        isDeleted = up.isDeleted,
                        onUnblock = { onUnblock(up.mid) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BlockedListActions(
    importing: Boolean,
    refreshingProfiles: Boolean,
    message: String?,
    onImportFromBilibili: () -> Unit,
    onRefreshProfiles: (() -> Unit)?,
    onShareBlockedList: (() -> Unit)?,
    onExportBlockedListJson: (() -> Unit)?,
    onImportBlockedListJsonRequest: (() -> Unit)?,
    onImportBlockedListRequest: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(AppShapes.container(ContainerLevel.Card))
            .background(com.android.purebilibili.core.ui.components.adaptivePreferenceGroupContainerColor())
            .padding(12.dp)
    ) {
        AppButton(
            onClick = onImportFromBilibili,
            enabled = !importing && !refreshingProfiles,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            if (importing) {
                AppCircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = AppContentColors.onAccent()
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            AppText(stringResource(if (importing) R.string.w8s_bl_syncing else R.string.w8s_bl_sync_btn))
        }
        if (
            onRefreshProfiles != null ||
            onExportBlockedListJson != null ||
            onImportBlockedListJsonRequest != null ||
            onShareBlockedList != null ||
            onImportBlockedListRequest != null
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onRefreshProfiles != null) {
                    AppOutlinedButton(
                        onClick = onRefreshProfiles,
                        enabled = !importing && !refreshingProfiles,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (refreshingProfiles) {
                            AdaptiveLoadingIndicator(
                                size = 16.dp,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        AppText(stringResource(if (refreshingProfiles) R.string.w8s_bl_refreshing else R.string.w8s_bl_refresh_profiles_btn))
                    }
                }
                if (onExportBlockedListJson != null) {
                    AppOutlinedButton(
                        onClick = onExportBlockedListJson,
                        enabled = !importing && !refreshingProfiles,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AppText(stringResource(R.string.w8s_bl_export_file))
                    }
                }
                if (onImportBlockedListJsonRequest != null) {
                    AppOutlinedButton(
                        onClick = onImportBlockedListJsonRequest,
                        enabled = !importing && !refreshingProfiles,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AppText(stringResource(R.string.w8s_bl_import_file))
                    }
                }
                if (onImportBlockedListRequest != null) {
                    AppOutlinedButton(
                        onClick = onImportBlockedListRequest,
                        enabled = !importing && !refreshingProfiles,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AppText(stringResource(R.string.w8s_bl_paste_import))
                    }
                }
                if (onShareBlockedList != null) {
                    AppOutlinedButton(
                        onClick = onShareBlockedList,
                        enabled = !importing && !refreshingProfiles,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AppText(stringResource(R.string.w8s_bl_share_text))
                    }
                }
            }
        }
        if (!message.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            AppText(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText()
            )
        }
    }
}

@Composable
private fun BlockedUpItem(
    mid: Long,
    name: String,
    face: String,
    level: Int?,
    sign: String,
    vipLabel: String,
    officialTitle: String,
    follower: Long?,
    archiveCount: Int?,
    isDeleted: Boolean,
    onUnblock: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.container(ContainerLevel.Card))
            .background(com.android.purebilibili.core.ui.components.adaptivePreferenceGroupContainerColor())
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PageAwareAsyncImage(
            model = face,
            contentDescription = null,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(AppSurfaceTokens.searchContainer()),
            contentScale = ContentScale.Crop
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppText(
                    text = name.ifBlank { stringResource(R.string.w8s_bl_fallback_name, mid) },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = AppContentColors.primaryText(),
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                level?.let {
                    Spacer(modifier = Modifier.width(6.dp))
                    UserLevelBadge(level = it, height = 12.dp)
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            AppText(
                text = buildBlockedUpMetaLine(
                    mid = mid,
                    level = level,
                    vipLabel = vipLabel,
                    officialTitle = officialTitle,
                    follower = follower,
                    archiveCount = archiveCount,
                    isDeleted = isDeleted,
                    context = androidx.compose.ui.platform.LocalContext.current,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = if (isDeleted) AppContentColors.error() else AppContentColors.secondaryText(),
                maxLines = 2
            )
            if (sign.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                AppText(
                    text = sign.trim(),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 2
                )
            }
        }

        AppTextButton(onClick = onUnblock) {
            AppText(stringResource(R.string.w8s_bl_unblock))
        }
    }
}

internal fun buildBlockedUpMetaLine(
    mid: Long,
    level: Int?,
    vipLabel: String,
    officialTitle: String,
    follower: Long?,
    archiveCount: Int?,
    isDeleted: Boolean,
    context: android.content.Context? = null,
): String {
    val parts = mutableListOf("UID $mid")
    level?.let { parts += "LV$it" }
    if (isDeleted) parts += context?.getString(R.string.w8s_bl_suspected_deleted) ?: "疑似已注销"
    if (vipLabel.isNotBlank()) parts += vipLabel
    if (officialTitle.isNotBlank()) parts += officialTitle
    follower?.let { parts += context?.getString(R.string.w8s_bl_followers_format, it.toString()) ?: "粉丝 $it" }
    archiveCount?.let { parts += context?.getString(R.string.w8s_bl_archives_format, it.toString()) ?: "投稿 $it" }
    return parts.joinToString(" · ")
}
