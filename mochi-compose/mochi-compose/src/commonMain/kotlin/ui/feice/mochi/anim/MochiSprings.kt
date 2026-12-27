// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.anim

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import kotlin.math.PI

/**
 * 用时长和回弹程度创建弹簧，不必自己换算刚度和阻尼。常用的几种可以直接用 [MochiSprings]。
 *
 * @param durationMillis 弹簧的时长。实际完全停下的时间会稍长。
 * @param bounce 回弹程度。`0.0` 不回弹，越大越明显，负数会更慢地靠近终点。
 * @param visibilityThreshold 离终点多近时视为结束。传 `null` 使用默认精度。
 */
public fun <T> mochiSpring(durationMillis: Int = 500, bounce: Double = 0.0, visibilityThreshold: T? = null): SpringSpec<T> {
    require(durationMillis > 0) { "durationMillis must be positive" }
    val b = bounce.coerceIn(-0.99999, 0.99)
    val d = durationMillis / 1000.0
    val stiffness = (2.0 * PI / d).let { it * it }.toFloat()
    val damping = if (b >= 0) (1.0 - b).toFloat() else (1.0 / (1.0 + b)).toFloat()
    return spring(dampingRatio = damping, stiffness = stiffness, visibilityThreshold = visibilityThreshold)
}

/**
 * 几种常用的弹簧动画，回弹程度从无到明显。`extraBounce` 可以在此基础上增加或减少回弹。
 * 图标和文字替换通常使用 [snappy]。
 */
public object MochiSprings {
    /** 不回弹，平稳停下。适合大面积内容移动。 */
    public fun <T> smooth(durationMillis: Int = 500, extraBounce: Double = 0.0, visibilityThreshold: T? = null): SpringSpec<T> =
        mochiSpring(durationMillis, 0.0 + extraBounce, visibilityThreshold)

    /** 有很轻微的回弹。 */
    public fun <T> crisp(durationMillis: Int = 300, extraBounce: Double = 0.0, visibilityThreshold: T? = null): SpringSpec<T> =
        mochiSpring(durationMillis, 0.1 + extraBounce, visibilityThreshold)

    /** 反应快，带一点回弹。适合按钮和小控件。 */
    public fun <T> snappy(durationMillis: Int = 500, extraBounce: Double = 0.0, visibilityThreshold: T? = null): SpringSpec<T> =
        mochiSpring(durationMillis, 0.15 + extraBounce, visibilityThreshold)

    /** 回弹明显。适合想引起注意的出现动画，不宜大量使用。 */
    public fun <T> bouncy(durationMillis: Int = 500, extraBounce: Double = 0.0, visibilityThreshold: T? = null): SpringSpec<T> =
        mochiSpring(durationMillis, 0.3 + extraBounce, visibilityThreshold)
}
