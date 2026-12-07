package com.android.purebilibili.feature.article

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

@Composable
internal fun ArticleReadingSettingsDialog(
    preferences: ArticleReadingPreferences,
    onChange: (ArticleReadingPreferences) -> Unit,
    onDismiss: () -> Unit,
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.w15_art_read_settings)) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                AppText(stringResource(R.string.w15_art_font_size))
                articleFontSizePresets.forEach { size ->
                    val selected = preferences.fontSizeSp == size
                    AppTextButton(
                        onClick = { onChange(preferences.copy(fontSizeSp = size)) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { this.selected = selected },
                    ) { AppText("${if (selected) "✓ " else ""}${size}sp", tapToCopyEnabled = false) }
                }
                AppText(stringResource(R.string.w15_art_line_height))
                articleLineSpacingPresets.forEach { spacing ->
                    val selected = preferences.lineSpacingPercent == spacing
                    val label = stringResource(when (spacing) { 115 -> R.string.w15_art_spacing_relaxed; 130 -> R.string.w15_art_spacing_loose; else -> R.string.w15_art_spacing_std })
                    AppTextButton(
                        onClick = { onChange(preferences.copy(lineSpacingPercent = spacing)) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { this.selected = selected },
                    ) { AppText("${if (selected) "✓ " else ""}$label", tapToCopyEnabled = false) }
                }
                AppText(stringResource(R.string.w15_art_preview_sample),
                    style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.withArticleReadingPreferences(preferences))
            }
        },
        dismissButton = {
            AppDialogAction(onClick = { onChange(ArticleReadingPreferences()) }) { AppText(stringResource(R.string.w15_restore_default), tapToCopyEnabled = false) }
        },
        confirmButton = { AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.w15_done), tapToCopyEnabled = false) } },
    )
}
