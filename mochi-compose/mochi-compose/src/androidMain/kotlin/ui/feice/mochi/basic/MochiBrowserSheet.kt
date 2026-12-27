// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.LocalGlassSources
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.LocalMochiGlassShadow
import ui.feice.mochi.effect.glass.glassOn
import ui.feice.mochi.effect.glass.rememberSolidBackdrop
import ui.feice.mochi.effect.mask.mochiScrollEdgeBlur
import ui.feice.mochi.navigation.MochiScrollEdgeDefaults
import ui.feice.mochi.navigation.mochiScrollEdgeFade
import ui.feice.mochi.navigation.rememberMochiScreenCorners
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.LocalMochiSheetGlass
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized
import ui.feice.mochi.utils.smoothstep

/**
 * 在底部面板里打开网页，用户不离开应用就能看完链接内容。
 * 支持前进、后退和刷新。按返回键时先退回上一个网页，没有上一页时关闭面板。
 *
 * 用 [rememberMochiBrowserState] 创建状态，调用 [MochiBrowserState.open] 打开网址。要把网页放进自己的页面布局时用 [MochiBrowserView]。
 *
 * ```kotlin
 * val browser = rememberMochiBrowserState()
 * MochiButton(onClick = { browser.open("https://example.com") }) { Text("查看条款") }
 * MochiBrowserSheet(browser)
 * ```
 *
 * @param state 控制面板开关、当前网址和前进后退。
 * @param onDismiss 面板关闭后调用。
 * @param behavior 是否显示底栏、是否允许 JavaScript 等设置。
 * @param onExternalUri 网页要打开其他应用时先调用。返回 `true` 表示已经处理，不再走默认流程。
 */
@Composable
public fun MochiBrowserSheet(
    state: MochiBrowserState,
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit = {},
    colors: MochiBrowserColors = MochiBrowserDefaults.colors(),
    behavior: MochiBrowserBehavior = MochiBrowserDefaults.behavior(),
    onExternalUri: ((Uri) -> Boolean)? = null,
) {
    val solidSurface = resolveOpaqueBrowserSurface(colors.container)
    MochiSheet(
        state = state.sheetState,
        modifier = modifier,
        onDismiss = onDismiss,
        color = solidSurface,
        grabber = behavior.grabber,
        hideNavigationBar = behavior.hideNavigationBar,
    ) {
        MochiBrowserView(
            state = state,
            modifier = Modifier.fillMaxSize(),
            onClose = { state.dismiss() },
            colors = colors,
            behavior = behavior,
            onExternalUri = onExternalUri,
        )
    }
}

/**
 * 可以放进任意布局的网页浏览器，带地址栏和工具栏。只想从底部弹出时直接用 [MochiBrowserSheet]。
 *
 * @param state 控制当前网址和前进后退。
 * @param onClose 点击关闭按钮时调用。传 `null` 时不显示关闭按钮。
 * @param behavior 是否显示底栏、是否允许 JavaScript 等设置。
 * @param onExternalUri 网页要打开其他应用时先调用。返回 `true` 表示已经处理，不再走默认流程。
 */
