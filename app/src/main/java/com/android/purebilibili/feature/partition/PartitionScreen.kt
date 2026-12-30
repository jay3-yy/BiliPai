// 文件路径: feature/partition/PartitionScreen.kt
package com.android.purebilibili.feature.partition

import com.android.purebilibili.core.ui.liquidglass.primitives.GlassCapsuleShape
import com.android.purebilibili.app.StatusBarScrollToTopHandler
import com.android.purebilibili.feature.home.collectAsHomeFeedState

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppInteractionColors
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.core.ui.wallpaper.LocalGlobalWallpaperBackdropSource
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.feature.home.LocalHomeWallpaperBackdrop

import android.os.Build
import android.os.SystemClock
import androidx.compose.ui.platform.LocalViewConfiguration
import com.android.purebilibili.core.ui.AppActionHaptics
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.feature.home.components.LiquidDockHapticPolicy
import com.android.purebilibili.core.util.animateScrollToTop
import com.android.purebilibili.core.store.navigation.PhoneDockPlacement
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.AppGlassMenu
import com.android.purebilibili.core.ui.components.AppGlassMenuAnchor
import com.android.purebilibili.core.ui.components.AppSurface
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import com.android.purebilibili.core.ui.rememberAppCheckCircleIcon
import com.android.purebilibili.core.ui.rememberAppChevronDownIcon
import com.android.purebilibili.feature.home.components.LocalVerticalPhoneDockSpace
import com.android.purebilibili.feature.home.components.VerticalPhoneDockEdgePadding
import com.android.purebilibili.feature.home.components.verticalPhoneDockProtectedEdges
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.theme.LocalAppUiStyle

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.withoutVisualEffect
import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LocalMovies
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.LocalMovies
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.OndemandVideo
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.TheaterComedy
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.feature.home.components.miuix.DampedDragTrackingMode
import com.android.purebilibili.core.ui.AdaptivePullToRefreshBox
import com.android.purebilibili.core.ui.ImmersiveAppScaffold as AppScaffold
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSemanticIconFamily
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.skeleton.ContentMediaListSkeleton
import com.android.purebilibili.core.util.resolveReplaceRefreshPage
import com.android.purebilibili.core.ui.LocalSharedTransitionEnabled
import com.android.purebilibili.core.ui.transition.LocalSystemVideoCardCaptureEnabled
import com.android.purebilibili.core.ui.globalWallpaperAwareBackground
import com.android.purebilibili.core.util.responsiveContentWidth
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.store.BottomBarLiquidGlassPreset
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.rememberAppChromeLiquidGlassEnabled
import com.android.purebilibili.core.ui.rememberAppTopChromePolicy
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.rememberDecorativeAnimationGate
import com.android.purebilibili.core.ui.transition.LocalVideoCardSharedElementSourceRoute
import com.android.purebilibili.data.model.response.BangumiType
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.data.repository.VideoRepository
import com.android.purebilibili.feature.common.resolveIndexedVideoLazyKey
import com.android.purebilibili.feature.home.components.cards.HORIZONTAL_VIDEO_CARD_COVER_ASPECT_RATIO
import com.android.purebilibili.feature.home.components.cards.HomeStyleSingleColumnVideoCard
import com.android.purebilibili.feature.home.components.cards.resolvePlainHorizontalVideoCoverWidthDp
import com.android.purebilibili.feature.home.components.biliPaiFloatingDockCaptureSurface
import com.android.purebilibili.feature.home.components.biliPaiFloatingDockShell
import com.android.purebilibili.feature.home.components.drawHomeIndicatorSurface
import com.android.purebilibili.feature.home.components.resolveAndroidNativeBottomBarTuning
import com.android.purebilibili.feature.home.components.resolveAndroidNativeFloatingBottomBarContainerColor
import com.android.purebilibili.feature.home.components.BottomBarIndicatorLayerTransform
import com.android.purebilibili.feature.home.components.FloatingBottomBarGeometryMode
import com.android.purebilibili.feature.home.components.DOCK_SHELL_ELASTIC_GAIN
import com.android.purebilibili.feature.home.components.DockDragEdgeScrollSpeed
import com.android.purebilibili.feature.home.components.resolveCompactDockPressBloomDp
import com.android.purebilibili.feature.home.components.resolveDockDragEdgeScrollFraction
import com.android.purebilibili.feature.home.components.resolveDockDragTranslationPx
import com.android.purebilibili.feature.home.components.resolveVerticalDockShellStretchScale
import com.android.purebilibili.feature.home.components.shouldUseBottomBarCombinedIndicatorBackdrop
import com.android.purebilibili.feature.home.components.resolveFloatingDockIndicatorHeightDp
import com.android.purebilibili.feature.home.components.resolveFloatingDockIndicatorGeometry
import com.android.purebilibili.feature.home.components.resolveFloatingDockIndicatorCornerRadiusDp
import com.android.purebilibili.feature.home.components.BottomBarLiquidOrientation
import com.android.purebilibili.feature.home.components.BottomBarMatchedLiquidIndicator
import com.android.purebilibili.feature.home.components.LiquidGlassTuning
import com.android.purebilibili.feature.home.components.bottomBarMatchedCaptureOverflow
import com.android.purebilibili.feature.home.components.miuix.DampedDragAnimation
import com.android.purebilibili.feature.home.components.miuix.InteractiveHighlight
import com.android.purebilibili.feature.home.components.liquid.rememberCombinedBackdrop
import com.android.purebilibili.feature.home.components.resolveAndroidNativeExportTintColor
import com.android.purebilibili.feature.home.components.resolveAndroidNativeIdleIndicatorSurfaceColor
import com.android.purebilibili.feature.home.components.resolveSharedLiquidExportMonochromeColor
import com.android.purebilibili.feature.home.components.resolveBottomBarBackdropPresetIndicatorLens
import com.android.purebilibili.feature.home.components.resolveBottomBarCaptureSafeInsetDp
import com.android.purebilibili.feature.home.components.resolveBottomBarBackdropPresetProgress
import com.android.purebilibili.feature.home.components.resolveBottomBarIndicatorGlowAlpha
import com.android.purebilibili.feature.home.components.resolveBottomBarLiquidGlassHighlightAlpha
import com.android.purebilibili.feature.home.components.resolveBottomBarRefractionMotionProfile
import com.android.purebilibili.feature.home.components.resolveSharedBottomBarCapsuleShape
import com.android.purebilibili.feature.home.components.normalizeTopTabLabelMode
import com.android.purebilibili.feature.home.components.resolveSegmentedControlMotionProgress
import com.android.purebilibili.feature.home.components.resolveSegmentedControlMotionSpec
import com.android.purebilibili.feature.home.components.resolveLiquidGlassTuning
import com.android.purebilibili.core.ui.resolveMatchedLiquidIndicatorGeometry
import com.android.purebilibili.core.ui.resolveMatchedLiquidIndicatorHeightDp
import com.android.purebilibili.feature.home.components.shouldShowTopTabIcon
import com.android.purebilibili.feature.home.components.shouldShowTopTabText
import com.android.purebilibili.feature.home.components.HomeSelectionIndicatorStyle
import com.android.purebilibili.feature.home.components.resolveHomeSelectionIndicatorStyle
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.android.purebilibili.core.ui.blur.unifiedBlur
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

/**
 *  分区数据类
 */
data class PartitionCategory(
    val id: Int,
    val name: String,
    @androidx.annotation.StringRes val nameRes: Int? = null,
)

@Composable
internal fun PartitionCategory.localizedName(): String =
    nameRes?.let { stringResource(it) } ?: name

/**
 *  所有分区列表 (参考官方 Bilibili API)
 * tid 是 Bilibili 官方的分区 ID，用于 x/web-interface/newlist 接口
 * 注意：番剧/国创/电影/电视剧/纪录片是特殊分区，使用不同的 API
 */
val allPartitions = listOf(
    // === 视频分区（支持 newlist API）===
    PartitionCategory(1, "动画", R.string.w10v_part_anime),
    PartitionCategory(13, "番剧", R.string.w10v_part_bangumi),      // 特殊分区
    PartitionCategory(167, "国创", R.string.w10v_part_guochuang),     // 特殊分区
    PartitionCategory(3, "音乐", R.string.w10v_part_music),
    PartitionCategory(129, "舞蹈", R.string.w10v_part_dance),
    PartitionCategory(4, "游戏", R.string.w10v_part_game),
    PartitionCategory(36, "知识", R.string.w10v_part_knowledge),
    PartitionCategory(188, "科技", R.string.w10v_part_tech),
    PartitionCategory(234, "运动", R.string.w10v_part_sports),
    PartitionCategory(223, "汽车", R.string.w10v_part_car),
    PartitionCategory(160, "生活", R.string.w10v_part_life),
    PartitionCategory(211, "美食", R.string.w10v_part_food),
    PartitionCategory(217, "动物圈", R.string.w10v_part_animal),
    PartitionCategory(119, "鬼畜", R.string.w10v_part_kichiku),
    PartitionCategory(155, "时尚", R.string.w10v_part_fashion),
    PartitionCategory(202, "资讯", R.string.w10v_part_info),
    PartitionCategory(5, "娱乐", R.string.w10v_part_ent),
    // === 特殊分区（番剧/电影等使用不同 API）===
    PartitionCategory(23, "电影", R.string.w10v_part_movie),      // 特殊分区
    PartitionCategory(11, "电视剧", R.string.w10v_part_tv),    // 特殊分区
    PartitionCategory(177, "纪录片", R.string.w10v_part_doc),   // 特殊分区
    PartitionCategory(181, "影视", R.string.w10v_part_cinephile)      // 特殊分区
)

internal val partitionTabs = listOf(
    PartitionCategory(0, "全站", R.string.w10v_part_all), PartitionCategory(13, "番剧", R.string.w10v_part_bangumi),
    PartitionCategory(167, "国创", R.string.w10v_part_guochuang), PartitionCategory(1, "动画", R.string.w10v_part_anime),
    PartitionCategory(3, "音乐", R.string.w10v_part_music), PartitionCategory(129, "舞蹈", R.string.w10v_part_dance),
    PartitionCategory(4, "游戏", R.string.w10v_part_game), PartitionCategory(36, "知识", R.string.w10v_part_knowledge),
    PartitionCategory(188, "科技", R.string.w10v_part_tech), PartitionCategory(234, "运动", R.string.w10v_part_sports),
    PartitionCategory(223, "汽车", R.string.w10v_part_car), PartitionCategory(211, "美食", R.string.w10v_part_food),
    PartitionCategory(217, "动物", R.string.w10v_part_animal_short), PartitionCategory(119, "鬼畜", R.string.w10v_part_kichiku),
    PartitionCategory(155, "时尚", R.string.w10v_part_fashion), PartitionCategory(5, "娱乐", R.string.w10v_part_ent),
    PartitionCategory(181, "影视", R.string.w10v_part_cinephile), PartitionCategory(177, "记录", R.string.w10v_part_doc_short),
    PartitionCategory(23, "电影", R.string.w10v_part_movie), PartitionCategory(11, "剧集", R.string.w10v_part_tv_short),
    PartitionCategory(-7, "综艺", R.string.w10v_part_variety),
)

