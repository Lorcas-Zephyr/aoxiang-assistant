// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.about

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.sin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiAvatarButton
import ui.feice.mochi.basic.MochiBrowserSheet
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.ProvideMochiBrowserUriHandler
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiSheetBackdrop
import ui.feice.mochi.basic.rememberMochiBrowserState
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.demo.DemoLanguage
import ui.feice.mochi.demo.DemoLocale
import ui.feice.mochi.demo.DemoNavigationButtons
import ui.feice.mochi.demo.catalog.catalogTarget
import ui.feice.mochi.demo.common.AppIcon
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.IconColors
import ui.feice.mochi.demo.common.Tag
import ui.feice.mochi.demo.common.Tone
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.common.tile
import ui.feice.mochi.demo.copyFeedback
import ui.feice.mochi.demo.rememberDemoActions
import ui.feice.mochi.demo.tr
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListDisclosure
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized
import ui.feice.mochi.utils.rememberMochiHaptics

private const val GitHub = "https://github.com/feice11"
private const val Telegram = "https://t.me/mochicompose"
private const val Bilibili = "https://space.bilibili.com/626797481"
private const val Afdian = "https://afdian.com/a/feice"

/** 文档站只有中文和英文 */
private fun docsUrl() = if (DemoLanguage.locale == DemoLocale.Chinese) "https://mosky.cc/mochi/" else "https://mosky.cc/en/mochi/"

/** 长按团子多久进入彩蛋 */
private const val ChargeMillis = 800

