package com.android.purebilibili.feature.onboarding

import android.content.Context
import com.android.purebilibili.core.store.BottomBarSearchAutoExpandMode
import com.android.purebilibili.core.store.HomeTopLayoutOrder
import com.android.purebilibili.core.store.DEFAULT_CARD_TRANSITION_ENABLED
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.SkeletonSettingsStore
import com.android.purebilibili.core.store.applyOnboardingRecommendedUiStyle
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

enum class OnboardingSettingsProfile(
    val title: String,
    val subtitle: String
) {
    RECOMMENDED(
        title = localizedString(R.string.w15_ob_preset_rec, "推荐默认"),
        subtitle = localizedString(R.string.w15_ob_preset_rec_sub, "MD3 跟随系统、原生底栏、五个纯文字顶部标签，默认轻量动效")
    ),
    PERFORMANCE(
        title = localizedString(R.string.w15_ob_preset_smooth, "流畅优先"),
        subtitle = localizedString(R.string.w15_ob_preset_smooth_sub, "原生材质与底栏，关闭一镜到底与入场动效，减少视觉开销")
    ),
    DATA_SAVER(
        title = localizedString(R.string.w15_ob_preset_saver, "省流量"),
        subtitle = localizedString(R.string.w15_ob_preset_saver_sub, "移动网络自动省流量，封面更克制")
    )
}

data class OnboardingSettingsGuidePreset(
    val profile: OnboardingSettingsProfile,
    val bottomBarFloating: Boolean,
    val bottomBarLiquidGlassEnabled: Boolean,
    val androidNativeLiquidGlassEnabled: Boolean,
    val bottomBarSearchEnabled: Boolean,
    val topTabLabelMode: Int,
    val topTabOrderIds: List<String>,
    val topTabVisibleIds: Set<String>,
    val homeTopLayoutOrder: HomeTopLayoutOrder,
    val dataSaverMode: SettingsManager.DataSaverMode,
    val lowQualityHomeCoverInDataSaver: Boolean,
    val cardTransitionEnabled: Boolean,
    val uiEntranceAnimationEnabled: Boolean = true,
    val summaryLines: List<String>
)

private val DEFAULT_ONBOARDING_TOP_TAB_IDS = listOf(
    "RECOMMEND",
    "FOLLOW",
    "POPULAR",
    "LIVE",
    "GAME"
)

