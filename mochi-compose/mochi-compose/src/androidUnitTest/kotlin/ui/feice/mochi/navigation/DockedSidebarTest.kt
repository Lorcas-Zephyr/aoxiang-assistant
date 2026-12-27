// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import android.view.View
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.horizontalSafeInsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1000dp-h600dp-land-mdpi")
class DockedSidebarTest {
    @get:Rule val rule = createComposeRule()

    private lateinit var state: MochiSidebarState
    private lateinit var view: View
    private var clicks = 0

    private fun show(direction: LayoutDirection = LayoutDirection.Ltr, maxWidth: Dp? = null) {
        rule.setContent {
            view = LocalView.current
            state = rememberMochiSidebarState(initiallyOpen = true)
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                MochiTheme(systemBarAppearance = false) {
                    val sidebar: @Composable ColumnScope.() -> Unit = {
                        Box(Modifier.fillMaxSize().testTag("sidebar"))
                    }
                    val page = @Composable {
                        Box(Modifier.fillMaxSize().testTag("page").clickable { clicks++ }) {
                            Box(Modifier.fillMaxSize().windowInsetsPadding(horizontalSafeInsets()).testTag("safe"))
                        }
                    }
                    if (maxWidth == null) {
                        MochiSidebarLayout(state, sidebar, style = MochiSidebarStyle.Docked, content = page)
                    } else {
                        MochiSidebarLayout(state, sidebar, style = MochiSidebarStyle.Docked, maxWidth = maxWidth, content = page)
                    }
                }
            }
        }
    }

    @Test
    fun pageUsesRemainingWidthAndKeepsTouches() {
        show()
        rule.onNodeWithTag("sidebar").assertWidthIsEqualTo(320.dp)
        rule.onNodeWithTag("page").assertLeftPositionInRootIsEqualTo(320.dp).assertWidthIsEqualTo(680.dp).performClick()
        rule.runOnIdle {
            assertEquals(1, clicks)
            assertTrue(state.isOpen)
            state.close()
        }
        rule.onNodeWithTag("sidebar").assertDoesNotExist()
        rule.onNodeWithTag("page").assertLeftPositionInRootIsEqualTo(0.dp).assertWidthIsEqualTo(1000.dp)
    }

    @Test
    fun explicitDrawerMaxWidthIsRespected() {
        show(maxWidth = MochiSidebarDefaults.MaxWidth)
        rule.onNodeWithTag("sidebar").assertWidthIsEqualTo(360.dp)
    }

    @Test
    fun rightToLeftPutsSidebarOnTheRight() {
        show(LayoutDirection.Rtl)
        rule.onNodeWithTag("sidebar").assertLeftPositionInRootIsEqualTo(680.dp)
        rule.onNodeWithTag("page").assertLeftPositionInRootIsEqualTo(0.dp).assertWidthIsEqualTo(680.dp)
    }

    @Test
    fun startCutoutIsReservedOnlyOnce() {
        show()
        rule.runOnIdle {
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.of(40, 0, 0, 0))
                .build()
            ViewCompat.dispatchApplyWindowInsets(view, insets)
        }
        rule.onNodeWithTag("sidebar").assertLeftPositionInRootIsEqualTo(40.dp).assertWidthIsEqualTo(280.dp)
        rule.onNodeWithTag("safe", useUnmergedTree = true).assertLeftPositionInRootIsEqualTo(320.dp).assertWidthIsEqualTo(680.dp)
        rule.runOnIdle { state.close() }
        rule.onNodeWithTag("safe", useUnmergedTree = true).assertLeftPositionInRootIsEqualTo(40.dp).assertWidthIsEqualTo(960.dp)
    }
}
