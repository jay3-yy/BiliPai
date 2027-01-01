package com.android.purebilibili.core.ui.adaptive

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput

/**
 * 触控笔侧键判定：在 Android Compose 中，单侧键触控笔上报的 `BUTTON_STYLUS_PRIMARY`
 * 映射到 `isPrimaryPressed`，而普通笔尖落笔不会置位任何按钮；双侧键上报的
 * `BUTTON_STYLUS_SECONDARY` 映射到 `isSecondaryPressed`。
 */
internal fun isStylusSideButtonPressed(
    pointerType: PointerType?,
    buttons: PointerButtons,
): Boolean = pointerType == PointerType.Stylus &&
    (buttons.isPrimaryPressed || buttons.isSecondaryPressed)

/**
 * 鼠标次键（右键）或触控笔侧键判定，统一用于快捷菜单触发。
 */
internal fun isSecondaryOrStylusActionPressed(
    buttons: PointerButtons,
    pointerType: PointerType?,
): Boolean = buttons.isSecondaryPressed || isStylusSideButtonPressed(pointerType = pointerType, buttons = buttons)

/**
 * 鼠标次键（右键）或触控笔侧键在未拖移超出 touchSlop 并松开时触发 [onClick]，携带局部坐标位置。
 * 触屏不会产生次键按下，因此无需输入设备门控；在 Press 与 Release 阶段消费事件，
 * 避免后续 detectTapGestures 把右键或侧键当成普通点击，也避免 Press 即弹窗导致松手误点菜单项。
 */
fun Modifier.onSecondaryClick(onClick: ((Offset) -> Unit)?): Modifier =
    if (onClick == null) this else pointerInput(onClick) {
        val touchSlop = viewConfiguration.touchSlop
        var secondaryDownPos: Offset? = null
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                val primaryChange = event.changes.firstOrNull()
                val secondaryActive = isSecondaryOrStylusActionPressed(
                    buttons = event.buttons,
                    pointerType = primaryChange?.type,
                )
                when (event.type) {
                    PointerEventType.Press -> {
                        if (secondaryActive) {
                            secondaryDownPos = primaryChange?.position
                            event.changes.forEach { it.consume() }
                        } else {
                            secondaryDownPos = null
                        }
                    }
                    PointerEventType.Move -> {
                        val downPos = secondaryDownPos ?: continue
                        val currentPos = primaryChange?.position ?: continue
                        if ((currentPos - downPos).getDistance() > touchSlop) {
                            secondaryDownPos = null
                        }
                    }
                    PointerEventType.Release -> {
                        val downPos = secondaryDownPos ?: continue
                        val pointerReleased = !secondaryActive || event.changes.none { it.pressed }
                        if (pointerReleased) {
                            secondaryDownPos = null
                            val releasePos = primaryChange?.position ?: downPos
                            event.changes.forEach { it.consume() }
                            if ((releasePos - downPos).getDistance() <= touchSlop) {
                                onClick(releasePos)
                            }
                        }
                    }
                    PointerEventType.Exit -> {
                        secondaryDownPos = null
                    }
                }
            }
        }
    }
