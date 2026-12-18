package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.app.rememberStatusBarLazyGridState

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.AppText

import com.android.purebilibili.core.ui.components.AppSegmentOption

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import com.android.purebilibili.core.ui.components.AppLazyVerticalGrid as LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.R
import com.android.purebilibili.core.store.AppIconAppearance
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.theme.*
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import com.android.purebilibili.feature.settings.ui.settingsScrollContentPadding
import com.android.purebilibili.core.ui.resolveBottomSafeAreaPadding
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.AppStatusPillBus

/**
 *  应用图标设置二级页面
 *  iOS 风格设计优化
 */

// 图标选项数据
data class IconOption(@androidx.annotation.StringRes val nameResId: Int, val key: String, @androidx.annotation.StringRes val descResId: Int, val iconRes: Int)

// 分组定义
data class IconGroup(@androidx.annotation.StringRes val titleResId: Int, val icons: List<IconOption>)

internal fun resolveIconSettingsContainerColor(
    background: Color,
    surfaceVariant: Color
): Color {
    return lerp(
        background.copy(alpha = 1f),
        surfaceVariant.copy(alpha = 1f),
        0.3f
    ).copy(alpha = 1f)
}

// This function was implicitly requested to be moved here.
// Assuming its content based on common patterns for such a function.
fun getIconGroups(): List<IconGroup> {
    return listOf(
        IconGroup(
            titleResId = R.string.icon_group_featured,
            icons = listOf(
                IconOption(R.string.icon_blue_snow_maid, "icon_blue_snow_maid", R.string.icon_blue_snow_maid_description, R.mipmap.ic_launcher_blue_snow_maid_round),
                IconOption(R.string.icon_blue_snow_maid_announcement, "icon_blue_snow_maid_announcement", R.string.icon_blue_snow_maid_announcement_description, R.mipmap.ic_launcher_blue_snow_maid_announcement_round),
                IconOption(R.string.icon_blue_snow_maid_front, "icon_blue_snow_maid_front", R.string.icon_blue_snow_maid_front_description, R.mipmap.ic_launcher_blue_snow_maid_front_round),
                IconOption(R.string.icon_3d, "icon_3d", R.string.icon_3d_description, R.mipmap.ic_launcher_3d_round),
                IconOption(R.string.icon_bilipai, "icon_bilipai", R.string.icon_bilipai_description, R.mipmap.ic_launcher_bilipai_round),
                IconOption(R.string.icon_bilipai_pink, "icon_bilipai_pink", R.string.icon_bilipai_pink_description, R.mipmap.ic_launcher_bilipai_pink_round),
                IconOption(R.string.icon_bilipai_white, "icon_bilipai_white", R.string.icon_bilipai_white_description, R.mipmap.ic_launcher_bilipai_white_round),
                IconOption(R.string.icon_bilipai_theme, "icon_bilipai_theme", R.string.icon_bilipai_theme_description, R.mipmap.ic_bilipai_theme_000),
                IconOption(R.string.icon_bilipai_monet, "icon_bilipai_monet", R.string.icon_bilipai_monet_description, R.mipmap.ic_launcher_bilipai_monet_round)
            )
        )
    )
}

