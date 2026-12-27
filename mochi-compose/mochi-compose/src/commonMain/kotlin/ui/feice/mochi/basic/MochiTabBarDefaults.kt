// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.basic.platform.defaultSearchPlaceholder
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.glassOn
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiHapticProfile

/** 标签栏里的一个标签。 */
@Immutable
public class MochiTabItem private constructor(
    /** 标签文字。只显示图标时，读屏仍会念出它。 */
    public val label: String,
    /** 选中时的图标，通常是实心版。传 `null` 时一直使用 [icon]。 */
    public val selectedIcon: (@Composable (tint: Color) -> Unit)?,
    /** 角标文字。空字符串显示小圆点，`null` 不显示角标。 */
    public val badge: String?,
    /** 图标。参数是当前应使用的颜色。 */
    public val icon: @Composable (tint: Color) -> Unit,
    internal val vectors: TabVectors?,
) {
    public constructor(
        label: String,
        selectedIcon: (@Composable (tint: Color) -> Unit)? = null,
        badge: String? = null,
        icon: @Composable (tint: Color) -> Unit,
    ) : this(label, selectedIcon, badge, icon, null)

    /** 矢量图标在侧栏里按轮廓变形。底栏沿用同一对图标。 */
    public constructor(
        label: String,
        icon: ImageVector,
        selectedIcon: ImageVector = icon,
        badge: String? = null,
        size: Dp = 24.dp,
    ) : this(
        label,
        { Image(selectedIcon, null, Modifier.size(size), colorFilter = ColorFilter.tint(it)) },
        badge,
        { Image(icon, null, Modifier.size(size), colorFilter = ColorFilter.tint(it)) },
        TabVectors(icon, selectedIcon, size),
    )
}

@Immutable
internal class TabVectors(val icon: ImageVector, val selectedIcon: ImageVector, val size: Dp)

/**
 * [MochiTabBar] 的颜色。
 *
 * @property container 标签栏底色，使用玻璃外观时无效。
 * @property indicator 选中标签的底色。
 * @property selectedContent 选中标签的图标和文字颜色。
 * @property content 其他标签的图标和文字颜色。
 * @property shadow 标签栏阴影的颜色。
 * @property badge 角标底色。
 * @property onBadge 角标文字颜色。
 */
@Immutable
public data class MochiTabBarColors(
    /** 胶囊底色 */
    val container: Color,
    /** 选中块 */
    val indicator: Color,
    /** 选中项的图标和文字 */
    val selectedContent: Color,
    /** 其他项的图标和文字 */
    val content: Color,
    /** 胶囊的投影色 */
    val shadow: Color,
    /** 角标底色和文字 */
    val badge: Color = Color(0xFFFF3B30),
    val onBadge: Color = Color.White,
)

/**
 * [MochiTabBar] 的尺寸和动画设置。
 *
 * @property height 标签栏高度。
 * @property itemWidth 每个标签的理想宽度。标签较少时，整条会变窄并居中。
 * @property gel 选中块移动时拉伸的程度。`0f` 表示不变形。
 * @property fuseRadius 选中块移动时后方拖尾的圆滑程度。`0.dp` 表示没有拖尾。
 * @property pressScale 按住时选中块放大到多少倍。
 * @property hapticProfile 按住滑过标签时的震动方式。
 * @property showLabels 是否显示标签文字。
 * @property selectedLabelOnly 是否只显示选中标签的文字。
 */
@Immutable
public data class MochiTabBarBehavior(
    val height: Dp = 64.dp,
    val itemWidth: Dp = 92.dp,
    val gel: Float = 0.6f,
    val fuseRadius: Dp = 22.dp,
    val pressScale: Float = 1.12f,
    val hapticProfile: MochiHapticProfile = MochiHapticProfile.IosLike,
    val showLabels: Boolean = true,
    val selectedLabelOnly: Boolean = false,
)

/**
 * 标签栏主胶囊左右两端内嵌的附加操作按钮（如 iPadOS 26 顶部标签栏左侧的侧边栏开关与右侧的搜索按钮）。
 * @param onClick 点击回调
 * @param contentDescription 无障碍读屏描述
 * @param icon 按钮图标内容，参数为随当前玻璃或底栏明暗自适应的前景色
 */
@Immutable
public class MochiTabBarAction(
    /** 点击按钮时执行的操作。 */
    public val onClick: () -> Unit,
    /** 读屏念出的名称。 */
    public val contentDescription: String? = null,
    /** 按钮图标。参数是当前应使用的颜色。 */
    public val icon: @Composable (tint: Color) -> Unit,
)

/** 标签栏右侧的搜索功能。点击后标签栏收成一个小图标，搜索框展开并获得焦点。 */
@Immutable
public class MochiTabBarSearch(
    /** 是否正在搜索，由调用方保存。 */
    public val active: Boolean,
    /** 需要进入或退出搜索时调用，把新值写回 [active]。 */
    public val onActiveChange: (Boolean) -> Unit,
    /** 当前搜索文字。 */
    public val query: String,
    /** 搜索文字变化时调用。 */
    public val onQueryChange: (String) -> Unit,
    placeholder: String? = null,
    /** 按下键盘上的搜索键时调用。 */
    public val onSearch: (String) -> Unit = {},
    /** 搜索图标，参数是应使用的颜色。传 `null` 时使用默认的放大镜。 */
    public val icon: (@Composable (tint: Color) -> Unit)? = null,
) {
    internal val customPlaceholder: String? = placeholder

    /** 自定义占位文字。未指定时使用默认搜索提示。 */
    public val placeholder: String get() = customPlaceholder ?: defaultSearchPlaceholder()
}

