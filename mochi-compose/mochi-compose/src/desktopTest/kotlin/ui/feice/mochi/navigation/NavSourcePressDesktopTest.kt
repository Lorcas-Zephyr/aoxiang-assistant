// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.theme.MochiTheme

@OptIn(ExperimentalComposeUiApi::class)
class NavSourcePressDesktopTest {
    /** 页面缩回卡片、动画还没收尾时按住卡片：卡片缩小后，四周不能留下原尺寸的底色。 */
    @Test
    fun pressingTheCardWhileItsPageClosesLeavesNoFullSizeBackground() {
        lateinit var nav: MochiNavigator
        val scene = ImageComposeScene(width = 400, height = 600, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(systemBarAppearance = false) {
                    nav = rememberMochiNavigator("home")
                    MochiNavHost(navigator = nav, modifier = Modifier.fillMaxSize()) { route ->
                        if (route == "home") {
                            Box(Modifier.fillMaxSize().background(Color.White).padding(start = 100.dp, top = 200.dp)) {
                                Box(
                                    Modifier.size(200.dp)
                                        .mochiNavSource("card", 0.dp, Color.Red)
                                        .mochiPressDeform()
                                        .background(Color.Red),
                                )
                            }
                        } else {
                            Box(Modifier.fillMaxSize().background(Color.Blue))
                        }
                    }
                }
            }
        }
        try {
            var clock = 0L
            fun frame() = run {
                Snapshot.sendApplyNotifications()
                clock += 16_000_000L
                scene.render(clock)
            }
            repeat(6) { frame() }
            nav.push("detail", from = "card")
            val entry = nav.entries.last()
            repeat(120) { frame() }
            assertEquals(1f, entry.progress.value, 1e-3f)
            nav.pop()
            var frames = 0
            while (entry.progress.value > 0.01f && frames++ < 120) frame()
            assertTrue("The page closed before the press", entry in nav.entries)

            val center = Offset(200f, 300f)
            scene.sendPointerEvent(PointerEventType.Press, center, type = PointerType.Touch)
            repeat(40) { frame() }
            assertTrue("The transition should wait for the finger", entry in nav.entries)
            val pixels = frame().toComposeImageBitmap().toPixelMap()
            assertEquals(Color.Red, pixels[200, 300])
            // 200 像素宽按下后缩小约 4%，每边让出约 4 像素
            for ((x, y) in listOf(101 to 300, 298 to 300, 200 to 201, 200 to 398)) {
                assertEquals("Full-size background is visible at $x, $y", Color.White, pixels[x, y])
            }
            scene.sendPointerEvent(PointerEventType.Release, center, type = PointerType.Touch)
        } finally {
            scene.close()
        }
    }
}
