package com.android.purebilibili.feature.live.components

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.navigation.tabSelectedPage
import com.android.purebilibili.navigation.tabIndicatorPosition
import com.android.purebilibili.core.ui.AppContentColors

import com.android.purebilibili.core.ui.components.appCombinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import com.android.purebilibili.core.ui.common.verticalPriorityHorizontalPagerSwipe
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import kotlinx.coroutines.launch
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Report
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppAssistChip
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppInputChip
import com.android.purebilibili.core.ui.rememberAppClearIcon
import androidx.compose.material3.ExperimentalMaterial3Api
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import com.android.purebilibili.core.ui.components.AppLazyVerticalGrid as LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppThemeAdaptiveTabRow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.data.repository.DefaultLiveReportReasons
import com.android.purebilibili.data.repository.LiveEmoticonItem
import com.android.purebilibili.data.repository.LiveEmoticonPackage
import com.android.purebilibili.data.repository.LiveReportReason
import com.android.purebilibili.data.repository.LiveShieldInfo
import com.android.purebilibili.feature.live.LiveShieldRule
import com.android.purebilibili.data.repository.LiveShieldUser
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.feature.live.LiveDanmakuItem
import com.android.purebilibili.feature.live.resolveLiveSheetVisualSpec
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import kotlin.math.roundToInt
import com.android.purebilibili.core.ui.AppDialogAction

