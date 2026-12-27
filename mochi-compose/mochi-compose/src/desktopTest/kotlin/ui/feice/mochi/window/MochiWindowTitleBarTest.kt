// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.window

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.skia.Bitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.MochiControlPalette
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.dynamicMochiColorScheme

class MochiWindowTitleBarTest {
    @OptIn(InternalComposeUiApi::class)
    @Test
    fun trafficLightColorsSwitchBetweenStandardPaletteAndMonetPalette() {
        var monetColors: MochiWindowTrafficLightColors? = null
        var standardColors: MochiWindowTrafficLightColors? = null
        val customControlPalette = MochiControlPalette(
            thumb = Color.White,
            sliderThumb = Color.White,
            inactiveTrack = Color.Gray,
            switchTrack = Color.Green,
            fill = Color.LightGray,
            tabSelected = Color.Blue,
            listDivider = Color.LightGray,
            listChevron = Color.Gray,
        )

        val scene = ImageComposeScene(width = 360, height = 80, density = Density(1f)) {
            MochiTheme(systemBarAppearance = false) {
                monetColors = MochiWindowTitleBarDefaults.trafficLightColors()
                CompositionLocalProvider(LocalMochiControlPalette provides customControlPalette) {
                    standardColors = MochiWindowTitleBarDefaults.trafficLightColors()
                }
            }
        }
        try {
            scene.render(0L).close()
            val std = checkNotNull(standardColors)
            val monet = checkNotNull(monetColors)
            // iOS / Nothing 提供 LocalMochiControlPalette 时采用标准 macOS 红黄绿
            assertEquals(Color(0xFFFF5F57), std.close)
            assertEquals(Color(0xFFFEBC2E), std.minimize)
            assertEquals(Color(0xFF28C840), std.maximize)
            // Mochi 主题采用莫奈派生三色，且三颗圆点彼此明显可辨认
            assertNotEquals(std.close, monet.close)
            assertNotEquals(monet.close, monet.minimize)
            assertNotEquals(monet.minimize, monet.maximize)
            assertNotEquals(monet.close, monet.maximize)
        } finally {
            scene.close()
        }
    }

