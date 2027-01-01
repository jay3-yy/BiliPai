package com.android.purebilibili.core.ui.adaptive

import android.view.MotionEvent
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecondaryClickPolicyTest {

    @Test
    fun mouseRightClickTriggersSecondaryAction() {
        val rightButton = PointerButtons(MotionEvent.BUTTON_SECONDARY)
        assertTrue(isSecondaryOrStylusActionPressed(rightButton, PointerType.Mouse))
        assertFalse(isStylusSideButtonPressed(PointerType.Mouse, rightButton))
    }

    @Test
    fun mouseLeftClickDoesNotTriggerSecondaryAction() {
        val leftButton = PointerButtons(MotionEvent.BUTTON_PRIMARY)
        assertFalse(isSecondaryOrStylusActionPressed(leftButton, PointerType.Mouse))
        assertFalse(isStylusSideButtonPressed(PointerType.Mouse, leftButton))
    }

    @Test
    fun bareStylusContactDoesNotTriggerSecondaryAction() {
        val noButton = PointerButtons(0)
        assertFalse(isSecondaryOrStylusActionPressed(noButton, PointerType.Stylus))
        assertFalse(isStylusSideButtonPressed(PointerType.Stylus, noButton))
    }

    @Test
    fun stylusPrimaryAndSecondaryBarrelButtonsTriggerAction() {
        val primaryBarrel = PointerButtons(MotionEvent.BUTTON_STYLUS_PRIMARY)
        val secondaryBarrel = PointerButtons(MotionEvent.BUTTON_STYLUS_SECONDARY)

        assertTrue(isStylusSideButtonPressed(PointerType.Stylus, primaryBarrel))
        assertTrue(isSecondaryOrStylusActionPressed(primaryBarrel, PointerType.Stylus))

        assertTrue(isStylusSideButtonPressed(PointerType.Stylus, secondaryBarrel))
        assertTrue(isSecondaryOrStylusActionPressed(secondaryBarrel, PointerType.Stylus))
    }

    @Test
    fun touchEventsNeverTriggerStylusSideButton() {
        val noButton = PointerButtons(0)
        assertFalse(isSecondaryOrStylusActionPressed(noButton, PointerType.Touch))
        assertFalse(isStylusSideButtonPressed(PointerType.Touch, noButton))
    }
}
