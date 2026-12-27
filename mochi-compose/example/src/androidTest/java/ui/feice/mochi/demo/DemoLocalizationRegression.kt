// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import android.content.Context
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import ui.feice.mochi.R as MochiR
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.demo.catalog.catalogSearchTitle
import ui.feice.mochi.demo.strings.demoStringsAbout
import ui.feice.mochi.demo.strings.demoStringsAdditions
import ui.feice.mochi.demo.strings.demoStringsControls
import ui.feice.mochi.demo.strings.demoStringsCore
import ui.feice.mochi.demo.strings.demoStringsEffects
import ui.feice.mochi.demo.strings.demoStringsInputs
import ui.feice.mochi.demo.strings.demoStringsLists
import ui.feice.mochi.demo.strings.demoStringsNavigation
import ui.feice.mochi.demo.strings.demoStringsPagesA
import ui.feice.mochi.demo.strings.demoStringsPagesB
import ui.feice.mochi.demo.strings.demoStringsPagesC
import ui.feice.mochi.demo.strings.spanishStringsAbout
import ui.feice.mochi.demo.strings.spanishStringsAdditions
import ui.feice.mochi.demo.strings.spanishStringsControls
import ui.feice.mochi.demo.strings.spanishStringsCore
import ui.feice.mochi.demo.strings.spanishStringsEffects
import ui.feice.mochi.demo.strings.spanishStringsInputs
import ui.feice.mochi.demo.strings.spanishStringsLists
import ui.feice.mochi.demo.strings.spanishStringsNavigation
import ui.feice.mochi.demo.strings.spanishStringsPagesA
import ui.feice.mochi.demo.strings.spanishStringsPagesB
import ui.feice.mochi.demo.strings.spanishStringsPagesC

@RunWith(AndroidJUnit4::class)
class DemoLocalizationRegression {
    @get:Rule(order = 0)
    val language: TestRule = DemoLocaleRule(DemoLocale.English, listView = true)

    @get:Rule(order = 1)
    val ui = createAndroidComposeRule<MainActivity>()

    @Test
    fun spanishAndEnglishDictionariesCoverTheSameKeys() {
        val groups = mapOf(
            "core" to (demoStringsCore to spanishStringsCore),
            "controls" to (demoStringsControls to spanishStringsControls),
            "effects" to (demoStringsEffects to spanishStringsEffects),
            "lists" to (demoStringsLists to spanishStringsLists),
            "navigation" to (demoStringsNavigation to spanishStringsNavigation),
            "inputs" to (demoStringsInputs to spanishStringsInputs),
            "about" to (demoStringsAbout to spanishStringsAbout),
            "additions" to (demoStringsAdditions to spanishStringsAdditions),
            "pagesA" to (demoStringsPagesA to spanishStringsPagesA),
            "pagesB" to (demoStringsPagesB to spanishStringsPagesB),
            "pagesC" to (demoStringsPagesC to spanishStringsPagesC),
        )
        val seen = mutableSetOf<String>()
        for ((group, dictionaries) in groups) {
            assertEquals(group, dictionaries.first.keys, dictionaries.second.keys)
            for (key in dictionaries.first.keys) {
                assertTrue("$group overrides $key", seen.add(key))
            }
        }
        // 下拉菜单从库中读取曲线名，示例源码里没有对应的字符串字面量。
        for (motion in MochiMotions.all) {
            assertTrue(motion.name, motion.name in seen)
        }
    }

    @Test
    fun themeSelectionChangesTheCatalogAndSurvivesRecreation() {
        switchLanguage("Theme", "Español", "Componentes", DemoLocale.Spanish)
        switchLanguage("Tema", "简体中文", "组件", DemoLocale.Chinese)
        switchLanguage("主题", "English", "Components", DemoLocale.English)
    }

    @Test
    fun upgradeRetainsThePreviouslySelectedEnglishOrChinesePreference() {
        val settings = ui.activity.getSharedPreferences("demo_language", Context.MODE_PRIVATE)
        for ((wasEnglish, components) in listOf(false to "组件", true to "Components")) {
            settings.edit().remove("language").putBoolean("english", wasEnglish).commit()
            ui.activityRule.scenario.recreate()
            ui.onNodeWithContentDescription(components).assertIsDisplayed()
        }
    }

