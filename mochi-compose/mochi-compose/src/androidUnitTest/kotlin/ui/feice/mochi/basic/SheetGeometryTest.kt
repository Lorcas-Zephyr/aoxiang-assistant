// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.ui.unit.Density
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.navigation.MochiScreenCorners

class SheetGeometryTest {
    @Test
    fun widthUsesAvailableSpaceIncludingAtTheMediumBoundary() {
        with(Density(2.5f)) {
            assertEquals(1499, sheetWidth(1499))
            assertEquals(1420, sheetWidth(1500))
            assertEquals(1520, sheetWidth(1600))
            assertEquals(1600, sheetWidth(1680))
            assertEquals(1600, sheetWidth(2400))
        }
    }

    @Test
    fun stationarySearchPanelOnlyReservesActualKeyboardOverlap() {
        // 1264 × 2780，模拟平板 y=469..2394，搜索面板 y=853..2008，键盘顶边 y=1825。
        fun overlap(ime: Int): Int {
            val inset = viewportImeInset(ime, hostHeight = 2780, viewportBottom = 2394)
            return centeredSheetKeyboardPadding(384f, lift = 0, panelHeight = 1155, windowHeight = 1925, ime = inset)
        }
        assertEquals(0, viewportImeInset(955, hostHeight = 0, viewportBottom = 2394))
        assertEquals(0, viewportImeInset(386, hostHeight = 2780, viewportBottom = 2394))
        assertEquals(569, viewportImeInset(955, hostHeight = 2780, viewportBottom = 2394))
        assertEquals(955, viewportImeInset(955, hostHeight = 2780, viewportBottom = 2780))
        assertEquals(183, overlap(955))
        for (height in 0..2000) assertEquals((height - 772).coerceIn(0, 1155), overlap(height))
        assertEquals(0, overlap(0))
    }

    @Test
    fun centeredPanelReleaseUsesVelocityAndStaysOpenAtMidpoint() {
        fun target(y: Float, velocity: Float) = centeredReleaseTarget(y, velocity, center = 200f, bottom = 1000f)
        assertEquals(200f, target(600f, 0f), 0f)
        assertEquals(1000f, target(601f, 0f), 0f)
        assertEquals(200f, target(500f, 450f), 0f)
        assertEquals(1000f, target(500f, 460f), 0f)
        assertEquals(200f, target(700f, -460f), 0f)
    }

    @Test
    fun expandedAndOverpulledSheetsAlwaysEndAtTheWindowBottom() {
        for (w in listOf(320, 1080, 2400)) {
            for (h in listOf(480, 1600, 2608)) {
                for (top in listOf(-120f, 0f, 24f, 180.4f)) {
                    val frame = sheetFrame(w, h, top, 1f, 24f)
                    assertEquals(0, frame.x)
                    assertEquals(w, frame.width)
                    assertEquals(h, frame.y + frame.height)
                }
            }
        }
    }

    @Test
    fun floatingInsetsCloseContinuouslyAndKeepTheSameBottomGap() {
        for (step in 0..100) {
            val l = step / 100f
            val frame = sheetFrame(1080, 2400, 1200 - 1100 * l, l, 24f)
            assertEquals(frame.x, 2400 - frame.y - frame.height)
            assertEquals(1080, frame.x * 2 + frame.width)
        }
        assertEquals(0, sheetFrame(1080, 2400, Float.NaN, 0f, 24f).height)
        assertEquals(0, sheetFrame(1080, 2400, 2800f, 0f, 24f).height)
    }

    @Test
    fun topCornerMaximumDoesNotSubtractFromSmallDevices() {
        for (density in listOf(1f, 2.75f, 3f)) {
            for (radius in listOf(0f, 12f, 28f, 32f, 40f, 52f, 58f)) {
                val screen = MochiScreenCorners(radius * density, radius * density, radius * density, radius * density)
                for (step in 0..100) {
                    val gap = 8 * density * (1 - step / 100f)
                    val radii = sheetCornerRadii(screen, gap, 48 * density, 32 * density)
                    val original = (maxOf(radius, 32f) * density - gap).coerceAtLeast(0f)
                    assertEquals(minOf(original, 48 * density), radii.topLeft, 0.001f)
                    assertEquals(radii.topLeft, radii.topRight, 0f)
                    assertTrue(radii.topLeft <= 48 * density)
                }
            }
        }
    }

