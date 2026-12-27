# 常驻侧栏

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/navigation-rail.md)

固定在屏幕侧边的导航栏，适合平板、横屏和桌面窗口，用来切换几个主要页面。

- 想在窄屏用底栏、宽屏用侧栏：直接用 [`MochiTabScaffold`](tabbar.md)，它会自动切换。
- 需要显示完整目录或对话列表：用[侧边栏](sidebar.md)。

默认只有选中项显示文字。`MochiNavigationRailDefaults` 提供了几套现成的样式：

| 样式 | 外观 |
|---|---|
| `PillPreset` | 默认。紧贴屏幕边缘，选中项是胶囊，只有选中项显示文字 |
| `TilePreset` | 选中项是方块，所有项都显示文字 |
| `FloatingPreset` | 浮在内容旁边，垂直居中 |
| `IconOnlyPreset` | 只显示图标 |
| `AccentOnlyPreset` | 选中项没有底色，只改变图标和文字颜色 |

单独使用时，把侧栏和页面放在同一行，这一行需要有确定的高度，系统栏的留白由应用处理。用 `dividersAfter` 分组，用 `footer` 在底部固定设置等入口。

可以按住当前项上下拖动来切换。项目太多放不下时可以滚动。

```kotlin
val home = requireNotNull(rememberMochiLucideIcon("house", MochiIconStyle.Outline))
val selectedHome = requireNotNull(rememberMochiLucideIcon("house", MochiIconStyle.Filled))
val destinations = persistentListOf(
    MochiTabItem("主页", home, selectedHome),
    MochiTabItem("发现") { MochiLucideIcon("compass", tint = it) },
    MochiTabItem("资料库") { MochiLucideIcon("folder", tint = it) },
)
val settings = MochiTabItem("设置") { MochiLucideIcon("sliders-horizontal", tint = it) }
var index by rememberSaveable { mutableIntStateOf(0) }
Row(Modifier.fillMaxSize()) {
    MochiNavigationRail(
        items = destinations,
        selectedIndex = index,
        onSelect = { index = it },
        preset = MochiNavigationRailDefaults.DefaultPreset,
        dividersAfter = setOf(1),
        footer = { MochiNavigationRailItem(settings, onClick = { /* 打开设置 */ }) },
    )
    MochiBlurText(destinations[index].label, Modifier.weight(1f))
}
```

### MochiNavigationRail 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `items` | `ImmutableList<MochiTabItem>` | — | 目的地标题、线框/实心图标与角标。 |
| `selectedIndex` | `Int` | — | 从 0 开始的选中索引，越界时无选中项。 |
| `onSelect` | `(Int) -> Unit` | — | 回传点击或竖向拖选选中的索引，状态由调用方持有。 |
| `preset` | `MochiNavigationRailPreset` | （预设重载必填） | 一步应用 `MochiNavigationRailDefaults` 中的底栏派生组合预设（`style`、`indicator`、`solidSelected`、`behavior`）。 |
| `modifier` | `Modifier` | `Modifier` | 作用于侧栏根容器。 |
| `enabled` | `Boolean` | `true` | 是否允许点击、竖向拖选与滚动。 |
| `behavior` | `MochiTabBarBehavior` | `MochiNavigationRailDefaults.behavior()` | 与 `MochiTabBar` 共用：默认仅选中项显示文字（`selectedLabelOnly = true`），也可切为全部文字（`selectedLabelOnly = false`）或仅图标（`MochiTabBarDefaults.iconOnlyBehavior()`）。 |
| `style` | `MochiNavigationRailStyle` | `MochiNavigationRailDefaults.Style` | `Docked` 为贴边通高默认样式，`Floating` 为垂直居中悬浮同心容器。 |
| `indicator` | `MochiNavigationRailIndicator` | `MochiNavigationRailDefaults.Indicator` | `Pill`（默认）为与底栏同源的 `56dp × 32dp` 胶囊，`Tile` 为同时包住图标与文字的 `64dp` 宽连续圆角方块。 |
| `solidSelected` | `Boolean` | `MochiNavigationRailDefaults.SolidSelected` | 选中项是否有底色。为 `false` 时只改变图标和文字颜色 |
| `colors` | `MochiTabBarColors` | `MochiNavigationRailDefaults.colors(solidSelected, style)` | 与 `MochiTabBarDefaults.colors()` 同源的容器、选中块、选中/未选中前景色、阴影与角标配色。 |
| `dividersAfter` | `Set<Int>` | `emptySet()` | 在所列索引项目下方插入分组短分隔线。 |
| `footer` | `(@Composable ColumnScope.() -> Unit)?` | `null` | 固定在侧栏底部的辅助项插槽（配合 `MochiNavigationRailItem`）。 |

