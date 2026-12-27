// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.res.Configuration
import android.os.Build
import android.util.Log
import android.view.View
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.findViewTreeLifecycleOwner
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ui.feice.mochi.effect.content.MochiBlurWarmup
import ui.feice.mochi.utils.LocalView
import ui.feice.mochi.utils.gl.GlRenderer
import ui.feice.mochi.utils.selectGl
import ui.feice.mochi.utils.supportsShaders
import ui.feice.mochi.utils.usesDirectGl

internal actual val graphicsSupportsShaders: Boolean
    get() = supportsShaders

internal actual val supportsSoftShadows: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

private val warned = AtomicBoolean()
private val rendererOwners = RendererOwners(GlRenderer::release)

/** 每个主题只计入一次。两个窗口同屏或局部主题退出时，其他可见内容仍会使用共享的 EGL 上下文。 */
@Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
internal class RendererOwners(private val release: () -> Unit) : ComponentCallbacks2 {
    private var active = 0

    fun bind(app: Context, lifecycle: Lifecycle?): () -> Unit {
        var started = false
        fun setStarted(value: Boolean) {
            if (started == value) return
            started = value
            if (value) {
                if (++active == 1) app.registerComponentCallbacks(this)
            } else if (--active == 0) {
                app.unregisterComponentCallbacks(this)
                release()
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> setStarted(true)
                Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> setStarted(false)
                else -> Unit
            }
        }
        if (lifecycle != null) lifecycle.addObserver(observer) else setStarted(true)
        return {
            lifecycle?.removeObserver(observer)
            setStarted(false)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) = Unit

    override fun onLowMemory() = release()

    override fun onTrimMemory(level: Int) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) release()
    }
}

@Composable
internal actual fun MochiRendererEffect() {
    // 只登记生命周期，局部主题可能根本不绘制 GL 内容，先不创建 EGL 上下文。
    if (!selectGl(Build.VERSION.SDK_INT, MochiGraphics.glslEnabled, MochiGraphics.forceGlsl, es3 = true)) return
    val view = LocalView.current.nativeView
    if (view.isInEditMode) return
    val lifecycle = view.findViewTreeLifecycleOwner()?.lifecycle
    DisposableEffect(view, lifecycle) {
        val unbind = rendererOwners.bind(view.context.applicationContext, lifecycle)
        onDispose { unbind() }
    }
    if (Build.VERSION.SDK_INT in 29..32 && MochiGraphics.legacyFullLiquidGlass && usesDirectGl) {
        LaunchedEffect(view) {
            if (view.context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0 && warned.compareAndSet(false, true)) {
                Log.w("MochiGL", "低版本 Android 完整液态玻璃需要逐帧采集背景，会增加 GPU 开销，建议在真机上测试流畅度。")
            }
        }
    }
}

private val graphicsWindowOwners = PerWindowOwnerStack<Int>(
    captureInitial = { window -> window.attributes.preferredDisplayModeId },
    restoreInitial = { window, savedModeId -> setPreferredDisplayModeIfChanged(window, savedModeId) },
)

private fun setPreferredDisplayModeIfChanged(window: Window, targetModeId: Int) {
    if (window.attributes.preferredDisplayModeId != targetModeId) {
        window.attributes = window.attributes.apply { preferredDisplayModeId = targetModeId }
    }
}

/**
 * 按档位请求刷新率：超高档在当前分辨率下选最高刷新率，中、高保持窗口原始设置。
 * 按窗口只由最外层的 MochiTheme 管理，根主题切换移交控制权，最后一个离开时恢复。
 */
@Composable
internal actual fun MochiGraphicsWindowEffect() {
    val view = LocalView.current.nativeView
    if (view.isInEditMode) return
    val window = view.context.findWindowActivity()?.window ?: return
    val token = remember { Any() }
    DisposableEffect(window, token) {
        graphicsWindowOwners.acquire(window, token)
        onDispose { graphicsWindowOwners.release(window, token) }
    }
    if (!graphicsWindowOwners.isActiveOrUnclaimed(window, token)) return

    // 模糊的着色器在后台先编好，第一次出现的模糊过渡不再因为现编程序掉帧（见 MochiBlurWarmup）
    LaunchedEffect(Unit) {
        if (MochiGraphics.blur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            withContext(Dispatchers.Default) { MochiBlurWarmup.run() }
        }
    }

    val configuration = LocalConfiguration.current
    var display by remember(view, configuration) { mutableStateOf(view.display) }
    DisposableEffect(view) {
        val listener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                display = v.display
            }

            override fun onViewDetachedFromWindow(v: View) {
                display = null
            }
        }
        view.addOnAttachStateChangeListener(listener)
        if (view.isAttachedToWindow) display = view.display
        onDispose { view.removeOnAttachStateChangeListener(listener) }
    }

    val level = MochiGraphics.level
    val currentDisplay = display
    DisposableEffect(window, currentDisplay, level) {
        val originalModeId = graphicsWindowOwners.initialOf(window) ?: window.attributes.preferredDisplayModeId
        if (currentDisplay == null) {
            return@DisposableEffect onDispose { }
        }
        val target = if (level == MochiGraphicsLevel.Extra) {
            val current = currentDisplay.mode
            currentDisplay.supportedModes
                .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
                .maxByOrNull { it.refreshRate }
                ?.modeId ?: originalModeId
        } else {
            originalModeId
        }
        setPreferredDisplayModeIfChanged(window, target)
        onDispose { }
    }
}
