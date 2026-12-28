package com.android.purebilibili.feature.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.R
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalizedThemeColorNames
import com.android.purebilibili.core.theme.ThemeColors
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppPreferenceGroup
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.ui.rememberDecorativeAnimationGate
import com.android.purebilibili.feature.home.components.BottomBarLiquidSegmentedControl
import com.android.purebilibili.feature.home.components.BottomNavItem
import com.android.purebilibili.feature.home.components.FloatingBottomBar
import com.android.purebilibili.feature.home.components.FloatingBottomBarColors
import com.android.purebilibili.feature.home.components.FloatingBottomBarItem
import com.android.purebilibili.feature.home.components.FloatingBottomBarMode
import com.android.purebilibili.feature.home.components.resolveMaterialBottomBarIcon
import com.android.purebilibili.feature.settings.AppThemeMode
import com.android.purebilibili.feature.settings.miuixAmbientGradientBackground
import kotlinx.coroutines.delay

internal val ONBOARDING_GLASS_PREVIEW_ITEMS = listOf(
    BottomNavItem.HOME,
    BottomNavItem.DYNAMIC,
    BottomNavItem.HISTORY,
    BottomNavItem.PROFILE,
)

internal val THEME_MODE_ORDER = listOf(
    AppThemeMode.FOLLOW_SYSTEM,
    AppThemeMode.LIGHT,
    AppThemeMode.DARK,
)

/**
 * 步骤 1：两台极简抽象手机样机直接点击即选。
 */
