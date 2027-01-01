package com.android.purebilibili.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AdaptiveAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppContentDialogLayoutPolicy
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppDialogBackState
import com.android.purebilibili.core.ui.AppDialogPredictiveBackHandler
import com.android.purebilibili.core.ui.AppPopupStatusPillHost
import com.android.purebilibili.core.ui.AppPopupSurface
import com.android.purebilibili.core.ui.AppPopupSurfaceType
import com.android.purebilibili.core.ui.AppSemanticIconFamily
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.LocalAppPopupWindowHostRenderer
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.ModalWindowBlurBehindEffect
import com.android.purebilibili.core.ui.appContentDialogWidth
import com.android.purebilibili.core.ui.appDialogBackMotion
import com.android.purebilibili.core.ui.currentAppSemanticIconFamily
import com.android.purebilibili.core.ui.rememberAppPhosphorIconOrNull
import com.android.purebilibili.core.ui.resolveAppContentDialogLayoutPolicy
import com.android.purebilibili.core.ui.resolveAppContentDialogProperties
import kotlin.math.round
import top.yukonga.miuix.kmp.basic.DropdownItem
import com.android.purebilibili.core.ui.toCachedImageVector
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.CallOutMenu
import top.yukonga.miuix.kmp.icon.symbol.Ok as NativeCheck
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.preference.WindowSpinnerPreference

enum class AppSingleChoicePresentation(val storageValue: String) {
    WINDOW_POPUP("window_popup"),
    CENTERED_DIALOG("centered_dialog");

    companion object {
        fun fromStorageValue(value: String?): AppSingleChoicePresentation =
            entries.firstOrNull { it.storageValue == value } ?: WINDOW_POPUP
    }
}

val LocalAppSingleChoicePresentation = compositionLocalOf {
    AppSingleChoicePresentation.WINDOW_POPUP
}

/**
 * 玻璃材质宿主渲染单选弹窗时的请求载荷。
 *
 * [options]/[selectedValue] 经类型擦除传入（值仍为调用点的原始对象，按 equals 比较），
 * 宿主回传选中值后由调用点还原泛型分发。携带可组合的前导视觉 lambda，
 * 不标记稳定注解；每次打开都以新实例下发。
 */
data class AppSingleChoicePopupRequest(
    val title: String,
    val options: List<AppChoiceOption<Any>>,
    val selectedValue: Any?,
    /** 触发行在窗口坐标系中的边界；居中弹窗模式可为 null。 */
    val anchorBoundsInWindow: androidx.compose.ui.geometry.Rect?,
    val centered: Boolean,
    /** 每项前导视觉（如色彩风格小样）；提供时小样占 leading，选中勾固定在 trailing。 */
    val optionLeading: (@Composable (Any?) -> Unit)? = null,
    /** 玻璃分支中的真实行尾控件及其独立图层；原生弹窗不提供这些参数。 */
    val controlBoundsInWindow: androidx.compose.ui.geometry.Rect? = null,
    val sourceLayer: androidx.compose.ui.graphics.layer.GraphicsLayer? = null,
    val onSourceVisibilityChange: (Boolean) -> Unit = {},
    val carriedPress: AppSingleChoicePopupPress? = null,
    val menu: AppGlassMenuRequest? = null,
    /** 菜单定位沿用打开时的快照，文字形变跟随列表中的控件。 */
    val liveControlBounds: State<androidx.compose.ui.geometry.Rect?>? = null,
)

/**
 * 由玻璃材质宿主提供的单选弹窗呈现器。
 *
 * 仅在材质宿主（如设置的液态玻璃层）显式提供时生效；未提供（默认 null）时
 * 单选条目保持 Miuix 滚轮 / MD3 菜单 / 居中弹窗的原生路径不变。
 */
fun interface AppSingleChoicePopupPresenter {
    fun present(
        request: AppSingleChoicePopupRequest,
        onSelect: (Any?) -> Unit,
    )
}

val LocalAppSingleChoicePopupPresenter = compositionLocalOf<AppSingleChoicePopupPresenter?> { null }

