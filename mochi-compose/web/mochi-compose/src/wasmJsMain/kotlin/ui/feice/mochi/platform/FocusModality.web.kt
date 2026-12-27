// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.shape

private var installed = false

internal actual fun installPlatformFocusModality() {
    if (installed) return
    installed = true
    onWindowPointerDown { MochiFocusModality.notifyWindowPointerPress() }
}

private fun onWindowPointerDown(callback: () -> Unit) {
    js("window.addEventListener('pointerdown', () => callback(), { capture: true, passive: true })")
}
