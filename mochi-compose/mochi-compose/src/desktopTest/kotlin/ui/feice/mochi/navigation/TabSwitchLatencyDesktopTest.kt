// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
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
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@OptIn(ExperimentalComposeUiApi::class)
class TabSwitchLatencyDesktopTest {
    @Test
    fun measureRailClickTrajectoryAndPageSwitchLatency() {
        val itemCenters = Array(4) { Offset.Zero }
        val pageColors = listOf(
            Color(0xFFE53935),
            Color(0xFF1E88E5),
            Color(0xFF43A047),
            Color(0xFFFB8C00),
        )
        val items = persistentListOf(
            MochiTabItem("组件") { tint ->
                Box(
                    Modifier
                        .size(20.dp)
                        .onGloballyPositioned { itemCenters[0] = it.boundsInRoot().center }
                        .background(tint, CircleShape),
                )
            },
            MochiTabItem("效果") { tint ->
                Box(
                    Modifier
                        .size(20.dp)
                        .onGloballyPositioned { itemCenters[1] = it.boundsInRoot().center }
                        .background(tint, CircleShape),
                )
            },
            MochiTabItem("导航") { tint ->
                Box(
                    Modifier
                        .size(20.dp)
                        .onGloballyPositioned { itemCenters[2] = it.boundsInRoot().center }
                        .background(tint, CircleShape),
                )
            },
            MochiTabItem("主题") { tint ->
                Box(
                    Modifier
                        .size(20.dp)
                        .onGloballyPositioned { itemCenters[3] = it.boundsInRoot().center }
                        .background(tint, CircleShape),
                )
            },
        )

        val scene = ImageComposeScene(width = 960, height = 600, density = Density(1f)) {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                MochiTabScaffold(items = items) { page ->
                    HeavyTabPage(title = items[page].label, bannerColor = pageColors[page])
                }
            }
        }

