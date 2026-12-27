// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.window

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import java.awt.Cursor
import java.awt.Dimension
import java.awt.GraphicsConfiguration
import java.awt.MouseInfo
import java.awt.Point
import java.awt.Rectangle
import java.awt.Toolkit

internal fun GraphicsConfiguration.workArea(): Rectangle {
    val insets = Toolkit.getDefaultToolkit().getScreenInsets(this)
    return bounds.apply {
        x += insets.left
        y += insets.top
        width -= insets.left + insets.right
        height -= insets.top + insets.bottom
    }
}

internal fun Rectangle.dockAt(cursor: Point): Rectangle? {
    val left = cursor.x <= x + 2
    val right = cursor.x >= x + width - 3
    if (!left && !right) return null
    val top = cursor.y <= y + 16
    val bottom = cursor.y >= y + height - 17
    val half = width / 2
    return Rectangle(
        if (left) x else x + half,
        if (bottom) y + height / 2 else y,
        if (left) half else width - half,
        if (top) {
            height / 2
        } else if (bottom) {
            height - height / 2
        } else {
            height
        },
    )
}

internal fun dragRestoreOffset(cursorX: Int, windowX: Int, beforeWidth: Int, restoredWidth: Int, titleY: Int): Point {
    val safeBefore = beforeWidth.coerceAtLeast(1)
    val safeRestored = restoredWidth.coerceAtLeast(1)
    val anchor = ((cursorX - windowX).toFloat() / safeBefore).coerceIn(0f, 1f)
    return Point((safeRestored * anchor).toInt(), titleY)
}

/**
 * 窗口模式拖拽位置约束：窗口顶边不得高于目标显示器工作区顶边（`y >= workArea.y`），
 * 横向至少保留可抓取宽度在工作区内，防止标题栏被拖出屏幕外无法抓回。
 */
internal fun clampFloatingWindowLocation(x: Int, y: Int, windowWidth: Int, workArea: Rectangle, minVisibleWidth: Int = 96): Point {
    val safeWidth = windowWidth.coerceAtLeast(1)
    val grip = minOf(minVisibleWidth.coerceAtLeast(32), safeWidth, workArea.width.coerceAtLeast(32))
    val minX = workArea.x - safeWidth + grip
    val maxX = workArea.x + workArea.width - grip
    val clampedX = if (minX <= maxX) x.coerceIn(minX, maxX) else x
    val clampedY = maxOf(y, workArea.y)
    return Point(clampedX, clampedY)
}

internal fun resizeBounds(start: Rectangle, minimum: Dimension, dx: Int, dy: Int, cursor: Int): Rectangle {
    val left = cursor == Cursor.W_RESIZE_CURSOR || cursor == Cursor.NW_RESIZE_CURSOR || cursor == Cursor.SW_RESIZE_CURSOR
    val right = cursor == Cursor.E_RESIZE_CURSOR || cursor == Cursor.NE_RESIZE_CURSOR || cursor == Cursor.SE_RESIZE_CURSOR
    val top = cursor == Cursor.N_RESIZE_CURSOR || cursor == Cursor.NW_RESIZE_CURSOR || cursor == Cursor.NE_RESIZE_CURSOR
    val bottom = cursor == Cursor.S_RESIZE_CURSOR || cursor == Cursor.SW_RESIZE_CURSOR || cursor == Cursor.SE_RESIZE_CURSOR
    val deltaWidth = when {
        left -> -dx
        right -> dx
        else -> 0
    }
    val deltaHeight = when {
        top -> -dy
        bottom -> dy
        else -> 0
    }
    val w = maxOf(minimum.width, start.width + deltaWidth)
    val h = maxOf(minimum.height, start.height + deltaHeight)
    val x = if (left) start.x + start.width - w else start.x
    val y = if (top) start.y + start.height - h else start.y
    return Rectangle(x, y, w, h)
}

