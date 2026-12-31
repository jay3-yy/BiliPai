package com.android.purebilibili.feature.video.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import com.android.purebilibili.core.ui.components.AppLazyRow as LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppPredictiveDialog as Dialog
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.ModalWindowBlurBehindEffect
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppThemeAdaptiveTabRow
import com.android.purebilibili.core.ui.components.AppTabRowRole
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.data.repository.CommunityDanmakuPackRepository
import com.android.purebilibili.feature.video.danmaku.CommunityDanmakuPack
import com.android.purebilibili.feature.video.danmaku.CommunityDanmakuSort
import com.android.purebilibili.feature.video.danmaku.DanmakuBlockRuleImportResult
import com.android.purebilibili.feature.video.danmaku.MAX_COMMUNITY_PACK_RULES
import com.android.purebilibili.feature.video.danmaku.convertCommunityDanmakuPackToImportResult
import com.android.purebilibili.feature.video.danmaku.extractCommunityDanmakuPackId
import kotlinx.coroutines.launch
import com.android.purebilibili.core.ui.AppDialogAction

@Composable
internal fun CommunityDanmakuPackDialog(
    onImportPack: (DanmakuBlockRuleImportResult) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val panelColors = resolveDanmakuSettingsPanelSurfaceColors(MaterialTheme.colorScheme)
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val compactHeight = screenHeightDp < 520
    val maxDialogHeight = (screenHeightDp - 24).coerceIn(260, 620).dp
    val dialogPadding = if (compactHeight) 14.dp else 20.dp
    val sectionSpacing = if (compactHeight) 8.dp else 12.dp

    var linkInput by remember { mutableStateOf("") }
    var linkLoading by remember { mutableStateOf(false) }

    var selectedSort by remember { mutableStateOf(CommunityDanmakuSort.USAGE) }
    var selectedTag by remember { mutableStateOf("") }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var tags by remember { mutableStateOf<List<String>>(emptyList()) }

    var packs by remember { mutableStateOf<List<CommunityDanmakuPack>>(emptyList()) }
    var currentPage by remember { mutableIntStateOf(1) }
    var hasMore by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var previewPack by remember { mutableStateOf<CommunityDanmakuPack?>(null) }

    LaunchedEffect(Unit) {
        CommunityDanmakuPackRepository.getTags().onSuccess { loaded ->
            tags = loaded.take(24)
        }
    }

    LaunchedEffect(selectedSort, selectedTag, reloadNonce) {
        loading = true
        errorMessage = null
        CommunityDanmakuPackRepository.getShareList(
            page = 1,
            tag = selectedTag,
            sort = selectedSort,
        ).onSuccess { page ->
            packs = page.items
            currentPage = page.currentPage
            hasMore = page.hasMore
        }.onFailure { error ->
            packs = emptyList()
            hasMore = false
            errorMessage = error.message?.takeIf(String::isNotBlank)
                ?: context.getString(R.string.vp_dm_community_load_failed)
        }
        loading = false
    }

    fun loadNextPage() {
        if (loading || loadingMore || !hasMore) return
        scope.launch {
            loadingMore = true
            val nextPage = currentPage + 1
            CommunityDanmakuPackRepository.getShareList(
                page = nextPage,
                tag = selectedTag,
                sort = selectedSort,
            ).onSuccess { page ->
                packs = (packs + page.items).distinctBy { it.id }
                currentPage = page.currentPage
                hasMore = page.hasMore
            }.onFailure { error ->
                AppStatusPillBus.showOrToast(
                    context,
                    error.message?.takeIf(String::isNotBlank)
                        ?: context.getString(R.string.vp_dm_community_load_more_failed),
                )
            }
            loadingMore = false
        }
    }

    fun resolveLinkInput() {
        val packId = extractCommunityDanmakuPackId(linkInput)
        if (packId == null) {
            AppStatusPillBus.showOrToast(context, context.getString(R.string.vp_dm_community_link_invalid))
            return
        }
        if (linkLoading) return
        scope.launch {
            linkLoading = true
            CommunityDanmakuPackRepository.getPackDetail(packId)
                .onSuccess { pack ->
                    previewPack = pack
                }
                .onFailure { error ->
                    AppStatusPillBus.showOrToast(
                        context,
                        error.message?.takeIf(String::isNotBlank)
                            ?: context.getString(R.string.vp_dm_community_pack_load_failed),
                    )
                }
            linkLoading = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        ModalWindowBlurBehindEffect()
        com.android.purebilibili.core.ui.AppPopupStatusPillHost()
        AppSurface(
            modifier = Modifier
                .safeDrawingPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth(),
            color = panelColors.panelColor,
            shape = AppShapes.container(ContainerLevel.Floating),
            tonalElevation = 16.dp,
            shadowElevation = 24.dp,
        ) {
            Column(
                modifier = Modifier
                    .padding(dialogPadding)
                    .heightIn(max = maxDialogHeight),
                verticalArrangement = Arrangement.spacedBy(sectionSpacing),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        AppText(
                            text = stringResource(R.string.vp_dm_community_packs_title),
                            color = panelColors.titleColor,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        AppText(
                            text = stringResource(R.string.vp_dm_community_packs_subtitle),
                            color = panelColors.supportingColor,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    AppIconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(32.dp)
                            .background(panelColors.resetButtonBackgroundColor, CircleShape),
                    ) {
                        AppIcon(
                            Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.common_close),
                            tint = panelColors.resetButtonColor,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppOutlinedTextField(
                        value = linkInput,
                        onValueChange = { linkInput = it },
                        placeholder = {
                            AppText(
                                text = stringResource(R.string.vp_dm_community_link_hint),
                                color = panelColors.supportingColor.copy(alpha = 0.6f),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { resolveLinkInput() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = panelColors.titleColor,
                            unfocusedTextColor = panelColors.titleColor,
                            focusedBorderColor = AppContentColors.accent(),
                            unfocusedBorderColor = panelColors.fieldBorderColor,
                            focusedContainerColor = panelColors.fieldBackgroundColor,
                            unfocusedContainerColor = panelColors.fieldBackgroundColor,
                        ),
                        shape = AppShapes.container(ContainerLevel.Card),
                    )
                    AppButton(
                        onClick = { resolveLinkInput() },
                        enabled = linkInput.isNotBlank() && !linkLoading,
                    ) {
                        AppText(stringResource(R.string.vp_dm_community_link_load))
                    }
                }

                AppThemeAdaptiveTabRow(
                    liquidGlassAdaptIndicatorToLabel = !LocalAppThemeConfig.current.liquidGlassEnabled,
                    role = AppTabRowRole.SECONDARY,
                    options = listOf(
                        AppSegmentOption(CommunityDanmakuSort.USAGE, stringResource(R.string.vp_dm_community_sort_usage)),
                        AppSegmentOption(CommunityDanmakuSort.TIME, stringResource(R.string.vp_dm_community_sort_time)),
                    ),
                    selectedValue = selectedSort,
                    onSelectionChange = { selectedSort = it },
                    modifier = Modifier.fillMaxWidth(),
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    item(key = "__all__", contentType = "tag") {
                        CommunityPackTagChip(
                            label = stringResource(R.string.vp_dm_community_tag_all),
                            selected = selectedTag.isEmpty(),
                            panelColors = panelColors,
                            onClick = { selectedTag = "" },
                        )
                    }
                    items(tags, key = { "tag:$it" }, contentType = { "tag" }) { tag ->
                        CommunityPackTagChip(
                            label = tag,
                            selected = selectedTag == tag,
                            panelColors = panelColors,
                            onClick = { selectedTag = if (selectedTag == tag) "" else tag },
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = if (compactHeight) 100.dp else 200.dp, max = 360.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        loading -> CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        errorMessage != null -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AppText(
                                text = errorMessage.orEmpty(),
                                color = AppContentColors.error(),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            AppOutlinedButton(
                                onClick = { reloadNonce++ },
                            ) {
                                AppText(stringResource(R.string.vp_dm_community_retry))
                            }
                        }
                        packs.isEmpty() -> AppText(
                            text = stringResource(R.string.vp_dm_community_empty),
                            color = panelColors.supportingColor,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        else -> LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(
                                items = packs,
                                key = { it.id },
                                contentType = { "community_pack" },
                            ) { pack ->
                                CommunityPackCard(
                                    pack = pack,
                                    panelColors = panelColors,
                                    onClick = { previewPack = pack },
                                )
                            }
                            if (hasMore) {
                                item(key = "__load_more__", contentType = "load_more") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        AppTextButton(
                                            onClick = { loadNextPage() },
                                            enabled = !loadingMore,
                                        ) {
                                            AppText(
                                                if (loadingMore) stringResource(R.string.vp_dm_syncing)
                                                else stringResource(R.string.vp_dm_community_load_more),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    previewPack?.let { pack ->
        CommunityPackDetailDialog(
            pack = pack,
            panelColors = panelColors,
            onImport = {
                previewPack = null
                onImportPack(convertCommunityDanmakuPackToImportResult(pack))
                onDismiss()
            },
            onDismiss = { previewPack = null },
        )
    }
}

@Composable
private fun CommunityPackTagChip(
    label: String,
    selected: Boolean,
    panelColors: DanmakuSettingsPanelSurfaceColors,
    onClick: () -> Unit,
) {
    val bgColor = if (selected) panelColors.badgeBackgroundColor else panelColors.itemColor
    val borderColor = if (selected) panelColors.badgeBorderColor else panelColors.dividerColor
    val textColor = if (selected) panelColors.badgeContentColor else panelColors.supportingColor
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bgColor)
            .border(1.dp, borderColor, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        AppText(
            text = label,
            color = textColor,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
        )
    }
}

@Composable
private fun CommunityPackCard(
    pack: CommunityDanmakuPack,
    panelColors: DanmakuSettingsPanelSurfaceColors,
    onClick: () -> Unit,
) {
    val safetyLabel = resolveCommunitySafetyLabel(pack.safeLevel)
    AppSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.container(ContainerLevel.Card))
            .clickable(onClick = onClick),
        color = panelColors.itemColor,
        shape = AppShapes.container(ContainerLevel.Card),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppText(
                    text = pack.name,
                    color = panelColors.titleColor,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (safetyLabel != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    AppText(
                        text = safetyLabel,
                        color = panelColors.badgeContentColor,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(panelColors.badgeBackgroundColor)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            if (pack.description.isNotBlank()) {
                AppText(
                    text = pack.description,
                    color = panelColors.supportingColor,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppText(
                    text = stringResource(
                        R.string.vp_dm_community_counts_fmt,
                        pack.keywordCount,
                        pack.regexCount,
                        pack.userHashCount,
                    ),
                    color = panelColors.supportingColor,
                    style = MaterialTheme.typography.labelSmall,
                )
                AppText(
                    text = stringResource(R.string.vp_dm_community_usage_fmt, pack.usageCount),
                    color = panelColors.supportingColor,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            if (pack.tags.isNotEmpty()) {
                AppText(
                    text = pack.tags.take(4).joinToString(" · ") { "#$it" },
                    color = AppContentColors.accent(),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CommunityPackDetailDialog(
    pack: CommunityDanmakuPack,
    panelColors: DanmakuSettingsPanelSurfaceColors,
    onImport: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sampleLimit = 12
    val samples = remember(pack) {
        pack.filters.take(sampleLimit).map { entry ->
            when (entry.type) {
                1 -> "r=${entry.filter}"
                2 -> "u=${entry.filter}"
                else -> entry.filter
            }
        }
    }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(pack.name) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (pack.description.isNotBlank()) {
                    AppText(
                        text = pack.description,
                        color = panelColors.supportingColor,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                AppText(
                    text = stringResource(
                        R.string.vp_dm_community_counts_fmt,
                        pack.keywordCount,
                        pack.regexCount,
                        pack.userHashCount,
                    ),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                )
                if (pack.filters.size > MAX_COMMUNITY_PACK_RULES || pack.regexCount > 0) {
                    AppText(
                        text = stringResource(R.string.vp_dm_community_truncate_hint, MAX_COMMUNITY_PACK_RULES),
                        color = panelColors.supportingColor,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                AppHorizontalDivider(color = panelColors.dividerColor)
                AppText(
                    text = stringResource(R.string.vp_dm_community_preview_samples, samples.size),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                samples.forEach { sample ->
                    AppText(
                        text = sample,
                        color = panelColors.supportingColor,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        confirmButton = {
            AppDialogAction(onClick = onImport) {
                AppText(stringResource(R.string.vp_dm_community_import_action))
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
private fun resolveCommunitySafetyLabel(safeLevel: Int?): String? = when (safeLevel) {
    0 -> stringResource(R.string.vp_dm_community_safety_0)
    1 -> stringResource(R.string.vp_dm_community_safety_1)
    2 -> stringResource(R.string.vp_dm_community_safety_2)
    else -> null
}
