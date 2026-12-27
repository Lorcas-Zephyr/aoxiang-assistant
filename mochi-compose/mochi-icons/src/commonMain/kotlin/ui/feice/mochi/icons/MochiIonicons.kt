// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.icons

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.RenderVectorGroup
import androidx.compose.ui.graphics.vector.VectorConfig
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.VectorProperty
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.LocalMochiIconDraw
import ui.feice.mochi.theme.LocalMochiIconProvider
import ui.feice.mochi.theme.LocalMochiSymbolWeight

/**
 * 图标的画法。
 *
 * - [MochiIconStyle.Outline]：圆角线条，适合大多数地方。
 * - [MochiIconStyle.Filled]：实心或更粗的线条，适合选中状态和带底色的图标。
 * - [MochiIconStyle.Sharp]：直角线条，适合风格硬朗的界面，应整套统一使用。
 */
public enum class MochiIconStyle { Outline, Filled, Sharp }

/** 图标目录里的一项，用来制作图标选择界面。 */
@Immutable
public class MochiIconInfo internal constructor(
    /** 图标名称。 */
    public val name: String,
    /** 用于查找的英文标签和别名。 */
    public val tags: List<String>,
    /** 用于查找的中文关键词。 */
    public val keywordsZh: List<String>,
    private val styleBits: Int,
) {
    /** 这个图标有没有这种画法 */
    public fun has(style: MochiIconStyle): Boolean = styleBits and style.bit != 0

    override fun toString(): String = name
}

private val MochiIconStyle.bit: Int
    get() = when (this) {
        MochiIconStyle.Outline -> 1
        MochiIconStyle.Filled -> 2
        MochiIconStyle.Sharp -> 4
    }

/** 兼容 Ionicons 名称的图标入口，已有的 `MochiIonicon("...")` 不需要修改。新代码使用 [MochiLucide] 和 [MochiLucideIcon]。 */
public expect object MochiIonicons {
    /** 内置图标数据的版本。 */
    public val Version: String

    /**
     * 按名称、英文标签或中文关键词查找图标，不区分大小写。用空格分开多个词时，需要全部符合。
     *
     * @param catalog 要查找的图标目录。
     * @param query 要查找的文字。
     */
    public fun search(catalog: List<MochiIconInfo>, query: String): List<MochiIconInfo>
}

internal fun searchIcons(catalog: List<MochiIconInfo>, query: String): List<MochiIconInfo> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return catalog
    val terms = trimmed.lowercase().split(' ').filter { it.isNotEmpty() }
    if (terms.isEmpty()) return catalog
    fun rank(info: MochiIconInfo): Int {
        var worst = 0
        for (t in terms) {
            val r = when {
                info.name == t -> 0
                info.name.startsWith(t) -> 1
                info.name.contains(t) -> 2
                info.keywordsZh.any { it.contains(t) } || info.tags.any { it.startsWith(t) } -> 3
                else -> return -1
            }
            if (r > worst) worst = r
        }
        return worst
    }
    // 将 (rank, 原始下标) 打包进 LongArray 排序，避免每个命中项分配 Pair 与二次列表拷贝
    val hits = LongArray(catalog.size)
    var hitCount = 0
    for (i in catalog.indices) {
        val r = rank(catalog[i])
        if (r >= 0) {
            hits[hitCount++] = (r.toLong() shl 32) or (i.toLong() and 0xFFFFFFFFL)
        }
    }
    if (hitCount == 0) return emptyList()
    var preSorted = true
    for (i in 1 until catalog.size) {
        if (catalog[i - 1].name > catalog[i].name) {
            preSorted = false
            break
        }
    }
    if (preSorted) {
        java.util.Arrays.sort(hits, 0, hitCount)
        return List(hitCount) { idx -> catalog[(hits[idx] and 0xFFFFFFFFL).toInt()] }
    }
    return (0 until hitCount)
        .map { idx -> hits[idx] }
        .sortedWith(
            compareBy(
                { (it ushr 32).toInt() },
                { catalog[(it and 0xFFFFFFFFL).toInt()].name },
            ),
        )
        .map { catalog[(it and 0xFFFFFFFFL).toInt()] }
}

