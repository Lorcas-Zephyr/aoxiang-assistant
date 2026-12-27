// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // 栏按钮组内部传递的句柄，不出这个包

package ui.feice.mochi.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlinx.collections.immutable.ImmutableList
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.glass.GlassFill
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.GlassSurface
import ui.feice.mochi.effect.glass.engine.rememberGlassGlowState
import ui.feice.mochi.effect.glass.glassGlowInput
import ui.feice.mochi.effect.glass.rememberGlassFill
import ui.feice.mochi.effect.glow.MochiGlowDefaults
import ui.feice.mochi.effect.glow.mochiPressGlow
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.navigation.mochiNavBarItem
import ui.feice.mochi.navigation.navBarShape
import ui.feice.mochi.shape.LocalMochiPreviewOnly
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.mochiBorder
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.HostView
import ui.feice.mochi.utils.LocalView
import ui.feice.mochi.utils.windowOriginOnScreen

/**
 * 顶栏里的文字按钮，例如「编辑」「完成」。高度与返回按钮、[MochiBarIconButton] 相同，摆在一起会自动对齐。
 * 页面正文里的文字按钮用 [MochiButton]。
 *
 * @param text 按钮文字。
 * @param onClick 点击时调用。
 * @param navId 切换页面时用来识别同一个按钮。两页使用相同的值，按钮会原地变成另一页的样子；`null` 时随页面一起淡出。
 */
@Composable
public fun MochiBarButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: MochiButtonColors = MochiButtonDefaults.barColors(),
    navId: String? = null,
) {
    val glass = barGlass(colors)
    val flex = remember { BarFlex() }
    CompositionLocalProvider(LocalBarControlGlass provides glass, LocalBarFlex provides flex) {
        MochiButton(
            onClick = onClick,
            modifier = modifier.barShape(navId, colors, glass).height(MochiButtonDefaults.BarItemSize),
            enabled = enabled,
            colors = colors,
            contentPadding = MochiButtonDefaults.BarContentPadding,
            minHeight = MochiButtonDefaults.BarItemSize,
        ) {
            val bodyLarge = MochiTheme.textStyles.bodyLarge
            val textStyle = remember(bodyLarge) { bodyLarge.copy(fontWeight = FontWeight.Medium) }
            // 文字换掉（「编辑」→「完成」）时模糊替换
            MochiBlurText(
                text,
                modifier = if (navId != null) Modifier.mochiNavBarItem(navId, contentKey = text) else Modifier,
                style = textStyle,
                maxLines = 1,
                contentAlignment = Alignment.Center,
            )
        }
    }
}

/**
 * 顶栏里的圆形图标按钮。几个相关的图标放进 [MochiBarGroup] 共用一个底，点击后弹出菜单时用 [MochiBarIconDropdown]。
 *
 * @param onClick 点击时调用。
 * @param navId 切换页面时用来识别同一个按钮。两页使用相同的值，按钮会原地变成另一页的样子。
 * @param contentKey 图标的标识。两页的 [navId] 和 [contentKey] 都相同时图标保持不动，否则切换图标。请使用固定的值，不要用页面路由。
 * @param content 按钮图标，需要自己设置 `contentDescription`。
 */
@Composable
public fun MochiBarIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: MochiButtonColors = MochiButtonDefaults.barColors(),
    navId: String? = null,
    contentKey: Any? = null,
    content: @Composable () -> Unit,
) {
    val glass = barGlass(colors)
    val flex = remember { BarFlex() }
    CompositionLocalProvider(LocalBarControlGlass provides glass, LocalBarFlex provides flex) {
        MochiIconButton(
            onClick,
            modifier.barShape(navId, colors, glass),
            enabled,
            colors = colors,
            size = MochiButtonDefaults.BarItemSize,
        ) {
            Box(navItem(navId, contentKey), contentAlignment = Alignment.Center) { content() }
        }
    }
}

