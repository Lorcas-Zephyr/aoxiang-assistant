// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.NavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme

@OptIn(ExperimentalComposeUiApi::class)
class MochiDialogDismissDesktopTest {
    private val events = mutableListOf<String>()
    private var visible by mutableStateOf(true)
    private var closes = true
    private val actions = persistentListOf(
        MochiDialogAction("取消", MochiDialogActionRole.Cancel) { events += "取消" },
        MochiDialogAction("删除", MochiDialogActionRole.Destructive) { events += "删除" },
    )

    @Test
    fun buttonsOutsideTapAndBackReportTheirOwnReasonOnce() = withScene({ ReasonDialog() }) {
        click("删除")
        assertEquals(listOf("删除", "Action"), events)
        assertFalse(shows("标题"))

        reopen()
        click("取消")
        assertEquals(listOf("取消", "Action"), events)

        reopen()
        tap(Outside)
        assertEquals(listOf("OutsideTap"), events)
        assertFalse(shows("标题"))

        reopen()
        back()
        assertEquals(listOf("Back"), events)
        assertFalse(shows("标题"))
    }

    @Test
    fun repeatedTriggersBeforeTheDialogClosesAreReportedOnce() = withScene({ ReasonDialog() }) {
        val delete = action("删除")
        val cancel = action("取消")
        delete()
        delete()
        cancel()
        pump()
        assertEquals(listOf("删除", "Action"), events)
    }

    @Test
    fun aDialogKeptOpenByTheCallerReportsTheNextRequest() {
        closes = false
        withScene({ ReasonDialog() }) {
            tap(Outside)
            assertTrue(shows("标题"))
            click("删除")
            assertEquals(listOf("OutsideTap", "删除", "Action"), events)
        }
    }

    @Test
    fun outsideTapIsIgnoredByDefault() = withScene({
        MochiDialog(visible, "标题", actions, onDismiss = { events += it.name })
    }) {
        tap(Outside)
        assertEquals(emptyList<String>(), events)
        assertTrue(shows("标题"))
    }

    @Test
    fun existingOverloadKeepsItsCallbackOrderForEveryTrigger() = withScene({ RequestDialog() }) {
        click("删除")
        assertEquals(listOf("删除", "request"), events)

        reopen()
        tap(Outside)
        assertEquals(listOf("request"), events)

        reopen()
        back()
        assertEquals(listOf("request"), events)
    }

    @Test
    fun existingPositionalAndTrailingLambdaCallsKeepTheirOverload() = withScene({
        MochiDialog(visible, { request() }, "标题", actions) { Text("正文") }
    }) {
        assertTrue(shows("正文"))
        click("取消")
        assertEquals(listOf("取消", "request"), events)
    }

    private fun request() {
        events += "request"
        visible = false
    }

    @Composable
    private fun ReasonDialog() {
        MochiDialog(
            visible = visible,
            title = "标题",
            actions = actions,
            onDismiss = {
                events += it.name
                if (closes) visible = false
            },
            dismissOnOutsideTap = true,
        )
    }

    @Composable
    private fun RequestDialog() {
        MochiDialog(
            visible = visible,
            onDismissRequest = { request() },
            title = "标题",
            actions = actions,
            dismissOnOutsideTap = true,
        )
    }

    private fun withScene(content: @Composable () -> Unit, block: SceneDriver.() -> Unit) {
        val dispatcher = NavigationEventDispatcher()
        val owner = object : NavigationEventDispatcherOwner {
            override val navigationEventDispatcher: NavigationEventDispatcher = dispatcher
        }
        val input = BackInput()
        dispatcher.addInput(input)
        val scene = ImageComposeScene(width = 400, height = 640, density = Density(1f)) {
            CompositionLocalProvider(
                LocalNavigationEventDispatcherOwner provides owner,
                LocalMochiReduceMotion provides true,
            ) {
                MochiTheme(systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize()) { content() }
                }
            }
        }
        try {
            SceneDriver(scene, input).apply {
                pump()
                block()
            }
        } finally {
            dispatcher.removeInput(input)
            scene.close()
        }
    }

    private class BackInput : NavigationEventInput() {
        fun start() = dispatchOnBackStarted(NavigationEvent())

        fun complete() = dispatchOnBackCompleted()
    }

    private inner class SceneDriver(private val scene: ImageComposeScene, private val input: BackInput) {
        private var clock = 0L

        fun pump() = repeat(6) {
            Snapshot.sendApplyNotifications()
            clock += 16L
            scene.render(clock * 1_000_000L).close()
        }

        fun reopen() {
            events.clear()
            visible = true
            pump()
            assertTrue(shows("标题"))
        }

        fun tap(position: Offset) {
            scene.sendPointerEvent(PointerEventType.Press, position, timeMillis = clock)
            pump()
            scene.sendPointerEvent(PointerEventType.Release, position, timeMillis = clock)
            pump()
        }

        fun click(label: String) = tap(checkNotNull(find { it.isText(label) }) { "找不到「$label」" }.boundsInWindow.center)

        fun back() {
            input.start()
            pump()
            input.complete()
            pump()
        }

        /** 按钮的无障碍点击。直接调用可以在同一帧内触发多次。 */
        fun action(label: String): () -> Unit {
            val button = find { node ->
                node.config.getOrNull(SemanticsActions.OnClick) != null && node.children.any { it.contains(label) }
            }
            val click = checkNotNull(button?.config?.getOrNull(SemanticsActions.OnClick)?.action) { "找不到按钮「$label」" }
            return { click() }
        }

        fun shows(text: String): Boolean = find { it.isText(text) } != null

        private fun SemanticsNode.contains(text: String): Boolean = isText(text) || children.any { it.contains(text) }

        private fun SemanticsNode.isText(text: String): Boolean {
            val texts = config.getOrNull(SemanticsProperties.Text) ?: return false
            return texts.any { it.text == text }
        }

        private fun find(predicate: (SemanticsNode) -> Boolean): SemanticsNode? {
            val queue = ArrayDeque(scene.semanticsOwners.map { it.unmergedRootSemanticsNode })
            while (queue.isNotEmpty()) {
                val node = queue.removeFirst()
                if (predicate(node)) return node
                queue.addAll(node.children)
            }
            return null
        }
    }

    private companion object {
        val Outside = Offset(200f, 24f)
    }
}
