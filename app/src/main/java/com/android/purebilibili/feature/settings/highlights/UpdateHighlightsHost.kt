package com.android.purebilibili.feature.settings.highlights

import android.content.Context
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.feature.web.ANNUAL_REPORT_INVITE
import com.android.purebilibili.feature.web.ANNUAL_REPORT_URL
import com.android.purebilibili.feature.web.annualReportAvailable
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.rememberSystemWindowNavigationControl
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WatchLater
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.BuildConfig
import com.android.purebilibili.core.store.AppThemeSettings
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.UpdateHighlightsStore
import com.android.purebilibili.core.theme.*
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.appScrollBoundaryHaptics
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.feature.settings.DarkThemeStyle
import com.android.purebilibili.feature.settings.DonateDialog
import com.android.purebilibili.feature.settings.DonationDialogOrigin
import com.android.purebilibili.feature.settings.SettingsIconRole
import com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString
import androidx.compose.ui.res.stringResource

internal val LocalUpdateHighlightNavigator = staticCompositionLocalOf<(UpdateHighlightAction) -> Unit> { {} }

@Suppress("DEPRECATION")
private fun isExistingInstallation(context: Context): Boolean {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    return info.lastUpdateTime > info.firstInstallTime
}

/**
 * Post-update congratulations & release highlights bottom sheet.
 *
 * Automatically appears once on an idle homepage after a version upgrade, congratulating the user
 * and previewing the latest release highlights with one-tap jump to each feature area.
 * Settings -> 关于 -> 本次更新 may reopen the same latest-release sheet at any time.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UpdateHighlightsHost(
    allowAutomatic: Boolean = false,
    isFeedScrolling: Boolean = false,
    manualOpen: Boolean = false,
    onManualDismiss: () -> Unit = {},
    onAnnualReport: ((BiliPaiNavKey.Web) -> Unit)? = null,
    onNavigateToHighlight: ((UpdateHighlightAction) -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val defaultNavigator = LocalUpdateHighlightNavigator.current
    val navigateToHighlight = onNavigateToHighlight ?: defaultNavigator
    // Observe lifecycle transitions even below STARTED, so a background pause cancels the invite delay.
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val isWindowFocused = androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused
    val isResumed = lifecycleState == Lifecycle.State.RESUMED
    val canTriggerAutomatically = shouldTriggerAutomaticUpdateHighlights(
        allowAutomatic = allowAutomatic,
        isResumed = isResumed,
        isWindowFocused = isWindowFocused,
        isFeedScrolling = isFeedScrolling,
    )
    val canKeepAutomaticSheetVisible = shouldKeepAutomaticUpdateHighlightsVisible(
        allowAutomatic = allowAutomatic,
        isResumed = isResumed,
    )
    val settings by remember(context) { SettingsManager.getAppThemeSettings(context) }
        .collectAsStateWithLifecycle(initialValue = null)
    val history by remember(context) { UpdateHighlightsStore.history(context) }
        .collectAsStateWithLifecycle(initialValue = UpdateHighlightHistory())
    var initialized by remember { mutableStateOf(false) }
    var automaticIds by rememberSaveable { mutableStateOf("") }
    var pendingBatchIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var previewSnapshot by remember { mutableStateOf<AppThemeSettings?>(null) }
    var applied by rememberSaveable { mutableStateOf(false) }
    var applying by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var reviewingAgreement by rememberSaveable { mutableStateOf(false) }
    var showDonateDialog by rememberSaveable { mutableStateOf(false) }
    val donationOrigin = remember { DonationDialogOrigin() }
    val glassEnabled = LocalAppThemeConfig.current.liquidGlassEnabled

    LaunchedEffect(context, manualOpen) {
        // Manual browsing must not establish an upgrade baseline or consume automatic prompts.
        if (!manualOpen) {
            try {
                val existing = withContext(Dispatchers.IO) { isExistingInstallation(context) }
                UpdateHighlightsStore.prepare(context, BuildConfig.VERSION_CODE, existing)
                initialized = true
            } catch (_: IOException) {
                // Leave history untouched; the next entry can retry without repeated sheets.
            }
        }
    }
    val currentSettings = settings
    val pending = remember(history.pendingIds, currentSettings) {
        if (currentSettings == null) {
            emptyList()
        } else {
            resolveAutomaticReleaseHighlights(
                versionCode = BuildConfig.VERSION_CODE,
                pendingIds = history.pendingIds,
                settings = currentSettings,
            )
        }
    }
    val account by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    var reportHandled by rememberSaveable { mutableStateOf(false) }
    val invite = !manualOpen && onAnnualReport != null && !reportHandled &&
        ANNUAL_REPORT_INVITE in history.pendingIds && (account.mid ?: 0L) > 0L &&
        annualReportAvailable()
    if (initialized && canTriggerAutomatically && invite && automaticIds.isEmpty() && !showDonateDialog) {
        val invitedAccount = account
        AnnualReportInvitation { report ->
            if (!reportHandled && invitedAccount == TokenManager.accountIdentity.value) {
                reportHandled = true
                scope.launch {
                    try {
                        UpdateHighlightsStore.markPresented(context, setOf(ANNUAL_REPORT_INVITE))
                    } catch (error: IOException) {
                        android.util.Log.w("UpdateHighlights", "Cannot save annual report choice", error)
                    }
                }
                if (report != null && annualReportAvailable()) onAnnualReport?.invoke(report)
            }
        }
    }
    LaunchedEffect(initialized, canTriggerAutomatically, pending, manualOpen, invite) {
        if (invite) return@LaunchedEffect
        if (!initialized || !canTriggerAutomatically || manualOpen || automaticIds.isNotEmpty() || pending.isEmpty()) {
            return@LaunchedEffect
        }
        delay(AUTOMATIC_UPDATE_HIGHLIGHTS_IDLE_DELAY_MS)
        androidx.compose.runtime.withFrameNanos { }
        // Only record the pending batch locally until the user actually dismisses or acts on the sheet,
        // so a transient pause/route jitter right after reveal cannot permanently swallow the highlights.
        pendingBatchIds = history.pendingIds - ANNUAL_REPORT_INVITE
        automaticIds = pending.joinToString(",") { it.id }
    }
    LaunchedEffect(manualOpen, canKeepAutomaticSheetVisible, showDonateDialog, reviewingAgreement) {
        if (!manualOpen && !canKeepAutomaticSheetVisible && !showDonateDialog && !reviewingAgreement &&
            automaticIds.isNotEmpty() && previewSnapshot == null && !applied
        ) {
            automaticIds = ""
        }
    }
    // Already enabled features need no invitation if the user later switches away again.
    LaunchedEffect(currentSettings, history.pendingIds) {
        if (currentSettings != null) {
            val activeIds = updateHighlightCatalog.filter {
                it.id in history.pendingIds && isUpdateHighlightAlreadyEnabled(it, currentSettings)
            }.map { it.id }.toSet()
            if (activeIds.isNotEmpty()) {
                try {
                    UpdateHighlightsStore.markPresented(context, activeIds)
                } catch (_: IOException) {
                    // Recheck on a later entry; already-enabled features are never invited.
                }
            }
        }
    }
    val features = if (manualOpen) {
        latestReleaseHighlights(BuildConfig.VERSION_CODE)
    } else {
        val ids = automaticIds.split(',').filter { it.isNotBlank() }.toSet()
        latestReleaseHighlights(BuildConfig.VERSION_CODE).filter { it.id in ids }
    }
    LaunchedEffect(manualOpen, features.map { it.id }) {
        if (manualOpen && features.isNotEmpty()) {
            try {
                UpdateHighlightsStore.markPresented(context, features.map { it.id }.toSet())
            } catch (_: IOException) {
                // Manual access remains available even if invitation history cannot be saved.
            }
        }
    }
    DonateDialog(
        visible = showDonateDialog,
        origin = donationOrigin,
        onDismiss = {
            showDonateDialog = false
            onManualDismiss()
        },
    )
    val listScrollState = rememberScrollState()
    if (reviewingAgreement) {
        com.android.purebilibili.feature.agreement.UserAgreementReviewDialog(
            startAtChanges = true,
            onDismiss = { reviewingAgreement = false },
        )
        return
    }
    if ((!manualOpen && (!canKeepAutomaticSheetVisible || automaticIds.isEmpty())) || currentSettings == null || showDonateDialog) return

    val snapshot = previewSnapshot
    fun markAutomaticBatchConsumed() {
        val batchIds = pendingBatchIds.ifEmpty {
            automaticIds.split(',').filter { it.isNotBlank() }.toSet()
        }
        pendingBatchIds = emptySet()
        if (!manualOpen && batchIds.isNotEmpty()) {
            scope.launch {
                try {
                    UpdateHighlightsStore.markPresented(context, batchIds)
                } catch (_: IOException) {
                    // Retry on next entry if persistence fails.
                }
            }
        }
    }
    fun dismiss() {
        if (applying) return
        markAutomaticBatchConsumed()
        automaticIds = ""
        previewSnapshot = null
        applied = false
        message = null
        onManualDismiss()
    }

    if (snapshot != null || applied) {
        AppAlertDialog(
            onDismissRequest = ::dismiss,
            title = { Text(if (applied) localizedString(R.string.w16a_hl_cmf_applied, "已应用新配色") else localizedString(R.string.w16a_hl_cmf_preview, "预览 CMF 配色")) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.62f).dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (applied) {
                        Text(localizedString(R.string.w16a_hl_cmf_enabled_msg, "已启用 Standard · Cmf · SPEC_2026。可随时在外观设置中选择其他配色。"))
                    } else if (snapshot != null) {
                        Text(localizedString(R.string.w16a_hl_cmf_apply_hint, "应用后将切换为 Standard · Cmf · SPEC_2026，保留颜色来源、种子色、对比度及高级覆盖色。"))
                        CmfComparison(snapshot, glassEnabled)
                        Text(localizedString(R.string.w16a_hl_cmf_prev_hint, "仅预览不会保存设置。"), style = MaterialTheme.typography.bodySmall)
                    }
                    message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                if (snapshot != null && !applied) {
                    if (applying) {
                        Text(localizedString(R.string.w16a_applying, "正在应用…"))
                    } else {
                        AppDialogAction(onClick = {
                            if (applying) return@AppDialogAction
                            applying = true
                            scope.launch {
                                try {
                                    applied = SettingsManager.applyCmfUpdateTrial(context, snapshot)
                                    if (applied) {
                                        previewSnapshot = null
                                    } else {
                                        previewSnapshot = null
                                        message = localizedString(R.string.w16a_hl_cmf_stale, "设置已发生变化，请重新预览后再应用。")
                                    }
                                } catch (_: IOException) {
                                    message = localizedString(R.string.w16a_save_fail_later, "保存失败，请稍后重试。")
                                } finally {
                                    applying = false
                                }
                            }
                        }) { Text(localizedString(R.string.w16a_hl_apply_palette_btn, "应用新配色")) }
                    }
                } else {
                    AppDialogAction(onClick = ::dismiss) { Text(localizedString(R.string.w11_done, "完成")) }
                }
            },
            dismissButton = {
                if (snapshot != null && !applying) {
                    AppDialogAction(onClick = { previewSnapshot = null; message = null }) { Text(localizedString(R.string.w11_back, "返回")) }
                }
            },
        )
        return
    }

    val displayVersionName = remember { formatDisplayVersionName(BuildConfig.VERSION_NAME) }
    val editionLabel = remember(displayVersionName) { resolveReleaseEditionLabel(displayVersionName) }
    val maxScrollHeight = (LocalConfiguration.current.screenHeightDp * 0.56f).dp
    val entranceEnabled = LocalAppThemeConfig.current.uiEntranceAnimationEnabled
    val primaryTextColor = AppContentColors.primaryText()
    val secondaryTextColor = AppContentColors.secondaryText()

    fun handleFeatureClick(feature: UpdateHighlight) {
        val action = feature.action ?: return
        when (action) {
            UpdateHighlightAction.REVIEW_AGREEMENT -> reviewingAgreement = true
            UpdateHighlightAction.PREVIEW_CMF -> {
                previewSnapshot = currentSettings
                message = null
            }
            UpdateHighlightAction.OPEN_DONATE -> {
                markAutomaticBatchConsumed()
                automaticIds = ""
                previewSnapshot = null
                applied = false
                message = null
                showDonateDialog = true
            }
            else -> {
                dismiss()
                navigateToHighlight(action)
            }
        }
    }

    AppModalBottomSheet(onDismissRequest = ::dismiss) {
        val sheetGlassEnabled = LocalAppThemeConfig.current.liquidGlassEnabled
        val buttonContainerColor = if (sheetGlassEnabled) {
            primaryTextColor.copy(alpha = 0.10f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = 20.dp),
        ) {
            // 简洁左对齐标题行：无闪星圆盘、无渐变光晕、无重复文案
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .gentleUpdateHighlightEntrance(index = 0, enabled = entranceEnabled),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    AppText(
                        text = localizedString(R.string.w16a_hl_sheet_title, "更新内容"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = primaryTextColor,
                    )
                    editionLabel?.let { label ->
                        AppText(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = AppContentColors.accent(),
                        )
                    }
                }
                AppText(
                    text = "v$displayVersionName · ${BuildConfig.VERSION_CODE}",
                    style = com.android.purebilibili.core.ui.appCompactChipBaseTextStyle(),
                    color = secondaryTextColor,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            AppHorizontalDivider(
                thickness = 0.5.dp,
                color = AppSurfaceTokens.divider().copy(alpha = if (sheetGlassEnabled) 0.28f else 0.5f),
            )

            // 直接铺在弹窗底面的原生图文列表，无嵌套白盒、无彩色小方块
            val showTopFade by remember(listScrollState) {
                derivedStateOf { listScrollState.canScrollBackward }
            }
            val showBottomFade by remember(listScrollState) {
                derivedStateOf { listScrollState.canScrollForward }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = maxScrollHeight)
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithCache {
                        val fadeHeightPx = 22.dp.toPx()
                        val topFadeBrush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Color.Transparent,
                                1f to Color.Black,
                            ),
                            startY = 0f,
                            endY = fadeHeightPx,
                        )
                        val bottomFadeBrush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Color.Black,
                                1f to Color.Transparent,
                            ),
                            startY = (size.height - fadeHeightPx).coerceAtLeast(0f),
                            endY = size.height,
                        )
                        onDrawWithContent {
                            drawContent()
                            if (showTopFade && size.height > fadeHeightPx) {
                                drawRect(
                                    brush = topFadeBrush,
                                    topLeft = Offset.Zero,
                                    size = androidx.compose.ui.geometry.Size(size.width, fadeHeightPx),
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                            if (showBottomFade && size.height > fadeHeightPx) {
                                drawRect(
                                    brush = bottomFadeBrush,
                                    topLeft = Offset(0f, size.height - fadeHeightPx),
                                    size = androidx.compose.ui.geometry.Size(size.width, fadeHeightPx),
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                        }
                    }
                    .appScrollBoundaryHaptics(listScrollState)
                    .verticalScroll(listScrollState)
                    .padding(vertical = 8.dp),
            ) {
                if (features.isEmpty()) {
                    AppText(
                        text = localizedString(R.string.w16a_hl_no_notes, "当前版本暂无更新说明。"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryTextColor,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 20.dp),
                    )
                } else {
                    features.forEachIndexed { index, feature ->
                        val isCmfPreview = feature.action == UpdateHighlightAction.PREVIEW_CMF
                        val enabled = canPreviewUpdateHighlight(feature, currentSettings) &&
                            !isUpdateHighlightAlreadyEnabled(feature, currentSettings)
                        val clickable = feature.action != null && (!isCmfPreview || enabled)
                        val statusHint = when {
                            isUpdateHighlightAlreadyEnabled(feature, currentSettings) -> localizedString(R.string.w15_enabled, "已启用")
                            isCmfPreview && !canPreviewUpdateHighlight(feature, currentSettings) ->
                                localizedString(R.string.w16a_hl_need_md3_custom, "切换到 MD3 自定义配色后可预览")
                            else -> null
                        }
                        UpdateHighlightListRow(
                            feature = feature,
                            clickable = clickable,
                            statusHint = statusHint,
                            onClick = { handleFeatureClick(feature) },
                            modifier = Modifier.gentleUpdateHighlightEntrance(
                                index = index + 1,
                                enabled = entranceEnabled,
                            ),
                        )
                        if (index < features.lastIndex) {
                            AppHorizontalDivider(
                                modifier = Modifier.padding(start = 38.dp, end = 4.dp),
                                thickness = 0.5.dp,
                                color = AppSurfaceTokens.divider().copy(alpha = if (sheetGlassEnabled) 0.22f else 0.36f),
                            )
                        }
                    }
                }

                message?.let {
                    AppText(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 克制的原生底部按钮
            AppButton(
                onClick = ::dismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = AppChromeSizeTokens.MinimumTouchTarget)
                    .gentleUpdateHighlightEntrance(
                        index = (features.size + 1).coerceAtMost(6),
                        enabled = entranceEnabled,
                    ),
                shape = AppShapes.container(ContainerLevel.Card),
                containerColor = buttonContainerColor,
                contentColor = primaryTextColor,
            ) {
                AppText(
                    text = localizedString(R.string.w15_off, "关闭"),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = primaryTextColor,
                )
            }
        }
    }
}

private val UpdateHighlightGentleEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * 舒缓入场：仅首次挂载播放一次，全部变换在 graphicsLayer 阶段读取，不触发重组。
 */
