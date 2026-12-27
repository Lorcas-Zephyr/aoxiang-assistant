// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package androidx.compose.ui.input.pointer

import platform.windows.IDC_ARROW
import platform.windows.IDC_CROSS
import platform.windows.IDC_HAND
import platform.windows.IDC_IBEAM
import platform.windows.LPWSTR

internal data class Win32CursorIcon(val resourceId: LPWSTR?) : PointerIcon

internal actual val pointerIconDefault: PointerIcon = Win32CursorIcon(IDC_ARROW)
internal actual val pointerIconCrosshair: PointerIcon = Win32CursorIcon(IDC_CROSS)
internal actual val pointerIconText: PointerIcon = Win32CursorIcon(IDC_IBEAM)
internal actual val pointerIconHand: PointerIcon = Win32CursorIcon(IDC_HAND)
