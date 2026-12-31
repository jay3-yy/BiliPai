package com.android.purebilibili.feature.live.components

import com.android.purebilibili.app.StatusBarScrollableContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.components.AppContentStateAction
import com.android.purebilibili.core.ui.components.AppContentStatePresentation
import com.android.purebilibili.core.ui.components.AppEmptyState
import com.android.purebilibili.core.ui.components.AppErrorState
import com.android.purebilibili.core.ui.components.AppLazyColumn
import com.android.purebilibili.core.ui.components.AppRadioButton
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.util.toUserFriendlyMessage
import com.android.purebilibili.data.repository.LiveMedalVisibility
import com.android.purebilibili.data.repository.LiveMedalVisibilityOption
import com.android.purebilibili.data.repository.LiveRepository
import com.android.purebilibili.data.repository.LiveRoomMedalEntry
import com.android.purebilibili.data.repository.LiveRoomMedalStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.ui.AppStatusPillBus

internal val LIVE_MEDAL_LIGHT_REFRESH_DELAYS_MS = longArrayOf(1500L, 2500L)

internal fun isLiveRoomMedalLit(status: LiveRoomMedalStatus?): Boolean {
    val raw = status?.displayed?.rawInfo ?: return false
    val isLight = (raw["is_light"] as? JsonPrimitive)?.intOrNull
    val isLighted = (raw["is_lighted"] as? JsonPrimitive)?.intOrNull
    return isLight == 1 || isLighted == 1
}

internal fun shouldStopLiveMedalLightPolling(
    initialStatus: LiveRoomMedalStatus?,
    updatedStatus: LiveRoomMedalStatus,
): Boolean {
    if (isLiveRoomMedalLit(updatedStatus)) return true
    val initialBg = initialStatus?.displayed?.backgroundColor
    val updatedBg = updatedStatus.displayed?.backgroundColor
    return initialBg != null && updatedBg != null && updatedBg != initialBg
}

