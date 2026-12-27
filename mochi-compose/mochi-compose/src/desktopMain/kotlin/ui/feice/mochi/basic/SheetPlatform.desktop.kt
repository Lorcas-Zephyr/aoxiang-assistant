// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.Composable

internal actual val defaultSheetBackdropShrink: Boolean = false

@Composable
internal actual fun TransparentSheetNavigationBar() = Unit

@Composable
internal actual fun HideNavBarWhileFloating(state: MochiSheetState) = Unit

@Composable
internal actual fun ComposerTextToolbar(modifier: androidx.compose.ui.Modifier, content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Box(modifier) { content() }
}
