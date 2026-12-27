// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.ui.graphics.CompositingStrategy

// Skia 的逐指令透明度不作用于嵌套的 drawLayer。
internal actual val nestedLayerAlphaStrategy: CompositingStrategy = CompositingStrategy.Auto
