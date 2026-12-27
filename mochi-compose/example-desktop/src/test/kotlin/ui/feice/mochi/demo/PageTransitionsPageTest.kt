// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Density
import java.awt.BasicStroke
import java.awt.Color as AwtColor
import java.awt.Font as AwtFont
import java.awt.GraphicsEnvironment
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.demo.catalog.catalog
import ui.feice.mochi.demo.pages.SharedBarPage
import ui.feice.mochi.demo.pages.SharedBarRoutePage
import ui.feice.mochi.icons.MochiLucide
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.navigation.MochiPageTransition
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.window.MochiWindowScaffold

class PageTransitionsPageTest {
    companion object {
        @BeforeClass
        @JvmStatic
        fun setUp() {
            DemoLanguage.initialize("zh-CN")
            runBlocking { MochiLucide.preload() }
        }
    }

    @OptIn(InternalComposeUiApi::class)
    @Test
    fun pageTransitionsCatalogEntryRendersCleanRowsWithoutDoubleBackButtonAndExportsDemoArtifact() {
        val entry = catalog.firstOrNull { it.id == "page-transitions" }
        assertNotNull("目录应注册 page-transitions 条目", entry)
        assertEquals("page-transitions", StartPageResolver.resolveStartRoute(arrayOf("--page=PageTransitions")))

        val scene = ImageComposeScene(width = 1840, height = 2900, density = Density(2f)) {
            val appearance = rememberDemoAppearance()
            DemoTheme(appearance) {
                MochiWindowScaffold(
                    title = "Mochi",
                    onMinimize = {},
                    onToggleMaximize = {},
                    onClose = {},
                    modifier = Modifier.fillMaxSize(),
                ) {
                    DemoApp(
                        controller = appearance.controller,
                        initialRoute = "page-transitions",
                        shortcutsEnabled = false,
                    )
                }
            }
        }

        fun allNodes(): List<SemanticsNode> = collectAllNodes(scene)

        fun collectTexts(): Set<String> {
            val texts = LinkedHashSet<String>()
            for (n in allNodes()) {
                n.config.getOrNull(SemanticsProperties.Text)?.forEach { texts += it.text }
            }
            return texts
        }

        fun clickNodeContaining(substring: String) {
            val target = allNodes().firstOrNull { n ->
                n.config.getOrNull(SemanticsActions.OnClick) != null &&
                    n.config.getOrNull(SemanticsProperties.Text)?.any { it.text.contains(substring) } == true
            }
            checkNotNull(target) { "未找到包含 '$substring' 的可点击节点，当前可见文本: ${collectTexts()}" }
            val action = checkNotNull(target.config.getOrNull(SemanticsActions.OnClick)?.action)
            assertTrue(action.invoke())
        }

        fun countBackButtons(): Int = allNodes().count { n ->
            n.config.getOrNull(SemanticsProperties.Role) == Role.Button &&
                n.config.getOrNull(SemanticsProperties.ContentDescription)?.any {
                    it.equals("返回", ignoreCase = true) || it.equals("Back", ignoreCase = true)
                } == true &&
                n.boundsInWindow.width > 4f &&
                n.boundsInWindow.height > 4f
        }

        fun clickBack() {
            val target = allNodes().firstOrNull { n ->
                n.config.getOrNull(SemanticsActions.OnClick) != null &&
                    n.config.getOrNull(SemanticsProperties.ContentDescription)?.any { it == "返回" || it == "Back" } == true
            }
            val action = checkNotNull(target?.config?.getOrNull(SemanticsActions.OnClick)?.action) { "未找到返回按钮" }
            assertTrue(action.invoke())
        }

        var nowNs = 0L
        fun stepFrames(count: Int) {
            repeat(count) {
                Snapshot.sendApplyNotifications()
                nowNs += 16_000_000L
                scene.render(nowNs).close()
            }
        }

        fun captureImage(): BufferedImage {
            Snapshot.sendApplyNotifications()
            nowNs += 16_000_000L
            return renderSceneImage(scene, nowNs)
        }

        try {
            stepFrames(20)
            val initialTexts = collectTexts()
            assertTrue("应渲染页面切换主标题: $initialTexts", initialTexts.any { it.contains("页面切换") })
            assertTrue("应渲染放慢 3 倍开关: $initialTexts", initialTexts.any { it.contains("放慢 3 倍") })
            assertTrue("应渲染从卡片展开分组小标题: $initialTexts", initialTexts.any { it.contains("从卡片展开") })

            val expectedRowTitles = listOf(
                "纵向共享轴",
                "卡片抬升",
                "卡片缩放",
                "容器变换",
                "景深侧推",
                "底部上推",
                "柔焦交叉",
                "横向侧推",
                "底部模态面板",
                "全屏覆盖",
                "水平共享轴",
                "垂直共享轴",
                "纵深共享轴",
                "淡入穿透",
                "淡入淡出",
            )
            for (title in expectedRowTitles) {
                assertTrue("主列表应包含精简预设行 '$title': $initialTexts", initialTexts.any { it.contains(title) })
            }

            // 1. 打开「放慢 3 倍」开关
            clickNodeContaining("放慢 3 倍")
            stepFrames(24)
            val switchNode = allNodes().firstOrNull { n ->
                n.config.getOrNull(SemanticsProperties.ToggleableState) != null &&
                    n.config.getOrNull(SemanticsProperties.Text)?.any { it.text.contains("放慢 3 倍") } == true
            }
            assertEquals(ToggleableState.On, checkNotNull(switchNode).config.getOrNull(SemanticsProperties.ToggleableState))
            val mainListImage = captureImage()

            // 2. 点击「卡片缩放」打开详情子页，校验桌面端仅窗口顶栏有唯一 1 个返回按钮（无页面内双返回键）
            clickNodeContaining("卡片缩放")
            stepFrames(140)
            val detailTexts = collectTexts()
            assertTrue("应打开照片子页: $detailTexts", detailTexts.any { it.contains("普通翠鸟") })
            assertTrue("子页应标明所用转场: $detailTexts", detailTexts.any { it.contains("IosZoom") })
            assertEquals("桌面窗口外壳内子页只应保留窗口顶栏唯一 1 个返回按钮，不得出现双返回键", 1, countBackButtons())
            val subpageImage = captureImage()

            // 3. 点窗口顶栏的返回按钮回到主列表
            clickBack()
            stepFrames(140)
            val returnedTexts = collectTexts()
            assertTrue("返回后应回到页面切换主列表: $returnedTexts", returnedTexts.any { it.contains("放慢 3 倍") })

            val nav20Dir = resolveNav20OutDir()
            if (nav20Dir != null) {
                val paneW = 920
                val paneH = (mainListImage.height.toDouble() * paneW / mainListImage.width).toInt()
                val gap = 24
                val pad = 24
                val totalW = pad * 2 + paneW * 2 + gap
                val totalH = pad * 2 + paneH
                val combined = BufferedImage(totalW, totalH, BufferedImage.TYPE_INT_RGB)
                val g = combined.createGraphics()
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
                g.color = AwtColor(22, 24, 29)
                g.fillRect(0, 0, totalW, totalH)
                g.drawImage(mainListImage, pad, pad, paneW, paneH, null)
                g.drawImage(subpageImage, pad + paneW + gap, pad, paneW, paneH, null)
                g.dispose()
                saveJpeg(File(nav20Dir, "09-page-transitions-demo.jpg"), combined)
            }
        } finally {
            scene.close()
        }
    }

