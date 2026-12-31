package com.android.purebilibili.feature.aicu

import com.android.purebilibili.app.StatusBarScrollableContent

import com.android.purebilibili.core.ui.AppContentColors

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.android.purebilibili.core.ui.common.AppSelectionContainer as SelectionContainer
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.core.store.DataStoreAicuConsentStore
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.ImmersiveAppScaffold as AppScaffold
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.data.model.response.*
import com.android.purebilibili.data.repository.CommentRepository
import com.android.purebilibili.data.repository.AicuRepository
import com.android.purebilibili.feature.video.ui.components.RichCommentText
import com.android.purebilibili.navigation3.BiliPaiNavKey
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.ui.AppDialogAction

@Composable
internal fun AicuRoute(
    uid: Long?,
    initialCategory: AicuCategory,
    onBack: () -> Unit,
    onOpenTarget: (BiliPaiNavKey) -> Unit,
    onOpenLink: (String) -> Unit,
) {
    val context = LocalContext.current
    val factory = remember(context.applicationContext) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                AicuViewModel(
                    AicuRepository(),
                    DataStoreAicuConsentStore(context),
                    trendingLoader = { AicuRepository().getTrending() },
                ) as T
        }
    }
    val model: AicuViewModel = viewModel(factory = factory)
    val state by model.state.collectAsStateWithLifecycle()
    var emoteMap by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val renderEmoteMap = remember(emoteMap) {
        emoteMap.mapValues { (_, url) -> FormatUtils.fixImageUrl(url) }
    }
    val settings by SettingsManager.getHomeSettings(context)
        .map { it as com.android.purebilibili.core.store.HomeSettings? }
        .collectAsStateWithLifecycle(initialValue = null)
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(model, uid, initialCategory) { model.initialize(uid, initialCategory) }
    LaunchedEffect(state.consent) {
        if (state.consent == AicuConsentState.ACCEPTED && emoteMap.isEmpty()) {
            emoteMap = CommentRepository.getEmoteMap()
        }
    }
    LaunchedEffect(owner, model, state.consent) {
        model.setDisclaimerVisible(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(owner, model) {
        fun updateVisibility() {
            val visible = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            model.setForeground(visible)
            model.setDisclaimerVisible(visible)
        }
        val observer = LifecycleEventObserver { _, event ->
            updateVisibility()
            if (event == Lifecycle.Event.ON_STOP) model.cancelQuery()
        }
        owner.lifecycle.addObserver(observer)
        updateVisibility()
        onDispose {
            model.setForeground(false)
            owner.lifecycle.removeObserver(observer)
        }
    }
    DisposableEffect(model) { onDispose { model.leave() } }
    val back = { model.leave(); onBack() }
    AicuScreen(
        state = state,
        liquidEnabled = settings?.otherGlassEnabled == true,
        emoteMap = renderEmoteMap,
        onBack = back,
        onUidChange = model::editUid,
        onCategoryChange = model::selectCategory,
        onFilterChange = model::editFilter,
        onSubmit = model::submit,
        onReset = model::resetFilter,
        onPageChange = model::changePage,
        onCancel = model::cancelQuery,
        onRetry = model::retry,
        onAccept = model::acceptDisclaimer,
        onRetryConsent = { model.initialize(uid, initialCategory) },
        onLoadTrending = model::loadTrending,
        onOpenLink = onOpenLink,
        onOpenRecord = { record ->
            aicuNativeTarget(state.category, record)?.let { target ->
                model.cancelQuery()
                onOpenTarget(target)
            }
        },
        onCopyRecord = { record ->
            val text = buildString {
                append(record.text)
                append("\nUID: ${state.uid}\n${formatAicuTime(record.timestampSeconds)}")
                if (record.id.isNotBlank()) append(localizedString(R.string.w15_aicu_id_line_fmt, "\n记录 ID: ${record.id}", record.id))
                if (record.objectId.isNotBlank()) append(localizedString(R.string.w15_aicu_obj_line_fmt, "\n内容 ID: ${record.objectId}", record.objectId))
                if (record.roomId.isNotBlank()) append(localizedString(R.string.w15_aicu_room_line_fmt, "\n直播间: ${record.roomId}", record.roomId))
                append(localizedString(R.string.w15_aicu_footer_line, "\n数据来自 Aicu，非实时且可能不完整"))
            }
            (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                .setPrimaryClip(ClipData.newPlainText(context.getString(R.string.w15_aicu_clip_label), text))
        },
    )
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun AicuScreen(
    state: AicuUiState,
    liquidEnabled: Boolean,
    emoteMap: Map<String, String> = emptyMap(),
    onBack: () -> Unit,
    onUidChange: (String) -> Unit,
    onCategoryChange: (AicuCategory) -> Unit,
    onFilterChange: (AicuFilter) -> Unit,
    onSubmit: () -> Unit,
    onReset: () -> Unit,
    onPageChange: (Int) -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onAccept: () -> Unit,
    onRetryConsent: () -> Unit,
    onLoadTrending: () -> Unit,
    onOpenRecord: (AicuRecord) -> Unit,
    onOpenLink: (String) -> Unit,
    onCopyRecord: (AicuRecord) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showInformation by remember { mutableStateOf(false) }
    var showTrending by remember { mutableStateOf(false) }
    val loadedPage = state.page
    val records = loadedPage?.records.orEmpty()
    fun startsRoomGroup(index: Int): Boolean = state.category == AicuCategory.LIVE_DANMAKU &&
        (index == 0 || records[index - 1].groupKey != records[index].groupKey)
    val keyboard = LocalSoftwareKeyboardController.current
    val submit = { keyboard?.hide(); onSubmit() }
    AppScaffold(
        modifier = modifier,
        topBar = {
            AppTopBar(
                title = stringResource(R.string.w15_aicu_title),
                navigationIcon = { AppIconButton(onClick = onBack, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                    AppIcon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.w15_back))
                } },
                actions = {
                    AppTextButton(onClick = { showTrending = true; onLoadTrending() }, modifier = Modifier.heightIn(min = 48.dp)) { AppText(stringResource(R.string.w15_aicu_trending)) }
                    AppTextButton(onClick = { showInformation = true }, modifier = Modifier.heightIn(min = 48.dp)) { AppText(stringResource(R.string.w15_aicu_guide)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent,
                ),
            )
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier
                    .widthIn(max = com.android.purebilibili.core.util.resolveSingleColumnFeedMaxWidth())
                    .fillMaxSize()
            ) {
                if (state.consent == AicuConsentState.CHECKING) {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { AdaptiveLoadingIndicator() }
                } else if (state.consent == AicuConsentState.ERROR) {
                    com.android.purebilibili.core.ui.components.AppErrorState(
                        title = state.consentError.orEmpty().ifBlank { stringResource(R.string.w15_retry_load) },
                        modifier = Modifier.fillMaxSize(),
                        primaryAction = com.android.purebilibili.core.ui.components.AppContentStateAction(
                            label = stringResource(R.string.w15_retry_load),
                            onClick = onRetryConsent,
                        ),
                    )
                } else if (state.consent == AicuConsentState.ACCEPTED) {
                    AicuCategoryTabs(state.category, liquidEnabled, onCategoryChange)
                    val listState = rememberLazyListState()
                    StatusBarScrollableContent(listState)
                    LaunchedEffect(state.category, state.page?.query) { listState.scrollToItem(0) }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item("filters") {
                            AicuFilters(state, liquidEnabled, onUidChange, onFilterChange, submit, onReset)
                        }
                        item("status") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                AppText(stringResource(R.string.w15_aicu_banner), style = MaterialTheme.typography.bodySmall)
                                if (state.busy) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        AdaptiveLoadingIndicator(size = 24.dp)
                                        AppText(if (state.loadState == AicuLoadState.QUEUING) state.queueAhead?.let { stringResource(R.string.w15_aicu_queue_ahead_fmt, it) } ?: stringResource(R.string.w15_aicu_requesting) else stringResource(R.string.w15_loading_dots), modifier = Modifier.weight(1f))
                                        AppTextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) { AppText(stringResource(R.string.w15_cancel)) }
                                    }
                                }
                                state.error?.let { AppText(it, color = AppContentColors.error()) }
                                if (state.loadState == AicuLoadState.ERROR || state.retrySeconds > 0) {
                                    AppTextButton(onClick = onRetry, enabled = state.retrySeconds == 0 && !state.busy, modifier = Modifier.heightIn(min = 48.dp)) {
                                        AppText(if (state.retrySeconds > 0) stringResource(R.string.w15_aicu_retry_in_fmt, state.retrySeconds) else stringResource(R.string.w15_retry))
                                    }
                                }
                                if (state.loadState == AicuLoadState.IDLE) AppText(stringResource(R.string.w15_aicu_idle_hint))
                                if (state.loadState == AicuLoadState.EMPTY) AppText(stringResource(R.string.w15_aicu_empty_hint))
                                state.page?.let {
                                    AppText(stringResource(R.string.w15_aicu_page_fmt, it.query.page) + (it.total?.let { total -> stringResource(R.string.w15_aicu_indexed_fmt, total) } ?: ""))
                                    if (it.query.filter != state.filter) AppText(stringResource(R.string.w15_aicu_filter_dirty), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        itemsIndexed(
                            records,
                            key = { index, item -> "${state.category}:${item.id}:${item.groupKey}:$index" },
                            contentType = { index, _ -> if (startsRoomGroup(index)) "live_room_record" else state.category },
                        ) { index, record ->
                            if (startsRoomGroup(index)) AppText("${record.roomName.ifBlank { stringResource(R.string.w15_aicu_room_fallback_fmt, record.roomId) }} · ${record.upName}", modifier = Modifier.padding(vertical = 8.dp))
                            AicuRecordCard(
                                record = record,
                                category = state.category,
                                emoteMap = emoteMap,
                                onOpen = { onOpenRecord(record) },
                                onOpenLink = onOpenLink,
                                onCopy = { onCopyRecord(record) },
                            )
                        }
                        if (loadedPage != null) item("pagination") {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                AppTextButton(onClick = { onPageChange(-1) }, enabled = !state.busy && state.retrySeconds == 0 && loadedPage.query.page > 1, modifier = Modifier.heightIn(min = 48.dp)) { AppText(stringResource(R.string.w15_prev_page)) }
                                AppTextButton(onClick = { onPageChange(1) }, enabled = !state.busy && state.retrySeconds == 0 && !loadedPage.isEnd, modifier = Modifier.heightIn(min = 48.dp)) { AppText(stringResource(if (loadedPage.isEnd) R.string.w15_no_more else R.string.w15_next_page)) }
                            }
                        }
                    }
                }
            }
        }
    }
    if (state.consent == AicuConsentState.REQUIRED) {
        AicuDisclaimerDialog(state.consentSeconds, state.savingConsent, state.consentError, onAccept, onBack)
    } else if (showInformation) {
        AppAlertDialog(
            onDismissRequest = { showInformation = false },
            title = { AppText(stringResource(R.string.w15_aicu_guide)) },
            text = {
                SelectionContainer {
                    AppText(stringResource(R.string.w15_aicu_disclaimer), modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()))
                }
            },
            confirmButton = { AppDialogAction(onClick = { showInformation = false }, modifier = Modifier.heightIn(min = 48.dp)) { AppText(stringResource(R.string.w15_close)) } },
        )
    }
    if (showTrending) {
        AppAlertDialog(
            onDismissRequest = { showTrending = false },
            title = { AppText(stringResource(R.string.w15_aicu_hot_title)) },
            text = {
                if (state.trendingLoading) {
                    Box(
                        Modifier.fillMaxWidth().height(96.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AdaptiveLoadingIndicator()
                    }
                }
                else if (state.trendingError != null) AppText(state.trendingError, color = AppContentColors.error())
                else Column(Modifier.verticalScroll(rememberScrollState())) {
                    state.trending.forEachIndexed { index, item ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showTrending = false
                                    onUidChange(item.uid)
                                    onSubmit()
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppText("${index + 1}", modifier = Modifier.width(28.dp))
                            PageAwareAsyncImage(model = item.avatar, contentDescription = null, modifier = Modifier.size(32.dp))
                            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                                AppText(item.display_name, maxLines = 1)
                                AppText(stringResource(R.string.w15_aicu_hot_meta_fmt, item.uid, item.search_count, item.hot_value), style = MaterialTheme.typography.bodySmall)
                            }
                            AppText(stringResource(when (item.trend) { "up" -> R.string.w15_trend_up; "down" -> R.string.w15_trend_down; else -> R.string.w15_trend_flat }), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = { AppDialogAction(onClick = { showTrending = false }, modifier = Modifier.heightIn(min = 48.dp)) { AppText(stringResource(R.string.w15_close)) } },
        )
    }
}

@Composable
private fun AicuCategoryTabs(category: AicuCategory, liquidEnabled: Boolean, onSelect: (AicuCategory) -> Unit) {
    val options = remember { AicuCategory.entries.map { AppSegmentOption(it, it.label) } }
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        val useGlass = shouldUseAicuLiquidTabs(liquidEnabled, Build.VERSION.SDK_INT, maxWidth.value, fontScale, hasBackdrop = true)
        if (useGlass) {
            // Let the shared dock own its bounded fallback backdrop. Supplying a synthetic
            // gradient here separates the shell and moving indicator capture pipelines.
            AppThemeAdaptiveTabRow(
                // Glass indicator fills the measured slot; native geometry keeps its defaults.
                liquidGlassAdaptIndicatorToLabel = !com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
                role = com.android.purebilibili.core.ui.components.AppTabRowRole.FILTER,
                options = options,
                selectedValue = category,
                onSelectionChange = onSelect,
                modifier = Modifier.fillMaxWidth(),
                height = 48.dp,
                indicatorHeight = 36.dp,
                dragSelectionEnabled = true,
                tapPressRefractionEnabled = true,
            )
        } else {
            AppNativeTabRow(options, category, onSelectionChange = onSelect, indicatorPresentation = AppTabRowIndicatorPresentation.TONAL_PILL, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                scrollable = maxWidth < 360.dp || fontScale > 1.3f, allowLabelOverflow = true, minTabWidth = 96.dp)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AicuFilters(
    state: AicuUiState,
    liquidEnabled: Boolean,
    onUid: (String) -> Unit,
    onFilter: (AicuFilter) -> Unit,
    onSubmit: () -> Unit,
    onReset: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AppOutlinedTextField(state.uid, onUid, labelText = stringResource(R.string.w15_aicu_uid_label), singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }), modifier = Modifier.fillMaxWidth())
        AppOutlinedTextField(state.filter.keyword, { onFilter(state.filter.copy(keyword = it)) }, labelText = stringResource(R.string.w15_aicu_kw_label), singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { onSubmit() }), modifier = Modifier.fillMaxWidth())
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppOutlinedTextField(state.filter.startDate, { onFilter(state.filter.copy(startDate = it)) }, labelText = stringResource(R.string.w15_aicu_start_date), placeholderText = "YYYY-MM-DD", singleLine = true, modifier = Modifier.widthIn(min = 140.dp, max = 240.dp).weight(1f))
            AppOutlinedTextField(state.filter.endDate, { onFilter(state.filter.copy(endDate = it)) }, labelText = stringResource(R.string.w15_aicu_end_date), placeholderText = "YYYY-MM-DD", singleLine = true, modifier = Modifier.widthIn(min = 140.dp, max = 240.dp).weight(1f))
        }
        if (state.category == AicuCategory.COMMENT) {
            AppText(stringResource(R.string.w15_aicu_comment_type), style = com.android.purebilibili.core.ui.appSectionLabelTextStyle())
            AicuCommentModeDock(
                selectedMode = state.filter.commentMode,
                liquidEnabled = liquidEnabled,
                onSelect = { onFilter(state.filter.copy(commentMode = it)) },
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AppButton(onClick = onSubmit, enabled = !state.busy && state.retrySeconds == 0, modifier = Modifier.heightIn(min = 48.dp)) { AppText(stringResource(R.string.w15_query_btn)) }
            AppTextButton(onClick = onReset, enabled = !state.busy && state.retrySeconds == 0, modifier = Modifier.heightIn(min = 48.dp)) { AppText(stringResource(R.string.w15_reset_filter)) }
        }
    }
}

@Composable
private fun AicuCommentModeDock(
    selectedMode: Int,
    liquidEnabled: Boolean,
    onSelect: (Int) -> Unit,
) {
    val allLabel = stringResource(R.string.w15_all)
    val lvl1Label = stringResource(R.string.w15_aicu_lvl_1)
    val lvl2Label = stringResource(R.string.w15_aicu_lvl_2)
    val options = remember(allLabel, lvl1Label, lvl2Label) {
        listOf(AppSegmentOption(0, allLabel), AppSegmentOption(1, lvl1Label), AppSegmentOption(2, lvl2Label))
    }
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val useGlass = shouldUseAicuLiquidTabs(
            enabled = liquidEnabled,
            sdkInt = Build.VERSION.SDK_INT,
            availableWidthDp = maxWidth.value,
            fontScale = fontScale,
            hasBackdrop = true,
        )
        if (useGlass) {
            AppThemeAdaptiveTabRow(
                // Glass indicator fills the measured slot; native geometry keeps its defaults.
                liquidGlassAdaptIndicatorToLabel = !com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
                role = com.android.purebilibili.core.ui.components.AppTabRowRole.FILTER,
                options = options,
                selectedValue = selectedMode,
                onSelectionChange = onSelect,
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentWidth(Alignment.CenterHorizontally),
                minTabWidth = 72.dp,
                height = 48.dp,
                indicatorHeight = 36.dp,
                dragSelectionEnabled = true,
                tapPressRefractionEnabled = true,
            )
        } else {
            AppNativeSegmentedControl(
                options = options,
                selectedValue = selectedMode,
                onSelectionChange = onSelect,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            )
        }
    }
}

