# 工具提示

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/tooltip.md)

长按或鼠标悬停时，显示一句简短说明，适合只有图标的按钮。普通点击仍然执行按钮自己的操作。

```kotlin
import androidx.compose.runtime.Composable
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiTooltip
import ui.feice.mochi.icons.MochiLucideIcon

@Composable
fun AddCopy(onClick: () -> Unit) {
    val label = "增加一份"
    MochiTooltip(text = label) {
        MochiIconButton(onClick = onClick) {
            MochiLucideIcon("plus", contentDescription = label)
        }
    }
}
```

为图标提供 `contentDescription`，让读屏用户直接听到操作名称。提示由 Compose Foundation 管理长按语义和显示时长。锚点移出组合后提示一起关闭。控件已经有长按操作时，保留原操作，避免叠加长按提示。需要标题、关闭按钮或程序控制显隐时用 [MochiTipPopover](popover.md)。

提示优先在控件上方居中显示，空间不足时移到下方。靠近窗口边缘时提示向内移动。文字随字号换行。背景使用实色和 `MochiTheme.shapes.medium` 连续圆角，不取样玻璃背景。

## 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `text` | `String` | 必填 | 提示文字，空白时关闭提示 |
| `modifier` | `Modifier` | `Modifier` | 锚点容器的修饰符 |
| `enabled` | `Boolean` | `true` | 控制提示。内部控件的可用性由控件自身决定 |
| `colors` | `MochiTooltipColors` | `MochiTooltipDefaults.colors()` | 提示背景和文字色 |
| `content` | `@Composable () -> Unit` | 必填 | 显示提示的目标控件 |

## MochiTooltipDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `MaxWidth` | `280.dp` | 提示最大宽度，含内边距 |
| `Gap` | `6.dp` | 提示与目标控件的间距 |
| `WindowMargin` | `8.dp` | 窗口边距，空间不足时缩小 |
| `HorizontalPadding` | `12.dp` | 文字左右留白 |
| `VerticalPadding` | `8.dp` | 文字上下留白 |
| `colors().container` | `MochiTheme.colorScheme.inverseSurface` | 提示背景色 |
| `colors().content` | `MochiTheme.colorScheme.inverseOnSurface` | 提示文字色 |
