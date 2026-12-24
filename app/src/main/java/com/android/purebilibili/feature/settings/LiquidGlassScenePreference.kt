package com.android.purebilibili.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.localizedDescription
import com.android.purebilibili.core.ui.localizedTitle
import com.android.purebilibili.core.ui.components.AppIcon
import androidx.compose.ui.Alignment
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppLiquidGlassScene
import com.android.purebilibili.core.ui.AppLiquidGlassSettings
import com.android.purebilibili.core.ui.components.AppGlassMenu
import com.android.purebilibili.core.ui.components.AppGlassMenuPlacement
import com.android.purebilibili.core.ui.components.rememberAppGlassMenuSource
import com.android.purebilibili.core.ui.components.appGlassMenuSource
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.AppText
import kotlinx.coroutines.launch
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString
import androidx.compose.ui.res.stringResource

internal const val LIQUID_GLASS_SCENES_SETTING_ID = "animation.liquid_glass_scenes"
internal val LIQUID_GLASS_SCENES_TITLE: String get() = localizedString(R.string.w16b_lg_scenes, "液态玻璃场景")

/** 场景偏好独立保存，关闭总开关不会清空选择。 */
@Composable
internal fun LiquidGlassScenePreference(
    enabled: Boolean,
    supported: Boolean = true,
) {
    val context = LocalContext.current
    val settings by remember(context) { SettingsManager.getLiquidGlassScenes(context) }
        .collectAsStateWithLifecycle(initialValue = AppLiquidGlassSettings())
    val scope = rememberCoroutineScope()
    var expanded by rememberSaveable { mutableStateOf(false) }
    val focus by SettingsSearchFocusController.request.collectAsStateWithLifecycle()
    LaunchedEffect(focus?.token) {
        if (focus?.settingId == LIQUID_GLASS_SCENES_SETTING_ID ||
            AppLiquidGlassScene.entries.any { it.settingId == focus?.settingId }) expanded = true
    }
    val popupSource = rememberAppGlassMenuSource()
    val glassAvailable = com.android.purebilibili.core.ui.components.appGlassMenuAvailable()
    val countLabel = "${AppLiquidGlassScene.entries.count(settings::isEnabled)}/${AppLiquidGlassScene.entries.size}"
    SettingsItemAnchor(LIQUID_GLASS_SCENES_SETTING_ID) {
        AppPreference(
            icon = rememberSettingsSemanticIcon(SettingsIconRole.LIQUID_GLASS_SCENES),
            title = LIQUID_GLASS_SCENES_TITLE,
            subtitle = when {
                !supported -> stringResource(R.string.appearance_liquid_glass_unsupported)
                enabled -> stringResource(R.string.w16b_lg_scenes_sub_on)
                else -> stringResource(R.string.w16b_lg_scenes_sub_off)
            },
            value = countLabel.takeUnless { glassAvailable || !supported },
            showChevron = !glassAvailable && supported,
            onClick = if (supported) ({ expanded = true }) else null,
            textColor = AppContentColors.primaryText().copy(alpha = if (supported) 1f else 0.45f),
            iconTint = AppContentColors.secondaryText().copy(alpha = if (supported) 1f else 0.45f),
            trailingContent = if (glassAvailable && supported) {
                {
                    Row(
                        modifier = Modifier.appGlassMenuSource(popupSource, onOpen = { expanded = true }),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AppText(countLabel, color = AppContentColors.secondaryText(),
                            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
                        AppIcon(Icons.AutoMirrored.Filled.ArrowForwardIos, contentDescription = null,
                            tint = AppContentColors.secondaryText().copy(alpha = 0.72f), modifier = Modifier.size(14.dp))
                    }
                }
            } else null,
        )
    }
    val scrollState = rememberScrollState()
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.6f).dp
    val dismiss = { expanded = false }
    val onSceneChanged: (AppLiquidGlassScene, Boolean) -> Unit = { scene, value ->
        scope.launch { SettingsManager.setLiquidGlassSceneEnabled(context, scene, value) }
    }
    // 玻璃交互面板由设置页同窗宿主接管；关闭玻璃或宿主不可用时保留原生 Dialog。
    // 列表的滚动状态显式交给宿主，内部开关不参与菜单滑选或点选后自动关闭。
    val glassHandled = AppGlassMenu(
        expanded = expanded,
        onDismissRequest = dismiss,
        title = LIQUID_GLASS_SCENES_TITLE,
        // 与公共玻璃菜单一致，由真实入口展开并在关闭时收回。
        placement = AppGlassMenuPlacement.ANCHOR_END,
        source = popupSource,
        minWidth = 280.dp,
        maxWidth = 420.dp,
        maxHeight = maxHeight,
        scrollState = scrollState,
        interactiveContent = true,
    ) {
        // 标题、列表和完成按钮共用滚动内容，避免固定页脚截断最后一行。
        Column(
            Modifier.fillMaxWidth().heightIn(max = maxHeight)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    // 只在仍可向下滚动时柔化视口边缘，不遮盖真正的列表末尾。
                    if (scrollState.canScrollForward && size.height > 0f) {
                        val fadeHeight = 24.dp.toPx().coerceAtMost(size.height)
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.Black, Color.Transparent),
                                startY = size.height - fadeHeight,
                                endY = size.height,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                }
                .verticalScroll(scrollState),
        ) {
            AppText(
                LIQUID_GLASS_SCENES_TITLE,
                style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(16.dp),
            )
            LiquidGlassSceneList(
                settings = settings,
                onSceneChanged = onSceneChanged,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            AppTextButton(onClick = dismiss, modifier = Modifier.align(Alignment.End).padding(end = 8.dp, bottom = 8.dp)) { AppText(localizedString(R.string.w11_done, "完成")) }
        }
    }
    if (expanded && !glassHandled) {
        AppAlertDialog(
            onDismissRequest = dismiss,
            title = { AppText(LIQUID_GLASS_SCENES_TITLE) },
            text = {
                LiquidGlassSceneList(
                    settings = settings,
                    onSceneChanged = onSceneChanged,
                    modifier = Modifier.heightIn(max = maxHeight).verticalScroll(scrollState),
                )
            },
            confirmButton = { AppDialogAction(onClick = dismiss) { AppText(localizedString(R.string.w11_done, "完成")) } },
        )
    }
}

