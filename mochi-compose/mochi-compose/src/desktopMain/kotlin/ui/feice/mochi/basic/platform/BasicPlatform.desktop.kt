// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.platform

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.PlatformTextStyle
import java.util.Locale

@Composable
internal actual fun imeTargetInsets(): WindowInsets = WindowInsets.ime

internal actual val compactPlatformTextStyle: PlatformTextStyle? = null

internal actual fun defaultSearchPlaceholder(): String = when (Locale.getDefault().language) {
    "zh" -> "搜索"
    "es" -> "Buscar"
    else -> "Search"
}

@Composable
internal actual fun currentMenuHostKey(): Any = LocalWindowInfo.current
