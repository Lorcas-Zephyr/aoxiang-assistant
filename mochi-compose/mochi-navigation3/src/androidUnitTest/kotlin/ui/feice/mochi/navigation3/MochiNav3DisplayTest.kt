// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation3

import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.basic.Text
import ui.feice.mochi.navigation.MochiPageTransition
import ui.feice.mochi.theme.MochiTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MochiNav3DisplayTest {
    @get:Rule
    val rule = createComposeRule()

    private data object Home : NavKey

    private data object Settings : NavKey

    /** 自带子栈的页，按实例比较身份 */
    private class Downloads : NavKey {
        val backStack = NavBackStack<NavKey>(Search)
    }

    private data object Search : NavKey

    private data class Addon(val id: Int) : NavKey

    class PageModel : ViewModel() {
        var cleared = false

        override fun onCleared() {
            cleared = true
        }
    }

    private lateinit var dispatcher: OnBackPressedDispatcher

    @Test
    fun nestedStacksKeepViewModelsUntilTheirPageIsRemoved() {
        val downloads = Downloads()
        val outer = NavBackStack<NavKey>(Home, downloads)
        val models = HashMap<NavKey, PageModel>()
        rule.setContent {
            MochiTheme {
                dispatcher = LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
                MochiNav3Display(
                    backStack = outer,
                    onBack = { outer.removeAt(outer.lastIndex) },
                    entryDecorators = listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        rememberViewModelStoreNavEntryDecorator(),
                    ),
                    entryProvider = entryProvider {
                        entry<Home> { Text("home") }
                        entry<Settings>(metadata = MochiNav3Metadata.transition(MochiPageTransition.IosModal)) { Text("settings") }
                        entry<Downloads> { key ->
                            MochiNav3Display(
                                backStack = key.backStack,
                                onBack = { key.backStack.removeAt(key.backStack.lastIndex) },
                                entryDecorators = listOf(
                                    rememberSaveableStateHolderNavEntryDecorator(),
                                    rememberViewModelStoreNavEntryDecorator(),
                                ),
                                entryProvider = entryProvider {
                                    entry<Search> {
                                        models[it] = viewModel { PageModel() }
                                        Text("search")
                                    }
                                    entry<Addon> {
                                        models[it] = viewModel { PageModel() }
                                        Text("addon ${it.id}")
                                    }
                                },
                            )
                        }
                    },
                )
            }
        }
        rule.runOnIdle { downloads.backStack.add(Addon(7)) }
        rule.onNodeWithText("addon 7").assertExists()
        val search = models.getValue(Search)
        val addon = models.getValue(Addon(7))
        assertNotSame(search, addon)

        // 外层再盖两页，内层离开组合，ViewModel 还在
        rule.runOnIdle { outer.addAll(listOf(Settings, Home)) }
        rule.waitForIdle()
        rule.onAllNodesWithText("addon 7").assertCountEquals(0)
        swipeBack()
        swipeBack()
        rule.onNodeWithText("addon 7").assertExists()
        assertSame(addon, models[Addon(7)])
        assertEquals(false, addon.cleared)

        // 先退内层，只清掉被移除那页
        swipeBack()
        assertEquals(1, downloads.backStack.size)
        assertEquals(2, outer.size)
        assertTrue(addon.cleared)
        assertEquals(false, search.cleared)

        swipeBack()
        assertEquals(listOf<NavKey>(Home), outer.toList())
        rule.onNodeWithText("home").assertExists()
        assertTrue(search.cleared)
    }

    private fun swipeBack() {
        rule.runOnIdle {
            dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 100f, 0f, BackEventCompat.EDGE_LEFT))
            dispatcher.dispatchOnBackProgressed(BackEventCompat(0f, 100f, 0.5f, BackEventCompat.EDGE_LEFT))
        }
        rule.waitForIdle()
        rule.runOnIdle { dispatcher.onBackPressed() }
        rule.waitForIdle()
    }
}
