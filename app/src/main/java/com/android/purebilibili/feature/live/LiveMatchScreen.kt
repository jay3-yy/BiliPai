package com.android.purebilibili.feature.live

import com.android.purebilibili.app.StatusBarScrollableContent

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.ImmersiveAppScaffold
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.data.model.response.LiveMatchContest
import com.android.purebilibili.data.model.response.LiveMatchTeam
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.NavigationControlMotionGroup
import com.android.purebilibili.navigation3.rememberSystemWindowControlNeighborModifier
import com.android.purebilibili.navigation3.rememberSystemWindowNavigationControl
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import com.android.purebilibili.core.ui.components.AppLazyVerticalGrid as LazyVerticalGrid
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

@Composable
fun LiveMatchScreen(
    onBack: () -> Unit,
    onLiveClick: (Long, String, String) -> Unit,
    onVideoClick: (String) -> Unit,
    onLoginClick: () -> Unit,
    onCommentClick: (Long, Long) -> Unit,
    onEsportsHomeClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val viewModel: LiveMatchViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.start() }
    LiveMatchContent(
        state = state,
        modifier = modifier,
        onBack = onBack,
        onSelectGame = viewModel::selectGame,
        onSelectDate = viewModel::selectDate,
        onRefresh = viewModel::refresh,
        onRetrySeasons = viewModel::loadSeasons,
        onLoadMore = viewModel::loadMore,
        onLiveClick = onLiveClick,
        onVideoClick = onVideoClick,
        onLoginClick = onLoginClick,
        onCommentClick = onCommentClick,
        onEsportsHomeClick = onEsportsHomeClick,
    )
}

