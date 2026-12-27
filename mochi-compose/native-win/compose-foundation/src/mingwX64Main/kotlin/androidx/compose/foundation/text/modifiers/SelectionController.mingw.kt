// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package androidx.compose.foundation.text.modifiers

import androidx.compose.foundation.text.selection.SelectionRegistrar
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates

internal actual fun SelectionRegistrar.makeSelectionModifier(
    selectableId: Long,
    layoutCoordinatesProvider: () -> LayoutCoordinates?,
): Modifier = makeDefaultSelectionModifier(selectableId, layoutCoordinatesProvider)
