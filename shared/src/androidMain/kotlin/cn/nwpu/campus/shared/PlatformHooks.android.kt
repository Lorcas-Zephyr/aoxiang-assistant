package cn.nwpu.campus.shared

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Path
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.annotation.RequiresApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalView
import cn.nwpu.campus.shared.ui.drawGeometricMetaballFallback
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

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

actual fun platformSupportsGlassBlur(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

actual fun platformSupportsLiquidGlass(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

actual class MochiGlassBackdrop {
    internal val contentNode: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        RenderNode("MochiGlassBackdrop")
    } else null

    internal var windowTopLeft: Offset = Offset.Zero
    internal var widthPx: Int = 0
    internal var heightPx: Int = 0
    internal var hasContent: Boolean = false
    internal var isRecording: Boolean = false
    internal var scrollTick by mutableIntStateOf(0)

    actual fun notifyContentMoved() {
        scrollTick++
    }
}

@Composable
actual fun rememberMochiGlassBackdrop(): MochiGlassBackdrop = remember { MochiGlassBackdrop() }

actual fun Modifier.mochiGlassBackdropSource(
    backdrop: MochiGlassBackdrop,
    enabled: Boolean,
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return this
    return this
        .onGloballyPositioned { coords ->
            if (enabled) backdrop.windowTopLeft = coords.positionInWindow()
        }
        .drawWithContent {
            if (!enabled) {
                backdrop.hasContent = false
                drawContent()
                return@drawWithContent
            }
            val nativeCanvas = drawContext.canvas.nativeCanvas
            val node = backdrop.contentNode as? RenderNode
            if (node == null || !nativeCanvas.isHardwareAccelerated) {
                backdrop.hasContent = false
                drawContent()
                return@drawWithContent
            }
            val w = size.width.roundToInt().coerceAtLeast(1)
            val h = size.height.roundToInt().coerceAtLeast(1)
            node.setPosition(0, 0, w, h)
            val prevCanvas = drawContext.canvas
            backdrop.isRecording = true
            val rec = node.beginRecording(w, h)
            try {
                drawContext.canvas = Canvas(rec)
                drawContent()
            } finally {
                drawContext.canvas = prevCanvas
                node.endRecording()
                backdrop.isRecording = false
            }
            backdrop.widthPx = w
            backdrop.heightPx = h
            backdrop.hasContent = true
            nativeCanvas.drawRenderNode(node)
        }
}

actual class MochiGlassSurfaceHandle {
    internal val glassNode: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        RenderNode("MochiGlassSurface")
    } else null
    internal val shader: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        RuntimeShader(MOCHI_LIQUID_GLASS_AGSL)
    } else null
    internal val clipPath: Path = Path()
    internal val scratchRectF: RectF = RectF()
}

@Composable
actual fun rememberMochiGlassSurfaceHandle(): MochiGlassSurfaceHandle = remember { MochiGlassSurfaceHandle() }

/**
 * Hardware AGSL optical liquid-glass & frosted-glass shader (Android 13+ / API 33+).
 * Ported from Mochi / iOS 26 Liquid Glass optics:
 * - Single rounded rects and polynomial-smin liquid metaball unions with SDF gradient correction in the neck.
 * - Spherical inner convex bevel refraction + 1.5dp outer rim optical refraction + subtle RGB chromatic dispersion.
 * - Authentic Mochi FaceRegular / FaceThick / FaceFrosted / ClearLens vibrant color matrices (no muddy washout).
 * - Razor-thin 1.0dp `@2` micro-specular rim with oval-blended normals & HighlightRegular/HighlightClear matrices
 *   (and 0.65dp etched hairline in Frosted mode) — zero thick chalky white border!
 * - Interleaved gradient noise (IGN) dithering to eliminate 8-bit OLED banding.
 */
