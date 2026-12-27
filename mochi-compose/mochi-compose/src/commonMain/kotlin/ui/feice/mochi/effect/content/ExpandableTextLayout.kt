// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import ui.feice.mochi.effect.mask.MochiSmoothGradient
import ui.feice.mochi.effect.mask.smoothAlphaMaskGradient
import ui.feice.mochi.list.ListCardClip

/** 展开进度和最近一次排版。高度、淡出和操作文字都由 [progress] 一个值决定，所以同时开始、同时停下。 */
@Stable
internal class ExpandableTextState(expanded: Boolean) {
    val progress = Animatable(if (expanded) 1f else 0f)

    /** 文字超出行数时的排版，没有超出时为 `null`。测量时写入，只在绘制和语义里读取。 */
    var plan by mutableStateOf<ExpandableTextPlan?>(null)

    var textLayout: TextLayoutResult? = null
        private set

    val onTextLayout: (TextLayoutResult) -> Unit = { textLayout = it }

    // 协程取消时 Animatable 会把速度清零，逐帧记下来，反向时接着用
    private var velocity = 0f

    fun hasHiddenLink(text: AnnotatedString): Boolean {
        val visibleEnd = plan?.visibleEnd ?: return false
        if (visibleEnd >= text.length) return false
        return text.getLinkAnnotations(visibleEnd, text.length).any { it.start >= visibleEnd }
    }

    suspend fun animate(
        expanded: Boolean,
        reduceMotion: Boolean,
        spec: FiniteAnimationSpec<Float>,
        requester: BringIntoViewRequester,
        card: ListCardClip?,
    ) {
        val target = if (expanded) 1f else 0f
        if (progress.value == target) {
            velocity = 0f
            return
        }
        val current = plan
        if (current == null) {
            velocity = 0f
            progress.snapTo(target)
            return
        }
        // 列表卡片自己也有高度动画，这段时间让它直接跟随
        card?.let { it.heightAnimations++ }
        try {
            coroutineScope {
                // 从长文字的末尾收起时，开头可能在屏幕外，把留下的几行带回来
                val reveal = if (expanded) {
                    null
                } else {
                    launch { requester.bringIntoView(Rect(0f, 0f, current.width.toFloat(), current.collapsedHeight.toFloat())) }
                }
                if (reduceMotion) {
                    // 先滚到位再收起，否则这一项会直接离开屏幕，来不及滚动
                    reveal?.join()
                    progress.snapTo(target)
                } else {
                    progress.animateTo(target, spec, initialVelocity = velocity) {
                        this@ExpandableTextState.velocity = this.velocity
                    }
                }
                velocity = 0f
            }
            // 最后一帧的高度排完，再把动画交还给卡片
            withFrameNanos { }
        } finally {
            card?.let { it.heightAnimations-- }
        }
    }
}

/**
 * 一次排版里所有位置，单位为像素，坐标以整个组件的左上角为原点。
 *
 * [maskEdge] 是正文必须完全让开的位置，向正文一侧再经过 [fade] 的距离恢复清晰。末行够短、不用让开时 [masked] 为 `false`。
 */
internal data class ExpandableTextPlan(
    val width: Int,
    val textLeft: Int,
    val textHeight: Int,
    val collapsedHeight: Int,
    val expandedHeight: Int,
    val lineTop: Float,
    val lineHeight: Float,
    val rtl: Boolean,
    val masked: Boolean,
    val maskEdge: Float,
    val fade: Float,
    val expandLabel: TextLayoutResult,
    val expandOffset: Offset,
    val collapseLabel: TextLayoutResult,
    val collapseOffset: Offset,
    val visibleEnd: Int,
) {
    fun heightAt(progress: Float): Int = (collapsedHeight + (expandedHeight - collapsedHeight) * progress.coerceIn(0f, 1f)).roundToInt()

    /** 高度变化时底边的淡出长度。从收起高度以下才开始，已经显示的几行不受影响；全部露出时回到 0。 */
    fun edgeFadeAt(height: Int): Float =
        minOf(lineHeight, (height - collapsedHeight).toFloat(), (textHeight - height).toFloat()).coerceAtLeast(0f)
}

