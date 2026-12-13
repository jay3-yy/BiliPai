package com.android.purebilibili.core.ui.liquidglass.backdrop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import com.android.purebilibili.core.ui.blur.AppGlassContainerContent
import com.android.purebilibili.core.ui.blur.LocalAppGlassContainer
import top.yukonga.miuix.kmp.blur.Backdrop

/**
 * 玻璃嵌套角色契约：
 * - [SHELL]：外层玻璃壳，拥有完整模糊与背景采样；
 * - [SUB_SURFACE]：嵌套在玻璃壳内的次级静态面板，继承已处理材质不重复磨砂/折射；
 * - [ACTIVE_LENS]：移动指示器、滑块拇指等独立交互透镜，可在壳内执行局部折射。
 */
enum class GlassNestingRole {
    SHELL,
    SUB_SURFACE,
    ACTIVE_LENS,
}

@Immutable
data class GlassNestingState(
    val backdrop: Backdrop?,
    val ownsDeformation: Boolean,
    val role: GlassNestingRole,
)

val LocalGlassNestingState = compositionLocalOf<GlassNestingState?> { null }

/**
 * 建立玻璃嵌套边界，并同步桥接旧版 [LocalAppGlassContainer]，保证迁移期间新旧组件互通。
 * 独立窗口（Dialog / Popup）根部传 `reset = true` 清除底层窗口的边界。
 */
@Composable
fun ProvideGlassNestingBoundary(
    enabled: Boolean,
    backdrop: Backdrop?,
    ownsDeformation: Boolean,
    role: GlassNestingRole = GlassNestingRole.SHELL,
    resetParent: Boolean = false,
    content: @Composable () -> Unit,
) {
    if (resetParent) {
        CompositionLocalProvider(
            LocalGlassNestingState provides null,
            LocalAppGlassContainer provides null,
        ) {
            if (!enabled) {
                content()
            } else {
                val state = remember(backdrop, ownsDeformation, role) {
                    GlassNestingState(backdrop, ownsDeformation, role)
                }
                AppGlassContainerContent(
                    enabled = true,
                    backdrop = backdrop,
                    ownsDeformation = ownsDeformation,
                    materialEnabled = true,
                ) {
                    CompositionLocalProvider(LocalGlassNestingState provides state, content = content)
                }
            }
        }
        return
    }

    if (!enabled) {
        content()
        return
    }
    val parent = LocalGlassNestingState.current
    val legacyParent = LocalAppGlassContainer.current
    val effectiveBackdrop = backdrop ?: parent?.backdrop ?: legacyParent?.backdrop
    val inheritedDeformation = ownsDeformation ||
        parent?.ownsDeformation == true ||
        legacyParent?.ownsDeformation == true
    val state = remember(effectiveBackdrop, inheritedDeformation, role) {
        GlassNestingState(effectiveBackdrop, inheritedDeformation, role)
    }
    AppGlassContainerContent(
        enabled = true,
        backdrop = effectiveBackdrop,
        ownsDeformation = inheritedDeformation,
        materialEnabled = true,
    ) {
        CompositionLocalProvider(LocalGlassNestingState provides state, content = content)
    }
}
