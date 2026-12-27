# 图片灯箱与焦点镜头

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/spotlight.md)

看清图片的两种方式：

- `MochiLightbox`：点击缩略图后放大到全屏，可以双击缩放，拖动图片关闭。
- `MochiFocusLens`：放大手指附近的一小块，其余部分变模糊，适合查看局部细节。

## 背景模糊架构与减弱动态效果

- `MochiLightbox` 要和页面放在同一层，并写在页面后面，不能放进页面里，否则背景无法模糊。
- Skiko 和 AndroidX API 29+（API 29–30 需 GLSL）支持背景模糊。渲染时根据半径选择 `1×`、`2×` 或 `4×` 降采样，越界采样沿用边缘像素。`MochiGraphics.blur` 为 `false` 或缺少所需背景源时，组件使用 `fallbackScrimColor`。
- **减弱动态效果（`LocalMochiReduceMotion`）**：系统关闭动画或 `LocalMochiReduceMotion` 为 `true` 时，展开与收起进度直接跳变至 `0f` 或 `1f`，`MochiFocusLens` 停用弹出缩放与边缘橡皮筋越界拉伸。

---

## 图片灯箱（`MochiLightbox` 与 `Modifier.mochiLightboxSource`）

### 基本用法

```kotlin
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiLightbox
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiLightboxSource
import ui.feice.mochi.basic.rememberMochiLightboxState
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.shape.MochiRoundedRectangle

val backdrop = rememberMochiBackdrop()
val lightboxState = rememberMochiLightboxState()

Box(Modifier.fillMaxSize()) {
    // 1. 底层页面内容录制进 backdrop
    Box(
        Modifier
            .fillMaxSize()
            .mochiBackdropSource(backdrop),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            for ((id, bitmap) in photos) {
                Box(
                    Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .mochiLightboxSource(lightboxState, key = id, cornerRadius = 16.dp)
                        .clip(MochiRoundedRectangle(16.dp))
                        .clickable { lightboxState.open(id) },
                ) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    // 2. 同级后置的全屏灯箱浮层
    MochiLightbox(
        state = lightboxState,
        backdrop = backdrop,
        caption = { key ->
            Text(text = titles[key].orEmpty(), color = Color.White)
        },
    ) { key ->
        val bitmap: ImageBitmap? = photos[key]
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
```

### 几何变形、拖拽归位与双击缩放

- 给缩略图加上 `Modifier.mochiLightboxSource`，图片会从缩略图的位置放大，关闭时缩回去。
- 图片没有放大时，上下拖动或快速轻扫可以关闭。点击图片外面、关闭按钮或按返回键也能关闭。
- **双击局部放大与平移**：双击画面按点击坐标偏移以 `MochiMotionTokens.Pop` 放大至 `2.2f`（`MochiLightboxDefaults.DoubleTapZoom`），已放大时再次双击复位至 `1f`。处于放大态时，单指拖动切换为在放大画幅边界内平移浏览细节，不会误触拖拽关闭。

### 状态与参数

`rememberMochiLightboxState()` 无参数，创建并记住 `MochiLightboxState` 实例。

`MochiLightboxState` 成员：

| 名称 | 类型 / 签名 | 说明 |
|---|---|---|
| `activeKey` | `Any?` | 当前打开展示的媒体键；为 `null` 表示已关闭。 |
| `open(key)` | `fun open(key: Any)` | 打开指定 `key` 的媒体检视（同一 `key` 关闭途中再次调用时原地恢复）。 |
| `dismiss()` | `fun dismiss()` | 关闭当前媒体检视并缩回已登记的源缩略图。 |
| `isItemHidden(key)` | `fun isItemHidden(key: Any): Boolean` | 返回指定 `key` 是否正由灯箱展示或处于缩回动画途中（原位缩略图应隐藏）。 |

