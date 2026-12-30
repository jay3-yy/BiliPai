package com.android.purebilibili.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppDialogActionTone
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ProvideAppTextStyle
import com.android.purebilibili.core.ui.resolveAppContentDialogLayoutPolicy
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppCheckbox
import com.android.purebilibili.core.ui.components.AppContentCard
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton

@Composable
internal fun personalContextSourceIcon(source: PersonalContextSource): ImageVector = when (source) {
    PersonalContextSource.DYNAMIC_DIGEST -> rememberSettingsVector(
        R.drawable.ph_book_open_24,
        R.drawable.ms_list_alt_24,
    )
    PersonalContextSource.WATCH_HISTORY -> rememberSettingsVector(
        R.drawable.ph_clock_counter_clockwise_24,
        R.drawable.ms_history_24,
    )
    PersonalContextSource.FAVORITE_FOLDERS -> rememberSettingsVector(
        R.drawable.ph_bookmarks_24,
        R.drawable.ms_collections_bookmark_24,
    )
    PersonalContextSource.FOLLOWINGS -> rememberSettingsVector(
        R.drawable.ph_users_24,
        R.drawable.ms_groups_24,
    )
    PersonalContextSource.LIKED_VIDEOS -> rememberSettingsVector(
        R.drawable.ph_heart_24,
        R.drawable.ms_thumb_up_off_alt_24,
    )
}