private fun Modifier.gentleUpdateHighlightEntrance(
    index: Int,
    enabled: Boolean,
): Modifier = composed {
    val progress = remember(enabled) { Animatable(if (enabled) 0f else 1f) }
    LaunchedEffect(enabled) {
        if (!enabled) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        val staggerDelayMs = (index.coerceAtLeast(0).coerceAtMost(6) * 45L)
        if (staggerDelayMs > 0L) delay(staggerDelayMs)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 380,
                easing = UpdateHighlightGentleEaseOut,
            ),
        )
    }
    this.graphicsLayer {
        val t = progress.value
        alpha = t
        translationY = (1f - t) * 10.dp.toPx()
    }
}

@Composable
private fun UpdateHighlightListRow(
    feature: UpdateHighlight,
    clickable: Boolean,
    statusHint: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primaryTextColor = AppContentColors.primaryText()
    val secondaryTextColor = AppContentColors.secondaryText()
    val rowShape = AppShapes.container(ContainerLevel.Field)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(rowShape)
            .then(
                if (clickable) Modifier.clickable(onClickLabel = feature.actionLabel, onClick = onClick)
                else Modifier
            )
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AppIcon(
            imageVector = resolveUpdateHighlightIcon(feature),
            contentDescription = null,
            tint = secondaryTextColor,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp),
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            AppText(
                text = feature.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = primaryTextColor,
            )
            AppText(
                text = feature.description,
                style = MaterialTheme.typography.bodySmall,
                lineHeight = 18.sp,
                color = secondaryTextColor,
            )
            statusHint?.let { hint ->
                AppText(
                    text = hint,
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryTextColor,
                )
            }
        }

        if (clickable) {
            AppIcon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = secondaryTextColor.copy(alpha = 0.55f),
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp),
            )
        }
    }
}

