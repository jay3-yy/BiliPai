package com.android.purebilibili.feature.share

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.runtime.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.adaptive.adaptiveExternalTextDragSource
import com.android.purebilibili.core.ui.adaptive.buildUrlDragShareText
import com.android.purebilibili.core.ui.adaptive.touchLongPressExternalTextDragSource
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.core.ui.common.copyPlainTextToClipboard
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.ui.AppStatusPillBus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ContentShareSheet(
    source: ContentSharePayload,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    // 只有显式提供按钮来源的入口使用锚点形变；其他入口继续沿用原生分享面板。
    glassSource: AppGlassMenuSource? = null,
) {
    val context = LocalContext.current
    var target by remember(source.key) { mutableStateOf("") }
    var precise by remember(source.key) { mutableStateOf(false) }
    val payload = source.copy(url = if (precise) buildPositionShareUrl(source.url, source.positionMs) else source.url)
    when (target) {
        "message" -> { ContentMessageShareSheet(payload, onDismiss); return }
        "dynamic" -> { ContentDynamicShareSheet(payload, onDismiss); return }
    }
    fun launchExternal(intent: Intent) {
        try { context.startActivity(intent); onDismiss() } catch (_: Exception) { AppStatusPillBus.showOrToast(context, context.getString(R.string.w15_shr_no_app)) }
    }
    val anchoredGlass = glassSource != null && appGlassMenuAvailable()
    val scrollState = rememberScrollState()
    val panelMaxHeight = (LocalConfiguration.current.screenHeightDp * 0.85f).dp
    val shareContent: @Composable () -> Unit = {
        val finishPanel = LocalAppGlassPanelDismissAction.current.takeIf { anchoredGlass }
        fun closeThen(action: () -> Unit) {
            if (finishPanel != null) finishPanel(action) else action()
        }
        Column(Modifier.fillMaxWidth().heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.9f).dp)
            .verticalScroll(scrollState).then(if (anchoredGlass) Modifier else Modifier.navigationBarsPadding())
            .padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppText(
                text = stringResource(R.string.w15_shr_item_title_fmt, source.title),
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .touchLongPressExternalTextDragSource(
                        label = payload.title.ifBlank { "BiliPai" },
                        textProvider = { buildUrlDragShareText(payload.url, payload.title) },
                        previewTitleProvider = { payload.title },
                    )
                    .adaptiveExternalTextDragSource(
                        label = payload.title.ifBlank { "BiliPai" },
                        textProvider = { buildUrlDragShareText(payload.url, payload.title) },
                        previewTitleProvider = { payload.title },
                    ),
            )
            if (source.positionMs > 0) Row(
                modifier = Modifier.fillMaxWidth().toggleable(
                    value = precise,
                    role = Role.Checkbox,
                    onValueChange = { precise = it },
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    AppCheckbox(checked = precise, onCheckedChange = null)
                }
                AppText(stringResource(R.string.w15_shr_start_pos_fmt, source.positionMs / 60000, (source.positionMs / 1000 % 60).toString().padStart(2, '0')) +
                    if (source.dynamicType != null) stringResource(R.string.w15_shr_excl_dyn) else "", modifier = Modifier.weight(1f))
            }
            AppButton(onClick = { closeThen { copyPlainTextToClipboard(context, payload.url, context.getString(R.string.w15_shr_link_clip)); onDismiss() } }, modifier = Modifier.fillMaxWidth()) { AppText(stringResource(R.string.w15_copy_link)) }
            AppButton(onClick = { closeThen { target = "message" } }, modifier = Modifier.fillMaxWidth()) { AppText(stringResource(R.string.w15_shr_to_msg)) }
            if (source.dynamicType != null) AppButton(onClick = { closeThen { target = "dynamic" } }, modifier = Modifier.fillMaxWidth()) { AppText(stringResource(R.string.w15_shr_to_dynamic)) }
            AppButton(onClick = { closeThen { launchExternal(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_SUBJECT, payload.title); putExtra(Intent.EXTRA_TEXT, "${payload.title}\n${payload.url}") }, context.getString(R.string.w15_share))) } }, modifier = Modifier.fillMaxWidth()) { AppText(stringResource(R.string.w15_shr_to_other_apps)) }
            AppTextButton(onClick = { closeThen { launchExternal(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(payload.url))) } }, modifier = Modifier.fillMaxWidth()) { AppText(stringResource(R.string.w15_shr_open_other_apps)) }
            AppTextButton(onClick = { closeThen(onDismiss) }, modifier = Modifier.fillMaxWidth()) { AppText(stringResource(R.string.w15_cancel)) }
        }
    }
    if (anchoredGlass && AppGlassMenu(
            expanded = true,
            onDismissRequest = { if (target.isBlank()) onDismiss() },
            modifier = modifier,
            source = glassSource,
            minWidth = 240.dp,
            maxWidth = 340.dp,
            maxHeight = panelMaxHeight,
            scrollState = scrollState,
            interactiveContent = true,
            content = shareContent,
        )) return
    AppModalBottomSheet(
        modifier = modifier,
        onDismissRequest = onDismiss,
        useWindowPredictiveBack = true,
    ) { shareContent() }
}

internal fun bangumiDynamicType(seasonType: Int): Int? = when (seasonType) {
    1 -> 4097
    2 -> 4098
    3 -> 4101
    4 -> 4100
    5, 7 -> 4099
    else -> null
}

internal fun buildBangumiContentSharePayload(epId: Long, title: String, cover: String, seasonType: Int, positionMs: Long, aid: Long = 0) = ContentSharePayload(
    key = "episode:$epId", title = title, url = "https://www.bilibili.com/bangumi/play/ep$epId", cover = cover,
    source = 16, resourceId = epId, dynamicType = bangumiDynamicType(seasonType), positionMs = positionMs,
    replyOid = aid,
)
