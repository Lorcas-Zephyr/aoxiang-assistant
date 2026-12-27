// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.exp
import kotlin.math.roundToInt
import ui.feice.mochi.effect.glass.GlassScrollWhile
import ui.feice.mochi.effect.mask.MochiSmoothGradient
import ui.feice.mochi.effect.mask.colorManagedGradient
import ui.feice.mochi.effect.mask.gradientStopColor
import ui.feice.mochi.effect.mask.mochiScrollFadeMask as maskScrollFade
import ui.feice.mochi.theme.LocalMochiColorScheme
import ui.feice.mochi.theme.LocalMochiMaterials
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiTopBarStyle
import ui.feice.mochi.utils.bakesOffscreenSnapshots
import ui.feice.mochi.utils.smoothstep
import ui.feice.mochi.utils.supportsBlur
import ui.feice.mochi.utils.usesGlsl

/**
 * 给顶栏或底栏加上背景，让滚到后面的内容不影响阅读。库里的页面骨架已经带有，自己制作栏时才需要。
 *
 * 顶栏在设备支持模糊时使用半透明底色，否则使用渐隐的底色。底栏始终使用渐隐的底色。
 * 顶栏下方内容的模糊需要另外给滚动容器加上 [ui.feice.mochi.effect.mask.mochiScrollEdgeBlur]。
 *
 * @param color 页面底色。
 * @param bottom 是否为底栏。
 * @param extent 渐隐部分的长度。
 * @param alpha 返回背景的显示程度，范围 `0f` 到 `1f`，可以跟随滚动变化。
 * @param tone 不再影响外观，新代码不需要传。
 */
@Suppress("UNUSED_PARAMETER")
public fun Modifier.mochiScrollEdgeFade(
    color: Color,
    bottom: Boolean = false,
    extent: Dp = 16.dp,
    alpha: () -> Float = { 1f },
    tone: MochiScrollEdgeTone? = null,
): Modifier = // 是遮挡物：从来源打开时盖在变形的容器上再淡掉（见 mochiNavOccluder）
    mochiNavOccluder() then ScrollEdgeElement(color, bottom, extent, alpha)

/**
 * 栏上的文字该用深色还是浅色。现在顶栏底色固定是页面底色，文字一直用主题的颜色，[darkText] 恒为 null；
 * 留着这个类是为了已有的自定义栏不用改代码。
 */
@Stable
public class MochiScrollEdgeTone {
    /** null：按主题的文字色 */
    public var darkText: Boolean? by mutableStateOf(null)
        internal set
}

private data class ScrollEdgeElement(val color: Color, val bottom: Boolean, val extent: Dp, val alpha: () -> Float) :
    ModifierNodeElement<ScrollEdgeNode>() {
    override fun create(): ScrollEdgeNode = ScrollEdgeNode(color, bottom, extent, alpha)

    override fun update(node: ScrollEdgeNode) {
        val changed = node.color != color ||
            node.bottom != bottom ||
            node.extent != extent ||
            node.alpha != alpha
        node.color = color
        node.bottom = bottom
        node.extent = extent
        node.alpha = alpha
        if (changed) node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiScrollEdgeFade"
    }
}

