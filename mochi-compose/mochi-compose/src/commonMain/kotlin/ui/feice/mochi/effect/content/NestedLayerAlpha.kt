// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.ui.graphics.CompositingStrategy

/** 内部仍要 drawLayer 的图形，使用平台支持的透明度合成方式。 */
internal expect val nestedLayerAlphaStrategy: CompositingStrategy
