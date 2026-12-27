// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.picker

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSegmentedDefaults
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.parts.mochiPointerInput
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.effect.metaball.MochiMetaballShadow
import ui.feice.mochi.effect.shadow.drawMochiShadow
import ui.feice.mochi.shape.G2PathCache
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.shape.mochiBorder
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lerp
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.rememberMochiHaptics
import ui.feice.mochi.utils.stringResource
import ui.feice.mochi.utils.systemGestureExclusion

/** 色谱选择：二级分段切换 HSB / HSL / HCT / Lab / LCH，连续坐标统一存于顶层 [ColorPickerSession] */
@Composable
internal fun ColorSpectrum(
    session: ColorPickerSession,
    modelIndex: Int,
    onModelIndexChange: (Int) -> Unit,
    onCommitColor: (Color) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clampedIndex = modelIndex.coerceIn(0, SpectrumModel.entries.lastIndex)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MochiSegmentedControl(
            selectedIndex = clampedIndex,
            onSelect = { idx ->
                onModelIndexChange(idx)
                session.selectSpectrumModel(SpectrumModel.entries[idx])
            },
            items = SpectrumModelLabels,
            modifier = Modifier.fillMaxWidth(),
            behavior = CompactSegmentBehavior,
        )
        MochiBlurCrossfade(clampedIndex, Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) { m ->
            SpectrumPlane(SpectrumModel.entries[m], session, onCommitColor)
        }
    }
}

