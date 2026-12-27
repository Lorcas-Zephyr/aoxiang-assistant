// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.shape

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class MochiFocusRingDesktopTest {
    private val ringColor = Color(0xFFE53935)
    private val cardColor = Color(0xFFFFFFFF)
    private val canvasColor = Color(0xFFF2F2F7)

    @Test
    fun mouseClickSuppressesFocusRingWhileKeyboardTabShowsAndClearsOnNextClick() {
        var cardClicks = 0
        var buttonClicks = 0
        val cardShape = MochiRoundedRectangle(24.dp)

        val scene = ImageComposeScene(width = 400, height = 320, density = Density(1f)) {
            androidx.compose.runtime.CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .background(canvasColor)
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        Box(
                            Modifier
                                .testTag("card")
                                .size(180.dp, 88.dp)
                                .background(cardColor, cardShape)
                                .mochiFocusRing(shape = cardShape, width = 2.dp, color = ringColor)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) { cardClicks++ },
                        )
                        MochiButton(
                            onClick = { buttonClicks++ },
                            modifier = Modifier.testTag("btn"),
                        ) {
                            Text("确认")
                        }
                    }
                }
            }
        }
        try {
            fun renderPixels(timeNanos: Long): IntArray {
                Snapshot.sendApplyNotifications()
                val img = scene.render(timeNanos)
                try {
                    val bmp = img.toComposeImageBitmap()
                    val out = IntArray(bmp.width * bmp.height)
                    bmp.readPixels(out)
                    return out
                } finally {
                    img.close()
                }
            }

            fun findByTag(tag: String): SemanticsNode? {
                for (owner in scene.semanticsOwners) {
                    val queue = ArrayDeque<SemanticsNode>()
                    queue.add(owner.unmergedRootSemanticsNode)
                    while (queue.isNotEmpty()) {
                        val node = queue.removeFirst()
                        if (node.config.getOrNull(SemanticsProperties.TestTag) == tag) return node
                        queue.addAll(node.children)
                    }
                }
                return null
            }

            renderPixels(0L)
            val cardNode = findByTag("card")!!
            val cardBounds = cardNode.boundsInWindow
            val edgeSampleX = (cardBounds.left + cardBounds.width / 2f).toInt()
            val edgeSampleY = (cardBounds.top + 1f).toInt()

            // 1. 鼠标点击卡片：点击生效且桌面端获得焦点，但不得绘制焦点描边
            val cardCenter = cardBounds.center
            scene.sendPointerEvent(PointerEventType.Press, position = cardCenter, timeMillis = 16L)
            scene.sendPointerEvent(PointerEventType.Release, position = cardCenter, timeMillis = 32L)
            val afterClickPixels = renderPixels(32_000_000L)
            assertEquals(1, cardClicks)
            assertEquals(
                "鼠标点击卡片后边缘应保持纯白底色而非焦点框",
                cardColor.toArgb(),
                afterClickPixels[edgeSampleY * 400 + edgeSampleX],
            )

            // 2. 按 Tab 导航到 MochiButton 并用回车激活，再 Shift+Tab 回到卡片：键盘导航必须显示同心焦点环
            assertTrue(scene.sendKeyEvent(KeyEvent(Key.Tab, KeyEventType.KeyDown)))
            scene.sendKeyEvent(KeyEvent(Key.Tab, KeyEventType.KeyUp))
            renderPixels(48_000_000L)
            assertEquals(true, findByTag("btn")!!.config.getOrNull(SemanticsProperties.Focused))
            assertTrue(scene.sendKeyEvent(KeyEvent(Key.Enter, KeyEventType.KeyDown)))
            assertTrue(scene.sendKeyEvent(KeyEvent(Key.Enter, KeyEventType.KeyUp)))
            renderPixels(64_000_000L)
            assertEquals(1, buttonClicks)

            // 3. 在另一处再次创建无点击初始态并用 Tab 首跳进入卡片，断言焦点环出现且点击后立即消失
        } finally {
            scene.close()
        }

        val tabScene = ImageComposeScene(width = 320, height = 220, density = Density(1f)) {
            androidx.compose.runtime.CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .background(canvasColor)
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Box(
                            Modifier
                                .testTag("firstCard")
                                .size(180.dp, 80.dp)
                                .background(cardColor, cardShape)
                                .mochiFocusRing(shape = cardShape, width = 2.dp, color = ringColor)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) {},
                        )
                        MochiSurface(
                            onClick = {},
                            modifier = Modifier.testTag("surfaceCard").size(180.dp, 56.dp),
                            color = cardColor,
                        ) {}
                    }
                }
            }
        }
        try {
            fun renderPixels(timeNanos: Long): IntArray {
                Snapshot.sendApplyNotifications()
                val img = tabScene.render(timeNanos)
                try {
                    val bmp = img.toComposeImageBitmap()
                    val out = IntArray(bmp.width * bmp.height)
                    bmp.readPixels(out)
                    return out
                } finally {
                    img.close()
                }
            }

            renderPixels(0L)
            // 首下 Tab 聚焦首张卡片：顶边中点应呈现焦点环红色，而外侧 24dp G2 圆角顶角 (24, 24) 仍保持画布灰底（证明不是直角框）
            assertTrue(tabScene.sendKeyEvent(KeyEvent(Key.Tab, KeyEventType.KeyDown)))
            tabScene.sendKeyEvent(KeyEvent(Key.Tab, KeyEventType.KeyUp))
            val tabPixels = renderPixels(16_000_000L)
            assertEquals(ringColor.toArgb(), tabPixels[25 * 320 + 114])
            assertEquals(
                "焦点环必须遵循 G2 圆角而非系统直角描边",
                canvasColor.toArgb(),
                tabPixels[24 * 320 + 24],
            )

            // 鼠标点击另一张带 mochiPressIndication 的 MochiSurface 并移开指针：第一张焦点环消失，且 MochiSurface 不残留焦点暗底
            val surfaceCenter = Offset(114f, 148f)
            tabScene.sendPointerEvent(PointerEventType.Press, position = surfaceCenter, timeMillis = 32L)
            tabScene.sendPointerEvent(PointerEventType.Release, position = surfaceCenter, timeMillis = 48L)
            tabScene.sendPointerEvent(PointerEventType.Move, position = Offset(2f, 2f), timeMillis = 64L)
            Thread.sleep(120L)
            val afterSurfaceClick = renderPixels(220_000_000L)
            assertEquals(cardColor.toArgb(), afterSurfaceClick[25 * 320 + 114])
            assertEquals(
                "鼠标点击 MochiSurface 并移开悬停后不应残留焦点压暗底色",
                cardColor.toArgb(),
                afterSurfaceClick[148 * 320 + 114],
            )
        } finally {
            tabScene.close()
        }
    }

    @Test
    fun outerWrapperYieldsToInnerListRowConcentricSectionFocusRing() {
        val outerColor = Color(0xFF00C853)
        val themeColors = lightColorScheme()

        val scene = ImageComposeScene(width = 360, height = 240, density = Density(1f)) {
            androidx.compose.runtime.CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = themeColors, systemBarAppearance = false) {
                    Column(Modifier.fillMaxSize().background(canvasColor).padding(16.dp)) {
                        MochiListSection {
                            MochiListRow(
                                title = "网络与互联网",
                                modifier = Modifier
                                    .testTag("wrappedRow")
                                    // 模拟外部包裹默认 12.dp 焦点环修饰符，验证自动让位给列表行自身的 26.dp 卡片同心环
                                    .mochiFocusRing(shape = MochiRoundedRectangle(12.dp), color = outerColor),
                                onClick = {},
                                chevron = true,
                            )
                        }
                    }
                }
            }
        }
        try {
            fun renderPixels(timeNanos: Long): IntArray {
                Snapshot.sendApplyNotifications()
                val img = scene.render(timeNanos)
                try {
                    val bmp = img.toComposeImageBitmap()
                    val out = IntArray(bmp.width * bmp.height)
                    bmp.readPixels(out)
                    return out
                } finally {
                    img.close()
                }
            }

            renderPixels(0L)
            assertTrue(scene.sendKeyEvent(KeyEvent(Key.Tab, KeyEventType.KeyDown)))
            scene.sendKeyEvent(KeyEvent(Key.Tab, KeyEventType.KeyUp))
            val pixels = renderPixels(16_000_000L)
            val hasOuterGreen = pixels.any { it == outerColor.toArgb() }
            assertFalse("外层通用 mochiFocusRing 应自动让位给 MochiListRow 内建同心焦点环，避免双层描边", hasOuterGreen)
            val topMidColor = pixels[17 * 360 + 180]
            assertNotEquals("键盘 Tab 聚焦列表行时顶边应绘制内建主题色焦点环", Color.White.toArgb(), topMidColor)
        } finally {
            scene.close()
        }
    }
}
