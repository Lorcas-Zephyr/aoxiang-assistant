// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.gesture

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.traverseAncestors
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntSize

/**
 * 鼠标右键按下就打开菜单，一直到松开都由这里消费。菜单互相嵌套时只有最里面的一个打开。
 *
 * @param isExpanded 菜单此刻是否打开。已经打开时只消费右键，不再调用 [onOpen]，外层菜单也不打开。
 * @param yieldToContent 内容里有自己处理右键的控件（例如输入框的文字菜单）时让给它。
 * `false` 时右键不会传给内容。
 */
internal fun Modifier.openOnSecondaryClick(isExpanded: () -> Boolean, yieldToContent: Boolean = false, onOpen: () -> Unit): Modifier =
    this then SecondaryClickElement(
        role = if (yieldToContent) SecondaryClickRole.OpenAfterContent else SecondaryClickRole.Open,
        isExpanded = isExpanded,
        action = onOpen,
    )

/** 用在菜单背后铺满窗口的那一层：在空白处按下鼠标右键时调用 [onDismiss]，和点击空白处一样收起菜单 */
internal fun Modifier.dismissOnSecondaryClick(onDismiss: () -> Unit): Modifier =
    this then SecondaryClickElement(SecondaryClickRole.Backdrop, NeverExpanded, onDismiss)

/**
 * 用在浮层里照着原内容再画一份的地方：右键点在上面等同于点在空白处。
 * 里面嵌套的菜单和输入框都收不到这次右键，不会在已打开的菜单上再弹一层。
 */
internal fun Modifier.secondaryClickAsBlank(): Modifier = this then SecondaryClickElement(SecondaryClickRole.Blank, NeverExpanded, NoAction)

/** 用在菜单面板上：右键点在面板里不算点空白处，菜单保持打开。面板里的控件仍然先处理右键 */
internal fun Modifier.keepOnSecondaryClick(): Modifier = this then SecondaryClickElement(SecondaryClickRole.Panel, NeverExpanded, NoAction)

/** 只按下了鼠标右键；左键按住时再按右键不算 */
internal fun PointerEvent.isSecondaryClickDown(): Boolean = type == PointerEventType.Press &&
    buttons.isSecondaryPressed &&
    !buttons.isPrimaryPressed &&
    changes.all { it.type == PointerType.Mouse && it.changedToDownIgnoreConsumed() }

/**
 * 点击类控件是否只响应鼠标左键。桌面端是；Android 上按下右键也会触发 `clickable`，
 * 所以打开菜单前不能先把右键交给内容。
 */
internal expect val clicksUsePrimaryButtonOnly: Boolean

private enum class SecondaryClickRole { Open, OpenAfterContent, Backdrop, Blank, Panel }

private val NeverExpanded: () -> Boolean = { false }
private val NoAction: () -> Unit = {}

private data object SecondaryClickKey

private data class SecondaryClickElement(val role: SecondaryClickRole, val isExpanded: () -> Boolean, val action: () -> Unit) :
    ModifierNodeElement<SecondaryClickNode>() {
    override fun create(): SecondaryClickNode = SecondaryClickNode(role, isExpanded, action)

    override fun update(node: SecondaryClickNode) {
        node.role = role
        node.isExpanded = isExpanded
        node.action = action
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "secondaryClick"
        properties["role"] = role
    }
}

/**
 * 一次右键按下只归一个节点。Initial 阶段从外到里，每个节点告诉外层不用处理；
 * Main 阶段从里到外，没有被告知的那个才执行 [action]。
 */
private class SecondaryClickNode(var role: SecondaryClickRole, var isExpanded: () -> Boolean, var action: () -> Unit) :
    Modifier.Node(),
    PointerInputModifierNode,
    TraversableNode {
    override val traverseKey: Any get() = SecondaryClickKey

    /** 这次按下还没到 Main 阶段 */
    private var pending = false

    /** 这次右键已归这里，松开之前的事件都消费掉 */
    private var holding = false

    /** 不执行 [action]：里层已经接手，或者有菜单开着 */
    private var overruled = false

    /** 里面的 [SecondaryClickRole.Blank] 消费了右键，但仍然要当作点在空白处 */
    private var treatAsBlank = false

    /** 按下时已被外层菜单消费，内容收不到这次右键 */
    private var consumedByOuter = false

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        when (pass) {
            PointerEventPass.Initial -> if (pointerEvent.isSecondaryClickDown()) {
                begin(pointerEvent)
            } else if (holding) {
                pointerEvent.consumeAll()
                if (pointerEvent.changes.none { it.pressed }) holding = false
            }

            PointerEventPass.Main -> if (pending) {
                pending = false
                settle(pointerEvent)
            }

            PointerEventPass.Final -> Unit
        }
    }

    override fun onCancelPointerInput() {
        pending = false
        holding = false
    }

    private fun begin(event: PointerEvent) {
        onCancelPointerInput()
        treatAsBlank = false
        consumedByOuter = event.changes.any { it.isConsumed }
        var insideBlank = false
        traverseAncestors { outer ->
            if (outer.role == SecondaryClickRole.Blank) insideBlank = true
            !insideBlank
        }
        if (insideBlank) return
        overruled = isExpanded()
        traverseAncestors { outer ->
            if (outer.isExpanded()) overruled = true
            if (role == SecondaryClickRole.Blank && outer.role == SecondaryClickRole.Backdrop) {
                outer.treatAsBlank = true
            } else {
                outer.overruled = true
            }
            true
        }
        pending = true
        if (role == SecondaryClickRole.Open || role == SecondaryClickRole.Blank) take(event)
    }

    private fun settle(event: PointerEvent) {
        if (!holding) {
            val handledInside = !consumedByOuter && event.changes.any { it.isConsumed }
            if (handledInside && !treatAsBlank) return
            take(event)
        }
        if (!overruled) action()
    }

    private fun take(event: PointerEvent) {
        event.consumeAll()
        holding = true
    }

    private fun PointerEvent.consumeAll() = changes.forEach { it.consume() }
}
