// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiGraphicsLevel

class GlRouteTest {
    @Test
    fun legacyGlassIsOptInOnlyOnAndroid10Through12L() {
        assertFalse(MochiGraphics.legacyFullLiquidGlass)
        for (sdk in 23..36) {
            assertEquals(sdk in 29..32, useLegacyFrosted(sdk, full = false))
            assertFalse(useLegacyFrosted(sdk, full = true))
        }
    }

    @Test
    fun automaticSelectionAndOverrides() {
        for (sdk in 23..36) {
            assertEquals(sdk < 33, selectGl(sdk, enabled = true, force = false, es3 = true))
            assertTrue(selectGl(sdk, enabled = true, force = true, es3 = true))
            for (force in listOf(true, false)) {
                assertFalse(selectGl(sdk, enabled = false, force = force, es3 = true))
                assertFalse(selectGl(sdk, enabled = true, force = force, es3 = false))
            }
        }
    }

    @Test
    fun midDisablesShadersEvenWithForce() {
        val old = MochiGraphics.level
        val forced = MochiGraphics.forceGlsl
        try {
            MochiGraphics.forceGlsl = true
            MochiGraphics.level = MochiGraphicsLevel.Mid
            assertFalse(MochiGraphics.shaders)
            assertFalse(MochiGraphics.softReveal)
            MochiGraphics.level = MochiGraphicsLevel.Extra
            assertTrue(MochiGraphics.softReveal)
            assertEquals(1.5f, MochiGraphics.blurScale, 0f)
        } finally {
            MochiGraphics.level = old
            MochiGraphics.forceGlsl = forced
        }
    }
}
