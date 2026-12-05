package com.android.purebilibili.feature.settings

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
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.rememberSystemWindowNavigationControl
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
    val search = rememberSystemWindowNavigationControl(BiliPaiNavKey.SettingsSearch, CircleShape, onClick)
    Box(modifier = modifier.padding(horizontal = visualSpec.screenHorizontalPadding).then(search.modifier)) {
        // Material boundary: keep the disabled MD3/Miuix entry and its defaults intact.
        if (!LocalAppThemeConfig.current.liquidGlassEnabled) {
            AppSearchEntry(
                onClick = search.onClick,
                placeholder = placeholder,
            )
            return@Box
        }
        BottomBarMatchedReusableLiquidDock(
            shape = CircleShape,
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
                    .clip(CircleShape)
                    .clickable(onClick = search.onClick)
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
    currentValueFormatter: (String) -> String = { "当前：$it" },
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
internal fun SettingsSearchResultRow(
    result: SettingsSearchResult,
    settingsState: SettingsUiState,
    query: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val titleResId = settingsSearchResultTitleResource(result.settingId)
    val localizedTitle = if (titleResId != null) stringResource(titleResId) else result.title
    val summaryResId = settingsSearchResultSummaryResource(result.settingId)
    val localizedSummary = if (summaryResId != null) stringResource(summaryResId) else result.subtitle
    val item = remember(result.settingId) {
        settingsItemDirectory.firstOrNull { it.settingId == result.settingId }
    }
    val context = LocalContext.current
    val valueFlow = remember(item, context) { item?.observeValue?.invoke(context) }
    val seedValue = if (result.settingId == SETTINGS_ICON_GLYPHS_SETTING_ID) {
        stringResource(currentSettingsIconGlyphs().labelResId)
    } else {
        item?.readState?.invoke(settingsState)
            ?: playbackSettingStateValue(result.settingId, settingsState)
    }
    val currentValue = if (valueFlow != null) {
        val value by valueFlow.collectAsStateWithLifecycle(initialValue = seedValue)
        value
    } else {
        seedValue
    }
    val textLayout = resolveSettingsSearchResultTextLayout(
        path = result.path,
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
            AppPreference(
                icon = visual.icon,
                iconPainter = visual.iconResId?.let { painterResource(id = it) },
                title = localizedTitle,
                subtitle = textLayout.subtitle,
                value = textLayout.trailingValue,
                onClick = onClick,
                iconTint = visual.iconTint,
            )
        }
    }
}
