// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.about

import androidx.compose.runtime.Composable

/** 桌面没有重力传感器，麻薯始终往下落。 */
@Composable
@Suppress("UNUSED_PARAMETER")
internal fun tiltEffect(enabled: Boolean, onTilt: (x: Float, y: Float) -> Unit): Boolean = false