### MochiNavigationRailItem 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `item` | `MochiTabItem` | — | 底部辅助项的标题、图标与可选角标。 |
| `onClick` | `() -> Unit` | — | 点击或键盘激活时的回调。 |
| `modifier` | `Modifier` | `Modifier` | 作用于条目容器。 |
| `selected` | `Boolean` | `false` | 该辅助项是否处于激活选中态。 |
| `enabled` | `Boolean` | `true` | 是否允许点击与聚焦。 |
| `behavior` | `MochiTabBarBehavior` | `MochiNavigationRailDefaults.behavior()` | 与主导航保持一致的文字显示规则（默认仅选中显示文字）与行高。 |
| `indicator` | `MochiNavigationRailIndicator` | `MochiNavigationRailDefaults.Indicator` | 与主导航一致的 `Pill` 或 `Tile` 按压/选中几何形状。 |
| `solidSelected` | `Boolean` | `MochiNavigationRailDefaults.SolidSelected` | 与主导航一致的实心底块或无底块强调色样式。 |
| `colors` | `MochiTabBarColors` | `MochiNavigationRailDefaults.colors(solidSelected)` | 底部辅助项配色。 |

### MochiNavigationRailDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `Style` | `MochiNavigationRailStyle.Docked` | 默认容器样式。 |
| `Indicator` | `MochiNavigationRailIndicator.Pill` | 默认选中块形状（原版胶囊）。 |
| `SolidSelected` | `true` | 默认启用与底栏同色的实心选中底块。 |
| `DefaultPreset` / `PillPreset` | `MochiNavigationRailPreset` | 默认预设：贴边通高 + 原尺寸胶囊 + 实心底块 + 仅选中项显示文字。 |
| `TilePreset` | `MochiNavigationRailPreset` | 实心方块预设：贴边通高 + `64dp` 圆角方块包裹图标与文字 + 全部显示文字。 |
| `FloatingPreset` | `MochiNavigationRailPreset` | 悬浮包裹预设：垂直居中悬浮同心容器 + 底栏同款胶囊 + 仅选中项显示文字。 |
| `IconOnlyPreset` | `MochiNavigationRailPreset` | 纯图标预设：贴边通高 + 居中胶囊 + 隐藏全部文字。 |
| `AccentOnlyPreset` | `MochiNavigationRailPreset` | 强调色无底块预设：贴边通高 + 无选中底块 + 强调色图标与选中文字。 |
| `behavior(showLabels = true, selectedLabelOnly = true)` | `MochiTabBarBehavior` | 默认返回 `selectedLabelOnly = true` 的底栏共用行为配置。 |
| `Width` | `88dp` | 侧栏默认宽度。 |
| `MinItemHeight` | `52dp` | 目的地最小高度。 |
| `TileWidth` | `64dp` | `Tile` 选中方块宽度。 |
| `TileHeight` | `60dp` | 带文字时 `Tile` 选中方块的基准高度。 |
| 仅选中项显示文字时的行高 | `60dp` / `52dp` | 选中项 `60dp`，其余 `52dp`。切换时文字从图标下方滑出，上下项跟着让开或合拢。 |
| `TileIconOnlyHeight` | `56dp` | 仅图标时 `Tile` 选中方块的高度。 |
| `TileCornerRadius` | `18dp` | `Tile` 选中方块的圆角半径。 |
| `IndicatorWidth` | `56dp` | `Pill` 选中胶囊宽度。 |
| `IndicatorHeight` | `32dp` | 带文字时 `Pill` 选中胶囊高度（仅图标时为 `36dp`）。 |
| `DividerWidth` | `32dp` | 分组短分隔线宽度。 |
| `Padding` | `8dp` | 内容外边距。 |
| `colors(solidSelected = SolidSelected, style = Style, container, indicator, selectedContent, content, shadow, badge, onBadge)` | `MochiTabBarColors` | 默认颜色与底部标签栏一致。紧贴屏幕边缘时没有阴影 |
