// 文件路径: feature/video/ui/components/CommentInputDialog.kt
package com.android.purebilibili.feature.video.ui.components

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.AppContentColors

import com.android.purebilibili.core.ui.components.appSearchElasticPress
import com.android.purebilibili.core.ui.resolveFilledButtonContainerColor
import com.android.purebilibili.core.ui.resolveFilledButtonContentColor
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppThemeAdaptiveTabRow
import com.android.purebilibili.core.ui.components.AppTabRowRole
import androidx.compose.foundation.text.selection.DisableSelection
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppHorizontalDivider

import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppCheckbox
import com.android.purebilibili.core.ui.components.AppTextButton
import androidx.compose.foundation.selection.toggleable
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.appDesktopFocusableItemVisuals

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.android.purebilibili.core.util.PickMultipleGalleryVisualMedia
import com.android.purebilibili.core.plugin.bpx.BpxComposerChoice
import com.android.purebilibili.core.plugin.bpx.BpxComposerKey
import com.android.purebilibili.core.plugin.bpx.BpxComposerPolicy
import com.android.purebilibili.core.plugin.bpx.BpxComposerVideoContext
import com.android.purebilibili.core.plugin.bpx.BpxInstaller
import com.android.purebilibili.core.plugin.bpx.BpxSandboxRuntime
import com.android.purebilibili.core.plugin.bpx.BpxStickerCache
import com.android.purebilibili.core.plugin.bpx.ResolvedBpxComposerTab
import com.android.purebilibili.feature.plugin.bpx.BpxComposerPanelContent
import com.android.purebilibili.feature.plugin.bpx.BpxComposerPendingChoices
import com.android.purebilibili.feature.plugin.bpx.BpxComposerPendingPreview
import com.android.purebilibili.feature.video.viewmodel.CommentMention
import com.android.purebilibili.feature.video.viewmodel.CommentMentionSearchUiState
import com.android.purebilibili.feature.video.viewmodel.editCommentMentions
import com.android.purebilibili.data.repository.CommentRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import com.android.purebilibili.core.plugin.skin.LocalUiSkinState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import com.android.purebilibili.core.ui.components.appHorizontalScroll as horizontalScroll
import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import com.android.purebilibili.core.ui.components.AppLazyRow as LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import kotlin.math.roundToInt
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogProperties
import java.io.File
import com.android.purebilibili.core.ui.HingeSafeInputOverlayHost
import com.android.purebilibili.core.ui.motion.resolveCommentVerticalContentRevealMotionSpec
import com.android.purebilibili.core.ui.motion.verticalContentRevealEnterTransition
import com.android.purebilibili.core.ui.motion.verticalContentRevealExitTransition
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.data.model.response.MentionSearchUser
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import androidx.compose.ui.platform.LocalContext

/** 展开按钮以浮层覆盖外层顶部和编辑区顶部留白，不额外占宽高。 */
private const val COMMENT_INPUT_EXPAND_BUTTON_SIZE_DP = 40
private const val COMMENT_INPUT_EXPAND_ICON_SIZE_DP = 16
private const val COMMENT_INPUT_EXPAND_ICON_INSET_DP = 7
private const val COMMENT_INPUT_EDITOR_HORIZONTAL_PADDING_DP = 8
private const val COMMENT_INPUT_EDITOR_TOP_PADDING_DP = 20
private const val COMMENT_INPUT_EDITOR_BOTTOM_PADDING_DP = 8
private const val COMMENT_INPUT_TOOLBAR_TOP_GAP_DP = 8

private val COMMENT_INPUT_KAOMOJIS = listOf(
    "(⌒▽⌒)", "（￣▽￣）", "(=・ω・=)", "(｀・ω・´)",
    "(〜￣△￣)〜", "(･∀･)", "(°∀°)ﾉ", "(￣3￣)",
    "╮(￣▽￣)╭", "( ´_ゝ｀)", "_(:3」∠)_", "(;¬_¬)",
    "(ﾟДﾟ≡ﾟДﾟ)", "(ノ=Д=)ノ┻━┻", "Σ( ￣□￣||)", "(´；ω；`)",
    "（/TДT)/", "(^・ω・^ )", "(●￣(ｴ)￣●)", "ε=ε=(ノ≧∇≦)ノ",
    "( >﹏<。)", "( *・ω・)✄╰ひ╯", "(╬￣皿￣)凸", "⊙__⊙"
)

private fun commentEmoteTabPriority(id: Long): Int = when (id) {
    1L -> 0
    2L -> 1
    53L -> 2
    4L, -1L -> 3
    -2L -> 5
    else -> 4
}

internal data class CommentInputDialogLayoutPolicy(
    val inputBoxMinHeightDp: Int,
    val inputBoxMaxHeightDp: Int,
    val emojiPanelHeightDp: Int,
    val sheetHorizontalPaddingDp: Int,
    val sheetTopPaddingDp: Int,
    val toolbarToolButtonSizeDp: Int,
    val toolbarToolSpacingDp: Int,
    val sendButtonHorizontalPaddingDp: Int
)

/**
 * 评论输入弹层尺寸策略。
 *
 * 平板在 48dp 触控下限之上再抬高输入舒适区（对标 BiliPai isTablet ? 300 : 170 的加高思路），
 * 横屏仍相对竖屏略压缩，避免遮挡过多视频区域。
 */
internal fun resolveCommentInputDialogLayoutPolicy(
    isLandscape: Boolean,
    isTablet: Boolean = false
): CommentInputDialogLayoutPolicy {
    return when {
        isTablet && isLandscape -> CommentInputDialogLayoutPolicy(
            inputBoxMinHeightDp = 96,
            inputBoxMaxHeightDp = 168,
            emojiPanelHeightDp = 240,
            sheetHorizontalPaddingDp = 16,
            sheetTopPaddingDp = 12,
            toolbarToolButtonSizeDp = 44,
            toolbarToolSpacingDp = 4,
            sendButtonHorizontalPaddingDp = 20
        )
        isTablet -> CommentInputDialogLayoutPolicy(
            inputBoxMinHeightDp = 120,
            inputBoxMaxHeightDp = 200,
            emojiPanelHeightDp = 320,
            sheetHorizontalPaddingDp = 16,
            sheetTopPaddingDp = 12,
            toolbarToolButtonSizeDp = 44,
            toolbarToolSpacingDp = 4,
            sendButtonHorizontalPaddingDp = 18
        )
        isLandscape -> CommentInputDialogLayoutPolicy(
            inputBoxMinHeightDp = 64,
            inputBoxMaxHeightDp = 112,
            emojiPanelHeightDp = 196,
            sheetHorizontalPaddingDp = 12,
            sheetTopPaddingDp = 10,
            toolbarToolButtonSizeDp = 40,
            toolbarToolSpacingDp = 2,
            sendButtonHorizontalPaddingDp = 18
        )
        else -> CommentInputDialogLayoutPolicy(
            inputBoxMinHeightDp = 84,
            inputBoxMaxHeightDp = 136,
            emojiPanelHeightDp = 280,
            sheetHorizontalPaddingDp = 12,
            sheetTopPaddingDp = 10,
            toolbarToolButtonSizeDp = 40,
            toolbarToolSpacingDp = 2,
            sendButtonHorizontalPaddingDp = 16
        )
    }
}

internal fun shouldAutoShowCommentKeyboard(
    visible: Boolean,
    canInputComment: Boolean,
    showEmojiPanel: Boolean
): Boolean {
    return visible && canInputComment && !showEmojiPanel
}

internal fun resolveCommentEmojiPanelHeightDp(
    fallbackHeightDp: Int,
    keyboardHeightDp: Int,
    availableHeightDp: Int
): Int = com.android.purebilibili.core.ui.components.resolveImePanelHeightDp(
    fallbackHeightDp = fallbackHeightDp,
    keyboardHeightDp = keyboardHeightDp,
    availableHeightDp = availableHeightDp,
)

