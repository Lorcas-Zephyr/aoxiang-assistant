// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.NavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import java.awt.image.BufferedImage
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiScrollEdge
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiTopBarStyle
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.window.MochiDesktopTopBar
import ui.feice.mochi.window.MochiDesktopTopBarScaffold
import ui.feice.mochi.window.mochiKeyboardBackShortcut
import ui.feice.mochi.window.mochiMouseBackButton
import ui.feice.mochi.window.rememberMochiWindowBackState

@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class DesktopPageTransitionsTest {
    @Test
    fun desktopDefaultIsIosPushWithoutFallbackCornersAndOptionalDesktopVerticalRemainsAvailable() {
        assertEquals(MochiPageTransition.IosPush, MochiPageTransition.PlatformDefault)
        assertFalse(platformUsesSlideFallbackCorner)

        val sceneW = 540
        val sceneH = 360
        val topBarH = 46
        var hostLeftPx = 80
        val rootPageBg = Color(0xFFF2F3F7)
        val childPageBg = Color(0xFFEAF1FB)
        val childHeaderAccent = Color(0xFF1E5EFF)

        lateinit var nav: MochiNavigator
        var defaultTransitionFromTheme: MochiPageTransition? = null

        val scene = ImageComposeScene(width = sceneW, height = sceneH, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(
                    colors = lightColorScheme(),
                    materials = MochiMaterials(scrollEdge = MochiScrollEdge(style = MochiTopBarStyle.Frosted)),
                    systemBarAppearance = false,
                ) {
                    defaultTransitionFromTheme = MochiNavDefaults.defaultTransition()
                    nav = rememberMochiNavigator("overview")
                    DesktopVerticalStage(
                        navigator = nav,
                        defaultTransition = MochiPageTransition.DesktopVertical,
                        rootPageBg = rootPageBg,
                        childPageBg = childPageBg,
                        childHeaderAccent = childHeaderAccent,
                        topBarHeightDp = topBarH,
                        onMeasureHostLeft = { hostLeftPx = it },
                    )
                }
            }
        }

        try {
            var clock = 0L
            fun stepFrame(): BufferedImage {
                Snapshot.sendApplyNotifications()
                clock += 16_000_000L
                return Trans18FilmstripWriter.captureBufferedImage(scene, clock)
            }

            // 预热静止根页
            val settledRoot = run {
                repeat(4) { stepFrame() }
                stepFrame()
            }
            assertEquals(MochiPageTransition.IosPush, defaultTransitionFromTheme)

            // 使用 3× 慢放捕获足够稠密的真实弹簧中间帧，同时验证 durationScale
            nav.durationScale = 3f
            nav.push("pipeline-detail")
            Snapshot.sendApplyNotifications()

            val pushEntry = nav.entries.last()
            assertEquals(MochiPageTransition.DesktopVertical, nav.effectiveTransition(pushEntry))

            val pushFrames = ArrayList<CapturedAnimFrame>(96)
            pushFrames += CapturedAnimFrame(0f, settledRoot)

            var checkedOutgoingPhase = false
            var checkedIncomingPhase = false
            for (frameIdx in 0 until 130) {
                val img = stepFrame()
                val p = pushEntry.progress.value.coerceIn(0f, 1f)
                pushFrames += CapturedAnimFrame(p, img)

                // 任意帧顶栏均不被向上偏移的进入页越界污染
                val topBarSample = Color(img.getRGB(hostLeftPx + 160, 10))
                assertFalse(
                    "顶栏区域不得被进入页内容越界覆盖 (p=$p): $topBarSample",
                    isCloseColor(topBarSample, childHeaderAccent, tolerance = 0.12f),
                )

                if (!checkedOutgoingPhase && p in 0.14f..0.30f) {
                    checkedOutgoingPhase = true
                    // 前 ~35% 仅旧页向下微移淡出，新页尚未淡入（整窗内无任何子页亮蓝横幅像素，绝不双页重叠）
                    var blueFound = false
                    for (sy in (topBarH + 2) until (topBarH + 72) step 4) {
                        val sample = Color(img.getRGB(hostLeftPx + 40, sy))
                        if (sample.blue - sample.red > 0.20f) {
                            blueFound = true
                            break
                        }
                    }
                    assertFalse("DesktopVertical 前 35% 退场期新页必须保持透明不重叠 (p=$p)", blueFound)
                }

                if (!checkedIncomingPhase && p in 0.56f..0.78f) {
                    checkedIncomingPhase = true
                    // 后半程旧页已完全净空，新页从上方 -24dp 下落淡入，左右两侧 100% 直角贴合侧栏与窗口右缘、不缩放底层
                    val midEdgeY = topBarH + 100
                    val leftEdge = Color(img.getRGB(hostLeftPx + 2, midEdgeY))
                    val rightEdge = Color(img.getRGB(sceneW - 2, midEdgeY))
                    val centerBg = Color(img.getRGB(sceneW - 24, sceneH - 12))
                    assertColorApprox("桌面纵向共享轴左缘直角贴合侧栏且无缩放黑边", centerBg, leftEdge, 0.04f)
                    assertColorApprox("桌面纵向共享轴右缘直角贴合窗口右缘且无缩放黑边", centerBg, rightEdge, 0.04f)
                }

                if (!nav.isTransitioning && p >= 0.999f && frameIdx > 12) {
                    // 再推进数帧让顶栏 MochiBlurText 面包屑彻底收束落定
                    repeat(10) { pushFrames += CapturedAnimFrame(1f, stepFrame()) }
                    break
                }
            }

            assertTrue("推入前段应命中旧页单独淡出校验帧", checkedOutgoingPhase)
            assertTrue("推入后段应命中新页单独下落淡入校验帧", checkedIncomingPhase)
            assertEquals(1f, pushEntry.progress.value, 1e-3f)

            // 现执行返回（Pop）：验证完全落定态顶部色带直角贴合顶栏下沿，且返回方向按 push/pop 对称向上退出
            val settledChild = stepFrame()
            assertColorApprox("落定态子页左上角直角贴合顶栏下沿", childHeaderAccent, Color(settledChild.getRGB(hostLeftPx + 2, topBarH + 2)), 0.04f)
            assertColorApprox("落定态子页右上角直角贴合窗口右缘", childHeaderAccent, Color(settledChild.getRGB(sceneW - 2, topBarH + 2)), 0.04f)
            val popFrames = ArrayList<CapturedAnimFrame>(96)
            popFrames += CapturedAnimFrame(1f, settledChild)

            assertTrue(nav.pop())
            Snapshot.sendApplyNotifications()

            var checkedMidPopCleared = false
            for (frameIdx in 0 until 130) {
                val img = stepFrame()
                val p = if (pushEntry in nav.entries) pushEntry.progress.value.coerceIn(0f, 1f) else 0f
                popFrames += CapturedAnimFrame(p, img)

                val topBarSample = Color(img.getRGB(hostLeftPx + 160, 10))
                assertFalse(
                    "返回期间顶栏区域同样不得被上移退出的子页污染 (p=$p): $topBarSample",
                    isCloseColor(topBarSample, childHeaderAccent, tolerance = 0.12f),
                )

                if (!checkedMidPopCleared && p in 0.25f..0.55f) {
                    checkedMidPopCleared = true
                    // 返回过 35%（p <= 0.65）后子页已彻底向上淡出净空，整窗内不再残留子页亮蓝横幅，仅根页自下方微升显出
                    var blueRemaining = false
                    for (sy in (topBarH + 2) until (topBarH + 72) step 4) {
                        val sample = Color(img.getRGB(hostLeftPx + 40, sy))
                        if (sample.blue - sample.red > 0.20f) {
                            blueRemaining = true
                            break
                        }
                    }
                    assertFalse("返回后半程顶层子页必须已彻底淡出净空、不与回显根页重叠 (p=$p)", blueRemaining)
                }

                if (!nav.isTransitioning && nav.entries.size == 1) {
                    repeat(10) { popFrames += CapturedAnimFrame(0f, stepFrame()) }
                    break
                }
            }

            assertTrue("返回后半程应命中子页净空校验帧", checkedMidPopCleared)
            assertEquals(listOf("overview"), nav.backStack)

            Trans18FilmstripWriter.writeFilmstripSheetIfConfigured(
                fileName = "05-desktop-vertical-non-overlap-frames.jpg",
                sheetTitle = "BRIEF20 桌面纵向共享轴不重叠转场（DesktopVertical Push & Pop 对称五帧）",
                rows = listOf(
                    FilmstripRow(
                        title = "DesktopVertical — Push（旧页前 35% 下移 24dp 淡出，新页自 -24dp 下落淡入）",
                        subtitle = "0% / 25% / 50% / 75% / 100%   全程零双页重叠，顶栏静止仅做标题模糊过渡，直角 0px、底层 1.0x 不缩放",
                        frames = Trans18FilmstripWriter.pickFiveFrames(pushFrames, listOf(0f, 0.25f, 0.50f, 0.75f, 1f)),
                    ),
                    FilmstripRow(
                        title = "DesktopVertical — Pop（对称返回：子页前 35% 上移 -24dp 淡出，上级页自 +24dp 微升淡入）",
                        subtitle = "0%（返回起点） / 25% / 50% / 75% / 100%（回到根页）   对称反向不重叠，顶栏面包屑平滑模糊回退",
                        frames = Trans18FilmstripWriter.pickFiveFrames(popFrames, listOf(1f, 0.75f, 0.50f, 0.25f, 0f)),
                    ),
                ),
                subdir = "artifacts/nav20",
            )
        } finally {
            scene.close()
        }
    }

    @Test
    fun predictiveBackMouseBackButtonAndAltLeftDriveSameVerticalTransitionOnDesktop() {
        val dispatcher = NavigationEventDispatcher()
        val owner = object : NavigationEventDispatcherOwner {
            override val navigationEventDispatcher: NavigationEventDispatcher = dispatcher
        }
        val predictiveInput = TestPredictiveNavigationInput()
        dispatcher.addInput(predictiveInput)

        val focusRequester = FocusRequester()
        lateinit var nav: MochiNavigator

        val scene = ImageComposeScene(width = 480, height = 320, density = Density(1f)) {
            CompositionLocalProvider(
                LocalNavigationEventDispatcherOwner provides owner,
                LocalMochiReduceMotion provides false,
            ) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    val backState = rememberMochiWindowBackState()
                    nav = rememberMochiNavigator("overview")
                    LaunchedEffect(Unit) { focusRequester.requestFocus() }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .focusRequester(focusRequester)
                            .focusable()
                            .mochiKeyboardBackShortcut { backState.navigateBack() }
                            .mochiMouseBackButton { backState.navigateBack() },
                    ) {
                        DesktopVerticalStage(
                            navigator = nav,
                            rootPageBg = Color(0xFFF2F3F7),
                            childPageBg = Color(0xFFEAF1FB),
                            childHeaderAccent = Color(0xFF1E5EFF),
                            topBarHeightDp = 46,
                        )
                    }
                }
            }
        }

        try {
            var clock = 0L
            fun stepFrames(count: Int = 1) {
                repeat(count) {
                    Snapshot.sendApplyNotifications()
                    clock += 16_000_000L
                    scene.render(clock).close()
                }
            }

            fun pushAndSettleChild() {
                nav.push("pipeline-detail")
                stepFrames(55)
                assertEquals(listOf("overview", "pipeline-detail"), nav.backStack)
                assertEquals(1f, nav.entries.last().progress.value, 1e-3f)
            }

            stepFrames(5)

            // 1. 预测性返回手势进度实时驱动桌面默认 IosPush 可见进度，取消后弹回 1f，再次拖动并提交后连续退出
            pushAndSettleChild()
            val entry1 = nav.entries.last()
            assertEquals(MochiPageTransition.IosPush, nav.effectiveTransition(entry1))
            predictiveInput.start()
            stepFrames(2)
            predictiveInput.progress(0.42f)
            stepFrames(4)
            assertTrue(
                "预测性返回手势应实时驱动侧推可见进度下降（实测 ${slideProgress(entry1)}）",
                slideProgress(entry1) in 0.50f..0.70f,
            )
            predictiveInput.cancel()
            stepFrames(45)
            assertEquals("取消预测性返回后应恢复到完全打开态", 1f, slideProgress(entry1), 1e-3f)

            predictiveInput.start()
            stepFrames(2)
            predictiveInput.progress(0.48f)
            stepFrames(4)
            val midBeforeCommit = slideProgress(entry1)
            assertTrue(midBeforeCommit < 0.70f)
            predictiveInput.complete()
            stepFrames(2)
            assertTrue("提交预测性返回后应从当前侧推位置连续收起，不得跳回 1f", slideProgress(entry1) <= midBeforeCommit + 0.02f)
            stepFrames(45)
            assertEquals(listOf("overview"), nav.backStack)

            // 2. 鼠标侧边后退键（PointerButton.Back）触发同一套 DesktopVertical 纵向退出
            pushAndSettleChild()
            val entry2 = nav.entries.last()
            scene.sendPointerEvent(
                eventType = PointerEventType.Press,
                position = Offset(260f, 180f),
                buttons = PointerButtons(isBackPressed = true),
                button = PointerButton.Back,
                type = PointerType.Mouse,
            )
            scene.sendPointerEvent(
                eventType = PointerEventType.Release,
                position = Offset(260f, 180f),
                buttons = PointerButtons(),
                button = PointerButton.Back,
                type = PointerType.Mouse,
            )
            stepFrames(6)
            assertTrue("鼠标侧键应启动纵向退出动画（closing=true，progress 递减）", entry2.closing && entry2.progress.value < 0.95f)
            stepFrames(50)
            assertEquals(listOf("overview"), nav.backStack)

            // 3. Alt+← 桌面快捷键触发同一套 DesktopVertical 纵向退出
            pushAndSettleChild()
            val entry3 = nav.entries.last()
            val altLeft = KeyEvent(
                key = Key.DirectionLeft,
                type = KeyEventType.KeyDown,
                isAltPressed = true,
            )
            assertTrue(scene.sendKeyEvent(altLeft))
            stepFrames(6)
            assertTrue("Alt+← 应启动纵向退出动画（closing=true，progress 递减）", entry3.closing && entry3.progress.value < 0.95f)
            stepFrames(50)
            assertEquals(listOf("overview"), nav.backStack)
        } finally {
            dispatcher.removeInput(predictiveInput)
            scene.close()
        }
    }

    private class TestPredictiveNavigationInput : NavigationEventInput() {
        fun start() {
            dispatchOnBackStarted(NavigationEvent())
        }

        fun progress(p: Float) {
            dispatchOnBackProgressed(NavigationEvent(progress = p))
        }

        fun complete() {
            dispatchOnBackCompleted()
        }

        fun cancel() {
            dispatchOnBackCancelled()
        }
    }

    private fun isCloseColor(a: Color, b: Color, tolerance: Float): Boolean = abs(a.red - b.red) <= tolerance &&
        abs(a.green - b.green) <= tolerance &&
        abs(a.blue - b.blue) <= tolerance

    private fun assertColorApprox(message: String, expected: Color, actual: Color, tolerance: Float) {
        assertTrue(
            "$message — 期望 (${expected.red}, ${expected.green}, ${expected.blue})，实测 (${actual.red}, ${actual.green}, ${actual.blue})",
            isCloseColor(expected, actual, tolerance),
        )
    }
}

