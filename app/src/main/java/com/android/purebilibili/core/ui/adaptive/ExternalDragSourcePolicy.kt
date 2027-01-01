package com.android.purebilibili.core.ui.adaptive

import android.content.ClipData
import android.content.ClipDescription
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Point
import android.graphics.RectF
import android.net.Uri
import android.view.View
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import com.android.purebilibili.core.util.AppWindowAdaptiveInfo
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import kotlin.math.abs

private const val DRAG_SHARE_TITLE_MAX_LENGTH = 48
internal val INTERNAL_EXTERNAL_DRAG_LOCAL_STATE = Any()
internal val LocalExternalDragShareEnabled = staticCompositionLocalOf { true }

internal sealed interface ExternalDragPayload {
    val label: String
    val previewTitle: String

    data class PlainText(
        override val label: String,
        val text: String,
        override val previewTitle: String = label,
    ) : ExternalDragPayload

    data class ContentUri(
        override val label: String,
        val uri: Uri,
        val mimeType: String,
        override val previewTitle: String = label,
    ) : ExternalDragPayload
}

internal fun buildUrlDragShareText(
    url: String,
    title: String = "",
): String? {
    val cleanUrl = url.trim()
    if (cleanUrl.isEmpty()) return null
    val cleanTitle = title.trim().replace(Regex("\\s+"), " ").take(DRAG_SHARE_TITLE_MAX_LENGTH)
    return if (cleanTitle.isEmpty()) cleanUrl else "$cleanTitle $cleanUrl"
}

internal fun buildVideoDragShareText(
    bvid: String,
    title: String = "",
): String? {
    val cleanBvid = bvid.trim()
    if (cleanBvid.isEmpty()) return null
    return buildUrlDragShareText(
        url = "https://www.bilibili.com/video/$cleanBvid",
        title = title,
    )
}

internal fun buildDynamicDragShareText(
    dynamicId: String,
    summary: String = "",
): String? {
    val cleanId = dynamicId.trim()
    if (cleanId.isEmpty()) return null
    return buildUrlDragShareText(
        url = "https://t.bilibili.com/$cleanId",
        title = summary,
    )
}

internal fun buildLiveDragShareText(
    roomId: Long,
    title: String = "",
): String? {
    if (roomId <= 0L) return null
    return buildUrlDragShareText(
        url = "https://live.bilibili.com/$roomId",
        title = title,
    )
}

internal fun resolveExternalDragFlags(hasContentUri: Boolean): Int =
    if (hasContentUri) View.DRAG_FLAG_GLOBAL or View.DRAG_FLAG_GLOBAL_URI_READ else View.DRAG_FLAG_GLOBAL

internal fun resolveExternalDragMimeTypes(mimeType: String?): Array<String> {
    val clean = mimeType?.trim()?.takeIf { it.isNotEmpty() }
    return arrayOf(clean ?: ClipDescription.MIMETYPE_TEXT_PLAIN)
}

internal fun buildExternalDragFlags(payload: ExternalDragPayload): Int =
    resolveExternalDragFlags(hasContentUri = payload is ExternalDragPayload.ContentUri)

internal fun buildExternalDragMimeTypes(payload: ExternalDragPayload): Array<String> = when (payload) {
    is ExternalDragPayload.PlainText -> resolveExternalDragMimeTypes(null)
    is ExternalDragPayload.ContentUri -> resolveExternalDragMimeTypes(payload.mimeType.ifBlank { "*/*" })
}

internal fun shouldEnableExternalDragSource(
    adaptiveInfo: AppWindowAdaptiveInfo,
): Boolean = adaptiveInfo.precisePointerConnected

/**
 * 仅在水平位移明显占主导且超过 1.5 倍 touchSlop 时发起跨应用拖出，
 * 避免鼠标左键上下拖拽滚动列表时误触发系统拖拽。
 */
internal fun shouldStartExternalDrag(
    dx: Float,
    dy: Float,
    touchSlop: Float,
): Boolean {
    val absDx = abs(dx)
    val absDy = abs(dy)
    return absDx >= touchSlop * 1.5f && absDx > absDy * 1.25f
}

