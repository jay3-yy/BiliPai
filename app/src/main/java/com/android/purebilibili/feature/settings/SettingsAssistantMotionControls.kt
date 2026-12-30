package com.android.purebilibili.feature.settings

import android.content.Context
import android.os.Build
import com.android.purebilibili.core.store.BALANCED_GLASS_PRESET_PROGRESS
import com.android.purebilibili.core.store.CLASSIC_FROSTED_GLASS_PROGRESS
import com.android.purebilibili.core.store.CardBezier
import com.android.purebilibili.core.store.CardRemovalDissolveMode
import com.android.purebilibili.core.store.CardTransitionBlurRhythm
import com.android.purebilibili.core.store.CardTransitionCurve
import com.android.purebilibili.core.store.CardTransitionMethod
import com.android.purebilibili.core.store.CardTransitionMotionConfig
import com.android.purebilibili.core.store.CardTransitionMotionPreset
import com.android.purebilibili.core.store.ContentDisplayPreferences
import com.android.purebilibili.core.store.LONG_PRESS_SPEED_MAX
import com.android.purebilibili.core.store.LONG_PRESS_SPEED_MIN
import com.android.purebilibili.core.store.LiquidGlassAdvancedPreset
import com.android.purebilibili.core.store.LiquidGlassAdvancedSettings
import com.android.purebilibili.core.store.LiquidGlassReadabilityMode
import com.android.purebilibili.core.store.PlaybackCompletionBehavior
import com.android.purebilibili.core.store.READABLE_GLASS_PRESET_PROGRESS
import com.android.purebilibili.core.store.ScrollFeedbackPreset
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.home.LiquidGlassSettingsStore
import com.android.purebilibili.core.store.navigation.NavigationSettingsStore
import com.android.purebilibili.core.store.navigation.PhoneDockPlacement
import com.android.purebilibili.core.store.navigation.SidebarPlacement
import com.android.purebilibili.core.store.resolveLiquidGlassAdvancedPreset
import com.android.purebilibili.core.ui.AppHapticTexture
import com.android.purebilibili.core.ui.LiquidSwitchThumbMode
import com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode
import com.android.purebilibili.core.ui.foldable.FoldableUnfoldFrostIntensity
import com.android.purebilibili.navigation3.predictiveback.BiliPaiPredictiveBackAnimationStyle
import com.android.purebilibili.navigation3.predictiveback.BiliPaiPredictiveBackExitDirection
import java.util.Locale
import kotlinx.coroutines.flow.first

internal const val CARD_TRANSITION_MOTION_PRESET_ID = "animation.card_transition_motion.preset"
internal const val CARD_TRANSITION_MOTION_CURVE_ID = "animation.card_transition_motion.curve"
internal const val CARD_TRANSITION_MOTION_DURATION_ID = "animation.card_transition_motion.duration_ms"
internal const val CARD_TRANSITION_MOTION_RETURN_RATIO_ID = "animation.card_transition_motion.return_ratio"
internal const val CARD_TRANSITION_MOTION_BEZIER_ID = "animation.card_transition_motion.bezier"
internal const val CARD_TRANSITION_MOTION_RETURN_BEZIER_ID = "animation.card_transition_motion.return_bezier"
internal const val CARD_TRANSITION_MOTION_SPRING_ENABLED_ID = "animation.card_transition_motion.spring_enabled"
internal const val CARD_TRANSITION_MOTION_SPRING_DAMPING_ID = "animation.card_transition_motion.spring_damping"
internal const val CARD_TRANSITION_MOTION_SPRING_STIFFNESS_ID = "animation.card_transition_motion.spring_stiffness"
internal const val CARD_TRANSITION_MOTION_BLUR_RHYTHM_ID = "animation.card_transition_motion.blur_rhythm"
internal const val CARD_TRANSITION_MOTION_LARGE_SCREEN_ID = "animation.card_transition_motion.large_screen_scaling"

internal const val GLASS_ADVANCED_PRESET_ID = "glass.advanced_preset"
internal const val GLASS_PROGRESS_ID = "glass.progress"
internal const val GLASS_READABILITY_MODE_ID = "glass.readability_mode"
internal const val GLASS_PROGRESSIVE_BLUR_RADIUS_ID = "glass.progressive_blur_radius"
internal const val GLASS_PROGRESSIVE_BLUR_EXTENT_ID = "glass.progressive_blur_extent"
internal const val GLASS_PROGRESSIVE_BLUR_CURVE_ID = "glass.progressive_blur_curve"
internal const val GLASS_CONTENT_READABILITY_ID = "glass.content_readability"
internal const val GLASS_CHROMATIC_ABERRATION_ID = "glass.chromatic_aberration"
internal const val GLASS_CONTENT_DISTORTION_ID = "glass.content_distortion"
internal const val GLASS_FULL_EDGE_DRAG_DISPERSION_ID = "glass.full_edge_drag_dispersion"

@Volatile
private var lastCustomLiquidGlassSnapshot: LiquidGlassAdvancedSettings? = null

internal fun resolveExpandableControlGroupIds(settingId: String): List<String> = when (settingId.trim()) {
    CARD_TRANSITION_MOTION_SETTING_ID -> listOf(
        "animation.card_transition_enabled",
        CARD_TRANSITION_METHOD_SETTING_ID,
        CARD_TRANSITION_MOTION_PRESET_ID,
        CARD_TRANSITION_MOTION_CURVE_ID,
        CARD_TRANSITION_MOTION_DURATION_ID,
        CARD_TRANSITION_MOTION_RETURN_RATIO_ID,
        CARD_TRANSITION_MOTION_BEZIER_ID,
        CARD_TRANSITION_MOTION_RETURN_BEZIER_ID,
        CARD_TRANSITION_MOTION_SPRING_ENABLED_ID,
        CARD_TRANSITION_MOTION_SPRING_DAMPING_ID,
        CARD_TRANSITION_MOTION_SPRING_STIFFNESS_ID,
        CARD_TRANSITION_MOTION_BLUR_RHYTHM_ID,
        CARD_TRANSITION_MOTION_LARGE_SCREEN_ID,
        "animation.video_free_drag_return_enabled",
    )
    "appearance.effective_liquid_glass_enabled", "appearance.liquid_glass_enabled" -> listOf(
        "appearance.effective_liquid_glass_enabled",
        GLASS_ADVANCED_PRESET_ID,
        GLASS_PROGRESS_ID,
        GLASS_READABILITY_MODE_ID,
        "appearance.switch_thumb_mode",
        GLASS_PROGRESSIVE_BLUR_RADIUS_ID,
        GLASS_PROGRESSIVE_BLUR_EXTENT_ID,
        GLASS_PROGRESSIVE_BLUR_CURVE_ID,
        GLASS_CONTENT_READABILITY_ID,
        GLASS_CHROMATIC_ABERRATION_ID,
        GLASS_CONTENT_DISTORTION_ID,
        GLASS_FULL_EDGE_DRAG_DISPERSION_ID,
    )
    else -> emptyList()
}

internal fun buildMotionAndAppParamControls(): List<NativeSettingControl> =
    buildCardTransitionControls() +
        buildNavigationAndReturnMotionControls() +
        buildLiquidGlassAdvancedControls() +
        buildHapticFoldableAndAppParamControls()

private suspend fun updateCardTransitionCustomField(
    context: Context,
    transform: (CardTransitionMotionConfig) -> CardTransitionMotionConfig,
) {
    val current = SettingsManager.getCardTransitionMotionConfig(context).first()
    val updated = transform(current).copy(preset = CardTransitionMotionPreset.CUSTOM).normalized()
    SettingsManager.setCardTransitionMotionConfig(context, updated)
}

private suspend fun applyCardTransitionPresetValue(
    context: Context,
    targetPreset: CardTransitionMotionPreset,
) {
    val current = SettingsManager.getCardTransitionMotionConfig(context).first()
    if (current.preset == CardTransitionMotionPreset.CUSTOM && targetPreset != CardTransitionMotionPreset.CUSTOM) {
        SettingsManager.setCardTransitionCustomDraft(context, current)
    }
    val next = if (targetPreset == CardTransitionMotionPreset.CUSTOM) {
        val draft = SettingsManager.getCardTransitionCustomDraft(context).first()
        (draft ?: current).copy(
            preset = CardTransitionMotionPreset.CUSTOM,
            blurRhythm = current.blurRhythm,
            largeScreenDurationScalingEnabled = current.largeScreenDurationScalingEnabled,
        ).normalized()
    } else {
        CardTransitionMotionConfig.forPreset(targetPreset).copy(
            blurRhythm = current.blurRhythm,
            largeScreenDurationScalingEnabled = current.largeScreenDurationScalingEnabled,
        ).normalized()
    }
    SettingsManager.setCardTransitionMotionConfig(context, next)
}

