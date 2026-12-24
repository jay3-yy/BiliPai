package com.android.purebilibili.feature.settings

import android.os.Build
import android.view.RoundedCorner
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.android.purebilibili.core.plugin.skin.InstalledUiSkinPackage
import com.android.purebilibili.core.plugin.skin.UiSkinState
import com.android.purebilibili.core.plugin.skin.UiSkinSurface
import com.android.purebilibili.core.plugin.skin.UiSkinTonePolicy
import com.android.purebilibili.core.plugin.skin.isSupportedSurface
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.feature.home.components.BottomBarUiSkinDecoration
import com.android.purebilibili.feature.home.components.BottomNavItem
import com.android.purebilibili.feature.home.components.SharedFloatingBottomBarIconStyle
import com.android.purebilibili.feature.home.components.resolveBottomBarUiSkinDecoration
import com.android.purebilibili.feature.home.components.resolveBottomNavItemLabel
import com.android.purebilibili.feature.home.components.resolveSharedBottomBarIcon
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SkinDetailPreviewMeta(
    val title: String,
    val author: String = "BiliPai 皮肤",
    val version: String = "1.0.0",
    val sizeLabel: String = "轻量包",
    val modeLabel: String = "日夜适配",
    val description: String? = null,
    val badgeText: String? = null,
)

internal enum class PreviewCutoutStyle {
    NONE,
    PUNCH_HOLE,
    PILL,
}

internal data class PreviewDeviceSpec(
    val aspectRatio: Float,
    val cornerRadiusRatio: Float,
    val cutoutStyle: PreviewCutoutStyle,
    val cutoutCenterXFraction: Float,
    val cutoutWidthFraction: Float,
    val statusBarHeightFraction: Float,
    val gridColumns: Int,
    val visibleBottomTabs: List<BottomNavItem>,
    val bottomBarItemLabels: Map<String, String>,
    val clockLabel: String,
)

internal fun resolvePreviewDeviceSpec(
    screenWidthPx: Int,
    screenHeightPx: Int,
    topCornerRadiusPx: Int,
    cutoutLeftPx: Int,
    cutoutRightPx: Int,
    cutoutTopPx: Int,
    cutoutBottomPx: Int,
    statusBarHeightPx: Int,
    gridColumns: Int,
    visibleBottomTabs: List<BottomNavItem>,
    bottomBarItemLabels: Map<String, String> = emptyMap(),
    clockLabel: String = "12:00",
): PreviewDeviceSpec {
    val portraitW = minOf(screenWidthPx, screenHeightPx).coerceAtLeast(1).toFloat()
    val portraitH = maxOf(screenWidthPx, screenHeightPx).coerceAtLeast(1).toFloat()
    val aspect = (portraitW / portraitH).coerceIn(0.43f, 0.68f)
    val cornerRatio = if (topCornerRadiusPx > 0) {
        (topCornerRadiusPx / portraitW).coerceIn(0.03f, 0.16f)
    } else {
        0.095f
    }
    val cutoutW = (cutoutRightPx - cutoutLeftPx).coerceAtLeast(0)
    val cutoutH = (cutoutBottomPx - cutoutTopPx).coerceAtLeast(0)
    val cutoutStyle = when {
        cutoutW <= 0 || cutoutH <= 0 -> PreviewCutoutStyle.NONE
        cutoutW.toFloat() / cutoutH.toFloat() >= 1.55f -> PreviewCutoutStyle.PILL
        else -> PreviewCutoutStyle.PUNCH_HOLE
    }
    val cutoutCenterX = if (cutoutW > 0) {
        ((cutoutLeftPx + cutoutRightPx) / 2f / portraitW).coerceIn(0.15f, 0.85f)
    } else {
        0.5f
    }
    val cutoutWidthFraction = if (cutoutW > 0) {
        (cutoutW / portraitW).coerceIn(0.055f, 0.34f)
    } else {
        0f
    }
    val statusBarFraction = if (statusBarHeightPx > 0) {
        (statusBarHeightPx / portraitH).coerceIn(0.035f, 0.075f)
    } else {
        0.048f
    }
    val safeTabs = visibleBottomTabs.ifEmpty {
        listOf(BottomNavItem.HOME, BottomNavItem.DYNAMIC, BottomNavItem.PROFILE)
    }.take(5)
    return PreviewDeviceSpec(
        aspectRatio = aspect,
        cornerRadiusRatio = cornerRatio,
        cutoutStyle = cutoutStyle,
        cutoutCenterXFraction = cutoutCenterX,
        cutoutWidthFraction = cutoutWidthFraction,
        statusBarHeightFraction = statusBarFraction,
        gridColumns = gridColumns.coerceIn(1, 3),
        visibleBottomTabs = safeTabs,
        bottomBarItemLabels = bottomBarItemLabels,
        clockLabel = clockLabel,
    )
}

