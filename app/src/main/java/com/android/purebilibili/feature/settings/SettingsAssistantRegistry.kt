package com.android.purebilibili.feature.settings

import android.content.Context
import android.os.Build
import com.android.purebilibili.core.store.CardBezier
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.SettingsShareRegistry
import com.android.purebilibili.core.subtitle.SubtitleAutoPreference
import com.android.purebilibili.core.theme.AppFontSizePreset
import com.android.purebilibili.core.theme.AppUiScalePreset
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.ui.blur.BlurIntensity
import com.android.purebilibili.feature.settings.share.SettingsShareSection
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal data class NativeSettingOption(
    val rawValue: String,
    val label: String,
    val aliases: List<String> = emptyList(),
)

internal sealed interface NativeSettingValueKind {
    data class BooleanKind(
        val trueLabel: String = "开启",
        val falseLabel: String = "关闭",
    ) : NativeSettingValueKind

    data class ChoiceKind(
        val options: List<NativeSettingOption>,
    ) : NativeSettingValueKind

    data class IntRangeKind(
        val min: Int,
        val max: Int,
        val step: Int = 1,
        val unit: String = "",
        val zeroLabel: String? = null,
    ) : NativeSettingValueKind

    data class FloatRangeKind(
        val min: Float,
        val max: Float,
        val decimals: Int = 2,
        val unit: String = "",
        val acceptPercentAsUnitFraction: Boolean = false,
    ) : NativeSettingValueKind

    data class BezierKind(
        val allowFollowDefault: Boolean = false,
        val followDefaultLabel: String = "跟随主曲线",
    ) : NativeSettingValueKind
}

internal fun formatCanonicalFloat(value: Double, decimals: Int): String {
    val safeDecimals = decimals.coerceIn(0, 4)
    val zeroFixed = if (abs(value) < 1e-6) 0.0 else value
    return if (safeDecimals == 0) {
        zeroFixed.roundToInt().toString()
    } else {
        String.format(Locale.ROOT, "%.${safeDecimals}f", zeroFixed)
    }
}

internal fun formatCanonicalBezier(bezier: CardBezier): String = String.format(
    Locale.ROOT,
    "%.2f, %.2f, %.2f, %.2f",
    bezier.x1.coerceIn(0f, 1f),
    bezier.y1.coerceIn(0f, 1f),
    bezier.x2.coerceIn(0f, 1f),
    bezier.y2.coerceIn(0f, 1f),
)

private fun stripNumericUnitSuffix(raw: String, preferredUnit: String): String {
    var s = raw.trim()
    val trimmedUnit = preferredUnit.trim()
    if (trimmedUnit.isNotEmpty() && s.endsWith(trimmedUnit, ignoreCase = true)) {
        s = s.dropLast(trimmedUnit.length).trim()
    }
    val commonSuffixes = listOf("毫秒", "ms", "秒", "sec", "s", "倍", "x", "列", "%", "dp", "px")
    for (suffix in commonSuffixes) {
        if (s.endsWith(suffix, ignoreCase = true)) {
            s = s.dropLast(suffix.length).trim()
            break
        }
    }
    return s
}

internal fun NativeSettingValueKind.normalizeValue(rawInput: String): Pair<String, String>? {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) {
        return if (this is NativeSettingValueKind.BezierKind && allowFollowDefault) {
            "" to followDefaultLabel
        } else {
            null
        }
    }
    val lower = trimmed.lowercase(Locale.ROOT)
    return when (this) {
        is NativeSettingValueKind.BooleanKind -> when (lower) {
            "true", "1", "on", "yes", "enable", "enabled", "开启", "已开启", "打开", "启用", "是" ->
                "true" to trueLabel
            "false", "0", "off", "no", "disable", "disabled", "关闭", "已关闭", "关掉", "禁用", "停用", "否" ->
                "false" to falseLabel
            else -> null
        }
        is NativeSettingValueKind.ChoiceKind -> {
            val matched = options.firstOrNull { opt ->
                opt.rawValue.equals(trimmed, ignoreCase = true) ||
                    opt.label.equals(trimmed, ignoreCase = true) ||
                    opt.aliases.any { it.equals(trimmed, ignoreCase = true) }
            }
            matched?.let { it.rawValue to it.label }
        }
        is NativeSettingValueKind.IntRangeKind -> {
            if (zeroLabel != null && min <= 0 && 0 <= max && (
                    lower == zeroLabel.lowercase(Locale.ROOT) ||
                        lower in setOf("auto", "default", "自动", "默认")
                    )
            ) {
                return "0" to zeroLabel
            }
            val cleaned = stripNumericUnitSuffix(trimmed, unit)
            val parsed = cleaned.toIntOrNull()
                ?: cleaned.toDoubleOrNull()
                    ?.takeIf { it.isFinite() && abs(it - it.roundToInt()) < 1e-4 }
                    ?.roundToInt()
                ?: return null
            if (parsed !in min..max) return null
            val snapped = if (step > 1) {
                (min + ((parsed - min + step / 2) / step) * step).coerceIn(min, max)
            } else {
                parsed
            }
            val raw = snapped.toString()
            raw to displayLabel(raw)
        }
        is NativeSettingValueKind.FloatRangeKind -> {
            val parsed = if (acceptPercentAsUnitFraction && trimmed.endsWith("%")) {
                val pct = trimmed.dropLast(1).trim().toDoubleOrNull() ?: return null
                if (!pct.isFinite() || pct < -1e-4 || pct > 100.0 + 1e-4) return null
                pct / 100.0
            } else {
                val cleaned = stripNumericUnitSuffix(trimmed, unit)
                cleaned.toDoubleOrNull()?.takeIf { it.isFinite() } ?: return null
            }
            if (parsed < min.toDouble() - 1e-4 || parsed > max.toDouble() + 1e-4) return null
            val clamped = parsed.coerceIn(min.toDouble(), max.toDouble())
            val raw = formatCanonicalFloat(clamped, decimals)
            raw to displayLabel(raw)
        }
        is NativeSettingValueKind.BezierKind -> {
            if (allowFollowDefault && lower in setOf("follow", "default", "auto", "none", "reset", "跟随", "跟随主曲线", "默认")) {
                return "" to followDefaultLabel
            }
            val parsed = CardBezier.parse(trimmed) ?: return null
            val raw = formatCanonicalBezier(parsed)
            raw to displayLabel(raw)
        }
    }
}

internal fun NativeSettingValueKind.displayLabel(rawValue: String): String = when (this) {
    is NativeSettingValueKind.BooleanKind -> if (rawValue == "true") trueLabel else falseLabel
    is NativeSettingValueKind.ChoiceKind ->
        options.firstOrNull { it.rawValue.equals(rawValue, ignoreCase = true) }?.label ?: rawValue
    is NativeSettingValueKind.IntRangeKind -> {
        if (zeroLabel != null && rawValue == "0") zeroLabel
        else "$rawValue$unit"
    }
    is NativeSettingValueKind.FloatRangeKind -> {
        val num = rawValue.toDoubleOrNull()
        if (num == null) {
            rawValue
        } else if (acceptPercentAsUnitFraction && unit.trim() == "%") {
            "${(num * 100.0).roundToInt()}%"
        } else {
            "${formatCanonicalFloat(num, decimals)}$unit"
        }
    }
    is NativeSettingValueKind.BezierKind -> {
        if (rawValue.isBlank() && allowFollowDefault) {
            followDefaultLabel
        } else {
            CardBezier.parse(rawValue)?.let { "cubic-bezier(${formatCanonicalBezier(it)})" } ?: rawValue
        }
    }
}

internal fun NativeSettingValueKind.optionsSummary(): List<String> = when (this) {
    is NativeSettingValueKind.BooleanKind -> listOf("true($trueLabel)", "false($falseLabel)")
    is NativeSettingValueKind.ChoiceKind -> options.map { "${it.rawValue}(${it.label})" }
    is NativeSettingValueKind.IntRangeKind -> buildList {
        val stepHint = if (step > 1) ", 步进 $step" else ""
        if (zeroLabel != null && min == 0) {
            add("0($zeroLabel)")
            add("${min + 1}..$max$unit$stepHint")
        } else {
            add("$min..$max$unit$stepHint")
        }
    }
    is NativeSettingValueKind.FloatRangeKind -> {
        val rangeText = "${formatCanonicalFloat(min.toDouble(), decimals)}..${formatCanonicalFloat(max.toDouble(), decimals)}"
        if (acceptPercentAsUnitFraction) {
            listOf("$rangeText (或 0%..100%)")
        } else {
            listOf("$rangeText$unit")
        }
    }
    is NativeSettingValueKind.BezierKind -> buildList {
        add("x1,y1,x2,y2 (0..1，如 0.24, 0.60, 0.32, 1.00)")
        if (allowFollowDefault) add("follow($followDefaultLabel)")
    }
}