private fun startExternalDrag(
    view: View,
    payload: ExternalDragPayload?,
): Boolean {
    if (payload == null) return false
    val clipData = when (payload) {
        is ExternalDragPayload.PlainText -> {
            val normalizedText = payload.text.trim().takeIf { it.isNotEmpty() } ?: return false
            ClipData.newPlainText(payload.label, normalizedText)
        }
        is ExternalDragPayload.ContentUri -> {
            ClipData(
                ClipDescription(payload.label, buildExternalDragMimeTypes(payload)),
                ClipData.Item(payload.uri),
            )
        }
    }
    val fallbackPreview = when (payload) {
        is ExternalDragPayload.PlainText -> payload.text
        is ExternalDragPayload.ContentUri -> payload.label
    }
    val shadow = PillDragShadowBuilder(
        density = view.resources.displayMetrics.density,
        text = payload.previewTitle.ifBlank { fallbackPreview },
    )
    return view.startDragAndDrop(
        clipData,
        shadow,
        INTERNAL_EXTERNAL_DRAG_LOCAL_STATE,
        buildExternalDragFlags(payload),
    )
}

/**
 * 鼠标或手写笔主键水平拖动超过 touchSlop 时发起系统级跨应用拖拽（支持文本与 ContentUri）。
 */
@Composable
internal fun Modifier.adaptiveExternalDragSource(
    payloadProvider: () -> ExternalDragPayload?,
    enabled: Boolean = shouldEnableExternalDragSource(LocalAppWindowAdaptiveInfo.current),
): Modifier {
    if (!enabled || !LocalExternalDragShareEnabled.current) return this
    val view = LocalView.current
    val currentPayloadProvider by rememberUpdatedState(payloadProvider)
    return pointerInput(view) {
        val touchSlop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (down.type != PointerType.Mouse && down.type != PointerType.Stylus) return@awaitEachGesture
            if (isStylusSideButtonPressed(down.type, currentEvent.buttons)) return@awaitEachGesture
            val downPosition = down.position
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                if (down.type == PointerType.Mouse && !event.buttons.isPrimaryPressed) break
                if (isStylusSideButtonPressed(down.type, event.buttons)) break
                val dx = change.position.x - downPosition.x
                val dy = change.position.y - downPosition.y
                if (shouldStartExternalDrag(dx = dx, dy = dy, touchSlop = touchSlop)) {
                    val payload = currentPayloadProvider() ?: break
                    change.consume()
                    startExternalDrag(view = view, payload = payload)
                    break
                }
            }
        }
    }
}

@Composable
internal fun rememberImageDragShareUri(
    bitmap: Bitmap?,
    writeShareUri: suspend (Bitmap) -> Uri?,
): Uri? {
    if (bitmap == null || !LocalExternalDragShareEnabled.current) return null
    var uri by remember(bitmap) { mutableStateOf<Uri?>(null) }
    val currentWriter by rememberUpdatedState(writeShareUri)
    LaunchedEffect(bitmap) {
        // 预览和编码共享同一张位图，编码完成前保留引用。
        uri = currentWriter(bitmap)
    }
    return uri
}

@Composable
internal fun Modifier.externalImageDragSource(
    uri: Uri?,
    label: String,
    previewTitle: String = label,
    mimeType: String = "image/png",
    enabled: Boolean = true,
): Modifier {
    val payload = remember(uri, label, previewTitle, mimeType) {
        uri?.let {
            ExternalDragPayload.ContentUri(
                label = label,
                uri = it,
                mimeType = mimeType,
                previewTitle = previewTitle,
            )
        }
    }
    return this
        .touchLongPressExternalDragSource(
            enabled = enabled && payload != null,
            payloadProvider = { payload },
        )
        .adaptiveExternalDragSource(
            payloadProvider = { if (enabled) payload else null },
        )
}