/** 原生对话框与玻璃面板仅分开外壳，开关状态、搜索锚点与保存行为共用。 */
@Composable
private fun LiquidGlassSceneList(
    settings: AppLiquidGlassSettings,
    onSceneChanged: (AppLiquidGlassScene, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiSkinState = com.android.purebilibili.core.plugin.skin.LocalUiSkinState.current
    val skinRestrictions = remember(uiSkinState) {
        com.android.purebilibili.core.plugin.skin.resolveUiSkinSettingRestrictions(uiSkinState)
    }
    Column(modifier.fillMaxWidth()) {
        AppLiquidGlassScene.entries.forEachIndexed { index, scene ->
            val restrictedBySkin = skinRestrictions.isGlassSceneRestricted(scene)
            SettingsItemAnchor(scene.settingId) {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(scene.iconRole),
                    title = scene.localizedTitle(),
                    subtitle = if (restrictedBySkin) {
                        "已由皮肤「${skinRestrictions.activeSkinName.orEmpty()}」接管，停用皮肤后自动恢复"
                    } else {
                        scene.localizedDescription()
                    },
                    checked = if (restrictedBySkin) false else settings.isEnabled(scene),
                    enabled = !restrictedBySkin,
                    onCheckedChange = { onSceneChanged(scene, it) },
                )
            }
            if (index < AppLiquidGlassScene.entries.lastIndex) AppPreferenceDivider(startIndent = 0.dp)
        }
    }
}

private val AppLiquidGlassScene.iconRole: SettingsIconRole
    get() = when (this) {
        AppLiquidGlassScene.BOTTOM_DOCK -> SettingsIconRole.GLASS_BOTTOM_DOCK
        AppLiquidGlassScene.HOME_TOP_BAR -> SettingsIconRole.TOP_DOCK_GLASS
        AppLiquidGlassScene.HOME_SEARCH -> SettingsIconRole.HOME_SEARCH_GLASS
        AppLiquidGlassScene.COMMENT_BAR -> SettingsIconRole.INTERACTION_COMMENT
        AppLiquidGlassScene.OTHER_COMPONENTS -> SettingsIconRole.GLASS_GENERAL_COMPONENTS
        AppLiquidGlassScene.PLAYER_CONTROLS -> SettingsIconRole.PLAYBACK
        AppLiquidGlassScene.MENUS_DIALOGS -> SettingsIconRole.CHOICE_MENU_STYLE
        AppLiquidGlassScene.NOW_PLAYING -> SettingsIconRole.NOW_PLAYING_BAR
    }
