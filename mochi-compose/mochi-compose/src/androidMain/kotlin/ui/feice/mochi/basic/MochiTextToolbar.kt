// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import android.content.Context
import android.os.Build
import android.view.View
import androidx.compose.foundation.MutatorMutex
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuItem
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuSession
import androidx.compose.foundation.text.contextmenu.provider.LocalTextContextMenuToolbarProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuDataProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import kotlin.math.max
import kotlin.math.min
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.channels.Channel

/**
 * 选中文字后弹出的编辑菜单，提供剪切、复制、粘贴和全选，外观与 [MochiEditMenu] 一致。
 * 通常不需要直接创建，用 [ProvideMochiTextToolbar] 包住内容即可。
 */
@Stable
public class MochiTextToolbar internal constructor(private val view: View, private val context: Context) : TextToolbar {
    private val windowLoc = IntArray(2)
    internal var onShowCallback: (() -> Unit)? = null

    internal var visible: Boolean by mutableStateOf(false)
        private set

    internal var anchorBoundsInWindow: Rect by mutableStateOf(Rect.Zero)
        private set

    internal var items: ImmutableList<MochiEditMenuItem> by mutableStateOf(persistentListOf())
        private set

    override val status: TextToolbarStatus
        get() = if (visible) TextToolbarStatus.Shown else TextToolbarStatus.Hidden

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?,
    ) {
        showMenu(
            rect = rect,
            onCopyRequested = onCopyRequested,
            onPasteRequested = onPasteRequested,
            onCutRequested = onCutRequested,
            onSelectAllRequested = onSelectAllRequested,
            onAutofillRequested = null,
        )
    }

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?,
        onAutofillRequested: (() -> Unit)?,
    ) {
        val built = buildList(5) {
            if (onCutRequested != null) {
                add(
                    MochiEditMenuItem(label = context.getString(android.R.string.cut)) {
                        onCutRequested()
                        hide()
                    },
                )
            }
            if (onCopyRequested != null) {
                add(
                    MochiEditMenuItem(label = context.getString(android.R.string.copy)) {
                        onCopyRequested()
                        hide()
                    },
                )
            }
            if (onPasteRequested != null) {
                add(
                    MochiEditMenuItem(label = context.getString(android.R.string.paste)) {
                        onPasteRequested()
                        hide()
                    },
                )
            }
            if (onSelectAllRequested != null) {
                add(
                    MochiEditMenuItem(label = context.getString(android.R.string.selectAll)) {
                        onSelectAllRequested()
                        hide()
                    },
                )
            }
            if (onAutofillRequested != null) {
                val autofillLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    context.getString(android.R.string.autofill)
                } else {
                    "Autofill"
                }
                add(
                    MochiEditMenuItem(label = autofillLabel) {
                        onAutofillRequested()
                        hide()
                    },
                )
            }
        }.toImmutableList()

        if (built.isEmpty()) {
            hide()
            return
        }
        onShowCallback?.invoke()
        view.getLocationInWindow(windowLoc)
        anchorBoundsInWindow = rect.translate(Offset(windowLoc[0].toFloat(), windowLoc[1].toFloat()))
        items = built
        visible = true
    }

    override fun hide() {
        visible = false
    }
}

// MochiEditMenu 仅通过 DisposableEffect 注册窗口浮层槽位，不在原位发射布局节点

/**
 * 创建文字编辑菜单，供自己设置 `LocalTextToolbar` 时使用。大多数情况用 [ProvideMochiTextToolbar] 更简单。
 *
 * @param arrow 菜单是否带指向选中文字的小箭头。
 */
@Suppress("ktlint:compose:content-emitter-returning-values-check")
@Composable
public fun rememberMochiTextToolbar(
    arrow: Boolean = false,
    colors: MochiEditMenuColors = MochiEditMenuDefaults.colors(),
): MochiTextToolbar {
    val view = LocalView.current
    val context = LocalContext.current
    val toolbar = remember(view, context) { MochiTextToolbar(view, context) }
    DisposableEffect(toolbar) {
        onDispose { toolbar.hide() }
    }
    MochiEditMenu(
        visible = toolbar.visible,
        onDismissRequest = { toolbar.hide() },
        anchorBoundsInWindow = toolbar.anchorBoundsInWindow,
        items = toolbar.items,
        arrow = arrow,
        dismissOnOutsideTap = false,
        dismissOnBack = true,
        colors = colors,
    )
    return toolbar
}

