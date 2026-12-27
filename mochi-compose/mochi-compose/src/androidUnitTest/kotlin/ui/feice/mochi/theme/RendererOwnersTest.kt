// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import android.content.ComponentCallbacks
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RendererOwnersTest {
    @get:Rule val rule = createComposeRule()

    private class Host : LifecycleOwner {
        override val lifecycle = LifecycleRegistry(this)
    }

    private class TrackingContext : ContextWrapper(RuntimeEnvironment.getApplication()) {
        var registered = 0

        override fun getApplicationContext(): Context = this

        override fun registerComponentCallbacks(callback: ComponentCallbacks) {
            if (callback is RendererOwners) registered++
        }

        override fun unregisterComponentCallbacks(callback: ComponentCallbacks) {
            if (callback is RendererOwners) registered--
        }
    }

    @Test
    fun releasesWhenLastVisibleWindowStopsAndAgainAfterRestart() {
        var releases = 0
        val owners = RendererOwners { releases++ }
        val app = TrackingContext()
        val first = Host()
        val second = Host()
        first.lifecycle.currentState = Lifecycle.State.RESUMED
        val detachFirst = owners.bind(app, first.lifecycle)
        val detachSecond = owners.bind(app, second.lifecycle)
        second.lifecycle.currentState = Lifecycle.State.STARTED
        val detachLocal = owners.bind(app, second.lifecycle)
        assertEquals(1, app.registered)
        first.lifecycle.currentState = Lifecycle.State.CREATED
        detachFirst()
        detachLocal()
        assertEquals(0, releases)
        second.lifecycle.currentState = Lifecycle.State.CREATED
        assertEquals(1, releases)
        assertEquals(0, app.registered)
        second.lifecycle.currentState = Lifecycle.State.STARTED
        assertEquals(1, app.registered)
        second.lifecycle.currentState = Lifecycle.State.DESTROYED
        detachSecond()
        assertEquals(2, releases)
        assertEquals(0, app.registered)
    }

    @Suppress("DEPRECATION")
    @Test
    fun memoryPressureDropsResourcesWithoutLosingOwners() {
        var releases = 0
        val owners = RendererOwners { releases++ }
        val app = TrackingContext()
        val detach = owners.bind(app, null)
        owners.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
        owners.onLowMemory()
        assertEquals(2, releases)
        assertEquals(1, app.registered)
        detach()
        assertEquals(3, releases)
        assertEquals(0, app.registered)
    }

    @Test
    fun hostThemeTracksRendererWithoutWindowEffects() {
        val app = TrackingContext()
        val host = Host()
        host.lifecycle.currentState = Lifecycle.State.STARTED
        val view = View(app).apply { setViewTreeLifecycleOwner(host) }
        val visible = mutableStateOf(true)
        val enabled = MochiGraphics.glslEnabled
        val force = MochiGraphics.forceGlsl
        try {
            MochiGraphics.glslEnabled = true
            MochiGraphics.forceGlsl = true
            rule.setContent {
                if (visible.value) {
                    CompositionLocalProvider(LocalView provides view) {
                        MochiHostTheme(lightColorScheme(), defaultTextStyles(), defaultShapes()) {}
                    }
                }
            }
            rule.runOnIdle {
                assertEquals(1, app.registered)
                MochiGraphics.glslEnabled = false
            }
            rule.runOnIdle {
                assertEquals(0, app.registered)
                MochiGraphics.glslEnabled = true
            }
            rule.runOnIdle {
                assertEquals(1, app.registered)
                visible.value = false
            }
            rule.runOnIdle { assertEquals(0, app.registered) }
        } finally {
            MochiGraphics.glslEnabled = enabled
            MochiGraphics.forceGlsl = force
        }
    }
}
