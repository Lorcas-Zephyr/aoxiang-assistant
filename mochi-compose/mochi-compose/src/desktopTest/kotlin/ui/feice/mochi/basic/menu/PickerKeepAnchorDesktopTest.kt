// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.skia.Image as SkiaImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiAlign
import ui.feice.mochi.basic.MochiDropdown
import ui.feice.mochi.basic.MochiDropdownDefaults
import ui.feice.mochi.basic.MochiIconDropdown
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiOpenMode
import ui.feice.mochi.basic.MochiPageMenuHost
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.menu.MenuFrameSheets.maxChannelDiff
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiMaterialsScope
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme

/** 收起尾段入口先由浮层画、再交还页面：两边只有一像素边缘的抗锯齿不同 */
private const val EdgeAaDiff = 40

/**
 * BRIEF30 选择列表入口：面板最终不盖住入口时入口全程留在原位（留原位水滴回弹），盖住入口（包裹）时保持胶囊变形。
 * 深色，开 / 收各 9 帧拼图输出到 artifacts/fix30/picker/；包裹组全帧另存 PNG，
 * 存在 HEAD 基线目录（artifacts/fix30/picker/wrap-head/）时逐帧逐像素比对，必须 0 差异。
 */
@OptIn(ExperimentalComposeUiApi::class)
class PickerKeepAnchorDesktopTest {
    private val items = persistentListOf(MochiItem("最近编辑"), MochiItem("创建时间"), MochiItem("标题"), MochiItem("文件大小"))
    private val outDir = File("../artifacts/fix30/picker")

    private class Run(val rest: PixelMap, val open: List<SkiaImage>, val close: List<SkiaImage>, val entry: Rect) {
        val openMaps by lazy { open.map { it.toComposeImageBitmap().toPixelMap() } }
        val closeMaps by lazy { close.map { it.toComposeImageBitmap().toPixelMap() } }
        fun dispose() {
            open.forEach { it.close() }
            close.forEach { it.close() }
        }
    }

    private enum class Entry { Chip, ChipBottom, Icon }