@Composable
private fun LiveMatchContent(
    state: LiveMatchUiState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onSelectGame: (Int) -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onRefresh: () -> Unit,
    onRetrySeasons: () -> Unit,
    onLoadMore: () -> Unit,
    onLiveClick: (Long, String, String) -> Unit,
    onVideoClick: (String) -> Unit,
    onLoginClick: () -> Unit,
    onCommentClick: (Long, Long) -> Unit,
    onEsportsHomeClick: () -> Unit,
) {
    var selectedGradeContest by rememberSaveable { mutableLongStateOf(0L) }
    if (selectedGradeContest > 0L) {
        LiveMatchGradeDialog(
            contestId = selectedGradeContest,
            onDismiss = { selectedGradeContest = 0L },
            onLiveClick = onLiveClick,
            onVideoClick = onVideoClick,
            onLoginClick = onLoginClick,
            onCommentClick = onCommentClick,
        )
    }
    var seasonMenu by remember(state.gameId) { mutableStateOf(false) }
    var selectedSeasonId by rememberSaveable { mutableLongStateOf(0L) }
    if (selectedSeasonId > 0L) {
        LiveMatchSeasonSheet(
            seasonId = selectedSeasonId,
            onDismiss = { selectedSeasonId = 0L },
            onLiveClick = { room, title, name -> selectedSeasonId = 0L; onLiveClick(room, title, name) },
            onVideoClick = { bvid -> selectedSeasonId = 0L; onVideoClick(bvid) },
            onLoginClick = { selectedSeasonId = 0L; onLoginClick() },
            onCommentClick = { aid, root -> selectedSeasonId = 0L; onCommentClick(aid, root) },
        )
    }
    val gridState = rememberLazyGridState()
    StatusBarScrollableContent(gridState)
    LaunchedEffect(state.gameId, state.date) { gridState.scrollToItem(0) }
    ImmersiveAppScaffold(
        modifier = modifier,
        blurContentReady = !state.loading,
        topBar = {
            Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
                AppTopBar(
                    title = stringResource(R.string.w12_match_title),
                    navigationIcon = {
                        AppIconButton(onClick = onBack) {
                            AppIcon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.w12_back))
                        }
                    },
                    actions = {
                        AppIconButton(onClick = onEsportsHomeClick) {
                            AppIcon(Icons.Outlined.Public, contentDescription = stringResource(R.string.w12_match_official_home))
                        }
                        AppIconButton(onClick = onRefresh, enabled = !state.loading) {
                            AppIcon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.w12_match_refresh_schedule))
                        }
                    },
                )
                // 赛事分类固定使用当前主题的原生组件，玻璃开关不改变分类栏材质和槽位。
                CompositionLocalProvider(
                    LocalAppThemeConfig provides LocalAppThemeConfig.current.copy(liquidGlassEnabled = false, popupGlassEnabled = false, playerGlassEnabled = false),
                ) {
                    AppNativeTabRow(
                        options = listOf(AppSegmentOption(0, stringResource(R.string.w12_all))) + state.games.map { AppSegmentOption(it.id, it.name) },
                        selectedValue = state.gameId,
                        onSelectionChange = onSelectGame,
                        scrollable = true,
                        indicatorPresentation = AppTabRowIndicatorPresentation.TONAL_PILL,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (state.gameId > 0) {
                    com.android.purebilibili.core.ui.components.AppGlassMenuAnchor(Modifier.padding(horizontal = 16.dp), onOpen = {
                        if (state.seasonsError != null) onRetrySeasons() else seasonMenu = true
                    }, enabled = !state.seasonsLoading) {
                        AppTextButton(enabled = !state.seasonsLoading, onClick = {
                            if (state.seasonsError != null) onRetrySeasons() else seasonMenu = true
                        }) {
                            AppText(when {
                                state.seasonsLoading -> stringResource(R.string.w12_match_loading_seasons)
                                state.seasonsError != null -> stringResource(R.string.w12_match_seasons_retry)
                                else -> stringResource(R.string.w12_match_select_season_rank)
                            })
                        }
                        AppDropdownMenu(expanded = seasonMenu, onDismissRequest = { seasonMenu = false }) {
                            if (state.seasons.isEmpty()) {
                                AppDropdownMenuItem(text = { AppText(stringResource(R.string.w12_match_no_seasons)) }, enabled = false, onClick = {})
                            }
                            state.seasons.forEach { season ->
                                AppDropdownMenuItem(text = { AppText(season.title.ifBlank { stringResource(R.string.w12_match_season_id_fmt, season.id) }) }, onClick = {
                                    seasonMenu = false
                                    selectedSeasonId = season.id
                                })
                            }
                        }
                    }
                }
                if (state.gamesError != null) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        AppText(stringResource(R.string.w12_match_category_load_fallback), modifier = Modifier.weight(1f), color = AppContentColors.secondaryText())
                        AppTextButton(onClick = onRefresh) { AppText(stringResource(R.string.w12_retry)) }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIconButton(onClick = { onSelectDate(state.date.minusDays(1)) }) {
                        AppIcon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = stringResource(R.string.w12_match_prev_day))
                    }
                    AppText(
                        state.date.format(LIVE_MATCH_DATE_FORMATTER),
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                    )
                    AppTextButton(onClick = { onSelectDate(LocalDate.now()) }, enabled = state.date != LocalDate.now()) {
                        AppText(stringResource(R.string.w12_today))
                    }
                    AppIconButton(onClick = { onSelectDate(state.date.plusDays(1)) }) {
                        AppIcon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = stringResource(R.string.w12_match_next_day))
                    }
                }
            }
        },
        containerColor = AppSurfaceTokens.background(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        Box(
            Modifier.fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            contentAlignment = Alignment.TopCenter,
        ) {
            when {
                state.loading -> Box(
                    Modifier.fillMaxSize().padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) { AppCircularProgressIndicator() }
                state.contests.isEmpty() -> Column(
                    Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                ) {
                    AppText(state.error ?: stringResource(R.string.w12_match_no_contests_today), color = AppContentColors.secondaryText())
                    AppButton(onClick = onRefresh) { AppText(stringResource(if (state.error != null) R.string.w12_retry else R.string.w12_match_refresh_contests)) }
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(300.dp),
                    state = gridState,
                    modifier = Modifier.widthIn(max = 1200.dp).fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        end = 16.dp,
                        bottom = maxOf(innerPadding.calculateBottomPadding(), 24.dp),
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.contests, key = { it.id }, contentType = { "match_card" }) { contest ->
                        LiveMatchCard(
                            contest = contest,
                            modifier = Modifier.fillMaxWidth(),
                            onLiveClick = onLiveClick,
                            onVideoClick = onVideoClick,
                            onSeasonClick = { selectedSeasonId = it },
                            onGradesClick = { selectedGradeContest = it },
                            systemWindowTransitions = true,
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(Modifier.fillMaxWidth().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                            state.error?.let { AppText(it, color = AppSurfaceTokens.error()) }
                            if (state.loadingMore) AppCircularProgressIndicator()
                            else if (state.hasMore) AppTextButton(onClick = onLoadMore) {
                                AppText(stringResource(if (state.error != null) R.string.w12_match_retry_load_more else R.string.w12_load_more))
                            }
                        }
                    }
                }
            }
        }
    }
}