@Composable
public fun MochiBrowserView(
    state: MochiBrowserState,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null,
    colors: MochiBrowserColors = MochiBrowserDefaults.colors(),
    behavior: MochiBrowserBehavior = MochiBrowserDefaults.behavior(),
    onExternalUri: ((Uri) -> Boolean)? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val isDark = MochiTheme.colorScheme.isDark
    val solidSurface = resolveOpaqueBrowserSurface(colors.container)
    val topBarSurface = resolveOpaqueBrowserSurface(colors.topBar)
    val scrollEdge = MochiTheme.materials.scrollEdge
    val topBarBlurs = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        MochiGraphics.blur && scrollEdge != null && scrollEdge.style.blurs
    val hasAnyGlass = glassOn(GlassRole.Control) || glassOn(GlassRole.Menu) || glassOn(GlassRole.Alert)

    val currentOnExternalUri by rememberUpdatedState(onExternalUri)
    val currentBehavior by rememberUpdatedState(behavior)
    val toastState = rememberMochiToastState()
    var moreExpanded by remember { mutableStateOf(false) }
    var barCollapsed by remember { mutableStateOf(false) }
    var scrollAccumPx by remember { mutableIntStateOf(0) }
    var pendingExternal by remember { mutableStateOf<SanitizedExternalIntent?>(null) }
    var customSession by remember { mutableStateOf<BrowserCustomViewSession?>(null) }

    val webBackdropCtl = rememberBrowserWebBackdropController(
        solidSurface,
        topBarSurface,
        hasAnyGlass || topBarBlurs,
        state.lastError != null,
        customSession != null,
    )
    val fallbackBackdrop = rememberSolidBackdrop { solidSurface }
    val activeBackdrop = if (hasAnyGlass) webBackdropCtl.backdrop else fallbackBackdrop
    val parentSources = LocalGlassSources.current
    val browserSources = remember(parentSources, activeBackdrop) {
        val s = activeBackdrop.source
        parentSources.copy(window = s, page = activeBackdrop, bar = s, overlay = s)
    }

    val inSheet = LocalMochiSheetCorner.current != null
    val backActive = if (inSheet) state.isVisible else true
    // 三级返回栈：1. 退出全屏视频 -> 2. 网页历史后退 -> 3. 落回外层 MochiSheet 预测性返回收起
    BackHandler(enabled = backActive && customSession == null && state.canGoBack) { state.goBack() }
    BackHandler(enabled = backActive && customSession != null) {
        customSession?.callback?.onCustomViewHidden()
        customSession = null
    }

    val needFullViewport = moreExpanded || pendingExternal != null
    SideEffect {
        webBackdropCtl.setFullViewportNeeded(needFullViewport)
        if (!behavior.showBottomBar) webBackdropCtl.updateBottomBarHeight(0)
    }

    LaunchedEffect(state.loadSeq) {
        barCollapsed = false
        scrollAccumPx = 0
    }
    LaunchedEffect(needFullViewport) {
        webBackdropCtl.setFullViewportNeeded(needFullViewport)
        if (needFullViewport) webBackdropCtl.notifyContentChanged(immediate = true)
    }

    val collapseThresholdPx = with(density) { 24.dp.roundToPx() }
    val expandThresholdPx = with(density) { 12.dp.roundToPx() }

    fun launchExternal(target: SanitizedExternalIntent) {
        if (!startSafeBrowserActivity(context, target.intent)) {
            if (target.fallbackUrl != null) state.loadUrl(target.fallbackUrl) else toastState.show("未找到可打开此链接的应用")
        }
    }

    Box(modifier.fillMaxSize().background(solidSurface).browserWebBackdropSource(webBackdropCtl)) {
        CompositionLocalProvider(
            LocalGlassSources provides browserSources,
            LocalMochiBackdrop provides activeBackdrop,
            LocalMochiSheetGlass provides false,
        ) {
            Layout(
                modifier = Modifier.fillMaxSize(),
                content = {
                    BrowserTopBar(
                        state,
                        colors,
                        topBarSurface,
                        topBarBlurs,
                        webBackdropCtl,
                        behavior.dismissStyle,
                        onClose,
                        onCopyUrl = {
                            if (copyBrowserUrlToClipboard(context, state.currentUrl)) {
                                toastState.show("已复制链接")
                            }
                        },
                    )
                    Box(Modifier.fillMaxSize()) {
                        BrowserWebViewHost(
                            state = state,
                            behavior = behavior,
                            solidSurface = solidSurface,
                            isDark = isDark,
                            backdropController = webBackdropCtl,
                            onVerticalScroll = { scrollY, deltaY ->
                                state.webScrollYPx = scrollY.coerceAtLeast(0)
                                if (!currentBehavior.collapseBarsOnScroll || scrollY <= collapseThresholdPx) {
                                    barCollapsed = false
                                    scrollAccumPx = 0
                                } else {
                                    if ((scrollAccumPx > 0 && deltaY < 0) || (scrollAccumPx < 0 && deltaY > 0)) scrollAccumPx = 0
                                    scrollAccumPx += deltaY
                                    if (scrollAccumPx > collapseThresholdPx) {
                                        barCollapsed = true
                                        scrollAccumPx = 0
                                    } else if (scrollAccumPx < -expandThresholdPx) {
                                        barCollapsed = false
                                        scrollAccumPx = 0
                                    }
                                }
                            },
                            onExternalTarget = { target ->
                                if (currentOnExternalUri?.invoke(target.uri) == true) return@BrowserWebViewHost
                                when (currentBehavior.externalPolicy) {
                                    MochiBrowserExternalPolicy.Ask -> pendingExternal = target
                                    MochiBrowserExternalPolicy.Allow -> launchExternal(target)
                                    MochiBrowserExternalPolicy.Block -> target.fallbackUrl?.let(state::loadUrl)
                                }
                            },
                            onCustomViewChange = { customSession = it },
                            modifier = Modifier.fillMaxSize(),
                        )

                        val error = state.lastError
                        if (error != null) {
                            Box(Modifier.fillMaxSize().background(solidSurface), contentAlignment = Alignment.Center) {
                                MochiEmptyState(
                                    title = "无法打开页面",
                                    message = error.description,
                                    icon = { BrowserGlyphs.Offline(tint = LocalContentColor.current, size = 48.dp) },
                                    action = { MochiButton(onClick = { state.reload() }) { Text("重试") } },
                                )
                            }
                        }

                        if (behavior.showBottomBar) {
                            val collapsed = behavior.collapseBarsOnScroll &&
                                barCollapsed && !moreExpanded && error == null && !state.isLoading
                            BrowserBottomBar(
                                state = state,
                                edgeColor = colors.bottomEdge,
                                inSheet = inSheet,
                                hideNavigationBar = behavior.hideNavigationBar,
                                collapsed = collapsed,
                                moreExpanded = moreExpanded,
                                onMoreExpandedChange = { moreExpanded = it },
                                onBarHeightChange = { webBackdropCtl.updateBottomBarHeight(it) },
                                onCopyUrl = {
                                    if (copyBrowserUrlToClipboard(context, state.currentUrl)) toastState.show("已复制链接")
                                },
                                onShareUrl = { shareBrowserUrl(context, state.currentUrl, state.pageTitle) },
                                onOpenInSystemBrowser = {
                                    if (!openUrlInDefaultBrowser(context, state.currentUrl)) toastState.show("未找到默认浏览器")
                                },
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }
                    }
                },
            ) { measurables, constraints ->
                val topBar = measurables[0].measure(constraints.copy(minHeight = 0))
                webBackdropCtl.updateTopBarHeight(topBar.height)
                val bodyH = (constraints.maxHeight - topBar.height).coerceAtLeast(0)
                val body = measurables[1].measure(Constraints.fixed(constraints.maxWidth, bodyH))
                // WebView 严格排在顶栏下方（scrollY == 0 与顶吸导航栏绝不被遮挡），顶栏在 Z 轴后画以承接边缘渐隐与玻璃投影
                layout(constraints.maxWidth, constraints.maxHeight) {
                    body.place(0, topBar.height)
                    topBar.place(0, 0)
                }
            }

            customSession?.let { fullscreen ->
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            FrameLayout(ctx).apply {
                                (fullscreen.view.parent as? ViewGroup)?.removeView(fullscreen.view)
                                addView(
                                    fullscreen.view,
                                    ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
                                )
                            }
                        },
                        onRelease = { it.removeAllViews() },
                    )
                }
            }

            val externalPrompt = pendingExternal
            MochiDialog(
                visible = externalPrompt != null,
                onDismissRequest = { pendingExternal = null },
                title = "打开外部应用",
                message = externalPrompt?.let { "是否允许网页打开外部应用？\n${it.uri}" },
                actions = persistentListOf(
                    MochiDialogAction("取消", role = MochiDialogActionRole.Cancel),
                    MochiDialogAction("打开", role = MochiDialogActionRole.Primary, onClick = { externalPrompt?.let(::launchExternal) }),
                ),
            )
            MochiToastHost(state = toastState)
        }
    }
}