    private fun record(entry: Entry, mode: MochiOpenMode, w: Int = 380, h: Int = 400): Run {
        val expanded: MutableState<Boolean> = mutableStateOf(false)
        var entryRect = Rect.Zero
        val scene = ImageComposeScene(width = w, height = h, density = Density(1.25f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = darkColorScheme(), materials = MochiMaterials(), systemBarAppearance = false) {
                    MochiMaterialsScope(MochiMaterials()) {
                        MochiPageMenuHost(Modifier.fillMaxSize()) {
                            Box(Modifier.fillMaxSize()) {
                                DarkStripes()
                                val m = Modifier.onGloballyPositioned { entryRect = it.boundsInRoot() }
                                when (entry) {
                                    Entry.Chip, Entry.ChipBottom -> Box(
                                        Modifier.fillMaxSize().padding(start = 20.dp, top = 24.dp, bottom = 24.dp),
                                        contentAlignment = if (entry == Entry.Chip) Alignment.TopStart else Alignment.BottomStart,
                                    ) {
                                        MochiDropdown(
                                            expanded = expanded.value,
                                            onExpandedChange = { expanded.value = it },
                                            items = items,
                                            onItemClick = {},
                                            selectedIndex = 0,
                                            behavior = MochiDropdownDefaults.behavior(openMode = mode),
                                            menuWidth = 220.dp,
                                            modifier = m,
                                        ) { Text("排序：最近编辑") }
                                    }

                                    Entry.Icon -> Box(
                                        Modifier.fillMaxSize().padding(end = 20.dp, top = 24.dp),
                                        contentAlignment = Alignment.TopEnd,
                                    ) {
                                        MochiIconDropdown(
                                            expanded = expanded.value,
                                            onExpandedChange = { expanded.value = it },
                                            items = items,
                                            onItemClick = {},
                                            behavior = MochiDropdownDefaults.iconBehavior(openMode = mode, align = MochiAlign.End),
                                            size = 56.dp,
                                            modifier = m,
                                        ) { Box(Modifier.size(18.dp).background(Color(0xFFE6E8EE), MochiRoundedRectangle(4.dp))) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        try {
            var now = 0L
            fun frame(): SkiaImage {
                Snapshot.sendApplyNotifications()
                return scene.render(now).also { now += 16_000_000L }
            }
            repeat(4) { frame().close() }
            val rest = frame().use { it.toComposeImageBitmap().toPixelMap() }
            expanded.value = true
            val open = List(36) { frame() }
            expanded.value = false
            val close = List(40) { frame() }
            return Run(rest, open, close, entryRect)
        } finally {
            scene.close()
        }
    }

    /** 打开从第一帧有变化前一帧算 0ms */
    private fun onset(run: Run): Int {
        val xs = 0 until run.rest.width
        val ys = 0 until run.rest.height
        return (run.openMaps.indexOfFirst { maxChannelDiff(it, run.rest, xs, ys) > 4 } - 1).coerceAtLeast(0)
    }

    private val openSteps = listOf(0, 2, 4, 6, 8, 11, 14, 20, 28)
    private val closeSteps = listOf(0, 3, 5, 7, 9, 11, 13, 16, 20)

    /** 入口里放文字、图标的区域：两端圆角外面会有融球颈经过，不算 */
    private fun entryRegion(r: Rect, upward: Boolean = false): Pair<IntRange, IntRange> {
        val inset = (r.height * 0.3f).roundToInt()
        val xs = (r.left.roundToInt() + inset)..(r.right.roundToInt() - inset)
        val ys = if (upward) {
            (r.top + r.height * 0.38f).roundToInt()..(r.bottom.roundToInt() - 5)
        } else {
            (r.top.roundToInt() + 5)..(r.top + r.height * 0.62f).roundToInt()
        }
        return xs to ys
    }

    private fun assertEntryStays(tag: String, run: Run, upward: Boolean) {
        val (xs, ys) = entryRegion(run.entry, upward)
        run.openMaps.forEachIndexed { i, m ->
            val d = maxChannelDiff(m, run.rest, xs, ys)
            assertTrue("$tag 打开第 $i 帧入口不应消失或叠影：diff=$d", d <= 8)
        }
        run.closeMaps.forEachIndexed { i, m ->
            val d = maxChannelDiff(m, run.rest, xs, ys)
            assertTrue("$tag 收起第 $i 帧入口不应消失或闪烁：diff=$d", d <= 8)
        }
        val full = 0 until run.rest.width
        val fullY = 0 until run.rest.height
        val vsRest = run.closeMaps.map { maxChannelDiff(it, run.rest, full, fullY) }
        assertTrue("$tag 收起后应完整复原：diff=${vsRest.last()}", vsRest.last() <= 3)
        val firstNear = vsRest.indexOfFirst { it <= 6 }
        assertTrue("$tag 收起应回到静止", firstNear >= 0)
        for (i in firstNear until vsRest.size) assertTrue("$tag 收起尾段第 $i 帧不应闪：diff=${vsRest[i]}", vsRest[i] <= EdgeAaDiff)
        // 面板确实在入口之外展开
        val settled = run.openMaps.last()
        val panelYs = if (upward) 0 until (run.entry.top.roundToInt() - 12) else (run.entry.bottom.roundToInt() + 12) until run.rest.height
        val panelDiff = maxChannelDiff(settled, run.rest, 0 until run.rest.width, panelYs)
        assertTrue("$tag 面板应在入口${if (upward) "上方" else "下方"}展开：diff=$panelDiff", panelDiff > 25)
    }

    @Test
    fun apartPanelsKeepEntryInPlaceAndWrapKeepsMorph() {
        val chip = record(Entry.Chip, MochiOpenMode.Detach)
        val flip = record(Entry.ChipBottom, MochiOpenMode.Detach)
        val icon = record(Entry.Icon, MochiOpenMode.Detach)
        val wrapChip = record(Entry.Chip, MochiOpenMode.Cover)
        val wrapIcon = record(Entry.Icon, MochiOpenMode.Cover)
        try {
            // 第一次运行（没有 HEAD 基线目录）时把包裹组全帧和拼图当作基线写进 wrap-head / head-*，用来在改动前的源码上取基线
            val headDir = File(outDir, "wrap-head")
            val baselineRun = !headDir.exists()
            val prefix = if (baselineRun) "head-" else ""

            fun sheet(name: String, title: String, rows: List<Pair<String, Run>>) {
                val o = onset(rows.first().second)
                outDir.mkdirs()
                MenuFrameSheets.writeSheet(
                    File(outDir, "$prefix$name-open-9.jpg"),
                    "$title 打开（深色）",
                    openSteps.map { "${it * 16}ms" },
                    rows.map { (label, run) -> label to openSteps.map { run.open[(o + it).coerceAtMost(run.open.lastIndex)] } },
                )
                MenuFrameSheets.writeSheet(
                    File(outDir, "$prefix$name-close-9.jpg"),
                    "$title 收起（深色）",
                    closeSteps.map { "${it * 16}ms" },
                    rows.map { (label, run) -> label to closeSteps.map { run.close[it.coerceAtMost(run.close.lastIndex)] } },
                )
            }
            sheet("apart", "非包裹：入口留原位", listOf("胶囊 下方" to chip, "胶囊 翻上方" to flip, "图标按钮" to icon))
            sheet("wrap", "包裹：胶囊变形", listOf("胶囊包裹" to wrapChip, "图标包裹" to wrapIcon))

            // 包裹组逐帧落盘；有 HEAD 基线就逐像素比对
            val frameDir = if (baselineRun) headDir else File(outDir, "wrap-frames")
            var compared = 0
            var worst = 0
            for ((tag, run) in listOf("chip" to wrapChip, "icon" to wrapIcon)) {
                val all = run.open.mapIndexed { i, img -> "$tag-open-%02d.png".format(i) to img } +
                    run.close.mapIndexed { i, img -> "$tag-close-%02d.png".format(i) to img }
                for ((name, img) in all) {
                    MenuFrameSheets.savePng(img, File(frameDir, name))
                    val head = File(headDir, name)
                    if (!baselineRun && head.exists()) {
                        val a = img.toComposeImageBitmap().toPixelMap()
                        val b = MenuFrameSheets.loadPng(head).use { it.toComposeImageBitmap().toPixelMap() }
                        val d = maxChannelDiff(a, b, 0 until a.width, 0 until a.height)
                        worst = maxOf(worst, d)
                        assertEquals("包裹组 $name 相对 HEAD 应 0 差异", 0, d)
                        compared++
                    }
                }
            }
            println("PickerKeepAnchor: baseline=$baselineRun wrap frames compared against HEAD = $compared, worst diff = $worst")

            assertEntryStays("胶囊下方", chip, upward = false)
            assertEntryStays("翻到上方", flip, upward = true)
            assertEntryStays("图标按钮", icon, upward = false)

            // 包裹：入口被面板吞掉（胶囊变形保持）
            for ((tag, run) in listOf("胶囊包裹" to wrapChip, "图标包裹" to wrapIcon)) {
                val r = run.entry
                val d = maxChannelDiff(
                    run.openMaps.last(),
                    run.rest,
                    (r.left.roundToInt() + 6)..(r.right.roundToInt() - 6),
                    (r.top.roundToInt() + 6)..(r.bottom.roundToInt() - 6),
                )
                assertTrue("$tag 展开后入口应变形为面板：diff=$d", d > 20)
            }
        } finally {
            listOf(chip, flip, icon, wrapChip, wrapIcon).forEach { it.dispose() }
        }
    }

    @Composable
    private fun DarkStripes() {
        Column(
            Modifier.fillMaxSize().background(Color(0xFF101214)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Spacer(Modifier.height(64.dp))
            listOf(Color(0xFF1E2A3A), Color(0xFF3A2A1E), Color(0xFF1E3A2C), Color(0xFF2C1E3A), Color(0xFF3A361E)).forEach { bg ->
                Row(
                    Modifier.fillMaxWidth().height(40.dp).background(bg, MochiRoundedRectangle(14.dp)).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) { Box(Modifier.size(width = 110.dp, height = 10.dp).background(Color(0x44FFFFFF), MochiRoundedRectangle(5.dp))) }
            }
        }
    }
}
