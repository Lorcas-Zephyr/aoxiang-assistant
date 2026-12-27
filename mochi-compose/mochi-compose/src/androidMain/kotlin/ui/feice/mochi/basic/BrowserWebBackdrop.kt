// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Choreographer
import android.webkit.WebView
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import ui.feice.mochi.effect.glass.GlassScroll
import ui.feice.mochi.effect.glass.MochiBackdrop
import ui.feice.mochi.effect.glass.MochiLayerBackdrop

private const val HighCaptureScale = 0.65f
private const val FastCaptureScale = 0.50f
private const val MaxBitmapDim = 2048
private const val BandHaloDp = 36f
private const val DownscaleThresholdNs = 3_500_000L
private const val UpscaleThresholdNs = 1_800_000L
private const val SlowFrameSkipThresholdNs = 4_000_000L
private const val ContinuousDrawWindowMs = 42L

/**
 * 仅向 `WebView` 传入软件 `Canvas`（`isHardwareAccelerated == false`）的 Vulkan 安全实时背景源控制器：
 * - 通过 `WebView.onDraw` + `Choreographer` VSync 合批实现零延迟网页采样（覆盖外层滚动、SPA 内部容器滚动、CSS 动画与懒加载图片）；
 * - 默认仅裁剪光栅化顶栏与底栏两条采样带（跳过屏幕中部 65%+ DOM 文本光栅化），打开菜单或弹窗时自动切换整视口光栅化；
 * - 捕获起点对齐位图纹素网格并在绘制阶段补偿亚纹素偏移，消除慢速滚动时的文字边缘闪烁。
 */
internal class BrowserWebBackdropController(val backdrop: MochiBackdrop, private var solidSurface: Color, private var topBarColor: Color) {
    private class Slot(val bitmap: Bitmap, val canvas: Canvas, val image: ImageBitmap) {
        var alignedCapX: Float = 0f
        var alignedCapY: Float = 0f
        var invScaleX: Float = 1f
        var invScaleY: Float = 1f
        var fullViewport: Boolean = false
        var valid: Boolean = false
    }

    var enabled: Boolean = false
        private set

    var fullViewportNeeded: Boolean = false
        private set

    private var hasError: Boolean = false
    private var isFullscreen: Boolean = false
    private var frameScheduled: Boolean = false
    private var glassScrolling: Boolean = false
    private var isCapturingSoftware: Boolean = false
    private var skippedSlowFrame: Boolean = false
    private var captureScale: Float = HighCaptureScale
    private var lastDrawDurationNs: Long = 0L
    private var lastWebDrawUptimeMs: Long = 0L

    private var scrollX: Int = 0
    private var scrollY: Int = 0
    private var topBarHeightPx: Int = 0
    private var bottomBarHeightPx: Int = 0
    private var lastProgress: Int = 0
    private var activeSlot: Int = -1

    private val slots = arrayOfNulls<Slot>(2)
    private val fillPaint = Paint()
    private var webView: WebView? = null
    private var attachedNode: BrowserWebBackdropNode? = null

    private val handler = Handler(Looper.getMainLooper())
    private val choreographer = Choreographer.getInstance()
    private val drawTick = mutableIntStateOf(0)

    private val frameCallback = Choreographer.FrameCallback {
        frameScheduled = false
        if (!enabled) return@FrameCallback
        if (lastDrawDurationNs > SlowFrameSkipThresholdNs && !skippedSlowFrame) {
            skippedSlowFrame = true
            scheduleFrameCapture()
            return@FrameCallback
        }
        skippedSlowFrame = false
        captureNow()
    }

    private val settleTask = Runnable { onSettle() }

    fun readDrawTick(): Int = drawTick.intValue

    internal fun bindNode(node: BrowserWebBackdropNode) {
        attachedNode = node
    }

    internal fun unbindNode(node: BrowserWebBackdropNode) {
        if (attachedNode === node) attachedNode = null
    }

