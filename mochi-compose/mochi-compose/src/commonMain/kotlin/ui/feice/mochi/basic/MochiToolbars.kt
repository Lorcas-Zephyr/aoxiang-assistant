// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.parts.MochiGlyphs
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.GlassSource
import ui.feice.mochi.effect.glass.LocalGlassSources
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.barGlassSource
import ui.feice.mochi.effect.glass.glassOn
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBarBackdrop
import ui.feice.mochi.effect.glass.rememberSolidBackdrop
import ui.feice.mochi.effect.glass.rememberUnderTintBackdrop
import ui.feice.mochi.effect.mask.MochiSmoothGradient
import ui.feice.mochi.navigation.mochiNavOccluder
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiString
import ui.feice.mochi.utils.stringResource

/**
 * 固定在屏幕底部的一排工具按钮，用于操作当前页面，例如编辑器里的分享和删除。按钮通常放在两端，用 `Spacer(Modifier.weight(1f))` 隔开。
 * 只需要一组居中的图标时用 [MochiFloatingToolbar]，多选列表时用 [MochiSelectionToolbar]。
 *
 * 放在 [MochiToolbarScaffold] 的 `toolbar` 里，按钮用 [MochiBarIconButton]、[MochiBarButton] 或 [MochiBarGroup]。
 *
 * @param edgeColor 工具栏背后渐隐的颜色，应与页面底色相同。传 `Color.Transparent` 时不显示。
 * @param windowInsets 需要避开的系统区域，默认避开底部导航栏。
 * @param content 从左到右排列的按钮。
 */
