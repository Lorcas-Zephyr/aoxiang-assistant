// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.utils.LocalMochiIgnoreStatusBarInsets

/** 外层已经避开系统栏时，内部页面不能再叠加宿主窗口的状态栏高度。 */
@Composable
internal fun demoStatusBarTop(): Dp =
    if (LocalMochiIgnoreStatusBarInsets.current) 0.dp else WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

internal fun detectedLayout(width: Int): DemoLayout = if (width >= 600) DemoLayout.Tablet else DemoLayout.Phone
