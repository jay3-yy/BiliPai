package com.android.purebilibili.feature.home

import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.store.RecommendationBlockField
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppStatusPillAction
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppTextField
import com.android.purebilibili.data.model.response.VideoItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal val RecommendationBlockField.actionLabel: Int
    get() = when (this) {
        RecommendationBlockField.TITLE -> R.string.rec_block_title
        RecommendationBlockField.UP_NAME -> R.string.rec_block_up
    }

internal val RecommendationBlockField.settingsLabel: Int
    get() = when (this) {
        RecommendationBlockField.TITLE -> R.string.rec_block_title_rules
        RecommendationBlockField.UP_NAME -> R.string.rec_block_up_rules
    }

internal fun RecommendationBlockField.prefill(video: VideoItem): String = when (this) {
    RecommendationBlockField.TITLE -> video.title
    RecommendationBlockField.UP_NAME -> video.owner.name
}.trim().replace('\r', ' ').replace('\n', ' ')

@Composable
internal fun RecommendationBlockPreference(field: RecommendationBlockField) {
    val context = LocalContext.current
    val snapshot by remember(context) { ContentFilterRules.observeSettings(context) }
        .collectAsStateWithLifecycle(initialValue = null)
    val rules = snapshot?.let { if (field == RecommendationBlockField.UP_NAME) it.upNameTerms else emptySet() }
    var initial by rememberSaveable(field) { mutableStateOf<String?>(null) }
    AppPreference(
        title = stringResource(field.settingsLabel),
        subtitle = stringResource(R.string.rec_block_manage_hint),
        value = rules?.let { stringResource(R.string.rec_block_count, it.size) },
        onClick = rules?.let { words ->
            { initial = words.sortedWith(String.CASE_INSENSITIVE_ORDER).joinToString("\n") }
        },
    )
    initial?.let { original ->
        RecommendationBlockEditor(field, original, quick = false) { initial = null }
    }
}

@Composable
internal fun RecommendationBlockEditor(
    field: RecommendationBlockField,
    initial: String,
    quick: Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by rememberSaveable(field, initial, quick) { mutableStateOf(initial) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val original = remember(initial, quick) { if (quick) emptySet() else initial.terms() }
    val desired = remember(text) { text.terms() }
    val valid = if (quick) desired.size == 1 else original != desired
    val dismiss = { if (!saving) onDismiss() }
    AppAlertDialog(
        onDismissRequest = dismiss,
        title = { AppText(stringResource(if (quick) field.actionLabel else field.settingsLabel)) },
        text = {
            AppTextField(
                value = text,
                onValueChange = { if (!saving) { text = it; failed = false } },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(if (field == RecommendationBlockField.TITLE)
                    R.string.rec_block_title_contains else R.string.rec_block_up_contains),
                singleLine = quick,
                minLines = if (quick) 1 else 3,
                maxLines = if (quick) 1 else 8,
                isError = failed,
                supportingText = {
                    AppText(stringResource(when {
                        failed -> R.string.w15_save_failed
                        !quick -> R.string.rec_block_lines
                        field == RecommendationBlockField.UP_NAME -> R.string.rec_block_up_hint
                        else -> R.string.rec_block_title_hint
                    }))
                },
            )
        },
        confirmButton = {
            AppTextButton(enabled = valid && !saving, onClick = {
                if (saving) return@AppTextButton
                saving = true
                scope.launch {
                    try {
                        val changed = if (quick && field == RecommendationBlockField.TITLE) {
                            ContentFilterRules.addVideoTitlePatternWord(context, desired.single())
                        } else {
                            ContentFilterRules.updateRecommendationBlocks(
                                context, field, added = desired - original, removed = original - desired,
                            )
                        }
                        val action = if (quick && changed) {
                            undoRecommendationBlock(context.applicationContext, field, desired.single())
                        } else null
                        AppStatusPillBus.showOrToast(context, when {
                            !changed -> R.string.rec_block_unchanged
                            quick -> R.string.rec_block_added
                            else -> R.string.rec_block_saved
                        }, action = action)
                        onDismiss()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        failed = true
                    } finally {
                        saving = false
                    }
                }
            }) {
                AppText(stringResource(if (quick) R.string.rec_block_confirm else R.string.w15_save))
            }
        },
        dismissButton = {
            AppTextButton(enabled = !saving, onClick = dismiss) { AppText(stringResource(R.string.common_cancel)) }
        },
    )
}

private fun String.terms() = lineSequence().map(String::trim).filter(String::isNotEmpty).toSet()

private fun undoRecommendationBlock(context: Context, field: RecommendationBlockField, word: String) =
    AppStatusPillAction(context.getString(R.string.w10b_undo)) {
        AppScope.mainScope.launch {
            try {
                if (field == RecommendationBlockField.TITLE) {
                    ContentFilterRules.removeVideoTitlePatternWord(context, word)
                } else {
                    ContentFilterRules.updateRecommendationBlocks(context, field, removed = setOf(word))
                }
                AppStatusPillBus.showOrToast(context, R.string.rec_block_undone)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                AppStatusPillBus.showOrToast(context, R.string.w15_save_failed)
            }
        }
    }
