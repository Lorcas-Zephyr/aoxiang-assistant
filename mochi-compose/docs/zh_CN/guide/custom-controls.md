# 手写组件指南

[指南](../../../README.zh-CN.md#指南)  /  [English](../../guide/custom-controls.md)

手写控件只需 `mochi-compose` 和 Compose Foundation。把控件放在 [MochiTheme](theme.md) 下，就可以和内置控件共用配色、字阶和形状。现成的[按钮](../components/button.md)和[列表行](../components/list.md)能满足需求时，直接使用它们。

## 从主题取值

| 用途 | 公开接口 |
|---|---|
| 颜色 | `MochiTheme.colorScheme` 中的 `primary` 与 `onPrimary`、`primaryContainer` 与 `onPrimaryContainer` 成对使用。分组页面和卡片取 `MochiDefaults.groupedBackground()` 与 `groupedContainer()`。 |
| 文字 | 列表正文用 `MochiTheme.textStyles.body`，副标题用 `subhead`。用 `emphasized()` 加重文字。 |
| 形状 | `MochiTheme.shapes.medium` 等形状默认使用 G2 连续圆角。`full` 是胶囊。指定半径用 `MochiRoundedRectangle(radius)`；纯色表面靠容器色阶区分层次，不加 `0.5dp`/`1dp` 装饰描边或正文阴影（`Modifier.mochiBorder` 仅用于描边按钮、未选中勾选圈与色块对比细线）。 |
| 尺寸 | `MochiButtonDefaults.Height` 为 48dp，`ContentPadding` 默认水平 24dp、垂直 12dp。`MochiListDefaults.RowMinHeight` 为 52dp，`RowPadding` 为 16dp，`RowVerticalPadding` 为 15dp。 |
| 状态色 | `MochiControlDefaults.colors()` 返回 `MochiControlColors`。常态用分组底色和 `onSurface`，选中用主色容器和对应文字色（自定义栏/菜单选中块复用 `MochiDefaults.selectedIndicator()` 与 `MochiDefaults.selectedContent(glass)`）。禁用时底色和文字分别用 12% 和 38% 的 `onSurface`。 |
| 按压 | `mochiPressIndication()` 返回 Foundation 的 `IndicationNodeFactory`，可传给 `clickable`、`toggleable`、`selectable` 或 `LocalIndication`。 |
| 键盘焦点 | `Modifier.mochiFocusRing(shape, width = MochiFocusRingDefaults.Width, inset = 0.dp, color = Color.Unspecified)`（`Width = 2.dp`，`MochiFocusRingDefaults.color()` 取 `primary`）仅在 `Tab` 或方向键等键盘导航聚焦时绘制 G2 同心焦点环，鼠标点击与触摸不显示描边。 |

`containerColor(enabled, selected, pressed)` 先判断禁用，再选底色，最后合成按压层。禁用时忽略选中和按压。文字和图标用 `contentColor(enabled, selected)`。自己在 Canvas 上画按压效果时传 `pressed = true`。使用 `mochiPressIndication` 时保留 `pressed = false`，避免画两次。

按压层默认用 10% 的 `onSurface`，按下处有柔光。键盘焦点用同一层颜色，悬停时透明度减半。把 `background` 写在点击修饰符前面，按压层才能画在底色上。需要随拖动移动光心时，改用 [mochiPressGlow](effects.md) 并关闭点击修饰符的 `indication`。

## 手写按钮和列表行

将下面的代码放进同一个 Kotlin 文件，在主题内调用 `FileTypeSelection()`。每一行只有一个勾选动作，`MochiSelectionCheck` 只负责显示。取消全部选择后，按钮会禁用并停止按压形变。最小高度用 `heightIn`，文字换行时允许控件增高。

```kotlin
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiSelectionCheck
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.glow.mochiPressIndication
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.theme.MochiControlDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized

@Composable
fun FileTypeSelection(modifier: Modifier = Modifier) {
    var photos by rememberSaveable { mutableStateOf(true) }
    var videos by rememberSaveable { mutableStateOf(false) }
    var documents by rememberSaveable { mutableStateOf(true) }
    val shape = remember { MochiRoundedRectangle(MochiListDefaults.SectionCorner) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(MochiListDefaults.SectionSpacing)) {
        Column(Modifier.clip(shape)) {
            FileTypeRow("照片", photos, { photos = it })
            FileTypeRow("视频", videos, { videos = it })
            FileTypeRow("文档", documents, { documents = it })
        }
        ClearButton(
            "全不选",
            onClick = {
                photos = false
                videos = false
                documents = false
            },
            modifier = Modifier.align(Alignment.CenterHorizontally),
            enabled = photos || videos || documents,
        )
    }
}

@Composable
private fun ClearButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = MochiButtonDefaults.colors()
    val shape = MochiTheme.shapes.full
    val background by animateColorAsState(if (enabled) colors.container else colors.disabledContainer, label = "button")
    val content by animateColorAsState(if (enabled) colors.content else colors.disabledContent, label = "label")
    Box(
        modifier
            .then(if (enabled) Modifier.mochiPressDeform() else Modifier)
            .background(background, shape)
            .mochiFocusRing(shape)
            .clickable(
                interactionSource = null,
                indication = mochiPressIndication(shape, glow = colors.glow),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .heightIn(min = MochiButtonDefaults.Height)
            .padding(MochiButtonDefaults.ContentPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MochiTheme.textStyles.body.emphasized(), color = content)
    }
}

@Composable
private fun FileTypeRow(
    title: String,
    selected: Boolean,
    onSelectedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = MochiControlDefaults.colors()
    val background by animateColorAsState(colors.containerColor(enabled, selected), label = "row")
    val content by animateColorAsState(colors.contentColor(enabled, selected), label = "title")
    Row(
        modifier
            .fillMaxWidth()
            .background(background)
            .toggleable(
                value = selected,
                interactionSource = null,
                indication = mochiPressIndication(overlay = colors.pressedOverlay),
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = onSelectedChange,
            )
            .heightIn(min = MochiListDefaults.RowMinHeight)
            .padding(horizontal = MochiListDefaults.RowPadding, vertical = MochiListDefaults.RowVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f), style = MochiTheme.textStyles.body, color = content)
        MochiSelectionCheck(selected, Modifier.padding(start = MochiListDefaults.SymbolGap))
    }
}
```

## 浮动栏的材质

正文保持实色。自定义浮动栏可以用 `rememberMochiBarBackdrop()` 和 `Modifier.mochiBackdropSource` 录制栏后的内容。把浮动栏放在取样区域外，避免录到自己。主题未开启控件玻璃时不录制背景，`MochiGlassSurface` 使用纯色回退。调用方给底部操作区预留系统栏间距。

```kotlin
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import ui.feice.mochi.effect.glass.MochiGlassSurface
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBarBackdrop
import ui.feice.mochi.theme.MochiTheme

@Composable
fun FloatingBar(body: @Composable () -> Unit, actions: @Composable () -> Unit) {
    val backdrop = rememberMochiBarBackdrop()
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) { body() }
        MochiGlassSurface(
            modifier = Modifier.align(Alignment.BottomCenter),
            material = MochiTheme.materials.controlGlass,
            backdrop = backdrop,
        ) { actions() }
    }
}
```

多块玻璃需要互相融合时，用 `MochiGlassGroup` 和 `Modifier.mochiGlassItem` 登记每块玻璃，见[通用效果](effects.md)。
