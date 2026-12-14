package com.android.purebilibili.feature.settings

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.store.ContentDisplaySettings
import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.store.ContentFilterSnapshot
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppTextField
import kotlinx.coroutines.launch
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.ui.AppDialogAction

@Composable
internal fun ContentDisplayPreferences() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusViewingHideStats by remember(context) {
        SettingsManager.getFocusViewingHideStatsEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    SettingsCardGroup {
        SettingsItemAnchor("content.focus_viewing_hide_stats") {
            AppSwitchPreference(
                title = stringResource(R.string.w16a_disc_focus_watch),
                subtitle = stringResource(R.string.w16b_cd_focus_watch_sub),
                icon = Icons.Outlined.VisibilityOff,
                checked = focusViewingHideStats,
                onCheckedChange = { enabled ->
                    scope.launch { SettingsManager.setFocusViewingHideStatsEnabled(context, enabled) }
                },
            )
        }
        AppPreferenceDivider()
        listOf(
            Triple(ContentDisplaySettings.SHOW_MEMBER_SHOP, SettingsIconRole.MEMBER_SHOP, localizedString(R.string.w16b_cd_member_shop_sub, "开启后显示 UP 主提供的小店入口")),
            Triple(ContentDisplaySettings.DYNAMIC_WARNING, SettingsIconRole.DYNAMIC_CONTENT_NOTICE, localizedString(R.string.w16b_cd_dyn_warn_sub, "显示动态中的风险与争议提示")),
            Triple(ContentDisplaySettings.BLOCK_GOODS_DYNAMIC, SettingsIconRole.BLOCK_GOODS_DYNAMIC, localizedString(R.string.w16b_cd_blk_goods_dyn_sub, "过滤商品卡片动态及其转发，刷新列表后生效")),
            Triple(ContentDisplaySettings.BLOCK_GOODS_REPLY, SettingsIconRole.BLOCK_GOODS_REPLY, localizedString(R.string.w16b_cd_blk_goods_rep_sub, "过滤包含商品信息的评论及回复，重新加载评论后生效")),
        ).forEachIndexed { index, (id, role, description) ->
            val enabled by remember(context, id) { ContentDisplaySettings.observe(context, id) }
                .collectAsStateWithLifecycle(initialValue = ContentDisplaySettings.defaultEnabled(id))
            if (index > 0) AppPreferenceDivider()
            SettingsItemAnchor(id) {
                AppSwitchPreference(
                    title = ContentDisplaySettings.title(id),
                    subtitle = description,
                    icon = rememberSettingsSemanticIcon(role),
                    checked = enabled,
                    onCheckedChange = { scope.launch { ContentDisplaySettings.set(context, id, it) } },
                )
            }
        }
    }
}

@Composable
internal fun AiReplyFilterPreference() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rules by remember(context) { ContentFilterRules.observeSettings(context) }
        .collectAsStateWithLifecycle<ContentFilterSnapshot?>(initialValue = null)
    var editing by rememberSaveable { mutableStateOf(false) }
    var originalUids by rememberSaveable { mutableStateOf("") }
    var allowedUids by rememberSaveable { mutableStateOf("") }
    val allowedMids = remember(allowedUids) {
        allowedUids.lineSequence().map(String::trim).filter(String::isNotEmpty).map(String::toLongOrNull).toList()
    }
    val valid = allowedMids.all { it != null && it > 0L }
    val allowlistTitle = stringResource(R.string.ai_reply_filter_allowlist)

    AppSwitchPreference(
        title = stringResource(R.string.ai_reply_filter_title),
        subtitle = stringResource(R.string.ai_reply_filter_description),
        checked = rules?.hideAiReplies == true,
        enabled = rules != null,
        onCheckedChange = { enabled ->
            scope.launch { ContentFilterRules.setAiReplyFilterEnabled(context, enabled) }
        },
        icon = rememberSettingsSemanticIcon(SettingsIconRole.AI_COMMENT_FILTER),
        titleTrailingContent = {
            AppIconButton(
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .semantics { contentDescription = allowlistTitle },
                enabled = rules != null,
                onClick = {
                    rules?.let { current ->
                        originalUids = current.aiReplyAllowedMids.sorted().joinToString("\n")
                        allowedUids = originalUids
                        editing = true
                    }
                },
            ) {
                AppIcon(
                    painter = painterResource(settingsIconResource(R.drawable.ph_shield_24, R.drawable.ms_verified_user_24)),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            }
        },
    )
    if (editing) AppAlertDialog(
        onDismissRequest = { editing = false },
        title = { AppText(allowlistTitle) },
        text = {
            AppTextField(
                value = allowedUids,
                onValueChange = { allowedUids = it },
                singleLine = false,
                minLines = 2,
                maxLines = 4,
                label = stringResource(R.string.ai_reply_filter_uid_label),
                isError = !valid,
                supportingText = {
                    AppText(stringResource(
                        if (valid) R.string.ai_reply_filter_allowlist_hint else R.string.ai_reply_filter_invalid_uid
                    ))
                },
            )
        },
        confirmButton = {
            AppDialogAction(enabled = valid, onClick = {
                val original = originalUids.lineSequence().mapNotNull(String::toLongOrNull).toSet()
                val desired = allowedMids.filterNotNull().toSet()
                scope.launch {
                    ContentFilterRules.updateAiReplyAllowlist(context, desired - original, original - desired)
                    editing = false
                }
            }) { AppText(stringResource(R.string.ai_reply_filter_save)) }
        },
        dismissButton = {
            AppDialogAction(onClick = { editing = false }) { AppText(stringResource(android.R.string.cancel)) }
        },
    )
}