private const val MOCHI_LIQUID_GLASS_AGSL = """
uniform shader content;
uniform float2 uCenterA;
uniform float2 uHalfA;
uniform float uRadiusA;
uniform float2 uCenterB;
uniform float2 uHalfB;
uniform float uRadiusB;
uniform float uK;
uniform float uSingleShape;
uniform float uStyle; // 0 = Frosted, 1 = LiquidRegular, 2 = LiquidThick, 3 = LiquidClearLens
uniform float uDensity;
uniform float uRefract;
uniform float uBevelWidth;
uniform float uDispersion;
uniform float uSaturation;
uniform float uRimAlpha;
uniform float uPressGlow;
uniform float uIsDark;
uniform float2 uTexSize;
uniform float4 uTintColor;
uniform float uAlpha;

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

float shapeD(float2 p) {
    float da = sdRoundRect(p, uCenterA, uHalfA, uRadiusA);
    if (uSingleShape > 0.5) return da;
    float db = sdRoundRect(p, uCenterB, uHalfB, uRadiusB);
    return smin(da, db, uK);
}

float2 shapeNormal(float2 p, out float d) {
    d = shapeD(p);
    float eps = max(0.75, 0.5 * uDensity);
    float2 g = float2(
        shapeD(p + float2(eps, 0.0)) - shapeD(p - float2(eps, 0.0)),
        shapeD(p + float2(0.0, eps)) - shapeD(p - float2(0.0, eps))
    );
    float gLen = length(g);
    float2 n = gLen > 1e-4 ? g / gLen : float2(0.0, -1.0);
    // Correct squashed SDF gradient inside liquid metaball fusion necks so the 1dp specular rim stays razor-thin.
    if (uSingleShape < 0.5 && uK > 0.01) {
        d /= clamp(gLen / (2.0 * eps), 0.35, 1.0);
    }
    return n;
}

float3 sampleClamped(float2 uv) {
    float2 p = clamp(uv, float2(1.0), max(float2(1.0), uTexSize - float2(1.0)));
    float4 c = float4(content.eval(p));
    return c.a > 1e-4 ? c.rgb / c.a : c.rgb;
}

float3 saturateRgb(float3 c, float s) {
    float luma = dot(c, float3(0.2126, 0.7152, 0.0722));
    return mix(float3(luma), c, s);
}

half4 main(float2 fc) {
    float d;
    float2 n = shapeNormal(fc, d);
    float mask = clamp(0.5 - d, 0.0, 1.0);
    if (mask <= 0.001) return half4(0.0);

    float dens = max(uDensity, 0.5);
    float X = -d / dens; // inward distance in dp
    float distInPx = max(-d, 0.0);

    float3 refracted;
    if (uStyle >= 0.5) {
        float bw = max(uBevelWidth, 1.0);
        float t = clamp(distInPx / bw, 0.0, 1.0);
        float bevel = 1.0 - sqrt(max(0.0, (2.0 - t) * t));
        float dispMag = uRefract * bevel;
        float2 disp = -n * dispMag;

        if (uDispersion > 0.001 && dispMag > 0.25) {
            float rC = sampleClamped(fc + disp * (1.0 + uDispersion)).r;
            float gC = sampleClamped(fc + disp).g;
            float bC = sampleClamped(fc + disp * (1.0 - uDispersion)).b;
            refracted = float3(rC, gC, bC);
        } else {
            refracted = sampleClamped(fc + disp);
        }

        // Authentic Mochi outer-lip optical refraction in the outermost 1.5dp rim
        if (X < 1.5 && uRefract > 0.5) {
            float outerT = clamp(1.0 - X / 1.5, 0.0, 1.0);
            float3 outerCol = sampleClamped(fc + n * (uRefract * 0.45 * outerT));
            refracted = mix(refracted, outerCol, outerT * 0.42);
        }
    } else {
        refracted = sampleClamped(fc);
    }

    // Crystal-clear optical face response per style & dark/light mode (minimizes milky white haze)
    float3 body;
    if (uStyle < 0.5) {
        // Frosted: sleek translucent frost without milky grey/white veil
        float3 c = clamp(refracted, 0.0, 1.0);
        if (uIsDark > 0.5) {
            c = c / (1.0 + 0.16 * c);
            body = saturateRgb(c, 1.45) * 0.78 + 0.045;
        } else {
            body = saturateRgb(c, 1.45) * 0.74 + 0.25;
        }
        body = clamp(body, 0.0, 1.0);
    } else if (uStyle < 1.5) {
        // Liquid Regular: ultra-clear smoked/crystal glass for floating bars & pills
        if (uIsDark > 0.5) {
            body = saturateRgb(refracted, 1.34) * 0.90 + 0.042;
        } else {
            body = saturateRgb(refracted, 1.32) * 0.76 + 0.22;
        }
        body = clamp(body, 0.0, 1.0);
    } else if (uStyle < 2.5) {
        // Liquid Thick: clear translucent glass for menus, dialogs, and bottom sheets
        if (uIsDark > 0.5) {
            body = saturateRgb(refracted, 1.36) * 0.66 + 0.062;
        } else {
            body = saturateRgb(refracted, 1.40) * 0.58 + 0.40;
        }
        body = clamp(body, 0.0, 1.0);
    } else {
        // Liquid Clear Lens: crystal-clear optical droplet lens
        body = clamp(saturateRgb(refracted, uSaturation) + (uIsDark > 0.5 ? 0.02 : 0.03), 0.0, 1.0);
    }

    // Harmonize subtly with theme tint color
    if (uTintColor.a > 0.001) {
        body = mix(body, uTintColor.rgb, uTintColor.a);
    }

    // Tactile press vibrancy lift (Mochi applyLiquidPress matrix)
    if (uPressGlow > 0.001) {
        float3 pv = clamp(
            float3(
                dot(body, float3(1.1575, -0.1431, -0.0144)),
                dot(body, float3(-0.0425, 1.0570, -0.0145)),
                dot(body, float3(-0.0426, -0.1430, 1.1856))
            ) + 0.05,
            0.0,
            1.0
        );
        body = mix(body, pv, clamp(uPressGlow * 0.65, 0.0, 0.75));
    }

    // Rim highlight:
    // - Frosted: Mochi applyFrostedHairline (razor-thin 0.65dp etched inner stroke)
    // - Liquid: Mochi / iOS 26 @2 micro-specular 1.0dp crystal lip + oval-blended normal + HighlightRegular/HighlightClear matrix
    if (uRimAlpha > 0.001) {
        if (uStyle < 0.5) {
            if (X < 3.0) {
                float strokePt = max(0.65, 1.0 / dens);
                float fwPt = max((abs(n.x) + abs(n.y)) / dens, 1e-4);
                float aaInner = clamp((strokePt - X) / fwPt + 0.5, 0.0, 1.0);
                if (aaInner > 1e-4) {
                    float topFactor = clamp(0.5 - 0.5 * n.y, 0.0, 1.0);
                    float rimA = aaInner * (uIsDark > 0.5 ? mix(0.06, 0.15, topFactor) : mix(0.18, 0.45, topFactor)) * uRimAlpha;
                    body = mix(body, float3(1.0), rimA);
                }
            }
        } else if (X < 9.0) {
            float2 nh = n;
            if (uSingleShape > 0.5 && uStyle < 2.5) {
                float2 pRel = fc - uCenterB;
                float2 ov = float2(pRel.x, uHalfB.x * pRel.y / max(uHalfB.y, 1.0));
                float ov2 = dot(ov, ov);
                if (ov2 > 1e-4) {
                    nh = normalize(mix(n, ov * inversesqrt(ov2), 0.5));
                }
            }
            float fwX = max((abs(nh.x) + abs(nh.y)) / dens, 1e-4);
            float cY = nh.y;
            float aa = clamp(X / fwX + 0.5, 0.0, 1.0);
            float s1 = clamp(X, 0.0, 1.0);
            float s8 = clamp(X / 8.0, 0.0, 1.0);
            float pk = aa * ((s1 < 1.0 ? 0.25 : 0.0) + 0.75 * (1.0 - s1)) * clamp((1.0 - X) / fwX + 0.5, 0.0, 1.0);
            float pd = aa * (1.0 - s8) * clamp((8.0 - X) / fwX + 0.5, 0.0, 1.0);
            float K = pk * clamp((cY - 0.13049) / 0.86951, 0.0, 1.0);
            float F = pk * clamp((-cY - 0.13049) / 0.86951, 0.0, 1.0);
            float DK = pd * clamp((cY - 0.59326) / 0.40674, 0.0, 1.0);
            float DF = pd * clamp((-cY - 0.59326) / 0.40674, 0.0, 1.0);
            float H = (K + F + DK / (1.0 + 11.336 * (1.0 - DK)) + DF / (1.0 + 11.336 * (1.0 - DF))) * uRimAlpha;
            if (H > 1e-4) {
                float3 hlCol;
                if (uStyle > 2.5) {
                    // Mochi HighlightClear matrix
                    hlCol = 1.0864 * float3(
                        dot(body, float3(1.3193, -0.047791, -0.0046997)) + 0.19995,
                        dot(body, float3(-0.014198, 1.2852, -0.0047989)) + 0.19995,
                        dot(body, float3(-0.014198, -0.047607, 1.3281)) + 0.19995
                    );
                } else {
                    // Mochi HighlightRegular matrix
                    hlCol = 1.0864 * float3(
                        dot(body, float3(1.1201, -0.18945, -0.018997)) + 0.14709,
                        dot(body, float3(-0.056305, 0.9873, -0.019104)) + 0.14709,
                        dot(body, float3(-0.056305, -0.18933, 1.1572)) + 0.14709
                    );
                }
                body = mix(body, clamp(hlCol, 0.0, 1.0), clamp(H, 0.0, 1.0));
            }
            // Ultra-crisp 0.6dp shadow-side contour in light mode for crisp separation over white cards
            if (uIsDark < 0.5 && X < 1.5) {
                float strokePt = max(0.60, 1.0 / dens);
                float outerEdge = clamp((strokePt - X) / fwX + 0.5, 0.0, 1.0) * aa;
                float sideShadow = clamp(0.5 + 0.5 * nh.y, 0.0, 1.0);
                body = mix(body, float3(0.08, 0.12, 0.22), outerEdge * (0.04 + 0.05 * sideShadow) * uRimAlpha);
            }
        }
    }

    // Interleaved gradient noise (IGN) dither to eliminate 8-bit OLED banding
    float ign = fract(52.9829189 * fract(dot(fc, float2(0.06711056, 0.00583715)))) - 0.5;
    float outA = mask * clamp(uAlpha, 0.0, 1.0);
    float3 finalRgb = clamp(body + ign / 255.0, 0.0, 1.0) * outA;
    return half4(half3(finalRgb), half(outA));
}
"""

