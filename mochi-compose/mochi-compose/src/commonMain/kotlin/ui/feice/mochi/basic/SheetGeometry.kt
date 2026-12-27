// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.ui.unit.Density
import kotlin.math.roundToInt
import ui.feice.mochi.navigation.MochiScreenCorners
import ui.feice.mochi.theme.MochiDefaults

/** 先扣掉两侧安全区，再给玻璃、正文和手势共用同一段宽度。 */
internal fun Density.sheetWidth(available: Int): Int {
    if (available < MochiDefaults.MediumWidth.roundToPx()) return available
    return minOf(MochiDefaults.ContentMaxWidth.roundToPx(), available - 2 * MochiDefaults.PageHorizontalPadding.roundToPx())
}

/** 面板表面拥有真实可见高度：上拉超过最高停靠点时也必须一直铺到屏幕底边。 */
internal data class SheetFrame(val x: Int, val y: Int, val width: Int, val height: Int)

/** 平板居中模态面板的静止几何边框（水平与垂直安全区内居中，四边留白）。 */
internal fun centeredSheetFrame(
    windowWidth: Int,
    windowHeight: Int,
    maxWidth: Int,
    maxHeight: Int,
    margin: Int,
    statusTop: Int,
    navigationBottom: Int,
): SheetFrame {
    if (windowWidth <= 0 || windowHeight <= 0) return SheetFrame(0, 0, 0, 0)
    val availW = (windowWidth - margin * 2).coerceAtLeast(0)
    val panelW = minOf(maxWidth.coerceAtLeast(0), availW)
    val topSafe = maxOf(margin, statusTop)
    val bottomSafe = maxOf(margin, navigationBottom)
    val availH = (windowHeight - topSafe - bottomSafe).coerceAtLeast(0)
    val panelH = minOf(maxHeight.coerceAtLeast(0), availH)
    val x = ((windowWidth - panelW) / 2).coerceAtLeast(0)
    val y = topSafe + ((availH - panelH) / 2).coerceAtLeast(0)
    return SheetFrame(x, y, panelW, panelH)
}

/** 键盘在逻辑视口内的高度。首次测量前不根据未知的宿主高度预留空间。 */
internal fun viewportImeInset(ime: Int, hostHeight: Int, viewportBottom: Int): Int {
    if (ime <= 0 || hostHeight <= 0) return 0
    return (ime - (hostHeight - viewportBottom).coerceAtLeast(0)).coerceAtLeast(0)
}

/** 居中模态面板在软键盘弹出时的上移量（px）：仅在键盘顶边越过面板底边时上推，最高停在顶部安全边。 */
internal fun centeredSheetKeyboardLift(top: Float, panelHeight: Int, topSafe: Int, windowHeight: Int, ime: Int): Int {
    if (top.isNaN() || ime <= 0 || panelHeight <= 0 || windowHeight <= 0) return 0
    val bottom = top.roundToInt() + panelHeight
    val keyboardTop = windowHeight - ime
    val needed = (bottom - keyboardTop).coerceAtLeast(0)
    val maxLift = (top.roundToInt() - topSafe).coerceAtLeast(0)
    return minOf(needed, maxLift)
}

/** 居中模态面板上移至顶部安全边后，仍被软键盘遮挡的正文底部高度（px）。 */
internal fun centeredSheetKeyboardPadding(top: Float, lift: Int, panelHeight: Int, windowHeight: Int, ime: Int): Int {
    if (top.isNaN() || ime <= 0 || panelHeight <= 0 || windowHeight <= 0) return 0
    val y = top.roundToInt() - lift
    val overlap = y + panelHeight - (windowHeight - ime)
    return overlap.coerceIn(0, ime.coerceAtMost(panelHeight))
}

/** The shell and internal navigation must use exactly the same visible bottom edge, including upward spring overshoot. */
internal fun sheetSurfaceHeight(frame: SheetFrame, fixedHeight: Int, fillsBottom: Boolean): Int =
    if (fillsBottom || frame.height > fixedHeight) frame.height else minOf(frame.height, fixedHeight)

internal fun sheetFrame(windowWidth: Int, windowHeight: Int, top: Float, largeness: Float, inset: Float): SheetFrame {
    val gap = (inset * (1f - largeness.coerceIn(0f, 1f))).roundToInt().coerceIn(0, windowWidth / 2)
    val y = if (top.isNaN()) windowHeight else top.roundToInt().coerceAtMost(windowHeight)
    return SheetFrame(gap, y, (windowWidth - 2 * gap).coerceAtLeast(0), (windowHeight - gap - y).coerceAtLeast(0))
}

/**
 * 键盘把面板整块抬起多少（px）：没到全屏那一档时面板骑在键盘上面（半屏仍保留离键盘的悬浮边距），
 * 最多抬到全屏那一档的顶边；已在全屏时不抬，剩下的由 [sheetKeyboardPadding] 让正文底部让出来。
 * 只是摆放偏移，不改 state.top，停靠档位、拖动、全屏进度和后面页面的退后都照旧。
 */
internal fun sheetKeyboardLift(top: Float, largeTop: Float, ime: Int): Int {
    if (top.isNaN() || ime <= 0) return 0
    return minOf(ime.toFloat(), (top - largeTop).coerceAtLeast(0f)).roundToInt()
}

/**
 * 抬起之后键盘还盖住正文多少（px）：正文容器（固定测量高度 [contentHeight]，铺满至窗口物理底边）
 * 落在键盘顶边以下的那一截，按键盘高度封顶——半屏时正文本来就比可见部分长（下面一截被面板裁掉），
 * 封顶保证正文只随键盘连续缩短，不会一下跳掉一大截。
 */
internal fun sheetKeyboardPadding(windowHeight: Int, top: Float, lift: Int, contentHeight: Int, ime: Int): Int {
    if (top.isNaN() || ime <= 0) return 0
    val y = top.roundToInt().coerceAtMost(windowHeight) - lift
    val overlap = y + contentHeight - (windowHeight - ime)
    return overlap.coerceIn(0, ime)
}

/** 顶部圆角有独立上限；移动中的底部保留原来的连续圆角，不提前补齐。 */
internal fun sheetCornerRadii(screen: MochiScreenCorners, gap: Float, topMaximum: Float, fallback: Float): MochiScreenCorners {
    fun top(radius: Float): Float {
        // 48dp 是固定上限，不随手机圆角变化。
        // 至少保留 32dp 的连续圆角和悬浮内缩，避免小圆角机型被削得过小。
        return (maxOf(radius, fallback) - gap).coerceIn(0f, topMaximum)
    }
    fun bottom(radius: Float): Float = (maxOf(radius, fallback) - gap).coerceAtLeast(0f)
    return MochiScreenCorners(top(screen.topLeft), top(screen.topRight), bottom(screen.bottomRight), bottom(screen.bottomLeft))
}
