# 按钮

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/button.md)

按钮用来触发一个操作。`MochiButton` 显示文字，`MochiIconButton` 只显示图标。

## 最小用法

<!-- snippet: button -->
```kotlin
MochiButton(onClick = { save() }) {
    Text("保存音轨")
}
```

## 说明

需要显示下载进度时用 `MochiDownloadButton`，顶栏里用 `MochiBarButton` 系列，返回用 `MochiBackButton`。

按下时按钮会略微放大并发光。手指拖出按钮再松手，不会触发点击。放进 `MochiButtonGroup` 后，按下的按钮会和旁边同类按钮连在一起。

在可以滚动的页面里，开始滚动后点击会自动取消。设置 `yieldToScroll = true` 时，手指移动一点就取消点击，适合横向滑动列表里的按钮。

按钮是纯色还是玻璃由 `MochiButtonStyle` 决定：`Filled`、`Tonal`、`Outlined`、`Text` 是纯色，`ProminentGlass` 和 `Glass` 是玻璃。主题没有开启玻璃时，后两种会自动变成 `Filled` 和 `Tonal`。顶栏按钮跟随主题，不需要设置。

## 选型与页面构图

在页面中摆放按钮时，按操作语义与视觉重心选择尺寸和形态，避免把所有动作都写成「前缀图标 + 文字」或拉满整行的双胶囊：

| 场景 | 推荐组件与形态 | 设计要点 |
|---|---|---|
| 页面内单一高频主操作（播放 / 暂停、开始录音、快门、投屏连接） | `MochiHeroIconButton`（默认 `64.dp` `IconSizeLarge`、`Filled`，全屏舞台可传 `72.dp` `IconSizeHero`） | 大圆纯图标按钮作为视觉锚点，直接排在页面背景上；两侧辅助操作用 `48.dp`（`IconSize`）或 `36.dp`（`IconSizeSmall`）纯图标按钮，拉开主次尺寸 |
| 悬浮在滚动内容上方的主操作（收件箱新建、相簿添加） | `MochiFloatingActionButton`（默认 `56.dp` `FloatingActionSize`） | 置于 `MochiToolbarScaffold` 的 `toolbar` 插槽中，开启控件玻璃时实时折射下方滚动内容，纯色外观下自动绘制浮起双层阴影 |
| 图形含义通用的单个动作（关闭、添加、发送、分享、刷新、收藏） | `MochiIconButton`（默认 `48.dp`）或顶栏 `MochiBarIconButton`（`44.dp`） | 优先使用纯图标并补充 `contentDescription`，无需拼成「图标 + 文字」 |
| 并排的几个常用操作（分享、下载、更多） | `MochiLabeledIconButton`，弹菜单的一格用 `MochiLabeledIconDropdown` | 图标下配简短文字，用 `weight` 等分宽度 |
| 需要文字说明的具体动作（保存音轨、导出日志、重试） | 纯文字 `MochiButton` | 写出具体的「动词 + 宾语」，默认不叠放前缀图标；按内容自然宽度居中或起始摆放，底部表单提交等场景再使用 `fillMaxWidth()` |
| 作用于同一对象的成对或同组调节（撤回 / 重做、步进减 / 加、字形样式） | `MochiButtonGroup`（顶栏相邻多项用 `MochiBarGroup`） | 仅在语义成对、需要融球联动时组合；独立的主次操作各自按自然尺寸摆放，不做成等宽双胶囊 |

## 基本用法