private val PartitionSideRailItemHeight = 48.dp
private val PartitionSideRailIndicatorHeight =
    resolveMatchedLiquidIndicatorHeightDp(PartitionSideRailItemHeight.value).dp
private val PartitionSideRailItemSpacing = 4.dp
private val PartitionSideRailMd3UnderlineWidth = 3.dp
private val PartitionSideRailMd3UnderlineHeight = 28.dp
private val PartitionSideRailMd3UnderlineStartPadding = 3.dp
private val PartitionVideoListMaxPush = 20.dp

internal fun resolvePartitionBangumiType(partitionId: Int): Int? = when (partitionId) {
    13 -> BangumiType.ANIME.value
    167 -> BangumiType.GUOCHUANG.value
    23 -> BangumiType.MOVIE.value
    11 -> BangumiType.TV_SHOW.value
    -7 -> 7
    177 -> BangumiType.DOCUMENTARY.value
    else -> null
}

internal data class PartitionSideRailIndicatorHorizontalPadding(
    val start: androidx.compose.ui.unit.Dp,
    val end: androidx.compose.ui.unit.Dp
)

internal fun resolvePartitionSideRailLabelMode(requestedLabelMode: Int): Int =
    normalizeTopTabLabelMode(requestedLabelMode)

internal fun shouldShowPartitionSideRailIcon(labelMode: Int): Boolean =
    shouldShowTopTabIcon(resolvePartitionSideRailLabelMode(labelMode))

internal fun shouldShowPartitionSideRailText(labelMode: Int): Boolean =
    shouldShowTopTabText(resolvePartitionSideRailLabelMode(labelMode))

internal fun resolvePartitionSideRailIcon(
    partitionId: Int,
    iconFamily: AppSemanticIconFamily,
    selected: Boolean,
): ImageVector = when (iconFamily) {
    AppSemanticIconFamily.MATERIAL,
    AppSemanticIconFamily.MIUIX -> when (partitionId) {
        0 -> if (selected) Icons.Filled.GridView else Icons.Outlined.GridView
        1 -> if (selected) Icons.Filled.Animation else Icons.Outlined.Animation
        13 -> if (selected) Icons.Filled.Tv else Icons.Outlined.Tv
        167 -> if (selected) Icons.Filled.Flag else Icons.Outlined.Flag
        3 -> if (selected) Icons.Filled.MusicNote else Icons.Outlined.MusicNote
        129 -> if (selected) Icons.Filled.DirectionsRun else Icons.Outlined.DirectionsRun
        4 -> if (selected) Icons.Filled.SportsEsports else Icons.Outlined.SportsEsports
        36 -> if (selected) Icons.Filled.Lightbulb else Icons.Outlined.Lightbulb
        188 -> if (selected) Icons.Filled.SmartToy else Icons.Outlined.SmartToy
        234 -> if (selected) Icons.Filled.SportsSoccer else Icons.Outlined.SportsSoccer
        223 -> if (selected) Icons.Filled.DirectionsCar else Icons.Outlined.DirectionsCar
        160 -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
        211 -> if (selected) Icons.Filled.Restaurant else Icons.Outlined.Restaurant
        217 -> if (selected) Icons.Filled.Pets else Icons.Outlined.Pets
        119, 5 -> if (selected) Icons.Filled.TheaterComedy else Icons.Outlined.TheaterComedy
        155 -> if (selected) Icons.Filled.Checkroom else Icons.Outlined.Checkroom
        202 -> if (selected) Icons.Filled.Newspaper else Icons.Outlined.Newspaper
        23 -> if (selected) Icons.Filled.Movie else Icons.Outlined.Movie
        11 -> if (selected) Icons.Filled.Tv else Icons.Outlined.Tv
        -7 -> if (selected) Icons.Filled.TheaterComedy else Icons.Outlined.TheaterComedy
        177 -> if (selected) Icons.Filled.OndemandVideo else Icons.Outlined.OndemandVideo
        181 -> if (selected) Icons.Filled.LocalMovies else Icons.Outlined.LocalMovies
        else -> if (selected) Icons.Filled.GridView else Icons.Outlined.GridView
    }
}

internal fun resolvePartitionSideRailIndicatorHorizontalPadding(
    contentPadding: PaddingValues,
    layoutDirection: LayoutDirection
): PartitionSideRailIndicatorHorizontalPadding {
    return PartitionSideRailIndicatorHorizontalPadding(
        start = contentPadding.calculateStartPadding(layoutDirection),
        end = contentPadding.calculateEndPadding(layoutDirection)
    )
}

@androidx.compose.runtime.Immutable
data class PartitionFeedUiState(
    val selectedPartition: PartitionCategory = partitionTabs.first(),
    val videos: List<VideoItem> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val error: String? = null
)

private const val PARTITION_RANKING_CACHE_MAX_ENTRIES = 6

class PartitionFeedViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(PartitionFeedUiState())
    val uiState = _uiState.asStateFlow()

    private var currentPage = 1
    private var hasMore = true
    private var requestGeneration = 0
    private val rankingCache = object : LinkedHashMap<Int, PartitionFeedUiState>(
        8,
        0.75f,
        true
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<Int, PartitionFeedUiState>?
        ): Boolean = size > PARTITION_RANKING_CACHE_MAX_ENTRIES
    }
    private var backgroundTrimJob: kotlinx.coroutines.Job? = null

    private val backgroundMemoryTrimListener =
        object : com.android.purebilibili.core.lifecycle.BackgroundManager.BackgroundStateListener {
            override fun onEnterBackground() {
                backgroundTrimJob?.cancel()
                backgroundTrimJob = viewModelScope.launch {
                    kotlinx.coroutines.delay(com.android.purebilibili.core.lifecycle.DEEP_BACKGROUND_TRIM_DELAY_MS)
                    if (!com.android.purebilibili.core.lifecycle.BackgroundManager.isInBackground) return@launch
                    rankingCache.clear()
                }
            }

            override fun onEnterForeground() {
                backgroundTrimJob?.cancel()
                backgroundTrimJob = null
            }
        }

    init {
        com.android.purebilibili.core.lifecycle.BackgroundManager.addListener(backgroundMemoryTrimListener)
        loadSelectedPartition(mode = PartitionLoadMode.RESET)
    }

    override fun onCleared() {
        com.android.purebilibili.core.lifecycle.BackgroundManager.removeListener(backgroundMemoryTrimListener)
        backgroundTrimJob?.cancel()
        super.onCleared()
    }

    fun selectPartition(partition: PartitionCategory) {
        if (_uiState.value.selectedPartition.id == partition.id) return
        val current = _uiState.value
        if (!current.isLoading && !current.isRefreshing && current.error == null) {
            rankingCache[current.selectedPartition.id] = current
        }
        requestGeneration++
        rankingCache[partition.id]?.let { cached ->
            hasMore = false
            _uiState.value = cached
            return
        }
        _uiState.update {
            it.copy(
                selectedPartition = partition,
                videos = emptyList(),
                error = null
            )
        }
        loadSelectedPartition(mode = PartitionLoadMode.RESET)
    }

    fun loadMore() {
        loadSelectedPartition(mode = PartitionLoadMode.APPEND)
    }

    fun refresh() {
        if (_uiState.value.isRefreshing) return
        loadSelectedPartition(mode = PartitionLoadMode.REPLACE_REFRESH)
    }

    private fun loadSelectedPartition(mode: PartitionLoadMode) {
        val isRefresh = mode == PartitionLoadMode.REPLACE_REFRESH
        val isReset = mode == PartitionLoadMode.RESET
        if (_uiState.value.isLoading && !isReset && !isRefresh) return
        if (mode == PartitionLoadMode.APPEND && !hasMore) return

        val pageToFetch = when (mode) {
            PartitionLoadMode.RESET -> 1
            PartitionLoadMode.APPEND -> currentPage
            PartitionLoadMode.REPLACE_REFRESH -> resolveReplaceRefreshPage(
                nextLoadPage = currentPage,
                hasMore = hasMore
            )
        }
        if (isReset || isRefresh) {
            if (isReset) {
                currentPage = 1
                hasMore = true
            }
            requestGeneration++
        }
        val generation = requestGeneration
        val partition = _uiState.value.selectedPartition
        val replaceList = isReset || isRefresh

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !isRefresh,
                    isRefreshing = isRefresh,
                    error = null
                )
            }
            val seasonType = resolvePartitionBangumiType(partition.id)
            val result = if (seasonType != null) {
                com.android.purebilibili.data.repository.PartitionRankingRepository.getSeasonRanking(seasonType)
            } else {
                val rid = if (partition.id == 0) 0 else
                    com.android.purebilibili.data.repository.VideoCatalogRepository.resolveRegionRankingRid(partition.id)
                if (rid == null) Result.failure(IllegalArgumentException(com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_part_unsupported_rank) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_part_unsupported_rank) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_part_unsupported_rank) ?: "不支持的分区榜单"))
                else VideoRepository.getRankingVideos(rid = rid)
            }
            if (generation != requestGeneration) return@launch

            result
                .onSuccess { newVideos ->
                    hasMore = false // 榜单接口一次返回全部结果。
                    currentPage = if (newVideos.isNotEmpty()) {
                        pageToFetch + 1
                    } else if (isRefresh) {
                        1
                    } else {
                        currentPage
                    }
                    _uiState.update { state ->
                        val nextVideos = when {
                            isRefresh && newVideos.isEmpty() -> state.videos
                            replaceList -> newVideos
                            else -> state.videos + newVideos
                        }
                        state.copy(
                            videos = nextVideos,
                            isLoading = false,
                            isRefreshing = false,
                            error = if (nextVideos.isEmpty()) {
                                if (isRefresh || isReset) com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_no_more_content) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_no_more_content) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_no_more_content) ?: "没有更多内容了" else state.error
                            } else {
                                null
                            }
                        )
                    }
                }
                .onFailure { error ->
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            error = error.message ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_load_failed) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_load_failed) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_load_failed) ?: "加载失败"
                        )
                    }
                }
        }
    }
}

private enum class PartitionLoadMode {
    RESET,
    APPEND,
    REPLACE_REFRESH
}

