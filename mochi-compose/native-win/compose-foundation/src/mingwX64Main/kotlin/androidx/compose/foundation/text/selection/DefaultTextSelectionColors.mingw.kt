// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package androidx.compose.foundation.text.selection

import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.Color

private val DefaultSelectionColor = Color(0xFF0078D4)

@Stable
internal actual val DefaultTextSelectionColors: TextSelectionColors = TextSelectionColors(
    handleColor = DefaultSelectionColor,
    backgroundColor = DefaultSelectionColor.copy(alpha = 0.35f),
)
