package com.android.purebilibili.core.ui.components

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import com.android.purebilibili.core.ui.liquidglass.primitives.setGlassRoundRect
import com.android.purebilibili.core.ui.liquidglass.primitives.withGlassCorners
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.adaptiveSquircleBackground
import com.android.purebilibili.core.ui.AppIconStyle
import com.android.purebilibili.core.ui.rememberResolvedAppIconStyle
import com.android.purebilibili.core.ui.LocalAppThemeConfig

/** Opt-in at the settings boundary; other preferences and MD3 retain their defaults. */
val LocalAppPreferenceIconColors = staticCompositionLocalOf<Map<String, Color>?> { null }

@Composable
fun useColorfulPreferenceIcons(): Boolean = resolveUsesColorfulPreferenceIcons(
    rememberResolvedAppIconStyle(), LocalAppUiStyle.current, LocalAppPreferenceIconColors.current != null,
)

internal fun resolveUsesColorfulPreferenceIcons(style: AppIconStyle, uiStyle: AppUiStyle, settingsScope: Boolean): Boolean = when (style) {
    AppIconStyle.SOFT_COLORFUL, AppIconStyle.VIVID_COLORFUL -> true
    AppIconStyle.AUTO -> uiStyle == AppUiStyle.MIUIX && settingsScope
    else -> false
}

/** Soft colorful icons render a low-glare translucent tonal container with a harmonized chroma glyph. */
internal fun resolveColorfulPreferenceColor(
    base: Color,
    style: AppIconStyle,
    isDark: Boolean = false,
): Color = if (style == AppIconStyle.SOFT_COLORFUL) {
    base.copy(alpha = if (isDark) 0.22f else 0.14f)
} else {
    base
}

// Curated 10-hue jewel palette: wide hue separation and rich saturation without neon glare.
val AppPreferenceIconPalette: List<Color> = listOf(
    Color(0xFF289DFB), // 0: 晴空天蓝
    Color(0xFFF5A623), // 1: 琥珀金黄
    Color(0xFF24C466), // 2: 翡翠翠绿
    Color(0xFFA855F7), // 3: 优雅紫罗兰
    Color(0xFF18BED4), // 4: 湖光青碧
    Color(0xFFF43F5E), // 5: 珊瑚朱红
    Color(0xFF6366F1), // 6: 皇家靛蓝
    Color(0xFF6E8197), // 7: 质感钢蓝灰
    Color(0xFFFB8C2E), // 8: 活力橘橙
    Color(0xFFEC5A9B), // 9: 樱桃玫粉
)

private val preferenceIconBottomColors = listOf(
    Color(0xFF126EE8),
    Color(0xFFD97706),
    Color(0xFF139649),
    Color(0xFF7C3AED),
    Color(0xFF0B8FAC),
    Color(0xFFD81B48),
    Color(0xFF4338CA),
    Color(0xFF4E6075),
    Color(0xFFE05A0D),
    Color(0xFFD13278),
)

private val preferenceIconSoftLightGlyphColors = listOf(
    Color(0xFF0E74D1),
    Color(0xFFB45309),
    Color(0xFF15803D),
    Color(0xFF7E22CE),
    Color(0xFF0E7490),
    Color(0xFFBE123C),
    Color(0xFF4338CA),
    Color(0xFF475569),
    Color(0xFFC2410C),
    Color(0xFFBE185D),
)

private val preferenceIconSoftDarkGlyphColors = listOf(
    Color(0xFF7CC4FA),
    Color(0xFFFCD34D),
    Color(0xFF6EE7B7),
    Color(0xFFD8B4FE),
    Color(0xFF67E8F9),
    Color(0xFFFDA4AF),
    Color(0xFFA5B4FC),
    Color(0xFFCBD5E1),
    Color(0xFFFDBA74),
    Color(0xFFF9A8D4),
)

internal data class ColorfulPreferenceBackgroundSpec(
    val topColor: Color,
    val bottomColor: Color,
    val showBorder: Boolean,
    val borderTop: Color,
    val borderMid: Color,
    val borderBottom: Color,
)

