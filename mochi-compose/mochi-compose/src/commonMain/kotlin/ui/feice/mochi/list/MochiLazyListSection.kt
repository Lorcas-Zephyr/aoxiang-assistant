// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package ui.feice.mochi.list

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.capsule.ContinuousRoundedRectangle
import ui.feice.mochi.shape.MochiContinuity

/**
 * 懒加载列表里相邻两项之间的间距（`LazyColumn(verticalArrangement = Arrangement.spacedBy(x))` 的 x）。
 * [mochiListSection] 的各行要跨过这段间距连成一张卡片，所以得知道它是多少。
 * [ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold] / [ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold]
 * 自己会提供；自己写的 LazyColumn 用了 spacedBy 时，用 CompositionLocalProvider 把同一个值提供进去。
 */
public val LocalMochiListItemSpacing: ProvidableCompositionLocal<Dp> = compositionLocalOf { 0.dp }

/** [mochiListSection] 里加行的地方 */
public interface MochiListSectionScope {
    /**
     * 添加一行，通常放一个 [MochiListRow]。
     *
     * @param key 这一行的标识。
     * @param contentType 行的类型。类型相同的行可以重复利用，滚动更流畅。
     * @param content 行的内容。
     */
    public fun row(key: Any? = null, contentType: Any? = null, content: @Composable () -> Unit)

    /**
     * 按数量添加多行。
     *
     * @param count 行数。
     * @param key 根据序号返回行的标识。
     * @param contentType 根据序号返回行的类型。
     * @param content 根据序号显示内容。
     */
    public fun rows(
        count: Int,
        key: ((index: Int) -> Any)? = null,
        contentType: (index: Int) -> Any? = { null },
        content: @Composable (index: Int) -> Unit,
    )
}

/**
 * 为一组数据各添加一行。
 *
 * @param items 数据。
 * @param key 返回每项数据的标识。列表会增减或排序时应设置。
 * @param contentType 返回行的类型。
 * @param content 每项数据的内容。
 */
public inline fun <T> MochiListSectionScope.rows(
    items: List<T>,
    noinline key: ((item: T) -> Any)? = null,
    crossinline contentType: (item: T) -> Any? = { null },
    crossinline content: @Composable (item: T) -> Unit,
): Unit = rows(
    count = items.size,
    key = if (key != null) { index: Int -> key(items[index]) } else null,
    contentType = { index: Int -> contentType(items[index]) },
) { index -> content(items[index]) }

/**
 * 懒加载列表里的分组卡片，外观与 [MochiListSection] 相同，但只创建屏幕附近的行。行数较多时使用它。
 *
 * ```kotlin
 * MochiLazyCompactTitleScaffold(title = "来源") {
 *     mochiListSection("sources", header = "全部来源") {
 *         rows(sources, key = { it.id }) { source ->
 *             MochiListRow(source.name, value = source.status, chevron = true, onClick = { open(source) })
 *         }
 *     }
 * }
 * ```
 *
 * 不要把每一行分别放进 [MochiListCard]，那样会变成许多分开的卡片。
 * 在自己的懒加载列表里使用时，如果列表设置了项目间距，需要通过 [LocalMochiListItemSpacing] 告诉它。
 *
 * @param key 分组的标识，在同一个列表里不能重复。
 * @param header 卡片上方的标题。
 * @param footer 卡片下方的说明。
 * @param colors 卡片和行的颜色。传 `null` 时使用默认配色。
 * @param content 用 `row` 和 `rows` 添加内容。
 */
public fun LazyListScope.mochiListSection(
    key: Any,
    header: String? = null,
    footer: String? = null,
    colors: MochiListColors? = null,
    content: MochiListSectionScope.() -> Unit,
) {
    val rows = SectionRows().apply(content)
    val total = rows.total
    if (total == 0) {
        if (header != null || footer != null) {
            item(key = "mochi-section:$key") {
                val c = colors ?: MochiListDefaults.colors()
                Column(Modifier.fillMaxWidth()) {
                    if (header != null) MochiListSectionHeader(header, color = c.secondary)
                    if (footer != null) MochiListSectionFooter(footer, color = c.secondary)
                }
            }
        }
        return
    }
    rows.intervals.forEach { iv ->
        items(
            count = iv.count,
            key = { i -> "mochi-section:$key:" + (iv.key?.invoke(i)?.toString() ?: "#${iv.start + i}") },
            contentType = { i -> iv.contentType(i)?.let(::SectionRowType) ?: NullSectionRowType },
        ) { i ->
            val index = iv.start + i
            SectionSegment(
                section = key,
                index = index,
                first = index == 0,
                last = index == total - 1,
                header = header.takeIf { index == 0 },
                footer = footer.takeIf { index == total - 1 },
                colors = colors,
            ) { iv.content(i) }
        }
    }
}

/**
 * 分组里一行的 contentType。条目动画（[withMochiItemAnimation]）认它：分组的行不做插入淡入——
 * 每段卡片往下多画一截盖住项间距（[coverItemSpacing]），淡入的半透明图层只按条目自己的范围离屏画，
 * 多画的那截被切掉，淡入那几帧行间露缝、最后一行字被裁（转场途中数据才到时最明显）
 */
@Immutable
internal data class SectionRowType(val type: Any?)