@Composable
fun LiveReportDialog(
    target: LiveDanmakuItem,
    onDismiss: () -> Unit,
    onReport: (LiveReportReason) -> Unit
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        icon = { AppIcon(Icons.Outlined.Report, contentDescription = null) },
        title = { AppText(stringResource(R.string.w12_live_report_dm_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Medium)) {
                AppText(
                    text = "@${target.uname.ifBlank { target.uid.toString() }}：${target.text}",
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small)) {
                    DefaultLiveReportReasons.forEach { reason ->
                        AppAssistChip(
                            onClick = { onReport(reason) },
                            label = { AppText(reason.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(R.string.w12_cancel))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveEmoticonSheet(
    packages: List<LiveEmoticonPackage>,
    onInsertText: (LiveEmoticonItem) -> Unit,
    onSendEmoticon: (LiveEmoticonItem) -> Unit,
    onDismiss: () -> Unit
) {
    AppModalBottomSheet(onDismissRequest = onDismiss) {
        LiveEmoticonPanel(packages, onInsertText, onSendEmoticon)
    }
}

@Composable
fun LiveEmoticonPanel(
    packages: List<LiveEmoticonPackage>,
    onInsertText: (LiveEmoticonItem) -> Unit,
    onSendEmoticon: (LiveEmoticonItem) -> Unit,
    enabled: Boolean = true,
) {
    val visualSpec = remember { resolveLiveSheetVisualSpec() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val pager = androidx.compose.foundation.pager.rememberPagerState(pageCount = { packages.size.coerceAtLeast(1) })
    Column(Modifier.fillMaxWidth().height(visualSpec.emoticonListMaxHeightDp.dp)) {
        com.android.purebilibili.core.ui.components.AppHorizontalPager(
            state = pager,
            userScrollEnabled = false,
            modifier = Modifier.weight(1f)
                .verticalPriorityHorizontalPagerSwipe(pager),
        ) { page ->
            val pkg = packages.getOrNull(page)
            val emotes = pkg?.items.orEmpty()
            if (emotes.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AppText(stringResource(R.string.w12_live_no_emotes_in_room), color = AppContentColors.secondaryText())
            } else {
                val first = emotes.first()
                val width = (first.width.coerceAtLeast(80) / 80f * 40f).dp
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(width),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(emotes, key = { index, item -> "${pkg?.id}-${item.emoticonUnique}-$index" }) { _, item ->
                        LiveEmoticonGridCell(item, enabled) {
                            if (item.dmType == 0) onInsertText(item) else onSendEmoticon(item)
                        }
                    }
                }
            }
        }
        if (packages.size > 1) AppThemeAdaptiveTabRow(
            // Glass indicator fills the measured slot; native geometry keeps its defaults.
            liquidGlassAdaptIndicatorToLabel = !com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
            role = com.android.purebilibili.core.ui.components.AppTabRowRole.SECONDARY,
            options = remember(packages) { packages.mapIndexed { index, pkg -> AppSegmentOption(index, pkg.name) } },
            selectedValue = pager.tabSelectedPage,
            onSelectionChange = { scope.launch { com.android.purebilibili.navigation.animatePagerSelection(pager, it) } },
            scrollable = true,
            centerContent = false,
            enabled = enabled,
            indicatorPositionProvider = { pager.tabIndicatorPosition },
            isScrollInProgressProvider = { pager.isScrollInProgress },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun LiveEmoticonGridCell(
    item: LiveEmoticonItem,
    enabled: Boolean,
    onClick: () -> Unit
) {
    var showPreview by remember { mutableStateOf(false) }
    Box(Modifier.appCombinedClickable(enabled = enabled, onClick = onClick, onLongClick = { showPreview = true })) {
    AppSurface(
        color = AppSurfaceTokens.cardContainer(),
        shape = AppShapes.container(ContainerLevel.Chip),
        modifier = Modifier
            .aspectRatio(item.width.coerceAtLeast(1).toFloat() / item.height.coerceAtLeast(1))
            .clip(AppShapes.container(ContainerLevel.Chip))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(AppSpacingTokens.Small),
            contentAlignment = Alignment.Center
        ) {
            if (item.url.isNotBlank()) {
                PageAwareAsyncImage(
                    model = item.url,
                    contentDescription = item.description.ifBlank { item.emoji },
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AppText(
                    text = item.emoji.ifBlank { item.description.ifBlank { stringResource(R.string.w12_emote) } },
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
    }
    if (showPreview) AppAlertDialog(
        onDismissRequest = { showPreview = false },
        title = { AppText(item.description.ifBlank { item.emoji }) },
        text = { PageAwareAsyncImage(model = item.url, contentDescription = item.displayText, modifier = Modifier.fillMaxWidth().height(160.dp), contentScale = ContentScale.Fit) },
        confirmButton = { AppDialogAction(onClick = { showPreview = false }) { AppText(stringResource(R.string.w12_close)) } },
    )
}

@Composable
internal fun LiveDmBlockSheet(
    shieldInfo: LiveShieldInfo?,
    isLoggedIn: Boolean,
    isUpdatingRules: Boolean,
    onAddKeyword: (String) -> Unit,
    onAddUser: (Long) -> Unit,
    onDeleteKeyword: (String) -> Unit,
    onUnblockUser: (LiveShieldUser) -> Unit,
    onSetRule: (LiveShieldRule, Int) -> Unit,
    onSetGlobalEnabled: (Boolean) -> Unit,
    blockImageOnlyDanmaku: Boolean,
    onBlockImageOnlyDanmakuChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var showAdd by remember { mutableStateOf(false) }
    var value by remember { mutableStateOf("") }
    var pendingKeyword by remember { mutableStateOf<String?>(null) }
    var pendingUser by remember { mutableStateOf<LiveShieldUser?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val pager = androidx.compose.foundation.pager.rememberPagerState(pageCount = { 2 })
    com.android.purebilibili.core.ui.AppPredictiveDialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        com.android.purebilibili.core.ui.AppPopupWindowHost(enableWindowMaterial = false) {
            com.android.purebilibili.core.ui.ImmersiveAppScaffold(
                topBar = {
                    com.android.purebilibili.core.ui.AppTopBar(
                        title = stringResource(R.string.w12_live_dm_block_title),
                        navigationIcon = {
                            AppIconButton(onClick = onDismiss) { AppIcon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.w12_back)) }
                        },
                        actions = {
                            AppTextButton(enabled = isLoggedIn, onClick = { value = ""; showAdd = true }) { AppText(stringResource(R.string.w12_add)) }
                        },
                    )
                },
            ) { padding ->
                androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
                    val landscape = maxWidth > maxHeight
                    val rules: @Composable () -> Unit = {
                        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp)) {
                            if (!isLoggedIn) AppText(stringResource(R.string.w12_live_login_sync_block), color = AppContentColors.secondaryText())
                            LiveRuleSection(
                                shieldInfo,
                                isLoggedIn && !isUpdatingRules,
                                onSetRule,
                                onSetGlobalEnabled,
                                blockImageOnlyDanmaku,
                                onBlockImageOnlyDanmakuChange,
                            )
                        }
                    }
                    val lists: @Composable () -> Unit = {
                        Column(Modifier.fillMaxSize()) {
                            AppThemeAdaptiveTabRow(
                                // Glass indicator fills the measured slot; native geometry keeps its defaults.
                                liquidGlassAdaptIndicatorToLabel = !com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
                                role = com.android.purebilibili.core.ui.components.AppTabRowRole.SECONDARY,
                                options = listOf(AppSegmentOption(0, stringResource(R.string.w12_live_block_tab_keywords)), AppSegmentOption(1, stringResource(R.string.w12_live_block_tab_users))),
                                selectedValue = pager.tabSelectedPage,
                                onSelectionChange = { scope.launch { com.android.purebilibili.navigation.animatePagerSelection(pager, it) } },
                                indicatorPositionProvider = { pager.tabIndicatorPosition },
                                isScrollInProgressProvider = { pager.isScrollInProgress },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            com.android.purebilibili.core.ui.components.AppHorizontalPager(
                                state = pager,
                                userScrollEnabled = false,
                                modifier = Modifier.weight(1f)
                                    .verticalPriorityHorizontalPagerSwipe(pager),
                            ) { page ->
                                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
                                    if (page == 0) LiveKeywordSection(shieldInfo, isLoggedIn) { pendingKeyword = it }
                                    else LiveShieldUserSection(shieldInfo, isLoggedIn) { pendingUser = it }
                                }
                            }
                        }
                    }
                    if (landscape) Row(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f)) { rules() }
                        Box(Modifier.weight(1f)) { lists() }
                    } else Column(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxWidth().heightIn(max = 260.dp)) { rules() }
                        Box(Modifier.weight(1f)) { lists() }
                    }
                }
            }
        }
    }
    if (showAdd) AppAlertDialog(
        onDismissRequest = { showAdd = false },
        title = { AppText(stringResource(if (pager.currentPage == 0) R.string.w12_live_add_keyword_title else R.string.w12_live_block_user_title)) },
        text = {
            AppOutlinedTextField(
                value = value,
                onValueChange = { value = if (pager.currentPage == 0) it.take(20) else it.filter(Char::isDigit).take(20) },
                singleLine = true,
                placeholder = { AppText(stringResource(if (pager.currentPage == 0) R.string.w12_live_block_tab_keywords else R.string.w12_live_block_user_uid_hint)) },
            )
        },
        confirmButton = {
            AppDialogAction(
                enabled = if (pager.currentPage == 0) value.trim().isNotBlank() else (value.toLongOrNull() ?: 0L) > 0L,
                onClick = {
                    if (pager.currentPage == 0) onAddKeyword(value.trim()) else value.toLongOrNull()?.let(onAddUser)
                    showAdd = false
                },
            ) { AppText(stringResource(R.string.w12_confirm)) }
        },
        dismissButton = { AppDialogAction(onClick = { showAdd = false }) { AppText(stringResource(R.string.w12_cancel)) } },
    )
    if (pendingKeyword != null || pendingUser != null) AppAlertDialog(
        onDismissRequest = { pendingKeyword = null; pendingUser = null },
        title = { AppText(stringResource(R.string.w12_live_confirm_delete_rule)) },
        text = { AppText(pendingKeyword ?: pendingUser?.uname.orEmpty()) },
        confirmButton = {
            AppDialogAction(onClick = {
                pendingKeyword?.let(onDeleteKeyword)
                pendingUser?.let(onUnblockUser)
                pendingKeyword = null
                pendingUser = null
            }) { AppText(stringResource(R.string.w12_delete)) }
        },
        dismissButton = { AppDialogAction(onClick = { pendingKeyword = null; pendingUser = null }) { AppText(stringResource(R.string.w12_cancel)) } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveRuleSection(
    shieldInfo: LiveShieldInfo?,
    enabled: Boolean,
    onSetRule: (LiveShieldRule, Int) -> Unit,
    onSetGlobalEnabled: (Boolean) -> Unit,
    blockImageOnlyDanmaku: Boolean,
    onBlockImageOnlyDanmakuChange: (Boolean) -> Unit,
) {
    val savedLevel = shieldInfo?.level ?: 0
    var level by remember(savedLevel) { androidx.compose.runtime.mutableFloatStateOf(savedLevel.toFloat()) }
    LaunchedEffect(enabled, savedLevel) {
        if (enabled) level = savedLevel.toFloat()
    }
    // 开关只聚合“非正式会员/未绑定用户”；用户等级是独立阈值，不参与全局开关显示。
    val active = (shieldInfo?.rank ?: 0) > 0 || (shieldInfo?.verify ?: 0) > 0
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small)) {
        AppText(stringResource(R.string.w12_live_global_block), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppText(stringResource(if (active) R.string.w12_live_block_enabled else R.string.w12_live_block_disabled), modifier = Modifier.weight(1f))
            com.android.purebilibili.core.ui.components.AppSwitch(
                checked = active,
                enabled = enabled,
                onCheckedChange = onSetGlobalEnabled,
            )
        }
        AppText(stringResource(R.string.w12_live_user_level_below_fmt, level.roundToInt()))
        // 专用 Material3 滑杆：Liquid 控件的手势需要先过水平 touch-slop，
        // 在这个可垂直滚动的规则页里容易被滚动抢占，表现为等级滑条很难拖动。
        Slider(
            value = level,
            onValueChange = { level = it },
            valueRange = 0f..60f,
            steps = 59,
            enabled = enabled,
            onValueChangeFinished = {
                val selectedLevel = level.roundToInt()
                if (selectedLevel != savedLevel) onSetRule(LiveShieldRule.LEVEL, selectedLevel)
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppText(
                stringResource(R.string.w12_live_block_image_only_danmaku),
                modifier = Modifier.weight(1f),
            )
            com.android.purebilibili.core.ui.components.AppSwitch(
                checked = blockImageOnlyDanmaku,
                onCheckedChange = onBlockImageOnlyDanmakuChange,
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small)) {
            AppFilterChip(
                selected = (shieldInfo?.rank ?: 0) > 0,
                enabled = enabled,
                onClick = { onSetRule(LiveShieldRule.RANK, if ((shieldInfo?.rank ?: 0) > 0) 0 else 1) },
                label = { AppText(stringResource(R.string.w12_live_non_official_member)) },
            )
            AppFilterChip(
                selected = (shieldInfo?.verify ?: 0) > 0,
                enabled = enabled,
                onClick = { onSetRule(LiveShieldRule.VERIFY, if ((shieldInfo?.verify ?: 0) > 0) 0 else 1) },
                label = { AppText(stringResource(R.string.w12_live_unverified_phone_user)) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveKeywordSection(
    shieldInfo: LiveShieldInfo?,
    enabled: Boolean,
    onDeleteKeyword: (String) -> Unit
) {
    val clearIcon = rememberAppClearIcon()
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small)) {
        AppText(stringResource(R.string.w12_live_block_tab_keywords), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        val keywords = shieldInfo?.keywords.orEmpty()
        if (keywords.isEmpty()) {
            AppText(stringResource(R.string.w12_live_no_blocked_keywords), color = AppContentColors.secondaryText())
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
                verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
                modifier = Modifier.fillMaxWidth()
            ) {
                keywords.forEach { item ->
                    AppInputChip(
                        selected = false,
                        onClick = {},
                        label = {
                            AppText(
                                text = item.keyword,
                                color = AppContentColors.primaryText(),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        trailingIcon = {
                            AppIconButton(
                                onClick = { if (enabled) onDeleteKeyword(item.keyword) },
                                enabled = enabled,
                                modifier = Modifier.size(24.dp)
                            ) {
                                AppIcon(
                                    clearIcon,
                                    contentDescription = stringResource(R.string.w12_live_delete_keyword_cd),
                                    tint = AppContentColors.secondaryText().copy(alpha = 0.6f),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveShieldUserSection(
    shieldInfo: LiveShieldInfo?,
    enabled: Boolean,
    onUnblockUser: (LiveShieldUser) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small)) {
        AppText(stringResource(R.string.w12_live_block_tab_users), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        val users = shieldInfo?.users.orEmpty()
        if (users.isEmpty()) {
            AppText(stringResource(R.string.w12_live_no_blocked_users), color = AppContentColors.secondaryText())
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
                modifier = Modifier.fillMaxWidth()
            ) {
                users.forEach { user ->
                    AppSurface(
                        color = AppSurfaceTokens.cardContainer(),
                        shape = AppShapes.container(ContainerLevel.Chip),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = AppSpacingTokens.Medium,
                                    vertical = AppSpacingTokens.Small
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIcon(
                                Icons.Outlined.Block,
                                contentDescription = null,
                                tint = AppContentColors.secondaryText(),
                                modifier = Modifier.size(18.dp)
                            )
                            AppText(
                                text = user.uname.ifBlank { user.uid.toString() },
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = AppSpacingTokens.Medium)
                            )
                            AppTextButton(enabled = enabled, onClick = { onUnblockUser(user) }) {
                                AppText(stringResource(R.string.w12_live_unblock_btn))
                            }
                        }
                    }
                }
            }
        }
    }
}
