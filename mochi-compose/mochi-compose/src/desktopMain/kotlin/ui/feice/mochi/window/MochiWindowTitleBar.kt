// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // 桌面窗口脚手架向同模块的 InWindowOverlay 传递窗口背景与模态顶层红绿灯通道

package ui.feice.mochi.window

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.sqrt
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.glass.GlassSource
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.WindowBackdropDemand
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.mochiWindowBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.navigation.LocalMochiWindowHandlesBack
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.LocalDesktopTitleBarInsetPx
import ui.feice.mochi.utils.ProvideWindowTopInset

/**
 * 桌面窗口右上角系统控制按钮的视觉样式。
 */
public enum class MochiWindowControlsStyle {
    /** 红、黄、绿三个圆点，悬停时显示符号。 */
    TrafficLights,

    /** Windows 风格的最小化、最大化和关闭按钮。 */
    Windows,
}

/**
 * 红绿灯三颗圆点的左右排列顺序。
 */
public enum class MochiWindowTrafficLightOrder {
    /** 放在右上角，从左到右为最大化、最小化、关闭，关闭按钮最靠边。 */
    RightAligned,

    /** 与 macOS 相同，从左到右为关闭、最小化、最大化。 */
    MacOs,
}

/** 红绿灯窗口按钮的颜色。 */
@Immutable
public class MochiWindowTrafficLightColors(
    /** 关闭按钮的颜色。 */
    public val close: Color,
    /** 最小化按钮的颜色。 */
    public val minimize: Color,
    /** 最大化按钮的颜色。 */
    public val maximize: Color,
    /** 窗口不是当前窗口时的颜色。 */
    public val inactive: Color,
    /** 悬停时按钮里符号的颜色。 */
    public val symbol: Color,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MochiWindowTrafficLightColors) return false
        return close == other.close &&
            minimize == other.minimize &&
            maximize == other.maximize &&
            inactive == other.inactive &&
            symbol == other.symbol
    }

    override fun hashCode(): Int {
        var result = close.hashCode()
        result = 31 * result + minimize.hashCode()
        result = 31 * result + maximize.hashCode()
        result = 31 * result + inactive.hashCode()
        result = 31 * result + symbol.hashCode()
        return result
    }
}

/** 窗口按钮的读屏名称和悬停说明。 */
@Immutable
public class MochiWindowControlLabels(
    /** 返回。 */
    public val back: String = "返回",
    /** 关闭窗口。 */
    public val close: String = "关闭",
    /** 最小化窗口。 */
    public val minimize: String = "最小化",
    /** 最大化窗口。 */
    public val maximize: String = "最大化",
    /** 从最大化恢复。 */
    public val restore: String = "还原",
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MochiWindowControlLabels) return false
        return back == other.back &&
            close == other.close &&
            minimize == other.minimize &&
            maximize == other.maximize &&
            restore == other.restore
    }

    override fun hashCode(): Int {
        var result = back.hashCode()
        result = 31 * result + close.hashCode()
        result = 31 * result + minimize.hashCode()
        result = 31 * result + maximize.hashCode()
        result = 31 * result + restore.hashCode()
        return result
    }
}

/**
 * [MochiWindowTitleBar] 的默认尺寸与配色。
 */
public object MochiWindowTitleBarDefaults {
    /** 紧凑一体式桌面标题栏高度。 */
    public val Height: Dp = 38.dp

    /** macOS 标准红绿灯圆点直径。 */
    public val TrafficLightSize: Dp = 12.dp

    /** macOS 标准红绿灯圆点视觉间距（中心距 20dp）。 */
    public val TrafficLightSpacing: Dp = 8.dp

    /** 标准的红、黄、绿三色。 */
    @Composable
    public fun standardTrafficLightColors(): MochiWindowTrafficLightColors {
        val cs = MochiTheme.colorScheme
        val inactive = cs.outlineVariant.copy(alpha = if (cs.isDark) 0.42f else 0.62f)
        return remember(cs.isDark, inactive) {
            MochiWindowTrafficLightColors(
                close = Color(0xFFFF5F57),
                minimize = Color(0xFFFEBC2E),
                maximize = Color(0xFF28C840),
                inactive = inactive,
                symbol = Color(0xFF2B1816).copy(alpha = 0.78f),
            )
        }
    }

