// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ui.feice.mochi.utils.supportsBlur

/** 图形效果的档位，默认为 [High]。 */
public enum class MochiGraphicsLevel {
    /** 保留模糊和阴影，玻璃改为纯色，更省电。 */
    Mid,

    /** 使用设备支持的全部效果。Android 10 到 12 的玻璃默认显示为毛玻璃。 */
    High,

    /** 在 [High] 的基础上加强模糊，Android 上还会使用屏幕的最高刷新率，更耗电。 */
    Extra,
}

/** 控制整个应用的图形效果，修改后立即生效。可以在设置页提供给用户选择，需要由应用保存。 */
public object MochiGraphics {
    /** Android 10 到 12 是否使用 OpenGL ES 3 绘制玻璃和着色器效果。关闭后使用系统自带的简单效果。 */
    public var glslEnabled: Boolean by mutableStateOf(true)

    /** 在较新的系统上也使用 OpenGL ES 3 绘制，只用于对比和排查显示问题。需要同时开启 [glslEnabled]。 */
    public var forceGlsl: Boolean by mutableStateOf(false)

    /**
     * Android 10 到 12 的玻璃是否显示折射，默认关闭，显示毛玻璃。
     * 开启后更耗电，需要 [glslEnabled]，以及 [MochiGraphicsLevel.High] 或更高的档位。
     */
    public var legacyFullLiquidGlass: Boolean by mutableStateOf(false)

    /** 当前的图形效果档位。 */
    public var level: MochiGraphicsLevel by mutableStateOf(MochiGraphicsLevel.High)

    /** 当前设备是否支持模糊，需要 Android 10 或以上。 */
    public val blur: Boolean
        get() = supportsBlur

    /** 当前是否显示玻璃等需要着色器的效果，由 [level] 和设备共同决定。 */
    public val shaders: Boolean
        get() = level >= MochiGraphicsLevel.High && graphicsSupportsShaders

    /** 当前设备是否支持任意形状的柔和阴影。为 `false` 时使用近似效果。 */
    public val softShadows: Boolean
        get() = supportsSoftShadows

    /** 模糊半径的倍数，[MochiGraphicsLevel.Extra] 会加强模糊。 */
    public val blurScale: Float
        get() = if (level == MochiGraphicsLevel.Extra) 1.5f else 1f

    /** 是否支持主题切换的展开动画。 */
    public val reveal: Boolean
        get() = true

    /** 主题切换时，展开的边缘是否柔和。 */
    public val softReveal: Boolean
        get() = level >= MochiGraphicsLevel.High
}
