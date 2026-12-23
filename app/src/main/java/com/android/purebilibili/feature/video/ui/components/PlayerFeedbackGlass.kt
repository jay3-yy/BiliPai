package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.ui.liquidglass.primitives.withGlassCorners
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import com.android.purebilibili.core.ui.popup.gestureGlassPopupSurface
import com.android.purebilibili.feature.video.ui.gesture.GlassRollingDigit
import com.android.purebilibili.feature.video.ui.gesture.rememberFeedbackDigitRoll
import com.android.purebilibili.feature.video.ui.overlay.LocalPlayerPageBackdrop
import com.android.purebilibili.feature.video.ui.section.LocalPlayerFeedbackCapture
import com.android.purebilibili.feature.video.ui.section.playerBackdropRecordingAllowed
import kotlin.math.roundToLong

@Composable
internal fun playerFeedbackGlassEnabled(): Boolean = LocalAppThemeConfig.current.playerGlassEnabled

/** 只有提示存在时才请求底图，不依赖控制条显隐，也不把提示自身录入。 */
@Composable
internal fun Modifier.playerFeedbackSurface(
    shape: Shape,
    fallback: Color,
    respectAlpha: Boolean = false,
    source: top.yukonga.miuix.kmp.blur.Backdrop? = null,
): Modifier {
    if (!playerFeedbackGlassEnabled()) return background(fallback, shape)
    val contour = shape.withGlassCorners()
    val capture = LocalPlayerFeedbackCapture.current
    val allowed = playerBackdropRecordingAllowed()
    if (allowed && capture != null) {
        DisposableEffect(capture) {
            capture.feedbackConsumers++
            onDispose { capture.feedbackConsumers-- }
        }
    }
    val backdrop = if (allowed) source ?: capture?.readyBackdrop ?: LocalPlayerPageBackdrop.current else null
    val tint = if (respectAlpha) fallback else null
    return if (backdrop != null) {
        gestureGlassPopupSurface(backdrop, contour, darkTheme = true, tintOverride = tint)
    } else background(tint ?: Color.Black.copy(alpha = 0.72f), contour)
}

@Composable
internal fun Modifier.seekTimeGlass(): Modifier {
    if (!playerFeedbackGlassEnabled()) return this
    return playerFeedbackSurface(RoundedCornerShape(50), Color.Transparent)
        .padding(horizontal = 7.dp, vertical = 3.dp)
}

@Composable
internal fun PlayerFeedbackNumber(
    text: String,
    value: Long,
    color: Color,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    fontSize: TextUnit = style.fontSize,
    fontWeight: FontWeight? = style.fontWeight,
    unitsPerStep: Long = 1L,
    modifier: Modifier = Modifier,
) {
    val glass = playerFeedbackGlassEnabled()
    if (!glass || !LocalComponentMotionEnabled.current || rememberSystemReduceMotion()) {
        AppText(text = text, color = color, style = style, fontSize = fontSize, fontWeight = fontWeight,
            modifier = modifier, maxLines = 1, softWrap = false)
        return
    }
    val decision = rememberFeedbackDigitRoll(value, motionEnabled = true, unitsPerStep = unitsPerStep)
    val numeral = style.copy(fontSize = fontSize, fontWeight = fontWeight, fontFeatureSettings = "tnum")
    val width = with(LocalDensity.current) { fontSize.toDp() * 0.64f }
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = text },
        horizontalArrangement = Arrangement.Absolute.Left,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 从末位对齐，进位时保持秒、分的身份。冒号、符号和单位不参与翻滚。
        text.forEachIndexed { index, char ->
            key(text.lastIndex - index) {
                if (char.isDigit()) {
                    GlassRollingDigit(char, Modifier.width(width), decision, color, numeral)
                } else {
                    AppText(char.toString(), color = color, style = numeral, maxLines = 1, tapToCopyEnabled = false)
                }
            }
        }
    }
}

@Composable
internal fun GlassSpeedNumber(speed: Float, style: TextStyle, modifier: Modifier = Modifier) {
    val hundredths = (speed * 100f).roundToLong()
    val text = "${hundredths / 100}.${(hundredths % 100).toString().padStart(2, '0')}x"
    PlayerFeedbackNumber(text, hundredths, Color.White, style, unitsPerStep = 100L, modifier = modifier)
}
