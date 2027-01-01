package com.android.purebilibili.feature.video.ui.pager

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.R
import com.android.purebilibili.core.store.LongPressSpeedHintStyle
import com.android.purebilibili.core.store.LongPressSpeedSlideMode
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.rememberDecorativeAnimationGate
import com.android.purebilibili.feature.video.ui.components.GlassSpeedNumber
import com.android.purebilibili.feature.video.ui.components.playerFeedbackSurface
import com.android.purebilibili.feature.video.ui.section.LongPressSlideGestureHintCaption
import com.android.purebilibili.feature.video.ui.section.LongPressSpeedRingBadge
import com.android.purebilibili.feature.video.ui.section.LongPressSpeedUnlockHintCaption
import com.android.purebilibili.feature.video.ui.section.shouldShowLongPressSpeedUnlockHint
import com.android.purebilibili.feature.video.ui.section.formatLongPressSpeedLabel
import com.android.purebilibili.feature.video.ui.section.formatPinchZoomRestoreLabel
import com.android.purebilibili.feature.video.ui.section.shouldShowLongPressSlideGestureHint
import com.android.purebilibili.feature.video.ui.section.shouldShowLongPressSpeedHintCloseButton
import top.yukonga.miuix.kmp.blur.Backdrop

internal const val PORTRAIT_MAX_CACHED_PAGE_METADATA = 160

/**
 * 为 VerticalPager 生成稳定 key，避免头部插页、合集插页或仅竖屏重过滤时按索引错位复用状态。
 * 同一列表中极少数重复项通过首次出现之后的索引后缀消歧，避免 Compose 重复 key 异常。
 */
internal fun resolvePortraitPagerItemKey(
    pageItems: List<Any>,
    index: Int,
): String {
    val item = pageItems.getOrNull(index) ?: return "page:$index"
    val identity = resolvePortraitPagePlaybackIdentity(item)
        ?: return "page:$index"
    val baseKey = portraitCollectionIdentityKey(identity.bvid, identity.cid)
    if (baseKey.isBlank()) return "page:$index"
    val duplicateBefore = (0 until index).any { previousIndex ->
        val previousIdentity = pageItems.getOrNull(previousIndex)
            ?.let(::resolvePortraitPagePlaybackIdentity)
            ?: return@any false
        portraitCollectionIdentityKey(previousIdentity.bvid, previousIdentity.cid) == baseKey
    }
    return if (duplicateBefore) "$baseKey#$index" else baseKey
}

/**
 * 将双指缩放或平移后的画面偏移限制在视口边界内。
 */
internal fun resolvePortraitZoomedPan(
    currentPanX: Float,
    currentPanY: Float,
    deltaX: Float,
    deltaY: Float,
    scale: Float,
    containerWidth: Float,
    containerHeight: Float,
): Pair<Float, Float> {
    if (scale <= 1f || containerWidth <= 0f || containerHeight <= 0f) {
        return 0f to 0f
    }
    val maxPanX = ((containerWidth * scale - containerWidth) / 2f).coerceAtLeast(0f)
    val maxPanY = ((containerHeight * scale - containerHeight) / 2f).coerceAtLeast(0f)
    val nextX = (currentPanX + deltaX).coerceIn(-maxPanX, maxPanX)
    val nextY = (currentPanY + deltaY).coerceIn(-maxPanY, maxPanY)
    return nextX to nextY
}

/**
 * 裁剪长时刷视频累计的页级缓存，保留当前活跃键集合。
 */
internal fun <K, V> trimPortraitMetadataMap(
    map: MutableMap<K, V>,
    maxSize: Int = PORTRAIT_MAX_CACHED_PAGE_METADATA,
    keepKeys: Set<K> = emptySet(),
) {
    if (map.size <= maxSize) return
    val removable = map.keys.filter { it !in keepKeys }
    val excess = map.size - maxSize
    removable.take(excess).forEach { map.remove(it) }
}

/**
 * 放大时随控件一起显示的画面复位入口。
 */
@Composable
internal fun PortraitZoomResetPill(
    visible: Boolean,
    scale: () -> Float,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
    showScaleBadge: Boolean = true,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 56.dp),
    ) {
        val currentScale by rememberUpdatedState(scale)
        val context = LocalContext.current
        val label by remember(showScaleBadge, context) {
            derivedStateOf {
                formatPinchZoomRestoreLabel(
                    scale = currentScale(),
                    showScaleBadge = showScaleBadge,
                    context = context,
                )
            }
        }
        AppText(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(Color.Black.copy(alpha = 0.62f))
                .clickable(onClick = onReset)
                .padding(horizontal = 14.dp, vertical = 7.dp),
        )
    }
}

