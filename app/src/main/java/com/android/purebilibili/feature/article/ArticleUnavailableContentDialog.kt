package com.android.purebilibili.feature.article

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.data.model.response.OpusLinkCard
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.ui.AppStatusPillBus

@Composable
internal fun ArticleUnavailableContentDialog(
    card: OpusLinkCard,
    onDismiss: () -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val contentId = remember(card.oid) { resolveArticleUnavailableContentId(card.oid) }
    val targets = remember(contentId) { resolveArticleUnavailableTargets(contentId.orEmpty()) }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = { AppText(stringResource(R.string.w15_content_expired)) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                card.title.takeIf { it.isNotBlank() && it != "内容已失效" }?.let { AppText(it) }
                AppText(
                    text = stringResource(
                        when {
                            contentId == null -> R.string.w15_art_no_content_id
                            targets.isEmpty() -> R.string.w15_art_unsupported_id
                            else -> R.string.w15_art_pick_open_type
                        }
                    ),
                    color = AppContentColors.secondaryText()
                )
                if (contentId != null) {
                    AppText(stringResource(R.string.w15_art_content_id_fmt, contentId))
                    targets.forEach { target ->
                        AppTextButton(onClick = { onDismiss(); onOpenUrl(target.url) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            AppText(target.label, tapToCopyEnabled = false)
                        }
                    }
                    AppTextButton(onClick = {
                        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                            .setPrimaryClip(ClipData.newPlainText(context.getString(R.string.w15_art_content_id_label), contentId))
                        AppStatusPillBus.showOrToast(context, context.getString(R.string.w15_art_content_id_copied))
                    }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { AppText(stringResource(R.string.w15_art_copy_id), tapToCopyEnabled = false) }
                }
            }
        },
        confirmButton = { AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.w15_close), tapToCopyEnabled = false) } },
    )
}
