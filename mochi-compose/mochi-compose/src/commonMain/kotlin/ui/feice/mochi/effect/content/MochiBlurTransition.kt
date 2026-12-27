// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.VectorizedFiniteAnimationSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.anim.MochiSprings
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.anim.mochiSpring
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.LocalTextStyle
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.utils.needsGlBlur
import ui.feice.mochi.utils.smoothstep

/**
 * 内容替换时模糊过渡的参数。常用的几种可以直接用 [MochiBlurTransitions]。
 *
 * @property blur 完全消失时的模糊半径。设备不支持模糊时只改变透明度和大小。
 * @property scale 新内容出现时从多大开始。
 * @property slide 移动的距离，按内容自身高度的倍数计算。`0f` 表示不移动。
 * @property enter 新内容出现的动画。
 * @property exit 旧内容消失的动画。
 * @property overflow 内容画出自身边界多远。内容带有阴影时需要设置，否则过渡中阴影会被切掉。
 * @property exitScale 旧内容消失时变到多大，默认与 [scale] 相同。
 */
@Immutable
public data class MochiBlurTransition(
    val blur: Dp = 7.dp,
    val scale: Float = 0.86f,
    val slide: Float = 0f,
    val enter: AnimationSpec<Float> = ContentEnterSpring,
    val exit: AnimationSpec<Float> = ContentExitSpring,
    val overflow: Dp = 0.dp,
    val exitScale: Float = scale,
)

/**
 * 内容入场默认弹簧：对齐 SwiftUI iOS 17+ `Animation.default` / `Spring.smooth`（周期约 0.48–0.50s、临界阻尼 bounce = 0），
 * 给散焦收束留足可感知的对焦时间，同时避免文字缩放与透明度过冲。
 */
internal val ContentEnterSpring: AnimationSpec<Float> = MochiSprings.smooth(480, visibilityThreshold = 0.001f)

/** 内容退场默认弹簧：280ms 临界阻尼，旧内容先让开，避免和新内容叠在一起看不清。 */
internal val ContentExitSpring: AnimationSpec<Float> = MochiSprings.smooth(280, visibilityThreshold = 0.001f)

/** 保留内部别名兼容同包引用。 */
internal val ContentSpring: AnimationSpec<Float> = ContentEnterSpring

/** 独立元素显隐入场弹簧：460ms 带极轻微空间弹性（bounce = 0.08），透明度与模糊仍截断在 [0, 1]。 */
private val AppearEnterSpring: AnimationSpec<Float> = mochiSpring(460, bounce = 0.08, visibilityThreshold = 0.001f)

/**
 * 计数器伴随字符与滑动数字的入场弹簧：440ms、微回弹（bounce = 0.14，阻尼比 0.86），
 * 与弧面数字滚轮（约 445ms、9.5% 过冲）节奏一致，回弹仅体现在位移与缩放上。
 */
internal val CounterSpring: AnimationSpec<Float> = mochiSpring(440, bounce = 0.14, visibilityThreshold = 0.001f)

/** 内置的几种模糊替换 */
public object MochiBlurTransitions {
    /** 文字、图标换成别的（对应 `.blurReplace(.downUp)`）：旧内容缩小散焦先退，新内容从小放大平滑对焦 */
    public val Replace: MochiBlurTransition = MochiBlurTransition()

    /** 出现 / 消失：从更小（0.78）、更柔和散焦（9.dp）里生长落定，收起时干脆退回 */
    public val Appear: MochiBlurTransition = MochiBlurTransition(
        blur = 9.dp,
        scale = 0.78f,
        enter = AppearEnterSpring,
        exit = ContentExitSpring,
    )

    /**
     * 一屏里很多文字跟着打字一起换（输入法候选、搜索联想、筛选结果）：微弱连续模糊、轻微缩放，
     * 旧的约 200ms 临界阻尼让开、新的约 320ms 平滑清楚，兼顾高频响应与柔和度。
     */
    public val Subtle: MochiBlurTransition = MochiBlurTransition(
        blur = 3.5.dp,
        scale = 0.96f,
        enter = MochiSprings.smooth(320, visibilityThreshold = 0.001f),
        exit = MochiSprings.smooth(200, visibilityThreshold = 0.001f),
    )

