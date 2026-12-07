@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.android.purebilibili.feature.article

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.ImmersiveAppScaffold
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.rememberAppMoreIcon
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.core.util.responsiveContentWidth
import com.android.purebilibili.data.model.response.ArticleCollectionInfo
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.ui.AppStatusPillBus

@Composable
internal fun ArticleCollectionScreen(
    collectionId: Long,
    initialTitle: String,
    onBack: () -> Unit,
    onUserClick: (Long) -> Unit,
    onArticleClick: (Long, String) -> Unit,
    onOpenWeb: (String) -> Unit,
    modifier: Modifier = Modifier,
    currentArticleId: Long = 0L,
) {
    val context = LocalContext.current
    var showMenu by remember(collectionId) { mutableStateOf(false) }
    var resolvedTitle by remember(collectionId, initialTitle) { mutableStateOf(initialTitle) }
    val url = "https://www.bilibili.com/read/mobile-readlist/rl$collectionId"
    val seed = remember(collectionId, initialTitle) { ArticleCollectionInfo(id = collectionId, name = initialTitle) }
    ImmersiveAppScaffold(
        modifier = modifier,
        topBar = {
            AppTopBar(
                title = resolvedTitle.ifBlank { stringResource(R.string.w15_art_col_title) },
                navigationIcon = { AppIconButton(onClick = onBack) { AppIcon(rememberAppBackIcon(), contentDescription = stringResource(R.string.w15_back)) } },
                actions = {
                    AppGlassMenuAnchor(onOpen = { showMenu = true }) {
                        AppIconButton(onClick = { showMenu = true }) { AppIcon(rememberAppMoreIcon(), contentDescription = stringResource(R.string.w15_art_more_col_ops)) }
                        AppDropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            AppDropdownMenuItem(text = { AppText(stringResource(R.string.w15_art_share_col)) }, onClick = {
                                showMenu = false
                                val share = Intent(Intent.ACTION_SEND).setType("text/plain")
                                    .putExtra(Intent.EXTRA_TEXT, "${resolvedTitle.ifBlank { context.getString(R.string.w15_art_col_title) }}\n$url")
                                context.startActivity(Intent.createChooser(share, context.getString(R.string.w15_art_share_col)))
                            })
                            AppDropdownMenuItem(text = { AppText(stringResource(R.string.w15_copy_link)) }, onClick = {
                                showMenu = false
                                (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                                    .setPrimaryClip(ClipData.newPlainText(context.getString(R.string.w15_art_col_link_clip), url))
                                AppStatusPillBus.showOrToast(context, context.getString(R.string.w15_copied_link))
                            })
                            AppDropdownMenuItem(text = { AppText(stringResource(R.string.w15_open_in_browser)) }, onClick = {
                                showMenu = false
                                onOpenWeb(url)
                            })
                        }
                    }
                },
            )
        },
    ) { padding ->
        com.android.purebilibili.core.ui.adaptive.AppHingeSafeContent(Modifier.fillMaxSize()) {
            ArticleCollectionContent(
                seed = seed,
                currentArticleId = currentArticleId,
                modifier = Modifier.fillMaxSize().padding(padding).responsiveContentWidth(),
                onAuthorClick = onUserClick,
                onTitleResolved = { resolvedTitle = it },
                onArticleClick = onArticleClick,
            )
        }
    }
}