private class ScrollEdgeNode(var color: Color, var bottom: Boolean, var extent: Dp, var alpha: () -> Float) :
    Modifier.Node(),
    DrawModifierNode,
    CompositionLocalConsumerModifierNode {

    private var cachedSmoothColor: Color = Color.Unspecified
    private var cachedSmoothStartY: Float = Float.NaN
    private var cachedSmoothEndY: Float = Float.NaN
    private var cachedSmoothReverse: Boolean = false
    private var cachedSmoothBrush: Brush? = null

    private var cachedLinearColor: Color = Color.Unspecified
    private var cachedLinearStartY: Float = Float.NaN
    private var cachedLinearEndY: Float = Float.NaN
    private var cachedLinearReverse: Boolean = false
    private var cachedLinearBrush: Brush? = null

    private var cachedMaskColor: Color = Color.Unspecified
    private var cachedMaskAmount: Float = Float.NaN
    private var cachedMaskLine: Float = Float.NaN
    private var cachedMaskSoft: Float = Float.NaN
    private var cachedMaskDir: Float = Float.NaN
    private var cachedMaskTop: Float = Float.NaN
    private var cachedMaskBottom: Float = Float.NaN
    private var cachedMaskBrush: Brush? = null

    private fun smoothVerticalBrush(base: Color, startY: Float, endY: Float, clearFirst: Boolean): Brush {
        val existing = cachedSmoothBrush
        if (existing != null &&
            cachedSmoothColor == base &&
            cachedSmoothStartY == startY &&
            cachedSmoothEndY == endY &&
            cachedSmoothReverse == clearFirst
        ) {
            return existing
        }
        val clear = base.copy(alpha = 0f)
        return (
            if (clearFirst) {
                MochiSmoothGradient.vertical(clear, base, startY = startY, endY = endY)
            } else {
                MochiSmoothGradient.vertical(base, clear, startY = startY, endY = endY)
            }
            ).also {
            cachedSmoothColor = base
            cachedSmoothStartY = startY
            cachedSmoothEndY = endY
            cachedSmoothReverse = clearFirst
            cachedSmoothBrush = it
        }
    }

    private fun linearVerticalBrush(baseColor: Color, startY: Float, endY: Float, clearFirst: Boolean): Brush {
        val existing = cachedLinearBrush
        if (existing != null &&
            cachedLinearColor == baseColor &&
            cachedLinearStartY == startY &&
            cachedLinearEndY == endY &&
            cachedLinearReverse == clearFirst
        ) {
            return existing
        }
        val stopBase = baseColor.gradientStopColor()
        val clear = stopBase.copy(alpha = 0f)
        val c0 = if (clearFirst) clear else stopBase
        val c1 = if (clearFirst) stopBase else clear
        return colorManagedGradient(arrayOf(0f to c0, 1f to c1), Offset(0f, startY), Offset(0f, endY)).also {
            cachedLinearColor = baseColor
            cachedLinearStartY = startY
            cachedLinearEndY = endY
            cachedLinearReverse = clearFirst
            cachedLinearBrush = it
        }
    }

    private fun edgeMaskBrush(c: Color, baseAmount: Float, line: Float, soft: Float, dir: Float, top: Float, bottom: Float): Brush {
        val existing = cachedMaskBrush
        if (existing != null &&
            cachedMaskColor == c &&
            cachedMaskAmount == baseAmount &&
            cachedMaskLine == line &&
            cachedMaskSoft == soft &&
            cachedMaskDir == dir &&
            cachedMaskTop == top &&
            cachedMaskBottom == bottom
        ) {
            return existing
        }
        val h = bottom - top
        val stopBase = c.gradientStopColor()
        val stops = Array(MaskStops) { i ->
            val t = i / (MaskStops - 1f)
            val y = top + h * t
            val m = edgeMask(dir * (line - y) / soft)
            t to stopBase.copy(alpha = stopBase.alpha * baseAmount * m)
        }
        return colorManagedGradient(stops, Offset(0f, top), Offset(0f, bottom)).also {
            cachedMaskColor = c
            cachedMaskAmount = baseAmount
            cachedMaskLine = line
            cachedMaskSoft = soft
            cachedMaskDir = dir
            cachedMaskTop = top
            cachedMaskBottom = bottom
            cachedMaskBrush = it
        }
    }

    override fun onDetach() {
        cachedSmoothBrush = null
        cachedLinearBrush = null
        cachedMaskBrush = null
    }

    override fun ContentDrawScope.draw() {
        val a = alpha().coerceIn(0f, 1f)
        if (a > 0f) {
            if (bottom) drawFade(a) else drawBar(a)
        }
        drawContent()
    }

    /**
     * 顶栏，按主题的 [MochiTopBarStyle] 画（模糊本身由滚动容器的 mochiScrollEdgeBlur 做，这里只画底色）：
     * 毛玻璃 = 半透明底色盖满、硬边细线；渐变模糊 = 半透明底色从栏顶渐隐到栏下沿外；
     * 实心渐隐 = 栏内实底 + 栏外平滑渐隐；半透明渐隐 = 从栏顶到栏下沿外单段纯线性渐隐。模糊不可用时按实心渐隐画
     */
    private fun ContentDrawScope.drawBar(a: Float) {
        val edge = currentValueOf(LocalMochiMaterials).scrollEdge
        val dark = currentValueOf(LocalMochiColorScheme).isDark
        val canBlur = supportsBlur
        val style = when {
            edge == null -> MochiTopBarStyle.SolidFade
            edge.style.blurs && (!canBlur || edge.blur.value <= 0f) -> MochiTopBarStyle.SolidFade
            else -> edge.style
        }
        val fill = edge?.let { if (dark) it.fillDark else it.fill } ?: 1f
        val e = (edge?.extent ?: extent).toPx()
        when (style) {
            MochiTopBarStyle.Frosted -> {
                val frostBase = edgeTint(color, dark)
                drawRect(frostBase.copy(alpha = frostBase.alpha * fill * a), Offset.Zero, size)
                val line = if (dark) Color.White.copy(alpha = HairlineDark * a) else Color.Black.copy(alpha = Hairline * a)
                val h = 1f.coerceAtLeast(MochiScrollEdgeDefaults.Hairline.toPx().roundToInt().toFloat())
                drawRect(line, Offset(0f, size.height - h), Size(size.width, h))
            }

            MochiTopBarStyle.GradientBlur -> {
                // iOS 的阴影边遮罩：模糊和底色用同一条曲线，糊掉的字同时被底色盖淡，不会剩一段灰蒙蒙的残影
                val e2 = edge!!
                val soft = e2.softness.toPx().coerceAtLeast(0.5f)
                val line = size.height - e2.inset.toPx()
                val bottomY = line + soft * MaskReach
                val h = bottomY
                if (h > 0f && size.width > 0f && fill * a > 0.001f) {
                    val brush = edgeMaskBrush(edgeTint(color, dark), fill, line, soft, dir = 1f, top = 0f, bottom = bottomY)
                    drawRect(brush, Offset.Zero, Size(size.width, h), alpha = a)
                }
            }

            MochiTopBarStyle.SolidFade -> {
                drawRect(color, Offset.Zero, size, alpha = a)
                if (e > 0f && size.width > 0f) {
                    val brush = smoothVerticalBrush(color, startY = size.height, endY = size.height + e, clearFirst = false)
                    drawRect(brush, Offset(0f, size.height), Size(size.width, e), alpha = a)
                }
            }

            MochiTopBarStyle.TranslucentFade -> {
                val totalH = size.height + e.coerceAtLeast(0f)
                if (totalH > 0f && size.width > 0f && fill * a > 0.001f) {
                    val baseSolid = color.copy(alpha = color.alpha * fill)
                    val brush = linearVerticalBrush(baseSolid, startY = 0f, endY = totalH, clearFirst = false)
                    drawRect(brush, Offset.Zero, Size(size.width, totalH), alpha = a)
                }
            }
        }
    }

    /** 底栏：渐变模糊用阴影边遮罩（不模糊），半透明渐隐从栏上沿外到栏底单段线性渐隐，其余样式铺实底并在栏上沿外平滑渐隐 */
    private fun ContentDrawScope.drawFade(a: Float) {
        val edge = currentValueOf(LocalMochiMaterials).scrollEdge
        if (edge != null && edge.style == MochiTopBarStyle.GradientBlur) {
            val dark = currentValueOf(LocalMochiColorScheme).isDark
            val soft = edge.softnessBottom.toPx().coerceAtLeast(0.5f)
            val line = edge.insetBottom.toPx()
            val fill = if (dark) edge.fillDark else edge.fill
            val topY = line - soft * MaskReach
            val h = size.height - topY
            if (h > 0f && size.width > 0f && fill * a > 0.001f) {
                val brush = edgeMaskBrush(edgeTint(color, dark), fill, line, soft, dir = -1f, top = topY, bottom = size.height)
                drawRect(brush, Offset(0f, topY), Size(size.width, h), alpha = a)
            }
            return
        }
        if (edge != null && edge.style == MochiTopBarStyle.TranslucentFade) {
            val dark = currentValueOf(LocalMochiColorScheme).isDark
            val fill = if (dark) edge.fillDark else edge.fill
            val e = extent.toPx().coerceAtLeast(0f)
            val totalH = size.height + e
            if (totalH > 0f && size.width > 0f && fill * a > 0.001f) {
                val baseSolid = color.copy(alpha = color.alpha * fill)
                val brush = linearVerticalBrush(baseSolid, startY = -e, endY = size.height, clearFirst = true)
                drawRect(brush, Offset(0f, -e), Size(size.width, totalH), alpha = a)
            }
            return
        }
        val e = extent.toPx()
        drawRect(color, Offset.Zero, Size(size.width, size.height), alpha = a)
        if (e > 0f && size.width > 0f) {
            val brush = smoothVerticalBrush(color, startY = -e, endY = 0f, clearFirst = true)
            drawRect(brush, Offset(0f, -e), Size(size.width, e), alpha = a)
        }
    }
}

