# 贡献指南

[English](CONTRIBUTING.md)

欢迎提交 Issue 与 Pull Request，中英文均可。

## 使用库开发应用

使用现有组件开发应用时，请先阅读 [应用接入规范](docs/zh_CN/guide/application-integration.md) 并从 [MochiAppStarter.kt](example/src/main/java/ui/feice/mochi/starter/MochiAppStarter.kt) 起步，按实际场景接好主题、导航、共享顶栏与内容变换。本页仅面向组件库本身的开发与维护，不替代应用接入清单。

## 工程结构

```text
mochi-compose/        核心组件库
  src/androidMain/kotlin/ui/feice/mochi/  Android 实现与专用 API
  src/desktopMain/kotlin/ui/feice/mochi/  desktop JVM 实现（Skiko）
  src/commonMain/kotlin/ui/feice/mochi/   共享组件与平台接口，包结构如下
  theme/              主题、配色、控件配色、材质、阴影档位、字阶与字形度量、系统栏
  basic/              基础控件与浮层
    menu/             下拉菜单、上下文菜单与弹出层共用的菜单引擎（内部）
    parts/            共用控件原语：滑块旋钮、矢量符号、触摸热区外扩（内部）
  list/               分组卡片列表、滑动操作、拖拽排序、字母索引
  navigation/         导航主机、转场、预测性返回、标题与标签脚手架、侧边栏
  picker/             滚筒、日期时间、日历与颜色选择器
  chart/              柱状图、折线图与环形图
  effect/             可独立复用的公开视觉效果，按效果分包
    content/          内容变换与主题揭开
    elastic/          按压形变与橡皮筋弹性
    glass/            液态玻璃表面、分组与背景来源，渲染实现在 engine/
    glow/             按压高光光晕
    mask/             渐进边缘模糊、滚动渐隐遮罩与平滑渐变
    metaball/         融球并集与程序化阴影
    overscroll/       越界回弹与惯性滚动，cresto/ 为改编的 Cresto 实现（内部）
    scroll/           自动隐藏快速拖动滚动条、滚动过渡、弹性头图与速度模糊
    shadow/           阴影绘制
    symbol/           图标符号离散与状态动效、显隐替换与可变色
  gesture/            按住滑选手势控制与触摸节奏原语（内部）
  anim/               弹簧曲线预设与减弱动画控制
  shape/              G2 连续曲率圆角、胶囊、超椭圆、同心圆角与表现力多边形变形
  overlay/            窗口级浮层（Android 用 DecorView，desktop 用 Popup，内部）
  utils/              触感兼容层、窗口坐标、全屏边到边与预渲染
mochi-ios/            可选 iOS 外观模块：系统色板、活力色与 iosMaterials
mochi-nothing/        可选 Nothing 外观模块
mochi-material3/      可选的 Material 3 迁移模块
mochi-navigation3/    可选的 Navigation 3 显示模块
mochi-nav-typed/      MochiNavHost 的类型化路由模块
mochi-markdown/       按主题显示 Markdown 的可选模块
mochi-icons/          完整 Lucide 矢量图标模块
mochi-lint/           随 mochi-compose AAR 发布的 Lint 检查
example/              Android 示例与共享源码
  src/commonMain/kotlin/ui/feice/mochi/demo/  共享应用外壳与外观设置
    catalog/          目录注册、分段、网格与搜索
    pages/            各组件演示页
    theme/            外观、色板与玻璃样式页
    common/           演示专用辅助组件，业务应用不可依赖
    onboarding/ about/  首次启动引导与关于页
    tablet/           平板与宽窗口的侧栏外壳
    strings/          英文与西班牙文词典，键是中文原文
  src/commonMain/composeResources/  示例共享资源
  src/main/java/ui/feice/mochi/
    demo/             Android 入口、WebView 页与平台实现
    starter/          独立可复制的应用骨架
example-desktop/      Windows 示例入口、窗口与平台实现
native-win/           Windows 原生移植：Skia 桥接、Compose 模块与窗口宿主（不发布，仅 Windows 可构建）
example-native/       Windows 原生示例入口与自检，页面与其他端共用
docs/                 英文文档，中文对应版本位于 docs/zh_CN/ 同名文件
llms.txt              面向编程助手的精简接入索引
spotless/             Apache-2.0 版权头模板
artifacts/            本地调试截图与对照资料（已忽略，不提交）
```

### 新文件放哪

共享 Compose 代码放在 `commonMain`。平台调用通过 `expect`/`actual` 或接口隔离，在 `androidMain` 和 `desktopMain` 使用相同的包名。移动 Android 公开函数时保留 JVM 签名和文件名。

