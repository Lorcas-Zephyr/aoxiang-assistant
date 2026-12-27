// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.isReduceMotion
import ui.feice.mochi.basic.platform.compactPlatformTextStyle
import ui.feice.mochi.effect.glass.MochiVibrant
import ui.feice.mochi.gesture.awaitMochiPress
import ui.feice.mochi.gesture.isInScrollContainer
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.LocalTextStyle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiHaptics
import ui.feice.mochi.utils.rememberMochiHaptics
import ui.feice.mochi.utils.supportsBlend

/**
 * 圆形按键的数字键盘，用于锁屏密码和拨号。需要在表单里输入数字时用 [MochiIntField]，它会使用系统键盘。
 *
 * 键盘只负责按键，不显示也不保存已经输入的内容。空间不够时按键会按比例缩小。
 *
 * @param onDigit 按下数字键时立即调用，参数是 0 到 9。
 * @param showLetters 是否在数字下方显示字母，例如 2 下方的 ABC。
 * @param showPlus 是否在 0 下方显示「+」，用于拨号。
 * @param vibrancy 让按键透出背后的颜色，适合放在壁纸上。传 `null` 时使用 [colors] 里的底色。
 * @param haptics 按键时是否震动。
 * @param onDigitLongPress 长按数字键时调用。按下时已经调用过一次 [onDigit]，例如长按 0 输入「+」时，需要先删掉刚输入的 0。
 * @param bottomStart 左下角的内容，例如「取消」。
 * @param bottomEnd 右下角的内容，例如删除按钮。
 */