internal data class NativeSettingControl(
    val settingId: String,
    val title: String,
    val category: SettingsRootCategory,
    val valueKind: NativeSettingValueKind,
    val legacyIds: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    val coupledSettingIds: List<String> = emptyList(),
    val minSdkInt: Int? = null,
    val writeOrder: Int = 0,
    val describeEffect: (targetRaw: String) -> String,
    val coupledHint: (targetRaw: String, coupledBefore: Map<String, String>) -> String? = { _, _ -> null },
    val expectedCoupledPostValues: (targetRaw: String, coupledBefore: Map<String, String>) -> Map<String, String> = { _, _ -> emptyMap() },
    val readRaw: suspend (Context) -> String,
    val writeRaw: suspend (Context, String) -> Unit,
)

private val sensitiveSettingKeywords = listOf(
    "privacy.", "privacy_lock", "lock_pin", "biometric", "fingerprint", "passcode", "pin_code", "password",
    "secret", "api_key", "apikey", "cookie", "sessdata", "bili_jct", "token",
    "webdav", "login_activity", "account", "clear_cache", "clear_history",
)

internal fun isSensitiveSettingId(settingId: String): Boolean {
    val lower = settingId.trim().lowercase(Locale.ROOT)
    if (lower.isEmpty()) return true
    if (lower == SETTINGS_ASSISTANT_SETTING_ID) return true
    return sensitiveSettingKeywords.any { lower.contains(it) }
}

private fun boolEffect(onText: String, offText: String): (String) -> String = { raw ->
    if (raw == "true") onText else offText
}

