# MochiMarkdown

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/markdown.md)

Shows Markdown text with the current theme. Use it for changelogs, agreements and READMEs. Fonts and colors follow the theme, so dark mode needs no extra work.

## Add the dependency

This module is optional. Add it separately with the same version as `mochi-compose`.

```kotlin
dependencies {
    implementation("io.github.feice11:mochi-markdown:<version>")
}
```

## Show a piece of text

<!-- snippet: markdown -->
```kotlin
@Composable
fun ReleaseNotes() {
    MochiMarkdown("## What's new\n\n- Fixed **sync failures**\n- Read the [full notes](https://example.com)")
}
```

`MochiMarkdown` does not scroll and adds no padding or background, the surrounding page decides those. Wrap it in `SelectionContainer` to make the text selectable.

## Show long text

When an agreement or README spans several screens, parse it in the background and place it in a `LazyColumn`. Only the visible part is laid out, so scrolling stays smooth.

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

- Do not add `verticalArrangement` spacing to the `LazyColumn`. Paragraphs already have spacing, and more would break the bar beside quotes.
- You can also pass long text to `MochiMarkdown` directly. Above about 2,000 characters it parses in the background and stays empty until then, so the raw source never flashes.
- To have content as soon as a page opens, call `parseMochiMarkdown` before navigating and pass the result. It holds no colors and stays valid after a theme change.

## Handle links

Without `onLinkClick`, links open through the system, and only `http`, `https` and `mailto` are allowed. Links with other schemes and relative addresses appear as plain text.

Pass `onLinkClick` to open pages inside your app. Every link goes through it first. Return `true` when you handled the link, or `false` to apply the rule above.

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
> When the text comes from the network, the callback can receive any scheme. Handle only addresses you recognize and never pass them straight to an `Intent`.

Keyboard users move between links with Tab and open one with Enter. Android screen readers can also jump between headings and open links from the links menu.

## Supported syntax

| Syntax | How it appears |
|---|---|
| Headings | Levels one to six. Levels four to six share a size. |
| Bold, italic, strikethrough, inline code | Can be nested. |
| Lists | Ordered, unordered, nested and task lists. Task lists show their state and cannot be toggled. |
| Quotes | A bar on the side. Quotes can contain lists and code. GitHub `[!NOTE]` alerts also appear as quotes. |
| Code blocks | Monospace without wrapping, with horizontal scrolling. No syntax highlighting. |
| Tables | Column alignment is supported. Wide tables scroll horizontally. |
| Links | Inline and reference links, bare web addresses, and email addresses in angle brackets. |
| Images | Only the alternative text, without network access. Images without it are skipped. |

Not supported:

- HTML is not rendered. Tags are ignored and the text between them is shown. Scripts, styles and comments are dropped entirely.
- Math, footnotes and anchor jumps are not processed and appear as written.

## Parameters

`MochiMarkdown` has two versions. The first parameter is either the source text or a parsed document, the rest are the same.

| Parameter | Type | Default | Description |
|---|---|---|---|
| `text` | `String` | Required | The Markdown source. |
| `document` | `MochiMarkdownDocument` | Required | The result of `parseMochiMarkdown`, complete from the first frame. |
| `modifier` | `Modifier` | `Modifier` | Fills the available width by default. |
| `onLinkClick` | `((String) -> Boolean)?` | `null` | Called when a link is clicked. Returns whether it was handled. |
| `style` | `MochiMarkdownStyle` | `MochiMarkdownDefaults.style()` | Fonts, colors and spacing. |

`LazyListScope.mochiMarkdown` takes the same parameters. Its `modifier` applies to each paragraph, and a `null` `style` uses the default.

## MochiMarkdownDefaults

Pass only what you want to change to `MochiMarkdownDefaults.style()`. The rest follows the theme.

| Name | Value | Description |
|---|---|---|
| `BlockSpacing` | `12.dp` | Space between paragraphs. Spacing around headings and list items is derived from it. |
| `style(text)` | `MochiTheme.textStyles.body` with 1.5 line height | Body text. List indentation follows its size. |
| `style(heading1, heading2)` | Bold `titleLarge`, and the same font at `19.sp` semibold | First and second level headings. |
| `style(heading3, heading4)` | `navTitle`, semibold `subhead` | Third level headings, and levels four to six. |
| `style(code)` | Monospace `footnote` | Code blocks. Inline code uses only its font. |
| `style(secondaryColor)` | `onSurfaceVariant` | Quoted text, bullets and numbers. |
| `style(linkColor)` | `primary` | Links. |
| `style(codeContainer)` | Translucent `onSurface` | Code background, visible on cards and gray pages. |
| `style(dividerColor)` | `outlineVariant` | Dividers, table lines and the quote bar. |
| `style(codeShape)` | `MochiTheme.shapes.medium` | Corners of code blocks. |
| `style(blockSpacing)` | `BlockSpacing` | Space between paragraphs. |
