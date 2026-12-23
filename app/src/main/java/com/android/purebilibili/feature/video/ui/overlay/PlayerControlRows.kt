package com.android.purebilibili.feature.video.ui.overlay

import com.android.purebilibili.core.ui.components.appCombinedClickable
import com.android.purebilibili.core.ui.components.appActionWithFeedback
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.UiComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.ui.components.AppExactTouchTargets
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import kotlin.math.roundToInt

enum class PlayerControlAnchor { QUALITY, SPEED, EPISODES, RATIO, TRANSLATION, SUBTITLE, ENHANCEMENT, CHAPTERS }

internal const val PILI_PLAYER_BOTTOM_ROW_HEIGHT_DP = 34
internal const val PILI_PLAYER_BOTTOM_VERTICAL_PADDING_DP = 12
internal const val PILI_PLAYER_PROGRESS_GAP_DP = 7
internal const val PILI_PLAYER_PROGRESS_HEIGHT_DP = 14
internal const val PILI_PLAYER_PROGRESS_TOUCH_HEIGHT_DP = 32
internal const val PILI_PLAYER_CHAPTER_BAR_HEIGHT_DP = 22
internal const val PILI_PLAYER_CHAPTER_PROGRESS_HEIGHT_DP = 42

internal fun piliPlayerBottomControlsHeightDp(
    hasChapters: Boolean,
    compactInline: Boolean = false,
): Int =
    PILI_PLAYER_BOTTOM_VERTICAL_PADDING_DP * 2 + PILI_PLAYER_BOTTOM_ROW_HEIGHT_DP +
        (if (compactInline) 2 else PILI_PLAYER_PROGRESS_GAP_DP) + if (hasChapters) PILI_PLAYER_CHAPTER_PROGRESS_HEIGHT_DP
        else PILI_PLAYER_PROGRESS_HEIGHT_DP

internal fun Modifier.playerActionBounds(onBounds: (IntRect) -> Unit): Modifier =
    onGloballyPositioned { coordinates ->
        val bounds = coordinates.boundsInWindow()
        if (bounds.width > 0f && bounds.height > 0f) {
            onBounds(IntRect(
                bounds.left.roundToInt(), bounds.top.roundToInt(),
                bounds.right.roundToInt(), bounds.bottom.roundToInt(),
            ))
        }
    }

internal fun resolveBottomActionOverflow(
    availableWidth: Int,
    requiredWidth: Int,
    qualityWidth: Int?,
    speedWidth: Int?,
): Set<PlayerControlAnchor> {
    if (requiredWidth <= availableWidth) return emptySet()
    var remaining = requiredWidth
    return buildSet {
        if (qualityWidth != null) {
            add(PlayerControlAnchor.QUALITY)
            remaining -= qualityWidth
        }
        if (remaining > availableWidth && speedWidth != null) add(PlayerControlAnchor.SPEED)
    }
}

/**
 * PiliPlus PlayerBar: content-width groups at opposite edges; crowded groups scale together,
 * including their hit transforms. The landscape editor can move its optional actions to More
 * before scaling the remaining controls.
 */
