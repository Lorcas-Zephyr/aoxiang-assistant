# 可展开的长文字

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/expandable-text.md)

长文字先显示前几行，末尾是「展开」，点一下看全文，再点「收起」恢复。适合简介、评论和更新说明。文字本来就放得下时，不会出现「展开」。

```kotlin
import androidx.compose.runtime.Composable
import ui.feice.mochi.effect.content.MochiExpandableText

@Composable
fun Summary(text: String) {
    MochiExpandableText(text, expandLabel = "展开", collapseLabel = "收起")
}
```

只有一行、想让它自己滚动显示完，用[跑马灯文字](marquee-text.md)。

## 自己保存展开状态

需要在别处读取或改变展开状态时，传入 `expanded` 和 `onExpandedChange`。

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ui.feice.mochi.effect.content.MochiExpandableText

var expanded by rememberSaveable { mutableStateOf(false) }
MochiExpandableText(
    text = summary,
    expanded = expanded,
    onExpandedChange = { expanded = it },
    expandLabel = "展开",
    collapseLabel = "收起",
)
```

## 带链接的文字

`text` 也可以是 `AnnotatedString`，里面的链接照常点击。

```kotlin
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import ui.feice.mochi.effect.content.MochiExpandableText

val notes = buildAnnotatedString {
    append("完整的更新内容见")
    withLink(LinkAnnotation.Url("https://example.com/changelog")) { append("更新日志") }
    append("。")
}
MochiExpandableText(notes, expandLabel = "展开", collapseLabel = "收起")
```

## 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `text` | `String` 或 `AnnotatedString` | 必填 | 完整的文字。 |
| `expanded` | `Boolean` | 必填 | 是否显示全文。 |
| `onExpandedChange` | `(Boolean) -> Unit` | 必填 | 点「展开」时收到 `true`，点「收起」时收到 `false`。 |
| `expandLabel` | `String` | 必填 | 收起时末尾的操作文字。 |
| `collapseLabel` | `String` | 必填 | 展开后末尾的操作文字。 |
| `modifier` | `Modifier` | `Modifier` | 作用于整个组件。 |
| `collapsedLines` | `Int` | `3` | 收起时显示几行，至少为 1。 |
| `color` | `Color` | `Color.Unspecified` | 正文颜色，默认沿用样式或所在容器的颜色。 |
| `style` | `TextStyle` | `LocalTextStyle.current` | 正文样式，操作文字的字号与它相同。 |

自己记住状态的重载没有 `expanded` 和 `onExpandedChange`，多一个参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `initiallyExpanded` | `Boolean` | `false` | 第一次显示时是否展开。换了 `text` 后也回到这个状态。 |

## 行为

- 末行较长时，尾部淡出，给「展开」让开位置。淡出的是文字自身，放在任何底色或图片上都可以。
- 展开时已经显示的文字不移动，下面的内容跟着平移。动画途中再点一次，会从当前高度往回走。
- 全文最后一行放得下「收起」时，高度与普通文字相同。放不下时，「收起」另起一行。
- 从长文字的末尾收起时，所在的滚动容器会把开头带回屏幕。
- 读屏会读出全文，并提供展开和收起两个动作。
- 收起时如果还有链接藏在后面，键盘只会停在「展开」上，展开后可以逐个选中链接。
- 开启减弱动态效果后，点击立即显示结果。

组件自己带有高度动画，外面不要再加 `mochiAnimateHeight`。放在 `MochiListSection` 里时不用额外设置。
