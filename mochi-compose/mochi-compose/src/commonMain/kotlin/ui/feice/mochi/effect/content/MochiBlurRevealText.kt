// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.LocalTextStyle
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.utils.drawFilteredLayer
import ui.feice.mochi.utils.smoothstep

/** 模糊揭示文字的切分粒度。 */
public enum class MochiBlurRevealUnit {
    /** 逐字显示。 */
    Character,

    /** 逐词显示。中文按连续的一段文字处理。 */
    Word,

    /** 逐行显示。 */
    Line,
}

/** 模糊揭示文字默认参数。 */
public object MochiBlurRevealDefaults {
    /** 揭示起点最大模糊半径。 */
    public val MaxBlur: Dp = 10.dp

    /** 揭示起点纵向微沉偏移。 */
    public val SlideOffset: Dp = 8.dp
}

/**
 * 逐字、逐词或逐行从模糊变清晰的文字，适合标题和欢迎语。正文大段使用会影响阅读。
 * 文字替换时用 [MochiBlurText]，持续增长的文字用 [MochiFlyInText]。
 *
 * @param text 要显示的文字。
 * @param visible 是否显示。改为 `false` 时文字重新变模糊并消失。
 * @param trigger 这个值变化时重新播放一次。
 * @param progress 用外部数值控制进度，范围 `0f` 到 `1f`，例如跟随滚动。传 `null` 时自动播放。
 * @param unit 按字、按词还是按行依次出现。
 * @param maxBlur 出现前的模糊半径。
 * @param slideOffset 出现前向下偏移的距离。
 * @param staggerMillis 相邻两个单位相隔多久出现，单位为毫秒。
 * @param color 文字颜色。
 * @param style 文字样式。
 * @param maxLines 最多显示几行。
 */
@Composable
public fun MochiBlurRevealText(
    text: String,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    trigger: Any = Unit,
    progress: (() -> Float)? = null,
    unit: MochiBlurRevealUnit = MochiBlurRevealUnit.Character,
    maxBlur: Dp = MochiBlurRevealDefaults.MaxBlur,
    slideOffset: Dp = MochiBlurRevealDefaults.SlideOffset,
    staggerMillis: Int = if (unit == MochiBlurRevealUnit.Line) 75 else 28,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    maxLines: Int = Int.MAX_VALUE,
) {
    // 换文案时保留旧层，让它从当前可见程度退出。重播和反向仍由各自的波前接管。
    MochiBlurCrossfade(
        targetState = text,
        modifier = modifier.clearAndSetSemantics { this.text = AnnotatedString(text) },
        transition = MochiBlurTransitions.Subtle,
        contentAlignment = Alignment.CenterStart,
    ) { shown ->
        RevealText(shown, visible, trigger, progress, unit, maxBlur, slideOffset, staggerMillis, color, style, maxLines)
    }
}