@Composable
private fun SpectrumPlane(model: SpectrumModel, session: ColorPickerSession, onCommitColor: (Color) -> Unit) {
    SideEffect { if (session.planeModel != model) session.selectSpectrumModel(model) }
    val currentCommit by rememberUpdatedState(onCommitColor)
    val haptics = rememberMochiHaptics()
    val currentHaptics by rememberUpdatedState(haptics)
    val loupe = remember { ColorLoupeState() }
    val z = if (session.planeModel == model) session.planeZ else 0.5f
    val posX = if (session.planeModel == model) session.planeX else 0.5f
    val posY = if (session.planeModel == model) session.planeY else 0.5f

    val pixelBuffers = remember { arrayOf(IntArray(PlaneW * PlaneH), IntArray(PlaneW * PlaneH)) }
    var bufferSlot by remember { mutableIntStateOf(0) }
    val planeBitmap = remember { pickerBitmap(PlaneW, PlaneH) }
    val renderedZ = remember(model) { floatArrayOf(Float.NaN) }
    // 非 HSB 模型首帧同步预渲染消除灰块闪烁；后续拖动第三维滑条在后台计算并保留上一有效帧
    var planeRevision by remember(model) {
        val initialPixels = if (model != SpectrumModel.HSB) model.render(z, PlaneW, PlaneH, pixelBuffers[0]) { true } else null
        if (initialPixels != null) {
            planeBitmap.writeColors(initialPixels)
            renderedZ[0] = z
        }
        mutableIntStateOf(if (initialPixels != null) 1 else 0)
    }
    LaunchedEffect(model, z) {
        if (model == SpectrumModel.HSB || renderedZ[0] == z) return@LaunchedEffect
        val buf = pixelBuffers[bufferSlot and 1]
        bufferSlot++
        val pixels = withContext(Dispatchers.Default) {
            model.render(z, PlaneW, PlaneH, buf) { isActive }
        } ?: return@LaunchedEffect
        planeBitmap.writeColors(pixels)
        renderedZ[0] = z
        planeRevision++
    }

    val shape = remember { MochiRoundedRectangle(PickerCorner) }
    val outlineColor = MochiTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val density = LocalDensity.current
    val dark = MochiTheme.colorScheme.isDark
    val contactLevel = MochiTheme.shadows.contact
    val resolvedContact = remember(contactLevel, density, dark) { contactLevel.resolve(density, dark) }
    val shadowColor = MochiTheme.colorScheme.shadow
    val opaqueColor = session.opaqueColor
    val sliderStops = remember(model, posX, posY) { spectrumSliderStops(model, posX, posY) }
    val sliderThumbColor = if (model == SpectrumModel.HSB) {
        Color.hsv((z * 360f).mod(360f), 1f, 1f)
    } else {
        opaqueColor
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1.2f)
                .systemGestureExclusion()
                .pointerInput(model) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        if (size.width <= 0 || size.height <= 0) return@awaitEachGesture
                        val initX = (down.position.x / size.width).coerceIn(0f, 1f)
                        val initY = (down.position.y / size.height).coerceIn(0f, 1f)
                        var atLeft = initX == 0f
                        var atRight = initX == 1f
                        var atTop = initY == 0f
                        var atBottom = initY == 1f
                        var lastX = initX
                        var lastY = initY

                        loupe.show(down.position, size.width.toFloat(), size.height.toFloat())
                        try {
                            currentCommit(session.pickFromSpectrum(model, initX, initY, session.planeZ))
                            while (true) {
                                val e = awaitPointerEvent()
                                val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) {
                                    ch.consume()
                                    break
                                }
                                ch.consume()
                                loupe.move(ch.position, size.width.toFloat(), size.height.toFloat())
                                val mx = (ch.position.x / size.width).coerceIn(0f, 1f)
                                val my = (ch.position.y / size.height).coerceIn(0f, 1f)
                                val hitEdge = (mx == 0f && !atLeft) ||
                                    (mx == 1f && !atRight) ||
                                    (my == 0f && !atTop) ||
                                    (my == 1f && !atBottom)
                                atLeft = mx == 0f
                                atRight = mx == 1f
                                atTop = my == 0f
                                atBottom = my == 1f
                                if (hitEdge) currentHaptics.tick()
                                if (mx != lastX || my != lastY) {
                                    lastX = mx
                                    lastY = my
                                    currentCommit(session.pickFromSpectrum(model, mx, my, session.planeZ))
                                }
                            }
                        } finally {
                            loupe.hide()
                        }
                    }
                },
        ) {
            Spacer(
                Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .mochiBorder(0.5.dp, outlineColor, shape)
                    .drawBehind {
                        if (model == SpectrumModel.HSB) {
                            val pureHue = Color.hsv((z * 360f).mod(360f), 1f, 1f)
                            drawRect(Brush.horizontalGradient(listOf(Color.White, pureHue)))
                            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                        } else if (planeRevision > 0) {
                            val dst = IntSize(
                                size.width.roundToInt().coerceAtLeast(1),
                                size.height.roundToInt().coerceAtLeast(1),
                            )
                            drawImage(planeBitmap, dstSize = dst, filterQuality = FilterQuality.Low)
                        }
                    },
            )
            Spacer(
                Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val center = Offset(posX * size.width, posY * size.height)
                        drawPickerCursor(center, opaqueColor, resolvedContact, shadowColor)
                    },
            )
            ColorLoupeOverlay(loupe, opaqueColor, Modifier.fillMaxSize())
        }

        LabeledChannelSlider(
            label = stringResource(model.sliderLabel),
            shown = (z * model.sliderMax).roundToInt().toLong(),
            suffix = model.sliderSuffix,
            value = z,
            gradientStops = sliderStops,
            thumbColor = sliderThumbColor,
            onChange = { nextZ ->
                currentCommit(session.pickFromSpectrum(model, session.planeX, session.planeY, nextZ))
            },
        )
    }
}

private fun spectrumSliderStops(model: SpectrumModel, x: Float, y: Float): List<Color> {
    if (model == SpectrumModel.HSB) return RainbowStops
    val safeY = if (model == SpectrumModel.Lab) y else y.coerceIn(0.15f, 0.85f)
    val scratch = FloatArray(3)
    return listOf(0f, 0.25f, 0.5f, 0.75f, 1f).map { z -> Color(model.argb(x, safeY, z, scratch)) }
}

