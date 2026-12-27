// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package androidx.compose.animation.core

import platform.windows.GetCurrentThreadId

internal actual fun getCurrentThread(): Any = GetCurrentThreadId()
