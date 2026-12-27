// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.MutableWindowInsets
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 键盘已不可见（测试环境里始终不可见）而 ime 高度残留时，面板不能再为它让位 */
@OptIn(ExperimentalLayoutApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SheetStaleImeTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun leftoverKeyboardHeightIsDropped() {
        val ime = MutableWindowInsets(WindowInsets(bottom = 900))
        lateinit var bottom: () -> Int
        rule.mainClock.autoAdvance = false
        rule.setContent { bottom = rememberLiveImeBottom(ime) }
        rule.mainClock.advanceTimeByFrame()
        rule.runOnIdle { assertEquals("打开时的残留高度直接忽略", 0, bottom()) }

        // 高度还在变：照常逐帧跟随
        rule.runOnUiThread { ime.insets = WindowInsets(bottom = 500) }
        rule.mainClock.advanceTimeBy(64)
        rule.runOnIdle { assertEquals(500, bottom()) }

        // 停在半路不再变化：归零
        rule.mainClock.advanceTimeBy(600)
        rule.runOnIdle { assertEquals(0, bottom()) }
    }
}
