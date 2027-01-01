package com.android.purebilibili.core.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppSemanticIconFamily
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.currentAppSemanticIconFamily
import com.android.purebilibili.core.ui.rememberPlatformIcon
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.rememberAppChevronForwardIcon
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.window.WindowCascadingListPopup
import top.yukonga.miuix.kmp.basic.DropdownEntry
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import top.yukonga.miuix.kmp.window.WindowListPopup

/**
 * An action exposed from a page-level overflow menu.
 *
 * [children] open a secondary level inside the same window popup (for example a sort order).
 * Set [waitForGlassDismissal] to false to dispatch an action as soon as it is selected.
 */
@Immutable
data class AppWindowAction(
    val label: String,
    val onClick: (() -> Unit)? = null,
    val icon: ImageVector? = null,
    val iconTint: Color? = null,
    val summary: String? = null,
    val enabled: Boolean = true,
    val selected: Boolean = false,
    val children: List<AppWindowAction> = emptyList(),
    val waitForGlassDismissal: Boolean = true,
    val iconContent: (@Composable (Modifier) -> Unit)? = null,
)

/** 解析当前层级的分组列表；进入子级时返回该子级列表并继承父级禁用状态。 */
internal fun resolveCascadingWindowActionGroups(
    groups: List<List<AppWindowAction>>,
    parentActions: List<AppWindowAction>,
): List<List<AppWindowAction>> {
    val activeParent = parentActions.lastOrNull() ?: return groups.filter { it.isNotEmpty() }
    val children = if (activeParent.enabled) {
        activeParent.children
    } else {
        activeParent.children.map { it.copy(enabled = false) }
    }
    return listOf(children).filter { it.isNotEmpty() }
}

/**
 * Miuix window-level action menu used by page-level overflow buttons.
 *
 * Groups preserve the visual separation between related actions while sharing the same popup
 * implementation as Miuix settings choices.
 */
@Composable
fun AppWindowActionMenu(
    groups: List<List<AppWindowAction>>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    // Explicit anchor sizing is opt-in; existing menus retain native button geometry.
    anchorModifier: Modifier = Modifier,
    compact: Boolean = false,
    onActionSource: ((AppGlassMenuSource) -> Unit)? = null,
    // 独立玻璃胶囊由父层捕获完整材质；内部按钮只保留打开手势。
    source: AppGlassMenuSource? = null,
    sourceCapturedByParent: Boolean = false,
    content: @Composable () -> Unit,
) {
    // 原生窗口菜单统一使用菜单条目与级联布局；紧凑列表仅用于其他材质。
    val glassMenuAvailable = appGlassMenuAvailable()
    val nativeMenu = LocalAppUiStyle.current == AppUiStyle.MIUIX &&
        LocalAppThemeConfig.current.nativeMiuixPopupsEnabled && !glassMenuAvailable
    if (compact && !nativeMenu) {
        AppCompactWindowActionMenu(
            groups = groups,
            modifier = modifier,
            enabled = enabled,
            onExpandedChange = onExpandedChange,
            anchorModifier = anchorModifier,
            onActionSource = onActionSource,
            source = source,
            sourceCapturedByParent = sourceCapturedByParent,
            content = content,
        )
        return
    }
    AppStandardWindowActionMenu(
        groups = { groups },
        hasActions = groups.any { it.isNotEmpty() },
        nativeMenu = nativeMenu,
        glassMenuAvailable = glassMenuAvailable,
        modifier = modifier,
        enabled = enabled,
        onExpandedChange = onExpandedChange,
        anchorModifier = anchorModifier,
        onActionSource = onActionSource,
        source = source,
        sourceCapturedByParent = sourceCapturedByParent,
        content = content,
    )
}

/** 在菜单展开时准备操作。按钮可用性由调用方提供，避免为判断空列表而提前读取。 */
@Composable
fun AppWindowActionMenu(
    actionGroups: @Composable () -> List<List<AppWindowAction>>,
    modifier: Modifier = Modifier,
    hasActions: Boolean = true,
    content: @Composable () -> Unit,
) {
    val glassMenuAvailable = appGlassMenuAvailable()
    AppStandardWindowActionMenu(
        groups = actionGroups,
        hasActions = hasActions,
        nativeMenu = LocalAppUiStyle.current == AppUiStyle.MIUIX &&
            LocalAppThemeConfig.current.nativeMiuixPopupsEnabled && !glassMenuAvailable,
        glassMenuAvailable = glassMenuAvailable,
        modifier = modifier,
        enabled = hasActions,
        content = content,
    )
}

