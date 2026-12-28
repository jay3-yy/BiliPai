package com.android.purebilibili.feature.agreement

import com.android.purebilibili.core.ui.AppContentColors

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppSurface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.app.PureApplication
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppCard
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppSwitch
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.util.AnalyticsHelper
import com.android.purebilibili.core.util.CrashReporter
import kotlinx.coroutines.launch

/**
 * First-launch agreement gate: the app renders only after the user agrees to the
 * current agreement version; declining exits the app immediately.
 * The screen follows the active app theme and branches on dark/light.
 */
@Composable
fun UserAgreementGate(
    onNewlyAgreed: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val previousVersion = remember { UserAgreementStore.acceptedVersion(context) }
    var accepted by remember { mutableStateOf(!requiresAgreement(previousVersion)) }
    val initialChoice = remember { readInitialUserAgreementTelemetryChoice(context) }
    var crashTrackingEnabled by rememberSaveable(USER_AGREEMENT_VERSION) { mutableStateOf(initialChoice.crashTrackingEnabled) }
    var analyticsEnabled by rememberSaveable(USER_AGREEMENT_VERSION) { mutableStateOf(initialChoice.analyticsEnabled) }
    var isSaving by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }

    val reduceMotion = LocalSystemReduceMotion.current
    val enterSpec = AppMotionTokens.emphasizedSpec<Float>()
    val exitSpec = AppMotionTokens.expressiveSpec<Float>()

    AnimatedContent(
        targetState = accepted,
        transitionSpec = {
            if (reduceMotion) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                fadeIn(enterSpec) togetherWith fadeOut(exitSpec)
            }
        },
        label = "userAgreementGateTransition",
    ) { isAccepted ->
        if (isAccepted) {
            content()
        } else {
            UserAgreementGateScreen(
                previousVersion = previousVersion,
                crashTrackingEnabled = crashTrackingEnabled,
                onCrashTrackingChange = { crashTrackingEnabled = it },
                analyticsEnabled = analyticsEnabled,
                onAnalyticsChange = { analyticsEnabled = it },
                isSaving = isSaving,
                saveFailed = saveFailed,
                onAgree = {
                    if (isSaving || accepted) return@UserAgreementGateScreen
                    saveFailed = false
                    isSaving = true
                    scope.launch {
                        try {
                            SettingsManager.setCrashTrackingEnabled(context, crashTrackingEnabled)
                            SettingsManager.setAnalyticsEnabled(context, analyticsEnabled)
                            SettingsManager.setCrashTrackingConsentShown(context, true)
                            UserAgreementStore.accept(context)
                            val app = context.applicationContext as? PureApplication
                            if (app != null) {
                                app.onUserAgreementAccepted(
                                    crashTrackingEnabled = crashTrackingEnabled,
                                    analyticsEnabled = analyticsEnabled,
                                )
                            } else {
                                CrashReporter.setEnabled(crashTrackingEnabled)
                                AnalyticsHelper.setEnabled(analyticsEnabled)
                            }
                            onNewlyAgreed()
                            accepted = true
                        } catch (_: java.io.IOException) {
                            saveFailed = true
                        } finally {
                            isSaving = false
                        }
                    }
                },
            )
        }
    }
}

