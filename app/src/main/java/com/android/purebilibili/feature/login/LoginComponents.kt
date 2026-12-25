package com.android.purebilibili.feature.login

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import coil3.request.crossfade
import com.android.purebilibili.R

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import com.android.purebilibili.core.ui.components.AppButton
import androidx.compose.material3.ButtonDefaults
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import androidx.compose.material3.ColorScheme
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.appGlassMenuSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.request.ImageRequest
import com.android.purebilibili.core.ui.LoadingAnimation
import com.android.purebilibili.core.ui.SuccessAnimation
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.ContainerLevel
import androidx.compose.ui.res.stringResource

@Immutable
internal data class LoginPalette(
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val bgOverlayLeft: Color,
    val bgOverlayRight: Color,
    val orbBlue: Color,
    val orbPurple: Color,
    val orbMint: Color,
    val panelFill: Color,
    val panelStroke: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val tertiaryText: Color,
    val segmentTrack: Color,
    val segmentSelected: Color,
    val segmentBorder: Color,
    val segmentSelectedText: Color,
    val segmentUnselectedText: Color,
    val inputFill: Color,
    val inputStroke: Color,
    val inputText: Color,
    val inputPlaceholder: Color,
    val inputIcon: Color,
    val buttonFill: Color,
    val buttonDisabled: Color,
    val buttonText: Color,
    val buttonGradientStart: Color,
    val buttonGradientEnd: Color,
    val link: Color,
    val error: Color,
    val qrShell: Color,
    val closeBg: Color,
    val closeFg: Color,
    val accentStart: Color,
    val accentEnd: Color,
    val accentGlow: Color,
    val success: Color,
    val qrContent: Color,
)

internal fun resolveLoginPalette(
    colorScheme: ColorScheme,
    darkTheme: Boolean
): LoginPalette {
    val accentScrimAlpha = if (darkTheme) 0.28f else 0.16f
    val subtleStrokeAlpha = if (darkTheme) 0.18f else 0.34f
    val disabledAlpha = 0.42f
    val overlayAlpha = if (darkTheme) 0.46f else 0.58f

    return LoginPalette(
        bgTop = if (darkTheme) colorScheme.background else colorScheme.surfaceContainer,
        bgMid = colorScheme.background,
        bgBottom = if (darkTheme) colorScheme.surface else colorScheme.primaryContainer.copy(alpha = 0.34f),
        bgOverlayLeft = colorScheme.primaryContainer.copy(alpha = overlayAlpha),
        bgOverlayRight = Color.Transparent,
        orbBlue = colorScheme.primary.copy(alpha = if (darkTheme) 0.34f else 0.28f),
        orbPurple = colorScheme.tertiary.copy(alpha = if (darkTheme) 0.28f else 0.24f),
        orbMint = colorScheme.secondary.copy(alpha = if (darkTheme) 0.24f else 0.22f),
        panelFill = colorScheme.surface,
        panelStroke = colorScheme.outlineVariant.copy(alpha = subtleStrokeAlpha),
        primaryText = colorScheme.onSurface,
        secondaryText = colorScheme.onSurfaceVariant,
        tertiaryText = colorScheme.onSurfaceVariant.copy(alpha = 0.74f),
        segmentTrack = colorScheme.surfaceVariant.copy(alpha = if (darkTheme) 0.52f else 0.64f),
        segmentSelected = colorScheme.surface.copy(alpha = if (darkTheme) 0.68f else 0.96f),
        segmentBorder = colorScheme.outlineVariant.copy(alpha = subtleStrokeAlpha),
        segmentSelectedText = colorScheme.onSurface,
        segmentUnselectedText = colorScheme.onSurfaceVariant,
        inputFill = colorScheme.surfaceVariant,
        inputStroke = colorScheme.outlineVariant.copy(alpha = subtleStrokeAlpha),
        inputText = colorScheme.onSurface,
        inputPlaceholder = colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
        inputIcon = colorScheme.onSurfaceVariant.copy(alpha = 0.86f),
        buttonFill = colorScheme.primary,
        buttonDisabled = colorScheme.primary.copy(alpha = disabledAlpha),
        buttonText = colorScheme.onPrimary,
        buttonGradientStart = colorScheme.primary,
        buttonGradientEnd = colorScheme.tertiary,
        link = colorScheme.primary,
        error = colorScheme.error,
        qrShell = colorScheme.surface.copy(alpha = if (darkTheme) 0.82f else 0.96f),
        closeBg = colorScheme.surfaceVariant.copy(alpha = if (darkTheme) 0.58f else 0.72f),
        closeFg = colorScheme.onSurface,
        accentStart = colorScheme.primary,
        accentEnd = colorScheme.tertiary,
        accentGlow = colorScheme.secondary.copy(alpha = accentScrimAlpha),
        success = colorScheme.secondary,
        qrContent = colorScheme.onPrimary,
    )
}

