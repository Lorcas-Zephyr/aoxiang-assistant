# 列表与详情

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/list-detail.md)

宽屏上左边显示列表、右边显示详情，窄屏上一次只显示一个。适合邮件、设置这类应用。

宽度达到 `840dp` 时并排显示，否则由 `showDetail` 决定显示哪一个。选中了哪一项，以及窄屏上的返回，都由应用处理。

## 选择与返回

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiListDetailScaffold

@Composable
fun FolderBrowser() {
    var folder by rememberSaveable { mutableStateOf<String?>(null) }
    MochiListDetailScaffold(
        showDetail = folder != null,
        listPane = {
            MochiListSection {
                for (name in listOf("照片", "视频")) {
                    MochiListRow(
                        title = name,
                        checked = folder == name,
                        onClick = { folder = name },
                    )
                }
            }
        },
    ) {
        val current = folder
        if (current == null) {
            Text("请选择文件夹")
        } else {
            MochiListSection {
                MochiListRow(title = current, value = "关闭", onClick = { folder = null })
            }
        }
    }
}
```

调用方管理选中项与返回操作。单栏下，按返回键时先清除选择，再次返回时退出页面。骨架会为隐藏的栏保留 `rememberSaveable` 状态。两栏分别管理滚动。

分栏时用的是父布局分配给骨架、扣除左右安全区后剩下的宽度。[标题骨架](navbar.md)默认将正文限制在 `640dp` 以内。可以把双栏放到标题骨架外，或在外层标题骨架上[覆盖宽度上限](../guide/wide-screens.md)。

## 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `showDetail` | `Boolean` | 必填 | 单栏下为 `true` 时显示详情，为 `false` 时显示列表。展开档同时显示两栏。 |
| `listPane` | `@Composable () -> Unit` | 必填 | 列表或其他选择控件。 |
| `modifier` | `Modifier` | `Modifier` | 作用于容器。 |
| `listWidth` | `Dp` | `MochiListDetailDefaults.ListWidth` | 必须大于零，最多占扣除间距后剩余宽度的一半。 |
| `paneSpacing` | `Dp` | `MochiDefaults.SectionSpacing` | 不得小于零，最多占可用宽度的三分之一。 |
| `detailPane` | `@Composable () -> Unit` | 必填 | 选中项详情或空状态。 |

## 默认值

| 名称 | 值 | 说明 |
|---|---|---|
| `MochiDefaults.ExpandedWidth` | `840dp` | 显示双栏所需的最小可用宽度。 |
| `MochiListDetailDefaults.ListWidth` | `320dp` | 列表首选宽度。 |
| `MochiDefaults.SectionSpacing` | `28dp` | 两栏间距。 |

可用宽度为 `840dp` 时，按默认值排版，详情占 `492dp`。单栏下，可见的一栏占满可用宽度。
