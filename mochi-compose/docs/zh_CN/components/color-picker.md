# 颜色选择

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/color-picker.md)

让用户选择颜色。

- 选任意颜色，例如画笔或标签颜色：`MochiColorWell` 是一个圆形按钮，点击后打开选色面板 `MochiColorPickerSheet`。
- 选应用的主题色：`MochiSeedPalette` 显示一排色块，每个色块预览由它生成的几种搭配。

## 预设色与粘贴色值

页面持有 `MochiSheetState` 时，用 `Modifier.mochiSheetBackdrop(sheet)` 让背景跟随面板缩放。传给 `MochiColorWell` 的 `presets` 固定在最近使用的颜色前。两组去重后共显示至多 8 色。点原色与现色的对比块可还原。

粘贴 `0x800A84FF` 和 `#0A84FF80` 得到相同的半透明蓝色。只有 `0x` 开头的八位值把透明度放在开头。禁用透明度时保留 RGB。

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.picker.MochiColorWell

val sheet = rememberMochiSheetState()
var accent by remember { mutableStateOf(Color(0xFF0A84FF)) }
MochiColorWell(
    state = sheet,
    color = accent,
    onColorChange = { accent = it },
    presets = listOf(Color(0xFF0A84FF), Color(0xFF248A3D)),
)
```

## 基本用法

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.picker.MochiColorPickerSheet
import ui.feice.mochi.picker.MochiColorWell

// 列表行尾色块（内置面板与最近使用记录）
var accent by remember { mutableStateOf(Color(0xFF0A84FF)) }
MochiListSection {
    MochiListRow(
        title = "强调色",
        trailing = {
            MochiColorWell(
                color = accent,
                onColorChange = { accent = it },
                title = "强调色",
            )
        },
    )
}

// 自行管理面板开关与最近使用列表
val sheetState = rememberMochiSheetState(
    detents = listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large),
    initial = MochiSheetDetent.Large,
)
MochiColorPickerSheet(
    state = sheetState,
    color = accent,
    onColorChange = { accent = it },
    title = "强调色",
)
```

## 莫奈色板

`MochiSeedPalette` 用来选择应用的主题色。每个色块按当前的 `PaletteStyle` 预览生成的颜色：上半部分是主色，下面两块是辅助色和第三色。

```kotlin
import androidx.compose.runtime.remember
import ui.feice.mochi.picker.MochiSeedPalette
import ui.feice.mochi.theme.ThemeController

val controller = remember { ThemeController() }

MochiSeedPalette(
    selected = controller.keyColor,
    onSelect = { controller.keyColor = it },
    style = controller.paletteStyle,
)
```

色块会根据宽度自动换行。选中的色块外圈有一道圆环。切换后，整个页面的颜色会平滑过渡，见[主题](../guide/theme.md)。

`custom = true` 时，最后会多一个彩色圆环，点击后可以选任意颜色。关闭选色面板后才会调用 `onSelect`，没有改动就不会调用。`selected` 不在 `seeds` 里时，选中的是这个自定义色块；传 `null` 表示都没有选中，例如正在使用壁纸颜色。只需要一个色块时用 `MochiSeedSwatch`。

## 参数

### `MochiColorWell`

圆形的颜色按钮，点击后打开选色面板。面板关闭后，选过的颜色会加入最近使用，最多保留 8 个。需要让下面的页面配合缩小时，自己创建 `state` 并传给 `Modifier.mochiSheetBackdrop(state)`。用 `presets` 提供固定的预设颜色。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiSheetState` | 内部 `Medium` / `Large`（初始 `Large`） | 可选重载：由页面持有面板状态以便接入 `mochiSheetBackdrop`。 |
| `color` | `Color` | 必填 | 当前选中的颜色。 |
| `onColorChange` | `(Color) -> Unit` | 必填 | 颜色变更回调。 |
| `modifier` | `Modifier` | `Modifier` | 修饰符。 |
| `title` | `String` | 本地化的「颜色」 | 选色面板顶栏标题及色块无障碍说明。 |
| `supportsAlpha` | `Boolean` | `true` | 是否在面板中显示不透明度滑块并支持透明通道十六进制输入。 |
| `size` | `Dp` | `MochiColorPickerDefaults.WellSize` | 色块视觉直径。 |
| `presets` | `List<Color>` | `emptyList()` | 可选重载（配合 `state`）：固定排在最近使用颜色之前的预设色列表。 |

### `MochiColorPickerSheet`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiSheetState` | 必填 | 控制底部面板显隐与档位的状态对象。 |
| `color` | `Color` | 必填 | 当前颜色。 |
| `onColorChange` | `(Color) -> Unit` | 必填 | 颜色变更回调。 |
| `modifier` | `Modifier` | `Modifier` | 修饰符。 |
| `title` | `String` | 本地化的「颜色」 | 面板顶栏标题。 |
| `supportsAlpha` | `Boolean` | `true` | 是否显示不透明度渐变滑块（`0%..100%`）并支持 8 位 `#RRGGBBAA` 输入。 |
| `recents` | `List<Color>` | `emptyList()` | 底部横向滚动展示的最近使用颜色列表（最多取前 `MochiColorPickerDefaults.RecentCount` 项）。 |
| `onDismiss` | `() -> Unit` | `{}` | 面板收起后的回调。 |

