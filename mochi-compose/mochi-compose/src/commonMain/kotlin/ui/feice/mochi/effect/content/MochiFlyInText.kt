// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.effect.mask.MochiSmoothGradient
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.LocalTextStyle
import ui.feice.mochi.utils.SystemClock
import ui.feice.mochi.utils.smoothstep

/*
 * 流式出现的文字（语音转写的半句、逐字吐出的回答）里新字飞进来的动画。
 *
 * 新出来的字像一条软纸带，从屏幕近处（离眼睛近、大、在下面、糊）飞向自己的位置，一边飞一边从下往上卷平：
 * - 时序：从左到右一个接一个起飞，间隔远短于一个字飞完的时间，几个字叠着飞；越靠后的字飞得稍慢一点，不同时起止。
 *   下一段字来的时候上一道波还没走完，就接在它后面排，不和它同时起飞。
 * - 每个字的进度是一根弹簧（快慢和计数器新数字一样，阻尼更小：冲过头约两成再弹回来，冲过头时贴着底边压扁一点，像果冻落地）。
 * - 识别改了还在飞的字：新字接着原来的进度飞，被换掉的字沿原轨迹接着飞、很快淡出，飞行不被打断、不压平。
 * - 纸带：起飞时间和弹簧的快慢在字与字之间按横向位置连续过渡，所以字内每一列的进度都不一样，
 *   左边已经落定、右边还翘着，中间连续弯过去，是一整条带子而不是一个个分开的字。
 * - 软纸：每一列从底边往上按同一曲率卷起（不是整块刚性转动），卷曲程度跟着这一列的进度走；
 *   再加上纵深（离眼睛的距离）和下方的偏移，按透视投影到屏幕：近的大、远的小，卷起的上沿朝人翘出来。
 * - 每个字先画成小图（清楚的一份、糊的一份），飞行时用网格按上面的形变把小图贴上去（drawBitmapMesh），
 *   糊的那份按速度和清楚的那份交叉（和计数器一样：快的时候糊，减速到位就清楚）。落定后这几个字和前面的字并成一段普通文字画。
 */

/** 一个字：什么时候起飞（uptime 毫秒）、弹簧多快（角频率），以及画好的小图 */
private class FlyChar(val ch: String, val start: Long, val omega: Float, val paced: Boolean = false) {
    // 迟到的下一批文字不能把已经落下的字尾重新卷起。
    fun nextStart(next: FlyChar?): Long {
        val edge = start + FlyStaggerMs
        val time = next?.start ?: edge
        return if (paced) minOf(time, edge) else time
    }

    /** 弹簧余下的摆动小到看不出的时刻：之后按普通文字画 */
    val settleAt: Long = start + (ln(1f / FlySettleEpsilon) / (FlyDamping * omega) * 1000f).toLong()

    var sharp: FlyTexture? = null
    var blurred: FlyTexture? = null
    var rasterColor: Color = Color.Unspecified
    var rasterWidthBits: Int = 0
}

/** 一道波：下一个字最早什么时候起飞、这道波里已经排了几个字（越往后越慢） */
private class FlyWave {
    var next = 0L
    var index = 0
}

/** 按字（码点）切开，emoji 这类两个 char 的字不切断 */
private fun String.splitChars(): List<String> {
    val out = ArrayList<String>(length)
    var i = 0
    while (i < length) {
        val n = Character.charCount(codePointAt(i))
        out += substring(i, i + n)
        i += n
    }
    return out
}

/** 阻尼弹簧从 0 走向 1 的位置（静止起步），[t] 秒 */
private fun springStep(t: Float, omega: Float, zeta: Float): Float {
    if (t <= 0f) return 0f
    val root = sqrt(1f - zeta * zeta)
    val wd = omega * root
    return 1f - exp(-zeta * omega * t) * (cos(wd * t) + zeta / root * sin(wd * t))
}

/** 同一根弹簧此刻的速度（格/秒，一格 = 整段飞行），[t] 秒 */
private fun springSpeed(t: Float, omega: Float, zeta: Float): Float {
    if (t <= 0f) return 0f
    val root = sqrt(1f - zeta * zeta)
    return abs(omega / root * exp(-zeta * omega * t) * sin(omega * root * t))
}