    @OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
    @Test
    fun windowScaffoldRevealsBackButtonRespondsToMouseSideBackAndKeepsTrafficLightsUsableDuringModal() {
        var subPage by mutableStateOf(false)
        var dialogOpen by mutableStateOf(false)
        var order by mutableStateOf(MochiWindowTrafficLightOrder.RightAligned)
        var closeClicks = 0
        var minClicks = 0
        var maxClicks = 0

        val scene = ImageComposeScene(width = 480, height = 360, density = Density(1f)) {
            MochiTheme(colors = dynamicMochiColorScheme(false), systemBarAppearance = false) {
                MochiWindowScaffold(
                    title = "Mochi",
                    onMinimize = { minClicks++ },
                    onToggleMaximize = { maxClicks++ },
                    onClose = { closeClicks++ },
                    trafficLightOrder = order,
                ) {
                    Box(Modifier.fillMaxSize()) {
                        BackHandler(enabled = subPage) { subPage = false }
                        Text(if (subPage) "详情页" else "首页")
                        MochiDialog(
                            visible = dialogOpen,
                            onDismissRequest = { dialogOpen = false },
                            title = "确认",
                            message = "测试遮罩同步压暗与红绿灯可用性",
                            actions = persistentListOf(MochiDialogAction("确定", MochiDialogActionRole.Primary)),
                        )
                    }
                }
            }
        }

        fun findDesc(desc: String): SemanticsNode? {
            for (owner in scene.semanticsOwners) {
                val queue = ArrayDeque<SemanticsNode>()
                queue.add(owner.unmergedRootSemanticsNode)
                while (queue.isNotEmpty()) {
                    val n = queue.removeFirst()
                    if (n.config.getOrNull(SemanticsProperties.ContentDescription)?.contains(desc) == true) {
                        if (n.boundsInWindow.width > 4f && n.boundsInWindow.height > 4f) return n
                    }
                    queue.addAll(n.children)
                }
            }
            return null
        }

        try {
            var nowMs = 0L
            fun step(): Bitmap {
                nowMs += 16L
                return scene.render(nowMs * 1_000_000L).use { img ->
                    Bitmap().apply {
                        allocN32Pixels(img.width, img.height)
                        img.readPixels(this)
                    }
                }
            }

            val restBmp = step()
            val restTitleLum = lum(restBmp.getColor(160, 19))
            val restBodyLum = lum(restBmp.getColor(160, 80))
            // 1) 平时标题栏与页面底色一体无色差
            assertEquals("平时标题栏与正文底色应完全一致无分界色差", restBodyLum, restTitleLum, 1.0)
            // 默认右上角顺序：从左到右为 最大化(绿) · 最小化(黄) · 关闭(红)，关闭位于最外侧贴右边
            val maxRightDefault = checkNotNull(findDesc("最大化")).boundsInWindow.left
            val minRightDefault = checkNotNull(findDesc("最小化")).boundsInWindow.left
            val closeRightDefault = checkNotNull(findDesc("关闭")).boundsInWindow.left
            assertTrue(
                "默认 RightAligned 顺序应为 绿(最大化) < 黄(最小化) < 红(关闭): max=$maxRightDefault min=$minRightDefault close=$closeRightDefault",
                maxRightDefault < minRightDefault && minRightDefault < closeRightDefault,
            )
            // 可通过参数切回 macOS 左至右原序：关闭(红) · 最小化(黄) · 最大化(绿)
            order = MochiWindowTrafficLightOrder.MacOs
            step().close()
            assertTrue(
                "切换 MacOs 顺序后应为 红(关闭) < 黄(最小化) < 绿(最大化)",
                checkNotNull(findDesc("关闭")).boundsInWindow.left < checkNotNull(findDesc("最小化")).boundsInWindow.left &&
                    checkNotNull(findDesc("最小化")).boundsInWindow.left < checkNotNull(findDesc("最大化")).boundsInWindow.left,
            )
            order = MochiWindowTrafficLightOrder.RightAligned
            step().close()
            // 根页面无返回栈时不显示左上返回按钮
            assertEquals(null, findDesc("返回"))

            // 2) 进入子页后出现左上角返回按钮；按下鼠标后退侧键（PointerButton.Back）触发返回
            subPage = true
            repeat(15) { step().close() }
            val backNode = findDesc("返回")
            assertNotNull("存在可返回层时标题栏左上角应出现返回按钮", backNode)

            scene.sendPointerEvent(
                eventType = PointerEventType.Press,
                position = Offset(240f, 180f),
                timeMillis = nowMs + 8L,
                type = PointerType.Mouse,
                button = PointerButton.Back,
            )
            scene.sendPointerEvent(
                eventType = PointerEventType.Release,
                position = Offset(240f, 180f),
                timeMillis = nowMs + 16L,
                type = PointerType.Mouse,
                button = PointerButton.Back,
            )
            repeat(20) { step().close() }
            assertFalse("鼠标后退侧键应触发返回", subPage)

            // 3) 弹出模态对话框后：标题栏与正文由同一遮罩同色同透明度同步压暗，且右上角红绿灯仍可点击
            dialogOpen = true
            var modalBmp: Bitmap? = null
            repeat(24) {
                modalBmp?.close()
                modalBmp = step()
            }
            val dimmed = checkNotNull(modalBmp)
            val modalTitleLum = lum(dimmed.getColor(160, 19))
            val modalBodyLum = lum(dimmed.getColor(160, 72))
            assertTrue("模态弹出后标题栏应被遮罩压暗 ($modalTitleLum < $restTitleLum - 15)", modalTitleLum < restTitleLum - 15.0)
            assertEquals("模态遮罩下标题栏与空白正文的压暗亮度应完全一致", modalBodyLum, modalTitleLum, 1.5)
            dimmed.close()

            val closeBtn = checkNotNull(findDesc("关闭")) { "模态期间仍应能命中右上角关闭红绿灯" }
            val c = closeBtn.boundsInWindow.center
            scene.sendPointerEvent(PointerEventType.Move, c, timeMillis = nowMs + 4L, type = PointerType.Mouse)
            step().close()
            scene.sendPointerEvent(
                PointerEventType.Press,
                c,
                timeMillis = nowMs + 8L,
                type = PointerType.Mouse,
                button = PointerButton.Primary,
            )
            scene.sendPointerEvent(
                PointerEventType.Release,
                c,
                timeMillis = nowMs + 16L,
                type = PointerType.Mouse,
                button = PointerButton.Primary,
            )
            step().close()
            assertEquals("模态遮罩打开时点击右上角红绿灯仍应正常响应", 1, closeClicks)
            restBmp.close()
        } finally {
            scene.close()
        }
    }

    private fun lum(argb: Int): Double {
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }
}
