// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // LocalNavPageActive：嵌套宿主内部判断谁接返回

package ui.feice.mochi.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/**
 * 根据应用自己保存的页面列表显示页面：添加一项就打开新页面，移除一项就返回。
 * 页面可以是任意类型，参数直接写成属性。希望由库管理页面列表时用 [MochiNavHost]。
 *
 * ```kotlin
 * sealed interface Screen
 * data object Maps : Screen
 * data class MapDetail(val id: Long) : Screen
 *
 * val stack = remember { mutableStateListOf<Screen>(Maps) }
 * MochiNavDisplay(stack, onBack = { stack.removeAt(stack.lastIndex) }) { screen ->
 *     when (screen) {
 *         Maps -> MapsPage(onOpen = { stack += MapDetail(it) })
 *         is MapDetail -> MapDetailPage(screen.id)
 *     }
 * }
 * ```
 *
 * 可以嵌套使用，返回时先处理里面的页面。
 *
 * @param backStack 从最早到最新的页面，至少一项。使用可以观察的列表，或每次传入新的列表。
 * @param onBack 需要返回时调用，在这里移除最后一项。不移除时页面会弹回原位。跳回更早的页面时会连续调用多次。
 * @param contentKey 返回页面的标识。标识相同时只更新内容，不播放动画。它的 `toString()` 应保持稳定，用来恢复页面状态。
 * @param source 返回页面从哪个 [mochiNavSource] 展开。返回 `null` 时使用普通动画。
 * @param pageTransition 为某个页面单独指定动画。返回 `null` 时使用 [defaultTransition]。
 * @param defaultTransition 默认的页面动画。
 * @param spec 打开和返回的动画参数。
 * @param corners 屏幕的圆角。传 `null` 时自动获取。
 * @param predictiveBack 返回手势是否实时跟随手指。
 * @param windowGlass 菜单和面板的玻璃是否取用整页画面。页面里有 `WebView` 等原生视图时传 `false`，否则部分设备会崩溃。
 * @param content 根据页面显示内容。
 */
@Composable
public fun <K : Any> MochiNavDisplay(
    backStack: List<K>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentKey: (K) -> Any = { it },
    source: (K) -> String? = { null },
    pageTransition: (K) -> MochiPageTransition? = { null },
    defaultTransition: MochiPageTransition = MochiNavDefaults.defaultTransition(),
    spec: MochiNavSpec = MochiNavDefaults.spec(),
    corners: MochiScreenCorners? = null,
    predictiveBack: Boolean = LocalMochiPredictiveBack.current,
    windowGlass: Boolean = true,
    content: @Composable (K) -> Unit,
) {
    val targets = navTargets(backStack, contentKey, source, pageTransition)
    val latestStack by rememberUpdatedState(backStack)
    val latestContentKey by rememberUpdatedState(contentKey)
    val latestSource by rememberUpdatedState(source)
    val latestTransition by rememberUpdatedState(pageTransition)
    val sync = rememberSaveable(saver = NavStackSync.Saver) {
        require(targets.isNotEmpty()) { "MochiNavDisplay 的返回栈至少要有一页 / The back stack needs at least one page" }
        NavStackSync(MochiNavigator("", null, 0)).also { it.navigator.external = it }
    }
    remember(sync) {
        if (targets.isNotEmpty()) sync.start(targets)
        sync.readTargets = { navTargets(latestStack, latestContentKey, latestSource, latestTransition) }
        sync
    }
    SideEffect {
        sync.onBack = onBack
        sync.sync(targets)
    }
    LaunchedEffect(sync) {
        snapshotFlow { sync.needsSettle }.collect { if (it) sync.settle() }
    }
    MochiNavHostImpl(
        navigator = sync.navigator,
        defaultTransition = defaultTransition,
        modifier = modifier,
        spec = spec,
        corners = corners,
        predictiveBack = predictiveBack,
        windowGlass = windowGlass,
        keyedContent = { key ->
            @Suppress("UNCHECKED_CAST")
            content(key as K)
        },
        content = {},
    )
}

/** 所在的页是不是正在最上面，逐层向外判断。嵌套的宿主据此决定要不要接返回 */
internal val LocalNavPageActive = staticCompositionLocalOf<() -> Boolean> { { true } }