/**
 * 竖屏流长按倍速顶部胶囊（支持液态玻璃/原生两条路径及横滑调速刻度尺）。
 */
@Composable
internal fun PortraitLongPressSpeedFeedback(
    visible: Boolean,
    longPressSpeedLocked: Boolean,
    effectiveLongPressSpeed: Float,
    longPressSpeedHintAlpha: Float,
    longPressSpeedHintScale: Float,
    longPressSpeedHintCloseEnabled: Boolean,
    playerGlassEnabled: Boolean,
    slideMode: LongPressSpeedSlideMode,
    isSlidingSpeed: Boolean,
    pageDanmakuTopInset: Dp,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    hintStyle: LongPressSpeedHintStyle = LongPressSpeedHintStyle.RING,
    longPressSpeedLockEnabled: Boolean = false,
    isLongPressing: Boolean = false,
) {
    val reduceMotion = LocalSystemReduceMotion.current
    val longPressMotionEnabled = LocalComponentMotionEnabled.current && !reduceMotion
    AnimatedVisibility(
        visible = visible,
        modifier = modifier
            // 状态栏可见（关闭沉浸式/瞬态显示）时随系统栏 inset 下移，避免被预留位遮挡。
            .padding(top = (pageDanmakuTopInset + 16.dp).coerceAtLeast(48.dp)),
        enter = if (longPressMotionEnabled) {
            fadeIn(animationSpec = tween(200)) + slideInVertically(initialOffsetY = { -it })
        } else EnterTransition.None,
        exit = if (longPressMotionEnabled) {
            fadeOut(animationSpec = tween(200)) + slideOutVertically(targetOffsetY = { -it })
        } else ExitTransition.None,
    ) {
        val gestureHintEligible = shouldShowLongPressSlideGestureHint(
            visible = visible,
            longPressSpeedLocked = longPressSpeedLocked,
            isManualSwitchFeedback = false,
            slideMode = slideMode,
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (hintStyle == LongPressSpeedHintStyle.RING) {
            val statusLabel = when {
                longPressSpeedLocked -> stringResource(R.string.w10v_locked)
                effectiveLongPressSpeed < 1.0f - 0.01f -> stringResource(R.string.w10v_slow_playback)
                else -> stringResource(R.string.w10v_fast_playback)
            }
            val showClose = longPressSpeedLocked || shouldShowLongPressSpeedHintCloseButton(longPressSpeedHintCloseEnabled)
            LongPressSpeedRingBadge(
                speed = effectiveLongPressSpeed,
                locked = longPressSpeedLocked,
                isSlidingSpeed = isSlidingSpeed,
                scale = longPressSpeedHintScale,
                alpha = longPressSpeedHintAlpha,
                glass = playerGlassEnabled,
                reduceMotion = !longPressMotionEnabled,
                contentDescription = "$statusLabel ${formatLongPressSpeedLabel(effectiveLongPressSpeed)}",
                backdrop = backdrop,
                closeVisible = showClose,
                clickToDismissWhenLocked = true,
                onDismiss = onDismiss,
            )
        } else {
        val animationGate = rememberDecorativeAnimationGate()
        val arrowAlphas = if (visible && !longPressSpeedLocked && animationGate.active) {
            val infiniteTransition = rememberInfiniteTransition(label = "fast_forward_portrait")
            val arrow1Alpha = infiniteTransition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 900
                        0.3f at 0
                        1.0f at 300
                        0.3f at 600
                        0.3f at 900
                    },
                    repeatMode = RepeatMode.Restart,
                ),
                label = "arrow1",
            )
            val arrow2Alpha = infiniteTransition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 900
                        0.3f at 0
                        0.3f at 300
                        1.0f at 600
                        0.3f at 900
                    },
                    repeatMode = RepeatMode.Restart,
                ),
                label = "arrow2",
            )
            val arrow3Alpha = infiniteTransition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 900
                        0.3f at 0
                        0.3f at 600
                        1.0f at 900
                    },
                    repeatMode = RepeatMode.Restart,
                ),
                label = "arrow3",
            )
            listOf(arrow1Alpha, arrow2Alpha, arrow3Alpha)
        } else {
            val staticAlpha = rememberUpdatedState(0.65f)
            listOf(staticAlpha, staticAlpha, staticAlpha)
        }

        val pillShape = RoundedCornerShape(50)
        val accentTint = if (longPressSpeedLocked) {
            AppContentColors.accent()
        } else if (effectiveLongPressSpeed < 1.0f - 0.01f) {
            Color(0xFF7DD3FC)
        } else {
            AppContentColors.accent()
        }
        val showClose = longPressSpeedLocked || shouldShowLongPressSpeedHintCloseButton(longPressSpeedHintCloseEnabled)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            // 透明度设置作用于整个提示（箭头/锁图标 + 文字 + 关闭按钮）。
            modifier = Modifier
                .then(animationGate.modifier)
                .graphicsLayer { alpha = longPressSpeedHintAlpha }
                .playerFeedbackSurface(pillShape, Color.Transparent, source = backdrop)
                .then(if (longPressSpeedLocked) Modifier.clip(pillShape).clickable(onClick = onDismiss) else Modifier),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(
                    horizontal = 8.dp * longPressSpeedHintScale,
                    vertical = 5.dp * longPressSpeedHintScale,
                ),
            ) {
                if (longPressSpeedLocked) {
                    AppIcon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = accentTint,
                        modifier = Modifier.size(13.dp * longPressSpeedHintScale),
                    )
                    Spacer(modifier = Modifier.width(4.dp * longPressSpeedHintScale))
                    AppText(
                        text = stringResource(R.string.w10v_locked),
                        color = Color.White.copy(alpha = 0.9f),
                        fontWeight = FontWeight.Medium,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = MaterialTheme.typography.bodySmall.fontSize * longPressSpeedHintScale,
                        ),
                    )
                } else {
                    arrowAlphas.forEach { alphaState ->
                        val arrowPath = remember { Path() }
                        Canvas(
                            modifier = Modifier.size(10.dp * longPressSpeedHintScale),
                        ) {
                            arrowPath.reset()
                            arrowPath.moveTo(0f, 0f)
                            arrowPath.lineTo(size.width, size.height / 2f)
                            arrowPath.lineTo(0f, size.height)
                            arrowPath.close()
                            drawPath(
                                path = arrowPath,
                                color = Color.White.copy(alpha = alphaState.value),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(5.dp * longPressSpeedHintScale))
                if (playerGlassEnabled) {
                    GlassSpeedNumber(
                        effectiveLongPressSpeed,
                        MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = MaterialTheme.typography.bodySmall.fontSize * longPressSpeedHintScale,
                        ),
                    )
                } else {
                    AppText(
                        text = formatLongPressSpeedLabel(effectiveLongPressSpeed),
                        color = Color.White,
                        fontWeight = FontWeight.Medium,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = MaterialTheme.typography.bodySmall.fontSize * longPressSpeedHintScale,
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.25f),
                                offset = Offset(1f, 1f),
                                blurRadius = 2f,
                            ),
                        ),
                    )
                }
                if (showClose) {
                    AppIconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(36.dp * longPressSpeedHintScale),
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.w10v_close_speed_hint),
                            tint = Color.White,
                            modifier = Modifier.size(14.dp * longPressSpeedHintScale),
                        )
                    }
                }
            }
        }
        }
        LongPressSlideGestureHintCaption(
            eligible = gestureHintEligible,
            activityKey = kotlin.math.round(effectiveLongPressSpeed * 100f).toInt(),
            longPressSpeedLockEnabled = longPressSpeedLockEnabled,
            scale = longPressSpeedHintScale,
            alpha = longPressSpeedHintAlpha,
            reduceMotion = !longPressMotionEnabled,
        )
        LongPressSpeedUnlockHintCaption(
            eligible = shouldShowLongPressSpeedUnlockHint(
                visible = visible,
                longPressSpeedLocked = longPressSpeedLocked,
                isManualSwitchFeedback = false,
            ),
            isLongPressing = isLongPressing,
            hasCloseAction = true,
            scale = longPressSpeedHintScale,
            alpha = longPressSpeedHintAlpha,
            reduceMotion = !longPressMotionEnabled,
        )
        }
    }
}
