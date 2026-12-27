// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.gesture

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.min
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiTrigger
import ui.feice.mochi.basic.menu.hasDividerBefore

// ───────────────────────── 交互状态 ─────────────────────────

/** 按钮和浮层（两个窗口）共享的指针 / 悬停状态，坐标统一用屏幕坐标 */
@Stable
internal class MochiController {
    var pointer by mutableStateOf<Offset?>(null)
    var touchOnScreen by mutableStateOf(Offset.Zero)
    var hover by mutableIntStateOf(-1)
    var panelOnScreen by mutableStateOf(Rect.Zero)
    var upward by mutableStateOf(false)
    var itemCount = 0
    var itemHeightPx = 1f
    var dividerSpacePx = 0f
    var items: List<MochiItem> = emptyList()
    var paddingPx = 0f

    /** 选项上面的说明文字（操作确认的标题）占的高度：手指在它上面不算任何选项 */
    var headerPx = 0f
    var contentReady: () -> Boolean = { false }
    var isItemEnabled: (Int) -> Boolean = { true }

    /** 列表滚动量（像素，越界时带橡皮筋，可能 < 0 或 > maxScroll） */
    var scroll by mutableFloatStateOf(0f)
    var maxScroll by mutableFloatStateOf(0f)

    /** 从按钮按住滑选中：手指贴近面板上下沿时列表自动滚动 */
    var autoScroll by mutableStateOf(false)

    /** 仅当手势越过 touchSlop 进入拖动滑选时为 true，避免轻点时触发按下震动或跨项连续震动 */
    var dragging: Boolean = false

    /** 本次手势拖动期间是否已触发过切项震动，避免松手选中时重复震动 */
    var tickedInGesture: Boolean = false

    fun isReady(): Boolean = panelOnScreen != Rect.Zero && itemCount > 0 && itemHeightPx > 0f && contentReady()

    fun retrackIfReady() {
        val p = pointer ?: return
        if (isReady()) {
            track(p)
        }
    }

    fun track(p: Offset) {
        pointer = p
        touchOnScreen = p
        hover = hitTest(p)
    }

    internal fun hitTest(p: Offset): Int {
        val r = panelOnScreen
        if (r == Rect.Zero || itemCount <= 0 || itemHeightPx <= 0f || !contentReady()) return -1
        if (p.x < r.left || p.x > r.right) return -1
        val y = p.y - r.top - paddingPx - headerPx
        if (y < 0f || y > r.height - paddingPx * 2f - headerPx) return -1
        val contentY = y + scroll.coerceIn(0f, maxScroll.coerceAtLeast(0f))
        val idx = resolveRowIndex(contentY)
        return if (isItemEnabled(idx)) idx else -1
    }

    private fun resolveRowIndex(contentY: Float): Int {
        val list = items
        val space = dividerSpacePx
        if (space <= 0f || list.size <= 1) {
            return (contentY / itemHeightPx).toInt().coerceIn(0, itemCount - 1)
        }
        val count = min(itemCount, list.size)
        if (count <= 1) return 0
        var bottom = itemHeightPx
        for (i in 1 until count) {
            val gap = if (list.hasDividerBefore(i)) space else 0f
            if (contentY < bottom + gap * 0.5f) return i - 1
            bottom += gap + itemHeightPx
        }
        return count - 1
    }
}

internal class MochiCallbacks(
    val isExpanded: () -> Boolean,
    val open: (long: Boolean) -> Unit,
    val close: () -> Unit,
    val select: (Int) -> Unit,
    val pressed: (Boolean) -> Unit,
    val panelPressed: (Boolean) -> Unit,
    /** 长按触发时的轻点：给了就执行它（比如返回按钮的「返回」），不给就是轻点也打开菜单 */
    val tap: (() -> Unit)? = null,
)

private enum class PressOutcome { Up, Moved }

/**
 * 按钮上的手势：按下 / 长按 → 打开 → 不松手滑动选择 → 松手。
 * 真按钮和浮层里的克隆按钮共用，两者在屏幕上位置一样。
 */
internal fun Modifier.mochiButtonGesture(
    trigger: MochiTrigger,
    controller: MochiController,
    topLeftOnScreen: () -> Offset,
    cb: MochiCallbacks,
): Modifier = pointerInput(trigger, controller) {
    coroutineScope {
        launch {
            snapshotFlow { controller.pointer != null && controller.isReady() }
                .collect { ready -> if (ready) controller.retrackIfReady() }
        }
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val wasOpen = cb.isExpanded()
            // Android 的 awaitFirstDown 不分左右键。长按菜单的右键打开、菜单打开后的右键收起都由 SecondaryClick.kt 处理
            if ((wasOpen || trigger == MochiTrigger.LongPress) && currentEvent.isSecondaryClickDown()) return@awaitEachGesture
            down.consume()
            val slop = viewConfiguration.touchSlop
            controller.touchOnScreen = topLeftOnScreen() + down.position
            controller.dragging = false
            controller.tickedInGesture = false
            var pressActive = true
            cb.pressed(true)
            var opened = false
            var moved = false
            var completed = false
            try {
                if (!wasOpen) {
                    if (trigger == MochiTrigger.Press) {
                        cb.open(false)
                        opened = true
                    } else {
                        val outcome = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            var o = PressOutcome.Up
                            while (true) {
                                val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                                if (c == null || !c.pressed) {
                                    o = PressOutcome.Up
                                    break
                                }
                                controller.touchOnScreen = topLeftOnScreen() + c.position
                                if ((c.position - down.position).getDistance() > slop) {
                                    o = PressOutcome.Moved
                                    break
                                }
                            }
                            o
                        }
                        when (outcome) {
                            null -> {
                                cb.open(true)
                                opened = true
                            }

                            // 没按满时长就松手 = 轻点
                            PressOutcome.Up -> {
                                pressActive = false
                                cb.pressed(false)
                                val tap = cb.tap
                                if (tap != null) tap() else cb.open(false)
                                completed = true
                                return@awaitEachGesture
                            }

                            // 轻点也能开
                            PressOutcome.Moved -> {
                                pressActive = false
                                cb.pressed(false)
                                completed = true
                                return@awaitEachGesture
                            } // 滑走了，不是给我们的
                        }
                    }
                }

                while (true) {
                    val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    val onScreen = topLeftOnScreen() + c.position
                    controller.touchOnScreen = onScreen
                    if (!moved && (c.position - down.position).getDistance() > slop) {
                        moved = true
                        controller.dragging = true
                        controller.autoScroll = true
                    }
                    // 先真的滑动才开始选：包裹模式下面板盖住按钮，轻点不能误选第一项
                    if (moved) controller.track(onScreen)
                    c.consume()
                    if (!c.pressed) break
                }
                completed = true
            } finally {
                controller.autoScroll = false
                controller.dragging = false
                controller.pointer = null
                if (pressActive) {
                    pressActive = false
                    cb.pressed(false)
                }
                if (!completed) {
                    controller.hover = -1
                }
            }

            val h = controller.hover
            when {
                cb.isExpanded() && h >= 0 && moved -> cb.select(h)

                wasOpen && !moved -> {
                    controller.hover = -1
                    cb.close()
                }

                opened && moved -> {
                    controller.hover = -1
                    cb.close()
                }

                // 拖到外面松手 = 取消
                else -> controller.hover = -1 // 轻点打开后保持打开
            }
        }
    }
}
