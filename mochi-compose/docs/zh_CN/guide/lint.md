# Lint 检查

[指南](../../../README.zh-CN.md#指南)  /  [English](../../guide/lint.md)

`mochi-compose` 自带 Android Lint 检查，覆盖版面、文案、圆角、阴影与描边、按压反馈和内容过渡。规则对应 [应用接入规范](application-integration.md) 与 [设计规范](design-principles.md)。

## 接入

无需配置。检查以 `lint.jar` 打包在 `mochi-compose` 的 AAR 里，依赖 `mochi-compose` 的模块会自动带上。运行 `./gradlew lint`（或 `lintDebug`、`lintRelease`）即可，Android Studio 中也会直接在代码里标出。问题 ID 均以 `Mochi` 开头。

只有解析到 `ui.feice.mochi.*` 中函数的调用才算 Mochi 调用。文案类检查读取传给 Mochi 组件或任意 `Text(...)` 的字符串字面量，以及字符串模板中的常量部分。

## 规则

| ID | 级别 | 检查内容 | 改为 |
|---|---|---|---|
| `MochiNestedCard` | Warning | `MochiListCard`、`MochiListSection` 或 `mochiListSection` 放在另一个同类组件的内容里 | 卡片只保留一层：内层分组拆成行，或改为用 `MochiDefaults.SectionSpacing` 隔开的同级分组 |
| `MochiMultipleHeroButtons` | Warning | 同一函数中出现多个 `MochiHeroIconButton` | 一屏只留一个视觉重心，次要操作用 48dp / 36dp 的 `MochiIconButton` |
| `MochiTooManyCards` | Informational | 同一函数中卡片调用超过 4 个 | 降低信息密度；头图、读数、主操作舞台和空状态直接放在 `MochiDefaults.groupedBackground()` 上 |
| `MochiDotJoinedText` | Warning | 文案包含 `·` 或 ` • ` | 数量或简短状态放行尾 `value`，补充说明放 `subtitle`，其他事实单独成行 |
| `MochiEmojiText` | Warning | 文案包含 emoji | 用文字写明事实；需要图形表意时用 `MochiLucideIcon` |
| `MochiGradientBackground` | Warning | 在导入了 `ui.feice.mochi` 的文件里，把 `Brush.*Gradient(...)` 直接或经同一函数内的局部 `val` 传给 `Modifier.background(...)` | 背景颜色来自主题（`MochiDefaults.groupedBackground()`、`MochiTheme.colorScheme`、玻璃材质） |
| `MochiFullWidthButton` | Informational | `MochiButton` 的 `modifier` 调用了 `fillMaxWidth` | 正文按钮按内容自然宽度 |
| `MochiIconTextButton` | Informational | `MochiButton` 内容里同时有 `MochiLucideIcon` / `MochiIonicon` / `MochiIcon` 和 `Text` | 文字按钮保持纯文字；通用图形含义用带 `contentDescription` 的 `MochiIconButton` |
| `MochiCircularCorner` | Warning | 函数或 lambda 中直接调用 Compose 的 `RoundedCornerShape` 或 `drawRoundRect`，跳过 `CircleShape`、`MochiIcon` 图形和库内阴影实现 | 用 `MochiRoundedRectangle` 或 `MochiCapsule`。库内绘制可用 `drawG2RoundRect` 或 `drawG2Capsule` |
| `MochiDefaultClickable` | Warning | Foundation 的 `clickable` 省略了 `indication`，同一条修饰符链也没有 Mochi 按压反馈 | 传入 `indication = mochiPressIndication()` 或接入 `mochiPressGlow` |
| `MochiListRowPress` | Warning | 给 `MochiListRow` 等列表行的 `modifier` 传入了带非空 `indication` 的 `clickable`、`combinedClickable`、`selectable`、`toggleable`、`triStateToggleable` 或 `indication` | 改用行自带的 `onClick`（搭配 `selected`、`toggleableState`、`role`）或 `MochiSelectableRow` |
| `MochiInstantIcon` | Warning | `if` 或带 `else` 的 `when` 只有两个分支，各显示一个不同的 Material 或 Mochi 图标 | 用 `MochiMorphIcon`，轮廓差异大时用 `MochiBlurCrossfade` |
| `MochiInstantCounter` | Warning | Material 或 Mochi 的 `Text` 直接显示 `Int` 或 `Long` 引用的无参 `toString()` 结果 | 变化的整数用 `MochiCounterText(count.toLong())` |
| `MochiDoubleSizeAnimation` | Warning | `MochiBlurText`、`MochiCounterText` 自身或只含这一项的 Compose 基础布局使用 `animateContentSize` | 去掉外层尺寸动画，让文字组件独自控制尺寸变化 |
| `MochiInlineMotion` | Informational | Android 应用模块的 `@Composable` 函数里直接调用 Compose 的 `spring` 或 `tween`，跳过非 `Float` 动画和显式使用 `LinearEasing` 的时间轴 | 按用途选择 `MochiMotionTokens`，如位移用 `Control`，淡入用 `Fade` |
| `MochiUnauthorizedShadow` | Warning | 在浮动白名单（底栏/悬浮侧栏外框、FAB、菜单、弹窗/提示浮层、开关/滑块/取色拇指及拖拽拾起项）之外调用 `drawMochiShadow`、`drawRoundRectShadow`、传入非 `None` 阴影的 `drawMochiMetaball`、`Modifier.shadow`、`Modifier.dropShadow` 或设置非零 `shadowElevation` | 正文卡片、列表行、按钮与选中指示块默认不画阴影；确属浮层组件时复用现有浮层容器 |
| `MochiHardcodedShadow` | Warning | 在 `MochiShadows.kt` / `MochiMetaball.kt` 之外直接构造 `MochiMetaballShadow` / `MochiMetaballShadow.elevated` 或 `MochiShadowLevel`、直接调用 `drawRoundRectShadow` / `Paint.setShadowLayer`，或使用 `Modifier.shadow` / `Modifier.dropShadow` / 非零 `shadowElevation` | 从 `MochiTheme.shadows` 解析语义档位并配合 `MochiTheme.colorScheme.shadow` 调用 `drawMochiShadow` |
| `MochiUnauthorizedBorder` | Warning | 库内非描边白名单组件调用 `mochiBorder` / `Modifier.border`，或应用层向 `MochiListCard`、`MochiListSection`、`MochiListRow`、`MochiCardStack`、`MochiSegmentedControl`、`MochiTabBar`、`MochiNavigationRail` 等传入描边修饰符 | 去掉装饰性细描边，依靠 `groupedBackground`、`groupedContainer` 与 `MochiDefaults.selectedIndicator()` 的表面色阶区分层次 |

显式传入 `indication`（含 `null`）或将 `enabled` 固定为 `false` 时，按压检查跳过该调用。图标和数字检查跳过已有 `MochiBlurCrossfade`、`AnimatedContent` 或 `Crossfade` 的内容。数字检查也跳过常量、拼接和带进制参数的转换。

## 关闭检查

用标准注解在单个声明或调用处关闭：

```kotlin
@Suppress("MochiFullWidthButton")
@Composable
fun CheckoutBar() {
    MochiButton(onClick = onPay, modifier = Modifier.fillMaxWidth()) { Text("支付 42.00") }
}
```

在模块的 `build.gradle.kts` 里整体关闭或调整级别：

```kotlin
android {
    lint {
        disable += "MochiTooManyCards"
        warning += "MochiFullWidthButton"
    }
}
```

`lint.xml` 与基线文件的用法和其他 Lint 问题相同。

## 局限

这些检查是启发式的：只统计单个函数内的调用、读取字符串字面量，看不到跨多个函数拼出的版面、从资源加载的文字，也看不到实际画面。Lint 全部通过不代表页面符合设计规范，有意为之的设计也可能被误报。把提示当作对照 [设计规范](design-principles.md) 复查页面的线索，确属有意的地方直接关闭即可。
