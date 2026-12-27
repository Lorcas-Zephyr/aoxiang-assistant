// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package androidx.compose.foundation.text

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue

internal actual fun Modifier.textFieldCursor(
    state: LegacyTextFieldState,
    value: TextFieldValue,
    offsetMapping: OffsetMapping,
    cursorBrush: Brush,
    showCursor: Boolean,
): Modifier = cursor(state, value, offsetMapping, cursorBrush, showCursor)

internal actual fun Modifier.textFieldDraw(state: LegacyTextFieldState, value: TextFieldValue, offsetMapping: OffsetMapping): Modifier =
    defaultTextFieldDraw(state, value, offsetMapping)
