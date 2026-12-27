# 选择卡片与缩小预览

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/select-frame.md)

可以单选的预览卡片，适合选择主题、壁纸或布局。

- `MochiSelectFrame`：卡片外框，选中时外圈亮起。
- `MochiMiniature`：把真实界面缩小显示在卡片里。
- `MochiSelectionCheck`：放在卡片下方的勾选标记。

预览里有玻璃或模糊、又放在长列表里时，用 `MochiPrerendered` 包住预览，滚动会更流畅。

## 基本用法

```kotlin
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiMiniature
import ui.feice.mochi.basic.MochiSelectFrame
import ui.feice.mochi.basic.MochiSelectionCheck
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiPrerendered

Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
    options.forEach { option ->
        val isSelected = option == currentOption
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MochiSelectFrame(
                selected = isSelected,
                onClick = { currentOption = option },
                modifier = Modifier.width(84.dp).aspectRatio(0.56f),
                cornerRadius = 20.dp,
            ) {
                MochiPrerendered(key = option.id) {
                    MochiTheme(colors = option.colorScheme) {
                        MochiMiniature(scale = 0.5f) {
                            SettingsPreviewScreen()
                        }
                    }
                }
            }
            Text(option.label)
            MochiSelectionCheck(selected = isSelected)
        }
    }
}
```

## 参数

### `MochiSelectFrame`

单选预览卡片的外框。里面可以放真实的按钮和开关，它们不会响应点击，点击只会选中这张卡片。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `selected` | `Boolean` | 必填 | 当前卡片是否处于选中状态。 |
| `onClick` | `() -> Unit` | 必填 | 点击卡片时的回调。 |
| `modifier` | `Modifier` | `Modifier` | 修饰符（通常在此指定卡片宽度与宽高比）。 |
| `cornerRadius` | `Dp` | `MochiSelectFrameDefaults.CornerRadius` | 外圈描边的连续圆角半径；内部预览区域按 `MochiRoundedRectangle((cornerRadius - Gap).coerceAtLeast(0.dp))` 同心裁剪。 |
| `content` | `@Composable () -> Unit` | 必填 | 卡片内部展示的预览内容。 |

### `MochiSelectionCheck`

置于选择卡片与文字标签下方的圆形勾选指示器。切换状态时通过 `MochiBlurCrossfade`（`MochiBlurTransitions.Appear`）模糊过渡。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `selected` | `Boolean` | 必填 | 为 `true` 时显示 `primary` 实心圆与 `16.dp` 的 `onPrimary` 对勾；为 `false` 时显示 `1.5.dp` 宽的 `outlineVariant` 空心圆环。 |
| `modifier` | `Modifier` | `Modifier` | 修饰符。 |

### `MochiMiniature`

按 `scale` 把真实界面整体缩小显示，字号、圆角和间距保持原来的比例。外层需要有确定的宽高。套一层 `MochiTheme` 可以预览其他主题。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `scale` | `Float` | 必填 | 缩放系数（取值范围 `(0f, 1f]`，例如 `0.5f` 表示将两倍尺寸的真实界面缩放到当前框内）。 |
| `modifier` | `Modifier` | `Modifier` | 修饰符。 |
| `content` | `@Composable () -> Unit` | 必填 | 按真实尺寸编写的界面内容。单独使用（未放入 `MochiSelectFrame`）时内部控件仍会接收触摸事件。 |

### `MochiPrerendered`

位于 `ui.feice.mochi.utils` 包。将 `content` 正常录制绘制若干帧并等待 `settleMillis`（若在懒加载列表中尚未滚入屏幕、图层宽高为 `0`，则挂起等待首次上屏绘制完成），随后导出为静态 `ImageBitmap`；此后仅绘制该位图，释放原组合树并省去液态玻璃与模糊着色器的每帧开销。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `key` | `Any` | 必填 | 主题颜色、深浅模式等会影响预览的内容。它变化时重新生成图片 |
| `modifier` | `Modifier` | `Modifier` | 修饰符。 |
| `settleMillis` | `Long` | `250L` | 经过初始 4 帧后额外等待的稳定毫秒数，确保背景录制与入场动画收敛后再截图。 |
| `content` | `@Composable BoxScope.() -> Unit` | 必填 | 需要预渲染固化的静态预览内容。截图完成后位图保持静态，不响应后续动画或交互，动态或可交互区域不要使用。 |

## 默认值

| 名称 | 值 | 说明 |
|---|---|---|
| `MochiSelectFrameDefaults.CornerRadius` | `22.dp` | `MochiSelectFrame` 外圈描边的默认连续圆角半径。 |
| `MochiSelectFrameDefaults.Gap` | `6.dp` | 外圈描边与内部预览裁剪框之间的同心内缩间距。 |
| `MochiSelectFrameDefaults.CheckSize` | `24.dp` | `MochiSelectionCheck` 勾选圆的直径。 |

## 几何与动效细节

### 缩放与描边过渡

选中的卡片略微放大，外框变粗并显示主题主色。

### 同心圆角与外部标签

选项名称和 `MochiSelectionCheck` 放在 `MochiSelectFrame` 下面，不要放进卡片里。
