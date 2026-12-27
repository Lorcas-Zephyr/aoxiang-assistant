// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.skia.Image as SkiaImage
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupDropdownItem
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.MochiContextMenu
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiPageMenuHost
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.menu.MenuFrameSheets.maxChannelDiff
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiMaterialsScope
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

/** 入口留在原位的另外几种入口：玻璃栏按钮组配纯色菜单、长按卡片。开合逐帧拼图输出到 artifacts/fix30/picker/ */
@OptIn(ExperimentalComposeUiApi::class)
class KeptEntryVariantsDesktopTest {
    private val items = persistentListOf(MochiItem("最近编辑"), MochiItem("创建时间"), MochiItem("文件大小"))
    private val steps = listOf(0, 2, 4, 6, 8, 11, 14, 20, 28)

    private class Frames(val open: List<SkiaImage>, val close: List<SkiaImage>, val restDiff: Int)

    private fun record(materials: MochiMaterials, longPress: Boolean, content: @Composable (Boolean, (Boolean) -> Unit) -> Unit): Frames {
        var expanded by mutableStateOf(false)
        val scene = ImageComposeScene(380, 380, Density(1.25f), LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), materials = materials, systemBarAppearance = false) {
                    MochiMaterialsScope(materials) {
                        MochiPageMenuHost(Modifier.fillMaxSize()) { content(expanded) { expanded = it } }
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
            fun pointer(type: PointerEventType, at: Offset) = scene.sendPointerEvent(type, at, timeMillis = now / 1_000_000L)
            repeat(4) { frame().close() }
            val rest = frame().use { it.toComposeImageBitmap().toPixelMap() }
            if (longPress) {
                pointer(PointerEventType.Press, Offset(120f, 60f))
                // 挂起的长按计时走真实时间线，多推几帧直到菜单打开
                repeat(34) {
                    frame().close()
                    Thread.sleep(16)
                }
            } else {
                expanded = true
            }
            val open = List(34) { frame() }
            if (longPress) {
                pointer(PointerEventType.Release, Offset(120f, 60f))
                frame().close()
                pointer(PointerEventType.Press, Offset(370f, 370f))
                pointer(PointerEventType.Release, Offset(370f, 370f))
            } else {
                expanded = false
            }
            val close = List(44) { frame() }
            repeat(30) { frame().close() }
            val end = frame().use { it.toComposeImageBitmap().toPixelMap() }
            return Frames(open, close, maxChannelDiff(end, rest, 0 until rest.width, 0 until rest.height))
        } finally {
            scene.close()
        }
    }

    private fun export(name: String, rows: List<Pair<String, Frames>>) {
        val dir = File("../artifacts/fix30/picker").apply { mkdirs() }
        val labels = steps.map { "${it * 16}ms" }
        MenuFrameSheets.writeSheet(File(dir, "$name-open.jpg"), "$name 打开", labels, rows.map { (l, f) -> l to steps.map { f.open[it] } })
        MenuFrameSheets.writeSheet(File(dir, "$name-close.jpg"), "$name 收起", labels, rows.map { (l, f) -> l to steps.map { f.close[it] } })
        rows.forEach { (label, f) ->
            assertTrue("$label 收起后应完整复原：diff=${f.restDiff}", f.restDiff <= 4)
            f.open.forEach { it.close() }
            f.close.forEach { it.close() }
        }
    }

    @Test
    fun glassBarGroupWithSolidMenu() {
        val run = record(MochiMaterials(control = mochiGlassMaterials().controlGlass), longPress = false) { expanded, onChange ->
            MochiCompactTitleScaffold(
                title = "工具栏",
                actions = {
                    MochiBarGroup {
                        MochiBarGroupItem(onClick = {}) { Box(Modifier.size(14.dp).background(Color(0xFF1F2430))) }
                        MochiBarGroupDropdownItem(expanded, onChange, items, {}) {
                            Box(Modifier.size(14.dp).background(Color(0xFFD23838)))
                        }
                    }
                },
            ) { Stripes() }
        }
        export("bargroup", listOf("玻璃组" to run))
    }

    @Test
    fun longPressCard() {
        val rows = listOf("纯色" to MochiMaterials(), "玻璃" to mochiGlassMaterials()).map { (label, materials) ->
            label to record(materials, longPress = true) { _, _ ->
                Stripes()
                Box(Modifier.padding(start = 24.dp, top = 24.dp)) {
                    MochiContextMenu(items = items, blurBackdrop = false, cornerRadius = 22.dp, shape = MochiRoundedRectangle(22.dp)) {
                        Box(
                            Modifier.size(180.dp, 56.dp).background(Color.White, MochiRoundedRectangle(22.dp)),
                            contentAlignment = Alignment.Center,
                        ) { Text("长按的卡片") }
                    }
                }
            }
        }
        export("longpress", rows)
    }

    @Composable
    private fun Stripes() {
        Column(
            Modifier.fillMaxSize().background(Color(0xFFE9EDF5)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            listOf(0xFFD6E4FF, 0xFFFFE3CC, 0xFFD6F2E0, 0xFFE8DDFB, 0xFFFFF2C2).forEach {
                Box(Modifier.fillMaxWidth().height(40.dp).background(Color(it), MochiRoundedRectangle(14.dp)))
            }
        }
    }
}
