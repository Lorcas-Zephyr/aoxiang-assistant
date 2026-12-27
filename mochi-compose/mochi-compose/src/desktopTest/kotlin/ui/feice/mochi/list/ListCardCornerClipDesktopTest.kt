// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.effect.glow.mochiPressIndication
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class ListCardCornerClipDesktopTest {
    private enum class RowKind {
        RowOnClick,
        ExternalSelectable,
        ListButton,
        Disclosure,
        SelectableRow,
        PickerRow,
        SwipeRow,
    }

    private enum class CardPosition { First, Middle, Last, Single }

    private val canvasColor = Color(0xFFE4ECF4)
    private val cardColor = Color.White
    private val highlightColor = Color(0x88D92B2B)

    private fun testListColors() = MochiListColors(
        container = cardColor,
        content = Color(0xFF1A1C1E),
        secondary = Color(0xFF5F6368),
        divider = Color(0x33000000),
        highlight = highlightColor,
        accent = Color(0xFF006A60),
        destructive = Color(0xFFBA1A1A),
    )

    @Test
    fun allRowKindsInAllFourCardPositionsNeverLeakPressOutsideG2Corners() {
        for (kind in RowKind.entries) {
            for (pos in CardPosition.entries) {
                verifyCardPressClipping(kind, pos, lazySection = false)
            }
        }
    }

    @Test
    fun lazyListSectionInAllFourPositionsNeverLeaksBuiltInOrExternalPressOutsideG2Corners() {
        for (kind in listOf(RowKind.RowOnClick, RowKind.ExternalSelectable, RowKind.SwipeRow)) {
            for (pos in CardPosition.entries) {
                verifyCardPressClipping(kind, pos, lazySection = true)
            }
        }
    }

    @Test
    fun keyboardFocusRingDrawsInsideCardAndNeverLeaksOutsideG2Corners() {
        var cardBounds = Rect.Zero
        val colors = testListColors()
        val scene = ImageComposeScene(width = 360, height = 240, density = Density(1f)) {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                Box(Modifier.fillMaxSize().background(canvasColor).padding(20.dp)) {
                    MochiListSection(
                        modifier = Modifier.width(300.dp).onGloballyPositioned { cardBounds = it.boundsInRoot() },
                        colors = colors,
                    ) {
                        MochiListRow(
                            title = "128 kbps",
                            onClick = {},
                            selected = false,
                            role = Role.RadioButton,
                            colors = colors,
                        )
                        MochiListRow(
                            title = "320 kbps",
                            onClick = {},
                            selected = true,
                            role = Role.RadioButton,
                            colors = colors,
                        )
                    }
                }
            }
        }
        try {
            var clock = 0L
            fun advance(frames: Int = 2) {
                repeat(frames) {
                    clock += 16_000_000L
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                }
            }
            advance(3)
            scene.sendKeyEvent(KeyEvent(Key.Tab, KeyEventType.KeyDown))
            scene.sendKeyEvent(KeyEvent(Key.Tab, KeyEventType.KeyUp))
            advance(2)
            val firstFocusPixels = scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }
            assertAllFourCardCornersStayCanvas(firstFocusPixels, cardBounds, "keyboardFocusFirstRow")
            // 首行内侧左边缘中点（x = cardBounds.left + 1, y = cardBounds.top + 26）应画出同心焦点描边（非纯白卡片色）
            val focusEdgeSample = firstFocusPixels[cardBounds.left.roundToInt() + 1, cardBounds.top.roundToInt() + 26]
            assertTrue(
                "Expected concentric focus ring inside first row edge, got $focusEdgeSample",
                colorDiff(focusEdgeSample, cardColor) > 0.12f,
            )

            scene.sendKeyEvent(KeyEvent(Key.Tab, KeyEventType.KeyDown))
            scene.sendKeyEvent(KeyEvent(Key.Tab, KeyEventType.KeyUp))
            advance(2)
            val secondFocusPixels = scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }
            assertAllFourCardCornersStayCanvas(secondFocusPixels, cardBounds, "keyboardFocusLastRow")
        } finally {
            scene.close()
        }
    }

    private fun verifyCardPressClipping(kind: RowKind, position: CardPosition, lazySection: Boolean) {
        var cardBounds = Rect.Zero
        var targetBounds = Rect.Zero
        val colors = testListColors()
        val totalRows = if (position == CardPosition.Single) 1 else 3
        val targetIndex = when (position) {
            CardPosition.Single, CardPosition.First -> 0
            CardPosition.Middle -> 1
            CardPosition.Last -> 2
        }
        var expanded by mutableStateOf(false)

        @Suppress("MochiListRowPress")
        @Composable
        fun TargetOrFillerRow(index: Int) {
            val isTarget = index == targetIndex
            val trackMod = if (isTarget) {
                Modifier.onGloballyPositioned { targetBounds = it.boundsInRoot() }
            } else {
                Modifier
            }
            if (!isTarget) {
                MochiListRow(title = "Filler $index", colors = colors)
                return
            }
            when (kind) {
                RowKind.RowOnClick -> MochiListRow(
                    title = "320 kbps",
                    modifier = trackMod,
                    onClick = {},
                    selected = true,
                    role = Role.RadioButton,
                    colors = colors,
                )

                RowKind.ExternalSelectable -> MochiListRow(
                    title = "320 kbps",
                    modifier = trackMod.selectable(
                        selected = true,
                        interactionSource = null,
                        indication = mochiPressIndication(overlay = highlightColor, glow = Color.Transparent),
                        role = Role.RadioButton,
                        onClick = {},
                    ),
                    colors = colors,
                )

                RowKind.ListButton -> MochiListButton(
                    text = "Action",
                    onClick = {},
                    modifier = trackMod,
                    colors = colors,
                )

                RowKind.Disclosure -> MochiListDisclosure(
                    title = "More",
                    expanded = expanded,
                    onExpandedChange = { expanded = it },
                    modifier = trackMod,
                    colors = colors,
                ) {
                    MochiListRow(title = "Child", colors = colors)
                }

                RowKind.SelectableRow -> {
                    val editState = rememberMochiListEditState(editing = true)
                    MochiSelectableRow(
                        state = editState,
                        key = "k$index",
                        title = "Item",
                        modifier = trackMod,
                        onClick = {},
                        colors = colors,
                    )
                }

                RowKind.PickerRow -> MochiListPickerRow(
                    title = "Quality",
                    options = persistentListOf("High", "Low"),
                    selectedIndex = 0,
                    onSelect = {},
                    modifier = trackMod,
                    colors = colors,
                )

                RowKind.SwipeRow -> MochiSwipeRow(
                    actions = listOf(MochiSwipeAction("Delete", Color.Red, onClick = {})),
                    modifier = trackMod,
                    background = cardColor,
                ) {
                    MochiListRow(
                        title = "Swipeable",
                        onClick = {},
                        toggleableState = ToggleableState.On,
                        colors = colors,
                    )
                }
            }
        }

        val scene = ImageComposeScene(width = 380, height = 300, density = Density(1f)) {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                Box(Modifier.fillMaxSize().background(canvasColor).padding(24.dp)) {
                    if (lazySection) {
                        var firstSegBounds by remember { mutableStateOf(Rect.Zero) }
                        var lastSegBounds by remember { mutableStateOf(Rect.Zero) }
                        LazyColumn(Modifier.width(320.dp)) {
                            mochiListSection("sec", colors = colors) {
                                rows(totalRows, key = { it }) { idx ->
                                    Box(
                                        Modifier.onGloballyPositioned { coords ->
                                            val b = coords.boundsInRoot()
                                            if (idx == 0) firstSegBounds = b
                                            if (idx == totalRows - 1) lastSegBounds = b
                                            if (firstSegBounds != Rect.Zero && lastSegBounds != Rect.Zero) {
                                                cardBounds = Rect(
                                                    firstSegBounds.left,
                                                    firstSegBounds.top,
                                                    firstSegBounds.right,
                                                    lastSegBounds.bottom,
                                                )
                                            }
                                        },
                                    ) {
                                        TargetOrFillerRow(idx)
                                    }
                                }
                            }
                        }
                    } else {
                        MochiListCard(
                            modifier = Modifier.width(320.dp).onGloballyPositioned { cardBounds = it.boundsInRoot() },
                            colors = colors,
                        ) {
                            for (idx in 0 until totalRows) {
                                TargetOrFillerRow(idx)
                            }
                        }
                    }
                }
            }
        }

        try {
            var clock = 0L
            fun advance(frames: Int, stepMs: Long = 16L) {
                repeat(frames) {
                    clock += stepMs * 1_000_000L
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                }
            }

            advance(3)
            val label = "kind=$kind pos=$position lazy=$lazySection"
            assertTrue(
                "Missing bounds for $label: card=$cardBounds target=$targetBounds",
                cardBounds.width > 100f && targetBounds.height > 20f,
            )

            val pressPoint = if (kind == RowKind.PickerRow) {
                // PickerRow 整行不设行级高亮，点击区位于右侧胶囊按钮
                Offset(targetBounds.right - 28f, targetBounds.center.y)
            } else {
                Offset(targetBounds.left + 120f, targetBounds.center.y)
            }

            scene.sendPointerEvent(PointerEventType.Press, position = pressPoint, timeMillis = clock / 1_000_000L)
            // 先推进两帧启动手势协程进入 delay(70ms/90ms)，再等待真实延迟到期后推进帧完成高亮上色
            advance(2, stepMs = 16L)
            Thread.sleep(115L)
            advance(10, stepMs = 16L)

            val pressedPixels = scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }
            assertAllFourCardCornersStayCanvas(pressedPixels, cardBounds, label)

            if (kind != RowKind.PickerRow) {
                val sampleX = (targetBounds.left + 230f).roundToInt().coerceIn(0, pressedPixels.width - 1)
                val sampleY = targetBounds.center.y.roundToInt().coerceIn(0, pressedPixels.height - 1)
                val interior = pressedPixels[sampleX, sampleY]
                assertTrue(
                    "Expected active press highlight inside row for $label, got $interior vs card=$cardColor",
                    colorDiff(interior, cardColor) > 0.08f,
                )
            }

            // 对 SwipeRow 额外验证左滑展开期间，滑向负 X 侧的前景行同样被卡片圆角完整裁住
            if (kind == RowKind.SwipeRow) {
                for (step in 1..6) {
                    scene.sendPointerEvent(
                        PointerEventType.Move,
                        position = Offset(pressPoint.x - step * 16f, pressPoint.y),
                        timeMillis = clock / 1_000_000L,
                    )
                    advance(1)
                }
                val swipedPixels = scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }
                assertAllFourCardCornersStayCanvas(swipedPixels, cardBounds, "$label-swiped")
            }

            scene.sendPointerEvent(PointerEventType.Release, position = pressPoint, timeMillis = clock / 1_000_000L)
            advance(2)
        } finally {
            scene.close()
        }
    }

    private fun assertAllFourCardCornersStayCanvas(pixels: PixelMap, card: Rect, label: String) {
        val left = card.left.roundToInt()
        val top = card.top.roundToInt()
        val right = card.right.roundToInt()
        val bottom = card.bottom.roundToInt()
        // 26dp G2 圆角外侧的四角采样点（距顶点 1px、3px、5px 均严格位于 G2 曲线外侧）
        val exteriorPoints = listOf(
            left + 1 to top + 1,
            left + 3 to top + 3,
            left + 5 to top + 5,
            right - 2 to top + 1,
            right - 4 to top + 3,
            right - 6 to top + 5,
            left + 1 to bottom - 2,
            left + 3 to bottom - 4,
            left + 5 to bottom - 6,
            right - 2 to bottom - 2,
            right - 4 to bottom - 4,
            right - 6 to bottom - 6,
        )
        for ((x, y) in exteriorPoints) {
            val actual = pixels[x, y]
            val diff = colorDiff(actual, canvasColor)
            assertTrue(
                "Press/focus leaked outside G2 card corner at ($x, $y) for [$label]: expected canvas=$canvasColor, got=$actual (diff=$diff, card=$card)",
                diff < 0.02f,
            )
        }
    }

    private fun colorDiff(a: Color, b: Color): Float = maxOf(abs(a.red - b.red), abs(a.green - b.green), abs(a.blue - b.blue))
}
