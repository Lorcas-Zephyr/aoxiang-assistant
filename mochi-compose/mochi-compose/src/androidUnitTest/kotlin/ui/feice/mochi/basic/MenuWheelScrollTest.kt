// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.menu.DropdownScroller
import ui.feice.mochi.basic.menu.menuWheelScroll
import ui.feice.mochi.gesture.MochiController
import ui.feice.mochi.theme.MochiTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h520dp-port-xhdpi")
@OptIn(ExperimentalTestApi::class)
class MenuWheelScrollTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun menuWheelScrollConsumesOnlyWhenPositionMoves() {
        var unconsumedWheelEvents = 0
        lateinit var controller: MochiController

        rule.setContent {
            val density = LocalDensity.current
            val scope = rememberCoroutineScope()
            val ctrl = remember {
                MochiController().apply {
                    itemHeightPx = with(density) { 44.dp.toPx() }
                    maxScroll = with(density) { 200.dp.toPx() }
                }
            }
            controller = ctrl
            val scroller = remember(ctrl, density) { DropdownScroller(ctrl, scope, density) }

            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val ev = awaitPointerEvent(PointerEventPass.Final)
                                if (ev.type == PointerEventType.Scroll && ev.changes.none { it.isConsumed }) {
                                    unconsumedWheelEvents++
                                }
                            }
                        }
                    },
            ) {
                Box(
                    Modifier
                        .size(220.dp, 300.dp)
                        .testTag("wheelPanel")
                        .menuWheelScroll(enabled = true, controller = ctrl, scroller = scroller),
                )
            }
        }

        // 在顶部向上滚轮：位置未变，不消费事件
        rule.onNodeWithTag("wheelPanel").performMouseInput { scroll(-2f) }
        rule.runOnIdle {
            assertEquals(0f, controller.scroll, 0.01f)
            assertEquals(1, unconsumedWheelEvents)
        }

        // 向下滚轮：推进滚动并消费事件
        rule.onNodeWithTag("wheelPanel").performMouseInput { scroll(1f) }
        rule.runOnIdle {
            assertTrue(controller.scroll > 0f)
            assertEquals(1, unconsumedWheelEvents)
        }

        // 滚到底部后继续向下滚轮：触底那一下消费，已在底部后再滚不再消费
        rule.onNodeWithTag("wheelPanel").performMouseInput { scroll(10f) }
        rule.runOnIdle {
            assertEquals(controller.maxScroll, controller.scroll, 0.01f)
            assertEquals(1, unconsumedWheelEvents)
        }
        rule.onNodeWithTag("wheelPanel").performMouseInput { scroll(1f) }
        rule.runOnIdle {
            assertEquals(controller.maxScroll, controller.scroll, 0.01f)
            assertEquals(2, unconsumedWheelEvents)
        }
    }

    @Test
    fun wheelScrollMovesLongDropdownToBottomItem() {
        var expanded by mutableStateOf(true)
        var picked by mutableIntStateOf(-1)
        val items = (1..15).map { i -> MochiItem("选项 $i") }.toImmutableList()

        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        MochiDropdown(
                            expanded = expanded,
                            onExpandedChange = { expanded = it },
                            items = items,
                            onItemClick = { picked = it },
                        ) { Text("选择") }
                    }
                }
            }
        }

        rule.onNodeWithText("选项 1").assertIsDisplayed()
        assertFalse(rule.onAllNodes(hasText("选项 15")).fetchSemanticsNodes().isNotEmpty())

        val menuPane = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle))
        menuPane.performMouseInput {
            moveTo(center)
            repeat(6) { scroll(1f) }
        }

        rule.onNodeWithText("选项 15").assertIsDisplayed().performClick()
        rule.runOnIdle {
            assertEquals(14, picked)
        }
    }

    @Test
    fun wheelScrollTargetsActiveSubmenuWithoutMovingParentMenu() {
        var expanded by mutableStateOf(true)
        var pickedChild = ""
        val subItems = (1..15).map { i ->
            MochiItem("子项 $i", onClick = { pickedChild = "子项 $i" })
        }.toImmutableList()
        val rootItems = buildList {
            add(MochiItem("更多操作", submenu = subItems))
            for (i in 2..15) add(MochiItem("父项 $i"))
        }.toImmutableList()

        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        MochiDropdown(
                            expanded = expanded,
                            onExpandedChange = { expanded = it },
                            items = rootItems,
                            onItemClick = {},
                        ) { Text("打开菜单") }
                    }
                }
            }
        }

        rule.onNodeWithText("更多操作").assertIsDisplayed().performClick()
        rule.onNodeWithText("子项 1").assertIsDisplayed()

        val submenuPane = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle))
        submenuPane.performMouseInput {
            moveTo(center)
            repeat(7) { scroll(1f) }
        }

        rule.onNodeWithText("子项 15").assertIsDisplayed().performClick()
        rule.runOnIdle {
            assertEquals("子项 15", pickedChild)
        }
    }
}