`Modifier.mochiLightboxSource` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiLightboxState` | 必填 | 绑定的 `MochiLightbox` 状态控制器。 |
| `key` | `Any` | 必填 | 与 `state.open(key)` 对应的媒体唯一标识。 |
| `cornerRadius` | `Dp` | `16.dp` | 源缩略图的圆角半径，作为展开与归位插值的起止圆角。 |

`MochiLightbox` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiLightboxState` | 必填 | 灯箱状态控制器，由 `rememberMochiLightboxState()` 创建。 |
| `modifier` | `Modifier` | `Modifier` | 作用于全屏查看器宿主容器的修饰符。 |
| `backdrop` | `MochiBackdrop?` | `LocalMochiBackdrop.current` | `MochiGraphics.blur` 开启时在媒体画幅后方模糊采样的同级页面背景来源。 |
| `blurRadius` | `Dp` | `MochiLightboxDefaults.BlurRadius` | 全屏背景毛玻璃高斯模糊半径。 |
| `targetAspectRatio` | `Float` | `4f / 3f` | 全屏居中展示画幅的目标宽高比（宽 / 高，内部下限 `0.2f`）。 |
| `colors` | `MochiLightboxColors` | `MochiLightboxDefaults.colors()` | 背景遮罩、右上角关闭按钮底色与前景色配置。 |
| `dragProgressOverride` | `(() -> Float)?` | `null` | 可选的外部归一化向下拖拽进度覆盖回调（`0f..1f`），用于确定性帧采样测试。 |
| `caption` | `(@Composable (key: Any) -> Unit)?` | `null` | 可选的底部图注插槽（自动避让底部导航栏并通过 `LocalContentColor` 提供 `colors.chromeContentColor`）。 |
| `content` | `@Composable (key: Any) -> Unit` | 必填 | 当前激活 `key` 的媒体内容渲染插槽。 |

`MochiLightboxDefaults` 常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `BlurRadius` | `24.dp` | 全屏背景毛玻璃高斯模糊半径。 |
| `DismissDragThreshold` | `104.dp` | 拖拽松手触发归位关闭的纵向位移阈值。 |
| `DismissVelocityThreshold` | `880.dp` | 轻甩松手触发归位关闭的纵向速度阈值（每秒）。 |
| `DoubleTapZoom` | `2.2f` | 双击放大的目标倍率。 |

`MochiLightboxDefaults.colors(...)` 参数（返回 `@Immutable data class MochiLightboxColors`）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `frostedScrimColor` | `Color` | `Color(0xFF0E1015)`（深色 `72%` / 浅色 `56%` 不透明度） | 背景毛玻璃生效时的遮罩色。 |
| `fallbackScrimColor` | `Color` | `Color(0xFF0E1015)`（`92%` 不透明度） | 模糊不可用或无有效背景来源时的高不透明度遮罩色。 |
| `chromeContainerColor` | `Color` | `Color.White`（`16%` 不透明度） | 右上角 `44.dp` 圆形关闭按钮的底色。 |
| `chromeContentColor` | `Color` | `Color.White` | 关闭按钮图标与底部 `caption` 图注的前景色。 |

---

## 焦点镜头（`MochiFocusLens`）

### 基本用法

```kotlin
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiFocusLens
import ui.feice.mochi.basic.rememberMochiFocusLensState
import ui.feice.mochi.shape.MochiRoundedRectangle

val lensState = rememberMochiFocusLensState(pinned = false)

MochiFocusLens(
    state = lensState,
    modifier = Modifier
        .fillMaxWidth()
        .height(236.dp)
        .clip(MochiRoundedRectangle(28.dp)),
) {
    Box(Modifier.fillMaxSize()) {
        Image(
            bitmap = photoBitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
```

### 两种显示方式

- **按住激活与常驻拖动两种模式**：
  - **按住时显示（`pinned = false`）**：按住内容时出现，松手消失。镜头显示在手指上方，避免被挡住。
  - **一直显示（`pinned = true`）**：镜头留在画面上，可以拖动，也可以点击其他位置移过去。

### 状态与参数

`rememberMochiFocusLensState` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `pinned` | `Boolean` | `false` | 初始是否常驻显示在画布上（`true` 为常驻拖动模式，`false` 为按住激活模式）。 |
| `initialCenter` | `Offset` | `Offset.Unspecified` | 初始镜头中心像素坐标；未指定时默认取容器中心。 |

`MochiFocusLensState` 成员：

