# 上下文菜单

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/context-menu.md)

长按卡片、图片或消息，或者用鼠标右键点击它们时，显示预览和相关操作。点击按钮打开的菜单用[下拉菜单](dropdown.md)，选中文字后的横向操作条用[编辑菜单](edit-menu.md)。

有两种用法：

- 不传 `preview`：原来的内容抬起来，旁边出现菜单，适合聊天消息和列表行。靠近屏幕边缘时会自动移到放得下的位置。
- 传入 `preview`：展开成更大的预览，适合图片和链接。设置 `onPreviewClick` 后，点击预览可以打开完整页面。

同一页还介绍可以放在消息上方的表情回应条 `MochiReactionBar`，以及显示网页内容的 `MochiWebPreviewCard`（只支持 Android）。

使用前需要知道：

- 长按期间内容会略微缩小，普通点击和滚动不受影响。
- 鼠标右键按下就打开，不用等长按，内容也不会先缩小。桌面端和 Android 外接鼠标都可以用；有些 Android 设备把右键当作返回键，这时右键不会打开菜单。
- 打开菜单的那次右键不会传给内容，内容自己的点击和右键菜单都不会触发。菜单互相嵌套时，只打开最里面的一个。
- 菜单打开后，在空白处点左键或右键都会关闭。在另一个内容上点右键也是先关闭，再点一次才打开那里的菜单。
- 长按打开后手指不用离开屏幕，滑到某一项再松手就会选中。
- `enabled` 为 `false` 或 `items` 为空时不能打开菜单，内容自己的点击仍然有效。
- 预览照片时，先给说明文字留出位置，再用 `ContentScale.Fit` 显示图片。窗口较矮时，固定高度的图片可能把说明挤出去。

## 基本用法

```kotlin
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiContextMenu
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.shape.MochiRoundedRectangle

val cardRadius = 20.dp

MochiContextMenu(
    items = persistentListOf(
        MochiItem(
            label = "拷贝",
            icon = { tint -> MochiLucideIcon("copy", tint = tint) },
        ),
        MochiItem(
            label = "删除",
            destructive = true,
            divider = true,
            icon = { tint -> MochiLucideIcon("trash", tint = tint) },
        ),
    ),
    onItemClick = { index -> /* 处理一级菜单点击 */ },
    shape = MochiRoundedRectangle(cardRadius),
    cornerRadius = cardRadius,
) {
    PhotoThumbnailCard()
}
```

> [!IMPORTANT]
> `content` 会在原位布局与浮层预览中各组合一次。请将可读写状态提升至 `MochiContextMenu` 外部，避免在 `content` 内部持有局部 `remember` 状态。

### 富预览容器形变与网页预览卡片（`MochiWebPreviewCard`）

以下 Android 示例通过 `preview` 显示实时网页，轻点后由 `onPreviewClick` 在 [`MochiBrowserSheet`](browser-sheet.md) 中打开链接。

desktop 目标不支持 WebView。`MochiWebPreviewCard` 不显示内容，也不发起网络请求。`preview` 插槽仍可传入标题和缩略图等 Compose 内容。

```kotlin
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiBrowserSheet
import ui.feice.mochi.basic.MochiContextMenu
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiWebPreviewCard
import ui.feice.mochi.basic.rememberMochiBrowserState
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.shape.MochiRoundedRectangle

val browser = rememberMochiBrowserState()
val url = "https://github.com/feice11/mochi"

MochiContextMenu(
    items = persistentListOf(
        MochiItem(
            label = "打开链接",
            icon = { MochiLucideIcon("compass", tint = it) },
            onClick = { browser.open(url) },
        ),
        MochiItem(
            label = "拷贝链接",
            divider = true,
            icon = { MochiLucideIcon("copy", tint = it) },
            onClick = { copyToClipboard(url) },
        ),
    ),
    shape = MochiRoundedRectangle(18.dp),
    cornerRadius = 18.dp,
    previewCornerRadius = 24.dp,
    onPreviewClick = { browser.open(url) },
    preview = {
        MochiWebPreviewCard(
            url = url,
            title = "Mochi 开源仓库",
        )
    },
) {
    LinkBookmarkRow()
}

MochiBrowserSheet(browser)
```