`ComponentActivity.mochiEnableEdgeToEdge()` 和 `ProvideMochiTextToolbar` 仅在 Android 提供。desktop 的系统栏、刷新率和窗口色彩模式由宿主管理。desktop 不支持 WebView，保留的空实现见[浏览器说明](docs/zh_CN/components/browser-sheet.md)。

1. 公开组件放入 `basic/` 或对应领域包（`list/`、`navigation/`、`picker/`、`chart/`），按组件组织文件：`MochiXxx.kt`、`MochiXxxDefaults.kt`，仅服务该组件的 `internal` 辅助文件（如 `SheetGeometry.kt`）放在同目录。
2. 两个及以上组件共用的内部实现放入专用子包（`basic/menu/`、`basic/parts/`、`effect/glass/engine/`），不要散落在 `basic/` 根目录。
3. 可独立使用的视觉效果放入 `effect/<名称>/`，提供公开 API 与 KDoc，供各组件直接复用。
4. 特定外观专属的配色与辅助能力放入对应模块（`mochi-ios`、`mochi-nothing`），`mochi-compose` 不依赖任何外观模块。
5. 测试包路径与被测代码保持一致。`mochi-compose` 的纯计算与 Robolectric/Roborazzi 截图测试放入 `src/androidUnitTest/kotlin`，设备测试与渲染基准放入 `src/androidInstrumentedTest/kotlin`。双目标共用的 JVM 测试放入 `src/commonTest/kotlin`，Skia 测试放入 `src/desktopTest/kotlin`。
6. 单文件控制在 600 行以内。组件体积增大时，将状态类、几何计算或子部件拆分为同包下的兄弟文件（如 `TabBarState.kt`、`NavGeometry.kt`、`MochiListRow.kt`）。
7. 保持仓库根目录整洁，本地调试截图与对比素材统一放入 `artifacts/`。

## 开始之前

1. 动工前先读 [设计理念](docs/zh_CN/guide/philosophy.md) 与 [设计规范](docs/zh_CN/guide/design-principles.md)，视觉、几何与动效改动都按其中的规则与优先级评审。
2. 新增组件请遵循 [新增组件](docs/zh_CN/guide/adding-components.md)，优先复用既有通用效果与菜单引擎，不重复编写手势或着色器逻辑。
3. 涉及较大 API 变动或架构调整时，请先提 Issue 讨论达成一致。

## 公开 API 与依赖

`mochi-compose`、`mochi-ios`、`mochi-nothing`、`mochi-icons` 在两端都不引入 Compose Material 或 Material 3。控件基于 Compose Foundation。已有 Material 主题的迁移代码放在可选的 `mochi-material3`。评审时核对依赖变更。

**已有的公开 API 不改。** 只在旁边新增，并保留旧签名。移除或改动之前必须先得到维护者同意。新增、废弃或改动的接口都要在 Pull Request 里逐项列出。`python .github/scripts/check_api_compat.py` 会与最近的发布版本比较，CI 也会运行。见 [API 稳定性](docs/zh_CN/guide/api-stability.md)。

遵循语义化版本。补丁版本修复问题，次版本增加兼容能力，不兼容变更要升级主版本。移除公开 API 前先标 `@Deprecated`，提供可用的 `ReplaceWith`，至少再保留一个完整次版本。比如 0.6 废弃的接口在整个 0.7 系列仍须可调用。公开签名不暴露 alpha 依赖或实验 API 的类型，泛型实参、接收者和回调也要检查。评审时对照源码和两端的 `.api` 快照。

## 代码

- 所有库模块开启 Kotlin Explicit API 模式：公开声明必须显式写出 `public`、返回类型与 KDoc。
- Composable 参数顺序（遵循 miuix 规范）：
  1. 必填状态与回调
  2. `modifier: Modifier = Modifier`
  3. `enabled: Boolean = true`
  4. 来自 `MochiXxxDefaults` 的视觉与行为参数
  5. 尾随 `@Composable` 内容插槽
