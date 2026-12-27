// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.symbol

import androidx.compose.runtime.Immutable

/**
 * 图标的动画效果，用 [mochiSymbolEffect] 加到图标上。
 *
 * - [MochiDiscreteSymbolEffect] 播放一次，用来回应操作，例如收藏后弹一下。
 * - [MochiIndefiniteSymbolEffect] 持续播放，用来表示正在进行，例如录音或同步。
 *
 * 不要把持续播放的效果用作装饰。系统减弱动态效果时，只保留轻微的透明度变化或直接到达目标大小。
 */
public sealed interface MochiSymbolEffect {
    /**
     * 弹一下，适合确认一次操作。
     *
     * @property direction 向上时先压缩再放大，向下时只压缩再恢复。
     */
    @Immutable
    public data class Bounce(val direction: MochiSymbolBounceDirection = MochiSymbolBounceDirection.Up) : MochiDiscreteSymbolEffect

    /**
     * 晃动几下，适合提醒用户注意，例如来了新通知。
     *
     * @property direction 晃动的方向。摆动铃铛这类图标时，把 `transformOrigin` 设在顶部。
     */
    @Immutable
    public data class Wiggle(val direction: MochiSymbolWiggleDirection = MochiSymbolWiggleDirection.Clockwise) : MochiDiscreteSymbolEffect

    /**
     * 旋转。播放一次时转一整圈，持续播放时一直转动，适合表示同步或刷新。
     *
     * @property direction 旋转方向。
     */
    @Immutable
    public data class Rotate(val direction: MochiSymbolRotateDirection = MochiSymbolRotateDirection.Clockwise) :
        MochiDiscreteSymbolEffect,
        MochiIndefiniteSymbolEffect

    /**
     * 放大或缩小。持续播放时保持在变化后的大小，播放一次时会恢复。
     *
     * @property direction 放大还是缩小。
     */
    @Immutable
    public data class Scale(val direction: MochiSymbolScaleDirection = MochiSymbolScaleDirection.Up) :
        MochiDiscreteSymbolEffect,
        MochiIndefiniteSymbolEffect

    /** 透明度降低后恢复，适合表示正在等待或处理。 */
    public data object Pulse : MochiDiscreteSymbolEffect, MochiIndefiniteSymbolEffect

    /**
     * 缓慢放大再缩小，适合表示正在录音等持续状态。
     *
     * @property pulse 透明度是否也一起变化。
     */
    @Immutable
    public data class Breathe(val pulse: Boolean = false) :
        MochiDiscreteSymbolEffect,
        MochiIndefiniteSymbolEffect
}

/** 可以播放一次的图标动画，在 `trigger` 变化时播放。 */
public sealed interface MochiDiscreteSymbolEffect : MochiSymbolEffect

/** 可以持续播放的图标动画，在 `isActive` 为 `true` 期间播放。 */
public sealed interface MochiIndefiniteSymbolEffect : MochiSymbolEffect

/** [MochiSymbolEffect.Bounce] 的方向。 */
public enum class MochiSymbolBounceDirection {
    /** 先压缩，再放大并略微上移。 */
    Up,

    /** 先缩小，再恢复。 */
    Down,
}

/** [MochiSymbolEffect.Wiggle] 的方向。 */
public enum class MochiSymbolWiggleDirection {
    /** 先向左移动。 */
    Left,

    /** 先向右移动。 */
    Right,

    /** 先向阅读方向移动，中文为向右。 */
    Forward,

    /** 先向阅读方向的反方向移动，中文为向左。 */
    Backward,

    /** 先向上移动。 */
    Up,

    /** 先向下移动。 */
    Down,

    /** 先顺时针摆动。 */
    Clockwise,

    /** 先逆时针摆动。 */
    CounterClockwise,
}

/** [MochiSymbolEffect.Rotate] 的方向。 */
public enum class MochiSymbolRotateDirection {
    /** 顺时针 */
    Clockwise,

    /** 逆时针 */
    CounterClockwise,
}

/** 缩放方向：[MochiSymbolEffect.Scale] 的放大 / 缩小，也是 [MochiSymbol] 出现、消失时从哪个大小来、到哪个大小去。 */
public enum class MochiSymbolScaleDirection {
    /** 放大。出现时从小变大，消失时继续放大。 */
    Up,

    /** 缩小。出现时从大变小，消失时继续缩小。 */
    Down,
}

/**
 * 符号效果的播放选项。
 *
 * @param repeatCount 离散效果一次触发连播几遍（至少 1）；状态效果忽略
 * @param speed 速度倍率：2 = 两倍速；时长按它缩短，幅度不变
 */
@Immutable
public data class MochiSymbolEffectOptions(val repeatCount: Int = 1, val speed: Float = 1f) {
    /** 提供按原速播放一次的图标动效配置。 */
    public companion object {
        /** 播放一次，正常速度。 */
        public val Default: MochiSymbolEffectOptions = MochiSymbolEffectOptions()
    }
}

/** 图标动画的默认时长和幅度。移动距离按图标大小计算。 */
public object MochiSymbolEffectDefaults {
    /** bounce.up：先压到的大小（约 80ms 压到） */
    public const val BounceUpSquash: Float = 0.88f

    /** 向上弹时最大放大到多少。 */
    public const val BounceUpPeak: Float = 1.1f

    /** bounce.up：弹起时上抬的距离 = 超出 1 的部分 × 这个比例 × 高度 */
    public const val BounceLift: Float = 0.5f

    /** bounce.down：往下压到的大小（约 75ms 压到，再按 response 0.34s、阻尼比 0.55 弹回，同 MochiMotionTokens.Bounce） */
    public const val BounceDownDepth: Float = 0.8f

    /** bounce.down：压下时下沉的距离 = 缩小的部分 × 这个比例 × 高度 */
    public const val BounceSink: Float = 0.25f

    /** wiggle：一次晃动的总时长（毫秒），两个来回、逐渐衰减 */
    public const val WiggleDurationMillis: Int = 700

    /** wiggle：平移方向第一下的最大位移（内容宽 / 高的比例） */
    public const val WiggleOffset: Float = 0.12f

    /** wiggle：顺 / 逆时针第一下的最大角度（度） */
    public const val WiggleAngle: Float = 15f

    /** 旋转一圈的快慢，单位为毫秒，越小越快。 */
    public const val RotateResponseMillis: Int = 700

    /** rotate（状态）：匀速转一圈的时长（毫秒） */
    public const val RotatePeriodMillis: Int = 1000

    /** scale.up 的目标大小 */
    public const val ScaleUp: Float = 1.2f

    /** scale.down 的目标大小 */
    public const val ScaleDown: Float = 0.8f

    /** pulse：最暗时的透明度 */
    public const val PulseMinAlpha: Float = 0.35f

    /** pulse：一次起伏的时长（毫秒） */
    public const val PulsePeriodMillis: Int = 1000

    /** breathe：最大时的大小 */
    public const val BreatheScale: Float = 1.08f

    /** breathe.pulse：最暗时的透明度 */
    public const val BreatheMinAlpha: Float = 0.55f

    /** breathe：一次起伏的时长（毫秒） */
    public const val BreathePeriodMillis: Int = 1600

    /** 系统减弱动态效果时，透明度最多降低多少。 */
    public const val ReducedDip: Float = 0.45f

    /** 减弱动态效果时那次透明度起伏的时长（毫秒） */
    public const val ReducedDipMillis: Int = 300
}
