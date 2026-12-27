// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.shape

import ui.feice.mochi.nativewin.Win32PointerPressHooks

private var installed = false

internal actual fun installPlatformFocusModality() {
    if (installed) return
    installed = true
    Win32PointerPressHooks.add { MochiFocusModality.notifyWindowPointerPress() }
}
