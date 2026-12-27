// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiSwitchDefaults
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xhdpi")
class ListAndGestureBugFixTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun disablingPressedRowClearsHighlightAndCancelsTheTap() {
        val info = ListItemInfo(0.dp)
        var enabled by mutableStateOf(true)
        var taps = 0
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                CompositionLocalProvider(LocalListRowGeometry provides info) {
                    MochiListRow("下载", Modifier.testTag("row"), onClick = { taps++ }, enabled = enabled)
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
        val row = rule.onNodeWithTag("row")
        row.performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(120L)
        rule.runOnIdle {
            assertEquals(1f, info.pressValue, 0f)
            enabled = false
            Snapshot.sendApplyNotifications()
        }
        rule.mainClock.advanceTimeByFrame()
        // 等禁用状态真正应用到手势节点，抬手前高亮就应清空。
        rule.waitForIdle()
        row.assertIsNotEnabled()
        rule.runOnIdle { assertEquals(0f, info.pressValue, 0f) }
        row.performTouchInput { up() }
        rule.runOnIdle {
            assertEquals(0f, info.pressValue, 0f)
            assertEquals(0, taps)
            enabled = true
            Snapshot.sendApplyNotifications()
        }
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()
        row.assertIsEnabled()
        rule.runOnIdle { assertEquals(0f, info.pressValue, 0f) }
        row.performTouchInput { click() }
        rule.mainClock.advanceTimeBy(450L)
        rule.runOnIdle {
            assertEquals(1, taps)
            assertEquals(0f, info.pressValue, 0f)
        }
    }

    @Test
    fun disabledTrailingSwitchDimsOnlyOnceAndRemainsNonInteractive() {
        lateinit var view: View
        var rowEnabled by mutableStateOf(true)
        var switchEnabled by mutableStateOf(true)
        var changes = 0
        var position = Offset.Zero
        var size = IntSize.Zero
        rule.setContent {
            view = LocalView.current
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                MochiListRow(
                    title = "网络",
                    enabled = rowEnabled,
                    modifier = Modifier.background(Color.Black),
                    trailing = {
                        MochiSwitch(
                            checked = true,
                            onCheckedChange = { changes++ },
                            enabled = switchEnabled,
                            colors = MochiSwitchDefaults.colors(checkedTrack = Color.Black, thumb = Color.White),
                            modifier = Modifier.testTag("switch").onGloballyPositioned {
                                position = it.positionInRoot()
                                size = it.size
                            },
                        )
                    },
                )
            }
        }

