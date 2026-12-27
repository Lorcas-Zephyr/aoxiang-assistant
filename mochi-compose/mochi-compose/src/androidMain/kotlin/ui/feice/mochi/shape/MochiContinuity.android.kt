// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.shape

import android.os.Looper

private val ShapeMainLooper: Looper? = try {
    Looper.getMainLooper()
} catch (_: Throwable) {
    null
}

internal actual fun isOutlineCacheOwner(): Boolean {
    val main = ShapeMainLooper ?: return false
    return Looper.myLooper() === main
}
