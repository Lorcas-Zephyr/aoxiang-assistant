# Changelog / 更新日志

## 0.7.1 — 2026-12-24

- Fixed empty states jumping up for a single frame as they finish appearing. It depended on timing, so only some devices showed it. The same fix covers `MochiBlurVisibility`, `MochiBlurCrossfade` and `MochiBlurText`. Reported by @MovTery.
  修复空状态出现动画快结束时，内容偶尔往上跳一帧的问题。它和时机有关，所以只在部分设备上出现。`MochiBlurVisibility`、`MochiBlurCrossfade` 和 `MochiBlurText` 也一并修复。由 @MovTery 反馈。
- `MochiMorphGlassSurface` without glass now joins its two shapes under one shadow, as it already did with glass. Before, the second shape stayed separate and had no shadow.
  `MochiMorphGlassSurface` 在没开玻璃时，两块形状也会融在一起并共用一层阴影，和开玻璃时一致。之前第二块是分开的，也没有阴影。
- Native Windows build: small text no longer jitters while it moves or scales, and page transitions that zoom drop far fewer frames. Horizontal rows and pagers can be dragged with the mouse and scrolled with the wheel, and compiled shaders are kept between runs. See [Windows native build](docs/guide/windows-native.md).
  Windows 原生版：小字在移动和缩放时不再抖动，带缩放的页面转场掉帧明显减少。横向内容和分页可以用鼠标拖动、用滚轮滚动，编译好的着色器会留到下次启动使用。见 [Windows 原生版](docs/zh_CN/guide/windows-native.md)。