@Composable
private fun rememberRealPreviewDeviceSpec(): PreviewDeviceSpec {
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val homeConfig = rememberSettingsHomeConfiguration()
    val navConfig = rememberSettingsNavigationConfiguration()
    val clockLabel = remember {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }
    val visibleTabs = remember(navConfig.bottomBarOrder, navConfig.bottomBarVisibleTabs) {
        val visibleSet = navConfig.bottomBarVisibleTabs
        navConfig.bottomBarOrder
            .filter { it in visibleSet }
            .mapNotNull { id ->
                BottomNavItem.entries.firstOrNull {
                    it.name.equals(id, ignoreCase = true) || it.route.equals(id, ignoreCase = true)
                }
            }
    }
    val widthPx = with(density) { configuration.screenWidthDp.dp.roundToPx() }
    val heightPx = with(density) { configuration.screenHeightDp.dp.roundToPx() }
    val rootInsets = view.rootWindowInsets
    val topCornerPx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        rootInsets?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0
    } else {
        0
    }
    val topCutoutRect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        rootInsets?.displayCutout?.boundingRectTop
    } else {
        null
    }
    val statusBarPx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        rootInsets?.getInsetsIgnoringVisibility(android.view.WindowInsets.Type.statusBars())?.top ?: 0
    } else {
        @Suppress("DEPRECATION")
        rootInsets?.systemWindowInsetTop ?: 0
    }
    val gridCols = if (homeConfig.displayMode == 1) {
        1
    } else {
        (homeConfig.gridColumnCount.takeIf { it > 0 } ?: 2).coerceIn(1, 3)
    }

    return remember(
        widthPx,
        heightPx,
        topCornerPx,
        topCutoutRect,
        statusBarPx,
        gridCols,
        visibleTabs,
        navConfig.bottomBarItemLabels,
        clockLabel,
    ) {
        resolvePreviewDeviceSpec(
            screenWidthPx = widthPx,
            screenHeightPx = heightPx,
            topCornerRadiusPx = topCornerPx,
            cutoutLeftPx = topCutoutRect?.left ?: 0,
            cutoutRightPx = topCutoutRect?.right ?: 0,
            cutoutTopPx = topCutoutRect?.top ?: 0,
            cutoutBottomPx = topCutoutRect?.bottom ?: 0,
            statusBarHeightPx = statusBarPx,
            gridColumns = gridCols,
            visibleBottomTabs = visibleTabs,
            bottomBarItemLabels = navConfig.bottomBarItemLabels,
            clockLabel = clockLabel,
        )
    }
}

private data class SkinDetailChromeTheme(
    val isLiquidGlass: Boolean,
    val isMiuix: Boolean,
    val circleButtonShape: Shape,
    val actionButtonShape: Shape,
    val chipShape: Shape,
    val glassSurfaceColor: Color,
    val glassBorderBrush: Brush,
    val plainBorderColor: Color,
)

