package com.android.purebilibili.core.store

/** 桌面快捷方式图标图层边长（自适应图标 108dp @ xxxhdpi = 432px）。 */
const val CUSTOM_APP_ICON_LAYER_SIZE_PX = 432

/** 解码相册原图时的最大边长：足够生成 432px 图层，同时避免超大照片 OOM。 */
const val CUSTOM_APP_ICON_DECODE_MAX_SIDE_PX = 1080

const val CUSTOM_APP_ICON_SHORTCUT_ID_PREFIX = "bilipai_custom_icon_"

/** 正方形裁切区域（源图像素坐标）。 */
data class CustomAppIconCrop(val left: Int, val top: Int, val size: Int)

/** 自适应图标仅中央 72/108 区域可见，外层 18/108 是供启动器视差使用的出血区。 */
internal fun resolveCustomAppIconVisibleInsetPx(layerSizePx: Int): Int =
    if (layerSizePx <= 0) 0 else layerSizePx / 6

internal fun resolveCustomAppIconVisibleSizePx(layerSizePx: Int): Int =
    (layerSizePx - resolveCustomAppIconVisibleInsetPx(layerSizePx) * 2).coerceAtLeast(0)

/** 居中裁出最大正方形，保证自定义图标不变形。 */
fun resolveCustomAppIconCenterCrop(sourceWidth: Int, sourceHeight: Int): CustomAppIconCrop? {
    if (sourceWidth <= 0 || sourceHeight <= 0) return null
    val size = minOf(sourceWidth, sourceHeight)
    return CustomAppIconCrop(
        left = (sourceWidth - size) / 2,
        top = (sourceHeight - size) / 2,
        size = size,
    )
}

/** BitmapFactory.inSampleSize 只接受 2 的幂；1 表示无需下采样。 */
fun resolveCustomAppIconDecodeSampleSize(
    width: Int,
    height: Int,
    maxSidePx: Int = CUSTOM_APP_ICON_DECODE_MAX_SIDE_PX,
): Int {
    if (width <= 0 || height <= 0 || maxSidePx <= 0) return 1
    val maxSide = maxOf(width, height)
    if (maxSide <= maxSidePx) return 1
    var sample = 1
    while (maxSide / (sample * 2) >= maxSidePx) {
        sample *= 2
    }
    return sample
}

fun resolveCustomAppIconShortcutId(updatedAtMs: Long): String =
    "$CUSTOM_APP_ICON_SHORTCUT_ID_PREFIX${updatedAtMs.coerceAtLeast(0L)}"

fun isCustomAppIconShortcutId(shortcutId: String?): Boolean =
    shortcutId?.startsWith(CUSTOM_APP_ICON_SHORTCUT_ID_PREFIX) == true

enum class CustomAppIconShortcutAction {
    UPDATE_PINNED,
    REQUEST_PIN,
}

/** 已存在固定在桌面的自定义图标时原地更新；否则请求桌面添加新图标。 */
fun resolveCustomAppIconShortcutAction(hasPinnedCustomIconShortcut: Boolean): CustomAppIconShortcutAction =
    if (hasPinnedCustomIconShortcut) {
        CustomAppIconShortcutAction.UPDATE_PINNED
    } else {
        CustomAppIconShortcutAction.REQUEST_PIN
    }
