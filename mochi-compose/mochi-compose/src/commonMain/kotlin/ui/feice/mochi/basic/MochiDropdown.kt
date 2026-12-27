// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.kyant.capsule.ContinuousRoundedRectangle
import kotlinx.collections.immutable.ImmutableList
import ui.feice.mochi.anim.MochiMotion
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.basic.menu.AnchorTracker
import ui.feice.mochi.basic.menu.Overlay
import ui.feice.mochi.basic.menu.rememberMochiEngine
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.GlassSurface
import ui.feice.mochi.effect.glass.MochiGlassContent
import ui.feice.mochi.effect.glass.glassOn
import ui.feice.mochi.effect.glass.overlayBackdropSource
import ui.feice.mochi.effect.glow.mochiGlow
import ui.feice.mochi.gesture.mochiButtonGesture
import ui.feice.mochi.gesture.openOnSecondaryClick
import ui.feice.mochi.shape.LocalMochiPreviewOnly
import ui.feice.mochi.shape.continuityFor
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.shape.mochiKeyboardActivation
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.LocalView
import ui.feice.mochi.utils.MochiHapticProfile
import ui.feice.mochi.utils.rememberMochiHaptics
import ui.feice.mochi.utils.windowOriginOnScreen

/** 内部用的扁平参数表（各个公开参数合起来） */
@Immutable
internal data class MochiStyle(
    val buttonColor: Color,
    val onButtonColor: Color,
    val panelColor: Color,
    val onPanelColor: Color,
    val selectedColor: Color,
    val onSelectedColor: Color,
    val highlightColor: Color,
    val destructiveColor: Color,
    val shadowColor: Color,
    val glowColor: Color,
    val openMode: MochiOpenMode,
    val pressStyle: MochiPressStyle,
    val itemLayout: MochiItemLayout,
    val hapticProfile: MochiHapticProfile,
    val buttonCornerRadius: Dp,
    val panelCornerRadius: Dp,
    val g2Smoothing: Float,
    val fuseRadius: Dp,
    val gap: Dp,
    val gel: Float,
    val squash: Float,
    val rubberMax: Dp,
    val menuWidth: Dp,
    val itemHeight: Dp,
    val panelPadding: Dp,
    val align: MochiAlign,
    val screenMargin: Dp,
    /** 玻璃菜单：按 iOS 27 玻璃菜单排版（[LiquidMenu]） */
    val liquid: Boolean = false,
)

/**
 * 开了玻璃（主题有 [ui.feice.mochi.theme.MochiMaterials.menuGlass]，页面有背景录制）时菜单换成 iOS 27 玻璃菜单的样子：
 * 面板圆角、上下留白、行高照 [LiquidMenu]；[cover] 时按钮直接变形成菜单（iOS 的菜单从按钮长出来）。
 * 宽度是库默认值时换成 iOS 的默认宽度，调用方自己给的宽度不动
 */
internal fun MochiStyle.liquid(cover: Boolean, dark: Boolean, defaultContent: Color): MochiStyle = copy(
    liquid = true,
    // 玻璃上的字照网页的 label 色；调用方自己给了内容色就不动
    onPanelColor = if (onPanelColor == defaultContent) MochiGlassContent.label(dark) else onPanelColor,
    openMode = if (cover) MochiOpenMode.Cover else openMode,
    // iOS 菜单的形变不经过中间形状（morph 的 usingIntermediateShapes 传的 false），面板和来源之间不连融球颈
    fuseRadius = 0.dp,
    panelCornerRadius = LiquidMenu.CornerRadius,
    panelPadding = LiquidMenu.Inset,
    itemHeight = LiquidMenu.ItemHeight,
    menuWidth = if (menuWidth in DefaultMenuWidths) LiquidMenu.Width else menuWidth,
)

/**
 * 玻璃菜单没指定动画（用的主题默认）时使用专门的弹簧，从玻璃按钮组里脱出来的菜单也用这一组。
 * 弹簧不能再放慢，否则手感会拖沓
 */
@Composable
internal fun liquidMotion(liquid: Boolean, motion: MochiMotion): MochiMotion = if (liquid && motion == MochiTheme.motionScheme.menu) {
    MochiMotions.Ios27Menu
} else {
    motion
}

/** 按钮组里的一格按下时图标的不透明度 */
private const val GroupItemPressedAlpha = 0.23f

