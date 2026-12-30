// 文件路径: feature/settings/SettingsViewModel.kt
package com.android.purebilibili.feature.settings

import android.app.Application
import com.android.purebilibili.core.ui.AppStatusPillBus
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.android.purebilibili.core.store.DEFAULT_APP_ICON_KEY
import com.android.purebilibili.core.store.AppIconAppearance
import com.android.purebilibili.core.store.DEFAULT_CARD_TRANSITION_ENABLED
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.PlaybackPreferencesSettings
import com.android.purebilibili.core.store.BottomBarSearchAutoExpandMode
import com.android.purebilibili.core.store.BottomBarSearchLayoutMode
import com.android.purebilibili.core.store.HomeFeedCardWidthPreset
import com.android.purebilibili.core.store.LiquidGlassMode
import com.android.purebilibili.core.store.LiquidGlassAdvancedSettings
import com.android.purebilibili.core.store.LiquidGlassReadabilityMode
import com.android.purebilibili.core.store.home.LiquidGlassSettingsStore
import com.android.purebilibili.core.store.allManagedAppIconLauncherAliases
import com.android.purebilibili.core.store.resolveDefaultLiquidGlassStrength
import com.android.purebilibili.core.store.resolveLegacyLiquidGlassProgress
import com.android.purebilibili.core.store.resolveLegacyLiquidGlassMode
import com.android.purebilibili.core.store.normalizeAppIconKey
import com.android.purebilibili.core.store.resolveAppIconLauncherAlias
import com.android.purebilibili.core.store.supportsAppIconAppearance
import com.android.purebilibili.core.theme.AppFontWeightPreset
import com.android.purebilibili.core.theme.AppLineHeightPreset
import com.android.purebilibili.core.theme.AppReadingFontSizePreset
import com.android.purebilibili.core.theme.AppFontSizePreset
import com.android.purebilibili.core.theme.AppUiScalePreset
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.ui.AppIconStyle
import com.android.purebilibili.core.ui.AppListItemStyle
import com.android.purebilibili.core.ui.blur.BlurIntensity
import com.android.purebilibili.core.util.CacheClearTarget
import com.android.purebilibili.core.util.CacheUtils
import com.android.purebilibili.core.theme.SeedPaletteStyle
import com.materialkolor.Contrast
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.async
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

enum class SettingsDiagnosticsLoadState {
    NOT_LOADED,
    LOADING,
    LOADED,
}

internal fun shouldStartSettingsDiagnostics(
    loadState: SettingsDiagnosticsLoadState,
    jobActive: Boolean,
): Boolean = loadState != SettingsDiagnosticsLoadState.LOADED && !jobActive

@androidx.compose.runtime.Stable
data class SettingsUiState(
    val themeSelection: AppUiStyle = AppUiStyle.MATERIAL3,
    val hwDecode: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.FOLLOW_SYSTEM,
    val darkThemeSchedule: DarkThemeSchedule = DarkThemeSchedule(),
    val darkThemeStyle: DarkThemeStyle = DarkThemeStyle.DEFAULT,
    val appLanguage: AppLanguage = AppLanguage.FOLLOW_SYSTEM,
    val dynamicColor: Boolean = true,
    val md3ColorSource: Md3ColorSource = Md3ColorSource.FOLLOW_WALLPAPER,
    val md3CustomColorHex: String = "#007AFF",
    val seedPaletteStyle: SeedPaletteStyle = SeedPaletteStyle.Standard,
    val colorStyle: PaletteStyle = PaletteStyle.TonalSpot,
    val colorSpec: ColorSpec.SpecVersion = ColorSpec.SpecVersion.SPEC_2025,
    val colorContrast: Contrast = Contrast.Default,
    val appFontSizePreset: AppFontSizePreset = AppFontSizePreset.DEFAULT,
    val appFontWeightPreset: AppFontWeightPreset = AppFontWeightPreset.FOLLOW_THEME,
    val appLineHeightPreset: AppLineHeightPreset = AppLineHeightPreset.STANDARD,
    val appReadingFontSizePreset: AppReadingFontSizePreset = AppReadingFontSizePreset.FOLLOW_APP,
    val appFontFileName: String = "",
    val appFontDisplayName: String = "",
    val appUiScalePreset: AppUiScalePreset = AppUiScalePreset.STANDARD,
    val appDpiOverridePercent: Int = 0,
    val bgPlay: Boolean = false,
    val gestureSensitivity: Float = 1.0f,
    val themeColorIndex: Int = 0,
    val appIcon: String = DEFAULT_APP_ICON_KEY,
    val appIconStyle: AppIconStyle = AppIconStyle.AUTO,
    val appListItemStyle: AppListItemStyle = AppListItemStyle.AUTO,
    val isBottomBarFloating: Boolean = false,
    val bottomBarLabelMode: Int = 0,  // 0=图标+文字, 1=仅图标, 2=仅文字
    val headerBlurEnabled: Boolean = false,
    val progressiveTopBlurEnabled: Boolean = false,
    val progressiveTopFadeEnabled: Boolean = true,
    val bottomBarBlurEnabled: Boolean = false,
    val blurIntensity: BlurIntensity = BlurIntensity.THIN,  //  模糊强度
    val displayMode: Int = 0,
    val cardAnimationEnabled: Boolean = false,     //  卡片进场动画（默认关闭）
    val cardTransitionEnabled: Boolean = DEFAULT_CARD_TRANSITION_ENABLED,
    val smartVisualGuardEnabled: Boolean = false, // [Retired] 智能流畅优先已下线
    val cacheSize: String = localizedString(R.string.w16a_calculating_dots, "计算中…"),
    val cacheBreakdown: CacheUtils.CacheBreakdown? = null,  //  详细缓存统计
    val installedApkSha256: String? = null,
    val currentReleaseEvidence: AppUpdateCheckResult? = null,
    val diagnosticsLoadState: SettingsDiagnosticsLoadState =
        SettingsDiagnosticsLoadState.NOT_LOADED,
    //  实验性功能
    val auto1080p: Boolean = true,
    val autoSkipOpEd: Boolean = false,
    val prefetchVideo: Boolean = false,
    val doubleTapLike: Boolean = true,

    //  空降助手
    val sponsorBlockEnabled: Boolean = false,
    val sponsorBlockAutoSkip: Boolean = true,
    // [新增] 触感反馈
    val hapticFeedbackEnabled: Boolean = true,
    val topBarLiquidGlassEnabled: Boolean = false,
    val homeSearchLiquidGlassEnabled: Boolean = false,
    val bottomBarLiquidGlassEnabled: Boolean = false,
    val bottomBarSearchEnabled: Boolean = false,
    val bottomBarSearchAutoExpandMode: BottomBarSearchAutoExpandMode =
        BottomBarSearchAutoExpandMode.EXPAND_AT_HOME_TOP,
    val bottomBarSearchLayoutMode: BottomBarSearchLayoutMode =
        BottomBarSearchLayoutMode.FULL_DOCK,
    val androidNativeLiquidGlassEnabled: Boolean = false,
    val liquidGlassStyle: com.android.purebilibili.core.store.LiquidGlassStyle = com.android.purebilibili.core.store.LiquidGlassStyle.CLASSIC, // [New]
    val liquidGlassMode: LiquidGlassMode = LiquidGlassMode.BALANCED,
    val liquidGlassStrength: Float = 0.52f,
    val liquidGlassProgress: Float = 0.5f,
    // [New] 平板导航模式
    val tabletUseSidebar: Boolean = false,
    val isHeaderCollapseEnabled: Boolean = true,
    val gridColumnCount: Int = 0, // [New]
    val homeFeedCardWidthPreset: HomeFeedCardWidthPreset = HomeFeedCardWidthPreset.AUTO
) {
    val isLiquidGlassEnabled: Boolean
        get() = androidNativeLiquidGlassEnabled
}

// 内部数据类，用于分批合并流
private data class CoreSettings(
    val themeSelection: AppUiStyle,
    val hwDecode: Boolean,
    val themeMode: AppThemeMode,
    val darkThemeSchedule: DarkThemeSchedule,
    val darkThemeStyle: DarkThemeStyle,
    val appLanguage: AppLanguage,
    val dynamicColor: Boolean,
    val md3ColorSource: Md3ColorSource,
    val md3CustomColorHex: String,
    val seedPaletteStyle: SeedPaletteStyle,
    val colorStyle: PaletteStyle,
    val colorSpec: ColorSpec.SpecVersion,
    val colorContrast: Contrast,
    val bgPlay: Boolean
)