@Composable
private fun DesktopVerticalStage(
    navigator: MochiNavigator,
    rootPageBg: Color,
    childPageBg: Color,
    childHeaderAccent: Color,
    topBarHeightDp: Int,
    defaultTransition: MochiPageTransition = MochiNavDefaults.defaultTransition(),
    onMeasureHostLeft: (Int) -> Unit = {},
) {
    val railItems = remember {
        persistentListOf(
            MochiTabItem("流水线") { tint -> Box(Modifier.size(16.dp).background(tint, CircleShape)) },
            MochiTabItem("制品") { tint -> Box(Modifier.size(16.dp).background(tint, CircleShape)) },
            MochiTabItem("设置") { tint -> Box(Modifier.size(16.dp).background(tint, CircleShape)) },
        )
    }
    MochiDesktopTopBarScaffold(
        background = rootPageBg,
        topBar = {
            MochiDesktopTopBar(
                navigator = navigator,
                routeTitle = { route ->
                    when (route) {
                        "overview" -> "构建流水线"
                        "pipeline-detail" -> "桌面端归档产物"
                        else -> route
                    }
                },
                onMinimize = {},
                onToggleMaximize = {},
                onClose = {},
                background = rootPageBg,
                height = topBarHeightDp.dp,
            )
        },
        navigationRail = {
            MochiNavigationRail(
                items = railItems,
                selectedIndex = 0,
                onSelect = {},
            )
        },
    ) {
        MochiNavHost(
            navigator = navigator,
            defaultTransition = defaultTransition,
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    if (coords.isAttached) {
                        onMeasureHostLeft(coords.positionInWindow().x.roundToInt())
                    }
                },
        ) { route ->
            when (route) {
                "overview" -> {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .background(rootPageBg)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "最近构建任务",
                            style = MochiTheme.textStyles.titleSmall,
                            color = MochiTheme.colorScheme.onSurface,
                        )
                        MochiListSection {
                            MochiListRow(
                                title = "桌面端归档产物",
                                subtitle = "Windows x64 安装包与校验清单",
                                value = "已完成",
                                chevron = true,
                                onClick = { navigator.push("pipeline-detail") },
                            )
                            MochiListRow(
                                title = "基准帧率回归",
                                subtitle = "Skia 渲染管线 120Hz 采样",
                                value = "通过",
                            )
                        }
                    }
                }

                "pipeline-detail" -> {
                    val currentEntry = LocalMochiNavEntry.current
                    SideEffect {
                        currentEntry?.pageBackground = childPageBg
                    }
                    Column(
                        Modifier
                            .fillMaxSize()
                            .background(childPageBg),
                    ) {
                        // 顶部满幅实心色带：既提供清晰的视觉锚点，也便于像素级检测左上/右上角是否被任何隐藏圆角裁切
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .background(childHeaderAccent)
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "归档包 #2048 校验通过",
                                style = MochiTheme.textStyles.subhead,
                                color = Color.White,
                            )
                            Text(
                                text = "SHA-256 已签名",
                                style = MochiTheme.textStyles.labelSmall,
                                color = Color.White.copy(alpha = 0.86f),
                            )
                        }
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            MochiSurface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MochiRoundedRectangle(14.dp),
                                color = MochiTheme.colorScheme.surfaceContainerLowest,
                            ) {
                                Column(
                                    Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "产物摘要",
                                        style = MochiTheme.textStyles.subhead,
                                        color = MochiTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "mochi-desktop-1.4.0-windows-x64.msi（42.8 MB）",
                                        style = MochiTheme.textStyles.labelSmall,
                                        color = MochiTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Spacer(Modifier.fillMaxHeight())
                        }
                    }
                }
            }
        }
    }
}