@Composable
private fun rememberLoginPalette(): LoginPalette {
    val dark = com.android.purebilibili.core.ui.isAppInDarkTheme()
    val cs = MaterialTheme.colorScheme

    return remember(dark, cs) {
        resolveLoginPalette(cs, dark)
    }
}

@Composable
fun LoginBackground() {
    val palette = rememberLoginPalette()
    val animationGate = com.android.purebilibili.core.ui.rememberDecorativeAnimationGate()
    // 刻意不用 `by` 解构：保持 State 形态，让读取发生在下面 offset{} 的放置阶段，
    // 并在不可见/失焦/退后台/减弱动效时停止无限动画提交帧。
    val drift = if (animationGate.active) {
        val infiniteTransition = rememberInfiniteTransition(label = "login_bg")
        infiniteTransition.animateFloat(
            initialValue = -16f,
            targetValue = 16f,
            animationSpec = infiniteRepeatable(
                animation = tween(7200, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bg_drift"
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(animationGate.modifier)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(palette.bgTop, palette.bgMid, palette.bgBottom)
                )
            )
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-120).dp)
                .size(width = 880.dp, height = 260.dp)
                .graphicsLayer(rotationZ = -7.5f)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            palette.accentStart.copy(alpha = 0.28f),
                            Color.Transparent,
                            palette.accentEnd.copy(alpha = 0.24f)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(270.dp)
                .background(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            palette.bgOverlayLeft,
                            palette.bgOverlayRight
                        )
                    )
                )
        )

        // 用单层缓存径向渐变光晕替代 4 个 72-115dp 超大离屏高斯模糊圆，
        // 视觉柔焦近似一致，省去每帧 4 块离屏目标和多 Pass 卷积，低预算下也能保留氛围光。
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    fun softOrbBrush(color: Color, radiusPx: Float): Brush = Brush.radialGradient(
                        0.0f to color.copy(alpha = color.alpha * 0.85f),
                        0.34f to color.copy(alpha = color.alpha * 0.62f),
                        0.60f to color.copy(alpha = color.alpha * 0.26f),
                        0.82f to color.copy(alpha = color.alpha * 0.08f),
                        1.0f to Color.Transparent,
                        center = Offset.Zero,
                        radius = radiusPx,
                    )
                    val blueRadius = 285.dp.toPx()
                    val purpleRadius = 315.dp.toPx()
                    val mintRadius = 238.dp.toPx()
                    val accentRadius = 187.dp.toPx()
                    val blueBrush = softOrbBrush(palette.orbBlue, blueRadius)
                    val purpleBrush = softOrbBrush(palette.orbPurple, purpleRadius)
                    val mintBrush = softOrbBrush(palette.orbMint, mintRadius)
                    val accentBrush = softOrbBrush(palette.accentGlow, accentRadius)
                    val blueBaseX = 18.dp.toPx()
                    val blueBaseY = 58.dp.toPx()
                    val purpleCenterX = size.width - 58.dp.toPx()
                    val purpleCenterY = size.height - 36.dp.toPx()
                    val mintBaseX = 34.dp.toPx()
                    val mintBaseY = size.height * 0.5f + 180.dp.toPx()
                    val accentCenterX = size.width - 22.dp.toPx()
                    val accentCenterY = 56.dp.toPx()
                    onDrawBehind {
                        val driftPx = drift.value.dp.toPx()
                        translate(left = blueBaseX + driftPx, top = blueBaseY) {
                            drawCircle(brush = blueBrush, radius = blueRadius, center = Offset.Zero)
                        }
                        translate(left = purpleCenterX, top = purpleCenterY) {
                            drawCircle(brush = purpleBrush, radius = purpleRadius, center = Offset.Zero)
                        }
                        translate(left = mintBaseX - driftPx, top = mintBaseY) {
                            drawCircle(brush = mintBrush, radius = mintRadius, center = Offset.Zero)
                        }
                        translate(left = accentCenterX, top = accentCenterY) {
                            drawCircle(brush = accentBrush, radius = accentRadius, center = Offset.Zero)
                        }
                    }
                }
        )
    }
}