@Composable
private fun rememberSkinDetailChromeTheme(): SkinDetailChromeTheme {
    val uiStyle = LocalAppUiStyle.current
    val themeConfig = LocalAppThemeConfig.current
    val isLiquidGlass = themeConfig.liquidGlassEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val isMiuix = uiStyle == AppUiStyle.MIUIX
    return SkinDetailChromeTheme(
        isLiquidGlass = isLiquidGlass,
        isMiuix = isMiuix,
        circleButtonShape = CircleShape,
        actionButtonShape = if (isLiquidGlass) RoundedCornerShape(999.dp) else AppShapes.container(ContainerLevel.Chip),
        chipShape = if (isLiquidGlass) RoundedCornerShape(999.dp) else AppShapes.container(ContainerLevel.Chip),
        glassSurfaceColor = when {
            isLiquidGlass -> Color.White.copy(alpha = 0.14f)
            isMiuix -> Color.White.copy(alpha = 0.10f)
            else -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.82f)
        },
        glassBorderBrush = Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isLiquidGlass) 0.36f else 0.16f),
                Color.White.copy(alpha = if (isLiquidGlass) 0.10f else 0.06f),
            )
        ),
        plainBorderColor = when {
            isLiquidGlass -> Color.White.copy(alpha = 0.28f)
            isMiuix -> Color.White.copy(alpha = 0.14f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkinDetailPreviewOverlay(
    meta: SkinDetailPreviewMeta,
    previewData: UiSkinCompositionPreviewData?,
    loading: Boolean = false,
    error: String? = null,
    actionLabel: String,
    actionEnabled: Boolean = true,
    actionBusy: Boolean = false,
    isActive: Boolean = false,
    onActionClick: () -> Unit,
    onDismiss: () -> Unit,
    onShareClick: (() -> Unit)? = null,
    activeTonePolicy: UiSkinTonePolicy? = null,
    onTonePolicyChange: ((UiSkinTonePolicy) -> Unit)? = null,
    disabledSurfaces: Set<UiSkinSurface> = emptySet(),
    onSurfaceToggle: ((UiSkinSurface, Boolean) -> Unit)? = null,
) {
    Dialog(
        onDismissRequest = { if (!actionBusy) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = !actionBusy,
            dismissOnClickOutside = false,
        ),
    ) {
        BackHandler(enabled = !actionBusy, onBack = onDismiss)
        val deviceSpec = rememberRealPreviewDeviceSpec()
        val chromeTheme = rememberSkinDetailChromeTheme()
        var previewDark by remember(previewData?.manifest?.skinId) {
            mutableStateOf(previewData?.darkMode ?: true)
        }
        val effectivePreviewData = remember(previewData, previewDark) {
            previewData?.copy(darkMode = previewDark)
        }
        val layers = remember(effectivePreviewData) {
            effectivePreviewData?.let(::resolveUiSkinCompositionLayers)
        }
        val bottomBarDecoration = remember(effectivePreviewData) {
            effectivePreviewData?.let { data ->
                resolveBottomBarUiSkinDecoration(
                    UiSkinState(
                        enabled = true,
                        activeSkin = InstalledUiSkinPackage(
                            manifest = data.manifest,
                            packageSha256 = "preview",
                            packagePath = "",
                            installedAtMillis = 0L,
                            assetFiles = data.assetFiles,
                        ),
                    ),
                    isDark = data.darkMode,
                )
            }
        }
        val ambientAccent = layers?.topAtmosphereTint
            ?: layers?.bottomSelectedTint
            ?: MaterialTheme.colorScheme.primary
        val bgTop = Color(
            red = (ambientAccent.red * 0.28f + 0.10f).coerceIn(0f, 1f),
            green = (ambientAccent.green * 0.28f + 0.13f).coerceIn(0f, 1f),
            blue = (ambientAccent.blue * 0.28f + 0.17f).coerceIn(0f, 1f),
            alpha = 1f,
        )
        val bgBottom = Color(0xFF12171E)
        val onBackdropPrimary = Color(0xFFF3F6FA)
        val onBackdropSecondary = Color(0xFFA7B3C2)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(bgTop, Color(0xFF1A232D), bgBottom))),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                // 顶部沉浸式操作栏（适配 MD3 / Miuix / 液态玻璃）
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BackdropCircleButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回",
                        chromeTheme = chromeTheme,
                        onClick = { if (!actionBusy) onDismiss() },
                    )
                    AppText(
                        text = meta.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = onBackdropPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp),
                    )
                    if (onShareClick != null) {
                        BackdropCircleButton(
                            icon = Icons.Rounded.Share,
                            contentDescription = "分享",
                            chromeTheme = chromeTheme,
                            onClick = onShareClick,
                        )
                    } else {
                        Spacer(modifier = Modifier.size(40.dp))
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    // 双机并排实景预览（按当前真机比例、圆角、挖孔、列数、底栏条目自适应）
                    if (loading) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp)
                                .clip(AppShapes.container(ContainerLevel.Card))
                                .background(chromeTheme.glassSurfaceColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                AppCircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    strokeWidth = 2.5.dp,
                                )
                                AppText(
                                    text = "正在加载皮肤双机预览…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = onBackdropSecondary,
                                )
                            }
                        }
                    } else if (error != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(AppShapes.container(ContainerLevel.Card))
                                .background(chromeTheme.glassSurfaceColor)
                                .padding(20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            AppText(
                                text = error,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFFF8A80),
                                textAlign = TextAlign.Center,
                            )
                        }
                    } else if (layers != null) {
                        DualPhoneSkinMockups(
                            layers = layers,
                            bottomBarDecoration = bottomBarDecoration,
                            deviceSpec = deviceSpec,
                            darkMode = previewDark,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    // 浅色 | 深色 分段控制器（使用官方 AppSegmentedControl 自动适配 MD3 / Miuix / 液态玻璃）
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppSegmentedControl(
                            options = listOf(
                                AppSegmentOption(value = false, label = "浅色"),
                                AppSegmentOption(value = true, label = "深色"),
                            ),
                            selectedValue = previewDark,
                            onSelectionChange = { previewDark = it },
                            containerColorOverride = chromeTheme.glassSurfaceColor,
                            modifier = Modifier.width(184.dp),
                        )
                    }

                    // 标题 + 主操作按钮行（按钮形状与质感随三套主题自适应）
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            AppText(
                                text = meta.title,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = onBackdropPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            AppText(
                                text = meta.badgeText?.let { "${meta.author} · $it" } ?: meta.author,
                                style = MaterialTheme.typography.bodySmall,
                                color = onBackdropSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        AppSurface(
                            onClick = { if (actionEnabled && !actionBusy) onActionClick() },
                            shape = chromeTheme.actionButtonShape,
                            color = when {
                                isActive -> chromeTheme.glassSurfaceColor
                                chromeTheme.isLiquidGlass -> MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)
                                else -> MaterialTheme.colorScheme.primary
                            },
                            border = when {
                                isActive -> BorderStroke(1.dp, chromeTheme.glassBorderBrush)
                                chromeTheme.isLiquidGlass -> BorderStroke(0.75.dp, chromeTheme.glassBorderBrush)
                                else -> null
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (actionBusy) {
                                    AppCircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else if (isActive) {
                                    AppIcon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = onBackdropPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                AppText(
                                    text = actionLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isActive) onBackdropPrimary else MaterialTheme.colorScheme.onPrimary,
                                )
                            }
                        }
                    }

                    // 4 列元数据信息条
                    val supportedSurfaces = remember(previewData) {
                        previewData?.manifest?.surfaces?.filter { it.isSupportedSurface() }.orEmpty()
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        MetaStatColumn(label = "适配区域", value = "${supportedSurfaces.size} 项", modifier = Modifier.weight(1f))
                        MetaStatColumn(label = "大小", value = meta.sizeLabel, modifier = Modifier.weight(1f))
                        MetaStatColumn(label = "版本", value = meta.version, modifier = Modifier.weight(1f))
                        MetaStatColumn(label = "模式", value = meta.modeLabel, modifier = Modifier.weight(1f))
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                    // 主题包含能力胶囊（适配三套主题圆角与材质）
                    val featureChips = remember(previewData, supportedSurfaces) {
                        buildSkinFeatureChips(previewData, supportedSurfaces)
                    }
                    if (featureChips.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            AppText(
                                text = "主题包含",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = onBackdropPrimary,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                featureChips.forEach { (icon, label) ->
                                    AppSurface(
                                        shape = chromeTheme.chipShape,
                                        color = chromeTheme.glassSurfaceColor,
                                        border = BorderStroke(
                                            width = if (chromeTheme.isLiquidGlass) 0.75.dp else 0.5.dp,
                                            brush = chromeTheme.glassBorderBrush,
                                        ),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            AppIcon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                                                modifier = Modifier.size(15.dp),
                                            )
                                            AppText(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = onBackdropPrimary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 已启用皮肤时的细粒度调节（明暗策略 + 适配区域开关）
                    if (isActive && activeTonePolicy != null && onTonePolicyChange != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppText(
                                text = "顶栏明暗策略",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = onBackdropPrimary,
                            )
                            AppSegmentedControl(
                                options = UiSkinTonePolicy.entries.map { policy ->
                                    AppSegmentOption(value = policy, label = policy.label)
                                },
                                selectedValue = activeTonePolicy,
                                onSelectionChange = onTonePolicyChange,
                                containerColorOverride = chromeTheme.glassSurfaceColor,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    if (isActive && onSurfaceToggle != null && supportedSurfaces.size > 1) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppText(
                                text = "启用区域开关",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = onBackdropPrimary,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                supportedSurfaces.forEach { surface ->
                                    val on = surface !in disabledSurfaces
                                    AppSurface(
                                        onClick = { onSurfaceToggle(surface, !on) },
                                        shape = chromeTheme.chipShape,
                                        color = if (on) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                        } else {
                                            chromeTheme.glassSurfaceColor
                                        },
                                        border = BorderStroke(
                                            0.5.dp,
                                            if (on) MaterialTheme.colorScheme.primary else chromeTheme.plainBorderColor,
                                        ),
                                    ) {
                                        AppText(
                                            text = if (on) "✓ ${surface.displayLabel}" else surface.displayLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (on) onBackdropPrimary else onBackdropSecondary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 说明
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppText(
                            text = "说明",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = onBackdropPrimary,
                        )
                        AppText(
                            text = meta.description
                                ?: "启用后将临时接管全局强调色、贴底底栏，并关闭冲突区域的顶底栏模糊与液态玻璃；停用皮肤后自动恢复你的原有外观设置。",
                            style = MaterialTheme.typography.bodySmall,
                            color = onBackdropSecondary,
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun BackdropCircleButton(
    icon: ImageVector,
    contentDescription: String,
    chromeTheme: SkinDetailChromeTheme,
    onClick: () -> Unit,
) {
    AppSurface(
        onClick = onClick,
        shape = chromeTheme.circleButtonShape,
        color = chromeTheme.glassSurfaceColor,
        border = BorderStroke(
            width = if (chromeTheme.isLiquidGlass) 0.85.dp else 0.5.dp,
            brush = chromeTheme.glassBorderBrush,
        ),
        modifier = Modifier.size(40.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            AppIcon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun MetaStatColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AppText(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF9AA7B6),
        )
        AppText(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFFF3F6FA),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DualPhoneSkinMockups(
    layers: UiSkinCompositionLayers,
    bottomBarDecoration: BottomBarUiSkinDecoration?,
    deviceSpec: PreviewDeviceSpec,
    darkMode: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PhoneFrameMockup(
            deviceSpec = deviceSpec,
            darkMode = darkMode,
            modifier = Modifier
                .weight(1f)
                .aspectRatio(deviceSpec.aspectRatio),
        ) {
            MockProfilePhoneScreen(
                layers = layers,
                bottomBarDecoration = bottomBarDecoration,
                deviceSpec = deviceSpec,
                darkMode = darkMode,
            )
        }
        PhoneFrameMockup(
            deviceSpec = deviceSpec,
            darkMode = darkMode,
            modifier = Modifier
                .weight(1f)
                .aspectRatio(deviceSpec.aspectRatio),
        ) {
            MockHomePhoneScreen(
                layers = layers,
                bottomBarDecoration = bottomBarDecoration,
                deviceSpec = deviceSpec,
                darkMode = darkMode,
            )
        }
    }
}

@Composable
private fun PhoneFrameMockup(
    deviceSpec: PreviewDeviceSpec,
    darkMode: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = modifier) {
        val phoneWidth = maxWidth
        val cornerRadius: Dp = (phoneWidth * deviceSpec.cornerRadiusRatio).coerceIn(8.dp, 28.dp)
        val frameShape = RoundedCornerShape(cornerRadius)
        val screenBg = if (darkMode) Color(0xFF141B24) else Color(0xFFF5F7FB)
        val statusBarHeight = (maxHeight * deviceSpec.statusBarHeightFraction).coerceIn(14.dp, 24.dp)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(frameShape)
                .background(screenBg)
                .border(1.5.dp, Color.Black.copy(alpha = 0.72f), frameShape),
        ) {
            content()
            // 按当前真机实际状态栏高度与挖孔形态（无挖孔 / 圆形单孔 / 药丸孔）渲染状态栏
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(statusBarHeight)
                    .padding(horizontal = 10.dp),
            ) {
                AppText(
                    text = deviceSpec.clockLabel,
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    modifier = Modifier.align(Alignment.CenterStart),
                )
                when (deviceSpec.cutoutStyle) {
                    PreviewCutoutStyle.PUNCH_HOLE -> {
                        val holeSize = (statusBarHeight * 0.48f).coerceIn(6.dp, 10.dp)
                        val offsetX = ((phoneWidth - 20.dp) * (deviceSpec.cutoutCenterXFraction - 0.5f))
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .offset(x = offsetX)
                                .size(holeSize)
                                .clip(CircleShape)
                                .background(Color.Black),
                        )
                    }
                    PreviewCutoutStyle.PILL -> {
                        val pillW = (phoneWidth * deviceSpec.cutoutWidthFraction).coerceIn(18.dp, 42.dp)
                        val pillH = (statusBarHeight * 0.48f).coerceIn(6.dp, 10.dp)
                        val offsetX = ((phoneWidth - 20.dp) * (deviceSpec.cutoutCenterXFraction - 0.5f))
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .offset(x = offsetX)
                                .width(pillW)
                                .height(pillH)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.Black),
                        )
                    }
                    PreviewCutoutStyle.NONE -> Unit
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(15.dp)
                        .height(5.5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.85f)),
                )
            }
        }
    }
}

@Composable
private fun MockProfilePhoneScreen(
    layers: UiSkinCompositionLayers,
    bottomBarDecoration: BottomBarUiSkinDecoration?,
    deviceSpec: PreviewDeviceSpec,
    darkMode: Boolean,
) {
    val cardBg = if (darkMode) Color(0xFF1E2632) else Color.White
    val linePrimary = if (darkMode) Color(0xFF475262) else Color(0xFFCED6E2)
    val lineSecondary = if (darkMode) Color(0xFF333D4C) else Color(0xFFE3E8F0)
    val profilePath = layers.profileBackgroundImagePath
        ?: layers.profileSquaredBackgroundImagePath
        ?: layers.topAtmosphereImagePath
    val selectedProfileItem = if (BottomNavItem.PROFILE in deviceSpec.visibleBottomTabs) {
        BottomNavItem.PROFILE
    } else {
        deviceSpec.visibleBottomTabs.last()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.36f)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            layers.topAtmosphereTint,
                            layers.topAtmosphereTint.copy(alpha = 0.55f),
                        )
                    )
                ),
        ) {
            if (!profilePath.isNullOrBlank()) {
                PageAwareAsyncImage(
                    model = File(profilePath),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.62f to Color.Transparent,
                            1f to (if (darkMode) Color(0xFF141B24) else Color(0xFFF5F7FB)),
                        )
                    ),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.9f)),
                )
                Box(
                    modifier = Modifier
                        .width(44.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.White.copy(alpha = 0.85f)),
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(0.50f)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(cardBg)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    repeat(3) {
                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(linePrimary),
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(cardBg)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                val dotColors = listOf(Color(0xFF8EC5FC), Color(0xFF9BE7C4), Color(0xFFC5B4FF), Color(0xFFFFB7C5))
                dotColors.forEach { dot ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(dot),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.65f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(lineSecondary),
                        )
                    }
                }
            }
        }

        MockPhoneBottomBar(
            layers = layers,
            bottomBarDecoration = bottomBarDecoration,
            deviceSpec = deviceSpec,
            darkMode = darkMode,
            selectedItem = selectedProfileItem,
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.14f),
        )
    }
}

