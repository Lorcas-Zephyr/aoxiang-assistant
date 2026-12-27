// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass.engine

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import com.kyant.backdrop.Backdrop
import java.util.IdentityHashMap
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import ui.feice.mochi.effect.glass.GlassScroll
import ui.feice.mochi.effect.glass.MochiLayerBackdrop
import ui.feice.mochi.effect.glass.SolidColorBackdrop
import ui.feice.mochi.effect.glass.resolveSharedBackdrop
import ui.feice.mochi.effect.glass.resolveUnderTint
import ui.feice.mochi.utils.HostView
import ui.feice.mochi.utils.SystemClock

// 取样与图层回放都留在当前场景的渲染线程，状态按线程分开。
private class SamplingWindows {
    val windows = IdentityHashMap<WindowInfo, WindowSamples>()
    var moving = false
    var settleUntil = 0L
}

private val localWindows = object : ThreadLocal<SamplingWindows>() {
    override fun initialValue(): SamplingWindows = SamplingWindows()
}

@Suppress("SuspiciousCompositionLocalModifierRead")
internal actual fun CompositionLocalConsumerModifierNode.registerSampleSource(source: MochiLayerBackdrop, bottom: Boolean): (() -> Unit)? {
    val window = currentValueOf(LocalWindowInfo)
    val windows = localWindows.get()!!.windows
    val samples = windows.getOrPut(window) { WindowSamples() }
    val entry = SampleSource(source, bottom)
    samples.sources.add(entry)
    return {
        samples.sources.remove(entry)
        if (samples.sources.isEmpty()) {
            windows.remove(window)
            samples.close()
        }
    }
}

internal actual object WindowLumaCopy {
    actual val available: Boolean = true

    actual fun onMotionStateChanged(active: Boolean) {
        val state = localWindows.get()!!
        state.moving = active
        if (!active) {
            state.settleUntil = SystemClock.uptimeMillis() + 180L
            for (window in state.windows.values) window.invalidate()
        }
    }

    private fun samples(view: HostView): WindowSamples? {
        val state = localWindows.get()!!
        if (state.moving || GlassScroll.active || SystemClock.uptimeMillis() < state.settleUntil) return null
        return state.windows[view.window]
    }

    actual fun requestLuma(
        view: HostView,
        outer: SampleBounds,
        inner: SampleBounds,
        target: LiquidLumaSampler,
        face: Backdrop,
        coordinates: LayoutCoordinates,
    ) {
        target.luma = null
        if (!coordinates.isAttached) return
        val tint = face.resolveUnderTint(coordinates)
        val solid = (face as? SolidColorBackdrop)?.color?.invoke()
            ?: tint.takeIf { it != Color.Unspecified && it.alpha >= 0.999f }
        if (solid != null && solid != Color.Unspecified && solid.alpha >= 0.999f) {
            target.luma = quantizedLuma(solid.red, solid.green, solid.blue)
            return
        }
        val window = samples(view) ?: return
        val source = face.resolveSharedBackdrop(coordinates) ?: return
        val entry = window.sources.firstOrNull { it.source === source } ?: return
        val area = source.sampleRect(outer.toRect()) ?: return
        val exclude = source.sampleRect(inner.toRect()) ?: IntRect.Zero
        target.luma = window.sample(entry, area, exclude, tint)?.luma
    }

    actual fun requestColor(view: HostView, rect: IntRect, target: BackdropSampler) {
        if (target.isReleased) return
        target.average = null
        val window = samples(view) ?: return
        // 标签栏只提供窗口坐标。优先用专门录制的底部条带，不把上层透镜或其他窗口当成页面。
        var selected: SampleSource? = null
        var area = IntRect.Zero
        var ambiguous = false
        for (entry in window.sources) {
            val previous = selected
            if (previous != null && (previous.source === entry.source || (previous.bottom && !entry.bottom))) continue
            val local = entry.source.sampleRect(rect, requireCoverage = true) ?: continue
            if (previous != null && previous.bottom == entry.bottom) {
                ambiguous = true
                continue
            }
            selected = entry
            area = local
            ambiguous = false
        }
        if (ambiguous) return
        target.average = window.sample(selected ?: return, area, null, Color.Unspecified)?.color
    }
}

private fun SampleBounds.toRect() = IntRect(left, top, right, bottom)

private fun MochiLayerBackdrop.sampleRect(rect: IntRect, requireCoverage: Boolean = false): IntRect? {
    val coords = layerCoordinates?.takeIf { it.isAttached } ?: return null
    if (graphicsLayer?.isReleased != false || sourceWidth <= 0f || sourceHeight <= 0f) return null
    val start = coords.windowToLocal(Offset(rect.left.toFloat(), rect.top.toFloat()))
    val end = coords.windowToLocal(Offset(rect.right.toFloat(), rect.bottom.toFloat()))
    if (!start.x.isFinite() || !start.y.isFinite() || !end.x.isFinite() || !end.y.isFinite()) return null
    val l = floor(minOf(start.x, end.x)).toInt()
    val t = floor(minOf(start.y, end.y) - captureOffsetY).toInt()
    val r = ceil(maxOf(start.x, end.x)).toInt()
    val b = ceil(maxOf(start.y, end.y) - captureOffsetY).toInt()
    val w = sourceWidth.toInt()
    val h = sourceHeight.toInt()
    if (requireCoverage && (l < -1 || t < -1 || r > w + 1 || b > h + 1)) return null
    val result = IntRect(maxOf(0, l), maxOf(0, t), minOf(w, r), minOf(h, b))
    return result.takeIf { it.right > it.left && it.bottom > it.top }
}

