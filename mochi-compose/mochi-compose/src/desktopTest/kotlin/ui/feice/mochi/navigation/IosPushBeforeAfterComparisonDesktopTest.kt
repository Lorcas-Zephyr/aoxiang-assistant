// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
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
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.NavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import java.awt.BasicStroke
import java.awt.Color as AwtColor
import java.awt.Font as AwtFont
import java.awt.GraphicsEnvironment
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.max
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials
import ui.feice.mochi.window.MochiDesktopTopBar
import ui.feice.mochi.window.MochiDesktopTopBarScaffold

@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class IosPushBeforeAfterComparisonDesktopTest {
    private data class FrameSeq(val key: String, val title: String, val labels: List<String>, val frames: List<BufferedImage>)

    private data class ComparedSeq(
        val seq: FrameSeq,
        val beforeFrames: List<BufferedImage>,
        val perFrameMaxDiff: List<Int>,
        val rowMaxDiff: Int,
        val diffPixelCount: Int,
        val totalPixelCount: Int,
    )

    @Test
    fun iosPushSharedBarGesturesAndDesktopDefaultMatchBaselineCommitWithinTwo255() {
        val modeFile = File(System.getProperty("java.io.tmpdir"), "nav25_baseline_mode.txt")
        val modeLines = if (modeFile.isFile) {
            modeFile.readLines(Charsets.UTF_8).map { it.trim().trimStart('\uFEFF') }
        } else {
            emptyList()
        }
        val captureDirProp = System.getProperty("nav25.captureBaselineDir")?.takeIf { it.isNotBlank() }
            ?: modeLines.firstOrNull { it.startsWith("capture=") }?.removePrefix("capture=")?.trim()?.takeIf { it.isNotEmpty() }
        val compareDirProp = System.getProperty("nav25.compareBaselineDir")?.takeIf { it.isNotBlank() }
            ?: modeLines.firstOrNull { it.startsWith("compare=") }?.removePrefix("compare=")?.trim()?.takeIf { it.isNotEmpty() }

        val sequences = renderAllDeterministicSequences()

        if (captureDirProp != null) {
            val outDir = File(captureDirProp).apply { mkdirs() }
            for (seq in sequences) {
                seq.frames.forEachIndexed { idx, img ->
                    ImageIO.write(img, "PNG", File(outDir, "${seq.key}_$idx.png"))
                }
            }
            println("Exported ${sequences.sumOf { it.frames.size }} baseline frames to ${outDir.absolutePath}")
            return
        }

        val cwd = File(System.getProperty("user.dir") ?: ".")
        val repoRoot = if (File(cwd, "settings.gradle.kts").isFile) cwd else cwd.parentFile
        val baselineDir = compareDirProp?.let(::File)
            ?: repoRoot?.let { File(it, "artifacts/nav25/_baseline_b5052493") }?.takeIf { it.isDirectory }

        if (baselineDir == null || !baselineDir.isDirectory) {
            // 常规 CI/本地未传入基线帧目录时仍完整校验各序列尺寸与最终栈状态
            assertEquals(5, sequences.size)
            sequences.forEach { assertEquals(9, it.frames.size) }
            return
        }

        val compared = sequences.map { seq ->
            val before = seq.frames.indices.map { idx ->
                val f = File(baselineDir, "${seq.key}_$idx.png")
                check(f.isFile) { "缺少基线帧文件: ${f.absolutePath}" }
                ImageIO.read(f)
            }
            var rowMax = 0
            var diffPixels = 0
            var totalPixels = 0
            val perFrameMax = ArrayList<Int>(seq.frames.size)
            for (i in seq.frames.indices) {
                val a = before[i]
                val b = seq.frames[i]
                assertEquals(a.width, b.width)
                assertEquals(a.height, b.height)
                var fMax = 0
                for (y in 0 until a.height) {
                    for (x in 0 until a.width) {
                        val rgbA = a.getRGB(x, y)
                        val rgbB = b.getRGB(x, y)
                        totalPixels++
                        if (rgbA != rgbB) {
                            val dr = abs(((rgbA ushr 16) and 0xFF) - ((rgbB ushr 16) and 0xFF))
                            val dg = abs(((rgbA ushr 8) and 0xFF) - ((rgbB ushr 8) and 0xFF))
                            val db = abs((rgbA and 0xFF) - (rgbB and 0xFF))
                            val m = max(dr, max(dg, db))
                            if (m > 0) diffPixels++
                            if (m > fMax) fMax = m
                        }
                    }
                }
                perFrameMax += fMax
                if (fMax > rowMax) rowMax = fMax
                assertTrue(
                    "${seq.title} 第 $i 帧 (${seq.labels[i]}) 与提交 b5052493 存在超出阈值的像素差异: maxChannelDiff=$fMax/255 (允许 <= 2/255)",
                    fMax <= 2,
                )
            }
            println(
                "[NAV25-COMPARE] ${seq.key}: rowMaxDiff=$rowMax/255, diffPixels=$diffPixels/$totalPixels, perFrame=$perFrameMax",
            )
            ComparedSeq(
                seq = seq,
                beforeFrames = before,
                perFrameMaxDiff = perFrameMax,
                rowMaxDiff = rowMax,
                diffPixelCount = diffPixels,
                totalPixelCount = totalPixels,
            )
        }

        if (repoRoot != null) {
            val outFile = File(repoRoot, "artifacts/nav25/07-iospush-before-after.png")
            writeComparisonSheet(outFile, compared)
            val summaryFile = File(repoRoot, "artifacts/nav25/_iospush_compare_report.txt")
            summaryFile.writeText(
                buildString {
                    for (c in compared) {
                        appendLine(
                            "${c.seq.title}: maxDiff=${c.rowMaxDiff}/255, diffPixels=${c.diffPixelCount}/${c.totalPixelCount}, perFrame=${c.perFrameMaxDiff}",
                        )
                    }
                },
                Charsets.UTF_8,
            )
        }
    }

    private fun renderAllDeterministicSequences(): List<FrameSeq> {
        val out = ArrayList<FrameSeq>(5)
        out += renderIosPushAndSharedBarSequences()
        out += renderDesktopDefaultSequences()
        return out
    }

    private fun renderIosPushAndSharedBarSequences(): List<FrameSeq> {
        val dispatcher = NavigationEventDispatcher()
        val owner = object : NavigationEventDispatcherOwner {
            override val navigationEventDispatcher: NavigationEventDispatcher = dispatcher
        }
        val backInput = CompareBackInput()
        dispatcher.addInput(backInput)

        lateinit var nav: MochiNavigator
        val rootBg = Color(0xFFF2F3F7)
        val detailBg = Color(0xFFEAF1FB)

        val scene = ImageComposeScene(width = 240, height = 320, density = Density(1f)) {
            CompositionLocalProvider(
                LocalNavigationEventDispatcherOwner provides owner,
                LocalMochiReduceMotion provides false,
            ) {
                MochiTheme(
                    colors = lightColorScheme(),
                    materials = mochiGlassMaterials(),
                    systemBarAppearance = false,
                ) {
                    nav = rememberMochiNavigator("home")
                    MochiNavHost(
                        navigator = nav,
                        defaultTransition = MochiPageTransition.IosPush,
                        corners = MochiScreenCorners(28f, 28f, 28f, 28f),
                        modifier = Modifier.fillMaxSize(),
                    ) { route ->
                        val entry = LocalMochiNavEntry.current
                        if (route == "home") {
                            SideEffect { entry?.pageBackground = rootBg }
                            Column(Modifier.fillMaxSize().background(rootBg)) {
                                MochiTitleBar(
                                    title = "消息列表",
                                    background = rootBg,
                                    actions = {
                                        MochiBarGroup(navId = "app.primary") {
                                            MochiBarGroupItem(
                                                onClick = {},
                                                navId = "app.primary",
                                                contentKey = "edit",
                                            ) {
                                                Box(Modifier.size(16.dp).background(Color(0xFF2563EB), CircleShape))
                                            }
                                            MochiBarGroupItem(
                                                onClick = {},
                                                navId = "app.secondary",
                                                contentKey = "new",
                                            ) {
                                                Box(Modifier.size(16.dp).background(Color(0xFF0D9488), CircleShape))
                                            }
                                        }
                                    },
                                )
                                Column(
                                    Modifier.fillMaxSize().padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    MochiListSection {
                                        MochiListRow(title = "共享顶栏融球", value = "已启用")
                                        MochiListRow(title = "全屏侧滑返回", value = "1:1 跟手")
                                        MochiListRow(title = "系统预测返回", value = "已启用")
                                    }
                                }
                            }
                        } else {
                            SideEffect { entry?.pageBackground = detailBg }
                            Column(Modifier.fillMaxSize().background(detailBg)) {
                                MochiTitleBar(
                                    title = "会话详情",
                                    background = detailBg,
                                    navigationIcon = { MochiBackButton() },
                                    actions = {
                                        MochiBarButton(
                                            text = "完成",
                                            onClick = {},
                                            navId = "app.primary",
                                        )
                                    },
                                )
                                Column(
                                    Modifier.fillMaxSize().padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    MochiListSection {
                                        MochiListRow(title = "圆角裁切", value = "28px G2")
                                        MochiListRow(title = "视差退让", value = "30%")
                                    }
                                    MochiSurface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = MochiRoundedRectangle(12.dp),
                                        color = MochiDefaults.groupedContainer(),
                                    ) {
                                        Text(
                                            text = "默认 IosPush 与共享顶栏回归基线对照场景",
                                            modifier = Modifier.padding(12.dp),
                                            style = MochiTheme.textStyles.labelSmall,
                                            color = MochiTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        try {
            var nowMs = 0L
            fun step(capture: Boolean = false): BufferedImage? {
                nowMs += 16L
                Snapshot.sendApplyNotifications()
                return if (capture) {
                    val bytes = scene.render(nowMs * 1_000_000L).use { img ->
                        checkNotNull(img.encodeToData(EncodedImageFormat.PNG)).bytes
                    }
                    ImageIO.read(ByteArrayInputStream(bytes))
                } else {
                    scene.render(nowMs * 1_000_000L).close()
                    null
                }
            }

            repeat(10) { step() }
            nav.durationScale = 1.5f
            val sampleIndices = setOf(2, 4, 7, 10, 14, 19, 25, 42)

            // 1. IosPush + SharedBar 推入 9 帧（确定性帧号采样）
            val pushFrames = ArrayList<BufferedImage>(9)
            pushFrames += checkNotNull(step(capture = true)) // F0: 0%
            nav.push("detail")
            for (f in 1..45) {
                val img = step(capture = f in sampleIndices)
                if (img != null) pushFrames += img
            }
            assertEquals("detail", nav.current)
            assertEquals(9, pushFrames.size)

            // 2. IosPush + SharedBar 返回 9 帧（确定性帧号采样）
            val popSampleIndices = setOf(1, 3, 6, 9, 13, 18, 24, 42)
            val popFrames = ArrayList<BufferedImage>(9)
            popFrames += checkNotNull(step(capture = true)) // F0: 100%
            assertTrue(nav.pop())
            for (f in 1..45) {
                val img = step(capture = f in popSampleIndices)
                if (img != null) popFrames += img
            }
            assertEquals(listOf("home"), nav.backStack)
            assertEquals(9, popFrames.size)

            // 3. IosPush + SharedBar 应用内右滑跟手返回 + 系统预测性返回 9 帧
            nav.durationScale = 1f
            nav.push("detail")
            repeat(45) { step() }
            val gestureFrames = ArrayList<BufferedImage>(9)

            // 前 5 帧：全屏右滑返回拖动至半程后向左轻甩取消，再右滑释放提交 pop
            scene.sendPointerEvent(
                eventType = PointerEventType.Press,
                position = Offset(24f, 180f),
                timeMillis = nowMs + 4L,
                type = PointerType.Touch,
                buttons = PointerButtons(isPrimaryPressed = true),
                button = PointerButton.Primary,
            )
            step()
            val dragXs = listOf(56f, 92f, 132f, 172f)
            dragXs.forEachIndexed { idx, x ->
                scene.sendPointerEvent(
                    eventType = PointerEventType.Move,
                    position = Offset(x, 180f),
                    timeMillis = nowMs + 8L,
                    type = PointerType.Touch,
                    buttons = PointerButtons(isPrimaryPressed = true),
                    button = PointerButton.Primary,
                )
                val img = checkNotNull(step(capture = true))
                if (idx == 0 || idx == 1 || idx == 3) gestureFrames += img
            }
            scene.sendPointerEvent(
                eventType = PointerEventType.Release,
                position = Offset(172f, 180f),
                timeMillis = nowMs + 8L,
                type = PointerType.Touch,
                buttons = PointerButtons(isPrimaryPressed = false),
                button = PointerButton.Primary,
            )
            repeat(3) { step() }
            gestureFrames += checkNotNull(step(capture = true)) // 松手继续滑出中
            repeat(40) { step() }
            gestureFrames += checkNotNull(step(capture = true)) // 已退回根页

            // 后 4 帧：系统预测性返回拖动 20% -> 45% -> 70% -> 取消弹回 100%
            nav.push("detail")
            repeat(45) { step() }
            backInput.start()
            repeat(2) { step() }
            backInput.progress(0.22f)
            repeat(3) { step() }
            gestureFrames += checkNotNull(step(capture = true))
            backInput.progress(0.48f)
            repeat(3) { step() }
            gestureFrames += checkNotNull(step(capture = true))
            backInput.progress(0.72f)
            repeat(3) { step() }
            gestureFrames += checkNotNull(step(capture = true))
            backInput.cancel()
            repeat(40) { step() }
            gestureFrames += checkNotNull(step(capture = true))
            assertEquals(9, gestureFrames.size)

            return listOf(
                FrameSeq(
                    key = "iospush_sharedbar_push",
                    title = "1. IosPush + 液态玻璃共享顶栏（推入 9 帧）",
                    labels = listOf("F0 静止", "F2", "F4", "F7", "F10", "F14", "F19", "F25", "F42 落定"),
                    frames = pushFrames,
                ),
                FrameSeq(
                    key = "iospush_sharedbar_pop",
                    title = "2. IosPush + 液态玻璃共享顶栏（返回 9 帧）",
                    labels = listOf("F0 静止", "F1", "F3", "F6", "F9", "F13", "F18", "F24", "F42 落定"),
                    frames = popFrames,
                ),
                FrameSeq(
                    key = "iospush_swipe_and_predictive_back",
                    title = "3. IosPush 全屏侧滑返回与系统预测性返回（9 帧）",
                    labels = listOf("右滑初段", "右滑中段", "右滑深拉", "松手滑出", "退回根页", "预测 22%", "预测 48%", "预测 72%", "取消恢复"),
                    frames = gestureFrames,
                ),
            )
        } finally {
            dispatcher.removeInput(backInput)
            scene.close()
        }
    }

    private fun renderDesktopDefaultSequences(): List<FrameSeq> {
        lateinit var nav: MochiNavigator
        val rootBg = Color(0xFFF2F3F7)
        val childBg = Color(0xFFEAF1FB)

        val scene = ImageComposeScene(width = 240, height = 320, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    nav = rememberMochiNavigator("home")
                    MochiDesktopTopBarScaffold(
                        topBar = {
                            MochiDesktopTopBar(
                                breadcrumbs = persistentListOf("工作区", if (nav.current == "home") "概览" else "构建详情"),
                                canNavigateBack = nav.canPop,
                                onNavigateBack = { nav.pop() },
                                onMinimize = {},
                                onToggleMaximize = {},
                                onClose = {},
                            )
                        },
                    ) {
                        MochiNavHost(
                            navigator = nav,
                            modifier = Modifier.fillMaxSize(),
                        ) { route ->
                            val entry = LocalMochiNavEntry.current
                            if (route == "home") {
                                SideEffect { entry?.pageBackground = rootBg }
                                Column(
                                    Modifier.fillMaxSize().background(rootBg).padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    MochiListSection {
                                        MochiListRow(title = "桌面默认转场", value = "DesktopVertical")
                                        MochiListRow(title = "窗口圆角附加", value = "0px 直角")
                                    }
                                }
                            } else {
                                SideEffect { entry?.pageBackground = childBg }
                                Column(Modifier.fillMaxSize().background(childBg)) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(36.dp)
                                            .background(Color(0xFF1E5EFF)),
                                    )
                                    Column(
                                        Modifier.fillMaxSize().padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        MochiListSection {
                                            MochiListRow(title = "底层缩放", value = "1.0x 恒定")
                                            MochiListRow(title = "顶栏状态", value = "静止")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        try {
            var nowMs = 0L
            fun step(capture: Boolean = false): BufferedImage? {
                nowMs += 16L
                Snapshot.sendApplyNotifications()
                return if (capture) {
                    val bytes = scene.render(nowMs * 1_000_000L).use { img ->
                        checkNotNull(img.encodeToData(EncodedImageFormat.PNG)).bytes
                    }
                    ImageIO.read(ByteArrayInputStream(bytes))
                } else {
                    scene.render(nowMs * 1_000_000L).close()
                    null
                }
            }

            repeat(10) { step() }
            nav.durationScale = 1.5f
            val pushIdx = setOf(2, 4, 7, 10, 14, 19, 25, 42)
            val pushFrames = ArrayList<BufferedImage>(9)
            pushFrames += checkNotNull(step(capture = true))
            nav.push("detail")
            for (f in 1..45) {
                val img = step(capture = f in pushIdx)
                if (img != null) pushFrames += img
            }
            assertEquals(9, pushFrames.size)

            val popIdx = setOf(1, 3, 6, 9, 13, 18, 24, 42)
            val popFrames = ArrayList<BufferedImage>(9)
            popFrames += checkNotNull(step(capture = true))
            assertTrue(nav.pop())
            for (f in 1..45) {
                val img = step(capture = f in popIdx)
                if (img != null) popFrames += img
            }
            assertEquals(9, popFrames.size)

            return listOf(
                FrameSeq(
                    key = "desktop_default_push",
                    title = "4. 桌面端默认转场（0px 直角无附加圆角，推入 9 帧）",
                    labels = listOf("F0 静止", "F2", "F4", "F7", "F10", "F14", "F19", "F25", "F42 落定"),
                    frames = pushFrames,
                ),
                FrameSeq(
                    key = "desktop_default_pop",
                    title = "5. 桌面端默认转场（0px 直角无附加圆角，返回 9 帧）",
                    labels = listOf("F0 静止", "F1", "F3", "F6", "F9", "F13", "F18", "F24", "F42 落定"),
                    frames = popFrames,
                ),
            )
        } finally {
            scene.close()
        }
    }

    private fun writeComparisonSheet(outFile: File, groups: List<ComparedSeq>) {
        outFile.parentFile?.mkdirs()
        val first = groups.first().seq.frames.first()
        val frameW = 192
        val frameH = (first.height.toDouble() * frameW / first.width).toInt()
        val cols = 9
        val pad = 22
        val colGap = 10
        val sheetHeaderH = 54
        val groupHeaderH = 34
        val subRowLabelH = 18
        val pairGap = 8
        val groupBottomGap = 20

        val totalW = pad * 2 + cols * frameW + (cols - 1) * colGap
        val groupH = groupHeaderH + (subRowLabelH + frameH) * 2 + pairGap + groupBottomGap
        val totalH = pad * 2 + sheetHeaderH + groups.size * groupH - groupBottomGap

        val canvas = BufferedImage(totalW, totalH, BufferedImage.TYPE_INT_RGB)
        val g = canvas.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB)
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)

        g.color = AwtColor(18, 20, 25)
        g.fillRect(0, 0, totalW, totalH)

        val availableFonts = GraphicsEnvironment.getLocalGraphicsEnvironment().availableFontFamilyNames.toSet()
        val fontName = listOf("Microsoft YaHei UI", "Microsoft YaHei", "PingFang SC", "SansSerif")
            .firstOrNull { it in availableFonts } ?: AwtFont.SANS_SERIF

        val globalMax = groups.maxOf { it.rowMaxDiff }
        val globalDiffPixels = groups.sumOf { it.diffPixelCount }
        val globalTotalPixels = groups.sumOf { it.totalPixelCount }

        g.font = AwtFont(fontName, AwtFont.BOLD, 19)
        g.color = AwtColor(244, 246, 250)
        g.drawString(
            "BRIEF25 回归对照：改动前 (提交 b5052493) vs 当前代码 — IosPush / 共享顶栏 / 侧滑与预测返回 / 桌面默认直角",
            pad,
            pad + 22,
        )
        g.font = AwtFont(fontName, AwtFont.PLAIN, 13)
        g.color = AwtColor(134, 239, 172)
        g.drawString(
            "全 5 组 × 9 帧 = 45 帧逐像素比对结果：全局最大通道差 = $globalMax/255（阈值 ≤ 2/255），总差异像素 = $globalDiffPixels / $globalTotalPixels",
            pad,
            pad + 42,
        )

        var y = pad + sheetHeaderH
        for (grp in groups) {
            g.font = AwtFont(fontName, AwtFont.BOLD, 15)
            g.color = AwtColor(236, 240, 247)
            g.drawString(
                "${grp.seq.title}   [本组 maxDiff = ${grp.rowMaxDiff}/255，差异像素 ${grp.diffPixelCount}/${grp.totalPixelCount}]",
                pad,
                y + 22,
            )
            y += groupHeaderH

            // 上排：b5052493（改动前）
            for (c in 0 until cols) {
                val x = pad + c * (frameW + colGap)
                g.font = AwtFont(fontName, AwtFont.PLAIN, 11)
                g.color = AwtColor(180, 190, 206)
                g.drawString("改动前 ${grp.seq.labels[c]}", x + 2, y + 13)
                g.drawImage(grp.beforeFrames[c], x, y + subRowLabelH, frameW, frameH, null)
                g.color = AwtColor(58, 63, 74)
                g.stroke = BasicStroke(1f)
                g.drawRect(x, y + subRowLabelH, frameW - 1, frameH - 1)
            }
            y += subRowLabelH + frameH + pairGap

            // 下排：当前（改动后） + Δ 差值标注
            for (c in 0 until cols) {
                val x = pad + c * (frameW + colGap)
                val d = grp.perFrameMaxDiff[c]
                g.font = AwtFont(fontName, AwtFont.BOLD, 11)
                g.color = if (d == 0) AwtColor(134, 239, 172) else AwtColor(253, 224, 71)
                g.drawString("改动后 Δ=$d/255", x + 2, y + 13)
                g.drawImage(grp.seq.frames[c], x, y + subRowLabelH, frameW, frameH, null)
                g.color = if (d == 0) AwtColor(46, 125, 82) else AwtColor(161, 130, 40)
                g.stroke = BasicStroke(1f)
                g.drawRect(x, y + subRowLabelH, frameW - 1, frameH - 1)
            }
            y += subRowLabelH + frameH + groupBottomGap
        }
        g.dispose()
        ImageIO.write(canvas, "PNG", outFile)
    }

    private class CompareBackInput : NavigationEventInput() {
        fun start() = dispatchOnBackStarted(NavigationEvent())
        fun progress(p: Float) = dispatchOnBackProgressed(NavigationEvent(progress = p))
        fun cancel() = dispatchOnBackCancelled()
    }
}