/** 菜单这会儿是不是玻璃菜单：主题有菜单玻璃，窗口里有页面录制可取样 */
@Composable
internal fun liquidMenu(): Boolean = glassOn(GlassRole.Menu) && overlayBackdropSource() != null

/**
 * 玻璃菜单的排版：圆角、留白、行高、边距和图标大小，数值与 iOS 的玻璃菜单一致。
 * iOS 的行占满菜单宽、高亮块左右缩进 10；这里的列表整体缩进 [Inset]，所以行内的边距都减掉它
 */
internal object LiquidMenu {
    /** menuCornerRadius */
    val CornerRadius = 32.dp

    /** 列表上下留白（sectionInsets 上下 10），也是高亮块左右的缩进（largeItemContentShapeInsets 左右 10，高亮圆角 32 − 10） */
    val Inset = 10.dp

    /** 最小行高 = itemTopToFirstBaseline 27 + itemLastBaselineToBottom 15 */
    val ItemHeight = 42.dp

    /** 文字离行左右边（menuItemInternalPadding 左右 28） */
    val Padding = 28.dp

    /** 有选中项（单选）的菜单左边多留一列给对勾（leadingIndentationWidth） */
    val SelectionIndent = 15.dp

    /** 对勾中心 = 左边距 / 2 + 它（leadingDecorationViewOffset） */
    val CheckOffset = 6.dp

    /** 图标在文字前面：图标框宽（dynamicImageBoxWidth）、框往左挪（leadingImageOffset）、框到文字（minIntraItemSpacing） */
    val ImageBox = 40.dp
    val ImageOffset = (-8).dp
    val ImageGap = 4.dp

    /** defaultMenuWidth */
    val Width = 250.dp
}

internal fun mochiStyle(c: MochiDropdownColors, b: MochiDropdownBehavior, p: MochiDropdownPhysics, menuWidth: Dp) = MochiStyle(
    // 融色引擎要求按钮色不透明：打开时真按钮隐藏、浮层里画克隆，下面还垫着面板的阴影。
    // 半透明的按钮色（灰色 fill）会让阴影从按钮里透出来，像一块突然浮起的半透明遮罩，收起时又随浮层一下消失。
    // 所以半透明色先合成成不透明色（调用方知道底色时应自己合成到底色上，这里兜底合成到面板色上），
    // 真按钮和克隆用同一个不透明色；完全透明（长按预览的来源）不受影响
    buttonColor = opaqueButtonColor(c.buttonColor, c.panelColor),
    onButtonColor = c.buttonContentColor,
    panelColor = c.panelColor,
    onPanelColor = c.panelContentColor,
    selectedColor = c.selectedColor,
    onSelectedColor = c.selectedContentColor,
    highlightColor = c.highlightColor,
    destructiveColor = c.destructiveColor,
    shadowColor = c.shadowColor,
    glowColor = c.glowColor,
    openMode = b.openMode,
    pressStyle = b.pressStyle,
    itemLayout = b.itemLayout,
    hapticProfile = b.hapticProfile,
    buttonCornerRadius = MochiDropdownDefaults.ButtonCornerRadius,
    panelCornerRadius = MochiDropdownDefaults.PanelCornerRadius,
    g2Smoothing = p.g2Smoothing,
    fuseRadius = p.fuseRadius,
    gap = MochiDropdownDefaults.Gap,
    gel = p.gel,
    squash = p.squash,
    rubberMax = p.rubberMax,
    menuWidth = menuWidth,
    itemHeight = MochiDropdownDefaults.ItemHeight,
    panelPadding = MochiDropdownDefaults.PanelPadding,
    align = b.align,
    screenMargin = MochiDropdownDefaults.ScreenMargin,
)