@Composable
private fun resolveUpdateHighlightIcon(feature: UpdateHighlight): ImageVector = when (feature.icon) {
    UpdateHighlightIcon.SPEED -> Icons.Outlined.Speed
    UpdateHighlightIcon.CONTENT_CUT -> Icons.Outlined.EditNote
    UpdateHighlightIcon.CAST -> Icons.Outlined.Cast
    UpdateHighlightIcon.WIDGETS -> Icons.Outlined.GridView
    UpdateHighlightIcon.AUTO_FIX_HIGH -> Icons.Outlined.HighQuality
    UpdateHighlightIcon.CLEANING_SERVICES -> Icons.Outlined.DeleteSweep
    UpdateHighlightIcon.PALETTE -> Icons.Outlined.Palette
    UpdateHighlightIcon.FAVORITE -> Icons.Outlined.FavoriteBorder
    UpdateHighlightIcon.DOWNLOAD -> Icons.Outlined.Download
    UpdateHighlightIcon.HEADPHONES -> Icons.Outlined.Headphones
    UpdateHighlightIcon.HISTORY -> Icons.Outlined.History
    UpdateHighlightIcon.WATCH_LATER -> Icons.Outlined.WatchLater
    UpdateHighlightIcon.NOTIFICATIONS -> Icons.Outlined.Notifications
    UpdateHighlightIcon.PLAY_CIRCLE -> Icons.Outlined.PlayCircle
    UpdateHighlightIcon.HOME -> Icons.Outlined.Home
    UpdateHighlightIcon.TUNE -> Icons.Outlined.Tune
    UpdateHighlightIcon.FOLDABLE_HINGE -> rememberSettingsSemanticIcon(SettingsIconRole.FOLDABLE_UNFOLD_EFFECT)
    UpdateHighlightIcon.PREDICTIVE_BACK_GESTURE -> rememberSettingsSemanticIcon(SettingsIconRole.PREDICTIVE_BACK_GESTURE)
    UpdateHighlightIcon.VIDEO_COMPANION -> rememberSettingsSemanticIcon(SettingsIconRole.VIDEO_COMPANION)
    UpdateHighlightIcon.PLAYBACK_QUEUE -> rememberSettingsSemanticIcon(SettingsIconRole.AUTO_PLAY_NEXT)
    UpdateHighlightIcon.CREATOR_PROFILE -> rememberSettingsSemanticIcon(SettingsIconRole.HOME_UP_AVATAR)
    UpdateHighlightIcon.TOGGLE_SWITCH -> rememberSettingsSemanticIcon(SettingsIconRole.SWITCH_THUMB_MODE)
    UpdateHighlightIcon.TRANSITION_CURVE -> rememberSettingsSemanticIcon(SettingsIconRole.CARD_TRANSITION_MOTION)
    UpdateHighlightIcon.CHAPTER_SEGMENTS -> rememberSettingsSemanticIcon(SettingsIconRole.CHAPTER_DISPLAY)
    UpdateHighlightIcon.NETWORK_SHIELD -> rememberSettingsSemanticIcon(SettingsIconRole.PERMISSION)
    UpdateHighlightIcon.SEARCH -> rememberSettingsSemanticIcon(SettingsIconRole.PRIVACY_SEARCH_RECOMMENDATION)
    UpdateHighlightIcon.SWIPE_COLLAPSE -> rememberSettingsSemanticIcon(SettingsIconRole.HOME_HEADER_COLLAPSE)
    null -> when (feature.action) {
        UpdateHighlightAction.REVIEW_AGREEMENT -> rememberSettingsSemanticIcon(SettingsIconRole.PERMISSION)
        UpdateHighlightAction.OPEN_DONATE -> Icons.Outlined.FavoriteBorder
        UpdateHighlightAction.OPEN_PLUGINS_SETTINGS -> Icons.Outlined.Speed
        UpdateHighlightAction.OPEN_DOWNLOAD_LIST -> Icons.Outlined.Download
        UpdateHighlightAction.OPEN_ICON_SETTINGS,
        UpdateHighlightAction.OPEN_APPEARANCE_SETTINGS,
        UpdateHighlightAction.OPEN_IMAGE_DISPLAY_SETTINGS,
        UpdateHighlightAction.PREVIEW_CMF -> Icons.Outlined.Palette
        UpdateHighlightAction.OPEN_LISTEN_VIDEO -> Icons.Outlined.Headphones
        UpdateHighlightAction.OPEN_PERSONAL_RECAP -> Icons.Outlined.History
        UpdateHighlightAction.OPEN_WATCH_LATER -> Icons.Outlined.WatchLater
        UpdateHighlightAction.OPEN_CUSTOM_PUSH_SETTINGS -> Icons.Outlined.Notifications
        UpdateHighlightAction.OPEN_PLAYBACK_SETTINGS,
        UpdateHighlightAction.OPEN_DECODER_SETTINGS -> Icons.Outlined.PlayCircle
        UpdateHighlightAction.OPEN_HOME_SETTINGS,
        UpdateHighlightAction.OPEN_BOTTOM_BAR_SETTINGS -> Icons.Outlined.Home
        UpdateHighlightAction.OPEN_STORAGE_SETTINGS -> Icons.Outlined.DeleteSweep
        UpdateHighlightAction.OPEN_SETTINGS -> Icons.Outlined.Tune
        null -> Icons.Outlined.AutoAwesome
    }
}

