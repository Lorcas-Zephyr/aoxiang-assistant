// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.about

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.demo.R
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.pages.vibrancy.rememberPhotoDecoder
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized
import ui.feice.mochi.utils.rememberMochiHaptics

private class Credit(val name: String, val login: String, val avatar: Int, val about: () -> String)

private val Credits = listOf(
    Credit("Kyant0", "Kyant0", R.drawable.credit_kyant0, { tr("图形", "Graphics", "Gráficos") }),
    Credit("MovTery", "MovTery", R.drawable.credit_movtery, { tr("导航", "Navigation", "Navegación") }),
    Credit("Xenith", "xenith198", R.drawable.credit_xenith, { tr("组件库和示例", "Library and demo", "Biblioteca y app de ejemplo") }),
    Credit("Bear", "mif9499", R.drawable.credit_bear, { tr("动画", "Animation", "Animación") }),
    Credit("Nevoit", "Nevodev", R.drawable.credit_nevoit, { tr("手感", "Interaction feel", "Tacto de la interacción") }),
    Credit("yushu789", "yushu789", R.drawable.credit_yushu789, { tr("玻璃", "Glass", "Vidrio") }),
    Credit("N.F", "aliencodingjava", R.drawable.credit_nf, { tr("示例和翻译", "Demo and translations", "App de ejemplo y traducciones") }),
)

/** 鸣谢互动区的状态。放在页面一级，滑出屏幕再回来时麻薯还在原处。 */
@Stable
internal class CreditsState {
    val pile = MochiPile(Credits.size, top = HeaderHeight)
    val avatars = mutableStateListOf<ImageBitmap>()
    var frame by mutableLongStateOf(0L)
    var running by mutableStateOf(true)
    var selected by mutableStateOf<Int?>(null)
    var introduced by mutableStateOf(false)

    /** 刚串满的那一串，拎起别的麻薯后清空 */
    var served by mutableStateOf<List<Int>?>(null)

    fun wake() {
        pile.wake()
        running = true
    }
}

/**
 * 个人鸣谢：每人一颗软麻薯。拎起来看名字，按住不放看介绍，拖到竹签上能串成团子。
 */
@Composable
internal fun CreditsPlayground(state: CreditsState, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val pile = state.pile
    val haptics = rememberMochiHaptics()
    val calm = mochiReduceMotion()
    val decoder = rememberPhotoDecoder()
    val density = LocalDensity.current.density
    val path = remember { Path() }
    val layerPaint = remember { Paint() }

    SideEffect {
        pile.calm = calm
        pile.onBump = haptics::tick
        pile.onPop = haptics::threshold
        pile.onIntroduce = {
            haptics.longPress()
            state.introduced = true
        }
        pile.onSkewer = { full ->
            if (full) haptics.confirm() else haptics.tapOpen()
            state.served = if (full) pile.skewer.sortedByDescending { it.y }.map { it.index } else null
        }
    }
    val tilts = tiltEffect(enabled = !calm) { x, y ->
        pile.tilt(x, y)
        if (pile.awake && !state.running) state.running = true
    }
    LaunchedEffect(state) {
        if (state.avatars.isEmpty()) {
            val loaded = withContext(Dispatchers.Default) { Credits.map { decoder.decode(it.avatar) } }
            state.avatars.addAll(loaded)
        }
    }
    LaunchedEffect(state, state.running) {
        if (!state.running) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (pile.awake) {
            withFrameNanos { now ->
                pile.step((now - last) / 1e9f)
                last = now
                state.frame = now
            }
        }
        state.running = false
    }

    val served = state.served
    val person = state.selected?.let { Credits[it] }
    val title = when {
        served != null -> tr("串好了", "All skewered", "Brocheta lista")
        person != null -> person.name
        else -> tr("拎起来看看", "Pick one up", "Levanta una")
    }
    val detail = when {
        served != null -> served.joinToString(tr("、")) { Credits[it].name }
        person != null && state.introduced -> person.about()
        person != null -> tr("再按住一会儿", "Keep holding", "Sigue pulsando")
        tilts -> tr("歪一歪手机，它们会滚", "Tilt your phone to roll them", "Inclina el teléfono para que rueden")
        else -> tr("可以串到签子上", "They fit on the stick", "Caben en el palillo")
    }
    val dough = cs.secondaryContainer
    val names = Credits.joinToString(tr("、")) { it.name }
    val actions = Credits.map { credit ->
        CustomAccessibilityAction(tr("打开 GitHub", "Open GitHub", "Abrir GitHub") + " " + credit.name) {
            onOpen("https://github.com/${credit.login}")
            true
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(StageHeight)
            .clip(MochiRoundedRectangle(26.dp))
            .background(MochiDefaults.groupedContainer()),
    ) {
        // 右边留出 GitHub 按钮的位置
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, end = 68.dp)) {
            MochiBlurText(title, style = ts.titleLarge.emphasized(), color = cs.onSurface, maxLines = 1)
            MochiBlurText(
                detail,
                style = ts.subhead,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged {
                    pile.resize(it.width / density, it.height / density)
                    state.wake()
                }
                .semantics {
                    contentDescription = names
                    customActions = actions
                }
                .pointerInput(state, density) {
                    val held = mutableMapOf<PointerId, MochiBall>()
                    awaitPointerEventScope {
                        try {
                            while (true) {
                                for (change in awaitPointerEvent().changes) {
                                    val x = change.position.x / density
                                    val y = change.position.y / density
                                    if (change.changedToDown()) {
                                        // 没碰到麻薯就不接，页面照常滚动
                                        val ball = pile.ballAt(x, y) ?: continue
                                        held[change.id] = ball
                                        pile.grab(ball, x, y)
                                        haptics.tapOpen()
                                        state.selected = ball.index
                                        state.introduced = false
                                        state.served = null
                                        state.wake()
                                        change.consume()
                                    }
                                    val ball = held[change.id] ?: continue
                                    if (change.pressed) {
                                        pile.moveTo(ball, x, y)
                                    } else {
                                        held.remove(change.id)
                                        pile.release(ball)
                                    }
                                    change.consume()
                                    state.wake()
                                }
                            }
                        } finally {
                            held.values.forEach(pile::release)
                        }
                    }
                },
        ) {
            state.frame
            drawStick(pile, Dango.Stick)
            // 拎着的画在最上面
            for (ball in pile.balls) if (!ball.held) drawBall(ball, path, layerPaint, state.avatars.getOrNull(ball.index), dough)
            for (ball in pile.balls) if (ball.held) drawBall(ball, path, layerPaint, state.avatars.getOrNull(ball.index), dough)
        }
        MochiBlurVisibility(
            visible = person != null && served == null,
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
        ) {
            // 退场动画期间 person 可能已经清空
            val target = person ?: return@MochiBlurVisibility
            MochiIconButton(
                onClick = { onOpen("https://github.com/${target.login}") },
                modifier = Modifier.semantics { contentDescription = tr("打开 GitHub", "Open GitHub", "Abrir GitHub") },
                size = 44.dp,
            ) {
                Glyph(DemoIcons.GITHUB, LocalContentColor.current, size = 20)
            }
        }
    }
}

