// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.BeforeClass
import org.junit.Test

class StartPageResolverTest {
    companion object {
        @BeforeClass
        @JvmStatic
        fun setUpLocale() {
            DemoLanguage.initialize("zh-CN")
        }
    }

    @Test
    fun resolvesPascalCaseAndPageSuffixForCatalogEntries() {
        assertEquals(
            "navigation-rail",
            StartPageResolver.resolveStartRoute(emptyArray(), systemProperty = null, environmentVariable = "NavigationRail"),
        )
        assertEquals(
            "navigation-rail",
            StartPageResolver.resolveStartRoute(emptyArray(), systemProperty = "NavigationRailPage", environmentVariable = null),
        )
        assertEquals(
            "navigation-rail",
            StartPageResolver.resolveStartRoute(arrayOf("navigation-rail"), systemProperty = null, environmentVariable = null),
        )
        assertEquals(
            "wide-screen",
            StartPageResolver.resolveStartRoute(emptyArray(), systemProperty = null, environmentVariable = "WideScreen"),
        )
        assertEquals(
            "custom-controls",
            StartPageResolver.resolveStartRoute(emptyArray(), systemProperty = null, environmentVariable = "CustomControls"),
        )
        assertEquals(
            "desktop-window",
            StartPageResolver.resolveStartRoute(emptyArray(), systemProperty = null, environmentVariable = "DesktopWindow"),
        )
        assertEquals(
            "desktop-window",
            StartPageResolver.resolveStartRoute(emptyArray(), systemProperty = null, environmentVariable = "桌面窗口"),
        )
    }

    @Test
    fun resolvesLocalizedTitlesAndSpecialRoutes() {
        assertEquals(
            "navigation-rail",
            StartPageResolver.resolveStartRoute(emptyArray(), systemProperty = null, environmentVariable = "常驻侧栏"),
        )
        assertEquals(
            "navigation-rail",
            StartPageResolver.resolveStartRoute(emptyArray(), systemProperty = null, environmentVariable = "Navigation rail"),
        )
        assertEquals(
            "theme/Colors",
            StartPageResolver.resolveStartRoute(emptyArray(), systemProperty = null, environmentVariable = "theme/colors"),
        )
        assertEquals(
            "theme/Materials",
            StartPageResolver.resolveStartRoute(emptyArray(), systemProperty = null, environmentVariable = "Materials"),
        )
        assertEquals(
            "catalog-search",
            StartPageResolver.resolveStartRoute(emptyArray(), systemProperty = null, environmentVariable = "Search"),
        )
        assertEquals(
            "about",
            StartPageResolver.resolveStartRoute(emptyArray(), systemProperty = null, environmentVariable = "About"),
        )
    }

    @Test
    fun cliArgumentsOverrideSystemPropertyAndEnvironmentVariable() {
        assertEquals(
            "button",
            StartPageResolver.resolveStartRoute(
                args = arrayOf("--page=Button"),
                systemProperty = "Slider",
                environmentVariable = "NavigationRail",
            ),
        )
        assertEquals(
            "slider",
            StartPageResolver.resolveStartRoute(
                args = emptyArray(),
                systemProperty = "Slider",
                environmentVariable = "NavigationRail",
            ),
        )
        assertNull(
            StartPageResolver.resolveStartRoute(
                args = arrayOf("--window-size=960x720"),
                systemProperty = "",
                environmentVariable = "   ",
            ),
        )
    }

    @Test
    fun parsesWindowSizeCleanly() {
        assertEquals(
            960 to 720,
            StartPageResolver.resolveWindowSize(arrayOf("--window-size=960x720"), systemProperty = null, environmentVariable = null),
        )
        assertEquals(
            320 to 400,
            StartPageResolver.resolveWindowSize(emptyArray(), systemProperty = "100x200", environmentVariable = null),
        )
        assertNull(
            StartPageResolver.resolveWindowSize(emptyArray(), systemProperty = null, environmentVariable = "invalid"),
        )
    }
}
