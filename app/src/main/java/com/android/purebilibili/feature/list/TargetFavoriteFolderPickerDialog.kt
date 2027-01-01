package com.android.purebilibili.feature.list

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import com.android.purebilibili.core.ui.components.AppSingleChoiceRow
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.data.model.response.FavFolder

/**
 * 统一的目标收藏夹选择弹窗，供收藏页、收藏夹详情、稍后再看和点赞页共用。
 * 明确区分加载中与真实空态，避免只有默认收藏夹时永久显示「正在加载」。
 */
@Composable
internal fun TargetFavoriteFolderPickerDialog(
    title: String,
    folders: List<FavFolder>,
    isLoading: Boolean,
    selectedFolderId: Long?,
    onSelectFolderId: (Long) -> Unit,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit,
    confirmEnabled: Boolean = true,
    keySelector: (FavFolder) -> Long = { it.id },
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(title) },
        text = {
            when {
                isLoading && folders.isEmpty() -> {
                    AppText(
                        text = stringResource(R.string.pm_lst_loading_folders),
                        color = AppContentColors.secondaryText(),
                    )
                }
                folders.isEmpty() -> {
                    AppText(
                        text = stringResource(R.string.w13_no_target_folders),
                        color = AppContentColors.secondaryText(),
                    )
                }
                else -> {
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                        items(
                            items = folders,
                            key = keySelector,
                            contentType = { "target_favorite_folder" },
                        ) { folder ->
                            val folderId = keySelector(folder)
                            AppSingleChoiceRow(
                                selected = selectedFolderId == folderId,
                                onClick = { onSelectFolderId(folderId) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                AppText(folder.title, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            AppDialogAction(
                enabled = selectedFolderId != null && !isLoading && confirmEnabled,
                onClick = { selectedFolderId?.let(onConfirm) },
            ) {
                AppText(stringResource(R.string.common_confirm))
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(R.string.common_cancel))
            }
        },
    )
}