internal suspend fun preloadIcons(assets: IconAssets) {
    withContext(Dispatchers.IO) {
        IconStore.warmUp(assets)
        IconStore.index(assets)
    }
}

/**
 * [MochiIonicon] 与 [MochiLucideIcon] 不写 style 时用的样式。应用想整体换成实心（或直角）图标时在根部提供一次，
 * 页面里不用逐个写 style；名字里自带 -outline / -sharp 的仍按名字画
 */
public val LocalMochiIconStyle: androidx.compose.runtime.ProvidableCompositionLocal<MochiIconStyle> =
    androidx.compose.runtime.staticCompositionLocalOf { MochiIconStyle.Outline }

/** [MochiIonicon] 的默认值 */
public object MochiIoniconDefaults {
    /** 图标的默认边长，适合与正文放在一起。 */
    public val Size: Dp = 22.dp
}

/**
 * 按 Ionicons 名称取得图标，新代码使用 [rememberMochiLucideIcon]。
 *
 * @param name 图标名称，例如 `"heart"`。
 * @param style 描边、实心还是直角。
 * @param optical 是否调整大小和位置，让不同图标看起来一样大。
 */
@Composable
public fun rememberMochiIonicon(name: String, style: MochiIconStyle = LocalMochiIconStyle.current, optical: Boolean = true): ImageVector? {
    val provider = LocalMochiIconProvider.current
    if (provider != null && provider !== MochiLucide.Provider) {
        provider.resolve(name, style == MochiIconStyle.Filled)?.let { return it }
    }
    return rememberBuiltInIcon(name, style, optical, legacy = true)
}

@Composable
internal fun rememberBuiltInIcon(name: String, style: MochiIconStyle, optical: Boolean, legacy: Boolean): ImageVector? {
    val assets = currentIconAssets()
    val weight = LocalMochiSymbolWeight.current
    return remember(assets, name, style, optical, weight, legacy) {
        IconStore.vector(assets, name, style, weight.weight, optical, legacy)
    }
}

/**
 * 按 Ionicons 名称显示图标，新代码使用 [MochiLucideIcon]。
 *
 * @param name 图标名称，例如 `"heart"`。名称不存在时不显示。
 * @param style 描边、实心还是直角。
 * @param tint 图标颜色。
 * @param size 图标边长。
 * @param contentDescription 读屏念出的名称。旁边已经有文字时传 `null`。
 * @param optical 是否调整大小和位置，让不同图标看起来一样大。跟在文字后的箭头、对勾等小符号传 `false`。
 */
@Composable
public fun MochiIonicon(
    name: String,
    modifier: Modifier = Modifier,
    style: MochiIconStyle = LocalMochiIconStyle.current,
    tint: Color = LocalContentColor.current,
    size: Dp = MochiIoniconDefaults.Size,
    contentDescription: String? = null,
    optical: Boolean = true,
) {
    val vector = rememberMochiIonicon(name, style, optical)
    if (vector == null) {
        check(!isIconDebuggable()) { "没有叫 \"$name\" 的图标，名字见 MochiLucide.catalog()" }
        return
    }
    RenderMochiVectorIcon(vector, tint, size, contentDescription, modifier)
}

@Composable
internal fun RenderMochiVectorIcon(
    vector: ImageVector,
    tint: Color,
    size: Dp,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    val iconModifier = modifier.size(size)
    val draw = LocalMochiIconDraw.current
    if (draw != null) {
        DrawnIcon(vector, draw, tint, contentDescription, iconModifier)
        return
    }
    Image(
        rememberVectorPainter(vector),
        contentDescription = contentDescription,
        modifier = iconModifier,
        colorFilter = if (tint != Color.Unspecified) ColorFilter.tint(tint) else null,
    )
}