    private fun invalidateConsumers(updateTick: Boolean) {
        if (updateTick) drawTick.intValue++
        attachedNode?.invalidateBackdropDraw()
    }

    private fun onSettle() {
        // 先完成高清帧捕获再调用 GlassScroll.end()，确保 LiquidNode 唤醒烘焙静态金字塔时最新清晰快照已就绪
        if (enabled) captureNow()
        if (glassScrolling) {
            glassScrolling = false
            GlassScroll.end()
        }
    }

    private fun markScrollingAndScheduleSettle() {
        if (!glassScrolling) {
            glassScrolling = true
            GlassScroll.begin()
        }
        handler.removeCallbacks(settleTask)
        handler.postDelayed(settleTask, GlassScroll.SettleMs)
    }

    /** 在布局测量阶段调用：仅更新普通整型字段并投递 VSync 回调，绝不在布局期间同步写入 Snapshot 状态 */
    fun updateTopBarHeight(heightPx: Int) {
        val clamped = heightPx.coerceAtLeast(0)
        if (topBarHeightPx != clamped) {
            topBarHeightPx = clamped
            attachedNode?.invalidateBackdropDraw()
            if (enabled) scheduleFrameCapture()
        }
    }

    /** 在底栏尺寸变化时调用：仅更新普通整型字段并按需投递 VSync 捕获 */
    fun updateBottomBarHeight(heightPx: Int) {
        val clamped = heightPx.coerceAtLeast(0)
        if (bottomBarHeightPx != clamped) {
            val grew = clamped > bottomBarHeightPx
            bottomBarHeightPx = clamped
            if (enabled && grew) scheduleFrameCapture()
        }
    }

    fun setFullViewportNeeded(needed: Boolean) {
        if (fullViewportNeeded == needed) return
        fullViewportNeeded = needed
        if (needed && enabled) {
            val cur = slots.getOrNull(activeSlot)
            if (cur == null || !cur.valid || !cur.fullViewport) {
                scheduleFrameCapture()
            }
        }
    }

    fun attachWebView(view: WebView) {
        webView = view
        scrollX = view.scrollX.coerceAtLeast(0)
        scrollY = view.scrollY.coerceAtLeast(0)
        if (enabled && view.width > 0 && view.height > 0) scheduleFrameCapture()
    }

    fun detachWebView(view: WebView) {
        if (webView === view) resetTracking(clearView = true)
    }

    fun updateEnvironment(solidSurface: Color, topBarColor: Color, enabled: Boolean, hasError: Boolean, isFullscreen: Boolean) {
        val visChanged = this.hasError != hasError || this.isFullscreen != isFullscreen
        val reCapture = (!this.enabled && enabled) || this.solidSurface != solidSurface ||
            this.topBarColor != topBarColor || (visChanged && !hasError && !isFullscreen)
        this.solidSurface = solidSurface
        this.topBarColor = topBarColor
        this.enabled = enabled
        this.hasError = hasError
        this.isFullscreen = isFullscreen
        when {
            !enabled -> resetTracking(clearView = false)
            reCapture -> if (!captureNow()) invalidateConsumers(updateTick = true)
            visChanged -> invalidateConsumers(updateTick = true)
        }
    }

    fun onPageStarted() {
        scrollX = 0
        scrollY = 0
        lastProgress = 0
        captureScale = HighCaptureScale
        lastDrawDurationNs = 0L
        if (!enabled) return
        invalidateConsumers(updateTick = true)
        notifyContentChanged(followUpMs = 48L, immediate = false)
    }

    fun onWebViewSizeChanged(w: Int, h: Int) {
        if (!enabled || w <= 0 || h <= 0) return
        scheduleFrameCapture()
        handler.removeCallbacks(settleTask)
        handler.postDelayed(settleTask, 64L)
    }