internal fun resolveColorfulPreferenceBackgroundSpec(
    color: Color,
    style: AppIconStyle,
    isDark: Boolean,
    glassBorder: Boolean,
): ColorfulPreferenceBackgroundSpec {
    val baseOpaque = if (color == Color.Unspecified || color.alpha == 0f) {
        AppPreferenceIconPalette.first()
    } else {
        color.copy(alpha = 1f)
    }
    val paletteIndex = AppPreferenceIconPalette.indexOfFirst { it == baseOpaque }
    if (style == AppIconStyle.SOFT_COLORFUL) {
        return ColorfulPreferenceBackgroundSpec(
            topColor = baseOpaque.copy(alpha = if (isDark) 0.24f else 0.16f),
            bottomColor = baseOpaque.copy(alpha = if (isDark) 0.14f else 0.09f),
            showBorder = true,
            borderTop = baseOpaque.copy(alpha = if (glassBorder) 0.34f else if (isDark) 0.22f else 0.16f),
            borderMid = baseOpaque.copy(alpha = if (glassBorder) 0.08f else 0.05f),
            borderBottom = baseOpaque.copy(alpha = if (glassBorder) 0.16f else 0.08f),
        )
    }
    val bottomColor = if (paletteIndex >= 0) {
        preferenceIconBottomColors[paletteIndex]
    } else {
        lerp(baseOpaque, Color(0xFF0B1020), 0.18f)
    }
    return ColorfulPreferenceBackgroundSpec(
        topColor = baseOpaque,
        bottomColor = bottomColor,
        showBorder = glassBorder || isDark,
        borderTop = Color.White.copy(alpha = if (glassBorder) 0.34f else 0.14f),
        borderMid = Color.White.copy(alpha = 0.02f),
        borderBottom = Color.White.copy(alpha = if (glassBorder) 0.12f else 0.04f),
    )
}

internal fun resolveColorfulPreferenceGlyphColor(
    containerColor: Color,
    style: AppIconStyle,
    isDark: Boolean,
): Color {
    val baseOpaque = if (containerColor == Color.Unspecified || containerColor.alpha == 0f) {
        AppPreferenceIconPalette.first()
    } else {
        containerColor.copy(alpha = 1f)
    }
    if (style != AppIconStyle.SOFT_COLORFUL) {
        return if (baseOpaque.luminance() >= 0.72f) Color.Black else Color.White
    }
    val paletteIndex = AppPreferenceIconPalette.indexOfFirst { it == baseOpaque }
    if (paletteIndex >= 0) {
        return if (isDark) {
            preferenceIconSoftDarkGlyphColors[paletteIndex]
        } else {
            preferenceIconSoftLightGlyphColors[paletteIndex]
        }
    }
    return if (isDark) {
        lerp(baseOpaque, Color.White, 0.38f)
    } else {
        lerp(baseOpaque, Color(0xFF101318), 0.28f)
    }
}

@Composable
fun rememberColorfulPreferenceGlyphColor(containerColor: Color): Color {
    val style = rememberResolvedAppIconStyle()
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return resolveColorfulPreferenceGlyphColor(containerColor, style, isDark)
}

fun preferenceIconColorForKey(key: String): Color = when {
    // 个人功能入口按用途固定分色，同名入口在抽屉与资料页保持一致。
    key == "切换账号" -> AppPreferenceIconPalette[4]
    key == "历史记录" -> AppPreferenceIconPalette[7]
    key == "番剧影视" -> AppPreferenceIconPalette[3]
    key == "我的收藏" -> AppPreferenceIconPalette[1]
    key == "我的点赞" -> AppPreferenceIconPalette[9]
    key == "稍后再看" -> AppPreferenceIconPalette[2]
    key == "消息中心" -> AppPreferenceIconPalette[0]
    key == "退出登录" -> AppPreferenceIconPalette[5]
    key == "立即登录" -> AppPreferenceIconPalette[2]
    listOf("通知", "提醒", "警告", "屏蔽").any(key::contains) -> AppPreferenceIconPalette[5]
    listOf("隐私", "权限", "安全", "认证", "播放", "解码", "音频", "音量").any(key::contains) -> AppPreferenceIconPalette[2]
    listOf("语言", "主题", "外观", "颜色", "字体", "动画", "壁纸", "图标").any(key::contains) -> AppPreferenceIconPalette[3]
    listOf("缓存", "存储", "备份", "数据", "下载").any(key::contains) -> AppPreferenceIconPalette[6]
    listOf("省电", "电池", "打赏", "礼物").any(key::contains) -> AppPreferenceIconPalette[8]
    listOf("首页", "动态", "聊天", "评论", "互动").any(key::contains) -> AppPreferenceIconPalette[1]
    listOf("设备", "插件", "扩展").any(key::contains) -> AppPreferenceIconPalette[4]
    listOf("关于", "版本", "日志", "诊断", "声明", "构建").any(key::contains) -> AppPreferenceIconPalette[7]
    else -> AppPreferenceIconPalette[0]
}