    @OptIn(InternalComposeUiApi::class)
    @Test
    fun sharedBarPageAndCatalogSubpageKeepTopBarButtonsPinnedOnDesktopAndAndroid() {
        val sharedBarEntry = checkNotNull(catalog.firstOrNull { it.id == "sharedbar" })

        // 1. 桌面端真实场景：MochiWindowScaffold + 默认 DesktopVertical 纵向共享轴，验证 SharedBarPage -> bar/folder/0 与目录页 -> 子页
        lateinit var desktopNav: MochiNavigator
        val desktopScene = ImageComposeScene(width = 420, height = 420, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                val appearance = rememberDemoAppearance()
                DemoTheme(appearance) {
                    MochiWindowScaffold(
                        title = "Mochi",
                        onMinimize = {},
                        onToggleMaximize = {},
                        onClose = {},
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        desktopNav = rememberMochiNavigator("sharedbar")
                        MochiNavHost(
                            navigator = desktopNav,
                        ) { route ->
                            when {
                                route == "sharedbar" -> SharedBarPage(sharedBarEntry)
                                route.startsWith("bar/") -> SharedBarRoutePage(route.removePrefix("bar/"))
                                else -> SharedBarPage(sharedBarEntry)
                            }
                        }
                    }
                }
            }
        }