    /**
     * 景深切换（键盘在按键区和 emoji 面板之间切换的那种）：旧内容缩小退到后面、很快淡掉，
     * 新内容稍等一下从略大缩回原大、淡入，两份不会同时清楚。默认不模糊；要模糊用 copy(blur = …)。
     */
    public val Depth: MochiBlurTransition = MochiBlurTransition(
        blur = 0.dp,
        scale = 1.04f,
        exitScale = 0.95f,
        enter = DelayedFloatSpec(
            DepthEnterDelayMs,
            MochiSprings.smooth(380, visibilityThreshold = 0.001f),
        ),
        exit = MochiSprings.smooth(220, visibilityThreshold = 0.001f),
    )

    /** 数字和单位变化使用的过渡，沿变化方向移动并轻微回弹。 */
    public val Counter: MochiBlurTransition = MochiBlurTransition(
        blur = 5.dp,
        scale = 0.94f,
        slide = 0.55f,
        enter = CounterSpring,
        exit = ContentExitSpring,
    )
}

/** 叠在原位的一份内容：p = 1 完全显出，0 完全隐去 */
private class BlurSlot<T>(val key: T, initial: Float) {
    val p by lazy(LazyThreadSafetyMode.NONE) { MochiSpringState(initial) }

    /** 隐去时往哪边偏：+1 往下、−1 往上（乘上内容高度和 slide） */
    var sign by mutableFloatStateOf(0f)

    /** 隐去态缩放基准（仅在起止静止点刷新，半途折返不跳变） */
    var hiddenScale by mutableFloatStateOf(1f)

    /** 正在退场 */
    var leaving by mutableStateOf(false)
    var job: Job? = null

    /** 只在「是否处于过渡中」切换时变化，静止态 p == 1 时不挂载硬件图层 */
    val active: Boolean by derivedStateOf { p.isRunning || p.value != 1f }
}

/** 先等 [delayMs] 毫秒（停在起点）再按 [inner] 走：景深切换里新内容等旧的先让开。 */
internal class DelayedFloatSpec(private val delayMs: Int, val inner: FiniteAnimationSpec<Float>) : FiniteAnimationSpec<Float> {
    override fun <V : AnimationVector> vectorize(converter: TwoWayConverter<Float, V>): VectorizedFiniteAnimationSpec<V> =
        DelayedVectorized(delayMs * 1_000_000L, inner.vectorize(converter))

    override fun equals(other: Any?): Boolean = other is DelayedFloatSpec && other.delayMs == delayMs && other.inner == inner

    override fun hashCode(): Int = delayMs * 31 + inner.hashCode()
}

private class DelayedVectorized<V : AnimationVector>(private val delayNanos: Long, private val inner: VectorizedFiniteAnimationSpec<V>) :
    VectorizedFiniteAnimationSpec<V> {
    override fun getValueFromNanos(playTimeNanos: Long, initialValue: V, targetValue: V, initialVelocity: V): V = if (playTimeNanos <
        delayNanos
    ) {
        initialValue
    } else {
        inner.getValueFromNanos(playTimeNanos - delayNanos, initialValue, targetValue, initialVelocity)
    }

    override fun getVelocityFromNanos(playTimeNanos: Long, initialValue: V, targetValue: V, initialVelocity: V): V = if (playTimeNanos <
        delayNanos
    ) {
        initialVelocity
    } else {
        inner.getVelocityFromNanos(playTimeNanos - delayNanos, initialValue, targetValue, initialVelocity)
    }

    override fun getDurationNanos(initialValue: V, targetValue: V, initialVelocity: V): Long =
        delayNanos + inner.getDurationNanos(initialValue, targetValue, initialVelocity)
}

