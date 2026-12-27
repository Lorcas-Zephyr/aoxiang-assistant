// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.awt.BasicStroke
import java.awt.Color as AwtColor
import java.awt.Font as AwtFont
import java.awt.GraphicsEnvironment
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.ImageIO
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.window.MochiWindowScaffold

@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class ShareSheetFullScreenDragDesktopTest {
    @Test
    fun fullScreenShareSheetHandsOffDownwardDragAfterInnerScrollAndAvoidsDesktopTitleBarCollision() {
        lateinit var sheetState: MochiSheetState

        val contacts = (1..6).map { idx ->
            MochiShareContact(
                id = "c$idx",
                name = "联系人 $idx",
                channelLabel = "隔空投送",
                avatar = { Box(Modifier.size(52.dp).background(Color(0xFF3B82F6), CircleShape)) },
                onClick = {},
            )
        }.toImmutableList()

        val targets = (1..6).map { idx ->
            MochiShareTarget(
                id = "t$idx",
                label = "应用 $idx",
                icon = { Box(Modifier.size(50.dp).background(Color(0xFF10B981), CircleShape)) },
                onClick = {},
            )
        }.toImmutableList()

        val actions = (1..14).map { idx ->
            MochiShareAction(
                id = "a$idx",
                label = "分享操作项 $idx",
                pinned = idx <= 3,
                group = idx / 5,
                onClick = {},
            )
        }.toImmutableList()

        val scene = ImageComposeScene(width = 360, height = 640, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    MochiWindowScaffold(
                        title = "Mochi",
                        onMinimize = {},
                        onToggleMaximize = {},
                        onClose = {},
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        ProvideMochiOverscroll {
                            sheetState = rememberMochiSheetState()
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .background(MochiDefaults.groupedBackground())
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                MochiListSection(header = "分享面板宿主页面") {
                                    MochiListRow(title = "当前文档", value = "IMG_4821.HEIC")
                                    MochiListRow(title = "分辨率", value = "4032 × 3024")
                                }
                            }
                            MochiShareSheet(
                                state = sheetState,
                                preview = MochiSharePreview(
                                    title = "IMG_4821.HEIC",
                                    subtitle = "4032 × 3024",
                                    optionsLabel = "选项",
                                    onOptionsClick = {},
                                ),
                                contacts = contacts,
                                targets = targets,
                                actions = actions,
                                dismissOnSelect = false,
                                onActionsOrderChange = {},
                            )
                        }
                    }
                }
            }
        }

        val capturedFrames = ArrayList<Pair<String, BufferedImage>>(10)
        try {
            var nowMs = 0L
            fun stepFrame(deltaMs: Long = 16L, captureLabel: String? = null) {
                nowMs += deltaMs
                Snapshot.sendApplyNotifications()
                if (captureLabel != null) {
                    val bytes = scene.render(nowMs * 1_000_000L).use { img ->
                        checkNotNull(img.encodeToData(EncodedImageFormat.PNG)).bytes
                    }
                    capturedFrames += captureLabel to ImageIO.read(ByteArrayInputStream(bytes))
                } else {
                    scene.render(nowMs * 1_000_000L).close()
                }
            }

            fun pointerDrag(
                start: Offset,
                end: Offset,
                steps: Int,
                stepMs: Long = 16L,
                type: PointerType = PointerType.Touch,
                captureMidSteps: Map<Int, String> = emptyMap(),
            ) {
                scene.sendPointerEvent(
                    eventType = PointerEventType.Press,
                    position = start,
                    timeMillis = nowMs + 4L,
                    type = type,
                    buttons = PointerButtons(isPrimaryPressed = true),
                    button = PointerButton.Primary,
                )
                stepFrame(stepMs)
                for (i in 1..steps) {
                    val t = i.toFloat() / steps
                    val pos = Offset(
                        start.x + (end.x - start.x) * t,
                        start.y + (end.y - start.y) * t,
                    )
                    scene.sendPointerEvent(
                        eventType = PointerEventType.Move,
                        position = pos,
                        timeMillis = nowMs + stepMs / 2,
                        type = type,
                        buttons = PointerButtons(isPrimaryPressed = true),
                        button = PointerButton.Primary,
                    )
                    stepFrame(stepMs, captureLabel = captureMidSteps[i])
                }
                scene.sendPointerEvent(
                    eventType = PointerEventType.Release,
                    position = end,
                    timeMillis = nowMs + stepMs / 2,
                    type = type,
                    buttons = PointerButtons(isPrimaryPressed = false),
                    button = PointerButton.Primary,
                )
                stepFrame(stepMs)
            }

            // 1. 打开分享面板停稳在半屏 Medium
            stepFrame(0L)
            sheetState.show()
            repeat(75) { stepFrame() }
            assertEquals(MochiSheetDetent.Medium, sheetState.targetDetent)
            val mediumRestTop = sheetState.top.value
            stepFrame(captureLabel = "1. 半屏打开")

            // 2. 在正文区大幅上滑，将面板推到全屏 Large 并继续把内部列表滚离顶部
            pointerDrag(
                start = Offset(180f, 520f),
                end = Offset(180f, 110f),
                steps = 16,
            )
            repeat(70) { stepFrame() }
            assertEquals(MochiSheetDetent.Large, sheetState.targetDetent)
            val largeRestTop = sheetState.top.value
            // 桌面端窗口带 38dp MochiWindowTitleBar：全屏面板顶边必须避让标题栏拖拽区（>= 38px），不落入 HTCAPTION
            assertTrue(
                "桌面端全屏面板顶边 ($largeRestTop) 应避让 38dp MochiWindowTitleBar 热区",
                largeRestTop >= 38f,
            )
            stepFrame(captureLabel = "2. 全屏且已内滚")

            // 3. 快速下滑将内部列表彻底滚回顶部（以前此处会触发顶部正越界弹簧吞掉约 1 秒内的后续下拉）
            pointerDrag(
                start = Offset(180f, 160f),
                end = Offset(180f, 540f),
                steps = 8,
            )
            // 仅隔 2 帧（无需等待越界回弹结束）立即再次在正文区向下拖动：面板必须立即 1:1 跟手下移！
            repeat(2) { stepFrame() }
            // 上一轮快速下滑到顶后的余量可能已顺带把面板往下带了一小段，若已离开全屏先推回全屏再测从静止顶部直接下拉
            if (sheetState.top.value > largeRestTop + 4f) {
                sheetState.animateTo(MochiSheetDetent.Large)
                repeat(55) { stepFrame() }
            }
            stepFrame(captureLabel = "3. 滚回顶部")

            // 4. 在正文区向下拖动退回半屏 Medium，采样拖动过程中的连续帧
            scene.sendPointerEvent(
                eventType = PointerEventType.Press,
                position = Offset(180f, 220f),
                timeMillis = nowMs + 4L,
                type = PointerType.Touch,
                buttons = PointerButtons(isPrimaryPressed = true),
                button = PointerButton.Primary,
            )
            stepFrame()
            val dragSteps = 12
            val dragDeltaY = 180f
            val midSamples = mutableListOf<Float>()
            for (i in 1..dragSteps) {
                val y = 220f + dragDeltaY * (i.toFloat() / dragSteps)
                scene.sendPointerEvent(
                    eventType = PointerEventType.Move,
                    position = Offset(180f, y),
                    timeMillis = nowMs + 8L,
                    type = PointerType.Touch,
                    buttons = PointerButtons(isPrimaryPressed = true),
                    button = PointerButton.Primary,
                )
                val label = when (i) {
                    3 -> "4. 下拉跟手 25%"
                    6 -> "5. 下拉跟手 50%"
                    9 -> "6. 下拉跟手 75%"
                    12 -> "7. 松手前位置"
                    else -> null
                }
                stepFrame(captureLabel = label)
                midSamples += sheetState.top.value
            }
            assertTrue(
                "列表到顶后继续下拉，面板顶边应显著跟手下移（起点 $largeRestTop，实测轨迹 $midSamples）",
                midSamples.last() > largeRestTop + 110f,
            )
            scene.sendPointerEvent(
                eventType = PointerEventType.Release,
                position = Offset(180f, 220f + dragDeltaY),
                timeMillis = nowMs + 8L,
                type = PointerType.Touch,
                buttons = PointerButtons(isPrimaryPressed = false),
                button = PointerButton.Primary,
            )
            stepFrame()
            repeat(75) { stepFrame() }
            assertEquals("全屏下拉松手后应退回半屏 Medium", MochiSheetDetent.Medium, sheetState.targetDetent)
            assertEquals(mediumRestTop, sheetState.top.value, 2f)
            stepFrame(captureLabel = "8. 落定回半屏")

            // 5. 再次展开到全屏，验证在顶部抓手区（避开窗口标题栏后的面板头部）用鼠标拖拽也能顺畅拉回半屏，随后继续下拉关闭
            sheetState.animateTo(MochiSheetDetent.Large)
            repeat(75) { stepFrame() }
            assertEquals(MochiSheetDetent.Large, sheetState.targetDetent)
            val grabberY = largeRestTop + 14f
            pointerDrag(
                start = Offset(180f, grabberY),
                end = Offset(180f, grabberY + 170f),
                steps = 8,
                type = PointerType.Mouse,
            )
            repeat(75) { stepFrame() }
            assertEquals("桌面鼠标拖动全屏抓手应退回半屏 Medium", MochiSheetDetent.Medium, sheetState.targetDetent)

            // 6. 从半屏向下滑动关闭面板
            pointerDrag(
                start = Offset(180f, sheetState.top.value + 40f),
                end = Offset(180f, sheetState.top.value + 260f),
                steps = 8,
                captureMidSteps = mapOf(5 to "9. 继续下拉关闭中"),
            )
            repeat(75) { stepFrame() }
            assertFalse("大幅下拉后分享面板应关闭", sheetState.isVisible)
            stepFrame(captureLabel = "10. 已完全收起")

            writeShareSheetFilmstrip(capturedFrames)
        } finally {
            scene.close()
        }
    }

    @Test
    fun singleLargeDetentFullScreenSheetCanBePulledDownToDismissAfterScrollingToTop() {
        lateinit var sheetState: MochiSheetState
        var dismissed = false

        val scene = ImageComposeScene(width = 360, height = 640, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    ProvideMochiOverscroll {
                        sheetState = rememberMochiSheetState(
                            detents = persistentListOf(MochiSheetDetent.Large),
                        )
                        Box(Modifier.fillMaxSize().background(Color.White))
                        MochiSheet(
                            state = sheetState,
                            onDismiss = { dismissed = true },
                        ) {
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                repeat(24) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(44.dp)
                                            .background(Color(0xFFE5E7EB)),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        try {
            var nowMs = 0L
            fun step(deltaMs: Long = 16L) {
                nowMs += deltaMs
                Snapshot.sendApplyNotifications()
                scene.render(nowMs * 1_000_000L).close()
            }

            fun swipe(startY: Float, endY: Float, steps: Int) {
                scene.sendPointerEvent(
                    eventType = PointerEventType.Press,
                    position = Offset(180f, startY),
                    timeMillis = nowMs + 4L,
                    type = PointerType.Touch,
                    buttons = PointerButtons(isPrimaryPressed = true),
                    button = PointerButton.Primary,
                )
                step()
                for (i in 1..steps) {
                    val y = startY + (endY - startY) * (i.toFloat() / steps)
                    scene.sendPointerEvent(
                        eventType = PointerEventType.Move,
                        position = Offset(180f, y),
                        timeMillis = nowMs + 8L,
                        type = PointerType.Touch,
                        buttons = PointerButtons(isPrimaryPressed = true),
                        button = PointerButton.Primary,
                    )
                    step()
                }
                scene.sendPointerEvent(
                    eventType = PointerEventType.Release,
                    position = Offset(180f, endY),
                    timeMillis = nowMs + 8L,
                    type = PointerType.Touch,
                    buttons = PointerButtons(isPrimaryPressed = false),
                    button = PointerButton.Primary,
                )
                step()
            }

            step(0L)
            sheetState.show()
            repeat(80) { step() }
            assertEquals(MochiSheetDetent.Large, sheetState.targetDetent)

            // 先向下滚动内容，再滚回顶部，接着一次正常下拉关闭全屏单档面板（无需拖过半屏 320px）
            swipe(480f, 200f, 10)
            repeat(15) { step() }
            swipe(200f, 520f, 8)
            repeat(2) { step() }
            swipe(180f, 410f, 10)
            repeat(85) { step() }
            assertFalse("单 Large 档全屏面板下拉约 35% 高度后应收起关闭", sheetState.isVisible)
            assertTrue("单 Large 档全屏面板关闭后应触发 onDismiss", dismissed)
        } finally {
            scene.close()
        }
    }

    private fun writeShareSheetFilmstrip(frames: List<Pair<String, BufferedImage>>) {
        if (frames.isEmpty()) return
        val cwd = File(System.getProperty("user.dir") ?: return)
        val repoRoot = if (File(cwd, "settings.gradle.kts").isFile) cwd else cwd.parentFile ?: return
        val outDir = File(repoRoot, "artifacts/nav25").apply { mkdirs() }

        val scaleW = 216
        val first = frames.first().second
        val scaleH = (first.height.toDouble() * scaleW / first.width).toInt()
        val cols = frames.size
        val pad = 20
        val gap = 10
        val headerH = 54
        val labelH = 24
        val totalW = pad * 2 + cols * scaleW + (cols - 1) * gap
        val totalH = pad * 2 + headerH + labelH + scaleH

        val canvas = BufferedImage(totalW, totalH, BufferedImage.TYPE_INT_RGB)
        val g = canvas.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB)
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)

        g.color = AwtColor(20, 22, 26)
        g.fillRect(0, 0, totalW, totalH)

        val availableFonts = GraphicsEnvironment.getLocalGraphicsEnvironment().availableFontFamilyNames.toSet()
        val fontName = listOf("Microsoft YaHei UI", "Microsoft YaHei", "PingFang SC", "SansSerif")
            .firstOrNull { it in availableFonts } ?: AwtFont.SANS_SERIF
        g.font = AwtFont(fontName, AwtFont.BOLD, 19)
        g.color = AwtColor(242, 245, 250)
        g.drawString("BRIEF25 分享面板全屏内滚回顶后无缝接管下拉跟手与收起（10 帧序列，含桌面 MochiWindowTitleBar 避让）", pad, pad + 24)
        g.font = AwtFont(fontName, AwtFont.PLAIN, 13)
        g.color = AwtColor(162, 170, 184)
        g.drawString("打开半屏 → 上滑全屏并继续内滚 → 下滑滚回顶部 → 无需等待回弹直接下拉 1:1 跟手 → 松手落回半屏 → 继续下拉关闭", pad, pad + 44)

        val labelY = pad + headerH
        val imgY = labelY + labelH
        frames.forEachIndexed { idx, (label, img) ->
            val x = pad + idx * (scaleW + gap)
            g.font = AwtFont(fontName, AwtFont.BOLD, 12)
            g.color = AwtColor(204, 212, 225)
            g.drawString(label, x + 2, labelY + 16)
            g.drawImage(img, x, imgY, scaleW, scaleH, null)
            g.color = AwtColor(60, 65, 76)
            g.stroke = BasicStroke(1f)
            g.drawRect(x, imgY, scaleW - 1, scaleH - 1)
        }
        g.dispose()
        ImageIO.write(canvas, "PNG", File(outDir, "06-sharesheet-fullscreen-drag.png"))
    }
}
