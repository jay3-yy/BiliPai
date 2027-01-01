package com.android.purebilibili.feature.list

import androidx.compose.runtime.Composable
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppWindowAction
import com.android.purebilibili.core.ui.components.AppWindowActionMenu
import com.android.purebilibili.data.model.response.FavFolder
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString

@Composable
internal fun FavoriteFolderOverviewMenu(
    busy: Boolean,
    canSelect: Boolean,
    canRandomBrowse: Boolean = false,
    onRandomBrowse: (() -> Unit)? = null,
    onOpenMealtimeGacha: (() -> Unit)? = null,
    canOpenMealtimeGacha: Boolean = false,
    onChooseWatchLater: (() -> Unit)? = null,
    onOpenAiAnalysis: (() -> Unit)? = null,
    onCreate: () -> Unit,
    onSelect: () -> Unit,
    content: @Composable () -> Unit,
) {
    AppWindowActionMenu(
        enabled = !busy,
        groups = listOf(buildList {
            if (onOpenAiAnalysis != null) {
                add(AppWindowAction(label = "AI 解读公开收藏夹", onClick = onOpenAiAnalysis))
            }
            if (onOpenMealtimeGacha != null) {
                add(
                    AppWindowAction(
                        label = stringResource(R.string.pm_lst_blind_box),
                        enabled = canOpenMealtimeGacha,
                        onClick = onOpenMealtimeGacha,
                    )
                )
            }
            if (onRandomBrowse != null) {
                add(AppWindowAction(label = stringResource(R.string.w13_random_browse_all), enabled = canRandomBrowse, onClick = onRandomBrowse))
            }
            if (onChooseWatchLater != null) {
                add(AppWindowAction(label = stringResource(R.string.w13_wl_dest_title), onClick = onChooseWatchLater))
            }
            add(AppWindowAction(label = stringResource(R.string.w13_new_folder), onClick = onCreate))
            add(AppWindowAction(label = stringResource(R.string.w13_multi_select_manage), enabled = canSelect, onClick = onSelect))
        }),
        content = content,
    )
}

@Composable
internal fun FavoriteFolderBatchActions(
    folders: List<FavFolder>,
    selectedIds: Set<Long>,
    permissions: FavoriteFolderBatchPermissions,
    busy: Boolean,
    onSelectionChange: (Set<Long>) -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit,
    onClean: () -> Unit,
) {
    val visibleIds = folders.mapTo(linkedSetOf(), ::resolveFavoriteFolderMediaId)
    val allSelected = visibleIds.isNotEmpty() && selectedIds.containsAll(visibleIds)
    AppTextButton(enabled = !busy && visibleIds.isNotEmpty(), onClick = {
        onSelectionChange(if (allSelected) selectedIds - visibleIds else selectedIds + visibleIds)
    }) { AppText(stringResource(if (allSelected) R.string.w13_deselect_all else R.string.w13_select_all)) }
    // Management actions only appear after an explicit folder selection.
    if (selectedIds.isNotEmpty()) {
        AppTextButton(enabled = !busy && permissions.canDelete, onClick = onDelete) {
            AppText(stringResource(R.string.w13_delete_folder))
        }
        AppTextButton(enabled = !busy && permissions.canShare, onClick = onShare) {
            AppText(stringResource(R.string.w13_share_folder))
        }
        AppTextButton(enabled = !busy && permissions.canClean, onClick = onClean) {
            AppText(stringResource(R.string.w13_clean_invalid))
        }
    }
}

internal fun favoriteDetailManagementActions(
    canCopy: Boolean,
    canManage: Boolean,
    canShare: Boolean,
    hasItems: Boolean,
    busy: Boolean,
    onShare: () -> Unit,
    onSelect: () -> Unit,
): List<AppWindowAction> = buildList {
    add(AppWindowAction(
        label = localizedString(R.string.w13_share_to_dynamic, "分享至动态"),
        enabled = canShare && !busy,
        onClick = onShare,
    ))
    if (canCopy) {
        add(AppWindowAction(
            label = if (canManage) localizedString(R.string.w13_batch_remove_fav, "批量取消收藏/移除收藏") else localizedString(R.string.w13_batch_copy, "多选/批量复制"),
            enabled = hasItems && !busy,
            onClick = onSelect,
        ))
    }
}
