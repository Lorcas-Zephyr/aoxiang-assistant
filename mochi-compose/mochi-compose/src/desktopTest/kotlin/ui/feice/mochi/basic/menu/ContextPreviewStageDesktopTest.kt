// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.skia.Image as SkiaImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiContextMenu
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

/** 长按富预览开合：菜单与卡片是两块独立面板，过程中不拉颈部、不出斜影；轻点预览时原地淡出 */
@OptIn(ExperimentalComposeUiApi::class)
class ContextPreviewStageDesktopTest {
    private val out = File(System.getProperty("user.dir")).let { if (it.name == "mochi-compose") it.parentFile else it }
        .resolve("artifacts/fix30/preview")

    @Test
    fun menuGrowsFromTheMovingCardEdge() {
        val placement = ContextMenuStagePlacement(
            cardTarget = Rect(40f, 100f, 440f, 400f),
            accessoryTarget = Rect.Zero,
            accessoryBelow = false,
            menuTarget = Rect(40f, 420f, 300f, 600f),
            menuUpward = false,
        )
        assertEquals(placement.menuTarget, contextStageMenuRect(placement.cardTarget, placement, 1f))
        var last = 0f
        for (i in 0..20) {
            val sp = i / 20f
            val card = interpolateContextMenuStage(Rect(40f, 250f, 160f, 370f), 24f, placement, 36f, sp, true, spatialProgress = sp)
            val menu = contextStageMenuRect(card.cardRect, placement, sp)
            assertTrue("菜单不压住卡片 @$sp", menu.top >= card.cardRect.bottom - 0.5f)
            assertTrue("菜单贴着卡片 @$sp", menu.top - card.cardRect.bottom <= 20.5f)
            assertTrue("菜单只长不缩 @$sp", menu.width >= last)
            last = menu.width
        }
    }

    @Test
    fun exportOpenCloseAndCommitFrames() {
        val marks = listOf(0, 32, 64, 96, 144, 208, 288, 400, 640)
        for (glass in listOf(false, true)) {
            val rows = mutableListOf<Pair<String, List<SkiaImage>>>()
            for (mode in listOf("点空白收起", "点预览提交")) {
                var committed = 0
                val mats = if (glass) mochiGlassMaterials() else MochiMaterials()
                val scene = ImageComposeScene(width = 400, height = 640, density = Density(1f)) {
                    CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                        MochiTheme(colors = darkColorScheme(), materials = mats, systemBarAppearance = false) {
                            val backdrop = rememberMochiBackdrop(Color(0xFF101312))
                            CompositionLocalProvider(LocalMochiBackdrop provides backdrop) {
                                Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop).background(Color(0xFF101312))) {
                                    Column(
                                        Modifier.padding(start = 200.dp, top = 40.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        repeat(6) {
                                            Box(Modifier.size(180.dp, 84.dp).background(Color(0xFFC9A62B), MochiRoundedRectangle(16.dp)))
                                        }
                                    }
                                    Box(Modifier.offset(x = 16.dp, y = 250.dp)) {
                                        MochiContextMenu(
                                            items = persistentListOf(MochiItem("拷贝"), MochiItem("分享"), MochiItem("删除", destructive = true)),
                                            cornerRadius = 16.dp,
                                            shape = MochiRoundedRectangle(16.dp),
                                            onPreviewClick = { committed++ },
                                            preview = {
                                                Column(Modifier.width(320.dp)) {
                                                    Box(
                                                        Modifier.width(
                                                            320.dp,
                                                        ).height(
                                                            200.dp,
                                                        ).background(Brush.linearGradient(listOf(Color(0xFF2E8B8B), Color(0xFF9A7B4F)))),
                                                    )
                                                    Text("台湾 湖内区", Modifier.padding(start = 16.dp, top = 10.dp))
                                                    Text("2014年3月27日", Modifier.padding(start = 16.dp, bottom = 12.dp))
                                                }
                                            },
                                        ) {
                                            Row {
                                                Box(
                                                    Modifier.size(
                                                        150.dp,
                                                    ).background(
                                                        Brush.linearGradient(listOf(Color(0xFF2E8B8B), Color(0xFF9A7B4F))),
                                                        MochiRoundedRectangle(16.dp),
                                                    ),
                                                )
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
                    fun pump(): SkiaImage {
                        Snapshot.sendApplyNotifications()
                        return scene.render(now).also { now += 16_000_000L }
                    }
                    fun send(type: PointerEventType, at: Offset) = scene.sendPointerEvent(type, at, timeMillis = now / 1_000_000L)
                    fun record(): List<SkiaImage> {
                        val frames = mutableListOf<SkiaImage>()
                        for (f in 0..40) {
                            val img = pump()
                            if (f * 16 in marks) frames += img else img.close()
                        }
                        return frames
                    }
                    repeat(4) { pump().close() }
                    send(PointerEventType.Press, Offset(80f, 320f))
                    Thread.sleep(650)
                    repeat(4) { pump().close() }
                    val open = record()
                    send(PointerEventType.Release, Offset(80f, 320f))
                    repeat(30) { pump().close() }
                    val at = if (mode == "点预览提交") Offset(120f, 300f) else Offset(380f, 630f)
                    send(PointerEventType.Press, at)
                    pump().close()
                    send(PointerEventType.Release, at)
                    val close = record()
                    if (mode == "点空白收起") rows += "打开" to open
                    rows += mode to close
                    assertEquals(if (mode == "点预览提交") 1 else 0, committed)
                } finally {
                    scene.close()
                }
            }
            MenuFrameSheets.writeSheet(File(out, "stage-${if (glass) "glass" else "solid"}.jpg"), "长按富预览", marks.map { "${it}ms" }, rows)
        }
    }
}