/**
 * 让 [content] 里的输入框和可选择文字使用 Mochi 的编辑菜单，代替系统菜单。通常包在应用根部。
 *
 * @param arrow 菜单是否带指向选中文字的小箭头。
 */
@Composable
public fun ProvideMochiTextToolbar(
    modifier: Modifier = Modifier,
    arrow: Boolean = false,
    colors: MochiEditMenuColors = MochiEditMenuDefaults.colors(),
    content: @Composable () -> Unit,
) {
    val toolbar = rememberMochiTextToolbar(arrow = arrow, colors = colors)
    var hostCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val provider = remember(toolbar) { MochiTextContextMenuProvider(onOpen = { toolbar.hide() }) }
    DisposableEffect(toolbar, provider) {
        toolbar.onShowCallback = { provider.cancel() }
        onDispose {
            toolbar.onShowCallback = null
            provider.cancel()
        }
    }

    val session = provider.activeSession
    val resolvedBounds by remember(session) {
        derivedStateOf {
            val active = session ?: return@derivedStateOf null
            val coords = hostCoords?.takeIf { it.isAttached } ?: return@derivedStateOf null
            runCatching {
                val local = active.dataProvider.contentBounds(coords)
                val tl = coords.localToWindow(local.topLeft)
                val br = coords.localToWindow(local.bottomRight)
                Rect(min(tl.x, br.x), min(tl.y, br.y), max(tl.x, br.x), max(tl.y, br.y))
            }.getOrNull()
        }
    }
    val resolvedItems by remember(session) {
        derivedStateOf {
            val active = session ?: return@derivedStateOf persistentListOf()
            val data = runCatching { active.dataProvider.data() }.getOrNull() ?: return@derivedStateOf persistentListOf()
            buildList {
                val components = data.components
                for (i in components.indices) {
                    val component = components[i]
                    if (component is TextContextMenuItem && component.label.isNotEmpty()) {
                        add(
                            MochiEditMenuItem(label = component.label) {
                                component.onClick.invoke(active)
                                active.close()
                            },
                        )
                    }
                }
            }.toImmutableList()
        }
    }

    val lastBoundsHolder = remember { RetainedBoundsHolder() }
    val currentBounds = resolvedBounds
    val currentItems = resolvedItems
    val menuVisible = currentBounds != null && currentItems.isNotEmpty()
    if (currentBounds != null) {
        lastBoundsHolder.rect = currentBounds
    }

    Box(modifier.onGloballyPositioned { hostCoords = it }) {
        CompositionLocalProvider(
            LocalTextToolbar provides toolbar,
            LocalTextContextMenuToolbarProvider provides provider,
            content = content,
        )
        MochiEditMenu(
            visible = menuVisible,
            onDismissRequest = { provider.activeSession?.close() },
            anchorBoundsInWindow = currentBounds ?: lastBoundsHolder.rect,
            items = currentItems,
            arrow = arrow,
            dismissOnOutsideTap = false,
            dismissOnBack = true,
            colors = colors,
        )
    }
}

private class RetainedBoundsHolder {
    var rect: Rect = Rect.Zero
}

@Stable
private class ActiveTextMenuSession(val dataProvider: TextContextMenuDataProvider) : TextContextMenuSession {
    private val closeSignal = Channel<Unit>(Channel.CONFLATED)

    override fun close() {
        closeSignal.trySend(Unit)
    }

    suspend fun awaitClose() {
        closeSignal.receive()
    }
}

@Stable
private class MochiTextContextMenuProvider(private val onOpen: () -> Unit) : TextContextMenuProvider {
    private val mutatorMutex = MutatorMutex()

    var activeSession: ActiveTextMenuSession? by mutableStateOf(null)
        private set

    override suspend fun showTextContextMenu(dataProvider: TextContextMenuDataProvider) {
        mutatorMutex.mutate {
            val session = ActiveTextMenuSession(dataProvider)
            try {
                onOpen()
                activeSession = session
                session.awaitClose()
            } finally {
                if (activeSession === session) {
                    activeSession = null
                }
            }
        }
    }

    fun cancel() {
        activeSession?.close()
        activeSession = null
    }
}
