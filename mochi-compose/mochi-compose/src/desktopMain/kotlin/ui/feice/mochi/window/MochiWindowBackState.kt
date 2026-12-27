// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntSize
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import java.awt.Window

/**
 * 桌面窗口级返回状态：与当前窗口的 [NavigationEventDispatcher] 联动，
 * 感知页面导航栈、面板、灯箱与侧边栏是否存在可返回层级，并统一响应标题栏返回按钮、`Alt+←` 及鼠标侧边后退键。
 */
@Stable
public class MochiWindowBackState internal constructor(private val fallbackOnBack: (() -> Boolean)? = null) {
    private var dispatcherHasHandlers by mutableStateOf(false)

    internal var enabled by mutableStateOf(true)

    internal inner class WindowBackInput : NavigationEventInput() {
        override fun onHasEnabledHandlersChanged(hasEnabledHandlers: Boolean) {
            dispatcherHasHandlers = hasEnabledHandlers
        }

        fun triggerBack(): Boolean {
            if (!dispatcherHasHandlers) return false
            dispatchOnBackStarted(NavigationEvent())
            dispatchOnBackCompleted()
            return true
        }
    }

    internal val input: WindowBackInput = WindowBackInput()

    /** 当前是否存在可返回的页面或弹层。 */
    public val canNavigateBack: Boolean
        get() = enabled && dispatcherHasHandlers

    /** 触发一次返回；若存在可返回层则消费并返回 true。 */
    public fun navigateBack(): Boolean {
        if (!enabled) return false
        if (input.triggerBack()) return true
        return fallbackOnBack?.invoke() == true
    }
}

/**
 * 创建并记住窗口的返回操作，支持鼠标侧键和 `Alt+←`。[MochiDesktopWindow] 已经自带。
 *
 * @param enabled 是否启用。
 * @param window 接收鼠标和键盘事件的窗口。
 * @param fallbackOnBack 没有页面处理返回时调用，返回 `true` 表示已经处理。
 */
@Composable
public fun rememberMochiWindowBackState(
    enabled: Boolean = true,
    window: Window? = null,
    fallbackOnBack: (() -> Boolean)? = null,
): MochiWindowBackState {
    val currentFallback by rememberUpdatedState(fallbackOnBack)
    val state = remember { MochiWindowBackState { currentFallback?.invoke() == true } }
    state.enabled = enabled

    val owner = LocalNavigationEventDispatcherOwner.current
    DisposableEffect(owner, state) {
        val dispatcher = owner?.navigationEventDispatcher
        dispatcher?.addInput(state.input)
        onDispose {
            dispatcher?.removeInput(state.input)
        }
    }

    WindowSideButtonBackEffect(window, state)

    return state
}

/** 判断是否为桌面端标准返回快捷键 `Alt+←`。 */
public fun isMochiWindowBackShortcut(event: KeyEvent): Boolean = event.type == KeyEventType.KeyDown &&
    event.key == Key.DirectionLeft &&
    event.isAltPressed &&
    !event.isCtrlPressed &&
    !event.isMetaPressed &&
    !event.isShiftPressed

internal fun Modifier.mochiKeyboardBackShortcut(onBack: () -> Boolean): Modifier = onKeyEvent { event ->
    if (isMochiWindowBackShortcut(event)) onBack() else false
}

/** Compose 场景级鼠标后退侧键修饰符（用于未提供宿主 AWT Window 的单元测试或内嵌场景）。 */
internal fun Modifier.mochiMouseBackButton(onBack: () -> Boolean): Modifier = this then MouseBackButtonElement(onBack)

private data class MouseBackButtonElement(val onBack: () -> Boolean) : ModifierNodeElement<MouseBackButtonNode>() {
    override fun create(): MouseBackButtonNode = MouseBackButtonNode(onBack)

    override fun update(node: MouseBackButtonNode) {
        node.onBack = onBack
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiMouseBackButton"
    }
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
private class MouseBackButtonNode(var onBack: () -> Boolean) :
    Modifier.Node(),
    PointerInputModifierNode {
    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        if (pass == PointerEventPass.Initial && pointerEvent.type == PointerEventType.Press && pointerEvent.button == PointerButton.Back) {
            if (onBack()) {
                pointerEvent.changes.forEach { it.consume() }
            }
        }
    }

    override fun onCancelPointerInput() = Unit
}
