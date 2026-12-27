# MochiBrowserSheet

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/browser-sheet.md)

在应用里用底部面板打开网页，看完关掉就回到原来的页面。需要把网页放进自己的布局时，用 `MochiBrowserView`。

**只支持 Android。** 打开网络地址需要 `INTERNET` 权限。桌面端也能调用 `MochiBrowserSheet`，方便共用代码，但它不会显示任何内容；请用系统浏览器打开链接。

使用前需要知道：

- 网页里的链接默认留在面板内打开，按返回键先退回上一个网页，没有上一页时才关闭面板。
- 网页滚到顶部后继续下拉，可以关闭面板。
- 网页想打开其他应用时，默认先询问用户，由 `MochiBrowserExternalPolicy` 决定。网页自动发起的跳转会被拦下。
- 给下面的页面加上 `Modifier.mochiSheetBackdrop(browser.sheetState)`，面板展开时页面会缩小退到后面。

## 基本用法

### 打开网页与背景页联动

在应用清单中声明网络访问权限：

```xml
<uses-permission android:name="android.permission.INTERNET" />
```

在页面根容器挂载 `Modifier.mochiSheetBackdrop(browser.sheetState)`，并通过 `MochiBrowserState.open` 打开链接：

```kotlin
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import ui.feice.mochi.basic.MochiBrowserSheet
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiSheetBackdrop
import ui.feice.mochi.basic.rememberMochiBrowserState

val browser = rememberMochiBrowserState()

Box(Modifier.mochiSheetBackdrop(browser.sheetState)) {
    MochiButton(onClick = { browser.open("https://developer.android.com") }) {
        Text("查看开发文档")
    }
}

MochiBrowserSheet(
    state = browser,
    onDismiss = { /* 收起动画结束并卸载浮层后回调 */ },
)
```

### 自动接管 `LocalUriHandler`

使用 `ProvideMochiBrowserUriHandler` 包裹页面或导航子树后，内部富文本链接（`LinkAnnotation.Url`）及所有调用 `LocalUriHandler.current.openUri(...)` 的组件会自动在 `MochiBrowserSheet` 中打开，无需逐处改写点击回调：

```kotlin
import androidx.compose.ui.platform.LocalUriHandler
import ui.feice.mochi.basic.MochiBrowserSheet
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.ProvideMochiBrowserUriHandler
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiBrowserState

val browser = rememberMochiBrowserState()

ProvideMochiBrowserUriHandler(browser) {
    val uriHandler = LocalUriHandler.current
    MochiButton(onClick = { uriHandler.openUri("https://kotlinlang.org") }) {
        Text("Kotlin 官网")
    }
}

MochiBrowserSheet(state = browser)
```

### 内联 HTML、停靠档位与行为策略

对于离线协议正文、更新说明或富文本预览，可配置 `Medium` + `Large` 停靠档位，调用 `openHtml` 渲染内联 HTML，并通过 `MochiBrowserDefaults.behavior` 指定「完成」按钮样式与外部应用确认策略：

```kotlin
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiBrowserDefaults
import ui.feice.mochi.basic.MochiBrowserDismissStyle
import ui.feice.mochi.basic.MochiBrowserExternalPolicy
import ui.feice.mochi.basic.MochiBrowserSheet
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiBrowserState

val browser = rememberMochiBrowserState(
    detents = persistentListOf(MochiSheetDetent.Medium, MochiSheetDetent.Large),
    initialDetent = MochiSheetDetent.Medium,
)

MochiButton(
    onClick = {
        browser.openHtml(
            html = "<!doctype html><html><body><h1>服务条款</h1><p>离线内联文档内容。</p></body></html>",
            baseUrl = "https://example.com",
        )
    },
) {
    Text("阅读条款")
}

MochiBrowserSheet(
    state = browser,
    behavior = MochiBrowserDefaults.behavior(
        dismissStyle = MochiBrowserDismissStyle.Done,
        externalPolicy = MochiBrowserExternalPolicy.Ask,
    ),
)
```

## 参数与默认值

