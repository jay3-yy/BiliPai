package com.android.purebilibili.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import com.android.purebilibili.core.store.CardBezier
import com.android.purebilibili.core.store.CardTransitionCurve
import com.android.purebilibili.core.store.CardTransitionMotionConfig
import com.android.purebilibili.core.store.CardTransitionMotionPreset
import com.android.purebilibili.core.store.CardTransitionPresetCodec

/** 一次拖动只在松手时进入历史。选预设与保存配置是两个独立操作。 */
internal class CardMotionEditor(
    initial: CardTransitionMotionConfig,
    initialCustom: CardTransitionMotionConfig? = null,
) {
    var draft by mutableStateOf(initial.normalized())
    private var committed = draft
    private var undo by mutableStateOf(emptyList<CardTransitionMotionConfig>())
    private var redo by mutableStateOf(emptyList<CardTransitionMotionConfig>())
    var custom by mutableStateOf(
        draft.takeIf { it.preset == CardTransitionMotionPreset.CUSTOM }
            ?: initialCustom?.normalized()?.takeIf { it.preset == CardTransitionMotionPreset.CUSTOM },
    )
        private set
    val canUndo get() = undo.isNotEmpty()
    val canRedo get() = redo.isNotEmpty()

    fun commit() {
        if (draft == committed) return
        undo = (undo + committed).takeLast(12)
        redo = emptyList()
        committed = draft
        if (draft.preset == CardTransitionMotionPreset.CUSTOM) custom = draft
    }

    fun step(back: Boolean) {
        val stack = if (back) undo else redo
        val next = stack.lastOrNull() ?: return
        if (back) {
            redo = redo + committed
            undo = undo.dropLast(1)
        } else {
            undo = undo + committed
            redo = redo.dropLast(1)
        }
        draft = next
        committed = next
        if (next.preset == CardTransitionMotionPreset.CUSTOM) custom = next
    }

    /** 异步读回较晚到达时只补种空槽，不能覆盖用户刚开始的手调草稿。 */
    fun seedCustom(config: CardTransitionMotionConfig?) {
        if (custom == null) {
            custom = config?.normalized()?.takeIf { it.preset == CardTransitionMotionPreset.CUSTOM }
        }
    }

    companion object {
        val Saver = listSaver<CardMotionEditor, String>(
            save = { editor ->
                fun encode(config: CardTransitionMotionConfig) = CardTransitionPresetCodec.encodeSharePayload("draft", config)
                listOf(encode(editor.draft), editor.custom?.let(::encode).orEmpty(), editor.undo.size.toString()) +
                    editor.undo.map(::encode) + editor.redo.map(::encode)
            },
            restore = { values ->
                fun decode(raw: String) = CardTransitionPresetCodec.decodeSharePayload(raw)?.config
                if (values.size < 3) null else decode(values[0])?.let { current ->
                    CardMotionEditor(current, decode(values.getOrNull(1).orEmpty())).apply {
                        val split = 3 + (values[2].toIntOrNull() ?: 0)
                            .coerceIn(0, values.size - 3)
                        undo = values.subList(3, split).mapNotNull(::decode)
                        redo = values.drop(split).mapNotNull(::decode)
                    }
                }
            },
        )
    }
}

internal fun CardTransitionMotionConfig.editedBezier(points: CardBezier, returning: Boolean) =
    if (returning) copy(preset = CardTransitionMotionPreset.CUSTOM, returnBezier = points, springEnabled = false)
    else copy(
        preset = CardTransitionMotionPreset.CUSTOM, curve = CardTransitionCurve.CUSTOM_BEZIER,
        bezierX1 = points.x1, bezierY1 = points.y1, bezierX2 = points.x2, bezierY2 = points.y2,
        springEnabled = false,
    )

internal fun CardTransitionMotionConfig.editPoints(returning: Boolean): CardBezier {
    if (returning) return returnPoints()
    val p = effectiveControlPoints()
    return CardBezier(p[0], p[1], p[2], p[3])
}
