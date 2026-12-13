package com.android.purebilibili.navigation3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.filters.SdkSuppress
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.feature.settings.SettingsSharedContainerOrigin
import com.android.purebilibili.feature.settings.SettingsSharedContainerSources
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import top.yukonga.miuix.kmp.nav.runtime.NavChange
import top.yukonga.miuix.kmp.nav.transition.NavGesture
import top.yukonga.miuix.kmp.nav.transition.NavRole
import top.yukonga.miuix.kmp.nav.transition.NavTransitionScope

class ChatSpaceDrawingRegressionTest {
    @get:Rule val rule = createComposeRule()

    @Test
    @SdkSuppress(minSdkVersion = 33)
    fun glassShellExpandsAndRetracesWithAvatar() = checkShell(glass = true)

    @Test
    fun nativeShellExpandsAndRetracesWithAvatar() = checkShell(glass = false)

    private fun checkShell(glass: Boolean) {
        var progress by mutableFloatStateOf(0.2f)
        var returning by mutableStateOf(false)
        rule.setContent {
            val screenDensity = LocalDensity.current
            val background = rememberChromeBackdropSource()
            val scope = remember(screenDensity) {
                object : NavTransitionScope {
                    override val relativeDepth get() = progress - 1f
                    override val role = NavRole.Outgoing
                    override val isRunning = true
                    override val change get() = if (returning) NavChange.Pop else NavChange.Push
                    override val isRemoving get() = returning
                    override val gesture: NavGesture? = null
                    override val layoutSize = with(screenDensity) { IntSize(200.dp.roundToPx(), 300.dp.roundToPx()) }
                    override val layoutDirection = LayoutDirection.Ltr
                    override val density: Density = screenDensity
                }
            }
            val motion = remember(scope, background) {
                val sources = SettingsSharedContainerSources().apply { hostSize = scope.layoutSize }
                val origin = SettingsSharedContainerOrigin(BiliPaiNavKey.Chat(1L, 1), Color.White).apply {
                    capturedHostSize = scope.layoutSize
                    capturedRectInHost = with(screenDensity) {
                        Rect(60.dp.toPx(), 22.dp.toPx(), 92.dp.toPx(), 54.dp.toPx())
                    }
                }
                val peer = ChatSpaceSource(
                    mid = 1L, account = TokenManager.accountIdentity.value, name = "UP", face = "",
                    glass = glass, backdrop = background, contentSource = null, combinedBackdrop = null,
                    backBoundsRef = ChatSpaceBackBoundsRef().apply { avatarPainter = ColorPainter(Color.Red) },
                )
                ChatSpaceTransition(peer, origin, sources) { returning }.apply {
                    avatarAnchor.place(peer, with(screenDensity) {
                        Rect(20.dp.toPx(), 120.dp.toPx(), 100.dp.toPx(), 200.dp.toPx())
                    })
                }
            }
            Box(Modifier.size(200.dp, 300.dp).testTag("chat")) {
                Box(Modifier.matchParentSize().then(background.modifier).background(Color.Blue))
                Box(
                    Modifier.offset(60.dp, 22.dp).size(32.dp)
                        .chatSpaceAvatarSourceVisibility(requireNotNull(motion.peer.backBoundsRef))
                        .background(Color.Red),
                )
                // 模拟空间自带不透明底色，确保交接时整个容器一起退出。
                Box(Modifier.matchParentSize().then(motion.container(scope)).background(Color.White)) {
                    motion.Background(scope, Color.White)
                    Box(Modifier.matchParentSize().then(motion.content(scope)).background(Color.Green))
                    ChatSpaceIdentity(motion, scope)
                }
            }
        }
        // 同一组图层连续展开、收回和反向拖动。小胶囊下方只能看见私信，大容器内必须同时看见头像与正文。
        for (open in listOf(0.2f, 0.84f, 0.2f, 0.025f, 0.001f, 0.84f, 0.001f, 0f)) {
            rule.runOnIdle {
                returning = open < progress
                progress = open
            }
            val pixels = rule.onNodeWithTag("chat").captureToImage().toPixelMap()
            val head = pixels[(pixels.width * 0.30f).toInt(), (pixels.height * 0.53f).toInt()]
            val page = pixels[(pixels.width * 0.77f).toInt(), (pixels.height * 0.53f).toInt()]
            if (open <= 0.025f) {
                val avatar = pixels[(pixels.width * 0.38f).toInt(), (pixels.height * 0.127f).toInt()]
                val plate = pixels[(pixels.width * 0.62f).toInt(), (pixels.height * 0.127f).toInt()]
                assertTrue("头像在收口时变白 open=$open", avatar.red > 0.9f && avatar.green < 0.1f)
                if (open <= 0.005f) {
                    assertTrue("私信顶栏上方残留底板 open=$open", plate.blue > 0.9f && plate.red < 0.1f)
                }
            } else if (open < 0.5f) {
                val moving = pixels[(pixels.width * 0.335f).toInt(), (pixels.height * 0.14f).toInt()]
                assertTrue(moving.red > 0.9f && moving.blue < 0.1f)
                assertTrue(head.blue > 0.9f && head.red < 0.1f)
                assertTrue(page.blue > 0.9f && page.green < 0.1f)
            } else {
                assertTrue(head.red > 0.9f && head.green < 0.1f)
                assertTrue(page.green > 0.9f && page.blue < 0.1f)
                // 绿色空间正文与蓝色私信的交界不应叠加白色描边。
                val x = (pixels.width * 0.77f).toInt()
                for (y in pixels.height * 2 / 3 until pixels.height * 5 / 6) {
                    assertTrue("空间底边出现白线 y=$y", pixels[x, y].red < 0.04f)
                }
            }
        }
    }
}
