# 隐私遮罩

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/privacy.md)

遮住余额、手机号、照片等敏感内容，点击后再显示。遮住时屏幕上不会画出原内容，截图也无法还原，读屏同样读不到。

- 遮住一小块内容：`Modifier.mochiPrivacy`。
- 内容可能被选中和复制：`MochiPrivacyBox`。
- 应用切到后台时遮住整个页面：`MochiPrivacyScreen`。只遮住其中一块用 `Modifier.mochiPrivacyOnBackground`。

## 基本用法

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.privacy.MochiPrivacyBox
import ui.feice.mochi.effect.privacy.MochiPrivacyScreen
import ui.feice.mochi.effect.privacy.MochiPrivacyStyle
import ui.feice.mochi.effect.privacy.mochiPrivacy
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.shape.MochiRoundedRectangle

var codeHidden by rememberSaveable { mutableStateOf(true) }
var balanceHidden by rememberSaveable { mutableStateOf(true) }
var noteHidden by rememberSaveable { mutableStateOf(true) }

// 1. 页面级后台自动打码：仅在当前页面挂载期间生效
MochiPrivacyScreen(enabled = true) {
    // 2. 列表行尾按内容选用不同遮罩样式与过渡
    MochiListSection(header = "账户") {
        MochiListRow(
            title = "动态验证码",
            onClick = { codeHidden = !codeHidden },
            trailing = {
                Text(
                    text = "492 817",
                    modifier = Modifier.mochiPrivacy(
                        hidden = codeHidden,
                        style = MochiPrivacyStyle.Particles,
                        shape = MochiRoundedRectangle(6.dp),
                    ),
                )
            },
        )
        MochiListRow(
            title = "可用余额",
            onClick = { balanceHidden = !balanceHidden },
            trailing = {
                Text(
                    text = "¥ 128,450.00",
                    modifier = Modifier.mochiPrivacy(
                        hidden = balanceHidden,
                        style = MochiPrivacyStyle.Frosted,
                        shape = MochiRoundedRectangle(6.dp),
                    ),
                )
            },
        )
    }
}

