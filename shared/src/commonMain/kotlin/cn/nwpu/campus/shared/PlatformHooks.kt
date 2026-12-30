package cn.nwpu.campus.shared

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

enum class MochiHapticKind {
    Tick,
    Click,
    Confirm,
}

@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

@Composable
expect fun ProvideNoPlatformOverscroll(content: @Composable () -> Unit)

@Composable
expect fun rememberMochiHaptic(): (MochiHapticKind) -> Unit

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
