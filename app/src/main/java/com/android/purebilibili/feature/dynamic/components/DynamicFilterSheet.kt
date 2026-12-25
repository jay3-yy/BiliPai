package com.android.purebilibili.feature.dynamic.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.core.store.home.DynamicUpListSortMode
import com.android.purebilibili.data.model.response.RelationTagItem
import com.android.purebilibili.feature.dynamic.DynamicFeedFilterState
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun DynamicFilterSheet(
    filterState: DynamicFeedFilterState,
    followGroups: List<RelationTagItem>,
    isLoadingGroupMembers: Boolean,
    upListSortMode: DynamicUpListSortMode = DynamicUpListSortMode.UPDATES_FIRST,
    onUpListSortModeChange: (DynamicUpListSortMode) -> Unit = {},
    upListRedDotSink: Boolean = false,
    onUpListRedDotSinkChange: (Boolean) -> Unit = {},
    onFilterChange: (DynamicFeedFilterState) -> Unit,
    onSelectFollowGroup: (Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    AppModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppSpacingTokens.Large)
                .navigationBarsPadding()
                .padding(bottom = AppSpacingTokens.Large),
            verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Medium),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppText(
                    text = stringResource(R.string.w11_dynamic_filter),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = AppContentColors.primaryText(),
                )
                if (filterState.isActive) {
                    AppTextButton(
                        onClick = {
                            onSelectFollowGroup(null)
                            onFilterChange(DynamicFeedFilterState())
                        },
                    ) {
                        AppText(stringResource(R.string.w11_reset))
                    }
                }
            }

            AppText(
                text = "UP 主头像排序",
                style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                color = AppContentColors.secondaryText(),
            )
            com.android.purebilibili.core.ui.components.AppSwitchPreference(
                title = "消除红点后头像沉底",
                subtitle = "开启后消除未读红点时立刻重排沉底；关闭则保持原位，下次刷新再重排",
                checked = upListRedDotSink,
                onCheckedChange = onUpListRedDotSinkChange,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DynamicUpListSortMode.entries.forEach { mode ->
                    AppFilterChip(
                        selected = upListSortMode == mode,
                        onClick = { onUpListSortModeChange(mode) },
                        label = { AppText(mode.label) },
                    )
                }
            }
            AppText(
                text = upListSortMode.summary,
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
            AppHorizontalDivider()

            if (followGroups.isNotEmpty()) {
                AppText(
                    text = stringResource(if (isLoadingGroupMembers) R.string.w11_filter_follow_group_loading else R.string.w11_filter_follow_group),
                    style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                    color = AppContentColors.secondaryText(),
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AppFilterChip(
                        selected = filterState.selectedFollowGroupTagId == null,
                        onClick = { onSelectFollowGroup(null) },
                        label = { AppText(stringResource(R.string.w11_all_groups)) },
                    )
                    followGroups.forEach { tag ->
                        AppFilterChip(
                            selected = filterState.selectedFollowGroupTagId == tag.tagid,
                            onClick = {
                                val next = if (filterState.selectedFollowGroupTagId == tag.tagid) null else tag.tagid
                                onSelectFollowGroup(next)
                            },
                            label = { AppText(tag.name) },
                        )
                    }
                }
                AppHorizontalDivider()
            }

            AppText(
                text = stringResource(R.string.w11_block_dynamic_types),
                style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                color = AppContentColors.secondaryText(),
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppFilterChip(
                    selected = filterState.hideForward,
                    onClick = { onFilterChange(filterState.copy(hideForward = !filterState.hideForward)) },
                    label = { AppText(stringResource(R.string.w11_hide_forward)) },
                )
                AppFilterChip(
                    selected = filterState.hideLottery,
                    onClick = { onFilterChange(filterState.copy(hideLottery = !filterState.hideLottery)) },
                    label = { AppText(stringResource(R.string.w11_hide_lottery)) },
                )
                AppFilterChip(
                    selected = filterState.hideGoods,
                    onClick = { onFilterChange(filterState.copy(hideGoods = !filterState.hideGoods)) },
                    label = { AppText(stringResource(R.string.w11_hide_goods)) },
                )
                AppFilterChip(
                    selected = filterState.hideReserve,
                    onClick = { onFilterChange(filterState.copy(hideReserve = !filterState.hideReserve)) },
                    label = { AppText(stringResource(R.string.w11_hide_reserve)) },
                )
                AppFilterChip(
                    selected = filterState.hideArticle,
                    onClick = { onFilterChange(filterState.copy(hideArticle = !filterState.hideArticle)) },
                    label = { AppText(stringResource(R.string.w11_hide_article)) },
                )
                AppFilterChip(
                    selected = filterState.hideLiveRcmd,
                    onClick = { onFilterChange(filterState.copy(hideLiveRcmd = !filterState.hideLiveRcmd)) },
                    label = { AppText(stringResource(R.string.w11_hide_live_rcmd)) },
                )
                AppFilterChip(
                    selected = filterState.hideChargingExclusive,
                    onClick = { onFilterChange(filterState.copy(hideChargingExclusive = !filterState.hideChargingExclusive)) },
                    label = { AppText(stringResource(R.string.w11_hide_charging_exclusive)) },
                )
            }

            AppHorizontalDivider()

            AppText(
                text = stringResource(R.string.w11_filter_keyword_tip),
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
            Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
        }
    }
}
