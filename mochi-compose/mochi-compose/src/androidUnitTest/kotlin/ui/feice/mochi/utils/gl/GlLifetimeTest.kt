// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils.gl

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class GlLifetimeTest {
    @Test
    fun refusesOversizedOrEmptyLayersBeforeAllocatingSurfaces() {
        assertTrue(validGlSize(1080, 2400))
        assertTrue(validGlSize(4096, 4096))
        assertFalse(validGlSize(4096, 4097))
        assertFalse(validGlSize(1, Int.MAX_VALUE))
        assertFalse(validGlSize(Int.MAX_VALUE, Int.MAX_VALUE))
        assertFalse(validGlSize(-1, -2))
        assertFalse(validGlSize(0, 2))
    }

    @Test
    fun closesConsumerBeforeEglAndReleasesOnlyOnce() {
        val held = listOf("display", "context", "pbuffer", "texture", "surface", "node", "renderer")
        val released = mutableListOf<String>()
        val owner = GlLifetime()
        for (name in held) owner.onClose { released += name }
        owner.close()
        owner.close()
        assertEquals(held.asReversed(), released)
    }

    @Test
    fun failureDuringSetupClosesOnlyAcquiredResources() {
        val failure = IllegalStateException("eglCreatePbufferSurface")
        val released = mutableListOf<String>()
        val result = runCatching {
            GlLifetime().use { owner ->
                owner.onClose { released += "display" }
                owner.onClose { released += "context" }
                throw failure
            }
        }
        assertSame(failure, result.exceptionOrNull())
        assertEquals(listOf("context", "display"), released)
    }

    @Test
    fun failedCleanupDoesNotLeakTheRemainingObjects() {
        val owner = GlLifetime()
        val released = mutableListOf<String>()
        val first = IllegalStateException("renderer")
        val second = IllegalStateException("surface")
        owner.onClose { released += "context" }
        owner.onClose { throw second }
        owner.onClose { throw first }
        val result = runCatching { owner.close() }
        owner.close()
        assertSame(first, result.exceptionOrNull())
        assertSame(second, first.suppressed.single())
        assertEquals(listOf("context"), released)
    }
}
