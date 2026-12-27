// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

class CatalogFocusRingTest {
    @Test
    fun concentricRadiusExpandsOutwardForCardsAndShrinksInwardForRows() {
        // 卡片 28dp 圆角向外留 2dp 间隙 + 半线宽 1dp -> 中心线圆角 31dp（内沿 30dp 与 28dp 处处相距 2dp）
        assertEquals(31.dp, concentricFocusRingRadius(baseRadius = 28.dp, ringCenterOffset = 3.dp, inset = false))
        // 分组列表 22dp 圆角向内缩 3dp -> 中心线圆角 19dp
        assertEquals(19.dp, concentricFocusRingRadius(baseRadius = 22.dp, ringCenterOffset = 3.dp, inset = true))
    }

    @OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
    @Test
    fun mouseClickDoesNotDrawFocusRingWhileTabNavigationDrawsAndMouseClears() {
        DesktopFocusOrigin.resetForTest(keyboard = false)
        val bg = Color(0xFFF5F5F7)
        val cardColor = Color.White
        val cardShape = MochiRoundedRectangle(28.dp)
        var clicks = 0

        val scene = ImageComposeScene(width = 240, height = 240, density = Density(1f)) {
            MochiTheme(systemBarAppearance = false) {
                Box(Modifier.size(240.dp).background(bg).padding(20.dp)) {
                    Box(
                        Modifier
                            .size(200.dp)
                            .background(cardColor, cardShape)
                            .catalogTarget(cardShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { clicks++ },
                            ),
                    )
                }
            }
        }
        try {
            var nowMs = 0L
            fun render() = scene.render((++nowMs) * 16_000_000L)

            // 初始态：外侧环位置 (x=100, y=17) 应为背景色（卡片从 y=20 开始，同心外环中心在 y=17）
            render().use { img ->
                val bmp = org.jetbrains.skia.Bitmap.makeFromImage(img)
                assertEquals(bg.toArgb(), bmp.getColor(100, 17))
            }

            // 1) 鼠标点击卡片：触发点击，但不得出现蓝色焦点描边
            scene.sendPointerEvent(
                eventType = PointerEventType.Press,
                position = Offset(120f, 120f),
                timeMillis = 16L,
                type = PointerType.Mouse,
                button = PointerButton.Primary,
            )
            scene.sendPointerEvent(
                eventType = PointerEventType.Release,
                position = Offset(120f, 120f),
                timeMillis = 32L,
                type = PointerType.Mouse,
                button = PointerButton.Primary,
            )
            assertEquals(1, clicks)
            assertFalse(DesktopFocusOrigin.keyboardNavigation)
            render().use { img ->
                val bmp = org.jetbrains.skia.Bitmap.makeFromImage(img)
                assertEquals("鼠标点击后不应出现焦点框", bg.toArgb(), bmp.getColor(100, 17))
            }

            // 2) 键盘按 Tab 聚焦卡片：同心外环位置 (100, 17) 应绘制主题主色描边
            val tabDown = KeyEvent(Key.Tab, KeyEventType.KeyDown)
            DesktopWindowShortcuts.onPreviewKeyEvent(tabDown)
            scene.sendKeyEvent(tabDown)
            scene.sendKeyEvent(KeyEvent(Key.Tab, KeyEventType.KeyUp))
            assertTrue(DesktopFocusOrigin.keyboardNavigation)
            render().use { img ->
                val bmp = org.jetbrains.skia.Bitmap.makeFromImage(img)
                val ringPixel = bmp.getColor(100, 17)
                assertTrue("键盘 Tab 导航后应绘制同心外环焦点框 (actual=${Integer.toHexString(ringPixel)})", ringPixel != bg.toArgb())
                // 间隙带 (y=19，卡片顶边 y=20 外 1px) 仍保持背景色，验证外环留有同心呼吸间隙而非贴死卡片边缘
                assertEquals("卡片与外环之间应保留同心间隙", bg.toArgb(), bmp.getColor(100, 19))
            }

            // 3) 再次用鼠标点击：立即清除键盘焦点框
            scene.sendPointerEvent(
                eventType = PointerEventType.Press,
                position = Offset(120f, 120f),
                timeMillis = 64L,
                type = PointerType.Mouse,
                button = PointerButton.Primary,
            )
            scene.sendPointerEvent(
                eventType = PointerEventType.Release,
                position = Offset(120f, 120f),
                timeMillis = 80L,
                type = PointerType.Mouse,
                button = PointerButton.Primary,
            )
            assertFalse(DesktopFocusOrigin.keyboardNavigation)
            render().use { img ->
                val bmp = org.jetbrains.skia.Bitmap.makeFromImage(img)
                assertEquals("鼠标再次点击后应隐藏焦点框", bg.toArgb(), bmp.getColor(100, 17))
            }
        } finally {
            scene.close()
        }
    }
}
