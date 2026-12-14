package com.android.purebilibili.feature.dynamic.components

import com.android.purebilibili.app.StatusBarScrollableContent

import com.android.purebilibili.core.ui.components.appActionClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppLazyColumn
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.feature.dynamic.DYNAMIC_SEARCH_DIAG_TAG
import com.android.purebilibili.feature.dynamic.SidebarUser
import com.android.purebilibili.feature.dynamic.searchDynamicAuthors
import com.android.purebilibili.core.ui.AppDialogAction

@Composable
internal fun DynamicAuthorSearchDialog(
    users: List<SidebarUser>,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
    initialQuery: String = "",
    onAuthorSelected: (Long) -> Unit,
    onDismiss: () -> Unit,
    onComposed: () -> Unit = {},
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = { AppText(stringResource(R.string.w9u_dyn_author_search_title)) },
        text = {
            DynamicAuthorSearchContent(
                users = users,
                isLoading = isLoading,
                initialQuery = initialQuery,
                onAuthorSelected = onAuthorSelected,
                onComposed = onComposed,
            )
        },
        confirmButton = { AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.w9u_common_close)) } },
    )
}

@Composable
internal fun DynamicAuthorSearchContent(
    users: List<SidebarUser>,
    isLoading: Boolean,
    onAuthorSelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
    initialQuery: String = "",
    onComposed: () -> Unit = {},
) {
    // 玻璃面板的内容常驻在弹窗宿主组合中，rememberSaveable 会恢复上一次的空词/旧词，
    // 导致底栏预填永远不生效。用 remember(initialQuery) 让新关键词到达时必然重建输入框状态。
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    val matches = remember(users, query) { searchDynamicAuthors(users, query) }
    val listState = remember(query) { LazyListState() }
    LaunchedEffect(initialQuery, query, users.size, matches.size) {
        Logger.w(DYNAMIC_SEARCH_DIAG_TAG) {
            "stage=content, initialLen=${initialQuery.length}, qLen=${query.length}, " +
                "users=${users.size}, matches=${matches.size}"
        }
        onComposed()
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        com.android.purebilibili.core.ui.components.AppLiquidAwareSearchField(
            query = query,
            onQueryChange = { query = it },
            placeholder = stringResource(R.string.w9u_dyn_author_search_placeholder),
            compactHeight = 40.dp,
            inheritPopupGlass = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (isLoading) AppText(stringResource(R.string.w9u_dyn_author_search_loading))
        if (matches.isEmpty() && !isLoading) {
            AppText(
                stringResource(
                    if (query.isBlank()) R.string.w9u_dyn_author_search_empty_all
                    else R.string.w9u_dyn_author_search_empty_query
                )
            )
        }
        StatusBarScrollableContent(listState, overlay = true)
        AppLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
        ) {
            items(matches, key = { it.uid }) { user ->
                Row(
                    modifier = Modifier.fillMaxWidth().appActionClickable { onAuthorSelected(user.uid) }.padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PageAwareAsyncImage(model = user.face, contentDescription = null, modifier = Modifier.size(40.dp).clip(CircleShape))
                    AppText(text = user.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
