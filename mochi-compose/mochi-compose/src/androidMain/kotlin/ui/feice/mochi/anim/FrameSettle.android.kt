// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.anim

import ui.feice.mochi.utils.HostView

@Suppress("DEPRECATION")
internal actual fun HostView.refreshRateHz(): Float? = nativeView.display?.refreshRate