/** Same title keeps its color when rows are reordered, filtered or shown in search. */
@Composable
internal fun colorfulPreferenceIconColor(key: String?, fallback: Color): Color {
    val colors = LocalAppPreferenceIconColors.current.orEmpty()
    val style = rememberResolvedAppIconStyle()
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    if (key == null) return resolveColorfulPreferenceColor(fallback, style, isDark)
    // Some preference titles include their current value (e.g. "主题色：樱花粉").
    // Changing the value must not change the functional icon's category color.
    val stableKey = key.substringBefore('：').trim()
    return resolveColorfulPreferenceColor(colors[key] ?: colors[stableKey] ?: preferenceIconColorForKey(stableKey), style, isDark)
}

/** Shared by ordinary, switch, slider, menu and manually authored settings rows. */
@Composable
internal fun Modifier.appPreferenceIconBackground(color: Color, cornerRadius: Dp): Modifier {
    if (!useColorfulPreferenceIcons()) {
        if (LocalAppThemeConfig.current.liquidGlassEnabled) {
            return background(color, RoundedCornerShape(cornerRadius).withGlassCorners())
        }
        return adaptiveSquircleBackground(color = color, cornerRadius = cornerRadius)
    }
    val glassBorder = LocalAppThemeConfig.current.liquidGlassEnabled
    val style = rememberResolvedAppIconStyle()
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val spec = resolveColorfulPreferenceBackgroundSpec(
        color = color,
        style = style,
        isDark = isDark,
        glassBorder = glassBorder,
    )
    return background(
        // Each hue owns its endpoints; the lower color is not a black overlay.
        brush = Brush.verticalGradient(listOf(spec.topColor, spec.bottomColor)),
        shape = RoundedCornerShape(10.dp).withGlassCorners(glassBorder),
    ).drawWithCache {
        val strokeWidth = 1.dp.toPx()
        val radius = CornerRadius((10.dp.toPx() - strokeWidth / 2).coerceAtLeast(0f))
        val glassPath = if (glassBorder) Path().apply {
            setGlassRoundRect(Rect(Offset.Zero, size).deflate(strokeWidth / 2f), radius.x)
        } else null
        val border = Brush.verticalGradient(
            listOf(spec.borderTop, spec.borderMid, spec.borderBottom),
        )
        onDrawWithContent {
            drawContent()
            if (glassPath != null && spec.showBorder) {
                drawPath(glassPath, border, style = Stroke(strokeWidth))
            } else if (spec.showBorder) {
                drawRoundRect(
                    brush = border,
                    topLeft = Offset(strokeWidth / 2, strokeWidth / 2),
                    size = Size((size.width - strokeWidth).coerceAtLeast(0f), (size.height - strokeWidth).coerceAtLeast(0f)),
                    cornerRadius = radius,
                    style = Stroke(strokeWidth),
                )
            }
        }
    }
}

/** Leading functional icon only. Navigation, status and preview glyphs stay native. */
@Composable
fun AppPreferenceLeadingIcon(
    title: String,
    modifier: Modifier = Modifier,
    imageVector: ImageVector? = null,
    painter: Painter? = null,
    tint: Color = Color.Unspecified,
    contentDescription: String? = null,
    nativeSize: Dp = 24.dp,
) {
    val style = rememberResolvedAppIconStyle()
    if (style == AppIconStyle.THEME_CONTAINER) {
        val spec = rememberAdaptiveListVisualCapabilities().componentSpec
        Box(
            modifier = modifier
                .size(spec.iconContainerSizeDp.dp)
                .adaptiveSquircleBackground(MaterialTheme.colorScheme.primaryContainer, spec.iconCornerRadiusDp.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (imageVector != null) AppIcon(imageVector, contentDescription, Modifier.size(spec.iconGlyphSizeDp.dp), MaterialTheme.colorScheme.onPrimaryContainer)
            else if (painter != null) AppIcon(painter, contentDescription, Modifier.size(spec.iconGlyphSizeDp.dp), MaterialTheme.colorScheme.onPrimaryContainer)
        }
        return
    }
    if (!useColorfulPreferenceIcons()) {
        val nativeTint = if (style == AppIconStyle.MD3_STANDARD) com.android.purebilibili.core.ui.LocalAppLineIconColor.current.let {
            if (it == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else it
        } else tint
        if (imageVector != null) AppIcon(imageVector, contentDescription, modifier.size(nativeSize), nativeTint)
        else if (painter != null) AppIcon(painter, contentDescription, modifier.size(nativeSize), nativeTint)
        return
    }
    val color = colorfulPreferenceIconColor(title, AppPreferenceIconPalette.first())
    val glyphColor = rememberColorfulPreferenceGlyphColor(color)
    Box(
        modifier = modifier
            .size(32.dp)
            .appPreferenceIconBackground(color, 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (imageVector != null) AppIcon(imageVector, contentDescription, Modifier.size(22.dp), glyphColor)
        else if (painter != null) AppIcon(painter, contentDescription, Modifier.size(22.dp), glyphColor)
    }
}
