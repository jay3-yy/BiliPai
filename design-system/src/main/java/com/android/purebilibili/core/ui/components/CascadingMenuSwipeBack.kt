package com.android.purebilibili.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.motion.interactiveSnapSpring
import kotlinx.coroutines.launch
import kotlin.math.abs

internal const val CASCADING_MENU_SWIPE_DIRECTION_RATIO = 1.5f
internal const val CASCADING_MENU_POP_PROGRESS_THRESHOLD = 0.55f
internal const val CASCADING_MENU_FLING_POP_DP_PER_SEC = 560f
internal const val CASCADING_MENU_BG_PARALLAX_FACTOR = 0.35f
internal const val CASCADING_MENU_BG_MIN_SCALE = 0.95f
internal const val CASCADING_MENU_BG_MAX_DIM_ALPHA = 0.16f

internal data class CascadingMenuSwipeTransform(
    val backgroundTranslationX: Float,
    val backgroundScale: Float,
    val backgroundDimAlpha: Float,
    val foregroundTranslationX: Float,
)

internal fun shouldLockCascadingSwipeBack(
    totalDx: Float,
    totalDy: Float,
    touchSlop: Float,
): Boolean {
    if (totalDx <= touchSlop) return false
    return abs(totalDx) >= abs(totalDy) * CASCADING_MENU_SWIPE_DIRECTION_RATIO
}

/** `1f` 表示子菜单完全展开；向右拖拽逐渐收敛到 `0f`（完全回到父级）。 */
internal fun resolveCascadingSwipeProgress(
    dragDistanceX: Float,
    containerWidthPx: Float,
): Float {
    if (containerWidthPx <= 0f) return 1f
    return (1f - (dragDistanceX / containerWidthPx).coerceIn(0f, 1f)).coerceIn(0f, 1f)
}

internal fun shouldPopCascadingMenuOnRelease(
    progress: Float,
    velocityX: Float,
    flingThresholdPxPerSec: Float,
): Boolean {
    if (velocityX >= flingThresholdPxPerSec) return true
    return progress <= CASCADING_MENU_POP_PROGRESS_THRESHOLD
}

internal fun resolveCascadingSwipeTransform(
    progress: Float,
    containerWidthPx: Float,
): CascadingMenuSwipeTransform {
    val p = progress.coerceIn(0f, 1f)
    return CascadingMenuSwipeTransform(
        backgroundTranslationX = -p * containerWidthPx * CASCADING_MENU_BG_PARALLAX_FACTOR,
        backgroundScale = lerp(1f, CASCADING_MENU_BG_MIN_SCALE, p),
        backgroundDimAlpha = p * CASCADING_MENU_BG_MAX_DIM_ALPHA,
        foregroundTranslationX = (1f - p) * containerWidthPx,
    )
}

internal fun resolveCascadingPopGenerationMatch(
    startedDepth: Int,
    currentDepth: Int,
    startedGeneration: Int,
    currentGeneration: Int,
): Boolean = startedDepth == currentDepth && startedGeneration == currentGeneration

/**
 * 二级菜单跟手侧滑返回容器：
 * - 仅在用户开始明显右滑（或松手回弹/弹出动画进行中）时挂载父/子双层；静止时只保留当前层级，
 *   避免双层命中、读屏焦点串层或玻璃折射重复绘制；
 * - 底层父菜单同步执行左移视差、0.95x 景深缩放与轻量暗罩，顶层子菜单跟手右滑退出；
 * - 所有逐帧位移与缩放均在 `graphicsLayer` / `drawWithContent` 阶段读取，零重组；
 * - 减少动态效果时退回即时返回，仍保留手势返回能力。
 */