@Composable
private fun AppStandardWindowActionMenu(
    groups: @Composable () -> List<List<AppWindowAction>>,
    hasActions: Boolean,
    nativeMenu: Boolean,
    glassMenuAvailable: Boolean,
    modifier: Modifier,
    enabled: Boolean,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    anchorModifier: Modifier = Modifier,
    onActionSource: ((AppGlassMenuSource) -> Unit)? = null,
    source: AppGlassMenuSource? = null,
    sourceCapturedByParent: Boolean = false,
    content: @Composable () -> Unit,
) {
    if (!nativeMenu) {
        val glassSource = source ?: rememberAppGlassMenuSource()
        var expanded by remember { mutableStateOf(false) }
        var parentActions by remember { mutableStateOf(emptyList<AppWindowAction>()) }
        val menuScrollState = rememberScrollState()
        LaunchedEffect(parentActions) {
            if (expanded) menuScrollState.scrollTo(0)
        }
        Box(modifier = modifier) {
            AppIconButton(
                modifier = anchorModifier.appGlassMenuSource(glassSource, enabled = enabled, captureSurface = !sourceCapturedByParent, onOpen = {
                    parentActions = emptyList()
                    expanded = true
                    onExpandedChange?.invoke(true)
                }),
                onClick = {
                    parentActions = emptyList()
                    expanded = true
                    onExpandedChange?.invoke(true)
                },
                enabled = enabled,
            ) { content() }
            AppDropdownMenu(
                glassSource = glassSource,
                expanded = expanded,
                scrollState = menuScrollState,
                canNavigateBack = { parentActions.isNotEmpty() },
                onNavigateBack = {
                    if (parentActions.isNotEmpty()) parentActions = parentActions.dropLast(1)
                },
                onDismissRequest = {
                    parentActions = emptyList()
                    expanded = false
                    onExpandedChange?.invoke(false)
                },
            ) {
                val allGroups = groups()
                AppCascadingActionMenuBody(
                    groups = allGroups,
                    parentActions = parentActions,
                    compact = false,
                    scrollable = false,
                    glassMenuAvailable = glassMenuAvailable,
                    onPopLevel = {
                        if (parentActions.isNotEmpty()) parentActions = parentActions.dropLast(1)
                    },
                    onPushLevel = { action -> parentActions = parentActions + action },
                    onLeafAction = { action ->
                        expanded = false
                        onExpandedChange?.invoke(false)
                        if (glassSource.isAvailable) onActionSource?.invoke(glassSource)
                        action.onClick?.invoke()
                    },
                )
            }
        }
        return
    }

    var expanded by remember { mutableStateOf(false) }
    var popupMounted by remember { mutableStateOf(false) }
    fun dismiss() {
        if (expanded) {
            expanded = false
            onExpandedChange?.invoke(false)
        }
    }
    Box(modifier = modifier) {
        AppIconButton(
            modifier = anchorModifier,
            enabled = enabled && hasActions,
            onClick = {
                popupMounted = true
                expanded = true
                onExpandedChange?.invoke(true)
            },
        ) { content() }
        if (popupMounted) {
            val selectNativeAction = appValueChangeWithFeedback<AppWindowAction>(
                scene = com.android.purebilibili.core.ui.AppHapticScene.MENUS,
                onValueChange = { action ->
                    if (expanded) {
                        dismiss()
                        action.onClick?.invoke()
                    }
                },
            )
            val actionGroups = groups()
            val entries = remember(actionGroups, selectNativeAction) {
                actionGroups.filter { it.isNotEmpty() }.map { actions ->
                    DropdownEntry(items = actions.map { it.toDropdownItem(selectNativeAction) })
                }
            }
            WindowCascadingListPopup(
                show = expanded,
                entries = entries,
                alignment = PopupPositionProvider.Align.End,
                onDismissRequest = ::dismiss,
                onDismissFinished = { if (!expanded) popupMounted = false },
            )
        }
    }
}

