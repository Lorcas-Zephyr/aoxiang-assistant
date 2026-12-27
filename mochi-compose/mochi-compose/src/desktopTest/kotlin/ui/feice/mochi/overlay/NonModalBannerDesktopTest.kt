// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.overlay

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.MochiToastState
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.theme.MochiTheme

@OptIn(ExperimentalComposeUiApi::class)
class NonModalBannerDesktopTest {
    @Test
    fun toastLeavesBackgroundControlsClickableWhileModalDialogBlocksThem() {
        var backgroundClicks by mutableIntStateOf(0)
        var toastClicks by mutableIntStateOf(0)
        var dialogVisible by mutableStateOf(false)
        lateinit var toastState: MochiToastState

        val scene = ImageComposeScene(width = 400, height = 800, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(systemBarAppearance = false) {
                    toastState = rememberMochiToastState()
                    Box(Modifier.fillMaxSize()) {
                        Box(
                            Modifier
                                .align(Alignment.Center)
                                .size(160.dp, 56.dp)
                                .clickable(interactionSource = null, indication = null) { backgroundClicks++ },
                        )
                    }
                    MochiToastHost(toastState, Modifier.padding(top = 4.dp))
                    MochiDialog(
                        visible = dialogVisible,
                        onDismissRequest = { dialogVisible = false },
                        title = "确认",
                        actions = persistentListOf(MochiDialogAction("好")),
                    )
                }
            }
        }
        try {
            fun pump(ms: Long) {
                Snapshot.sendApplyNotifications()
                scene.render(ms * 1_000_000L).close()
            }

            fun clickAt(pos: Offset, ms: Long) {
                scene.sendPointerEvent(PointerEventType.Press, position = pos, timeMillis = ms)
                pump(ms)
                scene.sendPointerEvent(PointerEventType.Release, position = pos, timeMillis = ms + 16L)
                pump(ms + 16L)
            }

            pump(0L)
            toastState.show("已拷贝", durationMillis = 10_000L) { toastClicks++ }
            // 第一帧测量提示范围，第二帧更新 Popup 位置与命中矩形
            pump(16L)
            pump(32L)
            assertNotNull(toastState.current)

            // 点击窗口中部的后台控件：不被顶部短提示拦截，短提示也保持在场
            clickAt(Offset(200f, 400f), 100L)
            assertEquals(1, backgroundClicks)
            assertEquals(0, toastClicks)
            assertNotNull(toastState.current)

            // 点击顶部短提示自身范围：执行提示回调并收起
            clickAt(Offset(200f, 28f), 200L)
            assertEquals(1, backgroundClicks)
            assertEquals(1, toastClicks)
            assertNull(toastState.current)

            // 对比：打开模态对话框后，点击后台控件区域被正常拦截
            dialogVisible = true
            pump(300L)
            pump(316L)
            clickAt(Offset(200f, 740f), 350L)
            assertEquals(1, backgroundClicks)
        } finally {
            scene.close()
        }
    }
}
