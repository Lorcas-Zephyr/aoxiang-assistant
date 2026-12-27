# 网页版

[指南](../../../README.zh-CN.md#指南)  /  [English](../../guide/web.md)

网页版把 Mochi 和示例目录编译成 WebAssembly，打开网址就能试用每个组件，不用安装。它目前处于 Alpha 阶段，只用来展示和体验，网页模块不发布到 Maven Central。

**在线试用：[feice11.github.io/mochi-compose](https://feice11.github.io/mochi-compose/)**

## 打开指定页面

在网址后面加参数，可以直接打开某一页，适合分享给别人或嵌进文档。

| 参数 | 作用 | 例子 |
| --- | --- | --- |
| `page` | 打开哪一页，写页面的路由 | `?page=slider` |
| `lang` | 界面语言，可选 `zh`、`en`、`es` | `?page=slider&lang=en` |

嵌进别的网页时用 `iframe`：

```html
<iframe src="https://feice11.github.io/mochi-compose/?page=slider" width="390" height="720" title="Mochi 滑块"></iframe>
```

## 浏览器要求

| 浏览器 | 最低版本 |
| --- | --- |
| Chrome、Edge | 119 |
| Firefox | 120 |
| Safari（iPhone 和 Mac） | 18.2 |

首次打开要下载约 10 MB，之后由浏览器缓存。

## 从源码构建

需要 JDK 21。网页模块默认不参与构建，加上 `-Pmochi.web` 才启用。

```bash
./gradlew -Pmochi.web :example-web:wasmJsBrowserDistribution
```

成品在 `example-web/build/dist/wasmJs/productionExecutable/`，上传到任意静态网站即可。直接双击 `index.html` 打不开，本地查看时先启动一个网页服务：

```bash
python -m http.server 8000 --directory example-web/build/dist/wasmJs/productionExecutable
```

### 让文字移动时不抖

官方的 Skia 运行库会把小字对齐到整数像素，页面转场时文字看起来会抖。先编译一份修正过的运行库，再构建网站，就会自动用上。需要 Linux 或 macOS、Emscripten 4.0.7，约 5 分钟：

```bash
python3 web/scripts/build_skiko_web.py
```

GitHub 上的 Web 工作流已经包含这一步，`main` 有相关改动时会自动更新在线网址。跳过它也能构建，只是文字会抖。

## 源码结构

| 路径 | 内容 |
| --- | --- |
| `web/mochi-compose` | 编译 Mochi 公共源码，补上浏览器部分 |
| `web/scripts` | 编译修正过的 Skia 运行库 |
| `example-web` | 网页入口，页面取自 `example` |

公共页面和组件在原模块里修改。

## 已知限制

- 网页画布读不到系统字体，示例自带的字体收录了简体中文常用字。生僻字、阿拉伯文和表情符号可能显示成空白。
- 某个效果第一次出现时，浏览器编译着色器可能造成短暂停顿。
- Nothing 外观的点阵文字用开源字体 Doto，字形和安卓版略有不同。
- 没有内置浏览器和网页预览，链接在新标签页打开。