/**
 * 一段被删掉的字（识别改了后面的字，或一句说完清空）：不马上消失，在原处往上、往远处退开，跟着速度糊掉、淡出
 * （和计数器旧数字走掉一样，用内容变换那根利落的弹簧）。[left] 是这段字删掉那一刻在可见区里的横向位置，
 * 小图只画当时看得见的那部分（左边渐隐也画进去）。
 */
private class FlyGhost(
    val layout: TextLayoutResult,
    /** 这段字在旧排版里的范围（只取当时看得见的部分） */
    val box: Rect,
    /** 删掉那一刻这段字左边在可见区里的位置 */
    val left: Float,
    /** 删掉那一刻左边藏起来多少（用来把渐隐画进小图） */
    val scroll: Float,
    val color: Color,
    val start: Long,
) {
    val endAt: Long = start + (ln(1f / FlySettleEpsilon) / (ExitDamping * ExitOmega) * 1000f).toLong()
    var sharp: FlyTexture? = null
    var blurred: FlyTexture? = null
}

/**
 * 还在飞就被识别改掉或删掉的字：不压平、不打断，沿原来的轨迹接着飞，同时在 [DyingMs] 里淡出
 * （改掉的位置上新字接着同一个进度飞进来，两个字在飞行中交叉淡入淡出）。[left]、[right] 是删掉那一刻在可见区里的位置。
 */
private class FlyDying(
    val c: FlyChar,
    val left: Float,
    val right: Float,
    /** 删掉时它后面那个字的起飞时间和弹簧快慢（纸带过渡用） */
    val nextStart: Long,
    val nextOmega: Float,
    val at: Long,
)

/** 每帧都要用的最新排版：删字时从这里取旧的位置、颜色 */
private class FlyLatest {
    var layout: TextLayoutResult? = null
    var offsets: IntArray = IntArray(0)
    var viewW = 0f
    var color = Color.Unspecified
}

/**
 * 不断增长的一行文字，新增的部分从下方飞入，适合语音转文字和逐字生成的回答。
 * 整段替换时用 [MochiBlurText]，数字用 [MochiCounterText]。
 *
 * 放不下时保留最新的文字，左侧淡出。文字飞入时会画出这一行的范围，外层不要裁切上、下和左侧。
 *
 * @param text 当前的完整文字。修改前面的内容时，从改动处开始播放动画。
 * @param color 文字颜色。
 * @param style 文字样式。
 * @param leadingGap 有文字时左侧的空隙，用来与前面的图标隔开。没有文字时不占位置。
 * @param motionBlur 飞入时是否带模糊。文字很短、更新很频繁时关掉会更清楚。
 */
@Composable
public fun MochiFlyInText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    leadingGap: Dp = 0.dp,
    motionBlur: Boolean = true,
) {
    FlyInLine(text, color, style, leadingGap, motionBlur, modifier)
}

