# 实色容器与分隔线

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/surface.md)

带底色和形状的基础容器，用来搭建库里没有的卡片或色块。里面的文字会自动使用合适的颜色，内边距需要自己添加。

排列设置项用[列表](list.md)。需要玻璃效果的浮动栏见[手写组件指南](../guide/custom-controls.md)。

## 用法

下面的容器整体可点。横线分隔标题与数值，竖线和较高的一列等高。各部分需要独立操作时，省略容器的 `onClick`，在子控件上分别处理点击。

```kotlin
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ui.feice.mochi.basic.MochiHorizontalDivider
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiVerticalDivider
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListDefaults

@Composable
fun StorageSummary(title: String, used: String, free: String, openDetails: () -> Unit) {
    val padding = MochiListDefaults.RowPadding
    MochiSurface(onClick = openDetails) {
        Column {
            Text(title, Modifier.padding(padding))
            MochiHorizontalDivider()
            Row(Modifier.height(IntrinsicSize.Min)) {
                Text(used, Modifier.weight(1f).padding(padding))
                MochiVerticalDivider()
                Text(free, Modifier.weight(1f).padding(padding))
            }
        }
    }
}
```

## MochiSurface

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | 作用于整个容器。 |
| `enabled` | `Boolean` | `true` | 只控制容器的 `onClick`。禁用时整块按 `MochiDefaults.DisabledAlpha` 淡化。子控件的可用状态单独设置。 |
| `shape` | `Shape` | `MochiSurfaceDefaults.shape()` | 裁切底色、按压反馈和内容。 |
| `color` | `Color` | `MochiSurfaceDefaults.color()` | 容器底色。 |
| `contentColor` | `Color` | `MochiSurfaceDefaults.contentColor(color)` | 向子树提供的前景色。自定义底色可显式指定配对文字色。 |
| `onClick` | `(() -> Unit)?` | `null` | 传入后应用 `44.dp` 最小点击热区（`MochiSurfaceDefaults.MinSize`）、按钮语义、`mochiPressIndication` 与同心键盘焦点环（`mochiFocusRing(shape)`）。留空时不添加点击处理。 |
| `content` | `@Composable BoxScope.() -> Unit` | 必填 | 用 `Column` 或 `Row` 排列多个子项。 |

## MochiHorizontalDivider / MochiVerticalDivider

横线占满可用宽度，竖线占满可用高度。长轴没有上限时，用 `Modifier.width` 或 `Modifier.height` 指定长度。给分隔线的 `modifier` 加内边距可以缩短两端。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | 控制长度和缩进。 |
| `thickness` | `Dp` | `MochiDividerDefaults.Thickness` | 线宽，至少一个物理像素。 |
| `color` | `Color` | `MochiDividerDefaults.color()` | 线条颜色。 |

## 默认值

| 名称 | 值 | 说明 |
|---|---|---|
| `MochiSurfaceDefaults.MinSize` | `44.dp` | 可点击容器的最小宽高，受父布局约束。 |
| `MochiSurfaceDefaults.shape()` | `MochiTheme.shapes.large` | 默认 圆角。 |
| `MochiSurfaceDefaults.color()` | `MochiTheme.colorScheme.surface` | 主题表面色。 |
| `MochiSurfaceDefaults.contentColor(color)` | 对应的前景色 | 根据底色选择合适的文字颜色。底色不是主题颜色时，沿用外层的文字颜色 |
| `MochiDividerDefaults.Thickness` | `Dp.Hairline` | 一个物理像素。 |
| `MochiDividerDefaults.color()` | `MochiListDefaults.colors().divider` | 随列表外观变化。 |
