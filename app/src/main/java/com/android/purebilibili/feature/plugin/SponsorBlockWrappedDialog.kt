package com.android.purebilibili.feature.plugin

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.appVerticalScroll
import com.android.purebilibili.core.ui.resolveAppContentDialogLayoutPolicy
import com.android.purebilibili.data.model.response.SponsorCategory
import com.android.purebilibili.data.repository.SponsorBlockRepository
import com.android.purebilibili.data.repository.SponsorBlockWrapped
import com.android.purebilibili.data.repository.availableSponsorBlockWrappedYears
import com.android.purebilibili.data.repository.defaultSponsorBlockWrappedYear

internal fun formatSponsorBlockWrappedDuration(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) + 500L) / 1000L
    if (totalSeconds < 60L) return "${totalSeconds}s"
    val days = totalSeconds / 86_400L
    val hours = (totalSeconds % 86_400L) / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return when {
        days > 0L && hours > 0L -> "${days}d ${hours}h"
        days > 0L -> "${days}d"
        hours > 0L && minutes > 0L -> "${hours}h ${minutes}m"
        hours > 0L -> "${hours}h"
        minutes > 0L && seconds > 0L -> "${minutes}m ${seconds}s"
        else -> "${minutes}m"
    }
}

internal fun sponsorBlockWrappedVideoUrl(videoId: String): String? =
    if (WRAPPED_VIDEO_ID_REGEX.matches(videoId)) "https://www.bilibili.com/video/$videoId/" else null

private val WRAPPED_VIDEO_ID_REGEX = Regex("^(BV[0-9A-Za-z]{10}|av[0-9]+)$")

private sealed interface WrappedUiState {
    data object Loading : WrappedUiState
    data object InvalidUserId : WrappedUiState
    data object Unsupported : WrappedUiState
    data object RateLimited : WrappedUiState
    data class Error(val message: String) : WrappedUiState
    data class Ready(val data: SponsorBlockWrapped) : WrappedUiState
}

@Composable
internal fun SponsorBlockWrappedDialog(
    serverBaseUrl: String,
    userId: String,
    onDismiss: () -> Unit,
) {
    val years = remember { availableSponsorBlockWrappedYears() }
    var selectedYear by rememberSaveable { mutableIntStateOf(defaultSponsorBlockWrappedYear()) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var uiState by remember { mutableStateOf<WrappedUiState>(WrappedUiState.Loading) }

    LaunchedEffect(serverBaseUrl, userId, selectedYear, reloadNonce) {
        if (validateSponsorBlockUserId(userId) != null) {
            uiState = WrappedUiState.InvalidUserId
            return@LaunchedEffect
        }
        uiState = WrappedUiState.Loading
        val result = SponsorBlockRepository.getWrapped(
            baseUrl = serverBaseUrl,
            userId = userId,
            year = selectedYear,
        )
        uiState = result.fold(
            onSuccess = { WrappedUiState.Ready(it) },
            onFailure = { error ->
                val code = (error as? SponsorBlockRepository.SponsorBlockRequestException)?.statusCode
                when (code) {
                    404, 405 -> WrappedUiState.Unsupported
                    429, 503 -> WrappedUiState.RateLimited
                    else -> WrappedUiState.Error(error.message ?: "HTTP ${code ?: 0}")
                }
            },
        )
    }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        contentLayout = resolveAppContentDialogLayoutPolicy(),
        title = { AppText(stringResource(R.string.w15_sb_wrapped_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .appVerticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    years.forEach { year ->
                        val selected = year == selectedYear
                        AppTextButton(
                            onClick = { if (selectedYear != year) selectedYear = year },
                        ) {
                            AppText(
                                text = stringResource(R.string.w15_sb_wrapped_year_fmt, year),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) MaterialTheme.colorScheme.primary else AppContentColors.secondaryText(),
                            )
                        }
                    }
                }

                when (val state = uiState) {
                    WrappedUiState.Loading -> {
                        AppText(
                            text = stringResource(R.string.w15_sb_wrapped_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppContentColors.secondaryText(),
                            textAlign = TextAlign.Start,
                        )
                    }
                    WrappedUiState.InvalidUserId -> {
                        AppText(
                            text = stringResource(R.string.w15_sb_wrapped_invalid_uid),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Start,
                        )
                    }
                    WrappedUiState.Unsupported -> {
                        AppText(
                            text = stringResource(R.string.w15_sb_wrapped_unsupported),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppContentColors.secondaryText(),
                            textAlign = TextAlign.Start,
                        )
                    }
                    WrappedUiState.RateLimited -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppText(
                                text = stringResource(R.string.w15_sb_wrapped_rate_limited),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Start,
                            )
                            AppTextButton(onClick = { reloadNonce += 1 }) {
                                AppText(stringResource(R.string.w15_sb_wrapped_retry))
                            }
                        }
                    }
                    is WrappedUiState.Error -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppText(
                                text = stringResource(R.string.w15_sb_wrapped_load_failed, state.message),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Start,
                            )
                            AppTextButton(onClick = { reloadNonce += 1 }) {
                                AppText(stringResource(R.string.w15_sb_wrapped_retry))
                            }
                        }
                    }
                    is WrappedUiState.Ready -> {
                        SponsorBlockWrappedContent(state.data)
                    }
                }
            }
        },
        confirmButton = {
            AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.w15_close)) }
        },
    )
}

