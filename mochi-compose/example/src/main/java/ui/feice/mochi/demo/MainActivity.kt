// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import ui.feice.mochi.icons.MochiLucide
import ui.feice.mochi.utils.mochiEnableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(DemoLanguage.localizedContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        mochiEnableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val appContext = applicationContext
        PreloadScope.launch { MochiLucide.preload(appContext) }
        setContent {
            DemoRoot(
                startRoute = intent?.getStringExtra("start_route"),
                blurSection = intent?.getIntExtra("blur_section", -1) ?: -1,
            )
        }
    }
}

private val PreloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
