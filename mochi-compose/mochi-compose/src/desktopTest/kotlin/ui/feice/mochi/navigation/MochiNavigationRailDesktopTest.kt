// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.basic.MochiTabBarColors
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.MochiControlPalette
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme

@OptIn(ExperimentalComposeUiApi::class)
class MochiNavigationRailDesktopTest {
    @Test
    fun dockedRailTopAlignsIntegratesCanvasSupportsGroupDividersFooterAndSmoothFloatingTransition() {
        var selected by mutableIntStateOf(0)
        var footerClicks by mutableIntStateOf(0)
        var style by mutableStateOf(MochiNavigationRailStyle.Docked)
        val itemCentersY = FloatArray(4)
        var footerBounds = Rect.Zero
        var canvasColor = Color.Unspecified
        var expectedIndicatorColor = Color.Unspecified

        val destinations = persistentListOf(
            MochiTabItem("主页") { tint ->
                Box(
                    Modifier
                        .size(20.dp)
                        .onGloballyPositioned { itemCentersY[0] = it.boundsInRoot().center.y }
                        .background(tint, CircleShape),
                )
            },
            MochiTabItem("发现") { tint ->
                Box(
                    Modifier
                        .size(20.dp)
                        .onGloballyPositioned { itemCentersY[1] = it.boundsInRoot().center.y }
                        .background(tint, CircleShape),
                )
            },
            MochiTabItem("资料库") { tint ->
                Box(
                    Modifier
                        .size(20.dp)
                        .onGloballyPositioned { itemCentersY[2] = it.boundsInRoot().center.y }
                        .background(tint, CircleShape),
                )
            },
            MochiTabItem("收藏") { tint ->
                Box(
                    Modifier
                        .size(20.dp)
                        .onGloballyPositioned { itemCentersY[3] = it.boundsInRoot().center.y }
                        .background(tint, CircleShape),
                )
            },
        )
        val settingsItem = MochiTabItem("设置") { tint -> Box(Modifier.size(20.dp).background(tint, CircleShape)) }

        val scene = ImageComposeScene(width = 720, height = 540, density = Density(1f)) {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                val bg = MochiDefaults.groupedBackground()
                canvasColor = bg
                expectedIndicatorColor = MochiTabBarDefaults.colors().indicator
                Row(Modifier.fillMaxSize().background(bg)) {
                    MochiNavigationRail(
                        items = destinations,
                        selectedIndex = selected,
                        onSelect = { selected = it },
                        style = style,
                        dividersAfter = setOf(1),
                        footer = {
                            MochiNavigationRailItem(
                                item = settingsItem,
                                onClick = { footerClicks++ },
                                modifier = Modifier.onGloballyPositioned { footerBounds = it.boundsInRoot() },
                            )
                        },
                    )
                    Box(Modifier.fillMaxSize())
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

            advance(4)
            val dockedTopIconY = itemCentersY[0]
            val gap01 = itemCentersY[1] - itemCentersY[0]
            val gap12 = itemCentersY[2] - itemCentersY[1]
            val gap23 = itemCentersY[3] - itemCentersY[2]

            // 1. 默认 Docked + Pill + 仅选中项显示文字 + 实心：首项顶部对齐且图标上移让出标签、分组分隔线拉开间距、底部固定项贴近底端
            assertTrue("Expected top-aligned first icon in Docked style, got y=$dockedTopIconY", dockedTopIconY < 45f)
            assertTrue("Expected selected item 0 icon shifted up vs centered unselected items ($gap01 > $gap23 + 6)", gap01 > gap23 + 6f)
            assertTrue("Expected divider gap between item 1 and 2 ($gap12 > $gap23 + 12)", gap12 > gap23 + 12f)
            assertTrue("Expected footer pinned near bottom, got $footerBounds", footerBounds.bottom > 500f)

            // 2. 像素断言：贴边空白区与画布底色一致，首项实心 56×32dp Pill 与底栏 indicator 同色且仅包裹图标，无阴影无描边
            val dockedPixels = scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }
            val railEmptyBg = dockedPixels[44, 380]
            assertTrue(
                "Expected docked rail background integrated with page canvas, got $railEmptyBg vs $canvasColor",
                colorDiff(railEmptyBg, canvasColor) < 0.02f,
            )
            val pillInnerSample = dockedPixels[26, dockedTopIconY.roundToInt()]
            val pillLabelBelowSample = dockedPixels[22, (dockedTopIconY + 24f).roundToInt()]
            val pillOutsideLeftSample = dockedPixels[12, dockedTopIconY.roundToInt()]
            assertTrue(
                "Expected default Pill indicator to match MochiTabBarDefaults.colors().indicator, got $pillInnerSample vs $expectedIndicatorColor",
                colorDiff(pillInnerSample, expectedIndicatorColor) < 0.025f,
            )
            assertTrue(
                "Expected 56×32dp Pill not to cover label area below icon and to cast zero contact shadow, got $pillLabelBelowSample vs $canvasColor",
                colorDiff(pillLabelBelowSample, canvasColor) < 0.02f,
            )
            assertTrue(
                "Expected zero border/shadow outside Pill left edge, got $pillOutsideLeftSample vs $canvasColor",
                colorDiff(pillOutsideLeftSample, canvasColor) < 0.015f,
            )
            val unselectedBgSample = dockedPixels[24, itemCentersY[1].roundToInt()]
            assertTrue(
                "Expected unselected item to have no background block, got $unselectedBgSample vs $canvasColor",
                colorDiff(unselectedBgSample, canvasColor) < 0.02f,
            )

            // 3. 跨分组分隔线竖向拖选能精确选中索引 2（「资料库」）
            scene.sendPointerEvent(PointerEventType.Press, position = Offset(44f, itemCentersY[0]), timeMillis = clock / 1_000_000L)
            advance(2)
            for (stepIdx in 1..10) {
                val y = itemCentersY[0] + (itemCentersY[2] - itemCentersY[0]) * (stepIdx / 10f)
                scene.sendPointerEvent(PointerEventType.Move, position = Offset(44f, y), timeMillis = clock / 1_000_000L)
                advance(2)
            }
            scene.sendPointerEvent(PointerEventType.Release, position = Offset(44f, itemCentersY[2]), timeMillis = clock / 1_000_000L)
            advance(24)
            assertEquals(2, selected)

            // 4. 点击底部固定项独立触发，不篡改主导航选中项
            val footerCenter = footerBounds.center
            scene.sendPointerEvent(PointerEventType.Press, position = footerCenter, timeMillis = clock / 1_000_000L)
            advance(1)
            scene.sendPointerEvent(PointerEventType.Release, position = footerCenter, timeMillis = clock / 1_000_000L)
            advance(4)
            assertEquals(1, footerClicks)
            assertEquals(2, selected)

            // 5. Docked -> Floating 平滑过渡：前几帧处于中间位置（不瞬切），收束后垂直居中并画出浮起容器底色
            style = MochiNavigationRailStyle.Floating
            advance(5)
            val midFloatingTopY = itemCentersY[0]
            advance(35)
            val settledFloatingTopY = itemCentersY[0]
            assertTrue(
                "Expected smooth Docked->Floating transition without instant snap: docked=$dockedTopIconY mid=$midFloatingTopY settled=$settledFloatingTopY",
                midFloatingTopY > dockedTopIconY + 2f && midFloatingTopY < settledFloatingTopY - 10f,
            )
            assertTrue(
                "Expected settled Floating style to center items vertically, got y=$settledFloatingTopY vs docked=$dockedTopIconY",
                settledFloatingTopY > dockedTopIconY + 60f,
            )
            val floatingPixels = scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }
            val floatingCardPixel = floatingPixels[14, itemCentersY[0].roundToInt()]
            assertTrue(
                "Expected elevated Floating container distinct from page canvas, got $floatingCardPixel vs $canvasColor",
                colorDiff(floatingCardPixel, canvasColor) > 0.015f,
            )
        } finally {
            scene.close()
        }
    }

    @Test
    fun darkSolidAndNonSolidModesCrossItemInterruptionAndAllModeSwitchesAnimateSmoothly() {
        var selected by mutableIntStateOf(0)
        var indicator by mutableStateOf(MochiNavigationRailIndicator.Tile)
        var solidSelected by mutableStateOf(true)
        var behavior by mutableStateOf(MochiTabBarDefaults.behavior())
        val rowBounds = Array(4) { Rect.Zero }
        var filledSelectedCalls by mutableIntStateOf(0)
        var darkCanvas = Color.Unspecified
        var expectedDarkIndicator = Color.Unspecified

        fun makeItem(index: Int, title: String): MochiTabItem = MochiTabItem(
            label = title,
            selectedIcon = { tint ->
                if (index == selected) filledSelectedCalls++
                Box(Modifier.size(20.dp).background(tint, CircleShape))
            },
            icon = { tint ->
                Box(Modifier.size(20.dp).background(tint))
            },
        )

        val scene = ImageComposeScene(width = 640, height = 480, density = Density(1f)) {
            MochiTheme(colors = darkColorScheme(), systemBarAppearance = false) {
                val bg = MochiDefaults.groupedBackground()
                darkCanvas = bg
                expectedDarkIndicator = MochiTabBarDefaults.colors().indicator
                val items = persistentListOf(
                    makeItem(0, "组件"),
                    makeItem(1, "效果"),
                    makeItem(2, "导航"),
                    makeItem(3, "主题"),
                )
                Row(Modifier.fillMaxSize().background(bg)) {
                    MochiNavigationRail(
                        items = items,
                        selectedIndex = selected,
                        onSelect = { selected = it },
                        behavior = behavior,
                        indicator = indicator,
                        solidSelected = solidSelected,
                    )
                    // 用辅助定位列读取侧栏对应四格的纵向中心：直接通过语义树读取 Role.Tab 节点的真实窗口坐标
                    Box(Modifier.fillMaxSize())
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

            fun refreshTabBounds() {
                val tabs = mutableListOf<SemanticsNode>()
                for (owner in scene.semanticsOwners) {
                    val queue = ArrayDeque<SemanticsNode>()
                    queue.add(owner.unmergedRootSemanticsNode)
                    while (queue.isNotEmpty()) {
                        val node = queue.removeFirst()
                        if (node.config.getOrNull(SemanticsProperties.Selected) != null) {
                            tabs += node
                        }
                        queue.addAll(node.children)
                    }
                }
                tabs.sortBy { it.boundsInWindow.top }
                assertEquals(4, tabs.size)
                for (i in 0 until 4) {
                    rowBounds[i] = tabs[i].boundsInWindow
                }
            }

            fun clickTab(index: Int) {
                val center = rowBounds[index].center
                scene.sendPointerEvent(PointerEventType.Press, position = center, timeMillis = clock / 1_000_000L)
                advance(1)
                scene.sendPointerEvent(PointerEventType.Release, position = center, timeMillis = clock / 1_000_000L)
                advance(1)
            }

            // 沿 x=29（位于 Tile [12..76] 直边区且避开中心 [34..54] 图标）扫描高于深色画布亮度的选中块垂直跨度与中心 Y
            fun measureIndicatorBand(pixels: PixelMap): Pair<Float, Float> {
                var minY = Int.MAX_VALUE
                var maxY = Int.MIN_VALUE
                for (y in 2 until pixels.height - 2) {
                    val c = pixels[29, y]
                    if (colorDiff(c, darkCanvas) > 0.035f) {
                        if (y < minY) minY = y
                        if (y > maxY) maxY = y
                    }
                }
                assertTrue("Expected visible indicator band on rail", minY <= maxY)
                return ((minY + maxY) * 0.5f) to (maxY - minY + 1).toFloat()
            }

            advance(6)
            refreshTabBounds()

            // 1. 深色默认实心选中态：比画布亮一档的实色圆角方块 + 调用实心 selectedIcon
            val darkSolidPixels = scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }
            val (restCenter0, restSpan0) = measureIndicatorBand(darkSolidPixels)
            assertTrue("Expected solid Tile height >= 56px with label, got $restSpan0", restSpan0 >= 56f)
            assertTrue("Expected solidSelected=true to render filled selectedIcon", filledSelectedCalls > 0)
            val solidTilePixel = darkSolidPixels[24, rowBounds[0].center.y.roundToInt()]
            assertTrue(
                "Expected dark solid Tile to match MochiTabBarDefaults.colors().indicator ($expectedDarkIndicator), got $solidTilePixel vs canvas $darkCanvas",
                colorDiff(solidTilePixel, expectedDarkIndicator) < 0.025f && colorDiff(solidTilePixel, darkCanvas) > 0.04f,
            )

            // 2. 跨多项点击（0 -> 3）+ 半途打断改点 1：跨项飞行中有形变拉伸，打断帧零回抽并平滑折返至 1
            clickTab(3)
            assertEquals(3, selected)
            advance(5)
            val midFlightTo3Pixels = scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }
            val (midCenterTo3, midSpanTo3) = measureIndicatorBand(midFlightTo3Pixels)
            assertTrue(
                "Expected indicator moving downward toward tab 3 ($midCenterTo3 > $restCenter0 + 25)",
                midCenterTo3 > restCenter0 + 25f && midCenterTo3 < rowBounds[3].center.y - 20f,
            )
            assertTrue(
                "Expected cross-item spring stretch during multi-tab flight (span=$midSpanTo3 vs rest=$restSpan0)",
                midSpanTo3 > restSpan0 + 2f,
            )

            // 在飞向 3 的半途立即点击 1 打断
            val preInterruptCenter = midCenterTo3
            scene.sendPointerEvent(PointerEventType.Press, position = rowBounds[1].center, timeMillis = clock / 1_000_000L)
            advance(1)
            val pressFrameCenter = measureIndicatorBand(
                scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() },
            ).first
            scene.sendPointerEvent(PointerEventType.Release, position = rowBounds[1].center, timeMillis = clock / 1_000_000L)
            advance(1)
            val postReleaseCenter = measureIndicatorBand(
                scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() },
            ).first
            assertEquals(1, selected)
            assertTrue(
                "Mid-flight interruption must not snap or teleport (>45px jump in 1 frame): pre=$preInterruptCenter press=$pressFrameCenter post=$postReleaseCenter",
                abs(pressFrameCenter - preInterruptCenter) < 45f && abs(postReleaseCenter - pressFrameCenter) < 45f,
            )
            advance(35)
            val settledAt1Center = measureIndicatorBand(
                scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() },
            ).first
            assertTrue(
                "Expected indicator settled on tab 1 (${rowBounds[1].center.y}), got $settledAt1Center",
                abs(settledAt1Center - rowBounds[1].center.y) < 3.5f,
            )

            // 3. 高频连续点击（1 -> 2 -> 3 -> 0，每 2 帧切一次）始终即时响应并稳定收束
            for (next in listOf(2, 3, 0)) {
                clickTab(next)
                assertEquals(next, selected)
                advance(2)
            }
            advance(35)
            val backAt0Center = measureIndicatorBand(
                scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() },
            ).first
            assertTrue("Expected indicator settled back on tab 0, got $backAt0Center", abs(backAt0Center - restCenter0) < 3.5f)

            // 4. Tile -> Pill 平滑切换：中间帧高度介于方块与胶囊之间，收束后只包住上方图标、下方文字区恢复画布底色
            indicator = MochiNavigationRailIndicator.Pill
            advance(5)
            val midPillSpan = measureIndicatorBand(
                scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() },
            ).second
            advance(35)
            val pillPixels = scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }
            val settledPillSpan = measureIndicatorBand(pillPixels).second
            assertTrue(
                "Expected smooth Tile->Pill height transition: tile=$restSpan0 mid=$midPillSpan pill=$settledPillSpan",
                midPillSpan < restSpan0 - 2f && midPillSpan > settledPillSpan + 2f,
            )
            assertTrue("Expected settled Pill height around 32px, got $settledPillSpan", settledPillSpan in 26f..36f)
            val labelZoneInPill = pillPixels[24, (rowBounds[0].bottom - 12f).roundToInt()]
            assertTrue(
                "Expected label area below Pill to return to canvas background, got $labelZoneInPill vs $darkCanvas",
                colorDiff(labelZoneInPill, darkCanvas) < 0.025f,
            )
            indicator = MochiNavigationRailIndicator.Tile
            advance(35)

            // 5. solidSelected true -> false 平滑切换：底块平滑淡出至无底块透明（与画布一致），中间帧连续插值
            solidSelected = false
            advance(5)
            val midColorPixel = scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }[24, rowBounds[0].center.y.roundToInt()]
            advance(30)
            val nonSolidPixel = scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }[24, rowBounds[0].center.y.roundToInt()]
            assertTrue(
                "Expected solidSelected=false to draw no indicator block (matching canvas $darkCanvas), got $nonSolidPixel",
                colorDiff(nonSolidPixel, darkCanvas) < 0.02f,
            )
            assertTrue(
                "Expected smooth color transition between solid and non-solid indicator: solid=$solidTilePixel mid=$midColorPixel nonSolid=$nonSolidPixel",
                colorDiff(midColorPixel, solidTilePixel) > 0.005f && colorDiff(midColorPixel, nonSolidPixel) > 0.005f,
            )
            solidSelected = true
            advance(30)

            // 6. 文字三档平滑切换：全部 -> 仅选中 -> 仅图标（行高平滑过渡且无障碍描述保留）
            val allLabelRowHeight = rowBounds[0].height
            behavior = MochiTabBarDefaults.behavior(selectedLabelOnly = true)
            advance(30)
            behavior = MochiTabBarDefaults.iconOnlyBehavior()
            advance(5)
            refreshTabBounds()
            val midIconOnlyHeight = rowBounds[0].height
            advance(35)
            refreshTabBounds()
            val settledIconOnlyHeight = rowBounds[0].height
            assertTrue(
                "Expected smooth row-height transition to IconOnly: labeled=$allLabelRowHeight mid=$midIconOnlyHeight iconOnly=$settledIconOnlyHeight",
                midIconOnlyHeight < allLabelRowHeight - 0.5f && midIconOnlyHeight > settledIconOnlyHeight + 0.5f,
            )
            var foundAccessibleDesc: List<String>? = null
            for (owner in scene.semanticsOwners) {
                for (child in owner.unmergedRootSemanticsNode.children) {
                    val queue = ArrayDeque<SemanticsNode>()
                    queue.add(child)
                    while (queue.isNotEmpty()) {
                        val n = queue.removeFirst()
                        val desc = n.config.getOrNull(SemanticsProperties.ContentDescription)
                        if (desc != null && "组件" in desc) foundAccessibleDesc = desc
                        queue.addAll(n.children)
                    }
                }
            }
            assertNotNull("IconOnly rail must retain accessible contentDescription", foundAccessibleDesc)
        } finally {
            scene.close()
        }
    }

    @Test
    fun colorsMatchTabBarConcentricOuterRadiusZeroIndicatorShadowAndSingleItemPressGlowIsolation() {
        // 1. 默认预设与同心圆角几何推导公式防回归断言
        assertEquals(MochiNavigationRailIndicator.Pill, MochiNavigationRailDefaults.Indicator)
        assertTrue(MochiNavigationRailDefaults.behavior().selectedLabelOnly)
        assertTrue(MochiNavigationRailDefaults.behavior().showLabels)
        assertEquals(MochiNavigationRailDefaults.PillPreset, MochiNavigationRailDefaults.DefaultPreset)
        assertFalse(MochiNavigationRailDefaults.TilePreset.behavior.selectedLabelOnly)
        assertEquals(MochiNavigationRailStyle.Floating, MochiNavigationRailDefaults.FloatingPreset.style)
        assertFalse(MochiNavigationRailDefaults.IconOnlyPreset.behavior.showLabels)
        assertFalse(MochiNavigationRailDefaults.AccentOnlyPreset.solidSelected)

        // Tile: containerW=72 (88 - 2*8), indW=64 -> horizGap=4; topPad=2 + indTop=2 -> topGap=4; innerR=18 -> outerR=22
        assertEquals(
            22f,
            deriveConcentricOuterCornerPx(
                innerCornerRadiusPx = 18f,
                containerWidthPx = 72f,
                indicatorWidthPx = 64f,
                topPadPx = 2f,
                indicatorTopOffsetPx = 2f,
            ),
            0.001f,
        )
        // Labeled Pill (d547dfb 56×32): containerW=72, indW=56 -> horizGap=8; topPad=4 + indTop=4 -> topGap=8; innerR=16 -> outerR=24
        assertEquals(
            24f,
            deriveConcentricOuterCornerPx(
                innerCornerRadiusPx = 16f,
                containerWidthPx = 72f,
                indicatorWidthPx = 56f,
                topPadPx = 4f,
                indicatorTopOffsetPx = 4f,
            ),
            0.001f,
        )
        // IconOnly Pill (56×36): containerW=72, indW=56 -> horizGap=8; topPad=0 + indTop=8 -> topGap=8; innerR=18 -> outerR=26
        assertEquals(
            26f,
            deriveConcentricOuterCornerPx(
                innerCornerRadiusPx = 18f,
                containerWidthPx = 72f,
                indicatorWidthPx = 56f,
                topPadPx = 0f,
                indicatorTopOffsetPx = 8f,
            ),
            0.001f,
        )
        // 自定义侧栏宽度（如 containerW=84, indW=64 -> horizGap=10, topGap=10 -> outerR=28）：完全由运行时实际间距推导
        assertEquals(
            28f,
            deriveConcentricOuterCornerPx(
                innerCornerRadiusPx = 18f,
                containerWidthPx = 84f,
                indicatorWidthPx = 64f,
                topPadPx = 8f,
                indicatorTopOffsetPx = 2f,
            ),
            0.001f,
        )

        // 2. 侧栏与底栏配色同源断言（浅色、深色、Nothing 控件色板 tabSelected 覆盖、非实心模式）
        val nothingAccent = Color(0xFFD71921)
        val nothingPalette = MochiControlPalette(
            thumb = Color.White,
            tabSelected = nothingAccent,
        )
        var lightTabColors: MochiTabBarColors? = null
        var lightRailSolid: MochiTabBarColors? = null
        var lightRailAccentOnly: MochiTabBarColors? = null
        var darkTabColors: MochiTabBarColors? = null
        var darkRailSolid: MochiTabBarColors? = null
        var nothingTabColors: MochiTabBarColors? = null
        var nothingRailSolid: MochiTabBarColors? = null
        var nothingRailAccentOnly: MochiTabBarColors? = null

        val colorScene = ImageComposeScene(width = 64, height = 64, density = Density(1f)) {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                lightTabColors = MochiTabBarDefaults.colors()
                lightRailSolid = MochiNavigationRailDefaults.colors(solidSelected = true)
                lightRailAccentOnly = MochiNavigationRailDefaults.colors(solidSelected = false)
            }
            MochiTheme(colors = darkColorScheme(), systemBarAppearance = false) {
                darkTabColors = MochiTabBarDefaults.colors()
                darkRailSolid = MochiNavigationRailDefaults.colors(solidSelected = true)
                CompositionLocalProvider(LocalMochiControlPalette provides nothingPalette) {
                    nothingTabColors = MochiTabBarDefaults.colors()
                    nothingRailSolid = MochiNavigationRailDefaults.colors(solidSelected = true)
                    nothingRailAccentOnly = MochiNavigationRailDefaults.colors(solidSelected = false)
                }
            }
        }
        try {
            colorScene.render(0L).close()
            assertEquals(checkNotNull(lightTabColors), checkNotNull(lightRailSolid))
            assertEquals(checkNotNull(darkTabColors), checkNotNull(darkRailSolid))
            assertEquals(checkNotNull(nothingTabColors), checkNotNull(nothingRailSolid))
            assertEquals(nothingAccent, checkNotNull(nothingRailSolid).selectedContent)
            assertEquals(Color.Transparent, checkNotNull(lightRailAccentOnly).indicator)
            assertEquals(Color.Transparent, checkNotNull(nothingRailAccentOnly).indicator)
            assertEquals(nothingAccent, checkNotNull(nothingRailAccentOnly).selectedContent)
        } finally {
            colorScene.close()
        }

        // 3. 选中指示块零阴影零描边 + 单条目按压辉光隔离像素断言
        var darkBg = Color.Unspecified
        val items = persistentListOf(
            MochiTabItem("主页") { tint -> Box(Modifier.size(18.dp).background(tint, CircleShape)) },
            MochiTabItem("发现") { tint -> Box(Modifier.size(18.dp).background(tint, CircleShape)) },
            MochiTabItem("资料库") { tint -> Box(Modifier.size(18.dp).background(tint, CircleShape)) },
            MochiTabItem("收藏") { tint -> Box(Modifier.size(18.dp).background(tint, CircleShape)) },
        )
        val glowScene = ImageComposeScene(width = 320, height = 480, density = Density(1f)) {
            MochiTheme(colors = darkColorScheme(), systemBarAppearance = false) {
                darkBg = MochiDefaults.groupedBackground()
                Row(Modifier.fillMaxSize().background(darkBg)) {
                    MochiNavigationRail(
                        items = items,
                        selectedIndex = 0,
                        onSelect = {},
                        preset = MochiNavigationRailDefaults.PillPreset,
                    )
                    Box(Modifier.fillMaxSize())
                }
            }
        }
        try {
            var clock = 0L
            fun pump(frames: Int) {
                repeat(frames) {
                    clock += 16_000_000L
                    Snapshot.sendApplyNotifications()
                    glowScene.render(clock).close()
                }
            }
            pump(10)
            val restPixels = glowScene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }
            // 按住下方空白区 y=420：整条侧栏不得发光，且首项选中胶囊不得被拽离原位
            glowScene.sendPointerEvent(PointerEventType.Press, position = Offset(44f, 420f), timeMillis = clock / 1_000_000L)
            pump(14)
            val emptyHeldPixels = glowScene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }
            assertEquals(restPixels[44, 420], emptyHeldPixels[44, 420])
            assertEquals(restPixels[24, 28], emptyHeldPixels[24, 28])
            glowScene.sendPointerEvent(PointerEventType.Release, position = Offset(44f, 420f), timeMillis = clock / 1_000_000L)
            pump(10)

            // 按住第 1 项（y=88）：下半空白区 y=380 与第 3 项背景必须保持零高光污染
            glowScene.sendPointerEvent(PointerEventType.Press, position = Offset(44f, 88f), timeMillis = clock / 1_000_000L)
            pump(16)
            val item1HeldPixels = glowScene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }
            assertEquals("Pressing item 1 must never light up lower rail strip", restPixels[44, 380], item1HeldPixels[44, 380])
            assertEquals("Pressing item 1 must never light up item 3 background", restPixels[20, 212], item1HeldPixels[20, 212])
        } finally {
            glowScene.close()
        }
    }

    private fun colorDiff(a: Color, b: Color): Float = maxOf(abs(a.red - b.red), abs(a.green - b.green), abs(a.blue - b.blue))
}