fun resolveOnboardingSettingsGuidePreset(
    profile: OnboardingSettingsProfile
): OnboardingSettingsGuidePreset {
    val baseSummary = listOf(
        localizedString(R.string.w15_ob_s_md3, "默认使用 MD3 / Material 3"),
        localizedString(R.string.w15_ob_s_native, "使用原生材质和底栏，液态玻璃按需开启"),
        localizedString(R.string.w15_ob_s_tabs, "首页顶部标签纯文字显示 5 个"),
    )
    val standardMotionLine = localizedString(R.string.w15_ob_s_nomotion, "开启一镜到底，关闭直播实时画面过渡和加载占位动效")
    return when (profile) {
        OnboardingSettingsProfile.RECOMMENDED -> OnboardingSettingsGuidePreset(
            profile = profile,
            bottomBarFloating = false,
            bottomBarLiquidGlassEnabled = false,
            androidNativeLiquidGlassEnabled = false,
            bottomBarSearchEnabled = false,
            topTabLabelMode = SettingsManager.TopTabLabelMode.TEXT_ONLY,
            topTabOrderIds = DEFAULT_ONBOARDING_TOP_TAB_IDS,
            topTabVisibleIds = DEFAULT_ONBOARDING_TOP_TAB_IDS.toSet(),
            homeTopLayoutOrder = HomeTopLayoutOrder.SEARCH_THEN_TABS,
            dataSaverMode = SettingsManager.DataSaverMode.OFF,
            lowQualityHomeCoverInDataSaver = false,
            cardTransitionEnabled = DEFAULT_CARD_TRANSITION_ENABLED,
            uiEntranceAnimationEnabled = true,
            summaryLines = baseSummary + standardMotionLine,
        )

        OnboardingSettingsProfile.PERFORMANCE -> OnboardingSettingsGuidePreset(
            profile = profile,
            bottomBarFloating = false,
            bottomBarLiquidGlassEnabled = false,
            androidNativeLiquidGlassEnabled = false,
            bottomBarSearchEnabled = false,
            topTabLabelMode = SettingsManager.TopTabLabelMode.TEXT_ONLY,
            topTabOrderIds = DEFAULT_ONBOARDING_TOP_TAB_IDS,
            topTabVisibleIds = DEFAULT_ONBOARDING_TOP_TAB_IDS.toSet(),
            homeTopLayoutOrder = HomeTopLayoutOrder.SEARCH_THEN_TABS,
            dataSaverMode = SettingsManager.DataSaverMode.OFF,
            lowQualityHomeCoverInDataSaver = false,
            cardTransitionEnabled = false,
            uiEntranceAnimationEnabled = false,
            summaryLines = baseSummary + "关闭一镜到底、页面入场淡入与模糊特效，优先保证流畅",
        )

        OnboardingSettingsProfile.DATA_SAVER -> OnboardingSettingsGuidePreset(
            profile = profile,
            bottomBarFloating = false,
            bottomBarLiquidGlassEnabled = false,
            androidNativeLiquidGlassEnabled = false,
            bottomBarSearchEnabled = false,
            topTabLabelMode = SettingsManager.TopTabLabelMode.TEXT_ONLY,
            topTabOrderIds = DEFAULT_ONBOARDING_TOP_TAB_IDS,
            topTabVisibleIds = DEFAULT_ONBOARDING_TOP_TAB_IDS.toSet(),
            homeTopLayoutOrder = HomeTopLayoutOrder.SEARCH_THEN_TABS,
            dataSaverMode = SettingsManager.DataSaverMode.MOBILE_ONLY,
            lowQualityHomeCoverInDataSaver = true,
            cardTransitionEnabled = DEFAULT_CARD_TRANSITION_ENABLED,
            uiEntranceAnimationEnabled = true,
            summaryLines = baseSummary + standardMotionLine +
                localizedString(R.string.w15_ob_s_lowres, "省流量时封面使用低清晰度"),
        )
    }
}

suspend fun applyOnboardingSettingsGuidePreset(
    context: Context,
    profile: OnboardingSettingsProfile
) {
    val preset = resolveOnboardingSettingsGuidePreset(profile)
    applyOnboardingRecommendedUiStyle(context)
    SettingsManager.setBottomBarFloating(context, preset.bottomBarFloating)
    SettingsManager.setBottomBarLiquidGlassEnabled(context, preset.bottomBarLiquidGlassEnabled)
    SettingsManager.setAndroidNativeLiquidGlassEnabled(
        context,
        preset.androidNativeLiquidGlassEnabled
    )
    SettingsManager.setBottomBarSearchEnabled(context, preset.bottomBarSearchEnabled)
    SettingsManager.setTopTabLabelMode(context, preset.topTabLabelMode)
    SettingsManager.setTopTabOrder(context, preset.topTabOrderIds)
    SettingsManager.setTopTabVisibleTabs(context, preset.topTabVisibleIds)
    SettingsManager.setHomeTopLayoutOrder(context, preset.homeTopLayoutOrder)
    SettingsManager.setDataSaverMode(context, preset.dataSaverMode)
    SettingsManager.setLowQualityHomeCoverInDataSaver(
        context = context,
        value = preset.lowQualityHomeCoverInDataSaver
    )
    SettingsManager.setCardTransitionEnabled(context, preset.cardTransitionEnabled)
    // 三种首次引导方案均保持原生材质，玻璃开关按需开启。
    SettingsManager.setLiveSurfaceCardTransitionEnabled(context, false)
    SkeletonSettingsStore.setBreathingEnabled(context, false)
    SettingsManager.setHeaderBlurEnabled(context, false)
    SettingsManager.setBottomBarBlurEnabled(context, false)
    SettingsManager.setVideoTransitionRealtimeBlurEnabled(context, false)
    SettingsManager.setMiuixTransitionBlurEnabled(context, false)
    SettingsManager.setCardAnimationEnabled(context, false)
    SettingsManager.setUiEntranceAnimationEnabled(context, preset.uiEntranceAnimationEnabled)
    SettingsManager.setHomeHeroCarouselEnabled(context, false)
    SettingsManager.setHomeHeroCarouselAutoplayEnabled(context, false)
}