    /** 与当前主题色搭配的三种颜色。 */
    @Composable
    public fun monetTrafficLightColors(): MochiWindowTrafficLightColors {
        val cs = MochiTheme.colorScheme
        return remember(cs.primary, cs.tertiary, cs.error, cs.outlineVariant, cs.isDark) {
            val baseRed = if (cs.isDark) Color(0xFFF46E66) else Color(0xFFEC5B53)
            val baseAmber = if (cs.isDark) Color(0xFFF5BE47) else Color(0xFFE7A92A)
            val baseGreen = if (cs.isDark) Color(0xFF42C772) else Color(0xFF2FB461)

            val close = lerp(lerp(baseRed, cs.error, 0.42f), cs.primary, 0.12f)
            val rawMinimize = lerp(baseAmber, cs.tertiary, 0.32f)
            val minimize = if (rgbDistance(rawMinimize, close) < 0.22f) lerp(baseAmber, cs.tertiary, 0.16f) else rawMinimize
            val rawMaximize = lerp(baseGreen, cs.primary, 0.38f)
            val maximize = if (rgbDistance(rawMaximize, close) < 0.24f || rgbDistance(rawMaximize, minimize) < 0.20f) {
                lerp(baseGreen, cs.primary, 0.18f)
            } else {
                rawMaximize
            }
            val inactive = cs.outlineVariant.copy(alpha = if (cs.isDark) 0.42f else 0.62f)
            MochiWindowTrafficLightColors(
                close = close,
                minimize = minimize,
                maximize = maximize,
                inactive = inactive,
                symbol = Color(0xFF1E1E22).copy(alpha = 0.78f),
            )
        }
    }

    /** 根据当前主题选择颜色：默认主题使用与主题色搭配的颜色，iOS 和 Nothing 主题使用红、黄、绿。 */
    @Composable
    public fun trafficLightColors(): MochiWindowTrafficLightColors = if (LocalMochiControlPalette.current != null) {
        standardTrafficLightColors()
    } else {
        monetTrafficLightColors()
    }
}

private fun rgbDistance(a: Color, b: Color): Float {
    val dr = a.red - b.red
    val dg = a.green - b.green
    val db = a.blue - b.blue
    return sqrt(dr * dr + dg * dg + db * db)
}

internal val LocalDesktopWindowGlassSource = staticCompositionLocalOf<GlassSource?> { null }
internal val LocalDesktopModalWindowControls = staticCompositionLocalOf<(@Composable () -> Unit)?> { null }

/**
 * 记录标题栏的位置和里面按钮的位置，用来判断按下时是点击按钮还是拖动窗口。位置单位为像素。
 * 使用 [MochiDesktopWindow] 时已经接好，自定义按钮只需加上 [mochiWindowInteractiveRegion]。
 */
public class MochiWindowHitRegions {
    private val extraInteractiveRegions = ConcurrentHashMap<Any, Rect>()

    /** 标题栏的位置。 */
    @Volatile
    public var dragBarBoundsPx: Rect = Rect.Zero
        internal set

    /** 左侧按钮的位置。 */
    @Volatile
    public var leftInteractiveBoundsPx: Rect = Rect.Zero
        internal set

    /** 右侧按钮的位置。 */
    @Volatile
    public var rightInteractiveBoundsPx: Rect = Rect.Zero
        internal set

    /** 更新标题栏的位置。 */
    public fun updateDragBarBounds(boundsPx: Rect) {
        dragBarBoundsPx = boundsPx
    }

    /** 更新右侧窗口按钮的位置。 */
    public fun updateRightControlsBounds(boundsPx: Rect) {
        rightInteractiveBoundsPx = boundsPx
    }

    /**
     * 添加或更新一个按钮的位置。
     *
     * @param key 按钮的标识。
     * @param boundsPx 按钮在窗口里的位置。
     */
    public fun setInteractiveRegion(key: Any, boundsPx: Rect) {
        if (boundsPx.isEmpty) {
            extraInteractiveRegions.remove(key)
        } else {
            extraInteractiveRegions[key] = boundsPx
        }
    }

    /** 移除一个按钮的位置。 */
    public fun removeInteractiveRegion(key: Any) {
        extraInteractiveRegions.remove(key)
    }

    /** 这个位置是否在按钮上。 */
    public fun isInteractiveArea(xPx: Float, yPx: Float): Boolean {
        val left = leftInteractiveBoundsPx
        if (!left.isEmpty && xPx >= left.left && xPx <= left.right && yPx >= left.top && yPx <= left.bottom) return true
        val right = rightInteractiveBoundsPx
        if (!right.isEmpty && xPx >= right.left && xPx <= right.right && yPx >= right.top && yPx <= right.bottom) return true
        for (rect in extraInteractiveRegions.values) {
            if (!rect.isEmpty && xPx >= rect.left && xPx <= rect.right && yPx >= rect.top && yPx <= rect.bottom) return true
        }
        return false
    }

    /** 这个位置是否可以拖动窗口。 */
    public fun isCaptionArea(xPx: Float, yPx: Float): Boolean {
        val bar = dragBarBoundsPx
        if (bar.isEmpty || xPx < bar.left || xPx > bar.right || yPx < bar.top || yPx > bar.bottom) return false
        return !isInteractiveArea(xPx, yPx)
    }
}

/**
 * 加在顶栏里的自定义按钮上，避免点击时变成拖动窗口。
 *
 * @param hitRegions 当前窗口的 [MochiDesktopWindowScope.hitRegions]。传 `null` 时没有作用。
 * @param enabled 是否启用。
 */