internal fun resolveIconOptionPreviewRes(
    iconKey: String,
    appearance: AppIconAppearance,
    themeIconIndex: Int = com.android.purebilibili.core.store.DEFAULT_BILIPAI_THEME_ICON_INDEX,
): Int {
    if (iconKey == com.android.purebilibili.core.store.BILIPAI_THEME_ICON_KEY) {
        return com.android.purebilibili.biliPaiThemeIconResources[
            com.android.purebilibili.core.store.normalizeBiliPaiThemeIconIndex(themeIconIndex)
        ]
    }
    return when (iconKey to appearance) {
        "icon_3d" to AppIconAppearance.LIGHT -> R.mipmap.ic_launcher_3d_light_round
        "icon_3d" to AppIconAppearance.DARK -> R.mipmap.ic_launcher_3d_dark_round
        "icon_blue_snow_maid" to AppIconAppearance.LIGHT ->
            R.mipmap.ic_launcher_blue_snow_maid_light_round
        "icon_blue_snow_maid" to AppIconAppearance.DARK ->
            R.mipmap.ic_launcher_blue_snow_maid_dark_round
        "icon_blue_snow_maid_announcement" to AppIconAppearance.LIGHT ->
            R.mipmap.ic_launcher_blue_snow_maid_announcement_light_round
        "icon_blue_snow_maid_announcement" to AppIconAppearance.DARK ->
            R.mipmap.ic_launcher_blue_snow_maid_announcement_dark_round
        "icon_blue_snow_maid_front" to AppIconAppearance.LIGHT ->
            R.mipmap.ic_launcher_blue_snow_maid_front_light_round
        "icon_blue_snow_maid_front" to AppIconAppearance.DARK ->
            R.mipmap.ic_launcher_blue_snow_maid_front_dark_round
        else -> getIconGroups()
            .flatMap { it.icons }
            .first { it.key == iconKey }
            .iconRes
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IconSettingsScreen(
    viewModel: SettingsViewModel = viewModel(),
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val iconAppearance by remember(context) { SettingsManager.getAppIconAppearance(context) }
        .collectAsStateWithLifecycle(initialValue = AppIconAppearance.FOLLOW_SYSTEM)
    val darkIconOverrideEnabled by remember(context) { SettingsManager.getAppIconDarkOverrideEnabled(context) }
        .collectAsStateWithLifecycle(
            initialValue = remember(context) { SettingsManager.isAppIconDarkOverrideEnabledSync(context) },
        )
    val darkAppIcon by remember(context) { SettingsManager.getAppIconDark(context) }
        .collectAsStateWithLifecycle(
            initialValue = remember(context) { SettingsManager.getAppIconDarkSync(context) },
        )
    val screenTitle = stringResource(R.string.icon_settings_title)
    val backLabel = stringResource(R.string.common_back)

    val iconGroups = remember { getIconGroups() }
    val bottomContentPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    SettingsPageScaffold(
        title = screenTitle,
        onBack = onBack,
        backContentDescription = backLabel,
        bottomContentPadding = bottomContentPadding,
        scrollHost = SettingsPageScrollHost.External,
    ) {
        IconSettingsContent(
            state = state,
            viewModel = viewModel,
            context = context,
            iconGroups = iconGroups,
            iconAppearance = iconAppearance,
            darkIconOverrideEnabled = darkIconOverrideEnabled,
            darkAppIcon = darkAppIcon,
        )
    }
}

// 提取 IconOption 和 IconGroup 以便 Content 使用 (如果它们在 Screen 内部定义，需要移出来或传递)
// 原代码中它们是在 Screen 内部定义的。我应该把它们移到顶层或 companion object，或者作为参数传递。
// 为简单起见，我把它们作为参数传递，或者在 Content 内部重新定义（如果有必要）。
// 但最好是把数据定义移出去。
// 不过为了最小化改动，我还是在 Content 重新定义或者接受 pass-in。
// 原代码 line 54-83 定义了数据。
// 我直接把 LazyVerticalGrid 的内容提取到 Content。

@Composable
fun IconSettingsContent(
    modifier: Modifier = Modifier,
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    context: android.content.Context,
    iconGroups: List<IconGroup>,
    iconAppearance: AppIconAppearance,
    darkIconOverrideEnabled: Boolean = false,
    darkAppIcon: String = state.appIcon,
) {
    var editingDarkSlot by rememberSaveable { mutableStateOf(SettingsManager.isSystemNightMode(context)) }
    val systemNightMode = (LocalConfiguration.current.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val activeEditingDark = darkIconOverrideEnabled && editingDarkSlot
    val selectedIconKey = if (activeEditingDark) darkAppIcon else state.appIcon
    val previewAppearance = if (darkIconOverrideEnabled && iconAppearance == AppIconAppearance.FOLLOW_SYSTEM) {
        if (editingDarkSlot) AppIconAppearance.DARK else AppIconAppearance.LIGHT
    } else {
        iconAppearance
    }
    val lightSlotPreviewAppearance = if (iconAppearance == AppIconAppearance.FOLLOW_SYSTEM) AppIconAppearance.LIGHT else iconAppearance
    val darkSlotPreviewAppearance = if (iconAppearance == AppIconAppearance.FOLLOW_SYSTEM) AppIconAppearance.DARK else iconAppearance
    val allIconOptions = remember(iconGroups) { iconGroups.flatMap { it.icons } }
    val lightIconOption = allIconOptions.firstOrNull { it.key == state.appIcon }
    val darkIconOption = allIconOptions.firstOrNull { it.key == darkAppIcon }
    val lightIconName = lightIconOption?.let { stringResource(it.nameResId) } ?: state.appIcon
    val darkIconName = darkIconOption?.let { stringResource(it.nameResId) } ?: darkAppIcon
    val lightIconDesc = lightIconOption?.let { stringResource(it.descResId) }.orEmpty()
    val contentBottomPadding = resolveBottomSafeAreaPadding(
        navigationBarsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
        extraBottomPadding = 24.dp
    )
    val themeIconIndex = com.android.purebilibili.core.theme.LocalAppThemeIconPaletteIndex.current
    val appearanceFollowSystem = stringResource(R.string.icon_appearance_follow_system)
    val appearanceLight = stringResource(R.string.icon_appearance_light)
    val appearanceDark = stringResource(R.string.icon_appearance_dark)

    LazyVerticalGrid(
        state = rememberStatusBarLazyGridState(),
        columns = GridCells.Adaptive(minSize = 100.dp),
        contentPadding = settingsScrollContentPadding(
            extraTop = 12.dp,
            extraBottom = contentBottomPadding,
            extraHorizontal = 16.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize()
    ) {
            // 顶部实时图标展示：开启深浅色分模式时并排实时展示两套图标，点击即可切换编辑槽位
            item(span = { GridItemSpan(maxLineSpan) }) {
                if (darkIconOverrideEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        IconModeLivePreviewCard(
                            modeLabel = stringResource(R.string.icon_dark_override_slot_light),
                            iconName = lightIconName,
                            iconRes = resolveIconOptionPreviewRes(state.appIcon, lightSlotPreviewAppearance, themeIconIndex),
                            isDarkCanvas = false,
                            isEditing = !editingDarkSlot,
                            isSystemActive = !systemNightMode,
                            onClick = { editingDarkSlot = false },
                            modifier = Modifier.weight(1f),
                        )
                        IconModeLivePreviewCard(
                            modeLabel = stringResource(R.string.icon_dark_override_slot_dark),
                            iconName = darkIconName,
                            iconRes = resolveIconOptionPreviewRes(darkAppIcon, darkSlotPreviewAppearance, themeIconIndex),
                            isDarkCanvas = true,
                            isEditing = editingDarkSlot,
                            isSystemActive = systemNightMode,
                            onClick = { editingDarkSlot = true },
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    SingleIconLivePreviewCard(
                        iconName = lightIconName,
                        iconDesc = lightIconDesc,
                        iconRes = resolveIconOptionPreviewRes(state.appIcon, iconAppearance, themeIconIndex),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AppShapes.container(ContainerLevel.Card))
                        .background(AppSurfaceTokens.cardContainer())
                ) {
                    AppSwitchPreference(
                        icon = com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon(com.android.purebilibili.feature.settings.SettingsIconRole.THEME_MODE),
                        title = stringResource(R.string.icon_dark_override_title),
                        subtitle = stringResource(R.string.icon_dark_override_summary),
                        checked = darkIconOverrideEnabled,
                        onCheckedChange = viewModel::setAppIconDarkOverrideEnabled,
                    )
                    AppPreferenceDivider()
                    SettingsSingleChoicePreference(
                        icon = com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon(com.android.purebilibili.feature.settings.SettingsIconRole.MAID_ICON_APPEARANCE),
                        title = stringResource(R.string.icon_appearance_title),
                        subtitle = stringResource(R.string.icon_appearance_summary),
                        options = listOf(
                            AppSegmentOption(AppIconAppearance.FOLLOW_SYSTEM, appearanceFollowSystem),
                            AppSegmentOption(AppIconAppearance.LIGHT, appearanceLight),
                            AppSegmentOption(AppIconAppearance.DARK, appearanceDark)
                        ),
                        selectedValue = iconAppearance,
                        onSelectionChange = viewModel::setAppIconAppearance
                    )
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                BiliPaiIconLiveColorEditor(
                    onApply = { colors, primary ->
                        viewModel.applyBiliPaiIconColor(colors, primary, forDarkMode = activeEditingDark)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                CustomAppIconEditor(
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            iconGroups.forEach { group ->
                // 分组标题 + 当前编辑槽位指示
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 2.dp, start = 4.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        AppText(
                            text = stringResource(group.titleResId),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = AppContentColors.primaryText(),
                        )
                        if (darkIconOverrideEnabled) {
                            val accent = AppContentColors.accent()
                            AppText(
                                text = stringResource(
                                    if (editingDarkSlot) R.string.icon_group_editing_dark
                                    else R.string.icon_group_editing_light
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = accent,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.14f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                items(group.icons, key = { it.key }) { option ->
                    val isSelected = selectedIconKey == option.key
                    val optionAccessibilityLabel = stringResource(option.nameResId) + ", " +
                        stringResource(option.descResId)

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(AppShapes.container(ContainerLevel.Dialog))
                            .clickable {
                                if (!isSelected) {
                                    AppStatusPillBus.showOrToast(context, context.getString(R.string.icon_settings_switching))
                                    if (activeEditingDark) {
                                        viewModel.setAppIconDark(option.key)
                                    } else {
                                        viewModel.setAppIcon(option.key)
                                    }
                                }
                            }
                            .padding(8.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(72.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            // 图标主体
                            // iOS App Icon 形状: 连续曲率圆角 (Squircle)
                            val iconShape = AppShapes.container(ContainerLevel.Dialog)
                            PageAwareAsyncImage(
                                model = resolveIconOptionPreviewRes(option.key, previewAppearance, themeIconIndex),
                                contentDescription = optionAccessibilityLabel,
                                modifier = Modifier
                                    .size(64.dp)
                                    .shadow(
                                        elevation = 8.dp,
                                        shape = iconShape,
                                        spotColor = Color.Black.copy(alpha = 0.15f)
                                    )
                                    .clip(iconShape)
                                    .then(
                                        if (isSelected) Modifier.border(
                                            width = 2.dp,
                                            color = AppContentColors.accent(),
                                            shape = iconShape
                                        ) else Modifier
                                    )
                            )

                            // 选中标记 (右下角悬浮)
                            androidx.compose.animation.AnimatedVisibility(
                                visible = isSelected,
                                enter = scaleIn(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                                exit = scaleOut() + fadeOut(),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(x = 6.dp, y = 6.dp)
                            ) {
                                AppIcon(
                                    rememberSettingsVector(R.drawable.ph_check_circle_24, R.drawable.ms_check_circle_fill_24),
                                    contentDescription = null,
                                    tint = AppContentColors.accent(),
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(AppSurfaceTokens.cardContainer(), androidx.compose.foundation.shape.CircleShape)
                                        .border(2.dp, AppSurfaceTokens.cardContainer(), androidx.compose.foundation.shape.CircleShape)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        AppText(
                            text = stringResource(option.nameResId),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) AppContentColors.accent()
                                    else AppContentColors.primaryText(),
                            textAlign = TextAlign.Center,
                            maxLines = if (option.key == com.android.purebilibili.core.store.BILIPAI_THEME_ICON_KEY) 2 else 1,
                        )
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, start = 4.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppIcon(
                        rememberSettingsVector(R.drawable.ph_info_24, R.drawable.ms_info_24),
                        contentDescription = null,
                        tint = AppContentColors.secondaryText(),
                        modifier = Modifier.size(16.dp),
                    )
                    AppText(
                        text = stringResource(R.string.icon_settings_apply_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
            }
        }
    }

@Composable
private fun SingleIconLivePreviewCard(
    iconName: String,
    iconDesc: String,
    iconRes: Int,
    modifier: Modifier = Modifier,
) {
    val iconShape = AppShapes.container(ContainerLevel.Dialog)
    Row(
        modifier = modifier
            .clip(AppShapes.container(ContainerLevel.Card))
            .background(AppSurfaceTokens.cardContainer())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Crossfade(targetState = iconRes, label = "singleIconLivePreview") { res ->
            PageAwareAsyncImage(
                model = res,
                contentDescription = iconName,
                modifier = Modifier
                    .size(56.dp)
                    .shadow(6.dp, iconShape, spotColor = Color.Black.copy(alpha = 0.16f))
                    .clip(iconShape),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            AppText(
                text = stringResource(R.string.icon_preview_current_label),
                style = MaterialTheme.typography.labelMedium,
                color = AppContentColors.secondaryText(),
            )
            AppText(
                text = iconName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = AppContentColors.primaryText(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (iconDesc.isNotEmpty()) {
                AppText(
                    text = iconDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun IconModeLivePreviewCard(
    modeLabel: String,
    iconName: String,
    iconRes: Int,
    isDarkCanvas: Boolean,
    isEditing: Boolean,
    isSystemActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = AppShapes.container(ContainerLevel.Card)
    val iconShape = AppShapes.container(ContainerLevel.Dialog)
    val accent = AppContentColors.accent()
    val canvasColor = if (isDarkCanvas) Color(0xFF17191F) else Color(0xFFF2F4F8)
    val primaryOnCanvas = if (isDarkCanvas) Color(0xFFF3F5FA) else Color(0xFF181B22)
    val secondaryOnCanvas = if (isDarkCanvas) Color(0xFFA7B0C0) else Color(0xFF5D6575)
    val borderColor = if (isEditing) accent else primaryOnCanvas.copy(alpha = 0.10f)

    Column(
        modifier = modifier
            .clip(cardShape)
            .background(canvasColor)
            .border(width = if (isEditing) 2.dp else 1.dp, color = borderColor, shape = cardShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            AppText(
                text = modeLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = primaryOnCanvas,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (isSystemActive) {
                AppText(
                    text = stringResource(R.string.icon_preview_active_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(accent.copy(alpha = if (isDarkCanvas) 0.22f else 0.14f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        Crossfade(targetState = iconRes, label = "modeIconLivePreview") { res ->
            PageAwareAsyncImage(
                model = res,
                contentDescription = "$modeLabel - $iconName",
                modifier = Modifier
                    .size(56.dp)
                    .shadow(8.dp, iconShape, spotColor = Color.Black.copy(alpha = if (isDarkCanvas) 0.45f else 0.18f))
                    .clip(iconShape),
            )
        }
        AppText(
            text = iconName,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = primaryOnCanvas,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        AppText(
            text = stringResource(
                if (isEditing) R.string.icon_preview_editing_badge else R.string.icon_preview_tap_to_edit
            ),
            style = MaterialTheme.typography.labelSmall,
            color = if (isEditing) accent else secondaryOnCanvas,
            maxLines = 1,
        )
    }
}