/** 根据完整排版算出收起和展开两种位置。没有超出 [collapsedLines] 行时返回 `null`。 */
internal fun expandableTextPlan(
    text: TextLayoutResult,
    expandLabel: TextLayoutResult,
    collapseLabel: TextLayoutResult,
    collapsedLines: Int,
    minWidth: Int,
    maxWidth: Int,
): ExpandableTextPlan? {
    if (text.lineCount <= collapsedLines) return null
    val line = collapsedLines - 1
    val lastLine = text.lineCount - 1
    val textWidth = text.size.width
    val textHeight = text.size.height
    val lineTop = text.getLineTop(line)
    val lineBottom = text.getLineBottom(line)
    val lineHeight = lineBottom - lineTop

    fun isRtl(index: Int) = text.getParagraphDirection(text.getLineStart(index)) == ResolvedTextDirection.Rtl

    // 从正文起始边到这一行末尾的距离。空行没有文字，也就不需要间隔
    fun textEnd(index: Int, rtl: Boolean): Float {
        val extent = if (rtl) textWidth - text.getLineLeft(index) else text.getLineRight(index)
        return if (extent > 0.5f) extent + lineHeight * LabelGap else 0f
    }

    val rtl = isRtl(line)
    val lastRtl = isRtl(lastLine)
    val collapsedNeed = textEnd(line, rtl) + expandLabel.size.width
    val expandedNeed = textEnd(lastLine, lastRtl) + collapseLabel.size.width
    val sameLine = expandedNeed <= maxWidth
    val width = maxOf(
        textWidth.toFloat(),
        minOf(collapsedNeed, maxWidth.toFloat()),
        if (sameLine) expandedNeed else collapseLabel.size.width.toFloat(),
    ).let { ceil(it).toInt() }.coerceIn(minWidth, maxWidth)
    val textLeft = if (rtl) width - textWidth else 0

    fun labelX(end: Float, label: TextLayoutResult, rtl: Boolean): Float {
        val room = (width - label.size.width).coerceAtLeast(0).toFloat()
        val x = if (rtl) textLeft + textWidth - end - label.size.width else textLeft + end
        return x.coerceIn(0f, room).roundToInt().toFloat()
    }

    val masked = collapsedNeed > width + 0.5f
    val expandOffset = Offset(
        labelX(textEnd(line, rtl), expandLabel, rtl),
        text.getLineBaseline(line) - expandLabel.firstBaseline,
    )
    val lastBaseline = text.getLineBaseline(lastLine)
    val collapseOffset = if (sameLine) {
        Offset(labelX(textEnd(lastLine, lastRtl), collapseLabel, lastRtl), lastBaseline - collapseLabel.firstBaseline)
    } else {
        // 末行放不下时像正文一样换到下一行开头，行距也与正文相同
        val nextBaseline = lastBaseline + (lastBaseline - text.getLineBaseline(lastLine - 1))
        Offset(labelX(0f, collapseLabel, lastRtl), maxOf(textHeight.toFloat(), nextBaseline - collapseLabel.firstBaseline))
    }
    val gap = lineHeight * LabelGap
    return ExpandableTextPlan(
        width = width,
        textLeft = textLeft,
        textHeight = textHeight,
        collapsedHeight = ceil(lineBottom).toInt().coerceAtMost(textHeight),
        expandedHeight = if (sameLine) textHeight else ceil(collapseOffset.y + collapseLabel.size.height).toInt(),
        lineTop = lineTop,
        lineHeight = lineHeight,
        rtl = rtl,
        masked = masked,
        maskEdge = if (rtl) expandOffset.x + expandLabel.size.width + gap else expandOffset.x - gap,
        fade = lineHeight * FadeLength,
        expandLabel = expandLabel,
        expandOffset = expandOffset,
        collapseLabel = collapseLabel,
        collapseOffset = collapseOffset,
        visibleEnd = text.getLineEnd(line),
    )
}