@Composable
public fun Modifier.mochiWindowInteractiveRegion(hitRegions: MochiWindowHitRegions?, enabled: Boolean = true): Modifier {
    if (hitRegions == null) return this
    val token = remember { Any() }
    DisposableEffect(hitRegions, token, enabled) {
        if (!enabled) {
            hitRegions.removeInteractiveRegion(token)
        }
        onDispose {
            hitRegions.removeInteractiveRegion(token)
        }
    }
    if (!enabled) return this
    return onGloballyPositioned { coords ->
        if (coords.isAttached && coords.size.width > 0 && coords.size.height > 0) {
            val p = coords.positionInWindow()
            hitRegions.setInteractiveRegion(token, Rect(p.x, p.y, p.x + coords.size.width, p.y + coords.size.height))
        } else {
            hitRegions.removeInteractiveRegion(token)
        }
    }
}

/**
 * 可以完全自定义右侧内容的标题栏，需要自己提供窗口按钮。一般使用带窗口按钮的重载。
 *
 * @param title 标题。
 * @param dragModifier 让顶栏空白处可以拖动窗口的修饰符，通常由 [MochiDesktopWindow] 提供。
 * @param icon 标题前的图标。
 * @param actions 右侧的内容。
 */
@Composable
public fun MochiWindowTitleBar(
    title: String,
    modifier: Modifier = Modifier,
    dragModifier: Modifier = Modifier,
    icon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit,
) {
    val background = MochiDefaults.groupedBackground()
    val backdrop = rememberMochiBackdrop(background)
    Box(modifier.height(56.dp)) {
        Box(Modifier.matchParentSize().mochiBackdropSource(backdrop).background(background))
        Row(Modifier.fillMaxSize().padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).fillMaxHeight().then(dragModifier).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) { icon() }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MochiTheme.textStyles.titleSmall,
                    color = MochiTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            CompositionLocalProvider(LocalMochiBackdrop provides backdrop) {
                MochiBarGroup(content = actions)
            }
        }
    }
}

/**
 * 桌面窗口的标题栏，包含图标、标题和窗口按钮。[MochiDesktopWindow] 默认使用它，需要导航和快捷入口时用 [MochiDesktopTopBar]。
 *
 * @param title 标题。
 * @param onMinimize 点击最小化时调用。
 * @param onToggleMaximize 点击最大化或还原时调用。
 * @param onClose 点击关闭时调用。
 * @param dragModifier 让顶栏空白处可以拖动窗口的修饰符，通常由 [MochiDesktopWindow] 提供。
 * @param maximized 窗口是否已经最大化。
 * @param windowActive 窗口是否为当前窗口。为 `false` 时按钮变灰。
 * @param controlsStyle 窗口按钮使用红绿灯还是 Windows 样式。
 * @param trafficLightOrder 红绿灯的排列顺序。
 * @param trafficLightColors 红绿灯的颜色。
 * @param labels 窗口按钮的读屏名称和悬停说明。
 * @param canNavigateBack 是否显示返回按钮。
 * @param onNavigateBack 点击返回时调用。
 * @param hitRegions 记录按钮位置，避免点击按钮时被当成拖动窗口。
 * @param icon 标题前的图标。
 */