        // 取黑底上白色拇指的中心，避开圆角和投影。
        fun thumbBrightness(): Float {
            rule.waitForIdle()
            val pixels = captureViewPixels(view, position, size)
            return pixels[pixels.width * 3 / 4, pixels.height / 2].red
        }
        assertEquals(1f, thumbBrightness(), 0.02f)
        rule.runOnIdle { switchEnabled = false }
        assertEquals(MochiDefaults.DisabledAlpha, thumbBrightness(), 0.02f)
        rule.runOnIdle { rowEnabled = false }
        assertEquals(MochiDefaults.DisabledAlpha, thumbBrightness(), 0.02f)
        rule.onNodeWithTag("switch", useUnmergedTree = true).performTouchInput { click() }
        rule.runOnIdle { assertEquals(0, changes) }
        rule.runOnIdle {
            rowEnabled = true
            switchEnabled = true
        }
        assertEquals(1f, thumbBrightness(), 0.02f)
    }

    @Test
    fun lazyListSectionLastRowPressHidesInterSegmentDividerAboveIt() {
        lateinit var hostView: View
        var capturePos = Offset.Zero
        var captureSize = IntSize.Zero
        val testColors = MochiListColors(
            container = Color.White,
            content = Color.Black,
            secondary = Color.Gray,
            divider = Color.Red,
            highlight = Color(0f, 0f, 1f, 0.2f),
            accent = Color.Blue,
            destructive = Color.Red,
        )

        rule.mainClock.autoAdvance = false
        rule.setContent {
            hostView = LocalView.current
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                Box(
                    Modifier
                        .width(320.dp)
                        .height(300.dp)
                        .background(Color.White)
                        .onGloballyPositioned {
                            capturePos = it.positionInRoot()
                            captureSize = it.size
                        },
                ) {
                    LazyColumn(Modifier.fillMaxWidth()) {
                        mochiListSection("multi", colors = testColors) {
                            rows(listOf("Row 0", "Row 1", "Row 2"), key = { it }) { title ->
                                MochiListRow(
                                    title = title,
                                    colors = testColors,
                                    onClick = {},
                                    modifier = Modifier.testTag(title),
                                )
                            }
                        }
                        mochiListSection("single", colors = testColors) {
                            row(key = "only") {
                                MochiListRow(
                                    title = "Single",
                                    colors = testColors,
                                    onClick = {},
                                    modifier = Modifier.testTag("Single"),
                                )
                            }
                        }
                    }
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()

        val row1Bounds = rule.onNodeWithTag("Row 1").fetchSemanticsNode().boundsInRoot
        val row2Bounds = rule.onNodeWithTag("Row 2").fetchSemanticsNode().boundsInRoot
        val singleBounds = rule.onNodeWithTag("Single").fetchSemanticsNode().boundsInRoot
        val sampleX = (row1Bounds.left - capturePos.x + row1Bounds.width * 0.6f).roundToInt()
        val dividerBetween1And2Y = (row1Bounds.bottom - capturePos.y - 1f).roundToInt()
        val afterRow2Y = (row2Bounds.bottom - capturePos.y - 1f).roundToInt()
        val afterSingleY = (singleBounds.bottom - capturePos.y - 1f).roundToInt()

        val initialPixels = captureViewPixels(hostView, capturePos, captureSize)
        assertTrue(
            "Inter-segment divider between Row 1 and Row 2 should be visible before press",
            hasRedDividerNearY(initialPixels, sampleX, dividerBetween1And2Y),
        )
        assertFalse(
            "Last row (hasNext = false) must not draw a bottom divider",
            hasRedDividerNearY(initialPixels, sampleX, afterRow2Y),
        )
        assertFalse(
            "Single-row section (link = null) must not draw a bottom divider",
            hasRedDividerNearY(initialPixels, sampleX, afterSingleY),
        )

        // Press and hold the last row ("Row 2"): divider at the bottom of "Row 1" must fade out
        rule.onNodeWithTag("Row 2").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(120L)
        rule.waitForIdle()

        val pressedPixels = captureViewPixels(hostView, capturePos, captureSize)
        assertFalse(
            "Pressing the last row must hide the inter-segment divider at the bottom of the previous row",
            hasRedDividerNearY(pressedPixels, sampleX, dividerBetween1And2Y),
        )

        // Release and let highlight fade back to 0: divider restores
        rule.onNodeWithTag("Row 2").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(500L)
        rule.waitForIdle()

        val releasedPixels = captureViewPixels(hostView, capturePos, captureSize)
        assertTrue(
            "Releasing the last row must restore the inter-segment divider",
            hasRedDividerNearY(releasedPixels, sampleX, dividerBetween1And2Y),
        )
    }

    @Test
    fun swipeRowWithLeadingIconKeeps59dpDividerInsetAndMirrorsInRtl() {
        lateinit var hostView: View
        var capturePos = Offset.Zero
        var captureSize = IntSize.Zero
        var layoutDir by mutableStateOf(LayoutDirection.Ltr)
        var capturedSwipeInfo: ListItemInfo? = null
        var capturedSelectableInfo: ListItemInfo? = null
        lateinit var editState: MochiListEditState
        val testColors = MochiListColors(
            container = Color.White,
            content = Color.Black,
            secondary = Color.Gray,
            divider = Color.Red,
            highlight = Color.LightGray,
            accent = Color.Blue,
            destructive = Color.Red,
            chevron = Color.Red,
        )

        rule.setContent {
            hostView = LocalView.current
            CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    editState = rememberMochiListEditState(editing = true)
                    Box(
                        Modifier
                            .width(320.dp)
                            .background(Color.White)
                            .onGloballyPositioned {
                                capturePos = it.positionInRoot()
                                captureSize = it.size
                            },
                    ) {
                        MochiListSection(colors = testColors, animateHeight = false) {
                            MochiSwipeRow(
                                actions = listOf(MochiSwipeAction("Delete", Color.Red, {})),
                                background = Color.White,
                            ) {
                                capturedSwipeInfo = LocalListRowGeometry.current
                                MochiListRow(
                                    title = "Wi-Fi",
                                    leading = { Box(Modifier.size(28.dp).background(Color.Green)) },
                                    leadingStyle = MochiListLeadingStyle.Tile,
                                    chevron = true,
                                    colors = testColors,
                                    modifier = Modifier.testTag("wifiRow"),
                                )
                            }
                            MochiSwipeRow(
                                actions = listOf(MochiSwipeAction("Archive", Color.Blue, {})),
                                background = Color.White,
                            ) {
                                capturedSelectableInfo = LocalListRowGeometry.current
                                MochiSelectableRow(
                                    state = editState,
                                    key = "sel",
                                    title = "Selectable",
                                    leading = { Box(Modifier.size(28.dp).background(Color.Cyan)) },
                                    leadingStyle = MochiListLeadingStyle.Tile,
                                    colors = testColors,
                                    modifier = Modifier.testTag("selRow"),
                                )
                            }
                            MochiListDisclosure(
                                title = "More",
                                expanded = false,
                                onExpandedChange = {},
                                colors = testColors,
                            ) {}
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        val swipeInfo = checkNotNull(capturedSwipeInfo)
        val selectableInfo = checkNotNull(capturedSelectableInfo)
        assertEquals("Tile leading icon row inside MochiSwipeRow must publish 59.dp inset", 59.dp, swipeInfo.inset)
        assertTrue("Leading flag must propagate to shared ListItemInfo", swipeInfo.leading)
        assertEquals("Editing selectable row with tile icon must publish 99.dp inset", 99.dp, selectableInfo.inset)

        val wifiBounds = rule.onNodeWithTag("wifiRow").fetchSemanticsNode().boundsInRoot
        val dividerY = (wifiBounds.bottom - capturePos.y).roundToInt()
        val widthPx = with(rule.density) { 320.dp.roundToPx() }
        val iconZonePx = with(rule.density) { 30.dp.roundToPx() }
        val textZoneOffsetPx = with(rule.density) { 80.dp.roundToPx() }

        // LTR: divider starts at 59.dp (does NOT cut across [0, 59.dp) icon area) and extends to right edge
        val ltrPixels = captureViewPixels(hostView, capturePos, captureSize)
        assertFalse(
            "LTR divider must not cut across leading icon at x=30.dp",
            hasRedDividerNearY(ltrPixels, iconZonePx, dividerY),
        )
        assertTrue(
            "LTR divider must be drawn in text region at x=80.dp",
            hasRedDividerNearY(ltrPixels, textZoneOffsetPx, dividerY),
        )

        // Switch to RTL: divider mirrors to [0, width - 59.dp] and leaves right-side leading icon uncut
        rule.runOnIdle { layoutDir = LayoutDirection.Rtl }
        rule.waitForIdle()

        val rtlPixels = captureViewPixels(hostView, capturePos, captureSize)
        assertFalse(
            "RTL divider must not cut across mirrored right-side leading icon",
            hasRedDividerNearY(rtlPixels, widthPx - iconZonePx, dividerY),
        )
        assertTrue(
            "RTL divider must be drawn in mirrored text region",
            hasRedDividerNearY(rtlPixels, widthPx - textZoneOffsetPx, dividerY),
        )
    }

    @Test
    fun threeButtonSwipeRowOpensCleanlyAndClosingDoesNotTriggerFullSwipeDelete() {
        var deletedCount = 0
        var pinCount = 0
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                Box(Modifier.width(360.dp)) {
                    MochiSwipeRow(
                        actions = listOf(
                            MochiSwipeAction("删除", Color.Red, onClick = { deletedCount++ }, removesRow = true),
                            MochiSwipeAction("置顶", Color.Blue, onClick = { pinCount++ }, removesRow = false),
                            MochiSwipeAction("更多", Color.Gray, onClick = {}, removesRow = false),
                        ),
                        modifier = Modifier.testTag("swipe3"),
                    ) {
                        MochiListRow("Three Actions", onClick = {})
                    }
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()

        val dragOpenPx = with(rule.density) { 228.dp.toPx() }
        // 1. Swipe left to ~228.dp (> 360 * 0.6 = 216.dp, < armThreshold = 260.dp) and release slowly
        rule.onNodeWithTag("swipe3").performTouchInput {
            val start = Offset(width * 0.9f, centerY)
            down(start)
            val steps = 12
            for (step in 1..steps) {
                advanceEventTime(16L)
                moveTo(Offset(start.x - dragOpenPx * step / steps, centerY))
            }
            repeat(4) {
                advanceEventTime(40L)
                moveBy(Offset.Zero)
            }
            up()
        }
        repeat(30) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }

        assertEquals("Opening 3-button row to 228.dp must not arm full-swipe delete", 0, deletedCount)
        assertEquals("Row should be registered as open", 1, SwipeRowGroup.openCount)
        assertNotNull(rule.onNodeWithText("删除").fetchSemanticsNode())

        // 2a. Drag right from exposed row body (width * 0.2f) through [-228.dp, -216.dp] and closed
        val nudgeRightPx = with(rule.density) { 12.dp.toPx() }
        rule.onNodeWithTag("swipe3").performTouchInput {
            val start = Offset(width * 0.2f, centerY)
            down(start)
            for (step in 1..4) {
                advanceEventTime(16L)
                moveTo(Offset(start.x + nudgeRightPx * step / 4f, centerY))
            }
            for (step in 1..10) {
                advanceEventTime(16L)
                moveTo(Offset(start.x + nudgeRightPx + dragOpenPx * step / 10f, centerY))
            }
            repeat(3) {
                advanceEventTime(40L)
                moveBy(Offset.Zero)
            }
            up()
        }
        repeat(35) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }

        assertEquals("Closing a 3-button swipe row from body must never trigger full-swipe delete", 0, deletedCount)
        assertEquals("Row should settle closed after body drag", 0, SwipeRowGroup.openCount)

        // 2b. Re-open and drag right starting over the action buttons area (width * 0.55f) to close
        rule.onNodeWithTag("swipe3").performTouchInput {
            val start = Offset(width * 0.9f, centerY)
            down(start)
            for (step in 1..10) {
                advanceEventTime(16L)
                moveTo(Offset(start.x - dragOpenPx * step / 10f, centerY))
            }
            repeat(4) {
                advanceEventTime(40L)
                moveBy(Offset.Zero)
            }
            up()
        }
        repeat(35) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals(1, SwipeRowGroup.openCount)

        rule.onNodeWithTag("swipe3").performTouchInput {
            val start = Offset(width * 0.55f, centerY)
            down(start)
            for (step in 1..10) {
                advanceEventTime(16L)
                moveTo(Offset((start.x + dragOpenPx * 0.85f * step / 10f).coerceAtMost(width - 4f), centerY))
            }
            repeat(3) {
                advanceEventTime(40L)
                moveBy(Offset.Zero)
            }
            up()
        }
        repeat(35) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals("Closing over action area must not trigger delete or button click", 0, deletedCount)
        assertEquals(0, pinCount)
        assertEquals("Row should settle closed after action-area drag", 0, SwipeRowGroup.openCount)

        // 3. Open again, tap non-removing "置顶", and attempt re-entrant drag during 120ms pulse window
        rule.onNodeWithTag("swipe3").performTouchInput {
            val start = Offset(width * 0.9f, centerY)
            down(start)
            for (step in 1..10) {
                advanceEventTime(16L)
                moveTo(Offset(start.x - dragOpenPx * step / 10f, centerY))
            }
            repeat(4) {
                advanceEventTime(40L)
                moveBy(Offset.Zero)
            }
            up()
        }
        repeat(25) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        rule.onNodeWithText("置顶").performTouchInput {
            down(center)
            advanceEventTime(20L)
            up()
        }
        // Mid-pulse (60ms < 120ms): re-entrant drag must be ignored
        rule.mainClock.advanceTimeBy(60L)
        rule.waitForIdle()
        rule.onNodeWithTag("swipe3").performTouchInput {
            down(Offset(width * 0.8f, centerY))
            advanceEventTime(16L)
            moveBy(Offset(-120f, 0f))
            up()
        }
        repeat(35) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals(1, pinCount)
        assertEquals(0, deletedCount)
        assertEquals(0, SwipeRowGroup.openCount)
    }

    @Test
    fun reorderLongPressInPlaceConsumesUpWithoutClickingAndGuardsMultiTouchAndCancel() {
        val clicks = mutableListOf<String>()
        val moves = mutableListOf<Pair<Int, Int>>()
        lateinit var reorderState: MochiReorderState
        val items = listOf("A", "B", "C")

        rule.mainClock.autoAdvance = false
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                reorderState = rememberMochiReorderState { from, to -> moves += from to to }
                Column(
                    Modifier
                        .width(320.dp)
                        .testTag("reorderContainer"),
                ) {
                    items.forEachIndexed { index, key ->
                        MochiListRow(
                            title = "Item $key",
                            onClick = { clicks += key },
                            modifier = Modifier
                                .mochiReorderable(reorderState, key, index, Color.White)
                                .testTag("row_$key"),
                        )
                    }
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()

        val containerTop = rule.onNodeWithTag("reorderContainer").fetchSemanticsNode().boundsInRoot.top
        val rowABounds = rule.onNodeWithTag("row_A").fetchSemanticsNode().boundsInRoot
        val rowBBounds = rule.onNodeWithTag("row_B").fetchSemanticsNode().boundsInRoot
        val posA = Offset(rowABounds.center.x, rowABounds.center.y - containerTop)
        val posB = Offset(rowBBounds.center.x, rowBBounds.center.y - containerTop)

        // 1. Short tap on row A still triggers onClick normally
        rule.onNodeWithTag("reorderContainer").performTouchInput {
            down(posA)
            advanceEventTime(40L)
            up()
        }
        rule.mainClock.advanceTimeBy(100L)
        rule.waitForIdle()
        assertEquals(listOf("A"), clicks)

        // 2. Long-press row A and release in place without moving: must NOT trigger row A's onClick
        rule.onNodeWithTag("reorderContainer").performTouchInput {
            down(posA)
        }
        rule.mainClock.advanceTimeBy(600L)
        rule.waitForIdle()
        assertEquals("A", reorderState.draggingKey)

        rule.onNodeWithTag("reorderContainer").performTouchInput {
            up()
        }
        repeat(30) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals("Releasing after long-press lift must not trigger row onClick", listOf("A"), clicks)
        assertTrue("Stationary long-press release must not emit onMove", moves.isEmpty())
        assertFalse(reorderState.isDragging)

        // 3. Simultaneous two-finger long-press on row A and row B: only the first wins draggingKey
        rule.onNodeWithTag("reorderContainer").performTouchInput {
            down(0, posA)
            down(1, posB)
        }
        rule.mainClock.advanceTimeBy(600L)
        rule.waitForIdle()
        val winner = checkNotNull(reorderState.draggingKey)
        assertTrue(winner == "A" || winner == "B")
        rule.onNodeWithTag("reorderContainer").performTouchInput {
            cancel()
        }
        repeat(10) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals(null, reorderState.draggingKey)
        assertFalse("System cancel after two-finger drag must reset isDragging immediately", reorderState.isDragging)

        // 4. Long-press row A, drag past row B, then dispatch system cancel(): must reset without calling onMove
        rule.onNodeWithTag("reorderContainer").performTouchInput {
            down(posA)
        }
        rule.mainClock.advanceTimeBy(600L)
        rule.waitForIdle()
        assertEquals("A", reorderState.draggingKey)

        rule.onNodeWithTag("reorderContainer").performTouchInput {
            advanceEventTime(16L)
            moveTo(posB + Offset(0f, rowBBounds.height * 0.4f))
        }
        rule.mainClock.advanceTimeBy(32L)
        rule.waitForIdle()
        assertEquals(1, reorderState.hover)

        rule.onNodeWithTag("reorderContainer").performTouchInput {
            cancel()
        }
        repeat(10) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals(null, reorderState.draggingKey)
        assertFalse("Cancelled drag must reset isDragging immediately", reorderState.isDragging)
        assertTrue("Cancelled drag must not commit onMove", moves.isEmpty())
    }

    @Test
    fun indexBarInShortContainerAndLargeFontKeepsEndpointsAtFullHeightAndAlignsTouch() {
        val labels = ('A'..'Z').map { it.toString() }.toImmutableList()
        val selected = mutableListOf<Int>()
        var fontScale by mutableFloatStateOf(1f)

        rule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = fontScale)) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(
                        Modifier
                            .height(120.dp)
                            .clipToBounds()
                            .testTag("shortBox"),
                    ) {
                        MochiIndexBar(
                            labels = labels,
                            onSelect = { selected += it },
                            modifier = Modifier.testTag("indexBar"),
                        )
                    }
                }
            }
        }
        rule.waitForIdle()

        for (scale in listOf(1f, 1.8f)) {
            rule.runOnIdle {
                fontScale = scale
                selected.clear()
            }
            rule.waitForIdle()

            val barBounds = rule.onNodeWithTag("indexBar").fetchSemanticsNode().boundsInRoot
            val firstBounds = rule.onNodeWithText("A").fetchSemanticsNode().boundsInRoot
            val lastBounds = rule.onNodeWithText("Z").fetchSemanticsNode().boundsInRoot

            val minExpectedPx = with(rule.density) { 10.dp.toPx() }
            assertTrue("First label 'A' must not be compressed (h=${firstBounds.height})", firstBounds.height >= minExpectedPx)
            assertTrue("Last label 'Z' must not be compressed to 0px (h=${lastBounds.height})", lastBounds.height >= minExpectedPx)
            assertEquals("First and last labels must have equal natural height", firstBounds.height, lastBounds.height, 1f)
            assertTrue("First label must not be truncated at top", firstBounds.top >= barBounds.top - 0.5f)
            assertTrue("Last label must not be truncated at bottom", lastBounds.bottom <= barBounds.bottom + 0.5f)

            // Every placed label's visual center must map back to its exact index when touched
            var placedCount = 0
            for (index in labels.indices) {
                val matching = rule
                    .onAllNodesWithText(labels[index], useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .filter {
                        it.layoutInfo.isPlaced &&
                            it.boundsInRoot.height > 0f &&
                            it.boundsInRoot.width <= barBounds.width + 4f
                    }
                if (matching.isEmpty()) continue
                placedCount++
                val nodeBounds = matching.single().boundsInRoot
                assertTrue("Sampled label ${labels[index]} must have full height", nodeBounds.height >= minExpectedPx)
                val localCenter = Offset(barBounds.width / 2f, nodeBounds.center.y - barBounds.top)
                selected.clear()
                rule.onNodeWithTag("indexBar").performTouchInput {
                    down(localCenter)
                    up()
                }
                rule.waitForIdle()
                assertEquals(
                    "Touching visual center of '${labels[index]}' at scale=$scale must select index $index",
                    listOf(index),
                    selected,
                )
            }
            assertTrue("Expected at least 3 sampled labels at scale=$scale, got $placedCount", placedCount >= 3)
            assertTrue("Expected subsampling in 120.dp container at scale=$scale, got $placedCount", placedCount < labels.size)
        }
    }

    @Test
    fun swipeRowFullSwipeReverseFlingCancelsWithoutDeletingRow() {
        var deletedCount = 0
        var archivedCount = 0

        rule.mainClock.autoAdvance = false
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                Box(Modifier.width(360.dp)) {
                    MochiSwipeRow(
                        actions = listOf(
                            MochiSwipeAction("删除", Color.Red, onClick = { deletedCount++ }, removesRow = true),
                        ),
                        leadingActions = listOf(
                            MochiSwipeAction("归档", Color.Blue, onClick = { archivedCount++ }, removesRow = true),
                        ),
                        modifier = Modifier.testTag("swipeFull"),
                    ) {
                        MochiListRow("Swipe Cancel Fling", onClick = {})
                    }
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()

        val fullDragPx = with(rule.density) { 260.dp.toPx() }
        val reverseFlickPx = with(rule.density) { 36.dp.toPx() }

        // 1. 左滑越过 60% 全滑阈值（armed = true）后，松手前向右猛甩取消：必须收回，绝不能误删
        rule.onNodeWithTag("swipeFull").performTouchInput {
            val start = Offset(width * 0.92f, centerY)
            down(start)
            for (step in 1..10) {
                advanceEventTime(16L)
                moveTo(Offset(start.x - fullDragPx * step / 10f, centerY))
            }
            // 松手瞬间以高反向速度向右回甩（位移仍在阈值外，但速度明确朝右收回）
            val deepLeft = start.x - fullDragPx
            for (step in 1..3) {
                advanceEventTime(8L)
                moveTo(Offset(deepLeft + reverseFlickPx * step / 3f, centerY))
            }
            up()
        }
        repeat(40) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals("拉过全滑阈值后向右猛甩取消绝不能误删该行", 0, deletedCount)
        assertEquals("反向猛甩取消后侧滑行应回到关闭态", 0, SwipeRowGroup.openCount)

        // 2. 右滑越过左侧 60% 全滑阈值后，松手前向左猛甩取消：同样必须收回不触发归档
        rule.onNodeWithTag("swipeFull").performTouchInput {
            val start = Offset(width * 0.08f, centerY)
            down(start)
            for (step in 1..10) {
                advanceEventTime(16L)
                moveTo(Offset(start.x + fullDragPx * step / 10f, centerY))
            }
            val deepRight = start.x + fullDragPx
            for (step in 1..3) {
                advanceEventTime(8L)
                moveTo(Offset(deepRight - reverseFlickPx * step / 3f, centerY))
            }
            up()
        }
        repeat(40) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals("右滑越过全滑阈值后向左猛甩取消绝不能误触发归档", 0, archivedCount)
        assertEquals(0, SwipeRowGroup.openCount)

        // 3. 正向全滑不回甩直接松手：仍正常触发全滑删除
        rule.onNodeWithTag("swipeFull").performTouchInput {
            val start = Offset(width * 0.92f, centerY)
            down(start)
            for (step in 1..10) {
                advanceEventTime(16L)
                moveTo(Offset(start.x - fullDragPx * step / 10f, centerY))
            }
            up()
        }
        repeat(45) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals("正向全滑松手应正常执行删除", 1, deletedCount)
    }

    @Test
    fun reorderStartingNewDragDuringPreviousRowSettleResetsLiftCleanly() {
        val moves = mutableListOf<Pair<Int, Int>>()
        lateinit var reorderState: MochiReorderState
        val items = mutableListOf("A", "B", "C")
        var orderVersion by mutableIntStateOf(0)

        rule.mainClock.autoAdvance = false
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                reorderState = rememberMochiReorderState { from, to ->
                    moves += from to to
                    items.add(to, items.removeAt(from))
                    orderVersion++
                }
                val ignored = orderVersion
                Column(
                    Modifier
                        .width(320.dp)
                        .testTag("reorderBox"),
                ) {
                    if (ignored >= 0) {
                        items.forEachIndexed { index, key ->
                            MochiListRow(
                                title = "Row $key",
                                modifier = Modifier
                                    .mochiReorderable(reorderState, key, index, Color.White)
                                    .testTag("r_$key"),
                            )
                        }
                    }
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()

        val boxTop = rule.onNodeWithTag("reorderBox").fetchSemanticsNode().boundsInRoot.top
        val rowABounds = rule.onNodeWithTag("r_A").fetchSemanticsNode().boundsInRoot
        val rowBBounds = rule.onNodeWithTag("r_B").fetchSemanticsNode().boundsInRoot
        val posA = Offset(rowABounds.center.x, rowABounds.center.y - boxTop)
        val posB = Offset(rowBBounds.center.x, rowBBounds.center.y - boxTop)

        // 1. 长按拖起 A 越过 B 后松手，仅推进 2 帧使 A 处于落位弹簧（settleKey == "A"）途中
        rule.onNodeWithTag("reorderBox").performTouchInput { down(posA) }
        rule.mainClock.advanceTimeBy(600L)
        rule.waitForIdle()
        assertEquals("A", reorderState.draggingKey)

        rule.onNodeWithTag("reorderBox").performTouchInput {
            advanceEventTime(16L)
            moveTo(posB + Offset(0f, rowBBounds.height * 0.45f))
            advanceEventTime(16L)
            up()
        }
        repeat(2) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals(listOf(0 to 1), moves)
        assertEquals("A", reorderState.settleKey)
        assertTrue("A 落位途中 settleLift 应尚未归零", reorderState.settleLift.value > 0.3f)

        // 2. 在 A 落位动画未完时立即拖起另一行 C：新行 lift 必须从 0f 独立起步，且安全结束 A 的落位态
        rule.runOnIdle { reorderState.start("C") }
        assertEquals("C", reorderState.draggingKey)
        assertEquals("旧行的 settleKey 应安全清理结束", null, reorderState.settleKey)
        assertEquals("新拖起行的 lift 必须从 0f 平滑起步而不抢占旧行残值", 0f, reorderState.lift.value, 0.001f)

        rule.runOnIdle { reorderState.cancelDrag("C") }
        rule.mainClock.advanceTimeBy(32L)
        rule.waitForIdle()
        assertFalse(reorderState.isDragging)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun indexBarRapidScrubKeepsBubbleLetterCrispAndVisible() {
        lateinit var hostView: View
        var capturePos = Offset.Zero
        var captureSize = IntSize.Zero
        val labels = ('A'..'Z').map { it.toString() }.toImmutableList()
        val selected = mutableListOf<Int>()
        val vividScheme = lightColorScheme().copy(primary = Color.Blue)

        rule.mainClock.autoAdvance = false
        rule.setContent {
            hostView = LocalView.current
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = vividScheme, systemBarAppearance = false) {
                    Box(
                        Modifier
                            .width(220.dp)
                            .height(340.dp)
                            .background(Color.White)
                            .onGloballyPositioned {
                                capturePos = it.positionInRoot()
                                captureSize = it.size
                            },
                    ) {
                        MochiIndexBar(
                            labels = labels,
                            onSelect = { selected += it },
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .testTag("scrubBar"),
                        )
                    }
                }
            }
        }
        repeat(3) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }

        val barBounds = rule.onNodeWithTag("scrubBar").fetchSemanticsNode().boundsInRoot
        // 按住索引条顶端并等待气泡弹出成形
        rule.onNodeWithTag("scrubBar").performTouchInput {
            down(Offset(barBounds.width / 2f, 12f))
        }
        repeat(16) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }

        // 每帧快速扫过不同字母（模拟手指高速上下扫动，每 16ms 切换一次字母）
        val stepCount = 8
        for (s in 1..stepCount) {
            val y = 12f + (barBounds.height - 24f) * (s * 0.85f / stepCount)
            rule.onNodeWithTag("scrubBar").performTouchInput {
                advanceEventTime(16L)
                moveTo(Offset(barBounds.width / 2f, y))
            }
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }

        // 刚切到新字母仅 1 帧时通过 HardwareRenderer 截取气泡区域（索引条左侧区域）：放大预览字母必须清晰锐利可见
        var pixels: PixelMap? = null
        rule.runOnIdle {
            val safeW = max(hostView.width, (capturePos.x + captureSize.width).roundToInt()).coerceAtLeast(1)
            val safeH = max(hostView.height, (capturePos.y + captureSize.height).roundToInt()).coerceAtLeast(1)
            android.media.ImageReader.newInstance(safeW, safeH, android.graphics.PixelFormat.RGBA_8888, 2).use { reader ->
                val renderer = android.graphics.HardwareRenderer().apply { setSurface(reader.surface) }
                try {
                    val node = android.graphics.RenderNode("index-bar-test").apply { setPosition(0, 0, safeW, safeH) }
                    val rc = node.beginRecording(safeW, safeH)
                    try {
                        rc.drawColor(android.graphics.Color.WHITE)
                        hostView.draw(rc)
                    } finally {
                        node.endRecording()
                    }
                    renderer.setContentRoot(node)
                    renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
                    reader.acquireNextImage().use { image ->
                        checkNotNull(image)
                        val plane = image.planes[0]
                        val rowPadding = plane.rowStride - plane.pixelStride * safeW
                        val padded = Bitmap.createBitmap(safeW + rowPadding / plane.pixelStride, safeH, Bitmap.Config.ARGB_8888)
                        padded.copyPixelsFromBuffer(plane.buffer)
                        val left = capturePos.x.roundToInt().coerceIn(0, safeW - 1)
                        val top = capturePos.y.roundToInt().coerceIn(0, safeH - 1)
                        val cropW = captureSize.width.coerceIn(1, safeW - left)
                        val cropH = captureSize.height.coerceIn(1, safeH - top)
                        pixels = Bitmap.createBitmap(padded, left, top, cropW, cropH).asImageBitmap().toPixelMap()
                    }
                } finally {
                    renderer.destroy()
                }
            }
        }
        val capturedPixels = checkNotNull(pixels)
        val bubbleRightX = (barBounds.left - capturePos.x - 4f).roundToInt().coerceIn(1, capturedPixels.width)
        var blueBubbleGlyphPixels = 0
        for (y in 0 until capturedPixels.height) {
            for (x in 0 until bubbleRightX) {
                val c = capturedPixels[x, y]
                if (c.blue > 0.65f && c.blue - c.red > 0.3f) {
                    blueBubbleGlyphPixels++
                }
            }
        }
        assertTrue(
            "快速滑选索引条时气泡内放大字母必须清晰可见 (bluePixels=$blueBubbleGlyphPixels)",
            blueBubbleGlyphPixels > 30,
        )
        assertTrue("快速扫动应连续回调多个字母索引", selected.distinct().size >= 5)

        rule.onNodeWithTag("scrubBar").performTouchInput { up() }
        repeat(20) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
    }

    @Test
    fun disclosureRapidDoubleToggleSynchronizesHeightAndAlphaWithoutBlankFlash() {
        var expanded by mutableStateOf(true)
        var observedChildAlpha = -1f
        val testColors = MochiListColors(
            container = Color.White,
            content = Color.Black,
            secondary = Color.Gray,
            divider = Color.LightGray,
            highlight = Color.Transparent,
            accent = Color.Blue,
            destructive = Color.Red,
        )

        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.width(320.dp).background(Color.White)) {
                        MochiListSection(colors = testColors, modifier = Modifier.testTag("discCard")) {
                            MochiListDisclosure(
                                title = "显示设置",
                                expanded = expanded,
                                onExpandedChange = { expanded = it },
                                modifier = Modifier.testTag("discHeader"),
                                colors = testColors,
                            ) {
                                val fadeReader = LocalListDisclosureFade.current
                                MochiListRow(
                                    title = "子项一",
                                    colors = testColors,
                                    modifier = Modifier
                                        .graphicsLayer { observedChildAlpha = fadeReader?.invoke() ?: 1f }
                                        .onGloballyPositioned {
                                            observedChildAlpha = fadeReader?.invoke() ?: 1f
                                        },
                                )
                                MochiListRow(title = "子项二", colors = testColors)
                            }
                        }
                    }
                }
            }
        }
        repeat(40) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals(1f, observedChildAlpha, 0.01f)

        // 1. 点击收起，推进 160ms（刚过 120ms 淡出、卡片高度正处于收起弹簧中途），立即再次点击重开：
        //    首帧子行透明度必须与卡片剩余开合度同步，绝不能掉回 0f 造成白底闪烁
        rule.onNodeWithTag("discHeader").performTouchInput { click() }
        repeat(10) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertFalse(expanded)
        rule.runOnIdle { observedChildAlpha = -1f }

        rule.onNodeWithTag("discHeader").performTouchInput { click() }
        rule.mainClock.advanceTimeBy(16L)
        rule.waitForIdle()
        assertTrue(expanded)
        assertTrue(
            "收起未完重开首帧子行透明度须对齐卡片当前剩余开合比例，不得从 0 闪白 (alpha=$observedChildAlpha)",
            observedChildAlpha > 0.35f,
        )

        repeat(25) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals(1f, observedChildAlpha, 0.01f)

        // 2. 同帧快速双击标题行：两次状态反转均不得被吞，最终状态保持一致
        rule.onNodeWithTag("discHeader").performTouchInput {
            click()
            advanceEventTime(20L)
            click()
        }
        repeat(25) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertTrue("同帧快速双击展开行后应回到原展开态", expanded)
        assertEquals(1f, observedChildAlpha, 0.01f)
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

    private fun hasRedDividerNearY(pixels: PixelMap, x: Int, centerY: Int): Boolean {
        val safeX = x.coerceIn(0, pixels.width - 1)
        for (dy in -2..2) {
            val y = (centerY + dy).coerceIn(0, pixels.height - 1)
            val c = pixels[safeX, y]
            if (c.red > 0.7f && c.red - c.green > 0.25f && abs(c.green - c.blue) < 0.2f) {
                return true
            }
        }
        return false
    }
}
