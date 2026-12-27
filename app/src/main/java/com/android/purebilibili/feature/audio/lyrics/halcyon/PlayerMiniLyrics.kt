package com.android.purebilibili.feature.audio.lyrics.halcyon

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.R

/**
 * Compact cover-pane lyric preview (Halcyon `PlayerMiniLyrics` surface used by BiliPai).
 * Runs its own VSync frame-clock interpolator while playing and visible so karaoke fill/lift
 * match the 60/120fps smoothness of the full lyrics page without recomposing the cover artwork.
 */
@Composable
internal fun PlayerMiniLyrics(
    lines: List<HalcyonLyricLine>,
    positionProvider: () -> Long,
    isPlaying: Boolean,
    playbackSpeed: Float = 1f,
    pageVisible: Boolean = true,
    reduceMotion: Boolean = false,
    contentColor: Color,
    showTranslation: Boolean = true,
    fontScale: Float = 1f,
    fontFamily: FontFamily? = null,
    onOpenLyrics: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val latestPosition by rememberUpdatedState(positionProvider)
    val latestPlaying by rememberUpdatedState(isPlaying)
    val latestSpeed by rememberUpdatedState(playbackSpeed)
    var smoothPositionMs by remember(lines) { mutableLongStateOf(positionProvider()) }

    LaunchedEffect(lines, pageVisible, isPlaying, reduceMotion) {
        if (!pageVisible || !isPlaying || reduceMotion) {
            smoothPositionMs = latestPosition()
            return@LaunchedEffect
        }
        var lastFrameNs = 0L
        while (true) {
            val frameNs = withFrameNanos { it }
            val sampled = latestPosition()
            val playing = latestPlaying
            if (lastFrameNs == 0L) {
                lastFrameNs = frameNs
                smoothPositionMs = sampled
                continue
            }
            val dtMs = (frameNs - lastFrameNs) / 1_000_000L
            lastFrameNs = frameNs
            smoothPositionMs = nextSmoothLyricPositionMs(
                displayMs = smoothPositionMs,
                sampledMs = sampled,
                frameDeltaMs = dtMs,
                playing = playing,
                playbackSpeed = latestSpeed,
            )
        }
    }

    val activeIndex by remember(lines) {
        derivedStateOf {
            currentLyricIndexAt(
                positionMs = smoothPositionMs,
                lyrics = lines,
                suppressLeadingZero = true,
            ).index.coerceIn(0, (lines.size - 1).coerceAtLeast(0))
        }
    }
    val current = lines.getOrNull(activeIndex)
    val prev = lines.getOrNull(activeIndex - 1)
    val next = lines.getOrNull(activeIndex + 1)
    val next2 = lines.getOrNull(activeIndex + 2)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
    ) {
        if (current != null) {
            if (prev != null) {
                BasicText(
                    text = prev.text,
                    style = TextStyle(
                        color = contentColor.copy(alpha = 0.38f),
                        fontSize = 14.sp * fontScale,
                        fontFamily = fontFamily,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val words = remember(current) { current.words }
            PlayerMiniActiveKaraokeLine(
                text = current.text,
                words = words,
                positionProvider = { smoothPositionMs },
                contentColor = contentColor,
                fontScale = fontScale,
                fontFamily = fontFamily,
            )
            val translation = current.translation
            if (showTranslation && !translation.isNullOrBlank()) {
                BasicText(
                    text = translation,
                    style = TextStyle(
                        color = contentColor.copy(alpha = 0.72f),
                        fontSize = 13.sp * fontScale,
                        fontFamily = fontFamily,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            next?.let {
                BasicText(
                    text = it.text,
                    style = TextStyle(
                        color = contentColor.copy(alpha = 0.55f),
                        fontSize = 14.sp * fontScale,
                        fontFamily = fontFamily,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (current.translation.isNullOrBlank() && next2 != null) {
                BasicText(
                    text = next2.text,
                    style = TextStyle(
                        color = contentColor.copy(alpha = 0.32f),
                        fontSize = 13.sp * fontScale,
                        fontFamily = fontFamily,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onOpenLyrics != null) {
            BasicText(
                text = stringResource(R.string.w13_aud_tap_full_lyrics),
                style = TextStyle(
                    color = contentColor.copy(alpha = 0.70f),
                    fontSize = androidx.compose.material3.MaterialTheme.typography.labelSmall.fontSize,
                    fontFamily = fontFamily,
                ),
                modifier = Modifier
                    .padding(top = 2.dp)
                    .clickable(onClick = onOpenLyrics),
            )
        }
    }
}

/** Isolates per-frame smoothPositionMs reads so prev/next/translation rows do not recompose at 120Hz. */
@Composable
private fun PlayerMiniActiveKaraokeLine(
    text: String,
    words: List<LyricWord>,
    positionProvider: () -> Long,
    contentColor: Color,
    fontScale: Float,
    fontFamily: FontFamily?,
) {
    TimedLyricText(
        text = text,
        words = words,
        positionMs = positionProvider(),
        active = true,
        style = TextStyle(
            color = contentColor,
            fontSize = 18.sp * fontScale,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            lineHeight = 22.sp * fontScale,
            fontFamily = fontFamily,
        ),
        contentColor = contentColor,
        wordLiftEnabled = true,
        onWordClick = null,
    )
}
