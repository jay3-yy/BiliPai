package com.android.purebilibili.feature.audio.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppCheckbox
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.feature.audio.library.ListenVideoSection
import com.android.purebilibili.feature.audio.library.ListenVideoSectionPreferences
import com.android.purebilibili.feature.audio.library.displayTitle
import com.android.purebilibili.feature.audio.library.resolveDefaultListenVideoSection
import com.android.purebilibili.feature.audio.library.resolveVisibleListenVideoSections
import com.android.purebilibili.feature.audio.library.toggleListenVideoSectionVisibility

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ListenVideoSectionsCustomizeDialog(
    prefs: ListenVideoSectionPreferences,
    showDefaultSectionPicker: Boolean,
    blacklistCount: Int = 0,
    onOpenBlacklist: (() -> Unit)? = null,
    onSave: (hiddenSections: Set<ListenVideoSection>, defaultSection: ListenVideoSection) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var draftHidden by remember(prefs) { mutableStateOf(prefs.hiddenSections) }
    var draftDefault by remember(prefs) { mutableStateOf(prefs.defaultSection) }
    val draftVisible = remember(draftHidden) { resolveVisibleListenVideoSections(draftHidden) }
    val effectiveDefault = remember(draftDefault, draftVisible) {
        resolveDefaultListenVideoSection(draftDefault.name, draftVisible)
    }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText("听歌页顶部分类") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppText(
                    text = "取消勾选可隐藏不需要的分类，至少保留一个分类；仅保留一个时会自动隐藏顶部切换栏。",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ListenVideoSection.entries.forEach { section ->
                        val isVisible = section !in draftHidden
                        val isLastVisible = isVisible && draftVisible.size <= 1
                        val toggle: () -> Unit = {
                            val nextHidden = toggleListenVideoSectionVisibility(
                                currentHidden = draftHidden,
                                section = section,
                                visible = !isVisible,
                            )
                            if (nextHidden != null) {
                                draftHidden = nextHidden
                                val nextVisible = resolveVisibleListenVideoSections(nextHidden)
                                draftDefault = resolveDefaultListenVideoSection(draftDefault.name, nextVisible)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = !isLastVisible, role = Role.Checkbox, onClick = toggle)
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AppCheckbox(
                                checked = isVisible,
                                onCheckedChange = if (isLastVisible) null else { _ -> toggle() },
                                enabled = !isLastVisible,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                AppText(
                                    text = section.displayTitle(context),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = if (isLastVisible) AppContentColors.secondaryText() else AppContentColors.primaryText(),
                                )
                                if (isLastVisible) {
                                    AppText(
                                        text = "至少保留一个分类",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppContentColors.secondaryText(),
                                    )
                                }
                            }
                        }
                    }
                }
                if (showDefaultSectionPicker) {
                    HorizontalDivider(color = AppSurfaceTokens.divider().copy(alpha = 0.4f))
                    AppText(
                        text = "默认进入分类",
                        style = MaterialTheme.typography.labelLarge,
                        color = AppContentColors.secondaryText(),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        draftVisible.forEach { section ->
                            AppFilterChip(
                                selected = effectiveDefault == section,
                                onClick = { draftDefault = section },
                                label = { AppText(section.displayTitle(context)) },
                            )
                        }
                    }
                }
                if (onOpenBlacklist != null) {
                    HorizontalDivider(color = AppSurfaceTokens.divider().copy(alpha = 0.4f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onDismiss()
                                onOpenBlacklist()
                            }
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.Block,
                            contentDescription = null,
                            tint = AppContentColors.secondaryText(),
                        )
                        AppText(
                            text = stringResource(R.string.listen_blacklist_title),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            modifier = Modifier.weight(1f),
                        )
                        AppText(
                            text = stringResource(R.string.listen_blacklist_count_fmt, blacklistCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                        )
                    }
                }
            }
        },
        confirmButton = {
            AppDialogAction(
                onClick = {
                    onSave(draftHidden, effectiveDefault)
                    onDismiss()
                },
            ) {
                AppText("保存")
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText("取消")
            }
        },
    )
}