    fun notifyContentChanged(followUpMs: Long = 0L, immediate: Boolean = true) {
        if (!enabled) return
        if (immediate) {
            if (!captureNow()) scheduleFrameCapture()
        } else {
            scheduleFrameCapture()
        }
        if (followUpMs > 0L) {
            handler.removeCallbacks(settleTask)
            handler.postDelayed(settleTask, followUpMs)
        }
    }

    fun onProgressChanged(newProgress: Int) {
        if (enabled && (newProgress == 100 || newProgress - lastProgress >= 20)) {
            lastProgress = newProgress
            scheduleFrameCapture()
        }
    }

    /** 由 `MochiNestedWebView.onDraw` 回调：包含软件光栅重入防护，覆盖 SPA 内部容器滚动与局部重绘 */
    fun onWebViewDrawn(sx: Int, sy: Int) {
        if (isCapturingSoftware || !enabled) return
        scrollX = sx.coerceAtLeast(0)
        scrollY = sy.coerceAtLeast(0)
        val now = SystemClock.uptimeMillis()
        val deltaMs = now - lastWebDrawUptimeMs
        lastWebDrawUptimeMs = now
        if (deltaMs in 1L..ContinuousDrawWindowMs) {
            markScrollingAndScheduleSettle()
        }
        scheduleFrameCapture()
    }

    fun onScrollChanged(sx: Int, sy: Int) {
        val nx = sx.coerceAtLeast(0)
        val ny = sy.coerceAtLeast(0)
        if (nx == scrollX && ny == scrollY) return
        scrollX = nx
        scrollY = ny
        if (!enabled) return
        markScrollingAndScheduleSettle()
        invalidateConsumers(updateTick = true)
        scheduleFrameCapture()
    }

    private fun scheduleFrameCapture() {
        if (!enabled || frameScheduled) return
        frameScheduled = true
        choreographer.postFrameCallback(frameCallback)
    }