```kotlin
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiFloatingActionButton
import ui.feice.mochi.basic.MochiHeroIconButton
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiToolbarScaffold
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

// 1. 无卡片主操作舞台：留白充足、单一视觉重心 + MochiHeroIconButton 与两侧辅助按钮尺寸梯度
Column(
    modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = MochiDefaults.SectionSpacing),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(24.dp),
) {
    MochiCounterText(elapsedSeconds, style = MochiTheme.textStyles.displaySmall, format = { "${it / 60}:${"%02d".format(it % 60)}" })
    Row(
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MochiIconButton(onClick = { onRewind() }, style = MochiButtonStyle.Tonal) {
            MochiLucideIcon("skip-back", style = MochiIconStyle.Filled, size = MochiButtonDefaults.IconGlyphMedium, contentDescription = "上一段")
        }
        MochiHeroIconButton(onClick = { playing = !playing }) {
            MochiBlurCrossfade(playing) { isPlaying ->
                MochiLucideIcon(
                    if (isPlaying) "pause" else "play",
                    style = MochiIconStyle.Filled,
                    size = MochiButtonDefaults.IconGlyphLarge,
                    contentDescription = if (isPlaying) "暂停" else "播放",
                )
            }
        }
        MochiIconButton(onClick = { onForward() }, style = MochiButtonStyle.Tonal) {
            MochiLucideIcon("skip-forward", style = MochiIconStyle.Filled, size = MochiButtonDefaults.IconGlyphMedium, contentDescription = "下一段")
        }
    }
}

// 2. 浮在滚动内容上方的右下角主操作：实时液态玻璃折射
MochiToolbarScaffold(
    toolbar = {
        MochiFloatingActionButton(
            onClick = { onCreateNote() },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(MochiDefaults.PageHorizontalPadding),
        ) {
            MochiLucideIcon("plus", size = MochiButtonDefaults.IconGlyphFloating, contentDescription = "新建")
        }
    },
) {
    NotesList()
}

// 3. 纯文字动作按钮：自然包裹内容宽度，默认不加前缀图标
MochiButton(onClick = { onSave() }) {
    Text("保存音轨")
}

// 4. 语义成对的相邻操作：放入 MochiButtonGroup，按下时通过融球颈连接
MochiButtonGroup {
    MochiIconButton(onClick = { onUndo() }) {
        MochiLucideIcon("undo-2", size = MochiButtonDefaults.IconGlyphMedium, contentDescription = "撤回")
    }
    MochiIconButton(onClick = { onRedo() }) {
        MochiLucideIcon("redo-2", size = MochiButtonDefaults.IconGlyphMedium, contentDescription = "重做")
    }
}
```

按钮内部通过 `LocalContentColor` 提供当前内容颜色，`Text` 与 `MochiLucideIcon` 默认自动读取；未显式指定多行或换行符时，按钮内的 `Text` 默认单行排版，空间不足时先按 `0.8f` 比例缩小字号，仍超出再以省略号截断。

普通按钮从 `MochiButtonColors.content` 和 `disabledContent` 读取启用与禁用时的前景色。自定义底色时一并检查这两种状态的文字和图标是否清晰。长按确认按钮还需检查进度层覆盖文字时的对比度。

## 带文字的图标按钮

几个常用操作并排放在一起时，用 `MochiLabeledIconButton` 在圆形图标下面加一行小字。最后一个「更多」需要弹出菜单时，用 `MochiLabeledIconDropdown`。

```kotlin
Row(Modifier.fillMaxWidth()) {
    MochiLabeledIconButton(
        onClick = { onShare() },
        label = "分享",
        modifier = Modifier.weight(1f),
    ) { MochiLucideIcon("share", size = MochiButtonDefaults.IconGlyphMedium) }
    MochiLabeledIconButton(
        onClick = { onDownload() },
        label = "下载原图",
        modifier = Modifier.weight(1f),
    ) { MochiLucideIcon("download", size = MochiButtonDefaults.IconGlyphMedium) }
    MochiLabeledIconDropdown(
        expanded = moreOpen,
        onExpandedChange = { moreOpen = it },
        items = persistentListOf(MochiItem("拷贝链接"), MochiItem("删除", destructive = true)),
        onItemClick = { index -> onMenuAction(index) },
        label = "更多",
        modifier = Modifier.weight(1f),
    ) { MochiLucideIcon("ellipsis", size = MochiButtonDefaults.IconGlyphMedium) }
}
```

给每个按钮设置相同的 `weight` 就能等分宽度。`Row` 保持默认的顶部对齐，文字行数不同时图标仍在同一高度。

文字最多显示两行，放不下时末尾显示省略号。点图标和点文字效果相同，读屏只读 `label`，图标不用设置 `contentDescription`。

文字颜色跟随 `LocalContentColor`。放在照片或相机画面上时，用它换成浅色。

## 危险按钮

删除、退出登录这类难以撤销的操作，用 `MochiButtonDefaults.destructiveColors()` 换上错误色。参数与按钮的 `style` 保持一致。