### `MochiBrowserSheet`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiBrowserState` | 必填 | 浏览器与面板状态控制器，由 `rememberMochiBrowserState` 创建。 |
| `modifier` | `Modifier` | `Modifier` | 作用于浮层内面板容器本身的修饰符。 |
| `onDismiss` | `() -> Unit` | `{}` | 收起动画完成并卸载浏览器浮层后调用。 |
| `colors` | `MochiBrowserColors` | `MochiBrowserDefaults.colors()` | 浏览器面板、顶底工具栏、地址胶囊、安全指示与进度条配色。 |
| `behavior` | `MochiBrowserBehavior` | `MochiBrowserDefaults.behavior()` | 关闭控件样式、外部深链策略与网页能力配置。 |
| `onExternalUri` | `((Uri) -> Boolean)?` | `null` | 自定义外部协议拦截回调；返回 `true` 表示宿主已处理，返回 `false` 或为 `null` 时按 `behavior.externalPolicy` 执行默认流程。 |

### `MochiBrowserView`

当需要将浏览器直接嵌入独立路由页面或自定义容器而非底部面板浮层时，使用 `MochiBrowserView`：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiBrowserState` | 必填 | 浏览器状态控制器。 |
| `modifier` | `Modifier` | `Modifier` | 作用于浏览器根容器的修饰符。 |
| `onClose` | `(() -> Unit)?` | `null` | 顶栏关闭或「完成」按钮回调；在 `MochiBrowserSheet` 中自动绑定为 `state.dismiss()`，传 `null` 时不显示关闭按钮。 |
| `colors` | `MochiBrowserColors` | `MochiBrowserDefaults.colors()` | 浏览器表面与栏控件配色。 |
| `behavior` | `MochiBrowserBehavior` | `MochiBrowserDefaults.behavior()` | 关闭控件样式、外部深链策略与网页能力配置。 |
| `onExternalUri` | `((Uri) -> Boolean)?` | `null` | 自定义外部协议拦截回调。 |

### `ProvideMochiBrowserUriHandler`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiBrowserState` | 必填 | 接收网页链接打开请求的浏览器状态控制器。 |
| `content` | `@Composable () -> Unit` | 必填 | 组合子树；内部调用 `LocalUriHandler.current.openUri(uri)` 打开 `http://` 或 `https://` 链接时自动转发至 `state.open(uri)`，其余协议（如 `mailto:`、`tel:`）转交上层 `UriHandler`。 |

### `rememberMochiBrowserState` 与 `MochiBrowserState`

`rememberMochiBrowserState` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `initialUrl` | `String?` | `null` | 初始预填 URL；非空时在创建状态时即准备加载请求，面板首次挂载后自动加载。 |
| `detents` | `ImmutableList<MochiSheetDetent>` | `persistentListOf(MochiSheetDetent.Large)` | 底部面板允许停靠的高度档位列表（传入空列表时回退为 `Large`）。 |
| `initialDetent` | `MochiSheetDetent` | `detents.firstOrNull() ?: MochiSheetDetent.Large` | 首次展开面板时的目标初始档位。 |

`MochiBrowserState(sheetState: MochiSheetState, initialUrl: String? = null)` 构造参数（不经 `rememberMochiBrowserState` 直接实例化时使用）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `sheetState` | `MochiSheetState` | 必填 | 驱动浏览器面板显隐与停靠档位的底层面板状态控制器。 |
| `initialUrl` | `String?` | `null` | 可选初始网址；非空白时在构造阶段立即入队等待加载。 |

`MochiBrowserState` 可观察属性：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `sheetState` | `MochiSheetState` | 内部持有 | 底层面板状态控制器，可传给 `Modifier.mochiSheetBackdrop(browser.sheetState)`。 |
| `isVisible` | `Boolean` | `false` | 当前浏览器面板是否处于请求显示状态（等价于 `sheetState.isVisible`）。 |
| `currentUrl` | `String` | `""` | 当前加载或已完成导航的完整 URL。 |
| `displayHost` | `String` | `""` | 顶栏展示的精简主机名（自动去除 `www.` 前缀；内联文档或特殊协议回退为标题或「网页」）。 |
| `pageTitle` | `String` | `""` | 当前网页上报的文档标题。 |
| `progress` | `Float` | `0f` | 当前加载进度，取值范围 `0f..1f`。 |
| `isLoading` | `Boolean` | `false` | 当前主文档是否正在加载。 |
| `canGoBack` | `Boolean` | `false` | 网页历史栈是否可后退（包含多页导航与单页应用 `pushState` 记录）。 |
| `canGoForward` | `Boolean` | `false` | 网页历史栈是否可前进。 |
| `security` | `MochiBrowserSecurity` | `MochiBrowserSecurity.Internal` | 当前连接安全状态枚举。 |
| `desktopMode` | `Boolean` | `false` | 当前是否启用桌面版站点 User-Agent 与宽视口排版。 |
| `lastError` | `MochiBrowserError?` | `null` | 最近一次主框架加载错误（含 `code`、`description`、`failingUrl`）；重新加载或导航成功后清空为 `null`。 |

