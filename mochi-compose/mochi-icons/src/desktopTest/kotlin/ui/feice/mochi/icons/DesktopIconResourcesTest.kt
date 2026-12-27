// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.icons

import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopIconResourcesTest {
    @Test
    fun catalogAndAliasesLoadFromClasspath() {
        runBlocking { MochiLucide.preload() }
        val catalog = MochiLucide.catalog()
        assertEquals(2170, catalog.size)
        assertSame(catalog, MochiIonicons.catalog())
        assertTrue(MochiLucide.search(catalog, "喜欢").any { it.name == "heart" })
        assertEquals("house", MochiLucide.resolveName("home"))
        assertTrue(MochiIonicons.exists("notifications-outline"))
        assertEquals("person", MochiLucide.resolveName("person"))
        assertEquals("user", MochiIonicons.vector("person-outline", optical = false)?.name)
        assertFalse(MochiLucide.exists("heart@fill"))
        assertNull(MochiLucide.vector("no-such-icon"))
        DesktopIconAssets.open("mochi-icons/LICENSE-lucide.txt").use { assertTrue(it.read() >= 0) }
    }

    @Test
    fun skiaMaskReadsAndClearsAlpha() {
        val mask = CentroidMask(24)
        mask.clear()
        mask.canvas.drawRect(2f, 5f, 4f, 8f, Paint())
        val pixel = 5 * mask.rowBytes + 2
        assertEquals(255, mask.readAlpha()[pixel].toInt() and 0xff)
        mask.clear()
        assertEquals(0, mask.readAlpha()[pixel].toInt())
    }

    @Test
    fun asymmetricInkShiftsTheArrowAwayFromItsHead() {
        // 两侧箭头包围盒均以 (12, 12) 为中心。若蒙版无墨迹，两者都不会偏移。
        fun centerX(name: String): Float {
            val group = requireNotNull(MochiLucide.vector(name)).root.first() as VectorGroup
            return 12f * group.scaleX + group.translationX
        }

        assertTrue(centerX("arrow-right") < 11.5f)
        assertTrue(centerX("arrow-left") > 12.5f)
    }

    @Test
    fun outlineAndFilledShareOpticalTransform() {
        val outline = requireNotNull(MochiLucide.vector("heart"))
        val filled = requireNotNull(MochiLucide.vector("heart", MochiIconStyle.Filled))
        assertEquals("heart@fill", filled.name)
        val a = outline.root.first() as VectorGroup
        val b = filled.root.first() as VectorGroup
        assertTrue(a.scaleX in 0.85f..1.3f)
        assertEquals(a.scaleX, b.scaleX, 0f)
        assertEquals(a.translationX, b.translationX, 0f)
        assertEquals(a.translationY, b.translationY, 0f)
        assertSame(outline, MochiLucide.vector("heart"))
    }

    @Test
    fun sharpBoldKeepsNativeCoordinatesWhenOpticalIsOff() {
        val icon = requireNotNull(MochiLucide.vector("chevron-right", MochiIconStyle.Sharp, FontWeight.Bold, optical = false))
        val path = icon.root.first() as VectorPath
        assertEquals(StrokeCap.Square, path.strokeLineCap)
        assertEquals(StrokeJoin.Miter, path.strokeLineJoin)
        assertEquals(2.25f, path.strokeLineWidth, 0f)
    }
}