@Composable
fun BrandingHeader(isSmall: Boolean = false) {
    val context = LocalContext.current
    val palette = rememberLoginPalette()
    val logoSize = if (isSmall) 58.dp else 82.dp

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        AppSurface(
            shape = AppShapes.container(ContainerLevel.Pill),
            color = palette.segmentTrack,
            border = BorderStroke(1.dp, palette.segmentBorder)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = null,
                    tint = palette.buttonGradientStart,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(AppSpacingTokens.ExtraSmall))
                AppText(
                    text = stringResource(R.string.w14_login_hd_badge),
                    color = palette.secondaryText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
        AppSurface(
            modifier = Modifier.size(logoSize),
            shape = RoundedCornerShape(if (isSmall) 18.dp else 26.dp),
            color = palette.segmentSelected,
            border = BorderStroke(1.dp, palette.segmentBorder)
        ) {
            PageAwareAsyncImage(
                model = ImageRequest.Builder(context)
                    .data(com.android.purebilibili.R.mipmap.ic_launcher_3d)
                    .crossfade(true)
                    .build(),
                contentDescription = "BiliPai",
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(modifier = Modifier.height(AppSpacingTokens.Large))
        AppText(
            text = stringResource(R.string.w14_login_title),
            color = palette.primaryText,
            style = if (isSmall) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
        AppText(
            text = stringResource(R.string.w14_login_subtitle),
            color = palette.secondaryText,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
fun LoginMethodTabs(
    selectedMethod: LoginMethod,
    onMethodChange: (LoginMethod) -> Unit
) {
    val palette = rememberLoginPalette()
    val qrTabLabel = stringResource(R.string.w14_login_tab_qr)
    val methods = remember(qrTabLabel) {
        resolveAvailableLoginMethods().map { method ->
            Triple(method, qrTabLabel, Icons.Filled.CameraAlt)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(AppShapes.container(ContainerLevel.Card))
            .background(palette.segmentTrack)
            .border(1.dp, palette.segmentBorder, AppShapes.container(ContainerLevel.Card))
            .padding(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            methods.forEach { (method, title, icon) ->
                val selected = method == selectedMethod
                val bgBrush = if (selected) {
                    Brush.horizontalGradient(
                        colors = listOf(
                            palette.accentStart.copy(alpha = if (com.android.purebilibili.core.ui.isAppInDarkTheme()) 0.24f else 0.20f),
                            palette.accentEnd.copy(alpha = if (com.android.purebilibili.core.ui.isAppInDarkTheme()) 0.26f else 0.16f)
                        )
                    )
                } else {
                    Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                }
                val fg = if (selected) palette.segmentSelectedText else palette.segmentUnselectedText

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clip(AppShapes.container(ContainerLevel.Card))
                        .background(bgBrush)
                        .border(
                            width = if (selected) 1.2.dp else 0.dp,
                            color = if (selected) palette.segmentBorder else Color.Transparent,
                            shape = AppShapes.container(ContainerLevel.Card)
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onMethodChange(method) }
                        .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIcon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(AppSpacingTokens.ExtraSmall))
                    AppText(
                        text = title,
                        color = fg,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
fun QrCodeLoginContent(
    state: LoginState,
    onRefresh: () -> Unit
) {
    val palette = rememberLoginPalette()

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(AppSpacingTokens.Large))

        AppText(
            text = stringResource(R.string.w14_login_open_bili_scan),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = palette.primaryText
        )
        Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
        AppText(
            text = resolveQrLoginReason(),
            color = palette.secondaryText,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
        Row(horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small)) {
            LoginPill(stringResource(R.string.w14_login_pill_recommended), palette)
            LoginPill("4K/HDR", palette)
            LoginPill(stringResource(R.string.w14_login_pill_fast), palette)
        }

        Spacer(modifier = Modifier.height(AppSpacingTokens.Large))

        Box(
            modifier = Modifier
                .size(262.dp)
                .clip(AppShapes.container(ContainerLevel.Floating))
                .background(palette.qrShell)
                .border(
                    width = 1.4.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            palette.accentStart.copy(alpha = 0.42f),
                            palette.accentEnd.copy(alpha = 0.42f)
                        )
                    ),
                    shape = AppShapes.container(ContainerLevel.Floating)
                )
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(AppShapes.container(ContainerLevel.Card))
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                when (state) {
                    is LoginState.Loading -> LoadingAnimation(size = 46.dp)
                    is LoginState.QrCode -> {
                        Image(
                            bitmap = state.bitmap.asImageBitmap(),
                            contentDescription = stringResource(R.string.w14_login_qr_cd),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    is LoginState.Scanned -> {
                        Image(
                            bitmap = state.bitmap.asImageBitmap(),
                            contentDescription = stringResource(R.string.w14_login_qr_cd),
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(0.18f)
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AppIcon(
                                imageVector = Icons.Filled.Phone,
                                contentDescription = null,
                                tint = palette.success,
                                modifier = Modifier.size(38.dp)
                            )
                            Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
                            AppText(
                                text = stringResource(R.string.w14_login_qr_scanned),
                                color = palette.qrContent,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    is LoginState.Error -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AppIcon(
                                imageVector = Icons.Filled.Error,
                                contentDescription = null,
                                tint = palette.error,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
                            AppText(
                                text = stringResource(R.string.w14_login_qr_failed),
                                color = palette.qrContent,
                                style = MaterialTheme.typography.bodySmall
                            )
                            AppTextButton(onClick = onRefresh) {
                                AppText(text = stringResource(R.string.w14_retry), color = palette.link)
                            }
                        }
                    }
                    is LoginState.Success -> SuccessAnimation(size = 62.dp)
                    else -> LoadingAnimation(size = 46.dp)
                }
            }
        }

        Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
        AppSurface(
            shape = AppShapes.container(ContainerLevel.Pill),
            color = palette.segmentTrack,
            border = BorderStroke(1.dp, palette.segmentBorder),
            modifier = Modifier.clickable(onClick = onRefresh)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = AppSpacingTokens.Large, vertical = AppSpacingTokens.Small),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppText(text = "↻", color = palette.link, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(AppSpacingTokens.ExtraSmall))
                AppText(text = stringResource(R.string.w14_login_qr_refresh), color = palette.link, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun PhoneLoginContent(
    state: LoginState,
    viewModel: LoginViewModel
) {
    val palette = rememberLoginPalette()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var phoneNumber by rememberSaveable { mutableStateOf("") }
    var smsCode by rememberSaveable { mutableStateOf("") }
    var selectedRegionCid by rememberSaveable { mutableIntStateOf(DEFAULT_PHONE_REGION_CID) }
    var launchedChallenge by rememberSaveable { mutableStateOf<String?>(null) }
    var regionMenuExpanded by remember { mutableStateOf(false) }
    val regionMenuSource = com.android.purebilibili.core.ui.components.rememberAppGlassMenuSource()
    val phoneRegions = remember { resolveSupportedPhoneRegions() }
    val selectedRegion = remember(selectedRegionCid, phoneRegions) {
        phoneRegions.firstOrNull { it.cid == selectedRegionCid } ?: phoneRegions.first()
    }
    val phoneEligible = isPhoneEligibleForCaptcha(phoneNumber, selectedRegion)

    val context = LocalContext.current
    val captchaData = (state as? LoginState.CaptchaReady)?.captchaData?.geetest
    val showCodeInput = state is LoginState.SmsSent || smsCode.isNotEmpty()

    val captchaLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val previous = launchedChallenge
        launchedChallenge = null
        if (previous == null || previous != captchaData?.challenge) return@rememberLauncherForActivityResult
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            viewModel.saveCaptchaResult(
                data.getStringExtra(CaptchaWebActivity.KEY_VALIDATE).orEmpty(),
                data.getStringExtra(CaptchaWebActivity.KEY_SECCODE).orEmpty(),
                data.getStringExtra(CaptchaWebActivity.KEY_CHALLENGE).orEmpty(),
            )
            viewModel.sendSmsCode(phoneNumber, resolveSmsApiCid(selectedRegion))
        } else {
            viewModel.showLoginError(data?.getStringExtra(CaptchaWebActivity.KEY_ERROR)
                ?: context.getString(R.string.login_captcha_canceled))
        }
    }

    LaunchedEffect(selectedRegionCid) {
        if (phoneNumber.length > selectedRegion.maxDigits) {
            phoneNumber = phoneNumber.take(selectedRegion.maxDigits)
        }
    }

    LaunchedEffect(captchaData, phoneEligible) {
        val gt = captchaData?.gt
        val challenge = captchaData?.challenge
        if (launchedChallenge == null && phoneEligible && gt != null && challenge != null) {
            launchedChallenge = challenge
            captchaLauncher.launch(CaptchaWebActivity.intent(context, gt, challenge))
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(AppSpacingTokens.Large))

        AppText(
            text = stringResource(R.string.w14_login_phone_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = palette.primaryText
        )
        Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
        AppText(
            text = stringResource(R.string.w14_login_phone_hint_validity),
            color = palette.secondaryText,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(0.92f)
        )

        Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
        AppSurface(
            shape = AppShapes.container(ContainerLevel.Card),
            color = palette.segmentTrack,
            border = BorderStroke(1.dp, palette.segmentBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = AppSpacingTokens.Medium, vertical = AppSpacingTokens.Small),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = null,
                    tint = palette.buttonGradientStart,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(AppSpacingTokens.Small))
                AppText(
                    text = stringResource(R.string.w14_login_phone_qr_tip),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.tertiaryText
                )
            }
        }

        Spacer(modifier = Modifier.height(AppSpacingTokens.Large))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CountryCodeSelector(
                region = selectedRegion,
                onClick = { regionMenuExpanded = true },
                modifier = Modifier.width(152.dp).appGlassMenuSource(regionMenuSource, onOpen = { regionMenuExpanded = true })
            )
            ModernTextField(
                value = phoneNumber,
                onValueChange = { value ->
                    if (value.length <= selectedRegion.maxDigits && value.all { it.isDigit() }) {
                        phoneNumber = value
                    }
                },
                placeholder = stringResource(R.string.w14_login_phone_input_fmt, selectedRegion.dialingCode, selectedRegion.name),
                icon = Icons.Filled.Phone,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.weight(1f)
            )
        }

        AppDropdownMenu(
            expanded = regionMenuExpanded,
            glassSource = regionMenuSource,
            onDismissRequest = { regionMenuExpanded = false }
        ) {
            phoneRegions.forEach { region ->
                AppDropdownMenuItem(
                    text = { AppText("${region.dialingCode} ${region.name}") },
                    onClick = {
                        selectedRegionCid = region.cid
                        regionMenuExpanded = false
                    }
                )
            }
        }

        if (phoneNumber.isNotBlank() && !phoneEligible) {
            Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
            AppText(
                text = stringResource(R.string.w14_login_phone_len_err_fmt, selectedRegion.minDigits, selectedRegion.maxDigits),
                color = palette.tertiaryText,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth(0.96f)
            )
        }

        if (showCodeInput) {
            Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
            ModernTextField(
                value = smsCode,
                onValueChange = { value ->
                    if (value.length <= 6 && value.all { it.isDigit() }) {
                        smsCode = value
                    }
                },
                placeholder = stringResource(R.string.w14_login_sms_code_hint),
                icon = Icons.Filled.Lock,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        }

        Spacer(modifier = Modifier.height(AppSpacingTokens.Large))
        AppSurface(
            shape = AppShapes.container(ContainerLevel.Card),
            color = palette.segmentTrack,
            border = BorderStroke(1.dp, palette.segmentBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = AppSpacingTokens.Medium, vertical = AppSpacingTokens.Small),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = null,
                    tint = palette.buttonGradientStart,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(AppSpacingTokens.Small))
                AppText(
                    text = stringResource(R.string.w14_login_captcha_first_tip),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.tertiaryText
                )
            }
        }

        Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))

        if (showCodeInput) {
            ModernButton(
                text = stringResource(R.string.w14_login_now),
                onClick = { smsCode.toIntOrNull()?.let(viewModel::loginBySms) },
                enabled = smsCode.length == 6,
                isLoading = state is LoginState.Loading
            )
            Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
            AppTextButton(
                onClick = {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                    viewModel.getCaptcha()
                },
                enabled = phoneEligible && state !is LoginState.Loading
            ) {
                AppText(text = stringResource(R.string.w14_login_resend_code), color = palette.link, style = MaterialTheme.typography.labelMedium)
            }
        } else {
            ModernButton(
                text = stringResource(R.string.w14_login_get_code),
                onClick = {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                    viewModel.getCaptcha()
                },
                enabled = phoneEligible,
                isLoading = state is LoginState.Loading
            )
        }

        if (state is LoginState.Error) {
            Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
            AppText(
                text = state.msg,
                color = palette.error,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(0.9f)
            )
        }
    }
}

@Composable
private fun CountryCodeSelector(
    region: PhoneRegion,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = rememberLoginPalette()
    Row(
        modifier = modifier
            .heightIn(min = 54.dp)
            .clip(AppShapes.container(ContainerLevel.Dialog))
            .background(palette.inputFill)
            .border(1.dp, palette.inputStroke, AppShapes.container(ContainerLevel.Dialog))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        AppText(
            text = region.dialingCode,
            color = palette.inputText,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.width(AppSpacingTokens.ExtraSmall))
        AppText(
            text = region.name,
            color = palette.inputPlaceholder,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        AppText(
            text = "▾",
            color = palette.inputIcon,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun ModernTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    modifier: Modifier = Modifier
) {
    val palette = rememberLoginPalette()

    com.android.purebilibili.core.ui.ProvideAppHapticScene(com.android.purebilibili.core.ui.AppHapticScene.TEXT) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            keyboardOptions = keyboardOptions,
            visualTransformation = visualTransformation,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = palette.inputText,
                fontWeight = FontWeight.Medium
            ),
            cursorBrush = SolidColor(palette.buttonFill),
            modifier = modifier.fillMaxWidth(),
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .clip(AppShapes.container(ContainerLevel.Dialog))
                        .background(palette.inputFill)
                        .border(1.dp, palette.inputStroke, AppShapes.container(ContainerLevel.Dialog))
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppSurface(
                            shape = CircleShape,
                            color = palette.segmentTrack
                        ) {
                            AppIcon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = palette.inputIcon,
                                modifier = Modifier
                                    .size(26.dp)
                                    .padding(5.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(AppSpacingTokens.Small))
                        Box(modifier = Modifier.weight(1f)) {
                            if (value.isEmpty()) {
                                AppText(
                                    text = placeholder,
                                    color = palette.inputPlaceholder,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            innerTextField()
                        }
                    }
                }
            }
        )
    }
}

@Composable
fun ModernButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val palette = rememberLoginPalette()
    val isEnabled = enabled && !isLoading
    val shape = AppShapes.container(ContainerLevel.Dialog)

    AppButton(
        onClick = onClick,
        enabled = isEnabled,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.buttonGradientStart,
            contentColor = palette.buttonText,
            disabledContainerColor = palette.buttonDisabled,
            disabledContentColor = palette.buttonText.copy(alpha = 0.6f),
        ),
        border = BorderStroke(1.dp, palette.panelStroke),
        contentPadding = PaddingValues(horizontal = 14.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp),
    ) {
        if (isLoading) {
            AppCircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = palette.buttonText,
                strokeWidth = 2.dp
            )
        } else {
            AppText(
                text = text,
                color = palette.buttonText,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun TopBar(
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = rememberLoginPalette()

    Row(
        modifier = modifier.fillMaxWidth()
    ) {
        AppIconButton(
            onClick = onClose,
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(palette.closeBg)
                .border(1.dp, palette.segmentBorder, CircleShape)
                .wrapContentHeight(Alignment.CenterVertically)
        ) {
            AppText(
                text = "‹",
                color = palette.closeFg,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun LoginPill(text: String, palette: LoginPalette) {
    AppSurface(
        shape = AppShapes.container(ContainerLevel.Pill),
        color = palette.segmentTrack,
        border = BorderStroke(1.dp, palette.segmentBorder)
    ) {
        AppText(
            text = text,
            color = palette.tertiaryText,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}
