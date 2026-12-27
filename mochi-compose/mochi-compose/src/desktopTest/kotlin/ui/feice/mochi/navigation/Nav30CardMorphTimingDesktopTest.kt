// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.awt.Color as AwtColor
import java.awt.Font as AwtFont
import java.awt.GraphicsEnvironment
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.ImageIO
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme

/**
 * BRIEF30：主页卡片 → 整页的默认转场时间曲线与逐帧画面。
 * 用默认 [MochiNavDefaults.spec] 实际跑 [MochiNavHost]，按 16ms 一帧记录尺寸 / 位移 / 圆角进度与内容显隐，
 * 输出到 `artifacts/fix30/nav-morph-*`。
 */
@OptIn(ExperimentalComposeUiApi::class)
class Nav30CardMorphTimingDesktopTest {
    private class Sample(
        val ms: Int,
        val progress: Float,
        val move: Float,
        val clip: Float,
        val sourceAlpha: Float,
        val pageAlpha: Float,
        val image: BufferedImage,
    )

    @Test
    fun cardMorphFollowsSourceSprings() {
        val w = 390
        val h = 844
        lateinit var nav: MochiNavigator
        val scene = ImageComposeScene(width = w, height = h, density = Density(1f)) {
            androidx.compose.runtime.CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = darkColorScheme(), systemBarAppearance = false) {
                    nav = rememberMochiNavigator("catalog")
                    MochiNavHost(navigator = nav, modifier = Modifier.fillMaxSize()) { route ->
                        if (route == "catalog") CatalogStage() else DetailStage()
                    }
                }
            }
        }
        val frameNs = 16_000_000L
        var clock = 0L
        fun render(): BufferedImage {
            Snapshot.sendApplyNotifications()
            clock += frameNs
            val bytes = scene.render(clock).use { checkNotNull(it.encodeToData(EncodedImageFormat.PNG)).bytes }
            return ImageIO.read(ByteArrayInputStream(bytes))
        }
        try {
            repeat(6) { render() }
            val geo = NavGeometry(nav).apply {
                size = Size(w.toFloat(), h.toFloat())
            }

            fun sample(e: MochiNavEntry, ms: Int, img: BufferedImage, inStack: Boolean): Sample {
                if (!inStack) return Sample(ms, 0f, 0f, 0f, 1f, 0f, img)
                geo.spec = MochiNavSpec(MochiMotionTokensForTest, MochiMotionTokensForTest, MochiMotionTokensForTest)
                val f = geo.frame(e)
                return Sample(ms, e.progress.value, e.move.value, effectiveClip(e), f.sourceAlpha, f.pageAlpha, img)
            }

            // 打开
            val openStart = render()
            nav.push("detail", from = SourceKey)
            Snapshot.sendApplyNotifications()
            val entry = nav.entries.last()
            val open = ArrayList<Sample>()
            open += Sample(0, 0f, 0f, 0f, 1f, 0f, openStart)
            for (i in 1..80) {
                val img = render()
                open += sample(entry, i * 16, img, true)
                if (!nav.isTransitioning && entry.progress.value == 1f && i > 4) break
            }
            assertEquals(1f, entry.progress.value, 1e-4f)

            // 收起
            repeat(4) { render() }
            val closeStartImg = render()
            assertTrue(nav.pop())
            val close = ArrayList<Sample>()
            close += Sample(0, 1f, 1f, 1f, 0f, 1f, closeStartImg)
            for (i in 1..80) {
                val img = render()
                val alive = entry in nav.entries
                close += sample(entry, i * 16, img, alive)
                if (!alive) break
            }
            assertEquals(listOf("catalog"), nav.backStack)

            val report = StringBuilder()
            fun firstMs(list: List<Sample>, pick: (Sample) -> Boolean): Int = list.firstOrNull(pick)?.ms ?: -1
            val openStartMs = firstMs(open) { it.progress > 0f || it.move > 0f }
            report.appendLine("默认 MochiNavDefaults.spec()，16ms/帧；时间从 push/pop 调用算起（打开含 awaitNavFrameSettle 稳帧等待，动画起点 ${openStartMs}ms）")
            report.appendLine("打开：")
            for (th in listOf(0.5f, 0.9f, 0.99f)) {
                report.appendLine(
                    "  ${(th * 100).toInt()}%  尺寸 ${firstMs(open) {
                        it.progress >= th
                    }}ms  位移 ${firstMs(open) { it.move >= th }}ms  圆角/高度 ${firstMs(open) { it.clip >= th }}ms",
                )
            }
            report.appendLine(
                "  来源卡片画面 <1%: ${firstMs(open) {
                    it.ms > 0 && it.sourceAlpha <= 0.01f
                }}ms  页面内容 >99%: ${firstMs(open) { it.pageAlpha >= 0.99f }}ms",
            )
            report.appendLine("  结束（不再转场）: ${open.last().ms}ms")
            report.appendLine("收起：")
            for (th in listOf(0.5f, 0.9f, 0.99f)) {
                val lo = 1f - th
                report.appendLine(
                    "  ${(th * 100).toInt()}%  尺寸 ${firstMs(close) {
                        it.progress <= lo
                    }}ms  位移 ${firstMs(close) { it.move <= lo }}ms  圆角/高度 ${firstMs(close) { it.clip <= lo }}ms",
                )
            }
            report.appendLine(
                "  页面内容 <1%: ${firstMs(close) {
                    it.ms > 0 && it.pageAlpha <= 0.01f
                }}ms  来源卡片画面 >99%: ${firstMs(close) { it.ms > 0 && it.sourceAlpha >= 0.99f }}ms",
            )
            report.appendLine("  结束（移出栈）: ${close.last().ms}ms")
            report.appendLine("逐帧（打开）：ms progress move clip sourceAlpha pageAlpha")
            open.forEach {
                report.appendLine(
                    "  %4d %.4f %.4f %.4f %.3f %.3f".format(it.ms, it.progress, it.move, it.clip, it.sourceAlpha, it.pageAlpha),
                )
            }
            report.appendLine("逐帧（收起）：")
            close.forEach {
                report.appendLine(
                    "  %4d %.4f %.4f %.4f %.3f %.3f".format(it.ms, it.progress, it.move, it.clip, it.sourceAlpha, it.pageAlpha),
                )
            }
            println(report)

            val out = outDir()
            File(out, "nav-morph-timing.txt").writeText(report.toString())
            writeStrip(File(out, "nav-morph-open-12.png"), "卡片展开 12 帧（默认 spec，深色）", pick12(open))
            writeStrip(File(out, "nav-morph-close-12.png"), "卡片收起 12 帧（默认 spec，深色）", pick12(close))

            // 打开 350ms、收起 350ms 的弹簧：99% 到位的时刻，且前段不抢跑
            val open99 = firstMs(open) { it.progress >= 0.99f } - openStartMs
            val open50 = firstMs(open) { it.progress >= 0.5f } - openStartMs
            assertTrue("打开 99% 应在 300..420ms（实测 $open99）", open99 in 300..420)
            assertTrue("打开 50% 不应抢跑（实测 $open50 / $open99）", open50 >= open99 * 0.2f)
            val close99 = firstMs(close) { it.progress <= 0.01f }
            assertTrue("收起 99% 应在 220..420ms（实测 $close99）", close99 in 220..420)
        } finally {
            scene.close()
        }
    }

    /** 打开途中卡住 160ms：动画最多前进两个刷新周期，不能按墙上时间一下跳到半路。 */
    @Test
    fun cardMorphDoesNotSkipAheadWhenOneFrameIsSlow() {
        lateinit var nav: MochiNavigator
        val scene = ImageComposeScene(width = 390, height = 844, density = Density(1f)) {
            androidx.compose.runtime.CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = darkColorScheme(), systemBarAppearance = false) {
                    nav = rememberMochiNavigator("catalog")
                    MochiNavHost(navigator = nav, modifier = Modifier.fillMaxSize()) { route ->
                        if (route == "catalog") CatalogStage() else DetailStage()
                    }
                }
            }
        }
        var clock = 0L
        fun render(ms: Long = 16L) {
            Snapshot.sendApplyNotifications()
            clock += ms * 1_000_000L
            scene.render(clock).close()
        }
        try {
            repeat(6) { render() }
            nav.push("detail", from = SourceKey)
            Snapshot.sendApplyNotifications()
            val entry = nav.entries.last()
            var guard = 0
            while (entry.progress.value < 0.05f && guard++ < 40) render()
            val before = entry.progress.value
            render(160L)
            val after = entry.progress.value
            assertTrue("卡 160ms 的一帧从 $before 跳到了 $after", after - before < 0.3f)
        } finally {
            scene.close()
        }
    }

    @Composable
    private fun CatalogStage() {
        val bg = MochiDefaults.groupedBackground()
        val card = MochiDefaults.groupedContainer()
        val entry = LocalMochiNavEntry.current
        SideEffect { entry?.pageBackground = bg }
        Column(Modifier.fillMaxSize().background(bg).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("组件", style = MochiTheme.textStyles.largeTitle, color = MochiTheme.colorScheme.onSurface)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile(card, Color(0xFF0A84FF), "按钮", Modifier.weight(1f).mochiNavSource(SourceKey, 28.dp, card))
                Tile(card, Color(0xFF30D158), "列表", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile(card, Color(0xFFFF9F0A), "菜单", Modifier.weight(1f))
                Tile(card, Color(0xFFBF5AF2), "面板", Modifier.weight(1f))
            }
        }
    }

    @Composable
    private fun Tile(color: Color, accent: Color, title: String, modifier: Modifier = Modifier) {
        Column(
            modifier.height(184.dp).background(color, MochiRoundedRectangle(28.dp)).padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(Modifier.size(56.dp).background(accent, MochiRoundedRectangle(14.dp)))
            Text(title, style = MochiTheme.textStyles.titleMedium, color = MochiTheme.colorScheme.onSurface)
        }
    }

    @Composable
    private fun DetailStage() {
        val bg = MochiDefaults.groupedBackground()
        val entry = LocalMochiNavEntry.current
        SideEffect { entry?.pageBackground = bg }
        Column(Modifier.fillMaxSize().background(bg).padding(top = 56.dp)) {
            Text(
                "按钮",
                style = MochiTheme.textStyles.largeTitle,
                color = MochiTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Box(Modifier.fillMaxWidth().padding(16.dp).height(120.dp).background(Color(0xFF0A84FF), MochiRoundedRectangle(26.dp)))
            MochiListSection(header = "样式") {
                MochiListRow(title = "填充", value = "默认")
                MochiListRow(title = "玻璃", value = "开启")
                MochiListRow(title = "尺寸", value = "中")
            }
        }
    }

    private fun pick12(all: List<Sample>): List<Sample> {
        if (all.size <= 12) return all
        val last = all.lastIndex
        return (0 until 12).map { i -> all[(i * last / 11f).toInt()] }
    }

    private fun outDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        val root = if (File(cwd, "settings.gradle.kts").isFile) cwd else cwd.parentFile ?: cwd
        return File(root, "artifacts/fix30").apply { mkdirs() }
    }

    private fun writeStrip(file: File, title: String, frames: List<Sample>) {
        val scale = 0.5
        val fw = (frames.first().image.width * scale).toInt()
        val fh = (frames.first().image.height * scale).toInt()
        val pad = 12
        val labelH = 34
        val cols = 6
        val rows = (frames.size + cols - 1) / cols
        val totalW = pad + cols * (fw + pad)
        val totalH = 40 + rows * (labelH + fh + pad)
        val canvas = BufferedImage(totalW, totalH, BufferedImage.TYPE_INT_RGB)
        val g = canvas.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.color = AwtColor(24, 26, 30)
        g.fillRect(0, 0, totalW, totalH)
        val fonts = GraphicsEnvironment.getLocalGraphicsEnvironment().availableFontFamilyNames.toSet()
        val font = listOf("Microsoft YaHei UI", "Microsoft YaHei", "PingFang SC").firstOrNull { it in fonts } ?: AwtFont.SANS_SERIF
        g.font = AwtFont(font, AwtFont.BOLD, 16)
        g.color = AwtColor(240, 242, 246)
        g.drawString(title, pad, 26)
        g.font = AwtFont(font, AwtFont.PLAIN, 11)
        frames.forEachIndexed { i, s ->
            val x = pad + (i % cols) * (fw + pad)
            val y = 40 + (i / cols) * (labelH + fh + pad)
            g.color = AwtColor(200, 206, 218)
            g.drawString("%dms  尺寸 %.2f".format(s.ms, s.progress), x, y + 13)
            g.drawString("卡 %.2f  页 %.2f".format(s.sourceAlpha, s.pageAlpha), x, y + 28)
            g.drawImage(s.image, x, y + labelH, fw, fh, null)
        }
        g.dispose()
        ImageIO.write(canvas, "PNG", file)
    }

    private companion object {
        const val SourceKey = "nav30-card"
        val MochiMotionTokensForTest = ui.feice.mochi.anim.MochiMotionTokens.Page
    }
}
