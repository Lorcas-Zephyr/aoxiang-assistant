// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import java.awt.AWTEvent
import java.awt.Toolkit
import java.awt.Window
import java.awt.event.AWTEventListener
import java.awt.event.MouseEvent
import javax.swing.SwingUtilities

/** 监听窗口内的鼠标侧键（XButton1 / BUTTON4）按下事件，无论焦点在正文还是浮层均支持侧键后退。 */
@Composable
internal fun WindowSideButtonBackEffect(window: Window?, state: MochiWindowBackState) {
    DisposableEffect(window, state) {
        if (window == null) return@DisposableEffect onDispose {}
        val listener = AWTEventListener { event ->
            val mouse = event as? MouseEvent ?: return@AWTEventListener
            if (mouse.id == MouseEvent.MOUSE_PRESSED && mouse.button == 4) {
                val eventWindow = SwingUtilities.getWindowAncestor(mouse.component) ?: (mouse.component as? Window)
                if (eventWindow === window && state.navigateBack()) {
                    mouse.consume()
                }
            }
        }
        runCatching {
            Toolkit.getDefaultToolkit().addAWTEventListener(listener, AWTEvent.MOUSE_EVENT_MASK)
        }
        onDispose {
            runCatching {
                Toolkit.getDefaultToolkit().removeAWTEventListener(listener)
            }
        }
    }
}
