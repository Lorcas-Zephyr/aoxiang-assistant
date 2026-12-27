<p align="center">
  <img src="docs/assets/mochi-cover.svg" width="100%" alt="Mochi Compose">
</p>

<p align="center">面向 Jetpack Compose 的 Android 组件库</p>

<p align="center">
  <a href="README.md">English</a> &nbsp; <a href="https://feice11.github.io/mochi-compose/">在线试用</a> &nbsp; <a href="https://mosky.cc/mochi/">文档站</a> &nbsp; <a href="#安装">安装</a> &nbsp; <a href="#组件">组件</a> &nbsp; <a href="#指南">指南</a> &nbsp; <a href="https://github.com/feice11/mochi-compose/releases/latest">示例 APK</a> &nbsp; <a href="https://t.me/mochicompose">Telegram</a>
</p>

<p align="center">
  <a href="https://afdian.com/a/feice"><img src="docs/assets/sponsor-zh.svg" alt="在爱发电赞助 Mochi" height="68"></a>
</p>

Mochi 支持 Android 壁纸动态取色和 Material 3 Expressive 形状，提供 iOS 风格的分组列表、折叠大标题和从按钮展开的菜单。核心模块不依赖 `material3`。

Mochi 以 Jetpack Compose（AndroidX）为主要目标。Compose Multiplatform 的 desktop 目标处于 Alpha 阶段，接口和行为可能在任何版本中变更。Maven Central 产物包含 desktop 变体。

