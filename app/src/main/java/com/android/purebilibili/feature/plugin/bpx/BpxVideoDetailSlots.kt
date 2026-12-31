@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.android.purebilibili.feature.plugin.bpx

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.plugin.bpx.BpxActionMenuResult
import com.android.purebilibili.core.plugin.bpx.BpxActionTarget
import com.android.purebilibili.core.plugin.bpx.BpxCommentCraftResult
import com.android.purebilibili.core.plugin.bpx.BpxInstaller
import com.android.purebilibili.core.plugin.bpx.BpxMount
import com.android.purebilibili.core.plugin.bpx.BpxPinnedCommentCard
import com.android.purebilibili.core.plugin.bpx.BpxSandboxRuntime
import com.android.purebilibili.core.plugin.bpx.BpxSheetBlock
import com.android.purebilibili.core.plugin.bpx.BpxSheetDocument
import com.android.purebilibili.core.plugin.bpx.InstalledBpxRecord
import com.android.purebilibili.core.plugin.bpx.bpxVideoAction
import com.android.purebilibili.core.plugin.bpx.checkAction
import com.android.purebilibili.core.plugin.bpx.matches
import com.android.purebilibili.core.plugin.web.PluginSafety
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.appVerticalScroll
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.data.repository.SubtitleContentRepository
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject

internal const val MAX_BPX_CALLBACK_TURNS = 12

internal fun kotlinx.serialization.json.JsonObject.withBpxCallback(
    action: String,
    payload: String?,
    turn: Int,
): kotlinx.serialization.json.JsonObject =
    kotlinx.serialization.json.JsonObject(
        this + (
            "callback" to buildJsonObject {
                put("action", JsonPrimitive(action))
                if (payload != null) put("payload", JsonPrimitive(payload))
                put("turn", JsonPrimitive(turn))
            }
        )
    )

private fun formatSecondsLabel(sec: Double): String {
    val total = sec.roundToInt().coerceAtLeast(0)
    val m = total / 60
    val s = total % 60
    return "%02d:%02d".format(m, s)
}

private val INLINE_MD_REGEX = Regex(
    """(\[([^\]\n]+)\]\((https?://[^\s)]+)\))|(\*\*([^*\n]+)\*\*)|(`([^`\n]+)`)|(https?://[^\s<>"'()\]，。；！）)】]+)"""
)

internal fun formatBpxMarkdown(
    raw: String,
    accentColor: androidx.compose.ui.graphics.Color,
    codeBgColor: androidx.compose.ui.graphics.Color,
    onLinkClick: ((String) -> Unit)? = null,
): AnnotatedString = buildAnnotatedString {
    val lines = raw.lines()
    lines.forEachIndexed { idx, line ->
        val trimmed = line.trimStart()
        when {
            trimmed.startsWith("### ") -> withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 15.sp, color = accentColor)) {
                appendInlineMarkdown(trimmed.removePrefix("### "), accentColor, codeBgColor, onLinkClick)
            }
            trimmed.startsWith("## ") -> withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp, color = accentColor)) {
                appendInlineMarkdown(trimmed.removePrefix("## "), accentColor, codeBgColor, onLinkClick)
            }
            trimmed.startsWith("# ") -> withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 17.sp, color = accentColor)) {
                appendInlineMarkdown(trimmed.removePrefix("# "), accentColor, codeBgColor, onLinkClick)
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                append("• ")
                appendInlineMarkdown(trimmed.drop(2), accentColor, codeBgColor, onLinkClick)
            }
            else -> appendInlineMarkdown(line, accentColor, codeBgColor, onLinkClick)
        }
        if (idx < lines.lastIndex) append('\n')
    }
}

