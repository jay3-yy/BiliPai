package com.android.purebilibili.feature.home.components.miuix

import kotlin.test.Test
import kotlin.test.assertEquals

class InteractiveHighlightMotionSpecTest {
    @Test
    fun miuixHighlight_usesCriticalDampingForPressAndElasticSpringForPosition() {
        val press = interactiveHighlightPressSpec()
        val position = interactiveHighlightPositionSpec()

        // 透明度衰减采用临界阻尼，避免松手褪出过冲反弹造成二次微闪；位置回弹保留弹性。
        assertEquals(1f, press.dampingRatio)
        assertEquals(300f, press.stiffness)
        assertEquals(0.5f, position.dampingRatio)
        assertEquals(300f, position.stiffness)
    }
}
