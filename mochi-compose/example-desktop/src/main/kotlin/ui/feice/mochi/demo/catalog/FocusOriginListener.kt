// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.catalog

import java.awt.AWTEvent
import java.awt.Toolkit
import java.awt.event.AWTEventListener
import java.awt.event.KeyEvent
import java.awt.event.MouseEvent

/** 从 AWT 全局事件里区分键盘导航与指针操作，窗口内没有聚焦节点时也能收到。 */
internal fun installFocusOriginListener() {
    val listener = AWTEventListener { event ->
        when (event) {
            is MouseEvent -> {
                if (event.id == MouseEvent.MOUSE_PRESSED || event.id == MouseEvent.MOUSE_WHEEL) {
                    DesktopFocusOrigin.onPointerPress()
                }
            }

            is KeyEvent -> {
                if (event.id == KeyEvent.KEY_PRESSED && isNavigationKey(event)) {
                    DesktopFocusOrigin.onNavigationKey()
                }
            }
        }
    }
    runCatching {
        Toolkit.getDefaultToolkit().addAWTEventListener(
            listener,
            AWTEvent.MOUSE_EVENT_MASK or AWTEvent.MOUSE_WHEEL_EVENT_MASK or AWTEvent.KEY_EVENT_MASK,
        )
    }
}

private fun isNavigationKey(event: KeyEvent): Boolean {
    if (event.isControlDown || event.isMetaDown || event.isAltDown) return false
    return when (event.keyCode) {
        KeyEvent.VK_TAB,
        KeyEvent.VK_UP,
        KeyEvent.VK_DOWN,
        KeyEvent.VK_LEFT,
        KeyEvent.VK_RIGHT,
        KeyEvent.VK_PAGE_UP,
        KeyEvent.VK_PAGE_DOWN,
        KeyEvent.VK_HOME,
        KeyEvent.VK_END,
        -> true

        else -> false
    }
}