/**
 *  分区页面
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartitionScreen(
    onBack: () -> Unit,
    onVideoClick: (String, Long, String) -> Unit = { _, _, _ -> },
    onBangumiClick: (Int) -> Unit = {},
    onBangumiSeasonClick: (Long) -> Unit = {},
) {
    var scrollToTopRequestId by remember { mutableIntStateOf(0) }
    StatusBarScrollToTopHandler { scrollToTopRequestId += 1 }

    val headerBlurEnabled =
        com.android.purebilibili.core.ui.LocalAppThemeConfig.current.headerBlurEnabled
    val hazeState = if (
        headerBlurEnabled &&
            com.android.purebilibili.core.ui.blur.shouldAllowRenderEffectBackedHazeEffect(Build.VERSION.SDK_INT) &&
            !com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced()
    ) com.android.purebilibili.core.ui.blur.rememberRecoverableHazeState() else null
    val headerBlurActive = headerBlurEnabled &&
        hazeState?.let { com.android.purebilibili.core.ui.blur.recoverableBlurEnabled(it) } == true
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    AppScaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            AppTopBar(
                title = stringResource(R.string.w10v_part_title),
                navigationIcon = {
                    AppIconButton(onClick = onBack) {
                        AppIcon(rememberAppBackIcon(), contentDescription = stringResource(R.string.w10v_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (headerBlurActive) Color.Transparent else MaterialTheme.colorScheme.background,
                    scrolledContainerColor = if (headerBlurActive) Color.Transparent else MaterialTheme.colorScheme.background
                ),
                modifier = Modifier.then(
                    if (headerBlurActive) {
                        Modifier.unifiedBlur(
                            hazeState = hazeState,
                            surfaceType = com.android.purebilibili.core.ui.blur.BlurSurfaceType.HEADER,
                        )
                    } else {
                        Modifier
                    }
                )
            )
        }
    ) { paddingValues ->
        PartitionContent(
            contentPadding = PaddingValues(
                top = paddingValues.calculateTopPadding() + 8.dp,
                bottom = paddingValues.calculateBottomPadding() + 16.dp,
                start = 16.dp,
                end = 16.dp
            ),
            hazeState = hazeState,
            onVideoClick = { video -> onVideoClick(video.bvid, video.cid, video.pic) },
            onBangumiClick = onBangumiClick,
            onBangumiSeasonClick = onBangumiSeasonClick,
            scrollToTopRequestId = scrollToTopRequestId,
        )
    }
}

/**
 * 分区主体内容。独立页面和首页内嵌分区页共用，避免两套分区网格状态分叉。
 */
@Composable
fun PartitionContent(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(
        top = 8.dp,
        bottom = 16.dp,
        start = 16.dp,
        end = 16.dp
    ),
    sideRailTopPaddingProvider: () -> Dp = { contentPadding.calculateTopPadding() },
    rightGlassRailBottomPadding: Dp = contentPadding.calculateBottomPadding(),
    hazeState: HazeState? = null,
    onVideoClick: (VideoItem) -> Unit = {},
    onBangumiClick: (Int) -> Unit = {},
    onBangumiSeasonClick: (Long) -> Unit = {},
    scrollToTopRequestId: Int = 0,
    listState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    viewModel: PartitionFeedViewModel = viewModel()
) {
    val context = LocalContext.current
    val homeSettings by SettingsManager.getHomeSettings(context).collectAsStateWithLifecycle(initialValue = remember { SettingsManager.getInitialHomeSettings() })
    val topChromeIconFamily = rememberAppTopChromePolicy().effectiveIconFamily
    val liquidGlassIndicatorEnabled = rememberAppChromeLiquidGlassEnabled(
        androidNativeEnabled = homeSettings.otherGlassEnabled,
    )
    val liquidGlassTuning = remember(
        homeSettings.liquidGlassProgress,
        homeSettings.liquidGlassAdvancedSettings,
        homeSettings.liquidGlassReadabilityMode,
    ) {
        resolveLiquidGlassTuning(
            homeSettings.liquidGlassProgress,
            homeSettings.liquidGlassAdvancedSettings,
            homeSettings.liquidGlassReadabilityMode,
        )
    }
    val pageWorkActive = com.android.purebilibili.core.ui.rememberVisualWorkActive()
    val state by viewModel.uiState.collectAsHomeFeedState(pageWorkActive)
    val rankingListStates = partitionTabs.associate { partition ->
        partition.id to key(partition.id) { rememberLazyListState() }
    }
    val activeListState = if (state.selectedPartition.id == 0) listState
        else rankingListStates.getValue(state.selectedPartition.id)
    val feedScrollInProgress = com.android.purebilibili.feature.home.LocalHomeFeedScrollInProgress.current
    LaunchedEffect(activeListState, pageWorkActive, feedScrollInProgress) {
        if (!pageWorkActive) return@LaunchedEffect
        snapshotFlow { activeListState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling -> feedScrollInProgress.value = scrolling }
    }
    DisposableEffect(pageWorkActive, feedScrollInProgress) {
        onDispose {
            if (pageWorkActive) feedScrollInProgress.value = false
        }
    }

    LaunchedEffect(scrollToTopRequestId) {
        if (scrollToTopRequestId <= 0) return@LaunchedEffect
        if (activeListState.firstVisibleItemIndex > 0 || activeListState.firstVisibleItemScrollOffset > 0) {
            activeListState.animateScrollToTop()
        }
    }
    val layoutDirection = LocalLayoutDirection.current
    val density = LocalDensity.current
    val dockSpace = LocalVerticalPhoneDockSpace.current
    val dockEdges = verticalPhoneDockProtectedEdges()
    val dockOnLeft = dockSpace?.placement == PhoneDockPlacement.Left
    val dockInset = if (dockSpace != null) {
        val safeEdge = if (dockOnLeft) dockEdges.getLeft(density, layoutDirection)
            else dockEdges.getRight(density, layoutDirection)
        dockSpace.width + VerticalPhoneDockEdgePadding + 8.dp + with(density) { safeEdge.toDp() }
    } else 0.dp
    val sideRailOnRight = resolvePartitionRailOnRight(homeSettings.partitionSideRailOnRight, dockSpace?.placement)
    val leftPadding = contentPadding.calculateLeftPadding(layoutDirection)
    val rightPadding = contentPadding.calculateRightPadding(layoutDirection)
    val railOuterPadding = if (sideRailOnRight) rightPadding else leftPadding
    val topPadding = contentPadding.calculateTopPadding()
    val bottomPadding = contentPadding.calculateBottomPadding()
    // 给标签保留文字缩放空间，侧栏和内容间距在所有材质下使用同一布局。
    val sideRailWidth = 56.dp * density.fontScale.coerceIn(1f, 1.35f) + railOuterPadding
    val sideRailVideoPushPx = remember { mutableStateOf<(() -> Float)?>(null) }

    val shouldLoadMore by remember(activeListState, state.videos.size, state.isLoading) {
        derivedStateOf {
            val lastVisibleIndex = activeListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
            lastVisibleIndex != null && lastVisibleIndex >= state.videos.lastIndex - 4
        }
    }
    LaunchedEffect(shouldLoadMore, pageWorkActive) {
        if (pageWorkActive && shouldLoadMore && !state.isLoading && state.videos.isNotEmpty()) {
            viewModel.loadMore()
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .globalWallpaperAwareBackground()
            .then(if (dockSpace != null) Modifier.clipToBounds() else Modifier)
            .responsiveContentWidth(maxWidth = 1000.dp)
    ) {
        val videoOuterPadding = if (sideRailOnRight) leftPadding else rightPadding
        // Dock 只参与分区导航的选型和避让，视频列表与首页推荐流一样铺到 Dock 下方。
        val unobscuredVideoWidth = maxWidth - dockInset - sideRailWidth - 4.dp - videoOuterPadding
        val showCompactSelector = shouldShowCompactPartitionSelector(dockSpace?.placement, unobscuredVideoWidth)
        Layout(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (hazeState != null &&
                        com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current
                    ) {
                        Modifier.hazeSource(state = hazeState)
                    } else {
                        Modifier
                    }
                ),
            content = {
                if (showCompactSelector) {
                    CompactPartitionSelector(
                        selected = state.selectedPartition,
                        onSelected = viewModel::selectPartition,
                        modifier = Modifier
                            .partitionNavigationTopInset(sideRailTopPaddingProvider)
                            .absolutePadding(
                                left = leftPadding + if (dockOnLeft) dockInset else 0.dp,
                                right = rightPadding + if (dockOnLeft) 0.dp else dockInset,
                            ),
                    )
                } else {
                    PartitionSideRail(
                        partitions = partitionTabs,
                        selectedId = state.selectedPartition.id,
                        labelMode = homeSettings.topTabLabelMode,
                        iconFamily = topChromeIconFamily,
                        modifier = Modifier
                            .width(sideRailWidth)
                            .partitionNavigationTopInset(sideRailTopPaddingProvider)
                            // 右侧玻璃 dock 可独立于视频列表占位，左侧保留底部浮钮的空间。
                            .then(
                                if (liquidGlassIndicatorEnabled) {
                                    Modifier.padding(
                                        start = 4.dp,
                                        end = 4.dp,
                                        bottom = if (sideRailOnRight) rightGlassRailBottomPadding else bottomPadding,
                                    )
                                } else Modifier
                            )
                            .zIndex(if (liquidGlassIndicatorEnabled) 1f else 0f),
                        contentPadding = if (liquidGlassIndicatorEnabled) {
                            PaddingValues(
                                horizontal = ((railOuterPadding + 4.dp) / 2 - 4.dp).coerceAtLeast(4.dp),
                                // 竖向首末项与左右边沿共用 dock 的比例内缩（约 4dp），保持四边等距同心。
                                vertical = com.android.purebilibili.feature.home.components
                                    .resolveFloatingDockRestIndicatorVerticalInsetDp(
                                        (sideRailWidth - 8.dp).value,
                                    ).dp,
                            )
                        } else PaddingValues(
                            start = if (sideRailOnRight) 4.dp else railOuterPadding,
                            top = 8.dp,
                            bottom = bottomPadding,
                            end = if (sideRailOnRight) railOuterPadding else 4.dp
                        ),
                        liquidGlassIndicatorEnabled = liquidGlassIndicatorEnabled,
                        liquidGlassPreset = homeSettings.bottomBarLiquidGlassPreset,
                        liquidGlassTuning = liquidGlassTuning,
                        videoListPush = sideRailVideoPushPx,
                        onPartitionSelected = viewModel::selectPartition
                    )
                }

                // Match list content top (status/insets + 8dp) so indicator sits above first row.
                val partitionRefreshIndicatorTopInset = if (showCompactSelector) 8.dp else topPadding + 8.dp
                AdaptivePullToRefreshBox(
                    isRefreshing = state.isRefreshing,
                    onRefresh = viewModel::refresh,
                    indicatorTopInset = partitionRefreshIndicatorTopInset,
                    modifier = Modifier
                        .graphicsLayer {
                            translationX = if (showCompactSelector) 0f
                                else (sideRailVideoPushPx.value?.invoke() ?: 0f) * if (sideRailOnRight) -1f else 1f
                        }
                ) {
                    PartitionVideoList(
                        state = state,
                        listState = activeListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues.Absolute(
                            left = if (showCompactSelector || sideRailOnRight) leftPadding else 4.dp,
                            top = partitionRefreshIndicatorTopInset,
                            right = if (showCompactSelector || !sideRailOnRight) rightPadding else 4.dp,
                            bottom = bottomPadding
                        ),
                        onVideoClick = { video ->
                            if (video.contentType == "pgc_rank") onBangumiSeasonClick(video.id)
                            else onVideoClick(video)
                        }
                    )
                }
            },
        ) { measurables, constraints ->
            // 切换分区选择方式时，视频列表保留同一个布局槽位和滚动位置。
            val selector = measurables[0].measure(constraints.copy(minWidth = 0, minHeight = 0))
            val listWidth = constraints.maxWidth - if (showCompactSelector) 0 else selector.width
            val listHeight = constraints.maxHeight - if (showCompactSelector) selector.height else 0
            val list = measurables[1].measure(Constraints.fixed(listWidth, listHeight))
            layout(constraints.maxWidth, constraints.maxHeight) {
                if (showCompactSelector) {
                    selector.placeRelative(0, 0)
                    list.place(0, selector.height)
                } else {
                    selector.place(if (sideRailOnRight) list.width else 0, 0)
                    list.place(if (sideRailOnRight) 0 else selector.width, 0)
                }
            }
        }
    }
}