data class ExtraSettings(
    val gestureSensitivity: Float,
    val themeColorIndex: Int,
    val appIcon: String,
    val appIconStyle: AppIconStyle,
    val appListItemStyle: AppListItemStyle,
    val appFontSizePreset: AppFontSizePreset,
    val appFontWeightPreset: AppFontWeightPreset,
    val appLineHeightPreset: AppLineHeightPreset,
    val appReadingFontSizePreset: AppReadingFontSizePreset,
    val appFontFileName: String,
    val appFontDisplayName: String,
    val appUiScalePreset: AppUiScalePreset,
    val appDpiOverridePercent: Int,
    val isBottomBarFloating: Boolean,
    val bottomBarLabelMode: Int,
    val headerBlurEnabled: Boolean,
    val progressiveTopBlurEnabled: Boolean,
    val progressiveTopFadeEnabled: Boolean,
    val bottomBarBlurEnabled: Boolean,
    val blurIntensity: BlurIntensity,  //  添加模糊强度
    val displayMode: Int,
    val cardAnimationEnabled: Boolean,
    val cardTransitionEnabled: Boolean,
    val smartVisualGuardEnabled: Boolean,
    val hapticFeedbackEnabled: Boolean, // [Restored]
    val topBarLiquidGlassEnabled: Boolean = false,
    val homeSearchLiquidGlassEnabled: Boolean = false,
    val bottomBarLiquidGlassEnabled: Boolean = false,
    val bottomBarSearchEnabled: Boolean = false,
    val bottomBarSearchAutoExpandMode: BottomBarSearchAutoExpandMode =
        BottomBarSearchAutoExpandMode.EXPAND_AT_HOME_TOP,
    val bottomBarSearchLayoutMode: BottomBarSearchLayoutMode =
        BottomBarSearchLayoutMode.FULL_DOCK,
    val androidNativeLiquidGlassEnabled: Boolean = false,
    val liquidGlassStyle: com.android.purebilibili.core.store.LiquidGlassStyle, // [New]
    val liquidGlassMode: LiquidGlassMode, // [New]
    val liquidGlassStrength: Float, // [New]
    val liquidGlassProgress: Float, // [New]
    val tabletUseSidebar: Boolean, // [New]
    val isHeaderCollapseEnabled: Boolean,
    val gridColumnCount: Int, // [New]
    val homeFeedCardWidthPreset: HomeFeedCardWidthPreset
)

private data class BlurSettings(
    val headerBlur: Boolean,
    val progressiveTopBlur: Boolean,
    val progressiveTopFade: Boolean,
    val bottomBarBlur: Boolean,
    val blurIntensity: BlurIntensity
)


//  实验性功能设置
data class ExperimentalSettings(
    val auto1080p: Boolean,
    val autoSkipOpEd: Boolean,
    val prefetchVideo: Boolean,
    val doubleTapLike: Boolean,
    //  空降助手
    val sponsorBlockEnabled: Boolean,
    val sponsorBlockAutoSkip: Boolean
)

private data class BaseSettings(
    val themeSelection: AppUiStyle,
    val hwDecode: Boolean,
    val themeMode: AppThemeMode,
    val darkThemeSchedule: DarkThemeSchedule,
    val darkThemeStyle: DarkThemeStyle,
    val appLanguage: AppLanguage,
    val dynamicColor: Boolean,
    val md3ColorSource: Md3ColorSource,
    val md3CustomColorHex: String,
    val seedPaletteStyle: SeedPaletteStyle,
    val colorStyle: PaletteStyle,
    val colorSpec: ColorSpec.SpecVersion,
    val colorContrast: Contrast,
    val appFontSizePreset: AppFontSizePreset,
    val appFontWeightPreset: AppFontWeightPreset,
    val appLineHeightPreset: AppLineHeightPreset,
    val appReadingFontSizePreset: AppReadingFontSizePreset,
    val appFontFileName: String,
    val appFontDisplayName: String,
    val appUiScalePreset: AppUiScalePreset,
    val appDpiOverridePercent: Int,
    val bgPlay: Boolean,
    val gestureSensitivity: Float,
    val themeColorIndex: Int,
    val appIcon: String,
    val appIconStyle: AppIconStyle,
    val appListItemStyle: AppListItemStyle,
    val isBottomBarFloating: Boolean,
    val bottomBarLabelMode: Int,
    val headerBlurEnabled: Boolean,
    val progressiveTopBlurEnabled: Boolean,
    val progressiveTopFadeEnabled: Boolean,
    val bottomBarBlurEnabled: Boolean,
    val blurIntensity: BlurIntensity,  //  模糊强度
    val displayMode: Int, //  新增
    val cardAnimationEnabled: Boolean, //  卡片进场动画
    val cardTransitionEnabled: Boolean, //  卡片过渡动画
    val smartVisualGuardEnabled: Boolean, // [New]
    val hapticFeedbackEnabled: Boolean, // [新增]
    val topBarLiquidGlassEnabled: Boolean,
    val homeSearchLiquidGlassEnabled: Boolean,
    val bottomBarLiquidGlassEnabled: Boolean,
    val bottomBarSearchEnabled: Boolean,
    val bottomBarSearchAutoExpandMode: BottomBarSearchAutoExpandMode,
    val bottomBarSearchLayoutMode: BottomBarSearchLayoutMode,
    val androidNativeLiquidGlassEnabled: Boolean,
    val liquidGlassStyle: com.android.purebilibili.core.store.LiquidGlassStyle, // [New]
    val liquidGlassMode: LiquidGlassMode, // [New]
    val liquidGlassStrength: Float, // [New]
    val liquidGlassProgress: Float, // [New]
    val tabletUseSidebar: Boolean, // [New]
    val isHeaderCollapseEnabled: Boolean,
    val gridColumnCount: Int, // [New]
    val homeFeedCardWidthPreset: HomeFeedCardWidthPreset
)

private fun <T> Flow<T>.asAnyFlow(): Flow<Any?> = map { it }


