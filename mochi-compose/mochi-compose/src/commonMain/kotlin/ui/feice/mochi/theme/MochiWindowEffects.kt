// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import androidx.compose.runtime.Composable

internal expect val graphicsSupportsShaders: Boolean

internal expect val supportsSoftShadows: Boolean

@Composable
internal expect fun MochiRendererEffect()

@Composable
internal expect fun MochiGraphicsWindowEffect()

@Composable
internal expect fun MochiSystemBarsEffect(dark: Boolean)

@Composable
internal expect fun MochiForceDarkStatusBarsEffect(enabled: Boolean)

@Composable
internal expect fun MochiWideGamutWindowEffect()
