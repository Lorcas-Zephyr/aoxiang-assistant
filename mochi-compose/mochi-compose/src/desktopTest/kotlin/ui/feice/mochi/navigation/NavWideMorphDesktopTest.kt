// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@OptIn(ExperimentalComposeUiApi::class)
class NavWideMorphDesktopTest {
    @Test
    fun wideWindowCardToPageMorphFillsBottomAspectOverflowWithDestinationBackdropInsteadOfSourceCard() {
        val sceneW = 1280
        val sceneH = 600
        val cardBorderBlue = Color(0xFF0A4D9C)
        var destBackdrop by mutableStateOf(Color(0xFFF2F2F7))
        lateinit var nav: MochiNavigator

        val scene = ImageComposeScene(width = sceneW, height = sceneH, density = Density(1f)) {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                nav = rememberMochiNavigator("catalog")
                MochiNavHost(navigator = nav) { route ->
                    when (route) {
                        "catalog" -> {
                            Box(Modifier.fillMaxSize().background(Color(0xFFF2F2F7))) {
                                val cardShape = MochiRoundedRectangle(20.dp)
                                Box(
                                    Modifier
                                        .offset(x = 120.dp, y = 110.dp)
                                        .size(width = 220.dp, height = 184.dp)
                                        .mochiNavSource("button-card", cornerRadius = 20.dp, color = Color.White)
                                        .background(Color.White, cardShape)
                                        .border(4.dp, cardBorderBlue, cardShape),
                                )
                            }
                        }

                        "buttons" -> {
                            MochiCompactTitleScaffold(
                                title = "按钮",
                                background = destBackdrop,
                            ) {}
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

            var clock = 0L
            fun stepFrame(): IntArray {
                clock += 16_000_000L
                return renderPixels(clock)
            }

            // 首帧挂载源卡片并完成快照录制
            renderPixels(clock)
            stepFrame()

            fun assertMidMorphBottomBandMatches(expectedBg: Color) {
                nav.push("buttons", from = "button-card")
                val entry = nav.entries.last()
                val geo = NavGeometry(nav).apply {
                    size = androidx.compose.ui.geometry.Size(sceneW.toFloat(), sceneH.toFloat())
                    spec = MochiNavSpec(MochiMotionTokens.Page, MochiMotionTokens.Page, MochiMotionTokens.Page)
                }

                var capturedMidFrame: IntArray? = null
                var midRect: androidx.compose.ui.geometry.Rect? = null
                var midScaledPageH = 0f

                // 逐帧推进动画，直到目标页完全显影 (pageAlpha >= 0.999f) 且宽屏比例差使变形容器高度显著大于缩放后页面高度
                for (i in 0 until 40) {
                    val pixels = stepFrame()
                    val p = entry.progress.value
                    val m = entry.move.value
                    if (p in 0.35f..0.85f && m >= 0.40f) {
                        val src = nav.source("button-card")
                        if (src != null) {
                            val f = geo.frame(entry)
                            val scaledH = f.rect.width * (sceneH.toFloat() / sceneW.toFloat())
                            if (f.pageAlpha >= 0.999f && f.rect.height - scaledH >= 24f) {
                                capturedMidFrame = pixels
                                midRect = f.rect
                                midScaledPageH = scaledH
                                break
                            }
                        }
                    }
                }

                val pixels = checkNotNull(capturedMidFrame) { "未能在宽屏卡片展开转场中途捕获到高宽比超出帧" }
                val rect = checkNotNull(midRect)

                // 取底部超出带中心安全区域（避开四角 G2 圆角遮罩半径），校验整条横向像素（含左右侧原本会出现放大蓝边的区域）
                val bandTop = ceil(rect.top + midScaledPageH + 4f).toInt().coerceIn(0, sceneH - 1)
                val bandBottom = floor(rect.bottom - 24f).toInt().coerceIn(bandTop, sceneH - 1)
                val sampleY = (bandTop + bandBottom) / 2
                val leftX = ceil(rect.left + 6f).toInt().coerceIn(0, sceneW - 1)
                val rightX = floor(rect.right - 6f).toInt().coerceIn(leftX, sceneW - 1)

                val expR = (expectedBg.red * 255f).toInt()
                val expG = (expectedBg.green * 255f).toInt()
                val expB = (expectedBg.blue * 255f).toInt()

                assertTrue("测试采样区宽度应覆盖变形容器左右边缘与中部", rightX - leftX > 200)
                for (x in leftX..rightX step 4) {
                    val argb = pixels[sampleY * sceneW + x]
                    val r = (argb ushr 16) and 0xFF
                    val g = (argb ushr 8) and 0xFF
                    val b = argb and 0xFF
                    assertTrue(
                        "变形容器底部超出带像素 ($x, $sampleY) 应为目标页底色 ($expR,$expG,$expB)，实际为 ($r,$g,$b) — 不得漏出纯白卡片底或蓝色描边",
                        abs(r - expR) <= 3 && abs(g - expG) <= 3 && abs(b - expB) <= 3,
                    )
                }

                // 跑完剩余打开与返回帧以便复用下一轮校验
                repeat(45) { stepFrame() }
                nav.pop()
                repeat(55) { stepFrame() }
            }

            // 1. 标准分组浅灰背景目标页
            assertMidMorphBottomBandMatches(Color(0xFFF2F2F7))

            // 2. 自定义画布底色目标页
            destBackdrop = Color(0xFFE3F0EE)
            stepFrame()
            assertMidMorphBottomBandMatches(Color(0xFFE3F0EE))
        } finally {
            scene.close()
        }
    }
}
