package com.android.purebilibili.feature.personal

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class PersonalCardBoundsHolderTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun readsCurrentUnclippedBoundsAndDropsDetachedCoordinates() {
        val holder = PersonalCardBoundsHolder()
        val offset = mutableStateOf(0)
        val visible = mutableStateOf(true)
        rule.setContent {
            Box(Modifier.size(120.dp).clipToBounds()) {
                if (visible.value) {
                    Box(Modifier.offset { IntOffset(0, offset.value) }.then(holder.cardModifier).size(100.dp)) {
                        Box(holder.coverModifier.size(60.dp))
                    }
                }
            }
        }
        val card = rule.runOnIdle { requireNotNull(holder.cardBounds) }
        val cover = rule.runOnIdle { requireNotNull(holder.coverBounds) }
        rule.runOnIdle { offset.value = -24 }
        rule.runOnIdle {
            assertEquals(card.translate(Offset(0f, -24f)), holder.cardBounds)
            assertEquals(cover.translate(Offset(0f, -24f)), holder.coverBounds)
            visible.value = false
        }
        rule.runOnIdle {
            assertNull(holder.cardBounds)
            assertNull(holder.coverBounds)
        }
    }
}
