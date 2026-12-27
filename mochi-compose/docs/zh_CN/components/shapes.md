# 表现力形状与变形

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/shapes.md)

卡片和按钮使用的平滑圆角，以及花瓣形、星形等可以互相变形的形状。

- 普通圆角和胶囊：`MochiRoundedRectangle` 和 `MochiCapsule`。大多数时候直接用 `MochiTheme.shapes`。
- 现成的 40 种形状：`MochiExpressiveShapes`，可以直接用来裁切图片。
- 在形状之间播放动画：`rememberMochiMorphShape`。同时需要底色和点击时，用 `MochiMorphBox`。
- 变形的加载图标：`MochiMorphIndicator`。

## 与主题形状体系的分工

按用途选择形状：

| 接口 | 外观 | 适合用在 |
|---|---|---|
| `MochiTheme.shapes`、`MochiRoundedRectangle`、`MochiCapsule` | 直边与圆角平滑连接的圆角矩形和胶囊。详见[主题](../guide/theme.md#mochishapes) | 卡片、列表、对话框、面板、菜单和按钮 |
| `MochiSuperellipse` | 四边都略微弯曲的方形，类似手机桌面图标 | 方形的应用图标和徽章 |
| `MochiPolygon`、`MochiExpressiveShapes`、`MochiShapeMorph` | 花瓣形、星形等形状，可以旋转和互相变形 | 头像、徽章、按下时变形的按钮和加载图标 |

圆角卡片里面的圆角块，用 `MochiConcentric` 计算合适的大小，见[同心圆角](../guide/theme.md#同心圆角)。

## 基本用法

```kotlin
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiContainedMorphIndicator
import ui.feice.mochi.basic.MochiMorphBox
import ui.feice.mochi.basic.MochiMorphIndicator
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.shape.MochiExpressiveShapes
import ui.feice.mochi.shape.MochiPolygon
import ui.feice.mochi.shape.MochiShapeCategory
import ui.feice.mochi.shape.mochiBorder
import ui.feice.mochi.shape.rememberMochiAnimatedCornerShape
import ui.feice.mochi.shape.rememberMochiInteractivePolygonShape
import ui.feice.mochi.shape.rememberMochiMorphShape
import ui.feice.mochi.theme.MochiTheme

// 1. 直接将预设形状作为 Compose Shape 用于裁剪与抗锯齿描边
Image(
    bitmap = avatarBitmap,
    contentDescription = null,
    contentScale = ContentScale.Crop,
    modifier = Modifier
        .size(64.dp)
        .clip(MochiExpressiveShapes.Cookie9Sided)
        .mochiBorder(1.5.dp, MochiTheme.colorScheme.outlineVariant, MochiExpressiveShapes.Cookie9Sided),
)

// 2. 自定义正多边形与星形，或在长方形容器中保持等比居中
val badgePolygon = remember {
    MochiPolygon.star(verticesPerRadius = 8, innerRadius = 0.72f, rounding = 0.2f).rotated(15f)
}
Box(
    modifier = Modifier
        .size(width = 96.dp, height = 56.dp)
        .background(MochiTheme.colorScheme.secondaryContainer, badgePolygon.aspectFitted()),
)

// 3. 状态驱动的多边形平滑变形与交互变形
var favorited by remember { mutableStateOf(false) }
val morphShape = rememberMochiMorphShape(
    target = if (favorited) MochiExpressiveShapes.Heart else MochiExpressiveShapes.Circle,
)

val interactionSource = remember { MutableInteractionSource() }
val pressed by interactionSource.collectIsPressedAsState()
val interactiveShape = rememberMochiInteractivePolygonShape(
    pressed = pressed,
    selected = favorited,
    restShape = MochiExpressiveShapes.Square,
    pressedShape = MochiExpressiveShapes.Cookie4Sided,
    selectedShape = MochiExpressiveShapes.Clover4Leaf,
)

// 4. 圆角半径的动态弹簧过渡
val cardShape = rememberMochiAnimatedCornerShape(radius = if (favorited) 28.dp else 12.dp)

// 5. 变形加载指示器与可交互变形容器
MochiMorphIndicator()                                    // 不定进度循环变形
MochiMorphIndicator(progress = { downloadProgress })     // 按 0f..1f 进度推进变形
MochiContainedMorphIndicator()                           // 带圆形容器底托的变形指示器

MochiMorphBox(
    selected = favorited,
    onClick = { favorited = !favorited },
    modifier = Modifier.size(56.dp),
) {
    MochiLucideIcon("star", contentDescription = "收藏")
}

// 6. 中英文目录检索与按名称查找
val cookies = MochiExpressiveShapes.search("曲奇", category = MochiShapeCategory.CookieAndOrganic)
val nineSided = MochiExpressiveShapes.get("cookie-9-sided")
```

## 预设形状目录

`MochiExpressiveShapes` 提供 40 种现成的形状，其中 35 种来自 Material 3 Expressive，5 种由 Mochi 增加。按 `MochiShapeCategory` 分为四类：

| 类别（`MochiShapeCategory`） | Material 3 Expressive 标准形状（35 项） | Mochi 扩展形状（5 项） | 典型用途 |
|---|---|---|---|
| `Geometric`（基础几何） | `Circle`、`Square`、`Slanted`、`Arch`、`Fan`、`Arrow`、`SemiCircle`、`Oval`、`Pill`、`Triangle`、`Diamond`、`ClamShell`、`Pentagon`、`Gem` | `Squircle`、`Hexagon`、`Octagon` | 头像框、几何编号底块、方向指示块、卡片装饰角标、基础状态切换起点。 |
| `CookieAndOrganic`（曲奇与花叶） | `Cookie4Sided`、`Cookie6Sided`、`Cookie7Sided`、`Cookie9Sided`、`Cookie12Sided`、`Clover4Leaf`、`Clover8Leaf`、`Flower`、`Puffy`、`PuffyDiamond` | — | 贴纸与相册裁切、柔和徽章底座、媒体封面与加载变形中间帧。 |
| `BurstAndStar`（星芒光辉） | `Sunny`、`VerySunny`、`Burst`、`SoftBurst`、`Boom`、`SoftBoom` | — | 新品或精选角标、成就勋章底托、高亮提示标记。 |
| `PlayfulAndSymbol`（符号与趣味） | `Ghostish`、`PixelCircle`、`PixelTriangle`、`Bun`、`Heart` | `Shield`、`Drop` | 点赞与收藏状态变形、安全徽标、水滴标记与风格化贴纸。 |

> [!NOTE]
> `Oval` 与 `Pill` 在单位包围盒中本身带有非正方形长宽比：在默认 `aspectFit = false` 下放入正方形容器时会拉伸铺满容器，若需在正方形框内保留原始椭圆或胶囊长宽比，请调用 `.aspectFitted(true)`。

## 参数

### `MochiPolygon` 与工厂方法

`MochiPolygon` 实现 `androidx.compose.ui.graphics.Shape`，暴露当前旋转角 `rotationDegrees: Float` 与等比适配标记 `aspectFit: Boolean`，并提供共享底层几何的派生方法与不分配内存的原位路径写入接口：

| 方法 / 属性 | 签名 | 说明 |
|---|---|---|
| `rotationDegrees` | `val rotationDegrees: Float` | 绕容器几何中心的顺时针旋转角度（度）。 |
| `aspectFit` | `val aspectFit: Boolean` | 为 `true` 时按 `min(width, height)` 等比缩放并居中；为 `false` 时独立缩放宽高以铺满目标 `Size`。 |
| `rotated` | `fun rotated(degrees: Float): MochiPolygon` | 返回共享同一底层归一化多边形、仅替换旋转角度的新 `MochiPolygon`。 |
| `aspectFitted` | `fun aspectFitted(fit: Boolean = true): MochiPolygon` | 返回共享同一底层归一化多边形、更新 `aspectFit` 策略的新 `MochiPolygon`。 |
| `writePath` | `fun writePath(path: Path, size: Size, rotationDegrees: Float = this.rotationDegrees, scaleFactor: Float = 1f, aspectFit: Boolean = this.aspectFit)` | 重置 `path` 并写入适配到 `size` 的闭合三次贝塞尔轮廓，供自定义 `DrawScope` 逐帧复用。 |

`writePath` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `path` | `Path` | 必填 | 接收轮廓指令的目标路径实例（写入前会自动 `rewind`）。 |
| `size` | `Size` | 必填 | 目标绘制区域像素宽高；宽或高不大于 `0f` 时保持空路径。 |
| `rotationDegrees` | `Float` | `this.rotationDegrees` | 本次写入使用的顺时针旋转角度（度）。 |
| `scaleFactor` | `Float` | `1f` | 围绕几何中心附加的整体缩放倍率。 |
| `aspectFit` | `Boolean` | `this.aspectFit` | 是否保持原始长宽比居中内切于 `size`。 |

`MochiPolygon` 伴生对象提供 5 个归一化多边形构建工厂：

#### `MochiPolygon.circle`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `vertices` | `Int` | `10` | 用多少个点组成这个圆，至少 `3`。变形成多个角的星形时，数量多一些更自然 |

#### `MochiPolygon.regular`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `vertices` | `Int` | 必填 | 正多边形边数（至少为 `3`）。 |
| `rounding` | `Float` | `0.2f` | 顶点圆角半径比例（相对于归一化外接半径）。 |
| `smoothing` | `Float` | `0.6f` | 圆角向直边过渡的平滑系数（`0f..1f`）。 |
| `rotationDegrees` | `Float` | `-90f` | 初始旋转角度；默认 `-90f` 使首个顶点朝向正上方（12 点钟方向）。 |

#### `MochiPolygon.star`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `verticesPerRadius` | `Int` | 必填 | 外圈尖角数量（总顶点数为 `2 * verticesPerRadius`）。 |
| `innerRadius` | `Float` | `0.65f` | 内凹顶点半径与外接半径的比值。 |
| `rounding` | `Float` | `0.25f` | 外圈凸顶点的圆角半径比例。 |
| `smoothing` | `Float` | `0.6f` | 外圈凸顶点的平滑过渡系数。 |
| `innerRounding` | `Float` | `rounding` | 内圈凹顶点的圆角半径比例。 |
| `innerSmoothing` | `Float` | `smoothing` | 内圈凹顶点的平滑过渡系数。 |
| `rotationDegrees` | `Float` | `-90f` | 初始旋转角度；默认首个外尖角朝向正上方。 |

#### `MochiPolygon.pill`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `width` | `Float` | `1.6f` | 归一化前的胶囊相对宽度。 |
| `height` | `Float` | `1f` | 归一化前的胶囊相对高度。 |
| `smoothing` | `Float` | `0.6f` | 端帽圆角平滑过渡系数。 |

#### `MochiPolygon.vertices`

同时提供 `FloatArray` 与 `List<Offset>` 两个重载：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `points` | `FloatArray` / `List<Offset>` | 必填 | 交错排列的 `[x0, y0, x1, y1, ...]` 坐标数组（偶数长度且 `>= 6`）或 `Offset` 列表（至少 3 个顶点），构建后自动归一化至单位包围盒。 |
| `rounding` | `Float` | `0f` | 各顶点统一圆角半径比例。 |
| `smoothing` | `Float` | `0.6f` | 圆角平滑过渡系数（`0f..1f`）。 |

### `MochiExpressiveShapes` 与目录检索

`MochiExpressiveShapes` 单例提供预设目录、圆角刻度目录及按 ID / 关键词检索接口：

| 方法 / 属性 | 签名 | 说明 |
|---|---|---|
| `Version` | `const val Version: String` | 形状目录规范版本标识（`"MD3E-Mochi-1.0"`）。 |
| `catalog` | `val catalog: ImmutableList<MochiShapeInfo>` | 全部 40 个预设形状的元数据列表（35 个 MD3 Expressive + 5 个 Mochi 扩展）。 |
| `materialCatalog` | `val materialCatalog: ImmutableList<MochiShapeInfo>` | 仅包含 35 个 Material 3 Expressive 标准形状的子集列表。 |
| `cornerScaleCatalog` | `val cornerScaleCatalog: ImmutableList<MochiCornerScaleInfo>` | 对应 `MochiTheme.shapes` 全部 9 档圆角刻度的元数据列表（`extraSmall` 至 `full`）。 |
| `byId` | `fun byId(id: String): MochiShapeInfo?` | 按 `PascalCase` ID 或 `kebab-case` 名称（忽略大小写、连字符与下划线）查找元数据；不存在时返回 `null`。 |
| `get` | `operator fun get(name: String): MochiPolygon?` | 按名称直接获取对应的 `MochiPolygon`；不存在时返回 `null`。 |
| `search` | `fun search(query: String, category: MochiShapeCategory? = null, source: List<MochiShapeInfo> = catalog): List<MochiShapeInfo>` | 支持分类过滤与中英文多词交集检索，按相关性分档排序。 |
| `searchCorners` | `fun searchCorners(query: String): List<MochiCornerScaleInfo>` | 按档位名、`dp` 数值或中英文用途关键词检索 9 档圆角刻度。 |

`MochiExpressiveShapes.search` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `query` | `String` | 必填 | 检索词（空白字符串返回指定数据源与分类下的全部条目）。 |
| `category` | `MochiShapeCategory?` | `null` | 限定检索的形状分类；为 `null` 时跨全部分类检索。 |
| `source` | `List<MochiShapeInfo>` | `catalog` | 待检索的数据源列表（如仅检索官方标准集可传 `materialCatalog`）。 |

`MochiShapeInfo` 描述目录中的单个预设形状条目：

| 成员 | 类型 | 说明 |
|---|---|---|
| `id` | `String` | 与属性名一致的 `PascalCase` 唯一标识符（如 `"Cookie9Sided"`）。 |
| `kebabName` | `String` | 小写连字符格式名称（如 `"cookie-9-sided"`）。 |
| `titleZh` | `String` | 中文显示名称（如 `"九角曲奇"`）。 |
| `titleEn` | `String` | 英文显示名称（如 `"9-Sided Cookie"`）。 |
| `category` | `MochiShapeCategory` | 所属分类枚举（`Geometric`、`CookieAndOrganic`、`BurstAndStar`、`PlayfulAndSymbol`）。 |
| `shape` | `MochiPolygon` | 对应的不可变多边形实例。 |
| `tags` | `ImmutableList<String>` | 英文检索标签列表。 |
| `keywordsZh` | `ImmutableList<String>` | 中文检索关键词列表。 |
| `isMaterialExpressive` | `Boolean` | 是否属于 35 个 Material 3 Expressive 官方标准形状。 |

`MochiCornerScaleInfo` 描述其中一种圆角：

| 成员 | 类型 | 说明 |
|---|---|---|
| `id` | `String` | 与 `MochiTheme.shapes` 属性名一致的刻度标识（如 `"extraLarge"`、`"full"`）。 |
| `titleZh` | `String` | 中文刻度名称（如 `"特大圆角"`）。 |
| `radiusDp` | `Int` | 圆角半径 `dp` 值（胶囊档 `full` 为 `-1`，表示取短边一半）。 |
| `usageZh` | `String` | 该档圆角的典型适用位置说明。 |
| `keywords` | `ImmutableList<String>` | 双语检索关键词与 `dp` 字面量列表。 |

### `MochiShapeMorph` 与动态形状状态函数

#### `MochiShapeMorph`

在 `start` 与 `end` 两个 `MochiPolygon` 之间建立一次特征点配对，之后可在任意进度下重复插值而无需重新匹配拓扑：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `start` | `MochiPolygon` | 必填 | `progress = 0f` 对应的起始多边形。 |
| `end` | `MochiPolygon` | 必填 | `progress = 1f` 对应的目标多边形。 |

`MochiShapeMorph.writePath` 与 `MochiShapeMorph.shape` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `progress` | `Float` | 必填 | 插值进度（常规区间 `0f..1f`，内置弹簧过冲与 `NaN` 保护）。 |
| `path` | `Path` | 必填（仅 `writePath`） | 接收插值轮廓的目标 `Path`。 |
| `size` | `Size` | 必填（仅 `writePath`） | 目标区域像素宽高。 |
| `rotationDegrees` | `Float` | `0f` | 叠加在插值结果上的顺时针旋转角度（度）。 |
| `scaleFactor` | `Float` | `1f`（仅 `writePath`） | 围绕中心附加的缩放倍率。 |
| `aspectFit` | `Boolean` | `false` | 是否按 `min(width, height)` 等比缩放并居中。 |

#### `rememberMochiMorphShape`

观察 `target` 变化并在前后两个 `MochiPolygon` 之间用弹簧驱动连续变形，返回可直接传给 `Modifier.clip`、`Modifier.background` 或 `Modifier.graphicsLayer` 的 `Shape`：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `target` | `MochiPolygon` | 必填 | 当前目标多边形；变更时从上一目标过渡至新目标。 |
| `spec` | `AnimationSpec<Float>` | `MochiShapeMorphDefaults.Spring` | 驱动变形进度的动画规格。 |
| `rotationDegrees` | `Float` | `0f` | 附加旋转角度（度）。 |
| `aspectFit` | `Boolean` | `false` | 是否启用等比居中内切。 |

#### `rememberMochiInteractivePolygonShape`

根据控件的按压态（`pressed`）与选中态（`selected`）在三个预设多边形之间切换并插值变形（`pressed` 优先级高于 `selected`）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `pressed` | `Boolean` | 必填 | 手指是否正按住控件。 |
| `selected` | `Boolean` | `false` | 控件是否处于选中或激活态。 |
| `restShape` | `MochiPolygon` | `MochiExpressiveShapes.Circle` | 常态多边形。 |
| `pressedShape` | `MochiPolygon` | `MochiExpressiveShapes.Cookie4Sided` | 按压态多边形。 |
| `selectedShape` | `MochiPolygon` | `MochiExpressiveShapes.Square` | 选中态多边形。 |
| `rotationDegrees` | `Float` | `0f` | 附加旋转角度（度）。 |
| `aspectFit` | `Boolean` | `false` | 是否启用等比居中内切。 |

#### `rememberMochiAnimatedCornerShape`

让圆角大小的变化带动画，可以四角一起变，也可以分别设置：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `radius` | `Dp` | 必填（统一重载） | 四角共用的目标圆角半径。 |
| `topLeft` | `Dp` | 必填（四角重载） | 左上角目标圆角半径。 |
| `topRight` | `Dp` | 必填（四角重载） | 右上角目标圆角半径。 |
| `bottomRight` | `Dp` | 必填（四角重载） | 右下角目标圆角半径。 |
| `bottomLeft` | `Dp` | 必填（四角重载） | 左下角目标圆角半径。 |
| `spec` | `AnimationSpec<Dp>` | `MochiShapeMorphDefaults.CornerSpring` | 圆角半径变化的动画规格。 |

### 描边、焦点环、超椭圆与同心圆角辅助（`ui.feice.mochi.shape`）

#### `Modifier.mochiBorder`

将 `shape` 向内缩进半个线宽后直接绘制描边，避免 `clipPath` 裁剪导致的圆角锯齿：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `width` | `Dp` | 必填 | 描边线宽；`<= 0.dp` 时不绘制。 |
| `color` | `Color` | 必填 | 描边颜色；`alpha == 0f` 时不绘制。 |
| `shape` | `Shape` | 必填 | 目标描边形状（`MochiRoundedRectangle`、`MochiCapsule`、`MochiPolygon` 等）。 |

#### `Modifier.mochiFocusRing`

只在使用键盘移动焦点时显示的外框，鼠标点击和触摸不会显示：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `shape` | `Shape` | `MochiCapsule` | 用于按 `inset + width / 2` 同心换算四角半径的基准形状。 |
| `width` | `Dp` | `MochiFocusRingDefaults.Width` | 焦点环描边线宽（`<= 0.dp` 时跳过绘制）。 |
| `inset` | `Dp` | `0.dp` | 相对 `shape` 边界的有符号偏移量（正值向内缩进，负值向外扩展）。 |
| `color` | `Color` | `Color.Unspecified` | 焦点环颜色；保持 `Color.Unspecified` 时解析 `MochiFocusRingDefaults.color()`。 |

#### `MochiSuperellipse`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `exponent` | `Float` | `5f` | Lamé 曲线指数 $n$（最小约束为 `2f`；`4f` 更圆润，`5f` 对应 iOS 图标块，`>= 8f` 趋近方形）。 |

#### `MochiConcentric` 与 `MochiConcentricContainer`

`MochiConcentric` 成员：

| 成员 | 签名 | 说明 |
|---|---|---|
| `Minimum` | `val Minimum: Dp` | `inset` 大于 `outer` 时的保底最小内圈圆角（`4.dp`）。 |
| `inner` | `fun inner(outer: Dp, inset: Dp, minimum: Dp = Minimum): Dp` | 计算同心内圈圆角 `(outer - inset).coerceAtLeast(minimum)`。 |
| `current` | `val current: Dp?` | 当前外层 `MochiConcentricContainer` 提供的同心内圈圆角；容器外为 `null`。 |
| `shape` | `@Composable fun shape(fallback: Dp = 16.dp, extraInset: Dp = 0.dp): Shape` | 返回与外层圆角同心的形状，外面没有同心容器时使用 `fallback` |

`MochiConcentricContainer` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `corner` | `Dp` | 必填 | 外层容器圆角半径。 |
| `padding` | `Dp` | 必填 | 外层容器与内部子元素之间的四周内边距。 |
| `content` | `@Composable () -> Unit` | 必填 | 子内容插槽（通过 `MochiConcentric.current` 读取 `MochiConcentric.inner(corner, padding)`）。 |

### 变形指示器与变形容器（`ui.feice.mochi.basic`）

#### `MochiMorphIndicator`

在预设多边形序列之间连续变形并伴随整体旋转的加载进度指示器，提供不定进度与定进度（`progress: () -> Float`）两个重载：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `progress` | `() -> Float` | 有进度的版本必填 | 当前进度，`0f..1f` |
| `modifier` | `Modifier` | `Modifier` | 修饰符。 |
| `size` | `Dp` | `MochiMorphIndicatorDefaults.Size` | 指示器整体宽高。 |
| `color` | `Color` | `Color.Unspecified` | 单色前景覆盖；保持 `Color.Unspecified` 时使用 `colors.indicatorColor`。 |
| `colors` | `MochiMorphIndicatorColors` | `MochiMorphIndicatorDefaults.colors()` | 指示器前景色与容器底色配置。 |
| `containerShape` | `Shape` | `MochiMorphIndicatorDefaults.ContainerShape` | `colors.containerColor` 非透明时使用的底托裁剪形状。 |
| `polygons` | `ImmutableList<MochiPolygon>` | `MochiMorphIndicatorDefaults.IndeterminatePolygons` / `DeterminatePolygons` | 参与循环或按进度插值的多边形序列（至少 2 项）。 |

#### `MochiContainedMorphIndicator`

置于高对比度圆形底托容器内的变形加载指示器，适合浮在复杂图片或卡片内容上方，同样提供不定进度与定进度两个重载：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `progress` | `() -> Float` | 仅定进度重载必填 | 返回 `0f..1f` 当前进度的回调。 |
| `modifier` | `Modifier` | `Modifier` | 修饰符。 |
| `containerSize` | `Dp` | `MochiMorphIndicatorDefaults.ContainerSize` | 外层底托容器的整体宽高。 |
| `indicatorSize` | `Dp` | `MochiMorphIndicatorDefaults.ContainedIndicatorSize` | 内部变形图形的宽高。 |
| `colors` | `MochiMorphIndicatorColors` | `MochiMorphIndicatorDefaults.containedColors()` | 前景图形色与底托容器背景色（默认 `primaryContainer` 底配 `onPrimaryContainer` 图形）。 |
| `containerShape` | `Shape` | `MochiMorphIndicatorDefaults.ContainerShape` | 外层底托的裁剪形状（`MochiCapsule`）。 |
| `polygons` | `ImmutableList<MochiPolygon>` | `MochiMorphIndicatorDefaults.IndeterminatePolygons` / `DeterminatePolygons` | 参与变形的多边形序列。 |

`MochiMorphIndicatorColors` 字段（`MochiMorphIndicatorDefaults.colors(...)` / `containedColors(...)`）：

| 字段 | 默认值（`colors()` / `containedColors()`） | 说明 |
|---|---|---|
| `indicatorColor` | `colorScheme.primary` / `colorScheme.onPrimaryContainer` | 变形多边形图形填充色。 |
| `containerColor` | `Color.Transparent` / `colorScheme.primaryContainer` | 外层底托容器背景色。 |

#### `MochiMorphBox`

可以变形的容器，有两种用法：按下时变成 `pressedShape`，或者跟随 `selected` 在 `restShape` 和 `selectedShape` 之间切换。不传 `onClick` 时不能点击。

单目标变形重载（`MochiMorphBox(shape, ...)`）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `shape` | `MochiPolygon` | 必填 | 当前目标多边形轮廓；变更时原位变形。 |
| `modifier` | `Modifier` | `Modifier` | 修饰符。 |
| `onClick` | `(() -> Unit)?` | `null` | 点击回调；为 `null` 时不挂载点击手势。 |
| `enabled` | `Boolean` | `true` | 是否可交互；为 `false` 时降低内容不透明度并忽略点击。 |
| `pressedShape` | `MochiPolygon?` | `null` | 可选的按压态多边形轮廓（在 `onClick != null && enabled` 且按下时变形至该形状）。 |
| `colors` | `MochiMorphBoxColors` | `MochiMorphBoxDefaults.colors()` | 容器底色、前景内容色与描边色配置（读取 `containerColor`、`contentColor`、`borderColor`）。 |
| `borderWidth` | `Dp` | `0.dp` | 抗锯齿描边线宽；`> 0.dp` 时按 `colors.borderColor` 绘制。 |
| `rotationDegrees` | `Float` | `0f` | 附加顺时针旋转角度（度）。 |
| `aspectFit` | `Boolean` | `false` | 为 `true` 时在非正方形边界内保持原始多边形长宽比居中内切。 |
| `spec` | `AnimationSpec<Float>` | `MochiShapeMorphDefaults.Spring` | `shape` 变更时的动画规格（配置了 `pressedShape` 时按下/松开使用 `PressDownSpring` / `PressReleaseSpring`）。 |
| `contentAlignment` | `Alignment` | `Alignment.Center` | 内部子元素的对齐方式。 |
| `content` | `@Composable BoxScope.() -> Unit` | `{}` | 容器内部内容（通过 `LocalContentColor` 注入 `colors.contentColor`）。 |

三态交互重载（`MochiMorphBox(selected = ..., ...)`）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | 修饰符。 |
| `onClick` | `(() -> Unit)?` | `null` | 点击回调；为 `null` 时不挂载点击手势。 |
| `selected` | `Boolean` | `false` | 是否处于选中态（同时驱动选中形状与选中配色）。 |
| `enabled` | `Boolean` | `true` | 是否可交互；为 `false` 时降低内容不透明度并忽略点击。 |
| `restShape` | `MochiPolygon` | `MochiMorphBoxDefaults.RestShape` | 常态多边形轮廓。 |
| `pressedShape` | `MochiPolygon` | `MochiMorphBoxDefaults.PressedShape` | 按压态多边形轮廓。 |
| `selectedShape` | `MochiPolygon` | `MochiMorphBoxDefaults.SelectedShape` | 选中态多边形轮廓。 |
| `colors` | `MochiMorphBoxColors` | `MochiMorphBoxDefaults.colors()` | 常态与选中态的容器色、前景内容色与描边色配置。 |
| `borderWidth` | `Dp` | `0.dp` | 抗锯齿描边线宽；`> 0.dp` 时按 `colors.borderColor` 绘制。 |
| `rotationDegrees` | `Float` | `0f` | 附加顺时针旋转角度（度）。 |
| `aspectFit` | `Boolean` | `false` | 为 `true` 时在非正方形边界内保持原始多边形长宽比居中内切。 |
| `contentAlignment` | `Alignment` | `Alignment.Center` | 内部子元素的对齐方式。 |
| `content` | `@Composable BoxScope.() -> Unit` | 必填 | 容器内部内容（自动注入对应状态的 `LocalContentColor`）。 |

`MochiMorphBoxColors` 字段（`MochiMorphBoxDefaults.colors(...)`）：

| 字段 | 默认值 | 说明 |
|---|---|---|
| `containerColor` | `MochiTheme.colorScheme.secondaryContainer` | 常态容器背景色。 |
| `contentColor` | `MochiTheme.colorScheme.onSecondaryContainer` | 常态前景内容色。 |
| `selectedContainerColor` | `MochiTheme.colorScheme.primary` | 选中态容器背景色（三态重载）。 |
| `selectedContentColor` | `MochiTheme.colorScheme.onPrimary` | 选中态前景内容色（三态重载）。 |
| `borderColor` | `Color.Transparent` | `borderWidth > 0.dp` 时使用的描边颜色。 |

## 默认值

| 名称 | 值 | 说明 |
|---|---|---|
| `MochiFocusRingDefaults.Width` | `2.dp` | `Modifier.mochiFocusRing` 的默认描边线宽。 |
| `MochiFocusRingDefaults.color()` | `MochiTheme.colorScheme.primary` | 跟随当前主题的默认键盘焦点环颜色。 |
| `MochiShapeMorphDefaults.Spring` | `MochiSprings.snappy(300)` | 离散目标多边形变形默认弹簧（`300ms` 干脆微回弹）。 |
| `MochiShapeMorphDefaults.PressDownSpring` | `MochiMotionTokens.PressDown` | 按下切入 `pressedShape` 的变形弹簧。 |
| `MochiShapeMorphDefaults.PressReleaseSpring` | `MochiMotionTokens.PressRelease` | 从 `pressedShape` 松开恢复的弹簧。 |
| `MochiShapeMorphDefaults.SelectSpring` | `MochiMotionTokens.Control` | `restShape` 与 `selectedShape` 选中切换弹簧。 |
| `MochiShapeMorphDefaults.CornerSpring` | `spring(dampingRatio = 0.8f, stiffness = 380f)` | 动态 圆角半径过渡弹簧。 |
| `MochiMorphIndicatorDefaults.Size` | `38.dp` | `MochiMorphIndicator` 独立展示时的标准宽高。 |
| `MochiMorphIndicatorDefaults.ContainerSize` | `48.dp` | `MochiContainedMorphIndicator` 外层底托容器宽高（同别名 `ContainedSize`）。 |
| `MochiMorphIndicatorDefaults.ContainedIndicatorSize` | `28.dp` | `MochiContainedMorphIndicator` 内部变形图形宽高。 |
| `MochiMorphIndicatorDefaults.ActiveIndicatorScale` | `38f / 48f` | `MochiMorphIndicator` 配置非透明 `containerColor` 时内部图形占比。 |
| `MochiMorphIndicatorDefaults.ContainerShape` | `MochiCapsule` | 变形加载指示器的默认底托裁剪形状。 |
| `MochiMorphIndicatorDefaults.IndeterminatePolygons` | 7 项 `ImmutableList` | 默认循环序列：`SoftBurst`、`Cookie9Sided`、`Pentagon`、`Pill`、`Sunny`、`Cookie4Sided`、`Oval`。 |
| `MochiMorphIndicatorDefaults.DeterminatePolygons` | 2 项 `ImmutableList` | 默认 `0f..1f` 推进序列：`Circle.rotated(18f)` 至 `SoftBurst`。 |
| `MochiMorphBoxDefaults.Size` | `56.dp` | `MochiMorphBox` 的推荐默认边长。 |
| `MochiMorphBoxDefaults.RestShape` | `MochiExpressiveShapes.Circle` | 三态 `MochiMorphBox` 的默认常态轮廓。 |
| `MochiMorphBoxDefaults.PressedShape` | `MochiExpressiveShapes.Cookie4Sided` | 三态 `MochiMorphBox` 的默认按压轮廓。 |
| `MochiMorphBoxDefaults.SelectedShape` | `MochiExpressiveShapes.Square` | 三态 `MochiMorphBox` 的默认选中轮廓。 |

## 几何、缓存与弹簧过冲保护

- **保持比例**：默认会拉伸到填满容器。在长方形里要保持原来的比例，设置 `aspectFit = true`。
- **带回弹的动画**：可以放心使用会超出目标的弹簧动画，进度略小于 `0f` 或大于 `1f` 时形状不会错乱。

## 检索排序与无障碍降级

- **搜索形状**：`MochiExpressiveShapes.search` 支持中英文名称和多个关键词，结果必须包含所有关键词，排列顺序为：
  1. `id`、`kebabName` 或中英文标题完全相等（如查询 `"sunny"` 时 `Sunny` 排在 `VerySunny` 之前，查询 `"burst"` 时 `Burst` 排在 `SoftBurst` 之前）；
  2. 名称或标题前缀匹配（如查询 `"cir"` 时 `Circle` 排在 `SemiCircle` 与 `PixelCircle` 之前）；
  3. 名称或标题子串包含；
  4. 英文 `tags` 前缀/包含或中文 `keywordsZh` 包含（如查询 `"曲奇"`、`"幽灵"`、`"四叶草"`、`"像素"`）。
  同档内部保持 `catalog` 原始稳定顺序。`byId` 与 `get` 对 `"Cookie9Sided"`、`"cookie-9-sided"`、`"cookie_9_sided"` 等写法返回完全相同的条目。
- **减弱动态效果（Reduced Motion）与读屏语义**：全部动态形状状态函数与变形组件均接入 `mochiReduceMotion()`（优先读取 `LocalMochiReduceMotion`，未覆盖时实时跟随系统动画缩放开关）：
  - 当减弱动态效果开启时，`rememberMochiMorphShape`、`rememberMochiInteractivePolygonShape` 与 `rememberMochiAnimatedCornerShape` 跳过中间插值帧，立即切换至目标轮廓；
  - 系统减弱动态效果时，加载图标停止旋转和变形，读屏仍会读出加载状态和进度。

## 使用禁忌

- 不要用 `MochiPolygon` 替代卡片、列表分组（`MochiListSection`）、弹窗或底部面板的 `MochiTheme.shapes`：大面积滚动容器需要 `MochiRoundedRectangle` 的严格凸路径以维持 GPU 硬件快速光栅化。
- 不要把带深内凹角的星芒或曲奇形状（如 `Burst`、`VerySunny`、`Clover8Leaf`）直接用作多行文本容器的裁剪边界，否则四角与凹槽会截断边缘字形。
- 不要在同一页面同时放置多个连续旋转的不定进度 `MochiMorphIndicator`；列表单行局部加载请继续使用 `MochiListRow(loading = true)` 或 `MochiActivityIndicator`（见[下拉刷新、空状态与加载进度](refresh.md)）。
