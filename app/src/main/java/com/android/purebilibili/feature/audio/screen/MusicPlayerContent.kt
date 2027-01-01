package com.android.purebilibili.feature.audio.screen

import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.lifecycle.repeatOnLifecycle
import com.android.purebilibili.feature.audio.local.toPlaylistItem
import com.android.purebilibili.core.ui.liquidglass.primitives.withGlassCorners
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.store.player.PlayerMenuStore
import com.android.purebilibili.feature.video.ui.components.PLAYER_MENU_EDITOR_TITLE
import com.android.purebilibili.feature.video.ui.components.PlayerMenuAction
import com.android.purebilibili.feature.video.ui.components.PlayerMenuEditorPanel
import com.android.purebilibili.feature.video.ui.components.playerMenuToggleValue
import com.android.purebilibili.feature.video.ui.components.rememberPlayerMenuConfiguration
import com.android.purebilibili.feature.video.ui.components.visibleEntries
import com.android.purebilibili.navigation.tabSelectedPage
import com.android.purebilibili.navigation.tabIndicatorPosition
import androidx.compose.foundation.clickable
import com.android.purebilibili.core.ui.common.verticalPriorityHorizontalPagerSwipe
import com.android.purebilibili.core.ui.components.appActionClickable

import com.android.purebilibili.core.ui.AppContentColors

import com.android.purebilibili.core.ui.components.withTabularNumbers
import top.yukonga.miuix.kmp.basic.PopupPositionProvider

import com.android.purebilibili.navigation.animatePagerSelection

import coil3.request.allowHardware

import android.os.Build
import androidx.media3.common.Player
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateBounds
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import com.android.purebilibili.core.ui.components.AppHorizontalPager as HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.ui.motion.softLandingSpring
import com.android.purebilibili.core.ui.foldable.FoldableHingePaneSide
import com.android.purebilibili.core.ui.foldable.foldableHingePaneParallax
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.theme.calculateContrastRatio
import com.android.purebilibili.core.ui.components.AppFilledIconButton
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.appElasticPress
import com.android.purebilibili.core.ui.components.rememberAppElasticPressState
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppIconButtonDefaults
import com.android.purebilibili.core.ui.components.LocalAppTopBarIconDecorationEnabled
import com.android.purebilibili.feature.home.components.resolveBiliPaiBottomBarContainerColor
import com.android.purebilibili.core.ui.components.AppLinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.palette.graphics.Palette
import coil3.ImageLoader
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.android.purebilibili.core.lifecycle.BackgroundManager
import com.android.purebilibili.core.util.AppHingeOrientation
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.feature.audio.lyrics.BiliSubtitleLyricsPolicy
import com.android.purebilibili.feature.audio.lyrics.LyricDocument
import com.android.purebilibili.feature.audio.lyrics.LyricLine
import com.android.purebilibili.feature.audio.lyrics.halcyon.HALCYON_DEFAULT_PERSPECTIVE_ANGLE
import com.android.purebilibili.feature.audio.lyrics.halcyon.AppleMusicLyricsView
import com.android.purebilibili.feature.audio.lyrics.halcyon.mapToHalcyonLyrics
import com.android.purebilibili.feature.audio.lyrics.halcyon.currentLyricIndexAt
import com.android.purebilibili.feature.audio.lyrics.halcyon.playerLyricPerspective
import com.android.purebilibili.core.ui.popup.appGlassDrawerSurface
import com.android.purebilibili.feature.audio.lyrics.resolveActiveLyricIndex
import com.android.purebilibili.feature.audio.lyrics.resolveDisplaySecondaryRows
import com.android.purebilibili.feature.audio.lyrics.resolveLastStartedLyricIndex
import com.android.purebilibili.feature.audio.lyrics.resolveStableLyricIndex
import com.android.purebilibili.feature.audio.lyrics.resolveCharHighlightAlpha
import com.android.purebilibili.feature.audio.lyrics.resolveLineSweepProgress
import com.android.purebilibili.feature.audio.lyrics.resolveLyricFocusScrollOffsetPx
import com.android.purebilibili.feature.audio.lyrics.resolveSpanHighlightProgress
import com.android.purebilibili.feature.audio.player.MusicPlayerUiState
import com.android.purebilibili.feature.audio.player.MusicQueueItemUi
import com.android.purebilibili.feature.home.components.BottomBarLiquidSegmentedControl
import com.android.purebilibili.feature.home.components.LiquidGlassTuning
import com.android.purebilibili.feature.home.components.biliPaiFloatingDockShell
import com.android.purebilibili.feature.home.components.resolveLiquidGlassTuning
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.store.SettingsManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.android.purebilibili.feature.video.playback.audio.AudioQualityOption
import com.android.purebilibili.feature.video.player.PlayMode
import com.android.purebilibili.feature.video.ui.components.AudioQualitySelectionMenu
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.VolumeDown
import androidx.compose.material.icons.outlined.VolumeUp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.blur.Backdrop as MiuixBackdrop
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.AppDialogAction

internal enum class MusicGlassMaterialMode {
    LIQUID,
    FROSTED,
    SURFACE,
}

internal data class MusicPlayerMaterial(
    val mode: MusicGlassMaterialMode,
    val backdropColor: Color,
    val surfaceColor: Color,
    val contentColor: Color,
    val accentColor: Color,
    val borderColor: Color,
    val shadowColor: Color,
    val likeColor: Color,
)

internal val LocalMusicPlayerMaterial = staticCompositionLocalOf {
    MusicPlayerMaterial(
        mode = MusicGlassMaterialMode.SURFACE,
        backdropColor = Color.Unspecified,
        surfaceColor = Color.Unspecified,
        contentColor = Color.Unspecified,
        accentColor = Color.Unspecified,
        borderColor = Color.Unspecified,
        shadowColor = Color.Unspecified,
        likeColor = Color.Unspecified,
    )
}

internal val LocalMusicPlayerBackdropColorState = staticCompositionLocalOf<State<Color>> {
    mutableStateOf(Color.Unspecified)
}

/** 当前听视频页前景色（随封面色板明暗切换，保证可读）。 */
internal val MusicContentColor: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalMusicPlayerMaterial.current.contentColor

/** 与视频播放器一致的主题强调色（控件高亮、进度、选中态）。 */
internal val MusicAccentColor: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalMusicPlayerMaterial.current.accentColor

internal val MusicLikeColor: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalMusicPlayerMaterial.current.likeColor

internal val MusicShadowColor: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalMusicPlayerMaterial.current.shadowColor

/**
 * 听视频/音乐页正文色：按背景亮度在可读 token 间切换，并确保高对比度。
 *
 * - 亮底 → [onLightBackground]（对应高对比暗色字）
 * - 暗底 → [onDarkBackground]（对应高对比亮色字）
 */
internal fun resolveMusicPlayerContentColor(
    backgroundColor: Color,
    onLightBackground: Color,
    onDarkBackground: Color,
    lightLuminanceThreshold: Float = 0.45f,
): Color {
    val isLightBackground = backgroundColor.luminance() >= lightLuminanceThreshold
    val target = if (isLightBackground) onLightBackground else onDarkBackground
    val alternate = if (isLightBackground) onDarkBackground else onLightBackground
    val targetContrast = calculateContrastRatio(target, backgroundColor)
    val alternateContrast = calculateContrastRatio(alternate, backgroundColor)
    return if (targetContrast >= alternateContrast) {
        target
    } else {
        alternate
    }
}

internal fun resolveMusicPlayerThemeContentColors(
    colorScheme: ColorScheme,
): Pair<Color, Color> {
    val isDark = colorScheme.surface.luminance() < 0.5f
    // onLightBackground: 浅色背景下使用暗色文字
    // onDarkBackground: 深色背景下使用浅色文字
    val onLight = if (isDark) colorScheme.inverseOnSurface else colorScheme.onSurface
    val onDark = if (isDark) colorScheme.onSurface else colorScheme.inverseOnSurface
    return onLight to onDark
}

@Composable
internal fun resolveMusicPlayerThemeContentColors(): Pair<Color, Color> =
    resolveMusicPlayerThemeContentColors(MaterialTheme.colorScheme)

/** Bottom controls inherit the artwork palette while staying on the dark immersive floor. */
internal fun resolveMusicImmersivePanelColor(
    backgroundColor: Color,
    surfaceColor: Color,
    darkOverlayFraction: Float = 0.45f,
): Color = lerp(
    start = backgroundColor,
    stop = surfaceColor,
    fraction = darkOverlayFraction.coerceIn(0f, 1f),
)

