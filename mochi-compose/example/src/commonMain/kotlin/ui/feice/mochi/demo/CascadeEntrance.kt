// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package ui.feice.mochi.demo

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.ObserverModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.observeReads
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import kotlin.time.TimeSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.anim.MochiMotions

private val cascadeOrigin = TimeSource.Monotonic.markNow()

@Immutable
internal data class CatalogCascadeSession(val token: Int, val startTimeNanos: Long)

internal val LocalCatalogCascade = staticCompositionLocalOf<CatalogCascadeSession?> { null }

/**
 * 每次 [triggerKey] 变化（切换标签页或切换导航目录分组）时生成新一轮从上往下依次淡入并放大的入场会话。
 */
@Composable
internal fun rememberCascadeSession(triggerKey: Any?): CatalogCascadeSession {
    var token by remember { mutableIntStateOf(0) }
    var startNanos by remember { mutableLongStateOf(cascadeOrigin.elapsedNow().inWholeNanoseconds) }
    val lastKey = remember { arrayOf<Any?>(triggerKey) }
    if (lastKey[0] != triggerKey) {
        lastKey[0] = triggerKey
        token++
        startNanos = cascadeOrigin.elapsedNow().inWholeNanoseconds
    }
    return remember(token, startNanos) { CatalogCascadeSession(token, startNanos) }
}

/**
 * 仅在页面/面板进入激活态（`false → true`）或在激活态内切换 [extraTrigger] 时触发新一轮级联入场；
 * 退出激活态（`true → false`，如退场标签页淡出或侧边栏收拢变形）时保持原会话不变，避免退场内容提前闪隐。
 */
@Composable
internal fun rememberEnteringCascadeSession(active: Boolean, extraTrigger: Any? = Unit): CatalogCascadeSession {
    var token by remember { mutableIntStateOf(0) }
    var startNanos by remember { mutableLongStateOf(if (active) cascadeOrigin.elapsedNow().inWholeNanoseconds else 0L) }
    var wasActive by remember { mutableStateOf(active) }
    val lastTrigger = remember { arrayOf<Any?>(extraTrigger) }
    val entered = active && !wasActive
    val triggerChangedWhileActive = active && (lastTrigger[0] != extraTrigger)
    if (entered || triggerChangedWhileActive) {
        token++
        startNanos = cascadeOrigin.elapsedNow().inWholeNanoseconds
    }
    if (wasActive != active) {
        wasActive = active
    }
    if (lastTrigger[0] != extraTrigger) {
        lastTrigger[0] = extraTrigger
    }
    return remember(token, startNanos) { CatalogCascadeSession(token, startNanos) }
}

/** 首次出现时不播，只有 [triggerKey] 之后变化才开始新一轮级联入场。 */
@Composable
internal fun rememberSwitchCascadeSession(triggerKey: Any?): CatalogCascadeSession {
    val session = remember { arrayOf(triggerKey, CatalogCascadeSession(0, 0L)) }
    if (session[0] != triggerKey) {
        session[0] = triggerKey
        session[1] = CatalogCascadeSession((session[1] as CatalogCascadeSession).token + 1, cascadeOrigin.elapsedNow().inWholeNanoseconds)
    }
    return session[1] as CatalogCascadeSession
}

/**
 * 导航目录切换时的列表项级联入场修饰符：在切换后的首屏时间窗内按纵向位次从上往下依次延迟启动，
 * 透明度从 `0 → 1` 淡入、尺寸从 [minScale]（从小到大）弹性放大至 `1.0`；后续正常滚动滑入的新项直接以 `1.0` 显示不延迟。
 */
internal fun Modifier.mochiCascadeEntrance(
    rank: Int,
    session: CatalogCascadeSession? = null,
    minScale: Float = 0.85f,
    stepMillis: Long = 28L,
    extraDelayMillis: Long = 0L,
    maxDelayMillis: Long = 260L,
): Modifier = this then CascadeEntranceElement(
    rank = rank,
    explicitSession = session,
    minScale = minScale,
    stepMillis = stepMillis,
    extraDelayMillis = extraDelayMillis,
    maxDelayMillis = maxDelayMillis,
)

