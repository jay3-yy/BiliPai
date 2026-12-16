package com.android.purebilibili.navigation3

import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import com.android.purebilibili.core.ui.adaptive.MotionTier
import com.android.purebilibili.core.ui.transition.CardMotionTiming
import com.android.purebilibili.core.ui.transition.BlurRenderEffectCache
import com.android.purebilibili.core.ui.transition.videoCardTransitionSnapshotBlur
import com.android.purebilibili.core.ui.transition.navigationBlurBlend
import com.android.purebilibili.core.ui.transition.resolveQuantizedNavigationBlurBlendFrame
import com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundFrameCache
import com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundPhase
import com.android.purebilibili.core.ui.transition.VideoTransitionAdaptiveInfo
import com.android.purebilibili.core.ui.transition.VIDEO_CARD_TRANSITION_LIGHT_SCRIM_TINT
import com.android.purebilibili.core.ui.transition.resolveVideoCardTransitionBackgroundScrimAlpha
import com.android.purebilibili.core.ui.transition.resolveVideoCardSnapshotBlurRadiusPx
import com.android.purebilibili.navigation3.predictiveback.MiuixVideoCardCoveredShapeCache
import com.android.purebilibili.navigation3.predictiveback.resolveMiuixVideoCardCoveredScale
import com.android.purebilibili.navigation3.predictiveback.resolveMiuixVideoCardCoveredCornerPx
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import com.android.purebilibili.feature.settings.SettingsContainerSource
import top.yukonga.miuix.kmp.nav.runtime.NavChange
import top.yukonga.miuix.kmp.nav.transition.NavMotion
import top.yukonga.miuix.kmp.nav.transition.NavRole
import top.yukonga.miuix.kmp.nav.transition.NavSettlePhase
import top.yukonga.miuix.kmp.nav.transition.NavSettleSpec
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import top.yukonga.miuix.kmp.nav.transition.NavTransitionScope