@Composable
internal fun AssistantPersonalContextStrip(
    attachment: PersonalContextAttachment?,
    loading: Boolean,
    ephemeralSession: Boolean,
    enabled: Boolean,
    onPreview: () -> Unit,
    onClearAttachment: () -> Unit,
    onToggleEphemeral: () -> Unit,
) {
    if (attachment == null && !loading && !ephemeralSession) return
    val accent = AppContentColors.accent()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(start = 12.dp, end = 12.dp, top = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (loading) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = AppSurfaceTokens.surfaceContainer(),
                border = BorderStroke(0.75.dp, accent.copy(alpha = 0.28f)),
                modifier = Modifier.heightIn(min = 34.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AppIcon(
                        imageVector = rememberSettingsVector(R.drawable.ph_shield_check_24, R.drawable.ms_shield_24),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(14.dp),
                    )
                    AppText(
                        text = "正在本地聚合个人数据…",
                        style = MaterialTheme.typography.labelMedium,
                        color = AppContentColors.secondaryText(),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        }
        if (attachment != null) {
            Surface(
                onClick = onPreview,
                enabled = enabled,
                shape = RoundedCornerShape(14.dp),
                color = accent.copy(alpha = 0.13f),
                border = BorderStroke(0.75.dp, accent.copy(alpha = 0.35f)),
                modifier = Modifier.heightIn(min = 34.dp),
            ) {
                Row(
                    modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AppIcon(
                        imageVector = personalContextSourceIcon(attachment.source),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(15.dp),
                    )
                    AppText(
                        text = attachment.chipLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    AppText(
                        text = "审阅",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent.copy(alpha = 0.8f),
                    )
                    if (enabled) {
                        AppIcon(
                            imageVector = rememberSettingsVector(R.drawable.ph_x_24, R.drawable.ms_close_24),
                            contentDescription = "移除个人数据附带",
                            tint = accent,
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button, onClick = onClearAttachment)
                                .padding(2.dp),
                        )
                    }
                }
            }
        }
        if (ephemeralSession) {
            Surface(
                onClick = onToggleEphemeral,
                enabled = enabled,
                shape = RoundedCornerShape(14.dp),
                color = AppSurfaceTokens.surfaceContainer(),
                border = BorderStroke(0.75.dp, AppSurfaceTokens.outline().copy(alpha = 0.3f)),
                modifier = Modifier.heightIn(min = 34.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    AppIcon(
                        imageVector = rememberSettingsVector(R.drawable.ph_eye_slash_24, R.drawable.ms_visibility_off_24),
                        contentDescription = null,
                        tint = AppContentColors.secondaryText(),
                        modifier = Modifier.size(14.dp),
                    )
                    AppText(
                        text = "本次不存记录",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun AssistantPersonalContextPickerSheet(
    endpoint: String,
    isLoggedIn: Boolean,
    privacyLocked: Boolean,
    loading: Boolean,
    errorMessage: String?,
    ephemeralSession: Boolean,
    currentAttachment: PersonalContextAttachment?,
    initialSource: PersonalContextSource? = null,
    publicFolders: List<PersonalFavoriteFolderOption>,
    loadingFolders: Boolean,
    onLoadPublicFolders: () -> Unit,
    onToggleEphemeral: () -> Unit,
    onRequestPrivacyUnlock: (() -> Unit)?,
    onAttach: (
        source: PersonalContextSource,
        granularity: PersonalContextGranularity,
        window: PersonalContextHistoryWindow,
        folderId: Long?,
        historyQuery: String,
    ) -> Unit,
    onOpenPreview: () -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedSource by rememberSaveable(initialSource) {
        mutableStateOf(currentAttachment?.source ?: initialSource ?: PersonalContextSource.WATCH_HISTORY)
    }
    var selectedGranularity by rememberSaveable(initialSource) {
        mutableStateOf(
            currentAttachment?.granularity
                ?: if (initialSource == PersonalContextSource.DYNAMIC_DIGEST) PersonalContextGranularity.SCOPED_SAMPLE
                else PersonalContextGranularity.SUMMARY_ONLY
        )
    }
    var historyQuery by rememberSaveable {
        mutableStateOf(currentAttachment?.historyQuery.orEmpty())
    }
    var selectedWindow by rememberSaveable {
        mutableStateOf(currentAttachment?.historyWindow ?: PersonalContextHistoryWindow.LAST_30_DAYS)
    }
    var selectedFolderId by rememberSaveable {
        mutableStateOf<Long?>(currentAttachment?.selectedFolderId)
    }
    val endpointNotice = remember(endpoint) { resolvePersonalContextEndpointNotice(endpoint) }
    val accessStatus = evaluatePersonalContextAccess(isLoggedIn = isLoggedIn, privacyLocked = privacyLocked)

    LaunchedEffect(selectedSource, accessStatus) {
        if (selectedSource == PersonalContextSource.FAVORITE_FOLDERS &&
            accessStatus == PersonalContextAccessStatus.ALLOWED &&
            publicFolders.isEmpty() &&
            !loadingFolders
        ) {
            onLoadPublicFolders()
        }
    }

    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        visible = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(
                    text = "附带个人数据解读",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = AppContentColors.primaryText(),
                )
                AppFilterChip(
                    selected = ephemeralSession,
                    onClick = onToggleEphemeral,
                    label = { AppText("不存对话记录") },
                )
            }

            PersonalContextDestinationBanner(notice = endpointNotice)

            when (accessStatus) {
                PersonalContextAccessStatus.PRIVACY_LOCKED -> {
                    AppContentCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = AppSurfaceTokens.surfaceContainer(),
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AppIcon(
                                    imageVector = rememberSettingsVector(R.drawable.ph_lock_24, R.drawable.ms_lock_24),
                                    contentDescription = null,
                                    tint = AppContentColors.accent(),
                                    modifier = Modifier.size(18.dp),
                                )
                                AppText(
                                    text = "已开启隐私内容验证",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                )
                            }
                            AppText(
                                text = "解锁本次隐私会话后才能在本地读取观看历史、收藏、关注或点赞数据；未解锁时不会读取或发送任何账号私有数据。",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                            )
                            if (onRequestPrivacyUnlock != null) {
                                AppButton(
                                    onClick = onRequestPrivacyUnlock,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                ) {
                                    AppText("验证解锁")
                                }
                            }
                        }
                    }
                }
                PersonalContextAccessStatus.NOT_LOGGED_IN -> {
                    AppContentCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = AppSurfaceTokens.surfaceContainer(),
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        AppText(
                            text = "当前未登录 B 站账号。登录后可选择观看历史、动态日报、公开收藏夹、个人关注或近期点赞进行本地脱敏分析。",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                        )
                    }
                }
                PersonalContextAccessStatus.ALLOWED -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppText(
                            text = "1. 选择本次要解读的范围（仅对下一条消息生效）",
                            style = MaterialTheme.typography.labelLarge,
                            color = AppContentColors.secondaryText(),
                        )
                        PersonalContextSource.entries.forEach { source ->
                            PersonalContextSourceOptionCard(
                                source = source,
                                selected = selectedSource == source,
                                enabled = !loading,
                                onClick = { selectedSource = source },
                            )
                        }
                    }

                    if (selectedSource == PersonalContextSource.WATCH_HISTORY) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppText(
                                text = "时间窗口",
                                style = MaterialTheme.typography.labelMedium,
                                color = AppContentColors.secondaryText(),
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PersonalContextHistoryWindow.entries.forEach { win ->
                                    AppFilterChip(
                                        selected = selectedWindow == win,
                                        onClick = { if (!loading) selectedWindow = win },
                                        label = { AppText(win.title) },
                                    )
                                }
                            }
                            AppOutlinedTextField(
                                value = historyQuery,
                                onValueChange = { historyQuery = it.take(60) },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !loading,
                                singleLine = true,
                                labelText = "历史寻回（可选）",
                                placeholderText = "标题、UP 主或 BV 号",
                            )
                            AppText(
                                text = "在最近 90 条内查找，多个词用空格分隔。选择样本明细后可逐条审阅。",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                            )
                        }
                    } else if (selectedSource == PersonalContextSource.FAVORITE_FOLDERS) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppText(
                                text = "公开收藏夹范围（自动排除私密收藏夹）",
                                style = MaterialTheme.typography.labelMedium,
                                color = AppContentColors.secondaryText(),
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AppFilterChip(
                                    selected = selectedFolderId == null,
                                    onClick = { if (!loading) selectedFolderId = null },
                                    label = { AppText("公开收藏夹总览") },
                                )
                                if (loadingFolders) {
                                    AppText(
                                        text = "加载公开收藏夹中…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppContentColors.secondaryText(),
                                        modifier = Modifier.padding(vertical = 8.dp),
                                    )
                                } else {
                                    publicFolders.take(8).forEach { folder ->
                                        AppFilterChip(
                                            selected = selectedFolderId == folder.mediaId,
                                            onClick = { if (!loading) selectedFolderId = folder.mediaId },
                                            label = {
                                                AppText(
                                                    text = "${folder.title} (${folder.mediaCount})",
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppText(
                            text = "2. 选择发送给模型的粒度",
                            style = MaterialTheme.typography.labelLarge,
                            color = AppContentColors.secondaryText(),
                        )
                        PersonalContextGranularity.entries.forEach { gran ->
                            PersonalContextGranularityCard(
                                granularity = gran,
                                selected = selectedGranularity == gran,
                                enabled = !loading,
                                onClick = { selectedGranularity = gran },
                            )
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        AppText(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.error(),
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (currentAttachment != null) {
                            AppTextButton(
                                onClick = onOpenPreview,
                                enabled = !loading,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                AppText("审阅已附带")
                            }
                        }
                        AppButton(
                            enabled = !loading,
                            onClick = {
                                onAttach(
                                    selectedSource,
                                    selectedGranularity,
                                    selectedWindow,
                                    if (selectedSource == PersonalContextSource.FAVORITE_FOLDERS) selectedFolderId else null,
                                    if (selectedSource == PersonalContextSource.WATCH_HISTORY) historyQuery.trim() else "",
                                )
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            AppText(if (loading) "正在本地聚合…" else "本地聚合并附带")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonalContextDestinationBanner(notice: PersonalContextEndpointNotice) {
    val accent = AppContentColors.accent()
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (notice.isLocal) accent.copy(alpha = 0.10f) else AppSurfaceTokens.surfaceContainer(),
        border = BorderStroke(
            0.75.dp,
            if (notice.isLocal) accent.copy(alpha = 0.30f) else AppSurfaceTokens.outline().copy(alpha = 0.24f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppIcon(
                imageVector = rememberSettingsVector(R.drawable.ph_shield_check_24, R.drawable.ms_shield_24),
                contentDescription = null,
                tint = if (notice.isLocal) accent else AppContentColors.secondaryText(),
                modifier = Modifier.padding(top = 1.dp).size(16.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                AppText(
                    text = notice.summary,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = if (notice.isLocal) accent else AppContentColors.primaryText(),
                )
                AppText(
                    text = notice.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }
        }
    }
}

@Composable
private fun PersonalContextSourceOptionCard(
    source: PersonalContextSource,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val accent = AppContentColors.accent()
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) accent.copy(alpha = 0.12f) else AppSurfaceTokens.surfaceContainer(),
        border = BorderStroke(
            if (selected) 1.dp else 0.75.dp,
            if (selected) accent.copy(alpha = 0.45f) else AppSurfaceTokens.outline().copy(alpha = 0.2f),
        ),
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AppIcon(
                imageVector = personalContextSourceIcon(source),
                contentDescription = null,
                tint = if (selected) accent else AppContentColors.secondaryText(),
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                AppText(
                    text = source.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = if (selected) accent else AppContentColors.primaryText(),
                )
                AppText(
                    text = source.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected) {
                AppIcon(
                    imageVector = rememberSettingsVector(R.drawable.ph_check_circle_fill_24, R.drawable.ms_check_circle_fill_24),
                    contentDescription = "已选中",
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun PersonalContextGranularityCard(
    granularity: PersonalContextGranularity,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val accent = AppContentColors.accent()
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = 0.11f) else AppSurfaceTokens.surfaceContainer(),
        border = BorderStroke(
            0.75.dp,
            if (selected) accent.copy(alpha = 0.4f) else AppSurfaceTokens.outline().copy(alpha = 0.2f),
        ),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            AppText(
                text = granularity.title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = if (selected) accent else AppContentColors.primaryText(),
            )
            AppText(
                text = granularity.description,
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AssistantPersonalContextPreviewDialog(
    attachment: PersonalContextAttachment,
    endpoint: String,
    canEdit: Boolean,
    onChangeGranularity: (PersonalContextGranularity) -> Unit,
    onToggleSampleItem: (String) -> Unit,
    onSetAllSamples: (Boolean) -> Unit,
    onRemove: () -> Unit,
    onConfirmAndSend: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var showRawText by rememberSaveable(attachment.source, attachment.fetchedAtMs) { mutableStateOf(false) }
    val endpointNotice = remember(endpoint) { resolvePersonalContextEndpointNotice(endpoint) }
    val renderedText = remember(attachment) { renderPersonalContextForModel(attachment) }
    val sendAction = onConfirmAndSend?.takeIf { canEdit }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        contentLayout = resolveAppContentDialogLayoutPolicy(),
        title = {
            AppText(
                text = "审阅发送内容 · ${attachment.source.title}",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            ProvideAppTextStyle(
                MaterialTheme.typography.bodySmall.copy(textAlign = TextAlign.Start)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PersonalContextPreviewSummaryCard(
                        attachment = attachment,
                        endpointSummary = endpointNotice.summary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FlowRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            PersonalContextGranularity.entries.forEach { gran ->
                                AppFilterChip(
                                    selected = attachment.granularity == gran,
                                    onClick = { if (canEdit) onChangeGranularity(gran) },
                                    label = { AppText(gran.shortLabel) },
                                )
                            }
                        }
                        if (sendAction != null) {
                            AppTextButton(
                                onClick = {
                                    onRemove()
                                    onDismiss()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                AppText(
                                    text = "移除附带",
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                    if (attachment.granularity == PersonalContextGranularity.SCOPED_SAMPLE) {
                        if (attachment.sampleItems.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = AppSurfaceTokens.surfaceContainerHigh().copy(alpha = 0.72f),
                                border = BorderStroke(0.5.dp, AppSurfaceTokens.outline().copy(alpha = 0.16f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                AppText(
                                    text = "当前范围内未匹配到具体条目（${attachment.scopeLabel}）。可移除附带并调整筛选条件，或继续发送上方统计范围。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppContentColors.secondaryText(),
                                    textAlign = TextAlign.Start,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AppText(
                                    text = "已保留 ${attachment.includedSampleCount}/${attachment.sampleItems.size} 条样本（取消勾选即不发送）",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AppContentColors.secondaryText(),
                                    textAlign = TextAlign.Start,
                                    modifier = Modifier.weight(1f),
                                )
                                val allIncluded = attachment.includedSampleCount == attachment.sampleItems.size
                                AppTextButton(
                                    onClick = { onSetAllSamples(!allIncluded) },
                                    enabled = canEdit,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                ) {
                                    AppText(
                                        text = if (allIncluded) "全不选" else "全选",
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = AppSurfaceTokens.surfaceContainerHigh().copy(alpha = 0.6f),
                                border = BorderStroke(0.5.dp, AppSurfaceTokens.outline().copy(alpha = 0.16f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false)
                                    .heightIn(max = if (showRawText) 180.dp else 240.dp),
                            ) {
                                LazyColumn(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    items(
                                        items = attachment.sampleItems,
                                        key = { it.id },
                                        contentType = { "sample_item" },
                                    ) { item ->
                                        PersonalContextSampleItemRow(
                                            item = item,
                                            canEdit = canEdit,
                                            onToggle = { onToggleSampleItem(item.id) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = AppSurfaceTokens.divider().copy(alpha = 0.4f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppText(
                            text = "实际发给模型的文本（${renderedText.length} 字）",
                            style = MaterialTheme.typography.labelMedium,
                            color = AppContentColors.secondaryText(),
                            textAlign = TextAlign.Start,
                            modifier = Modifier.weight(1f),
                        )
                        AppTextButton(
                            onClick = { showRawText = !showRawText },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            AppText(
                                text = if (showRawText) "收起" else "展开原文",
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    if (showRawText) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AppSurfaceTokens.surfaceContainerHigh().copy(alpha = 0.72f),
                            border = BorderStroke(0.5.dp, AppSurfaceTokens.outline().copy(alpha = 0.16f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 150.dp),
                        ) {
                            AppText(
                                text = renderedText,
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.primaryText(),
                                textAlign = TextAlign.Start,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(10.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (sendAction != null) {
                AppDialogAction(
                    onClick = {
                        onDismiss()
                        sendAction()
                    },
                ) {
                    AppText(
                        text = "确认并发送",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                AppDialogAction(onClick = onDismiss) {
                    AppText(
                        text = "确认保留",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        dismissButton = when {
            sendAction != null -> {
                {
                    AppDialogAction(onClick = onDismiss) {
                        AppText(
                            text = "仅保留",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            canEdit -> {
                {
                    AppDialogAction(
                        tone = AppDialogActionTone.DESTRUCTIVE,
                        onClick = {
                            onRemove()
                            onDismiss()
                        },
                    ) {
                        AppText(
                            text = "移除附带",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            else -> null
        },
    )
}

@Composable
private fun PersonalContextPreviewSummaryCard(
    attachment: PersonalContextAttachment,
    endpointSummary: String,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = AppSurfaceTokens.surfaceContainerHigh().copy(alpha = 0.72f),
        border = BorderStroke(0.5.dp, AppSurfaceTokens.outline().copy(alpha = 0.16f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AppText(
                text = "账号：${attachment.accountPurposeLabel}",
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.primaryText(),
                textAlign = TextAlign.Start,
            )
            AppText(
                text = "去向：$endpointSummary",
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
                textAlign = TextAlign.Start,
            )
            AppText(
                text = "仅附带到下一条提问，发送后自动清除，原始明细不写入对话历史。",
                style = MaterialTheme.typography.labelSmall,
                color = AppContentColors.secondaryText(),
                textAlign = TextAlign.Start,
            )
            if (attachment.excludedPrivateCount > 0) {
                AppText(
                    text = "已自动排除 ${attachment.excludedPrivateCount} 个私密收藏夹。",
                    style = MaterialTheme.typography.labelMedium,
                    color = AppContentColors.accent(),
                    textAlign = TextAlign.Start,
                )
            }
        }
    }
}

@Composable
private fun PersonalContextSampleItemRow(
    item: PersonalContextSampleItem,
    canEdit: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .toggleable(
                value = item.included,
                enabled = canEdit,
                role = Role.Checkbox,
                onValueChange = { onToggle() },
            )
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AppCheckbox(
            checked = item.included,
            onCheckedChange = null,
            enabled = canEdit,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            AppText(
                text = item.title,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = if (item.included) AppContentColors.primaryText() else AppContentColors.disabled(),
                textAlign = TextAlign.Start,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.subtitle.isNotBlank()) {
                AppText(
                    text = item.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AssistantPersonalContextAuthCard(
    request: PendingPersonalContextAuthRequest,
    endpoint: String,
    ephemeralSession: Boolean,
    busy: Boolean,
    onToggleEphemeral: () -> Unit,
    onApprove: (granularity: PersonalContextGranularity, previewBeforeSend: Boolean) -> Unit,
    onCancel: () -> Unit,
) {
    val accent = AppContentColors.accent()
    val endpointNotice = remember(endpoint) { resolvePersonalContextEndpointNotice(endpoint) }
    var granularity by rememberSaveable(request.requestId) {
        mutableStateOf(
            if (request.source == PersonalContextSource.DYNAMIC_DIGEST || request.historyQuery.isNotBlank()) {
                PersonalContextGranularity.SCOPED_SAMPLE
            } else PersonalContextGranularity.SUMMARY_ONLY
        )
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = AppSurfaceTokens.surfaceContainer(),
        border = BorderStroke(
            0.75.dp,
            if (request.status == PersonalContextAuthStatus.PENDING) accent.copy(alpha = 0.36f)
            else AppSurfaceTokens.outline().copy(alpha = 0.22f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppIcon(
                    imageVector = personalContextSourceIcon(request.source),
                    contentDescription = null,
                    tint = if (request.status == PersonalContextAuthStatus.PENDING) accent else AppContentColors.secondaryText(),
                    modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    val scopeSuffix = if (request.source == PersonalContextSource.WATCH_HISTORY) {
                        val query = request.historyQuery.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                        "（${request.historyWindow.title}$query）"
                    } else ""
                    AppText(
                        text = "请求仅本次读取 · ${request.source.title}$scopeSuffix",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = AppContentColors.primaryText(),
                    )
                    if (request.reason.isNotBlank()) {
                        AppText(
                            text = request.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            when (request.status) {
                PersonalContextAuthStatus.PENDING -> {
                    AppText(
                        text = "${endpointNotice.summary} · ${endpointNotice.detail}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (endpointNotice.isLocal) accent else AppContentColors.secondaryText(),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PersonalContextGranularity.entries.forEach { gran ->
                            AppFilterChip(
                                selected = granularity == gran,
                                onClick = { if (!busy) granularity = gran },
                                label = {
                                    AppText(
                                        if (gran == PersonalContextGranularity.SUMMARY_ONLY) "仅统计摘要（推荐）"
                                        else "含样本明细（先审阅）"
                                    )
                                },
                            )
                        }
                        AppFilterChip(
                            selected = ephemeralSession,
                            onClick = { if (!busy) onToggleEphemeral() },
                            label = { AppText("不存对话记录") },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AppOutlinedButton(
                            enabled = !busy,
                            onClick = onCancel,
                            modifier = Modifier.heightIn(min = 44.dp),
                        ) {
                            AppText("取消")
                        }
                        AppButton(
                            enabled = !busy,
                            onClick = {
                                val previewFirst = granularity == PersonalContextGranularity.SCOPED_SAMPLE
                                onApprove(granularity, previewFirst)
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                        ) {
                            AppText(
                                if (granularity == PersonalContextGranularity.SCOPED_SAMPLE) "读取并先审阅"
                                else "仅本次允许并分析"
                            )
                        }
                    }
                }
                PersonalContextAuthStatus.LOADING -> {
                    AppText(
                        text = request.statusDetail ?: "正在本地聚合个人数据…",
                        style = MaterialTheme.typography.bodySmall,
                        color = accent,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                PersonalContextAuthStatus.AUTHORIZED_COMPLETED -> {
                    AppText(
                        text = request.statusDetail ?: "已仅本次授权读取，原始明细不会写入对话历史。",
                        style = MaterialTheme.typography.bodySmall,
                        color = accent,
                    )
                }
                PersonalContextAuthStatus.CANCELLED -> {
                    AppText(
                        text = request.statusDetail ?: "已取消，未读取任何个人数据。",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                PersonalContextAuthStatus.EXPIRED_OR_INVALID -> {
                    AppText(
                        text = request.statusDetail ?: "本次授权已失效，未读取任何个人数据。",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.error(),
                    )
                }
            }
        }
    }
}

@Composable
internal fun AssistantPersonalOrganizationPlanCard(
    plan: PersonalOrganizationPlan,
    status: PersonalOrganizationPlanStatus,
    busy: Boolean,
    onOpenPlan: () -> Unit,
) {
    val accent = AppContentColors.accent()
    val actionableCount = plan.actionableItems.size
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = AppSurfaceTokens.surfaceContainer(),
        border = BorderStroke(
            0.75.dp,
            if (status == PersonalOrganizationPlanStatus.PROPOSED && actionableCount > 0) accent.copy(alpha = 0.36f)
            else AppSurfaceTokens.outline().copy(alpha = 0.22f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppIcon(
                    imageVector = rememberSettingsVector(R.drawable.ph_bookmarks_24, R.drawable.ms_collections_bookmark_24),
                    contentDescription = null,
                    tint = if (status == PersonalOrganizationPlanStatus.PROPOSED) accent else AppContentColors.secondaryText(),
                    modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = plan.summary.ifBlank { "待确认的 B 站账号整理方案" },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = AppContentColors.primaryText(),
                    )
                    val subtitle = when (status) {
                        PersonalOrganizationPlanStatus.APPLIED -> "已执行（可通过上方提示栏一键撤销）"
                        PersonalOrganizationPlanStatus.UNDONE -> "已撤销刚刚的整理操作"
                        PersonalOrganizationPlanStatus.PROPOSED -> if (actionableCount > 0) {
                            "共 $actionableCount 项待确认的远端整理（可逆，确认后才会写入 B 站）"
                        } else {
                            "所有项目均已处于目标状态，无需写入"
                        }
                    }
                    AppText(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                plan.items.take(4).forEach { item ->
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        AppText(
                            text = "${item.kind.badge} · ${item.targetLabel}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = AppContentColors.primaryText(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        AppText(
                            text = "${item.currentStateLabel} → ${item.proposedStateLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (plan.items.size > 4) {
                    AppText(
                        text = "还有 ${plan.items.size - 4} 项，点击查看完整清单",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
            }
            if (status == PersonalOrganizationPlanStatus.PROPOSED && actionableCount > 0) {
                AppButton(
                    enabled = !busy,
                    onClick = onOpenPlan,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                ) {
                    AppText("查看差异并确认执行（$actionableCount 项）")
                }
            }
        }
    }
}

@Composable
internal fun AssistantPersonalOrganizationDialog(
    plan: PersonalOrganizationPlan,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val actionable = plan.actionableItems
    AppAlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            AppText("确认执行 B 站账号整理")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppText(
                    text = "以下操作将写入当前登录的 B 站主账号（仅限公开收藏夹归类或关注分组调整，不含任何删除或取关操作，执行后支持一键撤销）：",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
                actionable.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AppSurfaceTokens.surfaceContainerHigh(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            AppText(
                                text = "[${item.kind.badge}] ${item.targetLabel}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                color = AppContentColors.primaryText(),
                            )
                            AppText(
                                text = "当前：${item.currentStateLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                            )
                            AppText(
                                text = "变更：${item.proposedStateLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.accent(),
                            )
                            if (item.reason.isNotBlank()) {
                                AppText(
                                    text = "理由：${item.reason}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppContentColors.secondaryText(),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            AppDialogAction(
                enabled = !busy && actionable.isNotEmpty(),
                onClick = onConfirm,
            ) {
                AppText(if (busy) "正在执行…" else "确认执行")
            }
        },
        dismissButton = {
            AppDialogAction(
                enabled = !busy,
                onClick = onDismiss,
            ) {
                AppText("取消")
            }
        },
    )
}


