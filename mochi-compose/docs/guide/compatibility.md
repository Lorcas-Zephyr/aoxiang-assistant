# Android version support

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/compatibility.md)

`mochi-compose` has two rendering targets. The AndroidX target uses `minSdk = 23` and `compileSdk = 36`. The desktop JVM target uses Skiko and is in Alpha, so its API and behavior may change in any release. The Android API thresholds below do not apply to it.

## Platform capability matrix

| AndroidX on Android | Available capabilities | Fallback |
|---|---|---|
| Android 14+ (API 34+) | System predictive back progress and `GESTURE_THRESHOLD_ACTIVATE` | Earlier versions use in-app gestures and older feedback constants |
| Android 13+ (API 33+) | AGSL `RuntimeShader` by default. Blur uses `RenderEffect`. | If the optional GLSL comparison is unavailable, AGSL remains active. |
| Android 12–12L (API 31–32) | System blur for glass by default. Optional GLSL refraction. System blur, Monet wallpaper colors and physical screen corners are available independently. | Without GLSL, glass uses `RenderEffect` blur and a face color matrix. Metaballs draw separately. |
| Android 10–11 (API 29–30) | Frosted glass by default, with optional refraction. GLSL with OpenGL ES 3 supports backdrop, content, progressive and scroll-edge blur. API 29 adds linear sRGB gradients and system bar contrast control. API 30 adds `HapticFeedbackConstants.CONFIRM`. | Without GLSL, glass uses `fallbackColor`, `MochiVibrant` applies only its matrix and transitions retain scale, movement and opacity. |
| Android 9 (API 28) | With OpenGL ES 3, GLSL draws metaballs, rounded shadows and the intensity field. The system supports `Paint.setShadowLayer` and transparent sheet navigation bar dividers. | No hardware layer capture for GLSL. Glass uses solid fills, menu content skips lens displacement and no layer blur is applied. |
| Android 6.0–8.1 (API 23–27) | Same GLSL effects as API 28. API 26+ adds `PixelCopy` for theme snapshots, wide-gamut windows and `java.time` conversions for `MochiDate` and `MochiTime`. | Glass uses solid fills. Arbitrary path shadows use four fading rings. Below API 26 theme changes apply immediately. The date and time types also work without `java.time`. |

Below API 31, Monet uses `ThemeController.keyColor` and navigation and sheets use built-in corner radii (`28dp` / `32dp` / `24dp`).

## Subsystem fallback details

### Materials, shaders, and blur (`MochiGlass`, `MochiScrollEdge`, `MochiGraphics`)

AndroidX keeps `setContent`, input and accessibility on the same Compose host. The GLSL renderer uses Android’s OpenGL ES 3 APIs and adds no Skia runtime. The AndroidX and Skiko targets share shader source. The GLSL generator converts vector types, the fragment entry point and child sampling. Skiko uses `RuntimeEffect` and `ImageFilter.makeRuntimeShader`.

- `MochiGraphics.glslEnabled` defaults to `true`. Set it to `false` to disable GLSL globally. System blur and AGSL remain available where supported.
- `MochiGraphics.forceGlsl` defaults to `false`. On API 33+, enable it to compare GLSL with AGSL. It requires `glslEnabled` and OpenGL ES 3. In the example, open Theme → Materials → Force GLSL. On API 31–32, compare the default frost with API 29–30 GLSL blur by setting `MochiGraphics.forceGlsl = true` in code or passing `--ez glsl true` to the debug activity. These flags leave Skiko unchanged.
- `MochiGraphics.legacyFullLiquidGlass` defaults to `false` and only affects API 29–32. With a backdrop at `High` or `Extra`, regular and thick glass use a frosted surface. Each backdrop dimension is about one quarter of its original size. API 31–32 uses system `RenderEffect`, and API 29–30 uses two GLSL blur passes. Tint and rim highlights remain. The default follows the theme without sampling window brightness, refraction, smooth joins or menu lens displacement. Metaballs, shadows and theme reveals can still use GLSL. Keep this default for long lists and frequent scrolling.
- For refraction and smooth joins, set `MochiGraphics.legacyFullLiquidGlass = true`. This requires OpenGL ES 3 and `glslEnabled`. In the example, open Theme → Materials → Full liquid glass on older Android. Debuggable apps log one `MochiGL` warning per process on activation. A changing backdrop requires capture on each frame. Measure frame times on your target devices. Explicit `Frosted` glass stays frosted. At `Mid` or without a backdrop, glass uses a solid fill.
- `Modifier.mochiBlur`, `mochiScrollEdgeBlur` (`Frosted` and `GradientBlur`) and `mochiProgressiveBlur` use Skia filters on Skiko, `RenderEffect` on AndroidX API 31+ and separable GLSL blur on API 29–30. If `MochiGraphics.blur` is false, top bars use `SolidFade` and blur modifiers draw the unblurred content. On API 29–30 use `Modifier.mochiBlurReveal`. The `GraphicsLayerScope` overload can only set layer properties and cannot capture pixels for GLSL.
- On both targets, `MochiGraphicsLevel.Mid` turns off `MochiGraphics.shaders` and reveal feathering while retaining supported blur and shadows. `High` is the default. `Extra` sets `blurScale` to `1.5f`. Only AndroidX requests a higher display refresh rate. The `MenuLens` displacement and `MochiIntensitySlider` field check runtime shader support directly.
- `MochiThemeRevealHost` captures its recorded `GraphicsLayer` on Skiko and the window region via `PixelCopy` on AndroidX API 26+. Adaptive glass uses the Compose backdrop on Skiko and window samples on AndroidX.