/**
 * 底部键盘/表情共享槽位高度：复用 [com.android.purebilibili.core.ui.components.resolveImePanelSlotHeightDp]。
 */
internal fun resolveCommentBottomSlotHeightDp(
    showEmojiPanel: Boolean,
    emojiPanelHeightDp: Int,
    imeHeightDp: Int,
    handoffHoldHeightDp: Int,
): Int = com.android.purebilibili.core.ui.components.resolveImePanelSlotHeightDp(
    showPanel = showEmojiPanel,
    panelHeightDp = emojiPanelHeightDp,
    imeHeightDp = imeHeightDp,
    handoffHoldHeightDp = handoffHoldHeightDp,
)

internal fun resolveCommentProgressInsertText(positionMs: Long): String {
    return " ${FormatUtils.formatDuration(positionMs.coerceAtLeast(0L))} "
}

internal fun commentDraftTextFieldValue(text: String): TextFieldValue {
    return TextFieldValue(
        text = text,
        selection = TextRange(text.length)
    )
}

internal fun canPublishCommentDraft(
    text: String,
    selectedImageCount: Int,
    canInputComment: Boolean,
    isSending: Boolean
): Boolean = canInputComment && !isSending &&
    (text.isNotBlank() || selectedImageCount > 0)

private val commentMentionSaver = listSaver<List<CommentMention>, Any>(
    save = { mentions -> mentions.flatMap { listOf(it.start, it.name, it.uid) } },
    restore = { values -> values.chunked(3).map { CommentMention(it[0] as Int, it[1] as String, it[2] as Long) } },
)

@Composable
private fun rememberCommentMentionSearch(draftKey: String, query: String): CommentMentionSearchUiState {
    val account = com.android.purebilibili.core.store.TokenManager.accountIdentity.collectAsStateWithLifecycle().value
    var state by remember(draftKey, query, account) { mutableStateOf(CommentMentionSearchUiState(query, isLoading = true)) }
    LaunchedEffect(draftKey, query, account) {
        if (query.isNotBlank()) kotlinx.coroutines.delay(250L)
        val result = CommentRepository.searchMentionUsers(query)
        if (account != com.android.purebilibili.core.store.TokenManager.accountIdentity.value) return@LaunchedEffect
        state = CommentMentionSearchUiState(
            query = query,
            users = result.getOrNull().orEmpty(),
            errorMessage = result.exceptionOrNull()?.message,
        )
    }
    return state
}

