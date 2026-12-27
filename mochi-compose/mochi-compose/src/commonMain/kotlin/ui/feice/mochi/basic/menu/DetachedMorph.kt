// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.animation.core.spring
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.E
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sqrt
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.smoothstep

/*
 * 面板不盖住入口时的开合（0.4.0 的分离动画）：入口留在原位、始终是自己的颜色，面板从入口边缘里的一颗种子长出来，
 * 刚离开时由一小段融球颈连着，长到一半断开；收起时缩回入口边缘。托盘、水滴、圆角、内容各有自己的弹簧，
 * 下沉和抬起是单独的冲量，所以中途打断会带着速度接着走。盖住入口（包裹）的开合见 DropdownMorph。
 */

// 水滴收回比托盘展开慢，圆角独立跟随。
private val TraySpring = spring(0.754f, 400f, 0.001f)
private val DropSpring = spring(0.8f, 165f, 0.005f)
private val CornerSpring = spring(0.75f, 324f, 0.003f)

/**
 * 临界阻尼弹簧受到初速 e / τ 的冲量后，在 τ 秒恰好达到 1，然后自然回落。
 * 下沉、抬升和圆角各用自己的冲量，不能共用主弹簧的速度，否则峰值和形状会变。
 */
private class MenuImpulse(peakSeconds: Float, private val sharpness: Float) {
    private val state = MochiSpringState(0f)
    private val spec = spring(1f, 1f / (peakSeconds * peakSeconds), 0.01f)
    private val kick = E.toFloat() / peakSeconds
    val value: Float get() = state.value.coerceIn(0f, 1f).pow(sharpness)

    suspend fun run(amount: Float) {
        val speed = if (amount > 0f) max(state.velocity, kick * amount * (1f - state.value)) else state.velocity
        state.animateTo(0f, spec, initialVelocity = speed)
    }

    suspend fun reset() = state.snapTo(0f)
}

internal class MenuMorphResponse(initial: Float = 0f) {
    private val opening = MenuImpulse(0.098f, 3.3f)
    private val closing = MenuImpulse(0.072f, 2.4f)
    private val lift = MenuImpulse(0.176f, 4.9f)
    private val corners = MochiSpringState(initial)
    val openingDip: Float get() = opening.value
    val closingDip: Float get() = closing.value
    val dropletLift: Float get() = lift.value
    val cornerProgress: Float get() = corners.value

    suspend fun reset(end: Float) {
        opening.reset()
        closing.reset()
        lift.reset()
        corners.snapTo(end)
    }

    suspend fun animate(spatial: MochiSpringState, effects: MochiSpringState, expanded: Boolean, reduceMotion: Boolean) {
        val end = if (expanded) 1f else 0f
        if (reduceMotion || (currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f) <= 0f) {
            spatial.snapTo(end)
            effects.snapTo(end)
            reset(end)
            return
        }
        val remaining = abs(end - spatial.value).coerceAtMost(1f)
        coroutineScope {
            val impulses = launch {
                launch { opening.run(if (expanded) remaining else 0f) }
                launch { closing.run(if (expanded) 0f else remaining) }
                launch { lift.run(if (expanded) 0f else remaining) }
            }
            launch {
                // 托盘先形成胶囊，再收小圆角。以实际伸展量触发，慢帧和中途反向都无需补时。
                if (expanded && corners.value == 0f) {
                    while (spatial.value < 0.38f) withFrameNanos { }
                }
                corners.animateTo(end, if (expanded) CornerSpring else DropSpring)
            }
            launch { effects.animateTo(end, if (expanded) TraySpring else MochiMotionTokens.QuickSettle) }
            spatial.animateTo(end, if (expanded) TraySpring else DropSpring)
            // 主体落定后不让不可见的冲量尾段延长浮层的生命期。取消整个过渡时保留所有轴。
            impulses.cancelAndJoin()
            opening.reset()
            closing.reset()
            lift.reset()
        }
    }
}