private const val MOCHI_TOP_PROGRESSIVE_OCTAVE_AGSL = """
uniform shader content;
uniform float uStartY;
uniform float uEndY;
uniform float uSat;

half4 main(float2 fc) {
    float t = clamp((uStartY - fc.y) / max(uStartY - uEndY, 1.0), 0.0, 1.0);
    float a = t * t * (3.0 - 2.0 * t);
    if (a <= 0.001) return half4(0.0);
    half4 c = content.eval(fc);
    float ca = float(c.a);
    float3 rgb = ca > 1e-4 ? float3(c.rgb) / ca : float3(c.rgb);
    float luma = dot(rgb, float3(0.2126, 0.7152, 0.0722));
    rgb = clamp(mix(float3(luma), rgb, uSat), 0.0, 1.0);
    float outA = ca * a;
    return half4(half3(rgb * outA), half(outA));
}
"""

private class AndroidTopProgressiveBlurHolder {
    val fullNode: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) RenderNode("MochiTopFull") else null
    val octNode1: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) RenderNode("MochiTopOct1") else null
    val octNode2: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) RenderNode("MochiTopOct2") else null
    val octNode3: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) RenderNode("MochiTopOct3") else null
    val shader1: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) RuntimeShader(MOCHI_TOP_PROGRESSIVE_OCTAVE_AGSL) else null
    val shader2: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) RuntimeShader(MOCHI_TOP_PROGRESSIVE_OCTAVE_AGSL) else null
    val shader3: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) RuntimeShader(MOCHI_TOP_PROGRESSIVE_OCTAVE_AGSL) else null
}

