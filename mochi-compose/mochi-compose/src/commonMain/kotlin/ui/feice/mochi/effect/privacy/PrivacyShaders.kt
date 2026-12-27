// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.privacy

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.utils.MochiRuntimeShader
import ui.feice.mochi.utils.RuntimeBrush
import ui.feice.mochi.utils.canDrawRuntimeShader
import ui.feice.mochi.utils.smoothstep
import ui.feice.mochi.utils.supportsShaders
import ui.feice.mochi.utils.usesDirectGl
import ui.feice.mochi.utils.usesGlsl

// 跨平台 AGSL / SkSL / GLSL ES 3.00 共享隐私遮罩着色器（仅使用单行注释与标准浮点字面量以兼容 GlslFragment 转换器）。
// uStyle == 0: Telegram 剧透原版风格稀疏点云（单色/近单色 + 独立缓慢随机游走 + 淡入淡出重生生命周期 + 触点散逸波纹）
// uStyle == 1: 高品质平滑毛玻璃（四抽头三次 B 样条连续曲面插值 + CoreMaterial 柔光 + 三角分布蓝噪防色带微抖动）
internal const val PRIVACY_MASK_AGSL: String = """
uniform shader uPalette;
uniform float2 uSize;
uniform float2 uGrid;
uniform float4 uWave;
uniform float4 uParams;
uniform float4 uFrostedBase;
uniform float4 uInk;
uniform int uStyle;
uniform int uDark;

float4 privacyHash42(float2 p) {
    float4 p4 = fract(float4(p.xyxy) * float4(0.1031, 0.1030, 0.0973, 0.1099));
    p4 += dot(p4, p4.wzxy + 33.33);
    return fract((p4.xxyz + p4.yzzw) * p4.zywx);
}

float2 privacyRot(float2 v, float c, float s) {
    return float2(v.x * c - v.y * s, v.x * s + v.y * c);
}

float3 samplePaletteRaw(float2 texelCoord) {
    float2 maxCoord = max(uGrid - float2(0.5), float2(0.5));
    float2 clamped = clamp(texelCoord, float2(0.5), maxCoord);
    return float4(uPalette.eval(clamped)).rgb;
}

// 四抽头均匀三次 B 样条插值（Sigg & Hadwiger）：仅用 4 次硬件双线性取样合成 C2 连续曲面，消除一切双线性网格折痕与块状感
float3 samplePaletteBicubic(float2 uv) {
    float2 coord = clamp(uv, float2(0.0), float2(1.0)) * uGrid - float2(0.5);
    float2 base = floor(coord);
    float2 f = coord - base;
    float2 f2 = f * f;
    float2 f3 = f2 * f;
    float2 omf = float2(1.0) - f;
    float2 w0 = (omf * omf * omf) * (1.0 / 6.0);
    float2 w1 = (f3 * 3.0 - f2 * 6.0 + float2(4.0)) * (1.0 / 6.0);
    float2 w2 = (f3 * (-3.0) + f2 * 3.0 + f * 3.0 + float2(1.0)) * (1.0 / 6.0);
    float2 w3 = f3 * (1.0 / 6.0);
    float2 g0 = w0 + w1;
    float2 g1 = w2 + w3;
    float2 h0 = (base - float2(0.5)) + w1 / max(g0, float2(0.0001));
    float2 h1 = (base + float2(1.5)) + w3 / max(g1, float2(0.0001));
    float3 c00 = samplePaletteRaw(float2(h0.x, h0.y));
    float3 c10 = samplePaletteRaw(float2(h1.x, h0.y));
    float3 c01 = samplePaletteRaw(float2(h0.x, h1.y));
    float3 c11 = samplePaletteRaw(float2(h1.x, h1.y));
    float3 row0 = c00 * g0.x + c10 * g1.x;
    float3 row1 = c01 * g0.x + c11 * g1.x;
    return row0 * g0.y + row1 * g1.y;
}

float4 evalTgParticleCell(
    float2 qRot,
    float2 baseId,
    float2 cellOffset,
    float cell,
    float dp,
    float minRadius,
    float maxRadius,
    float occupancy,
    float timeSec,
    float layerSeed,
    float media,
    float rotC,
    float rotS,
    float2 waveRot
) {
    float2 id = baseId + cellOffset;
    float4 hBase = privacyHash42(id + float2(layerSeed, layerSeed * 1.37));
    if (hBase.w > occupancy) {
        return float4(0.0);
    }
    // 独立生命周期（1.6s .. 2.8s）：原地淡入 -> 自身随机角度缓慢游走 -> 淡出 -> 下一周期换位重生
    float lifeDur = 1.60 + hBase.z * 1.20;
    float lifeClock = (timeSec + hBase.x * lifeDur * 3.1 + hBase.y * 1.9) / lifeDur;
    float cycle = floor(lifeClock);
    float lifeFrac = lifeClock - cycle;

    float fadeIn = smoothstep(0.0, 0.26, lifeFrac);
    float fadeOut = 1.0 - smoothstep(0.66, 1.0, lifeFrac);
    float envelope = fadeIn * fadeOut;
    if (envelope <= 0.004) {
        return float4(0.0);
    }

    float4 hCycle = privacyHash42(id * 1.73 + float2(cycle * 13.1 + layerSeed, cycle * 7.9));
    float2 spawnOffset = (hCycle.xy - float2(0.5)) * 0.68;
    float angle = hCycle.z * 6.2831853;
    float2 dir = float2(cos(angle), sin(angle));
    float driftDist = (0.12 + 0.14 * hCycle.w) * (lifeFrac - 0.35);
    float2 particlePosRot = (id + float2(0.5) + spawnOffset + dir * driftDist) * cell;

    // 触点扩散波纹：颗粒在波前边缘按微偏散射角被向外推散、缩小并淡出，始终保持正圆颗粒
    float waveMask = 1.0;
    if (uWave.z >= 0.0) {
        float2 rel = particlePosRot - waveRot;
        float dist = length(rel);
        float feather = max(uWave.w, 1.0);
        waveMask = smoothstep(uWave.z - feather * 0.28, uWave.z + feather * 0.88, dist);
        if (waveMask <= 0.003) {
            return float4(0.0);
        }
        float pushFactor = 1.0 - waveMask;
        float2 radialDir = rel / max(dist, 0.5);
        float2 tangentDir = float2(-radialDir.y, radialDir.x);
        float2 scatterDir = radialDir + tangentDir * ((hCycle.w - 0.5) * 0.48);
        float pushPx = pushFactor * pushFactor * min(feather * 0.26, cell * 0.22);
        particlePosRot += scatterDir * pushPx;
    }

    float pixelDist = length(qRot - particlePosRot);
    float baseRadius = mix(minRadius, maxRadius, fract(hBase.x * 3.17 + hCycle.w * 1.91));
    float radius = baseRadius * (0.84 + 0.16 * envelope) * (0.52 + 0.48 * waveMask);
    float aa = max(0.42 * dp, 0.50);
    float cov = smoothstep(radius + aa, max(radius - aa, 0.0), pixelDist);
    if (cov <= 0.002) {
        return float4(0.0);
    }

    // 对齐 Telegram SpoilerEffect 三档透明度层次（~0.30 / 0.60 / 0.94）
    float tierSel = fract(hBase.y * 5.71 + hCycle.x * 2.31);
    float tierLowMid = mix(0.30, 0.60, step(0.36, tierSel));
    float tierAlpha = mix(tierLowMid, 0.94, step(0.74, tierSel));
    float alpha = cov * tierAlpha * envelope * waveMask;

    float3 rgb;
    if (media > 0.35) {
        // TG 媒体剧透与整页后台遮罩：中深底色上叠近单色微光白粒；浅亮底色（如浅色整页后台）自动平滑过渡为同色系深色颗粒以保证清晰度
        float2 unrotPos = privacyRot(particlePosRot, rotC, -rotS);
        float2 sampleUv = clamp(unrotPos / max(uSize, float2(1.0)), float2(0.0), float2(1.0));
        float3 backdrop = samplePaletteBicubic(sampleUv);
        float backLuma = dot(backdrop, float3(0.2126, 0.7152, 0.0722));
        float3 lightGrain = mix(backdrop, float3(1.0), 0.84 + 0.10 * hCycle.w);
        float3 darkGrain = mix(uInk.rgb, backdrop * 0.38, 0.32);
        rgb = mix(lightGrain, darkGrain, smoothstep(0.62, 0.82, backLuma));
        alpha *= mix(0.88, 0.78, smoothstep(0.62, 0.82, backLuma));
    } else {
        // TG 文本剧透：严格与原文字同色系的单色颗粒
        rgb = uInk.rgb;
    }
    return float4(rgb * alpha, alpha);
}

float4 evalTgParticleLayer(
    float2 q,
    float cell,
    float dp,
    float minRadius,
    float maxRadius,
    float occupancy,
    float timeSec,
    float layerSeed,
    float media,
    float rotC,
    float rotS
) {
    float2 qRot = privacyRot(q, rotC, rotS);
    float2 waveRot = privacyRot(uWave.xy, rotC, rotS);
    float2 cellCoord = qRot / cell;
    float2 baseId = floor(cellCoord - float2(0.5));

    float4 acc = evalTgParticleCell(
        qRot, baseId, float2(0.0, 0.0), cell, dp, minRadius, maxRadius, occupancy, timeSec, layerSeed, media, rotC, rotS, waveRot
    );
    float4 c10 = evalTgParticleCell(
        qRot, baseId, float2(1.0, 0.0), cell, dp, minRadius, maxRadius, occupancy, timeSec, layerSeed, media, rotC, rotS, waveRot
    );
    acc = c10 + acc * (1.0 - c10.a);
    float4 c01 = evalTgParticleCell(
        qRot, baseId, float2(0.0, 1.0), cell, dp, minRadius, maxRadius, occupancy, timeSec, layerSeed, media, rotC, rotS, waveRot
    );
    acc = c01 + acc * (1.0 - c01.a);
    float4 c11 = evalTgParticleCell(
        qRot, baseId, float2(1.0, 1.0), cell, dp, minRadius, maxRadius, occupancy, timeSec, layerSeed, media, rotC, rotS, waveRot
    );
    acc = c11 + acc * (1.0 - c11.a);
    return acc;
}

half4 main(float2 fragCoord) {
    float timeSec = uParams.x;
    float dp = max(uParams.y, 1.0);
    float media = clamp(uParams.z, 0.0, 1.0);
    float cellScale = max(uParams.w, 1.0);
    float darkFlag = uDark != 0 ? 1.0 : 0.0;
    float2 safeSize = max(uSize, float2(1.0));
    float2 uv = clamp(fragCoord / safeSize, float2(0.0), float2(1.0));

    float ign1 = fract(52.9829189 * fract(dot(fragCoord, float2(0.06711056, 0.00583715))));
    float ign2 = fract(52.9829189 * fract(dot(fragCoord + float2(17.0, 31.0), float2(0.06711056, 0.00583715))));
    float dither = (ign1 - ign2) * (1.35 / 255.0);

    if (uStyle == 1) {
        float3 pal = samplePaletteBicubic(uv);
        float sheen = ((1.0 - uv.y) * 0.62 + (1.0 - uv.x) * 0.38 - 0.36) * mix(0.052, 0.034, darkFlag);
        float3 rgb = clamp(pal + float3(sheen + dither), float3(0.0), float3(1.0));
        float baseAlpha = mix(mix(0.93, 0.95, darkFlag), 0.995, media);
        float a = clamp(baseAlpha * uFrostedBase.w, 0.0, 1.0);
        return half4(float4(rgb * a, a));
    }

    // uStyle == 0: Telegram 剧透原版风格稀疏点云
    float backdropMask = 1.0;
    float2 q = fragCoord;
    if (uWave.z >= 0.0) {
        float2 relFrag = fragCoord - uWave.xy;
        float distFrag = length(relFrag);
        float feather = max(uWave.w, 1.0);
        if (distFrag < uWave.z - feather * 0.72) {
            return half4(0.0);
        }
        backdropMask = smoothstep(uWave.z - feather * 0.58, uWave.z + feather * 0.42, distFrag);
        float advMask = smoothstep(uWave.z - feather * 0.36, uWave.z + feather * 0.94, distFrag);
        float advPush = (1.0 - advMask) * (1.0 - advMask) * (feather * 0.40);
        q = fragCoord - (relFrag / max(distFrag, 1.0)) * advPush;
    }

    // 文本与行内控件无底框杂色（washAlpha = 0）；照片与高覆盖率媒体铺设无色带的极度模糊平滑色底
    float4 acc = float4(0.0);
    if (media > 0.02) {
        float3 mediaPal = clamp(samplePaletteBicubic(uv) + float3(dither), float3(0.0), float3(1.0));
        float washAlpha = clamp(0.985 * media * backdropMask, 0.0, 1.0);
        acc = float4(mediaPal * washAlpha, washAlpha);
    }

    float4 layer0 = evalTgParticleLayer(
        q, 4.7 * dp * cellScale, dp, 0.46 * dp, 0.65 * dp, 0.65, timeSec, 3.7, media, 1.0, 0.0
    );
    acc = layer0 + acc * (1.0 - layer0.a);

    float4 layer1 = evalTgParticleLayer(
        q, 6.9 * dp * cellScale, dp, 0.54 * dp, 0.74 * dp, 0.55, timeSec + 11.3, 19.3, media, 0.8290376, 0.5591929
    );
    acc = layer1 + acc * (1.0 - layer1.a);

    return half4(acc);
}
"""

