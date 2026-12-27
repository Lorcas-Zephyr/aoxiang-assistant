// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import ui.feice.mochi.theme.MochiDefaults

/** 预热最多占用的时间。慢的设备到点就进入界面，不为预热一直等。 */
private const val WarmUpMillis = 3000L

/** 依次打开的页面，合起来用到大部分控件和着色器。 */
private val warmUpRoutes = listOf("button", "segmented", "slider", "dropdown", "list")

/**
 * 在加载画面后面先走一遍常用操作。浏览器第一次执行一段代码、编译一个着色器都要额外花时间，
 * 不预热的话，访客第一次打开页面或滚动时会明显停顿。
 */
@Composable
internal fun WarmUp(onFinish: () -> Unit) {
    val finished = rememberUpdatedState(onFinish)
    // 画布还没量出尺寸时会先建一次手机布局，换成平板布局后导航也换了，所以每次都取最新的
    val current = remember { mutableStateOf<DemoNavigation?>(null) }
    LaunchedEffect(current) {
        snapshotFlow { current.value }.filterNotNull().first()
        // 第一帧要编译一批着色器，可能占用两秒，不算在预热时间里
        frames(4)
        withTimeoutOrNull(WarmUpMillis) {
            repeat(8) {
                wheelCanvas(if (it < 4) 160.0 else -160.0)
                frames(1)
            }
            frames(4)
            // 按住再取消，只播放按压效果，不会真的点开
            for (y in listOf(0.35, 0.5)) {
                pointCanvas("pointermove", y)
                pointCanvas("pointerdown", y)
                frames(6)
                pointCanvas("pointercancel", y)
                frames(1)
            }
            for (route in warmUpRoutes) {
                current.value?.open(route, from = route)
                frames(10)
                current.value?.back()
                frames(5)
            }
        }
        finished.value()
    }
    val appearance = rememberDemoAppearance()
    val layout = appearance.layoutOverride ?: detectedLayout(appearance.widthOverride ?: systemSmallestWidth())
    DemoViewport(layout, appearance.widthOverride) {
        DemoTheme(appearance) {
            CompositionLocalProvider(LocalDemoNavigationListener provides { current.value = it }) {
                Box(Modifier.fillMaxSize().background(MochiDefaults.groupedBackground())) {
                    DemoApp(controller = appearance.controller, shortcutsEnabled = false)
                }
            }
        }
    }
}

private suspend fun frames(count: Int) = repeat(count) { withFrameNanos { } }

private fun wheelCanvas(deltaY: Double) = sendToCanvas("wheel", 0.6, deltaY)

private fun pointCanvas(type: String, y: Double) = sendToCanvas(type, y, 0.0)

/** 向画布发送一个模拟的鼠标事件，位置在画布中间偏右，[y] 是高度的比例。 */
private fun sendToCanvas(type: String, y: Double, deltaY: Double) {
    js(
        """{
            const find = node => {
                if (node.tagName === 'CANVAS') return node;
                for (const child of [...node.children, ...(node.shadowRoot ? node.shadowRoot.children : [])]) {
                    const canvas = find(child);
                    if (canvas) return canvas;
                }
                return null;
            };
            const canvas = find(document.getElementById('mochi'));
            const at = { clientX: innerWidth * 0.6, clientY: innerHeight * y, bubbles: true, cancelable: true };
            if (canvas) canvas.dispatchEvent(type === 'wheel'
                ? new WheelEvent(type, { ...at, deltaY: deltaY })
                : new PointerEvent(type, { ...at, pointerType: 'mouse', pointerId: 1, isPrimary: true,
                    button: type === 'pointerdown' ? 0 : -1, buttons: type === 'pointerdown' ? 1 : 0 }));
        }""",
    )
}