// 3. 容器级遮盖：一并禁用外层 SelectionContainer 选词拷贝
MochiPrivacyBox(
    hidden = noteHidden,
    style = MochiPrivacyStyle.Particles,
    onClick = { noteHidden = !noteHidden },
    hiddenContentDescription = "已隐藏备忘文本，点按查看",
) {
    Text("门禁密码 2408#，无线接入密钥 K9m4-Qp72")
}
```

## 遮罩样式、专属过渡与防还原机制

| 样式 | 视觉形态 | 显隐弹簧过渡（均可中途打断折返） |
|---|---|---|
| `MochiPrivacyStyle.Particles` | 默认样式。缓慢飘动的细小颗粒：文字上使用与文字相近的颜色，图片上叠加在模糊的底色上 | 从点击的位置向外散开；重新遮住时聚拢 |
| `MochiPrivacyStyle.Frosted` | 基于低清高斯预平滑色块做四抽头三次 B 样条连续插值、鲜艳度提亮与三角分布微抖动，呈现没有色块和色带的毛玻璃，不保留任何字形高频特征。 | 整块区域的光学高斯模糊半径从 `24.dp` 平滑收回至清晰对焦；重新遮盖时反向失焦并合拢磨砂雾层。 |
| `MochiPrivacyStyle.Redacted` | 使用与主题表面调和的连续圆角实色块完全覆盖，不读取原内容的任何颜色信息。 | 实色涂抹块像擦除一样从起始侧（LTR 从左向右、RTL 从右向左）平滑抹开；重新遮盖时反向推回覆盖。 |

- **看不出原内容**：遮住时只使用很少量的颜色信息，看不出字数，也无法从截图还原。
- **随时切换**：显示或隐藏的动画途中可以反向，还没有显示的部分不会提前露出。
- **减弱动态效果**：系统关闭动画或 `LocalMochiReduceMotion` 为 `true` 时，显隐状态直接切换，点云保持静止帧，不启动连续帧循环。

## 后台自动打码与平台边界

`MochiPrivacyScreen` 与 `Modifier.mochiPrivacyOnBackground` 在组件挂载且 `enabled = true` 期间监听宿主状态，卸载或关闭开关时自动按引用计数恢复窗口标志，不影响其他页面。

| 平台与版本 | 界面遮盖时机 | 最近任务缩略图与截屏边界 |
|---|---|---|
| Android 13+ | 立即遮住页面，回来后再显示 | 默认不显示页面缩略图，前台仍可截屏。选择 `SecureWindow` 时，前台也不能截屏和录屏 |
| Android 6–12L | 同上 | 默认会同时禁止这个页面截屏，因为系统没有单独隐藏缩略图的方法。需要允许截屏时传 `RecentsOnly`，但缩略图不保证完全遮住 |
| Desktop（Alpha） | 窗口失去焦点或最小化时遮住，重新获得焦点后显示 | 系统任务视图的缩略图由操作系统决定，`MochiRecentsPolicy` 不起作用 |

## 性能

- **旧设备**：Android 6–9 上颗粒较少，动画简化，遮挡效果不变。
- **省电**：看不见、已经显示或应用在后台时，颗粒会停止运动。

## 参数

### `Modifier.mochiPrivacy`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `hidden` | `Boolean` | 必填 | 是否处于隐私遮盖状态。 |
| `style` | `MochiPrivacyStyle` | `MochiPrivacyStyle.Particles` | 遮罩视觉样式（`Particles`、`Frosted`、`Redacted`）。 |
| `shape` | `Shape` | `MochiPrivacyDefaults.Shape` | 遮罩裁剪轮廓（圆角或其他 `Shape`）。 |
| `onClick` | `(() -> Unit)?` | `null` | 非空时由遮罩拦截轻点（不阻断外层列表滚动）并触发回调。 |
| `hiddenContentDescription` | `String?` | `null` | 隐藏态替代子树暴露给读屏服务的说明；为 `null` 且无 `onClick` 时对无障碍隐藏。 |
| `blockTouchesWhenHidden` | `Boolean` | `false` | `hidden = true` 且 `onClick == null` 时是否拦截投向内部子控件的手势。 |
| `revealOrigin` | `Offset` | `Offset.Unspecified` | `Particles` 散逸起点（局部像素坐标）；未指定时优先取最近触点，否则取中心。 |

### `MochiPrivacyBox`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `hidden` | `Boolean` | 必填 | 是否处于隐私遮盖状态；为 `true` 时同步挂载 `DisableSelection` 禁止跨节点选词复制。 |
| `modifier` | `Modifier` | `Modifier` | 外层修饰符。 |
| `style` | `MochiPrivacyStyle` | `MochiPrivacyStyle.Particles` | 遮罩视觉样式。 |
| `shape` | `Shape` | `MochiPrivacyDefaults.Shape` | 遮罩裁剪轮廓。 |
| `onClick` | `(() -> Unit)?` | `null` | 可选点击回调。 |
| `hiddenContentDescription` | `String?` | `null` | 隐藏态无障碍替代文本。 |
| `blockTouchesWhenHidden` | `Boolean` | `true` | `hidden = true` 且 `onClick == null` 时是否拦截内部子控件触摸。 |
| `contentAlignment` | `Alignment` | `Alignment.TopStart` | 容器内子元素对齐方式。 |
| `content` | `@Composable BoxScope.() -> Unit` | 必填 | 被保护的内容插槽。 |

### `MochiPrivacyScreen` 与 `Modifier.mochiPrivacyOnBackground`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | `MochiPrivacyScreen` 外层修饰符。 |
| `enabled` | `Boolean` | `true` | 是否启用退后台自动打码与系统最近任务缩略图保护。 |
| `style` | `MochiPrivacyStyle` | `MochiPrivacyStyle.Particles` | 后台遮罩样式。 |
| `recentsPolicy` | `MochiRecentsPolicy` | `MochiRecentsPolicy.Auto` | 最近任务缩略图保护策略（`Auto`、`RecentsOnly`、`SecureWindow`、`None`）。 |
| `shape` | `Shape` | `RectangleShape` | `mochiPrivacyOnBackground` 的遮罩轮廓形状。 |
| `onBackgroundPrivacyChange` | `((Boolean) -> Unit)?` | `null` | 后台遮盖状态变化时的可选通知回调。 |
| `content` | `@Composable BoxScope.() -> Unit` | 必填 | `MochiPrivacyScreen` 的页面内容插槽。 |

## 默认值

### `MochiPrivacyDefaults`

| 名称 | 值 | 说明 |
|---|---|---|
| `CornerRadius` | `8.dp` | 默认遮罩圆角半径。 |
| `Shape` | `MochiRoundedRectangle(8.dp)` | 默认圆角遮罩形状。 |
| `MinSampleCellSize` | `14.dp` | 低分辨率颜色采样的最小单格宽高。 |
| `MaxSampleGrid` | `16` | 低分辨率宏观平滑网格单边最大格数（最高 `16×16`）。 |
| `MaxParticleCount` | `1800` | 着色器路径大面积自适应间距的逻辑粒子数上限。 |
| `MaxFallbackParticles` | `220` | 无着色器 Canvas 批量点回退路径的单节点粒子数上限。 |
| `RevealFeather` | `32.dp` | 点云触点散逸与聚拢边缘的羽化宽度。 |
| `FrostedBlurRadius` | `24.dp` | `Frosted` 显隐过渡时的峰值光学高斯模糊半径。 |
| `RedactedWipeFeather` | `14.dp` | `Redacted` 单侧擦除与遮回边缘的羽化宽度。 |
| `redactedColor()` | 主题派生 `Color` | `Redacted` 实色涂抹块随深浅色模式计算的容器填充色。 |
