// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

internal actual object MochiBlurWarmup {
    // HWUI 预热针对 Android RenderThread，Skiko 的绘制上下文归渲染线程所有。
    actual suspend fun run() = Unit
}
