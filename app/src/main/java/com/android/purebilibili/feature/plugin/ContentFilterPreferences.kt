package com.android.purebilibili.feature.plugin

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.store.ContentFilterScope
import com.android.purebilibili.core.store.ContentFilterSnapshot
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.core.store.LiveBlockField
import com.android.purebilibili.core.store.RecommendationBlockField
import com.android.purebilibili.feature.home.RecommendationBlockPreference
import com.android.purebilibili.feature.live.LiveBlockPreference
import com.android.purebilibili.feature.settings.SettingsIconRole
import com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon
import kotlinx.coroutines.launch
import com.android.purebilibili.core.ui.AppDialogAction

@Composable
internal fun SharedContentFilterPreferences() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rules by remember(context) { ContentFilterRules.observeSettings(context) }
        .collectAsStateWithLifecycle<ContentFilterSnapshot?>(initialValue = null)
    var editing by rememberSaveable { mutableStateOf(false) }
    var text by rememberSaveable { mutableStateOf("") }
    var video by rememberSaveable { mutableStateOf(false) }
    var comment by rememberSaveable { mutableStateOf(true) }
    var danmaku by rememberSaveable { mutableStateOf(false) }
    var dynamic by rememberSaveable { mutableStateOf(false) }
    var editor by rememberSaveable { mutableStateOf<String?>(null) }
    AppPreference(
        title = stringResource(R.string.w15_cf_shared_kw),
        subtitle = stringResource(R.string.w15_cf_shared_kw_sub),
        value = rules?.let { stringResource(R.string.w15_ad_count_items_fmt, it.keywords.size) } ?: stringResource(R.string.w15_loading),
        icon = rememberSettingsSemanticIcon(SettingsIconRole.COMMENT_BLOCKED_KEYWORDS),
        onClick = rules?.let { current -> {
            text = current.keywords.joinToString("\n")
            video = ContentFilterScope.VIDEO in current.scopes
            comment = ContentFilterScope.COMMENT in current.scopes
            danmaku = ContentFilterScope.DANMAKU in current.scopes
            dynamic = ContentFilterScope.DYNAMIC in current.scopes
            editing = true
        } },
    )
    val legacyAdKeywords = rules?.adVideoKeywords?.filter { it.isNotBlank() }.orEmpty()
    if (legacyAdKeywords.isNotEmpty()) {
        LegacyPreferenceEntry(
            title = stringResource(R.string.w15_cf_legacy_ad_kw),
            subtitle = stringResource(R.string.w15_cf_legacy_ad_desc),
            value = legacyAdKeywords.size,
            icon = rememberSettingsSemanticIcon(SettingsIconRole.BUILD_SOURCE),
            enabled = true,
            onClick = {
                text = legacyAdKeywords.joinToString("\n")
                editor = "ad"
            },
        )
    }
    val legacyDanmakuKeywords = rules?.legacyDanmakuKeywords?.filter { it.isNotBlank() }.orEmpty()
    if (legacyDanmakuKeywords.isNotEmpty()) {
        LegacyPreferenceEntry(
            title = stringResource(R.string.w15_cf_legacy_dm_kw),
            subtitle = stringResource(R.string.w15_cf_legacy_dm_desc),
            value = legacyDanmakuKeywords.size,
            icon = rememberSettingsSemanticIcon(SettingsIconRole.PIP_DANMAKU),
            enabled = true,
            onClick = {
                text = legacyDanmakuKeywords.joinToString("\n")
                editor = "danmaku"
            },
        )
    }
    LegacyPreferenceEntry(
        title = stringResource(R.string.w15_cf_legacy_video_regex),
        subtitle = stringResource(R.string.w15_cf_legacy_video_desc),
        value = rules?.videoTitlePattern?.lineSequence()?.map(String::trim)?.filter(String::isNotEmpty)?.count(),
        icon = rememberSettingsSemanticIcon(SettingsIconRole.BUILD_SOURCE),
        enabled = rules != null,
        onClick = {
            text = rules!!.videoTitlePattern
            editor = "video"
        },
    )
    RecommendationBlockPreference(RecommendationBlockField.UP_NAME)
    LiveBlockPreference(LiveBlockField.TITLE)
    LiveBlockPreference(LiveBlockField.UP_NAME)
    LiveBlockPreference(LiveBlockField.AREA)
    AppSwitchPreference(
        title = stringResource(R.string.live_block_area_recommend_only),
        subtitle = stringResource(R.string.live_block_area_recommend_only_desc),
        checked = rules?.liveAreaBlocksRecommendOnly ?: true,
        enabled = rules != null,
        onCheckedChange = { enabled ->
            scope.launch {
                ContentFilterRules.saveLiveAreaBlocksRecommendOnly(context, enabled)
            }
        },
    )
    LegacyContentKeywordEditorDialog(
        editor = editor,
        text = text,
        onTextChange = { text = it },
        onDismiss = { editor = null },
    )
    if (editing) AppAlertDialog(
        onDismissRequest = { editing = false },
        title = { AppText(stringResource(R.string.w15_cf_shared_kw)) },
        text = {
            Column {
                AppText(stringResource(R.string.w15_cf_shared_kw_desc))
                AppTextField(value = text, onValueChange = { text = it }, label = stringResource(R.string.w15_cf_kw_label),
                    singleLine = false, minLines = 3, maxLines = 5)
                AppSwitchPreference(title = stringResource(R.string.w15_cf_scope_video), checked = video, onCheckedChange = { video = it },
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.PLAYBACK))
                AppSwitchPreference(title = stringResource(R.string.w15_cf_scope_comment), checked = comment, onCheckedChange = { comment = it },
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.INTERACTION_COMMENT))
                AppSwitchPreference(title = stringResource(R.string.w15_cf_scope_danmaku), checked = danmaku, onCheckedChange = { danmaku = it },
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.PIP_DANMAKU))
                AppSwitchPreference(title = stringResource(R.string.w15_cf_scope_dynamic), checked = dynamic, onCheckedChange = { dynamic = it },
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.DYNAMIC_PREVIEW_TEXT))
            }
        },
        confirmButton = { AppDialogAction(onClick = {
            scope.launch {
                ContentFilterRules.save(context, text, buildSet {
                    if (video) add(ContentFilterScope.VIDEO)
                    if (comment) add(ContentFilterScope.COMMENT)
                    if (danmaku) add(ContentFilterScope.DANMAKU)
                    if (dynamic) add(ContentFilterScope.DYNAMIC)
                })
                editing = false
            }
        }, enabled = video || comment || danmaku || dynamic || text.isBlank()) { AppText(stringResource(R.string.w15_save)) } },
        dismissButton = { AppDialogAction(onClick = { editing = false }) { AppText(stringResource(R.string.w15_cancel)) } },
    )
}

