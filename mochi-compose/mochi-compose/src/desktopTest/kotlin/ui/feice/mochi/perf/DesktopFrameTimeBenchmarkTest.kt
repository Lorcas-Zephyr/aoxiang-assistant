// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.perf

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.glass.MochiGlassSurface
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiScrollEdge
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiTopBarStyle
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

@OptIn(ExperimentalComposeUiApi::class)
class DesktopFrameTimeBenchmarkTest {
    private val tabs = persistentListOf(
        MochiTabItem("组件") { tint -> Box(Modifier.size(18.dp).background(tint, CircleShape)) },
        MochiTabItem("效果") { tint -> Box(Modifier.size(18.dp).background(tint, CircleShape)) },
        MochiTabItem("导航") { tint -> Box(Modifier.size(18.dp).background(tint, CircleShape)) },
        MochiTabItem("主题") { tint -> Box(Modifier.size(18.dp).background(tint, CircleShape)) },
    )

    @Test
    fun benchmarkDesktopScrollBlurAndLiquidGlassFrameTimes() {
        val gradStats = measureScrollScene(
            name = "gradient_edge_scroll",
            width = 960,
            height = 600,
            adaptiveNavigation = true,
            materials = MochiMaterials(scrollEdge = MochiScrollEdge(style = MochiTopBarStyle.GradientBlur)),
        )
        val glassScrollStats = measureScrollScene(
            name = "glass_topbar_bottombar_scroll",
            width = 480,
            height = 720,
            adaptiveNavigation = false,
            materials = mochiGlassMaterials(
                glass = MochiGlass(style = MochiGlassStyle.Regular),
                scrollEdge = MochiScrollEdge(style = MochiTopBarStyle.GradientBlur),
            ),
        )
        val glassDragStats = measureGlassTabDragScene(
            name = "glass_tab_lens_drag",
            width = 480,
            height = 360,
        )
        val glassSteadyStats = measureSteadyGlassSiblingRepaintScene(
            name = "glass_steady_sibling_repaint",
            width = 480,
            height = 720,
        )

        assertTrue("Expected positive median frame time", gradStats.first > 0.0)
        assertTrue("Expected positive median frame time", glassScrollStats.first > 0.0)
        assertTrue("Expected positive median frame time", glassDragStats.first > 0.0)
        assertTrue("Expected positive median frame time", glassSteadyStats.first > 0.0)
    }

