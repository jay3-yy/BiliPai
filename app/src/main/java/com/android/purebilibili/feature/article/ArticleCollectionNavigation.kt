package com.android.purebilibili.feature.article

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.data.model.response.ArticleCollectionData
import com.android.purebilibili.data.model.response.ArticleCollectionInfo
import com.android.purebilibili.data.model.response.ArticleCollectionItem
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

@Composable
internal fun ArticleCollectionNavigation(
    collection: ArticleCollectionInfo,
    currentArticleId: Long,
    result: Result<ArticleCollectionData>?,
    onRetry: () -> Unit,
    onArticleClick: (Long, String) -> Unit,
    onAdjacentArticleClick: (Long, String) -> Unit,
    onCollectionClick: ((Long, String, Long) -> Unit)?,
    onAuthorClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val data = result?.getOrNull()
    val neighbors = remember(data?.articles, currentArticleId) {
        resolveArticleCollectionNeighbors(data?.articles.orEmpty(), currentArticleId)
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ArticleCollectionEntry(
            collection = data?.list ?: collection,
            currentArticleId = currentArticleId,
            onArticleClick = onArticleClick,
            onCollectionClick = onCollectionClick,
            onAuthorClick = onAuthorClick,
        )
        when {
            result == null -> AppText(stringResource(R.string.w15_art_loading_neighbors), color = AppContentColors.secondaryText())
            result.isFailure -> {
                AppText(result.exceptionOrNull()?.message ?: stringResource(R.string.w15_art_neighbors_err), color = AppContentColors.secondaryText())
                AppTextButton(onClick = onRetry) { AppText(stringResource(R.string.w15_retry), tapToCopyEnabled = false) }
            }
            neighbors.position == null -> AppText(
                stringResource(if (neighbors.total == 0) R.string.w15_art_col_empty else R.string.w15_art_not_in_col),
                color = AppContentColors.secondaryText(),
            )
            else -> {
                AppText(stringResource(R.string.w15_art_pos_fmt, neighbors.position, neighbors.total), style = MaterialTheme.typography.labelMedium,
                    color = AppContentColors.secondaryText())
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    if (maxWidth >= 400.dp) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ArticleNeighborButton(stringResource(R.string.w15_art_prev), neighbors.previous, stringResource(R.string.w15_art_first), onAdjacentArticleClick, Modifier.weight(1f))
                            ArticleNeighborButton(stringResource(R.string.w15_art_next), neighbors.next, stringResource(R.string.w15_art_last), onAdjacentArticleClick, Modifier.weight(1f))
                        }
                    } else {
                        Column {
                            ArticleNeighborButton(stringResource(R.string.w15_art_prev), neighbors.previous, stringResource(R.string.w15_art_first), onAdjacentArticleClick)
                            ArticleNeighborButton(stringResource(R.string.w15_art_next), neighbors.next, stringResource(R.string.w15_art_last), onAdjacentArticleClick)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArticleNeighborButton(
    label: String,
    article: ArticleCollectionItem?,
    boundaryLabel: String,
    onArticleClick: (Long, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    AppTextButton(
        onClick = { article?.let { onArticleClick(it.id, it.title) } },
        enabled = article != null,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            AppText(label, style = MaterialTheme.typography.labelMedium, tapToCopyEnabled = false)
            AppText(article?.let { it.title.ifBlank { stringResource(R.string.w15_art_cv_fmt, it.id) } } ?: boundaryLabel,
                maxLines = 2, overflow = TextOverflow.Ellipsis, tapToCopyEnabled = false)
        }
    }
}
