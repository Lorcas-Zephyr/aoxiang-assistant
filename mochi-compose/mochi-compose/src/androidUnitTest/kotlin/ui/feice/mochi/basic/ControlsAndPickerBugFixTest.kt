// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.picker.MochiCalendar
import ui.feice.mochi.picker.MochiCalendarColors
import ui.feice.mochi.picker.MochiColorPickerSheet
import ui.feice.mochi.picker.MochiDate
import ui.feice.mochi.picker.MochiDateSelection
import ui.feice.mochi.picker.MochiWheelPicker
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "zh-w390dp-h844dp-xhdpi")
class ControlsAndPickerBugFixTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun sliderHandlesReversedAndNanRangesWithoutCrashing() {
        var sliderRange by mutableStateOf(10f..2f)
        var sliderValue by mutableFloatStateOf(5f)

        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                MochiSlider(
                    value = sliderValue,
                    onValueChange = { sliderValue = it },
                    modifier = Modifier.width(280.dp).testTag("slider"),
                    valueRange = sliderRange,
                )
            }
        }
        rule.waitForIdle()

        val reversedInfo = rule.onNodeWithTag("slider").fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
        assertTrue(reversedInfo.current.isFinite())
        assertTrue(reversedInfo.range.start <= reversedInfo.range.endInclusive)
        assertEquals(10f, reversedInfo.current, 0.001f)

        rule.runOnIdle {
            sliderRange = Float.NaN..1f
            sliderValue = 0.5f
        }
        rule.waitForIdle()
        val nanStartInfo = rule.onNodeWithTag("slider").fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
        assertTrue(nanStartInfo.current.isFinite())
        assertFalse(nanStartInfo.range.start.isNaN())
        assertFalse(nanStartInfo.range.endInclusive.isNaN())

        rule.runOnIdle {
            sliderRange = 0f..Float.NaN
            sliderValue = Float.NaN
        }
        rule.waitForIdle()
        val nanEndInfo = rule.onNodeWithTag("slider").fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
        assertTrue(nanEndInfo.current.isFinite())
        assertFalse(nanEndInfo.range.endInclusive.isNaN())
    }

    @Test
    fun sliderInvokesOnValueChangeFinishedOnCancelledDrag() {
        var value by mutableFloatStateOf(0.5f)
        var enabled by mutableStateOf(true)
        var finishedCount = 0

        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                MochiSlider(
                    value = value,
                    onValueChange = { value = it },
                    modifier = Modifier.width(300.dp).testTag("slider"),
                    enabled = enabled,
                    onValueChangeFinished = { finishedCount++ },
                )
            }
        }
        rule.waitForIdle()

        // 1. 触摸事件流中途 cancel() 应正常触发 onValueChangeFinished
        rule.onNodeWithTag("slider").performTouchInput {
            down(center)
            moveBy(Offset(50f, 0f))
            moveBy(Offset(50f, 0f))
            cancel()
        }
        rule.waitForIdle()
        assertTrue("应已进入横向拖拽并更新滑块值", value > 0.5f)
        assertEquals("拖拽被触摸系统取消后必须回调 onValueChangeFinished", 1, finishedCount)

        // 2. 拖拽进行中组件禁用触发协程取消，也应通过 finally 回调 onValueChangeFinished
        rule.onNodeWithTag("slider").performTouchInput {
            down(center)
            moveBy(Offset(-50f, 0f))
            moveBy(Offset(-50f, 0f))
        }
        rule.waitForIdle()
        rule.runOnIdle { enabled = false }
        rule.waitForIdle()
        assertEquals("拖拽协程取消后必须回调 onValueChangeFinished", 2, finishedCount)
        rule.onNodeWithTag("slider").performTouchInput { up() }
    }

    @Test
    fun holdTimerIgnoresAnimationScaleAndDiscardsPreviousProgress() = runBlocking {
        for (scale in listOf(0f, 0.5f, 1f, 2f)) {
            val clock = BroadcastFrameClock()
            val durationScale = object : MotionDurationScale {
                override val scaleFactor = scale
            }
            val progress = Animatable(0.8f)
            val job = launch(Dispatchers.Unconfined + clock + durationScale) {
                runHoldTimer(progress, 400)
            }
            try {
                clock.sendFrame(1_000_000_000L)
                clock.sendFrame(1_200_000_000L)
                assertEquals(0.5f, progress.value, 0.01f)
                clock.sendFrame(1_399_000_000L)
                assertFalse(job.isCompleted)
                clock.sendFrame(1_400_000_000L)
                assertTrue(job.isCompleted)
                assertEquals(1f, progress.value, 0f)
            } finally {
                job.cancel()
            }
        }
    }

    @Test
    fun interruptedHoldsCannotAddUpToAConfirmation() {
        var confirms = 0
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                MochiHoldButton({ confirms++ }, Modifier.testTag("hold"), holdMillis = 400) { Text("确认删除") }
            }
        }
        rule.mainClock.advanceTimeBy(32L)
        repeat(3) {
            rule.onNodeWithTag("hold").performTouchInput { down(center) }
            rule.mainClock.advanceTimeBy(320L)
            rule.onNodeWithTag("hold").performTouchInput { up() }
        }
        rule.mainClock.advanceTimeBy(500L)
        rule.runOnIdle { assertEquals(0, confirms) }
    }

    @Test
    fun holdButtonDoesNotDoubleConfirmOnQuickTapDuringResetWindow() {
        var confirms = 0
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    MochiHoldButton(
                        onConfirm = { confirms++ },
                        modifier = Modifier.testTag("hold"),
                        holdMillis = 400,
                    ) {
                        Text("确认删除")
                    }
                }
            }
        }
        rule.mainClock.advanceTimeBy(32L)
        rule.waitForIdle()

        // 第一次完整按满 400ms 触发确认
        rule.onNodeWithTag("hold").performTouchInput { down(center) }
        repeat(30) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals("按满时长应触发第一次确认", 1, confirms)
        rule.onNodeWithTag("hold").performTouchInput { up() }

        // 仅推进 32ms：仍处于确认完成后的 250ms 停顿与复位弹簧窗口内
        repeat(2) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }

        // 在复位窗口内轻点 48ms（远小于 holdMillis = 400ms），绝不能 1ms 二次误触危险操作
        rule.onNodeWithTag("hold").performTouchInput { down(center) }
        repeat(3) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        rule.onNodeWithTag("hold").performTouchInput { up() }
        repeat(35) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals("确认后复位窗口内的短按不应二次触发 onConfirm", 1, confirms)

        // 复位完成后再次完整长按 400ms，应可正常触发第二次确认
        rule.onNodeWithTag("hold").performTouchInput { down(center) }
        repeat(30) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        rule.onNodeWithTag("hold").performTouchInput { up() }
        assertEquals("复位后再次完整按满时长应正常触发确认", 2, confirms)
    }

    @Test
    fun colorPickerSpectrumPreservesAlphaAfterLoweringOpacitySlider() {
        var picked by mutableStateOf(Color(1f, 0f, 0f, 1f))
        lateinit var sheetState: MochiSheetState

        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    sheetState = rememberMochiSheetState(
                        detents = listOf(MochiSheetDetent.Large),
                        initial = MochiSheetDetent.Large,
                    )
                    Box(Modifier.fillMaxSize())
                    MochiColorPickerSheet(
                        state = sheetState,
                        color = picked,
                        onColorChange = { picked = it },
                    )
                }
            }
        }
        rule.runOnIdle { sheetState.show() }
        rule.waitForIdle()

        // 切换到「色谱」页，挂载 SpectrumPlane 并建立 pointerInput(model) 手势协程
        rule.onNodeWithText("色谱").performTouchInput { click() }
        rule.waitForIdle()

        // 先将不透明度滑条（第 2 条滑块：第 1 条是饱和度，第 2 条是不透明度）调低至 0.35f
        val sliders = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
        sliders[1].performSemanticsAction(SemanticsActions.SetProgress) { it(0.35f) }
        rule.waitForIdle()
        assertEquals(0.35f, picked.alpha, 0.01f)

        // 在同一浮层根节点内点击「HCT」正下方 120px 处的二维色谱平面
        rule.onNodeWithText("HCT").performTouchInput {
            click(Offset(centerX, bottom + 120f))
        }
        rule.waitForIdle()

        assertNotEquals("点击色谱平面应更新 RGB 颜色", Color(1f, 0f, 0f, 0.35f), picked)
        assertEquals("点击色谱平面后必须保留最新不透明度 alpha", 0.35f, picked.alpha, 0.01f)
    }

    @Test
    fun pullRefreshRecoversCleanlyWhenOnRefreshBecomesNullMidRefresh() {
        var mounted by mutableStateOf(true)
        var refreshEnabled by mutableStateOf(true)
        var finishGate = CompletableDeferred<Unit>()
        lateinit var refreshState: MochiRefreshState

        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                if (mounted) {
                    val overscroll = rememberMochiOverscrollEffect()
                    val listState = rememberLazyListState()
                    refreshState = rememberMochiRefreshState(
                        overscroll = overscroll,
                        listState = listState,
                        onRefresh = if (refreshEnabled) ({ finishGate.await() }) else null,
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .mochiRefreshHold(refreshState)
                            .testTag("list"),
                        state = listState,
                        overscrollEffect = overscroll,
                    ) {
                        // 内容总高大于视口高度，确保原生 LazyColumn 处于可滚状态并将下拉增量交给 overscrollEffect
                        items(32) { idx ->
                            Box(Modifier.fillMaxWidth().height(56.dp)) {
                                Text("Item $idx")
                            }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        // 手指按住下拉越过触发阈值（先不松手，让 snapshotFlow 观测到 dragging == true 触发刷新）
        rule.onNodeWithTag("list").performTouchInput {
            down(Offset(centerX, 120f))
            repeat(16) { moveBy(Offset(0f, 60f)) }
            advanceEventTime(200L)
        }
        rule.waitForIdle()
        rule.onNodeWithTag("list").performTouchInput { up() }
        rule.waitForIdle()

        assertTrue("下拉越过阈值后应进入刷新状态", refreshState.isRefreshing)
        assertTrue("刷新期间应保持停住高度", refreshState.holding.value > 0f)

        // 1. 刷新进行途中将 onRefresh 置为 null，不应导致协程提前卸载死锁或状态永久卡住
        rule.runOnIdle { refreshEnabled = false }
        rule.waitForIdle()
        assertTrue("刷新尚未完成前仍应保持刷新中", refreshState.isRefreshing)

        // 放行刷新完成信号，验证 holding 与 isRefreshing 干净归零复位
        rule.runOnIdle { finishGate.complete(Unit) }
        rule.waitForIdle()
        assertFalse("刷新结束后 isRefreshing 必须归位为 false", refreshState.isRefreshing)
        assertEquals("刷新结束后 holding 必须收回至 0f", 0f, refreshState.holding.value, 0.001f)

        // 2. 重新启用刷新并再次触发，刷新中途直接卸载组件强制取消协程，验证 NonCancellable 兜底归零
        rule.runOnIdle {
            finishGate = CompletableDeferred()
            refreshEnabled = true
        }
        rule.waitForIdle()
        rule.onNodeWithTag("list").performTouchInput {
            down(Offset(centerX, 120f))
            repeat(16) { moveBy(Offset(0f, 60f)) }
            advanceEventTime(200L)
        }
        rule.waitForIdle()
        rule.onNodeWithTag("list").performTouchInput { up() }
        rule.waitForIdle()
        assertTrue("第二次下拉后应进入刷新状态", refreshState.isRefreshing)

        rule.runOnIdle { mounted = false }
        rule.waitForIdle()
        assertFalse("刷新协程取消后 isRefreshing 必须复位为 false", refreshState.isRefreshing)
        assertEquals("刷新协程取消后 holding 必须通过 NonCancellable 归零", 0f, refreshState.holding.value, 0.001f)
    }

    @Test
    fun popoverBoxAndPlacementAlignCorrectlyInRtl() {
        val anchorRect = Rect(600f, 200f, 800f, 280f)
        val container = Size(1080f, 2400f)
        val startRtl = popoverPlacement(
            anchor = anchorRect,
            container = container,
            width = 400f,
            contentHeight = 300f,
            gap = 16f,
            margin = 24f,
            safeTop = 0f,
            safeBottom = 0f,
            cover = false,
            align = MochiAlign.Start,
            rtl = true,
        )
        val endRtl = popoverPlacement(
            anchor = anchorRect,
            container = container,
            width = 400f,
            contentHeight = 300f,
            gap = 16f,
            margin = 24f,
            safeTop = 0f,
            safeBottom = 0f,
            cover = false,
            align = MochiAlign.End,
            rtl = true,
        )
        assertEquals("RTL 下 Start 应对齐锚点物理右边缘", anchorRect.right, startRtl.rect.right, 0.5f)
        assertEquals("RTL 下 End 应对齐锚点物理左边缘", anchorRect.left, endRtl.rect.left, 0.5f)

        rule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalMochiReduceMotion provides true,
            ) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
                        Box(Modifier.absoluteOffset(x = 220.dp, y = 80.dp)) {
                            MochiPopoverBox(
                                expanded = true,
                                onExpandedChange = {},
                                popover = {
                                    Box(Modifier.fillMaxWidth().height(48.dp).testTag("popoverContent")) {
                                        Text("RTL 弹出层")
                                    }
                                },
                                width = 180.dp,
                                align = MochiAlign.Start,
                            ) {
                                Box(Modifier.size(90.dp, 40.dp).testTag("popoverAnchor"))
                            }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        val anchorBounds = rule.onNodeWithTag("popoverAnchor").fetchSemanticsNode().boundsInWindow
        val contentBounds = rule.onNodeWithTag("popoverContent").fetchSemanticsNode().boundsInWindow
        val padPx = with(rule.density) { MochiPopoverDefaults.ContentPadding.toPx() }
        assertTrue("RTL 下弹出层内容不得被镜像裁空", contentBounds.width > 100f && contentBounds.height > 20f)
        assertEquals(
            "RTL 下 MochiAlign.Start 面板右边缘应与锚点右边缘对齐",
            anchorBounds.right,
            contentBounds.right + padPx,
            2f,
        )
    }

    @Test
    fun radialMenuPositionsDiskAndCellsAtPhysicalCoordinatesInRtl() {
        lateinit var radialState: MochiRadialMenuState

        rule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalMochiReduceMotion provides true,
            ) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    radialState = rememberMochiRadialMenuState()
                    Box(Modifier.fillMaxSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
                        Box(
                            Modifier
                                .absoluteOffset(x = 160.dp, y = 260.dp)
                                .size(48.dp)
                                .testTag("radialAnchor")
                                .mochiRadialMenuAnchor(radialState),
                        )
                    }
                    MochiRadialMenu(
                        state = radialState,
                        items = persistentListOf(
                            MochiRadialItem("up", "上方"),
                            MochiRadialItem("right", "右方"),
                            MochiRadialItem("down", "下方"),
                            MochiRadialItem("left", "左方"),
                        ),
                        onSelect = {},
                    )
                }
            }
        }
        rule.waitForIdle()

        // 轻点把手进入 sticky 模式展开轮盘
        rule.onNodeWithTag("radialAnchor").performTouchInput { click() }
        rule.waitForIdle()

        val anchorCenter = rule.onNodeWithTag("radialAnchor").fetchSemanticsNode().boundsInWindow.center
        val upCenter = rule.onNodeWithText("上方").fetchSemanticsNode().boundsInWindow.center
        val rightCenter = rule.onNodeWithText("右方").fetchSemanticsNode().boundsInWindow.center
        val leftCenter = rule.onNodeWithText("左方").fetchSemanticsNode().boundsInWindow.center

        assertEquals("RTL 下轮盘圆心横坐标必须对准物理锚点", anchorCenter.x, upCenter.x, 3f)
        assertTrue("第 1 扇区（0°）在 RTL 下仍须位于圆心物理右侧", rightCenter.x > anchorCenter.x + 40f)
        assertTrue("第 3 扇区（180°）在 RTL 下仍须位于圆心物理左侧", leftCenter.x < anchorCenter.x - 40f)
    }

    @Test
    fun calendarMapsRtlColumnsCorrectlyAndAnimatesRangeEndExit() {
        var selection: MochiDateSelection by mutableStateOf(MochiDateSelection.Range(null, null))

        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    MochiCalendar(
                        selection = selection,
                        onSelectionChange = { selection = it },
                        modifier = Modifier.width(350.dp).testTag("calendar"),
                        min = MochiDate(2026, 10, 1),
                        max = MochiDate(2026, 10, 31),
                        firstDayOfWeek = 1,
                    )
                }
            }
        }
        repeat(5) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }

        val calBounds = rule.onNodeWithTag("calendar").fetchSemanticsNode().boundsInRoot
        val w = calBounds.width
        // 顶栏 44.dp + 星期栏 33.dp (CellHeight * 0.75f) + 第 1 行中心 (1.5f * 44.dp) = 143.dp
        val row1CenterY = with(rule.density) { 143.dp.toPx() }

        // 2026 年 10 月（周一为每周首日）：第 1 行逻辑 col=0 是 10 月 5 日（周一），在 RTL 下位于最右列（视觉列 6）
        rule.onNodeWithTag("calendar").performTouchInput {
            click(Offset(w * 6.5f / 7f, row1CenterY))
        }
        repeat(5) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals(
            MochiDateSelection.Range(MochiDate(2026, 10, 5), null),
            selection,
        )

        // 点击第 1 行最左列（视觉列 0，对应逻辑 col=6，即 10 月 11 日周日），选定终点
        rule.onNodeWithTag("calendar").performTouchInput {
            click(Offset(w * 0.5f / 7f, row1CenterY))
        }
        repeat(15) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals(
            MochiDateSelection.Range(MochiDate(2026, 10, 5), MochiDate(2026, 10, 11)),
            selection,
        )

        // 再次点击第 1 行中间列（逻辑 col=3，即 10 月 8 日）清空旧终点，推进帧验证终点退出弹簧正常完成
        rule.onNodeWithTag("calendar").performTouchInput {
            click(Offset(w * 3.5f / 7f, row1CenterY))
        }
        repeat(20) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals(
            MochiDateSelection.Range(MochiDate(2026, 10, 8), null),
            selection,
        )
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun switchIgnoresVerticalListScrollStartsDragWithoutJumpAndReversesMidAnimationOnRapidTap() {
        lateinit var hostView: View
        var capturePos = Offset.Zero
        var captureSize = IntSize.Zero
        var listSwitchChecked by mutableStateOf(false)
        var listToggleCount = 0
        var standaloneChecked by mutableStateOf(false)
        var standaloneToggleCount = 0
        var touchSlopPx = 0f
        lateinit var listState: androidx.compose.foundation.lazy.LazyListState
        val switchColors = MochiSwitchColors(
            checkedTrack = Color(0xFF00AA00),
            uncheckedTrack = Color(0xFFE0E0E0),
            thumb = Color.Red,
            thumbShadow = Color.Transparent,
        )

        rule.mainClock.autoAdvance = false
        rule.setContent {
            hostView = LocalView.current
            touchSlopPx = LocalViewConfiguration.current.touchSlop
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    listState = rememberLazyListState()
                    Box(Modifier.fillMaxSize().background(Color.White)) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .testTag("switchList"),
                            state = listState,
                        ) {
                            items(16) { idx ->
                                Box(Modifier.fillMaxWidth().height(56.dp)) {
                                    if (idx == 0) {
                                        MochiSwitch(
                                            checked = listSwitchChecked,
                                            onCheckedChange = {
                                                listSwitchChecked = it
                                                listToggleCount++
                                            },
                                            modifier = Modifier.testTag("switch0"),
                                            colors = switchColors,
                                        )
                                    } else {
                                        Text("Row $idx")
                                    }
                                }
                            }
                        }
                        Box(
                            Modifier
                                .absoluteOffset(x = 24.dp, y = 260.dp)
                                .background(Color.White)
                                .onGloballyPositioned {
                                    capturePos = it.positionInRoot()
                                    captureSize = it.size
                                },
                        ) {
                            MochiSwitch(
                                checked = standaloneChecked,
                                onCheckedChange = {
                                    standaloneChecked = it
                                    standaloneToggleCount++
                                },
                                modifier = Modifier.testTag("standaloneSwitch"),
                                colors = switchColors,
                            )
                        }
                    }
                }
            }
        }
        repeat(4) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }

        // 1. 从开关中心发起纵向列表滚动：外层列表应顺畅滚动，且开关绝不能误触翻转
        val listBounds = rule.onNodeWithTag("switchList").fetchSemanticsNode().boundsInRoot
        val sw0Bounds = rule.onNodeWithTag("switch0").fetchSemanticsNode().boundsInRoot
        val downInList = Offset(sw0Bounds.center.x - listBounds.left, sw0Bounds.center.y - listBounds.top)
        rule.onNodeWithTag("switchList").performTouchInput {
            down(downInList)
            repeat(8) {
                advanceEventTime(16L)
                moveBy(Offset(0f, -35f))
            }
            up()
        }
        repeat(15) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertTrue(
            "从开关上发起竖滑应正常驱动外层列表滚动",
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0,
        )
        assertFalse("列表纵向滚动不得误翻开关", listSwitchChecked)
        assertEquals("列表纵向滚动不得回调 onCheckedChange", 0, listToggleCount)

        // 2. 横拖首次越过 touchSlop 时扣除阈值，拇指从 0 平滑起步，不突跳 82% 行程
        val travelPx = with(rule.density) { 22.dp.toPx() }
        val restPixels = captureViewPixels(hostView, capturePos, captureSize)
        val restThumbX = measureColoredCentroidX(restPixels) { c -> c.red > 0.8f && c.red - c.green > 0.35f }

        rule.onNodeWithTag("standaloneSwitch").performTouchInput {
            down(center)
            advanceEventTime(16L)
            moveBy(Offset(touchSlopPx + 2f, 0f))
        }
        repeat(2) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        val firstDragPixels = captureViewPixels(hostView, capturePos, captureSize)
        val firstDragThumbX = measureColoredCentroidX(firstDragPixels) { c -> c.red > 0.8f && c.red - c.green > 0.35f }
        assertTrue(
            "首次越过 touchSlop 2px 时拇指不得突跳 82% 行程 (delta=${firstDragThumbX - restThumbX}, travel=$travelPx)",
            abs(firstDragThumbX - restThumbX) < travelPx * 0.25f,
        )

        // 继续向右拖过半程后松手，开关应切换为 true
        rule.onNodeWithTag("standaloneSwitch").performTouchInput {
            advanceEventTime(16L)
            moveBy(Offset(travelPx * 0.8f, 0f))
            up()
        }
        repeat(35) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertTrue("横拖过半程松手应开启开关", standaloneChecked)
        assertEquals(1, standaloneToggleCount)
        val checkedPixels = captureViewPixels(hostView, capturePos, captureSize)
        val checkedThumbX = measureColoredCentroidX(checkedPixels) { c -> c.red > 0.8f && c.red - c.green > 0.35f }
        assertTrue(checkedThumbX > restThumbX + travelPx * 0.8f)

        // 3. 快速连点与动画中途反向点击应立即掉头
        rule.onNodeWithTag("standaloneSwitch").performTouchInput { click() }
        repeat(3) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertFalse(standaloneChecked)
        val midClosePixels = captureViewPixels(hostView, capturePos, captureSize)
        val midCloseThumbX = measureColoredCentroidX(midClosePixels) { c -> c.red > 0.8f && c.red - c.green > 0.35f }
        assertTrue("3 帧后拇指应处于向左回退途中", midCloseThumbX < checkedThumbX - 1f && midCloseThumbX > restThumbX + 1f)

        // 动画中途再次点击：立即反转回 true
        rule.onNodeWithTag("standaloneSwitch").performTouchInput { click() }
        repeat(35) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertTrue("动画中途反向点击应立即掉头恢复开启", standaloneChecked)

        // 同一次输入批次内快速双连点：两次翻转均不得丢失
        val beforeBatchCount = standaloneToggleCount
        rule.onNodeWithTag("standaloneSwitch").performTouchInput {
            click()
            advanceEventTime(20L)
            click()
        }
        repeat(35) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals("同帧双连点必须完整触发两次切换", beforeBatchCount + 2, standaloneToggleCount)
        assertTrue("开启态双连点后应回到开启态", standaloneChecked)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun segmentedControlPressingThumbEdgeDoesNotJumpOrMisselectNeighbor() {
        lateinit var hostView: View
        var capturePos = Offset.Zero
        var captureSize = IntSize.Zero
        var selected by mutableIntStateOf(1)
        val segColors = MochiSegmentedColors(
            track = Color(0xFFE0E0E0),
            thumb = Color.Blue,
            selectedContent = Color.White,
            content = Color.Black,
            shadow = Color.Transparent,
        )

        rule.mainClock.autoAdvance = false
        rule.setContent {
            hostView = LocalView.current
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(
                        Modifier
                            .background(Color.White)
                            .onGloballyPositioned {
                                capturePos = it.positionInRoot()
                                captureSize = it.size
                            },
                    ) {
                        MochiSegmentedControl(
                            selectedIndex = selected,
                            onSelect = { selected = it },
                            items = persistentListOf("日", "周", "月"),
                            modifier = Modifier.width(300.dp).testTag("segmented"),
                            colors = segColors,
                        )
                    }
                }
            }
        }
        repeat(4) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }

        val restPixels = captureViewPixels(hostView, capturePos, captureSize)
        val restThumbX = measureColoredCentroidX(restPixels) { c -> c.blue > 0.7f && c.blue - c.red > 0.35f }
        val segBounds = rule.onNodeWithTag("segmented").fetchSemanticsNode().boundsInRoot
        val padPx = with(rule.density) { 2.dp.toPx() }
        val segW = (segBounds.width - padPx * 2f) / 3f
        val rightEdgeOfCenterThumb = Offset(segBounds.width / 2f + segW * 0.42f, segBounds.height / 2f)

        // 1. 按在当前选中块偏右边缘（at ≈ 1.42）不移动：选中块不得向边缘歪跳
        rule.onNodeWithTag("segmented").performTouchInput {
            down(rightEdgeOfCenterThumb)
        }
        repeat(4) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        val heldPixels = captureViewPixels(hostView, capturePos, captureSize)
        val heldThumbX = measureColoredCentroidX(heldPixels) { c -> c.blue > 0.7f && c.blue - c.red > 0.35f }
        assertTrue(
            "按住选中块偏右边缘未移动时不得瞬跳 (rest=$restThumbX, held=$heldThumbX)",
            abs(heldThumbX - restThumbX) < 5f,
        )

        // 微小抖动（小于 touchSlop）后原地松手：不得因落点偏心误切到右侧邻格
        rule.onNodeWithTag("segmented").performTouchInput {
            advanceEventTime(16L)
            moveBy(Offset(4f, 0f))
            up()
        }
        repeat(20) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals("选中块边缘轻点松手不得误切邻格", 1, selected)

        // 2. 从同一偏右边缘按下并相对向右拖动一整格宽度后松手：应按相对位移切换到第 2 格
        rule.onNodeWithTag("segmented").performTouchInput {
            down(rightEdgeOfCenterThumb)
            repeat(6) {
                advanceEventTime(16L)
                moveBy(Offset(segW / 6f, 0f))
            }
            up()
        }
        repeat(25) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals("按相对位移向右拖动一格后应选中右侧段", 2, selected)
    }

    @Test
    fun pullRefreshAllowsNewRefreshDuringHoldRetractAnimation() {
        var refreshCount = 0
        var finishGate = CompletableDeferred<Unit>()
        lateinit var refreshState: MochiRefreshState

        rule.mainClock.autoAdvance = false
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                val overscroll = rememberMochiOverscrollEffect()
                val listState = rememberLazyListState()
                refreshState = rememberMochiRefreshState(
                    overscroll = overscroll,
                    listState = listState,
                    onRefresh = {
                        refreshCount++
                        finishGate.await()
                    },
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .mochiRefreshHold(refreshState)
                        .testTag("refreshList"),
                    state = listState,
                    overscrollEffect = overscroll,
                ) {
                    items(32) { idx ->
                        Box(Modifier.fillMaxWidth().height(56.dp)) {
                            Text("Item $idx")
                        }
                    }
                }
            }
        }
        repeat(3) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }

        // 第一次下拉触发刷新并松手回弹到停驻高度
        rule.onNodeWithTag("refreshList").performTouchInput {
            down(Offset(centerX, 120f))
            repeat(16) {
                advanceEventTime(16L)
                moveBy(Offset(0f, 60f))
            }
            up()
        }
        repeat(20) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals(1, refreshCount)
        assertTrue(refreshState.isRefreshing)

        // 完成第一次 onRefresh()，仅推进 3 帧（48ms），使 holding 处于 0..1 收起回弹中途
        rule.runOnIdle {
            finishGate.complete(Unit)
            finishGate = CompletableDeferred()
        }
        repeat(3) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertFalse("onRefresh 返回后应立即复位 isRefreshing 锁", refreshState.isRefreshing)
        assertTrue(
            "此时 holding 应正处于收起弹簧途中 (${refreshState.holding.value})",
            refreshState.holding.value > 0.1f && refreshState.holding.value < 0.99f,
        )

        // 在收起回弹尚未结束时再次下拉越过阈值，必须能顺畅触发第二轮刷新
        rule.onNodeWithTag("refreshList").performTouchInput {
            down(Offset(centerX, 120f))
            repeat(16) {
                advanceEventTime(16L)
                moveBy(Offset(0f, 60f))
            }
        }
        rule.mainClock.advanceTimeBy(16L)
        rule.waitForIdle()
        rule.onNodeWithTag("refreshList").performTouchInput { up() }
        repeat(10) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals("收起动画途中再次下拉过阈值应触发第二轮刷新", 2, refreshCount)
        assertTrue(refreshState.isRefreshing)

        rule.runOnIdle { finishGate.complete(Unit) }
        repeat(40) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertFalse(refreshState.isRefreshing)
        assertEquals(0f, refreshState.holding.value, 0.001f)
    }

    @Test
    fun wheelPickerStopsInPlaceOnMidScrollCatchAndSingleSettlesNeighborTap() {
        val items = (0..29).map { "Item $it" }.toImmutableList()
        var selected by mutableIntStateOf(0)
        val callbacks = mutableListOf<Int>()

        rule.mainClock.autoAdvance = false
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                MochiWheelPicker(
                    items = items,
                    selectedIndex = selected,
                    onSelectedIndexChange = {
                        selected = it
                        callbacks += it
                    },
                    modifier = Modifier.width(160.dp).testTag("wheel"),
                )
            }
        }
        repeat(3) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }

        val itemPx = with(rule.density) { 36.dp.toPx() }
        // 1. 轻点下方邻格：单次吸附到位并回调一次
        rule.onNodeWithTag("wheel").performTouchInput {
            click(Offset(centerX, centerY + itemPx))
        }
        repeat(35) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals(1, selected)
        assertEquals(listOf(1), callbacks)

        // 2. 快速向上猛甩触发惯性滚动，中途手指按下截停并微移松手：不得跳回旧位置 1 或冲到底部 29
        rule.onNodeWithTag("wheel").performTouchInput {
            down(center)
            repeat(6) {
                advanceEventTime(12L)
                moveBy(Offset(0f, -itemPx * 1.1f))
            }
            up()
        }
        repeat(5) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        // 在惯性滚动中途按停
        rule.onNodeWithTag("wheel").performTouchInput {
            down(center)
        }
        repeat(3) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        rule.onNodeWithTag("wheel").performTouchInput {
            advanceEventTime(16L)
            moveBy(Offset(0f, -itemPx * 0.4f))
            up()
        }
        repeat(35) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertTrue(
            "惯性滚动中途按停应在截停位置附近落定，不得跳回起点 1 (selected=$selected)",
            selected in 3..25,
        )
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun calendarRapidMonthClicksInterruptionAndFlyingCircleContrast() {
        lateinit var hostView: View
        var capturePos = Offset.Zero
        var captureSize = IntSize.Zero
        var selection: MochiDateSelection by mutableStateOf(MochiDateSelection.Single(MochiDate(2026, 3, 5)))
        val calColors = MochiCalendarColors(
            accent = Color.Blue,
            onAccent = Color.White,
            rangeFill = Color(0x330000FF),
            content = Color.Black,
            secondaryContent = Color.Gray,
        )

        rule.mainClock.autoAdvance = false
        rule.setContent {
            hostView = LocalView.current
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                Box(
                    Modifier
                        .background(Color.White)
                        .onGloballyPositioned {
                            capturePos = it.positionInRoot()
                            captureSize = it.size
                        },
                ) {
                    MochiCalendar(
                        selection = selection,
                        onSelectionChange = { selection = it },
                        modifier = Modifier.width(350.dp).testTag("cal"),
                        min = MochiDate(2026, 1, 1),
                        max = MochiDate(2026, 12, 31),
                        firstDayOfWeek = 1,
                        colors = calColors,
                    )
                }
            }
        }
        repeat(4) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }

        // 1. 快速连点 3 次「下个月」（每次仅间隔 32ms，翻页动画远未结束）：应从 3 月连续翻到 6 月，不吞点击
        repeat(3) {
            rule.onNodeWithContentDescription("下个月").performTouchInput { click() }
            repeat(2) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
        }
        repeat(35) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        // 再快速连点 2 次「上个月」：应从 6 月翻回 4 月
        repeat(2) {
            rule.onNodeWithContentDescription("上个月").performTouchInput { click() }
            repeat(2) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
        }
        repeat(35) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }

        val cellW = with(rule.density) { 50.dp.toPx() }
        val cellH = with(rule.density) { 44.dp.toPx() }
        val gridTop = with(rule.density) { 77.dp.toPx() }
        // 2026 年 4 月 1 日为周三（周一为首日 blanks = 2）：row=2, col=2 为 4 月 15 日
        val apr15Center = Offset(2.5f * cellW, gridTop + 2.5f * cellH)
        rule.onNodeWithTag("cal").performTouchInput { click(apr15Center) }
        repeat(30) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals("快速翻月 3 下再退 2 下后应准确停在 2026 年 4 月", MochiDateSelection.Single(MochiDate(2026, 4, 15)), selection)

        val settledApr15Pixels = captureViewPixels(hostView, capturePos, captureSize)
        val fullCircleBluePixels = countMatchingPixelsInRect(
            settledApr15Pixels,
            left = (2f * cellW).roundToInt(),
            top = (gridTop + 2f * cellH).roundToInt(),
            right = (3f * cellW).roundToInt(),
            bottom = (gridTop + 3f * cellH).roundToInt(),
        ) { c -> c.blue > 0.7f && c.red < 0.2f }
        assertTrue("完整选中圆应包含充足蓝色像素 ($fullCircleBluePixels)", fullCircleBluePixels > 400)

        // 2. 取消选中途中（presence 缩小到一半时）立即重选 4 月 6 日（row=1, col=0）：圆圈必须恢复完整大小，不卡在半缩态
        rule.runOnIdle { selection = MochiDateSelection.Single(null) }
        repeat(3) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        val apr6Center = Offset(0.5f * cellW, gridTop + 1.5f * cellH)
        rule.onNodeWithTag("cal").performTouchInput { click(apr6Center) }
        repeat(35) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals(MochiDateSelection.Single(MochiDate(2026, 4, 6)), selection)
        val recoveredPixels = captureViewPixels(hostView, capturePos, captureSize)
        val recoveredBluePixels = countMatchingPixelsInRect(
            recoveredPixels,
            left = 0,
            top = (gridTop + 1f * cellH).roundToInt(),
            right = cellW.roundToInt(),
            bottom = (gridTop + 2f * cellH).roundToInt(),
        ) { c -> c.blue > 0.7f && c.red < 0.2f }
        assertTrue(
            "取消途中重选后选中圆必须恢复完整面积 (recovered=$recoveredBluePixels, full=$fullCircleBluePixels)",
            recoveredBluePixels >= (fullCircleBluePixels * 0.92f).toInt(),
        )

        // 3. 单选跨格子飞行首帧对比度保护：点击远端 4 月 26 日（row=3, col=6），首帧实心圆尚未到达时目标数字须保持深色可见
        val apr26Center = Offset(6.5f * cellW, gridTop + 3.5f * cellH)
        rule.onNodeWithTag("cal").performTouchInput { click(apr26Center) }
        rule.mainClock.advanceTimeBy(16L)
        rule.waitForIdle()

        val earlyFlightPixels = captureViewPixels(hostView, capturePos, captureSize)
        val apr26DarkGlyphPixels = countMatchingPixelsInRect(
            earlyFlightPixels,
            left = (6f * cellW).roundToInt(),
            top = (gridTop + 3f * cellH).roundToInt(),
            right = (7f * cellW).roundToInt(),
            bottom = (gridTop + 4f * cellH).roundToInt(),
        ) { c -> c.red < 0.35f && c.green < 0.35f && c.blue < 0.35f }
        assertTrue(
            "选中圆尚未飞抵目标格时，目标格数字不得提前变白隐形 (darkPixels=$apr26DarkGlyphPixels)",
            apr26DarkGlyphPixels > 20,
        )

        // 待选中圆飞抵 4 月 26 日停稳后，蓝色圆覆盖该格且格内数字反白显示
        repeat(35) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        val arrivedPixels = captureViewPixels(hostView, capturePos, captureSize)
        val arrivedBluePixels = countMatchingPixelsInRect(
            arrivedPixels,
            left = (6f * cellW).roundToInt(),
            top = (gridTop + 3f * cellH).roundToInt(),
            right = (7f * cellW).roundToInt(),
            bottom = (gridTop + 4f * cellH).roundToInt(),
        ) { c -> c.blue > 0.7f && c.red < 0.2f }
        assertTrue("停稳后选中圆应完整覆盖 4 月 26 日", arrivedBluePixels >= (fullCircleBluePixels * 0.92f).toInt())
    }

    private fun captureViewPixels(hostView: View, pos: Offset, size: IntSize): PixelMap {
        var map: PixelMap? = null
        rule.runOnIdle {
            val w = max(hostView.width, (pos.x + size.width).roundToInt()).coerceAtLeast(1)
            val h = max(hostView.height, (pos.y + size.height).roundToInt()).coerceAtLeast(1)
            val full = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(full)
            canvas.drawColor(android.graphics.Color.WHITE)
            hostView.draw(canvas)
            val left = pos.x.roundToInt().coerceIn(0, w - 1)
            val top = pos.y.roundToInt().coerceIn(0, h - 1)
            val cropW = size.width.coerceIn(1, w - left)
            val cropH = size.height.coerceIn(1, h - top)
            val cropped = Bitmap.createBitmap(full, left, top, cropW, cropH)
            map = cropped.asImageBitmap().toPixelMap()
        }
        return checkNotNull(map)
    }

    private fun measureColoredCentroidX(pixels: PixelMap, predicate: (Color) -> Boolean): Float {
        var sumX = 0.0
        var count = 0
        for (y in 0 until pixels.height) {
            for (x in 0 until pixels.width) {
                if (predicate(pixels[x, y])) {
                    sumX += x
                    count++
                }
            }
        }
        assertTrue("未找到匹配目标颜色的控件像素", count > 0)
        return (sumX / count).toFloat()
    }

    private fun countMatchingPixelsInRect(
        pixels: PixelMap,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
        predicate: (Color) -> Boolean,
    ): Int {
        val x0 = left.coerceIn(0, pixels.width)
        val x1 = right.coerceIn(x0, pixels.width)
        val y0 = top.coerceIn(0, pixels.height)
        val y1 = bottom.coerceIn(y0, pixels.height)
        var count = 0
        for (y in y0 until y1) {
            for (x in x0 until x1) {
                if (predicate(pixels[x, y])) count++
            }
        }
        return count
    }
}