### 聊天气泡快捷表情回应条（`MochiReactionBar`）

把 `MochiReactionBar` 放进 `accessory`，它会和菜单一起出现。放不下时可以横向滚动，按住滑动可以挑选表情：

```kotlin
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiContextMenu
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiReactionBar
import ui.feice.mochi.basic.MochiReactionItem
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.theme.LocalContentColor

val reactions = persistentListOf(
    MochiReactionItem("heart", "爱心", selectedTint = Color(0xFFFF2D55)) { selected ->
        MochiLucideIcon(
            name = "heart",
            style = MochiIconStyle.Filled,
            tint = if (selected) Color(0xFFFF2D55) else LocalContentColor.current,
            size = 20.dp,
        )
    },
    MochiReactionItem("up", "赞同", selectedTint = Color(0xFF007AFF)) { selected ->
        MochiLucideIcon(
            name = "thumbs-up",
            style = MochiIconStyle.Filled,
            tint = if (selected) Color(0xFF007AFF) else LocalContentColor.current,
            size = 20.dp,
        )
    },
)

MochiContextMenu(
    items = persistentListOf(
        MochiItem(label = "回复", onClick = ::reply),
        MochiItem(label = "拷贝", onClick = ::copyMessage),
        MochiItem(label = "删除", destructive = true, divider = true, onClick = ::deleteMessage),
    ),
    accessory = { close ->
        MochiReactionBar(
            items = reactions,
            selectedIndex = currentReactionIndex,
            onSelect = { index ->
                updateReaction(index)
                close()
            },
        )
    },
) {
    MessageBubble()
}
```

## 参数

### `MochiContextMenu`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `items` | `List<MochiItem>` | 必填 | 菜单项列表（建议使用 `persistentListOf(...)`）；与[下拉菜单 `MochiDropdown`](dropdown.md)共用 `MochiItem`，列表为空时不拦截长按和右键 |
| `onItemClick` | `(Int) -> Unit` | `{}` | 一级菜单项选中回调，在该项自身的 `MochiItem.onClick` 之后执行；每项都自带 `onClick` 时可省略 |
| `modifier` | `Modifier` | `Modifier` | 作用于包裹容器的修饰符 |
| `enabled` | `Boolean` | `true` | 是否启用长按、右键触发与无障碍长按动作；菜单展开期间变为 `false` 时自动收起菜单 |
| `shape` | `Shape` | `MochiTheme.shapes.extraLarge` | 来源内容在原位与浮层中的外形轮廓 |
| `cornerRadius` | `Dp` | `28.dp` | 来源卡片圆角半径，用于计算投影及富预览形变起点圆角，应与 `shape` 一致 |
| `colors` | `MochiDropdownColors` | `MochiDropdownDefaults.dropdownColors()` | 菜单面板、滑动高亮、按压发光、危险项与阴影配色 |
| `behavior` | `MochiDropdownBehavior` | `MochiDropdownDefaults.behavior()` | 控制选项排版（`itemLayout`）、触觉档位（`hapticProfile`）与选中收起延迟（`dismissDelayMillis`）；水平对齐按卡片在窗口内的左右半区自动决定 |
| `physics` | `MochiDropdownPhysics` | `MochiDropdownDefaults.physics()` | 圆角平滑程度和拖出菜单时的拉伸幅度 |
| `motion` | `MochiMotion` | `MochiTheme.motionScheme.menu` | 控制开合弹簧、透明度曲线与菜单项错开显影（`stagger`）；纯色默认 `MochiMotions.Ios26`，液态玻璃模式下默认切换为 `MochiMotions.Ios27Menu` |
| `menuWidth` | `Dp` | `MochiDropdownDefaults.MenuWidth` | 菜单面板宽度（独立于卡片宽度；液态玻璃模式下默认宽度切换为 `250.dp`） |
| `blurBackdrop` | `Boolean` | `true` | 是否在展开期间对窗口底层页面施加 `22.dp` 实时毛玻璃模糊（需 `MochiGraphics.blur` 在 Skiko 或 AndroidX API 29+ 上可用，其中 API 29–30 需启用 GLSL，且图形档位为 `MochiGraphicsLevel.High` 或更高） |
| `previewCornerRadius` | `Dp` | `24.dp` | 传入 `preview` 时展开态富预览托盘的目标圆角半径 |
| `onPreviewClick` | `(() -> Unit)?` | `null` | 轻点已展开预览卡片时的提交回调（触发确认触感、收起菜单并执行回调） |
| `preview` | `(@Composable () -> Unit)?` | `null` | 可选的展开态富预览视图（如 `MochiWebPreviewCard`、会话消息速览或宽幅大图） |
| `accessory` | `(@Composable (close: () -> Unit) -> Unit)?` | `null` | 卡片顶部附件插槽（如 `MochiReactionBar`）；调用 `close()` 关闭整个上下文菜单 |
| `content` | `@Composable () -> Unit` | 必填 | 被包裹的目标内容（原位与浮层各组合一次） |