        try {
            var clock = 0L
            val frameNanos = 16_666_667L
            val canvasBg = Color(0xFFF2F2F7)

            fun renderAndSample(): Triple<Float, Float, Color> {
                clock += frameNanos
                Snapshot.sendApplyNotifications()
                return scene.render(clock).use { img ->
                    val pm = img.toComposeImageBitmap().toPixelMap()
                    // 扫描侧栏 x=29（位于 16..72 胶囊平直腹地且避开 34..54 中心图标）：按青绿胶囊色差提取上下前缘，排除中性灰文字干扰
                    var minPillY = Float.NaN
                    var maxPillY = Float.NaN
                    for (y in 54 until 360) {
                        val c = pm[29, y]
                        if (c.red < canvasBg.red - 0.03f && c.green - c.red > 0.018f) {
                            if (minPillY.isNaN()) minPillY = y.toFloat()
                            maxPillY = y.toFloat()
                        }
                    }
                    // 采样右侧正文顶部色块区 (x=500, y=100)
                    val bannerSample = pm[500, 100]
                    Triple(minPillY, maxPillY, bannerSample)
                }
            }

            repeat(6) { renderAndSample() }

            fun measureClickToTab(targetIdx: Int, label: String, maxAllowedVisibleFrames: Int) {
                // 先等待上一轮果冻过冲完全停稳，确保每次测量起点干净一致
                repeat(16) { renderAndSample() }
                val clickPos = itemCenters[targetIdx]
                val (idleMinY, idleMaxY, beforeBanner) = renderAndSample()
                val idleCenterY = (idleMinY + idleMaxY) * 0.5f
                val direction = if (clickPos.y >= idleCenterY) 1f else -1f
                fun leadingEdge(minY: Float, maxY: Float): Float = if (direction > 0f) maxY else minY
                val idleLead = leadingEdge(idleMinY, idleMaxY)

                // 鼠标按下并保持 3 帧（~50ms 常见鼠标点击按压时长）
                val pressWallStart = System.nanoTime()
                scene.sendPointerEvent(PointerEventType.Press, position = clickPos, timeMillis = clock / 1_000_000L)
                val pressLeadY = FloatArray(3)
                for (i in 0 until 3) {
                    val (minY, maxY, _) = renderAndSample()
                    pressLeadY[i] = leadingEdge(minY, maxY)
                }
                assertTrue(
                    "Expected immediate frame-0 press feedback toward clicked tab [$label], idle=$idleLead press0=${pressLeadY[0]}",
                    (pressLeadY[0] - idleLead) * direction >= 1f,
                )
                val maxLeadBeforeRelease = pressLeadY.last()
                // 鼠标抬起触发切换
                scene.sendPointerEvent(PointerEventType.Release, position = clickPos, timeMillis = clock / 1_000_000L)
                var firstPageVisibleFrame = -1
                var pageSettledFrame = -1
                var maxBackwardDropPx = 0f
                var prevLead = maxLeadBeforeRelease
                // 点击前这一项是收起的（52dp，图标居中）。选中后上方的旧选中项收起 8dp，胶囊停在图标上移后的位置，
                // 所以往下点时前缘只到点击点下方约 2dp
                val targetEdgeGoal = clickPos.y + if (direction > 0f) 2f else -14f
                val targetColor = pageColors[targetIdx]
                var firstFrameWallMs = 0.0

                // 统计主胶囊前缘到达目标位置前的单调前进段（排除欠阻尼果冻到位过冲后的正常回弹）
                var reachedTarget = false
                for (f in 1..30) {
                    val t0 = System.nanoTime()
                    val (minY, maxY, banner) = renderAndSample()
                    val t1 = System.nanoTime()
                    if (f == 1) firstFrameWallMs = (t1 - t0) / 1_000_000.0
                    val leadY = leadingEdge(minY, maxY)
                    if (leadY.isFinite() && prevLead.isFinite() && !reachedTarget) {
                        if ((leadY - targetEdgeGoal) * direction >= -2f) {
                            reachedTarget = true
                        } else {
                            val backward = (prevLead - leadY) * direction
                            if (backward > maxBackwardDropPx) maxBackwardDropPx = backward
                            if ((leadY - prevLead) * direction > 0f) prevLead = leadY
                        }
                    }
                    val distToOld = kotlin.math.abs(banner.red - beforeBanner.red) +
                        kotlin.math.abs(banner.green - beforeBanner.green) +
                        kotlin.math.abs(banner.blue - beforeBanner.blue)
                    val distToTarget = kotlin.math.abs(banner.red - targetColor.red) +
                        kotlin.math.abs(banner.green - targetColor.green) +
                        kotlin.math.abs(banner.blue - targetColor.blue)
                    if (firstPageVisibleFrame < 0 && distToOld > 0.015f) {
                        firstPageVisibleFrame = f
                    }
                    if (pageSettledFrame < 0 && distToTarget < 0.06f) {
                        pageSettledFrame = f
                    }
                }
                val totalWallMs = (System.nanoTime() - pressWallStart) / 1_000_000.0
                println(
                    "BENCH_TAB_SWITCH [$label -> tab$targetIdx]: " +
                        "idleLead=${"%.1f".format(idleLead)}, pressLead0=${"%.1f".format(pressLeadY[0])}, " +
                        "releaseStartLead=${"%.1f".format(maxLeadBeforeRelease)}, " +
                        "maxBackwardReversalPx=${"%.2f".format(maxBackwardDropPx)}, " +
                        "firstPageVisibleFrame=$firstPageVisibleFrame (${"%.1f".format(firstPageVisibleFrame * 16.667)}ms @60Hz), " +
                        "page95Frame=$pageSettledFrame (${"%.1f".format(pageSettledFrame * 16.667)}ms @60Hz), " +
                        "firstRenderCpuMs=${"%.2f".format(firstFrameWallMs)}, totalSimCpuMs=${"%.1f".format(totalWallMs)}",
                )
                assertTrue(
                    "Expected zero backward indicator jerk on mouse release [$label], got ${maxBackwardDropPx}px",
                    maxBackwardDropPx <= 1f,
                )
                assertTrue(
                    "Expected target page visible within $maxAllowedVisibleFrames frames [$label], got frame $firstPageVisibleFrame",
                    firstPageVisibleFrame in 1..maxAllowedVisibleFrames,
                )
            }

            // 恢复 v0.3.0 的 awaitFrameSettle 同步起步时序与 smoothstep(0.35, 1, v) 缓出曲线后，校验按压 0 帧响应与松手 0 回抽
            // 1. 首次点击未访问的新标签页 2（组件 -> 导航）
            measureClickToTab(2, "first_visit", maxAllowedVisibleFrames = 8)
            // 2. 点击返回已访问保留的标签页 0（导航 -> 组件）
            measureClickToTab(0, "revisit_0", maxAllowedVisibleFrames = 8)
            // 3. 再次点击已访问保留的标签页 2（组件 -> 导航）
            measureClickToTab(2, "revisit_2", maxAllowedVisibleFrames = 8)
        } finally {
            scene.close()
        }
    }
}

@Composable
private fun HeavyTabPage(title: String, bannerColor: Color) {
    val scroll = rememberScrollState()
    MochiCompactTitleScaffold(title = title, scrollState = scroll) {
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .background(bannerColor, MochiRoundedRectangle(20.dp)),
            )
            repeat(24) { idx ->
                MochiSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .height(52.dp),
                    shape = MochiRoundedRectangle(18.dp),
                    color = Color.White,
                ) {
                    Text("$title 条目 #$idx", Modifier.padding(horizontal = 16.dp, vertical = 14.dp))
                }
            }
        }
    }
}