private fun buildAppearanceControls(): List<NativeSettingControl> = listOf(
    NativeSettingControl(
        settingId = "appearance.theme_mode",
        title = "明暗模式",
        category = SettingsRootCategory.APPEARANCE_THEME,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("FOLLOW_SYSTEM", "跟随系统", listOf("system", "auto", "自动", "系统")),
                NativeSettingOption("LIGHT", "浅色模式", listOf("light", "浅色", "亮色", "日间", "白天")),
                NativeSettingOption("DARK", "深色模式", listOf("dark", "深色", "暗色", "暗黑", "夜间")),
            )
        ),
        legacyIds = listOf("legacy.038"),
        keywords = listOf("主题模式", "深色模式", "夜间模式", "浅色模式", "暗黑模式", "明暗"),
        describeEffect = { raw ->
            when (raw) {
                "DARK" -> "切换为深色模式（如已启用定时深色会同步关闭定时以避免冲突）"
                "LIGHT" -> "切换为浅色模式（如已启用定时深色会同步关闭定时以避免冲突）"
                else -> "明暗主题跟随系统自动切换"
            }
        },
        readRaw = { ctx -> SettingsManager.getThemeMode(ctx).first().name },
        writeRaw = { ctx, raw ->
            val mode = AppThemeMode.entries.first { it.name == raw }
            SettingsManager.setThemeMode(ctx, mode, disableSchedule = true)
        },
    ),
    NativeSettingControl(
        settingId = "appearance.dark_theme_style",
        title = "深色风格",
        category = SettingsRootCategory.APPEARANCE_THEME,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("DEFAULT", "普通黑", listOf("default", "普通", "默认", "深灰")),
                NativeSettingOption("AMOLED", "AMOLED 纯黑", listOf("amoled", "oled", "纯黑", "极黑", "省电黑")),
            )
        ),
        keywords = listOf("AMOLED", "纯黑", "夜间纯黑", "深色风格", "OLED"),
        describeEffect = { raw ->
            if (raw == "AMOLED") "深色模式下使用纯黑背景，更适合 OLED 屏幕夜间观看"
            else "深色模式下使用柔和深灰背景，降低对比度刺眼感"
        },
        readRaw = { ctx -> SettingsManager.getDarkThemeStyle(ctx).first().name },
        writeRaw = { ctx, raw ->
            SettingsManager.setDarkThemeStyle(ctx, DarkThemeStyle.entries.first { it.name == raw })
        },
    ),
    NativeSettingControl(
        settingId = "appearance.ui_style",
        title = "界面风格",
        category = SettingsRootCategory.APPEARANCE_THEME,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("MATERIAL3", "Material 3", listOf("md3", "material", "material3", "安卓原生")),
                NativeSettingOption("MIUIX", "Miuix", listOf("miuix", "澎湃", "hyperos", "小米风格")),
            )
        ),
        keywords = listOf("MD3", "Material 3", "Miuix", "澎湃", "UI 风格", "界面预设"),
        describeEffect = { raw ->
            if (raw == "MIUIX") "切换为 Miuix 界面字阶、圆角形状与交互反馈"
            else "切换为 Material 3 界面字阶、圆角形状与交互反馈"
        },
        readRaw = { ctx -> SettingsManager.getUiStyle(ctx).first().name },
        writeRaw = { ctx, raw ->
            SettingsManager.setUiStyle(ctx, AppUiStyle.entries.first { it.name == raw })
        },
    ),
    NativeSettingControl(
        settingId = "appearance.dynamic_color",
        title = "动态取色",
        category = SettingsRootCategory.APPEARANCE_THEME,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("动态取色", "壁纸取色", "莫奈", "Material You"),
        describeEffect = boolEffect("跟随系统壁纸自动生成应用主题色", "关闭动态取色，使用固定主题色"),
        readRaw = { ctx -> SettingsManager.getDynamicColor(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setDynamicColor(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "appearance.app_font_size_preset",
        title = "字体大小",
        category = SettingsRootCategory.APPEARANCE_THEME,
        valueKind = NativeSettingValueKind.ChoiceKind(
            AppFontSizePreset.entries.map {
                NativeSettingOption(it.name, it.label, listOf(it.name.lowercase(Locale.ROOT), it.label))
            }
        ),
        legacyIds = listOf("legacy.043"),
        keywords = listOf("字体大小", "文字大小", "大字", "小字"),
        describeEffect = { raw ->
            val label = AppFontSizePreset.entries.firstOrNull { it.name == raw }?.label ?: raw
            "将应用内文字字号调整为「$label」"
        },
        readRaw = { ctx -> SettingsManager.getAppFontSizePreset(ctx).first().name },
        writeRaw = { ctx, raw ->
            SettingsManager.setAppFontSizePreset(ctx, AppFontSizePreset.entries.first { it.name == raw })
        },
    ),
    NativeSettingControl(
        settingId = "appearance.app_ui_scale_preset",
        title = "界面缩放",
        category = SettingsRootCategory.APPEARANCE_THEME,
        valueKind = NativeSettingValueKind.ChoiceKind(
            AppUiScalePreset.entries.map {
                NativeSettingOption(it.name, it.label, listOf(it.name.lowercase(Locale.ROOT), it.label))
            }
        ),
        keywords = listOf("界面缩放", "紧凑", "舒适", "DPI", "显示比例"),
        describeEffect = { raw ->
            val label = AppUiScalePreset.entries.firstOrNull { it.name == raw }?.label ?: raw
            "将界面整体缩放比例调整为「$label」"
        },
        readRaw = { ctx -> SettingsManager.getAppUiScalePreset(ctx).first().name },
        writeRaw = { ctx, raw ->
            SettingsManager.setAppUiScalePreset(ctx, AppUiScalePreset.entries.first { it.name == raw })
        },
    ),
    NativeSettingControl(
        settingId = "appearance.effective_liquid_glass_enabled",
        title = "液态玻璃",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.BooleanKind(),
        legacyIds = listOf("legacy.039", "appearance.liquid_glass_enabled"),
        keywords = listOf("液态玻璃", "玻璃效果", "光学材质", "Liquid Glass"),
        coupledSettingIds = listOf("animation.header_blur_enabled", "animation.bottom_bar_blur_enabled"),
        minSdkInt = Build.VERSION_CODES.TIRAMISU,
        describeEffect = boolEffect("在 Android 13+ 上叠加液态玻璃光学材质与专属交互动效", "关闭液态玻璃材质，恢复原生背景表面"),
        coupledHint = { targetRaw, coupledBefore ->
            if (targetRaw == "true" && (coupledBefore["animation.header_blur_enabled"] == "true" || coupledBefore["animation.bottom_bar_blur_enabled"] == "true")) {
                "开启液态玻璃会同时关闭「顶部栏磨砂」与「底栏磨砂」以避免双重模糊叠加。"
            } else {
                null
            }
        },
        expectedCoupledPostValues = { targetRaw, coupledBefore ->
            if (targetRaw == "true") {
                mapOf(
                    "animation.header_blur_enabled" to "false",
                    "animation.bottom_bar_blur_enabled" to "false",
                )
            } else {
                coupledBefore
            }
        },
        readRaw = { ctx -> SettingsManager.getAndroidNativeLiquidGlassEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setAndroidNativeLiquidGlassEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "animation.header_blur_enabled",
        title = "顶部栏磨砂",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("顶栏磨砂", "顶部毛玻璃", "顶部模糊"),
        describeEffect = boolEffect("开启顶部栏实时磨砂模糊效果", "关闭顶部栏磨砂模糊，降低渲染开销"),
        readRaw = { ctx -> SettingsManager.getHeaderBlurEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setHeaderBlurEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "animation.bottom_bar_blur_enabled",
        title = "底栏磨砂",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("底栏磨砂", "底部毛玻璃", "底栏模糊"),
        describeEffect = boolEffect("开启底部导航栏实时磨砂模糊效果", "关闭底栏磨砂模糊，降低渲染开销"),
        readRaw = { ctx -> SettingsManager.getBottomBarBlurEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setBottomBarBlurEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "animation.blur_intensity",
        title = "模糊强度",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("THIN", "轻柔磨砂", listOf("thin", "轻", "轻柔", "低")),
                NativeSettingOption("THICK", "浓郁磨砂", listOf("thick", "重", "浓郁", "高")),
                NativeSettingOption("APPLE_DOCK", "果味 Dock", listOf("apple_dock", "apple", "dock", "果味")),
            )
        ),
        keywords = listOf("模糊强度", "磨砂强度", "毛玻璃强度"),
        describeEffect = { raw -> "调整顶栏与底栏磨砂效果的模糊强度（$raw）" },
        readRaw = { ctx -> SettingsManager.getBlurIntensity(ctx).first().name },
        writeRaw = { ctx, raw ->
            SettingsManager.setBlurIntensity(ctx, BlurIntensity.entries.first { it.name == raw })
        },
    ),
)

private fun buildNavigationAndHomeControls(): List<NativeSettingControl> = listOf(
    NativeSettingControl(
        settingId = "navigation.is_bottom_bar_floating",
        title = "悬浮底栏",
        category = SettingsRootCategory.NAVIGATION_INTERACTION,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("悬浮底栏", "贴底底栏", "底栏样式", "Dock"),
        describeEffect = boolEffect("底栏以圆角胶囊形式悬浮显示", "底栏贴合屏幕底部常规显示"),
        readRaw = { ctx -> SettingsManager.getBottomBarFloating(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setBottomBarFloating(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "navigation.bottom_bar_label_mode",
        title = "底栏标签样式",
        category = SettingsRootCategory.NAVIGATION_INTERACTION,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("0", "图标与文字", listOf("icon_and_text", "both", "图文", "图标+文字")),
                NativeSettingOption("1", "仅图标", listOf("icon_only", "icon", "纯图标")),
                NativeSettingOption("2", "仅文字", listOf("text_only", "text", "纯文字")),
            )
        ),
        legacyIds = listOf("legacy.057"),
        keywords = listOf("底栏文字", "仅图标", "仅文字", "底栏标签"),
        describeEffect = { raw ->
            when (raw) {
                "1" -> "底栏只显示图标，界面更简洁"
                "2" -> "底栏只显示文字标签"
                else -> "底栏同时显示图标与文字"
            }
        },
        readRaw = { ctx -> SettingsManager.getBottomBarLabelMode(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setBottomBarLabelMode(ctx, raw.toInt()) },
    ),
    NativeSettingControl(
        settingId = "navigation.bottom_bar_search_enabled",
        title = "底栏搜索入口",
        category = SettingsRootCategory.NAVIGATION_INTERACTION,
        valueKind = NativeSettingValueKind.BooleanKind(),
        legacyIds = listOf("legacy.056"),
        keywords = listOf("底栏搜索", "悬浮搜索", "搜索按钮"),
        describeEffect = boolEffect("在底部导航栏旁显示快捷搜索按钮", "隐藏底栏搜索按钮"),
        readRaw = { ctx -> SettingsManager.getBottomBarSearchEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setBottomBarSearchEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "navigation.hide_top_tabs",
        title = "隐藏首页顶部标签",
        category = SettingsRootCategory.NAVIGATION_INTERACTION,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("隐藏顶栏标签", "顶部标签", "精简首页"),
        describeEffect = boolEffect("隐藏首页顶部频道切换标签栏", "显示首页顶部频道切换标签栏"),
        readRaw = { ctx -> SettingsManager.getHideTopTabs(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setHideTopTabs(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "appearance.is_header_collapse_enabled",
        title = "首页顶栏随滚动收起",
        category = SettingsRootCategory.NAVIGATION_INTERACTION,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("顶栏收起", "滚动隐藏顶栏", "首页顶栏"),
        describeEffect = boolEffect("下滑浏览首页时自动收起顶部栏以增大视野", "首页顶部栏保持固定显示"),
        readRaw = { ctx -> SettingsManager.getHeaderCollapseEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setHeaderCollapseEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "navigation.tablet_use_sidebar",
        title = "平板侧边导航栏",
        category = SettingsRootCategory.NAVIGATION_INTERACTION,
        valueKind = NativeSettingValueKind.BooleanKind(),
        legacyIds = listOf("legacy.060"),
        keywords = listOf("侧边栏", "平板导航", "大屏侧栏"),
        describeEffect = boolEffect("在平板和大屏设备上使用左侧导航栏", "在平板和大屏设备上改用底部导航栏"),
        readRaw = { ctx -> SettingsManager.getTabletUseSidebar(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setTabletUseSidebar(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "content.focus_viewing_hide_stats",
        title = "专注观赏（隐藏互动数字）",
        category = SettingsRootCategory.HOME_RECOMMENDATION,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("专注观赏", "隐藏播放量", "隐藏点赞数", "无数字焦虑"),
        describeEffect = boolEffect("隐藏视频卡片与详情页的播放量、点赞数等互动数字", "恢复显示播放量与点赞等互动数字"),
        readRaw = { ctx -> SettingsManager.getFocusViewingHideStatsEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setFocusViewingHideStatsEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "appearance.home_publish_time_visible",
        title = "首页卡片显示发布时间",
        category = SettingsRootCategory.HOME_RECOMMENDATION,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("发布时间", "首页卡片时间"),
        describeEffect = boolEffect("在首页视频卡片上显示投稿发布时间", "隐藏首页卡片发布时间，信息更紧凑"),
        readRaw = { ctx -> SettingsManager.getHomePublishTimeVisible(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setHomePublishTimeVisible(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "appearance.home_up_avatars_visible",
        title = "首页卡片显示 UP 主头像",
        category = SettingsRootCategory.HOME_RECOMMENDATION,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("UP主头像", "首页头像"),
        describeEffect = boolEffect("在首页视频卡片底部显示 UP 主头像", "隐藏首页视频卡片的 UP 主头像"),
        readRaw = { ctx -> SettingsManager.getHomeUpAvatarsVisible(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setHomeUpAvatarsVisible(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "appearance.home_hero_carousel_enabled",
        title = "首页顶部轮播图",
        category = SettingsRootCategory.HOME_RECOMMENDATION,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("轮播图", "首页Banner", "推荐轮播"),
        describeEffect = boolEffect("在首页推荐流顶部显示轮播 Banner", "隐藏首页顶部轮播图"),
        readRaw = { ctx -> SettingsManager.getHomeHeroCarouselEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setHomeHeroCarouselEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "appearance.compact_video_stats_on_cover",
        title = "封面紧凑统计信息",
        category = SettingsRootCategory.HOME_RECOMMENDATION,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("封面数据", "紧凑封面", "封面统计"),
        describeEffect = boolEffect("将播放量与时长以紧凑方式叠加在封面上", "恢复常规封面统计展示"),
        readRaw = { ctx -> SettingsManager.getCompactVideoStatsOnCover(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setCompactVideoStatsOnCover(ctx, raw == "true") },
    ),
)

private fun buildPlaybackControls(): List<NativeSettingControl> = listOf(
    NativeSettingControl(
        settingId = "playback.background_playback_enabled",
        title = "后台播放",
        category = SettingsRootCategory.PLAYBACK_QUALITY,
        valueKind = NativeSettingValueKind.BooleanKind(),
        legacyIds = listOf("legacy.049"),
        keywords = listOf("后台播放", "锁屏播放", "后台听音频"),
        coupledSettingIds = listOf("playback.stop_playback_on_exit"),
        describeEffect = boolEffect("切到后台或锁屏后继续播放音频", "切到后台或锁屏后不再继续后台播放"),
        coupledHint = { targetRaw, coupledBefore ->
            if (targetRaw == "true" && coupledBefore["playback.stop_playback_on_exit"] == "true") {
                "开启后台播放会同时关闭「离开播放页后停止」。"
            } else {
                null
            }
        },
        expectedCoupledPostValues = { targetRaw, coupledBefore ->
            if (targetRaw == "true") mapOf("playback.stop_playback_on_exit" to "false")
            else coupledBefore
        },
        readRaw = { ctx -> SettingsManager.getBackgroundPlaybackEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setBackgroundPlaybackEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.stop_playback_on_exit",
        title = "离开播放页后停止",
        category = SettingsRootCategory.PLAYBACK_QUALITY,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("退出停止播放", "离开停止"),
        describeEffect = boolEffect("返回或离开播放页时立即停止播放", "离开播放页时保留当前播放或进入小窗"),
        readRaw = { ctx -> SettingsManager.getStopPlaybackOnExit(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setStopPlaybackOnExit(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.mini_player_mode",
        title = "小窗与画中画模式",
        category = SettingsRootCategory.PLAYBACK_QUALITY,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("OFF", "关闭（默认）", listOf("off", "关闭", "默认", "无小窗")),
                NativeSettingOption("IN_APP_ONLY", "仅应用内小窗", listOf("in_app", "应用内小窗")),
                NativeSettingOption("SYSTEM_PIP", "仅系统画中画", listOf("pip", "画中画", "桌面画中画")),
                NativeSettingOption("IN_APP_AND_SYSTEM_PIP", "应用内小窗 + 画中画", listOf("both", "全部", "小窗和画中画")),
            )
        ),
        keywords = listOf("画中画", "PiP", "小窗", "悬浮窗"),
        describeEffect = { raw ->
            val mode = SettingsManager.MiniPlayerMode.entries.firstOrNull { it.name == raw }
            mode?.description ?: "修改离开播放页后的小窗/画中画行为"
        },
        readRaw = { ctx -> SettingsManager.getMiniPlayerMode(ctx).first().name },
        writeRaw = { ctx, raw ->
            SettingsManager.setMiniPlayerMode(ctx, SettingsManager.MiniPlayerMode.entries.first { it.name == raw })
        },
    ),
    NativeSettingControl(
        settingId = "playback.auto_play_enabled",
        title = "分 P 和合集续播",
        category = SettingsRootCategory.PLAYBACK_QUALITY,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("自动连播", "续播", "分P连播", "合集连播"),
        describeEffect = boolEffect("播完当前分 P 或合集后自动播放下一集", "播完当前视频后停止，不自动连播"),
        readRaw = { ctx -> SettingsManager.getAutoPlay(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setAutoPlay(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.click_to_play_enabled",
        title = "进入视频自动播放",
        category = SettingsRootCategory.PLAYBACK_QUALITY,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("自动播放", "点开视频自动播"),
        describeEffect = boolEffect("打开视频详情页后自动开始播放", "打开视频详情页后保持暂停，需手动点击播放"),
        readRaw = { ctx -> SettingsManager.getClickToPlay(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setClickToPlay(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.auto_highest_quality_enabled",
        title = "自动最高画质",
        category = SettingsRootCategory.PLAYBACK_QUALITY,
        valueKind = NativeSettingValueKind.BooleanKind(),
        legacyIds = listOf("legacy.053"),
        keywords = listOf("最高画质", "清晰度", "4K", "1080P"),
        describeEffect = boolEffect("自动选择当前账号可用的最高清晰度", "按默认画质设置播放，不再强制最高画质"),
        readRaw = { ctx -> SettingsManager.getAutoHighestQuality(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setAutoHighestQuality(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.data_saver_mode",
        title = "省流量模式",
        category = SettingsRootCategory.PLAYBACK_QUALITY,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("OFF", "关闭", listOf("off", "关闭", "不省流")),
                NativeSettingOption("MOBILE_ONLY", "仅移动数据", listOf("mobile", "仅流量", "仅移动网络")),
                NativeSettingOption("ALWAYS", "始终开启", listOf("always", "始终", "全天省流")),
            )
        ),
        legacyIds = listOf("legacy.054"),
        keywords = listOf("省流量", "流量", "节省流量", "省电"),
        describeEffect = { raw ->
            val mode = SettingsManager.DataSaverMode.entries.firstOrNull { it.name == raw }
            mode?.description ?: "调整视频与封面流量节省策略"
        },
        readRaw = { ctx -> SettingsManager.getDataSaverMode(ctx).first().name },
        writeRaw = { ctx, raw ->
            SettingsManager.setDataSaverMode(ctx, SettingsManager.DataSaverMode.entries.first { it.name == raw })
        },
    ),
    NativeSettingControl(
        settingId = "playback.hw_decode",
        title = "优先硬件解码",
        category = SettingsRootCategory.VIDEO_DECODER,
        valueKind = NativeSettingValueKind.BooleanKind(),
        legacyIds = listOf("legacy.047"),
        keywords = listOf("硬解", "硬件解码", "软解", "软件解码", "发热", "省电"),
        describeEffect = boolEffect("优先使用硬件解码播放视频，降低发热和耗电", "改用软件解码优先，兼容部分异常片源"),
        readRaw = { ctx -> SettingsManager.getHwDecode(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setHwDecode(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.loudness_normalization_enabled",
        title = "响度均衡",
        category = SettingsRootCategory.PLAYBACK_QUALITY,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("响度均衡", "音量均衡", "忽大忽小"),
        describeEffect = boolEffect("自动平衡不同视频之间的音量差异", "关闭响度均衡，按视频原始音量输出"),
        readRaw = { ctx -> SettingsManager.getLoudnessNormalizationEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setLoudnessNormalizationEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.sleep_timer_fade_out_enabled",
        title = "定时结束前渐弱淡出",
        category = SettingsRootCategory.PLAYBACK_QUALITY,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("渐弱淡出", "定时关闭", "助眠"),
        describeEffect = boolEffect("睡眠定时结束前平滑降低音量再暂停", "定时到达后直接暂停播放"),
        readRaw = { ctx -> SettingsManager.getSleepTimerFadeOutEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setSleepTimerFadeOutEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.remember_last_playback_speed",
        title = "记住上次倍速",
        category = SettingsRootCategory.PLAYBACK_QUALITY,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("记住倍速", "记忆倍速", "倍速记忆"),
        describeEffect = boolEffect("打开新视频时沿用上一次调整的播放速度", "每次打开视频恢复为默认倍速"),
        readRaw = { ctx -> SettingsManager.getRememberLastPlaybackSpeed(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setRememberLastPlaybackSpeed(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.default_playback_speed",
        title = "默认播放倍速",
        category = SettingsRootCategory.PLAYBACK_QUALITY,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("0.5", "0.5x", listOf("0.5x", "0.5倍")),
                NativeSettingOption("0.75", "0.75x", listOf("0.75x", "0.75倍")),
                NativeSettingOption("1.0", "1.0x（原速）", listOf("1", "1.0x", "原速", "正常", "1倍")),
                NativeSettingOption("1.25", "1.25x", listOf("1.25x", "1.25倍")),
                NativeSettingOption("1.5", "1.5x", listOf("1.5x", "1.5倍")),
                NativeSettingOption("2.0", "2.0x", listOf("2", "2.0x", "2倍", "两倍速")),
            )
        ),
        keywords = listOf("默认倍速", "播放速度", "倍速"),
        describeEffect = { raw -> "将视频默认起播速度设置为 ${raw}x" },
        readRaw = { ctx -> normalizeSpeedRaw(SettingsManager.getDefaultPlaybackSpeed(ctx).first()) },
        writeRaw = { ctx, raw -> SettingsManager.setDefaultPlaybackSpeed(ctx, raw.toFloat()) },
    ),
    NativeSettingControl(
        settingId = "playback.audio_focus_enabled",
        title = "播放时暂停其他应用声音",
        category = SettingsRootCategory.PLAYBACK_QUALITY,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("音频焦点", "混音", "同播", "暂停音乐"),
        describeEffect = boolEffect("播放视频时请求音频焦点并暂停其他媒体声音", "允许与其他应用同时发声"),
        readRaw = { ctx -> SettingsManager.getAudioFocusEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setAudioFocusEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.resilient_video_buffer",
        title = "抗波动缓冲",
        category = SettingsRootCategory.PLAYBACK_QUALITY,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("抗波动缓冲", "卡顿", "弱网缓冲", "海外播放"),
        describeEffect = boolEffect("增大播放缓冲容忍度以减少弱网与高延迟卡顿", "使用标准缓冲策略，起播更快"),
        readRaw = { ctx -> SettingsManager.getResilientVideoBuffer(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setResilientVideoBuffer(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.subtitle_auto_preference",
        title = "自动启用字幕",
        category = SettingsRootCategory.PLAYBACK_QUALITY,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("OFF", "关闭", listOf("off", "关闭")),
                NativeSettingOption("ON", "总是开启", listOf("on", "开启", "总是")),
                NativeSettingOption("WITHOUT_AI", "仅非 AI 字幕", listOf("without_ai", "非AI", "人工字幕")),
                NativeSettingOption("AUTO", "静音时自动启用", listOf("auto", "自动")),
                NativeSettingOption("CHINESE_ONLY", "仅中文字幕", listOf("chinese_only", "中文", "仅中文")),
            )
        ),
        keywords = listOf("自动字幕", "CC字幕", "中文字幕", "AI字幕"),
        describeEffect = { raw ->
            when (raw) {
                "OFF" -> "默认不自动开启字幕"
                "ON" -> "有可用字幕时自动开启"
                "WITHOUT_AI" -> "仅自动启用人工/非 AI 字幕"
                "CHINESE_ONLY" -> "仅自动启用中文字幕（含 AI 中文）"
                else -> "根据静音等条件自动决定是否开启字幕"
            }
        },
        readRaw = { ctx -> SettingsManager.getSubtitleAutoPreference(ctx).first().name },
        writeRaw = { ctx, raw ->
            SettingsManager.setSubtitleAutoPreference(ctx, SubtitleAutoPreference.entries.first { it.name == raw })
        },
    ),
    NativeSettingControl(
        settingId = "playback.auto_skip_op_ed",
        title = "自动跳过片头片尾",
        category = SettingsRootCategory.PLAYBACK_QUALITY,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("跳过片头", "跳过片尾", "OP", "ED"),
        describeEffect = boolEffect("识别片头片尾区间时自动跳过", "关闭自动跳过片头片尾"),
        readRaw = { ctx -> SettingsManager.getAutoSkipOpEd(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setAutoSkipOpEd(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.sponsor_block_enabled",
        title = "空降助手（跳过恰饭/广告片段）",
        category = SettingsRootCategory.PLAYBACK_QUALITY,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("空降助手", "SponsorBlock", "恰饭", "广告跳过"),
        describeEffect = boolEffect("启用空降助手标记与跳过赞助、互动提醒等片段", "关闭空降助手"),
        readRaw = { ctx -> SettingsManager.getSponsorBlockEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setSponsorBlockEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.sponsor_block_auto_skip",
        title = "空降助手自动跳过",
        category = SettingsRootCategory.PLAYBACK_QUALITY,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("空降自动跳过", "自动空降"),
        describeEffect = boolEffect("播放到空降片段时无需点击自动跳过", "播放到空降片段时仅提示不自动跳转"),
        readRaw = { ctx -> SettingsManager.getSponsorBlockAutoSkip(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setSponsorBlockAutoSkip(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.show_detail_related_videos",
        title = "视频详情页显示相关推荐",
        category = SettingsRootCategory.PLAYBACK_QUALITY,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("相关推荐", "视频下方推荐", "详情推荐"),
        describeEffect = boolEffect("在视频详情页下方显示相关视频推荐列表", "隐藏视频详情页下方相关推荐"),
        readRaw = { ctx -> SettingsManager.getShowDetailRelatedVideos(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setShowDetailRelatedVideos(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.resume_playback_prompt_enabled",
        title = "继续播放进度提示",
        category = SettingsRootCategory.PLAYBACK_QUALITY,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("继续播放", "断点续播", "上次看到"),
        describeEffect = boolEffect("打开看过的视频时提示或恢复上次观看进度", "不再显示上次观看进度提示"),
        readRaw = { ctx -> SettingsManager.getResumePlaybackPromptEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setResumePlaybackPromptEnabled(ctx, raw == "true") },
    ),
)

private fun buildGestureAnimationAndCommentControls(): List<NativeSettingControl> = listOf(
    NativeSettingControl(
        settingId = "playback.auto_rotate_enabled",
        title = "自动横竖屏旋转",
        category = SettingsRootCategory.FULLSCREEN_GESTURE,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("自动旋转", "自动横屏", "重力感应"),
        describeEffect = boolEffect("跟随设备方向自动旋转播放页/进退全屏", "关闭自动横竖屏，需手动切换全屏"),
        readRaw = { ctx -> SettingsManager.getAutoRotateEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setAutoRotateEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.double_tap_like",
        title = "双击点赞",
        category = SettingsRootCategory.COMMENTS_CONTENT,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("双击点赞", "双击屏幕"),
        describeEffect = boolEffect("双击视频画面即可点赞", "关闭双击画面点赞"),
        readRaw = { ctx -> SettingsManager.getDoubleTapLike(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setDoubleTapLike(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.double_tap_seek_enabled",
        title = "双击快进/快退",
        category = SettingsRootCategory.FULLSCREEN_GESTURE,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("双击快进", "双击后退", "双击跳转"),
        describeEffect = boolEffect("双击画面左右两侧快进或快退", "关闭双击左右快进快退手势"),
        readRaw = { ctx -> SettingsManager.getDoubleTapSeekEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setDoubleTapSeekEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.slide_volume_brightness_enabled",
        title = "滑动调节亮度与音量",
        category = SettingsRootCategory.FULLSCREEN_GESTURE,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("滑动调亮度", "滑动调音量", "亮度手势", "音量手势"),
        describeEffect = boolEffect("上下滑动画面左右两侧调节亮度与音量", "关闭播放器滑动调节亮度与音量手势"),
        readRaw = { ctx -> SettingsManager.getSlideVolumeBrightnessEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setSlideVolumeBrightnessEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.two_finger_vertical_speed_enabled",
        title = "双指上下调速",
        category = SettingsRootCategory.PLAYBACK_QUALITY,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("双指调速", "双指上下调速"),
        coupledSettingIds = listOf("playback.two_finger_horizontal_speed_enabled"),
        describeEffect = boolEffect("播放时双指上下滑动调节播放倍速", "关闭双指上下滑动调速"),
        coupledHint = { targetRaw, coupledBefore ->
            if (targetRaw == "true" && coupledBefore["playback.two_finger_horizontal_speed_enabled"] == "true") {
                "开启双指上下调速会同时关闭互斥的「双指左右调速」。"
            } else {
                null
            }
        },
        expectedCoupledPostValues = { targetRaw, coupledBefore ->
            if (targetRaw == "true") mapOf("playback.two_finger_horizontal_speed_enabled" to "false")
            else coupledBefore
        },
        readRaw = { ctx -> SettingsManager.getTwoFingerVerticalSpeedEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setTwoFingerVerticalSpeedEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.two_finger_horizontal_speed_enabled",
        title = "双指左右调速",
        category = SettingsRootCategory.PLAYBACK_QUALITY,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("双指调速", "双指左右调速"),
        coupledSettingIds = listOf("playback.two_finger_vertical_speed_enabled"),
        describeEffect = boolEffect("播放时双指左右滑动调节播放倍速", "关闭双指左右滑动调速"),
        coupledHint = { targetRaw, coupledBefore ->
            if (targetRaw == "true" && coupledBefore["playback.two_finger_vertical_speed_enabled"] == "true") {
                "开启双指左右调速会同时关闭互斥的「双指上下调速」。"
            } else {
                null
            }
        },
        expectedCoupledPostValues = { targetRaw, coupledBefore ->
            if (targetRaw == "true") mapOf("playback.two_finger_vertical_speed_enabled" to "false")
            else coupledBefore
        },
        readRaw = { ctx -> SettingsManager.getTwoFingerHorizontalSpeedEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setTwoFingerHorizontalSpeedEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "animation.haptic_feedback_enabled",
        title = "触感反馈（振动）",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("触感反馈", "震动", "振动", "Haptic"),
        describeEffect = boolEffect("开启全局交互触感振动反馈", "关闭全局交互触感振动反馈"),
        readRaw = { ctx -> SettingsManager.getHapticFeedbackEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setHapticFeedbackEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "animation.card_animation_enabled",
        title = "列表卡片进场动画",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("卡片动画", "进场动画", "流畅", "减少动画"),
        describeEffect = boolEffect("开启视频列表卡片滚动进场动画", "关闭卡片进场动画，滚动更省电顺滑"),
        readRaw = { ctx -> SettingsManager.getCardAnimationEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setCardAnimationEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "animation.card_transition_enabled",
        title = "一镜到底动画",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("一镜到底", "卡片展开", "卡片过渡", "共享元素", "容器动画", "转场动画"),
        describeEffect = boolEffect("点击视频卡片时播放一镜到底共享容器展开与返回过渡动画", "关闭一镜到底过渡动画，改用简洁页面切换"),
        readRaw = { ctx -> SettingsManager.getCardTransitionEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setCardTransitionEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.comment_ip_location_enabled",
        title = "评论显示 IP 归属地",
        category = SettingsRootCategory.COMMENTS_CONTENT,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("IP归属地", "评论IP", "属地"),
        describeEffect = boolEffect("在评论条目中显示发布者 IP 归属地", "隐藏评论区的 IP 归属地信息"),
        readRaw = { ctx -> SettingsManager.getCommentIpLocationEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setCommentIpLocationEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.detailed_comment_time_enabled",
        title = "显示完整评论时间",
        category = SettingsRootCategory.COMMENTS_CONTENT,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("完整评论时间", "评论日期"),
        describeEffect = boolEffect("评论区显示精确日期时间而非相对时间", "恢复简洁的相对评论时间显示"),
        readRaw = { ctx -> SettingsManager.getDetailedCommentTimeEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setDetailedCommentTimeEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.video_info_default_expanded",
        title = "默认展开视频简介",
        category = SettingsRootCategory.COMMENTS_CONTENT,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("展开简介", "视频简介"),
        describeEffect = boolEffect("打开视频详情页时默认展开完整简介", "默认折叠视频简介以节省首屏空间"),
        readRaw = { ctx -> SettingsManager.getVideoInfoDefaultExpanded(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setVideoInfoDefaultExpanded(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.video_ai_summary_entry_enabled",
        title = "显示视频 AI 总结入口",
        category = SettingsRootCategory.COMMENTS_CONTENT,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("AI总结", "官方总结", "视频总结"),
        describeEffect = boolEffect("在视频详情页显示官方 AI 总结入口", "隐藏视频详情页官方 AI 总结入口"),
        readRaw = { ctx -> SettingsManager.getVideoAiSummaryEntryEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setVideoAiSummaryEntryEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.video_note_enabled",
        title = "显示视频笔记",
        category = SettingsRootCategory.COMMENTS_CONTENT,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("视频笔记", "笔记入口"),
        describeEffect = boolEffect("在视频详情页显示视频笔记功能", "隐藏视频详情页笔记区域"),
        readRaw = { ctx -> SettingsManager.getVideoNoteEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setVideoNoteEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "playback.danmaku_tap_interaction_enabled",
        title = "点击弹幕快捷操作",
        category = SettingsRootCategory.COMMENTS_CONTENT,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("点击弹幕", "弹幕交互", "防误触弹幕"),
        describeEffect = boolEffect("允许点按单条弹幕进行点赞、复制或屏蔽", "关闭点击弹幕弹窗，防止播放时误触"),
        readRaw = { ctx -> SettingsManager.getDanmakuTapInteractionEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setDanmakuTapInteractionEnabled(ctx, raw == "true") },
    ),
)

internal fun normalizeSpeedRaw(speed: Float): String = when {
    speed <= 0.625f -> "0.5"
    speed <= 0.875f -> "0.75"
    speed <= 1.125f -> "1.0"
    speed <= 1.375f -> "1.25"
    speed <= 1.75f -> "1.5"
    else -> "2.0"
}

private fun mapShareSectionToRootCategory(section: SettingsShareSection): SettingsRootCategory =
    when (section) {
        SettingsShareSection.APPEARANCE -> SettingsRootCategory.APPEARANCE_THEME
        SettingsShareSection.PLAYBACK -> SettingsRootCategory.PLAYBACK_QUALITY
        SettingsShareSection.GESTURE -> SettingsRootCategory.ANIMATION_HAPTICS
        SettingsShareSection.DANMAKU -> SettingsRootCategory.COMMENTS_CONTENT
        SettingsShareSection.NAVIGATION -> SettingsRootCategory.NAVIGATION_INTERACTION
    }

private fun buildAutoDiscoveredShareableControls(
    explicitControls: List<NativeSettingControl>,
): List<NativeSettingControl> {
    val explicitIds = hashSetOf<String>()
    val explicitSuffixes = hashSetOf<String>()
    for (control in explicitControls) {
        explicitIds += control.settingId
        explicitSuffixes += control.settingId.substringAfterLast('.')
        for (legacy in control.legacyIds) {
            explicitIds += legacy
        }
    }

    val searchBySuffix = linkedMapOf<String, SettingsSearchResult>()
    for (entry in listSettingsSearchCatalog(includeFoldableUnfoldSettings = true)) {
        val id = entry.settingId
        if (id.startsWith("legacy.") || isSensitiveSettingId(id)) continue
        val suffix = id.substringAfterLast('.')
        if (suffix.isNotBlank()) {
            searchBySuffix.putIfAbsent(suffix, entry)
        }
    }

    val boolKind = NativeSettingValueKind.BooleanKind()
    val discovered = mutableListOf<NativeSettingControl>()
    val seenIds = hashSetOf<String>()
    for (shareable in SettingsShareRegistry.listAutoWritableBooleanSettings()) {
        val storageKey = shareable.storageKey
        if (isSensitiveSettingId(storageKey) || storageKey in explicitSuffixes) continue
        val matched = searchBySuffix[storageKey] ?: continue
        if (matched.settingId in explicitIds || !seenIds.add(matched.settingId)) continue
        if (isSensitiveSettingId(matched.settingId)) continue

        val category = canonicalSettingsRootCategory(
            matched.page
                ?: resolveSettingsRootCategoryForSearchTarget(matched.target)
                ?: mapShareSectionToRootCategory(shareable.section),
        )
        val dirItem = settingsItemById(matched.settingId)
        val keywords = buildList {
            dirItem?.aliases?.let(::addAll)
            if (matched.subtitle.isNotBlank()) add(matched.subtitle)
            add(storageKey)
        }.distinct()
        val requiresAndroid13 =
            storageKey.contains("liquid_glass") || storageKey.contains("liquid_controls")

        discovered += NativeSettingControl(
            settingId = matched.settingId,
            title = matched.title,
            category = category,
            valueKind = boolKind,
            keywords = keywords,
            minSdkInt = if (requiresAndroid13) Build.VERSION_CODES.TIRAMISU else null,
            describeEffect = boolEffect("开启「${matched.title}」", "关闭「${matched.title}」"),
            readRaw = { ctx ->
                val stored = SettingsShareRegistry.readStoredBooleanSetting(ctx, storageKey)
                if (stored != null) {
                    stored.toString()
                } else {
                    val observed = dirItem?.observeValue?.let { observer ->
                        runCatching { observer(ctx).firstOrNull().orEmpty() }.getOrDefault("")
                    }.orEmpty()
                    boolKind.normalizeValue(observed)?.first ?: "false"
                }
            },
            writeRaw = { ctx, raw ->
                SettingsShareRegistry.writeBooleanSetting(ctx, storageKey, raw == "true")
            },
        )
    }
    return discovered
}

internal object NativeSettingsAssistantRegistry {
    internal val explicitControls: List<NativeSettingControl> by lazy {
        buildAppearanceControls() +
            buildNavigationAndHomeControls() +
            buildPlaybackControls() +
            buildGestureAnimationAndCommentControls() +
            buildMotionAndAppParamControls()
    }

    internal val autoDiscoveredControls: List<NativeSettingControl> by lazy {
        buildAutoDiscoveredShareableControls(explicitControls)
    }

    val allControls: List<NativeSettingControl> by lazy {
        explicitControls + autoDiscoveredControls
    }

    private val byCanonicalId: Map<String, NativeSettingControl> by lazy {
        allControls.associateBy { it.settingId }
    }

    private val byAnyId: Map<String, NativeSettingControl> by lazy {
        buildMap {
            for (control in allControls) {
                put(control.settingId, control)
                for (legacy in control.legacyIds) {
                    put(legacy, control)
                }
            }
        }
    }

    fun findControl(settingId: String): NativeSettingControl? =
        byAnyId[settingId.trim()]

    fun canonicalControl(settingId: String): NativeSettingControl? =
        byCanonicalId[settingId.trim()]

    fun listByCategory(category: SettingsRootCategory?): List<NativeSettingControl> =
        if (category == null) allControls else allControls.filter { it.category == category }

    fun searchControls(query: String, limit: Int = 10): List<NativeSettingControl> {
        val tokens = query.trim().lowercase(Locale.ROOT)
            .split(Regex("[\\s,，、；;]+"))
            .filter { it.length >= 2 }
        val normalized = query.trim().lowercase(Locale.ROOT)
        if (normalized.isEmpty()) return allControls.take(limit)
        return allControls.mapNotNull { control ->
            val haystack = buildString {
                append(control.settingId).append(' ')
                append(control.title).append(' ')
                append(control.category.title).append(' ')
                append(control.keywords.joinToString(" "))
            }.lowercase(Locale.ROOT)
            val score = when {
                control.settingId.equals(normalized, ignoreCase = true) -> 100
                control.title.lowercase(Locale.ROOT) == normalized -> 90
                control.title.lowercase(Locale.ROOT).contains(normalized) -> 70
                haystack.contains(normalized) -> 50
                tokens.isNotEmpty() -> tokens.count { haystack.contains(it) } * 20
                else -> 0
            }
            if (score > 0) score to control else null
        }.sortedByDescending { it.first }
            .map { it.second }
            .take(limit)
    }
}

internal fun resolveSettingsCategoryFilter(rawCategory: String?): SettingsRootCategory? {
    val q = rawCategory?.trim()?.lowercase(Locale.ROOT).orEmpty()
    if (q.isEmpty() || q == "all" || q == "全部") return null
    return when {
        q.contains("appearance") || q.contains("theme") || q.contains("外观") || q.contains("主题") ->
            SettingsRootCategory.APPEARANCE_THEME
        q.contains("home") || q.contains("recommend") || q.contains("首页") || q.contains("推荐") ->
            SettingsRootCategory.HOME_RECOMMENDATION
        q.contains("nav") || q.contains("dock") || q.contains("导航") || q.contains("底栏") || q.contains("标签") ->
            SettingsRootCategory.NAVIGATION_INTERACTION
        q.contains("decoder") || q.contains("解码") ->
            SettingsRootCategory.VIDEO_DECODER
        q.contains("play") || q.contains("quality") || q.contains("audio") || q.contains("播放") || q.contains("画质") ->
            SettingsRootCategory.PLAYBACK_QUALITY
        q.contains("gesture") || q.contains("fullscreen") || q.contains("手势") || q.contains("全屏") ->
            SettingsRootCategory.FULLSCREEN_GESTURE
        q.contains("comment") || q.contains("danmaku") || q.contains("评论") || q.contains("弹幕") || q.contains("内容") ->
            SettingsRootCategory.COMMENTS_CONTENT
        q.contains("anim") || q.contains("haptic") || q.contains("glass") || q.contains("动画") || q.contains("触感") || q.contains("玻璃") ->
            SettingsRootCategory.ANIMATION_HAPTICS
        q.contains("plugin") || q.contains("ext") || q.contains("插件") || q.contains("扩展") ->
            SettingsRootCategory.PLUGINS_EXTENSIONS
        q.contains("privacy") || q.contains("perm") || q.contains("隐私") || q.contains("权限") ->
            SettingsRootCategory.PRIVACY_PERMISSION
        q.contains("system") || q.contains("about") || q.contains("diag") || q.contains("系统") || q.contains("关于") ->
            SettingsRootCategory.SYSTEM_ABOUT
        else -> SettingsRootCategory.entries.firstOrNull {
            it.name.equals(q, ignoreCase = true) || it.title.lowercase(Locale.ROOT).contains(q)
        }
    }
}

/**
 * 原生设置变更单条目：承载修改前后值、联动副作用与只读快照。
 */
internal data class AssistantSettingChangeItem(
    val settingId: String,
    val title: String,
    val categoryTitle: String,
    val currentRawValue: String,
    val currentDisplayValue: String,
    val targetRawValue: String,
    val targetDisplayValue: String,
    val effectDescription: String,
    val coupledHint: String? = null,
    val coupledExpectedValues: Map<String, String> = emptyMap(),
    val coupledRestoreValues: Map<String, String> = emptyMap(),
    val expectedCoupledPostValues: Map<String, String> = emptyMap(),
    val alreadyAtTarget: Boolean = false,
    val unavailableReason: String? = null,
    val reason: String = "",
    val writeOrder: Int = 0,
)

/**
 * 原生设置变更计划（支持单项与多项批量修改），可绑定宿主一次性确认票据并支持完整撤销。
 */
internal data class AssistantChangePlan(
    val planId: String,
    val items: List<AssistantSettingChangeItem>,
    val summary: String = "",
    val isUndo: Boolean = false,
    val title: String = "",
    val recommended: Boolean = false,
) {
    val actionableItems: List<AssistantSettingChangeItem>
        get() = items.filter { !it.alreadyAtTarget && it.unavailableReason == null }

    val hasActionableChanges: Boolean
        get() = actionableItems.isNotEmpty()
}

internal sealed interface AssistantBatchApplyResult {
    data class Applied(
        val appliedPlan: AssistantChangePlan,
        val undoPlan: AssistantChangePlan,
        val appliedCount: Int,
    ) : AssistantBatchApplyResult

    data class Stale(val settingTitle: String) : AssistantBatchApplyResult
    data class ReadbackMismatch(val settingTitle: String) : AssistantBatchApplyResult
    data object NothingToApply : AssistantBatchApplyResult
    data object Cancelled : AssistantBatchApplyResult
}

internal suspend fun buildAssistantSettingChangeItem(
    control: NativeSettingControl,
    requestedRawValue: String,
    reason: String = "",
    sdkInt: Int = Build.VERSION.SDK_INT,
    readRawById: suspend (String) -> String,
): AssistantSettingChangeItem? {
    val normalized = control.valueKind.normalizeValue(requestedRawValue) ?: return null
    val (targetRaw, targetLabel) = normalized
    val currentRaw = readRawById(control.settingId)
    val currentLabel = control.valueKind.displayLabel(currentRaw)
    val blockedBySdk = control.minSdkInt != null &&
        sdkInt < control.minSdkInt &&
        (control.valueKind !is NativeSettingValueKind.BooleanKind || targetRaw == "true")
    val unavailableReason = if (blockedBySdk) {
        val androidLabel = when (control.minSdkInt) {
            Build.VERSION_CODES.R -> "Android 11"
            Build.VERSION_CODES.TIRAMISU -> "Android 13"
            else -> "API ${control.minSdkInt}"
        }
        "需要 $androidLabel（API ${control.minSdkInt}）及以上系统"
    } else {
        null
    }
    val coupledBefore = linkedMapOf<String, String>()
    for (coupledId in control.coupledSettingIds) {
        coupledBefore[coupledId] = readRawById(coupledId)
    }
    val expectedPost = control.expectedCoupledPostValues(targetRaw, coupledBefore)
    val restoreOnUndo = coupledBefore.filter { (k, beforeVal) ->
        expectedPost[k] != null && expectedPost[k] != beforeVal
    }
    return AssistantSettingChangeItem(
        settingId = control.settingId,
        title = control.title,
        categoryTitle = control.category.title,
        currentRawValue = currentRaw,
        currentDisplayValue = currentLabel,
        targetRawValue = targetRaw,
        targetDisplayValue = targetLabel,
        effectDescription = control.describeEffect(targetRaw),
        coupledHint = control.coupledHint(targetRaw, coupledBefore),
        coupledExpectedValues = coupledBefore,
        coupledRestoreValues = restoreOnUndo,
        expectedCoupledPostValues = expectedPost,
        alreadyAtTarget = currentRaw == targetRaw,
        unavailableReason = unavailableReason,
        reason = reason.trim().take(120),
        writeOrder = control.writeOrder,
    )
}

internal fun AssistantChangePlan.toUndoPlan(
    newPlanId: String,
    finalRawBySetting: Map<String, String> = emptyMap(),
): AssistantChangePlan {
    val reversedItems = actionableItems.asReversed().map { item ->
        val control = NativeSettingsAssistantRegistry.findControl(item.settingId)
        val postRaw = finalRawBySetting[item.settingId] ?: item.targetRawValue
        val postDisplay = control?.valueKind?.displayLabel(postRaw) ?: item.targetDisplayValue
        val postCoupledExpected = item.expectedCoupledPostValues.mapValues { (k, v) ->
            finalRawBySetting[k] ?: v
        }
        AssistantSettingChangeItem(
            settingId = item.settingId,
            title = item.title,
            categoryTitle = item.categoryTitle,
            currentRawValue = postRaw,
            currentDisplayValue = postDisplay,
            targetRawValue = item.currentRawValue,
            targetDisplayValue = item.currentDisplayValue,
            effectDescription = control?.describeEffect?.invoke(item.currentRawValue)
                ?: "恢复「${item.title}」为「${item.currentDisplayValue}」",
            coupledHint = if (item.coupledRestoreValues.isNotEmpty()) {
                "同时恢复受联动的关联设置。"
            } else {
                null
            },
            coupledExpectedValues = postCoupledExpected,
            coupledRestoreValues = item.coupledRestoreValues,
            expectedCoupledPostValues = item.coupledRestoreValues,
            alreadyAtTarget = false,
            unavailableReason = null,
            reason = "撤销上次 AI 设置修改",
            writeOrder = item.writeOrder,
        )
    }
    return AssistantChangePlan(
        planId = newPlanId,
        items = reversedItems,
        summary = if (title.isNotBlank()) "撤销「$title」的设置修改" else "撤销上次应用的多项设置修改",
        isUndo = true,
        title = if (title.isNotBlank()) "撤销：$title" else "",
    )
}

private val nativeSettingsBatchMutationMutex = Mutex()

internal suspend fun applyAssistantChangePlan(
    context: Context,
    plan: AssistantChangePlan,
    undoPlanId: String,
    isCurrent: () -> Boolean,
): AssistantBatchApplyResult = applyAssistantChangePlanWithAccessors(
    plan = plan,
    undoPlanId = undoPlanId,
    isCurrent = isCurrent,
    readRaw = { id ->
        val control = NativeSettingsAssistantRegistry.findControl(id)
            ?: error("Unknown native setting control: $id")
        control.readRaw(context)
    },
    writeRaw = { id, value ->
        val control = NativeSettingsAssistantRegistry.findControl(id)
            ?: error("Unknown native setting control: $id")
        control.writeRaw(context, value)
    },
)

/**
 * 写入层互斥批量比较、应用与回读验证：
 * 1. 先核对全部待写项与联动项的当前真实值，任意漂移立即返回 Stale 且零写入；
 * 2. 逐项通过真实拥有者写入（撤销时同时恢复联动项）；
 * 3. 全量回读校验每个主项及联动预期值，不一致明确报告 ReadbackMismatch。
 */
internal suspend fun applyAssistantChangePlanWithAccessors(
    plan: AssistantChangePlan,
    undoPlanId: String,
    isCurrent: () -> Boolean,
    readRaw: suspend (settingId: String) -> String,
    writeRaw: suspend (settingId: String, rawValue: String) -> Unit,
): AssistantBatchApplyResult = nativeSettingsBatchMutationMutex.withLock {
    if (!isCurrent()) return@withLock AssistantBatchApplyResult.Cancelled
    val actionable = plan.actionableItems
    if (actionable.isEmpty()) return@withLock AssistantBatchApplyResult.NothingToApply

    val ordered = if (plan.isUndo) {
        actionable.sortedByDescending { it.writeOrder }
    } else {
        actionable.sortedBy { it.writeOrder }
    }

    // 阶段 1：写入前全量漂移检查（主值 + 联动值），任一不一致则中止且零写入
    for (item in ordered) {
        if (!isCurrent()) return@withLock AssistantBatchApplyResult.Cancelled
        val latest = readRaw(item.settingId)
        if (latest != item.currentRawValue) {
            return@withLock AssistantBatchApplyResult.Stale(item.title)
        }
        for ((coupledId, expectedVal) in item.coupledExpectedValues) {
            val latestCoupled = readRaw(coupledId)
            if (latestCoupled != expectedVal) {
                return@withLock AssistantBatchApplyResult.Stale(item.title)
            }
        }
    }

    // 阶段 2：按优先级顺序执行写入；若为撤销且存在联动恢复项，一并恢复
    for (item in ordered) {
        if (!isCurrent()) return@withLock AssistantBatchApplyResult.Cancelled
        writeRaw(item.settingId, item.targetRawValue)
        if (plan.isUndo && item.coupledRestoreValues.isNotEmpty()) {
            for ((coupledId, restoreVal) in item.coupledRestoreValues) {
                if (!isCurrent()) return@withLock AssistantBatchApplyResult.Cancelled
                writeRaw(coupledId, restoreVal)
            }
        }
    }

    // 阶段 3：回读校验每个受影响设置（按实际写入序以最后一次期望为准，防止同批预设与子项覆盖误判）
    if (!isCurrent()) return@withLock AssistantBatchApplyResult.Cancelled
    val finalExpectedBySetting = linkedMapOf<String, Pair<String, String>>()
    for (item in ordered) {
        finalExpectedBySetting[item.settingId] = item.targetRawValue to item.title
        for ((coupledId, postVal) in item.expectedCoupledPostValues) {
            finalExpectedBySetting[coupledId] = postVal to item.title
        }
        if (plan.isUndo) {
            for ((coupledId, restoreVal) in item.coupledRestoreValues) {
                finalExpectedBySetting[coupledId] = restoreVal to item.title
            }
        }
    }
    for ((settingId, expectedPair) in finalExpectedBySetting) {
        if (!isCurrent()) return@withLock AssistantBatchApplyResult.Cancelled
        val actual = readRaw(settingId)
        if (actual != expectedPair.first) {
            return@withLock AssistantBatchApplyResult.ReadbackMismatch(expectedPair.second)
        }
    }

    AssistantBatchApplyResult.Applied(
        appliedPlan = plan,
        undoPlan = plan.toUndoPlan(
            newPlanId = undoPlanId,
            finalRawBySetting = finalExpectedBySetting.mapValues { it.value.first },
        ),
        appliedCount = actionable.size,
    )
}

/**
 * 读取任意非敏感设置的实时当前值（供原生 AI 查询工具和上下文预览复用）。
 */
internal suspend fun readSafeLiveSettingValue(
    context: Context,
    settingId: String,
    fallbackState: SettingsUiState? = null,
): String {
    if (isSensitiveSettingId(settingId)) return ""
    NativeSettingsAssistantRegistry.findControl(settingId)?.let { control ->
        return runCatching { control.valueKind.displayLabel(control.readRaw(context)) }
            .getOrDefault("")
    }
    val dirItem = settingsItemById(settingId)
    if (dirItem?.observeValue != null) {
        val observed = runCatching { dirItem.observeValue.invoke(context).firstOrNull().orEmpty() }
            .getOrDefault("")
        if (observed.isNotBlank()) return observed
    }
    if (fallbackState != null) {
        val fromState = dirItem?.readState?.invoke(fallbackState).orEmpty()
        if (fromState.isNotBlank()) return fromState
        val legacy = legacySettingsCurrentValue(settingId, fallbackState)
        if (legacy.isNotBlank()) return legacy
        return playbackSettingStateValue(settingId, fallbackState)
    }
    return legacySettingsValueFlow(context, settingId)?.firstOrNull().orEmpty()
}

/**
 * 原生设置多策略检索：融合 SettingsSearchPolicy 完整索引 + 多词拆分 + 原生可修改控件库。
 */
internal fun searchNativeSettingsEntries(
    query: String,
    categoryFilter: SettingsRootCategory? = null,
    limit: Int = 8,
    includeFoldable: Boolean = false,
): List<SettingsSearchResult> {
    val bounded = limit.coerceIn(1, 12)
    val merged = linkedMapOf<String, SettingsSearchResult>()
    val trimmed = query.trim()

    fun accept(result: SettingsSearchResult) {
        if (isSensitiveSettingId(result.settingId)) return
        if (categoryFilter != null) {
            val cat = canonicalSettingsRootCategory(
                result.page ?: resolveSettingsRootCategoryForSearchTarget(result.target) ?: SettingsRootCategory.SYSTEM_ABOUT
            )
            if (cat != categoryFilter) return
        }
        merged.putIfAbsent(result.settingId, result)
    }

    fun controlToSearchResult(control: NativeSettingControl): SettingsSearchResult {
        val target = when (control.category) {
            SettingsRootCategory.APPEARANCE_THEME -> SettingsSearchTarget.APPEARANCE
            SettingsRootCategory.HOME_RECOMMENDATION -> SettingsSearchTarget.HOME_FEED
            SettingsRootCategory.NAVIGATION_INTERACTION -> SettingsSearchTarget.NAVIGATION
            SettingsRootCategory.ANIMATION_HAPTICS -> SettingsSearchTarget.ANIMATION
            else -> SettingsSearchTarget.PLAYBACK
        }
        return SettingsSearchResult(
            target = target,
            title = control.title,
            subtitle = control.describeEffect(
                when (val kind = control.valueKind) {
                    is NativeSettingValueKind.BooleanKind -> "true"
                    is NativeSettingValueKind.ChoiceKind -> kind.options.first().rawValue
                    is NativeSettingValueKind.IntRangeKind -> kind.min.toString()
                    is NativeSettingValueKind.FloatRangeKind -> formatCanonicalFloat(kind.min.toDouble(), kind.decimals)
                    is NativeSettingValueKind.BezierKind -> "0.24, 0.60, 0.32, 1.00"
                }
            ),
            section = control.category.title,
            settingId = control.settingId,
            path = "设置 / ${control.category.title}",
            page = control.category,
        )
    }

    if (trimmed.isNotEmpty()) {
        // 优先命中可直接调整的原生控件（含一镜到底/液态玻璃等细粒度数值与曲线参数）
        val nativeHits = NativeSettingsAssistantRegistry.searchControls(trimmed, limit = bounded)
        for (control in nativeHits) {
            if (categoryFilter != null && control.category != categoryFilter) continue
            accept(controlToSearchResult(control))
            if (merged.size >= bounded) break
        }
        if (merged.size < bounded) {
            for (item in resolveSettingsSearchResults(trimmed, maxResults = bounded * 2, includeFoldableUnfoldSettings = includeFoldable)) {
                accept(item)
                if (merged.size >= bounded) break
            }
        }
        if (merged.size < bounded) {
            val tokens = trimmed.split(Regex("[\\s,，、；;和与并]+")).filter { it.length >= 2 }.take(4)
            for (token in tokens) {
                for (item in resolveSettingsSearchResults(token, maxResults = bounded, includeFoldableUnfoldSettings = includeFoldable)) {
                    accept(item)
                    if (merged.size >= bounded) break
                }
                if (merged.size >= bounded) break
            }
        }
    } else if (categoryFilter != null) {
        val catalog = groupSettingsCatalogByCategory(
            listSettingsSearchCatalog(includeFoldableUnfoldSettings = includeFoldable)
        )
        catalog.firstOrNull { it.category == categoryFilter }?.items?.forEach { item ->
            accept(item)
        }
        if (merged.size < bounded) {
            for (control in NativeSettingsAssistantRegistry.listByCategory(categoryFilter)) {
                accept(controlToSearchResult(control))
                if (merged.size >= bounded) break
            }
        }
    }
    return merged.values.take(bounded)
}