internal fun resolvePartitionRailOnRight(preferRight: Boolean, dockPlacement: PhoneDockPlacement?): Boolean =
    when (dockPlacement) {
        PhoneDockPlacement.Left -> true
        PhoneDockPlacement.Right -> false
        else -> preferRight
    }

internal fun shouldShowCompactPartitionSelector(dockPlacement: PhoneDockPlacement?, videoContentWidth: Dp): Boolean =
    (dockPlacement == PhoneDockPlacement.Left || dockPlacement == PhoneDockPlacement.Right) &&
        videoContentWidth < 260.dp

private fun Modifier.partitionNavigationTopInset(topPadding: () -> Dp): Modifier =
    layout { measurable, constraints ->
        val top = topPadding().roundToPx().coerceIn(0, constraints.maxHeight)
        val content = measurable.measure(constraints.offset(vertical = -top))
        layout(content.width, content.height + top) {
            content.placeRelative(0, top)
        }
    }

@Composable
private fun CompactPartitionSelector(
    selected: PartitionCategory,
    onSelected: (PartitionCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val dismiss = { expanded = false }
    val items: @Composable (Boolean) -> Unit = { showSelectionIcon ->
        partitionTabs.forEach { partition ->
            val isSelected = partition.id == selected.id
            AppDropdownMenuItem(
                text = { AppText(partition.localizedName(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                selected = isSelected,
                trailingIcon = if (showSelectionIcon && isSelected) {
                    {
                        AppIcon(
                            rememberAppCheckCircleIcon(),
                            contentDescription = null,
                            tint = AppContentColors.accent(),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else null,
                onClick = {
                    dismiss()
                    onSelected(partition)
                },
            )
        }
    }
    val animate = LocalComponentMotionEnabled.current &&
        !com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion()
    val arrowRotation = animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (animate) tween(160) else snap(),
        label = "PartitionSelectorArrow",
    )
    val accent = AppContentColors.accent()
    val pill = AppShapes.container(ContainerLevel.Pill)
    Box(modifier) {
        AppGlassMenuAnchor(onOpen = { expanded = true }) {
            AppSurface(
                onClick = { expanded = true },
                shape = pill,
                color = Color.Transparent,
            ) {
                Box(
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        modifier = Modifier
                            .background(accent.copy(alpha = if (expanded) 0.18f else 0.10f), pill)
                            .heightIn(min = 34.dp)
                            .padding(start = 14.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        AppText(
                            selected.localizedName(),
                            modifier = Modifier.weight(1f, fill = false),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = AppContentColors.primaryText(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        AppIcon(
                            rememberAppChevronDownIcon(),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = arrowRotation.value },
                        )
                    }
                }
            }
            val glassHandled = AppGlassMenu(
                expanded = expanded,
                onDismissRequest = dismiss,
                minWidth = 152.dp,
                maxWidth = 184.dp,
                maxHeight = 320.dp,
                fitWholeItems = true,
                showScrollbar = true,
                longPressDragSelection = true,
            ) {
                Column { items(true) }
            }
            if (!glassHandled) {
                AppDropdownMenu(expanded = expanded, onDismissRequest = dismiss) { items(false) }
            }
        }
    }
}

@Composable
internal fun PartitionSideRail(
    partitions: List<PartitionCategory>,
    selectedId: Int,
    labelMode: Int,
    iconFamily: AppSemanticIconFamily,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues,
    liquidGlassIndicatorEnabled: Boolean,
    liquidGlassPreset: BottomBarLiquidGlassPreset,
    liquidGlassTuning: LiquidGlassTuning,
    videoListPush: MutableState<(() -> Float)?>,
    onPartitionSelected: (PartitionCategory) -> Unit
) {
    val listState = rememberLazyListState()
    val railOverscrollEffect = rememberOverscrollEffect()
    val listOverscrollEffect = remember(railOverscrollEffect) {
        railOverscrollEffect?.withoutVisualEffect()
    }
    val selectedIndex = partitions.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    val density = LocalDensity.current
    // 玻璃侧栏使用 72dp 竖向椭圆胶囊槽位（对齐 VerticalPhoneDock 与 LiquidGlassSideBar），
    // 随文字缩放保持纵向比例；原生 MD3/Miuix 沿用 48dp。
    val railItemHeight = if (liquidGlassIndicatorEnabled) {
        72.dp * density.fontScale.coerceIn(1f, 1.35f)
    } else PartitionSideRailItemHeight
    val animationScope = rememberCoroutineScope()
    val motionSpec = remember { resolveSegmentedControlMotionSpec() }
    val resolvedLabelMode = resolvePartitionSideRailLabelMode(labelMode)
    val showIcon = shouldShowPartitionSideRailIcon(resolvedLabelMode)
    val showText = shouldShowPartitionSideRailText(resolvedLabelMode)
    // 外层左右边距不对称（如 start=16、end=4）时条目会整体偏向一侧；
    // 取水平均值对称化，使条目与选中指示器在整条侧栏内水平居中。
    val railHorizontalInset = run {
        val layoutDirection = LocalLayoutDirection.current
        (contentPadding.calculateStartPadding(layoutDirection) +
            contentPadding.calculateEndPadding(layoutDirection)) / 2
    }
    val railContentPadding = PaddingValues(
        start = railHorizontalInset,
        end = railHorizontalInset,
        top = contentPadding.calculateTopPadding(),
        bottom = contentPadding.calculateBottomPadding()
    )
    val indicatorGeometry = remember {
        resolveMatchedLiquidIndicatorGeometry(
            dockHeightDp = PartitionSideRailItemHeight.value,
            indicatorHeightDp = PartitionSideRailIndicatorHeight.value,
        )
    }
    val itemCount = partitions.size.coerceAtLeast(1)
    val maxTabIndex = (itemCount - 1).coerceAtLeast(0)
    val onSelectedLatest by rememberUpdatedState(onPartitionSelected)
    val partitionsLatest by rememberUpdatedState(partitions)
    val holder = remember { PartitionSideRailDragHolder() }
    val selectedIndexLatest by rememberUpdatedState(selectedIndex)
    val reduceMotion = com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion()
    val animate = !reduceMotion && LocalComponentMotionEnabled.current
    val railGate = rememberDecorativeAnimationGate(
        respectComponentMotion = false,
        respectSystemReduceMotion = false,
    )
    val haptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.NAVIGATION)
    val latestHaptic by rememberUpdatedState(haptic)
    val hapticsEnabled by rememberUpdatedState(
        liquidGlassIndicatorEnabled && com.android.purebilibili.core.ui.LocalAppThemeConfig.current.hapticFeedbackEnabled
    )
    val touchSlopPx by rememberUpdatedState(LocalViewConfiguration.current.touchSlop)
    // 与底栏复用起步阈值、跨槽滞回和节流；只接收真实拖动及其边缘滚动位置。
    val gestureHaptics = remember(itemCount, liquidGlassIndicatorEnabled) { LiquidDockHapticPolicy() }

    // LazyList offsets include the real measured slot sizes and dynamic header padding.
    // Use the same anchor for the visible indicator, its hit test, and the glyph recording.
    fun railOffset(position: Float): Float {
        val layout = listState.layoutInfo
        val anchor = layout.visibleItemsInfo.minByOrNull { kotlin.math.abs(it.index - position) }
            ?: return holder.contentTopPaddingPx + position * holder.itemSlotHeightPx
        val next = layout.visibleItemsInfo.firstOrNull { it.index == anchor.index + 1 }
        val step = next?.let { (it.offset - anchor.offset).toFloat() }
            ?.takeIf { it > 0f } ?: (anchor.size + with(density) { PartitionSideRailItemSpacing.toPx() })
        return resolvePartitionSideRailMeasuredOffsetPx(
            position, anchor.index, anchor.offset, layout.viewportStartOffset, step,
        )
    }

    val railHighlight = if (animate) {
        remember(animationScope, holder, listState, density, liquidGlassIndicatorEnabled) {
            InteractiveHighlight(
                continuousCorners = liquidGlassIndicatorEnabled,
                animationScope = animationScope,
                pressProgressProvider = { holder.instance?.pressProgress ?: 0f },
                position = { size, _ ->
                    resolvePartitionSideRailInteractiveHighlightPosition(
                        railWidthPx = size.width,
                        indicatorOffsetPx = railOffset(holder.instance?.value ?: selectedIndexLatest.toFloat()),
                        itemHeightPx = holder.itemHeightPx,
                    )
                },
            )
        }
    } else null

    val dampedDragAnimation = remember(animationScope, itemCount, density, liquidGlassIndicatorEnabled, gestureHaptics, animate, railGate) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = selectedIndex.toFloat(),
            valueRange = 0f..maxTabIndex.toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = indicatorGeometry.pressedScale,
            trackingMode = DampedDragTrackingMode.DIRECT,
            useMiuixIndicatorMotion = liquidGlassIndicatorEnabled && animate,
            animateGestureFeedback = animate,
            canDrag = { offset ->
                if (!railGate.interactiveVisible) return@DampedDragAnimation false
                val animation = holder.instance ?: return@DampedDragAnimation true
                if (holder.itemSlotHeightPx <= 0f) return@DampedDragAnimation false
                val indicatorY = railOffset(animation.value)
                val globalTouchY = indicatorY + offset.y
                globalTouchY in 0f..holder.totalHeightPx &&
                    shouldStartPartitionSideRailIndicatorDrag(offset.y, 0f, holder.itemHeightPx)
            },
            onDragStarted = { point ->
                if (liquidGlassIndicatorEnabled) {
                    gestureHaptics.start(targetValue, itemCount, touchSlopPx / holder.itemSlotHeightPx.coerceAtLeast(1f))
                }
                holder.dragCenterY = railOffset(value) + holder.itemHeightPx / 2f
                railHighlight?.start(point)
            },
            onDragStopped = {
                holder.dragCenterY = Float.NaN
                railHighlight?.release()
                val targetIndex = settleSelection()
                val hadGestureFeedback = gestureHaptics.finish()
                partitionsLatest.getOrNull(targetIndex)?.takeIf { targetIndex != selectedIndexLatest }?.let { partition ->
                    if (liquidGlassIndicatorEnabled && hadGestureFeedback) {
                        AppActionHaptics.runWithoutAdditionalFeedback { onSelectedLatest(partition) }
                    } else onSelectedLatest(partition)
                }
            },
            onDragCancelled = {
                holder.dragCenterY = Float.NaN
                railHighlight?.release()
                gestureHaptics.finish()
                if (animate) animateToValue(selectedIndexLatest.toFloat(), animatePress = false)
                else snapTo(selectedIndexLatest.toFloat())
            },
            onDrag = { _, dragAmount ->
                if (holder.itemSlotHeightPx > 0f) {
                    railHighlight?.let { it.updatePosition(it.currentPosition + dragAmount) }
                    val center = if (holder.dragCenterY.isFinite()) holder.dragCenterY
                        else railOffset(targetValue) + holder.itemHeightPx / 2f
                    holder.dragCenterY = (center + dragAmount.y).coerceIn(0f, holder.totalHeightPx)
                    val delta = if (liquidGlassIndicatorEnabled) {
                        val visibleCenter = resolvePartitionRailDragCenter(
                            holder.dragCenterY, holder.totalHeightPx, holder.itemHeightPx,
                        )
                        visibleCenter - railOffset(targetValue) - holder.itemHeightPx / 2f
                    } else dragAmount.y
                    val next = dragBySlotExtent(delta, holder.itemSlotHeightPx)
                    if (liquidGlassIndicatorEnabled && gestureHaptics.update(next, SystemClock.uptimeMillis()) && hapticsEnabled) {
                        latestHaptic(HapticType.GESTURE_STEP)
                    }
                }
            },
        ).also { holder.instance = it }
    }

    val visualWorkActive = railGate.active
    val dragInteractionActive = railGate.interactiveVisible
    LaunchedEffect(dampedDragAnimation, dragInteractionActive, railHighlight) {
        if (!dragInteractionActive) {
            dampedDragAnimation.cancelDrag(resetIdleFeedback = true)
            dampedDragAnimation.snapTo(selectedIndexLatest.toFloat())
            holder.dragCenterY = Float.NaN
            gestureHaptics.finish()
            railHighlight?.cancel()
        }
    }
    val edgeSizePx = with(density) { 56.dp.toPx() }
    val maximumScrollSpeedPx = with(density) { DockDragEdgeScrollSpeed.toPx() }
    // 只有实际拖动到边缘才创建逐帧任务；隐藏、退到后台或减少动态效果时取消。
    LaunchedEffect(dampedDragAnimation, listState, dragInteractionActive, animate, edgeSizePx, maximumScrollSpeedPx) {
        snapshotFlow {
            if (!dragInteractionActive || !animate || !dampedDragAnimation.isDragging) 0f else {
                resolvePartitionRailEdgeScrollFraction(
                    holder.dragCenterY, holder.totalHeightPx, edgeSizePx,
                    listState.canScrollBackward, listState.canScrollForward,
                )
            }
        }.distinctUntilChanged().collectLatest { fraction ->
            if (fraction == 0f) return@collectLatest
            var previousFrame = withFrameNanos { it }
            while (true) {
                val frame = withFrameNanos { it }
                val seconds = ((frame - previousFrame) / 1_000_000_000f).coerceIn(0f, 0.032f)
                previousFrame = frame
                val consumed = listState.scrollBy(fraction * maximumScrollSpeedPx * seconds)
                if (kotlin.math.abs(consumed) < 0.01f) break
                // 抵消列表滚动，指示器留在手指附近，索引继续经过新进入视口的分类。
                if (holder.itemSlotHeightPx > 0f) {
                    val next = dampedDragAnimation.dragBySlotExtent(consumed, holder.itemSlotHeightPx)
                    if (hapticsEnabled && gestureHaptics.update(next, SystemClock.uptimeMillis())) {
                        latestHaptic(HapticType.GESTURE_STEP)
                    }
                }
            }
        }
    }
    // 点击、拖动松手及外部选择都把目标完整带回可视范围；减少动态效果或失焦时直接滚动。
    LaunchedEffect(selectedIndex, dampedDragAnimation.isDragging, dragInteractionActive, visualWorkActive, animate) {
        if (!dragInteractionActive || dampedDragAnimation.isDragging) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.isNotEmpty() }.first { it }
        val top = railOffset(selectedIndex.toFloat())
        val inset = holder.contentTopPaddingPx
        val bottom = top + holder.itemHeightPx
        val viewportBottom = holder.totalHeightPx - holder.contentBottomPaddingPx
        val delta = when {
            top < inset -> top - inset
            bottom > viewportBottom -> bottom - viewportBottom
            else -> 0f
        }
        if (delta != 0f) {
            if (animate && visualWorkActive) listState.animateScrollBy(delta) else listState.scrollBy(delta)
        }
    }

    LaunchedEffect(selectedIndex, dampedDragAnimation, visualWorkActive, animate) {
        // Glass clicks start their spring before submitting selection. Do not restart it
        // when the selected content changes; external selections use the same feedback.
        if (!dampedDragAnimation.isDragging && dampedDragAnimation.targetValue != selectedIndex.toFloat()) {
            if (animate && visualWorkActive) {
                dampedDragAnimation.animateToValue(selectedIndex.toFloat(), animatePress = liquidGlassIndicatorEnabled)
            } else dampedDragAnimation.snapTo(selectedIndex.toFloat())
        }
    }
    val activatePartition: (Int) -> Unit = { index ->
        partitions.getOrNull(index)?.let { partition ->
            if (liquidGlassIndicatorEnabled && animate && visualWorkActive && index != selectedIndex) {
                dampedDragAnimation.animateToValue(index.toFloat())
            }
            onPartitionSelected(partition)
        }
    }
    val useVideoListPush = animate && visualWorkActive &&
        resolveHomeSelectionIndicatorStyle(LocalAppUiStyle.current, liquidGlassIndicatorEnabled) !=
        HomeSelectionIndicatorStyle.MD3_UNDERLINE
    if (useVideoListPush) {
        val maxVideoPushPx = with(density) { PartitionVideoListMaxPush.toPx() }
        DisposableEffect(videoListPush, dampedDragAnimation, railHighlight, maxVideoPushPx) {
            videoListPush.value = {
                val dragOffset = railHighlight?.offset?.y ?: 0f
                resolvePartitionVideoListPushPx(
                    pressProgress = if (liquidGlassIndicatorEnabled && !dampedDragAnimation.isDragging && dragOffset == 0f) {
                        0f
                    } else dampedDragAnimation.pressProgress,
                    dragOffsetPx = dragOffset,
                    itemSlotHeightPx = holder.itemSlotHeightPx,
                    maxPushPx = maxVideoPushPx,
                )
            }
            onDispose { videoListPush.value = null }
        }
    }

    // Overscroll stretches drawing without changing LazyList layout offsets. Render it once
    // around the list, indicator and glyph source so they cannot separate during edge pulls.
    // This shared placement applies to glass and native MD3/Miuix; their styling stays separate.
    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .then(railGate.modifier),
    ) {
        // 在约束作用域内读取宽度，内层 Box 仅使用计算结果。
        val railDockWidth = maxWidth
        val dockShellLensIntensity = (railDockWidth / 64.dp).coerceIn(0f, 1f)
        val itemHeightPx = with(density) { railItemHeight.toPx() }
        val itemSlotHeightPx = with(density) { (railItemHeight + PartitionSideRailItemSpacing).toPx() }
        val contentTopPaddingPx = with(density) { contentPadding.calculateTopPadding().toPx() }
        holder.itemSlotHeightPx = itemSlotHeightPx
        holder.itemHeightPx = itemHeightPx
        holder.totalHeightPx = with(density) { maxHeight.toPx() }
        holder.contentTopPaddingPx = contentTopPaddingPx
        holder.contentBottomPaddingPx = with(density) { contentPadding.calculateBottomPadding().toPx() }
        val nativeIndicatorPadding = resolvePartitionSideRailIndicatorHorizontalPadding(
            contentPadding = railContentPadding,
            layoutDirection = LocalLayoutDirection.current,
        )
        // 横向的壳高在纵向对应壳宽，横向槽宽对应分类行高；其余几何规则共用。
        val indicatorWidth = if (liquidGlassIndicatorEnabled) {
            resolveFloatingDockIndicatorHeightDp(
                requestedHeightDp = resolveMatchedLiquidIndicatorHeightDp(railDockWidth.value),
                tabWidthDp = railItemHeight.value,
                geometryMode = FloatingBottomBarGeometryMode.TopNavigation,
                shellHeightDp = railDockWidth.value,
            ).dp
        } else (railDockWidth - nativeIndicatorPadding.start - nativeIndicatorPadding.end).coerceAtLeast(0.dp)
        val indicatorHeight = if (liquidGlassIndicatorEnabled) {
            railItemHeight
        } else PartitionSideRailIndicatorHeight
        val indicatorHorizontalPadding = if (liquidGlassIndicatorEnabled) {
            val inset = ((railDockWidth - indicatorWidth) / 2).coerceAtLeast(0.dp)
            PartitionSideRailIndicatorHorizontalPadding(inset, inset)
        } else nativeIndicatorPadding
        val railIndicatorShape = if (liquidGlassIndicatorEnabled) {
            GlassCapsuleShape
        } else resolveSharedBottomBarCapsuleShape()
        val railGeometry = if (liquidGlassIndicatorEnabled) {
            resolveFloatingDockIndicatorGeometry(
                shellHeightDp = railDockWidth.value,
                indicatorHeightDp = indicatorWidth.value,
                geometryMode = FloatingBottomBarGeometryMode.TopNavigation,
            )
        } else indicatorGeometry
        val railDragScaleTarget = railGeometry.pressedScale
        SideEffect { dampedDragAnimation.pressedScale = railDragScaleTarget }
        val currentIndicatorOffsetPxProvider = {
            val naturalTop = railOffset(dampedDragAnimation.value)
            if (liquidGlassIndicatorEnabled && dampedDragAnimation.isDragging) {
                val scaledHeight = with(density) { indicatorHeight.toPx() } *
                    maxOf(1f, dampedDragAnimation.scaleX, dampedDragAnimation.scaleY)
                resolvePartitionRailDragCenter(
                    naturalTop + itemHeightPx / 2f, holder.totalHeightPx, scaledHeight,
                ) - itemHeightPx / 2f
            } else naturalTop
        }
        val fullIndicatorLensSpec = resolveBottomBarBackdropPresetIndicatorLens(progress = 1f)
        val captureSafeInset = resolveBottomBarCaptureSafeInsetDp(
            indicatorWidthDp = indicatorWidth.value,
            refractionHeightDp = fullIndicatorLensSpec.refractionHeightDp,
            refractionAmountDp = fullIndicatorLensSpec.refractionAmountDp,
            panelOffsetDp = 0f,
            dragScaleTarget = railDragScaleTarget,
        ).dp
        val globalDragFeedbackEnabled =
            com.android.purebilibili.core.ui.LocalAppThemeConfig.current.globalDragFeedbackEnabled
        // 扩大滚动效果的横向绘制边界，再还原内部布局宽度；玻璃关闭时保持原生边界。
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(
                    if (liquidGlassIndicatorEnabled) {
                        Modifier.bottomBarMatchedCaptureOverflow(
                            horizontalInset = captureSafeInset,
                            verticalInset = captureSafeInset,
                        )
                    } else Modifier
                )
                .overscroll(railOverscrollEffect)
                .then(
                    if (liquidGlassIndicatorEnabled) Modifier.padding(captureSafeInset)
                    else Modifier
                )
                .then(
                    if (liquidGlassIndicatorEnabled && railHighlight != null && globalDragFeedbackEnabled) {
                        Modifier.graphicsLayer {
                            translationX = resolveDockDragTranslationPx(
                                crossAxisExtentPx = size.width,
                                dragPx = railHighlight.offset.x,
                            )
                        }
                    } else Modifier,
                ),
        ) {
            val qualityTier = com.android.purebilibili.core.ui.liquidglass.policy.LocalGlassQualityTier.current.value
            val globalWallpaperSource = LocalGlobalWallpaperBackdropSource.current
            val globalWallpaperVisible = LocalGlobalWallpaperBackdropVisible.current
            val hasReadyWallpaper = globalWallpaperSource?.takeIf {
                globalWallpaperVisible && it.isReady
            } != null || LocalHomeWallpaperBackdrop.current != null
            val sideRailIndicatorActive by remember(dampedDragAnimation, animate, visualWorkActive) {
                derivedStateOf(structuralEqualityPolicy()) {
                    animate && visualWorkActive && (
                        dampedDragAnimation.isDragging ||
                            dampedDragAnimation.pressProgress > 0.001f ||
                            abs(dampedDragAnimation.velocity) > 0.01f ||
                            abs(dampedDragAnimation.value - dampedDragAnimation.targetValue) > 0.01f
                        )
                }
            }
            val backdropPlan = resolvePartitionSideRailBackdropPlan(
                liquidGlassEnabled = liquidGlassIndicatorEnabled,
                recordingAllowed = com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current,
                lowBlurBudgetForced = com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced(),
                allowsRealtimeBackdrop = qualityTier.allowsRealtimeBackdrop,
                allowsRefraction = qualityTier.allowsRefraction,
                hasWallpaperBackdrop = hasReadyWallpaper,
                indicatorActive = sideRailIndicatorActive,
            )
            val recordGlass = backdropPlan.recordGlass
            val glassPageSource = if (backdropPlan.recordFallbackPage) {
                rememberChromeBackdropSource(drawContentToScreen = false)
            } else null
            val glassContentSource = if (backdropPlan.allocateContentStripSource) {
                rememberChromeBackdropSource(
                    drawContentToScreen = false,
                    recordingEnabled = backdropPlan.recordContentStrip,
                )
            } else null
            val wallpaperBackdrop = if (recordGlass) {
                globalWallpaperSource?.takeIf {
                    globalWallpaperVisible && it.isReady
                }?.backdrop ?: LocalHomeWallpaperBackdrop.current
            } else null
            // Only wallpaper/background siblings are safe sources: the enclosing page records
            // this indicator too. Keep the original native capture path when glass is disabled.
            val sampledPageBackdrop = wallpaperBackdrop ?: glassPageSource?.backdrop
            val sampledContentBackdrop = if (backdropPlan.recordContentStrip) glassContentSource?.backdrop else null
            val combinedBackdrop = if (sampledPageBackdrop != null && sampledContentBackdrop != null) {
                rememberCombinedBackdrop(sampledPageBackdrop, sampledContentBackdrop)
            } else null
            // Reserve the same overflow as the home dock so the indicator lens can
            // sample pixels just outside the rail bounds without clipping.
            // 不要把按压高光画进底层页面源：高光会被外壳顶部/底部半圆弧的强折射二次扭曲成黑弯月。
            if (glassPageSource != null) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .bottomBarMatchedCaptureOverflow(captureSafeInset)
                        .then(glassPageSource.modifier)
                        .background(AppSurfaceTokens.background())
                )
            }

            if (liquidGlassIndicatorEnabled) {
                val darkTheme = com.android.purebilibili.core.ui.isAppInDarkTheme()
                val dockTuning = resolveAndroidNativeBottomBarTuning(blurEnabled = recordGlass, darkTheme = darkTheme)
                val dockContainerColor = resolveAndroidNativeFloatingBottomBarContainerColor(
                    surfaceColor = AppSurfaceTokens.cardContainer(),
                    tuning = dockTuning,
                    glassEnabled = recordGlass,
                    blurEnabled = recordGlass,
                    blurIntensity = com.android.purebilibili.core.ui.blur.currentUnifiedBlurIntensity(),
                    liquidGlassPreset = liquidGlassPreset,
                    liquidGlassTuning = liquidGlassTuning,
                    globalWallpaperVisible = globalWallpaperVisible,
                )
                // 外壳只采样独立背景源，不采样自身、分类文字或选中指示器。
                // 窄侧栏以实际宽度限制折射强度；无壁纸纯色背景时进一步收敛外壳折射，
                // 避免顶部/底部半圆弧把外部黑边折成月牙状暗影。
                val effectiveShellLensIntensity = if (wallpaperBackdrop != null) {
                    dockShellLensIntensity
                } else {
                    dockShellLensIntensity * 0.45f
                }
                val shellBloomDp = resolveCompactDockPressBloomDp(railDockWidth.value) * DOCK_SHELL_ELASTIC_GAIN
                Box(
                    Modifier
                        .matchParentSize()
                        .biliPaiFloatingDockShell(
                            backdrop = sampledPageBackdrop,
                            containerColor = dockContainerColor,
                            pressProgress = 0f,
                            shape = railIndicatorShape,
                            enabled = sampledPageBackdrop != null,
                            lensIntensity = effectiveShellLensIntensity,
                            liquidGlassTuning = liquidGlassTuning,
                            interactionLayerBlock = if (animate && visualWorkActive) {
                                {
                                    scaleY = resolveVerticalDockShellStretchScale(
                                        size.height, shellBloomDp.dp.toPx(), dampedDragAnimation.pressProgress,
                                    )
                                }
                            } else null,
                            readabilitySurfaceColor = AppSurfaceTokens.background(),
                        ),
                )
                // 与顶部标签栏保持一致：隐藏采样带按完整侧栏宽度录制玻璃、文字、高光与壳体边缘轮廓，
                // 避免指示器放大后壳体左右亮边断裂或只采到纯灰导致色散不可见；条目内边距与可见列表 1:1 对齐。
                // 此层不显示到屏幕，也不回采可见外壳或移动指示器。
                if (glassContentSource != null && sampledPageBackdrop != null && backdropPlan.recordContentStrip) Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight(align = Alignment.Top, unbounded = true)
                        .clearAndSetSemantics {}
                        .graphicsLayer {
                            translationY = railOffset(0f)
                            clip = false
                        }
                        .then(glassContentSource.modifier)
                        .biliPaiFloatingDockCaptureSurface(
                            backdrop = sampledPageBackdrop,
                            containerColor = dockContainerColor,
                            shape = railIndicatorShape,
                            liquidGlassTuning = liquidGlassTuning,
                        )
                        .drawWithContent {
                            drawContent()
                            val strokePx = 1.5.dp.toPx()
                            val rimColor = if (darkTheme) {
                                Color.White.copy(alpha = 0.55f)
                            } else {
                                Color.White.copy(alpha = 0.72f)
                            }
                            drawLine(
                                color = rimColor,
                                start = Offset(strokePx * 0.5f, 0f),
                                end = Offset(strokePx * 0.5f, size.height),
                                strokeWidth = strokePx,
                            )
                            drawLine(
                                color = rimColor,
                                start = Offset(size.width - strokePx * 0.5f, 0f),
                                end = Offset(size.width - strokePx * 0.5f, size.height),
                                strokeWidth = strokePx,
                            )
                        }
                        .then(railHighlight?.modifier ?: Modifier),
                    verticalArrangement = Arrangement.spacedBy(PartitionSideRailItemSpacing),
                ) {
                    partitions.forEach { partition ->
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(railItemHeight)
                                .padding(horizontal = railHorizontalInset),
                            contentAlignment = Alignment.Center,
                        ) {
                            PartitionSideRailItem(
                                partition = partition,
                                selected = true,
                                selectionProgress = 1f,
                                showIcon = showIcon,
                                showText = showText,
                                iconFamily = iconFamily,
                                onClick = {},
                                interactive = false,
                                contentColorOverride = AppContentColors.selectionAccent(liquidGlassIndicatorEnabled),
                                itemHeight = railItemHeight,
                            )
                        }
                    }
                }
            }
            LazyColumn(
                state = listState,
                // The list still handles scroll/fling events; only the outer rail renders overscroll.
                overscrollEffect = listOverscrollEffect,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(if (liquidGlassIndicatorEnabled) 0f else 2f)
                    .then(
                        if (liquidGlassIndicatorEnabled) {
                            Modifier
                                .clip(railIndicatorShape)
                                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                .drawWithContent {
                                    drawContent()
                                    val fadePx = 16.dp.toPx().coerceAtMost(size.height * 0.25f)
                                    if (fadePx > 0f && listState.canScrollBackward) {
                                        drawRect(
                                            brush = Brush.verticalGradient(
                                                colors = listOf(Color.Transparent, Color.Black),
                                                startY = 0f,
                                                endY = fadePx,
                                            ),
                                            size = androidx.compose.ui.geometry.Size(size.width, fadePx),
                                            blendMode = BlendMode.DstIn,
                                        )
                                    }
                                    if (fadePx > 0f && listState.canScrollForward) {
                                        val startY = size.height - fadePx
                                        drawRect(
                                            brush = Brush.verticalGradient(
                                                colors = listOf(Color.Black, Color.Transparent),
                                                startY = startY,
                                                endY = size.height,
                                            ),
                                            topLeft = Offset(0f, startY),
                                            size = androidx.compose.ui.geometry.Size(size.width, fadePx),
                                            blendMode = BlendMode.DstIn,
                                        )
                                    }
                                }
                        } else Modifier
                    )
                    .then(railHighlight?.modifier ?: Modifier),
                contentPadding = railContentPadding,
                verticalArrangement = Arrangement.spacedBy(PartitionSideRailItemSpacing)
            ) {
                itemsIndexed(
                    items = partitions,
                    key = { _, partition -> partition.id },
                    contentType = { _, _ -> "partition" },
                ) { index, partition ->
                    val isSelected = partition.id == selectedId
                    val selectionProgress by remember(dampedDragAnimation, index) {
                        derivedStateOf(structuralEqualityPolicy()) {
                            resolvePartitionSideRailItemSelectionProgress(index, dampedDragAnimation.value)
                        }
                    }
                    PartitionSideRailItem(
                        partition = partition,
                        itemHeight = railItemHeight,
                        selected = isSelected,
                        selectionProgress = selectionProgress,
                        showIcon = showIcon,
                        showText = showText,
                        iconFamily = iconFamily,
                        selectedAccent = AppContentColors.selectionAccent(liquidGlassIndicatorEnabled),
                        onClick = { activatePartition(index) },
                        modifier = if (!liquidGlassIndicatorEnabled && isSelected) {
                            dampedDragAnimation.verticalModifier
                        } else Modifier,
                    )
                }
            }

            PartitionSideRailMovingIndicator(
                dragAnimation = dampedDragAnimation,
                itemHeightPx = itemHeightPx,
                indicatorHeight = indicatorHeight,
                indicatorShape = railIndicatorShape,
                dragScaleTarget = railDragScaleTarget,
                indicatorOffsetPxProvider = currentIndicatorOffsetPxProvider,
                indicatorWidth = indicatorWidth,
                dockWidth = railDockWidth,
                liquidGlassIndicatorEnabled = liquidGlassIndicatorEnabled,
                indicatorEffectsEnabled = liquidGlassIndicatorEnabled && animate && visualWorkActive && recordGlass,
                liquidGlassPreset = liquidGlassPreset,
                liquidGlassTuning = liquidGlassTuning,
                contentBackdrop = combinedBackdrop,
                backdrop = sampledPageBackdrop,
                horizontalPadding = indicatorHorizontalPadding,
                interactionModifier = if (liquidGlassIndicatorEnabled) {
                    dampedDragAnimation.verticalModifier.clickable(
                        interactionSource = null,
                        indication = null,
                        role = Role.Tab,
                        onClick = {
                            activatePartition(selectedIndex)
                        },
                    ).clearAndSetSemantics {}
                } else Modifier,
                modifier = Modifier.matchParentSize().drawWithContent {
                    // 横向允许按压放大跨出壳体左右边沿产生色散；纵向限制在侧栏胶囊范围内，
                    // 防止列表滚动把选中项移出视口后，指示器飞出顶部盖住状态栏或飞出底部盖住底栏。
                    val verticalOverflowPx = resolvePartitionSideRailIndicatorVerticalClipOverflowPx(
                        pressProgress = dampedDragAnimation.pressProgress,
                        indicatorHeightPx = itemHeightPx,
                    )
                    clipRect(
                        left = -size.width,
                        right = size.width * 2f,
                        top = -verticalOverflowPx,
                        bottom = size.height + verticalOverflowPx,
                    ) {
                        this@drawWithContent.drawContent()
                    }
                }
            )
        }
    }
}

