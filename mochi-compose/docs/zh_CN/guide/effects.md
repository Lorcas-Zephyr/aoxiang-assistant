# 通用效果

[指南](../../../README.zh-CN.md#指南)  /  [English](../../guide/effects.md)

Mochi 组件底层的物理交互、光影与合成能力通过 `ui.feice.mochi.effect.*` 与 `ui.feice.mochi.theme.MochiGraphics` 对外公开，可直接用于自定义容器和控件。

AndroidX 在 API 33+ 默认使用 AGSL，在支持 OpenGL ES 3 的 API 29–32 设备上默认使用 GLSL。图层模糊在 API 29–30 使用 GLSL，在 API 31+ 使用系统 `RenderEffect`。回退规则见 [Android 版本支持](compatibility.md)。desktop 目标通过 Skiko 使用 Skia 的 `ImageFilter` 和 SkSL `RuntimeEffect`。上述 Android 版本要求不适用于 Skiko。两端都遵循[图形档位](#图形档位mochigraphics)。

| 效果 | 包 | 主要 API |
|---|---|---|
| 卡片高度 | `ui.feice.mochi.effect.content` | `Modifier.mochiAnimateHeight` |
| 按压高光 | `ui.feice.mochi.effect.glow` | `rememberMochiGlowState`、`Modifier.mochiPressGlow`、`Modifier.mochiGlow`、`MochiGlowDefaults` |
| 弹性形变 | `ui.feice.mochi.effect.elastic` | `Modifier.mochiPressDeform`、`rubberBand`、`rememberMochiRubberBandState`、`Modifier.mochiRubberBand`、`Modifier.mochiJelly`、`MochiFollowSpring` |
| 融球连接 | `ui.feice.mochi.effect.metaball` | `rememberMochiMetaballRenderer`、`DrawScope.drawMochiMetaball`、`proximityFuse`、`MochiMetaballShadow` |
| 渐变遮罩与边缘模糊 | `ui.feice.mochi.effect.mask` | `Modifier.mochiFadeMask`、`Modifier.mochiScrollFadeMask`、`MochiFadeAmount`、`Modifier.mochiProgressiveBlur`、`MochiProgressiveBlurDefaults`、`Modifier.mochiScrollEdgeBlur`、`MochiSmoothGradient` |
| 柔和投影 | `ui.feice.mochi.effect.shadow` | `DrawScope.drawMochiShadow` |
| 液态玻璃 | `ui.feice.mochi.effect.glass` | `rememberMochiBackdrop`、`Modifier.mochiBackdropSource`、`MochiGlassSurface`、`MochiGlassCapsule`、`MochiGlassGroup`、`MochiGlassItem`、`MochiGlassBlobs`、`MochiVibrant` |
| 内容变换与主题揭开 | `ui.feice.mochi.effect.content` | `MochiMorphIcon`、`MochiBlurCrossfade`、`MochiBlurText`、`MochiBlurRevealText`、`MochiBlurVisibility`、`MochiBlurPortal`、`MochiProgressiveImage`、`MochiCounterText`、`MochiThemeRevealHost`，详见[内容变换](content-transitions.md) |
| 越界回弹 | `ui.feice.mochi.effect.overscroll` | `ProvideMochiOverscroll`、`rememberMochiOverscrollEffect`、`Modifier.mochiContainedScroll`、`MochiScrollDefaults.flingBehavior`，详见[越界回弹](overscroll.md) |
| 滚动效果 | `ui.feice.mochi.effect.scroll` | `Modifier.mochiScrollIndicator`、`Modifier.mochiScrollTransition`、`MochiStretchyHeader`、`Modifier.mochiVelocityBlur`，详见[滚动效果](../components/scroll-effects.md) |
| 图标符号动效 | `ui.feice.mochi.effect.symbol` | `Modifier.mochiSymbolEffect`、`MochiSymbol`、`MochiVariableColorSymbol`，详见[图标符号动效](../components/symbol-effects.md) |

## 卡片高度

`MochiListCard` 与 `MochiListSection` 默认平滑过渡内容高度变化。自定义卡片容器通过 `ui.feice.mochi.effect.content.mochiAnimateHeight` 接入同一套高度动画：

```kotlin
val shape = MochiTheme.shapes.extraLarge
Column(
    Modifier
        .background(MochiDefaults.groupedContainer(), shape)
        .mochiAnimateHeight(shape)
        .padding(16.dp),
) {
    Text("详情")
    if (expanded) Text(details)
}
```

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `shape` | `Shape` | `RectangleShape` | 高度过渡期间的裁切轮廓 |
| `enabled` | `Boolean` | `true` | 是否启用高度弹簧过渡 |
| `animationSpec` | `AnimationSpec<Float>` | `spring(1f, stiffnessFor(0.28f), 0.5f)` | 高度过渡曲线，默认与 `MochiMotionTokens.Settle` 同档 |

将 `background` 放在 `mochiAnimateHeight` 之前，使底板跟随动画中的可见高度绘制；将 `padding` 或目标 `height` 放在其后。首次测量、挂载后前 `500ms` 稳定期、容器宽度改变（重新排版）、玻璃形变转场期间或开启减弱动态效果时直接跳到目标高度；常规内容增减使用临界阻尼弹簧（周期 `0.28s`，结束阈值 `0.5px`），中途打断时从当前高度继续过渡。宽度始终即时更新，不会拉伸内部文字。仅在高度过渡期间按可见高度与 `shape` 裁切内容，静止后释放裁切，使子项的按压形变与高光可以自然伸出边界。遵循系统动画时长缩放。

当外部手势或逐帧动画已经独占容器高度（例如面板拖拽、来源卡片整页变形或提示条尺寸动画）时，传入 `enabled = false`，避免叠加 `animateContentSize` 或第二套高度弹簧产生滞后。

## 按压高光

按压高光从触点中心向四周辐射柔光，光心通过二维阻尼弹簧追随手指移动。光效使用相加混合（`BlendMode.Plus`，权重 `0.28f`）点亮表面，不描绘形状边缘亮线（避免按下的元素出现生硬外框），也不使用颜色减淡（避免浅色底板过曝发白而降低文字对比度）。

使用 `Modifier.mochiPressGlow` 同时接入触摸手势与绘制：

```kotlin
val shape = MochiTheme.shapes.full
Box(
    Modifier
        .background(MochiTheme.colorScheme.secondaryContainer, shape)
        .mochiPressGlow(rememberMochiGlowState(), shape)
        .clickable(interactionSource = null, indication = null) { /* ... */ },
)
```

`mochiPressGlow` 不消费指针事件，可与 `clickable` 及 `mochiPressDeform` 组合使用。未指定固定 `radius` 时，光斑半径由 `MochiGlowDefaults.radius(size, density)` 按元素尺寸计算：`短边 × 1.2 + 长边 × 0.15`，并限制在 `40dp`（`MinRadius`）至 `160dp`（`MaxRadius`）之间。以短边为主导可避免宽扁控件铺满整片白光，同时限制大面积面板的最大光斑范围（大面板可使用 `MochiGlowDefaults.SurfaceIntensity = 0.85f` 收敛峰值）。`MochiGlowDefaults.ElementRadiusFactor` 与 `MochiGlowDefaults.SurfaceRadius` 已废弃。IDE 自动替换保留旧值 `1.1f` 和 `200.dp`。如需按控件尺寸取半径，将整个计算式改为 `MochiGlowDefaults.radius(size, density)`，返回值单位为像素。

亮度沿径向按 `0.85 × exp(−r³ × 1.6)`（`r = 距离 / 半径`）衰减至接近 `0`，边缘无拐折；着色器路径叠加 `±0.5/255` 像素抖动以消除深色表面色阶。

`mochiPressGlow` 与 `mochiPressDeform` 共用同一套滚动容器触摸节奏：位于可滚动容器（`LazyColumn`、`verticalScroll` 等）内时，按下先等待 `90ms`，确认手指未发生滚动位移后再点亮反馈；一旦外层滚动接管立即收回；未满 `90ms` 即抬起的快速轻点仍会补足至少 `90ms` 的完整亮起与回弹脉冲。位于非滚动区域时按下立即响应。

需要自行驱动手势或跨窗口共享触点时，使用 `rememberMochiGlowState` 配合 `Modifier.mochiGlow` 仅负责绘制：

| `MochiGlowState` 方法 | 说明 |
|---|---|
| `press(at = null, radius, intensity = 1f)` | 按下：光斑从 `35%` 半径展开至 `radius`，亮度升至 `intensity` |
| `moveTo(p)` | 更新目标触点，光心按阻尼弹簧追随 |
| `grow(radius, intensity)` | 按住期间滑入更大表面（如从按钮滑入菜单面板）时平滑扩大光斑；松手后调用无效 |
| `markReleased()` | 立即标记为已松手（不启动淡出动画），便于与其他收起动画同步 |
| `release()` | 松手并平滑淡出光斑 |

`MochiGlowSpec` 参数（通过 `MochiGlowDefaults.spec()` 创建）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `color` | `Color` | 白色（浅色 `alpha = 0.3f`，深色 `alpha = 0.22f`） | 高光颜色，其 `alpha` 决定最大强度 |
| `followResponse` | `Float` | `0.32f` | 光心跟手弹簧响应时间（秒） |
| `followDamping` | `Float` | `0.78f` | 光心跟手弹簧阻尼比 |

同一份 `MochiGlowState` 可直接传入融球渲染器 `drawMochiMetaball(glow = state)`，由着色器按同一衰减曲线在融合轮廓内绘制高光，颈部与主体之间无接缝。

### 按压形变

`Modifier.mochiPressDeform(scale = MochiPressDefaults.Scale, follow = MochiPressDefaults.Follow)` 在按下时将元素缩至 `0.96f`，朝手指方向最多偏移 `3dp` 并沿偏移侧轻微拉长，松手后带回弹恢复。该修饰符不消费触摸事件，仅更新绘制图层，不触发重组或重新测量。

## 弹性形变

### 橡皮筋

`rubberBand(overshoot, dimension, max)` 实现 iOS `UIScrollView` 橡皮筋阻尼公式：初始阶段接近 `1:1` 跟手，越拉阻力越大，并以 `max` 作为渐近软上限。`rubberBandPull(pointer, bounds, max)` 计算指针越出矩形边界时的二维拉动量。

将元素绑定到越界拖拽状态：

```kotlin
var pointer by remember { mutableStateOf<Offset?>(null) }
var bounds by remember { mutableStateOf(Rect.Zero) }
val rubber = rememberMochiRubberBandState(
    pointer = { pointer },
    bounds = { bounds },
    maxPull = 72.dp,
)

Box(Modifier.mochiRubberBand(rubber))
```

拖拽越界时采用快响应高阻尼弹簧（响应 `0.24s`、阻尼比 `0.86`），松手或回到边界内时切换为带轻微过冲的回弹弹簧（响应 `0.36s`、阻尼比 `0.7`）。可通过 `adjust` 回调按方向缩放目标拉动量。仅需几何计算时直接调用 `Rect.rubberStretched(pull)`：矩形整体平移 `60%`、朝拉动侧额外拉伸 `40%`，垂直轴向轻微收窄 `8%` 以保持体积感。

### 果冻形变

`Modifier.mochiJelly` 根据瞬时运动速度沿运动轴拉伸、垂直轴按体积近似守恒收窄；回弹速度反向时自然转为压扁：

```kotlin
val pos = remember { Animatable(0f) }
Box(
    Modifier.mochiJelly(
        velocity = { pos.velocity * travelPx / sizePx },
        gel = 0.6f,
        vertical = false,
    ),
)
```

`velocity` 单位为「每秒移动自身尺寸的倍数」，底层计算函数为 `jellyStretch(velocity)`（限幅 `-0.10f..0.16f`）与 `jellyCrossScale(stretch)`。

### 跟手弹簧

`MochiFollowSpring(response, dampingRatio)` 是按真实帧间隔逐步积分（内部采用 `240Hz` 子步长保证大帧间隔稳定性）的二维弹簧。即使目标位置每帧变化，位置与速度也保持连续：

```kotlin
val spring = remember { MochiFollowSpring(response = 0.32f, dampingRatio = 0.78f) }
LaunchedEffect(Unit) {
    while (true) {
        position = spring.stepFrame(target)
    }
}
```

## 融球连接

`ui.feice.mochi.effect.metaball` 将两个连续曲率圆角矩形 `a` 与 `b` 在靠近时以液态颈部相连，内置双层柔和投影与可选按压高光。在 `High` 或 `Extra` 档，融球颈使用 SkSL、AGSL 或 GLSL。`drawMochiMetaball` 无需采集背景，在 API 23–28 上也能使用 GLSL。`Mid` 档或着色器不可用时分别绘制两块 G2 形状。将 `fuse` 设为零即可关闭连接。

融合轮廓采用限制在外包圆角矩形（圆角取较小一侧）内的平滑并集（smooth-min），使液态颈仅向两形状之间的空隙生长而不会向外鼓包；两个并排胶囊合并后恰好形成完整大胶囊，不产生平直切边。

```kotlin
val renderer = rememberMochiMetaballRenderer()
val cs = MochiTheme.colorScheme
val colors = MochiMetaballColors(
    a = cs.secondaryContainer,
    b = cs.surfaceContainerHigh,
    shadow = cs.shadow,
)

Spacer(
    Modifier.fillMaxSize().drawBehind {
        val frame = MochiMetaballFrame(
            a = MochiBlob(buttonRect, buttonRect.height / 2f),
            b = MochiBlob(panelRect, 20.dp.toPx()),
            fuse = 28.dp.toPx() * proximityFuse(buttonRect, panelRect, restGap = 48.dp.toPx()),
        )
        drawMochiMetaball(
            renderer = renderer,
            frame = frame,
            colors = colors,
            shadow = MochiTheme.shadows.floating.resolve(this, cs.isDark),
            glow = glowState,
        )
    },
)
```

`MochiMetaballFrame` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `a` | `MochiBlob` | 必填 | 主形状（`MochiBlob(rect, cornerRadius)`，像素坐标） |
| `b` | `MochiBlob` | 必填 | 次形状（绘制在顶层） |
| `fuse` | `Float` | 必填 | 融合半径（px），越大颈部越宽，`0f` 表示断开 |
| `blend` | `Float` | `1f` | 颜色混合比例：`0f` 全取 `a` 色，`1f` 按距离平滑过渡至 `b` 色 |
| `merge` | `Float` | `0f` | `0f..1f`，将 `a` 整体过渡为 `b` 色（用于重叠包裹式展开） |

- **距离系数**：`proximityFuse(a, b, restGap)` 在间距大于等于 `restGap` 时返回 `0f`，接触时返回 `1f`，乘以最大融合半径即可得到 `fuse`。
- **阴影解析**：统一从 `MochiTheme.shadows.<level>.resolve(density, dark, visibility)` 解析档位（见[阴影档位](theme.md#阴影档位mochishadows)）；连续展开进度使用 `ui.feice.mochi.theme.lerp(MochiTheme.shadows.rest, MochiTheme.shadows.floating, progress).resolve(density, dark)` 插值，无阴影传 `MochiMetaballShadow.None`（直接调用 `MochiMetaballShadow.elevated` 会触发 `MochiHardcodedShadow` 检查）。
- **不透明与半透明绘制**：不透明填充时，`b` 内部安全区运行免 SDF 轻量着色器，仅边缘带与投影环运行完整 SDF 着色器；半透明填充（如 iOS 半透明语义色）在独立离屏层内合并精确 G2 轮廓后单次合成上屏，重叠区不会累加不透明度，外部投影也不会透进表面内部，调用方无需在底层重复绘制形状本体。G2 路径按尺寸自动缓存。

## 渐变遮罩与边缘模糊

`ui.feice.mochi.effect.mask` 提供容器内容渐隐遮罩、平滑渐变画刷与边缘模糊修饰符。

### 容器渐变遮罩

`mochiFadeMask` 与 `mochiScrollFadeMask` 使用 `BlendMode.DstOut` 直接擦除容器自身绘制的内容边缘，不额外覆盖纯色遮挡层，因此置于卡片、彩色背景、渐变或玻璃表面上都不会破坏底色、圆角与外部阴影。

```kotlin
// 可滚动容器（修饰符置于滚动修饰符外侧）：未到顶/底的一侧渐隐，滚到尽头时完全清晰
Column(Modifier.mochiScrollFadeMask(scrollState).verticalScroll(scrollState)) { /* ... */ }
LazyColumn(state = listState, modifier = Modifier.mochiScrollFadeMask(listState)) { /* ... */ }
LazyRow(state = rowState, modifier = Modifier.mochiScrollFadeMask(rowState, vertical = false)) { /* ... */ }
LazyVerticalGrid(columns = GridCells.Fixed(2), state = gridState, modifier = Modifier.mochiScrollFadeMask(gridState)) { /* ... */ }

// 固定边缘遮罩
Box(Modifier.mochiFadeMask(MochiFadeEdges(bottom = 48.dp))) { /* ... */ }

// 绘制阶段按帧动态计算各边强度（0f..1f），不触发重组
Box(Modifier.mochiFadeMask(MochiFadeEdges.vertical()) { edge -> /* ... */ }) { /* ... */ }
```

- **平滑曲线**：遮罩采用 `MochiSmoothGradient` 将 `smoothstep` S 曲线拆为 `16` 段色标（Skiko 和 AndroidX API 29+ 在线性 sRGB 空间插值），起止两端斜率都为 `0`，消除双色标线性渐变的生硬折线。自定义纯色到透明渐隐同样可直接调用 `MochiSmoothGradient.vertical` 或 `MochiSmoothGradient.horizontal`。
- **滚动收尾阈值**：`mochiScrollFadeMask` 在某侧仍有裁切内容时保持满强度遮罩，仅在距离滚动尽头最后 `1/4` 渐隐长度内平滑收敛至 `0`，避免内容仅溢出半行时因遮罩过浅而暴露硬裁切边。默认渐隐长度为 `24dp`（`MochiFadeMaskDefaults.Extent`）。`ui.feice.mochi.navigation.mochiScrollFadeMask` 已废弃并转发至此实现。
- **按需离屏与变换顺序**：仅当存在有效遮罩边（长度与强度都大于 `0`）时才启用 `CompositingStrategy.Offscreen`；无遮罩时保持 `Auto`，不裁切越界绘制内容。若元素带有形变平移或缩放，应将几何变换放在 `mochiFadeMask` 外层。`MochiFadeEdges` 的 `start` 与 `end` 在 RTL 布局下自动镜像。

### 渐进模糊与滚动边缘模糊

`mochiFadeMask` 只改变不透明度。以下两种模糊修饰符适用于 Skiko 和 AndroidX API 29+（API 29–30 需 GLSL）。`MochiGraphics.blur` 为 `false` 时，修饰符原样绘制内容，顶栏模糊样式回退为 `SolidFade`。

- `Modifier.mochiProgressiveBlur(edges, blur = MochiProgressiveBlurDefaults.Blur, amount = MochiFadeAmount { 1f })`（`Blur = 12.dp`）在各条指定边缘混合多级高斯模糊，可与使用相同 `edges` 的 `mochiFadeMask` 叠用。模糊半径低于 `0.3px` 时跳过模糊。
- **`Modifier.mochiScrollEdgeBlur(top, alpha = { 1f })`**：顶栏下方的滚动内容模糊，挂在滚动容器上。模糊参数读取 `MochiTheme.materials.scrollEdge`（为 `null` 时不生效）：`Frosted` 样式对 `top` 以上的条带执行降采样高斯模糊并在 `top` 处硬截断；`GradientBlur` 样式在栏下沿附近混合多级模糊。`MochiLargeTitleScaffold`、`MochiCompactTitleScaffold` 与 `MochiSheetScaffold` 已内置接入；自定义页面将 `top` 设为顶栏下沿距容器顶边的距离，`alpha` 与顶栏的 `backgroundProgress` 共用即可。它与导航包中为栏自身铺设半透明底色和细线的 `mochiScrollEdgeFade` 配合使用，直接模糊容器内容，无需额外录制背景源。

两种修饰符只模糊边缘条带。越界采样时沿用最近的边缘像素（`CLAMP`）。

## 柔和投影

`ui.feice.mochi.effect.shadow` 提供与融球共享 `MochiMetaballShadow` 参数的双层高斯投影（内收大半径环境影 + 贴近底部的柔和接触影），用于替代 Material 的光源高度阴影 `shadowElevation`。仅白名单浮层（底栏与悬浮侧栏/侧边栏外框、FAB、菜单、模态弹窗/提示条/透镜浮层、开关/滑块/取色拇指及拖拽拾起项）允许绘制投影，视觉浓淡不重于 `raised` 基准；正文卡片、列表行、按钮与选中指示块默认不画阴影（由 `MochiUnauthorizedShadow` 与 `MochiHardcodedShadow` 检查，仅确属自定义浮层容器时才标注 `@Suppress("MochiUnauthorizedShadow")`）。绘制时先画阴影再画形状本体，使本体的抗锯齿边缘自然落在柔和阴影上，避免挖洞裁切留下灰暗硬线。

```kotlin
val shadowLevel = MochiTheme.shadows.raised
val shadowColor = MochiTheme.colorScheme.shadow
val isDark = MochiTheme.colorScheme.isDark

Box(
    Modifier
        .drawBehind {
            drawMochiShadow(
                rect = size.toRect(),
                cornerRadius = size.minDimension / 2f,
                shadow = shadowLevel.resolve(this, isDark),
                color = shadowColor,
            )
        }
        .background(containerColor, MochiCapsule),
)
```

| 重载 | 适用场景与渲染机制 |
|---|---|
| `DrawScope.drawMochiShadow(rect, cornerRadius, shadow, color)` | 胶囊与圆角矩形使用解析高斯阴影着色器（横向 `erf` 积分、竖向 `4` 点高斯积分、`±0.5/255` 抖动）。Skiko 使用 SkSL，AndroidX 使用 AGSL 或 GLSL。圆角阴影无需采集背景，在 API 23–28 上也能用 GLSL。 |
| `DrawScope.drawMochiShadow(path, shadow, color)` | 适合静止路径。Skiko 使用 Skia `MaskFilter.makeBlur`。AndroidX 在 API 28+ 使用 `Paint.setShadowLayer`，更低版本绘制四圈渐淡的胶囊环。逐帧变形的圆角矩形优先用上面的重载。 |

## 玻璃渲染与性能

`ui.feice.mochi.effect.glass` 提供液态玻璃背景采样、独立玻璃表面与多块融合容器：

| API | 说明 |
|---|---|
| `rememberMochiBackdrop` / `Modifier.mochiBackdropSource` | 声明并录制玻璃背后的内容源；通过 `LocalMochiBackdrop` 向浮在上方的栏与玻璃组件提供采样图层 |
| `rememberMochiBarBackdrop` | 仅在当前主题 `controlGlass` 开启时创建背景源，纯色模式下返回 `null` 免去录制 |
| `MochiGlassSurface` / `MochiGlassCapsule` | 单块圆角矩形或胶囊玻璃表面，无材质或无背景源时自动回退为材质 `fallbackColor` 纯色 |
| `MochiMorphGlassSurface` | 侧栏等变形玻璃表面。用 `bounds` 和 `cornerRadiusPx` 提供当前像素边界与圆角，过渡时可用 `partnerBounds` 指定要融合的第二个形状。 |
| `MochiGlassGroup` / `rememberMochiGlassGroupState` / `MochiGlassItem` | 通过弹簧定位 `MochiGlassItem` 句柄（`state.item(...)`，支持 `cornerRadius`、`visible`、`dim`）并提供 `bloom` 生长收回、`appear`、`pop`（子项挂 `Modifier.mochiGlassItem`）。开启 `MochiGraphics.shaders` 时多块玻璃融合为一块，否则不绘制连接颈部。 |
| `MochiGlassBlobs` | 多个 `MochiBlob` 圆角矩形的形变转场。开启 `MochiGraphics.shaders` 时玻璃和纯色模式均可连接相邻形状，否则逐块绘制。 |
| `MochiVibrant` | 类 iOS `UIVibrancyEffect` 内容活力层，以子内容为遮罩填充经模糊与 `4×5` 色彩矩阵提拉对比度后的背景 |
| `LocalMochiGlassShadow` / `MochiNoGlassShadow` | 绘制阶段按帧控制玻璃外阴影强度（`0f..1f`），顶栏在内容未滚入下方时借此隐藏阴影 |
| `LocalMochiGlassDark` / `MochiGlassContent` | 提供自适应明暗翻转后的当前深浅状态，以及玻璃上的 `label`、`secondary`、`separator`、`accent` 语义前景色 |
| `mochiGlassOverflow()` | 返回当前主题玻璃外阴影与轮廓环超出自身边界的宽度，供外层 `mochiBlur` 或 `MochiBlurTransition.overflow` 预留离屏边距 |

### 采样与渲染管线

- **兄弟节点与单次录制**：玻璃表面必须与 `mochiBackdropSource` 作为兄弟节点置于其后，避免玻璃采样到自身。两者拥有独立的绘制边界，兄弟控件动画不会触发静止背景重录；内部通过单次图层回放保证即使多层脚手架嵌套，可见内容每帧也只绘制一遍。`MochiNavHost` 仅在浮层读取背景或共享顶栏转场期间捕获窗口背景，常规页面滚动直接复用显示层。
- **模糊金字塔**。标准和厚实玻璃按 `0.5 × 密度` texel/pt 录制背景，在窗口边界重复边缘像素。全模糊大面板可降低初始采样分辨率。`13` 点下采样的级数由模糊半径决定，通透样式约 `1` 级，标准样式 `4–6` 级，大面板 `8–9` 级。AGSL 按 `2 px/pt` 计算折射、模糊、面色与渗色，再以全分辨率合成阴影、高光、染色与按压反馈。GLSL 和 SkSL 合并面色与收尾两步。
- **图层共享**。`MochiGlassGroup`、按钮组与菜单水滴中的融合块共用渲染资源。菜单按按钮、展开面板与弹簧运动范围预留采样区域，超出时按 `32px` 步长扩容。GLSL 复用 EGL 上下文和背景纹理，在硬件画布上通过硬件位图将结果绘制到前景下方。
- 开启 `MochiGlass.adaptive` 时，AndroidX 通过 `PixelCopy` 采样窗口。Skiko 直接读取不透明底色，或在渲染线程将已登记的 Compose 背景图层局部回放到小位图中取样。两端在跟踪到滚动或转场时暂停图层采样。

## 图形档位（MochiGraphics）

`ui.feice.mochi.theme.MochiGraphics.level` 控制全局图形质量档位，库内高开销渲染路径统一按该档位决定开关与强度。修改 `level`（可观察状态）立即生效，持久化由宿主应用自行管理。

| 能力 | `Mid`（中） | `High`（高，默认） | `Extra`（超高） |
|---|---|---|---|
| 模糊（`MochiGraphics.blur`，Skiko 和 AndroidX API 29+，API 29–30 需 GLSL） | 开启（`1.0×`） | 开启（`1.0×`） | 开启（半径 `1.5×`，`blurScale = 1.5f`） |
| `MochiGraphics.shaders`（液态玻璃与融合，Skiko 和 AndroidX API 29+，API 29–32 需 GLSL） | 关闭 | 开启 | 开启 |
| 任意路径柔和阴影（`MochiGraphics.softShadows`，Skiko 和 AndroidX API 28+） | 开启 | 开启 | 开启 |
| 主题揭开边缘（`MochiGraphics.softReveal`） | 清晰硬边 | 羽化边缘 + 光晕 | 羽化边缘 + 光晕 |
| AndroidX 屏幕刷新率 | 保持窗口原设置 | 保持窗口原设置 | 请求当前分辨率下最高刷新率 |

- `Mid` 保留平台支持的模糊与阴影，玻璃改用实色表面，融球不绘制连接。API 23–28 无法采集背景，`MochiGraphics.shaders` 为 `false`，独立融球、圆角阴影与强度滑块流光仍可用 GLSL 绘制。
- API 29–32 默认使用毛玻璃。折射和菜单透镜需要 `MochiGraphics.legacyFullLiquidGlass = true`。融球和阴影不受影响。
- `MochiGraphics.glslEnabled` 默认为 `true`，设为 `false` 可全局关闭 GLSL。`MochiGraphics.forceGlsl` 默认为 `false`，在开启 GLSL 且支持 OpenGL ES 3 的 API 33+ 设备上，设为 `true` 可与 AGSL 对照。这些开关均不影响 Skiko。
- **窗口刷新率托管**：AndroidX 最外层 `MochiTheme` 根据档位设置窗口的 `preferredDisplayModeId`（仅在当前物理分辨率匹配的显示模式中选择最高刷新率），离开组合时恢复原窗口设置。Skiko 的刷新率由宿主管理。
- **自定义效果接入**：编写自定义特效时应读取 `MochiGraphics.blur`、`shaders`、`softShadows`、`blurScale`、`reveal`、`softReveal`，无需重复判断 `Build.VERSION.SDK_INT`，保证同一档位下整套界面表现一致。

## 主题揭开

`MochiThemeRevealHost` 与 `rememberMochiThemeRevealState()`（位于 `ui.feice.mochi.effect.content`）为整套主题或深浅色切换提供屏幕级过渡动画：

```kotlin
val revealState = rememberMochiThemeRevealState()

MochiThemeRevealHost(state = revealState) {
    val colorScheme = animateMochiColorScheme(
        target = controller.currentColorScheme(),
        animate = !revealState.isRevealing,
    )
    MochiTheme(colors = colorScheme) {
        AppContent()
    }
}
```

### 两种屏幕级过渡

- `revealState.reveal(origin = null) { ... }` 先截取旧画面再切换主题。AndroidX 在 API 26+ 通过 `PixelCopy` 截取窗口区域，Skiko 通过 `GraphicsLayer.toImageBitmap()` 截取 `MochiThemeRevealHost` 录制的内容。`Page` 弹簧从 `origin` 或最近按下的位置扩大洞口。开启 `MochiGraphics.shaders` 时由距离场着色器绘制洞口，否则使用 G2 路径。`High` 和 `Extra` 有逐渐收窄的 `20dp` 羽化边和光晕，`Mid` 使用硬边。新画面从 `0.97` 放大至 `1.0`。连续点击合并到最后一次变更，接力动画改用 `Settle`，从 `0.99` 开始缩放。宿主尺寸变化后会丢弃不匹配的截图。
- `revealState.crossfade { ... }` 在旧截图下直接显示新内容。旧截图在 `500ms` 内从清晰过渡到缓存的 `18dp` 模糊画面并淡出。AndroidX API 26–30 直接淡出截图，不模糊。

两种过渡分帧显示截图、应用主题和启动动画。给 `animateMochiColorScheme` 传入 `animate = !revealState.isRevealing`，避免重复执行配色动画。开启减弱动态效果、关闭动画、截图失败或在 AndroidX API 26 以下运行时，直接应用变更。

### 空安全切换辅助函数

设置页持有的 `MochiThemeRevealState?` 在预览或测试环境下可能为 `null`。库提供三个扩展函数简化调用：

```kotlin
// 有 Host 时从触点揭开，为 null 时直接修改
revealState.revealOrChange { controller.colorSchemeMode = mode }

// 仅在实际深浅色翻转时执行揭开；未翻转（如浅色系统下从「浅色」切到「跟随系统」）时直接修改并走颜色插值
revealState.revealIfShadeChanges(
    fromDark = nowDark,
    toDark = mode.isDark(systemDark),
) {
    controller.colorSchemeMode = mode
}

// 切换整套视觉风格（字体、图标、控件配色同步变更）：执行原位模糊交叉
revealState.crossfadeOrChange { settings.style = nextStyle }
```

仅在字体、图标、材质与控件色板整体切换（无法逐属性插值）时使用屏幕级转场：明暗翻转用 `revealIfShadeChanges`，跨风格切换用 `crossfadeOrChange`。修改莫奈种子色或对比度等连续参数时直接更新状态，交由 `animateMochiColorScheme` 平滑插值。
