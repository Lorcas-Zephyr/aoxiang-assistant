// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import androidx.compose.runtime.Composable

// Skia 的图形档位不受宿主 Android 版本限制。
internal actual val graphicsSupportsShaders: Boolean get() = ui.feice.mochi.utils.supportsShaders

internal actual val supportsSoftShadows: Boolean = true

@Composable
internal actual fun MochiRendererEffect() = Unit

// Skia 的窗口刷新率、系统栏和色彩模式由宿主管理。
@Composable
internal actual fun MochiGraphicsWindowEffect() = Unit

@Composable
internal actual fun MochiSystemBarsEffect(dark: Boolean) = Unit

@Composable
internal actual fun MochiForceDarkStatusBarsEffect(enabled: Boolean) = Unit

@Composable
internal actual fun MochiWideGamutWindowEffect() = Unit