| 名称 | 类型 / 签名 | 说明 |
|---|---|---|
| `pinned` | `Boolean` | 可读写属性，控制镜头是否作为常驻放大镜保持可见。 |
| `pressing` | `Boolean` | 只读属性，当前是否处于手指按住激活态。 |
| `center` | `Offset` | 镜头在容器像素坐标系中的目标中心位置。 |
| `isVisible` | `Boolean` | 当前镜头是否应显示（`pinned \|\| pressing`）。 |
| `focusAt(position, keepPinned)` | `fun focusAt(position: Offset, keepPinned: Boolean = pinned)` | 将 `center` 移至 `position` 并显示镜头（`keepPinned` 为 `true` 时置 `pinned = true`，否则置 `pressing = true`）。 |
| `dismiss()` | `fun dismiss()` | 收起镜头（同时将 `pressing` 与 `pinned` 置为 `false`）。 |

`MochiFocusLens` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiFocusLensState` | 必填 | 镜头状态控制器，由 `rememberMochiFocusLensState` 创建。 |
| `modifier` | `Modifier` | `Modifier` | 作用于镜头宿主容器的修饰符。 |
| `enabled` | `Boolean` | `true` | 是否响应画布上的按压与拖动触摸手势。 |
| `lensSize` | `DpSize` | `MochiFocusLensDefaults.LensSize` | 镜头视窗宽高尺寸（上限为宿主宽高的 `85%`）。 |
| `cornerRadius` | `Dp` | `MochiFocusLensDefaults.CornerRadius` | 镜头孔径的圆角半径（默认 `136.dp` 边长配 `68.dp` 即为正圆）。 |
| `magnification` | `Float` | `MochiFocusLensDefaults.Magnification` | 镜头孔径内的清晰画面放大倍率（内部下限 `1f`）。 |
| `backdropBlur` | `Dp` | `MochiFocusLensDefaults.BackdropBlur` | 镜头外圈画布的散焦高斯模糊半径。 |
| `fingerOffset` | `Dp` | `MochiFocusLensDefaults.FingerOffset` | 按住激活模式（`pinned = false`）下镜头中心相对触点向上的避让距离。 |
| `colors` | `MochiFocusLensColors` | `MochiFocusLensDefaults.colors()` | 镜头衬底、内外圈描边及外圈散焦遮罩配色。 |
| `progressOverride` | `(() -> Float)?` | `null` | 可选的外部激活进度覆盖回调（`0f..1f`），用于确定性帧采样测试。 |
| `content` | `@Composable BoxScope.() -> Unit` | 必填 | 被检视的画布内容，激活期间每帧单次录制。 |

`MochiFocusLensDefaults` 常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `LensSize` | `DpSize(136.dp, 136.dp)` | 默认镜头视窗宽高尺寸。 |
| `CornerRadius` | `68.dp` | 默认镜头孔径圆角半径（在 `136.dp × 136.dp` 下为正圆）。 |
| `Magnification` | `1.65f` | 默认镜头内部放大倍率。 |
| `BackdropBlur` | `10.dp` | 默认外圈散焦高斯模糊半径。 |
| `FingerOffset` | `52.dp` | 按住激活模式下默认的指尖向上避让距离。 |

`MochiFocusLensDefaults.colors(...)` 参数（返回 `@Immutable data class MochiFocusLensColors`）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `lensBackgroundColor` | `Color` | `MochiDefaults.groupedContainer()` | 镜头孔径内部的不透明衬底色，防止半透明子内容透出后方散焦层。 |
| `innerRimColor` | `Color` | `Color.White`（深色 `42%` / 浅色 `85%` 不透明度） | 内缩 `1.25.dp` 的内圈菲涅尔高光描边色。 |
| `outerRimColor` | `Color` | 深色 `Color.White` `18%` / 浅色 `Color.Black` `12%` 不透明度 | 镜头外边缘 `1.dp` 轮廓分隔描边色。 |
| `scrimColor` | `Color` | 深色 `Color.Black` `24%` / 浅色 `surface` `12%` 不透明度 | 外圈模糊激活时叠加的轻微遮罩色。 |
| `fallbackScrimColor` | `Color` | `Color.Black`（深色 `50%` / 浅色 `28%` 不透明度） | 不支持或关闭模糊时外圈叠加的聚光压暗遮罩色。 |