@Composable
private fun AppCompactWindowActionMenu(
    groups: List<List<AppWindowAction>>,
    modifier: Modifier,
    enabled: Boolean,
    onExpandedChange: ((Boolean) -> Unit)?,
    anchorModifier: Modifier,
    onActionSource: ((AppGlassMenuSource) -> Unit)?,
    source: AppGlassMenuSource?,
    sourceCapturedByParent: Boolean,
    content: @Composable () -> Unit,
) {
    val glassSource = source ?: rememberAppGlassMenuSource()
    val glassMenuAvailable = appGlassMenuAvailable()
    var expanded by remember { mutableStateOf(false) }
    var parentActions by remember { mutableStateOf(emptyList<AppWindowAction>()) }
    val menuScrollState = rememberScrollState()
    LaunchedEffect(parentActions) {
        if (expanded) menuScrollState.scrollTo(0)
    }
    fun dismiss() {
        if (expanded) {
            expanded = false
            parentActions = emptyList()
            onExpandedChange?.invoke(false)
        }
    }
    val menuContent: @Composable (Boolean) -> Unit = { scrollable ->
        AppCascadingActionMenuBody(
            groups = groups,
            parentActions = parentActions,
            compact = true,
            scrollable = scrollable,
            glassMenuAvailable = glassMenuAvailable,
            onPopLevel = {
                if (parentActions.isNotEmpty()) parentActions = parentActions.dropLast(1)
            },
            onPushLevel = { action ->
                if (expanded && action.enabled) parentActions = parentActions + action
            },
            onLeafAction = { action ->
                if (expanded && action.enabled) {
                    dismiss()
                    if (glassSource.isAvailable) onActionSource?.invoke(glassSource)
                    action.onClick?.invoke()
                }
            },
        )
    }
    Box(modifier = modifier) {
        AppIconButton(
            modifier = anchorModifier.appGlassMenuSource(glassSource, enabled = enabled, captureSurface = !sourceCapturedByParent, onOpen = {
                    parentActions = emptyList()
                    expanded = true
                    onExpandedChange?.invoke(true)
                }),
            enabled = enabled && groups.any { it.isNotEmpty() },
            onClick = {
                parentActions = emptyList()
                expanded = true
                onExpandedChange?.invoke(true)
            },
        ) { content() }
        if (LocalAppUiStyle.current == AppUiStyle.MIUIX &&
            LocalAppThemeConfig.current.nativeMiuixPopupsEnabled && !glassMenuAvailable
        ) {
            WindowListPopup(
                show = expanded,
                alignment = PopupPositionProvider.Align.End,
                minWidth = 120.dp,
                onDismissRequest = ::dismiss,
            ) { menuContent(true) }
        } else {
            AppDropdownMenu(
                glassSource = glassSource,
                expanded = expanded,
                scrollState = menuScrollState,
                canNavigateBack = { parentActions.isNotEmpty() },
                onNavigateBack = {
                    if (parentActions.isNotEmpty()) parentActions = parentActions.dropLast(1)
                },
                onDismissRequest = ::dismiss,
            ) { menuContent(false) }
        }
    }
}