@Composable
internal fun ColorLoupeOverlay(state: ColorLoupeState, opaqueColor: Color, modifier: Modifier = Modifier) {
    val reduce = mochiReduceMotion()
    val scaleState = animateFloatAsState(
        if (state.active) 1f else 0f,
        if (state.active) MochiMotionTokens.Pop else MochiMotionTokens.Settle,
        label = "loupeScale",
    )
    val alphaState = animateFloatAsState(
        if (state.active) 1f else 0f,
        if (state.active) MochiMotionTokens.Fade else MochiMotionTokens.FadeOut,
        label = "loupeAlpha",
    )
    val density = LocalDensity.current
    val dark = MochiTheme.colorScheme.isDark
    val raisedLevel = MochiTheme.shadows.raised
    val shadowBase = MochiTheme.colorScheme.shadow

    Spacer(
        modifier.drawBehind {
            val alpha = if (reduce) (if (state.active) 1f else 0f) else alphaState.value.coerceIn(0f, 1f)
            if (alpha <= 0.005f) return@drawBehind
            val scale = if (reduce) 1f else scaleState.value.coerceAtLeast(0f)
            if (scale <= 0.01f) return@drawBehind

            val anchorX = state.touchX.coerceIn(0f, size.width)
            val anchorY = state.touchY.coerceIn(0f, size.height)
            val center = Offset(anchorX, anchorY - 44.dp.toPx() * (if (reduce) 1f else scale))
            val outerR = 19.dp.toPx() * scale
            val innerR = (outerR - 3.dp.toPx() * scale).coerceAtLeast(0f)
            val rect = Rect(center.x - outerR, center.y - outerR, center.x + outerR, center.y + outerR)
            val hairStroke = Stroke(0.5.dp.toPx())

            drawMochiShadow(rect, outerR, raisedLevel.resolve(density, dark, alpha), shadowBase, opaqueInterior = alpha >= 0.99f)
            drawCircle(Color.White.copy(alpha = alpha), radius = outerR, center = center)
            drawCircle(Color.Black.copy(alpha = 0.2f * alpha), radius = outerR, center = center, style = hairStroke)
            if (innerR > 0f) {
                drawCircle(opaqueColor.copy(alpha = alpha), radius = innerR, center = center)
                if (opaqueColor.luminance() > 0.78f) {
                    drawCircle(Color.Black.copy(alpha = 0.14f * alpha), radius = innerR, center = center, style = hairStroke)
                }
            }
        },
    )
}

internal fun DrawScope.drawPickerCursor(center: Offset, opaqueColor: Color, contactShadow: MochiMetaballShadow, shadowColor: Color) {
    val outerR = 12.dp.toPx()
    val innerR = (outerR - 2.5.dp.toPx()).coerceAtLeast(0f)
    val rect = Rect(center.x - outerR, center.y - outerR, center.x + outerR, center.y + outerR)
    drawMochiShadow(rect, outerR, contactShadow, shadowColor, opaqueInterior = true)
    drawCircle(Color.White, radius = outerR, center = center)
    drawCircle(Color.Black.copy(alpha = 0.26f), radius = outerR, center = center, style = Stroke(0.5.dp.toPx()))
    drawCircle(opaqueColor.copy(alpha = 1f), radius = innerR, center = center)
    if (opaqueColor.luminance() > 0.78f) {
        drawCircle(Color.Black.copy(alpha = 0.16f), radius = innerR, center = center, style = Stroke(0.5.dp.toPx()))
    }
}

@Composable
internal fun LabeledChannelSlider(
    label: String,
    shown: Long,
    suffix: String,
    value: Float,
    gradientStops: List<Color>,
    thumbColor: Color,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    checkerboard: Boolean = false,
) {
    var dragging by remember { mutableStateOf(false) }
    val footnote = MochiTheme.textStyles.footnote
    val labelStyle = remember(footnote) { footnote.copy(fontWeight = FontWeight.SemiBold) }
    val numStyle = remember(footnote) { footnote.copy(fontFeatureSettings = "tnum") }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = labelStyle, color = MochiTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            if (dragging) {
                Text("$shown$suffix", style = numStyle, color = MochiTheme.colorScheme.onSurfaceVariant)
            } else {
                MochiCounterText(
                    shown,
                    style = numStyle,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                    format = { "$it$suffix" },
                )
            }
        }
        ColorChannelSlider(
            value = value,
            onValueChange = onChange,
            gradientStops = gradientStops,
            thumbColor = thumbColor,
            modifier = Modifier.fillMaxWidth(),
            valueRange = valueRange,
            checkerboard = checkerboard,
            onDraggingChange = { dragging = it },
        )
    }
}

