// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.shape

import java.awt.AWTEvent
import java.awt.GraphicsEnvironment
import java.awt.Toolkit
import java.awt.event.AWTEventListener
import java.awt.event.MouseEvent
import java.util.concurrent.atomic.AtomicBoolean
import javax.swing.SwingUtilities

private val installed = AtomicBoolean(false)

internal actual fun installPlatformFocusModality() {
    if (GraphicsEnvironment.isHeadless()) return
    if (!installed.compareAndSet(false, true)) return
    runCatching {
        val listener = AWTEventListener { event ->
            if (event is MouseEvent && event.id == MouseEvent.MOUSE_PRESSED) {
                if (SwingUtilities.isEventDispatchThread()) {
                    MochiFocusModality.notifyWindowPointerPress()
                } else {
                    SwingUtilities.invokeLater { MochiFocusModality.notifyWindowPointerPress() }
                }
            }
        }
        Toolkit.getDefaultToolkit().addAWTEventListener(listener, AWTEvent.MOUSE_EVENT_MASK)
    }
}
