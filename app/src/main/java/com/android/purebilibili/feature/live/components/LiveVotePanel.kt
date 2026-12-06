package com.android.purebilibili.feature.live.components

import com.android.purebilibili.app.rememberStatusBarLazyListState

import com.android.purebilibili.core.ui.AppContentColors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppLinearProgressIndicator
import com.android.purebilibili.data.repository.LiveVoteInfo
import com.android.purebilibili.data.repository.LiveVoteSnapshot
import kotlin.math.roundToInt
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

@Composable
fun LiveVotePanel(snapshot: LiveVoteSnapshot, modifier: Modifier = Modifier) {
    val votes = buildList {
        snapshot.current?.let(::add)
        addAll(snapshot.history.filterNot { history ->
            snapshot.current?.interactionId?.takeIf { it > 0L } == history.interactionId
        })
    }
    if (votes.isEmpty()) {
        Column(
            modifier = modifier.fillMaxSize().padding(AppSpacingTokens.ExtraLarge),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AppText(stringResource(R.string.w12_live_vote_empty), color = AppContentColors.secondaryText())
            AppText(
                stringResource(R.string.w12_live_vote_empty_hint),
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText()
            )
        }
        return
    }
    LazyColumn(
        state = rememberStatusBarLazyListState(overlay = true),
        modifier = modifier.fillMaxSize().padding(horizontal = AppSpacingTokens.Medium),
        verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Medium)
    ) {
        itemsIndexed(
            items = votes,
            key = { index, vote -> vote.interactionId.takeIf { it > 0L } ?: "vote-$index-${vote.question}" }
        ) { _, vote ->
            LiveVoteCard(vote)
        }
    }
}

@Composable
private fun LiveVoteCard(vote: LiveVoteInfo) {
    AppSurface(
        modifier = Modifier.fillMaxWidth(),
        color = AppSurfaceTokens.cardContainer(),
        shape = AppShapes.container(ContainerLevel.Card)
    ) {
        Column(
            modifier = Modifier.padding(AppSpacingTokens.Medium),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                AppText(vote.question, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                AppText(
                    if (vote.isActive) stringResource(R.string.w12_match_status_live) else vote.resultText.ifBlank { stringResource(R.string.w12_match_status_ended) },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (vote.isActive) AppContentColors.accent() else AppContentColors.secondaryText()
                )
            }
            vote.options.forEach { option ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppText(
                        option.description,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppContentColors.primaryText()
                    )
                    AppText(
                        "${(option.percent * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppContentColors.primaryText()
                    )
                }
                AppLinearProgressIndicator(
                    progress = { option.percent.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            val timing = when {
                vote.isActive && vote.remainingMillis > 0L -> stringResource(R.string.w12_live_vote_remaining_sec_fmt, vote.remainingMillis / 1000L)
                vote.endTimeText.isNotBlank() -> stringResource(R.string.w12_live_vote_ended_at_fmt, vote.endTimeText)
                else -> ""
            }
            if (timing.isNotBlank()) {
                AppText(timing, style = MaterialTheme.typography.bodySmall, color = AppContentColors.secondaryText())
            }
        }
    }
}
