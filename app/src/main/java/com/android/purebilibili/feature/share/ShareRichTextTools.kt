package com.android.purebilibili.feature.share

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import com.android.purebilibili.core.ui.components.AppLazyRow as LazyRow
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.plugin.skin.LocalUiSkinState
import com.android.purebilibili.core.plugin.skin.toSkinEmotePackage
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.data.model.response.*
import com.android.purebilibili.feature.dynamic.components.DynamicEmoteCatalog
import com.android.purebilibili.feature.message.ChatEmotePanel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.util.localizedString

/** 发布与转发共用输入工具，提及和话题同时保留展示文字与资源身份。 */
@Composable
internal fun ShareRichTextTools(
    contentKey: String,
    enabled: Boolean,
    onAppend: (String) -> Unit,
    onMentions: (List<MentionSearchUser>) -> Boolean,
    onTopic: (DynamicTopicSearchItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    var panel by remember(contentKey) { mutableStateOf("") }
    var query by remember(contentKey) { mutableStateOf("") }
    var users by remember(contentKey) { mutableStateOf<List<MentionSearchUser>>(emptyList()) }
    var selectedUsers by remember(contentKey) { mutableStateOf<List<MentionSearchUser>>(emptyList()) }
    var mentionLimitError by remember(contentKey) { mutableStateOf(false) }
    var topics by remember(contentKey) { mutableStateOf<List<DynamicTopicSearchItem>>(emptyList()) }
    val uiSkinState = LocalUiSkinState.current
    val skinEmotePkg = remember(uiSkinState) { uiSkinState.toSkinEmotePackage() }
    var remotePackages by remember { mutableStateOf(DynamicEmoteCatalog.snapshotPackages()) }
    val packages = remember(skinEmotePkg, remotePackages) {
        listOfNotNull(skinEmotePkg) + remotePackages
    }
    var loading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(contentKey, panel, query, retry) {
        if (panel.isBlank()) return@LaunchedEffect
        loading = true
        loadError = null
        try {
            if (panel == "emoji") {
                DynamicEmoteCatalog.ensureLoaded()
                remotePackages = DynamicEmoteCatalog.snapshotPackages()
            } else {
                delay(250)
                if (panel == "mention") {
                    val response = NetworkModule.api.searchMentionUsers(query.ifBlank { null })
                    check(response.code == 0) { response.message.ifBlank { localizedString(R.string.w15_shr_search_user_err, "搜索用户失败") } }
                    users = response.data?.groups.orEmpty().flatMap { it.items }.distinctBy { it.uid }
                } else {
                    val response = NetworkModule.api.searchDynamicPublishTopics(query.ifBlank { null })
                    check(response.code == 0) { response.message.ifBlank { localizedString(R.string.w15_shr_search_topic_err, "搜索话题失败") } }
                    topics = response.data?.topic_items.orEmpty()
                }
            }
        } catch (cancelled: CancellationException) { throw cancelled } catch (failure: Exception) {
            loadError = failure.message ?: localizedString(R.string.w15_load_failed, "加载失败")
        } finally { loading = false }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row {
            AppTextButton(onClick = { panel = if (panel == "emoji") "" else "emoji"; query = "" }, enabled = enabled) { AppText(stringResource(R.string.w15_emote)) }
            AppTextButton(onClick = { panel = if (panel == "mention") "" else "mention"; query = "" }, enabled = enabled) { AppText(stringResource(R.string.w15_shr_mention_btn)) }
            AppTextButton(onClick = { panel = if (panel == "topic") "" else "topic"; query = "" }, enabled = enabled) { AppText(stringResource(R.string.w15_shr_topic_btn)) }
        }
        if (panel == "emoji") ChatEmotePanel(packages, panelHeight = 180.dp, loading = loading, error = loadError, onRetry = { retry++ }, onChoose = { if (enabled) onAppend(it) })
        if (panel == "mention" || panel == "topic") {
            AppSearchField(query = query, onQueryChange = { query = it }, placeholder = stringResource(if (panel == "mention") R.string.w15_shr_search_user_hint else R.string.w15_shr_search_topic_hint), modifier = Modifier.fillMaxWidth())
            if (loading) AppText(stringResource(R.string.w15_searching))
            if (loadError != null) {
                AppText(loadError.orEmpty())
                AppTextButton(onClick = { retry++ }, enabled = !loading) { AppText(stringResource(R.string.w15_retry)) }
            } else if (!loading && (if (panel == "mention") users.isEmpty() else topics.isEmpty())) AppText(stringResource(R.string.w15_no_matches))
            AppLazyColumn(Modifier.fillMaxWidth().heightIn(max = 160.dp)) {
                if (panel == "mention") items(users, key = { it.uid }, contentType = { "mention_user" }) { user ->
                    Row(
                        Modifier.fillMaxWidth().toggleable(
                            value = selectedUsers.any { it.uid == user.uid },
                            enabled = enabled,
                            role = Role.Checkbox,
                            onValueChange = { checked ->
                                selectedUsers = if (checked) selectedUsers + user else selectedUsers.filterNot { it.uid == user.uid }
                                mentionLimitError = false
                            },
                        ).padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppText(user.name, modifier = Modifier.weight(1f))
                        AppCheckbox(checked = selectedUsers.any { it.uid == user.uid }, onCheckedChange = null)
                    }
                } else items(topics, key = { it.id }, contentType = { "share_topic" }) { topic ->
                    AppTextButton(onClick = { onTopic(topic); panel = "" }, enabled = enabled) { AppText(topic.name) }
                }
            }
            if (panel == "mention") {
                if (selectedUsers.isNotEmpty()) LazyRow(Modifier.fillMaxWidth()) {
                    items(selectedUsers, key = { it.uid }) { user ->
                        AppTextButton(enabled = enabled, onClick = {
                            selectedUsers = selectedUsers.filterNot { it.uid == user.uid }
                            mentionLimitError = false
                        }) { AppText("${user.name} ×") }
                    }
                }
                if (mentionLimitError) AppText(stringResource(R.string.w15_shr_mention_limit_err))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    AppTextButton(enabled = enabled && selectedUsers.isNotEmpty(), onClick = {
                        selectedUsers = emptyList()
                        mentionLimitError = false
                    }) { AppText(stringResource(R.string.w15_clear)) }
                    Spacer(Modifier.weight(1f))
                    AppTextButton(enabled = enabled && selectedUsers.isNotEmpty(), onClick = {
                        if (onMentions(selectedUsers)) {
                            selectedUsers = emptyList()
                            mentionLimitError = false
                            panel = ""
                        } else mentionLimitError = true
                    }) { AppText(stringResource(R.string.w15_shr_insert_mentions_fmt, selectedUsers.size)) }
                }
            }
        }
    }
}
