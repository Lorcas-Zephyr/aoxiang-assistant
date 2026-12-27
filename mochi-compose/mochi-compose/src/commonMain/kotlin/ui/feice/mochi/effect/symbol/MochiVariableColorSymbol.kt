// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.symbol

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.utils.smoothstep

/**
 * [MochiVariableColorSymbol] 各层依次亮起的方式。
 *
 * @property cumulative 亮过的层是否保持亮起。为 `false` 时每次只亮一层。
 * @property reversing 亮到最后一层后是否按相反顺序返回。
 * @property hideInactiveLayers 没有亮起的层是否完全隐藏。为 `false` 时只变淡。
 */
@Immutable
public data class MochiVariableColorStyle(
    val cumulative: Boolean = false,
    val reversing: Boolean = false,
    val hideInactiveLayers: Boolean = false,
)

/** 分层图标动画的默认时长和透明度。 */
public object MochiVariableColorDefaults {
    /** 每一层走过的时长（毫秒）；一遍 = (层数 + 1) × 它，往返时 = 2 × 层数 × 它 */
    public const val StepMillis: Int = 200

    /** 没有亮起的层的透明度。 */
    public const val InactiveAlpha: Float = 0.3f
}

/**
 * 由几层组成、可以依次亮起的图标，适合信号强度、音量，以及正在搜索或连接的状态。
 *
 * @param layers 各层图形，按亮起的顺序排列，尺寸必须相同。
 * @param contentDescription 读屏念出的名称。只作装饰时传 `null`。
 * @param tint 图标颜色。
 * @param size 图标边长。
 * @param value 强度，范围 `0f` 到 `1f`，决定静止时亮起几层。
 * @param trigger 变成新的值时，各层依次亮起一遍。
 * @param isActive 是否循环播放，例如正在连接时传 `true`。
 * @param style 各层亮起的方式。
 * @param options 播放次数和速度。
 */
@Composable
public fun MochiVariableColorSymbol(
    layers: ImmutableList<ImageVector>,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    size: Dp = MochiSymbolDefaults.Size,
    value: Float = 1f,
    trigger: Any? = null,
    isActive: Boolean = false,
    style: MochiVariableColorStyle = MochiVariableColorStyle(),
    options: MochiSymbolEffectOptions = MochiSymbolEffectOptions.Default,
) {
    val painters = ArrayList<VectorPainter>(layers.size)
    for (layer in layers) {
        key(layer) { painters.add(rememberVectorPainter(layer)) }
    }
    val filter = remember(tint) { if (tint != Color.Unspecified) ColorFilter.tint(tint) else null }
    val scope = rememberCoroutineScope()
    val driver = remember { VariableColorDriver(trigger) }
    driver.period = variablePeriod(layers.size, style)
    driver.speed = options.speed.coerceAtLeast(0.01f)
    LaunchedEffect(trigger) { driver.onTrigger(trigger, options.repeatCount.coerceAtLeast(1), scope) }
    LaunchedEffect(isActive) { driver.setActive(isActive, scope) }

    val semantics = if (contentDescription != null) {
        Modifier.semantics {
            this.contentDescription = contentDescription
            role = Role.Image
        }
    } else {
        Modifier
    }
    Canvas(modifier.then(semantics).size(size)) {
        val n = painters.size
        if (n == 0) return@Canvas
        val inactive = if (style.hideInactiveLayers) 0f else MochiVariableColorDefaults.InactiveAlpha
        val env = driver.envelope.coerceIn(0f, 1f)
        val u = if (env > 0f) (driver.time / driver.period).let { it - floor(it) } else 0f
        for (i in 0 until n) {
            val rest = if (value > i.toFloat() / n) 1f else inactive
            val a = if (env > 0f) {
                val lit = inactive + (1f - inactive) * layerBrightness(i, n, u, style)
                rest + (lit - rest) * env
            } else {
                rest
            }
            if (a <= 0.001f) continue
            with(painters[i]) { draw(this@Canvas.size, alpha = a.coerceIn(0f, 1f), colorFilter = filter) }
        }
    }
}

