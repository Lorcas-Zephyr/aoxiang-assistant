// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.unit.Dp
import kotlin.math.min
import ui.feice.mochi.effect.shadow.drawMochiShadow
import ui.feice.mochi.navigation.mochiNavOccluder
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lerp

/**
 * 悬浮在滚动内容上方的圆形主按钮，例如新建或录音。滚动页面时它保持不动，一页最多放一个。
 * 按钮不需要悬浮时用 [MochiHeroIconButton]。
 *
 * 放在 [MochiToolbarScaffold] 的 `toolbar` 里，位置和背景会自动处理好。
 *
 * @param onClick 点击时调用。
 * @param size 按钮直径。
 * @param behavior 按压时放大、偏移和高光的程度。
 * @param navId 切换页面时用来识别同一个按钮。通常保持 `null`，只有两页的按钮需要互相变形时才设置。
 * @param contentKey 图标的标识，与 [navId] 一起使用，见 [MochiBarIconButton]。
 * @param content 按钮图标，需要自己设置 `contentDescription`。
 */
@Composable
public fun MochiFloatingActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = MochiButtonDefaults.FloatingActionSize,
    colors: MochiButtonColors = MochiButtonDefaults.colors(MochiButtonStyle.Filled),
    behavior: MochiButtonBehavior = MochiButtonDefaults.heroBehavior(),
    navId: String? = null,
    contentKey: Any? = null,
    content: @Composable () -> Unit,
) {
    val glass = barGlass(colors)
    val flex = remember { BarFlex() }
    val dark = MochiTheme.colorScheme.isDark
    val shadowColor = MochiTheme.colorScheme.shadow
    val shadows = MochiTheme.shadows
    val container = if (enabled) colors.container else colors.disabledContainer
    val shadowModifier = if (glass == null && container.alpha > 0f) {
        Modifier.drawBehind {
            val rect = flex.rect(this.size.toRect())
            val radius = min(rect.width, rect.height) / 2f
            val press = (flex.visual?.pressAmount ?: 0f).coerceIn(0f, 1f)
            val level = lerp(shadows.raised, shadows.lifted, press)
            drawMochiShadow(rect, radius, level.resolve(this, dark), shadowColor)
        }
    } else {
        Modifier
    }
    CompositionLocalProvider(LocalBarControlGlass provides glass, LocalBarFlex provides flex) {
        MochiIconButton(
            onClick = onClick,
            modifier = modifier
                .mochiNavOccluder()
                .barShape(navId, colors, glass)
                .then(shadowModifier),
            enabled = enabled,
            style = MochiButtonStyle.Filled,
            colors = colors,
            cornerRadius = null,
            size = size,
            behavior = behavior,
        ) {
            Box(navItem(navId, contentKey), contentAlignment = Alignment.Center) { content() }
        }
    }
}
