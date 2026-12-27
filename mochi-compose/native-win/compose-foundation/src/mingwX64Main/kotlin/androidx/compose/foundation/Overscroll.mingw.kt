// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package androidx.compose.foundation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalAccessorScope

@Composable
internal actual fun rememberPlatformOverscrollEffect(): OverscrollEffect? = null

internal actual fun CompositionLocalAccessorScope.defaultOverscrollFactory(): OverscrollFactory? = null
