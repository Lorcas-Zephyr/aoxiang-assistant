# M3 控件

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/m3-controls.md)

- `M3Switch`：Material 3 风格的开关，切换后立即生效。
- `M3Checkbox`：Material 3 风格的勾选框，从一组选项里选多个。
- `M3TriStateCheckbox`：一组选项的「全选」，可以表示只选了一部分。
- `M3Slider`：Material 3 风格的滑块，在连续或离散的区间里取一个值。
- `M3RangeSlider`：Material 3 风格的范围滑块，用两个手柄圈出一段范围。

这组组件在 `mochi-material3` 模块里，包名 `ui.feice.mochi.material3`。它们按 Material 3 的几何绘制（52×32 开关轨道、会变大小的拇指、G2 圆角盒、16dp 滑块轨道配 4×44dp 手柄），组件本身不调用 Material 3 的控件，配色读自 `MochiTheme.colorScheme` 的同名角色。需要 Material 3 的外观与动效时使用；不需要 M3 形变时用 [`MochiSwitch`](switch.md) 家族或 [`MochiSlider`](slider.md)。

## 基本用法

开关状态由调用方保存。点击或按住拇指横向拖动都会回调新值，把新值写回 `checked` 后开关才会停在新位置：

<!-- snippet: m3-switch -->
```kotlin
var wifi by rememberSaveable { mutableStateOf(true) }

M3Switch(
    checked = wifi,
    onCheckedChange = { wifi = it },
)
```

带图标的重载把 `thumbContent` 放在尾随插槽（通常是选中侧的打勾，边长 `M3SwitchDefaults.IconSize`）。图标只在选中侧显示（Material 3 的 `Switch` 关闭时也能放图标），随选中以模糊过渡进出；拇指大小与无图标时一致（未选中 16dp、选中 24dp）。

## 交互与配色细节

- **点击与拖动**：点击后直接切换；按住拇指可以横向拖动，拇指逐帧跟手，松手时按越过中点或甩动方向用 Mochi 弹簧结算到一侧，拖动越过中点有轻震提示。纵向拖动会交还给外层滚动容器。
- **滑动**：切换时拇指加速滑过去，冲过终点时把轨道也往外带一点，再一起软软地弹回。滑得快时沿运动方向略微拉长并带一点模糊，停下后是正圆。中途反向会接着当前速度走。系统关闭动画时直接到位。
- **拖出两端**：拖到头继续往外拖，整个开关会跟着被拉过去并拉长，越远越拉不动，松手弹回。轨道、拇指和图标一起变形，边距始终均匀。旁边最好留出约 8dp 空位，也不要把它放进会裁切的窄容器。
- **按住**：拇指变大，手指处亮起与其他 Mochi 控件相同的高光，跟着手指移动，不会照到轨道外面。
- **颜色随位置插值**：轨道、拇指与图标的颜色在滑过中段时换成另一侧的配色；未选中时轨道带 2dp `outline` 描边，滑向选中侧时描边淡出。配色取自 M3 同名角色；未选中拇指默认取 `outline`，个别主题里它与轨道色对比不足（拇指融进轨道）时自动改用 `onSurfaceVariant`；选中与未选中图标对比不足时分别改用 `primary` 与 `onSurface`。禁用色按 M3 透明度规则推导。
- **禁用**：整体换成 M3 禁用配色（灰阶），不再响应交互。
- 放在 `MochiListRow` 的 `trailing` 里时，`onCheckedChange` 传 `null`，点击交给整行处理。

## 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `checked` | `Boolean` | 必填 | 当前开关状态 |
| `onCheckedChange` | `((Boolean) -> Unit)?` | 必填 | 状态变更回调；传 `null` 时仅展示状态、不响应手势 |
| `thumbContent` | `(@Composable () -> Unit)?` | 尾随插槽 | 仅图标重载有；拇指中心的内容，应为单色，传 `null` 时无图标 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 是否启用；为 `false` 时使用 M3 禁用配色且不响应交互 |
| `colors` | `M3SwitchColors` | `M3SwitchDefaults.colors()` | 启用与禁用、选中与未选中的轨道、拇指、描边与图标配色 |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | 切换时的震动方式 |