    private fun switchLanguage(theme: String, choice: String, components: String, expected: DemoLocale) {
        ui.onNodeWithContentDescription(theme).performClick()
        val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        for (option in listOf("English", "Español", "简体中文", "Mochi", "iOS")) {
            ui.onNode(hasText(option) and tab).assertIsDisplayed()
        }
        ui.onNode(hasText(choice) and tab).performClick()
        ui.waitUntil(8_000) { ui.onAllNodes(hasContentDescription(components)).fetchSemanticsNodes().isNotEmpty() }
        ui.activityRule.scenario.recreate()
        ui.onNodeWithContentDescription(components).assertIsDisplayed()
        ui.runOnIdle { assertEquals(expected, DemoLanguage.locale) }
    }

    @Test
    fun catalogSearchFindsGroupsAndSettingsAcrossLanguages() {
        ui.onNodeWithContentDescription("Search the demo").performClick()
        val input = ui.onNode(hasSetTextAction())
        for (query in listOf("Componentes", "组件")) {
            input.performTextReplacement(query)
            ui.onNode(hasText("Button") and hasText("Components") and hasClickAction()).assertIsDisplayed()
        }
        for (query in listOf("Fundido translucido", "实色渐隐", "Progressive blur")) {
            input.performTextReplacement(query)
            ui.onNode(hasText("Materials") and hasText("Theme", substring = true) and hasClickAction()).assertIsDisplayed()
        }
        input.performTextReplacement("Nothing")
        ui.onNode(hasText("Appearance") and hasText("Theme, Nothing") and hasClickAction()).assertIsDisplayed()
    }

    @Test
    fun catalogViewSearchUsesTheExistingPreferenceFromThemeAndCatalog() {
        val prefs = ui.activity.getSharedPreferences("demo_catalog", Context.MODE_PRIVATE)
        fun visibleControl(label: String) = ui.onAllNodes(hasContentDescription(label)).let { matches ->
            matches[matches.fetchSemanticsNodes().indices.first { matches[it].isDisplayed() }]
        }
        ui.onNodeWithContentDescription("Theme").performClick()
        ui.mainClock.advanceTimeBy(1_500)
        for ((query, title, list) in listOf(
            Triple("cuadricula", "Catalog grid view", false),
            Triple("列表", "Catalog list view", true),
        )) {
            visibleControl("Search the demo").performClick()
            ui.mainClock.advanceTimeBy(1_500)
            ui.onNode(hasSetTextAction()).performTextReplacement(query)
            ui.onNode(hasText(title) and hasClickAction()).performClick()
            ui.mainClock.advanceTimeBy(1_500)
            visibleControl("Catalog view").assertIsDisplayed()
            assertEquals(list, prefs.getBoolean("list_view", !list))
        }
    }

