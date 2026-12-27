// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation.typed

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@Serializable
private object TypedHomeKey

@Serializable
private data class TypedDetailKey(val id: Long)

@Serializable
private sealed interface TypedScreen

@Serializable
private data object ScreenHome : TypedScreen

@Serializable
private data class ScreenDetail(val id: Long) : TypedScreen

private interface PlainScreen

@Serializable
private class PlainDetail(val id: Long) : PlainScreen

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MochiTypedNavigatorTest {
    @get:Rule val rule = createComposeRule()

    private fun setContent(nav: (MochiTypedNavigator) -> Unit = {}) {
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                val navigator = rememberMochiTypedNavigator(TypedHomeKey)
                nav(navigator)
                MochiTypedNavHost(
                    navigator,
                    fallback = { route -> Text("unavailable $route") },
                ) {
                    entry<TypedHomeKey> { Text("home") }
                    entry<TypedDetailKey> { key -> Text("detail ${key.id}") }
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun pushPopAndPopToMapToTypedBackStack() {
        lateinit var nav: MochiTypedNavigator
        setContent { nav = it }

        rule.runOnIdle { assertEquals(listOf(TypedHomeKey), nav.backStack) }
        rule.onNodeWithText("home").assertIsDisplayed()

        rule.runOnIdle { nav.push(TypedDetailKey(1L)) }
        rule.waitForIdle()
        rule.runOnIdle { nav.push(TypedDetailKey(2L)) }
        rule.waitForIdle()

        rule.runOnIdle {
            assertEquals(listOf(TypedHomeKey, TypedDetailKey(1L), TypedDetailKey(2L)), nav.backStack)
            assertEquals(TypedDetailKey(2L), nav.current)
            assertTrue(nav.canPop)
        }
        rule.onNodeWithText("detail 2").assertIsDisplayed()

        rule.runOnIdle { assertTrue(nav.popTo(0)) }
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals(listOf(TypedHomeKey), nav.backStack)
            assertFalse(nav.canPop)
            assertFalse(nav.popTo(0))
        }
        rule.onNodeWithText("home").assertIsDisplayed()
    }

    @Test
    fun keysHeldAsParentTypeOpenTheirOwnPage() {
        lateinit var nav: MochiTypedNavigator
        val root: TypedScreen = ScreenHome
        val seen = mutableListOf<PlainDetail>()
        var label by mutableStateOf("a")
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                nav = rememberMochiTypedNavigator(root)
                val current = label
                MochiTypedNavHost(nav) {
                    entry<ScreenHome> { Text("home") }
                    entry<ScreenDetail> { key -> Text("detail ${key.id}") }
                    entry<PlainDetail> { key ->
                        SideEffect { seen += key }
                        Text("plain ${key.id} $current")
                    }
                }
            }
        }
        rule.onNodeWithText("home").assertIsDisplayed()

        val sealed: TypedScreen = ScreenDetail(3L)
        rule.runOnIdle { nav.push(sealed) }
        rule.waitForIdle()
        rule.onNodeWithText("detail 3").assertIsDisplayed()
        rule.runOnIdle { assertEquals(listOf(ScreenHome, ScreenDetail(3L)), nav.backStack) }

        val plain: PlainScreen = PlainDetail(4L)
        rule.runOnIdle { nav.push(plain) }
        rule.waitForIdle()
        rule.onNodeWithText("plain 4 a").assertIsDisplayed()

        // 普通类没有 equals：重组时也要拿到同一个实例
        rule.runOnIdle { label = "b" }
        rule.waitForIdle()
        rule.onNodeWithText("plain 4 b").assertIsDisplayed()
        rule.runOnIdle {
            assertTrue(seen.size > 1)
            assertTrue(seen.all { it === seen.first() })
        }
    }

    @Test
    fun restoredStackDecodesBackToTypedKeys() {
        val restoration = StateRestorationTester(rule)
        var nav: MochiTypedNavigator? = null
        restoration.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                val navigator = rememberMochiTypedNavigator(TypedHomeKey)
                nav = navigator
                MochiTypedNavHost(navigator) {
                    entry<TypedHomeKey> { Text("home") }
                    entry<TypedDetailKey> { key -> Text("detail ${key.id}") }
                }
            }
        }
        rule.runOnIdle { nav!!.push(TypedDetailKey(42L)) }
        rule.waitForIdle()

        restoration.emulateSavedInstanceStateRestore()
        rule.waitForIdle()

        rule.runOnIdle {
            assertEquals(listOf(TypedHomeKey, TypedDetailKey(42L)), nav!!.backStack)
            assertEquals(TypedDetailKey(42L), nav!!.current)
        }
        rule.onNodeWithText("detail 42").assertIsDisplayed()
    }

    @Test
    fun unregisteredStringRouteFallsBackAndDecodesToNull() {
        lateinit var nav: MochiTypedNavigator
        setContent { nav = it }

        rule.runOnIdle { nav.mochiNavigator.push("legacy/route") }
        rule.waitForIdle()

        rule.onNodeWithText("unavailable legacy/route").assertIsDisplayed()
        rule.runOnIdle {
            assertNull(nav.decodeRoute("legacy/route"))
            val route = nav.mochiNavigator.backStack.first()
            assertEquals(TypedHomeKey, nav.decodeRoute(route))
        }
    }
}
