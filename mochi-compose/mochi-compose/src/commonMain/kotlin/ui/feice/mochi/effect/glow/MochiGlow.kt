// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glow

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.effect.elastic.MochiFollowSpring
import ui.feice.mochi.gesture.awaitMochiPress
import ui.feice.mochi.gesture.isInScrollContainer
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiRuntimeShader
import ui.feice.mochi.utils.RuntimeBrush
import ui.feice.mochi.utils.canDrawRuntimeShader
import ui.feice.mochi.utils.usesDirectGl

/*
 * 按压高光（iOS 26 交互式玻璃的「按哪亮哪」）：
 * - 柔光：以手指为中心的一大片体积光，中间柔和饱满、到半径附近平滑暗下去，不画贴边描边
 * - 光心不贴手指，用一根弹簧带阻尼地追过去（拖动有拖尾和惯性）
 * 状态（MochiGlowState）和画法分开：同一份状态既能画在普通 Compose 形状上（Modifier.mochiGlow），
 * 也能交给融球渲染器画在 shader 里（drawMochiMetaball 的 glow 参数），两边算法一致。
 */

/**
 * 按住时手指处亮光的外观。
 *
 * @property color 亮光的颜色。
 * @property followResponse 亮光跟上手指的快慢，数值越小跟得越紧。
 * @property followDamping 亮光停下时的稳定程度。`1f` 表示不来回晃动。
 */
@Immutable
public data class MochiGlowSpec(
    /** 光的颜色（带 alpha，alpha 就是最大亮度） */
    val color: Color,
    /** 光心追手指的弹簧：响应时间（秒） */
    val followResponse: Float = 0.32f,
    /** 光心追手指的弹簧：阻尼比（< 1 有一点回弹） */
    val followDamping: Float = 0.78f,
)

/** 按压光晕的颜色和半径计算规则。 */
public object MochiGlowDefaults {
    /**
     * 创建亮光的默认外观，会根据深浅色调整亮度。
     *
     * @param color 亮光的颜色。
     */
    @Composable
    public fun spec(color: Color = Color.White.copy(alpha = if (MochiTheme.colorScheme.isDark) 0.22f else 0.3f)): MochiGlowSpec =
        remember(color) { MochiGlowSpec(color) }

    /**
     * 按大小算光半径：短边 × 1.2 + 长边 × 0.15，限制在 [MinRadius]..[MaxRadius]。
     * 主要看短边：又宽又矮的元素光不会铺满一大片；大面板封顶，不会整块发白。
     */
    public fun radius(size: Size, density: Density): Float = with(density) {
        val short = min(size.width, size.height)
        val long = max(size.width, size.height)
        (short * 1.2f + long * 0.15f).coerceIn(MinRadius.toPx(), MaxRadius.toPx())
    }

    /** 小控件的光晕半径下限。 */
    public val MinRadius: Dp = 40.dp

    /** 大面积表面的光晕半径上限，避免整块发白。 */
    public val MaxRadius: Dp = 160.dp

    /** 按在元素上时的光半径 = 元素长边 × 这个倍数 */
    @Deprecated("新代码用 MochiGlowDefaults.radius(size, density) 计算像素半径", ReplaceWith("1.1f"))
    public const val ElementRadiusFactor: Float = 1.1f

    /** 大面积表面（面板、弹窗）上的光半径 */
    @Deprecated("新代码用 MochiGlowDefaults.radius(size, density) 计算像素半径", ReplaceWith("200.dp", "androidx.compose.ui.unit.dp"))
    public val SurfaceRadius: Dp = 200.dp

    /** 大面积表面上的光强度（铺得大就收一点，不然一大片发白） */
    public const val SurfaceIntensity: Float = 0.85f
}

/**
 * 控制一处亮光的位置和亮度，用 [rememberMochiGlowState] 创建。
 * 位置可以使用元素内部、窗口或屏幕坐标，只要前后一致。
 */
