# 单选按钮

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/radio-button.md)

从几个选项里只选一个，适合选项需要说明、或希望全部列出来的情况。选项很短时用[分段选择器](segmented.md)，可以选多个时用[勾选框](switch.md)。

放在 `MochiListRow` 里时让整行可点：给行传 `onClick`、`selected` 和 `role = Role.RadioButton`，按钮的 `onClick` 传 `null`。单独使用时，给外层加 `Modifier.selectableGroup()`，并为每个按钮设置读屏名称。

## 基本用法

```kotlin
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import ui.feice.mochi.basic.MochiRadioButton

var bitrate by rememberSaveable { mutableIntStateOf(256) }
Column(Modifier.selectableGroup()) {
    listOf(128, 256, 320).forEach { rate ->
        MochiRadioButton(
            selected = bitrate == rate,
            onClick = { bitrate = rate },
            modifier = Modifier.semantics { contentDescription = "$rate kbps" },
        )
    }
}
```

## 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `selected` | `Boolean` | 必填 | 是否绘制中心选中圆点。 |
| `onClick` | `(() -> Unit)?` | 必填 | 点击回调；传 `null` 时仅展示状态，便于外层整行接管点击。 |
| `modifier` | `Modifier` | `Modifier` | 作用于根节点。 |
| `enabled` | `Boolean` | `true` | 是否可选择；为 `false` 时不透明度降为 `0.4f`（`MochiDefaults.DisabledAlpha`）。 |
| `colors` | `MochiRadioButtonColors` | `MochiRadioButtonDefaults.colors()` | 选中与未选中配色（`MochiRadioButtonColors(selected, unselected)`）。 |

## 默认值

| 名称 | 值 | 说明 |
|---|---|---|
| `MochiRadioButtonDefaults.Size` | `24.dp` | 圆环外径。 |
| `MochiRadioButtonDefaults.TouchSize` | `44.dp` | 独立按钮最小触控热区。 |
| `MochiRadioButtonDefaults.colors(selected, unselected)` | `primary` / `outline` | 返回选中态与未选中态的 `MochiRadioButtonColors`。 |
