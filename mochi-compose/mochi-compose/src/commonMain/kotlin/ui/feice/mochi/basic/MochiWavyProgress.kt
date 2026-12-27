// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.HalfPi
import ui.feice.mochi.utils.smoothstep

private const val TwoPi: Float = (PI * 2.0).toFloat()
private const val CompleteWaveCutoff: Float = 0.995f
private const val ActiveWaveEpsilon: Float = 0.005f
private const val IndeterminateSweepPeriodMillis: Int = 1800
private const val MaxLinearWaveSegments: Int = 256
private const val MaxRingWaveSegments: Int = 160

/**
 * 已完成部分带波浪的横向进度条，能明显看出任务仍在进行，适合播放和下载。
 * 页面里需要更安静的样式时用 [MochiProgressBar]。
 *
 * @param progress 完成的比例，范围 `0f` 到 `1f`。传 `null` 表示进度未知。
 * @param active 是否显示波浪。暂停时传 `false`，波浪会变平。
 * @param color 已完成部分的颜色。
 * @param trackColor 未完成部分的颜色。
 * @param strokeWidth 线条粗细。
 * @param amplitude 波浪高度。
 * @param wavelength 相邻两个波峰的距离。
 * @param gap 已完成和未完成部分之间的空隙。
 */
@Composable
public fun MochiWavyProgressBar(
    progress: Float?,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    color: Color = MochiTheme.colorScheme.primary,
    trackColor: Color = color.copy(alpha = MochiProgressDefaults.TrackAlpha),
    strokeWidth: Dp = MochiWavyProgressDefaults.LinearStrokeWidth,
    amplitude: Dp = MochiWavyProgressDefaults.LinearAmplitude,
    wavelength: Dp = MochiWavyProgressDefaults.LinearWavelength,
    gap: Dp = MochiWavyProgressDefaults.TrackGap,
) {
    val indeterminate = progress == null
    val cleanProgress = sanitizeWavyProgress(progress)
    val reduceMotion = mochiReduceMotion()

    val animatedProgress by animateFloatAsState(
        targetValue = cleanProgress,
        animationSpec = if (reduceMotion) snap() else MochiMotionTokens.Page,
        label = "wavy-bar-progress",
    )
    val displayProgress = if (reduceMotion) cleanProgress else animatedProgress.coerceIn(0f, 1f)

    val targetWave = resolveTargetWaveFactor(active = active, reduceMotion = reduceMotion, progress = progress)
    val animatedWave by animateFloatAsState(
        targetValue = targetWave,
        animationSpec = if (reduceMotion) snap() else MochiMotionTokens.Settle,
        label = "wavy-bar-amplitude",
    )
    val effectiveWave = if (reduceMotion) 0f else animatedWave.coerceIn(0f, 1f)

    val clock = rememberWavyClock(
        indeterminate = indeterminate,
        active = active,
        reduceMotion = reduceMotion,
        effectiveWave = effectiveWave,
    )

    val safeStroke = strokeWidth.coerceAtLeast(0.dp)
    val safeAmplitude = amplitude.coerceAtLeast(0.dp)
    val defaultHeight = safeStroke + safeAmplitude * 2

    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(defaultHeight)
            .semantics {
                progressBarRangeInfo = if (indeterminate) {
                    ProgressBarRangeInfo.Indeterminate
                } else {
                    ProgressBarRangeInfo(cleanProgress, 0f..1f)
                }
            }
            .drawWithCache {
                val strokePx = safeStroke.toPx()
                val rawAmpPx = safeAmplitude.toPx()
                val wavelengthPx = wavelength.toPx().coerceAtLeast(1f)
                val gapPx = gap.toPx().coerceAtLeast(0f)
                val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val wavePath = Path()

                onDrawBehind {
                    val totalW = size.width
                    val totalH = size.height
                    if (totalW <= 0f || totalH <= 0f || strokePx <= 0f) return@onDrawBehind

                    val cy = totalH * 0.5f
                    val halfCap = min(strokePx * 0.5f, totalW * 0.5f)
                    val usableStart = halfCap
                    val usableEnd = (totalW - halfCap).coerceAtLeast(usableStart)
                    val usableSpan = (usableEnd - usableStart).coerceAtLeast(0f)
                    val maxAmpPx = min(rawAmpPx, ((totalH - strokePx) * 0.5f).coerceAtLeast(0f))
                    val activeAmpPx = maxAmpPx * effectiveWave
                    val rtl = layoutDirection == LayoutDirection.Rtl

                    if (indeterminate) {
                        val cycle = if (reduceMotion) 0.5f else clock.indeterminateCycle
                        val window = resolveLinearIndeterminateWindow(cycle)
                        val segStart = usableStart + usableSpan * window.startFraction
                        val segEnd = usableStart + usableSpan * window.endFraction
                        val clearance = if (gapPx > 0.5f) gapPx + strokePx else 0f

                        if (clearance <= 0f) {
                            drawDirectionalLine(usableStart, usableEnd, cy, totalW, rtl, trackColor, stroke)
                        } else {
                            val leftTrackEnd = segStart - clearance
                            if (leftTrackEnd >= usableStart) {
                                drawDirectionalLine(usableStart, leftTrackEnd, cy, totalW, rtl, trackColor, stroke)
                            }
                            val rightTrackStart = segEnd + clearance
                            if (rightTrackStart <= usableEnd) {
                                drawDirectionalLine(rightTrackStart, usableEnd, cy, totalW, rtl, trackColor, stroke)
                            }
                        }

                        if (window.endFraction > window.startFraction + 0.002f) {
                            buildLinearWavyPath(
                                outPath = wavePath,
                                startX = segStart,
                                endX = segEnd,
                                centerY = cy,
                                totalWidth = totalW,
                                amplitudePx = activeAmpPx,
                                wavelengthPx = wavelengthPx,
                                strokePx = strokePx,
                                phaseRad = clock.phase,
                                rtl = rtl,
                            )
                            drawPath(wavePath, color = color, style = stroke)
                        }
                    } else {
                        val p = displayProgress.coerceIn(0f, 1f)
                        val activeEnd = usableStart + usableSpan * p
                        if (gapPx <= 0.5f) {
                            drawDirectionalLine(usableStart, usableEnd, cy, totalW, rtl, trackColor, stroke)
                        } else if (p <= 0.001f) {
                            drawDirectionalLine(usableStart, usableEnd, cy, totalW, rtl, trackColor, stroke)
                        } else {
                            val trackStart = activeEnd + gapPx + strokePx
                            if (trackStart <= usableEnd) {
                                drawDirectionalLine(trackStart, usableEnd, cy, totalW, rtl, trackColor, stroke)
                            }
                        }

                        if (p > 0.001f) {
                            buildLinearWavyPath(
                                outPath = wavePath,
                                startX = usableStart,
                                endX = max(usableStart, activeEnd),
                                centerY = cy,
                                totalWidth = totalW,
                                amplitudePx = activeAmpPx,
                                wavelengthPx = wavelengthPx,
                                strokePx = strokePx,
                                phaseRad = clock.phase,
                                rtl = rtl,
                            )
                            drawPath(wavePath, color = color, style = stroke)
                        }
                    }
                }
            },
    )
}