### `MochiReactionBar`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `items` | `ImmutableList<MochiReactionItem>` | 必填 | 回应条展示的回应项列表 |
| `onSelect` | `(Int) -> Unit` | 必填 | 点击或按住滑选松手时触发的下标回调 |
| `modifier` | `Modifier` | `Modifier` | 外部修饰符（默认条高 `46.dp`，单项热区 `38.dp`，间距 `4.dp`，左右内边距 `6.dp`） |
| `selectedIndex` | `Int` | `-1` | 当前已选中的回应项下标；`-1` 表示无选中项 |
| `onMoreClick` | `(() -> Unit)?` | `null` | 可选的尾部圆形「`+`」更多表情按钮回调；为 `null` 时不显示 |
| `colors` | `MochiReactionBarColors` | `MochiReactionBarDefaults.colors()` | 纯色胶囊底色、抬升阴影（`MochiTheme.shadows.raised`）、可选描边与同源选中态配色 |

### `MochiReactionItem`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `id` | `String` | 必填 | 稳定唯一标识，用作回应项组合键 |
| `contentDescription` | `String` | 必填 | 无障碍读屏播报描述 |
| `selectedTint` | `Color` | `Color.Unspecified` | 选中态图标与半透明圆底强调色；为 `Color.Unspecified` 时采用 `MochiReactionBarColors` 默认选中色 |
| `icon` | `@Composable (selected: Boolean) -> Unit` | 必填 | 图标内容插槽，参数指示当前项是否处于选中态（内部已注入 `LocalContentColor`） |

### `MochiReactionBarDefaults` 与 `MochiReactionBarColors`

`MochiReactionBarDefaults` 尺寸常量与配色工厂：

| 名称 | 值 | 说明 |
|---|---|---|
| `BarHeight` | `46.dp` | 回应条胶囊整体高度 |
| `ItemSize` | `38.dp` | 单个回应项与尾部「`+`」圆钮的圆形热区直径 |
| `ItemSpacing` | `4.dp` | 相邻回应项水平间距 |
| `HorizontalPadding` | `6.dp` | 胶囊左右内边距 |
| `colors(...)` | `MochiReactionBarColors` | 构建适配当前主题深浅色的回应条配色 |

`MochiReactionBarColors`（`MochiReactionBarDefaults.colors(...)`）：

| 名称 | 默认值 | 说明 |
|---|---|---|
| `container` | 浅色 `surfaceContainerLowest` / 深色 `surfaceContainerHigh` | 未启用菜单玻璃时的纯色胶囊底色 |
| `content` | `MochiTheme.colorScheme.onSurface` | 纯色模式下未选中回应图标颜色（启用玻璃时切换为 `MochiGlassContent.label`） |
| `selectedContainer` | `MochiDefaults.selectedIndicator()`（`secondaryContainer`） | `selectedTint` 未指定时的选中态圆形高亮底色，与底栏和下拉菜单选中色同源 |
| `selectedContent` | `MochiDefaults.selectedContent()`（优先 `tabSelected`，否则 `onSecondaryContainer`） | `selectedTint` 未指定时的选中态图标颜色 |
| `moreContainer` | `MochiDefaults.fill()` | 纯色模式下尾部可选「`+`」圆钮底色 |
| `moreContent` | `MochiTheme.colorScheme.onSurfaceVariant` | 纯色模式下尾部「`+`」圆钮图标着色 |
| `border` | `Color.Transparent` | 可选纯色胶囊描边颜色（默认不画装饰描边） |
| `shadow` | `MochiTheme.colorScheme.shadow` | 纯色模式下 `MochiTheme.shadows.raised` 双层投影基色 |

