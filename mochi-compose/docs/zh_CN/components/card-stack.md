# 堆叠卡片

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/card-stack.md)

把同一组通知或卡片叠在一起，点一下展开成列表，适合通知较多但不想占满屏幕的地方。

收起时能看到第一张卡片，下方露出后面卡片的边缘。展开后顶部有标题和「收起」按钮。卡片一直需要全部显示时，直接用[列表](list.md)。

## 基本用法

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiCardStack
import ui.feice.mochi.basic.Text

val notifications = remember {
    mutableStateListOf("设计评审改至 15:30", "包裹已投递至南门快递柜", "夜间增量备份已完成")
}
var expanded by rememberSaveable { mutableStateOf(false) }

MochiCardStack(
    items = notifications.toImmutableList(),
    expanded = expanded,
    onExpandedChange = { expanded = it },
    title = "通知中心",
    collapseLabel = "收起",
    onCardClick = { item -> openNotification(item) },
    onDismiss = { item -> notifications.remove(item) },
    onDismissAll = {
        notifications.clear()
        expanded = false
    },
) { item ->
    Text(item)
}
```

## 参数与默认值

### `MochiCardStack`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `items` | `ImmutableList<T>` | 必填 | 卡片数据列表，索引 `0` 为最顶层卡片；列表为空时占位高度为 `0`。 |
| `expanded` | `Boolean` | 必填 | 当前是否处于竖向展开态（`false` 为折叠堆叠态，`true` 为展开列表态）。 |
| `onExpandedChange` | `(Boolean) -> Unit` | 必填 | 点击折叠堆叠请求展开（`true`）或点击默认「收起」胶囊请求折回（`false`）时的回调。 |
| `modifier` | `Modifier` | `Modifier` | 作用于堆叠外层容器的修饰符。 |
| `enabled` | `Boolean` | `true` | 是否启用点击展开/收起、单卡点击与横向滑动移除手势。 |
| `key` | `((item: T) -> Any)?` | `null` | 每项数据的稳定唯一键提取函数，用于追踪顶部新卡进场与单卡滑删补位；为 `null` 时使用数据项自身作为键。 |
| `title` | `String?` | `null` | 展开态默认顶部分组标题文本；为 `null` 时仅在右侧显示「收起」胶囊按钮。 |
| `collapseLabel` | `String` | `"收起"` | 展开态默认右侧收起胶囊按钮的文字。 |
| `onCardClick` | `((item: T) -> Unit)?` | `null` | 展开态下轻点单张卡片时的回调。 |
| `onDismiss` | `((item: T) -> Unit)?` | `null` | 展开态横滑移除单张卡片时的回调；折叠态横滑且未提供 `onDismissAll` 时回退对顶层卡片触发该回调。 |
| `onDismissAll` | `(() -> Unit)?` | `null` | 折叠态整组横向滑出清除时的回调；未提供时回退对顶卡调用 `onDismiss`。 |
| `colors` | `MochiCardStackColors` | `MochiCardStackDefaults.colors()` | 卡片表面、后层叠边、分组标题与收起按钮配色。 |
| `cornerRadius` | `Dp` | `MochiCardStackDefaults.CornerRadius` | 卡片表面的圆角半径。 |
| `maxVisibleBackCards` | `Int` | `MochiCardStackDefaults.MaxVisibleBackCards` | 折叠态顶卡后方最多露出的后层卡片数量。 |
| `peekOffset` | `Dp` | `MochiCardStackDefaults.PeekOffset` | 折叠态每层可见后卡自上一层底边向下露出的叠边高度。 |
| `cardSpacing` | `Dp` | `MochiCardStackDefaults.CardSpacing` | 展开态相邻两张卡片之间的垂直间距。 |
| `headerSpacing` | `Dp` | `MochiCardStackDefaults.HeaderSpacing` | 展开态顶部分组标题行与首张卡片之间的垂直间距。 |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | 横滑越过移除阈值与确认清除时的触觉反馈策略。 |
| `header` | `(@Composable (onCollapse: () -> Unit) -> Unit)?` | `null` | 可选的展开态顶部自定义头部插槽，参数传入收起回调 `onCollapse`；为 `null` 时使用内置标题与紧凑「收起」胶囊按钮。 |
| `content` | `@Composable (item: T) -> Unit` | 必填 | 单张卡片的内容插槽，自动通过 `LocalContentColor` 下发 `colors.contentColor`。 |

### `MochiCardStackDefaults` 与 `MochiCardStackColors`

几何与交互常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `MaxVisibleBackCards` | `2` | 折叠态顶卡后方最多露出的后层卡片数（共 3 层可见，更深层隐藏于末层位置且不透明度为 `0`）。 |
| `ScaleStep` | `0.05f` | 收起时，每往后一层卡片缩小的比例 |
| `BackAlphaStep` | `0f` | 收起时，每往后一层卡片变淡的程度。`0f` 表示不变淡 |
| `PeekOffset` | `9.dp` | 收起时，每张后面的卡片在下方露出的高度 |
| `CardSpacing` | `10.dp` | 展开态下相邻两张卡片之间的垂直间距。 |
| `HeaderSpacing` | `10.dp` | 展开态下顶部分组标题行与首张卡片之间的垂直间距。 |
| `CornerRadius` | `26.dp` | 卡片默认 圆角半径（与分组列表卡片 `MochiListDefaults.SectionCorner` 一致）。 |
| `CollapseButtonHeight` | `32.dp` | 展开态默认「收起」胶囊按钮的视觉高度（触摸热区自动外扩至不少于 `44.dp`）。 |
| `CollapseButtonPadding` | `PaddingValues(horizontal = 14.dp, vertical = 4.dp)` | 展开态默认「收起」胶囊按钮的内容内边距。 |
| `DismissThresholdFraction` | `0.36f` | 横向拖动触发移除的位移占卡片宽度比例阈值。 |
| `DismissVelocityThreshold` | `480.dp` | 横向快甩触发移除的每秒位移速度阈值。 |
| `PressScale` | `0.97f` | 按压卡片时的轻微下沉缩放比例。 |
| `PressFollow` | `3.dp` | 按压卡片时的跟手形变最大偏移。 |

`MochiCardStackDefaults.colors(...)` 参数（返回不可变类 `MochiCardStackColors`，支持 `copy(...)`）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `containerColor` | `Color` | `MochiDefaults.groupedContainer()` | 顶层卡片及展开态各卡片的实色表面底色（位于 `MochiSheet` 内时自动跟随 `LocalMochiElevated` 抬升一档）。 |
| `contentColor` | `Color` | `MochiTheme.colorScheme.onSurface` | 卡片内容的默认前景色。 |
| `backContainerColor` | `Color` | 在 `containerColor` 上叠加柔和暗化（浅色 `8%` 黑、深色 `34%` 黑） | 折叠态最深可见后层卡片的表面底色，保持当前主题表面色相并拉开前后层边界。 |
| `headerTitleColor` | `Color` | `MochiTheme.colorScheme.onSurface` | 展开态顶部分组标题文字颜色。 |
| `collapseContainerColor` | `Color` | `MochiDefaults.fill()` | 展开态右侧紧凑「收起」胶囊按钮的背景色。 |
| `collapseContentColor` | `Color` | `MochiTheme.colorScheme.onSurface` | 展开态右侧紧凑「收起」胶囊按钮的前景色。 |
| `glowColor` | `Color` | 浅色 `28%` 白 / 深色 `18%` 白 | 按压卡片时的指尖柔光颜色。 |

## 几何、动效与手势

### 折叠叠边与不等高测量

- **高度不同的卡片**：每张卡片可以有不同高度。收起时，比第一张更高的卡片会被裁到第一张的高度，不会从上方露出来。
- **展开和收起**：组件自己处理高度动画，外层不要再加 `animateContentSize` 或 `mochiAnimateHeight`。动画途中可以再次点击反向。

### 横滑清除、新卡进场与无障碍

- **滑动移除**：展开时左右滑动一张卡片会调用 `onDismiss`，收起时滑动会移除整组并调用 `onDismissAll`；没有传 `onDismissAll` 时只移除第一张。两个回调都不传就不能移除。
- **新卡片**：在列表开头插入新卡片时，会自动播放出现动画。收起时，被遮住的卡片不会被读屏读到。
