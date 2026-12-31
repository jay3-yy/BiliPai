package com.android.purebilibili.feature.space

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidatePlacement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset

/**
 * 挂在 `item(key = "space_tabs")` 根节点上的同帧同步修饰符：
 * LazyVerticalStaggeredGrid 滚动时只重新 place item 根节点，不会重新 place 嵌套在其内部的 Spacer，
 * 因此必须由 item 根节点在 onPlaced / onDetach 时同步触发同级玻璃主栏重放，消除 1 帧滞后晃动。
 */
internal val LocalSpaceMainTabsItemSyncModifier = staticCompositionLocalOf<Modifier> { Modifier }

private class SpaceMainTabsSyncAnchor {
    var measuredHeightPx by mutableIntStateOf(0)
    var railNode: SpaceMainTabsRailPlacementNode? = null

    fun notifySlotChanged() {
        railNode?.invalidateRailPlacement()
    }
}

private class SpaceMainTabsItemSyncNode(
    var anchor: SpaceMainTabsSyncAnchor,
) : Modifier.Node(), LayoutAwareModifierNode {
    override fun onPlaced(coordinates: LayoutCoordinates) {
        anchor.notifySlotChanged()
    }

    override fun onDetach() {
        anchor.notifySlotChanged()
    }
}

private data class SpaceMainTabsItemSyncElement(
    val anchor: SpaceMainTabsSyncAnchor,
) : ModifierNodeElement<SpaceMainTabsItemSyncNode>() {
    override fun create(): SpaceMainTabsItemSyncNode = SpaceMainTabsItemSyncNode(anchor)

    override fun update(node: SpaceMainTabsItemSyncNode) {
        node.anchor = anchor
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "spaceMainTabsItemSync"
    }
}

private class SpaceMainTabsSlotNode(
    var anchor: SpaceMainTabsSyncAnchor,
) : Modifier.Node(), LayoutModifierNode, LayoutAwareModifierNode {
    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val height = anchor.measuredHeightPx.coerceIn(constraints.minHeight, constraints.maxHeight)
        val child = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
        return layout(child.width, child.height) {
            child.placeRelative(0, 0)
        }
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        anchor.notifySlotChanged()
    }

    override fun onDetach() {
        anchor.notifySlotChanged()
    }
}

private data class SpaceMainTabsSlotElement(
    val anchor: SpaceMainTabsSyncAnchor,
) : ModifierNodeElement<SpaceMainTabsSlotNode>() {
    override fun create(): SpaceMainTabsSlotNode = SpaceMainTabsSlotNode(anchor)

    override fun update(node: SpaceMainTabsSlotNode) {
        node.anchor = anchor
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "spaceMainTabsSlot"
    }
}

private class SpaceMainTabsRailPlacementNode(
    var anchor: SpaceMainTabsSyncAnchor,
    var position: () -> IntOffset?,
) : Modifier.Node(), LayoutModifierNode {
    override fun onAttach() {
        anchor.railNode = this
    }

    override fun onDetach() {
        if (anchor.railNode === this) {
            anchor.railNode = null
        }
    }

    fun invalidateRailPlacement() {
        if (isAttached) {
            invalidatePlacement()
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val placeable = measurable.measure(constraints.copy(minHeight = 0))
        anchor.measuredHeightPx = placeable.height
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else placeable.width
        val height = if (constraints.hasBoundedHeight) constraints.maxHeight else placeable.height
        return layout(width, height) {
            // 位置只在放置阶段读取；滚动不重建主栏，离开视口时不放置也不接受触摸。
            position()?.let { offset ->
                placeable.placeRelative(offset.x, offset.y)
            }
        }
    }
}

private data class SpaceMainTabsRailPlacementElement(
    val anchor: SpaceMainTabsSyncAnchor,
    val position: () -> IntOffset?,
) : ModifierNodeElement<SpaceMainTabsRailPlacementNode>() {
    override fun create(): SpaceMainTabsRailPlacementNode =
        SpaceMainTabsRailPlacementNode(anchor = anchor, position = position)

    override fun update(node: SpaceMainTabsRailPlacementNode) {
        if (node.anchor !== anchor) {
            if (node.anchor.railNode === node) {
                node.anchor.railNode = null
            }
            node.anchor = anchor
            if (node.isAttached) {
                anchor.railNode = node
            }
        }
        val positionChanged = node.position !== position
        node.position = position
        if (positionChanged && node.isAttached) {
            node.invalidateRailPlacement()
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "spaceMainTabsRailPlacement"
    }
}

/** 玻璃主栏只有一个指针与动画所有者；分页、吸顶副本仅保留等高占位。 */
@Composable
internal fun SpaceMainTabsHost(
    sharedGlassTabs: Boolean,
    position: () -> IntOffset?,
    modifier: Modifier = Modifier,
    tabs: @Composable () -> Unit,
    content: @Composable (mainTabsSlot: (@Composable () -> Unit)?) -> Unit,
) {
    if (!sharedGlassTabs) {
        Box(modifier) { content(null) }
        return
    }
    val anchor = remember { SpaceMainTabsSyncAnchor() }
    val itemSyncModifier = remember(anchor) { SpaceMainTabsItemSyncElement(anchor) }
    Layout(
        modifier = modifier.clipToBounds(),
        content = {
            CompositionLocalProvider(
                LocalSpaceMainTabsItemSyncModifier provides itemSyncModifier,
            ) {
                Box(Modifier.fillMaxSize()) {
                    content {
                        Spacer(
                            Modifier
                                .fillMaxWidth()
                                .then(SpaceMainTabsSlotElement(anchor)),
                        )
                    }
                }
            }
            Box(Modifier.then(SpaceMainTabsRailPlacementElement(anchor, position))) {
                tabs()
            }
        },
    ) { measurables, constraints ->
        val rail = measurables[1].measure(constraints)
        val pages = measurables[0].measure(constraints)
        layout(pages.width, pages.height) {
            pages.placeRelative(0, 0)
            rail.placeRelative(0, 0)
        }
    }
}
