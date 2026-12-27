// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme as materialDarkColors
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.LayoutDirection
import kotlin.test.Test
import kotlin.test.assertEquals
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.dynamicMochiColorScheme
import ui.feice.mochi.theme.lightColorScheme

class MaterialDesktopColorsTest {
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun desktopKeepsHostOverridesSeparateFromDynamicFallback() {
        val host = materialDarkColors(primary = Color.Cyan, surfaceContainerHigh = Color.DarkGray)
        lateinit var converted: MochiColorScheme
        val scene = ImageComposeScene(width = 8, height = 8, layoutDirection = LayoutDirection.Ltr) {
            MaterialTheme(colorScheme = host) {
                converted = materialMochiColorScheme()
                assertEquals(lightColorScheme(), dynamicMochiColorScheme(dark = false))
                assertEquals(darkColorScheme(), dynamicMochiColorScheme(dark = true))
            }
        }
        try {
            scene.render().close()
            assertEquals(host.mochiColors(dark = true), converted)
        } finally {
            scene.close()
        }
    }
}
