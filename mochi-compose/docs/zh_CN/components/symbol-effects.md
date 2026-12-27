# 符号效果

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/symbol-effects.md)

让图标动起来，用来回应操作或表示状态。

- 收藏后弹一下、来消息时晃一下：`Modifier.mochiSymbolEffect` 加 `trigger`，播放一次。
- 录音、同步期间持续播放：`Modifier.mochiSymbolEffect` 加 `isActive`。
- 切换图标或显示隐藏时带过渡：`MochiSymbol`。
- 信号强度这类逐层亮起的图标：`MochiVariableColorSymbol`。

持续播放的效果只用来表示真实状态，不要当作装饰。

## 基本用法

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import ui.feice.mochi.effect.symbol.MochiSymbol
import ui.feice.mochi.effect.symbol.MochiSymbolEffect
import ui.feice.mochi.effect.symbol.MochiSymbolReplaceStyle
import ui.feice.mochi.effect.symbol.mochiSymbolEffect
import ui.feice.mochi.icons.rememberMochiLucideIcon

var unreadCount by remember { mutableIntStateOf(0) }
var isRecording by remember { mutableStateOf(false) }
var muted by remember { mutableStateOf(false) }

// 1. 离散触发：绕铃铛顶部摇晃一次（首次组合不播放）
val bell = rememberMochiLucideIcon("bell")
if (bell != null) {
    MochiSymbol(
        imageVector = bell,
        contentDescription = "通知",
        modifier = Modifier.mochiSymbolEffect(
            effect = MochiSymbolEffect.Wiggle(),
            trigger = unreadCount.takeIf { it > 0 },
            transformOrigin = TransformOrigin(0.5f, 0.1f),
        ),
    )
}

// 2. 持续状态：仅在录音进行期间呼吸脉冲，停止后平滑归位
val mic = rememberMochiLucideIcon("mic")
if (mic != null) {
    MochiSymbol(
        imageVector = mic,
        contentDescription = "录音中",
        modifier = Modifier.mochiSymbolEffect(
            effect = MochiSymbolEffect.Breathe(pulse = true),
            isActive = isRecording,
        ),
    )
}

// 3. 原位替换与固定占位显隐
val speaker = rememberMochiLucideIcon(if (muted) "volume-x" else "volume-2")
if (speaker != null) {
    MochiSymbol(
        imageVector = speaker,
        contentDescription = if (muted) "已静音" else "音量开启",
        replace = MochiSymbolReplaceStyle.DownUp,
    )
}
```

分层矢量可变颜色（`MochiVariableColorSymbol`）：

```kotlin
import kotlinx.collections.immutable.ImmutableList
import androidx.compose.ui.graphics.vector.ImageVector
import ui.feice.mochi.effect.symbol.MochiVariableColorStyle
import ui.feice.mochi.effect.symbol.MochiVariableColorSymbol