private fun AnnotatedString.Builder.appendInlineMarkdown(
    text: String,
    linkColor: androidx.compose.ui.graphics.Color,
    codeBgColor: androidx.compose.ui.graphics.Color,
    onLinkClick: ((String) -> Unit)?,
) {
    var cursor = 0
    val linkStyles = TextLinkStyles(
        style = SpanStyle(
            color = linkColor,
            textDecoration = TextDecoration.Underline,
            fontWeight = FontWeight.Medium,
        ),
    )
    for (match in INLINE_MD_REGEX.findAll(text)) {
        if (match.range.first > cursor) {
            append(text.substring(cursor, match.range.first))
        }
        val mdLinkLabel = match.groups[2]?.value
        val mdLinkUrl = match.groups[3]?.value
        val boldText = match.groups[5]?.value
        val codeText = match.groups[7]?.value
        val bareUrlRaw = match.groups[8]?.value
        when {
            mdLinkLabel != null && mdLinkUrl != null -> {
                val url = mdLinkUrl.trimEnd('.', ',', ';', '!', '?')
                appendHighlightedLink(mdLinkLabel, url, linkStyles, onLinkClick)
            }
            boldText != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(boldText) }
            codeText != null -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, background = codeBgColor)) {
                append(" $codeText ")
            }
            bareUrlRaw != null -> {
                val url = bareUrlRaw.trimEnd('.', ',', ';', '!', '?')
                val trailing = bareUrlRaw.substring(url.length)
                appendHighlightedLink(url, url, linkStyles, onLinkClick)
                if (trailing.isNotEmpty()) append(trailing)
            }
            else -> append(match.value)
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}

private fun AnnotatedString.Builder.appendHighlightedLink(
    label: String,
    url: String,
    linkStyles: TextLinkStyles,
    onLinkClick: ((String) -> Unit)?,
) {
    if (onLinkClick != null) {
        withLink(
            LinkAnnotation.Clickable(
                tag = url,
                styles = linkStyles,
                linkInteractionListener = { onLinkClick(url) },
            )
        ) {
            append(label)
        }
    } else {
        withStyle(linkStyles.style ?: SpanStyle()) {
            append(label)
        }
    }
}

/**
 * `detail.companion` 原位插槽：
 * 在视频详情页渲染快捷扩展胶囊，点击拉起遵循 MD3 / Miuix / 液态玻璃规范的 `AppModalBottomSheet`，
 * 支持 SSE 流式更新正文与 `[秒数]` 时间戳直跳播放器。
 */
