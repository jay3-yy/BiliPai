package com.android.purebilibili.feature.settings

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.store.COMMENT_BLOCK_LEVEL_MAX
import com.android.purebilibili.core.store.COMMENT_BLOCK_LEVEL_MIN
import com.android.purebilibili.core.store.COMMENT_BLOCK_LEVEL_OFF
import com.android.purebilibili.core.store.CommentBlockMentionMode
import com.android.purebilibili.core.store.CommentBlockRuleType
import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppStatusPillAction
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppChoiceOption
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppSingleChoicePreference
import com.android.purebilibili.core.ui.components.AppSingleChoicePresentation
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextField
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private val CommentBlockRuleType.titleRes: Int
    get() = when (this) {
        CommentBlockRuleType.AUTHOR -> R.string.comment_block_authors
        CommentBlockRuleType.NICKNAME -> R.string.comment_block_nicknames
        CommentBlockRuleType.EXACT_NICKNAME -> R.string.comment_block_exact_nicknames
        CommentBlockRuleType.KEYWORD -> R.string.comment_block_keywords
    }

private val CommentBlockRuleType.hintRes: Int
    get() = when (this) {
        CommentBlockRuleType.AUTHOR -> R.string.comment_block_author_hint
        CommentBlockRuleType.NICKNAME -> R.string.comment_block_nickname_hint
        CommentBlockRuleType.EXACT_NICKNAME -> R.string.comment_block_exact_nickname_hint
        CommentBlockRuleType.KEYWORD -> R.string.comment_block_keyword_hint
    }

@Composable
internal fun CommentBlockPreference() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snapshot by remember(context) { ContentFilterRules.observeSettings(context) }
        .collectAsStateWithLifecycle(initialValue = null)
    val rules = snapshot?.commentBlockRules
    var editingType by rememberSaveable { mutableStateOf<CommentBlockRuleType?>(null) }
    var originalText by rememberSaveable { mutableStateOf("") }

    AppSwitchPreference(
        title = stringResource(R.string.comment_block_title),
        subtitle = stringResource(R.string.comment_block_summary),
        checked = rules?.enabled ?: true,
        enabled = rules != null,
        icon = rememberSettingsSemanticIcon(SettingsIconRole.COMMENT_BLOCKED_KEYWORDS),
        onCheckedChange = { checked -> scope.launchCommentWrite(context) { ContentFilterRules.setCommentBlockEnabled(context, checked) } },
    )
    AppPreferenceDivider()
    AppSingleChoicePreference(
        title = stringResource(R.string.comment_block_mention_mode_title),
        subtitle = stringResource(R.string.comment_block_mention_mode_summary),
        selectedValue = rules?.mentionMode,
        options = CommentBlockMentionMode.entries.map { mode ->
            AppChoiceOption(
                value = mode,
                label = stringResource(mentionModeLabelRes(mode)),
                description = stringResource(mentionModeDescriptionRes(mode)),
            )
        },
        presentation = AppSingleChoicePresentation.WINDOW_POPUP,
        enabled = rules != null,
        onValueChange = { mode -> scope.launchCommentWrite(context) { ContentFilterRules.setCommentBlockMentionMode(context, mode) } },
    )
    AppPreferenceDivider()
    AppSingleChoicePreference(
        title = stringResource(R.string.comment_block_level_title),
        subtitle = stringResource(R.string.comment_block_level_summary),
        selectedValue = rules?.maxBlockedLevel,
        options = listOf(
            AppChoiceOption(
                value = COMMENT_BLOCK_LEVEL_OFF,
                label = stringResource(R.string.comment_block_level_off),
            )
        ) + (COMMENT_BLOCK_LEVEL_MIN..COMMENT_BLOCK_LEVEL_MAX).map { level ->
            AppChoiceOption(
                value = level,
                label = if (level == 0) {
                    stringResource(R.string.comment_block_level_zero)
                } else {
                    stringResource(R.string.comment_block_level_up_to, level)
                },
            )
        },
        presentation = AppSingleChoicePresentation.WINDOW_POPUP,
        enabled = rules != null,
        onValueChange = { level -> scope.launchCommentWrite(context) { ContentFilterRules.setCommentBlockMaxLevel(context, level) } },
    )
    AppPreferenceDivider()
    AppSwitchPreference(
        title = stringResource(R.string.comment_block_pure_emotion_only_title),
        subtitle = stringResource(R.string.comment_block_pure_emotion_only_summary),
        checked = rules?.pureEmotionOnly ?: false,
        enabled = rules != null,
        onCheckedChange = { checked ->
            scope.launchCommentWrite(context) { ContentFilterRules.setCommentBlockPureEmotionOnly(context, checked) }
        },
    )
    for (type in CommentBlockRuleType.entries) {
        AppPreferenceDivider()
        AppPreference(
            title = stringResource(type.titleRes),
            value = rules?.let { stringResource(R.string.comment_block_rule_count, it.entries(type).size) },
            onClick = rules?.let { current ->
                {
                    originalText = current.entries(type).sortedWith(String.CASE_INSENSITIVE_ORDER).joinToString("\n")
                    editingType = type
                }
            },
        )
    }

    editingType?.let { type ->
        CommentBlockRuleEditor(
            type = type,
            initialValue = originalText,
            onDismiss = { editingType = null },
            onSave = { desired ->
                val previous = originalText.lineSequence().filter(String::isNotBlank).toSet()
                scope.launchCommentWrite(context) {
                    ContentFilterRules.updateCommentBlockRules(
                        context, type, added = desired - previous, removed = previous - desired,
                    )
                    editingType = null
                }
            },
        )
    }
}

