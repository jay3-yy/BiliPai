// 聊天详情页面
package com.android.purebilibili.feature.message

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.transition.AppTopBarBackCapsule
import com.android.purebilibili.core.ui.transition.LocalNavBackButtonAutoLabel
import com.android.purebilibili.core.ui.transition.NavBackButtonLabelSpec
import com.android.purebilibili.core.ui.transition.NavigationReturnLandingStyle
import com.android.purebilibili.core.ui.AppContentColors
import android.os.Build

import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.android.purebilibili.core.ui.components.appCombinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.appInteractiveImeScroll
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.handwriting.handwritingHandler
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.store.HomeWallpaperEffectMode
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.FeedTitleHierarchy
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.R
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import com.android.purebilibili.core.util.CardPositionManager
import com.android.purebilibili.core.ui.transition.LocalVideoCardSharedElementSourceRoute
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.ChatSpaceBackBoundsRef
import com.android.purebilibili.navigation3.chatSpaceAvatarSourceVisibility
import com.android.purebilibili.navigation3.chatSpaceBackButtonSource
import com.android.purebilibili.navigation3.navigationSharedContainerSourceModifier
import com.android.purebilibili.navigation3.rememberChatSpaceSource
import com.android.purebilibili.core.ui.transition.VideoCardSourceLayout
import com.android.purebilibili.core.ui.transition.VideoCardSourceChromeSnapshot
import com.android.purebilibili.core.ui.transition.VideoCardSourceCoverPresentation
import com.android.purebilibili.core.ui.transition.rememberNativeVideoCardSnapshotController
import com.android.purebilibili.core.ui.transition.videoCardSourceAnchor
import com.android.purebilibili.core.ui.transition.videoCardSourceBoundsInRoot
import com.android.purebilibili.core.ui.transition.withMeasuredCoverDecodeSize
import kotlin.math.roundToInt
import com.android.purebilibili.core.ui.ImmersiveAppScaffold as AppScaffold
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.feedContentTypography
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppWindowAction
import com.android.purebilibili.core.ui.components.AppWindowActionMenu
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppSnackbar
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.PickGalleryVisualMedia
import com.android.purebilibili.data.model.response.EmoteInfo
import com.android.purebilibili.data.model.response.PrivateMessageItem
import com.android.purebilibili.data.repository.MessageSessionControlInfo
import com.android.purebilibili.feature.home.HomeWallpaperBackdrop
import com.android.purebilibili.feature.home.LocalRootOwnsMovingWallpaper
import com.android.purebilibili.feature.home.resolveHomeWallpaperBackdropAppearance
import com.android.purebilibili.feature.home.resolveHomeWallpaperUri
import com.android.purebilibili.feature.home.components.cards.HorizontalVideoCardFrame
import com.android.purebilibili.feature.home.components.cards.VideoCardCoverDurationText
import com.android.purebilibili.feature.home.components.cards.LocalWallpaperPalette
import com.android.purebilibili.feature.home.components.BottomBarMatchedReusableLiquidDock
import com.android.purebilibili.feature.home.components.liquid.rememberCombinedBackdrop
import com.android.purebilibili.feature.home.components.resolveFloatingDockGeometryScale
import com.android.purebilibili.feature.home.components.resolveSharedBottomBarCapsuleShape
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.text.SimpleDateFormat
import java.util.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.android.purebilibili.feature.common.ListLoadError
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.MediaContrastPalette
import com.android.purebilibili.core.ui.blur.hazeSourceCompat
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.core.ui.blur.rememberRecoverableHazeState
import com.android.purebilibili.core.ui.blur.shouldAllowRenderEffectBackedHazeEffect
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import com.android.purebilibili.core.ui.AppDialogAction

private const val MESSAGE_LARGE_VIDEO_COVER_ASPECT_RATIO = 16f / 9f
private val CHAT_INPUT_DOCK_HEIGHT = AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.Small
private val CHAT_INPUT_VERTICAL_PADDING = AppSpacingTokens.Small
private val CHAT_MESSAGE_LIST_BOTTOM_PADDING = CHAT_INPUT_DOCK_HEIGHT +
    CHAT_INPUT_VERTICAL_PADDING +
    CHAT_INPUT_VERTICAL_PADDING +
    AppSpacingTokens.Small

