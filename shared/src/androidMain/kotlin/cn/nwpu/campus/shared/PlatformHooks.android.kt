package cn.nwpu.campus.shared

import android.graphics.RuntimeShader
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.annotation.RequiresApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalView
import cn.nwpu.campus.shared.ui.drawGeometricMetaballFallback
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.max
import kotlin.math.min

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
actual fun ProvideNoPlatformOverscroll(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalOverscrollConfiguration provides null, content = content)
}

@Composable
actual fun rememberMochiHaptic(): (MochiHapticKind) -> Unit {
    val view = LocalView.current
    return remember(view) {
        { kind ->
            if (!view.isInEditMode) {
                val code = when (kind) {
                    MochiHapticKind.Tick -> HapticFeedbackConstants.CLOCK_TICK
                    MochiHapticKind.Click -> HapticFeedbackConstants.CONTEXT_CLICK
                    MochiHapticKind.Confirm -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        HapticFeedbackConstants.CONFIRM
                    } else {
                        HapticFeedbackConstants.CONTEXT_CLICK
                    }
                }
                view.performHapticFeedback(code)
            }
        }
    }
}

private const val MOCHI_METABALL_AGSL = """
uniform float2 uCenterA;
uniform float2 uHalfA;
uniform float uRadiusA;
uniform float2 uCenterB;
uniform float2 uHalfB;
uniform float uRadiusB;
uniform float uK;
uniform float uBlendWidth;
uniform float uMerge;
uniform float uShadowAlpha;
uniform float uDensity;
layout(color) uniform half4 uColorA;
layout(color) uniform half4 uColorB;
layout(color) uniform half4 uShadowColor;

float sdRoundRect(float2 p, float2 c, float2 h, float r) {
    float rr = min(r, min(h.x, h.y));
    float2 q = abs(p - c) - h + rr;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - rr;
}

float smin(float a, float b, float k) {
    if (k <= 0.01) return min(a, b);
    float h = max(k - abs(a - b), 0.0) / k;
    return min(a, b) - h * h * k * 0.25;
}

float shadowCov(float d, float sigma) {
    return 1.0 / (1.0 + exp(clamp(d / max(sigma, 0.5) * 1.65, -24.0, 24.0)));
}

half4 main(float2 fc) {
    float da = sdRoundRect(fc, uCenterA, uHalfA, uRadiusA);
    float db = sdRoundRect(fc, uCenterB, uHalfB, uRadiusB);
    float d = smin(da, db, uK);

    float4 outCol = float4(0.0);
    if (uShadowAlpha > 0.001) {
        float2 pAmb = fc - float2(0.0, 8.0 * uDensity);
        float dAmb = smin(
            sdRoundRect(pAmb, uCenterA, max(uHalfA - 2.0 * uDensity, 0.5), uRadiusA),
            sdRoundRect(pAmb, uCenterB, max(uHalfB - 2.0 * uDensity, 0.5), uRadiusB),
            uK
        );
        float2 pKey = fc - float2(0.0, 2.5 * uDensity);
        float dKey = smin(
            sdRoundRect(pKey, uCenterA, uHalfA, uRadiusA),
            sdRoundRect(pKey, uCenterB, uHalfB, uRadiusB),
            uK
        );
        float sa = shadowCov(dAmb, 18.0 * uDensity) * 0.24 * uShadowAlpha
                 + shadowCov(dKey, 5.0 * uDensity) * 0.18 * uShadowAlpha;
        float scAlpha = clamp(sa * uShadowColor.a, 0.0, 1.0);
        outCol = float4(uShadowColor.rgb * scAlpha, scAlpha);
    }

    float bodyMask = clamp(0.5 - d, 0.0, 1.0);
    if (bodyMask > 0.001) {
        float w = max(smoothstep(-uBlendWidth, uBlendWidth, da - db), uMerge);
        float4 fill = mix(float4(uColorA), float4(uColorB), w);
        float fa = fill.a * bodyMask;
        float3 premul = fill.rgb * fa;
        outCol = float4(premul + outCol.rgb * (1.0 - fa), fa + outCol.a * (1.0 - fa));
    }
    return half4(outCol);
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object AndroidMetaballShaderHolder {
    val shader: RuntimeShader by lazy { RuntimeShader(MOCHI_METABALL_AGSL) }
    val brush: ShaderBrush by lazy { ShaderBrush(shader) }
}

actual fun DrawScope.drawPlatformMetaball(
    rectA: Rect,
    radiusA: Float,
    rectB: Rect,
    radiusB: Float,
    fusePx: Float,
    colorA: Color,
    colorB: Color,
    shadowColor: Color,
    shadowAlpha: Float,
    merge: Float,
) {
    // Fast native GPU path when no liquid fusion neck and no shader shadow is needed (zero shader overhead!)
    if (fusePx <= 0.5f && shadowAlpha <= 0.01f) {
        val rB = min(radiusB, min(rectB.width, rectB.height) * 0.5f).coerceAtLeast(0f)
        if (rectA != rectB) {
            val rA = min(radiusA, min(rectA.width, rectA.height) * 0.5f).coerceAtLeast(0f)
            drawRoundRect(
                color = androidx.compose.ui.graphics.lerp(colorA, colorB, merge.coerceIn(0f, 1f)),
                topLeft = rectA.topLeft,
                size = rectA.size,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(rA),
            )
        }
        drawRoundRect(
            color = colorB,
            topLeft = rectB.topLeft,
            size = rectB.size,
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(rB),
        )
        return
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = AndroidMetaballShaderHolder.shader
        val halfA = Offset(rectA.width * 0.5f, rectA.height * 0.5f)
        val halfB = Offset(rectB.width * 0.5f, rectB.height * 0.5f)
        shader.setFloatUniform("uCenterA", rectA.center.x, rectA.center.y)
        shader.setFloatUniform("uHalfA", max(halfA.x, 0.5f), max(halfA.y, 0.5f))
        shader.setFloatUniform("uRadiusA", max(radiusA, 0f))
        shader.setFloatUniform("uCenterB", rectB.center.x, rectB.center.y)
        shader.setFloatUniform("uHalfB", max(halfB.x, 0.5f), max(halfB.y, 0.5f))
        shader.setFloatUniform("uRadiusB", max(radiusB, 0f))
        shader.setFloatUniform("uK", max(fusePx, 0f))
        shader.setFloatUniform("uBlendWidth", max(fusePx * 0.85f, 8f * density))
        shader.setFloatUniform("uMerge", merge.coerceIn(0f, 1f))
        shader.setFloatUniform("uShadowAlpha", shadowAlpha.coerceIn(0f, 1f))
        shader.setFloatUniform("uDensity", density)
        shader.setColorUniform("uColorA", android.graphics.Color.argb(colorA.alpha, colorA.red, colorA.green, colorA.blue))
        shader.setColorUniform("uColorB", android.graphics.Color.argb(colorB.alpha, colorB.red, colorB.green, colorB.blue))
        shader.setColorUniform("uShadowColor", android.graphics.Color.argb(shadowColor.alpha, shadowColor.red, shadowColor.green, shadowColor.blue))

        val pad = max(fusePx, 0f) + if (shadowAlpha > 0f) 48f * density else 4f * density
        val left = min(rectA.left, rectB.left) - pad
        val top = min(rectA.top, rectB.top) - pad
        val right = max(rectA.right, rectB.right) + pad
        val bottom = max(rectA.bottom, rectB.bottom) + pad
        if (right > left && bottom > top) {
            drawRect(
                brush = AndroidMetaballShaderHolder.brush,
                topLeft = Offset(left, top),
                size = Size(right - left, bottom - top),
            )
        }
    } else {
        drawGeometricMetaballFallback(
            rectA = rectA,
            radiusA = radiusA,
            rectB = rectB,
            radiusB = radiusB,
            fusePx = fusePx,
            colorA = colorA,
            colorB = colorB,
            shadowColor = shadowColor,
            shadowAlpha = shadowAlpha,
            merge = merge,
        )
    }
}

actual fun currentEpochMillis(): Long = System.currentTimeMillis()

actual fun currentLocalDate(): CampusDate {
    val d = LocalDate.now()
    return CampusDate(d.year, d.monthValue, d.dayOfMonth)
}

actual fun currentLocalTime(): CampusTime {
    val t = LocalTime.now()
    return CampusTime(t.hour, t.minute)
}
