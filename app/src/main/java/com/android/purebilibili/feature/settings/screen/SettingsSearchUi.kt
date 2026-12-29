package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.ui.liquidglass.primitives.GlassCapsuleShape
import android.os.Build

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.components.appElasticPress


import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.theme.AppFontSizePreset
import com.android.purebilibili.core.theme.AppFontWeightPreset
import com.android.purebilibili.core.theme.AppLineHeightPreset
import com.android.purebilibili.core.theme.AppReadingFontSizePreset
import com.android.purebilibili.core.theme.AppUiScalePreset
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.core.ui.adaptiveSquircleBackground
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppPreferenceGroup
import com.android.purebilibili.core.ui.components.AppLiquidAwareSearchTopBarField
import com.android.purebilibili.core.ui.components.AppSearchEntry
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.rememberAdaptivePreferenceIconContainerColor
import com.android.purebilibili.core.ui.components.rememberAdaptivePreferenceIconContentColor
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.core.ui.rememberAppSettingsIcon
import com.android.purebilibili.core.ui.blur.shouldAllowHomeChromeLiquidGlass
import com.android.purebilibili.core.ui.wallpaper.LocalGlobalWallpaperBackdropSource
import com.android.purebilibili.feature.home.components.BottomBarMatchedReusableLiquidDock
import com.android.purebilibili.feature.home.components.liquid.rememberCombinedBackdrop
import top.yukonga.miuix.kmp.blur.Backdrop
import com.android.purebilibili.core.util.localizedString

@Composable
internal fun useSettingsSearchContentBackdrop(): Boolean =
    LocalAppThemeConfig.current.liquidGlassEnabled &&
        shouldAllowHomeChromeLiquidGlass(Build.VERSION.SDK_INT)

@Composable
private fun settingsSearchBackdrop(contentBackdrop: Backdrop?): Backdrop? {
    if (!LocalAppThemeConfig.current.liquidGlassEnabled) return null
    val wallpaper = if (LocalGlobalWallpaperBackdropVisible.current) {
        LocalGlobalWallpaperBackdropSource.current?.takeIf { it.isReady }?.backdrop
    } else null
    return if (wallpaper != null && contentBackdrop != null) {
        rememberCombinedBackdrop(wallpaper, contentBackdrop)
    } else contentBackdrop ?: wallpaper
}

