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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.Paint as SkiaPaint
import org.jetbrains.skia.Rect as SkiaRect
import org.jetbrains.skia.Surface
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupDropdownItem
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiDropdown
import ui.feice.mochi.basic.MochiDropdownDefaults
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiOpenMode
import ui.feice.mochi.basic.MochiPageMenuHost
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListPickerRow
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiMaterialsScope
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

/** 收起尾段入口先由浮层画、再交还页面：两边只有一像素边缘的抗锯齿不同 */
private const val EdgeAaDiff = 26

/**
 * 验证「非包裹且入口按钮留在原位」的下拉菜单复用包裹模式的同一套水滴托盘开合动画：
 * 1) 导出纯色与液态玻璃下「包裹模式 vs 非包裹留原位」开/合各 10 帧对照拼图到 artifacts/menu27/；
 * 2) 逐帧校验开合节奏一致、具备可控回弹、原位入口全程可见无重影、收起交接零闪烁；
 * 3) 校验非整组合并的栏按钮组下拉与 MochiListPickerRow 0.3.0 观感不退化。
 */
@OptIn(ExperimentalComposeUiApi::class)
class KeepInPlaceDropdownMotionDesktopTest {
    private val menuItems = persistentListOf(
        MochiItem("最近编辑"),
        MochiItem("创建时间"),
        MochiItem("文件大小"),
    )

    @Test
    fun solidCoverVsKeepInPlace10FramesAndNoFlashOrGhosting() {
        runComparisonAndExport(glass = false)
    }

    @Test
    fun glassCoverVsKeepInPlace10FramesAndNoFlashOrGhosting() {
        runComparisonAndExport(glass = true)
    }

