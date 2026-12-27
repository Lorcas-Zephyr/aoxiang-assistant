# 分段选择器

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/segmented.md)

从两到五个短选项里选一个，切换后立即生效，例如「日、周、月」。所有选项始终可见，也可以拖着选中块滑动选择。

选项更多或文字较长时，用[标签](chip.md)或[下拉菜单](dropdown.md)。切换页面里的内容也可以用[页内标签](tab-row.md)。

## 基本用法

```kotlin
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSegmentedDefaults

var selected by remember { mutableIntStateOf(0) }

MochiSegmentedControl(
    selectedIndex = selected,
    onSelect = { selected = it },
    items = persistentListOf("日", "周", "月", "年"),
    modifier = Modifier.fillMaxWidth(),
)

// 紧凑列表参数行中可收窄为自适应宽度并调低高度
MochiSegmentedControl(
    selectedIndex = unitIndex,
    onSelect = { unitIndex = it },
    items = persistentListOf("摄氏", "华氏"),
    behavior = MochiSegmentedDefaults.behavior(height = 32.dp),
)
```

## 参数

### MochiSegmentedControl

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `selectedIndex` | `Int` | 必填 | 当前选中段的下标（自动钳制在 `0..items.lastIndex` 范围内；`items` 为空时不渲染） |
| `onSelect` | `(Int) -> Unit` | 必填 | 选中项变更回调 |
| `items` | `ImmutableList<String>` | 必填 | 各段单行文案列表 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 是否可用；为 `false` 时整体不透明度降至 `0.4f`（`MochiDefaults.DisabledAlpha`）并关闭手势输入 |
| `colors` | `MochiSegmentedColors` | `MochiSegmentedDefaults.colors()` | 轨道、滑块、选中文字与未选中文字配色 |
| `behavior` | `MochiSegmentedBehavior` | `MochiSegmentedDefaults.behavior()` | 高度、文字左右内边距、果冻拉伸、拖尾系数、按压放大与触感反馈配置 |

### MochiSegmentedBehavior

通过 `MochiSegmentedDefaults.behavior(...)` 创建：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `height` | `Dp` | `36.dp` | 胶囊轨道高度（设置行内紧凑排布可使用 `32.dp`） |
| `segmentPadding` | `Dp` | `14.dp` | 未指定固定宽度时每段文字左右两侧的最小内边距 |
| `gel` | `Float` | `0.6f` | 滑块移动过程中的果冻形变与拉长变薄强度；传 `0f` 关闭 |
| `trail` | `Float` | `0.55f` | 滑块移动时后沿滞后比例（`0f..1f`）；传 `0f` 关闭拖尾并切换为按速度对称果冻拉伸 |
| `pressScale` | `Float` | `1.14f` | 按住当前选中滑块时的放大倍数，滑块纵向会轻微胀出轨道上下缘 |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | 点选切换与按住滑选经过分段时的触感反馈档位 |

### MochiSegmentedColors

通过 `MochiSegmentedDefaults.colors(...)` 创建：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `track` | `Color` | `MochiSegmentedDefaults.trackColor()` | 胶囊轨道的不透明底色 |
| `thumb` | `Color` | 浅色 `surfaceContainerLowest` / 深色 `surfaceBright` | 抬升选中滑块的填充色 |
| `selectedContent` | `Color` | `onSurface` | 选中段的文字颜色 |
| `content` | `Color` | `onSurface` | 未选中的文字颜色，默认与选中的相同，用粗细区分 |
| `shadow` | `Color` | `Color.Transparent` | 兼容保留字段（分段滑块不绘制投影，传入值不生效） |

## 默认值

`MochiSegmentedDefaults` 提供以下方法：

| 名称 | 值 | 说明 |
|---|---|---|
| `trackColor()` | `Color` | 将系统填充色（`MochiDefaults.fill()`）预合成至分组底色（深色）或 `surfaceContainer`（浅色）之上，生成放在卡片、面板、玻璃或网页上方都不透底的统一灰色轨道 |
| `colors(...)` | `MochiSegmentedColors` | 基于当前 `MochiTheme.colorScheme` 生成分段选择器配色 |
| `behavior(...)` | `MochiSegmentedBehavior` | 创建尺寸、弹性形变与触感参数实例 |

## 交互与几何细节

- **轻点切换与单胶囊拖尾**：轻点未选中段时，按住期间该段文字不透明度降至 `0.55f`；在轨道有效范围内抬手触发轻震并驱动滑块滑向目标段，滑出轨道外抬手则取消切换。当 `trail > 0f` 时，滑块前沿跟随目标位置、后沿落在滞后位置上，整块连成单条拉长且略微收窄的胶囊，到达目标段后收回，全程保持单一轮廓而不会在中间鼓起。
- 按住选中的一段可以左右拖动，经过每一段都会轻轻振动。
- **字重连续过渡**：分段文案采用 `footnote` 字阶，普通态与 `FontWeight.SemiBold` 加粗态双层叠放，不透明度随滑块实时位置连续交叉过渡，滑块经过时文字粗细与颜色随之变化。
- 每一段宽度相同。传入 `Modifier.fillMaxWidth()` 时铺满，否则按最长的文字决定宽度。