@Immutable
data class AppChoiceOption<T>(
    val value: T,
    val label: String,
    val description: String? = null,
)

@Composable
fun <T> AppSingleChoicePreference(
    title: String,
    selectedValue: T?,
    options: List<AppChoiceOption<T>>,
    onValueChange: (T) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    enabled: Boolean = true,
    iconTint: Color = AppContentColors.secondaryText(),
    dialogTitle: String = title,
    leadingContent: (@Composable () -> Unit)? = null,
    /**
     * 可选的每项前导视觉（例如色彩风格的三色小样）。
     * 下拉菜单和居中弹窗均在名称前显示小样；Miuix 窗口菜单沿用原生图标槽。
     */
    optionLeading: (@Composable (T) -> Unit)? = null,
    presentation: AppSingleChoicePresentation = LocalAppSingleChoicePresentation.current,
) {
    // 液态玻璃材质分支：玻璃宿主提供 presenter 时，行尾与弹窗整体交给宿主渲染；
    // 未提供时以下 Miuix/MD3 原生路径保持不变。
    val menuPresenter = LocalAppGlassMenuPresenter.current
    val sameWindow = menuPresenter == null || menuPresenter.ownerView === androidx.compose.ui.platform.LocalView.current
    val glassPresenter = LocalAppSingleChoicePopupPresenter.current.takeIf {
        sameWindow && LocalAppThemeConfig.current.popupGlassEnabled
    }
    if (glassPresenter != null) {
        // 仅持有 LayoutCoordinates 引用，滚动期不遍历坐标树也不回写快照状态；
        // 仅在点击/按住打开弹窗或弹窗展示期间更新控制区边界。
        val anchorCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
        val controlCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
        val selectedLabel = options.firstOrNull { it.value == selectedValue }?.label
        val controlBounds = remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
        var sourceVisible by remember { mutableStateOf(true) }
        val controlLayer = androidx.compose.ui.graphics.rememberGraphicsLayer()
        val selectWithFeedback = appValueChangeWithFeedback<Any?> { value ->
            @Suppress("UNCHECKED_CAST")
            if (value != null && shouldDispatchAppChoiceSelection(selectedValue, value as T)) {
                onValueChange(value as T)
            }
        }
        val presentChoice: (AppSingleChoicePopupPress?) -> Unit = { press ->
            val currentAnchor = anchorCoords[0]?.takeIf { it.isAttached }?.boundsInWindow()
            val currentControl = controlCoords[0]?.takeIf { it.isAttached }?.boundsInWindow(clipBounds = false)
            controlBounds.value = currentControl
            @Suppress("UNCHECKED_CAST")
            glassPresenter.present(
                request = AppSingleChoicePopupRequest(
                    title = dialogTitle,
                    carriedPress = press,
                    options = options as List<AppChoiceOption<Any>>,
                    selectedValue = selectedValue as Any?,
                    anchorBoundsInWindow = currentAnchor,
                    centered = presentation == AppSingleChoicePresentation.CENTERED_DIALOG,
                    controlBoundsInWindow = currentControl,
                    liveControlBounds = controlBounds,
                    sourceLayer = controlLayer,
                    onSourceVisibilityChange = { visible -> sourceVisible = visible },
                    optionLeading = if (optionLeading != null) {
                        { value -> optionLeading(value as T) }
                    } else {
                        null
                    },
                ),
                onSelect = selectWithFeedback,
            )
        }
        Box(
            modifier = modifier
                .alpha(if (enabled) 1f else 0.6f)
                .onPlaced { anchorCoords[0] = it },
        ) {
            AppPreference(
                icon = icon,
                title = title,
                subtitle = subtitle,
                value = null,
                leadingContent = leadingContent,
                trailingContent = {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 160.dp)
                            .heightIn(min = 32.dp)
                            .onPlaced {
                                controlCoords[0] = it
                                if (!sourceVisible) {
                                    controlBounds.value = it.boundsInWindow(clipBounds = false)
                                }
                            }
                            .drawWithContent {
                                controlLayer.record { this@drawWithContent.drawContent() }
                                if (sourceVisible) drawLayer(controlLayer)
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppGlassChoiceValueText(
                            text = selectedLabel.orEmpty(),
                            // Match the corresponding native preference value; glass only changes the control surface.
                            style = if (LocalAppUiStyle.current == AppUiStyle.MIUIX ||
                                com.android.purebilibili.core.ui.rememberResolvedAppListItemStyle() == com.android.purebilibili.core.ui.AppListItemStyle.NATIVE
                            ) {
                                MaterialTheme.typography.bodySmall
                            } else MaterialTheme.typography.bodyMedium,
                            color = AppContentColors.secondaryText(),
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (enabled) {
                            Spacer(Modifier.width(6.dp))
                            val phosphorUnfold = rememberAppPhosphorIconOrNull("UnfoldMore")
                            val useMiuixIcons = phosphorUnfold == null && currentAppSemanticIconFamily() == AppSemanticIconFamily.MIUIX
                            Icon(
                                imageVector = phosphorUnfold
                                    ?: if (useMiuixIcons) MiuixIcons.Symbol.CallOutMenu.toCachedImageVector(SymbolWeights.Light) else Icons.Default.UnfoldMore,
                                contentDescription = null,
                                tint = AppContentColors.secondaryText(),
                                modifier = if (useMiuixIcons) Modifier.size(width = 10.dp, height = 16.dp) else Modifier.size(16.dp),
                            )
                        }
                    }
                },
                onClick = if (enabled) {
                    {
                        presentChoice(null)
                    }
                } else {
                    null
                },
                iconTint = iconTint,
                showChevron = false,
            )
        }
        return
    }

    if (presentation == AppSingleChoicePresentation.WINDOW_POPUP &&
        LocalAppUiStyle.current == AppUiStyle.MIUIX
    ) {
        val selectedIndex = options.indexOfFirst { it.value == selectedValue }
        val dropdownItems = remember(options, optionLeading) {
            options.map { option ->
                DropdownItem(
                    text = option.label,
                    summary = option.description,
                    icon = if (optionLeading != null) {
                        { iconModifier -> Box(modifier = iconModifier) { optionLeading(option.value) } }
                    } else null,
                )
            }
        }
        val menuHaptic = com.android.purebilibili.core.ui.rememberAppHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.MENUS)
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalHapticFeedback provides menuHaptic) {
            WindowSpinnerPreference(
                items = dropdownItems,
                selectedIndex = selectedIndex,
                title = title,
                summary = subtitle,
                enabled = enabled,
                modifier = modifier.alpha(if (enabled) 1f else 0.6f),
                startAction = leadingContent ?: icon?.let { imageVector ->
                    {
                        if (useColorfulPreferenceIcons() || com.android.purebilibili.core.ui.rememberResolvedAppIconStyle() == com.android.purebilibili.core.ui.AppIconStyle.THEME_CONTAINER) {
                            AppPreferenceLeadingIcon(title = title, imageVector = imageVector)
                        } else {
                            // Keep the original spinner renderer outside Miuix settings.
                            Icon(
                                imageVector = imageVector,
                                contentDescription = null,
                                tint = rememberAdaptivePreferenceIconTint(iconTint),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                },
                onSelectedIndexChange = { index ->
                    options.getOrNull(index)?.value?.let { requestedValue ->
                        if (shouldDispatchAppChoiceSelection(selectedValue, requestedValue)) {
                            onValueChange(requestedValue)
                        }
                    }
                },
            )
        }
        return
    }

    // MD3 预设或居中弹窗模式：统一样式渲染条目，保证列表间距与弹出样式无关。
    // 「跟随选项弹出」时点击条目在锚点处展开 MD3 DropdownMenu。

    var dialogVisible by rememberSaveable { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.value == selectedValue }?.label
    val useWindowMenu = presentation == AppSingleChoicePresentation.WINDOW_POPUP

    Box(modifier = modifier.alpha(if (enabled) 1f else 0.6f)) {
        AppPreference(
            icon = icon,
            title = title,
            subtitle = subtitle,
            value = selectedLabel,
            leadingContent = leadingContent,
            onClick = when {
                !enabled -> null
                useWindowMenu -> ({ menuExpanded = true })
                else -> ({ dialogVisible = true })
            },
            iconTint = iconTint,
            showChevron = enabled,
            // 跟随弹出的菜单锚定在行尾部（值区域）：点击的是行尾的当前值，
            // 菜单在其下方展开，符合 M3「菜单锚定触发元素」的规范。
            trailingContent = if (useWindowMenu) {
                {
                    AppDropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        options.forEach { option ->
                            val selected = option.value == selectedValue
                            AppDropdownMenuItem(
                                text = {
                                    Column {
                                        AppText(
                                            text = option.label,
                                            style = MaterialTheme.typography.bodyLarge,
                                        )
                                        option.description?.let { description ->
                                            AppText(
                                                text = description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = AppContentColors.secondaryText(),
                                            )
                                        }
                                    }
                                },
                                leadingIcon = if (optionLeading != null) {
                                    { optionLeading(option.value) }
                                } else {
                                    null
                                },
                                trailingIcon = if (selected) {
                                    {
                                        val phosphorCheck = rememberAppPhosphorIconOrNull("Check")
                                        val useMiuixIcons = phosphorCheck == null && currentAppSemanticIconFamily() == AppSemanticIconFamily.MIUIX
                                        Icon(
                                            imageVector = phosphorCheck
                                                ?: if (useMiuixIcons) MiuixIcons.Symbol.NativeCheck.toCachedImageVector() else Icons.Default.Check,
                                            contentDescription = null,
                                            tint = AppContentColors.link(),
                                            modifier = if (useMiuixIcons || phosphorCheck != null) Modifier.size(20.dp) else Modifier,
                                        )
                                    }
                                } else {
                                    null
                                },
                                selected = selected,
                                onClick = {
                                    menuExpanded = false
                                    if (shouldDispatchAppChoiceSelection(selectedValue, option.value)) {
                                        onValueChange(option.value)
                                    }
                                },
                            )
                        }
                    }
                }
            } else {
                null
            },
        )
    }

    if (dialogVisible) {
        AppSingleChoiceDialog(
            title = dialogTitle,
            selectedValue = selectedValue,
            options = options,
            optionLeading = optionLeading,
            onValueSelected = { value ->
                if (shouldDispatchAppChoiceSelection(selectedValue, value)) {
                    onValueChange(value)
                }
                dialogVisible = false
            },
            onDismissRequest = { dialogVisible = false },
        )
    }
}