@Composable
private fun CmfComparison(settings: AppThemeSettings, glassEnabled: Boolean, modifier: Modifier = Modifier) {
    val palettes = remember(settings, glassEnabled) {
        val seed = parseMd3CustomColorHex(settings.md3CustomColorHex)
        val configuration = ThemePreviewConfiguration(
            uiStyle = settings.uiStyle, source = settings.md3ColorSource,
            liquidGlassEnabled = glassEnabled, amoledDarkTheme = settings.darkThemeStyle == DarkThemeStyle.AMOLED,
            roleOverrides = settings.themeRoleOverrides, wallpaperOverrides = settings.wallpaperPaletteOverrides,
        )
        listOf(false, true).map { dark ->
            val current = resolveThemePreviewPalette(seed, dark, settings.colorStyle, settings.colorSpec,
                settings.colorContrast, settings.seedPaletteStyle, configuration).material
            val candidate = resolveThemePreviewPalette(seed, dark, PaletteStyle.Cmf(), ColorSpec.SpecVersion.SPEC_2026,
                settings.colorContrast, SeedPaletteStyle.Standard, configuration).material
            Triple(dark, current, candidate)
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        palettes.forEach { (dark, current, candidate) ->
            Text(if (dark) stringResource(R.string.theme_mode_dark) else stringResource(R.string.theme_mode_light), style = MaterialTheme.typography.titleSmall)
            listOf(localizedString(R.string.w15_current, "当前") to current, "CMF" to candidate).forEach { (label, scheme) ->
                Column(
                    Modifier.fillMaxWidth().background(scheme.surface).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(stringResource(R.string.w16a_hl_primary_text_fmt, label), color = scheme.onSurface)
                    Text(stringResource(R.string.w16a_hl_sub_text), color = scheme.onSurfaceVariant)
                    Text(stringResource(R.string.appearance_theme_preview_selected), color = scheme.onSecondaryContainer,
                        modifier = Modifier.background(scheme.secondaryContainer).padding(8.dp))
                }
            }
        }
    }
}

@Composable
private fun AnnualReportInvitation(onChoice: (BiliPaiNavKey.Web?) -> Unit) {
    val title = stringResource(R.string.annual_report_title)
    val report = BiliPaiNavKey.Web(ANNUAL_REPORT_URL, title)
    val dismiss = { onChoice(null) }
    val accent = MaterialTheme.colorScheme.primary
    val accentContainer = MaterialTheme.colorScheme.primaryContainer
    val onAccentContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val motionEnabled = com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current
    var visible by remember { mutableStateOf(!motionEnabled) }
    LaunchedEffect(motionEnabled) {
        if (motionEnabled) visible = true
    }

    // 非阻塞底部浮条：不遮暗屏幕、不拦截列表滑动，用户可继续浏览或一键进入/关闭。
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp)
            .navigationBarsPadding()
            .padding(bottom = 84.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        androidx.compose.animation.AnimatedVisibility(
            visible = visible,
            enter = androidx.compose.animation.fadeIn(tween(220)) +
                androidx.compose.animation.slideInVertically(tween(260)) { it / 2 },
            exit = androidx.compose.animation.fadeOut(tween(160)),
        ) {
            com.android.purebilibili.core.ui.components.AppSurface(
                shape = AppShapes.container(ContainerLevel.Floating),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 4.dp,
                shadowElevation = 8.dp,
                border = androidx.compose.foundation.BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                ),
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(AppShapes.container(ContainerLevel.Card))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(accentContainer, accent.copy(alpha = 0.22f)),
                                ),
                            ),
                    ) {
                        AppIcon(
                            imageVector = com.android.purebilibili.core.ui.rememberAppTvIcon(),
                            contentDescription = null,
                            tint = onAccentContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        AppText(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = AppContentColors.primaryText(),
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                        AppText(
                            text = stringResource(R.string.annual_report_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText(),
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                    val control = rememberSystemWindowNavigationControl(report, AppShapes.container(ContainerLevel.Pill)) {
                        onChoice(report)
                    }
                    AppButton(
                        onClick = control.onClick,
                        modifier = control.modifier,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        AppText(
                            text = stringResource(R.string.annual_report_view),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    com.android.purebilibili.core.ui.components.AppIconButton(
                        onClick = dismiss,
                        modifier = Modifier.size(32.dp),
                    ) {
                        AppIcon(
                            imageVector = com.android.purebilibili.core.ui.rememberAppClearIcon(),
                            contentDescription = stringResource(R.string.annual_report_skip),
                            tint = AppContentColors.secondaryText(),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