@Composable
private fun SponsorBlockWrappedContent(data: SponsorBlockWrapped) {
    if (data.submissions <= 0L) {
        AppText(
            text = stringResource(R.string.w15_sb_wrapped_empty, data.year),
            style = MaterialTheme.typography.bodyMedium,
            color = AppContentColors.secondaryText(),
            textAlign = TextAlign.Start,
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WrappedMetricTile(
                label = stringResource(R.string.w15_sb_wrapped_submissions),
                value = data.submissions.toString(),
                modifier = Modifier.weight(1f),
            )
            WrappedMetricTile(
                label = stringResource(R.string.w15_sb_wrapped_videos),
                value = data.videos.toString(),
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WrappedMetricTile(
                label = stringResource(R.string.w15_sb_wrapped_skips),
                value = data.skips.toString(),
                modifier = Modifier.weight(1f),
            )
            WrappedMetricTile(
                label = stringResource(R.string.w15_sb_wrapped_saved),
                value = formatSponsorBlockWrappedDuration(data.savedMs),
                modifier = Modifier.weight(1f),
            )
        }

        AppHorizontalDivider()
        WrappedMonthsSection(data)

        if (data.categories.isNotEmpty()) {
            AppHorizontalDivider()
            WrappedCategoriesSection(data)
        }

        data.fastest?.let { fastest ->
            AppHorizontalDivider()
            WrappedFastestSection(fastest.videoId, fastest.title, fastest.afterPublishMs)
        }

        if (data.topVideos.isNotEmpty()) {
            AppHorizontalDivider()
            WrappedTopVideosSection(data)
        }
    }
}

@Composable
private fun WrappedMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        AppText(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = AppContentColors.secondaryText(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        AppText(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun WrappedMonthsSection(data: SponsorBlockWrapped) {
    val maxMonth = data.months.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AppText(
            text = stringResource(R.string.w15_sb_wrapped_months),
            style = MaterialTheme.typography.labelMedium,
            color = AppContentColors.secondaryText(),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            data.months.forEachIndexed { index, value ->
                val fraction = if (value <= 0L) 0.08f else (value.toFloat() / maxMonth.toFloat()).coerceIn(0.14f, 1f)
                val barColor = if (value > 0L) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = "${index + 1}: $value" },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((36.dp * fraction))
                            .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                            .background(barColor),
                    )
                    AppText(
                        text = (index + 1).toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
            }
        }
        data.busiestDay?.let { busiest ->
            AppText(
                text = stringResource(R.string.w15_sb_wrapped_busiest_fmt, busiest.date, busiest.submissions),
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
                textAlign = TextAlign.Start,
            )
        }
        data.firstSubmission?.let { first ->
            AppText(
                text = stringResource(R.string.w15_sb_wrapped_first_fmt, first),
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
                textAlign = TextAlign.Start,
            )
        }
    }
}

@Composable
private fun WrappedCategoriesSection(data: SponsorBlockWrapped) {
    val total = data.categories.sumOf { it.segments }.coerceAtLeast(1L)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AppText(
            text = stringResource(R.string.w15_sb_wrapped_categories),
            style = MaterialTheme.typography.labelMedium,
            color = AppContentColors.secondaryText(),
        )
        data.categories.take(6).forEach { entry ->
            val ratio = (entry.segments.toFloat() / total.toFloat()).coerceIn(0.05f, 1f)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    AppText(
                        text = SponsorCategory.getCategoryName(entry.category),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    AppText(
                        text = entry.segments.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(ratio)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
            }
        }
    }
}

@Composable
private fun WrappedFastestSection(
    videoId: String,
    title: String?,
    afterPublishMs: Long,
) {
    val uriHandler = LocalUriHandler.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AppText(
            text = stringResource(R.string.w15_sb_wrapped_fastest),
            style = MaterialTheme.typography.labelMedium,
            color = AppContentColors.secondaryText(),
        )
        AppText(
            text = title ?: stringResource(R.string.w15_sb_wrapped_untitled),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Start,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppText(
                text = stringResource(
                    R.string.w15_sb_wrapped_fastest_fmt,
                    formatSponsorBlockWrappedDuration(afterPublishMs),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            sponsorBlockWrappedVideoUrl(videoId)?.let { url ->
                AppTextButton(onClick = { uriHandler.openUri(url) }) {
                    AppText(videoId, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun WrappedTopVideosSection(data: SponsorBlockWrapped) {
    val uriHandler = LocalUriHandler.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AppText(
            text = stringResource(R.string.w15_sb_wrapped_top_videos),
            style = MaterialTheme.typography.labelMedium,
            color = AppContentColors.secondaryText(),
        )
        data.topVideos.forEach { video ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                AppText(
                    text = video.title ?: stringResource(R.string.w15_sb_wrapped_untitled),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Start,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppText(
                        text = stringResource(R.string.w15_sb_wrapped_video_skips_fmt, video.skips),
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                    )
                    sponsorBlockWrappedVideoUrl(video.videoId)?.let { url ->
                        AppTextButton(onClick = { uriHandler.openUri(url) }) {
                            AppText(video.videoId, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}
