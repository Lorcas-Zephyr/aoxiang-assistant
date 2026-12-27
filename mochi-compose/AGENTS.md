# Mochi 开发须知

这是组件库仓库。先确认工作属于“使用库开发应用”还是“修改库”，不要混用两份清单。

## 使用 Mochi 开发应用

先读 [应用接入规范](docs/zh_CN/guide/application-integration.md)（[English](docs/guide/application-integration.md)）和 [设计规范](docs/zh_CN/guide/design-principles.md)；规范没写到的情况按 [设计理念](docs/zh_CN/guide/philosophy.md)（[English](docs/guide/philosophy.md)）的判断顺序推。

### 草稿模式

- **会话首次回复提醒一次**：任务是新建应用、新增页面或界面改版，且用户没有提供设计时，第一次回复用一句话提醒可以说「草稿模式」（`draft mode`）先出线框草稿；每个会话只提醒一次，修 bug 和小改不提醒。
- **开启后先定再写**：按 [草稿模式](docs/zh_CN/guide/draft-mode.md)（[English](docs/guide/draft-mode.md)）的流程，没有明确设计先一次问完，再用 [草稿模板](docs/draft/mochi-draft.html) 出草稿，用户确认后才写代码；用户说「跳过草稿」（`skip draft`）就直接开始。
- **没开草稿也先写页面说明**：新建页面或改版界面前，先在回复里写清这一页最主要做什么、视觉重心是什么、故意不放什么，再写代码；用户已给设计时以设计为准。
- **不照草稿复刻**：草稿只定页面、重心、取舍、跳转和待定项；实现时组件、尺寸和文案按本须知与接入规范重新判断，不逐像素照搬，也不把草稿里的占位内容带进应用。

### 构图与留白

- **版面从内容推**：先判断这一页是一个对象还是一组、以看为主还是以做为主、最常做的是哪件事，再按 [按内容排版](docs/zh_CN/guide/layout-patterns.md)（[English](docs/guide/layout-patterns.md)）挑排法；页面类型只是起点，不是模板。
- **一屏围绕单一视觉重心**：每页确立一个主要焦点（如媒体封面与中心播放键、大字号核心读数或主操作舞台），通过字阶与控件尺寸拉开主次梯度，信息密度宁低勿高，避免满屏铺设权重相等的卡片和按钮。
- **用大间距分隔，鼓励无卡片区块**：区块之间优先用 `MochiDefaults.SectionSpacing`（`28.dp`）或 `MochiDefaults.StageSpacing`（`36.dp`）直接在 `MochiDefaults.groupedBackground()` 画布上呼吸分隔，左右对齐 `MochiDefaults.PageHorizontalPadding`（`16.dp`）边距。头图、核心指标读数、主操作控制区、空状态、播放/遥控等自由版面直接排在背景上，无需套卡片外框。
- **正文卡片最多一层**：仅在归拢设置项、键值属性或同构条目时使用 `MochiListSection` / `MochiListCard`，不在卡片内再套卡片、圆角框或成串胶囊。列表行默认单行 `title`（数量或简短状态放行尾 `value`），确有补充事实时才传 `subtitle`；`MochiListRow` 的 `leadingStyle` 默认即为单色 `MochiListLeadingStyle.Symbol`，仅顶层目录才显式搭配 `MochiListIconTile` 与 `MochiListLeadingStyle.Tile`（列表单元格数值、对齐与左滑胶囊细则见 [列表文档](docs/zh_CN/components/list.md)）。

### 按钮选型

