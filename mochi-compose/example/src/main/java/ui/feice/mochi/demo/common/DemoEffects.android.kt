// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.common

import android.graphics.RenderEffect as AndroidEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect

@Composable
internal fun DemoBackHandler(enabled: Boolean = true, onBack: () -> Unit) {
    BackHandler(enabled, onBack)
}

internal fun createDemoShader(source: String): DemoShader? {
    if (Build.VERSION.SDK_INT < 33) return null
    return runCatching { AndroidDemoShader(RuntimeShader(source)) }.getOrNull()
}

@RequiresApi(33)
private class AndroidDemoShader(private val shader: RuntimeShader) : DemoShader {
    override fun setFloatUniform(name: String, vararg values: Float) {
        shader.setFloatUniform(name, values)
    }

    override fun effect(blur: Float): RenderEffect {
        val effect = AndroidEffect.createRuntimeShaderEffect(shader, "content")
        if (blur <= 0.5f) return effect.asComposeRenderEffect()
        val filter = AndroidEffect.createBlurEffect(blur, blur, Shader.TileMode.DECAL)
        return AndroidEffect.createChainEffect(filter, effect).asComposeRenderEffect()
    }
}