actual fun Modifier.mochiProgressiveTopEdgeBlur(
    bandHeightPx: () -> Float,
    scrimColor: Color,
    isDark: Boolean,
    enabled: Boolean,
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return this
    return composed {
        val holder = remember { AndroidTopProgressiveBlurHolder() }
        this.drawWithContent {
            if (!enabled) {
                drawContent()
                return@drawWithContent
            }
            val bandBottom = bandHeightPx().coerceIn(0f, size.height)
            val nativeCanvas = drawContext.canvas.nativeCanvas
            val fullNode = holder.fullNode as? RenderNode
            if (bandBottom <= 1f || fullNode == null || !nativeCanvas.isHardwareAccelerated) {
                drawContent()
                return@drawWithContent
            }

            val w = size.width.roundToInt().coerceAtLeast(1)
            val h = size.height.roundToInt().coerceAtLeast(1)
            fullNode.setPosition(0, 0, w, h)
            val prevCanvas = drawContext.canvas
            val fullRec = fullNode.beginRecording(w, h)
            try {
                drawContext.canvas = Canvas(fullRec)
                drawContent()
            } finally {
                drawContext.canvas = prevCanvas
                fullNode.endRecording()
            }

            // 1. Draw the full crisp scrollable content underneath.
            nativeCanvas.drawRenderNode(fullNode)

            val capH = min(h, ceil(bandBottom + 24f * density).toInt()).coerceAtLeast(2)
            val bgArgb = scrimColor.toArgb()

            // 2. Composite progressive multi-octave hardware blur over [0 .. bandBottom] using downsampled octaves (~8x less GPU fill-rate).
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                fun drawOctave(
                    node: RenderNode?,
                    shader: RuntimeShader?,
                    sigmaDp: Float,
                    startFrac: Float,
                    endFrac: Float,
                    sat: Float,
                    scale: Float,
                ) {
                    if (node == null || shader == null) return
                    val octW = max(2, (w * scale).roundToInt())
                    val octH = max(2, (capH * scale).roundToInt())
                    node.setPosition(0, 0, octW, octH)
                    val rec = node.beginRecording(octW, octH)
                    try {
                        rec.drawColor(bgArgb)
                        rec.scale(scale, scale)
                        rec.drawRenderNode(fullNode)
                    } finally {
                        node.endRecording()
                    }
                    shader.setFloatUniform("uStartY", bandBottom * startFrac * scale)
                    shader.setFloatUniform("uEndY", bandBottom * endFrac * scale)
                    shader.setFloatUniform("uSat", sat)
                    val sigmaPx = (sigmaDp * density * scale).coerceIn(0.5f, 90f)
                    val blurEff = RenderEffect.createBlurEffect(sigmaPx, sigmaPx, Shader.TileMode.CLAMP)
                    val maskEff = RenderEffect.createRuntimeShaderEffect(shader, "content")
                    node.setRenderEffect(RenderEffect.createChainEffect(maskEff, blurEff))
                    nativeCanvas.save()
                    nativeCanvas.scale(1f / scale, 1f / scale)
                    nativeCanvas.drawRenderNode(node)
                    nativeCanvas.restore()
                }

                nativeCanvas.save()
                nativeCanvas.clipRect(0f, 0f, size.width, bandBottom)
                drawOctave(holder.octNode1 as? RenderNode, holder.shader1 as? RuntimeShader, 4.5f, 1.00f, 0.62f, 1.06f, 0.50f)
                drawOctave(holder.octNode2 as? RenderNode, holder.shader2 as? RuntimeShader, 11.5f, 0.88f, 0.36f, 1.12f, 0.375f)
                drawOctave(holder.octNode3 as? RenderNode, holder.shader3 as? RuntimeShader, 22.0f, 0.66f, 0.04f, 1.18f, 0.25f)
                nativeCanvas.restore()
            } else {
                // Android 12 (API 31-32): feathered hardware RenderEffect blur
                val oct1 = holder.octNode1 as? RenderNode
                if (oct1 != null) {
                    oct1.setPosition(0, 0, w, capH)
                    val rec = oct1.beginRecording(w, capH)
                    try {
                        rec.drawColor(bgArgb)
                        rec.drawRenderNode(fullNode)
                    } finally {
                        oct1.endRecording()
                    }
                    val sigmaPx = (16f * density).coerceIn(1f, 80f)
                    oct1.setRenderEffect(RenderEffect.createBlurEffect(sigmaPx, sigmaPx, Shader.TileMode.CLAMP))
                    val layerSave = nativeCanvas.saveLayer(0f, 0f, size.width, bandBottom, null)
                    nativeCanvas.drawRenderNode(oct1)
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.White,
                            0.55f to Color.White,
                            0.85f to Color.White.copy(alpha = 0.35f),
                            1.0f to Color.Transparent,
                            startY = 0f,
                            endY = bandBottom,
                        ),
                        topLeft = Offset.Zero,
                        size = Size(size.width, bandBottom),
                        blendMode = BlendMode.DstIn,
                    )
                    nativeCanvas.restoreToCount(layerSave)
                }
            }

            // 3. Silky smooth top-down theme gradient scrim for crisp title & status bar contrast.
            drawRect(
                brush = Brush.verticalGradient(
                    0.00f to scrimColor.copy(alpha = if (isDark) 0.82f else 0.84f),
                    0.42f to scrimColor.copy(alpha = if (isDark) 0.60f else 0.62f),
                    0.72f to scrimColor.copy(alpha = if (isDark) 0.24f else 0.26f),
                    0.90f to scrimColor.copy(alpha = 0.05f),
                    1.00f to Color.Transparent,
                    startY = 0f,
                    endY = bandBottom,
                ),
                topLeft = Offset.Zero,
                size = Size(size.width, bandBottom),
            )
        }
    }
}