- **主操作与通用动作优先纯图标**：页面内的单一高频主操作（播放/暂停、开始录音、快门、连接开关）用 `MochiHeroIconButton`（默认 `64dp`，全屏舞台可传 `MochiButtonDefaults.IconSizeHero` `72dp`）充当视觉锚点，浮在滚动内容上方的主操作用 `MochiFloatingActionButton`（默认 `56dp`，配合 `MochiToolbarScaffold` 实时折射背景），两侧配 `48dp` / `36dp` `MochiIconButton` 拉开主次梯度；播放、拍照、发送、关闭、添加、分享等通用图形含义直接用 `MochiIconButton`（配 `contentDescription`）。
- **文字按钮保持纯文字、按需定宽**：需要文字表达具体后果的操作（如「保存音轨」「导出日志」）用纯文字 `MochiButton` 写明「动词 + 宾语」，默认不叠放前缀图标；正文按钮默认包裹内容自然宽度，不必总是通栏 `fillMaxWidth()`。
- **仅语义成对时才用按钮组**：只把作用于同一对象的成对或同组调节（如加/减、撤回/重做、字形样式）放进 `MochiButtonGroup`（同一排成对操作同步使用玻璃或纯色，按语义设 `fuseGroup`）；独立主次操作各自按自然尺寸摆放，不硬凑等宽双胶囊。顶栏相邻两项以上放入 `MochiBarGroup`（弹菜单项用 `MochiBarGroupDropdownItem`），单项用 `MochiBarIconButton` 或 `MochiBarIconDropdown`。

### 主题、导航与交互基线

- **主题与系统栏只在根部接一次**：`Activity.onCreate` 在 `super.onCreate` 前调 `mochiEnableEdgeToEdge()`；根部接 `MochiTheme`（配色、`LocalMochiControlPalette`、`MochiMaterials`；最外层自动管系统栏图标深浅与广色域窗口）、`ProvideMochiOverscroll` 与 `MochiNavHost`（已有外部主导航集成需说明能力边界）。`MochiGlass`（标准 / 厚实 / 毛玻璃，菜单与警告框默认厚实、可染色，参数随尺寸变化，不逐项调参）与滚动边缘模糊是独立开关，用 `mochiGlassMaterials` 或 `iosMaterials(glass, blur)`，会融合或长出收回的玻璃组用 `MochiGlassGroup`；材质只管栏、菜单、面板、弹窗与栏内控件，正文卡片保持实色，正文按钮按 `MochiButtonStyle` 显式选玻璃或纯色。页面里不写外观或玻璃分支，组件不按外观手传颜色（Nothing 标签栏红色等差异放在控件配色里）。
- **阴影白名单、零装饰描边与选中同源**：仅浮在内容之上的底栏/悬浮侧栏外框、FAB、菜单、弹窗/浮层提示、开关/滑块/取色拇指与长按拖拽拾起项可经 `MochiTheme.shadows` 投射阴影（视觉浓淡不重于底栏外框 `raised`，禁用硬编码阴影参数、`Modifier.shadow` 与 `shadowElevation`）；正文卡片、列表行、按钮与选中指示块默认无阴影、无装饰描边；栏、下拉菜单与回应条选中态统一复用 `MochiDefaults.selectedIndicator()`（`secondaryContainer`）与 `selectedContent()`，内外圆角按运行时实际间距推导同心（`outer = inner + padding`，键盘焦点环用 `Modifier.mochiFocusRing`）。
- **骨架与长页面**：根页多标签用 `MochiTabScaffold`（保存各标签位置、再点回顶、自动让出标签栏；可用宽度 `≥ 600dp` 时自动切换为常驻侧栏 `MochiNavigationRail`，默认 `PillPreset` 贴边通高、`56×32dp` 胶囊、仅选中项显示文字，顶栏滚动边缘横跨贴边侧栏）。大标题只给根页面，点进去的页面（详情、编辑、设置子页）一律用紧凑顶栏，避免每页都头重脚轻；根页面再按正文有无卡片外分组小标题选紧凑顶栏（`MochiCompactTitleScaffold` / `MochiTitleBar`）或可折叠大标题（`MochiLargeTitleScaffold`，目录首页在窗口高 `≥ 480dp` 时初始展开、上滑折叠）。长页面（超出一屏）用懒加载骨架，长分组用 `mochiListSection`（每行一项、仍是一张卡片），项内可改状态用 `rememberSaveable`，嵌套局部滚动挂 `mochiContainedScroll`。
- **转场与多页面板**：适用侧推页顶栏控件与 `MochiBarGroup` 子项配置稳定的语义 `navId` 与图标 `contentKey`（`MochiBackButton` 自动参与）；来源卡片打开用 `mochiNavSource + push(from)` 整页变形（`mochiSharedElement` 已废弃）。多页底部面板使用独立 `MochiNavigator` 同时传给 `MochiSheet` 与内部 `MochiNavHost`（省略 `corners` 继承圆角，先退子页再关面板；详见 [底部面板文档](docs/zh_CN/components/sheet.md)）。
- **组件选用、连续过渡与文案**：按接入规范中的「基线」与「专项按需」两层选用现成交互控件，不为用上组件而增添无关功能；图标统一用 `mochi-icons` 的 `MochiLucideIcon`（兼容旧名 `MochiIonicon`）；颜色/字阶/G2 连续圆角来自主题，元素挤进或离开一排内容用 `MochiRoomVisibility`、换位置用 `Modifier.mochiShift`、有前后方向的文字用 `MochiRollText`，原地变化用 `MochiBlurText` / `MochiMorphIcon` / `MochiBlurVisibility` / `MochiCounterText`，高度变化保持单一动画所有者；保持 `≥ 44dp` 热区与真实 `enabled` 状态。文案和视觉按接入规范第 5 节写具体事实，不用 `·` 硬拼异质信息，不用口号副标题、空洞修饰词、emoji、渐变底色和无交互价值的进场动画。
- **用 Lint 自查**：`mochi-compose` 自带 [Lint 检查](docs/zh_CN/guide/lint.md)（卡片套卡片、多个主操作大按钮、`·` 拼文案、emoji、渐变底色、越界或硬编码阴影、装饰描边、列表行外挂按压指示等），交付前跑 `./gradlew lint` 处理 `Mochi` 开头的提示；Lint 通过不等于视觉合格。
- **交付与骨架**：交付时只列出本次实际接入的机制与代码位置，无需罗列未用到的组件填写“不适用 + 原因”。可复制骨架：[MochiAppStarter.kt](example/src/main/java/ui/feice/mochi/starter/MochiAppStarter.kt)只接好主题、导航、共享顶栏与提示条，正文故意留空，不依赖示例私有辅助组件。示例目录（`example/.../demo`）是组件目录，不是页面模板，不从中复制版面。