/**
 * 已完成部分带波浪的环形进度，中间可以放百分比或图标。需要更安静的样式时用 [MochiProgressRing]。
 *
 * @param progress 完成的比例，范围 `0f` 到 `1f`。传 `null` 表示进度未知。
 * @param active 是否显示波浪。暂停时传 `false`，波浪会变平。
 * @param size 圆环直径。
 * @param strokeWidth 圆环粗细。
 * @param amplitude 波浪高度。
 * @param waves 一整圈有几个波浪。
 * @param color 已完成部分的颜色。
 * @param trackColor 未完成部分的颜色。
 * @param content 圆环中间的内容。
 */
@Composable
public fun MochiWavyProgressRing(
    progress: Float?,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    size: Dp = MochiWavyProgressDefaults.RingSize,
    strokeWidth: Dp = MochiWavyProgressDefaults.RingStrokeWidth,
    amplitude: Dp = MochiWavyProgressDefaults.RingAmplitude,
    waves: Int = MochiWavyProgressDefaults.RingWaves,
    color: Color = MochiTheme.colorScheme.primary,
    trackColor: Color = color.copy(alpha = MochiProgressDefaults.TrackAlpha),
    content: (@Composable () -> Unit)? = null,
) {
    val indeterminate = progress == null
    val cleanProgress = sanitizeWavyProgress(progress)
    val reduceMotion = mochiReduceMotion()

    val animatedProgress by animateFloatAsState(
        targetValue = cleanProgress,
        animationSpec = if (reduceMotion) snap() else MochiMotionTokens.Page,
        label = "wavy-ring-progress",
    )
    val displayProgress = if (reduceMotion) cleanProgress else animatedProgress.coerceIn(0f, 1f)

    val targetWave = resolveTargetWaveFactor(active = active, reduceMotion = reduceMotion, progress = progress)
    val animatedWave by animateFloatAsState(
        targetValue = targetWave,
        animationSpec = if (reduceMotion) snap() else MochiMotionTokens.Settle,
        label = "wavy-ring-amplitude",
    )
    val effectiveWave = if (reduceMotion) 0f else animatedWave.coerceIn(0f, 1f)

    val clock = rememberWavyClock(
        indeterminate = indeterminate,
        active = active,
        reduceMotion = reduceMotion,
        effectiveWave = effectiveWave,
    )

    val safeSize = size.coerceAtLeast(0.dp)
    val safeStroke = strokeWidth.coerceAtLeast(0.dp)
    val safeAmplitude = amplitude.coerceAtLeast(0.dp)
    val safeWaves = waves.coerceAtLeast(1)

    Box(
        modifier = modifier
            .size(safeSize)
            .semantics {
                progressBarRangeInfo = if (indeterminate) {
                    ProgressBarRangeInfo.Indeterminate
                } else {
                    ProgressBarRangeInfo(cleanProgress, 0f..1f)
                }
            }
            .drawWithCache {
                val strokePx = safeStroke.toPx()
                val rawAmpPx = safeAmplitude.toPx()
                val gapClearancePx = 4.dp.toPx()
                val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val wavePath = Path()

                onDrawBehind {
                    val minDim = this.size.minDimension
                    if (minDim <= 0f || strokePx <= 0f) return@onDrawBehind
                    val maxOuterRadius = minDim * 0.5f
                    val halfStroke = strokePx * 0.5f
                    if (maxOuterRadius <= halfStroke) return@onDrawBehind

                    val maxSafeAmp = ((maxOuterRadius - halfStroke) * 0.35f).coerceAtLeast(0f)
                    val ampLimit = min(rawAmpPx, maxSafeAmp)
                    val baseRadius = (maxOuterRadius - halfStroke - ampLimit).coerceAtLeast(0f)
                    if (baseRadius <= 0.5f) return@onDrawBehind

                    val activeAmpPx = ampLimit * effectiveWave
                    val cx = this.size.width * 0.5f
                    val cy = this.size.height * 0.5f
                    val center = Offset(cx, cy)
                    val arcTopLeft = Offset(cx - baseRadius, cy - baseRadius)
                    val arcSize = Size(baseRadius * 2f, baseRadius * 2f)
                    val gapDeg = (((strokePx + gapClearancePx) / baseRadius) * (180f / PI.toFloat())).coerceAtMost(45f)

                    if (indeterminate) {
                        val cycle = if (reduceMotion) 0f else clock.indeterminateCycle
                        val startDeg = -90f + 360f * cycle
                        val sweepDeg = if (reduceMotion) {
                            120f
                        } else {
                            165f + 85f * sin(TwoPi * cycle)
                        }
                        val trackSweepDeg = 360f - sweepDeg - gapDeg * 2f
                        if (trackSweepDeg > 1f) {
                            drawArc(
                                color = trackColor,
                                startAngle = startDeg + sweepDeg + gapDeg,
                                sweepAngle = trackSweepDeg,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = stroke,
                            )
                        }
                        buildCircularWavyPath(
                            outPath = wavePath,
                            centerX = cx,
                            centerY = cy,
                            baseRadius = baseRadius,
                            startAngleRad = startDeg * (PI.toFloat() / 180f),
                            sweepAngleRad = sweepDeg * (PI.toFloat() / 180f),
                            amplitudePx = activeAmpPx,
                            waves = safeWaves,
                            phaseRad = clock.phase,
                        )
                        drawPath(wavePath, color = color, style = stroke)
                    } else {
                        val p = displayProgress.coerceIn(0f, 1f)
                        if (p <= 0.001f) {
                            drawCircle(color = trackColor, radius = baseRadius, center = center, style = stroke)
                        } else {
                            val activeDeg = 360f * p
                            if (p < CompleteWaveCutoff) {
                                val trackSweepDeg = 360f - activeDeg - gapDeg * 2f
                                if (trackSweepDeg > 1f) {
                                    drawArc(
                                        color = trackColor,
                                        startAngle = -90f + activeDeg + gapDeg,
                                        sweepAngle = trackSweepDeg,
                                        useCenter = false,
                                        topLeft = arcTopLeft,
                                        size = arcSize,
                                        style = stroke,
                                    )
                                }
                            }
                            if (p >= 0.999f && activeAmpPx <= 0.02f) {
                                drawCircle(color = color, radius = baseRadius, center = center, style = stroke)
                            } else {
                                buildCircularWavyPath(
                                    outPath = wavePath,
                                    centerX = cx,
                                    centerY = cy,
                                    baseRadius = baseRadius,
                                    startAngleRad = -HalfPi,
                                    sweepAngleRad = TwoPi * p,
                                    amplitudePx = activeAmpPx,
                                    waves = safeWaves,
                                    phaseRad = clock.phase,
                                )
                                drawPath(wavePath, color = color, style = stroke)
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        content?.invoke()
    }
}

@Stable
internal class WavyClockState(initialCycle: Float) {
    var phase: Float by mutableFloatStateOf(0f)
    var indeterminateCycle: Float by mutableFloatStateOf(initialCycle)
}

@Composable
private fun rememberWavyClock(indeterminate: Boolean, active: Boolean, reduceMotion: Boolean, effectiveWave: Float): WavyClockState {
    val clock = remember { WavyClockState(initialCycle = 0.35f) }
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    val running = windowFocused && !reduceMotion && (effectiveWave > ActiveWaveEpsilon || (indeterminate && active))

    LaunchedEffect(running, indeterminate, active) {
        if (!running) return@LaunchedEffect
        var lastFrameNanos = -1L
        val phaseSpeed = TwoPi * (1000f / MochiWavyProgressDefaults.PhasePeriodMillis.toFloat())
        val sweepSpeed = 1000f / IndeterminateSweepPeriodMillis.toFloat()
        while (true) {
            withInfiniteAnimationFrameNanos { nowNanos ->
                if (lastFrameNanos >= 0L) {
                    val dt = ((nowNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
                    clock.phase = (clock.phase + dt * phaseSpeed) % TwoPi
                    if (indeterminate && active) {
                        clock.indeterminateCycle = (clock.indeterminateCycle + dt * sweepSpeed) % 1f
                    }
                }
                lastFrameNanos = nowNanos
            }
        }
    }
    return clock
}

internal fun sanitizeWavyProgress(progress: Float?): Float = progress?.takeUnless(Float::isNaN)?.coerceIn(0f, 1f) ?: 0f

internal fun resolveTargetWaveFactor(active: Boolean, reduceMotion: Boolean, progress: Float?): Float {
    if (!active || reduceMotion) return 0f
    if (progress == null) return 1f
    val clean = sanitizeWavyProgress(progress)
    return if (clean < CompleteWaveCutoff) 1f else 0f
}

/**
 * 端点平滑收敛包络：使活跃段起点 `s = 0` 与终点 `s = activeLen` 的正弦位移归零，避免圆头端点上下摆动。
 */
internal fun wavyEndpointEnvelope(s: Float, activeLen: Float, taperLen: Float): Float {
    if (activeLen <= 0f || taperLen <= 0f) return 0f
    val clampedTaper = min(taperLen, activeLen * 0.5f)
    if (clampedTaper <= 0f) return 0f
    return smoothstep(0f, clampedTaper, s) * smoothstep(0f, clampedTaper, activeLen - s)
}

@JvmInline
internal value class IndeterminateWindow(private val packed: Long) {
    constructor(startFraction: Float, endFraction: Float) : this(
        (startFraction.toRawBits().toLong() shl 32) or (endFraction.toRawBits().toLong() and 0xFFFFFFFFL),
    )

    val startFraction: Float get() = Float.fromBits((packed ushr 32).toInt())
    val endFraction: Float get() = Float.fromBits(packed.toInt())
}

/**
 * 线性不确定进度的单周期窗口：在 `u = 0` 与 `u = 1` 处完整进入/滑出轨道，保证循环边界零跳变。
 */
internal fun resolveLinearIndeterminateWindow(cycle: Float): IndeterminateWindow {
    val u = ((cycle % 1f) + 1f) % 1f
    val eased = u * u * (3f - 2f * u)
    val span = 0.32f + 0.22f * sin(PI.toFloat() * u)
    val head = (-0.02f + (1.04f + span) * eased).coerceIn(0f, 1f)
    val tail = (-0.02f + (1.04f + span) * eased - span).coerceIn(0f, 1f)
    return IndeterminateWindow(tail, max(tail, head))
}

internal fun buildLinearWavyPath(
    outPath: Path,
    startX: Float,
    endX: Float,
    centerY: Float,
    totalWidth: Float,
    amplitudePx: Float,
    wavelengthPx: Float,
    strokePx: Float,
    phaseRad: Float,
    rtl: Boolean,
) {
    outPath.rewind()
    val activeLen = (endX - startX).coerceAtLeast(0f)
    fun mapX(x: Float): Float = if (rtl) totalWidth - x else x

    if (activeLen <= 0.5f || amplitudePx <= 0.01f || wavelengthPx <= 1f) {
        outPath.moveTo(mapX(startX), centerY)
        outPath.lineTo(mapX(max(startX + 0.01f, endX)), centerY)
        return
    }

    val k = TwoPi / wavelengthPx
    val taperLen = min(wavelengthPx * 0.5f, activeLen * 0.5f)
    val shortScale = smoothstep(strokePx, max(strokePx * 2f, wavelengthPx * 0.75f), activeLen)
    val effectiveAmp = amplitudePx * shortScale
    if (effectiveAmp <= 0.01f) {
        outPath.moveTo(mapX(startX), centerY)
        outPath.lineTo(mapX(endX), centerY)
        return
    }

    val rawSteps = ceil(activeLen / max(wavelengthPx / 16f, 1.5f)).toInt()
    val steps = rawSteps.coerceIn(4, MaxLinearWaveSegments)
    for (i in 0..steps) {
        val s = activeLen * (i.toFloat() / steps.toFloat())
        val x = startX + s
        val env = wavyEndpointEnvelope(s, activeLen, taperLen)
        val y = centerY + effectiveAmp * env * sin(k * x - phaseRad)
        val drawX = mapX(x)
        if (i == 0) {
            outPath.moveTo(drawX, y)
        } else {
            outPath.lineTo(drawX, y)
        }
    }
}

internal fun buildCircularWavyPath(
    outPath: Path,
    centerX: Float,
    centerY: Float,
    baseRadius: Float,
    startAngleRad: Float,
    sweepAngleRad: Float,
    amplitudePx: Float,
    waves: Int,
    phaseRad: Float,
) {
    outPath.rewind()
    val safeSweep = sweepAngleRad.coerceIn(0f, TwoPi)
    val safeWaves = waves.coerceAtLeast(1)
    if (safeSweep <= 0.002f) {
        val x = centerX + baseRadius * cos(startAngleRad)
        val y = centerY + baseRadius * sin(startAngleRad)
        outPath.moveTo(x, y)
        outPath.lineTo(x + 0.01f, y)
        return
    }

    val taperRad = min(PI.toFloat() / safeWaves.toFloat(), safeSweep * 0.5f)
    val shortScale = smoothstep(0.08f, max(0.22f, TwoPi / safeWaves.toFloat()), safeSweep)
    val effectiveAmp = amplitudePx * shortScale
    val steps = max(12, ceil((safeSweep / TwoPi) * safeWaves * 16f).toInt()).coerceAtMost(MaxRingWaveSegments)

    for (i in 0..steps) {
        val localAngle = safeSweep * (i.toFloat() / steps.toFloat())
        val theta = startAngleRad + localAngle
        val env = if (effectiveAmp <= 0.01f) {
            0f
        } else {
            wavyEndpointEnvelope(localAngle, safeSweep, taperRad)
        }
        val r = baseRadius + effectiveAmp * env * sin(safeWaves * theta - phaseRad)
        val x = centerX + r * cos(theta)
        val y = centerY + r * sin(theta)
        if (i == 0) {
            outPath.moveTo(x, y)
        } else {
            outPath.lineTo(x, y)
        }
    }
}

private fun DrawScope.drawDirectionalLine(
    startX: Float,
    endX: Float,
    centerY: Float,
    totalWidth: Float,
    rtl: Boolean,
    color: Color,
    stroke: Stroke,
) {
    val sx = if (rtl) totalWidth - startX else startX
    val ex = if (rtl) totalWidth - endX else endX
    drawLine(
        color = color,
        start = Offset(sx, centerY),
        end = Offset(ex, centerY),
        strokeWidth = stroke.width,
        cap = stroke.cap,
    )
}
