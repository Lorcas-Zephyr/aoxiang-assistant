// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package androidx.compose.foundation.text.selection

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key

internal actual fun isCopyKeyEvent(keyEvent: KeyEvent): Boolean =
    (keyEvent.key == Key.C && keyEvent.isCtrlPressed) || keyEvent.key == Key.Copy

internal actual fun Modifier.selectionMagnifier(manager: SelectionManager): Modifier = this

internal actual fun Modifier.addSelectionContainerTextContextMenuComponents(selectionManager: SelectionManager): Modifier = this
