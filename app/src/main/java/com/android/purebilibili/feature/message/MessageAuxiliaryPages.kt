package com.android.purebilibili.feature.message

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.app.rememberStatusBarLazyListState
import com.android.purebilibili.core.coroutines.AccountScopedRequests
import com.android.purebilibili.core.ui.AdaptivePullToRefreshBox
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import com.android.purebilibili.data.model.response.FollowingUser
import com.android.purebilibili.data.repository.*
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.TokenManager
import kotlinx.coroutines.launch
import com.android.purebilibili.core.store.MessageCenterPreferences
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.ui.AppDialogAction

internal data class MessageAuxState(
    val page: String = "",
    val loading: Boolean = true,
    val busy: Boolean = false,
    val error: String? = null,
    val title: String = localizedString(R.string.w14_msg_settings_title, "消息设置"),
    val settings: List<ImSetting> = emptyList(),
    val keywords: ImBlockedKeywords? = null,
    val users: List<FollowingUser> = emptyList(),
    val hasMore: Boolean = false,
    val userPage: Int = 0,
    val query: String = "",
    val mutationSuccess: Long = 0L,
    val refreshing: Boolean = false,
    val accountIdentity: AccountSessionIdentity? = null,
)

internal class MessageAuxViewModel : ViewModel() {
    private val requests = AccountScopedRequests(viewModelScope)
    private val state = MutableStateFlow(MessageAuxState())
    val uiState = state.asStateFlow()
    private var loadJob: Job? = null
    private var version = 0L
    private var successfulWrites = 0L
    init { requests.observe { loadPage(state.value.page.ifBlank { "settings:0" }) } }

    fun loadPage(page: String, query: String = "") {
        loadJob?.cancel()
        val currentVersion = ++version
        state.value = MessageAuxState(page = page, query = query, mutationSuccess = successfulWrites, accountIdentity = requests.identity, title = when {
            page == "keywords" -> localizedString(R.string.w14_msg_keywords_title, "消息屏蔽词")
            page == "blacklist" -> localizedString(R.string.w14_msg_blacklist_title, "黑名单")
            page.startsWith("contacts") -> localizedString(R.string.w14_msg_contacts_title, "通讯录")
            else -> localizedString(R.string.w14_msg_settings_title, "消息设置")
        })
        loadJob = requests.launch {
            when {
                page.startsWith("settings:") -> MessageImRepository.settings(page.substringAfter(':').toIntOrNull() ?: 0).fold(
                    onSuccess = { data -> if (currentVersion == version) state.update { it.copy(loading = false, title = data.title, settings = data.settings) } },
                    onFailure = { fail(it, currentVersion) },
                )
                page == "keywords" -> MessageImRepository.keywords().fold(
                    onSuccess = { data -> if (currentVersion == version) state.update { it.copy(loading = false, keywords = data) } },
                    onFailure = { fail(it, currentVersion) },
                )
                else -> loadUsers(currentVersion, 1)
            }
        }
    }
    private fun fail(error: Throwable, requestedVersion: Long) {
        if (requestedVersion == version) state.update { it.copy(loading = false, busy = false, refreshing = false, error = error.message ?: localizedString(R.string.w14_operation_failed, "操作失败")) }
    }
    private suspend fun loadUsers(requestedVersion: Long, page: Int) {
        val current = state.value
        val kind = if (current.page == "blacklist") "blacklist" else current.page.substringAfter(':', "following")
        MessageManagementRepository.contacts(kind, page, current.query, requests.identity).fold(onSuccess = { users ->
            if (requestedVersion == version) state.update { state ->
                val merged = (if (page == 1) users else state.users + users).distinctBy { it.mid }
                state.copy(loading = false, busy = false, refreshing = false, users = merged, userPage = page,
                    hasMore = users.size >= 50 && (page == 1 || merged.size > state.users.size))
            }
        }, onFailure = { fail(it, requestedVersion) })
    }
    fun refreshBlacklist() {
        if (state.value.page != "blacklist" || state.value.loading || state.value.busy) return
        val currentVersion = version
        state.update { it.copy(busy = true, refreshing = true, error = null) }
        requests.launch { loadUsers(currentVersion, 1) }
    }
    fun more() {
        if (state.value.busy || !state.value.hasMore) return
        val currentVersion = version
        state.update { it.copy(busy = true, error = null) }
        requests.launch { loadUsers(currentVersion, state.value.userPage + 1) }
    }
    fun changeSetting(setting: ImSetting, enabled: Boolean? = null, selectedType: Int? = null) = mutate {
        MessageImRepository.setSetting(setting, enabled, selectedType)
    }
    fun addWord(word: String) = mutate {
        val limits = state.value.keywords ?: return@mutate Result.failure(IllegalStateException(localizedString(R.string.w14_msg_load_keywords_first, "请先加载屏蔽词")))
        val value = word.trim()
        when {
            value.isBlank() -> Result.failure(IllegalArgumentException(localizedString(R.string.w14_msg_enter_keyword, "请输入屏蔽词")))
            value in limits.words -> Result.failure(IllegalArgumentException(localizedString(R.string.w14_msg_keyword_exists, "该屏蔽词已存在")))
            limits.listLimit > 0 && limits.words.size >= limits.listLimit -> Result.failure(IllegalArgumentException(localizedString(R.string.w14_msg_keyword_limit_reached, "屏蔽词数量已达上限")))
            limits.charLimit > 0 && value.codePointCount(0, value.length) > limits.charLimit -> Result.failure(IllegalArgumentException(localizedString(R.string.w14_msg_keyword_max_chars_fmt, "屏蔽词最多 ${limits.charLimit} 个字", limits.charLimit)))
            else -> MessageImRepository.addKeyword(value)
        }
    }
    fun removeWord(word: String) = mutate { MessageImRepository.removeKeyword(word) }
    fun unblock(user: FollowingUser) = mutate { MessageManagementRepository.block(user.mid, false, requests.identity) }
    private fun mutate(action: suspend () -> Result<Unit>) {
        if (state.value.busy) return
        val currentVersion = version
        val page = state.value.page
        val query = state.value.query
        state.update { it.copy(busy = true, error = null) }
        requests.launch {
            action().fold(onSuccess = { if (currentVersion == version) { successfulWrites++; loadPage(page, query) } }, onFailure = { fail(it, currentVersion) })
        }
    }
}