/**
 * 着色器渲染封装：缓存 [MochiRuntimeShader] 与 `<= 16×16` 高斯预平滑纹理，每帧仅更新浮点 uniform。
 */
internal class PrivacyShaderRenderer {
    private val shader: MochiRuntimeShader? = if (supportsShaders) {
        runCatching { MochiRuntimeShader(PRIVACY_MASK_AGSL) }.getOrNull()
    } else {
        null
    }
    private val paletteTexture = PlatformPaletteTexture()
    private var runtimeBrush: RuntimeBrush? = null
    private var boundGeneration = -1

    fun canUse(scope: DrawScope): Boolean = shader != null &&
        MochiGraphics.shaders &&
        (usesGlsl || (!usesDirectGl && scope.canDrawRuntimeShader()))

    fun obtainPaletteBitmap(palette: PrivacyPalette): ImageBitmap? =
        paletteTexture.obtainImageBitmap(palette.cells, palette.cols, palette.rows, palette.generation)

    fun draw(
        scope: DrawScope,
        outline: Outline,
        style: MochiPrivacyStyle,
        palette: PrivacyPalette,
        theme: PrivacyThemeColors,
        timeSeconds: Float,
        dpPx: Float,
        cellScale: Float,
        waveCenter: Offset,
        waveRadius: Float,
        waveFeather: Float,
        frostedOpacity: Float = 1f,
    ): Boolean {
        val program = shader ?: return false
        if (!canUse(scope)) return false

        if (boundGeneration != palette.generation || runtimeBrush == null) {
            if (!paletteTexture.bind(program, palette.cells, palette.cols, palette.rows)) {
                return false
            }
            boundGeneration = palette.generation
            if (runtimeBrush == null) {
                runtimeBrush = RuntimeBrush(program)
            }
        }

        val w = scope.size.width
        val h = scope.size.height
        val styleCode = when (style) {
            MochiPrivacyStyle.Particles -> 0
            MochiPrivacyStyle.Frosted -> 1
            MochiPrivacyStyle.Redacted -> return false
        }
        program.setFloatUniform("uSize", w, h)
        program.setFloatUniform("uGrid", palette.cols.toFloat(), palette.rows.toFloat())
        program.setFloatUniform("uWave", waveCenter.x, waveCenter.y, waveRadius, waveFeather)
        program.setFloatUniform("uParams", timeSeconds, dpPx, palette.mediaRatio, cellScale)
        program.setFloatUniform(
            "uFrostedBase",
            theme.frostedBase.red,
            theme.frostedBase.green,
            theme.frostedBase.blue,
            frostedOpacity.coerceIn(0f, 1f),
        )
        program.setFloatUniform(
            "uInk",
            palette.particleInkColor.red,
            palette.particleInkColor.green,
            palette.particleInkColor.blue,
            1f,
        )
        program.setIntUniform("uStyle", styleCode)
        program.setIntUniform("uDark", if (theme.isDark) 1 else 0)

        val brush = runtimeBrush?.forBounds(scope, 0f, 0f, w, h) ?: return false
        scope.drawOutline(outline, brush = brush)
        return true
    }