@Composable
private fun PartitionSideRailMovingIndicator(
    dragAnimation: DampedDragAnimation,
    itemHeightPx: Float,
    indicatorHeight: androidx.compose.ui.unit.Dp,
    indicatorShape: androidx.compose.ui.graphics.Shape,
    dragScaleTarget: Float,
    indicatorOffsetPxProvider: () -> Float,
    indicatorWidth: androidx.compose.ui.unit.Dp,
    dockWidth: androidx.compose.ui.unit.Dp,
    liquidGlassIndicatorEnabled: Boolean,
    indicatorEffectsEnabled: Boolean,
    liquidGlassPreset: BottomBarLiquidGlassPreset,
    liquidGlassTuning: LiquidGlassTuning,
    contentBackdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
    backdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
    horizontalPadding: PartitionSideRailIndicatorHorizontalPadding,
    interactionModifier: Modifier = Modifier,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val selectionIndicatorStyle = resolveHomeSelectionIndicatorStyle(
        uiStyle = LocalAppUiStyle.current,
        liquidGlassEnabled = liquidGlassIndicatorEnabled,
    )
    if (selectionIndicatorStyle == HomeSelectionIndicatorStyle.MD3_UNDERLINE) {
        Box(modifier = modifier) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        translationX = with(density) { horizontalPadding.start.toPx() }
                        translationY = indicatorOffsetPxProvider()
                    }
                    .width(indicatorWidth)
                    .height(with(density) { itemHeightPx.toDp() })
                    .then(interactionModifier),
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .offset(x = PartitionSideRailMd3UnderlineStartPadding)
                        .width(PartitionSideRailMd3UnderlineWidth)
                        .height(PartitionSideRailMd3UnderlineHeight)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(AppContentColors.accent()),
                )
            }
        }
        return
    }

    val shape = indicatorShape
    val isDarkTheme = com.android.purebilibili.core.ui.isAppInDarkTheme()
    val qualityTier = com.android.purebilibili.core.ui.liquidglass.policy.LocalGlassQualityTier.current.value
    val opticalBackdrop = if (shouldUseBottomBarCombinedIndicatorBackdrop(liquidGlassPreset)) {
        contentBackdrop
    } else backdrop
    val indicatorHeightPx = with(density) { indicatorHeight.toPx() }
    val centeringOffsetPx = ((itemHeightPx - indicatorHeightPx) / 2f).coerceAtLeast(0f)
    val idleColor = resolveAndroidNativeIdleIndicatorSurfaceColor(darkTheme = isDarkTheme)
    Box(modifier = modifier) {
        if (!liquidGlassIndicatorEnabled || opticalBackdrop == null || !qualityTier.allowsRealtimeBackdrop) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        translationX = horizontalPadding.start.toPx()
                        translationY = indicatorOffsetPxProvider() + centeringOffsetPx
                    }
                    .size(indicatorWidth, indicatorHeight)
                    .then(
                        if (liquidGlassIndicatorEnabled) {
                            Modifier
                                .clip(shape)
                                .drawBehind {
                                    drawHomeIndicatorSurface(
                                        progress = 0f,
                                        darkTheme = isDarkTheme,
                                        idleColor = idleColor,
                                    )
                                }
                        } else {
                            Modifier.background(AppInteractionColors.miuixNavigationBarIndicatorColor(), shape)
                        }
                    ),
            )
        } else {
            val effectiveIndicatorEffectsEnabled = indicatorEffectsEnabled && qualityTier.allowsRefraction
            val motionSpec = remember { resolveSegmentedControlMotionSpec() }
            val pressProgress = dragAnimation.pressProgress
            val refractionMotionProfile = resolveBottomBarRefractionMotionProfile(
                position = dragAnimation.value,
                velocity = dragAnimation.velocity,
                isDragging = dragAnimation.isDragging,
                motionSpec = motionSpec
            )
            val motionProgress = resolveSegmentedControlMotionProgress(
                pressProgress = pressProgress,
                refractionProgress = refractionMotionProfile.progress,
                tapPressRefractionEnabled = true
            )
            val indicatorLensSpec = resolveBottomBarBackdropPresetIndicatorLens(
                progress = pressProgress
            )
            Box(
                modifier = Modifier.graphicsLayer {
                    translationY = indicatorOffsetPxProvider() + centeringOffsetPx
                }
            ) {
                BottomBarMatchedLiquidIndicator(
                    visible = true,
                    dockContentAlpha = 1f,
                    indicatorTranslationXPx = with(density) { horizontalPadding.start.toPx() },
                    indicatorPanelOffsetPx = 0f,
                    indicatorWidth = indicatorWidth,
                    indicatorHeight = indicatorHeight,
                    shellShape = shape,
                    liquidGlassPreset = liquidGlassPreset,
                    contentBackdrop = contentBackdrop,
                    backdrop = backdrop,
                    indicatorLensSpec = indicatorLensSpec,
                    liquidGlassTuning = liquidGlassTuning,
                    effectivePressProgress = pressProgress,
                    indicatorIdleSurfaceColor = idleColor,
                    glassEnabled = true,
                    indicatorEffectsEnabled = effectiveIndicatorEffectsEnabled,
                    motionProgress = motionProgress,
                    velocityItemsPerSecond = dragAnimation.velocity,
                    isDragging = dragAnimation.isDragging,
                    indicatorLayerScaleProgress = 0f,
                    dragScaleTarget = dragScaleTarget,
                    bottomBarMotionSpec = motionSpec,
                    isDarkTheme = isDarkTheme,
                    orientation = BottomBarLiquidOrientation.VERTICAL,
                    opticalShellExtentDp = dockWidth.value,
                    indicatorScaleTransformProvider = {
                        BottomBarIndicatorLayerTransform(scaleX = dragAnimation.scaleX, scaleY = dragAnimation.scaleY)
                    },
                    wobblePosition = { dragAnimation.value },
                    wobbleSelection = { dragAnimation.targetValue.roundToInt() },
                    wobbleReady = { dragAnimation.isReadyForRecoil },
                    wobbleLastIndex = dragAnimation.valueRange.endInclusive.roundToInt(),
                    indicatorAlignment = Alignment.TopStart,
                    interactionModifier = Modifier,
                )
            }
        }
        Box(
            modifier = Modifier
                .graphicsLayer {
                    translationX = horizontalPadding.start.toPx()
                    translationY = indicatorOffsetPxProvider() + centeringOffsetPx
                }
                .size(indicatorWidth, indicatorHeight)
                .then(interactionModifier)
        )
    }
}

