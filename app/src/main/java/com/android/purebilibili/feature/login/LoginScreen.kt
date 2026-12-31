package com.android.purebilibili.feature.login

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppContentColors

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppCard
import com.android.purebilibili.core.ui.components.AppCardDefaults
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.AppScaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppLinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppThemeAdaptiveTabRow
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.AppTopBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.core.store.TokenManager
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import android.graphics.Bitmap
import android.graphics.Color
import kotlinx.coroutines.launch
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.ui.AppDialogAction

enum class LoginMethod {
    /** Official Bilibili TV QR login; the phone confirms on Bilibili's servers. */
    TV_QR,
    OFFICIAL_TV_SCAN,
    PASSWORD,
    SMS,
    COOKIE_IMPORT,
    BILIPAI_TRANSFER
}

// 设备间传输：会话 + 可选的设置/插件内容，纯二维码端到端加密。
// TV_QR logs this device in; OFFICIAL_TV_SCAN authorizes another device.
private const val ENABLE_BILIPAI_TRANSFER = true

internal fun resolveAvailableLoginMethods(): List<LoginMethod> =
    LoginMethod.entries.filter {
        ENABLE_BILIPAI_TRANSFER || it != LoginMethod.BILIPAI_TRANSFER
    }

internal fun resolveQrLoginReason(): String {
    return localizedString(R.string.w14_login_tv_recommended_reason, "推荐使用 TV 扫码登录，可获得更完整的播放登录态并解锁高画质播放能力。")
}

internal sealed interface CaptchaRequest {
    data class Sms(val phone: String, val countryCid: Int) : CaptchaRequest
    data class Password(val phone: String, val password: String) : CaptchaRequest
}

