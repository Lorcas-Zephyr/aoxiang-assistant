# 快速开始

[指南](../../../README.zh-CN.md#指南)  /  [English](../../guide/getting-started.md)

这篇教程做一个小记事应用：一页列表，点开看详情，可以删除。做完后你会用到 Mochi 最常用的几样东西：主题、列表、页面跳转、按钮、对话框和提示条。

你需要会写基本的 Jetpack Compose，并有一个能运行的 Compose 项目。没有的话，在 Android Studio 里新建一个 Empty Activity 项目即可。

## 1. 添加依赖

确认 `settings.gradle.kts` 的 `repositories` 里有 `mavenCentral()`，然后在应用模块的 `build.gradle.kts` 里添加：

```kotlin
dependencies {
    implementation("io.github.feice11:mochi-compose:0.7.1")
    implementation("io.github.feice11:mochi-icons:0.7.1") // 图标，可选
}
```

项目需要 `minSdk` 23 或更高、`compileSdk` 36。新建项目自带的 Material 3 可以留着，两者不冲突。

## 2. 写启动入口

<!-- snippet: activity -->
```kotlin
class NotesActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        mochiEnableEdgeToEdge() // 写在 super.onCreate 前面
        super.onCreate(savedInstanceState)
        setContent { NotesApp() }
    }
}
```

`mochiEnableEdgeToEdge()` 让界面铺到状态栏和导航栏后面。用它替换模板里的 `enableEdgeToEdge()`。

把 `AndroidManifest.xml` 里的启动 Activity 改成 `NotesActivity`，或者把上面的内容写进你已有的 Activity。

## 3. 搭好应用骨架

<!-- snippet: app -->
```kotlin
@Composable
fun NotesApp() {
    val notes = remember { mutableStateListOf("买牛奶", "给妈妈打电话", "周五交报告") }
    MochiTheme {
        val nav = rememberMochiNavigator("notes") // 第一页的名字
        val toast = rememberMochiToastState()
        ProvideMochiOverscroll {
            MochiNavHost(nav) { route ->
                if (route == "notes") {
                    NotesScreen(notes, onOpen = { note -> nav.push("note/$note") })
                } else {
                    val note = route.removePrefix("note/")
                    NoteScreen(
                        note = note,
                        onDelete = {
                            notes.remove(note)
                            nav.pop()
                            toast.show("已删除")
                        },
                    )
                }
            }
            MochiToastHost(toast) // 放在导航外面，返回上一页时提示不会消失
        }
    }
}
```

从外到内有四层：

- `MochiTheme` 提供颜色、字体和形状，整个应用只写一次。
- `ProvideMochiOverscroll` 让列表拉到头时有回弹。
- `MochiNavHost` 显示当前页面。`nav.push("名字")` 打开新页面，`nav.pop()` 返回。系统返回手势已经接好。
- `MochiToastHost` 显示提示条，用 `toast.show("文字")` 弹出。

页面名字是普通字符串。需要传参数时拼在名字里，比如这里的 `note/买牛奶`。

## 4. 写列表页

<!-- snippet: list -->
```kotlin
@Composable
fun NotesScreen(notes: List<String>, onOpen: (String) -> Unit) {
    MochiLazyLargeTitleScaffold(title = "记事") {
        mochiListSection(key = "notes") {
            rows(notes, key = { it }) { note ->
                MochiListRow(title = note, chevron = true, onClick = { onOpen(note) })
            }
        }
    }
}
```

`MochiLazyLargeTitleScaffold` 是带大标题的滚动页面，往上滑时标题会收进顶栏。它已经避开状态栏和导航栏，不用再加边距。

`mochiListSection` 画一张圆角卡片，`rows` 里的每条数据是卡片中的一行。

## 5. 写详情页

<!-- snippet: detail -->
```kotlin
@Composable
fun NoteScreen(note: String, onDelete: () -> Unit) {
    var asking by remember { mutableStateOf(false) }
    MochiLazyCompactTitleScaffold(
        title = "记事",
        navigationIcon = { MochiBackButton() },
    ) {
        item { Text(note, style = MochiTheme.textStyles.headlineSmall) }
        item {
            MochiButton(onClick = { asking = true }, style = MochiButtonStyle.Tonal) {
                Text("删除这条记事")
            }
        }
    }
    MochiDialog(
        visible = asking,
        onDismissRequest = { asking = false },
        title = "删除这条记事？",
        message = "删除后无法恢复。",
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel),
            MochiDialogAction("删除", MochiDialogActionRole.Destructive) { onDelete() },
        ),
    )
}
```

删除之前先用 `MochiDialog` 确认。`MochiBackButton` 点按时返回上一页。

第一页用大标题，点进来的页面用 `MochiLazyCompactTitleScaffold`，标题只占顶栏。这样每页的重点是内容，不是标题。

现在运行应用。点一条记事，页面从右侧推入；删除后回到列表，顶部弹出「已删除」。

完整代码见 [GettingStarted.kt](https://github.com/feice11/mochi-compose/blob/main/example/src/main/java/ui/feice/mochi/starter/GettingStarted.kt)，含全部 `import`。

## 6. 换成自己的颜色

默认情况下，Android 12 及以上使用系统壁纸的颜色。想固定用品牌色，传入 `ColorSchemeMode.System` 和你的颜色：

<!-- snippet: theme-color -->
```kotlin
val controller = remember { ThemeController(ColorSchemeMode.System, keyColor = Color(0xFF3F7D58)) }

MochiTheme(controller = controller) {
    NotesScreen(notes = emptyList(), onOpen = {})
}
```

只传 `keyColor` 不改模式，在 Android 12 及以上看不到变化，因为壁纸色优先。

想给顶栏、菜单和对话框加上液态玻璃，把材质传给主题：

<!-- snippet: theme-glass -->
```kotlin
MochiTheme(materials = mochiGlassMaterials()) {
    NotesScreen(notes = emptyList(), onOpen = {})
}
```

玻璃需要一块背景来折射。`MochiNavHost` 和标题骨架已经提供，自己搭的页面见[通用效果](effects.md)。

## 常见问题

**找不到 `Text`，或者文字颜色不对。** 检查导入的是不是 `ui.feice.mochi.basic.Text`。Android Studio 可能自动选了 Material 3 的同名函数。

**内容离顶部太远。** 外层可能重复加了安全区边距。去掉 Material `Scaffold` 的 `innerPadding` 或 `safeDrawingPadding()`，Mochi 的标题骨架会自己处理。

**`persistentListOf` 报红。** 它来自 `kotlinx.collections.immutable`，随 `mochi-compose` 一起引入，补上 `import` 即可。

## 接下来看什么

| 我想…… | 看这篇 |
|---|---|
| 找一个组件 | [组件目录](../../../README.zh-CN.md#组件) |
| 加底部标签栏 | [标签栏](../components/tabbar.md) |
| 调整配色、字体、深色模式 | [主题与材质](theme.md) |
| 换页面切换动画，从卡片展开页面 | [转场与预测性返回](navigation.md) |
| 在 Material 3 项目里逐页替换 | [Material 3 接入](material3.md) |
| 发布前检查一遍 | [应用接入规范](application-integration.md) |
| 了解升级会不会影响代码 | [API 稳定性](api-stability.md) |