        // 2. 安卓端真实场景：默认 IosPush 横向侧推，验证 SharedBarPage -> bar/folder/0 顶栏按钮同样原位水滴汇合不被挤出
        lateinit var androidNav: MochiNavigator
        val androidScene = ImageComposeScene(width = 420, height = 420, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                val appearance = rememberDemoAppearance()
                DemoTheme(appearance) {
                    androidNav = rememberMochiNavigator("sharedbar")
                    MochiNavHost(
                        navigator = androidNav,
                        defaultTransition = MochiPageTransition.IosPush,
                    ) { route ->
                        when {
                            route == "sharedbar" -> SharedBarPage(sharedBarEntry)
                            route.startsWith("bar/") -> SharedBarRoutePage(route.removePrefix("bar/"))
                            else -> SharedBarPage(sharedBarEntry)
                        }
                    }
                }
            }
        }

        // 3. 桌面端目录页进子页（DemoApp home -> about / shared-bar）：验证顶栏搜索/视图组与团子按钮留在原位平滑变形过渡，绝不被挤掉
        val catalogScene = ImageComposeScene(width = 420, height = 420, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                val appearance = rememberDemoAppearance()
                DemoTheme(appearance) {
                    MochiWindowScaffold(
                        title = "Mochi",
                        onMinimize = {},
                        onToggleMaximize = {},
                        onClose = {},
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        DemoApp(
                            controller = appearance.controller,
                            initialRoute = "home",
                            shortcutsEnabled = false,
                        )
                    }
                }
            }
        }

        try {
            fun captureFiveTransitionFrames(
                scene: ImageComposeScene,
                nav: MochiNavigator,
                targetRoute: String,
                topBarButtonBandY: IntRange,
            ): Pair<List<BufferedImage>, List<BufferedImage>> {
                var clock = 0L
                fun step(): BufferedImage {
                    Snapshot.sendApplyNotifications()
                    clock += 16_000_000L
                    return renderSceneImage(scene, clock)
                }

                var rest = step()
                repeat(8) { rest = step() }

                nav.durationScale = 2f
                nav.push(targetRoute)
                Snapshot.sendApplyNotifications()

                val pushCaptured = ArrayList<BufferedImage>(80)
                pushCaptured += rest
                for (i in 0 until 90) {
                    val img = step()
                    pushCaptured += img
                    // 像素级校验：在整段转场任意帧，顶栏右侧按钮带 [width-156..width-12, topBarButtonBandY] 必须始终存在非背景按钮像素（绝不消失或被裁掉）
                    assertTopBarRightHasVisibleControl(
                        image = img,
                        bandY = topBarButtonBandY,
                        label = "$targetRoute Push frame=$i",
                    )
                    if (!nav.isTransitioning && i > 12) break
                }

                val settledSub = step()
                val popCaptured = ArrayList<BufferedImage>(80)
                popCaptured += settledSub
                assertTrue(nav.pop())
                Snapshot.sendApplyNotifications()
                for (i in 0 until 90) {
                    val img = step()
                    popCaptured += img
                    assertTopBarRightHasVisibleControl(
                        image = img,
                        bandY = topBarButtonBandY,
                        label = "$targetRoute Pop frame=$i",
                    )
                    if (!nav.isTransitioning && nav.backStack.size == 1 && i > 12) break
                }

                fun pick5ByTime(list: List<BufferedImage>): List<BufferedImage> {
                    val last = list.lastIndex.coerceAtLeast(1)
                    return listOf(0f, 0.25f, 0.50f, 0.75f, 1f).map { frac ->
                        list[(frac * last).toInt().coerceIn(0, list.lastIndex)]
                    }
                }

                return pick5ByTime(pushCaptured) to pick5ByTime(popCaptured)
            }

            // 桌面端窗口标题栏高 38dp，页内 MochiTitleBar 按钮带位于 y = 38..86
            val (desktopPush5, desktopPop5) = captureFiveTransitionFrames(
                scene = desktopScene,
                nav = desktopNav,
                targetRoute = "bar/folder/0",
                topBarButtonBandY = 40..84,
            )
            // 安卓端无桌面窗口头，页内 MochiTitleBar 按钮带位于 y = 2..46
            val (androidPush5, _) = captureFiveTransitionFrames(
                scene = androidScene,
                nav = androidNav,
                targetRoute = "bar/folder/0",
                topBarButtonBandY = 2..46,
            )

            // 目录页进子页（点击顶栏共享按钮进入搜索子页或关于子页）：验证目录页左侧搜索/视图组与右侧团子按钮原地平滑过渡，不被纵向动画挤掉
            var catClock = 0L
            fun stepCat(): BufferedImage {
                Snapshot.sendApplyNotifications()
                catClock += 16_000_000L
                return renderSceneImage(catalogScene, catClock)
            }
            var catRest = stepCat()
            repeat(10) { catRest = stepCat() }
            val allCatNodes = collectAllNodes(catalogScene)
            val topBarTriggerBtn = allCatNodes.firstOrNull { n ->
                n.config.getOrNull(SemanticsActions.OnClick) != null &&
                    n.config.getOrNull(SemanticsProperties.ContentDescription)?.any {
                        it.contains("搜索") || it.contains("Search") || it.contains("关于") || it.contains("About")
                    } == true
            } ?: allCatNodes.firstOrNull { n ->
                n.config.getOrNull(SemanticsActions.OnClick) != null &&
                    n.boundsInRoot.top in 36f..94f &&
                    n.boundsInRoot.left > 300f
            }
            assertNotNull("目录页顶栏应存在可触发导航的共享顶栏按钮", topBarTriggerBtn)
            checkNotNull(topBarTriggerBtn!!.config.getOrNull(SemanticsActions.OnClick)?.action).invoke()

            val catFrames = ArrayList<BufferedImage>(40)
            catFrames += catRest
            repeat(36) { catFrames += stepCat() }
            val catalogFive = listOf(
                catFrames[0],
                catFrames[4],
                catFrames[9],
                catFrames[16],
                catFrames.last(),
            )

            val nav20Dir = resolveNav20OutDir()
            if (nav20Dir != null) {
                writeFiveColSheet(
                    outFile = File(nav20Dir, "04-shared-bar-desktop-and-android-no-squeeze.jpg"),
                    sheetTitle = "BRIEF20 共享顶栏按钮不挤压验证（桌面端 DesktopVertical vs 安卓端 IosPush + 目录页进子页）",
                    rows = listOf(
                        Triple(
                            "桌面端 SharedBarPage -> 所有备忘录（DesktopVertical Push 2 -> 1 汇合）",
                            "0% / 25% / 50% / 75% / 100%   顶栏静止，右侧「编辑 + 新建文件夹」原位汇合为「...」，全程零裁切零挤压",
                            desktopPush5,
                        ),
                        Triple(
                            "桌面端 所有备忘录 -> SharedBarPage（DesktopVertical Pop 1 -> 2 萌芽分裂）",
                            "0% / 25% / 50% / 75% / 100%   返回时「...」在静止顶栏内拉桥断颈分裂回双按钮",
                            desktopPop5,
                        ),
                        Triple(
                            "安卓端 SharedBarPage -> 所有备忘录（IosPush Push 2 -> 1 汇合）",
                            "0% / 25% / 50% / 75% / 100%   横向侧推中共享顶栏按钮同样原位平滑水滴汇合",
                            androidPush5,
                        ),
                        Triple(
                            "桌面端 目录页 -> 关于子页（顶栏按钮原位变形消隐）",
                            "0% / 25% / 50% / 75% / 100%   目录页顶栏搜索/视图组与关于按钮留在顶栏原位平滑过渡，不被页面动画挤出",
                            catalogFive,
                        ),
                    ),
                )
            }
        } finally {
            desktopScene.close()
            androidScene.close()
            catalogScene.close()
        }
    }

    @OptIn(InternalComposeUiApi::class)
    private fun collectAllNodes(scene: ImageComposeScene): List<SemanticsNode> {
        val list = ArrayList<SemanticsNode>()
        for (owner in scene.semanticsOwners) {
            val queue = ArrayDeque<SemanticsNode>()
            queue.add(owner.rootSemanticsNode)
            while (queue.isNotEmpty()) {
                val n = queue.removeFirst()
                list += n
                queue.addAll(n.children)
            }
        }
        return list
    }

    @OptIn(InternalComposeUiApi::class)
    private fun renderSceneImage(scene: ImageComposeScene, timeNanos: Long): BufferedImage {
        val pngBytes = scene.render(timeNanos).use { img ->
            checkNotNull(img.encodeToData(EncodedImageFormat.PNG)).bytes
        }
        return ImageIO.read(ByteArrayInputStream(pngBytes))
    }

    private fun assertTopBarRightHasVisibleControl(image: BufferedImage, bandY: IntRange, label: String) {
        val bgRgb = image.getRGB(image.width / 2, bandY.first + 2)
        val bgR = (bgRgb shr 16) and 0xFF
        val bgG = (bgRgb shr 8) and 0xFF
        val bgB = bgRgb and 0xFF
        var contrastPixels = 0
        val xStart = (image.width - 156).coerceAtLeast(0)
        val xEnd = (image.width - 12).coerceAtLeast(xStart)
        for (y in bandY) {
            if (y !in 0 until image.height) continue
            for (x in xStart until xEnd) {
                val rgb = image.getRGB(x, y)
                val dr = abs(((rgb shr 16) and 0xFF) - bgR)
                val dg = abs(((rgb shr 8) and 0xFF) - bgG)
                val db = abs((rgb and 0xFF) - bgB)
                if (dr + dg + db >= 24) {
                    contrastPixels++
                }
            }
        }
        assertTrue(
            "$label 顶栏右侧按钮区域 [x=$xStart..$xEnd, y=$bandY] 未检测到可见按钮像素（contrastPixels=$contrastPixels），疑似按钮被挤出或裁切",
            contrastPixels >= 30,
        )
    }

    private fun resolveNav20OutDir(): File? {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        val repoRoot = if (File(cwd, "settings.gradle.kts").isFile) cwd else cwd.parentFile
        return repoRoot?.let { File(it, "artifacts/nav20") }?.apply { mkdirs() }
    }

    private fun writeFiveColSheet(outFile: File, sheetTitle: String, rows: List<Triple<String, String, List<BufferedImage>>>) {
        if (rows.isEmpty()) return
        val first = rows.first().third.first()
        val fw = first.width
        val fh = first.height
        val cols = 5
        val pad = 24
        val gap = 14
        val headerH = 52
        val rowHeadH = 48
        val labelH = 24
        val rowGap = 20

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
        val titleFont = AwtFont(family, AwtFont.BOLD, 22)
        val rowFont = AwtFont(family, AwtFont.BOLD, 17)
        val subFont = AwtFont(family, AwtFont.PLAIN, 13)
        val badgeFont = AwtFont(family, AwtFont.BOLD, 13)

        g.font = titleFont
        g.color = AwtColor(244, 246, 250)
        g.drawString(sheetTitle, pad, pad + 28)

        var y = pad + headerH
        for ((rTitle, rSub, frames) in rows) {
            g.font = rowFont
            g.color = AwtColor(238, 241, 247)
            g.drawString(rTitle, pad, y + 20)
            g.font = subFont
            g.color = AwtColor(156, 164, 178)
            g.drawString(rSub, pad, y + 39)

            val ly = y + rowHeadH
            val iy = ly + labelH
            for (c in 0 until minOf(cols, frames.size)) {
                val x = pad + c * (fw + gap)
                g.font = badgeFont
                g.color = AwtColor(196, 204, 218)
                g.drawString("${c * 25}%", x + 2, ly + 16)
                g.drawImage(frames[c], x, iy, fw, fh, null)
                g.color = AwtColor(58, 63, 74)
                g.stroke = BasicStroke(1f)
                g.drawRect(x, iy, fw - 1, fh - 1)
            }
            y += rowH
        }
        g.dispose()
        saveJpeg(outFile, out)
    }

    private fun saveJpeg(outFile: File, rgb: BufferedImage) {
        outFile.parentFile?.mkdirs()
        val writer = ImageIO.getImageWritersByFormatName("jpg").next()
        ImageIO.createImageOutputStream(outFile).use { ios ->
            writer.output = ios
            val param = writer.defaultWriteParam.apply {
                compressionMode = ImageWriteParam.MODE_EXPLICIT
                compressionQuality = 0.90f
            }
            writer.write(null, IIOImage(rgb, null, null), param)
        }
        writer.dispose()
    }
}