```kotlin
MochiButton(onClick = { onDelete() }, colors = MochiButtonDefaults.destructiveColors()) {
    Text("删除照片")
}

MochiIconButton(
    onClick = { onDelete() },
    style = MochiButtonStyle.Tonal,
    colors = MochiButtonDefaults.destructiveColors(MochiButtonStyle.Tonal),
) {
    MochiLucideIcon("trash", size = MochiButtonDefaults.IconGlyphMedium, contentDescription = "删除")
}
```

页面上最主要的危险操作用 `Filled`，其他情况用 `Tonal` 或 `Text`。对话框和菜单里不用传颜色，分别设置 `MochiDialogActionRole.Destructive` 和 `MochiItem(destructive = true)`。

## 参数

### MochiButton

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `onClick` | `() -> Unit` | 必填 | 点击回调 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 是否可用；为 `false` 时切换禁用配色并关闭交互 |
| `style` | `MochiButtonStyle` | `MochiButtonStyle.Filled` | 按钮样式，决定默认配色及是否启用正文液态玻璃 |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.colors(style)` | 容器、内容、描边、按压叠加、高光及禁用状态颜色 |
| `cornerRadius` | `Dp?` | `null` | 圆角半径；为 `null` 时为胶囊形，指定数值时使用圆角矩形 |
| `contentPadding` | `PaddingValues` | `MochiButtonDefaults.ContentPadding` | 内容内边距（默认左右 `24.dp`、上下 `12.dp`；使用默认值且外部宽度受限时，左右内边距对称收窄至最低 `12.dp`） |
| `minHeight` | `Dp` | `MochiButtonDefaults.Height` | 最小高度（默认 `48.dp`；顶栏场景请使用 `44.dp` 的 `MochiBarButton`） |
| `behavior` | `MochiButtonBehavior` | `MochiButtonDefaults.behavior()` | 纯色按钮的按压缩放、跟手偏移、取消阈值、融合分组与滚动让渡参数 |
| `content` | `@Composable RowScope.() -> Unit` | 必填 | 水平居中排列的内容插槽，子项默认间距 `8.dp` |

### MochiIconButton

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `onClick` | `() -> Unit` | 必填 | 点击回调 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 是否可用 |
| `style` | `MochiButtonStyle` | `MochiButtonStyle.Tonal` | 按钮样式，默认为色调样式 |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.colors(style)` | 按钮配色 |
| `cornerRadius` | `Dp?` | `null` | 圆角半径；为 `null` 时绘制正圆，指定数值时绘制圆角方形 |
| `size` | `Dp` | `MochiButtonDefaults.IconSize` | 按钮宽高尺寸（默认 `48.dp`；小于 `44.dp` 时点击热区自动无侵入外扩至 `44.dp`） |
| `behavior` | `MochiButtonBehavior` | `MochiButtonDefaults.behavior()` | 按压与融合交互参数 |
| `content` | `@Composable () -> Unit` | 必填 | 居中显示的图标内容 |

### MochiLabeledIconButton

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `onClick` | `() -> Unit` | 必填 | 点击图标或文字时调用 |
| `label` | `String` | 必填 | 图标下面的文字，也是读屏念出的名称 |
| `modifier` | `Modifier` | `Modifier` | 修饰符，作用于图标和文字整体 |
| `enabled` | `Boolean` | `true` | 是否可用；为 `false` 时图标和文字一起变淡 |
| `style` | `MochiButtonStyle` | `MochiButtonStyle.Tonal` | 圆形按钮的样式 |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.colors(style)` | 圆形按钮的配色 |
| `size` | `Dp` | `MochiButtonDefaults.IconSize` | 圆形按钮的直径，不包含文字 |
| `icon` | `@Composable () -> Unit` | 必填 | 居中显示的图标 |

### MochiLabeledIconDropdown

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `expanded` | `Boolean` | 必填 | 菜单是否展开 |
| `onExpandedChange` | `(Boolean) -> Unit` | 必填 | 展开状态变更回调 |
| `items` | `ImmutableList<MochiItem>` | 必填 | 菜单项列表 |
| `onItemClick` | `(Int) -> Unit` | 必填 | 菜单项点击回调，参数为序号 |
| `label` | `String` | 必填 | 图标下面的文字，也是读屏念出的名称 |
| `modifier` | `Modifier` | `Modifier` | 修饰符，作用于图标和文字整体 |
| `enabled` | `Boolean` | `true` | 是否可用；变为 `false` 时关闭已打开的菜单 |
| `style` | `MochiButtonStyle` | `MochiButtonStyle.Tonal` | 圆形按钮的样式 |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.colors(style)` | 圆形按钮的配色 |
| `size` | `Dp` | `MochiButtonDefaults.IconSize` | 圆形按钮的直径，不包含文字 |
| `icon` | `@Composable () -> Unit` | 必填 | 居中显示的图标 |