    fun release() {
        runtimeBrush = null
        boundGeneration = -1
        paletteTexture.release()
    }
}

/**
 * 无着色器回退绘制器与三种样式各自的过渡裁剪辅助（零逐帧对象分配回退点云、平滑插值毛玻璃位图、涂抹单侧擦除）。
 */
internal class PrivacyFallbackPainter {
    private val clipOutlinePath = Path()
    private val layerPaint = Paint()
    private val fallbackTexture = PlatformPaletteTexture()

    // 三档透明度层（微弱 / 中等 / 清晰）预分配原生坐标数组，每帧最多 3 次底层批量绘制实现 0 GC
    private val faintCoords = FloatArray(MochiPrivacyDefaults.MaxFallbackParticles * 2)
    private val midCoords = FloatArray(MochiPrivacyDefaults.MaxFallbackParticles * 2)
    private val brightCoords = FloatArray(MochiPrivacyDefaults.MaxFallbackParticles * 2)

    /**
     * 点云过渡中间态（`0 < revealProgress < 1`）：仅在点按扩散圆内部绘制原内容并柔和羽化，未揭开区域保持 0 原文像素。
     */
    fun drawRadialRevealedContent(
        scope: DrawScope,
        outline: Outline,
        waveCenter: Offset,
        waveRadius: Float,
        waveFeather: Float,
        drawContent: () -> Unit,
    ) {
        val outerR = waveRadius + waveFeather * 0.22f
        if (outerR <= 0.5f) return
        val w = scope.size.width
        val h = scope.size.height
        val innerR = (waveRadius - waveFeather * 0.65f).coerceAtLeast(0f)
        val safeOuter = outerR.coerceAtLeast(1f)
        val stopInner = (innerR / safeOuter).coerceIn(0f, 0.99f)
        val maskBrush = Brush.radialGradient(
            0f to Color.Black,
            stopInner to Color.Black,
            1f to Color.Transparent,
            center = waveCenter,
            radius = safeOuter,
        )
        clipOutlinePath.reset()
        clipOutlinePath.addOutline(outline)
        scope.clipPath(clipOutlinePath) {
            scope.drawIntoCanvas { canvas ->
                layerPaint.alpha = 1f
                canvas.saveLayer(Rect(0f, 0f, w, h), layerPaint)
                drawContent()
                scope.drawRect(brush = maskBrush, blendMode = BlendMode.DstIn)
                canvas.restore()
            }
        }
    }