@Stable
public class MochiGlowState internal constructor(
    spec: MochiGlowSpec,
    private val pointer: (() -> Offset)?,
    private val followScope: CoroutineScope? = null,
) {
    /** 当前光晕的配色和跟手参数。 */
    public var spec: MochiGlowSpec by mutableStateOf(spec)
        internal set

    private val intensityAnim = Animatable(0f)
    private val radiusAnim = Animatable(0f)
    private var targetState by mutableStateOf(Offset.Zero)
    private val followSpring = MochiFollowSpring(spec.followResponse, spec.followDamping)
    private var followJob: Job? = null

    /** 当前亮度 0..1 */
    public val intensity: Float get() = intensityAnim.value

    /** 亮光当前的半径，单位为像素。 */
    public val radius: Float get() = radiusAnim.value

    /** 光半径正在去的目标值 */
    public val radiusTarget: Float get() = radiusAnim.targetValue

    /** 光心（带阻尼地追着 [target]） */
    public var center: Offset by mutableStateOf(Offset.Zero)
        private set

    /** 手指是否还按着。只有按着时 [grow] 才生效，松手后的淡出不会被拉回来 */
    public var held: Boolean by mutableStateOf(false)
        private set

    /** 亮光正在移向的位置。 */
    public val target: Offset get() = pointer?.invoke() ?: targetState

    /** 手指移动：光心带阻尼地追过去 */
    public fun moveTo(p: Offset) {
        targetState = p
        if (held || intensityAnim.value > 0.001f) {
            ensureFollowLoop()
        }
    }

    /**
     * 按下时点亮。
     *
     * @param at 起始位置。传 `null` 时使用当前位置。
     * @param radius 完全展开后的半径，单位为像素。
     * @param intensity 亮度，`1f` 为正常亮度。
     */
    public suspend fun press(at: Offset? = null, radius: Float, intensity: Float = 1f) {
        if (at != null) targetState = at
        val wasIdle = intensityAnim.value <= 0.001f
        held = true
        if (wasIdle) {
            val t = target
            followSpring.snapTo(t)
            center = t
        }
        ensureFollowLoop()
        coroutineScope {
            radiusAnim.snapTo(radius * 0.35f)
            launch { radiusAnim.animateTo(radius, MochiMotions.responseSpring(0.6f, 1f)) }
            launch { intensityAnim.animateTo(intensity, MochiMotions.responseSpring(0.2f, 1f)) }
        }
    }

    /**
     * 按着的时候换到更大的元素上（比如从按钮滑进面板）：光平滑长大到 radius。
     * 没按着时不做任何事。
     */
    public suspend fun grow(radius: Float, intensity: Float) {
        if (!held) return
        ensureFollowLoop()
        coroutineScope {
            launch { radiusAnim.animateTo(max(radiusAnim.targetValue, radius), MochiMotions.responseSpring(0.5f, 1f)) }
            launch { intensityAnim.animateTo(intensity, MochiMotions.responseSpring(0.3f, 1f)) }
        }
    }

    /** 标记松手（不动画）。需要和别的动画一起启动时先调这个 */
    public fun markReleased() {
        held = false
    }

    /** 松手时让亮光淡出。 */
    public suspend fun release() {
        held = false
        if (intensityAnim.value > 0.001f) {
            ensureFollowLoop()
        }
        intensityAnim.animateTo(0f, MochiMotions.responseSpring(0.5f, 1f))
    }

    /** 直接设定亮度、半径、光心（测试 / 截图用） */
    internal suspend fun snapTo(intensity: Float, radius: Float, center: Offset) {
        intensityAnim.snapTo(intensity)
        radiusAnim.snapTo(radius)
        followSpring.snapTo(center)
        this.center = center
    }

    /** 触发节点在按住中途被卸载或禁用时释放高光，避免状态残留常亮 */
    internal fun cancelFromDetach() {
        if (held || intensityAnim.value > 0f) {
            held = false
            followJob?.cancel()
            followJob = null
            followScope?.launch { intensityAnim.snapTo(0f) }
        }
    }

    /**
     * 惰性启动光心跟随协程：仅在按下 / 移动 / 淡出期间运行，收敛或淡出到 0 后立刻退出，
     * 静止态 0 协程、0 全局 Snapshot ApplyObserver。
     */
    private fun ensureFollowLoop() {
        if (followJob?.isActive == true) return
        val scope = followScope ?: return
        var launched: Job? = null
        launched = scope.launch {
            try {
                while (held || intensityAnim.value > 0.001f) {
                    followSpring.response = spec.followResponse
                    followSpring.dampingRatio = spec.followDamping
                    val t = target
                    val next = followSpring.stepFrame(t)
                    center = next
                    if ((next - t).getDistance() < 0.3f && followSpring.velocity.getDistance() < 5f) {
                        followSpring.snapTo(t)
                        center = t
                        if (pointer == null) {
                            if (target == t) break
                        } else {
                            if (!held && intensityAnim.value <= 0.001f) break
                            snapshotFlow { target != t || (!held && intensityAnim.value <= 0.001f) }.first { it }
                        }
                    }
                }
            } finally {
                if (followJob === launched) followJob = null
            }
        }
        followJob = launched
    }
}