## M3SwitchDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `TrackWidth` / `TrackHeight` | `52.dp` / `32.dp` | 轨道尺寸 |
| `UncheckedThumbSize` | `16.dp` | 未选中拇指直径 |
| `CheckedThumbSize` | `24.dp` | 选中拇指直径 |
| `PressedThumbSize` | `28.dp` | 选中时按住的拇指直径，未选中时为 `24.dp` |
| `StateLayerSize` | `40.dp` | 已废弃，不再绘制圆形按压层 |
| `TrackOutlineWidth` | `2.dp` | 未选中轨道描边宽度 |
| `IconSize` | `16.dp` | 拇指内图标边长 |
| `TouchHeight` | `44.dp` | 独立开关的最小触控高度 |

## M3Checkbox

Material 3 的 18dp 方盒勾选框，圆角以 G2 连续曲线绘制。切换时框体先压扁再用回弹弹簧冲回（不超出原尺寸），对勾从一半大小描画进入、以回弹弹簧到位；取消时先轻微回顶再加速缩出，标记整体以模糊过渡进出。只能选一个时用 [`MochiRadioButton`](radio-button.md)。

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ui.feice.mochi.material3.M3Checkbox

var dontAskAgain by rememberSaveable { mutableStateOf(false) }

M3Checkbox(
    checked = dontAskAgain,
    onCheckedChange = { dontAskAgain = it },
)
```

### M3Checkbox 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `checked` | `Boolean` | 必填 | 当前勾选状态 |
| `onCheckedChange` | `((Boolean) -> Unit)?` | 必填 | 状态变更回调；传 `null` 时仅绘制，点击交给外层 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 是否启用；为 `false` 时使用 M3 禁用配色且不响应交互 |
| `colors` | `M3CheckboxColors` | `M3CheckboxDefaults.colors()` | 盒子、描边与对勾在各状态下的配色 |

## M3TriStateCheckbox

用一个盒子表示一组选项的选择：未选时是空心描边盒，部分选中时是居中横线，全选时是打勾。横线与对勾之间以回弹弹簧形变，框体同样压扁回弹，盒子与描边颜色保持不变。

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.ui.state.ToggleableState
import ui.feice.mochi.material3.M3TriStateCheckbox

@Composable
fun SelectAllFiles(total: Int, selected: Int, onSelectAll: (Boolean) -> Unit) {
    val state = when (selected) {
        0 -> ToggleableState.Off
        total -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }
    M3TriStateCheckbox(
        state = state,
        onClick = { onSelectAll(state != ToggleableState.On) },
        enabled = total > 0,
    )
}
```

### M3TriStateCheckbox 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `ToggleableState` | 必填 | `Off` 未选，`Indeterminate` 部分选中，`On` 全选 |
| `onClick` | `(() -> Unit)?` | 必填 | 调用方决定下一步选择；传 `null` 时仅绘制标记 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 禁用时不响应操作，保留勾选状态 |
| `colors` | `M3CheckboxColors` | `M3CheckboxDefaults.colors()` | 与 `M3Checkbox` 共用配色 |

### M3CheckboxDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `Size` | `18.dp` | 盒子边长 |
| `CornerRadius` | `2.dp` | 盒子圆角半径（G2 连续曲线） |
| `StrokeWidth` | `2.dp` | 描边与对勾线宽 |
| `TouchSize` | `44.dp` | 独立操作时的最小触控区域 |

## M3Slider

M3 Expressive 的滑块：16dp 全圆角轨道、4×44dp 手柄、手柄与轨道之间留间隙、两端有停点（`steps` 生效时有 4dp 刻度点）。点按轨道，手柄带着一点过冲弹簧跳到触点；从手柄起拖是相对跟手，不打断微调，从轨道上起拖则手柄直接跟到手指下；拖动中手柄一直跟手，松手就停在原地，不会带着惯性冲出去，滑得快时略微拉长并带一点横向模糊；拖出两端，整条轨道被软软拉走，松手弹回。设了 `steps` 时拖动中手柄照样跟手，松手才跳到最近的刻度，回调值始终落在刻度上。按住时手柄收窄到 2dp，上方浮出当前值气泡。系统关闭动画时全部直接到位。

连续取值时手柄到达两端各震一次，步进取值时每越过一条刻度震一次。组件总高固定 84dp：底部 44dp 是手柄区，上方留给值气泡，不要再给它加高度约束。无障碍服务读到的是一个可调节的进度条，可以直接写入目标值。

<!-- snippet: m3-slider -->
```kotlin
var volume by rememberSaveable { mutableFloatStateOf(0.6f) }

M3Slider(
    value = volume,
    onValueChange = { volume = it },
)
```