/** 标签栏的配色、布局、选中反馈与底部安全区。 */
public object MochiTabBarDefaults {
    /** 创建标签栏的配色。没有传入的颜色按当前主题和材质选择。 */
    @Composable
    public fun colors(
        container: Color = MochiTheme.colorScheme.run { if (isDark) surfaceContainerHigh else surfaceContainerLowest },
        indicator: Color = MochiDefaults.selectedIndicator(),
        selectedContent: Color = MochiDefaults.selectedContent(glass = glassOn(GlassRole.Bar)),
        // 玻璃标签栏（iOS）的未选中项用正文色，纯色底栏用次要色
        content: Color = MochiTheme.colorScheme.run { if (glassOn(GlassRole.Bar)) onSurface else onSurfaceVariant },
        shadow: Color = MochiTheme.colorScheme.shadow,
        badge: Color = MochiTheme.colorScheme.error,
        onBadge: Color = MochiTheme.colorScheme.onError,
    ): MochiTabBarColors = remember(container, indicator, selectedContent, content, shadow, badge, onBadge) {
        MochiTabBarColors(container, indicator, selectedContent, content, shadow, badge, onBadge)
    }

    /** 创建带文字的标签栏设置。只显示图标时用 [iconOnlyBehavior]。每一项的含义见 [MochiTabBarBehavior]。 */
    public fun behavior(
        height: Dp = 64.dp,
        itemWidth: Dp = 92.dp,
        gel: Float = 0.6f,
        fuseRadius: Dp = 22.dp,
        pressScale: Float = 1.12f,
        hapticProfile: MochiHapticProfile = MochiHapticProfile.IosLike,
        showLabels: Boolean = true,
        selectedLabelOnly: Boolean = false,
    ): MochiTabBarBehavior =
        MochiTabBarBehavior(height, itemWidth, gel, fuseRadius, pressScale, hapticProfile, showLabels, selectedLabelOnly)

    /** 创建只显示图标的标签栏设置，高度和宽度都更小。每一项的含义见 [MochiTabBarBehavior]。 */
    public fun iconOnlyBehavior(
        height: Dp = 52.dp,
        itemWidth: Dp = 60.dp,
        gel: Float = 0.6f,
        fuseRadius: Dp = 18.dp,
        pressScale: Float = 1.12f,
        hapticProfile: MochiHapticProfile = MochiHapticProfile.IosLike,
        selectedLabelOnly: Boolean = false,
    ): MochiTabBarBehavior =
        MochiTabBarBehavior(height, itemWidth, gel, fuseRadius, pressScale, hapticProfile, showLabels = false, selectedLabelOnly)

    /** 默认避开底部导航栏 */
    public val windowInsets: WindowInsets
        @Composable get() = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)
}

/**
 * 让标签栏随页面滚动收起和展开，用 [rememberMochiTabBarScrollBehavior] 创建。
 * 把 [nestedScrollConnection] 传给滚动内容的 `Modifier.nestedScroll`，再把它传给 [MochiTabBar]。
 */
@Stable
public class MochiTabBarScrollBehavior internal constructor(private val scope: CoroutineScope, private val threshold: Float) {
    internal val fraction = Animatable(0f)
    private var accumulated = 0f

    /** 标签栏当前是否收起。 */
    public var collapsed: Boolean by mutableStateOf(false)
        private set

    /** 收起标签栏。 */
    public fun collapse() {
        animateTo(true)
    }

    /** 展开标签栏。 */
    public fun expand() {
        animateTo(false)
    }

    private fun animateTo(value: Boolean) {
        accumulated = 0f
        if (collapsed == value) return
        collapsed = value
        scope.launch { fraction.animateTo(if (value) 1f else 0f, MochiMotionTokens.Present) }
    }

    /** 挂到正文滚动容器上，按实际消耗的纵向滚动距离控制标签栏收展。 */
    public val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            val dy = consumed.y
            if (dy == 0f) return Offset.Zero
            // 方向变了就重新累计；同一方向滚过阈值才切换，轻微抖动不触发
            if (accumulated != 0f && (accumulated > 0f) != (dy > 0f)) accumulated = 0f
            accumulated += dy
            if (accumulated < -threshold) animateTo(true)
            if (accumulated > threshold) animateTo(false)
            return Offset.Zero
        }
    }
}

/**
 * 创建并记住随滚动收起标签栏的设置。
 *
 * @param threshold 朝同一方向滚动多远后才收起或展开。
 */
@Composable
public fun rememberMochiTabBarScrollBehavior(threshold: Dp = 24.dp): MochiTabBarScrollBehavior {
    val scope = rememberCoroutineScope()
    val px = with(LocalDensity.current) { threshold.toPx() }
    return remember(scope, px) { MochiTabBarScrollBehavior(scope, px) }
}
