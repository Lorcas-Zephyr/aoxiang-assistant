// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Density
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme

@OptIn(ExperimentalComposeUiApi::class)
class MochiListInputRowDesktopTest {
    private val locale = Locale.getDefault()
    private val confirmed = mutableListOf<String>()
    private var value by mutableStateOf("7890")
    private var title by mutableStateOf("端口")

    @Before
    fun useEnglish() = Locale.setDefault(Locale.ENGLISH)

    @After
    fun restoreLocale() = Locale.setDefault(locale)

    @Test
    fun openingFocusesTheFieldAndSelectsTheCurrentValue() = withScene {
        assertNull(field())
        open()
        val config = checkNotNull(field()).config
        assertEquals("7890", config[SemanticsProperties.EditableText].text)
        assertEquals(true, config.getOrNull(SemanticsProperties.Focused))
        assertEquals(TextRange(0, 4), config[SemanticsProperties.TextSelectionRange])
    }

    @Test
    fun doneAndTheKeyboardActionConfirmOnce() = withScene {
        open()
        type("8080")
        assertEquals("输入过程中不应回调", emptyList<String>(), confirmed)
        click("Done")
        assertEquals(listOf("8080"), confirmed)
        assertNull(field())
        assertTrue(shows("8080"))

        open()
        type("9090")
        val done = checkNotNull(checkNotNull(field()).config[SemanticsActions.OnImeAction].action)
        done()
        done()
        pump()
        assertEquals(listOf("8080", "9090"), confirmed)
        assertNull(field())
    }

    @Test
    fun cancelAndOutsideTapDiscardTheDraft() = withScene {
        for (dismiss in listOf<SceneDriver.() -> Unit>({ click("Cancel") }, { tap(Outside) })) {
            open()
            type("1234")
            dismiss()
            assertNull(field())
            assertEquals(emptyList<String>(), confirmed)
            open()
            assertEquals("7890", text())
            click("Cancel")
        }
    }

    @Test
    fun filteredAndInvalidInputCannotBeConfirmed() = withScene {
        open()
        type("7a0")
        assertEquals("70", text())
        type("70000")
        assertTrue(shows("超出范围"))
        click("Done")
        imeDone()
        assertEquals(emptyList<String>(), confirmed)
        assertEquals("70000", text())

        type("443")
        imeDone()
        assertEquals(listOf("443"), confirmed)
    }

    @Test
    fun externalChangesDoNotReplaceTheDraft() = withScene {
        open()
        type("8080")
        value = "1080"
        pump()
        assertEquals("8080", text())
        click("Cancel")
        assertTrue(shows("1080"))
        open()
        assertEquals("1080", text())
    }

    @Test
    fun savedStateRestoresTheOpenDialogAndItsDraft() {
        var saved = emptyMap<String, List<Any?>>()
        withScene(SaveableStateRegistry(null) { true }) {
            open()
            type("8080")
            saved = registry.performSave()
        }
        withScene(SaveableStateRegistry(saved) { true }) {
            assertEquals("8080", text())
            click("Done")
            assertEquals(listOf("8080"), confirmed)
        }
    }

    @Test
    fun longValuesLeaveRoomForTheTitle() {
        // 用拉丁字母，没有中文字体的系统上宽度也可靠
        title = "Server address"
        value = "a-very-long-host-name.internal.example.com"
        withScene {
            val titleBounds = bounds(title)
            val valueBounds = bounds(value)
            assertTrue("标题应完整显示", titleBounds.width >= 80f)
            assertTrue("值不应盖住标题", valueBounds.left >= titleBounds.right)
            assertTrue("值应留在行内", valueBounds.right <= Width - 16f)
        }
    }

    private fun withScene(registry: SaveableStateRegistry = SaveableStateRegistry(null) { true }, block: SceneDriver.() -> Unit) {
        val scene = ImageComposeScene(width = Width, height = 640, density = Density(1f)) {
            CompositionLocalProvider(
                LocalMochiReduceMotion provides true,
                LocalSaveableStateRegistry provides registry,
            ) {
                MochiTheme(systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize()) {
                        MochiListSection {
                            MochiListInputRow(
                                title = title,
                                value = value,
                                onConfirm = {
                                    confirmed += it
                                    value = it
                                },
                                inputFilter = { it.filter(Char::isDigit) },
                                validate = { if (it.toIntOrNull() in 1..65535) null else "超出范围" },
                            )
                        }
                    }
                }
            }
        }
        try {
            SceneDriver(scene, registry).apply {
                pump()
                block()
            }
        } finally {
            scene.close()
        }
    }

    private inner class SceneDriver(private val scene: ImageComposeScene, val registry: SaveableStateRegistry) {
        private var clock = 0L

        fun pump() = repeat(8) {
            Snapshot.sendApplyNotifications()
            clock += 16L
            scene.render(clock * 1_000_000L).close()
        }

        fun open() {
            assertFalse("弹窗应处于关闭状态", field() != null)
            click(title)
            assertTrue("点整行应打开弹窗", field() != null)
        }

        fun tap(position: Offset) {
            scene.sendPointerEvent(PointerEventType.Press, position, timeMillis = clock)
            pump()
            scene.sendPointerEvent(PointerEventType.Release, position, timeMillis = clock)
            pump()
        }

        fun click(label: String) = tap(bounds(label).center)

        fun type(text: String) {
            checkNotNull(checkNotNull(field()).config[SemanticsActions.SetText].action).invoke(AnnotatedString(text))
            pump()
        }

        fun imeDone() {
            checkNotNull(checkNotNull(field()).config[SemanticsActions.OnImeAction].action).invoke()
            pump()
        }

        fun field(): SemanticsNode? = find { it.config.getOrNull(SemanticsProperties.EditableText) != null }

        fun text(): String = checkNotNull(field()).config[SemanticsProperties.EditableText].text

        fun shows(text: String): Boolean = find { it.isText(text) } != null

        fun bounds(text: String) = checkNotNull(find { it.isText(text) }) { "找不到「$text」" }.boundsInWindow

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
        const val Width = 400
        val Outside = Offset(200f, 24f)
    }
}
