// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MochiNavDisplayTest {
    @get:Rule
    val rule = createComposeRule()

    private data class Page(val name: String)

    private lateinit var dispatcher: OnBackPressedDispatcher
    private var nav: MochiNavigator? = null

    private fun pages(vararg names: String) = names.map(::Page).toTypedArray()

    private fun names() = nav!!.entries.map { it.route.removePrefix("Page(name=").removeSuffix(")") }

    @Composable
    private fun Display(stack: List<Page>, onBack: () -> Unit, content: @Composable (Page) -> Unit = { Text(it.name) }) {
        MochiTheme {
            dispatcher = LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
            MochiNavDisplay(stack, onBack, Modifier.fillMaxSize()) {
                nav = MochiNavigator.current
                content(it)
            }
        }
    }

    @Test
    fun editingTheListOpensAndClosesPages() {
        val stack = mutableStateListOf(*pages("a"))
        rule.setContent { Display(stack, { stack.removeAt(stack.lastIndex) }) }
        rule.runOnIdle { stack += Page("b") }
        rule.onNodeWithText("b").assertExists()
        assertEquals(listOf("a", "b"), rule.runOnIdle { names() })

        rule.runOnIdle { assertTrue(nav!!.pop()) }
        rule.waitForIdle()
        assertEquals(pages("a").toList(), stack.toList())
        assertEquals(listOf("a"), names())
        rule.runOnIdle { assertFalse(nav!!.pop()) }
    }

    @Test
    fun closingPageKeepsItsContentUntilTheTransitionEnds() {
        val stack = mutableStateListOf(*pages("a", "b"))
        rule.setContent { Display(stack, { stack.removeAt(stack.lastIndex) }) }
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { stack.removeAt(1) }
        rule.mainClock.advanceTimeBy(80)
        rule.onNodeWithText("b").assertExists()
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.onAllNodesWithText("b").assertCountEquals(0)
    }

    @Test
    fun replacingAndRearrangingSettlesToTheList() {
        val stack = mutableStateListOf(*pages("a", "b"))
        rule.setContent { Display(stack, { stack.removeAt(stack.lastIndex) }) }
        fun change(vararg next: String) {
            rule.runOnIdle {
                stack.clear()
                stack += pages(*next)
            }
            rule.waitForIdle()
            assertEquals(next.toList(), names())
            assertEquals(next.size > 1, nav!!.canPop)
        }
        change("a", "c") // 替换栈顶
        change("d") // 替换整个栈
        change("d", "e", "f", "g") // 一次打开多页
        change("d", "g") // 只去掉中间
        change("x", "d", "g") // 往底下插
        change("x") // 一次退多页
        change("x", "y", "x") // 同一页出现两次
        change("x", "y")
    }

    @Test
    fun backInTheSameFrameAsOpeningIsNotLost() {
        val stack = mutableStateListOf(*pages("a"))
        rule.setContent { Display(stack, { stack.removeAt(stack.lastIndex) }) }
        rule.runOnIdle {
            stack += Page("b")
            assertTrue(nav!!.pop())
        }
        rule.waitForIdle()
        assertEquals(pages("a").toList(), stack.toList())
        assertEquals(listOf("a"), names())
    }

    @Test
    fun backRightAfterOpeningSeveralPagesRevealsTheOneBelow() {
        val stack = mutableStateListOf(*pages("a"))
        rule.setContent { Display(stack, { stack.removeAt(stack.lastIndex) }) }
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { stack += pages("b", "c") }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(80)
        rule.runOnIdle { assertTrue(nav!!.pop()) }
        assertEquals(pages("a", "b").toList(), stack.toList())
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(listOf("a", "b"), names())
        rule.onNodeWithText("b").assertExists()
    }

    @Test
    fun emptyListKeepsTheLastPage() {
        val stack = mutableStateListOf(*pages("a"))
        rule.setContent { Display(stack, {}) }
        rule.runOnIdle { stack.clear() }
        rule.onNodeWithText("a").assertExists()
    }

    @Test
    fun immutableListsFromStateWork() {
        var stack by mutableStateOf(pages("a", "b", "c").toList())
        rule.setContent { Display(stack, { stack = stack.dropLast(1) }) }
        rule.runOnIdle { nav!!.popTo(0) }
        rule.waitForIdle()
        assertEquals(pages("a").toList(), stack)
        assertEquals(listOf("a"), names())
    }

    @Test
    fun interceptedPredictiveBackReturnsThePageToItsPlace() {
        val stack = mutableStateListOf(*pages("a", "b"))
        var requests = 0
        rule.setContent { Display(stack, { requests++ }) }
        swipeBack()
        assertEquals(1, requests)
        val top = nav!!.entries.last()
        assertFalse(top.closing)
        assertEquals(1f, top.progress.value, 0f)
        assertEquals(0f, top.back.value, 0f)
        assertFalse(nav!!.isTransitioning)
    }

    @Test
    fun nestedBackLeavesTheInnerStackFirst() {
        val outer = mutableStateListOf(*pages("home", "downloads"))
        val inner = mutableStateListOf(*pages("list", "detail"))
        var innerNav: MochiNavigator? = null
        rule.setContent {
            Display(outer, { outer.removeAt(outer.lastIndex) }) { page ->
                if (page.name == "downloads") {
                    MochiNavDisplay(inner, { inner.removeAt(inner.lastIndex) }) {
                        innerNav = MochiNavigator.current
                        Text(it.name)
                    }
                } else {
                    Text(page.name)
                }
            }
        }
        rule.waitForIdle()

        // 跟手的是内层，外层不动
        rule.runOnIdle {
            dispatcher.dispatchOnBackStarted(back(0f))
            dispatcher.dispatchOnBackProgressed(back(0.5f))
        }
        rule.waitForIdle()
        assertTrue(innerNav!!.isTransitioning)
        assertFalse(nav!!.isTransitioning)
        rule.runOnIdle { dispatcher.onBackPressed() }
        rule.waitForIdle()
        assertEquals(1, inner.size)
        assertEquals(2, outer.size)

        // 内层只剩一页，轮到外层跟手
        rule.runOnIdle {
            dispatcher.dispatchOnBackStarted(back(0f))
            dispatcher.dispatchOnBackProgressed(back(0.5f))
        }
        rule.waitForIdle()
        assertTrue(nav!!.isTransitioning)
        rule.runOnIdle { dispatcher.onBackPressed() }
        rule.waitForIdle()
        assertEquals(1, outer.size)
        assertEquals(1, inner.size)
    }

    @Test
    fun coveredInnerStackDoesNotTakeTheBackGesture() {
        val outer = mutableStateListOf(*pages("tabs"))
        val inner = mutableStateListOf(*pages("list"))
        rule.setContent {
            Display(outer, { outer.removeAt(outer.lastIndex) }) { page ->
                if (page.name == "tabs") {
                    MochiNavDisplay(inner, { inner.removeAt(inner.lastIndex) }) { Text(it.name) }
                } else {
                    Text(page.name)
                }
            }
        }
        rule.runOnIdle { inner += Page("detail") }
        rule.waitForIdle()
        rule.runOnIdle { outer += Page("player") }
        rule.waitForIdle()
        swipeBack()
        assertEquals(1, outer.size)
        assertEquals(2, inner.size)
        swipeBack()
        assertEquals(1, inner.size)
    }

    @Test
    fun nestedPageStateSurvivesBeingCoveredAndRestored() {
        val outer = mutableStateListOf(*pages("tabs"))
        val inner = mutableStateListOf(*pages("list", "detail"))
        var seed = 0
        val seen = HashMap<String, Int>()
        val restoration = StateRestorationTester(rule)
        restoration.setContent {
            Display(outer, { outer.removeAt(outer.lastIndex) }) { page ->
                if (page.name == "tabs") {
                    MochiNavDisplay(inner, { inner.removeAt(inner.lastIndex) }) { child ->
                        val number by rememberSaveable { mutableIntStateOf(++seed) }
                        seen[child.name] = number
                        Text(child.name)
                    }
                } else {
                    Column { Text(page.name) }
                }
            }
        }
        rule.waitForIdle()
        val before = seen.toMap()
        // 盖两层，tabs 页会离开组合
        rule.runOnIdle { outer += pages("one", "two") }
        rule.waitForIdle()
        rule.onAllNodesWithText("detail").assertCountEquals(0)
        restoration.emulateSavedInstanceStateRestore()
        seen.clear()
        rule.runOnIdle { nav!!.popTo(0) }
        rule.waitForIdle()
        rule.onNodeWithText("detail").assertExists()
        assertEquals(before["detail"], seen["detail"])
    }

    private fun back(progress: Float) = BackEventCompat(0f, 100f, progress, BackEventCompat.EDGE_LEFT)

    private fun swipeBack() {
        rule.runOnIdle {
            dispatcher.dispatchOnBackStarted(back(0f))
            dispatcher.dispatchOnBackProgressed(back(0.4f))
        }
        rule.waitForIdle()
        rule.runOnIdle { dispatcher.onBackPressed() }
        rule.waitForIdle()
    }
}
