// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package androidx.compose.ui.platform

import platform.windows.SW_SHOWNORMAL
import platform.windows.ShellExecuteW

private class Win32UriHandler : UriHandler {
    override fun openUri(uri: String) {
        if (uri.isBlank()) return
        ShellExecuteW(null, "open", uri, null, null, SW_SHOWNORMAL)
    }
}

internal actual fun createPlatformUriHandler(): UriHandler = Win32UriHandler()