    @Test
    fun sharedPyramidCroppedTopBarButtonSamplesColorfulBackdrop() {
        val scrollState = ScrollState(initial = 0)
        val scene = ImageComposeScene(width = 640, height = 360, density = Density(1.5f)) {
            MochiTheme(
                colors = lightColorScheme(),
                materials = mochiGlassMaterials(
                    glass = MochiGlass(style = MochiGlassStyle.Regular),
                    scrollEdge = MochiScrollEdge(style = MochiTopBarStyle.GradientBlur),
                ),
                systemBarAppearance = false,
            ) {
                MochiTabScaffold(items = tabs, adaptiveNavigation = false) {
                    MochiCompactTitleScaffold(
                        title = "裁剪测试",
                        scrollState = scrollState,
                        actions = {
                            MochiBarButton(text = "筛选", onClick = {})
                        },
                    ) {
                        Box(Modifier.fillMaxWidth().height(600.dp).background(Color(0xFF1F6FEB)))
                    }
                }
            }
        }
        try {
            var clock = 0L
            repeat(6) {
                scrollState.dispatchRawDelta(24f)
                clock += 16_666_667L
                Snapshot.sendApplyNotifications()
                scene.render(clock).close()
            }
            val pixels = scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }
            // 右上角窄胶囊按钮命中宽共享金字塔的局部裁剪分支，其内部折射底色应保留显著蓝色分量且绝不为透明黑
            var tintedGlassPixels = 0
            for (y in 20..56) {
                for (x in 520..616) {
                    val c = pixels[x, y]
                    if (c.blue > c.red + 0.12f && c.blue > 0.45f) {
                        tintedGlassPixels++
                    }
                }
            }
            assertTrue(
                "Expected cropped top-bar glass button to refract blue backdrop from baked shared pyramid, got $tintedGlassPixels",
                tintedGlassPixels > 200,
            )
        } finally {
            scene.close()
        }
    }

    @Test
    fun bottomEdgePartiallyVisibleGlassPreservesBlurredAtlas() {
        val scene = ImageComposeScene(width = 360, height = 240, density = Density(1.5f)) {
            MochiTheme(
                colors = lightColorScheme(),
                materials = mochiGlassMaterials(glass = MochiGlass(style = MochiGlassStyle.Regular)),
                systemBarAppearance = false,
            ) {
                val backdrop = rememberMochiBackdrop(Color(0xFF1F6FEB))
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop).background(Color(0xFF1F6FEB)))
                    // 仅顶边 28dp 露在窗口底边内、下半部分（含金字塔第二行 y = bh + 2）超出窗口底边，验证裁剪后仍不采样透明黑
                    MochiGlassSurface(
                        backdrop = backdrop,
                        cornerRadius = 24.dp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .offset(y = 92.dp)
                            .width(200.dp)
                            .height(120.dp),
                    ) {}
                }
            }
        }
        try {
            var clock = 16_666_667L
            Snapshot.sendApplyNotifications()
            scene.render(clock).close()
            clock += 16_666_667L
            val pixels = scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }
            val sample = pixels[180, 224]
            assertTrue(
                "Expected bottom-clipped glass to sample blue backdrop rather than transparent black, got $sample",
                sample.blue > 0.45f && sample.blue > sample.red + 0.12f,
            )
        } finally {
            scene.close()
        }
    }

    @Test
    fun scrollingUpdatesTopEdgeBlurAndBottomGlassTabBarLive() {
        val scrollState = ScrollState(initial = 0)
        val scene = ImageComposeScene(width = 480, height = 540, density = Density(1.5f)) {
            MochiTheme(
                colors = lightColorScheme(),
                materials = mochiGlassMaterials(
                    glass = MochiGlass(style = MochiGlassStyle.Regular),
                    scrollEdge = MochiScrollEdge(style = MochiTopBarStyle.GradientBlur),
                ),
                systemBarAppearance = false,
            ) {
                MochiTabScaffold(items = tabs, adaptiveNavigation = false, collapseOnScroll = false) {
                    MochiCompactTitleScaffold(title = "实时刷新", scrollState = scrollState) {
                        Column(Modifier.fillMaxWidth()) {
                            Box(Modifier.fillMaxWidth().height(96.dp).background(Color(0xFFD93829)))
                            Box(Modifier.fillMaxWidth().height(260.dp).background(Color(0xFF1F6FEB)))
                            Box(Modifier.fillMaxWidth().height(480.dp).background(Color(0xFF1D624E)))
                        }
                    }
                }
            }
        }
        try {
            var clock = 16_666_667L
            // 起点设在正文中心区（y = 320px，远离顶栏 y < 93px 与底部标签栏 y > 408px）
            var touchY = 320f
            fun renderNow() = scene.render(clock)
            Snapshot.sendApplyNotifications()
            renderNow().close()

            // 按下并向上拖动 110px（越过触摸阈值后滚动约 83px），让红色块滚入顶栏下方，底栏位于蓝色块上方
            scene.sendPointerEvent(
                PointerEventType.Press,
                position = Offset(240f, touchY),
                timeMillis = clock / 1_000_000L,
                type = PointerType.Touch,
            )
            repeat(5) {
                clock += 16_666_667L
                touchY -= 22f
                scene.sendPointerEvent(
                    PointerEventType.Move,
                    position = Offset(240f, touchY),
                    timeMillis = clock / 1_000_000L,
                    type = PointerType.Touch,
                )
                Snapshot.sendApplyNotifications()
                renderNow().close()
            }
            val beforeScroll = renderNow().use { it.toComposeImageBitmap().toPixelMap() }
            val topBefore = beforeScroll[80, 36]
            val bottomBefore = beforeScroll[240, 488]

            // 继续向上拖动 200px，让蓝色块滚入顶栏下方、绿色块滚入底栏下方，验证顶栏模糊与底栏玻璃均实时刷新不冻结
            repeat(10) {
                clock += 16_666_667L
                touchY -= 20f
                scene.sendPointerEvent(
                    PointerEventType.Move,
                    position = Offset(240f, touchY),
                    timeMillis = clock / 1_000_000L,
                    type = PointerType.Touch,
                )
                Snapshot.sendApplyNotifications()
                renderNow().close()
            }
            val afterScroll = renderNow().use { it.toComposeImageBitmap().toPixelMap() }
            val topAfter = afterScroll[80, 36]
            val bottomAfter = afterScroll[240, 488]
            clock += 100_000_000L
            scene.sendPointerEvent(
                PointerEventType.Move,
                position = Offset(240f, touchY),
                timeMillis = clock / 1_000_000L,
                type = PointerType.Touch,
            )
            scene.sendPointerEvent(
                PointerEventType.Release,
                position = Offset(240f, touchY),
                timeMillis = clock / 1_000_000L,
                type = PointerType.Touch,
            )
            repeat(12) {
                clock += 20_000_000L
                Snapshot.sendApplyNotifications()
                renderNow().close()
            }

            assertTrue(
                "Expected top bar blur to shift from red toward blue on scroll: before=$topBefore, after=$topAfter",
                topBefore.red > topBefore.blue && topAfter.blue > topBefore.blue + 0.12f,
            )
            assertTrue(
                "Expected bottom glass tab bar to update backdrop on scroll: before=$bottomBefore, after=$bottomAfter",
                kotlin.math.abs(bottomAfter.blue - bottomBefore.blue) + kotlin.math.abs(bottomAfter.green - bottomBefore.green) > 0.06f,
            )
        } finally {
            scene.close()
        }
    }

    private fun measureScrollScene(
        name: String,
        width: Int,
        height: Int,
        adaptiveNavigation: Boolean,
        materials: MochiMaterials,
    ): Pair<Double, Double> {
        val scrollState = ScrollState(initial = 0)
        val scene = ImageComposeScene(width = width, height = height, density = Density(1.5f)) {
            MochiTheme(
                colors = lightColorScheme(),
                materials = materials,
                systemBarAppearance = false,
            ) {
                MochiTabScaffold(items = tabs, adaptiveNavigation = adaptiveNavigation) {
                    MochiCompactTitleScaffold(
                        title = "组件目录",
                        scrollState = scrollState,
                        actions = {
                            MochiBarButton(text = "筛选", onClick = {})
                        },
                    ) {
                        RichCardList()
                    }
                }
            }
        }
        try {
            val centerX = width * 0.5f
            var touchY = height * 0.55f
            var clock = 0L
            clock += 16_666_667L
            Snapshot.sendApplyNotifications()
            scene.render(clock).close()
            scene.sendPointerEvent(
                PointerEventType.Press,
                position = Offset(centerX, touchY),
                timeMillis = clock / 1_000_000L,
                type = PointerType.Touch,
            )
            fun stepScroll(delta: Float): Long {
                clock += 16_666_667L
                touchY -= delta
                scene.sendPointerEvent(
                    PointerEventType.Move,
                    position = Offset(centerX, touchY),
                    timeMillis = clock / 1_000_000L,
                    type = PointerType.Touch,
                )
                Snapshot.sendApplyNotifications()
                val t0 = System.nanoTime()
                scene.render(clock).close()
                return System.nanoTime() - t0
            }

            // 预热 40 帧（覆盖首屏渐进模糊 0 -> maxSigma 爬坡与稳态滚动）
            for (i in 0 until 40) {
                stepScroll(if ((i / 20) % 2 == 0) 6f else -6f)
            }
            stepScroll(0f)

            // 实测 120 帧（含顶部边缘模糊渐入段 + 持续列表滚动段）
            val samplesNs = LongArray(120)
            for (i in 0 until 120) {
                val delta = if ((i / 60) % 2 == 0) 4f else -4f
                samplesNs[i] = stepScroll(delta)
            }
            clock += 100_000_000L
            scene.sendPointerEvent(
                PointerEventType.Move,
                position = Offset(centerX, touchY),
                timeMillis = clock / 1_000_000L,
                type = PointerType.Touch,
            )
            scene.sendPointerEvent(
                PointerEventType.Release,
                position = Offset(centerX, touchY),
                timeMillis = clock / 1_000_000L,
                type = PointerType.Touch,
            )
            repeat(12) {
                clock += 20_000_000L
                Snapshot.sendApplyNotifications()
                scene.render(clock).close()
            }
            return reportStats(name, samplesNs)
        } finally {
            scene.close()
        }
    }

    private fun measureGlassTabDragScene(name: String, width: Int, height: Int): Pair<Double, Double> {
        val scrollState = ScrollState(initial = 120)
        val scene = ImageComposeScene(width = width, height = height, density = Density(1.5f)) {
            MochiTheme(
                colors = lightColorScheme(),
                materials = mochiGlassMaterials(glass = MochiGlass(style = MochiGlassStyle.Regular)),
                systemBarAppearance = false,
            ) {
                MochiTabScaffold(items = tabs, adaptiveNavigation = false) {
                    MochiCompactTitleScaffold(title = "液态玻璃", scrollState = scrollState) {
                        RichCardList()
                    }
                }
            }
        }
        try {
            var clock = 0L
            val barY = height - 48f
            fun renderTimed(): Long {
                clock += 16_666_667L
                Snapshot.sendApplyNotifications()
                val t0 = System.nanoTime()
                scene.render(clock).close()
                return System.nanoTime() - t0
            }

            repeat(10) { renderTimed() }
            scene.sendPointerEvent(PointerEventType.Press, position = Offset(90f, barY), timeMillis = clock / 1_000_000L)
            for (i in 0 until 30) {
                val x = 90f + (i % 30) * 10f
                scene.sendPointerEvent(PointerEventType.Move, position = Offset(x, barY), timeMillis = clock / 1_000_000L)
                renderTimed()
            }

            val samplesNs = LongArray(120)
            for (i in 0 until 120) {
                val phase = i % 60
                val t = if (phase < 30) phase / 30f else (60 - phase) / 30f
                val x = 90f + t * 300f
                scene.sendPointerEvent(PointerEventType.Move, position = Offset(x, barY), timeMillis = clock / 1_000_000L)
                samplesNs[i] = renderTimed()
            }
            scene.sendPointerEvent(PointerEventType.Release, position = Offset(240f, barY), timeMillis = clock / 1_000_000L)
            return reportStats(name, samplesNs)
        } finally {
            scene.close()
        }
    }

    private fun measureSteadyGlassSiblingRepaintScene(name: String, width: Int, height: Int): Pair<Double, Double> {
        val scrollState = ScrollState(initial = 120)
        val tick = androidx.compose.runtime.mutableIntStateOf(0)
        val scene = ImageComposeScene(width = width, height = height, density = Density(1.5f)) {
            MochiTheme(
                colors = lightColorScheme(),
                materials = mochiGlassMaterials(
                    glass = MochiGlass(style = MochiGlassStyle.Regular),
                    scrollEdge = MochiScrollEdge(style = MochiTopBarStyle.GradientBlur),
                ),
                systemBarAppearance = false,
            ) {
                Box {
                    MochiTabScaffold(items = tabs, adaptiveNavigation = false) {
                        MochiCompactTitleScaffold(
                            title = "稳态悬停",
                            scrollState = scrollState,
                            actions = {
                                MochiBarButton(text = "筛选", onClick = {})
                            },
                        ) {
                            RichCardList()
                        }
                    }
                    // 模拟窗口标题栏/侧栏悬停高亮或浮层光标闪烁触发重绘（底层页面背景源未变）
                    Box(
                        Modifier
                            .padding(top = 14.dp, start = 16.dp)
                            .size(12.dp)
                            .background(if (tick.intValue % 2 == 0) Color(0xFF1F6FEB) else Color(0xFF3C5B85), CircleShape),
                    )
                }
            }
        }
        try {
            var clock = 0L
            fun renderTick(): Long {
                tick.intValue++
                clock += 16_666_667L
                Snapshot.sendApplyNotifications()
                val t0 = System.nanoTime()
                scene.render(clock).close()
                return System.nanoTime() - t0
            }
            repeat(20) { renderTick() }
            val samplesNs = LongArray(80)
            for (i in 0 until 80) {
                samplesNs[i] = renderTick()
            }
            return reportStats(name, samplesNs)
        } finally {
            scene.close()
        }
    }

    private fun reportStats(name: String, samplesNs: LongArray): Pair<Double, Double> {
        val sorted = samplesNs.sortedArray()
        val p50 = sorted[sorted.size / 2] / 1_000_000.0
        val p95 = sorted[(sorted.size * 95) / 100] / 1_000_000.0
        val mean = samplesNs.average() / 1_000_000.0
        println(
            "BENCH_DESKTOP_FRAME [$name]: mean=${"%.2f".format(mean)}ms, p50=${"%.2f".format(p50)}ms, p95=${"%.2f".format(p95)}ms",
        )
        return p50 to p95
    }
}

@Composable
private fun RichCardList() {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        val palette = listOf(Color(0xFF3C5B85), Color(0xFF1D624E), Color(0xFFB85D3B), Color(0xFF6B4E9B))
        repeat(24) { idx ->
            MochiSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .height(64.dp),
                shape = MochiRoundedRectangle(20.dp),
                color = Color.White,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(36.dp).background(palette[idx % palette.size], MochiRoundedRectangle(10.dp)))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("高性能桌面组件卡片 #$idx")
                        Text("滚动模糊与液态玻璃取样负载测试", color = Color(0xFF6E6E73))
                    }
                }
            }
        }
    }
}