@Composable
fun LoginScreen(
    viewModel: LoginViewModel = viewModel(),
    onLoginSuccess: () -> Unit,
    onClose: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val phoneRegions by viewModel.phoneRegions.collectAsStateWithLifecycle()
    var selectedMethod by rememberSaveable { mutableStateOf(LoginMethod.TV_QR) }
    var transferVisible by rememberSaveable { mutableStateOf(false) }
    val captchaRequest by viewModel.captchaRequest.collectAsStateWithLifecycle()
    var launchedChallenge by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    LaunchedEffect(state) {
        if (state is LoginState.Success) onLoginSuccess()
    }

    LaunchedEffect(selectedMethod) {
        if (selectedMethod == LoginMethod.BILIPAI_TRANSFER && !ENABLE_BILIPAI_TRANSFER) {
            selectedMethod = LoginMethod.TV_QR
            return@LaunchedEffect
        }
        if (launchedChallenge != null) return@LaunchedEffect
        viewModel.setCaptchaRequest(null)
        viewModel.stopPolling()
        if (selectedMethod == LoginMethod.TV_QR) {
            viewModel.loadTvQrCode()
        } else {
            viewModel.resetPhoneLogin()
            if (selectedMethod == LoginMethod.SMS) {
                viewModel.loadPhoneRegions()
            }
        }
    }

    val captchaLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val activeChallenge = launchedChallenge
        launchedChallenge = null
        val currentState = viewModel.state.value
        val risk = currentState as? LoginState.RiskCaptchaReady
        val login = currentState as? LoginState.CaptchaReady
        val request = viewModel.captchaRequest.value
        val expected = risk?.challenge ?: login?.captchaData?.geetest?.challenge
        if (activeChallenge == null) return@rememberLauncherForActivityResult
        if (activeChallenge != expected || (risk == null && request == null)) {
            if (currentState == LoginState.Loading && request == null) {
                viewModel.showLoginError(context.getString(R.string.login_captcha_canceled))
            }
            return@rememberLauncherForActivityResult
        }
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            val validate = data.getStringExtra(CaptchaWebActivity.KEY_VALIDATE).orEmpty()
            val seccode = data.getStringExtra(CaptchaWebActivity.KEY_SECCODE).orEmpty()
            val challenge = data.getStringExtra(CaptchaWebActivity.KEY_CHALLENGE).orEmpty()
            if (risk != null) {
                viewModel.sendRiskSmsCode(validate, seccode, challenge)
            } else {
                viewModel.saveCaptchaResult(validate, seccode, challenge)
                viewModel.setCaptchaRequest(null)
                when (request) {
                    is CaptchaRequest.Sms -> viewModel.sendSmsCode(request.phone, request.countryCid)
                    is CaptchaRequest.Password -> viewModel.loginByPassword(request.phone, request.password)
                    null -> Unit
                }
            }
        } else {
            viewModel.setCaptchaRequest(null)
            val message = data?.getStringExtra(CaptchaWebActivity.KEY_ERROR)
                ?: context.getString(if (risk != null) R.string.login_risk_captcha_canceled else R.string.login_captcha_canceled)
            viewModel.showLoginError(message)
        }
    }

    val riskCaptcha = state as? LoginState.RiskCaptchaReady
    val loginCaptcha = (state as? LoginState.CaptchaReady)?.captchaData?.geetest
    val gt = riskCaptcha?.gt ?: loginCaptcha?.gt
    val challenge = riskCaptcha?.challenge ?: loginCaptcha?.challenge
    LaunchedEffect(gt, challenge, captchaRequest) {
        if (launchedChallenge == null && (riskCaptcha != null || captchaRequest != null) &&
            gt != null && challenge != null
        ) {
            launchedChallenge = challenge
            captchaLauncher.launch(CaptchaWebActivity.intent(context, gt, challenge))
        }
    }

    DisposableEffect(viewModel) {
        onDispose { viewModel.stopPolling() }
    }

    LoginPage(
        state = state,
        selectedMethod = selectedMethod,
        phoneRegions = phoneRegions,
        onMethodSelected = { selectedMethod = it },
        onClose = onClose,
        onRefreshQr = viewModel::loadTvQrCode,
        onRequestSms = { phone, countryCid ->
            viewModel.setCaptchaRequest(CaptchaRequest.Sms(phone = phone, countryCid = countryCid))
            viewModel.beginSmsCodeRequest(phone = phone, countryCode = countryCid)
        },
        onSubmitSms = viewModel::loginBySms,
        onRequestPassword = { phone, password ->
            viewModel.setCaptchaRequest(CaptchaRequest.Password(phone, password))
            viewModel.beginPasswordLogin(phone, password)
        },
        onImportCookie = viewModel::loginByCookie,
        onOpenTransfer = { transferVisible = true },
        onContinueWithStandardSession = viewModel::continueWithStandardSession,
        onAuthorizeHighQuality = { selectedMethod = LoginMethod.TV_QR },
        qrAuthorizationContent = { OfficialQrAuthorizationContent(modifier = Modifier.fillMaxWidth().padding(20.dp)) },
        onPrepareRiskSms = viewModel::prepareRiskSmsCaptcha,
        onVerifyRiskSms = viewModel::verifyRiskSmsCode,
    )
    if (transferVisible) {
        BiliPaiTransferDialog(
            onDismiss = { transferVisible = false },
            onContinueLogin = {
                transferVisible = false
                viewModel.completeTransferredLogin()
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LoginPage(
    state: LoginState,
    selectedMethod: LoginMethod,
    phoneRegions: List<PhoneRegion> = resolveFallbackPhoneRegions(),
    onMethodSelected: (LoginMethod) -> Unit,
    onClose: () -> Unit,
    onRefreshQr: () -> Unit,
    onRequestSms: (phone: String, countryCid: Int) -> Unit,
    onSubmitSms: (Int) -> Unit,
    onRequestPassword: (String, String) -> Unit,
    onImportCookie: (String) -> Unit,
    onOpenTransfer: () -> Unit = {},
    onContinueWithStandardSession: () -> Unit,
    onAuthorizeHighQuality: () -> Unit,
    onPrepareRiskSms: () -> Unit = {},
    onVerifyRiskSms: (String) -> Unit = {},
    qrAuthorizationContent: @Composable () -> Unit = {},
    modifier: Modifier = Modifier
) {
    AppSurface(modifier = modifier.fillMaxSize(), color = AppSurfaceTokens.chromeBackground()) {
        AppScaffold(
            containerColor = AppSurfaceTokens.chromeBackground(),
            topBar = {
                AppTopBar(
                    title = stringResource(R.string.login_title),
                    actions = {
                        AppIconButton(onClick = onClose) {
                            AppIcon(
                                Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.login_close_desc),
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = AppSurfaceTokens.chromeBackground()
                    )
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = com.android.purebilibili.core.ui.AppContentWidthTokens.FormDialogMaxWidth)
                        .testTag("login_scroll_content"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        LoginHeader(authorizingOtherDevice = selectedMethod == LoginMethod.OFFICIAL_TV_SCAN)
                    }
                    item {
                        LoginMethodTabs(
                            selectedMethod = selectedMethod,
                            onMethodSelected = onMethodSelected
                        )
                    }
                    item {
                        LoginStateMessage(state)
                    }
                    if (state is LoginState.HighQualityAuthorization) {
                        item {
                            HighQualityAuthorizationCard(
                                onContinue = onContinueWithStandardSession,
                                onAuthorize = onAuthorizeHighQuality
                            )
                        }
                    }
                    item {
                        when (selectedMethod) {
                            LoginMethod.TV_QR -> TvQrLoginContent(
                                state = state,
                                onRefresh = onRefreshQr,
                                onSwitchToSms = { onMethodSelected(LoginMethod.SMS) }
                            )
                            LoginMethod.OFFICIAL_TV_SCAN -> AppCard(modifier = Modifier.fillMaxWidth()) {
                                qrAuthorizationContent()
                            }
                            LoginMethod.PASSWORD -> PasswordLoginContent(
                                state = state,
                                onSubmit = onRequestPassword,
                                onPrepareRiskSms = onPrepareRiskSms,
                                onVerifyRiskSms = onVerifyRiskSms,
                            )
                            LoginMethod.SMS -> SmsLoginContent(
                                state = state,
                                phoneRegions = phoneRegions,
                                onRequestCode = onRequestSms,
                                onSubmitCode = onSubmitSms,
                            )
                            LoginMethod.COOKIE_IMPORT -> CookieImportContent(state, onImportCookie)
                            LoginMethod.BILIPAI_TRANSFER -> BiliPaiTransferEntry(onOpenTransfer)
                        }
                    }
                    item {
                        var showAgreement by remember { mutableStateOf(false) }
                        com.android.purebilibili.core.ui.components.AppTextButton(
                            onClick = { showAgreement = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            AppText(
                                text = stringResource(R.string.login_agreement_notice),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                                textAlign = TextAlign.Center,
                            )
                        }
                        if (showAgreement) {
                            com.android.purebilibili.feature.agreement.UserAgreementReviewDialog(
                                onDismiss = { showAgreement = false }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoginHeader(authorizingOtherDevice: Boolean = false, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppText(
            text = stringResource(
                if (authorizingOtherDevice) R.string.login_header_authorize_title else R.string.login_header_title
            ),
            style = MaterialTheme.typography.headlineMedium,
        )
        AppText(
            text = stringResource(
                if (authorizingOtherDevice) {
                    R.string.login_header_authorize_subtitle
                } else {
                    R.string.login_header_subtitle
                }
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = AppContentColors.secondaryText()
        )
    }
}

@Composable
private fun LoginMethodTabs(
    selectedMethod: LoginMethod,
    onMethodSelected: (LoginMethod) -> Unit,
    modifier: Modifier = Modifier
) {
    val liquidGlassEnabled = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
    AppThemeAdaptiveTabRow(
        role = com.android.purebilibili.core.ui.components.AppTabRowRole.SECONDARY,
        options = resolveAvailableLoginMethods().map { method ->
            AppSegmentOption(method, loginMethodLabel(method))
        },
        selectedValue = selectedMethod,
        onSelectionChange = onMethodSelected,
        modifier = modifier
            .fillMaxWidth()
            .wrapContentWidth(Alignment.CenterHorizontally),
        scrollable = true,
        // Glass uses equal slots measured from the longest login label. Fill the selected
        // slot so shorter labels do not add a second inset inside the dock's own padding.
        // Keep the default label-adaptation argument for native MD3/Miuix paths.
        liquidGlassAdaptIndicatorToLabel = !liquidGlassEnabled,
    )
}

@Composable
private fun loginMethodLabel(method: LoginMethod): String = stringResource(
    when (method) {
        LoginMethod.TV_QR -> R.string.login_method_qr
        LoginMethod.OFFICIAL_TV_SCAN -> R.string.login_method_authorize
        LoginMethod.PASSWORD -> R.string.login_method_password
        LoginMethod.SMS -> R.string.login_method_sms
        LoginMethod.COOKIE_IMPORT -> R.string.login_method_cookie
        LoginMethod.BILIPAI_TRANSFER -> R.string.login_method_transfer
    }
)

@Composable
private fun LoginStateMessage(state: LoginState, modifier: Modifier = Modifier) {
    val message = (state as? LoginState.Error)?.msg ?: return
    AppCard(
        modifier = modifier.fillMaxWidth(),
        colors = AppCardDefaults.colors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        AppText(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Composable
private fun BiliPaiTransferEntry(onOpen: () -> Unit) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppText(stringResource(R.string.login_transfer_card_title), style = MaterialTheme.typography.titleMedium)
            AppText(stringResource(R.string.login_transfer_card_subtitle), color = AppContentColors.secondaryText())
            AppButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
                AppText(stringResource(R.string.login_transfer_start))
            }
        }
    }
}

@Composable
internal fun BiliPaiTransferDialog(
    onDismiss: () -> Unit,
    onContinueLogin: () -> Unit,
    defaultContentOnly: Boolean = false,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val session = remember(context) { BiliPaiTransferSession(context) }
    var receiving by rememberSaveable { mutableStateOf(true) }
    var restart by remember { mutableIntStateOf(0) }
    var requestQr by remember { mutableStateOf<String?>(null) }
    var qrChunks by remember { mutableStateOf<List<String>>(emptyList()) }
    var chunkIndex by remember { mutableIntStateOf(0) }
    var requestAccepted by remember { mutableStateOf(false) }
    var pendingPayload by remember { mutableStateOf<BiliPaiTransferPayload?>(null) }
    var importReport by remember { mutableStateOf<BiliPaiTransferImportReport?>(null) }
    var chunkProgress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var missingChunks by remember { mutableStateOf<List<Int>>(emptyList()) }
    var autoPlayChunks by remember { mutableStateOf(true) }
    var includeSessionOnSend by rememberSaveable(defaultContentOnly) { mutableStateOf(!defaultContentOnly) }
    var keepCurrentAccountOnReceive by rememberSaveable(defaultContentOnly) {
        mutableStateOf(defaultContentOnly || (TokenManager.midCache ?: 0L) > 0L)
    }
    var lastImportedSession by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf(context.getString(R.string.login_transfer_choose_direction)) }
    var busy by remember { mutableStateOf(false) }
    var approvals by remember { mutableStateOf<List<BiliPaiTransferPluginApproval>>(emptyList()) }
    var approvedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var inventory by remember {
        mutableStateOf(
            BiliPaiTransferContentInventory(
                settingCount = 0,
                jsPlugins = emptyList(),
                skins = emptyList(),
                hasJsonRules = false,
            )
        )
    }
    var selection by remember { mutableStateOf(BiliPaiTransferContentSelection()) }

    fun runAction(fallback: String, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                action()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                message = error.message ?: fallback
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(receiving, restart) {
        busy = true
        requestQr = null; qrChunks = emptyList(); chunkIndex = 0; requestAccepted = false
        pendingPayload = null; importReport = null; chunkProgress = null; missingChunks = emptyList()
        approvals = emptyList(); approvedKeys = emptySet()
        try {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { session.clear() }
            message = if (receiving) {
                requestQr = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    BiliPaiTransferCodec.encodeRequest(session.beginReceive())
                }
                context.getString(R.string.login_transfer_wait_sender_scan)
            } else {
                context.getString(R.string.login_transfer_scan_receiver)
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            message = error.message ?: context.getString(R.string.login_transfer_create_failed)
        } finally {
            busy = false
        }
    }

    LaunchedEffect(qrChunks, autoPlayChunks) {
        if (qrChunks.size <= 1 || !autoPlayChunks) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(900L)
            chunkIndex = (chunkIndex + 1) % qrChunks.size
        }
    }

    com.android.purebilibili.core.ui.AppAlertDialog(
        onDismissRequest = {
            if (!busy) {
                if (importReport != null) onContinueLogin() else onDismiss()
            }
        },
        title = { AppText(stringResource(R.string.login_transfer_dialog_title)) },
        text = {
            // Shared adaptive dialog: MD3, Miuix and glass use the same bounded, scrollable content.
            Column(
                modifier = Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val receiveLabel = stringResource(
                        if (defaultContentOnly) R.string.login_transfer_receive_backup else R.string.login_transfer_receive_account
                    )
                    val sendLabel = stringResource(
                        if (defaultContentOnly) R.string.login_transfer_send_backup else R.string.login_transfer_send_account
                    )
                    if (receiving) {
                        AppButton(onClick = {}, enabled = !busy && importReport == null) { AppText(receiveLabel) }
                        AppOutlinedButton(onClick = { busy = true; receiving = false }, enabled = !busy && importReport == null) { AppText(sendLabel) }
                    } else {
                        AppOutlinedButton(onClick = { busy = true; receiving = true }, enabled = !busy && importReport == null) { AppText(receiveLabel) }
                        AppButton(onClick = {}, enabled = !busy && importReport == null) { AppText(sendLabel) }
                    }
                }
                AppText(if (busy) stringResource(R.string.login_transfer_processing) else message, textAlign = TextAlign.Center)

                when {
                    importReport != null -> {
                        importReport!!.items.forEach { item ->
                            AppText(
                                (if (item.success) "✓ " else "✗ ") + item.name +
                                    (item.message?.let { "（$it）" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (item.success) AppContentColors.secondaryText() else AppContentColors.error(),
                            )
                        }
                    }
                    pendingPayload != null -> {
                        val payload = pendingPayload!!
                        val receiverHasAccount = (TokenManager.midCache ?: 0L) > 0L
                        val canSkipSession = !payload.contentOnly && (defaultContentOnly || receiverHasAccount)
                        val willImportSession = !payload.contentOnly && !(canSkipSession && keepCurrentAccountOnReceive)
                        AppText(transferPreviewText(payload, context), textAlign = TextAlign.Center)
                        if (canSkipSession) {
                            TransferCheckRow(
                                label = stringResource(R.string.login_transfer_keep_current_account),
                                checked = keepCurrentAccountOnReceive,
                                enabled = !busy,
                            ) { keepCurrentAccountOnReceive = it }
                        }
                        if (approvals.isNotEmpty()) {
                            AppText(
                                stringResource(R.string.login_transfer_plugin_notice),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            approvals.forEach { approval ->
                                if (approval.error != null) {
                                    AppText("${approval.name}：${approval.error}", color = AppContentColors.error())
                                } else {
                                    val permissions = com.android.purebilibili.feature.settings
                                        .resolvePluginCapabilityUiModels(approval.capabilities)
                                        .joinToString("、") { it.label }
                                        .ifBlank { stringResource(R.string.login_transfer_no_extra_perm) }
                                    TransferCheckRow(
                                        stringResource(R.string.login_transfer_allow_plugin, approval.name, permissions),
                                        approval.key in approvedKeys,
                                        enabled = !busy,
                                    ) { checked ->
                                        approvedKeys = if (checked) approvedKeys + approval.key else approvedKeys - approval.key
                                    }
                                }
                            }
                        }
                        AppButton(onClick = {
                            val granted = approvedKeys.toSet()
                            runAction(context.getString(R.string.login_transfer_import_failed)) {
                                if (session.confirmImport(payload, granted, importSession = willImportSession)) {
                                    lastImportedSession = willImportSession
                                    importReport = (session.state as? BiliPaiTransferState.Completed)?.importReport
                                        ?: BiliPaiTransferImportReport(emptyList())
                                    message = if (willImportSession) {
                                        context.getString(R.string.login_transfer_account_imported)
                                    } else {
                                        context.getString(R.string.login_transfer_backup_imported)
                                    }
                                } else {
                                    message = context.getString(R.string.login_transfer_session_import_failed)
                                }
                            }
                        }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            AppText(
                                if (willImportSession) {
                                    stringResource(R.string.login_transfer_confirm_import_mid, payload.session.mid)
                                } else {
                                    stringResource(R.string.login_transfer_confirm_import_backup)
                                }
                            )
                        }
                    }
                    qrChunks.isNotEmpty() -> {
                        val total = qrChunks.size
                        val index = chunkIndex.coerceIn(0, total - 1)
                        AppText(
                            if (total == 1) {
                                stringResource(R.string.login_transfer_encrypted_qr)
                            } else {
                                stringResource(R.string.login_transfer_chunk_index, index + 1, total)
                            },
                            style = MaterialTheme.typography.labelMedium,
                        )
                        TransferQrImage(qrChunks[index], stringResource(R.string.login_transfer_qr_desc), Modifier.size(240.dp))
                        if (total > 1) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AppOutlinedButton(
                                    onClick = {
                                        autoPlayChunks = false
                                        chunkIndex = (index - 1).coerceAtLeast(0)
                                    },
                                    enabled = index > 0,
                                ) { AppText(stringResource(R.string.login_transfer_prev_chunk)) }
                                AppOutlinedButton(
                                    onClick = { autoPlayChunks = !autoPlayChunks },
                                ) {
                                    AppText(
                                        stringResource(
                                            if (autoPlayChunks) R.string.login_transfer_pause_autoplay
                                            else R.string.login_transfer_resume_autoplay
                                        )
                                    )
                                }
                                AppOutlinedButton(
                                    onClick = {
                                        autoPlayChunks = false
                                        chunkIndex = (index + 1).coerceAtMost(total - 1)
                                    },
                                    enabled = index < total - 1,
                                ) { AppText(stringResource(R.string.login_transfer_next_chunk)) }
                            }
                            AppText(stringResource(R.string.login_transfer_autoplay_hint), style = MaterialTheme.typography.labelSmall)
                        }
                        AppTextButton(onClick = { qrChunks = emptyList(); chunkIndex = 0 }) {
                            AppText(stringResource(R.string.login_transfer_reselect_content))
                        }
                    }
                    !receiving && requestAccepted -> {
                        val hasLocalSession = (TokenManager.midCache ?: 0L) > 0L && !TokenManager.sessDataCache.isNullOrBlank()
                        TransferCheckRow(
                            label = stringResource(
                                if (hasLocalSession) {
                                    R.string.login_transfer_include_session
                                } else {
                                    R.string.login_transfer_include_session_logged_out
                                }
                            ),
                            checked = includeSessionOnSend && hasLocalSession,
                            enabled = !busy && hasLocalSession,
                        ) { includeSessionOnSend = it }
                        TransferContentSelectionUi(inventory, selection) { if (!busy) selection = it }
                        AppButton(onClick = {
                            val selected = selection
                            val sendContentOnly = !includeSessionOnSend || !hasLocalSession
                            val bundle = BiliPaiSessionBundle(
                                mid = TokenManager.midCache ?: 0L,
                                sessData = TokenManager.sessDataCache.orEmpty(),
                                csrf = TokenManager.csrfCache.orEmpty(),
                                // Long-lived app credentials remain on the sender.
                                accessToken = "", refreshToken = "",
                                accessTokenPlatform = TokenManager.accessTokenPlatformCache,
                                buvid3 = TokenManager.buvid3Cache.orEmpty(), isVip = TokenManager.isVipCache,
                            )
                            runAction(context.getString(R.string.login_transfer_generate_failed)) {
                                if (!sendContentOnly) {
                                    require(bundle.mid > 0 && bundle.sessData.isNotBlank()) {
                                        context.getString(R.string.login_transfer_no_local_session)
                                    }
                                }
                                val chunks = session.createEnvelope(bundle, selected, contentOnly = sendContentOnly)
                                qrChunks = chunks; chunkIndex = 0
                                message = if (chunks.size == 1) {
                                    context.getString(R.string.login_transfer_scan_encrypted_qr)
                                } else {
                                    context.getString(R.string.login_transfer_multi_chunk_status, chunks.size)
                                }
                            }
                        }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            AppText(stringResource(R.string.login_transfer_generate_qr))
                        }
                    }
                    receiving -> {
                        chunkProgress?.let { (received, total) ->
                            val missingText = missingChunks.take(5).joinToString("、") { (it + 1).toString() }
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                AppLinearProgressIndicator(
                                    progress = { received.toFloat() / total.coerceAtLeast(1).toFloat() },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                AppText(
                                    text = if (missingText.isNotEmpty()) {
                                        stringResource(R.string.login_transfer_received_missing, received, total, missingText)
                                    } else {
                                        stringResource(R.string.login_transfer_received_continue, received, total)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                        requestQr?.let {
                            TransferQrImage(it, stringResource(R.string.login_transfer_request_qr_desc), Modifier.size(220.dp))
                        }
                        TransferScannerOrNothing(onError = { message = it }) { raw ->
                            runAction(context.getString(R.string.login_transfer_invalid_qr)) {
                                val payload = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                    session.acceptEnvelope(raw)
                                }
                                if (payload == null) {
                                    chunkProgress = session.chunkBuffer.receivedCount() to session.chunkBuffer.total
                                    missingChunks = session.chunkBuffer.missingIndices()
                                    message = context.getString(R.string.login_transfer_receiving_chunks)
                                } else {
                                    approvals = BiliPaiTransferContent.pluginApprovals(context, payload)
                                    approvedKeys = emptySet()
                                    pendingPayload = payload; chunkProgress = null; missingChunks = emptyList()
                                    message = context.getString(R.string.login_transfer_decrypted_confirm)
                                }
                            }
                        }
                    }
                    else -> {
                        TransferScannerOrNothing(onError = { message = it }) { raw ->
                            runAction(context.getString(R.string.login_transfer_invalid_qr)) {
                                inventory = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    session.acceptRequest(raw)
                                    BiliPaiTransferContent.inventory(context)
                                }
                                selection = BiliPaiTransferContentSelection(
                                    settings = true,
                                    jsonRules = inventory.hasJsonRules,
                                    keepsakes = inventory.keepsakeCount > 0,
                                    jsPluginIds = inventory.jsPlugins.mapTo(mutableSetOf()) { it.id },
                                    bpxExtensionIds = inventory.bpxExtensions.mapTo(mutableSetOf()) { it.id },
                                    skinIds = inventory.skins.mapTo(mutableSetOf()) { it.id },
                                )
                                requestAccepted = true
                                message = context.getString(R.string.login_transfer_select_content_hint)
                            }
                        }
                    }
                }
                if (importReport == null) {
                    AppTextButton(onClick = { busy = true; restart++ }, enabled = !busy) {
                        AppText(stringResource(R.string.login_transfer_restart))
                    }
                }
            }
        },
        confirmButton = {
            if (importReport != null) {
                AppDialogAction(onClick = if (lastImportedSession) onContinueLogin else onDismiss) {
                    AppText(
                        stringResource(
                            if (lastImportedSession) R.string.login_transfer_continue_login else R.string.common_done
                        )
                    )
                }
            } else {
                AppDialogAction(onClick = onDismiss, enabled = !busy) { AppText(stringResource(R.string.common_cancel)) }
            }
        },
    )
}

@Composable
private fun TransferQrImage(value: String, description: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var bitmap by remember(value) { mutableStateOf<Bitmap?>(null) }
    var error by remember(value) { mutableStateOf<String?>(null) }
    LaunchedEffect(value) {
        transferCatching {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { transferQrBitmap(value) }
        }.onSuccess { bitmap = it }.onFailure {
            error = it.message ?: context.getString(R.string.login_transfer_qr_gen_failed_short)
        }
    }
    when {
        bitmap != null -> Box(
            modifier = modifier
                .clip(RoundedCornerShape(12.dp))
                .background(androidx.compose.ui.graphics.Color.White)
                .padding(10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = description,
                modifier = Modifier.fillMaxSize(),
            )
        }
        error != null -> AppText(
            stringResource(R.string.login_transfer_qr_gen_failed, error.orEmpty()),
            modifier = modifier,
            color = AppContentColors.error(),
        )
        else -> AppText(stringResource(R.string.login_transfer_generating_qr), modifier = modifier)
    }
}

@Composable
private fun TransferScannerOrNothing(onError: (String) -> Unit, onCode: (String) -> Unit) {
    BiliPaiTransferScanner(onCode = onCode, onError = onError, modifier = Modifier.size(180.dp), acceptAnyQr = true)
}

private fun transferPreviewText(payload: BiliPaiTransferPayload, context: android.content.Context): String = buildString {
    if (payload.contentOnly) {
        append(context.getString(R.string.login_transfer_preview_backup))
    } else {
        append(context.getString(R.string.login_transfer_preview_mid, payload.session.mid))
    }
    val extras = mutableListOf<String>()
    payload.settingsJson?.let { extras.add(context.getString(R.string.settings_title)) }
    payload.jsonRules?.let { extras.add(context.getString(R.string.login_transfer_item_json_rules)) }
    if (payload.keepsakes.isNotEmpty()) extras.add(context.getString(R.string.login_transfer_item_keepsakes_x, payload.keepsakes.size))
    if (payload.jsPlugins.isNotEmpty()) extras.add(context.getString(R.string.login_transfer_item_js_plugins_x, payload.jsPlugins.size))
    if (payload.bpxExtensions.isNotEmpty()) extras.add("BPX 扩展（${payload.bpxExtensions.size} 个）")
    if (payload.skins.isNotEmpty()) extras.add(context.getString(R.string.login_transfer_item_skins_x, payload.skins.size))
    if (extras.isNotEmpty()) append(context.getString(R.string.login_transfer_preview_extras_prefix, extras.joinToString("、")))
}

@Composable
private fun TransferContentSelectionUi(
    inventory: BiliPaiTransferContentInventory,
    selection: BiliPaiTransferContentSelection,
    onChange: (BiliPaiTransferContentSelection) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TransferCheckRow(stringResource(R.string.login_transfer_shared_settings_count, inventory.settingCount), selection.settings) { checked ->
            onChange(selection.copy(settings = checked))
        }
        if (inventory.hasJsonRules) {
            TransferCheckRow(stringResource(R.string.login_transfer_item_json_rules), selection.jsonRules) { checked ->
                onChange(selection.copy(jsonRules = checked))
            }
        }
        if (inventory.keepsakeCount > 0) {
            TransferCheckRow(stringResource(R.string.login_transfer_keepsakes_count, inventory.keepsakeCount), selection.keepsakes) { checked ->
                onChange(selection.copy(keepsakes = checked))
            }
        }
        TransferGroup(stringResource(R.string.login_transfer_group_js_plugins), inventory.jsPlugins, selection.jsPluginIds) { ids ->
            onChange(selection.copy(jsPluginIds = ids))
        }
        TransferGroup("BPX 扩展（不含敏感密钥）", inventory.bpxExtensions, selection.bpxExtensionIds) { ids ->
            onChange(selection.copy(bpxExtensionIds = ids))
        }
        TransferGroup(stringResource(R.string.login_transfer_group_skins), inventory.skins, selection.skinIds) { ids ->
            onChange(selection.copy(skinIds = ids))
        }
    }
}

@Composable
private fun TransferCheckRow(label: String, checked: Boolean, enabled: Boolean = true, onChecked: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        com.android.purebilibili.core.ui.components.AppCheckbox(checked = checked, enabled = enabled, onCheckedChange = onChecked)
        AppText(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun TransferGroup(
    label: String,
    items: List<BiliPaiTransferContentItem>,
    selected: Set<String>,
    onSelected: (Set<String>) -> Unit,
) {
    if (items.isEmpty()) return
    AppText("$label（${selected.size}/${items.size}）", style = MaterialTheme.typography.labelMedium,
        color = AppContentColors.secondaryText())
    items.forEach { item ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            com.android.purebilibili.core.ui.components.AppCheckbox(
                checked = item.id in selected,
                onCheckedChange = { checked ->
                    onSelected(if (checked) selected + item.id else selected - item.id)
                },
            )
            val sizeHint = if (item.bytes > 0L) {
                " (${com.android.purebilibili.feature.settings.backup.formatBackupSize(item.bytes)})"
            } else {
                ""
            }
            AppText("${item.name}$sizeHint", style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun transferQrBitmap(content: String): Bitmap {
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 512, 512)
    val bitmap = Bitmap.createBitmap(512, 512, Bitmap.Config.RGB_565)
    for (x in 0 until 512) for (y in 0 until 512) bitmap.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
    return bitmap
}

@Composable
private fun HighQualityAuthorizationCard(
    onContinue: () -> Unit,
    onAuthorize: () -> Unit,
    modifier: Modifier = Modifier
) {
    AppCard(
        modifier = modifier.fillMaxWidth(),
        colors = AppCardDefaults.colors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppText(
                text = stringResource(R.string.login_hq_auth_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            AppText(
                text = stringResource(R.string.login_hq_auth_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            AppButton(onClick = onAuthorize, modifier = Modifier.fillMaxWidth()) {
                AppText(stringResource(R.string.login_hq_auth_scan))
            }
            AppOutlinedButton(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
                AppText(stringResource(R.string.login_hq_auth_later))
            }
        }
    }
}

@Composable
private fun TvQrLoginContent(
    state: LoginState,
    onRefresh: () -> Unit,
    onSwitchToSms: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var isSavingQr by remember { mutableStateOf(false) }
    var saveFeedback by remember { mutableStateOf<String?>(null) }
    var qrSavedToGallery by remember { mutableStateOf(false) }

    val qrBitmap = when (state) {
        is LoginState.QrCode -> state.bitmap
        is LoginState.Scanned -> state.bitmap
        else -> null
    }
    LaunchedEffect(qrBitmap) {
        qrSavedToGallery = false
        saveFeedback = null
    }

    AppCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AppText(text = stringResource(R.string.login_method_qr), style = MaterialTheme.typography.titleLarge)
            AppText(
                text = stringResource(R.string.login_qr_reason),
                style = MaterialTheme.typography.bodyMedium,
                color = AppContentColors.secondaryText(),
                textAlign = TextAlign.Center
            )
            when (state) {
                is LoginState.QrCode, is LoginState.Scanned -> {
                    val bitmap = qrBitmap!!
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.login_qr_desc),
                        modifier = Modifier.size(232.dp).testTag("login_qr_code")
                    )
                    if (state is LoginState.Scanned) {
                        AppText(
                            text = stringResource(R.string.login_qr_scanned),
                            color = AppContentColors.accent(),
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        AppText(
                            text = stringResource(R.string.login_qr_single_phone_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                            textAlign = TextAlign.Center
                        )
                    }
                }
                LoginState.Loading -> AdaptiveLoadingIndicator(size = 48.dp)
                else -> AppIcon(
                    imageVector = Icons.Outlined.QrCode2,
                    contentDescription = null,
                    modifier = Modifier.size(232.dp),
                    tint = AppContentColors.secondaryText()
                )
            }
            if (saveFeedback != null) {
                AppText(
                    text = saveFeedback!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (qrSavedToGallery) AppContentColors.accent() else AppContentColors.error(),
                    textAlign = TextAlign.Center
                )
            }
            if (qrBitmap != null) {
                if (qrSavedToGallery) {
                    AppButton(
                        onClick = {
                            if (!launchOfficialBilibiliApp(context)) {
                                saveFeedback = context.getString(R.string.login_qr_bili_not_installed)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AppText(stringResource(R.string.login_qr_open_bili))
                    }
                } else {
                    AppButton(
                        onClick = {
                            if (isSavingQr) return@AppButton
                            isSavingQr = true
                            scope.launch {
                                val saved = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    saveLoginQrBitmapToGallery(context, qrBitmap)
                                }
                                isSavingQr = false
                                qrSavedToGallery = saved
                                saveFeedback = if (saved) {
                                    context.getString(R.string.login_qr_saved_to_gallery)
                                } else {
                                    context.getString(R.string.login_qr_save_failed)
                                }
                            }
                        },
                        enabled = !isSavingQr,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AppText(
                            stringResource(
                                if (isSavingQr) R.string.login_qr_saving else R.string.login_qr_save_to_gallery
                            )
                        )
                    }
                }
            }
            AppOutlinedButton(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) {
                AppIcon(Icons.Outlined.Refresh, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                AppText(stringResource(R.string.login_qr_refresh))
            }
            AppTextButton(onClick = onSwitchToSms, modifier = Modifier.fillMaxWidth()) {
                AppText(
                    text = stringResource(R.string.login_qr_switch_to_sms),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText()
                )
            }
        }
    }
}

private fun saveLoginQrBitmapToGallery(context: android.content.Context, bitmap: Bitmap): Boolean {
    return runCatching {
        val resolver = context.contentResolver
        val fileName = "BiliPai_Login_QR_${System.currentTimeMillis()}.png"
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/BiliPai")
                put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return false
        val wrote = resolver.openOutputStream(uri)?.use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        } == true
        if (!wrote) {
            resolver.delete(uri, null, null)
            return false
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            values.clear()
            values.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        true
    }.getOrDefault(false)
}

private fun launchOfficialBilibiliApp(context: android.content.Context): Boolean {
    val packages = listOf("tv.danmaku.bili", "com.bilibili.app.in")
    for (pkg in packages) {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: continue
        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return true
    }
    return false
}

@Composable
private fun PasswordLoginContent(
    state: LoginState,
    onSubmit: (String, String) -> Unit,
    onPrepareRiskSms: () -> Unit,
    onVerifyRiskSms: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var riskCode by rememberSaveable { mutableStateOf("") }
    val isLoading = state is LoginState.Loading ||
        state is LoginState.CaptchaReady ||
        state is LoginState.RiskCaptchaReady
    val riskRequired = state as? LoginState.RiskVerificationRequired
    val riskSmsSent = state as? LoginState.RiskSmsSent
    val riskHideTel = riskRequired?.hideTel
        ?: riskSmsSent?.hideTel
        ?: (state as? LoginState.RiskCaptchaReady)?.hideTel
    val inRiskFlow = riskHideTel != null

    LoginFormCard(
        title = stringResource(
            if (inRiskFlow) R.string.login_security_verify else R.string.login_method_password
        ),
        modifier = modifier,
    ) {
        if (inRiskFlow) {
            AppText(
                text = riskRequired?.message
                    ?: stringResource(R.string.login_risk_default_message),
                style = MaterialTheme.typography.bodyMedium,
                color = AppContentColors.secondaryText()
            )
            AppText(
                text = stringResource(R.string.login_risk_bound_phone, riskHideTel.orEmpty()),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            if (riskSmsSent != null) {
                val smsCodeLabel = stringResource(R.string.login_sms_code_label)
                AppOutlinedTextField(
                    value = riskCode,
                    onValueChange = { value ->
                        if (value.length <= 6 && value.all { it.isDigit() }) {
                            riskCode = value
                        }
                    },
                    labelText = smsCodeLabel,
                    label = { AppText(smsCodeLabel) },
                    leadingIcon = { AppIcon(Icons.Outlined.Lock, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                riskSmsSent.errorMessage?.let { err ->
                    AppText(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.error()
                    )
                }
                AppButton(
                    onClick = { onVerifyRiskSms(riskCode) },
                    enabled = riskCode.length == 6 && !isLoading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AppText(stringResource(R.string.login_verify_and_login_confirm))
                }
                AppOutlinedButton(
                    onClick = {
                        riskCode = ""
                        onPrepareRiskSms()
                    },
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AppText(stringResource(R.string.login_resend_code))
                }
            } else {
                riskRequired?.errorMessage?.let { err ->
                    AppText(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.error()
                    )
                }
                AppButton(
                    onClick = onPrepareRiskSms,
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AppText(
                        stringResource(
                            if (isLoading) R.string.login_preparing_verify else R.string.login_send_sms_code
                        )
                    )
                }
                AppText(
                    text = stringResource(R.string.login_risk_sms_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText()
                )
            }
        } else {
            val accountInputLabel = stringResource(R.string.login_account_input_label)
            val passwordLabel = stringResource(R.string.login_password_label)
            AppOutlinedTextField(
                value = username,
                onValueChange = { username = it.filterNot(Char::isWhitespace) },
                labelText = accountInputLabel,
                label = { AppText(accountInputLabel) },
                leadingIcon = { AppIcon(Icons.Outlined.Phone, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            AppOutlinedTextField(
                value = password,
                onValueChange = { password = it },
                labelText = passwordLabel,
                label = { AppText(passwordLabel) },
                leadingIcon = { AppIcon(Icons.Outlined.Lock, contentDescription = null) },
                trailingIcon = {
                    AppIconButton(onClick = { passwordVisible = !passwordVisible }) {
                        AppIcon(
                            if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = stringResource(
                                if (passwordVisible) R.string.login_hide_password else R.string.login_show_password
                            )
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            AppText(
                text = stringResource(R.string.login_password_captcha_hint),
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText()
            )
            AppButton(
                onClick = { onSubmit(username, password) },
                enabled = username.isNotBlank() && password.isNotBlank() && !isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                AppText(stringResource(R.string.login_verify_and_login))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmsLoginContent(
    state: LoginState,
    phoneRegions: List<PhoneRegion>,
    onRequestCode: (phone: String, countryCid: Int) -> Unit,
    onSubmitCode: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var phone by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var selectedCid by rememberSaveable { mutableIntStateOf(DEFAULT_PHONE_REGION_CID) }
    var showRegionPicker by remember { mutableStateOf(false) }
    val regions = phoneRegions.ifEmpty { resolveFallbackPhoneRegions() }
    val selectedRegion = remember(selectedCid, regions) {
        regions.firstOrNull { it.cid == selectedCid } ?: resolveDefaultPhoneRegion(regions)
    }
    val phoneEligible = isPhoneEligibleForCaptcha(phone, selectedRegion)
    val codeSent = state is LoginState.SmsSent
    val isLoading = state is LoginState.Loading || state is LoginState.CaptchaReady

    LaunchedEffect(selectedRegion.maxDigits) {
        if (phone.length > selectedRegion.maxDigits) {
            phone = phone.take(selectedRegion.maxDigits)
        }
    }
    LaunchedEffect(regions) {
        if (regions.none { it.cid == selectedCid }) {
            selectedCid = resolveDefaultPhoneRegion(regions).cid
        }
    }

    LoginFormCard(title = stringResource(R.string.login_sms_title), modifier = modifier) {
        val phoneLabel = stringResource(R.string.login_phone_label)
        val smsCodeLabel = stringResource(R.string.login_sms_code_label)
        // 国家/地区选择：Material3 底部表 + 搜索，数据来自 passport 官方列表。
        AppOutlinedButton(
            onClick = { showRegionPicker = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            AppIcon(Icons.Outlined.Phone, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            AppText(
                text = "${selectedRegion.dialingCode}  ${selectedRegion.name}",
                maxLines = 1,
            )
        }
        AppOutlinedTextField(
            value = phone,
            onValueChange = { value ->
                val digits = value.filter(Char::isDigit)
                if (digits.length <= selectedRegion.maxDigits) {
                    phone = digits
                }
            },
            labelText = phoneLabel,
            label = { AppText(phoneLabel) },
            prefix = { AppText("${selectedRegion.dialingCode} ") },
            leadingIcon = { AppIcon(Icons.Outlined.Phone, contentDescription = null) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            supportingText = {
                AppText(
                    text = if (phone.isNotBlank() && !phoneEligible) {
                        stringResource(
                            R.string.login_phone_length_hint,
                            selectedRegion.minDigits,
                            selectedRegion.maxDigits,
                        )
                    } else {
                        stringResource(R.string.login_phone_region_hint)
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            modifier = Modifier.fillMaxWidth()
        )
        if (codeSent || code.isNotEmpty()) {
            AppOutlinedTextField(
                value = code,
                onValueChange = { code = it.filter(Char::isDigit).take(6) },
                labelText = smsCodeLabel,
                label = { AppText(smsCodeLabel) },
                leadingIcon = { AppIcon(Icons.Outlined.Lock, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        AppText(
            text = stringResource(R.string.login_sms_captcha_hint),
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText()
        )
        if (codeSent || code.isNotEmpty()) {
            AppButton(
                onClick = { onSubmitCode(code.toIntOrNull() ?: 0) },
                enabled = code.length == 6 && !isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                AppText(stringResource(R.string.login_title))
            }
        } else {
            AppButton(
                onClick = { onRequestCode(phone, resolveSmsApiCid(selectedRegion)) },
                enabled = phoneEligible && !isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                AppText(stringResource(R.string.login_get_code))
            }
        }
    }

    if (showRegionPicker) {
        PhoneRegionPickerSheet(
            regions = regions,
            selectedCid = selectedRegion.cid,
            onSelect = { region ->
                selectedCid = region.cid
                showRegionPicker = false
            },
            onDismiss = { showRegionPicker = false },
        )
    }
}

/**
 * 成熟 Material3 底部表 + 搜索筛选国家/地区，避免自造滚轮/列表组件。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhoneRegionPickerSheet(
    regions: List<PhoneRegion>,
    selectedCid: Int,
    onSelect: (PhoneRegion) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(regions, query) {
        filterPhoneRegions(regions, query)
    }
    val common = remember(filtered) { filtered.filter { it.isCommon } }
    val others = remember(filtered) { filtered.filterNot { it.isCommon } }

    com.android.purebilibili.core.ui.AppModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val searchRegionLabel = stringResource(R.string.login_search_region_hint)
            AppText(
                text = stringResource(R.string.login_select_region_title),
                style = MaterialTheme.typography.titleMedium,
            )
            AppOutlinedTextField(
                value = query,
                onValueChange = { query = it },
                labelText = searchRegionLabel,
                label = { AppText(searchRegionLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (common.isNotEmpty()) {
                    item {
                        AppText(
                            text = stringResource(R.string.login_region_common),
                            style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                            color = AppContentColors.secondaryText(),
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                    items(common.size, key = { common[it].cid }) { index ->
                        val region = common[index]
                        PhoneRegionPickerRow(
                            region = region,
                            selected = region.cid == selectedCid,
                            onClick = { onSelect(region) },
                        )
                    }
                }
                if (others.isNotEmpty()) {
                    item {
                        AppText(
                            text = stringResource(R.string.login_region_all),
                            style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                            color = AppContentColors.secondaryText(),
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                        )
                    }
                    items(others.size, key = { "o-${others[it].cid}" }) { index ->
                        val region = others[index]
                        PhoneRegionPickerRow(
                            region = region,
                            selected = region.cid == selectedCid,
                            onClick = { onSelect(region) },
                        )
                    }
                }
                if (filtered.isEmpty()) {
                    item {
                        AppText(
                            text = stringResource(R.string.login_region_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppContentColors.secondaryText(),
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhoneRegionPickerRow(
    region: PhoneRegion,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bg = if (selected) {
        AppContentColors.accent().copy(alpha = 0.12f)
    } else {
        AppSurfaceTokens.surface()
    }
    AppSurface(
        onClick = onClick,
        color = bg,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = region.name,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                )
                AppText(
                    text = region.dialingCode,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }
            if (selected) {
                AppText(
                    text = stringResource(R.string.login_region_selected),
                    style = MaterialTheme.typography.labelMedium,
                    color = AppContentColors.accent(),
                )
            }
        }
    }
}

@Composable
private fun CookieImportContent(
    state: LoginState,
    onImport: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var cookieHeader by rememberSaveable { mutableStateOf("") }
    val isLoading = state is LoginState.Loading

    LoginFormCard(title = stringResource(R.string.login_method_cookie), modifier = modifier) {
        AppText(
            text = stringResource(R.string.login_cookie_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = AppContentColors.secondaryText()
        )
        AppOutlinedTextField(
            value = cookieHeader,
            onValueChange = { cookieHeader = it },
            labelText = "Cookie",
            label = { AppText("Cookie") },
            leadingIcon = { AppIcon(Icons.Outlined.ContentPaste, contentDescription = null) },
            minLines = 5,
            modifier = Modifier.fillMaxWidth()
        )
        AppButton(
            onClick = { onImport(cookieHeader) },
            enabled = cookieHeader.isNotBlank() && !isLoading,
            modifier = Modifier.fillMaxWidth()
        ) {
            AppText(stringResource(R.string.login_verify_and_import))
        }
    }
}

@Composable
private fun LoginFormCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    AppCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AppText(text = title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}