@RequiresApi(Build.VERSION_CODES.S)
private fun createVibrancyColorEffect(saturation: Float): RenderEffect {
    val cm = ColorMatrix().apply { setSaturation(saturation) }
    return RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(cm))
}

actual fun DrawScope.drawPlatformGlassShape(
    backdrop: MochiGlassBackdrop?,
    handle: MochiGlassSurfaceHandle,
    material: MochiGlassMaterial,
    variant: MochiGlassVariant,
    surfaceWindowTopLeft: Offset,
    rectA: Rect,
    radiusA: Float,
    rectB: Rect,
    radiusB: Float,
    fusePx: Float,
    tintColor: Color,
    fallbackBackdropColor: Color,
    blurRadiusDp: Float,
    refractStrengthDp: Float,
    bevelWidthDp: Float,
    dispersion: Float,
    saturation: Float,
    rimAlpha: Float,
    pressGlow: Float,
    isDark: Boolean,
    shadowColor: Color,
    shadowAlpha: Float,
    alpha: Float,
): Boolean {
    if (material == MochiGlassMaterial.Default || backdrop == null) return false
    val clampedAlpha = alpha.coerceIn(0f, 1f)
    if (clampedAlpha <= 0.005f) return false
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
    val nativeCanvas = drawContext.canvas.nativeCanvas
    val sourceNode = backdrop.contentNode as? RenderNode ?: return false
    val glassNode = handle.glassNode as? RenderNode ?: return false
    if (!backdrop.hasContent || backdrop.isRecording || !nativeCanvas.isHardwareAccelerated) return false

    // Subscribe to live scroll / content movement updates without creating a feedback loop.
    @Suppress("UNUSED_VARIABLE")
    val liveTick = backdrop.scrollTick

    val uLeft = min(rectA.left, rectB.left)
    val uTop = min(rectA.top, rectB.top)
    val uRight = max(rectA.right, rectB.right)
    val uBottom = max(rectA.bottom, rectB.bottom)
    if (uRight - uLeft < 1f || uBottom - uTop < 1f) return false

    // 1. Draw soft dual-layer drop shadow underneath the glass body first.
    if (shadowAlpha * clampedAlpha > 0.005f) {
        drawPlatformMetaball(
            rectA = rectA,
            radiusA = radiusA,
            rectB = rectB,
            radiusB = radiusB,
            fusePx = fusePx,
            colorA = Color.Transparent,
            colorB = Color.Transparent,
            shadowColor = shadowColor,
            shadowAlpha = shadowAlpha * clampedAlpha,
            merge = 1f,
        )
    }

    val isLiquid = material == MochiGlassMaterial.Liquid && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val styleCode = if (!isLiquid) {
        0f
    } else when (variant) {
        MochiGlassVariant.Regular -> 1f
        MochiGlassVariant.Thick -> 2f
        MochiGlassVariant.ClearLens -> 3f
    }
    val singleShape = fusePx <= 0.01f &&
        kotlin.math.abs(rectA.left - rectB.left) < 0.1f &&
        kotlin.math.abs(rectA.top - rectB.top) < 0.1f &&
        kotlin.math.abs(rectA.right - rectB.right) < 0.1f &&
        kotlin.math.abs(rectA.bottom - rectB.bottom) < 0.1f
    val blurPx = (blurRadiusDp * density).coerceIn(0f, 96f)
    val refractPx = if (isLiquid) (refractStrengthDp * density).coerceIn(0f, 72f) else 0f
    val bevelPx = (bevelWidthDp * density).coerceAtLeast(1f)
    val pad = ceil(max(blurPx, refractPx) + max(fusePx, 0f) + 6f * density).toInt().coerceAtMost(140)

    val originX = uLeft - pad
    val originY = uTop - pad
    val nodeW = ceil(uRight - uLeft + pad * 2f).toInt().coerceAtLeast(2)
    val nodeH = ceil(uBottom - uTop + pad * 2f).toInt().coerceAtLeast(2)

    val nodeWinX = surfaceWindowTopLeft.x + originX
    val nodeWinY = surfaceWindowTopLeft.y + originY

    // 2. Record the cropped live backdrop region into the reusable hardware RenderNode.
    glassNode.setPosition(0, 0, nodeW, nodeH)
    val gRec = glassNode.beginRecording(nodeW, nodeH)
    try {
        gRec.drawColor(fallbackBackdropColor.toArgb())
        gRec.translate(
            backdrop.windowTopLeft.x - nodeWinX,
            backdrop.windowTopLeft.y - nodeWinY,
        )
        gRec.drawRenderNode(sourceNode)
    } finally {
        glassNode.endRecording()
    }

    // 3. Apply hardware GPU RenderEffect chain (Blur -> AGSL Liquid/Frosted Shader on API 33+; Blur on API 31-32).
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = handle.shader as? RuntimeShader ?: return false
        val halfA = Offset(max(rectA.width * 0.5f, 0.5f), max(rectA.height * 0.5f, 0.5f))
        val halfB = Offset(max(rectB.width * 0.5f, 0.5f), max(rectB.height * 0.5f, 0.5f))
        shader.setFloatUniform("uCenterA", rectA.center.x - originX, rectA.center.y - originY)
        shader.setFloatUniform("uHalfA", halfA.x, halfA.y)
        shader.setFloatUniform("uRadiusA", max(radiusA, 0f))
        shader.setFloatUniform("uCenterB", rectB.center.x - originX, rectB.center.y - originY)
        shader.setFloatUniform("uHalfB", halfB.x, halfB.y)
        shader.setFloatUniform("uRadiusB", max(radiusB, 0f))
        shader.setFloatUniform("uK", max(fusePx, 0f))
        shader.setFloatUniform("uSingleShape", if (singleShape) 1f else 0f)
        shader.setFloatUniform("uStyle", styleCode)
        shader.setFloatUniform("uDensity", density)
        shader.setFloatUniform("uRefract", refractPx)
        shader.setFloatUniform("uBevelWidth", bevelPx)
        shader.setFloatUniform("uDispersion", if (isLiquid) dispersion.coerceIn(0f, 0.45f) else 0f)
        shader.setFloatUniform("uSaturation", saturation.coerceIn(0.8f, 1.8f))
        shader.setFloatUniform("uRimAlpha", rimAlpha.coerceIn(0f, 1.2f))
        shader.setFloatUniform("uPressGlow", pressGlow.coerceIn(0f, 1f))
        shader.setFloatUniform("uIsDark", if (isDark) 1f else 0f)
        shader.setFloatUniform("uTexSize", nodeW.toFloat(), nodeH.toFloat())
        shader.setFloatUniform("uTintColor", tintColor.red, tintColor.green, tintColor.blue, tintColor.alpha)
        shader.setFloatUniform("uAlpha", clampedAlpha)

        val shaderEffect = RenderEffect.createRuntimeShaderEffect(shader, "content")
        val finalEffect = if (blurPx >= 0.5f) {
            val blurEffect = RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
            RenderEffect.createChainEffect(shaderEffect, blurEffect)
        } else {
            shaderEffect
        }
        glassNode.setRenderEffect(finalEffect)

        nativeCanvas.save()
        nativeCanvas.translate(originX, originY)
        nativeCanvas.drawRenderNode(glassNode)
        nativeCanvas.restore()
    } else {
        // Android 12 (API 31-32): Hardware RenderEffect blur + vibrancy + clipped rounded rect fallback.
        val blurEffect = if (blurPx >= 0.5f) {
            RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
        } else null
        val satEffect = createVibrancyColorEffect(saturation)
        glassNode.setRenderEffect(
            if (blurEffect != null) RenderEffect.createChainEffect(satEffect, blurEffect) else satEffect,
        )
        val path = handle.clipPath
        path.reset()
        val rB = min(radiusB, min(rectB.width, rectB.height) * 0.5f).coerceAtLeast(0f)
        handle.scratchRectF.set(rectB.left, rectB.top, rectB.right, rectB.bottom)
        path.addRoundRect(handle.scratchRectF, rB, rB, Path.Direction.CW)
        if (rectA != rectB) {
            val rA = min(radiusA, min(rectA.width, rectA.height) * 0.5f).coerceAtLeast(0f)
            handle.scratchRectF.set(rectA.left, rectA.top, rectA.right, rectA.bottom)
            path.addRoundRect(handle.scratchRectF, rA, rA, Path.Direction.CW)
        }
        nativeCanvas.save()
        nativeCanvas.clipPath(path)
        nativeCanvas.translate(originX, originY)
        glassNode.setAlpha(clampedAlpha)
        nativeCanvas.drawRenderNode(glassNode)
        nativeCanvas.restore()

        // Tint overlay + subtle etched hairline
        drawRoundRect(
            color = tintColor.copy(alpha = tintColor.alpha * clampedAlpha),
            topLeft = rectB.topLeft,
            size = rectB.size,
            cornerRadius = CornerRadius(rB, rB),
        )
        if (rimAlpha > 0.01f) {
            val rimCol = if (isDark) {
                Color.White.copy(alpha = 0.12f * rimAlpha * clampedAlpha)
            } else {
                Color.White.copy(alpha = 0.36f * rimAlpha * clampedAlpha)
            }
            drawRoundRect(
                color = rimCol,
                topLeft = rectB.topLeft,
                size = rectB.size,
                cornerRadius = CornerRadius(rB, rB),
                style = Stroke(width = 0.65f * density),
            )
        }
    }
    return true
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
        // layout(color) uniform half4 delivers straight (unpremultiplied) RGBA in AGSL
        float scAlpha = clamp(sa * uShadowColor.a, 0.0, 1.0);
        outCol = float4(uShadowColor.rgb * scAlpha, scAlpha);
    }

    float bodyMask = clamp(0.5 - d, 0.0, 1.0);
    if (bodyMask > 0.001) {
        float w = max(smoothstep(-uBlendWidth, uBlendWidth, da - db), uMerge);
        float4 fill = mix(float4(uColorA), float4(uColorB), w);
        // Premultiply straight RGBA color by (fill.a * bodyMask) for Skia's premultiplied output
        float fa = fill.a * bodyMask;
        float3 premul = fill.rgb * fa;
        outCol = float4(premul + outCol.rgb * (1.0 - fa), fa + outCol.a * (1.0 - fa));
    }
    return half4(outCol);
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object AndroidMetaballShaderHolder {
    // Separate RuntimeShader instances for shadow-only vs filled metaballs so back-to-back draws
    // in the same frame (e.g. tab bar shadow + active pill droplet) never overwrite each other's uniforms.
    val shadowShader: RuntimeShader by lazy { RuntimeShader(MOCHI_METABALL_AGSL) }
    val shadowBrush: ShaderBrush by lazy { ShaderBrush(shadowShader) }
    val bodyShader: RuntimeShader by lazy { RuntimeShader(MOCHI_METABALL_AGSL) }
    val bodyBrush: ShaderBrush by lazy { ShaderBrush(bodyShader) }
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
    // Fast native GPU path ONLY when single shape OR opaque colors (translucent overlapping shapes must use union shader to prevent double-alpha flicker!).
    val isSingleShape = rectA == rectB
    val isOpaque = colorA.alpha >= 0.99f && colorB.alpha >= 0.99f
    if (fusePx <= 0.5f && shadowAlpha <= 0.01f && (isSingleShape || isOpaque)) {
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
        val isShadowOnly = colorA.alpha <= 0.001f && colorB.alpha <= 0.001f
        val shader = if (isShadowOnly) AndroidMetaballShaderHolder.shadowShader else AndroidMetaballShaderHolder.bodyShader
        val brush = if (isShadowOnly) AndroidMetaballShaderHolder.shadowBrush else AndroidMetaballShaderHolder.bodyBrush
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
                brush = brush,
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
