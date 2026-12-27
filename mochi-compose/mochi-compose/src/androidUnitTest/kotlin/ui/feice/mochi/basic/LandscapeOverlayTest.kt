// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w900dp-h320dp-land-xhdpi")
class LandscapeOverlayTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun switchingSheetAtTheSameWindowSizeUpdatesTheBackdropLayer() {
        val useLarge = mutableStateOf(false)
        lateinit var large: MochiSheetState
        rule.setContent {
            val both = rememberMochiSheetState()
            large = rememberMochiSheetState(listOf(MochiSheetDetent.Large))
            Box(Modifier.fillMaxSize().mochiSheetBackdrop(if (useLarge.value) large else both)) {
                Box(Modifier.fillMaxSize().testTag("backdrop"))
            }
        }
        fun width() = rule.onNodeWithTag("backdrop").fetchSemanticsNode().boundsInRoot.width
        val full = width()
        rule.runOnIdle {
            large.height = 1000f
            large.largeTop = 0f
            runBlocking { large.top.snapTo(0f) }
            useLarge.value = true
        }
        assertEquals(full * 0.93f, width(), 1f)
        rule.runOnIdle { useLarge.value = false }
        assertEquals(full, width(), 1f)
    }

    @Test
    fun expandedSheetIsCenteredAndCapped() {
        lateinit var sheet: MochiSheetState
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize().testTag("window"))
                    sheet = rememberMochiSheetState(listOf(MochiSheetDetent.Large))
                    MochiSheet(sheet) { Box(Modifier.fillMaxSize().testTag("body")) }
                }
            }
        }
        rule.runOnIdle { sheet.show() }
        val window = rule.onNodeWithTag("window").fetchSemanticsNode().boundsInWindow
        val body = rule.onNodeWithTag("body").fetchSemanticsNode().boundsInWindow
        assertEquals(with(rule.density) { 640.dp.toPx() }, body.width, 1f)
        assertTrue(body.left > window.left && body.right < window.right)
    }

    @Test
    fun dialogScrollsTheIconAndMessageWithoutLosingActions() {
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize())
                    MochiDialog(
                        visible = true,
                        onDismissRequest = {},
                        title = "选择相册",
                        icon = { Box(Modifier.size(64.dp).testTag("icon")) },
                        message = "说明".repeat(80),
                        actions = persistentListOf(MochiDialogAction("选择"), MochiDialogAction("取消")),
                    ) { Text("末行") }
                }
            }
        }
        val icon = rule.onNodeWithTag("icon").fetchSemanticsNode().boundsInWindow
        val title = rule.onNodeWithText("选择相册").fetchSemanticsNode().boundsInWindow
        assertTrue(icon.right < title.left)
        rule.onNodeWithText("末行").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("选择").assertIsDisplayed()
    }

    @Test
    fun shortPermissionDialogKeepsThreeActionsInsideTheWindowAndSkipsDisabledActions() {
        var selection = ""
        var dismissals = 0
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize().testTag("window"))
                    MochiDialog(
                        visible = true,
                        onDismissRequest = { dismissals++ },
                        title = "允许「相机」访问你的照片？",
                        icon = { Box(Modifier.size(64.dp)) },
                        message = "用来保存你拍的照片，以及从相册里挑一张做头像。",
                        actions = persistentListOf(
                            MochiDialogAction("不允许", MochiDialogActionRole.Cancel) { selection = "deny" },
                            MochiDialogAction("允许完全访问", MochiDialogActionRole.Primary) { selection = "allow" },
                            MochiDialogAction("限制访问", enabled = false) { selection = "limited" },
                        ),
                    )
                }
            }
        }
        val window = rule.onNodeWithTag("window").fetchSemanticsNode().boundsInWindow
        val allow = rule.onNodeWithText("允许完全访问").assertIsDisplayed()
        val limit = rule.onNodeWithText("限制访问").assertIsDisplayed()
        val deny = rule.onNodeWithText("不允许").assertIsDisplayed()
        val last = deny.fetchSemanticsNode().boundsInWindow
        assertTrue(allow.fetchSemanticsNode().boundsInWindow.bottom < limit.fetchSemanticsNode().boundsInWindow.top)
        assertTrue(limit.fetchSemanticsNode().boundsInWindow.bottom < last.top)
        assertTrue(last.bottom <= window.bottom - with(rule.density) { MochiDialogDefaults.ButtonInset.toPx() })
        limit.performTouchInput { click() }
        rule.runOnIdle {
            assertEquals("", selection)
            assertEquals(0, dismissals)
        }
        deny.performTouchInput { click() }
        rule.runOnIdle {
            assertEquals("deny", selection)
            assertEquals(1, dismissals)
        }
    }

    @Test
    fun overflowingActionsCanScrollAndStillReceiveClicks() {
        var selected = 0
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize())
                    MochiDialog(
                        visible = true,
                        onDismissRequest = {},
                        title = "移到相册",
                        actions = (1..7).map { i -> MochiDialogAction("相册 $i") { selected = i } }.toImmutableList(),
                    )
                }
            }
        }
        rule.onNodeWithText("相册 7").performScrollTo().assertIsDisplayed().performClick()
        rule.runOnIdle { assertEquals(7, selected) }
    }
}
