@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.android.purebilibili.feature.video.ui.components

import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntSize
import kotlin.coroutines.Continuation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ReplyRichTextGesturesTest {

    @Test
    fun `stripLinkAnnotations returns original instance when text has no links`() {
        val source = buildAnnotatedString {
            withStyle(SpanStyle(color = Color.Blue, fontWeight = FontWeight.SemiBold)) {
                append("回复者: ")
            }
            append("普通评论正文")
        }

        val result = source.stripLinkAnnotations()

        assertSame(source, result)
    }

    @Test
    fun `stripLinkAnnotations removes links while preserving text, spanStyles, and paragraphStyles`() {
        val listener = LinkInteractionListener {}
        val source = buildAnnotatedString {
            withStyle(ParagraphStyle(textAlign = TextAlign.Start)) {
                append(
                    buildRichCommentAnnotatedString(
                        text = "回复 @目标用户：这是正文 https://example.com",
                        prefix = AnnotatedString("作者: "),
                        atNameToMid = mapOf("目标用户" to 99L),
                        color = Color.Black,
                        urlColor = Color.Blue,
                        linkListener = listener,
                    )
                )
            }
        }
        assertTrue(source.hasLinkAnnotations(0, source.length))

        val stripped = source.stripLinkAnnotations()

        assertFalse(stripped.hasLinkAnnotations(0, stripped.length))
        assertTrue(stripped.getLinkAnnotations(0, stripped.length).isEmpty())
        assertEquals(source.text, stripped.text)
        assertEquals(source.spanStyles, stripped.spanStyles)
        assertEquals(source.paragraphStyles, stripped.paragraphStyles)
    }

    @Test
    fun `stripLinkAnnotations preserves inlineContent string annotations even inside a link`() {
        val listener = LinkInteractionListener {}
        val source = buildAnnotatedString {
            appendInlineContent(id = "comment_up_badge", alternateText = "UP")
            append(" 回复 @B：正文 ")
            withLink(LinkAnnotation.Clickable(tag = "preview_like_1", linkInteractionListener = listener)) {
                appendInlineContent(id = "comment_preview_like", alternateText = "点赞")
            }
        }
        val expectedStringAnnotations = source.getStringAnnotations(0, source.length)
        assertTrue(expectedStringAnnotations.size >= 2)

        val stripped = source.stripLinkAnnotations()

        assertFalse(stripped.hasLinkAnnotations(0, stripped.length))
        assertEquals(source.text, stripped.text)
        assertEquals(expectedStringAnnotations, stripped.getStringAnnotations(0, stripped.length))
    }

    @Test
    fun `stripLinkAnnotations keeps base span style from TextLinkStyles when present`() {
        val listener = LinkInteractionListener {}
        val linkStyle = SpanStyle(color = Color.Red, fontWeight = FontWeight.Bold)
        val source = buildAnnotatedString {
            append("prefix ")
            withLink(
                LinkAnnotation.Clickable(
                    tag = "URL:https://example.com",
                    styles = TextLinkStyles(style = linkStyle),
                    linkInteractionListener = listener,
                )
            ) {
                append("link")
            }
        }

        val stripped = source.stripLinkAnnotations()

        assertFalse(stripped.hasLinkAnnotations(0, stripped.length))
        assertEquals("prefix link", stripped.text)
        assertTrue(
            stripped.spanStyles.any {
                it.item == linkStyle && it.start == "prefix ".length && it.end == "prefix link".length
            }
        )
    }

    @Test
    fun `detectReplyLinkGestures without onLongPress does not swallow drag after long-press timeout`() = runTest {
        val link = LinkAnnotation.Url("https://example.com")
        val clicked = mutableListOf<LinkAnnotation>()
        val scope = FakePointerInputScope(coroutineScope = backgroundScope, longPressTimeoutMillis = 400L, touchSlop = 16f)
        val job = backgroundScope.launch {
            scope.detectReplyLinkGestures(
                linkAt = { link },
                onLinkClick = { clicked += it },
                onLongPress = null,
            )
        }
        runCurrent()

        val down = pointerChange(uptimeMillis = 0L, position = Offset(10f, 10f), previousPressed = false, pressed = true)
        scope.send(PointerEvent(listOf(down)))
        runCurrent()
        assertFalse(down.isConsumed, "down should remain unconsumed when onLongPress is null")

        advanceTimeBy(450L)
        runCurrent()

        val move = pointerChange(
            uptimeMillis = 460L,
            position = Offset(10f, 120f),
            previousPosition = Offset(10f, 10f),
            previousPressed = true,
            pressed = true,
        )
        scope.send(PointerEvent(listOf(move)))
        runCurrent()
        assertFalse(move.isConsumed, "subsequent scroll move after timeout must not be consumed")

        val up = pointerChange(
            uptimeMillis = 500L,
            position = Offset(10f, 200f),
            previousPosition = Offset(10f, 120f),
            previousPressed = true,
            pressed = false,
        )
        scope.send(PointerEvent(listOf(up)))
        runCurrent()
        assertFalse(up.isConsumed)
        assertTrue(clicked.isEmpty())
        job.cancel()
    }

    @Test
    fun `detectReplyLinkGestures without onLongPress triggers link click on quick tap`() = runTest {
        val link = LinkAnnotation.Url("https://example.com")
        val clicked = mutableListOf<LinkAnnotation>()
        val scope = FakePointerInputScope(coroutineScope = backgroundScope, longPressTimeoutMillis = 400L, touchSlop = 16f)
        val job = backgroundScope.launch {
            scope.detectReplyLinkGestures(
                linkAt = { link },
                onLinkClick = { clicked += it },
                onLongPress = null,
            )
        }
        runCurrent()

        val down = pointerChange(uptimeMillis = 0L, position = Offset(20f, 20f), previousPressed = false, pressed = true)
        scope.send(PointerEvent(listOf(down)))
        runCurrent()
        assertFalse(down.isConsumed)

        advanceTimeBy(80L)
        val up = pointerChange(
            uptimeMillis = 80L,
            position = Offset(22f, 22f),
            previousPosition = Offset(20f, 20f),
            previousPressed = true,
            pressed = false,
        )
        scope.send(PointerEvent(listOf(up)))
        runCurrent()

        assertTrue(up.isConsumed)
        assertEquals(listOf<LinkAnnotation>(link), clicked)
        job.cancel()
    }

    @Test
    fun `detectReplyLinkGestures without onLongPress yields to scroll before timeout`() = runTest {
        val link = LinkAnnotation.Url("https://example.com")
        val clicked = mutableListOf<LinkAnnotation>()
        val scope = FakePointerInputScope(coroutineScope = backgroundScope, longPressTimeoutMillis = 400L, touchSlop = 16f)
        val job = backgroundScope.launch {
            scope.detectReplyLinkGestures(
                linkAt = { link },
                onLinkClick = { clicked += it },
                onLongPress = null,
            )
        }
        runCurrent()

        val down = pointerChange(uptimeMillis = 0L, position = Offset(10f, 10f), previousPressed = false, pressed = true)
        scope.send(PointerEvent(listOf(down)))
        runCurrent()

        advanceTimeBy(50L)
        val move = pointerChange(
            uptimeMillis = 50L,
            position = Offset(10f, 60f),
            previousPosition = Offset(10f, 10f),
            previousPressed = true,
            pressed = true,
        )
        scope.send(PointerEvent(listOf(move)))
        runCurrent()

        val up = pointerChange(
            uptimeMillis = 90L,
            position = Offset(10f, 100f),
            previousPosition = Offset(10f, 60f),
            previousPressed = true,
            pressed = false,
        )
        scope.send(PointerEvent(listOf(up)))
        runCurrent()

        assertFalse(down.isConsumed)
        assertFalse(move.isConsumed)
        assertFalse(up.isConsumed)
        assertTrue(clicked.isEmpty())
        job.cancel()
    }

    @Test
    fun `detectReplyLinkGestures with onLongPress invokes callback and suppresses lift click`() = runTest {
        val link = LinkAnnotation.Url("https://example.com")
        val clicked = mutableListOf<LinkAnnotation>()
        var longPressed = 0
        val scope = FakePointerInputScope(coroutineScope = backgroundScope, longPressTimeoutMillis = 400L, touchSlop = 16f)
        val job = backgroundScope.launch {
            scope.detectReplyLinkGestures(
                linkAt = { link },
                onLinkClick = { clicked += it },
                onLongPress = { longPressed++ },
            )
        }
        runCurrent()

        val down = pointerChange(uptimeMillis = 0L, position = Offset(10f, 10f), previousPressed = false, pressed = true)
        scope.send(PointerEvent(listOf(down)))
        runCurrent()
        assertTrue(down.isConsumed)

        advanceTimeBy(450L)
        runCurrent()
        assertEquals(1, longPressed)

        val up = pointerChange(
            uptimeMillis = 460L,
            position = Offset(10f, 10f),
            previousPosition = Offset(10f, 10f),
            previousPressed = true,
            pressed = false,
        )
        scope.send(PointerEvent(listOf(up)))
        runCurrent()

        assertTrue(up.isConsumed)
        assertTrue(clicked.isEmpty())
        job.cancel()
    }
}

