# MochiSlider

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/slider.md)

拖动来调整数值，适合音量、亮度这类不需要精确数字的设置。

- `MochiSlider`：普通横向滑块。
- `MochiVerticalSlider`：竖向滑块，适合均衡器。
- `MochiStepSlider`：在几个固定档位里选一个。
- 放在列表卡片里：`MochiListSliderRow`。

需要准确的整数时用[步进器](stepper.md)，表示强弱程度时用[强度滑块](intensity-slider.md)。

## 竖向音量

`MochiVerticalSlider` 向上拖动增大，向下减小。默认宽 44dp、高 180dp，可用 `Modifier.height` 改长度。起点、吸附、刻度和无障碍调节与横向滑块共用。多个声道并排时给每条标明名称。

```kotlin
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import ui.feice.mochi.basic.MochiVerticalSlider

MochiVerticalSlider(
    value = volume,
    onValueChange = { volume = it },
    modifier = Modifier.semantics { contentDescription = channelName },
)
```

## 基本用法

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ui.feice.mochi.basic.MochiSlider

var volume by remember { mutableFloatStateOf(0.5f) }
MochiSlider(
    value = volume,
    onValueChange = { volume = it },
)

// 0..100 范围，分成 5 格（中间 4 个刻度点）
var level by remember { mutableFloatStateOf(40f) }
MochiSlider(
    value = level,
    onValueChange = { level = it },
    valueRange = 0f..100f,
    steps = 4,
)
```

## 交互与几何细节

- 轨道与上下的文字左右对齐，圆钮不会超出两端。
- 手指按在任何位置都可以拖动，圆钮不会突然跳过去。上下滑动仍然滚动页面。
- 默认使用主题主色。用 `colors` 修改单个滑块，用 `LocalMochiControlPalette` 统一修改。

## 中点填充与吸附点

```kotlin
// 从中性原点 0f 向两侧双向填充
MochiSlider(
    value = balance,
    onValueChange = { balance = it },
    valueRange = -50f..50f,
    origin = 0f,
)

// 连续滑块在指定位置设置磁性吸附点
MochiSlider(
    value = zoom,
    onValueChange = { zoom = it },
    detents = listOf(0.5f, 0.75f),
)
```

- **等分刻度（`steps > 0`）**：在两端与中间绘制小圆点并将取值吸附到刻度上，每越过一格触发轻刻度触感。旋钮行程两端各内缩半个旋钮宽度，第 `i` 个刻度中心位于 `ThumbWidth / 2 + i × (width - ThumbWidth) / (steps + 1)`，在滑块下方排列刻度标签时按此公式对齐。
- **起点（`origin`）**：填充从 `origin` 开始，而不是从最左边开始，适合色温、左右声道这类中间是零的设置。经过起点时会轻轻振动。
- **吸附点（`detents`）**：在指定的位置显示刻度，拖到附近会自动停住并轻轻振动，适合标出默认值。`MochiListSliderRow` 也支持。

## 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `value` | `Float` | 必填 | 当前数值 |
| `onValueChange` | `(Float) -> Unit` | 必填 | 数值变更回调 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 是否启用；为 `false` 时透明度降为 `0.4f` 且不响应手势 |
| `valueRange` | `ClosedFloatingPointRange<Float>` | `0f..1f` | 数值范围 |
| `steps` | `Int` | `0` | 两端之间的中间刻度数；`0` 表示无级连续调节 |
| `origin` | `Float?` | `null` | 激活轨道的填充起点（中性值）；为 `null` 时从左端开始填充 |
| `detents` | `List<Float>` | `emptyList()` | `steps == 0` 时的磁性吸附值列表 |
| `onValueChangeFinished` | `(() -> Unit)?` | `null` | 拖拽结束松手时的回调 |
| `colors` | `MochiSliderColors` | `MochiSliderDefaults.colors()` | 激活轨道、未激活轨道、旋钮、阴影与刻度配色 |
| `gel` | `Float` | `0.6f` | 快速拖动时的旋钮果冻拉伸系数，`0f` 关闭形变 |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | 触觉反馈配置 |

## MochiSliderDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `ThumbWidth` | `38.dp` | 旋钮宽度；两端刻度内缩量为 `ThumbWidth / 2` |
| `MaxStretch` | `10.dp` | 拖出两端时整条滑块的最大橡皮筋拉伸距离 |
| `DetentPull` | `0.025f` | `detents` 磁性吸附半径占总行程的比例 |

`MochiSliderDefaults.colors(...)` 默认采用 `activeTrack = MochiTheme.colorScheme.primary`、`inactiveTrack = MochiDefaults.controlTrack()`、`thumb = MochiDefaults.sliderThumb()`、`thumbShadow = MochiTheme.colorScheme.shadow` 与 `tick = MochiTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)`。

## MochiVerticalSliderDefaults

`MochiVerticalSlider` 的参数与 `MochiSlider` 相同，数值从下往上增大：

| 名称 | 值 | 说明 |
|---|---|---|
| `Width` | `44.dp` | 纵向滑块的默认触控宽度 |
| `Height` | `180.dp` | 纵向滑块的默认轨道总高度；可通过 `Modifier.height(...)` 覆盖 |

## MochiStepSlider

加粗胶囊形态的离散分档滑条，适用于在少量固定档位之间选择（如推理强度、画质档位）。

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ui.feice.mochi.basic.MochiStepSlider

var effort by remember { mutableIntStateOf(1) }
MochiStepSlider(
    value = effort,
    onValueChange = { effort = it },
    count = 3,
)
```

### 交互与几何细节

- **同心三层结构**：外层为实色胶囊容器（高 `56dp`，默认无外阴影），内层主色填充段从左端铺至旋钮右缘（四周内缩 `Padding` `8dp`），白色圆形旋钮嵌在填充段右端并留出 `ThumbRing`（`4dp`）宽的主色外圈；外胶囊、填充段与旋钮三者同心。
- 每一档显示一个圆点。点击可以直接选中最近的一档，拖动时每经过一档就调用一次 `onValueChange`。
- **档位文案搭配**：需要展示当前档位名称时，可在滑条上方放置标题行，右侧档位名称使用主题主色，用 `MochiBlurText` 在切换时模糊过渡。

### MochiStepSlider 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `value` | `Int` | 必填 | 当前选中档位索引（范围 `0 until count`） |
| `onValueChange` | `(Int) -> Unit` | 必填 | 档位变更回调 |
| `count` | `Int` | 必填 | 总档位数（至少为 `2`） |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 是否启用；为 `false` 时透明度降为 `0.4f` 且不响应手势 |
| `colors` | `MochiStepSliderColors` | `MochiStepSliderDefaults.colors()` | 外容器、填充段、旋钮及已过/未过刻度点配色 |

### MochiStepSliderDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `Height` | `56.dp` | 组件整体高度 |
| `Padding` | `8.dp` | 外胶囊与内部填充段之间的四周同心内边距 |
| `ThumbRing` | `4.dp` | 旋钮外围露出的填充色圆环宽度 |

`MochiStepSliderDefaults.colors(...)` 默认采用 `container = MochiDefaults.groupedContainer()`、`fill = MochiTheme.colorScheme.primary`、`thumb = Color.White`、`tick = MochiTheme.colorScheme.onSurface.copy(alpha = 0.18f)` 与 `tickOnFill = Color.White.copy(alpha = 0.28f)`。
