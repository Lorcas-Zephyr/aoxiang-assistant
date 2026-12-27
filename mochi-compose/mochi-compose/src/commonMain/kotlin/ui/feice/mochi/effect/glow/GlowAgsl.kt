// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glow

// 按压高光的 AGSL 片段：融球本体、融球颈、面板内部的便宜 shader 共用同一段无描边体积光光学模型，与 Modifier.mochiGlow 画法一致——
// 以手指为中心的柔和体积光层，不画贴边亮丝。
internal const val GLOW_UNIFORMS = """
uniform float2 uTouch;       // 手指位置（px）
uniform float uGlow;         // 发光强度 0..1
uniform float uGlowR;        // 发光半径（px）
layout(color) uniform half4 uGlowColor;
"""

internal const val GLOW_AGSL = """
float4 glowOver(float4 fill, float2 fc, float d) {
    if (uGlow <= 0.001) return float4(fill.rgb * fill.a, fill.a);
    float4 gc = float4(uGlowColor);
    float k = uGlow * gc.a;
    if (k <= 0.001) return float4(fill.rgb * fill.a, fill.a);

    float glowR = max(uGlowR, 1.0);
    float dist = length(fc - uTouch);
    float r = dist / glowR;
    // ±0.5/255 的快速无 sin 抖动消除 8 位色阶；柔光本体相加叠一层，和 drawGlowBody 一致
    float body = exp(-r * r * r * 1.6) * 0.85 * k;
    if (body > 0.0) {
        float n = (fract(52.9829189 * fract(dot(fc, float2(0.06711056, 0.00583715)))) - 0.5) / 255.0;
        fill.rgb = min(fill.rgb + clamp(body * 0.28 + n, 0.0, 1.0) * gc.rgb, 1.0);
    }
    return float4(fill.rgb * fill.a, fill.a);
}
"""

/**
 * 普通形状上的柔光，曲线和抖动与 [GLOW_AGSL] 相同，输出预乘颜色，用相加混合画上去。
 * 光很淡，整片只跨十几级亮度，不抖动会看出一圈圈台阶。颜色和透明度一起抖，否则抖高的那一半会被透明度截掉。
 */
internal const val GLOW_SHAPE_AGSL = """
uniform float2 uTouch;
uniform float uGlowR;
uniform float uAmount;
uniform float3 uGlowRgb;

half4 main(float2 fc) {
    float r = length(fc - uTouch) / uGlowR;
    float body = exp(-r * r * r * 1.6) * 0.85 * uAmount;
    if (body < 0.0002) return half4(0.0);
    float n = (fract(52.9829189 * fract(dot(fc, float2(0.06711056, 0.00583715)))) - 0.5) / 255.0;
    float a = clamp(body + n, 0.0, 1.0);
    return half4(half3(uGlowRgb * a), half(a));
}
"""
