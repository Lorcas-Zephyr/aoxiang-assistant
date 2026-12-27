// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.io.File
import java.util.Properties
import kotlin.math.abs
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.Paint as SkiaPaint
import org.jetbrains.skia.Rect as SkiaRect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiScrollEdge
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiTopBarStyle
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

/**
 * 验证底栏/侧栏切换主页面的景深过渡恢复至 v0.3.0（`3bd5fc27`）的观感与时序：
 * - 各页独立 `alpha = smoothstep(0.35f, 1f, v)` + `0.94 <-> 1.0` 缩放，中点通过主题背景柔和交接，消除两页同时半透明叠放的重影；
 * - 深/浅色跨标签切换（含跨两个标签与快速连点三页）由外层背景兜底，无跨标签闪白；
 * - 左右横滑松手继承 `handoffVelocity`；
 * - 支持真实运行 v0.3.0 代码导出基准帧并与当前实现按相同时间点生成 ≥8 帧（实际 10 帧）对照拼图。
 */
@OptIn(ExperimentalComposeUiApi::class)
class TabPageTransitionV030ComparisonDesktopTest {
    private data class ScenarioSpec(
        val id: String,
        val title: String,
        val wideRail: Boolean,
        val glass: Boolean,
        val dark: Boolean,
        val targetTab: Int,
    )

    // 相对松手时刻（0ms）的 10 个固定采样时间点（每帧 16ms）：覆盖按下起点、松手、预热完成、旧页退场、中点交接、新页浮现与完全停稳
    private val captureFrameIndices = intArrayOf(
        0, // -48ms press0（开始按压目标项）
        3, //   0ms rel0  （松手触发切页）
        7, // +64ms warm  （预热结束起步）
        10, // +112ms out1 （旧页先行退场，新页仍为 0%）
        12, // +144ms out2 （旧页快速淡去）
        14, // +176ms mid  （中点柔和交接，两页均极淡无重影）
        16, // +208ms in1  （旧页彻底消失，新页独立浮现）
        19, // +256ms in2  （新页清晰放大落位）
        23, // +320ms near （接近停稳）
        30, // +432ms end  （完全停稳）
    )

    private val captureLabels = arrayOf(
        "-48ms press",
        "0ms release",
        "+64ms start",
        "+112ms exit",
        "+144ms pre-mid",
        "+176ms mid",
        "+208ms enter",
        "+256ms focus",
        "+320ms settle",
        "+432ms done",
    )

    private val scenarios = listOf(
        ScenarioSpec(
            id = "tab-solid-adjacent",
            title = "Solid TabBar - Adjacent Tap (0 -> 1)",
            wideRail = false,
            glass = false,
            dark = false,
            targetTab = 1,
        ),
        ScenarioSpec(
            id = "tab-solid-cross2",
            title = "Solid TabBar - Cross-2 Tap (0 -> 2)",
            wideRail = false,
            glass = false,
            dark = false,
            targetTab = 2,
        ),
        ScenarioSpec(
            id = "tab-glass-adjacent",
            title = "Glass TabBar - Adjacent Tap (0 -> 1)",
            wideRail = false,
            glass = true,
            dark = false,
            targetTab = 1,
        ),
        ScenarioSpec(
            id = "tab-glass-cross2",
            title = "Glass TabBar - Cross-2 Tap (0 -> 2)",
            wideRail = false,
            glass = true,
            dark = false,
            targetTab = 2,
        ),
        ScenarioSpec(
            id = "tab-rail-adjacent",
            title = "Desktop Wide NavigationRail - Adjacent Click (0 -> 1)",
            wideRail = true,
            glass = false,
            dark = false,
            targetTab = 1,
        ),
        ScenarioSpec(
            id = "tab-rail-cross2",
            title = "Desktop Wide NavigationRail - Cross-2 Click (0 -> 2)",
            wideRail = true,
            glass = false,
            dark = false,
            targetTab = 2,
        ),
        ScenarioSpec(
            id = "tab-dark-cross2",
            title = "Dark Mode Cross-2 Tap (0 -> 2, No Ghosting & No White Flash)",
            wideRail = false,
            glass = false,
            dark = true,
            targetTab = 2,
        ),
    )

