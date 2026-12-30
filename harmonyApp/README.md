# HarmonyOS (ovCompose) 接入说明

本分支已将全部核心页面与交互迁入跨平台 `:shared` 模块（Compose Multiplatform + 腾讯 `ovCompose`）：

- **Kotlin**: `2.0.21-KBA-010`
- **Compose Multiplatform**: `1.6.1-KBA-007`
- **Kotlinx Coroutines**: `1.8.0-KBA-002`
- **共享 UI 入口**: `shared/src/ohosArm64Main/kotlin/cn/nwpu/campus/shared/OhosMain.kt` (`@CName("MainArkUIViewController")`)

## 编译鸿蒙原生共享库 (`libkn.so`)

在配置了 HarmonyOS SDK（DevEco Studio / OHOS NDK）的机器上运行：

```bash
# Debug
./gradlew :shared:publishDebugBinariesToHarmonyApp

# Release
./gradlew :shared:publishReleaseBinariesToHarmonyApp
```

产物将自动输出到：
- `harmonyApp/entry/libs/arm64-v8a/libkn.so`
- `harmonyApp/entry/src/main/cpp/include/libkn_api.h`

## 在 DevEco Studio 中挂载

1. 使用 DevEco Studio 新建或引入 `ovcompose-sample` 的 `harmonyApp` ArkTS/C++ 壳工程，放入本目录。
2. 在 `entry/src/main/cpp/napi_init.cpp` 中引入 `libkn_api.h` 并导出 `MainArkUIViewController(env)`。
3. 在 ArkTS 页面中使用 `ovcompose` 的 `Compose` 组件承载该 `ArkUIViewController`，并将统一认证 WebView、Preferences 持久化与实况窗通知接入 `OhosCampusBridge`。