/**
 * 点击后展开菜单的按钮，用来选择一个选项或执行几个相关操作。
 * 只有图标时用 [MochiIconDropdown]，长按内容弹出菜单时用 [MochiContextMenu]。
 *
 * 默认按下就展开，手指不松开可以直接滑到选项上选中。菜单是否打开由调用方保存。
 * 设为长按打开时，也可以用鼠标右键点击按钮打开，按下就展开，不执行 [onClick]。
 *
 * ```kotlin
 * var open by remember { mutableStateOf(false) }
 * var selected by rememberSaveable { mutableIntStateOf(0) }
 * MochiDropdown(
 *     expanded = open,
 *     onExpandedChange = { open = it },
 *     items = options,
 *     onItemClick = { selected = it },
 *     selectedIndex = selected,
 * ) { Text(options[selected].label) }
 * ```
 *
 * @param expanded 菜单是否打开。
 * @param onExpandedChange 需要打开或关闭时调用，把新值写回 [expanded]。
 * @param items 菜单项。
 * @param onItemClick 选中一项时调用，参数是它在 [items] 里的序号。
 * @param selectedIndex 当前选中的序号，对应项会突出显示。`-1` 表示普通操作菜单。
 * @param behavior 打开方式、对齐方式和震动，用 [MochiDropdownDefaults.behavior] 创建。
 * @param physics 弹出和拖动时的变形程度，用 [MochiDropdownDefaults.physics] 创建。
 * @param motion 打开和关闭的动画。
 * @param menuWidth 菜单宽度。
 * @param buttonPadding 按钮内容到边缘的距离。
 * @param buttonMinWidth 按钮最小宽度。
 * @param buttonMinHeight 按钮最小高度。
 * @param buttonCornerRadius 按钮圆角半径。
 * @param onClick 轻点时执行的操作，只在 [behavior] 设为长按打开时有效。例如返回按钮轻点返回，长按或右键点击查看历史。
 * @param buttonContent 按钮里的内容。
 */
@Composable
public fun MochiDropdown(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: ImmutableList<MochiItem>,
    onItemClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selectedIndex: Int = -1,
    colors: MochiDropdownColors = MochiDropdownDefaults.dropdownColors(),
    behavior: MochiDropdownBehavior = MochiDropdownDefaults.behavior(),
    physics: MochiDropdownPhysics = MochiDropdownDefaults.physics(),
    motion: MochiMotion = MochiTheme.motionScheme.menu,
    menuWidth: Dp = MochiDropdownDefaults.MenuWidth,
    buttonPadding: PaddingValues = MochiDropdownDefaults.ButtonPadding,
    buttonMinWidth: Dp = 0.dp,
    buttonMinHeight: Dp = MochiDropdownDefaults.ButtonMinHeight,
    buttonCornerRadius: Dp = MochiDropdownDefaults.ButtonCornerRadius,
    onClick: (() -> Unit)? = null,
    buttonContent: @Composable RowScope.() -> Unit,
) {
    DropdownCore(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        items = items,
        onItemClick = onItemClick,
        enabled = enabled,
        selectedIndex = selectedIndex,
        colors = colors,
        behavior = behavior,
        physics = physics,
        motion = motion,
        menuWidth = menuWidth,
        buttonPadding = buttonPadding,
        buttonMinWidth = buttonMinWidth,
        buttonMinHeight = buttonMinHeight,
        onClick = onClick,
        modifier = modifier,
        buttonCornerRadius = buttonCornerRadius,
        buttonContent = buttonContent,
    )
}

/**
 * 下拉菜单、弹出层按钮（[MochiPopoverButton]）、从按钮弹出的操作确认（[MochiConfirmationDialogBox]）共用的实现：
 * 按钮本身（按压放大、发光、隐藏 / 克隆）、开关动画、按住滑选、融色和融球颈都在这里，所以三者手感完全一致。
 *
 * @param header 选项上面的说明文字（操作确认的标题），手指在它上面不算选项
 * @param content 不为 null = 弹出层：面板里放任意内容，按内容尺寸长出来（没有选项、不滑选）
 * @param panelCornerRadius 面板圆角，null = 菜单默认
 * @param group 按钮是玻璃按钮组里的一格（[MochiBarGroupDropdownItem]）：按下时图标变暗、不放大、不画按压光（组的玻璃自己发光）；
 *   开了玻璃菜单时整个组变形成菜单（276–282 试过水滴式脱出、和组融成一块，实机拖沓，没用）
 */
