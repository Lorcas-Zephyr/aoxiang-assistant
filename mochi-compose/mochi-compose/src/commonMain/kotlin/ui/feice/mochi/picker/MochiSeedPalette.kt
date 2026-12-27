// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.picker

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.shape.LocalMochiPreviewOnly
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.PaletteStyle
import ui.feice.mochi.theme.generateColorScheme
import ui.feice.mochi.utils.MochiString
import ui.feice.mochi.utils.stringResource

/** 主题色选择的默认颜色和尺寸。 */
public object MochiSeedPaletteDefaults {
    /** 色块直径（≥ 44dp 的触控区域） */
    public val SwatchSize: Dp = 52.dp

    /** 色块之间最小的横向间距 */
    public val MinGap: Dp = 12.dp

    /** 一组挑过的种子色：色相均匀铺开，生成的配色明度、彩度都舒服 */
    public val Seeds: ImmutableList<Color> = persistentListOf(
        Color(0xFF2B6A5A),
        Color(0xFF3C7D8C),
        Color(0xFF4A6FA5),
        Color(0xFF6750A4),
        Color(0xFFB0507A),
        Color(0xFFD97757),
        Color(0xFFC08A2B),
        Color(0xFF5E8C31),
        Color(0xFF8C5A3C),
        Color(0xFF6B6B7B),
    )
}

/**
 * 选择应用主题色的一排色块，每个色块显示由这种颜色生成的几种搭配。适合外观设置页。
 * 选择普通颜色，例如画笔颜色，用 [MochiColorWell]。
 *
 * @param selected 当前主题色。不在 [seeds] 里时显示为自定义颜色，传 `null` 表示都没有选中。
 * @param onSelect 选择颜色后调用，自定义颜色在面板关闭后才调用。
 * @param seeds 可选的颜色。
 * @param style 由主题色生成配色的方式，应与主题相同，预览才准确。
 * @param custom 是否允许选择其他颜色。
 * @param swatchSize 色块直径。
 */
@Composable
public fun MochiSeedPalette(
    selected: Color?,
    onSelect: (Color) -> Unit,
    modifier: Modifier = Modifier,
    seeds: ImmutableList<Color> = MochiSeedPaletteDefaults.Seeds,
    style: PaletteStyle = PaletteStyle.TonalSpot,
    custom: Boolean = true,
    swatchSize: Dp = MochiSeedPaletteDefaults.SwatchSize,
) {
    val count = seeds.size + if (custom) 1 else 0
    if (count <= 0) return
    val haptics = ui.feice.mochi.utils.rememberMochiHaptics()
    val sheet = rememberMochiSheetState(
        detents = listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large),
        initial = MochiSheetDetent.Large,
    )
    val isCustomSelected = selected != null && seeds.none { it.toArgb() == selected.toArgb() }
    var hasCustomDraft by rememberSaveable { mutableStateOf(isCustomSelected) }
    var draftArgb by rememberSaveable {
        mutableIntStateOf((selected?.takeIf { isCustomSelected }?.copy(alpha = 1f) ?: FallbackSeed).toArgb())
    }
    var sheetDirty by rememberSaveable { mutableStateOf(false) }

    if (!sheet.requested && !sheet.isVisible && isCustomSelected) {
        val extArgb = selected.copy(alpha = 1f).toArgb()
        if (!hasCustomDraft || draftArgb != extArgb) {
            hasCustomDraft = true
            draftArgb = extArgb
        }
    }

    val pick: (Color) -> Unit = { next ->
        if (selected == null || next.toArgb() != selected.toArgb()) {
            onSelect(next)
        }
    }

    Layout(
        content = {
            for (i in 0 until seeds.size) {
                val seed = seeds[i]
                MochiSeedSwatch(
                    seed = seed,
                    selected = selected != null && selected.toArgb() == seed.toArgb(),
                    onClick = { pick(seed) },
                    modifier = Modifier.size(swatchSize),
                    style = style,
                )
            }
            if (custom) {
                val c = if (hasCustomDraft) Color(draftArgb) else null
                MochiSeedSwatch(
                    seed = c,
                    selected = c != null && selected != null && selected.toArgb() == c.toArgb(),
                    onClick = {
                        sheetDirty = false
                        sheet.show()
                    },
                    modifier = Modifier.size(swatchSize),
                    style = style,
                    rainbow = true,
                )
            }
        },
        modifier = modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val maxW = constraints.maxWidth
        val itemPx = swatchSize.roundToPx().coerceAtLeast(1)
        val minGapPx = MochiSeedPaletteDefaults.MinGap.roundToPx()
        val maxVGapPx = 16.dp.roundToPx()
        val columns = if (maxW == Constraints.Infinity) {
            count
        } else {
            ((maxW + minGapPx) / (itemPx + minGapPx)).coerceIn(1, count)
        }
        val gapPx = if (columns > 1 && maxW != Constraints.Infinity) {
            ((maxW - itemPx * columns).toFloat() / (columns - 1)).coerceAtLeast(0f)
        } else {
            minGapPx.toFloat()
        }
        val vGapPx = minOf(gapPx.roundToInt(), maxVGapPx)
        val childConstraints = Constraints.fixed(itemPx, itemPx)
        val placeables = measurables.map { it.measure(childConstraints) }
        val rows = (placeables.size + columns - 1) / columns
        val totalH = if (rows > 0) rows * itemPx + (rows - 1) * vGapPx else 0
        val layoutW = if (maxW != Constraints.Infinity) maxW else (columns * itemPx + (columns - 1) * minGapPx)
        layout(layoutW, totalH) {
            for (i in placeables.indices) {
                val r = i / columns
                val c = i % columns
                val x = (c * (itemPx + gapPx)).roundToInt()
                val y = r * (itemPx + vGapPx)
                placeables[i].placeRelative(x, y)
            }
        }
    }
    if (custom && sheet.composed) {
        val sheetColor = if (hasCustomDraft) {
            Color(draftArgb)
        } else {
            selected ?: seeds.firstOrNull() ?: FallbackSeed
        }
        MochiColorPickerSheet(
            state = sheet,
            color = sheetColor,
            onColorChange = { next ->
                draftArgb = next.copy(alpha = 1f).toArgb()
                hasCustomDraft = true
                sheetDirty = true
            },
            title = stringResource(MochiString.CustomThemeColor),
            supportsAlpha = false,
            onDismiss = {
                if (sheetDirty) {
                    sheetDirty = false
                    if (selected == null || draftArgb != selected.toArgb()) {
                        haptics.tick()
                    }
                    pick(Color(draftArgb))
                }
            },
        )
    }
}