@Composable
internal fun MinimalThemePickerStage(
    selectedStyle: AppUiStyle,
    onSelectStyle: (AppUiStyle) -> Unit,
    darkTheme: Boolean,
    reduceMotion: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.Top,
        ) {
            ThemeDeviceMockupOption(
                label = "Miuix",
                style = AppUiStyle.MIUIX,
                selected = selectedStyle == AppUiStyle.MIUIX,
                darkTheme = darkTheme,
                reduceMotion = reduceMotion,
                onClick = { onSelectStyle(AppUiStyle.MIUIX) },
                modifier = Modifier.weight(1f),
            )
            ThemeDeviceMockupOption(
                label = "Material 3",
                style = AppUiStyle.MATERIAL3,
                selected = selectedStyle == AppUiStyle.MATERIAL3,
                darkTheme = darkTheme,
                reduceMotion = reduceMotion,
                onClick = { onSelectStyle(AppUiStyle.MATERIAL3) },
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        val footnoteEnterSpec: FiniteAnimationSpec<Float> = if (reduceMotion) snap() else AppMotionTokens.standardSpec()
        val footnoteExitSpec: FiniteAnimationSpec<Float> = if (reduceMotion) snap() else AppMotionTokens.expressiveSpec()
        AnimatedContent(
            targetState = selectedStyle,
            transitionSpec = {
                if (reduceMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    fadeIn(footnoteEnterSpec) togetherWith fadeOut(footnoteExitSpec)
                }
            },
            label = "themeFootnote",
        ) { style ->
            AppText(
                text = if (style == AppUiStyle.MIUIX) {
                    stringResource(R.string.w15_ob_glass_card_desc)
                } else {
                    stringResource(R.string.w15_ob_native_card_desc)
                },
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }
}

/**
 * 步骤 2：深浅模式与主题配色。
 */
@Composable
internal fun AppearanceColorStage(
    themeMode: AppThemeMode,
    dynamicColor: Boolean,
    themeColorIndex: Int,
    offerDynamicColor: Boolean,
    reduceMotion: Boolean,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onSelectThemeColorIndex: (Int) -> Unit,
) {
    val activeColorName = if (dynamicColor) {
        stringResource(R.string.w15_follow_wallpaper)
    } else {
        LocalizedThemeColorNames.getOrElse(themeColorIndex) { LocalizedThemeColorNames.first() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val themeModeIndex = THEME_MODE_ORDER.indexOf(themeMode).coerceAtLeast(0)
        BottomBarLiquidSegmentedControl(
            items = listOf(
                stringResource(R.string.w15_ob_follow_sys),
                stringResource(R.string.w15_ob_light),
                stringResource(R.string.w15_ob_dark),
            ),
            selectedIndex = themeModeIndex,
            onSelected = { idx ->
                THEME_MODE_ORDER.getOrNull(idx)?.let(onSelectThemeMode)
            },
            forceEqualWidth = true,
            nativeSegmentedControl = true,
            centerNativeContent = true,
            drawMiuixNonGlassTrack = false,
            liquidGlassAdaptIndicatorToLabel = false,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp),
        )

        Spacer(modifier = Modifier.height(20.dp))

        AppPreferenceGroup(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppText(
                        text = stringResource(R.string.w15_theme_accent_color),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = AppContentColors.primaryText(),
                    )
                    AppText(
                        text = activeColorName,
                        style = MaterialTheme.typography.labelMedium,
                        color = AppContentColors.accent(),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FIRST_LAUNCH_ACCENT_PRESET_INDICES.forEach { presetIndex ->
                        val swatchColor = ThemeColors[presetIndex]
                        val selected = !dynamicColor && themeColorIndex == presetIndex
                        AccentColorSwatch(
                            color = swatchColor,
                            label = LocalizedThemeColorNames[presetIndex],
                            selected = selected,
                            reduceMotion = reduceMotion,
                            onClick = { onSelectThemeColorIndex(presetIndex) },
                        )
                    }
                }
            }

            if (offerDynamicColor) {
                AppPreferenceDivider()
                AppSwitchPreference(
                    icon = ImageVector.vectorResource(R.drawable.ms_wallpaper_24),
                    title = stringResource(R.string.w15_follow_wallpaper_title),
                    subtitle = stringResource(R.string.w15_follow_wallpaper_sub),
                    checked = dynamicColor,
                    onCheckedChange = onToggleDynamicColor,
                )
            }
        }
    }
}

@Composable
private fun AccentColorSwatch(
    color: Color,
    label: String,
    selected: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit,
) {
    val swatchTransition = updateTransition(targetState = selected, label = "swatchSelection")
    val scaleSpec: FiniteAnimationSpec<Float> =
        if (reduceMotion) snap() else AppMotionTokens.folmeDefaultSpring()
    val colorSpec: FiniteAnimationSpec<Color> =
        if (reduceMotion) snap() else AppMotionTokens.standardSpec()
    val scaleState = swatchTransition.animateFloat(
        transitionSpec = { scaleSpec },
        label = "swatchScale",
    ) { isSelected -> if (isSelected) 1.12f else 1f }
    val ringColorState = swatchTransition.animateColor(
        transitionSpec = { colorSpec },
        label = "swatchRing",
    ) { isSelected -> if (isSelected) color else Color.Transparent }

    Box(
        modifier = Modifier
            .size(44.dp)
            .semantics {
                this.selected = selected
                contentDescription = label
            }
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .drawBehind {
                val ringColor = ringColorState.value
                if (ringColor.alpha > 0f) {
                    drawCircle(
                        color = ringColor.copy(alpha = 0.34f),
                        radius = size.minDimension / 2f,
                        style = Stroke(width = 2.5.dp.toPx()),
                    )
                }
            }
            .padding(5.dp)
            .clip(CircleShape)
            .background(color)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible = selected,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(AppMotionTokens.standardSpec()) + scaleIn(
                AppMotionTokens.standardSpec(),
                initialScale = 0.6f,
            ),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(AppMotionTokens.expressiveSpec()) + scaleOut(
                AppMotionTokens.expressiveSpec(),
                targetScale = 0.6f,
            ),
        ) {
            AppIcon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun ThemeDeviceMockupOption(
    label: String,
    style: AppUiStyle,
    selected: Boolean,
    darkTheme: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = AppContentColors.accent()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScaleState = animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = if (reduceMotion) snap() else AppMotionTokens.folmePressSpring(),
        label = "mockupPressScale",
    )
    val selectionTransition = updateTransition(targetState = selected, label = "mockupSelection")
    val spatialFloatSpec: FiniteAnimationSpec<Float> = when {
        reduceMotion -> snap()
        style == AppUiStyle.MIUIX -> AppMotionTokens.folmeDefaultSpring()
        else -> AppMotionTokens.resolveStandardSpec(style)
    }
    val spatialDpSpec: FiniteAnimationSpec<Dp> = when {
        reduceMotion -> snap()
        style == AppUiStyle.MIUIX -> AppMotionTokens.folmeDefaultSpring()
        else -> AppMotionTokens.resolveStandardSpec(style)
    }
    val colorSpec: FiniteAnimationSpec<Color> = if (reduceMotion) snap() else AppMotionTokens.resolveStandardSpec(style)

    val scaleState = selectionTransition.animateFloat(
        transitionSpec = { spatialFloatSpec },
        label = "mockupScale",
    ) { isSelected -> if (isSelected) 1.0f else 0.96f }
    val frameAlphaState = selectionTransition.animateFloat(
        transitionSpec = { spatialFloatSpec },
        label = "mockupAlpha",
    ) { isSelected -> if (isSelected) 1.0f else 0.72f }
    val borderColorState = selectionTransition.animateColor(
        transitionSpec = { colorSpec },
        label = "mockupBorder",
    ) { isSelected ->
        if (isSelected) {
            accent
        } else {
            Color.White.copy(alpha = if (darkTheme) 0.14f else 0.55f)
        }
    }
    val borderWidthState = selectionTransition.animateDp(
        transitionSpec = { spatialDpSpec },
        label = "mockupBorderWidth",
    ) { isSelected -> if (isSelected) 2.5.dp else 1.dp }

    val deviceCornerRadius = if (style == AppUiStyle.MIUIX) 28.dp else 22.dp
    val deviceShape = RoundedCornerShape(deviceCornerRadius)
    val radioIconSpec: FiniteAnimationSpec<Float> = if (reduceMotion) snap() else AppMotionTokens.resolveStandardSpec(style)

    Column(
        modifier = modifier
            .semantics { this.selected = selected }
            .graphicsLayer {
                val combinedScale = scaleState.value * pressScaleState.value
                scaleX = combinedScale
                scaleY = combinedScale
                alpha = frameAlphaState.value
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.62f)
                .clip(deviceShape)
                .drawWithContent {
                    drawContent()
                    val strokePx = borderWidthState.value.toPx()
                    val halfStroke = strokePx / 2f
                    val radiusPx = (deviceCornerRadius.toPx() - halfStroke).coerceAtLeast(0f)
                    drawRoundRect(
                        color = borderColorState.value,
                        topLeft = Offset(halfStroke, halfStroke),
                        size = Size(size.width - strokePx, size.height - strokePx),
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                        style = Stroke(width = strokePx),
                    )
                }
        ) {
            if (style == AppUiStyle.MIUIX) {
                MiuixMiniDeviceCanvas(
                    darkTheme = darkTheme,
                    motionAllowed = resolveFirstLaunchMockupAmbientMotion(
                        style = style,
                        selected = selected,
                        reduceMotion = reduceMotion,
                    ),
                )
            } else {
                Md3MiniDeviceCanvas()
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AppText(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) AppContentColors.primaryText() else AppContentColors.secondaryText(),
            )
            AnimatedContent(
                targetState = selected,
                transitionSpec = {
                    if (reduceMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        (fadeIn(radioIconSpec) + scaleIn(radioIconSpec, initialScale = 0.8f)) togetherWith
                            (fadeOut(radioIconSpec) + scaleOut(radioIconSpec, targetScale = 0.8f))
                    }
                },
                label = "mockupRadioIcon",
            ) { isSelected ->
                AppIcon(
                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (isSelected) accent else AppContentColors.primaryText().copy(alpha = 0.28f),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/** Miuix 样机内部：招牌三色柔光渐变 + 超椭圆大圆角卡片 + 紧凑悬浮胶囊底栏。 */
@Composable
private fun MiuixMiniDeviceCanvas(
    darkTheme: Boolean,
    motionAllowed: Boolean,
) {
    val bg = if (darkTheme) Color(0xFF121218) else Color(0xFFF6F6FA)
    val cardColor = if (darkTheme) Color(0xFF1F212B).copy(alpha = 0.86f) else Color.White.copy(alpha = 0.90f)
    val accent = AppContentColors.accent()
    val mutedBar = if (darkTheme) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.10f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                miuixAmbientGradientBackground(
                    background = bg,
                    dark = darkTheme,
                    motionAllowed = motionAllowed,
                )
            )
            .padding(12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .width(56.dp)
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(if (darkTheme) Color.White.copy(alpha = 0.82f) else Color(0xFF1A1B20).copy(alpha = 0.82f))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                        .clip(CircleShape)
                        .background(cardColor)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(cardColor)
                        .padding(10.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.62f)
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.72f))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.88f)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(mutedBar)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(2) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(cardColor)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .clip(CircleShape)
                    .background(cardColor)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                Box(
                    modifier = Modifier
                        .width(24.dp)
                        .height(16.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.28f))
                )
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(mutedBar)
                    )
                }
            }
        }
    }
}

