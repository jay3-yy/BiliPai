package com.android.purebilibili.core.ui.components

/**
 * 同窗玻璃菜单的锚点是否可以用于定位。
 *
 * 调用方用三种方式表达落点，都必须被接受：
 * 1. 完整矩形：触发控件的实际边界（视频卡片「更多」、设置项等）。
 * 2. **线锚点**：只给定一个方向上的位置，另一个方向退化为零宽或零高的直线。
 *    例如搜索联想框只声明「输入框下沿所在的那条水平线」，底栏联想只声明
 *    「胶囊上沿减去弹出高度的那条水平线」，宿主用 `anchor.top` / `anchor.right` 定位。
 * 3. **点锚点**：横竖都退化成一个点，仍携带真实屏幕位置。
 *    例如直播横屏互动浮窗把面板放在右上安全边距。
 *
 * 因此不能用 `Rect.isEmpty`（`left >= right || top >= bottom`）判断锚点是否可用：
 * 它会把合法的线锚点与点锚点一并判空，菜单请求随后被宿主当成「没有锚点」丢弃，
 * 表现就是「声称接管但整块弹窗不绘制」。只有**完全退化且落在原点**的占位矩形
 * （`Rect.Zero` 之类的未测量值）才代表锚点缺失。
 *
 * 拆成纯函数便于在无 Compose 环境的单测中固定这条约定。
 */
internal fun isUsableAppGlassMenuAnchor(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
): Boolean {
    // NaN/Infinity 来自尚未布局或已回收的坐标，不能用于定位。
    if (!left.isFinite() || !top.isFinite() || !right.isFinite() || !bottom.isFinite()) return false
    // 左右/上下颠倒说明数据已经失效，交给调用点走各自的兜底路径。
    if (right < left || bottom < top) return false
    val hasExtent = right - left > 0f || bottom - top > 0f
    // 零尺寸但位置有效（线锚点、点锚点）依旧是合法输入。
    return hasExtent || left != 0f || top != 0f
}