private val FallbackSeed = Color(0xFF6750A4)

@Immutable
private data class SeedToneKey(val argb: Long, val style: PaletteStyle)

@Immutable
private data class SeedTones(val primary: Color, val secondary: Color, val tertiary: Color)

private val SeedToneCache = object : LinkedHashMap<SeedToneKey, SeedTones>(32, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<SeedToneKey, SeedTones>?): Boolean = size > 64
}

private fun resolveSeedTones(seed: Color, style: PaletteStyle): SeedTones {
    val key = SeedToneKey(seed.value.toLong(), style)
    synchronized(SeedToneCache) {
        SeedToneCache[key]?.let { return it }
    }
    val scheme = generateColorScheme(seed, isDark = true, style = style, contrastLevel = 0.0)
    val tones = SeedTones(scheme.primary, scheme.secondary, scheme.tertiary)
    synchronized(SeedToneCache) {
        SeedToneCache[key] = tones
    }
    return tones
}

/**
 * [MochiSeedPalette] 里的单个色块，用于自己排列主题色。
 *
 * @param seed 主题色。传 `null` 时显示为彩色圆，表示自定义。
 * @param selected 是否选中。
 * @param onClick 点击时调用。
 * @param style 由主题色生成配色的方式。
 * @param rainbow 外圈是否显示彩色，用来表示自定义。
 */
@Composable
public fun MochiSeedSwatch(
    seed: Color?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PaletteStyle = PaletteStyle.TonalSpot,
    rainbow: Boolean = false,
) {
    // 预览用深色配色的 80 色阶：三个颜色亮度相近，彩度柔和，在深浅底上都好看
    val tones = remember(seed, style) { seed?.let { resolveSeedTones(it, style) } }
    val swatchLabel = stringResource(if (seed == null) MochiString.CustomColor else MochiString.ThemeColor)
    val ring = MochiTheme.colorScheme.primary
    val haptics = ui.feice.mochi.utils.rememberMochiHaptics()
    val selState = animateFloatAsState(if (selected) 1f else 0f, MochiMotionTokens.Pop, label = "swatch")
    val previewOnly = LocalMochiPreviewOnly.current
    Spacer(
        modifier
            .mochiPressDeform()
            .mochiFocusRing(MochiCapsule)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = !previewOnly,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .semantics {
                role = Role.Button
                this.selected = selected
                contentDescription = swatchLabel
            }
            .drawWithCache {
                val r = size.minDimension / 2f
                val stroke = 2.5.dp.toPx()
                val gap = 3.dp.toPx()
                val sweep = if (rainbow || tones == null) {
                    Brush.sweepGradient(RainbowStops, center = Offset(size.width / 2f, size.height / 2f))
                } else {
                    null
                }
                val ringStroke = Stroke(stroke)
                onDrawBehind {
                    val sel = selState.value
                    val inner = r - (stroke + gap) * sel
                    if (rainbow && sweep != null) {
                        drawCircle(sweep, radius = r - stroke / 2f, style = ringStroke)
                    } else if (sel > 0f) {
                        drawCircle(ring.copy(alpha = sel.coerceIn(0f, 1f)), radius = r - stroke / 2f, style = ringStroke)
                    }
                    val disc = if (rainbow) minOf(inner, r - stroke - gap) else inner
                    if (tones == null && sweep != null) {
                        drawCircle(sweep, radius = disc)
                        drawPlus(disc * 0.42f, Color.White, stroke)
                    } else if (tones != null) {
                        drawMonet(disc, tones.primary, tones.secondary, tones.tertiary)
                    }
                }
            },
    )
}

/** 上半圆主色，左下、右下两个四分之一圆是辅助色和第三色 */
private fun DrawScope.drawMonet(radius: Float, top: Color, left: Color, right: Color) {
    val c = center
    val tl = Offset(c.x - radius, c.y - radius)
    val s = Size(radius * 2f, radius * 2f)
    drawArc(top, 180f, 180f, useCenter = true, topLeft = tl, size = s)
    drawArc(left, 90f, 90f, useCenter = true, topLeft = tl, size = s)
    drawArc(right, 0f, 90f, useCenter = true, topLeft = tl, size = s)
}

private fun DrawScope.drawPlus(half: Float, color: Color, width: Float) {
    drawLine(color, Offset(center.x - half, center.y), Offset(center.x + half, center.y), width, StrokeCap.Round)
    drawLine(color, Offset(center.x, center.y - half), Offset(center.x, center.y + half), width, StrokeCap.Round)
}
