# 用自己的页面列表或 Navigation 3

[指南](../../../README.zh-CN.md#指南)  /  [English](../../guide/navigation3.md)

`MochiNavDisplay` 让应用自己拿着「现在打开了哪些页面」的列表：加一项就打开一页，去掉一项就返回。页面可以用任意类型表示，参数就是普通属性，写错了编译器会提示。

已经在用 AndroidX Navigation 3 的应用，把 `NavDisplay` 换成 `MochiNav3Display` 即可。原来的 `NavKey`、返回栈、`entryProvider` 和每页的 ViewModel 都不用改。

用字符串路由的 [`MochiNavHost`](navigation.md) 照常可用，[`mochi-nav-typed`](typed-navigation.md) 还能给它加上类型并自动保存页面栈。按应用的情况选一种。

## 用类型表示页面

只需要 `mochi-compose`。

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import ui.feice.mochi.navigation.MochiNavDisplay

sealed interface Screen {
    data object Maps : Screen
    data class MapDetail(val id: Long) : Screen
}

@Composable
fun MapNavigation(
    maps: @Composable (onOpen: (Long) -> Unit) -> Unit,
    details: @Composable (id: Long) -> Unit,
) {
    val stack = remember { mutableStateListOf<Screen>(Screen.Maps) }
    MochiNavDisplay(stack, onBack = { stack.removeAt(stack.lastIndex) }) { screen ->
        when (screen) {
            Screen.Maps -> maps { id -> stack += Screen.MapDetail(id) }
            is Screen.MapDetail -> details(screen.id)
        }
    }
}
```

- 系统重建页面时，`remember` 里的列表会丢。把它放进 ViewModel，或用 `rememberSaveable` 保存。Navigation 3 的 `rememberNavBackStack` 也会自动保存。
- 换掉最后一项就是替换当前页。栈顶以下的增删不播动画。
- 想拦下返回（比如还有没保存的修改），在 `onBack` 里不动列表就行，页面会滑回原位。
- 列表一开始不能为空。之后变空时，画面停在最后那一页。

## 替换 NavDisplay

加上可选模块，它会带入 `mochi-compose` 和 `navigation3-runtime`。需要 Navigation 3 1.0.1 或更高版本，应用自己的版本更新时以应用的为准。

```kotlin
dependencies {
    implementation(project(":mochi-navigation3"))
}
```

```kotlin
import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import ui.feice.mochi.navigation3.MochiNav3Display

data object Maps : NavKey
data class MapDetail(val id: Long) : NavKey

@Composable
fun MapNavigation(
    backStack: NavBackStack<NavKey>,
    maps: @Composable (onOpen: (Long) -> Unit) -> Unit,
    details: @Composable (id: Long) -> Unit,
) {
    MochiNav3Display(
        backStack = backStack,
        onBack = { backStack.removeAt(backStack.lastIndex) },
        entryProvider = entryProvider {
            entry<Maps> { maps { id -> backStack.add(MapDetail(id)) } }
            entry<MapDetail> { key -> details(key.id) }
        },
    )
}
```

| `NavDisplay` 里的写法 | `MochiNav3Display` 里的写法 |
|---|---|
| `backStack`、`onBack`、`entryProvider`、`entryDecorators` | 相同。在 `entryDecorators` 里传 `rememberViewModelStoreNavEntryDecorator()`，每页就有自己的 ViewModel |
| `transitionSpec`、`popTransitionSpec`、`predictivePopTransitionSpec` | 一个 `defaultTransition` 同时管打开、返回和返回手势 |
| `metadata` 里的转场 | `MochiNav3Metadata.transition(MochiPageTransition.IosModal)` |
| `sceneStrategy` | 不支持，只显示最上面那一页 |

## 嵌套

在一个页面里再放一个容器就行，不用额外设置。

- 返回先退内层，内层只剩一页时才轮到外层，两层都跟手。
- 内层被别的页面盖住，或者所在的页正在关闭时，不会抢走返回手势。
- 被盖住的页面保留 `rememberSaveable` 状态和 ViewModel，从列表里移除后才清掉。

`MochiNavDisplay`、`MochiNav3Display` 和 `MochiNavHost` 可以任意互相嵌套。外层的 `onBack` 只需要移除自己的最后一页。

## 从卡片展开

给卡片加上 `Modifier.mochiNavSource("map-42", …)`，再给页面同样的 key：

- `MochiNavDisplay`：`source = { (it as? Screen.MapDetail)?.let { map -> "map-${map.id}" } }`
- `MochiNav3Display`：`entry<MapDetail>(metadata = { MochiNav3Metadata.source("map-${it.id}") }) { … }`。按页面参数生成 `metadata` 需要 Navigation 3 1.1.0 或更高版本

卡片本身的写法见 [来源容器变形](navigation.md#来源容器变形)。

## MochiNavDisplay 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `backStack` | `List<K>` | 必填 | 自底向顶的页面。用可观察的列表，或每次传入新列表 |
| `onBack` | `() -> Unit` | 必填 | 在这里移除最后一页。从返回按钮的历史菜单跳回更早的页时会连续调用多次 |
| `contentKey` | `(K) -> Any` | 页面自身 | 页面的身份。身份相同就只更新内容，不播转场。要在系统回收后恢复页内状态，它的 `toString()` 需要稳定，data class 已经满足 |
| `source` | `(K) -> String?` | `null` | 从哪张卡片或图标展开 |
| `pageTransition` | `(K) -> MochiPageTransition?` | `null` | 单独指定一页的转场，`null` 用 `defaultTransition` |
| `defaultTransition`、`spec`、`corners`、`predictiveBack`、`windowGlass` | | | 与 [`MochiNavHost`](navigation.md#mochinavhost-与转场参数) 相同 |

页面里仍然可以用 `MochiNavigator.current` 调用 `pop()` 和 `popTo()`，`MochiBackButton` 不用改。`push()` 和 `popToRootImmediately()` 会抛异常，因为列表在应用手里。