internal class MochiWindowGestures(
    private val window: ComposeWindow,
    private val state: WindowState,
    private val resizable: Boolean = true,
) {
    private var beforeDock: Rectangle? = null
    private var offset = Point()

    fun clearDock() {
        beforeDock = null
    }

    fun minimize() {
        if (!WindowsNativeFrame.minimize(window)) {
            state.isMinimized = true
        }
    }

    fun toggleMaximize() {
        if (!resizable) return
        if (WindowsNativeFrame.toggleMaximize(window)) return
        if (state.placement == WindowPlacement.Maximized) {
            state.placement = WindowPlacement.Floating
            window.placement = WindowPlacement.Floating
        } else {
            window.maximizedBounds = window.graphicsConfiguration.workArea()
            state.placement = WindowPlacement.Maximized
        }
    }

    private fun start() {
        val pointer = MouseInfo.getPointerInfo() ?: return
        val point = pointer.location
        val previousWidth = window.width.coerceAtLeast(1)
        val previousX = window.x
        val titleY = point.y - window.y
        if (state.placement == WindowPlacement.Maximized) {
            state.placement = WindowPlacement.Floating
            window.placement = WindowPlacement.Floating
        }
        beforeDock?.let { window.size = it.size }
        beforeDock = null
        offset = dragRestoreOffset(point.x, previousX, previousWidth, window.width.coerceAtLeast(1), titleY)
    }

    private fun end() {
        if (!resizable) return
        val pointer = MouseInfo.getPointerInfo() ?: return
        val area = pointer.device.defaultConfiguration.workArea()
        val dock = area.dockAt(pointer.location)
        if (dock != null) {
            beforeDock = window.bounds
            window.bounds = dock
        } else if (pointer.location.y <= area.y + 2) {
            toggleMaximize()
        }
    }

    fun dragModifier(): Modifier = Modifier
        .then(
            if (resizable) {
                Modifier.pointerInput(this) { detectTapGestures(onDoubleTap = { toggleMaximize() }) }
            } else {
                Modifier
            },
        )
        .pointerInput(this) {
            detectDragGestures(onDragStart = { start() }, onDragEnd = ::end) { change, _ ->
                change.consume()
                val pointer = MouseInfo.getPointerInfo() ?: return@detectDragGestures
                val cursor = pointer.location
                val area = pointer.device.defaultConfiguration.workArea()
                val clamped = clampFloatingWindowLocation(cursor.x - offset.x, cursor.y - offset.y, window.width, area)
                window.setLocation(clamped.x, clamped.y)
            }
        }
}

private val ResizeEdgeThickness = 5.dp
private val ResizeCornerSize = 9.dp

@Composable
internal fun BoxScope.MochiWindowResizeHandles(window: ComposeWindow, gestures: MochiWindowGestures) {
    Box(Modifier.fillMaxWidth().height(ResizeEdgeThickness).resizeEdge(window, gestures, Cursor.N_RESIZE_CURSOR))
    Box(
        Modifier.align(Alignment.BottomStart)
            .fillMaxWidth()
            .height(ResizeEdgeThickness)
            .resizeEdge(window, gestures, Cursor.S_RESIZE_CURSOR),
    )
    Box(Modifier.fillMaxHeight().width(ResizeEdgeThickness).resizeEdge(window, gestures, Cursor.W_RESIZE_CURSOR))
    Box(Modifier.align(Alignment.TopEnd).fillMaxHeight().width(ResizeEdgeThickness).resizeEdge(window, gestures, Cursor.E_RESIZE_CURSOR))
    Box(Modifier.size(ResizeCornerSize).resizeEdge(window, gestures, Cursor.NW_RESIZE_CURSOR))
    Box(Modifier.align(Alignment.TopEnd).size(ResizeCornerSize).resizeEdge(window, gestures, Cursor.NE_RESIZE_CURSOR))
    Box(Modifier.align(Alignment.BottomStart).size(ResizeCornerSize).resizeEdge(window, gestures, Cursor.SW_RESIZE_CURSOR))
    Box(Modifier.align(Alignment.BottomEnd).size(ResizeCornerSize).resizeEdge(window, gestures, Cursor.SE_RESIZE_CURSOR))
}

private fun Modifier.resizeEdge(window: ComposeWindow, gestures: MochiWindowGestures, cursor: Int): Modifier =
    pointerHoverIcon(PointerIcon(Cursor.getPredefinedCursor(cursor))).pointerInput(window, gestures, cursor) {
        var start = Rectangle()
        var origin: Point? = null
        detectDragGestures(
            onDragStart = {
                gestures.clearDock()
                start = window.bounds
                origin = MouseInfo.getPointerInfo()?.location
            },
        ) { change, _ ->
            change.consume()
            val startOrigin = origin ?: return@detectDragGestures
            val point = MouseInfo.getPointerInfo()?.location ?: return@detectDragGestures
            window.bounds = resizeBounds(start, window.minimumSize, point.x - startOrigin.x, point.y - startOrigin.y, cursor)
        }
    }