/** 叠在模糊上面的底色：浅色往白提、深色往黑压，比页面底色更干净，模糊的内容不会泛灰 */
internal fun edgeTint(color: Color, dark: Boolean): Color = if (dark) {
    lerp(color, Color.Black, EdgeDarken).copy(alpha = color.alpha)
} else {
    lerp(color, Color.White, EdgeWhiten).copy(alpha = color.alpha)
}

private const val EdgeWhiten = 0.7f
private const val EdgeDarken = 0.5f

/** 遮罩：阴影边（标准正态累积，用 logistic 近似）再按 1.25·a − 0.25 收紧；[z] 往栏里面为正 */
private fun edgeMask(z: Float): Float = (1.25f / (1f + exp(-1.702f * z)) - 0.25f).coerceIn(0f, 1f)

private const val MaskStops = 32

/** 收紧前 0.2 以下收紧后就是 0：logistic 近似下 z ≈ −0.82 */
private const val MaskReach = 0.85f

// 栏下沿细线（照 iOS 27 截图估的）：浅色 10% 黑、深色 12% 白
private const val Hairline = 0.1f
private const val HairlineDark = 0.12f
private const val ToneMillis = 300

/**
 * 根据滚动位置计算栏背景应显示多少：内容在顶部时不显示，开始滚动后逐渐出现。
 * 结果可以传给 [mochiScrollEdgeFade] 的 `alpha`，或 [MochiTitleBar] 的 `backgroundProgress`。
 */