`MochiBrowserState` 控制方法：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `open` | `fun open(url: String)` | — | 规范化目标网址（裸域名自动补全 `https://`）、发起加载并展开浏览器面板。 |
| `openHtml` | `fun openHtml(html: String, baseUrl: String = "https://mochi.local/", title: String? = null)` | `baseUrl = "https://mochi.local/"`, `title = null` | 加载内联 HTML 字符串并展开浏览器面板。 |
| `dismiss` | `fun dismiss()` | — | 请求收起浏览器面板（调用 `sheetState.hide()`）。 |
| `loadUrl` | `fun loadUrl(url: String)` | — | 在当前会话中规范化并加载新 `url`，不改变面板显隐状态。 |
| `loadHtml` | `fun loadHtml(html: String, baseUrl: String = "https://mochi.local/", title: String? = null)` | `baseUrl = "https://mochi.local/"`, `title = null` | 在当前会话中加载内联 HTML 字符串，不改变面板显隐状态。 |
| `goBack` | `fun goBack(): Boolean` | — | 后退一页网页历史；成功触发后退返回 `true`，无历史可退返回 `false`。 |
| `goForward` | `fun goForward(): Boolean` | — | 前进一页网页历史；成功触发前进返回 `true`，无历史可进返回 `false`。 |
| `reload` | `fun reload()` | — | 重新加载当前页面。 |
| `stopLoading` | `fun stopLoading()` | — | 中止当前正在进行的页面加载。 |
| `toggleDesktopMode` | `fun toggleDesktopMode()` | — | 在移动端与桌面端站点模式之间切换并刷新当前页。 |

`MochiBrowserError` 属性：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `code` | `Int` | 必填 | 主框架加载失败对应的系统 `WebViewClient` 错误码。 |
| `description` | `String` | 必填 | 在错误态展示给用户的失败原因说明。 |
| `failingUrl` | `String` | 必填 | 加载失败的主框架目标网址。 |

### `MochiBrowserDefaults`、样式与安全枚举

`MochiBrowserDefaults` 几何常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `HeaderHeight` | `56.dp` | 浏览器顶部标题栏最小高度。 |
| `ProgressHeight` | `2.5.dp` | 顶栏底部加载进度条高度。 |

`MochiBrowserDefaults.behavior(...)` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `dismissStyle` | `MochiBrowserDismissStyle` | `MochiBrowserDismissStyle.Close` | 顶栏左侧关闭控件展示为关闭图标（`Close`）或胶囊文字按钮（`Done`）。 |
| `externalPolicy` | `MochiBrowserExternalPolicy` | `MochiBrowserExternalPolicy.Ask` | 非 HTTP(S) 外部应用协议与 `intent://` 链接的处理策略。 |
| `showBottomBar` | `Boolean` | `true` | 是否显示包含前进、后退、刷新、分享与外部打开操作的底部浮动工具栏。 |
| `collapseBarsOnScroll` | `Boolean` | `true` | 向下滚动阅读网页时是否自动收起底栏，向上回滚或触底时重新展开。 |
| `grabber` | `Boolean` | `true` | 是否在面板顶边下方居中显示拖拽指示条。 |
| `hideNavigationBar` | `Boolean` | `true` | 包含 `Medium` 半屏悬浮档位时，非全屏状态下是否自动隐藏系统导航栏。 |
| `javaScriptEnabled` | `Boolean` | `true` | 是否允许网页执行 JavaScript。 |
| `domStorageEnabled` | `Boolean` | `true` | 是否开启 DOM Storage（`localStorage` / `sessionStorage`）。 |
| `supportZoom` | `Boolean` | `true` | 是否支持双指缩放网页内容。 |

