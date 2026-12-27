// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.tablet

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.shape.MochiCapsule

/** 侧栏里各个落点相对侧栏左上角的位置（px）。滚出屏幕的落点会被移除。 */
@Stable
internal class SidebarTravelTargets {
    private var root by mutableStateOf<LayoutCoordinates?>(null)
    private val rects = mutableStateMapOf<Any, Rect>()

    operator fun get(key: Any): Rect? = rects[key]

    fun rootModifier(): Modifier = Modifier.onPlaced { root = it }

    fun modifier(key: Any): Modifier = Modifier.composed {
        DisposableEffect(key) { onDispose { rects.remove(key) } }
        onGloballyPositioned { c ->
            val r = root?.takeIf { it.isAttached } ?: return@onGloballyPositioned
            val rect = r.localBoundingBoxOf(c, clipBounds = false)
            if (rects[key] != rect) rects[key] = rect
        }
    }

    companion object {
        const val PANEL = "panel"
        const val SEARCH = "search"
    }
}

/** 标签栏里各个元素相对胶囊中心的位置（px）。 */
internal class CapsuleSlots(val width: Float, val height: Float, inset: Float, side: Float, private val count: Int) {
    private val itemWidth = (width - (inset + side) * 2f) / count
    private val edge = inset + side

    val panel = inset + side * 0.5f - width * 0.5f
    val search = -panel
    val pill = Size(itemWidth, height - inset * 2f)

    fun tab(index: Int): Float = edge + itemWidth * (index.coerceIn(0, count - 1) + 0.5f) - width * 0.5f
}

/** 收拢时在标签栏、展开后在侧栏各行，两头用各自的样式。 */
internal class SidebarTravelStyle(
    val tabText: TextStyle,
    val rowText: TextStyle,
    val tabContent: Color,
    val tabSelectedContent: Color,
    val rowContent: Color,
    val headerContent: Color,
    val searchContent: Color,
    val tabPill: Color,
    val rowPill: Color,
)

/**
 * 侧栏开合途中，标签栏里的分类、选中底块和两侧按钮沿同一进度移到侧栏里对应的位置。
 * 起点跟着胶囊那块水滴，随后交给展开的外框，不单独计时。
 *
 * @param travel 0 = 标签栏，1 = 侧栏。
 * @param droplet 胶囊那块水滴此刻的位置，已经并进外框时是 null。
 * @param platter 外框此刻的位置。
 * @param contentScale 侧栏内容此刻的缩放。
 */
@Stable
internal class SidebarTravel(
    val slots: CapsuleSlots,
    val targets: SidebarTravelTargets,
    val travel: () -> Float,
    val droplet: () -> Rect?,
    val platter: () -> Rect,
    val contentScale: () -> Float,
) {
    val fraction: Float get() = smoothstep(0.04f, 0.86f, travel())

    /** 侧栏里没有对应位置的内容随外框展开显出来。 */
    val contentAlpha: Float get() = smoothstep(0.12f, 0.62f, travel())

    /** 标题和搜索框挡在分类的去路上，等分类过去再出现。 */
    val headerAlpha: Float get() = smoothstep(0.5f, 0.86f, travel())

    fun path(slotX: Float, target: Offset?): Offset {
        val p = platter()
        val d = droplet() ?: p
        val handOff = smoothstep(0f, 0.4f, travel())
        val squeeze = mix(d.width, p.width, handOff) / slots.width
        val from = Offset(
            mix(d.center.x, p.center.x, handOff) + slotX * squeeze,
            mix(d.center.y, p.top + slots.height * 0.5f, handOff),
        )
        if (target == null) return from
        val s = contentScale()
        val q = fraction
        return Offset(mix(from.x, p.left + target.x * s, q), mix(from.y, p.top + target.y * s, q))
    }

    /** 第 [index] 个分类所在的整行此刻离落点多远（侧栏内的 px），图标和数字用它跟上标题。 */
    fun rowShift(index: Int): Float {
        val target = targets[index] ?: return 0f
        return (path(slots.tab(index), target.center).y - platter().top) / contentScale().coerceAtLeast(0.01f) - target.center.y
    }
}

/**
 * 画正在移动的分类标题、选中底块和两侧按钮，盖在外框和水滴上面。
 *
 * @param rowTextStart 行左边缘到标题左边缘的距离（px）。
 */
