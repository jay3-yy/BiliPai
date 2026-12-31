package com.android.purebilibili.feature.profile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidatePlacement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

private class ProfileTabsAnchor {
    // 标签先测量，分页后测量：占位在同一轮测量中直接使用标签的实际高度。
    var heightPx by mutableIntStateOf(0)
    var rootTopPx: Float = 0f
    val pageTopPx = mutableMapOf<Int, Float>()
    var railNode: ProfileTabsRailPlacementNode? = null

    fun notifyLayoutChanged() {
        railNode?.invalidateRailPlacement()
    }
}

private class ProfileTabsSlotNode(
    var anchor: ProfileTabsAnchor,
    var page: Int,
) : Modifier.Node(), LayoutModifierNode, LayoutAwareModifierNode {
    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val height = anchor.heightPx.coerceIn(constraints.minHeight, constraints.maxHeight)
        val child = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
        return layout(child.width, child.height) {
            child.placeRelative(0, 0)
        }
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        val newTop = coordinates.positionInRoot().y
        if (anchor.pageTopPx[page] != newTop) {
            anchor.pageTopPx[page] = newTop
            anchor.notifyLayoutChanged()
        }
    }

    override fun onDetach() {
        if (anchor.pageTopPx.remove(page) != null) {
            anchor.notifyLayoutChanged()
        }
    }
}

private data class ProfileTabsSlotElement(
    val anchor: ProfileTabsAnchor,
    val page: Int,
) : ModifierNodeElement<ProfileTabsSlotNode>() {
    override fun create(): ProfileTabsSlotNode = ProfileTabsSlotNode(anchor = anchor, page = page)

    override fun update(node: ProfileTabsSlotNode) {
        if (node.page != page) {
            node.anchor.pageTopPx.remove(node.page)
        }
        node.anchor = anchor
        node.page = page
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "profileTabsSlot"
        properties["page"] = page
    }
}

private class ProfileTabsRailPlacementNode(
    var anchor: ProfileTabsAnchor,
    var currentPage: () -> Int,
    var tabsVisible: () -> Boolean,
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
        anchor.heightPx = placeable.height
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else placeable.width
        val height = if (constraints.hasBoundedHeight) constraints.maxHeight else placeable.height
        return layout(width, height) {
            val top = anchor.pageTopPx[currentPage()]
            val y = if (top != null && tabsVisible()) {
                (top - anchor.rootTopPx).roundToInt()
            } else {
                -placeable.height * 2
            }
            // 横向坐标始终属于宿主；不采纳分页补偿位移后的 x 坐标。
            placeable.placeRelative(0, y)
        }
    }
}

private data class ProfileTabsRailPlacementElement(
    val anchor: ProfileTabsAnchor,
    val currentPage: () -> Int,
    val tabsVisible: () -> Boolean,
) : ModifierNodeElement<ProfileTabsRailPlacementNode>() {
    override fun create(): ProfileTabsRailPlacementNode = ProfileTabsRailPlacementNode(
        anchor = anchor,
        currentPage = currentPage,
        tabsVisible = tabsVisible,
    )

    override fun update(node: ProfileTabsRailPlacementNode) {
        if (node.anchor !== anchor) {
            if (node.anchor.railNode === node) {
                node.anchor.railNode = null
            }
            node.anchor = anchor
            if (node.isAttached) {
                anchor.railNode = node
            }
        }
        val changed = node.currentPage !== currentPage || node.tabsVisible !== tabsVisible
        node.currentPage = currentPage
        node.tabsVisible = tabsVisible
        if (changed && node.isAttached) {
            node.invalidateRailPlacement()
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "profileTabsRailPlacement"
    }
}

/** 玻璃栏固定挂载在分页外，只从各页占位读取纵向位置；原生栏仍由各页持有。 */
@Composable
internal fun ProfileSpaceTabsHost(
    sharedGlassTabs: Boolean,
    currentPage: () -> Int,
    tabsVisible: () -> Boolean,
    tabs: @Composable (Modifier) -> Unit,
    nativeTabs: @Composable (Int, Modifier) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (@Composable (Int, Modifier) -> Unit) -> Unit,
) {
    if (!sharedGlassTabs) {
        Box(modifier) { content(nativeTabs) }
        return
    }
    val anchor = remember { ProfileTabsAnchor() }
    Layout(
        modifier = modifier
            .clipToBounds()
            .onPlaced {
                val newRootTop = it.positionInRoot().y
                if (anchor.rootTopPx != newRootTop) {
                    anchor.rootTopPx = newRootTop
                    anchor.notifyLayoutChanged()
                }
            },
        content = {
            Box(Modifier.fillMaxSize()) {
                content { page, slotModifier ->
                    Spacer(
                        slotModifier
                            .fillMaxWidth()
                            .then(ProfileTabsSlotElement(anchor, page)),
                    )
                }
            }
            // 该实例不属于任何 page key，切页不会替换其拖动、吸附和按压状态。
            Box(Modifier.then(ProfileTabsRailPlacementElement(anchor, currentPage, tabsVisible))) {
                tabs(Modifier)
            }
        },
    ) { measurables, constraints ->
        val tabBar = measurables[1].measure(constraints)
        val pager = measurables[0].measure(constraints)
        layout(pager.width, pager.height) {
            pager.placeRelative(0, 0)
            tabBar.placeRelative(0, 0)
        }
    }
}
