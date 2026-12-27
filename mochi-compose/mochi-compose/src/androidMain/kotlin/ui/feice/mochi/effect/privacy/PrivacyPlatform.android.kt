// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.privacy

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.PorterDuff
import android.graphics.Shader as AndroidShader
import android.os.Build
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.findViewTreeLifecycleOwner
import java.util.WeakHashMap

internal actual class PlatformPaletteSampler actual constructor() {
    private var bitmap: Bitmap? = null
    private var androidCanvas: AndroidCanvas? = null
    private val drawScope = CanvasDrawScope()

    actual fun sampleInto(scope: DrawScope, layer: GraphicsLayer, sampleW: Int, sampleH: Int, outPixels: IntArray): Boolean {
        if (sampleW <= 0 || sampleH <= 0 || sampleW * sampleH > outPixels.size) return false
        val target = bitmap?.takeIf { !it.isRecycled } ?: Bitmap.createBitmap(
            PrivacyPalette.SampleMaxDim,
            PrivacyPalette.SampleMaxDim,
            Bitmap.Config.ARGB_8888,
        ).also {
            bitmap = it
            androidCanvas = AndroidCanvas(it)
        }
        val ac = androidCanvas ?: AndroidCanvas(target).also { androidCanvas = it }
        ac.save()
        ac.clipRect(0, 0, sampleW, sampleH)
        ac.drawColor(AndroidColor.TRANSPARENT, PorterDuff.Mode.CLEAR)
        val ok = try {
            drawScope.draw(
                density = scope,
                layoutDirection = scope.layoutDirection,
                canvas = Canvas(ac),
                size = Size(sampleW.toFloat(), sampleH.toFloat()),
            ) {
                drawLayer(layer)
            }
            target.getPixels(outPixels, 0, sampleW, 0, 0, sampleW, sampleH)
            true
        } catch (_: IllegalArgumentException) {
            // 子树内含 HARDWARE 位图时无法在软件 Canvas 回放，由上层异步调用 layer.toImageBitmap() 回填
            false
        } finally {
            ac.restore()
        }
        return ok
    }

    actual fun release() {
        androidCanvas = null
        bitmap?.recycle()
        bitmap = null
    }
}

internal actual class PlatformPaletteTexture actual constructor() {
    private var bitmap: Bitmap? = null
    private var cachedImageBitmap: ImageBitmap? = null
    private var cachedGeneration: Int = -1

    private fun ensureBitmap(pixels: IntArray, width: Int, height: Int): Bitmap? {
        if (width <= 0 || height <= 0) return null
        var bmp = bitmap?.takeIf { !it.isRecycled && it.width == width && it.height == height }
        if (bmp == null) {
            bitmap?.recycle()
            bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap = bmp
            cachedImageBitmap = null
        }
        bmp.setPixels(pixels, 0, width, 0, 0, width, height)
        return bmp
    }

    actual fun bind(shader: MochiRuntimeShaderCompat, pixels: IntArray, width: Int, height: Int): Boolean =
        bindInternal(shader, pixels, width, height)

    private fun bindInternal(shader: ui.feice.mochi.utils.MochiRuntimeShader, pixels: IntArray, width: Int, height: Int): Boolean {
        val bmp = ensureBitmap(pixels, width, height) ?: return false
        // 同时绑定 GLSL 回退输入位图与 API 33+ AGSL 子着色器，支持运行时动态切换 MochiGraphics.forceGlsl
        shader.shot = bmp
        if (Build.VERSION.SDK_INT >= 33) {
            shader.setInputShader("uPalette", Api33PaletteShader.create(bmp))
        }
        return true
    }

    actual fun obtainImageBitmap(pixels: IntArray, width: Int, height: Int, generation: Int): ImageBitmap? {
        if (cachedGeneration == generation && cachedImageBitmap != null) return cachedImageBitmap
        val bmp = ensureBitmap(pixels, width, height) ?: return null
        return bmp.asImageBitmap().also {
            cachedImageBitmap = it
            cachedGeneration = generation
        }
    }

    actual fun release() {
        cachedImageBitmap = null
        cachedGeneration = -1
        bitmap?.recycle()
        bitmap = null
    }
}