`MochiBrowserDefaults.colors(...)` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `container` | `Color` | 浅色 `surfaceContainerLowest` / 深色 `surfaceContainerLow` | 面板与网页画布的不透明底色。 |
| `topBar` | `Color` | `container` | 顶栏背景色。 |
| `title` | `Color` | `MochiTheme.colorScheme.onSurface` | 顶栏域名与标题文字颜色。 |
| `securityIcon` | `Color` | `MochiTheme.colorScheme.onSurfaceVariant` | 加密锁与内联页面图标颜色。 |
| `warningIcon` | `Color` | `MochiTheme.colorScheme.error` | 明文或证书异常警告图标颜色。 |
| `progress` | `Color` | `MochiTheme.colorScheme.primary` | 顶栏底部加载进度条（高 `2.5.dp`）颜色。 |
| `divider` | `Color` | `MochiTheme.colorScheme.outlineVariant` | 顶栏底部分隔细线颜色。 |
| `bottomEdge` | `Color` | `Color.Transparent` | 底栏背后的滚动渐隐底色；透明表示不绘制渐隐遮罩。 |

`MochiBrowserDismissStyle` 枚举值：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `Close` | `MochiBrowserDismissStyle` | 默认项 | 顶栏左侧渲染 `44.dp` 圆形关闭图标按钮（`×`）。 |
| `Done` | `MochiBrowserDismissStyle` | — | 顶栏左侧渲染「完成」胶囊文字按钮，对齐 `SFSafariViewController` 默认外观。 |

`MochiBrowserExternalPolicy` 枚举值：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `Ask` | `MochiBrowserExternalPolicy` | 默认项 | 仅当导航由真实用户手势触发时弹出 `MochiDialog` 询问用户确认，确认后再唤起外部应用。 |
| `Allow` | `MochiBrowserExternalPolicy` | — | 经用户手势触发的合法外部应用深链直接调起系统 `Intent`，无需二次弹窗确认。 |
| `Block` | `MochiBrowserExternalPolicy` | — | 拦截所有非 HTTP(S) 外部协议与 `intent://` 外部应用拉起；当 `intent://` 携带 HTTP(S) `S.browser_fallback_url` 时，在当前面板内加载该回退网页。 |

`MochiBrowserSecurity` 枚举值：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `Https` | `MochiBrowserSecurity` | — | 通过受信任证书建立的加密 HTTPS 连接，地址栏显示安全锁标识。 |
| `Cleartext` | `MochiBrowserSecurity` | — | 未加密的明文 HTTP 连接，地址栏提示非加密状态。 |
| `Untrusted` | `MochiBrowserSecurity` | — | TLS 证书校验失败或存在安全风险（主框架证书错误默认拦截，不静默放行）。 |
| `Internal` | `MochiBrowserSecurity` | 默认初始态 | `openHtml` / `loadHtml` 内联文档、`about:blank` 或 `data:` 等非网络来源内容。 |

## 交互、安全与液态玻璃

### 三级返回优先级与嵌套下拉关闭

- 网页视频全屏播放时，先退出全屏。
- 否则返回上一个网页；已经没有上一页时关闭面板。
- 网页滚到顶部后继续下拉可以关闭面板。正在缩放图片或左右滑动网页内容时不会误关。

### 外部深链防护与弹窗路由

- **网页自动跳转**：没有用户点击时，网页不能打开其他应用，即使 `externalPolicy` 是 `Ask` 或 `Allow` 也一样。无法打开应用而链接里带有 `S.browser_fallback_url` 时，会在面板里打开这个备用网页。
- 点击会打开新窗口的链接时，网页仍在当前面板里打开，可以按返回键退回。

### 网页与玻璃效果

- `MochiBrowserSheet` 和 `MochiBrowserView` 已经处理好网页上方的玻璃控件，不需要关闭主题玻璃。自己放置 `WebView` 时，不要把它放进 `mochiBackdropSource`，部分设备会因此崩溃；同时给外层导航传 `windowGlass = false`。
