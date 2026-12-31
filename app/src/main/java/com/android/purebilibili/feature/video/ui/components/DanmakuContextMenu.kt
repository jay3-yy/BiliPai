package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import androidx.compose.material3.MaterialTheme

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppTextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.ui.AppPredictiveDialog as Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import com.android.purebilibili.core.ui.common.AppSelectionContainer as SelectionContainer
import androidx.compose.material.icons.filled.SelectAll
import com.android.purebilibili.core.ui.common.copyPlainTextToClipboard
import com.android.purebilibili.core.ui.common.TextSelectionBottomSheet
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.util.FormatUtils
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

// Popup surfaces and content follow the active application theme.

internal enum class DanmakuBlockActionTarget {
    KEYWORD,
    USER
}

private enum class DanmakuContextMenuPage {
    MAIN,
    REPORT,
    RECALL_CONFIRM
}

internal fun resolveDanmakuRecallConfirmationPreview(
    text: String,
    maxLength: Int = 15
): String {
    val normalized = text.trim().replace(Regex("\\s+"), " ")
    if (normalized.length <= maxLength) return normalized
    return normalized.take(maxLength) + "..."
}

internal fun resolveDanmakuBlockActionFeedbackMessage(
    target: DanmakuBlockActionTarget,
    changed: Boolean,
    context: android.content.Context? = null,
): String {
    return when (target) {
        DanmakuBlockActionTarget.KEYWORD -> {
            if (changed) (context?.getString(R.string.w9v_danmaku_keyword_added) ?: "已加入屏蔽词，可在屏蔽管理里编辑")
            else (context?.getString(R.string.w9v_danmaku_keyword_exists) ?: "该屏蔽词已存在")
        }
        DanmakuBlockActionTarget.USER -> {
            if (changed) (context?.getString(R.string.w9v_danmaku_sender_blocked) ?: "已屏蔽该发送者，可在屏蔽管理里编辑")
            else (context?.getString(R.string.w9v_danmaku_sender_exists) ?: "该发送者已在屏蔽列表中")
        }
    }
}

/** 举报原因（label, API reason code），弹幕点按菜单与弹幕列表共用 */
internal val DanmakuReportReasons: List<Pair<String, Int>> = listOf(
    "违法违禁" to 1,
    "色情低俗" to 2,
    "赌博诈骗" to 3,
    "人身攻击" to 4,
    "侵犯隐私" to 5,
    "垃圾广告" to 6,
    "引战" to 7,
    "剧透" to 8,
    "恶意刷屏" to 9,
    "视频无关" to 10,
    "青少年不良信息" to 12,
    "违法信息外链" to 13,
    "其它" to 11
)

internal fun localizedDanmakuReportReasons(context: android.content.Context): List<Pair<String, Int>> = listOf(
    context.getString(R.string.w9v_report_reason_illegal) to 1,
    context.getString(R.string.w9v_report_reason_porn) to 2,
    context.getString(R.string.w9v_report_reason_gambling) to 3,
    context.getString(R.string.w9v_report_reason_attack) to 4,
    context.getString(R.string.w9v_report_reason_privacy) to 5,
    context.getString(R.string.w9v_report_reason_spam) to 6,
    context.getString(R.string.w9v_report_reason_bait) to 7,
    context.getString(R.string.w9v_report_reason_spoiler) to 8,
    context.getString(R.string.w9v_report_reason_flood) to 9,
    context.getString(R.string.w9v_report_reason_offtopic) to 10,
    context.getString(R.string.w9v_report_reason_minor) to 12,
    context.getString(R.string.w9v_report_reason_extlink) to 13,
    context.getString(R.string.w9v_report_reason_other) to 11,
)

private val DanmakuTimestampJumpRegex = Regex("(?<![\\d:])(\\d{1,2}):(\\d{2})(?::(\\d{2}))?(?![\\d:])")

/**
 * 从弹幕文本中解析可跳转的时间戳（mm:ss 或 h:mm:ss），返回目标位置毫秒数；
 * 无匹配或分秒越界时返回 null。
 */