public object MochiScrollEdgeDefaults {
    /** 滚动多远后栏的背景完全显示。 */
    public val Extent: Dp = 16.dp

    /** 顶栏下沿细线的粗细（至少 1 像素） */
    public val Hairline: Dp = 0.5.dp

    /**
     * 根据栏背后内容的明暗选择文字颜色。
     *
     * @param tone 背后内容的明暗。
     * @param default 默认颜色。
     * @param secondary 是否为副标题等次要文字。
     */
    @Composable
    public fun textColor(tone: MochiScrollEdgeTone, default: Color, secondary: Boolean = false): Color {
        var everCustom by remember(tone) { mutableStateOf(tone.darkText != null) }
        val dark = tone.darkText
        if (dark != null && !everCustom) everCustom = true
        if (!everCustom) return default
        val target = when (dark) {
            true -> Color.Black.copy(alpha = if (secondary) 0.6f else 0.88f)
            false -> Color.White.copy(alpha = if (secondary) 0.7f else 1f)
            null -> default
        }
        return animateColorAsState(target, tween(ToneMillis), label = "scrollEdgeText").value
    }

    /**
     * 根据普通滚动页面的位置，返回栏背景的显示程度。
     *
     * @param state 页面的滚动状态。
     * @param extent 滚动多远后完全显示。
     */
    @Composable
    public fun progress(state: ScrollState, extent: Dp = Extent): () -> Float {
        GlassScrollWhile(state) { state.isScrollInProgress }
        val px = with(LocalDensity.current) { extent.toPx() }
        val pastExtent = remember(state, px) { derivedStateOf { px > 0f && state.value.toFloat() >= px } }
        return remember(state, px, pastExtent) {
            {
                if (usesGlsl || bakesOffscreenSnapshots) state.value
                if (pastExtent.value) 1f else smoothstep(0f, px, state.value.toFloat())
            }
        }
    }

    /**
     * 根据列表的滚动位置，返回栏背景的显示程度。
     *
     * @param state 列表的滚动状态。
     * @param extent 滚动多远后完全显示。
     */
    @Composable
    public fun progress(state: LazyListState, extent: Dp = Extent): () -> Float {
        GlassScrollWhile(state) { state.isScrollInProgress }
        val px = with(LocalDensity.current) { extent.toPx() }
        val pastFirst = remember(state) { derivedStateOf { state.firstVisibleItemIndex > 0 } }
        return remember(state, px, pastFirst) {
            {
                if (usesGlsl || bakesOffscreenSnapshots) {
                    state.firstVisibleItemIndex
                    state.firstVisibleItemScrollOffset
                }
                if (pastFirst.value) 1f else smoothstep(0f, px, state.firstVisibleItemScrollOffset.toFloat())
            }
        }
    }

    /**
     * 根据网格的滚动位置，返回栏背景的显示程度。
     *
     * @param state 网格的滚动状态。
     * @param extent 滚动多远后完全显示。
     */
    @Composable
    public fun progress(state: LazyGridState, extent: Dp = Extent): () -> Float {
        GlassScrollWhile(state) { state.isScrollInProgress }
        val px = with(LocalDensity.current) { extent.toPx() }
        val pastFirst = remember(state) { derivedStateOf { state.firstVisibleItemIndex > 0 } }
        return remember(state, px, pastFirst) {
            {
                if (usesGlsl || bakesOffscreenSnapshots) {
                    state.firstVisibleItemIndex
                    state.firstVisibleItemScrollOffset
                }
                if (pastFirst.value) 1f else smoothstep(0f, px, state.firstVisibleItemScrollOffset.toFloat())
            }
        }
    }
}

/** 已移到 [ui.feice.mochi.effect.mask.mochiScrollFadeMask]，新代码使用那个版本。 */
@Deprecated(
    "Moved to ui.feice.mochi.effect.mask.mochiScrollFadeMask",
    ReplaceWith("mochiScrollFadeMask(state, extent)", "ui.feice.mochi.effect.mask.mochiScrollFadeMask"),
)
public fun Modifier.mochiScrollFadeMask(state: ScrollState, extent: Dp = 12.dp): Modifier = maskScrollFade(state, extent)