private typealias MochiRuntimeShaderCompat = ui.feice.mochi.utils.MochiRuntimeShader

@RequiresApi(33)
private object Api33PaletteShader {
    fun create(bitmap: Bitmap): BitmapShader = BitmapShader(bitmap, AndroidShader.TileMode.CLAMP, AndroidShader.TileMode.CLAMP).apply {
        filterMode = BitmapShader.FILTER_MODE_LINEAR
    }
}

private val batchPointPaint = object : ThreadLocal<AndroidPaint>() {
    override fun initialValue(): AndroidPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        strokeCap = AndroidPaint.Cap.ROUND
        style = AndroidPaint.Style.STROKE
    }
}

internal actual fun DrawScope.drawRawPointsBatch(coords: FloatArray, pairCount: Int, diameterPx: Float, argbColor: Int) {
    if (pairCount <= 0) return
    val paint = checkNotNull(batchPointPaint.get())
    paint.strokeWidth = diameterPx
    paint.color = argbColor
    drawContext.canvas.nativeCanvas.drawPoints(coords, 0, pairCount * 2, paint)
}

internal actual fun CompositionLocalConsumerModifierNode.isPrivacyHostActive(): Boolean {
    if (!node.isAttached) return false
    val view = currentValueOf(LocalView)
    if (view.windowVisibility != View.VISIBLE) return false
    val owner = view.findViewTreeLifecycleOwner() ?: (view.context.findActivity() as? LifecycleOwner)
    return owner?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) ?: true
}

internal actual class PlatformBackgroundPrivacyObserver actual constructor(private val onBackgroundChanged: (Boolean) -> Unit) {
    private var attachedLifecycle: Lifecycle? = null
    private var attachedView: View? = null
    private var acquiredActivity: Activity? = null
    private var acquiredDisableRecents: Boolean = false
    private var acquiredFlagSecure: Boolean = false

    private val lifecycleObserver = LifecycleEventObserver { _, event ->
        when (event) {
            Lifecycle.Event.ON_PAUSE,
            Lifecycle.Event.ON_STOP,
            -> {
                onBackgroundChanged(true)
                attachedView?.invalidate()
            }

            Lifecycle.Event.ON_RESUME -> {
                onBackgroundChanged(false)
                attachedView?.invalidate()
            }

            else -> Unit
        }
    }

    actual fun update(node: CompositionLocalConsumerModifierNode, enabled: Boolean, recentsPolicy: MochiRecentsPolicy) {
        if (!enabled || !node.node.isAttached) {
            detach()
            onBackgroundChanged(false)
            return
        }
        val view = node.currentValueOf(LocalView)
        attachedView = view
        val activity = view.context.findActivity()
        val lifecycle = (view.findViewTreeLifecycleOwner() ?: (activity as? LifecycleOwner))?.lifecycle

        if (lifecycle !== attachedLifecycle) {
            attachedLifecycle?.removeObserver(lifecycleObserver)
            attachedLifecycle = lifecycle
            lifecycle?.addObserver(lifecycleObserver)
        }
        if (lifecycle != null) {
            val state = lifecycle.currentState
            if (state.isAtLeast(Lifecycle.State.INITIALIZED)) {
                val backgrounded = !state.isAtLeast(Lifecycle.State.RESUMED)
                onBackgroundChanged(backgrounded)
            }
        }

        val wantDisableRecents = Build.VERSION.SDK_INT >= 33 &&
            (recentsPolicy == MochiRecentsPolicy.Auto || recentsPolicy == MochiRecentsPolicy.RecentsOnly)
        val wantFlagSecure = recentsPolicy == MochiRecentsPolicy.SecureWindow ||
            (recentsPolicy == MochiRecentsPolicy.Auto && Build.VERSION.SDK_INT < 33)

        updateWindowProtection(activity, wantDisableRecents, wantFlagSecure)
    }

    private fun updateWindowProtection(nextActivity: Activity?, wantDisableRecents: Boolean, wantFlagSecure: Boolean) {
        if (acquiredActivity !== nextActivity) {
            releaseWindowProtection()
        }
        if (nextActivity == null) return
        acquiredActivity = nextActivity

        if (wantDisableRecents != acquiredDisableRecents) {
            if (wantDisableRecents) {
                AndroidRecentsProtectionRegistry.acquireDisableRecents(nextActivity)
            } else {
                AndroidRecentsProtectionRegistry.releaseDisableRecents(nextActivity)
            }
            acquiredDisableRecents = wantDisableRecents
        }
        if (wantFlagSecure != acquiredFlagSecure) {
            if (wantFlagSecure) {
                AndroidRecentsProtectionRegistry.acquireFlagSecure(nextActivity)
            } else {
                AndroidRecentsProtectionRegistry.releaseFlagSecure(nextActivity)
            }
            acquiredFlagSecure = wantFlagSecure
        }
    }

    private fun releaseWindowProtection() {
        val act = acquiredActivity ?: return
        if (acquiredDisableRecents) {
            AndroidRecentsProtectionRegistry.releaseDisableRecents(act)
            acquiredDisableRecents = false
        }
        if (acquiredFlagSecure) {
            AndroidRecentsProtectionRegistry.releaseFlagSecure(act)
            acquiredFlagSecure = false
        }
        acquiredActivity = null
    }

    actual fun detach() {
        attachedLifecycle?.removeObserver(lifecycleObserver)
        attachedLifecycle = null
        attachedView = null
        releaseWindowProtection()
    }
}

