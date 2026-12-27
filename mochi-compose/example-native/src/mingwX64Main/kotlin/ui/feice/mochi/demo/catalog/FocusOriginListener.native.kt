// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.catalog

import ui.feice.mochi.nativewin.Win32PointerPressHooks

/** 按键由窗口级回调送达，这里只补指针按下。 */
internal fun installFocusOriginListener() {
    Win32PointerPressHooks.add(DesktopFocusOrigin::onPointerPress)
}