/** 直播与内容卡片的来源容器过渡，页面始终按最终尺寸布局。 */
internal class SettingsContainerTransition(
    private val source: SettingsContainerSource,
    private val pageColor: () -> Color,
    private val realtimeBlurEnabled: Boolean = false,
    private val blurMotionTierProvider: () -> MotionTier = { MotionTier.Normal },
    private val durationMillis: Int = SETTINGS_CONTAINER_DURATION_MILLIS,
    // 仅直播卡片边界启用首页卡片景深；设置容器保留原有模糊与布局行为。
    private val cardBackgroundEffectsEnabled: Boolean = false,
    private val isLightBackground: () -> Boolean = { pageColor().luminance() > 0.5f },
    private val videoCardMotionEnabled: Boolean = false,
    private val customTiming: CardMotionTiming? = null,
    private val useSharedSnapshotBlur: Boolean = false,
    private val springResponseScale: Float = 1f,
    private val windowCornerRadiiProvider: () -> WindowCornerRadii = { WindowCornerRadii() },
    private val adaptiveInfo: VideoTransitionAdaptiveInfo = VideoTransitionAdaptiveInfo(),
    private val motionConfig: com.android.purebilibili.core.store.CardTransitionMotionConfig =
        com.android.purebilibili.core.store.CardTransitionMotionConfig.Standard,
    private val freeDragEnabled: Boolean = false,
) : NavTransition {
    // 按页面 scope 持有，避免同一转场同时处理来源页与目标页时共享可变 Path。
    private class DrawingResources {
        val clipPath = Path()
        val alphaPaint = Paint()
    }
    private val blurCache = BlurRenderEffectCache()
    private val cardFrameCache = VideoCardTransitionBackgroundFrameCache()
    private val coveredShapeCache = MiuixVideoCardCoveredShapeCache()
    private val freeDragController = SharedContainerFreeDragController()

    private fun NavMotion.withFreeDragPreview(): NavMotion = if (freeDragEnabled) {
        NavMotion(
            commit = if (customTiming?.hasCustomTiming == true) commit else NavSettleSpec.Tween(
                durationMillis = FREE_DRAG_RETURN_MS,
                easing = androidx.compose.animation.core.CubicBezierEasing(0.28f, 0.33f, 0.48f, 1f),
            ),
            cancel = cancel,
            programmatic = programmatic,
            previewFraction = FREE_DRAG_PREVIEW_FRACTION,
        )
    } else this

    private fun cardBackgroundFrame(scope: NavTransitionScope): com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundFrame {
        val depth = scope.relativeDepth.coerceIn(0f, 1f)
        val freeDragPreview = freeDragEnabled && (
            scope.gesture != null ||
                scope.settle?.phase == NavSettlePhase.Cancel ||
                scope.settle?.phase == NavSettlePhase.Commit
            )
        val effectiveBlurProgress = if (freeDragPreview) {
            containerEffectProgress(freeDragBlurProgress(depth), motionConfig.blurRhythm.effectsResponseScale)
        } else {
            containerEffectProgress(depth, motionConfig.blurRhythm.effectsResponseScale)
        }
        return cardFrameCache.resolve(
            progress = depth,
            blurProgress = effectiveBlurProgress,
            maskProgress = containerEffectProgress(depth, motionConfig.blurRhythm.maskResponseScale),
            phase = when {
                scope.relativeDepth >= 1f -> VideoCardTransitionBackgroundPhase.HELD
                scope.change == NavChange.Pop || scope.change is NavChange.MultiPop || scope.gesture != null ->
                    VideoCardTransitionBackgroundPhase.RETURNING
                else -> VideoCardTransitionBackgroundPhase.OPENING
            },
            motionTier = blurMotionTierProvider(),
            isLightBackground = isLightBackground(),
            isGestureRestoreInProgress = scope.settle?.phase == NavSettlePhase.Cancel,
            density = scope.density.density,
            deviceCornerRadiusPx = 0f,
            scaleReduction = 0f, // 整页只在导航图层缩放一次。
        )
    }
    override val handlesOwnClipping = true
    override val preparesEnterFrame = !videoCardMotionEnabled
    override val retainsSpringOvershoot = !videoCardMotionEnabled && customTiming == null
    private val scaledCommitStiffness = resolveScaledContainerSpringStiffness(500f, springResponseScale)
    private val scaledCancelStiffness = resolveScaledContainerSpringStiffness(700f, springResponseScale)
    private val enterMotion = (customTiming?.let { sharedCardMotion(it, false) } ?: NavMotion(
        programmatic = NavSettleSpec.Tween(durationMillis, LinearEasing),
        commit = NavSettleSpec.Spring(dampingRatio = 0.88f, stiffness = scaledCommitStiffness, clampOvershoot = false),
        cancel = NavSettleSpec.Spring(dampingRatio = 1f, stiffness = scaledCancelStiffness),
    )).withFreeDragPreview()
    private val returnMotion = (customTiming?.let { sharedCardMotion(it, true) } ?: NavMotion(
        // 点按返回临界阻尼单段平滑落位；预测返回甩手由单弹簧自然承接初速度并做极轻微过冲收敛。
        programmatic = NavSettleSpec.Spring(
            dampingRatio = 1f,
            stiffness = resolveScaledContainerSpringStiffness(
                500f * (300f / durationMillis.coerceAtLeast(1)).let { it * it },
                springResponseScale,
            ),
            visibilityThreshold = 0.0001f,
        ),
        commit = containerReturnSpringSpec(scaledCommitStiffness).let {
            NavSettleSpec.Spring(it.dampingRatio, it.stiffness, clampOvershoot = false, visibilityThreshold = 0.0001f)
        },
        cancel = NavSettleSpec.Spring(dampingRatio = 1f, stiffness = scaledCancelStiffness),
    )).withFreeDragPreview()

    private val videoMotionSpec = com.android.purebilibili.core.ui.transition
        .resolveVideoHeroMotionSpec(
            baseDurationMillis = durationMillis,
            adaptiveInfo = adaptiveInfo,
            motionConfig = motionConfig,
        )
        .let { base ->
            // 保留用户在 durationMillis 中设置的过渡速度倍率，同时叠加大屏行程微调。
            val deviceBaseScale = com.android.purebilibili.core.ui.transition
                .resolveVideoCardMorphResponseScale(adaptiveInfo = adaptiveInfo)
                .coerceAtLeast(0.01f)
            val travelFactor = (springResponseScale / deviceBaseScale).coerceIn(0.85f, 1.25f)
            base.copy(
                springResponseScale = (base.springResponseScale * travelFactor).coerceIn(0.65f, 2.20f),
            )
        }
    private val videoEnterMotion = com.android.purebilibili.navigation3.predictiveback.resolveVideoHeroNavMotion(
        videoMotionSpec, returning = false,
    ).withFreeDragPreview()
    private val videoReturnMotion = com.android.purebilibili.navigation3.predictiveback.resolveVideoHeroNavMotion(
        videoMotionSpec, returning = true,
    ).withFreeDragPreview()

    override val motion: NavMotion get() = if (videoCardMotionEnabled) {
        if (source.hasOpened) videoReturnMotion else videoEnterMotion
    } else if (source.hasOpened) returnMotion else enterMotion

    override fun scrimFraction(scope: NavTransitionScope): Float = 0f

    override fun Modifier.transformEntry(scope: NavTransitionScope): Modifier {
        val drawing = DrawingResources()
        val returnInFlight = {
            (scope.role == NavRole.Outgoing && scope.isRunning) ||
                (freeDragEnabled && freeDragController.hidesSourceCard(scope.gesture, scope.settle))
        }
        return this
            .then(if (cardBackgroundEffectsEnabled) Modifier.graphicsLayer {
                // 与首页视频卡片共用后退缩放与圆角，只变换被覆盖页，前景容器不叠加景深。
                val covered = scope.role == NavRole.Covered || scope.relativeDepth > 0f
                val depth = if (covered) scope.relativeDepth.coerceIn(0f, 1f) else 0f
                val reduced = blurMotionTierProvider() == MotionTier.Reduced
                val coveredScale = resolveMiuixVideoCardCoveredScale(depth, reduced)
                scaleX = coveredScale
                scaleY = coveredScale
                transformOrigin = TransformOrigin.Center
                clip = coveredScale < 1f
                shape = coveredShapeCache.resolve(resolveMiuixVideoCardCoveredCornerPx(
                    depth, reduced, scope.density.density,
                ))
                renderEffect = if (covered && realtimeBlurEnabled && !useSharedSnapshotBlur) {
                    blurCache.resolve(cardBackgroundFrame(scope).blurRadiusPx)
                } else null
            } else if (realtimeBlurEnabled) Modifier.navigationBlurBlend(freezeOpaqueSource = true) {
                // 只模糊被覆盖的来源页；当前页文字与容器轮廓保持清晰。
                // 进度在图层读取，进入、返回与取消共用导航时钟，不录制静态背景。
                val progress = resolveSettingsContainerBlurProgress(scope.relativeDepth)
                resolveQuantizedNavigationBlurBlendFrame(
                    progress = progress,
                    density = scope.density.density,
                    motionTier = blurMotionTierProvider(),
                    isLightBackground = pageColor().luminance() > 0.5f,
                )
            } else Modifier)
            .drawWithContent {
                // 逐帧深度只在绘制阶段读取，避免整个直播 entry 跟随导航进度重组。
                if (scope.relativeDepth < 0f) source.returnInFlight = returnInFlight
                // 来源页景深在外层图层统一处理，前景展开仍只由自己的容器几何负责。
                if (scope.role == NavRole.Covered || scope.relativeDepth > 0f) {
                    drawContent()
                    if (cardBackgroundEffectsEnabled) {
                        val background = cardBackgroundFrame(scope)
                        val effectiveScrimAlpha = if (realtimeBlurEnabled) {
                            background.scrimAlpha
                        } else {
                            resolveVideoCardTransitionBackgroundScrimAlpha(
                                depthProgress = containerEffectProgress(scope.relativeDepth, motionConfig.blurRhythm.maskResponseScale),
                                phase = when {
                                    scope.relativeDepth >= 1f -> VideoCardTransitionBackgroundPhase.HELD
                                    scope.change == NavChange.Pop || scope.change is NavChange.MultiPop || scope.gesture != null ->
                                        VideoCardTransitionBackgroundPhase.RETURNING
                                    else -> VideoCardTransitionBackgroundPhase.OPENING
                                },
                                motionTier = blurMotionTierProvider(),
                                isLightBackground = isLightBackground(),
                                realtimeBlurEnabled = false,
                            )
                        }
                        if (effectiveScrimAlpha > 0f) {
                            drawRect((if (isLightBackground()) VIDEO_CARD_TRANSITION_LIGHT_SCRIM_TINT else Color.Black)
                                .copy(alpha = effectiveScrimAlpha))
                        }
                    }
                    return@drawWithContent
                }
                if (scope.relativeDepth == 0f) {
                    freeDragController.reset()
                    source.hasOpened = true
                    drawContent()
                    return@drawWithContent
                }
                val destination = Rect(Offset.Zero, size)
                val expectedSourceScale = if (cardBackgroundEffectsEnabled) resolveMiuixVideoCardCoveredScale(
                    (1f + scope.relativeDepth).coerceIn(0f, 1f),
                    reducedMotion = blurMotionTierProvider() == MotionTier.Reduced,
                ) else 1f
                val freeDragSessionActive = freeDragEnabled && source.hasOpened &&
                    (scope.gesture != null || freeDragController.isActive)
                val hasUsableSource = source.isUsable(scope.layoutSize, expectedSourceScale) || (
                    freeDragSessionActive &&
                        scope.layoutSize == source.hostSize &&
                        source.bounds.width > 1f &&
                        source.bounds.height > 1f
                    )
                if (!hasUsableSource) {
                    freeDragController.reset()
                    // 窗口变化或来源已卸载时只淡化，不能收回旧窗口中的错误位置。
                    val alpha = (1f + scope.relativeDepth).coerceIn(0f, 1f)
                    drawContext.canvas.saveLayer(destination, drawing.alphaPaint.apply { this.alpha = alpha })
                    drawContent()
                    drawContext.canvas.restore()
                    return@drawWithContent
                }
                val openFraction = (1f + scope.relativeDepth).coerceIn(0f, 1f)
                val freeDragSample = if (freeDragEnabled && source.hasOpened) {
                    freeDragController.sample(
                        gesture = scope.gesture,
                        settle = scope.settle,
                        openFraction = openFraction,
                        sourceRect = source.bounds,
                        hostWidthPx = size.width,
                        hostHeightPx = size.height,
                        scaleDestinationToWidth = true,
                        freeDragEnabled = true,
                        isVideoMediaCard = true,
                        hasOpened = source.hasOpened,
                        reducedMotion = blurMotionTierProvider() == MotionTier.Reduced,
                        durationScale = 1f,
                        frameNanos = System.nanoTime(),
                    )
                } else {
                    freeDragController.reset()
                    null
                }
                val frame = if (freeDragSample != null) {
                    val g = freeDragSample.geometry
                    SettingsContainerFrame(
                        bounds = Rect(
                            left = g.translationX,
                            top = g.translationY,
                            right = g.translationX + size.width * g.outerScaleX,
                            bottom = g.translationY + size.height * g.outerScaleY,
                        ),
                        contentAlpha = freeDragSample.contentOpen,
                        cornerFraction = freeDragSample.cornerProgress,
                    )
                } else {
                    resolveSettingsContainerFrame(
                        source = source.bounds,
                        destination = destination,
                        scope = scope,
                        hasOpened = source.hasOpened,
                        videoCardMotionEnabled = videoCardMotionEnabled,
                        driverEased = customTiming != null,
                    )
                }
                // 头像入口按自身尺寸提前交接，不能沿用设置行的整页内容放大。
                // 两种材质共用此入口；直播封面卡片与设置容器保留原有时机和缩放。
                val avatarFrame = if (source.avatarSource && freeDragSample == null) {
                    resolveLiveAvatarContainerContentFrame(frame.bounds.width / source.bounds.width)
                } else null
                val contentAlpha = avatarFrame?.contentAlpha ?: frame.contentAlpha
                val sourceAlpha = avatarFrame?.sourceAlpha ?: (1f - frame.contentAlpha)
                val sourceScale = avatarFrame?.sourceScale ?: (frame.bounds.width / source.bounds.width)
                val contentScale = if (freeDragSample != null) {
                    (frame.bounds.width / size.width.coerceAtLeast(1f)).coerceAtLeast(0.01f)
                } else 1f
                val corners = resolveSettingsContainerCornerRadii(
                    sourceTopRadius = source.topRadius,
                    sourceBottomRadius = source.bottomRadius,
                    destinationCorners = windowCornerRadiiProvider(),
                    cornerFraction = frame.cornerFraction,
                    boundsWidth = frame.bounds.width,
                    boundsHeight = frame.bounds.height,
                )
                val path = drawing.clipPath.apply {
                    rewind()
                    addRoundRect(
                        RoundRect(
                            rect = frame.bounds,
                            topLeft = CornerRadius(corners.topLeft),
                            topRight = CornerRadius(corners.topRight),
                            bottomRight = CornerRadius(corners.bottomRight),
                            bottomLeft = CornerRadius(corners.bottomLeft),
                        ),
                    )
                }
                val rotationDegrees = freeDragSample?.rotationZ ?: 0f
                val needsRotation = kotlin.math.abs(rotationDegrees) > 0.01f
                if (needsRotation) {
                    drawContext.canvas.save()
                    drawContext.transform.rotate(rotationDegrees, pivot = frame.bounds.center)
                }
                clipPath(path) {
                    drawRect(lerp(source.color, pageColor(), contentAlpha), frame.bounds.topLeft, frame.bounds.size)
                    // 源行与目标页共用一个透明度时钟；直接驱动 GraphicsLayer.alpha 避免额外 saveLayer 离屏分配。
                    if (sourceAlpha > 0f) {
                        val previousSourceAlpha = source.layer.alpha
                        source.layer.alpha = sourceAlpha
                        translate(frame.bounds.left, frame.bounds.top) {
                            scale(sourceScale, sourceScale, pivot = Offset.Zero) { drawLayer(source.layer) }
                        }
                        source.layer.alpha = previousSourceAlpha
                    }
                    if (contentAlpha > 0f) {
                        // 两种材质及模糊开关共用：仅淡入淡出需要整组 alpha 离屏合成，
                        // 且仅按当前裁切容器 frame.bounds 分配离屏层，避免小卡阶段分配整屏纹理。
                        val needsContentLayer = contentAlpha < 1f
                        if (needsContentLayer) {
                            drawContext.canvas.saveLayer(frame.bounds, drawing.alphaPaint.apply { alpha = contentAlpha })
                        }
                        // 页面按原始大小渲染，容器边界移动而不是反复测量页面；自由拖拽时按容器宽度等比缩放。
                        translate(frame.bounds.left, frame.bounds.top) {
                            if (contentScale != 1f) {
                                scale(contentScale, contentScale, pivot = Offset.Zero) {
                                    this@drawWithContent.drawContent()
                                }
                            } else {
                                this@drawWithContent.drawContent()
                            }
                        }
                        if (needsContentLayer) drawContext.canvas.restore()
                    }
                }
                if (needsRotation) {
                    drawContext.canvas.restore()
                }
                // 昵称与直播标记位于圆形主容器之外，在同一飞行层按主容器几何移动，避免被圆形裁掉。
                val companionAlpha = sourceAlpha
                if (companionAlpha > 0f && source.companions.isNotEmpty()) {
                    val factor = sourceScale
                    for (i in source.companions.indices) {
                        val companion = source.companions[i]
                        val offset = frame.bounds.topLeft + (companion.bounds.topLeft - source.bounds.topLeft) * factor
                        val previousCompanionAlpha = companion.layer.alpha
                        companion.layer.alpha = companionAlpha
                        translate(offset.x, offset.y) {
                            scale(factor, factor, pivot = Offset.Zero) { drawLayer(companion.layer) }
                        }
                        companion.layer.alpha = previousCompanionAlpha
                    }
                }
            }
            .then(if (useSharedSnapshotBlur) Modifier.videoCardTransitionSnapshotBlur(
                frameProvider = {
                    if (cardBackgroundEffectsEnabled && realtimeBlurEnabled &&
                        (scope.role == NavRole.Covered || scope.relativeDepth > 0f)
                    ) cardBackgroundFrame(scope) else null
                },
                refreshSourceProvider = { source.hasOpened && scope.relativeDepth < 1f },
                maxBlurRadiusPxProvider = { d ->
                    resolveVideoCardSnapshotBlurRadiusPx(blurMotionTierProvider(), d, motionConfig.blurRhythm.blurRadiusScale)
                },
            ) else Modifier)
            // 三种材质共用绘制隔离：转场只重放内容指令；子内容失效时仍正常更新。
            // 使用默认合成策略，不强制整页离屏纹理，也不冻结视频或网页。
            .graphicsLayer()
    }
}