    @Test
    fun pageTransitionMatchesV030WithoutGhostingOrWhiteFlash() {
        val props = loadExportProperties()
        val rawDirProp = (props?.getProperty("rawDir") ?: System.getProperty("mochi.tab030.rawDir"))?.takeIf { it.isNotBlank() }
        val outDirProp = (props?.getProperty("outDir") ?: System.getProperty("mochi.tab030.outDir"))?.takeIf { it.isNotBlank() }
        val mode = props?.getProperty("mode") ?: System.getProperty("mochi.tab030.mode") ?: ""
        val rawRoot = rawDirProp?.let(::File)
        val outRoot = outDirProp?.let(::File)

        for (spec in scenarios) {
            runScenario(
                spec = spec,
                mode = mode,
                rawRoot = rawRoot,
                outRoot = outRoot,
            )
        }

        if (mode != "v030") {
            verifySwipeHandoffVelocityAndRapidThreeTabSwitch()
        }
    }

    private fun loadExportProperties(): Properties? {
        val file = listOf(
            File("artifacts/v030/tab-export.properties"),
            File("../artifacts/v030/tab-export.properties"),
        ).firstOrNull { it.isFile } ?: return null
        return Properties().apply {
            file.inputStream().use { load(it) }
        }
    }

    private fun runScenario(spec: ScenarioSpec, mode: String, rawRoot: File?, outRoot: File?) {
        val sceneW = if (spec.wideRail) 800 else 400
        val sceneH = if (spec.wideRail) 520 else 600
        val itemCenters = Array(3) { Offset.Zero }
        var scaffoldState: MochiTabScaffoldState? = null

        val tabs = persistentListOf(
            navTabItem(0, "我的设备", Color(0xFF2563EB), itemCenters),
            navTabItem(1, "远程协助", Color(0xFFEA580C), itemCenters),
            navTabItem(2, "偏好设置", Color(0xFF059669), itemCenters),
        )
        val edge = MochiScrollEdge.of(MochiTopBarStyle.Frosted)
        val materials = if (spec.glass) mochiGlassMaterials(scrollEdge = edge) else MochiMaterials(scrollEdge = edge)
        val colors = if (spec.dark) darkColorScheme() else lightColorScheme()

        val scene = ImageComposeScene(
            width = sceneW,
            height = sceneH,
            density = Density(1f),
            layoutDirection = LayoutDirection.Ltr,
        ) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = colors, materials = materials, systemBarAppearance = false) {
                    ProvideMochiOverscroll {
                        val state = rememberMochiTabScaffoldState()
                        scaffoldState = state
                        MochiTabScaffold(
                            items = tabs,
                            state = state,
                            collapseOnScroll = false,
                            behavior = MochiTabBarDefaults.iconOnlyBehavior(selectedLabelOnly = true),
                        ) { page ->
                            DistinctTabPage(page = page, dark = spec.dark)
                        }
                    }
                }
            }
        }

        val capturedNow = ArrayList<SkiaImage>()
        try {
            var clock = 0L
            fun stepAndRender(keepSnapshot: Boolean): PixelMap {
                clock += 16_000_000L
                Snapshot.sendApplyNotifications()
                val img = scene.render(clock)
                return if (keepSnapshot) {
                    capturedNow += img
                    img.toComposeImageBitmap().toPixelMap()
                } else {
                    try {
                        img.toComposeImageBitmap().toPixelMap()
                    } finally {
                        img.close()
                    }
                }
            }

            repeat(6) { stepAndRender(keepSnapshot = false) }
            val clickPos = itemCenters[spec.targetTab]
            assertTrue("Expected non-zero target tab center for ${spec.id}, got $clickPos", clickPos.x > 0f && clickPos.y > 0f)

            val allTimelineMaps = ArrayList<PixelMap>(31)
            val captureSet = captureFrameIndices.toSet()

            // timeline index 0..2: 按下保持 3 帧（48ms）
            scene.sendPointerEvent(PointerEventType.Press, position = clickPos, timeMillis = clock / 1_000_000L)
            for (tIdx in 0..2) {
                allTimelineMaps += stepAndRender(keepSnapshot = tIdx in captureSet)
            }

            // timeline index 3..30: 松手触发切换并推进 28 帧（448ms）至彻底落定
            scene.sendPointerEvent(PointerEventType.Release, position = clickPos, timeMillis = clock / 1_000_000L)
            for (tIdx in 3..30) {
                allTimelineMaps += stepAndRender(keepSnapshot = tIdx in captureSet)
            }

            assertEquals("Expected selectedIndex=${spec.targetTab} in ${spec.id}", spec.targetTab, scaffoldState?.selectedIndex)

            if (mode == "v030" && rawRoot != null) {
                val dir = File(rawRoot, spec.id).apply { mkdirs() }
                capturedNow.forEachIndexed { slot, skImg ->
                    val bytes = checkNotNull(skImg.encodeToData(EncodedImageFormat.PNG)).bytes
                    File(dir, "frame_%02d.png".format(slot)).writeBytes(bytes)
                }
                return
            }

            // 核心光学防重影断言：
            // Page 0 顶部左侧是高饱和蓝块，右侧是浅/深底卡片；Page 1/2 顶部左侧是卡片、右侧是橙/绿块。
            // 若发生 eac62c93/043e1543 式的重影（底层旧页 alpha 恒为 1.0），在切换后半程（tIdx = 16, +208ms）旧页左侧蓝色仍会大量残留；
            // 恢复 v0.3.0 的 smoothstep(0.35, 1, v) 后，tIdx = 16 时旧页进度已低于 0.35（alpha = 0），旧页左侧纯蓝像素必须已彻底归零。
            val contentOffsetX = if (spec.wideRail) 88 else 0
            val postMidMap = allTimelineMaps[16]
            val residualPage0Blue = countOldPageBlueSignature(postMidMap, contentOffsetX + 36, contentOffsetX + 140, 82, 148)
            assertEquals(
                "[${spec.id}] +208ms 后旧页应按 v0.3.0 曲线完全隐去（零重影残留），实际残留蓝色像素=$residualPage0Blue",
                0,
                residualPage0Blue,
            )

            // 深色模式防跨标签闪白断言：全程背景区绝不能闪出高亮白光
            if (spec.dark) {
                for ((tIdx, pm) in allTimelineMaps.withIndex()) {
                    val bgLuma = sampleRegionMeanLuma(pm, contentOffsetX + 24, contentOffsetX + 360, 390, 430)
                    assertTrue(
                        "[${spec.id}] 深色模式第 $tIdx 帧跨标签切换不得闪白：bgLuma=$bgLuma",
                        bgLuma < 0.18f,
                    )
                }
            }

            if (mode == "compare" && rawRoot != null && outRoot != null) {
                val rawDir = File(rawRoot, spec.id)
                check(rawDir.isDirectory) { "Missing genuine v0.3.0 baseline frames directory: ${rawDir.absolutePath}" }
                val v030Images = List(capturedNow.size) { slot ->
                    val f = File(rawDir, "frame_%02d.png".format(slot))
                    check(f.isFile) { "Missing genuine v0.3.0 baseline frame: ${f.absolutePath}" }
                    SkiaImage.makeFromEncoded(f.readBytes())
                }
                try {
                    outRoot.mkdirs()
                    writeComparisonSheet(
                        destFile = File(outRoot, "${spec.id}.jpg"),
                        title = spec.title,
                        labels = captureLabels,
                        v030Frames = v030Images,
                        nowFrames = capturedNow,
                        thumbW = if (spec.wideRail) 216 else 176,
                        thumbH = if (spec.wideRail) 140 else 264,
                    )
                } finally {
                    v030Images.forEach { it.close() }
                }
            }
        } finally {
            capturedNow.forEach { it.close() }
            scene.close()
        }
    }

    private fun verifySwipeHandoffVelocityAndRapidThreeTabSwitch() {
        var scaffoldState: MochiTabScaffoldState? = null
        val itemCenters = Array(3) { Offset.Zero }
        val tabs = persistentListOf(
            navTabItem(0, "我的设备", Color(0xFF2563EB), itemCenters),
            navTabItem(1, "远程协助", Color(0xFFEA580C), itemCenters),
            navTabItem(2, "偏好设置", Color(0xFF059669), itemCenters),
        )
        val scene = ImageComposeScene(width = 400, height = 600, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = darkColorScheme(), systemBarAppearance = false) {
                    ProvideMochiOverscroll {
                        val state = rememberMochiTabScaffoldState()
                        scaffoldState = state
                        MochiTabScaffold(items = tabs, state = state, collapseOnScroll = false) { page ->
                            DistinctTabPage(page = page, dark = true)
                        }
                    }
                }
            }
        }
        try {
            var clock = 0L
            fun step(): PixelMap {
                clock += 16_000_000L
                Snapshot.sendApplyNotifications()
                return scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }
            }
            repeat(6) { step() }

            // 1. 快速左滑甩页（位移仅 ~32% < 50%，依靠快速甩手速度 > 1.2 页/秒 触发换页并携带 handoffVelocity 快速到位）
            val y = 280f
            scene.sendPointerEvent(PointerEventType.Press, position = Offset(300f, y), timeMillis = clock / 1_000_000L)
            step()
            scene.sendPointerEvent(PointerEventType.Move, position = Offset(250f, y), timeMillis = clock / 1_000_000L)
            step()
            scene.sendPointerEvent(PointerEventType.Move, position = Offset(172f, y), timeMillis = clock / 1_000_000L)
            step()
            scene.sendPointerEvent(PointerEventType.Release, position = Offset(172f, y), timeMillis = clock / 1_000_000L)
            val frame1AfterFling = step()
            val frame3AfterFling = run {
                step()
                step()
            }
            assertEquals("Fast horizontal fling (<50% distance) should switch to page 1", 1, scaffoldState?.selectedIndex)
            // 继承正初速度后，松手第 3 帧 Page 1 右侧橙色横幅区暖度应明显高于松手第 1 帧（无零初速停顿）
            val w1 = sampleWarmth(frame1AfterFling, 230, 355, 84, 146)
            val w3 = sampleWarmth(frame3AfterFling, 230, 355, 84, 146)
            assertTrue("Expected positive handoffVelocity to rapidly advance incoming page: w1=$w1, w3=$w3", w3 > w1 + 0.08f)

            repeat(24) { step() }

            // 2. 深色模式下连续半途连点三页（1 -> 0 半途改点 2）：验证全程既不闪白也不冻结旧页
            scaffoldState?.select(0)
            repeat(9) {
                val pm = step()
                assertTrue("Dark mode mid-switch to 0 must not flash white", sampleRegionMeanLuma(pm, 24, 360, 390, 430) < 0.18f)
            }
            scaffoldState?.select(2)
            repeat(26) {
                val pm = step()
                assertTrue("Dark mode 3-page switch to 2 must not flash white", sampleRegionMeanLuma(pm, 24, 360, 390, 430) < 0.18f)
            }
            assertEquals(2, scaffoldState?.selectedIndex)
        } finally {
            scene.close()
        }
    }

    private fun countOldPageBlueSignature(pm: PixelMap, x0: Int, x1: Int, y0: Int, y1: Int): Int {
        var count = 0
        for (y in y0..y1.coerceAtMost(pm.height - 1)) {
            for (x in x0..x1.coerceAtMost(pm.width - 1)) {
                val c = pm[x, y]
                if (c.blue > c.red + 0.18f && c.blue > c.green + 0.12f && c.blue > 0.45f) count++
            }
        }
        return count
    }

    private fun sampleRegionMeanLuma(pm: PixelMap, x0: Int, x1: Int, y0: Int, y1: Int): Float {
        var sum = 0.0
        var n = 0
        for (y in y0..y1.coerceAtMost(pm.height - 1)) {
            for (x in x0..x1.coerceAtMost(pm.width - 1)) {
                val c = pm[x, y]
                sum += 0.2126f * c.red + 0.7152f * c.green + 0.0722f * c.blue
                n++
            }
        }
        return if (n > 0) (sum / n).toFloat() else 0f
    }

    private fun sampleWarmth(pm: PixelMap, x0: Int, x1: Int, y0: Int, y1: Int): Float {
        var sum = 0.0
        var n = 0
        for (y in y0..y1.coerceAtMost(pm.height - 1)) {
            for (x in x0..x1.coerceAtMost(pm.width - 1)) {
                val c = pm[x, y]
                sum += (c.red - c.blue)
                n++
            }
        }
        return if (n > 0) (sum / n).toFloat() else 0f
    }

    private fun writeComparisonSheet(
        destFile: File,
        title: String,
        labels: Array<String>,
        v030Frames: List<SkiaImage>,
        nowFrames: List<SkiaImage>,
        thumbW: Int,
        thumbH: Int,
    ) {
        val cols = v030Frames.size
        val pad = 16
        val gap = 10
        val rowHeaderH = 24
        val colLabelH = 18
        val titleH = 30
        val rowBlockH = rowHeaderH + colLabelH + thumbH
        val sheetW = pad * 2 + cols * thumbW + (cols - 1) * gap
        val sheetH = pad * 2 + titleH + rowBlockH * 2 + 18

        val typeface = FontMgr.default.matchFamilyStyle("SansSerif", FontStyle.BOLD)
            ?: FontMgr.default.legacyMakeTypeface("", FontStyle.BOLD)
        val titleFont = Font(typeface, 16f)
        val rowFont = Font(typeface, 13f)
        val labelFont = Font(typeface, 11f)

        val surface = Surface.makeRasterN32Premul(sheetW, sheetH)
        try {
            val c = surface.canvas
            c.clear(Color(0xFF16161C).toArgb())
            SkiaPaint().use { p ->
                p.color = Color(0xFFF4F4F8).toArgb()
                c.drawString(title, pad.toFloat(), (pad + 17).toFloat(), titleFont, p)

                val rowTitles = arrayOf(
                    "Row 1: v0.3.0 (tag 3bd5fc27 actual code render)",
                    "Row 2: NOW (restored depth fade & timing + 64237abb fixes)",
                )
                val rowLists = arrayOf(v030Frames, nowFrames)
                for (r in 0..1) {
                    val baseY = pad + titleH + r * (rowBlockH + 18)
                    p.color = if (r == 0) Color(0xFF93C5FD).toArgb() else Color(0xFF86EFAC).toArgb()
                    c.drawString(rowTitles[r], pad.toFloat(), (baseY + 16).toFloat(), rowFont, p)

                    rowLists[r].forEachIndexed { col, img ->
                        val x = pad + col * (thumbW + gap)
                        val labelY = baseY + rowHeaderH
                        p.color = Color(0xFFB8B8C6).toArgb()
                        c.drawString(labels.getOrElse(col) { "f$col" }, x.toFloat(), (labelY + 13).toFloat(), labelFont, p)
                        c.drawImageRect(
                            img,
                            SkiaRect.makeWH(img.width.toFloat(), img.height.toFloat()),
                            SkiaRect.makeXYWH(x.toFloat(), (labelY + colLabelH).toFloat(), thumbW.toFloat(), thumbH.toFloat()),
                            SamplingMode.LINEAR,
                            null,
                            true,
                        )
                    }
                }
            }
            surface.makeImageSnapshot().use { snap ->
                val bytes = checkNotNull(snap.encodeToData(EncodedImageFormat.JPEG, 88)).bytes
                destFile.writeBytes(bytes)
            }
        } finally {
            titleFont.close()
            rowFont.close()
            labelFont.close()
            surface.close()
        }
    }

    private fun navTabItem(index: Int, label: String, fallbackColor: Color, centers: Array<Offset>): MochiTabItem = MochiTabItem(
        label = label,
        selectedIcon = { tint ->
            val c = if (tint == Color.Unspecified) fallbackColor else tint
            Box(
                Modifier
                    .size(20.dp)
                    .onGloballyPositioned { centers[index] = it.boundsInRoot().center }
                    .background(c, CircleShape),
            )
        },
    ) { tint ->
        val c = if (tint == Color.Unspecified) fallbackColor else tint
        Box(
            Modifier
                .size(20.dp)
                .onGloballyPositioned { centers[index] = it.boundsInRoot().center }
                .background(c.copy(alpha = c.alpha * 0.65f), MochiRoundedRectangle(6.dp)),
        )
    }
}

