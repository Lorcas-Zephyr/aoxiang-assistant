package cn.nwpu.campus.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import cn.nwpu.campus.shared.ui.drawGeometricMetaballFallback
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.posix.gettimeofday
import platform.posix.localtime_r
import platform.posix.time
import platform.posix.time_tVar
import platform.posix.timeval
import platform.posix.tm

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // Back navigation on HarmonyOS is dispatched via the ArkUI Ability / router hook.
}

@Composable
actual fun ProvideNoPlatformOverscroll(content: @Composable () -> Unit) {
    content()
}

@Composable
actual fun rememberMochiHaptic(): (MochiHapticKind) -> Unit {
    val haptic = LocalHapticFeedback.current
    return remember(haptic) {
        { kind ->
            val type = when (kind) {
                MochiHapticKind.Confirm -> HapticFeedbackType.LongPress
                else -> HapticFeedbackType.TextHandleMove
            }
            haptic.performHapticFeedback(type)
        }
    }
}

actual fun platformSupportsGlassBlur(): Boolean = false

actual fun platformSupportsLiquidGlass(): Boolean = false

actual class MochiGlassBackdrop {
    actual fun notifyContentMoved() {}
}

@Composable
actual fun rememberMochiGlassBackdrop(): MochiGlassBackdrop = remember { MochiGlassBackdrop() }

actual fun Modifier.mochiGlassBackdropSource(
    backdrop: MochiGlassBackdrop,
    enabled: Boolean,
): Modifier = this

actual class MochiGlassSurfaceHandle

@Composable
actual fun rememberMochiGlassSurfaceHandle(): MochiGlassSurfaceHandle = remember { MochiGlassSurfaceHandle() }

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
): Boolean = false

actual fun Modifier.mochiProgressiveTopEdgeBlur(
    bandHeightPx: () -> Float,
    scrimColor: Color,
    isDark: Boolean,
    enabled: Boolean,
): Modifier = this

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

@OptIn(ExperimentalForeignApi::class)
actual fun currentEpochMillis(): Long = memScoped {
    val tv = alloc<timeval>()
    gettimeofday(tv.ptr, null)
    tv.tv_sec * 1000L + tv.tv_usec / 1000L
}

@OptIn(ExperimentalForeignApi::class)
actual fun currentLocalDate(): CampusDate = memScoped {
    val now = alloc<time_tVar>()
    now.value = time(null)
    val local = alloc<tm>()
    localtime_r(now.ptr, local.ptr)
    CampusDate(local.tm_year + 1900, local.tm_mon + 1, local.tm_mday)
}

@OptIn(ExperimentalForeignApi::class)
actual fun currentLocalTime(): CampusTime = memScoped {
    val now = alloc<time_tVar>()
    now.value = time(null)
    val local = alloc<tm>()
    localtime_r(now.ptr, local.ptr)
    CampusTime(local.tm_hour, local.tm_min)
}
