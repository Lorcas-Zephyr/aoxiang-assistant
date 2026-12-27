// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils.gl

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiGraphicsLevel
import ui.feice.mochi.utils.glFrostedBlur
import ui.feice.mochi.utils.legacyFrostedGlass
import ui.feice.mochi.utils.needsGlBlur
import ui.feice.mochi.utils.usesDirectGl
import ui.feice.mochi.utils.usesGlsl

@RunWith(AndroidJUnit4::class)
class GlRouteDeviceTest {
    @Test
    fun switchesDoNotDisableNativeEffects() {
        val enabled = MochiGraphics.glslEnabled
        val force = MochiGraphics.forceGlsl
        val full = MochiGraphics.legacyFullLiquidGlass
        val level = MochiGraphics.level
        val api = Build.VERSION.SDK_INT
        try {
            assertTrue(GlRenderer.supported())
            MochiGraphics.level = MochiGraphicsLevel.High
            MochiGraphics.glslEnabled = true
            MochiGraphics.forceGlsl = false
            MochiGraphics.legacyFullLiquidGlass = false
            assertEquals(api in 29..32, legacyFrostedGlass)
            assertEquals(api in 29..30, glFrostedBlur)
            MochiGraphics.legacyFullLiquidGlass = true
            assertFalse(legacyFrostedGlass)
            assertEquals(api < 33, usesDirectGl)
            assertEquals(api in 29..32, usesGlsl)
            assertEquals(api in 29..30, needsGlBlur)
            assertEquals(api >= 29, MochiGraphics.shaders)
            assertEquals(api >= 29, MochiGraphics.blur)
            MochiGraphics.forceGlsl = true
            assertTrue(usesDirectGl)
            assertEquals(api >= 29, usesGlsl)
            MochiGraphics.level = MochiGraphicsLevel.Mid
            assertFalse(MochiGraphics.shaders)
            assertEquals(api >= 29, MochiGraphics.blur)
            MochiGraphics.level = MochiGraphicsLevel.Extra
            assertEquals(api >= 29, MochiGraphics.shaders)
            MochiGraphics.glslEnabled = false
            assertFalse(usesDirectGl)
            assertFalse(usesGlsl)
            assertEquals(api >= 33, MochiGraphics.shaders)
            assertEquals(api >= 31, MochiGraphics.blur)
        } finally {
            MochiGraphics.glslEnabled = enabled
            MochiGraphics.forceGlsl = force
            MochiGraphics.legacyFullLiquidGlass = full
            MochiGraphics.level = level
            GlRenderer.release()
        }
    }
}
