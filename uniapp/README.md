# 翱翔助手 · uni-app

此目录为 Android 正式版和 HarmonyOS 共用的 uni-app 工程。Android 正式版由 [原生宿主](../app/) 内嵌 H5 资源，HarmonyOS 使用 `app-harmony` 编译目标和 `ao-campus` UTS 插件。构建步骤见 [仓库说明](../README.md)。

## 本地构建

需要 Node.js 20+、JDK 17 和 Android SDK。HarmonyOS 签名 HAP 需要 HBuilderX/DevEco Studio、HarmonyOS SDK 与发布签名。

```bash
npm ci
npm test
npm run build
npm run build:app
npm run build:harmony
```

Linux glibc 构建使用锁文件中的 DCloud UTS 原生编译器 `gnu/glibc` 标记；保留该标记后使用 `npm ci` 安装，无需额外手工下载二进制。

在本仓库使用 [鸿蒙打包脚本](../scripts/build-harmony-preview.ps1) 构建未签名 HAP。鸿蒙包名沿用 `com.valuelesser.aoxiangassistant.uniapp`。v1.0.1 的课表、考试、事项、成绩和校园服务缓存会在新版首次读取时迁移。手动同步复用原生校园服务窗口和 ArkWeb 会话，可使用原先保存在 HUKS 的教务账号。退出校园账号时会清除该凭据和网页会话。

## 页面与数据

首页、周/月课表、成绩、清单/日程/考试、学期课程管理、校车、设置与备份均由 `src/components/` 和 `src/pages/` 提供。页面采用本地快照首屏；校方结构化接口和页面回退采集代码位于 `src/assets/`，账号密码不进入应用备份或卡片快照。成绩提醒按课程最终分数、绩点和学分比较并合并重复课程；不完整成绩页不会覆盖完整成绩。课表更新保留本地课程、手动日程、个性化节次时间和未能确认完整的数据。

关闭事项后，事项导航、首页待办、日程展示、事项系统提醒与桌面卡片日程随之停用；现有清单和日程数据仍保留，可重新打开。

## 鸿蒙卡片接入

`npm run build:harmony` 生成 uni-app 鸿蒙项目。对 HBuilderX/DevEco 生成的原生工程执行：

```bash
npm run register:harmony -- /绝对路径/原生工程
```

注册器幂等地合并 `CampusFormAbility`、卡片资源与六种桌面卡片配置，保留原有 `EntryAbility`、权限和签名文件。卡片刷新内容来自不含学号、凭据的本地快照。再使用 DevEco Studio 选择设备、配置签名并生成 HAP。

安装或升级后打开应用，登录并同步需要的校园服务，在「设置 → 自动同步」中打开对应开关并选择间隔。应用把刷新计划写入私有目录。卡片扩展在系统回调中用无窗口 ArkWeb 和现有校园会话读取数据，主界面无需运行。仅刷新卡片显示的项目。校园概览使用成绩、课表、电量和网费，今明课表和今日课表仅使用课表，绩点与电量使用成绩和电量。后台只写卡片缓存，应用内数据和变更通知仍由前台同步管理。

