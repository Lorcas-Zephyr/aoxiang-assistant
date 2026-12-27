// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.Rect as SkiaRect
import org.jetbrains.skia.Surface
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupDropdownItem
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiPageMenuHost
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiMaterialsScope
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

/**
 * 按钮组里的下拉菜单收起后，组不能闪一下：收起最后几帧到静止，组所在区域逐帧连续，
 * 静止后与打开前逐像素一致。逐帧图写到 artifacts/flash/。
 */
@OptIn(ExperimentalComposeUiApi::class)
class BarGroupCloseFlashDesktopTest {
    @Test
    fun solidBarGroupDoesNotFlashAfterDropdownCloses() = checkNoFlash(glass = false)

    @Test
    fun glassBarGroupDoesNotFlashAfterDropdownCloses() = checkNoFlash(glass = true)

    private fun checkNoFlash(glass: Boolean) {
        val tag = if (glass) "glass" else "solid"
        var expanded by mutableStateOf(false)
        val items = persistentListOf(MochiItem("实色渐隐"), MochiItem("毛玻璃"), MochiItem("渐变模糊"))
        val scene = ImageComposeScene(width = 720, height = 900, density = Density(2f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                val mats = if (glass) mochiGlassMaterials() else MochiMaterials()
                MochiTheme(colors = lightColorScheme(), materials = mats, systemBarAppearance = false) {
                    MochiMaterialsScope(mats) {
                        MochiPageMenuHost(Modifier.fillMaxSize()) {
                            MochiCompactTitleScaffold(
                                title = "目录",
                                actions = {
                                    MochiBarGroup(navId = "flash-controls") {
                                        MochiBarGroupItem(onClick = {}, navId = "flash-search") {
                                            Box(Modifier.size(16.dp).background(Color(0xFF222222)))
                                        }
                                        MochiBarGroupDropdownItem(
                                            expanded = expanded,
                                            onExpandedChange = { expanded = it },
                                            items = items,
                                            onItemClick = {},
                                            navId = "flash-view",
                                        ) {
                                            Box(Modifier.size(16.dp).background(Color(0xFFD03030)))
                                        }
                                    }
                                },
                            ) {
                                repeat(6) { i ->
                                    Box(
                                        Modifier.fillMaxWidth().height(60.dp)
                                            .background(if (i % 2 == 0) Color(0xFF3F7BE0) else Color(0xFFE0B040)),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        // 组所在区域（px，density 2）：左上 16dp 起，宽约 120dp、高 44dp，外扩一点
        // 顶栏右侧按钮组所在区域（px，density 2）
        val xs = 480 until 720
        val ys = 0 until 110
        val outDir = File("../artifacts/flash").apply { mkdirs() }
        try {
            var nowNs = 0L
            fun frame(): SkiaImage {
                Snapshot.sendApplyNotifications()
                val img = scene.render(nowNs)
                nowNs += 16_000_000L
                return img
            }
            repeat(4) { frame().close() }
            val rest = frame().use { it.toComposeImageBitmap().toPixelMap() }
            expanded = true
            repeat(48) { frame().close() }
            expanded = false
            // 收起全程逐帧：记录每帧组区域相对打开前静止帧的差异，以及相邻帧差异
            val frames = ArrayList<SkiaImage>()
            repeat(44) { frames += frame() }
            val maps = frames.map { it.toComposeImageBitmap().toPixelMap() }
            val vsRest = maps.map { diff(it, rest, xs, ys) }
            val vsPrev = maps.indices.map { if (it == 0) 0 else diff(maps[it], maps[it - 1], xs, ys) }
            val report = buildString {
                appendLine("$tag 收起逐帧（16ms/帧）：帧号 相对静止 相对上一帧")
                maps.indices.forEach { appendLine("%2d  %3d  %3d".format(it, vsRest[it], vsPrev[it])) }
            }
            File(outDir, "bargroup-$tag-close.txt").writeText(report)
            println(report)
            // 收起末段（约 26~44 帧，400ms 起到静止）逐帧拼图
            writeStrip(File(outDir, "bargroup-$tag-close-tail.png"), frames.subList(20, 44), xs, ys)
            frames.forEach { it.close() }
            // 静止后与打开前一致
            val settled = vsRest.last()
            assertTrue("$tag 收起静止后组区域应与打开前一致：diff=$settled", settled <= 3)
            // 一旦组回到接近静止的样子，之后不能再跳开（闪一下 = 先接近、再跳远、再回来）
            val firstNear = vsRest.indexOfFirst { it <= 6 }
            assertTrue("$tag 收起后组应回到静止样子", firstNear >= 0)
            for (i in firstNear until vsRest.size) {
                assertTrue("$tag 第 $i 帧组区域跳变（相对静止 ${vsRest[i]}，首次接近于第 $firstNear 帧）", vsRest[i] <= 12)
            }
        } finally {
            scene.close()
        }
    }

    private fun diff(a: PixelMap, b: PixelMap, xs: IntRange, ys: IntRange): Int {
        var m = 0
        for (y in ys) {
            if (y >= a.height) break
            for (x in xs) {
                if (x >= a.width) break
                val ca = a[x, y]
                val cb = b[x, y]
                m = max(
                    m,
                    maxOf(
                        (abs(ca.red - cb.red) * 255f).toInt(),
                        (abs(ca.green - cb.green) * 255f).toInt(),
                        (abs(ca.blue - cb.blue) * 255f).toInt(),
                    ),
                )
            }
        }
        return m
    }

    private fun writeStrip(file: File, frames: List<SkiaImage>, xs: IntRange, ys: IntRange) {
        val w = xs.last - xs.first + 1
        val h = ys.last - ys.first + 1
        val surface = Surface.makeRasterN32Premul(w, h * frames.size)
        val canvas = surface.canvas
        frames.forEachIndexed { i, img ->
            canvas.drawImageRect(
                img,
                SkiaRect.makeXYWH(xs.first.toFloat(), ys.first.toFloat(), w.toFloat(), h.toFloat()),
                SkiaRect.makeXYWH(0f, (i * h).toFloat(), w.toFloat(), h.toFloat()),
            )
        }
        val data = checkNotNull(surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG))
        file.writeBytes(data.bytes)
        surface.close()
    }
}