/** Frosted glass container tint adapting to background color and dark/light environment. */
@Composable
internal fun resolveMusicGlassContainerColor(
    glassTintColor: Color,
    isDark: Boolean
): Color {
    val materialColor = LocalMusicPlayerMaterial.current.surfaceColor
    if (materialColor != Color.Unspecified) return materialColor
    val base = glassTintColor.takeOrElse { MaterialTheme.colorScheme.surface }
    val tonalTarget = if (isDark) {
        MaterialTheme.colorScheme.surfaceBright
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    return lerp(base, tonalTarget, if (isDark) 0.24f else 0.40f)
        .copy(alpha = if (isDark) 0.28f else 0.42f)
}

/** Frosted glass subtle border adapting to dark/light environment. */
@Composable
internal fun resolveMusicGlassBorderColor(
    glassTintColor: Color,
    isDark: Boolean
): Color {
    val materialColor = LocalMusicPlayerMaterial.current.borderColor
    if (materialColor != Color.Unspecified) return materialColor
    val base = glassTintColor.takeOrElse { MaterialTheme.colorScheme.surface }
    val edge = if (isDark) AppContentColors.primaryText() else MaterialTheme.colorScheme.outline
    return lerp(base, edge, if (isDark) 0.42f else 0.28f)
        .copy(alpha = if (isDark) 0.30f else 0.22f)
}

/** Pick a theme accent that remains readable in the player controls and lyrics area. */
internal fun resolveMusicPlayerAccentColor(primary: Color, inversePrimary: Color): Color {
    val brightestFloor = Color(0xFF4D4D4D)
    return listOf(primary, inversePrimary, Color.White)
        .firstOrNull { calculateContrastRatio(it, brightestFloor) >= 4.5f }
        ?: Color.White
}

// Halcyon-style palette backdrop: keep the cover color readable under lyrics without
// washing the page into flat grey. Lighter scrim than the old heavy black stack.
internal val MusicArtworkScrimColors = listOf(
    Color.Black.copy(alpha = 0.18f),
    Color.Black.copy(alpha = 0.34f),
    Color.Black.copy(alpha = 0.50f),
)

internal val LocalMusicPlaybackPositionState =
    staticCompositionLocalOf<androidx.compose.runtime.State<Long>?> { null }

internal val LocalMusicPlaybackPlayer =
    staticCompositionLocalOf<Player?> { null }

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalSharedTransitionApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)
@Composable
internal fun MusicPlayerContent(
    sourceState: MusicPlayerUiState,
    playbackPositionSource: Player? = null,
    playbackPositionIdentity: String? = null,
    positionMsFlow: kotlinx.coroutines.flow.StateFlow<Long>? = null,
    customizeMoreMenu: Boolean = false,
    onBack: () -> Unit,
    onMinimize: (() -> Unit)? = null,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onPrevious: (() -> Unit)? = null,
    onNext: (() -> Unit)? = null,
    onQueueItemSelected: (Int) -> Unit = {},
    onQueueMove: ((Int, Int) -> Unit)? = null,
    onQueueRemove: ((Int) -> Unit)? = null,
    onQueueBlacklist: ((Int) -> Unit)? = null,
    onQueuePlayNext: ((Int) -> Unit)? = null,
    onQueueClear: (() -> Unit)? = null,
    onImportToQueue: ((List<com.android.purebilibili.feature.video.player.PlaylistItem>) -> Unit)? = null,
    onAddLocalTracksToQueue: ((List<com.android.purebilibili.feature.video.player.PlaylistItem>, Boolean) -> Unit)? = null,
    onPlayFromHistory: ((bvid: String, cid: Long) -> Unit)? = null,
    onPlayModeChange: (PlayMode) -> Unit = {},
    onShuffleEnabledChange: (Boolean) -> Unit = {},
    onLyricsOffsetChange: (Long) -> Unit = {},
    subtitleLanguageOptions: List<Pair<String, String>> = emptyList(),
    videoSubtitlesEnabled: Boolean = true,
    onVideoSubtitlesEnabledChange: ((Boolean) -> Unit)? = null,
    selectedSubtitleTrackKey: String? = null,
    onSubtitleTrackSelected: (String) -> Unit = {},
    secondarySubtitleLanguageOptions: List<Pair<String, String>> = emptyList(),
    selectedSecondarySubtitleTrackKey: String? = null,
    onSecondarySubtitleTrackSelected: ((String) -> Unit)? = null,
    secondarySubtitleError: String? = null,
    onLyricsRetry: () -> Unit = {},
    onLyricsSearch: (String) -> Unit = {},
    onLyricsCandidateSelected: (Int) -> Unit = {},
    onVideoModeClick: (() -> Unit)? = null,
    onNearbyHandoffClick: (() -> Unit)? = null,
    onCollectionClick: (() -> Unit)? = null,
    onBlacklistCurrentClick: (() -> Unit)? = null,
    onSleepTimerClick: (() -> Unit)? = null,
    sleepTimerValue: String? = null,
    audioQualityValue: String? = null,
    audioQualityOptions: List<AudioQualityOption> = emptyList(),
    requestedAudioQuality: Int = -1,
    selectedAudioQuality: Int = requestedAudioQuality,
    isHiResAudioSelected: Boolean = false,
    isDolbyAudioSelected: Boolean = false,
    onAudioQualitySelected: ((Int) -> Unit)? = null,
    onPipClick: (() -> Unit)? = null,
    onToggleOrientation: (() -> Unit)? = null,
    orientationActionLabel: String? = null,
    isLiked: Boolean = false,
    isLikeStatusKnown: Boolean = true,
    onLikeClick: (() -> Unit)? = null,
    onCommentsClick: (() -> Unit)? = null,
    isFavorited: Boolean = false,
    onFavoriteClick: (() -> Unit)? = null,
    isFollowing: Boolean = false,
    followStatusKnown: Boolean = false,
    onFollowClick: (() -> Unit)? = null,
    onAuthorClick: (() -> Unit)? = null,
    onDownloadClick: (() -> Unit)? = null,
    onShareClick: (() -> Unit)? = null,
    onSpeedClick: (() -> Unit)? = null,
    onSpeedSelected: ((Float) -> Unit)? = null,
    speedValue: String? = null,
    isInPipMode: Boolean = false,
    liquidGlassEffectsEnabled: Boolean = false,
    lyricsBlurEffectsEnabled: Boolean = true,
    reduceMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    // Only video audio mode supplies a player. Keep its frequent position updates below
    // the parent screen, while ordinary music continues using its existing state flow.
    val playerSurfaceActive = com.android.purebilibili.core.ui.rememberVisualWorkActive() && !isInPipMode
    val lyricTimeline = remember(sourceState.lyrics) {
        sourceState.lyrics?.let { document ->
            com.android.purebilibili.core.player.PlaybackPositionTimeline(
                document.lines.flatMap { line ->
                    listOf(line.startTimeMs + document.offsetMs, line.endTimeMs + document.offsetMs)
                },
            )
        }
    }
    val livePositionState: androidx.compose.runtime.State<Long>? = when {
        positionMsFlow != null -> positionMsFlow.collectAsStateWithLifecycle()
        playbackPositionSource != null -> com.android.purebilibili.core.player.rememberPlaybackPosition(
            player = playbackPositionSource,
            identity = playbackPositionIdentity ?: sourceState.title,
            enabled = playerSurfaceActive,
            timeline = lyricTimeline,
        )
        else -> null
    }
    // 不在 4,900 行根组合体内读取 livePositionState.value；仅进度条与歌词叶子组件通过 CompositionLocal 订阅。
    val state = sourceState
    val context = LocalContext.current
    // 播放器使用沉浸式浅色前景，封面未就绪时也保持统一的暗色底。
    val themeSurfaceColor = com.android.purebilibili.feature.audio.lyrics.halcyon.PlayerPalette.Default.middle
    val adaptiveInfo = LocalAppWindowAdaptiveInfo.current
    val density = LocalDensity.current
    var paletteColor by remember(themeSurfaceColor) { mutableStateOf(themeSurfaceColor) }
    var artworkBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var showQueue by remember { mutableStateOf(false) }
    var isQueueCoverFlow by remember { mutableStateOf(true) }
    var musicTitleCollapsed by rememberSaveable { mutableStateOf(false) }
    var showActions by remember { mutableStateOf(false) }
    var showMoreMenuEditor by remember { mutableStateOf(false) }
    var showLyricsOffsetSettings by remember { mutableStateOf(false) }
    var showAbLoopSheet by remember { mutableStateOf(false) }
    val abLoopController = com.android.purebilibili.feature.video.playback.policy.rememberPlayerAbLoopController(
        player = playbackPositionSource,
        identityKey = playbackPositionIdentity ?: "${sourceState.title}_${sourceState.durationMs}",
        fallbackIsPlaying = sourceState.isPlaying,
        fallbackPositionProvider = { positionMsFlow?.value ?: sourceState.positionMs },
        fallbackDurationProvider = { sourceState.durationMs },
        onSeekTo = onSeek,
    )
    var expandedRightPaneTab by remember { mutableStateOf(ExpandedRightPaneTab.LYRICS) }
    var compactLandscapeLyrics by rememberSaveable { mutableStateOf(false) }
    var layoutPreferenceName by rememberSaveable {
        mutableStateOf(MusicPlayerLayoutPreference.AUTO.name)
    }
    var showAudioQuality by remember { mutableStateOf(false) }
    var showAudioBluetoothDialog by remember { mutableStateOf(false) }
    val audioOutputDevice by remember(context) {
        com.android.purebilibili.core.player.audio.AudioOutputRouteMonitor.observe(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember(context) {
            com.android.purebilibili.core.player.audio.AudioOutputRouteMonitor.current()
        }
    )
    val spatialAudioStatus by remember(context) {
        com.android.purebilibili.core.player.audio.SpatialAudioStatusMonitor.observe(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember(context) {
            com.android.purebilibili.core.player.audio.SpatialAudioStatusMonitor.snapshot(context)
        }
    )
    val musicAudioAmplification by remember(context) {
        com.android.purebilibili.core.store.player.PiliPlayerMenuStore.amplification(context)
    }.collectAsStateWithLifecycle(initialValue = 1f)
    val musicMonoAudioEnabled by remember(context) {
        com.android.purebilibili.core.store.player.PiliPlayerMenuStore.monoAudioEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val musicBluetoothSafeGainEnabled by remember(context) {
        com.android.purebilibili.core.store.player.PiliPlayerMenuStore.bluetoothSafeGainEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val musicBluetoothDisconnectRewindEnabled by remember(context) {
        com.android.purebilibili.core.store.player.PiliPlayerMenuStore.bluetoothDisconnectRewindEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val musicBluetoothHeadphoneHiResEnabled by remember(context) {
        com.android.purebilibili.core.store.player.PiliPlayerMenuStore.bluetoothHeadphoneHiResPolicyEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val musicBluetoothMediaButtonBehavior by remember(context) {
        com.android.purebilibili.core.store.player.PiliPlayerMenuStore.bluetoothMediaButtonBehavior(context)
    }.collectAsStateWithLifecycle(
        initialValue = com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior.QUEUE_TRACK
    )
    val musicDeviceProfileKey = remember(audioOutputDevice) { audioOutputDevice.profileStorageKey() }
    val musicAudioEffectPreset = key(audioOutputDevice) {
        remember(context, musicDeviceProfileKey) {
            com.android.purebilibili.core.store.player.PiliPlayerMenuStore.audioEffectPresetForRoute(context, musicDeviceProfileKey)
        }.collectAsStateWithLifecycle(
            initialValue = com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset.OFF,
        ).value
    }
    val musicAudioSyncOffsetMs = key(audioOutputDevice) {
        remember(context, musicDeviceProfileKey) {
            if (musicDeviceProfileKey != null) {
                com.android.purebilibili.core.store.player.PiliPlayerMenuStore.deviceAudioSyncOffsetMs(context, musicDeviceProfileKey)
            } else kotlinx.coroutines.flow.flowOf(0)
        }.collectAsStateWithLifecycle(initialValue = 0).value
    }
    val monoChipLabel = stringResource(R.string.pm_aud_mono)
    val musicAudioOutputChipLabel = remember(audioOutputDevice, musicAudioEffectPreset, musicMonoAudioEnabled, monoChipLabel) {
        val base = audioOutputDevice.productName.ifBlank { audioOutputDevice.kind.label }
        buildList {
            add(base)
            if (musicAudioEffectPreset != com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset.OFF) {
                add(musicAudioEffectPreset.label)
            } else if (musicMonoAudioEnabled) {
                add(monoChipLabel)
            }
        }.joinToString(" · ")
    }
    var showThemeColorPicker by remember { mutableStateOf(false) }
    var showLyricsSearch by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showLocalQueuePicker by remember { mutableStateOf(false) }
    var showPlayHistory by remember { mutableStateOf(false) }
    var showStyleSwitcherMenu by remember { mutableStateOf(false) }
    var progressSeekRevision by remember { mutableIntStateOf(0) }
    // 沉浸模式：播放中静置数秒后控制元素自动减淡，任意点击恢复。
    var musicChromeVisible by remember(state.title) { mutableStateOf(true) }
    var chromeInteractionTick by remember { mutableIntStateOf(0) }
    // 第二段沉浸：降透明静置后进一步真隐藏（顶栏胶囊/进度/音量/次操作/分段控件），
    // 保留封面、歌词与播放三键；进度退化为 2dp 细线。任意点击回到第一段。
    var musicChromeHidden by remember(state.title) { mutableStateOf(false) }
    val showMusicChrome = {
        musicChromeVisible = true
        musicChromeHidden = false
        chromeInteractionTick += 1
    }
    val hasActiveOverlay = showActions || showQueue || showMoreMenuEditor || showLyricsOffsetSettings ||
        showAbLoopSheet || showAudioQuality || showAudioBluetoothDialog ||
        showThemeColorPicker || showLyricsSearch || showImportDialog || showLocalQueuePicker || showPlayHistory ||
        showStyleSwitcherMenu
    LaunchedEffect(state.isPlaying, chromeInteractionTick, musicChromeVisible, hasActiveOverlay) {
        if (state.isPlaying && musicChromeVisible && !hasActiveOverlay) {
            kotlinx.coroutines.delay(5000)
            musicChromeVisible = false
        }
    }
    LaunchedEffect(state.isPlaying, chromeInteractionTick, musicChromeVisible, musicChromeHidden, hasActiveOverlay) {
        if (state.isPlaying && !musicChromeVisible && !musicChromeHidden && !hasActiveOverlay) {
            kotlinx.coroutines.delay(5000)
            musicChromeHidden = true
        }
    }
    val musicChromeAlphaState = animateFloatAsState(
        targetValue = if (musicChromeVisible) 1f else 0.28f,
        animationSpec = if (reduceMotion) snap() else tween(400),
        label = "music_chrome_alpha"
    )
    var lyricsControlsVisible by remember(state.title) { mutableStateOf(false) }
    // 翻译开关提升到内容层：顶栏与歌词设置面板共用，保证同一状态源
    val lyricsPreferenceScope = rememberCoroutineScope()
    val videoAudioMode = onVideoSubtitlesEnabledChange != null
    val lyricsShowTranslations by remember(context, videoAudioMode) {
        com.android.purebilibili.core.store.AudioLyricsSettingsStore.observeShowTranslations(context, videoAudioMode)
    }.collectAsStateWithLifecycle(initialValue = !videoAudioMode)
    val toggleLyricsTranslations: () -> Unit = {
        lyricsPreferenceScope.launch {
            com.android.purebilibili.core.store.AudioLyricsSettingsStore.setShowTranslations(context, !lyricsShowTranslations, videoAudioMode)
        }
    }
    val podcastCardSubtitleOverlayEnabled by remember(context) {
        com.android.purebilibili.core.store.AudioLyricsSettingsStore.observePodcastCardSubtitleOverlayEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val togglePodcastCardSubtitleOverlay: () -> Unit = {
        lyricsPreferenceScope.launch {
            com.android.purebilibili.core.store.AudioLyricsSettingsStore.setPodcastCardSubtitleOverlayEnabled(
                context,
                !podcastCardSubtitleOverlayEnabled,
            )
        }
    }
    // All material/layout branches consume the same display projection. Keep original
    // source data intact so re-enabling translations needs no reload or track change.
    val displayLyrics = remember(state.lyrics, lyricsShowTranslations) {
        com.android.purebilibili.feature.audio.lyrics.resolveLyricsDisplayDocument(
            state.lyrics, lyricsShowTranslations,
        )
    }
    val displayState = state.copy(lyrics = displayLyrics)
    var lyricSearchText by remember(state.title) { mutableStateOf(state.title) }
    val currentItem = remember(state.title, state.artist, state.coverUrl) {
        state.queue.getOrNull(state.currentQueueIndex) ?: MusicQueueItemUi(
            stableId = "current",
            title = state.title.ifBlank { context.getString(R.string.pm_aud_playing) },
            artist = state.artist,
            coverUrl = state.coverUrl
        )
    }
    val (effectiveQueue, effectiveCurrentIndex) = remember(state.queue, state.currentQueueIndex, currentItem) {
        val realQueue = state.queue.ifEmpty { listOf(currentItem) }
        realQueue to if (state.queue.isEmpty()) {
            0
        } else {
            state.currentQueueIndex.coerceIn(0, realQueue.lastIndex)
        }
    }
    val systemReduceMotion = com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion()
    val effectiveReduceMotion = reduceMotion || systemReduceMotion || BackgroundManager.isInBackground
    val musicBackdropSource = rememberChromeBackdropSource()
    // The source and all liquid overlays are siblings in this draw tree, so the content layer is
    // recorded before the overlays sample it. Mount the glass chrome on the first composition.
    val musicBackdrop = musicBackdropSource.backdrop
    val homeSettings by remember(context) {
        SettingsManager.getHomeSettings(context)
    }.collectAsStateWithLifecycle(initialValue = SettingsManager.getInitialHomeSettings())
    val settingsScope = rememberCoroutineScope()
    val storedPlayerUiStyle by remember(context) { SettingsManager.getMusicPlayerUiStyle(context) }
        .collectAsStateWithLifecycle<SettingsManager.MusicPlayerUiStyle?>(initialValue = null)
    val playerUiStyle = storedPlayerUiStyle ?: SettingsManager.MusicPlayerUiStyle.ALBUM
    val isPodcastPlayerUi = playerUiStyle == SettingsManager.MusicPlayerUiStyle.PODCAST
    val isLyricsOnlyPlayerUi = playerUiStyle == SettingsManager.MusicPlayerUiStyle.LYRICS_ONLY
    val podcastVideoPreviewEnabled by remember(context) {
        com.android.purebilibili.core.store.AudioLyricsSettingsStore
            .observePodcastVideoPreviewEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val storedLyricsUiStyle by remember(context) { SettingsManager.getMusicLyricsUiStyle(context) }
        .collectAsStateWithLifecycle<SettingsManager.MusicLyricsUiStyle?>(initialValue = null)
    val lyricsUiStyle = storedLyricsUiStyle ?: SettingsManager.MusicLyricsUiStyle.ARC
    val themeColorMode by remember(context) {
        com.android.purebilibili.core.store.AudioLyricsSettingsStore.observeThemeColorMode(context)
    }.collectAsStateWithLifecycle(
        initialValue = com.android.purebilibili.core.store.MusicThemeColorMode.FOLLOW_COVER
    )
    val customThemeColorHex by remember(context) {
        com.android.purebilibili.core.store.AudioLyricsSettingsStore.observeCustomThemeColorHex(context)
    }.collectAsStateWithLifecycle(
        initialValue = com.android.purebilibili.core.store.AudioLyricsSettingsStore.DEFAULT_CUSTOM_THEME_COLOR_HEX
    )
    val liquidGlassTuning = remember(
        homeSettings.liquidGlassProgress,
        homeSettings.liquidGlassAdvancedSettings,
        homeSettings.liquidGlassReadabilityMode,
    ) {
        resolveLiquidGlassTuning(
            progress = homeSettings.liquidGlassProgress,
            advancedSettings = homeSettings.liquidGlassAdvancedSettings,
            readabilityMode = homeSettings.liquidGlassReadabilityMode,
        )
    }

    var paletteAccent by remember(themeSurfaceColor) { mutableStateOf(themeSurfaceColor) }
    var playerPalette by remember(themeSurfaceColor) {
        mutableStateOf(com.android.purebilibili.feature.audio.lyrics.halcyon.PlayerPalette.Default)
    }
    LaunchedEffect(state.coverUrl, themeSurfaceColor) {
        val result = loadMusicArtwork(context.imageLoader, state.coverUrl, context)
        artworkBitmap = result?.bitmap
        paletteColor = result?.baseColor ?: themeSurfaceColor
        paletteAccent = result?.accentColor ?: (result?.baseColor ?: themeSurfaceColor)
        playerPalette = result?.palette
            ?: com.android.purebilibili.feature.audio.lyrics.halcyon.PlayerPalette.Default
    }

    val appThemePrimary = MaterialTheme.colorScheme.primary
    val customSeedColor = remember(customThemeColorHex) {
        Color(
            com.android.purebilibili.core.store.AudioLyricsSettingsStore
                .parseHexColorArgb(customThemeColorHex) ?: 0xFF2F7DFF
        )
    }
    val effectivePlayerPalette = remember(themeColorMode, appThemePrimary, customSeedColor, playerPalette) {
        when (themeColorMode) {
            com.android.purebilibili.core.store.MusicThemeColorMode.FOLLOW_COVER -> playerPalette
            com.android.purebilibili.core.store.MusicThemeColorMode.FOLLOW_APP_THEME ->
                com.android.purebilibili.feature.audio.lyrics.halcyon.PlayerPalette.fromSeedColor(appThemePrimary)
            com.android.purebilibili.core.store.MusicThemeColorMode.OBSIDIAN_PURE ->
                com.android.purebilibili.feature.audio.lyrics.halcyon.PlayerPalette.Default
            com.android.purebilibili.core.store.MusicThemeColorMode.CUSTOM ->
                com.android.purebilibili.feature.audio.lyrics.halcyon.PlayerPalette.fromSeedColor(customSeedColor)
            else -> com.android.purebilibili.feature.audio.lyrics.halcyon.PlayerPalette.fromSeedColor(
                Color(themeColorMode.seedArgb ?: 0xFF2F7DFF)
            )
        }
    }
    val effectiveBaseColor = if (themeColorMode == com.android.purebilibili.core.store.MusicThemeColorMode.FOLLOW_COVER) {
        paletteColor
    } else {
        effectivePlayerPalette.middle
    }
    val effectiveAccentColor = if (themeColorMode == com.android.purebilibili.core.store.MusicThemeColorMode.FOLLOW_COVER) {
        paletteAccent
    } else {
        effectivePlayerPalette.accent
    }
    val backgroundColorState = animateColorAsState(
        targetValue = effectiveBaseColor,
        animationSpec = if (effectiveReduceMotion) snap() else AppMotionTokens.emphasizedSpec(),
        label = "music_palette"
    )
    LaunchedEffect(backgroundColorState) {
        snapshotFlow { backgroundColorState.value }
            .distinctUntilChanged()
            .collect {
                com.android.purebilibili.feature.audio.player.AudioNowPlayingSession
                    .publishImmersiveBackdropColor(it)
            }
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            com.android.purebilibili.feature.audio.player.AudioNowPlayingSession
                .publishImmersiveBackdropColor(null)
        }
    }
    val glassEnabled = resolveMusicLiquidGlassEnabled(
        sdkInt = Build.VERSION.SDK_INT,
        effectsEnabled = liquidGlassEffectsEnabled,
        isAppInBackground = BackgroundManager.isInBackground,
        reduceMotion = effectiveReduceMotion
    )
    val storedCoverStyleName by remember(context) {
        com.android.purebilibili.core.store.AudioLyricsSettingsStore.observeCoverStyleName(context)
    }.collectAsStateWithLifecycle(initialValue = null)
    val coverStyle = remember(storedCoverStyleName) {
        storedCoverStyleName?.let { name ->
            runCatching { MusicCoverStyle.valueOf(name) }.getOrNull()
        } ?: MusicCoverStyle.APPLE_MUSIC_CARD
    }
    val cycleCoverStyle: () -> Unit = {
        val next = resolveNextCoverStyle(coverStyle)
        settingsScope.launch {
            com.android.purebilibili.core.store.AudioLyricsSettingsStore.setCoverStyleName(context, next.name)
        }
    }
    // 封面律动只影响背景绘制，关闭时保留各材质原有组件参数。
    val storedAudioSpectrumEnabled by remember(context) { SettingsManager.getAudioSpectrumEnabled(context) }
        .collectAsStateWithLifecycle<Boolean?>(initialValue = null)
    val audioSpectrumEnabled = storedAudioSpectrumEnabled == true
    val chromeSpec = resolveMusicPlayerChromeSpec(
        uiStyle = LocalAppUiStyle.current,
        glassEnabled = glassEnabled,
        coverStyle = coverStyle
    )
    val pageBackground = effectiveBaseColor
    val resolvedContentColor = Color.White
    // Immersive artwork owns this page's contrast; ordinary controls use one neutral foreground.
    val resolvedAccentColor = resolvedContentColor
    val isDarkEnvironment = true
    val materialMode = when {
        glassEnabled -> MusicGlassMaterialMode.LIQUID
        musicBackdrop != null -> MusicGlassMaterialMode.FROSTED
        else -> MusicGlassMaterialMode.SURFACE
    }
    val materialSurfaceColor = Color.Black.copy(alpha = 0.42f)
    val materialBorderColor = Color.White.copy(alpha = 0.28f)
    val musicMaterial = MusicPlayerMaterial(
        mode = materialMode,
        backdropColor = effectiveBaseColor,
        surfaceColor = materialSurfaceColor,
        contentColor = resolvedContentColor,
        accentColor = resolvedAccentColor,
        borderColor = materialBorderColor,
        shadowColor = MaterialTheme.colorScheme.scrim,
        likeColor = AppContentColors.error(),
    )

    CompositionLocalProvider(
        com.android.purebilibili.feature.audio.lyrics.halcyon.LocalPlayerSurfaceActive provides playerSurfaceActive,
        LocalMusicPlayerMaterial provides musicMaterial,
        LocalMusicPlayerBackdropColorState provides backgroundColorState,
        LocalMusicPlaybackPositionState provides livePositionState,
        LocalMusicPlaybackPlayer provides playbackPositionSource.takeIf {
            isPodcastPlayerUi && podcastVideoPreviewEnabled
        },
        com.android.purebilibili.core.ui.LocalAppButtonSlotColorCorrectionEnabled provides false,
    ) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .drawBehind { drawRect(backgroundColorState.value) }
    ) {
        val availableWidthDp = maxWidth.value.roundToInt()
        val availableHeightDp = maxHeight.value.roundToInt()
        val layoutPreference = remember(layoutPreferenceName) {
            runCatching { MusicPlayerLayoutPreference.valueOf(layoutPreferenceName) }
                .getOrDefault(MusicPlayerLayoutPreference.AUTO)
        }
        val hingeBounds = adaptiveInfo.foldingFeature.hingeBounds
        val hingeStartDp = hingeBounds?.let { bounds ->
            val startPx = when (adaptiveInfo.foldingFeature.hingeOrientation) {
                AppHingeOrientation.Horizontal -> bounds.top
                AppHingeOrientation.Vertical -> bounds.left
                AppHingeOrientation.None -> return@let null
            }
            (startPx / density.density).roundToInt()
        }
        val hingeEndDp = hingeBounds?.let { bounds ->
            val endPx = when (adaptiveInfo.foldingFeature.hingeOrientation) {
                AppHingeOrientation.Horizontal -> bounds.bottom
                AppHingeOrientation.Vertical -> bounds.right
                AppHingeOrientation.None -> return@let null
            }
            (endPx / density.density).roundToInt()
        }
        val layout = resolveMusicPlayerLayout(
            widthDp = availableWidthDp,
            heightDp = availableHeightDp,
            fontScale = density.fontScale,
            isInPipMode = isInPipMode,
            preference = layoutPreference,
            posture = adaptiveInfo.posture,
            hingeOrientation = adaptiveInfo.foldingFeature.hingeOrientation,
            hingeStartDp = hingeStartDp,
            hingeEndDp = hingeEndDp,
            hasObstructingHinge = adaptiveInfo.foldingFeature.hasObstructingHinge,
        )
        val pagerState = rememberPagerState(pageCount = { 2 })
        val queueVisibility = remember { MutableTransitionState(false) }
        queueVisibility.targetState = showQueue && layout in setOf(
            MusicPlayerLayout.COMPACT_PAGER, MusicPlayerLayout.COMPACT_LANDSCAPE,
        ) && !isInPipMode
        val queueBackdropSource = rememberChromeBackdropSource()
        // 只记录面板下方的播放器，面板自身与其弹窗不进入采样，避免递归绘制。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (glassEnabled && (queueVisibility.currentState || queueVisibility.targetState)) {
                    queueBackdropSource.modifier
                } else Modifier),
        ) {
        if (layout != MusicPlayerLayout.PIP_ARTWORK) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(musicBackdropSource.modifier)
                    .drawBehind { drawRect(backgroundColorState.value) }
            ) {
                MusicArtworkBackground(
                    bitmap = artworkBitmap.takeIf {
                        themeColorMode == com.android.purebilibili.core.store.MusicThemeColorMode.FOLLOW_COVER
                    },
                    palette = effectivePlayerPalette,
                    glowColor = effectiveAccentColor,
                    fallbackColor = effectiveBaseColor,
                    isPlaying = state.isPlaying,
                    atmosphereEnabled = audioSpectrumEnabled,
                    reduceMotion = effectiveReduceMotion,
                    lyricsPageProgress = {
                        when {
                            isLyricsOnlyPlayerUi -> 1f
                            layout == MusicPlayerLayout.COMPACT_PAGER ->
                                (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
                            else -> 0f
                        }
                    },
                )
            }
        }
        val layoutEnterFloatSpec = AppMotionTokens.emphasizedSpec<Float>()
        val layoutExitFloatSpec = AppMotionTokens.standardSpec<Float>()
        AnimatedContent(
            targetState = layout,
            transitionSpec = {
                if (!shouldAnimateMusicPlayerLayoutTransition(initialState, targetState, effectiveReduceMotion)) {
                    EnterTransition.None togetherWith ExitTransition.None using SizeTransform(clip = false)
                } else {
                    val isExpanding = targetState == MusicPlayerLayout.EXPANDED_SPLIT ||
                        targetState == MusicPlayerLayout.TABLETOP
                    val enterScale = if (isExpanding) 0.96f else 1.03f
                    (fadeIn(animationSpec = layoutEnterFloatSpec) +
                        scaleIn(initialScale = enterScale, animationSpec = layoutEnterFloatSpec))
                        .togetherWith(fadeOut(animationSpec = layoutExitFloatSpec))
                        .using(SizeTransform(clip = false))
                }
            },
            contentKey = { it },
            label = "music_player_foldable_layout",
            modifier = Modifier.fillMaxSize(),
        ) { targetLayout ->
        when (targetLayout) {
            MusicPlayerLayout.PIP_ARTWORK -> MusicArtwork(
                coverUrl = state.coverUrl,
                bitmap = artworkBitmap,
                modifier = Modifier.fillMaxSize(),
                shape = RectangleShape
            )

            MusicPlayerLayout.COMPACT_LANDSCAPE -> {
                androidx.activity.compose.BackHandler(enabled = !isLyricsOnlyPlayerUi && compactLandscapeLyrics) {
                    compactLandscapeLyrics = false
                }
                Row(
                    modifier = Modifier.fillMaxSize().safeDrawingPadding()
                        .padding(start = 24.dp, end = 24.dp, top = 52.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isLyricsOnlyPlayerUi) {
                        LyricsOnlyUpperPane(
                            state = displayState,
                            glassEnabled = glassEnabled,
                            onPlayPause = onPlayPause,
                            onSeek = { positionMs ->
                                progressSeekRevision += 1
                                onSeek(positionMs)
                            },
                            onPrevious = onPrevious,
                            onNext = onNext,
                            onLyricsOffsetChange = onLyricsOffsetChange,
                            onLyricsRetry = onLyricsRetry,
                            onOpenLyricsSearch = { showLyricsSearch = true },
                            onTranslateClick = {
                                showMusicChrome()
                                if (subtitleLanguageOptions.isNotEmpty()) showLyricsOffsetSettings = true
                                else toggleLyricsTranslations()
                            },
                            blurEffectsEnabled = lyricsBlurEffectsEnabled,
                            reduceMotion = effectiveReduceMotion,
                            glassTintColor = effectiveBaseColor,
                            isDarkEnvironment = isDarkEnvironment,
                            liquidGlassTuning = liquidGlassTuning,
                            miuixBackdrop = musicBackdrop,
                            progressSeekRevision = progressSeekRevision,
                            controlsVisible = lyricsControlsVisible,
                            onControlsVisibleChange = {
                                lyricsControlsVisible = it
                                showMusicChrome()
                            },
                            playerLayout = layout,
                            lyricsUiStyle = lyricsUiStyle,
                            showTranslations = lyricsShowTranslations,
                            onToggleTranslations = { toggleLyricsTranslations() },
                            modifier = Modifier.weight(1.05f).fillMaxHeight(),
                        )
                    } else {
                    BoxWithConstraints(
                        modifier = Modifier.weight(0.95f).fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        val artworkWidth = resolveCompactLandscapeArtworkWidthDp(
                            paneWidthDp = maxWidth.value.roundToInt(),
                            paneHeightDp = maxHeight.value.roundToInt(),
                            coverStyle = coverStyle,
                            showLyricsControls = compactLandscapeLyrics,
                        ).dp
                        Column(
                            modifier = Modifier.width(artworkWidth),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val landscapeLivePositionState = LocalMusicPlaybackPositionState.current
                            if (isPodcastPlayerUi) {
                                val emphasizedSlideSpec = AppMotionTokens.emphasizedSpec<IntOffset>()
                                val emphasizedFadeSpec = AppMotionTokens.emphasizedSpec<Float>()
                                val standardSlideSpec = AppMotionTokens.standardSpec<IntOffset>()
                                val standardFadeSpec = AppMotionTokens.standardSpec<Float>()
                                AnimatedContent(
                                    targetState = effectiveCurrentIndex,
                                    transitionSpec = {
                                        if (effectiveReduceMotion) {
                                            fadeIn(snap()) togetherWith fadeOut(snap())
                                        } else {
                                            val forward = targetState >= initialState
                                            val inSign = if (forward) 1 else -1
                                            (slideInVertically(emphasizedSlideSpec) { it / 2 * inSign } +
                                                fadeIn(emphasizedFadeSpec)) togetherWith
                                                (slideOutVertically(standardSlideSpec) { -it / 2 * inSign } +
                                                    fadeOut(standardFadeSpec))
                                        }
                                    },
                                    label = "podcast_landscape_artwork",
                                ) { slotIndex ->
                                    val slotItem = effectiveQueue.getOrNull(slotIndex)
                                    val isCurrentSlot = slotIndex == effectiveCurrentIndex
                                    PodcastMediaCard(
                                        coverUrl = if (isCurrentSlot) state.coverUrl else slotItem?.coverUrl.orEmpty(),
                                        bitmap = if (isCurrentSlot) artworkBitmap else null,
                                        isCurrentSlot = isCurrentSlot,
                                        isPlaying = isCurrentSlot && state.isPlaying,
                                        isLoading = isCurrentSlot && state.isLoading,
                                        playbackSpeed = state.playbackSpeed,
                                        reduceMotion = effectiveReduceMotion,
                                        isDarkEnvironment = isDarkEnvironment,
                                        lyrics = if (isCurrentSlot) state.lyrics else null,
                                        fallbackPositionMs = if (isCurrentSlot) state.positionMs else 0L,
                                        onClick = onPlayPause,
                                        onOpenLyrics = null,
                                        showSubtitleOverlay = resolvePodcastCardSubtitleOverlayVisible(
                                            overlayEnabledByUser = podcastCardSubtitleOverlayEnabled,
                                            hasAdjacentLyricsPane = compactLandscapeLyrics,
                                        ),
                                        fitInContainer = false,
                                        modifier = Modifier
                                            .widthIn(max = artworkWidth)
                                            .heightIn(max = (availableHeightDp - 120).coerceAtLeast(160).dp),
                                    )
                                }
                            } else {
                            MusicArtwork(
                                coverUrl = state.coverUrl,
                                bitmap = artworkBitmap,
                                modifier = Modifier.width(artworkWidth),
                                coverStyle = coverStyle,
                                isPlaying = state.isPlaying,
                                rotate = state.isPlaying && !effectiveReduceMotion,
                                playbackSpeed = state.playbackSpeed,
                                reduceMotion = effectiveReduceMotion,
                                isDarkEnvironment = isDarkEnvironment,
                                onClick = cycleCoverStyle,
                                onScrubDeltaMs = { deltaMs ->
                                    val basePos = landscapeLivePositionState?.value ?: state.positionMs
                                    val maxDur = state.durationMs.coerceAtLeast(0L)
                                    val target = (basePos + deltaMs).coerceIn(0L, if (maxDur > 0L) maxDur else Long.MAX_VALUE)
                                    onSeek(target)
                                },
                            )
                            }
                            if (compactLandscapeLyrics) {
                                Spacer(Modifier.height(8.dp))
                                MusicProgress(
                                    state = displayState,
                                    onSeek = { positionMs ->
                                        progressSeekRevision += 1
                                        onSeek(positionMs)
                                    },
                                    glassEnabled = glassEnabled,
                                    glassTintColor = effectiveBaseColor,
                                    isDarkEnvironment = isDarkEnvironment,
                                    miuixBackdrop = musicBackdrop,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(Modifier.height(4.dp))
                                MusicPlayPauseButton(
                                    state = displayState,
                                    onPlayPause = onPlayPause,
                                    sizeDp = 56,
                                    glassEnabled = glassEnabled,
                                    miuixBackdrop = musicBackdrop,
                                    liquidGlassTuning = liquidGlassTuning,
                                    isDarkEnvironment = isDarkEnvironment,
                                )
                            }
                        }
                    }
                    }
                    Box(modifier = Modifier.weight(if (isLyricsOnlyPlayerUi) 0.95f else 1.05f).fillMaxHeight()) {
                        if (!isLyricsOnlyPlayerUi && compactLandscapeLyrics) {
                            LyricsPage(
                                state = displayState,
                                glassEnabled = glassEnabled,
                                onPlayPause = onPlayPause,
                                onSeek = { positionMs ->
                                    progressSeekRevision += 1
                                    onSeek(positionMs)
                                },
                                onPrevious = onPrevious,
                                onNext = onNext,
                                onLyricsOffsetChange = onLyricsOffsetChange,
                                onLyricsRetry = onLyricsRetry,
                                onOpenLyricsSearch = { showLyricsSearch = true },
                                blurEffectsEnabled = lyricsBlurEffectsEnabled,
                                reduceMotion = effectiveReduceMotion,
                                glassTintColor = effectiveBaseColor,
                                isDarkEnvironment = isDarkEnvironment,
                                liquidGlassTuning = liquidGlassTuning,
                                miuixBackdrop = musicBackdrop,
                                progressSeekRevision = progressSeekRevision,
                                controlsVisible = lyricsControlsVisible,
                                onControlsVisibleChange = { lyricsControlsVisible = it },
                                showBottomControls = false,
                                playerLayout = layout,
                                lyricsUiStyle = lyricsUiStyle,
                                showTranslations = lyricsShowTranslations,
                                onToggleTranslations = { toggleLyricsTranslations() },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (isPodcastPlayerUi) {
                            PodcastListenVerticalFeed(
                                queue = effectiveQueue,
                                currentIndex = effectiveCurrentIndex,
                                state = displayState,
                                artworkBitmap = artworkBitmap,
                                chromeSpec = chromeSpec,
                                glassEnabled = glassEnabled,
                                miuixBackdrop = musicBackdrop,
                                liquidGlassTuning = liquidGlassTuning,
                                glassTintColor = effectiveBaseColor,
                                isDarkEnvironment = isDarkEnvironment,
                                reduceMotion = effectiveReduceMotion,
                                isLiked = isLiked,
                                isLikeStatusKnown = isLikeStatusKnown,
                                isFavorited = isFavorited,
                                isFollowing = isFollowing,
                                followStatusKnown = followStatusKnown,
                                sleepTimerValue = sleepTimerValue,
                                onPlayPause = onPlayPause,
                                onSeek = { positionMs ->
                                    progressSeekRevision += 1
                                    onSeek(positionMs)
                                },
                                onQueueItemSelected = onQueueItemSelected,
                                onPlayModeChange = onPlayModeChange,
                                onShuffleEnabledChange = onShuffleEnabledChange,
                                onLikeClick = onLikeClick,
                                onCommentsClick = onCommentsClick,
                                onFavoriteClick = onFavoriteClick,
                                onShareClick = onShareClick,
                                onSpeedClick = onSpeedClick,
                                onSpeedSelected = onSpeedSelected,
                                onSleepTimerClick = onSleepTimerClick,
                                onQueueClick = { showQueue = !showQueue },
                                onFollowClick = onFollowClick,
                                onAuthorClick = onAuthorClick,
                                onOpenLyrics = { compactLandscapeLyrics = true },
                                includeArtwork = false,
                                isCompactLandscape = true,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            PlayerPage(
                                liquidGlassTuning = liquidGlassTuning,
                                state = displayState,
                                artworkBitmap = artworkBitmap,
                                artworkSizeDp = resolveMusicArtworkSizeDp(
                                    availableWidthDp,
                                    availableHeightDp,
                                    targetLayout
                                ),
                                chromeSpec = chromeSpec,
                                glassEnabled = glassEnabled,
                                reduceMotion = effectiveReduceMotion,
                                onPlayPause = onPlayPause,
                                onSeek = { positionMs ->
                                    progressSeekRevision += 1
                                    onSeek(positionMs)
                                },
                                onPrevious = onPrevious,
                                onNext = onNext,
                                onPlayModeChange = onPlayModeChange,
                                onShuffleEnabledChange = onShuffleEnabledChange,
                                isLiked = isLiked,
                                isLikeStatusKnown = isLikeStatusKnown,
                                onLikeClick = onLikeClick,
                                onCommentsClick = onCommentsClick,
                                onQueueClick = { showQueue = !showQueue },
                                isQueueActive = showQueue,
                                miuixBackdrop = musicBackdrop,
                                glassTintColor = effectiveBaseColor,
                                isDarkEnvironment = isDarkEnvironment,
                                coverStyle = coverStyle,
                                onToggleCoverStyle = {
                                    cycleCoverStyle()
                                },
                                showLyricsPreview = false,
                                onOpenLyrics = if (isLyricsOnlyPlayerUi) null else ({ compactLandscapeLyrics = true }),
                                isExpandedLayout = true,
                                compactLandscape = true,
                                showBottomTitleText = !isLyricsOnlyPlayerUi,
                                audioQualityLabel = audioQualityValue,
                                onAudioQualityClick = if (audioQualityOptions.isNotEmpty()) {
                                    { showAudioQuality = true }
                                } else null,
                                audioOutputBadge = musicAudioOutputChipLabel,
                                isHeadphoneAudioOutput = audioOutputDevice.isHeadphoneLike,
                                onAudioOutputBadgeClick = { showAudioBluetoothDialog = true },
                                onSpeedClick = onSpeedClick,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            MusicPlayerLayout.COMPACT_PAGER -> {
                if (isLyricsOnlyPlayerUi) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        MusicLyricsViewportScrims(modifier = Modifier.matchParentSize())
                        PlayerPage(
                            liquidGlassTuning = liquidGlassTuning,
                            state = displayState,
                            artworkBitmap = artworkBitmap,
                            artworkSizeDp = resolveMusicArtworkSizeDp(
                                availableWidthDp,
                                availableHeightDp,
                                targetLayout
                            ),
                            chromeSpec = chromeSpec,
                            glassEnabled = glassEnabled,
                            reduceMotion = effectiveReduceMotion,
                            onPlayPause = onPlayPause,
                            onSeek = { positionMs ->
                                progressSeekRevision += 1
                                onSeek(positionMs)
                            },
                            onPrevious = onPrevious,
                            onNext = onNext,
                            onPlayModeChange = onPlayModeChange,
                            onShuffleEnabledChange = onShuffleEnabledChange,
                            isLiked = isLiked,
                            isLikeStatusKnown = isLikeStatusKnown,
                            onLikeClick = onLikeClick,
                            onCommentsClick = onCommentsClick,
                            onQueueClick = { showQueue = !showQueue },
                            isQueueActive = showQueue,
                            miuixBackdrop = musicBackdrop,
                            glassTintColor = effectiveBaseColor,
                            isDarkEnvironment = isDarkEnvironment,
                            coverStyle = coverStyle,
                            onToggleCoverStyle = {},
                            showLyricsPreview = false,
                            onOpenLyrics = null,
                            showBottomTitleText = false,
                            upperContentOverride = {
                                LyricsOnlyUpperPane(
                                    state = displayState,
                                    glassEnabled = glassEnabled,
                                    onPlayPause = onPlayPause,
                                    onSeek = { positionMs ->
                                        progressSeekRevision += 1
                                        onSeek(positionMs)
                                    },
                                    onPrevious = onPrevious,
                                    onNext = onNext,
                                    onLyricsOffsetChange = onLyricsOffsetChange,
                                    onLyricsRetry = onLyricsRetry,
                                    onOpenLyricsSearch = { showLyricsSearch = true },
                                    onTranslateClick = {
                                        showMusicChrome()
                                        if (subtitleLanguageOptions.isNotEmpty()) showLyricsOffsetSettings = true
                                        else toggleLyricsTranslations()
                                    },
                                    blurEffectsEnabled = lyricsBlurEffectsEnabled,
                                    reduceMotion = effectiveReduceMotion,
                                    glassTintColor = effectiveBaseColor,
                                    isDarkEnvironment = isDarkEnvironment,
                                    liquidGlassTuning = liquidGlassTuning,
                                    miuixBackdrop = musicBackdrop,
                                    progressSeekRevision = progressSeekRevision,
                                    controlsVisible = lyricsControlsVisible,
                                    onControlsVisibleChange = {
                                        lyricsControlsVisible = it
                                        showMusicChrome()
                                    },
                                    playerLayout = layout,
                                    lyricsUiStyle = lyricsUiStyle,
                                    showTranslations = lyricsShowTranslations,
                                    onToggleTranslations = { toggleLyricsTranslations() },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            },
                            chromeVisible = musicChromeVisible,
                            chromeHidden = musicChromeHidden,
                            audioQualityLabel = audioQualityValue,
                            onAudioQualityClick = if (audioQualityOptions.isNotEmpty()) {
                                { showAudioQuality = true }
                            } else null,
                            audioOutputBadge = musicAudioOutputChipLabel,
                            isHeadphoneAudioOutput = audioOutputDevice.isHeadphoneLike,
                            onAudioOutputBadgeClick = { showAudioBluetoothDialog = true },
                            onSpeedClick = onSpeedClick,
                            chromeAlphaProvider = { musicChromeAlphaState.value },
                            onChromeTap = { showMusicChrome() },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                } else {
                val pagerScope = rememberCoroutineScope()
                val openCoverPage: () -> Unit = {
                    showMusicChrome()
                    pagerScope.launch { animatePagerSelection(pagerState, 0) }
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    MusicLyricsViewportScrims(
                        modifier = Modifier
                            .matchParentSize()
                            .graphicsLayer {
                                alpha = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                                    .coerceIn(0f, 1f)
                            },
                    )
                    HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = false,
                        modifier = Modifier.fillMaxSize()
                            .verticalPriorityHorizontalPagerSwipe(pagerState),
                    ) { page ->
                        val childPageVisible by remember(pagerState, page) {
                            derivedStateOf {
                                kotlin.math.abs(pagerState.currentPage + pagerState.currentPageOffsetFraction - page) < 1f
                            }
                        }
                        Box(modifier = Modifier.fillMaxSize()) {
                        if (page == 0) {
                            if (isPodcastPlayerUi) {
                                PodcastListenVerticalFeed(
                                    queue = effectiveQueue,
                                    currentIndex = effectiveCurrentIndex,
                                    state = displayState,
                                    artworkBitmap = artworkBitmap,
                                    chromeSpec = chromeSpec,
                                    glassEnabled = glassEnabled,
                                    miuixBackdrop = musicBackdrop,
                                    liquidGlassTuning = liquidGlassTuning,
                                    glassTintColor = effectiveBaseColor,
                                    isDarkEnvironment = isDarkEnvironment,
                                    reduceMotion = effectiveReduceMotion,
                                    isLiked = isLiked,
                                    isLikeStatusKnown = isLikeStatusKnown,
                                    isFavorited = isFavorited,
                                    isFollowing = isFollowing,
                                    followStatusKnown = followStatusKnown,
                                    sleepTimerValue = sleepTimerValue,
                                    onPlayPause = onPlayPause,
                                    onSeek = { positionMs ->
                                        progressSeekRevision += 1
                                        onSeek(positionMs)
                                    },
                                    onQueueItemSelected = onQueueItemSelected,
                                    onPlayModeChange = onPlayModeChange,
                                    onShuffleEnabledChange = onShuffleEnabledChange,
                                    onLikeClick = onLikeClick,
                                    onCommentsClick = onCommentsClick,
                                    onFavoriteClick = onFavoriteClick,
                                    onShareClick = onShareClick,
                                    onSpeedClick = onSpeedClick,
                                    onSpeedSelected = onSpeedSelected,
                                    onSleepTimerClick = onSleepTimerClick,
                                    onQueueClick = { showQueue = !showQueue },
                                    onFollowClick = onFollowClick,
                                    onAuthorClick = onAuthorClick,
                                    onOpenLyrics = {
                                        pagerScope.launch {
                                            animatePagerSelection(pagerState, 1)
                                        }
                                    },
                                    showSubtitleOverlay = resolvePodcastCardSubtitleOverlayVisible(
                                        overlayEnabledByUser = podcastCardSubtitleOverlayEnabled,
                                        hasAdjacentLyricsPane = false,
                                    ),
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                            PlayerPage(
                                liquidGlassTuning = liquidGlassTuning,
                                state = displayState,
                                artworkBitmap = artworkBitmap,
                                artworkSizeDp = resolveMusicArtworkSizeDp(
                                    availableWidthDp,
                                    availableHeightDp,
                                    targetLayout
                                ),
                                chromeSpec = chromeSpec,
                                glassEnabled = glassEnabled,
                                reduceMotion = effectiveReduceMotion,
                                onPlayPause = onPlayPause,
                                onSeek = { positionMs ->
                                    progressSeekRevision += 1
                                    onSeek(positionMs)
                                },
                                onPrevious = onPrevious,
                                onNext = onNext,
                                onPlayModeChange = onPlayModeChange,
                                onShuffleEnabledChange = onShuffleEnabledChange,
                                isLiked = isLiked,
                                isLikeStatusKnown = isLikeStatusKnown,
                                onLikeClick = onLikeClick,
                                onCommentsClick = onCommentsClick,
                                onQueueClick = { showQueue = !showQueue },
                                isQueueActive = showQueue,
                                miuixBackdrop = musicBackdrop,
                                glassTintColor = effectiveBaseColor,
                                isDarkEnvironment = isDarkEnvironment,
                                coverStyle = coverStyle,
                                onToggleCoverStyle = {
                                    cycleCoverStyle()
                                },
                                showLyricsPreview = true,
                                onOpenLyrics = {
                                    pagerScope.launch {
                                        animatePagerSelection(pagerState, 1)
                                    }
                                },
                                chromeVisible = musicChromeVisible,
                                chromeHidden = musicChromeHidden,
                                audioQualityLabel = audioQualityValue,
                                onAudioQualityClick = if (audioQualityOptions.isNotEmpty()) {
                                    { showAudioQuality = true }
                                } else null,
                                audioOutputBadge = musicAudioOutputChipLabel,
                                isHeadphoneAudioOutput = audioOutputDevice.isHeadphoneLike,
                                onAudioOutputBadgeClick = { showAudioBluetoothDialog = true },
                                onSpeedClick = onSpeedClick,
                                chromeAlphaProvider = { musicChromeAlphaState.value },
                                onChromeTap = { showMusicChrome() },
                                titleCollapsed = musicTitleCollapsed,
                                onToggleTitleCollapsed = { musicTitleCollapsed = !musicTitleCollapsed },
                                modifier = Modifier.padding(bottom = MUSIC_PLAYER_COMPACT_DOCK_BOTTOM_PADDING_DP.dp)
                            )
                            }
                        } else {
                            LyricsPage(
                                pageVisible = childPageVisible,
                                state = displayState,
                                glassEnabled = glassEnabled,
                                onPlayPause = onPlayPause,
                                onSeek = { positionMs ->
                                    progressSeekRevision += 1
                                    onSeek(positionMs)
                                },
                                onPrevious = onPrevious,
                                onNext = onNext,
                                onLyricsOffsetChange = onLyricsOffsetChange,
                                onLyricsRetry = onLyricsRetry,
                                onOpenLyricsSearch = { showLyricsSearch = true },
                                blurEffectsEnabled = lyricsBlurEffectsEnabled,
                                reduceMotion = effectiveReduceMotion,
                                glassTintColor = effectiveBaseColor,
                                isDarkEnvironment = isDarkEnvironment,
                                liquidGlassTuning = liquidGlassTuning,
                                miuixBackdrop = musicBackdrop,
                                progressSeekRevision = progressSeekRevision,
                                controlsVisible = lyricsControlsVisible,
                                onControlsVisibleChange = {
                                    lyricsControlsVisible = it
                                    showMusicChrome()
                                },
                                showBottomControls = false,
                                fullScreenLyrics = true,
                                playerLayout = layout,
                                lyricsUiStyle = lyricsUiStyle,
                                showTranslations = lyricsShowTranslations,
                                onToggleTranslations = { toggleLyricsTranslations() },
                                modifier = Modifier.padding(bottom = MUSIC_PLAYER_COMPACT_DOCK_BOTTOM_PADDING_DP.dp)
                            )
                            // 歌词页不再放右上角迷你封面：与歌词工具行同位冲突，返回封面页由手势与底部 dock 承担
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(
                                        start = 24.dp,
                                        end = 24.dp,
                                        top = 12.dp,
                                        bottom = (MUSIC_PLAYER_COMPACT_DOCK_BOTTOM_PADDING_DP + 12).dp,
                                    ),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                if (liquidGlassEffectsEnabled) {
                                    // 液态玻璃模式保持原有悬浮三键 + 细进度线排版
                                    PlaybackControls(
                                        state = displayState,
                                        onPlayPause = onPlayPause,
                                        onPrevious = onPrevious,
                                        onNext = onNext,
                                        playButtonSizeDp = 56,
                                        glassEnabled = glassEnabled,
                                        miuixBackdrop = musicBackdrop,
                                        liquidGlassTuning = liquidGlassTuning,
                                        skipButtonSizeDp = 48,
                                        isDarkEnvironment = isDarkEnvironment,
                                        // 仅玻璃悬浮三键：逐绘制指令应用透明度，避免离屏层按行高
                                        // 截断按钮全局拖拽的外扩；原生控制条仍走下方独立分支。
                                        modifier = Modifier.graphicsLayer {
                                            alpha = 0.72f
                                            compositingStrategy = CompositingStrategy.ModulateAlpha
                                        },
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    LyricsImmersiveProgress(state = displayState)
                                } else {
                                    // 紧凑 dock：进度线 + 三键 + 封面/歌词切换收进单容器，
                                    // 高度约为原分段控件方案的一半，不再压住歌词。
                                    // 播放中静置时随沉浸节奏减淡、滑出消失，点按歌词区恢复。
                                    AnimatedVisibility(
                                        visible = !musicChromeHidden,
                                        enter = fadeIn(tween(300)) +
                                            slideInVertically(tween(300)) { it / 2 },
                                        exit = fadeOut(tween(300)) +
                                            slideOutVertically(tween(300)) { it / 2 },
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            LyricsImmersiveProgress(state = displayState)
                                            Spacer(Modifier.height(10.dp))
                                            Row(
                                                modifier = Modifier
                                                    .graphicsLayer {
                                                        alpha = musicChromeAlphaState.value
                                                        compositingStrategy = CompositingStrategy.ModulateAlpha
                                                    }
                                                    // 只约束外壳形状，不裁剪子按钮的弹性位移与缩放。
                                                    .background(Color.Black.copy(alpha = 0.42f), CircleShape)
                                                    .border(
                                                        width = 0.8.dp,
                                                        color = Color.White.copy(alpha = 0.16f),
                                                        shape = CircleShape
                                                    )
                                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                MusicDockPagePill(
                                                    label = stringResource(R.string.pm_aud_cover),
                                                    selected = pagerState.currentPage == 0,
                                                    onClick = openCoverPage
                                                )
                                                PlaybackIconButton(
                                                    icon = MusicPlayerIcons.Previous,
                                                    description = stringResource(R.string.pm_aud_prev_track),
                                                    enabled = state.queueControls.hasPrevious && onPrevious != null,
                                                    onClick = onPrevious ?: {},
                                                    sizeDp = 44
                                                )
                                                MusicPlayPauseButton(
                                                    state = displayState,
                                                    onPlayPause = onPlayPause,
                                                    sizeDp = 52,
                                                    glassEnabled = glassEnabled,
                                                    miuixBackdrop = musicBackdrop,
                                                    liquidGlassTuning = liquidGlassTuning,
                                                    isDarkEnvironment = isDarkEnvironment,
                                                )
                                                PlaybackIconButton(
                                                    icon = MusicPlayerIcons.Next,
                                                    description = stringResource(R.string.pm_aud_next_track),
                                                    enabled = state.queueControls.hasNext && onNext != null,
                                                    onClick = onNext ?: {},
                                                    sizeDp = 44
                                                )
                                                MusicDockPagePill(
                                                    label = stringResource(R.string.pm_aud_lyrics),
                                                    selected = pagerState.currentPage == 1,
                                                    onClick = {
                                                        pagerScope.launch {
                                                            animatePagerSelection(pagerState, 1)
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        }
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        // 非液态玻璃下底部已换成歌词页内的紧凑 dock，不再叠加分段胶囊；播客随听封面页自有五键底栏
                        visible = !musicChromeHidden && liquidGlassEffectsEnabled && (!isPodcastPlayerUi || pagerState.currentPage != 0),
                        enter = androidx.compose.animation.fadeIn(tween(300)) +
                            androidx.compose.animation.slideInVertically(tween(300)) { it / 2 },
                        exit = androidx.compose.animation.fadeOut(tween(300)) +
                            androidx.compose.animation.slideOutVertically(tween(300)) { it / 2 },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(vertical = 8.dp)
                            .wrapContentWidth(Alignment.CenterHorizontally),
                    ) {
                        BottomBarLiquidSegmentedControl(
                            // Glass indicator fills the measured slot; native geometry keeps its defaults.
                            liquidGlassAdaptIndicatorToLabel = !com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
                            items = resolveMusicPlayerPageTabs(),
                            centerGlassContent = true,
                            selectedIndex = pagerState.tabSelectedPage,
                            onSelected = { page ->
                                pagerScope.launch {
                                    animatePagerSelection(pagerState, page)
                                }
                            },
                            itemWidth = if (com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled) null else 84.dp,
                            height = 48.dp,
                            indicatorHeight = 36.dp,
                            containerVerticalPadding = 6.dp,
                            selectedTextColorOverride = AppContentColors.primaryText(),
                            unselectedTextColorOverride = AppContentColors.primaryText().copy(alpha = 0.72f),
                            liquidGlassEffectsEnabled = liquidGlassEffectsEnabled,
                            preferInlineContentStyle = false,
                            miuixBackdrop = musicBackdrop,
                            dragSelectionEnabled = true,
                            tapPressRefractionEnabled = true,
                            isScrollInProgressProvider = { pagerState.isScrollInProgress },
                            indicatorPositionProvider = {
                                pagerState.tabIndicatorPosition.coerceIn(0f, 1f)
                            },
                            externalPagerMotionEffectsEnabled = true,
                        )
                    }
                }
                }
            }

            MusicPlayerLayout.TABLETOP -> if (isPodcastPlayerUi) {
                PodcastTabletopPlayerLayout(
                    state = displayState,
                    artworkBitmap = artworkBitmap,
                    glassEnabled = glassEnabled,
                    miuixBackdrop = musicBackdrop,
                    liquidGlassTuning = liquidGlassTuning,
                    isDarkEnvironment = isDarkEnvironment,
                    reduceMotion = effectiveReduceMotion,
                    isLiked = isLiked,
                    isLikeStatusKnown = isLikeStatusKnown,
                    isFavorited = isFavorited,
                    isFollowing = isFollowing,
                    followStatusKnown = followStatusKnown,
                    sleepTimerValue = sleepTimerValue,
                    availableWidthDp = availableWidthDp,
                    hingeStartDp = if (adaptiveInfo.foldingFeature.hingeOrientation == AppHingeOrientation.Horizontal) {
                        hingeStartDp
                    } else null,
                    hingeEndDp = if (adaptiveInfo.foldingFeature.hingeOrientation == AppHingeOrientation.Horizontal) {
                        hingeEndDp
                    } else null,
                    onPlayPause = onPlayPause,
                    onSeek = { positionMs ->
                        progressSeekRevision += 1
                        onSeek(positionMs)
                    },
                    onPlayModeChange = onPlayModeChange,
                    onShuffleEnabledChange = onShuffleEnabledChange,
                    onLikeClick = onLikeClick,
                    onCommentsClick = onCommentsClick,
                    onFavoriteClick = onFavoriteClick,
                    onShareClick = onShareClick,
                    onSpeedClick = onSpeedClick,
                    onSpeedSelected = onSpeedSelected,
                    onSleepTimerClick = onSleepTimerClick,
                    onQueueClick = { showQueue = !showQueue },
                    onFollowClick = onFollowClick,
                    onAuthorClick = onAuthorClick,
                    lyricsContent = {
                        LyricsPage(
                            state = displayState,
                            glassEnabled = glassEnabled,
                            onPlayPause = onPlayPause,
                            onSeek = { positionMs ->
                                progressSeekRevision += 1
                                onSeek(positionMs)
                            },
                            onPrevious = onPrevious,
                            onNext = onNext,
                            onLyricsOffsetChange = onLyricsOffsetChange,
                            onLyricsRetry = onLyricsRetry,
                            onOpenLyricsSearch = { showLyricsSearch = true },
                            blurEffectsEnabled = lyricsBlurEffectsEnabled,
                            reduceMotion = effectiveReduceMotion,
                            glassTintColor = effectiveBaseColor,
                            isDarkEnvironment = isDarkEnvironment,
                            liquidGlassTuning = liquidGlassTuning,
                            miuixBackdrop = musicBackdrop,
                            progressSeekRevision = progressSeekRevision,
                            controlsVisible = false,
                            onControlsVisibleChange = {},
                            showBottomControls = false,
                            playerLayout = MusicPlayerLayout.TABLETOP,
                            lyricsUiStyle = lyricsUiStyle,
                            showTranslations = lyricsShowTranslations,
                            onToggleTranslations = { toggleLyricsTranslations() },
                            modifier = Modifier.fillMaxSize(),
                        )
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
            TabletopPlayerLayout(
                coverStyle = coverStyle,
                state = displayState,
                queue = effectiveQueue,
                currentIndex = effectiveCurrentIndex,
                artworkBitmap = artworkBitmap,
                glassEnabled = glassEnabled,
                reduceMotion = effectiveReduceMotion,
                lyricsBlurEffectsEnabled = lyricsBlurEffectsEnabled,
                backgroundColor = effectiveBaseColor,
                musicBackdrop = musicBackdrop,
                liquidGlassTuning = liquidGlassTuning,
                progressSeekRevision = progressSeekRevision,
                isLiked = isLiked,
                isLikeStatusKnown = isLikeStatusKnown,
                onPlayPause = onPlayPause,
                onSeek = { positionMs ->
                    progressSeekRevision += 1
                    onSeek(positionMs)
                },
                onPrevious = onPrevious,
                onNext = onNext,
                onQueueItemSelected = onQueueItemSelected,
                onLikeClick = onLikeClick,
                onToggleCoverStyle = cycleCoverStyle,
                onLyricsOffsetChange = onLyricsOffsetChange,
                onLyricsRetry = onLyricsRetry,
                onOpenLyricsSearch = { showLyricsSearch = true },
                lyricsUiStyle = lyricsUiStyle,
                showTranslations = lyricsShowTranslations,
                onToggleTranslations = { toggleLyricsTranslations() },
                availableWidthDp = availableWidthDp,
                hingeStartDp = if (adaptiveInfo.foldingFeature.hingeOrientation == AppHingeOrientation.Horizontal) {
                    hingeStartDp
                } else null,
                hingeEndDp = if (adaptiveInfo.foldingFeature.hingeOrientation == AppHingeOrientation.Horizontal) {
                    hingeEndDp
                } else null,
                isDarkEnvironment = isDarkEnvironment,
                hideArtwork = isLyricsOnlyPlayerUi,
                modifier = Modifier.fillMaxSize()
            )
            }

            MusicPlayerLayout.EXPANDED_SPLIT -> {
                    val splitMetrics = resolveMusicExpandedSplitMetrics(
                        availableWidthDp = availableWidthDp,
                        posture = adaptiveInfo.posture,
                        hingeOrientation = adaptiveInfo.foldingFeature.hingeOrientation,
                        hingeStartDp = hingeStartDp,
                        hingeEndDp = hingeEndDp,
                        hasObstructingHinge = adaptiveInfo.foldingFeature.hasObstructingHinge,
                    )
                    val primaryPaneWeight by animateFloatAsState(
                        targetValue = splitMetrics.primaryPaneWeight,
                        animationSpec = if (effectiveReduceMotion) snap() else softLandingSpring(),
                        label = "music_split_primary_weight",
                    )
                    val secondaryPaneWeight by animateFloatAsState(
                        targetValue = splitMetrics.secondaryPaneWeight,
                        animationSpec = if (effectiveReduceMotion) snap() else softLandingSpring(),
                        label = "music_split_secondary_weight",
                    )
                    val horizontalPadding by animateDpAsState(
                        targetValue = splitMetrics.horizontalPaddingDp.dp,
                        animationSpec = if (effectiveReduceMotion) snap() else softLandingSpring(),
                        label = "music_split_horizontal_padding",
                    )
                    val gutter by animateDpAsState(
                        targetValue = splitMetrics.gutterDp.dp,
                        animationSpec = if (effectiveReduceMotion) snap() else softLandingSpring(),
                        label = "music_split_gutter",
                    )
                    val maximumContentWidth by animateDpAsState(
                        targetValue = splitMetrics.maxContentWidthDp.dp,
                        animationSpec = if (effectiveReduceMotion) snap() else softLandingSpring(),
                        label = "music_split_max_width",
                    )
                    LookaheadScope {
                    val paneBoundsModifier: Modifier = if (effectiveReduceMotion) {
                        Modifier
                    } else {
                        Modifier.animateBounds(
                            lookaheadScope = this@LookaheadScope,
                            boundsTransform = { _, _ -> softLandingSpring() },
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding(),
                        contentAlignment = Alignment.Center
                    ) {
                        val safeHorizontalPadding = horizontalPadding.coerceAtLeast(0.dp)
                        val safeGutter = gutter.coerceAtLeast(0.dp)
                        val safeMaxContentWidth = maximumContentWidth.coerceAtLeast(1.dp)
                        val safePrimaryWeight = primaryPaneWeight.coerceAtLeast(0.1f)
                        val safeSecondaryWeight = secondaryPaneWeight.coerceAtLeast(0.1f)
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = safeMaxContentWidth)
                                .padding(
                                    top = 12.dp,
                                    start = safeHorizontalPadding,
                                    end = safeHorizontalPadding,
                                    bottom = 12.dp,
                                ),
                            horizontalArrangement = Arrangement.spacedBy(safeGutter)
                        ) {
                            val leftPaneModifier = Modifier
                                .weight(safePrimaryWeight)
                                .then(paneBoundsModifier)
                                .foldableHingePaneParallax(
                                    side = FoldableHingePaneSide.Start,
                                    enabled = !effectiveReduceMotion,
                                    hingeOrientation = com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current.foldingFeature.hingeOrientation,
                                )
                            if (isPodcastPlayerUi) {
                                PodcastListenVerticalFeed(
                                    queue = effectiveQueue,
                                    currentIndex = effectiveCurrentIndex,
                                    state = displayState,
                                    artworkBitmap = artworkBitmap,
                                    chromeSpec = chromeSpec,
                                    glassEnabled = glassEnabled,
                                    miuixBackdrop = musicBackdrop,
                                    liquidGlassTuning = liquidGlassTuning,
                                    glassTintColor = effectiveBaseColor,
                                    isDarkEnvironment = isDarkEnvironment,
                                    reduceMotion = effectiveReduceMotion,
                                    isLiked = isLiked,
                                    isLikeStatusKnown = isLikeStatusKnown,
                                    isFavorited = isFavorited,
                                    isFollowing = isFollowing,
                                    followStatusKnown = followStatusKnown,
                                    sleepTimerValue = sleepTimerValue,
                                    onPlayPause = onPlayPause,
                                    onSeek = { positionMs ->
                                        progressSeekRevision += 1
                                        onSeek(positionMs)
                                    },
                                    onQueueItemSelected = onQueueItemSelected,
                                    onPlayModeChange = onPlayModeChange,
                                    onShuffleEnabledChange = onShuffleEnabledChange,
                                    onLikeClick = onLikeClick,
                                    onCommentsClick = onCommentsClick,
                                    onFavoriteClick = onFavoriteClick,
                                    onShareClick = onShareClick,
                                    onSpeedClick = onSpeedClick,
                                    onSpeedSelected = onSpeedSelected,
                                    onSleepTimerClick = onSleepTimerClick,
                                    onQueueClick = {
                                        expandedRightPaneTab = if (expandedRightPaneTab == ExpandedRightPaneTab.QUEUE) {
                                            ExpandedRightPaneTab.LYRICS
                                        } else {
                                            ExpandedRightPaneTab.QUEUE
                                        }
                                    },
                                    onFollowClick = onFollowClick,
                                    onAuthorClick = onAuthorClick,
                                    showSubtitleOverlay = resolvePodcastCardSubtitleOverlayVisible(
                                        overlayEnabledByUser = podcastCardSubtitleOverlayEnabled,
                                        hasAdjacentLyricsPane = expandedRightPaneTab == ExpandedRightPaneTab.LYRICS,
                                    ),
                                    isExpandedLayout = true,
                                    modifier = leftPaneModifier,
                                )
                            } else {
                            PlayerPage(
                                liquidGlassTuning = liquidGlassTuning,
                                state = displayState,
                                artworkBitmap = artworkBitmap,
                                artworkSizeDp = resolveMusicArtworkSizeDp(
                                    availableWidthDp,
                                    availableHeightDp,
                                    targetLayout
                                ),
                                chromeSpec = chromeSpec,
                                glassEnabled = glassEnabled,
                                reduceMotion = effectiveReduceMotion,
                                onPlayPause = onPlayPause,
                                onSeek = { positionMs ->
                                    progressSeekRevision += 1
                                    onSeek(positionMs)
                                },
                                onPrevious = onPrevious,
                                onNext = onNext,
                                onPlayModeChange = onPlayModeChange,
                                onShuffleEnabledChange = onShuffleEnabledChange,
                                isLiked = isLiked,
                                isLikeStatusKnown = isLikeStatusKnown,
                                onLikeClick = onLikeClick,
                                onCommentsClick = onCommentsClick,
                                onQueueClick = {
                                    expandedRightPaneTab = if (expandedRightPaneTab == ExpandedRightPaneTab.QUEUE) {
                                        ExpandedRightPaneTab.LYRICS
                                    } else {
                                        ExpandedRightPaneTab.QUEUE
                                    }
                                },
                                miuixBackdrop = musicBackdrop,
                                glassTintColor = effectiveBaseColor,
                                isDarkEnvironment = isDarkEnvironment,
                                coverStyle = coverStyle,
                                onToggleCoverStyle = {
                                    cycleCoverStyle()
                                },
                                showLyricsPreview = false,
                                onOpenLyrics = null,
                                isExpandedLayout = true,
                                hideArtwork = isLyricsOnlyPlayerUi,
                                isQueueActive = expandedRightPaneTab == ExpandedRightPaneTab.QUEUE,
                                audioQualityLabel = audioQualityValue,
                                onAudioQualityClick = if (audioQualityOptions.isNotEmpty()) {
                                    { showAudioQuality = true }
                                } else null,
                                audioOutputBadge = musicAudioOutputChipLabel,
                                isHeadphoneAudioOutput = audioOutputDevice.isHeadphoneLike,
                                onAudioOutputBadgeClick = { showAudioBluetoothDialog = true },
                                onSpeedClick = onSpeedClick,
                                modifier = leftPaneModifier
                            )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(safeSecondaryWeight)
                                    .fillMaxHeight()
                                    .then(paneBoundsModifier)
                                    .foldableHingePaneParallax(
                                        side = FoldableHingePaneSide.End,
                                        enabled = !effectiveReduceMotion,
                                        hingeOrientation = com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current.foldingFeature.hingeOrientation,
                                    )
                            ) {
                                Crossfade(
                                    targetState = expandedRightPaneTab,
                                    label = "expanded_right_pane"
                                ) { tab ->
                                    when (tab) {
                                        ExpandedRightPaneTab.LYRICS -> {
                                            LyricsPage(
                                                state = displayState,
                                                glassEnabled = glassEnabled,
                                                onPlayPause = onPlayPause,
                                                onSeek = onSeek,
                                                onPrevious = onPrevious,
                                                onNext = onNext,
                                                onLyricsOffsetChange = onLyricsOffsetChange,
                                                onLyricsRetry = onLyricsRetry,
                                                onOpenLyricsSearch = { showLyricsSearch = true },
                                                blurEffectsEnabled = lyricsBlurEffectsEnabled,
                                                reduceMotion = effectiveReduceMotion,
                                                glassTintColor = effectiveBaseColor,
                                                isDarkEnvironment = isDarkEnvironment,
                                                liquidGlassTuning = liquidGlassTuning,
                                                miuixBackdrop = musicBackdrop,
                                                progressSeekRevision = progressSeekRevision,
                                                controlsVisible = lyricsControlsVisible,
                                                onControlsVisibleChange = { lyricsControlsVisible = it },
                                                showBottomControls = false,
                                                playerLayout = targetLayout,
                                                lyricsUiStyle = lyricsUiStyle,
                                                showTranslations = lyricsShowTranslations,
                                                onToggleTranslations = { toggleLyricsTranslations() },
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        ExpandedRightPaneTab.QUEUE -> {
                                            ExpandedQueuePane(
                                                queue = effectiveQueue,
                                                currentIndex = effectiveCurrentIndex,
                                                onItemClick = onQueueItemSelected,
                                                onClose = { expandedRightPaneTab = ExpandedRightPaneTab.LYRICS },
                                                glassEnabled = glassEnabled,
                                                reduceMotion = effectiveReduceMotion,
                                                miuixBackdrop = musicBackdrop,
                                                glassTintColor = effectiveBaseColor,
                                                isDarkEnvironment = isDarkEnvironment,
                                                liquidGlassTuning = liquidGlassTuning,
                                                isPlaying = state.isPlaying,
                                                onPlayPause = onPlayPause,
                                                onPrevious = onPrevious,
                                                onNext = onNext,
                                                isLiked = isLiked,
                                                isLikeStatusKnown = isLikeStatusKnown,
                                                onLikeClick = onLikeClick,
                                                modifier = Modifier.fillMaxSize()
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
        }
        }

        // 沉浸式悬浮待播唱片架 / 待播列表 (非弹窗式，浮于底部)
        AnimatedVisibility(
            visibleState = queueVisibility,
            enter = if (effectiveReduceMotion) {
                fadeIn(animationSpec = AppMotionTokens.standardSpec())
            } else {
                slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = AppMotionTokens.emphasizedSpec()
                ) + fadeIn(animationSpec = AppMotionTokens.emphasizedSpec())
            },
            exit = if (glassEnabled && effectiveReduceMotion) {
                androidx.compose.animation.ExitTransition.None
            } else if (glassEnabled) {
                slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = AppMotionTokens.standardSpec()
                )
            } else if (effectiveReduceMotion) {
                fadeOut(animationSpec = AppMotionTokens.standardSpec())
            } else {
                slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = AppMotionTokens.standardSpec()
                ) + fadeOut(animationSpec = AppMotionTokens.standardSpec())
            },
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // 点击上半部分透明区域收起待播架，完全无暗色遮罩 scrim
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .appActionClickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            showQueue = false
                        }
                )

                // 悬浮于底部的沉浸式唱片架面板
                ImmersiveBottomQueueShelf(
                    queue = effectiveQueue,
                    currentIndex = effectiveCurrentIndex,
                    isPlaying = state.isPlaying,
                    isLiked = isLiked,
                    isLikeStatusKnown = isLikeStatusKnown,
                    onPlayPause = onPlayPause,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onLikeClick = onLikeClick,
                    onQueueItemSelected = { index ->
                        showQueue = false
                        onQueueItemSelected(index)
                    },
                    onQueueMove = onQueueMove,
                    onQueueRemove = onQueueRemove,
                    onQueueBlacklist = onQueueBlacklist,
                    onQueuePlayNext = onQueuePlayNext,
                    onQueueClear = onQueueClear,
                    onImportClick = { showImportDialog = true },
                    onAddLocalClick = onAddLocalTracksToQueue?.let { { showLocalQueuePicker = true } },
                    onClose = { showQueue = false },
                    isQueueCoverFlow = isQueueCoverFlow,
                    onToggleQueueCoverFlow = { isQueueCoverFlow = !isQueueCoverFlow },
                    glassEnabled = glassEnabled,
                    reduceMotion = effectiveReduceMotion,
                    miuixBackdrop = if (glassEnabled) queueBackdropSource.backdrop else musicBackdrop,
                    glassTintColor = effectiveBaseColor,
                    liquidGlassTuning = liquidGlassTuning,
                    isDarkEnvironment = isDarkEnvironment,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .widthIn(max = LARGE_SCREEN_MAX_CONTENT_WIDTH_DP.dp)
                        .fillMaxWidth()
                )
            }
        }

        if (!isInPipMode) {
            MusicTopBar(
                glassEnabled = glassEnabled,
                miuixBackdrop = musicBackdrop,
                liquidGlassTuning = liquidGlassTuning,
                glassTintColor = effectiveBaseColor,
                isDarkEnvironment = isDarkEnvironment,
                onBack = onBack,
                onMore = {
                    showMusicChrome()
                    showActions = true
                },
                actionsPopup = {
                    if (showActions || showMoreMenuEditor) {
                        val menuConfiguration = if (customizeMoreMenu) {
                            rememberPlayerMenuConfiguration(PlayerMenuStore.LISTEN_VIDEO)
                        } else null
                        val localizedEntryTitles = MusicMoreMenuEntry.entries.associateWith { it.localizedTitle() }
                        val actionsByEntry = buildMap<MusicMoreMenuEntry, PlayerMenuAction> {
                            fun add(
                                entry: MusicMoreMenuEntry,
                                title: String = localizedEntryTitles.getValue(entry),
                                currentValue: String? = null,
                                action: () -> Unit,
                            ) {
                                if (isMusicMoreMenuEntrySupportedForStyle(entry, playerUiStyle)) {
                                    put(entry, PlayerMenuAction(title, action, currentValue))
                                }
                            }

                            add(MusicMoreMenuEntry.COVER_STYLE, currentValue = resolveCoverStyleLabel(coverStyle)) {
                                cycleCoverStyle()
                            }
                            add(MusicMoreMenuEntry.PLAYER_UI_STYLE, currentValue = playerUiStyle.localizedLabel()) {
                                val nextStyle = playerUiStyle.next()
                                settingsScope.launch {
                                    SettingsManager.setMusicPlayerUiStyle(context, nextStyle)
                                }
                            }
                            add(
                                MusicMoreMenuEntry.PODCAST_VIDEO_PREVIEW,
                                currentValue = stringResource(
                                    if (podcastVideoPreviewEnabled) R.string.w9u_podcast_card_preview_short
                                    else R.string.w9u_podcast_card_cover_short
                                ),
                            ) {
                                val nextEnabled = !podcastVideoPreviewEnabled
                                settingsScope.launch {
                                    com.android.purebilibili.core.store.AudioLyricsSettingsStore
                                        .setPodcastVideoPreviewEnabled(context, nextEnabled)
                                }
                            }
                            add(
                                MusicMoreMenuEntry.PODCAST_CARD_SUBTITLE_OVERLAY,
                                currentValue = podcastCardSubtitleOverlayEnabled.playerMenuToggleValue(context),
                            ) {
                                togglePodcastCardSubtitleOverlay()
                            }
                            add(MusicMoreMenuEntry.COVER_MOTION, currentValue = storedAudioSpectrumEnabled?.playerMenuToggleValue(context)) {
                                val nextEnabled = !audioSpectrumEnabled
                                settingsScope.launch {
                                    SettingsManager.setAudioSpectrumEnabled(context, nextEnabled)
                                }
                                AppStatusPillBus.showOrToast(
                                    context,
                                    context.getString(if (nextEnabled) R.string.pm_aud_spectrum_on else R.string.pm_aud_spectrum_off)
                                )
                            }
                            add(MusicMoreMenuEntry.LYRICS_STYLE, currentValue = storedLyricsUiStyle?.label) {
                                val nextStyle = lyricsUiStyle.next()
                                settingsScope.launch {
                                    SettingsManager.setMusicLyricsUiStyle(context, nextStyle)
                                }
                            }
                            add(MusicMoreMenuEntry.THEME_COLOR, currentValue = themeColorMode.label) {
                                showThemeColorPicker = true
                            }
                            add(MusicMoreMenuEntry.TITLE_COLLAPSE, currentValue = stringResource(if (musicTitleCollapsed) R.string.pm_aud_collapsed else R.string.pm_aud_expanded)) {
                                musicTitleCollapsed = !musicTitleCollapsed
                            }
                            if (
                                !adaptiveInfo.foldingFeature.hasObstructingHinge &&
                                adaptiveInfo.windowSizeClass.widthDp.value >= MUSIC_PLAYER_EXPANDED_WIDTH_DP
                            ) {
                                MusicMoreMenuEntry.entries.forEach { entry ->
                                    entry.layoutPreference?.let { preference ->
                                        val currentValue = stringResource(R.string.pm_aud_selected_marker).takeIf { layoutPreferenceName == preference.name }
                                        add(entry, currentValue = currentValue) {
                                            layoutPreferenceName = preference.name
                                        }
                                    }
                                }
                            }
                            if (onAudioQualitySelected != null) {
                                add(MusicMoreMenuEntry.AUDIO_QUALITY, currentValue = audioQualityValue ?: stringResource(R.string.pm_aud_unknown)) { showAudioQuality = true }
                            }
                            add(MusicMoreMenuEntry.QUEUE) { showQueue = true }
                            add(MusicMoreMenuEntry.IMPORT_PLAYLIST) { showImportDialog = true }
                            onVideoModeClick?.let { add(MusicMoreMenuEntry.VIDEO_MODE, action = it) }; onMinimize?.let { add(MusicMoreMenuEntry.MINI_PLAYER, action = it) }
                            onNearbyHandoffClick?.let { add(MusicMoreMenuEntry.NEARBY_HANDOFF, action = it) }
                            onCollectionClick?.let { add(MusicMoreMenuEntry.COLLECTION, action = it) }
                            onSpeedClick?.let { add(MusicMoreMenuEntry.SPEED, currentValue = speedValue, action = it) }
                            add(
                                MusicMoreMenuEntry.AB_LOOP,
                                currentValue = com.android.purebilibili.feature.video.playback.policy
                                    .formatAbLoopSummary(abLoopController.state)
                                    .takeIf { abLoopController.state.hasAnyPoint },
                            ) { showAbLoopSheet = true }
                            if (onPlayFromHistory != null) add(MusicMoreMenuEntry.HISTORY) { showPlayHistory = true }
                            onSleepTimerClick?.let { add(MusicMoreMenuEntry.SLEEP_TIMER, currentValue = sleepTimerValue, action = it) }
                            onFavoriteClick?.let {
                                add(MusicMoreMenuEntry.FAVORITE, currentValue = stringResource(R.string.pm_aud_favorited).takeIf { isFavorited }, action = it)
                            }
                            onBlacklistCurrentClick?.let { add(MusicMoreMenuEntry.BLACKLIST_CURRENT, action = it) }
                            onDownloadClick?.let { add(MusicMoreMenuEntry.DOWNLOAD, action = it) }
                            onShareClick?.let { add(MusicMoreMenuEntry.SHARE, action = it) }
                            onPipClick?.let { add(MusicMoreMenuEntry.PIP, action = it) }
                            onToggleOrientation?.let { add(MusicMoreMenuEntry.ORIENTATION, title = orientationActionLabel ?: stringResource(R.string.pm_aud_orientation_landscape), action = it) }
                            add(MusicMoreMenuEntry.LYRICS_SEARCH) { showLyricsSearch = true }
                            if (state.lyrics != null || subtitleLanguageOptions.isNotEmpty() ||
                                onVideoSubtitlesEnabledChange != null
                            ) {
                                val subtitleValue = if (onVideoSubtitlesEnabledChange != null) stringResource(R.string.pm_aud_video_subtitles_prefix, videoSubtitlesEnabled.playerMenuToggleValue(context)) else null
                                add(MusicMoreMenuEntry.SUBTITLE_SETTINGS, currentValue = subtitleValue) { showLyricsOffsetSettings = true }
                            }
                        }
                        if (showMoreMenuEditor && customizeMoreMenu) {
                            val popupConfig = com.android.purebilibili.core.ui.LocalAppThemeConfig.current
                            CompositionLocalProvider(
                                com.android.purebilibili.core.ui.LocalAppThemeConfig provides
                                    popupConfig.copy(popupGlassEnabled = glassEnabled && popupConfig.popupGlassEnabled)
                            ) {
                                PlayerMenuEditorPanel(
                                    store = PlayerMenuStore.LISTEN_VIDEO,
                                    configuration = menuConfiguration,
                                    defaultEntries = MusicMoreMenuEntry.entries,
                                    availableEntries = actionsByEntry.keys,
                                    onReturnToMenu = {
                                        showMoreMenuEditor = false
                                        showActions = true
                                    },
                                    onDismiss = { showMoreMenuEditor = false },
                                )
                            }
                        } else if (showActions) {
                            // 菜单使用主题文字色，与动态封面背景解耦。
                            val sheetContentColor = AppContentColors.primaryText()
                            val entries = if (menuConfiguration != null) {
                                menuConfiguration.visibleEntries(MusicMoreMenuEntry.entries, actionsByEntry.keys)
                            } else {
                                // 未开启菜单自定义的入口继续展示全部可用操作。
                                MusicMoreMenuEntry.entries.filter { it in actionsByEntry.keys }
                            }
                            val menuSections = resolveMusicMoreMenuSections(
                                entries = entries,
                                hasCustomOrder = menuConfiguration?.order?.isNotEmpty() == true,
                            )
                            val actionsContent: @Composable () -> Unit = {
                                val inGlassMenu = com.android.purebilibili.core.ui.components.LocalAppGlassMenuScope.current != null
                                if (!inGlassMenu) {
                                    AppText(
                                        text = stringResource(R.string.pm_aud_player_actions),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = sheetContentColor,
                                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                                    )
                                }
                                if (customizeMoreMenu) {
                                    MusicActionSheetItem(
                                        PLAYER_MENU_EDITOR_TITLE,
                                        contentColor = sheetContentColor,
                                    ) {
                                        showActions = false
                                        showMoreMenuEditor = true
                                    }
                                }
                                menuSections.forEachIndexed { sectionIndex, section ->
                                    section.group?.let { group ->
                                        MusicActionSheetSectionHeader(
                                            title = group.localizedTitle(),
                                            showTopDivider = sectionIndex > 0 || customizeMoreMenu,
                                        )
                                    }
                                    section.entries.forEach { entry ->
                                        val action = actionsByEntry.getValue(entry)
                                        key(entry.id) {
                                            MusicActionSheetItem(action.title, contentColor = sheetContentColor, currentValue = action.currentValue) {
                                                showActions = false
                                                action.run()
                                            }
                                        }
                                    }
                                }
                            }
                            val glassActions = glassEnabled && com.android.purebilibili.core.ui.components.AppGlassMenu(
                                expanded = showActions,
                                onDismissRequest = { showActions = false },
                                title = stringResource(R.string.pm_aud_player_actions),
                                maxHeight = 440.dp,
                            ) { Column { actionsContent() } }
                            if (!glassActions) {
                                com.android.purebilibili.core.ui.components.AppDropdownMenu(
                                    expanded = showActions,
                                    onDismissRequest = { showActions = false },
                                    enableGlass = false,
                                    miuixAlignment = PopupPositionProvider.Align.End,
                                    miuixEnableWindowDim = false,
                                    miuixMaxHeight = 440.dp,
                                    modifier = Modifier.widthIn(max = 288.dp).heightIn(max = 440.dp),
                                ) { actionsContent() }
                            }
                        }
                    }
                },
                onToggleLayout = if (
                    !adaptiveInfo.foldingFeature.hasObstructingHinge &&
                    availableWidthDp >= MUSIC_PLAYER_EXPANDED_WIDTH_DP &&
                    availableHeightDp >= 480
                ) {
                    {
                        layoutPreferenceName = nextMusicPlayerLayoutPreference(layoutPreference).name
                    }
                } else null,
                layoutActionLabel = resolveMusicPlayerLayoutPreferenceLabel(
                    nextMusicPlayerLayoutPreference(layoutPreference)
                ),
                // 歌词页 / 手机横屏顶栏：操作按钮与返回、更多在同一行排布，避免被右上角更多按钮遮挡
                leadingActions = when {
                    isLyricsOnlyPlayerUi -> null
                    layout == MusicPlayerLayout.COMPACT_PAGER -> {
                        {
                            AnimatedVisibility(
                                visible = pagerState.currentPage == 1 && !musicChromeHidden,
                                enter = fadeIn(tween(200)),
                                exit = fadeOut(tween(200)),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    GlassTextButton(
                                        label = stringResource(R.string.pm_aud_translate_short),
                                        isSelected = lyricsShowTranslations,
                                        glassEnabled = glassEnabled,
                                        miuixBackdrop = musicBackdrop,
                                        glassTintColor = effectiveBaseColor,
                                        isDarkEnvironment = isDarkEnvironment,
                                        liquidGlassTuning = liquidGlassTuning,
                                        onClick = {
                                            showMusicChrome()
                                            if (subtitleLanguageOptions.isNotEmpty()) showLyricsOffsetSettings = true
                                            else toggleLyricsTranslations()
                                        }
                                    )
                                    GlassIconButton(
                                        icon = MusicPlayerIcons.Search,
                                        description = stringResource(R.string.pm_aud_search_lyrics),
                                        glassEnabled = glassEnabled,
                                        miuixBackdrop = musicBackdrop,
                                        liquidGlassTuning = liquidGlassTuning,
                                        glassTintColor = effectiveBaseColor,
                                        isDarkEnvironment = isDarkEnvironment,
                                        onClick = {
                                            showMusicChrome()
                                            showLyricsSearch = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                    layout == MusicPlayerLayout.COMPACT_LANDSCAPE -> {
                        {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (compactLandscapeLyrics) {
                                    GlassTextButton(
                                        label = stringResource(R.string.pm_aud_translate_short),
                                        isSelected = lyricsShowTranslations,
                                        glassEnabled = glassEnabled,
                                        miuixBackdrop = musicBackdrop,
                                        glassTintColor = effectiveBaseColor,
                                        isDarkEnvironment = isDarkEnvironment,
                                        liquidGlassTuning = liquidGlassTuning,
                                        onClick = {
                                            showMusicChrome()
                                            if (subtitleLanguageOptions.isNotEmpty()) showLyricsOffsetSettings = true
                                            else toggleLyricsTranslations()
                                        }
                                    )
                                    GlassIconButton(
                                        icon = MusicPlayerIcons.Search,
                                        description = stringResource(R.string.pm_aud_search_lyrics),
                                        glassEnabled = glassEnabled,
                                        miuixBackdrop = musicBackdrop,
                                        liquidGlassTuning = liquidGlassTuning,
                                        glassTintColor = effectiveBaseColor,
                                        isDarkEnvironment = isDarkEnvironment,
                                        onClick = {
                                            showMusicChrome()
                                            showLyricsSearch = true
                                        }
                                    )
                                }
                                GlassTextButton(
                                    label = stringResource(
                                        if (compactLandscapeLyrics) R.string.pm_aud_back_to_player else R.string.pm_aud_lyrics
                                    ),
                                    isSelected = false,
                                    glassEnabled = glassEnabled,
                                    miuixBackdrop = musicBackdrop,
                                    glassTintColor = effectiveBaseColor,
                                    isDarkEnvironment = isDarkEnvironment,
                                    liquidGlassTuning = liquidGlassTuning,
                                    onClick = {
                                        showMusicChrome()
                                        compactLandscapeLyrics = !compactLandscapeLyrics
                                    }
                                )
                            }
                        }
                    }
                    else -> null
                },
                // 主播放页顶栏居中提供双向「听视频 ▾」界面切换胶囊，歌词页保持留白避免拥挤
                centerContent = if (
                    (isLyricsOnlyPlayerUi || layout != MusicPlayerLayout.COMPACT_PAGER || pagerState.currentPage == 0) &&
                    (isPodcastPlayerUi || !musicChromeHidden)
                ) {
                    {
                        PodcastModeSwitcherTitle(
                            currentStyle = playerUiStyle,
                            onSelectStyle = { style ->
                                settingsScope.launch {
                                    SettingsManager.setMusicPlayerUiStyle(context, style)
                                }
                            },
                            expanded = showStyleSwitcherMenu,
                            onExpandedChange = { open ->
                                if (open) showMusicChrome()
                                showStyleSwitcherMenu = open
                            },
                            podcastVideoPreviewEnabled = podcastVideoPreviewEnabled,
                            onPodcastVideoPreviewChange = { enabled ->
                                settingsScope.launch {
                                    com.android.purebilibili.core.store.AudioLyricsSettingsStore
                                        .setPodcastVideoPreviewEnabled(context, enabled)
                                }
                            },
                            glassEnabled = glassEnabled,
                            miuixBackdrop = musicBackdrop,
                            modifier = Modifier.graphicsLayer {
                                alpha = if (isPodcastPlayerUi) 1f else musicChromeAlphaState.value
                            },
                        )
                    }
                } else null,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }


    if (showThemeColorPicker) {
        AppModalBottomSheet(onDismissRequest = { showThemeColorPicker = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AppText(
                    text = stringResource(R.string.pm_aud_theme_color_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                AppText(
                    text = stringResource(R.string.pm_aud_theme_color_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
                com.android.purebilibili.core.store.MusicThemeColorMode.entries.forEach { mode ->
                    val selected = mode == themeColorMode
                    val swatchColor = when (mode) {
                        com.android.purebilibili.core.store.MusicThemeColorMode.FOLLOW_COVER -> paletteAccent
                        com.android.purebilibili.core.store.MusicThemeColorMode.FOLLOW_APP_THEME -> appThemePrimary
                        com.android.purebilibili.core.store.MusicThemeColorMode.CUSTOM -> customSeedColor
                        else -> Color(mode.seedArgb ?: 0xFF2F7DFF)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                                else Color.Transparent
                            )
                            .clickable {
                                settingsScope.launch {
                                    com.android.purebilibili.core.store.AudioLyricsSettingsStore
                                        .setThemeColorMode(context, mode)
                                }
                                if (mode != com.android.purebilibili.core.store.MusicThemeColorMode.CUSTOM) {
                                    showThemeColorPicker = false
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape,
                                )
                        )
                        AppText(
                            text = if (mode == com.android.purebilibili.core.store.MusicThemeColorMode.CUSTOM) {
                                "${mode.label}（$customThemeColorHex）"
                            } else {
                                mode.label
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        if (selected) {
                            AppText(
                                text = stringResource(R.string.pm_aud_selected),
                                style = MaterialTheme.typography.labelMedium,
                                color = AppContentColors.accent(),
                            )
                        }
                    }
                }
                if (themeColorMode == com.android.purebilibili.core.store.MusicThemeColorMode.CUSTOM) {
                    var hexInput by remember(customThemeColorHex) { mutableStateOf(customThemeColorHex) }
                    val parsedValid = com.android.purebilibili.core.store.AudioLyricsSettingsStore
                        .normalizeHexColor(hexInput) != null
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        com.android.purebilibili.core.ui.components.AppOutlinedTextField(
                            value = hexInput,
                            onValueChange = { hexInput = it.take(7) },
                            label = { AppText(stringResource(R.string.pm_aud_custom_hex_label)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        com.android.purebilibili.core.ui.components.AppButton(
                            onClick = {
                                settingsScope.launch {
                                    com.android.purebilibili.core.store.AudioLyricsSettingsStore
                                        .setCustomThemeColorHex(context, hexInput)
                                }
                                showThemeColorPicker = false
                            },
                            enabled = parsedValid,
                        ) {
                            AppText(stringResource(R.string.pm_aud_apply))
                        }
                    }
                }
            }
        }
    }

    if (showAudioBluetoothDialog) key(audioOutputDevice) {
        com.android.purebilibili.feature.video.ui.components.PlayerAudioBluetoothDialog(
            playerVolume = musicAudioAmplification,
            onPlayerVolumeChange = { value ->
                settingsScope.launch {
                    com.android.purebilibili.core.store.player.PiliPlayerMenuStore.setAmplification(
                        context,
                        com.android.purebilibili.feature.video.ui.overlay.normalizePlayerAmplification(value),
                    )
                }
            },
            audioEffectPreset = musicAudioEffectPreset,
            onAudioEffectPresetChange = { preset ->
                settingsScope.launch {
                    if (musicDeviceProfileKey == null) {
                        com.android.purebilibili.core.store.player.PiliPlayerMenuStore.setAudioEffectPreset(context, preset)
                    } else {
                        com.android.purebilibili.core.store.player.PiliPlayerMenuStore.setDeviceAudioEffectPreset(
                            context, musicDeviceProfileKey, preset,
                        )
                    }
                }
            },
            spatialAudioBadge = spatialAudioStatus.formatBadge(),
            audioOutputBadge = audioOutputDevice.formatBadge(),
            monoAudioEnabled = musicMonoAudioEnabled,
            onMonoAudioEnabledChange = { enabled ->
                settingsScope.launch {
                    com.android.purebilibili.core.store.player.PiliPlayerMenuStore.setMonoAudioEnabled(context, enabled)
                }
            },
            bluetoothSafeGainEnabled = musicBluetoothSafeGainEnabled,
            onBluetoothSafeGainEnabledChange = { enabled ->
                settingsScope.launch {
                    com.android.purebilibili.core.store.player.PiliPlayerMenuStore.setBluetoothSafeGainEnabled(context, enabled)
                }
            },
            bluetoothDisconnectRewindEnabled = musicBluetoothDisconnectRewindEnabled,
            onBluetoothDisconnectRewindEnabledChange = { enabled ->
                settingsScope.launch {
                    com.android.purebilibili.core.store.player.PiliPlayerMenuStore.setBluetoothDisconnectRewindEnabled(context, enabled)
                }
            },
            bluetoothHeadphoneHiResPolicyEnabled = musicBluetoothHeadphoneHiResEnabled,
            onBluetoothHeadphoneHiResPolicyEnabledChange = { enabled ->
                settingsScope.launch {
                    com.android.purebilibili.core.store.player.PiliPlayerMenuStore.setBluetoothHeadphoneHiResPolicyEnabled(context, enabled)
                }
            },
            bluetoothMediaButtonBehavior = musicBluetoothMediaButtonBehavior,
            onBluetoothMediaButtonBehaviorChange = { behavior ->
                settingsScope.launch {
                    com.android.purebilibili.core.store.player.PiliPlayerMenuStore.setBluetoothMediaButtonBehavior(context, behavior)
                }
            },
            audioSyncOffsetMs = musicAudioSyncOffsetMs,
            onAudioSyncOffsetMsChange = musicDeviceProfileKey?.let { deviceKey ->
                { offsetMs ->
                    val clamped = com.android.purebilibili.core.player.audio.clampBluetoothAvSyncOffsetMs(offsetMs)
                    settingsScope.launch {
                        com.android.purebilibili.core.store.player.PiliPlayerMenuStore.setDeviceAudioSyncOffsetMs(
                            context,
                            deviceKey,
                            clamped,
                        )
                    }
                }
            },
            onDismiss = { showAudioBluetoothDialog = false },
        )
    }

    if (showAudioQuality && onAudioQualitySelected != null) {
        AudioQualitySelectionMenu(
            options = audioQualityOptions,
            requestedAudioQuality = requestedAudioQuality,
            selectedAudioQuality = selectedAudioQuality,
            onAudioQualitySelected = { quality ->
                onAudioQualitySelected(quality)
                showAudioQuality = false
            },
            onDismiss = { showAudioQuality = false }
        )
    }

    if (showImportDialog) {
        ExternalPlaylistImportDialog(
            onDismiss = { showImportDialog = false },
            onSaved = { local ->
                // 导入成功后立即作为播放队列加载，第一首进入待播起点
                val items = local.items.map {
                    com.android.purebilibili.feature.video.player.PlaylistItem(
                        bvid = it.bvid,
                        title = it.title,
                        cover = it.cover,
                        owner = it.owner,
                        duration = it.durationSec
                    )
                }
                if (items.isNotEmpty() && onImportToQueue != null) {
                    onImportToQueue(items)
                }
            }
        )
    }
    if (showLocalQueuePicker && onAddLocalTracksToQueue != null) {
        com.android.purebilibili.feature.audio.local.LocalAudioPickerSheet(
            mode = com.android.purebilibili.feature.audio.local.LocalAudioPickerMode.QUEUE,
            onDismiss = { showLocalQueuePicker = false },
            onConfirm = { tracks ->
                onAddLocalTracksToQueue(tracks.map { it.toPlaylistItem() }, false)
            },
            onConfirmPlayNext = { tracks ->
                onAddLocalTracksToQueue(tracks.map { it.toPlaylistItem() }, true)
            },
        )
    }
    if (showPlayHistory) {
        PlayHistorySheet(
            onPlay = { entry ->
                showPlayHistory = false
                onPlayFromHistory?.invoke(entry.bvid, entry.cid)
            },
            onDismiss = { showPlayHistory = false }
        )
    }
    if (showLyricsSearch) {
        val searchFocusRequester = remember { FocusRequester() }
        val keyboardController = LocalSoftwareKeyboardController.current
        // 弹层入场动画结束后自动聚焦搜索框并拉起键盘，免去手动点一下输入框
        LaunchedEffect(Unit) {
            kotlinx.coroutines.delay(250)
            runCatching { searchFocusRequester.requestFocus() }
            keyboardController?.show()
        }
        AppModalBottomSheet(
            onDismissRequest = { showLyricsSearch = false },
            containerColor = AppSurfaceTokens.surface(),
            contentColor = AppContentColors.primaryText()
        ) {
            AppText(
                text = stringResource(R.string.pm_aud_match_lyrics_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = AppContentColors.primaryText(),
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppOutlinedTextField(
                    value = lyricSearchText,
                    onValueChange = { lyricSearchText = it },
                    label = { AppText(stringResource(R.string.pm_aud_song_name)) },
                    singleLine = true,
                    focusRequester = searchFocusRequester,
                    modifier = Modifier.weight(1f)
                )
                AppTextButton(onClick = { onLyricsSearch(lyricSearchText) }) {
                    AppText(stringResource(R.string.common_search))
                }
            }
            if (state.isLyricsSearching) {
                AppCircularProgressIndicator(
                    color = AppContentColors.accent(),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(24.dp)
                )
            } else if (state.lyricCandidates.isEmpty()) {
                AppText(
                    text = stringResource(R.string.pm_aud_match_lyrics_hint),
                    color = AppContentColors.secondaryText(),
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    itemsIndexed(
                        items = state.lyricCandidates,
                        key = { index, candidate -> "${candidate.sourceLabel}:${candidate.title}:${candidate.artist}:$index" },
                        contentType = { _, _ -> "lyric_candidate" },
                    ) { index, candidate ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .appActionClickable {
                                    onLyricsCandidateSelected(index)
                                    showLyricsSearch = false
                                }
                                .padding(horizontal = 24.dp, vertical = 12.dp)
                        ) {
                            AppText(
                                candidate.title,
                                color = AppContentColors.primaryText(),
                                fontWeight = FontWeight.SemiBold
                            )
                            AppText(
                                text = "${candidate.artist} · ${candidate.sourceLabel}",
                                color = AppContentColors.secondaryText()
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAbLoopSheet) {
        AppModalBottomSheet(
            onDismissRequest = { showAbLoopSheet = false },
            containerColor = AppSurfaceTokens.surface(),
            contentColor = AppContentColors.primaryText(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = com.android.purebilibili.core.ui.AppSpacingTokens.Large)
                    .navigationBarsPadding()
                    .padding(bottom = com.android.purebilibili.core.ui.AppSpacingTokens.Large),
                verticalArrangement = Arrangement.spacedBy(com.android.purebilibili.core.ui.AppSpacingTokens.Medium),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppText(
                        text = stringResource(R.string.pm_aud_ab_loop_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AppContentColors.primaryText(),
                    )
                    AppText(
                        text = com.android.purebilibili.feature.video.playback.policy
                            .formatAbLoopSummary(abLoopController.state),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (abLoopController.state.isActive) AppContentColors.accent() else AppContentColors.secondaryText(),
                    )
                }
                androidx.compose.foundation.layout.FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    com.android.purebilibili.core.ui.components.AppFilterChip(
                        selected = abLoopController.state.pointAMs != null,
                        onClick = abLoopController.setPointA,
                        label = { AppText(stringResource(R.string.pm_aud_set_a)) },
                    )
                    com.android.purebilibili.core.ui.components.AppFilterChip(
                        selected = abLoopController.state.pointBMs != null,
                        onClick = abLoopController.setPointB,
                        label = { AppText(stringResource(R.string.pm_aud_set_b)) },
                    )
                    if (abLoopController.state.hasAnyPoint) {
                        com.android.purebilibili.core.ui.components.AppFilterChip(
                            selected = false,
                            onClick = abLoopController.clear,
                            label = { AppText(stringResource(R.string.common_clear)) },
                        )
                    }
                }
            }
        }
    }

    if (showLyricsOffsetSettings) {
        AppModalBottomSheet(
            onDismissRequest = { showLyricsOffsetSettings = false },
            containerColor = AppSurfaceTokens.surface(),
            contentColor = AppContentColors.primaryText(),
        ) {
            LyricsOffsetSettingsContent(
                offsetMs = state.lyrics?.offsetMs ?: 0L,
                sourceLabel = state.lyrics?.let(BiliSubtitleLyricsPolicy::resolveSourceLabel).orEmpty(),
                onOffsetChange = onLyricsOffsetChange,
                subtitleLanguageOptions = subtitleLanguageOptions,
                videoSubtitlesEnabled = videoSubtitlesEnabled,
                onVideoSubtitlesEnabledChange = onVideoSubtitlesEnabledChange,
                selectedSubtitleTrackKey = selectedSubtitleTrackKey,
                onSubtitleTrackSelected = onSubtitleTrackSelected,
                secondarySubtitleLanguageOptions = secondarySubtitleLanguageOptions,
                selectedSecondarySubtitleTrackKey = selectedSecondarySubtitleTrackKey,
                onSecondarySubtitleTrackSelected = onSecondarySubtitleTrackSelected?.let { select ->
                    { trackKey ->
                        select(trackKey)
                        lyricsPreferenceScope.launch {
                            com.android.purebilibili.core.store.AudioLyricsSettingsStore.setShowTranslations(context, true, videoAudioMode)
                        }
                    }
                },
                secondarySubtitleError = secondarySubtitleError,
                showTranslations = lyricsShowTranslations,
                onToggleTranslations = { toggleLyricsTranslations() },
                podcastCardSubtitleOverlayEnabled = podcastCardSubtitleOverlayEnabled,
                onTogglePodcastCardSubtitleOverlay = if (isPodcastPlayerUi) togglePodcastCardSubtitleOverlay else null,
            )
        }
    }
    }
}

/**
 * 沉浸式悬浮待播唱片架 / 待播列表（非弹窗式，浮于底部）。
 *
 * 核心设计：
 * 1. 悬浮浮层：浮于播放器底层舞台之上，无全屏暗色遮罩 (scrim)，保持上半部封面与歌词通透沉浸。
 * 2. 质感材质：玻璃开启时复用玻璃面板材质，关闭时保留原生背景。
 * 3. 极简导览：待播清单 (数量) + [切换列表 / 3D 唱片架] 模式胶囊 + [v] 优雅下推收起按钮，支持顶部下推手势收起。
 * 4. 模式无缝切换：3D 实体 CD 唱片架 (Cover Flow) 与 高级毛玻璃清单双模态切换。
 */
@Composable
private fun ImmersiveBottomQueueShelf(
    queue: List<MusicQueueItemUi>,
    currentIndex: Int,
    isPlaying: Boolean,
    isLiked: Boolean,
    isLikeStatusKnown: Boolean = true,
    onPlayPause: () -> Unit,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
    onLikeClick: (() -> Unit)?,
    onQueueItemSelected: (Int) -> Unit,
    onQueueMove: ((Int, Int) -> Unit)?,
    onQueueRemove: ((Int) -> Unit)?,
    onQueueBlacklist: ((Int) -> Unit)? = null,
    onQueuePlayNext: ((Int) -> Unit)?,
    onQueueClear: (() -> Unit)?,
    onImportClick: (() -> Unit)? = null,
    onAddLocalClick: (() -> Unit)? = null,
    onClose: () -> Unit,
    isQueueCoverFlow: Boolean,
    onToggleQueueCoverFlow: () -> Unit,
    glassEnabled: Boolean,
    miuixBackdrop: MiuixBackdrop?,
    glassTintColor: Color,
    liquidGlassTuning: LiquidGlassTuning,
    reduceMotion: Boolean,
    isDarkEnvironment: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val panelShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp).withGlassCorners(glassEnabled)
    val initialQueueScrollIndex = resolveMusicQueueInitialScrollIndex(
        queueSize = queue.size,
        currentIndex = currentIndex,
    )
    val queueListState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialQueueScrollIndex,
    )
    var draggedKey by remember { mutableStateOf<String?>(null) }
    val dragCenter = remember { mutableFloatStateOf(0f) }
    val latestQueue by rememberUpdatedState(queue)
    val latestMove by rememberUpdatedState(onQueueMove)
    val dragStartHaptic = com.android.purebilibili.core.ui.rememberAppHapticFeedback(
        com.android.purebilibili.core.ui.AppHapticScene.LONG_PRESS,
    )
    val reorderHaptic = com.android.purebilibili.core.ui.rememberAppHapticFeedback(
        com.android.purebilibili.core.ui.AppHapticScene.ADJUSTMENT,
    )
    val touchTarget = LocalViewConfiguration.current.minimumTouchTargetSize
    var confirmClear by remember { mutableStateOf(false) }
    val panelColor = resolveMusicImmersivePanelColor(
        backgroundColor = glassTintColor,
        surfaceColor = MaterialTheme.colorScheme.surface,
    ).copy(alpha = 0.92f)
    val coverFlowMode = isQueueCoverFlow && queue.isNotEmpty()
    LaunchedEffect(coverFlowMode) {
        if (!coverFlowMode && queue.isNotEmpty() && draggedKey == null) {
            queueListState.scrollToItem(
                resolveMusicQueueInitialScrollIndex(
                    queueSize = queue.size,
                    currentIndex = currentIndex,
                )
            )
        }
    }
    // 跟手拖拽：下拉随手偏移，松手按阈值决定关闭或回弹，可中途打断反向。
    val dragScope = rememberCoroutineScope()
    val dragOffsetY = remember { Animatable(0f) }
    val dismissThresholdPx = with(LocalDensity.current) { 120.dp.toPx() }

    AppSurface(
        shape = panelShape,
        color = if (glassEnabled && miuixBackdrop != null) Color.Transparent
        else if (coverFlowMode) panelColor else if (miuixBackdrop != null) Color.Transparent else panelColor,
        contentColor = MusicContentColor,
        border = if (glassEnabled && miuixBackdrop != null) null else BorderStroke(1.dp, resolveMusicGlassBorderColor(glassTintColor, isDarkEnvironment)),
        shadowElevation = 16.dp,
        modifier = modifier
            .offset { IntOffset(0, dragOffsetY.value.roundToInt()) }
            .graphicsLayer {
                alpha = if (glassEnabled) 1f else
                    1f - (dragOffsetY.value / (dismissThresholdPx * 2.5f)).coerceIn(0f, 0.4f)
            }
            .shadow(
                elevation = 28.dp,
                shape = panelShape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.55f),
                spotColor = Color.Black.copy(alpha = 0.55f),
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
            .then(
                // 唱片架与列表在玻璃开启时共享采样；关闭时保留各自的原生材质。
                if (glassEnabled && miuixBackdrop != null) {
                    Modifier.appGlassDrawerSurface(
                        backdrop = miuixBackdrop,
                        shape = panelShape,
                        darkTheme = isDarkEnvironment,
                        tuning = liquidGlassTuning,
                        forceLowBlurBudget = false,
                    )
                } else if (coverFlowMode && !glassEnabled) {
                    Modifier
                } else {
                    Modifier.biliPaiFloatingDockShell(
                        backdrop = miuixBackdrop,
                        containerColor = panelColor,
                        pressProgress = 0f,
                        shape = panelShape,
                        enabled = glassEnabled,
                        blurEnabled = !glassEnabled,
                        liquidGlassTuning = if (glassEnabled) liquidGlassTuning.copy(
                            backdropBlurRadius = maxOf(
                                liquidGlassTuning.backdropBlurRadius,
                                com.android.purebilibili.core.ui.popup.AppGlassPopupBackdropBlur.value,
                            ),
                        ) else liquidGlassTuning,
                        darkTheme = isDarkEnvironment,
                    )
                }
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(dismissThresholdPx, draggedKey) {
                    if (draggedKey != null) return@pointerInput
                    detectVerticalDragGestures(
                        // Kill any in-flight return/dismiss animation so snapTo below
                        // never races a running animateTo (that caused the flicker).
                        onDragStart = {
                            dragScope.launch { dragOffsetY.stop() }
                        },
                        onDragEnd = {
                            val settled = dragOffsetY.value
                            if (settled > dismissThresholdPx) {
                                dragScope.launch {
                                    dragOffsetY.animateTo(settled + 1200f, tween(160))
                                    // Hand over to the AnimatedVisibility exit; do NOT snap
                                    // back to 0 here — that jumped the panel to its resting
                                    // position before the exit slide, causing the bounce.
                                    onClose()
                                }
                            } else {
                                dragScope.launch {
                                    dragOffsetY.animateTo(0f, spring(dampingRatio = 0.8f))
                                }
                            }
                        },
                        onDragCancel = {
                            dragScope.launch {
                                dragOffsetY.animateTo(0f, spring(dampingRatio = 0.8f))
                            }
                        },
                    ) { _, dragAmount ->
                        dragScope.launch {
                            dragOffsetY.snapTo((dragOffsetY.value + dragAmount).coerceAtLeast(0f))
                        }
                    }
                }
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
        ) {
            // 顶栏：待播清单 (数量) + 模式切换 + 收起按钮
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppText(
                        text = if (queue.isNotEmpty()) stringResource(R.string.pm_aud_queue_count, queue.size) else stringResource(R.string.pm_aud_queue),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MusicContentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (queue.isNotEmpty()) {
                        AppSurface(
                            onClick = onToggleQueueCoverFlow,
                            shape = AppShapes.container(ContainerLevel.Pill).withGlassCorners(glassEnabled),
                            color = if (glassEnabled && miuixBackdrop != null) Color.Transparent
                                else resolveMusicGlassContainerColor(glassTintColor, isDarkEnvironment),
                            border = if (glassEnabled && miuixBackdrop != null) null
                                else BorderStroke(0.8.dp, resolveMusicGlassBorderColor(glassTintColor, isDarkEnvironment)),
                            modifier = Modifier
                                .height(48.dp)
                                .then(
                                    if (glassEnabled && miuixBackdrop != null) {
                                        Modifier.biliPaiFloatingDockShell(
                                            backdrop = miuixBackdrop,
                                            containerColor = resolveBiliPaiBottomBarContainerColor(
                                                darkTheme = isDarkEnvironment,
                                                liquidGlassTuning = liquidGlassTuning,
                                            ),
                                            pressProgress = 0f,
                                            shape = AppShapes.container(ContainerLevel.Pill).withGlassCorners(glassEnabled),
                                            liquidGlassTuning = liquidGlassTuning,
                                            darkTheme = isDarkEnvironment,
                                        )
                                    } else Modifier
                                )
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                AppText(
                                    text = if (isQueueCoverFlow) {
                                        stringResource(if (onQueueMove != null) R.string.pm_aud_edit_queue else R.string.pm_aud_switch_list)
                                    } else stringResource(R.string.pm_aud_cover_flow_3d),
                                    color = MusicAccentColor,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    if (onQueueClear != null && !isQueueCoverFlow) {
                        AppTextButton(onClick = { confirmClear = true }) { AppText(stringResource(R.string.pm_aud_clear_queue)) }
                    }
                    if (onAddLocalClick != null) {
                        AppIconButton(
                            onClick = onAddLocalClick,
                            modifier = Modifier.size(48.dp)
                        ) {
                            AppIcon(
                                imageVector = Icons.AutoMirrored.Outlined.PlaylistAdd,
                                contentDescription = stringResource(R.string.local_audio_add_local_songs),
                                tint = MusicContentColor.copy(alpha = 0.78f),
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                    if (onImportClick != null && (isQueueCoverFlow || onQueueClear == null)) {
                        AppIconButton(
                            onClick = onImportClick,
                            modifier = Modifier.size(48.dp)
                        ) {
                            AppIcon(
                                imageVector = MusicPlayerIcons.Queue,
                                contentDescription = stringResource(R.string.pm_aud_import_playlist),
                                tint = MusicContentColor.copy(alpha = 0.72f),
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                    AppIconButton(
                        onClick = onClose,
                        modifier = Modifier.size(48.dp)
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.pm_aud_collapse_queue),
                            tint = MusicContentColor.copy(alpha = 0.72f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            if (queue.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AppText(
                        text = stringResource(R.string.pm_aud_queue_empty),
                        color = MusicContentColor.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            } else if (isQueueCoverFlow) {
                Music3DCoverFlow(
                    queue = queue,
                    currentIndex = currentIndex,
                    isPlaying = isPlaying,
                    onItemClick = onQueueItemSelected,
                    onPlayPause = onPlayPause,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    isLiked = isLiked,
                    isLikeStatusKnown = isLikeStatusKnown,
                    onLikeClick = onLikeClick,
                    cardSizeDp = 150,
                    showTransportControls = true,
                    glassEnabled = glassEnabled,
                    miuixBackdrop = miuixBackdrop,
                    liquidGlassTuning = liquidGlassTuning,
                    glassTintColor = glassTintColor,
                    isDarkEnvironment = isDarkEnvironment,
                    reduceMotion = reduceMotion,
                    onQueueMove = onQueueMove,
                    queueShelfControls = true,
                    queueAction = if (onQueueMove != null || (onQueuePlayNext != null && onQueueRemove != null)) {
                        { index ->
                            androidx.compose.runtime.key(queue[index].stableId) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        AppText(
                                            text = queue[index].title,
                                            color = MusicContentColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (onQueueMove != null) {
                                            AppText(
                                                text = stringResource(R.string.pm_aud_drag_hint),
                                                color = MusicContentColor.copy(alpha = 0.65f),
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                    }
                                    if (!queue[index].isSubItem) {
                                        MusicQueueActionButton(
                                            item = queue[index], queue = queue, currentIndex = currentIndex,
                                            onMove = onQueueMove, onPlayNext = onQueuePlayNext, onRemove = onQueueRemove,
                                            onBlacklist = onQueueBlacklist,
                                            glassEnabled = glassEnabled, showMoveActions = true,
                                        )
                                    }
                                }
                            }
                        }
                    } else null,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                LazyColumn(
                    state = queueListState,
                    userScrollEnabled = draggedKey == null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .padding(horizontal = 8.dp)
                ) {
                    itemsIndexed(
                        items = queue,
                        key = { _, item -> item.stableId },
                        contentType = { _, _ -> "queue_item" },
                    ) { index, item ->
                        val sizedCoverUrl = remember(item.coverUrl) {
                            com.android.purebilibili.core.util.FormatUtils.buildSizedImageUrl(
                                item.coverUrl,
                                width = 160,
                                height = 160,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(if (draggedKey == item.stableId) 1f else 0f)
                                .graphicsLayer {
                                    val info = queueListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == item.stableId }
                                    translationY = if (draggedKey == item.stableId && info != null) {
                                        dragCenter.floatValue - info.offset - info.size / 2f
                                    } else 0f
                                }
                                .clip(RoundedCornerShape(12.dp))
                                .appActionClickable {
                                    onQueueItemSelected(index)
                                }
                                .padding(
                                    start = if (item.isSubItem) 34.dp else 16.dp,
                                    end = 16.dp,
                                    top = if (item.isSubItem) 8.dp else 10.dp,
                                    bottom = if (item.isSubItem) 8.dp else 10.dp,
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PageAwareAsyncImage(
                                model = sizedCoverUrl,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(if (item.isSubItem) 38.dp else 48.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    item.badgeText?.let { badge ->
                                        AppSurface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = if (index == currentIndex) {
                                                MusicAccentColor.copy(alpha = 0.22f)
                                            } else {
                                                MusicContentColor.copy(alpha = 0.12f)
                                            },
                                        ) {
                                            AppText(
                                                text = badge,
                                                color = if (index == currentIndex) MusicAccentColor else MusicContentColor.copy(alpha = 0.85f),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                            )
                                        }
                                    }
                                    AppText(
                                        text = item.title,
                                        color = if (index == currentIndex) MusicAccentColor else MusicContentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = if (index == currentIndex) FontWeight.Bold else FontWeight.Normal,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                AppText(
                                    text = item.artist,
                                    color = MusicContentColor.copy(alpha = 0.65f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (index == currentIndex) {
                                AppIcon(
                                    MusicPlayerIcons.LyricsNote,
                                    contentDescription = null,
                                    tint = MusicAccentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else if (!item.isSubItem && onQueuePlayNext != null && onQueueRemove != null) {
                                MusicQueueActionButton(
                                    item = item, queue = queue, currentIndex = currentIndex,
                                    onMove = onQueueMove, onPlayNext = onQueuePlayNext, onRemove = onQueueRemove,
                                    onBlacklist = onQueueBlacklist,
                                    glassEnabled = glassEnabled,
                                )
                            }
                            if (onQueueMove != null) {
                                Box(
                                    modifier = Modifier.sizeIn(minWidth = touchTarget.width, minHeight = touchTarget.height)
                                        .semantics {
                                            contentDescription = context.getString(R.string.pm_aud_a11y_drag_item, item.title)
                                            customActions = buildList {
                                                if (index > 0) add(CustomAccessibilityAction(context.getString(R.string.common_move_up)) {
                                                    onQueueMove(index, index - 1)
                                                    reorderHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    true
                                                })
                                                if (index < queue.lastIndex) add(CustomAccessibilityAction(context.getString(R.string.common_move_down)) {
                                                    onQueueMove(index, index + 1)
                                                    reorderHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    true
                                                })
                                            }
                                        }
                                        .focusable()
                                        .pointerInput(item.stableId) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = {
                                                    queueListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == item.stableId }?.let {
                                                        draggedKey = item.stableId
                                                        dragCenter.floatValue = it.offset + it.size / 2f
                                                        dragStartHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    }
                                                },
                                                onDragEnd = {
                                                    if (draggedKey == item.stableId) {
                                                        reorderHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                    draggedKey = null
                                                },
                                                onDragCancel = { draggedKey = null },
                                                onDrag = { change, amount ->
                                                    if (draggedKey == item.stableId) {
                                                        change.consume()
                                                        val layoutInfo = queueListState.layoutInfo
                                                        dragCenter.floatValue = (dragCenter.floatValue + amount.y)
                                                            .coerceIn(layoutInfo.viewportStartOffset.toFloat(), layoutInfo.viewportEndOffset.toFloat())
                                                        val source = layoutInfo.visibleItemsInfo.firstOrNull { it.key == item.stableId }
                                                        val target = layoutInfo.visibleItemsInfo.firstOrNull {
                                                            it.key != item.stableId && dragCenter.floatValue >= it.offset && dragCenter.floatValue <= it.offset + it.size
                                                        }
                                                        val from = latestQueue.indexOfFirst { it.stableId == item.stableId }
                                                        val to = latestQueue.indexOfFirst { it.stableId == target?.key }
                                                        if (source?.index == from && from >= 0 && to >= 0 && from != to) {
                                                            latestMove?.let { move ->
                                                                move(from, to)
                                                                reorderHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            }
                                                        }
                                                        val edge = minOf(
                                                            (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset) * 0.2f,
                                                            (source?.size ?: 0).toFloat(),
                                                        )
                                                        val delta = when {
                                                            dragCenter.floatValue < layoutInfo.viewportStartOffset + edge -> -edge * 0.25f
                                                            dragCenter.floatValue > layoutInfo.viewportEndOffset - edge -> edge * 0.25f
                                                            else -> 0f
                                                        }
                                                        if (delta != 0f) queueListState.dispatchRawDelta(delta)
                                                    }
                                                },
                                            )
                                        },
                                    contentAlignment = Alignment.Center,
                                ) { AppIcon(Icons.Outlined.DragHandle, null, tint = MusicContentColor) }
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirmClear && onQueueClear != null) {
        com.android.purebilibili.core.ui.AppAlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { AppText(stringResource(R.string.pm_aud_clear_queue_title)) },
            text = { AppText(stringResource(R.string.pm_aud_clear_queue_msg)) },
            confirmButton = { AppDialogAction(onClick = { onQueueClear(); confirmClear = false }) { AppText(stringResource(R.string.pm_aud_clear_queue)) } },
            dismissButton = { AppDialogAction(onClick = { confirmClear = false }) { AppText(stringResource(R.string.common_cancel)) } },
        )
    }
}

@Composable
private fun MusicQueueActionButton(
    item: MusicQueueItemUi,
    queue: List<MusicQueueItemUi>,
    currentIndex: Int,
    onMove: ((Int, Int) -> Unit)?,
    onPlayNext: ((Int) -> Unit)?,
    onRemove: ((Int) -> Unit)?,
    onBlacklist: ((Int) -> Unit)? = null,
    glassEnabled: Boolean,
    showMoveActions: Boolean = false,
) {
    var expanded by remember(item.stableId) { mutableStateOf(false) }
    val latestQueue by rememberUpdatedState(queue)
    val latestCurrentIndex by rememberUpdatedState(currentIndex)
    val latestMove by rememberUpdatedState(onMove)
    val latestPlayNext by rememberUpdatedState(onPlayNext)
    val latestRemove by rememberUpdatedState(onRemove)
    val latestBlacklist by rememberUpdatedState(onBlacklist)
    val haptic = com.android.purebilibili.core.ui.rememberAppHapticFeedback(
        com.android.purebilibili.core.ui.AppHapticScene.ADJUSTMENT,
    )
    val index = queue.indexOfFirst { it.stableId == item.stableId }
    val rightToLeft = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val glassMenu = glassEnabled && com.android.purebilibili.core.ui.components.appGlassMenuAvailable()
    val actions = buildList<Pair<String, () -> Unit>> {
        if (showMoveActions && onMove != null && index > 0) add(stringResource(if (rightToLeft) R.string.pm_aud_move_right else R.string.pm_aud_move_left) to {
            val from = latestQueue.indexOfFirst { it.stableId == item.stableId }
            if (from > 0) { latestMove?.invoke(from, from - 1); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
        })
        if (showMoveActions && onMove != null && index >= 0 && index < queue.lastIndex) add(stringResource(if (rightToLeft) R.string.pm_aud_move_left else R.string.pm_aud_move_right) to {
            val from = latestQueue.indexOfFirst { it.stableId == item.stableId }
            if (from >= 0 && from < latestQueue.lastIndex) { latestMove?.invoke(from, from + 1); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
        })
        if (index >= 0 && index != currentIndex && onPlayNext != null && onRemove != null) {
            add(stringResource(R.string.pm_aud_play_next) to {
                val target = latestQueue.indexOfFirst { it.stableId == item.stableId }
                if (target >= 0 && target != latestCurrentIndex) latestPlayNext?.invoke(target)
            })
            add(stringResource(R.string.pm_aud_remove_from_queue) to {
                val target = latestQueue.indexOfFirst { it.stableId == item.stableId }
                if (target >= 0 && target != latestCurrentIndex) latestRemove?.invoke(target)
            })
            val isLocalQueueItem = item.stableId.startsWith(
                "video:${com.android.purebilibili.core.store.LOCAL_AUDIO_ID_PREFIX}"
            )
            if (onBlacklist != null && !item.isSubItem && !isLocalQueueItem) {
                add(stringResource(R.string.listen_blacklist_add_action) to {
                    val target = latestQueue.indexOfFirst { it.stableId == item.stableId }
                    if (target >= 0 && target != latestCurrentIndex) latestBlacklist?.invoke(target)
                })
            }
        }
    }
    if (actions.isEmpty()) return
    com.android.purebilibili.core.ui.components.AppGlassMenuAnchor(onOpen = { expanded = true }) {
        AppIconButton(onClick = { expanded = true }) {
            AppIcon(Icons.Outlined.MoreVert, stringResource(R.string.pm_aud_queue_actions_item, item.title), tint = MusicContentColor)
        }
        if (glassMenu) {
            com.android.purebilibili.core.ui.components.AppGlassMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                title = item.title,
            ) {
                Column {
                    actions.forEach { (label, action) ->
                        com.android.purebilibili.core.ui.components.AppDropdownMenuItem(
                            text = { AppText(label) },
                            onClick = { expanded = false; action() },
                        )
                    }
                }
            }
        }
    }
    if (!glassMenu && expanded) {
        com.android.purebilibili.core.ui.AppAlertDialog(
            onDismissRequest = { expanded = false },
            title = { AppText(item.title, maxLines = 2) },
            text = {
                Column {
                    actions.forEach { (label, action) ->
                        AppTextButton(onClick = { expanded = false; action() }) { AppText(label) }
                    }
                }
            },
            confirmButton = { AppDialogAction(onClick = { expanded = false }) { AppText(stringResource(R.string.common_close)) } },
        )
    }
}

@Composable
private fun MusicArtworkBackground(
    fallbackColor: Color,
    bitmap: ImageBitmap? = null,
    palette: com.android.purebilibili.feature.audio.lyrics.halcyon.PlayerPalette =
        com.android.purebilibili.feature.audio.lyrics.halcyon.PlayerPalette.Default,
    glowColor: Color,
    isPlaying: Boolean = false,
    atmosphereEnabled: Boolean = false,
    reduceMotion: Boolean = false,
    lyricsPageProgress: () -> Float = { 0f },
) {
    val coverBitmap = remember(bitmap) { bitmap?.toAndroidBitmapOrNull() }
    // 所有材质共用封面背景；律动只改变背景光晕和封面色层。
    MusicAtmosphereHost(
        enabled = atmosphereEnabled,
        isPlaying = isPlaying,
        reduceMotion = reduceMotion,
        lyricsPageProgress = lyricsPageProgress,
        glowColor = glowColor,
        modifier = Modifier.fillMaxSize(),
    ) { audioEnergy ->
        com.android.purebilibili.feature.audio.lyrics.halcyon.AppleCoverFlowBackground(
            coverBitmap = coverBitmap,
            backgroundColor = palette.middle,
            fallbackColor = fallbackColor,
            isDark = !palette.isLight,
            isPlaying = isPlaying,
            animate = isPlaying && !reduceMotion,
            reduceMotion = reduceMotion,
            audioEnergyProvider = audioEnergy,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

private fun ImageBitmap.toAndroidBitmapOrNull(): android.graphics.Bitmap? {
    return try {
        this.asAndroidBitmap()
    } catch (_: Throwable) {
        null
    }
}

@Composable
private fun MusicLyricsViewportScrims(modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(140.dp)
                .background(
                    Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.42f), Color.Transparent))
                ),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(180.dp)
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.46f)))
                ),
        )
    }
}

@Composable
private fun LyricsOnlyUpperPane(
    state: MusicPlayerUiState,
    glassEnabled: Boolean,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
    onLyricsOffsetChange: (Long) -> Unit,
    onLyricsRetry: () -> Unit,
    onOpenLyricsSearch: () -> Unit,
    onTranslateClick: () -> Unit,
    blurEffectsEnabled: Boolean,
    reduceMotion: Boolean,
    glassTintColor: Color,
    isDarkEnvironment: Boolean,
    liquidGlassTuning: LiquidGlassTuning,
    miuixBackdrop: MiuixBackdrop?,
    progressSeekRevision: Int,
    controlsVisible: Boolean,
    onControlsVisibleChange: (Boolean) -> Unit,
    playerLayout: MusicPlayerLayout,
    lyricsUiStyle: SettingsManager.MusicLyricsUiStyle,
    showTranslations: Boolean,
    onToggleTranslations: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.Start,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = state.title,
                    color = MusicContentColor,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                AppText(
                    text = state.artist.ifBlank { stringResource(R.string.pm_aud_unknown_artist) },
                    color = MusicContentColor.copy(alpha = 0.74f),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassTextButton(
                    label = stringResource(R.string.pm_aud_translate_short),
                    isSelected = showTranslations,
                    glassEnabled = glassEnabled,
                    miuixBackdrop = miuixBackdrop,
                    glassTintColor = glassTintColor,
                    isDarkEnvironment = isDarkEnvironment,
                    liquidGlassTuning = liquidGlassTuning,
                    onClick = onTranslateClick,
                )
                GlassIconButton(
                    icon = MusicPlayerIcons.Search,
                    description = stringResource(R.string.pm_aud_search_lyrics),
                    glassEnabled = glassEnabled,
                    miuixBackdrop = miuixBackdrop,
                    liquidGlassTuning = liquidGlassTuning,
                    glassTintColor = glassTintColor,
                    isDarkEnvironment = isDarkEnvironment,
                    onClick = onOpenLyricsSearch,
                )
            }
        }
        LyricsPage(
            state = state,
            glassEnabled = glassEnabled,
            onPlayPause = onPlayPause,
            onSeek = onSeek,
            onPrevious = onPrevious,
            onNext = onNext,
            onLyricsOffsetChange = onLyricsOffsetChange,
            onLyricsRetry = onLyricsRetry,
            onOpenLyricsSearch = onOpenLyricsSearch,
            blurEffectsEnabled = blurEffectsEnabled,
            reduceMotion = reduceMotion,
            glassTintColor = glassTintColor,
            isDarkEnvironment = isDarkEnvironment,
            liquidGlassTuning = liquidGlassTuning,
            miuixBackdrop = miuixBackdrop,
            progressSeekRevision = progressSeekRevision,
            controlsVisible = controlsVisible,
            onControlsVisibleChange = onControlsVisibleChange,
            showBottomControls = false,
            fullScreenLyrics = false,
            embeddedLyricsPane = true,
            playerLayout = playerLayout,
            lyricsUiStyle = lyricsUiStyle,
            showTranslations = showTranslations,
            onToggleTranslations = onToggleTranslations,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds(),
        )
    }
}

@Composable
private fun PlayerPage(
    liquidGlassTuning: LiquidGlassTuning,
    state: MusicPlayerUiState,
    artworkBitmap: ImageBitmap?,
    artworkSizeDp: Int,
    chromeSpec: MusicPlayerChromeSpec,
    glassEnabled: Boolean,
    reduceMotion: Boolean,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
    onPlayModeChange: (PlayMode) -> Unit,
    onShuffleEnabledChange: (Boolean) -> Unit,
    isLiked: Boolean,
    isLikeStatusKnown: Boolean = true,
    onLikeClick: (() -> Unit)?,
    onCommentsClick: (() -> Unit)?,
    onQueueClick: () -> Unit,
    miuixBackdrop: MiuixBackdrop?,
    glassTintColor: Color,
    isDarkEnvironment: Boolean = true,
    coverStyle: MusicCoverStyle = MusicCoverStyle.APPLE_MUSIC_CARD,
    onToggleCoverStyle: () -> Unit = {},
    showLyricsPreview: Boolean = true,
    onOpenLyrics: (() -> Unit)? = null,
    isExpandedLayout: Boolean = false,
    compactLandscape: Boolean = false,
    hideArtwork: Boolean = false,
    showBottomTitleText: Boolean = true,
    upperContentOverride: (@Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit)? = null,
    isQueueActive: Boolean = false,
    chromeVisible: Boolean = true,
    /** 沉浸第二段：真隐藏进度交互/音量/次操作行，仅留细进度线与播放三键。 */
    chromeHidden: Boolean = false,
    /** 第一段降透明系数（标题/点赞行沿用）。 */
    chromeAlpha: Float = 1f,
    chromeAlphaProvider: (() -> Float)? = null,
    onChromeTap: (() -> Unit)? = null,
    titleCollapsed: Boolean = false,
    onToggleTitleCollapsed: (() -> Unit)? = null,
    audioQualityLabel: String? = null,
    onAudioQualityClick: (() -> Unit)? = null,
    audioOutputBadge: String? = null,
    isHeadphoneAudioOutput: Boolean = false,
    onAudioOutputBadgeClick: (() -> Unit)? = null,
    onSpeedClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val topPadding = if (compactLandscape) 0.dp else if (isExpandedLayout) 36.dp else 56.dp
    val bottomPadding = if (compactLandscape) 8.dp else if (isExpandedLayout) 16.dp else 12.dp
    val horizontalPadding = if (isExpandedLayout) 16.dp else chromeSpec.horizontalPaddingDp.dp
    // 竖屏封面不再额外放大：1.12 倍会让上半区超出可用高度，
    // 底部「轻点查看完整歌词」预览行被 clipToBounds 裁切
    val portraitArtworkSizeDp = artworkSizeDp
    val expandedColumnWidthDp = portraitArtworkSizeDp.coerceIn(260, 360)

    Column(
        modifier = modifier
            .fillMaxSize()
            .then(if (!isExpandedLayout && !compactLandscape) Modifier.statusBarsPadding() else Modifier)
            .then(if (compactLandscape) Modifier.verticalScroll(rememberScrollState()) else Modifier)
            .then(if (isExpandedLayout) Modifier else Modifier.navigationBarsPadding())
            .padding(
                start = horizontalPadding,
                top = topPadding,
                end = horizontalPadding,
                bottom = bottomPadding
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = if (compactLandscape) {
            Arrangement.spacedBy(14.dp, Alignment.CenterVertically)
        } else if (isExpandedLayout) {
            Arrangement.spacedBy(20.dp, Alignment.CenterVertically)
        } else {
            Arrangement.SpaceBetween
        }
    ) {
        if (!compactLandscape) {
            if (upperContentOverride != null) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds(),
                    horizontalAlignment = Alignment.Start,
                ) {
                    upperContentOverride()
                }
            } else if (!hideArtwork) {
            // 上半部：封面展示与实时歌词空间；大屏双栏与下方控播同宽居中成一体，竖屏弹性居中占满剩余空间。
            Column(
                modifier = Modifier
                    .then(
                        if (isExpandedLayout) {
                            Modifier.widthIn(max = expandedColumnWidthDp.dp).fillMaxWidth()
                        } else {
                            Modifier.weight(1f).fillMaxWidth().clipToBounds()
                        }
                    )
                    .pointerInput(onChromeTap) {
                        if (onChromeTap == null) return@pointerInput
                        detectTapGestures { onChromeTap() }
                    }
                    .then(
                        if (!isExpandedLayout && !compactLandscape) {
                            Modifier.offset(y = 12.dp)
                        } else {
                            Modifier
                        }
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (state.isLoading && state.coverUrl.isBlank()) {
                    AdaptiveLoadingIndicator(color = MusicContentColor)
                } else {
                    val portraitLivePositionState = LocalMusicPlaybackPositionState.current
                    MusicArtwork(
                        coverUrl = state.coverUrl,
                        bitmap = artworkBitmap,
                        modifier = if (isExpandedLayout) {
                            Modifier.fillMaxWidth()
                        } else {
                            Modifier.width(portraitArtworkSizeDp.dp)
                        },
                        shape = if (coverStyle == MusicCoverStyle.TURNTABLE) CircleShape else AppShapes.container(ContainerLevel.Card),
                        rotate = shouldRotateMusicArtwork(
                            isPlaying = state.isPlaying,
                            reduceMotion = reduceMotion
                        ),
                        playbackSpeed = state.playbackSpeed,
                        coverStyle = coverStyle,
                        isPlaying = state.isPlaying,
                        reduceMotion = reduceMotion,
                        isDarkEnvironment = isDarkEnvironment,
                        onClick = onOpenLyrics ?: onToggleCoverStyle,
                        onScrubDeltaMs = { deltaMs ->
                            val basePos = portraitLivePositionState?.value ?: state.positionMs
                            val maxDur = state.durationMs.coerceAtLeast(0L)
                            val target = (basePos + deltaMs).coerceIn(0L, if (maxDur > 0L) maxDur else Long.MAX_VALUE)
                            onSeek(target)
                        },
                    )
                }
                if (showLyricsPreview) {
                    Spacer(Modifier.height(14.dp))
                    CoverLyricsPreviewHost(
                        lyrics = state.lyrics,
                        fallbackPositionMs = state.positionMs,
                        isPlaying = state.isPlaying,
                        playbackSpeed = state.playbackSpeed,
                        reduceMotion = reduceMotion,
                        onOpenLyrics = onOpenLyrics,
                    )
                }
            }
            }

        }

        // 下半部：歌曲信息与控制组件区；大屏双栏与封面严格同宽居中对齐。
        Column(
            modifier = Modifier
                .then(
                    if (isExpandedLayout) {
                        Modifier.widthIn(max = expandedColumnWidthDp.dp).fillMaxWidth()
                    } else {
                        Modifier.fillMaxWidth()
                    }
                )
                .pointerInput(onChromeTap) {
                    if (onChromeTap == null) return@pointerInput
                    detectTapGestures { onChromeTap() }
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = chromeAlphaProvider?.invoke() ?: chromeAlpha }
                    .pointerInput(onToggleTitleCollapsed, titleCollapsed, chromeVisible) {
                        if (onToggleTitleCollapsed == null) return@pointerInput
                        var accumulatedDrag = 0f
                        detectVerticalDragGestures(
                            onDragStart = { accumulatedDrag = 0f },
                            onDragEnd = {
                                // 沉浸态（控件已隐藏）下滑折叠标题；任意时刻上滑展开。
                                when {
                                    chromeVisible && accumulatedDrag < -90f ->
                                        if (titleCollapsed) onToggleTitleCollapsed()
                                    !chromeVisible && accumulatedDrag > 90f && !titleCollapsed ->
                                        onToggleTitleCollapsed()
                                }
                            },
                        ) { change, dragAmount ->
                            change.consume()
                            accumulatedDrag += dragAmount
                        }
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedVisibility(
                    visible = !titleCollapsed,
                    enter = fadeIn(AppMotionTokens.standardSpec()) +
                        slideInVertically(AppMotionTokens.standardSpec()) { it / 2 },
                    exit = fadeOut(AppMotionTokens.standardSpec()) +
                        slideOutVertically(AppMotionTokens.standardSpec()) { it / 2 },
                ) {
                    Column(Modifier.weight(1f)) {
                    if (showBottomTitleText) {
                        AppText(
                            text = state.title,
                            color = MusicContentColor,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = if (isExpandedLayout) 2 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(3.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (showBottomTitleText) {
                            AppText(
                                text = state.artist.ifBlank { stringResource(R.string.pm_aud_unknown_artist) },
                                color = MusicContentColor.copy(alpha = 0.74f),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        val unknownQualLabel = stringResource(R.string.pm_aud_unknown)
                        val qualityBadge = audioQualityLabel?.trim()?.takeIf { it.isNotEmpty() && it != unknownQualLabel }
                        if (qualityBadge != null) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(MusicContentColor.copy(alpha = 0.12f))
                                    .then(
                                        if (onAudioQualityClick != null) {
                                            Modifier.clickable(onClick = onAudioQualityClick)
                                        } else Modifier
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                AppIcon(
                                    imageVector = MusicPlayerIcons.LosslessWave,
                                    contentDescription = null,
                                    tint = MusicContentColor.copy(alpha = 0.80f),
                                    modifier = Modifier.size(11.dp),
                                )
                                AppText(
                                    text = qualityBadge,
                                    color = MusicContentColor.copy(alpha = 0.84f),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                        val outputChip = audioOutputBadge?.trim()?.takeIf { it.isNotEmpty() }
                        if (outputChip != null) {
                            Row(
                                modifier = Modifier
                                    .widthIn(max = 152.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(MusicContentColor.copy(alpha = 0.12f))
                                    .then(
                                        if (onAudioOutputBadgeClick != null) {
                                            Modifier.clickable(onClick = onAudioOutputBadgeClick)
                                        } else Modifier
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                AppIcon(
                                    painter = androidx.compose.ui.res.painterResource(
                                        if (isHeadphoneAudioOutput) {
                                            com.android.purebilibili.R.drawable.ms_headphones_24
                                        } else {
                                            com.android.purebilibili.R.drawable.ms_tune_24
                                        }
                                    ),
                                    contentDescription = stringResource(R.string.pm_aud_audio_output_settings),
                                    tint = MusicContentColor.copy(alpha = 0.80f),
                                    modifier = Modifier.size(11.dp),
                                )
                                AppText(
                                    text = outputChip,
                                    color = MusicContentColor.copy(alpha = 0.84f),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (kotlin.math.abs(state.playbackSpeed - 1f) > 0.01f) {
                            val speedLabel = remember(state.playbackSpeed) {
                                val formatted = if (state.playbackSpeed % 1f == 0f) {
                                    state.playbackSpeed.toInt().toString()
                                } else {
                                    String.format(java.util.Locale.US, "%.2f", state.playbackSpeed).trimEnd('0').trimEnd('.')
                                }
                                "${formatted}×"
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(MusicContentColor.copy(alpha = 0.14f))
                                    .then(
                                        if (onSpeedClick != null) {
                                            Modifier.clickable(onClick = onSpeedClick)
                                        } else Modifier
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                AppText(
                                    text = speedLabel,
                                    color = MusicContentColor.copy(alpha = 0.88f),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    state.error?.let {
                        AppText(it, color = AppContentColors.error(), style = MaterialTheme.typography.bodySmall)
                    }
                    }
                }
                val likeHaptics = LocalHapticFeedback.current
                if (onLikeClick != null && isLikeStatusKnown) {
                    AppIconButton(
                        onClick = {
                            likeHaptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onLikeClick()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .appElasticPress(),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(
                                    color = if (isLiked) MusicLikeColor.copy(alpha = 0.18f)
                                    else MusicContentColor.copy(alpha = 0.12f),
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            AnimatedContent(
                                targetState = isLiked,
                                transitionSpec = {
                                    (fadeIn(tween(130)) + scaleIn(initialScale = 0.72f, animationSpec = tween(170))) togetherWith
                                        (fadeOut(tween(100)) + scaleOut(targetScale = 0.72f, animationSpec = tween(110)))
                                },
                                label = "music-like-icon",
                            ) { liked ->
                                AppIcon(
                                    imageVector = if (liked) MusicPlayerIcons.HeartFilled else MusicPlayerIcons.HeartOutline,
                                    contentDescription = stringResource(if (liked) R.string.pm_aud_unlike else R.string.pm_aud_like),
                                    tint = if (liked) MusicLikeColor else MusicContentColor.copy(alpha = 0.84f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                } else {
                    // 交互状态未知时保留同尺寸占位，避免图标从“未点赞”翻转为“已点赞”，
                    // 同时不给用户一个会写入错误状态的入口。
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(MusicContentColor.copy(alpha = 0.08f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            AppIcon(
                                imageVector = MusicPlayerIcons.HeartOutline,
                                contentDescription = null,
                                tint = MusicContentColor.copy(alpha = 0.28f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (chromeHidden) {
                // 沉浸第二段：进度退化为不可交互细线，位置信息让位于内容。
                // 复用歌词页的沉浸进度线，保持两页视觉一致。
                LyricsImmersiveProgress(
                    state = state,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            } else {
                MusicProgress(
                    state = state,
                    onSeek = onSeek,
                    glassEnabled = chromeSpec.glassEnabled,
                    glassTintColor = glassTintColor,
                    isDarkEnvironment = isDarkEnvironment,
                    miuixBackdrop = miuixBackdrop,
                )
            }
            Spacer(Modifier.height(8.dp))
            PlaybackControls(
                state = state,
                playButtonSizeDp = if (compactLandscape) 56 else chromeSpec.playButtonSizeDp,
                glassEnabled = glassEnabled,
                miuixBackdrop = miuixBackdrop,
                liquidGlassTuning = liquidGlassTuning,
                skipButtonSizeDp = if (compactLandscape) 48 else chromeSpec.skipButtonSizeDp,
                onPlayPause = onPlayPause,
                onPrevious = onPrevious,
                onNext = onNext,
                isDarkEnvironment = isDarkEnvironment,
            )
            androidx.compose.animation.AnimatedVisibility(
                visible = !chromeHidden && !compactLandscape,
                enter = androidx.compose.animation.fadeIn(tween(260)),
                exit = androidx.compose.animation.fadeOut(tween(260)),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(10.dp))
                    MusicVolumeSlider(
                        glassTintColor = glassTintColor,
                        isDarkEnvironment = isDarkEnvironment
                    )
                }
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = !chromeHidden,
                enter = androidx.compose.animation.fadeIn(tween(260)),
                exit = androidx.compose.animation.fadeOut(tween(260)),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(10.dp))
                    MusicSecondaryControls(
                        mode = state.playMode,
                        shuffleEnabled = state.shuffleEnabled,
                        // 大屏分栏右上角已有独立队列入口，左栏底排不再重复展示第二个队列按钮。
                        showQueue = !isExpandedLayout && (state.queueControls.showQueue || state.queue.isNotEmpty()),
                        onPlayModeChange = onPlayModeChange,
                        onShuffleEnabledChange = onShuffleEnabledChange,
                        onCommentsClick = onCommentsClick,
                        onQueueClick = onQueueClick,
                        isQueueActive = isQueueActive
                    )
                }
            }
        }
    }
}

@Composable
private fun MusicSecondaryControls(
    mode: PlayMode,
    shuffleEnabled: Boolean,
    showQueue: Boolean,
    onPlayModeChange: (PlayMode) -> Unit,
    onShuffleEnabledChange: (Boolean) -> Unit,
    onCommentsClick: (() -> Unit)?,
    onQueueClick: () -> Unit,
    isQueueActive: Boolean = false
) {
    val transport = resolveMusicSecondaryTransport(mode, shuffleEnabled)
    val haptics = LocalHapticFeedback.current
    val active = MusicContentColor
    val activePillBg = MusicContentColor.copy(alpha = 0.16f)
    val inactive = MusicContentColor.copy(alpha = 0.56f)
    val disabledTint = MusicContentColor.copy(alpha = 0.24f)
    val pillShape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val repeatActive = transport.repeatGlyph != MusicRepeatGlyph.OFF
        MusicSecondaryActionTile(
            icon = MusicPlayerIcons.Shuffle,
            contentDescription = stringResource(R.string.pm_aud_shuffle),
            active = transport.shuffleEnabled,
            enabled = true,
            activeTint = active,
            inactiveTint = inactive,
            disabledTint = disabledTint,
            activePillColor = activePillBg,
            pillShape = pillShape,
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onShuffleEnabledChange(!transport.shuffleEnabled)
            },
        )
        MusicSecondaryActionTile(
            icon = if (transport.repeatGlyph == MusicRepeatGlyph.ONE) {
                MusicPlayerIcons.RepeatOne
            } else {
                MusicPlayerIcons.Repeat
            },
            contentDescription = stringResource(R.string.pm_aud_repeat_mode),
            active = repeatActive,
            enabled = true,
            activeTint = active,
            inactiveTint = inactive,
            disabledTint = disabledTint,
            activePillColor = activePillBg,
            pillShape = pillShape,
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onPlayModeChange(resolveRepeatModeAfterToggle(mode))
            },
        )
        MusicSecondaryActionTile(
            icon = MusicPlayerIcons.Comments,
            contentDescription = stringResource(R.string.pm_aud_comments),
            active = false,
            enabled = onCommentsClick != null,
            activeTint = active,
            inactiveTint = inactive,
            disabledTint = disabledTint,
            activePillColor = activePillBg,
            pillShape = pillShape,
            onClick = onCommentsClick ?: {},
        )
        MusicSecondaryActionTile(
            icon = MusicPlayerIcons.Queue,
            contentDescription = stringResource(R.string.pm_aud_play_queue),
            active = isQueueActive,
            enabled = showQueue,
            activeTint = active,
            inactiveTint = inactive,
            disabledTint = disabledTint,
            activePillColor = activePillBg,
            pillShape = pillShape,
            onClick = onQueueClick,
        )
    }
}

@Composable
private fun MusicSecondaryActionTile(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    enabled: Boolean,
    activeTint: Color,
    inactiveTint: Color,
    disabledTint: Color,
    activePillColor: Color,
    pillShape: Shape,
    onClick: () -> Unit,
) {
    AppIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(48.dp)
            .appElasticPress(enabled = enabled),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .then(
                    if (active) Modifier.background(activePillColor, pillShape)
                    else Modifier
                ),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = when {
                    !enabled -> disabledTint
                    active -> activeTint
                    else -> inactiveTint
                },
                modifier = Modifier.size(21.dp),
            )
        }
    }
}

@Composable
internal fun MusicArtwork(
    coverUrl: String,
    bitmap: ImageBitmap?,
    modifier: Modifier,
    shape: Shape = CircleShape,
    rotate: Boolean = false,
    playbackSpeed: Float = 1f,
    coverStyle: MusicCoverStyle = MusicCoverStyle.APPLE_MUSIC_CARD,
    isPlaying: Boolean = false,
    reduceMotion: Boolean = false,
    isDarkEnvironment: Boolean = true,
    onClick: (() -> Unit)? = null,
    onScrubDeltaMs: ((Long) -> Unit)? = null,
) {
    val artworkShadowColor = MusicShadowColor
    val artworkBorderColor = resolveMusicGlassBorderColor(
        LocalMusicPlayerMaterial.current.backdropColor,
        isDarkEnvironment,
    )
    val artworkFallbackBrush = Brush.linearGradient(
        listOf(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.surface,
        )
    )
    if (shape == RectangleShape) {
        // PiP 模式：直接铺满画中画窗口
        Box(
            modifier = modifier
                .clip(shape)
                .background(
                    artworkFallbackBrush
                ),
            contentAlignment = Alignment.Center
        ) {
            when {
                bitmap != null -> androidx.compose.foundation.Image(
                    bitmap = bitmap,
                    contentDescription = stringResource(R.string.pm_aud_album_art),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                coverUrl.isNotBlank() -> PageAwareAsyncImage(
                    model = coverUrl,
                    contentDescription = stringResource(R.string.pm_aud_album_art),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                else -> AppIcon(
                    MusicPlayerIcons.LyricsNote,
                    contentDescription = null,
                    tint = MusicContentColor.copy(alpha = 0.78f),
                    modifier = Modifier.size(48.dp)
                )
            }
        }
    } else if (coverStyle == MusicCoverStyle.TURNTABLE) {
        val artworkGate = com.android.purebilibili.core.ui.rememberDecorativeAnimationGate()
        val seekHaptics = com.android.purebilibili.core.ui.rememberAppHapticFeedback(
            com.android.purebilibili.core.ui.AppHapticScene.PLAYER_SEEK
        )
        val density = androidx.compose.ui.platform.LocalDensity.current
        var isScrubbing by remember(coverUrl) { mutableStateOf(false) }
        var scrubDragDp by remember(coverUrl) { mutableFloatStateOf(0f) }
        var scrubDeltaMs by remember(coverUrl) { mutableLongStateOf(0L) }
        var lastScrubStep by remember(coverUrl) { mutableLongStateOf(0L) }
        val latestOnScrubDeltaMs by rememberUpdatedState(onScrubDeltaMs)

        val rotationDegrees = rememberMusicArtworkRotationDegrees(
            active = rotate && artworkGate.active && !isScrubbing,
            contentKey = coverUrl,
            playbackSpeed = playbackSpeed
        )
        val tonearmAngleState = animateFloatAsState(
            targetValue = resolveTurntableTonearmAngleDeg(
                isPlaying = isPlaying,
                isScrubbing = isScrubbing,
            ),
            animationSpec = if (reduceMotion) {
                snap()
            } else {
                spring(
                    dampingRatio = 0.78f,
                    stiffness = 260f,
                )
            },
            label = "turntable_tonearm_angle",
        )

        Box(
            modifier = modifier
                .then(artworkGate.modifier)
                .aspectRatio(1f),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize(0.92f)
                    .shadow(
                        elevation = if (isPlaying) 18.dp else 10.dp,
                        shape = CircleShape,
                        ambientColor = artworkShadowColor.copy(alpha = if (isDarkEnvironment) 0.55f else 0.20f),
                        spotColor = artworkShadowColor.copy(alpha = if (isDarkEnvironment) 0.65f else 0.25f)
                    )
                    .graphicsLayer {
                        val manualSpin = if (isScrubbing && !reduceMotion) scrubDragDp * 0.45f else 0f
                        rotationZ = rotationDegrees() + manualSpin
                    }
                    .clip(CircleShape)
                    .border(
                        width = 1.dp,
                        color = artworkBorderColor,
                        shape = CircleShape
                    )
                    .then(
                        if (onScrubDeltaMs != null) {
                            Modifier.pointerInput(coverUrl, density) {
                                detectHorizontalDragGestures(
                                    onDragStart = {
                                        isScrubbing = true
                                        scrubDragDp = 0f
                                        scrubDeltaMs = 0L
                                        lastScrubStep = 0L
                                    },
                                    onHorizontalDrag = { _, dragAmount ->
                                        val deltaDp = with(density) { dragAmount.toDp().value }
                                        scrubDragDp += deltaDp
                                        val nextDeltaMs = resolveTurntableScrubDeltaMs(scrubDragDp)
                                        scrubDeltaMs = nextDeltaMs
                                        resolveTurntableScrubTickStep(nextDeltaMs, lastScrubStep)?.let { step ->
                                            lastScrubStep = step
                                            seekHaptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    },
                                    onDragEnd = {
                                        val committed = scrubDeltaMs
                                        isScrubbing = false
                                        scrubDragDp = 0f
                                        scrubDeltaMs = 0L
                                        lastScrubStep = 0L
                                        if (kotlin.math.abs(committed) >= 1_000L) {
                                            latestOnScrubDeltaMs?.invoke(committed)
                                        }
                                    },
                                    onDragCancel = {
                                        isScrubbing = false
                                        scrubDragDp = 0f
                                        scrubDeltaMs = 0L
                                        lastScrubStep = 0L
                                    },
                                )
                            }
                        } else {
                            Modifier
                        }
                    )
                    .then(if (onClick != null) Modifier.appActionClickable(onClick = onClick) else Modifier),
                contentAlignment = Alignment.Center
            ) {
                when {
                    bitmap != null -> androidx.compose.foundation.Image(
                        bitmap = bitmap,
                        contentDescription = stringResource(R.string.pm_aud_album_art),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    coverUrl.isNotBlank() -> PageAwareAsyncImage(
                        model = coverUrl,
                        contentDescription = stringResource(R.string.pm_aud_album_art),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    else -> Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        AppIcon(
                            MusicPlayerIcons.LyricsNote,
                            contentDescription = null,
                            tint = MusicContentColor.copy(alpha = 0.78f),
                            modifier = Modifier.size(64.dp)
                        )
                    }
                }
                // 黑胶细微沟槽纹理与中心金属轴点
                androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                    val radius = size.minDimension / 2f
                    val grooveColor = Color.White.copy(alpha = if (isDarkEnvironment) 0.08f else 0.12f)
                    listOf(0.92f, 0.84f, 0.76f).forEach { ratio ->
                        drawCircle(
                            color = grooveColor,
                            radius = radius * ratio,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()),
                        )
                    }
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.42f),
                        radius = radius * 0.11f,
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.65f),
                        radius = radius * 0.045f,
                    )
                }
            }

            // 拟真唱针：播放时轻落唱片，暂停或轻搓唱片时柔和抬起
            androidx.compose.foundation.Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.86f, 0.12f)
                        rotationZ = tonearmAngleState.value
                    }
            ) {
                val pivot = androidx.compose.ui.geometry.Offset(size.width * 0.86f, size.height * 0.12f)
                val elbow = androidx.compose.ui.geometry.Offset(size.width * 0.78f, size.height * 0.44f)
                val stylus = androidx.compose.ui.geometry.Offset(size.width * 0.68f, size.height * 0.56f)
                val armColor = if (isDarkEnvironment) Color(0xFFE2E5EC) else Color(0xFF3E4452)
                drawLine(
                    color = Color.Black.copy(alpha = 0.25f),
                    start = pivot.copy(y = pivot.y + 3.dp.toPx()),
                    end = elbow.copy(y = elbow.y + 3.dp.toPx()),
                    strokeWidth = 4.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                )
                drawLine(
                    color = armColor,
                    start = pivot,
                    end = elbow,
                    strokeWidth = 3.2.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                )
                drawLine(
                    color = armColor,
                    start = elbow,
                    end = stylus,
                    strokeWidth = 2.6.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                )
                // 唱头
                drawCircle(
                    color = armColor,
                    radius = 4.5.dp.toPx(),
                    center = stylus,
                )
                // 顶部转轴底座
                drawCircle(
                    color = Color.Black.copy(alpha = 0.28f),
                    radius = 10.dp.toPx(),
                    center = pivot,
                )
                drawCircle(
                    color = armColor,
                    radius = 7.dp.toPx(),
                    center = pivot,
                )
                drawCircle(
                    color = Color.Black.copy(alpha = 0.45f),
                    radius = 2.5.dp.toPx(),
                    center = pivot,
                )
            }

            if (isScrubbing && kotlin.math.abs(scrubDeltaMs) >= 500L) {
                AppSurface(
                    shape = AppShapes.container(ContainerLevel.Chip),
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp),
                ) {
                    AppText(
                        text = formatTurntableScrubBadge(scrubDeltaMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
    } else {
        // Apple Music Style: 宽屏卡片（16:10，自适应视频比例）或经典方图（1:1）与氛围弥散阴影
        val isCard = coverStyle == MusicCoverStyle.APPLE_MUSIC_CARD
        val cardAspectRatio = if (isCard) (16f / 10f) else 1f
        val cornerRadius = if (isCard) APPLE_MUSIC_CARD_CORNER_RADIUS_DP.dp else APPLE_MUSIC_COVER_CORNER_RADIUS_DP.dp
        val cornerShape = RoundedCornerShape(cornerRadius)
        val playbackProgressState = animateFloatAsState(
            targetValue = if (isPlaying) 1f else 0f,
            animationSpec = if (reduceMotion) {
                snap()
            } else {
                spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = APPLE_MUSIC_COVER_MOTION_STIFFNESS,
                )
            },
            label = "music_artwork_playback_progress",
        )
        val playingScale = resolveAppleMusicCoverScale(isPlaying = true)
        val pausedScale = resolveAppleMusicCoverScale(isPlaying = false)
        val ambientShadowColor = artworkShadowColor.copy(alpha = if (isDarkEnvironment) 0.45f else 0.15f)
        val spotShadowColor = artworkShadowColor.copy(alpha = if (isDarkEnvironment) 0.55f else 0.20f)
        Box(
            modifier = modifier
                // Put the transform before the visual chrome so the artwork, rounded clip,
                // border and shadow settle as one card. A later graphicsLayer only scales the
                // image subtree and leaves the old-size frame behind while pausing.
                .aspectRatio(cardAspectRatio)
                .graphicsLayer {
                    val playbackProgress = playbackProgressState.value
                    val artworkScale = pausedScale + (playingScale - pausedScale) * playbackProgress
                    scaleX = artworkScale
                    scaleY = artworkScale
                    shadowElevation = resolveAppleMusicCoverShadowElevation(playbackProgress).dp.toPx()
                    this.shape = cornerShape
                    clip = true
                    this.ambientShadowColor = ambientShadowColor
                    this.spotShadowColor = spotShadowColor
                }
                .border(
                    width = 1.dp,
                    color = artworkBorderColor.copy(alpha = if (isDarkEnvironment) 0.20f else 0.14f),
                    shape = cornerShape
                )
                .background(
                    artworkFallbackBrush
                )
                .then(if (onClick != null) Modifier.appActionClickable(onClick = onClick) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            when {
                bitmap != null -> androidx.compose.foundation.Image(
                    bitmap = bitmap,
                    contentDescription = stringResource(R.string.pm_aud_album_art),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                coverUrl.isNotBlank() -> PageAwareAsyncImage(
                    model = coverUrl,
                    contentDescription = stringResource(R.string.pm_aud_album_art),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                else -> AppIcon(
                    MusicPlayerIcons.LyricsNote,
                    contentDescription = null,
                    tint = MusicContentColor.copy(alpha = 0.78f),
                    modifier = Modifier.size(if (isCard) 64.dp else 96.dp)
                )
            }
        }
    }
}

@Composable
private fun MusicProgress(
    state: MusicPlayerUiState,
    onSeek: (Long) -> Unit,
    glassEnabled: Boolean,
    glassTintColor: Color = Color.Unspecified,
    isDarkEnvironment: Boolean = true,
    miuixBackdrop: MiuixBackdrop? = null,
    liquidGlassTuning: LiquidGlassTuning = resolveLiquidGlassTuning(progress = 0.5f),
    modifier: Modifier = Modifier
) {
    val duration = state.durationMs.coerceAtLeast(1L)
    val currentPositionMs = LocalMusicPlaybackPositionState.current?.value ?: state.positionMs
    var draggedPosition by remember { mutableStateOf<Float?>(null) }
    val sliderValue = draggedPosition ?: currentPositionMs.coerceIn(0L, duration).toFloat()
    val onSliderChange: (Float) -> Unit = { draggedPosition = it }
    val onSliderChangeFinished = {
        draggedPosition?.let { onSeek(it.toLong()) }
        draggedPosition = null
    }
    val inactiveTrackColor = lerp(
        glassTintColor.takeOrElse { MaterialTheme.colorScheme.surface },
        AppContentColors.primaryText(),
        if (isDarkEnvironment) 0.34f else 0.22f,
    ).copy(alpha = if (isDarkEnvironment) 0.36f else 0.24f)
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            MusicWavySlider(
                value = sliderValue,
                onValueChange = onSliderChange,
                onValueChangeFinished = onSliderChangeFinished,
                valueRange = 0f..duration.toFloat(),
                wavy = false,
                capsuleStyle = true,
                activeColor = MusicContentColor.copy(alpha = if (draggedPosition != null) 0.96f else 0.82f),
                inactiveColor = inactiveTrackColor,
                thumbColor = MusicAccentColor,
                hapticStep = (duration.toFloat() * 0.05f).coerceAtLeast(1_000f),
                modifier = Modifier.height(48.dp),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val displayedPositionMs = draggedPosition?.toLong() ?: currentPositionMs
            val timeTextStyle = MaterialTheme.typography.labelSmall.withTabularNumbers()
            AppText(
                formatMusicTime(displayedPositionMs),
                color = MusicContentColor.copy(alpha = 0.85f),
                style = timeTextStyle
            )
            AppText(
                "-${formatMusicTime((state.durationMs - displayedPositionMs).coerceAtLeast(0L))}",
                color = MusicContentColor.copy(alpha = 0.85f),
                style = timeTextStyle
            )
        }
    }
}

/**
 * 音量滑条：沿用进度条同款波形组件，直接调节媒体音量；
 * 注册 ContentObserver 以跟随物理音量键同步。
 */
@Composable
private fun MusicVolumeSlider(
    glassTintColor: Color,
    isDarkEnvironment: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val audioManager = remember {
        context.getSystemService(android.content.Context.AUDIO_SERVICE)
            as? android.media.AudioManager
    }
    val maxVolume = remember(audioManager) {
        audioManager?.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
    }
    fun readVolume(): Float = audioManager
        ?.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
        ?.toFloat()?.div(maxVolume) ?: 0f

    var volume by remember(audioManager) { mutableFloatStateOf(readVolume()) }

    DisposableEffect(audioManager) {
        val observer = object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                volume = readVolume()
            }
        }
        context.contentResolver.registerContentObserver(
            android.provider.Settings.System.CONTENT_URI,
            true,
            observer
        )
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }

    val inactiveTrackColor = lerp(
        glassTintColor.takeOrElse { MaterialTheme.colorScheme.surface },
        AppContentColors.primaryText(),
        if (isDarkEnvironment) 0.34f else 0.22f,
    ).copy(alpha = if (isDarkEnvironment) 0.36f else 0.24f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(
            imageVector = MusicPlayerIcons.VolumeMin,
            contentDescription = stringResource(R.string.pm_aud_mute),
            tint = MusicContentColor.copy(alpha = 0.56f),
            modifier = Modifier.size(16.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(40.dp)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            MusicWavySlider(
                value = volume,
                onValueChange = { volume = it },
                onValueChangeFinished = {
                    audioManager?.setStreamVolume(
                        android.media.AudioManager.STREAM_MUSIC,
                        (volume * maxVolume).roundToInt(),
                        0
                    )
                },
                valueRange = 0f..1f,
                wavy = false,
                capsuleStyle = true,
                activeColor = MusicContentColor.copy(alpha = 0.82f),
                inactiveColor = inactiveTrackColor,
                thumbColor = MusicAccentColor,
                hapticStep = 1f / maxVolume.toFloat(),
                modifier = Modifier.height(40.dp)
            )
        }
        AppIcon(
            imageVector = MusicPlayerIcons.VolumeMax,
            contentDescription = stringResource(R.string.pm_aud_max_volume),
            tint = MusicContentColor.copy(alpha = 0.56f),
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun PlaybackControls(
    state: MusicPlayerUiState,
    onPlayPause: () -> Unit,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
    glassEnabled: Boolean,
    miuixBackdrop: MiuixBackdrop?,
    liquidGlassTuning: LiquidGlassTuning,
    modifier: Modifier = Modifier,
    playButtonSizeDp: Int = 72,
    skipButtonSizeDp: Int = 56,
    isDarkEnvironment: Boolean = true,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlaybackIconButton(
            icon = MusicPlayerIcons.Previous,
            description = stringResource(R.string.pm_aud_prev_track),
            enabled = state.queueControls.hasPrevious && onPrevious != null,
            onClick = onPrevious ?: {},
            sizeDp = skipButtonSizeDp
        )
        MusicPlayPauseButton(
            state = state,
            onPlayPause = onPlayPause,
            sizeDp = playButtonSizeDp,
            glassEnabled = glassEnabled,
            miuixBackdrop = miuixBackdrop,
            liquidGlassTuning = liquidGlassTuning,
            isDarkEnvironment = isDarkEnvironment,
        )
        PlaybackIconButton(
            icon = MusicPlayerIcons.Next,
            description = stringResource(R.string.pm_aud_next_track),
            enabled = state.queueControls.hasNext && onNext != null,
            onClick = onNext ?: {},
            sizeDp = skipButtonSizeDp
        )
    }
}

@Composable
private fun CoverLyricsPreviewHost(
    lyrics: LyricDocument?,
    fallbackPositionMs: Long,
    isPlaying: Boolean,
    playbackSpeed: Float,
    reduceMotion: Boolean,
    onOpenLyrics: (() -> Unit)?,
) {
    val previewContext = LocalContext.current
    val lyricsUiStyle by remember(previewContext) {
        SettingsManager.getMusicLyricsUiStyle(previewContext)
    }.collectAsStateWithLifecycle(
        initialValue = SettingsManager.MusicLyricsUiStyle.ARC
    )
    val positionState = LocalMusicPlaybackPositionState.current
    val pageVisible = com.android.purebilibili.core.ui.rememberVisualWorkActive()
    if ((lyricsUiStyle == SettingsManager.MusicLyricsUiStyle.IMMERSIVE ||
            lyricsUiStyle == SettingsManager.MusicLyricsUiStyle.ARC) &&
        lyrics != null
    ) {
        val halcyonLines = remember(lyrics) {
            mapToHalcyonLyrics(lyrics.lines)
        }
        val offsetMs = lyrics.offsetMs
        com.android.purebilibili.feature.audio.lyrics.halcyon.PlayerMiniLyrics(
            lines = halcyonLines,
            positionProvider = { (positionState?.value ?: fallbackPositionMs) - offsetMs },
            isPlaying = isPlaying,
            playbackSpeed = playbackSpeed,
            pageVisible = pageVisible,
            reduceMotion = reduceMotion,
            contentColor = MusicContentColor,
            showTranslation = true,
            onOpenLyrics = onOpenLyrics,
        )
    } else {
        PlayerLyricsPreview(
            lyrics = lyrics,
            positionMs = positionState?.value ?: fallbackPositionMs,
            onOpenLyrics = onOpenLyrics,
        )
    }
}

@Composable
private fun PlayerLyricsPreview(
    lyrics: LyricDocument?,
    positionMs: Long,
    onOpenLyrics: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val activeIndex = lyrics?.let { resolveActiveLyricIndex(it, positionMs) } ?: -1
    val lines = lyrics?.lines.orEmpty()
    val prevLine = if (activeIndex > 0 && activeIndex - 1 in lines.indices) lines[activeIndex - 1] else null
    val activeLine = if (activeIndex in lines.indices) lines[activeIndex] else null
    val nextLine1 = if (activeIndex + 1 in lines.indices) lines[activeIndex + 1] else null
    val nextLine2 = if (activeIndex + 2 in lines.indices) lines[activeIndex + 2] else null

    AppSurface(
        onClick = onOpenLyrics ?: {},
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (activeLine != null) {
                // 上一行（淡出弱化呈现）
                if (prevLine != null) {
                    AppText(
                        text = prevLine.text,
                        color = MusicContentColor.copy(alpha = 0.38f),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // 当前行（醒目高亮）
                AppText(
                    text = activeLine.text,
                    color = MusicAccentColor,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                // 翻译（若有）
                val (previewTranslation, _) = resolveDisplaySecondaryRows(
                    primaryText = activeLine.text,
                    translation = activeLine.translations.firstOrNull(),
                    romanization = activeLine.romanization,
                    showTranslation = true,
                )
                if (!previewTranslation.isNullOrBlank()) {
                    AppText(
                        text = previewTranslation,
                        color = MusicAccentColor.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // 下一行（预览）
                if (nextLine1 != null) {
                    AppText(
                        text = nextLine1.text,
                        color = MusicContentColor.copy(alpha = 0.58f),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // 再下一行（若无翻译且存在下下句，展示保持 3~4 行层次感）
                if (previewTranslation.isNullOrBlank() && nextLine2 != null) {
                    AppText(
                        text = nextLine2.text,
                        color = MusicContentColor.copy(alpha = 0.32f),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else if (lyrics != null && lines.isNotEmpty()) {
                val firstLine = lines.firstOrNull()
                val isPrelude = firstLine != null && positionMs < firstLine.startTimeMs
                val hint = stringResource(if (isPrelude) R.string.pm_aud_prelude else R.string.pm_aud_interlude)

                AppText(
                    text = hint,
                    color = MusicAccentColor.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )

                // 前奏时展示前 2~3 句歌词预览
                if (isPrelude) {
                    lines.take(3).forEachIndexed { idx, line ->
                        val alpha = when (idx) {
                            0 -> 0.65f
                            1 -> 0.45f
                            else -> 0.28f
                        }
                        AppText(
                            text = line.text,
                            color = MusicContentColor.copy(alpha = alpha),
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    AppIcon(
                        MusicPlayerIcons.LyricsNote,
                        contentDescription = null,
                        tint = MusicContentColor.copy(alpha = 0.72f),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    AppText(
                        text = stringResource(R.string.pm_aud_tap_full_lyrics),
                        color = MusicContentColor.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaybackIconButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
    sizeDp: Int = 56
) {
    val iconSizeDp = if (sizeDp <= 46) 24.dp else 30.dp
    AppIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(sizeDp.dp)
            .appElasticPress(enabled = enabled),
    ) {
        AppIcon(
            imageVector = icon,
            contentDescription = description,
            tint = MusicContentColor.copy(alpha = if (enabled) 0.94f else 0.28f),
            modifier = Modifier.size(iconSizeDp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LyricsPage(
    state: MusicPlayerUiState,
    glassEnabled: Boolean,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
    onLyricsOffsetChange: (Long) -> Unit,
    onLyricsRetry: () -> Unit,
    onOpenLyricsSearch: () -> Unit,
    blurEffectsEnabled: Boolean,
    reduceMotion: Boolean,
    glassTintColor: Color,
    liquidGlassTuning: LiquidGlassTuning,
    miuixBackdrop: MiuixBackdrop?,
    progressSeekRevision: Int,
    controlsVisible: Boolean,
    onControlsVisibleChange: (Boolean) -> Unit,
    showTranslations: Boolean = true,
    onToggleTranslations: () -> Unit = {},
    showBottomControls: Boolean = true,
    fullScreenLyrics: Boolean = false,
    embeddedLyricsPane: Boolean = false,
    playerLayout: MusicPlayerLayout = MusicPlayerLayout.COMPACT_PAGER,
    isDarkEnvironment: Boolean = true,
    hideArtwork: Boolean = false,
    lyricsUiStyle: SettingsManager.MusicLyricsUiStyle = SettingsManager.MusicLyricsUiStyle.ARC,
    pageVisible: Boolean = true,
    modifier: Modifier = Modifier
) {
    val pageActive = pageVisible &&
        com.android.purebilibili.feature.audio.lyrics.halcyon.LocalPlayerSurfaceActive.current &&
        com.android.purebilibili.core.ui.rememberVisualWorkActive()
    val document = state.lyrics
    val positionState = LocalMusicPlaybackPositionState.current
    val fallbackPositionMs by rememberUpdatedState(state.positionMs)
    val arcLyrics = lyricsUiStyle == SettingsManager.MusicLyricsUiStyle.ARC
    val immersiveLyrics = lyricsUiStyle == SettingsManager.MusicLyricsUiStyle.IMMERSIVE || arcLyrics
    val lyricsContext = LocalContext.current
    val lyricsSettingsScope = rememberCoroutineScope()
    val arcTiltIntensity by remember(lyricsContext) {
        com.android.purebilibili.core.store.AudioLyricsSettingsStore.observeArcTiltIntensity(lyricsContext)
    }.collectAsStateWithLifecycle(
        initialValue = com.android.purebilibili.core.store.ArcLyricsTiltIntensity.STANDARD
    )
    val arcCurveDirection by remember(lyricsContext) {
        com.android.purebilibili.core.store.AudioLyricsSettingsStore.observeArcCurveDirection(lyricsContext)
    }.collectAsStateWithLifecycle(
        initialValue = com.android.purebilibili.core.store.ArcLyricsCurveDirection.LEFT
    )
    val translationFontScale by remember(lyricsContext) {
        com.android.purebilibili.core.store.AudioLyricsSettingsStore.observeTranslationFontScale(lyricsContext)
    }.collectAsStateWithLifecycle(
        initialValue = com.android.purebilibili.core.store.LyricsTranslationFontScale.STANDARD
    )
    var stableCurrentIndex by remember(document) {
        val initialPos = positionState?.value ?: state.positionMs
        mutableIntStateOf(
            document?.let {
                resolveLastStartedLyricIndex(it.lines, initialPos - it.offsetMs)
            } ?: -1
        )
    }
    LaunchedEffect(document, positionState) {
        if (document == null) return@LaunchedEffect
        snapshotFlow { positionState?.value ?: fallbackPositionMs }.collect { posMs ->
            val nextIndex = resolveStableLyricIndex(
                lines = document.lines,
                positionMs = posMs - document.offsetMs,
                previousIndex = stableCurrentIndex,
            )
            if (nextIndex != stableCurrentIndex) {
                stableCurrentIndex = nextIndex
            }
        }
    }
    val currentIndex = stableCurrentIndex
    val lowBlurBudgetForced = com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced()
    val blurEnabled = resolveMusicLyricsBlurEnabled(
        sdkInt = Build.VERSION.SDK_INT,
        effectsEnabled = blurEffectsEnabled,
        reduceMotion = reduceMotion,
        lowBlurBudgetForced = lowBlurBudgetForced,
    )
    val listState = rememberLazyListState()
    val isLyricsDragged by listState.interactionSource.collectIsDraggedAsState()
    var showLyricsSettings by remember { mutableStateOf(false) }
    var isAutoFollowPaused by remember(document) { mutableStateOf(false) }
    fun seekToLyric(timeMs: Long) {
        val lyrics = document ?: return
        val positionMs = (timeMs + lyrics.offsetMs).coerceAtLeast(0L)
        isAutoFollowPaused = false
        onSeek(if (state.durationMs > 0L) positionMs.coerceAtMost(state.durationMs) else positionMs)
    }
    LaunchedEffect(progressSeekRevision) {
        if (progressSeekRevision > 0) {
            isAutoFollowPaused = false
        }
    }
    LaunchedEffect(isLyricsDragged) {
        if (isLyricsDragged) {
            isAutoFollowPaused = true
        }
    }
    LaunchedEffect(currentIndex, isAutoFollowPaused, reduceMotion, immersiveLyrics, pageActive) {
        // Immersive list owns its spring auto-follow; classic list uses this effect.
        if (pageActive && !immersiveLyrics && currentIndex >= 0 && !isAutoFollowPaused) {
            val focusOffset = resolveLyricFocusScrollOffsetPx(
                listState.layoutInfo.viewportSize.height
            )
            if (reduceMotion) {
                listState.scrollToItem(currentIndex, focusOffset)
            } else {
                listState.animateScrollToItem(currentIndex, focusOffset)
            }
        }
    }
    // Immersive lyrics follow Halcyon PlayerLyricsPage: one horizontal 28.dp inset and a
    // single 72/72 content pad inside AppleMusicLyricsView. Do not stack the classic
    // top/bottom chrome padding on top of that.
    // 全屏歌词（听视频紧凑分页）为真正的沉浸式：列表通到屏幕边缘，
    // 顶部/底部由渐变遮罩与悬浮控制负责可读性，这里不再额外缩进。
    val chromeTopPadding = when {
        embeddedLyricsPane -> 0.dp
        immersiveLyrics -> 0.dp
        fullScreenLyrics -> 0.dp
        showBottomControls -> 72.dp
        else -> 16.dp
    }
    val chromeBottomPadding = if (embeddedLyricsPane || immersiveLyrics || fullScreenLyrics) 0.dp else 16.dp
    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable { onControlsVisibleChange(!controlsVisible) }
            .padding(top = chromeTopPadding, bottom = chromeBottomPadding)
    ) {
        if (document == null || document.lines.isEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(MusicContentColor.copy(alpha = 0.09f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        imageVector = MusicPlayerIcons.LyricsBubble,
                        contentDescription = null,
                        tint = MusicContentColor.copy(alpha = 0.74f),
                        modifier = Modifier.size(26.dp),
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AppText(
                        text = when {
                            state.isLyricsSearching -> stringResource(R.string.pm_aud_lyrics_searching)
                            state.lyricsError != null -> stringResource(R.string.pm_aud_lyrics_load_failed)
                            else -> stringResource(R.string.pm_aud_lyrics_not_found)
                        },
                        color = MusicContentColor.copy(alpha = 0.90f),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (!state.isLyricsSearching) {
                        AppText(
                            text = stringResource(if (state.lyricsError != null) R.string.pm_aud_lyrics_retry_hint else R.string.pm_aud_lyrics_search_hint),
                            color = MusicContentColor.copy(alpha = 0.54f),
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassTextButton(
                        label = stringResource(R.string.pm_aud_rematch),
                        glassEnabled = glassEnabled,
                        miuixBackdrop = miuixBackdrop,
                        glassTintColor = glassTintColor,
                        isDarkEnvironment = isDarkEnvironment,
                        onClick = onLyricsRetry
                    )
                    GlassTextButton(
                        label = stringResource(R.string.pm_aud_manual_search),
                        glassEnabled = glassEnabled,
                        miuixBackdrop = miuixBackdrop,
                        glassTintColor = glassTintColor,
                        isDarkEnvironment = isDarkEnvironment,
                        onClick = onOpenLyricsSearch
                    )
                }
            }
        } else if (immersiveLyrics) {
            val halcyonLines = remember(document) {
                mapToHalcyonLyrics(document.lines)
            }
            val halcyonIndex by remember(halcyonLines, document.offsetMs, positionState) {
                derivedStateOf {
                    val lyricMs = (positionState?.value ?: fallbackPositionMs) - document.offsetMs
                    currentLyricIndexAt(
                        positionMs = lyricMs,
                        lyrics = halcyonLines,
                        suppressLeadingZero = true,
                    ).index.coerceIn(-1, (halcyonLines.size - 1).coerceAtLeast(0))
                }
            }
            val config = LocalConfiguration.current
            val arcProfile = remember(
                arcLyrics,
                playerLayout,
                config.screenWidthDp,
                config.screenHeightDp,
                fullScreenLyrics,
                embeddedLyricsPane,
                arcTiltIntensity,
                arcCurveDirection,
            ) {
                if (arcLyrics) {
                    com.android.purebilibili.feature.audio.lyrics.halcyon.resolveArcLyricViewportProfile(
                        layout = playerLayout,
                        widthDp = config.screenWidthDp,
                        heightDp = config.screenHeightDp,
                        fullScreenLyrics = fullScreenLyrics,
                        tiltScale = arcTiltIntensity.tiltScale,
                        curveDirection = arcCurveDirection,
                        embeddedLyricsPane = embeddedLyricsPane,
                    )
                } else {
                    null
                }
            }
            val applySystemBarInsets = if (embeddedLyricsPane) {
                false
            } else {
                arcProfile?.applySystemBarInsets
                    ?: (playerLayout != MusicPlayerLayout.TABLETOP && playerLayout != MusicPlayerLayout.COMPACT_LANDSCAPE)
            }
            androidx.compose.foundation.layout.Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (applySystemBarInsets) {
                            Modifier
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        } else {
                            Modifier
                        }
                    )
                    .then(
                        if (arcProfile != null) {
                            Modifier
                        } else {
                            Modifier.padding(horizontal = if (embeddedLyricsPane) 8.dp else 28.dp)
                        }
                    )
            ) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .then(if (arcLyrics) Modifier else Modifier.clipToBounds())
                        .playerLyricPerspective(
                            enabled = false,
                            angle = HALCYON_DEFAULT_PERSPECTIVE_ANGLE,
                            lyricTextAlign = if (fullScreenLyrics && !arcLyrics) {
                                com.android.purebilibili.feature.audio.lyrics.halcyon.PLAYER_LYRIC_ALIGN_CENTER
                            } else {
                                com.android.purebilibili.feature.audio.lyrics.halcyon.PLAYER_LYRIC_ALIGN_LEFT
                            },
                        )
                ) {
                    AppleMusicLyricsView(
                        lyrics = halcyonLines,
                        currentIndex = halcyonIndex,
                        positionProvider = { (positionState?.value ?: fallbackPositionMs) - document.offsetMs },
                        isPlaying = state.isPlaying,
                        playbackSpeed = state.playbackSpeed,
                        isPaused = !state.isPlaying,
                        pageVisible = pageActive,
                        showTranslation = showTranslations,
                        showPronunciation = false,
                        fontFamily = null,
                        fontWeight = androidx.compose.ui.text.font.FontWeight(
                            com.android.purebilibili.feature.audio.lyrics.halcyon.HalcyonLyricSettings.lyricFontWeight,
                        ),
                        fontScale = 1f,
                        secondaryFontScale = translationFontScale.scale,
                        primaryTextSizeSp = arcProfile?.primaryTextSizeSp
                            ?: com.android.purebilibili.feature.audio.lyrics.halcyon.HalcyonLyricSettings.primaryTextSizeSp,
                        secondaryTextSizeSp = arcProfile?.secondaryTextSizeSp
                            ?: com.android.purebilibili.feature.audio.lyrics.halcyon.HalcyonLyricSettings.secondaryTextSizeSp,
                        lyricTextAlign = if (fullScreenLyrics && !arcLyrics) {
                            com.android.purebilibili.feature.audio.lyrics.halcyon.PLAYER_LYRIC_ALIGN_CENTER
                        } else {
                            com.android.purebilibili.feature.audio.lyrics.halcyon.PLAYER_LYRIC_ALIGN_LEFT
                        },
                        contentColor = MusicContentColor,
                        wordLiftEnabled = true,
                        onLineClick = { line ->
                            seekToLyric(line.timeMs)
                        },
                        onLineLongClick = {},
                        topContentPadding = (arcProfile?.topContentPaddingDp ?: if (embeddedLyricsPane) 14 else 72).dp,
                        // 全屏歌词时底部让出紧凑 dock 的高度，当前行不被播放键压住
                        bottomContentPadding = (arcProfile?.bottomContentPaddingDp ?: if (embeddedLyricsPane) 28 else if (fullScreenLyrics) 200 else 72).dp,
                        startContentPadding = (arcProfile?.horizontalPaddingStartDp ?: 0).dp,
                        endContentPadding = (arcProfile?.horizontalPaddingEndDp ?: 0).dp,
                        lineSpacing = (arcProfile?.lineSpacingDp ?: if (embeddedLyricsPane) 18 else 25).dp,
                        nonCurrentLineBlurEnabled = blurEnabled,
                        focusOffsetRatio = arcProfile?.focusOffsetRatio ?: if (embeddedLyricsPane) 0.36f else if (fullScreenLyrics) 0.40f else 0.24f,
                        useFocusLeadingPadding = false,
                        arcPerspectiveEnabled = arcLyrics,
                        arcViewportProfile = arcProfile,
                        reduceMotion = reduceMotion,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        } else {
            val classicVisualPositionMs = remember { androidx.compose.runtime.mutableLongStateOf(fallbackPositionMs) }
            val classicSpeed = state.playbackSpeed.takeIf { it.isFinite() && it > 0f } ?: 1f
            val classicLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
            val classicWindowFocused = androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused
            val classicFrameActive = state.isPlaying && pageActive && !reduceMotion && classicWindowFocused
            LaunchedEffect(classicFrameActive, classicSpeed, document.offsetMs, positionState, classicLifecycleOwner) {
                var anchorRawMs = positionState?.value ?: fallbackPositionMs
                var anchorFrameNs = 0L
                classicVisualPositionMs.longValue = anchorRawMs - document.offsetMs
                if (!classicFrameActive) return@LaunchedEffect
                classicLifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
                    anchorRawMs = positionState?.value ?: fallbackPositionMs
                    anchorFrameNs = 0L
                    classicVisualPositionMs.longValue = anchorRawMs - document.offsetMs
                    while (true) {
                        androidx.compose.runtime.withFrameNanos { frameNs ->
                            val rawMs = positionState?.value ?: fallbackPositionMs
                            if (rawMs != anchorRawMs || anchorFrameNs == 0L) {
                                anchorRawMs = rawMs
                                anchorFrameNs = frameNs
                                classicVisualPositionMs.longValue = rawMs - document.offsetMs
                            } else {
                                val elapsedMs = ((frameNs - anchorFrameNs) / 1_000_000.0 * classicSpeed).toLong()
                                classicVisualPositionMs.longValue = anchorRawMs + elapsedMs - document.offsetMs
                            }
                        }
                    }
                }
            }
            val classicPositionProvider: () -> Long = remember(classicVisualPositionMs, positionState, document.offsetMs, classicFrameActive) {
                {
                    if (classicFrameActive) {
                        classicVisualPositionMs.longValue
                    } else {
                        (positionState?.value ?: fallbackPositionMs) - document.offsetMs
                    }
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = if (embeddedLyricsPane) {
                    androidx.compose.foundation.layout.PaddingValues(
                        start = 4.dp,
                        top = 16.dp,
                        end = 4.dp,
                        bottom = 36.dp,
                    )
                } else {
                    androidx.compose.foundation.layout.PaddingValues(
                        start = if (showBottomControls || fullScreenLyrics) 28.dp else 12.dp,
                        top = if (showBottomControls || fullScreenLyrics) 120.dp else 24.dp,
                        end = if (showBottomControls || fullScreenLyrics) 28.dp else 16.dp,
                        bottom = 260.dp
                    )
                },
                verticalArrangement = Arrangement.spacedBy(if (embeddedLyricsPane) 16.dp else 22.dp)
            ) {
                itemsIndexed(
                    items = document.lines,
                    key = { index, line -> "${line.startTimeMs}:$index" },
                    contentType = { _, _ -> "lyric_line" },
                ) { index, line ->
                    val isCurrent = index == currentIndex
                    LyricLineContent(
                        line = line,
                        isCurrent = isCurrent,
                        positionProvider = if (isCurrent) classicPositionProvider else null,
                        showTranslations = showTranslations,
                        focusStyle = resolveMusicLyricFocusStyle(index, currentIndex, blurEnabled),
                        reduceMotion = reduceMotion,
                        centerAligned = fullScreenLyrics,
                        onClick = {
                            seekToLyric(line.spans.firstOrNull()?.startTimeMs ?: line.startTimeMs)
                        }
                    )
                }
            }
        }

        if (showBottomControls) {
            AnimatedVisibility(
                visible = controlsVisible,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp),
                enter = if (reduceMotion) EnterTransition.None else fadeIn() + slideInVertically { it / 2 },
                exit = if (reduceMotion) ExitTransition.None else fadeOut() + slideOutVertically { it / 2 }
            ) {
                LyricsPrimaryControls(
                    state = state,
                    glassEnabled = glassEnabled,
                    miuixBackdrop = miuixBackdrop,
                    glassTintColor = glassTintColor,
                    liquidGlassTuning = liquidGlassTuning,
                    isDarkEnvironment = isDarkEnvironment,
                    onPlayPause = onPlayPause,
                    onSeek = onSeek,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onOpenSettings = { showLyricsSettings = true },
                    onHideControls = { onControlsVisibleChange(false) },
                    showProgress = !immersiveLyrics,
                )
            }
            // Halcyon immersive lyrics page has no progress bar.
            if (!controlsVisible && !immersiveLyrics) {
                LyricsImmersiveProgress(
                    state = state,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                )
            }
        } else if (isAutoFollowPaused) {
            // 译/搜索已上移至播放器顶栏（与返回/更多同行，保证对齐）；
            // 这里只保留手动拖动歌词后的「回到当前歌词」快捷入口。
            AnimatedVisibility(
                visible = controlsVisible,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .then(
                        if (fullScreenLyrics) {
                            Modifier
                                .statusBarsPadding()
                                .padding(start = 64.dp, top = 4.dp)
                        } else {
                            Modifier.padding(top = 56.dp, start = 20.dp)
                        }
                    ),
                enter = if (reduceMotion) EnterTransition.None else fadeIn() + slideInVertically { -it / 2 },
                exit = if (reduceMotion) ExitTransition.None else fadeOut() + slideOutVertically { -it / 2 }
            ) {
                GlassTextButton(
                    label = stringResource(R.string.pm_aud_back_to_current_lyric),
                    glassEnabled = glassEnabled,
                    miuixBackdrop = miuixBackdrop,
                    glassTintColor = glassTintColor,
                    isDarkEnvironment = isDarkEnvironment,
                    onClick = { isAutoFollowPaused = false }
                )
            }
        }
        if (showBottomControls && isAutoFollowPaused && controlsVisible) {
            GlassTextButton(
                label = stringResource(R.string.pm_aud_back_to_current_lyric),
                glassEnabled = glassEnabled,
                miuixBackdrop = miuixBackdrop,
                glassTintColor = glassTintColor,
                isDarkEnvironment = isDarkEnvironment,
                onClick = { isAutoFollowPaused = false },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp)
            )
        }
    }

    if (showLyricsSettings) {
        val sheetContentColor = AppContentColors.primaryText()
        val sheetSecondaryColor = AppContentColors.secondaryText()
        AppModalBottomSheet(
            onDismissRequest = { showLyricsSettings = false },
            containerColor = AppSurfaceTokens.surface(),
            contentColor = sheetContentColor
        ) {
            LyricsSettingsContent(
                showTranslations = showTranslations,
                lyricsOffsetMs = document?.offsetMs ?: 0L,
                sourceLabel = BiliSubtitleLyricsPolicy.resolveSourceLabel(document),
                arcTiltIntensity = if (arcLyrics) arcTiltIntensity else null,
                onArcTiltIntensityChange = { nextIntensity ->
                    lyricsSettingsScope.launch {
                        com.android.purebilibili.core.store.AudioLyricsSettingsStore.setArcTiltIntensity(
                            lyricsContext,
                            nextIntensity,
                        )
                    }
                },
                arcCurveDirection = if (arcLyrics) arcCurveDirection else null,
                onArcCurveDirectionChange = { nextDirection ->
                    lyricsSettingsScope.launch {
                        com.android.purebilibili.core.store.AudioLyricsSettingsStore.setArcCurveDirection(
                            lyricsContext,
                            nextDirection,
                        )
                    }
                },
                translationFontScale = if (immersiveLyrics && showTranslations) translationFontScale else null,
                onTranslationFontScaleChange = { nextScale ->
                    lyricsSettingsScope.launch {
                        com.android.purebilibili.core.store.AudioLyricsSettingsStore.setTranslationFontScale(
                            lyricsContext,
                            nextScale,
                        )
                    }
                },
                contentColor = sheetContentColor,
                secondaryColor = sheetSecondaryColor,
                onToggleTranslations = onToggleTranslations,
                onLyricsOffsetChange = onLyricsOffsetChange,
                onLyricsRetry = onLyricsRetry,
                onOpenLyricsSearch = {
                    showLyricsSettings = false
                    onOpenLyricsSearch()
                }
            )
        }
    }
}

@Composable
private fun LyricsPrimaryControls(
    state: MusicPlayerUiState,
    glassEnabled: Boolean,
    miuixBackdrop: MiuixBackdrop?,
    glassTintColor: Color,
    liquidGlassTuning: LiquidGlassTuning,
    isDarkEnvironment: Boolean = true,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
    onOpenSettings: () -> Unit,
    onHideControls: () -> Unit,
    showProgress: Boolean = true,
) {
    val chromeSpec = resolveMusicPlayerChromeSpec(
        uiStyle = LocalAppUiStyle.current,
        glassEnabled = glassEnabled
    )
    val panelColor = resolveMusicImmersivePanelColor(
        glassTintColor,
        MaterialTheme.colorScheme.surface,
    )
    val (themeOnLight, themeOnDark) = resolveMusicPlayerThemeContentColors()
    val panelContentColor = resolveMusicPlayerContentColor(
        backgroundColor = panelColor,
        onLightBackground = themeOnLight,
        onDarkBackground = themeOnDark,
    )
    val panelShape = AppShapes.borderedContainer(ContainerLevel.Card).withGlassCorners(glassEnabled)
    val panelMaterial = LocalMusicPlayerMaterial.current.copy(
        surfaceColor = panelColor,
        contentColor = panelContentColor,
    )
    AppSurface(
        modifier = Modifier
            .fillMaxWidth()
            .biliPaiFloatingDockShell(
                backdrop = miuixBackdrop,
                containerColor = panelColor,
                pressProgress = 0f,
                shape = panelShape,
                enabled = glassEnabled,
                blurEnabled = !glassEnabled,
                liquidGlassTuning = liquidGlassTuning,
            ),
        shape = panelShape,
        // color = Color.Transparent
        color = if (miuixBackdrop != null) Color.Transparent else panelColor,
        contentColor = panelContentColor,
        tonalElevation = if (
            chromeSpec.uiStyle == com.android.purebilibili.core.theme.AppUiStyle.MATERIAL3 &&
            miuixBackdrop == null
        ) {
            1.dp
        } else {
            0.dp
        }
    ) {
        CompositionLocalProvider(LocalMusicPlayerMaterial provides panelMaterial) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (showProgress) {
                    MusicProgress(
                        state = state,
                        onSeek = onSeek,
                        glassEnabled = glassEnabled,
                        glassTintColor = glassTintColor,
                        isDarkEnvironment = isDarkEnvironment,
                        miuixBackdrop = miuixBackdrop,
                        liquidGlassTuning = liquidGlassTuning,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PlaybackControls(
                        state = state,
                        onPlayPause = onPlayPause,
                        onPrevious = onPrevious,
                        onNext = onNext,
                        modifier = Modifier.weight(1f),
                        playButtonSizeDp = chromeSpec.playButtonSizeDp,
                        glassEnabled = glassEnabled,
                        miuixBackdrop = miuixBackdrop,
                        liquidGlassTuning = liquidGlassTuning,
                        skipButtonSizeDp = chromeSpec.skipButtonSizeDp,
                        isDarkEnvironment = isDarkEnvironment,
                    )
                    AppTextButton(onClick = onOpenSettings, modifier = Modifier.height(48.dp)) {
                        AppText(stringResource(R.string.pm_aud_lyrics_settings), color = MusicContentColor, style = MaterialTheme.typography.labelMedium)
                    }
                    AppTextButton(onClick = onHideControls, modifier = Modifier.height(48.dp)) {
                        AppText(stringResource(R.string.pm_aud_collapse), color = MusicContentColor, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun formatLyricsOffset(offsetMs: Long): String {
    if (offsetMs == 0L) return stringResource(R.string.pm_aud_offset_zero)
    val absoluteMs = kotlin.math.abs(offsetMs)
    val seconds = absoluteMs / 1_000L
    val hundredths = (absoluteMs % 1_000L) / 10L
    val sign = if (offsetMs > 0L) "+" else "-"
    return stringResource(R.string.pm_aud_offset_val, sign, seconds, hundredths.toString().padStart(2, '0'))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LyricsOffsetSettingsContent(
    offsetMs: Long,
    sourceLabel: String,
    onOffsetChange: (Long) -> Unit,
    subtitleLanguageOptions: List<Pair<String, String>> = emptyList(),
    videoSubtitlesEnabled: Boolean = true,
    onVideoSubtitlesEnabledChange: ((Boolean) -> Unit)? = null,
    selectedSubtitleTrackKey: String? = null,
    onSubtitleTrackSelected: (String) -> Unit = {},
    secondarySubtitleLanguageOptions: List<Pair<String, String>> = emptyList(),
    selectedSecondarySubtitleTrackKey: String? = null,
    onSecondarySubtitleTrackSelected: ((String) -> Unit)? = null,
    secondarySubtitleError: String? = null,
    showTranslations: Boolean,
    onToggleTranslations: () -> Unit,
    podcastCardSubtitleOverlayEnabled: Boolean = true,
    onTogglePodcastCardSubtitleOverlay: (() -> Unit)? = null,
) {
    val contentColor = AppContentColors.primaryText()
    val secondaryColor = AppContentColors.secondaryText()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 620.dp)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppText(
            text = stringResource(R.string.pm_aud_sub_lyrics_settings),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = contentColor,
        )
        if (onVideoSubtitlesEnabledChange != null) {
            AppTextButton(
                onClick = { onVideoSubtitlesEnabledChange(!videoSubtitlesEnabled) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                AppText(
                    text = stringResource(if (videoSubtitlesEnabled) R.string.pm_aud_vid_sub_on else R.string.pm_aud_vid_sub_off),
                    color = contentColor,
                )
            }
            AppText(stringResource(R.string.pm_aud_vid_sub_desc), color = secondaryColor)
        }
        if (onTogglePodcastCardSubtitleOverlay != null) {
            AppTextButton(
                onClick = onTogglePodcastCardSubtitleOverlay,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                AppText(
                    text = if (podcastCardSubtitleOverlayEnabled) "画面字幕浮层：开（点击关闭）" else "画面字幕浮层：关（点击开启）",
                    color = contentColor,
                )
            }
            AppText("仅控制封面 / 视频卡片上的单行字幕浮层，不影响右侧或全屏滚动字幕；并排显示歌词页时自动隐藏。", color = secondaryColor)
        }
        AppTextButton(
            onClick = onToggleTranslations,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            AppText(
                text = stringResource(if (showTranslations) R.string.pm_aud_extra_sub_on else R.string.pm_aud_extra_sub_off),
                color = contentColor,
            )
        }
        AppText(
            stringResource(if (onVideoSubtitlesEnabledChange != null) R.string.pm_aud_extra_sub_video_desc else R.string.pm_aud_extra_sub_lyrics_desc),
            color = secondaryColor,
        )
        var languagePicker by remember { mutableStateOf<Int?>(null) }
        AppTextButton(
            onClick = { languagePicker = 0 },
            enabled = subtitleLanguageOptions.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            val label = subtitleLanguageOptions.firstOrNull { it.first == selectedSubtitleTrackKey }?.second
            AppText(stringResource(R.string.pm_aud_primary_sub_lang, label ?: stringResource(R.string.pm_aud_no_sub_avail)), color = contentColor)
        }
        if (onSecondarySubtitleTrackSelected != null) {
            AppTextButton(
                onClick = { languagePicker = 1 },
                enabled = secondarySubtitleLanguageOptions.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                val label = secondarySubtitleLanguageOptions.firstOrNull { it.first == selectedSecondarySubtitleTrackKey }?.second
                AppText(stringResource(R.string.pm_aud_secondary_sub_lang, label ?: stringResource(R.string.pm_aud_no_extra_sub_avail)), color = contentColor)
            }
            secondarySubtitleError?.let { AppText(it, color = AppContentColors.error()) }
        }
        if (languagePicker != null) {
            val secondary = languagePicker == 1
            val options = if (secondary) secondarySubtitleLanguageOptions else subtitleLanguageOptions
            val selectedKey = if (secondary) selectedSecondarySubtitleTrackKey else selectedSubtitleTrackKey
            AppModalBottomSheet(
                onDismissRequest = { languagePicker = null },
                containerColor = AppSurfaceTokens.surface(),
                contentColor = contentColor,
            ) {
                Column(Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(16.dp)) {
                    AppText(stringResource(if (secondary) R.string.pm_aud_pick_secondary_sub else R.string.pm_aud_pick_primary_sub), style = MaterialTheme.typography.titleMedium)
                    options.forEach { (trackKey, label) ->
                        AppTextButton(
                            onClick = {
                                if (secondary) onSecondarySubtitleTrackSelected?.invoke(trackKey)
                                else onSubtitleTrackSelected(trackKey)
                                languagePicker = null
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            AppText(if (trackKey == selectedKey) "✓  $label" else label,
                                color = if (trackKey == selectedKey) AppContentColors.accent() else contentColor)
                        }
                    }
                }
            }
        }
        if (sourceLabel.isNotBlank()) {
            AppText(
                text = stringResource(R.string.pm_aud_current_source, sourceLabel),
                style = MaterialTheme.typography.bodyMedium,
                color = secondaryColor,
            )
        }
        AppText(
            text = formatLyricsOffset(offsetMs),
            style = MaterialTheme.typography.bodyMedium,
            color = secondaryColor,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppTextButton(
                onClick = { onOffsetChange(-250L) },
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                AppText(stringResource(R.string.pm_aud_shift_earlier), color = contentColor)
            }
            AppTextButton(
                onClick = { onOffsetChange(250L) },
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                AppText(stringResource(R.string.pm_aud_shift_later), color = contentColor)
            }
        }
        AppTextButton(
            onClick = { onOffsetChange(-offsetMs) },
            modifier = Modifier.height(48.dp),
        ) {
            AppText(stringResource(R.string.pm_aud_reset_offset), color = contentColor)
        }
    }
}

@Composable
private fun LyricsImmersiveProgress(
    state: MusicPlayerUiState,
    modifier: Modifier = Modifier
) {
    val duration = state.durationMs.coerceAtLeast(1L)
    val positionState = LocalMusicPlaybackPositionState.current
    AppLinearProgressIndicator(
        progress = {
            val pos = positionState?.value ?: state.positionMs
            pos.coerceIn(0L, duration).toFloat() / duration.toFloat()
        },
        modifier = modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(CircleShape),
        color = MusicContentColor.copy(alpha = 0.85f),
        trackColor = MusicContentColor.copy(alpha = 0.20f)
    )
}

@Composable
internal fun MusicPlayPauseButton(
    state: MusicPlayerUiState,
    onPlayPause: () -> Unit,
    sizeDp: Int,
    glassEnabled: Boolean,
    miuixBackdrop: MiuixBackdrop?,
    liquidGlassTuning: LiquidGlassTuning,
    isDarkEnvironment: Boolean,
    modifier: Modifier = Modifier,
) {
    val useLiquidGlass = glassEnabled && miuixBackdrop != null
    val elasticState = rememberAppElasticPressState(visualSize = sizeDp.dp)
    val playButtonBg = Color.White.copy(alpha = 0.94f)
    val playButtonFg = if (useLiquidGlass) MusicContentColor else Color(0xFF1C1B1F)
    val playButtonBorder = Color.Black.copy(alpha = 0.10f)
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .appElasticPress(state = elasticState, transformInBackdrop = useLiquidGlass)
            .then(if (useLiquidGlass) Modifier.biliPaiFloatingDockShell(
                backdrop = miuixBackdrop,
                interactionLayerBlock = elasticState.layerBlock,
                interactionState = elasticState,
                containerColor = resolveBiliPaiBottomBarContainerColor(
                    darkTheme = isDarkEnvironment,
                    liquidGlassTuning = liquidGlassTuning,
                ),
                pressProgress = 0f,
                shape = CircleShape,
                liquidGlassTuning = liquidGlassTuning,
            ) else Modifier.shadow(
                elevation = 10.dp,
                shape = CircleShape,
                // 阴影只画圆形轮廓，不额外裁剪按钮内容与拖拽反馈。
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.35f),
                spotColor = Color.Black.copy(alpha = 0.35f),
            )
            .drawBehind {
                val radius = size.minDimension / 2f
                drawCircle(color = playButtonBg, radius = radius)
                drawCircle(
                    color = playButtonBorder,
                    radius = radius - 0.8.dp.toPx(),
                    style = Stroke(width = 1.dp.toPx())
                )
            })
            .appActionClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onPlayPause,
            ),
        contentAlignment = Alignment.Center
    ) {
        if (state.isBuffering) {
            AppCircularProgressIndicator(
                color = playButtonFg,
                modifier = Modifier.size((sizeDp * 0.42f).dp)
            )
        } else {
            com.android.purebilibili.core.ui.components.AppMorphingPlayPauseIcon(
                isPlaying = state.isPlaying,
                contentDescription = stringResource(if (state.isPlaying) R.string.pm_aud_pause else R.string.pm_aud_play),
                tint = playButtonFg,
                modifier = Modifier.size((sizeDp * 0.46f).dp),
            )
        }
    }
}

@Composable
private fun LyricsSettingsContent(
    showTranslations: Boolean,
    lyricsOffsetMs: Long,
    sourceLabel: String = "",
    arcTiltIntensity: com.android.purebilibili.core.store.ArcLyricsTiltIntensity? = null,
    onArcTiltIntensityChange: (com.android.purebilibili.core.store.ArcLyricsTiltIntensity) -> Unit = {},
    arcCurveDirection: com.android.purebilibili.core.store.ArcLyricsCurveDirection? = null,
    onArcCurveDirectionChange: (com.android.purebilibili.core.store.ArcLyricsCurveDirection) -> Unit = {},
    translationFontScale: com.android.purebilibili.core.store.LyricsTranslationFontScale? = null,
    onTranslationFontScaleChange: (com.android.purebilibili.core.store.LyricsTranslationFontScale) -> Unit = {},
    contentColor: Color = AppContentColors.primaryText(),
    secondaryColor: Color = AppContentColors.secondaryText(),
    onToggleTranslations: () -> Unit,
    onLyricsOffsetChange: (Long) -> Unit,
    onLyricsRetry: () -> Unit,
    onOpenLyricsSearch: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AppText(
            stringResource(R.string.pm_aud_lyrics_settings),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = contentColor
        )
        if (sourceLabel.isNotBlank()) {
            AppText(
                stringResource(R.string.pm_aud_current_source, sourceLabel),
                color = secondaryColor,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        if (arcTiltIntensity != null) {
            AppText(
                stringResource(R.string.pm_aud_arc_tilt_cur, localizedAudioArcTiltLabel(arcTiltIntensity)),
                color = secondaryColor,
                style = MaterialTheme.typography.bodyMedium
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                com.android.purebilibili.core.store.ArcLyricsTiltIntensity.entries.forEach { option ->
                    val selected = option == arcTiltIntensity
                    AppSurface(
                        onClick = { onArcTiltIntensityChange(option) },
                        shape = AppShapes.container(ContainerLevel.Card),
                        color = if (selected) {
                            AppContentColors.accent()
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AppText(
                                text = localizedAudioArcTiltLabel(option),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) AppContentColors.onAccent() else secondaryColor
                            )
                        }
                    }
                }
            }
        }
        if (arcCurveDirection != null) {
            AppText(
                stringResource(R.string.pm_aud_arc_curve_cur, localizedAudioArcCurveLabel(arcCurveDirection)),
                color = secondaryColor,
                style = MaterialTheme.typography.bodyMedium
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                com.android.purebilibili.core.store.ArcLyricsCurveDirection.entries.forEach { option ->
                    val selected = option == arcCurveDirection
                    AppSurface(
                        onClick = { onArcCurveDirectionChange(option) },
                        shape = AppShapes.container(ContainerLevel.Card),
                        color = if (selected) {
                            AppContentColors.accent()
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AppText(
                                text = localizedAudioArcCurveLabel(option),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) AppContentColors.onAccent() else secondaryColor
                            )
                        }
                    }
                }
            }
        }
        MusicActionSheetItem(
            stringResource(if (showTranslations) R.string.pm_aud_hide_translations else R.string.pm_aud_show_translations),
            contentColor = contentColor,
            onClick = onToggleTranslations
        )
        if (translationFontScale != null) {
            AppText(
                stringResource(R.string.pm_aud_trans_scale_cur, localizedTranslationFontScaleLabel(translationFontScale)),
                color = secondaryColor,
                style = MaterialTheme.typography.bodyMedium
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                com.android.purebilibili.core.store.LyricsTranslationFontScale.entries.forEach { option ->
                    val selected = option == translationFontScale
                    AppSurface(
                        onClick = { onTranslationFontScaleChange(option) },
                        shape = AppShapes.container(ContainerLevel.Card),
                        color = if (selected) {
                            AppContentColors.accent()
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AppText(
                                text = localizedTranslationFontScaleLabel(option),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) AppContentColors.onAccent() else secondaryColor
                            )
                        }
                    }
                }
            }
        }
        AppText(
            stringResource(R.string.pm_aud_offset_cur, formatLyricsOffset(lyricsOffsetMs)),
            color = secondaryColor
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTextButton(onClick = { onLyricsOffsetChange(-250L) }, modifier = Modifier.height(48.dp)) {
                AppText(stringResource(R.string.pm_aud_lyrics_earlier), color = contentColor)
            }
            AppTextButton(onClick = { onLyricsOffsetChange(250L) }, modifier = Modifier.height(48.dp)) {
                AppText(stringResource(R.string.pm_aud_lyrics_later), color = contentColor)
            }
        }
        AppTextButton(onClick = { onLyricsOffsetChange(-lyricsOffsetMs) }, modifier = Modifier.height(48.dp)) {
            AppText(stringResource(R.string.pm_aud_lyrics_reset), color = contentColor)
        }
        MusicActionSheetItem(stringResource(R.string.pm_aud_rematch_lyrics), contentColor = contentColor, onClick = onLyricsRetry)
        MusicActionSheetItem(stringResource(R.string.pm_aud_manual_search), contentColor = contentColor, onClick = onOpenLyricsSearch)
    }
}

@Composable
private fun ClassicActiveLyricText(
    line: LyricLine,
    positionProvider: () -> Long,
    textStyle: androidx.compose.ui.text.TextStyle,
    fontWeight: FontWeight,
    lineHeight: androidx.compose.ui.unit.TextUnit,
    textAlign: TextAlign,
) {
    AppText(
        text = buildLyricText(line, isCurrent = true, positionMs = positionProvider(), contentColor = MusicContentColor),
        color = MusicContentColor,
        style = textStyle,
        fontWeight = fontWeight,
        lineHeight = lineHeight,
        textAlign = textAlign,
    )
}

@Composable
private fun LyricLineContent(
    line: LyricLine,
    isCurrent: Boolean,
    positionProvider: (() -> Long)?,
    showTranslations: Boolean,
    focusStyle: MusicLyricFocusStyle,
    reduceMotion: Boolean,
    immersive: Boolean = false,
    centerAligned: Boolean = false,
    onClick: () -> Unit
) {
    val transition = updateTransition(targetState = focusStyle, label = "lyric_focus")
    val blurRadius = transition.animateDp(
        transitionSpec = { if (reduceMotion) snap() else AppMotionTokens.standardSpec() },
        label = "lyric_blur"
    ) { it.blurRadiusDp.dp }
    val alpha = transition.animateFloat(
        transitionSpec = { if (reduceMotion) snap() else AppMotionTokens.standardSpec() },
        label = "lyric_alpha"
    ) { it.alphaPercent / 100f }
    val textStyle = when {
        immersive && isCurrent -> MaterialTheme.typography.headlineLarge
        immersive -> MaterialTheme.typography.titleMedium
        else -> MaterialTheme.typography.headlineSmall
    }
    val lineHeight = when {
        immersive && isCurrent -> 42.sp
        immersive -> 26.sp
        else -> 34.sp
    }
    val fontWeight = when {
        immersive && isCurrent -> FontWeight.Bold
        immersive -> FontWeight.Medium
        else -> FontWeight.Bold
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                this.alpha = alpha.value
                val blurDp = blurRadius.value
                renderEffect = if (blurDp > 0.dp) {
                    com.android.purebilibili.core.ui.transition.BlurRenderEffectCache
                        .resolveShared(blurDp.toPx(), unbounded = true)
                } else {
                    null
                }
            }
            .appActionClickable(onClick = onClick),
        horizontalAlignment = if (centerAligned) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        val textAlign = if (centerAligned) TextAlign.Center else TextAlign.Start
        if (isCurrent && positionProvider != null) {
            ClassicActiveLyricText(
                line = line,
                positionProvider = positionProvider,
                textStyle = textStyle,
                fontWeight = fontWeight,
                lineHeight = lineHeight,
                textAlign = textAlign,
            )
        } else {
            AppText(
                text = line.text,
                color = MusicContentColor,
                style = textStyle,
                fontWeight = fontWeight,
                lineHeight = lineHeight,
                textAlign = textAlign,
            )
        }
        val (displayTranslation, displayRomanization) = resolveDisplaySecondaryRows(
            primaryText = line.text,
            translation = line.translations.firstOrNull(),
            romanization = line.romanization,
            showTranslation = showTranslations,
        )
        displayTranslation?.let {
            AppText(
                text = it,
                color = MusicContentColor.copy(alpha = if (immersive) 0.64f else 0.72f),
                style = if (immersive) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = if (immersive) 4.dp else 5.dp),
                textAlign = if (centerAligned) TextAlign.Center else TextAlign.Start,
            )
        }
        displayRomanization?.let {
            AppText(
                text = it,
                color = MusicContentColor.copy(alpha = if (immersive) 0.48f else 0.58f),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 3.dp),
                textAlign = if (centerAligned) TextAlign.Center else TextAlign.Start,
            )
        }
    }
}

private fun buildLyricText(
    line: LyricLine,
    isCurrent: Boolean,
    positionMs: Long,
    contentColor: Color,
): AnnotatedString {
    if (!isCurrent) return AnnotatedString(line.text)
    return buildAnnotatedString {
        if (line.spans.isEmpty()) {
            val progress = resolveLineSweepProgress(line, positionMs)
            appendKaraokeFill(line.text, progress, contentColor)
        } else {
            line.spans.forEach { span ->
                val progress = resolveSpanHighlightProgress(span, positionMs)
                appendKaraokeFill(span.text, progress, contentColor)
            }
        }
    }
}

private fun AnnotatedString.Builder.appendKaraokeFill(
    text: String,
    progress: Float,
    contentColor: Color,
) {
    if (text.isEmpty()) return
    text.forEachIndexed { index, char ->
        val alpha = resolveCharHighlightAlpha(
            charIndex = index,
            charCount = text.length,
            progress = progress,
        )
        pushStyle(SpanStyle(color = contentColor.copy(alpha = alpha)))
        append(char)
        pop()
    }
}

@Composable
private fun MusicTopBar(
    glassEnabled: Boolean,
    miuixBackdrop: MiuixBackdrop?,
    liquidGlassTuning: LiquidGlassTuning,
    glassTintColor: Color = Color.Unspecified,
    isDarkEnvironment: Boolean = true,
    onBack: () -> Unit,
    onMore: () -> Unit,
    actionsPopup: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onToggleLayout: (() -> Unit)? = null,
    layoutActionLabel: String? = null,
    leadingActions: (@Composable () -> Unit)? = null,
    centerContent: (@Composable () -> Unit)? = null,
) {
    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MusicBackButton(
                onClick = onBack,
                glassEnabled = glassEnabled,
                miuixBackdrop = miuixBackdrop,
                liquidGlassTuning = liquidGlassTuning,
                glassTintColor = glassTintColor,
                isDarkEnvironment = isDarkEnvironment,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (leadingActions != null) {
                    leadingActions()
                }
                if (onToggleLayout != null) {
                    GlassIconButton(
                        icon = MusicPlayerIcons.Queue,
                        description = layoutActionLabel ?: stringResource(R.string.pm_aud_switch_layout),
                        glassEnabled = glassEnabled,
                        miuixBackdrop = miuixBackdrop,
                        liquidGlassTuning = liquidGlassTuning,
                        glassTintColor = glassTintColor,
                        isDarkEnvironment = isDarkEnvironment,
                        onClick = onToggleLayout
                    )
                }
                com.android.purebilibili.core.ui.components.AppGlassMenuAnchor(onOpen = onMore) {
                    GlassIconButton(
                        icon = MusicPlayerIcons.More,
                        description = stringResource(R.string.pm_aud_more_actions),
                        glassEnabled = glassEnabled,
                        miuixBackdrop = miuixBackdrop,
                        liquidGlassTuning = liquidGlassTuning,
                        glassTintColor = glassTintColor,
                        isDarkEnvironment = isDarkEnvironment,
                        onClick = onMore
                    )
                    CompositionLocalProvider(
                        com.android.purebilibili.core.ui.components.LocalAppGlassMenuBackdrop provides
                            (miuixBackdrop.takeIf { glassEnabled } ?: com.android.purebilibili.core.ui.components.LocalAppGlassMenuBackdrop.current),
                    ) { actionsPopup() }
                }
            }
        }
        if (centerContent != null) {
            Box(
                modifier = Modifier.align(Alignment.Center),
                contentAlignment = Alignment.Center,
            ) {
                centerContent()
            }
        }
    }
}

@Composable
internal fun MusicBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glassEnabled: Boolean = false,
    miuixBackdrop: MiuixBackdrop? = null,
    liquidGlassTuning: LiquidGlassTuning = resolveLiquidGlassTuning(progress = 0.5f),
    glassTintColor: Color = Color.Unspecified,
    isDarkEnvironment: Boolean = true,
    iconTint: Color = Color.Unspecified,
) {
    GlassIconButton(
        icon = rememberAppBackIcon(),
        description = stringResource(R.string.common_back),
        glassEnabled = glassEnabled,
        miuixBackdrop = miuixBackdrop,
        liquidGlassTuning = liquidGlassTuning,
        glassTintColor = glassTintColor,
        isDarkEnvironment = isDarkEnvironment,
        iconTint = iconTint,
        modifier = modifier,
        onClick = onClick,
    )
}

@Composable
private fun GlassIconButton(
    icon: ImageVector,
    description: String,
    glassEnabled: Boolean,
    miuixBackdrop: MiuixBackdrop?,
    liquidGlassTuning: LiquidGlassTuning,
    glassTintColor: Color = Color.Unspecified,
    isDarkEnvironment: Boolean = true,
    iconTint: Color = Color.Unspecified,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val elasticState = rememberAppElasticPressState(visualSize = 48.dp)
    val useLiquidGlass = glassEnabled && miuixBackdrop != null
    val resolvedIconTint = if (iconTint != Color.Unspecified) iconTint else MusicContentColor
    // This control owns its backdrop and press transform; native chrome must stay transparent.
    CompositionLocalProvider(
        LocalAppTopBarIconDecorationEnabled provides false,
    ) {
        AppIconButton(
            onClick = onClick,
            colors = AppIconButtonDefaults.colors(
                containerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
            ),
            modifier = modifier
                .size(48.dp)
                .appElasticPress(state = elasticState, transformInBackdrop = useLiquidGlass)
                .biliPaiFloatingDockShell(
                    backdrop = miuixBackdrop,
                    interactionLayerBlock = elasticState.layerBlock.takeIf { useLiquidGlass },
                    interactionState = elasticState.takeIf { useLiquidGlass },
                    containerColor = if (useLiquidGlass) {
                        resolveBiliPaiBottomBarContainerColor(
                            darkTheme = isDarkEnvironment,
                            liquidGlassTuning = liquidGlassTuning,
                        )
                    } else resolveMusicGlassContainerColor(glassTintColor, isDarkEnvironment),
                    pressProgress = 0f,
                    shape = CircleShape,
                    enabled = glassEnabled,
                    blurEnabled = !glassEnabled,
                    liquidGlassTuning = liquidGlassTuning,
                )
                .then(if (useLiquidGlass) Modifier else Modifier.border(
                    width = 0.5.dp,
                    color = resolveMusicGlassBorderColor(glassTintColor, isDarkEnvironment),
                    shape = CircleShape
                ))
        ) {
            AppIcon(
                icon,
                contentDescription = description,
                tint = resolvedIconTint,
            )
        }
    }
}

internal fun resolveMusicGlassTextButtonContainerColor(
    useLiquidGlass: Boolean,
    isSelected: Boolean,
    isDarkEnvironment: Boolean,
    accentColor: Color,
    unselectedFallbackColor: Color,
    liquidGlassTuning: LiquidGlassTuning,
): Color = when {
    // biliPaiFloatingDockShell 会用 surfaceAlpha 覆盖传入 alpha；液态玻璃下统一沿用深/浅色底，
    // 避免白色 accentColor 把「返回播放」等胶囊染成浅灰白玻璃。
    useLiquidGlass -> resolveBiliPaiBottomBarContainerColor(
        darkTheme = isDarkEnvironment,
        liquidGlassTuning = liquidGlassTuning,
    )
    isSelected -> accentColor.copy(alpha = 0.26f)
    else -> unselectedFallbackColor
}

@Composable
private fun GlassTextButton(
    label: String,
    glassEnabled: Boolean,
    miuixBackdrop: MiuixBackdrop?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    glassTintColor: Color = Color.Unspecified,
    isDarkEnvironment: Boolean = true,
    liquidGlassTuning: LiquidGlassTuning = resolveLiquidGlassTuning(progress = 0.5f),
) {
    val elasticState = rememberAppElasticPressState()
    val useLiquidGlass = glassEnabled && miuixBackdrop != null
    val shape = CircleShape.withGlassCorners(glassEnabled)
    val containerColor = resolveMusicGlassTextButtonContainerColor(
        useLiquidGlass = useLiquidGlass,
        isSelected = isSelected,
        isDarkEnvironment = isDarkEnvironment,
        accentColor = MusicAccentColor,
        unselectedFallbackColor = resolveMusicGlassContainerColor(glassTintColor, isDarkEnvironment),
        liquidGlassTuning = liquidGlassTuning,
    )
    val borderColor = if (isSelected) {
        MusicAccentColor.copy(alpha = 0.40f)
    } else {
        resolveMusicGlassBorderColor(glassTintColor, isDarkEnvironment)
    }
    val textColor = if (isSelected) {
        MusicAccentColor
    } else {
        MusicContentColor
    }
    Box(
        modifier = modifier
            .height(48.dp)
            .widthIn(min = 48.dp)
            .appElasticPress(state = elasticState, transformInBackdrop = useLiquidGlass)
            .biliPaiFloatingDockShell(
                backdrop = miuixBackdrop,
                interactionLayerBlock = elasticState.layerBlock.takeIf { useLiquidGlass },
                interactionState = elasticState.takeIf { useLiquidGlass },
                containerColor = containerColor,
                pressProgress = 0f,
                shape = shape,
                enabled = glassEnabled,
                blurEnabled = !glassEnabled,
                liquidGlassTuning = liquidGlassTuning,
            )
            .then(
                if (!useLiquidGlass || isSelected) {
                    Modifier.border(0.8.dp, borderColor, shape)
                } else {
                    Modifier
                }
            )
            .appActionClickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        AppText(
            label,
            color = textColor,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

/** 紧凑 dock 内的封面/歌词切换小胶囊（非液态玻璃模式）。 */
@Composable
private fun MusicDockPagePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(36.dp)
            .appElasticPress()
            .clip(CircleShape)
            .background(
                if (selected) {
                    MusicAccentColor.copy(alpha = 0.26f)
                } else {
                    Color.White.copy(alpha = 0.08f)
                }
            )
            .then(
                if (selected) {
                    Modifier.border(
                        width = 0.8.dp,
                        color = MusicAccentColor.copy(alpha = 0.40f),
                        shape = CircleShape
                    )
                } else {
                    Modifier
                }
            )
            .appActionClickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        AppText(
            label,
            color = if (selected) MusicAccentColor else MusicContentColor.copy(alpha = 0.78f),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun TabletopPlayerLayout(
    coverStyle: MusicCoverStyle,
    state: MusicPlayerUiState,
    queue: List<MusicQueueItemUi>,
    currentIndex: Int,
    artworkBitmap: ImageBitmap?,
    glassEnabled: Boolean,
    reduceMotion: Boolean,
    lyricsBlurEffectsEnabled: Boolean,
    backgroundColor: Color,
    musicBackdrop: MiuixBackdrop?,
    liquidGlassTuning: LiquidGlassTuning,
    progressSeekRevision: Int,
    isLiked: Boolean,
    isLikeStatusKnown: Boolean = true,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
    onQueueItemSelected: (Int) -> Unit,
    onLikeClick: (() -> Unit)?,
    onToggleCoverStyle: () -> Unit,
    onLyricsOffsetChange: (Long) -> Unit,
    onLyricsRetry: () -> Unit,
    onOpenLyricsSearch: () -> Unit,
    availableWidthDp: Int,
    hingeStartDp: Int? = null,
    hingeEndDp: Int? = null,
    isDarkEnvironment: Boolean = true,
    hideArtwork: Boolean = false,
    lyricsUiStyle: SettingsManager.MusicLyricsUiStyle = SettingsManager.MusicLyricsUiStyle.ARC,
    showTranslations: Boolean = true,
    onToggleTranslations: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tabletopDensity = LocalDensity.current
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(top = 40.dp, bottom = 4.dp)
    ) {
        val contentHeightDp = maxHeight.value.roundToInt()
        val topChromeOffsetDp = with(tabletopDensity) {
            WindowInsets.statusBars.getTop(this).toDp().value.roundToInt()
        } + 40
        val paneSizes = resolveMusicTabletopPaneSizes(
            availableHeightDp = contentHeightDp,
            hingeStartDp = hingeStartDp?.minus(topChromeOffsetDp),
            hingeEndDp = hingeEndDp?.minus(topChromeOffsetDp),
        )
        val upperHeight by animateDpAsState(
            targetValue = paneSizes.upperHeightDp.dp,
            animationSpec = if (reduceMotion) snap() else softLandingSpring(),
            label = "music_tabletop_upper_height",
        )
        val hingeGap by animateDpAsState(
            targetValue = paneSizes.hingeGapDp.dp,
            animationSpec = if (reduceMotion) snap() else softLandingSpring(),
            label = "music_tabletop_hinge_gap",
        )
        val lowerHeight by animateDpAsState(
            targetValue = paneSizes.lowerHeightDp.dp,
            animationSpec = if (reduceMotion) snap() else softLandingSpring(),
            label = "music_tabletop_lower_height",
        )
        LookaheadScope {
        val tabletopPaneBoundsModifier: Modifier = if (reduceMotion) {
            Modifier
        } else {
            Modifier.animateBounds(
                lookaheadScope = this@LookaheadScope,
                boundsTransform = { _, _ -> softLandingSpring() },
            )
        }
        val safeUpperHeight = upperHeight.coerceAtLeast(0.dp)
        val safeHingeGap = hingeGap.coerceAtLeast(0.dp)
        val safeLowerHeight = lowerHeight.coerceAtLeast(0.dp)
        Column(modifier = Modifier.fillMaxSize()) {
        // 上半部分（观赏区）：左侧封面 + 右侧滚动歌词
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(safeUpperHeight)
                .then(tabletopPaneBoundsModifier)
                .foldableHingePaneParallax(
                    side = FoldableHingePaneSide.Top,
                    enabled = !reduceMotion,
                    hingeOrientation = com.android.purebilibili.core.util.AppHingeOrientation.Horizontal,
                )
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!hideArtwork) {
            // 封面在独立左栏内居中，与歌词保留稳定间距。
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                val artworkSize = minOf(
                    (((availableWidthDp - 68) / 2) * 0.88f).toInt().coerceAtLeast(0),
                    (paneSizes.upperHeightDp - 24).coerceAtLeast(0),
                    340
                ).coerceAtLeast(0)
                val animatedArtworkWidth by animateDpAsState(
                    targetValue = artworkSize.dp,
                    animationSpec = if (reduceMotion) snap() else softLandingSpring(),
                    label = "music_tabletop_artwork_width",
                )

                MusicArtwork(
                    coverUrl = state.coverUrl,
                    bitmap = artworkBitmap,
                    isPlaying = state.isPlaying,
                    rotate = state.isPlaying && !reduceMotion,
                    playbackSpeed = state.playbackSpeed,
                    coverStyle = coverStyle,
                    reduceMotion = reduceMotion,
                    shape = CircleShape,
                    isDarkEnvironment = isDarkEnvironment,
                    onClick = onToggleCoverStyle,
                    modifier = Modifier.width(animatedArtworkWidth.coerceAtLeast(0.dp))
                )
            }
            }

            // 右侧歌词
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                LyricsPage(
                    state = state,
                    glassEnabled = glassEnabled,
                    onPlayPause = onPlayPause,
                    onSeek = onSeek,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onLyricsOffsetChange = onLyricsOffsetChange,
                    onLyricsRetry = onLyricsRetry,
                    onOpenLyricsSearch = onOpenLyricsSearch,
                    blurEffectsEnabled = lyricsBlurEffectsEnabled,
                    reduceMotion = reduceMotion,
                    glassTintColor = backgroundColor,
                    isDarkEnvironment = isDarkEnvironment,
                    liquidGlassTuning = liquidGlassTuning,
                    miuixBackdrop = musicBackdrop,
                    progressSeekRevision = progressSeekRevision,
                    controlsVisible = false,
                    onControlsVisibleChange = {},
                    showBottomControls = false,
                    embeddedLyricsPane = hideArtwork,
                    playerLayout = MusicPlayerLayout.TABLETOP,
                    lyricsUiStyle = lyricsUiStyle,
                    showTranslations = showTranslations,
                    onToggleTranslations = onToggleTranslations,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (safeHingeGap > 0.dp) {
            Spacer(Modifier.height(safeHingeGap))
        }

        // 下半部分：同宽进度与控制区，下方展开唱片架。
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(safeLowerHeight)
                .then(tabletopPaneBoundsModifier)
                .foldableHingePaneParallax(
                    side = FoldableHingePaneSide.Bottom,
                    enabled = !reduceMotion,
                    hingeOrientation = com.android.purebilibili.core.util.AppHingeOrientation.Horizontal,
                ),
            contentAlignment = Alignment.Center
        ) {
            val cardSizeDp = minOf(
                (availableWidthDp * 0.24f).toInt(),
                215
            ).coerceAtLeast(0)

            Music3DCoverFlow(
                queue = queue,
                currentIndex = currentIndex,
                isPlaying = state.isPlaying,
                onItemClick = onQueueItemSelected,
                onPlayPause = onPlayPause,
                onPrevious = onPrevious,
                onNext = onNext,
                isLiked = isLiked,
                isLikeStatusKnown = isLikeStatusKnown,
                onLikeClick = onLikeClick,
                cardSizeDp = cardSizeDp,
                // 让细进度轨道接近截图中的内容宽度，同时给左右保留呼吸空间。
                controlsWidthDp = (availableWidthDp * 0.80f).toInt().coerceIn(320, 920),
                showTransportControls = true,
                shelfBelowControls = true,
                progressContent = {
                    MusicProgress(
                        state = state,
                        onSeek = onSeek,
                glassEnabled = glassEnabled,
                        glassTintColor = backgroundColor,
                        isDarkEnvironment = isDarkEnvironment,
                        miuixBackdrop = musicBackdrop,
                        liquidGlassTuning = liquidGlassTuning,
                    )
                },
                glassEnabled = glassEnabled,
                miuixBackdrop = musicBackdrop,
                liquidGlassTuning = liquidGlassTuning,
                glassTintColor = backgroundColor,
                isDarkEnvironment = isDarkEnvironment,
                reduceMotion = reduceMotion,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 6.dp)
            )
        }
        }
        }
    }
}

@Composable
private fun ExpandedQueuePane(
    queue: List<MusicQueueItemUi>,
    currentIndex: Int,
    onItemClick: (Int) -> Unit,
    onClose: () -> Unit,
    glassEnabled: Boolean,
    reduceMotion: Boolean,
    miuixBackdrop: MiuixBackdrop?,
    glassTintColor: Color,
    isDarkEnvironment: Boolean = true,
    liquidGlassTuning: LiquidGlassTuning,
    isPlaying: Boolean = false,
    onPlayPause: () -> Unit = {},
    onPrevious: (() -> Unit)? = null,
    onNext: (() -> Unit)? = null,
    isLiked: Boolean = false,
    isLikeStatusKnown: Boolean = true,
    onLikeClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var isCoverFlowView by remember { mutableStateOf(true) }
    val queueListState = rememberLazyListState(
        initialFirstVisibleItemIndex = resolveMusicQueueInitialScrollIndex(
            queueSize = queue.size,
            currentIndex = currentIndex,
        )
    )
    LaunchedEffect(isCoverFlowView) {
        if (!isCoverFlowView && queue.isNotEmpty()) {
            queueListState.scrollToItem(
                resolveMusicQueueInitialScrollIndex(
                    queueSize = queue.size,
                    currentIndex = currentIndex,
                )
            )
        }
    }
    val panelShape = AppShapes.borderedContainer(ContainerLevel.Card).withGlassCorners(glassEnabled)
    val panelColor = resolveMusicImmersivePanelColor(
        glassTintColor,
        MaterialTheme.colorScheme.surface,
    )
    AppSurface(
        shape = panelShape,
        color = if (miuixBackdrop != null) Color.Transparent else panelColor,
        contentColor = MusicContentColor,
        border = BorderStroke(1.dp, resolveMusicGlassBorderColor(glassTintColor, isDarkEnvironment)),
        modifier = modifier
            .fillMaxSize()
            .biliPaiFloatingDockShell(
                backdrop = miuixBackdrop,
                containerColor = panelColor,
                pressProgress = 0f,
                shape = panelShape,
                enabled = glassEnabled,
                blurEnabled = !glassEnabled,
                liquidGlassTuning = liquidGlassTuning
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppText(
                        text = if (queue.isNotEmpty()) stringResource(R.string.pm_aud_queue_count, queue.size) else stringResource(R.string.pm_aud_queue),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MusicContentColor
                    )
                    if (queue.isNotEmpty()) {
                        GlassTextButton(
                            label = stringResource(if (isCoverFlowView) R.string.pm_aud_cover_flow_3d else R.string.pm_aud_list_label),
                            isSelected = true,
                            glassEnabled = glassEnabled,
                            miuixBackdrop = miuixBackdrop,
                            glassTintColor = glassTintColor,
                            isDarkEnvironment = isDarkEnvironment,
                            onClick = { isCoverFlowView = !isCoverFlowView }
                        )
                    }
                }
                GlassTextButton(
                    label = stringResource(R.string.pm_aud_back_to_lyrics),
                    glassEnabled = glassEnabled,
                    miuixBackdrop = miuixBackdrop,
                    glassTintColor = glassTintColor,
                    isDarkEnvironment = isDarkEnvironment,
                    onClick = onClose
                )
            }
            if (queue.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    AppText(
                        text = stringResource(R.string.pm_aud_queue_empty),
                        color = MusicContentColor.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            } else if (isCoverFlowView) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 6.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    val availableWidth = maxWidth
                    val availableHeight = maxHeight
                    val adaptiveCardSizeDp = minOf(
                        (availableWidth.value * 0.52f).toInt(),
                        (availableHeight.value * 0.46f).toInt(),
                        230
                    ).coerceAtLeast(165)

                    Music3DCoverFlow(
                        queue = queue,
                        currentIndex = currentIndex,
                        isPlaying = isPlaying,
                        onItemClick = onItemClick,
                        onPlayPause = onPlayPause,
                        onPrevious = onPrevious,
                        onNext = onNext,
                        isLiked = isLiked,
                        isLikeStatusKnown = isLikeStatusKnown,
                        onLikeClick = onLikeClick,
                        cardSizeDp = adaptiveCardSizeDp,
                        showTransportControls = false,
                        glassEnabled = glassEnabled,
                        miuixBackdrop = miuixBackdrop,
                        liquidGlassTuning = liquidGlassTuning,
                        glassTintColor = glassTintColor,
                        isDarkEnvironment = isDarkEnvironment,
                        reduceMotion = reduceMotion,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                LazyColumn(
                    state = queueListState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    itemsIndexed(
                        items = queue,
                        key = { _, item -> item.stableId },
                        contentType = { _, _ -> "queue_item" },
                    ) { index, item ->
                        val isPlayingItem = index == currentIndex
                        val sizedCoverUrl = remember(item.coverUrl) {
                            com.android.purebilibili.core.util.FormatUtils.buildSizedImageUrl(
                                item.coverUrl,
                                width = 160,
                                height = 160,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isPlayingItem) MusicAccentColor.copy(alpha = 0.16f) else Color.Transparent
                                )
                                .appActionClickable { onItemClick(index) }
                                .padding(
                                    start = if (item.isSubItem) 32.dp else 14.dp,
                                    end = 14.dp,
                                    top = if (item.isSubItem) 8.dp else 10.dp,
                                    bottom = if (item.isSubItem) 8.dp else 10.dp,
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PageAwareAsyncImage(
                                model = sizedCoverUrl,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(if (item.isSubItem) 36.dp else 44.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    item.badgeText?.let { badge ->
                                        AppSurface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = if (isPlayingItem) {
                                                MusicAccentColor.copy(alpha = 0.22f)
                                            } else {
                                                MusicContentColor.copy(alpha = 0.12f)
                                            },
                                        ) {
                                            AppText(
                                                text = badge,
                                                color = if (isPlayingItem) MusicAccentColor else MusicContentColor.copy(alpha = 0.85f),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                            )
                                        }
                                    }
                                    AppText(
                                        text = item.title,
                                        color = if (isPlayingItem) MusicAccentColor else MusicContentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = if (isPlayingItem) FontWeight.Bold else FontWeight.Normal,
                                        style = MaterialTheme.typography.bodyLarge,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                AppText(
                                    text = item.artist.ifBlank { stringResource(R.string.pm_aud_unknown_artist) },
                                    color = if (isPlayingItem) MusicAccentColor.copy(alpha = 0.78f) else MusicContentColor.copy(alpha = 0.65f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            if (isPlayingItem) {
                                Spacer(Modifier.width(8.dp))
                                AppIcon(
                                    MusicPlayerIcons.LyricsNote,
                                    contentDescription = stringResource(R.string.pm_aud_playing),
                                    tint = MusicAccentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MusicActionSheetSectionHeader(
    title: String,
    showTopDivider: Boolean,
) {
    val glassMenu = com.android.purebilibili.core.ui.components.LocalAppGlassMenuScope.current != null
    val horizontalPadding = if (glassMenu) 16.dp else 24.dp
    if (showTopDivider) {
        androidx.compose.material3.HorizontalDivider(
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 4.dp),
            color = AppContentColors.secondaryText().copy(alpha = 0.14f),
        )
    }
    AppText(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = AppContentColors.secondaryText(),
        tapToCopyEnabled = false,
        modifier = Modifier.padding(
            start = horizontalPadding,
            end = horizontalPadding,
            top = if (showTopDivider) 6.dp else 8.dp,
            bottom = 4.dp,
        ),
    )
}

@Composable
private fun MusicActionSheetItem(
    label: String,
    contentColor: Color = AppContentColors.primaryText(),
    enabled: Boolean = true,
    currentValue: String? = null,
    onClick: () -> Unit
) {
    val glassMenu = com.android.purebilibili.core.ui.components.LocalAppGlassMenuScope.current != null
    val content: @Composable () -> Unit = {
        Column {
            val titleColor = if (enabled) contentColor else AppContentColors.secondaryText()
            if (glassMenu) AppText(label, color = titleColor, tapToCopyEnabled = false)
            else AppText(label, color = titleColor, style = MaterialTheme.typography.bodyLarge, tapToCopyEnabled = false)
            currentValue?.let {
                AppText(it, color = AppContentColors.secondaryText(), style = MaterialTheme.typography.bodySmall, tapToCopyEnabled = false)
            }
        }
    }
    if (glassMenu) {
        com.android.purebilibili.core.ui.components.AppDropdownMenuItem(
            text = content,
            enabled = enabled,
            onClick = onClick,
        )
        return
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (currentValue == null) Modifier.height(52.dp) else Modifier.heightIn(min = 52.dp))
            .appActionClickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = if (currentValue == null) 0.dp else 8.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        content()
    }
}

private data class MusicArtworkPalette(
    val bitmap: ImageBitmap,
    val baseColor: Color,
    val accentColor: Color,
    val palette: com.android.purebilibili.feature.audio.lyrics.halcyon.PlayerPalette,
)

private const val MUSIC_ARTWORK_PALETTE_CACHE_MAX_ENTRIES = 32
private const val MUSIC_ARTWORK_PALETTE_BACKGROUND_KEEP_ENTRIES = 8
private const val MUSIC_ARTWORK_BITMAP_CACHE_MAX_ENTRIES = 6
private const val MUSIC_ARTWORK_SAMPLE_SIZE_PX = 256

private val musicArtworkPaletteLruCache =
    android.util.LruCache<String, com.android.purebilibili.feature.audio.lyrics.halcyon.PlayerPalette>(
        MUSIC_ARTWORK_PALETTE_CACHE_MAX_ENTRIES,
    )
private val musicArtworkBitmapLruCache =
    android.util.LruCache<String, ImageBitmap>(MUSIC_ARTWORK_BITMAP_CACHE_MAX_ENTRIES)

internal fun trimMusicArtworkPaletteCacheForBackground() {
    musicArtworkBitmapLruCache.evictAll()
    musicArtworkPaletteLruCache.trimToSize(MUSIC_ARTWORK_PALETTE_BACKGROUND_KEEP_ENTRIES)
}

private suspend fun loadMusicArtwork(
    imageLoader: ImageLoader,
    coverUrl: String,
    context: android.content.Context
): MusicArtworkPalette? = withContext(Dispatchers.IO) {
    if (coverUrl.isBlank()) return@withContext null
    val cachedPalette = musicArtworkPaletteLruCache.get(coverUrl)
    val cachedBitmap = musicArtworkBitmapLruCache.get(coverUrl)
    if (cachedPalette != null && cachedBitmap != null) {
        return@withContext MusicArtworkPalette(
            bitmap = cachedBitmap,
            baseColor = cachedPalette.middle,
            accentColor = cachedPalette.accent,
            palette = cachedPalette,
        )
    }
    runCatching {
        val request = ImageRequest.Builder(context)
            .data(coverUrl)
            .allowHardware(false)
            .size(MUSIC_ARTWORK_SAMPLE_SIZE_PX, MUSIC_ARTWORK_SAMPLE_SIZE_PX)
            .build()
        val result = imageLoader.execute(request) as SuccessResult
        val bitmap = (result.image as coil3.BitmapImage).bitmap
        val playerPalette = cachedPalette
            ?: com.android.purebilibili.feature.audio.lyrics.halcyon.PlayerPalette.fromCoverBackground(
                bitmap = bitmap,
                light = false,
            ).also { musicArtworkPaletteLruCache.put(coverUrl, it) }
        val imageBitmap = bitmap.asImageBitmap().also {
            musicArtworkBitmapLruCache.put(coverUrl, it)
        }
        MusicArtworkPalette(
            bitmap = imageBitmap,
            baseColor = playerPalette.middle,
            accentColor = playerPalette.accent,
            palette = playerPalette,
        )
    }.getOrNull()
}

internal fun formatMusicTime(ms: Long): String {
    val totalSeconds = ms.coerceAtLeast(0L) / 1000L
    return "%02d:%02d".format(totalSeconds / 60L, totalSeconds % 60L)
}

internal fun resolveMusicQueueInitialScrollIndex(
    queueSize: Int,
    currentIndex: Int,
): Int {
    if (queueSize <= 0) return 0
    val safeIndex = currentIndex.coerceIn(0, queueSize - 1)
    return (safeIndex - 1).coerceAtLeast(0)
}


@Composable
private fun localizedAudioArcTiltLabel(intensity: com.android.purebilibili.core.store.ArcLyricsTiltIntensity): String =
    when (intensity) {
        com.android.purebilibili.core.store.ArcLyricsTiltIntensity.SOFT -> stringResource(R.string.pb_enum_arc_tilt_soft)
        com.android.purebilibili.core.store.ArcLyricsTiltIntensity.STANDARD -> stringResource(R.string.pb_enum_arc_tilt_standard)
        com.android.purebilibili.core.store.ArcLyricsTiltIntensity.VIVID -> stringResource(R.string.pb_enum_arc_tilt_vivid)
    }

@Composable
private fun localizedAudioArcCurveLabel(direction: com.android.purebilibili.core.store.ArcLyricsCurveDirection): String =
    when (direction) {
        com.android.purebilibili.core.store.ArcLyricsCurveDirection.LEFT -> stringResource(R.string.pb_enum_arc_curve_left)
        com.android.purebilibili.core.store.ArcLyricsCurveDirection.RIGHT -> stringResource(R.string.pb_enum_arc_curve_right)
    }

@Composable
private fun localizedTranslationFontScaleLabel(
    scale: com.android.purebilibili.core.store.LyricsTranslationFontScale,
): String = when (scale) {
    com.android.purebilibili.core.store.LyricsTranslationFontScale.SMALL -> stringResource(R.string.pm_aud_trans_small)
    com.android.purebilibili.core.store.LyricsTranslationFontScale.STANDARD -> stringResource(R.string.pm_aud_trans_standard)
    com.android.purebilibili.core.store.LyricsTranslationFontScale.LARGE -> stringResource(R.string.pm_aud_trans_large)
}