@Composable
internal fun Modifier.touchLongPressExternalDragSource(
    payloadProvider: () -> ExternalDragPayload?,
    enabled: Boolean = true,
): Modifier {
    if (!enabled || !LocalExternalDragShareEnabled.current) return this
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val currentPayloadProvider by rememberUpdatedState(payloadProvider)
    return pointerInput(view, haptic) {
        var dragStarted = false
        detectDragGesturesAfterLongPress(
            onDragStart = {
                val started = startExternalDrag(
                    view = view,
                    payload = currentPayloadProvider(),
                )
                dragStarted = started
                if (started) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            },
            onDragEnd = { dragStarted = false },
            onDragCancel = { dragStarted = false },
            onDrag = { change, _ ->
                if (dragStarted) {
                    change.consume()
                }
            },
        )
    }
}

/**
 * 鼠标或手写笔主键拖动超过 touchSlop 时发起系统级跨应用文本拖拽。
 * 不拦截触屏点击、列表滚动或长按上下文菜单。
 */
@Composable
internal fun Modifier.adaptiveExternalTextDragSource(
    label: String,
    textProvider: () -> String?,
    previewTitleProvider: () -> String = { label },
    enabled: Boolean = shouldEnableExternalDragSource(LocalAppWindowAdaptiveInfo.current),
): Modifier {
    val currentLabel by rememberUpdatedState(label)
    val currentTextProvider by rememberUpdatedState(textProvider)
    val currentPreviewTitleProvider by rememberUpdatedState(previewTitleProvider)
    return adaptiveExternalDragSource(
        enabled = enabled,
        payloadProvider = {
            currentTextProvider()?.trim()?.takeIf { it.isNotEmpty() }?.let { text ->
                ExternalDragPayload.PlainText(
                    label = currentLabel,
                    text = text,
                    previewTitle = currentPreviewTitleProvider(),
                )
            }
        },
    )
}

/**
 * 面向分享预览卡等无滚动/无长按菜单冲突组件的触屏长按跨应用文本拖拽（兼容中转站、原子岛、任意门与分屏拖放）。
 */
@Composable
internal fun Modifier.touchLongPressExternalTextDragSource(
    label: String,
    textProvider: () -> String?,
    previewTitleProvider: () -> String = { label },
    enabled: Boolean = true,
): Modifier {
    val currentLabel by rememberUpdatedState(label)
    val currentTextProvider by rememberUpdatedState(textProvider)
    val currentPreviewTitleProvider by rememberUpdatedState(previewTitleProvider)
    return touchLongPressExternalDragSource(
        enabled = enabled,
        payloadProvider = {
            currentTextProvider()?.trim()?.takeIf { it.isNotEmpty() }?.let { text ->
                ExternalDragPayload.PlainText(
                    label = currentLabel,
                    text = text,
                    previewTitle = currentPreviewTitleProvider(),
                )
            }
        },
    )
}

private class PillDragShadowBuilder(
    private val density: Float,
    text: String,
) : View.DragShadowBuilder() {
    private val displayText = text.trim().replace(Regex("\\s+"), " ").take(28)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 13f * density
    }
    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xE6222429.toInt()
    }
    private val horizontalPadding = 14f * density
    private val pillHeight = (36f * density).toInt()
    private val pillWidth = (textPaint.measureText(displayText) + horizontalPadding * 2f)
        .toInt()
        .coerceIn((96f * density).toInt(), (240f * density).toInt())

    override fun onProvideShadowMetrics(outShadowSize: Point, outShadowTouchPoint: Point) {
        outShadowSize.set(pillWidth, pillHeight)
        outShadowTouchPoint.set(pillWidth / 2, pillHeight / 2)
    }

    override fun onDrawShadow(canvas: Canvas) {
        val radius = pillHeight / 2f
        canvas.drawRoundRect(RectF(0f, 0f, pillWidth.toFloat(), pillHeight.toFloat()), radius, radius, backgroundPaint)
        val fm = textPaint.fontMetrics
        val baseline = (pillHeight - fm.ascent - fm.descent) / 2f
        canvas.drawText(displayText, horizontalPadding, baseline, textPaint)
    }
}
