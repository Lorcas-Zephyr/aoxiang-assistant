// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils.gl

import android.graphics.Bitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.layer.GraphicsLayer
import kotlin.math.ceil
import kotlin.math.exp
import ui.feice.mochi.effect.content.blurSigma

private const val MaxPairs = 16

internal const val GAUSSIAN_BLUR_SOURCE = """
uniform shader content;
uniform float4 uBlurPairs[$MaxPairs];
uniform float uCenter;
uniform float uSaturation;
uniform int uEdge;

float4 readPixel(float2 p) {
    if (uEdge == 1) {
        float2 opacity = clamp(min(p, mochiSize - p) + 0.5, 0.0, 1.0);
        return content.eval(p) * opacity.x * opacity.y;
    }
    if (uEdge == 2) {
        p = mochiSize - abs(mod(p, 2.0 * mochiSize) - mochiSize);
    }
    if (uEdge == 3) {
        p = mod(p - 0.5, mochiSize) + 0.5;
        float2 wrap = max(p - mochiSize + 0.5, 0.0);
        if (wrap.x > 0.0) return mix(content.eval(p), content.eval(float2(0.5, p.y)), wrap.x);
        if (wrap.y > 0.0) return mix(content.eval(p), content.eval(float2(p.x, 0.5)), wrap.y);
    }
    return content.eval(p);
}

half4 main(float2 p) {
    float4 result = content.eval(p) * uCenter;
    for (int i = 0; i < $MaxPairs; ++i) {
        float3 tap = uBlurPairs[i].xyz;
        if (tap.z == 0.0) break;
        result += (readPixel(p - tap.xy) + readPixel(p + tap.xy)) * tap.z;
    }
    if (uSaturation != 1.0) {
        float gray = dot(result.rgb, float3(0.213, 0.715, 0.072));
        result.rgb = clamp(mix(float3(gray), result.rgb, uSaturation), float3(0.0), float3(result.a));
    }
    return result;
}
"""

/**
 * 利用双线性插值把相邻两个高斯采样点合为一次读取。半径超过降采样后的常用范围时，
 * 拉开采样间距，仍覆盖两侧各三个标准差。
 */
internal fun blurUniforms(radius: Float, horizontal: Boolean, saturation: Float): Map<String, FloatArray> {
    val pairs = FloatArray(MaxPairs * 4)
    var total = 1f
    if (radius.isFinite() && radius > 0f) {
        val sigma = blurSigma(radius)
        val step = (3f * sigma / (2 * MaxPairs)).coerceAtLeast(1f)
        val count = ceil(1.5f * sigma / step).toInt().coerceAtMost(MaxPairs)
        val k = -0.5f * (step / sigma) * (step / sigma)
        repeat(count) { i ->
            val pos = 2 * i + 1
            val first = exp(k * pos * pos)
            val second = exp(k * (pos + 1) * (pos + 1))
            val weight = first + second
            pairs[4 * i + if (horizontal) 0 else 1] = (pos + second / weight) * step
            pairs[4 * i + 2] = weight
            total += 2f * weight
        }
        repeat(count) { pairs[4 * it + 2] /= total }
    }
    return mapOf("uCenter" to floatArrayOf(1f / total), "uBlurPairs" to pairs, "uSaturation" to floatArrayOf(saturation))
}

internal fun renderGlBlur(
    layer: GraphicsLayer,
    radiusX: Float,
    radiusY: Float,
    saturation: Float,
    tileMode: TileMode,
    hardwareOutput: Boolean = false,
    allowPixelPack: Boolean = false,
): Bitmap? {
    val edge = when (tileMode) {
        TileMode.Decal -> 1
        TileMode.Mirror -> 2
        TileMode.Repeated -> 3
        else -> 0
    }
    val both = radiusX > 0f && radiusY > 0f
    val first = when {
        both -> blurUniforms(radiusX, horizontal = true, saturation = 1f)
        radiusX > 0f -> blurUniforms(radiusX, horizontal = true, saturation = saturation)
        else -> blurUniforms(radiusY, horizontal = false, saturation = saturation)
    }
    return GlRenderer.render(
        GAUSSIAN_BLUR_SOURCE,
        first,
        mapOf("uEdge" to edge),
        layer.size.width,
        layer.size.height,
        0f,
        0f,
        layer = layer,
        secondFloats = if (both) blurUniforms(radiusY, horizontal = false, saturation = saturation) else null,
        hardwareOutput = hardwareOutput,
        allowPixelPack = allowPixelPack,
    )
}
