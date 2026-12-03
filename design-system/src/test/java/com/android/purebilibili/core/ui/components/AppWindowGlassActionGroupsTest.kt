package com.android.purebilibili.core.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class AppWindowGlassActionGroupsTest {
    @Test
    fun cascadingMenuReturnsRootGroupsWhenStackEmptyAndSubmenuWhenEntered() {
        val select: () -> Unit = {}
        val option = AppWindowAction("最新发布", selected = true, onClick = select)
        val sortAction = AppWindowAction("排序", children = listOf(option))
        val groups = listOf(listOf(AppWindowAction("布局", onClick = {}), sortAction), emptyList())

        val root = resolveCascadingWindowActionGroups(groups, emptyList())
        assertEquals(1, root.size)
        assertEquals(listOf("布局", "排序"), root.single().map { it.label })

        val submenu = resolveCascadingWindowActionGroups(groups, listOf(sortAction)).single()
        assertEquals(listOf("最新发布"), submenu.map { it.label })
        assertTrue(submenu.single().selected)
        assertSame(select, submenu.single().onClick)
    }

    @Test
    fun disabledParentPropagatesDisabledStateToCascadingChildren() {
        val disabledParent = AppWindowAction(
            label = "画质",
            enabled = false,
            children = listOf(AppWindowAction("高清", enabled = true)),
        )
        val result = resolveCascadingWindowActionGroups(
            groups = listOf(listOf(disabledParent)),
            parentActions = listOf(disabledParent),
        ).single()
        assertFalse(result.single().enabled)
    }
}