@Composable
internal fun SettingsSearchBarSection(
    state: TextFieldState,
    onSearch: () -> Unit = {},
    autoFocusEnabled: Boolean = true,
    contentBackdrop: Backdrop? = null,
) {
    val placeholder = stringResource(R.string.settings_search_placeholder)
    AppLiquidAwareSearchTopBarField(
        state = state,
        onSearch = onSearch,
        placeholder = placeholder,
        backdrop = settingsSearchBackdrop(contentBackdrop),
        autoFocusEnabled = autoFocusEnabled,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

@Composable
internal fun SettingsHomeSearchEntry(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentBackdrop: Backdrop? = null,
) {
    val visualSpec = resolveSettingsVisualSpec()
    val placeholder = stringResource(R.string.settings_search_placeholder)
    val entryShape = if (LocalAppThemeConfig.current.liquidGlassEnabled) GlassCapsuleShape else CircleShape
    SettingsNavigationContainerOrigin(
        target = BiliPaiNavKey.SettingsSearch,
        shape = entryShape,
        onClick = onClick,
    ) { sourceModifier, open ->
        Box(modifier = modifier.padding(horizontal = visualSpec.screenHorizontalPadding).then(sourceModifier)) {
            // Material boundary: keep the disabled MD3/Miuix entry and its defaults intact.
            if (!LocalAppThemeConfig.current.liquidGlassEnabled) {
                AppSearchEntry(
                    onClick = open,
                    placeholder = placeholder,
                )
                return@Box
            }
            BottomBarMatchedReusableLiquidDock(
                shape = entryShape,
                backdrop = settingsSearchBackdrop(contentBackdrop),
                reuseEnabled = true,
                elasticFeedbackEnabled = true,
                elasticFeedbackStrength = com.android.purebilibili.core.ui.components.APP_SEARCH_ELASTIC_FEEDBACK_STRENGTH,
                useNeutralLiquidContainer = true,
                captureShellForContent = false,
                // 矮胶囊按实际高度相对 64dp 基准缩放 lens，避免上下折射在中线相撞成黑线。
                shellLensIntensity = com.android.purebilibili.feature.home.components.resolveFloatingDockGeometryScale(AppChromeSizeTokens.LiquidSearchFieldHeightDp.toFloat()),
            ) {
                // Glass entry is a compact click target, independent of native input-field metrics.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = AppChromeSizeTokens.LiquidSearchFieldHeightDp.dp)
                        .clip(entryShape)
                        .clickable(onClick = open)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(
                        Icons.Default.Search,
                        contentDescription = null,
                        tint = AppContentColors.secondaryText(),
                        modifier = Modifier.size(24.dp),
                    )
                    AppText(
                        text = placeholder,
                        color = AppContentColors.secondaryText(),
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
internal fun SettingsSearchEmptyState(
    onClearQuery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val iconContainerColor =
        rememberAdaptivePreferenceIconContainerColor(AppContentColors.accent())
    val iconContentColor = rememberAdaptivePreferenceIconContentColor(iconContainerColor)
    Column(
        modifier = modifier.padding(horizontal = 32.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .adaptiveSquircleBackground(iconContainerColor, 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                imageVector = rememberSettingsVector(R.drawable.ph_gear_24) { rememberAppSettingsIcon() },
                contentDescription = null,
                tint = iconContentColor,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        AppText(
            text = stringResource(R.string.settings_search_empty_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(4.dp))
        AppText(
            text = stringResource(R.string.settings_search_empty_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = AppContentColors.secondaryText(),
            textAlign = TextAlign.Center,
        )
        com.android.purebilibili.core.ui.components.AppTextButton(
            onClick = onClearQuery,
            modifier = Modifier.appElasticPress(),
        ) { AppText(stringResource(R.string.settings_search_clear)) }
    }
}

internal data class SettingsSearchResultValueLayout(
    val subtitle: String,
    val trailingValue: String?,
)

private const val SETTINGS_SEARCH_TRAILING_VALUE_MAX_CHARS = 10

/**
 * 长枚举值（如「点赞数、投币数、收藏数…」）若放在右侧 value 槽会挤占标题与简介宽度，
 * 改放到摘要末行展示；短状态值（「开启」「关闭」「120秒」）继续留在右侧。
 */
internal fun resolveSettingsSearchResultTextLayout(
    path: String,
    summarySnippet: String,
    currentValue: String,
    currentValueFormatter: (String) -> String = { localizedString(R.string.w16b_cur_val_fmt, "当前：$it", it) },
): SettingsSearchResultValueLayout {
    val trimmedValue = currentValue.trim()
    val moveValueToSubtitle = trimmedValue.isNotEmpty() &&
        (trimmedValue.length > SETTINGS_SEARCH_TRAILING_VALUE_MAX_CHARS || '、' in trimmedValue)
    val subtitleLines = buildList {
        if (path.isNotBlank()) add(path)
        if (summarySnippet.isNotBlank()) add(summarySnippet)
        if (moveValueToSubtitle) add(currentValueFormatter(trimmedValue))
    }
    return SettingsSearchResultValueLayout(
        subtitle = subtitleLines.joinToString("\n"),
        trailingValue = trimmedValue.takeIf { it.isNotEmpty() && !moveValueToSubtitle },
    )
}

@Composable
internal fun rememberSettingsSearchCurrentValue(
    result: SettingsSearchResult,
    settingsState: SettingsUiState,
): String {
    val context = LocalContext.current
    val item = settingsItemById(result.settingId)
    val valueFlow = remember(item, result.settingId, context) {
        item?.observeValue?.invoke(context) ?: legacySettingsValueFlow(context, result.settingId)
    }
    val seedValue = when (result.settingId) {
        SETTINGS_ICON_GLYPHS_SETTING_ID -> stringResource(currentSettingsIconGlyphs().labelResId)
        "appearance.app_font_size_preset" -> stringResource(
            when (settingsState.appFontSizePreset) {
                AppFontSizePreset.SMALLEST -> R.string.appearance_font_size_smallest
                AppFontSizePreset.SMALLER -> R.string.appearance_font_size_smaller
                AppFontSizePreset.SMALL -> R.string.appearance_font_size_small
                AppFontSizePreset.DEFAULT -> R.string.appearance_font_size_default
                AppFontSizePreset.LARGE -> R.string.appearance_font_size_large
                AppFontSizePreset.LARGER -> R.string.appearance_font_size_larger
                AppFontSizePreset.EXTRA_LARGE -> R.string.appearance_font_size_extra_large
                AppFontSizePreset.EXTRA_EXTRA_LARGE -> R.string.appearance_font_size_extra_extra_large
                AppFontSizePreset.HUGE -> R.string.appearance_font_size_huge
            },
        )
        "appearance.app_font_weight_preset" -> stringResource(
            when (settingsState.appFontWeightPreset) {
                AppFontWeightPreset.FOLLOW_THEME -> R.string.appearance_font_weight_follow
                AppFontWeightPreset.MEDIUM -> R.string.appearance_font_weight_medium
                AppFontWeightPreset.SEMI_BOLD -> R.string.appearance_font_weight_semibold
                AppFontWeightPreset.BOLD -> R.string.appearance_font_weight_bold
            },
        )
        "appearance.app_line_height_preset" -> stringResource(
            when (settingsState.appLineHeightPreset) {
                AppLineHeightPreset.COMPACT -> R.string.appearance_line_height_compact
                AppLineHeightPreset.STANDARD -> R.string.appearance_line_height_standard
                AppLineHeightPreset.COMFORTABLE -> R.string.appearance_line_height_comfortable
                AppLineHeightPreset.RELAXED -> R.string.appearance_line_height_relaxed
            },
        )
        "appearance.app_reading_font_size_preset" -> stringResource(
            when (settingsState.appReadingFontSizePreset) {
                AppReadingFontSizePreset.FOLLOW_APP -> R.string.appearance_reading_font_size_follow
                AppReadingFontSizePreset.LARGE -> R.string.appearance_reading_font_size_large
                AppReadingFontSizePreset.LARGER -> R.string.appearance_reading_font_size_larger
                AppReadingFontSizePreset.EXTRA_LARGE -> R.string.appearance_reading_font_size_extra_large
            },
        )
        "appearance.app_ui_scale_preset" -> if (settingsState.appDpiOverridePercent > 0) {
            "${settingsState.appDpiOverridePercent}%"
        } else {
            stringResource(
                when (settingsState.appUiScalePreset) {
                    AppUiScalePreset.COMPACT -> R.string.appearance_ui_scale_compact
                    AppUiScalePreset.STANDARD -> R.string.appearance_ui_scale_standard
                    AppUiScalePreset.COMFORTABLE -> R.string.appearance_ui_scale_comfortable
                    AppUiScalePreset.LARGE -> R.string.appearance_ui_scale_large
                },
            )
        }
        else -> item?.readState?.invoke(settingsState)
            ?: legacySettingsCurrentValue(result.settingId, settingsState)
                .takeIf { it.isNotBlank() }
            ?: playbackSettingStateValue(result.settingId, settingsState)
    }
    val rawCurrentValue = if (valueFlow != null) {
        val value by valueFlow.collectAsStateWithLifecycle(initialValue = seedValue)
        value
    } else {
        seedValue
    }
    return when (rawCurrentValue) {
        "开启" -> stringResource(R.string.pb_sub_opt_on)
        "关闭" -> stringResource(R.string.pb_sub_opt_off)
        "跟随上次" -> stringResource(R.string.pb_follow_last)
        "自动" -> stringResource(R.string.pb_ambient_power_auto)
        else -> rawCurrentValue
    }
}

@Composable
internal fun SettingsSearchResultRow(
    result: SettingsSearchResult,
    settingsState: SettingsUiState,
    query: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val titleResId = settingsSearchResultTitleResource(result.settingId)
    val localizedTitle = if (titleResId != null) {
        stringResource(titleResId)
    } else {
        settingItemTitleOrNull(result.settingId, context) ?: result.title
    }
    val summaryResId = settingsSearchResultSummaryResource(result.settingId)
    val localizedSummary = if (summaryResId != null) stringResource(summaryResId) else result.subtitle
    val currentValue = rememberSettingsSearchCurrentValue(result, settingsState)
    val localizedPath = remember(result.path, context) {
        localizeSettingsSearchPath(result.path, context)
    }
    val textLayout = resolveSettingsSearchResultTextLayout(
        path = localizedPath,
        summarySnippet = resolveSettingsSearchDescriptionSnippet(localizedSummary, query),
        currentValue = currentValue,
        currentValueFormatter = { value ->
            context.getString(R.string.settings_search_current_value, value)
        },
    )
    val visual = rememberSettingsEntryVisual(result.target)
    androidx.compose.runtime.CompositionLocalProvider(
        com.android.purebilibili.core.ui.components.LocalAppTextSearchQuery provides query,
    ) {
        AppPreferenceGroup(modifier = modifier) {
            val target = remember(result) {
                if (result.target == SettingsSearchTarget.NEARBY_HANDOFF) null
                else resolveSettingsSearchNavigation(result)
            }
            SettingsNavigationContainerOrigin(target = target, onClick = onClick) { source, navigate ->
                AppPreference(
                    icon = visual.icon,
                    iconPainter = visual.iconResId?.let { painterResource(id = it) },
                    title = localizedTitle,
                    subtitle = textLayout.subtitle,
                    value = textLayout.trailingValue,
                    contentModifier = source,
                    onClick = navigate,
                    iconTint = visual.iconTint,
                )
            }
        }
    }
}

private fun localizeSettingsSearchPath(
    rawPath: String,
    context: android.content.Context,
): String {
    if (rawPath.isBlank()) return rawPath
    return rawPath.split(" / ").joinToString(" / ") { segment ->
        when (segment) {
            "设置", localizedString(R.string.settings_title, "设置") -> context.getString(R.string.settings_title)
            "播放设置", localizedString(R.string.w10v_playback_settings, "播放设置") -> context.getString(R.string.playback_settings_title)
            "播放速度", localizedString(R.string.pb_section_speed, "播放速度") -> context.getString(R.string.pb_section_speed)
            "小窗与后台", localizedString(R.string.pb_section_mini_bg, "小窗与后台") -> context.getString(R.string.pb_section_mini_bg)
            "网络与画质", localizedString(R.string.pb_section_network_quality, "网络与画质") -> context.getString(R.string.pb_section_network_quality)
            "省流量", localizedString(R.string.pb_jump_data_saver, "省流量") -> context.getString(R.string.pb_section_data_saver)
            "视频解码", localizedString(R.string.pb_page_decoder, "视频解码") -> context.getString(R.string.pb_section_decoder)
            "播放器诊断", localizedString(R.string.pb_page_diagnostics, "播放器诊断") -> context.getString(R.string.pb_page_diagnostics)
            "全屏与手势", localizedString(R.string.pb_page_fullscreen, "全屏与手势") -> context.getString(R.string.pb_page_fullscreen)
            "互动与评论", localizedString(R.string.pb_jump_comments, "互动与评论") -> context.getString(R.string.pb_section_interaction_comments)
            "字幕与连播", localizedString(R.string.pb_jump_interaction, "字幕与连播") -> context.getString(R.string.pb_section_subtitles_autoplay)
            "评论与内容", localizedString(R.string.pb_page_comments, "评论与内容") -> context.getString(R.string.pb_page_comments)
            else -> SettingsRootCategory.entries.firstOrNull { it.title == segment }
                ?.let { context.getString(it.titleResource()) }
                ?: segment
        }
    }
}