/** 一遍的时长（秒，原速） */
private fun variablePeriod(n: Int, style: MochiVariableColorStyle): Float {
    val step = MochiVariableColorDefaults.StepMillis / 1000f
    val k = max(n, 1)
    return if (style.reversing) 2f * k * step else (k + 1) * step
}

/** 第 [i] 层在一遍里进度 [u] 时的亮度 0..1 */
private fun layerBrightness(i: Int, n: Int, u: Float, style: MochiVariableColorStyle): Float {
    val tri = 1f - abs(2f * u - 1f)
    return if (!style.cumulative) {
        // 亮的位置从第一层之前走到最后一层之后（往返时走到最后一层再回来）
        val c = if (style.reversing) -1f + tri * n else -1f + u * (n + 1)
        smoothstep(0f, 1f, 1f - abs(c - i))
    } else if (style.reversing) {
        smoothstep(0f, 1f, (tri * n - i).coerceIn(0f, 1f))
    } else {
        // 前 75% 一层层亮满，后 25% 一起暗回去
        val fill = smoothstep(0f, 1f, (u / 0.75f * n - i).coerceIn(0f, 1f))
        fill * (1f - smoothstep(0.75f, 1f, u))
    }
}

/** 驱动可变颜色的时钟：离散触发播 N 遍，状态开着时循环；强度包络让静止样子和点亮动画之间平滑交接 */
private class VariableColorDriver(private var lastTrigger: Any?) {
    var time by mutableFloatStateOf(0f)
    var envelope by mutableFloatStateOf(0f)
    var period = 1f
    var speed = 1f

    private var end = 0f
    private var discretePlaying = false
    private var wantActive = false
    private val spring = SymbolSpring()
    private var clock = 0f
    private var job: Job? = null

    fun onTrigger(t: Any?, cycles: Int, scope: CoroutineScope) {
        if (t == lastTrigger) return
        lastTrigger = t
        if (t == null || t == false || wantActive) return
        if (job?.isActive == true && discretePlaying) {
            end = max(end, (floor(time / period) + 1f + cycles) * period)
            return
        }
        if (job?.isActive != true) {
            time = 0f
            clock = 0f
        }
        discretePlaying = true
        end = time + cycles * period
        start(scope)
    }

    fun setActive(active: Boolean, scope: CoroutineScope) {
        if (active == wantActive) return
        wantActive = active
        if (active) {
            if (job?.isActive != true) {
                time = 0f
                clock = 0f
                spring.snap(0f)
            } else if (discretePlaying) {
                spring.snap(envelope)
            }
            discretePlaying = false
            spring.retarget(1f, clock, SymbolCurves.FadeInResponse, 1f)
        } else {
            spring.retarget(0f, clock, SymbolCurves.FadeOutResponse, 1f)
        }
        start(scope)
    }

    private fun running(): Boolean = if (discretePlaying) time < end else wantActive || !spring.settled(clock)

    private fun step(dt: Float) {
        clock += dt
        if (discretePlaying) {
            time = min(end, time + dt * speed)
            val ramp = min(EnvelopeRamp, period * 0.25f)
            envelope = smoothstep(0f, ramp, time) * (1f - smoothstep(end - ramp, end, time))
        } else {
            // 一直开着时只留一遍以内的时间，长时间运行也不丢精度
            time = (time + dt * speed) % (period * 64f)
            envelope = spring.value(clock)
        }
    }

    private fun start(scope: CoroutineScope) {
        if (job?.isActive == true) return
        job = scope.launch {
            var last = -1L
            try {
                while (running()) {
                    withFrameNanos { now ->
                        val dt = if (last < 0L) 0f else ((now - last) / 1_000_000_000f).coerceIn(0f, 0.1f)
                        last = now
                        step(dt)
                    }
                }
            } finally {
                discretePlaying = false
                if (!wantActive) {
                    envelope = 0f
                    time = 0f
                }
            }
        }
    }
}

/** 离散播放开头、结尾的淡入淡出时长（秒）：静止样子和点亮动画之间不硬切 */
private const val EnvelopeRamp = 0.12f
