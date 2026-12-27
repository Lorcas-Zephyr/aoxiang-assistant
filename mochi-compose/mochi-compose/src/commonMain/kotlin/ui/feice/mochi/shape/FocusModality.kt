// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.shape

internal object MochiFocusModality {
    private val listeners = LinkedHashSet<() -> Unit>()

    fun register(onWindowPointerPress: () -> Unit) {
        installPlatformFocusModality()
        listeners.add(onWindowPointerPress)
    }

    fun unregister(onWindowPointerPress: () -> Unit) {
        listeners.remove(onWindowPointerPress)
    }

    fun notifyWindowPointerPress() {
        if (listeners.isEmpty()) return
        val snapshot = listeners.toTypedArray()
        for (listener in snapshot) {
            listener()
        }
    }
}

internal expect fun installPlatformFocusModality()