@Composable
fun BpxDetailCompanionStrip(
    info: ViewInfo,
    onTimestampClick: ((Long) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(context) { BpxInstaller.ensureLoaded(context) }
    val allExtensions by BpxInstaller.extensionsFlow.collectAsStateWithLifecycle()

    val paused by PluginSafety.paused.collectAsStateWithLifecycle()
    val account by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    if (paused) return
    val companionEntries = remember(allExtensions) {
        allExtensions
            .filter { it.enabled && it.format == "js" }
            .flatMap { rec ->
                rec.manifest.mounts
                    .filter { mount ->
                        mount.slot == "detail.companion" ||
                            mount.matches(BpxActionTarget.DETAIL)
                    }
                    .map { mount -> rec to mount }
            }
            .sortedByDescending { (_, mount) -> mount.priority }
    }
    if (companionEntries.isEmpty()) return

    var activeTarget by remember(info.bvid, info.cid, account) {
        mutableStateOf<Pair<InstalledBpxRecord, BpxMount>?>(null)
    }
    var sheetDoc by remember(info.bvid, info.cid) { mutableStateOf<BpxSheetDocument?>(null) }
    var sheetLoading by remember(info.bvid, info.cid) { mutableStateOf(false) }
    var sheetError by remember(info.bvid, info.cid) { mutableStateOf<String?>(null) }
    var lastBaseContext by remember(info.bvid, info.cid, account) {
        mutableStateOf<kotlinx.serialization.json.JsonObject?>(null)
    }
    var callbackTurn by remember(info.bvid, info.cid, account) { mutableStateOf(0) }

    var execution by remember(info.bvid, info.cid, account) { mutableStateOf<Job?>(null) }
    DisposableEffect(info.bvid, info.cid, account) {
        onDispose { execution?.cancel() }
    }

    fun executeActionMenu(
        record: InstalledBpxRecord,
        mount: BpxMount,
        actionCtx: kotlinx.serialization.json.JsonObject,
        isCallback: Boolean,
    ) {
        val expectedAccount = account
        val generation = PluginSafety.generation
        fun stillCurrent() = generation == PluginSafety.generation && !PluginSafety.paused.value &&
            BpxInstaller.isCurrent(record) && TokenManager.accountIdentity.value == expectedAccount
        if (isCallback) {
            sheetLoading = true
            sheetError = null
        }
        execution = scope.launch {
            val result = BpxSandboxRuntime.runActionMenu(
                context = context,
                record = record,
                mount = mount,
                actionContextJson = actionCtx,
            )
            if (!stillCurrent() || !lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) return@launch
            sheetLoading = false
            result.onSuccess { res ->
                applyBpxAction(context, record, mount, res)
                if (res.sheet != null) {
                    activeTarget = record to mount
                    sheetError = null
                    sheetDoc = res.sheet
                }
            }.onFailure { err ->
                val msg = err.message ?: context.getString(R.string.w15_bpx_exec_err)
                if (isCallback) sheetError = msg else AppStatusPillBus.showOrToast(context, msg)
            }
        }
    }

    fun executeCompanion(
        record: InstalledBpxRecord,
        mount: BpxMount,
        videoContextJson: kotlinx.serialization.json.JsonObject,
    ) {
        val expectedAccount = account
        val generation = PluginSafety.generation
        fun stillCurrent() = generation == PluginSafety.generation && !PluginSafety.paused.value &&
            BpxInstaller.isCurrent(record) && TokenManager.accountIdentity.value == expectedAccount
        sheetLoading = true
        sheetError = null
        execution = scope.launch {
            val callScope = this
            val result = BpxSandboxRuntime.runCompanionSheet(
                context = context,
                record = record,
                mount = mount,
                videoContextJson = videoContextJson,
                onEmit = { partial ->
                    callScope.launch(Dispatchers.Main.immediate) {
                        if (stillCurrent() && activeTarget == (record to mount)) sheetDoc = partial
                    }
                },
            )
            if (!stillCurrent()) return@launch
            sheetLoading = false
            result.onSuccess { finalDoc ->
                sheetDoc = finalDoc
            }.onFailure { err ->
                sheetError = err.message ?: context.getString(R.string.w15_bpx_exec_err)
            }
        }
    }

    fun triggerSlot(record: InstalledBpxRecord, mount: BpxMount) {
        execution?.cancel()
        callbackTurn = 0
        val expectedAccount = account
        val generation = PluginSafety.generation
        fun stillCurrent() = generation == PluginSafety.generation && !PluginSafety.paused.value && BpxInstaller.isCurrent(record) &&
            TokenManager.accountIdentity.value == expectedAccount
        if (mount.slot == "action.menu") {
            val actionCtx = bpxVideoAction(
                BpxActionTarget.DETAIL, info.bvid, info.aid, info.cid, info.title,
                info.owner.name, info.owner.mid, desc = info.desc,
                page = info.pages.indexOfFirst { it.cid == info.cid } + 1,
            )
            lastBaseContext = actionCtx
            executeActionMenu(record, mount, actionCtx, isCallback = false)
            return
        }
        activeTarget = record to mount
        sheetDoc = null
        sheetError = null
        sheetLoading = true
        execution = scope.launch {
            val needSubtitles = "subtitles" in record.manifest.permissions.videoContext
            val cues = if (needSubtitles && info.bvid.isNotBlank() && info.cid > 0L) {
                withContext(Dispatchers.IO) {
                    runCatching {
                        val playerInfo = SubtitleContentRepository.playerInfo(info.bvid, info.cid).getOrNull()
                        val firstSub = playerInfo?.subtitle?.subtitles?.firstOrNull()
                        if (firstSub != null && firstSub.subtitleUrl.isNotBlank()) {
                            SubtitleContentRepository.cues(
                                subtitleUrl = firstSub.subtitleUrl,
                                bvid = info.bvid,
                                cid = info.cid,
                                subtitleId = firstSub.id,
                                subtitleIdStr = firstSub.idStr,
                                subtitleLan = firstSub.lan,
                            ).getOrDefault(emptyList())
                        } else emptyList()
                    }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }.getOrDefault(emptyList())
                }
            } else emptyList()

            if (!stillCurrent()) return@launch
            val currentPage = info.pages.indexOfFirst { it.cid == info.cid }.takeIf { it >= 0 }?.plus(1) ?: 1
            val pageSuffix = if (currentPage > 1) "?p=$currentPage" else ""
            val videoContextJson = buildJsonObject {
                put("bvid", JsonPrimitive(info.bvid))
                put("aid", JsonPrimitive(info.aid))
                put("cid", JsonPrimitive(info.cid))
                put("title", JsonPrimitive(info.title))
                put("desc", JsonPrimitive(info.desc))
                put("ownerName", JsonPrimitive(info.owner.name))
                put("ownerMid", JsonPrimitive(info.owner.mid))
                put("url", JsonPrimitive("https://www.bilibili.com/video/${info.bvid}$pageSuffix"))
                put("durationSec", JsonPrimitive(info.pages.firstOrNull { it.cid == info.cid }?.duration ?: 0))
                put("subtitles", buildJsonArray {
                    cues.take(320).forEach { cue ->
                        add(buildJsonObject {
                            put("fromSec", JsonPrimitive(cue.startMs / 1000.0))
                            put("toSec", JsonPrimitive(cue.endMs / 1000.0))
                            put("content", JsonPrimitive(cue.content))
                        })
                    }
                })
            }
            lastBaseContext = videoContextJson
            executeCompanion(record, mount, videoContextJson)
        }
    }

    fun triggerCallback(record: InstalledBpxRecord, mount: BpxMount, action: String, payload: String?) {
        val base = lastBaseContext ?: return
        if (sheetLoading || !BpxInstaller.isCurrent(record) || PluginSafety.paused.value) return
        if (!lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) return
        val nextTurn = callbackTurn + 1
        if (nextTurn > MAX_BPX_CALLBACK_TURNS) {
            sheetError = context.getString(R.string.w15_bpx_callback_limit_fmt, MAX_BPX_CALLBACK_TURNS)
            return
        }
        callbackTurn = nextTurn
        execution?.cancel()
        val nextContext = base.withBpxCallback(action, payload, nextTurn)
        if (mount.slot == "action.menu") {
            executeActionMenu(record, mount, nextContext, isCallback = true)
        } else {
            executeCompanion(record, mount, nextContext)
        }
    }

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(
            items = companionEntries,
            key = { (rec, m) -> "${rec.manifest.id}:${m.slot}:${m.id}" },
            contentType = { "bpx_companion_pill" }
        ) { (rec, mount) ->
            AppSurface(
                onClick = { triggerSlot(rec, mount) },
                shape = AppShapes.container(ContainerLevel.Chip),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val glyph = if (mount.slot == "action.menu") "⚡" else "✦"
                    AppText(
                        text = "$glyph ${mount.title.ifBlank { rec.manifest.name }}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }
    }

    activeTarget?.takeIf { BpxInstaller.isCurrent(it.first) }?.let { (record, mount) ->
        BpxResultSheet(
            record = record,
            mount = mount,
            sheetLoading = sheetLoading,
            sheetError = sheetError,
            sheetDoc = sheetDoc,
            videoInfo = info,
            onTimestampClick = onTimestampClick,
            onCallbackClick = { action, payload -> triggerCallback(record, mount, action, payload) },
        ) {
            execution?.cancel()
            activeTarget = null
            lastBaseContext = null
            callbackTurn = 0
        }
    }
}

@Composable
internal fun BpxResultSheet(
    record: InstalledBpxRecord,
    mount: BpxMount,
    sheetLoading: Boolean,
    sheetError: String?,
    sheetDoc: BpxSheetDocument?,
    videoInfo: ViewInfo? = null,
    onTimestampClick: ((Long) -> Unit)?,
    onCallbackClick: ((action: String, payload: String?) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val maxSheetHeight = LocalConfiguration.current.screenHeightDp.dp * 0.72f
    var pageStack by remember(record.manifest.id, mount.id) { mutableStateOf<List<BpxSheetDocument>>(emptyList()) }
    var lastSeenDoc by remember(record.manifest.id, mount.id) { mutableStateOf<BpxSheetDocument?>(null) }
    var poppedDoc by remember(record.manifest.id, mount.id) { mutableStateOf<BpxSheetDocument?>(null) }
    LaunchedEffect(sheetDoc) {
        val incoming = sheetDoc ?: return@LaunchedEffect
        val previous = lastSeenDoc
        when (incoming.navigation) {
            "pop" -> {
                if (pageStack.isNotEmpty()) {
                    poppedDoc = pageStack.last()
                    pageStack = pageStack.dropLast(1)
                } else {
                    poppedDoc = null
                }
            }
            "push" -> {
                if (previous != null && previous !== incoming && pageStack.size < 8) {
                    pageStack = pageStack + previous
                }
                poppedDoc = null
            }
            else -> poppedDoc = null
        }
        lastSeenDoc = incoming
    }
    val displayedDoc = poppedDoc ?: sheetDoc

    val handleButtonAction: (com.android.purebilibili.core.plugin.bpx.BpxActionButton) -> Unit = { btn ->
        if (BpxInstaller.isCurrent(record) && !PluginSafety.paused.value) {
            val isCallbackAction = !btn.callbackAction.isNullOrBlank() && onCallbackClick != null
            val isSeekAction = btn.seekSec != null && btn.seekSec.isFinite() && btn.seekSec >= 0.0 && onTimestampClick != null
            val isCopyAction = !btn.copyText.isNullOrBlank()
            when {
                btn.navigate == "pop" && pageStack.isNotEmpty() -> {
                    poppedDoc = pageStack.last()
                    pageStack = pageStack.dropLast(1)
                }
                isCallbackAction -> if (!sheetLoading) {
                    onCallbackClick?.invoke(btn.callbackAction!!, btn.callbackPayload)
                }
                isSeekAction -> {
                    onTimestampClick?.invoke((btn.seekSec!! * 1000.0).toLong().coerceAtLeast(0L))
                    onDismiss()
                }
                isCopyAction -> {
                    val canCopy = runCatching {
                        record.manifest.permissions.checkAction(BpxActionMenuResult(copyText = btn.copyText))
                    }.isSuccess
                    if (!canCopy) {
                        AppStatusPillBus.showOrToast(context, context.getString(R.string.w15_bpx_exec_err))
                    } else {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText(btn.label, btn.copyText))
                        AppStatusPillBus.showOrToast(context, context.getString(R.string.w15_bpx_copied_fmt, btn.label))
                    }
                }
                !btn.openUri.isNullOrBlank() -> {
                    val canOpen = runCatching {
                        record.manifest.permissions.checkAction(BpxActionMenuResult(openUri = btn.openUri))
                    }.isSuccess
                    if (!canOpen) {
                        AppStatusPillBus.showOrToast(context, context.getString(R.string.bpx_link_failed))
                    } else {
                        openBpxLink(context, btn.openUri)
                    }
                }
            }
        }
    }

    AppModalBottomSheet(
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .padding(horizontal = 18.dp, vertical = 8.dp)
                .appVerticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (pageStack.isNotEmpty()) {
                        AppTextButton(
                            onClick = {
                                poppedDoc = pageStack.last()
                                pageStack = pageStack.dropLast(1)
                            },
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                        ) {
                            AppText("← 返回上一页", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    AppText(
                        text = displayedDoc?.title?.takeIf { it.isNotBlank() } ?: mount.title.ifBlank { record.manifest.name },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AppContentColors.primaryText(),
                    )
                    AppText(
                        text = stringResource(R.string.w15_bpx_sandbox_fmt, record.manifest.name),
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                if (sheetLoading) {
                    AppCircularProgressIndicator(modifier = Modifier.size(18.dp))
                }
            }

            if (sheetError != null) {
                AppSurface(
                    shape = AppShapes.container(ContainerLevel.Card),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AppText(
                        text = sheetError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            displayedDoc?.blocks?.forEach { block ->
                when (block.type) {
                    "timestamps" -> if (block.items.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            block.items.forEach anchorLoop@ { anchor ->
                                if (onTimestampClick == null) {
                                    AppText("${formatSecondsLabel(anchor.timeSec)} ${anchor.label}")
                                    return@anchorLoop
                                }
                                AppSurface(
                                    onClick = {
                                        onTimestampClick((anchor.timeSec * 1000.0).toLong().coerceAtLeast(0L))
                                        onDismiss()
                                    },
                                    shape = AppShapes.container(ContainerLevel.Chip),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    AppText(
                                        text = "▶ ${formatSecondsLabel(anchor.timeSec)} ${anchor.label}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                    "markdown" -> if (!block.content.isNullOrBlank()) {
                        val codeBg = MaterialTheme.colorScheme.surfaceContainerHighest
                        val accent = MaterialTheme.colorScheme.primary
                        val handleInlineLink: (String) -> Unit = { clickedUrl ->
                            if (BpxInstaller.isCurrent(record) && !PluginSafety.paused.value) {
                                val canOpen = runCatching {
                                    record.manifest.permissions.checkAction(BpxActionMenuResult(openUri = clickedUrl))
                                }.isSuccess
                                if (canOpen) {
                                    openBpxLink(context, clickedUrl)
                                } else if (record.manifest.permissions.clipboardWrite) {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("URL", clickedUrl))
                                    AppStatusPillBus.showOrToast(context, context.getString(R.string.w15_bpx_copied_fmt, "链接"))
                                } else {
                                    AppStatusPillBus.showOrToast(context, context.getString(R.string.bpx_link_failed))
                                }
                            }
                        }
                        val formatted = remember(block.content, codeBg, accent, record.manifest.id, record.activationId) {
                            formatBpxMarkdown(block.content, accent, codeBg, handleInlineLink)
                        }
                        AppText(
                            text = formatted,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                            color = AppContentColors.primaryText(),
                            tapToCopyEnabled = false,
                        )
                    }
                    "kv" -> block.rows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            AppText(
                                text = row.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                            )
                            AppText(
                                text = row.value,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = AppContentColors.primaryText(),
                            )
                        }
                    }
                    "callout" -> BpxCalloutBlock(block)
                    "table" -> BpxTableBlock(block)
                    "form" -> BpxFormBlock(
                        block = block,
                        loading = sheetLoading,
                        onSubmit = { action, payload ->
                            if (BpxInstaller.isCurrent(record) && !PluginSafety.paused.value && !sheetLoading) {
                                onCallbackClick?.invoke(action, payload)
                            }
                        },
                    )
                    "list" -> BpxListBlock(block = block, onAction = handleButtonAction)
                    "imageCard" -> BpxImageCardsBlock(block = block, onAction = handleButtonAction)
                    "managedAi" -> BpxManagedAiBlock(
                        record = record,
                        block = block,
                        videoInfo = videoInfo,
                        onTimestampClick = onTimestampClick,
                        onDismissSheet = onDismiss,
                    )
                    "actions" -> if (block.buttons.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            block.buttons.forEach { btn ->
                                val isCallbackAction = !btn.callbackAction.isNullOrBlank() && onCallbackClick != null
                                val isSeekAction = btn.seekSec != null && btn.seekSec.isFinite() && btn.seekSec >= 0.0 && onTimestampClick != null
                                val isCopyAction = !btn.copyText.isNullOrBlank()
                                AppSurface(
                                    onClick = { handleButtonAction(btn) },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (isCallbackAction || isSeekAction || isCopyAction) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                ) {
                                    AppText(
                                        text = when {
                                            isCallbackAction -> "↻ ${btn.label}"
                                            isSeekAction -> "▶ ${btn.label}"
                                            else -> btn.label
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = if (isCallbackAction || isSeekAction || isCopyAction) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            AppContentColors.primaryText()
                                        },
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun BpxCalloutBlock(block: BpxSheetBlock) {
    if (block.title.isNullOrBlank() && block.content.isNullOrBlank()) return
    val (bgColor, titleColor) = when (block.tone?.trim()?.lowercase()) {
        "info" -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.50f) to MaterialTheme.colorScheme.onPrimaryContainer
        "success" -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f) to MaterialTheme.colorScheme.onTertiaryContainer
        "danger" -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f) to MaterialTheme.colorScheme.onErrorContainer
        "neutral" -> MaterialTheme.colorScheme.surfaceContainerHigh to AppContentColors.primaryText()
        else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f) to MaterialTheme.colorScheme.onSecondaryContainer
    }
    AppSurface(
        shape = AppShapes.container(ContainerLevel.Card),
        color = bgColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (!block.title.isNullOrBlank()) {
                AppText(
                    text = block.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor,
                )
            }
            if (!block.content.isNullOrBlank()) {
                AppText(
                    text = block.content,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                    color = AppContentColors.primaryText(),
                )
            }
        }
    }
}

@Composable
private fun BpxTableBlock(block: BpxSheetBlock) {
    val rows = block.tableRows.take(50)
    if (block.headers.isEmpty() && rows.isEmpty()) return
    val columnCount = maxOf(block.headers.size, rows.maxOfOrNull { it.size } ?: 0).coerceIn(1, 6)
    AppSurface(
        shape = AppShapes.container(ContainerLevel.Card),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!block.title.isNullOrBlank()) {
                AppText(
                    text = block.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = AppContentColors.primaryText(),
                )
            }
            if (block.headers.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (idx in 0 until columnCount) {
                        AppText(
                            text = block.headers.getOrElse(idx) { "" },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = AppContentColors.secondaryText(),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            rows.forEach { cells ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (idx in 0 until columnCount) {
                        AppText(
                            text = cells.getOrElse(idx) { "" },
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.primaryText(),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

/**
 * `community.craft` 原位插槽：异步提炼热评中的时间轴指路并识别需温和折叠的刷屏楼层。
 */
@Composable
fun rememberBpxCommunityCraftResult(
    bvid: String,
    replies: List<ReplyItem>,
): State<BpxCommentCraftResult?> {
    val context = LocalContext.current
    LaunchedEffect(context) { BpxInstaller.ensureLoaded(context) }
    val allExtensions by BpxInstaller.extensionsFlow.collectAsStateWithLifecycle()
    val paused by PluginSafety.paused.collectAsStateWithLifecycle()
    val account by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    val craftEntries = remember(allExtensions, paused) {
        allExtensions
            .filter { it.enabled && it.format == "js" }
            .flatMap { rec ->
                rec.manifest.mounts
                    .filter { !paused && it.slot == "community.craft" }
                    .map { mount -> rec to mount }
            }
    }
    val headSignature = remember(replies) {
        replies.take(18).joinToString(",") { "${it.rpid}:${it.like}" }
    }
    return produceState<BpxCommentCraftResult?>(
        initialValue = null,
        key1 = bvid,
        key2 = headSignature,
        key3 = account to craftEntries.map { it.first.activationId to it.first.sha256 },
    ) {
        if (craftEntries.isEmpty() || replies.isEmpty()) {
            value = null
            return@produceState
        }
        val snapshotJson = buildJsonObject {
            put("bvid", JsonPrimitive(bvid))
            put("comments", buildJsonArray {
                replies.take(20).forEach { r ->
                    add(buildJsonObject {
                        // Reply IDs exceed the safe integer range of JavaScript.
                        put("rpid", JsonPrimitive(r.rpid.toString()))
                        put("memberName", JsonPrimitive(r.member.uname))
                        put("content", JsonPrimitive(r.content.message))
                        put("likeCount", JsonPrimitive(r.like))
                    })
                }
            })
        }
        var mergedCard: BpxPinnedCommentCard? = null
        val folded = linkedSetOf<Long>()
        for ((rec, mount) in craftEntries) {
            val res = BpxSandboxRuntime.runCommunityCraft(context, rec, mount, snapshotJson).getOrNull() ?: continue
            if (mergedCard == null && res.pinnedCard != null) {
                mergedCard = res.pinnedCard
            }
            folded.addAll(res.foldRpids)
        }
        value = if (mergedCard != null || folded.isNotEmpty()) {
            BpxCommentCraftResult(pinnedCard = mergedCard, foldRpids = folded.toList())
        } else null
    }
}

@Composable
fun BpxCommentPinnedCard(
    card: BpxPinnedCommentCard,
    onTimestampClick: ((Long) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    AppSurface(
        shape = AppShapes.container(ContainerLevel.Card),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.48f),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppText(
                    text = "📌 ${card.title}",
                    style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                    fontWeight = FontWeight.Bold,
                    color = AppContentColors.primaryText(),
                )
                AppText(
                    text = stringResource(R.string.w15_bpx_extract_title),
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                )
            }
            if (!card.summary.isNullOrBlank()) {
                AppText(
                    text = card.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.primaryText(),
                )
            }
            if (card.timestamps.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    card.timestamps.forEach { anchor ->
                        AppSurface(
                            onClick = {
                                onTimestampClick?.invoke((anchor.timeSec * 1000.0).toLong().coerceAtLeast(0L))
                            },
                            shape = AppShapes.container(ContainerLevel.Chip),
                            color = MaterialTheme.colorScheme.surface,
                        ) {
                            AppText(
                                text = "${formatSecondsLabel(anchor.timeSec)} ${anchor.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