@Composable
public fun MochiWindowTitleBar(
    title: String,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    dragModifier: Modifier = Modifier,
    maximized: Boolean = false,
    windowActive: Boolean = true,
    controlsStyle: MochiWindowControlsStyle = MochiWindowControlsStyle.TrafficLights,
    trafficLightOrder: MochiWindowTrafficLightOrder = MochiWindowTrafficLightOrder.RightAligned,
    trafficLightColors: MochiWindowTrafficLightColors = MochiWindowTitleBarDefaults.trafficLightColors(),
    canNavigateBack: Boolean = false,
    onNavigateBack: (() -> Unit)? = null,
    labels: MochiWindowControlLabels = MochiWindowControlLabels(),
    hitRegions: MochiWindowHitRegions? = null,
    icon: @Composable () -> Unit = {},
) {
    val background = MochiDefaults.groupedBackground()
    val barHeight = if (controlsStyle == MochiWindowControlsStyle.TrafficLights) MochiWindowTitleBarDefaults.Height else 48.dp
    Box(
        modifier
            .fillMaxWidth()
            .height(barHeight)
            .then(if (LocalTitleBarOverContent.current) Modifier else Modifier.background(background))
            .onGloballyPositioned { coords ->
                if (hitRegions != null && coords.isAttached) {
                    val p = coords.positionInWindow()
                    hitRegions.dragBarBoundsPx = Rect(p.x, p.y, p.x + coords.size.width, p.y + coords.size.height)
                }
            },
    ) {
        Row(
            Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 左上角自适应返回键：置于拖拽手势区之外，避免轻点返回时误触发拖动
            Box(
                Modifier.onGloballyPositioned { coords ->
                    if (hitRegions != null && coords.isAttached) {
                        val p = coords.positionInWindow()
                        hitRegions.leftInteractiveBoundsPx = if (coords.size.width > 0 && canNavigateBack && onNavigateBack != null) {
                            Rect(p.x, p.y, p.x + coords.size.width, p.y + coords.size.height)
                        } else {
                            Rect.Zero
                        }
                    }
                },
            ) {
                MochiBlurVisibility(visible = canNavigateBack && onNavigateBack != null) {
                    WindowBackButton(
                        label = labels.back,
                        onClick = { onNavigateBack?.invoke() },
                    )
                }
            }

            // 中部拖拽与双击区：应用图标 + 窗口标题 + 空白伸展区
            Row(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(dragModifier)
                    .padding(start = if (canNavigateBack && onNavigateBack != null) 4.dp else 4.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) { icon() }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MochiTheme.textStyles.subhead,
                    color = MochiTheme.colorScheme.onSurface.copy(alpha = if (windowActive) 0.90f else 0.52f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // 右上角窗口控制组（macOS 红绿灯 或 Windows 胶囊组）
            Box(
                Modifier.onGloballyPositioned { coords ->
                    if (hitRegions != null && coords.isAttached) {
                        val p = coords.positionInWindow()
                        hitRegions.rightInteractiveBoundsPx = Rect(p.x, p.y, p.x + coords.size.width, p.y + coords.size.height)
                    }
                },
            ) {
                when (controlsStyle) {
                    MochiWindowControlsStyle.TrafficLights -> MochiTrafficLightControls(
                        onClose = onClose,
                        onMinimize = onMinimize,
                        onToggleMaximize = onToggleMaximize,
                        maximized = maximized,
                        windowActive = windowActive,
                        order = trafficLightOrder,
                        colors = trafficLightColors,
                        labels = labels,
                    )

                    MochiWindowControlsStyle.Windows -> WindowsCapsuleControls(
                        onMinimize = onMinimize,
                        onToggleMaximize = onToggleMaximize,
                        onClose = onClose,
                        maximized = maximized,
                        labels = labels,
                        background = background,
                    )
                }
            }
        }
    }
}

/**
 * 标题栏和页面组成的窗口内容，弹出对话框时两者会一起变暗。新建窗口时直接用 [MochiDesktopWindow]，它已经包含这些内容。
 *
 * @param title 标题。
 * @param onMinimize 点击最小化时调用。
 * @param onToggleMaximize 点击最大化或还原时调用。
 * @param onClose 点击关闭时调用。
 * @param dragModifier 让顶栏空白处可以拖动窗口的修饰符，通常由 [MochiDesktopWindow] 提供。
 * @param window 所在的窗口。
 * @param maximized 窗口是否已经最大化。
 * @param windowActive 窗口是否为当前窗口。为 `false` 时按钮变灰。
 * @param controlsStyle 窗口按钮使用红绿灯还是 Windows 样式。
 * @param trafficLightOrder 红绿灯的排列顺序。
 * @param trafficLightColors 红绿灯的颜色。
 * @param labels 窗口按钮的读屏名称和悬停说明。
 * @param backState 窗口的返回操作。
 * @param hitRegions 记录按钮位置，避免点击按钮时被当成拖动窗口。
 * @param icon 标题前的图标。
 * @param contentBehindTitleBar 页面是否延伸到标题栏后面，让应用顶栏与标题栏连成一片。
 * @param content 页面内容。
 */
@Composable
public fun MochiWindowScaffold(
    title: String,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    dragModifier: Modifier = Modifier,
    window: ComposeWindow? = null,
    maximized: Boolean = false,
    windowActive: Boolean = true,
    controlsStyle: MochiWindowControlsStyle = MochiWindowControlsStyle.TrafficLights,
    trafficLightOrder: MochiWindowTrafficLightOrder = MochiWindowTrafficLightOrder.RightAligned,
    trafficLightColors: MochiWindowTrafficLightColors = MochiWindowTitleBarDefaults.trafficLightColors(),
    backState: MochiWindowBackState? = rememberMochiWindowBackState(window = window),
    labels: MochiWindowControlLabels = MochiWindowControlLabels(),
    hitRegions: MochiWindowHitRegions? = null,
    icon: @Composable () -> Unit = {},
    contentBehindTitleBar: Boolean = false,
    content: @Composable () -> Unit,
) {
    MochiWindowScaffoldLayout(
        onMinimize = onMinimize,
        onToggleMaximize = onToggleMaximize,
        onClose = onClose,
        modifier = modifier,
        window = window,
        maximized = maximized,
        windowActive = windowActive,
        controlsStyle = controlsStyle,
        trafficLightOrder = trafficLightOrder,
        trafficLightColors = trafficLightColors,
        backState = backState,
        labels = labels,
        hitRegions = hitRegions,
        topBar = {
            MochiWindowTitleBar(
                title = title,
                onMinimize = onMinimize,
                onToggleMaximize = onToggleMaximize,
                onClose = onClose,
                maximized = maximized,
                windowActive = windowActive,
                controlsStyle = controlsStyle,
                trafficLightOrder = trafficLightOrder,
                trafficLightColors = trafficLightColors,
                canNavigateBack = backState?.canNavigateBack == true,
                onNavigateBack = if (backState != null) {
                    { backState.navigateBack() }
                } else {
                    null
                },
                labels = labels,
                hitRegions = hitRegions,
                dragModifier = dragModifier,
                icon = icon,
            )
        },
        contentBehindTitleBar = contentBehindTitleBar,
        content = content,
    )
}

@Composable
internal fun MochiWindowScaffoldLayout(
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    topBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    window: ComposeWindow? = null,
    maximized: Boolean = false,
    windowActive: Boolean = true,
    controlsStyle: MochiWindowControlsStyle = MochiWindowControlsStyle.TrafficLights,
    trafficLightOrder: MochiWindowTrafficLightOrder = MochiWindowTrafficLightOrder.RightAligned,
    trafficLightColors: MochiWindowTrafficLightColors = MochiWindowTitleBarDefaults.trafficLightColors(),
    backState: MochiWindowBackState? = rememberMochiWindowBackState(window = window),
    labels: MochiWindowControlLabels = MochiWindowControlLabels(),
    hitRegions: MochiWindowHitRegions? = null,
    contentBehindTitleBar: Boolean = false,
    content: @Composable () -> Unit,
) {
    val background = MochiDefaults.groupedBackground()
    val windowBackdrop = if (MochiGraphics.shaders) rememberMochiBackdrop(background) else null
    val demand = remember(windowBackdrop) { WindowBackdropDemand() }
    val glassSource = remember(windowBackdrop, demand) {
        windowBackdrop?.let { GlassSource(it.layer, it.face, demand) }
    }

    val modalControls: @Composable () -> Unit = {
        val density = LocalDensity.current
        val recordedBar = hitRegions?.dragBarBoundsPx ?: Rect.Zero
        val fallbackHeight = if (controlsStyle == MochiWindowControlsStyle.TrafficLights) MochiWindowTitleBarDefaults.Height else 48.dp
        val barHeight = if (!recordedBar.isEmpty) with(density) { recordedBar.height.toDp() } else fallbackHeight
        val endPad = if (hitRegions != null && !hitRegions.rightInteractiveBoundsPx.isEmpty && !recordedBar.isEmpty) {
            with(density) { (recordedBar.right - hitRegions.rightInteractiveBoundsPx.right).coerceAtLeast(0f).toDp() }
        } else {
            12.dp
        }
        // 模态遮罩已统一压暗底层标题栏；此处叠加透明命中层，悬停时浮现完整亮度与 × − + 符号并响应点击与提示气泡
        Box(
            Modifier
                .fillMaxSize()
                .padding(end = endPad),
            contentAlignment = Alignment.TopEnd,
        ) {
            Box(Modifier.height(barHeight), contentAlignment = Alignment.CenterEnd) {
                when (controlsStyle) {
                    MochiWindowControlsStyle.TrafficLights -> MochiTrafficLightControls(
                        onClose = onClose,
                        onMinimize = onMinimize,
                        onToggleMaximize = onToggleMaximize,
                        maximized = maximized,
                        windowActive = windowActive,
                        order = trafficLightOrder,
                        colors = trafficLightColors,
                        labels = labels,
                        modalOverlayPass = true,
                    )

                    MochiWindowControlsStyle.Windows -> WindowsCapsuleControls(
                        onMinimize = onMinimize,
                        onToggleMaximize = onToggleMaximize,
                        onClose = onClose,
                        maximized = maximized,
                        labels = labels,
                        background = background,
                    )
                }
            }
        }
    }

    val density = LocalDensity.current
    val defaultTopBarHeight = if (controlsStyle == MochiWindowControlsStyle.TrafficLights) MochiWindowTitleBarDefaults.Height else 48.dp
    val fallbackTopBarPx = with(density) { defaultTopBarHeight.roundToPx() }
    var measuredTopBarPx by remember { mutableIntStateOf(0) }
    val effectiveTopBarInsetPx = if (measuredTopBarPx > 0) measuredTopBarPx else fallbackTopBarPx

    CompositionLocalProvider(
        LocalDesktopWindowGlassSource provides glassSource,
        LocalDesktopModalWindowControls provides modalControls,
        LocalDesktopTitleBarInsetPx provides effectiveTopBarInsetPx,
        LocalMochiWindowHandlesBack provides (backState != null),
    ) {
        MochiDesktopIconTooltipHost(
            window = window,
            modifier = modifier
                .fillMaxSize()
                .background(background)
                .then(
                    if (backState != null) {
                        Modifier
                            .mochiMouseBackButton(backState::navigateBack)
                            .mochiKeyboardBackShortcut(backState::navigateBack)
                    } else {
                        Modifier
                    },
                ),
        ) {
            val surface = Modifier
                .fillMaxSize()
                .mochiWindowBackdropSource(windowBackdrop, capture = windowBackdrop != null && demand.hasReaders)
            val measuredTopBar = Modifier.fillMaxWidth().onSizeChanged { measuredTopBarPx = it.height }
            Layout(
                modifier = surface,
                content = {
                    Box(propagateMinConstraints = true) {
                        ProvideWindowTopInset(if (contentBehindTitleBar) effectiveTopBarInsetPx else 0, content)
                    }
                    CompositionLocalProvider(LocalTitleBarOverContent provides contentBehindTitleBar) {
                        Box(measuredTopBar) { topBar() }
                    }
                },
            ) { measurables, constraints ->
                val bar = measurables[1].measure(constraints.copy(minHeight = 0))
                val top = if (contentBehindTitleBar) 0 else bar.height
                val height = (constraints.maxHeight - top).coerceAtLeast(0)
                val body = measurables[0].measure(Constraints.fixed(constraints.maxWidth, height))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    body.place(0, top)
                    bar.place(0, 0)
                }
            }
        }
    }
}

/** 标题栏正叠在正文上：不铺自己的底色。 */
private val LocalTitleBarOverContent = compositionLocalOf { false }

/**
 * 红绿灯样式的窗口按钮，悬停时显示符号，用于自定义标题栏。
 *
 * @param onMinimize 点击最小化时调用。
 * @param onToggleMaximize 点击最大化或还原时调用。
 * @param onClose 点击关闭时调用。
 * @param maximized 窗口是否已经最大化。
 * @param windowActive 窗口是否为当前窗口。为 `false` 时按钮变灰。
 * @param order 按钮的排列顺序。
 * @param labels 按钮的读屏名称和悬停说明。
 */
@Composable
public fun MochiWindowTrafficLights(
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    modifier: Modifier = Modifier,
    maximized: Boolean = false,
    windowActive: Boolean = true,
    order: MochiWindowTrafficLightOrder = MochiWindowTrafficLightOrder.RightAligned,
    colors: MochiWindowTrafficLightColors = MochiWindowTitleBarDefaults.trafficLightColors(),
    labels: MochiWindowControlLabels = MochiWindowControlLabels(),
) {
    MochiTrafficLightControls(
        onClose = onClose,
        onMinimize = onMinimize,
        onToggleMaximize = onToggleMaximize,
        maximized = maximized,
        windowActive = windowActive,
        order = order,
        colors = colors,
        labels = labels,
        modifier = modifier,
    )
}

/**
 * 一组窗口按钮，可以选择红绿灯或 Windows 样式，用于自定义标题栏。
 *
 * @param onMinimize 点击最小化时调用。
 * @param onToggleMaximize 点击最大化或还原时调用。
 * @param onClose 点击关闭时调用。
 * @param style 按钮样式。
 * @param maximized 窗口是否已经最大化。
 * @param windowActive 窗口是否为当前窗口。为 `false` 时按钮变灰。
 * @param trafficLightOrder 红绿灯的排列顺序。
 * @param trafficLightColors 红绿灯的颜色。
 * @param labels 按钮的读屏名称和悬停说明。
 */
@Composable
public fun MochiWindowControls(
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    modifier: Modifier = Modifier,
    style: MochiWindowControlsStyle = MochiWindowControlsStyle.TrafficLights,
    maximized: Boolean = false,
    windowActive: Boolean = true,
    trafficLightOrder: MochiWindowTrafficLightOrder = MochiWindowTrafficLightOrder.RightAligned,
    trafficLightColors: MochiWindowTrafficLightColors = MochiWindowTitleBarDefaults.trafficLightColors(),
    labels: MochiWindowControlLabels = MochiWindowControlLabels(),
) {
    val background = MochiDefaults.groupedBackground()
    Box(modifier) {
        when (style) {
            MochiWindowControlsStyle.TrafficLights -> MochiTrafficLightControls(
                onClose = onClose,
                onMinimize = onMinimize,
                onToggleMaximize = onToggleMaximize,
                maximized = maximized,
                windowActive = windowActive,
                order = trafficLightOrder,
                colors = trafficLightColors,
                labels = labels,
            )

            MochiWindowControlsStyle.Windows -> WindowsCapsuleControls(
                onMinimize = onMinimize,
                onToggleMaximize = onToggleMaximize,
                onClose = onClose,
                maximized = maximized,
                labels = labels,
                background = background,
            )
        }
    }
}

@Composable
private fun WindowBackButton(label: String, onClick: () -> Unit) {
    val cs = MochiTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val bgAlpha by animateFloatAsState(
        targetValue = when {
            pressed -> 0.14f
            hovered -> 0.08f
            else -> 0f
        },
        animationSpec = MochiMotionTokens.Control,
        label = "windowBackHover",
    )
    MochiWindowControlTooltip(text = label, interactionSource = interaction) { src ->
        Box(
            Modifier
                .padding(end = 4.dp)
                .size(width = 30.dp, height = 26.dp)
                .mochiPressDeform()
                .background(cs.onSurface.copy(alpha = bgAlpha), MochiCapsule)
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(
                    interactionSource = src,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                )
                .semantics {
                    role = Role.Button
                    contentDescription = label
                },
            contentAlignment = Alignment.Center,
        ) {
            val ink = cs.onSurface.copy(alpha = 0.86f)
            Canvas(Modifier.size(14.dp)) {
                val stroke = 1.65.dp.toPx()
                val midY = size.height * 0.5f
                val leftX = size.width * 0.24f
                val rightX = size.width * 0.78f
                val wing = size.height * 0.30f
                drawLine(ink, Offset(rightX, midY), Offset(leftX, midY), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(ink, Offset(leftX + wing, midY - wing), Offset(leftX, midY), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(ink, Offset(leftX + wing, midY + wing), Offset(leftX, midY), strokeWidth = stroke, cap = StrokeCap.Round)
            }
        }
    }
}

private enum class TrafficLightGlyph { Close, Minimize, Maximize }

@Composable
internal fun MochiTrafficLightControls(
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    maximized: Boolean,
    windowActive: Boolean,
    order: MochiWindowTrafficLightOrder,
    colors: MochiWindowTrafficLightColors,
    labels: MochiWindowControlLabels,
    modifier: Modifier = Modifier,
    modalOverlayPass: Boolean = false,
) {
    val groupInteraction = remember { MutableInteractionSource() }
    val groupHovered by groupInteraction.collectIsHoveredAsState()
    val symbolAlpha by animateFloatAsState(
        targetValue = if (groupHovered) 1f else 0f,
        animationSpec = MochiMotionTokens.Control,
        label = "trafficLightSymbols",
    )
    // 模态顶层命中层在未悬停时保持完全透明，让底层标题栏里的红绿灯与整条标题栏由同一遮罩自然压暗；
    // 鼠标移入红绿灯组时点亮完整色点与符号。
    val passAlpha by animateFloatAsState(
        targetValue = if (!modalOverlayPass || groupHovered) 1f else 0f,
        animationSpec = MochiMotionTokens.Control,
        label = "trafficLightModalPass",
    )

    @Composable
    fun CloseDot() {
        TrafficLightDot(
            activeColor = colors.close,
            inactiveColor = colors.inactive,
            symbolColor = colors.symbol,
            windowActive = windowActive || groupHovered,
            symbolAlpha = symbolAlpha,
            glyph = TrafficLightGlyph.Close,
            label = labels.close,
            onClick = onClose,
        )
    }

    @Composable
    fun MinimizeDot() {
        TrafficLightDot(
            activeColor = colors.minimize,
            inactiveColor = colors.inactive,
            symbolColor = colors.symbol,
            windowActive = windowActive || groupHovered,
            symbolAlpha = symbolAlpha,
            glyph = TrafficLightGlyph.Minimize,
            label = labels.minimize,
            onClick = onMinimize,
        )
    }

    @Composable
    fun MaximizeDot() {
        TrafficLightDot(
            activeColor = colors.maximize,
            inactiveColor = colors.inactive,
            symbolColor = colors.symbol,
            windowActive = windowActive || groupHovered,
            symbolAlpha = symbolAlpha,
            glyph = TrafficLightGlyph.Maximize,
            label = if (maximized) labels.restore else labels.maximize,
            onClick = onToggleMaximize,
        )
    }

    Row(
        modifier
            .hoverable(groupInteraction)
            .alpha(passAlpha),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        when (order) {
            MochiWindowTrafficLightOrder.RightAligned -> {
                MaximizeDot()
                MinimizeDot()
                CloseDot()
            }

            MochiWindowTrafficLightOrder.MacOs -> {
                CloseDot()
                MinimizeDot()
                MaximizeDot()
            }
        }
    }
}

@Composable
private fun TrafficLightDot(
    activeColor: Color,
    inactiveColor: Color,
    symbolColor: Color,
    windowActive: Boolean,
    symbolAlpha: Float,
    glyph: TrafficLightGlyph,
    label: String,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val baseFill = if (windowActive) activeColor else inactiveColor
    val fill = if (pressed) lerp(baseFill, Color.Black, 0.18f) else baseFill
    val effectiveSymbol = if (activeColor.luminance() < 0.28f) Color.White.copy(alpha = 0.88f) else symbolColor

    MochiWindowControlTooltip(text = label, interactionSource = interaction) { src ->
        // 20dp × 28dp 热区，内嵌 12dp 圆点（相邻两圆点视觉间距恰为 8dp，符合 macOS 12pt + 8pt 比例）
        Box(
            Modifier
                .size(
                    width = MochiWindowTitleBarDefaults.TrafficLightSize + MochiWindowTitleBarDefaults.TrafficLightSpacing,
                    height = 28.dp,
                )
                .mochiPressDeform()
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(
                    interactionSource = src,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                )
                .semantics {
                    role = Role.Button
                    contentDescription = label
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(MochiWindowTitleBarDefaults.TrafficLightSize)
                    .background(fill, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (symbolAlpha > 0.01f) {
                    Canvas(Modifier.fillMaxSize()) {
                        val ink = effectiveSymbol.copy(alpha = effectiveSymbol.alpha * symbolAlpha)
                        val stroke = 1.25.dp.toPx()
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        when (glyph) {
                            TrafficLightGlyph.Close -> {
                                val arm = size.width * 0.21f
                                drawLine(
                                    ink,
                                    Offset(cx - arm, cy - arm),
                                    Offset(cx + arm, cy + arm),
                                    strokeWidth = stroke,
                                    cap = StrokeCap.Round,
                                )
                                drawLine(
                                    ink,
                                    Offset(cx + arm, cy - arm),
                                    Offset(cx - arm, cy + arm),
                                    strokeWidth = stroke,
                                    cap = StrokeCap.Round,
                                )
                            }

                            TrafficLightGlyph.Minimize -> {
                                val arm = size.width * 0.24f
                                drawLine(ink, Offset(cx - arm, cy), Offset(cx + arm, cy), strokeWidth = stroke, cap = StrokeCap.Round)
                            }

                            TrafficLightGlyph.Maximize -> {
                                val arm = size.width * 0.23f
                                drawLine(ink, Offset(cx - arm, cy), Offset(cx + arm, cy), strokeWidth = stroke, cap = StrokeCap.Round)
                                drawLine(ink, Offset(cx, cy - arm), Offset(cx, cy + arm), strokeWidth = stroke, cap = StrokeCap.Round)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WindowsCapsuleControls(
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    maximized: Boolean,
    labels: MochiWindowControlLabels,
    background: Color,
) {
    val backdrop = rememberMochiBackdrop(background)
    val ink = MochiTheme.colorScheme.onSurface
    CompositionLocalProvider(LocalMochiBackdrop provides backdrop) {
        MochiBarGroup {
            WindowsBarItem(label = labels.minimize, onClick = onMinimize) {
                Canvas(Modifier.size(14.dp)) {
                    val y = size.height * 0.5f
                    drawLine(
                        ink,
                        Offset(size.width * 0.18f, y),
                        Offset(size.width * 0.82f, y),
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
            val maxLabel = if (maximized) labels.restore else labels.maximize
            WindowsBarItem(label = maxLabel, onClick = onToggleMaximize, contentKey = if (maximized) "restore" else "maximize") {
                MochiBlurCrossfade(maximized) { isMax ->
                    Canvas(Modifier.size(14.dp)) {
                        val s = Stroke(width = 1.35.dp.toPx(), join = StrokeJoin.Round)
                        if (isMax) {
                            val box = size.width * 0.52f
                            drawRect(
                                ink,
                                topLeft = Offset(size.width * 0.30f, size.height * 0.18f),
                                size = androidx.compose.ui.geometry.Size(box, box),
                                style = s,
                            )
                            drawRect(
                                ink,
                                topLeft = Offset(size.width * 0.18f, size.height * 0.30f),
                                size = androidx.compose.ui.geometry.Size(box, box),
                                style = s,
                            )
                        } else {
                            val pad = size.width * 0.20f
                            drawRect(
                                ink,
                                topLeft = Offset(pad, pad),
                                size = androidx.compose.ui.geometry.Size(size.width - pad * 2f, size.height - pad * 2f),
                                style = s,
                            )
                        }
                    }
                }
            }
            WindowsBarItem(label = labels.close, onClick = onClose) {
                Canvas(Modifier.size(14.dp)) {
                    val pad = size.width * 0.22f
                    val w = 1.4.dp.toPx()
                    drawLine(ink, Offset(pad, pad), Offset(size.width - pad, size.height - pad), strokeWidth = w, cap = StrokeCap.Round)
                    drawLine(ink, Offset(size.width - pad, pad), Offset(pad, size.height - pad), strokeWidth = w, cap = StrokeCap.Round)
                }
            }
        }
    }
}

@Composable
private fun RowScope.WindowsBarItem(label: String, onClick: () -> Unit, contentKey: Any? = label, icon: @Composable () -> Unit) {
    MochiBarGroupItem(
        onClick = onClick,
        modifier = Modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .semantics { contentDescription = label },
        width = 40.dp,
        contentKey = contentKey,
    ) {
        icon()
    }
}
