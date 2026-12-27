# 类型化导航

[指南](../../../README.zh-CN.md#指南)  /  [English](../../guide/typed-navigation.md)

`ui.feice.mochi.navigation.typed`（Maven `io.github.feice11:mochi-nav-typed`）给 [`MochiNavHost`](navigation.md) 的路由加上类型。每个目的地是一个 `@Serializable` 的 key，不再是手拼字符串：写错路由形状直接编译不过，参数装在 key 里，整个返回栈在旋转和进程重建后自动恢复。类型层只是 [`MochiNavigator`](navigation.md) 上的薄封装：15 种 [`MochiPageTransition`](navigation.md) 转场、共享顶栏（`navId`/`contentKey`）、`mochiNavSource` 容器变形与预测返回全部原样工作。

想让 `MochiNavHost` 管页面栈并自动保存，就用这个模块。应用已经在用 Navigation 3、每页需要自己的 ViewModel，或者想自己拿着页面列表，见 [用自己的页面列表或 Navigation 3](navigation3.md)。

<!-- snippet: typed-nav -->
```kotlin
@Serializable
object HomeKey

@Serializable
data class DetailKey(val id: Long)

@Composable
fun TypedNavScreen() {
    val nav = rememberMochiTypedNavigator(HomeKey)
    MochiTypedNavHost(nav) {
        entry<HomeKey> {
            TypedHomePage(onOpen = { id -> nav.push(DetailKey(id)) })
        }
        entry<DetailKey>(transition = MochiPageTransition.IosPush) { key ->
            TypedDetailPage(key.id)
        }
    }
}
```

这个模块还没发布到 Maven Central。发布后，在 `mochi-compose` 旁边加上它（同版本号），声明 key 的模块再加 Kotlin 序列化插件：

```kotlin
// build.gradle.kts（应用模块）
plugins { kotlin("plugin.serialization") }
dependencies { implementation("io.github.feice11:mochi-nav-typed:<版本>") }
```

## key

key 是任意 `@Serializable` 类型：`object` 表示静态页，`data class` 表示带参数的页。key 不实现任何接口，除宿主的 `entry<T>` 登记外不需要注册。

- 底层存的路由是 `<serialName>:<json>`，对应用不透明。JSON 编码遵循字段默认值。
- `@SerialName("mail")` 让类改名后路由保持稳定。
- key 类型新增带默认值的字段时，旧版本存下的路由仍能恢复（缺的字段按默认值）。
- 变量声明成共同的父类型也能正常打开：`val key: Screen = DetailKey(42)` 时，`push(key)` 打开 `entry<DetailKey>` 的页面。父类型建议写成 `@Serializable sealed`。每个具体类型都要登记，给 sealed 或抽象父类型写 `entry<Screen>` 会报错。
- `serialName` 不能包含 `:`（编码时会直接报错）。

## 导航

`MochiTypedNavigator` 与 `MochiNavigator` 一一对应，进出都是类型化的 key：

| API | 说明 |
|---|---|
| `rememberMochiTypedNavigator(root)` | 创建返回栈，经底层 `MochiNavigator` 的 Saver 跨旋转与进程重建保存 |
| `push(key)` / `push(key, from = sourceKey)` | 推入一页；给了 `from` 就从登记的 `mochiNavSource` 容器变形展开 |
| `push(key, transition, from)` | 用显式 `MochiPageTransition` 预设推入（优先于 `entry` 里登记的预设） |
| `pop()` / `popTo(index)` | 返回一页，或回到 `backStack[index]` |
| `backStack` / `current` | 类型化的栈视图。读取依赖宿主的 entry 登记表，要在 `MochiTypedNavHost` 组合之后调用（entry 内容里或事件回调里） |
| `canPop` / `isTransitioning` / `durationScale` | 同 `MochiNavigator` |
| `decodeRoute(route)` | 把路由字符串解码回 key，类型未注册时返回 `null`。用于返回历史标题等只读场景 |
| `mochiNavigator` | 底层字符串栈导航器，供 `MochiSheet` 多页面板等直接集成 |

`MochiBackButton` 直接用。长按历史要显示标题时，把路由解码回 key：

```kotlin
MochiBackButton(history = { route -> nav.decodeRoute(route)?.let(::titleFor) ?: route })
```

## MochiTypedNavHost 与 entry

`MochiTypedNavHost` 参数与 `MochiNavHost` 相同（`spec`、`corners`、`predictiveBack`、`windowGlass`、`defaultTransition`、`durationScale`），用 entry DSL 登记目的地：

```kotlin
MochiTypedNavHost(nav, fallback = { route -> UnavailablePage(route) }) {
    entry<HomeKey> { HomePage() }
    entry<DetailKey>(transition = MochiPageTransition.IosPush) { key -> DetailPage(key.id) }
}
```

- `entry<T>(transition, content)` 登记 key 类型 `T` 的页面。`transition` 是该类型的默认转场；`push(key, transition)` 显式给的优先。同一类型重复登记会报错。
- entry 登记表同时就是序列化注册表：进程重建后，存下的路由经它解码回 key；各页的 `rememberSaveable` 状态仍由宿主的 per-entry 状态容器恢复。
- `fallback` 渲染无法解码的路由（如应用升级后 key 类被删）。没有 `fallback` 时，无法解码的页渲染为空；类型化读取（`backStack`/`current`）遇到它会抛 `IllegalStateException`。

## 共享顶栏与来源变形

顶栏配对与路由无关，原样生效：两页用稳定的 `navId` 与图标 `contentKey` 注册 `MochiBarGroup`、`MochiBarIconButton`、`MochiBarButton`；`MochiBackButton` 自动登记 `"mochi.back"`。来源变形照旧：卡片标 `Modifier.mochiNavSource(key, radius, color)`，然后 `nav.push(detailKey, from = key)`。

## 本模块不做什么

- per-entry `LifecycleOwner` / `ViewModelStore`：`MochiNavHost` 只用 `rememberSaveable` 管状态，类型层不增加。需要 ViewModel 的页面继续用应用自己的作用域。
- Nav3 的多窗格 `Scene` 模型：Mochi 侧对应物是 [`MochiListDetailScaffold`](../components/list-detail.md)。
- 字符串路由不受影响，类型层是增量能力。混用时经 `mochiNavigator` 与 `decodeRoute` 互通。