/** 关于页：作者、交流群、鸣谢；长按团子进入彩蛋 [RibbonEggOverlay]。 */
@Composable
internal fun AboutPage(modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val actions = rememberDemoActions()
    val browser = rememberMochiBrowserState()
    val credits = remember { CreditsState() }
    val toast = rememberMochiToastState()
    val haptics = rememberMochiHaptics()
    val scope = rememberCoroutineScope()
    val version = actions.version

    val poke = remember { Animatable(0f) }
    val charge = remember { Animatable(0f) }
    var taps by remember { mutableIntStateOf(0) }
    var egg by remember { mutableStateOf<RibbonEggState?>(null) }
    // 不写进 State：侧推转场和滚动期间每帧坐标在变，只在长按触发彩蛋时换算一次
    val coords = remember { arrayOfNulls<LayoutCoordinates>(2) }

    fun startEgg() {
        val box = coords[0] ?: return
        val mark = coords[1] ?: return
        if (!box.isAttached || !mark.isAttached) return
        val center = box.localPositionOf(mark, Offset(mark.size.width / 2f, mark.size.height / 2f))
        egg = RibbonEggState(center)
    }

    ProvideMochiBrowserUriHandler(browser) {
        val uriHandler = LocalUriHandler.current
        val open: (String) -> Unit = { url ->
            runCatching { uriHandler.openUri(url) }.onFailure {
                // 没有能打开链接的应用：复制下来，让用户自己粘贴
                toast.show(actions.copyFeedback(url, tr("已复制链接")), subtitle = url)
            }
        }
        Box(modifier.fillMaxSize()) {
            Box(
                Modifier
                    .mochiSheetBackdrop(browser.sheetState)
                    .fillMaxSize()
                    .background(MochiDefaults.groupedBackground())
                    .onPlaced { coords[0] = it },
            ) {
                var more by rememberSaveable { mutableStateOf(false) }
                MochiLazyCompactTitleScaffold(
                    title = tr("关于"),
                    modifier = Modifier.ribbonEggEffect(egg),
                    navigationIcon = { DemoNavigationButtons() },
                ) {
                    demoItem {
                        Column(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier
                                    .size(136.dp)
                                    .onPlaced { coords[1] = it }
                                    .pointerInput(Unit) {
                                        awaitEachGesture {
                                            awaitFirstDown()
                                            val job = scope.launch {
                                                coroutineScope {
                                                    val ticker = launch {
                                                        var step = 0
                                                        snapshotFlow { (charge.value * 8).toInt() }.collect {
                                                            if (it > step) {
                                                                step = it
                                                                haptics.tick()
                                                            }
                                                        }
                                                    }
                                                    charge.animateTo(1f, tween(ChargeMillis, easing = LinearEasing))
                                                    ticker.cancel()
                                                }
                                                haptics.confirm()
                                                startEgg()
                                                scope.launch { charge.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 240f)) }
                                            }
                                            val up = waitForUpOrCancellation()
                                            if (job.isActive) {
                                                job.cancel()
                                                val tap = up != null && charge.value < 0.3f
                                                scope.launch { charge.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 420f)) }
                                                if (tap) {
                                                    haptics.tick()
                                                    scope.launch {
                                                        poke.animateTo(1f, tween(70))
                                                        poke.animateTo(0f, spring(dampingRatio = 0.3f, stiffness = 480f))
                                                    }
                                                    if (++taps == 5) toast.show(tr("试试长按团子"), subtitle = tr("按住别松手"))
                                                }
                                            }
                                        }
                                    },
                            ) {
                                DangoMark(
                                    Modifier.fillMaxSize(),
                                    poke = { poke.value },
                                    swell = { charge.value },
                                    tremble = { charge.value.let { c -> 2.5f * c * sin(c * 70f) } },
                                )
                            }
                            Text("Mochi", style = ts.largeTitle, modifier = Modifier.padding(top = 4.dp))
                            Text(tr("麻薯"), style = ts.titleMedium.emphasized(), color = Dango.Top)
                            Text(
                                tr("Jetpack Compose 组件库"),
                                style = ts.subhead.copy(textAlign = TextAlign.Center),
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                            Tag("v$version", cs.surfaceContainerHigh, cs.onSurfaceVariant, Modifier.padding(top = 12.dp))
                        }
                    }
                    demoItem {
                        MochiListSection(
                            header = tr("开发者"),
                            footer = tr("Mochi 由我一个人在业余时间开发维护，免费开源。"),
                        ) {
                            MochiListRow(
                                tr("稽品飞车"),
                                subtitle = tr("Mochi 作者（feice11）"),
                                leadingStyle = MochiListLeadingStyle.Tile,
                                leading = {
                                    MochiAvatarButton(onClick = { open(GitHub) }, size = 48.dp) {
                                        Image(
                                            actions.avatar(),
                                            contentDescription = tr("稽品飞车的头像"),
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.matchParentSize(),
                                        )
                                    }
                                },
                            )
                            LinkRow("GitHub", "feice11", DemoIcons.GITHUB, IconColors(Color(0xFF24292F), Color.White)) {
                                open(GitHub)
                            }
                            LinkRow(tr("哔哩哔哩"), "UID 626797481", DemoIcons.BILIBILI, IconColors(Color(0xFFFB7299), Color.White)) {
                                open(Bilibili)
                            }
                            LinkRow(tr("爱发电"), "feice", DemoIcons.HEART, IconColors(Color(0xFF946CE6), Color.White)) {
                                open(Afdian)
                            }
                        }
                    }
                    demoItem {
                        MochiListSection(header = tr("文档与社区")) {
                            LinkRow(tr("文档站"), "mosky.cc", DemoIcons.NOTE, Tone.Primary.tile()) { open(docsUrl()) }
                            LinkRow("Telegram", "Mochi Community", DemoIcons.SEND, IconColors(Color(0xFF2AABEE), Color.White)) {
                                open(Telegram)
                            }
                        }
                    }
                    // 群号由爱发电在赞助后私信发出，这里只写步骤
                    demoItem {
                        MochiListSection(header = tr("加入交流群"), footer = tr("交流群只对赞助者开放，申请入群时会核对订单号。")) {
                            StepRow(1, tr("在爱发电赞助任意一档"), onClick = { open(Afdian) })
                            StepRow(2, tr("赞助成功后，私信里会收到群号"))
                            StepRow(3, tr("申请入群时填写爱发电订单号"), subtitle = tr("在爱发电「我的订单」里可以看到"))
                        }
                    }
                    demoItem {
                        DemoSection(tr("鸣谢"), container = false, cards = true) {
                            CreditsPlayground(credits, onOpen = open)
                        }
                    }
                    demoItem {
                        MochiListSection {
                            MochiListDisclosure(
                                tr("其他开源项目"),
                                expanded = more,
                                onExpandedChange = { more = it },
                                leadingStyle = MochiListLeadingStyle.Tile,
                                leading = {
                                    AppIcon(
                                        DemoIcons.GIFT,
                                        Tone.Neutral.tile(),
                                        MochiListDefaults.LeadingSize,
                                        corner = MochiListDefaults.LeadingCorner,
                                    )
                                },
                            ) {
                                val openKolor = { open("https://github.com/jordond/MaterialKolor") }
                                val openLucide = { open("https://github.com/lucide-icons/lucide") }
                                val openMiuix = { open("https://github.com/compose-miuix-ui/miuix") }
                                MochiListRow(
                                    "MaterialKolor",
                                    modifier = Modifier.catalogTarget(onActivate = openKolor),
                                    subtitle = tr("Material 3 动态取色"),
                                    chevron = true,
                                    onClick = openKolor,
                                )
                                MochiListRow(
                                    "Lucide",
                                    modifier = Modifier.catalogTarget(onActivate = openLucide),
                                    subtitle = tr("内置矢量图标"),
                                    chevron = true,
                                    onClick = openLucide,
                                )
                                MochiListRow(
                                    "miuix",
                                    modifier = Modifier.catalogTarget(onActivate = openMiuix),
                                    subtitle = tr("工程规范参考"),
                                    chevron = true,
                                    onClick = openMiuix,
                                )
                            }
                        }
                    }
                    demoItem {
                        Text(
                            tr("由稽品飞车开发，按 Apache-2.0 许可开源"),
                            style = ts.footnote.copy(textAlign = TextAlign.Center),
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                egg?.let { state -> RibbonEggOverlay(state, onClose = { egg = null }) }
            }
            MochiToastHost(toast)
            MochiBrowserSheet(browser)
        }
    }
}

@Composable
private fun LinkRow(
    title: String,
    value: String?,
    icon: ui.feice.mochi.demo.common.DemoIcon,
    colors: IconColors,
    subtitle: String? = null,
    onClick: () -> Unit,
) {
    MochiListRow(
        title,
        modifier = Modifier.catalogTarget(onActivate = onClick),
        onClick = onClick,
        value = value,
        subtitle = subtitle,
        chevron = true,
        leadingStyle = MochiListLeadingStyle.Tile,
        leading = { AppIcon(icon, colors, MochiListDefaults.LeadingSize, corner = MochiListDefaults.LeadingCorner) },
    )
}

@Composable
private fun StepRow(n: Int, title: String, subtitle: String? = null, onClick: (() -> Unit)? = null) {
    val cs = MochiTheme.colorScheme
    MochiListRow(
        title,
        modifier = if (onClick != null) Modifier.catalogTarget(onActivate = onClick) else Modifier,
        subtitle = subtitle,
        onClick = onClick,
        chevron = onClick != null,
        leadingStyle = MochiListLeadingStyle.Tile,
        leading = {
            Box(
                Modifier.size(MochiListDefaults.LeadingSize).background(cs.secondaryContainer, MochiCapsule),
                contentAlignment = Alignment.Center,
            ) { Text("$n", style = MochiTheme.textStyles.titleSmall.emphasized(), color = cs.onSecondaryContainer) }
        },
    )
}