    /**
     * 在给定 [outline] 裁剪范围内以指定 [alpha] 绘制图层或原内容（供毛玻璃光学对焦过渡复用）。
     */
    fun drawClippedWithAlpha(scope: DrawScope, outline: Outline, alpha: Float, block: DrawScope.() -> Unit) {
        val clamped = alpha.coerceIn(0f, 1f)
        if (clamped <= 0.002f) return
        val w = scope.size.width
        val h = scope.size.height
        clipOutlinePath.reset()
        clipOutlinePath.addOutline(outline)
        scope.clipPath(clipOutlinePath) {
            if (clamped >= 0.998f) {
                block()
            } else {
                drawIntoCanvas { canvas ->
                    layerPaint.alpha = clamped
                    canvas.saveLayer(Rect(0f, 0f, w, h), layerPaint)
                    layerPaint.alpha = 1f
                    block()
                    canvas.restore()
                }
            }
        }
    }

    /**
     * [MochiPrivacyStyle.Redacted] 单侧擦除过渡：
     * 揭开时涂抹块从起始侧（LTR 从左向右、RTL 从右向左）像橡皮擦一样平滑抹开，遮回时反向推回覆盖；
     * 未抹开一侧的原内容像素完全擦除为 0 alpha。
     */
    fun drawRedactedSideWipe(
        scope: DrawScope,
        outline: Outline,
        color: Color,
        reveal: Float,
        wipeFeather: Float,
        isRtl: Boolean,
        drawContent: () -> Unit,
    ) {
        if (reveal <= 0.001f) {
            scope.drawOutline(outline, color = color)
            return
        }
        val w = scope.size.width
        val h = scope.size.height
        val feather = wipeFeather.coerceAtLeast(2f)

        if (!isRtl) {
            val frontX = -feather * 0.5f + (w + feather) * reveal
            val contentSolidEnd = frontX - feather * 0.50f
            val contentZeroAt = frontX + feather * 0.36f
            if (contentZeroAt > 0.5f) {
                if (contentSolidEnd >= w) {
                    drawContent()
                } else {
                    val maskBrush = Brush.linearGradient(
                        0f to Color.Black,
                        1f to Color.Transparent,
                        start = Offset(contentSolidEnd, 0f),
                        end = Offset(max(contentZeroAt, contentSolidEnd + 1f), 0f),
                    )
                    scope.drawIntoCanvas { canvas ->
                        layerPaint.alpha = 1f
                        canvas.saveLayer(Rect(0f, 0f, w, h), layerPaint)
                        drawContent()
                        scope.drawRect(brush = maskBrush, blendMode = BlendMode.DstIn)
                        canvas.restore()
                    }
                }
            }

            val redactedZeroAt = frontX - feather * 0.45f
            val redactedSolidStart = frontX + feather * 0.45f
            if (redactedZeroAt < w - 0.5f) {
                if (redactedSolidStart <= 0f) {
                    scope.drawOutline(outline, color = color)
                } else {
                    val coverBrush = Brush.linearGradient(
                        0f to Color.Transparent,
                        1f to Color.Black,
                        start = Offset(redactedZeroAt, 0f),
                        end = Offset(max(redactedSolidStart, redactedZeroAt + 1f), 0f),
                    )
                    scope.drawIntoCanvas { canvas ->
                        layerPaint.alpha = 1f
                        canvas.saveLayer(Rect(0f, 0f, w, h), layerPaint)
                        scope.drawOutline(outline, color = color)
                        scope.drawRect(brush = coverBrush, blendMode = BlendMode.DstIn)
                        canvas.restore()
                    }
                }
            }
        } else {
            val frontX = w + feather * 0.5f - (w + feather) * reveal
            val contentZeroAt = frontX - feather * 0.36f
            val contentSolidStart = frontX + feather * 0.50f
            if (contentZeroAt < w - 0.5f) {
                if (contentSolidStart <= 0f) {
                    drawContent()
                } else {
                    val maskBrush = Brush.linearGradient(
                        0f to Color.Transparent,
                        1f to Color.Black,
                        start = Offset(contentZeroAt, 0f),
                        end = Offset(max(contentSolidStart, contentZeroAt + 1f), 0f),
                    )
                    scope.drawIntoCanvas { canvas ->
                        layerPaint.alpha = 1f
                        canvas.saveLayer(Rect(0f, 0f, w, h), layerPaint)
                        drawContent()
                        scope.drawRect(brush = maskBrush, blendMode = BlendMode.DstIn)
                        canvas.restore()
                    }
                }
            }

            val redactedSolidEnd = frontX - feather * 0.45f
            val redactedZeroAt = frontX + feather * 0.45f
            if (redactedZeroAt > 0.5f) {
                if (redactedSolidEnd >= w) {
                    scope.drawOutline(outline, color = color)
                } else {
                    val coverBrush = Brush.linearGradient(
                        0f to Color.Black,
                        1f to Color.Transparent,
                        start = Offset(redactedSolidEnd, 0f),
                        end = Offset(max(redactedZeroAt, redactedSolidEnd + 1f), 0f),
                    )
                    scope.drawIntoCanvas { canvas ->
                        layerPaint.alpha = 1f
                        canvas.saveLayer(Rect(0f, 0f, w, h), layerPaint)
                        scope.drawOutline(outline, color = color)
                        scope.drawRect(brush = coverBrush, blendMode = BlendMode.DstIn)
                        canvas.restore()
                    }
                }
            }
        }
    }