@Composable
public fun MochiBottomToolbar(
    modifier: Modifier = Modifier,
    edgeColor: Color = MochiDefaults.groupedBackground(),
    windowInsets: WindowInsets = WindowInsets.navigationBars,
    content: @Composable RowScope.() -> Unit,
) {
    val controlGlass = glassOn(GlassRole.Control)
    val currentGlassSources = LocalGlassSources.current
    val under = if (controlGlass) currentGlassSources.bar ?: LocalMochiBackdrop.current?.source else null
    val currentEdgeColor by rememberUpdatedState(edgeColor)
    val barSource = if (under != null && edgeColor.alpha > 0f) {
        val tintProvider = remember {
            {
                val c = currentEdgeColor
                val a = c.alpha * BottomToolbarUnderTintScale
                if (a <= 0.001f) Color.Unspecified else c.copy(alpha = a)
            }
        }
        val layer = rememberUnderTintBackdrop(under.layer, tintProvider)
        val face = if (under.face === under.layer) layer else rememberUnderTintBackdrop(under.face, tintProvider)
        remember(layer, face, under.demand) { GlassSource(layer, face, under.demand) }
    } else {
        null
    }
    val providedGlassSources = remember(currentGlassSources, barSource) {
        if (barSource != null) currentGlassSources.copy(bar = barSource) else currentGlassSources
    }
    CompositionLocalProvider(LocalGlassSources provides providedGlassSources) {
        Row(
            modifier
                .fillMaxWidth()
                // 浮在内容上面的栏：从这一页的卡片打开时先盖在变形的容器上再淡掉
                .mochiNavOccluder()
                .drawWithCache {
                    val fadeHeight = size.height * 0.6f
                    val fadeBrush = if (edgeColor.alpha > 0f && fadeHeight > 0f) {
                        MochiSmoothGradient.vertical(edgeColor.copy(alpha = 0f), edgeColor, 0f, fadeHeight)
                    } else {
                        null
                    }
                    onDrawBehind {
                        if (fadeBrush != null) {
                            // 上半段渐隐、下半段实色，S 曲线接头，看不到渐变的起止线
                            drawRect(fadeBrush)
                            drawRect(edgeColor, Offset(0f, fadeHeight), Size(size.width, size.height - fadeHeight))
                        }
                    }
                }
                .windowInsetsPadding(windowInsets)
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

/** 底栏渐变与实色区在栏内控件及模糊采样范围内的等效平均遮盖比例，对齐窗口级背景捕获看到的实际底色 */
private const val BottomToolbarUnderTintScale = 0.85f

/**
 * 键盘弹出时贴在键盘上方的工具栏，用来切换输入框和收起键盘。放在页面底部，键盘收起后自动消失。
 *
 * @param onDone 点击完成按钮时调用，在这里收起键盘。
 * @param onPrevious 跳到上一个输入框。传 `null` 时按钮不可用。
 * @param onNext 跳到下一个输入框。传 `null` 时按钮不可用。
 * @param doneLabel 完成按钮的文字。
 * @param content 中间的附加按钮，例如插入图片。
 */
@Composable
public fun MochiKeyboardToolbar(
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    onPrevious: (() -> Unit)? = null,
    onNext: (() -> Unit)? = null,
    doneLabel: String = stringResource(MochiString.Done),
    content: (@Composable RowScope.() -> Unit)? = null,
) {
    val density = LocalDensity.current
    val ime = WindowInsets.ime
    val imeVisible by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }
    val shownState = animateFloatAsState(if (imeVisible) 1f else 0f, KeyboardToolbarSpring, label = "kbd")
    val active by remember { derivedStateOf { imeVisible || shownState.value > 0.001f } }
    if (!active) return
    val settled by remember { derivedStateOf { shownState.value >= 0.999f } }
    val currentBarSource = barGlassSource()
    val currentSources = LocalGlassSources.current
    val fallbackBg by rememberUpdatedState(MochiDefaults.groupedBackground())
    val fallbackSource: GlassSource? = if (currentBarSource == null && glassOn(GlassRole.Control)) {
        currentSources.page?.source ?: currentSources.window ?: rememberSolidBackdrop { fallbackBg }.source
    } else {
        null
    }
    val providedSources = remember(currentSources, fallbackSource) {
        if (fallbackSource != null) currentSources.copy(bar = fallbackSource) else currentSources
    }
    val bar = MochiButtonDefaults.barColors()
    val done = MochiButtonDefaults.colors(MochiButtonStyle.Filled)
    CompositionLocalProvider(LocalGlassSources provides providedSources) {
        Row(
            modifier
                .fillMaxWidth()
                .imePadding()
                .then(
                    if (settled) {
                        Modifier
                    } else {
                        Modifier.graphicsLayer {
                            val s = shownState.value.coerceIn(0f, 1f)
                            alpha = s
                            translationY = (1f - s) * 16.dp.toPx()
                        }
                    },
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (onPrevious != null || onNext != null) {
                val previousLabel = stringResource(MochiString.PreviousField)
                val nextLabel = stringResource(MochiString.NextField)
                MochiBarGroup(colors = bar) {
                    MochiBarGroupItem(
                        onClick = { onPrevious?.invoke() },
                        enabled = onPrevious != null,
                        modifier = Modifier.semantics { contentDescription = previousLabel },
                    ) { MochiGlyphs.Chevron(bar.content, size = 18.dp, rotation = { -90f }) }
                    MochiBarGroupItem(
                        onClick = { onNext?.invoke() },
                        enabled = onNext != null,
                        modifier = Modifier.semantics { contentDescription = nextLabel },
                    ) { MochiGlyphs.Chevron(bar.content, size = 18.dp, rotation = { 90f }) }
                }
            }
            content?.invoke(this)
            Spacer(Modifier.weight(1f))
            MochiBarButton(doneLabel, onClick = onDone, colors = done)
        }
    }
}

// 紧跟软键盘升降帧的短程临界阻尼跟手弹簧。
private val KeyboardToolbarSpring = spring<Float>(dampingRatio = 1f, stiffness = 900f)

/**
 * 把工具栏浮在页面内容上方。工具栏使用玻璃外观时，这里会提供它背后的内容。
 *
 * ```kotlin
 * MochiToolbarScaffold(
 *     toolbar = {
 *         MochiFloatingToolbar(Modifier.align(Alignment.BottomCenter)) {
 *             MochiBarGroupItem(onClick = { share() }) { ShareIcon() }
 *         }
 *     },
 * ) { PhotoGrid() }
 * ```
 *
 * @param toolbar 浮在上方的内容，用 `Modifier.align` 决定位置。
 * @param background 页面底色。
 * @param content 页面内容，可以滚动。
 */
@Composable
public fun MochiToolbarScaffold(
    toolbar: @Composable BoxScope.() -> Unit,
    modifier: Modifier = Modifier,
    background: Color = MochiDefaults.groupedBackground(),
    content: @Composable () -> Unit,
) {
    val backdrop = rememberMochiBarBackdrop(background)
    Box(modifier.fillMaxSize().background(background)) {
        Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) { content() }
        val sources = LocalGlassSources.current
        val providedSources = remember(sources, backdrop) {
            if (backdrop != null) sources.copy(bar = null) else sources
        }
        CompositionLocalProvider(
            LocalMochiBackdrop provides (backdrop ?: LocalMochiBackdrop.current),
            // 栏里的玻璃取样这份内容，不取外面传进来的栏来源
            LocalGlassSources provides providedSources,
        ) { toolbar() }
    }
}

/**
 * 底部居中的胶囊工具栏，里面放几个图标，适合照片、地图这类内容铺满的页面。
 * 按钮需要分布在两端时用 [MochiBottomToolbar]。放在 [MochiToolbarScaffold] 里使用。
 *
 * @param windowInsets 需要避开的系统区域，默认避开底部导航栏。
 * @param content 工具项，用 [MochiBarGroupItem] 或 [MochiBarGroupDropdownItem]。
 */
@Composable
public fun MochiFloatingToolbar(
    modifier: Modifier = Modifier,
    windowInsets: WindowInsets = WindowInsets.navigationBars,
    content: @Composable RowScope.() -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .mochiNavOccluder()
            .windowInsetsPadding(windowInsets)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        MochiBarGroup(content = content)
    }
}

/**
 * 列表进入多选状态后显示的底部工具栏，中间是已选数量，两侧是操作按钮。放在 [MochiToolbarScaffold] 里使用。
 *
 * @param title 中间的文字，例如「已选择 3 项」。
 * @param edgeColor 工具栏背后渐隐的颜色，应与页面底色相同。
 * @param windowInsets 需要避开的系统区域，默认避开底部导航栏。
 * @param leading 左侧按钮，例如分享。
 * @param trailing 右侧按钮，例如删除。
 */
@Composable
public fun MochiSelectionToolbar(
    title: String?,
    modifier: Modifier = Modifier,
    edgeColor: Color = MochiDefaults.groupedBackground(),
    windowInsets: WindowInsets = WindowInsets.navigationBars,
    leading: (@Composable RowScope.() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    MochiBottomToolbar(modifier, edgeColor = edgeColor, windowInsets = windowInsets) {
        // 两边各占一半剩余宽度，标题始终在正中（两边按钮宽度不同也不偏）
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            leading?.invoke(this)
        }
        val footnote = MochiTheme.textStyles.footnote
        val titleStyle = remember(footnote) { footnote.copy(fontWeight = FontWeight.SemiBold) }
        MochiBlurVisibility(title != null, contentAlignment = Alignment.Center) {
            MochiBlurText(
                title.orEmpty(),
                style = titleStyle,
                color = MochiTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                contentAlignment = Alignment.Center,
            )
        }
        Row(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            trailing?.invoke(this)
        }
    }
}

/**
 * 放在屏幕底部的搜索栏，单手更容易点到，键盘弹出时会跟着上移。放在 [MochiToolbarScaffold] 里使用。
 * 页面内容里的搜索框用 [MochiSearchBar]。
 *
 * @param query 当前输入的文字。
 * @param onQueryChange 文字变化时调用。
 * @param placeholder 没有输入时显示的提示。
 * @param onSearch 按下键盘上的搜索键时调用。
 * @param onCancel 点击取消按钮后调用。
 * @param edgeColor 工具栏背后渐隐的颜色，应与页面底色相同。
 * @param windowInsets 需要避开的系统区域，默认避开导航栏和键盘。
 * @param leading 搜索框左侧的按钮。
 * @param trailing 搜索框右侧的按钮。
 */
@Composable
public fun MochiSearchToolbar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(MochiString.Search),
    onSearch: (String) -> Unit = {},
    onCancel: () -> Unit = {},
    edgeColor: Color = MochiDefaults.groupedBackground(),
    windowInsets: WindowInsets = WindowInsets.navigationBars.union(WindowInsets.ime),
    leading: (@Composable RowScope.() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    MochiBottomToolbar(
        modifier,
        edgeColor = edgeColor,
        windowInsets = windowInsets,
    ) {
        leading?.invoke(this)
        MochiSearchBar(
            query = query,
            onQueryChange = onQueryChange,
            modifier = Modifier.weight(1f),
            placeholder = placeholder,
            onSearch = onSearch,
            onCancel = onCancel,
            // 旁边放了栏按钮（44dp）时搜索胶囊也用 44dp，上下边对齐；只有搜索栏时保持 iOS 的 36dp
            height = if (leading != null || trailing != null) MochiButtonDefaults.BarItemSize else MochiSearchBarDefaults.Height,
        )
        trailing?.invoke(this)
    }
}
