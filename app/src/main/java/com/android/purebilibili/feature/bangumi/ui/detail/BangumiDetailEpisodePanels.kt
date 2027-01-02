package com.android.purebilibili.feature.bangumi.ui.detail

import com.android.purebilibili.feature.bangumi.matchesEpisodeId

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.theme.resolveAdaptivePrimaryAccentColors
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppInteractionColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppLazyRow as LazyRow
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.components.rememberContentImageDimFilter
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.BangumiEpisode
import com.android.purebilibili.data.model.response.BangumiSection
import com.android.purebilibili.data.model.response.SeasonInfo
import com.android.purebilibili.feature.bangumi.ui.list.BangumiBadge

@Composable
internal fun BangumiSeasonStrip(
    seasons: List<SeasonInfo>,
    currentSeasonId: Long,
    onSeasonClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (seasons.size <= 1) return
    val currentIndex = seasons.indexOfFirst { it.seasonId == currentSeasonId }.coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = currentIndex)
    LaunchedEffect(seasons, currentIndex) {
        listState.animateScrollToItem(currentIndex)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        AppText(
            text = stringResource(R.string.sm_bgm_related_seasons),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(seasons, key = { it.seasonId }, contentType = { "bangumi_season" }) { season ->
                val isCurrent = season.seasonId == currentSeasonId
                AppSurface(
                    onClick = { if (!isCurrent) onSeasonClick(season.seasonId) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { selected = isCurrent },
                    shape = AppShapes.container(ContainerLevel.Chip),
                    color = if (isCurrent) AppContentColors.accent() else MaterialTheme.colorScheme.surfaceVariant,
                    border = if (isCurrent) BorderStroke(1.dp, AppContentColors.accent()) else null,
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 180.dp)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        AppText(
                            text = season.seasonTitle.ifBlank { season.title },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isCurrent) AppContentColors.onAccent() else AppContentColors.primaryText(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun BangumiEpisodePanel(
    episodes: List<BangumiEpisode>,
    currentEpisodeId: Long,
    progressLookup: (BangumiEpisode) -> Float?,
    updateDescription: String,
    onEpisodeClick: (BangumiEpisode) -> Unit,
    onShowAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (episodes.isEmpty()) return
    val currentEpisode = episodes.firstOrNull { it.id == currentEpisodeId }
    val actionLabel = updateDescription.ifBlank { stringResource(R.string.sm_bgm_view_all) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.Top,
        ) {
            AppText(
                text = stringResource(R.string.sm_bgm_collection),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            if (currentEpisode != null) {
                Spacer(modifier = Modifier.width(8.dp))
                AppText(
                    text = stringResource(
                        R.string.sm_bgm_now_playing,
                        currentEpisode.longTitle.ifBlank { currentEpisode.title }
                            .ifBlank { currentEpisode.id.toString() },
                    ),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
        BangumiEpisodeRow(
            episodes = episodes,
            currentEpisodeId = currentEpisodeId,
            progressLookup = progressLookup,
            onEpisodeClick = onEpisodeClick,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            AppTextButton(
                onClick = onShowAll,
                modifier = Modifier.widthIn(max = 184.dp),
            ) {
                AppText(
                    text = actionLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun BangumiSectionPanel(
    sections: List<BangumiSection>,
    currentEpisodeId: Long,
    progressLookup: (BangumiEpisode) -> Float?,
    onEpisodeClick: (BangumiEpisode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val visibleSections = remember(sections) { sections.filter { !it.episodes.isNullOrEmpty() } }
    if (visibleSections.isEmpty()) return
    val sectionKeys = remember(visibleSections) {
        visibleSections.mapIndexed { index, section -> section.id.takeIf { it > 0L } ?: -(index + 1L) }
    }
    var selectedSectionIndex by remember(sectionKeys, currentEpisodeId) {
        mutableIntStateOf(
            visibleSections.indexOfFirst { section ->
                section.episodes.orEmpty().any { it.matchesEpisodeId(currentEpisodeId) }
            }.coerceAtLeast(0)
        )
    }
    val safeSelectedSectionIndex = selectedSectionIndex.coerceIn(0, visibleSections.lastIndex)
    val sectionListState = rememberLazyListState(initialFirstVisibleItemIndex = safeSelectedSectionIndex)
    LaunchedEffect(safeSelectedSectionIndex, visibleSections.size) {
        sectionListState.animateScrollToItem(safeSelectedSectionIndex)
    }
    val selectedSection = visibleSections[safeSelectedSectionIndex]

    Column(modifier = modifier.fillMaxWidth()) {
        LazyRow(
            state = sectionListState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(visibleSections, key = { index, _ -> sectionKeys[index] }) { index, section ->
                val isSelected = index == safeSelectedSectionIndex
                AppSurface(
                    onClick = { selectedSectionIndex = index },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { selected = isSelected },
                    shape = AppShapes.container(ContainerLevel.Chip),
                    color = if (isSelected) AppContentColors.accent() else MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 200.dp)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppText(
                            text = section.title.ifBlank { (index + 1).toString() },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) AppContentColors.onAccent() else AppContentColors.primaryText(),
                        )
                    }
                }
            }
        }
        BangumiEpisodeRow(
            episodes = selectedSection.episodes.orEmpty(),
            currentEpisodeId = currentEpisodeId,
            progressLookup = progressLookup,
            onEpisodeClick = onEpisodeClick,
            showCover = true,
        )
    }
}

@Composable
private fun BangumiEpisodeRow(
    episodes: List<BangumiEpisode>,
    currentEpisodeId: Long,
    progressLookup: (BangumiEpisode) -> Float?,
    onEpisodeClick: (BangumiEpisode) -> Unit,
    showCover: Boolean = false,
) {
    val currentIndex = episodes.indexOfFirst { it.matchesEpisodeId(currentEpisodeId) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = currentIndex.coerceAtLeast(0))
    LaunchedEffect(episodes, currentEpisodeId) {
        listState.animateScrollToItem(currentIndex.coerceAtLeast(0))
    }

    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(
            episodes,
            key = { index, ep -> ep.stableListKey(index) },
            contentType = { _, _ -> if (showCover) "bangumi_section_episode" else "bangumi_episode" },
        ) { _, episode ->
            BangumiEpisodeTile(
                episode = episode,
                isCurrent = episode.matchesEpisodeId(currentEpisodeId),
                progressFraction = progressLookup(episode),
                showCover = showCover,
                onClick = { onEpisodeClick(episode) },
            )
        }
    }
}

@Composable
private fun BangumiEpisodeTile(
    episode: BangumiEpisode,
    isCurrent: Boolean,
    progressFraction: Float?,
    showCover: Boolean,
    onClick: () -> Unit,
) {
    val selectedColors = AppInteractionColors.miuixContentSelection()
        ?: resolveAdaptivePrimaryAccentColors(MaterialTheme.colorScheme)
    val contentColor = if (isCurrent) selectedColors.contentColor else AppContentColors.primaryText()
    val secondaryColor = if (isCurrent) selectedColors.contentColor.copy(alpha = 0.8f) else AppContentColors.secondaryText()
    val containerColor = if (isCurrent) selectedColors.backgroundColor else MaterialTheme.colorScheme.surfaceVariant

    AppSurface(
        onClick = { if (!isCurrent) onClick() },
        modifier = Modifier
            .width(152.dp)
            .heightIn(min = if (showCover) 144.dp else 72.dp)
            .semantics { selected = isCurrent },
        shape = AppShapes.container(ContainerLevel.Card),
        color = containerColor,
        border = if (isCurrent) BorderStroke(1.dp, selectedColors.contentColor.copy(alpha = 0.45f)) else null,
    ) {
        Column {
            if (showCover) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                ) {
                    PageAwareAsyncImage(
                        colorFilter = rememberContentImageDimFilter(),
                        model = FormatUtils.fixImageUrl(episode.cover),
                        contentDescription = null,
                        modifier = Modifier.matchParentSize(),
                        contentScale = ContentScale.Crop,
                    )
                    if (episode.badge.isNotBlank()) {
                        BangumiBadge(
                            text = episode.badge,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp),
                        )
                    }
                    if (episode.duration > 0L) {
                        AppText(
                            text = FormatUtils.formatDuration((episode.duration / 1000L).toInt()),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(4.dp)
                                .clip(AppShapes.container(ContainerLevel.Tag))
                                .background(Color.Black.copy(alpha = 0.66f))
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    BangumiEpisodeProgress(
                        progressFraction = progressFraction,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isCurrent) {
                        AppIcon(
                            imageVector = Icons.Outlined.PlayArrow,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    AppText(
                        text = episode.title.ifBlank { episode.id.toString() },
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                        color = contentColor,
                    )
                    if (!showCover && episode.badge.isNotBlank()) {
                        BangumiBadge(text = episode.badge)
                    }
                }
                if (episode.longTitle.isNotBlank() && episode.longTitle != episode.title) {
                    AppText(
                        text = episode.longTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryColor,
                    )
                }
                if (!showCover) {
                    BangumiEpisodeProgress(progressFraction = progressFraction)
                }
            }
        }
    }
}

@Composable
private fun BangumiEpisodeProgress(
    progressFraction: Float?,
    modifier: Modifier = Modifier,
) {
    if (progressFraction == null || progressFraction <= 0f) return
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(2.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progressFraction.coerceIn(0f, 1f))
                .height(2.dp)
                .background(AppContentColors.accent()),
        )
    }
}