/**
 * 按 Activity 引用计数管理 `setRecentsScreenshotEnabled(false)` 与 `FLAG_SECURE`：
 * 防止页面推入/弹出转场重叠期间提前清除标志，且绝不覆盖宿主应用原先自行设置的 `FLAG_SECURE`。
 */
internal object AndroidRecentsProtectionRegistry {
    private class Slot {
        var disableRecentsCount = 0
        var flagSecureCount = 0
        var preexistingFlagSecure = false
    }

    private val slots = WeakHashMap<Activity, Slot>()

    @Synchronized
    fun acquireDisableRecents(activity: Activity) {
        if (Build.VERSION.SDK_INT < 33) return
        val slot = slots.getOrPut(activity) { Slot() }
        if (slot.disableRecentsCount == 0) {
            Api33RecentsControl.setRecentsScreenshotEnabled(activity, false)
        }
        slot.disableRecentsCount++
    }

    @Synchronized
    fun releaseDisableRecents(activity: Activity) {
        if (Build.VERSION.SDK_INT < 33) return
        val slot = slots[activity] ?: return
        if (slot.disableRecentsCount > 0) {
            slot.disableRecentsCount--
            if (slot.disableRecentsCount == 0) {
                Api33RecentsControl.setRecentsScreenshotEnabled(activity, true)
            }
        }
    }

    @Synchronized
    fun acquireFlagSecure(activity: Activity) {
        val window: Window = activity.window ?: return
        val slot = slots.getOrPut(activity) { Slot() }
        if (slot.flagSecureCount == 0) {
            slot.preexistingFlagSecure =
                (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0
            if (!slot.preexistingFlagSecure) {
                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        slot.flagSecureCount++
    }

    @Synchronized
    fun releaseFlagSecure(activity: Activity) {
        val window: Window = activity.window ?: return
        val slot = slots[activity] ?: return
        if (slot.flagSecureCount > 0) {
            slot.flagSecureCount--
            if (slot.flagSecureCount == 0 && !slot.preexistingFlagSecure) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }
}

@RequiresApi(33)
private object Api33RecentsControl {
    fun setRecentsScreenshotEnabled(activity: Activity, enabled: Boolean) {
        runCatching { activity.setRecentsScreenshotEnabled(enabled) }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