### `MochiWebPreviewCard`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `url` | `String` | 必填 | 目标网页地址，顶栏自动解析并展示主域名与连接安全图标 |
| `modifier` | `Modifier` | `Modifier` | 外部修饰符 |
| `title` | `String?` | `null` | 可选的预设页面标题；为空时自动采用网页加载解析出的 `<title>` |
| `html` | `String?` | `null` | 可选的内联 HTML 字符串；非空时通过 `loadDataWithBaseURL` 直接渲染，不发网络请求 |
| `baseUrl` | `String?` | `null` | 内联 `html` 的基准地址；为空时使用 `url` |
| `width` | `Dp` | `MochiWebPreviewDefaults.Width`（`348.dp`） | 预览卡片宽度 |
| `viewportHeight` | `Dp` | `MochiWebPreviewDefaults.ViewportHeight`（`400.dp`） | 实时网页内容视口高度 |
| `colors` | `MochiWebPreviewColors` | `MochiWebPreviewDefaults.colors()` | 顶栏、域名、分隔细线、加载进度条与视口底色配置 |
| `leadingIcon` | `(@Composable () -> Unit)?` | `null` | 可选的顶栏行首图标插槽；为空时按协议自动显示加密锁、警告或地球符号 |

### `MochiWebPreviewDefaults` 与 `MochiWebPreviewColors`

`MochiWebPreviewDefaults` 尺寸常量与配色工厂：

| 名称 | 值 | 说明 |
|---|---|---|
| `Width` | `348.dp` | 预览卡片默认宽度 |
| `ViewportHeight` | `400.dp` | 下方实时 `WebView` 视口默认高度 |
| `CornerRadius` | `24.dp` | 预览卡片默认圆角半径 |
| `HeaderHeight` | `42.dp` | 顶部紧凑 Safari 风格地址栏高度 |
| `ProgressHeight` | `2.dp` | 顶栏底部加载进度条高度 |
| `colors(...)` | `MochiWebPreviewColors` | 从当前主题构建网页预览卡片配色 |

`MochiWebPreviewColors`（`MochiWebPreviewDefaults.colors(...)`）：

| 名称 | 默认值 | 说明 |
|---|---|---|
| `container` | 浅色 `surfaceContainerLowest` / 深色 `surfaceContainerLow` | 网页 `WebView` 视口区域的不透明底色 |
| `header` | 浅色 `surfaceContainerLow` / 深色 `surfaceContainer` | 顶部紧凑地址栏底色 |
| `domain` | `MochiTheme.colorScheme.onSurface` | 顶栏主域名文字颜色 |
| `subtitle` | `MochiTheme.colorScheme.onSurfaceVariant` | 顶栏网页标题文字颜色 |
| `securityIcon` | `MochiTheme.colorScheme.onSurfaceVariant` | HTTPS 加密锁与通用地球图标着色 |
| `warningIcon` | `MochiTheme.colorScheme.error` | 明文 HTTP 连接警告图标着色 |
| `divider` | `MochiTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)` | 顶栏底部 `0.5.dp` 分隔细线颜色 |
| `progress` | `MochiTheme.colorScheme.primary` | 顶栏加载进度条颜色 |

## 子菜单、自定义面板与共享引擎

- **多级子菜单（`MochiItem.submenu`）与二级面板（`MochiItem.panel`）**：选中带 `submenu` 或 `panel` 的菜单项时菜单保持打开，在父菜单上方以水滴托盘动画展开一张叠加卡片，父菜单同时缩小 `6%`、压暗 `5%`；点击顶部返回行、外部区域或按返回键逐级收起。
- 主题开启菜单玻璃时，菜单和 `MochiReactionBar` 都显示为玻璃。
- **`WebView` 渲染隔离与生命周期**：`MochiWebPreviewCard` 内部自动包裹 `MochiMaterialsScope(MochiMaterials())` 隔离玻璃采样，视口容器拦截触摸事件使轻点手势透传给外层 `onPreviewClick`，并在浮层卸载时停止加载、清空页面并销毁内核实例。
