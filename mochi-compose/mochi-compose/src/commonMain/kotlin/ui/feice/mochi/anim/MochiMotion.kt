// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.anim

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 菜单打开和关闭时使用的一套动画参数。可以直接用现成的几种，也可以用 [springPreset] 或 [appleSpring] 创建。
 *
 * @property name 名称，用于在设置页里展示。
 * @property openSpatial 打开时位置和大小的动画，允许略微冲过终点再回来。
 * @property closeSpatial 关闭时位置和大小的动画。
 * @property openEffects 打开时内容淡入的动画，不应冲过终点。
 * @property closeEffects 关闭时内容淡出的动画。
 * @property contentAt 展开到多少时内容开始出现，范围 `0f` 到 `1f`。
 * @property stagger 菜单项依次出现的间隔。`0f` 表示同时出现。
 */
@Immutable
public data class MochiMotion(
    val name: String,
    val openSpatial: AnimationSpec<Float>,
    val closeSpatial: AnimationSpec<Float>,
    val openEffects: AnimationSpec<Float>,
    val closeEffects: AnimationSpec<Float>,
    /** 形状展开到多少时内容开始显影（跟进度绑定，不跟计时器） */
    val contentAt: Float = 0.15f,
    /** 菜单项依次出现的错开比例，0 = 一起出现（iOS 是一起） */
    val stagger: Float = 0f,
)

/** 供菜单和弹出层使用的开合动画预设。 */
public object MochiMotions {
    /**
     * 把响应时间换算成 Compose 弹簧动画的 `stiffness`。
     *
     * @param response 响应时间，单位为秒，越小越快。
     */
    public fun stiffnessFor(response: Float): Float = (2f * PI.toFloat() / response).pow(2)

    /**
     * 用响应时间创建弹簧动画，比直接设置 `stiffness` 更容易控制快慢。
     *
     * @param response 响应时间，单位为秒，越小越快。
     * @param damping 回弹程度。`1f` 不回弹，越小回弹越明显。
     */
    public fun responseSpring(response: Float, damping: Float): AnimationSpec<Float> =
        spring(dampingRatio = damping, stiffness = stiffnessFor(response), visibilityThreshold = 0.0005f)

    private fun spr(damping: Float, stiffness: Float): AnimationSpec<Float> =
        spring(dampingRatio = damping, stiffness = stiffness, visibilityThreshold = 0.0005f)

    /**
     * 用弹簧参数创建一套菜单动画。关闭动画会自动调得更快，并且不回弹。
     *
     * @param name 名称，用于在设置页里展示。
     * @param damping 阻尼比。`1f` 不回弹，越小回弹越明显。
     * @param stiffness 刚度。越大动画越快。
     * @param effectsStiffness 内容淡入淡出的刚度。
     * @param stagger 菜单项依次出现的间隔。`0f` 表示同时出现。
     */
    public fun springPreset(
        name: String,
        damping: Float,
        stiffness: Float,
        effectsStiffness: Float = stiffnessFor(0.26f),
        stagger: Float = 0f,
    ): MochiMotion = MochiMotion(
        name = name,
        openSpatial = spr(damping, stiffness),
        closeSpatial = spr(1f, stiffness * 1.6f),
        openEffects = spr(1f, effectsStiffness),
        closeEffects = responseSpring(0.12f, 1f),
        stagger = stagger,
    )

    /**
     * 用时长和回弹程度创建一套菜单动画。习惯 SwiftUI 弹簧写法时用它，更细的调整用 [springPreset]。
     *
     * @param name 名称，用于在设置页里展示。
     * @param duration 弹簧的时长，单位为秒。
     * @param bounce 回弹程度。`0f` 不回弹，越大越明显。
     */
    public fun appleSpring(name: String, duration: Float, bounce: Float): MochiMotion =
        springPreset(name, 1f - bounce, stiffnessFor(duration))

    /** 纯色菜单默认使用的动画，打开时有轻微回弹。 */
    public val Ios26: MochiMotion = MochiMotion(
        name = "iOS 26 菜单（估计）",
        openSpatial = responseSpring(0.40f, 0.80f),
        closeSpatial = responseSpring(0.30f, 1f),
        openEffects = responseSpring(0.26f, 1f),
        closeEffects = responseSpring(0.12f, 1f),
    )

    /** 玻璃菜单默认使用的动画，打开约 0.3 秒，内容比外形稍晚出现。 */
    public val Ios27Menu: MochiMotion = MochiMotion(
        name = "iOS 27 玻璃菜单",
        openSpatial = responseSpring(0.3f, 0.8f),
        closeSpatial = responseSpring(0.3f, 0.9f),
        openEffects = responseSpring(0.3f, 0.8f),
        closeEffects = responseSpring(0.3f, 0.9f),
        contentAt = springProgress(0.3f, 0.8f, 0.03f),
    )

    /** response / dampingRatio 的弹簧（零初速、目标 1，欠阻尼）在 [t] 秒时的进度 */
    private fun springProgress(response: Float, damping: Float, t: Float): Float {
        val w = 2f * PI.toFloat() / response
        val wd = w * sqrt(1f - damping * damping)
        val zw = damping * w
        return 1f - exp(-zw * t) * (cos(wd * t) + zw / wd * sin(wd * t))
    }

    /** 平稳展开，没有回弹。 */
    public val IosSmooth: MochiMotion = appleSpring("iOS smooth", 0.5f, 0f)

    /** 展开时轻微回弹。 */
    public val IosSnappy: MochiMotion = appleSpring("iOS snappy", 0.5f, 0.15f)

    /** 展开时明显回弹。 */
    public val IosBouncy: MochiMotion = appleSpring("iOS bouncy", 0.5f, 0.3f)

    /** Material 3 Expressive 的快速动画。 */
    public val ExpressiveFast: MochiMotion = springPreset("M3E 表现力（快）", 0.6f, 800f, effectsStiffness = 3800f, stagger = 0.05f)

    /** Material 3 Expressive 的默认动画。 */
    public val ExpressiveDefault: MochiMotion = springPreset("M3E 表现力（默认）", 0.8f, 380f, stagger = 0.05f)

    /** Material 3 Expressive 的慢速动画。 */
    public val ExpressiveSlow: MochiMotion = springPreset("M3E 表现力（慢）", 0.8f, 200f, effectsStiffness = 800f, stagger = 0.05f)

    /** Material 3 的标准动画，几乎没有回弹。 */
    public val Standard: MochiMotion = springPreset("M3 标准", 0.9f, 700f, stagger = 0.04f)

    /** 回弹很明显，像果冻一样晃动。 */
    public val Jelly: MochiMotion = springPreset("果冻", 0.45f, 300f)

    /** Material 3 的强调动画，时长固定，展开 500 毫秒，收起 200 毫秒。 */
    public val Emphasized: MochiMotion = MochiMotion(
        name = "M3 Emphasized 缓动",
        openSpatial = tween(500, easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)),
        closeSpatial = tween(200, easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)),
        openEffects = tween(250, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)),
        closeEffects = tween(100),
        contentAt = 0.2f,
        stagger = 0.05f,
    )

    /** 可供选择的内置开合动画，按预设分组排列。 */
    public val all: List<MochiMotion> = listOf(
        Ios26, Ios27Menu, IosSmooth, IosSnappy, IosBouncy,
        ExpressiveFast, ExpressiveDefault, ExpressiveSlow, Standard, Jelly, Emphasized,
    )
}