@Composable
internal fun ColorChannelSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    gradientStops: List<Color>,
    thumbColor: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    checkerboard: Boolean = false,
    onDraggingChange: (Boolean) -> Unit = {},
) {
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reduce = mochiReduceMotion()
    val haptics = rememberMochiHaptics()
    val currentHaptics by rememberUpdatedState(haptics)
    val scope = rememberCoroutineScope()

    val zeroSpan = valueRange.start.isNaN() || valueRange.endInclusive.isNaN() || valueRange.endInclusive <= valueRange.start
    val safeStart = if (valueRange.start.isNaN()) 0f else valueRange.start
    val safeRange = if (zeroSpan) safeStart..safeStart else valueRange
    val span = if (zeroSpan) 1f else valueRange.endInclusive - valueRange.start
    val cleanValue = when {
        zeroSpan -> safeStart
        value.isNaN() -> safeStart
        else -> value.coerceIn(valueRange.start, valueRange.endInclusive)
    }
    val rawFraction = if (zeroSpan) 0f else (cleanValue - valueRange.start) / span
    val fraction = if (rawFraction.isNaN()) 0f else rawFraction.coerceIn(0f, 1f)

    val anim = remember { ChannelSliderAnimState(fraction) }
    val currentFraction by rememberUpdatedState(fraction)
    val currentZeroSpan by rememberUpdatedState(zeroSpan)
    val currentRange by rememberUpdatedState(valueRange)
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnDrag by rememberUpdatedState(onDraggingChange)
    val shadows = MochiTheme.shadows
    val dark = MochiTheme.colorScheme.isDark
    val borderColor = MochiTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val shadowBase = MochiTheme.colorScheme.shadow
    val trackPathCache = remember { G2PathCache() }
    val innerPathCache = remember { G2PathCache() }

    SideEffect {
        anim.target = fraction
        anim.reduceMotion = reduce
        val pressTarget = if (anim.held) 1f else 0f
        if ((anim.pos != fraction || anim.press != pressTarget) && !anim.isRunning) {
            anim.ensureRunning(scope)
        }
    }

    Box(
        modifier
            .height(28.dp)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(cleanValue, safeRange, 0)
                if (enabled && !zeroSpan) {
                    setProgress { target ->
                        val r = currentRange
                        val bad = r.start.isNaN() || r.endInclusive.isNaN() || r.endInclusive <= r.start
                        if (!target.isNaN() && !bad) currentOnChange(target.coerceIn(r.start, r.endInclusive))
                        true
                    }
                }
            }
            .mochiPointerInput(enabled, rtl) {
                if (!enabled) return@mochiPointerInput
                val dirSign = if (rtl) -1f else 1f
                val trackHPx = 24.dp.toPx()
                val thumbZoneHalf = 22.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val left = trackHPx / 2f
                    val right = (size.width - trackHPx / 2f).coerceAtLeast(left + 1f)
                    val travel = (right - left).coerceAtLeast(1f)
                    val startFrac = currentFraction
                    val thumbCenterX = if (rtl) right - travel * startFrac else left + travel * startFrac
                    val onThumb = abs(down.position.x - thumbCenterX) <= thumbZoneHalf

                    fun emitFraction(f: Float, lastFrac: Float, isTrackTap: Boolean = false): Float {
                        val clamped = f.coerceIn(0f, 1f)
                        if (currentZeroSpan) return lastFrac
                        val r = currentRange
                        if (r.start.isNaN() || r.endInclusive.isNaN() || r.endInclusive <= r.start) return lastFrac
                        if (clamped != lastFrac) {
                            if (clamped == 0f || clamped == 1f || isTrackTap) {
                                currentHaptics.tick()
                            }
                            currentOnChange(r.start + clamped * (r.endInclusive - r.start))
                        }
                        return clamped
                    }

                    fun fractionAt(pxX: Float): Float {
                        val localX = if (rtl) size.width - pxX else pxX
                        return ((localX - left) / travel).coerceIn(0f, 1f)
                    }

                    var startedDrag = false
                    anim.held = true
                    anim.ensureRunning(scope)
                    try {
                        if (onThumb) {
                            var raw = startFrac
                            var last = startFrac
                            val dragChange = awaitTouchSlopOrCancellation(down.id) { c, over ->
                                if (abs(over.x) >= abs(over.y)) {
                                    c.consume()
                                    raw += over.x * dirSign / travel
                                }
                            }
                            if (dragChange != null) {
                                startedDrag = true
                                anim.dragging = true
                                currentOnDrag(true)
                                last = emitFraction(raw, last)
                                drag(dragChange.id) { c ->
                                    raw += (c.position.x - c.previousPosition.x) * dirSign / travel
                                    last = emitFraction(raw, last)
                                    c.consume()
                                }
                            }
                        } else {
                            val slop = viewConfiguration.touchSlop
                            var last = startFrac
                            while (true) {
                                val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (ch.isConsumed) break
                                if (!ch.pressed) {
                                    ch.consume()
                                    emitFraction(fractionAt(ch.position.x), last, isTrackTap = true)
                                    break
                                }
                                val dx = ch.position.x - down.position.x
                                val dy = ch.position.y - down.position.y
                                if (abs(dy) > slop && abs(dy) > abs(dx)) break
                                if (abs(dx) >= slop && abs(dx) >= abs(dy)) {
                                    ch.consume()
                                    startedDrag = true
                                    anim.dragging = true
                                    currentOnDrag(true)
                                    var raw = fractionAt(ch.position.x)
                                    last = emitFraction(raw, last)
                                    drag(ch.id) { c ->
                                        raw += (c.position.x - c.previousPosition.x) * dirSign / travel
                                        last = emitFraction(raw, last)
                                        c.consume()
                                    }
                                    break
                                }
                            }
                        }
                    } finally {
                        anim.held = false
                        anim.dragging = false
                        anim.ensureRunning(scope)
                        if (startedDrag) currentOnDrag(false)
                    }
                }
            }
            .drawBehind {
                val alpha = if (enabled) 1f else MochiDefaults.DisabledAlpha
                val trackH = 24.dp.toPx()
                val cy = size.height / 2f
                val trackRect = Rect(0f, cy - trackH / 2f, size.width, cy + trackH / 2f)
                val trackPath = trackPathCache.get(trackRect, trackH / 2f, 1f)
                val isRtl = layoutDirection == LayoutDirection.Rtl

                if (checkerboard) {
                    val innerRect = trackRect.deflate(1.dp.toPx())
                    if (innerRect.width > 0f && innerRect.height > 0f) {
                        clipPath(innerPathCache.get(innerRect, innerRect.height / 2f, 1f)) { drawCheckerRect(0f) }
                    }
                }

                val stops = if (gradientStops.size >= 2) gradientStops else listOf(thumbColor, thumbColor)
                val ordered = if (isRtl) stops.asReversed() else stops
                val brush = Brush.horizontalGradient(ordered, startX = 0f, endX = size.width.coerceAtLeast(1f))
                drawPath(trackPath, brush, alpha = alpha)

                val borderW = 0.5.dp.toPx()
                val borderRect = trackRect.deflate(borderW / 2f)
                if (borderRect.width > 0f && borderRect.height > 0f) {
                    drawPath(
                        innerPathCache.get(borderRect, borderRect.height / 2f, 1f),
                        borderColor,
                        alpha = alpha,
                        style = Stroke(borderW),
                    )
                }

                val left = trackH / 2f
                val right = (size.width - trackH / 2f).coerceAtLeast(left)
                val f = anim.pos.coerceIn(0f, 1f)
                val tx = if (isRtl) right - (right - left) * f else left + (right - left) * f
                val press = if (reduce) 0f else anim.press.coerceIn(0f, 1f)
                val outerR = lerp(10.dp.toPx(), 11.5.dp.toPx(), press)
                val innerR = (outerR - 2.5.dp.toPx()).coerceAtLeast(0f)
                val thumbCenter = Offset(tx, cy)
                val thumbRect = Rect(tx - outerR, cy - outerR, tx + outerR, cy + outerR)
                val resolvedShadow = lerp(shadows.contact, shadows.contactPressed, press).resolve(density, dark, alpha)
                drawMochiShadow(thumbRect, outerR, resolvedShadow, shadowBase, opaqueInterior = alpha >= 0.99f)
                drawCircle(Color.White.copy(alpha = alpha), radius = outerR, center = thumbCenter)
                drawCircle(Color.Black.copy(alpha = 0.22f * alpha), outerR, thumbCenter, style = Stroke(0.5.dp.toPx()))
                drawCircle(thumbColor.copy(alpha = alpha), radius = innerR, center = thumbCenter)
            },
    )
}

internal val PickerCorner = 12.dp
internal val CompactSegmentBehavior = MochiSegmentedDefaults.behavior(height = 34.dp, segmentPadding = 8.dp)
private val SpectrumModelLabels = persistentListOf("HSB", "HSL", "HCT", "Lab", "LCH")
private const val PlaneW = 96
private const val PlaneH = 80