@Composable
private fun PartitionSideRailItem(
    partition: PartitionCategory,
    selected: Boolean,
    selectionProgress: Float,
    showIcon: Boolean,
    showText: Boolean,
    iconFamily: AppSemanticIconFamily,
    onClick: () -> Unit,
    interactive: Boolean = true,
    contentColorOverride: Color? = null,
    selectedAccent: Color? = null,
    itemHeight: androidx.compose.ui.unit.Dp = PartitionSideRailItemHeight,
    modifier: Modifier = Modifier,
) {
    // Glass uses the exact custom accent; native MD3/Miuix retain their existing palette.
    val selectedColor = selectedAccent ?: AppContentColors.accent()
    val unselectedColor = AppContentColors.secondaryText()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val clampedSelectionProgress = selectionProgress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(itemHeight)
            .clip(resolveSharedBottomBarCapsuleShape())
            .then(
                if (interactive) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )
    ) {
        Column(
            modifier = Modifier
                .matchParentSize()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            val contentColor = contentColorOverride ?: when {
                clampedSelectionProgress > 0f -> lerp(
                    unselectedColor,
                    selectedColor,
                    clampedSelectionProgress
                )
                pressed -> AppContentColors.primaryText()
                else -> unselectedColor
            }
            if (showIcon) {
                AppIcon(
                    imageVector = resolvePartitionSideRailIcon(
                        partitionId = partition.id,
                        iconFamily = iconFamily,
                        selected = selected || clampedSelectionProgress > 0.5f,
                    ),
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(if (showText) 18.dp else 24.dp)
                )
            }
            if (showIcon && showText) {
                Spacer(modifier = Modifier.height(1.dp))
            }
            if (showText) {
                val fontScale = LocalDensity.current.fontScale.coerceAtLeast(0.01f)
                AppText(
                    text = partition.localizedName(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    style = com.android.purebilibili.core.ui.appTextStyleWithLineHeightStyle(
                        com.android.purebilibili.feature.home.components.DockLabelLineHeightStyle
                    ),
                    fontSize = com.android.purebilibili.feature.home.components.resolveFloatingDockLabelFontSize(
                        showIcon = showIcon,
                        showText = true,
                        fontScale = fontScale,
                    ),
                    lineHeight = com.android.purebilibili.feature.home.components.resolveFloatingDockLabelLineHeight(
                        showIcon = showIcon,
                        fontScale = fontScale,
                    ),
                    fontWeight = if (selected || clampedSelectionProgress > 0.5f) {
                        FontWeight.SemiBold
                    } else {
                        FontWeight.Medium
                    },
                    color = contentColor,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

internal fun shouldStartPartitionSideRailIndicatorDrag(
    pointerY: Float,
    indicatorTopPx: Float,
    indicatorHeightPx: Float
): Boolean {
    if (indicatorHeightPx <= 0f) return false
    return pointerY in indicatorTopPx..(indicatorTopPx + indicatorHeightPx)
}

internal fun resolvePartitionSideRailInteractiveHighlightPosition(
    railWidthPx: Float,
    indicatorOffsetPx: Float,
    itemHeightPx: Float,
): Offset = Offset(
    x = railWidthPx / 2f,
    y = indicatorOffsetPx + itemHeightPx / 2f,
)

internal fun resolvePartitionSideRailIndicatorOffsetPx(
    indicatorPosition: Float,
    firstVisibleItemIndex: Int,
    firstVisibleItemScrollOffsetPx: Int,
    contentTopPaddingPx: Float,
    itemSlotHeightPx: Float
): Float {
    return contentTopPaddingPx +
        indicatorPosition * itemSlotHeightPx -
        firstVisibleItemIndex * itemSlotHeightPx -
        firstVisibleItemScrollOffsetPx
}

/** Use an actual measured row rather than reconstructing the entire lazy list's scroll. */
internal fun resolvePartitionSideRailMeasuredOffsetPx(
    indicatorPosition: Float,
    anchorIndex: Int,
    anchorOffsetPx: Int,
    viewportStartOffsetPx: Int,
    measuredSlotHeightPx: Float,
): Float = anchorOffsetPx - viewportStartOffsetPx +
    (indicatorPosition - anchorIndex) * measuredSlotHeightPx

internal fun resolvePartitionSideRailItemSelectionProgress(
    itemIndex: Int,
    indicatorPosition: Float
): Float {
    return (1f - abs(indicatorPosition - itemIndex.toFloat())).coerceIn(0f, 1f)
}

internal fun resolvePartitionVideoListPushPx(
    pressProgress: Float,
    dragOffsetPx: Float,
    itemSlotHeightPx: Float,
    maxPushPx: Float
): Float {
    if (maxPushPx <= 0f) return 0f
    val dragProgress = if (itemSlotHeightPx > 0f) {
        (abs(dragOffsetPx) / itemSlotHeightPx).coerceIn(0f, 1f)
    } else {
        0f
    }
    val progress = max(pressProgress.coerceIn(0f, 1f), dragProgress * 0.65f)
    return maxPushPx * EaseOut.transform(progress)
}

private class PartitionSideRailDragHolder {
    var instance: DampedDragAnimation? = null
    var itemSlotHeightPx: Float = 0f
    var itemHeightPx: Float = 0f
    var totalHeightPx: Float = 0f
    var contentTopPaddingPx: Float = 0f
    var contentBottomPaddingPx: Float = 0f
    var dragCenterY by mutableFloatStateOf(Float.NaN)
}

@Composable
private fun PartitionVideoList(
    state: PartitionFeedUiState,
    listState: androidx.compose.foundation.lazy.LazyListState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues,
    onVideoClick: (VideoItem) -> Unit
) {
    val context = LocalContext.current
    val showUpBadges by SettingsManager
        .getHomeUpBadgesVisible(context)
        .collectAsStateWithLifecycle(initialValue = false)
    val homeDurationStyle by SettingsManager
        .getHomeDurationStyle(context)
        .collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.store.HomeDurationStyle.OUTSIDE_COVER)
    val showHomePublishTime by SettingsManager
        .getHomePublishTimeVisible(context)
        .collectAsStateWithLifecycle(initialValue = true)
    val sharedTransitionEnabled = LocalSharedTransitionEnabled.current
    val sourceCaptureEnabled = sharedTransitionEnabled || LocalSystemVideoCardCaptureEnabled.current
    val sharedElementSourceRoute = LocalVideoCardSharedElementSourceRoute.current
        ?.takeIf { it.isNotBlank() }
        ?: "partition"
    when {
        state.videos.isEmpty() && state.isLoading -> {
            BoxWithConstraints(modifier = modifier.fillMaxHeight().padding(contentPadding)) {
                val partitionCoverAspectRatio = com.android.purebilibili.core.ui.videoCardCoverAspectRatio()
                ContentMediaListSkeleton(
                    modifier = Modifier.fillMaxSize(),
                    itemCount = 8,
                    contentPadding = PaddingValues(0.dp),
                    mediaRowCoverWidth = resolvePlainHorizontalVideoCoverWidthDp(maxWidth.value, partitionCoverAspectRatio).dp,
                    mediaRowCoverAspectRatio = partitionCoverAspectRatio,
                    mediaRowContentPadding = PaddingValues(vertical = 6.dp),
                    mediaRowContentGap = 10.dp,
                )
            }
        }
        state.videos.isEmpty() && state.error != null -> {
            Box(modifier = modifier.fillMaxHeight()) {
                AppText(
                    text = state.error,
                    modifier = Modifier.align(Alignment.Center),
                    color = AppContentColors.error()
                )
            }
        }
        else -> {
            LazyColumn(
                state = listState,
                modifier = modifier
                    .fillMaxHeight(),
                contentPadding = contentPadding,
                // 剧集卡片带完整背景，需要独立卡片间距；普通透明视频行保留紧凑间距。
                // 这是内容类型差异，玻璃、MD3、Miuix 共用，不修改各材质的卡片内部尺寸。
                verticalArrangement = Arrangement.spacedBy(
                    if (resolvePartitionBangumiType(state.selectedPartition.id) != null) 12.dp else 2.dp
                )
            ) {
                itemsIndexed(
                    items = state.videos,
                    key = { index, video ->
                        resolveIndexedVideoLazyKey(
                            namespace = "partition_feed_item",
                            index = index,
                            bvid = video.bvid,
                            aid = video.aid,
                            cid = video.cid
                        )
                    },
                    contentType = { _, video -> if (video.contentType == "pgc_rank") "pgc_rank" else "video" },
                ) { _, video ->
                    if (video.contentType == "pgc_rank") {
                        PartitionSeasonRankCard(video = video, onClick = { onVideoClick(video) })
                    } else HomeStyleSingleColumnVideoCard(
                        video = video,
                        sourceRoute = sharedElementSourceRoute,
                        transitionEnabled = sharedTransitionEnabled,
                        sourceCaptureEnabled = sourceCaptureEnabled,
                        showUpBadge = showUpBadges,
                        durationStyle = homeDurationStyle,
                        showPublishTime = showHomePublishTime,
                        transparentCardBackground = true,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onVideoClick(video) },
                    )
                }

                if (state.isLoading) {
                    item(key = "partition_loading_more") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AdaptiveLoadingIndicator(size = 24.dp)
                        }
                    }
                }
            }
        }
    }
}

/** 剧集榜单条目展示海报、更新进度、播放量和追剧量，点击进入该剧集详情。 */
@Composable
internal fun PartitionSeasonRankCard(
    video: VideoItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    // 剧集榜单共用系统窗口来源登记，覆盖番剧、国创、影视与纪录片；不改变卡片材质和布局。
    val transition = com.android.purebilibili.feature.bangumi.rememberBangumiCardTransition(
        seasonId = video.id,
        onClick = onClick,
    )
    // AppText 按主题读取自身默认样式，不能仅依赖父级 Material ProvideTextStyle。
    // 在入口显式分配标题、更新信息和统计字阶，两种材质及原生主题共用。
    val typography = com.android.purebilibili.feature.home.components.cards.horizontalVideoCardTypography()
    com.android.purebilibili.feature.personal.PersonalMediaCardFrame(
        modifier = modifier,
        coverAspectRatio = 3f / 4f,
        allowPortraitCover = true,
        onClick = transition.onClick,
        nativeSnapshotModifier = transition.modifier,
        headlineContent = {
            AppText(
                text = video.title,
                style = typography.title,
                color = AppContentColors.primaryText(),
                maxLines = com.android.purebilibili.core.ui.videoCardTitleMaxLines(),
                overflow = com.android.purebilibili.core.ui.videoCardTitleOverflow(),
            )
        },
        supportingContent = {
            if (video.owner.name.isNotBlank()) {
                AppText(
                    text = video.owner.name,
                    style = typography.author,
                    color = AppContentColors.secondaryText(),
                )
            }
            AppText(
                text = stringResource(R.string.w10v_part_views_follow_fmt, com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, video.stat.view.toLong()), com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, video.stat.favorite.toLong())),
                style = typography.statistic,
                color = AppContentColors.secondaryText(),
            )
        },
        coverContent = {
            com.android.purebilibili.core.ui.components.PageAwareAsyncImage(
                model = video.pic,
                contentDescription = video.title,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        },
    )
}