@Composable
internal fun FlyInLine(
    text: String,
    requestedColor: Color,
    style: TextStyle,
    leadingGap: Dp,
    motionBlur: Boolean,
    modifier: Modifier = Modifier,
    paced: List<String>? = null,
) {
    val color = when {
        requestedColor != Color.Unspecified -> requestedColor
        style.color != Color.Unspecified -> style.color
        else -> LocalContentColor.current
    }
    // 匀速模式只排版已放出的字符，首次挂载直接显示现有内容。语义始终读完整的 text。
    var initial by remember { mutableStateOf(paced != null) }
    val chars = remember {
        mutableStateListOf<FlyChar>().apply {
            if (paced != null) {
                val settled = SystemClock.uptimeMillis() - FlyInstantAgeMs
                paced.forEach { add(FlyChar(it, settled, FlyOmega)) }
            }
        }
    }
    val ghosts = remember { mutableStateListOf<FlyGhost>() }
    val dying = remember { mutableStateListOf<FlyDying>() }
    val wave = remember { FlyWave() }
    val latest = remember { FlyLatest() }
    val scroll = remember { MochiSpringState(0f) }
    var scrollTarget by remember { mutableFloatStateOf(0f) }
    var now by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    // 减弱动态效果（应用的开关，或系统关了动画）：字直接出现、直接消失（不飞、不留退场的影子）
    val reduceMotion = mochiReduceMotion()
    LaunchedEffect(paced ?: text, reduceMotion) {
        val next = paced ?: text.splitChars()
        if (reduceMotion) {
            val settled = SystemClock.uptimeMillis() - FlyInstantAgeMs
            chars.clear()
            ghosts.clear()
            dying.clear()
            wave.next = 0L
            wave.index = 0
            next.forEach { chars += FlyChar(it, settled, FlyOmega) }
            now = SystemClock.uptimeMillis()
            return@LaunchedEffect
        }
        var keep = 0
        while (keep < chars.size && keep < next.size && chars[keep].ch == next[keep]) keep++
        if (initial) {
            if (keep == next.size && keep == chars.size) return@LaunchedEffect
            initial = false
        }
        val t0 = SystemClock.uptimeMillis()
        val old = latest.layout
        val oldColor = latest.color
        val s = scroll.value
        if (keep < chars.size && old != null && latest.offsets.size == chars.size) {
            // 被换掉的那段（总是从 keep 起到末尾）：已经落定的部分留一个退场的影子，从第一个还在飞的字起各自接着飞、淡出
            val flying = (keep until chars.size).firstOrNull { chars[it].settleAt > t0 } ?: chars.size
            if (flying > keep) {
                val from = old.getBoundingBox(latest.offsets[keep]).left
                val to = if (flying < chars.size) old.getBoundingBox(latest.offsets[flying]).left else old.size.width.toFloat()
                val l = maxOf(from, s)
                val r = minOf(to, s + latest.viewW)
                if (r - l >= 0.5f) {
                    ghosts += FlyGhost(old, Rect(l, 0f, r, old.size.height.toFloat()), l - s, s, oldColor, t0)
                }
            }
            for (i in flying until chars.size) {
                val c = chars[i]
                val box = old.flyBounds(latest.offsets[i], c)
                val nxt = chars.getOrNull(i + 1)
                dying += FlyDying(c, box.left - s, box.right - s, c.nextStart(nxt), nxt?.omega ?: c.omega, t0)
            }
        }
        var prevStart = chars.getOrNull(keep - 1)?.start ?: 0L
        val born = next.subList(keep, next.size).mapIndexed { j, ch ->
            val replaced = chars.getOrNull(keep + j)
            val c = if (replaced != null && replaced.settleAt > t0 && replaced.start >= prevStart) {
                // 还在飞的字被识别改掉：新字接着它的进度飞（不从头起飞，前面的动画不被打断）
                FlyChar(ch, replaced.start, replaced.omega, replaced.paced)
            } else if (paced != null) {
                // 上游已按帧控制输出，不再进入原来的起飞队列。
                FlyChar(ch, t0, FlyOmega, paced = true)
            } else {
                if (wave.next <= t0) {
                    wave.next = t0
                    wave.index = 0
                }
                // 波还没走完就接在它后面排，并且不早于前一个字（从左到右的次序不乱）
                val start = maxOf(wave.next, prevStart + FlyStaggerMs)
                val omega = FlyOmega / (1f + FlySlowdown * wave.index.coerceAtMost(FlySlowdownMax))
                wave.next = start + FlyStaggerMs
                wave.index++
                FlyChar(ch, start, omega)
            }
            prevStart = c.start
            c
        }
        val kept = chars.subList(0, keep).toList()
        chars.clear()
        chars.addAll(kept)
        chars.addAll(born)
        if (paced != null) now = t0
        // 有字在飞、有影子在退就每帧走表（只重画，不重组）
        while (true) {
            val t = withFrameMillis { SystemClock.uptimeMillis() }
            now = t
            ghosts.removeAll { it.endAt <= t }
            dying.removeAll { t - it.at >= DyingMs }
            if (ghosts.isEmpty() && dying.isEmpty() && chars.all { it.settleAt <= t }) break
        }
    }
    // 放不下时往左让出的距离：弹簧滚过去，不跳
    val immediateScroll = reduceMotion || initial
    LaunchedEffect(scrollTarget, immediateScroll) {
        if (immediateScroll) scroll.snapTo(scrollTarget) else scroll.animateTo(scrollTarget, ScrollSpring)
    }
    val measurer = rememberTextMeasurer()
    val shown = chars.joinToString("") { it.ch }
    val layout = remember(shown, style, color) { measurer.measure(shown, style.copy(color = color), maxLines = 1, softWrap = false) }
    // 第 i 个字在字符串里从哪开始
    val offsets = remember(shown) {
        IntArray(chars.size).also { arr ->
            var o = 0
            chars.forEachIndexed { i, c ->
                arr[i] = o
                o += c.ch.length
            }
        }
    }
    val paint = remember { Paint().apply { filterQuality = FilterQuality.Low } }
    val layerPaint = remember { Paint() }
    val mesh = remember(paint) { FlyMesh(paint) }
    val fadeCache = remember { FlyFadeCache() }
    val verts = remember { FloatArray((FlyMeshCols + 1) * (FlyMeshRows + 1) * 2) }
    Spacer(
        modifier
            .clearAndSetSemantics { this.text = AnnotatedString(text) }
            .layout { measurable, constraints ->
                val gap = leadingGap.roundToPx()
                val textW = layout.size.width
                val viewW = if (textW == 0) 0 else textW.coerceAtMost((constraints.maxWidth - gap).coerceAtLeast(0))
                val w = if (textW == 0) 0 else gap + viewW
                val h = layout.size.height
                val target = (textW - viewW).toFloat()
                if (target != scrollTarget) scrollTarget = target
                val p = measurable.measure(Constraints.fixed(w, h))
                layout(w, h) { p.place(0, 0) }
            }
            .drawBehind {
                val t = now
                if (chars.size != offsets.size) return@drawBehind
                val gap = leadingGap.toPx()
                val viewW = (size.width - gap).coerceAtLeast(0f)
                latest.layout = layout
                latest.offsets = offsets
                latest.viewW = viewW
                latest.color = color
                val offset = if (immediateScroll) (layout.size.width - viewW).coerceAtLeast(0f) else scroll.value
                translate(gap, 0f) {
                    drawFlyLine(
                        chars, dying, offsets, layout, color, t, offset, viewW,
                        layerPaint, mesh, fadeCache, verts, motionBlur,
                    )
                    for (g in ghosts) drawGhost(g, t, paint, motionBlur)
                }
            },
    )
}