/** 景深切换：新内容等多久再出来、旧内容多快淡掉（毫秒）。 */
private const val DepthEnterDelayMs = 60

private class CrossfadeActivation {
    var active: Boolean = false
}

/**
 * 内容变化时，旧内容变模糊消失，新内容变清晰出现。适合图标、按钮内容和小块信息的替换。
 * 只替换文字时用 [MochiBlurText]，控制显示和隐藏用 [MochiBlurVisibility]，整页切换用 [MochiBlurPortal]。
 *
 * 过渡期间占用的大小也会平滑变化。系统关闭动画时直接替换。
 *
 * @param targetState 当前状态，改变时播放过渡。
 * @param transition 过渡的参数。
 * @param direction 移动方向：`1` 向上，`-1` 向下，`0` 不移动。只在 [MochiBlurTransition.slide] 不为 `0f` 时有效。
 * @param contentAlignment 新旧内容大小不同时如何对齐。
 * @param content 根据状态显示的内容。
 */
@Composable
public fun <T> MochiBlurCrossfade(
    targetState: T,
    modifier: Modifier = Modifier,
    transition: MochiBlurTransition = MochiBlurTransitions.Replace,
    direction: Int = 0,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable (T) -> Unit,
) {
    // 首次替换也保留原槽位和调用位置，避免退出层里的 remember 状态或滚轮进度被重建。
    val slots = remember { mutableStateListOf(BlurSlot(targetState, 1f)) }
    val activation = remember { CrossfadeActivation() }
    if (!activation.active && slots.first().key != targetState) activation.active = true
    val active = activation.active
    if (active) {
        val scope = rememberCoroutineScope()
        val reduce = mochiReduceMotion()
        LaunchedEffect(targetState, reduce) {
            if (reduce) {
                slots.forEach { it.job?.cancel() }
                slots.removeAll { it.key != targetState }
                val slot = slots.firstOrNull() ?: BlurSlot(targetState, 1f).also { slots.add(it) }
                slot.leaving = false
                slot.p.snapTo(1f)
                return@LaunchedEffect
            }
            val d = direction.coerceIn(-1, 1).toFloat()
            for (s in slots.toList()) {
                // 连续换到第三项时，上一轮已退场的内容按原来的速度走完。
                if (s.key == targetState || s.leaving) continue
                if (s.p.value == 1f && s.p.velocity == 0f) {
                    s.sign = -d
                    s.hiddenScale = transition.exitScale
                }
                s.leaving = true
                s.job?.cancel()
                s.job = scope.launch {
                    s.p.animateTo(0f, transition.exit)
                    slots.remove(s)
                }
            }
            val s = slots.firstOrNull { it.key == targetState } ?: BlurSlot(targetState, 0f).also {
                it.sign = d
                it.hiddenScale = transition.scale
                slots.add(it)
            }
            val enter = transition.enter
            // 景深进入的等待只用于新图层，已经可见的图层中途折返时直接接续。
            val spec = if (s.leaving && enter is DelayedFloatSpec) enter.inner else enter
            s.leaving = false
            s.job?.cancel()
            s.job = scope.launch { s.p.animateTo(1f, spec) }
        }
    }

    Layout(
        content = {
            for (s in slots) {
                key(s) {
                    BlurLayer(s, transition, active, contentAlignment) { content(s.key) }
                }
            }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(loose) }
        val w: Int
        val h: Int
        if (placeables.all { it.width == placeables[0].width && it.height == placeables[0].height }) {
            // 新旧一样大（数字换数字、同宽的字）：不读进度，过渡期间不会每帧重新排版（连带外面一层层的父布局）
            w = placeables.firstOrNull()?.width ?: 0
            h = placeables.firstOrNull()?.height ?: 0
        } else {
            // 占位大小 = 各份内容的大小按显出程度加权平均
            var sw = 0f
            var sh = 0f
            var sp = 0f
            placeables.forEachIndexed { i, pl ->
                // 退场内容移出 slots 后，可能先测量、后重组，按序号取会错位。进度要跟着内容自己走。
                val p = (measurables[i].layoutId as BlurSlot<*>).p.value.coerceIn(0f, 1f)
                sw += pl.width * p
                sh += pl.height * p
                sp += p
            }
            w = if (sp > 0.001f) (sw / sp).roundToInt() else 0
            h = if (sp > 0.001f) (sh / sp).roundToInt() else 0
        }
        // 出现 / 消失时另一份是空的（大小 0），加权平均自然从 0 长出来 / 缩回 0
        val lw = w.coerceIn(constraints.minWidth, constraints.maxWidth)
        val lh = h.coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(lw, lh) {
            placeables.forEach { pl ->
                val o = contentAlignment.align(IntSize(pl.width, pl.height), IntSize(lw, lh), layoutDirection)
                pl.place(o)
            }
        }
    }
}

