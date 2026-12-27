# MochiShareSheet

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/share-sheet.md)

应用自己的分享面板，可以显示常用联系人、分享目标和一列操作。只需要交给系统处理时，直接使用系统分享即可。

- 面板先停在半屏，可以向上拉到全屏。
- 传入 `onActionsOrderChange` 后，用户可以收藏操作并调整顺序，应用需要保存新的顺序。
- `pinned` 为 `true` 的操作显示在最上面，其余按 `group` 分成几张卡片。
- 给下面的页面加上 `Modifier.mochiSheetBackdrop(state)`，面板全屏时页面会缩小退到后面。

## 基本用法

```kotlin
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiAvatar
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiShareAction
import ui.feice.mochi.basic.MochiShareContact
import ui.feice.mochi.basic.MochiSharePreview
import ui.feice.mochi.basic.MochiShareSheet
import ui.feice.mochi.basic.MochiShareSheetDefaults
import ui.feice.mochi.basic.MochiShareTarget
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiSheetBackdrop
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.icons.MochiLucideIcon

val shareSheet = rememberMochiSheetState()
var actions by remember {
    mutableStateOf(
        persistentListOf(
            MochiShareAction(
                id = "copy",
                label = "拷贝链接",
                pinned = true,
                icon = { tint -> MochiLucideIcon("copy", tint = tint) },
                onClick = { /* 写入剪贴板 */ },
            ),
            MochiShareAction(
                id = "bookmark",
                label = "添加书签",
                group = 0,
                icon = { tint -> MochiLucideIcon("star", tint = tint) },
                onClick = { /* 保存书签 */ },
            ),
        ),
    )
}

Box(Modifier.fillMaxSize()) {
    Box(Modifier.fillMaxSize().mochiSheetBackdrop(shareSheet)) {
        MochiButton(onClick = { shareSheet.show() }) {
            Text("分享")
        }
    }

    MochiShareSheet(
        state = shareSheet,
        preview = MochiSharePreview(
            title = "设计规范文档.pdf",
            subtitle = "PDF 文档，共 24 页",
            optionsLabel = "选项",
            onOptionsClick = { /* 打开格式设置 */ },
        ),
        contacts = persistentListOf(
            MochiShareContact(
                id = "lin",
                name = "林知夏",
                channelLabel = "隔空投送",
                avatar = {
                    MochiAvatar("知夏", size = MochiShareSheetDefaults.ContactAvatarSize)
                },
                onClick = { /* 发送给联系人 */ },
            ),
        ),
        targets = persistentListOf(
            MochiShareTarget(
                id = "notes",
                label = "备忘录",
                icon = { MochiLucideIcon("file-text") },
                onClick = { /* 分享至备忘录 */ },
            ),
        ),
        actions = actions,
        onActionsOrderChange = { updated ->
            actions = updated.toImmutableList()
        },
    )
}
```

## 参数

### `MochiShareSheet`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiSheetState` | 必填 | 面板状态控制器，由 `rememberMochiSheetState` 创建。 |
| `preview` | `MochiSharePreview` | 必填 | 顶部被分享内容预览配置。 |
| `modifier` | `Modifier` | `Modifier` | 作用于浮层内 `MochiSheet` 面板表面的修饰符。 |
| `contacts` | `ImmutableList<MochiShareContact>` | `persistentListOf()` | 首排近期联系人快捷投送列表；为空时不渲染联系人条带。 |
| `targets` | `ImmutableList<MochiShareTarget>` | `persistentListOf()` | 第二排应用与系统分享目标列表；为空时不渲染目标条带。 |
| `actions` | `ImmutableList<MochiShareAction>` | `persistentListOf()` | 下方分组操作列表。 |
| `editActionsLabel` | `String` | `"编辑操作…"` | 底部进入编辑子页的操作按钮文案。 |
| `onActionsOrderChange` | `((updatedActions: List<MochiShareAction>) -> Unit)?` | `null` | 在「编辑操作」子页增删个人收藏或拖拽调整顺序时触发；为 `null` 时隐藏底部编辑按钮。 |
| `dismissOnSelect` | `Boolean` | `true` | 点击联系人、应用目标或操作项后是否自动调用 `state.hide()`。 |
| `hideNavigationBar` | `Boolean` | `true` | 半屏悬浮状态下是否自动隐藏系统导航栏手势横条。 |
| `colors` | `MochiShareSheetColors` | `MochiShareSheetDefaults.colors()` | 分享面板配色。 |

### 数据模型

#### `MochiSharePreview`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `title` | `String` | 必填 | 被分享对象单行主标题（`body.emphasized()`，超长省略）。 |
| `subtitle` | `String?` | `null` | 单行次要说明文字（`footnote`）。 |
| `optionsLabel` | `String?` | `null` | 副标题下方的选项入口文案（展示为 `optionsLabel ›`）。 |
| `onOptionsClick` | `(() -> Unit)?` | `null` | 点击选项入口时的回调；非空时显示可按压色调胶囊。 |
| `thumbnail` | `(@Composable () -> Unit)?` | `null` | 左侧 `48.dp` 连续圆角缩略图插槽。 |