/** 指示器纵向留在视口内；横向膨胀不受此约束影响。 */
internal fun resolvePartitionRailDragCenter(center: Float, viewportHeight: Float, indicatorHeight: Float): Float {
    val height = viewportHeight.coerceAtLeast(0f)
    val half = (indicatorHeight.coerceAtLeast(0f) / 2f + 4f).coerceAtMost(height / 2f)
    return center.coerceIn(half, height - half)
}

internal fun resolvePartitionRailEdgeScrollFraction(
    center: Float,
    viewportHeight: Float,
    edgeSize: Float,
    canScrollBackward: Boolean,
    canScrollForward: Boolean,
): Float {
    val fraction = resolveDockDragEdgeScrollFraction(center, viewportHeight, edgeSize)
    return if ((fraction < 0f && canScrollBackward) || (fraction > 0f && canScrollForward)) fraction else 0f
}

internal data class PartitionSideRailBackdropPlan(
    val recordGlass: Boolean,
    val recordFallbackPage: Boolean,
    val allocateContentStripSource: Boolean,
    val recordContentStrip: Boolean,
)

/**
 * 统一决策分区侧边栏的离屏录制计划：
 * - 低预算或质量档位禁止实时背景时彻底停录；
 * - 已有就绪全局壁纸时不再额外录制无消费者的纯色回退层；
 * - 仅在允许折射且指示器运动活跃时录制内容采样带。
 */
