// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.IntSize

/**
 * 来源变形页缩回期间的触摸共享修饰符（移植自 Cirro `navigationCallerReturnInput`）：
 * - 通过 `sharePointerInputWithSiblings() = true` 把按下与移动透传给底层兄弟页面（可直接滚动底层列表）；
 * - 仅在确认原地单指轻点（未超 `touchSlop` 且未被滚动消费）抬手时消费 `up` 并触发掉头重开。
 */
internal fun Modifier.navCallerReturnInput(onGestureActiveChanged: (Boolean) -> Unit, onReopen: () -> Unit): Modifier =
    this then NavCallerReturnInputElement(onGestureActiveChanged, onReopen)

private data class NavCallerReturnInputElement(val onGestureActiveChanged: (Boolean) -> Unit, val onReopen: () -> Unit) :
    ModifierNodeElement<NavCallerReturnInputNode>() {
    override fun create(): NavCallerReturnInputNode = NavCallerReturnInputNode(onGestureActiveChanged, onReopen)

    override fun update(node: NavCallerReturnInputNode) {
        node.onGestureActiveChanged = onGestureActiveChanged
        node.onReopen = onReopen
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "navCallerReturnInput"
    }
}

private class NavCallerReturnInputNode(var onGestureActiveChanged: (Boolean) -> Unit, var onReopen: () -> Unit) :
    Modifier.Node(),
    PointerInputModifierNode,
    CompositionLocalConsumerModifierNode {
    private var pointerId: PointerId? = null
    private var downPosition: Offset = Offset.Zero
    private var isTap: Boolean = false

    override fun sharePointerInputWithSiblings(): Boolean = true

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        if (pass != PointerEventPass.Initial) return
        val coordinates = requireLayoutCoordinates()
        if (pointerId == null) {
            val down = pointerEvent.changes.firstOrNull { it.changedToDownIgnoreConsumed() } ?: return
            pointerId = down.id
            // 缩回中的页面局部坐标系每帧都在移动，必须在根坐标系中度量手指真实位移
            downPosition = coordinates.localToRoot(down.position)
            isTap = !down.isConsumed && pointerEvent.changes.size == 1
            onGestureActiveChanged(true)
        }

        val change = pointerEvent.changes.firstOrNull { it.id == pointerId }
        if (change == null) {
            isTap = false
            if (pointerEvent.changes.none { it.pressed }) onCancelPointerInput()
            return
        }
        val distance = (coordinates.localToRoot(change.position) - downPosition).getDistance()
        if (isTap && (change.isConsumed || pointerEvent.changes.size != 1 || distance > currentValueOf(LocalViewConfiguration).touchSlop)) {
            isTap = false
        }

        if (!change.pressed) {
            if (isTap && pointerEvent.changes.none { it.pressed }) {
                change.consume()
                onReopen()
            }
            isTap = false
            if (pointerEvent.changes.none { it.pressed }) onCancelPointerInput()
        }
    }

    override fun onCancelPointerInput() {
        pointerId = null
        isTap = false
        onGestureActiveChanged(false)
    }

    override fun onDetach() {
        onCancelPointerInput()
    }
}
