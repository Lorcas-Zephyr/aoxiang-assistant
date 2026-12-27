// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // Deliberate theme token, alongside LocalMochiMaterials.

package ui.feice.mochi.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import ui.feice.mochi.effect.metaball.MochiMetaballShadow

/**
 * 一种阴影的外观，由大而淡的一层和小而贴近的一层组成。深色背景上阴影不明显，所以浓淡分开设置。
 *
 * @property ambientOffset 大阴影向下偏移的距离。
 * @property ambientBlur 大阴影的模糊程度。
 * @property ambientInset 大阴影向内收缩多少，数值越大，边缘处越淡。
 * @property ambientAlpha 浅色时大阴影的不透明度。
 * @property ambientAlphaDark 深色时大阴影的不透明度。
 * @property keyOffset 小阴影向下偏移的距离。
 * @property keyBlur 小阴影的模糊程度。
 * @property keyAlpha 浅色时小阴影的不透明度。
 * @property keyAlphaDark 深色时小阴影的不透明度。
 */
@Immutable
public data class MochiShadowLevel(
    val ambientOffset: Dp,
    val ambientBlur: Dp,
    val ambientInset: Dp,
    val ambientAlpha: Float,
    val ambientAlphaDark: Float,
    val keyOffset: Dp,
    val keyBlur: Dp,
    val keyAlpha: Float,
    val keyAlphaDark: Float,
) {
    /**
     * 转换成 `drawMochiShadow` 使用的像素数值。
     *
     * @param density 屏幕密度。
     * @param dark 是否为深色。
     * @param visibility 显示程度，范围 `0f` 到 `1f`。
     */
    public fun resolve(density: Density, dark: Boolean, visibility: Float = 1f): MochiMetaballShadow = with(density) {
        MochiMetaballShadow(
            ambientOffset = ambientOffset.toPx(),
            ambientSigma = ambientBlur.toPx().coerceAtLeast(0.5f),
            ambientAlpha = (if (dark) ambientAlphaDark else ambientAlpha) * visibility,
            keyOffset = keyOffset.toPx(),
            keySigma = keyBlur.toPx().coerceAtLeast(0.5f),
            keyAlpha = (if (dark) keyAlphaDark else keyAlpha) * visibility,
            ambientInset = ambientInset.toPx(),
        )
    }
}

/**
 * 计算两种阴影之间的过渡，用于按下或展开时的动画。
 *
 * @param start 进度为 `0f` 时的阴影。
 * @param stop 进度为 `1f` 时的阴影。
 * @param fraction 进度。
 */
public fun lerp(start: MochiShadowLevel, stop: MochiShadowLevel, fraction: Float): MochiShadowLevel {
    val t = fraction.coerceIn(0f, 1f)
    fun f(a: Float, b: Float) = a + (b - a) * t
    return MochiShadowLevel(
        ambientOffset = lerp(start.ambientOffset, stop.ambientOffset, t),
        ambientBlur = lerp(start.ambientBlur, stop.ambientBlur, t),
        ambientInset = lerp(start.ambientInset, stop.ambientInset, t),
        ambientAlpha = f(start.ambientAlpha, stop.ambientAlpha),
        ambientAlphaDark = f(start.ambientAlphaDark, stop.ambientAlphaDark),
        keyOffset = lerp(start.keyOffset, stop.keyOffset, t),
        keyBlur = lerp(start.keyBlur, stop.keyBlur, t),
        keyAlpha = f(start.keyAlpha, stop.keyAlpha),
        keyAlphaDark = f(start.keyAlphaDark, stop.keyAlphaDark),
    )
}

/**
 * 各类浮动元素使用的阴影。需要调整时传给 `MochiTheme` 的 `shadows`，全部关闭用 [MochiShadows.None]。
 * 只有浮在内容上方的元素才有阴影，卡片、列表行和普通按钮没有。
 *
 * @property contact 开关和滑块的圆钮。
 * @property contactPressed 按住时的开关和滑块圆钮。
 * @property low 较低的浮层。
 * @property raised 底栏、悬浮侧栏和悬浮按钮。
 * @property lifted 按住时的底栏和悬浮按钮，以及短提示。
 * @property floating 打开的菜单、对话框、通知和浮动侧边栏。
 * @property rest 菜单刚开始展开时，逐渐过渡到 [floating]。
 */
@Immutable
public data class MochiShadows(
    val contact: MochiShadowLevel = Contact,
    val contactPressed: MochiShadowLevel = ContactPressed,
    val low: MochiShadowLevel = Low,
    val raised: MochiShadowLevel = Raised,
    val lifted: MochiShadowLevel = Lifted,
    val floating: MochiShadowLevel = Floating,
    val rest: MochiShadowLevel = Rest,
) {
    /** 提供关闭全部阴影的主题配置。 */
    public companion object {
        /** 没有阴影：放进 `MochiTheme(shadows = …)` 就是全平的外观 */
        public val None: MochiShadows = MochiShadowLevel(0.dp, 0.dp, 0.dp, 0f, 0f, 0.dp, 0.dp, 0f, 0f).let {
            MochiShadows(it, it, it, it, it, it, it)
        }
    }
}

// 控件拇指静止与按压：统一直乘 MochiTheme.colorScheme.shadow，大而淡、边缘几乎无硬线
private val Contact = MochiShadowLevel(
    ambientOffset = 2.dp,
    ambientBlur = 6.dp,
    ambientInset = 1.dp,
    ambientAlpha = 0.05f,
    ambientAlphaDark = 0.08f,
    keyOffset = 1.dp,
    keyBlur = 2.5.dp,
    keyAlpha = 0.03f,
    keyAlphaDark = 0.045f,
)
private val Low = elevation(0.2f)
private val Raised = elevation(0.35f)
private val Lifted = elevation(0.6f)
private val Rest = elevation(0f)
private val Floating = elevation(1f)

private val ContactPressed = MochiShadowLevel(
    ambientOffset = 4.dp,
    ambientBlur = 10.dp,
    ambientInset = 1.5.dp,
    ambientAlpha = 0.065f,
    ambientAlphaDark = 0.10f,
    keyOffset = 1.5.dp,
    keyBlur = 4.dp,
    keyAlpha = 0.028f,
    keyAlphaDark = 0.045f,
)
private val DefaultShadows = MochiShadows()

/**
 * 浮起程度 0..1 的一档：越高扩散半径越大、内收越多、贴边接触影越淡（iOS 26 宽柔淡影观感），
 * 使顶层菜单与弹窗的视觉浓淡始终不重于底栏外框的 [Raised]。
 */
internal fun elevation(e: Float): MochiShadowLevel {
    fun f(a: Float, b: Float) = a + (b - a) * e
    return MochiShadowLevel(
        ambientOffset = f(4f, 14f).dp,
        ambientBlur = f(12f, 28f).dp,
        ambientInset = f(2f, 8f).dp,
        ambientAlpha = f(0.06f, 0.082f),
        ambientAlphaDark = f(0.115f, 0.155f),
        keyOffset = f(0.5f, 1.5f).dp,
        keyBlur = f(3f, 5f).dp,
        keyAlpha = f(0.022f, 0.016f),
        keyAlphaDark = f(0.042f, 0.034f),
    )
}

internal val LocalMochiShadows = staticCompositionLocalOf { DefaultShadows }
