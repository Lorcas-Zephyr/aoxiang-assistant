# MochiIntensitySlider

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/intensity-slider.md)

调整强弱程度的滑块，适合推理强度、效果强度这类「越往右越强」的设置。接近最大时会出现流动的光效。可以连续调整，也可以分成几档。

音量、亮度等普通数值用[滑块](slider.md)。

## 基本用法

```kotlin
import kotlin.math.roundToInt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiIntensitySlider
import ui.feice.mochi.icons.MochiLucideIcon

// 无级连续调节（带两端图标与 0.5 默认吸附点）
var power by remember { mutableFloatStateOf(0.5f) }
MochiIntensitySlider(
    value = power,
    onValueChange = { power = it },
    startIcon = { tint -> MochiLucideIcon("sparkles", size = 18.dp, tint = tint) },
    endIcon = { tint -> MochiLucideIcon("zap", size = 18.dp, tint = tint) },
)

// 离散分档：共 5 档，value 取值为 档位索引 / 4f
var level by remember { mutableIntStateOf(1) }
MochiIntensitySlider(
    value = level / 4f,
    onValueChange = { level = (it * 4).roundToInt() },
    stops = 5,
)
```

## 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `value` | `Float` | 必填 | 当前强度值（范围 `0f..1f`）；分档模式下落在 `i / (stops - 1f)` |
| `onValueChange` | `(Float) -> Unit` | 必填 | 数值变更回调，点击与拖拽过程中实时触发 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 是否启用；为 `false` 时透明度降为 `0.4f`、停止响应手势并暂停高强度帧动画 |
| `stops` | `Int` | `0` | 离散档位数；`0` 表示无级调节，`>= 2` 表示含两端在内的总档位数 |
| `detent` | `Float?` | `0.5f` | 无级模式下的刻度与磁性吸附点；传 `null` 关闭吸附 |
| `colors` | `MochiIntensitySliderColors` | `MochiIntensitySliderDefaults.colors()` | 轨道、内描边、低值填充、高值蓝/紫渐变、旋钮、刻度与两端图标配色 |
| `startIcon` | `(@Composable (Color) -> Unit)?` | `null` | 轨道左侧图标槽位，回调参数为建议图标颜色 `colors.icon` |
| `endIcon` | `(@Composable (Color) -> Unit)?` | `null` | 轨道右侧图标槽位，回调参数为建议图标颜色 `colors.icon` |

## 默认值

`MochiIntensitySliderDefaults` 常量与尺寸定义如下：

| 名称 | 值 | 说明 |
|---|---|---|
| `Height` | `32.dp` | 组件整体高度（为旋钮按压放大与阴影预留上下空间） |
| `TrackHeight` | `24.dp` | 胶囊轨道高度 |
| `ThumbSize` | `28.dp` | 圆形旋钮直径（上下各超出轨道 `2dp`） |
| `ThumbInset` | `13.dp` | 取值为 `0f` 与 `1f` 时旋钮中心距轨道两端的内缩距离 |
| `TickSize` | `4.dp` | 刻度圆点直径 |
| `IconSpacing` | `12.dp` | 两端图标与轨道之间的水平间距 |
| `HighFrom` | `0.5f` | 高强度视觉效果开始渐显的阈值 |
| `colors(...)` | `MochiIntensitySliderColors` | 创建强度滑条配色实例 |

### MochiIntensitySliderColors

通过 `MochiIntensitySliderDefaults.colors(...)` 获取实例：

