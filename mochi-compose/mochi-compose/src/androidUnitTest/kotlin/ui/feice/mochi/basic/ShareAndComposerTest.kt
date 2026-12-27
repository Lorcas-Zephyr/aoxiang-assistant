// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class ShareAndComposerTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun shareSheetOpensAtMediumNavigatesToEditAndBackPopsWithoutClosingSheet() {
        lateinit var sheetState: MochiSheetState
        lateinit var backDispatcher: OnBackPressedDispatcher
        var selectedItem: String? = null
        var actions by mutableStateOf(
            persistentListOf(
                MochiShareAction(
                    id = "copy",
                    label = "拷贝链接",
                    pinned = true,
                    onClick = { selectedItem = "copy" },
                ),
                MochiShareAction(
                    id = "bookmark",
                    label = "添加书签",
                    pinned = false,
                    group = 0,
                    onClick = { selectedItem = "bookmark" },
                ),
            ),
        )

        rule.mainClock.autoAdvance = false
        try {
            rule.setContent {
                MochiTheme(
                    colors = lightColorScheme(),
                    systemBarAppearance = false,
                    materials = mochiGlassMaterials(),
                ) {
                    backDispatcher = LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
                    sheetState = rememberMochiSheetState()
                    Box(Modifier.fillMaxSize().mochiSheetBackdrop(sheetState)) {
                        Text("底层宿主页面")
                    }
                    MochiShareSheet(
                        state = sheetState,
                        preview = MochiSharePreview(
                            title = "晨雾样张.HEIC",
                            subtitle = "4032 × 3024",
                            optionsLabel = "选项",
                            onOptionsClick = { selectedItem = "options" },
                        ),
                        contacts = persistentListOf(
                            MochiShareContact(
                                id = "lin",
                                name = "林知夏",
                                channelLabel = "隔空投送",
                                avatar = { MochiAvatar("知夏", size = 56.dp) },
                                onClick = { selectedItem = "lin" },
                            ),
                        ),
                        targets = persistentListOf(
                            MochiShareTarget(
                                id = "airdrop",
                                label = "隔空投送目标",
                                icon = { Box(Modifier.size(28.dp)) },
                                onClick = { selectedItem = "airdrop" },
                            ),
                        ),
                        actions = actions,
                        dismissOnSelect = false,
                        onActionsOrderChange = { updated ->
                            actions = updated.toPersistentList()
                        },
                    )
                }
            }
            rule.mainClock.advanceTimeBy(48L)
            rule.waitForIdle()

            rule.runOnIdle { sheetState.show() }
            repeat(50) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }

            assertTrue("分享面板应处于显示状态", sheetState.isVisible)
            assertTrue("分享面板应完成组合挂载", sheetState.composed)
            assertEquals("默认初始停靠档位应为 Medium", MochiSheetDetent.Medium, sheetState.targetDetent)
            assertEquals("Medium 半屏档位 largeness 应保持 0", 0f, sheetState.largeness, 0.001f)

            rule.onNodeWithText("晨雾样张.HEIC").assertExists()
            rule.onNodeWithText("林知夏").assertExists()
            rule.onNodeWithText("隔空投送目标").assertExists()
            rule.onNodeWithText("拷贝链接").assertExists()
            rule.onNodeWithText("添加书签").assertExists()

            // 升至全屏档位并点击底部「编辑操作…」侧推进入编辑子页
            rule.runOnIdle { sheetState.animateTo(MochiSheetDetent.Large) }
            repeat(50) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            rule.onNodeWithText("编辑操作…").performScrollTo().performClick()
            repeat(45) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }

            rule.onNodeWithText("编辑操作").assertExists()
            rule.onNodeWithText("个人收藏").assertExists()
            rule.onNodeWithText("其他操作").assertExists()

            // 在编辑子页将「添加书签」加入个人收藏
            rule.onNodeWithContentDescription("添加 添加书签").performScrollTo().performClick()
            repeat(15) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            assertTrue("点击加号后该操作应置为 pinned", actions.first { it.id == "bookmark" }.pinned)

            // 系统返回优先弹出内部「编辑操作」子页回到「main」，不得关闭面板
            rule.runOnIdle { backDispatcher.onBackPressed() }
            repeat(55) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }

            assertTrue("子页返回后面板仍须保持打开", sheetState.isVisible)
            assertTrue("子页返回后面板仍须保持组合态", sheetState.composed)
            rule.onNodeWithText("个人收藏").assertDoesNotExist()
            rule.onNodeWithText("晨雾样张.HEIC").assertExists()
            rule.onNodeWithText("编辑操作…").assertExists()

            // 在根路由再次触发系统返回，面板正常收起卸载
            rule.runOnIdle { backDispatcher.onBackPressed() }
            repeat(70) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            assertFalse("根页返回后面板应关闭", sheetState.isVisible)
            assertFalse("收起动画结束后应卸载浮层", sheetState.composed)
            assertEquals(null, selectedItem)
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun composerBarTogglesTrayMorphsSecondaryToSendAndInvokesOnSend() {
        var draft by mutableStateOf("")
        var trayExpanded by mutableStateOf(false)
        var showReply by mutableStateOf(true)
        val sentMessages = ArrayList<String>()

        rule.mainClock.autoAdvance = false
        try {
            rule.setContent {
                MochiTheme(
                    colors = lightColorScheme(),
                    systemBarAppearance = false,
                ) {
                    MochiComposerBar(
                        value = draft,
                        onValueChange = { draft = it },
                        onSend = {
                            sentMessages += draft
                            draft = ""
                        },
                        trayExpanded = trayExpanded,
                        onTrayExpandedChange = { trayExpanded = it },
                        replyBanner = if (showReply) {
                            {
                                MochiComposerReplyBanner(
                                    sender = "林知夏",
                                    previewText = "请确认底部圆角对齐",
                                    onDismiss = { showReply = false },
                                )
                            }
                        } else {
                            null
                        },
                        secondaryAction = {
                            Box(Modifier.size(38.dp).semantics { contentDescription = "语音输入" })
                        },
                        attachmentTray = {
                            Text("附件扩展网格")
                        },
                    )
                }
            }
            rule.mainClock.advanceTimeBy(48L)
            rule.waitForIdle()

            // 初始空文本：展示引用回复横幅与次要语音动作，不展示附件面板
            rule.onNodeWithText("林知夏").assertExists()
            rule.onNodeWithContentDescription("语音输入").assertExists()
            rule.onNodeWithText("附件扩展网格").assertDoesNotExist()

            // 关闭引用回复横幅
            rule.onNodeWithContentDescription("取消回复").performClick()
            repeat(30) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            assertFalse("点击取消回复后应关闭引用状态", showReply)

            // 点击左侧 + 展开附件面板
            rule.onNodeWithContentDescription("展开附件面板").performClick()
            repeat(30) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            assertTrue("点击加号后 trayExpanded 应为 true", trayExpanded)
            rule.onNodeWithText("附件扩展网格").assertExists()

            // 输入非空文本：聚焦自动收起附件面板，右侧平滑切换为可点击的发送按钮
            rule.onNode(hasSetTextAction()).performTextInput("你好 Mochi")
            repeat(35) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            assertEquals("你好 Mochi", draft)
            assertFalse("输入框获焦后应自动收起已展开的附件面板", trayExpanded)
            rule.onNodeWithContentDescription("发送").assertExists().assertIsEnabled().performClick()

            repeat(30) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            assertEquals(listOf("你好 Mochi"), sentMessages)
            assertEquals("", draft)
            rule.onNodeWithContentDescription("语音输入").assertExists()
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }
}