@Composable
private fun RevealText(
    text: String,
    visible: Boolean,
    trigger: Any,
    progress: (() -> Float)?,
    unit: MochiBlurRevealUnit,
    maxBlur: Dp,
    slideOffset: Dp,
    staggerMillis: Int,
    color: Color,
    style: TextStyle,
    maxLines: Int,
) {
    val ink = when {
        color != Color.Unspecified -> color
        style.color != Color.Unspecified -> style.color
        else -> LocalContentColor.current
    }
    val reduceMotion = mochiReduceMotion()
    val measurer = rememberTextMeasurer()
    var measuredMaxWidth by remember { mutableIntStateOf(Constraints.Infinity) }

    val layout = remember(text, style, ink, maxLines, measuredMaxWidth) {
        measurer.measure(
            text = text,
            style = style.copy(color = ink),
            maxLines = maxLines,
            overflow = TextOverflow.Clip,
            constraints = Constraints(maxWidth = measuredMaxWidth.coerceAtLeast(1)),
        )
    }
    val slices = remember(text, layout, unit) { buildSlices(text, layout, unit) }
    val driver = remember { RevealWaveDriver() }
    driver.ensureCapacity(slices.size, initialValue = if (visible && (reduceMotion || progress != null)) 1f else 0f)

    val currentVisible by rememberUpdatedState(visible)
    val currentReduce by rememberUpdatedState(reduceMotion)
    val currentStagger by rememberUpdatedState(staggerMillis)
    var frameTick by remember { mutableIntStateOf(0) }
    val lastTrigger = remember { arrayOf(trigger) }

    LaunchedEffect(visible, trigger, text, slices.size, reduceMotion, progress != null) {
        if (progress != null) return@LaunchedEffect
        val triggerChanged = lastTrigger[0] != trigger
        lastTrigger[0] = trigger

        if (currentReduce) {
            driver.snapAll(slices.size, if (currentVisible) 1f else 0f)
            frameTick++
            return@LaunchedEffect
        }

        if (triggerChanged && currentVisible && driver.anyVisible(slices.size)) {
            var prevNs = 0L
            while (driver.anyVisible(slices.size)) {
                val now = withFrameNanos { it }
                val dt = if (prevNs == 0L) 0.016f else ((now - prevNs) / 1e9f).coerceIn(1e-4f, 0.05f)
                prevNs = now
                driver.stepTowardZeroFast(slices.size, dt)
                frameTick++
            }
        }

        val count = slices.size
        if (count == 0) return@LaunchedEffect
        val effStaggerSec = if (count <= 1) {
            0f
        } else {
            min(currentStagger.coerceAtLeast(0) / 1000f, MaxTotalStaggerSeconds / (count - 1))
        }
        val waveOrigin = driver.computeWaveOrigin(count, currentVisible)
        var elapsed = 0f
        var prevNs = 0L
        while (true) {
            val now = withFrameNanos { it }
            if (currentReduce) {
                driver.snapAll(count, if (currentVisible) 1f else 0f)
                frameTick++
                break
            }
            val dt = if (prevNs == 0L) 0f else ((now - prevNs) / 1e9f).coerceIn(0f, 0.05f)
            prevNs = now
            elapsed += dt
            val done = driver.stepWave(
                count = count,
                targetVisible = currentVisible,
                waveOrigin = waveOrigin,
                elapsedSec = elapsed,
                staggerSec = effStaggerSec,
                dt = dt,
            )
            frameTick++
            if (done) break
        }
    }

    Spacer(
        modifier = Modifier
            .layout { measurable, constraints ->
                val targetMaxW = if (constraints.hasBoundedWidth) constraints.maxWidth else Constraints.Infinity
                if (measuredMaxWidth != targetMaxW) {
                    measuredMaxWidth = targetMaxW
                }
                val w = layout.size.width.coerceIn(constraints.minWidth, constraints.maxWidth)
                val h = layout.size.height.coerceIn(constraints.minHeight, constraints.maxHeight)
                val pl = measurable.measure(Constraints.fixed(w, h))
                layout(w, h) { pl.place(0, 0) }
            }
            .then(
                BlurRevealDrawElement(
                    layout = layout,
                    slices = slices,
                    color = ink,
                    maxBlur = maxBlur,
                    slideOffset = slideOffset,
                    staggerMillis = staggerMillis,
                    driver = driver,
                    externalProgress = progress,
                    tick = { frameTick },
                ),
            ),
    )
}

internal class TextSlice(val left: Float, val top: Float, val right: Float, val bottom: Float)