### MochiHeroIconButton

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `onClick` | `() -> Unit` | 必填 | 点击回调 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 是否可用 |
| `style` | `MochiButtonStyle` | `MochiButtonStyle.Filled` | 主操作按钮样式（默认主色实心填充，也可传 `ProminentGlass`） |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.colors(style)` | 按钮配色 |
| `size` | `Dp` | `MochiButtonDefaults.IconSizeLarge` | 正圆直径（默认 `64.dp`，全屏舞台可传 `IconSizeHero` `72.dp`） |
| `behavior` | `MochiButtonBehavior` | `MochiButtonDefaults.heroBehavior()` | 大直径正圆按压手感预设（`maxGrow = 8.dp`、`follow = 5.dp`、`cancelSlop = 56.dp`） |
| `content` | `@Composable () -> Unit` | 必填 | 居中显示的图标内容（推荐搭配 `IconGlyphLarge` / `IconGlyphHero`） |

### MochiFloatingActionButton

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `onClick` | `() -> Unit` | 必填 | 点击回调 |
| `modifier` | `Modifier` | `Modifier` | 修饰符（内部自动挂载 `mochiNavOccluder()`） |
| `enabled` | `Boolean` | `true` | 是否可用 |
| `size` | `Dp` | `MochiButtonDefaults.FloatingActionSize` | 正圆直径（默认 `56.dp`） |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.colors(MochiButtonStyle.Filled)` | 按钮配色；开启栏玻璃时按 `container` 为实时背景液态玻璃染色 |
| `behavior` | `MochiButtonBehavior` | `MochiButtonDefaults.heroBehavior()` | 纯色回退态的按压形变参数 |
| `navId` | `String?` | `null` | 跨页共享栏转场标识；常规右下角悬浮按钮保持 `null` |
| `contentKey` | `Any?` | `null` | 与 `navId` 配合的图标内容标识 |
| `content` | `@Composable () -> Unit` | 必填 | 居中显示的图标内容（推荐搭配 `IconGlyphFloating` `24.dp`） |

### MochiButtonGroup

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `spacing` | `Dp` | `8.dp` | 组内相邻按钮之间的水平间距 |
| `behavior` | `MochiButtonGroupBehavior` | `MochiButtonDefaults.groupBehavior()` | 融球颈半径、连接距离、邻近吸引距离与跨类融合开关 |
| `content` | `@Composable RowScope.() -> Unit` | 必填 | 放置 `MochiButton` 或 `MochiIconButton` 的行插槽；组内 `MochiButton` 自动对齐至同行最高项高度 |

### MochiButtonStyle

| 名称 | 值 | 说明 |
|---|---|---|
| `Filled` | 纯色 | 主色实底（`primary` / `onPrimary`），无论主题是否开启玻璃都保持纯色 |
| `Tonal` | 纯色 | 次级容器底色（`secondaryContainer` / `onSecondaryContainer`；在玻璃底部面板内底色不透明度为 `0.5f`），始终保持纯色 |
| `Outlined` | 纯色 | 透明底色配 `1.dp` `outlineVariant` 描边，按压时叠加 `10%` 主色底 |
| `Text` | 纯色 | 无底色无描边的纯文字按钮，按压时叠加 `10%` 主色底 |
| `Glass` | 玻璃 | 次要操作的玻璃按钮。主题没有控件玻璃时显示为 `Tonal` |
| `ProminentGlass` | 玻璃 | 主要操作的彩色玻璃按钮。主题没有控件玻璃时显示为 `Filled` |

`MochiButtonStyle` 提供两个辅助属性：

