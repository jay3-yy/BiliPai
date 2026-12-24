package com.android.purebilibili.feature.video.ui.feedback

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.components.AppAnimatedCounterText

/** Arm only the count belonging to an explicit local action; hydration never arms it. */
@Stable
internal class VideoActionCountRequests {
    var like by mutableIntStateOf(0)
        private set
    var coin by mutableIntStateOf(0)
        private set
    var favorite by mutableIntStateOf(0)
        private set

    fun requestLike() { like++ }
    fun requestCoin() { coin++ }
    fun requestFavorite() { favorite++ }
    fun requestTriple() {
        requestLike()
        requestCoin()
        requestFavorite()
    }
}

internal fun shouldAnimateVideoActionActivation(
    wasActive: Boolean,
    isActive: Boolean,
    request: Int,
    consumedRequest: Int,
    reducedMotion: Boolean,
): Boolean = !wasActive && isActive && !reducedMotion && request != 0 && request != consumedRequest

internal fun shouldAnimateVideoActionCountChange(
    before: String,
    after: String,
    request: Int,
    consumedRequest: Int,
    reducedMotion: Boolean,
): Boolean = !reducedMotion && before != after && request != 0 && request != consumedRequest &&
    (before.any(Char::isDigit) || after.any(Char::isDigit))

private data class CountFrame(
    val text: String,
    val animate: Boolean = false,
    val countDelta: Int? = null,
)

@Composable
internal fun VideoActionCountText(
    text: String,
    request: Int,
    color: Color,
    fontWeight: FontWeight,
    modifier: Modifier = Modifier,
    identity: Any? = Unit,
    style: TextStyle = MaterialTheme.typography.labelSmall,
    countValue: Int? = null,
) {
    val reducedMotion = LocalSystemReduceMotion.current
    var frame by remember(identity) { mutableStateOf(CountFrame(text)) }
    var consumedRequest by remember(identity) { mutableIntStateOf(request) }
    var previousCount by remember(identity) { mutableStateOf(countValue) }
    LaunchedEffect(identity, text, request, countValue) {
        val priorCount = previousCount
        if (frame.text != text || priorCount != countValue) {
            val delta = if (countValue != null && priorCount != null) countValue - priorCount else null
            frame = CountFrame(
                text = text,
                animate = shouldAnimateVideoActionCountChange(frame.text, text, request, consumedRequest, reducedMotion),
                countDelta = delta,
            )
            // Consume even if rounding keeps the formatted value at e.g. "1.2万".
            consumedRequest = request
            previousCount = countValue
        }
    }
    AppAnimatedCounterText(
        text = frame.text,
        modifier = modifier,
        color = color,
        fontWeight = fontWeight,
        style = style,
        animate = frame.animate && !reducedMotion,
        countDelta = frame.countDelta,
        identity = identity,
        tabularFigures = true,
    )
}
