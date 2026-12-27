# 在已有 Material 3 应用中接入

[指南](../../../README.zh-CN.md#指南)  /  [English](../../guide/material3.md)

在宿主的 `MaterialTheme` 内，用 `MochiMaterialTheme` 包住要替换的控件、设置行或页面。它将当前的 `colorScheme`、`typography` 和 `shapes` 映射到 `MochiTheme`。窗口和系统栏、导航、越界回弹以及 `LocalIndication` 仍由宿主管理。

## 添加依赖

`mochi-material3` 是迁移期间让两套组件共存的可选模块。保留应用已有的 Material 3 依赖。本仓库的 AndroidX 应用模块可使用项目依赖。

```kotlin
dependencies {
    implementation(project(":mochi-material3"))
}
```

该模块已引入 `mochi-compose`。单独使用核心库不会引入 Material 3。

| 目标 | 本仓库的 Material 3 依赖 |
|---|---|
| AndroidX | `androidx.compose.material3:material3`，由 Compose BOM `2026.02.00` 选择 `1.4.0` |
| desktop JVM | `org.jetbrains.compose.material3:material3:1.12.0-alpha03` |

## 逐页迁移

1. 保留 `MaterialTheme`，先在一个控件或页面外加 `MochiMaterialTheme`。改用 Mochi 的绘制和交互时，设置 `useMochiControls = true`。
2. 页面只需沿用旧配色时，用 `materialMochiColorScheme()` 读取当前色板。下面的页面使用 Mochi 的字阶和连续圆角，保留宿主的窗口设置。
3. 所有页面迁完后，根部改用 `MochiTheme`。把取色代码换成[系统动态取色](theme.md#系统动态取色)或应用自己的 `MochiColorScheme`，直接依赖 `mochi-compose`。确认没有剩余引用后，移除 `mochi-material3` 和 Material 3 依赖。

```kotlin
import androidx.compose.runtime.Composable
import ui.feice.mochi.material3.materialMochiColorScheme
import ui.feice.mochi.theme.MochiHostTheme
import ui.feice.mochi.theme.defaultShapes
import ui.feice.mochi.theme.defaultTextStyles

@Composable
fun MigratedScreen(content: @Composable () -> Unit) {
    MochiHostTheme(
        colors = materialMochiColorScheme(),
        textStyles = defaultTextStyles(),
        shapes = defaultShapes(),
        content = content,
    )
}
```

Android 还能在组合外直接转换现有的 `ColorScheme`。桌面端的桥接实现使用 alpha 版 Material 3，公开接口只提供前面的组合内读取方法。

```kotlin
import androidx.compose.material3.ColorScheme
import ui.feice.mochi.material3.toMochiColorScheme
import ui.feice.mochi.theme.MochiColorScheme

fun appColors(existing: ColorScheme, dark: Boolean): MochiColorScheme =
    existing.toMochiColorScheme(dark)
```

两个取色函数都按角色复制颜色，保留应用的自定义值。`dark` 省略时比较 `surface` 和 `onSurface` 的亮度。显式指定只会改变 `isDark`。

## Material 3 与 Mochi 对照

| Material 3 主题字段 | Mochi 中的读取位置 | 映射规则 |
|---|---|---|
| `MaterialTheme.colorScheme` | `MochiTheme.colorScheme` | 复制两边同名的 36 个颜色角色，包括 `surfaceContainerLowest` 到 `surfaceContainerHighest`。`shadow` 取 `scrim`，固定色阶没有对应字段。 |
| `MaterialTheme.typography` | `MochiTheme.textStyles` | 15 档同名样式直接复用。`headlineLarge` 对应 `largeTitle`，`titleMedium` 对应 `navTitle`，`bodyLarge/Medium/Small` 分别对应 `body/subhead/footnote`。 |
| `MaterialTheme.shapes` | `MochiTheme.shapes` | `extraSmall` 到 `extraLarge` 五档直接复用。`largeIncreased` 取 `large`，更大两档取 `extraLarge`，`full` 取 `CircleShape`。 |
| `MaterialTheme.motionScheme` | `MochiTheme.motionScheme` | 动效沿用 Mochi 默认值。`fastSpatialSpec<Float>()` 对应 `fastSpatial`，其他 `Float` 动效同样去掉 `Spec` 后缀。 |
| `LocalContentColor.current`, `LocalTextStyle.current` | `ui.feice.mochi.theme` 下的同名变量 | 桥接作用域读取宿主的前景色和文字样式。 |

字阶、形状和局部变量由 `MochiMaterialTheme` 映射。单独转换色板时只复制颜色。下面列出常用参数，组件的列表参数使用 `ImmutableList`。

| Material 3 | Mochi | 参数变化 |
|---|---|---|
| `Text` | [`ui.feice.mochi.basic.Text`](theme.md) | `text: String`, `color`, `style`, `maxLines`, `overflow`, `softWrap`。`fontSize`、`fontWeight` 等写入 `style.copy(...)`。 |
| `Text(AnnotatedString)` | Foundation `BasicText` | 保留富文本标记，显式传入 `MochiTheme.textStyles.body` 和所需文字颜色。等宽日志可直接使用 [`MochiLogView`](../components/log-view.md)。 |
| `Icon` | [`MochiLucideIcon`](../components/icons.md) | 用 `name` 选图标，保留 `tint`、`contentDescription`。要保留原 `ImageVector`，用 Foundation 的 `Image`。 |
| `Surface`, `Card` | [`MochiSurface`](../components/surface.md) | `color`、`contentColor`、`shape`、`onClick`、`enabled`。分组列表用 `MochiListSection`。 |
| `IconButton`, `FilledIconButton` | [`MochiIconButton`](../components/button.md) | `onClick`、`enabled` 保持不变。无底色用 `style = MochiButtonStyle.Text`，实色用 `Filled`，默认值为 `Tonal`。 |
| `Button`, `FilledTonalButton`, `OutlinedButton`, `TextButton` | [`MochiButton`](../components/button.md) | 分别选 `MochiButtonStyle.Filled`、`Tonal`、`Outlined`、`Text`。保留 `onClick`、`enabled`、`contentPadding`。 |
| `FloatingActionButtonMenu` | [`MochiIconDropdown`](../components/dropdown.md) | 用 `items` 和 `onItemClick` 提供操作菜单。若要维持多个浮动按钮的布局，应用需自行管理展开状态和位置。 |
| `FloatingActionButton` | [`MochiFloatingActionButton`](../components/button.md) | `onClick`、图标 `content`，用 `size` 指定尺寸。 |
| `DropdownMenu` | [`MochiDropdown`](../components/dropdown.md) | `expanded` 保留，`onDismissRequest` 改为 `onExpandedChange`。锚点放在 `buttonContent`，选中项由 `selectedIndex` 标记。 |
| `ExposedDropdownMenuBox` | [`MochiListPickerRow`](../components/list.md) | 只读选择用 `options`、`selectedIndex`、`onSelect`。需要输入过滤时，应用用 `MochiTextField` 保存查询并筛选选项。 |
| `DropdownMenuItem` | [`MochiItem`](../components/dropdown.md) | `text` 改为 `label: String`，`leadingIcon` 改为 `icon`。传 `items` 和按索引回调的 `onItemClick`。 |
| `nonInteractiveScrollbar` | `Modifier.mochiScrollIndicator` | `LazyListState`、`LazyGridState` 或 `ScrollState` 传 `interactive = false`。通用 `ScrollableState` 重载传 `spec = MochiScrollIndicatorSpec(draggable = false)`。 |
| `Switch`, `Checkbox` | [`MochiSwitch`, `MochiCheckbox`](../components/switch.md) | `checked`, `onCheckedChange`, `enabled` |
| `Switch`, `Checkbox` | [`M3Switch`, `M3Checkbox`](../components/m3-controls.md) | `checked`、`onCheckedChange`、`enabled` 相同；`M3Switch` 另有 `hapticProfile` 与 `thumbContent` 图标重载。M3 原生几何与动效（52×32 轨道、可按住拖动切换的拇指弹簧形变、对勾描画）。与 Material 3 的 `Switch` 不同，`thumbContent` 只在打开时显示。 |
| `TriStateCheckbox` | [`MochiTriStateCheckbox`](../components/switch.md) | 传入 `ToggleableState` 与 `onClick`，部分选中显示短横线。 |
| `TriStateCheckbox` | [`M3TriStateCheckbox`](../components/m3-controls.md) | 传入 `ToggleableState` 与 `onClick`，部分选中显示居中横线。 |
| `RadioButton` | [`MochiRadioButton`](../components/radio-button.md) | `selected`, `onClick`, `enabled` |
| `HorizontalDivider`, `VerticalDivider` | [`MochiHorizontalDivider`, `MochiVerticalDivider`](../components/surface.md) | `thickness`, `color` |
| `Slider` | [`MochiSlider`](../components/slider.md) | `value`, `onValueChange`, `valueRange`, `steps`, `onValueChangeFinished` |
| `Slider` | [`M3Slider`](../components/m3-controls.md) | `value`、`onValueChange`、`valueRange`、`steps`、`onValueChangeFinished` 相同。M3 Expressive 原生几何（16dp 轨道、按住收窄的 4×44dp 手柄、停点、值气泡）。另有 `M3SliderState` 状态重载。 |
| `RangeSlider` | [`M3RangeSlider`](../components/m3-controls.md) | `value: ClosedFloatingPointRange<Float>` 与 `onValueChange`，其余与 `M3Slider` 相同。两手柄相互阻挡不能交叉。另有 `M3RangeSliderState` 状态重载。 |
| `TextField`, `OutlinedTextField` | [`MochiTextField`](../components/textfield.md) | `value`、`onValueChange` 保留，`leadingIcon`、`trailingIcon` 改为 `leading`、`trailing`。将 `isError` 和错误文案合为 `error: String?`，`placeholder` 用字符串。 |
| `SearchBar` | [`MochiSearchBar`](../components/navbar.md#mochisearchbar) | `query`, `onQueryChange`, `onSearch`, `onCancel` |
| `ListItem` | [`MochiListRow`](../components/list.md) | `headlineContent`、`supportingContent` 改为字符串 `title`、`subtitle`，两侧插槽改为 `leading`、`trailing`。 |
| `FilterChip` | [`MochiChip`](../components/chip.md) | `label: String`, `selected`, `onClick`, `leadingIcon` |
| `Badge`, `BadgedBox` | [`MochiBadge`, `MochiBadgedBox`](../components/badge.md) | `text` 或 `badge` 传字符串，`null` 隐藏。 |
| `AlertDialog` | [`MochiDialog`](../components/dialog.md) | `visible` 控制显隐，保留 `onDismissRequest`。`text` 改为 `message`，确认和取消按钮改为 `actions` 中的 `MochiDialogAction`。 |
| `ModalBottomSheet` | [`MochiSheet`](../components/sheet.md) | 使用 `MochiSheetState` 和 `onDismiss`。长列表放进 `MochiLazySheetScaffold`。 |
| `SnackbarHost`, `showSnackbar` | [`MochiToastHost`](../components/toast.md) | 用 `rememberMochiToastState()` 创建状态。`show` 立即替换，`showUndo` 带撤销操作，`enqueue` 排队并挂起到该条结束，返回 `Unit`。 |
| `LinearProgressIndicator` | [`MochiProgressBar`](../components/refresh.md) | `progress = { fraction }` 改为 `progress = fraction`，进度未知时省略该参数。 |
| `CircularProgressIndicator` | [`MochiProgressRing`](../components/refresh.md) | 传 `progress = fraction`，进度未知时传 `progress = null`，保留 `strokeWidth`。 |
| `TooltipBox`, `PlainTooltip` | [`MochiTooltip`](../components/tooltip.md) | 提示文案传给 `text`，锚点放在尾随插槽。 |
| `TabRow`, `Tab` | [`MochiTabRow`](../components/tab-row.md) | `tabs` 传标题列表，`selectedTabIndex` 改为 `selectedIndex`，点击回调改为 `onSelect`。 |
| `NavigationBar`, `NavigationRail` | [`MochiTabBar`](../components/tabbar.md), [`MochiNavigationRail`](../components/navigation-rail.md) | `items` 传 `MochiTabItem` 列表，`selectedIndex` 和 `onSelect` 管理选中项（`MochiNavigationRail` 默认采用 `PillPreset` 仅选中项显示文字，全部显示文字传 `preset = MochiNavigationRailDefaults.TilePreset`）。 |
| `ModalNavigationDrawer` | [`MochiSidebarLayout`](../components/sidebar.md) | `drawerState` 改为 `rememberMochiSidebarState()` 创建的 `state`，`drawerContent` 改为 `sidebar`。 |
| `Scaffold`, `TopAppBar` | [`MochiCompactTitleScaffold`, `MochiTitleBar`](../components/navbar.md) | 已有滚动容器时单用标题栏，`title` 传字符串，保留 `navigationIcon` 和 `actions`。 |
| `ripple()` | [`mochiPressIndication()`](custom-controls.md) | 传给 Foundation 的 `indication`，沿用原有的 `interactionSource`。 |
| `LoadingIndicator` | `MochiMorphIndicator` | 保留 `color`。已知进度时传 `progress = { fraction }`。 |
| `LinearWavyProgressIndicator` | [`MochiWavyProgressBar`](../components/refresh.md) | `progress` 传 `Float` 或 `null`，轨道宽度用 `strokeWidth`。 |
| `SecondaryTabRow`, `SecondaryScrollableTabRow` | [`MochiTabRow`](../components/tab-row.md) | 同上方标签页参数，横向滚动时传 `scrollable = true`。 |
| `NavigationRailItem` | [`MochiTabItem`, `MochiNavigationRailItem`](../components/navigation-rail.md) | 主目的地放入 `items: ImmutableList<MochiTabItem>`；侧栏 `footer` 底部固定操作使用 `MochiNavigationRailItem`。 |
| `NavigationDrawerItem` | `MochiSidebarItem` | `label` 改为 `title`，`icon` 改为 `leading`，保留 `selected` 和 `onClick`。 |
| `RichTooltip` | [`MochiTipPopover`](../components/popover.md) | 标题与正文传给 `title` 和 `message`，用 `visible` 和 `onVisibleChange` 控制显隐。 |
| `SingleChoiceSegmentedButtonRow` | [`MochiSegmentedControl`](../components/segmented.md) | `items` 传标题列表，选择由 `selectedIndex` 和 `onSelect` 管理。 |
| `PullToRefreshBox` | [`rememberMochiRefreshState`](../components/refresh.md) | 传入共享的 `overscroll` 和挂起回调 `onRefresh`，用 `MochiRefreshIndicator` 显示进度。 |
| `ButtonDefaults.buttonColors()`, `IconButtonDefaults.iconButtonColors()` | `MochiButtonDefaults.colors(style)` | `copy` 里将 `containerColor`、`contentColor` 改为 `container`、`content`，禁用色对应 `disabledContainer`、`disabledContent`。 |
| `lightColorScheme`, `darkColorScheme` | `ui.feice.mochi.theme` 下的同名函数 | 传入 `keyColor`、`style`、`contrastLevel` 生成配色，再用 `copy` 覆盖单个角色。 |
| `dynamicLightColorScheme`, `dynamicDarkColorScheme` | `dynamicMochiColorScheme` | 在组合内分别传 `dark = false` 和 `dark = true`，省略时跟随系统。 |

需要显示连续输出时，用 [`MochiLogView`](../components/log-view.md) 代替在 `Text` 中反复拼接整份日志。传入 `lines`，需要追踪末尾时加 `followTail = true`。

## 替换一个开关

下面的设置行保留 Material 3 的 `Text`，只把开关换成 `MochiSwitch`。选中状态和回调仍由调用方传入。

```kotlin
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.material3.MochiMaterialTheme

@Composable
fun SyncSetting(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row {
        Text("同步")
        MochiMaterialTheme {
            MochiSwitch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
```

桥接入口读取 Material 3 的 `LocalContentColor` 和 `LocalTextStyle`。委托给 Material 3 的按钮和图标按钮会在内容插槽内再次同步这两个值。插槽里的 Mochi 文字和图标因此沿用按钮当前的内容色，文字也沿用宿主的字样式。外层 Material 3 的设置保持不变。

桥接模块通过核心库的 `MochiHostTheme` 提供局部主题，并用 `MochiHostControls` 接入宿主控件。使用 Material 3 时只需调用 `MochiMaterialTheme`。可运行 [MaterialHostTest](../../../mochi-material3/src/androidUnitTest/kotlin/ui/feice/mochi/material3/MaterialHostTest.kt) 查看同屏混用和切换深浅色的例子。

## MochiMaterialTheme 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `dark` | `Boolean` | `surface.luminance() < onSurface.luminance()` | 默认按宿主色板判断。显式传入深色模式状态只改变 Mochi 的 `isDark` 标记，色板保持不变。 |
| `materials` | `MochiMaterials` | `MochiMaterials(scrollEdge = null)` | 默认关闭玻璃和滚动边缘模糊。 |
| `useMochiControls` | `Boolean` | `false` | 传 `true` 让下列控件使用 Mochi 原有的绘制和交互，仍沿用宿主主题。 |
| `content` | `@Composable () -> Unit` | 必填 | 可在同一作用域中混用两套组件。 |

## 默认委托范围

`useMochiControls = false` 时，下列控件默认委托给 Material 3。

| Mochi 控件 | 委托条件 |
|---|---|
| [`MochiButton`、`MochiIconButton`](../components/button.md) | 使用默认按压行为的实色、描边和文字样式。显式玻璃样式、栏内玻璃和自定义按压行为由 Mochi 处理。 |
| [`MochiSwitch`](../components/switch.md) | `gel`、`hapticProfile` 和 `colors.thumbShadow` 都为默认值时使用 `Switch`。 |
| [`MochiSlider`](../components/slider.md) | 与开关相同的三项保留默认值，范围跨度有限且大于零，`origin = null` 且 `detents` 为空时使用 `Slider`。支持 `steps`。 |

可点击的 [`MochiListRow` 和 `MochiListButton`](../components/list.md) 保留 Mochi 布局，用 Compose 的 `Modifier.clickable` 处理点击，按宿主的 `LocalIndication` 显示按压反馈，不再叠加 Mochi 的整行高亮。

默认在整个 `MochiMaterialTheme` 内容范围内提供 `LocalMochiReduceMotion = true` 和 `MochiShadows.None`。减弱动效只影响读取该值的 Mochi 组件，不改变 Material 3 的动画或范围外的控件。`M3Switch`、`M3Checkbox`、`M3TriStateCheckbox` 不受该强制值影响，按桥外的减弱设置（应用显式提供或系统动画开关）执行；嵌套桥时按最外层桥的桥外值执行，桥与 M3 控件之间再包 `LocalMochiReduceMotion` 的 provider 对 M3 控件无效。

要让示例中的开关使用 Mochi 交互和阴影，改用 `MochiMaterialTheme(useMochiControls = true)`。此时保留上层的 `LocalMochiReduceMotion`，包括上层已设置的 `true`。值为 `null` 时跟随系统。

## 单独开启玻璃或模糊

通过 `MochiMaterialTheme` 的 `materials` 参数配置材质，与 `useMochiControls` 分开设置。`mochiGlassMaterials()` 默认同时开启玻璃和滚动边缘模糊。

- 只开启滚动边缘模糊时，传 `MochiMaterials()`。它的 `scrollEdge` 默认为 `MochiScrollEdge.Default`。
- 只开启玻璃时，传 `mochiGlassMaterials(scrollEdge = null)`。正文按钮还要显式选用 `MochiButtonStyle.Glass` 或 `MochiButtonStyle.ProminentGlass`。没有 `controlGlass` 时分别回退为 `Tonal` 和 `Filled`。需要折射滚动内容的浮动栏须提供[背景采样源](effects.md)。