internal fun resolveDanmakuTimestampJumpMs(text: String): Long? {
    val match = DanmakuTimestampJumpRegex.find(text) ?: return null
    val first = match.groupValues[1].toInt()
    val second = match.groupValues[2].toInt()
    val third = match.groupValues[3].takeIf { it.isNotEmpty() }?.toInt()
    return when (third) {
        null -> if (second < 60) (first * 60L + second) * 1000L else null
        else -> if (second < 60 && third < 60) ((first * 60L + second) * 60L + third) * 1000L else null
    }
}

internal fun resolveValidDanmakuTimestampJumpMs(text: String, durationMs: Long): Long? =
    resolveDanmakuTimestampJumpMs(text)?.takeIf { it > 0 && it < durationMs }

@Composable
fun DanmakuContextMenu(
    text: String,
    onDismiss: () -> Unit,
    tapAnchor: com.android.purebilibili.feature.video.danmaku.DanmakuTapAnchor? = null,
    onExpandActions: () -> Unit = {},
    onLike: () -> Unit,
    onRecall: () -> Unit,
    canRecall: Boolean = false,
    onReport: (reason: Int) -> Unit,
    voteCount: Int = 0,
    hasLiked: Boolean = false,
    voteLoading: Boolean = false,
    canVote: Boolean = false,
    timestampJumpMs: Long? = null,
    onSeekToTimestamp: (Long) -> Unit = {},
    onBlockKeyword: () -> Unit = {},
    canBlockKeyword: Boolean = true,
    canBlockUser: Boolean = true,
    onBlockUser: () -> Unit = {},
    durationMs: Long = 0L,
    onReportWithDetails: ((reason: Int, explanation: String, blockUser: Boolean) -> Unit)? = null,
) {
    val context = LocalContext.current
    var currentPage by remember { mutableStateOf(DanmakuContextMenuPage.MAIN) }
    var showTextSelectionSheet by remember { mutableStateOf(false) }
    var expanded by remember(text, tapAnchor) { mutableStateOf(false) }
    val jumpMs = timestampJumpMs?.takeIf { it > 0 && it < durationMs }
    if (tapAnchor != null && !expanded) {
        DanmakuActionToolbar(
            anchor = tapAnchor,
            hasLiked = hasLiked,
            voteCount = voteCount,
            canVote = canVote,
            voteLoading = voteLoading,
            canRecall = canRecall,
            hasTimestamp = jumpMs != null,
            onDismiss = onDismiss,
            onLike = { onLike(); onDismiss() },
            onCopy = { copyPlainTextToClipboard(context, text); onDismiss() },
            onReportOrRecall = {
                currentPage = if (canRecall) DanmakuContextMenuPage.RECALL_CONFIRM else DanmakuContextMenuPage.REPORT
                onExpandActions()
                expanded = true
            },
            onTimestamp = { jumpMs?.let(onSeekToTimestamp); onDismiss() },
            onMore = { onExpandActions(); expanded = true },
        )
        return
    }

    if (showTextSelectionSheet) {
        TextSelectionBottomSheet(
            text = text,
            title = stringResource(R.string.w9v_danmaku_select_content_title),
            onDismiss = {
                showTextSelectionSheet = false
                onDismiss()
            }
        )
    } else {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            )
        ) {
            com.android.purebilibili.core.ui.ModalWindowBlurBehindEffect()
            com.android.purebilibili.core.ui.AppPopupStatusPillHost()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp)
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    ),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = currentPage,
                    transitionSpec = {
                        (fadeIn() + slideInVertically { it / 2 }).togetherWith(fadeOut() + slideOutVertically { it / 2 })
                    },
                    label = "MenuTransition"
                ) { page ->
                    when (page) {
                        DanmakuContextMenuPage.REPORT -> com.android.purebilibili.core.ui.AppPopupSurface(
                            type = com.android.purebilibili.core.ui.AppPopupSurfaceType.DIALOG,
                            modifier = Modifier
                                .widthIn(min = 280.dp, max = 360.dp)
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                    indication = null,
                                    onClick = {},
                                ),
                            shape = com.android.purebilibili.core.ui.AppShapes.container(
                                com.android.purebilibili.core.ui.ContainerLevel.Dialog,
                            ),
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(16.dp)
                            ) {
                                AppTextButton(onClick = { currentPage = DanmakuContextMenuPage.MAIN }) {
                                    AppText(stringResource(R.string.w9v_back))
                                }
                                DanmakuReportForm(canBlockUser = canBlockUser, onSubmit = { reason, explanation, block ->
                                    if (onReportWithDetails != null) onReportWithDetails(reason, explanation, block)
                                    else {
                                        onReport(reason)
                                        if (block) onBlockUser()
                                    }
                                    onDismiss()
                                })
                            }
                        }
                        DanmakuContextMenuPage.RECALL_CONFIRM -> RecallConfirmMenu(
                            previewText = resolveDanmakuRecallConfirmationPreview(text),
                            onBack = { currentPage = DanmakuContextMenuPage.MAIN },
                            onConfirm = {
                                onRecall()
                                onDismiss()
                            }
                        )
                        DanmakuContextMenuPage.MAIN -> MainMenu(
                            text = text,
                            voteCount = voteCount,
                            hasLiked = hasLiked,
                            voteLoading = voteLoading,
                            canVote = canVote,
                            canRecall = canRecall,
                            timestampJumpMs = timestampJumpMs?.takeIf { it > 0 && it < durationMs },
                            onSeekToTimestamp = {
                                onSeekToTimestamp(it)
                                onDismiss()
                            },
                            onLike = {
                                onLike()
                                onDismiss()
                            },
                            onRecall = {
                                currentPage = DanmakuContextMenuPage.RECALL_CONFIRM
                            },
                            onReportClick = { currentPage = DanmakuContextMenuPage.REPORT },
                            onCopy = {
                                copyPlainTextToClipboard(context, text, context.getString(R.string.w9v_danmaku_label))
                                onDismiss()
                            },
                            onSelectText = {
                                showTextSelectionSheet = true
                            },
                            onBlockKeyword = {
                                onBlockKeyword()
                                onDismiss()
                            },
                            canBlockKeyword = canBlockKeyword,
                            canBlockUser = canBlockUser,
                            onBlockUser = {
                                onBlockUser()
                                onDismiss()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecallConfirmMenu(
    previewText: String,
    onBack: () -> Unit,
    onConfirm: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(280.dp)
            .clip(AppShapes.container(ContainerLevel.Dialog))
            .background(com.android.purebilibili.core.ui.AppSurfaceTokens.cardContainer()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            AppIconButton(
                onClick = onBack,
                modifier = Modifier.align(Alignment.CenterStart),
            ) {
                AppIcon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.w9v_back),
                    tint = AppContentColors.neutralAction(),
                    modifier = Modifier.size(24.dp),
                )
            }
            AppText(
                text = stringResource(R.string.w9v_danmaku_confirm_recall_title),
                color = AppContentColors.primaryText(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.align(Alignment.Center)
            )
        }

        MenuSeparator()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AppText(
                text = stringResource(R.string.w9v_danmaku_recall_irreversible),
                color = AppContentColors.primaryText(),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
            )
            Spacer(modifier = Modifier.height(8.dp))
            AppText(
                text = stringResource(R.string.w9v_danmaku_confirm_recall_msg),
                color = AppContentColors.secondaryText(),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            AppText(
                text = previewText,
                color = AppContentColors.secondaryText(),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }

        MenuSeparator()

        MenuItem(
            label = stringResource(R.string.w9v_danmaku_recall),
            icon = Icons.AutoMirrored.Filled.Reply,
            color = AppContentColors.error(),
            onClick = onConfirm
        )
    }
}

@Composable
private fun MainMenu(
    text: String,
    voteCount: Int,
    hasLiked: Boolean,
    voteLoading: Boolean,
    canVote: Boolean,
    canRecall: Boolean,
    timestampJumpMs: Long? = null,
    onSeekToTimestamp: (Long) -> Unit = {},
    onLike: () -> Unit,
    onRecall: () -> Unit,
    onReportClick: () -> Unit,
    onCopy: () -> Unit,
    onSelectText: () -> Unit,
    onBlockKeyword: () -> Unit,
    canBlockKeyword: Boolean,
    canBlockUser: Boolean,
    onBlockUser: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(280.dp)
            .clip(AppShapes.container(ContainerLevel.Dialog))
            .background(com.android.purebilibili.core.ui.AppSurfaceTokens.cardContainer())
            .padding(vertical = 0.dp), // iOS menus often have no outer padding inside the rounded container
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Preview Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AppText(
                text = stringResource(R.string.w9v_danmaku_content_title),
                color = AppContentColors.secondaryText(),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium)
            )
            Spacer(modifier = Modifier.height(4.dp))
            SelectionContainer {
                AppText(
                    text = text,
                    color = AppContentColors.primaryText(),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }

        MenuSeparator()

        val lfmtVoteCtx = androidx.compose.ui.platform.LocalContext.current
        val voteLabel = when {
            voteLoading -> stringResource(R.string.w9v_submitting)
            !canVote -> stringResource(R.string.w9v_danmaku_vote_unsupported)
            hasLiked -> stringResource(R.string.w9v_danmaku_unlike_count_fmt, formatVoteCount(lfmtVoteCtx, voteCount))
            else -> stringResource(R.string.w9v_danmaku_like_count_fmt, formatVoteCount(lfmtVoteCtx, voteCount))
        }
        MenuItem(
            label = voteLabel,
            icon = Icons.Filled.ThumbUp,
            enabled = canVote && !voteLoading,
            onClick = onLike
        )

        MenuSeparator()

        MenuItem(
            label = stringResource(R.string.w9v_copy_all),
            icon = Icons.Filled.ContentCopy,
            onClick = onCopy
        )

        MenuSeparator()

        if (timestampJumpMs != null) {
            MenuItem(
                label = stringResource(R.string.w9v_jump_to_fmt, formatDanmakuTimestampJumpLabel(timestampJumpMs)),
                icon = Icons.Filled.PlayArrow,
                onClick = { onSeekToTimestamp(timestampJumpMs) }
            )
            MenuSeparator()
        }

        MenuItem(
            label = stringResource(R.string.w9v_select_content),
            icon = Icons.Filled.SelectAll,
            onClick = onSelectText
        )

        MenuSeparator()

        MenuItem(
            label = stringResource(R.string.w9v_add_to_blocklist),
            icon = Icons.Filled.Block,
            enabled = canBlockKeyword,
            onClick = onBlockKeyword
        )

        MenuSeparator()

        if (canRecall) {
            // 仅自己的弹幕才允许撤回
            MenuItem(
                label = stringResource(R.string.w9v_danmaku_recall),
                icon = Icons.AutoMirrored.Filled.Reply,
                onClick = onRecall
            )
            MenuSeparator()
        }

        MenuItem(
            label = stringResource(R.string.w9v_block_sender),
            icon = Icons.Filled.Block,
            enabled = canBlockUser,
            onClick = onBlockUser
        )

        MenuSeparator()

        MenuItem(
            label = stringResource(R.string.w9v_danmaku_report),
            icon = Icons.Filled.Report,
            color = AppContentColors.error(), // Red for Report
            onClick = onReportClick
        )
    }
}


private fun formatVoteCount(context: android.content.Context, rawCount: Int): String =
    com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(context, rawCount.toLong())

private fun formatDanmakuTimestampJumpLabel(timeMs: Long): String {
    val totalSeconds = timeMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

@Composable
private fun MenuItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    color: Color = AppContentColors.primaryText(),
    centered: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val clickModifier = if (enabled) Modifier.clickable(onClick = onClick) else Modifier
    val displayColor = if (enabled) color else color.copy(alpha = 0.45f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(clickModifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = if (centered) Arrangement.Center else Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppText(
            text = label,
            color = displayColor,
            style = MaterialTheme.typography.bodyLarge
        )
        if (icon != null) {
            AppIcon(
                imageVector = icon,
                contentDescription = null,
                tint = displayColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun MenuSeparator() {
    AppHorizontalDivider(
        color = com.android.purebilibili.core.ui.AppSurfaceTokens.divider(),
        thickness = 0.5.dp
    )
}
