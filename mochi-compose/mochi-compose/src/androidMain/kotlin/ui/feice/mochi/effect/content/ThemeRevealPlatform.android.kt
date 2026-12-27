// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.RuntimeShader
import android.graphics.Shader as AndroidShader
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.PixelCopy
import android.view.Window
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlinx.coroutines.suspendCancellableCoroutine
import ui.feice.mochi.utils.HostView
import ui.feice.mochi.utils.MochiRuntimeShader
import ui.feice.mochi.utils.usesGlsl

@Composable
internal actual fun rememberRevealLayer(): GraphicsLayer? = null

internal actual fun Modifier.recordRevealLayer(layer: GraphicsLayer?): Modifier = this

internal actual fun HostView.canCaptureReveal(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
    Settings.Global.getFloat(nativeView.context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f

internal actual fun ImageBitmap.recycleSafely() {
    runCatching { asAndroidBitmap().recycle() }
}

/**
 * 用 PixelCopy 拷屏幕上这块区域真正显示出来的像素。不从图层离屏生成：嵌套的硬件图层、模糊、
 * 硬件位图在离屏录制里不可靠，拷屏幕像素最稳。拷完转成硬件位图（只上传一次、不占 Java 堆）。
 * API 26 以下或拷贝失败返回 null（调用方直接切换）。
 */
internal actual suspend fun captureWindow(view: HostView, bounds: Rect, layer: GraphicsLayer?): ImageBitmap? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
    val window = view.nativeView.context.findActivity()?.window ?: return null
    val src = android.graphics.Rect(
        bounds.left.roundToInt(),
        bounds.top.roundToInt(),
        bounds.right.roundToInt(),
        bounds.bottom.roundToInt(),
    )
    if (src.width() <= 0 || src.height() <= 0) return null
    return Api26PixelCopy.capture(window, src)
}

@RequiresApi(26)
private object Api26PixelCopy {
    suspend fun capture(window: Window, src: android.graphics.Rect): ImageBitmap? {
        val bitmap = runCatching {
            Bitmap.createBitmap(src.width(), src.height(), Bitmap.Config.ARGB_8888)
        }.getOrNull() ?: return null
        val ok = suspendCancellableCoroutine { cont ->
            try {
                PixelCopy.request(
                    window,
                    src,
                    bitmap,
                    { result ->
                        if (cont.isActive && result == PixelCopy.SUCCESS) {
                            cont.resume(true)
                        } else {
                            // PixelCopy 底层已写完：失败或等待期间被取消都立即回收整屏软件位图，不留给 GC
                            bitmap.recycle()
                            if (cont.isActive) cont.resume(false)
                        }
                    },
                    Handler(Looper.getMainLooper()),
                )
            } catch (_: IllegalArgumentException) {
                bitmap.recycle()
                if (cont.isActive) cont.resume(false)
            }
        }
        if (!ok) return null
        if (usesGlsl) return bitmap.asImageBitmap()
        val hardware = runCatching { bitmap.copy(Bitmap.Config.HARDWARE, false) }.getOrNull()
        if (hardware != null) bitmap.recycle()
        return (hardware ?: bitmap).asImageBitmap()
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

internal actual fun MochiRuntimeShader.bindRevealShot(shot: ImageBitmap?): Boolean {
    if (usesGlsl) {
        this.shot = shot?.asAndroidBitmap()
        return true
    }
    if (Build.VERSION.SDK_INT < 33) return false
    val input = if (shot == null) {
        EmptyShotShader
    } else {
        BitmapShader(shot.asAndroidBitmap(), AndroidShader.TileMode.CLAMP, AndroidShader.TileMode.CLAMP).apply {
            filterMode = BitmapShader.FILTER_MODE_LINEAR
        }
    }
    (shader as RuntimeShader).setInputShader("uShot", input)
    return true
}

private val EmptyShotShader by lazy(LazyThreadSafetyMode.PUBLICATION) {
    val px = Bitmap.createBitmap(1, 1, Bitmap.Config.ALPHA_8)
    BitmapShader(px, AndroidShader.TileMode.CLAMP, AndroidShader.TileMode.CLAMP)
}

internal actual fun applyRevealFeather(hole: Paint, glow: Paint, radius: Float): Boolean {
    val filter = if (radius > 0f) BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL) else null
    hole.asFrameworkPaint().maskFilter = filter
    glow.asFrameworkPaint().maskFilter = filter
    return filter != null
}