@Composable
internal fun rememberLiveRoomMedalControl(
    userId: Long,
    anchorId: Long,
    panelVisibleState: androidx.compose.runtime.MutableState<Boolean>,
    onUserClick: (Long) -> Unit,
    refreshTrigger: Int = 0,
): @Composable () -> Unit {
    val context = LocalContext.current
    var status by remember { mutableStateOf<LiveRoomMedalStatus?>(null) }
    var panelVisible by panelVisibleState
    val identity = com.android.purebilibili.core.store.TokenManager.accountIdentity
    val account = remember { identity.value }
    androidx.compose.runtime.DisposableEffect(panelVisibleState) { onDispose { panelVisible = false } }
    LaunchedEffect(userId, anchorId) {
        val autoWear = SettingsManager.getLiveAutoWearMedal(context).first()
        LiveRepository.getLiveRoomMedal(userId, anchorId).onSuccess { current ->
            if (identity.value != account || account.mid != userId) return@onSuccess
            val medalId = current.roomMedalId
            status = if (autoWear && medalId != null && medalId != current.wearingMedalId &&
                LiveRepository.updateLiveMedalWearing(medalId).isSuccess
            ) {
                LiveRepository.getLiveRoomMedal(userId, anchorId).getOrNull() ?: current
            } else {
                current
            }
        }
    }
    LaunchedEffect(userId, anchorId, refreshTrigger) {
        if (refreshTrigger <= 0) return@LaunchedEffect
        val currentStatus = status
        // 无本房间粉丝牌时，点赞/发弹幕不会点亮或创建勋章，无需轮询。
        if (currentStatus != null && !currentStatus.hasRoomMedal && currentStatus.roomMedalId == null) {
            return@LaunchedEffect
        }
        val alreadyLit = isLiveRoomMedalLit(currentStatus)
        // 本房间勋章已佩戴且已点亮时，点赞不会改变勋章显示状态，无需重复请求。
        if (currentStatus != null && alreadyLit &&
            currentStatus.roomMedalId != null &&
            currentStatus.roomMedalId == currentStatus.wearingMedalId
        ) {
            return@LaunchedEffect
        }
        // 点赞满 50 次或发弹幕点亮勋章在服务端通常有 1~4 秒异步同步延迟，阶梯式回读并在点亮或变色后立即停止。
        val initialStatus = currentStatus
        for (waitMs in LIVE_MEDAL_LIGHT_REFRESH_DELAYS_MS) {
            delay(waitMs)
            val updated = LiveRepository.getLiveRoomMedal(userId, anchorId).getOrNull() ?: continue
            if (identity.value != account || account.mid != userId) return@LaunchedEffect
            status = updated
            if (shouldStopLiveMedalLightPolling(initialStatus, updated)) {
                return@LaunchedEffect
            }
        }
    }
    LiveRoomMedalDialog(panelVisibleState, userId, anchorId, onUserClick, onStatus = { status = it })
    return medalButton@{
        val current = status ?: return@medalButton
        if (current.displayed == null && !current.hasRoomMedal) return@medalButton
        Box(
            modifier = Modifier
                .widthIn(min = 48.dp, max = 82.dp)
                .height(48.dp)
                .clickable(onClickLabel = stringResource(R.string.w12_live_my_medals)) { panelVisible = true },
            contentAlignment = Alignment.Center,
        ) {
            val medal = current.displayed
            if (medal != null) {
                LiveMedalBadge(medal)
            } else {
                AppText(stringResource(R.string.w12_live_medal_not_worn), style = MaterialTheme.typography.labelSmall, color = AppContentColors.secondaryText())
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LiveRoomMedalPanel(
    updating: Boolean,
    onDismiss: () -> Unit,
    onUserClick: (Long) -> Unit,
    onSelect: (Long?, () -> Unit) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var entries by remember { mutableStateOf<List<LiveRoomMedalEntry>>(emptyList()) }
    var nextPage by remember { mutableIntStateOf(1) }
    var hasMore by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var total by remember { mutableStateOf<Int?>(null) }
    var managing by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    fun load() {
        if (loading || updating || !hasMore) return
        loading = true
        error = null
        scope.launch {
            LiveRepository.getLiveMedalPanel(nextPage)
                .onSuccess { page ->
                    entries = (entries + page.items).distinctBy { it.id }
                    hasMore = page.hasMore
                    total = page.total
                    nextPage++
                }
                .onFailure { error = it.message ?: context.getString(R.string.w12_live_medal_load_failed) }
            loading = false
        }
    }

    fun select(entry: LiveRoomMedalEntry) {
        val wearingId = entry.id.takeUnless { entry.wearing }
        onSelect(wearingId) { entries = entries.map { it.copy(wearing = it.id == wearingId) } }
    }

    LaunchedEffect(updating) {
        if (!updating && nextPage == 1 && error == null) load()
    }
    LaunchedEffect(nextPage, loading, updating, error, showSettings) {
        if (nextPage == 1 || loading || updating || !hasMore || error != null || showSettings) return@LaunchedEffect
        snapshotFlow {
            val layout = listState.layoutInfo
            layout.visibleItemsInfo.any {
                it.key == "live_medal_more" && it.offset < layout.viewportEndOffset
            }
        }.collect { atEnd -> if (atEnd) load() }
    }

    val height = LocalConfiguration.current.screenHeightDp.dp * 0.6f
    AppModalBottomSheet(onDismissRequest = onDismiss, useWindowPredictiveBack = true) {
        Column(
            modifier = Modifier.align(Alignment.CenterHorizontally).widthIn(max = 600.dp)
                .fillMaxWidth().height(height),
        ) {
            if (showSettings) {
                LiveMedalVisibilitySettings(onBack = { showSettings = false })
            } else {
                val title = if (managing) {
                    total?.let { stringResource(R.string.w12_live_medals_count_fmt, it) } ?: stringResource(R.string.w12_live_medals_title)
                } else {
                    stringResource(R.string.w12_live_my_medals)
                }
                AppText(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                StatusBarScrollableContent(listState, overlay = true)
                AppLazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    items(entries, key = { it.id }) { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .then(if (managing) Modifier else Modifier.clickable(enabled = !updating && !loading) { select(entry) })
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (!managing) AppRadioButton(selected = entry.wearing, onClick = null)
                            LiveMedalBadge(entry.medal, modifier = Modifier.widthIn(max = 100.dp))
                            Column(Modifier.weight(1f)) {
                                AppText(
                                    entry.anchorName,
                                    modifier = if (managing && entry.anchorId > 0L) {
                                        Modifier.clickable { onUserClick(entry.anchorId) }
                                    } else Modifier,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (managing) MedalProgress(entry)
                            }
                            if (managing) AppTextButton(onClick = { select(entry) }, enabled = !updating && !loading) {
                                AppText(stringResource(if (entry.wearing) R.string.w12_live_medal_unwear else R.string.w12_live_medal_wear))
                            }
                        }
                    }
                    item(key = "live_medal_more") {
                        Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                            when {
                                error != null -> AppErrorState(
                                    title = stringResource(R.string.w12_load_failed),
                                    message = error,
                                    presentation = AppContentStatePresentation.INLINE,
                                    primaryAction = AppContentStateAction(stringResource(R.string.w12_retry), ::load),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                loading || hasMore -> AppCircularProgressIndicator()
                                entries.isEmpty() -> AppEmptyState(
                                    title = stringResource(R.string.w12_live_no_medals),
                                    presentation = AppContentStatePresentation.INLINE,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    AppTextButton(onClick = { showSettings = true }) { AppText(stringResource(R.string.w12_live_medal_display_settings)) }
                    AppTextButton(onClick = { managing = !managing }) {
                        AppText(stringResource(if (managing) R.string.w12_live_medal_back_list else R.string.w12_live_medal_manage))
                    }
                }
            }
        }
    }
}


@Composable
private fun MedalProgress(entry: LiveRoomMedalEntry) {
    val lines = listOfNotNull(
        entry.intimacy?.let { stringResource(R.string.w12_live_medal_intimacy_fmt, it, (entry.nextIntimacy ?: "—").toString()) },
        entry.todayFeed?.let { stringResource(R.string.w12_live_medal_today_fmt, it, (entry.dailyLimit ?: "—").toString()) },
    )
    if (lines.isNotEmpty()) {
        AppText(
            lines.joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText(),
        )
    }
}

@Composable
private fun LiveMedalVisibilitySettings(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var settings by remember { mutableStateOf<LiveMedalVisibility?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loadAttempt by remember { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    LaunchedEffect(loadAttempt) {
        error = null
        LiveRepository.getLiveMedalVisibility()
            .onSuccess { settings = it }
            .onFailure { error = it.toUserFriendlyMessage(context.getString(R.string.w12_live_medal_settings_load_failed)) }
    }

    fun save(option: LiveMedalVisibilityOption, enabled: Boolean, updated: LiveMedalVisibility) {
        if (saving) return
        saving = true
        scope.launch {
            LiveRepository.setLiveMedalVisibility(option, enabled)
                .onSuccess { settings = updated }
                .onFailure { AppStatusPillBus.showOrToast(context, it.toUserFriendlyMessage(context.getString(R.string.w12_save_failed_retry))) }
            saving = false
        }
    }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppText(stringResource(R.string.w12_live_medal_settings_title), style = MaterialTheme.typography.titleMedium)
            AppTextButton(onClick = onBack, enabled = !saving) { AppText(stringResource(R.string.w12_back)) }
        }
        val current = settings
        when {
            error != null -> AppErrorState(
                title = stringResource(R.string.w12_load_failed),
                message = error,
                presentation = AppContentStatePresentation.INLINE,
                primaryAction = AppContentStateAction(stringResource(R.string.w12_retry)) { loadAttempt++ },
                modifier = Modifier.fillMaxWidth(),
            )
            current == null -> Box(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                AppCircularProgressIndicator()
            }
            else -> {
                AppSwitchPreference(
                    title = stringResource(R.string.w12_live_medal_show_worn_in_space),
                    checked = !current.hideSpaceMedal,
                    enabled = !saving,
                    onCheckedChange = { enabled ->
                        save(
                            LiveMedalVisibilityOption.HIDE_SPACE_MEDAL, !enabled,
                            current.copy(hideSpaceMedal = !enabled),
                        )
                    },
                )
                AppSwitchPreference(
                    title = stringResource(R.string.w12_live_medal_show_wall_public),
                    subtitle = stringResource(R.string.w12_live_medal_show_wall_subtitle),
                    checked = !current.hideSpaceMedal && !current.showWearingOnly,
                    enabled = !saving && !current.hideSpaceMedal,
                    onCheckedChange = { enabled ->
                        save(
                            LiveMedalVisibilityOption.SHOW_WEARING_ONLY, !enabled,
                            current.copy(showWearingOnly = !enabled),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun LiveRoomMedalDialog(
    panelVisibleState: androidx.compose.runtime.MutableState<Boolean>,
    userId: Long,
    anchorId: Long,
    onUserClick: (Long) -> Unit,
    onStatus: (LiveRoomMedalStatus) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var panelVisible by panelVisibleState
    var updating by remember { mutableStateOf(false) }
    if (panelVisible) {
        LiveRoomMedalPanel(
            updating = updating,
            onDismiss = { panelVisible = false },
            onUserClick = {
                panelVisible = false
                onUserClick(it)
            },
            onSelect = { wearingId, onApplied ->
                if (!updating) {
                    updating = true
                    scope.launch {
                        try {
                            LiveRepository.updateLiveMedalWearing(wearingId)
                                .onSuccess {
                                    onApplied()
                                    LiveRepository.getLiveRoomMedal(userId, anchorId).onSuccess(onStatus)
                                }
                                .onFailure { error ->
                                    val fallback = context.getString(R.string.w12_live_medal_wear_update_failed)
                                    AppStatusPillBus.showOrToast(context, error.toUserFriendlyMessage(fallback))
                                }
                        } finally {
                            updating = false
                        }
                    }
                }
            },
        )
    }
}