/**
 * 评论输入对话框
 *
 * 提供评论输入功能，支持回复指定评论
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CommentInputDialog(
    visible: Boolean,
    draftKey: String,
    onDismiss: () -> Unit,
    onSend: (String, List<Uri>, Boolean) -> Unit,
    isSending: Boolean = false,
    replyToName: String? = null,
    inputHint: String = stringResource(R.string.w10v_comment_default_hint),
    canInputComment: Boolean = true,
    modifier: Modifier = Modifier,
    currentVideoPositionMsProvider: () -> Long = { 0L },
    mentionUsers: List<MentionSearchUser> = emptyList(),
    isMentionSearching: Boolean = false,
    mentionSearchError: String? = null,
    onMentionSearchQueryChange: ((String) -> Unit)? = null,
    initialText: String = "",
    initialImageUris: List<Uri> = emptyList(),
    initialSyncToDynamic: Boolean = false,
    initialMentions: List<CommentMention> = emptyList(),
    onDraftChange: (String, List<Uri>, Boolean, List<CommentMention>) -> Unit = { _, _, _, _ -> },
    emotePackages: List<com.android.purebilibili.data.model.response.EmotePackage> = emptyList(), // [新增] 表情包列表
    allowImageAttachment: Boolean = true,
    showSyncToDynamic: Boolean = true,
    showProgressInsert: Boolean = true,
    bpxVideoContextProvider: (() -> BpxComposerVideoContext?)? = null,
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp
    val isTablet = LocalWindowSizeClass.current.isTablet
    val uiSkinState = LocalUiSkinState.current
    val activeUiSkin = uiSkinState.activeSkin
    val installedBpxExtensions by BpxInstaller.extensionsFlow.collectAsStateWithLifecycle()
    val bpxComposerTabs = remember(installedBpxExtensions) {
        BpxComposerPolicy.resolveEnabledTabs(installedBpxExtensions)
    }
    val scope = rememberCoroutineScope()
    val hostContext = LocalContext.current
    LaunchedEffect(visible, hostContext) {
        if (visible) BpxInstaller.ensureLoaded(hostContext)
    }
    val currentDraftKey by rememberUpdatedState(draftKey)
    val currentVisible by rememberUpdatedState(visible)
    val skinEmojiImages = if (uiSkinState.enabled && activeUiSkin != null) {
        activeUiSkin.manifest.assets.emojiImages.mapNotNull { (name, path) ->
            activeUiSkin.assetFilePath(path)?.let { name to it }
        }.toMap()
    } else {
        emptyMap()
    }
    val inputEmoteUrls = remember(emotePackages) {
        buildMap {
            emotePackages.forEach { pkg ->
                pkg.emote.orEmpty().forEach { emote ->
                    if (emote.url.isNotBlank()) put(emote.text, emote.url)
                }
            }
        }
    }
    val layoutPolicy = remember(isLandscape, isTablet) {
        resolveCommentInputDialogLayoutPolicy(
            isLandscape = isLandscape,
            isTablet = isTablet
        )
    }
    // 宽窗口限宽居中；半开折叠时弹层整体由 HingeSafeInputOverlayHost 收进铰链安全区。
    val inputOverlayMaxWidthDp = remember(configuration.screenWidthDp) {
        resolveBottomInputOverlayMaxWidthDp(configuration.screenWidthDp)
    }

    // 状态
    var textFieldValue by rememberSaveable(draftKey, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(commentDraftTextFieldValue(initialText))
    }
    var mentions by rememberSaveable(draftKey, stateSaver = commentMentionSaver) {
        mutableStateOf(initialMentions)
    }
    var isForwardToDynamic by rememberSaveable(draftKey) { mutableStateOf(initialSyncToDynamic) } // 转发到动态
    var showEmojiPanel by remember { mutableStateOf(false) }    // 表情面板
    var showMentionPanel by remember { mutableStateOf(false) }
    var mentionSearchText by remember { mutableStateOf("") }
    var currentTab by remember { mutableLongStateOf(1L) }
    var selectedBpxComposerKey by remember { mutableStateOf<String?>(null) }
    var composerUndoStack by remember(draftKey) { mutableStateOf<List<Pair<TextFieldValue, List<CommentMention>>>>(emptyList()) }
    var loadingStickerUrl by remember { mutableStateOf<String?>(null) }
    var runningScriptLabel by remember { mutableStateOf<String?>(null) }
    var composerStatusMessage by remember { mutableStateOf<String?>(null) }
    var pendingScriptPreview by remember { mutableStateOf<BpxComposerPendingPreview?>(null) }
    var pendingScriptChoices by remember { mutableStateOf<BpxComposerPendingChoices?>(null) }
    var stickerError by remember { mutableStateOf<String?>(null) }
    var selectedImageUris by rememberSaveable(
        draftKey,
        stateSaver = listSaver<List<Uri>, String>(
            save = { uris -> uris.map(Uri::toString) },
            restore = { uris -> uris.map(Uri::parse) },
        )
    ) { mutableStateOf(initialImageUris) }
    val imeHandoff = remember(configuration.orientation) {
        com.android.purebilibili.core.ui.components.AppImePanelHandoffState()
    }
    var inputWasVisible by rememberSaveable { mutableStateOf(false) }
    var restoredDraftKey by rememberSaveable { mutableStateOf<String?>(null) }
    var inputExpanded by rememberSaveable { mutableStateOf(false) }
    val latestSend by rememberUpdatedState(onSend)
    val latestCanInput by rememberUpdatedState(canInputComment)
    val latestSending by rememberUpdatedState(isSending)
    val latestAllowImages by rememberUpdatedState(allowImageAttachment)
    val latestAllowSync by rememberUpdatedState(showSyncToDynamic)

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var dismissRequested by remember(draftKey, visible) { mutableStateOf(false) }
    val inputActive = visible && !dismissRequested
    // 按钮可能跨输入会话复用。旧会话的点击不能交给新的回复对象。
    fun canSendDraft(): Boolean = currentVisible && !dismissRequested && currentDraftKey == draftKey &&
        canPublishCommentDraft(
            text = textFieldValue.text,
            selectedImageCount = if (latestAllowImages) selectedImageUris.size else 0,
            canInputComment = latestCanInput,
            isSending = latestSending,
        )

    val panelMotion = rememberInputPanelMotion(inputActive) {
        if (dismissRequested) onDismiss()
    }
    val dismissDialog: () -> Unit = {
        if (visible && !dismissRequested) {
            imeHandoff.clearHandoff()
            keyboardController?.hide()
            focusManager.clearFocus(force = true)
            dismissRequested = true
        }
    }
    var imagePickerDraftKey by rememberSaveable { mutableStateOf<String?>(null) }
    val imagePickerLauncher = rememberLauncherForActivityResult(
        PickMultipleGalleryVisualMedia(maxItems = 9)
    ) { uris ->
        if (allowImageAttachment && uris.isNotEmpty() && imagePickerDraftKey == draftKey) {
            selectedImageUris = (selectedImageUris + uris)
                .distinct()
                .take(9)
            onDraftChange(textFieldValue.text, selectedImageUris, isForwardToDynamic, mentions)
        }
        imagePickerDraftKey = null
    }

    fun updateTextFieldValue(
        nextValue: TextFieldValue,
        selected: List<MentionSearchUser> = emptyList(),
        restoredMentions: List<CommentMention>? = null,
    ) {
        if (nextValue.text.length > 1000) return
        mentions = restoredMentions ?: editCommentMentions(mentions, textFieldValue.text, nextValue.text, nextValue.selection.end, selected)
        textFieldValue = nextValue
        onDraftChange(nextValue.text, selectedImageUris, isForwardToDynamic, mentions)
        if (showEmojiPanel) return
        val mentionQuery = resolveActiveCommentMentionQuery(
            text = nextValue.text,
            cursor = nextValue.selection.end
        )
        if (mentionQuery != null) {
            showMentionPanel = true
            showEmojiPanel = false
            mentionSearchText = mentionQuery.query
            onMentionSearchQueryChange?.invoke(mentionQuery.query)
        } else {
            showMentionPanel = false
        }
    }

    fun insertTextAtCursor(insertText: String) {
        val cursor = textFieldValue.selection.end.coerceIn(0, textFieldValue.text.length)
        val nextText = textFieldValue.text.replaceRange(cursor, cursor, insertText)
        val nextCursor = cursor + insertText.length
        updateTextFieldValue(TextFieldValue(nextText, TextRange(nextCursor)))
    }

    fun applyComposerKey(resolvedTab: ResolvedBpxComposerTab, key: BpxComposerKey) {
        if (!canInputComment || isSending) return
        stickerError = null
        composerStatusMessage = null
        pendingScriptPreview = null
        pendingScriptChoices = null
        if (key.action == "script") {
            if (runningScriptLabel != null) return
            val record = BpxInstaller.extensionsFlow.value.firstOrNull {
                it.manifest.id == resolvedTab.extensionId && it.enabled && it.format == "js"
            } ?: run {
                stickerError = "扩展未启用或不是脚本扩展"
                return
            }
            val mount = record.manifest.mounts.firstOrNull { it.slot == "comment.composer" } ?: return
            val requestDraftKey = draftKey
            val selStart = minOf(textFieldValue.selection.start, textFieldValue.selection.end)
                .coerceIn(0, textFieldValue.text.length)
            val selEnd = maxOf(textFieldValue.selection.start, textFieldValue.selection.end)
                .coerceIn(0, textFieldValue.text.length)
            val videoCtx = bpxVideoContextProvider?.invoke()
            val inputJson = buildJsonObject {
                put("keyLabel", JsonPrimitive(key.label))
                put("draft", JsonPrimitive(textFieldValue.text))
                put("selection", JsonPrimitive(textFieldValue.text.substring(selStart, selEnd)))
                put("positionMs", JsonPrimitive(currentVideoPositionMsProvider().coerceAtLeast(0L)))
                replyToName?.takeIf { it.isNotBlank() }?.let { put("replyTo", JsonPrimitive(it)) }
                if (videoCtx != null) {
                    if (videoCtx.bvid.isNotBlank()) put("bvid", JsonPrimitive(videoCtx.bvid))
                    if (videoCtx.aid > 0L) put("aid", JsonPrimitive(videoCtx.aid))
                    if (videoCtx.cid > 0L) put("cid", JsonPrimitive(videoCtx.cid))
                    if (videoCtx.title.isNotBlank()) put("title", JsonPrimitive(videoCtx.title))
                    if (videoCtx.desc.isNotBlank()) put("desc", JsonPrimitive(videoCtx.desc))
                    if (videoCtx.ownerName.isNotBlank()) put("ownerName", JsonPrimitive(videoCtx.ownerName))
                    if (videoCtx.ownerMid > 0L) put("ownerMid", JsonPrimitive(videoCtx.ownerMid))
                    if (videoCtx.durationSec > 0L) put("durationSec", JsonPrimitive(videoCtx.durationSec))
                    if (videoCtx.url.isNotBlank()) put("url", JsonPrimitive(videoCtx.url))
                }
            }
            runningScriptLabel = key.label
            scope.launch {
                try {
                    val result = BpxSandboxRuntime.runComposerTransform(
                        context = hostContext,
                        record = record,
                        mount = mount,
                        entryFunction = key.entry?.takeIf { it.isNotBlank() },
                        composerContextJson = inputJson,
                    )
                    if (!currentVisible || currentDraftKey != requestDraftKey) return@launch
                    result.onSuccess { out ->
                        when {
                            out.choices.isNotEmpty() -> {
                                pendingScriptChoices = BpxComposerPendingChoices(
                                    sourceTab = resolvedTab,
                                    sourceLabel = key.label,
                                    choices = out.choices,
                                    toast = out.toast,
                                )
                            }
                            out.replaceText != null -> {
                                if (out.replaceText.length > BpxComposerPolicy.MAX_COMMENT_LENGTH) {
                                    stickerError = "建议改写结果超过 ${BpxComposerPolicy.MAX_COMMENT_LENGTH} 字上限"
                                } else if (out.replaceText == textFieldValue.text) {
                                    composerStatusMessage = out.toast?.takeIf { it.isNotBlank() } ?: "草稿无需改动"
                                } else {
                                    pendingScriptPreview = BpxComposerPendingPreview(
                                        sourceLabel = key.label,
                                        replacementText = out.replaceText,
                                        toast = out.toast,
                                    )
                                }
                            }
                            out.insertText != null -> {
                                val insertEdit = BpxComposerPolicy.applyKeyAction(
                                    currentText = textFieldValue.text,
                                    selectionStart = textFieldValue.selection.start,
                                    selectionEnd = textFieldValue.selection.end,
                                    key = BpxComposerKey(label = key.label, insert = out.insertText),
                                    positionMs = currentVideoPositionMsProvider(),
                                    replyToName = replyToName,
                                    videoContext = videoCtx,
                                )
                                if (insertEdit == null) {
                                    stickerError = "插入内容超过 ${BpxComposerPolicy.MAX_COMMENT_LENGTH} 字上限"
                                } else {
                                    composerUndoStack = (composerUndoStack + (textFieldValue to mentions))
                                        .takeLast(BpxComposerPolicy.MAX_UNDO_STEPS)
                                    updateTextFieldValue(
                                        TextFieldValue(
                                            insertEdit.text,
                                            TextRange(insertEdit.selectionStart, insertEdit.selectionEnd),
                                        ),
                                    )
                                    composerStatusMessage = out.toast?.takeIf { it.isNotBlank() }
                                }
                            }
                            !out.toast.isNullOrBlank() -> composerStatusMessage = out.toast
                        }
                    }.onFailure { err ->
                        stickerError = err.message ?: "扩展脚本执行失败"
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } finally {
                    if (runningScriptLabel == key.label) runningScriptLabel = null
                }
            }
            return
        }
        if (key.action == "undo") {
            val previous = composerUndoStack.lastOrNull() ?: return
            composerUndoStack = composerUndoStack.dropLast(1)
            updateTextFieldValue(previous.first, restoredMentions = previous.second)
            return
        }
        val edit = BpxComposerPolicy.applyKeyAction(
            currentText = textFieldValue.text,
            selectionStart = textFieldValue.selection.start,
            selectionEnd = textFieldValue.selection.end,
            key = key,
            positionMs = currentVideoPositionMsProvider(),
            replyToName = replyToName,
            videoContext = bpxVideoContextProvider?.invoke(),
        ) ?: return
        composerUndoStack = (composerUndoStack + (textFieldValue to mentions)).takeLast(BpxComposerPolicy.MAX_UNDO_STEPS)
        updateTextFieldValue(TextFieldValue(edit.text, TextRange(edit.selectionStart, edit.selectionEnd)))
    }

    fun attachComposerSticker(resolvedTab: ResolvedBpxComposerTab, key: BpxComposerKey) {
        if (!canInputComment || isSending || !allowImageAttachment) return
        val imageUrl = key.imageUrl?.trim().orEmpty()
        if (imageUrl.isEmpty() || loadingStickerUrl != null) return
        if (selectedImageUris.size >= 9) {
            stickerError = "最多只能附加 9 张图片"
            return
        }
        val requestDraftKey = draftKey
        loadingStickerUrl = imageUrl
        stickerError = null
        scope.launch {
            try {
                val result = BpxStickerCache.fetchAsContentUri(
                    context = hostContext,
                    rawUrl = imageUrl,
                    allowedDomains = resolvedTab.allowedDomains,
                )
                if (!currentVisible || currentDraftKey != requestDraftKey) return@launch
                result.onSuccess { uri ->
                    if (selectedImageUris.size >= 9) {
                        stickerError = "最多只能附加 9 张图片"
                    } else if (uri !in selectedImageUris) {
                        selectedImageUris = (selectedImageUris + uri).take(9)
                        onDraftChange(textFieldValue.text, selectedImageUris, isForwardToDynamic, mentions)
                    }
                }.onFailure { err ->
                    stickerError = err.message ?: "表情图片加载失败"
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                if (loadingStickerUrl == imageUrl) {
                    loadingStickerUrl = null
                }
            }
        }
    }


    // 重置状态
    LaunchedEffect(visible, draftKey) {
        if (!visible) {
            // 外部关闭（例如导航离开详情页）也要立即撤销输入焦点，避免输入光标
            // 在弹层退场期间继续显示在播放详情页上。
            if (inputWasVisible) {
                keyboardController?.hide()
                focusManager.clearFocus(force = true)
                inputWasVisible = false
            }
            return@LaunchedEffect
        }

        // 同一会话恢复保留选区；换目标或重新打开时只从该会话的草稿恢复。
        if (inputWasVisible && restoredDraftKey == draftKey) return@LaunchedEffect
        inputWasVisible = true
        restoredDraftKey = draftKey
        // 关闭时保留展开高度完成退场，只有新开输入会话才恢复紧凑布局。
        inputExpanded = false
        // 正文回流不参与 effect key，避免每次输入都重置 IME 选区。
        textFieldValue = commentDraftTextFieldValue(initialText)
        mentions = initialMentions
        isForwardToDynamic = initialSyncToDynamic
        showEmojiPanel = false
        imeHandoff.clearHandoff()
        showMentionPanel = false
        mentionSearchText = ""
        composerUndoStack = emptyList()
        selectedBpxComposerKey = null
        loadingStickerUrl = null
        runningScriptLabel = null
        composerStatusMessage = null
        pendingScriptPreview = null
        pendingScriptChoices = null
        stickerError = null
        selectedImageUris = if (allowImageAttachment) initialImageUris else emptyList()
    }


    if (panelMotion.mounted) {
        Dialog(
            onDismissRequest = dismissDialog,
            properties = DialogProperties(
                dismissOnBackPress = inputActive,
                dismissOnClickOutside = true,
                usePlatformDefaultWidth = false, // 允许全宽
                decorFitsSystemWindows = false   // 沉浸式：内容延伸到状态栏/导航栏下
            )
        ) {
            InputPanelBackHandler(panelMotion, inputActive, dismissDialog)
            val dialogView = LocalView.current
            DisposableEffect(dialogView) {
                // 窗口挂载时关闭系统动画，IME 更新不能反复提交窗口属性。
                ((dialogView.parent as? DialogWindowProvider) ?: (dialogView as? DialogWindowProvider))
                    ?.window?.setWindowAnimations(0)
                onDispose { }
            }
            // 写评论时需要参照下层评论；输入窗在两种主题及玻璃开关下均不模糊背景。
            // 只退出本输入窗的模糊，不修改其他弹层的默认材质或模糊行为。
            com.android.purebilibili.core.ui.ModalWindowBlurBehindEffect(enabled = false)
            val density = LocalDensity.current
            val navigationBarsBottomPx = WindowInsets.navigationBars.getBottom(density)
            com.android.purebilibili.core.ui.components.BindImePanelHandoffObserver(
                state = imeHandoff,
                active = inputActive && canInputComment,
                showPanel = showEmojiPanel,
            )
            val availablePanelHeightDp = configuration.screenHeightDp -
                layoutPolicy.inputBoxMaxHeightDp -
                layoutPolicy.toolbarToolButtonSizeDp -
                // 展开按钮浮层覆盖外层顶部和编辑区顶部；平板比手机多 2dp。
                (layoutPolicy.sheetTopPaddingDp + COMMENT_INPUT_EDITOR_TOP_PADDING_DP) -
                layoutPolicy.sheetHorizontalPaddingDp - COMMENT_INPUT_TOOLBAR_TOP_GAP_DP -
                with(density) {
                    (navigationBarsBottomPx + WindowInsets.statusBars.getTop(density))
                        .toDp().value.roundToInt()
                } -
                // 已选图片的数量提示和缩略图也需要保留空间。
                (if (selectedImageUris.isEmpty()) 0 else 112)
            val emojiPanelHeightDp = imeHandoff.resolvePanelHeightDp(
                fallbackHeightDp = layoutPolicy.emojiPanelHeightDp,
                availableHeightDp = availablePanelHeightDp,
            )
            val bottomSlotHeightDp = imeHandoff.resolveSlotHeightDp(
                showPanel = showEmojiPanel,
                panelHeightDp = emojiPanelHeightDp,
            )
            fun closeEmojiPanelForKeyboard() {
                if (showEmojiPanel) {
                    imeHandoff.beginHandoffToKeyboard(emojiPanelHeightDp)
                    showEmojiPanel = false
                }
            }
            LaunchedEffect(inputActive, canInputComment, draftKey) {
                if (!inputActive || !canInputComment) {
                    imeHandoff.clearHandoff()
                    keyboardController?.hide()
                    focusManager.clearFocus(force = true)
                }
            }
            DisposableEffect(focusManager, keyboardController) {
                onDispose {
                    keyboardController?.hide()
                    focusManager.clearFocus(force = true)
                }
            }
            // 统一输入弹层宿主：半开折叠时弹层整体收进铰链安全区，避免输入控件跨缝；
            // 平铺窗口时点击空白处关闭、底部对齐，宽窗口由 widthIn 限宽并水平居中。
            // 底部 IME 与表情面板共用同一底部槽位（bottomSlotHeightDp），切换时不再硬切 imePadding 导致二次收起展开。
            HingeSafeInputOverlayHost(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (inputExpanded) Modifier.statusBarsPadding() else Modifier),
                onDismissRequest = dismissDialog,
            ) {
                Box(Modifier.inputPanelMotion(panelMotion), propagateMinConstraints = true) {
                    // 输入区域（开启液态玻璃时自动走共享玻璃 SHEET 材质，关闭时回退原生 AppSurface）
                    com.android.purebilibili.core.ui.AppPopupSurface(
                        type = com.android.purebilibili.core.ui.AppPopupSurfaceType.SHEET,
                        modifier = modifier
                            .widthIn(max = inputOverlayMaxWidthDp.dp)
                            .fillMaxWidth()
                            .then(if (inputExpanded) Modifier.fillMaxHeight() else Modifier.wrapContentHeight()),
                        shape = AppShapes.container(ContainerLevel.Sheet),
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 8.dp,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (inputExpanded) Modifier.fillMaxHeight() else Modifier)
                        ) {
                        // 原有内容列；展开按钮随后作为兄弟节点叠加在其右上角，不参与列尺寸计算。
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (inputExpanded) Modifier.fillMaxHeight() else Modifier)
                                .padding(
                                    start = layoutPolicy.sheetHorizontalPaddingDp.dp,
                                    end = layoutPolicy.sheetHorizontalPaddingDp.dp,
                                    top = layoutPolicy.sheetTopPaddingDp.dp,
                                    bottom = layoutPolicy.sheetHorizontalPaddingDp.dp
                                )
                                .navigationBarsPadding() // 避让底部导航栏(手势条)
                        ) {
                            // 紧凑态只取原生输入高度；展开态填满剩余视口，均先给发布栏留空间。
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = inputExpanded)
                                    .then(
                                        if (inputExpanded) Modifier else Modifier.heightIn(
                                            min = layoutPolicy.inputBoxMinHeightDp.dp,
                                            max = layoutPolicy.inputBoxMaxHeightDp.dp
                                        )
                                    )
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), AppShapes.container(ContainerLevel.Chip))
                                    .testTag("comment_composer_editor_surface")
                                    .padding(
                                        start = COMMENT_INPUT_EDITOR_HORIZONTAL_PADDING_DP.dp,
                                        end = COMMENT_INPUT_EDITOR_HORIZONTAL_PADDING_DP.dp,
                                        top = COMMENT_INPUT_EDITOR_TOP_PADDING_DP.dp,
                                        bottom = COMMENT_INPUT_EDITOR_BOTTOM_PADDING_DP.dp
                                    )
                                    .testTag("comment_composer_editor")
                            ) {
                                // 原生编辑器也按会话隔离，旧 TextWatcher 不能回写新回复目标。
                                key(draftKey) {
                                    CommentEmoteTextField(
                                        value = textFieldValue,
                                        onValueChange = { updateTextFieldValue(it) },
                                        emoteUrls = inputEmoteUrls,
                                        enabled = canInputComment && !isSending,
                                        readOnly = showEmojiPanel,
                                        autoShowKeyboard = shouldAutoShowCommentKeyboard(
                                            // 先完成面板入场，再由 IME 推起，避免滑入与键盘位移叠加。
                                            inputActive && panelMotion.isOpen,
                                            canInputComment && !isSending,
                                            showEmojiPanel,
                                        ),
                                        onBeginEditing = { closeEmojiPanelForKeyboard() },
                                        hint = inputHint.ifBlank { stringResource(R.string.w10v_comment_default_hint) }.let { resolvedHint ->
                                            if (replyToName != null) stringResource(R.string.w10v_reply_to_fmt, replyToName, resolvedHint) else resolvedHint
                                        },
                                        hintColor = AppContentColors.secondaryText().copy(alpha = 0.7f),
                                        cursorColor = AppContentColors.accent(),
                                        modifier = Modifier.fillMaxSize()
                                            .testTag("comment_composer_input"),
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                                            color = AppContentColors.primaryText()
                                        ),
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = showMentionPanel && canInputComment,
                                enter = verticalContentRevealEnterTransition(resolveCommentVerticalContentRevealMotionSpec()),
                                exit = verticalContentRevealExitTransition(resolveCommentVerticalContentRevealMotionSpec())
                            ) {
                                val localSearch = if (onMentionSearchQueryChange == null && mentionUsers.isEmpty() &&
                                    inputActive && showMentionPanel && canInputComment
                                ) rememberCommentMentionSearch(draftKey, mentionSearchText) else null
                                CommentMentionSearchPanel(
                                    selectionKey = draftKey,
                                    query = mentionSearchText,
                                    onQueryChange = { query ->
                                        mentionSearchText = query
                                        onMentionSearchQueryChange?.invoke(query)
                                    },
                                    users = localSearch?.users ?: mentionUsers,
                                    isLoading = localSearch?.isLoading ?: isMentionSearching,
                                    errorMessage = localSearch?.errorMessage ?: mentionSearchError,
                                    onConfirm = { selected ->
                                        val cursor = textFieldValue.selection.end
                                        val (nextText, nextSelection) = insertCommentMentionsText(
                                            text = textFieldValue.text,
                                            cursor = cursor,
                                            mentionNames = selected.map { it.name }
                                        )
                                        if (nextText.length <= 1000) {
                                            updateTextFieldValue(TextFieldValue(nextText, nextSelection), selected)
                                            showMentionPanel = false
                                            mentionSearchText = ""
                                            true
                                        } else false
                                    },
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }

                            if (allowImageAttachment && selectedImageUris.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AppText(
                                        text = stringResource(R.string.w10v_selected_images_fmt, selectedImageUris.size),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AppContentColors.secondaryText()
                                    )
                                }
                                LazyRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(selectedImageUris, key = { it.toString() }) { uri ->
                                        Box(
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(AppShapes.container(ContainerLevel.Chip))
                                                .border(
                                                    width = 1.dp,
                                                    color = MaterialTheme.colorScheme.outlineVariant,
                                                    shape = AppShapes.container(ContainerLevel.Chip)
                                                )
                                        ) {
                                            PageAwareAsyncImage(
                                                model = uri,
                                                contentDescription = stringResource(R.string.w10v_selected_image_cd),
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            AppSurface(
                                                shape = AppShapes.container(ContainerLevel.Pill),
                                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(3.dp)
                                                    .clickable {
                                                        selectedImageUris = selectedImageUris.filterNot { it == uri }
                                                        onDraftChange(
                                                            textFieldValue.text,
                                                            selectedImageUris,
                                                            isForwardToDynamic, mentions
                                                        )
                                                    }
                                            ) {
                                                AppIcon(
                                                    imageVector = Icons.Outlined.Close,
                                                    contentDescription = stringResource(R.string.w10v_remove),
                                                    modifier = Modifier
                                                        .size(14.dp)
                                                        .padding(1.dp),
                                                    tint = AppContentColors.primaryText()
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 2. 底部工具栏
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = COMMENT_INPUT_TOOLBAR_TOP_GAP_DP.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .horizontalScroll(rememberScrollState()),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(layoutPolicy.toolbarToolSpacingDp.dp)
                                ) {
                                    // 转发到动态
                                    if (showSyncToDynamic) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .clip(AppShapes.container(ContainerLevel.Tag))
                                                .clickable(enabled = canInputComment && !isSending) {
                                                    isForwardToDynamic = !isForwardToDynamic
                                                    onDraftChange(
                                                        textFieldValue.text,
                                                        selectedImageUris,
                                                        isForwardToDynamic, mentions
                                                    )
                                                }
                                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                        ) {
                                            // 模拟 RadioButton/Checkbox
                                            AppIcon(
                                                imageVector = if (isForwardToDynamic) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                                contentDescription = null,
                                                tint = if (isForwardToDynamic) AppContentColors.accent() else AppContentColors.secondaryText(),
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            AppText(
                                                text = stringResource(R.string.w10v_repost_to_dynamic),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = AppContentColors.secondaryText(),
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    // 图标栏: 表情 @ 图片
                                    AppIconButton(
                                        onClick = {
                                            if (!showEmojiPanel) {
                                                selectedBpxComposerKey = null
                                                imeHandoff.clearHandoff()
                                                focusManager.clearFocus(force = true)
                                                keyboardController?.hide()
                                                showMentionPanel = false
                                                showEmojiPanel = true
                                            } else if (selectedBpxComposerKey != null) {
                                                selectedBpxComposerKey = null
                                                stickerError = null
                                                composerStatusMessage = null
                                                pendingScriptPreview = null
                                                pendingScriptChoices = null
                                            } else {
                                                closeEmojiPanelForKeyboard()
                                            }
                                        },
                                        enabled = canInputComment && !isSending,
                                        modifier = Modifier.size(layoutPolicy.toolbarToolButtonSizeDp.dp)
                                    ) {
                                        AppIcon(
                                            imageVector = Icons.Filled.Face,
                                            contentDescription = stringResource(R.string.w10v_emoji),
                                            tint = if (showEmojiPanel && selectedBpxComposerKey == null) {
                                                AppContentColors.accent()
                                            } else {
                                                AppContentColors.secondaryText()
                                            },
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }

                                    AppIconButton(
                                        onClick = {
                                            insertTextAtCursor("@")
                                            closeEmojiPanelForKeyboard()
                                            showMentionPanel = true
                                            mentionSearchText = ""
                                            onMentionSearchQueryChange?.invoke("")
                                        },
                                        enabled = canInputComment && !isSending,
                                        modifier = Modifier.size(layoutPolicy.toolbarToolButtonSizeDp.dp)
                                    ) {
                                        AppIcon(
                                            imageVector = Icons.Outlined.AlternateEmail,
                                            contentDescription = stringResource(R.string.w10v_mention_user),
                                            tint = AppContentColors.secondaryText(),
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }

                                    if (showProgressInsert) {
                                        AppIconButton(
                                            onClick = {
                                                insertTextAtCursor(resolveCommentProgressInsertText(currentVideoPositionMsProvider()))
                                                closeEmojiPanelForKeyboard()
                                                showMentionPanel = false
                                            },
                                            enabled = canInputComment && !isSending,
                                            modifier = Modifier.size(layoutPolicy.toolbarToolButtonSizeDp.dp)
                                        ) {
                                            AppIcon(
                                                imageVector = Icons.Outlined.Schedule,
                                                contentDescription = stringResource(R.string.w10v_insert_timestamp),
                                                tint = AppContentColors.secondaryText(),
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                    }

                                    if (allowImageAttachment) {
                                        AppIconButton(
                                            onClick = {
                                                imagePickerDraftKey = draftKey
                                                imagePickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            enabled = canInputComment && !isSending,
                                            modifier = Modifier.size(layoutPolicy.toolbarToolButtonSizeDp.dp)
                                        ) {
                                            AppIcon(
                                                imageVector = Icons.Outlined.Image,
                                                contentDescription = stringResource(R.string.w10v_image),
                                                tint = AppContentColors.secondaryText(),
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                    }
                                }

                                if (bpxComposerTabs.isNotEmpty()) {
                                    val composerOpen = showEmojiPanel && selectedBpxComposerKey != null
                                    AppIconButton(
                                        onClick = {
                                            if (!composerOpen) {
                                                selectedBpxComposerKey = selectedBpxComposerKey
                                                    ?.takeIf { key -> bpxComposerTabs.any { it.stableKey == key } }
                                                    ?: bpxComposerTabs.first().stableKey
                                                stickerError = null
                                                composerStatusMessage = null
                                                pendingScriptPreview = null
                                                pendingScriptChoices = null
                                                imeHandoff.clearHandoff()
                                                focusManager.clearFocus(force = true)
                                                keyboardController?.hide()
                                                showMentionPanel = false
                                                showEmojiPanel = true
                                            } else {
                                                closeEmojiPanelForKeyboard()
                                            }
                                        },
                                        enabled = canInputComment && !isSending,
                                        modifier = Modifier.size(layoutPolicy.toolbarToolButtonSizeDp.dp),
                                    ) {
                                        AppIcon(
                                            imageVector = com.android.purebilibili.feature.settings.rememberSettingsVector(
                                                if (composerOpen) R.drawable.ph_puzzle_piece_fill_24 else R.drawable.ph_puzzle_piece_24,
                                                if (composerOpen) R.drawable.ms_extension_fill_24 else R.drawable.ms_extension_24,
                                            ),
                                            contentDescription = "扩展键盘",
                                            tint = if (composerOpen) AppContentColors.accent() else AppContentColors.secondaryText(),
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                // 发送按钮
                                AppButton(
                                    onClick = {
                                        if (canSendDraft()) {
                                            val message = textFieldValue.text.trim()
                                            val images = if (latestAllowImages) selectedImageUris else emptyList()
                                            val sync = latestAllowSync && isForwardToDynamic
                                            keyboardController?.hide()
                                            focusManager.clearFocus(force = true)
                                            // 恢复出的输入可能比宿主草稿更新。相同时保留原实例，供发送回执精确清理。
                                            if (initialText != textFieldValue.text || initialMentions != mentions ||
                                                initialImageUris != images || initialSyncToDynamic != sync
                                            ) {
                                                onDraftChange(textFieldValue.text, images, sync, mentions)
                                            }
                                            latestSend(message, images, sync)
                                        }
                                    },
                                    enabled = canSendDraft(),
                                    shape = AppShapes.container(ContainerLevel.Floating),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = resolveFilledButtonContainerColor(MaterialTheme.colorScheme),

                                        contentColor = resolveFilledButtonContentColor(MaterialTheme.colorScheme), // 应该是粉色
                                        disabledContainerColor = AppContentColors.accent().copy(alpha = 0.3f)
                                    ),
                                    contentPadding = PaddingValues(horizontal = layoutPolicy.sendButtonHorizontalPaddingDp.dp, vertical = 0.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    if (isSending) {
                                        AppCircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = AppContentColors.onAccent()
                                        )
                                    } else {
                                        AppText(
                                            text = stringResource(R.string.w10v_publish),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            if (!canInputComment) {
                                AppText(
                                    text = stringResource(R.string.w10v_comments_disabled_notice),
                                    color = AppContentColors.secondaryText(),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }

                            // 3. 表情面板區域
                            if (showEmojiPanel) {
                                val activeBpxComposerTab = bpxComposerTabs.firstOrNull {
                                    it.stableKey == selectedBpxComposerKey
                                }
                                val apiKaomojiPackage = remember(emotePackages) {
                                    emotePackages.firstOrNull { it.text == "颜文字" }
                                }
                                val selectedEmotePackage = if (activeBpxComposerTab != null) {
                                    null
                                } else when {
                                    currentTab == -1L -> apiKaomojiPackage
                                    currentTab == -2L && skinEmojiImages.isNotEmpty() -> null
                                    else -> emotePackages.firstOrNull { it.id == currentTab }
                                        ?: emotePackages.firstOrNull { it.id == 1L }
                                        ?: emotePackages.firstOrNull()
                                }
                                val selectedEmoteTabKey = activeBpxComposerTab?.stableKey
                                    ?: selectedEmotePackage?.let { "pkg:${it.id}" }
                                    ?: if (currentTab == -2L && skinEmojiImages.isNotEmpty()) "skin" else "kaomoji"
                                val showingKaomojis = activeBpxComposerTab == null && (
                                    selectedEmoteTabKey == "kaomoji" ||
                                        selectedEmotePackage?.text == "颜文字"
                                    )
                                val lfmtEmoteCtx = LocalContext.current
                                val emoteTabOptions = remember(
                                    emotePackages,
                                    skinEmojiImages.isNotEmpty(),
                                    bpxComposerTabs,
                                    lfmtEmoteCtx,
                                ) {
                                    buildList {
                                        val native = buildList {
                                            emotePackages.forEach { pkg ->
                                                val label = when (pkg.id) {
                                                    2L -> lfmtEmoteCtx.getString(R.string.w10v_emote_tv)
                                                    53L -> lfmtEmoteCtx.getString(R.string.w10v_emote_hotwords)
                                                    else -> pkg.text
                                                }
                                                add(AppSegmentOption("pkg:${pkg.id}", label) to commentEmoteTabPriority(pkg.id))
                                            }
                                            if (apiKaomojiPackage == null) {
                                                add(AppSegmentOption("kaomoji", lfmtEmoteCtx.getString(R.string.w10v_emote_kaomoji)) to commentEmoteTabPriority(-1L))
                                            }
                                            if (skinEmojiImages.isNotEmpty()) {
                                                add(AppSegmentOption("skin", lfmtEmoteCtx.getString(R.string.w10v_emote_skins)) to commentEmoteTabPriority(-2L))
                                            }
                                        }.sortedBy { it.second }.map { it.first }
                                        addAll(native)
                                        bpxComposerTabs.forEach { extTab ->
                                            add(AppSegmentOption(extTab.stableKey, extTab.tab.title))
                                        }
                                    }
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(bottomSlotHeightDp.dp)
                                        .testTag("comment_emote_panel")
                                        .padding(top = 8.dp)
                                ) {
                                    DisableSelection {
                                        AppThemeAdaptiveTabRow(
                                            role = AppTabRowRole.SECONDARY,
                                            centerContent = false,
                                            options = emoteTabOptions,
                                            selectedValue = selectedEmoteTabKey,
                                            onSelectionChange = { key ->
                                                stickerError = null
                                                composerStatusMessage = null
                                                pendingScriptPreview = null
                                                pendingScriptChoices = null
                                                when {
                                                    key.startsWith("bpx:") -> selectedBpxComposerKey = key
                                                    key == "kaomoji" -> {
                                                        selectedBpxComposerKey = null
                                                        currentTab = -1L
                                                    }
                                                    key == "skin" -> {
                                                        selectedBpxComposerKey = null
                                                        currentTab = -2L
                                                    }
                                                    key.startsWith("pkg:") -> {
                                                        selectedBpxComposerKey = null
                                                        currentTab = key.removePrefix("pkg:").toLongOrNull() ?: 1L
                                                    }
                                                }
                                            },
                                            height = 48.dp,
                                            scrollable = true,
                                            liquidGlassAllowHorizontalOverflow = false,
                                            dragSelectionEnabled = true,
                                        )
                                    }

                                    // 内容区域
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .testTag("comment_emote_content")
                                            .padding(horizontal = 8.dp, vertical = 8.dp)
                                    ) {
                                        if (activeBpxComposerTab != null) {
                                                BpxComposerPanelContent(
                                                resolvedTab = activeBpxComposerTab,
                                                enabled = canInputComment && !isSending,
                                                allowImageAttachment = allowImageAttachment,
                                                loadingStickerUrl = loadingStickerUrl,
                                                runningScriptLabel = runningScriptLabel,
                                                statusMessage = composerStatusMessage,
                                                stickerError = stickerError,
                                                pendingPreview = pendingScriptPreview,
                                                pendingChoices = pendingScriptChoices,
                                                canUndo = composerUndoStack.isNotEmpty(),
                                                onKeyClick = ::applyComposerKey,
                                                onStickerClick = ::attachComposerSticker,
                                                onApplyPreview = {
                                                    val pending = pendingScriptPreview ?: return@BpxComposerPanelContent
                                                    pendingScriptPreview = null
                                                    if (pending.replacementText.length <= BpxComposerPolicy.MAX_COMMENT_LENGTH) {
                                                        composerUndoStack = (composerUndoStack + (textFieldValue to mentions))
                                                            .takeLast(BpxComposerPolicy.MAX_UNDO_STEPS)
                                                        updateTextFieldValue(commentDraftTextFieldValue(pending.replacementText))
                                                    }
                                                },
                                                onDismissPreview = { pendingScriptPreview = null },
                                                onSelectChoice = { tab: ResolvedBpxComposerTab, choice: BpxComposerChoice ->
                                                    pendingScriptChoices = null
                                                    when {
                                                        !choice.imageUrl.isNullOrBlank() -> {
                                                            attachComposerSticker(
                                                                tab,
                                                                BpxComposerKey(label = choice.label, imageUrl = choice.imageUrl),
                                                            )
                                                        }
                                                        choice.replaceText != null -> {
                                                            if (choice.replaceText.length > BpxComposerPolicy.MAX_COMMENT_LENGTH) {
                                                                stickerError = "建议改写结果超过 ${BpxComposerPolicy.MAX_COMMENT_LENGTH} 字上限"
                                                            } else {
                                                                pendingScriptPreview = BpxComposerPendingPreview(
                                                                    sourceLabel = choice.label,
                                                                    replacementText = choice.replaceText,
                                                                )
                                                            }
                                                        }
                                                        choice.insertText != null -> {
                                                            applyComposerKey(
                                                                tab,
                                                                BpxComposerKey(label = choice.label, insert = choice.insertText),
                                                            )
                                                        }
                                                    }
                                                },
                                                onDismissChoices = { pendingScriptChoices = null },
                                            )
                                        } else if (showingKaomojis) {
                                            CommentKaomojiGrid(
                                                emotes = selectedEmotePackage?.let { it.emote.orEmpty() },
                                                enabled = canInputComment && !isSending,
                                                onChoose = ::insertTextAtCursor,
                                            )
                                        } else if (selectedEmoteTabKey == "skin" && skinEmojiImages.isNotEmpty()) {
                                            val emotes = skinEmojiImages.toList()
                                            com.android.purebilibili.core.ui.components.AppLazyVerticalGrid(
                                                columns = androidx.compose.foundation.lazy.grid.GridCells.Adaptive(60.dp),
                                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                items(emotes.size, key = { emotes[it].first }) { index ->
                                                    val (emoteText, imagePath) = emotes[index]
                                                    Column(
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        modifier = Modifier.clickable {
                                                            insertTextAtCursor(emoteText)
                                                        },
                                                    ) {
                                                        PageAwareAsyncImage(
                                                            model = File(imagePath),
                                                            contentDescription = emoteText,
                                                            modifier = Modifier.size(50.dp),
                                                        )
                                                        AppText(
                                                            text = emoteText.removePrefix("[").removeSuffix("]"),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = AppContentColors.secondaryText(),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            val pkg = selectedEmotePackage
                                            if (pkg == null) {
                                                Box(
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    AppText(
                                                        text = stringResource(R.string.w10v_no_emote_packages),
                                                        color = AppContentColors.secondaryText(),
                                                    )
                                                }
                                            } else {
                                                val emotes = pkg.emote.orEmpty()
                                                val compactEmotes = when (pkg.text) {
                                                    "小黄脸", "小电视", "tv_小电视" -> true
                                                    else -> false
                                                }
                                                val showEmoteLabels = pkg.id != 53L && !pkg.text.startsWith("热词系列")
                                                com.android.purebilibili.core.ui.components.AppLazyVerticalGrid(
                                                    columns = if (compactEmotes) {
                                                        androidx.compose.foundation.lazy.grid.GridCells.Fixed(8)
                                                    } else {
                                                        androidx.compose.foundation.lazy.grid.GridCells.Adaptive(60.dp)
                                                    },
                                                    verticalArrangement = Arrangement.spacedBy(if (compactEmotes) 8.dp else 12.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(if (compactEmotes) 4.dp else 12.dp),
                                                ) {
                                                    items(emotes.size, key = { emotes[it].id }) { i ->
                                                        val emote = emotes[i]
                                                        if (compactEmotes) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .aspectRatio(1f)
                                                                    .appDesktopFocusableItemVisuals()
                                                                    .clickable(role = Role.Button) {
                                                                        insertTextAtCursor(emote.text)
                                                                    },
                                                                contentAlignment = Alignment.Center,
                                                            ) {
                                                                PageAwareAsyncImage(
                                                                    model = emote.url,
                                                                    contentDescription = emote.text,
                                                                    modifier = Modifier.size(32.dp),
                                                                )
                                                            }
                                                        } else {
                                                            Column(
                                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                                modifier = Modifier.clickable {
                                                                    insertTextAtCursor(emote.text)
                                                                },
                                                            ) {
                                                                PageAwareAsyncImage(
                                                                    model = emote.url,
                                                                    contentDescription = emote.text,
                                                                    modifier = Modifier.size(50.dp),
                                                                )
                                                                if (showEmoteLabels) {
                                                                    AppText(
                                                                        text = emote.text.removePrefix("[").removeSuffix("]"),
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = AppContentColors.secondaryText(),
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis,
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            } else if (bottomSlotHeightDp > 0) {
                                Spacer(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(bottomSlotHeightDp.dp)
                                )
                            }
                        }
                        // 浮层兄弟节点：绘制在内容之上，40dp 触控区不参与 Column 的宽高测量。
                        AppIconButton(
                            onClick = { inputExpanded = !inputExpanded },
                            enabled = inputActive,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(COMMENT_INPUT_EXPAND_BUTTON_SIZE_DP.dp)
                                .testTag("comment_composer_expand_toggle")
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.TopEnd
                            ) {
                                AppIcon(
                                    imageVector = if (inputExpanded) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                    contentDescription = stringResource(if (inputExpanded) R.string.w10v_collapse_input else R.string.w10v_expand_input),
                                    modifier = Modifier
                                        .padding(
                                            top = COMMENT_INPUT_EXPAND_ICON_INSET_DP.dp,
                                            end = COMMENT_INPUT_EXPAND_ICON_INSET_DP.dp
                                        )
                                        .size(COMMENT_INPUT_EXPAND_ICON_SIZE_DP.dp),
                                    tint = AppContentColors.secondaryText()
                                )
                            }
                        }
                        } // 外层浮层容器
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentKaomojiGrid(
    emotes: List<com.android.purebilibili.data.model.response.EmoteItem>?,
    enabled: Boolean,
    onChoose: (String) -> Unit,
) {
    com.android.purebilibili.core.ui.components.AppLazyVerticalGrid(
        columns = androidx.compose.foundation.lazy.grid.GridCells.Adaptive(100.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("comment_kaomoji_grid"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(
            count = emotes?.size ?: COMMENT_INPUT_KAOMOJIS.size,
            key = { index -> emotes?.get(index)?.id ?: COMMENT_INPUT_KAOMOJIS[index] },
        ) { index ->
            val kaomoji = emotes?.get(index)?.text ?: COMMENT_INPUT_KAOMOJIS[index]
            Box(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .appDesktopFocusableItemVisuals()
                    .clip(AppShapes.container(ContainerLevel.Tag))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                    .clickable(enabled = enabled, role = Role.Button) {
                        onChoose(kaomoji)
                    }
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                AppText(
                    text = kaomoji,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun CommentMentionSearchPanel(
    selectionKey: String,
    query: String,
    onQueryChange: (String) -> Unit,
    users: List<MentionSearchUser>,
    isLoading: Boolean,
    errorMessage: String?,
    onConfirm: (List<MentionSearchUser>) -> Boolean,
    modifier: Modifier = Modifier
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    var selected by remember(selectionKey) { mutableStateOf<List<MentionSearchUser>>(emptyList()) }
    var insertionError by remember(selectionKey) { mutableStateOf(false) }
    fun toggle(user: MentionSearchUser) {
        selected = if (selected.any { it.uid == user.uid }) selected.filterNot { it.uid == user.uid }
        else selected + user
        insertionError = false
    }
    AppSurface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 280.dp),
        shape = AppShapes.container(ContainerLevel.Chip),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            AppOutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .appSearchElasticPress(),
                singleLine = true,
                leadingIcon = {
                    AppIcon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                placeholder = { AppText(stringResource(R.string.w10v_search_friends_hint)) },
                textStyle = MaterialTheme.typography.bodySmall,
                shape = AppShapes.container(ContainerLevel.Card),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.56f),
                    focusedBorderColor = AppContentColors.accent(),
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                )
            )

            when {
                isLoading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppCircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        AppText(
                            text = stringResource(R.string.w10v_searching_friends),
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText()
                        )
                    }
                }

                errorMessage != null -> {
                    AppText(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }

                users.isEmpty() -> {
                    AppText(
                        text = stringResource(if (query.isBlank()) R.string.w10v_enter_friend_name_hint else R.string.w10v_no_matching_users),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                    ) {
                        items(users, key = { it.uid }, contentType = { "mention_user" }) { user ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .toggleable(
                                        value = selected.any { it.uid == user.uid },
                                        role = Role.Checkbox,
                                        onValueChange = { toggle(user) },
                                    )
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PageAwareAsyncImage(
                                    model = user.face,
                                    contentDescription = user.name,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(AppShapes.container(ContainerLevel.Card))
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(
                                    modifier = Modifier.weight(1f)
                                ) {
                                    AppText(
                                        text = user.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = AppContentColors.primaryText(),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    AppText(
                                        text = stringResource(R.string.w10v_fans_count_fmt, com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, user.fans.toLong())),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppContentColors.secondaryText(),
                                        maxLines = 1
                                    )
                                }
                                AppCheckbox(checked = selected.any { it.uid == user.uid }, onCheckedChange = null)
                            }
                        }
                    }
                }
            }
            if (selected.isNotEmpty()) LazyRow(Modifier.fillMaxWidth()) {
                items(selected, key = { it.uid }, contentType = { "selected_mention" }) { user ->
                    AppTextButton(onClick = { toggle(user) }) { AppText("${user.name} ×") }
                }
            }
            if (insertionError) AppText(stringResource(R.string.w10v_mention_over_1000_err))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                AppTextButton(onClick = { selected = emptyList(); insertionError = false }, enabled = selected.isNotEmpty()) {
                    AppText(stringResource(R.string.w10v_clear))
                }
                Spacer(Modifier.weight(1f))
                AppTextButton(onClick = { insertionError = !onConfirm(selected) }, enabled = selected.isNotEmpty()) {
                    AppText(stringResource(R.string.w10v_insert_mentions_fmt, selected.size))
                }
            }
        }
    }
}