@Composable
fun <T> AppSingleChoiceDialog(
    title: String,
    selectedValue: T?,
    options: List<AppChoiceOption<T>>,
    onValueSelected: (T) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sectionTitleBefore: (@Composable (T) -> String?)? = null,
    optionLeading: (@Composable (T) -> Unit)? = null,
) {
    val configuration = LocalConfiguration.current
    val maxDialogHeight = (configuration.screenHeightDp * 0.8f).dp
    val layoutPolicy = remember { resolveAppContentDialogLayoutPolicy(maxWidthDp = 420) }
    // Dialog 使用独立平台窗口；在进入窗口子组合前固定应用主题色，避免其默认色
    // 在“系统深色 + 应用手动浅色”时从窗口配置重新跟随系统。
    val dialogContentColor = AppContentColors.primaryText()
    val dialogSecondaryContentColor = AppContentColors.secondaryText()
    val choices: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            options.forEach { option ->
                sectionTitleBefore?.invoke(option.value)?.let { section ->
                    AppText(
                        text = section,
                        style = MaterialTheme.typography.labelLarge,
                        color = AppContentColors.accent(),
                        modifier = Modifier
                            .padding(start = 16.dp, top = 16.dp, bottom = 4.dp)
                            .semantics { heading() },
                    )
                }
                AppSingleChoiceRow(
                    selected = option.value == selectedValue,
                    onClick = { onValueSelected(option.value) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    optionLeading?.invoke(option.value)
                    Column(modifier = Modifier.weight(1f)) {
                        AppText(
                            text = option.label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = dialogContentColor,
                        )
                        option.description?.let { description ->
                            Spacer(modifier = Modifier.height(2.dp))
                            AppText(
                                text = description,
                                style = MaterialTheme.typography.bodySmall,
                                color = dialogSecondaryContentColor,
                            )
                        }
                    }
                }
            }
        }
    }

    // 同窗玻璃单选由设置宿主处理。已有玻璃窗口的回退继续使用原来的表面与排版。
    if (LocalAppThemeConfig.current.popupGlassEnabled && LocalAppPopupWindowHostRenderer.current != null) {
        PreferenceGlassDialog(
            onDismissRequest = onDismissRequest,
            layoutPolicy = layoutPolicy,
            modifier = modifier,
            surfaceModifier = Modifier
                .appContentDialogWidth(policy = layoutPolicy, wrapHeight = false)
                .heightIn(max = maxDialogHeight),
        ) {
            Column(Modifier.padding(vertical = 12.dp)) {
                AppText(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = dialogContentColor,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                )
                choices()
            }
        }
    } else {
        NativePreferenceDialog(
            title = title,
            onDismissRequest = onDismissRequest,
            layoutPolicy = layoutPolicy,
            modifier = modifier.heightIn(max = maxDialogHeight),
            content = choices,
        )
    }
}