private class SampleSource(val source: MochiLayerBackdrop, val bottom: Boolean) {
    val cache = LinkedHashMap<Region, Sample>()
}

private data class Region(val area: IntRect, val exclude: IntRect?, val background: Color, val tint: Color)

private class Sample(val generation: Int, val time: Long, val color: Color?, val luma: Float?)

private class WindowSamples {
    val sources = ArrayList<SampleSource>()
    private var raster: SampleRaster? = null
    private val onScroll: () -> Unit = { if (!GlassScroll.active) invalidate() }

    init {
        GlassScroll.watch(onScroll)
    }

    fun invalidate() {
        for (entry in sources) entry.cache.clear()
    }

    fun close() {
        GlassScroll.unwatch(onScroll)
        raster?.close()
        raster = null
    }

    fun sample(entry: SampleSource, area: IntRect, exclude: IntRect?, tint: Color): Sample? {
        val source = entry.source
        val region = Region(area, exclude, source.currentBackgroundColor(), tint)
        val now = SystemClock.uptimeMillis()
        val cache = entry.cache
        val last = cache[region]
        if (last != null) {
            // 标签栏由事件触发，给同一轮投票复用结果。亮度轮询只在源内容变化后重新取样。
            val age = now - last.time
            if (exclude == null) {
                if (age < 150L || (last.generation == source.sourceGeneration && age < 500L)) return last
            } else if (last.generation == source.sourceGeneration || age < 1200L) {
                return last
            }
        }
        val buffer = raster ?: SampleRaster().also { raster = it }
        val value = buffer.read(source, region, now)
        if (last == null && cache.size >= 16) cache.remove(cache.keys.first())
        cache[region] = value
        return value
    }
}

private fun quantizedLuma(red: Float, green: Float, blue: Float): Float =
    ((0.2126f * red + 0.7152f * green + 0.0722f * blue) * 32f).roundToInt() / 32f

// 只重放被取样的区域。Canvas 直接以 CPU 位图为目标，不对源图层调用 toImageBitmap。
private class SampleRaster {
    private val bitmap = Bitmap().apply { check(allocN32Pixels(64, 48)) }
    private val canvas = Canvas(bitmap)
    private val target = canvas.asComposeCanvas()
    private val image = bitmap.asComposeImageBitmap()
    private val pixels = IntArray(64 * 48)
    private val scope = CanvasDrawScope()
    private val density = Density(1f)

    fun close() {
        canvas.close()
        bitmap.close()
    }

    fun read(source: MochiLayerBackdrop, region: Region, now: Long): Sample {
        val area = region.area
        val exclude = region.exclude
        val w = minOf(area.width, if (exclude == null) 64 else 48)
        val h = minOf(area.height, if (exclude == null) 8 else 48)
        val sx = w.toFloat() / area.width
        val sy = h.toFloat() / area.height
        bitmap.erase(0)
        scope.draw(density, LayoutDirection.Ltr, target, Size(w.toFloat(), h.toFloat())) {
            clipRect {
                scale(sx, sy, Offset.Zero) {
                    translate(-area.left.toFloat(), -area.top.toFloat()) {
                        source.drawBackdropContent(this, source.sourceWidth, source.sourceHeight)
                    }
                }
                if (region.tint != Color.Unspecified && region.tint.alpha > 0f) drawRect(region.tint)
            }
        }
        image.readPixels(pixels, width = w, height = h, stride = w)
        var red = 0f
        var green = 0f
        var blue = 0f
        var weight = 0f
        var ring = 0f
        var ringWeight = 0f
        var all = 0f
        for (y in 0 until h) {
            val py = area.top + (y + 0.5f) / sy
            for (x in 0 until w) {
                val argb = pixels[y * w + x]
                val alpha = (argb ushr 24) / 255f
                if (alpha == 0f) continue
                val r = (argb shr 16 and 255) / 255f
                val g = (argb shr 8 and 255) / 255f
                val b = (argb and 255) / 255f
                weight += alpha
                if (exclude == null) {
                    red += r * alpha
                    green += g * alpha
                    blue += b * alpha
                } else {
                    val luma = quantizedLuma(r, g, b) * alpha
                    all += luma
                    val px = area.left + (x + 0.5f) / sx
                    if (px >= exclude.left && px < exclude.right && py >= exclude.top && py < exclude.bottom) continue
                    ring += luma
                    ringWeight += alpha
                }
            }
        }
        val color = if (weight > 0f && exclude == null) Color(red / weight, green / weight, blue / weight) else null
        val luma = when {
            exclude == null || weight == 0f -> null
            ringWeight > 0f -> ring / ringWeight
            else -> all / weight
        }
        return Sample(source.sourceGeneration, now, color, luma)
    }
}