private fun buildSlices(text: String, layout: TextLayoutResult, unit: MochiBlurRevealUnit): List<TextSlice> {
    if (text.isEmpty() || layout.lineCount == 0) return emptyList()
    val w = layout.size.width.toFloat()
    if (unit == MochiBlurRevealUnit.Line) {
        return List(layout.lineCount) { line ->
            TextSlice(
                left = 0f,
                top = layout.getLineTop(line),
                right = w,
                bottom = layout.getLineBottom(line),
            )
        }
    }
    val out = ArrayList<TextSlice>(text.length)
    val len = layout.layoutInput.text.length
    if (unit == MochiBlurRevealUnit.Character) {
        var i = 0
        while (i < len) {
            val step = Character.charCount(text.codePointAt(i)).coerceAtMost(len - i)
            if (!text[i].isWhitespace()) {
                val box = layout.getBoundingBox(i)
                val line = layout.getLineForOffset(i)
                val top = min(box.top, layout.getLineTop(line))
                val bottom = max(box.bottom, layout.getLineBottom(line))
                if (box.right - box.left > 0.25f) {
                    out += TextSlice(box.left, top, box.right, bottom)
                }
            }
            i += step
        }
        return out
    }
    // Word 粒度：连续非空白拉丁/数字归为一词，CJK 表意文字按单字或紧邻词块切分
    var i = 0
    while (i < len) {
        if (text[i].isWhitespace()) {
            i++
            continue
        }
        val line = layout.getLineForOffset(i)
        var end = i + Character.charCount(text.codePointAt(i)).coerceAtMost(len - i)
        if (!isCjkCodePoint(text.codePointAt(i))) {
            while (end < len && !text[end].isWhitespace() && !isCjkCodePoint(text.codePointAt(end)) &&
                layout.getLineForOffset(end) == line
            ) {
                end += Character.charCount(text.codePointAt(end)).coerceAtMost(len - end)
            }
        }
        var minL = Float.MAX_VALUE
        var maxR = -Float.MAX_VALUE
        var k = i
        while (k < end) {
            val b = layout.getBoundingBox(k)
            if (b.right > b.left) {
                if (b.left < minL) minL = b.left
                if (b.right > maxR) maxR = b.right
            }
            k += Character.charCount(text.codePointAt(k)).coerceAtMost(end - k)
        }
        if (maxR > minL) {
            out += TextSlice(minL, layout.getLineTop(line), maxR, layout.getLineBottom(line))
        }
        i = end
    }
    return out
}

private fun isCjkCodePoint(cp: Int): Boolean = cp in 0x4E00..0x9FFF || cp in 0x3400..0x4DBF || cp in 0x3040..0x30FF

internal class RevealWaveDriver {
    var values: FloatArray = FloatArray(0)
        private set

    fun ensureCapacity(size: Int, initialValue: Float) {
        if (values.size >= size) return
        val next = FloatArray(max(size, values.size * 2))
        values.copyInto(next)
        for (i in values.size until next.size) next[i] = initialValue
        values = next
    }

    fun snapAll(count: Int, v: Float) {
        ensureCapacity(count, v)
        for (i in 0 until count) values[i] = v
    }

    fun anyVisible(count: Int): Boolean {
        val n = min(count, values.size)
        for (i in 0 until n) if (values[i] > 0.02f) return true
        return false
    }

    fun stepTowardZeroFast(count: Int, dt: Float) {
        val n = min(count, values.size)
        val step = dt / 0.14f
        for (i in 0 until n) {
            values[i] = (values[i] - step).coerceAtLeast(0f)
        }
    }

    fun computeWaveOrigin(count: Int, targetVisible: Boolean): Int {
        ensureCapacity(count, if (targetVisible) 0f else 1f)
        return if (targetVisible) {
            (0 until count).firstOrNull { values[it] < 0.99f } ?: 0
        } else {
            (count - 1 downTo 0).firstOrNull { values[it] > 0.01f } ?: 0
        }
    }

    fun stepWave(count: Int, targetVisible: Boolean, waveOrigin: Int, elapsedSec: Float, staggerSec: Float, dt: Float): Boolean {
        ensureCapacity(count, if (targetVisible) 0f else 1f)
        var allDone = true
        for (i in 0 until count) {
            val delay = if (targetVisible) {
                max(0, i - waveOrigin) * staggerSec
            } else {
                max(0, waveOrigin - i) * staggerSec * 0.5f
            }
            if (elapsedSec < delay) {
                allDone = false
                continue
            }
            val cur = values[i]
            if (targetVisible) {
                if (cur < 0.999f) {
                    // 一阶平滑逼近 + 定速保底，确保精确收敛到 1f
                    val next = cur + (1f - cur) * (1f - exp(-dt / SliceTauSeconds)) + dt * 0.45f
                    values[i] = next.coerceAtMost(1f)
                    if (values[i] < 0.999f) allDone = false
                }
            } else {
                if (cur > 0.001f) {
                    val next = cur * exp(-dt / (SliceTauSeconds * 0.75f)) - dt * 0.55f
                    values[i] = next.coerceAtLeast(0f)
                    if (values[i] > 0.001f) allDone = false
                }
            }
        }
        return allDone
    }
}

