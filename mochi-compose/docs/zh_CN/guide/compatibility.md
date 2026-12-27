# Android 版本支持

[指南](../../../README.zh-CN.md#指南)  /  [English](../../guide/compatibility.md)

`mochi-compose` 有两个渲染目标。AndroidX 目标使用 `minSdk = 23` 和 `compileSdk = 36`。desktop JVM 目标使用 Skiko，处于 Alpha 阶段，接口和行为可能在任何版本中变更。下表的 Android 版本限制不适用于 desktop 目标。

## 版本能力总览

| AndroidX 所在系统 | 可用能力 | 回退方式 |
|---|---|---|
| Android 14+（API 34+） | 系统预测性返回进度和 `GESTURE_THRESHOLD_ACTIVATE` 触感 | 旧系统使用应用内手势与较早的反馈常量 |
| Android 13+（API 33+） | 默认使用 AGSL `RuntimeShader`，模糊使用 `RenderEffect`。 | 强制对照时若 GLSL 不可用，仍使用 AGSL。 |
| Android 12–12L（API 31–32） | 玻璃默认使用系统模糊，可开启 GLSL 折射。系统模糊、Monet 壁纸取色和物理屏幕圆角可独立使用。 | 无 GLSL 时，玻璃使用 `RenderEffect` 模糊加面色矩阵，融球分开绘制。 |
| Android 10–11（API 29–30） | 玻璃默认使用 GLSL 毛玻璃，可开启折射。支持 OpenGL ES 3 时还提供背景、内容、渐进和滚动边缘模糊。API 29 起支持线性 sRGB 渐变和系统栏对比度控制。API 30 起支持 `HapticFeedbackConstants.CONFIRM`。 | 无 GLSL 时，玻璃使用 `fallbackColor`，`MochiVibrant` 仅应用色矩阵，过渡保留缩放、位移与透明度。 |
| Android 9（API 28） | 支持 OpenGL ES 3 时用 GLSL 绘制融球、圆角阴影与强度滑块流光。系统支持 `Paint.setShadowLayer` 和面板导航栏透明分隔线。 | GLSL 无法采集硬件图层，玻璃使用纯色，菜单内容不做透镜位移，不执行图层模糊。 |
| Android 6.0–8.1（API 23–27） | GLSL 效果同 API 28。API 26+ 支持主题截图所用的 `PixelCopy`、广色域窗口和 `MochiDate`、`MochiTime` 的 `java.time` 互转。 | 玻璃用纯色，任意路径阴影绘制四圈渐淡的环。API 26 以下直接切换主题。日期和时间类型可独立于 `java.time` 使用。 |

API 31 以下，Monet 使用 `ThemeController.keyColor`，导航与面板使用内置圆角（`28dp` / `32dp` / `24dp`）。

## 按子系统划分的降级细节

### 材质、着色器与模糊（`MochiGlass`、`MochiScrollEdge`、`MochiGraphics`）

AndroidX 沿用 `setContent`，输入和无障碍语义仍由原有的 Compose 宿主管理。GLSL 渲染使用 Android 的 OpenGL ES 3 接口，不额外打包 Skia 运行时。AndroidX 和 Skiko 共用着色器源码，生成 GLSL 时转换向量类型、片元入口和子图层取样语法。Skiko 使用 `RuntimeEffect` 和 `ImageFilter.makeRuntimeShader`。

- `MochiGraphics.glslEnabled` 默认为 `true`。设为 `false` 可全局关闭 GLSL，系统支持的原生模糊与 AGSL 仍然可用。
- `MochiGraphics.forceGlsl` 默认为 `false`。在 API 33+ 上开启后可对照 GLSL 和 AGSL，前提是 `glslEnabled` 已开启且设备支持 OpenGL ES 3。示例开关位于「主题 → 材质 → 强制使用 GLSL」。API 31–32 仅通过代码设置 `MochiGraphics.forceGlsl = true` 或传入调试参数 `--ez glsl true` 来对照 API 29–30 的 GLSL 毛玻璃。开关均不影响 Skiko。
- `MochiGraphics.legacyFullLiquidGlass` 默认为 `false`，只影响 API 29–32。有背景源且选择 `High` 或 `Extra` 时，默认将标准与厚实玻璃画成毛玻璃。背景宽高各取约 1/4，保留染色和边缘高光。API 31–32 使用系统 `RenderEffect`，API 29–30 使用两遍 GLSL 模糊。默认模式跟随主题深浅，不对窗口做亮度取样，不做折射、玻璃间的光滑连接或菜单透镜位移。融球、阴影与主题揭开仍可用 GLSL。长列表和频繁滚动的页面建议保留默认值。
- 需要折射和玻璃融合时，设置 `MochiGraphics.legacyFullLiquidGlass = true`。需要 OpenGL ES 3 和 `glslEnabled`。示例开关位于「主题 → 材质 → 低版本完整液态玻璃」。调试应用每个进程首次启用时在 Logcat 的 `MochiGL` 下警告一次。背景变化时需要逐帧采集，建议在目标真机上测量帧耗时。显式的 `Frosted` 样式始终不折射。`Mid` 档或无背景源时使用纯色。
- `Modifier.mochiBlur`、`mochiScrollEdgeBlur`（`Frosted` 和 `GradientBlur`）与 `mochiProgressiveBlur` 在 Skiko 上使用 Skia 滤镜，在 AndroidX API 31+ 使用 `RenderEffect`，在 API 29–30 上使用 GLSL 分轴模糊。`MochiGraphics.blur` 为 `false` 时，顶栏使用 `SolidFade`，模糊修饰符原样绘制内容。API 29–30 请用 `Modifier.mochiBlurReveal`。`GraphicsLayerScope` 重载只能设置图层属性，无法为 GLSL 采集像素。
- 两端的 `MochiGraphicsLevel.Mid` 都关闭 `MochiGraphics.shaders` 和主题揭开羽化，保留平台支持的模糊与阴影。默认档位为 `High`。`Extra` 将 `blurScale` 设为 `1.5f`，仅 AndroidX 请求提高屏幕刷新率。`MenuLens` 位移和 `MochiIntensitySlider` 流光场直接检查平台是否支持运行时着色器。
- `MochiThemeRevealHost` 在 Skiko 上截取自身录制的 `GraphicsLayer`，在 AndroidX API 26+ 通过 `PixelCopy` 截取窗口区域。自适应玻璃在 Skiko 上从 Compose 背景源取色，在 AndroidX 上从窗口取色。

API 29+ 的 GLSL 路径通过 `RenderNode`、`HardwareRenderer` 和 `SurfaceTexture` 采集已录制的背景。硬件画布的小图层可先写入 GLES 像素缓冲。只有 GPU 栅栏已就绪时才映射并复制像素，否则把当前帧画到 EGL 窗口，通过 `ImageReader` 将 `HardwareBuffer` 包装成位图。连续三次未就绪后，该上下文直接用硬件窗口。低版本默认 GLSL 毛玻璃使用统一的 22 dp 模糊参数，同一背景的各块玻璃可共享当帧模糊结果。GLSL 玻璃收尾时每 dp 最多绘制 1.5 个像素，文字和图标仍用窗口分辨率。提交背景和等待缓冲可用仍有开销。离屏采集要排除实时 `WebView` 内容，尤其是在 Vulkan 设备上。API 28 及以下跳过背景取样。

在 Android 9（API 28）x86 模拟器上，`GlCaptureTest` 用软件画布回放纯色图层时能读到当前帧。换成含 `Bitmap.Config.HARDWARE` 位图的图层后，画布抛出 `IllegalArgumentException`。降低采集分辨率无法改变位图类型。在 Android 10（API 29）上，硬件采集能读到同一张位图的预期颜色。

### 渐进图片

`MochiProgressiveImage` 更新缩略图或原图时最多保留两层画面。新图从透明开始，中途反向切换时沿用当前进度。开启减弱动态效果时直接显示目标图。传入 `revealOverride` 后由调用方控制显影进度。

### 在示例中对照渲染路径

构建 `:example:assembleDebug` 并安装调试 APK。以下命令依次用自动选择、开启完整玻璃、强制 GLSL 和关闭 GLSL 打开同一玻璃场景。将 `glass` 改为 `blur`、`ball`、`dropdown` 或 `reveal` 可查看其他场景。`ReferenceActivity` 的启动参数仅用于这个调试入口。

```bash
adb shell am start -W -n ui.feice.mochi.demo/.ReferenceActivity --es start glass
adb shell am start -W -n ui.feice.mochi.demo/.ReferenceActivity --es start glass --ez fullGlass true
adb shell am start -W -n ui.feice.mochi.demo/.ReferenceActivity --es start glass --ez glsl true
adb shell am start -W -n ui.feice.mochi.demo/.ReferenceActivity --es start glass --ez enableGl false
```

### 阴影与广色域（`MochiShadows`）

- 圆角矩形与胶囊使用解析高斯阴影着色器，叠加 `±0.5/255` 抖动减少色带。Skiko 使用 SkSL，AndroidX 使用 AGSL 或 GLSL。
- Skiko 对任意路径使用 `MaskFilter.makeBlur`。在 AndroidX 上，任意路径和缺少着色器的圆角矩形按以下规则绘制。
  - API 28+ 使用硬件加速 `Paint.setShadowLayer` 绘制双层环境影与接触影。
  - API 23–27 在外接矩形周围绘制四层渐淡的胶囊环。
- Skiko 的窗口色彩模式由宿主管理。AndroidX API 26+ 的设置见[广色域](theme.md#广色域)。

### 屏幕圆角、返回手势与触觉反馈（`MochiScreenCorners`、`MochiHaptics`）

- AndroidX 在 API 31+ 通过 `WindowInsets.getRoundedCorner` 读取物理圆角。较低版本和 Skiko 返回 `MochiScreenCorners.None`，页面转场和面板使用内置圆角。Skiko 接收宿主的 Compose 返回事件，跟手预览需要宿主提供手势进度。
- `MochiHaptics` 在 AndroidX 上调用 `View.performHapticFeedback`，在 Skiko 上使用 `LocalHapticFeedback`。实际反馈取决于宿主和设备。

## API 静态检查

修改 AndroidX 平台调用后，检查 `minSdk = 23` 下的 `NewApi` 报告。在 `androidMain` 中通过 `SDK_INT` 判断与 `@RequiresApi` 隔离高版本 Android API。

```bash
./gradlew :mochi-compose:lintDebug
```