### M3Slider 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `value` | `Float` | 必填 | 当前值，超出 `valueRange` 时按收进区间后的值显示 |
| `onValueChange` | `(Float) -> Unit` | 必填 | 取值回调 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 为 `false` 时使用 M3 禁用配色且不响应交互 |
| `valueRange` | `ClosedFloatingPointRange<Float>` | `0f..1f` | 取值区间，两端必须是有限数 |
| `steps` | `Int` | `0` | 区间内的步进刻度数；值始终落在刻度上，拖动中手柄跟手，松手才跳到最近刻度 |
| `onValueChangeFinished` | `(() -> Unit)?` | `null` | 一次点按（含点在手柄上）或拖动结束时调用一次 |
| `colors` | `M3SliderColors` | `M3SliderDefaults.colors()` | 轨道、手柄、停点与值气泡的各状态配色 |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | 越过步进刻度或到达两端时的震动方式 |

也可以把状态交给 `rememberM3SliderState` 保存，再写成 `M3Slider(state)`。转屏后数值会保留。

## M3RangeSlider

同一条轨道上的两个手柄，用来圈出一段范围。触点靠近哪个手柄就动哪个，重合或距离相近时按拖动方向定夺，点按则取较近的一只（等距取起点手柄）；两个手柄相互阻挡不能交叉，但可以贴在一起表示等值范围，弹簧过冲时也贴在对方身上，不会飞过去。弹簧、越界软弹、松手不惯性冲出与值气泡的行为与 `M3Slider` 一致，每只手柄只按自己的速度拉长和模糊，拖动一只时另一只保持清晰。无障碍服务读到两个可调节节点，各对应一只手柄，写入的值不能越过另一只。

```kotlin
var priceStart by rememberSaveable { mutableFloatStateOf(20f) }
var priceEnd by rememberSaveable { mutableFloatStateOf(80f) }

M3RangeSlider(
    value = priceStart..priceEnd,
    onValueChange = {
        priceStart = it.start
        priceEnd = it.endInclusive
    },
    valueRange = 0f..100f,
)
```

### M3RangeSlider 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `value` | `ClosedFloatingPointRange<Float>` | 必填 | 当前范围，两个端点必须是有限数；超出 `valueRange` 的端点按收进区间后的值显示，写反时自动对调 |
| `onValueChange` | `(ClosedFloatingPointRange<Float>) -> Unit` | 必填 | 范围回调 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 为 `false` 时使用 M3 禁用配色且不响应交互 |
| `valueRange` | `ClosedFloatingPointRange<Float>` | `0f..1f` | 取值区间，两端必须是有限数 |
| `steps` | `Int` | `0` | 区间内的步进刻度数；值始终落在刻度上，拖动中手柄跟手，松手才跳到最近刻度 |
| `onValueChangeFinished` | `(() -> Unit)?` | `null` | 一次点按（含点在手柄上）或拖动结束时调用一次 |
| `colors` | `M3SliderColors` | `M3SliderDefaults.colors()` | 与 `M3Slider` 共用 |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | 越过步进刻度或到达两端时的震动方式 |

也可以把状态交给 `rememberM3RangeSliderState` 保存，再写成 `M3RangeSlider(state)`。转屏后范围会保留。

### M3SliderDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `TrackHeight` | `16.dp` | 轨道高度 |
| `HandleWidth` | `4.dp` | 手柄宽度，按住时收窄到 `PressedHandleWidth` |
| `PressedHandleWidth` | `2.dp` | 按住时的手柄宽度 |
| `HandleHeight` | `44.dp` | 手柄高度 |
| `HandleGap` | `6.dp` | 手柄与两侧轨道段之间的间隙（每侧） |
| `TrackInsideCornerRadius` | `2.dp` | 轨道段朝向手柄间隙一侧的圆角半径，外端为全圆角 |
| `StopIndicatorSize` | `4.dp` | 端部停点与步进刻度圆点的直径 |
| `ValueIndicatorBottomSpace` | `12.dp` | 值气泡底边与手柄顶边之间的距离 |
| `ValueIndicatorCornerRadius` | `4.dp` | 值气泡的圆角半径（G2 连续） |
| `ValueIndicatorHorizontalPadding` / `ValueIndicatorVerticalPadding` | `8.dp` / `4.dp` | 值气泡文字的内边距 |

`colors()` 里的停点与所在轨道形成对比：激活段上取未激活轨道色，未激活段上取激活轨道色；禁用色按 M3 的透明度规则叠在表面色上。