internal fun resolvePartitionSideRailBackdropPlan(
    liquidGlassEnabled: Boolean,
    recordingAllowed: Boolean,
    lowBlurBudgetForced: Boolean,
    allowsRealtimeBackdrop: Boolean,
    allowsRefraction: Boolean,
    hasWallpaperBackdrop: Boolean,
    indicatorActive: Boolean,
): PartitionSideRailBackdropPlan {
    val recordGlass = liquidGlassEnabled &&
        recordingAllowed &&
        !lowBlurBudgetForced &&
        allowsRealtimeBackdrop
    if (!recordGlass) {
        return PartitionSideRailBackdropPlan(
            recordGlass = false,
            recordFallbackPage = false,
            allocateContentStripSource = false,
            recordContentStrip = false,
        )
    }
    return PartitionSideRailBackdropPlan(
        recordGlass = true,
        recordFallbackPage = !hasWallpaperBackdrop,
        allocateContentStripSource = allowsRefraction,
        recordContentStrip = allowsRefraction && indicatorActive,
    )
}

/**
 * 静止时纵向裁切严格贴合侧栏胶囊（0px 溢出），防止选中项滑出视口后指示器飞到状态栏或底栏；
 * 仅在按压放大期间允许少量纵向膨胀余量。
 */
internal fun resolvePartitionSideRailIndicatorVerticalClipOverflowPx(
    pressProgress: Float,
    indicatorHeightPx: Float,
): Float {
    val pressed = pressProgress.coerceIn(0f, 1f)
    if (pressed <= 0.001f || indicatorHeightPx <= 0f) return 0f
    return indicatorHeightPx * 0.22f * pressed
}
