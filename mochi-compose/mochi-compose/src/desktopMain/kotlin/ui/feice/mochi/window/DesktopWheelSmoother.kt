// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.window

import androidx.compose.ui.awt.ComposeWindow
import java.awt.Component
import java.awt.Container
import java.awt.GraphicsEnvironment
import java.awt.event.MouseWheelEvent
import java.awt.event.MouseWheelListener
import java.util.WeakHashMap
import java.util.concurrent.atomic.AtomicInteger
import javax.swing.Timer
import kotlin.math.hypot
import org.jetbrains.skiko.SkiaLayer
import ui.feice.mochi.effect.overscroll.DesktopWheelClassifier
import ui.feice.mochi.effect.overscroll.WheelInputKind

internal fun ensureComposeBuiltinWheelSmoothingDisabled() {
    setComposeRuntimeWheelSmoothConfig(enabled = false)
}

private fun setComposeRuntimeWheelSmoothConfig(enabled: Boolean) {
    val configClasses = arrayOf(
        "androidx.compose.foundation.gestures.WindowsWinUIConfig",
        "androidx.compose.foundation.gestures.LinuxGnomeConfig",
    )
    runCatching {
        val baseClass = Class.forName("androidx.compose.foundation.gestures.DesktopScrollConfig")
        val smoothField = baseClass.getDeclaredField("isSmoothScrollingEnabled").apply { isAccessible = true }
        for (className in configClasses) {
            runCatching {
                val cls = Class.forName(className)
                val instance = cls.getDeclaredField("INSTANCE").get(null)
                if (instance != null) {
                    smoothField.setBoolean(instance, enabled)
                }
            }
        }
    }
}

private val activeSmootherCount = AtomicInteger(0)
private const val ComposeSmoothScrollProperty = "compose.scrolling.smooth.enabled"

/**
 * 由 [DesktopWheelSmoother] 将物理鼠标离散滚轮刻度按帧同步指数衰减拆分后的合成子帧：
 * - `wheelRotation = 0` 且 `preciseWheelRotation` 为小数步进，使 Compose `MouseWheelScrollingLogic` 当帧零延迟应用（不走 100ms 线性插值）；
 * - 通过类型标记保留「离散鼠标滚轮」语义，使 [DesktopWheelClassifier] 与 `OffsetOverscrollEffect` 在列表边界精准即停，不拉橡皮筋、不触发触摸惯性。
 */
internal class SmoothedDiscreteMouseWheelEvent(
    source: Component,
    id: Int,
    whenMillis: Long,
    modifiers: Int,
    x: Int,
    y: Int,
    xAbs: Int,
    yAbs: Int,
    clickCount: Int,
    popupTrigger: Boolean,
    scrollType: Int,
    scrollAmount: Int,
    preciseWheelRotation: Double,
) : MouseWheelEvent(
    source,
    id,
    whenMillis,
    modifiers,
    x,
    y,
    xAbs,
    yAbs,
    clickCount,
    popupTrigger,
    scrollType,
    scrollAmount,
    0,
    preciseWheelRotation,
)

internal class DesktopWheelSmoother(private val targetComponent: Component) {
    private val accumulator = WheelSmoothingAccumulator()
    private var downstreamListeners: Array<MouseWheelListener> = emptyArray()
    private var installed = false
    private var lastX = 0
    private var lastY = 0
    private var lastXAbs = 0
    private var lastYAbs = 0
    private var lastModifiers = 0
    private var lastScrollType = MouseWheelEvent.WHEEL_UNIT_SCROLL
    private var lastScrollAmount = 3
    private var lastTickNanos = 0L

    private val timer = Timer(16) {
        onTimerTick()
    }.apply {
        isCoalesce = true
    }

    private val interceptor = object : MouseWheelListener {
        override fun mouseWheelMoved(e: MouseWheelEvent) {
            handleWheelEvent(e)
        }
    }

    fun install() {
        syncDownstreamListeners()
        if (!installed) {
            installed = true
            activeSmootherCount.incrementAndGet()
        }
        ensureComposeBuiltinWheelSmoothingDisabled()
    }

    private fun syncDownstreamListeners() {
        val current = targetComponent.mouseWheelListeners
        val extra = current.filter { it !== interceptor }
        if (extra.isNotEmpty()) {
            for (listener in extra) {
                targetComponent.removeMouseWheelListener(listener)
            }
            val merged = LinkedHashSet<MouseWheelListener>(downstreamListeners.size + extra.size)
            merged.addAll(downstreamListeners)
            merged.addAll(extra)
            downstreamListeners = merged.toTypedArray()
        }
        if (current.none { it === interceptor }) {
            targetComponent.addMouseWheelListener(interceptor)
        }
    }

    fun uninstall() {
        timer.stop()
        accumulator.reset()
        if (!installed) return
        installed = false
        if (activeSmootherCount.decrementAndGet() <= 0) {
            activeSmootherCount.set(0)
            val defaultSmooth = System.getProperty(ComposeSmoothScrollProperty) != "false"
            setComposeRuntimeWheelSmoothConfig(enabled = defaultSmooth)
        }
        val current = targetComponent.mouseWheelListeners
        for (listener in current) {
            targetComponent.removeMouseWheelListener(listener)
        }
        for (listener in downstreamListeners) {
            if (listener !== interceptor) {
                targetComponent.addMouseWheelListener(listener)
            }
        }
        downstreamListeners = emptyArray()
    }

