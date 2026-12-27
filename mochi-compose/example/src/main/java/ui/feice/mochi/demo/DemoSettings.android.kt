// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

internal typealias DemoSettings = SharedPreferences

@Composable
internal fun rememberDemoSettings(name: String): DemoSettings {
    val context = LocalContext.current
    return remember(context, name) { context.getSharedPreferences(name, Context.MODE_PRIVATE) }
}

internal val supportsWallpaperColors = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
internal val supportsLegacyLiquidGlass = Build.VERSION.SDK_INT in 29..32
internal val supportsForceGlsl = Build.VERSION.SDK_INT >= 33
