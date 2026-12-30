package com.android.purebilibili.feature.video.ui.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material3.Icon
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppSwitch
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppText as Text
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.resolveAppExpandedContentDialogLayoutPolicy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.data.model.response.SponsorActionType
import com.android.purebilibili.data.model.response.SponsorCategory
import com.android.purebilibili.data.model.response.SponsorProgressMarker
import com.android.purebilibili.feature.plugin.SponsorBlockSegmentBehavior
import com.android.purebilibili.feature.plugin.defaultSponsorBlockCategoryColor
import com.android.purebilibili.feature.plugin.sponsorBlockAllowedActionTypes
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

internal data class SponsorSegmentInfoRow(
    val title: String,
    val timeRange: String,
    val behaviorLabel: String,
    val seekTargetMs: Long?,
    val seekDescription: String,
)

internal fun resolveSponsorSegmentInfoRow(
    marker: SponsorProgressMarker,
    behavior: SponsorBlockSegmentBehavior,
    context: android.content.Context? = null,
): SponsorSegmentInfoRow = SponsorSegmentInfoRow(
    title = SponsorCategory.getSponsorVideoLabelTitle(marker.category),
    timeRange = when (marker.actionType) {
        SponsorActionType.FULL -> context?.getString(R.string.w9v_sponsor_entire_video) ?: "整个视频"
        SponsorActionType.POI -> formatSponsorSegmentInfoTime(marker.startTimeMs)
        else -> {
            val startStr = formatSponsorSegmentInfoTime(marker.startTimeMs)
            val endStr = formatSponsorSegmentInfoTime(marker.endTimeMs)
            context?.getString(R.string.w9v_sponsor_time_range_fmt, startStr, endStr) ?: "$startStr 至 $endStr"
        }
    },
    behaviorLabel = when {
        marker.actionType == SponsorActionType.FULL -> context?.getString(R.string.w9v_sponsor_action_full) ?: "整段标记"
        marker.actionType == SponsorActionType.POI -> context?.getString(R.string.w9v_sponsor_poi_only) ?: "仅定位"
        behavior == SponsorBlockSegmentBehavior.DISABLED -> context?.getString(R.string.w9v_sponsor_disabled) ?: "禁用"
        marker.actionType == SponsorActionType.MUTE && behavior == SponsorBlockSegmentBehavior.AUTOMATIC -> context?.getString(R.string.w9v_sponsor_always_mute) ?: "总是静音"
        marker.actionType == SponsorActionType.MUTE && behavior == SponsorBlockSegmentBehavior.SKIP_ONCE -> context?.getString(R.string.w9v_sponsor_mute_once) ?: "静音一次"
        else -> behavior.label
    },
    seekTargetMs = when {
        marker.actionType == SponsorActionType.FULL -> null
        marker.actionType == SponsorActionType.POI || marker.actionType == SponsorActionType.MUTE ||
            behavior == SponsorBlockSegmentBehavior.MARKER_ONLY -> marker.startTimeMs
        else -> marker.endTimeMs
    },
    seekDescription = if (marker.actionType == SponsorActionType.POI || marker.actionType == SponsorActionType.MUTE ||
        behavior == SponsorBlockSegmentBehavior.MARKER_ONLY
    ) (context?.getString(R.string.w9v_sponsor_jump_here) ?: "跳至此片段") else (context?.getString(R.string.w9v_sponsor_skip_this) ?: "跳过此片段"),
)

internal fun formatSponsorSegmentInfoTime(milliseconds: Long): String {
    if (milliseconds == 0L) return "00:00"
    val seconds = milliseconds / 1000L
    val minutes = (seconds / 60L % 60L).toString().padStart(2, '0')
    val secondsText = (seconds % 60L).toString().padStart(2, '0') + "." +
        (milliseconds % 1000L).toString().padStart(3, '0')
    val hours = seconds / 3600L
    return if (hours == 0L) "$minutes:$secondsText" else "${hours.toString().padStart(2, '0')}:$minutes:$secondsText"
}

