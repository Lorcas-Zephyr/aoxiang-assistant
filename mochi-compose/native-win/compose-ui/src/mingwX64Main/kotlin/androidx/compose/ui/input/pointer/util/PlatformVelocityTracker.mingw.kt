// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package androidx.compose.ui.input.pointer.util

@Suppress("FunctionName", "ktlint:standard:function-naming")
internal actual fun PlatformVelocityTracker(): PlatformVelocityTracker = Lsq2VelocityTracker()
