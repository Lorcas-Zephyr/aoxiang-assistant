// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // LocalMochiSingleLineButtonText：按钮内部单行排版信号，不出这个包

package ui.feice.mochi.basic

import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import kotlin.math.ceil
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.LocalTextStyle

/**
 * 显示文字。颜色和样式默认跟随所在的容器，例如放在按钮里会自动使用按钮的文字颜色。
 * 文字内容变化时需要过渡动画，用 [MochiBlurText]；数字变化用 [MochiCounterText]。
 *
 * @param text 要显示的文字。
 * @param color 文字颜色。不指定时使用 [LocalContentColor]。
 * @param style 文字样式。
 * @param maxLines 最多显示几行。
 * @param overflow 放不下时如何处理。
 * @param softWrap 是否自动换行。
 * @param minFontScale 放不下时，字号最多缩小到原来的几倍，仍放不下才按 [overflow] 处理。`1f` 表示不缩小。
 */
@Composable
public fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    minFontScale: Float = 1f,
) {
    val singleLineButton = LocalMochiSingleLineButtonText.current &&
        (maxLines == Int.MAX_VALUE || maxLines == 1) &&
        !text.contains('\n')
    val effectiveMaxLines = if (singleLineButton) 1 else maxLines
    val effectiveSoftWrap = if (singleLineButton) false else softWrap
    val effectiveOverflow = if (singleLineButton && overflow == TextOverflow.Clip) TextOverflow.Ellipsis else overflow
    val effectiveMinFontScale = if (singleLineButton && minFontScale == 1f) ButtonTextMinFontScale else minFontScale
    MochiMeasuredText(
        text = text,
        modifier = modifier,
        color = color,
        style = style,
        maxLines = effectiveMaxLines,
        overflow = effectiveOverflow,
        softWrap = effectiveSoftWrap,
        minFontScale = effectiveMinFontScale,
    )
}

/** 按钮容器为内部单行 [Text]（默认或显式 `maxLines = 1`）提供禁止折行 + 缩字 + 省略兜底信号；显式多行（`maxLines >= 2` 或含换行符）保持原参数 */
internal val LocalMochiSingleLineButtonText = staticCompositionLocalOf { false }

/** 为 `true` 时，[Text] 更换字体、字号或字重会有过渡动画。适合文字较少、需要当场预览字体的页面，默认为 `false`。 */
public val LocalMochiFontCrossfade: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }

/** Internal layout hook shares the public text renderer, including font resolution and autosizing. */
@Composable
internal fun MochiMeasuredText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    minFontScale: Float = 1f,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
) {
    val size = style.fontSize
    val autoSize = if (minFontScale < 1f && size.isSp && size.value > 0f) {
        val minFontSize = size * minFontScale.coerceIn(0.3f, 1f)
        remember(minFontSize, size) {
            MochiScaleAutoSize(minFontSize = minFontSize, maxFontSize = size)
        }
    } else {
        null
    }
    val baseStyle = if (style.textMotion != null) {
        style
    } else {
        remember(style) { style.copy(textMotion = TextMotion.Animated) }
    }
    val activeBrush: Brush?
    val activeBrushAlpha: Float
    val renderStyle: TextStyle
    val colorProducer: ColorProducer?
    if (baseStyle.brush != null) {
        activeBrush = baseStyle.brush
        activeBrushAlpha = baseStyle.alpha
        renderStyle = baseStyle
        colorProducer = null
    } else {
        val resolved = color.takeOrElse { baseStyle.color.takeOrElse { LocalContentColor.current } }
        activeBrush = null
        activeBrushAlpha = Float.NaN
        renderStyle = baseStyle
        colorProducer = remember(resolved) { ColorProducer { resolved } }
    }
    if (LocalMochiFontCrossfade.current) {
        // 按排版属性比（去掉颜色和画刷）：配色插值变化时，不能每帧都触发一次替换
        val font = if (baseStyle.color == Color.Unspecified && baseStyle.brush == null) {
            baseStyle
        } else {
            remember(baseStyle) {
                val noBrush = if (baseStyle.brush != null) baseStyle.copy(brush = null, alpha = Float.NaN) else baseStyle
                if (noBrush.color != Color.Unspecified) noBrush.copy(color = Color.Unspecified) else noBrush
            }
        }
        MochiBlurCrossfade(font, modifier, contentAlignment = Alignment.TopStart) { s ->
            BasicText(
                text = text,
                style = if (activeBrush != null) s.copy(brush = activeBrush, alpha = activeBrushAlpha) else s,
                color = colorProducer,
                maxLines = maxLines,
                overflow = overflow,
                softWrap = softWrap,
                autoSize = autoSize,
                onTextLayout = if (s == font) onTextLayout else null,
            )
        }
    } else {
        BasicText(
            text = text,
            modifier = modifier,
            style = renderStyle,
            color = colorProducer,
            maxLines = maxLines,
            overflow = overflow,
            softWrap = softWrap,
            autoSize = autoSize,
            onTextLayout = onTextLayout,
        )
    }
}