/** Material 3 样机内部：HCT 莫奈色板层次 + 标准几何圆角 + 药丸选中态导航栏。 */
@Composable
private fun Md3MiniDeviceCanvas() {
    val scheme = MaterialTheme.colorScheme
    val surface = scheme.surface
    val card = scheme.surfaceContainer
    val primaryContainer = scheme.primaryContainer
    val secondaryContainer = scheme.secondaryContainer
    val tertiaryContainer = scheme.tertiaryContainer
    val mutedBar = scheme.onSurface.copy(alpha = 0.16f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(surface)
            .padding(12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHigh)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(primaryContainer)
                        .padding(10.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(scheme.onPrimaryContainer.copy(alpha = 0.72f))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.84f)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(scheme.onPrimaryContainer.copy(alpha = 0.28f))
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(tertiaryContainer)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(card)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(card)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                Box(
                    modifier = Modifier
                        .width(26.dp)
                        .height(16.dp)
                        .clip(CircleShape)
                        .background(secondaryContainer)
                )
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(mutedBar)
                    )
                }
            }
        }
    }
}

/**
 * 步骤 3（Android 13+）：高清全出血折射舞台 + 复用 BottomBarLiquidSegmentedControl 切换材质。
 */
@Composable
internal fun MinimalLiquidGlassStage(
    liquidGlassEnabled: Boolean,
    onSelectLiquidGlass: (Boolean) -> Unit,
    darkTheme: Boolean,
    reduceMotion: Boolean,
) {
    var previewTabIndex by remember { mutableIntStateOf(0) }
    var userInteracted by remember { mutableStateOf(false) }
    val previewGate = rememberDecorativeAnimationGate()
    val backdropSource = rememberChromeBackdropSource()
    val autoDemoActive = shouldRunLiquidGlassPreviewAutoDemo(
        liquidGlassEnabled = liquidGlassEnabled,
        reduceMotion = reduceMotion,
        userInteracted = userInteracted,
        gateActive = previewGate.active,
    )
    LaunchedEffect(autoDemoActive) {
        if (!autoDemoActive) return@LaunchedEffect
        delay(700L)
        for (targetIndex in intArrayOf(1, 2, 0)) {
            previewTabIndex = targetIndex
            delay(1150L)
        }
    }

    val artworkRes = if (darkTheme) {
        R.drawable.liquid_glass_preview_prismatic
    } else {
        R.drawable.liquid_glass_preview_sky
    }
    val glassContainerColor = if (darkTheme) {
        Color(0xFF1A1E28).copy(alpha = 0.48f)
    } else {
        Color.White.copy(alpha = 0.56f)
    }
    val solidContainerColor = AppSurfaceTokens.cardContainer()
    val accentColor = AppContentColors.accent()
    val glassUnselectedContent = if (darkTheme) {
        Color.White.copy(alpha = 0.80f)
    } else {
        Color(0xFF1F2430).copy(alpha = 0.76f)
    }
    val nativeUnselectedContent = AppContentColors.secondaryText()
    val glassTransition = updateTransition(targetState = liquidGlassEnabled, label = "glassPreviewMode")
    val colorSpec: FiniteAnimationSpec<Color> = if (reduceMotion) snap() else AppMotionTokens.standardSpec()
    val containerColor by glassTransition.animateColor(
        transitionSpec = { colorSpec },
        label = "glassPreviewContainer",
    ) { enabled -> if (enabled) glassContainerColor else solidContainerColor }
    val indicatorColor by glassTransition.animateColor(
        transitionSpec = { colorSpec },
        label = "glassPreviewIndicator",
    ) { enabled -> accentColor.copy(alpha = if (enabled) 0.24f else 0.16f) }
    val unselectedContentColor by glassTransition.animateColor(
        transitionSpec = { colorSpec },
        label = "glassPreviewContent",
    ) { enabled -> if (enabled) glassUnselectedContent else nativeUnselectedContent }
    val stageShape = AppShapes.container(ContainerLevel.Floating)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(248.dp)
                .then(previewGate.modifier)
                .clip(stageShape)
                .border(
                    BorderStroke(
                        0.75.dp,
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (darkTheme) 0.26f else 0.60f),
                                Color.White.copy(alpha = 0.04f),
                            )
                        ),
                    ),
                    stageShape,
                )
        ) {
            Image(
                painter = painterResource(artworkRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(backdropSource.modifier),
            )

            key(liquidGlassEnabled) {
                FloatingBottomBar(
                    selectedIndex = { previewTabIndex },
                    onSelected = {
                        userInteracted = true
                        previewTabIndex = it
                    },
                    onIndicatorDragStateChanged = { dragging ->
                        if (dragging) userInteracted = true
                    },
                    backdrop = if (liquidGlassEnabled) backdropSource.backdrop else null,
                    tabsCount = ONBOARDING_GLASS_PREVIEW_ITEMS.size,
                    mode = if (liquidGlassEnabled) {
                        FloatingBottomBarMode.LiquidGlass
                    } else {
                        FloatingBottomBarMode.None
                    },
                    contentHorizontalPadding = com.android.purebilibili.core.ui.resolveLiquidGlassIndicatorHorizontalInsetDp(
                        requestedInsetDp = 4f,
                        liquidGlassEnabled = liquidGlassEnabled,
                    ).dp,
                    colors = FloatingBottomBarColors(
                        containerColor = containerColor,
                        indicatorColor = indicatorColor,
                        contentColor = unselectedContentColor,
                        activeContentColor = accentColor,
                    ),
                    shellHeight = 54.dp,
                    indicatorHeight = 44.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 18.dp, vertical = 18.dp)
                        .fillMaxWidth()
                        .height(54.dp),
                ) {
                    ONBOARDING_GLASS_PREVIEW_ITEMS.forEachIndexed { index, item ->
                        val selected = index == previewTabIndex
                        FloatingBottomBarItem(
                            onClick = {
                                userInteracted = true
                                previewTabIndex = index
                            },
                            selected = selected,
                            itemIndex = index,
                        ) {
                            AppIcon(
                                imageVector = resolveMaterialBottomBarIcon(item = item, selected = selected),
                                contentDescription = item.label,
                                tint = if (selected) accentColor else unselectedContentColor,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        BottomBarLiquidSegmentedControl(
            items = listOf(stringResource(R.string.w15_ob_liquid_glass), stringResource(R.string.w15_ob_native_mat)),
            selectedIndex = if (liquidGlassEnabled) 0 else 1,
            onSelected = { idx -> onSelectLiquidGlass(idx == 0) },
            forceEqualWidth = true,
            nativeSegmentedControl = true,
            centerNativeContent = true,
            drawMiuixNonGlassTrack = false,
            liquidGlassAdaptIndicatorToLabel = false,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 320.dp),
        )

        Spacer(modifier = Modifier.height(14.dp))

        val footnoteEnterSpec: FiniteAnimationSpec<Float> = if (reduceMotion) snap() else AppMotionTokens.standardSpec()
        val footnoteExitSpec: FiniteAnimationSpec<Float> = if (reduceMotion) snap() else AppMotionTokens.expressiveSpec()
        AnimatedContent(
            targetState = liquidGlassEnabled,
            transitionSpec = {
                if (reduceMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    fadeIn(footnoteEnterSpec) togetherWith fadeOut(footnoteExitSpec)
                }
            },
            label = "glassFootnote",
        ) { enabled ->
            AppText(
                text = if (enabled) {
                    stringResource(R.string.w15_ob_glass_bar_tip)
                } else {
                    stringResource(R.string.w15_ob_native_bar_tip)
                },
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * 步骤 4：首页与底栏高频布局设置 + 实时微缩预览。
 */
@Composable
internal fun HomeLayoutStage(
    displayMode: Int,
    bottomBarFloating: Boolean,
    bottomBarLabelMode: Int,
    darkTheme: Boolean,
    reduceMotion: Boolean,
    onSelectDisplayMode: (Int) -> Unit,
    onToggleBottomBarFloating: (Boolean) -> Unit,
    onSelectBottomBarLabelMode: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HomeLayoutMiniPreview(
            displayMode = displayMode,
            bottomBarFloating = bottomBarFloating,
            bottomBarLabelMode = bottomBarLabelMode,
            darkTheme = darkTheme,
            reduceMotion = reduceMotion,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp),
        )

        Spacer(modifier = Modifier.height(16.dp))

        BottomBarLiquidSegmentedControl(
            items = listOf(stringResource(R.string.w15_ob_home_grid), stringResource(R.string.w15_ob_home_single)),
            selectedIndex = if (displayMode == 1) 1 else 0,
            onSelected = onSelectDisplayMode,
            forceEqualWidth = true,
            nativeSegmentedControl = true,
            centerNativeContent = true,
            drawMiuixNonGlassTrack = false,
            liquidGlassAdaptIndicatorToLabel = false,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp),
        )

        Spacer(modifier = Modifier.height(14.dp))

        AppPreferenceGroup(modifier = Modifier.fillMaxWidth()) {
            AppSwitchPreference(
                icon = ImageVector.vectorResource(R.drawable.ms_bottom_panel_open_24),
                title = stringResource(R.string.w15_ob_floating_bar),
                subtitle = stringResource(if (bottomBarFloating) R.string.w15_ob_floating_bar_on_sub else R.string.w15_ob_floating_bar_off_sub),
                checked = bottomBarFloating,
                onCheckedChange = onToggleBottomBarFloating,
            )
            AppPreferenceDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AppIcon(
                        imageVector = ImageVector.vectorResource(R.drawable.ms_label_24),
                        contentDescription = null,
                        tint = AppContentColors.secondaryText(),
                        modifier = Modifier.size(20.dp),
                    )
                    AppText(
                        text = stringResource(R.string.w15_ob_bar_label_mode),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = AppContentColors.primaryText(),
                    )
                }
                BottomBarLiquidSegmentedControl(
                    items = listOf(
                        stringResource(R.string.w15_ob_bar_both),
                        stringResource(R.string.w15_ob_bar_icon),
                        stringResource(R.string.w15_ob_bar_text),
                    ),
                    selectedIndex = bottomBarLabelMode.coerceIn(0, 2),
                    onSelected = onSelectBottomBarLabelMode,
                    forceEqualWidth = true,
                    nativeSegmentedControl = true,
                    centerNativeContent = true,
                    drawMiuixNonGlassTrack = false,
                    liquidGlassAdaptIndicatorToLabel = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun HomeLayoutMiniPreview(
    displayMode: Int,
    bottomBarFloating: Boolean,
    bottomBarLabelMode: Int,
    darkTheme: Boolean,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = AppContentColors.accent()
    val surfaceColor = AppSurfaceTokens.cardContainer().copy(alpha = if (darkTheme) 0.78f else 0.90f)
    val cardFill = AppContentColors.primaryText().copy(alpha = if (darkTheme) 0.10f else 0.06f)
    val titleBar = AppContentColors.primaryText().copy(alpha = if (darkTheme) 0.28f else 0.20f)
    val subBar = AppContentColors.primaryText().copy(alpha = if (darkTheme) 0.14f else 0.10f)
    val barTransition = updateTransition(targetState = bottomBarFloating, label = "previewBarFloating")
    val dpSpec: FiniteAnimationSpec<Dp> = if (reduceMotion) snap() else AppMotionTokens.standardSpec()
    val barHorizontalPadding by barTransition.animateDp(
        transitionSpec = { dpSpec },
        label = "previewBarHorizontalPadding",
    ) { floating -> if (floating) 16.dp else 0.dp }
    val barBottomPadding by barTransition.animateDp(
        transitionSpec = { dpSpec },
        label = "previewBarBottomPadding",
    ) { floating -> if (floating) 10.dp else 0.dp }
    val barCornerRadius by barTransition.animateDp(
        transitionSpec = { dpSpec },
        label = "previewBarCornerRadius",
    ) { floating -> if (floating) 18.dp else 0.dp }
    val enterSpec: FiniteAnimationSpec<Float> = if (reduceMotion) snap() else AppMotionTokens.standardSpec()
    val exitSpec: FiniteAnimationSpec<Float> = if (reduceMotion) snap() else AppMotionTokens.expressiveSpec()
    val previewShape = AppShapes.container(ContainerLevel.Card)

    AppSurface(
        color = surfaceColor,
        shape = previewShape,
        border = BorderStroke(0.75.dp, AppContentColors.primaryText().copy(alpha = if (darkTheme) 0.12f else 0.08f)),
        modifier = modifier.height(188.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = displayMode == 1,
                transitionSpec = {
                    if (reduceMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        fadeIn(enterSpec) togetherWith fadeOut(exitSpec)
                    }
                },
                label = "homeLayoutPreviewGrid",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 58.dp),
            ) { isSingleColumn ->
                if (isSingleColumn) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(74.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(cardFill)
                                .padding(10.dp),
                            contentAlignment = Alignment.BottomStart,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.58f)
                                        .height(7.dp)
                                        .clip(CircleShape)
                                        .background(titleBar)
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.36f)
                                        .height(5.dp)
                                        .clip(CircleShape)
                                        .background(subBar)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(cardFill)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(2) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                repeat(2) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(cardFill)
                                            .padding(7.dp),
                                        verticalArrangement = Arrangement.Bottom,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.72f)
                                                .height(6.dp)
                                                .clip(CircleShape)
                                                .background(titleBar)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val barBg = if (bottomBarFloating) {
                AppSurfaceTokens.groupedListContainer().copy(alpha = 0.94f)
            } else {
                AppSurfaceTokens.groupedListContainer()
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = barHorizontalPadding)
                    .padding(bottom = barBottomPadding)
                    .defaultMinSize(minHeight = 40.dp)
                    .clip(RoundedCornerShape(barCornerRadius))
                    .background(barBg)
                    .border(
                        width = if (bottomBarFloating) 0.5.dp else 0.dp,
                        color = if (bottomBarFloating) {
                            AppContentColors.primaryText().copy(alpha = 0.10f)
                        } else Color.Transparent,
                        shape = RoundedCornerShape(barCornerRadius),
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                ONBOARDING_GLASS_PREVIEW_ITEMS.forEachIndexed { index, item ->
                    val active = index == 0
                    val tint = if (active) accent else AppContentColors.secondaryText()
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        if (bottomBarLabelMode != 2) {
                            AppIcon(
                                imageVector = resolveMaterialBottomBarIcon(item = item, selected = active),
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(if (bottomBarLabelMode == 1) 17.dp else 14.dp),
                            )
                        }
                        if (bottomBarLabelMode != 1) {
                            AppText(
                                text = item.label,
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                color = tint,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }
}