private data class CascadeEntranceElement(
    val rank: Int,
    val explicitSession: CatalogCascadeSession?,
    val minScale: Float,
    val stepMillis: Long,
    val extraDelayMillis: Long,
    val maxDelayMillis: Long,
) : ModifierNodeElement<CascadeEntranceNode>() {
    override fun create(): CascadeEntranceNode = CascadeEntranceNode(
        rank = rank,
        explicitSession = explicitSession,
        minScale = minScale,
        stepMillis = stepMillis,
        extraDelayMillis = extraDelayMillis,
        maxDelayMillis = maxDelayMillis,
    )

    override fun update(node: CascadeEntranceNode) {
        node.update(
            rank = rank,
            explicitSession = explicitSession,
            minScale = minScale,
            stepMillis = stepMillis,
            extraDelayMillis = extraDelayMillis,
            maxDelayMillis = maxDelayMillis,
        )
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiCascadeEntrance"
        properties["rank"] = rank
        properties["minScale"] = minScale
    }
}

private class CascadeEntranceNode(
    private var rank: Int,
    private var explicitSession: CatalogCascadeSession?,
    private var minScale: Float,
    private var stepMillis: Long,
    private var extraDelayMillis: Long,
    private var maxDelayMillis: Long,
) : Modifier.Node(),
    LayoutModifierNode,
    CompositionLocalConsumerModifierNode,
    ObserverModifierNode {
    private var progress by mutableFloatStateOf(1f)
    private var lastToken: Int = Int.MIN_VALUE
    private var activeJob: Job? = null

    private val layerBlock: GraphicsLayerScope.() -> Unit = {
        val p = progress.coerceIn(0f, 1f)
        if (p < 0.999f) {
            alpha = p
            val s = minScale + (1f - minScale) * p
            scaleX = s
            scaleY = s
            transformOrigin = TransformOrigin.Center
        } else {
            alpha = 1f
            scaleX = 1f
            scaleY = 1f
        }
    }

    override fun onAttach() {
        observeSession()
    }

    override fun onDetach() {
        activeJob?.cancel()
        activeJob = null
        lastToken = Int.MIN_VALUE
        progress = 1f
    }

    override fun onObservedReadsChanged() {
        observeSession()
    }

    fun update(
        rank: Int,
        explicitSession: CatalogCascadeSession?,
        minScale: Float,
        stepMillis: Long,
        extraDelayMillis: Long,
        maxDelayMillis: Long,
    ) {
        this.rank = rank
        this.explicitSession = explicitSession
        this.minScale = minScale
        this.stepMillis = stepMillis
        this.extraDelayMillis = extraDelayMillis
        this.maxDelayMillis = maxDelayMillis
        if (isAttached) {
            observeSession()
        }
    }

    @Suppress("SuspiciousCompositionLocalModifierRead")
    private fun observeSession() {
        var resolved: CatalogCascadeSession? = null
        observeReads {
            resolved = explicitSession ?: currentValueOf(LocalCatalogCascade)
        }
        syncSession(resolved)
    }

    private fun syncSession(session: CatalogCascadeSession?) {
        if (session == null) {
            activeJob?.cancel()
            activeJob = null
            lastToken = Int.MIN_VALUE
            progress = 1f
            return
        }
        if (session.token == lastToken) return
        lastToken = session.token
        activeJob?.cancel()
        val reduceMotion = currentValueOf(LocalMochiReduceMotion) == true
        val elapsedMs = (cascadeOrigin.elapsedNow().inWholeNanoseconds - session.startTimeNanos) / 1_000_000L
        val shouldAnimate = !reduceMotion && (elapsedMs in 0L..CascadeWindowMillis)
        if (!shouldAnimate) {
            progress = 1f
            return
        }
        progress = 0f
        val targetDelay = (rank.coerceAtLeast(0) * stepMillis + extraDelayMillis).coerceAtMost(maxDelayMillis)
        val remaining = (targetDelay - elapsedMs.coerceAtLeast(0L)).coerceAtLeast(0L)
        activeJob = coroutineScope.launch {
            if (remaining > 0L) delay(remaining)
            Animatable(0f).animateTo(1f, CascadeSpring) {
                progress = value
            }
            progress = 1f
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0, layerBlock = layerBlock)
        }
    }
}

private const val CascadeWindowMillis = 520L
private val CascadeSpring = MochiMotions.responseSpring(0.36f, 0.92f)