- `isGlass: Boolean`：当样式为 `Glass` 或 `ProminentGlass` 时返回 `true`。
- `solid: MochiButtonStyle`：返回无玻璃时的纯色回退样式（`ProminentGlass` 返回 `Filled`，`Glass` 返回 `Tonal`，其余样式返回自身）。

### MochiButtonBehavior

通过 `MochiButtonDefaults.behavior(...)` 或大圆按钮专用的 `MochiButtonDefaults.heroBehavior(...)` 创建：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `pressScale` | `Float` | `1.08f` | 纯色按钮按下时的目标放大倍数 |
| `follow` | `Dp` | `4.dp`（`heroBehavior` 为 `5.dp`） | 按住拖动时朝手指方向的最大跟手偏移量 |
| `cancelSlop` | `Dp` | `48.dp`（`heroBehavior` 为 `56.dp`） | 手指拖出按钮边界多远后松手取消点击 |
| `maxGrow` | `Dp` | `6.dp`（`heroBehavior` 为 `8.dp`） | 按下放大时每侧最多向外扩展的尺寸上限，防止宽按钮撑出卡片边界（对话框按钮使用 `3.dp`；传 `Dp.Unspecified` 不设上限） |
| `fuseGroup` | `Any?` | `null` | `MochiButtonGroup` 内的显式融合分组标识；为 `null` 时按底色、内容色与玻璃材质相同自动归组 |
| `yieldToScroll` | `Boolean` | `false` | 放入横向滚动条或芯片行时设为 `true`：手指移动超过 `touchSlop` 即释放形变并把事件让给外层滚动 |

### MochiButtonGroupBehavior

通过 `MochiButtonDefaults.groupBehavior(...)` 创建：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `fuseRadius` | `Dp` | `20.dp` | 融球颈的最大半径；传 `0.dp` 关闭融合 |
| `reach` | `Dp` | `20.dp` | 按下放大后两颗按钮间距小于该值时拉出融球颈 |
| `attraction` | `Dp` | `3.dp` | 相邻按钮朝按压按钮靠拢的最大位移 |
| `fuseAcrossKinds` | `Boolean` | `false` | 为 `true` 时忽略样式与颜色差异强制融合所有相邻按钮；默认仅同类按钮融合 |

### MochiButtonColors

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `container` | `Color` | 随 `style` 变化 | 可用状态下的容器底色 |
| `content` | `Color` | 随 `style` 变化 | 可用状态下的文字与图标颜色 |
| `outline` | `Color` | 随 `style` 变化 | `1.dp` 描边颜色（`Outlined` 为 `outlineVariant`，其余默认透明） |
| `pressedContainer` | `Color` | 随 `style` 变化 | 按下时叠在底色上的颜色，供无底色的 `Outlined` 与 `Text` 显出按压态 |
| `glow` | `Color` | 随 `style` 变化 | 按压高光颜色，其 `alpha` 为峰值不透明度 |
| `disabledContainer` | `Color` | 随 `style` 变化 | 禁用状态下的容器底色 |
| `disabledContent` | `Color` | `onSurface`（`38%`） | 禁用状态下的内容颜色 |

## 默认值

`MochiButtonDefaults` 提供以下尺寸常量与工厂方法：