private class FlyFadeCache {
    private var lastFadePx = -1f
    private var brush: Brush? = null

    fun fadeOutBrush(fadePx: Float): Brush {
        if (fadePx != lastFadePx || brush == null) {
            lastFadePx = fadePx
            brush = MochiSmoothGradient.horizontal(Color.Black, Color.Transparent, startX = 0f, endX = fadePx)
        }
        return brush!!
    }
}

// 字体缺少整组字形时，平台可能把连接符两端画成多个字形。飞入和被替换时也要保留整组的宽度。
private fun TextLayoutResult.flyBounds(offset: Int, c: FlyChar): Rect {
    val first = getBoundingBox(offset)
    if (!c.paced || c.ch.length == 1 || offset + c.ch.length > layoutInput.text.length) return first
    var left = first.left
    var right = first.right
    for (i in 1 until c.ch.length) {
        if (c.ch[i].isLowSurrogate()) continue
        val box = getBoundingBox(offset + i)
        if (box.width <= 0f) continue
        left = minOf(left, box.left)
        right = maxOf(right, box.right)
    }
    return if (left == first.left && right == first.right) first else Rect(left, first.top, right, first.bottom)
}

private fun DrawScope.drawFlyLine(
    chars: List<FlyChar>,
    dying: List<FlyDying>,
    offsets: IntArray,
    layout: TextLayoutResult,
    color: Color,
    now: Long,
    scroll: Float,
    viewW: Float,
    layerPaint: Paint,
    mesh: FlyMesh,
    fadeCache: FlyFadeCache,
    verts: FloatArray,
    motionBlur: Boolean,
) {
    if (chars.isEmpty() && dying.isEmpty()) return
    val lineH = layout.size.height.toFloat()
    val ox = -scroll
    val fadePx = FlyEdgeFade.toPx()
    // 左边渐隐的深浅跟着藏起来的距离渐变：刚开始放不下时淡淡的，藏够一个渐隐宽度才完全
    val fadeAmount = smoothstep(0f, fadePx, scroll)
    val faded = fadeAmount > 0.002f
    val ext = lineH * FlyDrawReach
    val first = chars.indexOfFirst { it.settleAt > now }.let { if (it < 0) chars.size else it }
    drawIntoCanvas { canvas ->
        if (faded) canvas.saveLayer(Rect(-ext, -ext, viewW + ext, size.height + ext), layerPaint)
        // 落定的字：一段普通文字，切在第一个还在飞的字左边
        val cut = if (first < chars.size) layout.getBoundingBox(offsets[first]).left + ox else Float.MAX_VALUE
        clipRect(-ext, -ext, cut.coerceAtMost(viewW + ext), size.height + ext) {
            translate(ox, 0f) { drawText(layout, color) }
        }
        val padPx = ceil(FlyBlur.toPx() * 1.5f).toInt()
        val blurPx = if (motionBlur) FlyBlur.toPx() else 0f
        mesh.configure(lineH, lineH * FlyFocalLines, viewW + padPx, padPx, canvas, verts, motionBlur)
        // 被改掉、删掉的在飞字先画（在下面），新字盖在上面
        for (d in dying) {
            val fade = 1f - smoothstep(0f, DyingMs.toFloat(), (now - d.at).toFloat())
            mesh.draw(d.c, d.left, d.right, d.nextStart, d.nextOmega, now, fade)
        }
        for (i in first until chars.size) {
            val c = chars[i]
            val box = layout.flyBounds(offsets[i], c)
            val left = box.left + ox
            val right = box.right + ox
            if (right - left < 0.5f) continue
            val widthBits = box.width.toRawBits()
            if (c.rasterColor != color || c.rasterWidthBits != widthBits || c.sharp == null) {
                // 同一个字（同字号、同颜色）画过就直接拿：拼音字母、常用字反复出现，不再每打一个字建图、做模糊
                val key = FlyRasterKey(c.ch, color, layout.layoutInput.style, (box.width * 4f).roundToInt(), padPx, blurPx)
                val cache = flyRasterCache.get()!!
                val (sharp, blurred) = cache[key]
                    ?: rasterRange(layout, box, color, padPx, blurPx, 0f).also { cache[key] = it }
                c.sharp = sharp
                c.blurred = blurred
                c.rasterColor = color
                c.rasterWidthBits = widthBits
            }
            val nxt = chars.getOrNull(i + 1)
            mesh.draw(c, left, right, c.nextStart(nxt), nxt?.omega ?: c.omega, now, 1f)
        }
        if (faded) {
            drawRect(
                fadeCache.fadeOutBrush(fadePx),
                topLeft = Offset(-ext, -ext),
                size = Size(ext + fadePx, size.height + ext * 2),
                alpha = fadeAmount,
                blendMode = BlendMode.DstOut,
            )
            canvas.restore()
        }
    }
}

