// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.menu.morphOpen
import ui.feice.mochi.basic.menu.overlayPanelGlassAlpha
import ui.feice.mochi.basic.menu.shouldSkipSolidMetaballUnderGlass
import ui.feice.mochi.basic.menu.solidShadowVisibilityUnderGlass
import ui.feice.mochi.gesture.MochiCallbacks
import ui.feice.mochi.gesture.MochiController
import ui.feice.mochi.gesture.mochiButtonGesture
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.theme.MochiGlassDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials
import ui.feice.mochi.utils.smoothstep

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class OverlayMotionBugFixTest {
    @get:Rule val rule = createComposeRule()

    private val eps = 1e-4f

    @Test
    fun dialogMotionReversalsPreserveExactScaleAndAlphaContinuity() {
        var seg = DialogMotionSegment.OpenDefault
        assertEquals(1.12f, seg.enterScale(0f), eps)
        assertEquals(0f, seg.alpha(0f), eps)

        // 1) 开场走到 p = 0.22f 时反转关闭：scale 与 alpha 在翻转点严格连续零跳变
        val p1 = 0.22f
        val scaleBeforeClose = seg.enterScale(p1)
        val alphaBeforeClose = seg.alpha(p1)
        seg = seg.reverseTo(nextClosing = true, currentProgress = p1)
        assertEquals(scaleBeforeClose, seg.enterScale(p1), eps)
        assertEquals(alphaBeforeClose, seg.alpha(p1), eps)
        assertEquals(0.94f, seg.enterScale(0f), eps)
        assertEquals(0f, seg.alpha(0f), eps)

        // 2) 退场走到 p = 0.14f 时再次反转重新打开：翻转点与终点 p = 1f 均严格连续
        val p2 = 0.14f
        val scaleBeforeReopen = seg.enterScale(p2)
        val alphaBeforeReopen = seg.alpha(p2)
        seg = seg.reverseTo(nextClosing = false, currentProgress = p2)
        assertEquals(scaleBeforeReopen, seg.enterScale(p2), eps)
        assertEquals(alphaBeforeReopen, seg.alpha(p2), eps)
        assertEquals(1f, seg.enterScale(1f), eps)
        assertEquals(1f, seg.alpha(1f), eps)

        // 3) 弹簧轻微过冲 p = 1.02f 时反转关闭，随后在 p = 0.50f 再反转打开：全程无阶跃无除零放大
        val p3 = 1.02f
        val scaleOvershoot = seg.enterScale(p3)
        val alphaOvershoot = seg.alpha(p3)
        seg = seg.reverseTo(nextClosing = true, currentProgress = p3)
        assertEquals(scaleOvershoot, seg.enterScale(p3), eps)
        assertEquals(alphaOvershoot, seg.alpha(p3), eps)

        val p4 = 0.50f
        val scaleMidClose = seg.enterScale(p4)
        val alphaMidClose = seg.alpha(p4)
        seg = seg.reverseTo(nextClosing = false, currentProgress = p4)
        assertEquals(scaleMidClose, seg.enterScale(p4), eps)
        assertEquals(alphaMidClose, seg.alpha(p4), eps)

        // 4) 真实组合树下快速切换 visible：翻转前后相邻两帧卡片宽度变化连续，无 9% 阶跃跳变
        var visible by mutableStateOf(false)
        try {
            rule.mainClock.autoAdvance = false
            rule.setContent {
                CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                    MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                        Box(Modifier.fillMaxSize())
                        MochiDialog(
                            visible = visible,
                            onDismissRequest = { visible = false },
                            title = "确认操作",
                            message = "测试对话框开合中途连续打断反转。",
                            actions = persistentListOf(
                                MochiDialogAction("取消", role = MochiDialogActionRole.Cancel),
                                MochiDialogAction("确定", role = MochiDialogActionRole.Primary),
                            ),
                            modifier = Modifier.testTag("dialogCard"),
                        )
                    }
                }
            }
            rule.mainClock.advanceTimeBy(32L)
            rule.waitForIdle()

            rule.runOnIdle { visible = true }
            repeat(6) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            val widthBeforeCloseFlip = rule.onNodeWithTag("dialogCard").fetchSemanticsNode().boundsInRoot.width
            rule.runOnIdle { visible = false }
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
            val widthAfterCloseFlip = rule.onNodeWithTag("dialogCard").fetchSemanticsNode().boundsInRoot.width
            val closeFlipDeltaRatio = abs(widthAfterCloseFlip - widthBeforeCloseFlip) / widthBeforeCloseFlip
            assertTrue(
                "Expected smooth width across open->close reversal, got $widthBeforeCloseFlip -> $widthAfterCloseFlip",
                closeFlipDeltaRatio < 0.03f,
            )

            repeat(3) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            val widthBeforeReopenFlip = rule.onNodeWithTag("dialogCard").fetchSemanticsNode().boundsInRoot.width
            rule.runOnIdle { visible = true }
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
            val widthAfterReopenFlip = rule.onNodeWithTag("dialogCard").fetchSemanticsNode().boundsInRoot.width
            val reopenFlipDeltaRatio = abs(widthAfterReopenFlip - widthBeforeReopenFlip) / widthBeforeReopenFlip
            assertTrue(
                "Expected smooth width across close->open reversal, got $widthBeforeReopenFlip -> $widthAfterReopenFlip",
                reopenFlipDeltaRatio < 0.03f,
            )
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun glassOverlaySkipsSolidMetaballAtFullNonLiquidGlassAndFadesShadowContinuously() {
        val anchor = Rect(40f, 80f, 160f, 128f)
        val card = Rect(40f, 140f, 340f, 380f)
        val settledMorph = morphOpen(0.45f, anchor, card, 52f, 2f)
        assertTrue(settledMorph.settled > 0.999f)

        val gAlphaPopover = overlayPanelGlassAlpha(
            hasGlass = true,
            liquidGlass = false,
            glassButton = false,
            grow = false,
            morph = settledMorph,
            progress = 1f,
        )
        assertEquals(1f, gAlphaPopover, 1e-3f)
        assertTrue(
            shouldSkipSolidMetaballUnderGlass(
                hasGlass = true,
                liquidGlass = false,
                glassButton = false,
                grow = false,
                cover = false,
                frameCover = 0f,
                hasGroup = false,
                glowIntensity = 0f,
                buttonColorAlpha = 1f,
                morph = settledMorph,
                glassAlpha = gAlphaPopover,
            ),
        )
        assertEquals(
            0f,
            solidShadowVisibilityUnderGlass(
                hasGlass = true,
                liquidGlass = false,
                glassButton = false,
                baseVisibility = 1f,
                glassAlpha = gAlphaPopover,
            ),
            1e-3f,
        )

        var prevShadow = solidShadowVisibilityUnderGlass(
            hasGlass = true,
            liquidGlass = false,
            glassButton = false,
            baseVisibility = 0f,
            glassAlpha = 0f,
        )
        for (step in 1..100) {
            val p = step / 100f
            val gAlpha = overlayPanelGlassAlpha(
                hasGlass = true,
                liquidGlass = false,
                glassButton = false,
                grow = false,
                morph = null,
                progress = p,
            )
            val baseVis = smoothstep(0f, 0.35f, p)
            val curShadow = solidShadowVisibilityUnderGlass(
                hasGlass = true,
                liquidGlass = false,
                glassButton = false,
                baseVisibility = baseVis,
                glassAlpha = gAlpha,
            )
            assertTrue(
                "Shadow jump too large at p=$p: $prevShadow -> $curShadow",
                abs(curShadow - prevShadow) < 0.06f,
            )
            prevShadow = curShadow
        }
        assertEquals(0f, prevShadow, eps)

        var popOpen by mutableStateOf(false)
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(
                    colors = lightColorScheme(),
                    systemBarAppearance = false,
                    materials = mochiGlassMaterials(MochiGlassDefaults.Regular),
                ) {
                    MochiToolbarScaffold(toolbar = {}) {
                        Box(Modifier.fillMaxSize()) {
                            MochiPopoverButton(
                                expanded = popOpen,
                                onExpandedChange = { popOpen = it },
                                popover = { Text("玻璃弹出内容") },
                            ) {
                                Text("打开弹出层")
                            }
                        }
                    }
                }
            }
        }
        rule.runOnIdle { popOpen = true }
        rule.waitForIdle()
        rule.onNodeWithText("玻璃弹出内容").assertExists()
        rule.runOnIdle { popOpen = false }
        rule.waitForIdle()
    }

    @Test
    fun pressSlideStationaryFingerAutoTracksAndSelectsWhenMenuBecomesReady() {
        // 1) 直接验证 mochiButtonGesture + MochiController：手指滑到目标项停住不动，ready 由 false 翻转为 true 时立即自动高亮并松手选中
        var ready by mutableStateOf(false)
        var expanded by mutableStateOf(false)
        var selectedIndex by mutableIntStateOf(-1)
        val items = persistentListOf(MochiItem("零"), MochiItem("一"), MochiItem("二"))
        val controller = MochiController().apply {
            panelOnScreen = Rect(0f, 100f, 240f, 260f)
            itemCount = items.size
            itemHeightPx = 48f
            this.items = items
            paddingPx = 8f
            contentReady = { ready }
        }
        val callbacks = MochiCallbacks(
            isExpanded = { expanded },
            open = { expanded = true },
            close = { expanded = false },
            select = { selectedIndex = it },
            pressed = {},
            panelPressed = {},
        )

        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                Box(Modifier.fillMaxSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
                    Box(
                        Modifier
                            .size(120.dp, 44.dp)
                            .testTag("slideBtn")
                            .mochiButtonGesture(MochiTrigger.Press, controller, { Offset.Zero }, callbacks),
                    )
                }
            }
        }
        rule.waitForIdle()

        // 按下触发打开，趁 ready == false 时滑到第 1 项中心 (60, 100 + 8 + 48 * 1.5 = 180) 后彻底停住不动
        rule.onNodeWithTag("slideBtn").performTouchInput {
            down(Offset(40f, 20f))
            moveTo(Offset(60f, 180f))
        }
        rule.waitForIdle()
        assertTrue(expanded)
        assertEquals("Before contentReady, hover must stay -1", -1, controller.hover)

        // 手指静止不发任何触摸事件，仅面板显影就绪 ready = true：hover 必须自动重算命中第 1 项
        rule.runOnIdle { ready = true }
        rule.waitForIdle()
        assertEquals("Stationary finger must auto-highlight item 1 once ready turns true", 1, controller.hover)

        // 直接原地抬手（无任何二次微晃），精确选中第 1 项
        rule.onNodeWithTag("slideBtn").performTouchInput { up() }
        rule.waitForIdle()
        assertEquals(1, selectedIndex)
    }

    @Test
    fun dropdownPressSlideStationaryFingerSelectsWhenMenuOpens() {
        // 集成验证 MochiDropdown + MenuEngine：动画展开前滑到目标项停住，等展开到位后直接松手即可选中
        var dropdownOpen by mutableStateOf(false)
        var dropdownPicked by mutableIntStateOf(-1)
        try {
            rule.mainClock.autoAdvance = false
            rule.setContent {
                CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                    MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                        MochiPageMenuHost {
                            Box(Modifier.fillMaxSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
                                MochiDropdown(
                                    expanded = dropdownOpen,
                                    onExpandedChange = { dropdownOpen = it },
                                    items = persistentListOf(MochiItem("第一项"), MochiItem("第二项"), MochiItem("第三项")),
                                    onItemClick = { dropdownPicked = it },
                                    modifier = Modifier.testTag("dropdownBtn"),
                                ) {
                                    Text("菜单")
                                }
                            }
                        }
                    }
                }
            }
            rule.mainClock.advanceTimeBy(32L)
            rule.waitForIdle()

            val btnBounds = rule.onNodeWithTag("dropdownBtn").fetchSemanticsNode().boundsInRoot
            val targetOffsetInBtn = Offset(btnBounds.width * 0.5f, btnBounds.height + with(rule.density) { 72.dp.toPx() })

            // 按下并在首帧显影尚未就绪时直接滑到面板下方选项区域停住
            rule.onNodeWithTag("dropdownBtn").performTouchInput {
                down(center)
                moveTo(targetOffsetInBtn)
            }
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()

            // 手指全程静止，仅推进时钟让菜单完成展开显影，随后直接松手
            repeat(25) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            rule.onNodeWithTag("dropdownBtn").performTouchInput { up() }
            repeat(15) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            assertTrue("Expected stationary press-and-slide to select a menu item, got $dropdownPicked", dropdownPicked >= 0)
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun radialMenuCornerTriggerRequiresEnteringInnerRingBeforeRimQuickDrill() {
        lateinit var radialState: MochiRadialMenuState
        val items = persistentListOf(
            MochiRadialItem("g0", "上组", children = persistentListOf(MochiRadialItem("c0", "子零"))),
            MochiRadialItem("g1", "右组", children = persistentListOf(MochiRadialItem("c1", "子一"))),
            MochiRadialItem("g2", "下组", children = persistentListOf(MochiRadialItem("c2", "子二"))),
            MochiRadialItem("g3", "左组", children = persistentListOf(MochiRadialItem("c3", "子三"))),
        )

        try {
            rule.mainClock.autoAdvance = false
            rule.setContent {
                CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                    MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                        radialState = rememberMochiRadialMenuState()
                        // 放在右下角：锚点中心距离钳制后的 wheelCenter 已超过外圈阈值 rim (138dp)
                        Box(Modifier.fillMaxSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
                            Box(
                                Modifier
                                    .absoluteOffset(x = 338.dp, y = 790.dp)
                                    .size(48.dp)
                                    .testTag("cornerRadialAnchor")
                                    .mochiRadialMenuAnchor(radialState),
                            )
                        }
                        MochiRadialMenu(
                            state = radialState,
                            items = items,
                            onSelect = {},
                        )
                    }
                }
            }
            rule.mainClock.advanceTimeBy(32L)
            rule.waitForIdle()

            val anchorTopLeft = rule.onNodeWithTag("cornerRadialAnchor").fetchSemanticsNode().boundsInWindow.topLeft
            val deadStep = with(rule.density) { 22.dp.toPx() }

            // 1) 右下角按下后仅做越过 DeadZone (16dp) 的微移（仍处于 wheelCenter 外圈阈值之外）：只高亮扇区，绝不瞬间误钻进第二级
            rule.onNodeWithTag("cornerRadialAnchor").performTouchInput {
                down(center)
                moveBy(Offset(0f, -deadStep))
            }
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()

            assertTrue(radialState.isOpen)
            assertTrue("Corner micro-move should highlight sector", radialState.highlighted >= 0)
            assertTrue("Corner micro-move outside rim must NOT auto-drill into group", radialState.path.isEmpty())

            // 2) 手指滑入内圈或继续滑出外圈阈值 rim (138dp)：停留未满 DwellMillis 前均不进二级，停留满 DwellMillis 后才展开二级
            val centerInAnchor = radialState.wheelCenter - anchorTopLeft
            val insideRingPoint = centerInAnchor + Offset(-with(rule.density) { 70.dp.toPx() }, 0f)
            val outsideRimPoint = centerInAnchor + Offset(-with(rule.density) { 150.dp.toPx() }, 0f)

            rule.onNodeWithTag("cornerRadialAnchor").performTouchInput {
                advanceEventTime(16L)
                moveTo(insideRingPoint)
            }
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
            assertTrue("Entering inner ring alone before dwell should stay on root level", radialState.path.isEmpty())

            rule.onNodeWithTag("cornerRadialAnchor").performTouchInput {
                advanceEventTime(16L)
                moveTo(outsideRimPoint)
            }
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
            assertTrue("Sliding outward past rim before DwellMillis must NOT immediately drill", radialState.path.isEmpty())

            rule.mainClock.advanceTimeBy(MochiRadialMenuDefaults.DwellMillis + 32L)
            rule.waitForIdle()
            assertEquals("Dwelling past DwellMillis outside rim must drill into submenu", 1, radialState.path.size)

            rule.onNodeWithTag("cornerRadialAnchor").performTouchInput { up() }
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun sheetReversalMidAnimationInheritsLiveVelocityWithoutStutter() {
        lateinit var sheetState: MochiSheetState

        try {
            rule.mainClock.autoAdvance = false
            rule.setContent {
                CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                    MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                        sheetState = rememberMochiSheetState(
                            detents = listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large),
                            initial = MochiSheetDetent.Medium,
                        )
                        Box(Modifier.fillMaxSize().mochiSheetBackdrop(sheetState))
                        MochiSheet(sheetState) {
                            MochiSheetScaffold(header = { MochiSheetHeader("测试面板") }) {
                                Text("速度继承验证")
                            }
                        }
                    }
                }
            }
            rule.mainClock.advanceTimeBy(48L)
            rule.waitForIdle()

            // 1) show() 上升途中反向 hide()：继承向上的负速度平滑刹停掉头，不将初速硬清零且不越界闪全屏
            rule.runOnIdle { sheetState.show() }
            repeat(8) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            val topBeforeHide = sheetState.top.value
            val upwardVelBeforeHide = sheetState.currentVelocity
            assertTrue("Expected fast upward velocity mid-open, got $upwardVelBeforeHide", upwardVelBeforeHide < -800f)

            rule.runOnIdle { sheetState.hide() }
            // 第 1 帧锚定 animateToSteady 起点，第 2 帧推进首个物理步长：因继承向上动量，首步顺势上滑减速而非瞬间下坠
            repeat(2) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            assertTrue(
                "Close spring must inherit upward momentum instead of snapping velocity to 0 ($topBeforeHide -> ${sheetState.top.value})",
                sheetState.top.value < topBeforeHide,
            )
            assertEquals(0f, sheetState.largeness, eps)

            // 2) hide() 下落途中反向 show()：继承向下的正速度先顺势缓冲再回升，首步位置继续略向下而非硬折返
            repeat(6) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            val downwardVelBeforeReopen = sheetState.currentVelocity
            val topBeforeReopen = sheetState.top.value
            assertTrue("Expected downward velocity mid-close, got $downwardVelBeforeReopen", downwardVelBeforeReopen > 800f)

            rule.runOnIdle { sheetState.show() }
            repeat(2) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            assertTrue(
                "Reopen should inherit downward velocity and coast smoothly on first step ($topBeforeReopen -> ${sheetState.top.value})",
                sheetState.top.value > topBeforeReopen,
            )
            assertEquals(0f, sheetState.largeness, eps)

            // 3) 停稳后换档 Medium -> Large 中途反向切回 Medium：同样继承实时速度最终平稳落回半屏
            repeat(45) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            assertEquals(sheetState.mediumTop, sheetState.top.value, 1f)

            rule.runOnIdle { sheetState.animateTo(MochiSheetDetent.Large) }
            repeat(6) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            val topBeforeDetentReverse = sheetState.top.value
            val expandVel = sheetState.currentVelocity
            assertTrue("Expected upward velocity toward Large detent, got $expandVel", expandVel < -800f)

            rule.runOnIdle { sheetState.animateTo(MochiSheetDetent.Medium) }
            repeat(2) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            assertTrue(
                "Detent reversal should inherit upward velocity smoothly ($topBeforeDetentReverse -> ${sheetState.top.value})",
                sheetState.top.value < topBeforeDetentReverse,
            )

            repeat(50) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            assertEquals(sheetState.mediumTop, sheetState.top.value, 1f)
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun notificationUnderGlassMaterialsMeasuresNonZeroHeight() {
        lateinit var notificationState: MochiNotificationState
        try {
            rule.mainClock.autoAdvance = false
            rule.setContent {
                MochiTheme(
                    colors = lightColorScheme(),
                    systemBarAppearance = false,
                    materials = mochiGlassMaterials(),
                ) {
                    notificationState = rememberMochiNotificationState()
                    MochiNotificationBox(state = notificationState, modifier = Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize())
                    }
                }
            }
            rule.mainClock.advanceTimeBy(32L)
            rule.waitForIdle()

            rule.runOnIdle {
                notificationState.show(
                    title = "新消息通知",
                    subtitle = "开启液态玻璃与毛玻璃材质时横幅通知应测出真实高度并正常显示。",
                )
            }
            repeat(20) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            val bounds = rule.onNodeWithText("新消息通知", substring = true).fetchSemanticsNode().boundsInRoot
            assertTrue("Expected non-zero notification height under glass materials, got $bounds", bounds.height > 40f)
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun navigatorSlidePushDuringClosingSourceMorphClearsLingeringCard() {
        val nav = MochiNavigator("home", null, 0)
        nav.push("card", from = "card")
        assertTrue(nav.pop())
        assertEquals(2, nav.entries.size)
        assertTrue(nav.entries.last().closing && nav.entries.last().source == "card")

        // 卡片缩回长尾期间推入无来源侧推页（如关于页），必须立刻收尾残余来源条目，防止侧推链混入 source 条目染黑背景
        nav.push("about", from = null)
        assertEquals(listOf("home", "about"), nav.entries.map { it.route })
        assertTrue(nav.entries.none { it.source != null })
    }
}
