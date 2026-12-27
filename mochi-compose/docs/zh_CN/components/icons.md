# 图标

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/icons.md)

按名称显示图标，内置 [Lucide](https://lucide.dev/icons) 的 2,170 个图标。需要单独添加 `mochi-icons` 模块。

新代码使用 `MochiLucideIcon`。同一个图标有描边、实心和直角三种画法。旧的 `MochiIonicon` 和它的图标名仍然可以使用。

各平台的用法相同，只有需要 `Context` 的方法例外：桌面端没有这个参数，例如 `MochiLucide.vector("heart")`。

```kotlin
dependencies {
    implementation("io.github.feice11:mochi-icons:<版本>")
}
```

## 基本用法

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ui.feice.mochi.effect.content.MochiMorphIcon
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.icons.rememberMochiLucideIcon

MochiLucideIcon("heart")                                   // 默认 1.5dp 描边、22dp、当前内容色
MochiLucideIcon("heart", style = MochiIconStyle.Filled)    // 实心画法
MochiLucideIcon("chevron-right", optical = false)          // 跟随文字字面尺寸的符号
MochiLucideIcon("trash", contentDescription = "删除")       // 图标作为按钮唯一内容时提供无障碍说明

// 获取 ImageVector 供变形图标等组件使用
var liked by remember { mutableStateOf(false) }
val vector = rememberMochiLucideIcon(if (liked) "heart" else "heart-off")
if (vector != null) {
    MochiMorphIcon(vector)
}
```

## 参数

### `MochiLucideIcon`

绘制单个内置 Lucide 图标（兼容别名：`MochiIonicon`）。若传入不存在的图标名称且不在兼容映射表内，Android Debug 包（`FLAG_DEBUGGABLE`）抛出 `IllegalStateException` 以便尽早发现拼写错误，Android Release 包与桌面 JVM 端静默跳过绘制。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `name` | `String` | 必填 | 标准 Lucide 图标名（如 `"heart"`、`"chevron-right"`），或兼容的旧 Ionicons 名称 / `-outline` / `-sharp` 后缀名。 |
| `modifier` | `Modifier` | `Modifier` | 修饰符。 |
| `style` | `MochiIconStyle` | `LocalMochiIconStyle.current` | 图标画法；当 `name` 显式带有 `-outline` 或 `-sharp` 后缀时优先按后缀解析。 |
| `tint` | `Color` | `LocalContentColor.current` | 着色颜色。 |
| `size` | `Dp` | `MochiLucideDefaults.Size` | 图标宽高尺寸。 |
| `contentDescription` | `String?` | `null` | 无障碍读屏说明；当图标旁已有文字标签时保持 `null`，避免重复朗读。 |
| `optical` | `Boolean` | `true` | 是否按墨迹面积与视觉重心做光学归一。 |

### `rememberMochiLucideIcon`

按名称取得图标，找不到时返回 `null`。用 `ProvideMochiIcons` 设置了自己的图标时，优先使用自己的。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `name` | `String` | 必填 | 标准 Lucide 图标名或兼容别名；名称不存在时返回 `null`。 |
| `style` | `MochiIconStyle` | `LocalMochiIconStyle.current` | 图标画法。 |
| `optical` | `Boolean` | `true` | 是否启用光学归一。 |

### `MochiLucide` 与 `MochiIconInfo`

`MochiLucide` 单例提供非组合环境下的目录查询、检索、矢量构建、后台预加载，以及一个现成的 `MochiIconProvider`：

| 方法 / 属性 | 签名 | 说明 |
|---|---|---|
| `Provider` | `val Provider: MochiIconProvider` | 基于内置 Lucide 图标库的提供器，可直接传给 `ProvideMochiIcons(MochiLucide.Provider)`。 |
| `catalog` | `fun catalog(context: Context): List<MochiIconInfo>` | 返回按名称排序的全部 2,170 个图标元数据（首次调用会读取资源文件，建议在后台线程执行）。 |
| `exists` | `fun exists(context: Context, name: String): Boolean` | 检查指定 Lucide 名称或兼容别名是否存在。 |
| `resolveName` | `fun resolveName(context: Context, name: String): String?` | 将图标名、官方别名或旧版 Ionicons 名称解析为标准 Lucide 主图标名；无法识别时返回 `null`。 |
| `vector` | `fun vector(context: Context, name: String, style: MochiIconStyle = MochiIconStyle.Outline, weight: FontWeight = FontWeight.Normal, optical: Boolean = true): ImageVector?` | 直接构建或从缓存读取 `ImageVector`；名称不存在时返回 `null`。 |
| `search` | `fun search(catalog: List<MochiIconInfo>, query: String): List<MochiIconInfo>` | 按空格分词做不区分大小写的交集匹配，检索名称、英文 `tags` 与中文 `keywordsZh`。 |
| `preload` | `suspend fun preload(context: Context)` | 在 `Dispatchers.IO` 上预读图标路径表、兼容别名表与中英文索引。 |

旧代码使用的 `MochiIonicons` 仍可按原来的名称查找图标，新代码用 `MochiLucide`。

`MochiIconInfo` 表示目录中的单个图标条目：

| 成员 | 类型 / 签名 | 说明 |
|---|---|---|
| `name` | `String` | 标准 Lucide 名称（如 `"heart"`）。 |
| `tags` | `List<String>` | Lucide 原始英文检索标签。 |
| `keywordsZh` | `List<String>` | 内置中文检索关键词（如 `"heart"` 对应心、喜欢、收藏）。 |
| `has` | `fun has(style: MochiIconStyle): Boolean` | 判断该图标是否支持指定画法。 |

### 主题图标接口（`ui.feice.mochi.theme`）

核心库提供以下接口、组合函数与 `CompositionLocal`，用于全局切换画法、替换自定义图标集或同步字重与描绘动画：

| 名称 | 类型 / 签名 | 说明 |
|---|---|---|
| `MochiIconProvider` | `fun interface`（`@Composable fun resolve(key: String, filled: Boolean): ImageVector?`） | 按语义键或 Lucide 名称解析自定义矢量图标；返回 `null` 时回退到默认图标。 |
| `ProvideMochiIcons` | `@Composable fun ProvideMochiIcons(provider: MochiIconProvider?, content: @Composable () -> Unit)` | 在子树中安装 `MochiIconProvider`，不改变组件几何尺寸与交互。 |
| `MochiIcon` | `@Composable fun MochiIcon(key: String, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, filled: Boolean = false, contentDescription: String? = null, fallback: @Composable (Modifier) -> Unit)` | 组件内部图标槽入口：优先查询 `LocalMochiIconProvider`，返回 `null` 时原样执行 `fallback`。 |

| `CompositionLocal` | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `LocalMochiIconStyle` | `ProvidableCompositionLocal<MochiIconStyle>` | `MochiIconStyle.Outline` | `MochiLucideIcon` 与 `rememberMochiLucideIcon` 的默认画法（位于 `ui.feice.mochi.icons` 包）。 |
| `LocalMochiIconProvider` | `ProvidableCompositionLocal<MochiIconProvider?>` | `null` | 当前安装的自定义图标提供器。 |
| `LocalMochiSymbolWeight` | `ProvidableCompositionLocal<FontWeight>` | `FontWeight.Normal` | 符号图标跟随的文字字重；列表行等容器会自动注入标题字重。 |
| `LocalMochiIconDraw` | `ProvidableCompositionLocal<(() -> Float)?>` | `null` | 图标描绘出场进度回调（`0f..1f`）；为 `null` 时直接绘制完整图标。 |

## 默认值

| 名称 | 值 | 说明 |
|---|---|---|
| `MochiLucideDefaults.Size` | `22.dp` | `17sp` 正文旁符号的标准框尺寸（同兼容对象 `MochiIoniconDefaults.Size`）。 |
| `MochiLucide.Version` | `"1.86.0"` | 内置 Lucide 图标集版本号（同兼容对象 `MochiIonicons.Version`）。 |

## 画法选择

`MochiIconStyle` 在同一套 `24×24` Lucide 几何上提供三种画法：

| 画法 | 适用位置 |
|---|---|
| `MochiIconStyle.Outline` | 菜单项、工具栏按钮、未选中的底部标签、列表行首符号（`MochiListLeadingStyle.Symbol`），默认采用 `1.5dp` 圆角描边。 |
| `MochiIconStyle.Filled` | 设置式彩色图标块（`MochiListLeadingStyle.Tile`）、选中的底部标签、心形/星标等已激活状态。高频闭合图形（`heart`、`star`、`bell`、`play`、`pause`、`lock`、`shield-check`、`pin`、`bookmark` 等）使用带奇偶镂空的真填充实心变体；其余开放线条图标描边加粗至 `2.25dp`（`1.5×`），在彩色方块与选中态中不显单薄。 |
| `MochiIconStyle.Sharp` | 端点与折角改为方线头尖角（`StrokeCap.Square` + `StrokeJoin.Miter`，`strokeLineMiter = 4f`）的描边风格；整套界面采用该风格时通过 `LocalMochiIconStyle` 统一提供，不要与前两种混用。 |

若 `name` 直接传入兼容旧名 `"heart-outline"` 或 `"heart-sharp"`，解析器会优先尊重后缀所指定的画法。

## 尺寸、字重与光学归一

`MochiLucideIcon` 默认宽高为 `22.dp`，对应 iOS 正文（`17sp`）旁符号的视觉比例。放入 `MochiListRow` 行首时，行容器会按图标块（`28.dp` 底块）或符号槽（`24.dp` 槽宽）统一排版。

描边路径会读取 `LocalMochiSymbolWeight`，在 `FontWeight` `100..900` 范围内按比例缩放线宽（`FontWeight.Normal` 为 `1f`），使粗体或半粗体标题旁的符号同步加粗；实心填充轮廓保持外边界不变。

开启 `optical = true` 时，构建器计算含描边半宽的墨迹包围盒，按统一目标墨迹面积缩放（限制在 `0.85f..1.3f` 且最长边不越界），并取包围盒中心与墨迹重心的中点对齐画布中心。需要严格对齐字面高度的箭头、对勾、关闭、加号等内联符号请传 `optical = false`。

## 检索与预加载

示例应用的「图标」页按首字母分组展示全部 2,170 个图标，支持右侧字母索引条滑动跳转、中英文关键词检索、切换三种画法与字重预览及复制调用代码。

在代码中调用 `MochiLucide.search(catalog, query)` 时，检索器对空格分隔的多个词执行交集匹配，结果按「名称完全相等 → 名称前缀匹配 → 名称包含 → 英文标签前缀或中文关键词包含」四档排序，同档内按字母序排列。

图标在第一次使用时读取。可以在应用启动后，在后台协程里调用 `MochiLucide.preload(context)` 提前读取，让第一屏更快显示。

## 图标集替换与描绘出场

要换成自己的图标，在根部加上 `ProvideMochiIcons(provider)`，对没有提供的图标返回 `null` 即可继续使用内置的。传入 `MochiLucide.Provider` 时，搜索栏、返回按钮等组件里的图标也会使用 `mochi-icons`。

放在 `MochiDialog` 的 `icon` 里时，图标会逐笔画出来。描边图标效果最明显，例如 `"triangle-exclamation-point"`。自己绘制的图标可以读取 `LocalMochiIconDraw.current` 实现同样的效果。

## 使用禁忌

- 不要引入 Material Icons、在业务层手写 `Path` 绘制通用图标，或用表情符号与纯文字符号（如对勾、叉号、书名号字符）充当界面图标。
- 不要用 `sparkles` 图标泛指「AI 功能」；应按功能的具体语义（如翻译、摘要、搜索、改写）选择对应图标。
- 不要在同一页面内混用 `Outline`、`Filled` 与 `Sharp` 来拼凑视觉层次。
