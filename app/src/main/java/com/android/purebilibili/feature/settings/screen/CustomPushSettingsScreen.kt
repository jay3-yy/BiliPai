package com.android.purebilibili.feature.settings

import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.app.StatusBarScrollableContent

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.push.BiliPaiNotificationDispatcher
import com.android.purebilibili.core.push.CustomPushConfig
import com.android.purebilibili.core.push.ImportedPushConfig
import com.android.purebilibili.core.push.PushChannelMode
import com.android.purebilibili.core.push.PushConfigStore
import com.android.purebilibili.core.push.PushConfigTransfer
import com.android.purebilibili.core.push.PushDeliveryLogEntry
import com.android.purebilibili.core.push.PushIngressRouter
import com.android.purebilibili.core.push.fcm.FcmAvailability
import com.android.purebilibili.core.push.fcm.FcmPushController
import com.android.purebilibili.core.push.fcm.FcmTokenResult
import com.android.purebilibili.core.push.unifiedpush.UnifiedPushDistributorInfo
import com.android.purebilibili.core.push.unifiedpush.UnifiedPushProtocol
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.components.AppChoiceOption
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppPreferenceSectionTitle
import com.android.purebilibili.core.ui.components.AppSingleChoicePreference
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextField
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.feature.settings.ui.LocalSettingsTopContentPadding
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CustomPushSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val destinationCopy = remember { settingsDestinationCopy(SettingsSearchTarget.CUSTOM_PUSH) }
    val configFlow = remember(context) { PushConfigStore.observeConfig(context) }
    val config by configFlow.collectAsStateWithLifecycle(initialValue = CustomPushConfig())
    val bottomContentPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var distributors by remember { mutableStateOf<List<UnifiedPushDistributorInfo>>(emptyList()) }
    var fcmAvailability by remember { mutableStateOf<FcmAvailability>(FcmAvailability.Ready) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isFcmFetching by remember { mutableStateOf(false) }

    var showRelayDialog by remember { mutableStateOf(false) }
    var draftRelayUrl by remember { mutableStateOf("") }
    var showRotateKeyConfirm by remember { mutableStateOf(false) }
    var showLogsDialog by remember { mutableStateOf(false) }
    var showQrExportSheet by remember { mutableStateOf(false) }
    var showQrImportSheet by remember { mutableStateOf(false) }
    var pendingImportedConfig by remember { mutableStateOf<ImportedPushConfig?>(null) }
    var pendingTestEncrypted by remember { mutableStateOf<Boolean?>(null) }

    fun refreshEnvironment() {
        distributors = UnifiedPushProtocol.listInstalledDistributors(context)
        fcmAvailability = FcmPushController.checkAvailability(context)
        BiliPaiNotificationDispatcher.ensureChannels(context)
    }

    fun copyToClipboard(label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, context.getString(R.string.w8s_push_copied_format, label), Toast.LENGTH_SHORT).show()
    }

    fun openSystemNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    },
                )
            }
        }
    }

    fun hasNotificationPermission(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
    }

    fun triggerLocalSelfTest(encryptedLoopback: Boolean) {
        scope.launch {
            try {
                val outcome = PushIngressRouter.runLocalSelfTest(context, encryptedLoopback)
                statusMessage = if (outcome.accepted) {
                    context.getString(if (encryptedLoopback) R.string.w8s_push_test_loopback_ok else R.string.w8s_push_test_local_ok)
                } else {
                    context.getString(R.string.w8s_push_test_blocked_format, outcome.detail)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val encrypted = pendingTestEncrypted
        pendingTestEncrypted = null
        if (granted && encrypted != null) {
            triggerLocalSelfTest(encrypted)
        } else if (!granted) {
            statusMessage = context.getString(R.string.w8s_push_permission_missing)
        }
    }

    fun requestOrRunSelfTest(encryptedLoopback: Boolean) {
        if (!hasNotificationPermission() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pendingTestEncrypted = encryptedLoopback
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            triggerLocalSelfTest(encryptedLoopback)
        }
    }

    fun registerUnifiedPush(distributorPackage: String) {
        scope.launch {
            try {
                val initialized = PushConfigStore.ensureInitialized(context)
                PushConfigStore.setUnifiedPushDistributor(context, distributorPackage)
                UnifiedPushProtocol.register(
                    context = context,
                    distributorPackage = distributorPackage,
                    instanceToken = initialized.unifiedPushInstanceToken,
                )
                statusMessage = context.getString(R.string.w8s_push_up_registering)
            } catch (cancellation: CancellationException) {
                throw cancellation
            }
        }
    }

    fun refreshFcmToken() {
        scope.launch {
            isFcmFetching = true
            try {
                when (val result = FcmPushController.fetchAndStoreToken(context)) {
                    is FcmTokenResult.Success -> {
                        statusMessage = context.getString(R.string.w8s_push_fcm_updated)
                    }
                    is FcmTokenResult.Failure -> {
                        statusMessage = result.reason
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } finally {
                isFcmFetching = false
            }
        }
    }

    fun switchChannelMode(targetMode: PushChannelMode) {
        scope.launch {
            try {
                val initialized = PushConfigStore.ensureInitialized(context)
                statusMessage = null
                if (initialized.mode == PushChannelMode.UNIFIED_PUSH &&
                    targetMode != PushChannelMode.UNIFIED_PUSH &&
                    initialized.unifiedPushDistributor.isNotBlank()
                ) {
                    UnifiedPushProtocol.unregister(
                        context = context,
                        distributorPackage = initialized.unifiedPushDistributor,
                        instanceToken = initialized.unifiedPushInstanceToken,
                    )
                    PushConfigStore.setUnifiedPushEndpoint(context, "")
                }
                if (targetMode != PushChannelMode.FCM_RELAY) {
                    FcmPushController.setAutoInitEnabled(context, false)
                }

                PushConfigStore.setMode(context, targetMode)

                when (targetMode) {
                    PushChannelMode.DISABLED -> {
                        statusMessage = context.getString(R.string.w8s_push_disabled_msg)
                    }
                    PushChannelMode.UNIFIED_PUSH -> {
                        refreshEnvironment()
                        val selectedPkg = initialized.unifiedPushDistributor
                            .takeIf { pkg -> distributors.any { it.packageName == pkg } }
                            ?: distributors.firstOrNull()?.packageName
                        if (selectedPkg != null) {
                            registerUnifiedPush(selectedPkg)
                        } else {
                            statusMessage = context.getString(R.string.w8s_push_no_distributor)
                        }
                    }
                    PushChannelMode.FCM_RELAY -> {
                        refreshEnvironment()
                        refreshFcmToken()
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            }
        }
    }

    LaunchedEffect(context) {
        PushConfigStore.ensureInitialized(context)
        refreshEnvironment()
    }

    LaunchedEffect(config.unifiedPushEndpoint) {
        if (config.mode == PushChannelMode.UNIFIED_PUSH && config.unifiedPushEndpoint.isNotBlank()) {
            statusMessage = null
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshEnvironment()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    SettingsPageScaffold(
        title = destinationCopy.title,
        onBack = onBack,
        backContentDescription = stringResource(R.string.w8s_action_back),
        bottomContentPadding = bottomContentPadding,
        scrollHost = SettingsPageScrollHost.External,
        externalContentHandlesTopPadding = true,
    ) {
        val scrollState = rememberScrollState()
        StatusBarScrollableContent(scrollState)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(bottom = 24.dp),
        ) {
            Spacer(modifier = Modifier.height(LocalSettingsTopContentPadding.current))
            AppText(
                text = stringResource(R.string.w8s_push_intro),
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            statusMessage?.let { message ->
                AppText(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.warning(),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            AppPreferenceSectionTitle(stringResource(R.string.w8s_push_sec_channel))
            SettingsCardGroup {
                SettingsItemAnchor("custom_push.mode") {
                    AppSingleChoicePreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.NOTIFICATION_DELIVERY_MODE),
                        title = stringResource(R.string.w8s_push_channel_title),
                        subtitle = when (config.mode) {
                            PushChannelMode.DISABLED -> stringResource(R.string.w8s_push_channel_disabled_sub)
                            PushChannelMode.UNIFIED_PUSH -> stringResource(R.string.w8s_push_channel_up_sub)
                            PushChannelMode.FCM_RELAY -> stringResource(R.string.w8s_push_channel_fcm_sub)
                        },
                        selectedValue = config.mode,
                        options = listOf(
                            AppChoiceOption(
                                value = PushChannelMode.DISABLED,
                                label = stringResource(R.string.w8s_action_close),
                                description = stringResource(R.string.w8s_push_opt_off_desc),
                            ),
                            AppChoiceOption(
                                value = PushChannelMode.UNIFIED_PUSH,
                                label = stringResource(R.string.w8s_push_opt_up_label),
                                description = stringResource(R.string.w8s_push_opt_up_desc),
                            ),
                            AppChoiceOption(
                                value = PushChannelMode.FCM_RELAY,
                                label = stringResource(R.string.w8s_push_opt_fcm_label),
                                description = stringResource(R.string.w8s_push_opt_fcm_desc),
                            ),
                        ),
                        onValueChange = ::switchChannelMode,
                        iconTint = AppContentColors.secondaryText(),
                    )
                }

                if (config.mode == PushChannelMode.UNIFIED_PUSH) {
                    AppPreferenceDivider()
                    if (distributors.isNotEmpty()) {
                        val activeDistributor = config.unifiedPushDistributor
                            .takeIf { pkg -> distributors.any { it.packageName == pkg } }
                            ?: distributors.first().packageName
                        AppSingleChoicePreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.PLUGINS),
                            title = stringResource(R.string.w8s_push_up_dist_title),
                            subtitle = stringResource(R.string.w8s_push_up_dist_sub),
                            selectedValue = activeDistributor,
                            options = distributors.map { info ->
                                AppChoiceOption(
                                    value = info.packageName,
                                    label = info.label,
                                    description = info.packageName,
                                )
                            },
                            onValueChange = ::registerUnifiedPush,
                            iconTint = AppContentColors.secondaryText(),
                        )
                    } else {
                        AppPreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.PLUGINS),
                            title = stringResource(R.string.w8s_push_up_dist_title),
                            subtitle = stringResource(R.string.w8s_push_up_dist_missing_sub),
                            value = stringResource(R.string.w8s_push_not_installed),
                            onClick = {
                                refreshEnvironment()
                                statusMessage = if (distributors.isEmpty()) {
                                    context.getString(R.string.w8s_push_rescan_none)
                                } else {
                                    context.getString(R.string.w8s_push_detected_count, distributors.size)
                                }
                            },
                            iconTint = AppContentColors.secondaryText(),
                        )
                    }

                    AppPreferenceDivider()
                    val hasEndpoint = config.unifiedPushEndpoint.isNotBlank()
                    AppPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.OPEN_LINKS),
                        title = stringResource(R.string.w8s_push_endpoint_title),
                        subtitle = if (hasEndpoint) {
                            config.unifiedPushEndpoint
                        } else {
                            stringResource(R.string.w8s_push_endpoint_waiting)
                        },
                        value = stringResource(if (hasEndpoint) R.string.w8s_action_copy else R.string.w8s_action_retry),
                        onClick = {
                            if (hasEndpoint) {
                                copyToClipboard("UnifiedPush Endpoint", config.unifiedPushEndpoint)
                            } else {
                                val targetPkg = config.unifiedPushDistributor
                                    .ifBlank { distributors.firstOrNull()?.packageName.orEmpty() }
                                if (targetPkg.isNotBlank()) {
                                    registerUnifiedPush(targetPkg)
                                } else {
                                    statusMessage = context.getString(R.string.w8s_push_up_select_first)
                                }
                            }
                        },
                        showChevron = !hasEndpoint,
                        iconTint = AppContentColors.secondaryText(),
                    )
                }

                if (config.mode == PushChannelMode.FCM_RELAY) {
                    AppPreferenceDivider()
                    val fcmStatusSubtitle = when {
                        isFcmFetching -> stringResource(R.string.w8s_push_fcm_fetching)
                        config.fcmToken.isNotBlank() -> maskTokenPreview(config.fcmToken)
                        fcmAvailability == FcmAvailability.MissingPlayServices ->
                            stringResource(R.string.w8s_push_fcm_no_gms)
                        fcmAvailability == FcmAvailability.MissingFirebaseConfig ->
                            stringResource(R.string.w8s_push_fcm_no_config)
                        else -> stringResource(R.string.w8s_push_fcm_empty)
                    }
                    AppPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.OPEN_LINKS),
                        title = stringResource(R.string.w8s_push_fcm_token_title),
                        subtitle = fcmStatusSubtitle,
                        value = stringResource(if (config.fcmToken.isNotBlank()) R.string.w8s_action_copy else R.string.w8s_push_fetch),
                        onClick = {
                            if (config.fcmToken.isNotBlank()) {
                                copyToClipboard("FCM Token", config.fcmToken)
                            } else {
                                refreshFcmToken()
                            }
                        },
                        showChevron = config.fcmToken.isBlank(),
                        iconTint = AppContentColors.secondaryText(),
                    )

                    AppPreferenceDivider()
                    AppPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.WEBDAV_BACKUP),
                        title = stringResource(R.string.w8s_push_relay_title),
                        subtitle = config.fcmRelayUrl.ifBlank {
                            stringResource(R.string.w8s_push_relay_desc)
                        },
                        value = stringResource(if (config.fcmRelayUrl.isNotBlank()) R.string.w8s_push_configured else R.string.w8s_push_unconfigured),
                        onClick = {
                            draftRelayUrl = config.fcmRelayUrl
                            showRelayDialog = true
                        },
                        iconTint = AppContentColors.secondaryText(),
                    )
                }
            }

            AppPreferenceSectionTitle(stringResource(R.string.w8s_push_sec_crypto))
            SettingsCardGroup {
                AppPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.PRIVACY_PERMISSION),
                    title = stringResource(R.string.w8s_push_aes_title),
                    subtitle = if (config.secretKeyBase64.isNotBlank()) {
                        stringResource(R.string.w8s_push_aes_keystore_format, maskTokenPreview(config.secretKeyBase64))
                    } else {
                        stringResource(R.string.w8s_push_aes_init)
                    },
                    value = stringResource(R.string.w8s_action_copy),
                    onClick = {
                        if (config.secretKeyBase64.isNotBlank()) {
                            copyToClipboard(context.getString(R.string.w8s_push_copy_secret_label), config.secretKeyBase64)
                        }
                    },
                    showChevron = false,
                    iconTint = AppContentColors.secondaryText(),
                )
                AppPreferenceDivider()
                AppPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.REFRESH_COUNT),
                    title = stringResource(R.string.w8s_push_rotate_title),
                    subtitle = stringResource(R.string.w8s_push_rotate_sub),
                    onClick = { showRotateKeyConfirm = true },
                    iconTint = AppContentColors.secondaryText(),
                )
                AppPreferenceDivider()
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.DISCLAIMER),
                    title = stringResource(R.string.w8s_push_plaintext_title),
                    subtitle = stringResource(R.string.w8s_push_plaintext_sub),
                    checked = config.allowPlaintext,
                    onCheckedChange = { allow ->
                        scope.launch {
                            PushConfigStore.setAllowPlaintext(context, allow)
                        }
                    },
                    iconTint = AppContentColors.secondaryText(),
                )
                AppPreferenceDivider()
                AppPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.COPY_TEXT),
                    title = stringResource(R.string.w8s_push_copy_json_title),
                    subtitle = stringResource(R.string.w8s_push_copy_json_sub),
                    value = stringResource(R.string.w8s_action_copy),
                    onClick = {
                        val json = PushConfigStore.exportServerConfigJson(config)
                        copyToClipboard(context.getString(R.string.w8s_push_copy_json_label), json)
                    },
                    showChevron = false,
                    iconTint = AppContentColors.secondaryText(),
                )
                AppPreferenceDivider()
                AppPreference(
                    icon = Icons.Outlined.QrCode2,
                    title = stringResource(R.string.w8s_push_export_qr_title),
                    subtitle = stringResource(R.string.w8s_push_export_qr_sub),
                    onClick = { showQrExportSheet = true },
                    iconTint = AppContentColors.secondaryText(),
                )
                AppPreferenceDivider()
                AppPreference(
                    icon = Icons.Rounded.QrCodeScanner,
                    title = stringResource(R.string.w8s_push_import_qr_title),
                    subtitle = stringResource(R.string.w8s_push_import_qr_sub),
                    onClick = { showQrImportSheet = true },
                    iconTint = AppContentColors.secondaryText(),
                )
            }

            AppPreferenceSectionTitle(stringResource(R.string.w8s_push_sec_diag))
            SettingsCardGroup {
                AppPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.MESSAGE_NOTIFICATION),
                    title = stringResource(R.string.w8s_push_local_test_title),
                    subtitle = stringResource(R.string.w8s_push_local_test_sub),
                    onClick = { requestOrRunSelfTest(encryptedLoopback = false) },
                    iconTint = AppContentColors.secondaryText(),
                )
                AppPreferenceDivider()
                AppPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.BUILD_VERIFICATION),
                    title = stringResource(R.string.w8s_push_loopback_title),
                    subtitle = stringResource(R.string.w8s_push_loopback_sub),
                    onClick = { requestOrRunSelfTest(encryptedLoopback = true) },
                    iconTint = AppContentColors.secondaryText(),
                )
                AppPreferenceDivider()
                AppPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.PERMISSION),
                    title = stringResource(R.string.w8s_push_channels_title),
                    subtitle = stringResource(R.string.w8s_push_channels_sub),
                    onClick = ::openSystemNotificationSettings,
                    iconTint = AppContentColors.secondaryText(),
                )
                AppPreferenceDivider()
                AppPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.EXPORT_LOGS),
                    title = stringResource(R.string.w8s_push_logs_title),
                    subtitle = if (config.deliveryLogs.isEmpty()) {
                        stringResource(R.string.w8s_push_logs_empty)
                    } else {
                        val latest = config.deliveryLogs.first()
                        "${if (latest.accepted) "成功" else "拦截"} · ${latest.summary}"
                    },
                    value = stringResource(R.string.w8s_push_logs_count, config.deliveryLogs.size),
                    onClick = { showLogsDialog = true },
                    iconTint = AppContentColors.secondaryText(),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showRelayDialog) {
        AppAlertDialog(
            onDismissRequest = { showRelayDialog = false },
            title = { AppText(stringResource(R.string.w8s_push_relay_dialog_title)) },
            text = {
                Column {
                    AppText(
                        text = "填入无状态 Cloudflare Worker 转发地址（例如 https://your-worker.workers.dev/push），留空表示不记录。",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    AppTextField(
                        value = draftRelayUrl,
                        onValueChange = { draftRelayUrl = it },
                        placeholder = "https://bilipai-push.example.workers.dev/push",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        val normalized = draftRelayUrl.trim()
                        if (normalized.isNotEmpty() && !normalized.startsWith("https://")) {
                            Toast.makeText(context, "中转网关必须使用 https:// 地址", Toast.LENGTH_SHORT).show()
                            return@AppDialogAction
                        }
                        showRelayDialog = false
                        scope.launch {
                            PushConfigStore.setFcmRelayUrl(context, normalized)
                        }
                    },
                ) {
                    AppText(stringResource(R.string.w8s_action_save))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { showRelayDialog = false }) {
                    AppText(stringResource(R.string.w8s_action_cancel))
                }
            },
        )
    }

    if (showRotateKeyConfirm) {
        AppAlertDialog(
            onDismissRequest = { showRotateKeyConfirm = false },
            title = { AppText(stringResource(R.string.w8s_push_rotate_confirm_title)) },
            text = {
                AppText(
                    stringResource(R.string.w8s_push_rotate_confirm_body),
                )
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        showRotateKeyConfirm = false
                        scope.launch {
                            PushConfigStore.rotateSecretKey(context)
                            statusMessage = context.getString(R.string.w8s_push_rotated_msg)
                        }
                    },
                ) {
                    AppText(stringResource(R.string.w8s_push_rotate_confirm_btn))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { showRotateKeyConfirm = false }) {
                    AppText(stringResource(R.string.w8s_action_cancel))
                }
            },
        )
    }

    if (showLogsDialog) {
        val formatter = remember { SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()) }
        AppAlertDialog(
            onDismissRequest = { showLogsDialog = false },
            title = { AppText(stringResource(R.string.w8s_push_logs_title)) },
            text = {
                if (config.deliveryLogs.isEmpty()) {
                    AppText(stringResource(R.string.w8s_push_logs_dialog_empty))
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        config.deliveryLogs.forEach { entry: PushDeliveryLogEntry ->
                            val timeText = formatter.format(Date(entry.timestampMs))
                            val statusTag = stringResource(if (entry.accepted) R.string.w8s_push_log_ok else R.string.w8s_push_log_blocked)
                            AppText(
                                text = "[$timeText] ${entry.source} · $statusTag\n${entry.summary}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (entry.accepted) {
                                    AppContentColors.primaryText()
                                } else {
                                    AppContentColors.warning()
                                },
                                modifier = Modifier.padding(vertical = 4.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                AppDialogAction(onClick = { showLogsDialog = false }) {
                    AppText(stringResource(R.string.w8s_action_close))
                }
            },
            dismissButton = if (config.deliveryLogs.isNotEmpty()) {
                {
                    AppDialogAction(
                        onClick = {
                            scope.launch { PushConfigStore.clearLogs(context) }
                            showLogsDialog = false
                        },
                    ) {
                        AppText(stringResource(R.string.w8s_push_logs_clear))
                    }
                }
            } else {
                null
            },
        )
    }

    if (showQrExportSheet) {
        val qrPayload = remember(config) { PushConfigTransfer.encodeQrPayload(config) }
        CustomPushQrExportSheet(
            qrPayload = qrPayload,
            onCopyJson = {
                copyToClipboard(context.getString(R.string.w8s_push_copy_json_label), PushConfigStore.exportServerConfigJson(config))
            },
            onDismiss = { showQrExportSheet = false },
        )
    }

    if (showQrImportSheet) {
        CustomPushQrImportSheet(
            onDismiss = { showQrImportSheet = false },
            onImported = { imported ->
                showQrImportSheet = false
                pendingImportedConfig = imported
            },
        )
    }

    pendingImportedConfig?.let { imported ->
        val bulletKey = stringResource(R.string.w8s_push_import_key_bullet)
        val bulletRelay = imported.fcmRelayUrl?.let { stringResource(R.string.w8s_push_import_relay_bullet, it) }
        val summaryItems = buildList {
            if (imported.secretKeyBase64 != null) add(bulletKey)
            if (bulletRelay != null) add(bulletRelay)
        }.joinToString("\n")
        AppAlertDialog(
            onDismissRequest = { pendingImportedConfig = null },
            title = { AppText(stringResource(R.string.w8s_push_import_title)) },
            text = {
                AppText(
                    stringResource(R.string.w8s_push_import_body, summaryItems),
                )
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        pendingImportedConfig = null
                        scope.launch {
                            try {
                                PushConfigStore.importConfig(context, imported)
                                val appliedParts = buildList {
                                    if (imported.secretKeyBase64 != null) add(context.getString(R.string.w8s_push_part_key))
                                    if (imported.fcmRelayUrl != null) add(context.getString(R.string.w8s_push_part_relay))
                                }.joinToString(context.getString(R.string.w8s_push_part_joiner))
                                val importedMsg = context.getString(R.string.w8s_push_imported_msg, appliedParts)
                                statusMessage = importedMsg
                                Toast.makeText(context, importedMsg, Toast.LENGTH_SHORT).show()
                            } catch (cancellation: CancellationException) {
                                throw cancellation
                            }
                        }
                    },
                ) {
                    AppText(stringResource(R.string.w8s_push_import_confirm_btn))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { pendingImportedConfig = null }) {
                    AppText(stringResource(R.string.w8s_action_cancel))
                }
            },
        )
    }
}

private fun maskTokenPreview(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.length <= 16) return trimmed
    return "${trimmed.take(8)}…${trimmed.takeLast(6)}"
}