private val NullSectionRowType = SectionRowType(null)

private val SectionCornerBoth: Shape = ContinuousRoundedRectangle(
    MochiListDefaults.SectionCorner,
    MochiListDefaults.SectionCorner,
    MochiListDefaults.SectionCorner,
    MochiListDefaults.SectionCorner,
    MochiContinuity,
)
private val SectionCornerTop: Shape = ContinuousRoundedRectangle(
    MochiListDefaults.SectionCorner,
    MochiListDefaults.SectionCorner,
    0.dp,
    0.dp,
    MochiContinuity,
)
private val SectionCornerBottom: Shape = ContinuousRoundedRectangle(
    0.dp,
    0.dp,
    MochiListDefaults.SectionCorner,
    MochiListDefaults.SectionCorner,
    MochiContinuity,
)

private class SectionInterval(
    val start: Int,
    val count: Int,
    val key: ((Int) -> Any)?,
    val contentType: (Int) -> Any?,
    val content: @Composable (Int) -> Unit,
)

private class SectionRows : MochiListSectionScope {
    val intervals = ArrayList<SectionInterval>()
    var total = 0

    override fun row(key: Any?, contentType: Any?, content: @Composable () -> Unit) {
        rows(1, if (key != null) { _ -> key } else null, { contentType }) { content() }
    }

    override fun rows(count: Int, key: ((Int) -> Any)?, contentType: (Int) -> Any?, content: @Composable (Int) -> Unit) {
        if (count <= 0) return
        intervals += SectionInterval(total, count, key, contentType, content)
        total += count
    }
}

@Composable
private fun SectionSegment(
    section: Any,
    index: Int,
    first: Boolean,
    last: Boolean,
    header: String?,
    footer: String?,
    colors: MochiListColors?,
    content: @Composable () -> Unit,
) {
    val c = colors ?: MochiListDefaults.colors()
    // 中间行用 RectangleShape，避免每行构造零圆角的 G2 Outline.Generic(Path)
    val shape = when {
        first && last -> SectionCornerBoth
        first -> SectionCornerTop
        last -> SectionCornerBottom
        else -> RectangleShape
    }
    val spacing = if (last) 0.dp else LocalMochiListItemSpacing.current
    val link = if (first && last) {
        null
    } else {
        remember(section, index) { SectionSegmentLink(section, index, !last) }.also {
            it.hasNext = !last
            DisposableEffect(it) { onDispose { it.release() } }
        }
    }
    val cardModifier = if (last) Modifier else Modifier.coverItemSpacing(spacing)
    if (header == null && footer == null) {
        ListCardImpl(
            // 不是末行：报告的高度少一段项间距，画出来的部分正好盖住和下一行之间那段间距，两行连成一张卡片
            modifier = cardModifier,
            colors = c,
            showDividers = true,
            animateHeight = false,
            shape = shape,
            topEdge = first,
            bottomEdge = last,
            staticDividers = true,
            link = link,
            content = content,
        )
    } else {
        Column(Modifier.fillMaxWidth()) {
            if (header != null) MochiListSectionHeader(header, color = c.secondary)
            ListCardImpl(
                modifier = cardModifier,
                colors = c,
                showDividers = true,
                animateHeight = false,
                shape = shape,
                topEdge = first,
                bottomEdge = last,
                staticDividers = true,
                link = link,
                content = content,
            )
            if (footer != null) MochiListSectionFooter(footer, color = c.secondary)
        }
    }
}

private fun Modifier.coverItemSpacing(spacing: Dp): Modifier = layout { measurable, constraints ->
    val p = measurable.measure(constraints)
    val spacingPx = spacing.roundToPx().coerceAtLeast(0)
    val cut = spacingPx.coerceAtMost(p.height)
    // 当子项（如左滑删除收起）高度小于列表项间距时，向下贴齐下一段的顶边，避免卡片在收起后半段从中间撕裂露底
    val shiftDown = (spacingPx - p.height).coerceAtLeast(0)
    layout(p.width, p.height - cut) { p.place(0, shiftDown) }
}

/** 懒加载分组里相邻两段互相找到对方：段间分隔线要跟着下一段第一行的按下或收起一起淡出 */
@Stable
internal class SectionSegmentLink(section: Any, index: Int, hasNext: Boolean = true) {
    private val prevKey = SegmentKey(section, index - 1)
    private val self = SegmentKey(section, index)
    private val nextKey = SegmentKey(section, index + 1)
    var hasNext: Boolean by mutableStateOf(hasNext)
    private var nextEpoch by mutableIntStateOf(0)
    private var published: ListItemInfo? = null

    fun publish(info: ListItemInfo?) {
        if (info === published && Links[self] === (if (info == null) null else this)) return
        published = info
        if (info == null) Links.remove(self) else Links[self] = this
        Links[prevKey]?.nextEpoch++
    }

    fun next(): ListItemInfo? {
        nextEpoch
        return Links[nextKey]?.published
    }

    fun release() {
        if (Links[self] === this) {
            Links.remove(self)
            Links[prevKey]?.nextEpoch++
        }
        published = null
    }

    private data class SegmentKey(val section: Any, val index: Int)

    private companion object {
        // 只在主线程的测量 / 绘制里读写
        val Links = HashMap<SegmentKey, SectionSegmentLink>()
    }
}