/**
 * 创建并记住一处亮光的状态。
 *
 * @param spec 亮光的外观。
 * @param pointer 返回亮光要跟随的位置，用于几个元素共用同一个手指位置。传 `null` 时用 [MochiGlowState.moveTo] 更新。
 */
@Composable
public fun rememberMochiGlowState(spec: MochiGlowSpec = MochiGlowDefaults.spec(), pointer: (() -> Offset)? = null): MochiGlowState {
    val scope = rememberCoroutineScope()
    val state = remember(scope) { MochiGlowState(spec, pointer, scope) }
    state.spec = spec
    return state
}

/**
 * 在元素上画出亮光，只负责显示，由 [state] 控制何时点亮。
 * 需要自动响应按下时，直接用 [mochiPressGlow]。
 *
 * @param state 控制位置和亮度的状态。
 * @param shape 亮光不会超出这个形状。
 * @param origin 返回元素左上角在 [state] 坐标里的位置。使用元素内部坐标时不需要设置。
 */
public fun Modifier.mochiGlow(state: MochiGlowState, shape: Shape, origin: () -> Offset = { Offset.Zero }): Modifier = this
    .drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        onDrawBehind { drawGlow(state, outline, state.center - origin()) }
    }

/**
 * 按住时手指处发亮，并跟着手指移动，松手后淡出。库里的按钮已经带有这个效果，它用于自己写的可点击内容。
 * 不处理点击，可以与 `clickable` 一起使用。
 *
 * @param state 用 [rememberMochiGlowState] 创建的状态。
 * @param shape 亮光不会超出这个形状，应与元素的形状相同。
 * @param radius 亮光半径。传 `null` 时按元素大小决定。
 */
public fun Modifier.mochiPressGlow(state: MochiGlowState, shape: Shape, radius: Dp? = null): Modifier = this
    .then(PressGlowElement(state, radius))
    .mochiGlow(state, shape)

private data class PressGlowElement(val state: MochiGlowState, val radius: Dp?) : ModifierNodeElement<PressGlowNode>() {
    override fun create(): PressGlowNode = PressGlowNode(state, radius)

    override fun update(node: PressGlowNode) {
        if (node.state != state || node.radius != radius) {
            node.state = state
            node.radius = radius
            node.pointer.resetPointerInputHandler()
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiPressGlow"
    }
}

/**
 * 按压高光的手势：和按压形变共用同一套触摸节奏（[awaitMochiPress]）——滚动容器里延迟亮起、滚动接手就淡出、
 * 快速轻点也补一次亮起再淡出，两者总是同时开始、同时结束
 */
private class PressGlowNode(var state: MochiGlowState, var radius: Dp?) : DelegatingNode() {
    private var release: Job? = null
    private var pressJob: Job? = null
    private var activePress = false

    val pointer = delegate(
        SuspendingPointerInputModifierNode {
            val inScroll = isInScrollContainer()
            awaitEachGesture {
                val r = radius?.toPx() ?: MochiGlowDefaults.radius(size.toSize(), this)
                awaitMochiPress(
                    inScrollContainer = inScroll,
                    onPress = { p ->
                        activePress = true
                        release?.cancel()
                        pressJob?.cancel()
                        pressJob = coroutineScope.launch { state.press(p, r) }
                    },
                    onMove = { state.moveTo(it) },
                    onRelease = { hold ->
                        release?.cancel()
                        release = coroutineScope.launch {
                            if (hold > 0L) delay(hold)
                            pressJob?.cancel()
                            activePress = false
                            state.release()
                        }
                    },
                )
            }
        },
    )