| 名称 | 值 | 说明 |
|---|---|---|
| `Height` | `48.dp` | `MochiButton` 默认最小高度 |
| `IconSizeSmall` | `36.dp` | 紧凑辅助纯图标按钮尺寸（点击热区仍自动外扩至至少 `44.dp`） |
| `IconSize` | `48.dp` | `MochiIconButton` 默认常规尺寸 |
| `FloatingActionSize` | `56.dp` | `MochiFloatingActionButton` 默认直径 |
| `IconSizeLarge` | `64.dp` | `MochiHeroIconButton` 默认页面主操作大圆直径 |
| `IconSizeHero` | `72.dp` | 全屏媒体、录音或快门舞台超大圆按钮直径 |
| `IconGlyphSmall` / `IconGlyphMedium` / `IconGlyphFloating` / `IconGlyphLarge` / `IconGlyphHero` | `18.dp` / `22.dp` / `24.dp` / `28.dp` / `32.dp` | 与上述五档圆形按钮匹配的推荐内部图标尺寸 |
| `ContentPadding` | `PaddingValues(horizontal = 24.dp, vertical = 12.dp)` | `MochiButton` 默认内边距 |
| `BarItemSize` | `44.dp` | 顶栏按钮与顶栏按钮组的统一高度和圆形直径 |
| `BarHorizontalPadding` | `16.dp` | 顶栏左右外边距，使按钮外缘与下方列表卡片外缘对齐 |
| `BarContentPadding` | `PaddingValues(horizontal = 16.dp)` | `MochiBarButton` 文字左右内边距 |
| `colors(style: MochiButtonStyle = MochiButtonStyle.Filled)` | `MochiButtonColors` | 按 `MochiButtonStyle` 生成正文按钮配色 |
| `destructiveColors(style: MochiButtonStyle = MochiButtonStyle.Filled)` | `MochiButtonColors` | 删除等危险操作的配色：`Filled` 与 `ProminentGlass` 用 `error` / `onError`，其余样式底色不变，文字用 `error` |
| `barColors()` | `MochiButtonColors` | 顶栏按钮配色（浅色 `surfaceContainerLowest`，深色 `surfaceContainerHigh`），毛玻璃、渐变模糊、半透明渐隐顶栏上都不透明 |
| `behavior(...)` / `heroBehavior(...)` | `MochiButtonBehavior` | 常规按钮与大圆主操作按钮的手感工厂方法 |
| `groupBehavior(fuseRadius = 20.dp, reach = 20.dp, attraction = 3.dp, fuseAcrossKinds = false)` | `MochiButtonGroupBehavior` | 按钮组融球颈半径、连接距离、邻近吸引与跨类融合工厂方法 |

## 按钮组与融球融合

按钮组会统一绘制组内按钮的底色，不要再给组内按钮加背景。当前设备不支持[融球效果](../guide/effects.md)时，按钮保持各自的形状。

默认只有颜色和样式相同的相邻按钮会连在一起，「取消」和「删除」这类含义不同的按钮保持分开。要让不同颜色的按钮也相连，给它们设置相同的 `fuseGroup`；要让组内所有按钮都相连，传入 `MochiButtonDefaults.groupBehavior(fuseAcrossKinds = true)`。

## 顶栏按钮

顶栏和面板头部使用高 `44.dp` 的按钮。禁用时只降低文字或图标的不透明度，底色不变。

```kotlin
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupDropdownItem
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.MochiBarIconDropdown
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.icons.MochiLucideIcon

// 单个文字胶囊按钮（「编辑」→「完成」切换时文字自动模糊替换）
MochiBarButton(
    text = if (editing) "完成" else "编辑",
    onClick = { editing = !editing },
    navId = "notes.edit",
)

// 两个及以上相邻图标操作：合并为同一个胶囊组
MochiBarGroup(navId = "notes.actions") {
    MochiBarGroupItem(
        onClick = { onShare() },
        navId = "notes.share",
        contentKey = "share",
    ) {
        MochiLucideIcon("share", size = 22.dp, contentDescription = "分享")
    }
    MochiBarGroupDropdownItem(
        expanded = menuOpen,
        onExpandedChange = { menuOpen = it },
        items = persistentListOf(MochiItem("置顶"), MochiItem("删除", destructive = true)),
        onItemClick = { index -> onMenuAction(index) },
        navId = "notes.more",
        contentKey = "more",
    ) {
        MochiLucideIcon("ellipsis", size = 22.dp, contentDescription = "更多")
    }
}

// 顶栏仅有一个弹菜单按钮时：使用圆形的 MochiBarIconDropdown
MochiBarIconDropdown(
    expanded = menuOpen,
    onExpandedChange = { menuOpen = it },
    items = persistentListOf(MochiItem("排序方式"), MochiItem("选择")),
    onItemClick = { index -> onMenuAction(index) },
    navId = "notes.more",
    contentKey = "more",
) {
    MochiLucideIcon("ellipsis", size = 22.dp, contentDescription = "更多")
}
```

顶栏里只有一个菜单按钮时，用 `MochiBarIconDropdown`；`MochiBarGroup` 用来放两个以上的按钮，只放一个会变成椭圆。组内的菜单按钮用 `MochiBarGroupDropdownItem`，见[下拉菜单](dropdown.md)。`MochiBackButton` 默认返回上一页，已经在第一页时执行系统返回。

