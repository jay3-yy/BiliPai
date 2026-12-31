package com.android.purebilibili.feature.dynamic.components

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.android.purebilibili.feature.video.ui.components.CommentEmoteTextField
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppContentColors

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.android.purebilibili.core.ui.components.appCombinedClickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Poll
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import com.android.purebilibili.core.ui.components.AppLazyRow as LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import java.util.Calendar
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.rememberAppDeleteIcon
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppImePanelHandoffState
import com.android.purebilibili.core.ui.components.BindImePanelHandoffObserver
import com.android.purebilibili.core.util.PickMultipleGalleryVisualMedia
import com.android.purebilibili.data.model.response.DynamicCreatedReserve
import com.android.purebilibili.data.model.response.DynamicCreatedVote
import com.android.purebilibili.data.model.response.DynamicReplyOption
import com.android.purebilibili.data.model.response.DynamicPublishDraft
import com.android.purebilibili.data.model.response.DynamicPublishToken
import com.android.purebilibili.data.model.response.DynamicRichTextIssue
import com.android.purebilibili.data.model.response.DynamicUnlocatedRichText
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

private const val MAX_DYNAMIC_IMAGES = 18

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun DynamicPublishComposer(
    initialDraft: DynamicPublishDraft,
    isEditing: Boolean,
    submitting: Boolean,
    errorMessage: String?,
    replyOid: Long? = null,
    replyType: Int = 0,
    draftAccountId: Long? = null,
    draftKey: String = "main",
    onDismiss: () -> Unit,
    onSubmit: (DynamicPublishDraft) -> Unit
) {
    val context = LocalContext.current
    var textValue by remember(initialDraft) { mutableStateOf(TextFieldValue(initialDraft.text, TextRange(initialDraft.text.length))) }
    val text = textValue.text
    var title by remember(initialDraft) { mutableStateOf(initialDraft.title) }
    var imageUris by remember(initialDraft) { mutableStateOf(initialDraft.imageUris) }
    var vote by remember(initialDraft) {
        mutableStateOf(
            initialDraft.voteId.takeIf { it > 0L }?.let {
                DynamicCreatedVote(it, initialDraft.voteTitle.ifBlank { context.getString(R.string.w11_vote) })
            }
        )
    }
    var reserve by remember(initialDraft) {
        mutableStateOf(
            initialDraft.reserveId.takeIf { it > 0L }?.let {
                DynamicCreatedReserve(it, context.getString(R.string.w11_reserve))
            }
        )
    }
    val originalTokens = remember(initialDraft) { initialDraft.richTokens ?: initialDynamicComposerTokens(initialDraft) }
    var richTokens by remember(initialDraft) { mutableStateOf(originalTokens) }
    var richTextIssues by remember(initialDraft) { mutableStateOf(initialDraft.unresolvedRichTextRanges) }
    val originalUnlocatedItems = remember(initialDraft) {
        initialDraft.unlocatedRichTextItems.ifEmpty {
            if (initialDraft.hasUnlocatedRichText || (initialDraft.hasUnresolvedRichText && initialDraft.unresolvedRichTextRanges.isEmpty()))
                listOf(DynamicUnlocatedRichText(context.getString(R.string.w11_unlocated_at_or_emoji))) else emptyList()
        }
    }
    var unlocatedItems by remember(initialDraft) { mutableStateOf(originalUnlocatedItems) }
    var pendingUnlocatedIndex by remember(initialDraft) { mutableStateOf<Int?>(null) }
    val hasUnlocatedRichText = unlocatedItems.isNotEmpty()
    val hasUnresolvedRichText = hasUnlocatedRichText || richTextIssues.isNotEmpty()
    var mentions by remember(initialDraft) { mutableStateOf(initialDraft.mentions) }
    var emotes by remember(initialDraft) { mutableStateOf(initialDraft.emotes) }
    var topic by remember(initialDraft) { mutableStateOf(initialDraft.topic) }
    var privatePublish by remember(initialDraft) { mutableStateOf(initialDraft.private) }
    var publishAtSeconds by remember(initialDraft) { mutableStateOf(initialDraft.publishAtSeconds) }
    var replyOption by remember(initialDraft) { mutableStateOf(initialDraft.replyOption) }
    var loadedReplyOption by remember(replyOid, replyType) { mutableStateOf<DynamicReplyOption?>(null) }
    LaunchedEffect(replyOid, replyType) {
        if (isEditing && replyOid != null && replyOid > 0 && replyType > 0) {
            try {
                val response = com.android.purebilibili.core.network.NetworkModule.dynamicApi.getReplyInteractionStatus(replyOid, replyType)
                val data = response.data
                val replyStatus = data?.up_reply
                val selectionStatus = data?.up_reply_selection
                if (response.code == 0 && replyStatus != null && selectionStatus != null) {
                    loadedReplyOption = when {
                        replyStatus.status != 1 -> DynamicReplyOption.CLOSED
                        selectionStatus.status == 1 -> DynamicReplyOption.SELECTED
                        else -> DynamicReplyOption.ALLOW
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                loadedReplyOption = null
            }
        }
    }
    var previewImage by remember { mutableStateOf<String?>(null) }
    val previewPageMotion = remember { ImagePreviewPageMotion() }
    var cropImage by remember { mutableStateOf<String?>(null) }
    var showReplyMenu by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showUnresolvedRichTextDialog by remember { mutableStateOf(false) }
    var savingDraft by remember { mutableStateOf(false) }
    var draftError by remember { mutableStateOf<String?>(null) }
    val draftScope = rememberCoroutineScope()
    var scheduleError by remember { mutableStateOf<String?>(null) }
    var showSchedulePicker by remember { mutableStateOf(false) }
    var showVoteDialog by remember { mutableStateOf(false) }
    var showReserveDialog by remember { mutableStateOf(false) }
    var showMentionDialog by remember { mutableStateOf(false) }
    var mentionTrigger by remember { mutableStateOf<Int?>(null) }
    var showTopicDialog by remember { mutableStateOf(false) }
    var showEmotePanel by remember { mutableStateOf(false) }
    var showMorePanel by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val bodyFocus = remember { FocusRequester() }
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val composerWindowSizeClass = com.android.purebilibili.core.util.LocalWindowSizeClass.current
    val customPanelVisible = showEmotePanel || showMorePanel
    val imeHandoff = remember(configuration.orientation) { AppImePanelHandoffState() }
    val fallbackPanelHeightDp = if (composerWindowSizeClass.isTablet) 300 else 170
    val panelHeightDp = imeHandoff.resolvePanelHeightDp(
        fallbackHeightDp = fallbackPanelHeightDp,
        availableHeightDp = composerWindowSizeClass.heightDp.value.toInt(),
    )
    val bottomSlotHeightDp = imeHandoff.resolveSlotHeightDp(
        showPanel = customPanelVisible,
        panelHeightDp = panelHeightDp,
        imeSpaceReservedByHost = true,
    )
    var restoreKeyboard by remember { mutableStateOf(false) }
    fun closeCustomPanelForKeyboard(requestFocusAndShow: Boolean = false) {
        if (customPanelVisible) {
            imeHandoff.beginHandoffToKeyboard(panelHeightDp)
            showEmotePanel = false
            showMorePanel = false
            restoreKeyboard = requestFocusAndShow
        }
    }
    fun togglePanel(emote: Boolean) {
        val closing = if (emote) showEmotePanel else showMorePanel
        if (closing) {
            closeCustomPanelForKeyboard(requestFocusAndShow = true)
        } else {
            imeHandoff.clearHandoff()
            restoreKeyboard = false
            focusManager.clearFocus()
            keyboard?.hide()
            showEmotePanel = emote
            showMorePanel = !emote
        }
    }
    LaunchedEffect(customPanelVisible, restoreKeyboard) {
        if (!customPanelVisible && restoreKeyboard) {
            bodyFocus.requestFocus()
            keyboard?.show()
            restoreKeyboard = false
        }
    }
    var showVisibilityMenu by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(
        PickMultipleGalleryVisualMedia(maxItems = MAX_DYNAMIC_IMAGES)
    ) { uris ->
        if (uris.isNotEmpty()) {
            imageUris = (imageUris + uris.map { it.toString() }).distinct().take(MAX_DYNAMIC_IMAGES)
        }
    }

    val latestSubmitting by rememberUpdatedState(submitting)
    val latestSubmit by rememberUpdatedState(onSubmit)
    // 弹层按钮可能沿用首次组合的点击回调。显示和点击都从编辑状态取值。
    fun canPublish() = !latestSubmitting && !savingDraft &&
        (textValue.text.isNotBlank() || imageUris.isNotEmpty() || vote != null || reserve != null)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden },
    )
    fun currentDraft(): DynamicPublishDraft = DynamicPublishDraft(
                text = textValue.text,
                title = title,
                imageUris = imageUris,
                voteId = vote?.voteId ?: 0L,
                voteTitle = vote?.title.orEmpty(),
                reserveId = reserve?.reserveId ?: 0L,
                private = privatePublish,
                mentions = mentions,
                emotes = emotes,
                topic = topic,
                existingImages = initialDraft.existingImages.filter { it.img_src in imageUris },
                publishAtSeconds = publishAtSeconds,
                replyOption = replyOption,
                richTokens = richTokens,
                hasUnresolvedRichText = unlocatedItems.isNotEmpty() || richTextIssues.isNotEmpty(),
                unresolvedRichTextRanges = richTextIssues,
                hasUnlocatedRichText = unlocatedItems.isNotEmpty(),
                unlocatedRichTextItems = unlocatedItems,
            )
    fun submitDraft(confirmedPlainText: Boolean = false) {
        if (!canPublish()) return
        val draft = currentDraft()
        if (draft.hasUnresolvedRichText && !confirmedPlainText) {
            showUnresolvedRichTextDialog = true
        } else {
            latestSubmit(draft)
        }
    }

    fun requestDismiss() {
        if (latestSubmitting || savingDraft) return
        if (customPanelVisible) {
            imeHandoff.clearHandoff()
            restoreKeyboard = false
            showEmotePanel = false
            showMorePanel = false
            return
        }
        val changed = textValue.text != initialDraft.text || title != initialDraft.title ||
            imageUris != initialDraft.imageUris || vote?.voteId != initialDraft.voteId.takeIf { it > 0L } ||
            reserve?.reserveId != initialDraft.reserveId.takeIf { it > 0L } ||
            topic != initialDraft.topic || privatePublish != initialDraft.private ||
            publishAtSeconds != initialDraft.publishAtSeconds || replyOption != initialDraft.replyOption || richTokens != originalTokens ||
            richTextIssues != initialDraft.unresolvedRichTextRanges || unlocatedItems != originalUnlocatedItems
        if (changed) {
            keyboard?.hide()
            showDiscardDialog = true
        } else {
            onDismiss()
        }
    }

    // Keep each theme's native modal host and the shared window backdrop policy.
    com.android.purebilibili.core.ui.AppModalBottomSheet(
        onDismissRequest = ::requestDismiss,
        sheetState = sheetState,
        sheetSurfaceModifier = previewPageMotion.backdropModifier,
        containerColor = AppSurfaceTokens.background(),
        dragHandle = null,
        dismissOnBackPress = false,
        sheetGesturesEnabled = false,
    ) {
        BindImePanelHandoffObserver(
            state = imeHandoff,
            active = !submitting,
            showPanel = customPanelVisible,
        )
        com.android.purebilibili.core.ui.AppModalSheetNavigationHost(
            dismissOnBackPress = true,
            onDismissRequest = ::requestDismiss,
        ) { backModifier ->
            Column(
                modifier = Modifier
                    .then(backModifier)
                    .fillMaxWidth()
                    .fillMaxHeight(),
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 66.dp)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AppText(
                        stringResource(if (isEditing) R.string.w11_edit_dynamic else R.string.w11_publish_dynamic),
                        modifier = Modifier.padding(horizontal = 88.dp),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        ),
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                    val topBarGlassEnabled = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
                    androidx.compose.runtime.CompositionLocalProvider(
                        com.android.purebilibili.core.ui.components.LocalAppTopBarIconDecorationEnabled provides topBarGlassEnabled,
                        com.android.purebilibili.core.ui.components.LocalAppTopBarSurfaceColor provides AppSurfaceTokens.background(),
                    ) {
                        AppIconButton(
                            onClick = ::requestDismiss,
                            enabled = !submitting && !savingDraft,
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .then(if (topBarGlassEnabled) Modifier else Modifier.size(48.dp)),
                        ) {
                            if (topBarGlassEnabled) {
                                AppIcon(
                                    rememberAppBackIcon(),
                                    contentDescription = stringResource(R.string.w11_back),
                                    tint = AppContentColors.primaryText(),
                                    modifier = Modifier.size(20.dp),
                                )
                            } else {
                                AppSurface(
                                    modifier = Modifier.size(36.dp),
                                    shape = AppShapes.container(ContainerLevel.Pill),
                                    color = AppSurfaceTokens.surfaceContainerHigh(),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        AppIcon(
                                            rememberAppBackIcon(),
                                            contentDescription = stringResource(R.string.w11_back),
                                            tint = AppContentColors.primaryText(),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    AppButton(
                        onClick = { submitDraft() },
                        enabled = canPublish(),
                        modifier = Modifier.align(Alignment.CenterEnd),
                        shape = AppShapes.container(ContainerLevel.Pill),
                    ) {
                        AppText(
                            when {
                                submitting && isEditing -> stringResource(R.string.w11_saving_dots)
                                submitting -> stringResource(R.string.w11_publishing_dots)
                                isEditing -> stringResource(R.string.w11_save)
                                publishAtSeconds != null -> stringResource(R.string.w11_schedule_publish)
                                else -> stringResource(R.string.w11_publish)
                            },
                            maxLines = 1,
                        )
                    }
                }

                errorMessage?.let {
                    AppText(
                        text = it,
                        color = AppContentColors.error(),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
                        maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppTextButton(onClick = { showTopicDialog = true }, enabled = !submitting, modifier = Modifier.weight(1f, fill = false)) {
                                AppText(topic?.name?.let { "#$it#" } ?: stringResource(R.string.w11_select_topic_hint), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            }
                            if (topic != null) {
                                AppIconButton(onClick = { topic = null }, enabled = !submitting) {
                                    AppIcon(rememberAppDeleteIcon(), contentDescription = stringResource(R.string.w11_remove_topic))
                                }
                            }
                        }
                        com.android.purebilibili.core.ui.ProvideAppHapticScene(com.android.purebilibili.core.ui.AppHapticScene.TEXT) {
                            androidx.compose.foundation.text.BasicTextField(
                                value = title,
                                onValueChange = { if (!submitting) title = it.take(20) },
                                modifier = Modifier.fillMaxWidth().onFocusChanged {
                                    if (it.isFocused) closeCustomPanelForKeyboard()
                                },
                                enabled = !submitting,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = AppContentColors.primaryText(),
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                ),
                                cursorBrush = androidx.compose.ui.graphics.SolidColor(AppContentColors.accent()),
                                singleLine = true,
                                decorationBox = { field ->
                                    Box {
                                        if (title.isEmpty()) AppText(
                                            stringResource(R.string.w11_title_optional_20),
                                            color = AppContentColors.secondaryText(),
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                            ),
                                        )
                                        field()
                                    }
                                },
                            )
                        }
                        CommentEmoteTextField(
                            value = textValue,
                            onValueChange = { next ->
                                if (!submitting) {
                                    richTokens = updateDynamicComposerTokens(textValue.text, next.text, richTokens)
                                    richTextIssues = updateDynamicRichTextIssues(textValue.text, next.text, richTextIssues)
                                    val caret = next.selection.start
                                    if (next.text.length == textValue.text.length + 1 &&
                                        next.selection.collapsed && caret > 0 && next.text[caret - 1] == '@') {
                                        mentionTrigger = caret - 1
                                        showMentionDialog = true
                                    }
                                    textValue = next
                                }
                            },
                            emoteUrls = DynamicEmoteCatalog.snapshot(),
                            enabled = !submitting,
                            readOnly = submitting || customPanelVisible,
                            hint = stringResource(R.string.w11_composer_hint),
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = AppContentColors.primaryText()),
                            hintColor = AppContentColors.secondaryText(),
                            cursorColor = AppContentColors.accent(),
                            onBeginEditing = { closeCustomPanelForKeyboard() },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp).focusRequester(bodyFocus),
                        )
                        if (hasUnresolvedRichText) {
                            val examples = richTextIssues.mapNotNull { issue ->
                                if (issue.start >= 0 && issue.end <= text.length && issue.start < issue.end) text.substring(issue.start, issue.end) else null
                            }.distinct().take(3)
                            AppText(
                                text = if (examples.isEmpty()) stringResource(R.string.w11_unlocated_warn_plain)
                                    else stringResource(R.string.w11_unlocated_warn_fmt, examples.joinToString("、")),
                                color = AppContentColors.error(),
                            )
                            unlocatedItems.forEachIndexed { index, item ->
                                AppTextButton(onClick = { pendingUnlocatedIndex = index }, enabled = !submitting && !savingDraft) {
                                    AppText(stringResource(R.string.w11_item_check_fmt, item.label))
                                }
                            }
                        }
                        if (vote != null) {
                            PublishAttachedItem(
                                label = stringResource(R.string.w11_vote_colon_fmt, vote?.title.orEmpty()),
                                onEdit = { showVoteDialog = true },
                                onRemove = { vote = null },
                                enabled = !submitting,
                            )
                        }
                        if (reserve != null) {
                            PublishAttachedItem(
                                label = stringResource(R.string.w11_reserve_colon_fmt, reserve?.title.orEmpty()),
                                onEdit = { showReserveDialog = true },
                                onRemove = { reserve = null },
                                enabled = !submitting,
                            )
                        }
                        Spacer(Modifier.height(11.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                AppTextButton(
                                    onClick = { if (publishAtSeconds != null) { publishAtSeconds = null; scheduleError = null } else showSchedulePicker = true },
                                    enabled = !submitting && !isEditing && !privatePublish,
                                ) {
                                    AppText(publishAtSeconds?.let {
                                        java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(it * 1000)) + " ×"
                                    } ?: stringResource(R.string.w11_schedule_publish), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                }
                            }
                            Column(horizontalAlignment = Alignment.Start) {
                                com.android.purebilibili.core.ui.components.AppGlassMenuAnchor(onOpen = { showReplyMenu = true }, enabled = !submitting) {
                                    AppTextButton(onClick = { showReplyMenu = true }, enabled = !submitting) {
                                        AppIcon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(19.dp))
                                        AppText(when (replyOption ?: loadedReplyOption) {
                                            DynamicReplyOption.ALLOW -> stringResource(R.string.w11_allow_comments)
                                            DynamicReplyOption.CLOSED -> stringResource(R.string.w11_disable_comments)
                                            DynamicReplyOption.SELECTED -> stringResource(R.string.w11_selected_comments)
                                            null -> stringResource(R.string.w11_comment_settings)
                                        })
                                        AppIcon(Icons.Outlined.ChevronRight, contentDescription = null, modifier = Modifier.size(20.dp))
                                    }
                                    AppDropdownMenu(expanded = showReplyMenu, onDismissRequest = { showReplyMenu = false }) {
                                        listOf(DynamicReplyOption.ALLOW to stringResource(R.string.w11_allow_comments), DynamicReplyOption.CLOSED to stringResource(R.string.w11_disable_comments), DynamicReplyOption.SELECTED to stringResource(R.string.w11_selected_comments)).forEach { (option, label) ->
                                            AppDropdownMenuItem(text = { AppText(label) }, onClick = { replyOption = option; showReplyMenu = false })
                                        }
                                    }
                                }
                                com.android.purebilibili.core.ui.components.AppGlassMenuAnchor(onOpen = { showVisibilityMenu = true }, enabled = !submitting) {
                                    AppTextButton(
                                        onClick = { showVisibilityMenu = true },
                                        enabled = !submitting,
                                    ) {
                                        AppIcon(
                                            if (privatePublish) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                            contentDescription = null,
                                        )
                                        AppText(stringResource(if (privatePublish) R.string.w11_only_self_visible else R.string.w11_everyone_visible))
                                        AppIcon(Icons.Outlined.ChevronRight, contentDescription = null, modifier = Modifier.size(20.dp))
                                    }
                                    AppDropdownMenu(
                                        expanded = showVisibilityMenu,
                                        onDismissRequest = { showVisibilityMenu = false },
                                    ) {
                                        AppDropdownMenuItem(
                                            text = { AppText(stringResource(R.string.w11_everyone_visible)) },
                                            onClick = { privatePublish = false; showVisibilityMenu = false },
                                        )
                                        AppDropdownMenuItem(
                                            text = { AppText(stringResource(R.string.w11_only_self_visible)) },
                                            onClick = { privatePublish = true; showVisibilityMenu = false },
                                            enabled = publishAtSeconds == null,
                                        )
                                    }
                                }
                            }
                        }
                        scheduleError?.let { AppText(it, color = AppContentColors.error()) }
                        Spacer(Modifier.height(5.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
                        ) {
                            items(imageUris, key = { it }) { uri ->
                                Box {
                                    PageAwareAsyncImage(
                                        model = uri,
                                        contentDescription = stringResource(R.string.w11_pending_image_cd),
                                        modifier = Modifier
                                            .size(100.dp)
                                            .clip(AppShapes.container(ContainerLevel.Chip))
                                            .appCombinedClickable(
                                                enabled = !submitting,
                                                onClick = { previewImage = uri },
                                                onLongClickLabel = stringResource(R.string.w11_remove_image),
                                                onLongClick = { imageUris = imageUris - uri },
                                            ),
                                        contentScale = ContentScale.Crop,
                                    )
                                    AppIconButton(
                                        onClick = { cropImage = uri },
                                        enabled = !submitting,
                                        modifier = Modifier.align(Alignment.BottomEnd).size(AppChromeSizeTokens.MinimumTouchTarget),
                                    ) {
                                        AppIcon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.w11_crop_image))
                                    }
                                    AppIconButton(
                                        onClick = { imageUris = imageUris - uri },
                                        enabled = !submitting,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(AppChromeSizeTokens.MinimumTouchTarget),
                                    ) {
                                        AppIcon(rememberAppDeleteIcon(), contentDescription = stringResource(R.string.w11_remove_image))
                                    }
                                }
                            }
                            if (imageUris.size < MAX_DYNAMIC_IMAGES) {
                                item {
                                    AppSurface(
                                        onClick = {
                                            picker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        enabled = !submitting,
                                        modifier = Modifier.size(100.dp),
                                        shape = AppShapes.container(ContainerLevel.Chip),
                                        color = AppSurfaceTokens.secondaryContainer(),
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            AppIcon(Icons.Outlined.Add, contentDescription = stringResource(R.string.w11_add_image))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIconButton(onClick = { togglePanel(true) }, enabled = !submitting) {
                        AppIcon(if (showEmotePanel) Icons.Outlined.Keyboard else Icons.Outlined.Mood,
                            contentDescription = stringResource(if (showEmotePanel) R.string.w11_input else R.string.w11_rich_text_emoji),
                            tint = if (showEmotePanel) AppContentColors.accent() else AppContentColors.secondaryText())
                    }
                    AppIconButton(onClick = { mentionTrigger = null; showMentionDialog = true }, enabled = !submitting) {
                        AppIcon(Icons.Outlined.AlternateEmail, contentDescription = stringResource(R.string.w11_rich_text_mention))
                    }
                    if (!isEditing) {
                        AppIconButton(onClick = { showVoteDialog = true }, enabled = !submitting) {
                            AppIcon(Icons.Outlined.Poll, contentDescription = stringResource(R.string.w11_vote))
                        }
                        AppIconButton(onClick = { togglePanel(false) }, enabled = !submitting) {
                            AppIcon(if (showMorePanel) Icons.Outlined.Keyboard else Icons.Outlined.AddCircleOutline,
                                contentDescription = stringResource(if (showMorePanel) R.string.w11_input else R.string.w11_more))
                        }
                    }
                }
                if (customPanelVisible) {
                    if (showEmotePanel) {
                        DynamicEmotePanel(Modifier.fillMaxWidth().height(bottomSlotHeightDp.dp), enabled = !submitting) { emote ->
                            emotes = (emotes + emote).distinct()
                            val start = textValue.selection.min
                            richTextIssues = replaceDynamicRichTextIssues(richTextIssues, start, textValue.selection.max, emote.length)
                            richTokens = replaceDynamicComposerTokens(richTokens, start, textValue.selection.max, emote.length) +
                                DynamicPublishToken(start, start + emote.length, 9, "", emote)
                            textValue = insertDynamicComposerToken(textValue, emote)
                        }
                    } else {
                        Column(Modifier.fillMaxWidth().height(bottomSlotHeightDp.dp).padding(12.dp)) {
                            AppTextButton(onClick = { showReserveDialog = true }, enabled = !submitting) { AppText(stringResource(R.string.w11_live_reserve)) }
                        }
                    }
                } else if (bottomSlotHeightDp > 0) {
                    Spacer(Modifier.fillMaxWidth().height(bottomSlotHeightDp.dp))
                }

            }
        }
    }

    if (showSchedulePicker) {
        val initialTime = remember { publishAtSeconds?.times(1000L) ?: (System.currentTimeMillis() + 7 * 60 * 1000L) }
        val onScheduleConfirmed = androidx.compose.runtime.rememberUpdatedState<(Long) -> Unit> { selectedMillis ->
            val selected = selectedMillis / 1000L
            val now = System.currentTimeMillis() / 1000L
            if (selected < now + 360 || selected > now + 7 * 24 * 60 * 60) {
                scheduleError = context.getString(R.string.w11_schedule_range_err)
            } else {
                publishAtSeconds = selected
                scheduleError = null
            }
            showSchedulePicker = false
        }
        DisposableEffect(context, initialTime) {
            val initial = Calendar.getInstance().apply { timeInMillis = initialTime }
            var timeDialog: TimePickerDialog? = null
            val dateDialog = DatePickerDialog(
                context,
                { _, year, month, day ->
                    timeDialog = TimePickerDialog(
                        context,
                        { _, hour, minute ->
                            val selected = Calendar.getInstance().apply {
                                set(year, month, day, hour, minute, 0)
                                set(Calendar.MILLISECOND, 0)
                            }.timeInMillis
                            onScheduleConfirmed.value(selected)
                        },
                        initial.get(Calendar.HOUR_OF_DAY),
                        initial.get(Calendar.MINUTE),
                        true,
                    ).apply {
                        setOnCancelListener { showSchedulePicker = false }
                        show()
                    }
                },
                initial.get(Calendar.YEAR),
                initial.get(Calendar.MONTH),
                initial.get(Calendar.DAY_OF_MONTH),
            ).apply {
                setOnCancelListener { showSchedulePicker = false }
                show()
            }
            onDispose {
                dateDialog.dismiss()
                timeDialog?.dismiss()
            }
        }
    }
    cropImage?.let { image ->
        DynamicImageCropDialog(
            source = image,
            onDismiss = { cropImage = null },
            onCropped = { cropped ->
                imageUris = imageUris.map { if (it == image) cropped else it }
                cropImage = null
            },
        )
    }
    previewImage?.let { image ->
        val index = imageUris.indexOf(image)
        if (index >= 0) {
            ImagePreviewDialog(
                images = imageUris,
                initialIndex = index,
                sourcePageMotion = previewPageMotion,
                onDismiss = { previewImage = null },
            )
        }
    }
    pendingUnlocatedIndex?.let { index ->
        unlocatedItems.getOrNull(index)?.let { item ->
            AppAlertDialog(
                onDismissRequest = { pendingUnlocatedIndex = null },
                title = { AppText(stringResource(R.string.w11_confirm_checked)) },
                text = { AppText(stringResource(R.string.w11_unlocated_confirm_msg_fmt, item.label)) },
                confirmButton = {
                    AppDialogAction(onClick = {
                        unlocatedItems = unlocatedItems.toMutableList().also { it.removeAt(index) }
                        pendingUnlocatedIndex = null
                    }) { AppText(stringResource(R.string.w11_checked)) }
                },
                dismissButton = { AppDialogAction(onClick = { pendingUnlocatedIndex = null }) { AppText(stringResource(R.string.w11_back)) } },
            )
        }
    }
    if (showUnresolvedRichTextDialog) {
        AppAlertDialog(
            onDismissRequest = { showUnresolvedRichTextDialog = false },
            title = { AppText(stringResource(R.string.w11_plain_text_warn_title)) },
            text = { AppText(stringResource(R.string.w11_plain_text_warn_msg)) },
            confirmButton = { AppDialogAction(onClick = { showUnresolvedRichTextDialog = false; submitDraft(confirmedPlainText = true) }) { AppText(stringResource(R.string.w11_continue_save)) } },
            dismissButton = { AppDialogAction(onClick = { showUnresolvedRichTextDialog = false }) { AppText(stringResource(R.string.w11_back_to_check)) } },
        )
    }
    if (showDiscardDialog) {
        val canSaveDraft = draftAccountId != null && !isEditing
        AppAlertDialog(
            onDismissRequest = { if (!savingDraft) showDiscardDialog = false },
            title = { AppText(stringResource(if (canSaveDraft) R.string.w11_save_draft_q else R.string.w11_discard_changes_q)) },
            text = {
                Column {
                    AppText(stringResource(if (canSaveDraft) R.string.w11_save_draft_msg else R.string.w11_discard_msg))
                    draftError?.let { AppText(it, color = AppContentColors.error()) }
                    AppTextButton(enabled = !savingDraft, onClick = {
                        if (draftAccountId != null && !isEditing) {
                            savingDraft = true
                            draftScope.launch {
                                DynamicDraftStore.clear(context, draftAccountId, draftKey).fold(
                                    onSuccess = { savingDraft = false; showDiscardDialog = false; onDismiss() },
                                    onFailure = { savingDraft = false; draftError = it.message ?: context.getString(R.string.w11_draft_clear_err) },
                                )
                            }
                        } else {
                            showDiscardDialog = false
                            onDismiss()
                        }
                    }) { AppText(stringResource(R.string.w11_discard_content)) }
                }
            },
            confirmButton = {
                if (draftAccountId != null && !isEditing) {
                    AppDialogAction(onClick = {
                        if (!savingDraft) {
                            savingDraft = true
                            draftError = null
                            draftScope.launch {
                                DynamicDraftStore.save(context, draftAccountId, currentDraft(), draftKey).fold(
                                    onSuccess = { savingDraft = false; showDiscardDialog = false; onDismiss() },
                                    onFailure = { savingDraft = false; draftError = it.message ?: context.getString(R.string.w11_draft_save_err) },
                                )
                            }
                        }
                    }) { AppText(stringResource(if (savingDraft) R.string.w11_saving_dots else R.string.w11_save_draft)) }
                }
            },
            dismissButton = { AppDialogAction(onClick = { if (!savingDraft) showDiscardDialog = false }) { AppText(stringResource(R.string.w11_continue_edit)) } },
        )
    }
    if (showVoteDialog) {
        DynamicCreateVoteDialog(
            voteId = vote?.voteId,
            onDismiss = { showVoteDialog = false },
            onCreated = { created ->
                vote = created
                showVoteDialog = false
            }
        )
    }
    if (showReserveDialog) {
        DynamicCreateReserveDialog(
            reserveId = reserve?.reserveId,
            onDismiss = { showReserveDialog = false },
            onCreated = { created ->
                reserve = created
                showReserveDialog = false
            }
        )
    }
    if (showMentionDialog) {
        DynamicMentionPickerDialog(
            onDismiss = { mentionTrigger = null; showMentionDialog = false },
            onSelected = { selected ->
                mentions = (mentions + selected).distinctBy { it.uid }
                val start = mentionTrigger ?: textValue.selection.min
                val mentionValue = textValue.copy(selection = TextRange(start, textValue.selection.max))
                val replacement = selected.joinToString(separator = "", transform = { "@${it.name} " })
                val shifted = replaceDynamicComposerTokens(richTokens, start, textValue.selection.max, replacement.length)
                richTextIssues = replaceDynamicRichTextIssues(richTextIssues, start, textValue.selection.max, replacement.length)
                var offset = start
                val inserted = selected.map { mention ->
                    val token = "@${mention.name}"
                    DynamicPublishToken(offset, offset + token.length, 2, mention.uid.toString(), token).also { offset += token.length + 1 }
                }
                textValue = insertDynamicComposerToken(mentionValue, replacement)
                mentionTrigger = null
                richTokens = shifted + inserted
                showMentionDialog = false
            },
        )
    }
    if (showTopicDialog) {
        DynamicTopicPickerDialog(
            onDismiss = { showTopicDialog = false },
            onSelected = { selectedTopic ->
                topic = selectedTopic
                showTopicDialog = false
            },
        )
    }

}

@Composable
private fun PublishAttachedItem(
    label: String,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    enabled: Boolean,
) {
    AppSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.container(ContainerLevel.Card),
        color = AppSurfaceTokens.surfaceContainer(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = AppSpacingTokens.Medium, end = AppSpacingTokens.Small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppText(label, modifier = Modifier.weight(1f))
            AppTextButton(onClick = onEdit, enabled = enabled) { AppText(stringResource(R.string.w11_edit)) }
            AppIconButton(
                onClick = onRemove,
                enabled = enabled,
                modifier = Modifier.size(AppChromeSizeTokens.MinimumTouchTarget),
            ) {
                AppIcon(rememberAppDeleteIcon(), contentDescription = stringResource(R.string.w11_remove_attachment))
            }
        }
    }
}

internal fun appendDynamicComposerToken(text: String, token: String): String {
    if (token.isBlank()) return text
    return when {
        text.isBlank() -> token
        text.last().isWhitespace() || token.first().isWhitespace() -> text + token
        else -> "$text $token"
    }
}

internal fun insertDynamicComposerToken(value: TextFieldValue, token: String): TextFieldValue {
    val start = value.selection.min.coerceIn(0, value.text.length)
    val end = value.selection.max.coerceIn(start, value.text.length)
    val result = value.text.replaceRange(start, end, token)
    return TextFieldValue(result, TextRange(start + token.length))
}

internal fun initialDynamicComposerTokens(draft: DynamicPublishDraft): List<DynamicPublishToken> {
    val candidates = draft.mentions.map { Triple("@${it.name}", 2, it.uid.toString()) } +
        draft.emotes.map { Triple(it, 9, "") }
    val result = mutableListOf<DynamicPublishToken>()
    var cursor = 0
    while (cursor < draft.text.length) {
        val match = candidates.filter { it.first.isNotEmpty() }.mapNotNull { candidate ->
            draft.text.indexOf(candidate.first, cursor).takeIf { it >= 0 }?.let { it to candidate }
        }.minWithOrNull(compareBy<Pair<Int, Triple<String, Int, String>>> { it.first }.thenByDescending { it.second.first.length }) ?: break
        val (start, candidate) = match
        result += DynamicPublishToken(start, start + candidate.first.length, candidate.second, candidate.third, candidate.first)
        cursor = start + candidate.first.length
    }
    return result
}

internal fun updateDynamicComposerTokens(old: String, new: String, tokens: List<DynamicPublishToken>): List<DynamicPublishToken> {
    if (old == new) return tokens
    var start = 0
    while (start < old.length && start < new.length && old[start] == new[start]) start++
    var oldEnd = old.length
    var newEnd = new.length
    while (oldEnd > start && newEnd > start && old[oldEnd - 1] == new[newEnd - 1]) { oldEnd--; newEnd-- }
    return replaceDynamicComposerTokens(tokens, start, oldEnd, newEnd - start)
}

internal fun replaceDynamicComposerTokens(tokens: List<DynamicPublishToken>, start: Int, oldEnd: Int, insertedLength: Int): List<DynamicPublishToken> {
    val delta = insertedLength - (oldEnd - start)
    return tokens.mapNotNull { token ->
        when {
            token.end <= start -> token
            token.start >= oldEnd -> token.copy(start = token.start + delta, end = token.end + delta)
            else -> null
        }
    }
}

internal fun updateDynamicRichTextIssues(old: String, new: String, issues: List<DynamicRichTextIssue>): List<DynamicRichTextIssue> {
    if (old == new) return issues
    var start = 0
    while (start < old.length && start < new.length && old[start] == new[start]) start++
    var oldEnd = old.length
    var newEnd = new.length
    while (oldEnd > start && newEnd > start && old[oldEnd - 1] == new[newEnd - 1]) { oldEnd--; newEnd-- }
    return replaceDynamicRichTextIssues(issues, start, oldEnd, newEnd - start)
}

internal fun replaceDynamicRichTextIssues(issues: List<DynamicRichTextIssue>, start: Int, oldEnd: Int, insertedLength: Int): List<DynamicRichTextIssue> {
    val delta = insertedLength - (oldEnd - start)
    return issues.mapNotNull { issue ->
        when {
            issue.end <= start -> issue
            issue.start >= oldEnd -> issue.copy(start = issue.start + delta, end = issue.end + delta)
            start <= issue.start && oldEnd >= issue.end -> null
            else -> {
                val newStart = minOf(issue.start, start)
                val newEnd = if (issue.end > oldEnd) issue.end + delta else start + insertedLength
                if (newEnd > newStart) DynamicRichTextIssue(newStart, newEnd) else null
            }
        }
    }
}