/**
 * 把一个飞行中的字按纸带形变贴到屏幕上。[cx] 是透视中心的横坐标（可见区右边：近处放大的字往左边铺开，不冲出右边），
 * 竖直在行中间。单实例复用，每帧零对象分配。
 */
private class FlyMesh(val paint: Paint) {
    private var lineH = 0f
    private var focal = 0f
    private var cx = 0f
    private var padPx = 0
    private var target: Canvas? = null
    private var verts: FloatArray = FloatArray(0)
    private var motionBlur = true

    fun configure(lineH: Float, focal: Float, cx: Float, padPx: Int, canvas: Canvas, verts: FloatArray, motionBlur: Boolean) {
        this.lineH = lineH
        this.focal = focal
        this.cx = cx
        this.padPx = padPx
        target = canvas
        this.verts = verts
        this.motionBlur = motionBlur
    }

    fun draw(c: FlyChar, left: Float, right: Float, nextStart: Long, nextOmega: Float, now: Long, alphaMul: Float) {
        val canvas = target ?: return
        if (alphaMul <= 0.002f || right - left < 0.5f) return
        val sharp = c.sharp ?: return
        val blurred = c.blurred ?: return
        val cy = lineH / 2f
        val s0 = c.start.toFloat()
        val s1 = nextStart.toFloat()
        val w0 = c.omega
        val w1 = nextOmega
        val bmW = sharp.image.width.toFloat()
        val bmH = sharp.image.height.toFloat()
        val mid = (left + right) / 2f
        var k = 0
        for (row in 0..FlyMeshRows) {
            val y = -padPx + bmH * row / FlyMeshRows
            for (col in 0..FlyMeshCols) {
                var x = left - padPx + bmW * col / FlyMeshCols
                // 这一列的起飞时间和快慢：在这个字和下一个字之间按横向位置连续过渡（纸带）
                val u = ((x - left) / (right - left)).coerceIn(0f, 1f)
                val start = s0 + (s1 - s0) * u
                val omega = w0 + (w1 - w0) * u
                val q = 1f - springStep((now - start) / 1000f, omega, FlyDamping)
                // 冲过头时像果冻落地：贴着底边压扁一点、往两边胖一点，弹回来再恢复
                val over = q.coerceAtMost(0f)
                x = mid + (x - mid) * (1f - FlySquash * 0.5f * over)
                var y0 = lineH - (lineH - y) * (1f + FlySquash * over)
                // 软纸卷曲：从底边往上同一曲率卷，上沿朝人翘出来；冲过头时往后翻一点
                val theta = FlyCurl * q
                val h = lineH - y0
                var z3: Float
                if (abs(theta) < 1e-3f) {
                    z3 = 0f
                } else {
                    val rho = lineH / theta
                    val phi = h / rho
                    y0 = lineH - rho * sin(phi)
                    z3 = -rho * (1f - cos(phi))
                }
                // 整体从近处、下面飞过来
                y0 += FlyDrop * lineH * q
                z3 += FlyNear * focal * q
                val scale = focal / (focal + z3).coerceAtLeast(focal * 0.25f)
                verts[k++] = cx + (x - cx) * scale
                verts[k++] = cy + (y0 - cy) * scale
            }
        }
        // 透明度和模糊照计数器的数字：离终点还远（0.85 格外）看不见、0.5 格内完全显出；
        // 模糊和再淡一点都跟着速度走（快的时候糊、减速到位就清楚），模糊封顶在单格起步的最快速度那里
        val tMid = (now - (s0 + (s1 - s0) * 0.5f)) / 1000f
        val wMid = (w0 + w1) / 2f
        val progress = 1f - springStep(tMid, wMid, FlyDamping)
        val motion = smoothstep(0f, FlyBlurVelocity, springSpeed(tMid, wMid, FlyDamping))
        val alpha = (1f - smoothstep(FlyFadeStart, FlyFadeEnd, abs(progress))) * (1f - FlyMotionFade * motion) * alphaMul
        val blurMix = if (motionBlur) motion.coerceAtMost(FlyMaxBlurFraction) else 0f
        // 两份小图覆盖同一块网格，纹理坐标按各自的分辨率计算。
        if (paint.setFlyAlpha(alpha * blurMix)) blurred.drawMesh(canvas, verts, paint)
        if (paint.setFlyAlpha(alpha * (1f - blurMix))) sharp.drawMesh(canvas, verts, paint)
    }
}

