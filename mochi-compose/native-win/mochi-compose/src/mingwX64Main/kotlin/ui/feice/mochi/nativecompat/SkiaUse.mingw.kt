// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.nativecompat

import org.jetbrains.skia.impl.Managed

/** 原生版的 Skia 对象没有实现 AutoCloseable。 */
public inline fun <T : Managed?, R> T.use(block: (T) -> R): R = try {
    block(this)
} finally {
    this?.close()
}
