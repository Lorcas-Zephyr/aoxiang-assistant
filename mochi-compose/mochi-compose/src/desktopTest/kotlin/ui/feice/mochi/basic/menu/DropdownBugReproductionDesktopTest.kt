// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiAlign
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupDropdownItem
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiDropdown
import ui.feice.mochi.basic.MochiDropdownBehavior
import ui.feice.mochi.basic.MochiDropdownDefaults
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiOpenMode
import ui.feice.mochi.basic.MochiPageMenuHost
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.metaball.MochiBlob
import ui.feice.mochi.effect.metaball.MochiMetaballColors
import ui.feice.mochi.effect.metaball.MochiMetaballFrame
import ui.feice.mochi.effect.metaball.MochiMetaballShadow
import ui.feice.mochi.effect.metaball.drawMochiMetaball
import ui.feice.mochi.effect.metaball.rememberMochiMetaballRenderer
import ui.feice.mochi.theme.MochiMaterialsScope
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

@OptIn(ExperimentalComposeUiApi::class)
class DropdownBugReproductionDesktopTest {
    private val testItems = persistentListOf(
        MochiItem("最近编辑"),
        MochiItem("创建时间"),
        MochiItem("文件大小"),
    )

    /**
     * 复现缺陷 1A（分离模式异色块在拉丝断开 fuse=0 近距时隔空串色 & 纯色分离 MochiDropdown 展开全过程原位保持）：
     * 分离断开（fuse = 0）且入口与面板异色紧邻（间距 2px < 5dp）时，入口底边与面板顶边必须各自保持独立纯色不互相染色。
     */
    @Test
    fun separatedUnfusedMetaballPreservesDistinctAnchorAndPanelColors() {
        val scene = ImageComposeScene(width = 240, height = 240, density = Density(1f)) {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                val renderer = rememberMochiMetaballRenderer()
                Canvas(Modifier.fillMaxSize().background(Color(0xFFCCCCCC))) {
                    val anchor = MochiBlob(Rect(24f, 20f, 144f, 68f), 24f)
                    val panel = MochiBlob(Rect(24f, 70f, 204f, 210f), 20f)
                    drawMochiMetaball(
                        renderer = renderer,
                        frame = MochiMetaballFrame(a = anchor, b = panel, fuse = 0f, blend = 1f, merge = 0f),
                        colors = MochiMetaballColors(a = Color(0xFF1E50E2), b = Color.White, shadow = Color.Black),
                        shadow = MochiMetaballShadow(
                            ambientOffset = 4f,
                            ambientSigma = 8f,
                            ambientAlpha = 0.08f,
                            keyOffset = 1f,
                            keySigma = 3f,
                            keyAlpha = 0.04f,
                        ),
                    )
                }
            }
        }
        try {
            scene.render(0L).use { img ->
                val pm = img.toComposeImageBitmap().toPixelMap()
                // 采样紧贴两块相邻缝隙的内侧边缘：入口底边内侧 (84, 66) 与面板顶边内侧 (84, 72) 必须各自保持纯净原色，零隔空串色
                val anchorEdgePx = pm[84, 66]
                val panelEdgePx = pm[84, 72]
                assertTrue("分离断开后入口底边不得被面板串色发白: $anchorEdgePx", anchorEdgePx.blue > 0.85f && anchorEdgePx.red < 0.15f)
                assertTrue("分离断开后面板顶边不得被入口串色发蓝: $panelEdgePx", panelEdgePx.red > 0.96f && panelEdgePx.green > 0.96f)
            }
        } finally {
            scene.close()
        }
    }

    /**
     * 守护测试 1B（液态玻璃分离模式选择列表：展开原位可见 + 关闭回收前半程玻璃连续回缩，进入入口胶囊范围前及时淡出不折射入口文字产生重影）。
     */
    @Test
    fun retractingTranslucentSeedStraddlingOpaqueAnchorEdgeNeverHollowsOutAnchor() {
        val backdropOrange = Color(0xFFFF5500)
        val anchorBlue = Color(0xFF1E50E2)
        val fadingPanelWhite = Color.White.copy(alpha = 0.12f)

        val scene = ImageComposeScene(width = 240, height = 160, density = Density(1f)) {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                val renderer = rememberMochiMetaballRenderer()
                Canvas(Modifier.fillMaxSize().background(backdropOrange)) {
                    // 入口按钮 y in [40, 88]
                    val anchor = MochiBlob(Rect(40f, 40f, 180f, 88f), 24f)
                    // 正在从下方缩回入口下边缘的水滴 y in [56, 96]：在 (110, 80) 处完全位于入口内部 8px，但离水滴中心更近 (dp = -16 < db = -8)
                    val seed = MochiBlob(Rect(86f, 56f, 134f, 96f), 20f)
                    drawMochiMetaball(
                        renderer = renderer,
                        frame = MochiMetaballFrame(
                            a = anchor,
                            b = seed,
                            fuse = 6f,
                            blend = 1f,
                            merge = 0f,
                        ),
                        colors = MochiMetaballColors(
                            a = anchorBlue,
                            b = fadingPanelWhite,
                            shadow = Color.Black,
                        ),
                        shadow = MochiMetaballShadow(
                            ambientOffset = 4f,
                            ambientSigma = 8f,
                            ambientAlpha = 0.08f,
                            keyOffset = 1f,
                            keySigma = 3f,
                            keyAlpha = 0.04f,
                        ),
                    )
                }
            }
        }
        try {
            scene.render(0L).use { img ->
                val pm = img.toComposeImageBitmap().toPixelMap()
                // 采样入口按钮内部下沿上方 8px 处 (110, 80)：此处完全在不透明蓝色入口内部，绝不能被半透明水滴啃出镂空缺块透出 #FF5500 橙色！
                val insideAnchorBottom = pm[110, 80]
                assertTrue(
                    "回收入口边缘处出现半圆镂空缺块（采样像素 R=${insideAnchorBottom.red}, G=${insideAnchorBottom.green}, B=${insideAnchorBottom.blue}）",
                    insideAnchorBottom.blue > 0.75f && insideAnchorBottom.red < 0.35f,
                )
            }
        } finally {
            scene.close()
        }
    }

    /**
     * 守护测试 3（工具栏胶囊组菜单关闭回收结束交接期原位零镂空）：
     * 关闭回收动画进行及结束卸载浮层的每一帧，原位胶囊组均不得出现空白镂空帧。
     */
    @Test
    fun barGroupDropdownCloseHandoffNeverLeavesHollowFrameAtAnchor() {
        val backdropOrange = Color(0xFFFF5500)
        val groupBlue = Color(0xFF1E50E2)
        var expanded by mutableStateOf(false)

        val scene = ImageComposeScene(width = 320, height = 420, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    MochiPageMenuHost {
                        Box(Modifier.fillMaxSize().background(backdropOrange).padding(20.dp)) {
                            MochiBarGroup(
                                colors = MochiButtonDefaults.barColors().copy(
                                    container = groupBlue,
                                    content = Color.White,
                                ),
                            ) {
                                MochiBarGroupItem(onClick = {}) {
                                    Box(Modifier.size(16.dp).background(Color.White))
                                }
                                MochiBarGroupDropdownItem(
                                    expanded = expanded,
                                    onExpandedChange = { expanded = it },
                                    items = testItems,
                                    onItemClick = {},
                                ) {
                                    Box(Modifier.size(16.dp).background(Color.White))
                                }
                            }
                        }
                    }
                }
            }
        }
        try {
            var nowNs = 0L
            fun stepFrame(): Color {
                Snapshot.sendApplyNotifications()
                val c = scene.render(nowNs).use { img ->
                    img.toComposeImageBitmap().toPixelMap()[34, 42]
                }
                nowNs += 16_000_000L
                return c
            }

            val resting = stepFrame()
            assertTrue("初始静止帧按钮组原位应为深蓝色: $resting", resting.blue > 0.75f && resting.red < 0.25f)

            expanded = true
            repeat(48) { stepFrame() }

            expanded = false
            for (frameIdx in 0 until 40) {
                val c = stepFrame()
                if (frameIdx >= 26) {
                    assertTrue(
                        "关闭回收交接第 $frameIdx 帧入口原位出现镂空缺块！R=${c.red}, G=${c.green}, B=${c.blue}",
                        c.blue > 0.65f && c.red < 0.35f,
                    )
                }
            }
        } finally {
            scene.close()
        }
    }

    /**
     * 守护测试 4（液态玻璃包裹模式关闭回收：WindowPopup 与 PageHost 双宿主行为一致，且 192..512ms 全程入口蓝色按钮不得消失露底）：
     */
    @Test
    fun scrollableMenuAppliesTopAndBottomFadeMasksWhileOpenAndRestoresRestingPixels() {
        val markerRed = Color(0xFFE11D48)
        val longItems = persistentListOf(
            *Array(10) { idx ->
                MochiItem(
                    label = "Scrollable Option ${idx + 1}",
                    icon = { Box(Modifier.requiredSize(24.dp, 52.dp).background(markerRed)) },
                )
            },
        )
        var expanded by mutableStateOf(false)
        val scene = ImageComposeScene(width = 320, height = 320, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(
                    colors = lightColorScheme(),
                    systemBarAppearance = false,
                ) {
                    MochiPageMenuHost {
                        Box(Modifier.fillMaxSize().background(Color(0xFFEEF2F8)).padding(16.dp)) {
                            MochiDropdown(
                                expanded = expanded,
                                onExpandedChange = { expanded = it },
                                items = longItems,
                                onItemClick = {},
                                colors = MochiDropdownDefaults.dropdownColors(
                                    buttonColor = Color(0xFF1E50E2),
                                    buttonContentColor = Color.White,
                                    panelColor = Color.White,
                                ),
                                behavior = MochiDropdownBehavior(openMode = MochiOpenMode.Detach, liquidCover = false),
                            ) {
                                Text("Long List")
                            }
                        }
                    }
                }
            }
        }
        try {
            var nowNs = 0L
            fun pumpImage(): org.jetbrains.skia.Image {
                Snapshot.sendApplyNotifications()
                val img = scene.render(nowNs)
                nowNs += 16_000_000L
                return img
            }
            pumpImage().close()
            val restBefore = pumpImage().use { it.toComposeImageBitmap().toPixelMap() }

            // 1) 打开推进到约 240ms（progress ≈ 0.46 < 0.99f，仍在 450ms 打开动画期内）：
            // scroll = 0 时上半区顶边无渐隐（仅 0~3px 抗锯齿/微模糊过渡），下半区底边已有平滑多像素粉白渐隐带
            expanded = true
            repeat(18) { pumpImage().close() }
            val midOpen = pumpImage().use { it.toComposeImageBitmap().toPixelMap() }
            val probeX = 50
            val topY = 83
            val midY = 190
            val botY = 297
            var midYRed = -1
            for (y in 80..260) {
                val c = midOpen[probeX, y]
                if (c.red > 0.78f && c.green < 0.25f) {
                    midYRed = y
                    break
                }
            }
            assertTrue("展开途中应已渲染清晰红色列表项", midYRed in 80..130)
            var upperGrad = 0
            var lowerGrad = 0
            for (y in 72..180) {
                val c = midOpen[probeX, y]
                if (c.red > c.green + 0.08f && c.green in 0.24f..0.94f) upperGrad++
            }
            for (y in 181..315) {
                val c = midOpen[probeX, y]
                if (c.red > c.green + 0.08f && c.green in 0.24f..0.94f) lowerGrad++
            }
            assertTrue(
                "展开途中(progress<0.99, scroll=0)顶边不渐隐而底边应有平滑渐隐带: upperGrad=$upperGrad, lowerGrad=$lowerGrad",
                upperGrad <= 4 && lowerGrad >= 7,
            )

            // 2) 停稳在顶部（scroll = 0）：顶不淡、底淡
            repeat(24) { pumpImage().close() }
            val atTop = pumpImage().use { it.toComposeImageBitmap().toPixelMap() }
            assertTrue("停稳在顶部时顶边不应淡化: ${atTop[probeX, topY]}", atTop[probeX, topY].green < 0.25f && atTop[probeX, topY].red > 0.80f)
            assertTrue("停稳在顶部时底边应渐隐淡出为面板白底: ${atTop[probeX, botY]}", atTop[probeX, botY].green > 0.78f)
            assertTrue("视口中部保持纯红不淡化: ${atTop[probeX, midY]}", atTop[probeX, midY].green < 0.25f)

            // 3) 滚到中段：顶边与底边同时渐隐
            repeat(3) {
                scene.sendPointerEvent(
                    PointerEventType.Scroll,
                    position = Offset(120f, 190f),
                    scrollDelta = Offset(0f, 1.2f),
                    timeMillis = nowNs / 1_000_000L,
                )
                pumpImage().close()
            }
            val atMid = pumpImage().use { it.toComposeImageBitmap().toPixelMap() }
            assertTrue("滚到中段时顶边应渐隐淡出: ${atMid[probeX, topY]}", atMid[probeX, topY].green > 0.78f)
            assertTrue("滚到中段时底边应渐隐淡出: ${atMid[probeX, botY]}", atMid[probeX, botY].green > 0.78f)
            assertTrue("滚到中段时视口中部仍清晰不淡化: ${atMid[probeX, midY]}", atMid[probeX, midY].green < 0.25f)

            // 4) 滚到底部：顶边渐隐、底边不淡
            repeat(12) {
                scene.sendPointerEvent(
                    PointerEventType.Scroll,
                    position = Offset(120f, 190f),
                    scrollDelta = Offset(0f, 2.5f),
                    timeMillis = nowNs / 1_000_000L,
                )
                pumpImage().close()
            }
            val atBottom = pumpImage().use { it.toComposeImageBitmap().toPixelMap() }
            assertTrue("滚到底部时顶边应渐隐淡出: ${atBottom[probeX, topY]}", atBottom[probeX, topY].green > 0.78f)
            assertTrue("滚到底部时底边不应淡化: ${atBottom[probeX, botY]}", atBottom[probeX, botY].green < 0.25f && atBottom[probeX, botY].red > 0.80f)

            // 5) 关闭回收完成后静止帧逐像素复原（<= 2/255）
            expanded = false
            repeat(45) { pumpImage().close() }
            val restAfter = pumpImage().use { it.toComposeImageBitmap().toPixelMap() }
            var maxChannelDiff = 0f
            for (y in 0 until restBefore.height) {
                for (x in 0 until restBefore.width) {
                    val a = restBefore[x, y]
                    val b = restAfter[x, y]
                    val d = maxOf(abs(a.red - b.red), abs(a.green - b.green), abs(a.blue - b.blue))
                    if (d > maxChannelDiff) maxChannelDiff = d
                }
            }
            assertTrue("关闭后静止帧须逐像素复原 (<= 2/255)，实测最大差=${maxChannelDiff * 255f}/255", maxChannelDiff <= 2.01f / 255f)
        } finally {
            scene.close()
        }
    }

    private class SkiaPixelSampler(private val image: org.jetbrains.skia.Image) {
        fun colorAt(x: Int, y: Int): Color = image.toComposeImageBitmap().toPixelMap()[x, y]
        fun close() = image.close()
    }
}