/**
 * 优先尝试原始 [maxFontSize]：未溢出时零额外测量并保持精确字号，避免 `TextAutoSize.StepBased` 因步长取整令充裕按钮被缩字，
 * 同时规避 Compose Foundation 1.8 在 `TextOverflow.Ellipsis` 下 `StepBased` 误判溢出的缺陷。
 */
internal data class MochiScaleAutoSize(val minFontSize: TextUnit, val maxFontSize: TextUnit) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        if (text.isEmpty() || (!constraints.hasBoundedWidth && !constraints.hasBoundedHeight)) {
            return maxFontSize
        }
        val full = performLayout(constraints, text, maxFontSize)
        if (!full.hasAutoSizeOverflow(constraints)) return maxFontSize

        val maxSp = maxFontSize.value
        val minSp = minFontSize.value.coerceAtMost(maxSp)
        if (maxSp - minSp <= 1e-4f) return maxFontSize

        val minResult = performLayout(constraints, text, minFontSize)
        if (minResult.hasAutoSizeOverflow(constraints)) {
            // Compose 1.8 的 performLayout 内部用 Clip 排版并存入 lastLayoutResult；
            // 连最小字号也溢出且需要省略号时，刷新缓存字号以触发外层按真实 Ellipsis 重新生成尾省略号。
            if (minResult.layoutInput.overflow != TextOverflow.Clip &&
                minResult.layoutInput.overflow != TextOverflow.Visible
            ) {
                performLayout(constraints, text, maxFontSize)
            }
            return minFontSize
        }

        val stepsBelow = ceil((maxSp - minSp) / AutoSizeStepSp).toInt()
        var low = 1
        var high = stepsBelow - 1
        var best = minFontSize
        var lastTested = minFontSize
        while (low <= high) {
            val mid = (low + high) ushr 1
            val candidate = (maxSp - (stepsBelow - mid) * AutoSizeStepSp).coerceAtLeast(minSp).sp
            lastTested = candidate
            if (!performLayout(constraints, text, candidate).hasAutoSizeOverflow(constraints)) {
                best = candidate
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        if (lastTested != best) {
            performLayout(constraints, text, best)
        }
        return best
    }
}

private fun TextLayoutResult.hasAutoSizeOverflow(constraints: Constraints): Boolean {
    if (didOverflowWidth || didOverflowHeight) return true
    if (constraints.hasBoundedWidth && ceil(multiParagraph.width).toInt() > constraints.maxWidth) return true
    for (line in 0 until lineCount) {
        if (isLineEllipsized(line)) return true
    }
    return false
}

private const val AutoSizeStepSp = 0.5f

private inline fun Color.takeOrElse(block: () -> Color): Color = if (this != Color.Unspecified) this else block()