/** 消息子页沿用当前材质组件，开关、选择和服务端保存逻辑保持一致。 */
@Composable
internal fun MessageAuxiliaryPage(
    page: String,
    onBack: () -> Unit,
    onPage: (String) -> Unit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (page == "blacklist") {
        com.android.purebilibili.core.ui.LocalNavigationBackHandler(enabled = true) { onBack() }
        Box(modifier) {
            MessageAppScaffold(topBar = {
                AppTopBar(title = stringResource(R.string.w14_msg_blacklist_title), navigationIcon = { AppIconButton(onClick = onBack) { AppIcon(rememberAppBackIcon(), stringResource(R.string.common_back)) } })
            }) { padding ->
                BilibiliBlacklistContent(
                    onOpenProfile = { onOpenLink("bilibili://space/$it") },
                    contentPadding = padding,
                )
            }
        }
        return
    }
    val account by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val disabledLikesFlow = remember(context) { MessageCenterPreferences.disabledLikes(context) }
    val disabledLikes by disabledLikesFlow.collectAsStateWithLifecycle(initialValue = false)
    val dynamicBadgeMode by remember(context) { MessageCenterPreferences.dynamicBadgeMode(context) }
        .collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.store.UnreadBadgeMode.NUMBER)
    val messageBadgeMode by remember(context) { MessageCenterPreferences.messageBadgeMode(context) }
        .collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.store.UnreadBadgeMode.NUMBER)
    var badgeEditor by remember { mutableStateOf<Boolean?>(null) }
    val model: MessageAuxViewModel = viewModel(key = "message_aux_$account")
    val rawState by model.uiState.collectAsStateWithLifecycle()
    val state = rawState.takeIf { it.page == page || (page.startsWith("contacts:") && it.page.startsWith("contacts:")) }
        ?: MessageAuxState(page = page)
    LaunchedEffect(page, account) { model.loadPage(page) }
    var selection by remember(page, account) { mutableStateOf<ImSetting?>(null) }
    var wordEditor by remember(page, account) { mutableStateOf(false) }
    var word by remember(page, account) { mutableStateOf("") }
    LaunchedEffect(state.mutationSuccess) { if (state.mutationSuccess > 0) wordEditor = false }
    var pendingWord by remember(page, account) { mutableStateOf<String?>(null) }
    var search by remember(page, account) { mutableStateOf("") }
    com.android.purebilibili.core.ui.LocalNavigationBackHandler(enabled = true) { onBack() }
    Box(modifier) {
        MessageAppScaffold(topBar = {
            AppTopBar(title = state.title, navigationIcon = { AppIconButton(onClick = onBack) { AppIcon(rememberAppBackIcon(), stringResource(R.string.w14_back)) } })
        }) { padding ->
            LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
                if (page.startsWith("contacts")) {
                    item {
                        AppThemeAdaptiveTabRow(
                            role = AppTabRowRole.SECONDARY,
                            options = listOf(AppSegmentOption("contacts:following", stringResource(R.string.w14_msg_my_following)), AppSegmentOption("contacts:fans", stringResource(R.string.w14_msg_my_fans))),
                            selectedValue = state.page.takeIf { it.startsWith("contacts:") } ?: page,
                            onSelectionChange = onPage,
                            // 玻璃指示器覆盖完整槽位；原生路径保留默认策略。
                            liquidGlassAdaptIndicatorToLabel = !com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                        )
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            AppCompactInputField(value = search, onValueChange = { search = it }, placeholder = stringResource(R.string.w14_msg_search_following), modifier = Modifier.weight(1f))
                            AppTextButton(onClick = { model.loadPage("contacts:following", search.trim()) }) { AppText(stringResource(R.string.w14_search)) }
                        }
                    }
                }
                if (state.loading) item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        AppCircularProgressIndicator()
                    }
                }
                state.error?.let { error -> item {
                    AppErrorState(
                        title = stringResource(R.string.w14_load_failed),
                        message = error,
                        presentation = AppContentStatePresentation.INLINE,
                        primaryAction = AppContentStateAction(stringResource(R.string.w14_retry)) { model.loadPage(page, state.query) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } }
                if (page == "settings:0") item {
                    MessageSettingRow(stringResource(R.string.w14_msg_disable_likes), stringResource(R.string.w14_msg_disable_likes_sub), onClick = { scope.launch { MessageCenterPreferences.setDisabledLikes(context, !disabledLikes) } }) {
                        AppSwitch(disabledLikes, { value -> scope.launch { MessageCenterPreferences.setDisabledLikes(context, value) } })
                    }
                    MessageSettingRow(stringResource(R.string.w14_msg_dyn_badge), stringResource(R.string.w14_msg_dyn_badge_sub), summary = dynamicBadgeMode.label, onClick = { badgeEditor = true })
                    MessageSettingRow(stringResource(R.string.w14_msg_badge), stringResource(R.string.w14_msg_badge_sub), summary = messageBadgeMode.label, onClick = { badgeEditor = false })
                }
                items(state.settings, key = { it.key }, contentType = { "message_setting" }) { setting ->
                    val choose = {
                        when {
                            setting.options.isNotEmpty() -> selection = setting
                            setting.title == "消息屏蔽词" || setting.key == 26 -> onPage("keywords")
                            setting.title == "黑名单" || setting.key == 12 -> onPage("blacklist")
                            setting.pageType != null -> onPage("settings:${setting.pageType}")
                            setting.url.isNotBlank() -> onOpenLink(setting.url)
                            else -> Unit
                        }
                    }
                    MessageSettingRow(
                        title = setting.title.ifBlank { stringResource(R.string.w14_msg_receive_scope) },
                        subtitle = setting.subtitle,
                        summary = setting.summary.ifBlank { setting.options.firstOrNull { it.selected }?.text.orEmpty() },
                        enabled = !state.busy,
                        onClick = { if (setting.kind == 1) model.changeSetting(setting, enabled = !setting.enabled) else choose() },
                    ) {
                        if (setting.kind == 1) AppSwitch(checked = setting.enabled, onCheckedChange = { model.changeSetting(setting, enabled = it) }, enabled = !state.busy)
                    }
                }
                state.keywords?.let { keywords ->
                    item {
                        MessageSettingRow(stringResource(R.string.w14_msg_keywords_count_fmt, keywords.words.size, if (keywords.listLimit > 0) "/${keywords.listLimit}" else ""),
                            keywords.hint, enabled = !state.busy, onClick = { wordEditor = true; word = "" }) {
                            AppTextButton(onClick = { wordEditor = true; word = "" }, enabled = !state.busy) { AppText(stringResource(R.string.w14_add)) }
                        }
                    }
                    items(keywords.words, key = { it }, contentType = { "blocked_keyword" }) { value ->
                        MessageSettingRow(value, onClick = { pendingWord = value }) { AppTextButton(onClick = { pendingWord = value }, enabled = !state.busy) { AppText(stringResource(R.string.w14_remove)) } }
                    }
                }
                items(state.users, key = { it.mid }, contentType = { "blocked_user" }) { user ->
                    MessageContactRow(user = user, onClick = { onOpenLink("bilibili://space/${user.mid}") })
                }
                if (state.hasMore) item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        AppTextButton(onClick = model::more, enabled = !state.busy) { AppText(stringResource(if (state.busy) R.string.w14_waiting_load else R.string.w14_load_more)) }
                    }
                }
                if (!state.loading && state.error == null && state.settings.isEmpty() && state.users.isEmpty() && state.keywords == null) item {
                    AppEmptyState(
                        title = stringResource(R.string.w14_no_content),
                        presentation = AppContentStatePresentation.INLINE,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
    badgeEditor?.let { editingDynamic ->
        val currentMode = if (editingDynamic) dynamicBadgeMode else messageBadgeMode
        AppAlertDialog(
            onDismissRequest = { badgeEditor = null },
            title = { AppText(stringResource(if (editingDynamic) R.string.w14_msg_dyn_badge else R.string.w14_msg_badge)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.android.purebilibili.core.store.UnreadBadgeMode.entries.forEach { mode ->
                        AppSingleChoiceRow(
                            selected = mode == currentMode,
                            onClick = {
                                badgeEditor = null
                                scope.launch {
                                    if (editingDynamic) MessageCenterPreferences.setDynamicBadgeMode(context, mode)
                                    else MessageCenterPreferences.setMessageBadgeMode(context, mode)
                                }
                            },
                        ) { AppText(mode.label) }
                    }
                }
            },
            confirmButton = { AppDialogAction(onClick = { badgeEditor = null }) { AppText(stringResource(R.string.w14_cancel)) } },
        )
    }
    selection?.let { setting ->
        AppAlertDialog(onDismissRequest = { selection = null }, title = { AppText(setting.title.ifBlank { stringResource(R.string.w14_msg_receive_scope) }) }, text = {
            Column(
                modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                setting.options.forEach { option ->
                    AppSingleChoiceRow(
                        selected = option.selected,
                        onClick = {
                            selection = null
                            if (!option.selected) model.changeSetting(setting, selectedType = option.type)
                        },
                    ) { AppText(option.text) }
                }
            }
        }, confirmButton = { AppDialogAction(onClick = { selection = null }) { AppText(stringResource(R.string.w14_cancel)) } })
    }
    if (wordEditor) AppAlertDialog(onDismissRequest = { if (!state.busy) wordEditor = false }, title = { AppText(stringResource(R.string.w14_msg_add_keyword_title)) }, text = {
        Column {
            AppCompactInputField(value = word, onValueChange = { word = it }, readOnly = state.busy, placeholder = state.keywords?.charLimit?.takeIf { it > 0 }?.let { stringResource(R.string.w14_msg_max_chars_hint_fmt, it) } ?: stringResource(R.string.w14_msg_keyword_hint))
            state.error?.let { AppText(it) }
        }
    }, confirmButton = { AppDialogAction(onClick = { model.addWord(word) }, enabled = word.isNotBlank() && !state.busy) { AppText(stringResource(R.string.w14_add)) } },
        dismissButton = { AppDialogAction(onClick = { wordEditor = false }) { AppText(stringResource(R.string.w14_cancel)) } })
    pendingWord?.let { value -> MessageConfirmDialog(stringResource(R.string.w14_msg_delete_keyword_title), stringResource(R.string.w14_msg_delete_keyword_confirm_fmt, value), onDismiss = { pendingWord = null }) { model.removeWord(value); pendingWord = null } }
}

@Composable
internal fun BilibiliBlacklistContent(
    onOpenProfile: (Long) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val account by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    val model: MessageAuxViewModel = viewModel(key = "bilibili_blacklist")
    val rawState by model.uiState.collectAsStateWithLifecycle()
    val state = rawState.takeIf { it.page == "blacklist" && it.accountIdentity == account }
        ?: MessageAuxState(page = "blacklist")
    LaunchedEffect(model) {
        if (model.uiState.value.page != "blacklist") model.loadPage("blacklist")
    }
    var pendingUnblock by remember(account) { mutableStateOf<FollowingUser?>(null) }

    AdaptivePullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = model::refreshBlacklist,
        modifier = modifier.fillMaxSize(),
        indicatorTopInset = contentPadding.calculateTopPadding(),
        enabled = !state.loading && (!state.busy || state.refreshing),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = rememberStatusBarLazyListState(),
            contentPadding = contentPadding,
        ) {
            if (state.loading) item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    AppCircularProgressIndicator()
                }
            }
            state.error?.let { error -> item {
                AppErrorState(
                    title = stringResource(R.string.w14_operation_failed),
                    message = error,
                    presentation = AppContentStatePresentation.INLINE,
                    primaryAction = AppContentStateAction(stringResource(R.string.release648_blacklist_refresh), model::refreshBlacklist),
                    modifier = Modifier.fillMaxWidth(),
                )
            } }
            items(state.users, key = { it.mid }, contentType = { "blocked_user" }) { user ->
                MessageContactRow(user = user, onClick = { onOpenProfile(user.mid) }) {
                    AppTextButton(onClick = { pendingUnblock = user }, enabled = !state.busy) { AppText(stringResource(R.string.w14_remove)) }
                }
            }
            if (state.hasMore) item {
                Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                    AppTextButton(onClick = model::more, enabled = !state.busy) {
                        AppText(stringResource(if (state.busy) R.string.w14_loading else R.string.w14_load_more))
                    }
                }
            }
            if (!state.loading && state.error == null && state.users.isEmpty()) item {
                AppEmptyState(
                    title = stringResource(R.string.release648_blacklist_empty),
                    presentation = AppContentStatePresentation.INLINE,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
    pendingUnblock?.let { user ->
        MessageConfirmDialog(
            title = stringResource(R.string.release648_blacklist_unblock_title),
            content = stringResource(R.string.release648_blacklist_unblock_confirm, user.uname),
            onDismiss = { pendingUnblock = null },
            onConfirm = {
                pendingUnblock = null
                model.unblock(user)
            },
        )
    }
}

@Composable
private fun MessageContactRow(
    user: FollowingUser,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingContent: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PageAwareAsyncImage(
            model = user.face,
            contentDescription = stringResource(R.string.w14_avatar_cd),
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(44.dp).clip(CircleShape),
        )
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            AppText(user.uname, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (user.sign.isNotBlank()) {
                AppText(
                    user.sign,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }
        }
        trailingContent()
    }
}

@Composable
internal fun MessageSettingRow(
    title: String,
    subtitle: String = "",
    summary: String = "",
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit = {},
) {
    Row(modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            AppText(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle.isNotBlank()) AppText(subtitle, color = AppContentColors.secondaryText(), style = MaterialTheme.typography.bodySmall)
            if (summary.isNotBlank()) AppText(summary, color = AppContentColors.secondaryText(), style = MaterialTheme.typography.bodySmall)
        }
        trailing()
    }
}

@Composable
internal fun MessageConfirmDialog(title: String, content: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AppAlertDialog(onDismissRequest = onDismiss, title = { AppText(title) }, text = { AppText(content) },
        confirmButton = { AppDialogAction(onClick = onConfirm) { AppText(stringResource(R.string.w14_ok)) } },
        dismissButton = { AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.w14_cancel)) } })
}
