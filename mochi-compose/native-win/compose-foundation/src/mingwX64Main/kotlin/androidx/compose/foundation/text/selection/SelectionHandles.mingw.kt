// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package androidx.compose.foundation.text.selection

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.unit.DpSize

@Composable
internal actual fun SelectionHandle(
    offsetProvider: OffsetProvider,
    isStartHandle: Boolean,
    direction: ResolvedTextDirection,
    handlesCrossed: Boolean,
    minTouchTargetSize: DpSize,
    lineHeight: Float,
    modifier: Modifier,
) = SkikoSelectionHandle(
    offsetProvider = offsetProvider,
    isStartHandle = isStartHandle,
    direction = direction,
    handlesCrossed = handlesCrossed,
    minTouchTargetSize = minTouchTargetSize,
    lineHeight = lineHeight,
    modifier = modifier,
)