@StringRes
private fun mentionModeLabelRes(mode: CommentBlockMentionMode): Int = when (mode) {
    CommentBlockMentionMode.OFF -> R.string.comment_block_mention_mode_off
    CommentBlockMentionMode.PURE_ONLY -> R.string.comment_block_mention_mode_pure_only
    CommentBlockMentionMode.TWO_OR_MORE -> R.string.comment_block_mention_mode_two_or_more
    CommentBlockMentionMode.ANY -> R.string.comment_block_mention_mode_any
}

@StringRes
private fun mentionModeDescriptionRes(mode: CommentBlockMentionMode): Int = when (mode) {
    CommentBlockMentionMode.OFF -> R.string.comment_block_mention_mode_off_description
    CommentBlockMentionMode.PURE_ONLY -> R.string.comment_block_mention_mode_pure_only_description
    CommentBlockMentionMode.TWO_OR_MORE -> R.string.comment_block_mention_mode_two_or_more_description
    CommentBlockMentionMode.ANY -> R.string.comment_block_mention_mode_any_description
}

@Composable
internal fun CommentBlockRuleEditor(
    type: CommentBlockRuleType,
    initialValue: String,
    singleKeyword: Boolean = false,
    quickEditorTitleRes: Int? = null,
    quickEditorHintRes: Int? = null,
    onDismiss: () -> Unit,
    onSave: (Set<String>) -> Unit,
) {
    var value by rememberSaveable(type, initialValue) { mutableStateOf(initialValue) }
    val lines = value.lineSequence().map(String::trim).filter(String::isNotEmpty).toList()
    val valid = lines.all { type.key(it) != null } && (!singleKeyword || lines.size == 1)
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(quickEditorTitleRes ?: if (singleKeyword) R.string.comment_block_add_keyword else type.titleRes)) },
        text = {
            AppTextField(
                value = value,
                onValueChange = { value = it },
                singleLine = singleKeyword,
                minLines = if (singleKeyword) 1 else 3,
                maxLines = if (singleKeyword) 1 else 8,
                isError = type == CommentBlockRuleType.AUTHOR && !valid,
                supportingText = {
                    AppText(stringResource(when {
                        type == CommentBlockRuleType.AUTHOR && !valid -> R.string.comment_block_invalid_uid
                        quickEditorHintRes != null -> quickEditorHintRes
                        singleKeyword -> R.string.comment_block_quick_keyword_hint
                        else -> type.hintRes
                    }))
                },
            )
        },
        confirmButton = {
            AppDialogAction(enabled = valid, onClick = { onSave(lines.toSet()) }) {
                AppText(stringResource(R.string.w15_save))
            }
        },
        dismissButton = { AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.common_cancel)) } },
    )
}

internal fun addCommentBlockRuleWithUndo(context: Context, type: CommentBlockRuleType, value: String) {
    val appContext = context.applicationContext
    AppScope.mainScope.launchCommentWrite(appContext) {
        val edit = ContentFilterRules.addQuickCommentRule(appContext, type, value)
        AppStatusPillBus.showOrToast(
            context = appContext,
            resId = when {
                edit == null -> R.string.comment_block_already_added
                edit.enabled -> R.string.comment_block_added
                else -> R.string.comment_block_added_paused
            },
            action = if (edit != null) AppStatusPillAction(appContext.getString(R.string.w10b_undo)) {
                AppScope.mainScope.launchCommentWrite(appContext) {
                    if (ContentFilterRules.undoQuickCommentRule(appContext, edit)) {
                        AppStatusPillBus.showOrToast(appContext, R.string.comment_block_undone)
                    }
                }
            } else null,
        )
    }
}

private fun CoroutineScope.launchCommentWrite(context: Context, write: suspend () -> Unit) = launch {
    try {
        write()
    } catch (error: IOException) {
        AppStatusPillBus.showOrToast(context, R.string.w10b_save_failed_retry)
    }
}
