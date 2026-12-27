// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.text.font.FontWeight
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
import kotlin.math.min
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiGraphicsLevel
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme

@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class Nav25TransitionsVerificationTest {
    private data class TransitionCase(
        val preset: MochiPageTransition,
        val useSourceCard: Boolean,
        val label: String,
        val accent: Color,
        val detailTitle: String,
        val metricLabel: String,
        val metricValue: String,
        val minActiveFrames1x: Int,
    )

    private data class CapturedRowPair(val enterRow: StripRow, val exitRow: StripRow)

    private data class StripRow(val title: String, val subtitle: String, val frames: List<BufferedImage>, val labels: List<String>)

    private val enterTargets = listOf(0f, 0.125f, 0.25f, 0.375f, 0.50f, 0.625f, 0.75f, 0.875f, 1f)
    private val exitTargets = listOf(1f, 0.875f, 0.75f, 0.625f, 0.50f, 0.375f, 0.25f, 0.125f, 0f)
    private val enterLabels = listOf("进入 0%", "12.5%", "25%", "37.5%", "50%", "62.5%", "75%", "87.5%", "100%")
    private val exitLabels = listOf("返回 100%", "87.5%", "75%", "62.5%", "50%", "37.5%", "25%", "12.5%", "0%")

    private val materialSharedAxisCases = listOf(
        TransitionCase(
            preset = MochiPageTransition.MaterialSharedAxisX,
            useSourceCard = false,
            label = "MaterialSharedAxisX（水平共享轴 ±36dp，smooth 460ms）",
            accent = Color(0xFF0B6E99),
            detailTitle = "索引同步步骤",
            metricLabel = "待合并条目",
            metricValue = "1,420",
            minActiveFrames1x = 16,
        ),
        TransitionCase(
            preset = MochiPageTransition.MaterialSharedAxisY,
            useSourceCard = false,
            label = "MaterialSharedAxisY（垂直共享轴 ±36dp，smooth 460ms）",
            accent = Color(0xFF2B6CB0),
            detailTitle = "存储卷健康度",
            metricLabel = "顺序读取",
            metricValue = "3,480 MB/s",
            minActiveFrames1x = 16,
        ),
        TransitionCase(
            preset = MochiPageTransition.MaterialSharedAxisZ,
            useSourceCard = false,
            label = "MaterialSharedAxisZ（纵深共享轴 1.08x / 0.90x，smooth 460ms）",
            accent = Color(0xFF3B5BDB),
            detailTitle = "图层合成树分析",
            metricLabel = "离屏合成层",
            metricValue = "2 层",
            minActiveFrames1x = 16,
        ),
    )

    private val materialFadeAndContainerCases = listOf(
        TransitionCase(
            preset = MochiPageTransition.MaterialFadeThrough,
            useSourceCard = false,
            label = "MaterialFadeThrough（恒定分组画布先出后入 0.92x，smooth 460ms）",
            accent = Color(0xFF0F766E),
            detailTitle = "帧耗时采样报告",
            metricLabel = "P99 帧耗时",
            metricValue = "6.4 ms",
            minActiveFrames1x = 16,
        ),
        TransitionCase(
            preset = MochiPageTransition.MaterialFade,
            useSourceCard = false,
            label = "MaterialFade（M3 规范：实色背景先行遮底，内容 0.80x→1.0x 前 150ms 线性到 1，退出 80ms）",
            accent = Color(0xFF4338CA),
            detailTitle = "键盘快捷键方案",
            metricLabel = "返回上一页",
            metricValue = "Alt + Left",
            minActiveFrames1x = 10,
        ),
        TransitionCase(
            preset = MochiPageTransition.MaterialContainerTransform,
            useSourceCard = true,
            label = "MaterialContainerTransform（配 mochiNavSource，零回弹 smooth 480ms + 轻量遮罩）",
            accent = Color(0xFF047857),
            detailTitle = "离线资源清单",
            metricLabel = "字体子集",
            metricValue = "11.2 MB",
            minActiveFrames1x = 18,
        ),
        TransitionCase(
            preset = MochiPageTransition.MaterialContainerTransform,
            useSourceCard = false,
            label = "MaterialContainerTransform（无源回退，28dp G2 容器展开，无黑遮罩闪烁）",
            accent = Color(0xFF1D4ED8),
            detailTitle = "依赖签名摘要",
            metricLabel = "已验证包",
            metricValue = "42 个",
            minActiveFrames1x = 18,
        ),
    )

    private val mochiNewCases = listOf(
        TransitionCase(
            preset = MochiPageTransition.MochiDepthPush,
            useSourceCard = false,
            label = "MochiDepthPush（景深侧推：顶层 26dp G2 推入，底层 0.93x 退让 12% + 圆角压暗）",
            accent = Color(0xFF2563EB),
            detailTitle = "着色器预热缓存",
            metricLabel = "已编译程序",
            metricValue = "18 个",
            minActiveFrames1x = 15,
        ),
        TransitionCase(
            preset = MochiPageTransition.MochiCardLift,
            useSourceCard = true,
            label = "MochiCardLift（配 mochiNavSource：Present 微弹性抬升展开，Page 无回弹收拢）",
            accent = Color(0xFF7C3AED),
            detailTitle = "触控采样诊断",
            metricLabel = "报点率",
            metricValue = "240 Hz",
            minActiveFrames1x = 15,
        ),
        TransitionCase(
            preset = MochiPageTransition.MochiCardLift,
            useSourceCard = false,
            label = "MochiCardLift（无源回退：28dp G2 卡片自 +56dp / 0.92x 抬升，底层 0.95x 退缩）",
            accent = Color(0xFF6D28D9),
            detailTitle = "输入滤波管线",
            metricLabel = "跟手常数",
            metricValue = "32 ms",
            minActiveFrames1x = 15,
        ),
        TransitionCase(
            preset = MochiPageTransition.MochiBottomPush,
            useSourceCard = false,
            label = "MochiBottomPush（底部上推：26dp 顶圆角整幅上推，底层上移 22% / 0.96x，支持下拉返回）",
            accent = Color(0xFF0D9488),
            detailTitle = "音频输出路由",
            metricLabel = "输出接口",
            metricValue = "USB-C DAC",
            minActiveFrames1x = 15,
        ),
        TransitionCase(
            preset = MochiPageTransition.MochiBlurFade,
            useSourceCard = false,
            label = "MochiBlurFade（柔焦交叉：底层 1.0x 不透明 + 14dp 钳位散焦，顶层 1.025x 凝聚显出）",
            accent = Color(0xFFDB2777),
            detailTitle = "色彩管理配置",
            metricLabel = "目标色域",
            metricValue = "Display P3",
            minActiveFrames1x = 15,
        ),
    )

    @Test
    fun materialAndNewMochiTransitionsRenderClean9FrameEnterAndExitFilmstripsWithoutBackdropFlash() {
        runSuiteForTheme(dark = false)
        runSuiteForTheme(dark = true)
    }

    @Test
    fun mochiBottomPushSupportsDownwardSwipeDismissAndMochiPageClampBlurCachesCleanly() {
        val prevLevel = MochiGraphics.level
        lateinit var nav: MochiNavigator
        val scene = ImageComposeScene(width = 240, height = 320, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    nav = rememberMochiNavigator("root")
                    VerificationStage(
                        navigator = nav,
                        spec = mochiNewCases[3], // MochiBottomPush
                    )
                }
            }
        }

        try {
            var nowMs = 0L
            fun step(deltaMs: Long = 16L) {
                nowMs += deltaMs
                Snapshot.sendApplyNotifications()
                scene.render(nowMs * 1_000_000L).close()
            }

            repeat(5) { step() }

            // 1. 验证 MochiBottomPush 打开后可通过页面内未消费向下拖动跟手收起
            nav.push("detail/bottom", MochiPageTransition.MochiBottomPush)
            repeat(60) { step() }
            assertEquals("detail/bottom", nav.current)

            scene.sendPointerEvent(
                eventType = PointerEventType.Press,
                position = Offset(120f, 90f),
                timeMillis = nowMs + 4L,
                type = PointerType.Touch,
                buttons = PointerButtons(isPrimaryPressed = true),
                button = PointerButton.Primary,
            )
            step()
            for (i in 1..8) {
                scene.sendPointerEvent(
                    eventType = PointerEventType.Move,
                    position = Offset(120f, 90f + i * 20f),
                    timeMillis = nowMs + 8L,
                    type = PointerType.Touch,
                    buttons = PointerButtons(isPrimaryPressed = true),
                    button = PointerButton.Primary,
                )
                step()
            }
            val draggedProgress = nav.entries.last().progress.value
            assertTrue("MochiBottomPush 下拉应实时降低页面打开进度（实测 $draggedProgress）", draggedProgress < 0.85f)
            scene.sendPointerEvent(
                eventType = PointerEventType.Release,
                position = Offset(120f, 250f),
                timeMillis = nowMs + 8L,
                type = PointerType.Touch,
                buttons = PointerButtons(isPrimaryPressed = false),
                button = PointerButton.Primary,
            )
            repeat(65) { step() }
            assertEquals(listOf("root"), nav.backStack)

            // 2. 验证边缘钳位模糊缓存分档零重复分配，且极小半径时自动归零不产生残余滤镜
            assertNull(mochiPageClampBlur(0f))
            assertNull(mochiPageClampBlur(0.5f))
            val b1 = mochiPageClampBlur(10f)
            val b2 = mochiPageClampBlur(10.2f)
            assertNotNull(b1)
            assertTrue("同档模糊半径应复用缓存实例避免每帧分配", b1 === b2)
            MochiGraphics.level = MochiGraphicsLevel.Extra
            nav.push("detail/blur-extra", MochiPageTransition.MochiBlurFade)
            repeat(60) { step() }
            assertEquals("detail/blur-extra", nav.current)
            assertTrue(nav.pop())
            repeat(60) { step() }
            assertEquals(listOf("root"), nav.backStack)
        } finally {
            MochiGraphics.level = prevLevel
            scene.close()
        }
    }

    private fun runSuiteForTheme(dark: Boolean) {
        val dispatcher = NavigationEventDispatcher()
        val owner = object : NavigationEventDispatcherOwner {
            override val navigationEventDispatcher: NavigationEventDispatcher = dispatcher
        }
        val backInput = Nav25BackInput()
        dispatcher.addInput(backInput)

        lateinit var nav: MochiNavigator
        var activeCase by mutableStateOf(materialSharedAxisCases.first())
        val scheme = if (dark) darkColorScheme().withPureBlackDark(true) else lightColorScheme()

        val scene = ImageComposeScene(width = 240, height = 320, density = Density(1f)) {
            CompositionLocalProvider(
                LocalNavigationEventDispatcherOwner provides owner,
                LocalMochiReduceMotion provides false,
            ) {
                MochiTheme(colors = scheme, systemBarAppearance = false) {
                    nav = rememberMochiNavigator("root")
                    VerificationStage(
                        navigator = nav,
                        spec = activeCase,
                    )
                }
            }
        }

        try {
            var clockNs = 0L
            fun stepFrame(capture: Boolean = false): BufferedImage? {
                Snapshot.sendApplyNotifications()
                clockNs += 16_000_000L
                return if (capture) {
                    val bytes = scene.render(clockNs).use { img ->
                        checkNotNull(img.encodeToData(EncodedImageFormat.PNG)).bytes
                    }
                    ImageIO.read(ByteArrayInputStream(bytes))
                } else {
                    scene.render(clockNs).close()
                    null
                }
            }

            repeat(5) { stepFrame() }

            fun verifyCase(tc: TransitionCase): CapturedRowPair {
                activeCase = tc
                nav.popTo(0)
                nav.durationScale = 1f
                repeat(12) { stepFrame() }
                val rootStartImg = checkNotNull(stepFrame(capture = true))
                val startLum = meanLuminance(rootStartImg)

                val fromKey = if (tc.useSourceCard) "nav25-source-card" else null

                // 1) 1x 常速推入：统计真实帧数并校验无闪黑/无空底异常跌落
                nav.push("detail/${tc.preset.name}", tc.preset, from = fromKey)
                Snapshot.sendApplyNotifications()
                val entry1x = nav.entries.last()
                var activeFrames1x = 0
                val enter1xImages = ArrayList<Pair<Float, BufferedImage>>(48)
                enter1xImages += 0f to rootStartImg
                for (i in 0 until 90) {
                    val img = checkNotNull(stepFrame(capture = true))
                    val p = entry1x.progress.value.coerceIn(0f, 1f)
                    if (p in 0.01f..0.985f) activeFrames1x++
                    enter1xImages += p to img
                    if (!nav.isTransitioning && p >= 0.999f && i > 8) break
                }
                assertEquals("${tc.label} 推入应收敛到 1f", 1f, entry1x.progress.value, 1e-3f)
                assertTrue(
                    "${tc.label} 1x 有效可见过渡帧数 ($activeFrames1x) 不应过快一闪而过（要求 >= ${tc.minActiveFrames1x} 帧）",
                    activeFrames1x >= tc.minActiveFrames1x,
                )
                val detailEndImg = enter1xImages.last().second
                val endLum = meanLuminance(detailEndImg)
                assertNoFlashInSequence(
                    label = "${tc.label} [dark=$dark enter]",
                    preset = tc.preset,
                    dark = dark,
                    frames = enter1xImages.map { it.second },
                    startLum = startLum,
                    endLum = endLum,
                )

                // 2) 1x 常速预测性返回跟手与取消恢复（对齐 v0.3.0：手势驱动 entry.back / slideProgress，取消后 back 归零）
                backInput.start()
                repeat(2) { stepFrame() }
                backInput.progress(0.45f)
                repeat(6) { stepFrame() }
                val effectiveBackProgress = slideProgress(entry1x)
                assertTrue(
                    "${tc.label} 预测性返回应驱动跟手进度回退（实测 effective=$effectiveBackProgress, back=${entry1x.back.value}）",
                    effectiveBackProgress < 0.88f,
                )
                backInput.cancel()
                repeat(55) { stepFrame() }
                assertEquals("${tc.label} 预测性返回取消后 back 应归零", 0f, entry1x.back.value, 1e-3f)
                assertEquals("${tc.label} 预测性返回取消后应恢复 1f", 1f, entry1x.progress.value, 1e-3f)

                // 3) 1x 常速退出：校验无闪底
                val exit1xImages = ArrayList<Pair<Float, BufferedImage>>(48)
                exit1xImages += 1f to checkNotNull(stepFrame(capture = true))
                assertTrue(nav.pop())
                for (i in 0 until 90) {
                    val img = checkNotNull(stepFrame(capture = true))
                    val p = if (entry1x in nav.entries) entry1x.progress.value.coerceIn(0f, 1f) else 0f
                    exit1xImages += p to img
                    if (!nav.isTransitioning && nav.backStack.size == 1 && i > 8) break
                }
                assertEquals(listOf("root"), nav.backStack)
                assertNoFlashInSequence(
                    label = "${tc.label} [dark=$dark exit]",
                    preset = tc.preset,
                    dark = dark,
                    frames = exit1xImages.map { it.second },
                    startLum = endLum,
                    endLum = startLum,
                )

                // 4) 中途反向打断连续衔接校验
                nav.push("detail/${tc.preset.name}", tc.preset, from = fromKey)
                Snapshot.sendApplyNotifications()
                val interruptEntry = nav.entries.last()
                var midP = 0f
                for (i in 0 until 45) {
                    stepFrame()
                    val cur = interruptEntry.progress.value
                    if (cur in 0.28f..0.75f) {
                        midP = cur
                        break
                    }
                }
                assertTrue("${tc.label} 应捕获推入中段进度（实测 $midP）", midP in 0.24f..0.80f)
                assertTrue(nav.pop())
                stepFrame()
                val nextP = if (interruptEntry in nav.entries) interruptEntry.progress.value else 0f
                assertTrue(
                    "${tc.label} 中途打断首帧应从 $midP 连续折返（实测 $nextP）",
                    abs(nextP - midP) < 0.18f,
                )
                repeat(65) { stepFrame() }
                assertEquals(listOf("root"), nav.backStack)

                // 5) 用 2.5x 慢放采集更细腻的高密度进入 9 帧 + 返回 9 帧分镜图供人工逐帧查验
                nav.durationScale = 2.5f
                repeat(8) { stepFrame() }
                val slowStart = checkNotNull(stepFrame(capture = true))
                nav.push("detail/${tc.preset.name}", tc.preset, from = fromKey)
                Snapshot.sendApplyNotifications()
                val slowEntry = nav.entries.last()
                val slowEnter = ArrayList<CapturedAnimFrame>(120)
                slowEnter += CapturedAnimFrame(0f, slowStart)
                for (i in 0 until 180) {
                    val img = checkNotNull(stepFrame(capture = true))
                    val p = slowEntry.progress.value.coerceIn(0f, 1f)
                    slowEnter += CapturedAnimFrame(p, img)
                    if (!nav.isTransitioning && p >= 0.999f && i > 12) {
                        slowEnter += CapturedAnimFrame(1f, checkNotNull(stepFrame(capture = true)))
                        break
                    }
                }

                val slowExit = ArrayList<CapturedAnimFrame>(120)
                slowExit += CapturedAnimFrame(1f, slowEnter.last().image)
                assertTrue(nav.pop())
                for (i in 0 until 180) {
                    val img = checkNotNull(stepFrame(capture = true))
                    val p = if (slowEntry in nav.entries) slowEntry.progress.value.coerceIn(0f, 1f) else 0f
                    slowExit += CapturedAnimFrame(p, img)
                    if (!nav.isTransitioning && nav.backStack.size == 1 && i > 12) {
                        slowExit += CapturedAnimFrame(0f, checkNotNull(stepFrame(capture = true)))
                        break
                    }
                }
                nav.durationScale = 1f

                val themeTag = if (dark) "深色纯黑画布" else "浅色分组画布"
                return CapturedRowPair(
                    enterRow = StripRow(
                        title = "${tc.label} — 进入 9 帧 [$themeTag]",
                        subtitle = "1x 实测有效过渡帧: $activeFrames1x 帧（约 ${activeFrames1x * 16}ms）",
                        frames = pickFrames(slowEnter, enterTargets),
                        labels = enterLabels,
                    ),
                    exitRow = StripRow(
                        title = "${tc.label} — 返回 9 帧 [$themeTag]",
                        subtitle = "pop() 反向收敛全过程",
                        frames = pickFrames(slowExit, exitTargets),
                        labels = exitLabels,
                    ),
                )
            }

            val sharedAxisPairs = materialSharedAxisCases.map(::verifyCase)
            val fadeContainerPairs = materialFadeAndContainerCases.map(::verifyCase)
            val mochiPairs = mochiNewCases.map(::verifyCase)

            if (!dark) {
                writeNav25Sheet(
                    fileName = "01-material-shared-axis-light.png",
                    sheetTitle = "BRIEF25 Material 3 共享轴（Shared Axis X / Y / Z）进入与返回各 9 帧逐帧长图 [浅色]",
                    rows = sharedAxisPairs.flatMap { listOf(it.enterRow, it.exitRow) },
                )
                writeNav25Sheet(
                    fileName = "02-material-fade-container-light.png",
                    sheetTitle = "BRIEF25 Material 3 FadeThrough / Fade / ContainerTransform 进入与返回各 9 帧逐帧长图 [浅色]",
                    rows = fadeContainerPairs.flatMap { listOf(it.enterRow, it.exitRow) },
                )
                writeNav25Sheet(
                    fileName = "04-mochi-new-presets-light.png",
                    sheetTitle = "BRIEF25 新增四种 Mochi 化转场预设进入与返回各 9 帧逐帧长图 [浅色]",
                    rows = mochiPairs.flatMap { listOf(it.enterRow, it.exitRow) },
                )
            } else {
                writeNav25Sheet(
                    fileName = "03-material-all-dark.png",
                    sheetTitle = "BRIEF25 Material 3 全部转场预设进入与返回各 9 帧逐帧长图 [纯黑深色模式防闪黑核验]",
                    rows = (sharedAxisPairs + fadeContainerPairs).flatMap { listOf(it.enterRow, it.exitRow) },
                )
                writeNav25Sheet(
                    fileName = "05-mochi-new-presets-dark.png",
                    sheetTitle = "BRIEF25 新增四种 Mochi 化转场预设进入与返回各 9 帧逐帧长图 [纯黑深色模式核验]",
                    rows = mochiPairs.flatMap { listOf(it.enterRow, it.exitRow) },
                )
            }
        } finally {
            dispatcher.removeInput(backInput)
            scene.close()
        }
    }

    private fun pickFrames(captured: List<CapturedAnimFrame>, targets: List<Float>): List<BufferedImage> =
        targets.mapIndexed { idx, target ->
            when (idx) {
                0 -> captured.first().image
                targets.lastIndex -> captured.last().image
                else -> captured.minBy { abs(it.progress - target) }.image
            }
        }

    private fun meanLuminance(img: BufferedImage): Float {
        var sum = 0.0
        var count = 0
        for (y in 0 until img.height step 4) {
            for (x in 0 until img.width step 4) {
                val rgb = img.getRGB(x, y)
                val r = ((rgb ushr 16) and 0xFF) / 255.0
                val g = ((rgb ushr 8) and 0xFF) / 255.0
                val b = (rgb and 0xFF) / 255.0
                sum += 0.2126 * r + 0.7152 * g + 0.0722 * b
                count++
            }
        }
        return (sum / count.coerceAtLeast(1)).toFloat()
    }

    private fun assertNoFlashInSequence(
        label: String,
        preset: MochiPageTransition,
        dark: Boolean,
        frames: List<BufferedImage>,
        startLum: Float,
        endLum: Float,
    ) {
        val minEndpoint = min(startLum, endLum)
        for ((idx, img) in frames.withIndex()) {
            val lum = meanLuminance(img)
            if (!dark) {
                // 浅色模式下任何一帧均不得跌入黑底或深灰遮罩（此前 MaterialContainerTransform 与双 0 alpha 会引发大幅亮度跳变）
                val allowedDip = if (preset == MochiPageTransition.MochiDepthPush ||
                    preset == MochiPageTransition.MochiCardLift ||
                    preset == MochiPageTransition.MochiBottomPush
                ) {
                    0.16f
                } else {
                    0.10f
                }
                assertTrue(
                    "$label 第 $idx 帧平均亮度 ($lum) 低于允许下限 (${minEndpoint - allowedDip})，存在闪暗/露黑风险",
                    lum >= minEndpoint - allowedDip,
                )
                // 四角与边缘不得出现纯黑 #000000 衬底像素
                val cornerRgb = img.getRGB(2, 2) and 0xFFFFFF
                assertTrue("$label 第 $idx 帧左上角出现纯黑底色像素", cornerRgb != 0x000000)
            } else {
                // 纯黑深色模式下：容器变形与缩退/柔焦转场（MaterialContainerTransform 与 4 种新 Mochi 预设）
                // 绝不允许整屏卡片与顶栏同时消失跌成接近 0 的全黑空帧；FadeThrough、SharedAxis 与实色先行遮底的 MaterialFade 在纯黑页面画布上执行无重影交接。
                val usesCanvasOutThenIn = preset == MochiPageTransition.MaterialFadeThrough ||
                    preset == MochiPageTransition.MaterialFade ||
                    preset == MochiPageTransition.MaterialSharedAxisX ||
                    preset == MochiPageTransition.MaterialSharedAxisY ||
                    preset == MochiPageTransition.MaterialSharedAxisZ
                if (!usesCanvasOutThenIn) {
                    assertTrue(
                        "$label 第 $idx 帧在深色模式下平均亮度异常跌至 $lum（起点 $startLum，终点 $endLum），疑似全空闪黑帧",
                        lum >= minEndpoint * 0.45f,
                    )
                }
            }
        }
    }

    private fun writeNav25Sheet(fileName: String, sheetTitle: String, rows: List<StripRow>) {
        if (rows.isEmpty()) return
        val cwd = File(System.getProperty("user.dir") ?: return)
        val repoRoot = if (File(cwd, "settings.gradle.kts").isFile) cwd else cwd.parentFile ?: return
        val outDir = File(repoRoot, "artifacts/nav25").apply { mkdirs() }

        val firstFrame = rows.first().frames.first()
        val frameW = firstFrame.width
        val frameH = firstFrame.height
        val cols = 9
        val outerPad = 22
        val colGap = 10
        val sheetHeaderH = 48
        val rowHeaderH = 42
        val labelH = 20
        val rowGap = 16

        val totalW = outerPad * 2 + cols * frameW + (cols - 1) * colGap
        val rowTotalH = rowHeaderH + labelH + frameH + rowGap
        val totalH = outerPad * 2 + sheetHeaderH + rows.size * rowTotalH - rowGap

        val canvas = BufferedImage(totalW, totalH, BufferedImage.TYPE_INT_RGB)
        val g = canvas.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB)
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)

        g.color = AwtColor(20, 22, 26)
        g.fillRect(0, 0, totalW, totalH)

        val availableFonts = GraphicsEnvironment.getLocalGraphicsEnvironment().availableFontFamilyNames.toSet()
        val fontName = listOf("Microsoft YaHei UI", "Microsoft YaHei", "PingFang SC", "SansSerif")
            .firstOrNull { it in availableFonts } ?: AwtFont.SANS_SERIF

        g.font = AwtFont(fontName, AwtFont.BOLD, 20)
        g.color = AwtColor(244, 246, 250)
        g.drawString(sheetTitle, outerPad, outerPad + 26)

        var y = outerPad + sheetHeaderH
        for (row in rows) {
            g.font = AwtFont(fontName, AwtFont.BOLD, 15)
            g.color = AwtColor(236, 240, 247)
            g.drawString(row.title, outerPad, y + 18)

            g.font = AwtFont(fontName, AwtFont.PLAIN, 12)
            g.color = AwtColor(156, 164, 178)
            g.drawString(row.subtitle, outerPad, y + 35)

            val labelY = y + rowHeaderH
            val imgY = labelY + labelH
            for (c in 0 until min(cols, row.frames.size)) {
                val x = outerPad + c * (frameW + colGap)
                g.font = AwtFont(fontName, AwtFont.BOLD, 12)
                g.color = AwtColor(198, 206, 220)
                g.drawString(row.labels.getOrElse(c) { "" }, x + 2, labelY + 14)
                g.drawImage(row.frames[c], x, imgY, frameW, frameH, null)
                g.color = AwtColor(58, 63, 74)
                g.stroke = BasicStroke(1f)
                g.drawRect(x, imgY, frameW - 1, frameH - 1)
            }
            y += rowTotalH
        }
        g.dispose()
        ImageIO.write(canvas, "PNG", File(outDir, fileName))
    }

    private class Nav25BackInput : NavigationEventInput() {
        fun start() = dispatchOnBackStarted(NavigationEvent())
        fun progress(p: Float) = dispatchOnBackProgressed(NavigationEvent(progress = p))
        fun cancel() = dispatchOnBackCancelled()
    }

    @Composable
    private fun VerificationStage(navigator: MochiNavigator, spec: TransitionCase) {
        val pageBg = MochiDefaults.groupedBackground()
        val cardColor = MochiDefaults.groupedContainer()
        val cardShape = MochiRoundedRectangle(MochiListDefaults.SectionCorner)

        MochiNavHost(
            navigator = navigator,
            modifier = Modifier.fillMaxSize(),
        ) { route ->
            val entry = LocalMochiNavEntry.current
            SideEffect {
                entry?.pageBackground = pageBg
            }
            if (route == "root") {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(pageBg)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "页面切换预设",
                        style = MochiTheme.textStyles.titleSmall,
                        color = MochiTheme.colorScheme.onSurface,
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .mochiNavSource(
                                key = "nav25-source-card",
                                cornerRadius = MochiListDefaults.SectionCorner,
                                color = cardColor,
                            )
                            .background(cardColor, cardShape)
                            .clickable {
                                val fromKey = if (spec.useSourceCard) "nav25-source-card" else null
                                navigator.push("detail/${spec.preset.name}", spec.preset, from = fromKey)
                            }
                            .padding(12.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(32.dp)
                                    .background(spec.accent, CircleShape),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = spec.detailTitle,
                                    style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.SemiBold),
                                    color = MochiTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${spec.metricLabel}：${spec.metricValue}",
                                    style = MochiTheme.textStyles.labelSmall,
                                    color = MochiTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    MochiListSection {
                        MochiListRow(title = "渲染管线", value = "Skia Direct3D")
                        MochiListRow(title = "中断支持", value = "已开启")
                        MochiListRow(title = "预测性返回", value = "已开启")
                    }
                }
            } else {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(pageBg),
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .background(spec.accent)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = spec.detailTitle,
                            style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                        )
                        Text(
                            text = spec.preset.name.take(14),
                            style = MochiTheme.textStyles.labelSmall,
                            color = Color.White.copy(alpha = 0.90f),
                        )
                    }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MochiListSection {
                            MochiListRow(title = spec.metricLabel, value = spec.metricValue)
                            MochiListRow(title = "曲线类型", value = "临界阻尼弹簧")
                        }
                        MochiSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MochiRoundedRectangle(12.dp),
                            color = cardColor,
                        ) {
                            Text(
                                text = "转场中途可随时反向打断并保持速度连续",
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
