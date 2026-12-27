// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@OptIn(ExperimentalComposeUiApi::class)
class MochiSheetBackdropDesktopTest {
    @Test
    fun desktopDisablesSheetBackdropShrinkByDefaultAndAllowsExplicitOverride() {
        assertFalse("桌面端默认应关闭底部面板背景缩放退后", MochiSheetDefaults.ShrinkBackdrop)

        val pageColor = Color(0xFFFFFFFF)
        var overrideShrink by mutableStateOf<Boolean?>(null)
        lateinit var sheet: MochiSheetState

        val scene = ImageComposeScene(width = 800, height = 560, density = Density(1f)) {
            androidx.compose.runtime.CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    sheet = rememberMochiSheetState(detents = listOf(MochiSheetDetent.Large), initial = MochiSheetDetent.Large)
                    val mod = when (val s = overrideShrink) {
                        null -> Modifier.mochiSheetBackdrop(sheet)
                        else -> Modifier.mochiSheetBackdrop(sheet, shrink = s)
                    }
                    Box(mod.fillMaxSize().background(pageColor))
                    MochiSheet(state = sheet) {
                        MochiSheetHeader(title = "加入网络")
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
            sheet.show()
            val defaultOpenPixels = renderPixels(16_000_000L)
            renderPixels(32_000_000L)
            val settledDefaultPixels = renderPixels(48_000_000L)

            // 1. 桌面默认关闭退后缩放：窗口左边缘中点 (2, 280) 与左上角 (2, 2) 绝不能出现纯黑 0xFF000000 外框，
            //    而应是白色背景页叠上面板压暗遮罩后的中灰
            val leftEdgePixel = settledDefaultPixels[280 * 800 + 2]
            val topCornerPixel = settledDefaultPixels[2 * 800 + 2]
            assertNotEquals("桌面默认打开全屏档面板时窗口边缘不得出现黑边", Color.Black.toArgb(), leftEdgePixel)
            assertNotEquals("桌面默认打开全屏档面板时窗口顶角不得裁出圆角黑底", Color.Black.toArgb(), topCornerPixel)
            assertNotEquals("面板打开时遮罩仍应压暗背景页", pageColor.toArgb(), leftEdgePixel)
            assertEquals("窗口顶角与侧边应具有完全一致的遮罩压暗色（无圆角裁切）", leftEdgePixel, topCornerPixel)

            // 2. 显式传入 shrink = true 覆盖平台默认：四周应出现 0.93× 缩放留出的纯黑底色
            overrideShrink = true
            renderPixels(64_000_000L)
            val forcedShrinkPixels = renderPixels(80_000_000L)
            assertEquals(
                "显式传 shrink = true 时应启用卡片退后并露出纯黑底",
                Color.Black.toArgb(),
                forcedShrinkPixels[280 * 800 + 2],
            )

            // 3. 显式切回 shrink = false：立即恢复无黑边状态
            overrideShrink = false
            renderPixels(96_000_000L)
            val disabledAgainPixels = renderPixels(112_000_000L)
            assertEquals(leftEdgePixel, disabledAgainPixels[280 * 800 + 2])
            assertFalse(defaultOpenPixels.isEmpty())
        } finally {
            scene.close()
        }
    }
}