@Composable
internal fun PiliPlayerBar(
    modifier: Modifier = Modifier,
    groupGlassControls: Boolean = false,
    distributeActions: Boolean = false,
    onBottomActionOverflow: ((Set<PlayerControlAnchor>) -> Unit)? = null,
    left: @Composable @UiComposable () -> Unit,
    right: @Composable @UiComposable () -> Unit,
) {
    val glass = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
    val spacing = if (glass) 4.dp else 0.dp
    if (onBottomActionOverflow != null) {
        Layout(contents = listOf(left, right), modifier = modifier) { groups, constraints ->
            val loose = constraints.copy(minWidth = 0, minHeight = 0, maxWidth = Constraints.Infinity)
            val leftActions = groups[0].map { it.measure(loose) }
            val rightActions = groups[1].map { it.layoutId to it.measure(loose) }
            val gap = spacing.roundToPx()
            val leftWidth = leftActions.sumOf { it.width } + (leftActions.size - 1).coerceAtLeast(0) * gap
            val rightWidth = rightActions.sumOf { it.second.width } + (rightActions.size - 1).coerceAtLeast(0) * gap
            val width = constraints.maxWidth
            val overflow = resolveBottomActionOverflow(
                availableWidth = width,
                requiredWidth = leftWidth + rightWidth,
                qualityWidth = rightActions.firstOrNull { it.first == PlayerControlAnchor.QUALITY }?.second?.width?.plus(gap),
                speedWidth = rightActions.firstOrNull { it.first == PlayerControlAnchor.SPEED }?.second?.width?.plus(gap),
            )
            onBottomActionOverflow(overflow)
            val visibleRight = rightActions
                .filterNot { (id, _) -> id is PlayerControlAnchor && id in overflow }
                .map { it.second }
            val visibleRightWidth = visibleRight.sumOf { it.width } + (visibleRight.size - 1).coerceAtLeast(0) * gap
            val visibleWidth = leftWidth + visibleRightWidth
            val scale = if (visibleWidth > width) width.toFloat() / visibleWidth else 1f
            val height = constraints.constrainHeight(
                maxOf(leftActions.maxOfOrNull { it.height } ?: 0, visibleRight.maxOfOrNull { it.height } ?: 0),
            )
            val rtl = layoutDirection == LayoutDirection.Rtl
            layout(width, height) {
                fun placeActions(actions: List<Placeable>, start: Float) {
                    var x = start
                    for (action in if (rtl) actions.asReversed() else actions) {
                        val y = ((height - action.height * scale) / 2f).roundToInt()
                        action.placeWithLayer(x.roundToInt(), y) {
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0f, 0f)
                        }
                        x += (action.width + gap) * scale
                    }
                }
                placeActions(leftActions, 0f)
                placeActions(visibleRight, width - visibleRightWidth * scale)
            }
        }
        return
    }
    Layout(content = {
        if (distributeActions) {
            left()
            right()
        } else {
            PlayerControlGlassGroup(enabled = groupGlassControls) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing)) { left() }
            }
            PlayerControlGlassGroup(enabled = groupGlassControls) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing)) { right() }
            }
        }
    }, modifier = modifier) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0, maxWidth = Constraints.Infinity)
        if (distributeActions) {
            // 内嵌底栏按每个实际按钮分配空隙；玻璃与原生保持相同的排列规则。
            // 拥挤时延续整体缩放，避免按钮重叠或移出视口。
            val actions = measurables.map { it.measure(loose) }
            val totalWidth = actions.sumOf { it.width }
            val width = constraints.maxWidth
            val scale = if (totalWidth > width) width.toFloat() / totalWidth else 1f
            val height = constraints.constrainHeight(actions.maxOf { it.height })
            val gap = if (actions.size > 1) (width - totalWidth * scale) / (actions.size - 1) else 0f
            return@Layout layout(width, height) {
                var x = 0f
                actions.forEach { action ->
                    val y = ((height - action.height * scale) / 2f).roundToInt()
                    action.placeWithLayer(x.roundToInt(), y) {
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0f, 0f)
                    }
                    x += action.width * scale + gap
                }
            }
        }
        val leftGroup = measurables[0].measure(loose)
        val rightGroup = measurables[1].measure(loose)
        val totalWidth = leftGroup.width + rightGroup.width
        val width = constraints.maxWidth
        val height = constraints.constrainHeight(maxOf(leftGroup.height, rightGroup.height))
        val scale = if (totalWidth > width) width.toFloat() / totalWidth else 1f
        val y = ((height - maxOf(leftGroup.height, rightGroup.height) * scale) / 2f).roundToInt()
        val rightX = if (scale < 1f) (leftGroup.width * scale).roundToInt() else width - rightGroup.width
        layout(width, height) {
            leftGroup.placeWithLayer(0, y) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0f)
            }
            rightGroup.placeWithLayer(rightX, y) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }
}