@Composable
internal fun CascadingMenuSwipeBackHost(
    parentActions: List<AppWindowAction>,
    onPopLevel: () -> Unit,
    idleContent: @Composable (List<AppWindowAction>) -> Unit,
    levelContent: @Composable (List<AppWindowAction>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val canSwipeBack = parentActions.isNotEmpty()
    val reducedMotion = LocalSystemReduceMotion.current || !LocalComponentMotionEnabled.current
    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val flingThresholdPx = with(density) { CASCADING_MENU_FLING_POP_DP_PER_SEC.dp.toPx() }
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(1f) }
    var dualLayerActive by remember { mutableStateOf(false) }
    var containerWidthPx by remember { mutableIntStateOf(0) }
    var gestureGeneration by remember { mutableIntStateOf(0) }
    val latestParentActions = rememberUpdatedState(parentActions)
    val latestOnPopLevel = rememberUpdatedState(onPopLevel)
    val latestReduced = rememberUpdatedState(reducedMotion)

    LaunchedEffect(parentActions.size) {
        gestureGeneration += 1
        dualLayerActive = false
        progress.snapTo(1f)
    }

    val gestureModifier = if (canSwipeBack) {
        Modifier.pointerInput(canSwipeBack, touchSlop, flingThresholdPx) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val pointerId = down.id
                val startDepth = latestParentActions.value.size
                if (startDepth == 0) return@awaitEachGesture
                val startGeneration = gestureGeneration
                var totalDx = 0f
                var totalDy = 0f
                var lastX = down.position.x
                var lastY = down.position.y
                var locked = false
                var rejected = false
                val velocityTracker = VelocityTracker()
                velocityTracker.addPosition(down.uptimeMillis, down.position)

                while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                    if (!change.pressed) {
                        if (locked) {
                            change.consume()
                            val vx = velocityTracker.calculateVelocity().x
                            val shouldPop = shouldPopCascadingMenuOnRelease(
                                progress = progress.value,
                                velocityX = vx,
                                flingThresholdPxPerSec = flingThresholdPx,
                            )
                            if (latestReduced.value) {
                                dualLayerActive = false
                                if (shouldPop && resolveCascadingPopGenerationMatch(
                                        startedDepth = startDepth,
                                        currentDepth = latestParentActions.value.size,
                                        startedGeneration = startGeneration,
                                        currentGeneration = gestureGeneration,
                                    )
                                ) {
                                    latestOnPopLevel.value()
                                }
                            } else {
                                scope.launch {
                                    val target = if (shouldPop) 0f else 1f
                                    progress.animateTo(target, interactiveSnapSpring())
                                    if (shouldPop && resolveCascadingPopGenerationMatch(
                                            startedDepth = startDepth,
                                            currentDepth = latestParentActions.value.size,
                                            startedGeneration = startGeneration,
                                            currentGeneration = gestureGeneration,
                                        )
                                    ) {
                                        latestOnPopLevel.value()
                                    }
                                    dualLayerActive = false
                                    progress.snapTo(1f)
                                }
                            }
                        }
                        break
                    }
                    val dx = change.position.x - lastX
                    val dy = change.position.y - lastY
                    lastX = change.position.x
                    lastY = change.position.y
                    totalDx += dx
                    totalDy += dy
                    velocityTracker.addPosition(change.uptimeMillis, change.position)

                    if (!locked && !rejected) {
                        if (shouldLockCascadingSwipeBack(totalDx, totalDy, touchSlop)) {
                            locked = true
                            if (!latestReduced.value) {
                                dualLayerActive = true
                            }
                            change.consume()
                        } else if (abs(totalDy) > touchSlop || totalDx < -touchSlop) {
                            rejected = true
                        }
                    } else if (locked) {
                        change.consume()
                        if (!latestReduced.value) {
                            val next = resolveCascadingSwipeProgress(
                                dragDistanceX = totalDx,
                                containerWidthPx = containerWidthPx.toFloat(),
                            )
                            scope.launch { progress.snapTo(next) }
                        }
                    }
                }
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .onSizeChanged { containerWidthPx = it.width }
            .then(gestureModifier),
    ) {
        if (dualLayerActive && canSwipeBack && !reducedMotion) {
            val parentStack = remember(parentActions) { parentActions.dropLast(1) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clipToBounds(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight(unbounded = true, align = Alignment.Top)
                        .clearAndSetSemantics { }
                        .graphicsLayer {
                            val t = resolveCascadingSwipeTransform(progress.value, size.width)
                            translationX = t.backgroundTranslationX
                            scaleX = t.backgroundScale
                            scaleY = t.backgroundScale
                        }
                        .drawWithContent {
                            drawContent()
                            val t = resolveCascadingSwipeTransform(progress.value, size.width)
                            if (t.backgroundDimAlpha > 0.001f) {
                                drawRect(Color.Black.copy(alpha = t.backgroundDimAlpha))
                            }
                        },
                ) {
                    // 仅作视觉背景层，隔离玻璃菜单命中注册表，防止父级条目覆盖/注销子级命中区。
                    CompositionLocalProvider(LocalAppGlassMenuScope provides null) {
                        key(parentStack) { levelContent(parentStack) }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val t = resolveCascadingSwipeTransform(progress.value, size.width)
                            translationX = t.foregroundTranslationX
                        },
                ) {
                    key(parentActions) { levelContent(parentActions) }
                }
            }
        } else {
            idleContent(parentActions)
        }
    }
}