## 修改组件库

先读 [CONTRIBUTING](CONTRIBUTING.zh-CN.md)、设计规范和 [新增组件](docs/zh_CN/guide/adding-components.md)。新文件的位置按 CONTRIBUTING 的「工程结构」和「新文件放哪」。公开行为变更同步中英文文档与示例，保留既有用户改动。纯文档或未改变启动演示的接入骨架不需要递增演示版本。

**公开 API 默认不改**：按 [API 稳定性](docs/zh_CN/guide/api-stability.md) 执行，能不动签名就不动，确需新增时只加不改并保留旧签名。移除、改名、改参数或改返回类型，以及改变已有接口的行为之前，必须先向用户说明改哪个接口、原因、影响和迁移办法，得到同意后再动手。每次交付都要列出新增、废弃和改动的公开接口，没有就写「公开接口无变化」。改完运行 `python .github/scripts/check_api_compat.py`。

**文档写给人看**：按 [CONTRIBUTING](CONTRIBUTING.zh-CN.md) 的「文档和示例」，每页先用大白话说明用途，再给粘贴即用的短例子。

验证范围服从当前用户要求。迭代时按 [CONTRIBUTING](CONTRIBUTING.zh-CN.md) 的「迭代时的快速验证」表只跑改动能影响到的检查（桌面界面调试可用 `:example-desktop:hotRunDesktop -Pmochi.startPage=<页名>`，多 worktree 共用构建锁时用 `hotRunDesktopAsync -Pmochi.hotAutoReload=false` 配 `:example-desktop:reload`），本地用 debug 构建，完整检查交给推送后的 CI；给子代理派活时也写明这一档。分别报告格式/编译、自动化测试和实机验收，不把编译成功写成视觉或交互验证通过。不因清单的通用建议擅自操作设备。

本文件只作用于读取它的工作区；消费项目应在自己的开发说明里引用应用接入规范，不假设依赖中的 AGENTS 自动生效。