@Composable
fun AppSliderDialogPreference(
    title: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    steps: Int = 0,
    enabled: Boolean = true,
    iconTint: Color = AppContentColors.secondaryText(),
    valueFormatter: (Float) -> String = { it.toString() },
    dialogTitle: String = title,
) {
    var dialogVisible by rememberSaveable { mutableStateOf(false) }

    Box(modifier = modifier.alpha(if (enabled) 1f else 0.6f)) {
        AppPreference(
            icon = icon,
            title = title,
            subtitle = subtitle,
            value = valueFormatter(value),
            onClick = if (enabled) ({ dialogVisible = true }) else null,
            iconTint = iconTint,
            showChevron = enabled,
        )
    }

    if (dialogVisible) {
        AppSliderDialog(
            title = dialogTitle,
            value = value,
            valueRange = valueRange,
            steps = steps,
            valueFormatter = valueFormatter,
            onConfirm = { resolvedValue ->
                onValueChange(resolvedValue)
                dialogVisible = false
            },
            onDismissRequest = { dialogVisible = false },
        )
    }
}

@Composable
fun AppSliderDialog(
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onConfirm: (Float) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    valueFormatter: (Float) -> String = { it.toString() },
) {
    var draftValue by remember(value, valueRange, steps) {
        mutableFloatStateOf(resolveAppSliderDialogValue(value, valueRange, steps))
    }
    val resolvedDraftValue = resolveAppSliderDialogValue(draftValue, valueRange, steps)
    val layoutPolicy = remember { resolveAppContentDialogLayoutPolicy() }
    val confirm = { onConfirm(resolvedDraftValue) }
    val slider: @Composable () -> Unit = {
        Column {
            AppText(
                text = valueFormatter(resolvedDraftValue),
                style = MaterialTheme.typography.titleMedium,
                color = AppContentColors.link(),
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Spacer(modifier = Modifier.height(8.dp))
            AppSlider(
                value = draftValue,
                onValueChange = { draftValue = it },
                valueRange = valueRange,
                steps = steps,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    if (LocalAppThemeConfig.current.popupGlassEnabled && LocalAppPopupWindowHostRenderer.current != null) {
        PreferenceGlassDialog(
            onDismissRequest = onDismissRequest,
            layoutPolicy = layoutPolicy,
            modifier = modifier,
            surfaceModifier = Modifier.appContentDialogWidth(policy = layoutPolicy),
        ) {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 20.dp)) {
                AppText(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = AppContentColors.primaryText(),
                )
                Spacer(modifier = Modifier.height(18.dp))
                slider()
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppTextButton(onClick = onDismissRequest) { AppText(androidx.compose.ui.res.stringResource(com.android.purebilibili.designsystem.R.string.ds_action_cancel)) }
                    Spacer(modifier = Modifier.width(8.dp))
                    AppTextButton(onClick = confirm) { AppText(androidx.compose.ui.res.stringResource(com.android.purebilibili.designsystem.R.string.ds_action_confirm)) }
                }
            }
        }
    } else {
        NativePreferenceDialog(
            title = title,
            onDismissRequest = onDismissRequest,
            layoutPolicy = layoutPolicy,
            modifier = modifier,
            confirmButton = { AppDialogAction(onClick = confirm) { AppText(androidx.compose.ui.res.stringResource(com.android.purebilibili.designsystem.R.string.ds_action_confirm)) } },
            dismissButton = { AppDialogAction(onClick = onDismissRequest) { AppText(androidx.compose.ui.res.stringResource(com.android.purebilibili.designsystem.R.string.ds_action_cancel)) } },
        ) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) { slider() }
        }
    }
}