/**
 * 正文始终按全文排版，只改变露出的高度，所以展开和收起时已有的文字不会重新换行或移动。
 * 「展开」和「收起」的宽度由 [measurer] 量出，两种状态的位置在第一帧就都确定。
 */
internal data class ExpandableTextMeasurePolicy(
    val state: ExpandableTextState,
    val measurer: TextMeasurer,
    val text: AnnotatedString,
    val textStyle: TextStyle,
    val labelStyle: TextStyle,
    val expandLabel: String,
    val collapseLabel: String,
    val collapsedLines: Int,
    val expanded: Boolean,
) : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val body = measurables[0].measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
        val plan = state.textLayout?.let { planFor(it, constraints.minWidth, constraints.maxWidth) }
        state.plan = plan
        if (plan == null) {
            return layout(constraints.constrainWidth(body.width), constraints.constrainHeight(body.height)) { body.place(0, 0) }
        }
        val label = if (expanded) plan.collapseLabel else plan.expandLabel
        val offset = if (expanded) plan.collapseOffset else plan.expandOffset
        val action = measurables[1].measure(Constraints.fixed(label.size.width, label.size.height))
        val visible = plan.heightAt(state.progress.value)
        val height = constraints.constrainHeight(visible)
        return layout(plan.width, height) {
            val shown = minOf(visible, height)
            if (shown < plan.textHeight) {
                // 同时裁掉看不见的链接，点击不会落到组件外面
                val shape = VisibleLinesShape(shown.toFloat(), plan.lineHeight)
                body.placeWithLayer(plan.textLeft, 0) {
                    clip = true
                    this.shape = shape
                }
            } else {
                body.place(plan.textLeft, 0)
            }
            // 刚展开时「收起」还没露出来，点击区先贴着底边，不伸到下面的内容上
            val top = minOf(offset.y.roundToInt(), shown - label.size.height).coerceAtLeast(0)
            action.place(offset.x.roundToInt(), top)
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        measurables[0].minIntrinsicWidth(height)

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        measurables[0].maxIntrinsicWidth(height)

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int = heightFor(width)

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int = heightFor(width)

    private fun heightFor(width: Int): Int {
        val layout = measurer.measure(text, textStyle, constraints = Constraints(maxWidth = width))
        return planFor(layout, 0, width)?.heightAt(state.progress.value) ?: layout.size.height
    }

    private fun planFor(layout: TextLayoutResult, minWidth: Int, maxWidth: Int): ExpandableTextPlan? {
        if (layout.lineCount <= collapsedLines) return null
        return expandableTextPlan(layout, label(expandLabel, maxWidth), label(collapseLabel, maxWidth), collapsedLines, minWidth, maxWidth)
    }

    private fun label(value: String, maxWidth: Int): TextLayoutResult = measurer.measure(
        text = value,
        style = labelStyle,
        overflow = TextOverflow.Ellipsis,
        softWrap = false,
        maxLines = 1,
        constraints = Constraints(maxWidth = maxWidth),
    )
}

/** 只在底边裁切。左右和上方留出余量，斜体等略微伸出排版边界的笔画保持完整。 */
private data class VisibleLinesShape(val height: Float, val overhang: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rectangle(Rect(-overhang, -overhang, size.width + overhang, height))
}

/**
 * 画正文。收起时末行尾部淡出，给「展开」让开位置；高度变化时新露出的文字在底边逐渐显现。
 * 只对这两小块开离屏层，其余文字直接绘制。擦除的是文字自身，下面是什么底色都成立。
 */