    private fun handleWheelEvent(event: MouseWheelEvent) {
        // 1. 合成子帧或 Ctrl/Alt/Meta 修饰快捷键（如缩放）原样直通
        val hasZoomOrCommandModifier = event.isControlDown || event.isAltDown || event.isMetaDown
        if (event is SmoothedDiscreteMouseWheelEvent || hasZoomOrCommandModifier) {
            if (event !is SmoothedDiscreteMouseWheelEvent) {
                stopSmoothing()
            }
            forwardToDownstream(event)
            return
        }

        // 2. 精确触控板连续手势流：零延迟 1:1 像素级直通，保留系统 PTP 驱动原生惯性，不叠加二次平滑
        if (DesktopWheelClassifier.classifyMouseWheel(event) == WheelInputKind.Trackpad) {
            stopSmoothing()
            forwardToDownstream(event)
            return
        }

        // 3. 物理鼠标离散滚轮：按窗口所在显示器刷新率做零起手延迟的指数衰减平滑拆分
        val movedFar = accumulator.isActive && hypot((event.x - lastX).toDouble(), (event.y - lastY).toDouble()) > CursorResetThresholdPx
        val modifierChanged = accumulator.isActive && (event.modifiersEx != lastModifiers || event.scrollType != lastScrollType)
        if (movedFar || modifierChanged) {
            accumulator.reset()
        }

        lastX = event.x
        lastY = event.y
        lastXAbs = event.xOnScreen
        lastYAbs = event.yOnScreen
        lastModifiers = event.modifiersEx
        lastScrollType = event.scrollType
        lastScrollAmount = event.scrollAmount.coerceAtLeast(1)

        val intervalMs = resolveFrameIntervalMs()
        event.consume()
        val nowNanos = System.nanoTime()
        val firstStep = accumulator.onImpulse(event.preciseWheelRotation, intervalMs.toDouble())
        if (firstStep != 0.0) {
            lastTickNanos = nowNanos
            dispatchSyntheticStep(firstStep, event.`when`)
        }
        if (accumulator.isActive) {
            if (timer.delay != intervalMs) {
                timer.delay = intervalMs
                timer.initialDelay = intervalMs
            }
            if (!timer.isRunning) {
                lastTickNanos = nowNanos
                timer.start()
            }
        } else {
            timer.stop()
        }
    }

    private fun onTimerTick() {
        if (!targetComponent.isShowing || !accumulator.isActive) {
            stopSmoothing()
            return
        }
        val nowNanos = System.nanoTime()
        val dtMs = if (lastTickNanos == 0L) {
            timer.delay.toDouble()
        } else {
            (nowNanos - lastTickNanos) / 1_000_000.0
        }
        lastTickNanos = nowNanos
        val step = accumulator.onFrame(dtMs)
        if (step != 0.0) {
            dispatchSyntheticStep(step, System.currentTimeMillis())
        }
        if (!accumulator.isActive) {
            timer.stop()
        }
    }

    private fun dispatchSyntheticStep(stepRotation: Double, whenMillis: Long) {
        val synthetic = SmoothedDiscreteMouseWheelEvent(
            source = targetComponent,
            id = MouseWheelEvent.MOUSE_WHEEL,
            whenMillis = whenMillis,
            modifiers = lastModifiers,
            x = lastX,
            y = lastY,
            xAbs = lastXAbs,
            yAbs = lastYAbs,
            clickCount = 0,
            popupTrigger = false,
            scrollType = lastScrollType,
            scrollAmount = lastScrollAmount,
            preciseWheelRotation = stepRotation,
        )
        forwardToDownstream(synthetic)
    }

    private fun forwardToDownstream(event: MouseWheelEvent) {
        syncDownstreamListeners()
        val targets = downstreamListeners
        for (listener in targets) {
            listener.mouseWheelMoved(event)
        }
    }

    private fun stopSmoothing() {
        timer.stop()
        accumulator.reset()
        lastTickNanos = 0L
    }

    private fun resolveFrameIntervalMs(): Int {
        val rate = runCatching {
            targetComponent.graphicsConfiguration?.device?.displayMode?.refreshRate
                ?: GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.displayMode.refreshRate
        }.getOrDefault(60)
        val hz = if (rate in 30..360) rate else 60
        return (1000 / hz).coerceIn(4, 16)
    }

    private companion object {
        private const val CursorResetThresholdPx = 36.0
    }
}

internal object DesktopWheelSmootherHost {
    private class WindowBinding(var hostComponent: Component, var smoother: DesktopWheelSmoother)

    private val bindings = WeakHashMap<ComposeWindow, WindowBinding>()

    fun syncWindow(window: ComposeWindow) {
        val layer = findSkiaLayer(window.contentPane) ?: return
        val host = layer.parent ?: window.contentPane
        synchronized(bindings) {
            val existing = bindings[window]
            if (existing == null) {
                val smoother = DesktopWheelSmoother(host).also { it.install() }
                bindings[window] = WindowBinding(host, smoother)
            } else if (existing.hostComponent !== host) {
                existing.smoother.uninstall()
                val smoother = DesktopWheelSmoother(host).also { it.install() }
                existing.hostComponent = host
                existing.smoother = smoother
            } else {
                existing.smoother.install()
            }
        }
    }

    fun detach(window: ComposeWindow) {
        val removed = synchronized(bindings) { bindings.remove(window) }
        removed?.smoother?.uninstall()
    }

    private fun findSkiaLayer(root: Component?): SkiaLayer? {
        if (root == null) return null
        if (root is SkiaLayer) return root
        if (root is Container) {
            for (i in 0 until root.componentCount) {
                val found = findSkiaLayer(root.getComponent(i))
                if (found != null) return found
            }
        }
        return null
    }
}