private fun Paint.setFlyAlpha(value: Float): Boolean {
    val byte = (255 * value).roundToInt().coerceIn(0, 255)
    alpha = byte / 255f
    return byte > 0
}

/** 退场的影子：往上、往远处退开（变小），跟着速度糊、淡出 */
private fun DrawScope.drawGhost(g: FlyGhost, now: Long, paint: Paint, motionBlur: Boolean) {
    val padPx = ceil(FlyBlur.toPx() * 1.5f).toInt()
    if (g.sharp == null) {
        val (sharp, blurred) = rasterRange(g.layout, g.box, g.color, padPx, if (motionBlur) FlyBlur.toPx() else 0f, g.scroll)
        g.sharp = sharp
        g.blurred = blurred
    }
    val sharp = g.sharp?.image ?: return
    val blurred = g.blurred?.image ?: return
    val t = (now - g.start) / 1000f
    val v = springStep(t, ExitOmega, ExitDamping)
    val motion = smoothstep(0f, FlyBlurVelocity, springSpeed(t, ExitOmega, ExitDamping))
    val alpha = 1f - smoothstep(ExitFadeStart, ExitFadeEnd, v)
    if (alpha <= 0.002f) return
    val lineH = g.layout.size.height.toFloat()
    val scale = 1f / (1f + ExitFar * v)
    val cx = g.left + g.box.width / 2f
    val cy = lineH / 2f
    val blurMix = if (motionBlur) motion.coerceAtMost(FlyMaxBlurFraction) else 0f
    drawIntoCanvas { canvas ->
        canvas.save()
        canvas.translate(cx, cy - ExitRise * lineH * v)
        canvas.scale(scale, scale)
        canvas.translate(g.left - padPx - cx, -padPx - cy)
        if (paint.setFlyAlpha(alpha * blurMix)) {
            canvas.save()
            canvas.scale(sharp.width / blurred.width.toFloat(), sharp.height / blurred.height.toFloat())
            canvas.drawImage(blurred, Offset.Zero, paint)
            canvas.restore()
        }
        if (paint.setFlyAlpha(alpha * (1f - blurMix))) canvas.drawImage(sharp, Offset.Zero, paint)
        canvas.restore()
    }
}