private data class BlurRevealDrawElement(
    val layout: TextLayoutResult,
    val slices: List<TextSlice>,
    val color: Color,
    val maxBlur: Dp,
    val slideOffset: Dp,
    val staggerMillis: Int,
    val driver: RevealWaveDriver,
    val externalProgress: (() -> Float)?,
    val tick: () -> Int,
) : ModifierNodeElement<BlurRevealDrawNode>() {
    override fun create(): BlurRevealDrawNode = BlurRevealDrawNode(
        layout, slices, color, maxBlur, slideOffset, staggerMillis, driver, externalProgress, tick,
    )

    override fun update(node: BlurRevealDrawNode) {
        node.layout = layout
        node.slices = slices
        node.color = color
        node.maxBlur = maxBlur
        node.slideOffset = slideOffset
        node.staggerMillis = staggerMillis
        node.driver = driver
        node.externalProgress = externalProgress
        node.tick = tick
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiBlurRevealText"
    }
}

private class BlurRevealDrawNode(
    var layout: TextLayoutResult,
    var slices: List<TextSlice>,
    var color: Color,
    var maxBlur: Dp,
    var slideOffset: Dp,
    var staggerMillis: Int,
    var driver: RevealWaveDriver,
    var externalProgress: (() -> Float)?,
    var tick: () -> Int,
) : Modifier.Node(),
    DrawModifierNode {
    private val bucketLayers = arrayOfNulls<GraphicsLayer>(BucketCount)
    private val bucketEffects = arrayOfNulls<RenderEffect>(BucketCount)
    private val bucketRadii = FloatArray(BucketCount) { -1f }
    private val sliceProgress = FloatArray(256)
    private var scratchProgress = sliceProgress

    private fun progressArray(n: Int): FloatArray {
        if (scratchProgress.size < n) {
            scratchProgress = FloatArray(max(n, scratchProgress.size * 2))
        }
        return scratchProgress
    }

    private fun releaseBuckets() {
        val ctx = if (isAttached) requireGraphicsContext() else null
        for (i in 0 until BucketCount) {
            bucketLayers[i]?.let { ctx?.releaseGraphicsLayer(it) }
            bucketLayers[i] = null
        }
    }

    override fun onDetach() {
        releaseBuckets()
        for (i in 0 until BucketCount) {
            bucketEffects[i] = null
            bucketRadii[i] = -1f
        }
    }

    override fun ContentDrawScope.draw() {
        tick()
        val count = slices.size
        if (count == 0 || size.width < 1f || size.height < 1f) {
            releaseBuckets()
            return
        }
        val uArr = progressArray(count)
        val ext = externalProgress?.invoke()?.coerceIn(0f, 1f)
        var allSettled = true
        var allHidden = true
        if (ext != null) {
            val spread = if (count <= 1) 0f else min(0.65f, (count - 1) * 0.045f)
            val span = 1f - spread
            for (i in 0 until count) {
                val start = if (count <= 1) 0f else spread * (i.toFloat() / (count - 1))
                val u = ((ext - start) / span.coerceAtLeast(1e-3f)).coerceIn(0f, 1f)
                val eased = smoothstep(0f, 1f, u)
                uArr[i] = eased
                if (eased < 0.995f) allSettled = false
                if (eased > 0.005f) allHidden = false
            }
        } else {
            val vals = driver.values
            for (i in 0 until count) {
                val raw = if (i < vals.size) vals[i].coerceIn(0f, 1f) else 1f
                uArr[i] = raw
                if (raw < 0.995f) allSettled = false
                if (raw > 0.005f) allHidden = false
            }
        }

        if (allSettled) {
            releaseBuckets()
            drawText(layout, color = color)
            return
        }
        if (allHidden) {
            releaseBuckets()
            return
        }

        val slidePx = slideOffset.toPx()
        val canBlur = MochiGraphics.blur && maxBlur.toPx() * MochiGraphics.blurScale >= 0.75f
        val maxBlurPx = if (canBlur) maxBlur.toPx() * MochiGraphics.blurScale else 0f
        val bleed = 4.dp.toPx()

        // 1. 直接在主画布上绘制所有已落定清晰的切片（零离屏开销）
        for (i in 0 until count) {
            if (uArr[i] >= 0.995f) {
                val s = slices[i]
                clipRect(s.left - 1f, s.top - bleed, s.right + 1f, s.bottom + bleed) {
                    drawText(layout, color = color)
                }
            }
        }

        // 2. 模糊不可用时：逐切片做上浮与透明度淡入，不建模糊图层
        if (!canBlur) {
            releaseBuckets()
            for (i in 0 until count) {
                val u = uArr[i]
                if (u <= 0.005f || u >= 0.995f) continue
                val s = slices[i]
                val a = smoothstep(0f, 0.78f, u)
                val dy = slidePx * (1f - u)
                translate(0f, dy) {
                    clipRect(s.left - 1f, s.top - bleed, s.right + 1f, s.bottom + bleed) {
                        drawText(layout, color = color.copy(alpha = color.alpha * a))
                    }
                }
            }
            return
        }

        // 3. 将过渡中的切片按模糊半径归入 6 个共享 GraphicsLayer 桶合批渲染
        val ctx = requireGraphicsContext()
        val padPx = ceil(maxBlurPx * 2f + slidePx + bleed).toInt().coerceAtLeast(4)
        val layerW = ceil(size.width).toInt() + padPx * 2
        val layerH = ceil(size.height).toInt() + padPx * 2

        for (b in 0 until BucketCount) {
            val fracMin = b.toFloat() / BucketCount
            val fracMax = (b + 1).toFloat() / BucketCount
            var hasAny = false
            for (i in 0 until count) {
                val u = uArr[i]
                if (u <= 0.005f || u >= 0.995f) continue
                val hidden = 1f - u
                val inBucket = if (b == BucketCount - 1) hidden >= fracMin else (hidden >= fracMin && hidden < fracMax)
                if (inBucket) {
                    hasAny = true
                    break
                }
            }
            if (!hasAny) continue

            val midFrac = (b + 0.5f) / BucketCount
            val radiusPx = (maxBlurPx * midFrac.pow(1.1f)).coerceAtLeast(0.8f)
            val qRadius = (radiusPx * 2f).roundToInt() * 0.5f
            val layer = bucketLayers[b] ?: ctx.createGraphicsLayer().also {
                it.compositingStrategy = CompositingStrategy.Auto
                bucketLayers[b] = it
            }
            val eff = if (qRadius == bucketRadii[b] && bucketEffects[b] != null) {
                bucketEffects[b]!!
            } else {
                layerBlurEffect(qRadius, qRadius, TileMode.Decal).also {
                    bucketEffects[b] = it
                    bucketRadii[b] = qRadius
                }
            }
            layer.record(IntSize(layerW, layerH)) {
                translate(padPx.toFloat(), padPx.toFloat()) {
                    for (i in 0 until count) {
                        val u = uArr[i]
                        if (u <= 0.005f || u >= 0.995f) continue
                        val hidden = 1f - u
                        val inBucket = if (b == BucketCount - 1) hidden >= fracMin else (hidden >= fracMin && hidden < fracMax)
                        if (!inBucket) continue
                        val s = slices[i]
                        val a = smoothstep(0f, 0.72f, u)
                        val dy = slidePx * hidden
                        translate(0f, dy) {
                            clipRect(s.left - 1f, s.top - bleed, s.right + 1f, s.bottom + bleed) {
                                drawText(layout, color = color.copy(alpha = color.alpha * a))
                            }
                        }
                    }
                }
            }
            translate(-padPx.toFloat(), -padPx.toFloat()) {
                drawFilteredLayer(layer, eff)
            }
        }
    }
}

private const val BucketCount = 6
private const val SliceTauSeconds = 0.095f
private const val MaxTotalStaggerSeconds = 0.56f