@Composable
private fun MockHomePhoneScreen(
    layers: UiSkinCompositionLayers,
    bottomBarDecoration: BottomBarUiSkinDecoration?,
    deviceSpec: PreviewDeviceSpec,
    darkMode: Boolean,
) {
    val cardBg = if (darkMode) Color(0xFF1E2632) else Color.White
    val linePrimary = if (darkMode) Color(0xFF475262) else Color(0xFFCED6E2)
    val lineSecondary = if (darkMode) Color(0xFF333D4C) else Color(0xFFE3E8F0)
    val topPath = layers.topAtmosphereImagePath ?: layers.topTabBackgroundImagePath
    val selectedHomeItem = if (BottomNavItem.HOME in deviceSpec.visibleBottomTabs) {
        BottomNavItem.HOME
    } else {
        deviceSpec.visibleBottomTabs.first()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.24f)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            layers.topAtmosphereTint,
                            layers.topAtmosphereTint.copy(alpha = 0.6f),
                        )
                    )
                ),
        ) {
            if (!topPath.isNullOrBlank()) {
                PageAwareAsyncImage(
                    model = File(topPath),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 18.dp, start = 7.dp, end = 7.dp, bottom = 5.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(13.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.28f)),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    listOf("直播", "推荐", "热门", "分区", "番剧").forEachIndexed { idx, label ->
                        AppText(
                            text = label,
                            fontSize = 6.5.sp,
                            fontWeight = if (idx == 1) FontWeight.Bold else FontWeight.Normal,
                            color = if (idx == 1) Color.White else Color.White.copy(alpha = 0.72f),
                        )
                    }
                }
            }
        }

        // 按用户实际首页列数（1 / 2 / 3 列）渲染推荐流骨架
        val rowCount = if (deviceSpec.gridColumns == 1) 2 else 3
        Column(
            modifier = Modifier
                .weight(0.62f)
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            repeat(rowCount) { rowIdx ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    repeat(deviceSpec.gridColumns) { colIdx ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(6.dp))
                                .background(cardBg),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(0.62f)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                layers.topAtmosphereTint.copy(alpha = if ((rowIdx + colIdx) % 2 == 0) 0.55f else 0.35f),
                                                layers.bottomSelectedTint.copy(alpha = 0.25f),
                                            )
                                        )
                                    ),
                            )
                            Column(
                                modifier = Modifier
                                    .weight(0.38f)
                                    .padding(4.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.85f)
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(linePrimary),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.55f)
                                        .height(2.5.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(lineSecondary),
                                )
                            }
                        }
                    }
                }
            }
        }

        MockPhoneBottomBar(
            layers = layers,
            bottomBarDecoration = bottomBarDecoration,
            deviceSpec = deviceSpec,
            darkMode = darkMode,
            selectedItem = selectedHomeItem,
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.14f),
        )
    }
}