@Composable
internal fun RepeatedReplyFilterPreference() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rules by remember(context) { ContentFilterRules.observeSettings(context) }
        .collectAsStateWithLifecycle<ContentFilterSnapshot?>(initialValue = null)
    AppSwitchPreference(
        title = stringResource(R.string.repeated_reply_filter_title),
        subtitle = stringResource(R.string.repeated_reply_filter_description),
        checked = rules?.filterRepeatedReplies == true,
        enabled = rules != null,
        onCheckedChange = { enabled ->
            scope.launch { ContentFilterRules.saveRepeatedReplyFilter(context, enabled) }
        },
        icon = rememberSettingsSemanticIcon(SettingsIconRole.REPEATED_COMMENT_FILTER),
    )
}

@Composable
internal fun SharedBlockedUsersPreference() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember(context) { com.android.purebilibili.data.repository.BlockedUpRepository.getInstance(context) }
    val users by remember(repository) { repository.getAllBlockedUps() }
        .collectAsStateWithLifecycle<List<com.android.purebilibili.core.database.entity.BlockedUp>?>(initialValue = null)
    var editing by rememberSaveable { mutableStateOf(false) }
    var text by rememberSaveable { mutableStateOf("") }
    val lines = remember(text) { text.lineSequence().map(String::trim).filter(String::isNotEmpty).toList() }
    val valid = lines.all { it.toLongOrNull()?.let { mid -> mid > 0L } == true }
    AppPreference(
        title = stringResource(R.string.w15_cf_user_blacklist), subtitle = stringResource(R.string.w15_cf_user_blacklist_sub),
        value = users?.let { stringResource(R.string.w15_ad_count_items_fmt, it.size) } ?: stringResource(R.string.w15_loading),
        icon = rememberSettingsSemanticIcon(SettingsIconRole.BLOCKED_LIST),
        onClick = users?.let { current -> {
            text = current.joinToString("\n") { it.mid.toString() }
            editing = true
        } },
    )
    if (editing) AppAlertDialog(
        onDismissRequest = { editing = false },
        title = { AppText(stringResource(R.string.w15_cf_user_blacklist)) },
        text = { Column {
            AppText(stringResource(R.string.w15_cf_user_blacklist_desc))
            AppTextField(value = text, onValueChange = { text = it }, singleLine = false, minLines = 3, maxLines = 8,
                isError = !valid, supportingText = { if (!valid) AppText(stringResource(R.string.w15_cf_invalid_uid)) })
        } },
        confirmButton = { AppDialogAction(enabled = valid, onClick = {
            scope.launch {
                val wanted = lines.map(String::toLong).toSet()
                repository.replaceLocalBlockedUserIds(wanted)
                editing = false
            }
        }) { AppText(stringResource(R.string.w15_save)) } },
        dismissButton = { AppDialogAction(onClick = { editing = false }) { AppText(stringResource(R.string.w15_cancel)) } },
    )
}