/** 托盘、水滴、圆角和内容直接读取同一帧。仅显影、遮罩与半径有界，允许空间弹簧越过落点。 */
internal fun detachedMorphFrame(
    spatial: Float,
    response: MenuMorphResponse,
    effects: Float,
    anchor: Rect,
    card: Rect,
    cardRadius: Float,
    density: Float,
    minTop: Float = Float.NEGATIVE_INFINITY,
): MorphFrame {
    val progress = spatial.coerceAtLeast(0f)
    val settled = progress.coerceAtMost(1f)
    // 展开时内容与托盘同步。收回时内容先退，完全透明后不能留下子菜单文字残影。
    val reveal = effects.coerceIn(0f, 1f) * (1f - smoothstep(0f, 0.16f, settled - effects) * (1f - smoothstep(0.14f, 0.32f, effects)))
    val openingDip = response.openingDip
    val closingDip = response.closingDip
    val liftAmount = response.dropletLift
    val cw = card.width.coerceAtLeast(1f)
    val scale = lerp(PlatterInControl * min(anchor.width, anchor.height) / cw, 1f, progress)
    val height = lerp(card.width, card.height, progress)
    val toCard = card.center.y - anchor.center.y
    val distance = abs(toCard) / density.coerceAtLeast(1e-3f)
    val openDepth = min(1f, distance / 30f) * 23f + 0.124f * distance
    val closeDepth = min(0.21f * distance, 22f)
    val dip = sign(toCard) * density * (openDepth * openingDip + closeDepth * closingDip)
    val beyond = beyondRound(anchor)
    val left = (1f - progress).coerceIn(0f, 1f)
    val center = Offset(lerp(anchor.center.x, card.center.x, progress), lerp(anchor.center.y, card.center.y, progress) + dip)
    val rawPlatter = rectAt(center, max(0f, card.width * scale + beyond.width * left), max(0f, height * scale + beyond.height * left))
    val platter = if (minTop.isFinite() && card.top >= minTop - 0.5f && rawPlatter.top < minTop) {
        val clampedBottom = max(minTop, rawPlatter.bottom)
        Rect(rawPlatter.left, minTop, rawPlatter.right, clampedBottom)
    } else {
        rawPlatter
    }
    val corners = cardRadius + card.width * CornersReachPerWidth * (1f - response.cornerProgress)
    val extent = lerp(1f, DropletShare, progress)
    val blendPx = MorphBlendDp * density
    val inset = max(anchor.width, anchor.height) * DropletShare / 2f + blendPx + RimDepthDp * density
    val sunk = Offset(lerp(anchor.center.x, card.center.x, DropletShare), lerp(anchor.center.y, card.center.y, DropletShare))
    val target = if (card.width <= inset * 2f || card.height <= inset * 2f) {
        card.center
    } else {
        Offset(sunk.x.coerceIn(card.left + inset, card.right - inset), sunk.y.coerceIn(card.top + inset, card.bottom - inset))
    }
    val lift = sign(toCard) * min(0.25f * distance, 19f) * density * liftAmount
    val droplet = rectAt(
        Offset(lerp(anchor.center.x, target.x, progress), lerp(anchor.center.y, target.y, progress) - lift),
        anchor.width * extent,
        anchor.height * extent,
    )
    val radius = (min(height / 2f, corners) * scale).coerceIn(0f, min(platter.width, platter.height) / 2f)
    val absorbed = (1f - smoothstep(0f, 0.025f, settled)) * (1f - smoothstep(0f, 0.48f, liftAmount))
    val neck = max(smoothstep(0f, 0.61f, settled), smoothstep(0f, 0.8f, closingDip))
    val blend = if (merged(platter, radius, droplet, blendPx)) {
        0f
    } else {
        containedBlend(blendPx * neck * (1f - absorbed), platter, radius, droplet)
    }
    val returning = max(closingDip, max(liftAmount, (settled - reveal).coerceAtLeast(0f)))
    val blur = lerp(OpenContentBlur, 8f, returning) * (1f - reveal)
    return MorphFrame(
        platter = platter,
        radius = radius,
        droplet = droplet,
        blend = blend,
        settled = settled,
        reveal = reveal,
        blur = sqrt(blur * blur + (1.9f * openingDip).pow(2)),
        contentScale = (platter.width / cw).coerceIn(0f, 1.2f),
        glyphAlpha = 1f,
        glyphBlur = 0f,
        absorbed = absorbed,
    )
}

/**
 * 分离式开合（长按预览 MochiContextMenu）：卡片不缩成水滴、原地不动；托盘从卡片靠近面板那一侧的一颗「种子」里长出来，
 * 曲线和融球颈和按钮的开合同一套。种子是卡片边上一颗胶囊，贴着卡片朝向面板的那条边。
 */
internal fun detachSeed(card: Rect, panel: Rect, density: Float): Rect {
    val s = min(36f * density, min(card.width, card.height))
    val px = panel.center.x.coerceIn(card.left, card.right)
    val py = if (panel.center.y >= card.center.y) card.bottom else card.top
    val c = Offset(
        px.coerceIn(card.left + s / 2f, max(card.left + s / 2f, card.right - s / 2f)),
        py.coerceIn(card.top + s / 2f, max(card.top + s / 2f, card.bottom - s / 2f)),
    )
    return rectAt(c, s, s)
}

/** 非包裹选择列表 / 弹出层：种子完全内嵌在入口按钮朝向面板的那一侧边缘内，首帧不探出按钮外，展开与收起沿着入口边缘平滑生长与回缩 */
internal fun anchorEdgeSeed(anchor: Rect, panel: Rect, density: Float): Rect {
    val s = min(36f * density, min(anchor.width, anchor.height))
    val half = s * 0.5f
    val cx = panel.center.x.coerceIn(anchor.left + half, max(anchor.left + half, anchor.right - half))
    val cy = if (panel.center.y >= anchor.center.y) {
        (anchor.bottom - half).coerceAtLeast(anchor.center.y)
    } else {
        (anchor.top + half).coerceAtMost(anchor.center.y)
    }
    return rectAt(Offset(cx, cy), s, s)
}