internal fun ContentDrawScope.drawExpandableBody(plan: ExpandableTextPlan?, progress: Float) {
    if (plan == null || progress >= 1f) {
        drawContent()
        return
    }
    val height = plan.heightAt(progress)
    val edgeFade = plan.edgeFadeAt(height)
    val tailFade = if (plan.masked) 1f - MochiSmoothGradient.smoothstep((progress - TailStart) / (1f - TailStart)) else 0f
    val left = -plan.lineHeight
    val right = size.width + plan.lineHeight
    val solidBottom = floor(height - edgeFade)

    if (tailFade > 0f) {
        val edge = plan.maskEdge - plan.textLeft
        val top = floor(plan.lineTop)
        val bottom = plan.collapsedHeight.toFloat()
        val tail = if (plan.rtl) {
            Rect(left, top, ceil(edge + plan.fade), bottom)
        } else {
            Rect(floor(edge - plan.fade), top, right, bottom)
        }
        clipRect(left, left, right, solidBottom) {
            clipRect(tail.left, tail.top, tail.right, tail.bottom, ClipOp.Difference) {
                this@drawExpandableBody.drawContent()
            }
        }
        val brush = if (plan.rtl) {
            smoothAlphaMaskGradient(vertical = false, solidFirst = true, from = edge, to = edge + plan.fade)
        } else {
            smoothAlphaMaskGradient(vertical = false, solidFirst = false, from = edge - plan.fade, to = edge)
        }
        drawErased(tail) { drawRect(brush, tail.topLeft, tail.size, alpha = tailFade, blendMode = BlendMode.DstOut) }
    } else {
        clipRect(left, left, right, solidBottom) { this@drawExpandableBody.drawContent() }
    }

    if (edgeFade > 0f) {
        val strip = Rect(left, solidBottom, right, height.toFloat())
        val brush = smoothAlphaMaskGradient(vertical = true, solidFirst = false, from = height - edgeFade, to = height.toFloat())
        drawErased(strip) { drawRect(brush, strip.topLeft, strip.size, blendMode = BlendMode.DstOut) }
    }
}

private inline fun ContentDrawScope.drawErased(area: Rect, crossinline erase: DrawScope.() -> Unit) {
    clipRect(area.left, area.top, area.right, area.bottom) {
        val canvas = drawContext.canvas
        canvas.saveLayer(area, Paint())
        try {
            this@drawErased.drawContent()
            erase()
        } finally {
            canvas.restore()
        }
    }
}

/** 画「展开」和「收起」。旧的先让开，新的再出现，位置都不移动。 */
internal fun DrawScope.drawExpandableLabels(plan: ExpandableTextPlan, progress: Float, color: Color, pressScale: Float) {
    val expandAlpha = 1f - MochiSmoothGradient.smoothstep(progress / LabelSwap)
    val collapseAlpha = MochiSmoothGradient.smoothstep((progress - LabelSwap) / (1f - LabelSwap))
    if (expandAlpha > 0f) drawLabel(plan.expandLabel, plan.expandOffset, color, expandAlpha, pressScale)
    if (collapseAlpha <= 0f) return
    if (progress >= 1f) {
        drawLabel(plan.collapseLabel, plan.collapseOffset, color, collapseAlpha, pressScale)
    } else {
        clipRect(-plan.lineHeight, -plan.lineHeight, size.width + plan.lineHeight, plan.heightAt(progress).toFloat()) {
            drawLabel(plan.collapseLabel, plan.collapseOffset, color, collapseAlpha, pressScale)
        }
    }
}

private fun DrawScope.drawLabel(label: TextLayoutResult, offset: Offset, color: Color, alpha: Float, pressScale: Float) {
    val center = Offset(offset.x + label.size.width / 2f, offset.y + label.size.height / 2f)
    scale(pressScale, pivot = center) { drawText(label, color = color, topLeft = offset, alpha = alpha) }
}

/** 正文与操作文字的间隔，相对行高，随字号一起变大。 */
private const val LabelGap = 0.3f

/** 末行淡出的长度，相对行高，约两个汉字。 */
private const val FadeLength = 1.5f

/** 「展开」淡出到一半以后，被它挡住的正文才开始显现。 */
private const val TailStart = 0.25f

/** 进度过半时「展开」已经消失，「收起」开始出现。 */
private const val LabelSwap = 0.5f
