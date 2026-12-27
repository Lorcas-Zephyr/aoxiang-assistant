# MochiMarkdown

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/markdown.md)

把 Markdown 文字按当前主题显示出来，适合更新日志、协议和 README。字体、颜色跟随主题，深色模式不用另外处理。

## 添加依赖

这是可选模块，需要单独添加，版本号与 `mochi-compose` 保持一致。

```kotlin
dependencies {
    implementation("io.github.feice11:mochi-markdown:<version>")
}
```

## 显示一段文字

<!-- snippet: markdown -->
```kotlin
@Composable
fun ReleaseNotes() {
    MochiMarkdown("## 更新内容\n\n- 修复**同步失败**\n- 查看[完整说明](https://example.com)")
}
```

`MochiMarkdown` 自己不滚动，也没有边距和底色，由外面的页面决定。要让文字可以选取，外面包一层 `SelectionContainer`。

## 显示长文

协议、README 有好几屏时，先在后台解析，再放进 `LazyColumn`。这样只排版看得见的部分，滚动更流畅。

<!-- snippet: markdown-lazy -->
```kotlin
@Composable
fun LicensePage(text: String) {
    val document by produceState<MochiMarkdownDocument?>(null, text) {
        value = withContext(Dispatchers.Default) { parseMochiMarkdown(text) }
    }
    LazyColumn(contentPadding = PaddingValues(16.dp)) {
        document?.let { mochiMarkdown(it) }
    }
}
```

- `LazyColumn` 不要再设置 `verticalArrangement` 间距，段落之间已经留好距离，另加间距会让引用左侧的竖线断开。
- 直接把长文传给 `MochiMarkdown` 也可以。超过约两千字时它会在后台解析，完成前是空白的，不会闪出原文。
- 想让页面一打开就有内容，在进入页面前调用 `parseMochiMarkdown`，把结果传进来。解析结果不含颜色，切换主题后仍然可用。

## 处理链接

不传 `onLinkClick` 时，链接交给系统打开，只允许 `http`、`https` 和 `mailto`。其他协议和相对地址显示为普通文字。

需要在应用内打开页面时传入 `onLinkClick`，所有链接都会先经过它。返回 `true` 表示已经处理，返回 `false` 则按上面的规则交给系统。

```kotlin
MochiMarkdown(
    text = readme,
    onLinkClick = { url ->
        val page = url.removePrefix("app://")
        if (page != url) navigator.push(page)
        page != url
    },
)
```

> [!WARNING]
> 内容来自网络时，回调收到的地址可能是任何协议。只处理自己认识的地址，不要把它直接交给 `Intent`。

键盘用户按 Tab 在链接之间移动，按回车打开。Android 的读屏还可以按标题跳转，并从链接菜单打开链接。

## 支持的语法

| 语法 | 显示方式 |
|---|---|
| 标题 | 一到六级，四级以下字号相同。 |
| 粗体、斜体、删除线、行内代码 | 可以互相嵌套。 |
| 列表 | 有序、无序、嵌套和任务列表。任务列表只显示状态，不能勾选。 |
| 引用 | 左侧一条竖线，里面可以有列表和代码。GitHub 的 `[!NOTE]` 提示块也按引用显示。 |
| 代码块 | 等宽字体，不换行，可以横向滚动。没有语法高亮。 |
| 表格 | 支持对齐方式，放不下时横向滚动。 |
| 链接 | 行内链接、引用式链接，以及直接写在正文里的网址和尖括号里的邮箱。 |
| 图片 | 只显示替代文字，不联网。没有替代文字的图片不显示。 |

不支持的内容：

- HTML 不渲染。标签会被忽略，标签之间的文字照常显示，脚本、样式和注释整段丢弃。
- 数学公式、脚注和锚点跳转不处理，按原文显示。

## 参数

`MochiMarkdown` 有两个版本，第一个参数分别是原文和解析结果，其余参数相同。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `text` | `String` | 必填 | Markdown 原文。 |
| `document` | `MochiMarkdownDocument` | 必填 | `parseMochiMarkdown` 的结果，第一帧就有完整内容。 |
| `modifier` | `Modifier` | `Modifier` | 默认占满可用宽度。 |
| `onLinkClick` | `((String) -> Boolean)?` | `null` | 点击链接时调用，返回是否已经处理。 |
| `style` | `MochiMarkdownStyle` | `MochiMarkdownDefaults.style()` | 字体、颜色和间距。 |

`LazyListScope.mochiMarkdown` 的参数含义相同，`modifier` 用于每一段，`style` 传 `null` 时使用默认样式。

## MochiMarkdownDefaults

在 `MochiMarkdownDefaults.style()` 里只写要改的部分，其余跟随主题。

| 名称 | 值 | 说明 |
|---|---|---|
| `BlockSpacing` | `12.dp` | 段落间距，标题前后和列表各项的距离按比例推算。 |
| `style(text)` | `MochiTheme.textStyles.body`，1.5 倍行高 | 正文。列表缩进跟随它的字号。 |
| `style(heading1, heading2)` | `titleLarge` 粗体，以及同字体的 `19.sp` 半粗 | 一级和二级标题。 |
| `style(heading3, heading4)` | `navTitle`，`subhead` 半粗 | 三级标题，四到六级标题。 |
| `style(code)` | `footnote` 等宽字体 | 代码块。行内代码只用它的字体。 |
| `style(secondaryColor)` | `onSurfaceVariant` | 引用文字、列表符号和编号。 |
| `style(linkColor)` | `primary` | 链接。 |
| `style(codeContainer)` | 半透明的 `onSurface` | 代码底色，放在卡片或灰色页面上都能看清。 |
| `style(dividerColor)` | `outlineVariant` | 分隔线、表格横线和引用竖线。 |
| `style(codeShape)` | `MochiTheme.shapes.medium` | 代码块的圆角。 |
| `style(blockSpacing)` | `BlockSpacing` | 段落间距。 |
