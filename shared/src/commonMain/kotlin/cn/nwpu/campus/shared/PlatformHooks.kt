package cn.nwpu.campus.shared

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

enum class MochiHapticKind {
    Tick,
    Click,
    Confirm,
}

enum class MochiGlassMaterial(val prefValue: String) {
    Default("default"),
    Frosted("frosted"),
    Liquid("liquid"),
    ;

    companion object {
        fun fromPref(raw: String?): MochiGlassMaterial = when (raw) {
            "frosted" -> Frosted
            "liquid" -> Liquid
            else -> Default
        }
    }
}

enum class MochiGlassVariant {
    Regular,
    Thick,
    ClearLens,
}

@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

@Composable
expect fun ProvideNoPlatformOverscroll(content: @Composable () -> Unit)

@Composable
expect fun rememberMochiHaptic(): (MochiHapticKind) -> Unit

/** Whether the current platform supports real-time hardware backdrop blur (Android 12+). */
expect fun platformSupportsGlassBlur(): Boolean

/** Whether the current platform supports AGSL optical liquid glass refraction (Android 13+). */
expect fun platformSupportsLiquidGlass(): Boolean

/**
 * Hardware-accelerated backdrop capture handle for frosted blur & AGSL liquid glass refraction.
 * Android 12+ records into a GPU `RenderNode` (zero CPU bitmap copies); HarmonyOS uses a lightweight no-op stub.
 */
expect class MochiGlassBackdrop {
    fun notifyContentMoved()
}

@Composable
expect fun rememberMochiGlassBackdrop(): MochiGlassBackdrop

/**
 * Captures the rendered display list of this composable into [backdrop] when [enabled] is true.
 * Zero-cost pass-through when [enabled] is false or on platforms without hardware backdrop blur.
 */
expect fun Modifier.mochiGlassBackdropSource(
    backdrop: MochiGlassBackdrop,
    enabled: Boolean,
): Modifier

/**
 * Per-surface reusable GPU render node handle for glass overlays (no-op on HarmonyOS).
 */
expect class MochiGlassSurfaceHandle

@Composable
expect fun rememberMochiGlassSurfaceHandle(): MochiGlassSurfaceHandle

/**
 * Draws a hardware-blurred & AGSL-refracted glass surface (single rounded rect when [rectA] == [rectB],
 * or smooth liquid-metaball union when [fusePx] > 0) sampling live pixels from [backdrop].
 * Returns `true` when real platform glass was drawn; `false` when caller should fall back to translucent M3.
 */
expect fun DrawScope.drawPlatformGlassShape(
    backdrop: MochiGlassBackdrop?,
    handle: MochiGlassSurfaceHandle,
    material: MochiGlassMaterial,
    variant: MochiGlassVariant = MochiGlassVariant.Regular,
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
    alpha: Float = 1f,
): Boolean

/**
 * Applies a multi-octave hardware progressive variable blur + smooth translucent gradient scrim
 * along the top edge of scrollable content behind a floating top bar (Android 12+ / 13+ AGSL; no-op on HarmonyOS).
 */
expect fun Modifier.mochiProgressiveTopEdgeBlur(
    bandHeightPx: () -> Float,
    scrimColor: Color,
    isDark: Boolean,
    enabled: Boolean,
): Modifier

/**
 * Draws a liquid metaball union of two rounded rectangles [rectA]/[radiusA] and [rectB]/[radiusB]
 * with polynomial smooth-min fusion radius [fusePx], color blending, and soft dual-layer shadow.
 * Android 13+ uses hardware AGSL RuntimeShader; older Android & HarmonyOS use smooth geometric Bézier neck fallback.
 */
expect fun DrawScope.drawPlatformMetaball(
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
)

expect fun currentEpochMillis(): Long

expect fun currentLocalDate(): CampusDate

expect fun currentLocalTime(): CampusTime
