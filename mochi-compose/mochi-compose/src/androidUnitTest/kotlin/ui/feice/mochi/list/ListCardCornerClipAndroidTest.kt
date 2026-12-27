// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import android.graphics.Bitmap
import android.graphics.HardwareRenderer
import android.graphics.PixelFormat
import android.graphics.RenderNode
import android.media.ImageReader
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.effect.glow.mochiPressIndication
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w420dp-h520dp-mdpi")
class ListCardCornerClipAndroidTest {
    @get:Rule val rule = createComposeRule()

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
    fun allRowKindsInAllFourPositionsAndLazySectionNeverLeakPressOutsideG2CornersOnAndroid() {
        var activeKind by mutableStateOf(RowKind.RowOnClick)
        var activePosition by mutableStateOf(CardPosition.Last)
        var useLazy by mutableStateOf(false)
        var expanded by mutableStateOf(false)
        var cardBounds = Rect.Zero
        var targetBounds = Rect.Zero
        var hostView: View? = null
        val colors = testListColors()

        @Suppress("MochiListRowPress")
        @Composable
        fun RowAt(index: Int, targetIndex: Int) {
            val isTarget = index == targetIndex
            val trackMod = if (isTarget) {
                Modifier
                    .testTag("targetRow")
                    .onGloballyPositioned { targetBounds = it.boundsInRoot() }
            } else {
                Modifier
            }
            if (!isTarget) {
                MochiListRow(title = "Filler $index", colors = colors)
                return
            }
            when (activeKind) {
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

        rule.mainClock.autoAdvance = false
        rule.setContent {
            hostView = LocalView.current
            val totalRows = if (activePosition == CardPosition.Single) 1 else 3
            val targetIndex = when (activePosition) {
                CardPosition.Single, CardPosition.First -> 0
                CardPosition.Middle -> 1
                CardPosition.Last -> 2
            }
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                Box(Modifier.fillMaxSize().background(canvasColor).padding(20.dp)) {
                    if (useLazy) {
                        var firstSeg by remember(activeKind, activePosition) { mutableStateOf(Rect.Zero) }
                        var lastSeg by remember(activeKind, activePosition) { mutableStateOf(Rect.Zero) }
                        LazyColumn(Modifier.width(320.dp)) {
                            mochiListSection("lazySec", colors = colors) {
                                rows(totalRows, key = { "$activeKind-$activePosition-$it" }) { idx ->
                                    Box(
                                        Modifier.onGloballyPositioned { coords ->
                                            val b = coords.boundsInRoot()
                                            if (idx == 0) firstSeg = b
                                            if (idx == totalRows - 1) lastSeg = b
                                            if (firstSeg != Rect.Zero && lastSeg != Rect.Zero) {
                                                cardBounds = Rect(firstSeg.left, firstSeg.top, firstSeg.right, lastSeg.bottom)
                                            }
                                        },
                                    ) {
                                        RowAt(idx, targetIndex)
                                    }
                                }
                            }
                        }
                    } else {
                        MochiListCard(
                            modifier = Modifier.width(320.dp).onGloballyPositioned { cardBounds = it.boundsInRoot() },
                            animateHeight = false,
                            colors = colors,
                        ) {
                            for (idx in 0 until totalRows) {
                                RowAt(idx, targetIndex)
                            }
                        }
                    }
                }
            }
        }

        fun stepClock(frames: Int) {
            repeat(frames) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
        }

        val cases = buildList {
            for (kind in RowKind.entries) {
                for (pos in CardPosition.entries) {
                    add(Triple(kind, pos, false))
                }
            }
            for (pos in CardPosition.entries) {
                add(Triple(RowKind.RowOnClick, pos, true))
                add(Triple(RowKind.ExternalSelectable, pos, true))
                add(Triple(RowKind.SwipeRow, pos, true))
            }
        }

        for ((kind, pos, lazy) in cases) {
            rule.runOnIdle {
                activeKind = kind
                activePosition = pos
                useLazy = lazy
                expanded = false
            }
            stepClock(4)
            val label = "android kind=$kind pos=$pos lazy=$lazy"
            val localPress = if (kind == RowKind.PickerRow) {
                Offset(targetBounds.width - 24f, targetBounds.height * 0.5f)
            } else {
                Offset(110f, targetBounds.height * 0.5f)
            }
            rule.onNodeWithTag("targetRow").performTouchInput {
                down(localPress)
            }
            stepClock(20)

            val pixels = captureHardwarePixels(checkNotNull(hostView))
            assertAllFourCardCornersStayCanvas(pixels, cardBounds, label)
            if (kind != RowKind.PickerRow) {
                val sampleX = (targetBounds.left + 230f).roundToInt().coerceIn(0, pixels.width - 1)
                val sampleY = targetBounds.center.y.roundToInt().coerceIn(0, pixels.height - 1)
                assertTrue(
                    "Expected active press highlight inside row for $label, got ${pixels[sampleX, sampleY]}",
                    colorDiff(pixels[sampleX, sampleY], cardColor) > 0.08f,
                )
            }

            rule.onNodeWithTag("targetRow").performTouchInput {
                up()
            }
            stepClock(25)
        }
    }

    @Test
    fun listRowRadioAndCheckboxSemanticsWorkThroughOfficialParameters() {
        var radioSelected by mutableIntStateOf(1)
        var mask by mutableIntStateOf(1)
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                Box(Modifier.fillMaxSize()) {
                    MochiListSection(header = "音频码率") {
                        listOf("128 kbps", "256 kbps", "320 kbps").forEachIndexed { idx, title ->
                            MochiListRow(
                                title = title,
                                onClick = { radioSelected = idx },
                                selected = radioSelected == idx,
                                role = Role.RadioButton,
                            )
                        }
                        val allState = when (mask) {
                            0 -> ToggleableState.Off
                            3 -> ToggleableState.On
                            else -> ToggleableState.Indeterminate
                        }
                        MochiListRow(
                            title = "全选",
                            onClick = { mask = if (mask == 3) 0 else 3 },
                            toggleableState = allState,
                            role = Role.Checkbox,
                        )
                        MochiListRow(
                            title = "行程单.pdf",
                            onClick = { mask = mask xor 1 },
                            toggleableState = ToggleableState((mask and 1) != 0),
                            role = Role.Checkbox,
                        )
                    }
                }
            }
        }

