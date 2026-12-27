// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiGraphicsLevel
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.legacyFrostedGlass

/**
 * 库里画玻璃的地方按角色分，组件只问「我这个角色画不画玻璃、取样哪份背景」，不自己读 [MochiMaterials] 的字段。
 * 主题的材质只决定浮在内容上的这些角色；正文里的按钮画不画玻璃由按钮样式决定（见 MochiButtonStyle），不在这里。
 */
internal enum class GlassRole {
    /** 浮在内容上的栏（标签栏） */
    Bar,

    /** 栏里的按钮、搜索框，以及显式写了玻璃样式的正文按钮 */
    Control,

    /** 下拉菜单、上下文菜单、气泡 */
    Menu,

    /** 警告框、操作确认框 */
    Alert,

    /** 面板 */
    Sheet,
}

/**
 * 某个角色用的玻璃材质，按 [MochiMaterials] 的回退顺序取；null = 画纯色。
 * 菜单、警告框、面板这类大块玻璃不按背后亮度翻明暗（关掉 [MochiGlass.adaptive]），跟主题走：
 * 里面是成段的文字和应用自己的内容，翻成另一种明暗后应用的配色就对不上了。自适应留给栏和控件这些小块玻璃
 */
internal fun MochiMaterials.glassFor(role: GlassRole): MochiGlass? = when (role) {
    GlassRole.Bar -> bar
    GlassRole.Control -> controlGlass
    GlassRole.Menu -> menuGlass?.fixedTone()
    GlassRole.Alert -> alertGlass?.fixedTone()
    GlassRole.Sheet -> sheetGlass?.fixedTone()
}

private fun MochiGlass.fixedTone(): MochiGlass = if (adaptive) copy(adaptive = false) else this

private fun MochiMaterials.rawGlassFor(role: GlassRole): MochiGlass? = when (role) {
    GlassRole.Bar -> bar
    GlassRole.Control -> controlGlass
    GlassRole.Menu -> menuGlass
    GlassRole.Alert -> alertGlass
    GlassRole.Sheet -> sheetGlass
}

private val GlassRole.fixesTone: Boolean
    get() = when (this) {
        GlassRole.Bar, GlassRole.Control -> false
        GlassRole.Menu, GlassRole.Alert, GlassRole.Sheet -> true
    }

/** 当前主题与图形档位下这个角色画不画玻璃（Mid 档关闭着色器时统一回落纯色） */
@Composable
internal fun glassOn(role: GlassRole): Boolean =
    MochiGraphics.level >= MochiGraphicsLevel.High && MochiTheme.materials.rawGlassFor(role) != null

/**
 * 这个角色的玻璃：材质跟主题，背景默认取这个角色该取样的那份
 * （栏里的控件取样栏下面实际看到的样子，菜单、警告框、面板取样打开它时底下的内容）；没有材质、没有背景或图形档位关闭着色器时是 null，画纯色
 */
@Composable
internal fun rememberGlassFill(role: GlassRole, source: GlassSource? = defaultSource(role)): GlassFill? {
    if (MochiGraphics.level < MochiGraphicsLevel.High) return null
    val raw = MochiTheme.materials.rawGlassFor(role)
    val fixed = role.fixesTone || legacyFrostedGlass
    val resolved = remember(raw, fixed) { if (fixed) raw?.fixedTone() else raw }
    return rememberGlassFill(resolved, source)
}

/** 兼容旧调用：图形档位关闭着色器（Mid）时返回 null，让调用方干净回落到纯色 */
@Composable
internal fun MochiGlass?.resolved(): MochiGlass? {
    if (MochiGraphics.level < MochiGraphicsLevel.High) return null
    return if (legacyFrostedGlass) remember(this) { this?.fixedTone() } else this
}

@Composable
private fun defaultSource(role: GlassRole): GlassSource? = when (role) {
    GlassRole.Bar, GlassRole.Control -> barGlassSource()
    GlassRole.Menu, GlassRole.Alert, GlassRole.Sheet -> LocalGlassSources.current.overlay
}