@Composable
internal fun SidebarTravelLayer(
    motion: SidebarTravel,
    categories: List<SidebarCategory>,
    selectedIndex: Int,
    style: SidebarTravelStyle,
    rowTextStart: Float,
    pillInset: Float,
) {
    val slots = motion.slots
    val targets = motion.targets

    // 落点不在屏幕上（列表滚走了或正在筛选）时留在原处淡出
    fun stay(target: Rect?): Float = if (target != null) 1f else 1f - smoothstep(0f, 0.28f, motion.travel())

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().drawBehind {
                val q = motion.fraction
                val row = targets[selectedIndex]
                val s = motion.contentScale()
                val c = motion.path(slots.tab(selectedIndex), row?.center)
                val w = if (row == null) slots.pill.width else mix(slots.pill.width, (row.width - pillInset * 2f) * s, q)
                val h = if (row == null) slots.pill.height else mix(slots.pill.height, row.height * s, q)
                val r = Rect(Offset(c.x - w * 0.5f, c.y - h * 0.5f), Size(w, h))
                if (r.width > 1f && r.height > 1f) {
                    translate(r.left, r.top) {
                        drawOutline(
                            MochiCapsule.createOutline(r.size, layoutDirection, this),
                            mixPill(style.tabPill, style.rowPill, q),
                            alpha = stay(row),
                        )
                    }
                }
            },
        )
        categories.forEachIndexed { index, category ->
            val ratio = style.rowText.fontSize.value / style.tabText.fontSize.value
            val tabColor = if (index == selectedIndex) style.tabSelectedContent else style.tabContent

            @Composable
            fun Label(row: Boolean) {
                Text(
                    category.title,
                    Modifier.freeSize().graphicsLayer {
                        val target = targets[index]
                        val q = if (target == null) 0f else motion.fraction
                        val rowWidth = if (row) size.width else size.width * ratio
                        val c = motion.path(slots.tab(index), target?.let { Offset(it.left + rowTextStart + rowWidth * 0.5f, it.center.y) })
                        val scale = if (row) mix(1f / ratio, motion.contentScale(), q) else mix(1f, ratio * motion.contentScale(), q)
                        translationX = c.x - size.width * 0.5f
                        translationY = c.y - size.height * 0.5f
                        scaleX = scale
                        scaleY = scale
                        alpha = (if (row) q else 1f - q) * stay(target)
                    },
                    style = if (row) style.rowText else style.tabText,
                    color = if (row) style.rowContent else tabColor,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Label(row = false)
            Label(row = true)
        }

        val panel = targets[SidebarTravelTargets.PANEL]
        Glyph(
            DemoIcons.PANEL_LEFT,
            style.headerContent,
            Modifier.freeSize().graphicsLayer {
                val c = motion.path(slots.panel, panel?.center)
                translationX = c.x - size.width * 0.5f
                translationY = c.y - size.height * 0.5f
            },
            size = 19,
        )
        Glyph(
            DemoIcons.SEARCH,
            style.searchContent,
            Modifier.freeSize().graphicsLayer {
                // 搜索框的图标在左端、比标签栏里的略小，靠近落点时交给搜索框自己的那一个
                val target = targets[SidebarTravelTargets.SEARCH]
                val c = motion.path(slots.search, target?.let { Offset(it.left + it.height * 0.5f, it.center.y) })
                translationX = c.x - size.width * 0.5f
                translationY = c.y - size.height * 0.5f
                alpha = 1f - smoothstep(0.35f, 0.75f, motion.travel())
            },
            size = 18,
        )
    }
}

private fun smoothstep(e0: Float, e1: Float, x: Float): Float {
    val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** 不透明色和半透明色之间按最终看到的深浅过渡。直接插值颜色和透明度，中途会先变深再变浅。 */
private fun mixPill(a: Color, b: Color, t: Float): Color {
    val alpha = mix(a.alpha, b.alpha, t)
    if (alpha <= 0f) return Color.Transparent
    fun channel(x: Float, y: Float) = (mix(x * a.alpha, y * b.alpha, t) / alpha).coerceIn(0f, 1f)
    return Color(channel(a.red, b.red), channel(a.green, b.green), channel(a.blue, b.blue), alpha)
}

private fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t

/** 按自身大小测量、不占位，位置全由图层决定。 */
private fun Modifier.freeSize(): Modifier = layout { measurable, _ ->
    val p = measurable.measure(Constraints())
    layout(0, 0) { p.place(0, 0) }
}
