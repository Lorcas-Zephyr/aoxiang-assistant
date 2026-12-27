// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.awt.BasicStroke
import java.awt.Color as AwtColor
import java.awt.Font as AwtFont
import java.awt.GraphicsEnvironment
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.window.MochiWindowScaffold

/**
 * BRIEF22 桌面端默认转场与共享顶栏接管验收：
 * 1) 桌面端默认转场为 [MochiPageTransition.IosPush]，且全屏默认不加回退圆角（`0px` 直角贴窗口）；
 * 2) 全屏侧推按 Android 同逻辑执行 `30%` 底层视差与压暗，面板（[LocalMochiNavSurface]）内按 Android 同逻辑跳过压暗；
 * 3) 共享顶栏在桌面默认侧推下原位接管（[SharedBarMotion] 四轴弹簧未作任何改动），按钮在整段转场任意帧均不被挤出或裁切；
 * 4) 导出同一时间点 9 帧（含开始、中段、收尾）分镜至 `artifacts/v030/06-desktop-default-ios-push-and-shared-bar.jpg`。
 */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class Nav20BaselineAndSharedBarDesktopTest {
    @Test
    fun desktopDefaultIosPushUsesSquareCornersSameDimmingLogicAndPreservesSharedBarWithoutSqueeze() {
        assertEquals(MochiPageTransition.IosPush, MochiPageTransition.PlatformDefault)
        assertFalse(platformUsesSlideFallbackCorner)

        val w = 440
        val h = 260
        val sampleTimesMs = listOf(0, 48, 80, 112, 144, 192, 256, 336, 464)
        val popSampleTimesMs = listOf(0, 32, 64, 96, 144, 192, 256, 336, 448)

        // 1. 桌面端 MochiWindowScaffold + 默认 MochiNavHost（不传 defaultTransition，走桌面默认 IosPush）
        lateinit var desktopNav: MochiNavigator
        val desktopScene = ImageComposeScene(width = w, height = h, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    MochiWindowScaffold(
                        title = "Mochi Desktop",
                        onMinimize = {},
                        onToggleMaximize = {},
                        onClose = {},
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        desktopNav = rememberMochiNavigator("shared-root")
                        MochiNavHost(
                            navigator = desktopNav,
                            windowGlass = false,
                        ) { route ->
                            DesktopSharedBarStagePage(route = route)
                        }
                    }
                }
            }
        }

        // 2. 面板（MochiNavSurface）内侧推对照：验证桌面端在面板内同样遵循 Android 的 inPanel 不压暗逻辑
        val panelColor = Color(0xFFF3F4F8)
        lateinit var fullScreenDimNav: MochiNavigator
        lateinit var panelNoDimNav: MochiNavigator
        val fullDimScene = ImageComposeScene(width = 300, height = 200, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    fullScreenDimNav = rememberMochiNavigator("root")
                    MochiNavHost(navigator = fullScreenDimNav, windowGlass = false) { route ->
                        if (route == "root") {
                            Box(Modifier.fillMaxSize().background(panelColor))
                        } else {
                            Box(Modifier.fillMaxSize().background(Color(0xFF007AFF)))
                        }
                    }
                }
            }
        }
        val panelNoDimScene = ImageComposeScene(width = 300, height = 200, density = Density(1f)) {
            CompositionLocalProvider(
                LocalMochiReduceMotion provides false,
                LocalMochiNavSurface provides MochiNavSurface(
                    corners = { MochiScreenCorners.None },
                    color = panelColor,
                    glass = null,
                    opaque = { 1f },
                    height = { 200 },
                    contentHeight = { 200 },
                ),
            ) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    panelNoDimNav = rememberMochiNavigator("root")
                    MochiNavHost(navigator = panelNoDimNav, windowGlass = false) { route ->
                        if (route == "root") {
                            Box(Modifier.fillMaxSize().background(panelColor))
                        } else {
                            Box(Modifier.fillMaxSize().background(Color(0xFF007AFF)))
                        }
                    }
                }
            }
        }

        try {
            // 校验全屏压暗 vs 面板内不压暗与 Android 完全同逻辑，且全屏进入页左上角为 0px 直角（不被 28dp 圆角裁漏底层）
            var dimClock = 0L
            fun stepDimPair(): Pair<BufferedImage, BufferedImage> {
                Snapshot.sendApplyNotifications()
                dimClock += 16_000_000L
                return Trans18FilmstripWriter.captureBufferedImage(fullDimScene, dimClock) to
                    Trans18FilmstripWriter.captureBufferedImage(panelNoDimScene, dimClock)
            }
            val restDimPair = run {
                repeat(3) { stepDimPair() }
                stepDimPair()
            }
            val restRootLuma = pixelLuma(restDimPair.first.getRGB(40, 100))

            fullScreenDimNav.push("child")
            panelNoDimNav.push("child")
            Snapshot.sendApplyNotifications()
            var checkedMidPush = false
            for (i in 0 until 30) {
                val (fullImg, panelImg) = stepDimPair()
                val p = fullScreenDimNav.entries.last().progress.value
                if (!checkedMidPush && p in 0.35f..0.65f) {
                    checkedMidPush = true
                    val fullUnderLuma = pixelLuma(fullImg.getRGB(30, 100))
                    val panelUnderLuma = pixelLuma(panelImg.getRGB(30, 100))
                    assertTrue(
                        "桌面全屏侧推底层应按 Android 同逻辑施加压暗 (rest=$restRootLuma, mid=$fullUnderLuma)",
                        fullUnderLuma < restRootLuma - 0.03f,
                    )
                    assertEquals(
                        "桌面面板内侧推底层应按 Android 同逻辑跳过压暗",
                        restRootLuma,
                        panelUnderLuma,
                        0.01f,
                    )
                    // 验证桌面全屏侧推进入页左上角紧贴 x = ceil(W*(1-p)) + 1, y = 1 处直接是纯正子页蓝（无 28dp 圆角缺口）
                    val incomingLeftX = (300f * (1f - p)).toInt() + 2
                    if (incomingLeftX in 2 until 295) {
                        val topCornerRgb = Color(fullImg.getRGB(incomingLeftX, 1))
                        assertTrue(
                            "桌面侧推左上角应保持 0px 直角无圆角裁切: x=$incomingLeftX, color=$topCornerRgb",
                            topCornerRgb.blue > 0.85f && topCornerRgb.red < 0.15f,
                        )
                    }
                }
            }
            assertTrue("应命中桌面侧推中段压暗与直角校验帧", checkedMidPush)

            // 录制桌面端 MochiWindowScaffold + 共享顶栏 Push / Pop 9 帧同时间点分镜并校验 SharedBarMotion 四轴弹簧
            var clock = 0L
            fun stepDesktop(): BufferedImage {
                Snapshot.sendApplyNotifications()
                clock += 16_000_000L
                return Trans18FilmstripWriter.captureBufferedImage(desktopScene, clock)
            }
            var restDesktop = stepDesktop()
            repeat(5) { restDesktop = stepDesktop() }

            val pushSampled = LinkedHashMap<Int, BufferedImage>()
            pushSampled[0] = restDesktop

            desktopNav.push("shared-more")
            Snapshot.sendApplyNotifications()
            val entry = desktopNav.entries.last()
            assertEquals(MochiPageTransition.IosPush, desktopNav.effectiveTransition(entry))

            val refMotion = SharedBarMotion(0f)
            refMotion.retarget(1f)
            var motionCompared = 0
            var elapsedMs = 0
            while (elapsedMs < sampleTimesMs.last()) {
                val img = stepDesktop()
                elapsedMs += 16
                // 窗口标题栏 38dp 下方的页内 MochiTitleBar 右侧共享按钮区 [w-148..w-10, 40..84] 每帧均不得被挤出或消失
                assertTopBarControlVisible(img, bandY = 40..84, label = "Desktop IosPush Push t=${elapsedMs}ms")

                val pose = entry.barMotion.pose
                if (pose != null && pose.outer > 0f) {
                    refMotion.advance(0.016f)
                    val refPose = if (refMotion.atRest(1f)) SharedBarPose(1f, 1f, 1f, 0f) else checkNotNull(refMotion.pose)
                    assertEquals(refPose.visibility, pose.visibility, 1e-4f)
                    assertEquals(refPose.outer, pose.outer, 1e-4f)
                    assertEquals(refPose.inner, pose.inner, 1e-4f)
                    assertEquals(refPose.pull, pose.pull, 1e-4f)
                    motionCompared++
                }
                if (elapsedMs in sampleTimesMs) {
                    pushSampled[elapsedMs] = img
                }
            }
            assertTrue("桌面侧推应完整驱动未改动的 SharedBarMotion 四轴弹簧 (actual=$motionCompared)", motionCompared >= 18)

            repeat(12) { stepDesktop() }
            val settledChild = stepDesktop()
            val popSampled = LinkedHashMap<Int, BufferedImage>()
            popSampled[0] = settledChild

            assertTrue(desktopNav.pop())
            Snapshot.sendApplyNotifications()
            var popElapsedMs = 0
            while (popElapsedMs < popSampleTimesMs.last()) {
                val img = stepDesktop()
                popElapsedMs += 16
                assertTopBarControlVisible(img, bandY = 40..84, label = "Desktop IosPush Pop t=${popElapsedMs}ms")
                if (popElapsedMs in popSampleTimesMs) {
                    popSampled[popElapsedMs] = img
                }
            }

            val v030Dir = resolveV030OutDir()
            if (v030Dir != null) {
                writeNineFrameSheet(
                    outFile = File(v030Dir, "06-desktop-default-ios-push-and-shared-bar.jpg"),
                    sheetTitle = "BRIEF22 桌面端默认 IosPush 侧推（0px 直角 / 同安卓压暗视差 / 共享顶栏原位水滴变形零挤压）9 帧分镜",
                    rows = listOf(
                        NineFrameRow(
                            title = "桌面默认 IosPush 推入（Push：双按钮「编辑 + 新建」-> 单圆「...」）",
                            subtitle = "MochiWindowScaffold 下全屏 0px 直角贴窗、30% 底层视差 + 18% 压暗，顶栏共享按钮原位汇合不被挤掉",
                            frames = sampleTimesMs.map { checkNotNull(pushSampled[it]) },
                            labels = sampleTimesMs.mapIndexed { idx, t -> "#${idx + 1} t=${t}ms" },
                        ),
                        NineFrameRow(
                            title = "桌面默认 IosPush 返回（Pop：单圆「...」-> 双按钮「编辑 + 新建」萌芽断颈分裂）",
                            subtitle = "Page(0.42s) 临界阻尼退场，顶栏单圆在原位拉出液桥断颈分裂并微回弹落位，全程零裁切零挤压",
                            frames = popSampleTimesMs.map { checkNotNull(popSampled[it]) },
                            labels = popSampleTimesMs.mapIndexed { idx, t -> "#${idx + 1} t=${t}ms" },
                        ),
                    ),
                )
            }
        } finally {
            desktopScene.close()
            fullDimScene.close()
            panelNoDimScene.close()
        }
    }

    private fun pixelLuma(rgb: Int): Float {
        val r = ((rgb shr 16) and 0xFF) / 255f
        val g = ((rgb shr 8) and 0xFF) / 255f
        val b = (rgb and 0xFF) / 255f
        return 0.2126f * r + 0.7152f * g + 0.0722f * b
    }

    private fun assertTopBarControlVisible(image: BufferedImage, bandY: IntRange, label: String) {
        val bgRgb = image.getRGB(image.width / 2, bandY.first + 2)
        val bgR = (bgRgb shr 16) and 0xFF
        val bgG = (bgRgb shr 8) and 0xFF
        val bgB = bgRgb and 0xFF
        var contrastPixels = 0
        val xStart = (image.width - 148).coerceAtLeast(0)
        val xEnd = (image.width - 10).coerceAtLeast(xStart)
        for (y in bandY) {
            if (y !in 0 until image.height) continue
            for (x in xStart until xEnd) {
                val rgb = image.getRGB(x, y)
                val dr = abs(((rgb shr 16) and 0xFF) - bgR)
                val dg = abs(((rgb shr 8) and 0xFF) - bgG)
                val db = abs((rgb and 0xFF) - bgB)
                if (dr + dg + db >= 22) {
                    contrastPixels++
                }
            }
        }
        assertTrue("$label 顶栏右侧共享按钮像素不足 (actual=$contrastPixels)", contrastPixels >= 25)
    }

    private fun resolveV030OutDir(): File? {
        val cwd = File(System.getProperty("user.dir") ?: return null)
        val repoRoot = if (File(cwd, "settings.gradle.kts").isFile) cwd else cwd.parentFile ?: return null
        return File(repoRoot, "artifacts/v030").apply { mkdirs() }
    }

    private data class NineFrameRow(val title: String, val subtitle: String, val frames: List<BufferedImage>, val labels: List<String>)

    private fun writeNineFrameSheet(outFile: File, sheetTitle: String, rows: List<NineFrameRow>) {
        if (rows.isEmpty()) return
        val first = rows.first().frames.first()
        val fw = first.width
        val fh = first.height
        val cols = rows.first().frames.size
        val pad = 24
        val gap = 12
        val headerH = 54
        val rowHeadH = 48
        val labelH = 24
        val rowGap = 22

        val totalW = pad * 2 + cols * fw + (cols - 1) * gap
        val rowH = rowHeadH + labelH + fh + rowGap
        val totalH = pad * 2 + headerH + rows.size * rowH - rowGap

        val out = BufferedImage(totalW, totalH, BufferedImage.TYPE_INT_RGB)
        val g = out.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB)
        g.color = AwtColor(20, 22, 26)
        g.fillRect(0, 0, totalW, totalH)

        val avail = GraphicsEnvironment.getLocalGraphicsEnvironment().availableFontFamilyNames.toSet()
        val family = listOf("Microsoft YaHei UI", "Microsoft YaHei", "PingFang SC", "SansSerif")
            .firstOrNull { it in avail } ?: AwtFont.SANS_SERIF
        g.font = AwtFont(family, AwtFont.BOLD, 22)
        g.color = AwtColor(244, 246, 250)
        g.drawString(sheetTitle, pad, pad + 28)

        var y = pad + headerH
        for (row in rows) {
            g.font = AwtFont(family, AwtFont.BOLD, 17)
            g.color = AwtColor(238, 241, 247)
            g.drawString(row.title, pad, y + 20)
            g.font = AwtFont(family, AwtFont.PLAIN, 13)
            g.color = AwtColor(158, 166, 180)
            g.drawString(row.subtitle, pad, y + 40)

            val ly = y + rowHeadH
            val iy = ly + labelH
            for (c in 0 until cols) {
                val x = pad + c * (fw + gap)
                g.font = AwtFont(family, AwtFont.BOLD, 12)
                g.color = AwtColor(196, 204, 218)
                g.drawString(row.labels[c], x + 2, ly + 16)
                g.drawImage(row.frames[c], x, iy, fw, fh, null)
                g.color = AwtColor(58, 63, 74)
                g.stroke = BasicStroke(1f)
                g.drawRect(x, iy, fw - 1, fh - 1)
            }
            y += rowH
        }
        g.dispose()

        outFile.parentFile?.mkdirs()
        val writer = ImageIO.getImageWritersByFormatName("jpg").next()
        ImageIO.createImageOutputStream(outFile).use { ios ->
            writer.output = ios
            val param = writer.defaultWriteParam.apply {
                compressionMode = ImageWriteParam.MODE_EXPLICIT
                compressionQuality = 0.90f
            }
            writer.write(null, IIOImage(out, null, null), param)
        }
        writer.dispose()
    }
}