// 小横条停靠在底部时的默认占位高度（横条高度 + 外边距），用于让输入框避开它
@Composable
private fun resolveChatMiniPlayerBottomAvoidance(): Dp {
    val miniPlayerManager = com.android.purebilibili.feature.video.player.MiniPlayerManager.getInstanceOrNull()
        ?: return AppSpacingTokens.None
    if (!miniPlayerManager.isMiniMode) return AppSpacingTokens.None
    val policy = com.android.purebilibili.feature.video.ui.overlay.resolveMiniPlayerOverlayLayoutPolicy(
        widthDp = com.android.purebilibili.core.util.LocalWindowSizeClass.current.widthDp.value.toInt()
    )
    return (policy.miniPlayerHeightDp + policy.outerPaddingDp).dp + AppSpacingTokens.Small
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    talkerId: Long,
    sessionType: Int,
    userName: String,
    userFace: String = "",
    onBack: () -> Unit,
    onNavigateToVideo: (String) -> Unit,
    onOpenBilibiliLink: (String) -> Unit = {},
    showCloseButton: Boolean = false,
    viewModel: ChatViewModel = viewModel(factory = ChatViewModel.Factory(talkerId, sessionType))
) {
    val accountIdentity by com.android.purebilibili.core.store.TokenManager.accountIdentity.collectAsStateWithLifecycle()
    val rawUiState by viewModel.uiState.collectAsStateWithLifecycle()
    val uiState = rawUiState.takeIf { it.accountIdentity == accountIdentity }
        ?: ChatUiState(accountIdentity = accountIdentity)
    LaunchedEffect(viewModel, accountIdentity, userName) {
        viewModel.loadChatUser(userName)
    }
    var inputValue by rememberSaveable(talkerId, sessionType, accountIdentity, stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    val inputText = inputValue.text
    LaunchedEffect(viewModel, uiState.sentText) {
        val sentText = uiState.sentText ?: return@LaunchedEffect
        if (inputText == sentText) inputValue = TextFieldValue("")
        viewModel.consumeSentText(sentText)
    }
    var showSettings by rememberSaveable(talkerId, sessionType, accountIdentity) { mutableStateOf(false) }
    var showEmotes by rememberSaveable(talkerId, sessionType, accountIdentity) { mutableStateOf(false) }
    var previewImage by remember(talkerId, sessionType, accountIdentity) { mutableStateOf<String?>(null) }
    var actionMessage by remember(talkerId, sessionType, accountIdentity) { mutableStateOf<PrivateMessageItem?>(null) }
    var reportMessage by remember(talkerId, sessionType, accountIdentity) { mutableStateOf<PrivateMessageItem?>(null) }
    val listState = androidx.compose.runtime.key(accountIdentity) { rememberLazyListState() }
    val scrollScope = rememberCoroutineScope()
    var followLatest by rememberSaveable(talkerId, sessionType, accountIdentity) { mutableStateOf(true) }
    var handledScrollVersion by remember(viewModel, accountIdentity) { mutableStateOf(uiState.scrollToLatestVersion) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val chatWorkActive = com.android.purebilibili.core.ui.rememberVisualWorkActive()
    LaunchedEffect(viewModel, lifecycleOwner, accountIdentity, showSettings, chatWorkActive) {
        if (!chatWorkActive) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (showSettings) return@repeatOnLifecycle
            while (isActive) {
                viewModel.refreshMessages()
                delay(5_000L)
            }
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress to listState.canScrollBackward }
            .collect { (scrolling, canScrollToNewer) ->
                // Data insertion must not change the user's intention to follow the latest message.
                if (scrolling || !canScrollToNewer) followLatest = !canScrollToNewer
            }
    }
    var showInterceptConfirm by remember(accountIdentity) { mutableStateOf(false) }
    var showBlockConfirm by remember(accountIdentity) { mutableStateOf(false) }
    var imagePickIdentity by remember { mutableStateOf<com.android.purebilibili.core.store.AccountSessionIdentity?>(null) }
    val context = LocalContext.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = PickGalleryVisualMedia()
    ) { uri ->
        if (uri != null && imagePickIdentity == com.android.purebilibili.core.store.TokenManager.accountIdentity.value) {
            viewModel.sendImageMessage(context, uri)
        }
        imagePickIdentity = null
    }

    val latestMessageKey = uiState.messages.lastOrNull()?.let(::chatMessageKey)
    LaunchedEffect(latestMessageKey, uiState.scrollToLatestVersion) {
        val sentMessage = uiState.scrollToLatestVersion > handledScrollVersion
        if (uiState.messages.isNotEmpty() && (followLatest || sentMessage)) {
            followLatest = true
            listState.scrollToItem(0)
        }
        handledScrollVersion = uiState.scrollToLatestVersion
    }

    LaunchedEffect(uiState.reportSuccessVersion) { if (uiState.reportSuccessVersion > 0) reportMessage = null }
    val chatDensity = androidx.compose.ui.platform.LocalDensity.current
    val chatImeInsets = WindowInsets.ime
    val chatImeVisible by remember(chatDensity, chatImeInsets) {
        derivedStateOf { chatImeInsets.getBottom(chatDensity) > 0 }
    }
    com.android.purebilibili.navigation3.SuppressPageFreeDragReturn(
        showSettings ||
            showEmotes ||
            chatImeVisible ||
            previewImage != null ||
            actionMessage != null ||
            reportMessage != null ||
            showInterceptConfirm ||
            showBlockConfirm
    )
    if (showSettings && sessionType == 1) {
        ChatSettingsScreen(talkerId, userName, uiState, viewModel, onBack = { showSettings = false }, onOpenLink = onOpenBilibiliLink)
        return
    }
    previewImage?.let { url ->
        com.android.purebilibili.feature.dynamic.components.ImagePreviewDialog(images = listOf(url), initialIndex = 0, publicContent = false, onDismiss = { previewImage = null })
    }
    actionMessage?.let { message ->
        val own = message.sender_uid == viewModel.currentUserMid
        MessageActionDialog(actions = listOf(MessageAction(stringResource(if (own) R.string.pm_msg_withdraw else R.string.pm_msg_report)) {
            if (own) viewModel.withdrawMessage(message) else { viewModel.clearReportError(); reportMessage = message }
        }), onDismiss = { actionMessage = null })
    }
    reportMessage?.let { message ->
        MessageReportDialog(busy = uiState.isReporting, error = uiState.reportError, onDismiss = { reportMessage = null }, onSubmit = { reason, description -> viewModel.report(message.msg_key, reason, description, accusedUid = message.sender_uid) })
    }
    if (showEmotes) {
        androidx.activity.compose.BackHandler { showEmotes = false }
    }
    val chatThemeConfig = LocalAppThemeConfig.current
    val lowBlurBudget = isLowBlurBudgetForced()
    val chatChromeSource = if (
        chatThemeConfig.progressiveTopBlurEnabled &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !lowBlurBudget
    ) {
        rememberChromeBackdropSource(progressiveTopBlur = true)
    } else {
        null
    }
    val chatHazeState = if (
        chatThemeConfig.headerBlurEnabled &&
            !chatThemeConfig.progressiveTopBlurEnabled &&
            !lowBlurBudget &&
            shouldAllowRenderEffectBackedHazeEffect(Build.VERSION.SDK_INT)
    ) {
        rememberRecoverableHazeState(initialBlurEnabled = true)
    } else {
        null
    }

    val chatWallpaperBackdropSource = if (chatThemeConfig.liquidGlassEnabled) {
        com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource(
            rasterizeContent = !lowBlurBudget,
        )
    } else {
        null
    }
    val chatContentBackdropSource = if (chatThemeConfig.liquidGlassEnabled) {
        com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource()
    } else {
        null
    }
    val chatInputBackdrop = if (chatWallpaperBackdropSource != null && chatContentBackdropSource != null) {
        rememberCombinedBackdrop(chatWallpaperBackdropSource.backdrop, chatContentBackdropSource.backdrop)
    } else {
        null
    }
    val miniPlayerBottomAvoidance = resolveChatMiniPlayerBottomAvoidance()
    val configuration = LocalConfiguration.current
    val chatWindowSizeClass = com.android.purebilibili.core.util.LocalWindowSizeClass.current
    var measuredPaneWidthDp by remember { mutableIntStateOf(0) }
    val chatPaneWidthDp = measuredPaneWidthDp.takeIf { it > 0 }
        ?: chatWindowSizeClass.widthDp.value.toInt()
    val imeHandoff = com.android.purebilibili.core.ui.components.rememberImePanelHandoffState(
        active = !showSettings,
        showPanel = showEmotes,
        orientationKey = configuration.orientation,
        sessionKey = "${talkerId}_$sessionType",
    )
    val chatWindowHeightDp = chatWindowSizeClass.heightDp.value
    val fallbackEmoteHeightDp = (chatWindowHeightDp * 0.36f).toInt().coerceIn(140, 260)
    val maxEmoteHeightDp = (chatWindowHeightDp * 0.48f).toInt().coerceAtLeast(180)
    val resolvedEmoteHeightDp = imeHandoff.resolvePanelHeightDp(
        fallbackHeightDp = fallbackEmoteHeightDp,
        availableHeightDp = maxEmoteHeightDp,
    )
    val hostReservesImeSpace = !showEmotes
    val bottomSlotHeightDp = imeHandoff.resolveSlotHeightDp(
        showPanel = showEmotes,
        panelHeightDp = resolvedEmoteHeightDp,
        imeSpaceReservedByHost = hostReservesImeSpace,
    )
    val emotePanelHeight = resolvedEmoteHeightDp.dp
    val bottomSlotHeight = bottomSlotHeightDp.dp

    ChatWallpaperHost(
        wallpaperBackdropSource = chatWallpaperBackdropSource,
    ) { wallpaperContent ->
    val peerName = if (sessionType == 1) uiState.userInfo?.name?.takeIf { it.isNotBlank() } ?: userName else userName
    val face = uiState.userInfo?.face?.takeIf { it.isNotBlank() } ?: userFace
    val foregroundMessageSnapshot by ForegroundMessageSync.snapshot.collectAsStateWithLifecycle()
    val accountUnreadTotal = foregroundMessageSnapshot
        ?.takeIf { it.identity == accountIdentity }
        ?.unread
        ?.total
    val chatBackLabel = resolveChatBackUnreadLabel(
        unreadTotal = accountUnreadTotal,
        showCloseButton = showCloseButton,
        screenWidthDp = chatPaneWidthDp,
    ) ?: if (!showCloseButton) LocalNavBackButtonAutoLabel.current else null
    val chatBackBoundsRef = remember(accountIdentity, talkerId) { ChatSpaceBackBoundsRef() }
    val lastBoundFace = remember(chatBackBoundsRef) { arrayOf(face) }
    if (lastBoundFace[0] != face) {
        lastBoundFace[0] = face
        chatBackBoundsRef.avatarPainter = null
    }
    val canOpenPeerSpace = canOpenChatPeerSpace(
        sessionType = sessionType,
        talkerId = talkerId,
        hasSpaceProfile = uiState.userInfo?.hasSpaceProfile,
    )
    val peerSource = if (canOpenPeerSpace) {
        rememberChatSpaceSource(
            mid = talkerId,
            account = accountIdentity,
            name = peerName,
            face = face,
            glass = chatThemeConfig.liquidGlassEnabled,
            backdrop = chatWallpaperBackdropSource,
            contentSource = chatContentBackdropSource,
            combinedBackdrop = chatInputBackdrop,
            backBoundsRef = chatBackBoundsRef,
            chatBackIsClose = showCloseButton,
            chatBackLabel = chatBackLabel,
        )
    } else null
    val openPeer: () -> Unit = {
        if (canOpenPeerSpace) {
            peerSource?.activate(BiliPaiNavKey.Space(talkerId))
            onOpenBilibiliLink("bilibili://space/$talkerId")
        }
    }
    val openPeerProfileLabel = stringResource(R.string.pm_msg_peer_profile)
    AppScaffold(
        modifier = Modifier.onSizeChanged { size ->
            if (size.width > 0) {
                val widthDp = (size.width / chatDensity.density).toInt()
                if (widthDp != measuredPaneWidthDp) measuredPaneWidthDp = widthDp
            }
        },
        containerColor = Color.Transparent,
        topBarSurfaceColor = AppSurfaceTokens.chromeBackground(),
        preferProgressiveTopBlur = chatThemeConfig.progressiveTopBlurEnabled,
        chromeBackdropSource = chatChromeSource,
        externalHazeState = chatHazeState,
        blurContentReady = !uiState.isLoading,
        topBar = {
            AppTopBar(
                title = peerName,
                modifier = if (canOpenPeerSpace) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = openPeerProfileLabel,
                        onClick = openPeer,
                    )
                } else Modifier,
                navigationIcon = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(
                            if (chatThemeConfig.liquidGlassEnabled) 10.dp else 4.dp,
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppTopBarBackCapsule(
                            onClick = onBack,
                            contentDescription = if (showCloseButton) {
                                stringResource(R.string.message_close_conversation)
                            } else {
                                stringResource(R.string.common_back)
                            },
                            modifier = Modifier.chatSpaceBackButtonSource(chatBackBoundsRef),
                            label = chatBackLabel,
                            icon = if (showCloseButton) Icons.Filled.Close else rememberAppBackIcon(),
                            isCloseIcon = showCloseButton,
                        )
                        if (sessionType == 1) {
                            val anchor = if (canOpenPeerSpace) {
                                navigationSharedContainerSourceModifier(
                                    source = peerSource,
                                    shape = CircleShape,
                                    recordSourceLayer = false,
                                    landingStyle = com.android.purebilibili.core.ui.transition.NavigationReturnLandingStyle.CONTROL,
                                )
                            } else {
                                Modifier
                            }
                            if (canOpenPeerSpace) {
                                CompositionLocalProvider(
                                    com.android.purebilibili.core.ui.components.LocalAppTopBarNavBackAutoCapsuleActive provides false,
                                ) {
                                    AppIconButton(
                                        onClick = openPeer,
                                        modifier = Modifier.chatSpaceAvatarSourceVisibility(chatBackBoundsRef),
                                    ) {
                                        Box(Modifier.size(32.dp).then(anchor), contentAlignment = Alignment.Center) {
                                            if (face.isBlank()) {
                                                AppIcon(Icons.Default.Person, stringResource(R.string.pm_msg_peer_profile))
                                            } else {
                                                PageAwareAsyncImage(
                                                    model = face,
                                                    onSuccess = { chatBackBoundsRef.avatarPainter = it.painter },
                                                    contentDescription = stringResource(R.string.pm_msg_peer_avatar),
                                                    modifier = Modifier.size(32.dp).clip(CircleShape),
                                                    contentScale = ContentScale.Crop,
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                                    Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                                        if (face.isBlank()) {
                                            AppIcon(Icons.Default.Person, stringResource(R.string.pm_msg_peer_avatar))
                                        } else {
                                            PageAwareAsyncImage(
                                                model = face,
                                                contentDescription = stringResource(R.string.pm_msg_peer_avatar),
                                                modifier = Modifier.size(32.dp).clip(CircleShape),
                                                contentScale = ContentScale.Crop,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                actions = {
                    if (sessionType == 1) {
                        if (chatThemeConfig.liquidGlassEnabled) {
                            val info = uiState.sessionControlInfo
                            val enabled = !uiState.isSessionControlLoading && !uiState.isSessionControlUpdating
                            AppWindowActionMenu(groups = listOf(buildList {
                                add(AppWindowAction(label = stringResource(if (info.isDnd == true) R.string.pm_msg_dnd_off else R.string.pm_msg_dnd_on), enabled = enabled && info.isDnd != null, onClick = viewModel::toggleDnd))
                                if (info.showPushSetting) add(AppWindowAction(label = stringResource(if (info.pushMuted == true) R.string.pm_msg_push_on else R.string.pm_msg_push_off), enabled = enabled && info.pushMuted != null, onClick = viewModel::togglePushMuted))
                                add(AppWindowAction(label = stringResource(if (info.isPinned == true) R.string.pm_msg_unpin_chat else R.string.pm_msg_pin_chat), enabled = enabled && info.isPinned != null, onClick = viewModel::togglePinned))
                                add(AppWindowAction(label = stringResource(if (info.followStatus == 128) R.string.pm_msg_unblock else R.string.pm_msg_block), enabled = enabled && info.followStatus != null, onClick = { if (info.followStatus == 128) viewModel.toggleBlocked() else showBlockConfirm = true }))
                                add(AppWindowAction(label = stringResource(if (info.isIntercept == true) R.string.pm_msg_unintercept else R.string.pm_msg_intercept), enabled = enabled && info.isIntercept != null, onClick = { if (info.isIntercept == true) viewModel.toggleIntercept() else showInterceptConfirm = true }))
                                add(AppWindowAction(label = stringResource(R.string.pm_msg_chat_settings), onClick = { showSettings = true }))
                                if (info.isLimit == true) add(AppWindowAction(label = stringResource(R.string.pm_msg_session_limited), enabled = false))
                                if (info.reportLimit == true) add(AppWindowAction(label = stringResource(R.string.pm_msg_report_limited), enabled = false))
                                add(AppWindowAction(label = stringResource(R.string.pm_msg_refresh_status), enabled = enabled, onClick = viewModel::loadSessionControlInfo))
                            })) { AppIcon(Icons.Default.Settings, stringResource(R.string.pm_msg_chat_settings)) }
                        } else {
                            AppIconButton(onClick = { showSettings = true }) { AppIcon(Icons.Default.Settings, stringResource(R.string.pm_msg_chat_settings)) }
                        }
                    } else ChatSessionControlMenu(
                        sessionType = sessionType,
                        controlInfo = uiState.sessionControlInfo,
                        isUpdating = uiState.isSessionControlUpdating,
                        onToggleDnd = viewModel::toggleDnd,
                        onTogglePush = viewModel::togglePushMuted,
                        onToggleIntercept = {
                                if (uiState.sessionControlInfo.isIntercept == true) {
                                    viewModel.toggleIntercept()
                                } else {
                                    showInterceptConfirm = true
                                }
                        },
                        onRefresh = viewModel::loadSessionControlInfo,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent,
                ),
            )
        },
    ) { paddingValues ->
        val layoutDirection = LocalLayoutDirection.current
        // Capture wallpaper and messages together, excluding the scaffold's top bar.
        Box(
            Modifier.fillMaxSize()
                .then(chatChromeSource?.modifier ?: Modifier)
                .then(chatHazeState?.let { Modifier.hazeSourceCompat(it) } ?: Modifier)
        ) {
            wallpaperContent()

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    // Keep side/navigation-bar insets here, but let messages scroll
                    // behind top chrome. The initial top gap belongs to LazyColumn.
                    .padding(
                        start = paddingValues.calculateStartPadding(layoutDirection),
                        end = paddingValues.calculateEndPadding(layoutDirection),
                        bottom = paddingValues.calculateBottomPadding(),
                    )
                    .consumeWindowInsets(paddingValues)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(chatContentBackdropSource?.modifier ?: Modifier)
                ) {
                    when {
                        uiState.isLoading -> {
                            com.android.purebilibili.core.ui.CutePersonLoadingIndicator(
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                        uiState.error != null && uiState.messages.isEmpty() -> {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                AppText(uiState.error ?: stringResource(R.string.pm_msg_load_failed))
                                Spacer(modifier = Modifier.height(8.dp))
                                AppButton(onClick = { viewModel.loadMessages() }) {
                                    AppText(stringResource(R.string.common_retry))
                                }
                            }
                        }
                        uiState.refreshError != null && uiState.messages.isEmpty() -> {
                            ListLoadError(
                                message = uiState.refreshError ?: stringResource(R.string.pm_msg_refresh_failed),
                                onRetry = { viewModel.loadMessages() },
                                modifier = Modifier.align(Alignment.Center).padding(16.dp),
                            )
                        }
                        uiState.messages.isEmpty() -> {
                            AppText(
                                text = stringResource(R.string.pm_msg_no_messages),
                                modifier = Modifier.align(Alignment.Center),
                                color = AppContentColors.secondaryText()
                            )
                        }
                        else -> {
                            val reversedMessages = remember(uiState.messages) {
                                uiState.messages.asReversed()
                            }
                            LazyColumn(
                                state = listState,
                                reverseLayout = true,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (hostReservesImeSpace) Modifier.imePadding() else Modifier)
                                    .appInteractiveImeScroll(
                                        enabled = !showEmotes && !showSettings && !imeHandoff.isHandoffHolding,
                                    ),
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    top = paddingValues.calculateTopPadding() + 8.dp,
                                    end = 16.dp,
                                    bottom = CHAT_MESSAGE_LIST_BOTTOM_PADDING +
                                        miniPlayerBottomAvoidance + bottomSlotHeight,
                                ),
                                verticalArrangement = Arrangement.spacedBy(
                                    8.dp,
                                    if (uiState.messages.size == 1 && uiState.messages[0].msg_type == 18) Alignment.Top else Alignment.Bottom,
                                )
                            ) {
                                uiState.refreshError?.let { error ->
                                    item(key = "message_refresh_error") {
                                        ListLoadError(
                                            message = error,
                                            onRetry = { viewModel.loadMessages() },
                                            modifier = Modifier.fillMaxWidth().padding(8.dp),
                                        )
                                    }
                                }
                                items(
                                    items = reversedMessages,
                                    key = ::chatMessageKey,
                                    contentType = { it.msg_type },
                                ) { message ->
                                    MessageBubble(
                                        message = message,
                                        isOwnMessage = message.sender_uid == viewModel.currentUserMid,
                                        emoteInfos = uiState.emoteInfos,
                                        videoPreviews = uiState.videoPreviews,
                                        canWithdraw = message.sender_uid == viewModel.currentUserMid && message.msg_status != 1,
                                        onLongPress = {
                                            actionMessage = message
                                        },
                                        onImageClick = { previewImage = it },
                                        onVideoClick = { bvid ->
                                            onNavigateToVideo(bvid)
                                        },
                                        onLinkClick = { link ->
                                            onOpenBilibiliLink(link)
                                        }
                                    )
                                }
                                // Reverse layout keeps older pages above the current reading position.
                                if (uiState.hasMore) {
                                    item(key = "load_older_messages") {
                                        Box(
                                            modifier = Modifier.fillMaxWidth(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (uiState.isLoadingMore) {
                                                AdaptiveLoadingIndicator(
                                                    size = 24.dp
                                                )
                                            } else if (uiState.loadMoreError != null) {
                                                ListLoadError(
                                                    message = uiState.loadMoreError ?: stringResource(R.string.pm_msg_load_history_failed),
                                                    onRetry = viewModel::loadMoreMessages,
                                                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                                                )
                                            } else {
                                                AppTextButton(onClick = { viewModel.loadMoreMessages() }) {
                                                    AppText(stringResource(R.string.pm_msg_load_more))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (!followLatest && uiState.messages.isNotEmpty()) {
                        AppButton(
                            onClick = {
                                followLatest = true
                                scrollScope.launch { listState.scrollToItem(0) }
                            },
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .then(if (hostReservesImeSpace) Modifier.imePadding() else Modifier)
                                .padding(
                                    end = 16.dp,
                                    bottom = CHAT_MESSAGE_LIST_BOTTOM_PADDING + miniPlayerBottomAvoidance + bottomSlotHeight,
                                ),
                        ) {
                            AppText(stringResource(R.string.pm_msg_back_to_latest))
                        }
                    }

                    // 发送/举报/会话控制反馈提示
                    val feedbackEvent = uiState.sendNotice ?: uiState.sessionControlError
                    feedbackEvent?.let { event ->
                        LaunchedEffect(event.id, viewModel) {
                            delay(3_000L)
                            viewModel.consumeChatFeedback(event.id)
                        }
                        AppSnackbar(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .then(if (hostReservesImeSpace) Modifier.imePadding() else Modifier)
                                .padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 16.dp,
                                    bottom = 16.dp + miniPlayerBottomAvoidance + bottomSlotHeight,
                                ),
                            action = {
                                AppTextButton(onClick = { viewModel.consumeChatFeedback(event.id) }) {
                                    AppText(stringResource(R.string.pm_msg_got_it))
                                }
                            }
                        ) {
                            AppText(event.message)
                        }
                    }
                }

                ChatInputBar(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .then(if (hostReservesImeSpace) Modifier.imePadding() else Modifier)
                        .padding(bottom = miniPlayerBottomAvoidance),
                    text = inputValue,
                    onTextChange = { inputValue = it },
                    showEmotes = showEmotes,
                    emotePanelHeight = emotePanelHeight,
                    bottomSlotHeight = bottomSlotHeight,
                    imeAnimating = imeHandoff.isImeAnimating,
                    onInputFocus = {
                        if (showEmotes) {
                            imeHandoff.beginHandoffToKeyboard(resolvedEmoteHeightDp)
                            showEmotes = false
                        }
                    },
                    emotePackages = uiState.emotePackages,
                    isEmoteLoading = uiState.isEmoteLoading,
                    emoteError = uiState.emoteError,
                    onToggleEmotes = {
                        if (!showEmotes) {
                            imeHandoff.clearHandoff()
                            keyboard?.hide()
                            focusManager.clearFocus()
                            showEmotes = true
                            viewModel.loadEmotes()
                        } else {
                            imeHandoff.beginHandoffToKeyboard(resolvedEmoteHeightDp)
                            showEmotes = false
                        }
                    },
                    onRetryEmotes = viewModel::loadEmotes,
                    onChooseEmote = { emote -> inputValue = insertChatEmote(inputValue, emote) },
                    onSend = {
                        if (inputText.isNotBlank() && !uiState.isSending && !uiState.isUploadingImage) {
                            viewModel.sendMessage(inputText)
                        }
                    },
                    onPickImage = {
                        imagePickIdentity = accountIdentity
                        imagePickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    isSending = uiState.isSending,
                    isUploadingImage = uiState.isUploadingImage,
                    backdrop = chatInputBackdrop,
                )
            }
        }
    }
    }

    if (showBlockConfirm) {
        MessageConfirmDialog(stringResource(R.string.pm_msg_confirm_block_title), stringResource(R.string.pm_msg_confirm_block_msg), onDismiss = { showBlockConfirm = false }) {
            showBlockConfirm = false
            viewModel.toggleBlocked()
        }
    }
    if (showInterceptConfirm) {
        AppAlertDialog(
            onDismissRequest = { showInterceptConfirm = false },
            title = { AppText(stringResource(R.string.pm_msg_intercept_title)) },
            text = { AppText(stringResource(R.string.pm_msg_intercept_msg)) },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        viewModel.toggleIntercept()
                        showInterceptConfirm = false
                    }
                ) {
                    AppText(stringResource(R.string.pm_msg_move_into))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { showInterceptConfirm = false }) {
                    AppText(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

/**
 * Chat is a retained navigation entry, so it needs its own opaque visual root. Otherwise a
 * transparent chat scaffold composites with the inbox entry underneath instead of with the
 * same wallpaper that HomeScreen uses.
 */
@Composable
private fun ChatWallpaperHost(
    wallpaperBackdropSource: com.android.purebilibili.core.ui.blur.ChromeBackdropSource?,
    content: @Composable (@Composable () -> Unit) -> Unit,
) {
    val wallpaperAllowed = LocalGlobalWallpaperBackdropVisible.current
    val rootOwnsMovingWallpaper = wallpaperAllowed && LocalRootOwnsMovingWallpaper.current
    val context = LocalContext.current
    val configuredHomeWallpaperUri = com.android.purebilibili.core.ui.wallpaper.LocalHomeWallpaperSelection.current.uri
    val splashWallpaperUri by SettingsManager.getSplashWallpaperUri(context)
        .collectAsStateWithLifecycle(initialValue = "")
    val wallpaperEffectMode by SettingsManager.getHomeWallpaperEffectMode(context)
        .collectAsStateWithLifecycle(initialValue = HomeWallpaperEffectMode.SOFT_BLUR)
    val wallpaperCustomBlurDp by SettingsManager.getHomeWallpaperCustomBlurDp(context)
        .collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.store.UNSET_HOME_WALLPAPER_BLUR_DP)
    val wallpaperDimPercent by SettingsManager.getHomeWallpaperDimPercent(context)
        .collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.store.UNSET_HOME_WALLPAPER_DIM_PERCENT)
    val wallpaperUri = remember(configuredHomeWallpaperUri, splashWallpaperUri) {
        resolveHomeWallpaperUri(
            homeWallpaperUri = configuredHomeWallpaperUri,
            splashWallpaperUri = splashWallpaperUri,
        )
    }
    val wallpaperPalette = LocalWallpaperPalette.current

    val baseColor = AppSurfaceTokens.chromeBackground()
    val isLightBackground = remember(baseColor) { baseColor.luminance() > 0.5f }
    val isDataSaverActive = remember(context) {
        SettingsManager.isDataSaverActive(context)
    }
    val wallpaperAppearance = remember(
        wallpaperUri,
        wallpaperEffectMode,
        wallpaperCustomBlurDp,
        wallpaperDimPercent,
        wallpaperAllowed,
        isLightBackground,
        isDataSaverActive,
    ) {
        resolveHomeWallpaperBackdropAppearance(
            hasWallpaper = wallpaperAllowed && wallpaperUri.isNotBlank(),
            effectMode = wallpaperEffectMode,
            isDarkTheme = !isLightBackground,
            isDataSaverActive = isDataSaverActive,
            customBlurRadiusDp = wallpaperCustomBlurDp,
            customDimPercent = wallpaperDimPercent,
        )
    }
    val wallpaperVisible = wallpaperAppearance.visible && wallpaperUri.isNotBlank()

    // 静态底图仍进入聊天顶栏采样。动态壁纸留在导航根层，聊天仅绘制保护色。
    Box(modifier = Modifier.fillMaxSize().background(if (rootOwnsMovingWallpaper) Color.Transparent else baseColor)) {
        CompositionLocalProvider(
            LocalGlobalWallpaperBackdropVisible provides (wallpaperVisible || rootOwnsMovingWallpaper),
            LocalWallpaperPalette provides wallpaperPalette,
        ) {
            content {
                Box(
                    Modifier.fillMaxSize()
                        .then(wallpaperBackdropSource?.modifier ?: Modifier)
                ) {
                    if (rootOwnsMovingWallpaper) {
                        Box(Modifier.fillMaxSize().background(baseColor.copy(alpha = if (isLightBackground) 0.16f else 0.22f)))
                    } else {
                        HomeWallpaperBackdrop(
                            wallpaperUri = wallpaperUri,
                            appearance = wallpaperAppearance,
                            baseColor = baseColor,
                            isDataSaverActive = isDataSaverActive,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatSessionControlMenu(
    sessionType: Int,
    controlInfo: MessageSessionControlInfo,
    isUpdating: Boolean,
    onToggleDnd: () -> Unit,
    onTogglePush: () -> Unit,
    onToggleIntercept: () -> Unit,
    onRefresh: () -> Unit
) {
    val limitLabel = when {
        controlInfo.isLimit == true && controlInfo.reportLimit == true -> stringResource(R.string.pm_msg_both_limited)
        controlInfo.isLimit == true -> stringResource(R.string.pm_msg_session_limited)
        controlInfo.reportLimit == true -> stringResource(R.string.pm_msg_report_limited)
        else -> null
    }
    AppWindowActionMenu(
        groups = listOf(
            buildList {
                add(
                    AppWindowAction(
                        label = stringResource(if (controlInfo.isDnd == true) R.string.pm_msg_dnd_off else R.string.pm_msg_dnd_on),
                        enabled = !isUpdating,
                        onClick = onToggleDnd,
                    )
                )
                if (sessionType == 1 && controlInfo.showPushSetting) {
                    add(
                        AppWindowAction(
                            label = stringResource(if (controlInfo.pushMuted == true) R.string.pm_msg_push_on else R.string.pm_msg_push_off),
                            enabled = !isUpdating,
                            onClick = onTogglePush,
                        )
                    )
                }
                if (sessionType == 1) {
                    add(
                        AppWindowAction(
                            label = stringResource(if (controlInfo.isIntercept == true) R.string.pm_msg_unintercept else R.string.pm_msg_intercept),
                            enabled = !isUpdating,
                            onClick = onToggleIntercept,
                        )
                    )
                }
                limitLabel?.let { add(AppWindowAction(label = it, enabled = false)) }
                add(
                    AppWindowAction(
                        label = stringResource(R.string.pm_msg_refresh_status),
                        enabled = !isUpdating,
                        onClick = onRefresh,
                    )
                )
            }
        ),
    ) {
        AppIcon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.pm_msg_session_settings))
    }
}

@Composable
fun ChatInputBar(
    text: TextFieldValue,
    onTextChange: (TextFieldValue) -> Unit,
    onSend: () -> Unit,
    onPickImage: () -> Unit,
    isSending: Boolean,
    isUploadingImage: Boolean,
    backdrop: Backdrop? = null,
    modifier: Modifier = Modifier,
    showEmotes: Boolean = false,
    emotePanelHeight: Dp = 260.dp,
    bottomSlotHeight: Dp = if (showEmotes) emotePanelHeight else 0.dp,
    imeAnimating: Boolean = false,
    onInputFocus: () -> Unit = {},
    emotePackages: List<com.android.purebilibili.data.model.response.EmotePackage> = emptyList(),
    isEmoteLoading: Boolean = false,
    emoteError: String? = null,
    onToggleEmotes: () -> Unit = {},
    onRetryEmotes: () -> Unit = {},
    onChooseEmote: (String) -> Unit = {},
) {
    val inputFocus = remember { FocusRequester() }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val showSendAction = text.text.isNotBlank()
    val isBusy = isSending || isUploadingImage

    val liquidGlassEnabled = LocalAppThemeConfig.current.liquidGlassEnabled
    val dockShape = resolveSharedBottomBarCapsuleShape()
    // All materials use compact input geometry; multiline messages can grow on demand.
    val visibleDockHeight = 40.dp
    val shellLensIntensity = resolveFloatingDockGeometryScale(visibleDockHeight.value)
    // IME 升降或交接期间暂压低边缘折射，避免 ColorOS 等系统窗口插入动效引起边缘重采样抖动。
    val effectiveLensIntensity = if (imeAnimating) 0f else shellLensIntensity
    val panelColor = com.android.purebilibili.core.ui.globalWallpaperAwareChromeColor(
        AppSurfaceTokens.surface()
    )
    val keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default)
    val keyboardActions = KeyboardActions(onSend = { if (!isBusy && text.text.isNotBlank()) onSend() })

    Column(modifier = modifier.fillMaxWidth()) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = CHAT_INPUT_VERTICAL_PADDING),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppIconButton(onClick = {
            val wasShowingEmotes = showEmotes
            onToggleEmotes()
            if (wasShowingEmotes) { inputFocus.requestFocus(); keyboard?.show() }
        }, enabled = !isBusy) {
            AppIcon(if (showEmotes) Icons.Outlined.Keyboard else Icons.Outlined.EmojiEmotions, stringResource(if (showEmotes) R.string.pm_msg_keyboard else R.string.pm_msg_emote))
        }
        BottomBarMatchedReusableLiquidDock(
            shape = dockShape,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 40.dp, max = 112.dp),
            backdrop = backdrop,
            reuseEnabled = liquidGlassEnabled,
            drawShellLens = true,
            shellLensIntensity = effectiveLensIntensity,
            captureShellForContent = false,
        ) { liquidChromeActive ->
            val fieldColor = if (liquidChromeActive) Color.Transparent else panelColor
            val fieldTextColor = AppContentColors.primaryText()
            val placeholderColor = if (liquidChromeActive) {
                fieldTextColor.copy(alpha = 0.82f)
            } else {
                AppContentColors.secondaryText()
            }
            if (liquidChromeActive) {
                com.android.purebilibili.core.ui.ProvideAppHapticScene(com.android.purebilibili.core.ui.AppHapticScene.TEXT) {
                    BasicTextField(
                        value = text,
                        onValueChange = onTextChange,
                        readOnly = isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 40.dp, max = 112.dp)
                            .handwritingHandler()
                            .focusRequester(inputFocus)
                            .onFocusChanged { if (it.isFocused) onInputFocus() }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        maxLines = 4,
                        keyboardOptions = keyboardOptions,
                        keyboardActions = keyboardActions,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = fieldTextColor),
                        cursorBrush = SolidColor(AppContentColors.accent()),
                        decorationBox = { innerTextField ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (text.text.isEmpty()) {
                                    AppText(
                                        stringResource(R.string.pm_msg_input_placeholder),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = placeholderColor,
                                        maxLines = 1,
                                    )
                                }
                                innerTextField()
                            }
                        },
                    )
                }
            } else {
                com.android.purebilibili.core.ui.components.AppCompactInputField(
                    value = text,
                    onValueChange = onTextChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 112.dp)
                        .handwritingHandler()
                        .onFocusChanged { if (it.hasFocus) onInputFocus() },
                    focusRequester = inputFocus,
                    placeholder = stringResource(R.string.pm_msg_input_placeholder),
                    containerColor = panelColor,
                    readOnly = isBusy,
                    singleLine = false,
                    maxLines = 4,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                )
            }
        }

        BottomBarMatchedReusableLiquidDock(
            shape = CircleShape,
            modifier = Modifier
                .size(visibleDockHeight)
                .then(
                    if (!liquidGlassEnabled) {
                        Modifier
                            .clip(CircleShape)
                            .background(panelColor)
                    } else {
                        Modifier
                    }
                ),
            backdrop = backdrop,
            reuseEnabled = liquidGlassEnabled,
            drawShellLens = true,
            shellLensIntensity = shellLensIntensity,
            captureShellForContent = false,
        ) {
            AppIconButton(
                onClick = {
                    if (showSendAction) {
                        onSend()
                    } else {
                        onPickImage()
                    }
                },
                modifier = Modifier.fillMaxSize(),
                enabled = !isBusy,
            ) {
                if (isBusy) {
                    com.android.purebilibili.core.ui.CutePersonLoadingIndicator(
                        size = 24.dp,
                        strokeWidth = 2.dp,
                    )
                } else {
                    AppIcon(
                        imageVector = if (showSendAction) {
                            Icons.AutoMirrored.Filled.Send
                        } else {
                            Icons.Outlined.AddPhotoAlternate
                        },
                        contentDescription = stringResource(if (showSendAction) R.string.pm_msg_send else R.string.pm_msg_image),
                        tint = if (showSendAction) {
                            AppContentColors.accent()
                        } else {
                            AppContentColors.secondaryText()
                        },
                    )
                }
            }
        }
    }
    if (bottomSlotHeight > 0.dp) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(bottomSlotHeight),
        ) {
            if (showEmotes) {
                ChatEmotePanel(
                    panelHeight = emotePanelHeight,
                    packages = emotePackages,
                    loading = isEmoteLoading,
                    error = emoteError,
                    onRetry = onRetryEmotes,
                    onChoose = onChooseEmote,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
    }
}

@Composable
fun MessageBubble(
    message: PrivateMessageItem,
    isOwnMessage: Boolean,
    emoteInfos: List<EmoteInfo> = emptyList(),
    videoPreviews: Map<String, VideoPreviewInfo> = emptyMap(),
    canWithdraw: Boolean = false,
    onLongPress: (() -> Unit)? = null,
    onVideoClick: ((String) -> Unit)? = null,
    onLinkClick: ((String) -> Unit)? = null,
    onImageClick: ((String) -> Unit)? = null,
) {
    val bubbleShape = AppShapes.container(ContainerLevel.Card)
    val fallbackContainerColor = resolveMessageBubbleFallbackContainerColor(
        isOwnMessage = isOwnMessage,
        primary = AppContentColors.accent(),
        surfaceVariant = MaterialTheme.colorScheme.surfaceVariant,
    )
    val fallbackContentColor = resolveMessageBubbleFallbackContentColor(
        isOwnMessage = isOwnMessage,
        onPrimary = AppContentColors.onAccent(),
        onSurfaceVariant = AppContentColors.secondaryText(),
    )
    val textColor = fallbackContentColor

    // BV号正则匹配
    val bvPattern = remember { Regex("BV[a-zA-Z0-9]{10}") }

    // 从消息内容中提取BV号
    val detectedBvids = remember(message.content) {
        if (message.msg_type == 1) {
            val content = parseTextContent(message.content)
            bvPattern.findAll(content).map { it.value }.toList()
        } else {
            emptyList()
        }
    }
    val parsedCard = remember(message.content, message.msg_type) {
        MessagePreviewParser.parseMessageCard(message.content, message.msg_type)
    }
    val linkedVideoPreviews = remember(detectedBvids, videoPreviews) {
        detectedBvids.distinct().mapNotNull { bvid ->
            videoPreviews[bvid]?.let { preview -> bvid to preview }
        }
    }
    val shouldUseLargeVideoLinkCard = message.msg_type == 1 && linkedVideoPreviews.isNotEmpty()
    val isLargeVideoMessage = message.msg_status != 1 && parsedCard?.kind == MessageCardKind.Video

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = when (message.msg_type) {
            10, 11, 13, 16, 18 -> Alignment.CenterHorizontally
            else -> if (isOwnMessage) Alignment.End else Alignment.Start
        },
    ) {
        Spacer(modifier = Modifier.height(2.dp))
        AppText(
            text = formatMessageTime(message.timestamp),
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.labelSmall,
            color = AppContentColors.secondaryText(),
            textAlign = TextAlign.Center,
        )

        if (message.msg_type == 18 && message.msg_status != 1) {
            Spacer(modifier = Modifier.height(18.dp))
            AppText(
                text = parseChatTip(message.content).ifBlank { stringResource(R.string.pm_msg_tip_tag) },
                color = AppContentColors.secondaryText(),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
            return@Column
        }

        if (isLargeVideoMessage && parsedCard != null) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = if (isOwnMessage) Alignment.TopEnd else Alignment.TopStart,
            ) {
                MessageLargeVideoCard(
                    preview = parsedCard,
                    isOwnMessage = isOwnMessage,
                    modifier = Modifier.width(resolveMessageShareCardMaxWidth(maxWidth)),
                    onClick = {
                        when {
                            parsedCard.bvid.isNotBlank() -> onVideoClick?.invoke(parsedCard.bvid)
                            parsedCard.targetUrl.isNotBlank() -> onLinkClick?.invoke(parsedCard.targetUrl)
                        }
                    },
                    onLongPress = onLongPress,
                )
            }
        } else if (!shouldUseLargeVideoLinkCard) {
            // 消息气泡
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = when (message.msg_type) {
                    10, 13, 16, 18 -> Alignment.TopCenter
                    else -> if (isOwnMessage) Alignment.TopEnd else Alignment.TopStart
                },
            ) {
                AppSurface(
                    modifier = Modifier
                        .widthIn(max = resolveMessageBubbleMaxWidth(maxWidth))
                        .then(
                            if (message.msg_status != 1 && onLongPress != null) {
                                Modifier.appCombinedClickable(
                                    onClick = {},
                                    onLongClick = onLongPress
                                ).messageSecondaryClick { onLongPress() }
                            } else {
                                Modifier
                            }
                        ),
                    shape = bubbleShape,
                    color = fallbackContainerColor,
                    contentColor = fallbackContentColor,
                ) {
                    Box(
                        modifier = Modifier.padding(
                            horizontal = AppSpacingTokens.Medium,
                            vertical = AppSpacingTokens.Small,
                        )
                    ) {
                        when {
                        message.msg_status == 1 -> {
                            // 已撤回消息
                            AppText(
                                text = stringResource(R.string.pm_msg_recalled_tag),
                                color = textColor.copy(alpha = 0.6f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        message.msg_type == 1 -> {
                            // 文字消息 - 支持表情渲染
                            val content = parseTextContent(message.content)
                            androidx.compose.foundation.text.selection.SelectionContainer {
                            EmoteText(
                                text = content,
                                emoteInfos = emoteInfos,
                                color = textColor,
                                linkColor = AppContentColors.accent(),
                                style = MaterialTheme.typography.bodyLarge,
                                onLinkClick = onLinkClick
                            )
                            }
                        }
                        message.msg_type == 2 -> {
                            // 图片消息
                            val imageUrl = parseImageUrl(message.content)
                            if (imageUrl.isNotEmpty()) {
                                PageAwareAsyncImage(
                                    model = imageUrl,
                                    contentDescription = stringResource(R.string.pm_msg_image),
                                    modifier = Modifier
                                        .widthIn(max = 200.dp)
                                        .heightIn(max = 300.dp)
                                        .clip(AppShapes.container(ContainerLevel.Chip))
                                        .appCombinedClickable(onClick = { onImageClick?.invoke(imageUrl) }, onLongClick = onLongPress)
                                        .messageSecondaryClick { onLongPress?.invoke() },
                                    contentScale = ContentScale.Fit
                                )
                            } else {
                                AppText(
                                    text = stringResource(R.string.pm_msg_image_tag),
                                    color = textColor,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                        }
                        message.msg_type == 6 -> {
                            // 表情消息 (大表情)
                            val emoteUrl = parseEmoteUrl(message.content)
                            if (emoteUrl.isNotEmpty()) {
                                PageAwareAsyncImage(
                                    model = emoteUrl,
                                    contentDescription = stringResource(R.string.pm_msg_emote),
                                    modifier = Modifier
                                        .size(100.dp)
                                        .clip(AppShapes.container(ContainerLevel.Chip))
                                        .appCombinedClickable(onClick = { onImageClick?.invoke(emoteUrl) }, onLongClick = onLongPress)
                                        .messageSecondaryClick { onLongPress?.invoke() },
                                    contentScale = ContentScale.Fit
                                )
                            } else {
                                AppText(
                                    text = stringResource(R.string.pm_msg_emote_tag),
                                    color = textColor,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                        }
                        message.msg_type == 10 -> {
                            ChatNoticeMessage(message.content, onOpenLink = { onLinkClick?.invoke(it) })
                        }
                        message.msg_type == 16 -> {
                            ChatRecommendationMessage(message.content, onOpenLink = { onLinkClick?.invoke(it) })
                        }
                        message.msg_type == 18 -> {
                            AppText(parseChatTip(message.content).ifBlank { stringResource(R.string.pm_msg_tip_tag) }, color = textColor, style = MaterialTheme.typography.bodySmall)
                        }
                        message.msg_type == 11 -> {
                            parsedCard?.let { card ->
                                MessageCardPreviewCard(
                                    preview = card,
                                    onLongPress = onLongPress,
                                    onClick = {
                                        when {
                                            card.bvid.isNotBlank() -> onVideoClick?.invoke(card.bvid)
                                            card.targetUrl.isNotBlank() -> onLinkClick?.invoke(card.targetUrl)
                                        }
                                    }
                                )
                            } ?: AppText(
                                text = stringResource(R.string.pm_msg_video_tag),
                                color = textColor,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        message.msg_type in setOf(7, 12, 13, 14) -> {
                            parsedCard?.let { card ->
                                MessageCardPreviewCard(
                                    preview = card,
                                    onLongPress = onLongPress,
                                    onClick = {
                                        when {
                                            card.bvid.isNotBlank() -> onVideoClick?.invoke(card.bvid)
                                            card.targetUrl.isNotBlank() -> onLinkClick?.invoke(card.targetUrl)
                                        }
                                    }
                                )
                            } ?: AppText(
                                text = "[${getMessageTypeName(message.msg_type)}]",
                                color = textColor,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        else -> {
                            AppText(
                                text = "[${getMessageTypeName(message.msg_type)}]",
                                color = textColor.copy(alpha = 0.6f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        }
                    }
                }
            }
        }

        if (message.msg_source in 8..11 && message.msg_status != 1) {
            AppText(stringResource(R.string.pm_msg_auto_reply), color = AppContentColors.secondaryText(), style = MaterialTheme.typography.labelSmall)
        }

        // 视频链接预览卡片
        linkedVideoPreviews.forEach { (bvid, preview) ->
            Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = if (isOwnMessage) Alignment.TopEnd else Alignment.TopStart,
            ) {
                VideoLinkPreviewCard(
                    preview = preview,
                    isOwnMessage = isOwnMessage,
                    modifier = Modifier.width(resolveMessageShareCardMaxWidth(maxWidth)),
                    onLongPress = onLongPress,
                    onClick = { onVideoClick?.invoke(bvid) },
                )
            }
        }


    }
}

/**
 * Compact bubble-aligned video share card matching chat sender alignment and container tint.
 */
@Composable
private fun MessageLargeVideoCard(
    preview: MessageCardPreview,
    isOwnMessage: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongPress: (() -> Unit)? = null,
) {
    val cardShape = AppShapes.container(ContainerLevel.Card)
    val cardCorner = AppShapes.containerCornerDp(ContainerLevel.Card)
    val coverShape = AppShapes.container(ContainerLevel.Chip)
    val contentTypography = feedContentTypography(FeedTitleHierarchy.Standard)
    val glassContentColors = rememberMessageGlassContentColors(
        defaultOnSurface = AppContentColors.primaryText(),
        defaultOnSurfaceVariant = AppContentColors.secondaryText(),
    )
    val containerColor = if (isOwnMessage) {
        AppContentColors.accent()
    } else {
        AppSurfaceTokens.cardContainer()
    }
    val titleColor = if (isOwnMessage) {
        AppContentColors.onAccent()
    } else {
        glassContentColors.titleColor
    }
    val subtitleColor = if (isOwnMessage) {
        AppContentColors.onAccent().copy(alpha = 0.82f)
    } else {
        glassContentColors.subtitleColor
    }

    val sourceRoute = LocalVideoCardSharedElementSourceRoute.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val cardCoordinates = remember(preview.bvid) { object { var value: LayoutCoordinates? = null } }
    val coverCoordinates = remember(preview.bvid) { object { var value: LayoutCoordinates? = null } }
    val infoCoordinates = remember(preview.bvid) { object { var value: LayoutCoordinates? = null } }
    val nativeSnapshot = rememberNativeVideoCardSnapshotController(
        key = preview.bvid,
        enabled = preview.bvid.isNotBlank(),
    )
    val openVideo = openVideo@{
        if (!CardPositionManager.isVideoNavigationDebounceActive()) {
            val coordinates = cardCoordinates.value?.takeIf { it.isAttached }
            if (preview.bvid.isBlank() || coordinates == null) {
                onClick()
                return@openVideo
            }
            val coverBounds = coverCoordinates.value?.takeIf { it.isAttached }?.videoCardSourceBoundsInRoot()
            CardPositionManager.recordVideoCardPosition(
                bvid = preview.bvid,
                sourceRoute = sourceRoute,
                bounds = coordinates.videoCardSourceBoundsInRoot(),
                screenWidth = with(density) { configuration.screenWidthDp.dp.toPx() },
                screenHeight = with(density) { configuration.screenHeightDp.dp.toPx() },
                density = density.density,
                sourceCornerDp = cardCorner.value.roundToInt(),
                coverBounds = coverBounds,
                infoBounds = infoCoordinates.value?.takeIf { it.isAttached }?.videoCardSourceBoundsInRoot(),
                sourceLayout = VideoCardSourceLayout.STACKED,
                sourceChromeSnapshot = VideoCardSourceChromeSnapshot(
                    title = preview.title,
                    ownerName = preview.subtitle,
                    durationText = preview.duration.takeIf { it > 0 }?.let(::formatDuration).orEmpty(),
                    coverUrl = preview.cover,
                    coverCacheKey = preview.cover,
                    coverPresentation = VideoCardSourceCoverPresentation(
                        showDurationOnCover = preview.duration > 0,
                        cornerRadiusDp = cardCorner.value,
                    ),
                ).withMeasuredCoverDecodeSize(coverBounds),
            )
            nativeSnapshot.captureThen(onClick)
        }
    }

    Column(
        modifier = modifier
            .onPlaced { cardCoordinates.value = it }
            .videoCardSourceAnchor(
                preview.bvid,
                cardShape,
                landingStyle = NavigationReturnLandingStyle.VIDEO_CARD,
                sourceLayout = VideoCardSourceLayout.STACKED,
            )
            .then(nativeSnapshot.modifier)
            .clip(cardShape)
            .then(
                if (isOwnMessage) {
                    Modifier.background(containerColor, cardShape)
                } else {
                    Modifier.messageGlassContainer(
                        defaultContainerColor = containerColor,
                        shape = cardShape,
                    )
                },
            )
            .appCombinedClickable(onClick = openVideo, onLongClick = onLongPress)
            .messageSecondaryClick { onLongPress?.invoke() }
            .padding(AppSpacingTokens.Small),
        verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(MESSAGE_LARGE_VIDEO_COVER_ASPECT_RATIO)
                .onPlaced { coverCoordinates.value = it }
                .clip(coverShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            if (preview.cover.isNotBlank()) {
                PageAwareAsyncImage(
                    model = preview.cover,
                    contentDescription = preview.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(nativeSnapshot.coverOverlayModifier),
            ) {
                if (preview.duration > 0) {
                    VideoCardCoverDurationText(
                        text = formatDuration(preview.duration),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(AppSpacingTokens.ExtraSmall),
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(AppSpacingTokens.ExtraSmall)
                        .size(28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        painter = painterResource(R.drawable.ic_pili_tv_play),
                        contentDescription = stringResource(R.string.pm_aud_play),
                        modifier = Modifier.fillMaxSize(),
                        tint = MediaContrastPalette.Foreground,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onPlaced { infoCoordinates.value = it }
                .padding(horizontal = AppSpacingTokens.ExtraSmall),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            AppText(
                text = preview.title.ifBlank { preview.kind.label },
                tapToCopyEnabled = false,
                style = contentTypography.title,
                color = titleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            preview.subtitle.takeIf { it.isNotBlank() }?.let { subtitle ->
                AppText(
                    text = subtitle,
                    tapToCopyEnabled = false,
                    style = contentTypography.author,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * Shared horizontal video-card presentation for private-message previews.
 * The frame and typography intentionally follow the related-video cards.
 */
@Composable
private fun MessageHorizontalVideoCard(
    coverUrl: String,
    title: String,
    duration: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    overlineText: String? = null,
    supportingText: String? = null,
    onLongPress: (() -> Unit)? = null,
) {
    val cardShape = AppShapes.container(ContainerLevel.Card)
    val contentTypography = com.android.purebilibili.feature.home.components.cards.horizontalVideoCardTypography()
    val glassContentColors = rememberMessageGlassContentColors(
        defaultOnSurface = AppContentColors.primaryText(),
        defaultOnSurfaceVariant = AppContentColors.secondaryText(),
    )

    Box(
        modifier = modifier
            .widthIn(max = 280.dp)
            .fillMaxWidth()
            .clip(cardShape)
            .messageGlassContainer(
                defaultContainerColor = AppSurfaceTokens.cardContainer(),
                shape = cardShape,
            )
            .appCombinedClickable(onClick = onClick, onLongClick = onLongPress)
            .messageSecondaryClick { onLongPress?.invoke() },
    ) {
        HorizontalVideoCardFrame(
            coverContent = {
                if (coverUrl.isNotBlank()) {
                    PageAwareAsyncImage(
                        model = coverUrl,
                        contentDescription = title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
            },
            coverOverlayContent = {
                if (duration > 0) {
                    VideoCardCoverDurationText(
                        text = formatDuration(duration),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp),
                    )
                }
            },
            infoContent = {
                overlineText?.takeIf { it.isNotBlank() }?.let {
                    AppText(
                        text = it,
                        tapToCopyEnabled = false,
                        style = MaterialTheme.typography.labelMedium,
                        color = AppContentColors.accent(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                AppText(
                    text = title,
                    tapToCopyEnabled = false,
                    style = contentTypography.title,
                    maxLines = com.android.purebilibili.core.ui.videoCardTitleMaxLines(),
                    overflow = com.android.purebilibili.core.ui.videoCardTitleOverflow(),
                    color = glassContentColors.titleColor,
                    modifier = Modifier.fillMaxWidth(),
                )
                supportingText?.takeIf { it.isNotBlank() }?.let {
                    AppText(
                        text = it,
                        tapToCopyEnabled = false,
                        style = contentTypography.author,
                        color = glassContentColors.subtitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
        )
    }
}

@Composable
fun VideoLinkPreviewCard(
    preview: VideoPreviewInfo,
    isOwnMessage: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongPress: (() -> Unit)? = null,
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val supportingText = buildString {
        if (preview.ownerName.isNotBlank()) append(preview.ownerName)
        if (preview.viewCount > 0) {
            if (isNotEmpty()) append(" · ")
            append(com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, preview.viewCount))
            append(stringResource(R.string.pm_msg_stat_play))
        }
        if (preview.danmakuCount > 0) {
            if (isNotEmpty()) append(" · ")
            append(com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, preview.danmakuCount))
            append(stringResource(R.string.pm_msg_stat_danmaku))
        }
    }
    MessageLargeVideoCard(
        preview = MessageCardPreview(
            kind = MessageCardKind.Video,
            title = preview.title,
            subtitle = supportingText,
            cover = preview.cover,
            bvid = preview.bvid,
            duration = preview.duration,
        ),
        isOwnMessage = isOwnMessage,
        modifier = modifier,
        onClick = onClick,
        onLongPress = onLongPress,
    )
}

@Composable
fun MessageCardPreviewCard(
    preview: MessageCardPreview,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongPress: (() -> Unit)? = null,
) {
    MessageHorizontalVideoCard(
        coverUrl = preview.cover,
        title = preview.title.ifBlank { preview.kind.label },
        duration = preview.duration,
        overlineText = preview.kind.label,
        supportingText = preview.subtitle,
        onClick = onClick,
        onLongPress = onLongPress,
        modifier = modifier,
    )
}

/**
 * 格式化时长
 */
private fun formatDuration(seconds: Long): String {
    return FormatUtils.formatDuration(seconds.coerceAtLeast(0L).toInt())
}

/**
 * 支持表情和链接渲染的富文本组件
 */
@Composable
fun RichMessageText(
    text: String,
    emoteInfos: List<EmoteInfo>,
    color: Color,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    fontSize: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit.Unspecified,
    linkColor: Color = AppContentColors.accent(),  // 使用主题色
    onLinkClick: ((String) -> Unit)? = null
) {
    val context = LocalContext.current

    // 构建表情映射 (text -> EmoteInfo)
    val emoteMap = remember(emoteInfos) {
        emoteInfos.associateBy { it.text }
    }

    // 匹配模式
    val emotePattern = remember { "\\[([^\\[\\]]+)\\]".toRegex() }
    val urlPattern = remember {
        "(https?://[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+)".toRegex()
    }

    // 扫描所有特殊内容 (表情和URL)
    data class ContentMatch(val range: IntRange, val type: String, val value: String)

    val allMatches = remember(text) {
        val matches = mutableListOf<ContentMatch>()

        // 收集表情
        emotePattern.findAll(text).forEach { match ->
            matches.add(ContentMatch(match.range, "emote", match.value))
        }

        // 收集 URL
        urlPattern.findAll(text).forEach { match ->
            matches.add(ContentMatch(match.range, "url", match.value))
        }

        // 按位置排序
        matches.sortedBy { it.range.first }
    }

    // 如果没有特殊内容，直接显示文本
    if (allMatches.isEmpty()) {
        AppText(text = text, color = color, style = style, fontSize = fontSize)
        return
    }

    val openMessageUrl: (String) -> Unit = remember(onLinkClick, context) {
        { url ->
            if (onLinkClick != null) {
                onLinkClick(url)
            } else {
                try {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    context.startActivity(intent)
                } catch (e: Exception) {
                    android.util.Log.e("RichMessageText", "Failed to open URL: $url", e)
                }
            }
        }
    }

    // 构建 AnnotatedString
    val annotatedString = remember(text, emoteMap, linkColor, openMessageUrl) {
        buildAnnotatedString {
            var lastEnd = 0

            allMatches.forEach { match ->
                // 添加前面的普通文本
                if (match.range.first > lastEnd) {
                    append(text.substring(lastEnd, match.range.first))
                }

                when (match.type) {
                    "emote" -> {
                        val emote = emoteMap[match.value]
                        if (emote != null && emote.url.isNotEmpty()) {
                            appendInlineContent(match.value, match.value)
                        } else {
                            append(match.value)
                        }
                    }
                    "url" -> {
                        val linkAnnotation = androidx.compose.ui.text.LinkAnnotation.Clickable(
                            tag = match.value,
                            styles = androidx.compose.ui.text.TextLinkStyles(
                                style = SpanStyle(
                                    color = linkColor,
                                    textDecoration = TextDecoration.Underline,
                                ),
                            ),
                            linkInteractionListener = { openMessageUrl(match.value) },
                        )
                        pushLink(linkAnnotation)
                        append(match.value)
                        pop()
                    }
                }

                lastEnd = match.range.last + 1
            }

            // 添加剩余文本
            if (lastEnd < text.length) {
                append(text.substring(lastEnd))
            }
        }
    }

    // 构建 InlineContent 映射 (表情图片)
    val inlineContentMap = remember(emoteInfos) {
        emoteInfos.filter { it.url.isNotEmpty() }.associate { emote ->
            emote.text to InlineTextContent(
                placeholder = Placeholder(
                    width = 1.4.em,
                    height = 1.4.em,
                    placeholderVerticalAlign = PlaceholderVerticalAlign.Center
                )
            ) {
                PageAwareAsyncImage(
                    model = emote.url,
                    contentDescription = emote.text,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            }
        }
    }

    // 私信链接强制按需点按加载预览，避免自动发包泄露已读回执。
    com.android.purebilibili.feature.web.PublicWebLinkText(
        text = annotatedString,
        density = com.android.purebilibili.feature.web.LinkPreviewDensity.COMPACT,
        forceManualLoad = true,
        resolveUrl = { it.tag },
    ) { previewModifier, onPreviewTextLayout ->
        AppText(
            text = annotatedString,
            color = color,
            style = style,
            fontSize = fontSize,
            inlineContent = inlineContentMap,
            onTextLayout = onPreviewTextLayout,
            modifier = previewModifier,
        )
    }
}

// 保留旧函数名的兼容性别名
@Composable
fun EmoteText(
    text: String,
    emoteInfos: List<EmoteInfo>,
    color: Color,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    fontSize: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit.Unspecified,
    linkColor: Color = AppContentColors.accent(),
    onLinkClick: ((String) -> Unit)? = null
) {
    RichMessageText(
        text = text,
        emoteInfos = emoteInfos,
        color = color,
        style = style,
        fontSize = fontSize,
        linkColor = linkColor,
        onLinkClick = onLinkClick
    )
}


/**
 * 解析文字消息内容
 */
private fun parseTextContent(content: String): String {
    if (content.isBlank()) return ""
    if (!content.trim().startsWith("{")) return content

    return try {
        val json = Json.parseToJsonElement(content)
        json.jsonObject["content"]?.jsonPrimitive?.content ?: content
    } catch (e: Exception) {
        content
    }
}

/**
 * 解析图片URL
 */
private fun parseImageUrl(content: String): String {
    return try {
        val json = Json.parseToJsonElement(content)
        json.jsonObject["url"]?.jsonPrimitive?.content ?: ""
    } catch (e: Exception) {
        ""
    }
}

/**
 * 解析表情URL
 */
private fun parseEmoteUrl(content: String): String {
    return try {
        val json = Json.parseToJsonElement(content)
        json.jsonObject["url"]?.jsonPrimitive?.content ?: ""
    } catch (e: Exception) {
        ""
    }
}

/**
 * 获取消息类型名称
 */
@Composable
private fun getMessageTypeName(msgType: Int): String {
    return stringResource(
        when (msgType) {
            1 -> R.string.pm_msg_type_text
            2 -> R.string.pm_msg_image
            5 -> R.string.pm_msg_type_recall
            6 -> R.string.pm_msg_emote
            7 -> R.string.pm_msg_type_share
            10 -> R.string.pm_msg_type_notice
            11 -> R.string.pm_msg_type_video
            12 -> R.string.pm_lst_article
            13 -> R.string.pm_msg_type_image_card
            14 -> R.string.pm_msg_type_share
            else -> R.string.pm_msg_type_generic
        }
    )
}

// 会话列表组合期热路径：共享 formatter，避免每行每帧新建 SimpleDateFormat。
// 仅主线程（Compose 组合）调用，不涉及 SimpleDateFormat 的线程安全问题。
private val chatTimeFormatter = SimpleDateFormat("HH:mm", Locale.getDefault())
private val chatDateTimeFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

/**
 * 格式化消息时间：与 PiliPlus `DateFormatUtils.chatFormat` 对齐——
 * 今天 HH:mm / 昨天 HH:mm / 更早 yyyy-MM-dd HH:mm。
 */
@Composable
private fun formatMessageTime(timestamp: Long): String {
    if (timestamp == 0L) return ""

    val now = Calendar.getInstance()
    val msgTime = Calendar.getInstance().apply { timeInMillis = timestamp * 1000 }

    val sameDay = now.get(Calendar.YEAR) == msgTime.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == msgTime.get(Calendar.DAY_OF_YEAR)
    if (sameDay) return chatTimeFormatter.format(Date(timestamp * 1000))

    val yesterday = now.apply { add(Calendar.DAY_OF_YEAR, -1) }
    val isYesterday = yesterday.get(Calendar.YEAR) == msgTime.get(Calendar.YEAR) &&
            yesterday.get(Calendar.DAY_OF_YEAR) == msgTime.get(Calendar.DAY_OF_YEAR)
    if (isYesterday) return stringResource(R.string.pm_msg_yesterday_time, chatTimeFormatter.format(Date(timestamp * 1000)))

    return chatDateTimeFormatter.format(Date(timestamp * 1000))
}

/**
 * 聊天页返回胶囊未读数展示策略（如 `< 12` / `< 1219` / `< 9999+`）：
 * 仅在普通返回模式、当前账号未读数大于 0 且屏幕宽度充足（>= 360dp）时展示高对比未读徽标；
 * 未知（null）、真实 0、关闭按钮态或极窄分屏下保持纯图标返回，避免误导零值或挤压标题。
 */
internal fun resolveChatBackUnreadLabel(
    unreadTotal: Int?,
    showCloseButton: Boolean,
    screenWidthDp: Int = 411,
): NavBackButtonLabelSpec? {
    if (showCloseButton || screenWidthDp < 360) return null
    val count = unreadTotal ?: return null
    if (count <= 0) return null
    val formatted = if (count > 9999) "9999+" else count.toString()
    return NavBackButtonLabelSpec(text = formatted, isNumericBadge = true)
}
