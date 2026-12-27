// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package androidx.compose.ui.focus

import androidx.compose.ui.node.CompositionLocalConsumerModifierNode

internal actual fun systemDefinedCanFocus(node: CompositionLocalConsumerModifierNode): Boolean = true