private val StageHeight = 372.dp

/** 顶部留给文字的高度，麻薯不会飞到字上 */
private const val HeaderHeight = 76f

/** 头像离麻薯边缘的距离，露出一圈面皮 */
private const val DoughRim = 4f

private fun DrawScope.drawStick(pile: MochiPile, color: Color) {
    if (pile.width == 0f) return
    val k = density
    val stand = Size(MochiPile.StandWidth * k, MochiPile.StandHeight * k)
    drawRoundRect(
        color,
        Offset(pile.stickX * k - stand.width / 2f, pile.floor * k - stand.height),
        stand,
        CornerRadius(stand.height / 2f),
    )
    val stick = Path().apply {
        moveTo(pile.stickX * k, (pile.floor - MochiPile.StandHeight / 2f) * k)
        quadraticTo(
            pile.stickX * k,
            (pile.floor + pile.stickTop) / 2f * k,
            (pile.stickX + pile.sway) * k,
            pile.stickTop * k,
        )
    }
    drawPath(stick, color, style = Stroke(MochiPile.StickWidth * k, cap = StrokeCap.Round))
}

private fun DrawScope.drawBall(ball: MochiBall, path: Path, paint: Paint, avatar: ImageBitmap?, dough: Color) {
    val k = density
    val center = Offset(ball.x * k, ball.y * k)
    withTransform({ translate(center.x, center.y) }) {
        path.outline(ball, inset = 0f, scale = k)
        drawPath(path, dough)
        if (avatar == null) return@withTransform
        path.outline(ball, inset = DoughRim * ball.radius / MochiPile.Radius, scale = k)
        // 头像跟着麻薯一起压扁、拉长，不是只裁掉边
        val bounds = path.getBounds()
        if (bounds.isEmpty) return@withTransform
        val canvas = drawContext.canvas
        canvas.saveLayer(bounds.inflate(1f), paint)
        drawPath(path, dough)
        withTransform({
            translate(bounds.center.x, bounds.center.y)
            scale(bounds.width / 2f, bounds.height / 2f, Offset.Zero)
            rotate(ball.tilt * 180f / PI.toFloat(), Offset.Zero)
            // 压扁后的轮廓比椭圆方一点，头像略放大才盖得满角
            scale(2.26f / avatar.width, 2.26f / avatar.height, Offset.Zero)
            translate(-avatar.width / 2f, -avatar.height / 2f)
        }) {
            drawImage(
                avatar,
                srcSize = IntSize(avatar.width, avatar.height),
                dstSize = IntSize(avatar.width, avatar.height),
                blendMode = BlendMode.SrcIn,
                filterQuality = FilterQuality.High,
            )
        }
        canvas.restore()
    }
}

private val Directions = Array(MochiBall.Samples) {
    val angle = 2.0 * PI * it / MochiBall.Samples
    Offset(cos(angle).toFloat(), sin(angle).toFloat())
}

/**
 * 采样点先和左右邻居取平均，去掉压平处的硬角，再用中点二次曲线连成一圈。
 * [inset] 沿轮廓的法线往里收，面皮在哪里都一样厚。
 */
private fun Path.outline(ball: MochiBall, inset: Float, scale: Float) {
    rewind()
    val n = MochiBall.Samples
    val shape = ball.shape
    fun edge(i: Int): Offset {
        val at = (i + n) % n
        val even = (shape[(at + n - 1) % n] + shape[(at + 1) % n]) / 4f + shape[at] / 2f
        return Directions[at] * minOf(even, shape[at])
    }
    fun point(i: Int): Offset {
        val at = edge(i)
        if (inset == 0f) return at * scale
        val along = edge(i + 1) - edge(i - 1)
        val length = along.getDistance()
        if (length < 0.01f) return Offset.Zero
        return Offset(at.x - along.y / length * inset, at.y + along.x / length * inset) * scale
    }
    var from = point(0)
    val start = (point(n - 1) + from) / 2f
    moveTo(start.x, start.y)
    for (i in 1..n) {
        val to = point(i)
        val middle = (from + to) / 2f
        quadraticTo(from.x, from.y, middle.x, middle.y)
        from = to
    }
    close()
}
