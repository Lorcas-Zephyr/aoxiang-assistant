// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Image
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.ColorSchemeMode

/** 宽屏侧栏展开和收起要一口气走到位，中途不回头，也不闪空。 */
@OptIn(ExperimentalComposeUiApi::class)
class SidebarMotionTest {
    private var clock = 0L

    private val scene = ImageComposeScene(1500, 960, Density(1.25f)) {
        CompositionLocalProvider(LocalMochiReduceMotion provides false) {
            val appearance = rememberDemoAppearance()
            appearance.style = DemoStyle.Mochi
            appearance.glass = false
            appearance.onboarding = false
            appearance.controller.colorSchemeMode = ColorSchemeMode.MonetLight
            DemoTheme(appearance) { DemoApp(appearance.controller) }
        }
    }

    private fun frame(): Image {
        Snapshot.sendApplyNotifications()
        clock += 16_000_000L
        return scene.render(clock)
    }

    private fun settle(frames: Int) = repeat(frames) { frame().close() }

    private fun button(vararg descriptions: String): Rect? {
        fun SemanticsNode.find(): SemanticsNode? {
            if (config.getOrNull(SemanticsProperties.ContentDescription)?.any { it in descriptions } == true) return this
            return children.firstNotNullOfOrNull { it.find() }
        }
        return scene.semanticsOwners.firstNotNullOfOrNull { it.unmergedRootSemanticsNode.find() }?.boundsInRoot
    }

    private fun click(target: Rect) {
        scene.sendPointerEvent(PointerEventType.Press, target.center, timeMillis = clock / 1_000_000)
        frame().close()
        scene.sendPointerEvent(PointerEventType.Release, target.center, timeMillis = clock / 1_000_000)
    }

    /** 顶部标签栏那一条里深色像素的个数，也就是有没有画出文字。 */
    private fun inkInTabBar(image: Image): Int {
        val bitmap = Bitmap.makeFromImage(image)
        var count = 0
        for (y in 14 until 66) {
            for (x in 540 until 960) {
                val argb = bitmap.getColor(x, y)
                val brightness = ((argb shr 16 and 0xFF) + (argb shr 8 and 0xFF) + (argb and 0xFF)) / 3
                if (brightness < 110) count++
            }
        }
        bitmap.close()
        return count
    }

    @Test
    fun sidebarMovesOneWayAndNeverBlanks() {
        settle(60)
        click(checkNotNull(button("收起侧边栏", "Hide sidebar")))
        val ink = List(60) { frame().use(::inkInTabBar) }
        val appeared = ink.indexOfFirst { it > ink.last() / 2 }
        assertTrue("标签栏的文字没有出现", ink.last() > 0 && appeared >= 0)
        val blank = ink.withIndex().filter { it.index > appeared && it.value < ink.last() / 2 }
        assertTrue("标签栏出现后又变空：$blank", blank.isEmpty())

        settle(20)
        click(checkNotNull(button("打开侧边栏", "Show sidebar")))
        val lefts = List(60) {
            frame().close()
            button("收起侧边栏", "Hide sidebar")?.left
        }.filterNotNull()
        assertTrue("侧栏没有展开", lefts.size > 20)
        // 展开时往左走，走过头再退回来就会变大
        val back = lefts.zipWithNext().filter { (before, after) -> after > before + 0.5f }
        assertTrue("侧栏冲过头又退回：$back", back.isEmpty())
        scene.close()
    }
}