@Composable
internal fun DropdownCore(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: ImmutableList<MochiItem>,
    onItemClick: (Int) -> Unit,
    enabled: Boolean,
    selectedIndex: Int,
    colors: MochiDropdownColors,
    behavior: MochiDropdownBehavior,
    physics: MochiDropdownPhysics,
    motion: MochiMotion,
    menuWidth: Dp,
    buttonPadding: PaddingValues,
    buttonMinWidth: Dp,
    buttonMinHeight: Dp,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    header: String? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    panelCornerRadius: Dp? = null,
    group: BarGroupHandle? = null,
    onDismissComplete: (() -> Unit)? = null,
    buttonCornerRadius: Dp = MochiDropdownDefaults.ButtonCornerRadius,
    buttonContent: @Composable RowScope.() -> Unit,
) {
    // 弹出层（content）不是选项列表，不换玻璃菜单的排版
    val liquid = content == null && glassOn(GlassRole.Menu) && menuBackdropSource(behavior.trigger) != null
    val dark = MochiTheme.colorScheme.isDark
    val onSurface = MochiTheme.colorScheme.onSurface
    val buttonGroup = LocalMochiButtonGroup.current
    val groupRowHeight = LocalButtonGroupRowHeight.current
    val ambientBarGroup = LocalBarGroup.current
    // 按钮组或栏胶囊里直接放置的下拉项：入口按钮留在原位不隐藏，面板从入口位置分离长出并共用同一套水滴回弹开合
    val keepAnchorInPlace = buttonGroup != null || (group == null && ambientBarGroup != null)
    val style =
        remember(colors, behavior, physics, menuWidth, panelCornerRadius, liquid, dark, onSurface, buttonCornerRadius, keepAnchorInPlace) {
            val effectiveBehavior = if (keepAnchorInPlace) {
                behavior.copy(openMode = MochiOpenMode.Detach, liquidCover = false)
            } else {
                behavior
            }
            mochiStyle(colors, effectiveBehavior, physics, menuWidth).copy(buttonCornerRadius = buttonCornerRadius).let {
                if (panelCornerRadius !=
                    null
                ) {
                    it.copy(panelCornerRadius = panelCornerRadius)
                } else {
                    it
                }
            }.let {
                if (liquid) {
                    it.liquid(
                        cover = !keepAnchorInPlace && (effectiveBehavior.liquidCover || effectiveBehavior.openMode == MochiOpenMode.Cover),
                        dark = dark,
                        defaultContent = onSurface,
                    )
                } else {
                    it
                }
            }
        }
    val menuMotion = liquidMotion(liquid, motion)
    val trigger = behavior.trigger
    val view = LocalView.current
    // 锚点位置平时不进可观察状态（转场里每帧都变），浮层打开期间才跟踪
    val anchor = remember { AnchorTracker() }
    // 开关动画、发光、触感、滑选、返回键都在引擎里：和长按预览、返回历史菜单是同一套
    val engine = rememberMochiEngine(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        items = items,
        onItemClick = onItemClick,
        style = style,
        motion = menuMotion,
        dismissDelayMillis = behavior.dismissDelayMillis,
        anchorSize = { anchor.rect.size },
        onTap = onClick,
        keepAnchorInPlace = keepAnchorInPlace,
    )
    SideEffect { engine.onDismissComplete = onDismissComplete }
    val controller = engine.controller
    val callbacks = engine.callbacks
    val glow = engine.glow
    val press = engine.press
    val currentExpanded by rememberUpdatedState(expanded)
    val currentOnExpandedChange by rememberUpdatedState(onExpandedChange)
    val currentOnClick by rememberUpdatedState(onClick)
    val haptics = rememberMochiHaptics(style.hapticProfile)
    val currentHaptics by rememberUpdatedState(haptics)
    LaunchedEffect(enabled) {
        if (!enabled && currentExpanded) currentOnExpandedChange(false)
    }
    if (group != null) {
        val capturingGroup = expanded || engine.overlayVisible
        if (capturingGroup) {
            DisposableEffect(group) {
                group.capturingCount++
                onDispose { group.capturingCount-- }
            }
        }
    }

    val buttonShape: Shape = remember(style.buttonCornerRadius, style.g2Smoothing) {
        ContinuousRoundedRectangle(style.buttonCornerRadius, continuityFor(style.g2Smoothing))
    }

    // 栏里的按钮（返回按钮的历史菜单等）在有玻璃材质和背景来源时按钮本身画成玻璃；按钮组里的一格由组画
    val buttonGlass = if (group == null) LocalBarControlGlass.current else null
    // 玻璃按钮跟单个玻璃栏按钮一样能拖着形变（朝手指拉伸、挪动）；按下的放大还是按钮自己的 press
    val flex = remember {
        ButtonVisual().apply {
            flex = true
            lift = false
        }
    }
    flex.unit = LocalDensity.current.density
    val barFlex = if (group == null) LocalBarFlex.current else null
    if (barFlex != null) {
        barFlex.visual = if (buttonGlass != null) flex else null
        barFlex.extraScale = { if (engine.overlayReady && !engine.anchorShown) 1f else press.value }
    }
    val flexScope = rememberCoroutineScope()
    val previewOnly = LocalMochiPreviewOnly.current
    // 布局里的真按钮。菜单打开期间隐藏，由浮层里的克隆 + shader 接管
    Box(
        modifier = modifier
            .mochiFocusRing(buttonShape)
            .onGloballyPositioned {
                anchor.update(Rect(it.positionInWindow() + view.windowOriginOnScreen(), it.size.toSize()))
            }
            .then(
                if (enabled && buttonGlass != null) {
                    Modifier.onPlaced { flex.coords = it }.glassFlexGesture(flex, flexScope)
                } else {
                    Modifier
                },
            )
            .then(
                if (enabled && trigger == MochiTrigger.LongPress) {
                    Modifier.openOnSecondaryClick(isExpanded = callbacks.isExpanded, onOpen = { callbacks.open(true) })
                } else {
                    Modifier
                },
            )
            .then(if (enabled) Modifier.mochiButtonGesture(trigger, controller, { anchor.rect.topLeft }, callbacks) else Modifier)
            .mochiKeyboardActivation(enabled = enabled && !previewOnly) {
                val c = currentOnClick
                if (c != null) {
                    currentHaptics.tapOpen()
                    c()
                } else {
                    if (!currentExpanded) currentHaptics.tapOpen()
                    currentOnExpandedChange(!currentExpanded)
                }
            }
            .semantics {
                role = Role.Button
                if (enabled) {
                    onClick {
                        val c = currentOnClick
                        if (c != null) {
                            currentHaptics.tapOpen()
                            c()
                        } else {
                            if (!currentExpanded) currentHaptics.tapOpen()
                            currentOnExpandedChange(!currentExpanded)
                        }
                        true
                    }
                    if (currentOnClick != null) {
                        onLongClick {
                            currentHaptics.longPress()
                            currentOnExpandedChange(true)
                            true
                        }
                    }
                } else {
                    disabled()
                }
            }
            .graphicsLayer {
                // 浮层接手画整个按钮组时，组自己不画，这一格照常录进组的内容里（浮层按组画它）
                // 按钮组里的一格自己从不藏：组藏不藏由浮层管（group.hidden，整组一起），
                // 不然浮层就绪、动画还没开始的那一帧这一格先没了，组里少一个图标
                if (engine.overlayReady && group == null && !engine.anchorShown) {
                    // 按 0.3.0：面板盖住入口（包裹）时浮层就绪后按钮由浮层接手画，原位隐藏；
                    // 面板不盖住入口时（留原位，含浮层按最终几何判定的情况）入口始终自己画
                    alpha = 0f
                    return@graphicsLayer
                }
                alpha = if (!enabled) {
                    0.38f
                } else if (group != null && glow.held) {
                    // 按钮组里的一格按下时不放大、不发光（组的玻璃自己发光），图标变暗（iOS 的高亮）
                    GroupItemPressedAlpha
                } else {
                    1f
                }
                val s = if (group != null) 1f else press.value
                // 菜单打开后按钮由浮层接手时形变不再叠上去；留原位模式下按钮始终由原位节点自己驱动形变
                val stretch = buttonGlass != null && (!engine.overlayReady || engine.anchorShown)
                scaleX = s * (if (stretch) flex.flexX else 1f)
                scaleY = s * (if (stretch) flex.flexY else 1f)
                translationX = if (stretch) flex.shift.x else 0f
                translationY = if (stretch) flex.shift.y else 0f
            }
            // 不用 clip：Android 的 clipPath 不抗锯齿，G2 曲线边缘会有锯齿；直接按形状画（有 AA）
            .drawWithCache {
                val outline = buttonShape.createOutline(size, layoutDirection, this)
                onDrawBehind { if (buttonGlass == null) drawOutline(outline, style.buttonColor) }
            }
            // 长按还没打开前，按钮自己画发光（打开后由浮层的融球 shader 画）；玻璃按钮不画（近似：玻璃的按压光没接这条手势）
            .then(
                Modifier.mochiGlow(glow, buttonShape, origin = { anchor.rect.topLeft })
                    .takeIf { group == null && buttonGlass == null }
                    ?: Modifier,
            )
            .sizeIn(minWidth = buttonMinWidth, minHeight = buttonMinHeight)
            .then(if (groupRowHeight != null) GroupMinHeightElement(groupRowHeight) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (buttonGlass != null) GlassSurface(buttonGlass, null, null, Modifier.matchParentSize())
        val resolvedButtonPad = if (buttonPadding === MochiDropdownDefaults.ButtonPadding) {
            DropdownElasticButtonPadding
        } else {
            Modifier.padding(buttonPadding)
        }
        CompositionLocalProvider(
            LocalContentColor provides style.onButtonColor,
            LocalBarControlGlass provides null,
            LocalMochiButtonGroup provides null,
            LocalButtonGroupRowHeight provides null,
            LocalMochiSingleLineButtonText provides true,
        ) {
            MochiButtonContentRow(
                modifier = resolvedButtonPad,
                horizontalSpacing = 0.dp,
                centerContent = true,
                content = buttonContent,
            )
        }
        // Skiko 的 Popup 会插入一个零尺寸布局。放在按钮内，避免它参与外层 Row 的间距计算。
        val trackAnchor = expanded || engine.overlayVisible
        SideEffect { anchor.tracking = trackAnchor }
        CompositionLocalProvider(
            LocalMochiButtonGroup provides null,
            LocalButtonGroupRowHeight provides null,
        ) {
            engine.Overlay(
                anchorOnScreen = { anchor.observed() },
                trigger = trigger,
                items = items,
                selectedIndex = selectedIndex,
                motion = menuMotion,
                anchorShape = buttonShape,
                anchorPadding = buttonPadding,
                header = header,
                content = content,
                contentPadding = contentPadding,
                group = group,
                // 选择列表（选项菜单，含操作确认）：面板最终不盖住入口时入口留原位；弹出层与提示气泡保持原编排
                keepAnchorWhenApart = content == null && group == null,
                anchorContent = buttonContent,
            )
        }
    }
}

/**
 * 点击后展开菜单的圆形图标按钮，常用于「更多」和「新建」。放在顶栏里时用 [MochiBarIconDropdown]，需要显示文字时用 [MochiDropdown]。
 *
 * @param expanded 菜单是否打开。
 * @param onExpandedChange 需要打开或关闭时调用，把新值写回 [expanded]。
 * @param items 菜单项。
 * @param onItemClick 选中一项时调用，参数是它在 [items] 里的序号。
 * @param selectedIndex 当前选中的序号，对应项会突出显示。`-1` 表示普通操作菜单。
 * @param behavior 打开方式、对齐方式和震动。
 * @param physics 弹出和拖动时的变形程度。
 * @param motion 打开和关闭的动画。
 * @param menuWidth 菜单宽度。
 * @param size 按钮直径。
 * @param onClick 轻点时执行的操作，只在 [behavior] 设为长按打开时有效。此时长按或用鼠标右键点击打开菜单。
 * @param icon 按钮图标，需要自己设置 `contentDescription`。
 */
@Composable
public fun MochiIconDropdown(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: ImmutableList<MochiItem>,
    onItemClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selectedIndex: Int = -1,
    colors: MochiDropdownColors = MochiDropdownDefaults.iconDropdownColors(),
    behavior: MochiDropdownBehavior = MochiDropdownDefaults.iconBehavior(),
    physics: MochiDropdownPhysics = MochiDropdownDefaults.physics(),
    motion: MochiMotion = MochiTheme.motionScheme.menu,
    menuWidth: Dp = MochiDropdownDefaults.IconMenuWidth,
    size: Dp = MochiDropdownDefaults.IconButtonSize,
    onClick: (() -> Unit)? = null,
    icon: @Composable () -> Unit,
) {
    MochiDropdown(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        items = items,
        onItemClick = onItemClick,
        modifier = modifier,
        enabled = enabled,
        selectedIndex = selectedIndex,
        colors = colors,
        behavior = behavior,
        physics = physics,
        motion = motion,
        menuWidth = menuWidth,
        buttonPadding = PaddingValues(0.dp),
        buttonMinWidth = size,
        buttonMinHeight = size,
        onClick = onClick,
    ) { icon() }
}

/** 半透明的按钮色合成到 [under] 上变成不透明色；不透明和完全透明的原样返回 */
internal fun opaqueButtonColor(color: Color, under: Color): Color =
    if (color.alpha > 0f && color.alpha < 1f) color.compositeOver(under.copy(alpha = 1f)) else color

/** 没改过的默认菜单宽度：液态菜单换成自己的宽度 */
private val DefaultMenuWidths = setOf(MochiDropdownDefaults.MenuWidth, MochiDropdownDefaults.IconMenuWidth)