/**
 * 把排版里 [box] 那一段画成小图（四周留出模糊的边）：清楚的一份、糊的一份。
 * [scroll] > 0 时这段贴着可见区左边，把左边渐隐也画进去（深浅和正文一样跟着藏起来的距离）。
 */
private fun DrawScope.rasterRange(
    layout: TextLayoutResult,
    box: Rect,
    color: Color,
    padPx: Int,
    blurPx: Float,
    scroll: Float,
): Pair<FlyTexture, FlyTexture> {
    val w = ceil(box.width).toInt() + padPx * 2
    val h = layout.size.height + padPx * 2
    val img = ImageBitmap(w, h)
    CanvasDrawScope().draw(this, layoutDirection, Canvas(img), Size(w.toFloat(), h.toFloat())) {
        // 只要这一段自己的范围，旁边字伸过来的笔画不要
        clipRect(padPx.toFloat(), 0f, padPx + box.width, h.toFloat()) {
            translate(padPx - box.left, padPx.toFloat()) { drawText(layout, color) }
        }
        if (scroll > 0f) {
            val fadePx = FlyEdgeFade.toPx()
            val amount = smoothstep(0f, fadePx, scroll)
            // 可见区左边在这张图里的位置
            val edge = padPx + (scroll - box.left)
            drawRect(
                Brush.horizontalGradient(
                    0f to Color.Black.copy(alpha = 1f - amount),
                    1f to Color.Black,
                    startX = edge,
                    endX = edge + fadePx,
                ),
                blendMode = BlendMode.DstIn,
            )
        }
    }
    val sharp = FlyTexture(img)
    // 不要模糊：糊的那份就用清楚的那份（不会画到，省一次模糊）
    if (blurPx <= 0f) return sharp to sharp
    // 糊的那份按半分辨率画：模糊的计算量只剩四分之一，糊的字本来就没有细节，贴网格时拉回原大看不出差别
    // （网格按整张图分格贴，图小一半照样铺满同一块）
    val sw = ceil(w * BlurDownsample).toInt().coerceAtLeast(1)
    val sh = ceil(h * BlurDownsample).toInt().coerceAtLeast(1)
    return sharp to FlyTexture(blurFlyText(img, color, sw, sh, blurPx * BlurDownsample))
}

internal expect class FlyTexture(image: ImageBitmap) {
    val image: ImageBitmap

    fun drawMesh(canvas: Canvas, verts: FloatArray, paint: Paint)
}

internal expect fun blurFlyText(image: ImageBitmap, color: Color, sw: Int, sh: Int, radius: Float): ImageBitmap

/** 一个字画成的小图按什么认：字、颜色、字体字号、宽度（1/4 像素）、留边和模糊半径都一样就是同一张。 */
private data class FlyRasterKey(val ch: String, val color: Color, val style: TextStyle, val width4: Int, val pad: Int, val blur: Float)

// 每个渲染线程独立复用字形和网格，避免不同窗口同时写入同一组顶点。
private val flyRasterCache = object : ThreadLocal<FlyRasterCache>() {
    override fun initialValue(): FlyRasterCache = FlyRasterCache()
}

