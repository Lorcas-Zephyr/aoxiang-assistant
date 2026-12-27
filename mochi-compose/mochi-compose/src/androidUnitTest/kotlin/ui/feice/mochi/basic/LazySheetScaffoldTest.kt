// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.theme.MochiTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-port-xhdpi")
class LazySheetScaffoldTest {
    @get:Rule val rule = createComposeRule()

    private val list = SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex)

    @Test
    @Config(qualifiers = "w900dp-h360dp-land-xhdpi")
    fun composesOnlyNearbyRowsAndKeepsTheHeaderPinnedAtTheEnd() {
        val seen = mutableSetOf<Int>()
        lateinit var sheet: MochiSheetState
        lateinit var state: LazyListState
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize())
                    sheet = rememberMochiSheetState(initial = MochiSheetDetent.Large)
                    state = rememberLazyListState()
                    MochiSheet(sheet) {
                        MochiLazySheetScaffold(
                            header = { MochiSheetHeader("网络", Modifier.testTag("header")) },
                            modifier = Modifier.testTag("sheet"),
                            listState = state,
                            contentPadding = PaddingValues(start = 12.dp, top = 200.dp, end = 16.dp, bottom = 24.dp),
                        ) {
                            mochiListSection(key = "networks") {
                                rows(1000, key = { it }) { i ->
                                    SideEffect { seen.add(i) }
                                    MochiListRow("Wi-Fi $i", modifier = Modifier.testTag("row$i"))
                                }
                            }
                        }
                    }
                }
            }
        }
        rule.runOnIdle { sheet.show() }
        val header = rule.onNodeWithTag("header").assertIsDisplayed().fetchSemanticsNode().boundsInWindow
        val body = rule.onNodeWithTag("sheet").fetchSemanticsNode().boundsInWindow
        val first = rule.onNodeWithTag("row0").assertIsDisplayed().fetchSemanticsNode().boundsInWindow
        val second = rule.onNodeWithTag("row1").assertIsDisplayed().fetchSemanticsNode().boundsInWindow
        assertTrue(first.top > header.bottom && first.top - header.bottom < with(rule.density) { 40.dp.toPx() })
        assertEquals(with(rule.density) { 20.dp.toPx() }, first.left - body.left, 1f)
        assertEquals(with(rule.density) { 24.dp.toPx() }, body.right - first.right, 1f)
        assertEquals(first.bottom, second.top, 1f)
        rule.runOnIdle {
            assertEquals(1000, state.layoutInfo.totalItemsCount)
            assertTrue("首屏组合了 " + seen.size + " 行", seen.size in 2..32)
            assertFalse(999 in seen)
        }
        rule.onNode(list).performScrollToIndex(999)
        val last = rule.onNodeWithTag("row999").assertIsDisplayed().fetchSemanticsNode().boundsInWindow
        assertTrue(body.bottom - last.bottom >= with(rule.density) { 24.dp.toPx() } - 1f)
        assertEquals(header, rule.onNodeWithTag("header").assertIsDisplayed().fetchSemanticsNode().boundsInWindow)
        rule.runOnIdle {
            assertFalse(state.canScrollForward)
            assertTrue(999 in seen)
        }
    }

    @Test
    fun expandsBeforeScrollingAndRestoresBothDetentAndListPosition() {
        val restoration = StateRestorationTester(rule)
        val dispatcher = NestedScrollDispatcher()
        val connection = object : NestedScrollConnection {}
        lateinit var sheet: MochiSheetState
        lateinit var state: LazyListState
        restoration.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize())
                    sheet = rememberSaveableMochiSheetState()
                    state = rememberLazyListState()
                    MochiSheet(sheet) {
                        MochiLazySheetScaffold(
                            header = { MochiSheetHeader("网络") },
                            listState = state,
                        ) {
                            items(500, key = { it }) { i ->
                                val row = Modifier.fillMaxWidth().height(48.dp)
                                Box(if (i == 0) row.nestedScroll(connection, dispatcher) else row)
                            }
                        }
                    }
                }
            }
        }
        rule.runOnIdle { sheet.show() }
        rule.runOnIdle {
            assertEquals(sheet.mediumTop, sheet.top.value, 1f)
            val travel = sheet.mediumTop - sheet.largeTop
            assertTrue(travel > 0f)
            val upward = Offset(0f, -travel - 40f)
            val consumed = dispatcher.dispatchPreScroll(upward, NestedScrollSource.UserInput)
            assertEquals(-travel, consumed.y, 1f)
            assertFalse(state.canScrollBackward)
            // 同一次手势继续上推，面板交出余量和惯性。
            assertEquals(Offset.Zero, dispatcher.dispatchPreScroll(Offset(0f, -12f), NestedScrollSource.UserInput))
            assertEquals(40f, state.dispatchRawDelta(consumed.y - upward.y), 1f)
        }
        rule.runOnIdle {
            assertEquals(sheet.largeTop, sheet.top.value, 1f)
            assertEquals(MochiSheetDetent.Large, sheet.targetDetent)
            assertTrue(state.canScrollBackward)
        }
        rule.onNode(list).performScrollToIndex(120)
        rule.runOnIdle { assertEquals(120, state.firstVisibleItemIndex) }
        restoration.emulateSavedInstanceStateRestore()
        rule.runOnIdle {
            assertTrue(sheet.isVisible)
            assertEquals(MochiSheetDetent.Large, sheet.targetDetent)
            assertEquals(sheet.largeTop, sheet.top.value, 1f)
            assertEquals(120, state.firstVisibleItemIndex)
        }
        rule.onNode(list).performScrollToIndex(0)
        rule.runOnIdle {
            assertFalse(state.canScrollBackward)
            val down = Offset(0f, sheet.mediumTop - sheet.largeTop)
            val consumed = dispatcher.dispatchPostScroll(Offset.Zero, down, NestedScrollSource.UserInput)
            assertEquals(down.y, consumed.y, 1f)
            dispatcher.coroutineScope.launch { dispatcher.dispatchPreFling(Velocity.Zero) }
        }
        rule.runOnIdle {
            assertEquals(sheet.mediumTop, sheet.top.value, 1f)
            assertEquals(MochiSheetDetent.Medium, sheet.targetDetent)
        }
    }
}
