// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.Composable

@Composable
internal actual fun ComposerTextToolbar(modifier: androidx.compose.ui.Modifier, content: @Composable () -> Unit) {
    ProvideMochiTextToolbar(modifier, content = content)
}
