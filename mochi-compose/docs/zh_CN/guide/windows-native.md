# Windows 原生版

[指南](../../../README.zh-CN.md#指南)  /  [English](../../guide/windows-native.md)

Windows 原生版用 Kotlin/Native 把 Mochi 和示例目录编译成 `.exe`，不需要 Java 运行时。原生模块不发布到 Maven Central，接口随时可能变更。依赖 Mochi 的应用请使用 [JVM 桌面目标](../components/desktop-window.md)。

## 运行示例

从[最新的 GitHub Release](https://github.com/feice11/mochi-compose/releases/latest) 下载 `mochi-native-windows-x64-<版本>.zip`，解压后打开 `MochiNative.exe`。其余文件要和它留在同一个文件夹。

需要 64 位 Windows 10 或 11。窗口由 OpenGL 绘制，OpenGL 不可用时改用 CPU 绘制。

## 从源码构建

只能在 Windows 上构建。其他系统加载 Gradle 工程时会跳过原生模块。

1. 安装 JDK 21、Python 3.11 或更高版本，以及 Android NDK。SDK 不在默认目录时设置 `ANDROID_HOME`。
2. 留出至少 10 GB 磁盘空间。
3. 在仓库根目录运行打包任务。

```powershell
./gradlew :example-native:packageNativeZip
```

安装包生成在 `example-native/build/distributions/`。

首次构建会下载 Skia、Skiko 和 Compose Multiplatform 的源码，以及微软 C 运行库和 Windows SDK。运行构建即表示接受微软对这些文件的许可条款。开源部分的版本和 SHA-256 校验值固定在 `native-win/scripts/`，微软的文件取自当前的 Visual Studio 正式版。

完整优化的链接在 12 线程笔记本上约需 16 分钟。开发时加 `-Pmochi.native.fast` 可缩短到约 7 分钟，但产物运行较慢，不要用于分发。

## 源码结构

| 路径 | 内容 |
| --- | --- |
| `native-win/skiko` | 构建 Skia 桥接 DLL 和 Kotlin 绑定 |
| `native-win/compose-*` | Compose 各模块：构建时同步的上游源码，加上 Windows 实现 |
| `native-win/compose-ui/.../nativewin` | 窗口、输入、输入法、渲染与内存管理 |
| `native-win/mochi-compose` | 编译 Mochi 公共源码，补上 Windows 实现 |
| `example-native` | 入口与自检，页面取自 `example` 和 `example-desktop` |

公共页面和组件在原模块里修改。`build/` 下的文件每次同步都会重新生成。

## 鼠标和滚轮

横向内容和分页（`LazyRow`、`HorizontalPager`、`horizontalScroll`、`MochiCarousel`）可以这样滚动，不需要写额外代码：

- 按住左键左右拖动，松手后会继续滑一段或停到整页。
- 触控板左右滑，或拨动鼠标的横向滚轮。
- 按住 `Shift` 转普通滚轮。
- 指针下面没有能上下滚的内容时，直接转普通滚轮。

分页内容滚一格翻一页。输入框里拖动仍然是选字。

## 自检

给 `MochiNative.exe` 传入下面的参数，程序会打开窗口、打印结果后退出。

| 参数 | 检查内容 |
| --- | --- |
| `--verify-window=<目录>` | 键盘、改变窗口大小与 DPI |
| `--verify-frame=<目录>` | 标题栏按钮、最大化与还原 |
| `--verify-ime=<目录>` | 输入法组字与上屏 |
| `--verify-pointer` | 改变窗口大小后的点击位置，运行时不要动鼠标 |
| `--verify-scroll=<目录>` | 每帧耗时与漏帧 |
| `--verify-motion=<目录>` | 移动和缩放时的文字、共享元素转场耗时、横向拖动和滚轮；运行时把鼠标留在窗口里不要动 |
| `--verify-pages=<目录>` | 打开每个页面并保存截图 |

## 已知限制

- 读屏软件还读不到窗口内容。
- `mochi-material3` 只包含 `M3Switch`、`M3Checkbox` 和 `M3TriStateCheckbox`，其余部分用来搭配 Google 的 Material 3 库，那个库没有 Windows 原生版。
- 某个效果第一次出现时，显卡驱动编译着色器可能造成几十毫秒停顿。编译结果存在 `%LOCALAPPDATA%\<程序名>\ShaderCache`，下次启动直接使用；这个文件夹可以随时删除。