On API 29+, GLSL captures the recorded backdrop through `RenderNode`, `HardwareRenderer` and `SurfaceTexture`. On a hardware canvas, small layers can use a GLES pixel pack buffer. The renderer maps it only if the GPU fence is already signaled. Otherwise it draws the current frame into an EGL window and wraps the `ImageReader` hardware buffer as a bitmap. After three consecutive misses it uses the window directly for that context. The default GLSL frosted path uses a common 22 dp blur setting so surfaces with the same backdrop can share one blurred frame. The GLSL glass pass renders at up to 1.5 pixels per dp. Text and icons stay at window resolution. Submitting the backdrop and waiting for available buffers still cost time. Exclude live `WebView` content from offscreen capture, particularly on Vulkan devices. API 28 and below skip backdrop sampling.

On an Android 9 (API 28) x86 emulator, `GlCaptureTest` read the current frame from a solid-color layer using a software canvas. Replaying a layer containing a `Bitmap.Config.HARDWARE` bitmap threw `IllegalArgumentException`. Reducing capture resolution does not change the bitmap type. On Android 10 (API 29), hardware capture returned the expected color for the same bitmap.

### Progressive images

`MochiProgressiveImage` keeps up to two displayed layers while changing the thumbnail or full image. A new foreground starts at zero opacity. Reversing a transition resumes from its current progress. Reduced motion shows the target directly. A supplied `revealOverride` controls the reveal progress.

### Compare the example renderers

Build `:example:assembleDebug` and install the debug APK. These commands open the same glass scene with automatic selection, full glass, forced GLSL and GLSL disabled. Change `glass` to `blur`, `ball`, `dropdown` or `reveal` for the other scenes. The `ReferenceActivity` extras apply only to this debug entry point.

```bash
adb shell am start -W -n ui.feice.mochi.demo/.ReferenceActivity --es start glass
adb shell am start -W -n ui.feice.mochi.demo/.ReferenceActivity --es start glass --ez fullGlass true
adb shell am start -W -n ui.feice.mochi.demo/.ReferenceActivity --es start glass --ez glsl true
adb shell am start -W -n ui.feice.mochi.demo/.ReferenceActivity --es start glass --ez enableGl false
```

### Shadows and wide color gamut (`MochiShadows`)

- Rounded rectangles and capsules use an analytic Gaussian shadow shader on Skiko (SkSL) and AndroidX (AGSL or GLSL), with `±0.5/255` dithering to reduce banding.
- On Skiko, arbitrary paths use `MaskFilter.makeBlur`. AndroidX uses the same fallback for arbitrary paths and for rounded rectangles without shader support.
  - API 28+ uses hardware-accelerated `Paint.setShadowLayer` for ambient and contact layers.
  - API 23–27 draws four fading capsule rings around the shape bounds.
- On Skiko, the host manages window color mode. For AndroidX API 26+, see [wide color gamut](theme.md#wide-color-gamut).

### Screen corners, back gestures, and haptics (`MochiScreenCorners`, `MochiHaptics`)

- AndroidX reads physical corners with `WindowInsets.getRoundedCorner` on API 31+. Earlier versions and Skiko return `MochiScreenCorners.None`, so page transitions and sheets use built-in radii. Skiko uses the host’s Compose back events. Interactive previews require progress events from the host.
- `MochiHaptics` calls `View.performHapticFeedback` on AndroidX and `LocalHapticFeedback` on Skiko. Feedback depends on the host and device.

## Static API verification

After changing AndroidX platform calls, check the `NewApi` report for `minSdk = 23`. Guard newer Android APIs in `androidMain` with `SDK_INT` checks and `@RequiresApi`.

```bash
./gradlew :mochi-compose:lintDebug
```
