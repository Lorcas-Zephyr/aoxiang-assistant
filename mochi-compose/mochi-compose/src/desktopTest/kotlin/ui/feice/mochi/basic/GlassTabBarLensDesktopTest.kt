// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

@OptIn(ExperimentalComposeUiApi::class)
class GlassTabBarLensDesktopTest {
    @Test
    fun pressLensAcrossMidpointRendersContinuousGlassAndAccentIcons() {
        var style by mutableStateOf(MochiGlassStyle.Regular)
        val items = persistentListOf(
            MochiTabItem("目录") { tint -> Box(Modifier.size(18.dp).background(tint, CircleShape)) },
            MochiTabItem("组件") { tint -> Box(Modifier.size(18.dp).background(tint, CircleShape)) },
            MochiTabItem("导航") { tint -> Box(Modifier.size(18.dp).background(tint, CircleShape)) },
            MochiTabItem("外观") { tint -> Box(Modifier.size(18.dp).background(tint, CircleShape)) },
        )

        val scene = ImageComposeScene(width = 480, height = 180, density = Density(2f)) {
            MochiTheme(
                colors = lightColorScheme(),
                materials = mochiGlassMaterials(glass = MochiGlass(style = style)),
                systemBarAppearance = false,
            ) {
                MochiTabScaffold(
                    items = items,
                    adaptiveNavigation = false,
                    behavior = MochiTabBarDefaults.iconOnlyBehavior(),
                ) {
                    Box(Modifier.fillMaxSize().background(Color(0xFFF2F2F7))) {
                        Row(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(22.dp)
                                .padding(horizontal = 8.dp),
                        ) {
                            Box(Modifier.weight(1f).fillMaxHeight().background(Color(0xFF3C5B85)))
                            Spacer(Modifier.width(2.dp).fillMaxHeight().background(Color.White))
                            Box(Modifier.weight(1f).fillMaxHeight().background(Color(0xFF9CBDF1)))
                        }
                    }
                }
            }
        }

        try {
            var clock = 0L
            fun advance(frames: Int = 1) {
                repeat(frames) {
                    clock += 16_000_000L
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                }
            }

            for (currentStyle in listOf(MochiGlassStyle.Regular, MochiGlassStyle.Thick, MochiGlassStyle.Frosted)) {
                style = currentStyle
                advance(4)
                scene.sendPointerEvent(PointerEventType.Press, position = Offset(120f, 100f), timeMillis = clock / 1_000_000L)
                advance(14)
                scene.sendPointerEvent(PointerEventType.Move, position = Offset(240f, 100f), timeMillis = clock / 1_000_000L)
                advance(8)
                Snapshot.sendApplyNotifications()
                val pixels = scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }

                // 1. 透镜中心跨越 x=240（barGlass 半分辨率边界）处必须连续平滑，不得出现左灰右白的截断断崖
                var maxStepDelta = 0f
                for (x in 236 until 244) {
                    val a = pixels[x, 100]
                    val b = pixels[x + 1, 100]
                    val delta = max(max(abs(a.red - b.red), abs(a.green - b.green)), abs(a.blue - b.blue))
                    if (delta > maxStepDelta) maxStepDelta = delta
                }
                assertTrue(
                    "Expected smooth horizontal gradient across x=240 for $currentStyle, got maxStepDelta=$maxStepDelta",
                    maxStepDelta < 0.04f,
                )

                // 2. 静默背景源录制的选中色图标必须出现在透镜折射采样中
                var accentPixels = 0
                for (y in 80..120) {
                    for (x in 176..304) {
                        val c = pixels[x, y]
                        if (c.green > c.red + 0.14f && c.green > c.blue + 0.05f) {
                            accentPixels++
                        }
                    }
                }
                assertTrue(
                    "Expected refracted accent icon pixels inside lens for $currentStyle, got $accentPixels",
                    accentPixels > 200,
                )

                // 3. 透镜两侧的底栏玻璃本体不得丢失（覆盖在左半深蓝条上方 y=144, x=140 处应明显亮于裸深蓝 #3C5B85）
                val barOverDarkBlue = pixels[140, 144]
                assertTrue(
                    "Expected main tab bar glass body over dark blue strip for $currentStyle, got $barOverDarkBlue",
                    barOverDarkBlue.red > 0.45f && barOverDarkBlue.green > 0.50f && barOverDarkBlue.blue > 0.62f,
                )

                scene.sendPointerEvent(PointerEventType.Release, position = Offset(240f, 100f), timeMillis = clock / 1_000_000L)
                advance(40)
            }
        } finally {
            scene.close()
        }
    }
}
