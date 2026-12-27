// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import java.io.File
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.demo.catalog.catalog
import ui.feice.mochi.demo.pages.NestedStackPage
import ui.feice.mochi.demo.pages.NestedStackRoute
import ui.feice.mochi.demo.pages.PushPage
import ui.feice.mochi.icons.MochiLucide
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.navigation.rememberMochiNavigator

/** 侧推页里的嵌套相册：右滑先退里面的页面，退到底再滑才离开。画面存到 build/nested-stack 供人工查看 */
class NestedStackPageTest {
    @OptIn(InternalComposeUiApi::class)
    @Test
    fun swipingBackLeavesTheInnerPagesFirst() {
        DemoLanguage.initialize("zh-CN")
        runBlocking { MochiLucide.preload() }
        val out = File("build/nested-stack").apply { mkdirs() }
        val push = catalog.first { it.id == "push" }
        lateinit var nav: MochiNavigator
        val scene = ImageComposeScene(width = 390, height = 844, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                DemoTheme(rememberDemoAppearance()) {
                    nav = rememberMochiNavigator("push")
                    MochiNavHost(nav) { route -> if (route == NestedStackRoute) NestedStackPage() else PushPage(push) }
                }
            }
        }
        var clock = 0L
        fun frames(count: Int, save: String? = null) {
            repeat(count) { i ->
                Snapshot.sendApplyNotifications()
                clock += 16_000_000L
                val image = scene.render(clock)
                if (save != null && i == count - 1) File(out, "$save.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
                image.close()
            }
        }
        fun nodes(): List<SemanticsNode> = scene.semanticsOwners.flatMap { owner ->
            generateSequence(listOf(owner.unmergedRootSemanticsNode)) { level -> level.flatMap { it.children }.ifEmpty { null } }.flatten()
        }
        fun shows(text: String) = nodes().any { n -> n.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true }
        fun click(text: String) {
            var node = nodes().last { n -> n.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true }
            while (node.config.getOrNull(SemanticsActions.OnClick) == null) node = checkNotNull(node.parent)
            node.config[SemanticsActions.OnClick].action!!.invoke()
        }
        fun swipe(name: String) {
            fun send(type: PointerEventType, x: Float) =
                scene.sendPointerEvent(type, Offset(x, 500f), timeMillis = clock / 1_000_000, type = PointerType.Touch)
            send(PointerEventType.Press, 60f)
            for (x in 80..240 step 20) {
                frames(1)
                send(PointerEventType.Move, x.toFloat())
            }
            frames(1, "$name-drag")
            send(PointerEventType.Release, 240f)
            frames(90, "$name-end")
        }
        try {
            frames(60, "0-push")
            click("相册")
            frames(8, "1-opening")
            frames(90, "2-albums")
            click("动物")
            frames(90, "3-album")
            click("普通翠鸟")
            frames(90, "4-photo")
            swipe("5-first")
            assertTrue(shows("瓢虫"))
            assertEquals(NestedStackRoute, nav.current)
            swipe("6-second")
            assertTrue(shows("食物"))
            assertEquals(NestedStackRoute, nav.current)
            swipe("7-third")
            assertEquals(listOf("push"), nav.backStack)
        } finally {
            scene.close()
        }
    }
}
