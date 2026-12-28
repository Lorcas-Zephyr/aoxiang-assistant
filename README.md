# 翱翔助手 UNI

翱翔助手 UNI 是面向西北工业大学学生的跨平台校园助手。一个应用即可查看课表、考试、成绩和校园服务，也可以记录手动日程和待办清单。项目以 [安卓翱翔助手 2.6.0](https://github.com/Lorcas-Zephyr/aoxiang-assistant/tree/08e52fb) 为参考，采用 uni-app、Vue 3 和 TypeScript 实现。

## 平台支持

| 平台 | 当前可用范围 |
| --- | --- |
| HarmonyOS NEXT | 登录学校门户后可同步课表、考试和成绩，查询空闲教室、宿舍电量、校园网费、校车班次及已有预约。也支持本地课表、日程与清单。 |
| H5 | 可管理课表、导入和导出 JSON、记录日程与清单。加 `?demo=1` 可查看成绩、余额和校车示例。 |
| Android | 支持本地课表、日程和清单，以及教务课表、考试、成绩、宿舍电量、校园网费与校车查询。提供教务统一账号登录、本机加密保存和会话复用。已在 MuMu 验证真实账号登录及冷启动后同步课表。 |
| iOS | 共用页面、本地数据逻辑与教务课表、考试同步入口。安装包和真机验收待交付。 |

首页汇总当天课程、考试与校园数据。课表支持周视图、全部课程和月历，成绩页提供 GPA、加权成绩与学期筛选。校车页可按方向查看班次和余位，以及查询已有预约。

## 下载

- [Android v3.0.4 正式版 APK](https://github.com/Lorcas-Zephyr/aoxiang-assistant/releases/download/v3.0.4/aoxiang-assistant-v3.0.4.apk) 使用 `cn.nwpu.campus` 和原正式版签名，可覆盖安装翱翔助手 v3.0.3。本仓库的 Android v1.0.1 内测版使用另一包名，两者可并存。
- HarmonyOS NEXT v3.0.4（1000034）未签名 HAP 可从 [GitHub](https://github.com/valuelesser/aoxiangAssistant-UNI/releases/tag/v3.0.4-harmony.1000034) 或 [AtomGit](https://atomgit.com/valuelesser/aoxiangAssistant-UNI/releases) 下载。真机安装前需使用自己的调试证书及包含目标设备的调试 Profile 签名。 [华为真机签名说明](https://developer.huawei.com/consumer/cn/doc/app/agc-help-debug-overview-0000001955332054/)

## 本地开发

安装 Node.js 后，在仓库根目录运行以下命令。

```sh
npm ci
npm run dev:h5
```

运行 `npm test` 和 `npm run type-check` 检查业务逻辑与类型，运行 `npm run build:h5` 将 H5 产物输出到 `dist/build/h5`。

Android 正式版和鸿蒙版共用 [uniapp 工程](uniapp/README.md) 的页面，支持学期切换和只读课程列表。H5 和原 Android 内测版使用 `src/`，原鸿蒙适配代码保留在 `native/harmony/`。产品目标见 [RPD](RPD.md)，历史实现与验收记录见 [SPEC](SPEC.md)。

## Android 本地打包

安装 JDK 17、Node.js 20+ 和 Android SDK 35，设置 `ANDROID_HOME` 或在 `local.properties` 中配置 `sdk.dir`。在仓库根目录运行以下命令。

```sh
npm ci --prefix uniapp
npm test --prefix uniapp
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

`app/` 宿主会自动构建并内嵌 `uniapp/` 的前端资源。使用 `:app:assembleRelease` 前，需在本机 `keystore.properties` 配置 `storeFile`、`storePassword`、`keyAlias` 和 `keyPassword`。签名文件和密码请保留在本机。原内测版的构建方法见 [native/android](native/android/README.md)。

## 鸿蒙本地打包

安装 DevEco CLI 和 HarmonyOS API 24 SDK 后，在仓库根目录用 PowerShell 7 运行以下命令。

```powershell
npm ci --prefix uniapp
npm test --prefix uniapp
./scripts/build-harmony-preview.ps1 -BuildMode release
```

脚本在 `dist/` 下生成 DevEco 工程和未签名 HAP，包名为 `com.valuelesser.aoxiangassistant.uniapp`。重复构建时可用 `-NativeProject` 和 `-NativeVersion` 指定新的输出与版本号。覆盖安装需使用与设备上旧包相同的签名。