@Composable
private fun AicuDisclaimerDialog(seconds: Int, saving: Boolean, error: String?, onAccept: () -> Unit, onCancel: () -> Unit) {
    AppAlertDialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = false),
        title = { AppText(stringResource(R.string.w15_aicu_disclaimer_title)) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SelectionContainer {
                    AppText(stringResource(R.string.w15_aicu_disclaimer))
                }
                error?.let { AppText(it, color = AppContentColors.error()) }
            }
        },
        confirmButton = { AppDialogAction(onClick = onAccept, enabled = seconds == 0 && !saving, modifier = Modifier.heightIn(min = 48.dp)) {
            AppText(when { saving -> stringResource(R.string.w15_saving); seconds > 0 -> stringResource(R.string.w15_aicu_agree_countdown_fmt, seconds); else -> stringResource(R.string.w15_aicu_agree_btn) })
        } },
        dismissButton = { AppDialogAction(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) { AppText(stringResource(R.string.w15_cancel)) } },
    )
}

@Composable
private fun AicuRecordCard(
    record: AicuRecord,
    category: AicuCategory,
    emoteMap: Map<String, String>,
    onOpen: () -> Unit,
    onOpenLink: (String) -> Unit,
    onCopy: () -> Unit,
) {
    val target = remember(category, record) { aicuNativeTarget(category, record) }
    val progressMs = record.progressMs
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppText(formatAicuTime(record.timestampSeconds) + when {
                category == AicuCategory.COMMENT && record.rank in 1..2 -> stringResource(R.string.w15_aicu_comment_rank_fmt, stringResource(if (record.rank == 1) R.string.w15_aicu_lvl_1 else R.string.w15_aicu_lvl_2))
                category == AicuCategory.VIDEO_DANMAKU && progressMs != null -> stringResource(R.string.w15_aicu_dm_at_fmt, "${progressMs / 1000.0}")
                else -> ""
            }, style = MaterialTheme.typography.bodySmall)
            if (record.authorName.isNotBlank()) AppText(record.authorName, style = com.android.purebilibili.core.ui.appCompactChipBaseTextStyle())
            RichCommentText(
                text = record.text.ifBlank { stringResource(R.string.w15_aicu_empty_body) },
                fontSize = MaterialTheme.typography.bodyLarge.fontSize,
                color = AppContentColors.primaryText(),
                emoteMap = emoteMap,
                onUrlClick = onOpenLink,
            )
            if (target != null && category == AicuCategory.COMMENT && record.rank == 2 && record.rootId.toLongOrNull() == null) {
                AppText(stringResource(R.string.w15_aicu_missing_loc), style = MaterialTheme.typography.bodySmall)
            }
            if (target == null) AppText(stringResource(R.string.w15_aicu_no_native), style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTextButton(onClick = onCopy, modifier = Modifier.heightIn(min = 48.dp)) { AppText(stringResource(R.string.w15_copy)) }
                if (target != null) AppTextButton(onClick = onOpen, modifier = Modifier.heightIn(min = 48.dp)) { AppText(stringResource(if (category == AicuCategory.LIVE_DANMAKU) R.string.w15_aicu_open_room else R.string.w15_aicu_open_orig)) }
            }
        }
    }
}

private val aicuTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
private fun formatAicuTime(seconds: Long?): String = seconds?.let {
    runCatching { Instant.ofEpochSecond(it).atZone(ZoneId.systemDefault()).format(aicuTimeFormatter) }.getOrNull()
} ?: localizedString(R.string.w15_time_unknown, "时间未知")
