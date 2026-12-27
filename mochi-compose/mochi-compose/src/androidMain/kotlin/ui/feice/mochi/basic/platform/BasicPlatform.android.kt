// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.platform

import android.content.res.Resources
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.PlatformTextStyle
import ui.feice.mochi.utils.LocalView

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal actual fun imeTargetInsets(): WindowInsets = WindowInsets.imeAnimationTarget

internal actual val compactPlatformTextStyle: PlatformTextStyle? = PlatformTextStyle(includeFontPadding = false)

internal actual fun defaultSearchPlaceholder(): String = Resources.getSystem().getString(android.R.string.search_go)

@Composable
internal actual fun currentMenuHostKey(): Any = LocalView.current.nativeView
