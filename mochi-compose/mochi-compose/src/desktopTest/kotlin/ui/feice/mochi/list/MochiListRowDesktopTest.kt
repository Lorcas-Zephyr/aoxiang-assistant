// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.theme.MochiTheme

@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class MochiListRowDesktopTest {
    @Test
    fun desktopClickableRowAndButtonSupportHoverAndKeyboardEnter() {
        var rowClicks = 0
        var buttonClicks = 0

        val scene = ImageComposeScene(width = 480, height = 360, density = Density(1f)) {
            MochiTheme(systemBarAppearance = false) {
                Column(Modifier.fillMaxSize()) {
                    MochiListSection {
                        MochiListRow(
                            title = "通用设置",
                            modifier = Modifier.testTag("desktopRow"),
                            onClick = { rowClicks++ },
                            chevron = true,
                        )
                        MochiListButton(
                            text = "退出登录",
                            modifier = Modifier.testTag("desktopButton"),
                            onClick = { buttonClicks++ },
                        )
                    }
                }
            }
        }
        try {
            fun pump(timeNanos: Long) {
                Snapshot.sendApplyNotifications()
                scene.render(timeNanos).close()
            }

            fun findByTag(tag: String): SemanticsNode? {
                for (owner in scene.semanticsOwners) {
                    val queue = ArrayDeque<SemanticsNode>()
                    queue.add(owner.unmergedRootSemanticsNode)
                    while (queue.isNotEmpty()) {
                        val node = queue.removeFirst()
                        if (node.config.getOrNull(SemanticsProperties.TestTag) == tag) return node
                        queue.addAll(node.children)
                    }
                }
                return null
            }

            pump(0L)
            pump(16_000_000L)

            val rowNode = findByTag("desktopRow")
            assertNotNull(rowNode)
            val rowCenter = rowNode!!.boundsInWindow.center
            scene.sendPointerEvent(PointerEventType.Enter, position = rowCenter, timeMillis = 32L)
            scene.sendPointerEvent(PointerEventType.Move, position = rowCenter + Offset(4f, 0f), timeMillis = 48L)
            pump(48_000_000L)

            val focusAction = rowNode.config.getOrNull(SemanticsActions.RequestFocus)?.action
            assertNotNull("可点击 MochiListRow 应暴露 RequestFocus", focusAction)
            assertTrue(focusAction!!.invoke())
            pump(64_000_000L)

            assertTrue(scene.sendKeyEvent(KeyEvent(Key.Enter, KeyEventType.KeyDown)))
            pump(80_000_000L)
            assertTrue(scene.sendKeyEvent(KeyEvent(Key.Enter, KeyEventType.KeyUp)))
            pump(96_000_000L)
            assertEquals(1, rowClicks)

            val buttonNode = findByTag("desktopButton")
            assertNotNull(buttonNode)
            assertTrue(buttonNode!!.config.getOrNull(SemanticsActions.RequestFocus)?.action?.invoke() == true)
            pump(112_000_000L)
            assertTrue(scene.sendKeyEvent(KeyEvent(Key.Spacebar, KeyEventType.KeyDown)))
            assertTrue(scene.sendKeyEvent(KeyEvent(Key.Spacebar, KeyEventType.KeyUp)))
            pump(128_000_000L)
            assertEquals(1, buttonClicks)
        } finally {
            scene.close()
        }
    }
}
