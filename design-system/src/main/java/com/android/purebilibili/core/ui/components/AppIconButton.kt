package com.android.purebilibili.core.ui.components

import com.android.purebilibili.core.ui.liquidglass.primitives.withGlassCorners
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.renderer.material3.AppMaterial3IconButton
import com.android.purebilibili.core.ui.renderer.miuix.AppMiuixIconButton
import com.android.purebilibili.core.ui.transition.AppBackCapsuleLabelChip
import com.android.purebilibili.core.ui.transition.LocalNavBackButtonAnchorRegistry
import com.android.purebilibili.core.ui.transition.LocalNavBackButtonAutoLabel
import com.android.purebilibili.core.ui.transition.navBackButtonTransitionAnchor

@Immutable
data class AppIconButtonColors(
    val containerColor: Color = Color.Unspecified,
    val contentColor: Color = Color.Unspecified,
    val disabledContainerColor: Color = Color.Unspecified,
    val disabledContentColor: Color = Color.Unspecified,
)

object AppIconButtonDefaults {
    fun colors(
        containerColor: Color = Color.Unspecified,
        contentColor: Color = Color.Unspecified,
        disabledContainerColor: Color = Color.Unspecified,
        disabledContentColor: Color = Color.Unspecified,
    ): AppIconButtonColors = AppIconButtonColors(
        containerColor = containerColor,
        contentColor = contentColor,
        disabledContainerColor = disabledContainerColor,
        disabledContentColor = disabledContentColor,
    )
}

internal enum class AppIconButtonVariant {
    Standard,
    Filled,
}

@Composable
fun AppIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: AppIconButtonColors? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit,
) = AppIconButtonImpl(
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    colors = colors,
    interactionSource = interactionSource,
    variant = AppIconButtonVariant.Standard,
    content = content,
)

@Composable
fun AppFilledIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: AppIconButtonColors? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit,
) = AppIconButtonImpl(
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    colors = colors,
    interactionSource = interactionSource,
    variant = AppIconButtonVariant.Filled,
    content = content,
)