@Composable
private fun LegacyPreferenceEntry(
    title: String,
    subtitle: String,
    value: Int?,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    AppPreference(
        title = title,
        subtitle = subtitle,
        value = value?.let { stringResource(R.string.w15_ad_count_items_fmt, it) }
            ?: stringResource(R.string.w15_loading),
        icon = icon,
        onClick = onClick.takeIf { enabled },
    )
}

@Composable
private fun LegacyContentKeywordEditorDialog(
    editor: String?,
    text: String,
    onTextChange: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val regexError = remember(text, editor) {
        if (editor != "video") null else try {
            com.android.purebilibili.core.store.compileContentTitlePattern(text)
            null
        } catch (_: IllegalArgumentException) { context.getString(R.string.w15_bad_regex_fix) }
    }
    if (editor != null) AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(when (editor) {
            "video" -> stringResource(R.string.w15_cf_legacy_video_regex)
            "danmaku" -> stringResource(R.string.w15_cf_legacy_dm_kw)
            else -> stringResource(R.string.w15_cf_legacy_title_kw)
        }) },
        text = {
            Column {
                AppText(stringResource(if (editor == "video") R.string.w15_cf_legacy_video_desc else if (editor == "danmaku") R.string.w15_cf_legacy_dm_desc else R.string.w15_cf_legacy_ad_desc))
                AppTextField(value = text, onValueChange = onTextChange, singleLine = false,
                    minLines = 3, maxLines = 8, isError = regexError != null,
                    supportingText = { regexError?.let { AppText(it) } })
            }
        },
        confirmButton = { AppDialogAction(enabled = regexError == null, onClick = {
            scope.launch {
                if (editor == "video") ContentFilterRules.saveVideoPattern(context, text)
                else if (editor == "danmaku") ContentFilterRules.saveDanmakuKeywords(context, text)
                else ContentFilterRules.saveAdKeywords(context, text)
                onDismiss()
            }
        }) { AppText(stringResource(R.string.w15_save)) } },
        dismissButton = { AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.w15_cancel)) } },
    )
}