/**
 * 把顶栏里两个以上相关的图标放在同一个胶囊里。里面放 [MochiBarGroupItem]，需要弹出菜单的一项用 [MochiBarGroupDropdownItem]。
 * 只有一个图标时用 [MochiBarIconButton] 或 [MochiBarIconDropdown]。
 *
 * ```kotlin
 * MochiBarGroup {
 *     MochiBarGroupItem(onClick = { search() }) { SearchIcon() }
 *     MochiBarGroupItem(onClick = { share() }) { ShareIcon() }
 * }
 * ```
 *
 * @param navId 切换页面时用来识别这个按钮组，让它变成另一页对应的按钮。组内每一项也需要设置自己的 `navId`。
 * @param content 从左到右排列的图标。
 */
@Composable
public fun MochiBarGroup(
    modifier: Modifier = Modifier,
    colors: MochiButtonColors = MochiButtonDefaults.barColors(),
    navId: String? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val glow = rememberMochiGlowState(MochiGlowDefaults.spec(colors.glow))
    val glass = barGlass(colors)
    if (glass != null) {
        GlassBarGroup(glass, colors, navId, modifier, content)
        return
    }
    // 纯色的组也交给组里的下拉菜单：菜单从整个胶囊长出来、和胶囊连着融球颈（不从透明的那一格单独长出来）
    val handle = remember { BarGroupHandle() }
    handle.color = colors.container
    handle.view = LocalView.current
    handle.layer = if (handle.dropdownCount > 0) rememberGraphicsLayer() else null
    val anyEnabled by remember(handle) { derivedStateOf { handle.hasAnyEnabled } }
    CompositionLocalProvider(
        LocalContentColor provides colors.content,
        LocalBarGroup provides handle,
        LocalMochiSingleLineButtonText provides true,
    ) {
        Row(
            modifier
                .barShape(navId, colors, glass = null)
                .onPlaced { handle.coords = it }
                .graphicsLayer { alpha = if (handle.hidden) 0f else 1f }
                .then(if (anyEnabled) Modifier.mochiPressDeform() else Modifier)
                .height(MochiButtonDefaults.BarItemSize)
                .background(colors.container, MochiCapsule)
                .then(if (anyEnabled) Modifier.mochiPressGlow(glow, MochiCapsule) else Modifier)
                // 描边和单个按钮一样跟着按压形变走（colors.outline 透明时不画）
                .mochiBorder(1.dp, colors.outline, MochiCapsule)
                // 只有含下拉菜单且处于展开/接管期时才录一份给浮层接手；无下拉菜单时零 GraphicsLayer、零 drawWithContent 节点
                .then(
                    if (handle.layer != null) {
                        Modifier.drawWithContent {
                            val rec = handle.layer
                            if (rec != null && (handle.capturing || handle.hidden)) {
                                rec.record { this@drawWithContent.drawContent() }
                                if (!handle.hidden) drawLayer(rec)
                            } else {
                                drawContent()
                            }
                        }
                    } else {
                        Modifier
                    },
                )
                .padding(GroupPadding),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/**
 * 顶栏里点击后弹出菜单的圆形图标按钮，常用于「更多」。菜单放在 [MochiBarGroup] 里时用 [MochiBarGroupDropdownItem]。
 *
 * @param expanded 菜单是否打开。
 * @param onExpandedChange 菜单需要打开或关闭时调用，把新值写回 [expanded]。
 * @param items 菜单项。
 * @param onItemClick 选中一项时调用，参数是它在 [items] 里的序号。
 * @param selectedIndex 当前选中的序号，对应项会打勾。`-1` 表示没有选中项。
 * @param navId 切换页面时用来识别同一个按钮，见 [MochiBarIconButton]。
 * @param contentKey 图标的标识，见 [MochiBarIconButton]。
 * @param icon 按钮图标，需要自己设置 `contentDescription`。
 */
@Composable
public fun MochiBarIconDropdown(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: ImmutableList<MochiItem>,
    onItemClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selectedIndex: Int = -1,
    colors: MochiButtonColors = MochiButtonDefaults.barColors(),
    navId: String? = null,
    contentKey: Any? = null,
    icon: @Composable () -> Unit,
) {
    val glass = barGlass(colors)
    val flex = remember { BarFlex() }
    CompositionLocalProvider(LocalBarControlGlass provides glass, LocalBarFlex provides flex) {
        MochiIconDropdown(
            expanded = expanded,
            onExpandedChange = onExpandedChange,
            items = items,
            onItemClick = onItemClick,
            modifier = modifier.barShape(navId, colors, glass),
            enabled = enabled,
            selectedIndex = selectedIndex,
            colors = MochiDropdownDefaults.iconDropdownColors(buttonColor = colors.container, buttonContentColor = colors.content),
            size = MochiButtonDefaults.BarItemSize,
        ) {
            Box(navItem(navId, contentKey), contentAlignment = Alignment.Center) { icon() }
        }
    }
}

/**
 * [MochiBarGroup] 里的一个图标按钮。
 *
 * @param onClick 点击时调用。
 * @param navId 切换页面时用来识别同一个图标。
 * @param contentKey 图标的标识，见 [MochiBarIconButton]。
 * @param width 这一项的点击宽度。
 * @param content 图标，需要自己设置 `contentDescription`。
 */
@Composable
public fun RowScope.MochiBarGroupItem(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    navId: String? = null,
    contentKey: Any? = null,
    width: Dp = GroupItemWidth,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val currentOnClick by rememberUpdatedState(onClick)
    val group = LocalBarGroup.current
    val entry = remember { BarGroupItemEntry() }
    entry.enabled = enabled
    if (group != null) {
        DisposableEffect(group, entry) {
            group.items += entry
            onDispose { group.items -= entry }
        }
    }
    Box(
        modifier
            .size(width, MochiButtonDefaults.BarItemSize)
            .onPlaced { entry.coords = it }
            .then(if (enabled) Modifier else Modifier.graphicsLayer { alpha = MochiDefaults.DisabledAlpha })
            .then(if (LocalMochiPreviewOnly.current) Modifier else Modifier.mochiFocusRing(MochiCapsule))
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled && !LocalMochiPreviewOnly.current,
                role = Role.Button,
                onClick = { currentOnClick() },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(navItem(navId, contentKey), contentAlignment = Alignment.Center) { content() }
    }
}

/** 玻璃版的按钮组：整块胶囊一层玻璃，按下任意一项从手指处亮起光斑 */
@Composable
private fun GlassBarGroup(
    glass: GlassFill,
    colors: MochiButtonColors,
    navId: String?,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val glow = rememberGlassGlowState()
    // 和单个玻璃栏按钮同一套形变（iOS 的 _UIFlexInteraction）：按下放大，拖动时朝手指拉伸、挪动
    val flex = remember { ButtonVisual().apply { flex = true } }
    val handle = remember(flex) {
        BarGroupHandle().apply {
            visual = { r ->
                val c = r.center + flex.shift
                val w = r.width * flex.flexX
                val h = r.height * flex.flexY
                Rect(c.x - w / 2f, c.y - h / 2f, c.x + w / 2f, c.y + h / 2f)
            }
        }
    }
    handle.view = LocalView.current
    handle.layer = if (handle.dropdownCount > 0) rememberGraphicsLayer() else null
    val anyEnabled by remember(handle) { derivedStateOf { handle.hasAnyEnabled } }
    flex.unit = LocalDensity.current.density
    val barFlex = remember(flex) { BarFlex().apply { visual = flex } }
    val scope = rememberCoroutineScope()
    CompositionLocalProvider(
        LocalContentColor provides colors.content,
        LocalBarGroup provides handle,
        LocalBarFlex provides barFlex,
        LocalMochiSingleLineButtonText provides true,
    ) {
        Box(
            modifier
                .barShape(navId, colors, glass = glass)
                .height(MochiButtonDefaults.BarItemSize)
                .onPlaced {
                    flex.coords = it
                    handle.coords = it
                }
                .glassFlexGesture(flex, scope, canStart = { pos -> handle.isEnabledAt(flex.coords, pos) })
                .then(if (anyEnabled) Modifier.glassGlowInput(glow) else Modifier),
        ) {
            GlassSurface(
                glass,
                null,
                glow,
                Modifier.matchParentSize().graphicsLayer {
                    translationX = flex.shift.x
                    translationY = flex.shift.y
                },
                scaleX = { flex.flexX },
                scaleY = { flex.flexY },
                alpha = { if (handle.hidden) 0f else 1f },
            )
            Row(
                Modifier
                    .graphicsLayer { pressTransform(flex) }
                    // 只有含下拉菜单且处于展开/接管期时才录一份给浮层接手；无下拉菜单时零 GraphicsLayer、零 drawWithContent 节点
                    .then(
                        if (handle.layer != null) {
                            Modifier.drawWithContent {
                                val rec = handle.layer
                                if (rec != null && (handle.capturing || handle.hidden)) {
                                    rec.record { this@drawWithContent.drawContent() }
                                    if (!handle.hidden) drawLayer(rec)
                                } else {
                                    drawContent()
                                }
                            }
                        } else {
                            Modifier
                        },
                    )
                    .padding(GroupPadding),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

@Stable
internal class BarGroupItemEntry {
    var coords: LayoutCoordinates? = null
    var enabled by mutableStateOf(true)
}

/**
 * 按钮组交给组里下拉菜单（[MochiBarGroupDropdownItem]）的东西：组在屏幕上的位置、组里内容的录制 [content]。
 * 菜单浮层接手画整个组期间 [hidden] 为 true，组自己不画：玻璃组和菜单融成一块玻璃（见 MenuLens 的 smooth），
 * 纯色组（[color] 是组的底色）由融球从组的胶囊长出面板
 */
@Stable
internal class BarGroupHandle(var color: Color? = null) {
    var layer: GraphicsLayer? = null
    val content: GraphicsLayer get() = checkNotNull(layer) { "BarGroupHandle.content requires an active dropdown layer" }
    var coords: LayoutCoordinates? = null
    var view: HostView? = null
    val rect: Rect
        get() {
            val c = coords?.takeIf { it.isAttached } ?: return Rect.Zero
            val v = view ?: return Rect.Zero
            return Rect(c.positionInWindow() + v.windowOriginOnScreen(), c.size.toSize())
        }
    var overlayVisible by mutableStateOf<(() -> Boolean)?>(null)
    val hidden: Boolean get() = overlayVisible?.invoke() == true
    var dropdownCount by mutableIntStateOf(0)
    var capturingCount by mutableIntStateOf(0)
    val capturing: Boolean get() = capturingCount > 0
    val items = mutableStateListOf<BarGroupItemEntry>()

    val hasAnyEnabled: Boolean
        get() = items.isEmpty() || items.any { it.enabled }

    fun isEnabledAt(groupCoords: LayoutCoordinates?, localPos: Offset): Boolean {
        val gc = groupCoords?.takeIf { it.isAttached } ?: return hasAnyEnabled
        for (i in 0 until items.size) {
            val item = items[i]
            val ic = item.coords?.takeIf { it.isAttached } ?: continue
            if (gc.localBoundingBoxOf(ic, clipBounds = false).contains(localPos)) {
                return item.enabled
            }
        }
        return hasAnyEnabled
    }

    /**
     * 组此刻在屏幕上的样子：布局矩形叠上按下的放大和跟手挪动（玻璃组的 flex）。浮层从这个样子接手，
     * 不从布局矩形接手：不然按住打开时，放大的组和原大小的菜单水滴在交接那一帧叠成两层玻璃、尺寸一跳
     */
    var visual: (Rect) -> Rect = { it }
}

/** 当前所在的按钮组；组外面是 null */
internal val LocalBarGroup = staticCompositionLocalOf<BarGroupHandle?> { null }

/**
 * [MochiBarGroup] 里点击后弹出菜单的一项，常用于「更多」。
 *
 * @param expanded 菜单是否打开。
 * @param onExpandedChange 菜单需要打开或关闭时调用，把新值写回 [expanded]。
 * @param items 菜单项。
 * @param onItemClick 选中一项时调用，参数是它在 [items] 里的序号。
 * @param selectedIndex 当前选中的序号，对应项会打勾。`-1` 表示没有选中项。
 * @param navId 切换页面时用来识别同一个图标。
 * @param contentKey 图标的标识，见 [MochiBarIconButton]。
 * @param width 这一项的点击宽度。
 * @param icon 图标，需要自己设置 `contentDescription`。
 */
@Composable
public fun RowScope.MochiBarGroupDropdownItem(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: ImmutableList<MochiItem>,
    onItemClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selectedIndex: Int = -1,
    navId: String? = null,
    contentKey: Any? = null,
    width: Dp = GroupItemWidth,
    icon: @Composable () -> Unit,
) {
    MochiBarGroupDropdownItem(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        items = items,
        onItemClick = onItemClick,
        onClick = null,
        modifier = modifier,
        enabled = enabled,
        selectedIndex = selectedIndex,
        navId = navId,
        contentKey = contentKey,
        width = width,
        icon = icon,
    )
}

/**
 * [MochiBarGroup] 里点击和长按作用不同的一项。轻点执行 [onClick]，长按打开菜单，例如点一下新建、长按选择新建类型。
 *
 * @param expanded 菜单是否打开。
 * @param onExpandedChange 菜单需要打开或关闭时调用，把新值写回 [expanded]。
 * @param items 菜单项。
 * @param onItemClick 选中一项时调用，参数是它在 [items] 里的序号。
 * @param onClick 轻点时执行的操作，此时长按或用鼠标右键点击打开菜单。传 `null` 时轻点直接打开菜单。
 * @param selectedIndex 当前选中的序号，对应项会打勾。`-1` 表示没有选中项。
 * @param navId 切换页面时用来识别同一个图标。
 * @param contentKey 图标的标识，见 [MochiBarIconButton]。
 * @param width 这一项的点击宽度。
 * @param icon 图标，需要自己设置 `contentDescription`。
 */
@Composable
public fun RowScope.MochiBarGroupDropdownItem(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: ImmutableList<MochiItem>,
    onItemClick: (Int) -> Unit,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selectedIndex: Int = -1,
    navId: String? = null,
    contentKey: Any? = null,
    width: Dp = GroupItemWidth,
    icon: @Composable () -> Unit,
) {
    MochiBarGroupDropdownItem(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        items = items,
        onItemClick = onItemClick,
        onClick = onClick,
        onDismissComplete = null,
        modifier = modifier,
        enabled = enabled,
        selectedIndex = selectedIndex,
        navId = navId,
        contentKey = contentKey,
        width = width,
        icon = icon,
    )
}

/**
 * [MochiBarGroup] 里的菜单项，可以得知菜单何时完全收起。需要等菜单消失后再打开对话框或切换页面时使用。
 *
 * @param expanded 菜单是否打开。
 * @param onExpandedChange 菜单需要打开或关闭时调用，把新值写回 [expanded]。
 * @param items 菜单项。
 * @param onItemClick 选中一项时调用，参数是它在 [items] 里的序号。
 * @param onClick 轻点时执行的操作，此时长按或用鼠标右键点击打开菜单。传 `null` 时轻点直接打开菜单。
 * @param onDismissComplete 收起动画结束后调用。收起途中又重新打开时不会调用。
 * @param selectedIndex 当前选中的序号，对应项会打勾。`-1` 表示没有选中项。
 * @param navId 切换页面时用来识别同一个图标。
 * @param contentKey 图标的标识，见 [MochiBarIconButton]。
 * @param width 这一项的点击宽度。
 * @param icon 图标，需要自己设置 `contentDescription`。
 */
@Composable
public fun RowScope.MochiBarGroupDropdownItem(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: ImmutableList<MochiItem>,
    onItemClick: (Int) -> Unit,
    onClick: (() -> Unit)?,
    onDismissComplete: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selectedIndex: Int = -1,
    navId: String? = null,
    contentKey: Any? = null,
    width: Dp = GroupItemWidth,
    icon: @Composable () -> Unit,
) {
    val group = LocalBarGroup.current
    val entry = remember { BarGroupItemEntry() }
    entry.enabled = enabled
    if (group != null) {
        DisposableEffect(group, entry) {
            group.dropdownCount++
            group.items += entry
            onDispose {
                group.dropdownCount--
                group.items -= entry
            }
        }
    }
    // 这一格自己不画底色（组的胶囊就是底），菜单的按钮色跟着透明；图标色跟组
    val colors = MochiDropdownDefaults.iconDropdownColors().copy(
        buttonColor = Color.Transparent,
        buttonContentColor = LocalContentColor.current,
    )
    DropdownCore(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        items = items,
        onItemClick = onItemClick,
        enabled = enabled,
        selectedIndex = selectedIndex,
        colors = colors,
        behavior = if (onClick == null) {
            MochiDropdownDefaults.iconBehavior()
        } else {
            MochiDropdownBehavior(openMode = MochiOpenMode.Cover, trigger = MochiTrigger.LongPress, align = MochiAlign.Start)
        },
        physics = MochiDropdownDefaults.physics(),
        motion = MochiTheme.motionScheme.menu,
        menuWidth = MochiDropdownDefaults.IconMenuWidth,
        buttonPadding = PaddingValues(0.dp),
        buttonMinWidth = width,
        buttonMinHeight = MochiButtonDefaults.BarItemSize,
        onClick = onClick,
        modifier = modifier.onPlaced { entry.coords = it },
        group = group,
        onDismissComplete = onDismissComplete,
    ) {
        Box(navItem(navId, contentKey), contentAlignment = Alignment.Center) { icon() }
    }
}

/**
 * 栏里的按钮画成玻璃要的材质和背景：主题有 [ui.feice.mochi.theme.MochiMaterials.controlGlass]、栏提供了背景来源（标题脚手架会提供），
 * 默认配色使用栏玻璃，强调色仅给材质染色，透明按钮保留透明背景
 */
@Composable
internal fun barGlass(colors: MochiButtonColors): GlassFill? {
    val fill = rememberGlassFill(GlassRole.Control) ?: return null
    val container = colors.container
    if (container.alpha <= 0f) return null
    if (container == MochiButtonDefaults.barColors().container) return fill
    return rememberGlassFill(fill.material.copy(tint = container, adaptive = false), fill.source)
}

/** [glass]：按钮画成玻璃，侧推转场里共享顶栏也按玻璃画（见 MochiNavBarItem.kt） */
internal fun Modifier.barShape(navId: String?, colors: MochiButtonColors, glass: GlassFill?): Modifier =
    if (navId != null) navBarShape(navId, colors.container, glass = glass) else this

/** 按钮组里每一项的宽度，和单个圆按钮一样大，组里的图标间距和分开的按钮一致 */
private val GroupItemWidth = 44.dp

/** 胶囊两端多留一点，图标离胶囊端点和离上下边差不多远 */
private val GroupPadding = PaddingValues(horizontal = 2.dp)

/** 登记了 navId 的栏按钮内容参与共享顶栏转场，没登记就是普通内容 */
internal fun navItem(navId: String?, contentKey: Any?): Modifier = navId?.let { Modifier.mochiNavBarItem(it, contentKey) } ?: Modifier