#### `MochiShareContact`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `id` | `String` | 必填 | 联系人稳定唯一标识。 |
| `name` | `String` | 必填 | 联系人或群聊名称。 |
| `channelLabel` | `String?` | `null` | 分发渠道说明文字（如「隔空投送」「信息」）。 |
| `avatar` | `@Composable () -> Unit` | 必填 | `56.dp` 圆形头像内容插槽。 |
| `badge` | `(@Composable () -> Unit)?` | `null` | 右下角 `20.dp` 渠道角标插槽。 |
| `onClick` | `() -> Unit` | 必填 | 点击该联系人时执行的回调。 |

#### `MochiShareTarget`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `id` | `String` | 必填 | 目标项稳定唯一标识。 |
| `label` | `String` | 必填 | 应用或目标名称（居中最多两行）。 |
| `icon` | `@Composable () -> Unit` | 必填 | `54.dp` 连续圆角方块图标内容插槽。 |
| `onClick` | `() -> Unit` | 必填 | 点击该目标项时执行的回调。 |

#### `MochiShareAction`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `id` | `String` | 必填 | 操作项稳定唯一标识（用于收藏切换与拖拽排序）。 |
| `label` | `String` | 必填 | 操作行主标题。 |
| `subtitle` | `String?` | `null` | 操作行副标题说明。 |
| `destructive` | `Boolean` | `false` | 是否使用主题警示色渲染标题与图标。 |
| `pinned` | `Boolean` | `false` | 是否置顶至顶部「个人收藏」分组。 |
| `group` | `Int` | `0` | 未置顶时的分组编号，同编号项归入同一张 `MochiListSection` 卡片。 |
| `icon` | `(@Composable (tint: Color) -> Unit)?` | `null` | 行尾 `22.dp` 符号图标插槽。 |
| `onClick` | `() -> Unit` | 必填 | 点击操作行时执行的回调。 |

`MochiShareAction.copy(...)` 可复制当前操作项并按需覆盖指定字段（例如切换 `pinned` 状态）。

## 默认值（`MochiShareSheetDefaults`）

| 名称 | 值 | 说明 |
|---|---|---|
| `PreviewThumbnailSize` | `48.dp` | 预览头部左侧缩略图边长。 |
| `PreviewThumbnailCorner` | `12.dp` | 预览缩略图 圆角半径。 |
| `ContactCellWidth` | `74.dp` | 近期联系人单项宽度。 |
| `ContactAvatarSize` | `56.dp` | 近期联系人圆形头像直径。 |
| `ContactBadgeSize` | `20.dp` | 联系人右下角渠道角标直径。 |
| `TargetCellWidth` | `72.dp` | 应用目标单项宽度。 |
| `TargetIconSize` | `54.dp` | 应用目标方块边长。 |
| `TargetIconCorner` | `54.dp * 0.2237f` | 应用目标圆角半径（边长的 `22.37%`）。 |
| `ActionIconSize` | `22.dp` | 操作行尾部图标槽位边长。 |
| `colors(...)` | `MochiShareSheetColors` | 读取 `MochiDefaults.sheetBackground()` 与 `MochiTheme.colorScheme` 构建默认配色。 |

### `MochiShareSheetColors`（`MochiShareSheetDefaults.colors(...)`）

| 名称 | 默认值 | 说明 |
|---|---|---|
| `sheetBackground` | `MochiDefaults.sheetBackground()` | 面板不透明态底色（开启面板玻璃时，半屏悬浮态透出底层玻璃，展开至全屏时过渡到此颜色）。 |
| `title` | `MochiTheme.colorScheme.onSurface` | 预览主标题、联系人名称、目标标签与操作行主文案颜色。 |
| `subtitle` | `MochiTheme.colorScheme.onSurfaceVariant` | 预览副标题、联系人分发渠道与次要说明文字颜色。 |
| `accent` | `MochiTheme.colorScheme.primary` | 预览选项胶囊与编辑子页添加收藏按钮强调色。 |
| `destructive` | `MochiTheme.colorScheme.error` | 警示操作行与编辑子页移除收藏按钮颜色。 |
| `thumbnailContainer` | `MochiDefaults.fill()` | 顶部预览缩略图圆角底块颜色。 |
| `targetContainer` | 浅色 `surfaceContainerLowest` / 深色 `surfaceContainerHigh` | 应用目标连续圆角方块与联系人渠道角标托底表面色。 |
| `divider` | `MochiTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)` | 预览头部与横向条带之间的细分隔线颜色。 |
