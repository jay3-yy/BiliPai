package com.android.purebilibili.feature.settings

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import com.android.purebilibili.MainActivity
import com.android.purebilibili.R
import com.android.purebilibili.core.store.CustomAppIconShortcutAction
import com.android.purebilibili.core.store.getCustomAppIconUpdatedAt
import com.android.purebilibili.core.store.isCustomAppIconShortcutId
import com.android.purebilibili.core.store.resolveCustomAppIconShortcutAction
import com.android.purebilibili.core.store.resolveCustomAppIconShortcutId
import com.android.purebilibili.core.util.Logger

private const val TAG = "CustomAppIconShortcut"

enum class CustomAppIconShortcutOutcome {
    PIN_REQUESTED,
    UPDATED,
    UNSUPPORTED,
    FAILED,
}

fun isCustomAppIconShortcutSupported(context: Context): Boolean {
    val manager = context.getSystemService(ShortcutManager::class.java) ?: return false
    return manager.isRequestPinShortcutSupported
}

private fun buildCustomAppIconShortcutInfo(
    context: Context,
    shortcutId: String,
    layer: Bitmap,
): ShortcutInfo {
    val launchIntent = Intent(context, MainActivity::class.java).apply {
        action = Intent.ACTION_MAIN
        addCategory(Intent.CATEGORY_LAUNCHER)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
    }
    return ShortcutInfo.Builder(context, shortcutId)
        .setShortLabel(context.getString(R.string.app_name))
        .setIcon(Icon.createWithAdaptiveBitmap(layer))
        .setIntent(launchIntent)
        .build()
}

private fun findPinnedCustomIconShortcut(manager: ShortcutManager): ShortcutInfo? =
    runCatching {
        manager.pinnedShortcuts.firstOrNull { isCustomAppIconShortcutId(it.id) }
    }.getOrNull()

private fun requestPinCustomIconShortcut(
    manager: ShortcutManager,
    context: Context,
    layer: Bitmap,
): CustomAppIconShortcutOutcome {
    val shortcutId = resolveCustomAppIconShortcutId(getCustomAppIconUpdatedAt(context))
    val shortcut = buildCustomAppIconShortcutInfo(context, shortcutId, layer)
    return try {
        if (manager.requestPinShortcut(shortcut, null)) {
            CustomAppIconShortcutOutcome.PIN_REQUESTED
        } else {
            CustomAppIconShortcutOutcome.FAILED
        }
    } catch (error: Exception) {
        Logger.w(TAG, "requestPinShortcut failed", error)
        CustomAppIconShortcutOutcome.FAILED
    }
}

/**
 * 把生成的图层发布到桌面：
 * 桌面上已存在自定义图标时原地更新其图标（不重复弹窗），否则请求桌面添加新的自定义图标。
 */
fun applyCustomAppIconShortcut(context: Context, layer: Bitmap): CustomAppIconShortcutOutcome {
    val manager = context.getSystemService(ShortcutManager::class.java)
        ?: return CustomAppIconShortcutOutcome.UNSUPPORTED
    if (!manager.isRequestPinShortcutSupported) {
        return CustomAppIconShortcutOutcome.UNSUPPORTED
    }
    val pinned = findPinnedCustomIconShortcut(manager)
    return when (resolveCustomAppIconShortcutAction(pinned != null)) {
        CustomAppIconShortcutAction.UPDATE_PINNED -> {
            val pinnedShortcut = pinned ?: return requestPinCustomIconShortcut(manager, context, layer)
            val updatedShortcut = buildCustomAppIconShortcutInfo(context, pinnedShortcut.id, layer)
            val updated = runCatching { manager.updateShortcuts(listOf(updatedShortcut)) }
                .onFailure { Logger.w(TAG, "updateShortcuts failed", it) }
                .getOrDefault(false)
            if (updated) {
                CustomAppIconShortcutOutcome.UPDATED
            } else {
                // 原地更新失败时，用同一个快捷方式 ID 重新请求固定，避免桌面上出现重复的自定义图标。
                try {
                    if (manager.requestPinShortcut(updatedShortcut, null)) {
                        CustomAppIconShortcutOutcome.PIN_REQUESTED
                    } else {
                        CustomAppIconShortcutOutcome.FAILED
                    }
                } catch (error: Exception) {
                    Logger.w(TAG, "requestPinShortcut fallback failed", error)
                    CustomAppIconShortcutOutcome.FAILED
                }
            }
        }
        CustomAppIconShortcutAction.REQUEST_PIN -> requestPinCustomIconShortcut(manager, context, layer)
    }
}

/** 用户手动点击“添加到桌面”时始终请求桌面固定一个新的自定义图标。 */
fun requestPinCustomAppIconShortcut(context: Context, layer: Bitmap): CustomAppIconShortcutOutcome {
    val manager = context.getSystemService(ShortcutManager::class.java)
        ?: return CustomAppIconShortcutOutcome.UNSUPPORTED
    if (!manager.isRequestPinShortcutSupported) {
        return CustomAppIconShortcutOutcome.UNSUPPORTED
    }
    return requestPinCustomIconShortcut(manager, context, layer)
}

/** 移除桌面上所有自定义图标快捷方式（禁用后桌面会将其从主屏幕移除）。 */
fun removeCustomAppIconShortcuts(context: Context): Boolean {
    val manager = context.getSystemService(ShortcutManager::class.java) ?: return true
    val shortcutIds = runCatching {
        manager.pinnedShortcuts
            .filter { isCustomAppIconShortcutId(it.id) }
            .map { it.id }
    }.getOrDefault(emptyList())
    if (shortcutIds.isEmpty()) return true
    return runCatching {
        manager.disableShortcuts(
            shortcutIds,
            context.getString(R.string.custom_icon_removed),
        )
    }.onFailure { Logger.w(TAG, "disableShortcuts failed", it) }.isSuccess
}