@Composable
private fun NativePreferenceDialog(
    title: String,
    onDismissRequest: () -> Unit,
    layoutPolicy: AppContentDialogLayoutPolicy,
    modifier: Modifier = Modifier,
    confirmButton: (@Composable () -> Unit)? = null,
    dismissButton: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val config = LocalAppThemeConfig.current
    // 弹窗玻璃关闭或当前窗口无法提供玻璃宿主时，容器与控件均按所选主题渲染。
    CompositionLocalProvider(LocalAppThemeConfig provides config.copy(popupGlassEnabled = false)) {
        AdaptiveAlertDialog(
            onDismissRequest = onDismissRequest,
            modifier = modifier.widthIn(max = layoutPolicy.maxWidthDp.dp),
            title = { AppText(title) },
            text = content,
            confirmButton = confirmButton,
            dismissButton = dismissButton,
            contentLayout = layoutPolicy,
            keepCenteredInMiuix = true,
        )
    }
}

@Composable
private fun PreferenceGlassDialog(
    onDismissRequest: () -> Unit,
    layoutPolicy: AppContentDialogLayoutPolicy,
    modifier: Modifier,
    surfaceModifier: Modifier,
    content: @Composable () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = resolveAppContentDialogProperties(
            usePlatformDefaultWidth = layoutPolicy.usePlatformDefaultWidth,
        ),
    ) {
        val back = remember { AppDialogBackState() }
        AppDialogPredictiveBackHandler(back, onBackCompleted = onDismissRequest)
        ModalWindowBlurBehindEffect(progress = { 1f - back.progress })
        AppPopupStatusPillHost()
        AppPopupSurface(
            type = AppPopupSurfaceType.DIALOG,
            modifier = modifier.appDialogBackMotion(state = back) { back.progress }.then(surfaceModifier),
            shape = AppShapes.container(ContainerLevel.Dialog),
            containerColor = AppSurfaceTokens.surfaceContainerHigh(),
            content = content,
        )
    }
}

fun <T> shouldDispatchAppChoiceSelection(
    selectedValue: T?,
    requestedValue: T,
): Boolean = selectedValue != requestedValue

fun resolveAppSliderDialogValue(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
): Float {
    val start = valueRange.start
    val end = valueRange.endInclusive
    if (end <= start) return start

    val clamped = value.coerceIn(start, end)
    val intervalCount = steps.coerceAtLeast(0) + 1
    if (intervalCount <= 1) return clamped

    val startDouble = start.toDouble()
    val spanDouble = end.toDouble() - startDouble
    val tickIndex = round(((clamped.toDouble() - startDouble) / spanDouble) * intervalCount)
        .toInt()
        .coerceIn(0, intervalCount)
    if (tickIndex == 0) return start
    if (tickIndex == intervalCount) return end
    return (startDouble + (spanDouble * tickIndex) / intervalCount)
        .toFloat()
        .coerceIn(start, end)
}
