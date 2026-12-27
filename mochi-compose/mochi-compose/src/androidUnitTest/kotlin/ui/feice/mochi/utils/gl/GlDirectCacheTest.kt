// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils.gl

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class GlDirectCacheTest {
    @Test
    fun parameterOrderDoesNotMatterAndUpdatesDoNotChangeStoredKeys() {
        val tint = floatArrayOf(0.25f, 0.9f, 0.5f)
        val ints = mutableMapOf("count" to 1)
        val a = key(mapOf("tint" to tint, "r" to floatArrayOf(3f)), ints)
        val b = key(mapOf("r" to floatArrayOf(3f), "tint" to tint.copyOf()), ints.toMap())
        assertEquals(a.hashCode(), b.hashCode())
        assertEquals(a, b)
        tint[0] = 0.5f
        assertEquals(a, b)
        assertNotEquals(a, key(mapOf("r" to floatArrayOf(3f), "tint" to tint), ints))
        tint[0] = 0.25f
        ints["count"] = 2
        assertEquals(a, b)
        assertNotEquals(a, key(mapOf("r" to floatArrayOf(3f), "tint" to tint), ints))
    }

    @Test
    fun changingOriginOrBoundsChangesTheCacheKey() {
        fun area(w: Int, h: Int, x: Float, y: Float) = GlDirectKey("test", w, h, x, y, emptyMap(), emptyMap())
        val a = area(10, 20, 0f, 0f)
        assertNotEquals(a, area(20, 10, 0f, 0f))
        assertNotEquals(a, area(10, 20, -1f, 0f))
        assertNotEquals(a, area(10, 20, 0f, -1f))
    }

    private fun key(floats: Map<String, FloatArray>, ints: Map<String, Int>) = GlDirectKey("test", 100, 50, 0f, 0f, floats, ints)
}