| 名称 | 默认值 | 说明 |
|---|---|---|
| `track` | `MochiTheme.colorScheme.onSurface.copy(alpha = 0.1f)` | 胶囊轨道静止底色 |
| `trackBorder` | `MochiTheme.colorScheme.onSurface.copy(alpha = 0.06f)` | 轨道 `0.5.dp` 内描边颜色 |
| `fill` | `MochiTheme.colorScheme.primary` | 低强度区间的填充段颜色 |
| `highBlue` | `Color(0xFF339CFF)` | 高强度流动渐变与爆散粒子的蓝端颜色 |
| `highPurple` | 浅色 `Color(0xFF924FF7)` / 深色 `Color(0xFFAD7BF9)` | 高强度流动渐变与满格爆散粒子的紫端颜色 |
| `thumb` | `Color.White` | 静止状态下的 `28.dp` 圆形旋钮填充颜色 |
| `thumbBorder` | 浅色 `Color.Black.copy(alpha = 0.15f)` / 深色 `Color.Black.copy(alpha = 0.2f)` | 旋钮 `0.5.dp` 描边颜色 |
| `tickOn` | `Color.White.copy(alpha = 0.3f)` | 已越过的档位或吸附点刻度圆点颜色 |
| `tickOff` | `MochiTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)` | 未越过的档位或吸附点刻度圆点颜色 |
| `icon` | `MochiTheme.colorScheme.onSurfaceVariant` | 传给 `startIcon` 与 `endIcon` 的建议着色 |

高强度渐变的 `highBlue` 与 `highPurple` 固定采用表达强度的语义色，不随主题品牌色变化，可通过 `MochiIntensitySliderDefaults.colors(highBlue = ..., highPurple = ...)` 覆盖。

## 外观

- 分档时每一档显示一个圆点，连续调整时只在 `detent` 的位置显示。

## 高强度视觉效果

当 `value` 超过 `MochiIntensitySliderDefaults.HighFrom`（`0.5f`）时，高强度视觉层按 `smoothstep(0.5f, 1f, value)` 连续增强（Codex 原版仅在最高档显示，Mochi 扩展为按数值渐进过渡）：

- **蓝紫流光场**：12 个高斯色团按独立频率游走，叠加动态细微噪点后，以 W3C `luminosity` 混合模式合成在横向蓝紫基底渐变之上。数值由 `0.5f` 以下向上越过阈值时，流光场在 `2s` 内从右向左羽化揭开。
- **漂移星点与刻度淡出**：14 颗发光白点在填充段内缓慢漂移，数值越接近 `1f` 点亮的星点越多；同时轨道刻度点渐隐并缩小至 `0.75×`。
- **满格粒子爆散**：数值首次到达最右端满格时，从旋钮中心向外爆散 16 颗蓝紫渐变粒子（持续 `0.62s`）。

## 动画生命周期与降级

- 光效只在数值大于 `0.5f`、组件可用并且看得见时播放，其他时候不会耗电。
- **减弱动态效果**：开启减弱动态（`mochiReduceMotion()`，含 `LocalMochiReduceMotion`、系统无障碍减弱动态效果或动画时长缩放为 `0`）时，高值渐变固定停留在第 `0` 帧，不运行逐帧循环，也不触发揭开过渡与满格爆散粒子。
- Skiko 用 SkSL 绘制动态流光场。AndroidX 在 API 33+ 默认使用 AGSL。API 23–32 上，设备支持 OpenGL ES 3 且 `MochiGraphics.glslEnabled` 开启时使用 GLSL，否则使用静态蓝紫渐变。两种路径都保留漂移星点和粒子效果。

## 交互与无障碍

- **点击与拖拽**：点击、外部更新与分档切换使用 `Control` 弹簧，连续改档时保留速度。无级拖动时旋钮直接跟手。按住时用 `PressDown` 放大至 `32/28` 倍，松手用 `PressRelease` 回弹。
- **磁性吸附与触觉反馈**：无级模式下经过 `detent` 或抵达两端端点时触发轻刻度触感，并在 `detent` 两侧 `2.5%` 行程内提供磁性吸附；分档模式下每次切换档位都会触发轻刻度触感。
- **无障碍语义**：对外暴露 `0f..1f` 范围的进度条语义并支持 `setProgress` 调节；分档模式下同步报告中间步数 `stops - 2`。
