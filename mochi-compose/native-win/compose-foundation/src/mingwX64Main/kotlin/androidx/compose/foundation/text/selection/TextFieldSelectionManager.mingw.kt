// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package androidx.compose.foundation.text.selection

import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope

internal actual fun Modifier.textFieldMagnifier(manager: TextFieldSelectionManager): Modifier = this

internal actual fun TextFieldSelectionManager.isSelectionHandleInVisibleBound(isStartHandle: Boolean): Boolean =
    isSelectionHandleInVisibleBoundDefault(isStartHandle)

internal actual fun Modifier.addBasicTextFieldTextContextMenuComponents(
    manager: TextFieldSelectionManager,
    coroutineScope: CoroutineScope,
): Modifier = this
