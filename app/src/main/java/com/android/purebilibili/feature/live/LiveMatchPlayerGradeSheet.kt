package com.android.purebilibili.feature.live

import com.android.purebilibili.app.rememberStatusBarLazyListState

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.data.model.response.LiveMatchPlayerGrade
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LiveMatchPlayerGradeSheet(
    player: LiveMatchPlayerGrade,
    state: LiveMatchGradeState,
    comments: LiveMatchGradeComments,
    onDismiss: () -> Unit,
    onSubmit: (Int, String) -> Unit,
    onLoadComments: (Int, Boolean) -> Unit,
    onLoginClick: () -> Unit,
    onCommentClick: (Long) -> Unit,
) {
    var score by rememberSaveable(player.gradeId, state.game, state.account) { mutableIntStateOf(player.userScore?.takeIf { player.rated } ?: -1) }
    var draft by rememberSaveable(player.gradeId, state.game, state.account) { mutableStateOf("") }
    var scoreMenu by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    val loggedIn = state.account.mid != null && !state.requiresLogin
    val canComment = state.data?.aid?.let { it > 0 } == true && player.gradeId.toLongOrNull()?.let { it > 0 } == true
    // 评论发布确认后清空草稿；单独打分及网络失败均保留草稿。
    var observedVersion by remember { mutableIntStateOf(state.submissionVersion) }
    LaunchedEffect(state.submissionVersion) {
        if (state.submissionVersion != observedVersion) {
            if (state.feedbackPlayerId == player.playerId) draft = ""
            observedVersion = state.submissionVersion
        }
    }
    AppModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            state = rememberStatusBarLazyListState(overlay = true),
            modifier = Modifier.fillMaxWidth()
                .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.88f).dp)
                .imePadding().navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        AppText(stringResource(R.string.w12_match_player_game_title_fmt, player.nickname, state.game), fontWeight = FontWeight.SemiBold)
                        AppText(stringResource(R.string.w12_match_avg_score_summary_fmt, liveMatchGradeLabel(player.average, player.users), player.users?.let { stringResource(R.string.w12_match_rated_users_fmt, it) } ?: stringResource(R.string.w12_match_users_unknown)), color = AppContentColors.secondaryText())
                    }
                    AppTextButton(onClick = onDismiss) { AppText(stringResource(R.string.w12_back)) }
                }
            }
            item {
                AppText(if (player.rated) stringResource(R.string.w12_match_my_score_fmt, (player.userScore ?: "—").toString()) else stringResource(R.string.w12_match_not_rated_yet), color = AppContentColors.secondaryText())
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.android.purebilibili.core.ui.components.AppGlassMenuAnchor(Modifier.weight(1f), onOpen = { scoreMenu = true }, enabled = loggedIn && !state.submitting) {
                        AppTextButton(enabled = loggedIn && !state.submitting, onClick = { scoreMenu = true }) {
                            AppText(if (score < 0) stringResource(R.string.w12_match_choose_score) else stringResource(R.string.w12_match_score_fmt, score))
                        }
                        AppDropdownMenu(expanded = scoreMenu, onDismissRequest = { scoreMenu = false }) {
                            liveMatchRatingScores.forEach { value ->
                                AppDropdownMenuItem(text = { AppText(stringResource(R.string.w12_match_score_fmt, value)) }, onClick = { score = value; scoreMenu = false })
                            }
                        }
                    }
                    if (loggedIn) AppTextButton(enabled = score in liveMatchRatingScores && !state.submitting, onClick = { onSubmit(score, "") }) { AppText(stringResource(if (state.submitting) R.string.w12_match_submitting else R.string.w12_match_submit_rating)) }
                    else AppTextButton(onClick = onLoginClick) { AppText(stringResource(R.string.w12_match_login_and_rate)) }
                }
                state.feedback?.takeIf { state.feedbackPlayerId == player.playerId }?.let { AppText(it, color = AppContentColors.secondaryText()) }
            }
            if (canComment) {
                item {
                    AppOutlinedTextField(value = draft, onValueChange = { if (it.length <= 1000) draft = it },
                        modifier = Modifier.fillMaxWidth(), enabled = loggedIn && !state.submitting,
                        label = { AppText(stringResource(R.string.w12_match_rating_comment_label)) }, placeholder = { AppText(stringResource(R.string.w12_match_rating_comment_hint)) },
                        minLines = 2, maxLines = 5,
                        supportingText = { AppText("${draft.length}/1000") })
                    AppTextButton(enabled = loggedIn && score in liveMatchRatingScores && draft.isNotBlank() && !state.submitting,
                        onClick = { onSubmit(score, draft) }) { AppText(stringResource(R.string.w12_match_publish_rating_comment)) }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppText(stringResource(R.string.w12_match_player_rating_comments), modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        com.android.purebilibili.core.ui.components.AppGlassMenuAnchor(onOpen = { sortMenu = true }, enabled = !comments.loading) {
                            AppTextButton(enabled = !comments.loading, onClick = { sortMenu = true }) { AppText(stringResource(if (comments.mode == 2) R.string.w12_latest else R.string.w12_hot)) }
                            AppDropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                                listOf(3 to stringResource(R.string.w12_hot), 2 to stringResource(R.string.w12_latest)).forEach { (mode, label) ->
                                    AppDropdownMenuItem(text = { AppText(label) }, onClick = { sortMenu = false; onLoadComments(mode, false) })
                                }
                            }
                        }
                        AppTextButton(enabled = !comments.loading, onClick = { onLoadComments(comments.mode, false) }) { AppText(stringResource(R.string.w12_refresh)) }
                    }
                }
                items(comments.items, key = { it.rpid }, contentType = { "match_comment" }) { reply ->
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppText(reply.member.uname, fontWeight = FontWeight.SemiBold)
                            AppText(reply.content.message)
                            AppTextButton(onClick = { onCommentClick(reply.rpid) }) { AppText(stringResource(R.string.w12_match_view_replies_fmt, reply.rcount)) }
                        }
                    }
                }
                item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        when {
                            comments.loading -> AppCircularProgressIndicator()
                            comments.error != null -> AppErrorState(
                                title = stringResource(R.string.w12_load_failed),
                                message = comments.error,
                                presentation = AppContentStatePresentation.INLINE,
                                primaryAction = AppContentStateAction(stringResource(R.string.w12_retry)) { onLoadComments(comments.mode, comments.items.isNotEmpty()) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            comments.items.isEmpty() -> AppEmptyState(
                                title = stringResource(R.string.w12_match_no_player_comments),
                                presentation = AppContentStatePresentation.INLINE,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            !comments.end -> AppTextButton(onClick = { onLoadComments(comments.mode, true) }) { AppText(stringResource(R.string.w12_load_more)) }
                            else -> AppText(stringResource(R.string.w12_match_all_comments_shown), color = AppContentColors.secondaryText())
                        }
                    }
                }
            } else item {
                AppEmptyState(
                    title = stringResource(R.string.w12_match_comments_unavailable),
                    presentation = AppContentStatePresentation.INLINE,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