    @Test
    fun shortWindowDoesNotProduceNaNLargenessOrCrashFrame() = runBlocking {
        val state = MochiSheetState(listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large), MochiSheetDetent.Medium)
        state.height = 120f
        state.width = 400
        state.largeTop = 80f
        assertTrue(state.mediumTop >= state.largeTop)
        for (y in listOf(0f, 60f, 80f, 100f, 120f)) {
            state.top.snapTo(y)
            assertFalse(state.largeness.isNaN())
            assertFalse(state.presence.isNaN())
            val frame = sheetFrame(state.width, state.height.toInt(), state.top.value, state.largeness, 16f)
            assertTrue(frame.width >= 0 && frame.height >= 0)
        }
    }

    @Test
    fun keyboardOverlapUsesFullBleedWindowBottomWithoutSubtractingNavBar() {
        assertEquals(0, sheetKeyboardPadding(2400, Float.NaN, 0, 2280, 800))
        assertEquals(0, sheetKeyboardPadding(2400, 120f, 0, 2280, 0))

        // 全屏停靠：正文容器直达窗口物理底边，键盘刚越过底边即线性扣减重叠量，与内层安全区平滑交接
        val fullLift = sheetKeyboardLift(top = 120f, largeTop = 120f, ime = 800)
        assertEquals(0, fullLift)
        assertEquals(40, sheetKeyboardPadding(2400, 120f, fullLift, 2280, 40))
        assertEquals(800, sheetKeyboardPadding(2400, 120f, fullLift, 2280, 800))

        // 半屏悬浮：先按键盘高度抬起面板，剩余重叠按 ime 封顶，不因被裁掉的下半截跳变
        val mediumLift = sheetKeyboardLift(top = 1200f, largeTop = 120f, ime = 800)
        assertEquals(800, mediumLift)
        assertEquals(800, sheetKeyboardPadding(2400, 1200f, mediumLift, 2280, 800))
    }

    @Test
    fun fullScreenSpringOvershootBeforeSettleStillReachesWindowBottom() {
        val windowW = 1080
        val windowH = 2400
        val largeTop = 120f
        val fixedHeight = (windowH - largeTop).toInt()
        // 即使弹簧过冲阶段 top < largeTop 且 fillsBottom 尚未置为 true，可见表面底边也必须贴齐窗口底边，不能缺一截
        for (overshootTop in listOf(118f, 96f, 64f, 0f, -36f)) {
            val frame = sheetFrame(windowW, windowH, overshootTop, largeness = 1f, inset = 24f)
            val surfaceH = sheetSurfaceHeight(frame, fixedHeight, fillsBottom = false)
            assertEquals("top=$overshootTop 时表面底边应始终等于窗口高度", windowH, frame.y + surfaceH)
        }
    }

    @Test
    fun centeredSheetStaysCenteredWithSafeMarginsAndZeroBackdropLargeness() = runBlocking {
        // iPad mini 6 横屏 1133x744pt @2x = 2266x1488px：标准居中面板 624x680dp (@2x = 1248x1360px)
        val frame = centeredSheetFrame(
            windowWidth = 2266,
            windowHeight = 1488,
            maxWidth = 1248,
            maxHeight = 1360,
            margin = 64,
            statusTop = 48,
            navigationBottom = 40,
        )
        assertEquals(1248, frame.width)
        assertEquals(1360, frame.height)
        assertEquals((2266 - 1248) / 2, frame.x)
        assertEquals(64, frame.y)

        val state = MochiSheetState(listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large), MochiSheetDetent.Medium)
        state.centered = true
        state.width = 2266
        state.height = 1488f
        state.centeredTop = frame.y.toFloat()
        state.top.snapTo(frame.y.toFloat())
        // 平板居中模态不分半屏与全屏，背后页面不触发 0.93× 缩放退后
        assertEquals(frame.y.toFloat(), state.topOf(MochiSheetDetent.Medium), 0.001f)
        assertEquals(frame.y.toFloat(), state.topOf(MochiSheetDetent.Large), 0.001f)
        assertEquals(0f, state.largeness, 0f)
        assertEquals(1f, state.presence, 0.001f)
        assertFalse(state.fillsBottom)

        // 键盘弹出越过居中面板底边时，先上移至顶部安全边，超出部分转为正文底部内边距
        val lift = centeredSheetKeyboardLift(top = 64f, panelHeight = 1360, topSafe = 64, windowHeight = 1488, ime = 600)
        assertEquals(0, lift)
        assertEquals(536, centeredSheetKeyboardPadding(top = 64f, lift = lift, panelHeight = 1360, windowHeight = 1488, ime = 600))
    }
}