@Composable
internal fun UserAgreementGateScreen(
    previousVersion: Int,
    crashTrackingEnabled: Boolean,
    onCrashTrackingChange: (Boolean) -> Unit,
    analyticsEnabled: Boolean,
    onAnalyticsChange: (Boolean) -> Unit,
    isSaving: Boolean,
    saveFailed: Boolean,
    onAgree: () -> Unit,
) {
    val activity = LocalActivity.current
    val compact = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 480
    val darkTheme = com.android.purebilibili.core.ui.isAppInDarkTheme()
    val titleColor = if (darkTheme) MaterialTheme.colorScheme.onBackground
    else AppContentColors.primaryText()
    // The agree button unlocks only after the user has scrolled the full text to the bottom
    // (sticky: it stays enabled afterwards even if they scroll back up).
    // must observe layoutInfo through derivedStateOf: canScrollForward is not snapshot state
    // and would otherwise never recompose the button on scroll.
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val scrolledToEnd by androidx.compose.runtime.remember {
        androidx.compose.runtime.derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull() ?: return@derivedStateOf false
            last.index == info.totalItemsCount - 1 &&
                last.offset + last.size <= info.viewportEndOffset + 1
        }
    }
    var reachedBottom by rememberSaveable(USER_AGREEMENT_VERSION) { mutableStateOf(false) }
    val scrollScope = rememberCoroutineScope()
    val firstNewIndex = remember(previousVersion) {
        UserAgreementText.SECTIONS.indexOfFirst { it.isNewSince(previousVersion) }
    }
    androidx.compose.runtime.LaunchedEffect(scrolledToEnd) {
        if (scrolledToEnd) reachedBottom = true
    }
    AppSurface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            // Avoid the status bar / navigation bar so titles are never drawn underneath them.
            modifier = Modifier.fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = if (compact) 12.dp else 24.dp, vertical = if (compact) 4.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppText(
                stringResource(UserAgreementText.TITLE),
                style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
                color = titleColor,
                textAlign = TextAlign.Center,
            )
            AppCard(modifier = Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().padding(4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (firstNewIndex >= 0) {
                        item(key = "agreement_changes", contentType = "summary") {
                            AgreementUpdateNotice {
                                scrollScope.launch { listState.scrollToItem(firstNewIndex + 1) }
                            }
                        }
                    }
                    UserAgreementText.SECTIONS.forEach { section ->
                        item(key = section.title, contentType = "section") {
                            AgreementSectionContent(section, highlighted = section.isNewSince(previousVersion))
                        }
                    }
                    item(key = "telemetry_preferences", contentType = "preferences") {
                        UserAgreementTelemetryPreferences(
                            crashTrackingEnabled = crashTrackingEnabled,
                            onCrashTrackingChange = onCrashTrackingChange,
                            analyticsEnabled = analyticsEnabled,
                            onAnalyticsChange = onAnalyticsChange,
                            enabled = !isSaving,
                        )
                    }
                    item(key = "agreement_end", contentType = "end") {
                        AppText(
                            stringResource(com.android.purebilibili.R.string.user_agreement_read_to_end),
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText(),
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            if (saveFailed) {
                AppText(stringResource(R.string.agreement_save_failed), color = AppContentColors.error())
            }
            AppButton(
                onClick = onAgree,
                enabled = reachedBottom && !isSaving,
                modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp),
            ) {
                AppText(
                    stringResource(
                        if (reachedBottom) com.android.purebilibili.R.string.user_agreement_agree_continue
                        else com.android.purebilibili.R.string.user_agreement_read_to_end_action
                    )
                )
            }
            AppTextButton(
                onClick = { activity?.finishAffinity() },
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp),
            ) { AppText(stringResource(com.android.purebilibili.R.string.user_agreement_decline_exit)) }
        }
    }
}

@Composable
private fun UserAgreementTelemetryPreferences(
    crashTrackingEnabled: Boolean,
    onCrashTrackingChange: (Boolean) -> Unit,
    analyticsEnabled: Boolean,
    onAnalyticsChange: (Boolean) -> Unit,
    enabled: Boolean,
) {
    var showDisclosureDialog by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AppHorizontalDivider(modifier = Modifier.padding(bottom = 4.dp))
        AppText(
            text = stringResource(R.string.user_agreement_telemetry_section_title),
            style = MaterialTheme.typography.titleSmall,
            color = AppContentColors.accent(),
        )
        AppText(
            text = stringResource(R.string.user_agreement_telemetry_section_hint),
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText(),
        )
        UserAgreementTelemetryToggleRow(
            title = stringResource(R.string.user_agreement_crash_tracking_title),
            subtitle = stringResource(R.string.user_agreement_crash_tracking_subtitle),
            checked = crashTrackingEnabled,
            enabled = enabled,
            onCheckedChange = onCrashTrackingChange,
        )
        UserAgreementTelemetryToggleRow(
            title = stringResource(R.string.user_agreement_analytics_title),
            subtitle = stringResource(R.string.user_agreement_analytics_subtitle),
            checked = analyticsEnabled,
            enabled = enabled,
            onCheckedChange = onAnalyticsChange,
        )
        AppTextButton(
            onClick = { showDisclosureDialog = true },
            enabled = enabled,
        ) {
            AppText(stringResource(R.string.w15_agr_view_telemetry))
        }
    }
    if (showDisclosureDialog) {
        val scrollState = rememberScrollState()
        com.android.purebilibili.core.ui.AppAlertDialog(
            onDismissRequest = { showDisclosureDialog = false },
            title = { AppText(stringResource(R.string.w15_agr_telemetry_title), fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    com.android.purebilibili.feature.settings.TELEMETRY_DISCLOSURE_SECTIONS.forEach { section ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            AppText(
                                text = section.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = AppContentColors.primaryText(),
                            )
                            section.items.forEach { line ->
                                AppText(
                                    text = "• $line",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppContentColors.secondaryText(),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                AppDialogAction(onClick = { showDisclosureDialog = false }) {
                    AppText(stringResource(R.string.w15_got_it))
                }
            },
        )
    }
}

@Composable
private fun UserAgreementTelemetryToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.container(ContainerLevel.Field))
            .clickable(
                enabled = enabled,
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) },
            )
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            AppText(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = AppContentColors.primaryText(),
            )
            AppText(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        AppSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

@Composable
private fun AgreementUpdateNotice(onJump: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        AppText(
            stringResource(R.string.agreement_update_summary),
            style = MaterialTheme.typography.bodyMedium,
            color = AppContentColors.primaryText(),
        )
        AppTextButton(onClick = onJump, modifier = Modifier.heightIn(min = 48.dp)) {
            AppText(stringResource(R.string.agreement_jump_to_new))
        }
    }
}