@Composable
private fun AppIconButtonImpl(
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    colors: AppIconButtonColors?,
    interactionSource: MutableInteractionSource?,
    variant: AppIconButtonVariant,
    content: @Composable () -> Unit,
): Unit = AppExactTouchTargets {
    val feedbackClick = appActionWithFeedback(onClick)
    val decorator = LocalAppTopBarIconDecorator.current.takeIf {
        LocalAppTopBarIconDecorationEnabled.current
    }
    val autoBackLabel = LocalNavBackButtonAutoLabel.current?.takeIf { label ->
        if (!LocalAppTopBarNavBackAutoCapsuleActive.current || variant != AppIconButtonVariant.Standard || label.text.isBlank()) {
            return@takeIf false
        }
        val registry = LocalNavBackButtonAnchorRegistry.current
        registry == null || registry.hostView == null || registry.hostView === LocalView.current
    }
    if (autoBackLabel != null) {
        val baseContentColor = LocalContentColor.current
        val contentColor = if (enabled) {
            colors?.contentColor?.takeIf { it != Color.Unspecified } ?: baseContentColor
        } else {
            colors?.disabledContentColor?.takeIf { it != Color.Unspecified }
                ?: baseContentColor.copy(alpha = 0.38f)
        }
        val resolvedInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
        val anchorModifier = modifier.navBackButtonTransitionAnchor(
            autoSlot = false,
            isCloseIcon = false,
            label = autoBackLabel,
        )
        val capsuleBody: @Composable (Modifier) -> Unit = { shellModifier ->
            val glassSurfaceProvided = LocalAppIconButtonGlassSurfaceProvided.current
            val capsuleShape = CircleShape.withGlassCorners(LocalAppThemeConfig.current.liquidGlassEnabled)
            val explicitContainer = if (enabled) {
                colors?.containerColor?.takeIf { it != Color.Unspecified }
            } else {
                colors?.disabledContainerColor?.takeIf { it != Color.Unspecified }
            }
            val fallbackBackground = when {
                explicitContainer != null -> explicitContainer
                glassSurfaceProvided || !LocalAppThemeConfig.current.liquidGlassEnabled -> Color.Transparent
                else -> AppSurfaceTokens.surfaceContainer().copy(alpha = 0.72f)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = shellModifier
                    .height(AppChromeSizeTokens.TopBarIconVisualSize)
                    .defaultMinSize(minWidth = AppChromeSizeTokens.TopBarIconVisualSize)
                    .clip(capsuleShape)
                    .then(
                        if (fallbackBackground != Color.Transparent) {
                            Modifier.background(fallbackBackground, capsuleShape)
                        } else Modifier
                    )
                    .clickable(
                        interactionSource = resolvedInteractionSource,
                        indication = LocalIndication.current,
                        enabled = enabled,
                        role = Role.Button,
                        onClick = feedbackClick,
                    )
                    .padding(start = 10.dp, end = if (autoBackLabel.isNumericBadge) 10.dp else 13.dp),
            ) {
                CompositionLocalProvider(LocalContentColor provides contentColor) {
                    Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                        content()
                    }
                    AppBackCapsuleLabelChip(
                        label = autoBackLabel,
                        contentColor = contentColor,
                    )
                }
            }
        }
        CompositionLocalProvider(
            LocalAppTopBarIconDecorationEnabled provides false,
            LocalAppTopBarNavBackAutoCapsuleActive provides false,
        ) {
            if (decorator != null) {
                decorator.RenderCapsule(anchorModifier, enabled = enabled, content = capsuleBody)
            } else {
                capsuleBody(anchorModifier)
            }
        }
        return@AppExactTouchTargets
    }
    if (decorator != null) {
        CompositionLocalProvider(
            LocalAppTopBarIconDecorationEnabled provides false,
            LocalAppTopBarNavBackAutoCapsuleActive provides false,
        ) {
            decorator.Render(modifier, enabled) { innerModifier ->
                AppIconButtonImpl(onClick, innerModifier, enabled, colors, interactionSource, variant, content)
            }
        }
        return@AppExactTouchTargets
    }
    // 开启液态玻璃时 MD3 与 Miuix 共用统一弹性反馈；关闭玻璃时 MD3 保留原生涟漪与固定形状。
    val glassDecision = com.android.purebilibili.core.ui.liquidglass.policy.currentLiquidGlassDecision(
        scene = com.android.purebilibili.core.ui.AppLiquidGlassScene.OTHER_COMPONENTS,
    )
    val elasticFeedbackEnabled = enabled &&
        glassDecision.motionEnabled &&
        (glassDecision.useGlassSurface || LocalAppIconButtonGlassSurfaceProvided.current)
    val glassHighlightShape = androidx.compose.foundation.shape.RoundedCornerShape(
        com.android.purebilibili.core.ui.AppChromeSizeTokens.MiuixNativeCompactCornerRadiusDp.dp,
    ).withGlassCorners(glassDecision.useGlassSurface ||
        (LocalAppIconButtonGlassSurfaceProvided.current && LocalAppThemeConfig.current.liquidGlassEnabled))
    ProvideAppElasticFeedback(enabled = elasticFeedbackEnabled) {
        when (LocalAppUiStyle.current) {
            AppUiStyle.MATERIAL3 -> AppMaterial3IconButton(
                onClick = feedbackClick,
                modifier = if (glassDecision.useGlassSurface && !LocalAppIconButtonGlassSurfaceProvided.current) {
                    modifier.appElasticPress(
                        enabled = elasticFeedbackEnabled,
                        highlightShape = glassHighlightShape,
                    )
                } else {
                    modifier
                },
                enabled = enabled,
                colors = colors,
                interactionSource = interactionSource,
                variant = variant,
                content = content,
            )
            AppUiStyle.MIUIX -> AppMiuixIconButton(
                onClick = feedbackClick,
                modifier = modifier.appElasticPress(
                    enabled = elasticFeedbackEnabled,
                    highlightShape = glassHighlightShape,
                ),
                enabled = enabled,
                colors = colors,
                interactionSource = interactionSource,
                variant = variant,
                content = content,
            )
        }
    }
}