private fun cardTransitionCustomPresetHint(
    coupledBefore: Map<String, String>,
): String? {
    val beforePreset = coupledBefore[CARD_TRANSITION_MOTION_PRESET_ID]
    return if (beforePreset != null && beforePreset != CardTransitionMotionPreset.CUSTOM.name) {
        "调整单一项动效参数时，一镜到底预设会同步切换为「自定义」以保留你的微调。"
    } else {
        null
    }
}

private fun buildCardTransitionControls(): List<NativeSettingControl> = listOf(
    NativeSettingControl(
        settingId = CARD_TRANSITION_METHOD_SETTING_ID,
        title = "一镜到底接口",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("AUTO", "自动选择", listOf("auto", "自动")),
                NativeSettingOption("ANDROID_SHARED", "安卓共享元素", listOf("android_shared", "共享元素", "共享容器")),
                NativeSettingOption("OFFICIAL", "官方金标", listOf("official", "金标", "系统一镜到底")),
                NativeSettingOption("XIAOMI_ROUNDED", "小米圆角", listOf("xiaomi_rounded", "xiaomi", "小米")),
                NativeSettingOption("OPLUS_LEGACY", "OPPO 旧版", listOf("oplus_legacy", "oppo", "一加", "真我")),
                NativeSettingOption("VIVO_ONESHOT", "vivo 一镜到底", listOf("vivo_oneshot", "vivo", "originos")),
                NativeSettingOption("STANDARD", "标准转场", listOf("standard", "常规", "关闭共享元素")),
            )
        ),
        keywords = listOf("一镜到底接口", "转场接口", "共享元素", "官方金标", "小米", "OPPO", "vivo"),
        describeEffect = { raw -> "将视频卡片一镜到底底层接口切换为「$raw」（不支持的设备会自动回退）" },
        readRaw = { ctx -> SettingsManager.getCardTransitionMethod(ctx).first().name },
        writeRaw = { ctx, raw ->
            val method = CardTransitionMethod.entries.first { it.name == raw }
            SettingsManager.setCardTransitionMethod(ctx, method)
        },
    ),
    NativeSettingControl(
        settingId = CARD_TRANSITION_MOTION_PRESET_ID,
        title = "一镜到底动效预设",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("STANDARD", "标准（360ms）", listOf("standard", "标准", "默认")),
                NativeSettingOption("ELEGANT", "优雅（460ms 舒缓）", listOf("elegant", "优雅", "舒缓", "柔和", "慢一点")),
                NativeSettingOption("SNAPPY", "利落（270ms 干脆）", listOf("snappy", "利落", "干脆", "快一点", "清爽")),
                NativeSettingOption("FLUID", "丝滑（410ms 流畅）", listOf("fluid", "丝滑", "流畅", "跟手")),
                NativeSettingOption("LIVELY", "灵动（380ms 物理弹簧）", listOf("lively", "灵动", "回弹", "弹簧", "活泼")),
                NativeSettingOption("MINIMAL", "极简（240ms 极速）", listOf("minimal", "极简", "极速", "最快")),
                NativeSettingOption("CUSTOM", "自定义", listOf("custom", "自定义", "手动")),
            )
        ),
        keywords = listOf("一镜到底", "一镜到底预设", "动效预设", "优雅", "利落", "丝滑", "灵动", "极简", "转场速度"),
        writeOrder = -10,
        describeEffect = { raw ->
            when (raw) {
                "ELEGANT" -> "将一镜到底切换为「优雅」预设（460ms，更舒缓的加减速曲线）"
                "SNAPPY" -> "将一镜到底切换为「利落」预设（270ms，展开与返回更干脆迅速）"
                "FLUID" -> "将一镜到底切换为「丝滑」预设（410ms，前段加速明显、落位柔顺）"
                "LIVELY" -> "将一镜到底切换为「灵动」预设（380ms + 物理弹簧驱动，阻尼 0.88 / 刚度 420）"
                "MINIMAL" -> "将一镜到底切换为「极简」预设（240ms 极速短程转场）"
                "CUSTOM" -> "将一镜到底切换为「自定义」动效模式"
                else -> "将一镜到底恢复为「标准」预设（360ms 平衡节奏）"
            }
        },
        readRaw = { ctx -> SettingsManager.getCardTransitionMotionConfig(ctx).first().preset.name },
        writeRaw = { ctx, raw ->
            val target = CardTransitionMotionPreset.entries.first { it.name == raw }
            applyCardTransitionPresetValue(ctx, target)
        },
    ),
    NativeSettingControl(
        settingId = CARD_TRANSITION_MOTION_CURVE_ID,
        title = "一镜到底缓动曲线",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("STANDARD", "标准曲线", listOf("standard", "标准")),
                NativeSettingOption("ELEGANT", "优雅曲线", listOf("elegant", "优雅")),
                NativeSettingOption("SNAPPY", "利落曲线", listOf("snappy", "利落", "干脆")),
                NativeSettingOption("FLUID", "丝滑曲线", listOf("fluid", "丝滑")),
                NativeSettingOption("LINEAR", "线性匀速", listOf("linear", "线性", "匀速")),
                NativeSettingOption("CUSTOM_BEZIER", "自定义贝塞尔", listOf("custom_bezier", "bezier", "贝塞尔")),
            )
        ),
        keywords = listOf("一镜到底曲线", "缓动曲线", "插值器", "线性", "贝塞尔曲线"),
        coupledSettingIds = listOf(CARD_TRANSITION_MOTION_PRESET_ID),
        describeEffect = { raw -> "将一镜到底展开缓动曲线调整为「$raw」（非物理弹簧模式下生效）" },
        coupledHint = { _, coupledBefore -> cardTransitionCustomPresetHint(coupledBefore) },
        expectedCoupledPostValues = { _, _ -> mapOf(CARD_TRANSITION_MOTION_PRESET_ID to CardTransitionMotionPreset.CUSTOM.name) },
        readRaw = { ctx -> SettingsManager.getCardTransitionMotionConfig(ctx).first().curve.name },
        writeRaw = { ctx, raw ->
            val curve = CardTransitionCurve.entries.first { it.name == raw }
            updateCardTransitionCustomField(ctx) { it.copy(curve = curve) }
        },
    ),
    NativeSettingControl(
        settingId = CARD_TRANSITION_MOTION_DURATION_ID,
        title = "一镜到底展开时长",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.IntRangeKind(
            min = CardTransitionMotionConfig.MIN_DURATION_MILLIS,
            max = CardTransitionMotionConfig.MAX_DURATION_MILLIS,
            step = 10,
            unit = " ms",
        ),
        keywords = listOf("一镜到底时长", "展开时长", "转场时长", "动画速度", "毫秒", "ms"),
        coupledSettingIds = listOf(CARD_TRANSITION_MOTION_PRESET_ID),
        describeEffect = { raw -> "将一镜到底卡片展开动画时长设为 $raw ms" },
        coupledHint = { _, coupledBefore -> cardTransitionCustomPresetHint(coupledBefore) },
        expectedCoupledPostValues = { _, _ -> mapOf(CARD_TRANSITION_MOTION_PRESET_ID to CardTransitionMotionPreset.CUSTOM.name) },
        readRaw = { ctx -> SettingsManager.getCardTransitionMotionConfig(ctx).first().durationMillis.toString() },
        writeRaw = { ctx, raw ->
            val ms = raw.toInt()
            updateCardTransitionCustomField(ctx) { it.copy(durationMillis = ms) }
        },
    ),
    NativeSettingControl(
        settingId = CARD_TRANSITION_MOTION_RETURN_RATIO_ID,
        title = "一镜到底返回时长比例",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.FloatRangeKind(
            min = CardTransitionMotionConfig.MIN_RETURN_RATIO,
            max = CardTransitionMotionConfig.MAX_RETURN_RATIO,
            decimals = 2,
            unit = "x",
        ),
        keywords = listOf("一镜到底返回速度", "返回时长", "返回比例", "收起速度"),
        coupledSettingIds = listOf(CARD_TRANSITION_MOTION_PRESET_ID),
        describeEffect = { raw -> "将一镜到底返回动画时长设为展开时长的 ${raw} 倍" },
        coupledHint = { _, coupledBefore -> cardTransitionCustomPresetHint(coupledBefore) },
        expectedCoupledPostValues = { _, _ -> mapOf(CARD_TRANSITION_MOTION_PRESET_ID to CardTransitionMotionPreset.CUSTOM.name) },
        readRaw = { ctx ->
            formatCanonicalFloat(
                SettingsManager.getCardTransitionMotionConfig(ctx).first().returnDurationRatio.toDouble(),
                decimals = 2,
            )
        },
        writeRaw = { ctx, raw ->
            val ratio = raw.toFloat()
            updateCardTransitionCustomField(ctx) { it.copy(returnDurationRatio = ratio) }
        },
    ),
    NativeSettingControl(
        settingId = CARD_TRANSITION_MOTION_BEZIER_ID,
        title = "一镜到底展开贝塞尔曲线",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.BezierKind(allowFollowDefault = false),
        keywords = listOf("贝塞尔", "cubic-bezier", "自定义曲线", "控制点", "展开曲线"),
        coupledSettingIds = listOf(CARD_TRANSITION_MOTION_PRESET_ID, CARD_TRANSITION_MOTION_CURVE_ID),
        describeEffect = { raw -> "将一镜到底展开自定义贝塞尔控制点设为 cubic-bezier($raw)" },
        coupledHint = { _, coupledBefore ->
            val hints = buildList {
                if (coupledBefore[CARD_TRANSITION_MOTION_PRESET_ID] != CardTransitionMotionPreset.CUSTOM.name) {
                    add("预设切换为「自定义」")
                }
                if (coupledBefore[CARD_TRANSITION_MOTION_CURVE_ID] != CardTransitionCurve.CUSTOM_BEZIER.name) {
                    add("曲线切换为「自定义贝塞尔」")
                }
            }
            if (hints.isNotEmpty()) "同步生效：${hints.joinToString("，")}。" else null
        },
        expectedCoupledPostValues = { _, _ ->
            mapOf(
                CARD_TRANSITION_MOTION_PRESET_ID to CardTransitionMotionPreset.CUSTOM.name,
                CARD_TRANSITION_MOTION_CURVE_ID to CardTransitionCurve.CUSTOM_BEZIER.name,
            )
        },
        readRaw = { ctx ->
            val pts = SettingsManager.getCardTransitionMotionConfig(ctx).first().effectiveControlPoints()
            formatCanonicalBezier(CardBezier(pts[0], pts[1], pts[2], pts[3]))
        },
        writeRaw = { ctx, raw ->
            val bezier = CardBezier.parse(raw) ?: return@NativeSettingControl
            updateCardTransitionCustomField(ctx) {
                it.copy(
                    curve = CardTransitionCurve.CUSTOM_BEZIER,
                    bezierX1 = bezier.x1,
                    bezierY1 = bezier.y1,
                    bezierX2 = bezier.x2,
                    bezierY2 = bezier.y2,
                )
            }
        },
    ),
    NativeSettingControl(
        settingId = CARD_TRANSITION_MOTION_RETURN_BEZIER_ID,
        title = "一镜到底返回贝塞尔曲线",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.BezierKind(allowFollowDefault = true),
        keywords = listOf("返回贝塞尔", "返回曲线", "独立返回曲线", "cubic-bezier"),
        coupledSettingIds = listOf(CARD_TRANSITION_MOTION_PRESET_ID),
        describeEffect = { raw ->
            if (raw.isBlank()) "清除独立返回贝塞尔曲线，恢复跟随主曲线"
            else "将一镜到底返回贝塞尔曲线设为 cubic-bezier($raw)"
        },
        coupledHint = { _, coupledBefore -> cardTransitionCustomPresetHint(coupledBefore) },
        expectedCoupledPostValues = { _, _ -> mapOf(CARD_TRANSITION_MOTION_PRESET_ID to CardTransitionMotionPreset.CUSTOM.name) },
        readRaw = { ctx ->
            SettingsManager.getCardTransitionMotionConfig(ctx).first()
                .returnBezier
                ?.let(::formatCanonicalBezier)
                .orEmpty()
        },
        writeRaw = { ctx, raw ->
            val parsed = raw.takeIf { it.isNotBlank() }?.let(CardBezier::parse)
            updateCardTransitionCustomField(ctx) { it.copy(returnBezier = parsed) }
        },
    ),
    NativeSettingControl(
        settingId = CARD_TRANSITION_MOTION_SPRING_ENABLED_ID,
        title = "一镜到底物理弹簧驱动",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("物理弹簧", "弹簧动画", "回弹", "一镜到底弹簧", "spring"),
        coupledSettingIds = listOf(CARD_TRANSITION_MOTION_PRESET_ID),
        describeEffect = { raw ->
            if (raw == "true") "启用物理弹簧模型驱动一镜到底展开与返回（按阻尼与刚度实时计算）"
            else "关闭物理弹簧驱动，改用时长与缓动曲线驱动一镜到底"
        },
        coupledHint = { _, coupledBefore -> cardTransitionCustomPresetHint(coupledBefore) },
        expectedCoupledPostValues = { _, _ -> mapOf(CARD_TRANSITION_MOTION_PRESET_ID to CardTransitionMotionPreset.CUSTOM.name) },
        readRaw = { ctx -> SettingsManager.getCardTransitionMotionConfig(ctx).first().springEnabled.toString() },
        writeRaw = { ctx, raw ->
            val enabled = raw == "true"
            updateCardTransitionCustomField(ctx) { it.copy(springEnabled = enabled) }
        },
    ),
    NativeSettingControl(
        settingId = CARD_TRANSITION_MOTION_SPRING_DAMPING_ID,
        title = "一镜到底弹簧阻尼",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.FloatRangeKind(
            min = 0.85f,
            max = 1.35f,
            decimals = 2,
        ),
        keywords = listOf("弹簧阻尼", "阻尼比", "回弹幅度", "欠阻尼", "过阻尼", "damping"),
        coupledSettingIds = listOf(CARD_TRANSITION_MOTION_PRESET_ID),
        describeEffect = { raw -> "将一镜到底物理弹簧阻尼比设为 $raw（小于 1.00 带轻回弹，大于 1.00 更沉稳无过冲）" },
        coupledHint = { _, coupledBefore -> cardTransitionCustomPresetHint(coupledBefore) },
        expectedCoupledPostValues = { _, _ -> mapOf(CARD_TRANSITION_MOTION_PRESET_ID to CardTransitionMotionPreset.CUSTOM.name) },
        readRaw = { ctx ->
            formatCanonicalFloat(
                SettingsManager.getCardTransitionMotionConfig(ctx).first().springDamping.toDouble(),
                decimals = 2,
            )
        },
        writeRaw = { ctx, raw ->
            val damping = raw.toFloat()
            updateCardTransitionCustomField(ctx) { it.copy(springDamping = damping) }
        },
    ),
    NativeSettingControl(
        settingId = CARD_TRANSITION_MOTION_SPRING_STIFFNESS_ID,
        title = "一镜到底弹簧刚度",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.FloatRangeKind(
            min = 180f,
            max = 720f,
            decimals = 0,
        ),
        keywords = listOf("弹簧刚度", "劲度系数", "弹性力度", "stiffness"),
        coupledSettingIds = listOf(CARD_TRANSITION_MOTION_PRESET_ID),
        describeEffect = { raw -> "将一镜到底物理弹簧刚度设为 $raw（数值越大启动越迅捷干脆）" },
        coupledHint = { _, coupledBefore -> cardTransitionCustomPresetHint(coupledBefore) },
        expectedCoupledPostValues = { _, _ -> mapOf(CARD_TRANSITION_MOTION_PRESET_ID to CardTransitionMotionPreset.CUSTOM.name) },
        readRaw = { ctx ->
            formatCanonicalFloat(
                SettingsManager.getCardTransitionMotionConfig(ctx).first().springStiffness.toDouble(),
                decimals = 0,
            )
        },
        writeRaw = { ctx, raw ->
            val stiffness = raw.toFloat()
            updateCardTransitionCustomField(ctx) { it.copy(springStiffness = stiffness) }
        },
    ),
    NativeSettingControl(
        settingId = CARD_TRANSITION_MOTION_BLUR_RHYTHM_ID,
        title = "一镜到底背景散焦节奏",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("FOLLOW_PRESET", "跟随预设", listOf("follow_preset", "follow", "跟随", "默认")),
                NativeSettingOption("GENTLE", "柔和缓散", listOf("gentle", "柔和", "轻柔", "缓散")),
                NativeSettingOption("TIGHT", "利落紧收", listOf("tight", "利落", "紧收", "干脆")),
                NativeSettingOption("SUBTLE", "克制低模糊", listOf("subtle", "克制", "微弱", "低模糊")),
            )
        ),
        keywords = listOf("散焦节奏", "转场模糊节奏", "背景散焦", "模糊节奏"),
        describeEffect = { raw -> "将一镜到底转场背景散焦节奏调整为「$raw」（独立于预设立即生效）" },
        readRaw = { ctx -> SettingsManager.getCardTransitionMotionConfig(ctx).first().blurRhythm.name },
        writeRaw = { ctx, raw ->
            val rhythm = CardTransitionBlurRhythm.entries.first { it.name == raw }
            val current = SettingsManager.getCardTransitionMotionConfig(ctx).first()
            SettingsManager.setCardTransitionMotionConfig(ctx, current.copy(blurRhythm = rhythm))
        },
    ),
    NativeSettingControl(
        settingId = CARD_TRANSITION_MOTION_LARGE_SCREEN_ID,
        title = "一镜到底大屏时长缩放",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("大屏时长缩放", "平板一镜到底", "折叠屏转场时长"),
        describeEffect = { raw ->
            if (raw == "true") "在平板和展开态折叠屏上按屏幕跨度自动微调一镜到底时长"
            else "关闭大屏时长缩放，所有屏幕尺寸保持相同转场时长"
        },
        readRaw = { ctx ->
            SettingsManager.getCardTransitionMotionConfig(ctx).first().largeScreenDurationScalingEnabled.toString()
        },
        writeRaw = { ctx, raw ->
            val enabled = raw == "true"
            val current = SettingsManager.getCardTransitionMotionConfig(ctx).first()
            SettingsManager.setCardTransitionMotionConfig(ctx, current.copy(largeScreenDurationScalingEnabled = enabled))
        },
    ),
    NativeSettingControl(
        settingId = "animation.video_free_drag_return_enabled",
        title = "视频自由跟手返回",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("视频自由拖拽", "360度返回", "全向跟手", "一镜到底自由拖拽", "盘旋返回"),
        describeEffect = { raw ->
            if (raw == "true") "开启视频详情页 360° 全向跟手拖拽，松手确认返回时平滑弹回原卡片"
            else "关闭视频自由跟手拖拽返回，恢复常规返回手势"
        },
        readRaw = { ctx -> SettingsManager.getVideoFreeDragReturnEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setVideoFreeDragReturnEnabled(ctx, raw == "true") },
    ),
)

