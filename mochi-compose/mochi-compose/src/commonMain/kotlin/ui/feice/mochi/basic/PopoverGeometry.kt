// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.math.max
import kotlin.math.min

/** 弹出层最终摆在哪：[upward] = 放不下，翻到锚点上面 */
internal data class PopoverPlacement(val rect: Rect, val upward: Boolean)

/**
 * 按内容尺寸计算菜单和弹出层的位置：
 * - 默认在锚点下面隔 [gap]；下面放不下、上面更宽裕时翻到上面
 * - [cover] 时从锚点所在位置铺开（iOS 26 按钮「长成」面板），不留间距
 * - 高度最多到状态栏 / 导航栏内侧 [margin]；横向按 [align] 对齐锚点，再夹在屏幕边距里
 */
internal fun popoverPlacement(
    anchor: Rect,
    container: Size,
    width: Float,
    contentHeight: Float,
    gap: Float,
    margin: Float,
    safeTop: Float,
    safeBottom: Float,
    cover: Boolean,
    align: MochiAlign,
    rtl: Boolean = false,
    minHeight: Float = 0f,
): PopoverPlacement {
    val side = margin.coerceAtMost(((container.width - 1f) / 2f).coerceAtLeast(0f))
    val w = min(width, (container.width - side * 2f).coerceAtLeast(1f))
    val available = (container.height - safeTop - safeBottom).coerceAtLeast(1f)
    val edge = margin.coerceAtMost((available - 1f) / 2f)
    val ceil = safeTop + edge
    val floor = safeTop + available - edge
    val below = if (cover) floor - anchor.top else floor - anchor.bottom - gap
    val above = if (cover) anchor.bottom - ceil else anchor.top - gap - ceil
    val upward = below < contentHeight && above > below
    // 键盘弹起或锚点已滚出可见区时，优先让面板留在安全区内，必要时覆盖锚点。
    val room = if (upward) above else below
    val h = minOf(contentHeight, max(room, minHeight), floor - ceil)
    val effectiveAlign = when {
        !rtl -> align
        align == MochiAlign.Start -> MochiAlign.End
        align == MochiAlign.End -> MochiAlign.Start
        else -> MochiAlign.Center
    }
    var left = when (effectiveAlign) {
        MochiAlign.Start -> anchor.left
        MochiAlign.Center -> anchor.center.x - w / 2f
        MochiAlign.End -> anchor.right - w
    }
    left = left.coerceIn(side, max(side, container.width - side - w))
    val top = when {
        cover && upward -> anchor.bottom - h
        cover -> anchor.top
        upward -> anchor.top - gap - h
        else -> anchor.bottom + gap
    }.coerceIn(ceil, max(ceil, floor - h))
    return PopoverPlacement(Rect(left, top, left + w, top + h), upward)
}

/** 小尖角的横向位置：对准锚点中心，但不进面板圆角 */
internal fun popoverArrowX(anchor: Rect, panel: Rect, cornerRadius: Float, arrowHalfWidth: Float): Float {
    val lo = panel.left + cornerRadius + arrowHalfWidth
    val hi = panel.right - cornerRadius - arrowHalfWidth
    return if (lo > hi) panel.center.x else anchor.center.x.coerceIn(lo, hi)
}