class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    val searchHistory = com.android.purebilibili.core.store.SettingsSearchHistoryStore.observe(application)

    fun recordSearchQuery(query: String) {
        viewModelScope.launch {
            if (!SettingsManager.getPrivacyModeEnabled(getApplication()).first()) {
                com.android.purebilibili.core.store.SettingsSearchHistoryStore.record(getApplication(), query)
            }
        }
    }

    fun deleteSearchHistory(query: String) {
        viewModelScope.launch {
            com.android.purebilibili.core.store.SettingsSearchHistoryStore.delete(getApplication(), query)
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            com.android.purebilibili.core.store.SettingsSearchHistoryStore.clear(getApplication())
        }
    }

    private val context = application.applicationContext

    // 设置目的地退出不取消已接受的编辑；串行写入保持连续操作的提交顺序。
    private val navigationEditMutex = Mutex()

    fun saveBottomBarConfiguration(order: List<String>, visible: Set<String>) {
        val savedOrder = order.toList()
        val savedVisible = visible.toSet()
        viewModelScope.launch {
            navigationEditMutex.withLock {
                SettingsManager.setBottomBarConfiguration(context, savedOrder, savedVisible)
            }
        }
    }

    fun saveTopTabConfiguration(order: List<String>, visible: Set<String>) {
        val savedOrder = order.toList()
        val savedVisible = visible.toSet()
        viewModelScope.launch {
            navigationEditMutex.withLock {
                SettingsManager.setTopTabConfiguration(context, savedOrder, savedVisible)
            }
        }
    }

    fun saveSearchTabOrder(order: List<String>) {
        val savedOrder = order.toList()
        viewModelScope.launch {
            navigationEditMutex.withLock {
                SettingsManager.setSearchFilterTabOrder(context, savedOrder)
            }
        }
    }

    // 保留跨设置页的最新值；离开设置后停止订阅，重新进入时不重放假默认值。
    internal val playbackPreferences: StateFlow<PlaybackPreferencesSettings?> =
        SettingsManager.getPlaybackPreferencesSettings(context)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private data class DiagnosticsState(
        val installedApkSha256: String? = null,
        val currentReleaseEvidence: AppUpdateCheckResult? = null,
        val loadState: SettingsDiagnosticsLoadState = SettingsDiagnosticsLoadState.NOT_LOADED,
    )

    private data class UiSettingsGroup1(
        val gestureSensitivity: Float,
        val themeColorIndex: Int,
        val appIcon: String,
        val appIconStyle: AppIconStyle,
        val appListItemStyle: AppListItemStyle,
        val appFontSizePreset: AppFontSizePreset,
        val appFontWeightPreset: AppFontWeightPreset,
        val appLineHeightPreset: AppLineHeightPreset,
        val appReadingFontSizePreset: AppReadingFontSizePreset,
        val appFontFileName: String,
        val appFontDisplayName: String,
        val appUiScalePreset: AppUiScalePreset,
        val appDpiOverridePercent: Int
    )

    // 本地状态流：缓存大小
    private val _cacheSize = MutableStateFlow(localizedString(R.string.w16a_calculating_dots, "计算中…"))
    private val _cacheBreakdown = MutableStateFlow<CacheUtils.CacheBreakdown?>(null)
    private val _diagnosticsState = MutableStateFlow(DiagnosticsState())
    private var diagnosticsLoadJob: Job? = null

    //  [核心修复] 分步合并，解决 combine 参数限制报错
    // 第 1 步：合并前 4 个设置
    private val coreSettingsFlow = combine(
        SettingsManager.getUiStyle(context).asAnyFlow(),
        SettingsManager.getHwDecode(context).asAnyFlow(),
        SettingsManager.getThemeMode(context).asAnyFlow(),
        SettingsManager.getDarkThemeStyle(context).asAnyFlow(),
        SettingsManager.getAppLanguage(context).asAnyFlow(),
        SettingsManager.getDynamicColor(context).asAnyFlow(),
        SettingsManager.getMd3ColorSource(context).asAnyFlow(),
        SettingsManager.getMd3CustomColorHex(context).asAnyFlow(),
        SettingsManager.getThemeColorStyle(context).asAnyFlow(),
        SettingsManager.getThemeColorSpec(context).asAnyFlow(),
        SettingsManager.getMiniPlayerMode(context)
            .map { it != SettingsManager.MiniPlayerMode.OFF }
            .asAnyFlow(),
        SettingsManager.getDarkThemeSchedule(context).asAnyFlow(),
        // 新增偏好一律追加到末尾：这里按下标取值，插在中间会让后面所有项错位。
        SettingsManager.getThemeColorContrast(context).asAnyFlow(),
        SettingsManager.getSeedPaletteStyle(context).asAnyFlow()
    ) { values ->
        CoreSettings(
            themeSelection = values[0] as AppUiStyle,
            hwDecode = values[1] as Boolean,
            themeMode = values[2] as AppThemeMode,
            darkThemeSchedule = values[11] as DarkThemeSchedule,
            darkThemeStyle = values[3] as DarkThemeStyle,
            appLanguage = values[4] as AppLanguage,
            dynamicColor = values[5] as Boolean,
            md3ColorSource = values[6] as Md3ColorSource,
            md3CustomColorHex = values[7] as String,
            seedPaletteStyle = values[13] as SeedPaletteStyle,
            colorStyle = values[8] as PaletteStyle,
            colorSpec = values[9] as ColorSpec.SpecVersion,
            colorContrast = values[12] as Contrast,
            bgPlay = values[10] as Boolean
        )
    }
    
    // 第 2 步：合并界面设置 (分两组，每组最多5个)
    private val uiSettingsFlow1 = combine(
        SettingsManager.getGestureSensitivity(context).asAnyFlow(),
        SettingsManager.getThemeColorIndex(context).asAnyFlow(),
        SettingsManager.getAppIcon(context).asAnyFlow(),
        SettingsManager.getAppIconStyle(context).asAnyFlow(),
        SettingsManager.getAppListItemStyle(context).asAnyFlow(),
        SettingsManager.getAppFontSizePreset(context).asAnyFlow(),
        SettingsManager.getAppFontWeightPreset(context).asAnyFlow(),
        SettingsManager.getAppLineHeightPreset(context).asAnyFlow(),
        SettingsManager.getAppReadingFontSizePreset(context).asAnyFlow(),
        SettingsManager.getAppFontFileName(context).asAnyFlow(),
        SettingsManager.getAppFontDisplayName(context).asAnyFlow(),
        SettingsManager.getAppUiScalePreset(context).asAnyFlow(),
        SettingsManager.getAppDpiOverridePercent(context).asAnyFlow()
    ) { values ->
        UiSettingsGroup1(
            gestureSensitivity = values[0] as Float,
            themeColorIndex = values[1] as Int,
            appIcon = values[2] as String,
            appIconStyle = values[3] as AppIconStyle,
            appListItemStyle = values[4] as AppListItemStyle,
            appFontSizePreset = values[5] as AppFontSizePreset,
            appFontWeightPreset = values[6] as AppFontWeightPreset,
            appLineHeightPreset = values[7] as AppLineHeightPreset,
            appReadingFontSizePreset = values[8] as AppReadingFontSizePreset,
            appFontFileName = values[9] as String,
            appFontDisplayName = values[10] as String,
            appUiScalePreset = values[11] as AppUiScalePreset,
            appDpiOverridePercent = values[12] as Int
        )
    }
    
    private val uiSettingsFlow2 = combine(
        SettingsManager.getBottomBarFloating(context).asAnyFlow(),
        SettingsManager.getBottomBarLabelMode(context).asAnyFlow(),
        SettingsManager.getDisplayMode(context).asAnyFlow(),
        SettingsManager.getCardAnimationEnabled(context).asAnyFlow(), // [Restored]
        SettingsManager.getCardTransitionEnabled(context).asAnyFlow(),
        SettingsManager.getSmartVisualGuardEnabled(context).asAnyFlow(), // [New]
        SettingsManager.getHapticFeedbackEnabled(context).asAnyFlow(), // [新增]
        SettingsManager.getTopBarLiquidGlassEnabled(context).asAnyFlow(),
        SettingsManager.getHomeSearchLiquidGlassEnabled(context).asAnyFlow(),
        SettingsManager.getBottomBarLiquidGlassEnabled(context).asAnyFlow(),
        SettingsManager.getBottomBarSearchEnabled(context).asAnyFlow(),
        SettingsManager.getBottomBarSearchAutoExpandMode(context).asAnyFlow(),
        SettingsManager.getBottomBarSearchLayoutMode(context).asAnyFlow(),
        SettingsManager.getAndroidNativeLiquidGlassEnabled(context).asAnyFlow(),
        SettingsManager.getLiquidGlassStyle(context).asAnyFlow(), // [New]
        SettingsManager.getLiquidGlassMode(context).asAnyFlow(), // [New]
        SettingsManager.getLiquidGlassStrength(context).asAnyFlow(), // [New]
        SettingsManager.getLiquidGlassProgress(context).asAnyFlow(), // [New]
        SettingsManager.getTabletUseSidebar(context).asAnyFlow(), // [New]
        SettingsManager.getHeaderCollapseEnabled(context).asAnyFlow(),
        SettingsManager.getGridColumnCount(context).asAnyFlow(), // [New]
        SettingsManager.getHomeFeedCardWidthPreset(context).asAnyFlow()
    ) { values ->
        val isBottomBarFloating = values[0] as Boolean
        val labelMode = values[1] as Int
        val displayMode = values[2] as Int
        val cardAnimation = values[3] as Boolean
        val cardTransition = values[4] as Boolean
        val smartVisualGuard = values[5] as Boolean
        val hapticFeedback = values[6] as Boolean
        val topBarLiquidGlass = values[7] as Boolean
        val homeSearchLiquidGlass = values[8] as Boolean
        val bottomBarLiquidGlass = values[9] as Boolean
        val bottomBarSearch = values[10] as Boolean
        val bottomBarSearchAutoExpandMode = values[11] as BottomBarSearchAutoExpandMode
        val bottomBarSearchLayoutMode = values[12] as BottomBarSearchLayoutMode
        val androidNativeLiquidGlass = values[13] as Boolean
        val liquidGlassStyle = values[14] as com.android.purebilibili.core.store.LiquidGlassStyle
        val liquidGlassMode = values[15] as LiquidGlassMode
        val liquidGlassStrength = values[16] as Float
        val liquidGlassProgress = values[17] as Float
        val tabletUseSidebar = values[18] as Boolean
        val headerCollapse = values[19] as Boolean
        val gridColumnCount = values[20] as Int
        val homeFeedCardWidthPreset = values[21] as HomeFeedCardWidthPreset
        
        data class Ui2(
            val f: Boolean,
            val l: Int,
            val d: Int,
            val ca: Boolean,
            val ct: Boolean,
            val svg: Boolean,
            val h: Boolean,
            val tlg: Boolean,
            val hslg: Boolean,
            val blg: Boolean,
            val bbs: Boolean,
            val bbsam: BottomBarSearchAutoExpandMode,
            val bbslm: BottomBarSearchLayoutMode,
            val anlg: Boolean,
            val lgs: com.android.purebilibili.core.store.LiquidGlassStyle,
            val lgm: LiquidGlassMode,
            val lgt: Float,
            val lgp: Float,
            val tus: Boolean,
            val hc: Boolean,
            val gcc: Int,
            val hfcwp: HomeFeedCardWidthPreset
        )
        Ui2(
            isBottomBarFloating,
            labelMode,
            displayMode,
            cardAnimation,
            cardTransition,
            smartVisualGuard,
            hapticFeedback,
            topBarLiquidGlass,
            homeSearchLiquidGlass,
            bottomBarLiquidGlass,
            bottomBarSearch,
            bottomBarSearchAutoExpandMode,
            bottomBarSearchLayoutMode,
            androidNativeLiquidGlass,
            liquidGlassStyle,
            liquidGlassMode,
            liquidGlassStrength,
            liquidGlassProgress,
            tabletUseSidebar,
            headerCollapse,
            gridColumnCount,
            homeFeedCardWidthPreset
        )
    }

    // 合并所有 UI 设置
    private val uiSettingsFlow = combine(uiSettingsFlow1, uiSettingsFlow2) { ui1, ui2 ->
        // ui2: Ui2 class
        ExtraSettings(
            gestureSensitivity = ui1.gestureSensitivity,
            themeColorIndex = ui1.themeColorIndex,
            appIcon = ui1.appIcon,
            appIconStyle = ui1.appIconStyle,
            appListItemStyle = ui1.appListItemStyle,
            appFontSizePreset = ui1.appFontSizePreset,
            appFontWeightPreset = ui1.appFontWeightPreset,
            appLineHeightPreset = ui1.appLineHeightPreset,
            appReadingFontSizePreset = ui1.appReadingFontSizePreset,
            appFontFileName = ui1.appFontFileName,
            appFontDisplayName = ui1.appFontDisplayName,
            appUiScalePreset = ui1.appUiScalePreset,
            appDpiOverridePercent = ui1.appDpiOverridePercent,
            isBottomBarFloating = ui2.f,
            bottomBarLabelMode = ui2.l,
            displayMode = ui2.d,
            cardAnimationEnabled = ui2.ca,
            cardTransitionEnabled = ui2.ct,
            smartVisualGuardEnabled = ui2.svg,
            hapticFeedbackEnabled = ui2.h, // [新增]
            topBarLiquidGlassEnabled = ui2.tlg,
            homeSearchLiquidGlassEnabled = ui2.hslg,
            bottomBarLiquidGlassEnabled = ui2.blg,
            bottomBarSearchEnabled = ui2.bbs,
            bottomBarSearchAutoExpandMode = ui2.bbsam,
            bottomBarSearchLayoutMode = ui2.bbslm,
            androidNativeLiquidGlassEnabled = ui2.anlg,
            liquidGlassStyle = ui2.lgs, // [New]
            liquidGlassMode = ui2.lgm, // [New]
            liquidGlassStrength = ui2.lgt, // [New]
            liquidGlassProgress = ui2.lgp, // [New]
            tabletUseSidebar = ui2.tus, // [New]
            isHeaderCollapseEnabled = ui2.hc,
            gridColumnCount = ui2.gcc, // [New]
            homeFeedCardWidthPreset = ui2.hfcwp,
            headerBlurEnabled = false, // 暂存，将在下一步合并
            progressiveTopBlurEnabled = true, // 暂存
            progressiveTopFadeEnabled = true, // 暂存
            bottomBarBlurEnabled = false, // 暂存
            blurIntensity = BlurIntensity.THIN // 暂存
        )
    }
    
    // 第 3 步：合并模糊设置 (5个)
    private val blurSettingsFlow = combine(
        SettingsManager.getHeaderBlurEnabled(context),
        SettingsManager.getProgressiveTopBlurEnabled(context),
        SettingsManager.getProgressiveTopFadeEnabled(context),
        SettingsManager.getBottomBarBlurEnabled(context),
        SettingsManager.getBlurIntensity(context)  //  添加模糊强度
    ) { headerBlur, progressiveTopBlur, progressiveTopFade, bottomBarBlur, blurIntensity ->
        BlurSettings(headerBlur, progressiveTopBlur, progressiveTopFade, bottomBarBlur, blurIntensity)
    }
    
    // 第 4 步：合并 UI 和 模糊设置
    private val extraSettingsFlow = combine(uiSettingsFlow, blurSettingsFlow) { uiSettings, blur ->
        uiSettings.copy(
            headerBlurEnabled = blur.headerBlur,
            progressiveTopBlurEnabled = blur.progressiveTopBlur,
            progressiveTopFadeEnabled = blur.progressiveTopFade,
            bottomBarBlurEnabled = blur.bottomBarBlur,
            blurIntensity = blur.blurIntensity
        )
    }
    
    //  第 4.5 步：合并实验性功能设置
    private val experimentalSettingsFlow = combine(
        SettingsManager.getAuto1080p(context),
        SettingsManager.getAutoSkipOpEd(context),
        SettingsManager.getPrefetchVideo(context),
        SettingsManager.getDoubleTapLike(context),
        SettingsManager.getSponsorBlockEnabled(context),
        SettingsManager.getSponsorBlockAutoSkip(context)
    ) { values ->
        ExperimentalSettings(
            auto1080p = values[0],
            autoSkipOpEd = values[1],
            prefetchVideo = values[2],
            doubleTapLike = values[3],
            sponsorBlockEnabled = values[4],
            sponsorBlockAutoSkip = values[5]
        )
    }
    
    // 第 5 步：合并两组设置
    private val baseSettingsFlow = combine(coreSettingsFlow, extraSettingsFlow) { core, extra ->
        BaseSettings(
            themeSelection = core.themeSelection,
            hwDecode = core.hwDecode,
            themeMode = core.themeMode,
            darkThemeSchedule = core.darkThemeSchedule,
            darkThemeStyle = core.darkThemeStyle,
            appLanguage = core.appLanguage,
            dynamicColor = core.dynamicColor,
            md3ColorSource = core.md3ColorSource,
            md3CustomColorHex = core.md3CustomColorHex,
            seedPaletteStyle = core.seedPaletteStyle,
            colorStyle = core.colorStyle,
            colorSpec = core.colorSpec,
            colorContrast = core.colorContrast,
            appFontSizePreset = extra.appFontSizePreset,
            appFontWeightPreset = extra.appFontWeightPreset,
            appLineHeightPreset = extra.appLineHeightPreset,
            appReadingFontSizePreset = extra.appReadingFontSizePreset,
            appFontFileName = extra.appFontFileName,
            appFontDisplayName = extra.appFontDisplayName,
            appUiScalePreset = extra.appUiScalePreset,
            appDpiOverridePercent = extra.appDpiOverridePercent,
            bgPlay = core.bgPlay,
            gestureSensitivity = extra.gestureSensitivity,
            themeColorIndex = extra.themeColorIndex,
            appIcon = extra.appIcon,
            appIconStyle = extra.appIconStyle,
            appListItemStyle = extra.appListItemStyle,
            isBottomBarFloating = extra.isBottomBarFloating,
            bottomBarLabelMode = extra.bottomBarLabelMode,
            headerBlurEnabled = extra.headerBlurEnabled,
            progressiveTopBlurEnabled = extra.progressiveTopBlurEnabled,
            progressiveTopFadeEnabled = extra.progressiveTopFadeEnabled,
            bottomBarBlurEnabled = extra.bottomBarBlurEnabled,
            blurIntensity = extra.blurIntensity,  //  模糊强度
            displayMode = extra.displayMode,
            cardAnimationEnabled = extra.cardAnimationEnabled,
            cardTransitionEnabled = extra.cardTransitionEnabled,
            smartVisualGuardEnabled = extra.smartVisualGuardEnabled,
            hapticFeedbackEnabled = extra.hapticFeedbackEnabled, // [新增]
            topBarLiquidGlassEnabled = extra.topBarLiquidGlassEnabled,
            homeSearchLiquidGlassEnabled = extra.homeSearchLiquidGlassEnabled,
            bottomBarLiquidGlassEnabled = extra.bottomBarLiquidGlassEnabled,
            bottomBarSearchEnabled = extra.bottomBarSearchEnabled,
            bottomBarSearchAutoExpandMode = extra.bottomBarSearchAutoExpandMode,
            bottomBarSearchLayoutMode = extra.bottomBarSearchLayoutMode,
            androidNativeLiquidGlassEnabled = extra.androidNativeLiquidGlassEnabled,
            liquidGlassStyle = extra.liquidGlassStyle, // [New]
            liquidGlassMode = extra.liquidGlassMode, // [New]
            liquidGlassStrength = extra.liquidGlassStrength, // [New]
            liquidGlassProgress = extra.liquidGlassProgress, // [New]
            tabletUseSidebar = extra.tabletUseSidebar, // [New]
            isHeaderCollapseEnabled = extra.isHeaderCollapseEnabled,
            gridColumnCount = extra.gridColumnCount, // [New]
            homeFeedCardWidthPreset = extra.homeFeedCardWidthPreset
        )

    }

    // 第 6 步：与缓存大小和实验性功能合并
    private val cacheFlow = combine(_cacheSize, _cacheBreakdown) { size, breakdown ->
        Pair(size, breakdown)
    }
    
    val state: StateFlow<SettingsUiState> = combine(
        baseSettingsFlow,
        cacheFlow,
        experimentalSettingsFlow,
        _diagnosticsState,
    ) { settings, cache, experimental, diagnostics ->
        SettingsUiState(
            themeSelection = settings.themeSelection,
            hwDecode = settings.hwDecode,
            themeMode = settings.themeMode,
            darkThemeSchedule = settings.darkThemeSchedule,
            darkThemeStyle = settings.darkThemeStyle,
            appLanguage = settings.appLanguage,
            dynamicColor = settings.dynamicColor,
            md3ColorSource = settings.md3ColorSource,
            md3CustomColorHex = settings.md3CustomColorHex,
            seedPaletteStyle = settings.seedPaletteStyle,
            colorStyle = settings.colorStyle,
            colorSpec = settings.colorSpec,
            colorContrast = settings.colorContrast,
            appFontSizePreset = settings.appFontSizePreset,
            appFontWeightPreset = settings.appFontWeightPreset,
            appLineHeightPreset = settings.appLineHeightPreset,
            appReadingFontSizePreset = settings.appReadingFontSizePreset,
            appFontFileName = settings.appFontFileName,
            appFontDisplayName = settings.appFontDisplayName,
            appUiScalePreset = settings.appUiScalePreset,
            appDpiOverridePercent = settings.appDpiOverridePercent,
            bgPlay = settings.bgPlay,
            gestureSensitivity = settings.gestureSensitivity,
            themeColorIndex = settings.themeColorIndex,
            appIcon = settings.appIcon,
            appIconStyle = settings.appIconStyle,
            appListItemStyle = settings.appListItemStyle,
            isBottomBarFloating = settings.isBottomBarFloating,
            bottomBarLabelMode = settings.bottomBarLabelMode,
            headerBlurEnabled = settings.headerBlurEnabled,
            progressiveTopBlurEnabled = settings.progressiveTopBlurEnabled,
            progressiveTopFadeEnabled = settings.progressiveTopFadeEnabled,
            bottomBarBlurEnabled = settings.bottomBarBlurEnabled,
            blurIntensity = settings.blurIntensity,  //  模糊强度
            displayMode = settings.displayMode,
            cardAnimationEnabled = settings.cardAnimationEnabled,
            cardTransitionEnabled = settings.cardTransitionEnabled,
            smartVisualGuardEnabled = settings.smartVisualGuardEnabled,
            hapticFeedbackEnabled = settings.hapticFeedbackEnabled, // [新增]
            topBarLiquidGlassEnabled = settings.topBarLiquidGlassEnabled,
            homeSearchLiquidGlassEnabled = settings.homeSearchLiquidGlassEnabled,
            bottomBarLiquidGlassEnabled = settings.bottomBarLiquidGlassEnabled,
            bottomBarSearchEnabled = settings.bottomBarSearchEnabled,
            bottomBarSearchAutoExpandMode = settings.bottomBarSearchAutoExpandMode,
            bottomBarSearchLayoutMode = settings.bottomBarSearchLayoutMode,
            androidNativeLiquidGlassEnabled = settings.androidNativeLiquidGlassEnabled,
            liquidGlassStyle = settings.liquidGlassStyle, // [New]
            liquidGlassMode = settings.liquidGlassMode, // [New]
            liquidGlassStrength = settings.liquidGlassStrength, // [New]
            liquidGlassProgress = settings.liquidGlassProgress, // [New]
            tabletUseSidebar = settings.tabletUseSidebar, // [New]
            isHeaderCollapseEnabled = settings.isHeaderCollapseEnabled,
            gridColumnCount = settings.gridColumnCount, // [New]
            homeFeedCardWidthPreset = settings.homeFeedCardWidthPreset,

            cacheSize = cache.first,
            cacheBreakdown = cache.second,  //  详细缓存统计
            installedApkSha256 = diagnostics.installedApkSha256,
            currentReleaseEvidence = diagnostics.currentReleaseEvidence,
            diagnosticsLoadState = diagnostics.loadState,
            //  实验性功能
            auto1080p = experimental.auto1080p,
            autoSkipOpEd = experimental.autoSkipOpEd,
            prefetchVideo = experimental.prefetchVideo,
            doubleTapLike = experimental.doubleTapLike,
            //  空降助手
            sponsorBlockEnabled = experimental.sponsorBlockEnabled,
            sponsorBlockAutoSkip = experimental.sponsorBlockAutoSkip
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState()
    )

    init {
        refreshCacheSize()
    }

    // --- 功能方法 ---

    //  优化：同时获取缓存大小和详细统计
    fun refreshCacheSize() {
        viewModelScope.launch { 
            val breakdown = CacheUtils.getCacheBreakdown(context)
            _cacheSize.value = breakdown.format()
            _cacheBreakdown.value = breakdown
        }
    }

    fun ensureDiagnosticsLoaded() {
        if (!shouldStartSettingsDiagnostics(
                loadState = _diagnosticsState.value.loadState,
                jobActive = diagnosticsLoadJob?.isActive == true,
            )
        ) {
            return
        }
        diagnosticsLoadJob = viewModelScope.launch {
            _diagnosticsState.update {
                it.copy(loadState = SettingsDiagnosticsLoadState.LOADING)
            }
            try {
                val (installedApkSha256, releaseEvidence) = coroutineScope {
                    val digest = async { calculateInstalledApkSha256(context) }
                    val release = async {
                        AppUpdateChecker
                            .check(
                                currentVersion = com.android.purebilibili.BuildConfig.VERSION_NAME,
                                currentVersionCode = com.android.purebilibili.BuildConfig.VERSION_CODE
                            )
                            .getOrNull()
                    }
                    digest.await() to release.await()
                }
                _diagnosticsState.value = DiagnosticsState(
                    installedApkSha256 = installedApkSha256,
                    currentReleaseEvidence = releaseEvidence,
                    loadState = SettingsDiagnosticsLoadState.LOADED,
                )
            } catch (error: CancellationException) {
                _diagnosticsState.update {
                    it.copy(loadState = SettingsDiagnosticsLoadState.NOT_LOADED)
                }
                throw error
            }
        }
    }

    fun recordReleaseEvidence(evidence: AppUpdateCheckResult) {
        _diagnosticsState.update { it.copy(currentReleaseEvidence = evidence) }
    }

    suspend fun clearCache(
        targets: Set<CacheClearTarget> = CacheClearTarget.entries.toSet(),
        onProgress: suspend (CacheUtils.CleanupProgress) -> Unit = {}
    ): Result<CacheUtils.CacheBreakdown> {
        val cleared = CacheUtils.clearCache(context, targets, onProgress)
        if (cleared.isFailure) return Result.failure(requireNotNull(cleared.exceptionOrNull()))
        return try {
            val breakdown = CacheUtils.getCacheBreakdown(context)
            _cacheSize.value = breakdown.format()
            _cacheBreakdown.value = breakdown
            Result.success(breakdown)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    fun toggleHwDecode(value: Boolean) { viewModelScope.launch { SettingsManager.setHwDecode(context, value) } }
    fun setThemeSelection(selection: AppUiStyle) {
        viewModelScope.launch {
            SettingsManager.setUiStyle(context, selection)
        }
    }

    private val lastAppearanceChange = MutableStateFlow<AppearanceUndo?>(null)
    internal val appearanceUndo = lastAppearanceChange.asStateFlow()

    internal fun applyAppearanceRecipe(recipe: AppearanceSceneRecipe) = applySceneRecipe { context ->
        var undo: AppearanceUndo? = null
        val cached = try {
            editAppearanceRecipe(context, recipe) { undo = applyAppearancePreferences(it, recipe) }
        } catch (error: IOException) {
            reportRecipeFailure(error)
            return@applySceneRecipe
        }
        if (undo != null) lastAppearanceChange.value = undo
        com.android.purebilibili.core.util.AnalyticsHelper.logRecipeApplied(
            category = "appearance", recipeId = recipe.name.lowercase(),
        )
        AppStatusPillBus.showOrToast(context, when {
            !cached -> context.getString(R.string.recipe_cache_warning)
            undo == null -> context.getString(R.string.recipe_unchanged)
            else -> recipe.summaryToast
        })
    }

    internal fun undoAppearanceRecipe(change: AppearanceUndo) = applySceneRecipe { context ->
        if (lastAppearanceChange.value !== change) return@applySceneRecipe
        var restored = false
        val cached = try {
            editAppearanceRecipe(context, change.recipe) { restored = change.restore(it) }
        } catch (error: IOException) {
            reportRecipeFailure(error)
            return@applySceneRecipe
        }
        lastAppearanceChange.value = null
        val message = when {
            !restored -> R.string.recipe_undo_conflict
            !cached -> R.string.recipe_cache_warning
            else -> R.string.recipe_restored
        }
        AppStatusPillBus.showOrToast(context, context.getString(message))
    }

    internal fun clearAppearanceUndo() {
        lastAppearanceChange.value = null
    }

    internal data class PlaybackUndo(
        val recipe: PlaybackSceneRecipe,
        val completionBehavior: com.android.purebilibili.core.store.PlaybackCompletionBehavior,
        val autoPlay: Boolean,
        val videoAmbientEnabled: Boolean,
        val stopPlaybackOnExit: Boolean,
        val backgroundPlaybackEnabled: Boolean,
        val loudnessNormalizationEnabled: Boolean,
        val sleepTimerFadeOutEnabled: Boolean,
        val sleepTimerFadeDurationSec: Int,
        val longPressSpeedLockEnabled: Boolean,
        val twoFingerVerticalSpeedEnabled: Boolean,
        val twoFingerHorizontalSpeedEnabled: Boolean,
    )

    private val lastPlaybackChange = MutableStateFlow<PlaybackUndo?>(null)
    internal val playbackUndo = lastPlaybackChange.asStateFlow()

    internal fun applyPlaybackRecipe(recipe: PlaybackSceneRecipe) = applySceneRecipe { context ->
        val snapshot = PlaybackUndo(
            recipe = recipe,
            completionBehavior = SettingsManager.getPlaybackCompletionBehavior(context).first(),
            autoPlay = SettingsManager.getAutoPlay(context).first(),
            videoAmbientEnabled = SettingsManager.getVideoAmbientSettings(context).first().enabled,
            stopPlaybackOnExit = SettingsManager.getStopPlaybackOnExit(context).first(),
            backgroundPlaybackEnabled = SettingsManager.getBackgroundPlaybackEnabled(context).first(),
            loudnessNormalizationEnabled = SettingsManager.getLoudnessNormalizationEnabled(context).first(),
            sleepTimerFadeOutEnabled = SettingsManager.getSleepTimerFadeOutEnabled(context).first(),
            sleepTimerFadeDurationSec = SettingsManager.getSleepTimerFadeDurationSec(context).first(),
            longPressSpeedLockEnabled = SettingsManager.getLongPressSpeedLockEnabled(context).first(),
            twoFingerVerticalSpeedEnabled = SettingsManager.getTwoFingerVerticalSpeedEnabled(context).first(),
            twoFingerHorizontalSpeedEnabled = SettingsManager.getTwoFingerHorizontalSpeedEnabled(context).first(),
        )
        when (recipe) {
            PlaybackSceneRecipe.BINGE_IMMERSIVE -> {
                SettingsManager.setPlaybackCompletionBehavior(
                    context,
                    com.android.purebilibili.core.store.PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC,
                )
                SettingsManager.setAutoPlay(context, true)
                SettingsManager.setVideoAmbientEnabled(context, true)
            }
            PlaybackSceneRecipe.LATE_NIGHT_PODCAST -> {
                SettingsManager.setStopPlaybackOnExit(context, false)
                SettingsManager.setBackgroundPlaybackEnabled(context, true)
                SettingsManager.setLoudnessNormalizationEnabled(context, true)
                SettingsManager.setSleepTimerFadeOutEnabled(context, true)
                SettingsManager.setSleepTimerFadeDurationSec(context, 20)
            }
            PlaybackSceneRecipe.SPEED_RUNNER -> {
                SettingsManager.setPlaybackCompletionBehavior(
                    context,
                    com.android.purebilibili.core.store.PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC,
                )
                SettingsManager.setAutoPlay(context, true)
                SettingsManager.setLongPressSpeedLockEnabled(context, true)
                SettingsManager.setTwoFingerVerticalSpeedEnabled(context, true)
            }
        }
        lastPlaybackChange.value = snapshot
        com.android.purebilibili.core.util.AnalyticsHelper.logRecipeApplied(
            category = "playback",
            recipeId = recipe.name.lowercase(),
        )
        AppStatusPillBus.showOrToast(context, recipe.summaryToast)
    }

    internal fun undoPlaybackRecipe(change: PlaybackUndo) = applySceneRecipe { context ->
        if (lastPlaybackChange.value !== change) return@applySceneRecipe
        when (change.recipe) {
            PlaybackSceneRecipe.BINGE_IMMERSIVE -> {
                SettingsManager.setPlaybackCompletionBehavior(context, change.completionBehavior)
                SettingsManager.setAutoPlay(context, change.autoPlay)
                SettingsManager.setVideoAmbientEnabled(context, change.videoAmbientEnabled)
            }
            PlaybackSceneRecipe.LATE_NIGHT_PODCAST -> {
                SettingsManager.setBackgroundPlaybackEnabled(context, change.backgroundPlaybackEnabled)
                SettingsManager.setStopPlaybackOnExit(context, change.stopPlaybackOnExit)
                SettingsManager.setLoudnessNormalizationEnabled(context, change.loudnessNormalizationEnabled)
                SettingsManager.setSleepTimerFadeOutEnabled(context, change.sleepTimerFadeOutEnabled)
                SettingsManager.setSleepTimerFadeDurationSec(context, change.sleepTimerFadeDurationSec)
            }
            PlaybackSceneRecipe.SPEED_RUNNER -> {
                SettingsManager.setPlaybackCompletionBehavior(context, change.completionBehavior)
                SettingsManager.setAutoPlay(context, change.autoPlay)
                SettingsManager.setLongPressSpeedLockEnabled(context, change.longPressSpeedLockEnabled)
                SettingsManager.setTwoFingerVerticalSpeedEnabled(context, change.twoFingerVerticalSpeedEnabled)
                SettingsManager.setTwoFingerHorizontalSpeedEnabled(context, change.twoFingerHorizontalSpeedEnabled)
            }
        }
        lastPlaybackChange.value = null
        AppStatusPillBus.showOrToast(context, context.getString(R.string.recipe_restored))
    }

    internal fun clearPlaybackUndo() {
        lastPlaybackChange.value = null
    }

    private fun reportRecipeFailure(error: IOException) {
        com.android.purebilibili.core.util.Logger.e("SettingsViewModel", "Appearance preference write failed", error)
        AppStatusPillBus.showOrToast(context, context.getString(R.string.recipe_save_failed))
    }

    private var recipeJob: Job? = null

    // 配方包含多项写入。滚出列表不应中断保存，连续点按也不应交叉写入。
    internal fun applySceneRecipe(apply: suspend (Context) -> Unit) {
        if (recipeJob?.isActive == true) return
        recipeJob = viewModelScope.launch { apply(context) }
    }

    fun setThemePresentation(selection: AppUiStyle, liquidGlassEnabled: Boolean) {
        viewModelScope.launch {
            SettingsManager.setThemePresentation(context, selection, liquidGlassEnabled)
            com.android.purebilibili.core.util.AnalyticsHelper.logSettingChange("ui_style", selection.name.lowercase())
        }
    }

    fun setThemeSwitchTransitionStyle(style: com.android.purebilibili.core.theme.ThemeSwitchTransitionStyle) {
        viewModelScope.launch {
            SettingsManager.setThemeSwitchTransitionStyle(context, style)
        }
    }
    fun setDarkThemeSchedule(schedule: DarkThemeSchedule) {
        viewModelScope.launch { SettingsManager.setDarkThemeSchedule(context, schedule) }
    }

    fun setThemeMode(mode: AppThemeMode) { 
        viewModelScope.launch { 
            SettingsManager.setThemeMode(context, mode, disableSchedule = true)
            com.android.purebilibili.core.util.AnalyticsHelper.logSettingChange("theme_mode", mode.name.lowercase())
        } 
    }
    fun setDarkThemeStyle(style: DarkThemeStyle) {
        viewModelScope.launch {
            SettingsManager.setDarkThemeStyle(context, style)
            com.android.purebilibili.core.util.AnalyticsHelper.logSettingChange("dark_theme_style", style.name.lowercase())
        }
    }
    fun setAppLanguage(appLanguage: AppLanguage) {
        viewModelScope.launch {
            SettingsManager.setAppLanguage(context, appLanguage)
        }
    }
    fun setAppIconStyle(iconStyle: AppIconStyle) {
        viewModelScope.launch {
            SettingsManager.setAppIconStyle(context, iconStyle)
        }
    }
    fun setAppListItemStyle(style: AppListItemStyle) {
        viewModelScope.launch {
            SettingsManager.setAppListItemStyle(context, style)
        }
    }
    fun toggleDynamicColor(value: Boolean) { viewModelScope.launch { SettingsManager.setDynamicColor(context, value) } }
    fun setMd3ColorSource(source: Md3ColorSource) {
        viewModelScope.launch { SettingsManager.setMd3ColorSource(context, source) }
    }
    fun setMd3CustomColorHex(hex: String) {
        viewModelScope.launch { SettingsManager.setMd3CustomColorHex(context, hex) }
    }
    fun applyMd3CustomColor(hex: String) {
        viewModelScope.launch { SettingsManager.applyMd3CustomColor(context, hex) }
    }
    fun setSeedPaletteStyle(style: SeedPaletteStyle) {
        viewModelScope.launch { SettingsManager.setSeedPaletteStyle(context, style) }
    }

    fun setThemeColorStyle(style: PaletteStyle) {
        viewModelScope.launch { SettingsManager.setThemeColorStyle(context, style) }
    }
    fun setThemeColorSpec(spec: ColorSpec.SpecVersion) {
        viewModelScope.launch { SettingsManager.setThemeColorSpec(context, spec) }
    }
    fun setThemeColorContrast(contrast: Contrast) {
        viewModelScope.launch { SettingsManager.setThemeColorContrast(context, contrast) }
    }
    fun setAppFontSizePreset(preset: AppFontSizePreset) {
        viewModelScope.launch { SettingsManager.setAppFontSizePreset(context, preset) }
    }
    fun setAppFontWeightPreset(preset: AppFontWeightPreset) {
        viewModelScope.launch { SettingsManager.setAppFontWeightPreset(context, preset) }
    }
    fun setAppLineHeightPreset(preset: AppLineHeightPreset) {
        viewModelScope.launch { SettingsManager.setAppLineHeightPreset(context, preset) }
    }
    fun setAppReadingFontSizePreset(preset: AppReadingFontSizePreset) {
        viewModelScope.launch { SettingsManager.setAppReadingFontSizePreset(context, preset) }
    }
    fun setAppFontFile(fileName: String, displayName: String) {
        viewModelScope.launch { SettingsManager.setAppFontFile(context, fileName, displayName) }
    }
    fun clearAppFontFile() {
        viewModelScope.launch { SettingsManager.clearAppFontFile(context) }
    }
    fun setAppUiScalePreset(preset: AppUiScalePreset) {
        viewModelScope.launch { SettingsManager.setAppUiScalePreset(context, preset) }
    }
    fun setAppDpiOverridePercent(percent: Int) {
        viewModelScope.launch { SettingsManager.setAppDpiOverridePercent(context, percent) }
    }
    fun toggleBgPlay(value: Boolean) {
        viewModelScope.launch {
            SettingsManager.setMiniPlayerMode(
                context,
                if (value) SettingsManager.MiniPlayerMode.SYSTEM_PIP else SettingsManager.MiniPlayerMode.OFF
            )
        }
    }
    //  [新增] 手势灵敏度和主题色
    fun setGestureSensitivity(value: Float) { viewModelScope.launch { SettingsManager.setGestureSensitivity(context, value) } }
    fun setThemeColorIndex(index: Int) { 
        viewModelScope.launch { 
            SettingsManager.setThemeColorIndex(context, index)
        }
    }

    //  [新增] 切换应用图标
    fun setAppIcon(iconKey: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val normalizedIconKey = normalizeAppIconKey(iconKey)
            // 1. 保存偏好
            SettingsManager.setAppIcon(context, normalizedIconKey)
            com.android.purebilibili.core.store.syncAppLauncherIcon(context)
        }
    }

    fun setAppIconDarkOverrideEnabled(enabled: Boolean) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            SettingsManager.setAppIconDarkOverrideEnabled(context, enabled)
            com.android.purebilibili.core.store.syncAppLauncherIcon(context)
        }
    }

    fun setAppIconDark(iconKey: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val normalizedIconKey = normalizeAppIconKey(iconKey)
            SettingsManager.setAppIconDark(context, normalizedIconKey)
            com.android.purebilibili.core.store.syncAppLauncherIcon(context)
        }
    }

    fun applyBiliPaiIconColor(
        colors: com.android.purebilibili.core.store.BiliPaiIconColorSettings,
        appPrimaryColor: Int,
        forDarkMode: Boolean = false,
    ) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            com.android.purebilibili.core.store.setBiliPaiIconColorSettings(context, colors)
            if (forDarkMode) {
                SettingsManager.setAppIconDark(context, com.android.purebilibili.core.store.BILIPAI_THEME_ICON_KEY)
            } else {
                SettingsManager.setAppIcon(context, com.android.purebilibili.core.store.BILIPAI_THEME_ICON_KEY)
            }
            com.android.purebilibili.core.store.syncAppThemeLauncherIcon(
                context,
                com.android.purebilibili.core.store.resolveBiliPaiThemeIconIndex(colors.foreground ?: appPrimaryColor, colors.background),
            )
        }
    }

    fun setAppIconAppearance(appearance: AppIconAppearance) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            SettingsManager.setAppIconAppearance(context, appearance)
            val currentIcon = SettingsManager.getEffectiveAppIconSync(context)
            if (!supportsAppIconAppearance(currentIcon)) return@launch
            com.android.purebilibili.core.store.syncAppLauncherIcon(context)
        }
    }

    //  [新增] 切换底栏样式
    fun toggleBottomBarFloating(value: Boolean) { viewModelScope.launch { SettingsManager.setBottomBarFloating(context, value) } }
    
    //  [新增] 底栏显示模式 (0=图标+文字, 1=仅图标, 2=仅文字)
    fun setBottomBarLabelMode(mode: Int) { viewModelScope.launch { SettingsManager.setBottomBarLabelMode(context, mode) } }
    


    fun toggleHeaderBlur(value: Boolean) {
        viewModelScope.launch {
            val resolved = resolveTopBarBlurToggleState(
                enableHeaderBlur = value,
                currentProgressiveTopBlurEnabled = state.value.progressiveTopBlurEnabled
            )
            SettingsManager.setTopBarVisualEffects(
                context = context,
                headerBlurEnabled = resolved.headerBlurEnabled,
                progressiveTopBlurEnabled = resolved.progressiveTopBlurEnabled
            )
        }
    }
    fun toggleProgressiveTopBlur(value: Boolean) {
        viewModelScope.launch {
            val resolved = resolveProgressiveTopBlurToggleState(
                enableProgressiveTopBlur = value,
                currentHeaderBlurEnabled = state.value.headerBlurEnabled
            )
            SettingsManager.setTopBarVisualEffects(
                context = context,
                headerBlurEnabled = resolved.headerBlurEnabled,
                progressiveTopBlurEnabled = resolved.progressiveTopBlurEnabled
            )
        }
    }
    fun toggleProgressiveTopFade(value: Boolean) {
        viewModelScope.launch {
            SettingsManager.setProgressiveTopFadeEnabled(context, value)
        }
    }
    fun toggleHeaderCollapse(value: Boolean) { viewModelScope.launch { SettingsManager.setHeaderCollapseEnabled(context, value) } }
    fun toggleBottomBarBlur(value: Boolean) {
        viewModelScope.launch {
            val resolved = resolveBottomBarBlurToggleState(
                enableBottomBarBlur = value,
                currentLiquidGlassEnabled = state.value.bottomBarLiquidGlassEnabled
            )
            SettingsManager.setBottomBarVisualEffects(
                context = context,
                blurEnabled = resolved.bottomBarBlurEnabled,
                liquidGlassEnabled = resolved.liquidGlassEnabled
            )
        }
    }
    fun setBlurIntensity(intensity: BlurIntensity) { viewModelScope.launch { SettingsManager.setBlurIntensity(context, intensity) } }  //  模糊强度设置
    
    //  [新增] 卡片进场动画开关
    fun toggleCardAnimation(value: Boolean) { viewModelScope.launch { SettingsManager.setCardAnimationEnabled(context, value) } }
    
    //  [新增] 卡片过渡动画开关
    fun toggleCardTransition(value: Boolean) { viewModelScope.launch { SettingsManager.setCardTransitionEnabled(context, value) } }

    fun toggleLiveSurfaceCardTransition(value: Boolean) {
        viewModelScope.launch {
            SettingsManager.setLiveSurfaceCardTransitionEnabled(context, value)
        }
    }

    fun toggleVideoTransitionRealtimeBlur(value: Boolean) {
        viewModelScope.launch {
            SettingsManager.setVideoTransitionRealtimeBlurEnabled(context, value)
        }
    }

    fun toggleSmartVisualGuard(value: Boolean) {
        viewModelScope.launch {
            SettingsManager.setSmartVisualGuardEnabled(context, value)
        }
    }
    
    //  [新增] 首页展示模式
    fun setDisplayMode(mode: Int) {
        viewModelScope.launch { SettingsManager.setDisplayMode(context, mode) }
    }

    //  [新增] 实验性功能
    fun toggleAuto1080p(value: Boolean) { viewModelScope.launch { SettingsManager.setAuto1080p(context, value) } }
    fun toggleAutoSkipOpEd(value: Boolean) { viewModelScope.launch { SettingsManager.setAutoSkipOpEd(context, value) } }
    fun togglePrefetchVideo(value: Boolean) { viewModelScope.launch { SettingsManager.setPrefetchVideo(context, value) } }
    fun toggleDoubleTapLike(value: Boolean) { viewModelScope.launch { SettingsManager.setDoubleTapLike(context, value) } }
    
    //  [新增] 空降助手
    fun toggleSponsorBlock(value: Boolean) { viewModelScope.launch { SettingsManager.setSponsorBlockEnabled(context, value) } }
    fun toggleSponsorBlockAutoSkip(value: Boolean) { viewModelScope.launch { SettingsManager.setSponsorBlockAutoSkip(context, value) } }
    
    // [New] Splash Screen
    fun toggleSplashEnabled(value: Boolean) { viewModelScope.launch { SettingsManager.setSplashEnabled(context, value) } }
    fun toggleSplashRandomEnabled(value: Boolean) { viewModelScope.launch { SettingsManager.setSplashRandomEnabled(context, value) } }
    fun toggleSplashIconAnimationEnabled(value: Boolean) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            SettingsManager.setSplashIconAnimationEnabled(context, value)
            com.android.purebilibili.core.store.syncAppLauncherIcon(context)
        }
    }

    // [New] 触感反馈
    fun toggleHapticFeedback(value: Boolean) { viewModelScope.launch { SettingsManager.setHapticFeedbackEnabled(context, value) } }
    
    fun toggleBottomBarSearch(enabled: Boolean) {
        viewModelScope.launch {
            SettingsManager.setBottomBarSearchEnabled(context, enabled)
        }
    }

    fun setBottomBarSearchAutoExpandMode(mode: BottomBarSearchAutoExpandMode) {
        viewModelScope.launch {
            SettingsManager.setBottomBarSearchAutoExpandMode(context, mode)
        }
    }

    fun setBottomBarSearchLayoutMode(mode: BottomBarSearchLayoutMode) {
        viewModelScope.launch {
            SettingsManager.setBottomBarSearchLayoutMode(context, mode)
        }
    }

    fun toggleAndroidNativeLiquidGlass(enabled: Boolean) {
        viewModelScope.launch {
            SettingsManager.setAndroidNativeLiquidGlassEnabled(context, enabled)
            com.android.purebilibili.core.util.AnalyticsHelper.logSettingChange("liquid_glass", enabled.toString())
        }
    }

    fun setLiquidGlassStyle(style: com.android.purebilibili.core.store.LiquidGlassStyle) {
        viewModelScope.launch {
            SettingsManager.setLiquidGlassStyle(context, style)
            val mode = resolveLegacyLiquidGlassMode(style)
            val strength = resolveDefaultLiquidGlassStrength(mode)
            SettingsManager.setLiquidGlassMode(context, mode)
            SettingsManager.setLiquidGlassStrength(context, strength)
            SettingsManager.setLiquidGlassProgress(
                context,
                resolveLegacyLiquidGlassProgress(mode = mode, strength = strength)
            )
        }
    }

    fun setLiquidGlassMode(mode: LiquidGlassMode) {
        viewModelScope.launch {
            SettingsManager.setLiquidGlassMode(context, mode)
        }
    }

    fun setLiquidGlassStrength(strength: Float) {
        viewModelScope.launch {
            SettingsManager.setLiquidGlassStrength(context, strength)
        }
    }

    fun setLiquidGlassProgress(progress: Float) {
        viewModelScope.launch {
            SettingsManager.setLiquidGlassProgress(context, progress)
        }
    }

    fun setLiquidGlassPreviewImageUri(uri: String?) {
        viewModelScope.launch {
            SettingsManager.setLiquidGlassPreviewImageUri(context, uri)
        }
    }

    fun applyLiquidGlassPreset(preset: com.android.purebilibili.core.store.LiquidGlassAdvancedPreset) {
        viewModelScope.launch {
            SettingsManager.setLiquidGlassAdvancedSettings(
                context,
                com.android.purebilibili.core.store.resolveLiquidGlassAdvancedPreset(preset),
                presetProgress = when (preset) {
                    com.android.purebilibili.core.store.LiquidGlassAdvancedPreset.READABLE ->
                        com.android.purebilibili.core.store.READABLE_GLASS_PRESET_PROGRESS
                    com.android.purebilibili.core.store.LiquidGlassAdvancedPreset.BALANCED ->
                        com.android.purebilibili.core.store.BALANCED_GLASS_PRESET_PROGRESS
                    com.android.purebilibili.core.store.LiquidGlassAdvancedPreset.CLASSIC_FROSTED ->
                        com.android.purebilibili.core.store.CLASSIC_FROSTED_GLASS_PROGRESS
                    else -> null
                },
                preserveFullEdgeDragDispersion = true,
            )
        }
    }

    fun setLiquidGlassAdvancedSettings(settings: LiquidGlassAdvancedSettings) {
        viewModelScope.launch {
            SettingsManager.setLiquidGlassAdvancedSettings(context, settings)
        }
    }

    fun setLiquidGlassReadabilityMode(mode: LiquidGlassReadabilityMode) {
        viewModelScope.launch {
            LiquidGlassSettingsStore.setReadabilityMode(context, mode)
        }
    }

    // [New] 平板导航模式
    fun toggleTabletUseSidebar(value: Boolean) {
        viewModelScope.launch {
            SettingsManager.setTabletUseSidebar(context, value)
        }
    }

    // [New] 网格列数
    fun setGridColumnCount(count: Int) {
        viewModelScope.launch {
            SettingsManager.setGridColumnCount(context, count)
        }
    }

    fun setHomeFeedCardWidthPreset(preset: HomeFeedCardWidthPreset) {
        viewModelScope.launch {
            SettingsManager.setHomeFeedCardWidthPreset(context, preset)
        }
    }
    

}

internal class SettingsViewModelFactory(
    private val application: Application
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SettingsViewModel::class.java)) {
            return SettingsViewModel(application) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

// Move DisplayMode enum here to be accessible
enum class DisplayMode(private val defaultTitle: String, private val defaultDescription: String, val titleRes: Int, val descriptionRes: Int, val value: Int) {
    DoubleGrid(defaultTitle = "多列网格", defaultDescription = "按屏幕宽度排列多列视频", titleRes = R.string.home_settings_display_mode_grid, descriptionRes = R.string.home_settings_display_mode_grid_desc, value = 0),
    SingleColumn(defaultTitle = "单列视频", defaultDescription = "按窗口宽度自动显示一列或两列大封面视频", titleRes = R.string.home_settings_display_mode_single, descriptionRes = R.string.home_settings_display_mode_single_desc, value = 1);

    val title: String get() = localizedString(titleRes, defaultTitle)
    val description: String get() = localizedString(descriptionRes, defaultDescription)
}
