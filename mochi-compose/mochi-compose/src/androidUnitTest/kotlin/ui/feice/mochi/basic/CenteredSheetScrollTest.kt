// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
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
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w744dp-h1133dp-xhdpi")
class CenteredSheetScrollTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun centeredBodyStartsBelowHeaderEvenWithVisibleStatusBar() {
        lateinit var host: View
        lateinit var state: MochiSheetState
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                state = rememberMochiSheetState()
                MochiSheet(state, MochiSheetPresentation.Centered, modifier = Modifier.testTag("panel")) {
                    host = LocalView.current
                    MochiLazyCompactTitleScaffold(title = "Search") {
                        item { Box(Modifier.size(44.dp).testTag("first")) }
                    }
                }
            }
        }
        rule.runOnIdle { state.show() }
        rule.mainClock.advanceTimeBy(1200L)
        for (height in listOf(0, 139, 0)) {
            rule.runOnIdle {
                val type = WindowInsetsCompat.Type.statusBars()
                val insets = Insets.of(0, height, 0, 0)
                val bars = WindowInsetsCompat.Builder()
                    .setInsets(type, insets)
                    .setInsetsIgnoringVisibility(type, insets)
                    .setVisible(type, height > 0)
                    .build()
                ViewCompat.dispatchApplyWindowInsets(host.parent as View, bars)
            }
            rule.mainClock.advanceTimeBy(600L)
            val panelTop = rule.onNodeWithTag("panel").fetchSemanticsNode().boundsInRoot.top
            val contentTop = rule.onNodeWithTag("first").fetchSemanticsNode().boundsInRoot.top
            assertEquals(with(rule.density) { 76.dp.toPx() }, contentTop - panelTop, 1f)
        }
    }

    @Test
    fun compactSheetAlignsCloseButtonAndDismissesOnDownwardFlingAtTop() {
        lateinit var state: MochiSheetState
        lateinit var list: LazyListState
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                state = rememberMochiSheetState()
                list = rememberLazyListState()
                Box(Modifier.fillMaxSize())
                MochiSheet(state, MochiSheetPresentation.Centered, modifier = Modifier.testTag("panel")) {
                    MochiLazyCompactTitleScaffold(
                        title = "Search",
                        listState = list,
                        navigationIcon = { Box(Modifier.size(44.dp).testTag("close")) },
                    ) {
                        items(30) { Box(Modifier.height(60.dp)) }
                    }
                }
            }
        }
        rule.runOnIdle { state.show() }
        rule.mainClock.advanceTimeBy(1200L)
        val panel = rule.onNodeWithTag("panel")
        val rect = panel.fetchSemanticsNode().boundsInRoot
        val center = rule.onNodeWithTag("close").fetchSemanticsNode().boundsInRoot.center
        val radius = with(rule.density) { 32.dp.toPx() }
        assertEquals(radius, center.x - rect.left, 1f)
        assertEquals(radius, center.y - rect.top, 1f)
        rule.runOnIdle { list.requestScrollToItem(29) }
        rule.waitForIdle()
        panel.performTouchInput { swipeUp() }
        rule.mainClock.advanceTimeBy(1200L)
        rule.runOnIdle {
            assertTrue(state.isVisible)
            assertTrue(!list.canScrollForward)
            list.requestScrollToItem(0)
        }
        rule.waitForIdle()
        panel.performTouchInput { swipeDown(startY = height * 0.25f, endY = height * 0.92f, durationMillis = 130) }
        rule.mainClock.advanceTimeBy(1200L)
        rule.runOnIdle { assertTrue(!state.isVisible) }
        panel.assertDoesNotExist()
    }
}
