// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Immutable
import ui.feice.mochi.anim.MochiMotion
import ui.feice.mochi.anim.MochiMotions

/**
 * 应用统一使用的动画。位置和大小变化可以略微回弹，颜色和透明度变化不回弹，各有快、默认、慢三档。
 *
 * @property fastSpatial 较小元素的位置和大小变化，例如开关。
 * @property defaultSpatial 一般的位置和大小变化。
 * @property slowSpatial 大面积的位置和大小变化。
 * @property fastEffects 较快的颜色和透明度变化。
 * @property defaultEffects 一般的颜色和透明度变化。
 * @property slowEffects 较慢的颜色和透明度变化。
 * @property menu 菜单打开和关闭的动画。
 */
@Immutable
public data class MochiMotionScheme(
    val fastSpatial: FiniteAnimationSpec<Float> = DefaultFastSpatial,
    val defaultSpatial: FiniteAnimationSpec<Float> = DefaultSpatial,
    val slowSpatial: FiniteAnimationSpec<Float> = DefaultSlowSpatial,
    val fastEffects: FiniteAnimationSpec<Float> = DefaultFastEffects,
    val defaultEffects: FiniteAnimationSpec<Float> = DefaultEffects,
    val slowEffects: FiniteAnimationSpec<Float> = DefaultSlowEffects,
    val menu: MochiMotion = MochiMotions.Ios26,
)

private val DefaultFastSpatial: FiniteAnimationSpec<Float> = spring(dampingRatio = 0.6f, stiffness = 800f)
private val DefaultSpatial: FiniteAnimationSpec<Float> = spring(dampingRatio = 0.8f, stiffness = 380f)
private val DefaultSlowSpatial: FiniteAnimationSpec<Float> = spring(dampingRatio = 0.8f, stiffness = 200f)
private val DefaultFastEffects: FiniteAnimationSpec<Float> = spring(dampingRatio = 1f, stiffness = 3800f)
private val DefaultEffects: FiniteAnimationSpec<Float> = spring(dampingRatio = 1f, stiffness = 1600f)
private val DefaultSlowEffects: FiniteAnimationSpec<Float> = spring(dampingRatio = 1f, stiffness = 800f)

private val DefaultMotionScheme = MochiMotionScheme()

/** 返回主题共用的默认动效配置，菜单使用 [MochiMotions.Ios26]。 */
public fun defaultMotionScheme(): MochiMotionScheme = DefaultMotionScheme