/**
 * 按进度描绘一个图标：描边路径依次从起点画到终点（后一段比前一段晚一点起笔，互相接上），
 * 实心路径（圆点、填充块）在描边快画完时淡入。每帧只改各段的裁剪终点和透明度，路径本身不重建
 */
@Composable
private fun DrawnIcon(
    vector: ImageVector,
    progress: () -> Float,
    tint: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    val parts = remember(vector) { DrawParts.of(vector.root) }
    // 将 progress() 读取下沉到 VectorPainter 内部子组合闭包，避免动画每帧重组外层 DrawnIcon 与 Image
    val painter = rememberVectorPainter(
        defaultWidth = vector.defaultWidth,
        defaultHeight = vector.defaultHeight,
        viewportWidth = vector.viewportWidth,
        viewportHeight = vector.viewportHeight,
        name = vector.name,
        tintColor = tint,
        tintBlendMode = BlendMode.SrcIn,
        autoMirror = false,
    ) { _, _ ->
        val p = progress().coerceIn(0f, 1f)
        RenderVectorGroup(vector.root, parts.configs(p))
    }
    Image(painter, contentDescription = contentDescription, modifier = modifier)
}

/** 图标里要描的描边段和要淡入的实心段（按路径名字） */
private class DrawParts(private val strokes: List<String>, private val fills: List<String>) {
    fun configs(p: Float): Map<String, VectorConfig> {
        if (p >= 1f) return emptyMap()
        val map = HashMap<String, VectorConfig>(strokes.size + fills.size)
        val n = strokes.size
        strokes.forEachIndexed { i, name ->
            // 起笔依次错开，整组描边在 [0, StrokeEnd] 里画完；只有实心段的图标直接进入淡入
            val start = if (n > 1) StrokeStagger * i / (n - 1) else 0f
            val t = ease(((p - start) / (StrokeEnd - start)).coerceIn(0f, 1f))
            map[name] = TrimConfig(t)
        }
        val from = if (n == 0) 0f else FillFrom
        val a = ease(((p - from) / (1f - from)).coerceIn(0f, 1f))
        fills.forEach { map[it] = FillConfig(a) }
        return map
    }

    companion object {
        fun of(root: VectorGroup): DrawParts {
            val strokes = ArrayList<String>()
            val fills = ArrayList<String>()
            fun walk(g: VectorGroup) {
                for (node in g) {
                    when (node) {
                        is VectorGroup -> walk(node)

                        is VectorPath -> if (node.stroke != null) {
                            strokes += node.name
                        } else if (node.fill != null) {
                            fills += node.name
                        }
                    }
                }
            }
            walk(root)
            return DrawParts(strokes, fills)
        }

        private fun ease(t: Float): Float = t * t * (3f - 2f * t)
    }
}

private class TrimConfig(private val end: Float) : VectorConfig {
    @Suppress("UNCHECKED_CAST")
    override fun <T> getOrDefault(property: VectorProperty<T>, defaultValue: T): T = when (property) {
        is VectorProperty.TrimPathEnd -> end as T

        // 还没起笔的一段完全不画（裁到 0 时圆线头还会留下一个点）
        is VectorProperty.StrokeAlpha -> (if (end <= 0.001f) 0f else defaultValue) as T

        else -> defaultValue
    }
}

private class FillConfig(private val alpha: Float) : VectorConfig {
    @Suppress("UNCHECKED_CAST")
    override fun <T> getOrDefault(property: VectorProperty<T>, defaultValue: T): T = when (property) {
        is VectorProperty.FillAlpha -> ((defaultValue as Float) * alpha) as T
        else -> defaultValue
    }
}

/** 最后一段描边起笔的时刻、所有描边画完的时刻、实心部分开始淡入的时刻（占整个描绘进度的比例） */
private const val StrokeStagger = 0.35f
private const val StrokeEnd = 0.85f
private const val FillFrom = 0.6f
