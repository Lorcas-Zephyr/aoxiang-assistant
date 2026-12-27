// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.overscroll.cresto

import androidx.compose.ui.node.CompositionLocalConsumerModifierNode

// Compose 没有提供当前显示器的刷新率，沿用回弹计算的默认帧间隔。
internal actual fun CompositionLocalConsumerModifierNode.overscrollRefreshRate(): Float? = null
