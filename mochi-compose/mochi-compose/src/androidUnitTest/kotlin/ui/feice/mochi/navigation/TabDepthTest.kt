// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.basic.TabInlineFocus
import ui.feice.mochi.utils.smoothstep

class TabDepthTest {
    @Test
    fun eachPageFadesIndependentlyWithV030DepthCurveAndMinimalMidpointOverlap() {
        for (i in 0..100) {
            val v = i / 100f
            assertEquals(smoothstep(0.35f, 1f, v), tabPageDepthAlpha(v), 0f)
            if (v <= 0.35f) {
                assertEquals("Pages at or below DepthFadeStart (0.35) must be fully transparent", 0f, tabPageDepthAlpha(v), 0f)
            }
        }
        val midAlpha = tabPageDepthAlpha(0.5f)
        assertTrue("Midpoint alpha should fade faint (~13.5%) through background like v0.3.0, got $midAlpha", midAlpha in 0.12f..0.15f)
        assertTrue("Mutual two-page overlap at midpoint must stay below 2% to avoid ghosting", midAlpha * midAlpha < 0.02f)
        assertEquals(1f, tabPageDepthAlpha(1f), 0f)
    }

    @Test
    fun intermediateLabelExpandsOnlyWhileDraggingAndStaysContinuousOnRelease() {
        val focus = TabInlineFocus(0)
        // 非相邻点选 0 -> 2（含按下停留与松手过渡全程）：中间项 1 始终为 0，两端之和恒为 1，松手时刻零回跳
        focus.retarget(target = 2, pos = 0f, count = 3)
        assertEquals(0f, focus.select(index = 1, pos = 1f, count = 3), 0f)
        assertEquals(0.5f, focus.select(index = 0, pos = 1f, count = 3), 0f)
        assertEquals(0.5f, focus.select(index = 2, pos = 1f, count = 3), 0f)
        focus.endGesture(target = 2, pos = 1.6f, count = 3)
        assertEquals(0f, focus.select(index = 1, pos = 1.6f, count = 3), 0f)
        assertEquals(0.2f, focus.select(index = 0, pos = 1.6f, count = 3), 0.0001f)
        assertEquals(0.8f, focus.select(index = 2, pos = 1.6f, count = 3), 0.0001f)

        // 停稳在 2 后开始越过阈值拖拽滑选或横滑页面：经过中间项 1 时正常展开
        assertEquals(1f, focus.select(index = 2, pos = 2f, count = 3), 0f)
        focus.beginScrub(pos = 2f, count = 3)
        assertEquals(1f, focus.select(index = 1, pos = 1f, count = 3), 0f)
        focus.endGesture(target = 0, pos = 0f, count = 3)
        assertEquals(1f, focus.select(index = 1, pos = 1f, count = 3, swiping = true), 0f)
    }
}