@Composable
public fun MochiKeypad(
    onDigit: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: MochiKeypadColors = MochiKeypadDefaults.colors(),
    showLetters: Boolean = true,
    showPlus: Boolean = false,
    vibrancy: MochiKeypadVibrancy? = null,
    haptics: Boolean = true,
    onDigitLongPress: ((Int) -> Unit)? = null,
    bottomStart: (@Composable BoxScope.() -> Unit)? = null,
    bottomEnd: (@Composable BoxScope.() -> Unit)? = null,
) {
    val themeHaptics = rememberMochiHaptics()
    val activeHaptics = if (haptics) themeHaptics else MochiHaptics.NoOp
    val currentHaptics by rememberUpdatedState(activeHaptics)
    val currentOnDigit by rememberUpdatedState(onDigit)
    val currentLongPress by rememberUpdatedState(onDigitLongPress)
    // 每个键一份稳定的回调：重组时元素比较相等，不用每次更新节点
    val press = remember {
        Array(10) { d ->
            {
                currentHaptics.tick()
                currentOnDigit(d)
            }
        }
    }
    val longPress = remember {
        Array(10) { d ->
            {
                val cb = currentLongPress
                if (cb != null) {
                    currentHaptics.longPress()
                    cb(d)
                }
            }
        }
    }
    val hasLongPress = onDigitLongPress != null
    // Android 10 以下没有图层混合，活力退回普通底色（MochiVibrant 那边会把遮罩原样画出来）
    val vibrant = vibrancy?.takeIf { supportsBlend }
    val metrics = remember { KeypadMetrics() }
    val policy = remember(metrics) { KeypadMeasurePolicy(metrics) }
    val styles = MochiTheme.textStyles
    val digitStyle = remember(styles.displaySmall) {
        styles.displaySmall.copy(
            platformStyle = compactPlatformTextStyle,
            lineHeightStyle = CompactLineHeightStyle,
        )
    }
    val letterStyle = remember(styles.labelSmall) {
        styles.labelSmall.copy(
            fontWeight = FontWeight.SemiBold,
            letterSpacing = LetterTracking.sp,
            platformStyle = compactPlatformTextStyle,
            lineHeightStyle = CompactLineHeightStyle,
        )
    }
    val contentAlpha = if (enabled) 1f else MochiDefaults.DisabledAlpha
    val digitColor = colors.content.copy(alpha = colors.content.alpha * contentAlpha)
    val letterColor = colors.secondaryContent.copy(alpha = colors.secondaryContent.alpha * contentAlpha)
    val keyContainer = if (vibrant != null) Color.Transparent else colors.container

    Layout(
        modifier = modifier,
        measurePolicy = policy,
        content = {
            if (vibrant != null) {
                MochiVibrant(vibrant.backdrop, vibrant.matrix, blur = vibrant.blur) {
                    // 只当遮罩：形状是这些圆，颜色是背后过了矩阵的
                    Spacer(Modifier.fillMaxSize().drawBehind { drawKeyCircles(metrics, Color.White) })
                }
            }
            for (cell in 0 until CellCount) {
                when (cell) {
                    BottomStartCell -> KeypadSlot(colors.content, bottomStart)

                    BottomEndCell -> KeypadSlot(colors.content, bottomEnd)

                    else -> {
                        val digit = if (cell == ZeroCell) 0 else cell + 1
                        val letters = when {
                            !showLetters -> null
                            digit == 0 -> if (showPlus) "+" else "\u00A0"
                            else -> MochiKeypadDefaults.Letters[digit].ifEmpty { "\u00A0" }
                        }
                        KeypadKey(
                            digit = digit,
                            letters = letters,
                            enabled = enabled,
                            container = keyContainer,
                            pressedContainer = colors.pressedContainer,
                            digitColor = digitColor,
                            letterColor = letterColor,
                            digitStyle = digitStyle,
                            letterStyle = letterStyle,
                            onPress = press[digit],
                            onLongPress = if (hasLongPress) longPress[digit] else null,
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun KeypadKey(
    digit: Int,
    letters: String?,
    enabled: Boolean,
    container: Color,
    pressedContainer: Color,
    digitColor: Color,
    letterColor: Color,
    digitStyle: TextStyle,
    letterStyle: TextStyle,
    onPress: () -> Unit,
    onLongPress: (() -> Unit)?,
) {
    Column(
        Modifier
            .clearAndSetSemantics {
                contentDescription = digit.toString()
                role = Role.Button
                if (enabled) {
                    onClick {
                        onPress()
                        true
                    }
                    if (onLongPress != null) {
                        onLongClick {
                            onLongPress()
                            true
                        }
                    }
                } else {
                    disabled()
                }
            }
            .then(KeypadKeyElement(enabled, container, pressedContainer, onPress, onLongPress)),
        verticalArrangement = Arrangement.spacedBy(KeyLabelGap, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(digit.toString(), color = digitColor, style = digitStyle, maxLines = 1, softWrap = false)
        if (letters != null) Text(letters, color = letterColor, style = letterStyle, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun KeypadSlot(content: Color, slot: (@Composable BoxScope.() -> Unit)?) {
    if (slot == null) {
        Spacer(Modifier)
        return
    }
    CompositionLocalProvider(LocalContentColor provides content, LocalTextStyle provides MochiTheme.textStyles.body) {
        Box(contentAlignment = Alignment.Center, content = slot)
    }
}

/** 测量时算出的按键尺寸，活力图层画圆时读同一份（不是快照状态：尺寸变了图层大小跟着变，会自然重画） */
private class KeypadMetrics {
    var key = 0
    var hGap = 0
    var vGap = 0
}

private class KeypadMeasurePolicy(private val metrics: KeypadMetrics) : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val hasBase = measurables.size == CellCount + 1
        val first = if (hasBase) 1 else 0
        // 大字号下圆键至少容得下数字 + 字母的固有高度，避免窄高度裁掉底部字母
        val contentKey = measurables[first + 1].maxIntrinsicHeight(Constraints.Infinity) + KeyVerticalInset.toPx() * 2f
        val baseKey = max(MochiKeypadDefaults.KeySize.toPx(), contentKey)
        val naturalH = MochiKeypadDefaults.HorizontalSpacing.toPx()
        val naturalV = MochiKeypadDefaults.VerticalSpacing.toPx()
        val naturalWidth = baseKey * 3f + naturalH * 2f
        val available = if (constraints.hasBoundedWidth) constraints.maxWidth.toFloat() else naturalWidth
        val f = min(1f, available / naturalWidth)
        val minKey = max(MochiKeypadDefaults.MinKeySize.toPx(), min(contentKey, available / 3f))
        val key = max(baseKey * f, minKey).roundToInt()
        var hGap = (naturalH * f).roundToInt()
        if (key * 3 + hGap * 2 > available) hGap = ((available - key * 3) / 2f).toInt().coerceAtLeast(0)
        val vGap = (naturalV * f).roundToInt()
        metrics.key = key
        metrics.hGap = hGap
        metrics.vGap = vGap
        val gridW = key * 3 + hGap * 2
        val gridH = key * 4 + vGap * 3
        val width = constraints.constrainWidth(gridW)
        val height = constraints.constrainHeight(gridH)
        val ox = (width - gridW) / 2
        val oy = (height - gridH) / 2
        val base = if (hasBase) measurables[0].measure(Constraints.fixed(gridW, gridH)) else null
        val keyConstraints = Constraints.fixed(key, key)
        val slotConstraints = Constraints(maxWidth = key + hGap, maxHeight = key)
        val cells = Array(CellCount) { i ->
            val m = measurables[first + i]
            m.measure(if (i == BottomStartCell || i == BottomEndCell) slotConstraints else keyConstraints)
        }
        return layout(width, height) {
            base?.place(ox, oy)
            for (i in 0 until CellCount) {
                val p = cells[i]
                val cellX = ox + (i % 3) * (key + hGap)
                val cellY = oy + (i / 3) * (key + vGap)
                val x = (cellX + (key - p.width) / 2).coerceIn(0, max(0, width - p.width))
                p.place(x, cellY + (key - p.height) / 2)
            }
        }
    }
}

/** 活力遮罩：在图层里按测量结果画出 10 个数字键的圆（左下、右下两格不画） */
private fun DrawScope.drawKeyCircles(metrics: KeypadMetrics, color: Color) {
    val key = metrics.key
    if (key <= 0) return
    val r = key / 2f
    for (i in 0 until CellCount) {
        if (i == BottomStartCell || i == BottomEndCell) continue
        val cx = (i % 3) * (key + metrics.hGap) + r
        val cy = (i / 3) * (key + metrics.vGap) + r
        drawCircle(color, r, Offset(cx, cy))
    }
}

/**
 * 一个键的按压：按下立即提亮并输入、松手慢慢淡回；按住到长按时长触发长按。
 * 亮度只在绘制阶段读，按压和淡出都不引起重组。
 */
private data class KeypadKeyElement(
    val enabled: Boolean,
    val container: Color,
    val pressed: Color,
    val onPress: () -> Unit,
    val onLongPress: (() -> Unit)?,
) : ModifierNodeElement<KeypadKeyNode>() {
    override fun create(): KeypadKeyNode = KeypadKeyNode(enabled, container, pressed, onPress, onLongPress)

    override fun update(node: KeypadKeyNode) {
        node.update(enabled, container, pressed, onPress, onLongPress)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiKeypadKey"
        properties["enabled"] = enabled
    }
}

private class KeypadKeyNode(
    var enabled: Boolean,
    var container: Color,
    var pressed: Color,
    var onPress: () -> Unit,
    var onLongPress: (() -> Unit)?,
) : DelegatingNode(),
    DrawModifierNode,
    CompositionLocalConsumerModifierNode {
    private var level by mutableFloatStateOf(0f)
    private var fadeJob: Job? = null
    private var longJob: Job? = null

    init {
        delegate(
            SuspendingPointerInputModifierNode {
                val inScroll = isInScrollContainer()
                val longTimeout = viewConfiguration.longPressTimeoutMillis
                awaitEachGesture {
                    awaitMochiPress(
                        inScrollContainer = inScroll,
                        onPress = { press(longTimeout) },
                        onMove = {},
                        onRelease = { hold -> release(hold) },
                    )
                }
            },
        )
    }

    fun update(enabled: Boolean, container: Color, pressed: Color, onPress: () -> Unit, onLongPress: (() -> Unit)?) {
        val colorsChanged = container != this.container || pressed != this.pressed
        this.enabled = enabled
        this.container = container
        this.pressed = pressed
        this.onPress = onPress
        this.onLongPress = onLongPress
        if (!enabled) {
            longJob?.cancel()
            fadeJob?.cancel()
            level = 0f
        }
        if (colorsChanged) invalidateDrawSafe()
    }

    private fun press(longTimeout: Long) {
        if (!enabled) return
        fadeJob?.cancel()
        level = 1f
        onPress()
        longJob?.cancel()
        val long = onLongPress ?: return
        longJob = coroutineScope.launch {
            delay(longTimeout)
            long()
        }
    }

    private fun release(hold: Long) {
        longJob?.cancel()
        longJob = null
        if (level <= 0f) return
        fadeJob?.cancel()
        fadeJob = coroutineScope.launch {
            if (hold > 0L) delay(hold)
            if (isReduceMotion()) {
                level = 0f
            } else {
                animate(level, 0f, animationSpec = tween(MochiKeypadDefaults.ReleaseFadeMillis, easing = FastOutSlowInEasing)) { v, _ ->
                    level = v
                }
            }
        }
    }

    private fun invalidateDrawSafe() {
        if (isAttached) invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        val l = level
        val r = size.minDimension / 2f
        val fill = when {
            l <= 0f -> container

            // 底色透明（活力图层画底）时只叠按下色，避免和透明黑插值发灰
            container.alpha <= 0f -> pressed.copy(alpha = pressed.alpha * l)

            else -> lerp(container, pressed, l)
        }
        if (fill.alpha > 0f) drawCircle(fill, r)
        drawContent()
    }

    override fun onDetach() {
        fadeJob = null
        longJob = null
        level = 0f
    }
}

private val CompactLineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)
private val KeyLabelGap = 2.dp
private val KeyVerticalInset = 6.dp

private const val CellCount = 12
private const val BottomStartCell = 9
private const val ZeroCell = 10
private const val BottomEndCell = 11

/** 字母小字的字距（iOS 键盘字母约 2pt 字距，近似） */
private const val LetterTracking = 1.5f