### `MochiSeedPalette`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `selected` | `Color?` | 必填 | 当前选中的种子色；不在 `seeds` 中时归入末尾自定义色块，为 `null` 时全部未选中。 |
| `onSelect` | `(Color) -> Unit` | 必填 | 选定新种子色（或修改后的自定义面板关闭提交）后的回调。 |
| `modifier` | `Modifier` | `Modifier` | 修饰符。 |
| `seeds` | `ImmutableList<Color>` | `MochiSeedPaletteDefaults.Seeds` | 预设种子色列表。 |
| `style` | `PaletteStyle` | `PaletteStyle.TonalSpot` | 生成色块三色预览所用的取色风格，应与 `ThemeController.paletteStyle` 保持一致。 |
| `custom` | `Boolean` | `true` | 是否在末尾追加打开选色面板的自定义色块。 |
| `swatchSize` | `Dp` | `MochiSeedPaletteDefaults.SwatchSize` | 单个色块的直径。 |

### `MochiSeedSwatch`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `seed` | `Color?` | 必填 | 种子色；为 `null` 时绘制彩虹圆盘与白色加号图标。 |
| `selected` | `Boolean` | 必填 | 是否处于选中状态。 |
| `onClick` | `() -> Unit` | 必填 | 点击回调。 |
| `modifier` | `Modifier` | `Modifier` | 修饰符（需通过 `Modifier.size(...)` 指定宽高）。 |
| `style` | `PaletteStyle` | `PaletteStyle.TonalSpot` | 预览三色圆盘所用的取色风格。 |
| `rainbow` | `Boolean` | `false` | 为 `true` 时外环始终绘制彩虹渐变环（用于自定义色块入口）。 |

## 默认值

| 名称 | 值 | 说明 |
|---|---|---|
| `MochiColorPickerDefaults.WellSize` | `28.dp` | `MochiColorWell` 默认视觉直径（最小触控热区 `44.dp`）。 |
| `MochiColorPickerDefaults.RecentCount` | `8` | 最近使用颜色最多保留并展示的数量。 |
| `MochiSeedPaletteDefaults.SwatchSize` | `52.dp` | 莫奈色板单个色块的默认直径。 |
| `MochiSeedPaletteDefaults.MinGap` | `12.dp` | 莫奈色板相邻色块之间的最小水平间距。 |
| `MochiSeedPaletteDefaults.Seeds` | 10 个预设 `Color` | 色相均匀分布的 10 个默认主题种子色。 |

## 选色面板模式、连续色彩会话与色域映射

面板提供三种选色方式，可以随时切换，当前颜色不会丢失。调成黑、白或灰色后再调回来，色相也会保留。

1. **网格**：从 120 个常用颜色里点选，也可以按住滑动查看。
2. **色谱**：通过二级分段选择器切换五种色彩空间，外层不裁切高对比度同心游标与浮起预览圆盘，底部配实时渐变滑块调节第三维：
   - **HSB**（默认）：横向是饱和度，纵向是明度，滑块调整色相。
   - **HSL**：横轴色相（`0°..360°`），纵轴亮度（上白下黑），滑块调节饱和度（`0%..100%`）。
   - **HCT**（Material 色相/彩度/色调）：横轴色相，纵轴色调 Tone（上 `100` 下 `0`），滑块调节彩度（`0..150`）。
   - **Lab**：横轴 `a`（左绿右红），纵轴 `b`（上黄下蓝），滑块调节明度 `L`（`0..100`）。
   - **LCH**：横轴色相，纵轴明度 `L`（上 `100` 下 `0`），滑块调节彩度 `C`（`0..150`）。

超出屏幕能显示范围的颜色，会显示为最接近的颜色。
3. **滑块**：按 RGB 或 HSB 分别调整，拖动时显示准确数值。

面板底部可以调整不透明度，对比原来的颜色和当前颜色（点左半边恢复原来的颜色），也可以直接输入 `#RRGGBB`、`#RRGGBBAA` 或 `0xAARRGGBB`。下方是预设颜色和最近使用的颜色。