    fun drawFallbackMask(
        scope: DrawScope,
        outline: Outline,
        style: MochiPrivacyStyle,
        palette: PrivacyPalette,
        theme: PrivacyThemeColors,
        timeSeconds: Float,
        dpPx: Float,
        cellScale: Float,
        waveCenter: Offset,
        waveRadius: Float,
        waveFeather: Float,
        frostedOpacity: Float = 1f,
        sharedBitmap: ImageBitmap? = null,
    ) {
        if (style == MochiPrivacyStyle.Redacted) {
            scope.drawOutline(outline, color = theme.redacted)
            return
        }
        val bmp = sharedBitmap ?: fallbackTexture.obtainImageBitmap(
            palette.cells,
            palette.cols,
            palette.rows,
            palette.generation,
        )
        clipOutlinePath.reset()
        clipOutlinePath.addOutline(outline)
        scope.clipPath(clipOutlinePath) {
            when (style) {
                MochiPrivacyStyle.Particles -> drawFallbackParticles(
                    scope = this,
                    palette = palette,
                    backdropBitmap = bmp,
                    timeSeconds = timeSeconds,
                    dpPx = dpPx,
                    cellScale = cellScale,
                    waveCenter = waveCenter,
                    waveRadius = waveRadius,
                    waveFeather = waveFeather,
                )

                MochiPrivacyStyle.Frosted -> drawFallbackFrosted(
                    scope = this,
                    palette = palette,
                    theme = theme,
                    frostedBitmap = bmp,
                    opacity = frostedOpacity,
                )

                MochiPrivacyStyle.Redacted -> Unit
            }
        }
    }

