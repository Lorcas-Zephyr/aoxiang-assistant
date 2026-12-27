// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiScrollEdge
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiTopBarStyle
import ui.feice.mochi.theme.lightColorScheme

@OptIn(ExperimentalComposeUiApi::class)
class WideTopBarRailSeamDesktopTest {
    @Test
    fun scrolledTopBarMaterialSpansAcrossDockedRailWithoutSeamAndRailStartsBelowTopBar() {
        var firstRailIconTop = Float.NaN
        val canvasColor = Color(0xFFF2F2F7)
        val items = persistentListOf(
            MochiTabItem("目录") { tint ->
                Box(
                    Modifier
                        .size(20.dp)
                        .onGloballyPositioned { firstRailIconTop = it.boundsInRoot().top }
                        .background(tint, CircleShape),
                )
            },
            MochiTabItem("外观") { tint -> Box(Modifier.size(20.dp).background(tint, CircleShape)) },
        )

        val scrollState = ScrollState(initial = 0)
        val scene = ImageComposeScene(width = 960, height = 540, density = Density(1f)) {
            MochiTheme(
                colors = lightColorScheme(),
                materials = MochiMaterials(
                    scrollEdge = MochiScrollEdge(style = MochiTopBarStyle.Frosted),
                ),
                systemBarAppearance = false,
            ) {
                MochiTabScaffold(items = items, background = canvasColor) {
                    MochiCompactTitleScaffold(
                        title = "组件目录",
                        scrollState = scrollState,
                        background = canvasColor,
                    ) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                            repeat(16) { idx ->
                                MochiSurface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp)
                                        .height(64.dp),
                                    shape = MochiRoundedRectangle(20.dp),
                                    color = Color.White,
                                ) {
                                    Text("条目 $idx", Modifier.padding(16.dp))
                                }
                            }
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

            advance(6)
            // 1. 贴边侧栏首项必须排在 50dp 顶栏下方
            assertTrue(
                "Expected docked rail first item below 50px top bar, got top=$firstRailIconTop",
                firstRailIconTop >= 58f,
            )

            // 2. 向下滚动右侧正文列表 240px，触发顶栏磨砂材质与底边细线完全显出
            scrollState.dispatchRawDelta(240f)
            advance(6)

            val pixels = scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }
            // 侧栏宽 88px：比较接缝左侧 x=76（侧栏顶上）与右侧 x=96（正文左侧留白顶上）
            val leftFill = pixels[76, 24]
            val rightFill = pixels[96, 24]
            // 磨砂顶栏在浅色下会朝白色提亮，应明显亮于裸画布 #F2F2F7 (red ≈ 0.949)
            assertTrue(
                "Expected frosted top bar tint over rail area to be brighter than raw canvas, got $leftFill",
                leftFill.red > canvasColor.red + 0.01f,
            )
            assertTrue(
                "Expected zero vertical seam at x=88 in top bar fill: left=$leftFill right=$rightFill",
                abs(leftFill.red - rightFill.red) < 0.01f &&
                    abs(leftFill.green - rightFill.green) < 0.01f &&
                    abs(leftFill.blue - rightFill.blue) < 0.01f,
            )

            // 顶栏底边 1px 细线（y=49）同样应横跨 x=76 与 x=96 无断口，且暗于上方 y=24 填充色
            val leftHairline = pixels[76, 49]
            val rightHairline = pixels[96, 49]
            assertTrue(
                "Expected bottom hairline over rail area at y=49, got hairline=$leftHairline vs fill=$leftFill",
                leftHairline.red < leftFill.red - 0.02f,
            )
            assertTrue(
                "Expected continuous bottom hairline across x=88: left=$leftHairline right=$rightHairline",
                abs(leftHairline.red - rightHairline.red) < 0.01f &&
                    abs(leftHairline.green - rightHairline.green) < 0.01f &&
                    abs(leftHairline.blue - rightHairline.blue) < 0.01f,
            )
        } finally {
            scene.close()
        }
    }
}