private fun buildNavigationAndReturnMotionControls(): List<NativeSettingControl> = listOf(
    NativeSettingControl(
        settingId = CARD_REMOVAL_DISSOLVE_SETTING_ID,
        title = "卡片移除粒子消散",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("STANDARD", "标准消散", listOf("standard", "标准", "默认")),
                NativeSettingOption("QUICK", "快速消散", listOf("quick", "快速", "干脆")),
                NativeSettingOption("OFF", "关闭消散", listOf("off", "关闭", "无动画")),
            )
        ),
        keywords = listOf("粒子消散", "卡片移除动画", "不感兴趣动画", "删除消散"),
        describeEffect = { raw ->
            when (raw) {
                "QUICK" -> "移除视频卡片时播放更利落的快速粒子消散动画"
                "OFF" -> "关闭卡片移除粒子消散效果"
                else -> "移除视频卡片时播放标准粒子消散效果"
            }
        },
        readRaw = { ctx -> SettingsManager.getCardRemovalDissolveMode(ctx).first().name },
        writeRaw = { ctx, raw ->
            val mode = CardRemovalDissolveMode.entries.first { it.name == raw }
            SettingsManager.setCardRemovalDissolveMode(ctx, mode)
        },
    ),
    NativeSettingControl(
        settingId = ContentDisplaySetting.SCROLL_FEEDBACK,
        title = "列表滚动回弹手感",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("STANDARD", "标准", listOf("standard", "标准", "默认")),
                NativeSettingOption("GENTLE", "稳重", listOf("gentle", "稳重", "柔和", "克制")),
                NativeSettingOption("LIVELY", "灵动", listOf("lively", "灵动", "Q弹", "弹性")),
            )
        ),
        keywords = listOf("滚动回弹", "列表阻尼", "越界回弹", "果冻效果", "弹性滚动"),
        describeEffect = { raw -> "将列表越界滚动回弹物理手感调整为「$raw」" },
        readRaw = { ctx -> ContentDisplayPreferences.spring(ctx).first().name },
        writeRaw = { ctx, raw ->
            val preset = ScrollFeedbackPreset.entries.first { it.name == raw }
            ContentDisplayPreferences.setSpring(ctx, preset)
        },
    ),
    NativeSettingControl(
        settingId = "animation.app_navigation_settings.settings_container_morph_enabled",
        title = "设置容器形变动画",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.BooleanKind(trueLabel = "容器形变", falseLabel = "默认转场"),
        keywords = listOf("设置容器动画", "容器形变", "设置页展开动画"),
        describeEffect = { raw ->
            if (raw == "true") "进入设置子页时以条目容器形变展开"
            else "进入设置子页时使用常规页面导航转场"
        },
        readRaw = { ctx -> SettingsManager.getSettingsContainerMorphEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setSettingsContainerMorphEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "animation.predictive_back_enabled",
        title = "预测性返回手势",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("预测性返回", "预测返回", "跟手返回", "边缘返回预览"),
        describeEffect = { raw ->
            if (raw == "true") "开启页面边缘滑动跟手预测返回预览动画"
            else "关闭预测性返回跟手动画，直接触发返回"
        },
        readRaw = { ctx -> SettingsManager.getAppNavigationSettings(ctx).first().predictiveBackEnabled.toString() },
        writeRaw = { ctx, raw -> SettingsManager.setPredictiveBackEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "animation.page_transition_style",
        title = "页面切换动画风格",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("miuix", "Miuix 视差侧滑", listOf("MIUIX", "小米", "澎湃", "默认")),
                NativeSettingOption("aosp", "AOSP 原生", listOf("AOSP", "安卓原生", "原生")),
                NativeSettingOption("ios", "iOS 风格侧滑", listOf("IOS", "苹果", "果味")),
                NativeSettingOption("fade", "淡入淡出", listOf("FADE", "渐变")),
                NativeSettingOption("no_transition", "无动画（瞬切）", listOf("NO_TRANSITION", "瞬切", "关闭", "无动画")),
                NativeSettingOption("scale", "缩放淡入", listOf("SCALE", "缩放")),
                NativeSettingOption("bilipai_classic", "BiliPai 经典", listOf("CLASSIC", "经典")),
                NativeSettingOption("zoom", "中心缩放", listOf("ZOOM")),
                NativeSettingOption("circular_reveal", "圆形揭示", listOf("CIRCULAR_REVEAL", "圆形展开")),
                NativeSettingOption("shared_axis", "共享轴线", listOf("SHARED_AXIS")),
            )
        ),
        keywords = listOf("页面切换动画", "页面转场", "返回动画", "Miuix", "AOSP", "iOS", "淡入淡出", "无动画"),
        describeEffect = { raw -> "将全局页面进退场切换动画风格调整为「$raw」" },
        readRaw = { ctx ->
            BiliPaiPredictiveBackAnimationStyle.fromStorageValue(
                SettingsManager.getAppNavigationSettings(ctx).first().predictiveBackAnimationStyle
            ).storageValue
        },
        writeRaw = { ctx, raw ->
            val style = BiliPaiPredictiveBackAnimationStyle.fromStorageValue(raw)
            SettingsManager.setPredictiveBackAnimationStyle(ctx, style.storageValue)
        },
    ),
    NativeSettingControl(
        settingId = "animation.back_exit_direction",
        title = "缩放返回退出方向",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("follow_gesture", "跟随手势方向", listOf("FOLLOW_GESTURE", "跟随手势", "自动")),
                NativeSettingOption("always_right", "始终向右退出", listOf("ALWAYS_RIGHT", "向右", "右侧")),
                NativeSettingOption("always_left", "始终向左退出", listOf("ALWAYS_LEFT", "向左", "左侧")),
            )
        ),
        keywords = listOf("退出方向", "缩放退出方向", "返回方向"),
        describeEffect = { raw -> "将缩放返回动画的页面退出方向设为「$raw」" },
        readRaw = { ctx ->
            BiliPaiPredictiveBackExitDirection.fromStorageValue(
                SettingsManager.getAppNavigationSettings(ctx).first().predictiveBackExitDirection
            ).storageValue
        },
        writeRaw = { ctx, raw ->
            val dir = BiliPaiPredictiveBackExitDirection.fromStorageValue(raw)
            SettingsManager.setPredictiveBackExitDirection(ctx, dir.storageValue)
        },
    ),
    NativeSettingControl(
        settingId = "animation.app_navigation_settings.miuix_transition_blur_enabled",
        title = "返回时模糊背景",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("返回模糊", "页面返回模糊", "后方页面模糊"),
        describeEffect = { raw ->
            if (raw == "true") "滑动返回或页面切换时对后方页面施加背景模糊"
            else "返回时不模糊后方页面，降低转场渲染开销"
        },
        readRaw = { ctx -> SettingsManager.getAppNavigationSettings(ctx).first().miuixTransitionBlurEnabled.toString() },
        writeRaw = { ctx, raw -> SettingsManager.setMiuixTransitionBlurEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "animation.full_screen_swipe_back_enabled",
        title = "页面内右滑返回",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("全屏右滑返回", "页面内右滑返回", "全屏侧滑"),
        describeEffect = { raw ->
            if (raw == "true") "开启页面内任意位置右滑返回手势"
            else "关闭页面内右滑返回，仅保留系统边缘返回手势"
        },
        readRaw = { ctx -> SettingsManager.getFullScreenSwipeBackEnabled(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setFullScreenSwipeBackEnabled(ctx, raw == "true") },
    ),
    NativeSettingControl(
        settingId = "animation.miuix_predictive_back_max_progress_percent",
        title = "预测返回最大跟手幅度",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.IntRangeKind(min = 0, max = 100, step = 5, unit = "%"),
        keywords = listOf("预测返回幅度", "跟手进度", "返回缩放幅度"),
        describeEffect = { raw -> "将预测性返回手势的最大跟手视觉进度限制为 $raw%" },
        readRaw = { ctx ->
            SettingsManager.getAppNavigationSettings(ctx).first().miuixPredictiveBackMaxProgressPercent.toString()
        },
        writeRaw = { ctx, raw -> SettingsManager.setMiuixPredictiveBackMaxProgressPercent(ctx, raw.toInt()) },
    ),
)

private suspend fun applyLiquidGlassPresetValue(
    context: Context,
    preset: LiquidGlassAdvancedPreset,
) {
    val current = SettingsManager.getLiquidGlassAdvancedSettings(context).first()
    if (current.preset == LiquidGlassAdvancedPreset.CUSTOM && preset != LiquidGlassAdvancedPreset.CUSTOM) {
        lastCustomLiquidGlassSnapshot = current
    }
    if (preset == LiquidGlassAdvancedPreset.CUSTOM) {
        val restored = (lastCustomLiquidGlassSnapshot ?: current).copy(
            preset = LiquidGlassAdvancedPreset.CUSTOM,
            fullEdgeDragDispersion = current.fullEdgeDragDispersion,
        )
        SettingsManager.setLiquidGlassAdvancedSettings(context, restored)
        return
    }
    val presetProgress = when (preset) {
        LiquidGlassAdvancedPreset.READABLE -> READABLE_GLASS_PRESET_PROGRESS
        LiquidGlassAdvancedPreset.BALANCED -> BALANCED_GLASS_PRESET_PROGRESS
        LiquidGlassAdvancedPreset.CLASSIC_FROSTED -> CLASSIC_FROSTED_GLASS_PROGRESS
        else -> null
    }
    SettingsManager.setLiquidGlassAdvancedSettings(
        context = context,
        settings = resolveLiquidGlassAdvancedPreset(preset),
        presetProgress = presetProgress,
        preserveFullEdgeDragDispersion = true,
    )
}

private suspend fun updateLiquidGlassCustomField(
    context: Context,
    transform: (LiquidGlassAdvancedSettings) -> LiquidGlassAdvancedSettings,
) {
    val current = SettingsManager.getLiquidGlassAdvancedSettings(context).first()
    val updated = transform(current).copy(preset = LiquidGlassAdvancedPreset.CUSTOM)
    lastCustomLiquidGlassSnapshot = updated
    SettingsManager.setLiquidGlassAdvancedSettings(context, updated)
}

private fun liquidGlassCustomPresetHint(coupledBefore: Map<String, String>): String? {
    val beforePreset = coupledBefore[GLASS_ADVANCED_PRESET_ID]
    return if (beforePreset != null && beforePreset != LiquidGlassAdvancedPreset.CUSTOM.name) {
        "微调液态玻璃高级参数时，材质预设将同步切换为「自定」。"
    } else {
        null
    }
}

private fun buildLiquidGlassAdvancedControls(): List<NativeSettingControl> = listOf(
    NativeSettingControl(
        settingId = GLASS_ADVANCED_PRESET_ID,
        title = "液态玻璃材质预设",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("READABLE", "通透清晰", listOf("readable", "clear", "通透", "清晰")),
                NativeSettingOption("BALANCED", "均衡材质", listOf("balanced", "均衡", "默认", "标准")),
                NativeSettingOption("PRISM", "棱镜彩光", listOf("prism", "棱镜", "色散", "炫彩")),
                NativeSettingOption("CLASSIC_FROSTED", "经典磨砂", listOf("classic_frosted", "frosted", "磨砂", "经典")),
                NativeSettingOption("CUSTOM", "自定", listOf("custom", "自定义")),
            )
        ),
        keywords = listOf("液态玻璃预设", "通透", "均衡", "棱镜", "经典磨砂", "玻璃风格"),
        minSdkInt = Build.VERSION_CODES.TIRAMISU,
        writeOrder = -10,
        describeEffect = { raw -> "将液态玻璃光学材质一键切换为「$raw」预设" },
        readRaw = { ctx -> SettingsManager.getLiquidGlassAdvancedSettings(ctx).first().preset.name },
        writeRaw = { ctx, raw ->
            val preset = LiquidGlassAdvancedPreset.entries.first { it.name == raw }
            applyLiquidGlassPresetValue(ctx, preset)
        },
    ),
    NativeSettingControl(
        settingId = GLASS_PROGRESS_ID,
        title = "液态玻璃通透/磨砂进度",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.FloatRangeKind(
            min = 0f,
            max = 1f,
            decimals = 2,
            unit = "%",
            acceptPercentAsUnitFraction = true,
        ),
        keywords = listOf("玻璃通透度", "液态玻璃强度", "通透磨砂比例", "玻璃透明度"),
        minSdkInt = Build.VERSION_CODES.TIRAMISU,
        describeEffect = { raw ->
            val pct = ((raw.toFloatOrNull() ?: 0f) * 100f).toInt()
            "将液态玻璃主滑块进度调整为 $pct%（0% 最通透，100% 更偏磨砂）"
        },
        readRaw = { ctx ->
            formatCanonicalFloat(SettingsManager.getLiquidGlassProgress(ctx).first().toDouble(), decimals = 2)
        },
        writeRaw = { ctx, raw -> SettingsManager.setLiquidGlassProgress(ctx, raw.toFloat()) },
    ),
    NativeSettingControl(
        settingId = GLASS_READABILITY_MODE_ID,
        title = "液态玻璃文字可读性模式",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("STABLE", "稳定内容色", listOf("stable", "稳定", "固定")),
                NativeSettingOption("ADAPTIVE", "自动适配背景", listOf("adaptive", "自动", "自适应")),
            )
        ),
        keywords = listOf("玻璃可读性", "稳定内容色", "自动适配", "文字反色"),
        minSdkInt = Build.VERSION_CODES.TIRAMISU,
        describeEffect = { raw ->
            if (raw == "ADAPTIVE") "液态玻璃上的文字与图标随底层画面明暗自动适配反色"
            else "液态玻璃保持稳定高对比度文字配色"
        },
        readRaw = { ctx -> LiquidGlassSettingsStore.observeReadabilityMode(ctx).first().name },
        writeRaw = { ctx, raw ->
            val mode = LiquidGlassReadabilityMode.entries.first { it.name == raw }
            LiquidGlassSettingsStore.setReadabilityMode(ctx, mode)
        },
    ),
    NativeSettingControl(
        settingId = "appearance.switch_thumb_mode",
        title = "液态开关滑块配色",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("THEME", "跟随主题", listOf("theme", "跟随", "默认")),
                NativeSettingOption("DARK", "固定深色", listOf("dark", "深色")),
                NativeSettingOption("LIGHT", "固定浅色", listOf("light", "浅色")),
            )
        ),
        keywords = listOf("开关滑块", "液态开关", "滑块颜色"),
        minSdkInt = Build.VERSION_CODES.TIRAMISU,
        describeEffect = { raw -> "将液态玻璃开关滑块配色切换为「$raw」" },
        readRaw = { ctx -> SettingsManager.getLiquidSwitchThumbMode(ctx).first().name },
        writeRaw = { ctx, raw ->
            val mode = LiquidSwitchThumbMode.entries.first { it.name == raw }
            SettingsManager.setLiquidSwitchThumbMode(ctx, mode)
        },
    ),
    NativeSettingControl(
        settingId = GLASS_PROGRESSIVE_BLUR_RADIUS_ID,
        title = "液态玻璃顶部模糊强度",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.FloatRangeKind(0f, 1f, decimals = 2, unit = "%", acceptPercentAsUnitFraction = true),
        keywords = listOf("顶部模糊强度", "渐进模糊半径", "玻璃模糊强度"),
        coupledSettingIds = listOf(GLASS_ADVANCED_PRESET_ID),
        minSdkInt = Build.VERSION_CODES.TIRAMISU,
        describeEffect = { raw -> "将液态玻璃顶部渐进模糊强度调整为 ${((raw.toFloatOrNull() ?: 0f) * 100f).toInt()}%" },
        coupledHint = { _, coupledBefore -> liquidGlassCustomPresetHint(coupledBefore) },
        expectedCoupledPostValues = { _, _ -> mapOf(GLASS_ADVANCED_PRESET_ID to LiquidGlassAdvancedPreset.CUSTOM.name) },
        readRaw = { ctx ->
            formatCanonicalFloat(SettingsManager.getLiquidGlassAdvancedSettings(ctx).first().progressiveBlurRadius.toDouble(), 2)
        },
        writeRaw = { ctx, raw ->
            updateLiquidGlassCustomField(ctx) { it.copy(progressiveBlurRadius = raw.toFloat()) }
        },
    ),
    NativeSettingControl(
        settingId = GLASS_PROGRESSIVE_BLUR_EXTENT_ID,
        title = "液态玻璃模糊覆盖范围",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.FloatRangeKind(0f, 1f, decimals = 2, unit = "%", acceptPercentAsUnitFraction = true),
        keywords = listOf("模糊覆盖范围", "渐进模糊范围"),
        coupledSettingIds = listOf(GLASS_ADVANCED_PRESET_ID),
        minSdkInt = Build.VERSION_CODES.TIRAMISU,
        describeEffect = { raw -> "将液态玻璃顶部模糊覆盖范围调整为 ${((raw.toFloatOrNull() ?: 0f) * 100f).toInt()}%" },
        coupledHint = { _, coupledBefore -> liquidGlassCustomPresetHint(coupledBefore) },
        expectedCoupledPostValues = { _, _ -> mapOf(GLASS_ADVANCED_PRESET_ID to LiquidGlassAdvancedPreset.CUSTOM.name) },
        readRaw = { ctx ->
            formatCanonicalFloat(SettingsManager.getLiquidGlassAdvancedSettings(ctx).first().progressiveBlurExtent.toDouble(), 2)
        },
        writeRaw = { ctx, raw ->
            updateLiquidGlassCustomField(ctx) { it.copy(progressiveBlurExtent = raw.toFloat()) }
        },
    ),
    NativeSettingControl(
        settingId = GLASS_PROGRESSIVE_BLUR_CURVE_ID,
        title = "液态玻璃模糊过渡",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.FloatRangeKind(0f, 1f, decimals = 2, unit = "%", acceptPercentAsUnitFraction = true),
        keywords = listOf("模糊过渡", "渐进模糊曲线"),
        coupledSettingIds = listOf(GLASS_ADVANCED_PRESET_ID),
        minSdkInt = Build.VERSION_CODES.TIRAMISU,
        describeEffect = { raw -> "将液态玻璃渐进模糊过渡平滑度调整为 ${((raw.toFloatOrNull() ?: 0f) * 100f).toInt()}%" },
        coupledHint = { _, coupledBefore -> liquidGlassCustomPresetHint(coupledBefore) },
        expectedCoupledPostValues = { _, _ -> mapOf(GLASS_ADVANCED_PRESET_ID to LiquidGlassAdvancedPreset.CUSTOM.name) },
        readRaw = { ctx ->
            formatCanonicalFloat(SettingsManager.getLiquidGlassAdvancedSettings(ctx).first().progressiveBlurCurve.toDouble(), 2)
        },
        writeRaw = { ctx, raw ->
            updateLiquidGlassCustomField(ctx) { it.copy(progressiveBlurCurve = raw.toFloat()) }
        },
    ),
    NativeSettingControl(
        settingId = GLASS_CONTENT_READABILITY_ID,
        title = "液态玻璃文字对比度",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.FloatRangeKind(0f, 1f, decimals = 2, unit = "%", acceptPercentAsUnitFraction = true),
        keywords = listOf("文字对比度", "玻璃可读性强度", "玻璃对比度"),
        coupledSettingIds = listOf(GLASS_ADVANCED_PRESET_ID),
        minSdkInt = Build.VERSION_CODES.TIRAMISU,
        describeEffect = { raw -> "将液态玻璃文字对比度保护强度调整为 ${((raw.toFloatOrNull() ?: 0f) * 100f).toInt()}%" },
        coupledHint = { _, coupledBefore -> liquidGlassCustomPresetHint(coupledBefore) },
        expectedCoupledPostValues = { _, _ -> mapOf(GLASS_ADVANCED_PRESET_ID to LiquidGlassAdvancedPreset.CUSTOM.name) },
        readRaw = { ctx ->
            formatCanonicalFloat(SettingsManager.getLiquidGlassAdvancedSettings(ctx).first().contentReadability.toDouble(), 2)
        },
        writeRaw = { ctx, raw ->
            updateLiquidGlassCustomField(ctx) { it.copy(contentReadability = raw.toFloat()) }
        },
    ),
    NativeSettingControl(
        settingId = GLASS_CHROMATIC_ABERRATION_ID,
        title = "液态玻璃边缘彩光",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.FloatRangeKind(0f, 1f, decimals = 2, unit = "%", acceptPercentAsUnitFraction = true),
        keywords = listOf("边缘彩光", "色散强度", "棱镜色散", "RGB色散"),
        coupledSettingIds = listOf(GLASS_ADVANCED_PRESET_ID),
        minSdkInt = Build.VERSION_CODES.TIRAMISU,
        describeEffect = { raw -> "将液态玻璃边缘折射彩光强度调整为 ${((raw.toFloatOrNull() ?: 0f) * 100f).toInt()}%" },
        coupledHint = { _, coupledBefore -> liquidGlassCustomPresetHint(coupledBefore) },
        expectedCoupledPostValues = { _, _ -> mapOf(GLASS_ADVANCED_PRESET_ID to LiquidGlassAdvancedPreset.CUSTOM.name) },
        readRaw = { ctx ->
            formatCanonicalFloat(SettingsManager.getLiquidGlassAdvancedSettings(ctx).first().chromaticAberration.toDouble(), 2)
        },
        writeRaw = { ctx, raw ->
            updateLiquidGlassCustomField(ctx) { it.copy(chromaticAberration = raw.toFloat()) }
        },
    ),
    NativeSettingControl(
        settingId = GLASS_CONTENT_DISTORTION_ID,
        title = "液态玻璃折射形变",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.FloatRangeKind(0f, 1f, decimals = 2, unit = "%", acceptPercentAsUnitFraction = true),
        keywords = listOf("玻璃形变", "折射畸变", "光学形变"),
        coupledSettingIds = listOf(GLASS_ADVANCED_PRESET_ID),
        minSdkInt = Build.VERSION_CODES.TIRAMISU,
        describeEffect = { raw -> "将液态玻璃折射形变强度调整为 ${((raw.toFloatOrNull() ?: 0f) * 100f).toInt()}%" },
        coupledHint = { _, coupledBefore -> liquidGlassCustomPresetHint(coupledBefore) },
        expectedCoupledPostValues = { _, _ -> mapOf(GLASS_ADVANCED_PRESET_ID to LiquidGlassAdvancedPreset.CUSTOM.name) },
        readRaw = { ctx ->
            formatCanonicalFloat(SettingsManager.getLiquidGlassAdvancedSettings(ctx).first().contentDistortion.toDouble(), 2)
        },
        writeRaw = { ctx, raw ->
            updateLiquidGlassCustomField(ctx) { it.copy(contentDistortion = raw.toFloat()) }
        },
    ),
    NativeSettingControl(
        settingId = GLASS_FULL_EDGE_DRAG_DISPERSION_ID,
        title = "上下拖动色散",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.BooleanKind(),
        keywords = listOf("上下拖动色散", "拖动色散", "边缘色散", "缝隙色散"),
        minSdkInt = Build.VERSION_CODES.TIRAMISU,
        describeEffect = { raw ->
            if (raw == "true") "开启上下拖动玻璃控件时的全边缘折射色散反馈"
            else "关闭上下拖动色散效果"
        },
        readRaw = { ctx -> SettingsManager.getLiquidGlassAdvancedSettings(ctx).first().fullEdgeDragDispersion.toString() },
        writeRaw = { ctx, raw ->
            val current = SettingsManager.getLiquidGlassAdvancedSettings(ctx).first()
            SettingsManager.setLiquidGlassAdvancedSettings(ctx, current.copy(fullEdgeDragDispersion = raw == "true"))
        },
    ),
)

