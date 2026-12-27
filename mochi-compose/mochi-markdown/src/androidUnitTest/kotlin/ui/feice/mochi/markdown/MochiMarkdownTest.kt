// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.markdown

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

/** 链接的点击、键盘和读屏入口，以及长文的后台解析。 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xhdpi")
class MochiMarkdownTest {
    @get:Rule val rule = createComposeRule()

    private val opened = mutableListOf<String>()
    private val handler = object : UriHandler {
        override fun openUri(uri: String) {
            opened += uri
        }
    }

    private fun show(content: @Composable () -> Unit) = rule.setContent {
        MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
            CompositionLocalProvider(LocalUriHandler provides handler, content = content)
        }
    }

    private fun tap(text: String, offset: Int) {
        val layouts = mutableListOf<TextLayoutResult>()
        val node = rule.onNodeWithText(text)
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val target = layouts.single().getBoundingBox(offset).center
        node.performTouchInput {
            down(target)
            up()
        }
        rule.waitForIdle()
    }

    @Test
    fun tappingALinkOpensItAndPlainTextDoesNot() {
        show { MochiMarkdown("see [notes](https://example.com) now") }
        tap("see notes now", 0)
        assertTrue(opened.isEmpty())
        tap("see notes now", 5)
        assertEquals(listOf("https://example.com"), opened)
    }

    @Test
    fun unsafeLinksOnlyReachTheCallback() {
        val received = mutableListOf<String>()
        show {
            MochiMarkdown(
                "open [settings](app:settings)",
                onLinkClick = {
                    received += it
                    false
                },
            )
        }
        tap("open settings", 6)
        assertEquals(listOf("app:settings"), received)
        assertTrue(opened.isEmpty())
    }

    @Test
    fun unsafeLinksAreNotExposedWithoutACallback() {
        show { MochiMarkdown("open [settings](app:settings)") }
        val text = rule.onNodeWithText("open settings").fetchSemanticsNode().config[SemanticsProperties.Text].first()
        assertTrue(text.getLinkAnnotations(0, text.length).isEmpty())
        tap("open settings", 6)
        assertTrue(opened.isEmpty())
    }

    @Test
    fun screenReadersCanActivateLinks() {
        show { MochiMarkdown("see [notes](https://example.com) now") }
        val text = rule.onNodeWithText("see notes now").fetchSemanticsNode().config[SemanticsProperties.Text].first()
        val link = text.getLinkAnnotations(0, text.length).single()
        assertEquals("notes", text.text.substring(link.start, link.end))
        val annotation = link.item as LinkAnnotation.Clickable
        rule.runOnIdle { annotation.linkInteractionListener?.onClick(annotation) }
        assertEquals(listOf("https://example.com"), opened)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun tabMovesBetweenLinksAndEnterOpens() {
        show { MochiMarkdown("[one](https://example.com/1) and [two](https://example.com/2)") }
        val node = rule.onNodeWithText("one and two")
        node.requestFocus()
        node.performKeyInput {
            pressKey(Key.Enter)
            pressKey(Key.Tab)
            pressKey(Key.Enter)
        }
        rule.waitForIdle()
        assertEquals(listOf("https://example.com/1", "https://example.com/2"), opened)
    }

    @Test
    fun headingsAreAnnounced() {
        show { MochiMarkdown("## Changes") }
        val config = rule.onNodeWithText("Changes").fetchSemanticsNode().config
        assertTrue(SemanticsProperties.Heading in config)
        assertEquals("Level 2", config[SemanticsProperties.StateDescription])
    }

    @Test
    fun longTextAppearsAfterBackgroundParsing() {
        show { MochiMarkdown("# Agreement\n\n" + "Every paragraph is short.\n\n".repeat(200)) }
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("Agreement").fetchSemanticsNodes().size == 1
        }
    }

    @Test
    fun lazyRowsShowParsedText() {
        val document = parseMochiMarkdown("# Title\n\n- first\n- second")
        show { LazyColumn { mochiMarkdown(document, Modifier.padding(horizontal = 16.dp)) } }
        rule.onNodeWithText("Title").assertIsDisplayed()
        rule.onNodeWithText("second", useUnmergedTree = true).assertIsDisplayed()
    }
}
