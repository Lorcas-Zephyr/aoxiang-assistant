// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.privacy

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

/**
 * 隐私遮罩视觉样式。
 *
 * 所有样式在隐藏态落定后均不向屏幕绘制原内容像素，无法通过截图、拉高对比度、反卷积或无障碍树还原被遮内容。
 */
public enum class MochiPrivacyStyle {
    /** 不断飘动的细小颗粒，显示时从点击处散开。图片会同时变得非常模糊。 */
    Particles,

    /** 模糊的毛玻璃，能看出大致颜色，看不出内容。 */
    Frosted,

    /** 实色块，不显示原内容的任何颜色。 */
    Redacted,
}

/**
 * 应用退入后台或进入系统最近任务概览时的窗口级缩略图保护策略。
 */
public enum class MochiRecentsPolicy {
    /** 自动选择。Android 13 及以上只隐藏最近任务里的缩略图，仍然可以截屏；更早的版本会同时禁止截屏。 */
    Auto,

    /** 只隐藏最近任务里的缩略图，不禁止截屏。Android 13 以下只能依靠切到后台时的遮挡。 */
    RecentsOnly,

    /** 隐藏最近任务里的缩略图，同时禁止截屏和录屏。 */
    SecureWindow,

    /** 不改变系统设置，只在切到后台时遮住界面。 */
    None,
}

/**
 * 隐私遮罩与后台自动打码的默认令牌。
 */
public object MochiPrivacyDefaults {
    /** 默认遮罩圆角半径。 */
    public val CornerRadius: Dp = 8.dp

    /** 遮挡区域的默认形状。 */
    public val Shape: Shape = MochiRoundedRectangle(CornerRadius)

    /**
     * 低分辨率颜色采样的最小单格跨度。
     * 单格尺寸大于常规字号尺度，结合多遍高斯预平滑确保单个字符或笔画特征不会落入独立色格。
     */
    public val MinSampleCellSize: Dp = 14.dp

    /** 低分辨率宏观平滑网格单边最大格数（最高 `16×16`）。 */
    public const val MaxSampleGrid: Int = 16

    /** 大面积或整页遮罩的着色器逻辑粒子数量上限，超出后自动放宽粒子间距，保持稀疏透气。 */
    public const val MaxParticleCount: Int = 1800

    /** 无着色器回退路径（Canvas 批量点绘制）的单节点粒子数量上限。 */
    public const val MaxFallbackParticles: Int = 220

    /** 点云从触点扩散揭开与重新遮盖过渡边缘的柔化羽化宽度。 */
    public val RevealFeather: Dp = 32.dp

    /** [MochiPrivacyStyle.Frosted] 显隐过渡时的峰值光学高斯模糊半径。 */
    public val FrostedBlurRadius: Dp = 24.dp

    /** [MochiPrivacyStyle.Redacted] 单侧擦除与遮回过渡边缘的羽化宽度。 */
    public val RedactedWipeFeather: Dp = 14.dp

    /** 实色遮挡块的默认颜色，会根据深浅色调整。 */
    @Composable
    @ReadOnlyComposable
    public fun redactedColor(): Color {
        val cs = MochiTheme.colorScheme
        val tint = cs.secondaryContainer.copy(alpha = if (cs.isDark) 0.42f else 0.55f)
        return tint.compositeOver(cs.surfaceContainerHighest)
    }
}