private class FlyRasterCache : LinkedHashMap<FlyRasterKey, Pair<FlyTexture, FlyTexture>>(FlyRasterCacheSize, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<FlyRasterKey, Pair<FlyTexture, FlyTexture>>?): Boolean =
        size > FlyRasterCacheSize
}

private const val FlyRasterCacheSize = 96

/** 糊的那份按多大的分辨率画。 */
private const val BlurDownsample = 0.5f

/**
 * 弹簧快慢照计数器新出现的一位数字（MochiDigitWheel 的 retargetSpring：刚度约 200，角频率 √200），
 * 阻尼比从计数器的 0.6 降到 0.45：冲过头约两成再弹回来（计数器约一成），更 Q 弹
 */
private const val FlyDamping = 0.45f
private const val FlyOmega = 14.1f

/** 冲过头时贴着底边压扁多少（冲过头的比例 × 这个数），横向胖出一半 */
private const val FlySquash = 0.5f

/** 还在飞就被改掉、删掉的字淡出用多久（毫秒） */
private const val DyingMs = 140L

/** 波里每往后一个字，弹簧慢多少（最多慢到第几个字为止） */
private const val FlySlowdown = 0.06f
private const val FlySlowdownMax = 8

/** 后一个字比前一个晚多久起飞（毫秒）：远短于一个字飞完（约 0.5 秒），几个字叠着飞 */
private val FlyStaggerMs = MochiStreamingTextDefaults.IntervalMillis.toLong()

/** 系统关了动画时，字按多久以前就起飞算（早已落定） */
private const val FlyInstantAgeMs = 60_000L

/** 余下摆动小于这个比例就算落定 */
private const val FlySettleEpsilon = 0.003f

/** 起飞时离眼睛多近（焦距的比例，负的是更近：0.45 → 放大到约 1.8 倍），焦距是几行字高 */
private const val FlyNear = -0.45f
private const val FlyFocalLines = 4.5f

/** 起飞时在下面多远（行高）：不要太远，浅色字飞出自己的底板就看不见了 */
private const val FlyDrop = 0.45f

/** 起飞时纸卷起多少（弧度，从底边到上沿） */
private const val FlyCurl = 1.25f

/** 飞的字最远画到这一行外面多远（行高），渐隐图层按这个大小开 */
private const val FlyDrawReach = 3f

/** 和计数器一样：离终点 0.5 格以内不透明，0.85 格外看不见 */
private const val FlyFadeStart = 0.5f
private const val FlyFadeEnd = 0.85f

/** 和计数器一样：速度到 12 格/秒模糊最重、透明度再乘 1 − 0.45；单格起步最快约 7 格/秒，模糊封顶在那里 */
private const val FlyBlurVelocity = 12f
private const val FlyMotionFade = 0.45f
private val FlyMaxBlurFraction = smoothstep(0f, FlyBlurVelocity, 7f)

/** 糊的那份的模糊半径：约一个汉字宽的四分之一（计数器是数字宽的四分之一），按速度和清楚的那份交叉 */
private val FlyBlur = 4.dp

/**
 * 退场（被换掉、清空的字）照计数器旧数字走掉：内容变换那根利落的弹簧（SwiftUI snappy，约 300ms、回弹 0.15），
 * 往上退开 0.55 行、往远处缩小一点，离开 0.5 格开始淡、0.85 格看不见，模糊跟着速度走
 */
private const val ExitDamping = 0.85f
private const val ExitOmega = 20.9f
private const val ExitRise = 0.55f
private const val ExitFar = 0.35f
private const val ExitFadeStart = 0.5f
private const val ExitFadeEnd = 0.85f

/** 放不下时往左让出的距离：比外面的容器变宽快一点、不回弹（新字落定前就要让出位置，回弹会让整行字来回晃） */
private val ScrollSpring = androidx.compose.animation.core.spring<Float>(dampingRatio = 0.9f, stiffness = 800f, visibilityThreshold = 0.5f)

/** 放不下时左边渐隐的宽度 */
private val FlyEdgeFade = 28.dp

/** 每个字的网格：横向列数、竖向行数 */
internal const val FlyMeshCols = 6
internal const val FlyMeshRows = 5