    private fun captureNow(): Boolean {
        val wv = webView ?: return false
        val viewW = wv.width
        val viewH = wv.height
        if (!enabled || !wv.isAttachedToWindow || viewW <= 0 || viewH <= 0 || isFullscreen || hasError) return false

        val topBarH = topBarHeightPx.coerceAtLeast(0)
        val capDocH = (topBarH + viewH).coerceAtLeast(1)
        val maxDim = max(viewW, capDocH).coerceAtLeast(1)
        val effScale = min(captureScale, MaxBitmapDim.toFloat() / maxDim.toFloat())
        val bmpW = ceil(viewW * effScale).toInt().coerceIn(1, MaxBitmapDim)
        val bmpH = ceil(capDocH * effScale).toInt().coerceIn(1, MaxBitmapDim)

        val nextIdx = if (activeSlot == 0) 1 else 0
        val slot = slots[nextIdx]?.takeIf { it.bitmap.width == bmpW && it.bitmap.height == bmpH } ?: runCatching {
            Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                .let { Slot(it, Canvas(it), it.asImageBitmap()) }
                .also { slots[nextIdx] = it }
        }.getOrNull() ?: return false

        val sx = bmpW.toFloat() / viewW.toFloat()
        val sy = bmpH.toFloat() / capDocH.toFloat()
        val curScrollX = wv.scrollX.coerceAtLeast(0)
        val curScrollY = wv.scrollY.coerceAtLeast(0)
        val rawCapX = curScrollX.toFloat()
        val rawCapY = (curScrollY - topBarH).toFloat()

        // 将捕获原点量化到整数位图纹素网格，使网页文字与边缘在滚动期间保持固定纹素相位，彻底消除亚纹素闪烁
        val alignedCapX = floor(rawCapX * sx) / sx
        val alignedCapY = floor(rawCapY * sy) / sy

        val density = wv.resources.displayMetrics.density.coerceAtLeast(1f)
        val haloPx = ceil(BandHaloDp * density).toInt()
        val topBandH = min(capDocH, topBarH + haloPx)
        val bottomBandH = if (bottomBarHeightPx > 0) min(viewH, bottomBarHeightPx + haloPx) else 0
        val useBands = !fullViewportNeeded && (topBandH + bottomBandH < (capDocH * 0.65f).toInt())

        val solidArgb = solidSurface.toArgb()
        val topArgb = topBarColor.toArgb()
        var drawNs = 0L

        val ok = runCatching {
            val c = slot.canvas
            if (c.isHardwareAccelerated) return@runCatching false
            slot.bitmap.eraseColor(solidArgb)
            val saveCount = c.save()
            isCapturingSoftware = true
            try {
                c.scale(sx, sy)
                c.translate(-alignedCapX, -alignedCapY)
                if (alignedCapY < 0f && topArgb != solidArgb) {
                    fillPaint.color = topArgb
                    c.drawRect(alignedCapX, alignedCapY, alignedCapX + viewW, 0f, fillPaint)
                }
                val docEnd = (curScrollY + viewH).toFloat()
                val t0 = SystemClock.elapsedRealtimeNanos()
                if (!useBands) {
                    val docStart = max(0f, alignedCapY)
                    if (docStart < docEnd) {
                        c.clipRect(alignedCapX, docStart, alignedCapX + viewW, docEnd)
                        wv.draw(c)
                    }
                } else {
                    val topDocStart = max(0f, alignedCapY)
                    val topDocEnd = min(docEnd, rawCapY + topBandH)
                    if (topDocStart < topDocEnd) {
                        val s1 = c.save()
                        try {
                            c.clipRect(alignedCapX, topDocStart, alignedCapX + viewW, topDocEnd)
                            wv.draw(c)
                        } finally {
                            c.restoreToCount(s1)
                        }
                    }
                    if (bottomBandH > 0) {
                        val botDocStart = max(topDocEnd, (curScrollY + viewH - bottomBandH).toFloat())
                        if (botDocStart < docEnd) {
                            val s2 = c.save()
                            try {
                                c.clipRect(alignedCapX, botDocStart, alignedCapX + viewW, docEnd)
                                wv.draw(c)
                            } finally {
                                c.restoreToCount(s2)
                            }
                        }
                    }
                }
                drawNs = SystemClock.elapsedRealtimeNanos() - t0
            } finally {
                isCapturingSoftware = false
                c.restoreToCount(saveCount)
            }
            slot.bitmap.prepareToDraw()
            true
        }.getOrDefault(false)

        if (!ok) return false

        lastDrawDurationNs = drawNs
        if (drawNs > DownscaleThresholdNs && captureScale > FastCaptureScale) {
            captureScale = FastCaptureScale
        } else if (drawNs in 1L..<UpscaleThresholdNs && !useBands && captureScale < HighCaptureScale) {
            captureScale = HighCaptureScale
        }

        slot.alignedCapX = alignedCapX
        slot.alignedCapY = alignedCapY
        slot.invScaleX = 1f / sx
        slot.invScaleY = 1f / sy
        slot.fullViewport = !useBands
        slot.valid = true
        activeSlot = nextIdx
        scrollX = curScrollX
        scrollY = curScrollY
        invalidateConsumers(updateTick = true)
        return true
    }

    fun drawSnapshotInto(scope: DrawScope, width: Float, height: Float) {
        scope.drawRect(solidSurface, size = Size(width, height))
        if (topBarColor != solidSurface && topBarHeightPx > 0) {
            scope.drawRect(topBarColor, size = Size(width, min(height, topBarHeightPx.toFloat())))
        }
        drawActiveImage(scope, topBarHeightPx.toFloat())
    }

    fun drawTopBarSliceInto(scope: DrawScope, width: Float, height: Float, showScrolledWeb: Boolean) {
        scope.drawRect(topBarColor, size = Size(width, height))
        if (showScrolledWeb) {
            scope.clipRect(0f, 0f, width, height) {
                drawActiveImage(this, height)
            }
        }
    }

