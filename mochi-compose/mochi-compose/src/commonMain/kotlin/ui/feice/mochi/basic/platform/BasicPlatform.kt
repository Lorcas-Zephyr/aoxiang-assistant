// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.platform

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.PlatformTextStyle

@Composable
internal expect fun imeTargetInsets(): WindowInsets

internal expect val compactPlatformTextStyle: PlatformTextStyle?

internal expect fun defaultSearchPlaceholder(): String

// 同一宿主在不同组合位置可能有不同的 HostView 包装对象。
@Composable
internal expect fun currentMenuHostKey(): Any