@Composable
private fun AgreementSectionContent(section: UserAgreementSection, highlighted: Boolean) {
    val accent = AppContentColors.accent()
    val decoration = if (highlighted) {
        Modifier.clip(AppShapes.container(ContainerLevel.Field)).background(accent.copy(alpha = 0.10f))
    } else Modifier
    Column(
        modifier = Modifier.fillMaxWidth().then(decoration).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (highlighted) {
            AppText(
                stringResource(R.string.agreement_new_section),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
        }
        AppText(
            stringResource(section.title),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (highlighted) AppContentColors.primaryText() else accent,
        )
        section.bodyLines.forEach { line ->
            LinkifiedText(stringResource(line), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun UserAgreementBody(modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        UserAgreementText.SECTIONS.forEach { section ->
            AgreementSectionContent(section, highlighted = section.introducedVersion == USER_AGREEMENT_VERSION)
        }
    }
}

private val URL_REGEX = Regex("""https?://[A-Za-z0-9./_%?=&:#~+-]+""")

/** Renders text with highlighted, clickable URLs (e.g. the open-source repo link). */
@Composable
private fun LinkifiedText(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
) {
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    val linkColor = AppContentColors.accent()
    val linkStyle = androidx.compose.ui.text.SpanStyle(
        color = linkColor,
        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
    )
    val annotated = androidx.compose.ui.text.buildAnnotatedString {
        var cursor = 0
        URL_REGEX.findAll(text).forEach { match ->
            val range = match.range
            if (range.first > cursor) append(text.substring(cursor, range.first))
            val url = match.value
            withLink(androidx.compose.ui.text.LinkAnnotation.Url(
                url,
                androidx.compose.ui.text.TextLinkStyles(style = linkStyle),
            ) { uriHandler.openUri(url) }) { append(url) }
            cursor = range.last + 1
        }
        if (cursor < text.length) append(text.substring(cursor))
    }
    AppText(annotated, style = style)
}

/** Read-only review dialog, e.g. from the login screen footer. Follows the active theme. */
@Composable
fun UserAgreementReviewDialog(startAtChanges: Boolean = false, onDismiss: () -> Unit) {
    var changesOnly by rememberSaveable(startAtChanges) { mutableStateOf(startAtChanges) }
    com.android.purebilibili.core.ui.AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(UserAgreementText.TITLE)) },
        text = {
            androidx.compose.runtime.key(changesOnly) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (changesOnly) {
                        UserAgreementText.SECTIONS.filter { it.introducedVersion == USER_AGREEMENT_VERSION }
                            .forEach { AgreementSectionContent(it, highlighted = true) }
                        AppTextButton(onClick = { changesOnly = false }) {
                            AppText(stringResource(R.string.onboarding_view_user_agreement_summary))
                        }
                    } else {
                        UserAgreementBody()
                    }
                }
            }
        },
        confirmButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(com.android.purebilibili.R.string.common_close))
            }
        },
    )
}