@Composable
internal fun PlayerControlIconAction(
    icon: ImageVector,
    description: String,
    width: Dp,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    dimmed: Boolean = false,
    iconSize: Dp = 22.dp,
    onLongClick: (() -> Unit)? = null,
    selectedTint: Color = Color.White,
) {
    val glass = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
    // 玻璃单图标使用正圆；关闭玻璃时保留调用方原生槽位。
    PlayerControlGlassDock(
        enabled = true,
        modifier = modifier.then(if (glass) Modifier.size(PlayerGlassIconButtonSize) else Modifier.width(width).height(height)),
        shape = if (glass) androidx.compose.foundation.shape.CircleShape else RoundedCornerShape(8.dp),
    ) {
        AppExactTouchTargets {
            Box(
                modifier = Modifier.fillMaxSize().semantics {
                    contentDescription = description
                    this.selected = selected
                }.appCombinedClickable(role = Role.Button, onClick = appActionWithFeedback(onClick), onLongClick = onLongClick),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = (if (selected) selectedTint else Color.White)
                        .copy(alpha = if (dimmed) 0.5f else 1f),
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}

@Composable
internal fun PlayerControlPlayPauseAction(
    isPlaying: Boolean,
    description: String,
    width: Dp,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 22.dp,
) {
    val glass = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
    PlayerControlGlassDock(
        enabled = true,
        modifier = modifier.then(if (glass) Modifier.size(PlayerGlassIconButtonSize) else Modifier.width(width).height(height)),
        shape = if (glass) androidx.compose.foundation.shape.CircleShape else RoundedCornerShape(8.dp),
    ) {
        AppExactTouchTargets {
            Box(
                modifier = Modifier.fillMaxSize().semantics {
                    contentDescription = description
                }.appCombinedClickable(role = Role.Button, onClick = appActionWithFeedback(onClick)),
                contentAlignment = Alignment.Center,
            ) {
                com.android.purebilibili.core.ui.components.AppMorphingPlayPauseIcon(
                    isPlaying = isPlaying,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}

@Composable
internal fun PlayerControlMuteAction(
    isMuted: Boolean,
    description: String,
    stateText: String,
    width: Dp,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 20.dp,
) {
    val glass = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
    PlayerControlGlassDock(
        enabled = true,
        modifier = modifier.then(if (glass) Modifier.size(PlayerGlassIconButtonSize) else Modifier.width(width).height(height)),
        shape = if (glass) androidx.compose.foundation.shape.CircleShape else RoundedCornerShape(8.dp),
    ) {
        AppExactTouchTargets {
            Box(
                modifier = Modifier.fillMaxSize().semantics {
                    contentDescription = description
                    stateDescription = stateText
                    selected = isMuted
                }.appCombinedClickable(role = Role.Button, onClick = appActionWithFeedback(onClick)),
                contentAlignment = Alignment.Center,
            ) {
                com.android.purebilibili.core.ui.components.AppMorphingMuteIcon(
                    isMuted = isMuted,
                    contentDescription = null,
                    tint = if (isMuted) com.android.purebilibili.core.ui.AppContentColors.accent() else Color.White,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}

@Composable
internal fun PlayerControlTextAction(
    text: String,
    onClick: () -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    fontSp: Int = 13,
    height: Dp = 30.dp,
) {
    PlayerControlGlassDock(enabled = true, modifier = modifier, shape = if (com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled) RoundedCornerShape(50) else RoundedCornerShape(8.dp)) {
        AppExactTouchTargets {
            Box(
                modifier = Modifier.height(height).semantics {
                    contentDescription = description
                    this.selected = selected
                }.appCombinedClickable(role = Role.Button, onClick = appActionWithFeedback(onClick))
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                AppText(
                    text = text,
                    color = Color.White,
                    fontSize = fontSp.sp,
                    maxLines = 1,
                    softWrap = false,
                    tapToCopyEnabled = false,
                )
            }
        }
    }
}
