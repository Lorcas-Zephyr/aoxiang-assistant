// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiRoundedRectangle

/**
 * 应用统一使用的圆角，从小到大排列。通过 `MochiTheme.shapes` 读取，都使用平滑的连续圆角。
 *
 * @property extraSmall 最小的圆角。
 * @property small 小圆角。
 * @property medium 中等圆角。
 * @property large 大圆角，也是普通容器的默认圆角。
 * @property largeIncreased 比 [large] 稍大。
 * @property extraLarge 特大圆角。
 * @property extraLargeIncreased 比 [extraLarge] 稍大。
 * @property extraExtraLarge 最大的圆角。
 * @property full 胶囊形。
 */
@Immutable
public data class MochiShapes(
    val extraSmall: Shape = ShapeExtraSmall,
    val small: Shape = ShapeSmall,
    val medium: Shape = ShapeMedium,
    val large: Shape = ShapeLarge,
    val largeIncreased: Shape = ShapeLargeIncreased,
    val extraLarge: Shape = ShapeExtraLarge,
    val extraLargeIncreased: Shape = ShapeExtraLargeIncreased,
    val extraExtraLarge: Shape = ShapeExtraExtraLarge,
    val full: Shape = MochiCapsule,
)

private val ShapeExtraSmall: Shape = MochiRoundedRectangle(4.dp)
private val ShapeSmall: Shape = MochiRoundedRectangle(8.dp)
private val ShapeMedium: Shape = MochiRoundedRectangle(12.dp)
private val ShapeLarge: Shape = MochiRoundedRectangle(16.dp)
private val ShapeLargeIncreased: Shape = MochiRoundedRectangle(20.dp)
private val ShapeExtraLarge: Shape = MochiRoundedRectangle(28.dp)
private val ShapeExtraLargeIncreased: Shape = MochiRoundedRectangle(32.dp)
private val ShapeExtraExtraLarge: Shape = MochiRoundedRectangle(48.dp)

private val DefaultShapes = MochiShapes()

/** 返回主题共用的默认圆角形状。 */
public fun defaultShapes(): MochiShapes = DefaultShapes