    @Test
    fun unmergedGlassBarGroupWithSolidMenuKeepsGroupInPlaceWithoutGhostingOrFlash() {
        // 顶栏控件开启玻璃（GlassBarGroup, group.color == null）、菜单不开玻璃（menuGlass == null）：
        // 组留在原位不隐藏，下拉面板以留原位模式从条目长出并收回，无重影、收起无闪烁
        val controlOnlyMaterials = MochiMaterials(control = mochiGlassMaterials().controlGlass)
        var expanded by mutableStateOf(false)
        var itemRect = Rect.Zero
        val scene = ImageComposeScene(width = 420, height = 380, density = Density(1.5f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), materials = controlOnlyMaterials, systemBarAppearance = false) {
                    MochiMaterialsScope(controlOnlyMaterials) {
                        MochiPageMenuHost(Modifier.fillMaxSize()) {
                            MochiCompactTitleScaffold(
                                title = "工具栏",
                                actions = {
                                    MochiBarGroup {
                                        MochiBarGroupItem(onClick = {}) {
                                            Box(Modifier.size(14.dp).background(Color(0xFF1F2430)))
                                        }
                                        MochiBarGroupDropdownItem(
                                            expanded = expanded,
                                            onExpandedChange = { expanded = it },
                                            items = menuItems,
                                            onItemClick = {},
                                            modifier = Modifier.onGloballyPositioned { itemRect = it.boundsInRoot() },
                                        ) {
                                            Box(Modifier.size(14.dp).background(Color(0xFFD23838)))
                                        }
                                    }
                                },
                            ) {
                                StageBackdropStripes()
                            }
                        }
                    }
                }
            }
        }
        try {
            var nowNs = 0L
            fun nextFrame(): SkiaImage {
                Snapshot.sendApplyNotifications()
                val img = scene.render(nowNs)
                nowNs += 16_000_000L
                return img
            }
            repeat(4) { nextFrame().close() }
            val restMap = nextFrame().use { it.toComposeImageBitmap().toPixelMap() }
            assertTrue("应捕获到栏按钮下拉项布局坐标", itemRect.width > 10f && itemRect.height > 10f)
            val iconXs = (itemRect.center.x.roundToInt() - 6)..(itemRect.center.x.roundToInt() + 6)
            val iconYs = (itemRect.center.y.roundToInt() - 6)..(itemRect.center.y.roundToInt() + 6)

            expanded = true
            repeat(36) { nextFrame().close() }
            val openMap = nextFrame().use { it.toComposeImageBitmap().toPixelMap() }
            // 展开稳态：栏按钮组图标留在原位，面板在下方展开
            val iconDiffWhileOpen = maxChannelDiff(openMap, restMap, iconXs, iconYs)
            assertTrue("非合并栏按钮组展开期间原位红色图标不应消失或重影：diff=$iconDiffWhileOpen", iconDiffWhileOpen <= 6)
            val belowDiff = maxChannelDiff(openMap, restMap, 120 until 400, (itemRect.bottom.roundToInt() + 16) until 360)
            assertTrue("菜单面板应在栏按钮组下方展开：diff=$belowDiff", belowDiff > 25)

            expanded = false
            val closeMaps = ArrayList<PixelMap>(38)
            repeat(38) {
                nextFrame().use { closeMaps += it.toComposeImageBitmap().toPixelMap() }
            }
            val fullXs = 0 until restMap.width
            val fullYs = 0 until restMap.height
            val vsRest = closeMaps.map { maxChannelDiff(it, restMap, fullXs, fullYs) }
            assertTrue("收起静止后应完整回到打开前画面：diff=${vsRest.last()}", vsRest.last() <= 3)
            val firstNear = vsRest.indexOfFirst { it <= 6 }
            assertTrue("收起后应回到静止状态", firstNear >= 0)
            for (i in firstNear until vsRest.size) {
                assertTrue("收起尾段第 $i 帧不应闪烁跳变：diff=${vsRest[i]}", vsRest[i] <= EdgeAaDiff)
            }
        } finally {
            scene.close()
        }
    }

    @Test
    fun listPickerRowKeepsEntryInPlaceWhenPanelOpensApart() {
        for (glass in listOf(false, true)) {
            val mats = if (glass) mochiGlassMaterials() else MochiMaterials()
            val scene = ImageComposeScene(width = 420, height = 360, density = Density(1.5f), layoutDirection = LayoutDirection.Ltr) {
                CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                    MochiTheme(colors = lightColorScheme(), materials = mats, systemBarAppearance = false) {
                        MochiMaterialsScope(mats) {
                            MochiPageMenuHost(Modifier.fillMaxSize()) {
                                Box(Modifier.fillMaxSize()) {
                                    StageBackdropStripes()
                                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                                        MochiListCard {
                                            MochiListPickerRow(
                                                title = "排序方式",
                                                options = persistentListOf("最近编辑", "创建时间", "文件大小"),
                                                selectedIndex = 0,
                                                onSelect = {},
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
                var nowNs = 0L
                fun pump(): PixelMap {
                    Snapshot.sendApplyNotifications()
                    return scene.render(nowNs).use {
                        nowNs += 16_000_000L
                        it.toComposeImageBitmap().toPixelMap()
                    }
                }
                repeat(4) { pump() }
                val rest = pump()
                // 点击右侧选择胶囊（行右侧约 x=330, y=58 px）
                scene.sendPointerEvent(
                    eventType = androidx.compose.ui.input.pointer.PointerEventType.Press,
                    position = androidx.compose.ui.geometry.Offset(330f, 58f),
                    timeMillis = nowNs / 1_000_000L,
                )
                scene.sendPointerEvent(
                    eventType = androidx.compose.ui.input.pointer.PointerEventType.Release,
                    position = androidx.compose.ui.geometry.Offset(330f, 58f),
                    timeMillis = nowNs / 1_000_000L + 8L,
                )
                repeat(12) { pump() }
                val midOpen = pump()
                // 面板开在入口旁边、不盖住它：入口文字全程留在原位
                val chipDiff = maxChannelDiff(midOpen, rest, 300..350, 50..66)
                assertTrue("MochiListPickerRow (glass=$glass) 打开途中入口应留在原位：chipDiff=$chipDiff", chipDiff <= 24)
                repeat(28) { pump() }
                // 点击外部空白关闭
                scene.sendPointerEvent(
                    eventType = androidx.compose.ui.input.pointer.PointerEventType.Press,
                    position = androidx.compose.ui.geometry.Offset(30f, 320f),
                    timeMillis = nowNs / 1_000_000L,
                )
                scene.sendPointerEvent(
                    eventType = androidx.compose.ui.input.pointer.PointerEventType.Release,
                    position = androidx.compose.ui.geometry.Offset(30f, 320f),
                    timeMillis = nowNs / 1_000_000L + 8L,
                )
                repeat(60) { pump() }
                val settled = pump()
                val restDiff = maxChannelDiff(settled, rest, 0 until rest.width, 0 until rest.height)
                assertTrue("MochiListPickerRow (glass=$glass) 收起后应完整复原：diff=$restDiff", restDiff <= 4)
            } finally {
                scene.close()
            }
        }
    }

    private fun runComparisonAndExport(glass: Boolean) {
        val tag = if (glass) "glass" else "solid"
        var coverExpanded by mutableStateOf(false)
        var keepExpanded by mutableStateOf(false)
        var coverEntryRect = Rect.Zero
        var keepEntryRect = Rect.Zero
        var siblingRect = Rect.Zero

        val width = 380
        val height = 360
        val density = Density(1.25f)
        val mats = if (glass) mochiGlassMaterials() else MochiMaterials()

        val coverScene = ImageComposeScene(width = width, height = height, density = density, layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), materials = mats, systemBarAppearance = false) {
                    MochiMaterialsScope(mats) {
                        MochiPageMenuHost(Modifier.fillMaxSize()) {
                            Box(Modifier.fillMaxSize()) {
                                StageBackdropStripes()
                                Row(
                                    Modifier.padding(start = 24.dp, top = 22.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    MochiDropdown(
                                        expanded = coverExpanded,
                                        onExpandedChange = { coverExpanded = it },
                                        items = menuItems,
                                        onItemClick = {},
                                        selectedIndex = 0,
                                        behavior = MochiDropdownDefaults.behavior(openMode = MochiOpenMode.Cover),
                                        modifier = Modifier.onGloballyPositioned { coverEntryRect = it.boundsInRoot() },
                                    ) {
                                        Text("排序")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val keepScene = ImageComposeScene(width = width, height = height, density = density, layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), materials = mats, systemBarAppearance = false) {
                    MochiMaterialsScope(mats) {
                        MochiPageMenuHost(Modifier.fillMaxSize()) {
                            Box(Modifier.fillMaxSize()) {
                                StageBackdropStripes()
                                MochiButtonGroup(
                                    modifier = Modifier.padding(start = 24.dp, top = 22.dp),
                                    spacing = 8.dp,
                                ) {
                                    MochiButton(
                                        onClick = {},
                                        style = if (glass) MochiButtonStyle.Glass else MochiButtonStyle.Tonal,
                                        modifier = Modifier.onGloballyPositioned { siblingRect = it.boundsInRoot() },
                                    ) {
                                        Text("筛选")
                                    }
                                    MochiDropdown(
                                        expanded = keepExpanded,
                                        onExpandedChange = { keepExpanded = it },
                                        items = menuItems,
                                        onItemClick = {},
                                        selectedIndex = 0,
                                        modifier = Modifier.onGloballyPositioned { keepEntryRect = it.boundsInRoot() },
                                    ) {
                                        Text("排序")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val coverOpenAll = ArrayList<SkiaImage>(36)
        val keepOpenAll = ArrayList<SkiaImage>(36)
        val coverCloseAll = ArrayList<SkiaImage>(38)
        val keepCloseAll = ArrayList<SkiaImage>(38)

        try {
            var nowNs = 0L
            fun stepBoth(): Pair<SkiaImage, SkiaImage> {
                Snapshot.sendApplyNotifications()
                val c = coverScene.render(nowNs)
                val k = keepScene.render(nowNs)
                nowNs += 16_000_000L
                return c to k
            }

            repeat(4) {
                val (c, k) = stepBoth()
                c.close()
                k.close()
            }
            val (coverRestImg, keepRestImg) = stepBoth()
            val coverRest = coverRestImg.use { it.toComposeImageBitmap().toPixelMap() }
            val keepRest = keepRestImg.use { it.toComposeImageBitmap().toPixelMap() }

            assertTrue("应捕获到按钮组下拉项位置", keepEntryRect.width > 20f && keepEntryRect.height > 20f)
            assertTrue(
                "MochiButtonGroup 内下拉与相邻按钮高度应拉齐：sibling=${siblingRect.height}, dropdown=${keepEntryRect.height}",
                abs(siblingRect.height - keepEntryRect.height) <= 1.5f,
            )

            // 1) 打开过程（记录全程 36 帧，约 576ms）
            coverExpanded = true
            keepExpanded = true
            repeat(36) {
                val (c, k) = stepBoth()
                coverOpenAll += c
                keepOpenAll += k
            }

            val coverOpenMaps = coverOpenAll.map { it.toComposeImageBitmap().toPixelMap() }
            val keepOpenMaps = keepOpenAll.map { it.toComposeImageBitmap().toPixelMap() }

            val fullXs = 0 until width
            val fullYs = 0 until height
            // 定位动画真正起步前的最后一帧（awaitFrameSettle 结束点），以此作为 0ms 对齐抽样 10 帧
            val firstMoveIdx = coverOpenMaps.indexOfFirst { maxChannelDiff(it, coverRest, fullXs, fullYs) > 6 }.coerceAtLeast(1)
            val keepFirstMoveIdx = keepOpenMaps.indexOfFirst { maxChannelDiff(it, keepRest, fullXs, fullYs) > 6 }.coerceAtLeast(1)
            assertTrue(
                "$tag 包裹与非包裹留原位应在相同时刻起步展开：cover=$firstMoveIdx, keep=$keepFirstMoveIdx",
                abs(firstMoveIdx - keepFirstMoveIdx) <= 1,
            )

            val openOnset = (firstMoveIdx - 1).coerceAtLeast(0)
            // 0, 32, 64, 96, 128, 160, 208, 256, 336, 448 ms 共 10 帧
            val openStepOffsets = listOf(0, 2, 4, 6, 8, 10, 13, 16, 21, 28)
            val openIndices = openStepOffsets.map { (openOnset + it).coerceAtMost(coverOpenAll.lastIndex) }
            val openLabels = openStepOffsets.map { "${it * 16}ms" }

            val outDir = File("../artifacts/menu27").apply { mkdirs() }
            writeContactSheet(
                file = File(outDir, "$tag-open-10frames.jpg"),
                title = "Mochi 菜单展开 10 帧对比 ($tag) — 上：包裹模式 (Cover) / 下：按钮组非包裹留原位 (Keep-in-place)",
                colLabels = openLabels,
                rows = listOf(
                    "包裹模式" to openIndices.map { coverOpenAll[it] },
                    "非包裹留原位" to openIndices.map { keepOpenAll[it] },
                ),
            )

            // 校验留原位模式回弹节奏：展开途中面板底边过冲超过最终稳态底边
            val panelBelowTop = keepEntryRect.bottom.roundToInt() + 12
            val keepBottoms = keepOpenMaps.map { lowestChangedY(it, keepRest, fullXs, panelBelowTop until height) }
            val settledBottom = keepBottoms.last()
            val peakBottom = keepBottoms.maxOrNull() ?: settledBottom
            assertTrue("$tag 非包裹留原位展开应有面板落位：settledBottom=$settledBottom", settledBottom > panelBelowTop + 120)
            assertTrue(
                "$tag 非包裹留原位应具备与包裹同源的轻微过冲回弹：peak=$peakBottom, settled=$settledBottom",
                peakBottom >= settledBottom + 1,
            )

            // 校验留原位入口全程可见、无双层文字重影（取入口上半部内部区域，两端圆角外面会有融球颈经过，不算）
            val entryInset = (keepEntryRect.height * 0.3f).roundToInt()
            val entryUpperXs = (keepEntryRect.left.roundToInt() + entryInset)..(keepEntryRect.right.roundToInt() - entryInset)
            val entryUpperYs = (keepEntryRect.top.roundToInt() + 6)..(keepEntryRect.top + keepEntryRect.height * 0.62f).roundToInt()
            for (idx in keepOpenMaps.indices) {
                val entryDiff = maxChannelDiff(keepOpenMaps[idx], keepRest, entryUpperXs, entryUpperYs)
                assertTrue(
                    "$tag 展开第 $idx 帧原位入口按钮不应消失或产生重影/叠色：diff=$entryDiff",
                    entryDiff <= 8,
                )
            }
            // 对照：包裹模式展开稳态下原入口位置已被面板覆盖吞没
            val coverEntryXs = (coverEntryRect.left.roundToInt() + 8)..(coverEntryRect.right.roundToInt() - 8)
            val coverEntryYs = (coverEntryRect.top.roundToInt() + 6)..(coverEntryRect.bottom.roundToInt() - 6)
            val coverSwallowedDiff = maxChannelDiff(coverOpenMaps.last(), coverRest, coverEntryXs, coverEntryYs)
            assertTrue("$tag 包裹模式展开后原入口区域应变形为菜单面板：diff=$coverSwallowedDiff", coverSwallowedDiff > 20)

            // 2) 收起过程（记录全程 38 帧，约 608ms）
            coverExpanded = false
            keepExpanded = false
            repeat(38) {
                val (c, k) = stepBoth()
                coverCloseAll += c
                keepCloseAll += k
            }

            val keepCloseMaps = keepCloseAll.map { it.toComposeImageBitmap().toPixelMap() }
            val coverCloseMaps = coverCloseAll.map { it.toComposeImageBitmap().toPixelMap() }

            // 0, 32, 64, 96, 128, 176, 224, 304, 416, 512 ms 共 10 帧
            val closeStepOffsets = listOf(0, 2, 4, 6, 8, 11, 14, 19, 26, 32)
            val closeIndices = closeStepOffsets.map { it.coerceAtMost(coverCloseAll.lastIndex) }
            val closeLabels = closeStepOffsets.map { "${it * 16}ms" }

            writeContactSheet(
                file = File(outDir, "$tag-close-10frames.jpg"),
                title = "Mochi 菜单收起 10 帧对比 ($tag) — 上：包裹模式 (Cover) / 下：按钮组非包裹留原位 (Keep-in-place)",
                colLabels = closeLabels,
                rows = listOf(
                    "包裹模式" to closeIndices.map { coverCloseAll[it] },
                    "非包裹留原位" to closeIndices.map { keepCloseAll[it] },
                ),
            )

            // 校验留原位收起全程入口不消失、无重影，且尾段交接零闪烁
            for (idx in keepCloseMaps.indices) {
                val entryDiff = maxChannelDiff(keepCloseMaps[idx], keepRest, entryUpperXs, entryUpperYs)
                assertTrue(
                    "$tag 收起第 $idx 帧原位入口按钮不应闪烁或重影：diff=$entryDiff",
                    entryDiff <= 8,
                )
            }

            val keepVsRest = keepCloseMaps.map { maxChannelDiff(it, keepRest, fullXs, fullYs) }
            val coverVsRest = coverCloseMaps.map { maxChannelDiff(it, coverRest, fullXs, fullYs) }
            assertTrue("$tag 非包裹留原位收起静止后应与打开前一致：diff=${keepVsRest.last()}", keepVsRest.last() <= 3)
            assertTrue("$tag 包裹模式收起静止后应与打开前一致：diff=${coverVsRest.last()}", coverVsRest.last() <= 3)

            val keepFirstNear = keepVsRest.indexOfFirst { it <= 6 }
            assertTrue("$tag 非包裹留原位收起后应回到静止画面", keepFirstNear >= 0)
            for (i in keepFirstNear until keepVsRest.size) {
                assertTrue(
                    "$tag 非包裹留原位收起尾段第 $i 帧不应出现交接闪烁（首次接近帧 $keepFirstNear，diff=${keepVsRest[i]}）",
                    keepVsRest[i] <= EdgeAaDiff,
                )
            }
        } finally {
            coverOpenAll.forEach { it.close() }
            keepOpenAll.forEach { it.close() }
            coverCloseAll.forEach { it.close() }
            keepCloseAll.forEach { it.close() }
            coverScene.close()
            keepScene.close()
        }
    }

    @Composable
    private fun StageBackdropStripes() {
        Column(
            Modifier
                .fillMaxSize()
                .background(Color(0xFFEEF2F8))
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Spacer(Modifier.height(54.dp))
            val palette = listOf(
                Color(0xFFD9E6FF),
                Color(0xFFFFE5D0),
                Color(0xFFD8F3E5),
                Color(0xFFE9E0FF),
                Color(0xFFFFF1C9),
            )
            palette.forEachIndexed { index, bg ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .background(bg, MochiRoundedRectangle(14.dp))
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        Modifier
                            .size(width = (88 + index * 18).dp, height = 12.dp)
                            .background(Color(0x331E293B), MochiRoundedRectangle(6.dp)),
                    )
                    Box(
                        Modifier
                            .size(22.dp)
                            .background(Color(0x280F172A), MochiRoundedRectangle(7.dp)),
                    )
                }
            }
        }
    }

    private fun lowestChangedY(a: PixelMap, rest: PixelMap, xs: IntRange, ys: IntRange, threshold: Int = 14): Int {
        var lowest = ys.first
        for (y in ys) {
            if (y >= a.height) break
            for (x in xs) {
                if (x >= a.width) break
                val ca = a[x, y]
                val cb = rest[x, y]
                val d = maxOf(
                    (abs(ca.red - cb.red) * 255f).toInt(),
                    (abs(ca.green - cb.green) * 255f).toInt(),
                    (abs(ca.blue - cb.blue) * 255f).toInt(),
                )
                if (d >= threshold) {
                    lowest = y
                    break
                }
            }
        }
        return lowest
    }

    private fun maxChannelDiff(a: PixelMap, b: PixelMap, xs: IntRange, ys: IntRange): Int {
        var m = 0
        for (y in ys) {
            if (y < 0 || y >= a.height || y >= b.height) continue
            for (x in xs) {
                if (x < 0 || x >= a.width || x >= b.width) continue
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

    private fun writeContactSheet(file: File, title: String, colLabels: List<String>, rows: List<Pair<String, List<SkiaImage>>>) {
        file.parentFile?.mkdirs()
        val cellW = rows.first().second.first().width
        val cellH = rows.first().second.first().height
        val cols = colLabels.size
        val labelW = 116
        val headerH = 62
        val gap = 6
        val pad = 16
        val sheetW = pad * 2 + labelW + cols * cellW + (cols - 1) * gap
        val sheetH = pad * 2 + headerH + rows.size * cellH + (rows.size - 1) * gap

        val typeface = FontMgr.default.matchFamilyStyle("Microsoft YaHei", FontStyle.BOLD)
            ?: FontMgr.default.matchFamilyStyle("SansSerif", FontStyle.BOLD)
            ?: FontMgr.default.legacyMakeTypeface("", FontStyle.BOLD)
        val titleFont = Font(typeface, 17f)
        val labelFont = Font(typeface, 14f)

        val surface = Surface.makeRasterN32Premul(sheetW, sheetH)
        try {
            val c = surface.canvas
            c.clear(Color(0xFFE7EAF0).toArgb())
            val textColor = Color(0xFF1A1D24).toArgb()
            val subColor = Color(0xFF525866).toArgb()
            val borderColor = Color(0xFFC8CED8).toArgb()

            SkiaPaint().use { p ->
                p.color = textColor
                c.drawString(title, pad.toFloat(), (pad + 20).toFloat(), titleFont, p)
                p.color = subColor
                colLabels.forEachIndexed { col, label ->
                    val x = pad + labelW + col * (cellW + gap)
                    c.drawString(label, (x + 6).toFloat(), (pad + 48).toFloat(), labelFont, p)
                }
                rows.forEachIndexed { rowIdx, (rowLabel, frames) ->
                    val y = pad + headerH + rowIdx * (cellH + gap)
                    p.color = textColor
                    c.drawString(rowLabel, pad.toFloat(), (y + cellH / 2 + 5).toFloat(), labelFont, p)
                    frames.forEachIndexed { col, img ->
                        val x = pad + labelW + col * (cellW + gap)
                        c.drawImage(img, x.toFloat(), y.toFloat())
                        p.color = borderColor
                        p.setStroke(true)
                        p.strokeWidth = 1f
                        c.drawRect(SkiaRect.makeXYWH(x.toFloat(), y.toFloat(), cellW.toFloat(), cellH.toFloat()), p)
                        p.setStroke(false)
                    }
                }
            }

            surface.makeImageSnapshot().use { snap ->
                val encoded = checkNotNull(snap.encodeToData(EncodedImageFormat.JPEG, 92))
                file.writeBytes(encoded.bytes)
            }
        } finally {
            titleFont.close()
            labelFont.close()
            surface.close()
        }
    }
}
