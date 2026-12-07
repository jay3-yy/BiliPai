package com.android.purebilibili.feature.article

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import com.android.purebilibili.core.ui.rememberAppMoreIcon
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

@Composable
internal fun ArticleMoreMenu(
    articleId: Long,
    modifier: Modifier = Modifier,
    onOpenWeb: ((String) -> Unit)? = null,
    onReadingSettings: () -> Unit,
    onReadFromStart: () -> Unit,
    outlineEnabled: Boolean,
    onOpenOutline: () -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var expanded by remember(articleId) { mutableStateOf(false) }
    val url = "https://www.bilibili.com/read/cv$articleId"
    AppGlassMenuAnchor(modifier = modifier, onOpen = { expanded = true }) {
        AppIconButton(onClick = { expanded = true }) {
            AppIcon(rememberAppMoreIcon(), contentDescription = stringResource(R.string.w15_art_more_ops))
        }
        AppDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            AppDropdownMenuItem(text = { AppText(stringResource(R.string.w15_art_toc)) }, enabled = outlineEnabled, onClick = {
                expanded = false
                onOpenOutline()
            })
            AppDropdownMenuItem(text = { AppText(stringResource(R.string.w15_art_read_settings)) }, onClick = {
                expanded = false
                onReadingSettings()
            })
            AppDropdownMenuItem(text = { AppText(stringResource(R.string.w15_art_read_top)) }, onClick = {
                expanded = false
                onReadFromStart()
            })
            AppDropdownMenuItem(text = { AppText(stringResource(R.string.w15_copy_link)) }, onClick = {
                expanded = false
                (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                    .setPrimaryClip(ClipData.newPlainText(context.getString(R.string.w15_art_link_clip), url))
                Toast.makeText(context, context.getString(R.string.w15_copied_link), Toast.LENGTH_SHORT).show()
            })
            AppDropdownMenuItem(text = { AppText(stringResource(R.string.w15_open_in_browser)) }, onClick = {
                expanded = false
                try {
                    if (onOpenWeb != null) onOpenWeb(url) else uriHandler.openUri(url)
                } catch (_: IllegalArgumentException) {
                    Toast.makeText(context, context.getString(R.string.w15_no_browser), Toast.LENGTH_SHORT).show()
                } catch (_: android.content.ActivityNotFoundException) {
                    Toast.makeText(context, context.getString(R.string.w15_no_browser), Toast.LENGTH_SHORT).show()
                }
            })
        }
    }
}