### MochiBarButton

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `text` | `String` | 必填 | 按钮文案，文案变化时通过 `MochiBlurText` 模糊过渡 |
| `onClick` | `() -> Unit` | 必填 | 点击回调 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 是否可用 |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.barColors()` | 顶栏按钮配色；传入自定义强调底色时为栏玻璃染色 |
| `navId` | `String?` | `null` | 共享顶栏转场标识；内部自动以 `text` 作为 `contentKey` |

### MochiBarIconButton

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `onClick` | `() -> Unit` | 必填 | 点击回调 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 是否可用 |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.barColors()` | 顶栏按钮配色 |
| `navId` | `String?` | `null` | 共享顶栏转场标识 |
| `contentKey` | `Any?` | `null` | 图标内容标识；跨页同 `navId` 且 `contentKey` 相等时图标保持不变，否则模糊替换 |
| `content` | `@Composable () -> Unit` | 必填 | `44.dp` 圆按钮内的居中图标 |

### MochiBarIconDropdown

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `expanded` | `Boolean` | 必填 | 菜单是否展开 |
| `onExpandedChange` | `(Boolean) -> Unit` | 必填 | 展开状态变更回调 |
| `items` | `ImmutableList<MochiItem>` | 必填 | 菜单项列表 |
| `onItemClick` | `(Int) -> Unit` | 必填 | 菜单项点击回调 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 是否可用 |
| `selectedIndex` | `Int` | `-1` | 当前选中项下标；`-1` 表示无选中态的操作菜单 |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.barColors()` | 顶栏按钮配色 |
| `navId` | `String?` | `null` | 共享顶栏转场标识 |
| `contentKey` | `Any?` | `null` | 图标内容标识 |
| `icon` | `@Composable () -> Unit` | 必填 | `44.dp` 圆按钮内的居中图标 |

### MochiBarGroup

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.barColors()` | 整条按钮组胶囊的配色 |
| `navId` | `String?` | `null` | 胶囊外形的共享顶栏标识（可与另一页的单个圆按钮配对变形） |
| `content` | `@Composable RowScope.() -> Unit` | 必填 | 放置 `MochiBarGroupItem` 与 `MochiBarGroupDropdownItem` 的行插槽 |

### MochiBarGroupItem

声明为 `RowScope.MochiBarGroupItem`，在 `MochiBarGroup` 的行插槽内调用：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `onClick` | `() -> Unit` | 必填 | 点击回调 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 是否可用；禁用时降低该格图标不透明度 |
| `navId` | `String?` | `null` | 该格图标参与共享顶栏转场的标识 |
| `contentKey` | `Any?` | `null` | 图标内容标识 |
| `width` | `Dp` | `44.dp` | 单格点击区域宽度 |
| `content` | `@Composable () -> Unit` | 必填 | 居中显示的图标内容 |

### MochiBarGroupDropdownItem

提供 `onClick` 时，轻点执行该操作，长按或用鼠标右键点击打开菜单。省略或传入 `null` 时，按下即打开菜单。

需要在收起后更新菜单内容时，可使用带 `onDismissComplete` 的重载。它在浮层收起并交还按钮组后调用。收起中途重新打开时，不会触发上一次的回调。

声明为 `RowScope.MochiBarGroupDropdownItem`，在 `MochiBarGroup` 的行插槽内调用：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `expanded` | `Boolean` | 必填 | 菜单是否展开 |
| `onExpandedChange` | `(Boolean) -> Unit` | 必填 | 展开状态变更回调 |
| `items` | `ImmutableList<MochiItem>` | 必填 | 菜单项列表 |
| `onItemClick` | `(Int) -> Unit` | 必填 | 菜单项点击回调 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 是否可用 |
| `selectedIndex` | `Int` | `-1` | 当前选中项下标 |
| `navId` | `String?` | `null` | 该格图标参与共享顶栏转场的标识 |
| `contentKey` | `Any?` | `null` | 图标内容标识 |
| `width` | `Dp` | `44.dp` | 单格点击区域宽度 |
| `icon` | `@Composable () -> Unit` | 必填 | 居中显示的图标内容 |

### 共享顶栏与导航标识