    private fun drawActiveImage(scope: DrawScope, topOriginY: Float) {
        val s = if (!hasError && !isFullscreen) slots.getOrNull(activeSlot)?.takeIf { it.valid } else null
        if (s != null) {
            val dx = -(scrollX.toFloat() - s.alignedCapX)
            val dy = topOriginY - (scrollY.toFloat() - s.alignedCapY)
            scope.translate(dx, dy) {
                scale(s.invScaleX, s.invScaleY, Offset.Zero) {
                    drawImage(s.image)
                }
            }
        }
    }

    private fun resetTracking(clearView: Boolean) {
        if (frameScheduled) {
            choreographer.removeFrameCallback(frameCallback)
            frameScheduled = false
        }
        skippedSlowFrame = false
        handler.removeCallbacks(settleTask)
        if (glassScrolling) {
            glassScrolling = false
            GlassScroll.end()
        }
        if (clearView) {
            webView = null
        } else {
            invalidateConsumers(updateTick = true)
        }
    }

    fun dispose() {
        resetTracking(clearView = true)
        activeSlot = -1
        slots.fill(null)
    }
}

internal fun Modifier.browserWebBackdropSource(controller: BrowserWebBackdropController): Modifier =
    this then BrowserWebBackdropElement(controller)

private data class BrowserWebBackdropElement(val controller: BrowserWebBackdropController) :
    ModifierNodeElement<BrowserWebBackdropNode>() {
    override fun create(): BrowserWebBackdropNode = BrowserWebBackdropNode(controller)

    override fun update(node: BrowserWebBackdropNode) {
        if (node.controller === controller) return
        node.detachFromController()
        node.controller = controller
        controller.bindNode(node)
        node.syncCoordinates()
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() = run { name = "browserWebBackdropSource" }
}

internal class BrowserWebBackdropNode(var controller: BrowserWebBackdropController) :
    Modifier.Node(),
    DrawModifierNode,
    GlobalPositionAwareModifierNode {
    private var snapshotLayer: GraphicsLayer? = null
    private var lastCoordinates: LayoutCoordinates? = null

    override fun onAttach() {
        controller.bindNode(this)
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        lastCoordinates = coordinates
        syncCoordinates()
    }

    fun invalidateBackdropDraw() {
        if (isAttached) invalidateDraw()
    }

    fun syncCoordinates() {
        val coords = lastCoordinates?.takeIf { it.isAttached } ?: return
        (controller.backdrop.layer as? MochiLayerBackdrop)?.let {
            if (it.layerCoordinates !== coords) it.layerCoordinates = coords
        }
    }

    private fun releaseSnapshotLayer() {
        val layer = snapshotLayer ?: return
        val ctx = if (isAttached) requireGraphicsContext() else null
        (controller.backdrop.layer as? MochiLayerBackdrop)?.clearSourceLayer(layer, ctx)
        snapshotLayer = null
        ctx?.releaseGraphicsLayer(layer)
    }

    fun detachFromController() {
        controller.unbindNode(this)
        (controller.backdrop.layer as? MochiLayerBackdrop)?.let {
            if (it.layerCoordinates === lastCoordinates) it.layerCoordinates = null
        }
        releaseSnapshotLayer()
    }

    override fun onDetach() = detachFromController().also { lastCoordinates = null }

    override fun ContentDrawScope.draw() {
        controller.readDrawTick()
        val target = controller.backdrop.layer as? MochiLayerBackdrop
        if (!controller.enabled || target == null || size.width < 1f || size.height < 1f) {
            releaseSnapshotLayer()
            return drawContent()
        }
        syncCoordinates()
        val w = ceil(size.width).toInt()
        val h = ceil(size.height).toInt()
        val layer = snapshotLayer ?: requireGraphicsContext().createGraphicsLayer().also {
            snapshotLayer = it.apply { clip = true }
        }
        layer.record(IntSize(w, h)) { controller.drawSnapshotInto(this, size.width, size.height) }
        target.publishSource(layer, null, 0, 0f, 0f, 1f, 1f, this, layoutDirection, w.toFloat(), h.toFloat(), 0f)
        drawContent()
    }
}