/**
 * 片段列表、投票与类别选择共用标准对话框。
 * 操作由调用方生命周期作用域提交；关闭面板不会取消已经发出的投票。
 */
@Composable
fun PlayerSponsorSegmentsPanel(
    markers: List<SponsorProgressMarker>,
    behaviorForCategory: (String) -> SponsorBlockSegmentBehavior,
    onSeek: (Long) -> Unit,
    onVote: (segmentId: String, voteType: Int) -> Unit,
    onChangeCategory: (segmentId: String, category: String) -> Unit,
    onDismiss: () -> Unit,
    allowVoting: Boolean = true,
    categoryColors: Map<String, String> = emptyMap(),
    minimumSegmentDurationSeconds: Float = 0f,
    onSkip: ((String) -> Unit)? = null,
    upMid: Long = 0L,
    upName: String = "",
    isUpWhitelisted: Boolean = false,
    onToggleUpWhitelist: (() -> Unit)? = null,
) {
    var selectedSegment by remember { mutableStateOf<SponsorProgressMarker?>(null) }
    var choosingCategory by remember { mutableStateOf(false) }
    val selected = selectedSegment
    val back = {
        when {
            choosingCategory -> choosingCategory = false
            selectedSegment != null -> selectedSegment = null
            else -> onDismiss()
        }
    }
    val lfmtSponsorCtx = androidx.compose.ui.platform.LocalContext.current
    SponsorInfoDialog(onDismiss = back, paneTitle = stringResource(when {
        choosingCategory -> R.string.w9v_sponsor_change_category
        selected != null -> R.string.w9v_sponsor_vote_title
        else -> R.string.w9v_entry_sponsor_segments
    })) {
        when {
            selected == null -> {
                if (upMid > 0L && onToggleUpWhitelist != null) {
                    val displayName = upName.ifBlank { "MID $upMid" }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Switch, onClick = onToggleUpWhitelist)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.w9v_sponsor_whitelist_up_title),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = stringResource(
                                    if (isUpWhitelisted) R.string.w9v_sponsor_whitelist_up_on_fmt
                                    else R.string.w9v_sponsor_whitelist_up_off_fmt,
                                    displayName,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        AppSwitch(
                            checked = isUpWhitelisted,
                            onCheckedChange = { onToggleUpWhitelist() },
                        )
                    }
                    if (markers.isNotEmpty()) {
                        AppHorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
                markers.forEach { marker ->
                val behavior = if (marker.endTimeMs - marker.startTimeMs < minimumSegmentDurationSeconds * 1_000f) {
                    SponsorBlockSegmentBehavior.MARKER_ONLY
                } else behaviorForCategory(marker.category)
                val row = resolveSponsorSegmentInfoRow(marker, behavior, lfmtSponsorCtx)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp)
                        .then(if (allowVoting) Modifier.clickable(role = Role.Button) { selectedSegment = marker } else Modifier)
                        .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SponsorCategoryTitle(row.title, sponsorInfoColor(marker.category, marker.colorHex))
                        Text(row.timeRange, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val sourceInfo = marker.note.ifBlank {
                            marker.sourceDisplayLabel
                        }
                        if (sourceInfo.isNotBlank()) {
                            Text(
                                text = sourceInfo,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                                maxLines = 1,
                            )
                        }
                    }
                    Text(row.behaviorLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (row.seekTargetMs != null) {
                        Box(
                            Modifier.size(48.dp).semantics { contentDescription = row.seekDescription }
                                .clickable(role = Role.Button) {
                                    onDismiss()
                                    val isSkipAction = !(marker.actionType == SponsorActionType.POI || marker.actionType == SponsorActionType.MUTE || behavior == SponsorBlockSegmentBehavior.MARKER_ONLY)
                                    if (isSkipAction && onSkip != null) {
                                        onSkip(marker.segmentId)
                                    } else onSeek(row.seekTargetMs)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            val tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            if (marker.actionType == SponsorActionType.POI || marker.actionType == SponsorActionType.MUTE ||
                                behavior == SponsorBlockSegmentBehavior.MARKER_ONLY
                            ) {
                                AppIcon(Icons.Outlined.MyLocation, null, Modifier.size(18.dp), tint)
                            } else SponsorStepOverIcon(tint)
                        }
                    } else Spacer(Modifier.width(10.dp))
                }
                }
            }
            choosingCategory -> SponsorCategory.ALL_CATEGORIES.filter { category ->
                if (selected.isLocal) selected.actionType in sponsorBlockAllowedActionTypes(category)
                else category !in SponsorCategory.AIGC_CATEGORIES
            }.forEach { category ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .clickable(role = Role.Button) {
                            onChangeCategory(selected.segmentId, category)
                            onDismiss()
                        }.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SponsorCategoryTitle(
                        SponsorCategory.getSponsorVideoLabelTitle(category),
                        sponsorInfoColor(category, categoryColors[category]),
                    )
                }
            }
            else -> {
                SponsorVoteOption(stringResource(if (selected.isLocal) R.string.w9v_sponsor_confirm_local else R.string.w9v_sponsor_upvote)) {
                    onVote(selected.segmentId, 1)
                    onDismiss()
                }
                SponsorVoteOption(stringResource(if (selected.isLocal) R.string.w9v_sponsor_false_positive_local else R.string.w9v_sponsor_downvote)) {
                    onVote(selected.segmentId, 0)
                    onDismiss()
                }
                if (selected.isLocal || selected.actionType != SponsorActionType.FULL) {
                    SponsorVoteOption(stringResource(R.string.w9v_sponsor_change_category)) { choosingCategory = true }
                }
            }
        }
    }
}