@Composable
private fun DesktopSharedBarStagePage(route: String) {
    val isRoot = route == "shared-root"
    Column(
        Modifier
            .fillMaxSize()
            .background(MochiDefaults.groupedBackground()),
    ) {
        MochiTitleBar(
            title = if (isRoot) "共享顶栏" else "所有备忘录",
            subtitle = if (isRoot) "双按钮汇合" else "单圆更多按钮",
            navigationIcon = {
                if (!isRoot) MochiBackButton()
            },
            actions = {
                if (isRoot) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MochiBarButton(
                            text = "编辑",
                            onClick = {},
                            navId = "bar-edit",
                        )
                        MochiBarIconButton(
                            onClick = {},
                            navId = "bar-new",
                            contentKey = "icon-plus",
                        ) {
                            PlusGlyph(MochiTheme.colorScheme.onSurface)
                        }
                    }
                } else {
                    MochiBarIconButton(
                        onClick = {},
                        navId = "bar-more",
                        contentKey = "icon-more",
                    ) {
                        DotsGlyph(MochiTheme.colorScheme.onSurface)
                    }
                }
            },
        )
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .background(if (isRoot) Color(0xFF1D4ED8) else Color(0xFF0F766E))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (isRoot) "桌面默认侧推根页" else "桌面默认侧推子页 (0px 直角)",
                    style = MochiTheme.textStyles.footnote.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                )
                Text(
                    text = "IosPush",
                    style = MochiTheme.textStyles.footnote,
                    color = Color.White.copy(alpha = 0.88f),
                )
            }
            MochiListSection {
                MochiListRow(
                    title = if (isRoot) "所有备忘录" else "共享顶栏变形状态",
                    value = if (isRoot) "2 -> 1" else "1 -> 2",
                    chevron = isRoot,
                )
                MochiListRow(
                    title = "底层视差与压暗",
                    value = "30% / 18%",
                )
            }
        }
    }
}

@Composable
private fun PlusGlyph(color: Color) {
    Canvas(Modifier.size(18.dp)) {
        val c = center
        val r = size.minDimension * 0.36f
        val sw = 2.dp.toPx()
        drawLine(color, Offset(c.x - r, c.y), Offset(c.x + r, c.y), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(color, Offset(c.x, c.y - r), Offset(c.x, c.y + r), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
private fun DotsGlyph(color: Color) {
    Canvas(Modifier.size(18.dp)) {
        val cy = center.y
        val step = size.width * 0.24f
        val r = 1.6.dp.toPx()
        drawCircle(color, r, Offset(center.x - step, cy))
        drawCircle(color, r, Offset(center.x, cy))
        drawCircle(color, r, Offset(center.x + step, cy))
    }
}