private fun pointerChange(
    uptimeMillis: Long,
    position: Offset,
    previousPosition: Offset = position,
    previousPressed: Boolean,
    pressed: Boolean,
): PointerInputChange = PointerInputChange(
    id = PointerId(1L),
    uptimeMillis = uptimeMillis,
    position = position,
    pressed = pressed,
    pressure = 1f,
    previousUptimeMillis = (uptimeMillis - 16L).coerceAtLeast(0L),
    previousPosition = previousPosition,
    previousPressed = previousPressed,
    isInitiallyConsumed = false,
    type = PointerType.Touch,
)

private class FakePointerInputScope(
    private val coroutineScope: CoroutineScope,
    override val density: Float = 1f,
    override val fontScale: Float = 1f,
    longPressTimeoutMillis: Long = 400L,
    touchSlop: Float = 16f,
) : PointerInputScope {
    override val size: IntSize = IntSize(1080, 1920)
    override val viewConfiguration: ViewConfiguration = object : ViewConfiguration {
        override val longPressTimeoutMillis: Long = longPressTimeoutMillis
        override val doubleTapTimeoutMillis: Long = 300L
        override val doubleTapMinTimeMillis: Long = 40L
        override val touchSlop: Float = touchSlop
    }
    override var interceptOutOfBoundsChildEvents: Boolean = false

    private var currentEvent: PointerEvent = PointerEvent(emptyList())
    private var pendingContinuation: Continuation<PointerEvent>? = null
    private var pendingPass: PointerEventPass? = null

    fun send(event: PointerEvent) {
        currentEvent = event
        for (pass in listOf(PointerEventPass.Initial, PointerEventPass.Main, PointerEventPass.Final)) {
            val continuation = pendingContinuation
            if (continuation != null && pendingPass == pass) {
                pendingContinuation = null
                pendingPass = null
                continuation.resume(event)
            }
        }
    }

    override suspend fun <R> awaitPointerEventScope(block: suspend AwaitPointerEventScope.() -> R): R =
        suspendCancellableCoroutine { outerContinuation ->
            val awaitScope = object : AwaitPointerEventScope {
                override val currentEvent: PointerEvent get() = this@FakePointerInputScope.currentEvent
                override val size: IntSize get() = this@FakePointerInputScope.size
                override val viewConfiguration: ViewConfiguration get() = this@FakePointerInputScope.viewConfiguration
                override val density: Float get() = this@FakePointerInputScope.density
                override val fontScale: Float get() = this@FakePointerInputScope.fontScale

                override suspend fun awaitPointerEvent(pass: PointerEventPass): PointerEvent =
                    suspendCoroutine { continuation ->
                        pendingPass = pass
                        pendingContinuation = continuation
                    }

                override suspend fun <T> withTimeoutOrNull(
                    timeMillis: Long,
                    block: suspend AwaitPointerEventScope.() -> T,
                ): T? = try {
                    withTimeout(timeMillis, block)
                } catch (_: PointerEventTimeoutCancellationException) {
                    null
                }

                override suspend fun <T> withTimeout(
                    timeMillis: Long,
                    block: suspend AwaitPointerEventScope.() -> T,
                ): T {
                    val timeoutJob = coroutineScope.launch {
                        delay(timeMillis)
                        val pending = pendingContinuation
                        if (pending != null) {
                            pendingContinuation = null
                            pendingPass = null
                            pending.resumeWithException(PointerEventTimeoutCancellationException(timeMillis))
                        }
                    }
                    return try {
                        block()
                    } finally {
                        timeoutJob.cancel()
                    }
                }
            }
            outerContinuation.invokeOnCancellation {
                pendingContinuation = null
                pendingPass = null
            }
            block.startCoroutine(
                receiver = awaitScope,
                completion = object : Continuation<R> {
                    override val context: CoroutineContext = EmptyCoroutineContext
                    override fun resumeWith(result: Result<R>) {
                        if (outerContinuation.isActive) {
                            outerContinuation.resumeWith(result)
                        }
                    }
                },
            )
        }
}