页面切换时，要让顶栏按钮留在原位平滑变化，给它设置 `navId`，并给图标设置 `contentKey`。两个页面里作用相同的按钮使用同一个 `navId`，同一页面内不要重复。`MochiBackButton` 已经自动处理。从卡片展开的页面不需要设置。完整说明见[导航 → 共享顶栏](../guide/navigation.md#共享顶栏)。

## 液态玻璃

### 正文玻璃样式与纯色样式

要使用玻璃按钮，把 `style` 设为 `ProminentGlass`（主要操作）或 `Glass`（次要操作），主题也要开启 `MochiTheme.materials.controlGlass`。没有开启时会自动显示为对应的纯色样式，不需要自己判断。

页面内容里的玻璃按钮显示的是页面底色，不会透出后面滚动的内容：

- 半透明的按钮颜色会先与页面底色混合，再显示为玻璃。

同一个按钮组里可以同时放纯色按钮和玻璃按钮。相邻的玻璃按钮使用相同材质时，按下会连在一起。

### 按压与拖动形变（_UIFlexInteraction）

玻璃按钮的按压动画是固定的，不受 `MochiButtonBehavior` 的 `pressScale`、`maxGrow` 和 `follow` 影响：

- 按下时整体放大，小按钮放大得更明显。
- 拖动时朝手指方向轻微拉长和移动。松手是否算点击仍由 `cancelSlop` 决定。

### 浮在滚动内容上的按钮

浮在滚动内容上方的按钮，例如悬浮按钮和底部工具栏，不要用 `MochiButtonStyle.Glass`，它看不到后面的内容，会显得发闷。请用 `MochiToolbarScaffold` 包住页面，再使用 `MochiFloatingActionButton`、`MochiBarIconButton`、`MochiBarButton` 或 `MochiGlassSurface`。

使用 `MochiGlassSurface` 时，不要在外面加 `Modifier.clip(...)`，否则边缘的高光和阴影会被切掉。需要按压发光时，直接传入 `interactionSource`。

## 下载按钮（MochiDownloadButton）

`MochiDownloadButton` 用一个按钮表示下载的各个阶段：「获取」、等待、下载进度、「打开」。每个阶段点击后做什么，由应用在 `onClick` 里根据当前 `state` 决定。

```kotlin
import ui.feice.mochi.basic.MochiDownloadButton
import ui.feice.mochi.basic.MochiDownloadState

MochiDownloadButton(
    state = downloadState,
    label = "获取",
    doneLabel = "打开",
    onClick = {
        when (downloadState) {
            MochiDownloadState.Idle -> startDownload()
            MochiDownloadState.Waiting, is MochiDownloadState.Loading -> cancelDownload()
            MochiDownloadState.Done -> openApp()
        }
    },
)
```

### MochiDownloadButton 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiDownloadState` | 必填 | 当前下载阶段状态 |
| `label` | `String` | 必填 | 初始 `Idle` 阶段显示的文案 |
| `onClick` | `() -> Unit` | 必填 | 点击回调（下载中通常用于取消，完成后用于打开或安装） |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `doneLabel` | `String` | `label` | `Done` 阶段显示的文案（如「打开」「安装」） |
| `enabled` | `Boolean` | `true` | 是否可用；禁用时文字切换为 `onSurfaceVariant` 并关闭点击 |

### MochiDownloadState

| 名称 | 值 | 说明 |
|---|---|---|
| `Idle` | `data object` | 未开始下载，展开为 `secondaryContainer` 胶囊并显示 `label` |
| `Waiting` | `data object` | 排队或连接中，胶囊底板淡出并将按钮收拢至 `30.dp` 宽，显示 `28.dp`（描边 `2.5.dp`）的不定进度 `MochiProgressRing` |
| `Loading(progress)` | `data class`（`progress: Float`） | 下载中（`0f..1f`），显示 `28.dp` 确定进度 `MochiProgressRing`，中心带 `9.dp`（圆角 `2.dp`）停止方块 |
| `Done` | `data object` | 下载完成，重新展开为文字胶囊并显示 `doneLabel` |

### MochiDownloadButtonDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `Height` | `30.dp` | 按钮固定高度及圆环态宽度（文字胶囊最小宽度为 `Height * 2.4f`，即 `72.dp`） |
| `HorizontalPadding` | `16.dp` | 文字胶囊态的左右内边距 |
