package com.android.purebilibili.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.components.AppCheckbox
import com.android.purebilibili.core.ui.components.AppGlassMenu
import com.android.purebilibili.core.ui.components.AppGlassMenuPlacement
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.LocalAppGlassPanelDismissAction
import com.android.purebilibili.core.ui.components.appGlassMenuAvailable
import com.android.purebilibili.core.ui.components.appGlassMenuSource
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.core.ui.components.rememberAppGlassMenuSource
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString
import androidx.compose.ui.res.stringResource

internal const val HOME_FEED_SOURCES_SETTING_ID = "home.feed_sources"
internal val HOME_FEED_SOURCES_TITLE: String get() = localizedString(R.string.w16b_home_feed_sources, "首页推荐来源")

internal data class FeedSourceDialogItem(
    val source: SettingsManager.FeedSource,
    val selected: Boolean,
    val selectedIndex: Int,
    val orderNumber: Int?,
    val canUncheck: Boolean,
    val canMoveUp: Boolean,
    val canMoveDown: Boolean,
)

internal fun formatFeedSourcesSummary(sources: List<SettingsManager.FeedSource>): String =
    SettingsManager.normalizeFeedSources(sources).joinToString(" → ") { it.label }

internal fun localizedFeedSourcesSummary(
    context: android.content.Context,
    sources: List<SettingsManager.FeedSource>,
): String = SettingsManager.normalizeFeedSources(sources).joinToString(" → ") { source ->
    context.getString(
        when (source) {
            SettingsManager.FeedSource.WEB -> com.android.purebilibili.R.string.settings_feed_api_web
            SettingsManager.FeedSource.MOBILE -> com.android.purebilibili.R.string.settings_feed_api_mobile
            SettingsManager.FeedSource.DESKTOP -> com.android.purebilibili.R.string.settings_feed_api_desktop
        }
    )
}

internal fun formatFeedSourcesSubtitle(sources: List<SettingsManager.FeedSource>): String {
    val normalized = SettingsManager.normalizeFeedSources(sources)
    return if (normalized.size == 1) {
        normalized.single().description
    } else {
        localizedString(R.string.w16b_feed_src_summary_fmt, "${formatFeedSourcesSummary(normalized)}（按勾选顺序交错混排）", formatFeedSourcesSummary(normalized))
    }
}

internal fun toggleFeedSourceInDraft(
    draft: List<SettingsManager.FeedSource>,
    target: SettingsManager.FeedSource,
): List<SettingsManager.FeedSource> {
    val normalized = SettingsManager.normalizeFeedSources(draft)
    return if (target in normalized) {
        if (normalized.size <= 1) normalized else normalized.filterNot { it == target }
    } else {
        normalized + target
    }
}

internal fun moveFeedSourceInDraft(
    draft: List<SettingsManager.FeedSource>,
    index: Int,
    delta: Int,
): List<SettingsManager.FeedSource> {
    val normalized = SettingsManager.normalizeFeedSources(draft)
    val targetIndex = index + delta
    if (index !in normalized.indices || targetIndex !in normalized.indices || delta == 0) {
        return normalized
    }
    return normalized.toMutableList().apply {
        val current = this[index]
        this[index] = this[targetIndex]
        this[targetIndex] = current
    }
}

internal fun buildFeedSourceDialogItems(
    draft: List<SettingsManager.FeedSource>,
): List<FeedSourceDialogItem> {
    val normalized = SettingsManager.normalizeFeedSources(draft)
    val selectedItems = normalized.mapIndexed { index, source ->
        FeedSourceDialogItem(
            source = source,
            selected = true,
            selectedIndex = index,
            orderNumber = index + 1,
            canUncheck = normalized.size > 1,
            canMoveUp = index > 0,
            canMoveDown = index < normalized.lastIndex,
        )
    }
    val unselectedItems = SettingsManager.FeedSource.entries
        .filterNot { it in normalized }
        .map { source ->
            FeedSourceDialogItem(
                source = source,
                selected = false,
                selectedIndex = -1,
                orderNumber = null,
                canUncheck = true,
                canMoveUp = false,
                canMoveDown = false,
            )
        }
    return selectedItems + unselectedItems
}