- Added a web version of the catalog that runs in the browser, for trying components [from a link](https://feice11.github.io/mochi-compose/). The web modules are not published to Maven Central. See [Web version](docs/guide/web.md).
  新增网页版示例，在浏览器里[打开链接](https://feice11.github.io/mochi-compose/)就能试用组件。网页模块不发布到 Maven Central。见 [网页版](docs/zh_CN/guide/web.md)。
- Fixed a second, full-size background showing around a card that you press while its page is still closing back into it.
  修复页面刚缩回卡片、动画还没收尾时按住卡片，卡片四周露出一圈原尺寸底色的问题。
- IntelliJ IDEA and Android Studio can now resolve Compose in the shared code after you import the repository. Published dependencies are unchanged. Reported by @MovTery.
  用 IntelliJ IDEA 或 Android Studio 导入仓库后，公共代码里的 Compose 不再标红。发布的依赖不变。由 @MovTery 反馈。
- Rewrote the API comments shown in the IDE and the opening of each component page. They now say what a component is for, when to choose it and what each parameter does.
  重写在 IDE 里看到的接口注释和每个组件文档的开头，说明组件做什么、什么时候用、每个参数有什么作用。
- Added `M3Switch`, `M3Checkbox` and `M3TriStateCheckbox` to `mochi-material3`, for apps that want Material 3 sizes and shapes with Mochi motion. See [the docs](docs/components/m3-controls.md). By @MovTery.
  `mochi-material3` 新增 `M3Switch`、`M3Checkbox` 和 `M3TriStateCheckbox`，适合想要 Material 3 尺寸和外形、又想要 Mochi 动效的应用。见 [文档](docs/zh_CN/components/m3-controls.md)。由 @MovTery 贡献。
- Added `M3Slider` and `M3RangeSlider` to `mochi-material3`: the M3 Expressive slider (16dp track, 4×44dp handle, stop indicators, value bubble) with Mochi springs and overshoot stretch. The M3 docs page is now [the M3 controls page](docs/components/m3-controls.md). By @MovTery.
  `mochi-material3` 新增 `M3Slider` 和 `M3RangeSlider`：M3 Expressive 滑块（16dp 轨道、4×44dp 手柄、停点与值气泡），带 Mochi 弹簧与越界软弹。M3 文档页更名为 [M3 控件页](docs/zh_CN/components/m3-controls.md)。由 @MovTery 贡献。
- The press highlight fades out smoothly, without faint rings on dark surfaces. This covers list rows, switches, segmented controls and anything using `mochiPressGlow` on Android 13+ and desktop.
  按压高光现在平滑淡出，暗色表面上不再有一圈圈淡淡的台阶。列表行、开关、分段选择和使用 `mochiPressGlow` 的内容都已修复，适用于 Android 13 及以上和桌面。
- Right-click now opens long-press menus on desktop, and with a mouse on Android. While a menu is open, right-clicking outside closes it. This covers `MochiContextMenu`, `MochiEditMenu` and long-press dropdowns.
  用鼠标右键可以打开长按菜单，桌面和接了鼠标的安卓设备都支持；菜单打开后在外面点右键会收起。`MochiContextMenu`、`MochiEditMenu` 和长按触发的下拉菜单都已支持。
- `MochiTabRow` accepts a `PagerState`: the underline and label colours follow your finger, and tapping a label turns the page.
  **Behaviour change:** when the selection changes, the underline now slides to the new label instead of appearing there, and a scrollable row always centres the selected label. No code changes are needed.
  `MochiTabRow` 可以直接接收 `PagerState`，左右翻页时下划线和文字颜色跟着手指走，点标签会翻到对应的页。
  **行为变化：**切换标签时下划线会滑到新标签，不再原地出现；可滚动的标签行始终把选中的标签放在中间。不需要改代码。
- Added the optional `mochi-markdown` module. `MochiMarkdown` renders tables, task lists and code blocks with your theme, and `LazyListScope.mochiMarkdown` loads long documents piece by piece. See [the docs](docs/components/markdown.md).
  新增可选模块 `mochi-markdown`。`MochiMarkdown` 按主题显示 Markdown，支持表格、任务列表和代码块；长文用 `LazyListScope.mochiMarkdown` 逐段加载。见 [文档](docs/zh_CN/components/markdown.md)。
- Added buttons: `MochiLoadingButton` keeps its size while work is in progress, `MochiLabeledIconButton` and `MochiLabeledIconDropdown` put a caption under a round icon button, and `MochiButtonDefaults.destructiveColors()` gives destructive actions their colours.
  新增按钮：`MochiLoadingButton` 加载时保持原来的大小，`MochiLabeledIconButton` 和 `MochiLabeledIconDropdown` 在圆形图标按钮下方带一行文字，`MochiButtonDefaults.destructiveColors()` 提供危险操作的配色。
- Added `MochiListInputRow`, a settings row that edits its value in a dialog, and `MochiLoadMore` with `MochiLoadMoreEffect` for lists that load the next page as you reach the end.
  新增 `MochiListInputRow`，点一下在弹窗里改值的设置行；新增 `MochiLoadMore` 和 `MochiLoadMoreEffect`，滑到列表末尾时加载下一页。
- Added `MochiStat` and `MochiStatRow` for readouts, `MochiExpandableText` for long text that folds, `MochiMessageRow` and `MochiMessageBubble` for chats, and `MochiDateRangeField` for picking a start and an end date.
  新增显示读数的 `MochiStat` 和 `MochiStatRow`、可展开收起的长文字 `MochiExpandableText`、聊天用的 `MochiMessageRow` 和 `MochiMessageBubble`，以及选择起止日期的 `MochiDateRangeField`。
- `MochiDialog` has a new overload whose `onDismiss` tells you whether a button, a tap outside or Back closed it.
  `MochiDialog` 新增一个重载，`onDismiss` 会告诉你是按了按钮、点了外面还是按了返回关掉的。
- Existing public API signatures are unchanged.
  已有公开接口的签名无变化。

## 0.7.0 — 2026-12-24

- Added `MochiNavDisplay`, where your app owns the list of open pages and pages can be any type instead of strings. The optional `mochi-navigation3` module adds `MochiNav3Display`, which replaces `NavDisplay` in apps that use Navigation 3. See [the guide](docs/guide/navigation3.md).
  新增 `MochiNavDisplay`：页面列表由应用自己拿着，页面可以用任意类型表示，不再限于字符串。可选模块 `mochi-navigation3` 提供 `MochiNav3Display`，在用 Navigation 3 的应用里替换 `NavDisplay`。见 [指南](docs/zh_CN/guide/navigation3.md)。
- Added the optional `mochi-nav-typed` module: `@Serializable` classes replace string routes in `MochiNavHost`, and the page stack is saved for you. Use it when your app does not use Navigation 3. See [the guide](docs/guide/typed-navigation.md). By @MovTery in #12.
  新增可选模块 `mochi-nav-typed`：用 `@Serializable` 类代替 `MochiNavHost` 的字符串路由，页面栈自动保存，适合没用 Navigation 3 的应用。见 [指南](docs/zh_CN/guide/typed-navigation.md)。由 @MovTery 在 #12 贡献。
- Standard and thick glass no longer mix unbent background colours into its edges. By @xenith198 in #10.
  修复标准和厚实玻璃的边缘混入未折射背景色的问题。由 @xenith198 在 #10 贡献。
- Fixed long dropdown menus becoming sticky while you scroll. A rounding error made the menu act as if it had reached its end. Swiping again while it bounces back also moves the list at once, and a second finger can take over.
  修复长选择列表越滑越黏的问题：浮点误差让菜单误以为已经滑到边。回弹途中再次滑动会立刻跟手，两根手指也可以交替滑。
- Cleaner top bar blur. The tint is now whitened in light mode and darkened in dark mode, text no longer shows a sharp ghost inside the blur, and the bar flickers much less while scrolling. `MochiScrollEdge` has stronger default fills. Pass your own values to keep the old look.
  顶栏模糊更干净：浅色下往白提、深色下往黑压，模糊里不再露出清晰的重影，滚动时的闪烁大幅减轻。`MochiScrollEdge` 默认底色更实，想保留原样可以自己传参数。
- Search bars, segmented controls, chips and avatar groups keep an opaque background everywhere, including inside glass sheets.
  搜索栏、分段选择、芯片和头像组在任何地方都是不透明底色，包括玻璃面板里。
- The demo's About page shows contributors as soft mochi you can pick up, throw and put on a skewer. They roll when you tilt the phone.
  示例关于页的鸣谢改成可以拎、甩、串成团子的软麻薯，歪手机会滚。
- The demo groups its catalog by purpose, merges small pages, removes redundant captions and lines everything up on one left edge. The selected item in the phone tab bar is translucent glass again.
  示例目录按用途分段，合并零碎页面，删掉多余说明，每页对齐到同一条左边线。手机底栏的选中块恢复半透明玻璃。
- The README and the demo now link to the [docs site](https://mosky.cc/en/mochi/).
  README 和示例加入[文档站](https://mosky.cc/mochi/)入口。
- New guide [Run the example app](docs/guide/running-examples.md). Contributing now has separate English and Chinese pages. The demo shows translated titles for the pages renamed in this release.
  新增[运行示例](docs/zh_CN/guide/running-examples.md)指南，贡献指南拆成中英两份。示例里改过名的页面补上了英文和西班牙文标题。
- Fixed nested navigation hosts taking the back gesture while their page was covered or closing.
  修复嵌套的页面容器在所在页被盖住或正在关闭时仍抢走返回手势的问题。
- Added a docked sidebar for tablets: `MochiSidebarStyle.Docked` keeps the sidebar beside the page. New public API: `MochiSidebarStyle.Docked`, `MochiSidebarDefaults.DockedMaxWidth`, `MochiSidebarDefaults.DockedWidthFraction`. Existing signatures are unchanged. If you use an exhaustive `when` on `MochiSidebarStyle`, add a `Docked` branch. Based on #11 by @xenith198.
  新增平板常驻并排侧栏：`MochiSidebarStyle.Docked` 让侧栏一直留在正文旁边。新增公开接口 `MochiSidebarStyle.Docked`、`MochiSidebarDefaults.DockedMaxWidth`、`MochiSidebarDefaults.DockedWidthFraction`，原有签名不变。用 `when` 列全 `MochiSidebarStyle` 的代码要补上 `Docked` 分支。改自 @xenith198 的 #11。
- Resizing a small window or split screen no longer recreates the Android demo's page.
  调整小窗或分屏大小时，安卓示例不再重建页面。
- Fixed dropdown menus that sometimes opened linearly and froze as a circle on Android, for example when reopened in the other direction. The menu now always switches to the right animation, however late its overlay is laid out.
  修复安卓上选择列表偶尔线性展开并定格成一个圆的问题，例如换个方向重新打开时。浮层布局再晚，菜单也会换到正确的动画。
- The Android demo uses the system fonts again. Bundled Noto fonts remain only in the Windows builds, which makes the APK about 4 MB smaller. The library itself was not affected.
  安卓示例重新使用系统字体，内置的 Noto 字体只留在 Windows 版里，安装包小约 4 MB。组件库本身不受影响。
- The Android demo is now signed with a fixed key. Uninstall 0.6.6 or earlier once before installing it. Later versions then install over each other.
  安卓示例改用固定签名。安装前需要先卸载 0.6.6 及更早版本一次，之后的版本可以直接覆盖安装。
- The demo has a tablet layout with a floating sidebar, back and forward history and centred panels. It also appears in wide desktop windows. Based on #11 by @xenith198.
  示例加入平板布局：悬浮侧栏、前进后退历史和居中面板，桌面宽窗口同样使用。改自 @xenith198 的 #11。
- Added `MochiNavigationPlacementDefaults.resolve`, which picks a bottom bar, rail or sidebar from the window width and content, or follows the app's choice. The demo has a setting for it.
  新增 `MochiNavigationPlacementDefaults.resolve`，按窗口宽度和内容选择底栏、窄侧栏或宽侧栏，也可以由应用指定。示例的「显示模式」里有对应设置。
- Added three animations for content that moves: `MochiRoomVisibility` makes neighbors step aside, `Modifier.mochiShift` slides an element to its new place, and `MochiRollText` rolls text forward or back. None of them blur.
  新增三个移动类动画：`MochiRoomVisibility` 让旁边的内容让开，`Modifier.mochiShift` 让元素滑到新位置，`MochiRollText` 让文字向前或向后翻。三者都不带模糊。
- Chips in `MochiChipGroup` slide into place when others are added or removed. In a rail that labels only the selected item, that item now takes 60dp and the others 52dp, so labels push their neighbors apart instead of blurring in.
  `MochiChipGroup` 增减芯片时，其余芯片滑过去补位。只给选中项显示文字的窄侧栏里，选中项占 60dp，其余占 52dp，文字出现时推开上下项，不再模糊浮现。
- Fixed release builds that crashed whenever a dropdown opened. R8 mixed up registers in the menu overlay because it took too many parameters. Release builds are now checked for this automatically.
  修复正式包一打开选择列表就闪退的问题：菜单浮层参数过多，R8 分错了寄存器。以后打正式包会自动检查。
- In the demo's tablet layout, the categories, selection and buttons in the tab bar now move to their places in the sidebar as it opens, and the list unfolds with the panel's lower edge.
  示例平板布局展开侧栏时，标签栏里的分类、选中底块和按钮直接移到侧栏对应的位置，列表随面板下沿展开。
- Fixed a black strip beside the camera cutout in landscape on demo pages with their own layout.
  修复部分自定义布局的示例页横屏时刘海旁露出黑条的问题。
- Demo pages use real photos and realistic text instead of colour blocks and placeholder names. The desktop window page is a working gallery window.
  示例页面用真实照片和文字替换色块与占位名称，「桌面窗口」页改成一个能操作的相册窗口。
- New public APIs. Existing signatures are retained.
  新增以下公开接口，保留原有签名。
  - Motion / 动画 — `MochiRoomVisibility`, `MochiRoomAxis`, `Modifier.mochiShift`, `MochiRollText`, `MochiDisplacementDefaults`.
  - Navigation placement / 导航位置 — `MochiNavigationPlacement`, `MochiNavigationPlacementDefaults`.
  - Adaptive layouts / 自适应布局 — `LocalMochiReflowSpec`, `mochiReflowProgress`, `MochiLazyGridLargeTitleScaffold`.
  - Page lists / 页面列表 — `MochiNavDisplay`, `MochiNav3Display`, `MochiNav3Metadata`.
  - Typed routes / 类型化路由 — `MochiTypedNavigator`, `MochiTypedNavHost`, `MochiTypedScope`, `rememberMochiTypedNavigator`.
  - Navigation / 导航 — `MochiNavigationHistory`, `rememberMochiNavigationHistory`, `MochiHistoryNavHost`, `MochiNavigator.popToRootImmediately`, `MochiSidebarStyle.Docked`, `MochiSidebarDefaults.DockedMaxWidth`, `MochiSidebarDefaults.DockedWidthFraction`.
    - If a Kotlin `when` expression exhaustively matches `MochiSidebarStyle`, add a `Docked` branch.
      若 Kotlin `when` 已穷举 `MochiSidebarStyle`，升级时请补上 `Docked` 分支。
  - Bars / 栏 — `MochiTabBarAction`, `MochiTabBar` and `MochiBarGroupDropdownItem` overloads, `MochiTitleBarReservation`, `LocalMochiTitleBarReservation`, `MochiTitleBarDefaults.MaxContentWidth`, `MochiTitleBarDefaults.readableHorizontalPadding`.
  - Sheets / 面板 — `LocalMochiSheetPresentation`, `MochiSheetPresentation`, `MochiSheet` overloads and the `MochiSheetDefaults` properties `CenteredBreakpoint`, `CenteredCornerRadius`, `CenteredMargin`, `CenteredMaxWidth`, `CenteredMaxHeight`.
  - Overlays / 浮层 — `LocalMochiViewportBounds`, `LocalMochiIgnoreStatusBarInsets`, `MochiMorphGlassSurface`.

## 0.6.6 — 2026-12-20

No public API changes. / 公开接口无变化。

- Added a [Getting started](docs/guide/getting-started.md) tutorial and short examples at the top of the button, list, sheet, title and tab bar pages. The README and integration guide are easier to scan.
  新增[快速开始](docs/zh_CN/guide/getting-started.md)教程，按钮、列表、底部面板、标题和标签栏文档开头补充最小用法。README 与应用接入规范更容易查阅。
- Public APIs are now checked against the latest release in CI. See [API stability](docs/guide/api-stability.md).
  CI 会将公开接口与最近的发布版本比较。见 [API 稳定性](docs/zh_CN/guide/api-stability.md)。

## 0.6.0 — 2026-12-19

- Added a native Windows build of the catalog that needs no Java runtime. It shares pages and components with the other targets. The native modules are not published to Maven Central. See [Windows native build](docs/guide/windows-native.md).
  新增 Windows 原生版示例，不需要 Java 运行时，页面与组件和其他端共用同一份源码。原生模块不发布到 Maven Central。见 [Windows 原生版](docs/zh_CN/guide/windows-native.md)。
- Added `contentBehindTitleBar` to `MochiDesktopWindow`, `MochiDesktopWindowFrame` and `MochiWindowScaffold`. Content extends behind the window title bar, whose height arrives as the status bar inset, so the blur of an app top bar reaches the top edge of the window.
  `MochiDesktopWindow`、`MochiDesktopWindowFrame` 与 `MochiWindowScaffold` 新增 `contentBehindTitleBar`。正文铺到窗口标题栏后面，标题栏高度按状态栏边距下发，应用顶栏的模糊一直铺到窗口顶边。
- A docked navigation rail in glass themes shares one surface with the page and top bar. It was a separate glass panel that started below the bar.
  玻璃主题下，贴边侧栏与页面、顶栏共用同一块底面；此前是从顶栏下方单独起的一块玻璃板。
- Clicks land where the pointer is after a desktop window has been resized continuously. The canvas could stay at an earlier size and shift the hit position.
  连续缩放桌面窗口后，点击位置与指针一致；此前画布可能停在旧尺寸，点击位置会偏移。
- Rail items no longer jump up or down when a page replaces its top bar or is recreated during a transition.
  页面更换顶栏或在转场中重建时，侧栏导航项不再上下跳动。

## 0.5.10 — 2026-12-19

- Source morphs (card to page) use the springs and frame-paced clock from 0.4.0 again: 350 ms size and corners, 375 ms position, and a slight bounce on close. A slow first frame no longer makes the page jump ahead. Regular pushes and the back gesture are unchanged.
  从来源卡片变形打开整页恢复 0.4.0 的弹簧与按帧推进的时钟：大小与圆角 350ms，位置 375ms，收回带轻微回弹。新页面首帧较慢时不再直接跳到半路。普通侧推与返回手势不变。
- A dropdown, list picker, button-group or long-press entry now stays in place when the opened panel does not cover it. The panel uses the detached animation from 0.4.0: it grows from the edge of the entry on interruptible springs, a short metaball neck joins solid panels to the entry, and it merges back on close. Panels that cover the entry keep the pill morph.
  下拉菜单、选择列表、按钮组与长按菜单的面板不盖住入口时，入口留在原位。面板使用 0.4.0 的分离动画，由可打断的弹簧从入口边缘长出，纯色面板与入口之间有一小段融球颈，收起时融回入口。盖住入口时仍是胶囊变形。
- Solid top-bar buttons are opaque on every top-bar style. They were 75% opaque over frosted, gradient-blur and translucent-fade bars.
  纯色顶栏按钮在所有顶栏样式上都不透明；此前在毛玻璃、渐变模糊与半透明渐隐顶栏上为 75% 不透明度。
- `MochiContextMenu` previews no longer stretch a neck or cast a slanted shadow between the card and the menu. The menu and accessory follow the moving card edge, the preview keeps its own margins, and tapping the preview fades it out in place instead of shrinking it back.
  修复 `MochiContextMenu` 预览开合时卡片与菜单之间拉出颈部和斜向阴影的问题。菜单与附件跟着卡片边缘一起移动，预览内容保留自身边距；轻点预览时原地淡出，不再缩回入口。
- `MochiSheet` ignores a leftover keyboard height once the system reports the keyboard as hidden, which could leave an empty strip below sheet and browser content.
  系统报告键盘已收起后，`MochiSheet` 不再计入残留的键盘高度，避免面板与浏览器内容下方空出一截。

## 0.5.5 — 2026-12-18

- Restored menu features that were removed when the menu engine went back to 0.3.0: submenus (content swaps in place with a height spring, no horizontal slide), custom `panel` content, the `MochiContextMenu` long-press rich preview with backdrop blur, the menu scrollbar (shown while the user scrolls), the reaction bar, and checked, disabled and divider items on `MochiItem`. Open and close animations, the picker pill morph and the in-place button-group droplet are unchanged frame for frame. Disabled or empty context menus no longer announce a long-press action, and menus stay inside the safe area when the keyboard leaves less than one row.
  恢复菜单引擎回退到 0.3.0 时移除的功能：二级菜单（原地换内容加高度弹簧，不横滑）、自定义 `panel` 面板、`MochiContextMenu` 长按富预览与背景模糊、菜单滚动条（用户滚动时显示）、表情回应条，以及 `MochiItem` 的勾选、禁用与分割线。开合动画、选择列表胶囊变形与按钮组原位水滴逐帧不变。不可用或没有菜单项的上下文菜单不再宣告长按动作；键盘挡得只剩不到一行时菜单仍收在安全区内。
- Removed the desktop ClearType subpixel text option (`subpixelText`, `isMochiSubpixelTextDefaultEnabled`, and `ProvideMochiDesktopTypography`) and the Theme tab toggle; desktop windows now use Compose's default grayscale anti-aliasing.
  移除桌面端「锐利文字（ClearType）」选项（`subpixelText`、`isMochiSubpixelTextDefaultEnabled` 与 `ProvideMochiDesktopTypography`）及示例「主题」页开关，桌面窗口回到 Compose 默认灰度抗锯齿。
- Full-screen sheets (`MochiSheet` and `MochiShareSheet`) now hand downward drags back to the sheet once inner content scrolls to the top, keep the expanded header below `MochiWindowTitleBar` on desktop, and settle to half height or dismiss by drag distance and release velocity. Fixed gray and black backdrop flashes and short durations in Material 3 page transitions (`MaterialSharedAxisX/Y/Z`, `MaterialFadeThrough`, `MaterialFade`, and `MaterialContainerTransform`), and added four Mochi presets to [`MochiPageTransition`](docs/guide/navigation.md): `MochiDepthPush`, `MochiCardLift`, `MochiBottomPush`, and `MochiBlurFade`.
  全屏状态下的底部面板（`MochiSheet` 与 `MochiShareSheet`）在内部列表滚回顶部后继续下拉可直接跟手下移，桌面端展开时避让 `MochiWindowTitleBar` 拖拽热区，松手按位移与速度退回半屏或关闭。修复 Material 3 页面转场（`MaterialSharedAxisX/Y/Z`、`MaterialFadeThrough`、`MaterialFade`、`MaterialContainerTransform`）进出闪灰闪黑与时长过短的问题，并在 [`MochiPageTransition`](docs/zh_CN/guide/navigation.md) 中新增 `MochiDepthPush`、`MochiCardLift`、`MochiBottomPush`、`MochiBlurFade` 四种转场预设。

- Added [privacy masking](docs/components/privacy.md) (`Modifier.mochiPrivacy`, `MochiPrivacyBox`, `Modifier.mochiPrivacyOnBackground`, and `MochiPrivacyScreen` in `ui.feice.mochi.effect.privacy`) with Telegram-style monochrome/media spoiler particles, smooth B-spline frosted glass blur, and solid continuous-corner redaction, each with its own interruptible spring transition (touch-origin particle scatter, smooth blur-radius retraction, and leading-edge side wipe), cleared accessibility semantics, and page-scoped background masking (`setRecentsScreenshotEnabled(false)` on Android 13+ with `FLAG_SECURE` fallback on API 23–32).
  新增[隐私遮罩](docs/zh_CN/components/privacy.md)（`ui.feice.mochi.effect.privacy` 包中的 `Modifier.mochiPrivacy`、`MochiPrivacyBox`、`Modifier.mochiPrivacyOnBackground` 与 `MochiPrivacyScreen`），提供 Telegram 剧透风格单色/媒体点云、平滑 B 样条毛玻璃模糊与连续圆角实色涂抹三种防还原样式，分别配以触点颗粒推散、模糊半径平滑收回与单侧擦除可打断弹簧过渡，支持隐藏态无障碍语义清除及按页面作用域生效的后台自动打码（Android 13+ 调用 `setRecentsScreenshotEnabled(false)`，API 23–32 默认回退 `FLAG_SECURE`）。
- Mochi now targets Jetpack Compose (AndroidX) first. The Compose Multiplatform desktop target is marked Alpha in the README and docs, and remains unpublished on Maven Central.
  Mochi 以 Jetpack Compose（AndroidX）为主要目标。README 与文档将 Compose Multiplatform 的 desktop 目标标为 Alpha，该目标仍不随 Maven Central 发布。
- Dark mode in Mochi and Nothing appearances now uses the Material 3 tonal surface hierarchy by default, while `MochiIosTheme` keeps native pure-black dark backgrounds by default. Added `pureBlackDark` across themes, color schemes and `ThemeController` (with a persisted switch on the demo Theme tab) to toggle between pure-black canvases and layered dark surfaces with a smooth transition.
  Mochi 与 Nothing 外观的深色模式默认改为 Material 3 表面色调分层，`MochiIosTheme` 深色默认保持原生纯黑背景。各主题、配色函数与 `ThemeController` 新增 `pureBlackDark` 开关（示例「主题」页同步提供持久化开关），可在纯黑画布与分层深灰表面之间平滑过渡切换。
- Simplified shape descriptions and page hints across all three demo languages, and aligned the Android and desktop browser repository links.
  精简示例三语形状说明与页面提示文案，统一 Android 与桌面端浏览器页的仓库链接。
- Removed the inner resize strip below the Windows title bar, synced window state when dragging out of maximized mode, and added `Ctrl+F` search and `Alt+Left` back shortcuts.
  移除 Windows 标题栏下方的错位缩放热区，同步最大化拖出时的窗口状态，并新增 `Ctrl+F` 搜索与 `Alt+Left` 返回快捷键。
- Restored sheet backdrop scaling on the Icons and Shapes demo pages and added press feedback to the Blur Effects lightbox thumbnails.
  补齐示例图标页与形状页的底部面板背景缩放，并为模糊特效看图缩略图补上按压反馈。
- Added `MochiWindowTitleBar` for desktop apps. The Windows demo now uses the app icon and themed window controls.
  桌面端新增 `MochiWindowTitleBar`。Windows 示例使用应用图标，窗口按钮随主题切换。
- Fixed dark patches on desktop glass when a sheet slides across the window edge.
  修复桌面端面板滑过窗口边缘时玻璃局部发灰的问题。
- Fixed a desktop crash when resizing a window while the share sheet closes and a toast appears.
  修复桌面端分享面板关上、短提示出现时调整窗口大小可能崩溃的问题。
- The Windows catalog shows a hand cursor and keyboard focus. Opening search focuses the text field.
  Windows 目录支持鼠标悬停和键盘焦点，打开搜索页后可直接输入。
- Windows and Android now use the same font metrics in two-line list rows. Updated the keyboard, download and text selection messages in all three demo languages.
  Windows 和 Android 的双行列表改用相同的字体度量。同步更新示例三种语言的键盘、下载和选中文本提示。
- The demo now hides wallpaper colors on unsupported systems and reports clipboard failures. On Windows, long-pressing a link shows actions for the default browser. Removed a list entry that led to a missing haptics page.
  示例在不支持壁纸取色的系统上隐藏该选项，拷贝失败时显示原因。Windows 长按链接可选择用默认浏览器打开。列表已移除指向不存在的触感页的入口。
- Added a [resizable Windows demo](docs/guide/running-examples.md#windows). It shares the Android catalog pages, WebP images and font subsets. `:example-desktop:packageDistributionForCurrentOS` packages the app with its runtime.
  新增[可调整窗口大小的 Windows 示例](docs/zh_CN/guide/running-examples.md#windows)，与 Android 共用目录页面、WebP 图片和字体子集。`:example-desktop:packageDistributionForCurrentOS` 会将应用和运行时打包到同一目录。
- Slider ticks, sheet handles and menu scrollbars use continuous corners. Hold buttons also accept a sustained press of Enter or Space, and clickable list rows expose a hand cursor and keyboard activation.
  滑块刻度、面板抓手和菜单滚动条使用连续圆角。长按确认按钮支持按住回车或空格，可点击列表行默认提供手形光标与键盘焦点激活。
- Short notifications leave the rest of a desktop window interactive. Long menus and submenus scroll with the mouse wheel, and discrete mouse-wheel scrolling stops at bounds without rubber-band bounce or extra fling overshoot. Nested layers fade with blurred content. Dialogs and photo previews keep their last velocity after a reversal.
  桌面短提示只接收自身范围内的点击，长菜单和子菜单支持鼠标滚轮滚动，离散鼠标滚轮到边界即停且不触发橡皮筋或额外惯性过冲，模糊内容中的图层随正文淡出。对话框和照片查看器反向时接续上一帧的速度。
- Vertical sliders support volume controls. Color wells accept presets and pasted Android colors. Toasts can queue or offer undo. New controls cover partial selections, streamed text and long lists in sheets.
  新增竖向滑块、三态复选框、匀速文字和懒加载面板。选色器支持预设色和粘贴 Android 色值，提示条支持排队和撤销。
- Tab pages keep the background covered when switching across several tabs. The page behind a full-height sheet now scales as soon as the sheet opens. Popups with separate graphics contexts no longer borrow each other’s glass layers.
  跨标签切换时正文不再闪白。直接打开全屏面板时背景同步退后。不同窗口各自管理玻璃图层，避免关闭一个弹窗后另一个仍在使用已释放的图层。
- [Editable grids](docs/components/editable-grid.md) let people reorder and resize cards. [Guided actions](docs/components/guide-host.md) anchor each step to a control.
  [可编辑网格](docs/zh_CN/components/editable-grid.md)支持拖动排序和调整卡片列宽。[分步引导](docs/zh_CN/components/guide-host.md)把每一步提示放在对应控件旁。
- The navigation rail shares the tab bar’s moving indicator, glass lens and drag selection. A new `MochiTabItem` constructor accepts vector icons. Resizing moves the navigation controls without rebuilding the pages.
  常驻侧栏与底栏共用选中块和玻璃透镜，支持拖选。`MochiTabItem` 可传矢量图标。调整窗口宽度时，导航栏换位，正文保留原来的状态。
- [Integer fields](docs/components/int-field.md) validate a range. [Suggestion fields](docs/components/suggestion-field.md) support tap and keyboard selection. [Task progress cards](docs/components/task-progress-card.md) show progress and an optional action. [Marquee text](docs/components/marquee-text.md) scrolls only when a line overflows.
  [整数输入](docs/zh_CN/components/int-field.md)支持范围校验。[候选输入](docs/zh_CN/components/suggestion-field.md)支持点选和键盘选择。[任务进度卡](docs/zh_CN/components/task-progress-card.md)可放取消或重试操作。[跑马灯](docs/zh_CN/components/marquee-text.md)只在单行放不下时滚动。
- Disabled list controls now dim once. Long-press previews reserve space for the menu and photo caption. Empty and disabled menus no longer advertise a long-press action.
  列表行尾的禁用控件只减淡一次。长按预览为菜单和照片说明留出空间。停用或清空菜单后，读屏服务不再提示长按。
- Content changes retain the outgoing layer and its velocity when interrupted. Tab swipes can take over a transition in progress. Sheets and transient banners use the last drag samples when settling.
  内容切换中途折返时，退场内容沿用当前进度与速度。左右滑动可接管正在切换的标签页。面板和顶部提示条松手时计入最后一段拖动。
- [Wide screens](docs/guide/wide-screens.md) use a navigation rail from `600dp`. `MochiListDetailScaffold` shows two panes from `840dp`. Title scaffolds cap content at `640dp` and collapse large titles below `480dp` of window height.
  [宽屏](docs/zh_CN/guide/wide-screens.md)下，可用宽度达到 `600dp` 时标签骨架改用侧栏，达到 `840dp` 时 `MochiListDetailScaffold` 显示双栏。标题骨架默认限宽 `640dp`，窗口高度不足 `480dp` 时收起大标题。
- Sheets now have a width limit. Dialogs and menus adapt to short windows and the keyboard. The demo adds a [landscape page](example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/WideScreenPage.kt) and places related controls and previews side by side on wide screens.
  底部面板增加宽度上限，对话框和菜单按窗口高度与软键盘位置调整。示例新增[横屏与宽屏页](example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/WideScreenPage.kt)，宽屏下将相关控件与预览并排。
- Added state colors and `mochiPressIndication` for Foundation controls. See [Custom controls](docs/guide/custom-controls.md).
  手写控件可复用状态色和 `mochiPressIndication`，按钮与列表行示例见[手写组件指南](docs/zh_CN/guide/custom-controls.md)。
- Added solid surfaces, horizontal and vertical dividers, radio buttons, page tabs, navigation rails, tooltips and a log view. Linear progress supports an unknown total. Text fields expose errors to screen readers.
  新增实色容器、横竖分隔线、单选按钮、页内标签、常驻侧栏、工具提示和日志视图。普通线性进度条可表示总量未知，读屏服务可读取输入框错误。
- `dynamicMochiColorScheme()` reads Android 12+ system colors. The optional [migration bridge](docs/guide/material3.md) can copy Material 3 colors without changing the rest of the theme.
  `dynamicMochiColorScheme()` 直接读取 Android 12 及以上的系统配色。可选的[迁移模块](docs/zh_CN/guide/material3.md)可只转换 Material 3 配色，保留其他主题设置。
- Documented semantic versioning and the public API deprecation period in [Contributing](CONTRIBUTING.md).
  [贡献指南](CONTRIBUTING.md)写明语义化版本和公开 API 的废弃保留期。

## 0.5.0 — 2026-12-15

- Default frosted glass on API 29–32 now resamples the backdrop when the glass or its backdrop moves or scrolls.
  API 29–32 的默认毛玻璃在玻璃或背景移动、滚动时会重新取样，不再停在旧位置。
- Glass defaults to system blur on API 31–32 and quarter-resolution GLSL blur on API 29–30. Set `MochiGraphics.legacyFullLiquidGlass = true` for refraction and menu lenses. GLSL glass uses hardware buffers or a ready pixel pack buffer on hardware canvases.
  API 31–32 默认使用系统毛玻璃，API 29–30 默认将背景宽高各缩至约 1/4 后用 GLSL 模糊。设置 `MochiGraphics.legacyFullLiquidGlass = true` 可开启折射和菜单透镜。硬件画布通过硬件缓冲或已就绪的像素缓冲绘制 GLSL 玻璃。
- Hold buttons now require the full hold interval after an interrupted press, even when animations are disabled. Local themes and multiple windows share renderer lifetime management.
  长按确认按钮每次按下都重新计时，关闭动画不会提前确认。局部主题和多窗口按可见状态共用渲染器，最后一个宿主停止时释放资源。
- `MochiProgressiveImage` keeps the previous image visible while replacing it. Rapid changes no longer apply the previous image’s opacity to the next one.
  `MochiProgressiveImage` 切换图片时保留上一张作底图。快速换图时，新图不再沿用上一张的透明度。
- Empty sheet detents now select `Large`. Changes to the caller’s list no longer affect an open sheet.
  底部面板的档位列表为空时使用 `Large`。调用方改动原列表不再影响已打开的面板。
- AndroidX now renders metaballs, theme reveals, rounded shadows and the intensity field with GLSL on API 29–32 with OpenGL ES 3. API 29–30 also uses GLSL for content, backdrop and edge blur. API 31+ retains system blur, and API 33+ defaults to AGSL. On API 23–28, GLSL supports metaballs, rounded shadows and the intensity field without backdrop sampling.
  AndroidX 在支持 OpenGL ES 3 的 API 29–32 设备上用 GLSL 绘制融球、主题揭开、圆角阴影与强度滑块流光。API 29–30 还用 GLSL 实现内容、背景和边缘模糊。API 31+ 保留系统模糊，API 33+ 默认使用 AGSL。API 23–28 的 GLSL 支持无需背景取样的融球、圆角阴影和强度滑块流光。
- Added `MochiGraphics.glslEnabled` (default `true`) and `MochiGraphics.forceGlsl` (default `false`). The example includes a switch to compare GLSL and AGSL on API 33+. See [Android support](docs/guide/compatibility.md).
  新增 `MochiGraphics.glslEnabled`（默认 `true`）和 `MochiGraphics.forceGlsl`（默认 `false`）。示例可在 API 33+ 切换 GLSL 和 AGSL 做对照。详见 [Android 版本支持](docs/zh_CN/guide/compatibility.md)。
- Added the optional [`mochi-material3` module](docs/guide/material3.md). `MochiMaterialTheme` reads the host’s Material 3 colors, typography and shapes for a control or screen. Buttons, icon buttons, switches and standard sliders use Material 3 by default. Set `useMochiControls = true` for Mochi interactions. Glass and scroll-edge blur remain off unless enabled separately.
  新增可选模块 [`mochi-material3`](docs/zh_CN/guide/material3.md)。`MochiMaterialTheme` 让单个控件或页面沿用宿主的 Material 3 配色、字阶与形状。按钮、图标按钮、开关和普通滑块默认使用 Material 3 实现。设置 `useMochiControls = true` 可启用 Mochi 交互。玻璃和滚动边缘模糊默认关闭，需另行开启。
- In the default Material 3 bridge, clickable list rows use the host’s `LocalIndication`. Button slots pass the host’s content color and text style to Mochi text and icons. The bridge sets `LocalMochiReduceMotion` to `true` within its scope. With `useMochiControls = true` it preserves the parent’s setting.
  默认桥接时，可点击的列表行沿用宿主的 `LocalIndication`。按钮插槽将宿主内容色和文字样式传给 Mochi 文字与图标。桥接范围内的 `LocalMochiReduceMotion` 默认为 `true`，启用 `useMochiControls` 时保留上层设置。
- Reverted the vector connections added in 0.4.1. With shaders disabled or at graphics level `Mid`, metaballs and shared toolbar buttons draw separate G2 shapes. Glass groups and menus omit the connecting necks. Menu timing is unchanged.
  撤回 0.4.1 加入的矢量连接。着色器不可用或选择 `Mid` 档时，融球和共享顶栏按钮分别绘制各自的 G2 轮廓，玻璃组和菜单不再绘制连接部分。菜单开合时长保持不变。
- `mochi-compose`, `mochi-icons`, `mochi-ios` and `mochi-nothing` now build for Android and desktop JVM (Skiko). AndroidX keeps `minSdk` 23. The KMP release will keep the existing `io.github.feice11` module coordinates.
  `mochi-compose`、`mochi-icons`、`mochi-ios` 和 `mochi-nothing` 新增 desktop JVM（Skiko）目标。AndroidX 的 `minSdk` 仍为 23。KMP 版本发布后沿用原有的 `io.github.feice11` 模块坐标。
- Added SkSL shaders for glass, metaballs, menu lenses and shadows, plus Skia blur and theme reveals.
  Skiko 用 SkSL 绘制玻璃、融球、菜单透镜和阴影，用 Skia 实现模糊和主题揭开。
- Removed the Hiro example and integration guide.
  移除 Hiro 示例与接入指南。

## 0.4.1 — 2026-12-14

### Changed / 改动

- Dropdown menus, submenus and `MochiContextMenu` open and close on a fixed timeline again: 450 ms to open and 500 ms to close. The platter, corner and droplet springs are computed from elapsed time on one clock, instead of the separate `MochiSpringState` springs used in 0.4.0. Corners start settling 70 ms after opening begins, and on close the labels blur and fade within the first 100 ms.
  选择列表、二级菜单和 `MochiContextMenu` 恢复固定时长的开合：打开 450 毫秒，收起 500 毫秒。托盘、圆角和水滴的弹簧按经过的时间在同一个时钟上计算，不再使用 0.4.0 中各自独立的 `MochiSpringState` 弹簧。圆角在打开 70 毫秒后开始收紧，收起时文字在前 100 毫秒内模糊淡出。
- Interrupting a menu keeps its shape. Closing during the opening starts from the current shape, and reopening during the closing continues from the opening moment with the same shape. The context menu preview, reaction accessory, background blur and action menu follow the same clock.
  菜单开合中途被打断时形状不跳。打开途中收起会从当前形状开始收，收起途中重新打开会从形状相同的打开时刻接着走。长按预览卡片、表情回应条、背景模糊和操作菜单共用这个时钟。
- Without AGSL shaders (Android 12 and below, or graphics level `Mid`), `drawMochiMetaball` now draws a vector neck between the two G2 shapes instead of two separate shapes. Two-color necks blend across the facing edges, and translucent fills do not darken where they overlap. Shared navigation bar items connect the same way during transitions. Set `fuse` to zero to turn the connection off.
  没有 AGSL 着色器时（Android 12 及以下，或图形档位 `Mid`），`drawMochiMetaball` 在两块 G2 形状之间画矢量连接，不再是两块分开的形状。双色连接沿相对的边过渡颜色，半透明填充在交叠处不会加深。共享导航栏项在转场中也同样连接。把 `fuse` 设为 0 可关闭连接。
- On Android 12, glass blobs, `MochiGlassGroup` and glass menus clip the system blur to one merged vector outline that includes the necks, instead of drawing each piece as a separate glass. `MochiGlassGroup` keeps the same outline when it falls back to a solid fill. Detached glass menus connect to the trigger without drawing over it.
  Android 12 上，玻璃融合块、`MochiGlassGroup` 和玻璃菜单按包含连接部分的同一条矢量轮廓裁剪系统模糊，不再每块单独画一块玻璃。`MochiGlassGroup` 回退为纯色时也保留这条轮廓。分离式玻璃菜单与按钮之间有连接，但不会盖住按钮。

### Docs and demo / 文档与示例

- Rewrote the documentation and demo app text as more direct descriptions. The demo photos are replaced with CC0 food and animal photos, and the demo credits N.F for the English and Spanish translations.
  文档与示例应用文案改写为更直接的说明，示例配图换成 CC0 美食与动物照片，示例加入英文和西班牙文翻译贡献者 N.F 的鸣谢。

## 0.4.0 — 2026-12-14

### Breaking / 不兼容

- Removed the experimental `ui.feice.mochi.effect.hdr` package (`MochiEdgeGlow`, `MochiHdrPalette`, `HdrBrush`) and `ui.feice.mochi.theme.MochiHdr`.
  移除实验性的 `ui.feice.mochi.effect.hdr` 包（`MochiEdgeGlow`、`MochiHdrPalette`、`HdrBrush`）与 `ui.feice.mochi.theme.MochiHdr`。
- `MochiListRow`, `MochiListPickerRow`, `MochiListDisclosure`, and `MochiSelectableRow` now default `leadingStyle` to `MochiListLeadingStyle.Symbol` (previously `MochiListLeadingStyle.Tile` on `MochiListRow` and `MochiListPickerRow`, with `leadingStyle` and `leadingSize` newly exposed on `MochiListDisclosure` and `MochiSelectableRow`). Plain text rows (`leading = null`) are unaffected; callers passing colored icon tiles, avatars, or custom-sized boxes in `leading` without an explicit `leadingStyle` should pass `leadingStyle = MochiListLeadingStyle.Tile` (and can use `MochiListIconTile` for `28.dp` G2 continuous-corner tiles).
  `MochiListRow`、`MochiListPickerRow`、`MochiListDisclosure` 与 `MochiSelectableRow` 的 `leadingStyle` 默认值统一调整为 `MochiListLeadingStyle.Symbol`（此前 `MochiListRow` 与 `MochiListPickerRow` 默认为 `Tile`，同时为 `MochiListDisclosure` 与 `MochiSelectableRow` 补齐 `leadingStyle` 与 `leadingSize` 参数）。不传 `leading` 的纯文字行不受影响；向 `leading` 传入彩色图标块、头像或自定义尺寸块且未显式指定 `leadingStyle` 的调用方，请补充 `leadingStyle = MochiListLeadingStyle.Tile`（系统级目录可搭配 `MochiListIconTile` 绘制 `28.dp` G2 连续圆角图标块）。

### New and changed / 新增与改动

- Icons (`mochi-icons`): migrated the primary vector set to Lucide `1.86.0` (2,170 icons at `1.5dp` base stroke width across `Outline`, curated even-odd `Filled`, and `Sharp` styles) via `MochiLucide`, `MochiLucideIcon`, `rememberMochiLucideIcon`, and `MochiLucideDefaults`. Legacy `MochiIonicon` / `MochiIonicons` declarations remain supported via built-in compatibility aliases.
  图标模块（`mochi-icons`）：主矢量图标集迁移至 Lucide `1.86.0`（共 2,170 个 `1.5dp` 基准线宽图标，支持 `Outline` 描边、镂空精修 `Filled` 实心与 `Sharp` 方角样式），新增 `MochiLucide`、`MochiLucideIcon`、`rememberMochiLucideIcon` 与 `MochiLucideDefaults`；原有 `MochiIonicon` / `MochiIonicons` 通过内置兼容别名完整保留。
- Added the shared spring state `MochiSpringState` for interruptible movement, gesture handoff and press pulses. Shared toolbar controls follow one another during navigation. Selection menus use independent springs for the platter, corners and droplet.
  新增 `MochiSpringState`，支持可打断的位移、手势交接与按压回弹。共享顶栏控件在转场中相互跟随，选择列表的托盘、圆角和水滴分别响应。
- Metaballs and carousel pages keep continuous corners in motion. Lifted list rows, selection previews, sidebar panels and navigation scrims now use the same G2 geometry.
  融球形变和轮播滑动全程保持连续圆角。列表拖动、选择框预览、侧栏与导航遮罩同步使用 G2 轮廓。
- An inward fling after overscroll travels the visible stretch and continues into the list. Subpixel rounding during normal scrolling no longer triggers a bounce.
  越界后反向甩动按可见拉伸距离回收并继续滚动，修复亚像素舍入误差触发回弹导致列表截停的问题。
- Added in-app browser sheets, share sheets and selection frames, plus new ways to configure the appearance and motion of overlays.
  新增应用内浏览器面板、分享面板和选择框，扩展浮层的外观与动效配置。
- Charts, symbol effects, and scroll effects: added `MochiBarChart`, `MochiLineChart`, and `MochiSectorChart` (`ui.feice.mochi.chart`), SF Symbols-style discrete/indefinite icon effects `MochiSymbol`, `MochiSymbolVisibility`, `MochiVariableColorSymbol`, and `Modifier.mochiSymbolEffect` (`ui.feice.mochi.effect.symbol`), and `Modifier.mochiScrollIndicator`, `Modifier.mochiScrollTransition` (`MochiScrollTransitions`), `MochiStretchyHeader`, and `Modifier.mochiVelocityBlur` (`ui.feice.mochi.effect.scroll`).
  图表、符号效果与滚动效果：新增柱状图 `MochiBarChart`、折线图 `MochiLineChart` 与环形饼图 `MochiSectorChart`（`ui.feice.mochi.chart`），新增图标离散与持续状态动效 `MochiSymbol`、`MochiSymbolVisibility`、`MochiVariableColorSymbol` 与 `Modifier.mochiSymbolEffect`（`ui.feice.mochi.effect.symbol`），以及自动隐藏可抓握滚动指示器 `Modifier.mochiScrollIndicator`、视口边缘滚动过渡 `Modifier.mochiScrollTransition`（`MochiScrollTransitions`）、弹性拉伸头图 `MochiStretchyHeader` 与速度感应运动模糊 `Modifier.mochiVelocityBlur`（`ui.feice.mochi.effect.scroll`）。
- Buttons, lists, and page layout: added `MochiHeroIconButton` (`64.dp` circular primary action button with `MochiButtonDefaults.heroBehavior()`), `MochiFloatingActionButton` (`56.dp` floating circular primary button that tints live `LocalMochiBackdrop` liquid glass with `mochiNavOccluder()` and falls back to an elevated-shadow solid circle), icon and glyph size tiers on `MochiButtonDefaults` (`IconSizeSmall = 36.dp` with `44.dp` touch-bounds expansion, `IconSize = 48.dp`, `FloatingActionSize = 56.dp`, `IconSizeLarge = 64.dp`, `IconSizeHero = 72.dp`, plus `IconGlyphSmall`, `IconGlyphMedium`, `IconGlyphFloating`, `IconGlyphLarge`, `IconGlyphHero`), `MochiListIconTile`, and page-level layout tokens on `MochiDefaults` (`PageHorizontalPadding = 16.dp`, `SectionSpacing = 28.dp`, `StageSpacing = 36.dp`).
  按钮、列表与页面排版：新增页面主操作大圆按钮 `MochiHeroIconButton`（默认 `64.dp` 正圆与 `MochiButtonDefaults.heroBehavior()` 手感）、悬浮主操作按钮 `MochiFloatingActionButton`（默认 `56.dp` 正圆，接入实时 `LocalMochiBackdrop` 染色液态玻璃与 `mochiNavOccluder()`，纯色模式下自动回落为带柔和浮起双层阴影的实色圆钮）、`MochiButtonDefaults` 纯图标尺寸与推荐内部图标字号档位（`IconSizeSmall = 36.dp` 自动外扩 `44.dp` 热区、`IconSize = 48.dp`、`FloatingActionSize = 56.dp`、`IconSizeLarge = 64.dp`、`IconSizeHero = 72.dp` 及 `IconGlyphSmall/Medium/Floating/Large/Hero`）、`MochiListIconTile`，以及与列表包解耦的 `MochiDefaults` 页面级排版令牌（`PageHorizontalPadding = 16.dp`、`SectionSpacing = 28.dp`、`StageSpacing = 36.dp`）。
- The demo now offers English, Spanish and Simplified Chinese, a grid or list catalog, and search across components, examples and settings. Shared controls use the selected locale for their text and accessibility labels.
  示例应用现支持英语、西班牙语和简体中文，可切换网格和列表目录，并搜索组件、示例和设置。共享控件的界面文字与无障碍标签会跟随所选语言。
- Shapes and morphing: `MochiExpressiveShapes` adds all 35 Material 3 Expressive normalized polygons plus 5 Mochi extensions (`Squircle`, `Hexagon`, `Octagon`, `Shield`, `Drop`) with bilingual keyword search (`search`, `searchCorners`, `byId`) and zero `material3` dependency. `MochiPolygon` implements `Shape` directly with 0.5px quantized LRU caching and custom builders (`circle`, `regular`, `star`, `pill`, `vertices`); `MochiShapeMorph`, `rememberMochiMorphShape`, `rememberMochiInteractivePolygonShape`, and `rememberMochiAnimatedCornerShape` provide interruptible spring morphing with overshoot protection, paired with `MochiMorphIndicator` / `MochiContainedMorphIndicator` and `MochiMorphBox`.
  形状与变形：在不依赖 `material3` 的前提下新增 `MochiExpressiveShapes`（完整收录 35 种 Material 3 Expressive 归一化多边形与 `Squircle`、`Hexagon`、`Octagon`、`Shield`、`Drop` 5 种扩展形状），支持中英文关键词分档检索（`search`、`searchCorners`、`byId`）。`MochiPolygon` 直接实现 `Shape` 并内置 `0.5px` 量化 LRU 缓存与自定义工厂（`circle`、`regular`、`star`、`pill`、`vertices`）；`MochiShapeMorph`、`rememberMochiMorphShape`、`rememberMochiInteractivePolygonShape` 与 `rememberMochiAnimatedCornerShape` 提供带弹簧过冲保护的可打断连续变形，并配套新增 `MochiMorphIndicator` / `MochiContainedMorphIndicator` 与 `MochiMorphBox`。
- Glass and liquid thumbs: `MochiGlassStyle.Frosted` blurs the backdrop (`22..30pt`) with a high-saturation `CoreMaterial` face matrix while disabling edge lens refraction, backdrop filtering, ring shadows, and key/fill rim lighting (retaining `@2` diffuse highlights and large-surface drop shadows). Heavily blurred glass (large panels and `Frosted`) records backdrop level 0 at a coarser resolution when no sampling path reads the finest levels, cutting backdrop and pyramid pixels to roughly a quarter with identical blur radius. Added `LocalMochiLiquidThumbs` (enabled by default in `MochiIosTheme` without high contrast) so `MochiStepSlider` and `MochiIntensitySlider` refract their tracks while pressed on Android 13+. Fixed navigation transitions showing a stale glass backdrop after scrolling by invalidating the rest snapshot when the backdrop re-records or a list scrolls.
  液态玻璃与折射拇指：新增毛玻璃样式 `MochiGlassStyle.Frosted`（按 `22..30pt` 模糊背景并应用高饱和 `CoreMaterial` 面色矩阵，关闭边缘透镜折射、背景滤镜、内环阴影与主辅描边亮边，保留 `@2` 漫反射高光与大表面外投影）。重度模糊玻璃（大面板与 `Frosted`）在不读取最细层级时按更粗分辨率录制第 0 级背景，背景与模糊金字塔像素量降至约四分之一且模糊半径不变。新增 `LocalMochiLiquidThumbs`（`MochiIosTheme` 非高对比模式下默认启用），使 `MochiStepSlider` 与 `MochiIntensitySlider` 在 Android 13+ 按住时实时折射下方轨道。修复滚动后触发页面转场时上一页玻璃背景错位的问题（来源重录或列表滚动后立即作废静止快照）。
- Scroll edge and blur: `MochiTopBarStyle` (`Frosted`, `GradientBlur`, `SolidFade`, `TranslucentFade`), `MochiScrollEdge.of(style)` (`Default` `blur = 22.dp`), and `LocalMochiFloatingTopBarControls` configure top-bar chrome, with `softness`, `inset`, `softnessBottom`, and `insetBottom` parameters. `GradientBlur` uses multi-band isotropic pyramid variable-radius blur on Android 13+ (`softness = 28.dp`, `inset = 3.dp`, `blur = 8.dp`, `fill = 0.55f` / `0.50f`, `extent = 24.dp`), while Android 12–12L (`API 31–32`) renders both `Frosted` and `GradientBlur` (plus `mochiProgressiveBlur`) via downsampled or gradient-masked `RenderEffect` blur (falling back to `SolidFade` only on Android 11 and below).
  滚动边缘与模糊：新增 `MochiTopBarStyle`（`Frosted`、`GradientBlur`、`SolidFade`、`TranslucentFade`）、`MochiScrollEdge.of(style)`（`Default` 默认 `blur = 22.dp`）与顶栏仅悬浮控件开关 `LocalMochiFloatingTopBarControls`，并补充 `softness`、`inset`、`softnessBottom`、`insetBottom` 参数。`GradientBlur` 在 Android 13+ 采用多频段高斯金字塔空间变半径模糊（`softness = 28.dp`、`inset = 3.dp`、`blur = 8.dp`、页面底色 `0.55f` / `0.50f`、`extent = 24.dp`）；Android 12–12L（API 31–32）对 `Frosted`、`GradientBlur` 与 `mochiProgressiveBlur` 均支持降采样或渐变遮罩 `RenderEffect` 硬件模糊，仅 Android 11 及以下回退至 `SolidFade`。
- Menus: `MochiItem` adds `divider`, `submenu`, `checked`, `onClick`, and `panel`; `MochiContextMenu` adds `accessory` (for example a reaction bar on the opposite side of a message bubble) and makes `onItemClick` optional. `MochiContextMenu` opens and closes with the detached FlClash-fitted morph and metaball engine, and submenus / custom panels expand from the triggering row as a stacked card with metaball morph while scaling the parent menu down by `6%` and dimming it by `5%`. Fixed swallowed taps during submenu transitions and double jumps on the lifted preview card.
  菜单：`MochiItem` 新增 `divider`、`submenu`、`checked`、`onClick` 与 `panel`；`MochiContextMenu` 新增卡片对侧附件插槽 `accessory`（如消息气泡上方的表情回应条），并将 `onItemClick` 设为可选。上下文菜单统一采用分离式 FlClash 弹簧曲线与融球开合；二级子菜单与自定义二级面板从触发行以水滴融球动画展开为独立叠层卡片（父菜单缩小 `6%` 并压暗 `5%`）。修复子菜单过渡期间吞点击及预览卡片展开时二次跳动的问题。
- Navigation: shared toolbars hand off pressed glass bar buttons from their live pressed scale and offset instead of snapping back first, and morph single bar buttons into/out of `MochiBarGroup` capsules with liquid metaball coalescence and capillary pinch-off. Side pushes inside `MochiSheet` retain rounded transition outlines without dimming the underlying sheet page. Fixed newly created top-bar buttons losing their glass backgrounds when a shared-toolbar transition finishes.
  导航：共享顶栏直接从玻璃栏按钮按下时的实时缩放与偏移接手过渡，并支持单个顶栏按钮与 `MochiBarGroup` 胶囊之间的水滴融球汇合与毛细断颈分裂过渡。`MochiSheet` 内部侧推子页时不再重复压暗下层面板页，仅保留圆角轮廓。修复新创建的顶栏按钮在共享顶栏转场结束后丢失玻璃背景的问题。
- Inputs and search: `MochiSearchBar` adds `height` (`MochiSearchToolbar` switches to `44.dp` alongside bar buttons so top and bottom edges align); `MochiTextField` adds `onRevealChange` and `onFocusChange`.
  输入与搜索：`MochiSearchBar` 新增 `height` 参数（`MochiSearchToolbar` 两侧配有栏按钮时自动采用 `44.dp` 与按钮上下对齐）；`MochiTextField` 新增 `onRevealChange` 与 `onFocusChange` 回调。
- Added bilingual spring and integration guides, lint checks for Compose usage and automated validation of local documentation links.
  补充中英文弹簧与接入规范，新增 Compose 使用检查与文档本地链接校验。

## 0.3.0 — 2026-11-18

A new liquid glass engine (Beta), motion tiers shared by every component, the iOS 27 top bar, and many choreography fixes. Read **Breaking** first when upgrading from 0.2.0.
新的液态玻璃引擎（Beta）、所有组件共用的动效档位、iOS 27 顶栏，以及一批组件配合的修正。从 0.2.0 升级请先看「不兼容」。

### Breaking / 不兼容

- The glass engine is replaced. Mochi glass (`MochiGlassLook`, the per-field parameters) and the shelved iOS 26 / 27 liquid glass (`MochiLiquidGlass`, `MochiLiquidGlassRecipe`, `@ShelvedLiquidGlassApi`, mochi-ios `IosGlass`, `IosGlass26`, `IosGlass27`, `IosGlassStyle`, `iosLiquidMaterials(…)`) are removed. `MochiGlassMaterial` is gone: `MochiMaterials` fields, `MochiTabBar(material)`, `MochiGlassSurface`, `MochiGlassCapsule` and `MochiGlassBlobs` take `MochiGlass?`. Migrate with `mochiGlassMaterials()` or `iosMaterials(glass, blur)`.
  玻璃引擎整体替换。麻薯玻璃（`MochiGlassLook`、逐项参数）和已搁置的 iOS 26 / 27 液态玻璃（`MochiLiquidGlass`、`MochiLiquidGlassRecipe`、`@ShelvedLiquidGlassApi`、mochi-ios 的 `IosGlass`、`IosGlass26`、`IosGlass27`、`IosGlassStyle`、`iosLiquidMaterials(…)`）都删除了。`MochiGlassMaterial` 不再存在：`MochiMaterials` 的字段、`MochiTabBar(material)`、`MochiGlassSurface`、`MochiGlassCapsule`、`MochiGlassBlobs` 改为接受 `MochiGlass?`。迁移用 `mochiGlassMaterials()` 或 `iosMaterials(glass, blur)`。
- `iosMaterials(isDark, glass, blur, themeAccent)` is now `iosMaterials(glass, blur, glassMaterial)`; the shade follows the theme and the accent no longer needs a flag.
  `iosMaterials(isDark, glass, blur, themeAccent)` 改为 `iosMaterials(glass, blur, glassMaterial)`：明暗跟主题走，强调色不再需要开关。
- The top bar's scroll edge follows iOS 27 in every appearance: once content scrolls under the bar, the whole bar area is evenly blurred (no longer a progressive blur), covered with a translucent page background, cut off hard at the bar's bottom edge, with a very faint hairline (10% black in light, 12% white in dark, 0.5dp and at least 1 pixel). The bar's text no longer changes color (`MochiScrollEdgeTone` stays; `darkText` is always null). The values are estimated from iOS 27 screenshots. `MochiScrollEdge` is now `MochiScrollEdge(blur = 16.dp, fill = 0.78f, fillDark = 0.72f)` with `MochiScrollEdge.Default`; `MochiScrollEdgeSide`, `MochiScrollEdgeLevel` and mochi-ios `IosScrollEdge` are removed.
  顶栏滚动边缘在所有外观下改成 iOS 27 的样子：内容滚进栏下面后，栏的整块区域均匀模糊（不再是渐进模糊），上面盖半透明的页面底色，到栏下沿硬截断，下沿一条很淡的细线（浅色 10% 黑、深色 12% 白，0.5dp 至少 1 像素）。栏上文字不再换色（`MochiScrollEdgeTone` 保留，`darkText` 恒为 null）。数值是对着 iOS 27 截图估的。`MochiScrollEdge` 改为 `MochiScrollEdge(blur = 16.dp, fill = 0.78f, fillDark = 0.72f)`，有 `MochiScrollEdge.Default`；`MochiScrollEdgeSide`、`MochiScrollEdgeLevel`、mochi-ios 的 `IosScrollEdge` 已删除。
- `MochiMaterials.scrollEdge` and `mochiGlassMaterials(scrollEdge)` default to `MochiScrollEdge.Default` (previously null). With null or on Android 12 and below there is no blur and the bar background is nearly opaque (0.94), with the same hard edge and hairline. Bottom bars (`mochiScrollEdgeFade(bottom = true)`) are only a page-background gradient.
  `MochiMaterials.scrollEdge`、`mochiGlassMaterials(scrollEdge)` 默认改为 `MochiScrollEdge.Default`（以前是 null）。null 或 Android 12 及以下栏下不模糊，底色 0.94 几乎不透明，同样硬边加细线。底栏（`mochiScrollEdgeFade(bottom = true)`）只是页面底色的渐变遮罩。
- `mochiFadeMask` / `mochiScrollFadeMask` only fade and no longer blur progressively in the iOS appearance; use the new `Modifier.mochiProgressiveBlur` where you want that.
  `mochiFadeMask` / `mochiScrollFadeMask` 只渐隐，不再在 iOS 外观下自动渐进模糊；需要时改用新增的 `Modifier.mochiProgressiveBlur`。
- Removed `MochiPeerTransition`, `MochiPeerTransitionSpec` and `MochiPeerTransitionStyle`. `MochiTabScaffold` still provides depth transitions and swipe between tabs.
  移除 `MochiPeerTransition`、`MochiPeerTransitionSpec` 和 `MochiPeerTransitionStyle`。`MochiTabScaffold` 继续提供标签页景深切换与左右滑动切换。

### Liquid glass (Beta) / 液态玻璃（Beta）

- New `MochiGlass(style, tint, adaptive, spacing, fallback)`: an AGSL port of the liquid.refract.im WebGL liquid glass (supercircle SDF with smooth union, 13-tap blur pyramid, inner and outer refraction, backdrop filter, face matrix, edge bleed, drop and ring shadows, key/fill and diffuse highlights, tint, press matrix and glow, adaptive light/dark). Parameters follow the glass size; styles `MochiGlassStyle.Regular` / `Thick`, presets `MochiGlassDefaults.Regular`, `Thick`, `TintedBlue`. `LocalMochiGlassDark` gives the shade on the glass. Full effect on Android 13+, system blur with the face matrix on Android 12, a solid color below. See [Theme › Materials](docs/guide/theme.md).
  新增 `MochiGlass(style, tint, adaptive, spacing, fallback)`：liquid.refract.im 的 WebGL 液态玻璃的 AGSL 移植（超圆距离场和光滑并集、13 点模糊金字塔、内外折射、背景滤镜、面色矩阵、边缘渗色、投影和环形阴影、key/fill 和漫反射高光、染色、按压矩阵和光晕、自适应明暗）。参数随尺寸变化；样式 `MochiGlassStyle.Regular` / `Thick`，预设 `MochiGlassDefaults.Regular`、`Thick`、`TintedBlue`。`LocalMochiGlassDark` 给出玻璃上的明暗。Android 13+ 完整效果，Android 12 是系统模糊加面色矩阵，更低画纯色。见 [主题 › 材质](docs/zh_CN/guide/theme.md)。
- `mochiGlassMaterials(glass, menu, scrollEdge)`: bars, controls and sheets use `glass`, menus and alerts the denser `menu` (`Thick` by default).
  `mochiGlassMaterials(glass, menu, scrollEdge)`：栏、控件、面板用 `glass`，选择列表和警告框用更实的 `menu`（默认 `Thick`）。
- New `MochiGlassGroup` / `rememberMochiGlassGroupState` / `Modifier.mochiGlassItem`: a glass container with sprung pieces, `bloom` (recorded SwiftUI glassEffectID trajectories with content blur), `pop`, `appear` / `hide` and `press`; `MochiGlassSpring` replaces the default springs per item.
  新增 `MochiGlassGroup` / `rememberMochiGlassGroupState` / `Modifier.mochiGlassItem`：玻璃容器，块的位置尺寸有弹簧，`bloom`（录下的 SwiftUI glassEffectID 轨迹，带内容模糊）、`pop`、`appear` / `hide`、`press`；`MochiGlassSpring` 可以逐块换弹簧。
- `MochiGlassContent.label / secondary / separator(dark)`: text colors on glass (black 86% / 50% / 10% on light glass, white 94% / 58% / 14% on dark glass). Untinted glass provides `label` as `LocalContentColor`. Menus, alerts and sheets follow the theme shade instead of flipping with the backdrop; glass menus drop the extra metaball shadow.
  `MochiGlassContent.label / secondary / separator(dark)`：玻璃上的字色（浅玻璃黑 86% / 50% / 10%，深玻璃白 94% / 58% / 14%）。没染色的玻璃把 `label` 作为 `LocalContentColor`。菜单、警告框、面板跟主题明暗，不再按背后亮度翻转；玻璃菜单去掉多叠的融球阴影。
- Liquid glass is labeled Beta: its look, performance and API may change in minor releases. Blur is not affected.
  液态玻璃标为 Beta：外观、性能和 API 可能在小版本里调整。模糊不受影响。

### New / 新增

- `MochiMotionTokens` (Page, Present, Pop, Control, Settle, Bounce, PressDown / PressRelease, Fade / FadeOut) and `MochiTransition` / `ProvideMochiTransition`. Library components pick springs from these tiers instead of hard-coding parameters. The design principles add a Choreography section.
  编排档位 `MochiMotionTokens`（Page、Present、Pop、Control、Settle、Bounce、PressDown / PressRelease、Fade / FadeOut）和 `MochiTransition` / `ProvideMochiTransition`。库内组件从档位取弹簧，不再手写参数。设计规范新增「编排」一节。
- `LocalMochiReduceMotion` / `mochiReduceMotion()`: content transitions, streaming text, menus and popovers settle at once when the app asks for reduced motion.
  `LocalMochiReduceMotion` / `mochiReduceMotion()`：应用要求减弱动态效果时，内容变换、流式文字、菜单和弹出框直接到位。
- `MochiFlyInText` for streaming text (speech transcripts, streamed answers): new characters fly in like a soft paper strip and land with a small jelly bounce, replaced ones back away and fade; optional `motionBlur`.
  `MochiFlyInText`，给流式文字用（语音转写、逐字吐出的回答）：新字像软纸带一样飞进来、落定时带一点果冻回弹，被换掉的字退开淡出；可选 `motionBlur`。
- `MochiBlurTransitions.Depth` and `Subtle` (many pieces of text changing together as the user types); `MochiBlurTransition` gains `exitScale`.
  `MochiBlurTransitions.Depth` 和 `Subtle`（一屏里很多文字跟着打字一起换）；`MochiBlurTransition` 新增 `exitScale`。
- `MochiSheetScaffold(header, …)`: the header floats over the content, which scrolls underneath with the same even blur, translucent sheet background and hairline as the top bar. `MochiColorPicker` uses it. See [Sheet](docs/components/sheet.md).
  `MochiSheetScaffold(header, …)`：头部浮在正文上，正文从下面滚过，滚动后头部是和顶栏同一套的均匀模糊、半透明底色和细线。`MochiColorPicker` 已改用它。见 [底部面板](docs/zh_CN/components/sheet.md)。
- `Modifier.mochiProgressiveBlur(edges, blur, amount)` (Android 13+): a blur that grows toward the edge; no library bar uses it.
  `Modifier.mochiProgressiveBlur(edges, blur, amount)`（Android 13+）：越靠边越糊的模糊；库里的栏不用它。
- `MochiRadialMenu`, `MochiDownloadButton` (App Store style), and `MochiNavSpec.sourceScrim` for one-shot transitions (black 36% light / 60% dark).
  新增 `MochiRadialMenu`、`MochiDownloadButton`（App Store 式），一镜到底的背景压暗 `MochiNavSpec.sourceScrim`（浅色 36%、深色 60% 黑）。
- `MochiDropdown(buttonCornerRadius)` (capsule by default) so the button can match neighbouring rounded rectangles; `MochiDropdownBehavior.liquidCover` (default true): set false to keep the detached menu style on glass, as `MochiListPickerRow` does.
  `MochiDropdown(buttonCornerRadius)`（默认胶囊），按钮可以和旁边的圆角方块同形；`MochiDropdownBehavior.liquidCover`（默认 true）：设为 false 时玻璃主题下也保持分离式菜单，`MochiListPickerRow` 就是这样。

### Changes / 改动

- `MochiDialog` buttons: press any button and slide between them to select, release to confirm; sliding out cancels. Buttons and the card no longer deform with the finger.
  `MochiDialog` 底部按钮改为滑选：按住任一按钮后在按钮间滑动选择，松手确认，滑出按钮区松手取消。按钮和卡片不再跟手形变。
- `MochiTitleBarDefaults.Height` is 50dp (was 56dp) and `ContentLift` 3dp (was 6dp): the bar is 6dp shorter while buttons and title stay at the same place below the status bar.
  `MochiTitleBarDefaults.Height` 改为 50dp（原 56dp），`ContentLift` 改为 3dp（原 6dp）：顶栏矮 6dp，按钮和标题离状态栏的位置不变。
- `MochiShadows.floating` is darker and shared by menus, popovers, alerts and the sidebar; dropdown, context menu and popover shadows only appear as they open, never on the held entry. Solid selection menus use a white background in light mode.
  `MochiShadows.floating` 加深，菜单、气泡、弹窗、侧边栏共用；下拉菜单、上下文菜单、气泡的阴影只跟着展开出现，按住的入口不带影子。浅色模式下纯色选择列表用白底。
- The iOS and Nothing appearances default to Mochi typography.
  iOS 和 Nothing 外观默认使用 Mochi 的字体与字重。

### Fixes / 修复

- Choreography: `MochiSheet` follows the keyboard and fling-to-close keeps the finger's velocity; focused fields scroll together with the keyboard; tab switches move the lens and the page together; one-shot transitions cross-fade on a short clock when closing; large titles snap during the fling; reversing a page transition keeps its velocity; dialog cards, menu dimming and the search bar's cancel button fade on short slices; menus and popovers wait for the first frame; flinging a toast away keeps its velocity.
  组件配合：`MochiSheet` 跟随键盘，甩动关闭接手指速度；输入框聚焦时和键盘同时滚动；切标签时透镜和页面同时起步；一镜到底关闭时交叉淡化改用独立短时钟；大标题在惯性阶段吸附；页面转场中途掉头保留速度；对话框卡片、菜单压暗、搜索栏取消按钮改用短时淡入淡出；菜单和弹出框等首帧排好再动；Toast 甩走接手指速度。
- Selection menus: the entry capsule keeps its rounded corners through the whole open / close morph instead of squaring off and looking clipped (most visible with solid menus).
  选择列表：展开、收起变形全程入口保持胶囊圆角，不再变方、看起来像被裁切（纯色最明显）。
- Lazy list sections (`mochiListSection`) no longer show missing rows for a few frames when their data arrives during a page transition.
  懒加载分组（`mochiListSection`）在页面转场途中数据到达时，不再有几帧行是空的。
- Menu overlays no longer stretch a wrap-content window (such as an input method window) to full screen.
  菜单浮层不再把按内容收高的窗口（比如输入法窗口）撑成整屏。
- Dialog input pauses caret drawing while the dialog moves. Side pushes keep a page-local G2 clip; one-shot transitions record the moving page only while a visible glass bar samples it.
  弹窗形变期间暂停绘制输入光标。侧推保留页面坐标里的 G2 裁切；一镜到底只在可见的玻璃栏需要取样时录制变形中的页面。

### Demo and build / 演示与构建

- Demo: new pages for avatars, calendar, carousel, color picker, gauges, index bar, list editing, pull to refresh and toolbars; Theme › Materials switches liquid glass (with a Beta warning), picks a preset and opens a showcase of glass scenes; the Vibrancy page is a side-by-side comparison on one photo (the stock video and portrait photos are removed); onboarding can be reopened from the Theme tab.
  演示：新增头像、日历、轮播、颜色选择、仪表、字母索引、列表编辑、下拉刷新、工具栏页面；主题 › 材质里开关液态玻璃（开启前有 Beta 提示）、选预设、进入玻璃场景展示；混合字页改为同一张照片上的左右对照（去掉素材视频和竖版照片）；引导可从「主题」页重新打开。
- Build: public API snapshots (`<module>/api/*.api`, binary-compatibility-validator) checked by CI; the publish workflow requires a changelog section for the version and attaches the demo APK to a GitHub release.
  构建：公开 API 快照（`<模块>/api/*.api`，binary-compatibility-validator），CI 检查；发布工作流要求更新日志里有对应版本的段落，并把演示 APK 附到 GitHub Release。

## 0.2.0 — 2026-10-27

### Maven Central, shadow levels, selection cards / Maven Central、阴影档位、选择卡片

- **Breaking (coordinates):** the library is published to Maven Central as `io.github.feice11:mochi-compose`, together with `mochi-icons`, `mochi-ios` and `mochi-nothing` (the two appearance modules were not published before). No extra repository is needed. Package names stay `ui.feice.mochi`. Old 0.1.x versions remain on JitPack.
  **不兼容（坐标）：** 库改发 Maven Central，坐标 `io.github.feice11:mochi-compose`，`mochi-icons`、`mochi-ios`、`mochi-nothing` 一起发（两个外观模块以前没发布）。不用再加仓库。包名仍是 `ui.feice.mochi`。0.1.x 旧版本留在 JitPack。
- `MochiTheme(shadows = …)` and `MochiTheme.shadows`: a shadow level table (`MochiShadows`: `contact`, `contactPressed`, `low`, `raised`, `lifted`, `floating`, `rest`). Thumbs, the segmented indicator, step slider, tab bar, index bar, toasts, menus, popovers, alerts and the sidebar pick a level instead of carrying their own numbers; swap one level or use `MochiShadows.None` for a flat look. `MochiShadowLevel.resolve(density, dark, visibility)` and `lerp` for your own components. `MochiMetaballShadow.elevated` stays and uses the same table. Toasts move from 0.5 to the `lifted` level (0.6), and the segmented indicator shares the thumbs' contact shadow; both changes are within a pixel or two.
  `MochiTheme(shadows = …)`、`MochiTheme.shadows`：阴影档位表（`MochiShadows`：`contact`、`contactPressed`、`low`、`raised`、`lifted`、`floating`、`rest`）。拇指、分段选中块、步进滑条、标签栏、索引条、提示条、菜单、气泡、警告框、侧边栏都改成选档位，不再各带一套数值；可以换掉某一档，或者用 `MochiShadows.None` 全平。自己写组件用 `MochiShadowLevel.resolve(density, dark, visibility)` 和 `lerp`。`MochiMetaballShadow.elevated` 保留，背后是同一张表。提示条从 0.5 改用 `lifted` 档（0.6），分段选中块和拇指共用接触影，差别都在一两个像素内。
- `MochiSelectFrame`, `MochiSelectionCheck`, `MochiMiniature` (`basic`) and `MochiPrerendered` (`utils`): pick-one cards with a scaled-down live preview, moved from the demo's onboarding into the library. See [Selection cards and miniatures](docs/components/select-frame.md).
  `MochiSelectFrame`、`MochiSelectionCheck`、`MochiMiniature`（`basic`）和 `MochiPrerendered`（`utils`）：带缩小实时预览的单选卡片，从示例的引导页沉到库里。见 [选择卡片与缩小预览](docs/zh_CN/components/select-frame.md)。
- `MochiThemeRevealState?.revealOrChange`, `.revealIfShadeChanges` and `.crossfadeOrChange`, plus `ColorSchemeMode.isDark(systemDark)`: the usual settings-page cases of the theme reveal (null state, reveal only when light/dark flips, style crossfade).
  `MochiThemeRevealState?.revealOrChange`、`.revealIfShadeChanges`、`.crossfadeOrChange` 和 `ColorSchemeMode.isDark(systemDark)`：设置页里主题揭开的常见用法（状态可能是 null、深浅变了才揭开、换风格交叉淡化）。
- List rows, menus and selection checks share one check glyph; the menu check is slightly larger and matches the list one.
  列表行、菜单和勾选点共用一个对勾字形；菜单的对勾略大一点，和列表的一致。
- Internal: `MochiList`, `MochiNavHost`, `MochiTabBar`, `MochiGlassTabBar` and the glass pipeline are split into sibling files (row and slider rows, transition geometry, swipe back, edge shadow, tab bar state, cells and accessory, glass shaders). No public API changed.
  内部：`MochiList`、`MochiNavHost`、`MochiTabBar`、`MochiGlassTabBar` 和玻璃管线拆成同包的几个文件（行和滑块行、转场几何、侧滑返回、边缘阴影、标签栏状态、单元格和附件条、玻璃着色器）。公开 API 不变。
- Build: screenshot tests (Robolectric + Roborazzi) for the main controls, lists and shadows in light and dark; CI runs unit and screenshot tests for all library modules and compiles the device tests, which compile again.
  构建：主要控件、列表和阴影的浅色、深色截图测试（Robolectric + Roborazzi）；CI 跑所有库模块的单元测试和截图测试，并编译设备测试（设备测试已修好，能编译了）。
- Build: `spotlessCheck` passes again (it already failed on the last pushed commit): ktlint lints fixed (internal composables take `modifier` after their required parameters, intended slot reuse and theme-level locals are suppressed with a reason), formatting applied, and the local `artifacts/` folder is excluded from the check.
  构建：`spotlessCheck` 重新通过（上一次推送的提交上就已经失败）：修掉 ktlint 报的问题（内部 composable 的 `modifier` 挪到必填参数后面，有意的插槽复用和主题级 CompositionLocal 加了带原因的 Suppress），套用格式，本地的 `artifacts/` 不再参与检查。

### Glass is chosen by button style / 按钮玻璃由样式决定

- **Breaking:** `Filled` / `Tonal` buttons in page content no longer turn into glass when the theme has liquid glass; they always stay solid, so a solid orange button works under a glass theme. Ask for glass with the new `MochiButtonStyle.ProminentGlass` / `Glass` (plus the existing `ProminentClearGlass` / `ClearGlass`); without glass in the theme they fall back to `Filled` / `Tonal`. `MochiButtonStyle.isGlass` and `.solid` describe this. Bar buttons, menus, sheets and alerts still follow the theme. Button groups can mix solid and glass styles.
  **不兼容：** 主题开了液态玻璃时，正文里的 `Filled` / `Tonal` 按钮不再自动变成玻璃，始终是纯色，玻璃主题下也能用纯色的橙色按钮。要玻璃写新的 `MochiButtonStyle.ProminentGlass` / `Glass`（以及原有的 `ProminentClearGlass` / `ClearGlass`），主题没有玻璃时退回 `Filled` / `Tonal`。`MochiButtonStyle.isGlass`、`.solid` 描述这条规则。栏里的按钮、菜单、面板、弹窗仍跟主题。按钮组里纯色和玻璃样式可以混排。
- `MochiMaterialsScope(materials) { … }` swaps the materials for one region without resetting colors or type (for example no glass on a page with a WebView).
  `MochiMaterialsScope(materials) { … }`：只给一块区域换材质，不重设配色和字体（比如带 WebView 的页面整块不用玻璃）。
- `MochiGlassBlobs`: several rounded rectangles drawn as one fusing surface (glass with the theme's glass, otherwise solid with metaball necks), for morphing transitions. During shared top-bar transitions with `windowGlass = false`, glass buttons sample their own page and stay glass. `MochiListPickerRow(leadingStyle = …)`.
  `MochiGlassBlobs`：几块圆角矩形画成一块会融合的表面（主题有玻璃时是玻璃，没有时是带融球颈的纯色），给形变转场用。`windowGlass = false` 时共享顶栏转场里的玻璃按钮取样自己所在页，仍是玻璃。`MochiListPickerRow(leadingStyle = …)`。
- Internal: every component asks one resolver which glass its role uses, the overlay/bar/page/window backdrops travel in one internal holder, and the render engine moved to `effect.glass.engine`. No public API changed apart from the items above.
  内部：所有组件按角色向同一个函数要玻璃，浮层、栏、页面、窗口几份背景来源合成一个内部对象传递，渲染引擎移到 `effect.glass.engine`。除上面几条外公开 API 不变。
- iOS 26 glass has a clear and a solid level: `iosMaterials` gives menus and sheets the solid level (`IosGlass26.SolidTint`, the right end of the slider); bars, buttons and alerts keep following `glassTint`.
  iOS 26 玻璃分「透」「实」两档：`iosMaterials` 给菜单和面板用「实」（`IosGlass26.SolidTint`，滑条最右），栏、按钮、警告框仍跟 `glassTint`。
- iOS 27 glass is shelved until the iOS 26 glass is finished; it stays available as is.
  iOS 27 玻璃搁置，等 iOS 26 玻璃完善后再做；现有实现保留可用。
- Softer shadows: `MochiMetaballShadow.elevated` (menus, popovers, tab bar, sidebar, index bar, slider thumb) drops the contact layer and keeps one faint ambient layer; the glass outer shadow is inset 6dp with 22dp softness and is lighter on light glass, so no hard band hugs the edge.
  阴影调软：`MochiMetaballShadow.elevated`（菜单、气泡、标签栏、侧边栏、索引条、滑块拇指）去掉贴边的接触影，只留一层淡的环境影；玻璃外阴影内缩 6dp、软化 22dp、浅色更淡，边上不再有一圈硬影。
- Shadows reworked again so they read light and diffuse: `MochiMetaballShadow` gains `ambientInset`, and `elevated` is now an inset, widely blurred, faint ambient layer (10–28dp blur, lighter in dark mode) plus a very soft contact layer. All shadow shaders dither against 8-bit banding. Alerts and toasts use this shadow instead of the platform elevation shadow, the segmented control's offset solid shadow is a blurred one, thumb shadows are wider and lighter, the reorder lift shadow keeps 40% of the platform spot shadow, and the push-page edge shadow follows a smooth curve instead of a kinked gradient.
  阴影再调：轻、散，不压一圈。`MochiMetaballShadow` 加 `ambientInset`，`elevated` 改成往里收、大半径（10–28dp）的淡环境影加很软的接触影，深色也减轻；所有阴影着色器加抖动消 8bit 色带。警告框、提示条换掉系统 elevation 阴影改用这套；分段控件选中块的错位实影改成模糊影；拇指阴影更散更淡；拖动排序的系统底影压到四成；侧推页边缘阴影改成平滑曲线，没有折痕。
- Internal: the menu engine moved to `basic.menu` and the drawing parts shared by several controls to `basic.parts`; CONTRIBUTING documents the full project layout and where new files go. No public API changed.
  内部：菜单引擎移到 `basic.menu`，几个控件共用的绘制零件移到 `basic.parts`；CONTRIBUTING 写全了工程结构和新文件放哪。公开 API 不变。

### Glass in transitions / 过渡里的玻璃

- `MochiBlurTransition(overflow = …)` and `Modifier.mochiBlur(overflow = …)`: how far the content draws outside its bounds. Blur and fade layers keep that margin, so the outer shadow of glass is no longer cut into a sharp rectangle while a bar collapses, expands or fades. `mochiGlassOverflow()` returns it for the current theme's glass (0 without glass).
  `MochiBlurTransition(overflow = …)`、`Modifier.mochiBlur(overflow = …)`：内容画出自己边界的距离。模糊、淡入淡出的图层按它留边，栏收起、展开、淡出时玻璃的外阴影不再被切成直角矩形。`mochiGlassOverflow()` 给出当前主题玻璃的这个距离（没有玻璃时是 0）。
- iOS light glass (`IosGlass26.FixedLight`) is brighter and keeps more color: about 0.96 over white instead of 0.92, saturation 1.35 instead of 1.25. Over white pages the bar used to read as a gray slab. The worst-case icon contrast (over black) is unchanged.
  iOS 浅色玻璃（`IosGlass26.FixedLight`）更亮、颜色保留更多：白底上约 0.96（原来 0.92），饱和度 1.35（原来 1.25）。以前在白色网页上整条栏是一块灰。图标最差的对比度（黑底上）不变。

### Text field / 输入框

- `MochiTextField(selectAllOnFocus = true)` selects all text when it gains focus, so typing replaces it (Safari's address bar, rename fields).
  `MochiTextField(selectAllOnFocus = true)`：获得焦点时全选，一输入就整段换掉（Safari 的地址栏、改名框）。

### Segmented control / 分段选择器

- The `MochiSegmentedControl` track is opaque by default (`MochiSegmentedDefaults.trackColor()`: the system fill composited over the grouped background, or over the card color in dark mode). It used to be a translucent fill that let cards, sheets, screenshots and web content show through.
  `MochiSegmentedControl` 的轨道默认不透明（`MochiSegmentedDefaults.trackColor()`：系统填充色叠到分组底色上，深色时叠到卡片色上）。以前是半透明的填充，会透出下面的卡片、面板、截图和网页。

### Bar buttons / 栏按钮

- `MochiBarIconDropdown`: a lone round bar button that opens a menu, same size and material as `MochiBarIconButton`.
  `MochiBarIconDropdown`：栏里单独一个弹菜单的圆按钮，和 `MochiBarIconButton` 同尺寸、同材质。
- A solid-color `MochiBarGroup` now opens `MochiBarGroupDropdownItem` menus from the whole capsule with a metaball neck (previously the menu grew from an invisible item with no neck).
  纯色的 `MochiBarGroup` 里，`MochiBarGroupDropdownItem` 的菜单改为从整个胶囊长出来、带融球颈（以前从透明的那一格长出来，看不到融球）。
- Disabled bar buttons (`MochiButtonDefaults.barColors()`) keep their background and only dim the icon or text; previously the background turned into a translucent fill and no longer matched the buttons and search field next to it.
  禁用的栏按钮（`MochiButtonDefaults.barColors()`）保留底色，只把图标、文字变淡；以前底色变成半透明的填充，和同一排的按钮、搜索框对不上。
- `MochiNavHost(windowGlass = false)`: stop recording the page for overlay glass, for pages with a WebView (sampling a WebView into glass crashes the render thread on Vulkan devices). Menus and sheets stay glass by sampling `LocalMochiBackdrop` or the scaffold's recorded content where they were opened.
  `MochiNavHost(windowGlass = false)`：不把整页录给浮层的玻璃，页面里有 WebView 时用（WebView 被玻璃取样，Vulkan 渲染的机器上渲染线程会崩溃）。菜单、面板改为取样打开处的 `LocalMochiBackdrop` 或脚手架录的正文，仍是玻璃。
- Overlays (menus, alerts, sheets) no longer pass the page's `LocalMochiBackdrop` to their content: buttons in a sheet header used to refract the page hidden under the sheet.
  浮层（菜单、警告框、面板）不再把页面的 `LocalMochiBackdrop` 传给里面的内容：以前面板头部的按钮会折射被面板盖住的页面。
- `LocalMochiGlassShadow`: scales the outer shadow of glass below it (read at draw time). Title bars follow their background fade, so bar buttons have no shadow while content rests at the top and the shadow fades in as content scrolls under the bar. Body glass buttons and chips, sheet header buttons and the search field under a large title draw no outer shadow.
  `LocalMochiGlassShadow`：下面玻璃外阴影的强度（绘制时读取）。顶栏跟着背景渐隐进度：内容停在顶部时栏按钮没有阴影，内容滚进栏下面时阴影渐渐出来。正文的玻璃按钮和芯片、面板标题行的按钮、大标题下的搜索栏不画外阴影。
- Without a material, `MochiGlassSurface` uses the bar button color instead of `surfaceContainer`, so a search field and the bar buttons next to it share one solid color.
  没有材质时 `MochiGlassSurface` 改用栏按钮的颜色（原来是 `surfaceContainer`），同一排的搜索框和栏按钮纯色时一致。

### Liquid glass is a long-term beta / 液态玻璃标为长期 Beta

- Liquid glass (`MochiGlass` and the glass materials) may change its look, performance and API in minor releases. Blur is not affected.
- 液态玻璃（`MochiGlass` 及各处玻璃材质）的外观、性能和 API 可能在小版本里调整，不保证兼容；模糊效果不受影响。

### Materials for every appearance / 材质对所有外观开放

- `MochiTheme(materials = …)`: liquid glass and scroll-edge blur are independent switches usable with any colors; `iosMaterials(isDark, glass, blur, themeAccent)` and `MochiIosTheme(glass, blur)`. `MochiNothingTheme(materials = …)`.
  `MochiTheme(materials = …)`：液态玻璃、滚动边缘模糊是两个独立开关，任何配色都能用；`iosMaterials(isDark, glass, blur, themeAccent)`、`MochiIosTheme(glass, blur)`、`MochiNothingTheme(materials = …)`。
- The glass tab bar supports every layout: icon only, selected label only, collapse on scroll, search and accessory (both glass too). `MochiTabScaffold` collapses glass bars as well.
  玻璃标签栏支持所有布局：只有图标、只在选中项显示标签、滚动收起、搜索和附件条（两者也是玻璃）；`MochiTabScaffold` 的玻璃标签栏同样滚动收起。
- `MochiControlPalette.tabSelected`: the tab bar's default selected color follows the appearance (red for Nothing; primary on glass).
  `MochiControlPalette.tabSelected`：标签栏默认选中色跟外观走（Nothing 红色；玻璃栏用 primary）。
- `MochiMaterials.control / menu / alert / sheet`: glass for bar buttons, the back button, bar search fields, menus, popovers and alerts (sheets too: glass at medium height, opaque at full screen); `MochiGlassSurface` with iOS's press glow; `rememberMochiBarBackdrop()` and `MochiTitleBar(backdrop = …)`; `IosGlass27.menu / alert`.
  `MochiMaterials.control / menu / alert / sheet`：栏按钮、返回按钮、栏里的搜索框、菜单、气泡、警告框可以是玻璃、面板（半屏是玻璃、全屏不透明）；`MochiGlassSurface` 带 iOS 的按下光斑；`rememberMochiBarBackdrop()`、`MochiTitleBar(backdrop = …)`；`IosGlass27.menu / alert`。
- With menu glass on, `MochiDropdown` and `MochiContextMenu` use the iOS 27 glass menu layout (values read from UIKit) and, by default, `MochiMotions.Ios27Menu` (native AnimationKit springs); the menu is glass from the button onward, reshapes live with the panel, lenses while it moves, and shrinks back into the button.
  开了菜单玻璃后，`MochiDropdown`、`MochiContextMenu` 换成 iOS 27 玻璃菜单的排版（读自 UIKit 的数值），默认动画是 `MochiMotions.Ios27Menu`（AnimationKit 的原生弹簧）；从按钮开始就是玻璃，跟着面板实时变形，开合途中有透镜，收起缩回按钮。
- `MochiBarGroupDropdownItem`: an item in `MochiBarGroup` that opens a menu; pressing it dims its icon; with menu glass on the whole group morphs into the menu.
  `MochiBarGroupDropdownItem`：`MochiBarGroup` 里弹菜单的一项；按下时图标变暗；开了菜单玻璃时整个组变形成菜单。
- With control glass on, `MochiButton` / `MochiIconButton` with default colors become iOS glass buttons in page content (filled → prominentGlass, tonal → glass); the back button with a history menu and dropdown buttons in bars are glass too.
  开了控件玻璃时，正文里用默认配色的 `MochiButton` / `MochiIconButton` 画成 iOS 的玻璃按钮（填充 → prominentGlass、色调 → glass）；带历史菜单的返回按钮和栏里的下拉按钮也是玻璃。
- A press that starts on a button (`MochiButton` and friends, `MochiHoldButton`) now owns the whole drag; parent scrolling no longer takes over.
  在按钮（`MochiButton` 等、`MochiHoldButton`）上按下后整下拖动都归按钮，外层滚动不再接手。
- Glass buttons press and drag with iOS's `_UIFlexInteraction` values (lift, stretch, springs, reverse engineered); glass buttons in page content are not recomputed while scrolling.
  玻璃按钮的按下放大、拖动形变和弹簧换成 iOS `_UIFlexInteraction` 的逆向数值；正文里的玻璃按钮滚动时不再重算。
- `MochiButtonStyle.ClearGlass / ProminentClearGlass` and `MochiMaterials.clear` (`IosGlass.clear`, iOS 26 native .clear values); buttons with custom colors and buttons in `MochiButtonGroup` are glass too, and a pressed group button fuses with its neighbors in glass.
  `MochiButtonStyle.ClearGlass / ProminentClearGlass` 和 `MochiMaterials.clear`（`IosGlass.clear`，iOS 26 .clear 的原生值）；自定义配色的按钮、`MochiButtonGroup` 里的按钮也画成玻璃，组里按下的按钮和邻居用玻璃融在一起。
- Glass rendering rewritten: each glass surface is four render nodes (sampling, blur, face, finish) instead of more than ten, and the blur lanes run as one horizontal and one vertical shader pass with the system blur's algorithm. The automatic downsampling and refresh-rate controller is removed (fixed at 3×); the tab bar samples its backdrop every 100 ms instead of 50 ms. Edge bleed (`bleed…`) is no longer drawn; no built-in recipe used it.
  玻璃渲染重写：每块玻璃从十几个渲染节点减到四个（取样、模糊、面色、收尾），几路模糊合成横、竖各一遍着色器，算法和系统模糊一样。去掉按帧耗时自动调降采样和降刷新率（固定 3 倍）；标签栏取背后颜色从 50ms 一次改成 100ms 一次。边缘泄色（`bleed…`）不再绘制，内置配方都没用到。
- `LocalMochiIconDraw`: icons in `MochiDialog`'s icon slot draw themselves in stroke by stroke (`MochiIonicon` reads it).
  `LocalMochiIconDraw`：`MochiDialog` 图标位里的图标一笔一笔描绘出场（`MochiIonicon` 自动读它）。
- Removed: the Nothing dot-matrix icons (`NothingIcons`, `MochiNothingTheme(iconProvider)`); the Nothing appearance uses Mochi's icons. Fonts are unchanged.
  移除：Nothing 点阵图标（`NothingIcons`、`MochiNothingTheme(iconProvider)`），Nothing 外观沿用 Mochi 的图标；字体不变。

### Renamed from GooMenu / 从 GooMenu 改名

- Package `io.github.goomenu` → `ui.feice.mochi`; modules `goo-ui` → `mochi-compose`, `goo-nothing` → `mochi-nothing`.
  包名 `io.github.goomenu` → `ui.feice.mochi`；模块 `goo-ui` → `mochi-compose`、`goo-nothing` → `mochi-nothing`。
- Every `Goo` / `goo` prefix became `Mochi` / `mochi` (e.g. `GooTheme` → `MochiTheme`, `Modifier.gooPressGlow` → `Modifier.mochiPressGlow`).
  所有 `Goo` / `goo` 前缀改成 `Mochi` / `mochi`（如 `GooTheme` → `MochiTheme`、`Modifier.gooPressGlow` → `Modifier.mochiPressGlow`）。
- The dropdown `gooRadius` became `fuseRadius`, matching other components.
  下拉菜单的 `gooRadius` 改成和其他组件一致的 `fuseRadius`。
- No aliases for the old names are kept; replace them wholesale when upgrading.
  没有保留旧名字的别名，升级时整体替换即可。
