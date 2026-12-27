// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.strings

import org.junit.Assert.assertEquals
import org.junit.Test
import ui.feice.mochi.demo.catalog.catalog

class DemoDictionariesTest {
    @Test
    fun bothLanguagesCoverTheSameKeys() {
        assertEquals(englishStrings.keys, spanishStrings.keys)
    }

    @Test
    fun everyCatalogTitleIsTranslated() {
        val chinese = Regex("[\\u4e00-\\u9fff]")
        val missing = catalog.map { it.originalTitle }.filter { chinese.containsMatchIn(it) && it !in englishStrings }
        assertEquals(emptyList<String>(), missing)
    }
}