@Composable
private fun MockPhoneBottomBar(
    layers: UiSkinCompositionLayers,
    bottomBarDecoration: BottomBarUiSkinDecoration?,
    deviceSpec: PreviewDeviceSpec,
    darkMode: Boolean,
    selectedItem: BottomNavItem,
    modifier: Modifier = Modifier,
) {
    val barBg = if (darkMode) Color(0xFF1A212C) else Color(0xFFFDFEFF)
    val visibleItems = deviceSpec.visibleBottomTabs
    Box(
        modifier = modifier.background(barBg),
        contentAlignment = Alignment.Center,
    ) {
        layers.bottomBarTrimImagePath?.let { trimPath ->
            PageAwareAsyncImage(
                model = File(trimPath),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            visibleItems.forEach { navItem ->
                val selected = navItem == selectedItem
                val tint = if (selected) layers.bottomSelectedTint else layers.bottomUnselectedTint
                val label = resolveBottomNavItemLabel(navItem, deviceSpec.bottomBarItemLabels)
                // 与真实底栏共用同一整栏一致性规则：全部有图显示插画，含自定义项则整排统一着色矢量图标
                val iconPath = bottomBarDecoration?.iconPathFor(
                    item = navItem,
                    selected = selected,
                    visibleItems = visibleItems,
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (!iconPath.isNullOrBlank()) {
                        PageAwareAsyncImage(
                            model = File(iconPath),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(13.dp),
                        )
                    } else {
                        AppIcon(
                            imageVector = resolveSharedBottomBarIcon(
                                navItem,
                                selected,
                                SharedFloatingBottomBarIconStyle.MIUIX,
                            ),
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(11.dp),
                        )
                    }
                    AppText(
                        text = label,
                        fontSize = 5.8.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = tint,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun buildSkinFeatureChips(
    previewData: UiSkinCompositionPreviewData?,
    supportedSurfaces: List<UiSkinSurface>,
): List<Pair<ImageVector, String>> {
    val manifest = previewData?.manifest ?: return emptyList()
    return buildList {
        add(Icons.Rounded.Star to "专属配色")
        if (UiSkinSurface.HOME_TOP_CHROME in supportedSurfaces) {
            add(Icons.Rounded.Home to "首页头图")
        }
        if (UiSkinSurface.PROFILE in supportedSurfaces) {
            add(Icons.Rounded.Person to "我的页头图通顶")
        }
        if (UiSkinSurface.HOME_BOTTOM_BAR in supportedSurfaces) {
            add(Icons.Rounded.Check to "贴底底栏")
        }
        if (
            manifest.colors.colorMode.equals("dark", ignoreCase = true) ||
            !manifest.colors.bottomBarSelectedDarkTint.isNullOrBlank() ||
            !manifest.colors.topForegroundDarkTint.isNullOrBlank()
        ) {
            add(Icons.Rounded.Star to "深色适配")
        }
        if (
            UiSkinSurface.LOADING_INDICATOR in supportedSurfaces ||
            UiSkinSurface.LIKE_EFFECT in supportedSurfaces
        ) {
            add(Icons.Rounded.Favorite to "互动与加载动效")
        }
        if (UiSkinSurface.PLAYER_PROGRESS in supportedSurfaces) {
            add(Icons.Rounded.PlayArrow to "播放器进度条")
        }
    }
}