private val LIVE_MATCH_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MM月dd日 E", Locale.SIMPLIFIED_CHINESE)
private val LIVE_MATCH_TIME_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm")

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LiveMatchCard(
    contest: LiveMatchContest,
    modifier: Modifier = Modifier,
    onLiveClick: (Long, String, String) -> Unit,
    onVideoClick: (String) -> Unit,
    onSeasonClick: ((Long) -> Unit)? = null,
    onGradesClick: ((Long) -> Unit)? = null,
    // 赛季弹层点播后立即关闭，只有留在原页的赛程卡能承接返回。
    systemWindowTransitions: Boolean = false,
) {
    val title = listOfNotNull(contest.season?.title?.takeIf { it.isNotBlank() }, contest.stage.takeIf { it.isNotBlank() }).joinToString(" · ")
    val playbackBvid = liveMatchPlaybackBvid(contest.playback)
    AppCard(modifier = modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppText(title.ifBlank { stringResource(R.string.w12_match_title) }, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val seasonId = contest.season?.id ?: 0L
            if (seasonId > 0L && onSeasonClick != null) {
                AppTextButton(onClick = { onSeasonClick(seasonId) }) { AppText(stringResource(R.string.w12_match_season_detail_rank)) }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                LiveMatchTeamContent(contest.home, Modifier.weight(1f))
                Column(Modifier.padding(horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val knownScores = contest.homeScore?.takeIf { it >= 0 }?.let { home ->
                        contest.awayScore?.takeIf { it >= 0 }?.let { away -> "$home : $away" }
                    }
                    AppText(if (contest.status in 2..3) knownScores ?: "— : —" else "VS", style = MaterialTheme.typography.titleLarge)
                    AppText(
                        stringResource(when (contest.status) { 1 -> R.string.w12_match_status_not_started; 2 -> R.string.w12_match_status_live; 3 -> R.string.w12_match_status_ended; else -> R.string.w12_match_status_tbd }),
                        color = if (contest.status == 2) AppSurfaceTokens.primary() else AppContentColors.secondaryText(),
                    )
                }
                LiveMatchTeamContent(contest.away, Modifier.weight(1f))
            }
            NavigationControlMotionGroup {
                val sourceShape = if (LocalAppUiStyle.current == AppUiStyle.MIUIX) {
                    RoundedCornerShape(MiuixButtonDefaults.CornerRadius)
                } else {
                    ButtonDefaults.textShape
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AppText(
                        if (contest.startTime > 0) Instant.ofEpochSecond(contest.startTime).atZone(ZoneId.systemDefault())
                            .format(LIVE_MATCH_TIME_FORMATTER) else stringResource(R.string.w12_match_time_tbd),
                        modifier = Modifier.align(Alignment.CenterVertically),
                        color = AppContentColors.secondaryText(),
                    )
                    if (onGradesClick != null && contest.status in 2..3) {
                        AppTextButton(
                            onClick = { onGradesClick(contest.id) },
                            modifier = if (systemWindowTransitions) rememberSystemWindowControlNeighborModifier() else Modifier,
                        ) { AppText(stringResource(R.string.w12_match_rate_btn)) }
                    }
                    if (playbackBvid != null) {
                        val replay = rememberSystemWindowNavigationControl(
                            BiliPaiNavKey.VideoDetail(bvid = playbackBvid).takeIf { systemWindowTransitions },
                            sourceShape,
                        ) { onVideoClick(playbackBvid) }
                        AppTextButton(onClick = replay.onClick, modifier = replay.modifier) { AppText(stringResource(R.string.w12_match_watch_replay)) }
                    }
                    if (contest.liveRoom > 0) {
                        val target = BiliPaiNavKey.Live(roomId = contest.liveRoom.toString(), title = title)
                        val live = rememberSystemWindowNavigationControl(
                            target.takeIf { systemWindowTransitions },
                            sourceShape,
                        ) { onLiveClick(contest.liveRoom, title, "") }
                        AppTextButton(onClick = live.onClick, modifier = live.modifier) {
                            AppText(stringResource(if (contest.status == 2) R.string.w12_match_watch_live else R.string.w12_live_room))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveMatchTeamContent(team: LiveMatchTeam?, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val icon = team?.icon.orEmpty()
        if (icon.isNotBlank()) AsyncImage(
            model = liveMatchImageUrl(icon),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(40.dp),
        ) else Spacer(Modifier.size(40.dp))
        AppText(team?.name?.ifBlank { stringResource(R.string.w12_match_tbd) } ?: stringResource(R.string.w12_match_tbd), maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}