@Composable
private fun BrowserTopBar(
    state: MochiBrowserState,
    colors: MochiBrowserColors,
    topBarSurface: Color,
    topBarBlurs: Boolean,
    backdropController: BrowserWebBackdropController,
    dismissStyle: MochiBrowserDismissStyle,
    onClose: (() -> Unit)?,
    onCopyUrl: () -> Unit,
) {
    val density = LocalDensity.current
    val cornerProvider = LocalMochiSheetCorner.current
    val screenCorners = rememberMochiScreenCorners()
    val extentPx = with(density) { MochiScrollEdgeDefaults.Extent.toPx() }
    val edgeProgress = remember(state, extentPx) {
        { if (extentPx <= 0f) 1f else smoothstep(0f, extentPx, state.webScrollYPx.toFloat()) }
    }
    val scrolled by remember(state, density) { derivedStateOf { state.webScrollYPx > with(density) { 4.dp.roundToPx() } } }
    val dividerAlpha by animateFloatAsState(
        targetValue = if (scrolled) 1f else 0f,
        animationSpec = if (scrolled) MochiMotionTokens.Fade else MochiMotionTokens.FadeOut,
        label = "browserDivider",
    )

    var shownProgress by remember { mutableFloatStateOf(0f) }
    var seenSeq by remember { mutableIntStateOf(state.loadSeq) }
    val progressAlpha by animateFloatAsState(
        targetValue = if (state.isLoading) 1f else 0f,
        animationSpec = if (state.isLoading) MochiMotionTokens.Fade else MochiMotionTokens.FadeOut,
        label = "browserProgressAlpha",
    )
    SideEffect {
        if (state.isLoading) {
            if (state.loadSeq != seenSeq) {
                seenSeq = state.loadSeq
                shownProgress = state.progress.coerceAtLeast(InitialLoadProgress)
            } else {
                shownProgress = maxOf(shownProgress, state.progress.coerceIn(InitialLoadProgress, 1f))
            }
        } else {
            shownProgress = if (progressAlpha > 0.005f) 1f else 0f
        }
    }
    val animatedProgress by animateFloatAsState(
        targetValue = shownProgress,
        animationSpec = if (shownProgress == 0f) snap() else MochiMotionTokens.Page,
        label = "browserProgress",
    )

    val topBarGlassSources = rememberBrowserTopBarGlassSources(backdropController, topBarSurface, topBarBlurs, edgeProgress)
    val subhead = MochiTheme.textStyles.subhead
    val hostStyle = remember(subhead) { subhead.emphasized() }
    val defaultDivider = MochiTheme.colorScheme.outlineVariant

    var topBarHeightPx by remember(density) { mutableIntStateOf(with(density) { MochiBrowserDefaults.HeaderHeight.roundToPx() }) }

    CompositionLocalProvider(
        LocalGlassSources provides topBarGlassSources,
        LocalMochiGlassShadow provides edgeProgress,
    ) {
        Box(Modifier.fillMaxWidth()) {
            if (topBarBlurs) {
                Spacer(
                    Modifier
                        .matchParentSize()
                        .onSizeChanged { topBarHeightPx = it.height }
                        .clipToBounds()
                        .mochiScrollEdgeBlur(linePx = { topBarHeightPx.toFloat() }, progress = edgeProgress)
                        .drawBehind {
                            backdropController.readDrawTick()
                            backdropController.drawTopBarSliceInto(this, size.width, size.height, showScrolledWeb = true)
                        },
                )
            }
            Layout(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (topBarBlurs) {
                            Modifier.mochiScrollEdgeFade(topBarSurface, alpha = edgeProgress)
                        } else {
                            Modifier.background(colors.topBar)
                        },
                    )
                    .drawWithContent {
                        drawContent()
                        if ((!topBarBlurs || colors.divider != defaultDivider) && dividerAlpha > 0.001f) {
                            val divH = 0.5.dp.toPx()
                            drawRect(colors.divider, Offset(0f, size.height - divH), Size(size.width, divH), alpha = dividerAlpha)
                        }
                        if (progressAlpha > 0.001f && animatedProgress > 0f) {
                            val barH = MochiBrowserDefaults.ProgressHeight.toPx()
                            val barW = (size.width * animatedProgress.coerceIn(0f, 1f)).coerceAtMost(size.width)
                            drawRect(colors.progress, Offset(0f, size.height - barH), Size(barW, barH), alpha = progressAlpha)
                        }
                    },
                content = {
                    Box {
                        if (onClose != null) {
                            when (dismissStyle) {
                                MochiBrowserDismissStyle.Close -> MochiBarIconButton(
                                    onClick = onClose,
                                    modifier = Modifier.semantics { contentDescription = "关闭" },
                                ) { BrowserGlyphs.Close(tint = LocalContentColor.current, size = 14.dp) }

                                MochiBrowserDismissStyle.Done -> MochiBarButton(text = "完成", onClick = onClose)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .defaultMinSize(minHeight = MochiButtonDefaults.BarItemSize)
                            .clip(MochiCapsule)
                            .mochiPressDeform()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                enabled = state.currentUrl.isNotEmpty(),
                                role = Role.Button,
                                onClick = onCopyUrl,
                            )
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        MochiBlurCrossfade(state.security) { sec -> BrowserGlyphs.SecurityBadge(sec, colors) }
                        MochiBlurText(
                            text = state.displayHost,
                            style = hostStyle,
                            color = colors.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            minFontScale = 0.85f,
                            contentAlignment = Alignment.Center,
                        )
                    }
                    Box {
                        MochiBarIconButton(
                            onClick = { if (state.isLoading) state.stopLoading() else state.reload() },
                            modifier = Modifier.semantics { contentDescription = if (state.isLoading) "停止加载" else "刷新" },
                        ) {
                            MochiBlurCrossfade(state.isLoading) { loading ->
                                if (loading) {
                                    BrowserGlyphs.Close(tint = LocalContentColor.current, size = 14.dp)
                                } else {
                                    BrowserGlyphs.Reload(tint = LocalContentColor.current, size = 18.dp)
                                }
                            }
                        }
                    }
                },
            ) { measurables, constraints ->
                val itemPx = MochiButtonDefaults.BarItemSize.roundToPx()
                val minInsetPx = 12.dp.roundToPx()
                val bottomPadPx = 8.dp.roundToPx()
                val stableTopCornerPx = maxOf(screenCorners.topLeft, screenCorners.topRight, 32.dp.toPx()).coerceAtMost(48.dp.toPx())
                val stableTopInsetPx = if (cornerProvider != null) {
                    (stableTopCornerPx - itemPx / 2f).roundToInt().coerceAtLeast(minInsetPx)
                } else {
                    (MochiBrowserDefaults.HeaderHeight.roundToPx() - itemPx).coerceAtLeast(0) / 2
                }
                val hasFloating = cornerProvider != null && MochiSheetDetent.Medium in state.sheetState.detents
                val titleGuardPx = if (hasFloating) maxOf(stableTopInsetPx, 20.dp.roundToPx()) else maxOf(stableTopInsetPx, minInsetPx)

                val loose = constraints.copy(minWidth = 0, minHeight = 0)
                val nav = measurables[0].measure(loose)
                val act = measurables[2].measure(loose)
                val sideMax = maxOf(nav.width, act.width)
                val centerMax = (constraints.maxWidth - 2 * (titleGuardPx + sideMax + 6.dp.roundToPx())).coerceAtLeast(0)
                val center = measurables[1].measure(loose.copy(maxWidth = centerMax))
                val rowH = maxOf(itemPx, nav.height, act.height, center.height)
                val totalH = if (cornerProvider != null) {
                    maxOf(MochiBrowserDefaults.HeaderHeight.roundToPx(), stableTopInsetPx + rowH + bottomPadPx)
                } else {
                    maxOf(MochiBrowserDefaults.HeaderHeight.roundToPx(), rowH + minInsetPx)
                }
                layout(constraints.maxWidth, totalH) {
                    val gapPx = if (hasFloating) (8.dp.toPx() * (1f - state.sheetState.largeness.coerceIn(0f, 1f))).roundToInt() else 0
                    val curInsetPx = if (cornerProvider != null) {
                        (cornerProvider.invoke() - itemPx / 2f).roundToInt().coerceAtLeast(minInsetPx)
                    } else {
                        minInsetPx
                    }
                    val sideX = gapPx + curInsetPx
                    val topY = if (cornerProvider != null) curInsetPx.coerceAtMost(stableTopInsetPx) else (totalH - rowH) / 2
                    nav.place(sideX, topY + (rowH - nav.height) / 2)
                    act.place(constraints.maxWidth - sideX - act.width, topY + (rowH - act.height) / 2)
                    center.place((constraints.maxWidth - center.width) / 2, topY + (rowH - center.height) / 2)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BrowserBottomBar(
    state: MochiBrowserState,
    edgeColor: Color,
    inSheet: Boolean,
    hideNavigationBar: Boolean,
    collapsed: Boolean,
    moreExpanded: Boolean,
    onMoreExpandedChange: (Boolean) -> Unit,
    onBarHeightChange: (Int) -> Unit,
    onCopyUrl: () -> Unit,
    onShareUrl: () -> Unit,
    onOpenInSystemBrowser: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var barHeightPx by remember { mutableIntStateOf(0) }
    val collapseOffset by animateFloatAsState(if (collapsed) 1f else 0f, MochiMotionTokens.Control, label = "browserBottomOffset")
    val collapseAlpha by animateFloatAsState(
        targetValue = if (collapsed) 0f else 1f,
        animationSpec = if (collapsed) MochiMotionTokens.FadeOut else MochiMotionTokens.Fade,
        label = "browserBottomAlpha",
    )
    val currentOnBarHeightChange by rememberUpdatedState(onBarHeightChange)
    DisposableEffect(Unit) {
        onDispose { currentOnBarHeightChange(0) }
    }
    SideEffect {
        currentOnBarHeightChange(if (collapseAlpha > 0.005f) barHeightPx else 0)
    }
    val interactive = !collapsed && collapseOffset < 0.5f
    val menuItems = remember(state.isLoading, state.desktopMode) {
        BrowserGlyphs.moreMenuItems(isLoading = state.isLoading, desktopMode = state.desktopMode)
    }
    val bottomInsets = when {
        !inSheet -> WindowInsets.navigationBars

        MochiSheetDetent.Large in state.sheetState.detents || !hideNavigationBar ->
            WindowInsets.navigationBarsIgnoringVisibility.only(WindowInsetsSides.Bottom)

        else -> WindowInsets(0)
    }

    MochiBottomToolbar(
        modifier = modifier
            .onSizeChanged {
                barHeightPx = it.height
                onBarHeightChange(it.height)
            }
            .graphicsLayer {
                translationY = (barHeightPx.coerceAtLeast(1) + 24.dp.toPx()) * collapseOffset
                alpha = collapseAlpha
            },
        edgeColor = edgeColor,
        windowInsets = bottomInsets,
    ) {
        MochiBarGroup {
            MochiBarGroupItem({ state.goBack() }, Modifier.semantics { contentDescription = "后退" }, interactive && state.canGoBack) {
                BrowserGlyphs.ChevronBack(tint = LocalContentColor.current, size = 18.dp)
            }
            MochiBarGroupItem({ state.goForward() }, Modifier.semantics { contentDescription = "前进" }, interactive && state.canGoForward) {
                BrowserGlyphs.ChevronForward(tint = LocalContentColor.current, size = 18.dp)
            }
        }
        Spacer(Modifier.weight(1f))
        MochiBarGroup {
            MochiBarGroupItem(onShareUrl, Modifier.semantics { contentDescription = "分享" }, interactive && state.currentUrl.isNotEmpty()) {
                BrowserGlyphs.Share(tint = LocalContentColor.current, size = 18.dp)
            }
            MochiBarGroupItem(
                onClick = onOpenInSystemBrowser,
                modifier = Modifier.semantics { contentDescription = "在浏览器中打开" },
                enabled = interactive && state.isHttpOrHttps,
            ) { BrowserGlyphs.Compass(tint = LocalContentColor.current, size = 19.dp) }
            MochiBarGroupDropdownItem(
                expanded = moreExpanded,
                onExpandedChange = onMoreExpandedChange,
                items = menuItems,
                onItemClick = { index ->
                    when (index) {
                        0 -> if (state.isLoading) state.stopLoading() else state.reload()
                        1 -> onCopyUrl()
                        2 -> state.toggleDesktopMode()
                        3 -> onOpenInSystemBrowser()
                    }
                },
                modifier = Modifier.semantics { contentDescription = "更多" },
                enabled = interactive,
            ) { BrowserGlyphs.Ellipsis(tint = LocalContentColor.current, size = 18.dp) }
        }
    }
}
