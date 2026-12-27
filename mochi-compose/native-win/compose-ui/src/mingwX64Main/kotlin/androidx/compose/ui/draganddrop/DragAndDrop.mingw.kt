// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package androidx.compose.ui.draganddrop

import androidx.compose.ui.geometry.Offset

actual class DragAndDropEvent internal constructor(internal val offset: Offset = Offset.Zero)

internal actual val DragAndDropEvent.positionInRoot: Offset
    get() = offset

actual class DragAndDropTransferData
