// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import ui.feice.mochi.ios.MochiIosTheme
import ui.feice.mochi.theme.MochiGraphics

class ReferenceActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        DemoLanguage.initialize(this, languageOverride = intent.getStringExtra("language"))
        val start = intent.getStringExtra("start") ?: "home"
        MochiGraphics.forceGlsl = intent.getBooleanExtra("glsl", false)
        MochiGraphics.glslEnabled = intent.getBooleanExtra("enableGl", true)
        MochiGraphics.legacyFullLiquidGlass = intent.getBooleanExtra("fullGlass", false)
        Log.i(
            "MochiReference",
            "scene=$start shaders=${MochiGraphics.shaders} blur=${MochiGraphics.blur} force=${MochiGraphics.forceGlsl} full=${MochiGraphics.legacyFullLiquidGlass}",
        )
        setContent {
            if (start == "tracking") {
                MochiIosTheme(isDark = isSystemInDarkTheme(), glass = true, blur = true) { GlassTracking() }
            } else {
                EffectsDemo(start)
            }
        }
    }
}
