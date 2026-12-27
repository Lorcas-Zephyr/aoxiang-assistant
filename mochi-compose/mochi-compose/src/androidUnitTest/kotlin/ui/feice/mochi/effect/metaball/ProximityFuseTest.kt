// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.metaball

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Test

class ProximityFuseTest {
    private val button = Rect(0f, 0f, 40f, 40f)

    @Test
    fun zeroReachDisablesFusionEvenWhenButtonsTouch() {
        assertEquals(0f, proximityFuse(button, button.translate(40f, 0f), 0f), 0f)
        assertEquals(0f, proximityFuse(button, button.translate(45f, 0f), 0f), 0f)
    }

    @Test
    fun positiveReachFadesFromTouchingToTheDistanceLimit() {
        assertEquals(1f, proximityFuse(button, button.translate(40f, 0f), 10f), 0f)
        assertEquals(0.5f, proximityFuse(button, button.translate(45f, 0f), 10f), 0f)
        assertEquals(0f, proximityFuse(button, button.translate(50f, 0f), 10f), 0f)
    }
}