/** 首页推荐来源多选排序入口：玻璃宿主由 AppGlassMenu 渲染，非玻璃退回原生 AppAlertDialog。 */
@Composable
internal fun FeedSourcePreference(
    feedSources: List<SettingsManager.FeedSource>,
    onFeedSourcesChange: (List<SettingsManager.FeedSource>) -> Unit,
    icon: ImageVector,
    iconTint: Color,
) {
    val normalizedSources = remember(feedSources) { SettingsManager.normalizeFeedSources(feedSources) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var draftKeys by rememberSaveable {
        mutableStateOf(normalizedSources.map { it.storageKey })
    }
    val draftSources = remember(draftKeys) {
        draftKeys.mapNotNull(SettingsManager.FeedSource::fromStorageKey)
            .let(SettingsManager::normalizeFeedSources)
    }
    val openEditor = {
        draftKeys = normalizedSources.map { it.storageKey }
        expanded = true
    }
    val dismiss = { expanded = false }

    val focus by SettingsSearchFocusController.request.collectAsStateWithLifecycle()
    LaunchedEffect(focus?.token) {
        if (focus?.settingId == HOME_FEED_SOURCES_SETTING_ID) {
            openEditor()
        }
    }

    val popupSource = rememberAppGlassMenuSource()
    val glassAvailable = appGlassMenuAvailable()
    val summaryLabel = remember(normalizedSources) { formatFeedSourcesSummary(normalizedSources) }
    val subtitle = remember(normalizedSources) { formatFeedSourcesSubtitle(normalizedSources) }

    SettingsItemAnchor(HOME_FEED_SOURCES_SETTING_ID) {
        AppPreference(
            icon = icon,
            iconTint = iconTint,
            title = HOME_FEED_SOURCES_TITLE,
            subtitle = subtitle,
            value = summaryLabel.takeUnless { glassAvailable },
            showChevron = !glassAvailable,
            onClick = openEditor,
            trailingContent = if (glassAvailable) {
                {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 160.dp)
                            .appGlassMenuSource(popupSource, onOpen = openEditor),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AppText(
                            text = summaryLabel,
                            color = AppContentColors.secondaryText(),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        AppIcon(
                            Icons.AutoMirrored.Filled.ArrowForwardIos,
                            contentDescription = null,
                            tint = AppContentColors.secondaryText().copy(alpha = 0.72f),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            } else {
                null
            },
        )
    }

    val scrollState = rememberScrollState()
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.6f).dp
    val updateDraft: (List<SettingsManager.FeedSource>) -> Unit = { next ->
        draftKeys = SettingsManager.normalizeFeedSources(next).map { it.storageKey }
    }
    val confirmSelection = {
        onFeedSourcesChange(draftSources)
        dismiss()
    }

    val glassHandled = AppGlassMenu(
        expanded = expanded,
        onDismissRequest = dismiss,
        title = HOME_FEED_SOURCES_TITLE,
        placement = AppGlassMenuPlacement.ANCHOR_END,
        source = popupSource,
        minWidth = 290.dp,
        maxWidth = 420.dp,
        maxHeight = maxHeight,
        scrollState = scrollState,
        interactiveContent = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    if (scrollState.canScrollForward && size.height > 0f) {
                        val fadeHeight = 24.dp.toPx().coerceAtMost(size.height)
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.Black, Color.Transparent),
                                startY = size.height - fadeHeight,
                                endY = size.height,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                }
                .verticalScroll(scrollState),
        ) {
            AppText(
                text = HOME_FEED_SOURCES_TITLE,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            )
            FeedSourceOrderList(
                draft = draftSources,
                onDraftChange = updateDraft,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            val panelDismissAction = LocalAppGlassPanelDismissAction.current
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                AppTextButton(
                    onClick = {
                        panelDismissAction?.invoke { dismiss() } ?: dismiss()
                    }
                ) { AppText(stringResource(R.string.w11_cancel)) }
                AppTextButton(
                    onClick = {
                        panelDismissAction?.invoke { confirmSelection() } ?: confirmSelection()
                    }
                ) { AppText(stringResource(R.string.w13_ok)) }
            }
        }
    }

    if (expanded && !glassHandled) {
        AppAlertDialog(
            onDismissRequest = dismiss,
            title = { AppText(HOME_FEED_SOURCES_TITLE) },
            text = {
                FeedSourceOrderList(
                    draft = draftSources,
                    onDraftChange = updateDraft,
                    modifier = Modifier
                        .heightIn(max = maxHeight)
                        .verticalScroll(scrollState),
                )
            },
            dismissButton = { AppDialogAction(onClick = dismiss) { AppText(localizedString(R.string.w11_cancel, "取消")) } },
            confirmButton = { AppDialogAction(onClick = confirmSelection) { AppText(localizedString(R.string.w13_ok, "确定")) } },
        )
    }
}

@Composable
private fun FeedSourceOrderList(
    draft: List<SettingsManager.FeedSource>,
    onDraftChange: (List<SettingsManager.FeedSource>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = remember(draft) { buildFeedSourceDialogItems(draft) }
    Column(modifier = modifier.fillMaxWidth()) {
        AppText(
            text = localizedString(R.string.w16b_feed_src_hint, "可多选并调整顺序，勾选顺序决定每轮交错拉取的先后，至少保留 1 项。"),
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText(),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        items.forEachIndexed { index, item ->
            val canToggle = !item.selected || item.canUncheck
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = canToggle, role = Role.Checkbox) {
                        onDraftChange(toggleFeedSourceInDraft(draft, item.source))
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppCheckbox(
                    checked = item.selected,
                    enabled = canToggle,
                    onCheckedChange = null,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    val title = if (item.orderNumber != null) {
                        "${item.orderNumber}. ${item.source.label}"
                    } else {
                        item.source.label
                    }
                    AppText(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (item.selected) FontWeight.Medium else FontWeight.Normal,
                        color = AppContentColors.primaryText(),
                    )
                    AppText(
                        text = item.source.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                if (item.selected && draft.size > 1) {
                    AppIconButton(
                        enabled = item.canMoveUp,
                        onClick = { onDraftChange(moveFeedSourceInDraft(draft, item.selectedIndex, -1)) },
                    ) {
                        AppIcon(
                            Icons.Default.KeyboardArrowUp,
                            contentDescription = stringResource(R.string.w16b_move_up_fmt, item.source.label),
                        )
                    }
                    AppIconButton(
                        enabled = item.canMoveDown,
                        onClick = { onDraftChange(moveFeedSourceInDraft(draft, item.selectedIndex, 1)) },
                    ) {
                        AppIcon(
                            Icons.Default.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.w16b_move_down_fmt, item.source.label),
                        )
                    }
                }
            }
            if (index < items.lastIndex) {
                AppPreferenceDivider(startIndent = 0.dp)
            }
        }
    }
}