@Composable
private fun DistinctTabPage(page: Int, dark: Boolean) {
    val scroll = rememberScrollState()
    val cardColor = MochiDefaults.groupedContainer()
    val pageTitle = when (page) {
        0 -> "我的设备"
        1 -> "远程协助"
        else -> "偏好设置"
    }
    val accent = when (page) {
        0 -> Color(0xFF2563EB)

        // 鲜蓝（靠左排布）
        1 -> Color(0xFFEA580C)

        // 鲜橙（靠右排布）
        else -> Color(0xFF059669) // 鲜绿（通栏居中排布）
    }
    MochiCompactTitleScaffold(title = pageTitle, scrollState = scroll) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 三页采用完全错位的高对比英雄卡片布局：一旦出现两页重影，左右色块与文字会立刻交叉叠印
            when (page) {
                0 -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier
                            .weight(1.2f)
                            .height(88.dp)
                            .clip(MochiRoundedRectangle(18.dp))
                            .background(accent)
                            .padding(14.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text("在线主机 4 台", color = Color.White, style = MochiTheme.textStyles.titleMedium)
                    }
                    MochiSurface(
                        Modifier.weight(0.8f).height(88.dp),
                        shape = MochiRoundedRectangle(18.dp),
                        color = cardColor,
                    ) {
                        Box(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
                            Text("局域网直连", style = MochiTheme.textStyles.bodyMedium)
                        }
                    }
                }

                1 -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MochiSurface(
                        Modifier.weight(0.8f).height(88.dp),
                        shape = MochiRoundedRectangle(18.dp),
                        color = cardColor,
                    ) {
                        Box(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
                            Text("验证码已刷新", style = MochiTheme.textStyles.bodyMedium)
                        }
                    }
                    Box(
                        Modifier
                            .weight(1.2f)
                            .height(88.dp)
                            .clip(MochiRoundedRectangle(18.dp))
                            .background(accent)
                            .padding(14.dp),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Text("982 441 705", color = Color.White, style = MochiTheme.textStyles.titleMedium)
                    }
                }

                else -> Box(
                    Modifier
                        .fillMaxWidth()
                        .height(88.dp)
                        .clip(MochiRoundedRectangle(18.dp))
                        .background(accent)
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("外观与液态玻璃材质", color = Color.White, style = MochiTheme.textStyles.titleMedium)
                }
            }

            repeat(3) { rowIdx ->
                MochiSurface(
                    modifier = Modifier.fillMaxWidth().height(62.dp),
                    shape = MochiRoundedRectangle(16.dp),
                    color = cardColor,
                ) {
                    Row(
                        Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("$pageTitle 列表项 #${rowIdx + 1}", style = MochiTheme.textStyles.titleMedium)
                        Box(Modifier.size(36.dp, 20.dp).clip(MochiRoundedRectangle(10.dp)).background(accent.copy(alpha = 0.85f)))
                    }
                }
            }

            Spacer(Modifier.height(36.dp))

            // 底栏背后的着色条带（让液态玻璃底栏清晰折射当前页专属底色）
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .clip(MochiRoundedRectangle(18.dp))
                    .background(if (dark) Color(0xFF1F2430) else Color.White),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(160.dp, 96.dp).background(accent))
                Box(Modifier.padding(horizontal = 16.dp)) {
                    Text("底部状态：$pageTitle", style = MochiTheme.textStyles.bodyMedium)
                }
            }
        }
    }
}