    @Test
    fun toolbarSearchAndKeyboardActionUseTheSelectedLanguage() {
        for ((locale, search, done) in listOf(
            Triple(DemoLocale.English, "Search", "Done"),
            Triple(DemoLocale.Spanish, "Buscar", "Listo"),
            Triple(DemoLocale.Chinese, "搜索", "完成"),
        )) {
            openComponent(locale, "工具栏")
            scrollTo(search)
            ui.onNodeWithText(search, useUnmergedTree = true).assertIsDisplayed().performTouchInput { click() }
            val action = hasText(done)
            ui.waitUntil(8_000) { ui.onAllNodes(action, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText(done, useUnmergedTree = true).assertIsDisplayed().performTouchInput { click() }
            ui.waitUntil(8_000) { ui.onAllNodes(action, useUnmergedTree = true).fetchSemanticsNodes().isEmpty() }
            returnToCatalog()
        }
    }

    @Test
    fun listDisclosureAndItsNestedRowsUseTheSelectedLanguage() {
        for ((locale, display, light) in listOf(
            Triple(DemoLocale.English, "Display & Brightness", "Light"),
            Triple(DemoLocale.Spanish, "Pantalla y brillo", "Claro"),
            Triple(DemoLocale.Chinese, "显示与亮度", "浅色"),
        )) {
            openComponent(locale, "列表")
            scrollTo(display)
            ui.onNode(hasText(display) and hasClickAction()).performClick()
            scrollTo(light)
            ui.onNodeWithText(light).assertIsDisplayed()
            returnToCatalog()
        }
    }

    @Test
    fun tintedButtonLabelFitsOnOneLine() {
        for ((locale, label, glass) in listOf(
            Triple(DemoLocale.English, "Tinted", "Glass"),
            Triple(DemoLocale.Spanish, "Tintado", "Vidrio"),
            Triple(DemoLocale.Chinese, "玻璃填充", "玻璃"),
        )) {
            openComponent(locale, "按钮")
            scrollTo(label)
            val tintedHeight = assertLabelFitsInButton(label)
            val glassHeight = assertLabelFitsInButton(glass)
            assertEquals("$label and $glass button heights", glassHeight, tintedHeight)
            returnToCatalog()
        }
    }

    private fun assertLabelFitsInButton(label: String): Int {
        val text = ui.onNodeWithText(label, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        text.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        assertEquals(label, 1, layout.lineCount)
        assertFalse(label, layout.isLineEllipsized(0))
        assertFalse(label, layout.didOverflowHeight)

        val textArea = Rect(0f, 0f, layout.size.width.toFloat(), layout.size.height.toFloat())
        val line = Rect(layout.getLineLeft(0), layout.getLineTop(0), layout.getLineRight(0), layout.getLineBottom(0))
        assertTrue("$label line $line exceeds $textArea", fits(line, textArea))
        for (offset in label.indices) {
            val glyph = layout.getBoundingBox(offset)
            assertTrue("$label character $offset bounds $glyph exceed $textArea", fits(glyph, textArea))
        }
        val node = text.fetchSemanticsNode()
        val button = generateSequence(node.parent) { it.parent }.first { SemanticsActions.OnClick in it.config }
        assertTrue("$label text extends outside its button", fits(node.boundsInRoot, button.boundsInRoot))
        assertTrue("$label is clipped horizontally", node.boundsInRoot.width + 1f >= layout.size.width)
        assertTrue("$label is clipped vertically", node.boundsInRoot.height + 1f >= layout.size.height)
        return button.size.height
    }

    private fun fits(inner: Rect, outer: Rect) = inner.left >= outer.left - 0.5f && inner.right <= outer.right + 0.5f &&
        inner.top >= outer.top - 0.5f && inner.bottom <= outer.bottom + 0.5f

    private fun openComponent(locale: DemoLocale, chineseTitle: String, searchQuery: String? = null) {
        ui.runOnIdle { DemoLanguage.select(locale) }
        ui.activityRule.scenario.recreate()
        val title = ui.runOnIdle { tr(chineseTitle) }
        if (searchQuery == null) {
            scrollTo(title)
        } else {
            ui.onNodeWithContentDescription(ui.runOnIdle { catalogSearchTitle() }).performClick()
            ui.mainClock.advanceTimeBy(1_500)
            ui.onNode(hasSetTextAction()).performTextReplacement(searchQuery)
        }
        ui.onNode(hasText(title) and hasClickAction()).performClick()
        ui.mainClock.advanceTimeBy(1_500)
        val back = ui.runOnIdle { ui.activity.getString(MochiR.string.mochi_back) }
        ui.waitUntil(8_000) { ui.onAllNodes(hasContentDescription(back)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun returnToCatalog(viaSearch: Boolean = false) {
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        if (viaSearch) {
            ui.mainClock.advanceTimeBy(1_500)
            ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        }
        ui.onNodeWithContentDescription(ui.runOnIdle { tr("组件") }).assertIsDisplayed()
    }

    private fun scrollTo(label: String) {
        val verticalList = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex)
        ui.onAllNodes(verticalList).onLast().performScrollToNode(hasText(label))
    }
}
