// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidatePlacement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import kotlin.math.roundToInt

/**
 * 字体大写字母的墨迹高度与文字行框的关系。用于符号尺寸，不作为多语言文字的边缘留白。
 * 列表中的箭头、对勾等属于整行，按整行居中，不能用标题的 cap-band 决定其竖向位置。
 * @property capHeight 当前字体大写字母的实际墨迹高度（px）
 * @property shift 大写字母那一段的中心相对文字行框中心偏了多少（px，正 = 偏下），不是列表行级图标的位移
 */
@Immutable
internal class CapBand(val capHeight: Float, val shift: Float)

private data class CapBandKey(
    val typeface: Any,
    val fontSize: TextUnit,
    val lineHeight: TextUnit,
    val lineHeightStyle: LineHeightStyle?,
    val platformStyle: PlatformTextStyle?,
    val textMotion: TextMotion?,
    val density: Float,
    val fontScale: Float,
)

private const val CapBandCacheMaxSize = 32

private val capBandCache = object : LinkedHashMap<CapBandKey, CapBand>(16, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<CapBandKey, CapBand>?): Boolean = size > CapBandCacheMaxSize
}

internal expect fun measureCapHeight(typeface: Any, em: Float): Float

@Composable
internal fun rememberCapBand(style: TextStyle): CapBand {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val resolver = LocalFontFamilyResolver.current
    return remember(style, density.density, density.fontScale, layoutDirection, resolver) {
        // 以平台字体解析结果为键，滚动进入视口的各行可复用同一份测量结果。
        val typeface = resolver.resolve(
            style.fontFamily,
            style.fontWeight ?: FontWeight.Normal,
            style.fontStyle ?: FontStyle.Normal,
            style.fontSynthesis ?: FontSynthesis.All,
        ).value
        val key = CapBandKey(
            typeface = typeface,
            fontSize = style.fontSize,
            lineHeight = style.lineHeight,
            lineHeightStyle = style.lineHeightStyle,
            platformStyle = style.platformStyle,
            textMotion = style.textMotion,
            density = density.density,
            fontScale = density.fontScale,
        )
        synchronized(capBandCache) {
            capBandCache[key]?.let { return@remember it }
        }
        val r = TextMeasurer(resolver, density, layoutDirection, cacheSize = 0).measure("H", style)
        val em = with(density) { if (style.fontSize.isSpecified) style.fontSize.toPx() else 16f * density.density }
        val cap = measureCapHeight(typeface, em)
        val computed = CapBand(cap, r.firstBaseline - cap / 2f - r.size.height / 2f)
        synchronized(capBandCache) {
            capBandCache.getOrPut(key) { computed }
        }
    }
}

/**
 * 让大号标题的左边缘与下方内容对齐。大号文字左侧自带少量空白，看起来会偏右，这里把它略微左移。
 *
 * @param style 标题使用的文字样式。
 */
public fun Modifier.mochiOpticalLeading(style: TextStyle): Modifier =
    if (style.fontSize.isSpecified) this then OpticalLeadingElement(style.fontSize) else this

private data class OpticalLeadingElement(val fontSize: TextUnit) : ModifierNodeElement<OpticalLeadingNode>() {
    override fun create(): OpticalLeadingNode = OpticalLeadingNode(fontSize)

    override fun update(node: OpticalLeadingNode) {
        node.update(fontSize)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiOpticalLeading"
        properties["fontSize"] = fontSize
    }
}

private class OpticalLeadingNode(private var fontSize: TextUnit) :
    Modifier.Node(),
    LayoutModifierNode {
    fun update(newFontSize: TextUnit) {
        if (fontSize != newFontSize) {
            fontSize = newFontSize
            invalidatePlacement()
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        val sign = if (layoutDirection == LayoutDirection.Rtl) 1f else -1f
        return layout(placeable.width, placeable.height) {
            val dx = if (fontSize.isSpecified) (sign * fontSize.toPx() * LeadingBearingEm).roundToInt() else 0
            placeable.place(dx, 0)
        }
    }
}

private const val LeadingBearingEm = 0.04f