- 颜色、字阶与形状统一从 `MochiTheme` 读取；公开 API 中的集合参数使用 `kotlinx.collections.immutable`（`ImmutableList`）。
- 注释用来解释「为什么这样做」，不复述代码字面逻辑；既有注释以中文为主，新注释使用中文或英文都可以。
- 提交前运行 `./gradlew spotlessApply`；CI 会执行 `./gradlew spotlessCheck`（校验 ktlint、Compose 规则与 Apache-2.0 许可头）。
- 各发布模块的公开二进制签名记录在各自的 `<模块>/api/` 目录下，CI 通过 `./gradlew apiCheck` 校验。有意修改公开 API 后，运行 `./gradlew apiDump` 并将 `.api` 变更随代码一并提交。
- `effect/glass/engine/` 中的液态玻璃着色器与配方常量直接移植自 [liquid.refract.im](https://liquid.refract.im/launch/) 的 WebGL 实现（见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)）。请保持配方常量原值，`LiquidRecipeTest` 会与原版 JavaScript 输出逐项比对。
- 在 `mochi-compose` 或 `example` 中新增或重命名类后，运行 `./gradlew updateBaselineProfiles` 重新生成 `baseline-prof.txt`（打包工具不展开按包通配符，未覆盖的类在首次执行转场时可能退回解释执行而掉帧）。

## 文档和示例

文档写给第一次接触 Mochi 的开发者。

- 每页先用大白话说明组件做什么，再给一个粘贴就能用的短例子。细节、参数和边界情况放在后面。
- 开头的例子用 `<!-- snippet: 名称 -->` 标记，源码放在 `example/src/main/java/ui/feice/mochi/starter/`。`check_docs.py` 会核对两边一致，保证例子能编译。
- 一段只讲一件事。表格单元格超过一句话时改用列表。

### KDoc

KDoc 是使用者在编辑器里看到的说明，写给正在调用这个接口的人。

- 第一句说明它做什么、用在哪里。有相近的组件时，说明怎么选。
- 接着写调用时必须知道的事：状态由谁保存、什么时候回调、传 `null` 会怎样、有什么限制。
- 每个参数用一句话说清作用和单位。`modifier`、`content` 等看名字就懂的参数可以不写。
- 主要组件附一段短例子。
- 不写开发过程：以前怎样、为什么改、参考了谁、数值怎么得来。实现细节写在函数体内的普通注释里。
- 只为旧代码保留的接口，写明新代码该用哪个。

```kotlin
// 不要这样写
/** 步进器（iOS UIStepper 逆向尺寸），旧版长按会多加一次，现已修复。@param step 步长 */

// 这样写
/**
 * 用减号和加号按钮调整一个整数，适合份数、人数这类范围不大的值。
 * 范围很大时用 [MochiIntField] 直接输入。
 *
 * @param step 每次加减多少。
 */
```

提交前运行 `python .github/scripts/check_kdoc.py`，它会找出缺少的说明、写错的参数名和混进来的开发背景。

### 同步更新

调整组件的公开 API、默认值或可见行为时，请同步更新以下内容：

- `docs/`：英文文档
- `docs/zh_CN/`：中文同名文档，结构与事实保持一致
- `example/` 中对应的组件演示页
- `gradle.properties` 中的 `EXAMPLE_VERSION_CODE`：改变了演示应用运行表现时递增 `1`；纯文档修订或不影响启动演示的应用骨架调整无需递增。

### 示例应用

各平台都编译 `example/src/commonMain/kotlin` 里的页面，共享页面在这里修改。平台代码放在 `example/src/main/java` 与 `example-desktop/src/main/kotlin` 下的同名包。运行命令、打包和热重载见[运行示例](docs/zh_CN/guide/running-examples.md)。

页面文字在源码里写中文，英文和西班牙文译文加到 `demo/strings/` 里对应的一对文件。

## 验证范围

验证范围以当前任务要求为准。编译通过不等同于交互或真机验收通过；当用户保留实机验收时，不要擅自操作连接设备。交付报告中请分别列出格式与编译、自动化测试及实机验证结果。

### 迭代时的快速验证

只验证改动能影响到的部分，完整检查由每次推送触发的 CI（`.github/workflows/build.yml`）负责。本地用 debug 构建，只有检查 R8 产物或测性能时才打 release。本地的 `spotlessCheck` 只检查相对 `origin/main` 改过的文件，需要像 CI 一样检查全仓库时加 `-PspotlessAll`。

| 改动 | 本地运行 |
|---|---|
| 只改文档 | `python .github/scripts/check_docs.py`，不用构建，会检查本地链接、双语配对、README 收录和例子代码。 |
| 组件代码 | `./gradlew spotlessCheck :mochi-compose:compileDebugKotlinAndroid :mochi-compose:compileKotlinDesktop`，再加相关测试：`./gradlew :mochi-compose:testDebugUnitTest --tests "*Xxx*"` |
| 外观 | `./gradlew :mochi-compose:testDebugUnitTest -Proborazzi.test.verify=true --tests "*ScreenshotTestClass*"` |
| 共享演示页 | `./gradlew :example:compileDebugKotlin :example-desktop:compileKotlin` |
| Android 演示或骨架 | `./gradlew :example:compileDebugKotlin`，要安装时才运行 `:example:assembleDebug` |
| 桌面演示 | `./gradlew :example-desktop:compileKotlin`，调界面时用 `:example-desktop:hotRunDesktop -Pmochi.startPage=<页面>` |
| 公开 API | 再加 `./gradlew apiCheck`（新增接口后先 `apiDump`）与 `python .github/scripts/check_api_compat.py` |
| Lint 规则 | `./gradlew :mochi-lint:test` |
| 发布构建、全量截图、基线配置 | 交给 CI，或在打发布标签前运行 |

## 测试

- 构建发布产物：
  `./gradlew :mochi-compose:assembleRelease :example:assembleRelease`
- 运行单元测试与 JVM 截图测试（需 JDK 21）：
  `./gradlew :mochi-compose:verifyRoborazziDebug :mochi-ios:testReleaseUnitTest :mochi-nothing:testReleaseUnitTest :mochi-icons:testReleaseUnitTest :mochi-material3:verifyRoborazziDebug :mochi-material3:testReleaseUnitTest :mochi-material3:desktopTest :mochi-markdown:verifyRoborazziDebug :mochi-markdown:desktopTest`
  主要组件的浅色与深色状态通过 Robolectric + Roborazzi 在 JVM 上直接渲染，并与 `<模块>/src/androidUnitTest/screenshots/` 中的基准图比对（`mochi-compose`、`mochi-material3` 与 `mochi-markdown` 均如此），无需启动模拟器。有意调整外观后，运行 `./gradlew :mochi-compose:recordRoborazziDebug`（M3 控件用 `:mochi-material3:recordRoborazziDebug`，Markdown 用 `:mochi-markdown:recordRoborazziDebug`）重录基准图，逐张核对图像差异后再提交。
- 编译设备端测试（CI 同步执行）：
  `./gradlew :mochi-compose:compileDebugAndroidTestKotlinAndroid :example:compileDebugAndroidTestKotlin`
- 在示例应用中手动验证时，覆盖浅色与深色模式、系统大字号，以及「开发者选项」关闭动画的场景。
- 修改融球着色器时，在 `MochiRenderBenchmark` 中补充对应测试场景并运行 `./gradlew :mochi-compose:connectedDebugAndroidTest`。

`example` 的 `release` 构建默认启用 R8 优化（Kotlin 2.3.21 与 AGP 9.0.1）。`-PmochiMinify=false` 仅用于显式诊断；资源压缩保持关闭，以保留按名称动态读取的校准素材。性能测量中不可混算优化构建与未优化构建的数据。

设备测试默认针对 `debug` 构建运行。传入 `-PmochiTestBuildType=release` 可针对启用 R8 的 `release` 应用运行测试，并额外加载 `example/proguard-benchmark-target.pro` 以保留仅供测试入口调用的共享成员；记录基准测试 APK 哈希时请一并注明是否启用了该参数。

## 发布

推送 `v<版本>` 标签（如 `v0.3.0`）会触发 `.github/workflows/publish.yml`：工作流先执行 `apiCheck` 与单元及截图测试，随后将 `mochi-compose`、`mochi-icons`、`mochi-ios`、`mochi-nothing`、`mochi-material3`、`mochi-navigation3`、`mochi-nav-typed`、`mochi-markdown` 发布至 Maven Central（坐标 `io.github.feice11:<模块>:<版本>`），并创建附带签名示例 APK 的同名 GitHub Release，发布说明自动提取自 [CHANGELOG.md](CHANGELOG.md) 对应版本章节。

打标签前，先将 `CHANGELOG.md` 中的 `## Unreleased / 未发布` 重命名为 `## <版本> — <日期>`（缺少对应版本标题时工作流会中止发布），并将 `gradle.properties` 中的 `VERSION_NAME` 更新为下一个 `-SNAPSHOT`。Maven 坐标与 POM 元数据定义在 `gradle.properties`；CI 发布依赖仓库 Secrets：`MAVEN_CENTRAL_USERNAME`、`MAVEN_CENTRAL_PASSWORD`（Central Portal 生成的 User Token）、`SIGNING_KEY` 与 `SIGNING_KEY_PASSWORD`。本地免签名验证可执行 `./gradlew publishToMavenLocal -PVERSION_NAME=0.3.0`。

## 提交

提交信息采用 `<scope>: <summary>` 格式，`<scope>` 取 `library`、`docs`、`example`、`build` 或 `fix`。建议尽量将核心库代码改动与示例及文档更新拆分为独立提交。

## 许可

提交贡献即表示你同意将代码按 [Apache License 2.0](LICENSE) 授权发布。新增源码文件需包含标准版权头（运行 `./gradlew spotlessApply` 会自动补全）。