private fun buildHapticFoldableAndAppParamControls(): List<NativeSettingControl> = listOf(
    NativeSettingControl(
        settingId = HAPTIC_TEXTURE_SETTING_ID,
        title = "触感反馈质感",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("CRISP_TIGHT", "清脆紧致", listOf("crisp", "清脆", "干脆", "强")),
                NativeSettingOption("SOFT_BALANCED", "柔和平衡", listOf("soft", "柔和", "轻柔", "温和")),
            )
        ),
        keywords = listOf("震动质感", "震动强度", "马达手感", "清脆紧致", "柔和平衡", "触感力度"),
        describeEffect = { raw ->
            if (raw == "SOFT_BALANCED") "将全局振动手感调整为更柔和轻盈的「柔和平衡」"
            else "将全局振动手感调整为短促清晰的「清脆紧致」"
        },
        readRaw = { ctx -> SettingsManager.getHapticTexture(ctx).first().name },
        writeRaw = { ctx, raw ->
            val texture = AppHapticTexture.entries.first { it.name == raw }
            SettingsManager.setHapticTexture(ctx, texture)
        },
    ),
    NativeSettingControl(
        settingId = "animation.foldable_unfold_effect_intensity",
        title = "折叠屏展开流光强度",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("GENTLE", "轻柔", listOf("gentle", "轻柔", "低")),
                NativeSettingOption("STANDARD", "标准", listOf("standard", "标准", "默认")),
                NativeSettingOption("RICH", "浓郁", listOf("rich", "浓郁", "高", "明显")),
            )
        ),
        keywords = listOf("折叠屏动效强度", "展开流光", "折叠屏霜雾"),
        describeEffect = { raw -> "将折叠屏展开时的过渡流光强度设为「$raw」" },
        readRaw = { ctx -> SettingsManager.getFoldableUnfoldEffectIntensity(ctx).first().name },
        writeRaw = { ctx, raw ->
            val intensity = FoldableUnfoldFrostIntensity.entries.first { it.name == raw }
            SettingsManager.setFoldableUnfoldEffectIntensity(ctx, intensity)
        },
    ),
    NativeSettingControl(
        settingId = "animation.foldable_unfold_effect_mode",
        title = "折叠屏展开动画模式",
        category = SettingsRootCategory.ANIMATION_HAPTICS,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("AUTO", "智能自动", listOf("auto", "自动")),
                NativeSettingOption("SYMMETRIC", "对称双折", listOf("symmetric", "对称", "双折")),
                NativeSettingOption("SINGLE_LEFT", "单侧左折", listOf("single_left", "左侧", "左折")),
                NativeSettingOption("SINGLE_RIGHT", "单侧右折", listOf("single_right", "右侧", "右折")),
            )
        ),
        keywords = listOf("折叠屏模式", "展开模式", "对称双折", "单侧翻页"),
        describeEffect = { raw -> "将折叠屏展开过渡动画模式设为「$raw」" },
        readRaw = { ctx -> SettingsManager.getFoldableUnfoldEffectMode(ctx).first().name },
        writeRaw = { ctx, raw ->
            val mode = FoldableUnfoldFoldMode.entries.first { it.name == raw }
            SettingsManager.setFoldableUnfoldEffectMode(ctx, mode)
        },
    ),
    NativeSettingControl(
        settingId = "playback.gesture_sensitivity",
        title = "播放器手势灵敏度",
        category = SettingsRootCategory.FULLSCREEN_GESTURE,
        valueKind = NativeSettingValueKind.FloatRangeKind(min = 0.5f, max = 2.0f, decimals = 2, unit = "x"),
        keywords = listOf("手势灵敏度", "滑动灵敏度", "亮度音量灵敏度", "快进灵敏度"),
        describeEffect = { raw -> "将播放器滑动调节手势灵敏度调整为 ${raw}x" },
        readRaw = { ctx ->
            formatCanonicalFloat(SettingsManager.getGestureSensitivity(ctx).first().toDouble(), decimals = 2)
        },
        writeRaw = { ctx, raw -> SettingsManager.setGestureSensitivity(ctx, raw.toFloat()) },
    ),
    NativeSettingControl(
        settingId = "playback.seek_forward_seconds",
        title = "双击快进秒数",
        category = SettingsRootCategory.FULLSCREEN_GESTURE,
        valueKind = NativeSettingValueKind.IntRangeKind(min = 1, max = 60, step = 1, unit = " 秒"),
        keywords = listOf("快进秒数", "双击快进时长", "前进秒数"),
        describeEffect = { raw -> "将双击右侧快进的步长设为 $raw 秒" },
        readRaw = { ctx -> SettingsManager.getSeekForwardSeconds(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setSeekForwardSeconds(ctx, raw.toInt()) },
    ),
    NativeSettingControl(
        settingId = "playback.seek_backward_seconds",
        title = "双击快退秒数",
        category = SettingsRootCategory.FULLSCREEN_GESTURE,
        valueKind = NativeSettingValueKind.IntRangeKind(min = 1, max = 60, step = 1, unit = " 秒"),
        keywords = listOf("快退秒数", "双击后退时长", "后退秒数"),
        describeEffect = { raw -> "将双击左侧快退的步长设为 $raw 秒" },
        readRaw = { ctx -> SettingsManager.getSeekBackwardSeconds(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setSeekBackwardSeconds(ctx, raw.toInt()) },
    ),
    NativeSettingControl(
        settingId = "playback.long_press_speed",
        title = "长按加速倍速",
        category = SettingsRootCategory.FULLSCREEN_GESTURE,
        valueKind = NativeSettingValueKind.FloatRangeKind(
            min = LONG_PRESS_SPEED_MIN,
            max = LONG_PRESS_SPEED_MAX,
            decimals = 2,
            unit = "x",
        ),
        keywords = listOf("长按倍速", "长按加速", "三倍速", "二倍速"),
        describeEffect = { raw -> "将播放器长按屏幕临时加速倍速设为 ${raw}x" },
        readRaw = { ctx ->
            formatCanonicalFloat(SettingsManager.getLongPressSpeed(ctx).first().toDouble(), decimals = 2)
        },
        writeRaw = { ctx, raw -> SettingsManager.setLongPressSpeed(ctx, raw.toFloat()) },
    ),
    NativeSettingControl(
        settingId = "playback.video_codec",
        title = "优先视频编码",
        category = SettingsRootCategory.VIDEO_DECODER,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("avc1", "AVC (H.264)", listOf("avc", "h264", "h.264", "兼容")),
                NativeSettingOption("hev1", "HEVC (H.265)", listOf("hevc", "h265", "h.265", "默认")),
                NativeSettingOption("av01", "AV1", listOf("av1", "省流量编码")),
            )
        ),
        keywords = listOf("视频编码", "编码格式", "AV1", "HEVC", "H265", "AVC", "H264"),
        describeEffect = { raw -> "将视频优先解码编码格式切换为 ${raw.uppercase(Locale.ROOT)}" },
        readRaw = { ctx -> SettingsManager.getVideoCodec(ctx).first() },
        writeRaw = { ctx, raw -> SettingsManager.setVideoCodec(ctx, raw) },
    ),
    NativeSettingControl(
        settingId = "playback.completion_behavior",
        title = "视频播完后行为",
        category = SettingsRootCategory.PLAYBACK_QUALITY,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("CONTINUE_CURRENT_LOGIC", "自动连播", listOf("auto", "连播", "自动连播")),
                NativeSettingOption("STOP_AFTER_CURRENT", "播完暂停", listOf("stop", "暂停", "播完停止")),
                NativeSettingOption("PLAY_IN_ORDER", "顺序播放", listOf("order", "顺序")),
                NativeSettingOption("REPEAT_ONE", "单个循环", listOf("repeat", "单曲循环", "洗脑循环", "循环")),
                NativeSettingOption("LOOP_PLAYLIST", "列表循环", listOf("loop", "列表循环")),
            )
        ),
        keywords = listOf("播完行为", "单曲循环", "洗脑循环", "播完暂停", "列表循环"),
        describeEffect = { raw -> "将视频播放完毕后的默认行为切换为「$raw」" },
        readRaw = { ctx -> SettingsManager.getPlaybackCompletionBehavior(ctx).first().name },
        writeRaw = { ctx, raw ->
            val behavior = PlaybackCompletionBehavior.entries.first { it.name == raw }
            SettingsManager.setPlaybackCompletionBehavior(ctx, behavior)
        },
    ),
    NativeSettingControl(
        settingId = ContentDisplaySetting.PLAYER_CONTROLS_TIMEOUT,
        title = "播控栏自动隐藏时长",
        category = SettingsRootCategory.PLAYBACK_QUALITY,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("-1", "始终显示（不自动隐藏）", listOf("never", "常显", "不隐藏")),
                NativeSettingOption("0", "默认时长", listOf("default", "默认")),
                NativeSettingOption("8", "8 秒", listOf("8s", "8秒")),
                NativeSettingOption("15", "15 秒", listOf("15s", "15秒")),
                NativeSettingOption("30", "30 秒", listOf("30s", "30秒")),
            )
        ),
        keywords = listOf("播控栏隐藏", "控制栏超时", "控制条常显"),
        describeEffect = { raw ->
            if (raw == "-1") "播控栏将保持常显，不再自动隐藏"
            else if (raw == "0") "播控栏恢复默认自动隐藏时长"
            else "播控栏在无操作 $raw 秒后自动隐藏"
        },
        readRaw = { ctx -> ContentDisplayPreferences.playerControlsTimeout(ctx).first().toString() },
        writeRaw = { ctx, raw -> ContentDisplayPreferences.setPlayerControlsTimeout(ctx, raw.toInt()) },
    ),
    NativeSettingControl(
        settingId = ContentDisplaySetting.DANMAKU_REFRESH,
        title = "弹幕刷新率策略",
        category = SettingsRootCategory.COMMENTS_CONTENT,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("0", "智能自动", listOf("auto", "自动")),
                NativeSettingOption("1", "省电优先", listOf("power_saving", "省电", "低帧率")),
                NativeSettingOption("2", "高刷丝滑", listOf("smooth", "高刷", "丝滑", "120hz")),
            )
        ),
        keywords = listOf("弹幕刷新率", "弹幕高刷", "弹幕帧率", "弹幕省电"),
        describeEffect = { raw ->
            when (raw) {
                "1" -> "弹幕渲染采用省电优先刷新策略，降低高刷耗电"
                "2" -> "弹幕渲染采用高刷丝滑模式，滚动更顺畅"
                else -> "弹幕刷新率恢复智能自动策略"
            }
        },
        readRaw = { ctx -> ContentDisplayPreferences.danmakuRefreshMode(ctx).first().toString() },
        writeRaw = { ctx, raw -> ContentDisplayPreferences.setDanmakuRefreshMode(ctx, raw.toInt()) },
    ),
    NativeSettingControl(
        settingId = "playback.video_ambient_strength",
        title = "视频环境光氛围强度",
        category = SettingsRootCategory.PLAYBACK_QUALITY,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("0", "柔和", listOf("soft", "柔和", "轻")),
                NativeSettingOption("1", "标准", listOf("standard", "标准", "中")),
                NativeSettingOption("2", "浓郁", listOf("strong", "浓郁", "强")),
            )
        ),
        keywords = listOf("环境光", "视频氛围光", "光晕强度"),
        describeEffect = { raw -> "将视频播放器周围的环境光氛围强度设为档位 $raw" },
        readRaw = { ctx -> SettingsManager.getVideoAmbientSettings(ctx).first().strength.toString() },
        writeRaw = { ctx, raw -> SettingsManager.setVideoAmbientStrength(ctx, raw.toInt()) },
    ),
    NativeSettingControl(
        settingId = "appearance.grid_column_count",
        title = "首页网格列数",
        category = SettingsRootCategory.HOME_RECOMMENDATION,
        valueKind = NativeSettingValueKind.IntRangeKind(min = 0, max = 7, step = 1, unit = " 列", zeroLabel = "自动"),
        keywords = listOf("网格列数", "双列", "单列", "三列", "卡片列数", "首页列数"),
        describeEffect = { raw ->
            if (raw == "0") "首页视频网格列数恢复按屏幕宽度自动适配"
            else "将首页视频网格列数设为 $raw 列"
        },
        readRaw = { ctx -> SettingsManager.getGridColumnCount(ctx).first().toString() },
        writeRaw = { ctx, raw -> SettingsManager.setGridColumnCount(ctx, raw.toInt()) },
    ),
    NativeSettingControl(
        settingId = ContentDisplaySetting.DARK_DIM,
        title = "深色模式图片压暗",
        category = SettingsRootCategory.APPEARANCE_THEME,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("0", "关闭（0%）", listOf("off", "关闭", "0%")),
                NativeSettingOption("10", "轻度压暗（10%）", listOf("10%", "轻度")),
                NativeSettingOption("20", "中度压暗（20%）", listOf("20%", "中度")),
                NativeSettingOption("30", "深度压暗（30%）", listOf("30%", "深度")),
            )
        ),
        keywords = listOf("图片压暗", "深色压暗", "封面压暗", "护眼压暗"),
        describeEffect = { raw ->
            if (raw == "0") "深色模式下保持图片原始亮度，不再额外压暗"
            else "深色模式下自动将封面与图片压暗 $raw%，减少夜间刺眼感"
        },
        readRaw = { ctx -> ContentDisplayPreferences.images(ctx).first().darkDimPercent.toString() },
        writeRaw = { ctx, raw ->
            ContentDisplayPreferences.setImage(ctx, ContentDisplayPreferences.darkDimKey, raw.toInt())
        },
    ),
    NativeSettingControl(
        settingId = "navigation.phone_dock_placement",
        title = "手机导航栏位置",
        category = SettingsRootCategory.NAVIGATION_INTERACTION,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("horizontal", "底部横栏", listOf("bottom", "底部", "横栏")),
                NativeSettingOption("left", "左侧竖栏", listOf("左侧", "左手", "左竖栏")),
                NativeSettingOption("right", "右侧竖栏", listOf("右侧", "右手", "右竖栏")),
            )
        ),
        keywords = listOf("手机导航栏位置", "竖直Dock", "左侧竖栏", "右侧竖栏", "单手导航"),
        describeEffect = { raw -> "将手机端导航栏位置调整为「$raw」" },
        readRaw = { ctx -> SettingsManager.getAppNavigationSettings(ctx).first().phoneDockPlacement.value },
        writeRaw = { ctx, raw ->
            NavigationSettingsStore.setPhoneDockPlacement(ctx, PhoneDockPlacement.fromValue(raw))
        },
    ),
    NativeSettingControl(
        settingId = "navigation.tablet_sidebar_placement",
        title = "大屏侧边导航栏位置",
        category = SettingsRootCategory.NAVIGATION_INTERACTION,
        valueKind = NativeSettingValueKind.ChoiceKind(
            listOf(
                NativeSettingOption("left", "左侧", listOf("左", "左边")),
                NativeSettingOption("right", "右侧", listOf("右", "右边")),
            )
        ),
        keywords = listOf("侧边栏位置", "平板侧边栏", "大屏导航位置"),
        describeEffect = { raw -> "将平板/大屏侧边导航栏移动到「$raw」" },
        readRaw = { ctx -> SettingsManager.getAppNavigationSettings(ctx).first().sidebarPlacement.value },
        writeRaw = { ctx, raw ->
            NavigationSettingsStore.setSidebarPlacement(ctx, SidebarPlacement.fromValue(raw))
        },
    ),
)
