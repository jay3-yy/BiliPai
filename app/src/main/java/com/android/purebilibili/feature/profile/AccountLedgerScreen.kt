package com.android.purebilibili.feature.profile

import com.android.purebilibili.app.StatusBarScrollableContent

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.ImmersiveAppScaffold
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.data.model.AccountLedgerKind
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

@Composable
internal fun AccountLedgerScreen(
    initialKind: AccountLedgerKind,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    model: AccountLedgerViewModel = viewModel(),
) {
    val identity by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    val rawState by model.state.collectAsStateWithLifecycle()
    var selected by rememberSaveable(identity.mid, identity.generation, initialKind) { mutableStateOf(initialKind) }
    val state = rawState.takeIf { it.identity == identity } ?: AccountLedgerState(identity = identity)
    LaunchedEffect(model, identity, rawState.identity, selected) {
        if (rawState.identity == identity) model.load(selected)
    }
    AccountLedgerContent(
        state = state,
        selected = selected,
        onSelect = { selected = it },
        onRefresh = { model.load(selected, refresh = true) },
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
internal fun AccountLedgerContent(
    state: AccountLedgerState,
    selected: AccountLedgerKind,
    onSelect: (AccountLedgerKind) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val section = state.section(selected)
    val loggedIn = (state.identity.mid ?: 0L) > 0L
    ImmersiveAppScaffold(
        modifier = modifier,
        topBar = {
            Column {
                AppTopBar(
                    title = selected.title,
                    navigationIcon = { AppIconButton(onClick = onBack) { AppIcon(rememberAppBackIcon(), stringResource(R.string.w14_back)) } },
                    actions = { AppTextButton(onClick = onRefresh, enabled = loggedIn && !section.loading) { AppText(stringResource(R.string.w14_refresh)) } },
                )
                val options = AccountLedgerKind.entries.map { AppSegmentOption(it, it.title) }
                if (LocalAppThemeConfig.current.liquidGlassEnabled) {
                    AppThemeAdaptiveTabRow(
                        options = options,
                        selectedValue = selected,
                        onSelectionChange = onSelect,
                        role = AppTabRowRole.SECONDARY,
                        // 等宽玻璃槽位的指示器覆盖完整槽位，原生标签栏保留原有几何。
                        liquidGlassAdaptIndicatorToLabel = false,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                } else {
                    AppNativeTabRow(
                        options = options,
                        selectedValue = selected,
                        onSelectionChange = onSelect,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            key(state.identity, selected) {
                val listState = rememberLazyListState()
                StatusBarScrollableContent(listState)
                AppLazyColumn(
                    state = listState,
                    modifier = Modifier
                        .widthIn(max = com.android.purebilibili.core.ui.AppContentWidthTokens.ReadableArticleMaxWidth)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    item(key = "account") {
                        if (loggedIn) {
                            AppText(
                                stringResource(R.string.w14_prof_ledger_header_fmt, selected.title, state.identity.mid ?: 0L),
                                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        } else {
                            AppEmptyState(
                                title = stringResource(R.string.w14_please_login),
                                message = stringResource(R.string.w14_prof_ledger_login_msg),
                                presentation = AppContentStatePresentation.INLINE,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    if (loggedIn) {
                        if (section.loading) item(key = "loading") {
                            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                AppCircularProgressIndicator()
                            }
                        }
                        section.error?.let { error ->
                            item(key = "error") {
                                AppErrorState(
                                    title = stringResource(R.string.w14_load_failed),
                                    message = if (section.entries != null) stringResource(R.string.w14_prof_keep_previous_fmt, error) else error,
                                    presentation = AppContentStatePresentation.INLINE,
                                    primaryAction = if (!section.loading) AppContentStateAction(stringResource(R.string.w14_retry), onRefresh) else null,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        val entries = section.entries
                        if (entries != null) {
                            if (entries.isEmpty() && !section.loading && section.error == null) {
                                item(key = "empty") {
                                    AppEmptyState(
                                        title = stringResource(R.string.w14_prof_no_ledger_fmt, selected.title),
                                        presentation = AppContentStatePresentation.INLINE,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                            itemsIndexed(entries, key = { index, _ -> "entry_$index" }, contentType = { _, _ -> "ledger_entry" }) { _, entry ->
                                val delta = formatLedgerDelta(entry.delta)
                                val deltaColor = when (delta.direction) {
                                    LedgerDeltaDirection.INCREASE -> AppContentColors.accent()
                                    LedgerDeltaDirection.DECREASE -> AppContentColors.error()
                                    LedgerDeltaDirection.ZERO, LedgerDeltaDirection.UNKNOWN -> AppContentColors.secondaryText()
                                }
                                AppListItem(
                                    headlineContent = { AppText(entry.reason?.takeIf { it.isNotBlank() } ?: stringResource(R.string.w14_prof_no_reason)) },
                                    supportingContent = { AppText(entry.time?.takeIf { it.isNotBlank() } ?: stringResource(R.string.w14_prof_time_unknown)) },
                                    trailingContent = {
                                        Column(horizontalAlignment = Alignment.End) {
                                            AppText(
                                                delta.text,
                                                color = deltaColor,
                                                modifier = Modifier.widthIn(max = 120.dp),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            AppText(stringResource(if (selected == AccountLedgerKind.COINS) R.string.w14_prof_coins else R.string.w14_prof_exp), color = AppContentColors.secondaryText())
                                        }
                                    },
                                )
                            }
                        } else if (!section.loading && section.error == null) {
                            item(key = "pending") { AppText(stringResource(R.string.w14_waiting_load), Modifier.padding(16.dp)) }
                        }
                    }
                }
            }
        }
    }
}