按各项上次同步或后台尝试时间计算下次刷新，保留每天 00:01 的跨日回调。根据[华为卡片刷新规则](https://developer.huawei.com/consumer/cn/doc/harmonyOS-guides/form-refresh-and-data-interaction/)，下次刷新最短 5 分钟，每张卡片每天最多 50 次定时刷新，系统可能合并或延迟回调。电量在北京时间 00:00 至 01:00 暂停查询。断网、页面超时、会话过期或返回不完整数据时保留已有结果，认证失效需打开应用重新登录。关闭某项自动同步后不再为它发起后台请求，退出账号清除计划。

## 合并 Android 更新时保留的鸿蒙改动

当前 `uniapp/` 以 Android 上游 `86c7189a` 为导入基线。合并后续 Android 更新时，在本仓库已有源码上逐项合入上游的增量。共享页面发生冲突时，保留下面的 `APP-HARMONY` 分支，再把 Android 的改动接到相应平台分支。

| 提交 | 需要保留的实现 |
| --- | --- |
| `314758a` | [鸿蒙构建脚本](../scripts/build-harmony-preview.ps1) 从此目录打包，沿用包名 `com.valuelesser.aoxiangassistant.uniapp`，并注册原生 `PortalAbility` 和卡片扩展。[manifest](src/manifest.json) 同时保留现有 DCloud appid。 |
| `314758a` | [鸿蒙同步适配](src/services/harmonyCampus.js) 复用 [原生校园窗口](../native/harmony/pages/EducationPortal.ets) 和 [校园同步桥接](../src/model/portal-app.ts)。成绩、课表与考试、校车、电费和网费的手动同步走原生窗口。返回或关闭窗口会取消同步并回到原页面。[同步合并逻辑](src/services/syncDiff.js) 按账号处理成绩和校车的部分结果。 |
| `314758a` | [旧版迁移](src/services/legacyHarmonyMigration.js) 从 v1.0.1 读取课表、考试、成绩、事项、余额和校车缓存，在 [store](src/store/index.js) 首次初始化时写入新快照。覆盖安装沿用旧包签名。 |
| `bb6923a` | [设置页](src/components/SettingsPage.vue) 保留 AtomGit 与 GitHub 两个仓库入口。[更新检查](src/services/projectReleases.js) 查询两边的 Release，比较版本名和鸿蒙构建代码。构建脚本把 `NativeVersion` 传给前端；应用版本名仍可与 Android 对齐，鸿蒙发布标签使用 `v3.0.1-harmony.<构建代码>`。 |
| `5aa5362` | [卡片数据链路](src/uni_modules/ao-campus/utssdk/app-harmony/cards.ets) 由系统查询已加桌的卡片，应用写入快照并推送更新，[卡片扩展](harmony/CampusFormAbility.ets) 读取同一快照文件。两进程通过文件交换快照。保留 [首页](src/pages/index/index.vue) 的前台和数据变化触发器。 |
| `5aa5362` | [卡片 UI](harmony/CampusCard.ets) 使用 ArkUI V2 的 `@Local` 绑定字段，文本构建函数在渲染时读取状态，避免显示首次渲染的占位符。[卡片注册器](scripts/register-harmony.js) 保留六种卡片的名称与尺寸，卡片入口编译到 `ets/widgets.abc`。 |

合并后从仓库根目录执行以下检查。对照发布标签查看实际差异，尤其关注首页、设置页、同步合并逻辑和打包脚本。

```powershell
git diff v3.0.1-harmony.1000023..v3.0.1-harmony.1000027 -- uniapp
npm test --prefix uniapp
./scripts/build-harmony-preview.ps1 -NativeProject dist/native-harmony-merge-check -NativeVersion 1000028 -BuildMode release
```

构建示例中的目录和构建代码应换成未使用的值。签名覆盖安装后，检查校园同步窗口的返回行为，核对检查更新能读取两个发布源，并用 HDC 对照应用首页与现有桌面卡片显示的值。构建 `1000027` 已通过 46 项测试和 DevEco 打包，卡片实际刷新仍待真机复测。

## 空闲教室

首页「校园服务 → 空闲教室」可按日期、校区、教学楼、类型、容量和连续节次查找教室。周课表长按空白格直接带入日期和节次，轻点则先确认。点名单中的「看全天」查看该教室的逐节空闲情况，周概览按教学楼显示每节数量，点数字可查看名单。友谊校区仅展示第 1–12 节。

Android 正式版宿主和鸿蒙版通过独立校园窗口访问学校的空闲教室 H5，按需完成校方登录。只调用该页面已配置的查询客户端，不导出认证信息。页面关闭后释放查询缓存，仅记住上次选择的校区。若学校调整页面或认证流程，请用「打开学校官方页面」。普通浏览器使用官方入口，运行本目录的 `npm run dev` 并加 `?demo=1` 可用模拟数据预览。演示数据不代表真实教室状态。

## 平台状态

Android 使用本地 `CampusShell` WebView 显示 uni-app 页面；校园认证页面使用独立 WebView，不能调用本地管理桥接。原生后台同步、事项提醒和八种 Android 桌面组件继续复用现有 Java 实现。

HarmonyOS 前台页面、UTS 插件、系统日历提醒和桌面卡片源码已经接入。应用内自动同步在前台调度，桌面卡片通过系统回调独立刷新。校方网页认证、系统提醒和卡片运行效果仍需使用签名 HAP 在设备上验证。

支持导入旧 Android JSON 和压缩二维码备份。备份中不含账号口令。采集器使用上游项目已记录的校方页面与 API。

`src/assets/uni.webview.1.5.8.js` 的第三方许可见 `THIRD_PARTY_NOTICES.md`。