        rule.onNodeWithText("256 kbps")
            .assertIsSelected()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
        rule.onNodeWithText("320 kbps").performClick().assertIsSelected()
        assertEquals(2, radioSelected)

        rule.onNodeWithText("全选")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Indeterminate))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
            .performClick()
            .assertIsOn()
        assertEquals(3, mask)

        rule.onNodeWithText("行程单.pdf").assertIsOn().performClick().assertIsOff()
        assertEquals(2, mask)
    }

    private fun captureHardwarePixels(hostView: View): PixelMap {
        var map: PixelMap? = null
        rule.runOnIdle {
            val w = max(hostView.width, 1)
            val h = max(hostView.height, 1)
            ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2).use { reader ->
                val renderer = HardwareRenderer().apply { setSurface(reader.surface) }
                try {
                    val node = RenderNode("list-clip-test").apply { setPosition(0, 0, w, h) }
                    val rc = node.beginRecording(w, h)
                    try {
                        rc.drawColor(canvasColor.toArgb())
                        hostView.draw(rc)
                    } finally {
                        node.endRecording()
                    }
                    renderer.setContentRoot(node)
                    renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
                    reader.acquireNextImage().use { image ->
                        checkNotNull(image)
                        val plane = image.planes[0]
                        val rowPadding = plane.rowStride - plane.pixelStride * w
                        val padded = Bitmap.createBitmap(w + rowPadding / plane.pixelStride, h, Bitmap.Config.ARGB_8888)
                        padded.copyPixelsFromBuffer(plane.buffer)
                        val exact = if (padded.width == w) padded else Bitmap.createBitmap(padded, 0, 0, w, h)
                        map = exact.asImageBitmap().toPixelMap()
                    }
                } finally {
                    renderer.destroy()
                }
            }
        }
        return checkNotNull(map)
    }

    private fun assertAllFourCardCornersStayCanvas(pixels: PixelMap, card: Rect, label: String) {
        val left = card.left.roundToInt()
        val top = card.top.roundToInt()
        val right = card.right.roundToInt()
        val bottom = card.bottom.roundToInt()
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
                "Press leaked outside G2 card corner at ($x, $y) for [$label]: expected canvas=$canvasColor, got=$actual (diff=$diff, card=$card)",
                diff < 0.025f,
            )
        }
    }

    private fun colorDiff(a: Color, b: Color): Float = maxOf(abs(a.red - b.red), abs(a.green - b.green), abs(a.blue - b.blue))
}