    override fun onDetach() {
        val wasActive = activePress || pressJob?.isActive == true || release?.isActive == true
        activePress = false
        pressJob?.cancel()
        pressJob = null
        release?.cancel()
        release = null
        if (wasActive) {
            state.cancelFromDetach()
        }
    }
}

/**
 * 普通 Compose 形状上的高光画法，和融球 shader 里的 glowOver 共享同一套无描边体积光模型：
 * 0.85·exp(−r³·1.6)（r = 距离 / 半径），相加叠一层柔和体积感，不画贴边描边。
 */
internal fun DrawScope.drawGlow(
    state: MochiGlowState,
    outline: Outline,
    center: Offset,
    intensityScale: Float = 1f,
    @Suppress("UNUSED_PARAMETER") base: Color = Color.Unspecified,
) {
    val a = (state.intensity * intensityScale).coerceIn(0f, 1f)
    if (a <= 0.01f) return
    val color = state.spec.color
    val gr = state.radius.coerceAtLeast(1f)
    drawGlowBody(outline, color, color.alpha * a, center, gr)
}

private const val BrushCacheSlots = 16

/**
 * 柔光本体：相加（plus）一层光。不用颜色减淡：浅色底上很容易冲成一片白，浅色按钮上的字就看不清了
 */
internal fun DrawScope.drawGlowBody(outline: Outline, color: Color, alpha: Float, center: Offset, radius: Float) {
    val a = (alpha * GlowPlusWeight).coerceIn(0f, 1f)
    if (a <= 1e-4f) return
    if (!usesDirectGl && canDrawRuntimeShader()) {
        val brush = glowShapeShader.get()!!.prepare(color, a, center, radius)
        drawOutline(outline, brush, blendMode = BlendMode.Plus)
        return
    }
    val brush = glowBodyCache.get()!!.prepare(color, center, radius)
    drawOutline(outline, brush, alpha = a, blendMode = BlendMode.Plus)
}

/** 柔光本体相加的量 */
internal const val GlowPlusWeight = 0.28f

private const val BodyStopCount = 12
private const val BodyEnd = (BodyStopCount - 1) * 0.16f
private val BodyPositions = List(BodyStopCount) { (it * 0.16f) / BodyEnd }
private val BodyWeights = FloatArray(BodyStopCount) { i ->
    if (i == BodyStopCount - 1) {
        0f
    } else {
        val r = i * 0.16f
        (0.85f * exp(-r * r * r * 1.6f)).coerceIn(0f, 1f)
    }
}

/** 带抖动的柔光着色器，同一线程上的所有控件共用。 */
private class GlowShapeShader {
    private val shader = MochiRuntimeShader(GLOW_SHAPE_AGSL)
    private val brush = RuntimeBrush(shader)

    fun prepare(color: Color, amount: Float, center: Offset, radius: Float): ShaderBrush {
        shader.setFloatUniform("uTouch", center.x, center.y)
        shader.setFloatUniform("uGlowR", radius.coerceAtLeast(0.01f))
        shader.setFloatUniform("uAmount", amount)
        val rgb = color.convert(ColorSpaces.Srgb)
        shader.setFloatUniform("uGlowRgb", rgb.red, rgb.green, rgb.blue)
        return brush.brush
    }
}

private val glowShapeShader = object : ThreadLocal<GlowShapeShader>() {
    override fun initialValue(): GlowShapeShader = GlowShapeShader()
}

/** 按颜色缓存单位圆渐变，按压时仅更新画刷的缩放和平移。 */
private class GlowBodyBrushCache {
    private val keys = IntArray(BrushCacheSlots)
    private val brushes = arrayOfNulls<ShaderBrush>(BrushCacheSlots)
    private var size = 0
    private val matrix = Matrix()

    fun prepare(color: Color, center: Offset, radius: Float): ShaderBrush {
        val rgb = color.copy(alpha = 1f).toArgb() and 0x00FFFFFF
        var index = 0
        while (index < size && keys[index] != rgb) index++
        val brush = if (index < size) {
            brushes[index]!!
        } else {
            val colors = List(BodyStopCount) { i ->
                val alpha = (BodyWeights[i] * 255f + 0.5f).toInt().coerceIn(0, 255)
                Color((alpha shl 24) or rgb)
            }
            index = if (size < BrushCacheSlots) size++ else BrushCacheSlots - 1
            ShaderBrush(RadialGradientShader(Offset.Zero, 1f, colors, BodyPositions))
        }
        for (i in index downTo 1) {
            keys[i] = keys[i - 1]
            brushes[i] = brushes[i - 1]
        }
        keys[0] = rgb
        brushes[0] = brush
        val r = (radius * BodyEnd).coerceAtLeast(0.01f)
        matrix.reset()
        matrix.translate(center.x, center.y)
        matrix.scale(r, r)
        brush.transform = matrix
        return brush
    }
}

private val glowBodyCache = object : ThreadLocal<GlowBodyBrushCache>() {
    override fun initialValue(): GlowBodyBrushCache = GlowBodyBrushCache()
}