**先看看效果。** [在浏览器里试用](https://feice11.github.io/mochi-compose/)每个组件，不用安装。想看触感和真机流畅度，下载[示例 APK](https://github.com/feice11/mochi-compose/releases/latest) 装到手机上。Windows 版也在同一个页面下载。

| 你想做什么 | 从这里开始 |
|---|---|
| 第一次使用 | [快速开始](docs/zh_CN/guide/getting-started.md)，照着做一个小应用 |
| 找某个组件怎么用 | [组件目录](#组件) |
| 在 Material 3 项目里逐页替换 | [Material 3 接入](docs/zh_CN/guide/material3.md) |
| 升级前确认影响 | [API 稳定性](docs/zh_CN/guide/api-stability.md)与[更新日志](CHANGELOG.md) |

## 安装

在 `settings.gradle.kts` 的 `repositories` 里启用 `mavenCentral()`，然后在应用模块的 `build.gradle.kts` 里添加：

```kotlin
dependencies {
    implementation("io.github.feice11:mochi-compose:0.7.1")
}
```

需要 `minSdk` 23 或更高、`compileSdk` 36、Kotlin 2.3。下面的模块按需添加，版本号与核心保持一致。

| 模块 | 用途 |
|---|---|
| `io.github.feice11:mochi-icons` | Lucide 图标 |
| `io.github.feice11:mochi-ios` | iOS 外观 |
| `io.github.feice11:mochi-nothing` | Nothing 外观 |
| `io.github.feice11:mochi-material3` | 沿用现有 Material 3 主题，逐页迁移 |
| `io.github.feice11:mochi-navigation3` | 用 Mochi 的转场显示 Navigation 3 的返回栈 |
| `io.github.feice11:mochi-nav-typed` | 给 `MochiNavHost` 的路由加上类型，页面栈自动保存 |
| `io.github.feice11:mochi-markdown` | 按主题显示 Markdown，用于更新日志、协议和 README |

## 用法

把组件放进 `MochiTheme` 就能显示。下面是一个带开关的设置项：

```kotlin
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        mochiEnableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            MochiTheme { PlaybackScreen() }
        }
    }
}
```

<!-- snippet: playback -->
```kotlin
@Composable
fun PlaybackScreen() {
    var autoplay by rememberSaveable { mutableStateOf(false) }

    MochiLargeTitleScaffold(title = "播放") {
        MochiListSection {
            MochiListRow(
                title = "自动播放下一集",
                trailing = { MochiSwitch(checked = autoplay, onCheckedChange = { autoplay = it }) },
            )
        }
    }
}
```

页面跳转、对话框、提示条和换颜色，见[快速开始](docs/zh_CN/guide/getting-started.md)。新项目也可以直接复制[应用骨架](https://github.com/feice11/mochi-compose/blob/v0.7.1/example/src/main/java/ui/feice/mochi/starter/MochiAppStarter.kt)。

## 组件

| 分类 | 文档 |
|---|---|
| 导航 | [标题与搜索](docs/zh_CN/components/navbar.md)、[标签栏](docs/zh_CN/components/tabbar.md)、[页内标签](docs/zh_CN/components/tab-row.md)、[侧边栏](docs/zh_CN/components/sidebar.md)、[常驻侧栏](docs/zh_CN/components/navigation-rail.md)、[桌面窗口](docs/zh_CN/components/desktop-window.md)、[列表与详情](docs/zh_CN/components/list-detail.md)、[分步引导](docs/zh_CN/components/guide-host.md)、[工具栏](docs/zh_CN/components/toolbar.md) |
| 列表 | [分组、编辑与索引](docs/zh_CN/components/list.md)、[加载更多](docs/zh_CN/components/load-more.md)、[可编辑网格](docs/zh_CN/components/editable-grid.md)、[刷新与进度](docs/zh_CN/components/refresh.md)、[任务进度卡](docs/zh_CN/components/task-progress-card.md)、[跑马灯](docs/zh_CN/components/marquee-text.md)、[滚动效果](docs/zh_CN/components/scroll-effects.md) |
| 操作 | [按钮与按钮组](docs/zh_CN/components/button.md)、[加载按钮](docs/zh_CN/components/loading-button.md)、[选择芯片](docs/zh_CN/components/chip.md)、[分段选择](docs/zh_CN/components/segmented.md)、[开关、复选框与三态选择](docs/zh_CN/components/switch.md)、[单选按钮](docs/zh_CN/components/radio-button.md)、[M3 控件](docs/zh_CN/components/m3-controls.md) |
| 数值 | [横向与竖向滑块](docs/zh_CN/components/slider.md)、[强度调整条](docs/zh_CN/components/intensity-slider.md)、[步进器](docs/zh_CN/components/stepper.md) |
| 输入 | [文本框](docs/zh_CN/components/textfield.md)、[整数输入](docs/zh_CN/components/int-field.md)、[候选输入](docs/zh_CN/components/suggestion-field.md)、[输入坞与附件](docs/zh_CN/components/composer-bar.md)、[聊天气泡](docs/zh_CN/components/message-bubble.md)、[编辑菜单](docs/zh_CN/components/edit-menu.md) |
| 菜单 | [下拉菜单](docs/zh_CN/components/dropdown.md)、[上下文菜单与预览](docs/zh_CN/components/context-menu.md)、[弹出层与轮盘菜单](docs/zh_CN/components/popover.md) |
| 反馈 | [对话框](docs/zh_CN/components/dialog.md)、[提示队列、撤销与横幅](docs/zh_CN/components/toast.md)、[工具提示](docs/zh_CN/components/tooltip.md)、[通知堆叠](docs/zh_CN/components/card-stack.md) |
| 面板 | [底部面板与懒加载列表](docs/zh_CN/components/sheet.md)、[分享](docs/zh_CN/components/share-sheet.md)、[浏览器](docs/zh_CN/components/browser-sheet.md) |
| 选择器 | [滚筒与日期时间](docs/zh_CN/components/picker.md)、[日期范围](docs/zh_CN/components/date-range-field.md)、[日历](docs/zh_CN/components/calendar.md)、[颜色](docs/zh_CN/components/color-picker.md)、[选择卡片](docs/zh_CN/components/select-frame.md) |
| 展示 | [轮播](docs/zh_CN/components/pager.md)、[灯箱与焦点镜头](docs/zh_CN/components/spotlight.md)、[徽标、头像与仪表](docs/zh_CN/components/badge.md)、[日志](docs/zh_CN/components/log-view.md)、[读数](docs/zh_CN/components/stat.md)、[可展开文字](docs/zh_CN/components/expandable-text.md)、[Markdown 富文本](docs/zh_CN/components/markdown.md)、[图表](docs/zh_CN/components/chart.md) |
| 图形 | [图标](docs/zh_CN/components/icons.md)、[符号效果](docs/zh_CN/components/symbol-effects.md)、[隐私遮罩](docs/zh_CN/components/privacy.md)、[形状与变形](docs/zh_CN/components/shapes.md)、[实色容器与分隔线](docs/zh_CN/components/surface.md) |

## 指南

也可以在[文档站](https://mosky.cc/mochi/)上阅读，能搜索，也能切换深浅色。

| 分类 | 文档 |
|---|---|
| 入门 | [快速开始](docs/zh_CN/guide/getting-started.md)、[应用接入规范](docs/zh_CN/guide/application-integration.md)、[在已有 Material 3 应用中接入](docs/zh_CN/guide/material3.md)、[Android 版本支持](docs/zh_CN/guide/compatibility.md) |
| 设计 | [设计理念](docs/zh_CN/guide/philosophy.md)、[设计规范](docs/zh_CN/guide/design-principles.md)、[按内容排版](docs/zh_CN/guide/layout-patterns.md)、[宽屏与横屏](docs/zh_CN/guide/wide-screens.md)、[草稿模式](docs/zh_CN/guide/draft-mode.md) |
| 外观 | [主题与材质](docs/zh_CN/guide/theme.md)、[iOS 外观](docs/zh_CN/guide/ios-theme.md)、[Nothing 外观](docs/zh_CN/guide/nothing-theme.md) |
| 导航 | [转场与预测性返回](docs/zh_CN/guide/navigation.md)、[类型化导航](docs/zh_CN/guide/typed-navigation.md)、[类型化页面、嵌套与 Navigation 3](docs/zh_CN/guide/navigation3.md) |
| 动效 | [弹簧系统](docs/zh_CN/guide/spring-system.md)、[通用效果](docs/zh_CN/guide/effects.md)、[内容变换](docs/zh_CN/guide/content-transitions.md)、[越界回弹](docs/zh_CN/guide/overscroll.md) |
| 自己写组件 | [手写组件](docs/zh_CN/guide/custom-controls.md)、[Lint 检查](docs/zh_CN/guide/lint.md) |
| 维护与贡献 | [API 稳定性](docs/zh_CN/guide/api-stability.md)、[运行示例](docs/zh_CN/guide/running-examples.md)、[新增组件](docs/zh_CN/guide/adding-components.md)、[Windows 原生版](docs/zh_CN/guide/windows-native.md)、[网页版](docs/zh_CN/guide/web.md) |

使用编程助手时，可提供项目索引 [llms.txt](llms.txt)。说「草稿模式」可先用线框稿确认页面重心、跳转与取舍，再开始实现。

## 兼容性

所有组件在 Android 6 及以上都能正常使用。系统越新，玻璃和模糊效果越完整，旧系统会自动换成更简单的外观，不用写判断。完整规则见 [Android 版本支持](docs/zh_CN/guide/compatibility.md)。

| Android 版本（AndroidX） | 玻璃表面 | 配色与过渡 |
|---|---|---|
| 13 及以上 | AGSL 折射与融合 | 壁纸动态取色与系统模糊 |
| 12 至 12L | 系统模糊毛玻璃 | 壁纸动态取色与系统模糊 |
| 10 至 11 | GLSL 模糊毛玻璃 | 种子色生成色板与 GLSL 模糊 |
| 6 至 9 | 实色表面 | 种子色生成色板，透明度与缩放过渡 |

旧系统上怎样开启折射、怎样关闭 GLSL，见[着色器开关](docs/zh_CN/guide/compatibility.md#按子系统划分的降级细节)。

使用 `LocalMochiReduceMotion` 可在局部控制减弱动画。液态玻璃仍处于 Beta 阶段。公开接口的改动规则见 [API 稳定性](docs/zh_CN/guide/api-stability.md)。

## 构建

<p align="center">
  <a href="https://central.sonatype.com/artifact/io.github.feice11/mochi-compose"><img src="https://img.shields.io/maven-central/v/io.github.feice11/mochi-compose?label=Maven%20Central" alt="Maven Central"></a>
  <a href="https://github.com/feice11/mochi-compose/actions/workflows/build.yml"><img src="https://github.com/feice11/mochi-compose/actions/workflows/build.yml/badge.svg" alt="Build"></a>
  <img src="https://img.shields.io/badge/minSdk-23-3DDC84?logo=android&logoColor=white" alt="minSdk 23">
  <img src="https://img.shields.io/badge/Kotlin-2.3-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.3">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache_2.0-blue.svg" alt="License"></a>
</p>

```bash
./gradlew :example:installDebug     # Android 示例
./gradlew :example-desktop:run      # Windows 示例，desktop 目标处于 Alpha 阶段
```

环境要求、打包和热重载见[运行示例](docs/zh_CN/guide/running-examples.md)。修改 Mochi 本身请先读[贡献指南](CONTRIBUTING.zh-CN.md)。

## 社区

欢迎在 Telegram 群 [Mochi Community](https://t.me/mochicompose) 提问、反馈或分享作品。

<details>
<summary>Star 趋势</summary>

<a href="https://star-history.com/#feice11/mochi-compose&Date">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/svg?repos=feice11/mochi-compose&type=Date&theme=dark">
    <img alt="Star 趋势图" src="https://api.star-history.com/svg?repos=feice11/mochi-compose&type=Date" width="600">
  </picture>
</a>

</details>

## 赞助

Mochi 由个人在业余时间维护，可以在 [爱发电](https://afdian.com/a/feice) 赞助。下方赞助者名单每天自动更新。

<a href="https://afdian.com/a/feice"><img src="docs/assets/sponsor-zh.svg" alt="在爱发电赞助 Mochi" height="68"></a>

<!-- sponsors:start -->
<table>
  <tr>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/d1676108cac211f18b7252540025c377/avatar/f6eae4f52d41374ec53ec52086ea0f82_w650_h650_s580.png?imageView2/1/w/120/h/120" width="64" height="64" alt="虚言_Xenith"><br><sub>虚言_Xenith</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/ba19a0909c5311eb8ebb52540025c377/avatar/dfb1d6a1f872b590f06b0a3c81e60c06_w1000_h1000_s858.png?imageView2/1/w/120/h/120" width="64" height="64" alt="hrsthrt74"><br><sub>hrsthrt74</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/5bd4b31acb1111f1a76f5254001e7c00/avatar/8a418c5d7086900eee258a1f2127257b_w1080_h810_s795.jpeg?imageView2/1/w/120/h/120" width="64" height="64" alt="Cremy_2449"><br><sub>Cremy_2449</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/default/avatar/avatar-purple.png?imageView2/1/" width="64" height="64" alt="爱发电用户_19bf3"><br><sub>爱发电用户_19bf3</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/default/avatar/avatar-purple.png?imageView2/1/w/120/h/120" width="64" height="64" alt="蔡徐坤"><br><sub>蔡徐坤</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/fff9d61edead11f186265254001e7c00/avatar/4d7b5a7348bd952dcca05c823b940a5d_w1254_h1254_s1138.png?imageView2/1/w/120/h/120" width="64" height="64" alt="zitong"><br><sub>zitong</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/1196f4a204ce11ec8d8352540025c377/avatar/2f8aa601052af3bffa965295ee9b8e3e_w853_h853_s31.jpg?imageView2/1/w/120/h/120" width="64" height="64" alt="小蜂-MCsmallbee"><br><sub>小蜂-MCsmallbee</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/cf3db9307fd911ef9dad52540025c377/avatar/b466f6da7c8e05cdd04f54186f320d9c_w1254_h1254_s1206.png?imageView2/1/w/120/h/120" width="64" height="64" alt="洛茜不嘻嘻"><br><sub>洛茜不嘻嘻</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/default/avatar/avatar-yellow.png?imageView2/1/w/120/h/120" width="64" height="64" alt="爱发电用户_wtBf"><br><sub>爱发电用户_wtBf</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/1a173b46eb2d11f19e1d52540025c377/avatar/d1e6cd8f2201c2bc4cb5e60d8ddce480_w1064_h1064_s538.jpeg?imageView2/1/w/120/h/120" width="64" height="64" alt="夜里种花白天开"><br><sub>夜里种花白天开</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/user_upload_osl/9a65584b310246ad7657d7b685d36b81_w132_h132_s2.jpeg?imageView2/1/w/120/h/120" width="64" height="64" alt="锅锅头吉吉"><br><sub>锅锅头吉吉</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/default/avatar/avatar-purple.png?imageView2/1/" width="64" height="64" alt="爱发电用户_80836"><br><sub>爱发电用户_80836</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/user_upload_osl/3bc7017a97de308a0d5ea7a9c56aa46a_w100_h100_s3.jpeg?imageView2/1/w/120/h/120" width="64" height="64" alt="袖珍"><br><sub>袖珍</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/2e3eeafaf70e11f1963a52540083324c/avatar/faef6f557f96a32716a5617be17a9ed4_w1424_h1424_s159.jpeg?imageView2/1/w/120/h/120" width="64" height="64" alt="Hyemylover"><br><sub>Hyemylover</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/05de504aaabf11ed814a52540025c377/avatar/139016c0d1f5d70834f4b729c839c522_w600_h600_s572.png?imageView2/1/w/120/h/120" width="64" height="64" alt="墨北MovTery"><br><sub>墨北MovTery</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/4c270a7234dd11ed8ca652540025c377/avatar/bcf95d611ff4ad742a84135404083fda_w4032_h3024_s4799.jpeg?imageView2/1/w/120/h/120" width="64" height="64" alt="te💥at"><br><sub>te💥at</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/default/avatar/avatar-yellow.png?imageView2/1/w/120/h/120" width="64" height="64" alt="lht"><br><sub>lht</sub></td>
  </tr>
</table>
<!-- sponsors:end -->

## 致谢

- [Kyant0/Capsule](https://github.com/Kyant0/Capsule)：G2 连续曲率圆角形状
- [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)：背景图层采集（`io.github.kyant0:backdrop`）
- [Nevodev/Cresto](https://github.com/Nevodev/Cresto)：越界回弹弹簧与阻尼曲线改编
- [liquid.refract.im](https://liquid.refract.im/launch/)：WebGL 液态玻璃着色器与参数配方来源（已获授权移植）
- [miuix](https://github.com/compose-miuix-ui/miuix)：工程与 API 规范参考
- [Lucide](https://lucide.dev)（ISC）：`mochi-icons` 图标集

另外感谢 [Bear](https://github.com/mif9499)、[MovTery](https://github.com/MovTery)、[N.F](https://github.com/aliencodingjava)、[Xenith](https://github.com/xenith198) 和 [yushu789](https://github.com/yushu789)。

## 许可

采用 [Apache License 2.0](LICENSE) 授权。第三方源码与素材声明见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
