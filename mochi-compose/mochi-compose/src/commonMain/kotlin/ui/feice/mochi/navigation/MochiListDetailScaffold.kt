// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.LocalMochiReflowSpec
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiWidthClass
import ui.feice.mochi.theme.horizontalSafeInsets
import ui.feice.mochi.theme.rememberReflowFraction

/** 列表与详情并排时的默认尺寸。 */
public object MochiListDetailDefaults {
    /** 列表一侧的默认宽度。 */
    public val ListWidth: Dp = 320.dp
}

/**
 * 列表和详情组成的页面：宽屏上左右并排，窄屏上一次只显示一个。适合邮件、设置这类应用在平板上的布局。
 * 选中了哪一项，以及窄屏上的返回，都由调用方处理。
 *
 * @param showDetail 窄屏上是否显示详情。宽屏上两者始终同时显示。
 * @param listPane 列表，需要自己处理滚动。
 * @param listWidth 并排时列表的宽度，最多占一半。
 * @param paneSpacing 并排时两者之间的距离。
 * @param detailPane 详情，需要自己处理滚动。
 */
@Composable
public fun MochiListDetailScaffold(
    showDetail: Boolean,
    listPane: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    listWidth: Dp = MochiListDetailDefaults.ListWidth,
    paneSpacing: Dp = MochiDefaults.SectionSpacing,
    detailPane: @Composable () -> Unit,
) {
    require(listWidth > 0.dp && paneSpacing >= 0.dp)
    val panes = rememberSaveableStateHolder()
    val clip = if (LocalMochiReflowSpec.current != null) Modifier.clipToBounds() else Modifier
    BoxWithConstraints(modifier.fillMaxWidth().windowInsetsPadding(horizontalSafeInsets()).then(clip)) {
        val available = maxWidth
        val split = constraints.hasBoundedWidth && MochiDefaults.widthClass(available) == MochiWidthClass.Expanded
        val gap = if (constraints.hasBoundedWidth) minOf(paneSpacing, available / 3) else 0.dp
        val column = minOf(listWidth, (available - gap) / 2)
        if (LocalMochiReflowSpec.current == null || !constraints.hasBoundedWidth) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (split) gap else 0.dp)) {
                if (split || !showDetail) {
                    Box(if (split) Modifier.width(column) else Modifier.fillMaxWidth(), propagateMinConstraints = true) {
                        panes.SaveableStateProvider("list", listPane)
                    }
                }
                if (split || showDetail) {
                    Box(Modifier.fillMaxWidth(), propagateMinConstraints = true) {
                        panes.SaveableStateProvider("detail", detailPane)
                    }
                }
            }
            return@BoxWithConstraints
        }

        // 表面可以交叠。按终点宽度排版，移出窗口的栏在动画结束后才释放。
        val progress = rememberReflowFraction(split)
        val moving = remember(progress) { derivedStateOf { progress.value > 0f } }
        val showBoth = split || moving.value
        val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
        val distance = column + gap
        val target = if (split) 1f else 0f
        if (showBoth || !showDetail) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .width(if (split || showDetail) column else available)
                    .then(if (!split && showDetail) Modifier.clearAndSetSemantics {} else Modifier)
                    .graphicsLayer {
                        val p = progress.value.coerceIn(0f, 1f)
                        translationX = if (showDetail) direction * (p - 1f) * size.width else 0f
                    },
                propagateMinConstraints = true,
            ) {
                panes.SaveableStateProvider("list", listPane)
            }
        }
        if (showBoth || showDetail) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .width(if (split || !showDetail) available - distance else available)
                    .then(if (!split && !showDetail) Modifier.clearAndSetSemantics {} else Modifier)
                    .graphicsLayer {
                        val p = progress.value.coerceIn(0f, 1f)
                        translationX = direction * if (showDetail) (p - target) * distance.toPx() else (1f - p) * size.width
                    },
                propagateMinConstraints = true,
            ) {
                panes.SaveableStateProvider("detail", detailPane)
            }
        }
    }
}
