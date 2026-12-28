// 文件路径: feature/video/ui/components/CommentFraudDialog.kt
package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.data.model.CommentFraudStatus
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import androidx.compose.ui.platform.LocalContext
import com.android.purebilibili.core.ui.AppDialogAction

/**
 * [新增] 评论反诈检测结果弹窗
 * 发送评论后检测到异常状态时显示
 */
@Composable
fun CommentFraudResultDialog(
    status: CommentFraudStatus,
    onDismiss: () -> Unit,
    onDeleteComment: (() -> Unit)? = null,
    message: String? = null,
    onAppeal: (() -> Unit)? = null,
    dismissOnClickOutside: Boolean = true,
) {
    val lfmtFraudCtx = LocalContext.current
    val (icon, title, description, color) = remember(status, lfmtFraudCtx) {
        when (status) {
            CommentFraudStatus.NORMAL -> FraudDialogInfo(
                icon = Icons.Outlined.CheckCircle,
                title = lfmtFraudCtx.getString(R.string.w10v_fraud_ok_title),
                description = lfmtFraudCtx.getString(R.string.w10v_fraud_ok_desc),
                color = FraudStatusColor.GREEN
            )
            CommentFraudStatus.SHADOW_BANNED -> FraudDialogInfo(
                icon = Icons.Outlined.VisibilityOff,
                title = lfmtFraudCtx.getString(R.string.w10v_fraud_self_only_title),
                description = lfmtFraudCtx.getString(R.string.w10v_fraud_self_only_desc),
                color = FraudStatusColor.RED
            )
            CommentFraudStatus.DELETED -> FraudDialogInfo(
                icon = Icons.Outlined.Delete,
                title = lfmtFraudCtx.getString(R.string.w10v_fraud_invisible_title),
                description = lfmtFraudCtx.getString(R.string.w10v_fraud_invisible_desc),
                color = FraudStatusColor.RED
            )
            CommentFraudStatus.UNDER_REVIEW -> FraudDialogInfo(
                icon = Icons.Outlined.Schedule,
                title = lfmtFraudCtx.getString(R.string.w10v_fraud_reviewing_title),
                description = lfmtFraudCtx.getString(R.string.w10v_fraud_reviewing_desc),
                color = FraudStatusColor.ORANGE
            )
            CommentFraudStatus.INVISIBLE -> FraudDialogInfo(
                icon = Icons.Outlined.Visibility,
                title = lfmtFraudCtx.getString(R.string.w10v_fraud_hidden_title),
                description = lfmtFraudCtx.getString(R.string.w10v_fraud_hidden_desc),
                color = FraudStatusColor.ORANGE
            )
            CommentFraudStatus.NOT_FOUND -> FraudDialogInfo(
                icon = Icons.Outlined.Schedule,
                title = lfmtFraudCtx.getString(R.string.comment_check_not_found),
                description = lfmtFraudCtx.getString(R.string.comment_check_not_found_desc),
                color = FraudStatusColor.ORANGE
            )
            CommentFraudStatus.UNKNOWN -> FraudDialogInfo(
                icon = Icons.Outlined.HelpOutline,
                title = lfmtFraudCtx.getString(R.string.w10v_fraud_unknown_title),
                description = lfmtFraudCtx.getString(R.string.w10v_fraud_unknown_desc),
                color = FraudStatusColor.GRAY
            )
        }
    }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = dismissOnClickOutside),
        icon = {
            AppIcon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(36.dp),
                tint = when (color) {
                    FraudStatusColor.GREEN -> AppContentColors.accent()
                    FraudStatusColor.RED -> AppContentColors.error()
                    FraudStatusColor.ORANGE -> MaterialTheme.colorScheme.tertiary
                    FraudStatusColor.GRAY -> AppContentColors.secondaryText()
                }
            )
        },
        title = {
            AppText(
                text = title,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        },
        text = {
            Column {
                AppText(
                    text = if (message.isNullOrBlank()) description else stringResource(R.string.w10v_fraud_body_fmt, description, message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppContentColors.secondaryText(),
                )
                if (onDeleteComment != null) {
                    AppTextButton(onClick = {
                        onDeleteComment()
                        onDismiss()
                    }) {
                        AppText(stringResource(R.string.w10v_delete_comment), color = AppContentColors.error())
                    }
                }
            }
        },
        confirmButton = {
            AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.w10v_got_it)) }
        },
        dismissButton = onAppeal?.let { appeal ->
            { AppTextButton(onClick = appeal) { AppText(stringResource(R.string.w10v_appeal)) } }
        },
    )
}

/**
 * [新增] 评论反诈检测中的 Snackbar 提示条
 */
@Composable
fun CommentFraudDetectingBanner(
    isDetecting: Boolean,
    modifier: Modifier = Modifier
) {
    androidx.compose.animation.AnimatedVisibility(
        visible = isDetecting,
        enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.expandVertically(),
        exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.shrinkVertically(),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            AdaptiveLoadingIndicator(
                size = 12.dp,
                strokeWidth = 1.5.dp,
                color = MaterialTheme.colorScheme.tertiary
            )
            Spacer(modifier = Modifier.width(8.dp))
            AppText(
                text = stringResource(R.string.w10v_checking_comment_visibility),
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText()
            )
        }
    }
}

// --- 内部数据类 ---

private enum class FraudStatusColor { GREEN, RED, ORANGE, GRAY }

private data class FraudDialogInfo(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val description: String,
    val color: FraudStatusColor
)
