// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.picker

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorSpacesTest {
    @Test
    fun typingAndPastingTheSameAndroidHexProduceTheSameColor() {
        for (alpha in listOf(true, false)) {
            val pasted = "0x800A84FF"
            var typed = ""
            for (ch in pasted.dropLast(1)) {
                typed = editingHexDigits(typed + ch, alpha)
                assertNull(parseRealtimeHex(typed, alpha))
            }
            typed = editingHexDigits(typed + pasted.last(), alpha)
            assertEquals(editingHexDigits(pasted, alpha), typed)
            assertEquals(if (alpha) "0A84FF80" else "0A84FF", typed)
        }
        assertEquals(parseCommittedHex("#0A84FF", true), parseCommittedHex(editingHexDigits("0X0A84FF", true), true))
    }

    @Test
    fun androidPasteUsesLeadingAlphaOnlyWithPrefix() {
        assertEquals("0A84FF80", sanitizeHexInput(" 0x800a84ff ", true))
        assertEquals("0A84FF", sanitizeHexInput("0X800a84ff", false))
        assertEquals("800A84FF", sanitizeHexInput("#800a84ff", true))
        assertEquals("0A84FF", sanitizeHexInput("0x0a84ff", true))
        assertEquals(parseCommittedHex("#0A84FF80", true), parseCommittedHex("0x800a84ff", true))
        assertNull(parseCommittedHex("0x1234", true))
    }

    @Test
    fun presetsStayFirstAndOpaqueWellsMergeTransparentDuplicates() {
        val faded = Color.Red.copy(alpha = 0.5f)
        val presets = listOf(Color.Unspecified, faded)
        val recent = listOf(Color.Blue, Color.Red, Color.Blue)
        assertEquals(listOf(faded, Color.Blue, Color.Red), colorWellSwatches(presets, recent, true))
        assertEquals(listOf(Color.Red, Color.Blue), colorWellSwatches(presets, recent, false))
        assertEquals(8, colorWellSwatches(emptyList(), List(20) { Color(0xff000000.toInt() + it) }, false).size)
    }

    @Test
    fun srgbRoundTripsThroughLab() {
        val out = FloatArray(3)
        for (c in listOf(
            floatArrayOf(1f, 0f, 0f),
            floatArrayOf(0.2f, 0.6f, 0.9f),
            floatArrayOf(0.5f, 0.5f, 0.5f),
            floatArrayOf(1f, 1f, 1f),
        )) {
            val lab = ColorSpaces.srgbToLab(c[0], c[1], c[2])
            ColorSpaces.labToSrgb(lab[0], lab[1], lab[2], out)
            for (i in 0..2) assertEquals(c[i], out[i], 2e-3f)
        }
    }

    @Test
    fun outOfGamutLchIsMappedByChromaNotClipped() {
        val out = FloatArray(3)
        for (l in listOf(5.0, 30.0, 55.0, 80.0, 97.0)) {
            for (h in 0 until 360 step 15) {
                ColorSpaces.lchToSrgb(l, 150.0, h.toDouble(), out)
                for (v in out) assertTrue("L=$l h=$h v=$v", v in 0f..1f)
                val back = ColorSpaces.srgbToLch(out[0], out[1], out[2])
                assertEquals("L=$l h=$h", l, back[0], 0.6)
                if (back[1] > 8.0) {
                    val dh = abs(((back[2] - h + 540.0) % 360.0) - 180.0)
                    assertTrue("L=$l h=$h got ${back[2]}", dh < 3.0)
                }
            }
        }
    }

    @Test
    fun inGamutLchIsUntouched() {
        val out = FloatArray(3)
        ColorSpaces.lchToSrgb(60.0, 20.0, 200.0, out)
        val back = ColorSpaces.srgbToLch(out[0], out[1], out[2])
        assertEquals(60.0, back[0], 0.3)
        assertEquals(20.0, back[1], 0.3)
        assertEquals(200.0, back[2], 1.0)
    }

    @Test
    fun spectrumModelsLocateWhatTheyProduce() {
        for (m in SpectrumModel.entries) {
            val x = if (m == SpectrumModel.Lab) 0.45f else 0.3f
            val c = Color(m.argb(x, 0.45f, 0.4f))
            val p = m.locate(c)
            assertEquals("$m x", x, p[0], 0.02f)
            assertEquals("$m y", 0.45f, p[1], 0.02f)
        }
    }

    @Test
    fun fastHslMatchesComposeHslAndReusesRenderBuffer() {
        for (h in listOf(0f, 35f, 120f, 195f, 260f, 359.5f)) {
            for (s in listOf(0f, 0.4f, 1f)) {
                for (l in listOf(0f, 0.25f, 0.5f, 0.85f, 1f)) {
                    val fast = Color(hslToArgb(h, s, l))
                    val ref = Color.hsl(h, s, l)
                    assertEquals(ref.red, fast.red, 0.01f)
                    assertEquals(ref.green, fast.green, 0.01f)
                    assertEquals(ref.blue, fast.blue, 0.01f)
                }
            }
        }
        val reusable = IntArray(16 * 12)
        val rendered = SpectrumModel.LCH.render(0.5f, 16, 12, reusable) { true }
        assertTrue(rendered === reusable)
    }

    @Test
    fun fastHsvMatchesComposeHsvAndPreservesFallbackHueOnAchromatic() {
        for (h in listOf(0f, 42f, 120f, 210f, 295f, 360f)) {
            for (s in listOf(0f, 0.35f, 0.8f, 1f)) {
                for (v in listOf(0f, 0.3f, 0.75f, 1f)) {
                    val fast = Color(hsvToArgb(h, s, v))
                    val ref = Color.hsv(h.mod(360f), s, v)
                    assertEquals(ref.red, fast.red, 0.01f)
                    assertEquals(ref.green, fast.green, 0.01f)
                    assertEquals(ref.blue, fast.blue, 0.01f)
                }
            }
        }
        // 纯白、纯黑、中性灰反推时继承 fallbackHue，不跳回 0°
        assertEquals(215f, argbToHsv(Color.White, fallbackHue = 215f)[0], 0.001f)
        assertEquals(215f, argbToHsv(Color.Black, fallbackHue = 215f)[0], 0.001f)
        assertEquals(215f, argbToHsv(Color(0.5f, 0.5f, 0.5f), fallbackHue = 215f)[0], 0.001f)
        // 360° 右边界纯红保持 360°
        assertEquals(360f, argbToHsv(Color(1f, 0f, 0f), fallbackHue = 360f)[0], 0.001f)
    }

    @Test
    fun sessionPreservesHueAndRgbAcrossBlackWhiteGrayAlphaZeroAnd8BitRoundTrip() {
        val initial = Color(0xFF0A84FF)
        val session = ColorPickerSession(initial)
        val initialHue = session.hue
        val initialSat = session.hsbS
        assertTrue(initialHue in 205f..215f)

        // 1. HSB 明度拉到 0（纯黑）并模拟外部 8-bit ARGB 往返：色相与饱和度 100% 保持
        val blackOut = session.updateHsb(newV = 0f)
        assertEquals(0xFF000000.toInt(), blackOut.toArgb())
        session.syncExternal(Color(blackOut.toArgb()), supportsAlpha = true)
        assertEquals(initialHue, session.hue, 0.01f)
        assertEquals(initialSat, session.hsbS, 0.01f)
        val restoredFromBlack = session.updateHsb(newV = 1f)
        assertEquals(initial.toArgb(), restoredFromBlack.toArgb())

        // 2. HSB 饱和度拉到 0（纯白）并经过 8-bit 往返：色相保持不跳回 0° 红
        val whiteOut = session.updateHsb(newS = 0f, newV = 1f)
        assertEquals(0xFFFFFFFF.toInt(), whiteOut.toArgb())
        session.syncExternal(Color(whiteOut.toArgb()), supportsAlpha = true)
        assertEquals(initialHue, session.hue, 0.01f)

        // 3. RGB 滑块拉到中性灰与纯黑：色相保持
        session.updateRgb(0.5f, 0.5f, 0.5f)
        assertEquals(initialHue, session.hue, 0.01f)
        session.updateRgb(0f, 0f, 0f)
        assertEquals(initialHue, session.hue, 0.01f)

        // 4. 恢复蓝色后将 alpha 拉到 0f：未预乘底色与色相完整保留
        session.selectFullColor(initial, supportsAlpha = true)
        val transparentOut = session.updateAlpha(0f)
        assertEquals(0f, transparentOut.alpha, 0.0001f)
        assertEquals(0xFF0A84FF.toInt(), session.rgbArgb)
        session.syncExternal(Color(transparentOut.toArgb()), supportsAlpha = true)
        assertEquals(0xFF0A84FF.toInt(), session.rgbArgb)
        assertEquals(initialHue, session.hue, 0.01f)
        assertEquals(0xFF0A84FF.toInt(), session.updateAlpha(1f).toArgb())
    }

    @Test
    fun sessionKeepsRightEdge360AndVividSpectrumOnExtremeBlackAndWhite() {
        // 横轴最右端 360° (planeX = 1.0f) 经过同步与模型切换后保持 1.0f，不回跳到 0.0f
        val redSession = ColorPickerSession(Color(0xFFFF0000), initialModel = SpectrumModel.HSL)
        val rightEdge = redSession.pickFromSpectrum(SpectrumModel.HSL, x = 1f, y = 0.5f, z = 1f)
        redSession.syncExternal(Color(rightEdge.toArgb()), supportsAlpha = true)
        assertEquals(1f, redSession.planeX, 0.0001f)
        assertEquals(360f, redSession.hue, 0.01f)
        redSession.selectSpectrumModel(SpectrumModel.HSB)
        assertEquals(1f, redSession.planeZ, 0.0001f)
        redSession.selectSpectrumModel(SpectrumModel.HSL)
        assertEquals(1f, redSession.planeX, 0.0001f)

        // 纯白与纯黑切入 HSL / HCT / LCH 时：颜色严格仍为纯白/纯黑，但第三维饱和度/彩度保持鲜艳可用
        for (extreme in listOf(Color.White, Color.Black)) {
            val s = ColorPickerSession(extreme, initialModel = SpectrumModel.HSB)
            s.selectSpectrumModel(SpectrumModel.HSL)
            assertEquals(extreme.toArgb(), s.currentColor.toArgb())
            assertEquals(1f, s.planeZ, 0.001f)

            s.selectSpectrumModel(SpectrumModel.HCT)
            assertEquals(extreme.toArgb(), s.currentColor.toArgb())
            assertTrue(s.planeZ >= 0.64f)

            s.selectSpectrumModel(SpectrumModel.LCH)
            assertEquals(extreme.toArgb(), s.currentColor.toArgb())
            assertTrue(s.planeZ >= 0.64f)
        }
    }

    @Test
    fun hexSanitizerAndParsersHandleRealtimeShorthandAndInvalidInputs() {
        assertEquals("0A84FF", sanitizeHexInput("#0a84ff-xyz", supportsAlpha = false))
        assertEquals("0A84FF80", sanitizeHexInput("#0a84ff8099", supportsAlpha = true))
        assertEquals("0A84FF", sanitizeHexInput("#0a84ff80", supportsAlpha = false))

        assertNull(parseRealtimeHex("F0A", supportsAlpha = true))
        assertNull(parseRealtimeHex("0A84F", supportsAlpha = true))
        assertNull(parseRealtimeHex("0A84FF8", supportsAlpha = true))

        val six = parseRealtimeHex("0A84FF", supportsAlpha = true)
        assertNotNull(six)
        assertEquals(0xFF0A84FF.toInt(), six!!.rgbArgb)
        assertNull(six.alpha)

        val eight = parseRealtimeHex("0A84FF80", supportsAlpha = true)
        assertNotNull(eight)
        assertEquals(0xFF0A84FF.toInt(), eight!!.rgbArgb)
        assertEquals(0x80 / 255f, eight.alpha!!, 0.002f)

        val short3 = parseCommittedHex("#f0a", supportsAlpha = true)
        assertNotNull(short3)
        assertEquals(0xFFFF00AA.toInt(), short3!!.rgbArgb)
        assertNull(short3.alpha)

        assertNull(parseCommittedHex("12", supportsAlpha = true))
        assertNull(parseCommittedHex("1234", supportsAlpha = true))
        assertNull(parseCommittedHex("GGGGGG", supportsAlpha = true))

        assertEquals("0A84FF", formatHexDigits(0xFF0A84FF.toInt(), 1f, supportsAlpha = true))
        assertEquals("0A84FF80", formatHexDigits(0xFF0A84FF.toInt(), 0x80 / 255f, supportsAlpha = true))
        assertEquals("0A84FF", formatHexDigits(0xFF0A84FF.toInt(), 0.5f, supportsAlpha = false))
    }
}
