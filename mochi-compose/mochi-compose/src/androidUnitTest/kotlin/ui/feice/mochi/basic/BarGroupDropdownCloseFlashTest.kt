// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

/**
 * 按钮组里的下拉菜单收起时，浮层（挂在 DecorView 上的共享浮层宿主）和组本身的交接不能空一帧：
 * 逐帧截整个窗口（含浮层宿主），组所在区域在收起全程和收起后都必须有组里的图标，
 * 不能出现「浮层已经不画、组还藏着」的那一帧（闪一下）。逐帧图写到 artifacts/flash/。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [32], qualifiers = "w360dp-h640dp-xhdpi")
class BarGroupDropdownCloseFlashTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun solidBarGroupKeepsIconsThroughDropdownCloseHandoff() = check(glass = false)

    @Test
    fun glassBarGroupKeepsIconsThroughDropdownCloseHandoff() = check(glass = true)

    private fun check(glass: Boolean) {
        val tag = if (glass) "glass" else "solid"
        var expanded by mutableStateOf(false)
        var handle: BarGroupHandle? = null
        val items = persistentListOf(MochiItem("实色渐隐"), MochiItem("毛玻璃"), MochiItem("渐变模糊"))
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(
                    colors = lightColorScheme(),
                    materials = if (glass) mochiGlassMaterials() else MochiMaterials(),
                    systemBarAppearance = false,
                ) {
                    MochiPageMenuHost(Modifier.fillMaxSize()) {
                        Column(Modifier.fillMaxSize().background(Color(0xFFF2F4F8))) {
                            Box(Modifier.fillMaxWidth().height(24.dp).background(Color(0xFF3F7BE0)))
                            Box(Modifier.padding(16.dp)) {
                                MochiBarGroup(Modifier.testTag("group")) {
                                    handle = LocalBarGroup.current
                                    MochiBarGroupItem(onClick = {}) {
                                        Box(Modifier.size(16.dp).background(Color.Black))
                                    }
                                    MochiBarGroupDropdownItem(
                                        expanded = expanded,
                                        onExpandedChange = { expanded = it },
                                        items = items,
                                        onItemClick = {},
                                    ) {
                                        Box(Modifier.size(16.dp).background(Color.Black))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        val density = rule.activity.resources.displayMetrics.density
        val b = rule.onNodeWithTag("group").getBoundsInRoot()
        val root = IntArray(2).also { rule.activity.findViewById<android.view.View>(android.R.id.content).getLocationInWindow(it) }
        val left = (b.left.value * density).toInt() + root[0]
        val top = (b.top.value * density).toInt() + root[1]
        val right = (b.right.value * density).toInt() + root[0]
        val bottom = (b.bottom.value * density).toInt() + root[1]
        val tmp = File("build/tmp/bargroup-flash").apply { mkdirs() }
        var n = 0
        fun grab(): Bitmap {
            val f = File(tmp, "$tag-${n++}.png")
            rule.activity.window.decorView.captureRoboImage(f, roborazziOptions = RoborazziOptions(taskType = RoborazziTaskType.Record))
            val full = checkNotNull(BitmapFactory.decodeFile(f.absolutePath))
            return Bitmap.createBitmap(full, left, top, right - left, bottom - top).also { full.recycle() }
        }
        fun ink(bmp: Bitmap): Int {
            var c = 0
            for (y in 0 until bmp.height) {
                for (x in 0 until bmp.width) {
                    val p = bmp.getPixel(x, y)
                    if (maxOf(p shr 16 and 0xFF, p shr 8 and 0xFF, p and 0xFF) < 60) c++
                }
            }
            return c
        }
        rule.mainClock.autoAdvance = false
        val resting = grab()
        val restInk = ink(resting)
        assertTrue("$tag 静止时组里应有图标", restInk > 50)
        rule.runOnIdle { expanded = true }
        repeat(75) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        val openedNodes = rule.onAllNodesWithText("毛玻璃").fetchSemanticsNodes().size
        val opened = grab()
        File("../artifacts/flash").mkdirs()
        opened.compress(Bitmap.CompressFormat.PNG, 100, File("../artifacts/flash/robolectric-$tag-opened.png").outputStream())
        assertTrue("$tag 菜单应已打开（文字节点 $openedNodes）", openedNodes > 0)
        // 交接空档探针：浮层宿主在主界面重组应用时就被置为不可见，而浮层里的组合要等下一轮重组才销毁。
        // 每次全局快照应用（下一轮重组开始前）都检查一次：宿主已停画、组却还藏着 = 真机上这一帧组整个消失
        val decorView = rule.activity.window.decorView as android.view.ViewGroup
        val drawGaps = ArrayList<String>()
        var applies = 0
        fun hostShown() = (0 until decorView.childCount).map { decorView.getChildAt(it) }
            .any { it.javaClass.simpleName == "OverlayHost" && it.visibility == android.view.View.VISIBLE }
        val observer = androidx.compose.runtime.snapshots.Snapshot.registerApplyObserver { _, _ ->
            applies++
            if (!hostShown() && handle?.hidden == true) drawGaps += "apply#$applies"
        }
        rule.runOnIdle { expanded = false }
        val frames = ArrayList<Bitmap>()
        val states = ArrayList<String>()
        val gaps = ArrayList<Int>()
        repeat(45) {
            // 只推一帧、不等空闲：和真机一样，一帧里没来得及处理的重组留到下一帧，交接空档才截得到
            rule.mainClock.advanceTimeByFrame()
            // 截图前先记下这一帧的交接状态：浮层宿主是否还在画、组是否还藏着
            val decor = rule.activity.window.decorView as android.view.ViewGroup
            val hostShown = (0 until decor.childCount).map { decor.getChildAt(it) }
                .any { it.javaClass.simpleName == "OverlayHost" && it.visibility == android.view.View.VISIBLE }
            val hidden = handle?.hidden == true
            states += "host=${if (hostShown) "画" else "停"} 组=${if (hidden) "藏" else "显"}"
            if (!hostShown && hidden) gaps += it
            frames += grab()
        }
        val inks = frames.map { ink(it) }
        val out = File("../artifacts/flash").apply { mkdirs() }
        File(out, "robolectric-$tag-close.txt").writeText(
            "$tag 收起逐帧组区域图标像素（静止 $restInk）：\n" + inks.mapIndexed { i, v ->
                "%2d %4d  %s".format(i, v, states[i])
            }.joinToString("\n") + "\n",
        )
        // 末段 14 帧竖向拼图
        val tail = frames.takeLast(14)
        val w = tail[0].width
        val h = tail[0].height
        val strip = Bitmap.createBitmap(w, h * (tail.size + 1), Bitmap.Config.ARGB_8888)
        Canvas(strip).apply {
            drawBitmap(resting, 0f, 0f, null)
            tail.forEachIndexed { i, f -> drawBitmap(f, 0f, ((i + 1) * h).toFloat(), null) }
        }
        File(out, "robolectric-$tag-close-tail.png").outputStream().use { strip.compress(Bitmap.CompressFormat.PNG, 100, it) }
        observer.dispose()
        File(out, "robolectric-$tag-close.txt").appendText("快照应用 $applies 次，浮层停画而组仍藏着：$drawGaps\n")
        assertTrue("$tag 第 $gaps 帧浮层宿主已停画而组仍藏着（闪一下）", gaps.isEmpty())
        assertTrue("$tag 浮层已停画而组仍藏着（闪一下）：$drawGaps", drawGaps.isEmpty())
        // 收起后半段起（浮层回收到组上）每一帧组区域都要有图标；末帧与静止一致
        for (i in 20 until inks.size) {
            assertTrue("$tag 收起第 $i 帧组区域图标消失（闪一下）：${inks[i]} / 静止 $restInk", inks[i] >= restInk * 6 / 10)
        }
        assertTrue("$tag 收起静止后图标应复原：${inks.last()} / $restInk", inks.last() >= restInk * 9 / 10)
    }
}