MochiVariableColorSymbol(
    layers = wifiLayers, // 按点亮顺序排列的同尺寸、同视口 ImageVector 列表
    contentDescription = "无线信号",
    value = signalStrength,
    isActive = isSearching,
    style = MochiVariableColorStyle(cumulative = true, reversing = true),
)
```

## 效果与过渡机制

### `MochiSymbolEffect` 类型一览

| 效果 | 离散模式（`trigger`） | 持续状态模式（`isActive`） |
|---|---|---|
| `Bounce(direction: MochiSymbolBounceDirection = Up)` | `Up` 先微压扁再弹起放大并上抬后落回；`Down` 快速下压下沉再按弹性弹簧弹回。 | 不适用（仅实现 `MochiDiscreteSymbolEffect`）。 |
| `Wiggle(direction: MochiSymbolWiggleDirection = Clockwise)` | 朝指定方向（`Left`、`Right`、`Forward`、`Backward`、`Up`、`Down` 平移，或 `Clockwise`、`CounterClockwise` 旋转）摆动两个衰减来回后停稳；`Forward` / `Backward` 自动跟随 RTL 阅读方向。 | 不适用（仅实现 `MochiDiscreteSymbolEffect`）。 |
| `Rotate(direction: MochiSymbolRotateDirection = Clockwise)` | 旋转一圈后停下 | 持续旋转，关闭后转完当前一圈再停下 |
| `Scale(direction: MochiSymbolScaleDirection = Up)` | 放大或缩小后恢复 | 保持放大或缩小，关闭后恢复 |
| `Pulse` | 透明度按余弦曲线降至 `PulseMinAlpha` 再恢复一次。 | `isActive = true` 期间周期性明暗起伏，关闭时回到完全不透明。 |
| `Breathe(pulse: Boolean = false)` | 缓慢放大至 `BreatheScale` 再缩回一次；`pulse = true` 时透明度同步降至 `BreatheMinAlpha`。 | `isActive = true` 期间周期性呼吸起伏，关闭时回到静止。 |

- **连点衔接与防堆积**：离散效果播放途中若 `trigger` 再次变为新值，当前周期已接近静止（偏差小于 `2%`）时直接从头重播；正处于动作峰值阶段时，排在当前周期结束后再补播一次 `options.repeatCount` 遍。这样不会从半空跳回起点，快速连点也不会积压队列。
- **状态驱动原则**：持续状态效果（`MochiIndefiniteSymbolEffect`）用于表示正在进行的业务状态（如录音中、同步中、后台索引），不要常驻开启当装饰。运行中直接切换为另一种 `MochiIndefiniteSymbolEffect` 时，从当前尺寸或包络接续。
- **隐藏后是否保留位置**：`MochiSymbol` 隐藏后仍占用原来的空间，旁边的内容不会移动。`MochiSymbolVisibility` 会收起空间，旁边的内容会移过来。
- **替换样式（`MochiSymbolReplaceStyle`）**：`DownUp`（默认，旧图标缩小模糊淡出、新图标从小长出）、`UpUp`（旧图标放大淡出、新图标从小长出）、`OffUp`（旧图标立即移除、新图标从小长出）与 `Magic`（委托 `MochiMorphIcon` 执行轮廓配对逐笔变形）。
- **减弱动态效果**：弹跳和旋转会改为轻微的明暗变化，切换图标不再带动画。`MochiVariableColorSymbol` 不受影响。

## 参数

### `Modifier.mochiSymbolEffect`（离散触发）

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `effect` | `MochiDiscreteSymbolEffect` | 必填 | 要播放的离散符号效果（`Bounce`、`Wiggle`、`Rotate`、`Scale`、`Pulse`、`Breathe`）。 |
| `trigger` | `Any?` | 必填 | 每次变为新的非 `null` 且非 `false` 值时触发播放；首次组合不会触发。 |
| `options` | `MochiSymbolEffectOptions` | `MochiSymbolEffectOptions.Default` | 单次触发的连播遍数与速度倍率。 |
| `transformOrigin` | `TransformOrigin` | `TransformOrigin.Center` | 缩放与旋转的变换原点（例如摇铃可传 `TransformOrigin(0.5f, 0.1f)`）。 |

### `Modifier.mochiSymbolEffect`（持续状态）

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `effect` | `MochiIndefiniteSymbolEffect` | 必填 | 要运行的持续状态效果（`Rotate`、`Scale`、`Pulse`、`Breathe`）。 |
| `isActive` | `Boolean` | 必填 | 为 `true` 期间持续运行，变为 `false` 时从当前进度回到静止；同时支持离散与状态的效果建议显式写出 `isActive =`。 |
| `options` | `MochiSymbolEffectOptions` | `MochiSymbolEffectOptions.Default` | 播放选项（持续状态仅读取 `speed`，忽略 `repeatCount`）。 |
| `transformOrigin` | `TransformOrigin` | `TransformOrigin.Center` | 缩放与旋转的变换原点。 |

### `MochiSymbolEffectOptions`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `repeatCount` | `Int` | `1` | 离散效果单次触发连续播放的遍数（最小按 `1` 处理）；持续状态效果忽略该参数。 |
| `speed` | `Float` | `1f` | 动画速度倍率（如 `2f` 为两倍速），仅缩短周期时长，不改变变换幅度。 |

### `MochiSymbol`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `imageVector` | `ImageVector` | 必填 | 当前显示的矢量图标；切换为新实例时按 `replace` 原位过渡。 |
| `contentDescription` | `String?` | 必填 | 无障碍读屏文本；纯装饰或旁侧已有文字说明时传 `null`。 |
| `modifier` | `Modifier` | `Modifier` | 修饰符（可挂载 `mochiSymbolEffect`）。 |
| `tint` | `Color` | `LocalContentColor.current` | 图标着色；传 `Color.Unspecified` 保留矢量自身颜色。 |
| `size` | `Dp` | `MochiSymbolDefaults.Size` | 图标与固定槽位的宽高边长。 |
| `visible` | `Boolean` | `true` | 是否显示图标；隐藏时保留 `size` 布局槽位不移动相邻元素。 |
| `replace` | `MochiSymbolReplaceStyle` | `MochiSymbolReplaceStyle.DownUp` | `imageVector` 变更时的替换过渡方式。 |
| `appear` | `MochiSymbolScaleDirection` | `MochiSymbolScaleDirection.Up` | `visible` 变为 `true` 时的入场缩放方向（`Up` 从小长出，`Down` 从大缩回）。 |
| `disappear` | `MochiSymbolScaleDirection` | `MochiSymbolScaleDirection.Down` | `visible` 变为 `false` 时的退场缩放方向（`Down` 缩小淡去，`Up` 放大淡去）。 |

### `MochiSymbolVisibility`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `visible` | `Boolean` | 必填 | 内容是否可见；占位尺寸随显隐进度在 `0` 与内容大小之间过渡。 |
| `modifier` | `Modifier` | `Modifier` | 修饰符。 |
| `appear` | `MochiSymbolScaleDirection` | `MochiSymbolScaleDirection.Up` | 出现时的缩放方向。 |
| `disappear` | `MochiSymbolScaleDirection` | `MochiSymbolScaleDirection.Down` | 消失时的缩放方向。 |
| `size` | `Dp` | `MochiSymbolDefaults.Size` | 用于换算完全隐去时模糊半径（`size * BlurFraction`）的参考图标边长。 |
| `content` | `@Composable () -> Unit` | 必填 | 参与显隐过渡的内容插槽。 |

### `MochiVariableColorSymbol` 与 `MochiVariableColorStyle`

`MochiVariableColorSymbol` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `layers` | `ImmutableList<ImageVector>` | 必填 | 按点亮顺序叠放的分层矢量列表；各层须具备相同的尺寸与视口坐标系。 |
| `contentDescription` | `String?` | 必填 | 无障碍读屏文本；纯装饰时传 `null`。 |
| `modifier` | `Modifier` | `Modifier` | 修饰符。 |
| `tint` | `Color` | `LocalContentColor.current` | 各层统一着色；传 `Color.Unspecified` 保留矢量自身颜色。 |
| `size` | `Dp` | `MochiSymbolDefaults.Size` | 画布宽高边长。 |
| `value` | `Float` | `1f` | 静止时的信号或进度强度（`0f..1f`），满足 `value > i.toFloat() / layers.size` 的层保持点亮。 |
| `trigger` | `Any?` | `null` | 变为新的非 `null` 且非 `false` 值时按 `style` 点亮一遍（首次组合与 `isActive = true` 期间忽略）。 |
| `isActive` | `Boolean` | `false` | 为 `true` 期间循环点亮各层，变为 `false` 时过渡回 `value` 对应的静止状态。 |
| `style` | `MochiVariableColorStyle` | `MochiVariableColorStyle()` | 逐层或累积、单向或往返以及未亮层显隐配置。 |
| `options` | `MochiSymbolEffectOptions` | `MochiSymbolEffectOptions.Default` | 单次触发连播遍数与速度倍率。 |

`MochiVariableColorStyle` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `cumulative` | `Boolean` | `false` | `false` 为逐层移动点亮（iterative，每次仅亮一层）；`true` 为逐层累积点亮（cumulative）。 |
| `reversing` | `Boolean` | `false` | 为 `true` 时点亮至末层后按原路反向暗回；为 `false` 时单向走完后复位。 |
| `hideInactiveLayers` | `Boolean` | `false` | 为 `true` 时未点亮的层完全透明（`0f`）；为 `false` 时保留 `InactiveAlpha` 半透明底色。 |

### `MochiSymbolDefaults` 过渡工厂函数

要在 `MochiBlurVisibility` 或 `MochiBlurCrossfade` 里使用相同的动画，用 `MochiSymbolDefaults.visibilityTransition(...)` 和 `replaceTransition(...)`：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `appear` | `MochiSymbolScaleDirection` | `MochiSymbolScaleDirection.Up` | `visibilityTransition` 参数：入场缩放方向。 |
| `disappear` | `MochiSymbolScaleDirection` | `MochiSymbolScaleDirection.Down` | `visibilityTransition` 参数：退场缩放方向。 |
| `style` | `MochiSymbolReplaceStyle` | `MochiSymbolReplaceStyle.DownUp` | `replaceTransition` 参数：替换过渡样式（传入 `Magic` 时按 `DownUp` 返回模糊配置）。 |
| `size` | `Dp` | `MochiSymbolDefaults.Size` | 计算峰值模糊半径的参考图标边长。 |

## 默认值

### `MochiSymbolEffectDefaults`

| 名称 | 值 | 说明 |
|---|---|---|
| `BounceUpSquash` | `0.88f` | `Bounce(Up)` 起跳前先下压到的缩放比例。 |
| `BounceUpPeak` | `1.1f` | `Bounce(Up)` 弹起时的峰值缩放比例。 |
| `BounceLift` | `0.5f` | `Bounce(Up)` 弹起时向上平移高度占超出原尺寸比例的系数。 |
| `BounceDownDepth` | `0.8f` | `Bounce(Down)` 向下按压到的最小缩放比例。 |
| `BounceSink` | `0.25f` | `Bounce(Down)` 按压时向下沉落高度占缩小比例的系数。 |
| `WiggleDurationMillis` | `700` | 单次 `Wiggle` 摆动两个衰减来回的总时长（毫秒）。 |
| `WiggleOffset` | `0.12f` | 平移类 `Wiggle` 第一峰相对于内容宽或高的最大偏移比例。 |
| `WiggleAngle` | `15f` | 旋转类 `Wiggle` 第一峰的最大摆动角度（度）。 |
| `RotateResponseMillis` | `700` | 旋转一圈的快慢，单位是毫秒 |
| `RotatePeriodMillis` | `1000` | 持续状态 `Rotate` 匀速旋转一周的周期时长（毫秒）。 |
| `ScaleUp` | `1.2f` | `Scale(Up)` 的放大目标比例。 |
| `ScaleDown` | `0.8f` | `Scale(Down)` 的缩小目标比例。 |
| `PulseMinAlpha` | `0.35f` | `Pulse` 在波谷处的最低不透明度。 |
| `PulsePeriodMillis` | `1000` | `Pulse` 一次明暗起伏的周期时长（毫秒）。 |
| `BreatheScale` | `1.08f` | `Breathe` 在波峰处的最大缩放比例。 |
| `BreatheMinAlpha` | `0.55f` | `Breathe(pulse = true)` 在波谷处的最低不透明度。 |
| `BreathePeriodMillis` | `1600` | `Breathe` 一次呼吸起伏的周期时长（毫秒）。 |
| `ReducedDip` | `0.45f` | 开启减弱动态效果时，离散效果退化为透明度下潜的最大幅度。 |
| `ReducedDipMillis` | `300` | 开启减弱动态效果时，单次透明度下潜起伏的总时长（毫秒）。 |

### `MochiSymbolDefaults` 与 `MochiVariableColorDefaults`

| 名称 | 值 | 说明 |
|---|---|---|
| `MochiSymbolDefaults.Size` | `24.dp` | `MochiSymbol`、`MochiSymbolVisibility` 与 `MochiVariableColorSymbol` 的默认边长。 |
| `MochiSymbolDefaults.BlurFraction` | `0.2f` | 显隐与替换完全隐去时的模糊半径占 `size` 的比例（`24.dp` 对应 `4.8.dp`）。 |
| `MochiSymbolDefaults.SmallScale` | `0.5f` | 显隐过渡中从小长出或缩小淡去的端点缩放比例。 |
| `MochiSymbolDefaults.LargeScale` | `1.35f` | 显隐或 `UpUp` 替换中从大缩回或放大淡去的端点缩放比例。 |
| `MochiSymbolDefaults.ReplaceScale` | `0.6f` | 替换过渡中新图标长出（及 `DownUp` 旧图标退场）的端点缩放比例。 |
| `MochiVariableColorDefaults.StepMillis` | `200` | 可变颜色每推进一层的基准步进时长（毫秒）。 |
| `MochiVariableColorDefaults.InactiveAlpha` | `0.3f` | `hideInactiveLayers = false` 时未点亮图层的默认不透明度。 |
