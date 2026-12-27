// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.starter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.ThemeController
import ui.feice.mochi.utils.mochiEnableEdgeToEdge

/** 可直接拷进新项目的启动入口。 */
class MochiAppStarterActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        mochiEnableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { MochiAppStarter() }
    }
}

private const val Home = "home"
private const val Detail = "detail"

// 两页的主操作共用同一 navId，侧推时顶栏按钮才能配对变形
private const val PrimaryAction = "starter.primary"

/**
 * 只含接线的应用骨架：根主题、越界回弹、导航栈、共享顶栏与跨页提示条。
 *
 * 正文故意留空。每页先写清这一页最主要做什么、视觉重心是什么、故意不放什么（或用草稿模式出草稿），
 * 再按应用接入规范挑组件排版；不要从示例目录的演示页复制版面。
 */
@Composable
fun MochiAppStarter(modifier: Modifier = Modifier) {
    val controller = remember { ThemeController(ColorSchemeMode.MonetSystem) }
    MochiTheme(controller = controller) {
        val nav = rememberMochiNavigator(Home)
        val toast = rememberMochiToastState()

        ProvideMochiOverscroll {
            MochiNavHost(nav, modifier.fillMaxSize()) { route ->
                val back: @Composable () -> Unit = { MochiBackButton(history = ::starterTitle) }
                // 大标题只给根页面，正文有卡片外分组小标题时根页面也改用紧凑标题
                when (route) {
                    Home -> MochiLazyLargeTitleScaffold(
                        title = starterTitle(Home),
                        actions = {
                            MochiBarIconButton(
                                onClick = { nav.push(Detail) },
                                modifier = Modifier.semantics { contentDescription = "新建" },
                                navId = PrimaryAction,
                                contentKey = "plus",
                            ) { MochiLucideIcon("plus") }
                        },
                    ) {
                        // 本页内容
                    }

                    Detail -> MochiLazyCompactTitleScaffold(
                        title = starterTitle(Detail),
                        navigationIcon = back,
                        actions = {
                            MochiBarButton(
                                "完成",
                                onClick = {
                                    toast.show("已保存")
                                    nav.pop()
                                },
                                navId = PrimaryAction,
                            )
                        },
                    ) {
                        // 本页内容
                    }
                }
            }
            // 放在 NavHost 外，翻页时提示不中断
            MochiToastHost(toast)
        }
    }
}

private fun starterTitle(route: String): String = when (route) {
    Home -> "首页"
    Detail -> "新建"
    else -> route
}