    private fun drawFallbackFrosted(
        scope: DrawScope,
        palette: PrivacyPalette,
        theme: PrivacyThemeColors,
        frostedBitmap: ImageBitmap?,
        opacity: Float,
    ) {
        val w = scope.size.width
        val h = scope.size.height
        val baseAlpha = lerpScalar(if (theme.isDark) 0.95f else 0.93f, 0.995f, palette.mediaRatio)
        val a = (baseAlpha * opacity).coerceIn(0f, 1f)
        if (a <= 0.002f) return
        if (frostedBitmap != null) {
            scope.drawImage(
                image = frostedBitmap,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(frostedBitmap.width, frostedBitmap.height),
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
                alpha = a,
                filterQuality = FilterQuality.High,
            )
            // 叠加柔和顶边高光渐变，消除平坦贴图感
            scope.drawRect(
                brush = Brush.linearGradient(
                    0f to Color.White.copy(alpha = (if (theme.isDark) 0.04f else 0.07f) * opacity),
                    1f to Color.Transparent,
                    start = Offset.Zero,
                    end = Offset(w * 0.6f, h),
                ),
            )
        } else {
            scope.drawRect(color = theme.frostedBase.copy(alpha = a))
        }
    }

    private fun drawFallbackParticles(
        scope: DrawScope,
        palette: PrivacyPalette,
        backdropBitmap: ImageBitmap?,
        timeSeconds: Float,
        dpPx: Float,
        cellScale: Float,
        waveCenter: Offset,
        waveRadius: Float,
        waveFeather: Float,
    ) {
        val w = scope.size.width
        val h = scope.size.height
        if (w < 1f || h < 1f) return
        val media = palette.mediaRatio

        // 仅高覆盖率媒体（图片）铺设平滑模糊色底；文本与行内控件保持 0 底色，仅绘制同色系单色颗粒
        if (media > 0.04f && backdropBitmap != null) {
            val washAlpha = (0.98f * media).coerceIn(0f, 1f)
            if (waveRadius < 0f) {
                scope.drawImage(
                    image = backdropBitmap,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(backdropBitmap.width, backdropBitmap.height),
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
                    alpha = washAlpha,
                    filterQuality = FilterQuality.High,
                )
            } else {
                val outerR = (waveRadius + waveFeather * 0.42f).coerceAtLeast(1f)
                val innerR = (waveRadius - waveFeather * 0.58f).coerceAtLeast(0f)
                val stopInner = (innerR / outerR).coerceIn(0f, 0.99f)
                val punchBrush = Brush.radialGradient(
                    0f to Color.Black,
                    stopInner to Color.Black,
                    1f to Color.Transparent,
                    center = waveCenter,
                    radius = outerR,
                )
                scope.drawIntoCanvas { canvas ->
                    layerPaint.alpha = 1f
                    canvas.saveLayer(Rect(0f, 0f, w, h), layerPaint)
                    scope.drawImage(
                        image = backdropBitmap,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(backdropBitmap.width, backdropBitmap.height),
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
                        alpha = washAlpha,
                        filterQuality = FilterQuality.High,
                    )
                    scope.drawCircle(brush = punchBrush, radius = outerR, center = waveCenter, blendMode = BlendMode.DstOut)
                    canvas.restore()
                }
            }
        }

        val areaDp2 = (w / dpPx) * (h / dpPx)
        val targetCount = (areaDp2 / (38f * cellScale * cellScale)).roundToInt().coerceIn(18, MochiPrivacyDefaults.MaxFallbackParticles)

        var faintCount = 0
        var midCount = 0
        var brightCount = 0

        val aspectCols = max(1, sqrt(targetCount.toFloat() * (w / h.coerceAtLeast(1f))).roundToInt())
        val aspectRows = max(1, (targetCount + aspectCols - 1) / aspectCols)
        val stepX = w / aspectCols
        val stepY = h / aspectRows

        var idx = 0
        for (ry in 0 until aspectRows) {
            for (rx in 0 until aspectCols) {
                if (idx >= targetCount) break
                val baseSeed = hashInt(idx * 747796405 + -1403630843)
                val hb1 = ((baseSeed ushr 8) and 0xFF) / 255f
                val hb2 = ((baseSeed ushr 16) and 0xFF) / 255f
                val hb3 = ((baseSeed ushr 24) and 0xFF) / 255f

                val lifeDur = 1.65f + hb3 * 1.15f
                val lifeClock = (timeSeconds + hb1 * lifeDur * 3.1f + hb2 * 1.9f) / lifeDur
                val cycle = floor(lifeClock).toInt()
                val lifeFrac = lifeClock - cycle
                val envelope = smoothstep(0f, 0.26f, lifeFrac) * (1f - smoothstep(0.66f, 1f, lifeFrac))
                if (envelope > 0.04f) {
                    val cycSeed = hashInt(baseSeed xor (cycle * 1597334677))
                    val hc1 = ((cycSeed ushr 8) and 0xFF) / 255f
                    val hc2 = ((cycSeed ushr 16) and 0xFF) / 255f
                    val hc3 = ((cycSeed ushr 24) and 0xFF) / 255f
                    val angle = hc3 * 6.2831853f
                    val drift = (4.5f + 4.5f * hb2) * dpPx * (lifeFrac - 0.35f)

                    var px = ((rx + 0.14f + hc1 * 0.72f) * stepX + cos(angle) * drift).coerceIn(0.5f, w - 0.5f)
                    var py = ((ry + 0.14f + hc2 * 0.72f) * stepY + sin(angle) * drift).coerceIn(0.5f, h - 0.5f)

                    var waveMask = 1f
                    if (waveRadius >= 0f) {
                        val dx = px - waveCenter.x
                        val dy = py - waveCenter.y
                        val dist = hypot(dx, dy)
                        waveMask = smoothstep(waveRadius - waveFeather * 0.28f, waveRadius + waveFeather * 0.88f, dist)
                        if (waveMask < 0.99f && waveMask > 0.02f) {
                            val d = dist.coerceAtLeast(1f)
                            val push = (1f - waveMask) * (1f - waveMask) * waveFeather * 0.52f
                            px += (dx / d) * push
                            py += (dy / d) * push
                        }
                    }

                    val strength = envelope * waveMask * (0.42f + 0.58f * hb1)
                    if (strength >= 0.58f) {
                        brightCoords[brightCount * 2] = px
                        brightCoords[brightCount * 2 + 1] = py
                        brightCount++
                    } else if (strength >= 0.26f) {
                        midCoords[midCount * 2] = px
                        midCoords[midCount * 2 + 1] = py
                        midCount++
                    } else if (strength >= 0.07f) {
                        faintCoords[faintCount * 2] = px
                        faintCoords[faintCount * 2 + 1] = py
                        faintCount++
                    }
                }
                idx++
            }
        }

        val baseDotColor = if (media > 0.35f) Color.White else palette.particleInkColor
        val rgbBits = baseDotColor.toArgb() and 0x00FFFFFF
        val smallDiameter = (1.08f * dpPx).coerceAtLeast(1.1f)
        val mediumDiameter = (1.34f * dpPx).coerceAtLeast(1.4f)

        if (faintCount > 0) {
            scope.drawRawPointsBatch(faintCoords, faintCount, smallDiameter, (0x4A shl 24) or rgbBits)
        }
        if (midCount > 0) {
            scope.drawRawPointsBatch(midCoords, midCount, smallDiameter, (0x94 shl 24) or rgbBits)
        }
        if (brightCount > 0) {
            val brightAlpha = if (media > 0.35f) 0xDC else 0xEC
            scope.drawRawPointsBatch(brightCoords, brightCount, mediumDiameter, (brightAlpha shl 24) or rgbBits)
        }
    }

    fun release() {
        fallbackTexture.release()
    }
}

private fun lerpScalar(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun hashInt(x: Int): Int {
    var h = x
    h = h xor (h ushr 16)
    h *= -2048144789
    h = h xor (h ushr 13)
    h *= -1028477387
    h = h xor (h ushr 16)
    return h
}
