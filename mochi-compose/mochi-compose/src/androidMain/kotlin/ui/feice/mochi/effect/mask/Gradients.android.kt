// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.mask

import android.graphics.LinearGradient
import android.graphics.Shader.TileMode
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.lerp

internal actual fun Color.gradientStopColor(): Color = if (Build.VERSION.SDK_INT >= 29) Api29SmoothGradient.toLinearExt(this) else this

internal actual fun smoothLinearGradient(from: Color, to: Color, start: Offset, end: Offset): Brush {
    if (Build.VERSION.SDK_INT >= 29) {
        return Api29SmoothGradient.smoothLinear(from, to, start, end)
    }
    return Brush.linearGradient(*MochiSmoothGradient.stops(from, to), start = start, end = end)
}

/** Android's int gradient constructors round every stop to 8-bit sRGB before drawing. */
internal actual fun colorManagedGradient(stops: Array<Pair<Float, Color>>, start: Offset, end: Offset): Brush {
    if (Build.VERSION.SDK_INT < 29) return Brush.linearGradient(*stops, start = start, end = end)
    return Api29SmoothGradient.fromStops(stops, start, end)
}

@RequiresApi(29)
private object Api29SmoothGradient {
    private val linearExt = android.graphics.ColorSpace.get(android.graphics.ColorSpace.Named.LINEAR_EXTENDED_SRGB)

    fun toLinearExt(color: Color): Color = color.convert(ColorSpaces.LinearExtendedSrgb)

    private fun packLinearExt(color: Color): Long {
        val c = color.convert(ColorSpaces.LinearExtendedSrgb)
        return android.graphics.Color.pack(
            if (c.red.isFinite()) c.red.coerceIn(-0.5f, 7.4999f) else 0f,
            if (c.green.isFinite()) c.green.coerceIn(-0.5f, 7.4999f) else 0f,
            if (c.blue.isFinite()) c.blue.coerceIn(-0.5f, 7.4999f) else 0f,
            if (c.alpha.isFinite()) c.alpha.coerceIn(0f, 1f) else 1f,
            linearExt,
        )
    }

    fun smoothLinear(from: Color, to: Color, start: Offset, end: Offset): Brush {
        val ef = if (from.alpha == 0f && to.alpha > 0f) to.copy(alpha = 0f) else from
        val et = if (to.alpha == 0f && from.alpha > 0f) from.copy(alpha = 0f) else to
        val f = ef.convert(ColorSpaces.LinearExtendedSrgb)
        val t = et.convert(ColorSpaces.LinearExtendedSrgb)
        val colors = LongArray(DefaultSmoothWeights.size) { i ->
            packLinearExt(lerp(f, t, DefaultSmoothWeights[i]))
        }
        return makeBrush(colors, DefaultSmoothPositions, start, end)
    }

    fun fromStops(stops: Array<Pair<Float, Color>>, start: Offset, end: Offset): Brush {
        val colors = LongArray(stops.size) { packLinearExt(stops[it].second) }
        val positions = FloatArray(stops.size) { stops[it].first }
        return makeBrush(colors, positions, start, end)
    }

    private fun makeBrush(colors: LongArray, positions: FloatArray, start: Offset, end: Offset): Brush {
        val fixedCoords = start.x != Float.POSITIVE_INFINITY &&
            start.y != Float.POSITIVE_INFINITY &&
            end.x != Float.POSITIVE_INFINITY &&
            end.y != Float.POSITIVE_INFINITY
        if (fixedCoords) {
            val shader = LinearGradient(start.x, start.y, end.x, end.y, colors, positions, TileMode.CLAMP)
            return object : ShaderBrush() {
                override fun createShader(size: Size): Shader = shader
            }
        }
        return object : ShaderBrush() {
            override fun createShader(size: Size): Shader = LinearGradient(
                start.x.finiteOr(size.width),
                start.y.finiteOr(size.height),
                end.x.finiteOr(size.width),
                end.y.finiteOr(size.height),
                colors,
                positions,
                TileMode.CLAMP,
            )
        }
    }
}

private fun Float.finiteOr(fallback: Float): Float = if (this == Float.POSITIVE_INFINITY) fallback else this