@Composable
private fun SponsorInfoDialog(onDismiss: () -> Unit, paneTitle: String, content: @Composable ColumnScope.() -> Unit) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        contentLayout = remember { resolveAppExpandedContentDialogLayoutPolicy() },
        title = { AppText(paneTitle) },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .semantics { this.paneTitle = paneTitle },
                content = content,
            )
        },
        confirmButton = {
            AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.w9v_close)) }
        },
    )
}

@Composable
private fun SponsorCategoryTitle(title: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Text(title, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SponsorVoteOption(text: String, onClick: () -> Unit) {
    Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth()
        .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp))
}

private fun sponsorInfoColor(category: String, configuredHex: String?): Color {
    val hex = configuredHex?.takeIf { it.length == 7 && it.startsWith('#') }
    val rgb = hex?.substring(1)?.toLongOrNull(16)
        ?: defaultSponsorBlockCategoryColor(category).substring(1).toLong(16)
    return Color(0xFF000000L or rgb)
}

// Material Design Icons debug-step-over, also used by PiliPlus' segment dialog.
// Source: https://github.com/Templarian/MaterialDesign/blob/master/svg/debug-step-over.svg
private val SponsorStepOverVector = ImageVector.Builder(
    name = "SponsorDebugStepOver", defaultWidth = 24.dp, defaultHeight = 24.dp,
    viewportWidth = 24f, viewportHeight = 24f,
).addPath(
    pathData = PathParser().parsePathString(
        "M12,14A2,2 0 0,1 14,16A2,2 0 0,1 12,18A2,2 0 0,1 10,16A2,2 0 0,1 12,14M23.46,8.86L21.87,15.75L15,14.16L18.8,11.78C17.39,9.5 14.87,8 12,8C8.05,8 4.77,10.86 4.12,14.63L2.15,14.28C2.96,9.58 7.06,6 12,6C15.58,6 18.73,7.89 20.5,10.72L23.46,8.86Z",
    ).toNodes(),
    fill = SolidColor(Color.Black),
).build()

@Composable
private fun SponsorStepOverIcon(tint: Color) {
    Icon(SponsorStepOverVector, null, Modifier.size(18.dp), tint)
}