/** 同档复用效果对象，避免只改变位移或透明度时使 HWUI 的模糊缓存失效。 */
internal fun mochiCachedBlur(blur: Float): RenderEffect? {
    val level = steppedBlurLevel(blur)
    if (level < 0) return null
    return BlurCache[level] ?: run {
        val r = StepRatio.pow(level)
        layerBlurEffect(r, r, TileMode.Decal).also { BlurCache[level] = it }
    }
}

internal const val StepRatio = 1.5f
private val LnStep = ln(StepRatio)

/** 1.5^10 ≈ 58px，更大的按它算 */
internal const val MaxBlurLevel = 10

private val BlurCache = arrayOfNulls<RenderEffect>(MaxBlurLevel + 1)

/** 录制、合成与选档按同一半径判断是否需要模糊。 */
internal fun scaledBlurRadius(px: Float): Float {
    if (!MochiGraphics.blur) return 0f
    val radius = px * MochiGraphics.blurScale
    return if (radius.isFinite() && radius >= 0.75f) radius else 0f
}

/** 原尺寸和降采样模糊共用档位，负值表示跳过模糊。 */
internal fun steppedBlurLevel(px: Float): Int {
    val radius = scaledBlurRadius(px)
    if (radius == 0f) return -1
    return (ln(radius) / LnStep).roundToInt().coerceIn(0, MaxBlurLevel)
}

/**
 * 不透明度与模糊错峰曲线：
 * - 不透明度在 p ∈ [0, 0.86] 提前升满，避免细笔画在高斯模糊摊薄墨迹后再叠乘低 alpha 造成中段发灰掏空；
 * - 模糊按 `1 - p^1.6` 变化：退场（p 从 1 降下）初期斜率更陡，第一时间柔化旧字锐边避免重影；
 *   入场后半程在文字已具备饱满浓度后连续平滑收束至 0，呈现清晰的光学对焦尾段。
 */
private const val BlurAlphaFullAt = 0.86f
private const val BlurCurveExponent = 1.6f

internal fun slotBlurAlpha(p: Float): Float = smoothstep(0f, BlurAlphaFullAt, p.coerceIn(0f, 1f))

private fun <T> layerBlur(s: BlurSlot<T>, transition: MochiBlurTransition): Dp {
    val p = s.p.value.coerceIn(0f, 1f)
    if (slotBlurAlpha(p) < 0.01f || p >= 0.997f) return 0.dp
    return transition.blur * (1f - p.pow(BlurCurveExponent))
}

@Composable
private fun <T> BlurLayer(
    s: BlurSlot<T>,
    transition: MochiBlurTransition,
    active: Boolean,
    alignment: Alignment,
    content: @Composable () -> Unit,
) {
    // 没有换过内容时不创建弹簧、模糊层和动画协程。
    val layer = if (active) {
        val blurRadius = remember(s, transition) { { layerBlur(s, transition) } }
        val layerAlpha = remember(s) { { slotBlurAlpha(s.p.value) } }
        Modifier.then(BlurSlotTransformElement(s, transition))
            .mochiBlurLayer(continuous = true, overflow = transition.overflow, alpha = layerAlpha, radius = blurRadius)
    } else {
        Modifier
    }
    Box(Modifier.layoutId(s).then(layer), contentAlignment = alignment) { content() }
}