@Composable
private fun AppCascadingActionMenuBody(
    groups: List<List<AppWindowAction>>,
    parentActions: List<AppWindowAction>,
    compact: Boolean,
    scrollable: Boolean,
    glassMenuAvailable: Boolean,
    onPopLevel: () -> Unit,
    onPushLevel: (AppWindowAction) -> Unit,
    onLeafAction: (AppWindowAction) -> Unit,
) {
    val levelContent: @Composable (List<AppWindowAction>) -> Unit = { levelStack ->
        val visibleGroups = resolveCascadingWindowActionGroups(groups, levelStack)
        if (compact) {
            AppCompactMenuColumn(scrollable = scrollable) {
                if (levelStack.isNotEmpty()) {
                    AppCompactMenuItem(
                        text = androidx.compose.ui.res.stringResource(com.android.purebilibili.designsystem.R.string.ds_action_back),
                        dismissOnClick = false,
                        onClick = onPopLevel,
                        leadingIcon = {
                            AppIcon(rememberAppBackIcon(), contentDescription = null)
                        },
                    )
                }
                visibleGroups.forEachIndexed { groupIndex, actions ->
                    if (groupIndex > 0) {
                        AppHorizontalDivider(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                    actions.forEach { action ->
                        AppCompactMenuItem(
                            text = action.label,
                            summary = action.summary,
                            selected = action.selected,
                            dismissOnClick = action.children.isEmpty() && action.waitForGlassDismissal,
                            enabled = action.enabled,
                            leadingIcon = action.iconContent?.let { content -> { content(Modifier) } } ?: action.icon?.let { icon ->
                                {
                                    if (action.iconTint == null || !action.enabled) {
                                        AppIcon(rememberPlatformIcon(icon), contentDescription = null)
                                    } else {
                                        AppIcon(
                                            rememberPlatformIcon(icon),
                                            contentDescription = null,
                                            tint = action.iconTint,
                                        )
                                    }
                                }
                            },
                            trailingIcon = if (action.children.isNotEmpty()) {
                                {
                                    AppIcon(
                                        if (currentAppSemanticIconFamily() == AppSemanticIconFamily.MIUIX) {
                                            rememberAppChevronForwardIcon()
                                        } else {
                                            Icons.AutoMirrored.Filled.ArrowForward
                                        },
                                        contentDescription = null,
                                    )
                                }
                            } else null,
                            onClick = {
                                if (action.enabled) {
                                    if (action.children.isNotEmpty()) onPushLevel(action) else onLeafAction(action)
                                }
                            },
                        )
                    }
                }
            }
        } else {
            Column {
                if (levelStack.isNotEmpty()) {
                    AppDropdownMenuItem(
                        text = { AppText(androidx.compose.ui.res.stringResource(com.android.purebilibili.designsystem.R.string.ds_action_back)) },
                        leadingIcon = {
                            AppIcon(rememberAppBackIcon(), contentDescription = null)
                        },
                        dismissOnClick = false,
                        onClick = onPopLevel,
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
                visibleGroups.forEachIndexed { groupIndex, actions ->
                    if (groupIndex > 0) {
                        AppHorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                    }
                    actions.forEach { action ->
                        AppDropdownMenuItem(
                            text = { AppText(action.label) },
                            leadingIcon = action.iconContent?.let { content -> { content(Modifier) } } ?: action.icon?.let { icon ->
                                {
                                    if (action.iconTint == null) {
                                        AppIcon(rememberPlatformIcon(icon), contentDescription = null)
                                    } else {
                                        AppIcon(
                                            rememberPlatformIcon(icon),
                                            contentDescription = null,
                                            tint = action.iconTint,
                                        )
                                    }
                                }
                            },
                            trailingIcon = when {
                                action.children.isNotEmpty() -> { { AppText("›") } }
                                action.selected -> { { AppText("✓") } }
                                else -> null
                            },
                            enabled = action.enabled,
                            selected = action.selected,
                            dismissOnClick = action.children.isEmpty() && action.waitForGlassDismissal,
                            onClick = {
                                if (action.children.isNotEmpty()) onPushLevel(action) else onLeafAction(action)
                            },
                        )
                    }
                }
            }
        }
    }
    if (glassMenuAvailable) {
        // 玻璃宿主静止时只挂载当前层级；仅在跟手右滑返回期间临时挂载父/子双层并绘制景深视差。
        CascadingMenuSwipeBackHost(
            parentActions = parentActions,
            onPopLevel = onPopLevel,
            idleContent = { stack -> key(stack) { levelContent(stack) } },
            levelContent = levelContent,
        )
        return
    }

    val reduceMotion = LocalSystemReduceMotion.current || !LocalComponentMotionEnabled.current
    val cascadingSizeSpec = AppMotionTokens.standardSpec<IntSize>()
    CascadingMenuSwipeBackHost(
        parentActions = parentActions,
        onPopLevel = onPopLevel,
        idleContent = { stack ->
            AnimatedContent(
                targetState = stack,
                transitionSpec = {
                    val sizeTransform = if (reduceMotion) {
                        SizeTransform(clip = false) { _, _ -> snap() }
                    } else {
                        SizeTransform(clip = false) { _, _ -> cascadingSizeSpec }
                    }
                    if (reduceMotion) {
                        EnterTransition.None togetherWith ExitTransition.None using sizeTransform
                    } else if (targetState.size >= initialState.size) {
                        (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it / 4 } + fadeOut()) using sizeTransform
                    } else {
                        (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { it / 4 } + fadeOut()) using sizeTransform
                    }
                },
                label = "AppWindowActionCascadingMenu",
            ) { levelStack -> levelContent(levelStack) }
        },
        levelContent = levelContent,
    )
}

private fun AppWindowAction.toDropdownItem(onSelected: (AppWindowAction) -> Unit): DropdownItem = DropdownItem(
    text = label,
    enabled = enabled,
    selected = selected,
    onClick = { onSelected(this) },
    icon = iconContent ?: icon?.let { imageVector ->
        { modifier ->
            if (iconTint == null) {
                AppIcon(
                    imageVector = imageVector,
                    contentDescription = null,
                    modifier = modifier,
                )
            } else {
                AppIcon(
                    imageVector = imageVector,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = modifier,
                )
            }
        }
    },
    summary = summary,
    children = children.takeIf { it.isNotEmpty() }?.map { it.toDropdownItem(onSelected) },
)
