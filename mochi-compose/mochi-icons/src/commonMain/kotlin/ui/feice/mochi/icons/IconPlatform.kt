// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.icons

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Canvas
import java.io.InputStream

internal fun interface IconAssets {
    fun open(path: String): InputStream
}

@Composable
internal expect fun currentIconAssets(): IconAssets

@Composable
internal expect fun isIconDebuggable(): Boolean

/** 每个绘制线程复用一块单通道蒙版，按实际行跨度读取覆盖率。 */
internal expect class CentroidMask(size: Int) {
    val canvas: Canvas
    val rowBytes: Int

    fun clear()

    fun readAlpha(): ByteArray
}