private class BlurSlotTransformElement<T>(val slot: BlurSlot<T>, val transition: MochiBlurTransition) :
    ModifierNodeElement<BlurSlotTransformNode<T>>() {
    override fun create(): BlurSlotTransformNode<T> = BlurSlotTransformNode(slot, transition)

    override fun update(node: BlurSlotTransformNode<T>) {
        node.slot = slot
        node.transition = transition
    }

    override fun hashCode(): Int = slot.hashCode() * 31 + transition.hashCode()

    override fun equals(other: Any?): Boolean =
        other is BlurSlotTransformElement<*> && other.slot === slot && other.transition == transition

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiBlurSlotTransform"
    }
}

private class BlurSlotTransformNode<T>(var slot: BlurSlot<T>, var transition: MochiBlurTransition) :
    Modifier.Node(),
    LayoutModifierNode {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val pl = measurable.measure(constraints)
        return layout(pl.width, pl.height) {
            val s = slot
            if (!s.active) {
                pl.place(0, 0)
            } else {
                pl.placeWithLayer(0, 0) {
                    val tr = transition
                    val p = s.p.value.coerceIn(0f, 1f)
                    val a = slotBlurAlpha(p)
                    val blur = layerBlur(s, tr)
                    val delegatedToBlurLayer = !needsGlBlur && (tr.overflow > 0.dp || continuousBlurRadius(blur.toPx()) > 0f)
                    if (delegatedToBlurLayer) {
                        this.alpha = 1f
                    } else {
                        mochiBlurAlpha(a, blur, continuous = true)
                    }
                    // 缩放和位移用没截断的进度：带微回弹的预设（Appear / Counter）收尾弹性体现在几何变换上，透明度与模糊照样截断
                    val raw = s.p.value
                    val hiddenScale = s.hiddenScale
                    val k = hiddenScale + (1f - hiddenScale) * raw
                    scaleX = k
                    scaleY = k
                    translationY = s.sign * (1f - raw) * tr.slide * size.height
                }
            }
        }
    }
}

/**
 * 用模糊过渡显示或隐藏内容，旁边的内容会平滑让出位置。
 * 希望旁边的内容明显移开、且不使用模糊时，用 [MochiRoomVisibility]。
 *
 * @param visible 是否显示。
 * @param transition 过渡的参数。
 * @param contentAlignment 过渡期间内容如何对齐。
 * @param content 要显示或隐藏的内容。
 */
@Composable
public fun MochiBlurVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    transition: MochiBlurTransition = MochiBlurTransitions.Appear,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable () -> Unit,
) {
    MochiBlurCrossfade(visible, modifier, transition, contentAlignment = contentAlignment) { if (it) content() }
}

/**
 * 文字变化时使用模糊过渡，例如按钮从「播放」变为「暂停」。文字没有变化时不会播放。
 * 数字用 [MochiCounterText]，有前后顺序的文字用 [MochiRollText]。
 *
 * @param text 当前文字。
 * @param color 文字颜色。
 * @param style 文字样式。
 * @param maxLines 最多显示几行。
 * @param overflow 放不下时如何处理。
 * @param minFontScale 放不下时，字号最多缩小到原来的几倍。`1f` 表示不缩小。
 * @param transition 过渡的参数。
 * @param contentAlignment 新旧文字长度不同时如何对齐。
 */
@Composable
public fun MochiBlurText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    minFontScale: Float = 1f,
    transition: MochiBlurTransition = MochiBlurTransitions.Replace,
    contentAlignment: Alignment = Alignment.CenterStart,
) {
    MochiBlurCrossfade(text, modifier, transition, contentAlignment = contentAlignment) {
        Text(
            text = it,
            color = color,
            style = style,
            maxLines = maxLines,
            overflow = overflow,
            softWrap = maxLines != 1,
            minFontScale = minFontScale,
        )
    }
}
