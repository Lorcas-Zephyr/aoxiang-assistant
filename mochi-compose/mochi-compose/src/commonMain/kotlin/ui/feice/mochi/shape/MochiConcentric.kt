// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.shape

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp

/**
 * 让内外两层圆角的边缘保持等宽：里面的圆角半径等于外面的半径减去两者的间距。
 *
 * 外层用 [MochiConcentricContainer] 说明圆角和间距，里面的元素用 [shape] 取得合适的形状。可以逐层嵌套。
 */
public object MochiConcentric {
    /** 默认最小圆角：间距太大时内圈也不会变成直角 */
    public val Minimum: Dp = 4.dp

    /**
     * 计算里面一层的圆角半径。
     *
     * @param outer 外层的圆角半径。
     * @param inset 两层之间的距离。
     * @param minimum 结果不会小于这个值。
     */
    public fun inner(outer: Dp, inset: Dp, minimum: Dp = Minimum): Dp = (outer - inset).coerceAtLeast(minimum)

    /** 当前容器里贴着内边距放的元素该用的圆角；不在 [MochiConcentricContainer] 里时是 null */
    public val current: Dp?
        @Composable @ReadOnlyComposable
        get() = LocalMochiConcentricCorner.current

    /**
     * 返回当前容器里的元素应使用的形状。
     *
     * @param fallback 不在 [MochiConcentricContainer] 里时使用的圆角半径。
     * @param extraInset 元素到容器内边缘的额外距离。
     */
    @Composable
    @ReadOnlyComposable
    public fun shape(fallback: Dp = 16.dp, extraInset: Dp = 0.dp): Shape {
        val r = LocalMochiConcentricCorner.current?.let { inner(it, extraInset) } ?: fallback
        return cachedConcentricShape(r)
    }
}

private const val IntRadiusCacheMax = 48
private const val FractionalRadiusCacheMax = 64

private val IntRadiusShapes = arrayOfNulls<Shape>(IntRadiusCacheMax + 1)
private val FractionalRadiusShapes = object : LinkedHashMap<Int, Shape>(16, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, Shape>?): Boolean = size > FractionalRadiusCacheMax
}

private fun cachedConcentricShape(radius: Dp): Shape {
    val v = radius.value
    val intVal = v.toInt()
    if (intVal in 0..IntRadiusCacheMax && intVal.toFloat() == v) {
        IntRadiusShapes[intVal]?.let { return it }
        synchronized(IntRadiusShapes) {
            return IntRadiusShapes[intVal] ?: MochiRoundedRectangle(radius).also { IntRadiusShapes[intVal] = it }
        }
    }
    val bits = v.toRawBits()
    synchronized(FractionalRadiusShapes) {
        return FractionalRadiusShapes.getOrPut(bits) { MochiRoundedRectangle(radius) }
    }
}

/**
 * 告诉里面的元素外层的圆角和间距，配合 [MochiConcentric.shape] 使用。不会改变布局，间距仍需自己添加。
 *
 * ```kotlin
 * MochiConcentricContainer(corner = 26.dp, padding = 8.dp) {
 *     Image(photo, null, Modifier.padding(8.dp).clip(MochiConcentric.shape()))
 * }
 * ```
 *
 * @param corner 外层的圆角半径。
 * @param padding 外层边缘到内容的距离。
 * @param content 容器内容。
 */
@Composable
public fun MochiConcentricContainer(corner: Dp, padding: Dp, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalMochiConcentricCorner provides MochiConcentric.inner(corner, padding), content = content)
}

internal val LocalMochiConcentricCorner = staticCompositionLocalOf<Dp?> { null }
